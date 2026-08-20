# Data Model: Simple Pairing Link

## Overview

This feature adds ephemeral state to the existing `SettingsEntity` for tracking link generation and single-use invalidation. No new database tables are required — all new data fits into the existing settings row.

---

## SettingsEntity Extensions

Existing entity in `data/local/entity/SettingsEntity.kt`:

| Field | Type | Default | Description |
|-------|------|---------|-------------|
| `linkCode` | `String` | `""` | The pairing code that was current when the link was generated. Used to verify which link is active. Cleared when pairing code changes. |
| `linkUsedAt` | `Long?` | `null` | Timestamp (epoch millis) when the link was first consumed in a successful pairing handshake. `null` = link still valid. |
| `linkGeneratedAt` | `Long?` | `null` | Timestamp when the link was last generated. Used for diagnostics and potential expiry logic. |

### State Transitions

```
generateLink()
  ├─ linkCode = current pairingCode
  ├─ linkUsedAt = null
  └─ linkGeneratedAt = now

pairingHandshakeAccepted()
  ├─ linkUsedAt = now
  └─ link is now invalid

pairingCodeRegenerated()
  ├─ linkCode = "" (cleared)
  ├─ linkUsedAt = null
  ├─ linkGeneratedAt = null
  └─ old link is now invalid

linkUsedCheck():
  ├─ if linkCode == current pairingCode AND linkUsedAt == null → valid
  └─ otherwise → invalid (expired, used, or code changed)
```

---

## Ephemeral Types

These types are in-memory only — they are constructed from the deep link URI or generated at runtime, not persisted.

### PairingLinkInfo

Represents the parsed content of a pairing link.

| Field | Type | Description |
|-------|------|-------------|
| `pairingCode` | `String` | The sender's pairing code (LOV-XXX-XXX) |
| `tailscaleAddr` | `String` | The sender's Tailscale IP or hostname (e.g., `100.64.1.2`) |
| `deviceName` | `String` | The sender's device name for the confirmation dialog |

**Validation**:
- `pairingCode` must match `^LOV-\d{3}-\d{3}$` regex
- `tailscaleAddr` must be non-empty (IP or hostname)
- `deviceName` must be non-empty (display purpose only)

### PairingLinkUri

The URI format used for sharing.

| Component | Format | Example |
|-----------|--------|---------|
| Scheme | `lovyn://` | `lovyn://` |
| Path | `/pair/{code}` | `/pair/LOV-742-381` |
| Query | `addr={urlEncodedAddr}&name={urlEncodedName}` | `?addr=100.64.1.2&name=Maria%20Phone` |

**Full example**: `lovyn://pair/LOV-742-381?addr=100.64.1.2&name=Maria%20Phone`

---

## QR Code Data

The QR code content is the same URI string as the pairing link (`lovyn://pair/...`). This means:
- Scanning a QR code produces the same data as opening a deep link
- The QR scanner output is fed to the same handler as the deep link
- QR codes contain no additional data beyond what the link carries
