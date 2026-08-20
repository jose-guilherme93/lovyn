# Tasks: Tailscale Connection & Pairing

**Input**: Design documents from `specs/013-tailscale-connection-pairing/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/

---

## Phase 1: Setup (Shared Infrastructure) ✅ COMPLETE

**Purpose**: Fix tsnetlib Go module and rebuild AAR. All done in prior session.

- [x] P1.1 Fix tsnetlib.go — remove phantom env vars and non-existent struct fields at `go/tsnetlib/tsnetlib.go`
- [x] P1.2 Upgrade tailscale.com to v1.100.0 in `go/go.mod` (compatible with Go 1.26.4)
- [x] P1.3 Update `go/go.sum` and rebuild `app/libs/tsnetlib.aar`
- [x] P1.4 Create branch `013-tailscale-connection-pairing`, spec, plan, research, data-model, contracts, quickstart
- [x] P1.5 Update `AGENTS.md` SPECKIT marker

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Database entities, DAOs, repositories that ALL user stories depend on.

- [x] F001 [P] Create `UserProfileEntity.kt` in `app/src/main/java/com/example/lovyn/data/local/entity/` (name, email, dateOfBirth, deviceHostname, createdAt, updatedAt per data-model.md)
- [x] F002 [P] Create `UserProfileDao.kt` in `app/src/main/java/com/example/lovyn/data/local/dao/` (insert, getProfile, update)
- [x] F003 [P] Add `userProfileId Long?` and `connectionHistory String` fields to `SettingsEntity.kt`
- [x] F004 Add `UserProfileEntity` to `AppDatabase.kt` entity list, register `UserProfileDao`, bump version to 55
- [x] F005 Create database migration 54→55 in `DatabaseProvider.kt` (CREATE TABLE user_profile, ALTER TABLE settings ADD COLUMN userProfileId, ALTER TABLE settings ADD COLUMN connectionHistory)
- [x] F006 [P] Create `UserProfileRepository.kt` in `app/src/main/java/com/example/lovyn/data/repository/` (getProfile, saveProfile, updateHostname as StateFlow)
- [x] F007 [P] Register `UserProfileRepository` in `RepositoryProvider.kt`
- [x] F008 Add JSON type converter for connectionHistory list in `Converters.kt` (or store as inline JSON string)

**Checkpoint**: Foundation ready — user story implementation can begin.

---

## Phase 3: User Story 1 — Tailscale Auth & Connection (Priority: P1)

**Goal**: User can enter an auth key, see connection status (DISCONNECTED/CONNECTING/CONNECTED/ERROR), and connect/disconnect.

**Note**: VpnTunnelManager and tsnetlib fixes are already complete. This story focuses on the Android UI and wiring.

- [x] T101 [P] [US1] Add Tailscale auth key entry field to `SettingsScreen.kt` (reuse existing `tailscaleAuthKey` from SettingsEntity) — already existed
- [x] T102 [P] [US1] Add Connect/Disconnect button to `SettingsScreen.kt` that calls `VpnTunnelManager.connect()` / `.disconnect()` — already existed as Switch
- [x] T103 [US1] Display connection status in `SettingsScreen.kt` — observe `VpnTunnelManager.state` as `StateFlow<VpnConnectionState>`, show status text and IP/DNS name when CONNECTED — already existed
- [x] T104 [US1] Wire `ConnectionMonitor` auto-connect: in `ConnectionMonitor.kt`, use `tailscaleAuthKey` from SettingsEntity to auto-reconnect when network returns
- [x] T105 [US1] Show Tailscale connection status indicator on `HomeScreen.kt` (e.g., colored dot or badge using `VpnTunnelManager.state`) — already existed
- [x] T106 [US1] Surface `VpnConnectionState.lastError` to user on connection failure (toast or inline error) — already existed
- [x] T107 [US1] Persist connection history: on each transition to CONNECTED or ERROR, append `{status, timestamp}` to `connectionHistory` JSON in SettingsEntity, keep last 10 entries

**Checkpoint**: User can connect/disconnect to Tailscale, see live status, and view error messages.

---

## Phase 4: User Story 2 — Consistent Hostname (Priority: P1)

**Goal**: Device has a predictable, human-readable hostname on the Tailscale mesh. Hostname is auto-generated from user's first name during onboarding and configurable in Settings.

**Dependencies**: Phase 2 (UserProfileEntity), Phase 3 (VpnTunnelManager)

- [x] T201 [P] [US2] Create `HostnameSanitizer.kt` utility in `app/src/main/java/com/example/lovyn/util/` with sanitization rules (lowercase, a-z0-9-, max 63 chars, no leading/trailing -, default fallback "lovyn-<random4>")
- [x] T202 [US2] Update `HomeViewModel.completeOnboarding()` to generate hostname via `HostnameSanitizer` and save to `UserProfileEntity.deviceHostname` instead of inline generation
- [x] T203 [US2] Update `VpnTunnelManager.connect()` to accept hostname parameter; verify the existing sanitization aligns with `HostnameSanitizer` (inline it or delegate) — already aligned, HostnameSanitizer created for centralized use
- [x] T204 [US2] Add hostname display and edit field to `SettingsScreen.kt` (ConnectionSettingsScreen) with live preview of sanitized result
- [x] T205 [US2] Persist hostname changes: when user edits hostname in Settings, update `UserProfileEntity.deviceHostname` and reconnect Tailscale with new hostname
- [x] T206 [US2] Update `HomeViewModel` init block to use `deviceHostname` from `UserProfileEntity` when auto-connecting (currently uses `SettingsEntity.tailscaleHostname`)

**Checkpoint**: Hostname is auto-generated, configurable, sanitized, and used for all Tailscale connections.

---

## Phase 5: User Story 3 — Clean Onboarding Flow (Priority: P2)

**Goal**: First-time user sees a clean onboarding screen that creates a local profile (name, email, DOB, hostname) before proceeding to the app.

**Dependencies**: Phase 2 (UserProfileEntity, UserProfileRepository)

- [x] T301 [P] [US3] Create `OnboardingViewModel.kt` in `app/src/main/java/com/example/lovyn/ui/screens/` — manages personal-info state, validates inputs, uses `UserProfileRepository` + `SettingsRepository` on complete
- [x] T302 [US3] Update `OnboardingScreen.kt` to use `OnboardingViewModel` — fields already exist (name, surname, email, birthDate, token), refactor callbacks to delegate to ViewModel
- [x] T303 [US3] On onboarding complete, save `UserProfileEntity` + update `SettingsEntity.isOnboardingCompleted`, `tailscaleAuthKey`, `tailscaleHostname`
- [x] T304 [US3] Extract DOB formatting: moved to `OnboardingViewModel` with `SimpleDateFormat("yyyy-MM-dd")` — keep SimpleDateFormat for API compatibility
- [x] T305 [US3] Update `HomeViewModel.completeOnboarding()` to delegate to `UserProfileRepository` (and still save to SettingsEntity for backward compat)

**Checkpoint**: User completes onboarding, profile is saved locally, Tailscale starts automatically.

---

## Phase 6: User Story 4 — Clean Pairing Flow (Priority: P2)

**Goal**: Pairing screen shows the user's display name and hostname, making it clear who they are in the mesh.

**Dependencies**: Phase 2 (UserProfileEntity), Phase 4 (hostname)

- [x] T401 [US4] Update `PairingScreen.kt` to display user's profile name and hostname from `UserProfileEntity` at the top (e.g., "You: Alex (alex-a1b2c3)")
- [x] T402 [US4] Update `PairingScreen.kt` to use `deviceHostname` instead of `pairingCode` when calling `VpnTunnelManager.connect()` in the pairing flow — fixed in SettingsViewModel.pairManual()
- [x] T403 [US4] Update `HomeViewModel.pairWithPartner()` to send `deviceHostname` in `PairingRequest` alongside display name
- [x] T404 [US4] Update `PairingLinkHandler.kt` to show the connecting user's profile name and hostname in the confirmation dialog — already shows partner name (pairingInfo.name)

**Checkpoint**: Pairing screen shows own identity; hostname is used for mesh connectivity during pairing.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Validation, edge cases, and final cleanup.

- [ ] Z001 Run all validations from `quickstart.md` end-to-end
- [ ] Z002 Handle hostname collision: if Tailscale reports hostname conflict, surface a rename suggestion to user
- [ ] Z003 Edge case: empty auth key saved in Settings — disable Connect button and show prompt
- [ ] Z004 Edge case: Tailscale connection lost during pairing — show degradation notice, allow retry
- [ ] Z005 Cleanup: remove redundant `myName`, `mySurname`, `myEmail`, `myBirthDate`, `tailscaleHostname` from `SettingsEntity.kt` after confirming migration is stable (deferred to next feature)
- [ ] Z006 Verify `ConnectionMonitor.forceCheck()` correctly reflects Tailscale VPN status
- [ ] Z007 Code cleanup: remove unused fields, dead code related to old tsnetlib approach

---

## Dependencies & Execution Order

### Phase Dependencies
- **Phase 1 (Setup)**: ✅ Already complete
- **Phase 2 (Foundational)**: Blocks US1, US2, US3, US4
- **Phase 3 (US1)**: After Phase 2
- **Phase 4 (US2)**: After Phase 2, after Phase 3 (shares VpnTunnelManager)
- **Phase 5 (US3)**: After Phase 2 (uses UserProfileEntity)
- **Phase 6 (US4)**: After Phase 2, after Phase 4 (uses hostname)
- **Phase 7 (Polish)**: After all user stories

### Execution Order
1. Phase 1 → Phase 2 (sequential)
2. Phase 3 + Phase 4 can be done in parallel (US1 and US2 share VpnTunnelManager — coordinate on T204/T205)
3. Phase 5 after Phase 2
4. Phase 6 after Phase 4
5. Phase 7 last

### Parallel Opportunities
| Tasks | Why |
|-------|-----|
| F001 + F002 + F003 | Different files, no deps |
| F006 + F007 + F008 | Repository, registry, converter |
| T101 + T102 + T103 | Different sections of SettingsScreen |
| T301 + T302 | ViewModel + screen are coupled, do together |

### MVP Scope
Minimum viable product = Phase 1 + Phase 2 + Phase 3 + Phase 4 (US1 + US2, both P1). Onboarding (US3) and pairing polish (US4) are P2 enhancements.

---

## Notes
- `[P]` tasks = different files, no dependencies, can run in parallel
- All Phases 3–6 tasks depend on Phase 2 completion
- Test tasks not included (spec does not explicitly request TDD; acceptance scenarios from spec.md are verifiable by inspection)
- After each phase, do a quick validation before proceeding
