---

description: "Task list for Map Location Optimization feature"

---

# Tasks: Map Location Optimization

**Input**: Design documents from `specs/001-map-location-optimization/`

**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/

**Tests**: Test tasks are REQUIRED per Constitution Principle III (Test-First). All tests MUST be written and verified to fail before implementation.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

- **Android project**: `app/src/main/java/com/example/lovyn/` for source,
  `app/src/test/java/com/example/lovyn/` for unit tests
- Paths shown are relative to repository root

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Data model changes required by all user stories

- [X] T001 [P] Add trackingMode field to SettingsEntity in app/src/main/java/com/example/lovyn/data/local/entity/SettingsEntity.kt
- [X] T002 [P] Add movementState and batchVersion fields to UserStatus in app/src/main/java/com/example/lovyn/data/model/UserStatus.kt
- [X] T003 Add database migration (1→2) for trackingMode column in app/src/main/java/com/example/lovyn/data/local/AppDatabase.kt

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core infrastructure that MUST be complete before ANY user story can be implemented

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [X] T004 Create MovementState enum with STATIONARY, WALKING, DRIVING, BACKGROUND_STATIONARY values in app/src/main/java/com/example/lovyn/data/model/UserStatus.kt
- [X] T005 Create LocationSyncWorker for batched sync in app/src/main/java/com/example/lovyn/worker/LocationSyncWorker.kt

**Checkpoint**: Foundation ready — user story implementation can now begin in parallel

---

## Phase 3: User Story 1 - Adaptive Location Polling (Priority: P1) 🎯 MVP

**Goal**: The app intelligently adjusts GPS polling interval based on movement state to save battery

**Independent Test**: Observe location update frequency changes when switching between
stationary, walking, and driving states. Verify battery consumption difference over a
controlled period.

### Tests for User Story 1 (REQUIRED — Test-First)

> **NOTE: Write these tests FIRST, ensure they FAIL before implementation**

- [X] T006 [P] [US1] Unit test for movement state detection (stationary/walking/driving) in app/src/test/java/com/example/lovyn/LocationUtilsTest.kt
- [X] T007 [P] [US1] Unit test for adaptive polling interval computation based on movement state in app/src/test/java/com/example/lovyn/ui/screens/MapViewModelTest.kt

### Implementation for User Story 1

- [X] T008 [P] [US1] Add movement detection helpers (GPS displacement heuristics) to LocationUtils in app/src/main/java/com/example/lovyn/util/LocationUtils.kt
- [X] T009 [P] [US1] Integrate ActivityRecognition API for passive movement detection in MapViewModel in app/src/main/java/com/example/lovyn/ui/screens/MapViewModel.kt
- [X] T010 [US1] Implement adaptive polling logic in MapViewModel.startLocationUpdates() in app/src/main/java/com/example/lovyn/ui/screens/MapViewModel.kt (depends on T008, T009)
- [X] T011 [US1] Add movement state transition logging (FR-011) to MapViewModel in app/src/main/java/com/example/lovyn/ui/screens/MapViewModel.kt
- [X] T012 [US1] Update FakePlaceDao/FakeSettingsDao in app/src/test/java/com/example/lovyn/ui/screens/fakes/ to support new fields

**Checkpoint**: At this point, User Story 1 should be fully functional and testable independently

---

## Phase 4: User Story 2 - Efficient Map Rendering (Priority: P2)

**Goal**: Map marker position updates smoothly without jank, stale partner location shown clearly

**Independent Test**: Measure UI frame rate during partner location updates at fastest polling
rate. Verify stale marker appearance after 30 min without updates.

### Tests for User Story 2 (REQUIRED — Test-First)

- [X] T013 [P] [US2] Unit test for marker animation utility (interpolated GeoPoint transition) in app/src/test/java/com/example/lovyn/ui/screens/MapViewModelTest.kt
- [X] T014 [P] [US2] Unit test for stale marker visual indicator logic in app/src/test/java/com/example/lovyn/ui/screens/MapViewModelTest.kt

### Implementation for User Story 2

- [X] T015 [P] [US2] Create marker animation utility (ValueAnimator for GeoPoint interpolation) in app/src/main/java/com/example/lovyn/util/MapUtils.kt
- [X] T016 [US2] Implement animated marker transition and stale partner visual indicator in MapScreen in app/src/main/java/com/example/lovyn/ui/screens/MapScreen.kt (depends on T015)

**Checkpoint**: At this point, User Stories 1 AND 2 should both work independently

---

## Phase 5: User Story 3 - Batched Network Sync (Priority: P2)

**Goal**: Location syncs are batched to reduce network calls; offline locations are queued and flushed

**Independent Test**: Count network requests to partner sync endpoint over a fixed period.
Verify queue flushes when connectivity is restored after offline period.

### Tests for User Story 3 (REQUIRED — Test-First)

- [X] T017 [P] [US3] Unit test for batch coalescing logic (max 50 snapshots, 30s flush timer) in app/src/test/java/com/example/lovyn/ui/screens/MapViewModelTest.kt
- [X] T018 [P] [US3] Integration test for batch sync endpoint (/sync/location_batch) in app/src/test/java/com/example/lovyn/ui/screens/MapViewModelTest.kt
- [X] T019 [P] [US3] Unit test for version negotiation (batch_version detection) in app/src/test/java/com/example/lovyn/ui/screens/MapViewModelTest.kt

### Implementation for User Story 3

- [X] T020 [P] [US3] Add batch sync endpoint (/sync/location_batch) and version negotiation to LovynSyncServer in app/src/main/java/com/example/lovyn/sync/LovynSyncServer.kt
- [X] T021 [P] [US3] Add partner version detection (read batch_version from /partner_info) to userRepository in app/src/main/java/com/example/lovyn/data/repository/RepositoryProvider.kt
- [X] T022 [US3] Implement offline queue and batch flush logic in MapViewModel in app/src/main/java/com/example/lovyn/ui/screens/MapViewModel.kt (depends on T020, T021)
- [X] T023 [US3] Add sync status display (last updated, next update) to partner details sheet in MapScreen in app/src/main/java/com/example/lovyn/ui/screens/MapScreen.kt

**Checkpoint**: All user stories should now be independently functional

---

## Phase 6: User Story 4 - Battery Saver Settings (Priority: P3)

**Goal**: User can choose between Maximum Battery, Balanced, and Maximum Accuracy tracking modes

**Independent Test**: Change tracking mode and verify polling behavior matches the selected mode.
Verify automatic switch when battery drops below 15%.

### Tests for User Story 4 (REQUIRED — Test-First)

- [X] T024 [P] [US4] Unit test for tracking mode switching and polling interval mapping in app/src/test/java/com/example/lovyn/ui/screens/MapViewModelTest.kt
- [X] T025 [P] [US4] Unit test for low battery auto-switch (FR-009) in app/src/test/java/com/example/lovyn/ui/screens/MapViewModelTest.kt

### Implementation for User Story 4

- [X] T026 [P] [US4] Add tracking mode setting UI (radio buttons: Maximum Battery, Balanced, Maximum Accuracy) to SettingsScreen in app/src/main/java/com/example/lovyn/ui/screens/SettingsScreen.kt
- [X] T027 [US4] Implement low battery detection and automatic mode switch with notification in MapViewModel in app/src/main/java/com/example/lovyn/ui/screens/MapViewModel.kt (depends on T026)

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Improvements that affect multiple user stories

- [X] T028 [P] Update outdated tests in LocationUtilsTest.kt for new movement detection helpers
- [X] T029 Run quickstart.md validation scenarios for all 6 scenarios
- [X] T030 [P] Final documentation updates to reflect new behavior

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — can start immediately
- **Foundational (Phase 2)**: Depends on Setup completion — BLOCKS all user stories
- **User Stories (Phase 3–6)**: All depend on Foundational phase completion
  - User stories can then proceed in parallel (if staffed)
  - Or sequentially in priority order (P1 → P2 → P3)
- **Polish (Phase 7)**: Depends on all desired user stories being complete

### User Story Dependencies

- **User Story 1 (P1)**: Can start after Foundational — No dependencies on other stories. **MVP scope**
- **User Story 2 (P2)**: Can start after Foundational — independent of US1 (different files: MapScreen vs MapViewModel)
- **User Story 3 (P2)**: Can start after Foundational — independent of US1/US2 (sync layer vs UI layer)
- **User Story 4 (P3)**: Can start after Foundational — depends on US1 for adaptive polling infrastructure

### Within Each User Story

- Tests MUST be written and FAIL before implementation
- Models/enums before services
- Services before UI integration
- Story complete before moving to next priority

### Parallel Opportunities

- T001 + T002 can run in parallel
- T006 + T007 can run in parallel (different test files)
- T008 + T009 can run in parallel (LocationUtils vs MapViewModel)
- All user stories can be implemented in parallel once Foundational is complete
- T013 + T014 can run in parallel
- T017 + T018 + T019 can run in parallel
- T020 + T021 can run in parallel
- T024 + T025 can run in parallel

---

## Parallel Example: User Story 1

```bash
# Launch all tests for User Story 1 together:
Task: "T006 [P] [US1] Unit test for movement state detection in LocationUtilsTest.kt"
Task: "T007 [P] [US1] Unit test for adaptive polling in MapViewModelTest.kt"

# Launch all models for User Story 1 together:
Task: "T008 [P] [US1] Add movement detection helpers to LocationUtils.kt"
Task: "T009 [P] [US1] Integrate ActivityRecognition API in MapViewModel.kt"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup
2. Complete Phase 2: Foundational
3. Complete Phase 3: User Story 1 (Adaptive Polling)
4. **STOP and VALIDATE**: Test adaptive polling independently
5. Deploy/demo if ready — 40% battery saving delivered

### Incremental Delivery

1. Complete Setup + Foundational → Foundation ready
2. Add User Story 1 (P1) → Adaptive polling working → **MVP!**
3. Add User Story 2 (P2) → Smooth animations + stale indicator
4. Add User Story 3 (P2) → Batched sync + offline queue
5. Add User Story 4 (P3) → User-configurable tracking modes
6. Each story adds value without breaking previous stories

### Parallel Team Strategy

With multiple developers:

1. Team completes Setup + Foundational together
2. Once Foundational is done:
   - Developer A: User Story 1 (Adaptive Polling)
   - Developer B: User Story 2 (Efficient Rendering)
   - Developer C: User Story 3 (Batched Sync)
3. Developer A or D picks up User Story 4 last (depends on US1)
4. Stories integrate and are testable independently

---

## Notes

- [P] tasks = different files, no dependencies
- [Story] label maps task to specific user story for traceability
- Each user story should be independently completable and testable
- Verify tests fail before implementing (Test-First)
- Commit after each task or logical group
- Stop at any checkpoint to validate story independently
- Avoid: vague tasks, same file conflicts, cross-story dependencies that break independence
- Database migration version: 1 → 2 (add trackingMode column)
- Protocol version detection via /partner_info response field batch_version
