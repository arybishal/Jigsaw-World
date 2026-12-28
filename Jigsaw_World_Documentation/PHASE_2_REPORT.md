# PHASE_2_REPORT.md - Puzzle Engine Report (partial Phase 2)

**Date:** 27 December 2026
**Status:** Engine core complete and tested. Gesture prototype and real image decode are not started. Phase 3 has not started.

## 1. Scope completed

From `TASKS.md` Phase 2:
- Pure Kotlin puzzle models: configuration, grid, pieces, edges, progress.
- Deterministic grid generation for every supported count.
- True interlocking tab/blank edge geometry, generated once per shared boundary.
- Deterministic shuffle and tray order.
- Placement validation and snap tolerance.
- Session snapshot serialization and restore validation.
- Source-image rectangle (segmentation) math, including tab bleed.
- Daily selection rule and challenge key.
- 42 unit tests.

The engine has no Android, Compose, Room or DataStore dependency. It lives in `:core:gameengine` as a JVM library.

## 2. Files added

Engine (`core/gameengine/src/main/kotlin/com/jigsawworld/gameengine/`):
- `geometry/Geometry.kt` - Vec2, Rect, PixelRect.
- `geometry/PathCommand.kt` - platform-neutral path, reverse, sampling.
- `geometry/PuzzleGeometry.kt` - piece, edge and geometry types.
- `geometry/JigsawGeometryFactory.kt` - tab/blank generation and piece outlines.
- `grid/Grid.kt` - grid, factor rule, preset counts.
- `model/PuzzleConfig.kt` - puzzle identity, source type, seed.
- `random/SplitMix64.kt` - fixed deterministic generator.
- `shuffle/DeterministicShuffle.kt` - seeded tray order.
- `session/PuzzleProgress.kt` - immutable progress, drop rules, hint target.
- `session/SessionSnapshot.kt` - versioned save/restore format.
- `image/ImageSegmentation.kt` - piece to source-pixel mapping.
- `daily/DailySelector.kt` - date to pool index, challenge key.

Tests (`core/gameengine/src/test/kotlin/com/jigsawworld/gameengine/`):
- `grid/GridFactoryTest.kt`
- `geometry/GeometryComplementarityTest.kt`
- `geometry/GeometryRenderTest.kt`
- `shuffle/DeterministicShuffleTest.kt`
- `session/PlacementTest.kt`
- `session/SessionSnapshotTest.kt`
- `image/ImageSegmentationTest.kt`
- `daily/DailySelectorTest.kt`

Evidence:
- `screenshots/phase2/geometry-board.png` - rendered 4x4 board, seed 20261227.

## 3. Key decisions made in this phase

- **Edges are generated in cell space and reversed for the neighbour.** The exact same control points are used in the opposite order, so complementarity is exact, not approximate.
- **Tab size is capped.** Head radius is 0.5 x tab size and neck length 0.3 x tab size, so a tab sticks out by at most 1.3 x 0.22 = 0.286 cells. That stays under the 0.30 snap tolerance, per GAME_ENGINE.md.
- **The piece's own target is the only valid cell.** A drop near another empty cell never places the piece.
- **Snap tolerance is a box, not a circle:** |dx| and |dy| must each be at most 0.30 cells, plus a 1e-9 floating-point epsilon. GAME_ENGINE.md is updated by this sentence if the circle wording is preferred later.
- **Progress is immutable.** Every placement returns a new `PuzzleProgress`. Completion is a status change, and a completed puzzle rejects further drops.
- **Snapshot format is versioned text**, owned by the engine, with strict validation. Bad input returns a typed failure, never an exception to the caller.
- **Daily selection** is `floorMod(epochDay, poolSize)`. The challenge key is `v<catalogVersion>:<isoDate>`, so a catalog bump cannot double-count an old completion.

## 4. Checks run and results

Command: `./gradlew :core:gameengine:test :app:assembleDebug`

Result: **BUILD SUCCESSFUL**. **42 tests, 0 failures, 0 errors.**
- Geometry complementarity: every internal vertical and horizontal edge sampled and compared point by point in reverse order.
- All internal edges contain curves; no plain straight internal cuts.
- Every piece outline is closed and continuous.
- Tabs stay within 0.30 cells of their piece.
- Same seed rebuilds identical geometry; different seeds differ.
- All custom presets produce rows x columns equal to the requested count.
- Placement: exact boundary accepted, 0.31 rejected, wrong cell rejected, duplicate rejected, paused rejected, completion locks.
- Snapshot: round trip, single-line output, malformed input rejected, duplicate and out-of-range placed ids rejected.
- Segmentation: bleed, clipping and full coverage for every piece.
- Daily: repeatable per date, in range, cycles, key stable per catalog version.

Visual check: `geometry-board.png` shows a 4x4 board with interlocking pieces. I looked at it: tabs and blanks meet with no visible gaps, and no overlaps. The render uses the same outline data the app will draw.

## 5. Not done yet in Phase 2

- Real image decoding and normalization (EXIF, crop, downscale). The engine computes the source rectangle; the Android image pipeline is still to build.
- The drag/drop gesture prototype on a device.
- Rendering with real piece bitmaps instead of flat fills.
- Tray virtualization for 144 and 256 pieces.

These are the remaining Phase 2 acceptance items. Phase 3 work has not started.

## 6. Notes and risks

- Tab size is visually small at 4x4 because the cap protects snapping. Check the look with real images before tuning. The `TAB_SIZE_MIN/MAX` constants are the only place to change it.
- `SessionSnapshot` values are newline-free but not escaped; `puzzleId` and `imageRef` are validated, not encoded. Keep generated values free of newlines.
- The render test writes a PNG into `build/`, so it is evidence only and never ships.
- No placeholder or mock gameplay exists. Nothing claims to work that does not.

## 7. Gate

Owner decisions requested:
1. Continue Phase 2 with the Android image pipeline and an on-device drag/drop prototype, or move to Phase 3 content first.
2. Approve the snap tolerance as a box (0.30 cells per axis).
3. Create the first Git commit, or keep the working tree uncommitted.
