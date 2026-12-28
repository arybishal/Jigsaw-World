# TESTING.md - Quality and Verification Strategy

## 1. Test pyramid
- Pure unit tests for game engine, domain rules and date selection.
- Repository/database tests using an in-memory Room database.
- Integration tests for image import, session persistence and completion transactions.
- Compose UI tests for navigation, accessibility labels and screen state.
- Instrumentation/manual tests for gestures, rendering, memory and lifecycle behavior.

## 2. Game engine unit tests
- Piece count and grid dimensions for every supported preset.
- Non-square image aspect ratios.
- Edge compatibility: every shared neighbor boundary is complementary.
- Piece path bounds and outer-edge behavior.
- Image crop/normalization consistency.
- Deterministic shuffle for identical seed.
- Different seeds produce valid shuffled orders.
- No duplicate piece IDs or target coordinates.
- Correct target accepts; wrong target rejects.
- Snap tolerance at boundary values.
- Placed piece cannot be selected again.
- Completion requires every piece exactly once.
- Completion event is idempotent.
- No rotation state or rotation operation exists.

## 3. Persistence tests
- Save and restore active session.
- Restore placed pieces, tray order, elapsed duration and hint usage.
- Restore after simulated process recreation.
- Completion transaction inserts one result only.
- Level unlock and achievement updates are atomic.
- Daily challenge key uniqueness.
- Missing custom image file recovery.
- Room migration tests for every schema upgrade.
- Reset behavior preserves/deletes the intended data.

## 4. Photo import tests
- User cancels picker.
- Valid JPEG, PNG and supported HEIF/HEIC inputs where platform supports them.
- EXIF rotated images.
- Very large image dimensions.
- Corrupt image.
- Unsupported format.
- URI permission unavailable after process death.
- Private copy and thumbnail generation.
- Low-storage and decode failure behavior.
- Verify image content is not sent over network.

## 5. UI and interaction tests
- First launch and home navigation.
- Collection and level selection.
- Locked/unlocked/completed level states.
- Continue playing.
- Drag from bottom tray to correct target.
- Incorrect drop returns piece to tray.
- Tray scroll does not accidentally drag a piece.
- Piece drag does not scroll tray.
- Correct placement feedback and lock.
- Hint and preview behavior.
- Pause/resume and exit save.
- Completion screen and next-level navigation.
- Daily challenge completed state.
- Gallery filtering and opening.
- Achievement progress/unlock display.
- System back and app background/foreground.

## 6. Device matrix
At minimum test:
- Small phone viewport.
- Typical mid-range Android phone.
- Large phone.
- Tablet or large-screen device if supported.
- Lowest supported Android API.
- Current target Android API.

Record actual device model, Android version, screen size/density and test build.

## 7. Performance and reliability
- Frame pacing during piece drag and snap.
- Image decode time.
- Memory peak for 144 and 256 pieces.
- Repeated start/exit/reopen cycles.
- Long session stability.
- Rapid taps and duplicate event protection.
- Low-memory process recreation.
- App startup and home screen responsiveness.
- Battery impact during a long puzzle session.

## 8. Offline verification
- Install and launch with network disabled.
- Play classic level to completion.
- Import a photo while offline.
- Resume an active session offline.
- Complete daily challenge offline.
- Open completed gallery offline.
- Confirm no unexpected network requests.

## 9. Accessibility checks
- TalkBack labels for controls and level tiles.
- Minimum touch target size.
- Text scaling.
- Contrast.
- Non-color-only status indicators.
- Reduced motion.
- Clear error messages and recovery actions.

## 10. Release gates (measurable)
All gates must pass on the agreed reference devices and lowest supported API.

Correctness and reliability:
- Zero unresolved critical or high-severity defects.
- 100 percent of engine unit tests pass, including edge complementarity for all counts.
- 100 percent of migration tests pass for every schema version.
- Crash-free sessions at or above 99.5 percent over a 200-session test run.
- Zero session-loss failures in 50 background/foreground and process-death cycles.
- Zero duplicate completion, gallery or achievement rows after 20 repeated completion triggers per mode.

Performance:
- Frame time at or below 16.6ms (p95) during drag and snap on the reference mid-range device.
- Cold start to first frame at or below 2.0s on the reference mid-range device.
- Peak memory at or below 256MB for a 256-piece puzzle; at or below 192MB for 144 pieces.
- No main-thread image decode or database call in a strict-mode run.

Content and privacy:
- 100 of 100 classic levels have a distinct image and a complete license record.
- Zero network calls in a full offline playthrough (verified with a proxy or network capture).
- Zero broad storage permissions in the merged manifest.

Accessibility:
- Every interactive element has a label and a 48dp target.
- All flows are completable with TalkBack and with text scale at 200 percent.
- Contrast meets WCAG AA for text.

Release artifact:
- Signed release build installs and launches on the lowest supported API and the current target API.
- Owner approves the release.
