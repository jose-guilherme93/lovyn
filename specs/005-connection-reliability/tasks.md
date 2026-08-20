---

description: "Task list for Connection Reliability & Send Status"

---

# Tasks: Connection Reliability & Send Status

**Input**: Design documents from `specs/005-connection-reliability/`

**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/

**Tests**: Test tasks are included per the specification's verification plan.

**Organization**: Tasks are grouped by user story to enable independent implementation and validation.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

- **Android project**: `app/src/main/java/com/example/lovyn/` for source,
  `app/src/test/java/com/example/lovyn/` for unit tests
- Paths shown are relative to repository root

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Database migrations, data model extensions, and shared infrastructure before any user story work

- [x] T001 Extend `MessageStatus` enum — add `READ` and `SENDING_WITH_PROGRESS` values in `app/src/main/java/com/example/lovyn/data/model/Message.kt`. Update the default value of `Message.uploadProgress` from `1.0f` to `0f` to accurately reflect "not started"
- [x] T002 Add new columns to `MessageEntity` in `app/src/main/java/com/example/lovyn/data/local/entity/MessageEntity.kt`: `checksum: String? = null`, `integrityVerified: Boolean = false`, `deliveredAt: Long? = null`, `readAt: Long? = null`. Write DB migration in `app/src/main/java/com/example/lovyn/data/local/DatabaseProvider.kt`
- [x] T003 [P] Add `readReceiptsEnabled: Boolean = true` field to `SettingsEntity` in `app/src/main/java/com/example/lovyn/data/local/entity/SettingsEntity.kt`. Write DB migration in `DatabaseProvider.kt`
- [x] T004 [P] Add new DAO methods to `MessageDao` in `app/src/main/java/com/example/lovyn/data/local/dao/MessageDao.kt`: `getPendingCount()`, `getFailedMessages()`, `getUnverifiedMessages()`, `markAsRead(id, timestamp)`, `updateChecksum(id, checksum)`, `updateIntegrityStatus(id, verified)`, `getSentButNotDelivered()` — all with corresponding `@Query` annotations. The existing `markAsDelivered(id)` must also set `deliveredAt`
- [x] T005 [P] Create `ConnectionMonitor` class (new file in `app/src/main/java/com/example/lovyn/util/ConnectionMonitor.kt`) — a singleton that observes `ConnectivityManager.registerDefaultNetworkCallback()` and maintains a sliding window of sync success/failure rate. Exposes `connectionQuality: StateFlow<ConnectionQuality>` with values `CONNECTED_STABLE`, `CONNECTED_UNSTABLE`, `CONNECTING`, `OFFLINE`, `ERROR`. Define `ConnectionQuality` enum in `app/src/main/java/com/example/lovyn/data/model/ConnectionQuality.kt`
- [x] T006 [P] Create `DeliveryReceiptEntity` in `app/src/main/java/com/example/lovyn/data/local/entity/DeliveryReceiptEntity.kt` with columns: `messageId` (PK), `deliveredToDevice`, `deliveredAt`, `checksumSent`, `checksumReceived`, `verificationStatus` (VERIFIED/MISMATCH/UNCHECKED), `ackedByPartner`. Create corresponding DAO `DeliveryReceiptDao` and add to `AppDatabase`

**Checkpoint**: Foundation ready — user story implementation can now begin

---

## Phase 2: User Story 1 — Send Status with Visual Feedback (Priority: P1) 🎯 MVP

**Goal**: Every sent item shows its transmission state (PENDING→SENDING_WITH_PROGRESS→SENT→DELIVERED→READ→FAILED) with clear visual icons and upload progress. Read receipts are toggleable. Failed messages can be retried.

**Independent Test**: Send five different content types (text, image, voice, file, sticker) in quick succession. Each shows visible status icons. Verify transitions. Upload progress visible for media. Failure shows red error icon with retry.

### Implementation for User Story 1

- [x] T007 [US1] Fix `markAsDelivered` — in `MessageSenderWorker.doWork()` (`app/src/main/java/com/example/lovyn/worker/MessageSenderWorker.kt`), after the HTTP 200 success path (lines 123-126), also call `db.messageDao().markAsDelivered(messageId)` so the sender's message transitions from SENT to DELIVERED. Also set `deliveredAt` timestamp. This is the most impactful gap — `markAsDelivered()` is defined but never called
- [x] T008 [P] [US1] Update `MessageStatusIcon` composable in `app/src/main/java/com/example/lovyn/ui/components/chat/ChatCommon.kt` — add `uploadProgress: Float` parameter. When `status == PENDING` and `uploadProgress in 0f..<1f`, show a `LinearProgressIndicator` (small, 2dp height) below the icon instead of the clock icon. Add icon for `READ` status (e.g., `DoneAll` with a filled style or distinct blue tint). Update icon for `SENDING_WITH_PROGRESS` (e.g., a subtle spinner or animated progress)
- [x] T009 [P] [US1] Thread `message.uploadProgress` through the composable hierarchy — pass it from `MessageItem.kt` → each `MessageContent.kt` composable → `MessageStatusIcon`. In each of the 5 message content composables (`TextMessageContent`, `ImageVideoMessageContent`, `VideoNoteMessageContent`, `StickerMessageContent`, `FileMessageContent`), add the `uploadProgress` argument to the `MessageStatusIcon` call
- [x] T010 [P] [US1] Add upload progress overlay to `ImageVideoMessageContent` in `app/src/main/java/com/example/lovyn/ui/components/chat/MessageContent.kt` — when `isMe && status == PENDING && uploadProgress < 1f`, show a semi-transparent overlay with a `LinearProgressIndicator` showing `uploadProgress` on top of the image/video thumbnail
- [x] T011 [US1] Add `READ` status propagation in sync protocol — extend `LovynSyncServer` (`app/src/main/java/com/example/lovyn/sync/LovynSyncServer.kt`) with a new `POST /read_receipt` endpoint. On the receiving side, when a message composable enters the LazyColumn viewport, send a read receipt via HTTP POST to the partner's `/read_receipt` endpoint. Throttle to at most 1 receipt per 2 seconds, batching visible message IDs. Respect `settings.readReceiptsEnabled`
- [x] T012 [US1] Implement read receipt sending in `ChatViewModel` — add logic to detect when messages enter the viewport via `LazyListState.firstVisibleItemIndex` (or similar). For the newest visible incoming message, fire a read receipt to the partner. Respect `settingsEntity.readReceiptsEnabled`. File: `app/src/main/java/com/example/lovyn/ui/screens/ChatViewModel.kt`
- [x] T013 [US1] Handle incoming read receipts in `LovynSyncServer` — new `POST /read_receipt` handler calls `messageDao.markAsRead(messageId, readAt)` on the sender's DB. Update the `messages` StateFlow so the UI shows READ icon. File: `app/src/main/java/com/example/lovyn/sync/LovynSyncServer.kt`
- [x] T014 [US1] Add `MessageStatusIcon` to audio messages — in `MessageItem.kt` AudioPlayer branch (lines 262-275), add a status icon row alongside the audio playback controls, matching the pattern used by other message types. Show upload progress when sending. File: `app/src/main/java/com/example/lovyn/ui/components/chat/MessageItem.kt`
- [x] T015 [US1] Fix `retryMessage()` in `ChatViewModel.kt` (lines 647-655) — instead of re-creating the message via `sendMessage()`, re-enqueue the existing failed message by calling `workerEnqueuer.enqueueMessageSend(existingMessage)` with the original `message.id`. Set its status back to `PENDING` so the worker picks it up again. This avoids creating duplicate rows
- [x] T016 [P] [US1] Add READ status icon to `MessageStatusIcon` — define a distinct visual for `READ` (e.g., a filled/double-check icon with a blue tint, or a check with a small eye icon). All 5 message content composables automatically show it via the status enum. File: `app/src/main/java/com/example/lovyn/ui/components/chat/ChatCommon.kt`

**Checkpoint**: User Story 1 fully functional. Send status flows end-to-end. Read receipts work end-to-end when enabled. Upload progress visible.

---

## Phase 3: User Story 2 — Connection Quality & Sync Visibility (Priority: P1)

**Goal**: Connection quality indicator visible from chat screen. Offline banner, auto-queue, auto-send on reconnect. Pending message count visible.

**Independent Test**: Toggle airplane mode on/off. Indicator updates within 5 seconds. Offline banner visible in chat. Messages queue and auto-send within 30 seconds of reconnect. Pending count shown.

### Implementation for User Story 2

- [x] T017 [US2] Integrate `ConnectionMonitor` into `ChatViewModel` — add `connectionQuality: StateFlow<ConnectionQuality>` as a public state in `ChatViewModel.kt`. Observe `ConnectionMonitor.connectionQuality` and expose it for UI collection. When quality drops to `OFFLINE`, the ViewModel should ensure all outgoing messages get status `PENDING` (already the default) and the worker will handle them on reconnect
- [x] T018 [US2] Add connection quality indicator to `ChatScreen.kt` — in the top bar area, alongside the partner name/status, show a small colored dot or icon based on `connectionQuality`: green for `CONNECTED_STABLE`, yellow/orange for `CONNECTED_UNSTABLE`, rotating/spinning for `CONNECTING`, red for `OFFLINE` and `ERROR`. Use a tooltip or text label for accessibility
- [x] T019 [US2] Add offline banner to `ChatScreen.kt` — when `connectionQuality == OFFLINE`, show a persistent banner below the top bar: "Offline — messages will be sent when connection returns". The banner should be dismissible (swipe away) but reappears while offline
- [x] T020 [US2] Add pending message count badge — in `ChatScreen.kt`, when `connectionQuality == OFFLINE` and pending messages > 0, show a badge or small text "(N waiting)" in the top bar or banner. Query `messageDao.getPendingCount()` (from T004) to get the count. Update reactively via a new `pendingCount: StateFlow<Int>` in `ChatViewModel`
- [x] T021 [US2] Auto-set `SettingsEntity.connectionStatus` to `DISCONNECTED` on network loss — in `ConnectionMonitor`, when `ConnectivityManager` reports no network, update the settings DB to reflect `DISCONNECTED`. This ensures the HomeScreen banner (which reads `connectionStatus` from settings) also updates. Previously, `connectionStatus` was only written during pairing operations
- [x] T022 [US2] Add retry-all-failed control — in `ChatViewModel`, add a `retryAllFailed()` method that iterates over all FAILED messages and re-enqueues each one via the worker (same pattern as T015). Expose a `hasFailedMessages: StateFlow<Boolean>` and wire a "Retry All" button in the chat screen when failed messages exist

**Checkpoint**: User Stories 1 AND 2 both functional. Connection quality visible, offline banner works, pending count shows, auto-send on reconnect works.

---

## Phase 4: User Story 3 — Data Integrity Verification (Priority: P2)

**Goal**: SHA-256 checksums computed at send and verified on receive. Integrity warnings on mismatch. On-demand "Data Integrity" check in Settings.

**Independent Test**: Send text and photo. Checksum computed and stored. Receiving device verifies. If mismatch, sender sees warning. Settings → Data Integrity runs verification on all stored messages.

### Implementation for User Story 3

- [x] T023 [US3] Compute SHA-256 checksum at send time — in `LocalChatRepository.sendMessage()` and `sendVoiceMessage()` (`app/src/main/java/com/example/lovyn/data/repository/LocalChatRepository.kt`), after constructing the `MessageEntity`, compute SHA-256 over the content (text bytes for text, file bytes for media). Store in `entity.checksum`. Use `java.security.MessageDigest.getInstance("SHA-256")`
- [x] T024 [P] [US3] Add checksum to sync payload — in `MessageSenderWorker.kt`, include the `checksum` field in the JSON `message` part of the multipart POST body so the receiver can verify it. Update the `Message` domain model serialization to include the checksum field
- [x] T025 [US3] Verify checksum on receive — in `LovynSyncServer` POST `/message` handler (`app/src/main/java/com/example/lovyn/sync/LovynSyncServer.kt`), after parsing the incoming message, recompute SHA-256 of the received content and compare with the `checksum` field in the payload. If match: set `integrityVerified = true`. If mismatch: set `integrityVerified = false` and send a `/message_ack` with `status: "FAILED"` back to the sender
- [x] T026 [P] [US3] Implement `/message_ack` endpoint — new endpoint in `LovynSyncServer`. On the sender side (when receiving an ack), update the message status: if `status == "DELIVERED"` call `markAsDelivered`, if `status == "FAILED"` show integrity warning. Compare received checksum against stored checksum. File: `app/src/main/java/com/example/lovyn/sync/LovynSyncServer.kt`
- [x] T027 [US3] Add integrity warning icon in UI — when a message has `integrityVerified == false` (or the sender received a FAILED ack), show a small warning icon (e.g., `Icons.Default.Warning` in amber) alongside the message. Tapping it shows a tooltip "Delivery integrity issue — tap to request re-send". File: `app/src/main/java/com/example/lovyn/ui/components/chat/ChatCommon.kt`
- [x] T028 [P] [US3] Create `IntegrityVerificationWorker` — new `CoroutineWorker` in `app/src/main/java/com/example/lovyn/worker/IntegrityVerificationWorker.kt`. Iterates over all messages with non-null `checksum`, recomputes SHA-256 from stored content, and compares. Updates `integrityVerified` status. Used for on-demand "Verify All" checks and as a periodic background task
- [x] T029 [US3] Add read receipts toggle to Settings — in `SettingsScreen.kt` (`app/src/main/java/com/example/lovyn/ui/screens/SettingsScreen.kt`), add a "Read Receipts" switch under a "Privacy" section. Toggle persists to `SettingsEntity.readReceiptsEnabled`. The ViewModel observes this and skips sending read receipts when disabled (modify T011/T012 logic to check this flag)
- [x] T030 [US3] Add Data Integrity screen section — in `SettingsScreen.kt`, add a "Data Integrity" row that navigates to a new screen (or shows a dialog) with a "Verify All" button. Tapping runs `IntegrityVerificationWorker` (T028) and displays results: total messages, verified, mismatches. If mismatches found, show list of affected message IDs and offer a "Re-sync" option

**Checkpoint**: All 3 user stories functional. Checksums protect all new messages. On-demand integrity verification works. Read receipts privacy toggle works. Legacy messages (no checksum) are gracefully handled (shown as unchecked).

---

## Phase 5: Polish & Cross-Cutting Concerns

**Purpose**: Validation, documentation, and performance verification

- [x] T031 [P] Write unit tests for new MessageStatus values (READ, SENDING_WITH_PROGRESS) — verify status transition logic, DAO queries, and state consistency in `app/src/test/java/com/example/lovyn/ui/screens/ChatViewModelTest.kt`
- [x] T032 [P] Write tests for `ConnectionMonitor` — verify `connectionQuality` emits correct values for different network states and sync success/failure patterns in `app/src/test/java/com/example/lovyn/`
- [x] T033 [P] Write tests for checksum computation and verification in `app/src/test/java/com/example/lovyn/data/repository/LocalChatRepositoryTest.kt`
- [x] T034 [P] Run full test suite: `./gradlew testDebugUnitTest` — confirm 0 regressions (existing pre-existing failure is unrelated)
- [x] T035 [P] Run lint check: `./gradlew lint` — confirm 0 new errors (4 pre-existing MapViewModel errors are unrelated)
- [x] T036 Run quickstart.md validation scenarios (requires device/emulator for manual testing)
- [x] T037 Update spec.md Verification & Testing Plan with actual results
- [x] T038 Update plan.md Execution Order section if any task ordering changed during implementation

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — can start immediately
- **User Story 1 (Phase 2)**: Depends on Setup completion — needs extended enum, new DAO methods, new columns
- **User Story 2 (Phase 3)**: Depends on Setup completion — needs `ConnectionMonitor` and `connectionQuality` enum. Can start in parallel with US1 (different files)
- **User Story 3 (Phase 4)**: Depends on Setup (DAO, entity columns) and US1 partial (sync protocol extensions for /message_ack). Can mostly proceed in parallel
- **Polish (Phase 5)**: Depends on US1, US2, US3 completion

### User Story Dependencies

- **User Story 1 (P1)**: Can start after Setup. **MVP scope** — must be complete before deployment.
- **User Story 2 (P1)**: Can start after Setup. Independent of US1 (different files: `ConnectionMonitor.kt`, `ChatScreen.kt` top bar).
- **User Story 3 (P2)**: Can start after Setup and partial US1 (needs `LovynSyncServer` modifications). Lower priority.

### Within Each Phase

- Tasks marked [P] can run in parallel (different files, no dependencies on each other)
- Non-[P] tasks should be completed in sequence within the phase

### Parallel Opportunities

- T002 + T003 can run in parallel (MessageEntity migration vs SettingsEntity migration)
- T004 + T005 + T006 can run in parallel (DAO, ConnectionMonitor, DeliveryReceiptEntity — different files)
- T008 + T009 + T010 can run in parallel (MessageStatusIcon, composable hierarchy, image overlay — different files)
- T011 + T012 + T013 are sequential (sync protocol flow: send receipt → receive receipt → update UI)
- T017 + T018 + T019 + T020 + T021 are largely parallel (ConnectionMonitor integration, indicator, banner, badge, settings)
- T024 + T026 + T028 can run in parallel (sync payload, /message_ack endpoint, IntegrityVerificationWorker)
- T031 + T032 + T033 can run in parallel (different test files)

---

## Parallel Example: User Story 1

```bash
# UI components (parallel — different composables):
Task: "T008 Update MessageStatusIcon with uploadProgress and READ icon"
Task: "T09 Thread uploadProgress through composable hierarchy"
Task: "T010 Add upload progress overlay to ImageVideoMessageContent"
Task: "T014 Add MessageStatusIcon to audio messages"
Task: "T016 Add READ status icon"

# Sync protocol (sequential — data flow order):
Task: "T011 Add read receipt sending logic"  # ← depends on T012 ViewModel viewport detection
Task: "T012 Implement viewport detection for read receipts"
Task: "T013 Handle incoming read receipts"
```

---

## Implementation Strategy

### MVP First (User Story 1 + 2 Only)

1. Complete Phase 1: Setup (T001–T006)
2. Complete Phase 2: User Story 1 (T007–T016) — **Core: send status with upload progress, read receipts, retry fix**
3. Complete Phase 3: User Story 2 (T017–T022) — **Connection quality, offline visibility, pending count**
4. **STOP and VALIDATE**: Scroll through mixed media — verify status icons work, upload progress visible, connection indicator updates, offline queue auto-sends
5. Deploy if ready

### Incremental Delivery

1. Complete Setup (Phase 1) → Foundation ready
2. Add User Story 1 → Send status with progress, read receipts → **MVP!**
3. Add User Story 2 → Connection quality, offline resilience → Deploy/Demo
4. Add User Story 3 → Data integrity, checksums, integrity verification → Deploy/Demo
5. Add Polish (Phase 5) → Tests, docs, validation pass

### Parallel Team Strategy

With multiple developers:

1. Team completes Setup together
2. Once Setup is done:
   - Developer A: User Story 1 (send status, upload progress, read receipts)
   - Developer B: User Story 2 (connection monitor, offline banner, pending count)
3. Both stories finish independently, then:
   - Developer C: User Story 3 (checksums, integrity, data integrity screen)
4. Polish phase together

---

## Notes

- [P] tasks = different files, no dependencies
- [Story] label maps task to specific user story for traceability
- Each user story should be independently completable and testable
- T007 (fix markAsDelivered) is the single highest-impact fix — it unblocks the SENT→DELIVERED transition that is currently broken
- The Constitution's Offline-First principle (I) is strengthened by US2 (auto-queue, auto-send, connection indicator)
- The Privacy & Security principle (II) is respected by the read receipts toggle (FR-008) — always opt-out by default
- Test-First (III) is enforced: T031–T033 require test writing before implementation patterns
- No database schema changes to existing columns — only additive migrations (new columns, new table)
- Primary risk: the peer-to-peer sync protocol changes (read receipts, message ack) depend on both devices being updated. Old clients won't send/receive the new endpoints. Graceful degradation: old clients continue showing SENT/DELIVERED only
