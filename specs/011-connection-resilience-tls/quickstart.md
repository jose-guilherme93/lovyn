# Quickstart Validation: Connection Resilience & TLS

**Date**: 2026-06-16 | **Spec**: [spec.md](../spec.md) | **Plan**: [plan.md](../plan.md)

## Prerequisites

- Two Android devices with the Lovyn app installed (debug or release build)
- Tailscale installed on both devices, both logged into the same tailnet
- Devices on different networks (e.g., Device A on Wi-Fi, Device B on 4G)

---

## Setup

1. Build and install the app on both devices:
   ```bash
   ./gradlew :app:installDebug
   ```

2. Grant all requested permissions on both devices:
   - Notification permission (POST_NOTIFICATIONS)
   - Microphone permission (RECORD_AUDIO)
   - Location permission (for status sync)
   - VPN permission (when prompted by Tailscale)

3. Pair the devices (see [spec.md](../spec.md) for pairing flow):
   - Device A: Open app → Settings → Show pairing code
   - Device B: Open app → Settings → Enter partner's Tailscale IP + pairing code
   - Confirm visual fingerprint match on both devices

---

## Validation Scenarios

### Scenario 1: VPN Auto-Connect

**Steps**:
1. Ensure both devices are on different networks (Wi-Fi + 4G)
2. Launch the app on both devices
3. Observe the connection indicator

**Expected**: Both devices show "Connected" within 15 seconds. The VPN tunnel establishes automatically via Tailscale.

**Pass Condition**: Connection indicator shows "Connected" on both devices within 15 seconds.

---

### Scenario 2: Message Delivery Over 3G/4G

**Steps**:
1. Device A: Keep on Wi-Fi
2. Device B: Switch to 4G (disable Wi-Fi)
3. Device A sends a text message to Device B

**Expected**: Device B receives the message within 30 seconds.

**Pass Condition**: Message appears on Device B within 30 seconds. (SC-001: ≥95% delivery within 30s)

---

### Scenario 3: Network Handoff (Wi-Fi ↔ 4G)

**Steps**:
1. Both devices connected and paired
2. Device A: Switch from Wi-Fi to 4G (or vice versa)
3. Observe connection indicator
4. Device B sends a message during the transition

**Expected**: 
- Connection drops briefly, then re-establishes within 15 seconds (SC-007)
- Message from Device B arrives successfully after reconnection
- No data loss

**Pass Condition**: Tunnel re-established within 15 seconds; no message loss.

---

### Scenario 4: TLS-Encrypted Traffic

**Steps**:
1. Both devices connected and paired
2. Enable VPN tunnel (Tailscale)
3. Run a packet capture (e.g., PCAPdroid or mitmproxy) on either device
4. Send messages between devices

**Expected**: All HTTP traffic is encrypted with TLS. Packet capture shows only encrypted TLS handshake data, no plaintext HTTP payloads.

**Pass Condition**: Zero cleartext HTTP requests visible in packet capture. (SC-004)

---

### Scenario 5: Certificate Pinning Rejection

**Steps**:
1. Both devices paired normally
2. On Device A, manually replace Device B's pinned certificate in the trust store with a different self-signed cert
3. Device A tries to send a message to Device B

**Expected**: TLS handshake fails. Device A shows "Security error — re-pairing required" message.

**Pass Condition**: Connection rejected with security warning. (SC-009)

---

### Scenario 6: Incoming Call Ringing

**Steps**:
1. Both devices connected and paired
2. Device A calls Device B via the call button
3. Observe Device B's behavior

**Expected**:
- Device B plays ringtone within 2 seconds (SC-005)
- Device B vibrates
- Full-screen incoming call UI appears with answer/decline buttons
- Device B's screen respects ringer mode (mute = silent, vibrate = vibrate only)

**Pass Condition**: Ringtone, vibration, and full-screen UI all activate within 2 seconds.

---

### Scenario 7: Proximity Sensor During Call

**Steps**:
1. Device B answers incoming call from Device A
2. Device B raises phone to ear

**Expected**: Screen turns off when proximity to ear is detected.

**Pass Condition**: Screen turns off during ear proximity in ≥98% of attempts. (SC-006)

---

### Scenario 8: Call Over 4G (VPN Tunnel)

**Steps**:
1. Both devices on 4G (no Wi-Fi)
2. VPN tunnel is active
3. Device A calls Device B

**Expected**: Call connects within 10 seconds. (SC-003)

**Pass Condition**: Call connects within 10 seconds in ≥90% of attempts.

---

### Scenario 9: Call Network Handoff

**Steps**:
1. Device A on Wi-Fi, Device B on Wi-Fi
2. Active call in progress
3. Device A switches from Wi-Fi to 4G

**Expected**: Call does not drop. Brief audio interruption may occur during handoff (≤2 seconds).

**Pass Condition**: Call continues without dropping. Verified across 100 test iterations. (SC-008)

---

### Scenario 10: Call Collision

**Steps**:
1. Both devices connected
2. Both users press the call button simultaneously

**Expected**: One call connects (based on device UUID order). The losing device shows "partner is calling" and transitions to incoming call UI.

**Pass Condition**: No dropped calls; one device shows incoming call, the other shows the connected call.

---

### Scenario 11: Offline Message Queue

**Steps**:
1. Both devices connected
2. Put Device B in airplane mode
3. Device A sends 5 messages
4. Take Device B out of airplane mode

**Expected**: All 5 messages are delivered when the VPN tunnel re-establishes.

**Pass Condition**: All messages arrive intact. (FR-015)

---

### Scenario 12: TLS + VPN Defense-in-Depth

**Steps**:
1. Both devices connected, VPN active
2. TLS certificates in place
3. Send a message

**Expected**: Traffic is encrypted TWICE — once by the VPN tunnel (WireGuard) and once by the application-layer TLS. An attacker compromising one layer still cannot read the data.

**Pass Condition**: Both encryption layers are verifiably active during transmission.

---

## Expected Outcomes Summary

| Scenario | Minimal Pass Threshold | Target |
|----------|----------------------|--------|
| VPN auto-connect (S1) | 15s | ≤15s |
| Msg over 3G/4G (S2) | 30s, 95% | ≤30s, 99% |
| Network handoff (S3) | 15s reconnect | ≤15s |
| TLS encryption (S4) | 100% traffic | 100% |
| Cert pinning reject (S5) | 100% false accepts = 0 | 100% |
| Incoming call ringing (S6) | 2s | ≤2s |
| Proximity sensor (S7) | 98% | 99% |
| Call over 4G (S8) | 10s, 90% | ≤10s, 95% |
| Call handoff (S9) | 0 drops, 100 iterations | 100% |
| Call collision (S10) | No dropped calls | 100% |
| Offline queue (S11) | 100% delivery | 100% |
| TLS+VPN dual encryption (S12) | Both layers active | 100% |
