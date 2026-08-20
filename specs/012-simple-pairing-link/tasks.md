# Tasks: Simple Pairing Link

**Input**: Design documents from `specs/012-simple-pairing-link/`

**Prerequisites**: plan.md (complete), spec.md (3 user stories: P1 Smart Link, P2 QR Code, P3 Manual Fallback), research.md (ZXing, URI format, single-use design), data-model.md (SettingsEntity extensions), contracts/pairing-link-protocol.md (deep link format, handshake), quickstart.md (validation scenarios)

**Tests**: Required per Constitution Principle III (Test-First). Tasks include unit tests written before implementation.

**Organization**: Tasks grouped by user story for independent implementation and testing.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1 = Smart Link, US2 = QR Code, US3 = Manual Fallback)
- Include exact file paths in descriptions

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Project initialization and new dependency setup

- [x] T001 Add ZXing core dependency to `gradle/libs.versions.toml` and `app/build.gradle.kts`
- [x] T002 [P] Add link tracking fields (`linkCode`, `linkUsedAt`, `linkGeneratedAt`) to `SettingsEntity` in `app/src/main/java/com/example/lovyn/data/local/entity/SettingsEntity.kt`
- [x] T003 Update database version and add migration in `app/src/main/java/com/example/lovyn/data/local/LovynDatabase.kt` for new SettingsEntity fields

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core infrastructure that MUST be complete before ANY user story can be implemented

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [x] T004 [P] Create `PairingLinkBuilder.kt` utility for URI construction (`lovyn://pair/{code}?addr={addr}&name={name}`) and parsing in `app/src/main/java/com/example/lovyn/util/PairingLinkBuilder.kt`
- [x] T005 [P] Expose `getTailscaleIp()` as a public method in `VpnTunnelManager` in `app/src/main/java/com/example/lovyn/sync/VpnTunnelManager.kt`
- [x] T006 [P] Add link invalidation methods (`markLinkUsed()`, `isLinkUsed()`, `resetLinkTracking()`) to `SettingsRepository` in `app/src/main/java/com/example/lovyn/data/repository/SettingsRepository.kt`

**Checkpoint**: Foundation ready — user story implementation can begin

---

## Phase 3: User Story 1 — Share and Connect via Smart Link (Priority: P1) 🎯 MVP

**Goal**: User generates a shareable deep link containing their pairing code and Tailscale IP. Partner opens the link, sees a confirmation dialog, and pairing completes without manual text entry.

**Independent Test**: Fresh install user taps "Compartilhar Link" on pairing screen. Link appears in clipboard as `lovyn://pair/LOV-###-###?addr=100.xxx&name=...`. Sending link to another device, opening it, confirming the dialog, and both devices show "Conectado" within 15 seconds.

### Tests for User Story 1

> **NOTE: Write these tests FIRST, ensure they FAIL before implementation**

- [x] T007 [P] [US1] Unit test for `PairingLinkBuilder` URI generation and parsing in `app/src/test/java/com/example/lovyn/util/PairingLinkBuilderTest.kt`
- [x] T008 [P] [US1] UI test for "Compartilhar Link" button visibility and clipboard action on `PairingScreen` in `app/src/test/java/com/example/lovyn/ui/screens/PairingScreenTest.kt`
- [x] T009 [P] [US1] Unit test for confirmation dialog display and confirm/cancel flow in `app/src/test/java/com/example/lovyn/ui/screens/PairingScreenTest.kt`
- [x] T010 [US1] Unit test for single-use link invalidation on `LovynSyncServer` in `app/src/test/java/com/example/lovyn/sync/LovynSyncServerTest.kt`

### Implementation for User Story 1

- [x] T011 [US1] Add "Compartilhar Link" button to `PairingScreen` in `app/src/main/java/com/example/lovyn/ui/screens/PairingScreen.kt` that generates the link and opens the share sheet with clipboard fallback
- [x] T012 [US1] Add link generation method to `SettingsViewModel` (or `HomeViewModel`) in `app/src/main/java/com/example/lovyn/ui/screens/SettingsViewModel.kt` that constructs the URI via `PairingLinkBuilder` and updates `SettingsEntity` link tracking fields
- [x] T013 [US1] Add deep link route `lovyn://pair/{code}?addr={addr}&name={name}` to `LovynNavGraph` in `app/src/main/java/com/example/lovyn/ui/LovynNavGraph.kt` with a new composable destination
- [x] T014 [US1] Create `PairingLinkHandler` composable or fragment in `app/src/main/java/com/example/lovyn/ui/screens/PairingLinkHandler.kt` that validates the link, checks pairing state, shows confirmation dialog ("Conectar com {name}?"), and triggers `pairWithPartner()` on confirm
- [x] T015 [US1] Integrate `PairingLinkHandler` with existing `HomeViewModel.pairWithPartner()` in `app/src/main/java/com/example/lovyn/ui/screens/HomeViewModel.kt`
- [x] T016 [US1] Add single-use link check (`LINK_ALREADY_USED` response status) to `LovynSyncServer.pairRequestHandler()` in `app/src/main/java/com/example/lovyn/sync/LovynSyncServer.kt`
- [x] T017 [US1] Add error handling: show "Link já utilizado" / timeout error with "Tentar novamente" and "Gerar novo link" buttons on `PairingLinkHandler` in `app/src/main/java/com/example/lovyn/ui/screens/PairingLinkHandler.kt`
- [x] T018 [US1] Add structured logging for pairing link generation, open, and handshake success/failure events

**Checkpoint**: User Story 1 is fully functional — deep link pairing works end-to-end

---

## Phase 4: User Story 2 — QR Code Pairing (Priority: P2)

**Goal**: User displays their pairing info as a QR code. Partner scans it with the built-in scanner, and pairing completes automatically.

**Independent Test**: User taps "Mostrar QR Code" and sees a scannable QR code. Partner taps "Escanear QR Code", scans it, sees confirmation dialog, confirms, and pairing completes within 10 seconds.

### Tests for User Story 2

> **NOTE: Write these tests FIRST, ensure they FAIL before implementation**

- [x] T019 [P] [US2] Unit test for `QrCodeGenerator` bitmap output in `app/src/test/java/com/example/lovyn/util/QrCodeGeneratorTest.kt`
- [x] T020 [P] [US2] UI test for "Mostrar QR Code" / "Escanear QR Code" buttons on `PairingScreen` in `app/src/test/java/com/example/lovyn/ui/screens/PairingScreenTest.kt`

### Implementation for User Story 2

- [x] T021 [P] [US2] Create `QrCodeGenerator.kt` utility in `app/src/main/java/com/example/lovyn/util/QrCodeGenerator.kt` that encodes a URI string into a QR bitmap using ZXing `QRCodeWriter` with error correction level M
- [x] T022 [US2] Add "Mostrar QR Code" button and QR display area (minimum 220dp, Card with white background) to `PairingScreen` in `app/src/main/java/com/example/lovyn/ui/screens/PairingScreen.kt` — renders QR from `PairingLinkBuilder` URI via `QrCodeGenerator`
- [x] T023 [P] [US2] Create `QrCodeScanner.kt` composable in `app/src/main/java/com/example/lovyn/util/QrCodeScanner.kt` using CameraX `PreviewView` + `ImageAnalysis` with ZXing frame decoder and viewfinder overlay
- [x] T024 [US2] Add CAMERA runtime permission handling in `PairingScreen` — request on first "Escanear QR Code" tap, show rationale, handle permanent denial with "Ir para Configurações" option
- [x] T025 [US2] Add "Escanear QR Code" button to `PairingScreen` that requests camera permission, opens the `QrCodeScanner`, and feeds the scanned URI to the same `PairingLinkHandler` confirmation dialog
- [x] T026 [US2] Wire QR scanner output to the same error handling flow — invalid/expired QR shows error message with retry option

**Checkpoint**: User Story 2 is fully functional — QR code scanning triggers the same pairing flow

---

## Phase 5: User Story 3 — Manual Pairing Fallback (Priority: P3)

**Goal**: Users who cannot use link or QR methods can still pair by manually entering the pairing code and Tailscale address. Existing manual fields remain available.

**Independent Test**: User manually types partner's pairing code and Tailscale IP, taps "Validar e Conectar" — pairing completes as before. No regression.

- [ ] T027 [US3] Verify existing manual input fields on `PairingScreen` are still visible and functional — no changes needed to existing flow
- [ ] T028 [US3] Ensure the new deep link / QR additions do not affect the existing `pairWithPartner()` code path — integration test pass

**Checkpoint**: All three user stories functional. Manual flow unchanged.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Improvements and validation across all user stories

- [ ] T029 [P] Run full test suite: `./gradlew :app:testDebugUnitTest` — ensure all existing tests pass and new tests pass
- [ ] T030 Execute quickstart validation scenarios against physical devices or emulators
- [ ] T031 [P] Verify backward compatibility: existing paired devices continue to work without needing to re-pair
- [ ] T032 [P] Verify that existing deep link routes (`lovyn://chat`, `lovyn://feed`, `lovyn://calendar`) are not broken by the new `lovyn://pair/` route
- [ ] T033 [P] Verify no Google Play Services dependency introduced by ZXing library
- [ ] T034 Update `AGENTS.md` if needed with updated plan reference

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — can start immediately
- **Foundational (Phase 2)**: Depends on Setup — BLOCKS all user stories
- **US1 Smart Link (Phase 3)**: Depends on Foundational
- **US2 QR Code (Phase 4)**: Depends on Foundational — also depends on US1's `PairingLinkHandler`/confirmation dialog (reuses the same flow)
- **US3 Manual Fallback (Phase 5)**: No new code — verification only
- **Polish (Phase 6)**: After all user stories complete

### User Story Dependencies

- **US1 Smart Link (P1)**: Can start after Foundational — no dependencies on other stories
- **US2 QR Code (P2)**: Depends on Foundational + US1's confirmation dialog/handler (reuses PairingLinkHandler). QR scanner output feeds into the same handler.
- **US3 Manual Fallback (P3)**: Independent — no new code, verification only

### Within Each User Story

- Tests MUST be written and FAIL before implementation
- Utilities before screens
- Screens before integration
- Story complete before moving to next priority

### Parallel Opportunities

- T001 (ZXing dependency) and T002 (SettingsEntity fields) and T003 (DB migration) can run in parallel
- T004 (PairingLinkBuilder), T005 (VpnTunnelManager), T006 (SettingsRepository) can run in parallel
- All [P] marked tests within a phase can run in parallel
- T021 (QrCodeGenerator) and T023 (QrCodeScanner) can run in parallel

---

## Parallel Example: User Story 1

```bash
# Write all US1 tests together:
Task: "T007 Write PairingLinkBuilder test"
Task: "T008 Write PairingScreen share button test"
Task: "T009 Write confirmation dialog test"
Task: "T010 Write single-use invalidation test"

# Implement together after tests fail:
Task: "T011 Add share button to PairingScreen"
Task: "T012 Add link generation to ViewModel"
Task: "T013 Add deep link route to NavGraph"
Task: "T014 Create PairingLinkHandler"

# Then integration:
Task: "T015 Integrate with pairWithPartner"
Task: "T016 Add single-use check to server"
Task: "T017 Add error handling"
Task: "T018 Add logging"
```

## Parallel Example: User Story 2

```bash
# Launch in parallel:
Task: "T019 Write QrCodeGenerator test"
Task: "T020 Write QR button UI test"

# Implement in parallel:
Task: "T021 Create QrCodeGenerator utility"
Task: "T023 Create QrCodeScanner composable"

# Then integrate:
Task: "T022 Add QR display button to PairingScreen"
Task: "T024 Add camera permission handling"
Task: "T025 Add scan button to PairingScreen"
Task: "T026 Wire scanner to PairingLinkHandler"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup
2. Complete Phase 2: Foundational
3. Complete Phase 3: User Story 1 (Smart Link)
4. **STOP and VALIDATE**: Test US1 independently (deep link generation → share → confirmation → pairing)
5. Deploy/demo if ready

### Incremental Delivery

1. Setup + Foundational → Foundation ready
2. Add US1 (Smart Link) → Test independently → **MVP!**
3. Add US2 (QR Code) → Test independently → Enhanced
4. Verify US3 (Manual Fallback) backward compatibility → Complete

### Notes

- US2 QR Code reuses US1's `PairingLinkHandler` and confirmation dialog — the QR scanner output is the same URI format as the deep link
- US3 requires no code changes — the existing manual fields remain untouched
- ZXing library is the only new external dependency; all other code uses existing project infrastructure (CameraX, Compose Navigation, Ktor, Room)
