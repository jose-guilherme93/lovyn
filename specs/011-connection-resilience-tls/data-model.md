# Data Model: Connection Resilience & TLS

**Date**: 2026-06-16 | **Spec**: [spec.md](../spec.md) | **Plan**: [plan.md](../plan.md)

---

## Entities

### DeviceCertificate

Represents a self-signed TLS certificate generated on each device.

| Field | Type | Description | Constraints |
|-------|------|-------------|-------------|
| `deviceUuid` | String | Owning device UUID | PK, FK → SettingsEntity.myUuid |
| `alias` | String | Keystore alias (e.g., "lovyn-identity") | Not null |
| `subjectCn` | String | CN field (device name) | Not null |
| `fingerprintSha256` | String | SHA-256 of DER-encoded cert | Not null, unique |
| `notBefore` | Long | Certificate validity start (epoch ms) | Not null |
| `notAfter` | Long | Certificate validity end (epoch ms) | Not null, notBefore < notAfter |
| `keyAlgorithm` | String | "RSA" | Fixed |
| `keySize` | Int | 2048 | Fixed |
| `serialNumber` | String | Cert serial number | Not null, unique |
| `createdAt` | Long | Generation timestamp | Not null |
| `isCurrent` | Boolean | Whether this is the active identity | Only one `true` per device |

**Storage**: 
- Private key: Android KeyStore (hardware-backed when available, software fallback)
- Public cert + metadata: Room table (DeviceCertEntity)
- Full certificate chain: Not needed (self-signed, no CA)

**Lifecycle**:
1. Generated on first launch (if no cert exists)
2. Exported as PEM during pairing
3. Rotated on explicit re-pairing or cert expiration (5-year validity)

---

### PinnedPeerCert

Stores the partner's certificate after pairing.

| Field | Type | Description | Constraints |
|-------|------|-------------|-------------|
| `partnerUuid` | String | Partner's device UUID | PK, FK → SettingsEntity.partnerUuid |
| `fingerprintSha256` | String | SHA-256 of partner's DER-encoded cert | Not null |
| `pemBody` | String | Full PEM-encoded certificate | Not null |
| `subjectCn` | String | Partner's device name from CN | Not null |
| `pairedAt` | Long | When this cert was received (epoch ms) | Not null |
| `lastVerifiedAt` | Long | Last successful TLS handshake (epoch ms) | Nullable |
| `isTrusted` | Boolean | Whether the cert is currently trusted | Default true |

**Storage**: Room table (PinnedPeerCertEntity)

**Validation Rules**:
- Only one pinned peer cert active at a time
- If TLS handshake fails with cert mismatch, `isTrusted` = false, FR-007 triggers re-pairing flow
- Re-pairing replaces the pinned cert

---

### VpnConnectionState

Tracks the VPN tunnel state at runtime (in-memory, not persisted).

| Field | Type | Description |
|-------|------|-------------|
| `isConnected` | Boolean | Whether the VPN tunnel is active |
| `localIp` | String? | Device's Tailscale IP (100.x.y.z) |
| `connectedSince` | Long? | Epoch ms when tunnel was established |
| `lastError` | String? | Last error message if connection failed |
| `retryCount` | Int | Consecutive retry attempts |

**State Transitions**:
```
DISCONNECTED → CONNECTING → CONNECTED
CONNECTED → RECONNECTING → CONNECTED (handoff)
CONNECTED → DISCONNECTED (network lost or user disconnect)
CONNECTING → DISCONNECTED (failure after max retries)
```

**Observability**: State changes published to `ConnectionMonitor` for UI status indicators.

---

### CallRingingState

Tracks the lifecycle of an incoming/outgoing call ringing phase.

| State | Description |
|-------|-------------|
| `IDLE` | No active call |
| `RINGING_INCOMING` | Receiving an incoming call — playing ringtone, vibrating |
| `RINGING_OUTGOING` | Calling partner — playing ringback tone |
| `CONNECTING_WEBRTC` | WebRTC peer connection being established |
| `CONNECTED` | Call active — audio streaming, proximity sensor active |
| `COLLISION_LOSER` | Both called simultaneously, this device lost — converting to incoming |
| `DECLINED` | User declined or call timed out |
| `DISCONNECTED` | Call ended normally |

**Transitions**:
```
IDLE → RINGING_INCOMING (incoming offer received)
IDLE → RINGING_OUTGOING (user initiated call)
RINGING_INCOMING → CONNECTING_WEBRTC (user answered)
RINGING_OUTGOING → CONNECTING_WEBRTC (partner answered)
RINGING_INCOMING → COLLISION_LOSER (device UUID lower, convert to incoming)
COLLISION_LOSER → RINGING_INCOMING (show incoming call instead)
CONNECTING_WEBRTC → CONNECTED (WebRTC ICE connected)
RINGING_INCOMING → IDLE (user declined, timeout, or partner hung up)
RINGING_OUTGOING → IDLE (user cancelled or partner declined)
CONNECTED → IDLE (call ended)
```

**Timeout**: RINGING_INCOMING → IDLE after 30 seconds of no answer (existing CallService timeout).

---

## SettingsEntity Extended Fields

New columns added to the existing `SettingsEntity` table:

| Field | Type | Default | Description |
|-------|------|---------|-------------|
| `myCertFingerprint` | String? | null | SHA-256 of this device's current TLS cert |
| `partnerCertFingerprint` | String? | null | SHA-256 of partner's pinned TLS cert |
| `lastCertRotation` | Long? | null | Last cert regeneration timestamp |
| `vpnAutoConnect` | Boolean | true | Whether to auto-start VPN on app launch |
| `vpnLastConnectedAt` | Long? | null | Last successful VPN connection |

---

## Relationships

```
SettingsEntity (1) ──── (1) DeviceCertificate (myUuid → deviceUuid)
SettingsEntity (1) ──── (0..1) PinnedPeerCert (partnerUuid → partnerUuid)
```

- One device has exactly one current identity certificate
- One device has at most one pinned peer certificate
- VpnConnectionState and CallRingingState are in-memory only (not persisted)
- All entities reference existing SettingsEntity fields for user/partner identity
