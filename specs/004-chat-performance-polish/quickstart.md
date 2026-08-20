# Quickstart: Chat Scroll Jank & Media Rendering Fixes

## Prerequisites

- Android Studio Hedgehog (2023.1.1+) or later
- Android SDK 34
- Emulator or device running API 26+ (mid-range recommended for validation)
- Build the project once: `./gradlew :app:assembleDebug`

## Validation Scenarios

### Scenario 1: Mixed Media Scroll (Primary)

1. Open a conversation with 20+ messages including images, voice messages, and text interleaved.
2. Scroll rapidly from bottom to top, then back to bottom.
3. **Expected**: Smooth 60 fps scrolling. No stutter when media items enter the viewport.
4. **Fail**: List janks/stutters visibly on media items.
5. **Remediation**: Profile with Profile GPU Rendering (developer options).

### Scenario 2: Voice Message During Scroll

1. Open a conversation with 10+ voice messages.
2. Play one voice message.
3. While it plays, scroll through the list of voice messages.
4. **Expected**: Playing audio continues smoothly, scrolling does not stutter, waveform updates only on the actively playing item.
5. **Fail**: Stutter on every voice message in viewport during playback.

### Scenario 3: Rapid Status Updates

1. Send 5 images in quick succession from a test script or by switching accounts.
2. Observe the list as each message transitions PENDING → SENT → DELIVERED.
3. **Expected**: Status icons update without list stutter or repositioning.
4. **Fail**: List jumps or janks on each status transition.

### Scenario 4: StrictMode Compliance

1. Enable StrictMode in debug build.
2. Scroll through the entire conversation.
3. **Expected**: Zero StrictMode thread violations logged.
4. **Fail**: Base64 decode, File I/O, or disk read on main thread logged.

## Test Commands

```bash
# Run all unit tests for chat scroll performance
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.ui.screens.ChatViewModelTest"

# Run specific performance/debounce tests (add after implementation)
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.ui.screens.ChatViewModelTest*debounce*"
```

## Profile GPU Rendering (Developer Options)

1. Settings → Developer Options → Profile GPU Rendering → "On screen as bars".
2. Open the chat conversation.
3. Scroll through mixed media content.
4. **Pass**: Bars are mostly green (<16ms per frame). Red bars (>16ms) <3% of total frames.
5. **Fail**: Frequent red bars, especially on media items.

## Rollback

If feature causes regressions:
- Revert modified files from git: `git checkout -- app/src/main/java/com/example/lovyn/ui/components/chat/ app/src/main/java/com/example/lovyn/ui/screens/ app/src/main/java/com/example/lovyn/util/`
- No database migration to reverse (no schema changes).

For full details on root causes: see [research.md](research.md)
For data model: see [data-model.md](data-model.md) (no changes)
