# ARCHITECTURE.md - Technical Architecture

## 1. Technical baseline
- Kotlin
- Jetpack Compose
- AndroidX lifecycle and navigation components
- Room for persistent structured data
- DataStore for preferences
- Kotlin Coroutines and Flow
- Android Photo Picker for user-selected photos
- Coil or equivalent for non-game image previews
- Gradle Kotlin DSL
- JUnit, coroutine test utilities, Compose UI tests and Android instrumentation tests

Dependency versions are recorded in `DOCUMENTATION_REVIEW.md` section 6 with sources and the date checked. Do not copy versions into Gradle until the owner approves Phase 0. Confirm the versions again at the start of Phase 1, because the stable set changes.

Repository fact: the project folder has no Gradle files, no Android module and no Git repository yet. The whole build is created from scratch in Phase 1, after approval.

## 2. Architectural style
Use Clean Architecture with feature-oriented organization, MVVM and unidirectional data flow (UDF). Keep the game engine independent from Compose UI and Android lifecycle where practical.

Suggested modules (adjust to existing repository rather than blindly restructuring):
- `:app` - application entry, navigation host, dependency wiring.
- `:core:common` - shared result types, dispatchers, utilities.
- `:core:database` - Room database, DAOs and migrations.
- `:core:designsystem` - theme, tokens and reusable components.
- `:core:images` - image decoding, normalization and cache helpers.
- `:core:gameengine` - pure Kotlin puzzle model, geometry, validation and session logic.
- `:feature:home`
- `:feature:collections`
- `:feature:gameplay`
- `:feature:customphoto`
- `:feature:daily`
- `:feature:gallery`
- `:feature:achievements`
- `:feature:settings`

Module decision for this project: start with two Gradle modules instead of the full list above.
- `:core:gameengine` - a pure Kotlin JVM library. It holds geometry, grid generation, shuffle, placement validation, session snapshot serialization and daily selection. It has no Android or Compose dependency, so its tests run on the JVM.
- `:app` - the Android application, organized internally by package: `ui`, `domain`, `data`, `feature/*`, `navigation`, `di`. Package boundaries follow the layer rules in this document.

Rationale: the repository is new and has one developer. Two modules give the important guarantee (an engine that cannot reach Compose or Android) without the build cost of thirteen modules. Split further only when a measured build-time or ownership problem appears, and record that decision first.

## 3. Layer responsibilities

### Presentation
- Compose screens and reusable UI.
- ViewModels expose immutable UI state as StateFlow.
- User actions are represented as events/intents.
- UI renders state and sends events; it does not own puzzle rules.
- No direct DAO access from Composables.

### Domain
- Use cases for starting/resuming/completing puzzles, selecting levels, importing photos, requesting hints, recording daily completion and unlocking achievements.
- Domain models independent of Room and Android UI.
- Game engine interfaces and result types.

### Data
- Room repositories for local progress and metadata.
- Asset catalog repository for bundled classic level metadata.
- Photo repository for imported image references and normalized local copies where required.
- DataStore repository for preferences.
- Mappers between persistence and domain models.

### Game engine
- Pure Kotlin core where feasible.
- Deterministic puzzle generation from a stored seed.
- Piece geometry and placement validation.
- No network dependency.
- No Compose dependencies.

## 4. Data flow
User gesture → gameplay event → ViewModel → domain use case → game engine/session model → repository persistence → updated immutable UI state → Compose render.

Persist important gameplay changes with a safe cadence:
- On each successful placement, persist the session state.
- Persist timer/elapsed duration using a monotonic elapsed-time model plus saved timestamps as needed.
- Persist pause/background transitions.
- Avoid writing every animation frame or pointer movement to Room.

## 5. Dependency direction
- Presentation depends on domain.
- Data implements domain repository interfaces.
- Domain does not depend on Android UI, Room or Compose.
- Game engine should not depend on feature UI.
- App module wires implementations and navigation.

## 6. State management
Represent screen states explicitly:
- Loading
- Content
- Empty
- Error with recovery action

Gameplay state should distinguish:
- Not started
- Active
- Paused
- Completed
- Abandoned/reset

Use immutable state snapshots. Avoid mutable global singletons for active puzzle state.

## 7. Image and asset pipeline
Classic assets:
- Bundle optimized thumbnails and puzzle source images.
- Use a manifest containing ID, title, category, resource path, dimensions, license, attribution and checksum.
- Avoid decoding full-resolution images at unnecessarily large sizes.
- Use appropriately sized variants or decode to target dimensions.

Custom photos:
- Use Android Photo Picker.
- If long-term access is needed, persist the granted URI permission when supported, or copy a normalized, app-private image into app storage.
- Explain the local-copy behavior to the user.
- Never upload user photos in MVP.
- Handle orientation metadata, large dimensions, unsupported formats, corrupt images and low memory.
- Avoid retaining duplicate temporary bitmaps.

## 8. Concurrency and performance
- Decode/normalize images off the main thread.
- Keep drag interaction and drawing responsive.
- Avoid Room operations on main thread.
- Use bounded bitmap caches and release large resources when sessions close.
- Use structured concurrency and lifecycle-aware collection.
- Prevent duplicate completion events from rapid taps or recomposition.

## 9. Error handling
Use typed domain failures such as:
- ImageImportCancelled
- ImageDecodeFailed
- ImageTooLarge
- UnsupportedImage
- SessionNotFound
- PersistenceFailure
- PuzzleGenerationFailure
- DeviceCapabilityInsufficient

Provide user-readable recovery paths. Do not silently discard an active session after a recoverable error.

## 10. Privacy and security
- No account, analytics SDK or network service is required for MVP.
- No broad media/storage permission; use Photo Picker.
- Custom photos remain local.
- Do not log image URI values, file names containing personal data or image content.
- Reset progress must explain what will be deleted.
- Include a privacy policy before public release, reflecting actual data practices.
