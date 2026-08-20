# Module Public API Contracts

## Purpose

Define the public API of each module — the interfaces and classes that other
modules are allowed to consume. Everything not listed here is considered
internal and subject to change without notice.

---

## Layer 0 — DataSource

### Package: `data.local`

**Public API**:
| Class | Kind | Consumers | Description |
|-------|------|-----------|-------------|
| `DatabaseProvider` | `object` | All data-layer modules | Singleton Room database accessor |
| `AppDatabase` | `abstract class` | DatabaseProvider only | Room database definition |

**Internal** (not for external use):
- All `entity/*` classes — consumed only through DAO interfaces
- All `dao/*` interfaces — consumed only through repository implementations
- `Converters` — Room type converters, internal to Room

### Package: `data.model`

**Public API**:
| Class | Kind | Consumers | Description |
|-------|------|-----------|-------------|
| `Message` | `data class` | repository, viewmodel | Domain message model |
| `User` | `data class` | repository, viewmodel | Domain user model |
| `Couple` | `data class` | repository, viewmodel | Couple relationship model |
| `CalendarTask` | `data class` | repository, viewmodel | Calendar task model |
| `UserStatus` | `data class` | repository, viewmodel | User presence/status model |
| `SyncModels` (all) | `data class` | sync, repository | Sync protocol payloads |

### Package: `network`

**Public API**:
| Class | Kind | Consumers | Description |
|-------|------|-----------|-------------|
| `HttpClientProvider` | `object` | sync, repository | Ktor HttpClient singleton |

---

## Layer 1 — Repository

### Package: `data.repository`

**Public API**:
| Interface | Consumers | Description |
|-----------|-----------|-------------|
| `IChatRepository` | ViewModel | Chat CRUD, message send/receive |
| `IUserRepository` | ViewModel | User profile, pairing |
| `ICalendarRepository` | ViewModel | Calendar task CRUD |
| `SettingsRepository` | ViewModel | App settings read/write |
| `BlueskyRepository` | ViewModel | Bluesky social integration |
| `RepositoryProvider` | ViewModel, sync | Service locator for repos |

**Internal only**:
- `LocalChatRepository`, `LocalUserRepository`, `LocalCalendarRepository`
- `MockChatRepository`, `MockUserRepository`
- All implementation details

---

## Layer 2 — ViewModel

### Package: `ui/screens` (ViewModel classes), `ui/viewmodel`

**Public API**:
| Class | Kind | Consumers | Description |
|-------|------|-----------|-------------|
| `ChatViewModel` | `class` | ChatScreen | Message list, sending, reactions |
| `MapViewModel` | `class` | MapScreen | Location tracking, places |
| `HomeViewModel` | `class` | HomeScreen | Feed, home state |
| `CalendarViewModel` | `class` | CalendarScreen | Calendar task state |
| `FeedViewModel` | `class` | FeedScreen | Social feed state |
| `PartnerProfileViewModel` | `class` | PartnerProfileScreen | Partner profile state |
| `ChatSettingsViewModel` | `class` | ChatSettingsScreen | Chat settings state |
| `CameraViewModel` | `class` | CustomCameraScreen | Camera state |
| `BackupViewModel` | `class` | BackupScreen | Backup state |
| `RelationshipViewModel` | `class` | RelationshipScreen | Relationship state |

ViewModels expose state via `StateFlow` and actions via public methods.

---

## Layer 3 — UI

### Package: `ui/screens` (Screen composables), `ui/components`, `ui/theme`

**Public API**:
| Component | Kind | Consumers | Description |
|-----------|------|-----------|-------------|
| All `@Composable` functions | Composable functions | NavGraph, other screens | Screen-level composables |
| `CommonComponents` | `object` | All screens | Shared reusable composables |
| Theme colors/typography | Values | All screens | Design tokens |

**Internal**:
- `ui/components/chat/*` — Chat-specific components, internal to ChatScreen
- Screen-specific helper composables

---

## Layer 4 — Workers, Sync, Notification, Widget

### Package: `worker`

**Public API**:
| Class | Kind | Consumers | Description |
|-------|------|-----------|-------------|
| All `Worker` subclasses | `class` | WorkManager (via reflection) | Background jobs |

**Contract**: Workers are enqueued via `WorkManager.enqueue()` only.
No direct instantiation by other modules.

### Package: `sync`

**Public API**:
| Class | Kind | Consumers | Description |
|-------|------|-----------|-------------|
| `LovynSyncServer` | `class` | Application | HTTP server for peer-to-peer sync |
| `ConnectivityService` | `class` | Application | Network state observer |

### Package: `notification`

**Public API**:
| Class | Kind | Consumers | Description |
|-------|------|-----------|-------------|
| `NotificationHelper` | `object` | sync, worker, ui | Create/show notifications |

### Package: `widget`

**Public API**:
| Class | Kind | Consumers | Description |
|-------|------|-----------|-------------|
| `LovynWidget` | `class` | Glance (via provider) | Home screen widget |
| `LovynWidgetReceiver` | `class` | Android (via manifest) | Widget broadcast receiver |

---

## Layer 5 — Util

### Package: `util`

**Public API**:
| Class | Kind | Consumers | Description |
|-------|------|-----------|-------------|
| `Logger` | `object` | All modules | Structured logging (currently violates layer rules — see V006) |
| All utilities | various | All modules | Pure algorithmic/formatting functions |

**Restriction**: `util` classes MUST NOT import from `data.local` or any
data-accessing module. Data-accessing utilities are migrating to dedicated
services.
