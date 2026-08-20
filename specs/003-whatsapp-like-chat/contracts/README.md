# Contracts: WhatsApp-like Chat Foundation

## IChatRepository Extensions

New methods to be added to `IChatRepository`:

```
sendVoiceMessage(partnerId: Long, audioFile: File, durationMs: Long, waveform: ByteArray): MessageEntity
searchMessages(query: String, limit: Int = 50): Flow<List<MessageSearchResult>>
getMediaForPartner(partnerId: Long, mediaType: MediaType?): Flow<List<MessageEntity>>
getStorageBreakdown(): Flow<StorageBreakdown>
setTheme(themeId: Long): Completable
setWallpaper(path: String?, dimLevel: Float): Completable
```

### MessageSearchResult
```
data class MessageSearchResult(
    messageEntity: MessageEntity,
    snippet: String,          // Text excerpt with matched term highlighted
    matchStartIndex: Int,     // Character offset in full message
    matchEndIndex: Int
)
```

### StorageBreakdown
```
data class StorageBreakdown(
    totalMessages: Int,
    totalMediaSizeBytes: Long,
    totalTextSizeBytes: Long,
    perConversation: List<ConversationStorage>,
    smartCleanupEligibleBytes: Long
)
```

### MediaType
```
enum class MediaType { PHOTO, VIDEO, VOICE, DOCUMENT, ALL }
```

## MessageDao Extensions

### FTS Search
```
@Query("""
    SELECT MessageEntity.* FROM message_fts
    INNER JOIN MessageEntity ON message_fts.docid = MessageEntity.id
    WHERE message_fts.content MATCH :query
    ORDER BY rank
    LIMIT :limit
""")
fun searchMessages(query: String, limit: Int): Flow<List<MessageEntity>>
```

### Media Queries
```
@Query("SELECT * FROM messages WHERE partnerId = :partnerId AND mediaType = :mediaType ORDER BY createdAt DESC")
fun getMediaByPartner(partnerId: Long, mediaType: String): Flow<List<MessageEntity>>
```

### Storage Stats
```
@Query("SELECT SUM(mediaCompressedSize) FROM messages WHERE mediaCompressedSize > 0")
fun getTotalMediaSize(): Flow<Long?>
```

## Audio Contract

### Recording
- Input: AudioRecord from microphone
- Format: AAC in M4A container (`.m4a`)
- Max duration: 5 minutes (hard stop)
- Min duration: 1 second (discard shorter)

### Playback
- Supports play/pause/seek
- Proximity sensor: auto-switch to earpiece during active phone call
- Waveform: array of 100 normalized Float values (0.0–1.0)

## Media Pipeline Contract

### Image Input → Output
- Input: Any format (JPEG, PNG, WebP, HEIC)
- Output: WebP lossy, max 1920px longest edge, 85% quality
- Files smaller than 100KB: pass through unchanged
- Transparency (PNG/WebP with alpha): preserve alpha, use WebP lossless

### Video Input → Output
- Input: Any format supported by MediaCodec
- Output: H.264, 720p max, 8 Mbps bitrate
- Files smaller than 500KB: pass through unchanged

### Smart Cleanup Contract
- Worker runs daily
- Deletes `mediaLocalPath` files where `mediaCleanupEligibleDate < now()`
- Sets `mediaLocalPath = null` in DB (keeps `mediaCompressedSize` for stats)
- UI shows thumbnail-only placeholder when `mediaLocalPath is null`
