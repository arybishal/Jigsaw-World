# GAME_ENGINE.md - Jigsaw Engine Specification

## 1. Purpose
Define a reusable, testable puzzle engine that can power classic levels, daily puzzles and custom-photo puzzles. The engine must be independent from screen composition and should expose state transitions rather than drawing implementation details.

## 2. Locked gameplay rules
- No piece rotation.
- Pieces have a fixed correct orientation.
- Pieces are initially shuffled.
- Available pieces live in a horizontally scrollable bottom tray.
- Player drags a piece from tray to board.
- Correct placement snaps into its target and becomes locked.
- Incorrect placement returns to tray with feedback.
- Completing all pieces completes the puzzle.
- Session state must be recoverable after app restart.

## 3. Puzzle configuration
A `PuzzleConfig` should contain:
- puzzleId
- source type: classic, custom or daily
- image reference
- target board aspect ratio
- rows and columns
- total piece count
- deterministic shuffle seed
- difficulty metadata
- optional source level ID

Piece count presets:
- Custom: 9, 16, 36, 64, 100, 144, 256
- Classic: configured per level, following the progression in DESIGN.md

Grid dimensions must be selected to fit the source image aspect ratio. Do not assume all images are square. For a rectangular grid, rows × columns must equal the requested piece count.

Factor selection rule:
1. List factor pairs `(rows, columns)` of the requested count, with `columns >= rows` for landscape boards and `rows > columns` for portrait boards.
2. Score each pair by `abs((columns / rows) - (boardWidth / boardHeight))`.
3. Pick the lowest score. Ties break toward the lower row count, then the smaller row value.
4. Record the chosen grid in the session, so a resume never re-derives a different grid.

Count handling:
- Custom photo puzzles accept only the presets 9, 16, 36, 64, 100, 144 and 256.
- Classic levels use their own fixed count from the progression in DESIGN.md (12, 24, 36, 48, 72, 100, 144). Classic counts are not restricted to the custom preset list.
- Daily challenges use the count stored in the daily puzzle definition.
- The count is immutable for a session. Changing the count starts a new session.

Images are normalized to 4:3 landscape or 3:4 portrait before piece generation, so every count has a factor pair close to the board ratio. Custom photos use the crop the user confirms.

## 4. Piece geometry
For the first release, implement a clean, reliable jigsaw silhouette system. Each piece should have:
- Unique piece ID.
- Target row and column.
- Target bounds in normalized board coordinates.
- Image source mapping.
- Piece outline/path.
- Neighbor edge descriptors.
- Tray ordering index.
- Placement state.

Adjacent pieces must share complementary edge geometry. Generate each shared edge once and assign complementary forms to its two neighboring pieces to avoid gaps or overlaps.

Use normalized coordinates so geometry scales across screen sizes and densities. Define a stable path representation that can be rendered by the chosen Android drawing API.

### 4.1 Contour decision
**The first release uses option A: true interlocking tab and blank jigsaw contours.**

Rationale:
- A jigsaw game is expected to look and feel like a real jigsaw. Simplified irregular contours read as cut-out tiles, not jigsaw pieces.
- The geometry is deterministic and cheap to compute once per puzzle. Cost is in path construction, not runtime.
- Exact complementarity is provable in tests, so option A gives stronger quality guarantees than option B.

Constraint: never render plain rectangular tiles and call them jigsaw pieces. Every internal edge must have either a tab or a blank.

### 4.2 Edge model
Each internal edge between two neighbors is generated once, then used twice with opposite polarity.

Definitions in normalized board space, where each cell is `1 x 1` before board scaling:
- `edgeOrientation`: HORIZONTAL (between rows) or VERTICAL (between columns).
- `edgeType`: TAB or BLANK. A TAB on the left piece equals a BLANK on the right piece.
- `tabOffset`: position of the tab neck along the edge, in `(0.35, 0.65)` of the edge length. Never at the corner.
- `tabSize`: neck width and head radius as a fraction of the cell edge, in `(0.16, 0.22)`.
- `tabLeans`: signed lean in `(-0.15, 0.15)`, so tabs do not all look identical.

Rules:
- The edge control points are generated from a seeded random stream, once per edge, and stored with the puzzle session seed.
- The two pieces that share an edge build their outline from the same control points. One walks the edge in the forward direction, the other walks the same points in the reverse direction. This makes the curves exactly complementary: no gaps and no overlaps beyond rasterization error.
- Outer board edges are straight, with no tab or blank.
- Tab size must be smaller than half the snap tolerance footprint, so a tab cannot visually cover a neighboring cell's image at the wrong time.
- Contours are cubic Bezier segments, not sampled polygons, so they scale cleanly on all densities. A polygon fallback with a documented error bound is allowed only if path hit testing proves too slow on low-end devices.

Validation rule: for every internal edge, the sampled point set of piece A along the edge must equal the sampled point set of piece B with the opposite orientation within 0.5dp after scaling. This is a unit test, not a manual check.

### 4.3 Motion freedom
The engine has no rotation field and no rotation operation. Piece orientation is a constant. Any UI control that suggests rotation is a defect.

## 5. Image segmentation
- Normalize image orientation using EXIF metadata.
- Fit/crop the source into the puzzle board according to a clearly documented crop policy.
- Keep the displayed reference preview consistent with the exact image crop used for piece generation.
- Each piece must sample the correct region of the normalized source image.
- Avoid visible seams caused by filtering; use a small sampling bleed/overdraw strategy where required.
- Ensure edge pieces have a clean outer boundary.

## 6. Board and coordinate mapping
- Maintain board-local coordinates separately from screen coordinates.
- Convert pointer position into board-local coordinates using the inverse transform.
- Support screen density and board scaling.
- Define hit testing against piece path/bounds.
- Prevent pieces from being placed outside board bounds.
- The MVP board is fitted to the available space; there is no zoom or pan.

## 7. Drag and drop state machine
States:
- Idle
- PieceSelected
- Dragging
- Dropped
- Validating
- CorrectlyPlaced
- ReturnedToTray

Rules:
- Only unplaced pieces can be selected.
- A drag begins after the system touch slop, and only when the movement is more vertical than horizontal; a horizontal move belongs to the tray scroll. A drag that starts keeps the pointer until release.
- The tray must not begin scrolling once a piece drag has captured the pointer.
- The board must not capture a tray scroll gesture.
- A valid drop occurs when the piece's anchor/center is within the configured snap tolerance of its target.
- Incorrect drops animate back to tray.
- Correct drops animate to exact target coordinates, persist the placement, then lock.
- Duplicate placement events must be ignored safely.

## 8. Snapping and validation
Use normalized cell-space distance. Rule:
- Snap if the horizontal and vertical offset between the dragged piece's top-left corner and its own target cell's top-left corner are each at most the tolerance. This is a box test, not a circle. A `1e-9` epsilon absorbs floating-point noise at the exact boundary.
- Phase 6 tuned tolerance, recorded final value: the base box is `0.30` cells (`PuzzleProgress.SNAP_TOLERANCE_FACTOR`). It grows for small cells so the player always gets at least 12dp of finger error: `SnapTolerance.cellsFor(cellSizePx, 12dp in px)` returns `max(0.30, min(12dp / cell, 0.45))`. The 0.45 cap keeps the box below half a cell. On the 1080x1920 reference device this gives 0.30 cells up to a 6x8 board, about 0.41 cells at 144 pieces and 0.45 cells at 256 pieces.
- The piece must also have more than half of its area inside the board bounds.
- A valid drop requires the piece's own target cell to be empty. Dropping piece X near piece Y's cell never places X.
- Placed cells are locked and cannot receive another piece.
- Placement order is free: players may place any piece in any order.
- No undo in MVP. Placed pieces cannot be lifted again.

MVP decision: the board is fit-to-screen, with no zoom or pan. If zoom is added later, one immutable `BoardTransform` must be used for drawing, hit testing and snapping, and this document must be updated first.

## 9. Tray behavior
- Horizontal scroll.
- Stable piece order across resume.
- Correctly placed pieces removed from available tray.
- Tray scroll position may be restored.
- Piece dimensions must remain large enough to select.
- For 144/256 pieces, use virtualization/lazy composition or a bounded visible window; do not render every high-resolution piece bitmap at full size simultaneously.
- Tray and board gesture ownership must be tested.

## 10. Hints and preview
Hint options:
- Highlight one unplaced piece and its destination, or
- Highlight the target region for a selected piece.

A hint must not auto-place a piece. Hints should be deterministic and should not corrupt session state. Full-image preview is a separate toggle and should be visually distinguishable from a hint.

## 11. Session persistence
Persist:
- Puzzle config and seed.
- Placed piece IDs.
- Tray ordering.
- Tray scroll offset if feasible.
- Elapsed duration / start and pause metadata.
- Hint count/usage.
- Session status.
- Last updated time.

Do not persist transient pointer coordinates or animation frames. On resume, restore a stable valid state and regenerate transient visuals.

## 12. Completion
Completion condition: every required piece is correctly placed exactly once.

Completion handling must be idempotent:
- Mark session completed once.
- Record result once.
- Unlock next classic level where applicable.
- Update achievements once.
- Add item to completed gallery once.
- Show completion UI only after persistence succeeds.

## 13. Daily challenge determinism
Choose the daily puzzle from a stable bundled pool using a deterministic date-based selection rule. Store the challenge date and puzzle ID when first opened. The same local date must resolve to the same challenge. Handle date/timezone changes explicitly; do not grant duplicate daily completion for the same challenge key.

## 14. Performance targets
Targets to validate on representative supported devices:
- Gesture feedback should feel immediate; aim for stable 60fps on typical devices.
- Avoid full-image re-decode during every drag.
- 256-piece custom puzzles must degrade gracefully or be disabled when memory/performance capability is insufficient.
- No main-thread image decoding or database access.
- No unbounded bitmap or path cache.

## 15. Required engine tests
- Grid factorization for all supported piece counts and image aspect ratios.
- Complementary neighboring edge geometry.
- Correct image crop and piece sampling.
- Deterministic shuffle with same seed.
- Unique piece IDs and unique target cells.
- Correct/incorrect drop validation.
- Coordinate transform and hit testing.
- No duplicate placements.
- Session save/restore.
- Completion idempotency.
- Daily challenge determinism.
