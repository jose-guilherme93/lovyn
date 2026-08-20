# Tasks: Debug Mode

**Input**: Design documents from `/specs/007-debug-mode/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/

**Tests**: Included (Constitution III: Test-First is NON-NEGOTIABLE)

**Organization**: Tasks grouped by user story for independent implementation and testing.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: User story label (US1, US2, US3)
- Include exact file paths in descriptions

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Project initialization — no new files beyond existing structure

- [x] T001 Verify branch is `007-debug-mode` and all spec/plan/research/data-model/contracts artifacts are in place

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core toggle infrastructure that MUST be complete before ANY user story

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

### Tests for Foundational

- [x] T002 [P] [US1] Write unit test for DebugModeProvider.isDebugMode / setDebugMode in app/src/test/java/com/example/lovyn/util/DebugModeProviderTest.kt
- [x] T003 [P] [US2] Write unit test for DebugSignalingManager (all 4 methods return true) in app/src/test/java/com/example/lovyn/sync/DebugSignalingManagerTest.kt
- [x] T004 [P] [US3] Write unit test for MockDataProvider.populateMockData / clearMockData in app/src/test/java/com/example/lovyn/data/repository/MockDataProviderTest.kt

### Implementation for Foundational

- [x] T005 [P] Create DebugModeProvider (SharedPreferences toggle) in app/src/main/java/com/example/lovyn/util/DebugModeProvider.kt
- [x] T006 [P] Create DebugSignalingManager (loopback responder) in app/src/main/java/com/example/lovyn/sync/DebugSignalingManager.kt
- [x] T007 [P] Create MockDataProvider (Room data injector/cleaner) in app/src/main/java/com/example/lovyn/data/repository/MockDataProvider.kt

**Checkpoint**: Foundation ready — toggle, signaling mock, and data provider all exist with passing tests.

---

## Phase 3: User Story 1 — Ativar modo debug e ver parceiro simulado (Priority: P1) 🎯 MVP

**Goal**: Desenvolvedor ativa o Modo Debug nas Configurações e vê parceiro simulado em todas as telas

**Independent Test**: Ativar Modo Debug → banner aparece → parceiro "Debug Partner" visível → desativar → tudo limpo

### Tests for US1

- [x] T008 [P] [US1] Write unit test for DebugBanner composable renders when enabled in app/src/test/java/com/example/lovyn/ui/components/DebugBannerTest.kt
- [x] T009 [US1] Write unit test for SettingsViewModel debug toggle in app/src/test/java/com/example/lovyn/ui/screens/SettingsViewModelTest.kt

### Implementation for US1

- [x] T010 [P] [US1] Create DebugBanner composable in app/src/main/java/com/example/lovyn/ui/components/DebugBanner.kt
- [x] T011 [US1] Add "Modo Debug" switch to SettingsScreen in app/src/main/java/com/example/lovyn/ui/screens/SettingsScreen.kt
- [x] T012 [US1] Wire SettingsScreen toggle to DebugModeProvider.setDebugMode and populate/clear MockDataProvider
- [x] T013 [P] [US1] Add DebugBanner to HomeScreen in app/src/main/java/com/example/lovyn/ui/screens/HomeScreen.kt
- [x] T014 [P] [US1] Add DebugBanner to ChatScreen in app/src/main/java/com/example/lovyn/ui/screens/ChatScreen.kt
- [x] T015 [P] [US1] Add DebugBanner to PartnerProfileScreen in app/src/main/java/com/example/lovyn/ui/screens/PartnerProfileScreen.kt
- [x] T016 [US1] Add debug badge to partner name in ChatTopBar in app/src/main/java/com/example/lovyn/ui/components/chat/ChatTopBar.kt
- [x] T017 [US1] Update RepositoryProvider to return DebugSignalingManager when debug mode is active in app/src/main/java/com/example/lovyn/data/repository/RepositoryProvider.kt

**Checkpoint**: US1 complete — toggle funciona, banner visível, parceiro debug aparece. ✅ MVP

---

## Phase 4: User Story 2 — Simular chamada de voz completa (Priority: P2)

**Goal**: Desenvolvedor faz chamada simulada e percorre todos os estados sem crash

**Independent Test**: Ativar Modo Debug → iniciar chamada → CONNECTING → CONNECTED → timer → mute/speaker → encerrar → registro no histórico

### Tests for US2

- [x] T018 [P] [US2] Write unit test for CallService debug mode state transitions in app/src/test/java/com/example/lovyn/sync/CallServiceDebugTest.kt

### Implementation for US2

- [x] T019 [US2] Modify RepositoryProvider.getCallSignalingManager to return DebugSignalingManager when debug mode active in app/src/main/java/com/example/lovyn/data/repository/RepositoryProvider.kt
- [x] T020 [US2] Modify CallService.startOutgoingCall to use debug loopback flow when debug mode active in app/src/main/java/com/example/lovyn/sync/CallService.kt
- [x] T021 [US2] Add simulated call state machine (CONNECTING → CONNECTED → ENDED) in DebugSignalingManager in app/src/main/java/com/example/lovyn/sync/DebugSignalingManager.kt
- [x] T022 [US2] Ensure call timer, mute, speaker, recording work during simulated call in app/src/main/java/com/example/lovyn/sync/CallService.kt
- [x] T023 [US2] Ensure call log is saved to Room after simulated call ends
- [x] T024 [US2] Ensure recording path is saved (even if empty/simulated) in call_log

**Checkpoint**: US2 complete — chamada simulada funciona do início ao fim com todos os estados.

---

## Phase 5: User Story 3 — Dados mockados para testes de UI (Priority: P3)

**Goal**: PartnerProfileScreen, FeedScreen, ChatScreen exibem dados mockados realistas

**Independent Test**: Ativar Modo Debug → PartnerProfileScreen mostra histórico + fotos + posts mockados

### Tests for US3

- [x] T025 [P] [US3] Write unit test for MockDataProvider data injection in app/src/test/java/com/example/lovyn/data/repository/MockDataProviderTest.kt

### Implementation for US3

- [x] T026 [US3] Implement MockDataProvider.populateMockData: insert messages, call_log, feed_posts in app/src/main/java/com/example/lovyn/data/repository/MockDataProvider.kt
- [x] T027 [US3] Implement MockDataProvider.clearMockData: delete all records in app/src/main/java/com/example/lovyn/data/repository/MockDataProvider.kt
- [x] T028 [US3] Call MockDataProvider.populateMockData on debug mode activation in SettingsScreen ViewModel
- [x] T029 [US3] Call MockDataProvider.clearMockData on debug mode deactivation in SettingsScreen ViewModel
- [x] T030 [US3] Ensure isLoadingMore / hasMore in ChatViewModel handles debug messages correctly in app/src/main/java/com/example/lovyn/ui/screens/ChatViewModel.kt

**Checkpoint**: US3 complete — dados mockados populados e limpos corretamente.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Melhorias finais e validação

- [ ] T031 [P] Run quickstart.md validation scenarios end-to-end (requires device/emulator — manual)
- [-] T032 [P] Verify all tests pass: ./gradlew testDebugUnitTest (34/34 debug tests pass; full suite hangs on pre-existing Room DAO tests)
- [x] T033 [P] Clean up any debug-specific logging or temporary code (no temp Logs found in debug mode code)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies
- **Foundational (Phase 2)**: BLOCKS all user stories — DebugModeProvider, DebugSignalingManager, MockDataProvider must exist
- **US1 (Phase 3)**: Depends on Phase 2 — toggle + banner + settings
- **US2 (Phase 4)**: Depends on Phase 2 + can use US1 infrastructure — call simulation
- **US3 (Phase 5)**: Depends on Phase 2 + can use US1 infrastructure — mock data injection
- **Polish (Phase 6)**: After all stories are implemented

### User Story Dependencies

- **US1 (P1)**: Independent — pode começar logo após Foundational
- **US2 (P2)**: Independent — usa DebugSignalingManager (Foundational) + modificações no CallService
- **US3 (P3)**: Independent — usa MockDataProvider (Foundational) + dados mockados no Room

### Parallel Opportunities

- T002, T003, T004 (tests) podem rodar em paralelo
- T005, T006, T007 (foundational implementations) podem rodar em paralelo
- T010, T013, T014, T015 (UI components) podem rodar em paralelo
- US1, US2, US3 podem ser implementados em paralelo após Foundational

### Parallel Example: User Story 1

```bash
# Launch all test tasks for US1 together:
Task: "Write unit test for DebugBanner composable in DebugBannerTest.kt"
Task: "Write integration test for SettingsScreen toggle in SettingsScreenTest.kt"

# Launch all UI tasks for US1 together:
Task: "Create DebugBanner composable in DebugBanner.kt"
Task: "Add DebugBanner to HomeScreen.kt"
Task: "Add DebugBanner to ChatScreen.kt"
Task: "Add DebugBanner to PartnerProfileScreen.kt"
```

### Parallel Example: User Story 2

```bash
# Launch all US2 tasks together:
Task: "Modify RepositoryProvider for debug signaling"
Task: "Add simulated call state machine in DebugSignalingManager"
Task: "Ensure call timer, mute, speaker work during simulated call"
```

### Parallel Example: User Story 3

```bash
# Launch all US3 tasks together:
Task: "Implement populateMockData in MockDataProvider"
Task: "Implement clearMockData in MockDataProvider"
Task: "Wire populate/clear to debug mode toggle"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 2: Foundational (3 files, 3 tests)
2. Complete Phase 3: User Story 1 (banner, switch, settings, banners)
3. **STOP and VALIDATE**: Ativar debug → banner aparece → parceiro visível → desativar → limpo
4. Deploy/demo para testar fluxo de pareamento simulado

### Incremental Delivery

1. Phase 1 + 2 → Foundation ready (toggle + signaling + data provider)
2. Add US1 → Toggle e parceiro debug → **MVP!**
3. Add US2 → Chamada simulada funcional
4. Add US3 → Dados mockados para UI completa
5. Cada história adiciona valor sem quebrar as anteriores

### Parallel Team Strategy

With multiple developers:

1. Developer A: T005 (DebugModeProvider) + T006 (DebugSignalingManager) → T010, T013, T014, T015 (UI banners)
2. Developer B: T007 (MockDataProvider) → T026-T029 (mock data wiring)
3. Developer C: T019-T024 (call simulation flow)
4. Integrate and test: T031-T033

---

## Notes

- [P] tasks = different files, no dependencies
- [Story] label maps task to specific user story
- Each user story independently testable
- Constitution III (Test-First): tests written before implementation
- 33 tasks total across all phases
