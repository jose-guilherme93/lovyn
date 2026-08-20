# VPN Control Protocol

**Date**: 2026-06-16 | **Spec**: [spec.md](../spec.md) | **Plan**: [plan.md](../plan.md)

## Overview

The app controls the Tailscale VPN tunnel via broadcast intents to the standalone Tailscale Android app (`com.tailscale.ipn`). This document defines the contract for starting, stopping, and monitoring the tunnel.

---

## 1. Start VPN Tunnel

**Action**: `com.tailscale.ipn.CONNECT_VPN`
**Target Package**: `com.tailscale.ipn`
**Target Class**: `com.tailscale.ipn.IPNReceiver`
**Delivery**: `sendBroadcast(Intent)`

**Behavior**:
1. App sends `CONNECT_VPN` broadcast
2. Tailscale app starts its `VpnService` and establishes the tunnel
3. Device receives a Tailscale IP (100.x.y.z)
4. App monitors tunnel status via `ConnectivityManager` + custom status check

**Error Handling**:
- If Tailscale is not installed: show setup dialog linking to Play Store
- If VPN permission not granted: show system VPN permission dialog
- If another VPN is active: notify user to disconnect existing VPN

---

## 2. Stop VPN Tunnel

**Action**: `com.tailscale.ipn.DISCONNECT_VPN`
**Target Package**: `com.tailscale.ipn`
**Target Class**: `com.tailscale.ipn.IPNReceiver`
**Delivery**: `sendBroadcast(Intent)`

**Behavior**:
1. App sends `DISCONNECT_VPN` broadcast
2. Tailscale app stops its `VpnService` and tears down the tunnel
3. Device returns to normal network routing

**Use Cases**:
- User manually disconnects via settings
- App shutting down gracefully
- Battery optimization mode

---

## 3. VPN Status Monitoring

Since broadcast intents are one-way (fire-and-forget), the app monitors tunnel status indirectly:

### 3.1 Check Tailscale IP

Query the device's network interfaces for a `100.x.y.z` IP address. If found, the tunnel is active.

```kotlin
fun getTailscaleIp(): String? {
    val interfaces = NetworkInterface.getNetworkInterfaces()
    while (interfaces.hasMoreElements()) {
        val networkInterface = interfaces.nextElement()
        val addresses = networkInterface.inetAddresses
        while (addresses.hasMoreElements()) {
            val address = addresses.nextElement()
            if (address is Inet4Address && !address.isLoopbackAddress) {
                val ip = address.hostAddress ?: continue
                if (ip.startsWith("100.")) return ip
            }
        }
    }
    return null
}
```

### 3.2 ConnectivityManager Callback

Register a `ConnectivityManager.NetworkCallback` to detect:
- Network loss → DISCONNECTED
- Network regain → trigger reconnect
- Network type change (WiFi ↔ cellular) → trigger ICE restart for active calls

### 3.3 VpnService Status (If Embedded)

If the app ever embeds its own VpnService, use `VpnService.prepare()` result to determine if VPN is running.

---

## 4. Certificate Exchange Contract

### 4.1 Pairing Flow Extension

The existing code-based pairing flow (POST /pair/request) is extended with TLS certificate exchange:

1. Device A generates its DeviceCertificate (if not exists)
2. Device A's pairing QR code now includes: `{ pairingCode, certPem }`
3. Device B scans the QR, extracts A's cert, validates SHA-256 fingerprint
4. Device B sends its cert in the pairing response (POST /pair/request body)
5. Device A receives B's cert, validates fingerprint
6. Both devices store the peer cert in PinnedPeerCert table
7. Both devices display a visual fingerprint comparison for user verification

### 4.2 Certificate Format

Exchanged as PEM string within JSON payload:

```json
{
  "certificate": "-----BEGIN CERTIFICATE-----\nMIIB...\n-----END CERTIFICATE-----",
  "fingerprintSha256": "a1b2c3d4e5f6...",
  "deviceName": "Pixel 7 Pro",
  "protocolVersion": 1
}
```

### 4.3 Visual Verification

Both devices compute and display a 6-digit numeric fingerprint from the SHA-256 hash of the peer's certificate. Users verify the numbers match before confirming pairing.

---

## 5. TLS Endpoint Contract

### 5.1 Ktor Server (HTTPS)

- Port: 8443 (in addition to existing HTTP port 8080 during migration)
- Protocol: TLS 1.2 or 1.3
- Cipher suites: TLS_AES_128_GCM_SHA256, TLS_AES_256_GCM_SHA384 (TLS 1.3)
- Client cert validation: Validate against pinned peer cert (X-Pairing-Token + TLS mutual auth)
- After TLS migration complete: HTTP port 8080 removed, `usesCleartextTraffic` set to false

### 5.2 Ktor Client (HTTPS)

- Engine: OkHttp (for CertificatePinner support)
- Pin: Partner's SPKI SHA-256 hash, with backup pin for rotation
- Trust: Custom TrustManager that accepts only the pinned peer certificate
- Validation: Every request checks X-Pairing-Token header AND TLS client cert

### 5.3 Fallback Behavior

- During migration: Accept cleartext HTTP ONLY on localhost/loopback for testing
- Production: Reject non-TLS connections at the transport level
- Cert mismatch: Block connection, display "Security error — re-pairing required" with re-pair button
