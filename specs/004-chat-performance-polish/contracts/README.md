# Contracts: Chat Scroll Jank & Media Rendering Fixes

No new interfaces, no new API contracts. All fixes are internal to existing composables and ViewModel flows.

## Changed Contracts

### ChatViewModel → Composables (Audio State)

**Before**: Each `AudioPlayer` (per voice message) individually collects `currentlyPlayingUrl`,
`isPlaying`, `playbackProgress`, `playbackDuration` from ViewModel.

**After**: `ChatScreen` collects these states once and passes them down. `AudioPlayer`
receives only the values relevant to its specific URL:

```
// ChatScreen collects:
val currentlyPlayingUrl by viewModel.currentlyPlayingUrl.collectAsState()
val isPlaying by viewModel.isPlaying.collectAsState()
val playbackProgress by viewModel.playbackProgress.collectAsState()
val playbackDuration by viewModel.playbackDuration.collectAsState()

// Passed to MessageList → MessageItem → AudioPlayer:
// AudioPlayer only gets:
//   isActive = (url == currentlyPlayingUrl)
//   isPlaying (if isActive, else false)
//   progress (if isActive, else 0f)
//   duration (if isActive, else 0)
```

This eliminates N-1 redundant recompositions per visible voice message during playback.

### ChatViewModel → LazyColumn (Message List)

**Before**: `_allMessages` StateFlow emits on every status update immediately.

**After**: A debounced derived flow:
```
val debouncedMessages = _allMessages
    .debounce(50)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
```

This batches rapid status updates (e.g., 5 messages going PENDING→SENT→DELIVERED) into
a single list emission, reducing recomposition from 15 passes to 1.

### MessageItem Coil Model Contract

**Before**:
```
model = message.mediaUrl?.let { if (it.startsWith("/")) File(it) else it }
```

**After**:
```
val model = remember(message.mediaUrl) {
    message.mediaUrl?.let { if (it.startsWith("/")) File(it) else it }
}
```

Contract: `mediaUrl` stability determines model identity. Same `mediaUrl` → same `File`
instance → Coil cache hit. No reloading on unrelated recompositions.

### AudioPlayerComponent Canvas Contract

**Before**: Canvas recalculates bar geometry on every draw frame.

**After**: Pre-compute bar data in `remember(waveform, progress)`:
```
data class WaveformBar(val x: Float, val y: Float, val height: Float, val width: Float, val color: Color)

val bars = remember(waveform, progress, primaryColor, onSurfaceColor) {
    computeBars(waveform, progress, primaryColor, onSurfaceColor)
}
Canvas(modifier = Modifier.fillMaxSize()) {
    bars.forEach { bar ->
        drawLine(bar.color, Offset(bar.x, bar.y), Offset(bar.x, bar.y + bar.height), bar.width)
    }
}
```

Contract: bars recompute only when waveform data, progress, or theme colors change —
not on every composition frame.
