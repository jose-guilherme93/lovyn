# Research: Offline Delivery & Guaranteed Integrity

## Decisions

### Decision 1: Resumable Media Transfer Strategy
- **Decision**: Chunked transfer with per-chunk SHA-256 checksums, resumed via byte-range requests
- **Rationale**: Existing Ktor client/server supports `ByteReadChannel` and partial content. Chunk size of 256 KB balances overhead vs resumption granularity. Each chunk carries its own checksum so partial failures only re-send failed chunks.
- **Alternatives considered**: Single-shot transfer (no resume, violates SC-004), streaming with checkpoint at database level (higher complexity, no significant gain)

### Decision 2: Long-Running Queue Worker
- **Decision**: Use WorkManager with `PeriodicWorkRequest` (15 min interval) + `OneTimeWorkRequest` for immediate send attempts; track retry count in `OutgoingMessageQueue` table with exponential backoff calculated in-worker
- **Rationale**: WorkManager survives app restarts and Doze mode. Existing `MessageSenderWorker` already uses this pattern. 48-hour timeout enforced by checking `createdAt` vs current time before each send attempt.
- **Alternatives considered**: Foreground service (battery drain, unnecessary for periodic check), AlarmManager (no Doze guarantee)

### Decision 3: File-Level Encryption for Queued Media
- **Decision**: Use Android `EncryptedFile` from Security-Crypto library (AES256-GCM) for media files in the queue directory
- **Rationale**: Constitution mandates SQLCipher for database (already covers text messages). Media files cannot be stored in Room efficiently, so they need separate encryption. `EncryptedFile` is the standard AndroidX approach, compatible with minSdk 26.
- **Alternatives considered**: Manual AES encryption via `CipherInputStream` (more boilerplate, same security level), storing media as BLOBs in Room (performance issues for large files)

### Decision 4: Storage Monitoring
- **Decision**: Use `StorageManager.getStorageVolume()` + `getAllocatableBytes()` to detect when queue storage exceeds 90% of available space
- **Rationale**: `StorageManager` is the modern Android API (replaced deprecated `Environment.getExternalStorageDirectory()`). Get available bytes for the app-specific storage directory where the queue lives.
- **Alternatives considered**: `File.getFreeSpace()` (less accurate for app-specific quota), custom threshold calculation (hard to maintain)

### Decision 5: Concurrent Sync Conflict Resolution
- **Decision**: Last-writer-wins (LWW) with server-assigned sequence number per device. Each device maintains a monotonically increasing counter. Messages are ordered by (sequence_number, device_id) tuple.
- **Rationale**: Simple, deterministic, and already partially implemented in existing sync protocol. For 1:1 couples app, concurrent edits are rare enough that LWW is acceptable.
- **Alternatives considered**: CRDTs (overkill for 2 devices), Operational Transform (complexity not justified)

### Decision 6: Delivery Status Observability
- **Decision**: Log to existing `StatusLogEntity` table (structured JSON) with queue depth, per-message delivery latency, success/failure counts, retry distribution, integrity failures
- **Rationale**: Reuses existing logging infrastructure from 005. No new storage needed. Logs accessible via existing settings screen.
- **Alternatives considered**: Dedicated metrics dashboard (overkill for 2-user app), logcat-only (lost on device restart)

## Dependencies

| Dependency | Purpose | Already Used? |
|------------|---------|---------------|
| AndroidX Security-Crypto (`EncryptedFile`) | File-level encryption for queued media | No — new addition |
| Ktor (`ByteReadChannel`, partial content) | Resumable chunked media transfer | Yes — used in LovynSyncServer |
| WorkManager | Periodic queue processing | Yes — used by MessageSenderWorker |
| Room | Queue metadata, delivery receipts, logs | Yes — source of truth |
