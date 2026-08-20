# Implementation Plan: Offline Delivery & Guaranteed Integrity

**Branch**: `010-offline-delivery-integrity` | **Date**: 2026-06-15 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/010-offline-delivery-integrity/spec.md`

---

## Summary

Enhance the existing offline-first messaging infrastructure (already partially built via 005-connection-reliability) to provide guaranteed store-and-forward delivery with end-to-end integrity for a 1:1 couples chat app. Key additions: persistent delivery queue with 48-hour retry, resumable media transfers with chunk-level checksums, encryption at rest for queued data, storage pressure monitoring, and delivery observability (structured logs).

---

## Technical Context

**Language/Version**: Kotlin 1.9+, Jetpack Compose (BOM 2024+)

**Primary Dependencies**: Room, Ktor (server + client), Hilt, Kotlinx Serialization, WorkManager

**Storage**: Room (encrypted via SQLCipher) for queue metadata + message payloads; encrypted file storage for queued media

**Testing**: JUnit 5, Turbine (Flow testing), Compose UI Testing, MockK, Room-in-memory for DAO tests

**Target Platform**: Android (minSdk 26, targetSdk 34+)

**Project Type**: Android mobile app (couples-only, 1:1 P2P communication)

**Performance Goals**: 
- 100 queued items delivered within 5 minutes after partner reconnects (SC-003)  
- Delivery status visible within 1 second of glancing at chat UI (SC-005)  
- Resumable transfers recover at least 95% of interrupted transfers without full re-transfers (SC-004)

**Constraints**: 
- Offline-first: Room is single source of truth, all operations queue when offline  
- Encrypted storage: queued messages/media must be encrypted at rest (FR-011)  
- 48-hour max offline period before permanent failure (FR-002)  
- 90% storage threshold blocks new sends with user warning (FR-013)  
- Builds on 005-connection-reliability send-status UI and sync protocol extensions

**Scale/Scope**: 2 devices (1:1), up to 100 MB individual media files, unbounded queue until 90% storage threshold

---

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

### Gate I: Offline-First Architecture
- **Pass**: The feature is fundamentally offline-first — queueing, retry, resumable transfers, and deferred delivery all ensure meaningful operation without connectivity. Room remains source of truth.

### Gate II: Privacy & Security
- **Pass**: FR-011 mandates encryption at rest for queued data, aligning with encrypted database requirement. No new security concerns introduced.

### Gate III: Test-First (NON-NEGOTIABLE)
- **Pass**: All 13 FRs have acceptance scenarios. Unit tests required for queue logic, state transitions, storage monitoring, encryption wrapper. Instrumentation tests for DAO migrations and worker flows.

### Gate IV: Modular Architecture
- **Pass**: New components (OfflineQueueManager, MediaTransferManager, StorageMonitor) follow existing layer structure. Dependencies flow inward. No circular dependencies.

### Gate V: Observability & Reliability
- **Pass**: FR-012 mandates structured logging for queue depth, delivery latency, success/failure rates, retry counts, and integrity failures. Background workers already implement retry logic.

### Complexity Tracking
- No violations. Feature extends existing infrastructure without introducing new architectural patterns or dependencies beyond what the project already uses.

---

## Project Structure

### Documentation (this feature)

```text
specs/010-offline-delivery-integrity/
├── plan.md              # This file
├── spec.md              # Feature specification
├── research.md          # Phase 0 output
├── data-model.md        # Phase 1 output
├── quickstart.md        # Phase 1 output
├── contracts/           # Phase 1 output
│   └── sync-protocol-extensions.md
├── checklists/
│   └── requirements.md
└── tasks.md             # Phase 2 output (/speckit.tasks)
```

### Source Code (repository root)

```text
app/src/main/java/com/example/lovyn/
├── data/
│   ├── local/
│   │   ├── dao/
│   │   │   ├── MessageDao.kt              # [MODIFY] Add queue queries
│   │   │   └── DeliveryReceiptDao.kt       # [MODIFY] Add integrity queries
│   │   └── entity/
│   │       ├── MessageEntity.kt            # [MODIFY] Add queue-related fields
│   │       └── DeliveryReceiptEntity.kt    # [MODIFY] Extend if needed
│   └── model/
│       └── Message.kt                     # [MODIFY] Add domain types
├── sync/
│   ├── LovynSyncServer.kt                 # [MODIFY] Extend protocol for resumable transfers
│   └── ConnectivityService.kt             # [USE] Existing connectivity monitoring
├── worker/
│   ├── MessageSenderWorker.kt             # [MODIFY] Extended retry, 48-hour timeout
│   ├── MediaSyncWorker.kt                 # [MODIFY] Resumable chunked transfers
│   ├── IntegrityVerificationWorker.kt     # [MODIFY] Enhanced checks
│   └── [NEW] OfflineQueueManager.kt       # Queue orchestration
├── [NEW] data/repository/
│   └── OfflineDeliveryRepository.kt       # Queue, storage, retry orchestration
├── util/
│   └── [NEW] StorageMonitor.kt            # FR-013: Storage pressure detection
├── notification/
│   └── [USE] Existing notification channels for delivery failure alerts
```

**Structure Decision**: Follow existing single-module Android architecture — no new modules needed.

---

## Complexity Tracking

No constitutional violations. All extensions follow existing patterns (workers, Room entities, sync protocol endpoints).
