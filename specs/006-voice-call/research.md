# Research: Chamada de Voz Peer-to-Peer via Tailscale

## Status: Complete

## Key Decisions

### Decision 1: WebRTC for audio transport

- **Decision**: Use WebRTC native Android SDK (`org.webrtc:google-webrtc`) for real-time audio.
- **Rationale**: WebRTC is the industry standard for VoIP. It provides:
  - OPUS audio codec (excellent quality at variable bitrates)
  - Built-in Acoustic Echo Cancellation (AEC)
  - Automatic Gain Control (AGC)
  - Noise Suppression (NS)
  - Packet Loss Concealment (PLC)
  - Adaptive jitter buffer
  - ICE framework for NAT traversal
- **Alternatives considered**:
  - Raw RTP/RTCP over UDP sockets — rejected: would require implementing jitter buffer, codec negotiation, echo cancellation from scratch
  - Ktor WebSocket + custom audio framing — rejected: WebSocket adds overhead; no built-in audio processing
  - LinPhone/SIP stack — rejected: heavy, designed for SIP registration; overkill for p2p

### Decision 2: HTTP signaling via existing Ktor server

- **Decision**: Reuse the existing Ktor embedded server for call signaling (offer, answer, ICE candidates) over HTTP POST.
- **Rationale**: The existing pairing and auth infrastructure already provides:
  - Mutual authentication via X-Pairing-Token
  - Address resolution (partnerIp / partnerAddress)
  - Bidirectional HTTP communication
  - Port 8080 is already open and whitelisted
- **Alternatives considered**:
  - WebSocket signaling — rejected: adds complexity (upgrade handshake, reconnection); no benefit for infrequent signaling messages
  - Separate signaling channel (MQTT, Firebase) — rejected: introduces external dependency; violates p2p principle
  - Tailscale Funnel — rejected: requires public DNS; unnecessary for p2p

### Decision 1a: Video-ready architecture despite audio-only v1

- **Decision**: Initialize `EglBase` during WebRTC startup and configure `PeerConnection` with both audio and inactive video transceivers, even though v1 is audio-only.
- **Rationale**: Adding video later requires no architectural changes if `EglBase` and transceivers are already set up. Without this, adding video would require a migration path for existing PeerConnections, signaling protocol versioning, and potential schema changes. The incremental cost at v1 is negligible (~10 lines of code).
- **Alternatives considered**:
  - Audio-only PeerConnection — rejected: requires breaking change to add video later; would need protocol version negotiation
  - Separate video spec — rejected: same PeerConnection, same signaling; splitting adds coordination overhead

### Decision 3: New CallService foreground service

- **Decision**: Create a new `CallService` foreground service with `FOREGROUND_SERVICE_TYPE_MICROPHONE` for active call lifecycle.
- **Rationale**: Android requires foreground service for microphone access in background. Keeping it separate from `ConnectivityService` avoids coupling (sync server is long-lived; call service is ephemeral).
- **Alternatives considered**:
  - Extend ConnectivityService — rejected: would mix concerns (sync vs. calls); connectivity restart would drop calls
  - WorkManager — rejected: not suitable for real-time audio (latency, scheduling overhead)
  - Bound service — rejected: doesn't survive process death

### Decision 4: Tailscale as primary ICE candidate (no TURN)

- **Decision**: Configure WebRTC with only the partner's Tailscale IP as ICE candidate. No STUN/TURN servers configured.
- **Rationale**: Tailscale creates a direct WireGuard tunnel between devices, providing a routable IP. STUN/TURN would add unnecessary latency and third-party dependency.
- **Fallback**: If ICE fails with Tailscale IP only, add Google's public STUN server (`stun:stun.l.google.com:19302`) as a backup ICE candidate.
- **Alternatives considered**:
  - TURN server (coturn) self-hosted — rejected: operational overhead, violates p2p principle
  - No ICE fallback — rejected: may fail on some network topologies

### Decision 4a: Automatic call recording

- **Decision**: All calls are automatically recorded to AAC files using Android's `MediaRecorder` with `AudioSource.VOICE_COMMUNICATION`, capturing both local mic and remote audio through the WebRTC audio pipeline.
- **Rationale**: The user explicitly requires recording. `MediaRecorder` is the simplest Android API for encoding compressed audio; it supports AAC in MP4 containers with built-in encoding. No additional library needed.
- **Recording storage**: Files stored in app-specific external files directory (`context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)/calls/`). One file per call, named `call_<uuid>.aac`.
- **Privacy**: A visible "REC" indicator (red dot + "Recording") is shown during active calls. Recordings are local-only; never uploaded or synced.
- **Alternatives considered**:
  - Raw PCM + custom encoding — rejected: unnecessary complexity; MediaRecorder handles encoding
  - WebRTC `AudioSink` + manual mix — rejected: requires audio mixing logic; MediaRecorder captures both directions via platform routing
  - No recording — rejected: explicit user requirement

### Decision 5: Call log stored in Room

- **Decision**: Store call history in a new `call_log` Room table with `CallLogEntity`.
- **Rationale**: Room is the single source of truth. Call history should persist across app restarts and be queryable for UI display.
- **Alternatives considered**:
  - In-memory only — rejected: call history lost on restart
  - SharedPreferences — rejected: not queryable, no structure
  - Analytics-only logging — rejected: user needs to see their call history

## Gaps Discovered in Research

| Gap | Severity | Fix Required |
|-----|----------|-------------|
| No call recording implementation | HIGH | Add MediaRecorder-based recording in CallService; add recordingFilePath to CallLogEntity; add playback UI |
| Recording indicator not designed | MEDIUM | Add "REC" indicator to ActiveCallScreen |
| Storage cleanup not defined | LOW | User-initiated deletion via call history; no auto-cleanup |
| No WebRTC library dependency | HIGH | Add `org.webrtc:google-webrtc` to libs.versions.toml |
| `MODIFY_AUDIO_SETTINGS` permission missing | MEDIUM | Add to AndroidManifest.xml |
| No audio focus handling | MEDIUM | Implement `AudioManager.requestAudioFocus()` in CallService |
| No WebRTC EGL context setup | MEDIUM | Initialize `EglBase` for video (even if audio-only initially) |
| Proximity sensor handling | LOW | Add `PROXIMITY_SCREEN_OFF_WAKE_LOCK` for active calls |
| Bluetooth SCO not configured | LOW | `AudioManager.startBluetoothSco()` for BT headsets |
| No CallService notification channel declared | MEDIUM | Add "lovyn_call_channel" to NotificationHelper |
| Auto-answer timeout not defined | LOW | 30s timeout with 2 retries at 5s intervals (total ~40s before missed) |
| ICE restart on network change not implemented | MEDIUM | Listen to ConnectivityManager callbacks during call |
| Call state sync between devices | LOW | Optional: sync call state via existing `/status_update` endpoint |

## Architecture Constraints

- WebRTC `PeerConnectionFactory` must be initialized on a single dedicated thread (not main thread, not IO pool)
- Audio routing changes must happen on the same thread as `PeerConnection` operations
- `CallService` must run with `FOREGROUND_SERVICE_TYPE_MICROPHONE` (API 34+) and `FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE` (for Bluetooth)
- All HTTP signaling calls use the existing Ktor client with `X-Pairing-Token` header
- WebRTC audio processing (AEC/AGC/NS) must use `AudioProcessingFactory` or built-in defaults
- Call notifications must use a separate channel ("lovyn_call_channel") for user control
