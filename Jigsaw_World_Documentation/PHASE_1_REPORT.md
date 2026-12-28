# PHASE_1_REPORT.md - Phase 1 Foundation Report

**Date:** 27 December 2026
**Status:** Phase 1 built and ready for gate review. Phase 2 has not started.

## 1. Scope completed

From `TASKS.md` Phase 1:
- Created the Git repository and Gradle project with a wrapper.
- Created the two-module structure approved in `ARCHITECTURE.md`: `:app` and `:core:gameengine`.
- Added the theme, color, shape, spacing, size and type tokens from `UI_DESIGN.md`.
- Added the navigation shell with the 5 bottom-bar destinations and system inset handling.
- Added honest placeholder screens for all 5 tabs. Each states which phase will build it.
- Added Compose UI tests for the navigation shell.

## 2. Repository setup

- `git init -b main` was run in `D:\Webapp\jigsaw`. No commit was made. The first commit is the owner's decision.
- `.gitignore` excludes build output, Gradle state, IDE files, `local.properties`, and signing files.
- `local.properties` holds `sdk.dir=C:\Android\Sdk` and is not tracked.
- Gradle wrapper: Gradle 9.6.0, binary distribution.

## 3. Build toolchain actually used

The versions in `DOCUMENTATION_REVIEW.md` section 6 were re-checked against the local machine at Phase 1 start. The installed SDK has platforms 37.2 and 36, build-tools 36.0.0, and cached AGP 9.5.3 and Kotlin 2.4.21. The project therefore uses:

| Item | Version used | Note |
|---|---|---|
| Gradle | 9.6.0 | Installed and cached; AGP 9.5.3 requires 9.6.0 |
| Android Gradle Plugin | 9.5.3 | Cached; 9.6.0 needs Gradle 9.9.3, which is not installed |
| Kotlin | 2.4.21 | Cached |
| Java runtime | Android Studio JBR, JDK 25 | Compiles with Java/Kotlin target 17 |
| compileSdk | 37.2 | Installed platform; Compose BOM 2026.12.00 needs 37.1 or higher |
| targetSdk | 36 | Play requirement |
| minSdk | 24 | Approved proposal |
| Compose BOM | 2026.12.00 | |
| navigation-compose | 2.10.2 | |
| activity-compose | 1.13.1 | |
| lifecycle | 2.11.1 | |
| core-ktx | 1.20.0 | |

AGP 9 has built-in Kotlin support. The `org.jetbrains.kotlin.android` plugin is not applied and would fail the build. The Compose compiler plugin (`org.jetbrains.kotlin.plugin.compose`) is applied with the Kotlin version.

## 4. Files changed in Phase 1

Build and tooling:
- `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `.gitignore`, `local.properties`
- `gradle/libs.versions.toml`
- `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`

`:core:gameengine`:
- `core/gameengine/build.gradle.kts`, `core/gameengine/.gitkeep`

`:app`:
- `app/build.gradle.kts`, `app/proguard-rules.pro`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/kotlin/com/jigsawworld/app/MainActivity.kt`
- `app/src/main/kotlin/com/jigsawworld/app/ui/theme/Color.kt`, `Shape.kt`, `Spacing.kt`, `Type.kt`, `Theme.kt`
- `app/src/main/kotlin/com/jigsawworld/app/navigation/TopLevelDestination.kt`
- `app/src/main/kotlin/com/jigsawworld/app/navigation/JigsawWorldApp.kt`
- `app/src/main/kotlin/com/jigsawworld/app/navigation/JigsawNavHost.kt`
- `app/src/main/kotlin/com/jigsawworld/app/ui/components/PlaceholderScreen.kt`
- `app/src/main/kotlin/com/jigsawworld/app/feature/home/HomeScreen.kt`
- `app/src/main/kotlin/com/jigsawworld/app/feature/collections/CollectionsScreen.kt`
- `app/src/main/kotlin/com/jigsawworld/app/feature/photos/MyPhotosScreen.kt`
- `app/src/main/kotlin/com/jigsawworld/app/feature/gallery/GalleryScreen.kt`
- `app/src/main/kotlin/com/jigsawworld/app/feature/achievements/AchievementsScreen.kt`
- `app/src/main/res/values/strings.xml`, `colors.xml`, `themes.xml`
- `app/src/main/res/drawable/ic_launcher_foreground.xml`
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- `app/src/main/res/mipmap/ic_launcher.xml`
- `app/src/androidTest/kotlin/com/jigsawworld/app/NavigationTest.kt`

Documentation:
- `Jigsaw_World_Documentation/PHASE_1_REPORT.md` (this file)
- `Jigsaw_World_Documentation/DOCUMENTATION_REVIEW.md` (version table updated with actual versions)
- `Jigsaw_World_Documentation/TASKS.md` (Phase 1 status line)

## 5. Checks run and results

Command: `./gradlew :app:assembleDebug :app:assembleDebugAndroidTest :core:gameengine:test --no-daemon`

Result: **BUILD SUCCESSFUL**, no warnings.
- `app/build/outputs/apk/debug/app-debug.apk` was produced (size about 13.5 MB).
- The instrumentation test APK compiles. `NavigationTest` compiles against the v2 Compose test rule.
- `:core:gameengine:test` has no tests yet, because the engine has no code until Phase 2.

## 6. Device verification (done after approval)

The owner approved installing the emulator. The Android emulator package and the `system-images;android-36;google_apis;x86_64` image were installed into `C:\Android\Sdk`, and the AVD `jigsaw_pixel` was created.

Results on the running emulator exposed to `adb` (`emulator-5554`, Android 9, API 28):
- APK installed and `MainActivity` started. `Displayed ... +1s154ms` in logcat. No crash in logcat.
- Foreground activity confirmed as `com.jigsawworld.app/.MainActivity` with `dumpsys activity activities`.
- Instrumented tests: `:app:connectedDebugAndroidTest` **passed, 2 tests, 0 failures, 0 errors**.
- Screenshots captured and reviewed after the asset pack was integrated: Home and Achievements with the 3D navigation icons and hero art. They are saved in `screenshots/phase1/`. Home was re-checked visually: the hero image, rounded corners, header mascot and five 3D tab icons render correctly.
- The theme, bottom bar, selected states and placeholder text render as designed. Text is readable and the tab bar sits above the system area.
- The connected test run leaves the emulator clean: it uninstalls the app under test when it finishes.
- The Home screen has no Settings action yet, because Settings is not built. No dead button was added.

Caveat: the new `jigsaw_pixel` AVD did not boot. The headless emulator process exited at once, so the run used the emulator already running on the machine (LDPlayer, API 28). That is a valid Android runtime, but it is not the API 36 target. API 36 launch is still unverified. The owner's running emulator was used for the run; the app is not left installed there.

## 6a. Bundled assets added

The owner supplied `JigsawJourney-Assets.zip` after Phase 1 was first built. It replaces the temporary audio and upgrades the visuals. See `ASSET_MANIFEST.md` for the full register.

Now in the app:
- Navigation bar icons: 3D home, levels, photo, star and trophy images (WebP, 168x168).
- Home: mascot header mark and hero artwork (760x434).
- Settings icon is bundled but not shown, because the Settings screen does not exist yet.
- Audio: 13 OGG files in `app/src/main/res/raw/` (home and gameplay music loops, 11 effects). The earlier generated MP3 effects were deleted. No sound plays yet; the audio hook is Phase 6 work.

Not bundled yet: the 10 chapter covers, the extra icons and the large sprite sheets. They wait for the screens that use them, to keep the APK small.

The 100 classic puzzle images are still not sourced. This pack is interface art, not puzzle content. That is Phase 3 work and needs the licensing decision.

## 7. Known issues and notes

- `android:screenOrientation="portrait"` is set on `MainActivity`, per the approved default. No landscape support in MVP.
- The launcher icon is a simple original placeholder mark. Final brand assets are still open (review question 9).
- `PlaceholderScreen` is a temporary component. Delete it when screens become real.
- The theme is light only, as planned for MVP.
- Compose test rule uses the `v2` package to avoid a deprecation warning.

## 8. Git state

- Branch: `main`. No commits yet. All files are untracked.
- Proposed first commit message: `Phase 1: Gradle project, theme tokens and navigation shell`.

## 9. Gate

Phase 1 is complete except for the emulator launch, UI test run and screenshots. Phase 2 (puzzle engine) has not started.

Owner decisions requested:
1. Approve Phase 1 as built, or ask for changes.
2. Approve installing the Android emulator package and a system image into `C:\Android\Sdk` so the app can be launched, tested and captured. This closes the open Phase 1 acceptance items.
3. Approve creating the first Git commit.
