# Tasks: Connection Resilience & TLS

**Date**: 2026-06-16 | **Spec**: [spec.md](spec.md) | **Plan**: [plan.md](plan.md)

---

## Phase 1: Setup

- [x] T001 Add `ktor-network-tls-certificates` dependency to `app/build.gradle.kts`
- [x] T002 Add new permissions to `AndroidManifest.xml`: `USE_FULL_SCREEN_INTENT`, `FOREGROUND_SERVICE_PHONE_CALL`, `FOREGROUND_SERVICE_MICROPHONE`, `POST_NOTIFICATIONS`, `VIBRATE`, `MODIFY_AUDIO_SETTINGS`, `BLUETOOTH_CONNECT`
- [x] T003 Add foreground service types `phoneCall|microphone` to existing service declarations in `AndroidManifest.xml`
- [x] T004 [P] Create `DeviceCertEntity` Room entity in `data/local/entity/DeviceCertEntity.kt`
- [x] T005 [P] Create `PinnedPeerCertEntity` Room entity in `data/local/entity/PinnedPeerCertEntity.kt`
- [x] T006 [P] Add new fields to `SettingsEntity` in `data/local/entity/SettingsEntity.kt`: `myCertFingerprint`, `partnerCertFingerprint`, `lastCertRotation`, `vpnAutoConnect`, `vpnLastConnectedAt`
- [x] T007 [P] Add DAO queries for TLS fields in `data/local/dao/SettingsDao.kt`
- [x] T008 Create `res/xml/network_security_config.xml` for domain-based TLS pinning
- [x] T009 Reference network_security_config in `AndroidManifest.xml` via `android:networkSecurityConfig`

---

## Phase 2: Foundation — VPN Tunnel Manager (FR-001, FR-002, FR-003)

- [x] T010 [P] [US1] Create `VpnTunnelManager` in `sync/VpnTunnelManager.kt` with Tailscale broadcast intent control (`CONNECT_VPN`/`DISCONNECT_VPN`)
- [x] T011 [P] [US1] Implement VPN tunnel status monitoring via `NetworkInterface` (detect `100.x.y.z` IP) in `sync/VpnTunnelManager.kt`
- [x] T012 [P] [US1] Implement retry logic with exponential backoff (max 3 attempts, 5s base) in `sync/VpnTunnelManager.kt`
- [x] T013 [P] [US1] Integrate `VpnTunnelManager` into `ConnectivityService` in `sync/ConnectivityService.kt` — start tunnel on service create, stop on destroy
- [x] T014 [P] [US1] Add Tailscale-not-installed detection to `VpnTunnelManager` with Play Store deep-link
- [x] T015 [P] [US1] Expose tunnel status observable (StateFlow<VpnConnectionState>) from `VpnTunnelManager`

---

## Phase 2 (cont.): Foundation — TLS Certificate Manager (FR-005, FR-006, FR-007)

- [x] T016 [P] [US2] Create `TlsManager` in `network/TlsManager.kt` with cert generation via `ktor-network-tls-certificates` `buildKeyStore()`
- [x] T017 [P] [US2] Implement PEM export (public cert) and import (peer cert) in `network/TlsManager.kt`
- [x] T018 [P] [US2] Implement SHA-256 fingerprint computation for visual verification in `network/TlsManager.kt`
- [x] T019 [P] [US2] Store private key in Android KeyStore, public cert in Room `DeviceCertEntity` in `network/TlsManager.kt`
- [x] T020 [P] [US2] Store peer cert in Room `PinnedPeerCertEntity` in `network/TlsManager.kt`
- [x] T021 [P] [US2] Implement cert rotation on re-pairing in `network/TlsManager.kt`
- [x] T022 [P] [US2] Provide `TlsManager` through `RepositoryProvider` in `data/repository/RepositoryProvider.kt`

---

## Phase 2 (cont.): Foundation — Pairing Certificate Exchange (FR-005)

- [x] T023 [P] [US2] Extend `SyncModels.kt` `PairingRequest`/`PairingResponse` to include certificate PEM and fingerprint in `data/model/SyncModels.kt`
- [x] T024 [P] [US2] Extend `LovynSyncServer.kt` `/pair/request` handler to receive and validate peer certificate in `sync/LovynSyncServer.kt`
- [x] T025 [P] [US2] Modify `PairingScreen.kt` to include certificate in QR code data and display visual fingerprint in `ui/screens/PairingScreen.kt`
- [x] T026 [P] [US2] Implement cert exchange in `HomeViewModel.kt` `pairWithPartner()` flow in `ui/screens/HomeViewModel.kt`

---

## Phase 3: US1 — VPN Tunnel Auto-Connect & Handoff (FR-001, FR-002, FR-003, FR-014, FR-015)

- [x] T027 [P] [US1] Wire VPN auto-connect to `ConnectivityService` `onStartCommand` in `sync/ConnectivityService.kt`
- [x] T028 [P] [US1] Implement `ConnectivityManager.NetworkCallback` for network handoff detection in `ConnectionMonitor` in `network/ConnectionMonitor.kt`
- [x] T029 [P] [US1] Trigger `VpnTunnelManager.reconnect()` on network handoff detection in `sync/VpnTunnelManager.kt`
- [x] T030 [P] [US1] Add VPN status indicator to `HomeScreen` UI (Connected/Connecting/Disconnected) in `ui/screens/HomeScreen.kt`
- [x] T031 [P] [US1] Ensure message queue delivers over VPN tunnel when tunnel restores (existing queue path, verify connectivity) in `worker/MessageSenderWorker.kt`

**Independent test criteria for US1**: Both devices on different networks; app auto-connects VPN within 15s; messages deliver; handoff reconnects within 15s. (Scenarios 1-3 from quickstart.md)

---

## Phase 4: US2 — HTTPS Server & Client Migration (FR-004, FR-006, FR-007)

- [x] T032 [P] [US2] Add HTTPS connector (port 8443) to `LovynSyncServer.kt` using `TlsManager` keystore in `sync/LovynSyncServer.kt`
- [x] T033 [P] [US2] Implement mTLS client certificate validation against `PinnedPeerCert` in `sync/LovynSyncServer.kt`
- [x] T034 [P] [US2] Switch `HttpClientProvider.kt` to OkHttp engine with `CertificatePinner` in `network/HttpClientProvider.kt`
- [x] T035 [P] [US2] Configure custom `TrustManager` accepting only pinned peer cert in `network/HttpClientProvider.kt`
- [x] T036 [P] [US2] Update all HTTP client callers to use HTTPS URLs (port 8443) in `data/repository/LocalUserRepository.kt`
- [x] T037 [P] [US2] Update all HTTP client callers to use HTTPS URLs (port 8443) in `data/repository/LocalChatRepository.kt`
- [x] T038 [P] [US2] Update all HTTP client callers to use HTTPS URLs (port 8443) in `network/CallSignalingManager.kt`
- [x] T039 [P] [US2] Update all HTTP client callers to use HTTPS URLs (port 8443) in `worker/StatusSyncWorker.kt`
- [x] T040 [P] [US2] Update all HTTP client callers to use HTTPS URLs (port 8443) in `worker/MessageSenderWorker.kt`
- [x] T041 [P] [US2] Update all HTTP client callers to use HTTPS URLs (port 8443) in `worker/DataIntegrityWorker.kt`
- [x] T042 [P] [US2] Update all HTTP client callers to use HTTPS URLs (port 8443) in `worker/MediaSyncWorker.kt`
- [x] T043 [P] [US2] Update all HTTP client callers to use HTTPS URLs (port 8443) in `worker/LocationSyncWorker.kt`
- [x] T044 [US2] Implement certificate mismatch handler — block connection, show "Security error — re-pair required" in `network/TlsManager.kt`
- [x] T045 [US2] Remove HTTP connector (port 8080) from `LovynSyncServer.kt` after TLS migration verified
- [x] T046 [US2] Remove `usesCleartextTraffic="true"` from `AndroidManifest.xml` after TLS migration verified

**Independent test criteria for US2**: Packet capture shows only encrypted TLS traffic; cert mismatch is rejected; re-pairing replaces certs. (Scenarios 4-5 from quickstart.md)

---

## Phase 5: US4 — WebRTC Over VPN Tunnel (FR-008, FR-009, FR-013)

- [x] T047 [P] [US4] Remove STUN server configuration from `WebRTCManager.kt` `PeerConnectionFactory` in `sync/WebRTCManager.kt`
- [x] T048 [P] [US4] Use VPN-assigned Tailscale IP as ICE candidate source in `sync/WebRTCManager.kt`
- [x] T049 [P] [US4] Implement ICE restart trigger on `VpnTunnelManager` tunnel reconnection event in `sync/CallService.kt`
- [x] T050 [P] [US4] Wire VPN reconnection event to ICE restart for active calls in `network/ConnectionMonitor.kt`
- [x] T051 [P] [US4] Verify call connects within 10s over 4G (SC-003) — integration test

**Independent test criteria for US4**: Call connects over 4G; call survives Wi-Fi↔4G handoff without dropping. (Scenarios 8-9 from quickstart.md)

---

## Phase 6: US3 — Phone-Like Incoming Call Experience (FR-010, FR-011, FR-012)

- [x] T052 [P] [US3] Create CALL notification channel with `IMPORTANCE_HIGH` and system ringtone in `notification/NotificationHelper.kt`
- [x] T053 [P] [US3] Implement full-screen incoming call notification using `Notification.CallStyle.forIncomingCall()` in `sync/CallService.kt`
- [x] T054 [P] [US3] Implement ringtone playback respecting `AudioManager.ringerMode` in `sync/CallService.kt`
- [x] T055 [P] [US3] Implement vibration pattern on incoming call in `sync/CallService.kt`
- [x] T056 [P] [US3] Implement call ringing state machine (`CallRingingState`) in `ui/screens/CallViewModel.kt`
- [x] T057 [P] [US3] Create `ProximityController` for `PROXIMITY_SCREEN_OFF_WAKE_LOCK` in `util/ProximityController.kt`
- [x] T058 [P] [US3] Acquire proximity wake lock when call connects in `ui/CallActivity.kt`
- [x] T059 [P] [US3] Implement audio routing (earpiece default, speaker toggle, Bluetooth SCO) in `ui/CallActivity.kt`
- [x] T060 [P] [US3] Implement call collision detection — compare device UUIDs, losing device shows incoming call in `ui/screens/CallViewModel.kt`
- [x] T061 [P] [US3] Handle `COLLISION_LOSER` transition in `CallService.kt` — cancel outgoing, show incoming
- [x] T062 [P] [US3] Wire incoming call full-screen intent from notification to `CallActivity` in `sync/CallService.kt`

**Independent test criteria for US3**: Ringtone plays within 2s; proximity turns screen off; audio routes to earpiece; call collision resolves correctly. (Scenarios 6-7, 10 from quickstart.md)

---

## Phase 7: Polish & Cross-Cutting

- [x] T063 [US1] Add "VPN unavailable — check your internet connection" UI state to `HomeScreen` after 30s timeout in `ui/screens/HomeScreen.kt`
- [x] T064 [US1] Show VPN connection state (connecting/connected/disconnected) in settings screen in `ui/screens/PartnerProfileScreen.kt`
- [x] T065 [US2] Show certificate fingerprint and last rotation date in settings screen in `ui/screens/PartnerProfileScreen.kt`
- [x] T066 [US2] Add re-pairing button triggered by cert mismatch notification in `ui/screens/PairingScreen.kt`
- [x] T067 [US4] Add "Call over relay" or "Call over VPN" indicator text in `CallActivity.kt` call UI (though VPN is always used, confirm it's displayed)
- [x] T068 [US2] Validate TLS 1.3 session resumption on slow networks in `network/HttpClientProvider.kt`
- [x] T069 [P] Update `ConnectionMonitor` to expose VPN tunnel status and TLS handshake status in `network/ConnectionMonitor.kt`
- [x] T070 [P] Add structured logging for VPN tunnel events (connect, disconnect, reconnection, failure) in `sync/VpnTunnelManager.kt`
- [x] T071 [P] Add structured logging for TLS handshake events (success, mismatch, expiry) in `network/TlsManager.kt`

---

## Dependency Graph

```
Phase 1 (Setup)
     │
     ▼
Phase 2 (Foundation)
     │
     ├────────────────────────────────────┐
     ▼                                    ▼
Phase 3 (US1: VPN Auto-Connect)    Phase 4 (US2: HTTPS Migration)
     │                                    │
     │              ┌─────────────────────┘
     ▼              ▼
Phase 5 (US4: WebRTC Over VPN)
     │
     ▼
Phase 6 (US3: Incoming Call UX)
     │
     ▼
Phase 7 (Polish)
```

**Dependency rules:**
- Phase 1 must complete before Phase 2
- Phase 2 must complete before Phase 3 and 4
- Phase 3 (US1) must complete before Phase 5 (US4) because WebRTC needs the VPN tunnel
- Phase 4 (US2) is independent of Phase 3 (US1) — can run in parallel
- Phase 5 (US4) must complete before Phase 6 (US3) because call UX needs WebRTC call infrastructure
- Phase 7 can start partial tasks in parallel with Phase 6

**Parallel execution examples:**
- Phase 3 (US1) and Phase 4 (US2) can execute in parallel on different workstreams
- Within Phase 2: T010-T015 (VpnTunnelManager) and T016-T022 (TlsManager) can run in parallel
- Within Phase 3: T027-T031 are sequential (VPN lifecycle)
- Within Phase 4: T032-T043 (HTTPS migration) are sequential per caller but parallel across callers

---

## Suggested MVP Scope

**Deliverable: VPN + TLS foundation (Phases 1-4)**

Minimal viable increment: VPN tunnel auto-connect (US1) + TLS encryption for existing messaging (US2). This gives:
- 3G/4G connectivity for messaging
- TLS encryption for all existing app traffic
- No call functionality yet

**Excluded from MVP:**
- WebRTC over VPN (Phase 5) — calls won't work over 4G until added
- Call ringing UX (Phase 6) — incoming calls remain notification-only
- Call collision (Phase 6)
- Proximity sensor (Phase 6)

---

## Task Summary

| Phase | Tasks | Story | Count |
|-------|-------|-------|-------|
| 1 — Setup | T001–T009 | — | 9 |
| 2 — Foundation VPN | T010–T015 | US1 | 6 |
| 2 — Foundation TLS | T016–T022 | US2 | 7 |
| 2 — Foundation Pairing | T023–T026 | US2 | 4 |
| 3 — VPN Auto-Connect | T027–T031 | US1 | 5 |
| 4 — HTTPS Migration | T032–T046 | US2 | 15 |
| 5 — WebRTC Over VPN | T047–T051 | US4 | 5 |
| 6 — Call UX | T052–T062 | US3 | 11 |
| 7 — Polish | T063–T071 | — | 9 |
| **Total** | T001–T071 | 4 stories | **71** |

**Parallel opportunities**: US1 and US2 can be worked simultaneously (2 independent streams) after Phase 2 foundation completes.
**Independent test criteria**: US1 (VPN connectivity), US2 (TLS encryption), US4 (WebRTC calls), US3 (call UX) — each independently testable via the validation scenarios defined in [quickstart.md](quickstart.md).
