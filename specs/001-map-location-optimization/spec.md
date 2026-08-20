# Feature Specification: Map Location Optimization

**Feature Branch**: `001-map-location-optimization`

**Created**: 2026-06-10

**Status**: Draft

**Input**: User description: "criar uma usabilidade fluida e que econimize bateria no gerenciamento da localização do parceiro no mapa"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Adaptive Location Polling (Priority: P1)

As a user, I want the app to intelligently adjust how often it checks my location
so that the map stays fluid when I am moving and conserves battery when I am
stationary.

**Why this priority**: Battery optimization is the core goal of this feature.
The current fixed 5-second high-accuracy polling drains battery unnecessarily
when the user is stationary. Adaptive polling delivers the most impact.

**Independent Test**: Can be verified by observing location update frequency
changes when switching between stationary, walking, and driving states. Battery
consumption difference can be measured over a controlled period.

**Acceptance Scenarios**:

1. **Given** the user is stationary (no GPS movement >50m radius for 5 minutes),
   **When** location updates continue, **Then** the polling interval increases
   to at least 120 seconds (passive updates only).
2. **Given** the user starts walking (GPS displacement >50m in 60 seconds),
   **When** location updates trigger, **Then** the polling interval decreases
   to at most 30 seconds with balanced accuracy.
3. **Given** the user is driving (GPS speed >20 km/h sustained),
   **When** location updates trigger, **Then** the polling interval is at most
   15 seconds with high accuracy.
4. **Given** the user has not moved significantly for 30 minutes,
   **When** the app is in background, **Then** location updates cease entirely
   (relying on passive network location only).

---

### User Story 2 - Efficient Map Rendering (Priority: P2)

As a user, I want the map to update smoothly when the partner's location changes,
without jank, freezing, or excessive redraws.

**Why this priority**: Even with optimized polling, frequent marker updates can
cause UI jank. Smooth rendering is necessary for a fluid experience.

**Independent Test**: Can be verified by measuring UI frame drops when partner
location updates arrive at the fastest polling rate. Compare before and after
optimization.

**Acceptance Scenarios**:

1. **Given** the map is displaying the partner's location marker,
   **When** a location update arrives, **Then** the marker position updates
   smoothly (animated transition, not a jump) within 100ms.
2. **Given** the map has multiple overlays (markers, breadcrumbs, connection line),
   **When** the partner location updates, **Then** only the affected overlays
   re-render — not the entire map.
3. **Given** location updates arrive at high frequency (>1 per 5 seconds),
   **When** the map updates, **Then** frame rate stays above 55 fps.

---

### User Story 3 - Batched Network Sync (Priority: P2)

As a user, I want the app to reduce network calls when syncing my location to
my partner's device, to save both battery and data.

**Why this priority**: Every location update currently triggers a network sync.
Batching reduces radio wake-ups, which is a major battery drain.

**Independent Test**: Can be verified by counting network requests to the
partner sync endpoint over a fixed period, comparing before and after.

**Acceptance Scenarios**:

1. **Given** the user's location is updating frequently,
   **When** new locations are available, **Then** the app batches updates and
   sends them at most once every 30 seconds to the partner.
2. **Given** no new location updates occurred,
   **When** the batching timer fires, **Then** no network request is made.
3. **Given** the user is offline,
   **When** location updates occur, **Then** they are queued locally and sent
   in a single batch when connectivity is restored.

---

### User Story 4 - Battery Saver Settings (Priority: P3)

As a user, I want to control how aggressive the battery optimization is, so I
can choose between maximum accuracy and maximum battery life.

**Why this priority**: Adding settings is a nice-to-have enhancement on top
of the core optimization. Reasonable defaults are more important.

**Independent Test**: Can be verified by changing the mode and observing
polling behavior matches the selected mode.

**Acceptance Scenarios**:

1. **Given** the user selects "Maximum Battery" mode,
   **When** location tracking is active, **Then** polling uses passive
   location only (no GPS), with updates at most every 5 minutes.
2. **Given** the user selects "Balanced" mode (default),
   **When** location tracking is active, **Then** adaptive polling applies.
3. **Given** the user selects "Maximum Accuracy",
   **When** location tracking is active, **Then** high-accuracy GPS polls
   every 10 seconds regardless of movement.

### Edge Cases

- What happens when the user has no activity permission (ActivityRecognition)?
  System falls back to GPS displacement detection.
- What happens when the partner's location hasn't changed? No unnecessary
  re-renders or network calls should occur.
- How to distinguish passenger vs driver movement state? Use speed threshold
  (>20 km/h sustained) plus device accelerometer pattern to detect active
  movement vs passive travel.
- What does the map show when partner location is loading or stale (>30 min)?
  Last known position with a faded marker, timestamp label, and "Offline" or
  "Last seen X ago" in the bottom sheet status.
- What happens when the user switches between foreground and background?
  Background polling should use passive location only.
- What happens when the device is low on battery (<15%)? The system should
  automatically switch to the most conservative polling mode.
- How long is location breadcrumb history retained? 24 hours with adaptive
  downsampling — fewer points when stationary, full resolution when moving.
  Older points are automatically cleaned up.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST detect user movement state (stationary, walking,
  driving) using either ActivityRecognition API or GPS displacement heuristics.
- **FR-002**: System MUST adjust GPS polling interval based on movement state:
  stationary ≥120s, walking ≤30s, driving ≤15s.
- **FR-003**: System MUST animate map marker position transitions smoothly
  (interpolated movement, not instant jumps) when location updates arrive.
- **FR-004**: System MUST keep the map display fluid and responsive when
  location updates arrive, with no visible stutter or freeze.
- **FR-005**: System MUST batch outgoing location syncs, sending at most one
  network request per 30 seconds.
- **FR-006**: System MUST queue location updates locally when offline and
  flush the queue when connectivity resumes.
- **FR-007**: System MUST cease active GPS polling when the app is in
  background for more than 30 minutes without movement.
- **FR-008**: System MUST provide a location tracking mode setting with
  three options: "Maximum Battery", "Balanced" (default), "Maximum Accuracy".
- **FR-009**: System MUST detect low battery (<15%) and automatically switch
  to "Maximum Battery" mode with a user notification.
- **FR-011**: System MUST log all movement state transitions, polling interval
  changes, and sync batch events for debugging and status display.
- **FR-010**: System MUST surface sync status (last updated time, next update)
  in the partner details sheet.

### Key Entities *(include if feature involves data)*

- **LocationUpdate**: A single GPS point with latitude, longitude, accuracy,
  speed, timestamp, and movement state.
- **LocationBatch**: A grouped collection of LocationUpdates queued for
  network sync, with batch ID and timestamps.
- **TrackingMode**: User preference for battery/accuracy balance (Maximum
  Battery, Balanced, Maximum Accuracy).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Battery drain from location tracking (measured over 8 hours with
  2 hours of active movement) is reduced by at least 40% compared to the
  current fixed 5-second polling.
- **SC-002**: Map UI feels smooth and responsive — no visible jank or
  freezing — during partner location updates at the fastest polling rate.
- **SC-003**: Partner location accuracy during active movement stays within
  50 meters of the true position 95% of the time.
- **SC-004**: Battery drain from network communication during location sync
  is reduced by at least 60% compared to the current per-update sync model.
- **SC-005**: Users can complete the "view partner location on map" flow
  without perceiving any UI stutter or freeze (qualitative: >90% user
  satisfaction in a survey of 5 testers).

## Clarifications

### Session 2026-06-10

- Q: Backward compatibility with older app versions → A: Progressive fallback — detect partner version; use batching and adaptive polling only if the partner supports it, fall back to per-update sync and fixed polling otherwise.
- Q: What to show on map when partner location is loading or stale → A: Show last known location with stale indicator (faded marker + timestamp) and status message in bottom sheet.
- Q: Location data retention for breadcrumbs → A: Keep 24 hours of breadcrumb points with adaptive downsampling — fewer points when stationary, full resolution when moving.
- Q: Observability of adaptive behavior → A: Log all movement state transitions, polling interval changes, and sync batch events for debugging and status display.
- Q: Distinguish passenger vs driver for movement state → A: Use speed threshold (>20 km/h sustained) plus movement pattern analysis via accelerometer to detect active movement vs passive travel.

## Assumptions

- The ActivityRecognition permission will be requested if not already granted
  (currently requested alongside location permissions).
- Users carry their phones with them (location reflects user position).
- The partner device may run a different app version; sync protocol
  negotiates capabilities and falls back gracefully.
- A 50m accuracy tolerance is acceptable for the "see partner on map" use case
  (not a navigation app).
- Location data is already stored locally and synced securely — this feature
  does not introduce new data storage or sharing.
