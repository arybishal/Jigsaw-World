# RULES.md - Non-Negotiable Project Rules

## Product rules
1. App name is Jigsaw World.
2. First release contains 100 unique classic puzzle images.
3. Custom photo puzzles are a core feature, not a placeholder.
4. No piece rotation in any MVP game mode. No rotation field, control or gesture.
5. Unplaced pieces are presented in a horizontally scrollable bottom tray. The tray is the only source of unplaced pieces.
5a. Custom-photo piece counts are limited to 9, 16, 36, 64, 100, 144 and 256. Classic levels use their own fixed counts. Total pieces must equal rows × columns.
5b. The gameplay board is fit-to-screen in MVP. No zoom, no pan, no undo.
6. Visual direction is premium colorful.
7. Core gameplay must work offline.
8. Custom photos remain on device in MVP.
9. No mandatory login, backend or network connection.
10. Daily challenge must work offline using bundled content.

## Engineering rules
1. Documentation first. No implementation before explicit owner approval.
2. Inspect the existing repository before proposing structural changes.
3. Preserve working code, configuration, signing setup and existing conventions.
4. Do not replace the project wholesale.
5. Use stable, compatible dependencies and verify versions from official sources during implementation.
6. No fake buttons, placeholder gameplay or mock functionality presented as complete.
7. Keep puzzle rules in the game engine/domain layer, not Composables.
8. No database or image decoding work on the main thread.
9. Use structured concurrency and lifecycle-aware state collection.
10. Avoid global mutable game state.
11. Use Room migrations; never destructive migration for release builds.
12. Add tests for game logic and persistence.
13. Keep large images and piece rendering memory bounded.
14. Do not request broad storage permissions when Android Photo Picker is sufficient.
15. Do not transmit user photos.
16. Do not log private image paths, URI values or personal filenames.

## UI rules
1. Touch targets should generally be at least 48dp.
2. Support system insets, font scaling and accessibility semantics.
3. Keep tray scrolling and piece dragging gesture ownership unambiguous.
4. Correct placements snap and lock.
5. Incorrect placements return to tray.
6. Hints never auto-place pieces.
7. Save active sessions before leaving or backgrounding.
8. Reduced-motion preference must be respected.
9. Avoid excessive animation and unnecessary recomposition.

## Asset and licensing rules
1. Use original, public-domain, licensed or explicitly cleared images/audio/fonts.
2. Maintain asset source and license metadata.
3. Do not copy images, sounds, branding or UI from commercial puzzle games.
4. No watermarked images in shipped content.
5. Every one of the 100 levels must have a distinct image and verified metadata.

## Workflow rules
1. Work in approved phases.
2. Before each phase, state scope and acceptance criteria.
3. Do not silently expand scope.
4. Run relevant tests after each implementation phase.
5. Capture emulator/device screenshots for UI milestones.
6. Report changed files, tests, known issues and commit hash.
7. Stop at approval gates.
