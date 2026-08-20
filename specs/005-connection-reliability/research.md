# Research: Connection Reliability & Send Status

## Status: Complete

## Key Decisions

### Decision 1: Add READ + SENDING_WITH_PROGRESS to MessageStatus enum

- **Decision**: Extend `MessageStatus` from `{PENDING, SENT, DELIVERED, FAILED}` to `{PENDING, SENDING_WITH_PROGRESS, SENT, DELIVERED, READ, FAILED}`
- **Rationale**: Spec requires upload progress visibility (SENDING_WITH_PROGRESS) and read receipts (READ). Both require first-class status values for consistent UI rendering and DAO queries.
- **Alternatives considered**:
  - Using a separate `isRead` boolean flag — rejected because it requires status-aware UI branching and complicates the status transition chain
  - Deriving progress solely from `uploadProgress < 1f` without a dedicated enum value — rejected because it conflates upload state with transmission state

### Decision 2: Fix markAsDelivered — sender must receive delivery acknowledgment

- **Decision**: After `MessageSenderWorker` receives HTTP 200 from the partner's `/message` endpoint, call `markAsDelivered(messageId)` on the sender's own DB (in addition to the existing `markAsSent`)
- **Rationale**: Currently `markAsDelivered()` is defined in `MessageDao` but **never called**. The sender's message stays `SENT` forever because the `/message` endpoint response (`{"result":"ok"}`) is not processed as a delivery confirmation. The partner's server sets `DELIVERED` only on its own local DB.
- **Alternatives considered**:
  - Adding a dedicated `/message_ack` endpoint — overly complex; the existing HTTP 200 response is sufficient to confirm delivery
  - Polling partner's `/sync/manifest` for delivery status — adds latency (up to 15 min); unacceptable for real-time UX
- **Implementation**: In `MessageSenderWorker.doWork()`, after `markAsSent(messageId)` (line 124), also call `markAsDelivered(messageId)`. The worker already received HTTP 200, confirming the partner's server accepted the message — this is the delivery confirmation.

### Decision 3: Connection quality indicator uses ConnectivityManager + sync success rate

- **Decision**: Combine Android's `ConnectivityManager.getActiveNetworkInfo()` with observed sync success/failure rate to determine connection quality. Publish as a `ConnectionQuality` enum via a shared `StateFlow` in a new `ConnectionMonitor` class (observable by any ViewModel).
- **Rationale**: `ConnectivityManager` alone cannot distinguish "connected but slow" from "connected and fast." By tracking recent sync success rate (e.g., last 5 worker runs), we can detect degraded quality.
- **Alternatives considered**:
  - Ping-based latency measurement — adds unnecessary network overhead
  - Relying solely on `ConnectivityManager` — can't detect "connected but failing" scenarios
- **Implementation**: New `ConnectionMonitor` class (singleton) that observes network state via `ConnectivityManager.registerDefaultNetworkCallback()` and maintains a sliding window of sync outcomes. Exposes `connectionQuality: StateFlow<ConnectionQuality>`.

### Decision 4: Content checksums use SHA-256 computed at send time

- **Decision**: Compute SHA-256 checksum over message content (text + metadata concatenation, or full file bytes for media) at the point of `sendMessage()`/`sendVoiceMessage()` in `LocalChatRepository`. Store in a new `checksum: String` column on `MessageEntity`.
- **Rationale**: SHA-256 is fast on mobile hardware, well-supported in standard Java libraries (`java.security.MessageDigest`), and provides strong collision resistance. Tamper detection is the goal, not forgery prevention — no cryptographic signature needed.
- **Alternatives considered**:
  - CRC32 — faster but trivial to forge; provides no meaningful tamper detection
  - MD5 — deprecated, collision-broken
  - SHA-1 — deprecated, collision-broken
  - BLAKE2s — fast but requires additional library dependency

### Decision 5: Rename DataIntegrityWorker and add real integrity verification

- **Decision**: Rename `DataIntegrityWorker` → `DeltaSyncWorker` (current functionality is manifest-based delta sync). Create a new `IntegrityVerificationWorker` that computes checksums for all locally stored messages and compares against the stored `checksum` column.
- **Rationale**: The existing worker name is misleading — it performs timestamp-based delta sync, not integrity checking. A separate worker is needed for the on-demand "Data Integrity" check (FR-007) and periodic background verification.
- **Alternatives considered**: Overloading the existing worker — rejected because the two concerns (sync vs. integrity) have different scheduling patterns and failure modes

### Decision 6: Read receipt toggle in SettingsEntity

- **Decision**: Add `readReceiptsEnabled: Boolean = true` to `SettingsEntity`. When false, the sender's READ indicator never activates — SENT progresses to DELIVERED but stops there.
- **Rationale**: Privacy control must be stored persistently and synced between devices. `SettingsEntity` already stores all user preferences and is synced via the existing `/chat_settings` endpoint.
- **Alternatives considered**:
  - Per-conversation toggle — scope too narrow; user expects app-wide setting
  - No toggle — violates Privacy principle; READ status exposes partner's behavior

## Gaps Discovered in Research

| Gap | Severity | Fix Required |
|-----|----------|-------------|
| `markAsDelivered()` defined but never called | HIGH | Worker must call it after HTTP 200 |
| `uploadProgress` tracked in DB but never rendered in UI | HIGH | All 5 message content composables need progress display |
| Connection status never auto-updates on network loss | MEDIUM | `ConnectionMonitor` must observe network state |
| No status-based DAO queries | MEDIUM | Add `getMessagesByStatus()`, `getPendingCount()`, etc. |
| No READ status anywhere | HIGH | Full stack: enum, entity, DAO, sync, UI |
| Read receipts not toggleable | MEDIUM | SettingsEntity + SettingsScreen UI |
| No checksums/hashes anywhere | HIGH | Add SHA-256 at send + verify at receive |
| DataIntegrityWorker is misnamed (delta-sync only) | LOW | Rename + create new integrity worker |
| No delivery acknowledgment from receiver to sender | HIGH | Worker must process HTTP 200 as delivery confirmation |
| Audio messages don't show status icon at all | LOW | Add MessageStatusIcon to AudioPlayer composable |
| `retryMessage()` in ChatViewModel recreates the message | MEDIUM | Should re-enqueue the existing failed message, not create a new one |

## Architecture Constraints

- Room DB is the single source of truth — all status transitions and checksums are persisted
- Sync is peer-to-peer via embedded Ktor server — no central server, so delivery confirmations and read receipts flow through the existing bidirectional HTTP communication
- Background workers run with WorkManager — all network operations are already queued with `NetworkType.CONNECTED` constraint
- UI updates via StateFlow — composables react to state changes; adding new state fields requires minimal ViewModel changes
- All new database columns require migration in `DatabaseProvider.kt` — existing migrations follow `MIGRATION_X_Y` pattern
