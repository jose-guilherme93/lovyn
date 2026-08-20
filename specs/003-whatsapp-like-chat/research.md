# Research: WhatsApp-like Chat Foundation

## Audio Messaging

### Decision
Use Media3 (ExoPlayer) for audio playback and `MediaRecorder` with `OutputFormat.MPEG_4` + `AudioEncoder.AAC` for recording.

### Rationale
- Project already uses ExoPlayer (Media3) for video playback — reuse avoids adding a new dependency.
- `MediaRecorder` is the standard Android API for audio capture with built-in file output.
- AAC in M4A container is universally playable, has good compression-to-quality ratio, and is natively supported by Android's `MediaPlayer`/`ExoPlayer`.

### Alternatives Considered
- **Opus/OGG**: Better compression but not natively supported by `MediaRecorder`; would require a native library (e.g., libopus via JNI), adding complexity.
- **Raw PCM**: Uncompressed, huge files, no benefit.
- **AudioRecord**: Lower-level, more control but also more code; `MediaRecorder` is sufficient.

### Audio Waveform
- Record amplitude samples at regular intervals during recording (~50ms).
- Normalize and store as a compact byte array (e.g., 100 samples for a 5s clip).
- Render as a `Canvas`-based Compose component with bars representing relative amplitude.

---

## Media Optimization

### Decision
Use `BitmapFactory` with `Options.inSampleSize` for image downscaling + `CompressFormat.WEBP_LOSSY` at 85% quality. Use `MediaCodec` for video transcode to 720p H.264.

### Rationale
- WebP is supported on API 26+, offers ~30% smaller files than JPEG at same quality.
- `BitmapFactory.inSampleSize` is the most efficient way to load and resize images in Android — no extra dependency.
- `MediaCodec` is the standard for video transcoding on Android; the project likely already uses it.

### Alternatives Considered
- **libc++/FFmpeg**: Overkill for simple resize + re-encode; `MediaCodec` is built-in and sufficient.
- **JPEG**: Still supported but larger; WebP is superior for chat media.
- **Coil transformations**: Can handle image resize at display time, but for storage saving we need to compress before upload.

### Smart Cleanup
- Worker runs daily via WorkManager `PeriodicWorkRequest`.
- Queries `MessageEntity` for messages where `mediaCleanupEligibleDate < now()` and `mediaCompressedSize > 0`.
- Deletes local media files, marks `mediaLocalPath = null`, UI shows thumbnail-only placeholder.

---

## Themes & Wallpaper

### Decision
Theme definitions as Room entities stored in a new `chat_theme` table. Wallpaper as a local file path stored in `ChatSettings`. Dimming via `Drawable` overlay with alpha.

### Rationale
- Room entities allow users to create custom themes in the future and sync them.
- File path approach is standard for Android wallpaper — image loaded via `BitmapFactory` or Coil.
- Dimming overlay at composable level avoids modifying actual wallpaper file.

### Alternatives Considered
- **DataStore/SharedPreferences**: Simpler but not synced; Room aligns with project's existing pattern.
- **Hardcoded themes**: Less flexible; Room allows future customization/sync.

---

## Message Search

### Decision
Use Room FTS4 virtual table (`MessageFts`) with `content=MessageEntity` and `languageId=binary` (for Portuguese text support). Implement search as a `Flow<List<MessageSearchResult>>` driven by a `query` MutableStateFlow.

### Rationale
- FTS4 is built into SQLite, requires no external dependency.
- `content=` links to existing `MessageEntity` table — no data duplication for the content.
- Reactive Flow pattern matches the project's existing architecture.

### Alternatives Considered
- **FTS5**: Newer but requires Android 10+; FTS4 is available on all supported API levels.
- **In-memory index (Trie/Map)**: Would need to rebuild on app start, doesn't scale to 50k messages.
- **Elasticsearch/remote search**: Overkill for a local-only couple chat; no server needed.

---

## Chat Fluidity

### Decision
- Paginate message loads at 50 messages per page.
- Use `LazyColumn` with `key = message.id` and stable items.
- Pre-calculate item fixed heights for known message types, use `PlaceholderDefaults` for unknown types.
- Use `snapshotFlow` + `scrollState` to detect user scroll position and auto-scroll to bottom on new messages only if user is near bottom.

### Rationale
These are standard Jetpack Compose performance best practices. The project already uses `LazyColumn`.

### Alternatives Considered
- **RecyclerView + DiffUtil**: The old View system approach; project is all-Compose, so `LazyColumn` is the correct choice.
- **Paging 3 Library**: Adds complexity; manual 50-item pagination with LoadMore trigger is simpler and sufficient for a single-conversation chat.

---

## Database Version

### Decision
Bump database version from current to N+1. Add:
- New `chat_theme` table creation
- New `message_fts` FTS virtual table creation
- New columns on `messages` and `chat_settings`
- `ALTER TABLE ADD COLUMN` for new columns (safe, no data loss)
- `CREATE VIRTUAL TABLE IF NOT EXISTS` for FTS4

### Rationale
Standard Room migration practice. `ALTER TABLE ADD COLUMN` is backwards-compatible. FTS virtual table creation in migration is safe.
