# Feature Specification: Tailscale Connection & Pairing

**Feature Branch**: `013-tailscale-connection-pairing`

**Created**: 2026-06-23

**Status**: Draft

**Input**: User description: "verificar todo processo de conexão do tailscale embutido atráves de tailnetlib. atualmente há incosistẽncias no processo de obtenção do hostname em machines dentro da malha tailscale. é necessário verificar tudo a primeita tela do app mostra que o user precisa colocar o auth token. até aí está funcioandno, mas o app precisa lidar e conectar o user no tailscale corretamente. e depois o processo de pareamento deve ser limpo e fácl para o usuário. sem complicações. deve ser limpo e sem bugs e suave. verifique as inconsistências na tela de onborading para colocar nome email e data de nascimento etc"

---

## User Scenarios & Testing

### User Story 1 — Tailscale Auth & Connection (Priority: P1)

The user opens the app for the first time and sees a screen to enter a Tailscale auth key. After entering a valid key, the app connects to the Tailscale mesh automatically. The user sees a clear connection status indicator and their assigned Tailscale IP address.

**Why this priority**: Without reliable Tailscale connectivity, no pairing or communication between devices can happen. This is the foundational step that all other features depend on.

**Independent Test**: A fresh install with a valid auth key results in a "Connected" status showing the device's Tailscale IP within 30 seconds. No kernel permission errors appear in logs.

**Acceptance Scenarios**:

1. **Given** the user opens the app for the first time, **When** they see the initial screen, **Then** a prominent field for entering a Tailscale auth key is displayed with clear instructions on how to generate one
2. **Given** the user enters a valid auth key and taps "Connect", **When** the backend connects to the Tailscale mesh, **Then** the connection status transitions from "Connecting..." to "Connected" and the device's Tailscale IP is displayed
3. **Given** the user enters an invalid or expired auth key, **When** they tap "Connect", **Then** a clear error message is shown explaining the issue and suggesting the user generate a new key
4. **Given** the user is connected and the app is restarted, **When** the app initializes, **Then** it reuses the stored auth key and automatically reconnects without user interaction
5. **Given** the network is lost during an active connection, **When** the Tailscale connection drops, **Then** the app shows a "Disconnected" status and automatically retries once network is restored

---

### User Story 2 — Consistent Hostname in Tailscale Mesh (Priority: P1)

When a device connects to the Tailscale mesh, its hostname (display name in the Tailscale admin console and within the mesh) is stable, predictable, and uniquely identifies the device across reconnections.

**Why this priority**: Hostname inconsistencies cause pairing failures — if the device name changes between sessions, the partner cannot reliably identify or connect to it. This is currently broken and blocks reliable pairing.

**Independent Test**: After connecting to Tailscale, the device's hostname is the same every time it reconnects. The hostname matches what was configured by the user and does not change between app restarts.

**Acceptance Scenarios**:

1. **Given** the user has configured a hostname, **When** the device connects to the Tailscale mesh, **Then** the hostname reported via the Tailscale status API matches the configured value exactly
2. **Given** the device reconnects after a disconnect, **When** it rejoins the mesh, **Then** the hostname is identical to the previous session
3. **Given** the hostname contains spaces or special characters, **When** it is sanitized for Tailscale compatibility, **Then** the sanitization produces a valid, predictable result (lowercase, alphanumeric and hyphens only)
4. **Given** the hostname is empty, **When** the device connects, **Then** a sensible default is generated (e.g., based on device model or a random identifier)

---

### User Story 3 — Clean Onboarding Flow (Priority: P2)

After the Tailscale connection is established, the user is guided through a simple onboarding flow where they enter their name (display name), email, and optionally date of birth. This profile is stored locally and used during pairing to identify the user to their partner.

**Why this priority**: The onboarding populates the user's local profile that is shared during pairing. Without it, the partner sees an anonymous device instead of a named contact.

**Independent Test**: A first-time user completes the 3-step onboarding in under 2 minutes and sees their displayed name on the pairing screen.

**Acceptance Scenarios**:

1. **Given** the user has connected to Tailscale, **When** the onboarding screen appears, **Then** it asks for name (required), email (optional), and date of birth (optional) in a clean, step-by-step flow
2. **Given** the user skips email and date of birth, **When** they proceed, **Then** only the name is required — email and DOB are optional
3. **Given** the user enters and saves their profile, **When** they later view the settings screen, **Then** they can edit any field
4. **Given** the user completes onboarding, **When** they open the pairing screen, **Then** their display name is shown in the local device info

---

### User Story 4 — Clean Pairing Flow (Priority: P2)

After onboarding, the user pairs with their partner's device. The pairing flow is intuitive: one device generates a link or QR code, the other receives it. Pairing completes without manual IP or code entry.

**Why this priority**: Pairing is the core value proposition of the app. A smooth pairing experience directly determines whether users adopt the app.

**Independent Test**: Two devices connected to the same Tailscale mesh can pair within 15 seconds by scanning a QR code or opening a shared link. The paired status persists across app restarts.

**Acceptance Scenarios**:

1. **Given** both devices are connected to Tailscale, **When** one device shares a pairing request and the other accepts, **Then** the pairing completes and both show a "Paired" status
2. **Given** devices are already paired and the app restarts, **When** the connection re-establishes, **Then** the paired status is restored without re-pairing
3. **Given** a pairing attempt with an unreachable device, **When** the connection times out, **Then** the user sees a clear error with a retry button

---

### Edge Cases

- **Auth key expires while connected**: The app detects the disconnection and shows a prompt to enter a new key, without losing local data
- **Hostname collision**: Two devices on the same Tailscale mesh with the same hostname — the app appends a suffix to avoid conflicts
- **Onboarding interrupted**: If the user closes the app during onboarding, progress is saved and they resume from where they left off
- **First-time vs returning user**: A returning user (already connected and onboarded) skips directly to the main screen without re-entering auth key or profile info
- **Emulator vs physical device**: The connection flow handles the emulator's restricted kernel environment gracefully (userspace-only mode, no permission errors)

## Requirements

### Functional Requirements

- **FR-001**: System MUST establish a Tailscale connection using a user-provided auth key via the embedded tsnet library
- **FR-002**: System MUST operate entirely in userspace networking mode, never requiring kernel-level permissions (no netlink, no TUN device)
- **FR-003**: System MUST display real-time connection status (Disconnected / Connecting / Connected / Error)
- **FR-004**: System MUST persist the auth key and automatically reconnect on app restart without user intervention
- **FR-005**: System MUST detect network changes and automatically retry the Tailscale connection
- **FR-006**: System MUST generate a consistent, predictable hostname for the device in the Tailscale mesh (lowercase, alphanumeric + hyphens, max 63 chars)
- **FR-007**: System MUST allow the user to configure the device hostname displayed in the Tailscale mesh
- **FR-008**: System MUST provide an onboarding flow that collects the user's display name (required), email (optional), and date of birth (optional)
- **FR-009**: System MUST store the user profile locally and persist it across app restarts
- **FR-010**: System MUST display the user's display name and Tailscale IP on the pairing screen
- **FR-011**: System MUST detect auth key expiration or invalidity and surface a clear error to the user
- **FR-012**: System MUST NOT produce "permission denied" errors related to kernel networking on Android devices or emulators

### Key Entities

- **TailscaleConnection**: Represents the current state of the embedded Tailscale connection — status (disconnected/connecting/connected/error), local IP, hostname, auth key reference
- **UserProfile**: Local user profile — display name, email, date of birth, device hostname preference
- **Pairing**: Links two devices on the Tailscale mesh — paired device ID, display name, Tailscale IP, pairing timestamp, connection status

## Success Criteria

### Measurable Outcomes

- **SC-001**: Users can connect to the Tailscale mesh within 30 seconds of entering a valid auth key
- **SC-002**: The Tailscale connection is automatically restored within 10 seconds after network reconnection
- **SC-003**: The hostname reported in the Tailscale mesh is consistent across 10 consecutive connection/disconnection cycles
- **SC-004**: New users complete the onboarding flow in under 2 minutes
- **SC-005**: Pairing between two connected devices completes within 15 seconds
- **SC-006**: Zero "permission denied" errors in app logs related to kernel networking
- **SC-007**: 100% of connection initiations run without the hidden Thread constructor being a blocker (warning is acceptable, denial is not)

## Constitution Check

- **I. Offline-First**: ✅ Local profile storage via Room; Tailscale connection reconnects automatically when network is restored
- **II. Privacy & Security**: ✅ Auth key stored in encrypted storage; profile data stored locally only; email and DOB are optional
- **III. Test-First**: ⚠ Pending — tests must be written before implementation for all connection/onboarding/pairing flows
- **IV. Modular Architecture**: ✅ Connection logic in `sync/` (VpnTunnelManager, tsnetlib), profile in `data/`, onboarding in `ui/screens/`
- **V. Observability & Reliability**: ✅ Structured logging for connection state transitions; retry with backoff; error surfacing

## Assumptions

- Users have internet connectivity to reach the Tailscale coordination server
- Auth keys are generated by the user via the Tailscale admin console (https://login.tailscale.com)
- The embedded Tailscale library (tsnet) operates in userspace mode — no kernel TUN or netlink access required
- The hostname sanitization rule is: lowercase, alphanumeric and hyphens only, max 63 characters, no leading/trailing hyphens
- The onboarding profile is stored locally only and not sent to any external server
- The pairing protocol between two devices is already defined (handled by spec 012-simple-pairing-link)
- Date of birth collection is for display purposes only (e.g., showing age) and not used for identity verification
