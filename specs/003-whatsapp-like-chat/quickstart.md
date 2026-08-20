# Quickstart: WhatsApp-like Chat Foundation

## Prerequisites

- Android Studio Hedgehog (2023.1.1+) or later
- Android SDK 34
- Emulator or device running API 26+
- Build the project once: `./gradlew :app:assembleDebug`

## Validation Scenarios

### Scenario 1: Voice Message Recording & Playback

1. Open the chat screen with any conversation.
2. Tap and hold the microphone icon in the input bar.
3. **Expected**: Recording starts, timer counts up, waveform animates.
4. Release to stop recording → preview screen shown.
5. Tap play → audio plays, waveform animates in sync.
6. Tap send → voice message appears as a bubble in chat.
7. Tap the received voice message bubble → audio plays.
8. **Pass**: Full cycle without crashes, audio audible, duration displayed.

### Scenario 2: Media Compression & Storage Saving

1. Open chat and attach a 12 MP photo (4MB+).
2. **Expected**: Photo is compressed before send confirmation.
3. Send the photo.
4. Open chat settings → Storage Usage.
5. **Expected**: Shows original size vs compressed size, per-conversation breakdown.
6. Enable Smart Cleanup (default), wait or mock past the retention period.
7. **Expected**: Local file deleted, thumbnail remains visible in chat.
8. **Pass**: Media sent compressed, storage stats accurate, cleanup removes file.

### Scenario 3: Theme & Wallpaper Customization

1. Open chat settings → Appearance.
2. Select "Dark" theme.
3. **Expected**: Chat bubbles, background, and text update immediately to dark theme.
4. Select a custom wallpaper image from gallery.
5. Adjust dimming slider.
6. **Expected**: Wallpaper appears behind chat, dimming affects readability as expected.
7. **Pass**: Theme + wallpaper applied without layout glitches.

### Scenario 4: Partner Profile Media Gallery

1. Partner's profile page should show a "Media" tab.
2. Tap Media tab.
3. **Expected**: Chronological grid of all shared photos, videos, documents.
4. Tap filter by "Videos" → only videos shown.
5. Tap a media item → opens full-screen viewer.
6. **Pass**: Gallery loads within 2 seconds, filter works, viewer opens.

### Scenario 5: Message Search

1. Open chat → tap search icon (magnifying glass).
2. Type a keyword that appears in past messages.
3. **Expected**: Results appear as you type, grouped by date, with message preview and avatar.
4. Tap a result.
5. **Expected**: Chat scrolls to the exact message, briefly highlights it yellow.
6. **Pass**: Search completes in <500ms for 50k messages, navigation is accurate.

### Scenario 6: Chat Fluidity (Performance)

1. Open a conversation with 5000+ messages (generate via sync or DB seed).
2. Rapidly scroll from bottom to top.
3. **Expected**: Smooth 60 fps scrolling, no blank placeholders, no jank.
4. Scroll back to bottom while a new incoming message arrives.
5. **Expected**: Auto-scrolls to bottom only if user was near bottom.
6. **Pass**: 60 fps confirmed (Profile GPU rendering shows green bar).

## Test Commands

```bash
# Run all unit tests for chat feature
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.ui.screens.ChatViewModelTest"

# Run instrumentation tests (requires emulator/device)
./gradlew :app:connectedAndroidTest

# Run specific audio tests
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.ui.screens.ChatViewModelTest*audio*"
```

## Database Verification

```sql
-- Verify FTS works (via adb shell)
sqlite3 /data/data/com.example.lovyn/databases/lovyn.db
.tables
PRAGMA table_info(message_fts);
SELECT * FROM message_fts WHERE content MATCH 'search_term';
```

## Rollback

If feature causes issues:
- Restore `MessageEntity.kt`, `ChatSettings.kt`, `AppDatabase.kt` from git
- Uninstall app (clears DB schema)
- Or: downgrade app version with migration rollback

For full details on data model: see [data-model.md](data-model.md)
For contract interfaces: see [contracts/](contracts/)
