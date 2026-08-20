# Data Model: Map Location Optimization

## Entity Changes

### SettingsEntity (MODIFY)

| Field | Type | Default | Description |
|-------|------|---------|-------------|
| trackingMode | String | `"BALANCED"` | Location polling mode: `MAX_BATTERY`, `BALANCED`, `MAX_ACCURACY` |

**Migration**: `ALTER TABLE settings ADD COLUMN trackingMode TEXT NOT NULL DEFAULT 'BALANCED'`

### UserStatus (MODIFY)

| Field | Type | Description |
|-------|------|-------------|
| movementState | String? | `stationary`, `walking`, `driving`, or null (unknown) |
| batchVersion | Int | Protocol version for batch sync (2 = supports batching, absent/0 = legacy) |

### StatusLogEntity (MODIFY — implicit behavior, no schema change)

No new columns. Downsampling logic (skip insert if stationary + within 50m of
last point) is handled at the VM/repository layer, not in the entity.

## New Transient Types

### LocationBatch

| Field | Type | Description |
|-------|------|-------------|
| batchId | String | UUID for idempotency |
| version | Int | Protocol version (2) |
| updates | List<StatusSnapshot> | Accumulated location snapshots |

### StatusSnapshot

| Field | Type | Description |
|-------|------|-------------|
| latitude | Double | GPS latitude |
| longitude | Double | GPS longitude |
| timestamp | Long | Epoch millis |
| batteryLevel | Int | Battery percentage (0–100) |
| movementState | String | `stationary`, `walking`, `driving` |

### MovementState (enum)

| Value | Polling Interval | Priority | Description |
|-------|-----------------|----------|-------------|
| STATIONARY | 120s min | BALANCED_POWER | No significant displacement |
| WALKING | 30s max | BALANCED_POWER | Slow movement (<20 km/h) |
| DRIVING | 15s max | HIGH_ACCURACY | Fast movement (>20 km/h sustained) |
| BACKGROUND_STATIONARY | Passive only | PASSIVE | App backgrounded >30 min no movement |

## State Transitions

```
STATIONARY ──(GPS displacement >50m in 60s)──> WALKING
WALKING    ──(speed >20 km/h sustained)──────> DRIVING
DRIVING    ──(speed <5 km/h for 120s)────────> WALKING
WALKING    ──(no displacement >50m for 300s)──> STATIONARY
any        ──(app backgrounded >30 min)───────> BACKGROUND_STATIONARY
BACKGROUND ──(app foregrounded)───────────────> last known active state
```

Each transition is logged via FR-011.

## Validation Rules

- **Movement state detection**: Require 2 consecutive matching readings before
  switching states (prevents flicker).
- **Batch size**: Maximum 50 snapshots per batch request.
- **Batch flush**: On reaching 50 snapshots OR 30s since last flush,
  whichever comes first.
- **Downgrade interval**: When moving from DRIVING to WALKING, keep the
  current interval for 60s before reducing to avoid rapid oscillation.
