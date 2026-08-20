# Feature Specification: Connection Reliability & Send Status

**Feature Branch**: `005-connection-reliability`

**Created**: 2026-06-12

**Status**: Draft

**Input**: User description: "A conexão entre os parceiros pelo chat ou por todo o app deve ser a mais estável, confiável e previsível possível. Com status do envio de qualquer informações entre os parceiros deve ser algum feedback visual pra saber se essas informação foi enviada, e a integridade desses dados desse ser atestado de algum jeito."

## User Scenarios & Testing

### User Story 1 — Send Status with Visual Feedback (Priority: P1)

Every piece of information a user sends — messages, images, voice notes, files, stickers — MUST show its current transmission state with a clear, unambiguous visual indicator. The user must be able to tell at a glance whether their data is queued, sending, sent, delivered, read, or failed.

**Why this priority**: Without send-status feedback, users cannot trust the app. They resend messages, assume failure, or miss urgent communication. This is the core of the feature request.

**Independent Test**: Send five different content types (text, image, voice, file, sticker) in quick succession. Each one shows a visible status icon. Verify transitions: PENDING (clock/spinner) → SENT (single check) → DELIVERED (double check) → READ (filled double check or timestamp). Any failure shows a red error icon that allows retry. Upload progress (for media) is visible as a percentage or progress bar inside the message bubble.

**Acceptance Scenarios**:

1. **Given** the user is in a chat and has network connectivity, **When** they send a text message, **Then** they immediately see a PENDING indicator (clock icon or subtle spinner) that transitions to SENT (single check) within 2 seconds
2. **Given** the user is in a chat and sends a photo, **When** the photo is being uploaded, **Then** a progress indicator (e.g., percentage or circular progress) is visible inside the message bubble until upload completes
3. **Given** the partner's device has received the message, **When** the server confirms delivery, **Then** the sender's indicator transitions to DELIVERED (double check) automatically
4. **Given** the partner has opened the chat and the message is visible on their screen, **When** read-receipt is confirmed, **Then** the sender's indicator transitions to READ (filled double check or distinct style) automatically
5. **Given** a message fails to send after all retry attempts, **When** the system gives up, **Then** a red error icon is shown and the user can tap it to retry
6. **Given** the user is offline, **When** they send a message, **Then** it shows PENDING and automatically transitions to SENT once connectivity is restored (without user intervention)

---

### User Story 2 — Connection Quality & Sync Visibility (Priority: P1)

The user must be able to assess the current quality of their connection to the partner at a glance, from anywhere in the app. When the connection is unstable, the app communicates this clearly and queues operations reliably.

**Why this priority**: Connection reliability is the second pillar of the user's request. Users need to know whether the app is "working" and whether their data will get through. This builds trust and prevents data loss anxiety.

**Independent Test**: Toggle airplane mode on/off while the app is open. The indicator updates within 5 seconds. When offline, a clear persistent banner or indicator appears in the chat screen (not just Home). When connectivity returns, queued messages are sent automatically and the indicator clears. The indicator differentiates between: online (stable), online (slow/unstable), connecting, offline, and error states.

**Acceptance Scenarios**:

1. **Given** the app has a stable network connection, **When** the user is on any screen, **Then** a subtle indicator shows "connected" (e.g., green dot or similar) — visible in the chat screen top bar
2. **Given** the network is slow or intermittent, **When** connection quality degrades, **Then** the indicator changes to "unstable" (e.g., yellow/orange) within 5 seconds
3. **Given** the device is offline, **When** the user is in the chat screen, **Then** a persistent banner or indicator shows "offline — messages will be sent when connection returns" and outgoing messages show as PENDING
4. **Given** the device is offline and the user sends multiple messages, **When** connectivity is restored, **Then** all PENDING messages are sent automatically and transition to SENT without requiring manual retry
5. **Given** the user has pending messages, **When** they open the app, **Then** the pending count is visible (e.g., "3 messages waiting to send") somewhere accessible

---

### User Story 3 — Data Integrity Verification (Priority: P2)

Every piece of data exchanged between partners must be verifiably intact. The user should have confidence that what was sent is what was received — no corruption, no tampering, no silent data loss.

**Why this priority**: Data integrity is explicitly requested but is less visible day-to-day than send status and connection quality. It is foundational to trust but can be implemented behind the scenes with minimal UI surface.

**Independent Test**: Send a text message and a photo. Behind the scenes, the system computes and stores a checksum for each. The receiving device verifies the checksum on receipt. If verification passes, no user-facing signal is needed. If verification fails, the sender is notified with a "delivery integrity warning" and can retry. A "health check" option in settings allows the user to verify integrity of their entire message history.

**Acceptance Scenarios**:

1. **Given** a message is sent, **When** it is prepared for transmission, **Then** a content checksum is computed and stored alongside the message (not visible to the user)
2. **Given** a message is received by the partner, **When** it arrives, **Then** the receiving device recomputes the checksum and compares it with the sender's checksum — if they match, the message is marked as integrity-verified
3. **Given** a message fails integrity verification on receipt, **When** the mismatch is detected, **Then** the sender sees a "delivery warning" indicator (e.g., a warning icon on the message) and can request re-send
4. **Given** the user wants to verify their data is intact, **When** they navigate to Settings → Data Integrity, **Then** they can run a "verify all" check that compares checksums for all locally stored messages and reports any mismatches
5. **Given** a media file (image/voice/video) is transferred, **When** the file is received, **Then** the system verifies file integrity via checksum — corrupted files are flagged and automatically re-requested without user intervention

### Edge Cases

- **Dirty data on disk**: If the local database or file system becomes corrupted, the integrity check flags affected messages — the user sees a "data integrity issue" indicator and can choose to clear or re-sync
- **Concurrent sends**: If the user sends multiple messages rapidly while unstable, each message independently tracks its own status and retries — no message blocks another
- **Partial delivery**: A multi-part message (e.g., a large image) that is only partially received triggers a re-request of the missing parts, not a full re-send
- **Server-side delivery confirmation lost**: If the server goes down between receiving a message and sending the delivery confirmation, the next sync cycle resolves the discrepancy — the message transitions from SENT to DELIVERED on the next successful sync
- **App killed mid-send**: If the user force-closes the app while a message is in PENDING state, the message persists in the local database and is sent on next app open via the background worker
- **Read receipt privacy**: The user can toggle read receipts on/off in Settings — when off, the sender never sees READ status (only DELIVERED), but the receiver still gets their own delivery confirmation

## Requirements

### Functional Requirements

- **FR-001**: System MUST display a status indicator for every sent item (message, image, voice, video, file, sticker) showing one of: PENDING, SENDING_WITH_PROGRESS, SENT, DELIVERED, READ, or FAILED
- **FR-002**: System MUST show upload progress (percentage or progress bar) for media items during upload, derived from the existing `uploadProgress` field on Message/MessageEntity
- **FR-003**: System MUST add a READ status to the MessageStatus enum and propagate it through the full stack: entity, DAO, sync protocol, and UI icon
- **FR-004**: System MUST provide a connection quality indicator visible from the chat screen showing at minimum: connected (stable), connected (unstable/warning), connecting, offline, and error states
- **FR-005**: System MUST queue outgoing messages locally when offline and automatically send them when connectivity is restored, without requiring manual retry for each message
- **FR-006**: System MUST compute and store a content checksum for each sent message/file. The receiving side MUST verify the checksum on arrival and flag mismatches
- **FR-007**: System MUST provide a "Data Integrity" option in Settings where the user can run an on-demand verification of all locally stored messages and see results
- **FR-008**: System MUST allow the user to toggle read receipts on/off in Settings. When disabled, SENT progresses to DELIVERED but never to READ
- **FR-009**: System MUST display a count of pending/sending messages when the user has queued items waiting for delivery (e.g., in the connection indicator or a dedicated badge)
- **FR-010**: System MUST support batch retry of failed messages — either "retry all" from a failed-state banner, or individual retry per message as currently implemented

### Key Entities

- **MessageStatus**: Enumeration of transmission states — PENDING, SENDING_WITH_PROGRESS, SENT, DELIVERED, READ, FAILED. Each state has a distinct visual representation (icon + optional color). Transitions: PENDING → SENDING_WITH_PROGRESS → SENT → DELIVERED → READ, with FAILED possible from any sending state.
- **ConnectionQuality**: Enumeration of network quality states — CONNECTED_STABLE, CONNECTED_UNSTABLE, CONNECTING, OFFLINE, ERROR. Determined by network availability, latency, and sync success rate. Exposed as a state in Settings/ViewModel and consumed by UI.
- **DeliveryReceipt**: Record of delivery confirmation for a message — includes recipient device ID, timestamp of delivery, verification status (VERIFIED, MISMATCH, UNCHECKED), and the content checksum. Stored locally and synced between devices.
- **ContentChecksum**: Hash/checksum value computed over message content (text + metadata, or file bytes). Stored alongside the message entity. Used for integrity verification on the receiving side and for on-demand integrity audits.

## Success Criteria

### Measurable Outcomes

- **SC-001**: Users can identify the send status of any message within 1 second of looking at it — status icons are unambiguous and consistently positioned
- **SC-002**: 100% of sent messages show a visible status transition from PENDING to at least SENT within 5 seconds under normal network conditions
- **SC-003**: 0% of messages are silently lost — every sent message has a verifiable delivery outcome (delivered confirmed, failed explicitly, or integrity warning)
- **SC-004**: Connection quality indicator updates within 5 seconds of a network state change and is visible from the chat screen
- **SC-005**: 100% of offline-queued messages are sent automatically within 30 seconds of connectivity being restored
- **SC-006**: Data integrity verification detects 100% of simulated corruption events (modified messages or files on disk) when the on-demand check is run
- **SC-007**: Read receipt toggle in Settings takes effect within 60 seconds — messages sent after toggle-off never show READ, messages sent before continue to show their historical status

## Assumptions

- The existing offline-first architecture (Room as source of truth, WorkManager queue, background workers) is adequate and only needs UI and status-propagation enhancements — no architectural rewrite
- The existing `MessageSenderWorker` retry logic (3 attempts) is sufficient — failed messages requiring manual retry after 3 attempts is acceptable
- The existing `LovynSyncServer` can be extended to include delivery confirmations and checksums in its sync protocol without a full protocol redesign
- Users have a baseline expectation of mobile messaging behavior (WhatsApp, Telegram) — the status indicator design follows these conventions
- The READ status (FR-003) requires both sender and receiver updates: the receiver must send a read confirmation when the message is viewed, and the sender must display it. This implies changes to the sync protocol
- Checksum computation uses a standard hash function (e.g., SHA-256) — no need for cryptographic signatures for this use case (tamper detection is sufficient, forgery prevention is not required)
- The connection quality indicator (FR-004) is implemented using Android's ConnectivityManager API combined with the existing sync success/failure rate — no custom network probes needed
- Data integrity verification (FR-007) operates on locally stored data only — it does not require a full re-sync from the partner's device
