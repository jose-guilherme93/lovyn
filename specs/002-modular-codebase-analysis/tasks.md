---

description: "Task list for codebase modularization"

---

# Tasks: Codebase Modularization & Analysis

**Input**: Design documents from `specs/002-modular-codebase-analysis/`

**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/

**Tests**: Test tasks are included where needed to prevent regression during
refactoring. Write tests first (they should fail), then refactor.

**Organization**: Tasks are grouped by user story to enable independent
implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

- **Android project**: `app/src/main/java/com/example/lovyn/`, tests at `app/src/test/`
- Paths shown reflect the actual Lovyn project structure

---

## Phase 1: Setup — Konsist + Architecture Test Foundation

**Purpose**: Add architectural dependency checking tooling and define the layer
constants that enforcement tests will verify.

- [X] T001 Add Konsist version to `gradle/libs.versions.toml` under versions and libraries
- [X] T002 [P] Add Konsist test dependency to `app/build.gradle.kts` (testImplementation, not ksp)
- [X] T003 Create architecture layer constants in `app/src/test/java/com/example/lovyn/ArchitectureDefinition.kt` defining all layers, allowed dependencies, and forbidden dependencies per `contracts/layer-rules.md`
- [X] T004 Create `specs/002-modular-codebase-analysis/checklists/architecture-rules.md` summarizing all L001-L030 rules from `contracts/layer-rules.md` for cross-reference

---

## Phase 2: Foundational — Infrastructure for Decoupling

**Purpose**: Create interfaces and DI wiring that US2 refactoring depends on.
MUST be complete before US2 can begin.

- [X] T005 [P] Create `IWorkerEnqueuer` interface in `data/repository/IWorkerEnqueuer.kt` with `enqueueMessageSend(message: Message)` method — will break circular dep V002
- [X] T006 [P] Create `IWidgetUpdater` interface in `data/repository/IWidgetUpdater.kt` with `updateAllWidgets()` method — will break circular deps V003, V004
- [X] T007 [P] Create `ILogRepository` interface in `data/repository/ILogRepository.kt` with log read/write methods — will migrate Logger data access out of util
- [X] T008 [P] Create `IGeocodeCacheRepository` interface in `data/repository/IGeocodeCacheRepository.kt` with cache read/write methods — will migrate GeocoderUtils data access out of util
- [X] T009 [P] Create `LogRepositoryImpl` in `data/repository/LogRepositoryImpl.kt` implementing `ILogRepository` with actual `AppLogDao` access
- [X] T010 [P] Create `GeocodeCacheRepositoryImpl` in `data/repository/GeocodeCacheRepositoryImpl.kt` implementing `IGeocodeCacheRepository` with actual `GeocodeCacheDao` access
- [X] T011 Create `AppModule.kt` in `di/AppModule.kt` with Hilt/Dagger `@Module` that provides `DatabaseProvider`, `ILogRepository`, `IGeocodeCacheRepository`, `IWorkerEnqueuer`, and `IWidgetUpdater`
- [X] T012 Create `WorkerEnqueuerImpl` class in `worker/WorkerEnqueuerImpl.kt` implementing `IWorkerEnqueuer` — actual WorkManager enqueue logic
- [X] T013 Create `WidgetUpdaterImpl` class in `widget/WidgetUpdaterImpl.kt` implementing `IWidgetUpdater` — actual Glance widget update logic
- [X] T014 [P] Write unit tests for `WorkerEnqueuerImpl` in `app/src/test/java/com/example/lovyn/worker/WorkerEnqueuerImplTest.kt`
- [X] T015 [P] Write unit tests for `WidgetUpdaterImpl` in `app/src/test/java/com/example/lovyn/widget/WidgetUpdaterImplTest.kt`

---

## Phase 3: User Story 1 — Codebase Architecture Audit (Priority: P1) 🎯 MVP

**Goal**: Validate the audit findings in `research.md` against the actual
codebase and produce machine-readable violation evidence. All tasks in this
phase must produce explicit pass/fail output.

**Independent Test**: Run `grep` commands from `quickstart.md` — zero direct
ViewModel-to-DAO imports, zero circular deps. This is the MVP deliverable.

### Implementation for User Story 1

- [X] T016 [P] [US1] Create `AuditReport.kt` in `specs/002-modular-codebase-analysis/contracts/AuditReport.kt` documenting final violation register as a Kotlin source enum/constants (not for compilation — documentation reference)
- [X] T017 [US1] Add Konsist architecture test `ArchitectureLayerTest.kt` in `app/src/test/java/com/example/lovyn/ArchitectureLayerTest.kt` that enforces layer rules L001-L030 — make tests fail on first run (expected: 19+ violations detected)
- [X] T018 [P] [US1] Write unit tests for `ILogRepository` in `app/src/test/java/com/example/lovyn/data/repository/LogRepositoryImplTest.kt`
- [X] T019 [P] [US1] Write unit tests for `IGeocodeCacheRepository` in `app/src/test/java/com/example/lovyn/data/repository/GeocodeCacheRepositoryImplTest.kt`

**Checkpoint**: Architecture tests identify all 10 violations (V001-V010) from
research.md. All foundational tests pass.

---

## Phase 4: User Story 2 — Structural Modularization Plan (Priority: P2)

**Goal**: Implement the actual refactoring — eliminate layer violations, break
circular dependencies, clean utility layer, and fix data-loss risk. Each task
must keep existing tests green.

**Independent Test**: After each task, run `./gradlew testDebugUnitTest` and
`./gradlew assembleDebug`. All violations from the audit must either be
resolved or have an explicit exception.

### Implementation for User Story 2

#### Sub-phase 4a — Break circular dependencies (V002, V003, V004)

- [X] T020 [US2] Refactor `LocalChatRepository.kt` in `data/repository/LocalChatRepository.kt` to inject `IWorkerEnqueuer` instead of directly importing `androidx.work.*` and `MessageSenderWorker` — remove WorkManager imports
- [X] T021 [US2] Refactor `LocalUserRepository.kt` in `data/repository/LocalUserRepository.kt` to inject `IWidgetUpdater` instead of directly importing `LovynWidget` — remove Glance/widget imports
- [X] T022 [US2] Refactor `LovynSyncServer.kt` in `sync/LovynSyncServer.kt` to inject `IWidgetUpdater` instead of directly importing `LovynWidget` — remove widget import

#### Sub-phase 4b — Fix ViewModel layer violations (V001)

- [X] T023 [US2] Refactor `MapViewModel.kt` in `ui/screens/MapViewModel.kt` to use `RepositoryProvider` or injected repositories instead of `DatabaseProvider.getDatabase()`
- [X] T024 [US2] Refactor `ChatViewModel.kt` in `ui/screens/ChatViewModel.kt` to use `IChatRepository` and injected repositories instead of direct DAO access
- [X] T025 [P] [US2] Refactor `HomeViewModel.kt` in `ui/screens/HomeViewModel.kt` to use repository instead of direct `settingsDao` and `feedPostDao` access
- [X] T026 [P] [US2] Refactor `FeedViewModel.kt` in `ui/screens/FeedViewModel.kt` to use repository instead of direct DAO access
- [X] T027 [P] [US2] Refactor `CalendarViewModel.kt` in `ui/screens/CalendarViewModel.kt` to use `ICalendarRepository` and `ISettingsRepository` instead of direct DAO access
- [X] T028 [P] [US2] Refactor `PartnerProfileViewModel.kt` in `ui/screens/PartnerProfileViewModel.kt` to use repositories instead of direct DAO access
- [X] T029 [P] [US2] Refactor `ChatSettingsViewModel.kt` in `ui/viewmodel/ChatSettingsViewModel.kt` to use repository instead of direct `chatSettingsDao()` access
- [X] T030 [P] [US2] Refactor `ProfileScreen.kt` (inner ViewModel) in `ui/screens/ProfileScreen.kt` to use repository instead of direct DAO access
- [X] T031 [P] [US2] Refactor `StorageManagementScreen.kt` (inner ViewModel) in `ui/screens/StorageManagementScreen.kt` to use repository instead of direct DAO access
- [X] T032 [P] [US2] Refactor `DetailedLogsScreen.kt` (inner ViewModel) in `ui/screens/DetailedLogsScreen.kt` to use `ILogRepository` instead of direct DAO access
- [X] T033 [P] [US2] Refactor `LogsScreen.kt` (inner ViewModel) in `ui/screens/LogsScreen.kt` to use `ILogRepository` instead of direct DAO access
- [X] T034 [P] [US2] Refactor `ShareActivity.kt` in `ui/ShareActivity.kt` to use repository instead of direct DAO access
- [X] T035 [P] [US2] Refactor `SettingsScreen.kt` (inner ViewModel) in `ui/screens/SettingsScreen.kt` to use repository instead of direct DAO access
- [X] T036 [P] [US2] Refactor `CameraViewModel.kt` in `ui/viewmodel/CameraViewModel.kt` to use repository instead of direct DAO access

#### Sub-phase 4c — Clean utility layer data access (V006)

- [X] T037 [US2] Refactor `Logger.kt` in `util/Logger.kt` to remove all `AppLogDao` / `DatabaseProvider` imports — replace with injected `ILogRepository` for persistence, keep pure formatting/logic methods in util, move DB persistence to `LogRepositoryImpl` (already created in T009)
- [X] T038 [US2] Refactor `GeocoderUtils.kt` in `util/GeocoderUtils.kt` to remove `DatabaseProvider` and `GeocodeCacheDao` imports — replace with injected `IGeocodeCacheRepository`, move DB persistence to `GeocodeCacheRepositoryImpl` (already created in T010)
- [X] T039 [US2] Refactor `BackupManager.kt` in `util/BackupManager.kt` to remove `DatabaseProvider` import — inject needed data sources via constructor

#### Sub-phase 4d — Fix data-loss risk (V005)

- [X] T040 [US2] Replace `fallbackToDestructiveMigration()` in `data/local/DatabaseProvider.kt` with proper `Room.databaseBuilder().addMigrations()` calls — create at minimum one no-op migration from version 1→2 with `.addMigrations(MIGRATION_1_2)`, or if schema is at version 1, add a proper migration that preserves all tables

#### Sub-phase 4e — Migration read: update RepositoryProvider

- [X] T041 [US2] Update `RepositoryProvider.kt` in `data/repository/RepositoryProvider.kt` to expose new `ILogRepository`, `IGeocodeCacheRepository`, `IWorkerEnqueuer`, `IWidgetUpdater` instances — ensure backward compatibility with existing consumers

#### Sub-phase 4f — Write repository tests (address V007 partially)

- [X] T042 [P] [US2] Write unit tests for `ILogRepository` + `LogRepositoryImpl` in `app/src/test/java/com/example/lovyn/data/repository/LogRepositoryImplTest.kt`
- [X] T043 [P] [US2] Write unit tests for `IGeocodeCacheRepository` + `GeocodeCacheRepositoryImpl` in `app/src/test/java/com/example/lovyn/data/repository/GeocodeCacheRepositoryImplTest.kt`
- [X] T044 [P] [US2] Write unit tests for refactored `LocalChatRepository` in `app/src/test/java/com/example/lovyn/data/repository/LocalChatRepositoryTest.kt`
- [X] T045 [P] [US2] Write unit tests for refactored `LocalUserRepository` in `app/src/test/java/com/example/lovyn/data/repository/LocalUserRepositoryTest.kt`

**Checkpoint**: `./gradlew testDebugUnitTest` passes. `./gradlew assembleDebug`
passes. Grep from `quickstart.md` shows zero direct DAO/entity imports in
ViewModel layer. Circular deps grep output is empty.

---

## Phase 5: User Story 3 — Enforcement & Developer Experience (Priority: P3)

**Goal**: Prevent architectural drift and reduce onboarding time for new
developers.

**Independent Test**: Running `./gradlew testDebugUnitTest` includes
architecture tests that fail if any of rules L001-L030 are violated by new
code. New developers can read `specs/coding_standards.md` and understand the
layer structure in under 30 minutes.

### Implementation for User Story 3

- [X] T046 [US3] Update `ArchitectureLayerTest.kt` failure thresholds to expect zero violations (after US2 refactoring is complete) — verify all L001-L030 rules pass
- [X] T047 [US3] Verify that `ArchitectureLayerTest.kt` is part of the default test suite (`./gradlew testDebugUnitTest` includes it) — add to test configuration if needed
- [X] T048 [P] [US3] Finalize `specs/coding_standards.md` — remove "Under Development" header, add explicit layer rules L001-L030 from `contracts/layer-rules.md`, add cross-reference to `ArchitectureLayerTest.kt`
- [X] T049 [P] [US3] Finalize `specs/database_policy.md` — remove "Under Development" header, document the migration strategy replacing `fallbackToDestructiveMigration()`, add schema version history
- [X] T050 [P] [US3] Finalize `specs/testing_policy.md` — remove "Under Development" header, update coverage requirements to mandate repository tests for all data access patterns, add architecture test requirement
- [X] T051 [US3] Update `specs/architecture_map.md` to reflect new repository interfaces, new DI module, and updated package dependencies
- [X] T052 [US3] Update `.github/copilot-instructions.md` with concrete layer rules (brief summary + pointer to `specs/coding_standards.md`)
- [X] T053 [P] [US3] Write a `docs/architecture-quickstart.md` onboarding doc (5-minute read) explaining layer structure, dependency direction, and how to run architecture tests
- [X] T054 [P] [US3] Write integration test for `LovynSyncServer` + widget interaction in `app/src/test/java/com/example/lovyn/sync/LovynSyncServerTest.kt` using `IWidgetUpdater` mock

**Checkpoint**: All architecture tests pass. All three policy docs finalized.
CI pipeline (or test suite) rejects new layer violations.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Final verification, documentation linkage, and robustness.

- [X] T055 [P] Run full `./gradlew testDebugUnitTest` — all existing + new tests must pass
- [X] T056 [P] Run `./gradlew assembleDebug` — build must succeed
- [X] T057 [P] Update `specs/002-modular-codebase-analysis/quickstart.md` with final expected output (zero violations, all tests passing)
- [X] T058 [P] Run grep-based architecture validation from `quickstart.md` — confirm zero direct DAO/entity imports in ViewModel layer, zero circular dependencies, zero util-to-data imports
- [X] T059 [P] Update `specs/002-modular-codebase-analysis/checklists/requirements.md` to mark all completed items
- [X] T060 Run final review: verify no `TODO`s or `FIXME`s related to modularization remain unresolved

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — can start immediately
- **Foundational (Phase 2)**: Depends on Setup completion — BLOCKS US1 and US2
- **US1 (Phase 3)**: Depends on Foundational completion — MUST be complete before US2
- **US2 (Phase 4)**: Depends on Foundational + US1 completion (interfaces ready, audit validated)
- **US3 (Phase 5)**: Depends on US2 completion (no violations left to detect)
- **Polish (Phase 6)**: Depends on all other phases

### User Story Dependencies

- **US1 (P1)**: Depends on Setup + Foundational — can start after both complete
- **US2 (P2)**: Depends on US1 being complete (all repository interfaces created and tested)
- **US3 (P3)**: Depends on US2 being complete (codebase must be clean before enforcement)

### Within Each User Story

- Tests MUST be written and FAIL before implementation
- Repository interfaces before their implementations
- ViewModel refactoring depends on repository interfaces being ready
- Circular dependency fixes depend on new interfaces (IWorkerEnqueuer, IWidgetUpdater) being created
- Migration plan verification at end of each sub-phase

### Parallel Opportunities

- All [P] tasks in Setup phase can run in parallel
- Tasks T005-T010 (interface creation) can all run in parallel
- T011-T013 (DI wiring) must run after T005-T010
- Tasks T023-T036 (ViewModel refactoring) — independent files, can be parallelized across developers
- Tasks T042-T045 (test writing) can run in parallel with refactoring tasks
- All [P] tasks in US3 phase can run in parallel
- T055-T060 (Polish) — all independent

---

## Parallel Example: User Story 1

```bash
# Launch all US1 tasks together:
Task: "Create AuditReport.kt violation register"
Task: "Create ArchitectureLayerTest.kt"
Task: "Write LogRepository unit tests"
Task: "Write GeocodeCacheRepository unit tests"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup
2. Complete Phase 2: Foundational
3. Complete Phase 3: User Story 1
4. **STOP and VALIDATE**: Architecture tests identify all violations
5. MVP delivered — violation register is complete and reproducible

### Incremental Delivery

1. Complete Setup + Foundational → architecture tooling installed
2. Add US1 → audit validated with automated tests (MVP!)
3. Add US2 sub-phase 4a (circular deps) → core coupling resolved
4. Add US2 sub-phase 4b (ViewModel fix) → worst violations eliminated
5. Add US2 sub-phase 4c-4f → full cleanup
6. Add US3 → enforcement + docs finalized
7. Polish → final verification

### Parallel Team Strategy

With multiple developers:

1. One developer: Setup + Foundational (Phases 1-2)
2. Once Foundational done:
   - Developer A: US1 (Phase 3)
   - Developer B: US2 sub-phase 4a (circular deps)
3. After US1:
   - Developer A: US2 sub-phase 4b (ViewModel refactoring)
   - Developer B: US2 sub-phase 4c-4d (util cleanup + migration fix)
4. After US2:
   - Developer A: US3 enforcement
   - Developer B: US3 docs + tests

## Notes

- [P] tasks = different files, no dependencies
- [Story] label maps task to specific user story for traceability
- US1 tasks produce the audit — this is the MVP
- US2 is the largest phase — split it into sub-phases for incremental delivery
- Sub-phase 4b (ViewModel refactoring) has 14 files but they are all independent
- All greps from `quickstart.md` must return zero results after US2 completion
- Commit after each logical group (phase or sub-phase)
- Stop at any checkpoint to validate independently
