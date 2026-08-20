# Spec: Connection Resilience & TLS

- **Status**: `Proposed`
- **Author**: `AI Agent (speckit.specify)`
- **Created Date**: `2026-06-16`
- **Last Updated**: `2026-06-16`

---

## Goal & Context

The Lovyn app uses a direct peer-to-peer HTTP connection that currently relies on both devices being on the same local network or connected via Tailscale. This has two critical limitations:

1. **No mobile/cellular connectivity**: When partners are on 3G/4G, they are behind carrier-grade NAT (CGNAT) and cannot establish a direct connection. The app effectively stops working.
2. **No transport encryption**: All HTTP traffic is cleartext (`usesCleartextTraffic="true"`), exposing messages, location, and media to anyone on the network.

Additionally, WebRTC voice calls use only a STUN server — without NAT traversal, calls fail when both parties are behind symmetric NAT (common on mobile networks). The incoming call experience is also minimal, lacking phone-like ringing behavior (ringtone, vibration, proximity sensor).

This specification defines requirements to make the connection work reliably over any network (including 3G/4G) via an embedded VPN mesh, secure all traffic with TLS, and deliver a phone-call-quality incoming call experience.

---

## Clarifications

### Session 2026-06-16

- Q: How should NAT traversal be handled for 3G/4G connectivity? → A: Via an embedded VPN mesh (Tailscale SDK). Both devices join a private mesh that provides direct P2P connectivity over any network without external servers.
- Q: How should TLS certificates be managed between two P2P devices? → A: Self-signed certificates. During pairing, each device generates a keypair and shares its public certificate over the existing pairing channel. The pairing token authenticates the certificate exchange.
- Q: Are external relay or TURN servers needed? → A: No. The VPN mesh handles NAT traversal for both HTTP messaging and WebRTC calls. No external infrastructure is required.
- Q: How should simultaneous call initiation (both partners calling each other) be handled? → A: Collision resolution — one call wins automatically based on device UUID ordering, the other device cancels its outgoing call and shows the incoming call instead.

---

## User Stories & Requirements

### User Story 1: Reliable Connection Over Any Network

As a user, I want the app to work seamlessly whether I am on Wi-Fi, 3G, or 4G, without needing to configure VPNs manually.

**Acceptance Scenarios**:

1. **Given** partner A is on Wi-Fi and partner B is on 4G, **When** the app starts, **Then** the VPN tunnel establishes automatically and both see each other as online within 15 seconds.
2. **Given** both partners are on different cellular networks, **When** A sends a message, **Then** B receives it within 30 seconds.
3. **Given** a partner moves from Wi-Fi to 4G (network handoff), **When** the VPN tunnel drops, **Then** it re-establishes automatically within 15 seconds without data loss.
4. **Given** neither partner has any network connectivity (airplane mode), **When** they send a message, **Then** it is queued locally and delivered when the VPN tunnel is restored.

### User Story 2: Secure Encrypted Communication

As a user, I want my messages, location, and media to be encrypted in transit, so that no one on the network can read them.

**Acceptance Scenarios**:

1. **Given** partner A sends a message to partner B, **When** it traverses the network, **Then** the HTTP payload is encrypted with TLS and cannot be read by intermediaries.
2. **Given** a device intercepts the network traffic between partners, **When** they inspect the packets, **Then** they see only encrypted TLS data, not plaintext HTTP.
3. **Given** a partner's device connects to the paired device over TLS, **When** the TLS handshake completes, **Then** the certificate is verified against the pinned certificate exchanged during pairing.
4. **Given** the pairing certificate is revoked or mismatched, **When** a connection is attempted, **Then** it is rejected and the user is notified of a potential security issue.

### User Story 3: Phone-like Incoming Call Experience

As a user, I want incoming voice calls from my partner to behave like regular phone calls — ringing, vibrating, and working intuitively with the phone's sensors.

**Acceptance Scenarios**:

1. **Given** partner A calls partner B, **When** B's device receives the call, **Then** it plays a ringtone, vibrates, and shows a full-screen incoming call UI.
2. **Given** B's device is ringing and B raises it to their ear, **When** the proximity sensor triggers, **Then** the screen turns off to prevent accidental touches.
3. **Given** B's device is ringing and B lowers it from their ear, **When** the proximity sensor clears, **Then** the screen turns back on with the call UI.
4. **Given** B's phone is in silent or do-not-disturb mode, **When** an incoming call arrives, **Then** it respects the device's current ringer mode (silent = no ring, vibrate = vibrate only).
5. **Given** B is using another app when a call arrives, **When** the incoming call triggers, **Then** it appears as a high-priority notification or full-screen intent (depending on Android version) with answer and decline actions.

### User Story 4: Reliable Voice Calls Over Any Network

As a user, I want voice calls to connect reliably even when both partners are on mobile data, without needing to configure anything extra.

**Acceptance Scenarios**:

1. **Given** partner A calls partner B, **When** both are on 4G, **Then** the call connects within 10 seconds over the VPN tunnel.
2. **Given** a call is in progress and one partner moves from Wi-Fi to 4G, **When** the network changes, **Then** the call does not drop (VPN tunnel + ICE restart re-establishes the connection).

### Edge Cases

- **Both partners on different CGNAT networks**: The VPN mesh handles NAT traversal transparently — no relay or TURN needed.
- **VPN tunnel fails to establish**: The app should retry with exponential backoff and show a "connecting" indicator. If the tunnel cannot be established after 30 seconds, display a "VPN unavailable — check your internet connection" message.
- **One device has no internet**: Messages are queued locally and delivered when both devices have connectivity and the VPN tunnel is re-established.
- **Certificate expires**: Self-signed certificates should have a long validity (e.g., 5 years) with a renewal mechanism during re-pairing.
- **Man-in-the-middle during pairing**: The pairing code is short (6-8 alphanumeric characters). If an attacker intercepts the initial pairing, they could inject their own certificate. Acceptable for a couples app with physical pairing; users should verify codes in person. The VPN tunnel provides a secondary encryption layer even if TLS is compromised.
- **TLS overhead on low-bandwidth networks**: TLS 1.3 session resumption should be used to minimize handshake overhead on slow 3G connections.
- **VPN SDK requires updates**: The embedded VPN SDK may need version updates. The app should handle SDK migration gracefully without losing pairing state.
- **Call collision (both call simultaneously)**: Based on device UUID ordering, one call wins and the other is converted to an incoming call notification on the losing device. The losing device cancels its outgoing call UI and shows the incoming call instead.

## Requirements

### Functional Requirements

- **FR-001**: The system MUST establish and maintain a persistent VPN mesh tunnel between both devices using an embedded VPN SDK, enabling P2P connectivity over any network (Wi-Fi, 3G, 4G) without external servers.
- **FR-002**: The VPN tunnel MUST be automatically established when the app starts and kept alive in the background via the existing foreground service (ConnectivityService).
- **FR-003**: The system MUST automatically re-establish the VPN tunnel within 15 seconds after a network handoff (Wi-Fi ↔ cellular) or temporary disconnection.
- **FR-004**: All HTTP API communication between devices MUST use TLS 1.2 or higher, with no cleartext HTTP fallback for production traffic.
- **FR-005**: During pairing, each device MUST generate a self-signed TLS certificate and exchange the public certificate with the partner, authenticated via the pairing code/token.
- **FR-006**: The system MUST pin the partner's TLS certificate on each device, rejecting connections that present an untrusted certificate.
- **FR-007**: The system MUST support an automatic re-pairing certificate renewal flow if a certificate mismatch is detected (prompting user confirmation).
- **FR-008**: WebRTC voice calls MUST route audio over the VPN mesh tunnel, which provides a direct P2P path without needing external STUN/TURN servers.
- **FR-009**: The system MUST handle VPN mesh reconnection during an active call (ICE restart) without dropping the call, ensuring audio continues over the re-established tunnel.
- **FR-010**: Incoming calls MUST trigger a full-screen incoming call UI with ringtone, vibration pattern, answer button, and decline button.
- **FR-011**: The call ringtone MUST respect the device's ringer mode (normal, vibrate-only, silent) and current media volume settings.
- **FR-012**: The call screen MUST use the proximity sensor to turn off the display when the device is held to the ear and turn it back on when pulled away.
- **FR-013**: When switching between Wi-Fi and mobile data during a call, the system MUST perform an ICE restart to re-establish the connection over the VPN tunnel without dropping the call.
- **FR-014**: The VPN mesh tunnel MUST support persistent bidirectional messaging — messages sent from either device are immediately delivered to the paired device over the tunnel.
- **FR-015**: The system MUST queue messages locally if the VPN tunnel is unavailable, and deliver them when the tunnel is restored.

### Key Entities

- **VPNMeshTunnel**: The embedded VPN tunnel that connects both devices. Provides a virtual network interface (e.g., Tailscale-assigned IP) over which all app communication flows. Handles NAT traversal, encryption, and reconnection automatically. Lifecycle tied to the foreground ConnectivityService.
- **DeviceCertificate**: A self-signed X.509 certificate generated on each device during pairing. Contains the device's public key and is identified by the device UUID. Used for TLS mutual authentication over the VPN tunnel.
- **PinnedCertStore**: Local storage of the partner's public certificate, used to verify TLS connections. Re-pinning is authenticated via the existing pairing channel.
- **CallRingingState**: Tracks the state of an incoming call for the ringing UI — RINGING, ANSWERED, DECLINED, TIMED_OUT. Controls ringtone, vibration, proximity sensor, and notification behavior.

## Success Criteria

### Measurable Outcomes

- **SC-001**: Messages sent over 3G/4G (both parties) are delivered within 30 seconds at least 95% of the time.
- **SC-002**: Connection re-establishes automatically within 30 seconds after a network handoff (Wi-Fi ↔ cellular) with zero manual intervention.
- **SC-003**: Voice calls connect within 10 seconds over 4G at least 90% of the time.
- **SC-004**: All inter-device HTTP traffic is TLS-encrypted — zero cleartext requests in production.
- **SC-005**: Incoming call UI appears within 2 seconds of the partner initiating a call, with ringtone and vibration starting simultaneously.
- **SC-006**: Proximity sensor correctly turns screen off/on during calls in at least 98% of usage sessions.
- **SC-007**: VPN tunnel re-establishes within 15 seconds after a network disconnection at least 95% of the time.
- **SC-008**: No call drops during network handoff when VPN tunnel + ICE restart is triggered (verified in 100 test iterations across Wi-Fi ↔ 4G transitions).
- **SC-009**: Certificate pinning rejects connections with mismatched certificates — zero false accepts in testing.

## Assumptions

- An embedded VPN SDK (e.g., Tailscale) is integrated into the app. It manages NAT traversal, encryption at the tunnel level, and provides a virtual network interface for all app communication.
- The VPN tunnel is automatically established when the app starts (via ConnectivityService) and does not require user interaction or manual configuration.
- No external relay server or TURN server is needed — the VPN mesh provides direct P2P connectivity over any network.
- TLS certificates are self-signed. The pairing process (physical code exchange) provides out-of-band trust for the initial certificate exchange. TLS is an additional encryption layer on top of the VPN tunnel (defense-in-depth).
- The VPN tunnel introduces minimal latency overhead (under 50ms) and is not a bottleneck for message delivery or call audio.
- ICE restart for network handoff uses the VPN tunnel's virtual network interface — no external STUN/TURN servers are required.
- The incoming call UI uses the platform's full-screen intent mechanism to display the call screen over other apps, with appropriate permissions for the target Android version.
