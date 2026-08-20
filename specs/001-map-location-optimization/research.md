# Research: Map Location Optimization

## Decision 1: Movement State Detection

**Decision**: Use ActivityRecognition API as primary, GPS displacement as fallback.

**Rationale**: ActivityRecognition is battery-efficient (passive sensors) and
provides reliable walking/driving/stationary classification. GPS displacement
heuristics serve as fallback when the ACTIVITY_RECOGNITION permission is denied
(handled in spec Edge Cases).

**Alternatives considered**:
- GPS-only heuristics: Works without extra permission but drains more battery
  because GPS must poll to detect movement.
- WiFi/Bluetooth scanning: Less reliable on mobile, inconsistent across devices.
- ML Kit activity detection: Overkill for three states, adds APK size.

**Implementation notes**:
- Use `ActivityRecognitionClient` with a `BroadcastReceiver` or `PendingIntent`
- Transition delay: hold a state for 2 consecutive readings before switching
  (prevents flicker between walking/stationary at traffic lights)
- Log state transitions via FR-011

## Decision 2: Adaptive Polling Strategy

**Decision**: Use `LocationRequest.Builder` with dynamic interval updates via
`setInterval()` and `setMinUpdateInterval()` — no new fused location client.

**Rationale**: Google's fused location provider already optimizes across GPS,
WiFi, and cell. Changing the interval dynamically on the existing
`FusedLocationProviderClient` request avoids tearing down and recreating the
connection, which wastes battery.

**Alternatives considered**:
- Separate passive + active clients: More complex, no battery advantage.
- JobScheduler with periodic tasks: Less responsive, can't fine-tune intervals.

**Interval mapping**:
- Stationary: `PRIORITY_BALANCED_POWER_ACCURACY`, interval 120000ms, min 60000ms
- Walking: `PRIORITY_BALANCED_POWER_ACCURACY`, interval 30000ms, min 15000ms
- Driving: `PRIORITY_HIGH_ACCURACY`, interval 15000ms, min 5000ms
- Background stationary (>30 min): `PRIORITY_PASSIVE`, no active polling

## Decision 3: Map Marker Animation

**Decision**: Use `ValueAnimator` to interpolate marker position between old and
new `GeoPoint` over 300ms, applied on each partner location update.

**Rationale**: osmdroid's `Marker` does not natively support animation. A
`ValueAnimator` running on the UI thread provides smooth visual transitions
without replacing the marker or re-adding overlays.

**Alternatives considered**:
- `ObjectAnimator` on marker position: osmdroid `Marker` uses `GeoPoint` not
  a directly animatable property.
- Replace marker: Causes visible flicker on each update.
- Skip animation entirely: Current behavior — instant jump, perceived as jank.

**Implementation notes**:
- Cancel any running animator before starting a new one
- Use `interpolator = AccelerateDecelerateInterpolator` for natural feel
- Duration 300ms matches spec acceptance criteria (<100ms perceived lag from
  update arrival to visual start is acceptable — the 100ms in spec refers to
  response initiation, not animation completion)

## Decision 4: Batch Sync Protocol

**Decision**: Add a `/sync/location_batch` POST endpoint accepting a batch of
`UserStatus` objects. Retain existing `/status_update` for backward compat
(progressive fallback per Q1 clarification).

**Rationale**: Spec requires progressive fallback (Q1). The existing single-
status endpoint must be preserved for older app versions. The new batch
endpoint reduces HTTP overhead (headers, TLS handshake, wake radio).

**Alternatives considered**:
- Modify existing `/status_update` to accept array: Breaks backward compat.
- WebSocket push: Overkill for infrequent batches, more complex reconnection.

**Batch format**:
```json
{
  "batch_id": "uuid",
  "version": 2,
  "updates": [
    { "lat": ..., "lon": ..., "ts": ..., "battery": ..., "movement": "stationary" },
    { "lat": ..., "lon": ..., "ts": ..., "battery": ..., "movement": "walking" }
  ]
}
```

**Version detection**: On first `/partner_info` call after connect, the
response includes `"batch_version": 2`. If the field is absent/0, fall back
to per-update `/status_update`.

## Decision 5: Settings Persistence

**Decision**: Add `trackingMode` enum field to existing `SettingsEntity` Room
entity with a default value of `BALANCED`. No new table or DAO needed.

**Rationale**: The settings entity already stores user preferences (partnerName,
myName, etc.). Adding one field is the simplest approach and avoids schema
complexity. Migration: `ALTER TABLE settings ADD COLUMN trackingMode TEXT NOT
NULL DEFAULT 'BALANCED'`.

**Alternatives considered**:
- DataStore: Would require a new persistence layer alongside Room. Overkill
  for a single enum.
- Separate table: Unnecessary normalization for a scalar preference.

## Decision 6: Breadcrumb Downsampling

**Decision**: When stationary, skip inserting new breadcrumb points if distance
from last point is <50m. When moving, keep all points (existing behavior).

**Rationale**: 24h retention + adaptive downsampling (spec Q3). Stationary
users produce many identical points — skipping duplicates saves storage and
reduces polyline rendering cost. Moving users need full resolution for
accurate path display.

**Implementation**: Modify the `insertLog` path in `MapViewModel` to check
distance from last logged point when movement state is stationary.
