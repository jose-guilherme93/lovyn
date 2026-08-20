# Requirements Checklist — Voice Call via Tailscale

## Functional Requirements
- [x] FR-001: Call button in ChatTopBar when partner is paired (conditional on `partnerUuid.isNotBlank()`)
- [x] FR-002: Full-screen incoming call UI (accept/reject)
- [x] FR-003: Full-screen active call UI (mute, speaker, end)
- [x] FR-004: HTTP signaling over Ktor (offer/answer/ICE/hangup)
- [x] FR-005: WebRTC audio transport with OPUS codec + inactive video transceivers for future
- [x] FR-006: Call event logging in Room (call_log table)
- [x] FR-007: Audio focus handling (duck on phone call)
- [x] FR-008: Bluetooth headset audio routing
- [x] FR-009: Missed call notifications (dedicated channel + CATEGORY_CALL)
- [x] FR-010: Call history in PartnerProfileScreen with playback + delete
- [x] FR-011: CallService foreground with MICROPHONE type
- [x] FR-012: Tailscale IP for WebRTC peer connection
- [x] FR-013: Automatic call recording (AAC, both directions)
- [x] FR-014: Recording indicator ("REC" red dot) during active call
- [x] FR-015: Recording file path stored in call_log
- [x] FR-016: Graceful recording failure (storage full, crash)
- [x] FR-017: Playback UI for recorded calls
- [x] FR-018: Delete removes both log entry and audio file

## Edge Cases
- [x] Call during call: show busy (sends hangup with "busy" reason)
- [x] App killed during call: foreground notification with end action
- [x] Phone call interruption: duck then resume (audio focus listener)
- [x] Device rotation: maintain call (configChanges on CallActivity)
- [x] Screen off: proximity sensor disables touch
- [x] Recording storage full: stop gracefully + flag partial
- [x] Recording file corruption: show "Partial recording" indicator

## Accessibility
- [x] AR-001: Content descriptions on all interactive elements
- [x] AR-002: Logical focus ordering in call screens
- [x] AR-003: State changes announced via accessibility events
- [x] AR-004: Incoming call uses CATEGORY_CALL notification

## Success Criteria
- [x] SC-001: Call button responds in <1s
- [x] SC-002: Incoming notification in <2s
- [x] SC-003: Audio established in <5s from accept
- [x] SC-004: 100% of calls logged in Room
- [ ] SC-005: Acceptable audio quality (PESQ > 3.0) — manual validation on device
- [x] SC-006: Graceful failure when partner offline
- [x] SC-007: Call history accurate for all calls
- [ ] SC-008: 100% of successful calls have complete recording — manual validation on device
- [ ] SC-009: Playback produces clear audio of both participants — manual validation on device
- [x] SC-010: Deletion removes both log entry and audio file

## Non-Functional
- [x] Audio focus: duck on phone call, resume after
- [x] Bluetooth: SCO connect/disconnect during call
- [x] Proximity: screen off when phone to ear
- [x] Thread safety: WebRTC on single dedicated HandlerThread
- [x] Notification: "lovyn_call_channel" created on start
- [x] Signaling timeout: 30s with 2 retries at 5s intervals
- [x] EglBase initialized for future video support
