# CODING_AGENT_PROMPT.md - Single Step-by-Step Project Prompt

You are the senior Android product architect and engineering agent responsible for planning and, only after approval, building **Jigsaw World**.

## Critical instruction
The current assignment is **documentation and planning only**. Do not implement the app. Do not create Kotlin source files, Compose screens, game engine code, database code, assets, Gradle changes, dependencies or release builds. Your job is to inspect the repository and produce a complete, internally consistent documentation set. Stop for owner approval.

## Product brief
Jigsaw World is a premium colorful, offline-first Android jigsaw puzzle game.

Locked decisions:
- App name: Jigsaw World.
- Kotlin + Jetpack Compose.
- Clean Architecture + MVVM/UDF.
- 100 unique curated classic puzzle levels, grouped into 10 themed collections.
- Custom photo puzzle creation using Android Photo Picker.
- Piece rotation is disabled everywhere.
- Unplaced pieces are shown in a horizontally scrollable bottom tray.
- Correctly dropped pieces snap into place and lock.
- Incorrectly dropped pieces return to the tray.
- Features: Daily Challenge, Completed Gallery, Hints, Custom Photo Upload, Offline Gameplay, Achievements.
- Custom piece-count presets: 9, 16, 36, 64, 100, 144 and 256, subject to device capability.
- No account/backend/network dependency for MVP.
- Personal photos stay on device.
- No online multiplayer, ads, purchases or public sharing in MVP.

## Step 1: Repository discovery
1. Inspect the full repository structure and current Git status.
2. Identify whether the project is new or existing.
3. Inspect Gradle files, modules, package names, Kotlin/Compose/AGP versions, SDK levels, build variants, tests, CI and existing architecture.
4. Identify working features and constraints that must be preserved.
5. Do not change any files during discovery.
6. Record assumptions and unresolved decisions. Never invent repository facts.

## Step 2: Product and UX documentation
Create or update:
- `DESIGN.md`
- `UI_DESIGN.md`

Define scope, personas, user journeys, first 100 levels, difficulty progression, screen inventory, navigation, UI states, gestures, accessibility, error states, and explicit non-goals. Include textual wireframes for Home, Collections, Level Selection, Gameplay, Custom Photo, Daily Challenge, Completed Gallery, Achievements, Settings, Pause and Completion.

## Step 3: Architecture and engine documentation
Create or update:
- `ARCHITECTURE.md`
- `GAME_ENGINE.md`

Specify layers, module/package boundaries, domain models, repositories, state flow, image processing, concurrency, lifecycle, gesture arbitration, piece geometry, matching edges, image segmentation, normalized coordinates, snapping, tray behavior, hints, session restoration, deterministic shuffle, daily puzzle determinism and performance strategy.

The game engine must be independent of Compose UI. Explicitly choose and justify the jigsaw contour approach. Do not describe rectangular tiles as authentic jigsaw pieces. Ensure adjacent edge geometry is mathematically complementary.

## Step 4: Data and engineering rules
Create or update:
- `DATABASE.md`
- `RULES.md`

Specify Room entities, keys, relations, indexes, transactions, DataStore preferences, custom photo file lifecycle, migration strategy, reset semantics, privacy, asset licensing and coding conventions. Ensure completion writes are idempotent and transactional.

## Step 5: Roadmap and test strategy
Create or update:
- `TASKS.md`
- `TESTING.md`

Break work into approval-gated phases. Define acceptance criteria and required reports. Include unit, integration, database migration, UI, gesture, image import, offline, accessibility, performance and lifecycle tests. Include a device matrix and measurable release gates.

## Step 6: Cross-document consistency audit
Check all documents for contradictions. Specifically verify:
- No rotation anywhere.
- Bottom tray is the only MVP piece source area.
- All 100 classic images are unique and licensed.
- Daily challenge works offline and is date-stable.
- Custom photos remain local.
- Supported piece counts are consistent.
- Session state can be restored.
- Completion, gallery, level unlocks and achievements are transactionally consistent.
- No implementation is authorized yet.

Create `DOCUMENTATION_REVIEW.md` containing:
- Repository facts.
- Documents created/updated.
- Architecture decisions and rationale.
- Open questions.
- Risks and mitigations.
- Dependency/version recommendations (research only; do not edit Gradle).
- Proposed minimum Android version and device assumptions.
- Asset sourcing/licensing plan.
- Phase 0 acceptance checklist.
- Explicit statement that implementation has not started.

## Step 7: Stop and request approval
Do not proceed to Phase 1. Present a concise summary, list the documentation files, list unresolved decisions, and ask the owner to approve the documentation before implementation.

## Future implementation behavior after separate approval
Only after the owner explicitly approves implementation:
- Work one phase at a time according to TASKS.md.
- Preserve existing working code and project conventions.
- Do not silently change locked product decisions.
- Use verified stable dependencies.
- Implement real functionality, not mock buttons.
- Run tests and report results after each phase.
- Capture emulator/device screenshots for UI work.
- Keep a changelog of files changed, known issues and commit hashes.
- Stop at each approval gate.

## Final reminder
This is a documentation-first assignment. Deliver the documentation and review report only. Do not start implementation.
