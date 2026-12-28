# Jigsaw World Documentation Pack

**Status:** Product and technical planning only. No implementation authorized.

**Repository state at review:** new project. The folder has no Git repository, no Gradle build and no source code. See `DOCUMENTATION_REVIEW.md`.

## Product summary
Jigsaw World is an offline-first Android jigsaw puzzle game built with Kotlin and Jetpack Compose. The first release contains 100 curated classic levels, custom-photo puzzles, a bottom piece tray, optional hints, a daily challenge, a completed-puzzle gallery, and local achievements.

## Locked decisions
- App name: Jigsaw World
- Platform: Android
- Language: Kotlin
- UI: Jetpack Compose
- Architecture: Clean Architecture + MVVM/UDF, modular by feature
- Game rendering/input: dedicated puzzle-board rendering and gesture layer; Compose for surrounding UI
- Piece rotation: not supported; all pieces have fixed orientation
- Piece arrangement: horizontally scrollable bottom tray
- Visual direction: premium colorful, friendly, polished
- Initial content: 100 distinct curated images
- Offline-first: all core gameplay and progress local
- Backend/account required: no
- Custom photo source: Android Photo Picker; no broad storage permission
- Initial custom puzzle sizes: 9, 16, 36, 64, 100, 144, 256 pieces, subject to device performance

## Documents
1. `DESIGN.md` - product scope, goals, non-goals and release definition
2. `UI_DESIGN.md` - visual system, navigation, screens and interaction specifications
3. `ARCHITECTURE.md` - app structure, layers, dependencies and data flow
4. `GAME_ENGINE.md` - puzzle generation, geometry, drag/drop, snapping and persistence
5. `DATABASE.md` - Room entities, relations, migrations and data ownership
6. `RULES.md` - non-negotiable engineering and product rules
7. `TASKS.md` - phased documentation-first and implementation roadmap
8. `TESTING.md` - unit, integration, UI, performance and release test strategy
9. `CODING_AGENT_PROMPT.md` - single staged prompt for the coding agent
10. `DOCUMENTATION_REVIEW.md` - repository facts, decisions, risks, versions, open questions and Phase 0 sign-off

## Approval gate
The coding agent must inspect the existing repository, produce/update these documents, identify open questions and risks, and stop. It must not create production source code, modify build configuration, add dependencies, generate assets, or implement UI/gameplay until the owner explicitly approves the documentation phase.

## Important content note
Use original, licensed, public-domain, or otherwise properly cleared images, audio and fonts. Do not copy assets from commercial puzzle games. Keep an asset manifest with source, license, attribution requirements and local filename for every bundled image.
