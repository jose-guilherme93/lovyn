# Feature Specification: Simple Pairing Link

**Feature Branch**: `012-simple-pairing-link`

**Created**: 2026-06-16

**Status**: Draft

**Input**: User description: "a conexão entre os dois parceiros do casal deve ser bem simples. como a conexão é feita via tailscale, o dispositivo que gerar o link já manda o seu endereço ip tailscale, e assim que o outro dipositivo receber o link com as informações, manda o seu número ip tailscale e a conexão já é feita."

---

## Clarifications

### Session 2026-06-16

- Q: Should the generated pairing link be valid for a single pairing attempt only, or reusable? → A: Single-use — link becomes invalid after first successful pairing. Re-sharing required for re-pairing.
- Q: When the receiving device opens a pairing link, should pairing start automatically or show a confirmation dialog? → A: Confirmation dialog — app shows "Conectar com [nome do parceiro]?" with Confirm/Cancel before initiating the handshake.
- Q: What should happen when the pairing handshake HTTP request times out? → A: Show error with retry button — no automatic retry, user decides when to retry.
- Q: If an already-paired device accepts a new pairing link, what happens to existing local data? → A: Confirm and clear — warning dialog that re-pairing will delete all data, then wipe and proceed on confirmation.

## User Scenarios & Testing

### User Story 1 — Share and Connect via Smart Link (Priority: P1)

A user generates a shareable link that bundles their pairing code and Tailscale address into a single tap-to-share action. Their partner opens that link and the app automatically completes the pairing — no manual typing of IP addresses or pairing codes.

**Why this priority**: The current pairing flow requires users to manually copy a pairing code, separately communicate their Tailscale address (hostname or IP), and have their partner type both into text fields. This is error-prone, confusing for non-technical users, and the primary barrier to getting started with the app.

**Independent Test**: A fresh install user taps "Share Link" on the pairing screen, sends it to their partner (via clipboard or share sheet), and the partner's device, on opening the link, initiates pairing and shows a "connected" status within 15 seconds — without any text input.

**Acceptance Scenarios**:

1. **Given** a user opens the Lovyn app after installation, **When** they view the pairing screen, **Then** they see their pairing code displayed alongside a "Compartilhar Link" (Share Link) button
2. **Given** the user taps "Compartilhar Link", **When** the share action triggers, **Then** a link containing the user's pairing code and automatic connection info is generated and presented via the device's standard share sheet and also copied to clipboard
3. **Given** the partner opens the shared link on their device with Lovyn installed, **When** the app intercepts the link, **Then** the app extracts the connection info and shows a confirmation dialog ("Conectar com [nome do parceiro]?") — on confirm, it initiates the pairing handshake without requiring any manual text entry
4. **Given** the pairing handshake completes successfully, **When** both devices exchange their certificates and pairing tokens, **Then** both users see a "Conectado" (Connected) status and can immediately use the app's features
5. **Given** the partner does not have Lovyn installed, **When** they open the shared link, **Then** it leads them to the appropriate app store page to install the app

---

### User Story 2 — QR Code Pairing (Priority: P2)

A user displays their pairing info as a QR code on screen. Their partner scans it with the app's built-in scanner, and the pairing completes automatically.

**Why this priority**: QR code pairing is the most intuitive method when both partners are physically together. It eliminates all friction — no sharing, no copy-paste, no typing. This is especially valuable during initial setup when both users are in the same room.

**Independent Test**: A user taps "Mostrar QR Code" on the pairing screen, and their partner taps "Escanear QR Code" on their device. Scanning the QR code triggers pairing and shows connected status within 10 seconds — no text input, no clipboard, no share sheet.

**Acceptance Scenarios**:

1. **Given** a user is on the pairing screen, **When** they tap "Mostrar QR Code", **Then** a QR code is displayed on screen containing their pairing code and Tailscale address, large enough for another device to scan from a natural distance
2. **Given** a user taps "Escanear QR Code" on the pairing screen, **When** the camera opens and scans a valid Lovyn pairing QR code, **Then** the app automatically extracts the connection info and initiates the pairing handshake
3. **Given** a user scans an invalid or expired QR code, **When** the code cannot be parsed, **Then** a clear error message is shown and the user can retry
4. **Given** the scanning completes and pairing succeeds, **When** the handshake finishes, **Then** both users see connected status immediately

---

### User Story 3 — Manual Pairing Fallback (Priority: P3)

Users who cannot use the smart link or QR code (e.g., devices without cameras, accessibility needs, long-distance initial setup) can still pair by manually entering the pairing code and Tailscale address.

**Why this priority**: The existing manual flow still works and provides a safety net. Maintaining it requires no additional work beyond keeping the existing UI code.

**Independent Test**: A user manually types their partner's pairing code and Tailscale IP into the pairing fields and taps "Validar e Conectar" — the pairing completes as it does today.

**Acceptance Scenarios**:

1. **Given** a user is on the pairing screen, **When** they choose not to use the link or QR options, **Then** the existing manual text fields for pairing code and Tailscale address are still available
2. **Given** a user enters a valid pairing code and Tailscale address manually, **When** they tap "Validar e Conectar", **Then** the pairing proceeds exactly as it does today

---

### Edge Cases

- **Link opened on a device that is already paired**: The app shows a warning dialog: "Isso irá apagar todo o histórico de conversas, mídia e configurações. Deseja continuar?" On confirm, wipe all local data and proceed with new pairing. On cancel, ignore the link
- **Used link opened again after successful pairing**: Since links are single-use, the sender's sync server rejects the request. The receiving device shows "Link já utilizado — peça ao seu parceiro um novo link"
- **Link opened but the pairing code has expired/regenerated**: The app should try the pairing request; if rejected, notify the user that the code is no longer valid and ask the partner to generate a new link
- **Both users generate links simultaneously**: The standard pairing handshake already handles this — the first request received establishes the pairing, the second is rejected and the user is informed that their partner already initiated pairing
- **QR code scanned from a screenshot or another screen**: The QR code should still work as long as it encodes valid info — the content, not the source, determines validity
- **Share sheet fails or no apps available**: The clipboard fallback ensures the link text is always available even if the share sheet has no targets
- **Link shared via messaging app loses formatting**: The deep link format should use URL-safe encoding without line breaks or special formatting that could be corrupted by text messaging
- **Device's Tailscale IP changes after link generation**: The link captures the IP at the moment of generation. If the IP changes, the pairing request will fail and the user should be prompted to generate a fresh link
- **Deep link scheme conflicts with another app**: If another app registers for the `lovyn://` scheme, the system disambiguation dialog appears — the user selects Lovyn

## Requirements

### Functional Requirements

- **FR-001**: The system MUST generate a single-use shareable deep link that encodes the device's pairing code and Tailscale address, invalidating it after the first successful pairing handshake, enabling the receiving device to initiate pairing without manual text entry
- **FR-002**: The pairing screen MUST display a "Compartilhar Link" (Share Link) button that generates the link and opens the standard Android share sheet, with the link also copied to the system clipboard as a fallback
- **FR-003**: The system MUST register a deep link handler for the pairing link URI pattern that, when opened, extracts the pairing info, shows a confirmation dialog with the sender's name, and initiates the pairing handshake only after user confirmation
- **FR-004**: The pairing screen MUST display a "Mostrar QR Code" option that renders the same pairing info as a QR code on screen
- **FR-005**: The pairing screen MUST provide an "Escanear QR Code" option that opens the device camera and scans for a valid Lovyn pairing QR code, automatically initiating the pairing handshake on successful scan
- **FR-006**: When a pairing link is opened or a QR code scanned, the receiving device MUST send back its own pairing code and Tailscale address to the sender, achieving the two-way exchange described by the user
- **FR-007**: The existing manual pairing input fields MUST remain available as a fallback for users who cannot use the link or QR methods
- **FR-008**: If the deep link is opened on a device without Lovyn installed, the system MUST redirect to the app's store listing so the user can install the app first
- **FR-009**: The pairing link MUST be generated dynamically at the moment the user taps "Share" — it must contain the current pairing code and current Tailscale address, ensuring the info is fresh
- **FR-010**: If the pairing handshake fails (wrong code, unreachable device, IP changed, or timeout), the system MUST show a meaningful error message and offer a "Tentar novamente" (Retry) button and a "Gerar novo link" (Generate new link) option — no automatic retries
- **FR-011**: The system MUST protect the pairing link content so that only the intended recipient (someone who knows the pairing code) can complete the pairing — the link itself does not bypass the pairing code security
- **FR-012**: The QR code scanner MUST use a viewfinder overlay with clear guidance and work under typical indoor lighting conditions

### Key Entities

- **PairingLink**: A single-use URI that encodes one device's pairing code and Tailscale address. Generated on demand, consumed by the receiving device. Invalidated after the first successful pairing handshake. Contains sufficient information for the receiving device to locate and authenticate the sender.
- **PairingQRCode**: A visual QR code encoding the same information as the PairingLink, rendered on screen for the partner to scan using the device camera.
- **PairingHandshake**: The two-way HTTP exchange between devices initiated when the receiving device opens a PairingLink or scans a PairingQRCode. The receiving device sends its own pairing code and Tailscale address to the sender's sync server, and the sender responds with confirmation and certificate data.

## Success Criteria

### Measurable Outcomes

- **SC-001**: A new user can complete pairing using the smart link method in under 30 seconds from first opening the app — measured from "Share Link" tap to "Connected" status
- **SC-002**: QR code pairing completes in under 15 seconds from scanning to connected status, with zero manual text input
- **SC-003**: At least 90% of pairing attempts using the smart link or QR code succeed on the first attempt without requiring fallback to manual input
- **SC-004**: The shareable link is successfully generated and shared (via any method — clipboard, messaging app, etc.) within 1 second of the user tapping "Share Link"
- **SC-005**: The QR code scanner successfully reads a valid Lovyn QR code on the first attempt in at least 95% of typical indoor lighting conditions
- **SC-006**: When a pairing link is opened or a QR code scanned, the receiving device sends its own info back to the sender within 5 seconds, completing the two-way exchange
- **SC-007**: User error rate for pairing drops by at least 80% compared to the current manual-entry flow (measured by failed pairing attempts vs successful pairings)

## Assumptions

- The existing deep link scheme (`lovyn://`) is already registered in the AndroidManifest and works for in-app navigation — it will be extended to support the pairing deep link pattern
- Both devices have Tailscale installed and the VPN tunnel is active, providing the Tailscale IP (100.x.x.x range) that will be embedded in the link
- The existing pairing HTTP handshake (POST `/pair/request` on port 8443/8080) will be reused — only the initial link generation and automated request-triggering are new
- The existing pairing code format (`LOV-XXX-XXX`) remains unchanged; it is still the authentication mechanism — the link embeds it but does not replace it
- QR code generation will use a standard QR code library — no custom QR format is needed since the content is just the pairing link URI
- The QR code scanner will use the device camera via standard Android camera APIs — no third-party barcode scanner SDK is required
- The smart link and QR code are optional supplements to the existing manual flow, not replacements — the manual entry fields stay for backwards compatibility
- Both users have a working internet connection during the pairing handshake (required for the HTTP exchange regardless of the initial sharing method)
