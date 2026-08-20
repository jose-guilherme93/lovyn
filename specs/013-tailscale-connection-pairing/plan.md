# Implementation Plan: Tailscale Connection & Pairing

**Branch**: `013-tailscale-connection-pairing` | **Date**: 2026-06-23 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/013-tailscale-connection-pairing/spec.md`

---

## Summary

Fix the embedded Tailscale (tsnetlib) connection flow — remove phantom env vars and non-existent struct fields, upgrade to a compatible tailscale.com version, ensure userspace-only networking without kernel permission errors. Then deliver a clean onboarding flow (name, email, DOB) and a reliable pairing experience with consistent hostname handling across the Tailscale mesh.

## Technical Context

**Language/Version**: Kotlin 2.1 (Android app) + Go 1.26 (tsnetlib embedded library)

**Primary Dependencies**: tailscale.com v1.100.0, gomobile (golang.org/x/mobile), Jetpack Compose, Room, Ktor

**Storage**: Room + SQLCipher for local user profile and pairing state

**Testing**: JUnit 5, Robolectric, kotlinx-coroutines-test (Android); `go test` (Go); Ktor Test Host (server)

**Target Platform**: Android 11+ (API 30+, emulator and physical device)

**Project Type**: Mobile app (Android/Kotlin) + embedded Go library (tsnetlib AAR)

**Performance Goals**: Tailscale connection established within 30s of auth key entry; pairing completes within 15s between two connected devices

**Constraints**: Must operate entirely in userspace networking — no kernel TUN, no netlink, no CAP_NET_ADMIN. Must work on Android emulator without special privileges. Hidden API warnings (greylist) are acceptable; denials are not.

**Scale/Scope**: 2 paired devices in a single Tailscale mesh; single user per device; local profile only (no server)

---

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

### Principle I — Offline-First ✅

Profile data and pairing state stored locally in Room. Tailscale connection reconnects automatically when network is restored. Auth key is persisted for automatic reconnection.

### Principle II — Privacy & Security ✅

Auth key stored via encrypted storage. User profile (name, email, DOB) stored locally only — never sent to external servers. Email and DOB are optional fields.

### Principle III — Test-First (NON-NEGOTIABLE) ✅

Connection state machine, onboarding persistence, hostname sanitization, and proxy setup all have clearly defined acceptance scenarios. Each can be unit-tested independently.

### Principle IV — Modular Architecture ✅

Connection logic lives in `sync/` (VpnTunnelManager + tsnetlib Go module), onboarding and profile in `ui/screens/` + `data/`, pairing in existing `sync/` layer. No circular dependencies.

### Principle V — Observability & Reliability ✅

Structured logging for all connection state transitions. Retry logic with backoff for network interruptions. Health monitoring via ConnectionMonitor. Error surfacing in UI.

**Gate: PASS** — All principles satisfied. No violations to justify.

---

## Project Structure

### Documentation (this feature)

```
specs/013-tailscale-connection-pairing/
├── plan.md              # This file
├── spec.md              # Feature specification
├── research.md          # Phase 0 — research findings
├── data-model.md        # Phase 1 — entities and relationships
├── quickstart.md        # Phase 1 — validation guide
├── contracts/           # Phase 1 — interface protocols
│   ├── pairing-link-protocol.md
│   └── vpn-control-protocol.md
└── tasks.md             # Phase 2 — implementation tasks
```

### Source Code (repository root)

```
app/src/main/java/com/example/lovyn/
├── data/
│   ├── local/
│   │   ├── entity/SettingsEntity.kt    # tailscaleAuthKey, tailscaleHostname
│   │   └── entity/UserProfileEntity.kt # name, email, dob (NEW)
│   ├── model/SyncModels.kt
│   └── repository/
│       ├── SettingsRepository.kt        # extended with hostname/profile
│       └── UserProfileRepository.kt     # NEW
├── sync/
│   ├── VpnTunnelManager.kt             # fixed connection flow
│   └── LovynSyncServer.kt
├── ui/screens/
│   ├── OnboardingScreen.kt             # NEW — name, email, DOB flow
│   ├── OnboardingViewModel.kt          # NEW
│   ├── PairingScreen.kt                # updated — uses hostname/profile
│   └── SettingsScreen.kt               # updated — hostname config
├── network/
│   └── ConnectionMonitor.kt

go/
├── tsnetlib/
│   └── tsnetlib.go                     # fixed — phantom env/fields removed
├── go.mod                              # tailscale.com v1.100.0
├── go.sum
├── build-go.sh

app/libs/
└── tsnetlib.aar                        # rebuilt
```

---

## Complexity Tracking

No constitution violations to justify.

---

## Phase 0: Research

Unknowns to resolve:

| # | Unknown | Research Question |
|---|---------|-------------------|
| 1 | Hostname sanitization rules | What are Tailscale's exact hostname constraints? |
| 2 | tsnet.Server API compatibility | How does tailscale.com v1.100.0 tsnet.Server handle Android userspace mode? |
| 3 | Hidden Thread constructor | Is the greylist warning on Android 11/emulator ever a blocker? |
| 4 | Auth key storage security | What is the current FastCache mechanism and should we migrate to EncryptedSharedPreferences? |

### Phase 0 — Complete ✅

#### Critical Finding: `ts_omit_netlink` is effective in v1.100.0

A pesquisa confirmou que `ts_omit_netlink` é a tag fundamental para evitar erros de permissão no Android 11+. A suposição anterior de que era ineficaz estava incorreta ou baseada em uma versão diferente. Além disso, `srv.Up()` deve ser chamado explicitamente para garantir que o `tsnet` inicie o processo de conexão e obtenha um IP.

**Fix applied**: 
- Adicionada tag `ts_omit_netlink` no `build-go.sh`.
- Adicionada permissão `ACCESS_NETWORK_STATE` no `AndroidManifest.xml`.
- Implementada chamada assíncrona para `srv.Up()` no `tsnetlib.go` durante o `Start()`.
- Corrigida a assinatura de `srv.Up()` que retorna dois valores.

See [research.md](research.md) for consolidated findings.

---

## Phase 1: Design & Contracts

### Phase 1a — Data Model

See [data-model.md](data-model.md) for full entity definitions.

**New entity**: `UserProfileEntity` (name, email, dateOfBirth, deviceHostname)

**Extended entity**: `SettingsEntity` (added `userProfileId`, `connectionHistory` fields)

### Phase 1b — Contracts

See [contracts/](contracts/) for interface definitions:
- `pairing-link-protocol.md` — reference to spec 012
- `vpn-control-protocol.md` — connection state events and intents

### Phase 1c — Quickstart Validation

See [quickstart.md](quickstart.md) for end-to-end validation scenarios.

### Phase 1d — Agent Context

Update `AGENTS.md` SPECKIT markers to point to this plan.
