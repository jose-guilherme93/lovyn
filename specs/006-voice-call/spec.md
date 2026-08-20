# Feature Specification: Chamada de Voz Peer-to-Peer via Tailscale

**Feature Branch**: `006-voice-call`

**Created**: 2026-06-12

**Status**: Draft

**Input**: Viability analysis for WhatsApp-style voice call button, using existing Tailscale p2p infrastructure.

## Clarifications

### Session 2026-06-12
- Q: Should this spec cover audio-only calls now, or also plan for audio+video? → A: Audio-only v1, but spec should include hooks/API design that anticipates video later.
- Q: What should be the signaling timeout and retry policy when the callee doesn't answer? → A: 30s timeout, 2 retries at 5s intervals.
- Q: What level of accessibility support should the call UI have? → A: Standard: content descriptions on all interactive elements, proper focus ordering, and state change announcements (calling, connected).
- Q: How long should call history be retained? → A: All calls are preserved (recorded + logged) forever inside partner profile, with option to delete individual calls. No auto-deletion.

## Scope

### In Scope
- Peer-to-peer audio calls between paired devices over Tailscale
- HTTP-based signaling via existing Ktor server
- WebRTC audio transport with OPUS codec
- Call history stored locally in Room, with recorded audio files
- Call recording: all calls are automatically recorded and stored as audio files
- Option to delete individual call records (log + audio file) from history
- In-call controls: mute, speakerphone, end call
- Missed call notifications
- Bluetooth headset support

### Out of Scope (v1)
- Video calls (WebRTC video transceivers, camera, rendering surface). However, the signaling protocol and PeerConnection API design must anticipate future video extension by initializing EglBase and configuring PeerConnection with inactive video transceivers.
- Conference/multi-party calls
- VoIP over cellular data (Tailscale-adjacent networks only)

## User Scenarios & Testing

### User Story 1 — Initiate & Receive Voice Calls (Priority: P1)

From the chat screen, the user can tap a phone icon to call their partner. The partner receives a full-screen incoming-call notification with accept/reject. Once answered, a real-time audio channel is established via WebRTC over the Tailscale p2p connection.

**Independent Test**: User A taps call button → User B sees incoming call screen → User B taps accept → bidirectional audio flows. Verify audio quality, latency, and that call can be ended from either side.

**Acceptance Scenarios**:
1. **Given** the user is in a chat with a paired partner, **When** they tap the call button in ChatTopBar, **Then** an outgoing call screen appears showing "Calling..." and the partner receives a notification
2. **Given** the partner's device receives an incoming call, **When** the app is in foreground, **Then** a full-screen incoming call UI appears with accept/reject buttons
3. **Given** the partner's device receives an incoming call, **When** the app is in background, **Then** a high-priority notification appears with accept/reject actions
4. **Given** the user accepts an incoming call, **When** the WebRTC connection is established, **Then** bidirectional audio flows through the earpiece/speaker and a call timer starts
5. **Given** an active call, **When** either user taps "End Call", **Then** the call ends on both sides and the call screen dismisses
6. **Given** an incoming call, **When** the user rejects or lets it timeout (30s with 2 retries at 5s intervals), **Then** the caller sees "No answer" and a missed call is logged

### User Story 2 — In-Call Controls & Recording (Priority: P1)

During an active call, the user can mute their microphone, toggle speakerphone, and end the call. Audio routing respects Bluetooth headsets. All calls are automatically recorded and saved as audio files accessible from the call history.

**Acceptance Scenarios** (additions):
1. **Given** an active call, **When** the call ends, **Then** an audio recording file is saved locally and linked to the CallLogEntity
2. **Given** a recorded call entry in history, **When** the user taps it, **Then** the audio plays back the call
3. **Given** a recorded call entry, **When** the user deletes it, **Then** both the log entry and the audio file are removed

**Acceptance Scenarios**:
1. **Given** an active call, **When** the user taps mute, **Then** the partner can no longer hear audio and a mute icon is displayed
2. **Given** an active call, **When** the user taps speakerphone, **Then** audio routes to the loudspeaker instead of the earpiece
3. **Given** an active call with a connected Bluetooth headset, **When** the user taps speakerphone, **Then** audio switches to loudspeaker
4. **Given** an active call, **When** the user taps "End Call", **Then** the call ends, resources are released, and the UI returns to the chat

### User Story 3 — Signaling & Connectivity (Priority: P1)

Call signaling (offer, answer, ICE candidates) flows over the existing Ktor HTTP endpoints. Tailscale provides direct p2p connectivity, eliminating the need for STUN/TURN servers in the ideal case.

**Acceptance Scenarios**:
1. **Given** both devices are on the same Tailscale network, **When** a call is initiated, **Then** signaling completes in under 2 seconds and the WebRTC peer connection establishes directly
2. **Given** the partner is offline, **When** a call is attempted, **Then** the caller sees "Partner unavailable" immediately
3. **Given** the network is interrupted during a call, **When** connectivity is restored within 15 seconds, **Then** the call reconnects automatically (ICE restart)
4. **Given** WebRTC cannot establish a direct p2p connection, **When** ICE gathering completes with no candidates, **Then** the call fails gracefully with "Unable to reach partner"

### User Story 4 — Call History (Priority: P2)

Call events are logged locally and visible in the partner profile screen.

**Acceptance Scenarios**:
1. **Given** a call has ended, **When** the user opens the partner's profile, **Then** they see a list of recent calls with date, duration, and direction (incoming/outgoing)
2. **Given** a missed call, **When** the user views call history, **Then** it is marked as missed

### User Story 5 — Audio Quality & Reliability (Priority: P2)

WebRTC's built-in audio processing (OPUS codec, AEC, AGC, NS) ensures acceptable quality even on variable connections.

**Acceptance Scenarios**:
1. **Given** an active call on a stable connection, **When** audio is transmitted, **Then** OPUS encoding at 32kbps provides clear speech with <200ms round-trip latency
2. **Given** an active call on a weak connection, **When** packet loss exceeds 10%, **Then** WebRTC's PLC (Packet Loss Concealment) masks the loss

## Edge Cases

- **Call during call**: If a second incoming call arrives, show "Partner is busy" to the new caller
- **App killed during call**: If the app is force-closed, the CallService foreground notification persists with "End Call" action; tapping it reopens the app and restores the in-call UI
- **Phone call interruption**: An incoming PSTN call triggers audio ducking; WebRTC automatically recovers after the phone call ends
- **Device rotated**: Call screen supports orientation changes without dropping the call
- **Screen off**: Call continues normally; proximity sensor disables touch input when phone is against the ear. Recording continues uninterrupted.
- **Recording privacy**: Since calls are automatically recorded, both users should be aware. The recording indicator MUST be visible during active calls. Recorded files are stored locally and never transmitted to third parties.
- **Recording file corruption**: If the recording file is corrupted or the process crashes mid-recording, the partial file is preserved and flagged in the UI with a "Partial recording" indicator
- **Storage full**: If device storage is critically low during a call, recording stops gracefully and the call log notes "Recording unavailable (storage)"

## Requirements

### Accessibility Requirements

- **AR-001**: All interactive elements in call screens (accept, reject, mute, speaker, end call) MUST have content descriptions for TalkBack
- **AR-002**: Focus ordering in call screens MUST follow logical reading order (top to bottom)
- **AR-003**: State changes (calling, connecting, connected, call ended) MUST be announced via accessibility events
- **AR-004**: Incoming call notification MUST use `setCategory(NotificationCompat.CATEGORY_CALL)` for proper accessibility handling

### Functional Requirements

- **FR-001**: System MUST provide a call button in ChatTopBar when partner is paired
- **FR-002**: System MUST display a full-screen incoming call UI (accept/reject) when a call offer is received
- **FR-003**: System MUST display a full-screen active call UI with mute, speakerphone, and end-call controls
- **FR-004**: System MUST exchange call signaling (offer, answer, ICE candidates) over the existing Ktor HTTP infrastructure
- **FR-005**: System MUST use WebRTC native (`org.webrtc.PeerConnection`) for audio transport with OPUS codec. The `PeerConnection` MUST be configured with both audio and inactive video transceivers, and `EglBase` MUST be initialized during setup, to enable future video extension without a protocol or architecture change.
- **FR-006**: System MUST log call events (start, end, duration, direction) in a local `call_log` table
- **FR-007**: System MUST handle audio focus correctly (duck on phone call, resume after)
- **FR-008**: System MUST support Bluetooth headset audio routing
- **FR-009**: System MUST show missed call notifications
- **FR-010**: System MUST show call history in PartnerProfileScreen with the ability to play back recorded calls and delete individual entries (log + audio file)
- **FR-011**: System MUST run audio processing in a foreground service with `FOREGROUND_SERVICE_TYPE_MICROPHONE`
- **FR-012**: System MUST use Tailscale IP/hostname for the WebRTC peer connection (no TURN server needed)
- **FR-013**: System MUST automatically record all calls (both directions) as audio files during the active call
- **FR-014**: System MUST show a visible recording indicator (e.g., red dot + "REC") during an active call
- **FR-015**: System MUST store the recording file path in the `call_log` table alongside the call metadata
- **FR-016**: System MUST handle recording failures gracefully (storage full, process crash) and flag partial/missing recordings in the UI
- **FR-017**: System MUST provide a playback UI for recorded calls in the call history
- **FR-018**: System MUST permanently delete both the call log entry and the audio file when the user deletes a call record

### Key Entities

- **CallState**: Enum — `IDLE`, `RINGING`, `CONNECTING`, `CONNECTED`, `ENDED`, `MISSED`, `REJECTED`. Tracks the lifecycle of a call.
- **CallLogEntity**: Room entity storing call history — `id`, `partnerUuid`, `direction` (INCOMING/OUTGOING), `state`, `startedAt`, `endedAt`, `durationSeconds`, `recordingFilePath`.
- **CallSignalingManager**: Class managing offer/answer/ICE exchange via HTTP POST to partner's `/call/*` endpoints.
- **WebRTCManager**: Class wrapping `PeerConnectionFactory`, `PeerConnection`, `AudioTrack`, `AudioSource` lifecycle, and `EglBase` initialization (for future video support).
- **CallRecorder**: Class handling audio capture of both call directions during an active call, writing to an AAC/OPUS file, and saving the file path on call end.

## Success Criteria

### Measurable Outcomes

- **SC-001**: Call button is tappable and initiates signaling within 1 second of user action
- **SC-002**: Incoming call notification appears on partner's device within 2 seconds of offer being sent
- **SC-003**: Bidirectional audio is established within 5 seconds of the callee accepting
- **SC-004**: 100% of call events are logged in Room with correct state transitions
- **SC-005**: Audio quality is acceptable (PESQ score > 3.0) on stable Wi-Fi/Tailscale connections
- **SC-006**: Call fails gracefully with user-visible message when partner is offline
- **SC-007**: Call history shows accurate duration and direction for all calls
- **SC-008**: 100% of successful calls have a corresponding recording file with complete audio
- **SC-009**: Playback of recorded calls produces clear, intelligible audio of both participants
- **SC-010**: Deletion of a call record removes both the log entry and the audio file from storage

## Assumptions

- WebRTC Android SDK (`org.webrtc:google-webrtc`) is available and compatible with the target SDK
- Tailscale provides a routable IP address allowing direct p2p connectivity without STUN/TURN
- The existing Pairing/auth token infrastructure can be reused for signaling auth
- Both devices are on the same Tailscale network or have direct connectivity
- Audio processing (AEC, AGC, NS) is handled by WebRTC's built-in audio processing module
- The app already has `RECORD_AUDIO` and `FOREGROUND_SERVICE_MICROPHONE` permissions declared
- Video calls are explicitly out of scope for v1; spec anticipates future video by initializing EglBase and adding inactive video transceivers

## Constitution Check

| Principle | Compliance | Notes |
|-----------|-----------|-------|
| I. Offline-First | ⚠️ Partial | Calls are inherently real-time; call init fails when offline. Call history is stored locally (Room). |
| II. Privacy & Security | ✅ Pass | Media encrypted in transit via Tailscale WireGuard. No central server. |
| III. Test-First | ✅ Pass | All new classes (WebRTCManager, CallSignalingManager, CallViewModel) require unit tests. |
| IV. Modular Architecture | ✅ Pass | New files follow existing layering: sync/, ui/screens/, data/local/entity/, data/model/. |
| V. Observability | ✅ Pass | Call events logged via existing Logger. Call state observable via StateFlow. |

## Complexity Tracking

| Dependency | Justification |
|-----------|--------------|
| `org.webrtc:google-webrtc` | Only viable option for real-time audio on Android; ~2MB APK impact accepted |
| Call recording | Mixing both audio directions and encoding to AAC/OPUS requires either MediaRecorder (platform) or custom AudioRecord + MediaCodec pipeline. Estimated ~200 lines for basic implementation. |

## Privacy & Legal Note

Automatic call recording may be subject to legal requirements in certain jurisdictions (one-party vs. two-party consent). The app MUST display a visible recording indicator during active calls to inform both participants. No transmission of recorded files occurs; they remain local to the recording device.
