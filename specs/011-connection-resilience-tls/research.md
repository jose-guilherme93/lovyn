# Research: Connection Resilience & TLS

**Date**: 2026-06-16 | **Plan**: [plan.md](plan.md) | **Spec**: [spec.md](spec.md)

---

## 1. VPN Mesh: Tailscale Integration

### Decision
Control the existing **Tailscale Android app** via broadcast intents (`CONNECT_VPN` / `DISCONNECT_VPN`) rather than embedding the full Tailscale SDK.

### Rationale
- The full Tailscale Android SDK is the entire `tailscale-android` repo (~91MB APK, requires Go backend compilation via gomobile)
- No standalone Maven/Gradle artifact exists — embedding requires building the Go runtime for Android (NDK, complex build pipeline)
- The app already assumes Tailscale is installed separately (SettingsEntity stores `partnerIp`/`partnerAddress` as Tailscale IPs)
- Broadcast intents (`com.tailscale.ipn.CONNECT_VPN`) provide reliable start/stop control
- Users already have Tailscale installed (documented in pairing flow)
- The companion app startup is slightly slower (2-5s) but still within spec (15s)

### Alternatives Considered
1. **Embedded Tailscale SDK**: Full control but adds ~91MB APK, Go build complexity, and maintenance burden. Rejected — excessive for a 2-device couples app.
2. **WireGuard VPN directly**: Lower-level but requires key management infrastructure. Tailscale's coordination server already handles this.
3. **TCP hole punching via relay**: Requires external server (contradicts spec constraint). Rejected.

---

## 2. TLS Certificates for P2P

### Decision
Use `ktor-network-tls-certificates` for server-side certs, OkHttp engine for client-side cert pinning. Generate self-signed X.509 certs on device via `buildKeyStore()`, exchange PEM during pairing via QR code.

### Rationale
- `buildKeyStore()` is the simplest Ktor-native approach — generates JKS keystore with cert + key pair in one call
- OkHttp engine is needed because Ktor's CIO engine doesn't support `CertificatePinner`
- OkHttp is already a transitive dependency (via Ktor) — no new dependency
- PEM exchange during pairing reuses the existing code-based pairing flow (pairing token authenticates exchange)
- SPKI pinning (vs full certificate pinning) allows key rotation without breaking existing connections

### Alternatives Considered
1. **Bouncy Castle / Spongy Castle**: More flexible cert generation but heavier dependency. Rejected — `buildKeyStore()` covers all needs.
2. **Android Network Security Config**: Declarative XML pinning works platform-wide but cannot be updated at runtime. Rejected — certs are exchanged dynamically per pairing.
3. **Trust-on-First-Use (TOFU)**: Accept first cert, pin thereafter. Rejected — MitM vulnerability during first connection.

### Key Implementation Details
- RSA 2048-bit keys
- SAN includes device Tailscale IP and device name
- Validity: 5 years (per spec)
- Certificate fingerprint shown during pairing for manual verification
- Private key stored in Android KeyStore (hardware-backed if available)
- Peer public cert stored in app-specific trust store (BKS format in app internal storage)

---

## 3. Incoming Call UX

### Decision
Use `NotificationCompat` with `CallStyle.forIncomingCall()` + `fullScreenIntent` for incoming call UI. Use `PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK` for proximity sensor. Use `AudioManager` for audio routing.

### Rationale
- `InCallService` requires the app to be the default dialer — impractical for a couples app
- `CallStyle` (Android 12+) provides system-native call notification with answer/decline actions
- `fullScreenIntent` shows the call Activity even when the device is locked
- `PROXIMITY_SCREEN_OFF_WAKE_LOCK` is the standard Android API for call proximity — automatic screen off/on when near ear, no manual sensor management needed
- `AudioManager.MODE_IN_COMMUNICATION` is standard for VoIP audio routing (earpiece ↔ speaker ↔ Bluetooth)

### Alternatives Considered
1. **InCallService**: Full telecom integration but requires default dialer role. Rejected.
2. **Manual SensorManager**: More control but unnecessary complexity. `PROXIMITY_SCREEN_OFF_WAKE_LOCK` handles it.
3. **Background audio only**: No full-screen UI, just notification. Rejected — spec requires phone-like behavior.

### Permissions Required
- `USE_FULL_SCREEN_INTENT` (Android 14+)
- `FOREGROUND_SERVICE_PHONE_CALL` (Android 14+)
- `FOREGROUND_SERVICE_MICROPHONE` (Android 14+)
- `POST_NOTIFICATIONS` (Android 13+)
- `RECORD_AUDIO`
- `WAKE_LOCK`
- `VIBRATE`
- `MODIFY_AUDIO_SETTINGS`
- `BLUETOOTH_CONNECT`

---

## 4. WebRTC Over VPN Tunnel

### Decision
Route all WebRTC traffic over the VPN tunnel interface. Remove STUN/TURN configuration — the VPN mesh provides the P2P transport layer.

### Rationale
- Tailscale assigns stable `100.x.y.z` IPv4 addresses — these work as ICE candidates
- The VPN tunnel already handles NAT traversal, so STUN is redundant
- No TURN needed — Tailscale provides direct P2P connectivity over the mesh
- ICE restart for network handoff uses the VPN tunnel's virtual interface — reconnect is handled by Tailscale's persistent connection

### Key Implementation Details
- Replace STUN server URLs with Tailscale IP as ICE server
- WebRTC `PeerConnection` uses the VPN-assigned IP for all candidates
- ICE restart triggered on ConnectivityManager NetworkCallback (existing) + VPN tunnel status changes

---

## 5. Call Collision Resolution

### Decision
Compare device UUIDs alphabetically — the higher UUID wins. The losing device cancels its outgoing call and shows the incoming call UI.

### Rationale
- Device UUIDs are stable, unique, and already stored in SettingsEntity
- Alphabetical comparison is deterministic and well-understood
- Both devices reach the same conclusion independently (no extra signaling needed)
- Resolution happens during the initial signaling exchange (POST /call/offer vs incoming offer race)

---

## 6. Existing Code Analysis

### Files Modified
| File | Change |
|------|--------|
| `LovynSyncServer.kt` | Add HTTPS connector (8443), validate client TLS cert, ICE restart signaling enhancements |
| `ConnectivityService.kt` | Add VPN tunnel lifecycle (start/stop via broadcast intents) |
| `CallService.kt` | Full-screen incoming call notification, ringtone, proximity sensor, audio routing |
| `CallActivity.kt` | Proximity wake lock, ear/speaker switching during call |
| `CallViewModel.kt` | Call ringing state machine (RINGING, ANSWERED, DECLINED, TIMED_OUT), call collision detection |
| `HttpClientProvider.kt` | OkHttp engine with CertificatePinner for partner cert |
| `WebRTCManager.kt` | Remove STUN, use VPN-assigned IP |
| `PairingScreen.kt` | Add certificate exchange step (show QR, scan partner cert) |
| `NotificationHelper.kt` | Add CALL channel with IMPORTANCE_HIGH, full-screen intent |
| `SettingsEntity.kt` | Add fields: `myCertFingerprint`, `partnerCertFingerprint`, `lastCertRotation` |
| `SettingsDao.kt` | Add TLS field queries |
| `RepositoryProvider.kt` | Provide TlsManager, VpnTunnelManager |

### Files Created
| File | Purpose |
|------|---------|
| `TlsManager.kt` | Certificate generation, PEM export/import, trust store management, pinning |
| `VpnTunnelManager.kt` | Tailscale broadcast intents, tunnel status monitoring |
| `ProximityController.kt` | PROXIMITY_SCREEN_OFF_WAKE_LOCK abstraction |
| `network_security_config.xml` | Domain-based TLS configuration |

### Files Unchanged
| File | Reason |
|------|--------|
| `MessageSenderWorker.kt` | Queues locally; VPN tunnel is transparent |
| `DataIntegrityWorker.kt` | Works over VPN tunnel without changes |
| `StatusSyncWorker.kt` | Works over VPN tunnel without changes |
| `MediaSyncWorker.kt` | Works over VPN tunnel without changes |
| `OfflineQueueManager.kt` | No changes needed |
| `AppDatabase.kt` | No schema migration needed |
