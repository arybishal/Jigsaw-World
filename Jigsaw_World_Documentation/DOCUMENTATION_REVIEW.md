# DOCUMENTATION_REVIEW.md - Phase 0 Report

**Date:** 27 December 2026
**Author:** Coding agent
**Status:** Phase 0 documentation complete. **Implementation has not started.**

## 1. Repository facts (inspected, not assumed)

Facts found by direct inspection of `D:\Webapp\jigsaw`:

- The folder contains only `Jigsaw_World_Documentation/` and `.freebuff/` (tool metadata).
- There is no `.git` directory. `git status` fails with "not a git repository".
- There are no Gradle files (`settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, wrapper).
- There is no `app/` module, no `src/` tree, no Kotlin source, no `AndroidManifest.xml`.
- There are no assets, no tests, no CI configuration, no signing configuration.
- There is no existing package name, application ID, min/target SDK, or build variant.

Conclusion: **Jigsaw World is a new project.** There is no working code, no existing architecture and no constraint to preserve. All build, module and naming decisions below are proposals for Phase 1 and each needs owner sign-off.

Assumptions used in the documents (to be confirmed):
- Application ID proposal: `com.jigsawworld.app` (placeholder, easy to change before the first release).
- Single developer, Windows development host, Android Studio with a local emulator plus at least one physical device.
- English-only UI for MVP. Strings still go into resources so translation is possible later.

## 2. Documents created or updated

| Document | Action | Content added in this pass |
|---|---|---|
| `DESIGN.md` | Updated | Locked interaction decisions, clarified classic vs custom piece counts, image crop rule |
| `UI_DESIGN.md` | Updated | Textual wireframes for all 11 screens, UI state model, accessibility rules |
| `ARCHITECTURE.md` | Updated | Repository fact, module decision (`:app` + `:core:gameengine`), version reference |
| `GAME_ENGINE.md` | Updated | Explicit contour choice (true tab/blank), edge model, grid factor rule, count handling, snap tolerance, no-zoom decision |
| `DATABASE.md` | Updated | Catalog in assets decision, normalized placements, completion transaction and idempotency, reset semantics, data ownership |
| `RULES.md` | Updated | Piece-count rule, fit-to-screen/no-undo rule, rotation wording strengthened |
| `TASKS.md` | Updated | Phase 0 status and repository finding |
| `TESTING.md` | Updated | Measurable release gates |
| `README.md` | Updated | Repository state and review doc entry |
| `DOCUMENTATION_REVIEW.md` | Created | This report |

`CODING_AGENT_PROMPT.md` was not changed. It is the assignment brief.

No file outside `Jigsaw_World_Documentation/` was created or modified.

## 3. Architecture decisions and rationale

1. **Two Gradle modules, not thirteen.** `:core:gameengine` is a pure Kotlin JVM library; `:app` holds the Android app with package-by-feature inside. This guarantees the engine cannot depend on Compose or Android, which the brief requires, at low build cost for a new one-developer project. More modules only when a measured problem exists.
2. **True interlocking tab/blank contours (option A).** It matches player expectation of a jigsaw and is fully testable for complementarity. Rectangular tiles are explicitly forbidden.
3. **Edges generated once per shared boundary, used with opposite polarity.** Exact complementarity by construction, then verified by a sampled-point unit test.
4. **Deterministic seeded generation.** Grid, tab shapes, tab polarity and shuffle all derive from one session seed stored in the session row. Resume reproduces the same board.
5. **Normalized board coordinates.** Geometry is resolution independent; one transform maps to pixels. Hit testing and snapping use the same model.
6. **No rotation, no zoom, no pan, no undo in MVP.** Each removed control removes a whole class of gesture conflicts and geometry bugs. Re-adding zoom later requires an architecture document change first.
7. **Custom-photo counts are presets only; classic counts are per level.** Two separate concepts that were easy to confuse, now stated in DESIGN, GAME_ENGINE and RULES.
8. **Catalog in versioned JSON assets, progress in Room.** Content updates do not need schema migrations. Orphaned progress is handled by validation instead of foreign keys.
9. **Normalized placement child table instead of a JSON blob.** Small writes per placement; duplicate placement blocked by primary key. Tray order stays JSON because it is never queried.
10. **One atomic, idempotent completion transaction** keyed by `completionId = sessionId`, with achievements, unlock, daily and gallery writes inside it. Completion UI renders only after the transaction succeeds.
11. **Manual dependency injection with a small app container.** Avoids coupling the build to a DI framework version while the toolchain is still settling. Swappable later without touching the engine.
12. **Fit-to-screen board, portrait primary.** Landscape is not a release target for MVP; it must at least not crash.

## 4. Cross-document consistency audit

| Check | Result | Where enforced |
|---|---|---|
| No rotation anywhere | Pass. No rotation field, control, gesture or test hint remains. RULES 4, GAME_ENGINE 4.3, DESIGN 9. | `RULES.md`, `GAME_ENGINE.md`, `DESIGN.md`, `UI_DESIGN.md`, `TESTING.md` |
| Bottom tray is the only MVP piece source | Pass. "Scatter" wording removed; board holds placed pieces only. | `DESIGN.md` 9, `UI_DESIGN.md` 11.4, `GAME_ENGINE.md` 2 and 9 |
| 100 unique licensed classic images | Pass. Uniqueness and license record are release gates with a 100/100 count. | `DESIGN.md` 6, `RULES.md` asset rules, `TESTING.md` 10 |
| Daily challenge offline and date-stable | Pass. Deterministic selection from a bundled pool, stored `challengeKey`, timezone rule, duplicate-claim guard. | `GAME_ENGINE.md` 13, `DATABASE.md` 2 and 6, `UI_DESIGN.md` 11.6 |
| Custom photos remain local | Pass. Photo Picker, app-private copy, no network, no share, no export in MVP. | `RULES.md`, `ARCHITECTURE.md` 10, `DATABASE.md` 7, `UI_DESIGN.md` 11.5 |
| Supported piece counts consistent | Pass. Custom presets 9/16/36/64/100/144/256 in README, DESIGN, GAME_ENGINE, RULES. Classic counts 12/24/36/48/72/100/144 in DESIGN and GAME_ENGINE, with the difference explained. | `DESIGN.md` 7, `GAME_ENGINE.md` 3, `RULES.md` 5a |
| Session state restorable | Pass. Persisted fields listed; transient pointer and animation state excluded; normalized placements plus tray JSON with validation. | `GAME_ENGINE.md` 11, `DATABASE.md` 2 and 6 |
| Completion, gallery, unlock, achievements transactional | Pass. One transaction, idempotency guard, `INSERT OR IGNORE`, best-time merge rules. | `DATABASE.md` 6, `TESTING.md` 3 |
| No implementation authorized | Pass. No source, build or dependency change was made. | This report, section 9 |

One earlier tension was resolved rather than papered over: `GAME_ENGINE.md` used to leave the contour choice open ("must document whether A or B") and `DESIGN.md` mixed custom presets with classic counts. Both are now decided and stated once, in one place, with the others pointing to it.

## 5. Open questions for the owner

Each item has a recommended default, so work can start without an answer.

1. **Classic image sourcing.** Recommended default: public-domain or CC0 sources (Unsplash license, Pexels, Wikimedia Commons PD, NASA for space), cropped to 4:3 or 3:4, 1600x1200 class full image plus a 480px thumbnail. Question: does the owner want a specific library, purchased set or commissioned art?
2. **Attribution.** CC0 and the Unsplash license need no in-app credit, but CC BY does. Recommended default: prefer licenses that need no attribution, and still keep an in-app credits screen for safety. Confirm.
3. **Star criteria.** Recommended default: 3 stars for no hints, 2 for one or two hints, 1 for three or more. Time plays no part. Confirm or replace.
4. **Hint allowance.** Recommended default: 3 hints per puzzle, refilled per attempt, unlimited for the first 10 levels to teach the mechanic. Confirm.
5. **Daily pool and cycle.** Recommended default: the daily pool reuses 30 of the 100 classic images (no extra assets, no extra licensing), chosen by `dayOfEpoch % poolSize`, so the cycle repeats monthly. Confirm whether daily challenges may reuse classic images or need their own set.
6. **256-piece gating threshold.** Recommended default: enable 256 only when `ActivityManager.memoryClass >= 256` and the device reports at least 4GB total RAM. Confirm after Phase 2 measurements.
7. **Unlock rule.** Recommended default: a level unlocks when the previous level in its collection is complete; collection 1 is always open; later collections open after any 5 classic completions. Confirm.
8. **Landscape.** Recommended default: portrait only (`screenOrientation="portrait"`), and tablets also portrait. Confirm; this affects the device matrix.
9. **App identity.** Application ID, version name `1.0.0`, app icon and brand assets are not defined yet. Needed before Phase 7, not before Phase 1.
10. **Third-party engine/rendering library.** Recommended default: none. Pure Kotlin geometry plus Compose `Canvas`/`drawWithCache`. No physics or game engine dependency is justified for this design.

## 6. Dependency and version recommendations (research only; no Gradle file was edited)

Checked against official Android and Kotlin sources on 27 December 2026. Re-verify at the start of Phase 1.

**Phase 1 update:** the project now uses the cached local toolchain: Gradle 9.6.0, AGP 9.5.3, Kotlin 2.4.21, compileSdk 37.2, Compose BOM 2026.12.00, navigation-compose 2.10.2, activity-compose 1.13.1, lifecycle 2.11.1, core-ktx 1.20.0. Reason: AGP 9.6.0 needs Gradle 9.9.3, which is not installed on the build machine. See `PHASE_1_REPORT.md` section 3. AGP 9 has built-in Kotlin, so the `org.jetbrains.kotlin.android` plugin is not applied.

| Item | Recommended version | Source note |
|---|---|---|
| Android Gradle Plugin | 9.6.0 (stable) | Requires Gradle 9.9.3, JDK 17, defaults to KGP 2.5.0; supports up to API 37 |
| Gradle | 9.9.3 | Minimum and default for AGP 9.6.0 |
| JDK | 17 | AGP 9.6.0 default toolchain |
| Kotlin | 2.5.0 (stable, 2 Dec 2026) | In support until June 2028 |
| KSP | Matching Kotlin 2.5.0 | Required for Room; confirm the exact stable KSP version at Phase 1 |
| Compose BOM | 2026.12.00 (stable) | Needs Kotlin 2.2+ and `compileSdk` 37.1 |
| compileSdk | 37.1 | Required by Compose BOM 2026.12.00; needs AGP 9.3.1 or newer |
| targetSdk | 36 | Google Play requires API 36 for new apps and updates since 31 Aug 2026 |
| minSdk | 24 | Covers Android 7.0+; matches Coil 3.7.0's minimum; Photo Picker has a backport |
| androidx.core:core | 1.20.0 | Stable, 16 Dec 2026 |
| androidx.activity:activity-compose | 1.13.1 | Stable, 18 Dec 2026 |
| androidx.lifecycle:* | 2.11.1 | Stable, 16 Dec 2026 (2.12.0 is RC) |
| androidx.navigation:navigation-compose | 2.10.0 | Stable line; confirm at Phase 1 (2.9.0 RC and Navigation 3 are also moving) |
| androidx.room:* | 2.8.5 | Stable, 9 Sep 2026. Room 3.1.0 is still RC; do not adopt for MVP |
| androidx.datastore:datastore-preferences | 1.3.0 | Stable, 16 Dec 2026 |
| Kotlin coroutines | 1.11.x | Stable, used by the engine and repositories |
| kotlinx-serialization-json | 1.13.x | For the catalog manifest and tray order |
| Coil (Compose) | 3.7.0 | Stable, 8 Dec 2026; minSdk 24 |
| JUnit4 | 4.13.2 | Unit tests |
| androidx.test.ext:junit | 1.3.0 | Instrumentation tests |
| androidx.test.espresso:espresso-core | 3.7.0 | Instrumentation tests |
| Compose UI test | From Compose BOM | `ui-test-junit4`, `ui-test-manifest` |
| Room migration test | `androidx.room:room-testing` 2.8.5 | Schema export enabled |

Version constraints that must be honored together:
- Compose BOM 2026.12.00 and `compileSdk 37.1` move together.
- AGP 9.6.0 needs Gradle 9.9.3 and JDK 17; do not drop to an older Gradle.
- KSP version must match the Kotlin version exactly.
- Room 2.8.5 is the stable choice; Room 3 is not yet stable.

## 7. Proposed minimum Android version and device assumptions

- **minSdk 24 (Android 7.0).** Rationale: Android Photo Picker works through the Google Play services backport, so the picker remains available without broad storage permission. Coil 3.7.0 also requires 24.
- **targetSdk 36, compileSdk 37.1.** Meets the current Play requirement and the Compose BOM requirement.
- **Reference devices for the device matrix:**
  - Low: emulator at API 24, 720x1280, 2GB RAM.
  - Mid: physical phone, Android 13–15, 1080x2400, 6–8GB RAM (primary performance device).
  - High: physical phone, current API, 1440x3200.
  - Large: tablet or foldable, 10-inch class, API 34+.
- **Orientation:** portrait primary. Landscape must not crash, but is not a release gate.
- **Storage:** custom photo copy capped at 4096px on the long edge, JPEG quality 92, plus a 512px thumbnail.
- **Permissions:** none for media. No internet permission in the release manifest unless a future feature needs it.

## 8. Risks and mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| Jigsaw contour geometry produces gaps or overlaps at some densities | Visible seams; "fake jigsaw" impression | Generate edges once per boundary; sampled-point complementarity unit test; validate on 3 densities in Phase 2 |
| Gesture conflict between tray horizontal scroll and piece drag | Frustrating, unplayable tray | Explicit pointer ownership: drag activates after a threshold inside a piece; `awaitPointerEventScope` rules; dedicated gesture tests in Phase 2 |
| 256-piece memory or frame-rate failure on mid-range devices | Crash or unplayable mode | Capability gate, lazy tray composition, tiled piece bitmaps, measured memory gate of 256MB; disable 256 when the gate fails |
| Large or corrupt user photos | Crash on import | Bounded decode with `inSampleSize`, downscale, EXIF handling, typed failures with recovery UI, tests for every case |
| 100 licensed images are slow to source and clear | Content blocker for release | Start the asset manifest in Phase 3, one record per level, license recorded at download time; release gate requires 100/100 |
| Completion duplicates grant double rewards | Broken progression and achievements | Idempotent transaction keyed by `completionId = sessionId`, unique constraints, repeated-trigger tests |
| Date/timezone manipulation farms daily completions | Inflated streak | `challengeKey` = local date + catalog version, unique key, completion written once; no rewards tied to replaying |
| Compose/AGP toolchain churn (Compose BOM needs compileSdk 37.1) | Build breakage after upgrade | Versions pinned and verified at Phase 1 start; no automatic dependency updates |
| Photo Picker unavailable on some devices | Custom-photo feature broken | Photo Picker backport via Play services; error state names the requirement; no broad permission fallback in MVP |
| No Git repository yet | No history or rollback for implementation | Initialize Git and a `.gitignore` as the first Phase 1 action, before source files |
| Documentation claims drift from build reality | Misleading docs | Each phase report must reconcile docs; version table in this file updated per phase |

## 9. Asset sourcing and licensing plan

- Allowed sources: public-domain (Wikimedia Commons, NASA, Library of Congress), CC0 (Unsplash license, Pexels license, Pixabay license), or owner-commissioned art with a signed license.
- Not allowed: commercial puzzle-game images, screenshots, watermarked stock, scraped social media photos, images of unclear provenance.
- Per-level manifest record: `levelId`, `title`, `collectionId`, source URL, author, license identifier, license URL, attribution text (if any), download date, original dimensions, crop rectangle, full asset filename, thumbnail filename, SHA-256 checksum.
- Uniqueness check: no two levels share a checksum or a near-duplicate crop of the same source.
- Format: WebP for both full and thumbnail assets to reduce APK size; full image long edge 1600px.
- Verification: a script or a documented manual check confirms 100 records against 100 files, and this is a release gate.
- The credits list should be reachable from Settings if any asset needs attribution.

## 10. Phase 0 acceptance checklist

| Item | Status |
|---|---|
| Repository inspected; no file changed during discovery | Pass |
| Project identified as new (empty of code) | Pass |
| No source, Gradle, asset or dependency change | Pass |
| `DESIGN.md` exists with scope, personas, journeys, 100-level plan, difficulty, non-goals | Pass |
| `UI_DESIGN.md` exists with all 11 textual wireframes | Pass |
| `ARCHITECTURE.md` exists with layers, boundaries, data flow, privacy | Pass |
| `GAME_ENGINE.md` exists with contour choice, geometry, snapping, tray, hints, session, daily determinism | Pass |
| `DATABASE.md` exists with entities, keys, indexes, transactions, files, migrations, reset | Pass |
| `RULES.md` exists with product, engineering, UI, asset and workflow rules | Pass |
| `TASKS.md` exists with phases and acceptance criteria | Pass |
| `TESTING.md` exists with unit to performance tests, device matrix and measurable gates | Pass |
| Cross-document consistency audit complete, contradictions resolved | Pass |
| Open questions recorded with recommended defaults | Pass |
| Dependency recommendations recorded from official sources | Pass |
| Minimum Android version and device assumptions proposed | Pass |
| Asset sourcing and licensing plan recorded | Pass |
| Implementation not started | Pass |
| Owner approval of Phase 0 | **Pending** |

## 11. Statement on implementation

Implementation has not started. No Kotlin source file, Compose screen, engine code, Room code, asset, Gradle file, dependency or build was created or changed. The repository contains documentation only. Phase 1 must not begin until the owner explicitly approves this documentation set.
