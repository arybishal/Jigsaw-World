# DESIGN.md - Jigsaw World Product Design

## 1. Product definition
Jigsaw World is a premium, colorful, offline-first Android jigsaw puzzle game. Players solve curated image puzzles, complete daily challenges, collect achievements, and create new puzzles from photos selected on their device.

The product should prioritize tactile, relaxing gameplay, clarity, reliable progress saving and fast access to play.

## 2. Product goals
- Deliver a polished jigsaw experience with accurate touch interaction.
- Ship with 100 unique, curated classic levels grouped into 10 collections.
- Allow users to create puzzles from personal photos without uploading them.
- Support a useful range of piece counts, from beginner to master.
- Save game state locally and restore interrupted sessions.
- Make the core game playable fully offline.
- Provide lightweight motivation through stars, achievements and daily challenges.
- Keep the app responsive on supported mid-range Android devices.

## 3. Target users
- Casual players seeking relaxing, short sessions.
- Puzzle fans who enjoy increasing difficulty.
- Families and users who want to puzzle with personal photos.
- Players who prefer offline games without mandatory accounts.

## 4. Core user journeys

### A. Play a classic level
Home → Classic Levels → Collection → Level → Game → Completion → Next Level / Gallery.

### B. Resume a puzzle
Home → Continue Playing → restore saved board, tray and timer state → continue.

### C. Create a custom puzzle
Home → My Photos → Android Photo Picker → crop/fit preview → choose piece count → Create → Game.

### D. Daily challenge
Home → Daily Challenge → puzzle for current local date → play → completion result. A daily puzzle must be generated or selected deterministically for the date and remain the same for that date.

### E. Review completed puzzles
Home → Completed Gallery → filter by source/collection → open completed image and result details.

## 5. MVP scope

### Included
- 100 classic levels, each with a unique image.
- 10 themed collections with 10 levels each.
- Level map/list, locked/unlocked/completed states.
- Puzzle board with fixed-orientation pieces.
- Bottom horizontally scrollable piece tray.
- Drag-and-drop piece placement and snapping.
- Piece selection/placement feedback.
- Pause/resume and automatic local save.
- Preview toggle and limited hint system.
- Custom photo import via Android Photo Picker.
- Custom puzzle difficulty selection: 9, 16, 36, 64, 100, 144, 256 pieces, with device capability checks.
- Daily challenge.
- Completed gallery.
- Local achievements and progress.
- Sound and haptic settings.
- Offline operation.
- Accessibility labels, scalable text and reduced-motion considerations.

### Explicitly not in MVP
- Online multiplayer.
- User accounts or cloud sync.
- Social sharing feed or public photo uploads.
- Ads, in-app purchases or subscriptions.
- User-generated online level marketplace.
- Piece rotation.
- Procedural AI image generation.
- Mandatory internet connection.
- Remote leaderboard.

These may be considered later only after the offline core is stable.

## 6. Content plan: first 100 levels
Organize 10 collections with 10 distinct images each. Phase 3 changed the theme names from the first proposal so that every theme maps to a real Wikimedia Commons "Quality images" or "Featured pictures" category with a clear license. The final list (see `catalog.json`) is:
1. Nature & Landscapes (1–10)
2. Animals (11–20)
3. Ocean & Water (21–30)
4. Cities & Travel (31–40)
5. Food & Treats (41–50)
6. Flowers & Gardens (51–60)
7. Mountains & Snow (61–70)
8. Art & Patterns (71–80)
9. Sky & Sunsets (81–90)
10. Cozy Home (91–100)

Each image must have a unique content ID, title, collection, source/license metadata, aspect ratio, thumbnail and full-resolution asset. Avoid duplicate images and avoid assets with visible watermarks.

## 7. Difficulty design
Difficulty is not determined by piece count alone. Image detail, contrast, repeated patterns, piece shape complexity and board dimensions all matter.

Suggested classic progression:
- Levels 1–10: 12 pieces
- 11–20: 24 pieces
- 21–40: 36 pieces
- 41–60: 48 pieces
- 61–80: 72 pieces
- 81–90: 100 pieces
- 91–100: 144 pieces

The initial custom-photo options are 9, 16, 36, 64, 100, 144 and 256 pieces. The 256-piece option must be disabled or clearly marked unavailable on devices that fail the capability/performance check.

These two lists are different by design:
- Classic level counts come from the progression above and are fixed per level.
- The preset list applies only to custom-photo puzzles.
- Daily challenges use the count in the bundled daily catalog entry.
- Total pieces always equals rows × columns. See GAME_ENGINE.md section 3 for the factor rule.

All classic images are normalized to 4:3 landscape or 3:4 portrait before piece generation. The level preview shows that exact crop.

## 8. Progression and rewards
- Stars: award based on completion and optional performance criteria; do not punish relaxed play.
- Hints: finite local hint credits or a configurable allowance; no monetization dependency in MVP.
- Achievements: local milestones such as first puzzle, 10 puzzles, 100 puzzles, custom-photo completion, daily streak and master difficulty completion.
- Unlocking: complete the required previous level or collection milestone. Do not lock basic settings or custom-photo gameplay behind progression.
- No energy system or forced wait timers.

## 9. Locked interaction decisions
- No piece rotation in any mode.
- The bottom tray is the only source of unplaced pieces. There is no loose-piece scatter on the board.
- No undo in MVP. A correctly placed piece is locked.
- The gameplay board is fit-to-screen. No zoom or pan in MVP.
- One active session at a time. Starting a different puzzle saves the current one first.
- Custom photos never leave the device and are not uploaded, shared or exported in MVP.
- All progress is local. There is no account, backend, ad or purchase path.

## 10. Success criteria
- A new user can start a first puzzle within three clear actions from launch.
- A puzzle can be completed without network access.
- Interrupted gameplay restores the correct placed pieces and tray state.
- Custom photo import does not require broad storage permission.
- All 100 classic levels have unique, cleared assets.
- Drag/drop remains accurate across supported screen sizes and densities.
- No data loss during normal backgrounding, process recreation or app restart.
