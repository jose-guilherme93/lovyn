# Data Model: Connection Reliability & Send Status

## Overview

Extends three existing entities (`MessageEntity`, `SettingsEntity`, `Message`) and introduces one new entity (`DeliveryReceiptEntity`) to support send-status tracking, connection quality monitoring, and data integrity verification.

## Entity: MessageEntity (Extended)

**File**: `app/src/main/java/com/example/lovyn/data/local/entity/MessageEntity.kt`

### New Columns (via DB migration)

| Column | Type | Default | Description |
|--------|------|---------|-------------|
| `checksum` | `TEXT` | `null` | SHA-256 hex string of message content. Null for messages sent before this feature. |
| `integrityVerified` | `INTEGER` (boolean) | `0` | Whether the received message passed checksum verification. 0=unchecked/mismatch, 1=verified. |
| `deliveredAt` | `INTEGER` (timestamp millis) | `null` | When the sender learned the message was delivered to the partner's device. |
| `readAt` | `INTEGER` (timestamp millis) | `null` | When the sender learned the partner read the message. Null if read receipts are disabled or message not yet read. |

### Status Column (unchanged values, but new values added)

Existing: `"PENDING"`, `"SENT"`, `"DELIVERED"`, `"FAILED"`  
New: `"SENDING_WITH_PROGRESS"`, `"READ"`

### Migration

```sql
ALTER TABLE messages ADD COLUMN checksum TEXT;
ALTER TABLE messages ADD COLUMN integrityVerified INTEGER NOT NULL DEFAULT 0;
ALTER TABLE messages ADD COLUMN deliveredAt INTEGER;
ALTER TABLE messages ADD COLUMN readAt INTEGER;
```

## Enum: MessageStatus (Extended)

**File**: `app/src/main/java/com/example/lovyn/data/model/Message.kt`

```kotlin
enum class MessageStatus {
    PENDING,                // Queued locally, not yet picked up by worker
    SENDING_WITH_PROGRESS,  // Worker is actively uploading (shows progress bar)
    SENT,                   // Worker received HTTP 200 from partner
    DELIVERED,              // Partner confirmed delivery via ack
    READ,                   // Partner opened chat and message was viewed
    FAILED                  // Worker exhausted retries (3 attempts)
}
```

### State Transitions

```
                  ┌─────────────────────────────────────────────┐
                  │                                             │
                  v                                             │
PENDING ──→ SENDING_WITH_PROGRESS ──→ SENT ──→ DELIVERED ──→ READ
                  │                      │                      │
                  │                      │ (via HTTP 200)       │ (via read receipt)
                  │                      │                      │
                  └──→ FAILED ←──────────┘                      │
                        (3 retries exhausted)                   │
                                                                │
                        FAILED ←─── (integrity mismatch) ───────┘
```

## Entity: SettingsEntity (Extended)

**File**: `app/src/main/java/com/example/lovyn/data/local/entity/SettingsEntity.kt`

### New Columns

| Column | Type | Default | Description |
|--------|------|---------|-------------|
| `readReceiptsEnabled` | `INTEGER` (boolean) | `1` | Whether the user's device sends read receipts. When disabled, SENT→DELIVERED but never READ. |

### Migration

```sql
ALTER TABLE settings ADD COLUMN readReceiptsEnabled INTEGER NOT NULL DEFAULT 1;
```

## New Entity: DeliveryReceiptEntity

**File**: (new) `app/src/main/java/com/example/lovyn/data/local/entity/DeliveryReceiptEntity.kt`

| Column | Type | Description |
|--------|------|-------------|
| `messageId` | `TEXT` (PK) | Foreign key to `messages.id` |
| `deliveredToDevice` | `TEXT` | Partner device identifier (IP or device ID) |
| `deliveredAt` | `INTEGER` | Timestamp of delivery confirmation |
| `checksumSent` | `TEXT` | SHA-256 of content as computed by sender |
| `checksumReceived` | `TEXT` | SHA-256 of content as recomputed by receiver |
| `verificationStatus` | `TEXT` | `VERIFIED` (match), `MISMATCH` (no match), `UNCHECKED` (not yet verified) |
| `ackedByPartner` | `INTEGER` (boolean) | Whether the partner explicitly acknowledged receipt via `/message_ack` |

## New Entity: ConnectionQuality (not stored — runtime state)

**File**: (new concept, no entity)

```kotlin
enum class ConnectionQuality {
    CONNECTED_STABLE,    // Network available, last 5 syncs successful
    CONNECTED_UNSTABLE,  // Network available, but recent sync failures detected
    CONNECTING,          // Network available, attempting to reach partner
    OFFLINE,             // No network connectivity
    ERROR                // Network available but partner unreachable
}
```

Managed by `ConnectionMonitor` (new singleton class) — not persisted because it is derived from real-time network state and sync outcomes.

## Domain Model Updates: Message

**File**: `app/src/main/java/com/example/lovyn/data/model/Message.kt`

| New Field | Type | Default | Description |
|-----------|------|---------|-------------|
| `checksum` | `String?` | `null` | SHA-256 hex string |
| `integrityVerified` | `Boolean` | `false` | Whether checksum verification passed |
| `deliveredAt` | `Long?` | `null` | Delivery timestamp |
| `readAt` | `Long?` | `null` | Read timestamp |
| `uploadProgress` | `Float` | `0f` | **Changed default from 1.0f to 0f** to accurately reflect "not started" |

## DAO Extensions: MessageDao

**File**: `app/src/main/java/com/example/lovyn/data/local/dao/MessageDao.kt`

### New Query Methods

```kotlin
@Query("SELECT COUNT(*) FROM messages WHERE status = 'PENDING' OR status = 'SENDING_WITH_PROGRESS'")
suspend fun getPendingCount(): Int

@Query("SELECT * FROM messages WHERE status = 'FAILED'")
suspend fun getFailedMessages(): List<MessageEntity>

@Query("SELECT * FROM messages WHERE status = 'READ'")
suspend fun getReadMessages(): List<MessageEntity>

@Query("SELECT * FROM messages WHERE checksum IS NOT NULL AND integrityVerified = 0")
suspend fun getUnverifiedMessages(): List<MessageEntity>

@Query("UPDATE messages SET status = 'READ', readAt = :timestamp WHERE id = :messageId")
suspend fun markAsRead(messageId: String, timestamp: Long = System.currentTimeMillis())

@Query("UPDATE messages SET checksum = :checksum WHERE id = :messageId")
suspend fun updateChecksum(messageId: String, checksum: String)

@Query("UPDATE messages SET integrityVerified = :verified WHERE id = :messageId")
suspend fun updateIntegrityStatus(messageId: String, verified: Boolean)
```

### Existing Methods (status update)

- `markAsSent(id)` — unchanged, sets status = `'SENT'`
- `markAsDelivered(id)` — **now called** after worker receives HTTP 200; also sets `deliveredAt`
- `markAsFailed(id)` — unchanged
- `updateUploadProgress(id, progress)` — unchanged

## Sync Protocol Extensions

**File**: `app/src/main/java/com/example/lovyn/data/model/SyncModels.kt`

### New Data Classes

```kotlin
@Serializable
data class DeliveryAck(
    val messageId: String,
    val status: String,           // "DELIVERED" or "READ"
    val checksumReceived: String?,
    val timestamp: Long
)

@Serializable
data class ReadReceipt(
    val messageId: String,
    val readAt: Long
)

@Serializable
data class IntegrityReport(
    val totalMessages: Int = 0,
    val verifiedCount: Int = 0,
    val mismatchCount: Int = 0,
    val uncheckedCount: Int = 0,
    val mismatchedMessageIds: List<String> = emptyList()
)
```

### New Sync Server Endpoints

| Method | Path | Request Body | Response |
|--------|------|-------------|----------|
| POST | `/message_ack` | `DeliveryAck` | `{"result":"ok"}` |
| POST | `/read_receipt` | `ReadReceipt` | `{"result":"ok"}` |

## Validation Rules

| Field | Rule |
|-------|------|
| `MessageStatus` | Must follow transition chain: PENDING → SENDING_WITH_PROGRESS → SENT → DELIVERED → READ. FAILED is terminal from any sending state. |
| `checksum` | Must be a 64-character lowercase hex string (SHA-256). Null allowed for legacy messages. |
| `readReceiptsEnabled` | When false, the app MUST NOT send read receipts and MUST NOT display READ status on the sender side. PENDING → SENT → DELIVERED is the max chain. |
| `uploadProgress` | When `status == SENDING_WITH_PROGRESS`, `uploadProgress` MUST be in range `[0f, 1f]`. When `status == SENT`, `uploadProgress` MUST be `1.0f`. |
| `integrityVerified` | Only meaningful when `checksum` is non-null. If `checksum` is null, `integrityVerified` MUST be `false`. |
