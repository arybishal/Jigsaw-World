# DATABASE.md - Local Data Model

## 1. Persistence strategy
Use Room for structured game data and DataStore for user preferences.

**Phase 3 status (27 December 2026): Room is not compiled yet.** The KSP compiler plugin, which Room needs, has no release for Kotlin 2.4.21 (the newest KSP release is 2.3.16). Phase 3 therefore uses `ProgressStore` in `app/src/main/kotlin/com/jigsawworld/app/data/progress/ProgressStore.kt`. It stores the engine `SessionSnapshot` text and a small level-progress text file in app-private storage, with atomic writes. It has the same data shape as `PuzzleSessionEntity` and `LevelProgressEntity` below. Move to Room when KSP supports the project Kotlin version, and write a migration for the two files. Keep custom image files in app-private storage when a durable local copy is required. The app must not depend on a backend for MVP.

## 2. Proposed Room entities

### PuzzleCollectionEntity
- `collectionId: String` primary key
- `title: String`
- `description: String`
- `coverAssetKey: String`
- `sortOrder: Int`
- `isAvailable: Boolean`

### ClassicLevelEntity
- `levelId: String` primary key
- `collectionId: String` foreign key
- `levelNumber: Int` unique
- `title: String`
- `assetKey: String`
- `thumbnailKey: String`
- `rows: Int`
- `columns: Int`
- `difficulty: String`
- `licenseId: String`
- `isEnabled: Boolean`

Decision: static catalog metadata (collections, 100 levels, daily pool) ships as a versioned JSON manifest in app assets and is the source of truth. It is validated at first launch and loaded into memory by the catalog repository. Room stores only player progress.

Rationale: content changes then need no schema migration, and a corrupted progress row can never corrupt content metadata. Consequence: foreign keys from progress to catalog rows are not enforced by SQLite, so the catalog repository must validate that a stored `levelId` still exists and expose an orphaned-progress state instead of crashing. The manifest carries a `catalogVersion`; on upgrade, removed levels keep their progress rows but are hidden.

`PuzzleCollectionEntity` and `ClassicLevelEntity` below are therefore documented as manifest record shapes, not Room tables.

### PuzzleSessionEntity
- `sessionId: String` primary key
- `sourceType: String` (CLASSIC, CUSTOM, DAILY)
- `sourceId: String`
- `imageRef: String`
- `rows: Int`
- `columns: Int`
- `shuffleSeed: Long`
- `placedPieceIdsJson: String` or normalized child table
- `trayOrderJson: String` or normalized child table
- `trayScrollOffset: Int`
- `elapsedMillis: Long`
- `hintCountUsed: Int`
- `status: String`
- `createdAtEpochMillis: Long`
- `updatedAtEpochMillis: Long`

Decision: use the normalized `PiecePlacementEntity` table (see below) instead of JSON blobs. It keeps placement writes small, avoids rewriting a large blob on every placement, and makes duplicate-placement checks a primary-key constraint.

`trayOrderJson` stays a JSON list of piece IDs with a `schemaVersion` field, because it is read and written as one unit and never queried. Resume validates it: exactly the unplaced piece IDs, each once, in a stable order. Invalid data falls back to the deterministic seed order and logs a non-personal warning.

Rules:
- One session row per `sessionId`. Only one session may have status `ACTIVE` or `PAUSED` at a time; starting another puzzle ends the old one as `ABANDONED` in the same transaction.
- `placedPieceIds` is derived from `PiecePlacementEntity`, never stored twice.

### PiecePlacementEntity (optional normalized table)
- `sessionId: String`
- `pieceId: String`
- `targetRow: Int`
- `targetColumn: Int`
- `isPlaced: Boolean`
Composite primary key: `(sessionId, pieceId)`.

### LevelProgressEntity
- `levelId: String` primary key
- `status: String`
- `bestElapsedMillis: Long?`
- `stars: Int`
- `completedAtEpochMillis: Long?`
- `attemptCount: Int`

### CustomPuzzleEntity
- `customPuzzleId: String` primary key
- `displayName: String`
- `localImagePath: String`
- `thumbnailPath: String`
- `rows: Int`
- `columns: Int`
- `createdAtEpochMillis: Long`
- `lastPlayedAtEpochMillis: Long?`
- `isDeleted: Boolean`

### CompletedPuzzleEntity
- `completionId: String` primary key
- `sessionId: String`
- `sourceType: String`
- `sourceId: String`
- `imageRef: String`
- `pieceCount: Int`
- `elapsedMillis: Long`
- `stars: Int`
- `completedAtEpochMillis: Long`

### DailyChallengeEntity
- `challengeKey: String` primary key, e.g. local-date plus challenge version
- `challengeDate: String`
- `puzzleId: String`
- `status: String`
- `completedAtEpochMillis: Long?`
- `elapsedMillis: Long?`

### AchievementEntity
- `achievementId: String` primary key
- `progressValue: Long`
- `isUnlocked: Boolean`
- `unlockedAtEpochMillis: Long?`

### AchievementEventEntity (optional)
- `eventId: String` primary key
- `eventType: String`
- `eventValue: Long`
- `createdAtEpochMillis: Long`
- `processed: Boolean`

Use event records only if needed for reliable, replayable achievement calculation. Otherwise update achievement progress transactionally when a game event is committed.

## 3. Relationships and indexes
- Collection → many classic levels.
- Session → optional piece placement rows.
- Custom puzzle → many sessions over time.
- Session → zero/one completion record.
- Daily challenge → one stable challenge key per date/version.
- Add indexes for `levelNumber`, `collectionId`, `status`, `updatedAtEpochMillis`, `completedAtEpochMillis`, and gallery sort order as appropriate.
- Enforce unique classic level number and unique completion per session.

## 4. DataStore preferences
Store:
- Music enabled.
- Sound effects enabled.
- Haptics enabled.
- Reduced motion enabled.
- Last selected tab.
- Onboarding completed.
- Optional preview preference.
- User-selected board theme.

Do not store gameplay history or large JSON state in DataStore.

## 5. File storage

**Phase 5 status:** the Phase 5 records use the same approach in `filesDir/progress/`: `completions.txt` (`CompletedPuzzleEntity` shape, one line per finished puzzle, idempotent on completion id), `daily.txt` (`DailyChallengeEntity` shape, one line per challenge key), `achievements.txt` (`AchievementEntity` shape, first unlock time per id, written once) and `level_progress.txt`. All writes are atomic. Achievements are computed from the stored completions and daily results, so a restart cannot unlock one twice. `Room` below stays the target, with a migration task in Phase 6 or 7.

**Phase 4 status:** custom photos are stored in `filesDir/custom/` with UUID file names: the 4:3 puzzle image (at most 1440x1080 JPEG) and a 320x240 thumbnail. Records live in `filesDir/custom/meta.json` (version 1, atomic write) through `CustomPuzzleStore`, so `CustomPuzzleEntity` below is not in Room yet. Deleting a puzzle deletes both files in the same operation.
- Copy custom image into app-private files only when persistent URI access is not reliable or normalization is required.
- Use generated opaque filenames, not original photo names.
- Store thumbnail separately.
- Keep a file reference in `CustomPuzzleEntity`.
- Delete custom files when user deletes the custom puzzle, after checking for active sessions or completion-gallery references.
- Handle missing files by showing a recoverable missing-image state rather than crashing.

## 6. Transactions and consistency
Puzzle completion is one Room transaction, in this order:
1. Read the session. If status is already `COMPLETED`, stop and return the existing result. This is the idempotency guard.
2. Verify that every piece ID is placed exactly once and the count matches rows × columns. If not, fail with `PuzzleGenerationFailure` and write nothing.
3. Mark the session `COMPLETED`.
4. Insert the completion record with `completionId = sessionId` (`INSERT OR IGNORE`). The unique primary key makes a retry a no-op.
5. Upsert `LevelProgressEntity` for a classic level: best time is `min(old, new)`, stars are `max(old, new)`, attempts increments only on a fresh completion of a new session.
6. Upsert the daily challenge row for its `challengeKey`; completion is written at most once per key.
7. Apply achievement deltas exactly once, keyed by `completionId`.

Rules:
- All steps are in one `@Transaction` function. A failure rolls everything back; the UI shows an error with retry, not the celebration screen.
- Unlock rules are computed from committed progress, not from the completion payload.
- The completion screen renders only after the transaction returns success.
- Duplicate completion events from rapid taps or recomposition are dropped by step 1.
- Gallery content comes from the completion record plus the image reference. Deleting a custom photo does not delete its completion record; the gallery shows a missing-image placeholder instead.

## 7. Migrations and reset
- Use explicit Room migrations; do not use destructive migration in release builds. Destructive migration is allowed only in debug builds.
- Every schema version bump ships with a migration and a `MigrationTestHelper` test.
- Room schema JSON export is enabled and committed, so migrations can be tested.
- Reset progress is one transaction with a confirmation dialog that lists exactly what is removed.

Reset semantics (locked):
- Removed: sessions, placements, level progress, completions, daily challenge rows, achievement progress, and the streak counter.
- Kept: settings preferences, the enabled/disabled state of content, and custom photo files.
- Deleted custom photos are never deleted by a progress reset. The photo list has its own delete action with its own confirmation.
- Reset does not change the daily puzzle selection rule, so today's challenge stays the same puzzle with a cleared result.

Data ownership:
- Bundled catalog: read-only assets.
- Progress and completions: app-private Room database.
- Custom photos and thumbnails: app-private files, referenced by `CustomPuzzleEntity`.
- Preferences: DataStore.
- Nothing is uploaded. No analytics or crash-reporting SDK in MVP.
