# Data Model: Offline Delivery & Guaranteed Integrity

## Overview

Introduces two new entities (`OutgoingQueueItem`, `TransferSession`) and extends one existing entity (`MessageEntity`) to support the offline delivery queue, resumable media transfers, and storage monitoring.

---

## New Entity: OutgoingQueueItem

**File**: (new) `app/src/main/java/com/example/lovyn/data/local/entity/OutgoingQueueItemEntity.kt`

Table: `outgoing_queue`

| Column | Type | Description |
|--------|------|-------------|
| `id` | `TEXT` (PK) | UUID, same as the corresponding message `id` |
| `messageId` | `TEXT` (FK → messages.id) | Reference to the message being queued |
| `contentType` | `TEXT` | `"TEXT"`, `"IMAGE"`, `"VIDEO"`, `"VOICE"`, `"FILE"`, `"STICKER"` |
| `payloadJson` | `TEXT` | Serialized original message payload for re-send |
| `mediaLocalPath` | `TEXT?` | Path to encrypted media file (null for text-only) |
| `mediaOriginalSize` | `LONG?` | Original file size in bytes |
| `createdAt` | `INTEGER` | Timestamp when queued |
| `lastAttemptAt` | `INTEGER?` | Timestamp of the most recent send attempt |
| `attemptCount` | `INTEGER` | Number of send attempts so far (default 0) |
| `maxAttempts` | `INTEGER` | Maximum attempts before permanent failure (default: calculated from 48h / backoff) |
| `status` | `TEXT` | `"QUEUED"`, `"SENDING"`, `"DELIVERED"`, `"FAILED"` |
| `lastError` | `TEXT?` | Human-readable error message from last failure |

### State Transitions

```
                    ┌──────────────────────────────┐
                    │                              │
                    v                              │
QUEUED ──→ SENDING ──→ DELIVERED                   │
  │            │                                    │
  │            └──→ FAILED ──→ (user retry) ──→ QUEUED
  │                                                │
  └──→ FAILED (48h expiry, no more retries) ──────┘ (terminal)
```

### Validation Rules

- `attemptCount` must be incremented by 1 on each send attempt
- `status` can only transition from `FAILED` to `QUEUED` if the user explicitly taps retry
- `lastAttemptAt` must be updated whenever `attemptCount` changes
- `maxAttempts` is computed as the number of retries fitting within 48 hours given exponential backoff (base interval 30s, multiplier 2x, cap at 2h)

---

## New Entity: TransferSession

**File**: (new) `app/src/main/java/com/example/lovyn/data/local/entity/TransferSessionEntity.kt`

Table: `transfer_sessions`

| Column | Type | Description |
|--------|------|-------------|
| `id` | `TEXT` (PK) | UUID |
| `messageId` | `TEXT` (FK → messages.id) | The message whose media is being transferred |
| `fileId` | `TEXT` | Server-side file identifier for resumption |
| `totalSize` | `LONG` | Total file size in bytes |
| `chunkSize` | `INTEGER` | Chunk size in bytes (default 262144 = 256 KB) |
| `bytesTransferred` | `LONG` | Bytes successfully transferred so far |
| `lastVerifiedChunk` | `INTEGER` | Index of the last chunk with verified checksum |
| `checksum` | `TEXT` | SHA-256 of the complete file |
| `chunkChecksums` | `TEXT` | JSON array of per-chunk SHA-256 hex strings |
| `state` | `TEXT` | `"IN_PROGRESS"`, `"PAUSED"`, `"COMPLETED"`, `"FAILED"` |
| `createdAt` | `INTEGER` | Session creation timestamp |
| `updatedAt` | `INTEGER` | Last activity timestamp |

### State Transitions

```
IN_PROGRESS ──→ COMPLETED (all chunks verified)
     │
     ├──→ PAUSED (connection lost, storage full)
     │       │
     │       └──→ IN_PROGRESS (resume from lastVerifiedChunk)
     │
     └──→ FAILED (integrity mismatch on verified chunks, storage full and cannot resume)
```

### Validation Rules

- `bytesTransferred` must be a multiple of `chunkSize` (except the final chunk)
- `COMPLETED` requires all chunk checksums match the computed SHA-256 for each chunk
- `PAUSED` sessions older than 24 hours transition to `FAILED`
- On resume, skip to `lastVerifiedChunk + 1` — do not re-transfer verified chunks

---

## Extended Entity: MessageEntity

**File**: `app/src/main/java/com/example/lovyn/data/local/entity/MessageEntity.kt`

### New Columns

| Column | Type | Default | Description |
|--------|------|---------|-------------|
| `queueStatus` | `TEXT` | `null` | Mirrors `OutgoingQueueItem.status` for the sender side: `"QUEUED"`, `"SENDING"`, `"DELIVERED"`, `"FAILED"`. Null for received messages. |
| `deliveryLatencyMs` | `LONG?` | `null` | Time from `timestamp` to `deliveredAt` in milliseconds. Populated when delivery succeeds. |

### Migration

No new columns needed if `queueStatus` and `deliveryLatencyMs` are computed from `OutgoingQueueItem` and `DeliveryReceipt` joins. If materialized for query performance:

```sql
ALTER TABLE messages ADD COLUMN queueStatus TEXT;
ALTER TABLE messages ADD COLUMN deliveryLatencyMs INTEGER;
```

---

## New Entity: StorageSnapshot (not stored — runtime state)

**File**: (new concept, no entity)

```kotlin
data class StorageSnapshot(
    val totalBytes: Long,           // Total storage available to the app
    val freeBytes: Long,            // Current free bytes in app storage
    val queueBytes: Long,           // Bytes used by the offline queue
    val usagePercent: Float,        // queueBytes / totalBytes * 100
    val isBlocked: Boolean          // true when usagePercent >= 90
)
```

Computed by `StorageMonitor` at runtime — not persisted because it is derived from real-time filesystem state.

---

## DAO Extensions: MessageDao

**File**: `app/src/main/java/com/example/lovyn/data/local/dao/MessageDao.kt`

### New Query Methods

```kotlin
@Query("SELECT * FROM outgoing_queue WHERE status = 'QUEUED' OR status = 'SENDING' ORDER BY createdAt ASC")
suspend fun getPendingQueueItems(): List<OutgoingQueueItemEntity>

@Query("SELECT COUNT(*) FROM outgoing_queue WHERE status != 'DELIVERED' AND status != 'FAILED'")
suspend fun getQueueDepth(): Int

@Query("SELECT * FROM outgoing_queue WHERE status = 'FAILED' AND lastAttemptAt > :since")
suspend fun getRecentlyFailedItems(since: Long): List<OutgoingQueueItemEntity>

@Query("DELETE FROM outgoing_queue WHERE status = 'DELIVERED' AND createdAt < :threshold")
suspend fun cleanDeliveredItems(threshold: Long)
```

---

## DAO: New OutgoingQueueDao

**File**: (new) `app/src/main/java/com/example/lovyn/data/local/dao/OutgoingQueueDao.kt`

```kotlin
@Insert(onConflict = OnConflictStrategy.REPLACE)
suspend fun insert(item: OutgoingQueueItemEntity)

@Update
suspend fun update(item: OutgoingQueueItemEntity)

@Query("SELECT * FROM outgoing_queue WHERE id = :id")
suspend fun getById(id: String): OutgoingQueueItemEntity?

@Query("UPDATE outgoing_queue SET status = :status, lastAttemptAt = :now, attemptCount = attemptCount + 1, lastError = :error WHERE id = :id")
suspend fun recordAttempt(id: String, status: String, now: Long = System.currentTimeMillis(), error: String? = null)

@Query("SELECT SUM(mediaOriginalSize) FROM outgoing_queue WHERE status = 'QUEUED' OR status = 'SENDING'")
suspend fun getTotalQueuedBytes(): Long?
```

---

## DAO: New TransferSessionDao

**File**: (new) `app/src/main/java/com/example/lovyn/data/local/dao/TransferSessionDao.kt`

```kotlin
@Insert(onConflict = OnConflictStrategy.REPLACE)
suspend fun insert(session: TransferSessionEntity)

@Update
suspend fun update(session: TransferSessionEntity)

@Query("SELECT * FROM transfer_sessions WHERE messageId = :messageId AND state = 'IN_PROGRESS'")
suspend fun getActiveSession(messageId: String): TransferSessionEntity?

@Query("UPDATE transfer_sessions SET bytesTransferred = :bytes, lastVerifiedChunk = :chunk, updatedAt = :now WHERE id = :id")
suspend fun updateProgress(id: String, bytes: Long, chunk: Int, now: Long = System.currentTimeMillis())

@Query("DELETE FROM transfer_sessions WHERE state = 'COMPLETED' OR (state = 'FAILED' AND updatedAt < :threshold)")
suspend fun cleanOldSessions(threshold: Long)
```
