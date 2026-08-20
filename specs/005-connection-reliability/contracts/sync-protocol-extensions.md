# Sync Protocol Extensions: Delivery Confirmations & Read Receipts

## Overview

Two new HTTP endpoints are added to the existing embedded Ktor server (`LovynSyncServer`, port 8080). All endpoints are authenticated via `X-Pairing-Token` header.

---

## Endpoint: POST `/message_ack`

Sent by the **receiver** to the **sender** after receiving and verifying a message.

### Request

**Headers:**
```
X-Pairing-Token: <token>
Content-Type: application/json
```

**Body:**
```json
{
    "messageId": "uuid-of-original-message",
    "status": "DELIVERED",
    "checksumReceived": "a1b2c3d4...64chars",
    "timestamp": 1718200000000
}
```

- `status`: Either `"DELIVERED"` (message was inserted into local DB) or `"FAILED"` (integrity mismatch detected)
- `checksumReceived`: SHA-256 of the received content (for sender-side integrity cross-check). Null if receiver cannot compute (e.g., media file missing).
- `timestamp`: Unix millis of when delivery was confirmed

### Response

```json
{
    "result": "ok"
}
```

### Behavior on Sender

When the sender receives this ack:
1. If `status == "DELIVERED"`: Call `messageDao.markAsDelivered(messageId)` which sets `status = 'DELIVERED'` and `deliveredAt = timestamp`
2. If `status == "FAILED"`: Show integrity warning in UI (FR-006). The message stays at current status with a visual warning indicator.
3. Compare `checksumReceived` with locally stored checksum — if mismatch, flag as integrity warning.

### Implementation Points

- Called from `LovynSyncServer` after successfully processing `POST /message` (lines 396-417). After inserting the incoming message and before responding `{"result":"ok"}`, make an HTTP POST to the sender's `/message_ack` endpoint.
- The sender's address is known from the incoming request's remote host header or from stored settings.
- Non-blocking: fire the ack in a background coroutine; the original message response is not delayed by the ack.

---

## Endpoint: POST `/read_receipt`

Sent by the **receiver** to the **sender** when a message is displayed on screen (enters the LazyColumn viewport). Only sent if `readReceiptsEnabled == true` on the receiving device.

### Request

**Headers:**
```
X-Pairing-Token: <token>
Content-Type: application/json
```

**Body:**
```json
{
    "messageId": "uuid-of-original-message",
    "readAt": 1718200500000
}
```

### Response

```json
{
    "result": "ok"
}
```

### Behavior on Sender

When the sender receives this receipt:
1. Call `messageDao.markAsRead(messageId, readAt)` which sets `status = 'READ'` and `readAt = timestamp`
2. UI updates automatically via the `messages` StateFlow

### Trigger on Receiver

- When a message composable enters the viewport via `LazyListState.firstVisibleItemIndex`, send a read receipt for the newest visible message.
- Throttle: send at most one read receipt per 2 seconds per sender, batching visible message IDs.
- Do NOT send read receipt for messages that the user themselves sent (only partner's messages).
- Check `settings.readReceiptsEnabled` before sending.

### Privacy

- Read receipts are opt-out: enabled by default. User can disable in Settings → Privacy → Read Receipts.
- When disabled: no POST `/read_receipt` is sent. On the sender side, `DELIVERED` remains the terminal status for that message.
- The receiver's own UI is unaffected — they still see messages as normal.

---

## Existing Modified Endpoint: POST `/message` (Checksum Addition)

**No new endpoint** — the existing `POST /message` handler (lines 343-426) is extended to include checksum computation.

### Changes

1. **On send (MessageSenderWorker)**: Before POST, compute SHA-256 of the message body (for text) or file bytes (for media). Include `checksum` field in the JSON `message` part of the multipart body.
2. **On receive (LovynSyncServer)**: After receiving the message, recompute SHA-256 of the received content and compare with the `checksum` field in the message payload. Store both in `DeliveryReceiptEntity`.
3. **On mismatch**: Set `integrityVerified = false` on the received message. Include `"status": "FAILED"` in the `/message_ack` response to warn the sender.

---

## Checksum Computation Rules

| Content Type | Input to SHA-256 |
|-------------|-----------------|
| Text message | UTF-8 bytes of `message.text` |
| Image/Video | Full file bytes from `mediaPath` |
| Voice note | Full audio file bytes |
| Sticker | Full file bytes from `mediaUrl` (downloaded/Base64-decoded) |
| File | Full file bytes |
| Multi-part message (text + file) | Concatenation of text UTF-8 bytes + file bytes |

Checksum is always computed on the **sender's original content** before any encoding/transformation for transmission.
