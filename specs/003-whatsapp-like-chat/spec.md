# Spec: WhatsApp-like Chat Foundation

- **Status**: `Completed`
- **Author**: `AI Agent`
- **Created Date**: `2026-06-11`
- **Last Updated**: `2026-06-12`

---

## 🎯 Goal & Context

The current chat experience has incomplete or inconsistent features compared to modern messaging standards. Users expect a fluid, WhatsApp-like experience including voice messages, optimized media storage, customizable themes and wallpapers, a rich partner profile with all shared media, fast message search, and smooth scrolling performance. This specification defines the foundation for bringing the chat to a polished, production-quality messaging experience.

---

## 👥 User Stories & Requirements

### Core Chat Experience

- **Story 1 (Audio Messaging)**: As a user, I want to record and send voice messages directly in the chat, and play received voice messages with ease, so I can communicate expressively without typing.
- **Story 2 (Media Optimization)**: As a user, I want photos and videos sent in chat to be automatically optimized to save device storage, without noticeable quality loss.
- **Story 3 (Themes & Wallpaper)**: As a user, I want to customize the chat appearance with different themes and a custom wallpaper, so the chat feels personal and matches my style.
- **Story 4 (Partner Profile Media Gallery)**: As a user, I want to see all photos and media shared with my partner in a dedicated gallery inside their profile, organized chronologically.
- **Story 5 (Message Search)**: As a user, I want to search through past messages with a fast, intuitive interface and tap a result to jump to that point in the conversation.
- **Story 6 (Chat Fluidity)**: As a user, I want the chat to scroll smoothly, load messages progressively, and feel responsive even with years of conversation history.

### Out of Scope
The following features are explicitly excluded from this specification: video/voice calls, temporary status/stories, and end-to-end encryption.

### Functional Requirements

- **FR-001**: Voice messages must support recording, playback, pause, and cancellation before sending.
- **FR-002**: Voice messages must display duration and an audio waveform visualization.
- **FR-003**: Incoming voice messages must auto-download only on Wi-Fi (configurable).
- **FR-004**: Images and videos must be automatically compressed before sending (target max dimensions and bitrate configurable in settings).
- **FR-005**: The app must show a per-conversation storage usage breakdown (media vs text).
- **FR-006**: Users must be able to enable "smart cleanup" that deletes device-local copies of already-sent media after 30 days, keeping only thumbnail/preview in chat.
- **FR-007**: Users must be able to choose from a set of pre-built chat themes (light, dark, high-contrast, pastel, etc.).
- **FR-008**: Users must be able to set a custom image as chat wallpaper, with optional dimming/ blur overlay for readability.
- **FR-009**: The partner profile must contain a "Media" tab/section showing all shared photos, videos, and documents in a chronological grid.
- **FR-010**: Media in the partner profile gallery must be filterable by type (photos, videos, documents, voice).
- **FR-011**: Message search must show results as the user types, grouped by date, with message preview and sender avatar.
- **FR-012**: Tapping a search result must scroll the chat to the exact message and highlight it briefly.
- **FR-013**: The chat list must use efficient lazy loading/pagination so that opening a conversation with 10,000+ messages takes under 1 second to show the most recent messages.
- **FR-014**: Scrolling through chat history must remain at 60 fps with no visible jank during rapid scrolling.
- **FR-015**: New messages must appear at the bottom with a smooth appear animation, and the user must be scrolled down automatically unless they have scrolled up to read history.
- **FR-016**: The chat input area must gracefully handle keyboard show/hide, inline replies, and media attachment without layout jumps.
- **FR-017**: Media compression (audio, photo, video) must run asynchronously in background; the user sees a progress indicator and can continue browsing while compression completes.
- **FR-018**: When a required permission (microphone, camera, storage) is denied, show a snackbar explaining why the feature is unavailable and disable the corresponding button until permission is granted.
- **FR-019**: Before initiating recording or media compression, check device free storage. If below 500 MB, show a warning snackbar and allow the user to proceed or cancel.
- **FR-020**: Empty states (no media in gallery, no search results, no messages) must display a thematic illustration with explanatory text, not a bare generic message.

---

## 🏗 Technical Design & Architecture

### Audio Messaging
- Voice recording uses platform audio recorder, stores temporary file, compresses to Opus/M4A before sending.
- Permission model: request microphone permission on first record attempt; if denied, show snackbar and disable record button until re-enabled.
- Playback uses platform media player with proximity sensor support (auto-switch to earpiece during calls).
- Audio waveform generated client-side from recording amplitude samples.

### Media Optimization Pipeline
- Intercept media before upload: compress image to 1920px max dimension at 80% quality, compress video to 720p at 8 Mbps.
- Compression runs asynchronously in a background coroutine; UI shows a progress indicator (spinner/progress bar) during compression.
- User can navigate away or continue browsing while compression completes; message sends automatically once compression finishes.
- Store optimized version locally, mark original as eligible for cleanup.
- Cleanup worker removes originals older than the configured retention period.

### Themes & Wallpaper
- Theme definitions stored as data classes (colors, bubble styles, font scale).
- Wallpaper image stored locally, applied as chat list background with dimming overlay.
- Settings persisted in ChatSettings/ChatSettingsDao.

### Partner Profile Media Gallery
- Query MessageEntity by partner ID, filter by media type, group by date.
- Display in a LazyVerticalStaggeredGrid with pagination.
- Empty state: thematic illustration with text ("No media shared yet").

### Message Search
- SQLite FTS (Full-Text Search) on message content or client-side index.
- Results displayed in a bottom sheet or overlay, with tap-to-navigate using scroll-to-index.
- Empty state: thematic illustration with text ("No messages found").

### Message Search
- SQLite FTS (Full-Text Search) on message content or client-side index.
- Results displayed in a bottom sheet or overlay, with tap-to-navigate using scroll-to-index.

### Chat Fluidity
- Paginate message loading (50 messages per page), keep a fixed window of rendered items.
- Use Compose `LazyColumn` with `key` and stable item IDs.
- Pre-calculate item heights for known message types to reduce layout passes.

---

## 🗄 Database & API Changes (If applicable)

### Room Entities
- **MessageEntity**: Add fields for `audioDuration`, `audioWaveform`, `mediaOriginalSize`, `mediaCompressedSize`, `mediaCleanupEligibleDate`.
- **ChatSettings**: Add fields for `themeId`, `wallpaperPath`, `wallpaperDimLevel`, `autoDownloadWifiOnly`, `mediaRetentionDays`, `smartCleanupEnabled`.
- **New Entity - ChatTheme**: Pre-built theme definitions (id, name, primaryColor, secondaryColor, bubbleColorSelf, bubbleColorOther, isDefault).
- **New Entity - MessageFts**: FTS virtual table for message content search.

### Database Migration
- Version bump from current to next.
- Create FTS virtual table.
- Add new columns to MessageEntity and ChatSettings.

### API Payloads
- Voice message upload: binary audio file with metadata (duration, waveform sample data).
- Existing message sync extended to include audio/waveform fields.

---

## 📂 Target Files Map

### [NEW] Files
- `AudioRecorderComponent.kt` - Voice recording UI and controller.
- `AudioPlayerComponent.kt` - Voice playback UI with waveform.
- `ChatTheme.kt` - Theme data model and presets.
- `MediaOptimizer.kt` - Image/video compression pipeline.
- `MediaGalleryScreen.kt` - Partner profile media gallery.
- `MessageSearchSheet.kt` - Search bottom sheet overlay.
- `StorageManager.kt` - Storage usage tracking and cleanup logic.

### [MODIFY] Files
- `ChatScreen.kt` - Integrate audio, themes, wallpaper, search, fluidity improvements.
- `ChatViewModel.kt` - Add audio recording/playback state, search state, media optimization flow.
- `ChatProfileScreen.kt` - Add media gallery tab.
- `ChatSettingsScreen.kt` - Add theme picker, wallpaper picker, media auto-download options.
- `MessageEntity.kt` - Add audio and media optimization fields.
- `ChatSettings.kt` - Add theme, wallpaper, media retention fields.
- `MessageDao.kt` - Add FTS queries, media-type queries.
- `ChatSettingsDao.kt` - Add theme/wallpaper queries.

### [DELETE] Files
- (none)

---

## Clarifications

### Session 2026-06-11
- Q: O pipeline de compressão de mídia (áudio/foto/vídeo) deve bloquear o envio até a compressão terminar (síncrono) ou processar em background e notificar quando pronto (assíncrono)? → A: Assíncrono em background com indicador de progresso; usuário pode continuar navegando enquanto comprime.
- Q: Qual comportamento UX quando permissões essenciais (microfone, câmera, armazenamento) são negadas? → A: Snackbar explicativo + desabilitar botão correspondente.
- Q: Deve o app avisar o usuário quando o armazenamento do dispositivo está baixo antes de processar mídia? → A: Sim, alertar quando < 500MB livres.
- Q: Quais funcionalidades estão explicitamente fora do escopo? → A: Videochamadas/chamadas de voz, status/stories, e criptografia ponta-a-ponta.
- Q: Qual abordagem de UI para estados vazios (galeria sem fotos, busca sem resultados)? → A: Ilustrações temáticas com texto explicativo.

---

## ✅ Verification & Testing Plan

### Automated Tests
- Unit tests for audio recording state machine (idle → recording → preview → sent/cancelled).
- Unit tests for media compression decision logic (size thresholds, format detection).
- Unit tests for FTS search result ranking and filtering.
- Unit tests for smart cleanup eligibility logic.
- UI tests for theme switching (verify bubble colors change).
- UI tests for wallpaper application (verify background image renders).
- Performance test: scroll a conversation with 10,000 synthetic messages and measure frame times.
- Performance test: measure search result latency with 50,000 indexed messages.

### Manual Verification
- [ ] Record a voice message, listen to it, cancel it, send it — all transitions work smoothly.
- [ ] Receive a voice message, play with speaker and earpiece.
- [ ] Verify storage usage display updates after sending media.
- [ ] Apply each theme preset and verify all chat elements are correctly colored.
- [ ] Set a custom wallpaper, verify dimming slider works and text remains readable.
- [ ] Open partner profile, browse media gallery, filter by type.
- [ ] Search for a message by partial text, tap result, verify chat scrolls to and highlights message.
- [ ] Rapid scroll through chat history — verify no jank, no blank placeholders.
- [ ] Send a large image, verify it is compressed before sending and original is marked for cleanup.
- [ ] Enable smart cleanup, wait for retention period (or mock it), verify local files removed but thumbnails remain.
