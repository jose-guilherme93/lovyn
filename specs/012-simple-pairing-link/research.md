# Research: Simple Pairing Link

## U1 — QR Code Library Choice

**Decision**: ZXing ("Zebra Crossing") for QR generation + CameraX ImageAnalysis for scanning.

**Rationale**: 
- CameraX (v1.4.1) is already a project dependency — provides camera preview and `ImageAnalysis` for frame processing
- ZXing `core` artifact handles QR generation (`QRCodeWriter`) and scanning (`IntermittentFrameDecoder`) with a single lightweight dependency (~80KB)
- ZXing has no Google Play Services dependency, works on all devices with API 26+
- ML Kit Barcode Scanning would require an additional ~1.5MB dependency and has optional Play Services requirements
- Alternative: CameraX + ML Kit integration requires `androidx.camera:camera-mlkit-vision` (not in project) plus ML Kit

**Alternatives considered**:
- ML Kit Barcode Scanning (bundled): Larger APK, more complex setup, but potentially better scan accuracy
- Raw pixel analysis without library: Impractical — QR decoding requires Reed-Solomon error correction, not feasible to implement from scratch
- CameraX `mlkit-vision` extension: Not in project dependencies, adds integration complexity

## U2 — Deep Link URI Format

**Decision**: `lovyn://pair/{code}?addr={tailscaleAddr}&name={deviceName}`

**Rationale**:
- Path segment `pair/{code}` enables clean navigation routing and keeps the code as a path parameter (Compose Navigation supports this)
- Query parameters for `addr` (Tailscale IP/hostname) and `name` (device name for confirmation dialog)
- All values URL-encoded to survive messaging app transmission
- The code path segment allows the deep link handler to differentiate `lovyn://pair/...` from existing routes (`lovyn://chat`, `lovyn://feed`)
- Single-use tracking uses the code as the key — no separate link ID needed

**Format example**: `lovyn://pair/LOV-742-381?addr=100.64.1.2&name=Maria%20Phone`

## U3 — Single-Use Invalidation Mechanism

**Decision**: Add `linkUsedAt` (Long?) and `linkCode` (String) fields to `SettingsEntity`.

**Rationale**:
- No new table needed — the existing `SettingsEntity` already holds pairing state
- When a link is generated: store the current pairing code in `linkCode` and clear `linkUsedAt`
- When a pairing handshake succeeds via a deep link: set `linkUsedAt = System.currentTimeMillis()`
- When a new pairing request arrives: check if `linkCode` matches AND `linkUsedAt != null` → reject as used
- Field is ephemeral: regenerating the pairing code resets both fields
- Alternative (in-memory): would not survive app restart, making the guarantee unreliable
- Alternative (new table): overkill for a 1:1 boolean + timestamp

```
linkCode: String = ""          // code that the active link was created with
linkUsedAt: Long? = null       // null = not yet used, timestamp = used
```

## U4 — Camera Permission UX

**Decision**: Request CAMERA permission on first "Escanear QR Code" tap using Accompanist Permissions or Compose runtime permissions. Show rationale dialog explaining QR scanning. Handle permanent denial by showing a settings navigation option.

**Rationale**:
- Standard Android runtime permission pattern
- Permission is requested only when the user initiates scanning (not at app startup)
- If permanently denied: show a non-dismissable dialog with "Ir para Configurações" button that opens App Settings
- Fallback: if camera is unavailable, prompt user to use the Share Link method instead

## U5 — QR Code On-Screen Size

**Decision**: Minimum 220dp x 220dp, rendered in a Card with white background and padding for contrast.

**Rationale**:
- Android QR scanners typically require a minimum of 2cm x 2cm on screen
- At ~300dpi typical display, 220dp ≈ 1.8cm — sufficiently scannable
- White background with dark QR modules provides optimal contrast
- Error correction level M (~15%) balances density with scan reliability
