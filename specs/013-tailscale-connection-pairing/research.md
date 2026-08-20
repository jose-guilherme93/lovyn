# Research: Tailscale Connection & Pairing

## R1: Hostname Sanitization Rules

**Question**: What are Tailscale's exact hostname constraints?

**Decision**: Hostnames must be sanitized to: lowercase, alphanumeric (`a-z0-9`) and hyphens (`-`) only, max 63 characters, no leading or trailing hyphens.

**Rationale**: Tailscale's coordination server accepts hostnames per DNS label rules (RFC 1035). In practice, `tsnet.Server` with a hostname containing uppercase or spaces will automatically lowercase and strip spaces, but the resulting name may be unpredictable. Our sanitization in `VpnTunnelManager.kt` (line 51-53) already implements this correctly. The fix is to ensure consistency: the sanitized hostname is displayed back to the user in the UI so they know how their device appears in the mesh.

**Alternatives considered**:
- Let Tailscale auto-sanitize (unpredictable results)
- Allow full RFC 1035 (overly restrictive UI)

## R2: tsnet.Server Userspace Mode

**Question**: How does tailscale.com v1.100.0 tsnet.Server handle Android userspace mode?

**Decision**: tsnet.Server in v1.100.0 automatically uses userspace mode via `wgengine.NewUserspaceEngine()` which creates fake TUN + fake router when no custom implementations are provided. No environment variables or extra struct fields are needed.

**Rationale**: Confirmed by inspecting `tsnet.go` (line 848: `wgengine.NewUserspaceEngine`) and `wgengine/userspace.go` (lines 333-339: auto-creates `tstun.NewFake()` + `router.NewFake()`). The build tags in `build-go.sh` (now `ts_omit_tap,ts_omit_osrouter,ts_omit_tundevstats,ts_omit_iptables,ts_omit_linkspeed,ts_omit_routecheck`) additionally exclude OS-level network components. Note: `ts_omit_netlink` does **not** exist in v1.100.0 — it was silently ignored in prior builds. All netlink-using code is `_linux.go` therefore excluded on `GOOS=android` anyway.

**Alternatives considered**:
- Phantom env vars (`TS_USERSPACE`, `TS_NO_NETLINK`, etc.) — none exist in the codebase
- Setting `UserSpaceRouter` field — does not exist

## R3: Hidden Thread Constructor Warning

**Question**: Is the `Thread(ThreadGroup, String, int, boolean)` greylist warning on Android 11/emulator ever a blocker?

**Decision**: The warning is benign and non-blocking. The log says "allowed" — the operation succeeds. It is triggered by ART (Android Runtime) when creating a Java Thread peer for a native thread attached via `AttachCurrentThread` from gomobile JNI code. Every gomobile-based app on Android produces this warning.

**Rationale**: The warning originates from `platform/art/runtime/thread.cc` `CreatePeer()` which is called when `jvm->AttachCurrentThread()` is invoked from native Go code (gomobile's `seq_android.c.support`). The `@hide` constructor is called to set stack size and daemon flag. On API 30+ (Android 11+), this method is on the greylist, meaning it's allowed with a warning.

**Alternatives considered**:
- Suppressing via StrictMode (not possible — this is an ART-level warning)
- Patching gomobile to avoid the hidden constructor (not practical — it's in ART itself)

## R4: Auth Key Storage

**Question**: What is the current FastCache mechanism and should we migrate to EncryptedSharedPreferences?

**Decision**: Keep using FastCache (in-memory + SharedPreferences) for the auth key, but ensure the SettingsEntity also persists the key in the Room database. Room is the single source of truth per the constitution. FastCache serves as a fast read cache. Full encryption via EncryptedSharedPreferences is a separate concern (handled by the Privacy & Security principle's existing SQLCipher for the database).

**Rationale**: The current `SettingsRepository` stores `tailscaleAuthKey` in both `FastCache` (memory) and the Room `SettingsEntity` (disk). Room is already encrypted via SQLCipher. The key is loaded on app start from Room into FastCache. This is sufficient for the current threat model.

**Alternatives considered**:
- EncryptedSharedPreferences (adds complexity, not needed with SQLCipher on Room)
- Android Keystore for auth key (overkill — auth key is a one-time setup token, not a long-term credential)
