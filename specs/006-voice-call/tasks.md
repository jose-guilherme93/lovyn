# Tasks: Voice Call via Tailscale

**Input**: Design documents from `specs/006-voice-call/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/signaling-protocol.md`

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Dependencies, permissions, notification channel

- [X] T001 Add `org.webrtc:google-webrtc` to `gradle/libs.versions.toml` and `app/build.gradle.kts`
- [X] T002 [P] Add `MODIFY_AUDIO_SETTINGS` and `BLUETOOTH` and `BLUETOOTH_CONNECT` permissions to `app/src/main/AndroidManifest.xml`
- [X] T003 Add "lovyn_call_channel" notification channel in `app/src/main/java/com/example/lovyn/notification/NotificationHelper.kt`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Data model, DAO, migration, signaling models — blocks ALL user stories

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [X] T004 Create `CallState` enum and `CallDirection` enum in `app/src/main/java/com/example/lovyn/data/model/CallModels.kt`
- [X] T005 [P] Create `CallLogEntity` in `app/src/main/java/com/example/lovyn/data/local/entity/CallLogEntity.kt`
- [X] T006 [P] Create `CallDao` in `app/src/main/java/com/example/lovyn/data/local/dao/CallDao.kt`
- [X] T007 [P] Create signaling data classes (`CallOffer`, `CallAnswer`, `IceCandidateMessage`, `CallHangup`) in `app/src/main/java/com/example/lovyn/data/model/CallModels.kt`
- [X] T008 Create `CallUiState` data class in `app/src/main/java/com/example/lovyn/data/model/CallModels.kt`
- [X] T009 Add MIGRATION_45_46 (create `call_log` table) in `app/src/main/java/com/example/lovyn/data/local/DatabaseProvider.kt`
- [X] T010 Add `callDao` to `AppDatabase.kt` and `RepositoryProvider.kt`; bump DB version to 46

**Checkpoint**: Foundation ready — user story implementation can now begin

---

## Phase 3: User Story 3 — Signaling & Connectivity (Priority: P1) 🎯 MVP

**Goal**: HTTP signaling protocol and WebRTC peer connection management. This is the networking prerequisite for making/receiving calls.

**Independent Test**: Two emulators on same network can exchange offer/answer/ICE and establish WebRTC PeerConnection (verified via `PeerConnection.getConnectionState()`).

### Implementation

- [X] T011 [P] [US3] Create `CallSignalingManager` — HTTP client for offer/answer/ICE/hangup via Ktor in `app/src/main/java/com/example/lovyn/network/CallSignalingManager.kt`
- [X] T012 [P] [US3] Add `/call/offer`, `/call/answer`, `/call/ice_candidate`, `/call/hangup` POST handlers in `app/src/main/java/com/example/lovyn/sync/LovynSyncServer.kt`
- [X] T013 [US3] Create `WebRTCManager` — PeerConnectionFactory, PeerConnection lifecycle, audio track, EglBase initialization in `app/src/main/java/com/example/lovyn/sync/WebRTCManager.kt`
- [X] T014 [US3] Connect signaling to WebRTC: offer triggers PeerConnection creation, answer sets remote description, ICE candidates added
- [X] T015 [US3] Handle signaling errors: invalid token (401), busy (409), timeout (408), network failure

**Checkpoint**: Signaling + WebRTC layer functional — can establish p2p connection between two devices

---

## Phase 4: User Story 1 — Initiate & Receive Voice Calls (Priority: P1) 🎯 MVP

**Goal**: From the chat screen, user can tap call button. Partner receives incoming call UI. Accepting establishes bidirectional audio.

**Independent Test**: User A taps call button → User B sees incoming call screen → User B taps accept → bidirectional audio flows → either side ends call.

### Implementation

- [X] T016 [P] [US1] Create `CallService` foreground service (`FOREGROUND_SERVICE_TYPE_MICROPHONE`) in `app/src/main/java/com/example/lovyn/sync/CallService.kt`
- [X] T017 [P] [US1] Add call button (phone icon) to ChatTopBar in `app/src/main/java/com/example/lovyn/ui/components/chat/ChatTopBar.kt` (visible only when paired)
- [X] T018 [US1] Create `CallViewModel` in `app/src/main/java/com/example/lovyn/ui/screens/CallViewModel.kt` — manages call state, delegates to CallSignalingManager + WebRTCManager
- [X] T019 [US1] Create `IncomingCallScreen` composable (accept/reject buttons, partner name) in `app/src/main/java/com/example/lovyn/ui/components/chat/IncomingCallScreen.kt`
- [X] T020 [US1] Create `ActiveCallScreen` composable (call timer, end call button) in `app/src/main/java/com/example/lovyn/ui/components/chat/ActiveCallScreen.kt`
- [X] T021 [US1] Create `CallActivity` (full-screen, singleTop, showWhenLocked, turnScreenOn) in `app/src/main/java/com/example/lovyn/ui/CallActivity.kt`
- [X] T022 [US1] Add `CallActivity` and `CallService` declarations to `app/src/main/AndroidManifest.xml`
- [X] T023 [US1] Wire call lifecycle: tap button → offer → incoming UI → accept → WebRTC connect → show ActiveCallScreen → end → cleanup
- [X] T024 [US1] Add outgoing call screen ("Calling...", cancel button) shown while waiting for partner to accept
- [X] T025 [US1] Handle call timeout (30s with 2 retries at 5s intervals): show "No answer" and log MISSED call

**Checkpoint**: Basic end-to-end call flow works — initiate, receive, connect, disconnect

---

## Phase 5: User Story 2 — In-Call Controls & Recording (Priority: P1)

**Goal**: Mute, speakerphone, automatic call recording with playback and delete.

**Independent Test**: Start call → tap mute (partner can't hear) → tap speaker (audio routes to speaker) → end call → verify recording file exists → play back → delete.

### Implementation

- [X] T026 [P] [US2] Add mute toggle button to ActiveCallScreen + CallViewModel (mute/unmute local audio track)
- [X] T027 [P] [US2] Add speakerphone toggle button to ActiveCallScreen + CallViewModel (switch between earpiece/loudspeaker)
- [X] T028 [US2] Create `CallRecorder` using `MediaRecorder(AudioSource.VOICE_COMMUNICATION)` in `app/src/main/java/com/example/lovyn/sync/CallRecorder.kt` — start on CONNECTED, stop on ENDED, output to `{externalFilesDir}/Music/calls/call_{callId}.aac`
- [X] T029 [US2] Integrate CallRecorder with CallService: start/stop on call state changes, save recordingFilePath to CallLogEntity
- [X] T030 [US2] Add recording indicator ("REC" red dot) to ActiveCallScreen composable (visible only during recording)
- [X] T031 [US2] Handle recording failures: storage full (stop + flag partial), process crash (preserve partial file + flag)

**Checkpoint**: Full in-call experience with controls and automatic recording

---

## Phase 6: User Story 4 — Call History (Priority: P2)

**Goal**: Call events logged in Room, visible in PartnerProfileScreen with playback and delete.

**Independent Test**: Make a call → open partner profile → see call entry with duration → tap to play → tap delete → entry + file removed.

### Implementation

- [X] T032 [P] [US4] Create `LocalCallRepository` in `app/src/main/java/com/example/lovyn/data/repository/LocalCallRepository.kt` — delete call (remove Room entry + delete audio file)
- [X] T033 [US4] Add call history list to PartnerProfileScreen in `app/src/main/java/com/example/lovyn/ui/screens/PartnerProfileScreen.kt` — show date, duration, direction per call
- [X] T034 [US4] Add playback UI for recorded calls (play/pause/seek) using Media3 ExoPlayer in PartnerProfileScreen
- [X] T035 [US4] Wire delete action: tap delete → confirmation dialog → remove log entry + delete audio file
- [X] T036 [US4] Add missed call notifications triggered when call is not answered (timeout or rejected)

**Checkpoint**: Call history with playback and delete is fully functional

---

## Phase 7: User Story 5 — Audio Quality & Reliability (Priority: P2)

**Goal**: Audio focus, Bluetooth SCO, proximity sensor, ICE restart, edge cases.

**Independent Test**: Call with Bluetooth headset → audio routes correctly. Incoming PSTN call → audio ducks. Screen to ear → screen turns off. Network toggle → call recovers.

### Implementation

- [X] T037 [US5] Implement audio focus handling in CallService (`AudioManager.requestAudioFocus()` with `AUDIOFOCUS_GAIN` on start, abandon on end, duck on transient loss)
- [X] T038 [US5] Implement Bluetooth SCO support in CallService (`startBluetoothSco()`/`stopBluetoothSco()`, broadcast receiver for `ACTION_SCO_AUDIO_STATE_UPDATED`)
- [X] T039 [US5] Add proximity sensor wake lock (`PROXIMITY_SCREEN_OFF_WAKE_LOCK`) during active call in CallService
- [X] T040 [US5] Handle ICE restart on network change (listen to ConnectivityManager callbacks during call, restart ICE if network lost < 15s)
- [X] T041 [US5] Handle edge cases: call during call (return busy), app killed (foreground notification persists), device rotation (configChanges in manifest)

**Checkpoint**: All edge cases handled, audio quality acceptable

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Accessibility, validation, cleanup

- [X] T042 [P] Add content descriptions to all interactive elements in IncomingCallScreen and ActiveCallScreen (accept, reject, mute, speaker, end call)
- [X] T043 [P] Add logical focus ordering to call screen composables (top to bottom reading order)
- [X] T044 Add accessibility state change announcements for call states (calling, connecting, connected, call ended)
- [ ] T045 Run validation per `specs/006-voice-call/quickstart.md` — verify all scenarios pass on two devices
- [ ] T046 Final code review: check thread safety (WebRTC on single thread), resource cleanup (PeerConnection closed, MediaRecorder released), no regressions

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — can start immediately
- **Foundational (Phase 2)**: Depends on Setup completion — BLOCKS all user stories
- **US3 — Signaling (Phase 3)**: Depends on Phase 2 — BLOCKS US1
- **US1 — Initiate/Receive (Phase 4)**: Depends on Phase 3 — BLOCKS US2, US4, US5
- **US2 — Controls & Recording (Phase 5)**: Depends on Phase 4 — can start after ActiveCallScreen exists
- **US4 — Call History (Phase 6)**: Depends on Phase 4 (CallLogEntity) and Phase 5 (recording)
- **US5 — Audio Quality (Phase 7)**: Depends on Phase 4 (basic call working)
- **Polish (Phase 8)**: Depends on all desired user stories being complete

### User Story Dependencies

- **US3 (Signaling → P1)**: No dependencies on other stories — can start after Phase 2
- **US1 (Initiate → P1)**: Depends on US3 (signaling + WebRTC must be ready)
- **US2 (Controls → P1)**: Depends on US1 (active call must exist)
- **US4 (History → P2)**: Depends on US1 + US2 (call log entries + recordings)
- **US5 (Quality → P2)**: Depends on US1 (basic audio must work)

### Parallel Opportunities

- T002, T003 (Setup): parallel
- T005, T006, T007 (Foundational models/DAO): parallel
- T011, T012 (Signaling client + server): parallel
- T016, T017 (CallService + call button): parallel
- T026, T027 (Mute + speaker toggles): parallel
- T032 (Repository): parallel with T033–T035
- T042, T043 (Accessibility): parallel

### Parallel Example: User Story 1

```bash
# Launch tasks 16 and 17 together:
Task: "Create CallService foreground service in sync/CallService.kt"
Task: "Add call button to ChatTopBar in ui/components/chat/ChatTopBar.kt"

# After above complete, launch tasks 18-22 together:
Task: "Create CallViewModel in ui/screens/CallViewModel.kt"
Task: "Create IncomingCallScreen composable"
Task: "Create ActiveCallScreen composable"
Task: "Create CallActivity in ui/CallActivity.kt"
Task: "Add Activity/Service declarations to manifest"
```

## Implementation Strategy

### MVP First (US3 + US1 Only)

1. Complete Phase 1: Setup
2. Complete Phase 2: Foundational (CRITICAL — blocks all stories)
3. Complete Phase 3: US3 (Signaling)
4. Complete Phase 4: US1 (Initiate/Receive calls)
5. **STOP and VALIDATE**: Test US1 independently — call button, incoming UI, bidirectional audio, end call
6. Demo/validate if ready

### Incremental Delivery

1. Setup + Foundational → Foundation ready
2. Add US3 (Signaling) → p2p WebRTC connection works
3. Add US1 (Initiate/Receive) → **MVP! Call button works end-to-end**
4. Add US2 (Controls + Recording) → Full call experience with recording
5. Add US4 (Call History) → Persistent history with playback
6. Add US5 (Quality) → Edge cases handled, audio polished

### Parallel Team Strategy

With multiple developers:
1. Complete Setup + Foundational together
2. Once Foundation is done:
   - Developer A: US3 (Signaling)
   - Developer B: Prepare US1 UI (CallActivity, ViewModel, composables)
3. After US3 done, both work on US1 integration
4. Continue with US2 → US4 → US5

---

## Notes

- [P] tasks = different files, no dependencies
- [Story] label maps task to specific user story
- Each user story is independently completable and testable
- Commit after each task or logical group
- Stop at any checkpoint to validate story independently
- WebRTC `PeerConnectionFactory` MUST run on single dedicated `HandlerThread`
- Call recording uses `MediaRecorder(AudioSource.VOICE_COMMUNICATION)` — verify capture quality on target devices
