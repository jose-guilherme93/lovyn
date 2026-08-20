# Implementation Plan: Voice Call via Tailscale

**Branch**: `006-voice-call` | **Date**: 2026-06-12 | **Spec**: `specs/006-voice-call/spec.md`

**Input**: Feature specification from `specs/006-voice-call/spec.md`

## Summary

Add WhatsApp-style peer-to-peer voice calls using Tailscale for direct connectivity and WebRTC for audio transport. Calls are automatically recorded (AAC). Signaling flows over the existing Ktor HTTP server. Implementation spans ~32 tasks across 5 phases (~80–100h).

## Technical Context

**Language/Version**: Kotlin 2.1.10, Java 17 (JVM target)

**Primary Dependencies**:
- `org.webrtc:google-webrtc` (1.0.32006) — real-time audio via WebRTC
- Ktor 2.3.12 (already present) — HTTP signaling server + client
- AndroidX Core, Compose, Room 2.6.1 (already present)

**Storage**: Room (call_log table for history + recording file paths); filesystem (AAC recording files in `{externalFilesDir}/Music/calls/`)

**Testing**: JUnit 4 + MockK 1.13.12 (unit tests); manual E2E on two devices

**Target Platform**: Android 11+ (minSdk 30, targetSdk 35); Tailscale network

**Project Type**: Mobile app (Android, single module)

**Performance Goals**:
- Call signaling complete < 2s
- Audio established < 5s from accept
- Round-trip audio latency < 200ms
- Recording write overhead < 5% CPU

**Constraints**:
- WebRTC `PeerConnectionFactory` on single dedicated thread
- Foreground service with `FOREGROUND_SERVICE_TYPE_MICROPHONE` (API 34+)
- Call recording legal compliance (recording indicator must be visible)
- No TURN server; Tailscale p2p only (Google STUN as emergency fallback)

**Scale/Scope**: 2 devices (p2p); single concurrent call

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Status | Notes |
|-----------|--------|-------|
| I. Offline-First | ⚠️ **GATE: Partial** | Calls are inherently real-time. Call initiation fails when offline. Call history + recordings stored locally (Room + filesystem) — this is acceptable since the spec acknowledges offline limitations. Violation justified: real-time voice cannot function without connectivity. |
| II. Privacy & Security | ✅ Pass | Media encrypted by Tailscale WireGuard. No central server. Recordings stored locally, never transmitted. Recording indicator provides notice. |
| III. Test-First | ✅ Pass | Tests required: CallViewModel, CallDao, CallSignalingManager, CallRecorder, LocalCallRepository. |
| IV. Modular Architecture | ✅ Pass | New files follow existing layering: `sync/`, `ui/screens/`, `data/local/entity/`, `data/model/`, `network/`. |
| V. Observability & Reliability | ✅ Pass | Call events logged via Logger. Call state via StateFlow. ICE restart on network loss. Signaling timeout 30s with 2 retries. |

**Gate Evaluation**: **PASS** — Offline-First violation justified (real-time audio cannot function offline); recordings/history stored locally satisfies partial compliance.

## Project Structure

### Documentation (this feature)

```text
specs/006-voice-call/
├── plan.md              # This file
├── research.md          # Phase 0 output — decisions, gaps, architecture constraints
├── data-model.md        # Phase 1 output — CallLogEntity, CallState, CallUiState, signaling messages
├── quickstart.md        # Phase 1 output — step-by-step validation guide
├── contracts/
│   └── signaling-protocol.md  # Phase 1 output — HTTP endpoint definitions
├── tasks.md             # Phase 2 output — 32 tasks across 5 phases
└── checklists/
    └── requirements.md  # Quality checklist — 39 items
```

### Source Code (new files)

```text
app/src/main/java/com/example/lovyn/
├── data/
│   ├── local/
│   │   ├── entity/CallLogEntity.kt       # Room entity for call history
│   │   └── dao/CallDao.kt                # DAO for call_log table
│   ├── model/CallModels.kt               # CallState, CallDirection, CallUiState, signaling DTOs
│   └── repository/LocalCallRepository.kt # Delete call (log + audio file)
├── network/
│   └── CallSignalingManager.kt           # HTTP client for offer/answer/ICE/hangup
├── sync/
│   ├── CallService.kt                    # Foreground service for active call lifecycle
│   ├── WebRTCManager.kt                  # PeerConnectionFactory, PeerConnection, audio track
│   └── CallRecorder.kt                   # MediaRecorder-based call recording
├── ui/
│   ├── CallActivity.kt                   # Full-screen singleTop activity
│   ├── screens/CallViewModel.kt          # Call state management
│   └── components/chat/
│       ├── IncomingCallScreen.kt         # Accept/reject composable
│       └── ActiveCallScreen.kt           # Mute, speaker, timer, end, recording indicator
├── notification/
│   └── NotificationHelper.kt             # (modify) Add "lovyn_call_channel"
└── di/
    └── AppModule.kt                      # (modify) Register CallDao, CallSignalingManager, etc.
```

### Source Code (modified files)

```text
app/src/main/java/com/example/lovyn/
├── sync/LovynSyncServer.kt               # Add /call/* POST handlers
├── ui/screens/PartnerProfileScreen.kt    # Add call history with playback + delete
├── ui/components/chat/ChatTopBar.kt      # Add call button
├── data/local/DatabaseProvider.kt        # Add MIGRATION_44_45
├── data/local/AppDatabase.kt             # Add CallDao, bump version to 45
└── data/local/RepositoryProvider.kt      # Add callDao, LocalCallRepository

app/src/main/AndroidManifest.xml          # Add permissions + CallService + CallActivity declarations
app/build.gradle.kts                      # Add webrtc dependency
gradle/libs.versions.toml                 # Add webrtc version/library entries
```

## Complexity Tracking

| New Dependency | Size Impact | Justification |
|----------------|-------------|---------------|
| `org.webrtc:google-webrtc` | ~2MB APK | Only viable real-time audio option for Android |
| Call recording (MediaRecorder) | ~200 LoC | Platform API; no dependency needed |
