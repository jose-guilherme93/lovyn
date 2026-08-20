# Spec: Chat Screen Unit Tests — Message Communication

- **Status**: `Completed`
- **Author**: `AI Agent`
- **Created Date**: `2026-06-10`
- **Last Updated**: `2026-06-10`

---

## Goal & Context

The `ChatViewModel` is the core of message communication in Lovyn. It handles sending text, images, audio, video, files, stickers, and video notes — as well as editing, deleting, reacting, and retrying messages, plus syncing with a partner via Ktor. Despite its complexity, there are **zero unit tests** covering any of these flows.

This spec defines a comprehensive test suite to ensure every message-related operation in `ChatViewModel` works correctly, data integrity is preserved, and edge cases are handled without regressions.

---

## User Stories & Requirements

- **Requirement A**: Every message type (TEXT, IMAGE, AUDIO, VIDEO, FILE, STICKER, VIDEO_NOTE) must produce the correct `Message` object and call `chatRepository.sendMessage`.
- **Requirement B**: `editMessage` must reject edits older than 2 hours and correctly persist the updated message.
- **Requirement C**: `deleteMessage` must remove the message and optionally delete its associated media file.
- **Requirement D**: `reactToMessage` must call `chatRepository.updateReaction` with the correct emoji.
- **Requirement E**: `retryMessage` must locate the failed message and re-invoke `sendMessage`.
- **Requirement F**: Audio player state (`toggleAudio`, `seekTo`, `playAudio`, `stopAudio`) must transition correctly and never leave stale state.
- **Requirement G**: File size validation in `sendFile` must reject files >120MB.
- **Requirement H**: `loadMoreMessages` must increase the message limit by 50.

---

## Technical Design & Architecture

### Test Approach

- **Framework**: JUnit 4 (already in dependencies) + manual fakes for `IChatRepository`, `SettingsRepository`, `DatabaseProvider`, and `HttpClientProvider`.
- **Architecture**: Each test creates a `ChatViewModel` with injected fakes and exercises one operation at a time.
- **No Android dependencies in ViewModel logic tests**: Use fakes to decouple from `Application`, `Context`, and `MediaPlayer`.

### Fake Classes Needed (in test source)

| Fake | Purpose |
| :--- | :--- |
| `FakeChatRepository : IChatRepository` | In-memory message store, tracks `sendMessage` calls. |
| `FakeSettingsRepository` | Returns controlled `partnerName`, `myName`, etc. |
| `FakeMessageDao` | In-memory DAO for `editMessage` and `deleteMessage` paths. |
| `FakeSettingsDao` | Returns controlled settings for sync/partner tests. |

### Test Structure

```
app/src/test/java/com/example/lovyn/ui/screens/
├── ChatViewModelTest.kt          # Core message operations
└── fakes/
    ├── FakeChatRepository.kt
    ├── FakeSettingsRepository.kt
    └── FakeDaos.kt
```

### Test Plan per Method

#### `sendMessage(text)`
- sends a TEXT message with correct `senderId`
- sends a TEXT message with `replyToId` when `replyingTo` is set
- clears `replyingTo` after sending
- logs the message via `Logger`

#### `sendImage(uri, caption, forceHD)`
- creates an IMAGE message with correct `mediaUrl`
- generates thumbnail and attaches it
- handles caption being blank (defaults to "Foto")
- handles `forceHD = true` and `forceHD = false`

#### `sendVideo(uri, caption, expirationHours)`
- creates a VIDEO message with correct `mediaUrl`
- generates thumbnail and attaches it
- sets `expiresAt` when `expirationHours` is provided
- resets `isRecordingVideo` flag on `LovynSyncServer`

#### `sendAudio(file)`
- copies file to permanent location
- creates an AUDIO message with correct `mediaUrl`

#### `sendFile(uri, expirationHours)`
- creates a FILE message with correct `fileName` and `fileSize`
- **rejects files over 120MB** (does not call `sendMessage`)

#### `sendVideoNote(uri)`
- generates thumbnail
- creates a VIDEO_NOTE message
- handles exception when file copy fails

#### `sendSticker(stickerUrl)`
- creates a STICKER message with correct `mediaUrl`

#### `editMessage(messageId, newText)`
- updates message text and sets `isEdited = true`
- preserves original `timestamp`
- **does nothing if message is older than 2 hours**
- **does nothing if `newText` is blank**
- calls Ktor sync endpoint

#### `deleteMessage(messageId)`
- calls `chatRepository.deleteMessage`
- deletes associated media file when it exists
- handles missing media file gracefully

#### `reactToMessage(messageId, emoji)`
- calls `chatRepository.updateReaction` with the emoji
- handles `emoji = null` (removes reaction)
- calls Ktor sync endpoint

#### `retryMessage(messageId)`
- finds message and calls `chatRepository.sendMessage` again

#### `getMessageInfo(messageId)`
- returns correct metadata for TEXT messages (bytes, characters)
- returns correct metadata for media messages (file size, path)
- handles missing message (returns empty map)
- handles missing file (returns error info)

#### Audio Player
- `toggleAudio(url)`: starts playback when no audio is playing
- `toggleAudio(url)`: pauses when same URL is already playing
- `toggleAudio(url)`: switches to new audio when different URL is playing
- `seekTo(url, progress)`: seeks to correct position
- `stopAudio()`: releases MediaPlayer and resets all state
- `onCleared()`: releases both MediaPlayer and MediaRecorder

#### `loadMoreMessages()`
- increases `_limit` by 50
- emits updated message list via `messages` flow

---

## Target Files Map

### [NEW] Files
- `ChatViewModelTest.kt` — Main test class for all message operations
- `FakeChatRepository.kt` — In-memory fake implementing `IChatRepository`
- `FakeSettingsRepository.kt` — Fake for `SettingsRepository`
- `FakeDaos.kt` — Fakes for `MessageDao` and `SettingsDao`

### [MODIFY] None (tests only)

### [DELETE] None

---

## Dependencies

No new production dependencies. For testing, consider adding a mocking library if fakes become unwieldy:

```kotlin
// In app/build.gradle.kts
testImplementation("io.mockk:mockk:1.13.12")
```

However, all tests in this spec are achievable with manual fakes and JUnit 4.

---

## Verification & Testing Plan

### Automated Tests

```bash
# Run ChatViewModel unit tests only
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.ui.screens.ChatViewModelTest"

# Run all unit tests
./gradlew :app:testDebugUnitTest
```

### Manual Verification
- [ ] All tests pass with green status.
- [ ] Tests cover every public method in `ChatViewModel` that deals with message operations.
- [ ] Edge cases (blank text, null URIs, 2-hour edit limit, 120MB file cap) are covered.
- [ ] No existing tests are modified or deleted.
