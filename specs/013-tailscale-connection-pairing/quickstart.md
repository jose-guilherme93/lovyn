# Quickstart Validation Guide: Tailscale Connection & Pairing

## Prerequisites

- Android 11+ emulator or device
- Tailscale auth key (generate at https://login.tailscale.com/admin/settings/keys)
- Build environment: Go 1.26+, Android SDK, Gradle

---

## Validation Scenarios

### V1: Tailscale Connection

**Setup**:
```bash
# Rebuild tsnetlib AAR (if Go code changed)
cd go && bash build-go.sh

# Build and install the app
cd .. && ./gradlew installDebug
```

**Steps**:
1. Open the app
2. Enter a valid Tailscale auth key
3. Tap "Connect"

**Expected**: Status shows "Connected" with Tailscale IP within 30s. No "permission denied" errors in logcat. The hidden Thread warning (`Accessing hidden method Ljava/lang/Thread;-><init>...`) may appear but must say "allowed".

**To verify**:
```bash
adb logcat -e "TSNET"   # Should show TSNET connection progress
adb logcat -e "denied"  # Should show zero results
```

### V2: Hostname Consistency

**Steps**:
1. Connect to Tailscale (V1)
2. Note the displayed hostname
3. Disconnect and reconnect 3 times
4. Check the hostname is identical each time

**Expected**: Hostname displayed is identical across all reconnections. The hostname follows the pattern: lowercase, `a-z0-9-` only.

### V3: Onboarding Flow

**Steps**:
1. After first successful Tailscale connection, the onboarding screen appears
2. Enter display name (required), email (optional), DOB (optional)
3. Tap "Save" or "Skip" for optional fields

**Expected**: Profile saved and visible on the pairing/settings screen.

### V4: Auth Key Error Handling

**Steps**:
1. Enter an invalid auth key (e.g., `tskey-auth-invalid`)
2. Tap "Connect"

**Expected**: Clear error message shown explaining the key is invalid or rejected by the coordination server.

### V5: Automatic Reconnection

**Steps**:
1. Connect to Tailscale successfully
2. Toggle Airplane Mode on
3. Wait 5s, toggle Airplane Mode off

**Expected**: Connection status transitions to "Disconnected" during Airplane Mode, then automatically reconnects within 15s of network restoration.

---

## Log Reference

| Tag | Use |
|-----|-----|
| `TSNET` | tsnetlib Go library logs (connection progress, proxy status, errors) |
| `TSNET: tsnet status error:` | Polling errors during connection wait |
| `TSNET Critical:` | Fatal initialization errors |
| `SYNC` | ConnectivityService lifecycle events |
| `MONITOR` | ConnectionMonitor network change events |

## Build Commands

```bash
# Full rebuild
cd go && bash build-go.sh && cd .. && ./gradlew installDebug

# Quick rebuild (Kotlin only, no Go changes)
./gradlew installDebug
```
