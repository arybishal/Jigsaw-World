# UI_DESIGN.md - Visual and Interaction Specification

## 1. Visual direction
**Premium colorful:** bright, warm, welcoming and polished without visual clutter. Use a light neutral canvas, saturated but controlled accent colors, rounded cards, subtle depth and crisp typography. Avoid excessive gradients, glass effects, noisy textures and tiny controls.

## 2. Design principles
- Gameplay is the visual priority; chrome should stay quiet.
- Large touch targets, clear hierarchy and readable labels.
- Consistent spacing, radii, elevation and motion.
- Use color to communicate state, not as decoration alone.
- Avoid relying on color alone to distinguish states.
- Respect system font scaling and display cutouts.
- Keep the game board stable while the bottom tray scrolls independently.

## 3. Suggested design tokens
Tokens are initial proposals and should be validated with device screenshots before implementation.

### Colors
- Background: `#F7F8FC`
- Surface: `#FFFFFF`
- Primary text: `#20243A`
- Secondary text: `#737B91`
- Primary accent: `#6257E8`
- Secondary accent: `#20BFA9`
- Highlight: `#FFB84D`
- Success: `#25A875`
- Error: `#E35D6A`
- Divider: `#E8EAF1`

Maintain contrast appropriate for text and interactive controls. Use semantic color names in code, not raw hex values throughout UI components.

### Shape and spacing
- Small radius: 10dp
- Card radius: 18dp
- Large panel radius: 24dp
- Base spacing unit: 4dp
- Common spacing: 8, 12, 16, 20, 24, 32dp
- Minimum interactive target: 48dp

### Typography
Use a legible sans-serif family. Establish display, screen title, section title, body, label and caption styles. Avoid decorative fonts for gameplay instructions and controls.

## 4. Navigation
Use a simple bottom navigation with:
- Home
- Collections
- My Photos
- Gallery
- Achievements

Settings should be accessible from the Home top bar/profile or a clearly visible settings action. Daily Challenge should be a prominent Home card rather than a permanent bottom tab.

## 5. Screen specifications

### Home
- App mark and settings action.
- Continue Playing card when an active session exists.
- Daily Challenge card with completion state.
- Featured collection / progress summary.
- Shortcuts to Classic Levels and My Photos.
- Avoid a dense dashboard; prioritize one primary action.

### Collections
- 10 collection cards with cover image, title, completed count and progress.
- Collection detail shows 10 level tiles.
- Level tile states: locked, available, in progress, completed.
- Completed state shows stars; in-progress state shows resume affordance.
- Do not use tiny labels inside level tiles.

### Level selection
- Clear collection title and progress.
- Responsive grid of level cards.
- Locked state must be visually distinguishable and accessible.
- Provide a short difficulty label.

### Custom photo
- Open Android Photo Picker.
- Show selected image preview and crop/fit guidance.
- Offer piece-count choices.
- Explain that the photo stays on the device.
- Create puzzle action.
- Handle unsupported image formats, large images, revoked access and decode failures with clear recovery messages.

### Gameplay
Top control area:
- Back/pause.
- Level/custom puzzle title.
- Timer or elapsed time.
- Hint and preview controls.

Main board:
- Clearly defined board boundary.
- Pieces snap into their correct target cells.
- Empty target positions should not show the complete image by default unless preview is enabled.
- Correctly placed pieces remain fixed.
- Board is fit-to-screen in MVP. No pinch zoom and no pan.

Bottom tray:
- Horizontal scroll, independent from board gestures.
- Pieces shown at a size that can be selected accurately.
- Tray should not hide behind system navigation or keyboard.
- Placed pieces disappear from the tray.
- Tray order is deterministic for a saved session.
- Optional filter: edge pieces, if implemented and tested.

### Pause dialog
- Resume
- Restart puzzle (confirm destructive reset)
- Preview image toggle
- Sound/haptics settings shortcut
- Exit to home (save before leaving)

### Hint interaction
- Hint reveals a target location or briefly highlights a piece and its destination.
- A hint must never silently place a piece.
- Clearly communicate remaining hint count if limited.
- Hint action must be reversible only in the sense that the puzzle remains playable; it must not alter progress unexpectedly.

### Completion
- Completed image reveal.
- Completion message and elapsed time.
- Stars/reward summary.
- Actions: Next Level, Replay, View Gallery, Home.
- Save completion before showing the result screen.

### Daily Challenge
- One designated puzzle per local calendar date.
- Show date and completion status.
- If offline, the challenge remains available using bundled or previously cached content.
- Streak logic must use local date boundaries carefully and tolerate timezone changes without duplicate claims.

### Completed Gallery
- Grid of completed classic and custom puzzles.
- Filters: All, Classic, Custom, Daily.
- Each item opens a detail view with image, date completed, duration and piece count.
- Do not expose private photos outside the app.

### Achievements
- Achievement list with locked/unlocked states, description and progress.
- Examples: First Finish, Puzzle Explorer, Photo Creator, Daily Habit, Piece Master.
- Persist unlocks locally and avoid duplicate rewards.

### Settings
- Music on/off.
- Sound effects on/off.
- Haptics on/off.
- Reduced motion.
- Reset progress with explicit confirmation.
- Privacy note: custom photos remain on device in MVP.

## 6. Gameplay gestures and touch behavior
- Drag pieces from tray to board.
- Drag placed pieces is not allowed; placed pieces are locked.
- No rotation gesture or rotation control.
- No undo. A correctly placed piece is fixed and cannot be lifted.
- Tap a tray piece to select it, then tap a board cell to try a placement. This is the accessible alternative to dragging.
- If a piece is dropped outside the valid board area, return it to its tray position.
- If dropped in the wrong target, return it to tray with subtle feedback.
- Avoid gesture conflicts between tray scrolling and piece dragging. Use a clear drag threshold and pointer ownership rules.

## 7. Motion and feedback
- Short, restrained snap animation.
- Subtle success pulse on correct placement.
- Gentle shake or neutral feedback for incorrect placement; avoid harsh red flashes.
- Completion reveal should be celebratory but skippable.
- Respect reduced-motion setting.
- Provide optional haptic tick for correct placement.

## 8. Responsive behavior
- Support portrait as the primary orientation.
- Adapt board and tray dimensions to small phones, large phones and tablets.
- Keep the board and tray usable with system gesture navigation.
- Test edge-to-edge insets and landscape only if landscape is intentionally supported.
- MVP decision: the board is fit-to-screen. Pinch zoom and pan are not in MVP. This keeps one transform model for drawing, hit testing and snapping.

## 9. UI states
Each screen must render these states explicitly. No screen may show a blank area while it loads.

- Loading: skeleton or progress indicator with a stable layout.
- Content: normal data.
- Empty: explanation plus one recovery action (for example, "No photos yet - add one").
- Error: short cause, recovery action and a way back. Never a raw exception text.
- Offline: no blocking banner. The app is offline-first, so network state is not a UI state.

Gameplay has its own states: Active, Paused, Restoring, Completed.

## 10. Accessibility
- Every icon button has a content description that states the action.
- Level tiles announce collection, level number, state and piece count in one sentence.
- State is never shown by color alone: pair color with an icon or text.
- Text scales to at least 200 percent without clipped labels. Gameplay controls may reflow, not truncate.
- Minimum touch target is 48dp for every control, including tray pieces and dialog actions.
- Tray piece drag has a non-drag alternative: select a piece with a tap, then tap its target cell to attempt placement. This is required for switch access and TalkBack users.
- The timer is not the only completion criterion, so screen reader users are not penalized.
- Reduced-motion setting removes snap animation, shake animation and the completion confetti. A static reveal replaces them.
- Haptics and sound are separate settings and respect system haptics settings.
- Focus order follows visual order. Dialogs trap focus and return it on close.

## 11. Textual wireframes
These wireframes show hierarchy and placement, not pixel sizes. `[ ]` is a button or card, `(...)` is an image, `< >` is a scroll region.

### 11.1 Home
```
+------------------------------------------+
| (mark) Jigsaw World            [settings] |
|                                          |
| [ Continue Playing ]                     |
|   (thumb) Nature 3 - 36 pieces    [Resume]|
|                                          |
| [ Daily Challenge            ][ done ]   |
|   Dec 27 - Animals - 48 pieces           |
|                                          |
| Collections                  [See all >] |
| < (cover) (cover) (cover) >              |
|                                          |
| [ Classic Levels ]  [ My Photos ]        |
|                                          |
|  (bottom nav) Home Collections Photos    |
|               Gallery Achievements        |
+------------------------------------------+
```
Home shows exactly one primary action: Continue Playing when a session exists, otherwise the first available level.

### 11.2 Collections
```
+------------------------------------------+
| Collections                    [settings] |
| 12 of 100 levels complete                |
|                                          |
| [ (cover) Nature & Landscapes        ]   |
| [ 3/10 complete - progress bar       ]   |
|                                          |
| [ (cover) Animals                    ]   |
| [ 0/10 - Locked until 5 classic done ]   |
|                                          |
| ... 8 more collection cards ...          |
|  (bottom nav)                            |
+------------------------------------------+
```

### 11.3 Level selection
```
+------------------------------------------+
| [back] Animals                    3/10   |
| 10 levels - 24 pieces each               |
|                                          |
| [ (thumb) ][ (thumb) ][ (thumb) ]        |
|   L11        L12        L13              |
|   done       done       playing          |
| [ (thumb) ][ (thumb) ][ (thumb) ]        |
|   L14        L15        L16              |
|   locked     locked     locked           |
|                                          |
|  grid scrolls; cards are 48dp or larger   |
+------------------------------------------+
```

### 11.4 Gameplay
```
+------------------------------------------+
| [pause] Animals - L12     02:14  [hint 2] |
|                                  [preview]|
| +--------------------------------------+ |
| |          board boundary              | |
| |   (placed pieces locked, fixed)      | |
| |                                      | |
| |   ghost target shown only on drag    | |
| +--------------------------------------+ |
| <  [piece][piece][piece][piece][piece]  >|
|     horizontally scrollable tray         |
+------------------------------------------+
```
The board does not scroll. The tray scrolls horizontally. The tray never hides behind the system navigation bar.

### 11.5 Custom photo
```
+------------------------------------------+
| [back] My Photos                 [add +]  |
|                                          |
| [ Select a photo ]  -> system photo picker|
| (preview of chosen image, cropped 4:3)    |
| Piece count:                             |
| [9] [16] [36] [64] [100] [144] [256*]    |
| * disabled on low-capability devices      |
| Your photo stays on this device.          |
| [ Create puzzle ]                        |
|                                          |
| Recent custom puzzles                    |
| < (thumb) (thumb) (thumb) >               |
+------------------------------------------+
```
Create stays disabled until a photo and a supported piece count are selected.

### 11.6 Daily challenge
```
+------------------------------------------+
| [back] Daily Challenge                   |
| Sunday, 27 December 2026                 |
|                                          |
| (today's image)                          |
| Animals - 48 pieces - same puzzle all day|
| Streak: 4 days                           |
|                                          |
| [ Play ]  or  [ Completed - 08:32 ]      |
|                                          |
| This week                                |
| M [x] T [x] W [ ] T [x] F [x] S [x] S [ ]|
+------------------------------------------+
```

### 11.7 Completed gallery
```
+------------------------------------------+
| Gallery                                  |
| [All][Classic][Custom][Daily]            |
|                                          |
| [ (img)       ][ (img)       ]           |
|  Nature L3      My photo                 |
|  36 pc - 05:10  64 pc - 12:04            |
| [ (img)       ][ (img)       ]           |
|  Daily 27 Dec   Fantasy L88              |
|  48 pc - 08:32  100 pc - 31:20           |
|                                          |
|  (bottom nav)                            |
+------------------------------------------+
```
Tap opens detail: image, date, duration, piece count, source. Custom items show no external share action in MVP.

### 11.8 Achievements
```
+------------------------------------------+
| Achievements                   3 of 12   |
|                                          |
| [x] First Finish                         |
|     Complete your first puzzle. 1/1      |
| [x] Photo Creator                        |
|     Finish a custom photo puzzle. 1/1    |
| [ ] Piece Master                         |
|     Finish a 256-piece puzzle. 0/1       |
| [ ] Daily Habit                          |
|     Reach a 7-day streak. 3/7            |
|                                          |
|  (bottom nav)                            |
+------------------------------------------+
```

### 11.9 Settings
```
+------------------------------------------+
| [back] Settings                          |
| Music                        [ on  ]    |
| Sound effects                [ on  ]    |
| Haptics                      [ on  ]    |
| Reduced motion               [ off ]    |
|                                          |
| Privacy                                  |
| Custom photos stay on this device.       |
| [Read privacy note]                      |
|                                          |
| [ Reset progress ]  (destructive)        |
| App version 1.0.0                        |
+------------------------------------------+
```

### 11.10 Pause dialog
```
+----------------------------------+
| Paused                           |
| Animals - L12        02:14       |
|                                  |
| [ Resume ]                       |
| [ Preview image        on/off ]  |
| [ Sound and haptics             ]|
| [ Restart puzzle ]               |
| [ Exit to home ]                 |
+----------------------------------+
```
Restart and Exit show a confirmation. Exit saves before it leaves.

### 11.11 Completion
```
+------------------------------------------+
|            (completed image)             |
|                                          |
|        Puzzle complete!                  |
|        Animals - L12                     |
|        36 pieces - 05:10 - 3 stars       |
|                                          |
|     [ Next level ]   [ Replay ]          |
|     [ View gallery ] [ Home ]            |
+------------------------------------------+
```
Completion is written to the database before this screen shows. If the write fails, show an error state with retry, not the celebration.
