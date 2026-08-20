# Implementation Plan: Connection Resilience & TLS

**Branch**: `011-connection-resilience-tls` | **Date**: 2026-06-16 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/011-connection-resilience-tls/spec.md`

---

## Summary

Transform the Lovyn app's connectivity from LAN/Tailscale-only to any-network operation by embedding VPN mesh control (Tailscale), adding TLS with certificate pinning for all HTTP traffic, and delivering a phone-call-quality incoming call experience with ringing, vibration, proximity sensor, and call collision handling.

---

## Technical Context

**Language/Version**: Kotlin 2.1+, Jetpack Compose (BOM 2024+)

**Primary Dependencies**: 
- Ktor (server + client) — existing HTTP stack
- Tailscale Android app — VPN mesh (controlled via broadcast intents)
- `androidx.security.crypto` — existing encrypted storage
- `ktor-network-tls-certificates` — self-signed cert generation
- OkHttp engine for Ktor client — certificate pinning support

**Storage**: Room (existing) for pairing/TLS state; Android KeyStore for private keys

**Testing**: JUnit 5, MockK, Kotlin Coroutines Test, Compose UI Testing

**Target Platform**: Android (minSdk 30, targetSdk 35)

**Project Type**: Android mobile app (couples-only, 1:1 P2P communication)

**Performance Goals**:
- VPN tunnel established within 15 seconds of app start (SC-002)
- Messages delivered over 3G/4G within 30 seconds (SC-001)
- Call connects within 10 seconds over 4G (SC-003)
- Tunnel re-establishes within 15 seconds after network handoff (SC-007)

**Constraints**:
- Zero external servers — all infrastructure is P2P via VPN mesh
- Existing foreground service (ConnectivityService) manages tunnel lifecycle
- Existing pairing flow extended to exchange TLS certificates
- No cleartext HTTP fallback in production (FR-004)
- `usesCleartextTraffic="true"` removed from manifest after TLS migration
- Tailscale standalone app must be installed on both devices
- Incoming call UI uses Notification.CallStyle + full-screen intent (no InCallService — app is not default dialer)

**Scale/Scope**: 2 devices (1:1), standard mobile data volumes

---

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

### Gate I: Offline-First Architecture
- **Pass**: Messages still queue locally when the VPN tunnel is unavailable (FR-015). The VPN is a transport layer; the offline-first data flow is unchanged.

### Gate II: Privacy & Security
- **Pass**: TLS 1.2+ with certificate pinning (FR-004–FR-007) adds defense-in-depth on top of the VPN tunnel encryption. No new security concerns introduced; self-signed certs are appropriate for a P2P couples app.

### Gate III: Test-First (NON-NEGOTIABLE)
- **Pass**: All 15 FRs have acceptance scenarios. Unit tests required for: cert generation/exchange, TLS pinning, VPN tunnel status, ICE restart, call ringing state machine, proximity sensor handling, audio routing, call collision resolution.

### Gate IV: Modular Architecture
- **Pass**: New components (VPNTunnelManager, TlsManager, IncomingCallManager) follow existing layer structure. No circular dependencies. Dependencies flow inward.

### Gate V: Observability & Reliability
- **Pass**: ConnectionMonitor already tracks connection health. Extended to report VPN tunnel status, TLS handshake failures, and certificate expiry warnings.

### Complexity Tracking
- No constitutional violations. Feature extends existing connectivity layer without introducing new architectural patterns beyond what the project already supports (foreground services, Ktor, WebRTC).

---

## Project Structure

### Documentation (this feature)

```text
specs/011-connection-resilience-tls/
├── plan.md              # This file
├── spec.md              # Feature specification
├── research.md          # Phase 0 output
├── data-model.md        # Phase 1 output
├── quickstart.md        # Phase 1 output
├── contracts/           # Phase 1 output
│   └── vpn-control-protocol.md
├── checklists/
│   └── requirements.md
└── tasks.md             # Phase 2 output (/speckit.tasks)
```

### Source Code (repository root)

```text
app/src/main/java/com/example/lovyn/
├── network/
│   ├── ConnectionMonitor.kt              # [MODIFY] VPN tunnel status tracking
│   ├── HttpClientProvider.kt             # [MODIFY] TLS-enabled client with cert pinning
│   └── [NEW] TlsManager.kt               # Cert generation, exchange, pinning, keystore
├── sync/
│   ├── LovynSyncServer.kt                # [MODIFY] HTTPS endpoint, client cert validation
│   ├── ConnectivityService.kt            # [MODIFY] Start/stop VPN tunnel via broadcast intents
│   ├── [NEW] VpnTunnelManager.kt         # Tailscale broadcast intent control + status monitoring
│   ├── CallService.kt                    # [MODIFY] ICE restart via VPN, call ringing UX
│   └── WebRTCManager.kt                  # [MODIFY] No STUN needed (tunnel provides connectivity)
├── ui/
│   ├── CallActivity.kt                   # [MODIFY] Proximity sensor, audio routing, full-screen call intent
│   ├── screens/CallViewModel.kt          # [MODIFY] Call ringing state machine
│   └── screens/PairingScreen.kt          # [MODIFY] Certificate exchange during pairing
├── notification/
│   └── NotificationHelper.kt             # [MODIFY] Call notification channel, full-screen intent
├── data/
│   ├── local/
│   │   ├── entity/SettingsEntity.kt      # [MODIFY] Add TLS fields (fingerprint, last cert rotation)
│   │   └── dao/SettingsDao.kt            # [MODIFY] TLS-related queries
│   └── repository/
│       └── RepositoryProvider.kt         # [MODIFY] Provide TlsManager, VpnTunnelManager
├── util/
│   └── [NEW] ProximityController.kt      # PROXIMITY_SCREEN_OFF_WAKE_LOCK management
└── res/
    └── xml/
        └── network_security_config.xml   # [NEW] Certificate pinning configuration
```

**Structure Decision**: Follow existing single-module Android architecture. No new modules needed. All new classes follow existing dependency patterns (manual DI via RepositoryProvider).

---

## Complexity Tracking

No constitutional violations. All extensions follow existing patterns (foreground services, Room entities, sync protocol endpoints, WorkManager workers).
