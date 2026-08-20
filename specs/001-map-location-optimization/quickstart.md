# Quickstart: Map Location Optimization

## Prerequisites

- Android Studio Hedgehog (2023.1.1) or later
- Two devices (or emulators) paired via the app's pairing flow
- Location + ActivityRecognition permissions granted
- Build target: debug variant

## Setup

```bash
# Build and install on both devices
./gradlew :app:installDebug
```

## Validation Scenarios

### Scenario 1: Adaptive Polling

1. Open the map screen on device A.
2. Stay stationary for 5 minutes.
3. **Expected**: Polling interval increases to ≥120s. Logger shows
   `MOVE: stationary -> stationary` transitions at reduced frequency.

4. Start walking with the device for 1 minute.
5. **Expected**: Polling interval drops to ≤30s. Logger shows
   `MOVE: stationary -> walking` transition.

6. Simulate driving (or use emulator route) for 1 minute.
7. **Expected**: Polling interval drops to ≤15s. Logger shows
   `MOVE: walking -> driving` transition.

### Scenario 2: Batch Sync

1. On device A, enable location tracking.
2. Walk around for 2 minutes.
3. Check device B's sync logs / partner details sheet.
4. **Expected**: Network requests show `/sync/location_batch` with
   multiple snapshots per request (not per-update `/status_update`).
   Sync status shows "Last updated X ago" with next update countdown.

### Scenario 3: Backward Compatibility

1. Install the updated app on device A, keep old version on device B.
2. Open map screen on both.
3. **Expected**: Device A detects `batch_version` is absent from B's
   `/partner_info` and falls back to per-update `/status_update`.

4. Update device B to the new version.
5. **Expected**: On next `/partner_info` call, device A detects
   `batch_version: 2` and switches to batch sync.

### Scenario 4: Battery Saver Mode

1. Open Settings → Location Tracking Mode.
2. Switch to "Maximum Battery" mode.
3. **Expected**: GPS polling stops; only passive network location updates.
   On-screen sync status shows "Battery saver mode active".

4. Switch to "Maximum Accuracy" mode.
5. **Expected**: High-accuracy GPS polling every 10s regardless of movement.

### Scenario 5: Stale Marker

1. On device A, open map and verify partner marker is visible.
2. Turn off device B or disable its network.
3. Wait 30+ minutes.
4. **Expected**: Partner marker on device A fades, shows timestamp:
   "Last seen 31 min ago". Bottom sheet status changes to "Offline".

### Scenario 6: Offline Queue

1. Enable airplane mode on device A.
2. Walk around for 2 minutes.
3. Disable airplane mode.
4. **Expected**: Queued location updates are flushed as a single batch
   request. Partner marker on device B updates to reflect all captured
   positions.

## Running Tests

```bash
# Unit tests
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.LocationUtilsTest"
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.ui.screens.MapViewModelTest"

# Instrumentation tests
./gradlew :app:connectedAndroidTest
```

## Artifacts Reference

- [Specification](spec.md) — feature requirements
- [Data Model](data-model.md) — entities, state transitions, validation
- [Sync API Contract](contracts/sync-api.md) — batch/legacy protocol
- [Research](research.md) — key decisions and rationale
