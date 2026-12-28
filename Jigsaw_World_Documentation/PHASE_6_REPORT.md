# PHASE_6_REPORT.md - Drag, Snap and Large-Piece Memory

**Date:** 28 December 2026
**Status:** Drag and snap tuning done, large-piece memory measured. At the approval gate. Sound, haptics, reduced motion, device-size validation and the accessibility review are not started.

## 1. Scope completed

From `TASKS.md` Phase 6, this step covers two items only:
- Tune drag threshold, snapping and gesture arbitration.
- Check memory in 144 and 256-piece modes.

## 2. Files changed

Engine (`:core:gameengine`):
- `.../session/SnapTolerance.kt` (new) - snap tolerance policy. Base 0.30 cell, minimum 12dp of finger error, cap 0.45 cell.
- `.../session/PuzzleProgress.kt` - `tryPlace` takes `toleranceCells` (default stays 0.30). Values above the cap are clamped. `SNAP_TOLERANCE_FACTOR` now reads the base from `SnapTolerance`.
- `src/test/.../session/SnapToleranceTest.kt` (new) - 7 tests for the policy and the drop rule.

App:
- `.../feature/gameplay/GameplayScreen.kt`
  - Drag starts after the system touch slop, and only when the movement is more vertical than horizontal. A horizontal move is left to the tray, so the tray still scrolls when the finger starts on a piece.
  - The floating piece keeps the grab offset. It no longer jumps to centre on the finger at drag start.
  - Snap tolerance comes from the board cell size in pixels (`SnapTolerance.cellsFor`).
  - Piece bounds are computed once per geometry, not on each draw.
  - All placed pieces are drawn with one image draw and one cached clipped path, instead of one image draw per piece.
  - The last placed piece gets a short outline flash (260 ms) as snap feedback.
  - Tray pieces are centred in their box, so grab offsets and the floating piece use the same centre.
- `.../feature/gameplay/PieceDrawing.kt` - `PlacedPathCache` for the placed-piece path.
- `.../feature/gameplay/GameplayViewModel.kt` - `onDrop` takes the tolerance, `lastPlacedPieceId` state for the flash, tap-to-place uses the base tolerance.

Docs:
- `GAME_ENGINE.md` section 8 records the final tolerance policy and the drag ownership rule.
- `TASKS.md` Phase 6 status line.

## 3. Tests run

Command:
`./gradlew :core:gameengine:test :app:testDebugUnitTest :app:assembleDebug --no-daemon`

Result: BUILD SUCCESSFUL.
- Engine: 49 tests, 0 failures (42 before plus 7 new).
- App: 43 unit tests, 0 failures.
- Debug APK builds and installs on the LDPlayer device (Android 9, API 28).

## 4. Memory check

Device: LDPlayer, 1080x1920, density 320, Android 9 (API 28).
Method: open a 144-piece puzzle and a 256-piece puzzle, wait for the board, then read `adb shell dumpsys meminfo com.jigsawworld.app`.
Puzzle images: 1440x1080 JPEG, made from a bundled asset. The 144 and 256 test records were made with app-private test data, not the Photo Picker. They were removed after the test.

| Mode | Total PSS | App summary |
| --- | --- | --- |
| 144 pieces, board open | 91-94 MB | Java heap about 13 MB, native heap about 15 MB |
| 256 pieces, board open | 97 MB | Java heap about 14 MB, native heap about 16 MB |

The test gates are 192 MB for 144 pieces and 256 MB for 256 pieces (`TESTING.md`). Both modes are well below the gate on this device. The bitmap is one 1440x1080 image (about 6 MB), and the geometry, paths and tray costs do not grow with the number of placed pieces.

## 5. Device checks

- Drag from the tray to the board places a piece. Evidence: "1 of 256 pieces placed" on a 256-piece puzzle.
- A wrong drop shows "That piece does not fit there. It went back to the tray." and the piece returns to the tray.
- A horizontal swipe that starts on a tray piece scrolls the tray and does not start a piece drag. The drag code logged no drag start for that gesture.
- Snap tolerance at 256 pieces accepted a drop close to the cell centre, and rejected a drop further from the cell with the red message. Both outcomes were seen on the same puzzle.

Screenshots: `Jigsaw_World_Documentation/screenshots/phase6/`
- `gameplay_256.png` - 256-piece board and tray.
- `tray_scrolled.png` - tray after a horizontal swipe that started on a piece.
- `wrong_drop_feedback.png` - rejection message after a drop outside the tolerance.

## 6. Known issues and limits

- **Frame timing was not measured.** I did not run `dumpsys gfxinfo` or a frame-timing test, so "no blocking jank" is not proven. The render work is lower (one image draw for all placed pieces, cached bounds), but that is a code change, not a measurement.
- **Automated drag is sensitive to the injected swipe.** `adb shell input swipe` releases a few pixels before the requested end point. When that point fell near the 0.45-cell edge, the drop was rejected. This is the test tool, not the app, but it shows the tolerance edge is close at 256 pieces on this screen size.
- **Emulator use stopped early.** Another app came to the foreground on the shared emulator during the checks, so I stopped sending input.
- **Not done in this step:** sound, haptics, reduced motion, small/large phone and tablet layouts, accessibility review, and lifecycle data-loss tests.
- The 256-piece limit is still gated by `ActivityManager.memoryClass` at 256 MB. This device accepted the 256 test record because the record was written directly; the normal Photo Picker path still hides 256 on a low-memory device.

## 7. Gate

I ask the owner to approve this Phase 6 step. The next Phase 6 items are sound, haptics, reduced motion, device-size validation and accessibility. No commit was made.
