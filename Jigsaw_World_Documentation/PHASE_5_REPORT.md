# PHASE_5_REPORT.md - Daily Challenge, Gallery and Achievements

**Date:** 28 December 2026
**Status:** Built and tested on a device (LDPlayer, Android 9 / API 28). At the approval gate. Phase 6 has not started.

## 1. Scope completed

From `TASKS.md` Phase 5:
- Deterministic daily puzzle selection for one local calendar date, offline.
- Completed gallery for classic, custom and daily puzzles, with filters and a detail view.
- Achievement definitions with progress, and unlock records written once.
- Streak and date handling, including the weekly strip on the daily screen.
- Completion now writes one gallery item, the daily result, the level progress and the achievement unlocks.

## 2. Files added

Domain (pure Kotlin, JVM tests):
- `.../domain/DailyChallenge.kt` - `DailyDates` (local epoch day, ISO date, weekday, week, streak) and `DailyChallenge` (30-level pool, date selection, challenge key, puzzle id). No `java.time`, because minSdk 24 has no desugaring.
- `.../domain/Achievements.kt` - 8 definitions, progress rules, `newlyUnlocked`.

Data:
- `.../data/progress/CompletionStore.kt` - `CompletionRecord` and `completions.txt` (atomic write, idempotent on completion id).
- `.../data/progress/DailyStore.kt` - `DailyCompletion` and `daily.txt`, one record per challenge key.
- `.../data/progress/AchievementStore.kt` - `achievements.txt`, first unlock time kept, never duplicated.
- `.../data/progress/AchievementRepository.kt` - computes progress from completions and daily results, writes new unlocks.

Feature:
- `.../feature/daily/DailyChallengeViewModel.kt` and `DailyChallengeScreen.kt` - date, image, level, pieces, streak, play or completed, weekly strip.
- `.../feature/gallery/GalleryViewModel.kt` and `GalleryScreen.kt` - replaces the placeholder; filters All/Classic/Custom/Daily, image cards, detail dialog.
- `.../feature/achievements/AchievementsViewModel.kt` and `AchievementsScreen.kt` - replaces the placeholder; unlocked count, progress bars, unlock dates.
- `.../ui/components/FileImage.kt` - shared loader for app-private photos (moved from MyPhotosScreen).

Changed:
- `GameplayViewModel.kt` - new daily target; on completion writes the gallery record, the daily result and refreshes achievements; classic and custom paths unchanged apart from the new record.
- `PuzzleTarget.kt` - `Daily(isoDate)` added.
- `JigsawApplication.kt` - container adds the three stores and the achievement repository.
- `JigsawNavHost.kt` - routes `daily` and `daily_play`; Home opens the daily screen.
- `HomeViewModel.kt`, `HomeScreen.kt` - Daily Challenge card with source, pieces, done state, time and streak.
- `MyPhotosScreen.kt` - uses the shared image loader.
- `strings.xml` - daily, gallery and achievement strings; placeholders removed.

Tests added:
- `app/src/test/.../domain/DailyChallengeTest.kt` (6 tests: date round trip, time zone, Monday week, streak, stable pool, key and puzzle id).
- `app/src/test/.../domain/AchievementsTest.kt` (5 tests: empty state, unlock rules, capped display, unlock once, newly unlocked filter).
- `app/src/test/.../data/progress/CompletionStoreTest.kt` (5 tests: idempotent add, newest first with all sources, separator-safe title, empty file, one daily result per key).

## 3. Decisions made in this phase

- **Daily pool:** 30 of the 100 classic levels, taken in a fixed deterministic shuffle order, so the cycle repeats monthly and no extra assets or licences are needed (`DOCUMENTATION_REVIEW.md` open question 5). The puzzle of a date is chosen by `floorMod(localEpochDay, 30)`.
- **Challenge identity:** `v1:<yyyy-MM-dd>` from `DailySelector`. The session puzzle id is `daily-v1-<date>`, so a session from another date is never resumed. The shuffle seed is derived from the date, so the tray order also differs each day.
- **One daily result per date:** `daily.txt` keeps the first result, and the gallery completion id for a daily puzzle is the challenge key without a timestamp. "Play again" can therefore not create a second gallery item.
- **Classic replay** still adds a gallery item per completion, with the time of that run.
- **Gallery source of truth:** the completion record stores title, image reference and whether it is an asset or a file, so the gallery does not need the catalog. A deleted custom photo shows "Image removed" instead of a broken card.
- **Achievements:** First Finish, Puzzle Explorer (10), Century Club (100), Photo Creator, Daily Habit, Three in a Row (3-day streak), Piece Master (144+ pieces), Star Collector (50 stars). `isUnlocked` is derived from progress; the store keeps the first unlock time, so a restart cannot unlock twice.
- **Streak:** consecutive completed daily dates ending today, or yesterday when today is not played yet.
- **Storage:** text files with atomic writes, same reason as Phases 3 and 4 (no Room compiler for Kotlin 2.4.21). `DATABASE.md` keeps the Room target and the migration plan.

## 4. Checks run and results

Command: `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest :app:assembleDebug`

- App unit tests: 45, 0 failures (27 from earlier phases plus 18 new).
- Debug APK builds and installs on `emulator-5554`.
- Device checks (screenshots in `screenshots/phase5/`):
  - Home shows the Daily Challenge card with source, pieces, streak, then "Done" and the time after the daily is finished.
  - Daily screen: "Monday, December 28, 2026", today's image, "Nature & Landscapes - L1 - 12 pieces", streak, "Play again", weekly strip with today marked.
  - Daily puzzle completed (12 pieces, 3 stars); celebration shown; the result is written once.
  - Gallery: 4 items (3 classic, 1 daily) with image, title, pieces, time, source and date; filters All/Classic/Custom/Daily; detail dialog with image, source, pieces, time, stars and completion date.
  - Achievements: 2 of 8 unlocked (First Finish, Daily Habit) with dates; others show progress 4/10, 4/100, 0/1, 1/3.
  - After a force-stop and restart the gallery, achievements and daily state are unchanged.
  - App files after the checks: `completions.txt` (4 records), `daily.txt` (1 record), `achievements.txt` (2 unlocks), `level_progress.txt` (3 levels) - consistent with the screens.
- Phase 5 blurs one unconfirmed observation: after the completion dialog, taps on the app were ignored once until the app restarted; two attempts to reproduce it (extra taps on the dialog, then a normal completion) did not repeat it. The device also dropped some single taps during the session. Not fixed, needs a closer look in Phase 6.

## 5. Known issues and risks

- **Custom gallery item not seen on the device.** The custom completion writes a `CUSTOM` record with the photo file name, and the store test covers it, but the photo picker did not open on the last attempt, so no custom card was viewed.
- Daily screen has no "Play" button when the device date is changed while the screen is open; it refreshes on resume.
- The daily pool repeats every 30 days by design.
- Piece Master needs a 144-piece puzzle; the device cap for classic levels is 144, so it is reachable but not yet earned in tests.
- Streak uses the local date only; changing the device date can inflate it. No rewards are tied to it.
- Room is still not used; the text files are the Phase 3/4/5 substitute.

## 6. Git

No commit. The working tree is uncommitted on `main`, as the owner asked.

## 7. Approval request

Please approve Phase 5, or list fixes. After approval I can start Phase 6 (polish and performance) as written in `TASKS.md`.
