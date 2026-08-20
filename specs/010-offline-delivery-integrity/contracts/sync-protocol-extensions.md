# Sync Protocol Extensions: Resumable Transfers & Queue Sync

## Overview

Extends the existing embedded Ktor server (`LovynSyncServer`, port 8080) with endpoints for resumable chunked media transfers and queue state synchronization. All endpoints authenticated via `X-Pairing-Token` header.

---

## Endpoint: POST `/media/init`

Initiates a resumable media transfer from sender to receiver.

### Request

**Headers:**
```
X-Pairing-Token: <token>
Content-Type: application/json
```

**Body:**
```json
{
    "messageId": "uuid",
    "fileName": "photo_20260615.jpg",
    "fileSize": 5242880,
    "mimeType": "image/jpeg",
    "checksum": "sha256-of-complete-file"
}
```

### Response

```json
{
    "fileId": "server-assigned-file-id",
    "chunkSize": 262144,
    "status": "ready"
}
```

### Behavior

1. Receiver allocates a temporary file at `{cacheDir}/transfers/{fileId}`
2. Returns `fileId` for subsequent chunk uploads
3. If a previous incomplete transfer exists for the same `messageId`, returns the existing `fileId` with `bytesReceived` so far (implicit resume)

---

## Endpoint: POST `/media/chunk/{fileId}`

Uploads a single chunk of a file.

### Request

**Headers:**
```
X-Pairing-Token: <token>
Content-Type: application/octet-stream
X-Chunk-Index: <0-based index>
X-Chunk-Checksum: <sha256-of-chunk-bytes>
X-Chunk-Offset: <byte offset in the complete file>
```

**Body:** Raw chunk bytes (up to `chunkSize` bytes)

### Response

```json
{
    "status": "ok",
    "bytesReceived": 262144
}
```

### Behavior

1. Receiver appends chunk bytes to the temp file at the correct offset
2. Verifies `X-Chunk-Checksum` against received bytes. On mismatch: return HTTP 422 with `{"status":"checksum_mismatch","expected":"...","received":"..."}`
3. Sender must retry the chunk on 422 response
4. Duplicate chunk indices (e.g., due to sender retry) are idempotent — receiver validates checksum matches already-stored chunk

---

## Endpoint: POST `/media/complete/{fileId}`

Finalizes a media transfer and triggers integrity verification.

### Request

**Headers:**
```
X-Pairing-Token: <token>
```

**Body:**
```json
{
    "messageId": "uuid",
    "chunkCount": 20,
    "totalBytes": 5242880,
    "finalChecksum": "sha256-of-complete-file"
}
```

### Response

```json
{
    "status": "verified",
    "integrityPassed": true
}
```

### Behavior

1. Receiver computes SHA-256 of the complete temp file
2. Compares with `finalChecksum` from sender
3. On match: moves file to final destination (media storage), updates `TransferSession` state to `COMPLETED`
4. On mismatch: returns `integrityPassed: false`, sender must retry the full file
5. After successful completion, sends `POST /message_ack` (from 005 spec) to confirm delivery with integrity

---

## Endpoint: GET `/queue/status`

Returns the current queue depth and recent failures (used for observability).

### Request

**Headers:**
```
X-Pairing-Token: <token>
```

### Response

```json
{
    "queueDepth": 5,
    "pendingCount": 3,
    "recentFailures": [
        {"messageId": "uuid", "error": "timeout", "lastAttempt": 1718200000000}
    ],
    "lastSyncTimestamp": 1718200500000
}
```

### Behavior

- Used by `ConnectivityService` when evaluating connection quality
- Non-blocking, quick response (only metadata, no payloads)
- Error states reflected in `ConnectionQuality` enum (from 005)

---

## Endpoint: POST `/queue/batch`

Batch deliver multiple messages at once when the receiver reconnects after extended offline period.

### Request

**Headers:**
```
X-Pairing-Token: <token>
Content-Type: application/json
```

**Body:**
```json
{
    "messages": [
        {
            "messageId": "uuid-1",
            "senderId": "device-id",
            "text": "Hello!",
            "type": "TEXT",
            "timestamp": 1718190000000,
            "checksum": "sha256-of-content"
        }
    ],
    "batchId": "server-generated-batch-uuid"
}
```

### Response

```json
{
    "status": "accepted",
    "receivedCount": 1,
    "batchId": "..."
}
```

### Behavior

- Receiver processes messages sequentially, inserting into Room DB
- On completion, sends a single batch ack with per-message verification results
- Messages are ordered by `timestamp` in the request — sender ensures chronological order (FR-006)
- Batch size capped at 50 messages per request (configurable)

---

## Modified Endpoint: POST `/message` (Enhanced Retry Support)

**No new endpoint** — the existing `POST /message` handler is extended with:

1. **Retry header**: Sender includes `X-Retry-Count: <N>` header. Receiver uses it for deduplication — if a message with the same `messageId` already exists, skip insert and respond with the existing status.
2. **Timeout extension**: Sender extends the 48-hour clock by including `X-Message-Expires: <epoch-millis>` derived from `createdAt + 48h`. Receiver rejects messages past expiry with HTTP 410 Gone.
3. **Response includes queue info**: `{"result":"ok","queueDepth":3,"yourPendingCount":2}` so sender can update local UI indicators.

## Insertion Order

Messages from the offline queue MUST be inserted in chronological order by `timestamp`. When processing `/queue/batch`, the server writes messages sequentially in the order they appear in the request array. For single `/message` inserts, the timestamp is used as the order key. If a message arrives out of order (newer timestamp before older), it is still inserted at the correct position based on timestamp ordering.

## Deduplication

The `messageId` (UUID) is the deduplication key. If a message with the same `messageId` already exists in the receiver's database, the receiver skips insertion and returns `{"result":"duplicate","existingStatus":"DELIVERED"}`. This prevents double-insertion when retries re-send a message the receiver already has.
