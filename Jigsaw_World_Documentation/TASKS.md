# TASKS.md - Project Roadmap and Acceptance Criteria

## Phase 0 - Repository discovery and documentation
**Status: Documentation complete. Awaiting owner approval. See `DOCUMENTATION_REVIEW.md`.**

Repository finding: the project folder contained only this documentation folder and tool metadata. There is no Git repository, no Gradle build, no Android module and no source code. Jigsaw World is a new project.

Tasks:
- Inspect repository, current branch, project modules, Gradle setup, min/target SDK, Kotlin/Compose versions and existing conventions.
- Identify whether this is a new project or an existing codebase.
- Record device/emulator targets and minimum supported Android version proposal.
- Finalize product requirements, screen map, architecture, engine specification, data model, asset pipeline and test plan.
- Produce all documents in this pack and reconcile contradictions.
- List unresolved decisions and risks.
- Provide a documentation review report.

Acceptance:
- All required docs exist and agree.
- No production source files or build configuration changed.
- No dependencies added.
- Owner explicitly approves Phase 0.

Phase 0 checklist result: all items pass except the final owner approval, which is pending. Details are in `DOCUMENTATION_REVIEW.md` section 10.

## Phase 1 - Foundation and design system
**Status: Built, at gate. See `PHASE_1_REPORT.md`. Open items: emulator launch, UI test run, screenshots.**

Tasks:
- Set up approved project structure.
- Add theme, typography, color tokens and reusable components.
- Implement navigation shell and screen placeholders only after approval.
- Add accessibility and system inset handling.

Acceptance:
- App launches on target emulator.
- Navigation and theme are consistent.
- Screenshot evidence for key screens.
- UI tests for navigation basics.

## Phase 2 - Puzzle engine prototype
**Status: Engine core complete, 42 tests pass. Image decode, real-bitmap rendering, tap-to-place and drag-from-tray are proven on a device. The drag drop math was fixed on 27 December 2026. See `PHASE_2_REPORT.md` and `PHASE_3_REPORT.md`.**

Tasks:
- Implement pure Kotlin puzzle models and deterministic grid generation.
- Implement complementary jigsaw edge geometry.
- Implement image normalization and segmentation.
- Implement shuffle, hit testing, placement validation and snap tolerance.
- Implement tray order and session state serialization.

Acceptance:
- Unit tests pass for geometry, grid, shuffle and placement.
- No gaps/overlaps between adjacent piece contours.
- Correct piece image sampling.
- Gesture prototype validated on device.
- No rotation behavior or controls.

## Phase 3 - Classic 100-level experience
**Status: Built, at gate. See `PHASE_3_REPORT.md`. 100 licensed levels, collections, level select, gameplay with tray, hints, preview, pause, save and restore. 42 engine tests, 16 app unit tests and 3 device tests pass.**

Tasks:
- Create licensed image asset set and manifest.
- Implement collections, level selection and progress.
- Integrate puzzle engine with gameplay screen.
- Implement pause, resume, hints and preview.
- Persist active sessions and completion.

Acceptance:
- 100 distinct levels load.
- Progress unlocks correctly.
- Sessions restore after process death.
- Complete one level end-to-end offline.

## Phase 4 - Custom photo puzzles
**Status: Built, at gate. See `PHASE_4_REPORT.md`. Photo Picker import, 4:3 crop, presets 9-256 with a memory-class limit, private image and thumbnail, list, play and delete. 27 unit tests and 6 device tests pass.**

Tasks:
- Integrate Android Photo Picker.
- Normalize orientation and crop/fit.
- Generate puzzle presets from 9 to 256 pieces.
- Store private normalized image and thumbnail as required.
- Implement custom puzzle list and deletion behavior.

Acceptance:
- No broad storage permission.
- Custom puzzle works offline after import.
- Large/corrupt/unsupported images fail gracefully.
- User photo is never uploaded.
- High piece counts respect capability limits.

## Phase 5 - Daily challenge, gallery and achievements
**Status: Built, at gate. See `PHASE_5_REPORT.md`. Deterministic daily puzzle with streak and weekly strip, gallery with All/Classic/Custom/Daily filters and detail view, 8 achievements with progress and unlock-once storage. 45 app unit tests pass.**

Tasks:
- Implement deterministic daily puzzle selection.
- Implement completed gallery for classic, custom and daily puzzles.
- Implement achievement definitions and transactional unlock logic.
- Implement streak/date handling.

Acceptance:
- Daily puzzle remains stable for the date.
- Offline completion records correctly.
- Gallery contains correct metadata and image references.
- Achievements unlock once, including after app restart.

## Phase 6 - Polish and performance
**Status: Drag, snap and memory work built, at gate. See `PHASE_6_REPORT.md`. Touch-slop drag, vertical/horizontal gesture arbitration, size-aware snap tolerance, one-draw placed layer, cached piece bounds and snap feedback. Memory measured at 144 and 256 pieces. Sound, haptics, reduced motion, device-size and accessibility review are still open.**

Tasks:
- Tune drag threshold, snapping and gesture arbitration.
- Optimize bitmap decoding, cache size and piece rendering.
- Add sound, haptics and reduced-motion behavior.
- Validate small phones, large phones and tablets.
- Review accessibility and error states.

Acceptance:
- No blocking jank in normal gameplay on agreed reference devices.
- Memory remains bounded in 144/256-piece modes.
- No critical accessibility issues.
- No data loss in lifecycle tests.

## Phase 7 - Release readiness
Tasks:
- Full regression suite.
- Offline/network-disabled validation.
- Privacy and asset-license audit.
- App icon, store listing assets and release notes.
- Release build, signing verification and install test.
- Final QA report.

Acceptance:
- No open critical/high-severity defects.
- Release APK/AAB installs and launches.
- All 100 assets have license records.
- Privacy disclosures match actual app behavior.
- Owner approves release.

## Required phase report
For each phase report:
- Summary and scope completed.
- Files changed.
- Tests run and results.
- Screenshots/evidence location.
- Known issues and risks.
- Git commit hash.
- Explicit next approval request.
