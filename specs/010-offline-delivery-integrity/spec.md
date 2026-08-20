# Spec: Offline Delivery & Guaranteed Integrity

- **Status**: `Proposed`
- **Author**: `AI Agent (speckit.specify)`
- **Created Date**: `2026-06-15`
- **Last Updated**: `2026-06-15`

---

## Goal & Context

The chat communication between partners operates on a serverless, peer-to-peer architecture within a couples app (exclusively 1:1 between two partners), which introduces inherent connectivity challenges — partners may be offline for extended periods (hours to days). Currently, there is no guarantee that messages or media sent from one device will eventually reach the other device with full integrity.

This specification defines the requirements for a reliable, store-and-forward delivery system that ensures every piece of information generated on device 1 reaches device 2, even if device 2 is offline at the time of sending. Pending media must arrive intact regardless of how long delivery takes (up to 2 days). The goal is to make the chat fully reliable despite the serverless nature of partner-to-partner communication.

---

## Clarifications

### Session 2026-06-15

- Q: Should the offline delivery queue store messages/media encrypted at rest? → A: Yes — encrypt the entire offline queue at rest using existing encrypted database + file-level encryption, ensuring queued data remains protected for up to 48 hours.
- Q: What delivery-related observability and monitoring is needed? → A: Track queue depth, per-message delivery latency, delivery success/failure rate, retry count distribution, and integrity verification failure rate as structured logs/metrics.
- Q: What delivery scenarios are out of scope? → A: The app is exclusively a couples app (1:1 between two partners). Group chat delivery and same-user multi-device sync do not exist and are naturally out of scope. No explicit exclusions needed — the app's domain already constrains scope to one-to-one.
- Q: What happens when the offline queue exceeds available device storage? → A: Block new sends with a clear user-visible warning when the queue exceeds 90% of available storage. Oldest unexpired items are preserved, new items are rejected until storage frees up or queued items are delivered.

---

## User Stories & Requirements

### User Story 1: Guaranteed Delivery Despite Offline Periods

As a user, I want every message and media I send to eventually reach my partner, even if they are offline for hours or days, so that I never have to worry about lost communication.

**Acceptance Scenarios**:

1. **Given** user A sends a text message to user B, **When** user B is offline at that moment, **Then** the message is queued locally on the serverless relay and delivered automatically when user B comes online, without any manual intervention.
2. **Given** user A sends a photo (5 MB) to user B, **When** user B remains offline for 48 hours, **Then** the photo is delivered successfully and intact when user B reconnects.
3. **Given** user A sends multiple messages and media files while user B is offline, **When** user B reconnects, **Then** all items are delivered in the correct chronological order within a reasonable timeframe (e.g., within 5 minutes for up to 100 items).
4. **Given** user A's device loses connectivity mid-send, **When** connectivity is restored, **Then** the message send resumes or retries automatically from the queue without data loss.
5. **Given** user A sends a message while both users are online, **When** delivery succeeds, **Then** both devices show consistent conversation state.

### User Story 2: Media Integrity Across Delivery Chain

As a user, I want photos, voice notes, videos, and files I send to arrive exactly as sent — with no corruption, truncation, or degradation — regardless of how long delivery takes.

**Acceptance Scenarios**:

1. **Given** user A sends a video file, **When** it is received by user B, **Then** the file is bit-for-bit identical to the original (verified via checksum).
2. **Given** a media file is partially received (connection drops mid-transfer), **When** the receiver reconnects, **Then** the transfer resumes from the last verified byte rather than starting over.
3. **Given** a media file is corrupted during transit (network error, storage fault), **When** the receiver detects the corruption via checksum mismatch, **Then** the file is automatically re-requested and re-transferred.
4. **Given** user A sends a media file while user B is offline for 24 hours, **When** user B receives it, **Then** the integrity check passes and the file opens correctly.

### User Story 3: Consistent Conversation State

As a user, I want both my device and my partner's device to show the same conversation history — no phantom messages, no missing content, no ordering mismatches.

**Acceptance Scenarios**:

1. **Given** both users are eventually online, **When** all pending messages are delivered, **Then** both devices show identical message lists (count, order, content).
2. **Given** a message fails delivery after all retry attempts, **When** the system gives up, **Then** the sender sees a clear "not delivered" indicator and can choose to retry later.
3. **Given** the user opens a conversation after being offline for 2 days, **When** the sync completes, **Then** the UI shows all new messages from the partner in correct chronological order with accurate timestamps.

### Edge Cases

- **Both devices offline simultaneously**: Messages remain queued on the relay infrastructure until either device reconnects. No data is discarded due to double-offline periods.
- **Device storage full during delivery**: If the receiving device runs out of storage while receiving media, the transfer pauses and resumes when space is freed, with integrity verified post-resume.
- **Sender storage full while queueing**: If the sender's available storage for the offline queue exceeds 90% usage, new outbound messages/media are blocked with a user-visible warning. Existing queued items are preserved and delivered when the partner reconnects.
- **App force-closed mid-sync**: If the user kills the app while sync is in progress, the sync resumes from the last checkpoint on next open. Messages already acknowledged as delivered are not re-processed.
- **Clock skew between devices**: Message ordering uses a logical clock or server-assigned sequence number, not device timestamps, to prevent ordering issues when devices have different times.
- **Very large media (>100 MB)**: Large files are transferred in chunks with individual integrity verification per chunk, allowing resumability and partial-failure recovery without full re-transfer.
- **Device compromised while data queued**: If a device is lost or stolen while messages are queued, encryption at rest ensures queued content remains inaccessible without the device unlock credentials.

## Requirements

### Functional Requirements

- **FR-001**: The system MUST queue all outgoing messages and media locally when the partner device is offline, persisting them in local storage until successful delivery is confirmed.
- **FR-002**: The system MUST support a delivery retry mechanism with progressively longer intervals between attempts, continuing retries for up to 48 hours before marking a message as permanently failed.
- **FR-003**: The system MUST compute a verifiable checksum for every message payload and media file before transmission, and the receiver MUST verify this checksum upon complete receipt before marking the item as delivered.
- **FR-004**: The system MUST support resumable media transfers — if a media transfer is interrupted, it must resume from the last verified byte, not restart from the beginning.
- **FR-005**: The system MUST maintain a delivery queue with persistent storage so that queued items survive app restarts, device reboots, and temporary storage unavailability.
- **FR-006**: The system MUST deliver queued items in the correct chronological order (by send time) when the partner reconnects, even if some items failed and were retried.
- **FR-007**: The system MUST provide a mechanism for the sender to see a delivery timeline for each message: queued → sending → delivered with integrity verified → read, or failed with reason.
- **FR-008**: The system MUST automatically re-request and re-transfer any media file that fails integrity verification on the receiving side, without user intervention.
- **FR-009**: The system MUST handle concurrent sync sessions — if both devices send messages to each other while both were offline, the merged conversation must be consistent and conflict-free on both sides.
- **FR-010**: The system MUST notify the sender when a message has been permanently undeliverable (after exhausting all retry attempts), with a clear visual indicator and retry option.
- **FR-011**: The system MUST encrypt all messages and media in the offline delivery queue at rest — text in the encrypted local database and media files with file-level encryption — ensuring queued data is protected even if the device is compromised during the queue period.
- **FR-012**: The system MUST emit structured logs capturing queue depth, per-message delivery latency (time from send to delivery confirmation), delivery success/failure counts, retry attempt distribution, and integrity verification failure events.
- **FR-013**: The system MUST monitor available storage for the offline delivery queue and block new sends with a user-visible warning when usage exceeds 90% of available storage, preserving existing queued items.

### Key Entities

- **OutgoingMessageQueue**: Persistent queue of messages and media pending delivery to the partner device. Each entry tracks the item payload, target device, creation timestamp, send attempts, last attempted time, and current status (QUEUED, SENDING, DELIVERED, FAILED).
- **DeliveryReceipt**: Record confirming receipt of a message or media by the partner device. Includes message ID, receiving device ID, delivery timestamp, integrity verification status (VERIFIED, MISMATCH), and the content checksum.
- **TransferSession**: Tracks an active or resumable media transfer between devices. Contains the file ID, total size, bytes transferred, checksum of bytes transferred so far, and session state (IN_PROGRESS, PAUSED, COMPLETED, FAILED).
- **IntegrityRecord**: Checksum/hash stored alongside each sent message and media item. Used for on-transit verification and for on-demand data integrity audits. Contains the item ID, hash algorithm, hash value, and timestamp.
- **ConflictResolutionLog**: Record of how concurrent edits or message ordering conflicts were resolved during sync, ensuring both devices converge to the same conversation state.

## Success Criteria

### Measurable Outcomes

- **SC-001**: 100% of messages sent while the partner is offline are eventually delivered when the partner reconnects, without requiring manual retry by either party.
- **SC-002**: 100% of media files (any size up to 100 MB) delivered after offline periods of up to 48 hours pass integrity verification with zero bit errors.
- **SC-003**: Conversation state is consistent between devices within 5 minutes of both devices being online simultaneously — same message count, order, and content on both sides.
- **SC-004**: Failed media transfers due to connection drops resume successfully from the interruption point at least 95% of the time, avoiding full re-transfers.
- **SC-005**: Users can determine the delivery status (queued, sending, delivered, failed) of any message within 1 second of looking at the chat interface.
- **SC-006**: Zero messages are silently lost — every sent message has a verifiable outcome (delivered intact, delivered with warning, or permanently failed with notification).
- **SC-007**: The system handles offline periods of up to 48 hours with no degradation in delivery success rate versus online-only delivery.
- **SC-008**: Users report no phantom messages (messages appearing on one device but not the other) in acceptance testing.
- **SC-009**: All queued messages and media are stored encrypted at rest — no plaintext message content or media bytes exist in the offline queue outside the encrypted database or encrypted file storage.

## Assumptions

- The existing local storage infrastructure (Room database, file storage) is sufficient to support persistent queues and integrity records — no new storage subsystem is needed.
- The serverless relay infrastructure can be extended to buffer messages for offline recipients for up to 48 hours before delivery.
- Checksum verification uses a standard hash function — sufficient for integrity verification (tamper detection is the goal, not cryptographic authentication).
- Media transfer resumability is implemented at the application layer (chunked transfer with per-chunk checksums) — no protocol-level assumptions.
- The maximum offline period the system must handle is 48 hours, after which undelivered messages are marked as permanently failed with user notification.
- Message ordering uses a server-assigned or logical sequence number rather than device timestamps to ensure consistency across devices with different system clocks.
- The system builds upon or is compatible with the send-status indicators and connection quality features defined in 005-connection-reliability.
