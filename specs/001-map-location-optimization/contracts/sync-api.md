# Contract: Location Sync API

## Version Detection

**Endpoint**: `GET /partner_info` (existing)

**Response addition**:
```json
{
  "batch_version": 2
}
```
- If `batch_version >= 2`: client may use batch sync.
- If field absent or `< 2`: client falls back to per-update `/status_update`.

## Batch Sync (v2)

**Endpoint**: `POST /sync/location_batch`

**Auth**: `X-Pairing-Token` header (same as existing endpoints)

**Request**:
```json
{
  "batch_id": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "version": 2,
  "updates": [
    {
      "latitude": -23.5505,
      "longitude": -46.6333,
      "timestamp": 1718000000000,
      "battery_level": 85,
      "movement_state": "stationary"
    }
  ]
}
```

**Response**: `{ "result": "ok", "received": 3 }`

**Validation**:
- Max 50 snapshots per batch.
- `batch_id` is idempotent: duplicate batch_id returns `ok` without re-inserting.
- Missing `movement_state` field defaults to `null` (unknown).

## Legacy Sync (v1 fallback)

**Endpoint**: `POST /status_update` (existing, unchanged)

Same as current implementation. Client uses this when partner `batch_version`
is absent or < 2.

## Error Codes

| HTTP Status | Body | Meaning |
|-------------|------|---------|
| 200 | `{ "result": "ok" }` | Success |
| 401 | — | Invalid/missing token |
| 400 | `{ "error": "batch too large" }` | >50 snapshots |
| 400 | `{ "error": "invalid batch_id" }` | Malformed UUID |
| 500 | — | Server error (retry) |
