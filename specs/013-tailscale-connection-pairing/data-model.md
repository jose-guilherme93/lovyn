# Data Model: Tailscale Connection & Pairing

## Entities

### UserProfileEntity

**Purpose**: Local user profile used for display during pairing and in the app UI. Stored only on-device — never sent to external servers.

| Field | Type | Required | Validation | Notes |
|-------|------|----------|------------|-------|
| `id` | Long (PK, auto) | Auto | — | Room auto-generated |
| `displayName` | String | Yes | 1–100 chars, trimmed | Shown to partner during pairing |
| `email` | String | No | Valid email format or empty | Optional, for future avatar/gravatar |
| `dateOfBirth` | String (ISO-8601) | No | Valid date or null | Optional, for display only |
| `deviceHostname` | String | Yes | Lowercase, `a-z0-9-`, max 63 chars, no leading/trailing `-` | Used as Tailscale hostname |
| `createdAt` | Long (epoch ms) | Auto | — | Set on first creation |
| `updatedAt` | Long (epoch ms) | Auto | — | Updated on any edit |

**Relationships**: One-to-one with `SettingsEntity` via `userProfileId`.

### SettingsEntity (extended)

Existing entity with new fields added.

| New Field | Type | Required | Default | Notes |
|-----------|------|----------|---------|-------|
| `userProfileId` | Long? | No | null | FK to `UserProfileEntity.id` |
| `connectionHistory` | String (JSON) | No | `"[]"` | Array of `{status, timestamp, error}` objects — last 10 entries |

### TailscaleConnection (in-memory state)

Managed by `VpnTunnelManager` as a `StateFlow<VpnConnectionState>`. Not persisted — re-derived on each connection.

| Field | Type | Notes |
|-------|------|-------|
| `status` | VpnConnectionStatus | DISCONNECTED / CONNECTING / CONNECTED / ERROR |
| `localIp` | String? | Tailscale IP (e.g., `100.xxx.xx.x`) |
| `dnsName` | String? | Tailscale DNS name |
| `lastError` | String? | Error message for ERROR status |
| `retryCount` | Int | Consecutive retry attempts |
| `connectedSince` | Long? | Epoch ms when connection established |

## Validation Rules

### Hostname Sanitization (FR-006, FR-007)

```
input: user-provided hostname string
1. trim whitespace
2. lowercase()
3. replace [^a-z0-9-] with "-"
4. collapse consecutive "-" to single "-"
5. trim leading/trailing "-"
6. truncate to 63 chars
7. if empty after sanitization, generate default: "lovyn-<random-4chars>"
```

### Auth Key Validation (FR-001, FR-011)

```
input: user-provided auth key string
1. must not be blank
2. format check: starts with "tskey-" or "tskey-auth-"
3. passed to tsnet.Server.Start() — runtime validates with Tailscale coordination server
4. on failure: surface error message from tsnet (expired, revoked, invalid format)
```

## State Transitions

### Tailscale Connection

```
DISCONNECTED → CONNECTING (user taps Connect)
CONNECTING → CONNECTED (tsnet reports IP)
CONNECTING → ERROR (tsnet fails or timeout)
CONNECTED → DISCONNECTED (user taps Disconnect, or network lost)
ERROR → DISCONNECTED (user taps Retry, or network restored)
ERROR → CONNECTING (auto-retry on network recovery)
```

### Onboarding Flow

```
NOT_STARTED → PROFILE_ENTRY (first app launch after auth)
PROFILE_ENTRY → COMPLETE (user saves profile)
COMPLETE → EDITING (user opens settings)
EDITING → COMPLETE (user saves edits)
```
