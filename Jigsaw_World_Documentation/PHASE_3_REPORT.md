# PHASE_3_REPORT.md - Classic 100-Level Experience

**Date:** 27 December 2026
**Status:** Built and tested on a device (LDPlayer, Android 9 / API 28). At the approval gate. Phase 4 has not started.

## 1. Scope completed

From `TASKS.md` Phase 3:
- Licensed classic image set for 100 levels, with a per-image license record.
- Bundled, versioned `catalog.json` manifest, validated at load.
- Collections screen with 10 collections, cover image, progress bar and lock state.
- Collection detail screen with 10 level tiles and the four tile states.
- Gameplay screen with real image pieces, board, tray, timer, hints, preview, pause, restart and completion.
- Active session save and restore, and level completion records.
- Unit and device tests for the new logic.

## 2. Content: 100 images

Source: Wikimedia Commons, from curated "Quality images" and "Featured pictures" categories. Licenses are CC0, public domain, CC BY 2.5/3.0/4.0 and CC BY-SA 2.5/3.0/4.0. No NC or ND files are included. Every image has a record: title, author, license name, license URL, file page and SHA-256.

| Collection | Levels | Source category |
| --- | --- | --- |
| Nature & Landscapes | 1-10 | Quality images of landscapes |
| Animals | 11-20 | Quality images of birds, Featured pictures of birds, Quality images of mammals |
| Ocean & Water | 21-30 | Quality images of seas |
| Cities & Travel | 31-40 | Quality images of streets |
| Food & Treats | 41-50 | Quality images of food |
| Flowers & Gardens | 51-60 | Quality images of flowers |
| Mountains & Snow | 61-70 | Quality images of mountains |
| Art & Patterns | 71-80 | Quality images of paintings |
| Sky & Sunsets | 81-90 | Quality images of sunsets |
| Cozy Home | 91-100 | Quality images of furniture |

Images are 900x675 JPEG at quality 82. The full set is 14 MB. Each collection also has a 480x360 cover.

`DESIGN.md` section 6 changed the proposed theme names (Cars & Vehicles, Space & Universe, Fantasy World, Master Collection) to themes that map to a real Commons category with a clear license. The new list is recorded there.

The license table is `ASSET_LICENSES.md`. It is generated from the same data as the catalog, so the app and the table cannot drift.

## 3. Files added

Content and tools:
- `tools/fetch_classic_images.py` - reproducible fetch, crop, resize, catalog and license table builder. Caches candidates in `tools/.cache/`.
- `app/src/main/assets/catalog.json` - 10 collections, 100 levels, licenses, checksums.
- `app/src/main/assets/classic/<collection>/01..10.jpg` and `cover.jpg` - 110 images.
- `Jigsaw_World_Documentation/ASSET_LICENSES.md` - 100 license rows.

Data and domain:
- `app/src/main/kotlin/com/jigsawworld/app/data/catalog/CatalogModels.kt`
- `.../data/catalog/CatalogRepository.kt` - asset JSON parse and validation.
- `.../data/progress/ProgressStore.kt` - session and level progress files, atomic writes.
- `.../domain/LevelUnlockRules.kt` - unlock rules and `StarRating`.
- `.../JigsawApplication.kt` - manual dependency container.

Feature UI:
- `.../feature/collections/CollectionsViewModel.kt`, `CollectionsScreen.kt`
- `.../feature/collections/CollectionDetailViewModel.kt`, `CollectionDetailScreen.kt`
- `.../feature/gameplay/GameplayViewModel.kt`, `GameplayScreen.kt`, `PieceDrawing.kt`, `TimeFormat.kt`
- `.../feature/home/HomeViewModel.kt`; `HomeScreen.kt` now shows the real continue card.
- `.../ui/components/AssetImage.kt` - sampled asset thumbnails.

Tests:
- `app/src/test/.../domain/LevelUnlockRulesTest.kt`, `StarRatingTest.kt`
- `app/src/test/.../data/progress/ProgressStoreTest.kt`
- `app/src/test/.../feature/gameplay/TimeFormatTest.kt`
- `app/src/androidTest/.../GameplayFlowTest.kt` - plays a whole level on a device.

Other changes:
- `app/build.gradle.kts` now depends on `:core:gameengine`.
- `AndroidManifest.xml` registers `JigsawApplication`.
- `JigsawNavHost.kt` gains `collection/{collectionId}` and `gameplay/{levelId}` routes.
- `NavigationTest.kt` now checks the real Collections list.
- Two owner-pack icons added: `ic_3d_lock.webp`, `ic_3d_play.webp`.

## 4. Decisions made in this phase

- **Room is deferred.** The KSP compiler plugin has no build for Kotlin 2.4.21 (newest KSP is 2.3.16), so Room cannot compile in this toolchain. `ProgressStore` keeps the same data shape in two text files with atomic writes. `DATABASE.md` section 1 records the reason and the migration plan.
- **Catalog validation is strict.** Exactly 10 collections and 100 levels, unique ids and numbers, `pieceCount == rows x columns`, and every level must have a license record and a source. Bad data fails with a clear error instead of a broken screen.
- **Level unlock rule:** level 1 of an open collection is available; each later level opens when the one before it is completed; a collection opens when the previous collection has 5 completed levels.
- **Stars:** 3 stars at 8 s per piece or faster, 2 at 15 s per piece or faster, otherwise 1.
- **Hints never place.** A hint outlines the piece and its target cell, increments the hint count and saves. The engine picks the first unplaced piece in tray order.
- **Finish celebration (28 December 2026).** When the last piece is placed, the panel pops in with a spring scale and fade, three stars appear one by one, and colored confetti falls behind the panel for 9 seconds. The confetti is decorative and uses no extra library.
- **No hint without the Hint button (28 December 2026).** Tapping a tray piece selects it (blue border in the tray only). Touching or dragging a piece does not show its target cell on the board. The target outline appears only after the player taps Hint.
- **Snap and placement** are unchanged from Phase 2: a drop is accepted only on the piece's own cell, within 0.30 cells per axis.
- **Save cadence:** on each accepted placement, on hint, on pause, on restart and when leaving the screen. A completed session is not offered as "continue".
- **Piece drawing:** each piece is drawn by clipping the board's own bitmap to the piece outline in cell space, so tabs show the correct neighbouring pixels with no extra bitmaps.

## 5. Checks run and results

Command: `./gradlew :core:gameengine:test :app:testDebugUnitTest :app:assembleDebug :app:connectedDebugAndroidTest`

- Engine unit tests: 42, 0 failures (unchanged).
- App unit tests: 16, 0 failures (unlock rules, star rating, time format, progress store round trip, corrupt data, best time and attempts).
- Instrumented tests on LDPlayer (API 28): 3, 0 failures. `GameplayFlowTest` clears saved progress, opens level 1, places all 12 pieces with the tap-to-place path, sees "Puzzle complete!", goes Home and sees "1 of 100 levels complete". `NavigationTest` checks the five tabs and the real collections list.
- I looked at the screenshots above: the collections list, level tiles with lock states, the tray pieces with correct tabs and image regions, six placed pieces that interlock with no gaps, and the completion panel with the real time and 3 stars.
- Debug APK builds: 27.7 MB.

Screenshots (`screenshots/phase3/`):
- `01-home.png` - home with real continue state.
- `02-collections.png` - 10 collections, progress, lock states.
- `03-levels.png` - Nature & Landscapes, 10 tiles, one open and nine locked.
- `05-gameplay.png`, `06-gameplay-open.png` - board and tray with real pieces.
- `08-gameplay-progress.png` - 6 of 12 pieces placed, timer running.
- `07-complete.png` - completion panel with time and stars.
- `preview-*.png` - half-size copies for review.

## 6. Not verified, known issues and risks

- **Drag from tray to board is not verified on a device.** Only the tap-to-place path was exercised programmatically. Drag, the floating piece overlay and the drop tolerance need a manual check.
- **Gesture conflict risk:** the tray drag handler competes with the tray's horizontal scroll. This is the main interaction risk to test.

**Update, 27 December 2026:** both points are now closed. The drag drop math was wrong (it subtracted a whole-board offset), so every drag was rejected. The fix is in `GameplayScreen.kt`; the dragged piece now draws at board scale, and a full 12-piece level was completed on the device by drag only. `GameplayFlowTest.dragFromTrayPlacesPieceOnItsCell` covers it.
- **Content curation:** every image is licensed, distinct and large enough, but a few are weak for a premium puzzle (a feather close-up in Animals, a market still life as a Cities cover). A review pass or a hand-picked list would raise quality.
- **Titles** come from Commons file names, cleaned to a short form. Some are still in other languages or contain catalogue words.
- **Board fits the screen with no zoom**, per rules. On a 144-piece level the cells are small; check readability.
- **The completion panel covers the finished board.** It shows the image, but a short reveal moment before the panel would be better.
- **No sound yet** (Phase 6), no settings screen, no daily challenge, no gallery, no achievements (Phases 5).
- **API 36 boot is still unverified:** the AVD `jigsaw_pixel` cannot start because the Android Emulator hypervisor driver is not installed. All device checks used LDPlayer API 28.
- `tools/.cache/` holds the fetched candidate lists (about 200 KB) and is only needed to rebuild content.

## 7. Gate

Owner decisions requested:
1. Approve Phase 3, or list changes to it.
2. Check drag-and-drop by hand on a device, or approve a follow-up that adds a drag test and gesture tuning.
3. Approve the content set as it is, or ask for a curated replacement list.
4. Create the first Git commit (`Phase 1: project shell`, `Phase 2: engine`, `Phase 3: classic levels`), or keep the tree uncommitted.
