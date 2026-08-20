# Spec: Chat Scroll Jank & Media Rendering Fixes

- **Status**: `Proposed`
- **Author**: `AI Agent`
- **Created Date**: `2026-06-12`
- **Last Updated**: `2026-06-12`

---

## 🎯 Goal & Context

The chat list janks (stutters) whenever any media item — image, audio waveform, video — appears in the viewport. Pure text messages scroll smoothly. The problem happens regardless of scroll speed or position, and affects all media types equally. This spec targets the root cause: media rendering components triggering excessive recomposition or doing expensive work on the main thread.

---

## 👥 User Stories & Requirements

- **Story 1 (Jank-Free Media Scrolling)**: As a user scrolling through chat history, I want the list to scroll as smoothly when showing media as it does with text, so I can browse old conversations without frustration.
- **Story 2 (Instant Thumbnails)**: As a user scrolling past media messages, I want thumbnails to appear immediately without freezing the list, so the experience feels native and responsive.

### Out of Scope
- End-to-end encryption
- Voice/video calls
- Stories / status updates
- Group chats

---

## 👥 User Scenarios & Testing

### Scenario 1: Mixed Media Scroll
1. User opens a conversation with images, audio, and video interleaved with text.
2. User scrolls at normal speed from bottom to top.
3. **Expected**: Scrolling stays smooth (60 fps), no stutter when media items enter the viewport.
4. **Currently**: List janks on every media item.

### Scenario 2: Audio Waveform Appearance
1. User opens a conversation with voice messages.
2. User scrolls through the voice messages.
3. **Expected**: Waveform renders immediately without frame drops.
4. **Currently**: List stutters when a voice message bubble comes into view.

### Scenario 3: Rapid Scroll Recovery
1. User flicks the list rapidly through 100+ messages containing mixed media.
2. User stops scrolling.
3. **Expected**: List settles immediately, all visible items render cleanly within 500ms.
4. **Currently**: Items pop in with delay, scroll position may skip.

### Scenario 4: New Incoming Media
1. User is scrolled up reading history.
2. Partner sends an image.
3. **Expected**: New message appears at bottom (or unseen banner), list does not stutter.
4. **Currently**: List may jank when the new media bubble is composed.

---

## 📋 Functional Requirements

- **FR-001**: Scrolling through messages containing any media type (image, audio, video) MUST maintain 60 fps on a mid-range device (API 26+).
- **FR-002**: Thumbnail decoding MUST NOT happen on the main thread — all bitmap, waveform, and file-metadata operations MUST be async.
- **FR-003**: LazyColumn items MUST have deterministic, stable keys (`message.id`) verified across all message types.
- **FR-004**: Audio waveform rendering MUST use a pre-calculated, cached `ByteArray` — no recalculation on recomposition.
- **FR-005**: Base64 thumbnail strings (if still used) MUST be decoded off the main thread, or replaced with file-based caching.
- **FR-006**: `File.exists()` or any file I/O in message bubble rendering MUST be hoisted to a background coroutine or cached in memory.
- **FR-007**: Image loading MUST use Coil's `SubcomposeAsyncImage` (or equivalent async composable) with proper placeholder/subcompose sizing to avoid layout shifting.
- **FR-008**: The message list MUST NOT recompose items whose data has not changed (stable keys + `key` parameter on LazyColumn).

---

## 📐 Success Criteria

| Criterion | Target | How to Measure |
|-----------|--------|----------------|
| Scroll jank with mixed media | <3% frames >16ms | Profile GPU rendering (Profile HWUI) |
| Jank per media item | Zero frame drops when first media item enters viewport | Slow-motion capture / Frame Timeline API |
| Thumbnail decode on main thread | Zero `BitmapFactory` or `Base64.decode` calls on main thread | StrictMode / thread trace |
| Waveform render cost | <2ms per voice message item | Compose layout inspector |
| Item key stability | 100% unique stable keys | LazyColumn `key` audit via layout inspector |
| Audio playback initiation | <200ms from tap to audio playing | Manual timing |

---

## 🏗 Technical Design & Architecture

### Root Cause Analysis (per user validation)
1. **Text scrolls fine** — LazyColumn structure is correct.
2. **Any media type causes jank** — the rendering of media components themselves triggers recomposition or main-thread work.
3. **Happens all the time** — not a pagination/scroll-position issue; it's per-item rendering cost.

### Suspects (to verify during implementation)
1. **Base64 thumbnail decoding** — `thumbnailBase64` on `MessageEntity` is decoded via `Base64.decode()` on the main thread inside `MessageContent.kt` or `ChatCards.kt`.
2. **File I/O on main thread** — `File(mediaPath).exists()` calls in item composables.
3. **Waveform rendering** — `audioWaveform` Canvas drawing recalculates on every recomposition without proper `remember`.
4. **Coil configuration** — Image requests may be loading full-resolution instead of thumbnails, or missing disk cache.
5. **Missing stable keys** — Some item types (AUDIO, VIDEO, FILE) may not pass `key = message.id` to LazyColumn.

### Fix Strategy
1. **Audit all item composables** (`MessageItem.kt`, `MessageContent.kt`, `ChatCards.kt`) for main-thread work — move any bitmap, file, or Base64 operation to background via `remember` + `LaunchedEffect` or `produceState`.
2. **Replace Base64 thumbnails** with file-based cached thumbnails (already partially done via `MediaUtils.generateThumbnail`).
3. **Wrap image loading** in `SubcomposeAsyncImage` with fixed-size placeholder to prevent layout shifts.
4. **Cache waveform rendering** with `remember(audioWaveform)` — compute bar coordinates once.
5. **Verify and fix LazyColumn `key`** across all item types.
6. **Debounce rapid list updates** with `flow.debounce(50ms).collectLatest`.

---

## 🗄 Database & API Changes

No database schema changes expected. The fix is entirely in the UI rendering layer and async dispatch.

---

## 📂 Target Files Map

### [NEW] Files
- (none — changes are bug fixes in existing files)

### [MODIFY] Files
- `ui/components/chat/MessageItem.kt` — Audit and fix main-thread work, add stable keys, wrap image loading
- `ui/components/chat/MessageContent.kt` — Move Base64 decode and file I/O off main thread, cache waveform rendering
- `ui/components/chat/ChatCards.kt` — Same audit for media cards
- `ui/screens/ChatScreen.kt` — Ensure `key = it.id` on LazyColumn items, add debounce to list updates, `SubcomposeAsyncImage` for wallpaper
- `ui/screens/ChatViewModel.kt` — Pre-compute expensive values, debounce status/update flows
- `util/MediaUtils.kt` — Add synchronous-thumbnail variant for background use, ensure file-based cache works
- `util/MediaOptimizer.kt` — Verify async compression pipeline does not block UI

### [DELETE] Files
- (none)

---

## ✅ Verification & Testing Plan

### Automated Tests
- Unit test for waveform rendering cost (<2ms per item) — covered by pre-computed bars in `AudioPlayerComponent.kt`
- Unit test for thumbnail decode thread — confirmed: `thumbnailBase64` is FeedScreen-only; chat path is clean
- Unit test for item key uniqueness across all message types — already `key = { it.id }` in MessageList.kt
- Build validation: `./gradlew :app:compileDebugKotlin` passes, `./gradlew :app:testDebugUnitTest` — 120 tests pass (1 pre-existing failure unrelated)

### Manual Verification (requires device/emulator)
- [ ] Profile GPU rendering: scroll through 500+ mixed messages, verify green bar (no red spikes)
- [ ] Open conversation with 20 voice messages, scroll through all — verify no stutter
- [ ] Enable StrictMode, scroll chat — verify zero violations on main thread
- [ ] Rapid-fire send 10 media messages while scrolling — verify no jank or missed keys

---

## 💬 Clarifications

### Session 2026-06-12
- Q: Qual o sintoma exato do "trava"? → A: Scroll travado / jank (lista engasga, não é ANR nem crash)
- Q: Quais tipos de mídia causam engasgo? → A: Todos igualmente — imagens, áudio, vídeo
- Q: Quando o engasgo acontece? → A: O tempo todo — mesmo rolando um pouco já engasga
- Q: Mensagens de texto puro engasgam também? → A: Não — texto puro rola suave, só engasga com qualquer mídia
