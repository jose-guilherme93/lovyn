# Signaling Protocol: Voice Call

## Overview

Call signaling uses HTTP POST requests over the existing Ktor embedded server (port 8080). All requests include the `X-Pairing-Token` header for authentication. The protocol follows a standard WebRTC offer/answer/ICE pattern.

## Endpoints

### POST `/call/offer`

Sent by the caller to initiate a call.

**Request Headers**:
```
X-Pairing-Token: <token>
Content-Type: application/json
```

**Request Body**:
```json
{
    "sessionDescription": "v=0\r\no=- ...",
    "type": "offer"
}
```

**Response**:
```json
{
    "result": "ok"
}
```

**Behavior**:
1. Validate the pairing token
2. Store the offer in an in-memory map (keyed by caller UUID)
3. If the callee's app is in foreground, show incoming call UI
4. If the app is in background, show a high-priority notification
5. Return `{"result":"ok"}` immediately (don't block on user action)

### POST `/call/answer`

Sent by the callee when they accept the call.

**Request Body**:
```json
{
    "sessionDescription": "v=0\r\no=- ...",
    "type": "answer"
}
```

**Response**:
```json
{
    "result": "ok"
}
```

**Behavior**:
1. Validate the pairing token
2. Forward the answer SDP to the caller's pending WebRTC connection
3. Return `{"result":"ok"}`

### POST `/call/ice_candidate`

Sent by either side to exchange ICE candidates.

**Request Body**:
```json
{
    "sdp": "candidate:1 1 UDP 2122252543 ...",
    "sdpMid": "0",
    "sdpMLineIndex": 0
}
```

**Response**:
```json
{
    "result": "ok"
}
```

**Behavior**:
1. Validate the pairing token
2. Add the ICE candidate to the corresponding `PeerConnection`
3. Return `{"result":"ok"}`

### POST `/call/hangup`

Sent by either side to end the call.

**Request Body**:
```json
{
    "callId": "uuid-of-call"
}
```

**Response**:
```json
{
    "result": "ok"
}
```

**Behavior**:
1. Validate the pairing token
2. Close the corresponding `PeerConnection`
3. Stop the `CallService`
4. Update `CallLogEntity` with end time and duration

## Call Flow

```
CALLER                          CALLEE
  |                               |
  |-- POST /call/offer ---------->|  1. Caller sends SDP offer
  |                               |  2. Callee shows incoming call UI
  |                               |
  |<-- POST /call/answer ---------|  3. Callee accepts, sends SDP answer
  |                               |
  |-- POST /call/ice_candidate -->|  4. Both sides exchange ICE candidates
  |<-- POST /call/ice_candidate --|
  |                               |
  |  === WebRTC P2P Audio ====== |  5. PeerConnection established
  |  (direct over Tailscale IP)   |
  |                               |
  |-- POST /call/hangup -------->|  6. Either side ends call
  |<-- POST /call/hangup ---------|
  |                               |
```

## Error Handling

| Situation | Response | Behavior |
|-----------|----------|----------|
| Invalid pairing token | HTTP 401 | Drop the request, log warning |
| No pending call for ICE candidate | HTTP 404 | Log and ignore stale candidate |
| Call offer while another call is active | HTTP 409 | Return "busy", show "Partner is busy" to caller |
| Signaling timeout (>30s without answer) | HTTP 408 | Callee marks as MISSED; Caller sees "No answer" |
| Network error during signaling | N/A | Caller shows "Partner unreachable" |
