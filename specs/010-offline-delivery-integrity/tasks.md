---

description: "Task list for Offline Delivery & Guaranteed Integrity feature implementation"

---

# Tasks: Offline Delivery & Guaranteed Integrity

**Input**: Design documents from `specs/010-offline-delivery-integrity/`

**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/

**Tests**: Per constitution (Principle III — Test-First, NON-NEGOTIABLE), write tests before implementation for each component. Test tasks are included for critical paths; implement additional tests per Red-Green-Refactor cycle during development.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

- Single Android module: `app/src/main/java/com/example/lovyn/`
- Tests: `app/src/test/java/com/example/lovyn/` (unit) and `app/src/androidTest/java/com/example/lovyn/` (instrumented)

---

## Phase 1: Setup (New Entities & DAOs)

**Purpose**: Create the new Room entities, DAOs, and database migration needed by all user stories.

- [x] T001 [P] Create `OutgoingQueueItemEntity` in `app/src/main/java/com/example/lovyn/data/local/entity/OutgoingQueueItemEntity.kt`
- [x] T002 [P] Create `TransferSessionEntity` in `app/src/main/java/com/example/lovyn/data/local/entity/TransferSessionEntity.kt`
- [x] T003 [P] Create `OutgoingQueueDao` in `app/src/main/java/com/example/lovyn/data/local/dao/OutgoingQueueDao.kt`
- [x] T004 [P] Create `TransferSessionDao` in `app/src/main/java/com/example/lovyn/data/local/dao/TransferSessionDao.kt`
- [x] T005 Bump database version and add migration for `outgoing_queue` and `transfer_sessions` tables in `app/src/main/java/com/example/lovyn/data/local/LovynDatabase.kt`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core infrastructure that MUST be complete before ANY user story can be implemented.

**⚠️ CRITICAL**: No user story work can begin until this phase is complete.

- [x] T006 Create `StorageMonitor` utility in `app/src/main/java/com/example/lovyn/util/StorageMonitor.kt` (FR-013 — detect 90% threshold via `StorageManager`)
- [x] T007 Create `MediaEncryptionManager` utility for `EncryptedFile`-based media encryption/decryption in `app/src/main/java/com/example/lovyn/util/MediaEncryptionManager.kt` (FR-011)
- [x] T008 [P] Create `OfflineDeliveryRepository` in `app/src/main/java/com/example/lovyn/data/repository/OfflineDeliveryRepository.kt` (orchestrates queue + storage + retry)
- [x] T009 [P] Create `OutgoingQueueDao` unit test in `app/src/test/java/com/example/lovyn/data/local/dao/OutgoingQueueDaoTest.kt`
- [x] T010 [P] Create `TransferSessionDao` unit test in `app/src/test/java/com/example/lovyn/data/local/dao/TransferSessionDaoTest.kt`

**Checkpoint**: Foundation ready — user story implementation can now begin in parallel.

---

## Phase 3: User Story 1 — Guaranteed Delivery Despite Offline Periods (Priority: P1) 🎯 MVP

**Goal**: Every message and media sent from device A eventually reaches device B even if B is offline for hours or days, without manual intervention.

**Independent Test**: Send 5 text messages while partner is offline, bring partner online, verify all 5 arrive within 5 minutes in correct order with status transitioning QUEUED → SENDING → DELIVERED on the sender's device.

### Implementation for User Story 1

- [x] T011 [US1] Implement extended retry logic in `MessageSenderWorker` in `app/src/main/java/com/example/lovyn/worker/MessageSenderWorker.kt` — add exponential backoff (30s base, 2x multiplier, 2h cap) and 48-hour expiry check
- [x] T012 [US1] Implement `OfflineQueueManager` in `app/src/main/java/com/example/lovyn/worker/OfflineQueueManager.kt` — orchestrate queue insert, periodic processing via WorkManager, status transitions
- [x] T013 [US1] Integrate `StorageMonitor` into `OfflineDeliveryRepository` — block new queue inserts when storage exceeds 90% usage, emit user-visible warning event
- [x] T014 [US1] Add `queueStatus` field to `Message` domain model in `app/src/main/java/com/example/lovyn/data/model/Message.kt` and map from `OutgoingQueueItemEntity`
- [x] T015 [US1] Add delivery failure notification channel in `app/src/main/java/com/example/lovyn/notification/` for FR-010 (permanent failure alert with retry action)
- [x] T016 [US1] Add logging for queue depth, delivery success/failure events to `StatusLogEntity` in `app/src/main/java/com/example/lovyn/data/local/entity/StatusLogEntity.kt` (FR-012)

**Checkpoint**: At this point, User Story 1 should be fully functional — messages queue offline, deliver when partner reconnects, with retry, storage warning, and failure notification.

---

## Phase 4: User Story 2 — Media Integrity Across Delivery Chain (Priority: P1)

**Goal**: Photos, voice notes, videos, and files arrive exactly as sent — no corruption, truncation, or degradation — regardless of how long delivery takes.

**Independent Test**: Send a 10 MB photo while partner is offline (or disconnect mid-transfer), bring partner online, verify the photo arrives bit-for-bit identical (checksum match) and resumable transfers pick up from interruption point without full re-transfer.

### Implementation for User Story 2

- [x] T017 [P] [US2] Implement `/media/init` endpoint in `LovynSyncServer` in `app/src/main/java/com/example/lovyn/sync/LovynSyncServer.kt` — allocate temp file, return `fileId`
- [x] T018 [P] [US2] Implement `/media/chunk/{fileId}` endpoint — accept chunk bytes, verify per-chunk checksum, append to temp file, return `bytesReceived`
- [x] T019 [P] [US2] Implement `/media/complete/{fileId}` endpoint — verify final SHA-256, move file to final media storage, send delivery ack
- [x] T020 [P] [US2] Implement `/queue/batch` endpoint — accept ordered batch of messages for bulk delivery after offline period, return per-message verification results
- [x] T021 [US2] Implement chunked upload client in `MediaSyncWorker` in `app/src/main/java/com/example/lovyn/worker/MediaSyncWorker.kt` — split file into 256 KB chunks, upload with retry per chunk, verify per-chunk checksums
- [x] T022 [US2] Implement deduplication in existing `POST /message` handler — check `messageId` before insert, return `{"result":"duplicate"}` if already received
- [x] T023 [US2] Add `integrityVerified` status propagation to delivery receipt flow — when receiver verifies checksum, send ack with `VERIFIED`/`MISMATCH` status

**Checkpoint**: At this point, User Story 2 should be fully functional — media transfers resume from interruption, integrity is verified, and corruptions trigger automatic re-transfer.

---

## Phase 5: User Story 3 — Consistent Conversation State (Priority: P2)

**Goal**: Both devices show identical conversation history — no phantom messages, no missing content, no ordering mismatches.

**Independent Test**: Put both devices offline, send messages from both sides, bring both online simultaneously, verify both show the same 6 messages in chronological order with no duplicates.

### Implementation for User Story 3

- [x] T024 [US3] Implement `/queue/status` endpoint in `LovynSyncServer` in `app/src/main/java/com/example/lovyn/sync/LovynSyncServer.kt` — return queue depth, pending count, recent failures
- [ ] T025 [US3] Implement concurrent sync conflict resolution in `OfflineDeliveryRepository` — last-writer-wins with server-assigned sequence number per device, enforce chronological ordering (FR-009)
- [ ] T026 [US3] Implement `ConflictResolutionLog` mechanism — record how ordering conflicts were resolved, store in `ConflictResolutionLog` entity for audit
- [ ] T027 [US3] Add `deliveryLatencyMs` computation in `OfflineDeliveryRepository` — timestamp from send to delivery confirmation, log to observability system
- [x] T028 [US3] Enforce chronological ordering in `/queue/batch` and `/message` endpoints — messages MUST be inserted in `timestamp` order, reject out-of-order batches if they create gaps

**Checkpoint**: All user stories should now be independently functional.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Encryption integration, observability hardening, and validation.

- [x] T029 [P] Integrate `MediaEncryptionManager` with the media queue — encrypt media files on queue insert, decrypt on send (FR-011)
- [x] T030 [P] Add delivery latency and queue depth metrics to existing observability/logging infrastructure in `StatusLogEntity`
- [x] T031 Add retry header (`X-Retry-Count`) and expiry header (`X-Message-Expires`) to existing `POST /message` sender in `MessageSenderWorker`
- [ ] T032 Run `quickstart.md` validation scenarios — verify all 7 scenarios produce expected outcomes
- [ ] T033 Add missing DAO instrumented tests for migration paths in `app/src/androidTest/java/com/example/lovyn/data/local/dao/`
- [ ] T034 Final review: verify no plaintext message content or media bytes exist outside encrypted containers (SC-009)

**Checkpoint**: Feature complete. All 13 functional requirements implemented.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — can start immediately
- **Foundational (Phase 2)**: Depends on Setup completion — BLOCKS all user stories
- **User Stories (Phase 3-5)**: All depend on Foundational phase completion
  - US1 (P1) and US2 (P1) can be implemented in parallel after Phase 2
  - US3 (P2) depends on US1 completion (ordered delivery requires queue to work first)
- **Polish (Phase 6)**: Depends on all user stories being complete

### User Story Dependencies

- **User Story 1 (P1)**: Can start after Foundational — No dependencies on other stories
- **User Story 2 (P1)**: Can start after Foundational — No dependencies on US1 (uses separate endpoints and worker)
- **User Story 3 (P2)**: Depends on US1 — consistent state requires the queue mechanism to be functional

### Within Each User Story

- Models before services
- DAOs before repositories
- Repository/worker before sync endpoints
- Core implementation before integration

### Parallel Opportunities

- T001-T005 (all Phase 1) can run in parallel
- T008-T010 (Phase 2) can run in parallel
- US1 and US2 can be implemented in parallel after Phase 2 (different files, different workers)
- T001-T002 (entities) in parallel, T003-T004 (DAOs) in parallel

---

## Implementation Strategy

### MVP First (Phase 3 Only)

1. Complete Phase 1: Setup — entities and DAOs
2. Complete Phase 2: Foundational — repository, storage monitor, encryption manager
3. Complete Phase 3: User Story 1 — offline queue, retry, storage warning, failure notification
4. **STOP and VALIDATE**: Test US1 independently using Quickstart Scenario 1 and 4
5. Deploy/demo if ready

### Incremental Delivery

1. Phase 1 + 2 → Foundation ready
2. Add Phase 3 (US1) → Test independently → MVP deploy
3. Add Phase 4 (US2) → Test independently → Deploy
4. Add Phase 5 (US3) → Test independently → Deploy
5. Add Phase 6 (Polish) → Final validation → Release

### Test Strategy

Per constitution (Test-First), write tests before implementation:
- **DAO tests**: Use Room in-memory database, test CRUD and query methods (T009, T010)
- **Repository tests**: Mock DAOs and StorageMonitor, test queue orchestration logic
- **Worker tests**: Use WorkManager test listener, verify retry behavior
- **Sync tests**: Mock Ktor server/client, verify chunked transfer protocol
- **Migrate tests**: Instrumented tests verify database migration from current version

---

## Notes

- [P] tasks = different files, no dependencies
- [Story] label maps task to specific user story for traceability
- Each user story should be independently completable and testable
- Commit after each task or logical group
- The existing project already has Room, WorkManager, Ktor, and Hilt configured — no new dependency setup needed
- AndroidX Security-Crypto (`EncryptedFile`) is the only new library dependency — add to `libs.versions.toml`
