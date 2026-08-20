# Research: Chat Scroll Jank & Media Rendering Fixes

## Root Cause Analysis

### Findings from Code Audit

After auditing the live code paths for each message type during scroll, the following root causes were identified:

#### 1. Audio State Collection Per-Item (Major)

Every `AudioPlayer` composable (one per voice message) collects **four separate StateFlows** from `ChatViewModel`:

```
viewModel.currentlyPlayingUrl.collectAsState()
viewModel.isPlaying.collectAsState()
viewModel.playbackProgress.collectAsState()
viewModel.playbackDuration.collectAsState()
```

During audio playback, `playbackProgress` updates at ~30-60 Hz (every frame or every other frame). This means **every visible voice message recomposes on every progress tick**, even though only one is playing. If 5-8 voice messages are visible, that's 5-8x the recomposition cost per frame.

**Fix**: Hoist audio state collection to `ChatScreen` level. Pass only the relevant values (isActive, isPlaying, progress, duration) to the `AudioPlayer` for the *currently playing* URL. For non-active players, pass static defaults — no state collection needed.

#### 2. Rapid List Emissions on Status Updates (Major)

Every message status change (PENDING → SENT → DELIVERED → READ) emits a new list from `_allMessages` StateFlow. This triggers recomposition of **all visible items** in the LazyColumn, including media items that must re-check their Coil image models.

In a conversation with 50 visible items where 3 image messages are visible, a single status update causes:
- 50 item composable invocations
- 3 `SubcomposeAsyncImage` model equivalence checks
- Audio state re-collection (see #1)

**Fix**: Debounce rapid status updates with `flow.debounce(50ms).collectLatest` before emitting to the LazyColumn. Use `distinctUntilChanged` per-message to skip redundant emissions.

#### 3. Coil Image Model Instability (Medium)

In `MessageContent.kt` line 83:
```kotlin
model = message.mediaUrl?.let { if (it.startsWith("/")) File(it) else it }
```

Every recomposition creates a **new `File` instance** for local images. While Coil uses Equatable for model comparison, the `File` object's data is recomputed each time. With `SubcomposeAsyncImage`, the loading state machine triggers a brief "reloading" phase before recognizing the cache hit.

**Fix**: Memoize the model with `remember(message.mediaUrl) { ... }` so the `File` object is stable across recompositions. This gives Coil a stable key and avoids reloading.

#### 4. Audio Waveform Canvas Redraw (Medium)

`AudioPlayerComponent.kt` redraws the full waveform Canvas on every recomposition via 40-100 `drawLine` calls. While Canvas is GPU-accelerated, doing this for every visible voice message simultaneously adds measurable GPU work.

**Fix**: Use `remember` with a pre-computed list of `Bar` data objects (color, x, y, height, width) so the Canvas only recalculates geometry when the waveform or progress changes, not on every recomposition.

#### 5. Sticker AsyncImage (Minor)

Stickers use `AsyncImage` instead of `SubcomposeAsyncImage`:
```kotlin
AsyncImage(
    model = message.mediaUrl?.let { if (it.startsWith("/")) File(it) else it },
    ...
)
```

`AsyncImage` does not have a loading placeholder, so sticker loading may contribute to jank by triggering a full recomposition when the image resolves.

**Fix**: Switch to `SubcomposeAsyncImage` with a loading placeholder, matching the pattern used for image/video messages.

### What Was Ruled Out

| Suspect | Status | Reason |
|---------|--------|--------|
| Base64 thumbnail decode on main thread | ✅ Ruled out | `thumbnailBase64` is not decoded in chat components; only used in FeedScreen |
| File.exists() on main thread | ✅ Ruled out | No `File.exists()` calls found in chat item composables |
| Missing LazyColumn keys | ✅ Ruled out | `MessageList.kt` correctly uses `key = { it.id }` |
| Pagination / memory pressure | ✅ Ruled out | Jank happens even with few messages, regardless of scroll position |
| Database query on main thread | ✅ Ruled out | Room queries are already dispatched by the DAO pattern |

### Performance Impact Estimation

| Fix | Expected Improvement | Complexity |
|-----|---------------------|------------|
| Hoist audio state collection | 70-80% reduction in voice message recomposition | Medium |
| Debounce list emissions | 50-60% reduction in total recomposition during status flurries | Low |
| Memoize Coil image models | Eliminates spurious reloading on every recomposition | Low |
| Cache waveform Canvas data | 30-40% reduction in GPU draw calls per voice item | Low |
| Sticker SubcomposeAsyncImage | Minor improvement, prevents layout shift | Low |
