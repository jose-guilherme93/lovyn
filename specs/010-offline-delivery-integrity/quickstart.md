# Quickstart: Offline Delivery & Guaranteed Integrity

## Prerequisites

- Two Android devices (or emulators) paired via the existing pairing flow
- Both devices on the same local network (for P2P sync)
- Feature branch `010-offline-delivery-integrity` checked out and app built

## Setup

```bash
# Build and install on both devices
./gradlew :app:installDebug
```

## Validation Scenarios

### Scenario 1: Basic Offline Queue & Delivery

1. **Given** Device B is in airplane mode
2. **When** Device A sends 5 text messages
3. **Then** each message shows `QUEUED` status (clock icon) on Device A
4. **When** Device B disables airplane mode
5. **Then** within 5 minutes, Device B receives all 5 messages in correct order
6. **Then** Device A's status transitions to `DELIVERED` for all 5 messages

### Scenario 2: Media Integrity After Offline Period

1. **Given** Device B is offline
2. **When** Device A sends a 10 MB photo
3. **Then** Device A shows `QUEUED` with upload progress indicator
4. **When** Device B comes online 2 hours later
5. **Then** Device B receives the photo
6. **Then** the photo opens correctly and integrity check passes
7. **Then** Device A's status shows `DELIVERED` with integrity verified

### Scenario 3: Resumable Media Transfer

1. **Given** Device A is sending a large video (50 MB) to Device B
2. **When** the transfer is interrupted at ~40% (toggle airplane mode on Device A mid-transfer)
3. **Then** the `TransferSession` shows `PAUSED` state
4. **When** Device A reconnects (disable airplane mode)
5. **Then** the transfer resumes from the last verified chunk
6. **Then** the video is fully delivered and integrity verified without restarting

### Scenario 4: 48-Hour Queue Expiry

1. **Given** Device B is offline
2. **When** Device A sends a message and stays online
3. **Then** the message is `QUEUED` and retries periodically
4. **When** 48 hours pass without Device B coming online
5. **Then** the message transitions to `FAILED` with a "Delivery expired after 48 hours" notification on Device A
6. **When** Device A taps retry on the failed message
7. **Then** the message re-queues and sends when Device B eventually reconnects

### Scenario 5: Storage Pressure Warning

1. **Given** Device A's available storage is nearly full (simulate by filling storage or configuring threshold)
2. **When** Device A attempts to send a new message/photo while Device B is offline
3. **Then** Device A shows a warning: "Storage almost full — some messages can't be queued"
4. **Then** the send is blocked and the user must free space or wait for delivery of existing queued items
5. **When** storage drops below 90% usage, **Then** new sends resume automatically

### Scenario 6: Concurrent Offline Sync (Both Devices Offline)

1. **Given** both Devices A and B are offline (airplane mode on both)
2. **When** Device A sends messages 1, 2, 3 and Device B sends messages 4, 5, 6
3. **When** both devices come online simultaneously
4. **Then** both devices show the same conversation with all 6 messages in chronological order
5. **Then** no messages are duplicated or lost

### Scenario 7: Encryption at Rest Verification

1. **Given** Device A has queued messages containing text and a photo
2. **When** examining the app's local storage (via Device File Explorer or `adb shell`)
3. **Then** the `messages` table content is encrypted (SQLCipher)
4. **Then** any media files in the queue directory are encrypted (`EncryptedFile` — `.ef` extension or encrypted header)
5. **When** examining plaintext content, **Then** no plaintext message text or media bytes are visible outside the encrypted containers

## Run Tests

```bash
# Unit tests
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.data.local.dao.OutgoingQueueDaoTest"
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.data.local.dao.TransferSessionDaoTest"
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.worker.MessageSenderWorkerTest"
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.util.StorageMonitorTest"

# Instrumentation tests
./gradlew :app:connectedAndroidTest --tests "com.example.lovyn.data.local.dao.OutgoingQueueDaoInstrumentedTest"
./gradlew :app:connectedAndroidTest --tests "com.example.lovyn.sync.ResumableTransferInstrumentedTest"
```

## Expected Outcomes

| Scenario | Success Criterion | SC Reference |
|----------|-------------------|-------------|
| Offline queue → delivery | 100% of messages delivered | SC-001 |
| Media integrity | 100% pass integrity verification | SC-002 |
| Resumable transfer | ≥95% resume rate | SC-004 |
| Storage warning | Queue blocked at 90%, user warned | FR-013 |
| Concurrent sync | Consistent state within 5 min | SC-003 |
| Encryption | No plaintext in queue storage | SC-009 |
| Status visibility | Status visible within 1 second | SC-005 |
