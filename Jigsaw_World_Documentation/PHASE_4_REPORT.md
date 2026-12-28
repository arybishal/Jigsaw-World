# PHASE_4_REPORT.md - Custom Photo Puzzles

**Date:** 27 December 2026
**Status:** Built and tested on a device (LDPlayer, Android 9 / API 28). At the approval gate. Phase 5 has not started.

## 1. Scope completed

From `TASKS.md` Phase 4:
- Android Photo Picker import, with no storage permission.
- Orientation read, center crop to the 4:3 board and downscale.
- Piece presets 9, 16, 36, 64, 100, 144 and 256, limited by device memory class.
- Private normalized image and thumbnail in app storage.
- Custom puzzle list, play and delete.
- The gameplay screen now opens both classic levels and custom puzzles.

## 2. Files added

Photo data:
- `app/src/main/kotlin/com/jigsawworld/app/data/photo/PhotoCropper.kt` - pure crop, scale and sample math.
- `.../data/photo/PhotoImporter.kt` - decode, EXIF orientation, 4:3 crop, JPEG write, thumbnail.
- `.../data/photo/CustomPuzzleStore.kt` - `meta.json` records, atomic writes, file delete.

Domain:
- `.../domain/DeviceCapability.kt` - piece limit from the device memory class.

Feature:
- `.../feature/photos/MyPhotosViewModel.kt`
- `.../feature/photos/MyPhotosScreen.kt` - list, empty state, picker button, create dialog, delete dialog.
- `.../feature/gameplay/PuzzleTarget.kt` - `Classic` or `Custom` target for the gameplay screen.

Changed:
- `GameplayViewModel.kt` and `GameplayScreen.kt` take a `PuzzleTarget`. Custom puzzles load their private file, save the same session format and mark the puzzle as played on completion. Classic behaviour is unchanged.
- `JigsawApplication.kt` - container adds the photo directory, `CustomPuzzleStore`, `PhotoImporter` and the piece limit.
- `JigsawNavHost.kt` - new route `custom_play/{customPuzzleId}`; My Photos opens it.
- `strings.xml`, `NavigationTest.kt` (My Photos assertions), `libs.versions.toml`, `app/build.gradle.kts` (ExifInterface 1.4.2).

Tests:
- `app/src/test/.../data/photo/PhotoCropperTest.kt` (8 tests)
- `app/src/test/.../domain/DeviceCapabilityTest.kt` (3 tests)
- `app/src/androidTest/.../CustomPhotoTest.kt` (3 device tests)

## 3. Decisions made in this phase

- **Photo Picker only.** `ActivityResultContracts.PickVisualMedia` with `ImageOnly`. No `READ_EXTERNAL_STORAGE` or `READ_MEDIA_IMAGES` in the manifest. On Android 9 the AndroidX backport opens the system document picker.
- **One copy of each photo.** The picked image is decoded once, cropped to 4:3 in the centre, scaled to at most 1440x1080, and written as JPEG quality 88. A 320x240 thumbnail is written next to it. Both use an opaque UUID file name. The app never reads the original again.
- **Hard limits:** photos with a short side under 320 px are rejected with a clear message. Decoding uses a power-of-two sample factor so the bitmap stays near 2048 px on the long side. `OutOfMemoryError` becomes a decode failure, not a crash.
- **Memory-class rule:** 256 pieces is offered only when the device memory class is at least 256 MB; otherwise the maximum is 144. The create dialog says so when a limit applies.
- **Records stay in a text file** (`meta.json`, versioned, atomic write) for the same KSP/Room reason as Phase 3. `DATABASE.md` already records the migration plan.
- **Custom puzzle identity:** id is a UUID, puzzle id for the session is `custom-<uuid>`, and the shuffle seed is `createdAt * 31 + id.hashCode`, so a puzzle rebuilds the same way after restart.
- **Delete removes both files and the record**, and clears an active session that belongs to that puzzle. Completion records are Phase 5 and are not touched.
- **Preparation for the gallery:** a finished custom puzzle updates `lastPlayedAtEpochMillis` but writes no completion record yet.

## 4. Checks run and results

Command: `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:connectedDebugAndroidTest`

- Unit tests: 27, 0 failures (crop math, sample size, capability limits, unlock rules, stars, time format, progress store).
- Device tests: 6, 0 failures. New: import 1600x1200 photo gives a 1440x1080 image and a 320x240 thumbnail; a 200x160 photo fails with `TOO_SMALL` and writes no files; store add, mark played and delete removes both files.
- Debug APK builds.

Manual device check on LDPlayer (screenshots in `screenshots/phase4/`):
- `01-my-photos-empty.png` - empty state with the privacy line.
- `02-create-dialog.png` - system photo picker to create dialog: preview, crop note, piece chips 9 to 144, limit note, Create.
- `03-custom-gameplay.png` - 36-piece puzzle from the imported photo: title "My photo 1", tray with 36 pieces from the private copy.
- `04-my-photos-list.png` - list card with thumbnail, "36 pieces - Dec 27, 2026".
- `05-delete-dialog.png`, `06-after-delete.png` - delete confirmation, then the empty state.
- After delete, `files/custom/` held only `meta.json` with an empty list, so both image files were removed.

## 5. Not verified, known issues and risks

- **EXIF rotation has no automated test.** The code handles all eight orientation values, but only upright photos were imported. A rotated photo should be checked by hand.
- **No photo picker run on Android 13 or newer.** This device uses the backport. On newer Android the system picker looks different but returns the same content URI.
- **Huge photos** (for example 100 MP) are sampled down before decoding, but the worst case was not measured on a low-memory phone.
- **256 pieces is untested** on a high-memory device, because the test device is limited to 144.
- **Puzzle names are automatic** ("My photo 1", "My photo 2"). Rename is not in MVP.
- **No completion record yet** for custom puzzles, so the Gallery (Phase 5) has nothing to show from this phase.
- **Drag from tray to board is still unverified** (carried from Phase 3). **Closed on 27 December 2026:** see the follow-up section below.
- The delete dialog button needed an exact tap during the manual check; the accessibility tree of dialogs is fine, but I did not re-test it with TalkBack.

## 6. Follow-up fix, 27 December 2026

A device walkthrough of all phases found one real bug: dragging a piece from the tray could never place it, because the drop position subtracted the piece's board position (`bounds.minX`) instead of only its tab overhang. Every drop was rejected as too far from the target.

Changes:
- `GameplayScreen.kt` - the drop position now converts the drag box to cell units and removes only the piece's own cell. The floating piece draws at board scale, so it lines up with the cells.
- `GameplayFlowTest.kt` - new test `dragFromTrayPlacesPieceOnItsCell` drags the first tray piece to its own cell and expects "1 of 12 pieces placed".

Result: a full 12-piece level was completed on the device by drag only ("12 pieces in 02:53 - 2 stars"), then "Next level" opened level 2. Screenshots: `screenshots/phase4/07-drag-placement.png`, `08-drag-complete.png`.

Test counts now: 27 unit tests, 7 device tests, all pass.

## 7. Gate

Owner decisions requested:
1. Approve Phase 4, or list changes.
2. Approve Phase 5 next (daily challenge, gallery, achievements), or ask for a fix pass on Phases 2 to 4 first.
3. Check drag-and-drop and a rotated photo by hand, or approve a follow-up for both.
4. Create Git commits now (`Phase 1`, `Phase 2`, `Phase 3`, `Phase 4`), or keep the tree uncommitted.
