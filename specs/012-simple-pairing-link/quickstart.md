# Quickstart: Simple Pairing Link

## Prerequisites

- Two Android devices (physical or emulator) with Lovyn installed
- Tailscale installed and VPN tunnel active on both devices
- Both devices on the same Tailscale mesh (100.x.x.x IPs reachable)

---

## Validation Scenarios

### Scenario 1: Generate and Share a Pairing Link

**Setup**: Fresh install device A.

1. Open Lovyn → Pairing screen displays with "Compartilhar Link" button
2. Tap "Compartilhar Link"
3. **Expected**: Android share sheet opens with the pairing link as text. Link is also copied to clipboard.
4. **Verify**: Clipboard contains `lovyn://pair/LOV-###-###?addr=100.xxx&name=...`

**Test command**: `./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.util.PairingLinkBuilderTest"`

---

### Scenario 2: Pair via Deep Link

**Setup**: Device A generated a link (Scenario 1). Device B is fresh install.

1. Send the link from A to B (via messaging app or clipboard)
2. Open the link on device B
3. **Expected**: Lovyn intercepts the deep link, extracts pairing info
4. Confirmation dialog: **"Conectar com {name}?"**
5. Tap **Confirm**
6. **Expected**: Pairing handshake completes, both devices show "Conectado" within 15 seconds

**Test commands**:
- `./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.ui.screens.PairingScreenTest"`
- `./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.network.PairingLinkBuilderTest"`

---

### Scenario 3: Single-Use Link Enforcement

**Setup**: Devices A and B successfully paired via Scenario 2.

1. Device C attempts to open the same link
2. **Expected**: Handshake is rejected. Device C shows: "Link já utilizado — peça ao seu parceiro um novo link"
3. Device A generates a new link → device C can pair normally

**Manual verification only** (requires two physical devices + a third).

---

### Scenario 4: Pair via QR Code

**Setup**: Device A fresh install.

1. On device A pairing screen, tap "Mostrar QR Code"
2. **Expected**: QR code appears, covering at least 220dp x 220dp area
3. On device B pairing screen, tap "Escanear QR Code"
4. **Expected**: Camera opens with viewfinder overlay
5. Scan device A's QR code
6. **Expected**: Same confirmation dialog and pairing flow as Scenario 2

**Test command**: `./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.util.QrCodeGeneratorTest"`

---

### Scenario 5: Confirmation Dialog Cancel

**Setup**: Device A generated a link. Device B opens it.

1. Device B sees confirmation dialog "Conectar com {name}?"
2. Tap **Cancel**
3. **Expected**: No pairing initiated. App remains on current screen, nothing changed.

---

### Scenario 6: Timeout Error

**Setup**: Device A generated a link. Device B opens it but A is unreachable.

1. Device B confirms the dialog
2. Handshake request times out
3. **Expected**: Error message shown with "Tentar novamente" and "Gerar novo link" buttons
4. Tap "Tentar novamente" → retries
5. Tap "Gerar novo link" → clears state, asks A to generate a fresh link

---

### Scenario 7: Link Opened on Already Paired Device

**Setup**: Device B is already paired with A. Device C sends a new link to B.

1. Device B opens the new link from C
2. **Expected**: Warning dialog: "Isso irá apagar todo o histórico de conversas, mídia e configurações. Deseja continuar?"
3. Tap **Cancel** → no change
4. Tap **Confirm** → all data wiped, new pairing with C starts

---

### Scenario 8: Manual Fallback

**Setup**: Device A displays their pairing code. Device B has a broken camera.

1. Device B ignores "Escanear QR Code" and uses text fields to enter A's pairing code and Tailscale address
2. Tap "Validar e Conectar"
3. **Expected**: Pairing proceeds exactly as before this feature — no regression

---

## Build & Run

```bash
# Build and run on device
./gradlew :app:installDebug

# Run unit tests
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.util.PairingLinkBuilderTest"
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.util.QrCodeGeneratorTest"
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.ui.screens.PairingScreenTest"

# Run instrumentation tests (requires emulator/device)
./gradlew :app:connectedAndroidTest --tests "com.example.lovyn.network.PairingLinkBuilderTest"
```

See [data-model.md](data-model.md) for entity fields and [contracts/pairing-link-protocol.md](contracts/pairing-link-protocol.md) for URI format and handshake contract.
