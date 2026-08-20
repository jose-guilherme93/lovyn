# Connection State Events Contract

## Overview

Defines the events emitted by `VpnTunnelManager` to inform the rest of the app about Tailscale connection state changes. The UI and other services observe these events via Kotlin `StateFlow`.

## State Flow

```kotlin
interface VpnTunnelManager {
    val state: StateFlow<VpnConnectionState>
}
```

### VpnConnectionState

| Field | Type | Description |
|-------|------|-------------|
| `status` | `VpnConnectionStatus` | Current connection status |
| `localIp` | `String?` | Tailscale IPv4 address when connected |
| `dnsName` | `String?` | Tailscale DNS name (e.g., `hostname.tailxxxxx.ts.net`) |
| `lastError` | `String?` | Human-readable error description |
| `retryCount` | `Int` | Number of consecutive retry attempts |
| `connectedSince` | `Long?` | Timestamp (epoch ms) when `CONNECTED` was entered |

### VpnConnectionStatus Enum

| Value | Meaning | Next Possible States |
|-------|---------|---------------------|
| `DISCONNECTED` | Not connected, no active attempt | `CONNECTING` |
| `CONNECTING` | Connection in progress | `CONNECTED`, `ERROR` |
| `CONNECTED` | Successfully connected with Tailscale IP | `DISCONNECTED`, `ERROR` |
| `ERROR` | Connection failed | `DISCONNECTED`, `CONNECTING` |

## Public API

```kotlin
fun connect(authKey: String, hostname: String)
fun disconnect()
fun getTailscaleIp(): String?
fun getTailscaleDnsName(): String?
```

## Events (to other components)

| Event | Triggered When | Consumed By |
|-------|---------------|-------------|
| `CONNECTED` | Tailscale IP obtained + proxies started | `ConnectionMonitor`, `LovynSyncServer`, `HomeViewModel` |
| `DISCONNECTED` | User disconnect or network loss | `ConnectionMonitor` (triggers auto-reconnect if auto-connect enabled) |
| `ERROR` | Auth failure, timeout, or tsnet error | UI (shows error dialog/banner) |
