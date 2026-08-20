# Contract: Pairing Link Protocol

## Deep Link URI

### Format

```
lovyn://pair/{pairingCode}?addr={tailscaleAddr}&name={deviceName}
```

Parameters:
- `pairingCode` — path segment, the sender's pairing code in `LOV-XXX-XXX` format
- `tailscaleAddr` — query param (URL-encoded), the sender's Tailscale IP or hostname
- `deviceName` — query param (URL-encoded), the sender's device name for display in confirmation dialog

### Example

```
lovyn://pair/LOV-742-381?addr=100.64.1.2&name=Maria%20Phone
```

---

## Deep Link Handler Behavior

### Compose Navigation Route

```kotlin
composable(
    route = "pairing_link?code={code}&addr={addr}&name={name}",
    arguments = listOf(
        navArgument("code") { type = NavType.StringType },
        navArgument("addr") { type = NavType.StringType },
        navArgument("name") { type = NavType.StringType }
    ),
    deepLinks = listOf(
        navDeepLink { uriPattern = "lovyn://pair/{code}?addr={addr}&name={name}" }
    )
) { entry ->
    val code = entry.arguments?.getString("code") ?: return@composable
    val addr = entry.arguments?.getString("addr") ?: return@composable
    val name = entry.arguments?.getString("name") ?: return@composable
    PairingLinkHandler(code, addr, name)
}
```

### `PairingLinkHandler` Flow

1. Validate `code` format (`^LOV-\d{3}-\d{3}$`)
2. Check if device is already paired → show re-pair warning (clear data) or proceed
3. Check if `code` has been used (single-use) via `SettingsEntity.linkUsedAt`
4. Show confirmation dialog: **"Conectar com {name}?"** with Confirm/Cancel
5. On confirm: call existing `pairWithPartner(code, addr)` on HomeViewModel
6. On success: set `linkUsedAt = now` on the handler device (marks link as consumed)
   - Note: The sender also marks its own link as used when it receives the pairing request
7. On failure/timeout: show error with "Tentar novamente" and "Gerar novo link" options

---

## Pairing Handshake Extension

The existing `POST /pair/request` endpoint remains unchanged. The handshake is reused as-is:

### Request (from receiver to sender)

```kotlin
@Serializable
data class PairingRequest(
    val pairingCode: String,       // code from the link
    val deviceName: String,        // receiver's device name
    val userUuid: String = "",     // receiver's UUID
    val certificatePem: String? = null,
    val fingerprintSha256: String? = null
)
```

### Response (from sender to receiver)

```kotlin
@Serializable
data class PairingResponse(
    val status: String,            // "SUCCESS", "INVALID_CODE", "LINK_ALREADY_USED", "ERROR"
    val pairingToken: String? = null,
    val partnerName: String? = null,
    val userUuid: String? = null,
    val certificatePem: String? = null,
    val fingerprintSha256: String? = null
)
```

### Single-Use Enforcement (Sender Side)

When the sender's `LovynSyncServer` receives a `POST /pair/request`:
1. Look up the settings for the given `pairingCode`
2. If `settings.linkCode == pairingCode` AND `settings.linkUsedAt != null` → respond with `LINK_ALREADY_USED`
3. Otherwise proceed with normal pairing and set `linkUsedAt = now` after success

### New Status Code

- `LINK_ALREADY_USED` — The link has already been consumed. The receiver should show "Link já utilizado — peça ao seu parceiro um novo link"

---

## QR Code Contract

### Generation

- Content: The same URI string as the deep link (`lovyn://pair/...`)
- Error correction: Level M (~15%)
- Module size: Auto-calculated for target bitmap size (use ZXing `encodeToBitmap`)
- Rendering: White background, dark foreground (black)
- Screen size: Minimum 220dp x 220dp, displayed in a Card

### Scanning

- Camera feed via CameraX `ImageAnalysis` analyzer
- Each frame passed to ZXing `IntermittentFrameDecoder` (or binary decoder)
- On successful decode: extract URI string, parse via deep link handler
- Same validation and confirmation flow as deep link
