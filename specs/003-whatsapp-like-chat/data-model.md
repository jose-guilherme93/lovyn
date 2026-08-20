# Data Model: WhatsApp-like Chat Foundation

## New Entities

### ChatTheme
| Field | Type | Description |
|-------|------|-------------|
| `id` | Long (PK, auto) | Unique identifier |
| `name` | String | Display name (e.g., "Dark", "Pastel") |
| `primaryColor` | Long (ARGB int) | Primary accent color |
| `secondaryColor` | Long (ARGB int) | Secondary accent color |
| `bubbleColorSelf` | Long (ARGB int) | Outgoing message bubble color |
| `bubbleColorOther` | Long (ARGB int) | Incoming message bubble color |
| `backgroundColor` | Long (ARGB int) | Chat background color |
| `textColorPrimary` | Long (ARGB int) | Primary text color |
| `textColorSecondary` | Long (ARGB int) | Secondary/subtitle text color |
| `isDefault` | Boolean | If true, this is the system default theme |

Presets (seeded on first launch):
1. **System Default** — follows device light/dark mode
2. **Dark** — true dark background
3. **High Contrast** — maximum readability
4. **Pastel** — soft colors
5. **Vibrant** — bold saturated colors

### MessageFts (FTS4 virtual table)
| Column | Type | Source |
|--------|------|--------|
| `content` | TEXT | `MessageEntity.content` |

- `content=MessageEntity` links FTS to the real table
- `languageId=binary` for Portuguese text handling
- Not a real table — SQLite virtual table managed by Room

## Existing Entity Changes

### MessageEntity (new fields)
| Field | Type | Nullable | Description |
|-------|------|----------|-------------|
| `audioDurationMs` | Long | Yes | Duration of voice message in milliseconds |
| `audioWaveform` | ByteArray (BLOB) | Yes | Normalized amplitude samples for waveform rendering |
| `audioLocalPath` | String | Yes | Local path to downloaded/recorded audio file |
| `mediaOriginalSize` | Long | Yes | Original file size in bytes before compression |
| `mediaCompressedSize` | Long | Yes | Compressed file size in bytes |
| `mediaCleanupEligibleDate` | Long (epoch ms) | Yes | Date when local media file can be deleted |
| `mediaLocalPath` | String | Yes | Local path to compressed media file (nullable after cleanup) |

### ChatSettings (new fields)
| Field | Type | Default | Description |
|-------|------|---------|-------------|
| `themeId` | Long | 1 (System Default) | Selected theme ID |
| `wallpaperPath` | String | null | Local path to custom wallpaper image |
| `wallpaperDimLevel` | Float | 0.3f | Dimming overlay alpha (0.0–1.0) |
| `autoDownloadWifiOnly` | Boolean | true | Auto-download media only on Wi-Fi |
| `mediaRetentionDays` | Int | 30 | Days before eligible for smart cleanup |
| `smartCleanupEnabled` | Boolean | true | Auto-delete old local media files |

## Validation Rules

1. `audioDurationMs` must be > 0 when `audioLocalPath` is non-null
2. `mediaCompressedSize` must be <= `mediaOriginalSize` (or null if original not tracked)
3. `mediaCleanupEligibleDate` must be in the future at creation time
4. `wallpaperDimLevel` clamped to [0.0, 1.0]
5. `mediaRetentionDays` must be >= 1 and <= 365
6. Theme `id = 1` (`isDefault = true`) must always exist (guaranteed by seed)

## State Transitions (Audio Recording)

```
IDLE → RECORDING → (PREVIEW ↔ PLAYING) → SENT
                    ↘ CANCELLED
```

- IDLE: no recording in progress
- RECORDING: microphone active, timer running, waveform building
- PREVIEW: recording finished, ready to play or send
- PLAYING: audio playback active
- SENT: message dispatched
- CANCELLED: recording discarded, return to IDLE

## State Transitions (Media Cleanup)

```
SENT → ELIGIBLE → CLEANED
```

- SENT: media file present locally
- ELIGIBLE: `mediaRetentionDays` elapsed since send date
- CLEANED: local file deleted, `mediaLocalPath = null`, thumbnail preserved
