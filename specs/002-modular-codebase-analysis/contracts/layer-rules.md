# Layer Dependency Rules

## Architecture Overview

```
  ┌─────────────────────────────────────────────┐
  │                   UI Layer                   │
  │  ui/screens · ui/components · ui/theme      │
  │  ui/viewmodel · ui/LovynNavGraph            │
  └──────────────┬──────────────────────────────┘
                 │  depends on
                 ▼
  ┌─────────────────────────────────────────────┐
  │               ViewModel Layer                │
  │  ui/screens/*ViewModel.kt                    │
  │  ui/viewmodel/*ViewModel.kt                  │
  └──────────────┬──────────────────────────────┘
                 │  depends on (interfaces only)
                 ▼
  ┌─────────────────────────────────────────────┐
  │              Repository Layer                │
  │  data/repository/ interfaces + impls        │
  └──────────────┬──────────────────────────────┘
                 │  depends on
                 ▼
  ┌─────────────────────────────────────────────┐
  │              DataSource Layer                │
  │  data/local · data/model · network          │
  └──────────────┬──────────────────────────────┘
                 │
                 │  (workers/sync/notification/widget are
                 │   independent — depend on data only)
                 ▼
  ┌─────────────────────────────────────────────┐
  │          Background/Infrastructure           │
  │  worker/ · sync/ · notification/ · widget/   │
  └─────────────────────────────────────────────┘

  ┌─────────────────────────────────────────────┐
  │           Utility Layer (shared)             │
  │  util/ — PURE functions only                │
  │  NO data layer access allowed               │
  └─────────────────────────────────────────────┘
```

## Dependency Direction Rules

| Rule ID | Source Layer | Target Layer | Allowed? | Notes |
|---------|-------------|--------------|----------|-------|
| L001 | UI | ViewModel | ✅ | Via `viewModel()` / constructor |
| L002 | UI | Repository | ❌ | Must go through ViewModel |
| L003 | UI | DataSource | ❌ | Direct DAO/entity access forbidden |
| L004 | UI | Worker | ❌ | Must enqueue via WorkManager only |
| L005 | UI | Util | ✅ | Via import |
| L006 | ViewModel | Repository | ✅ | Via interface only |
| L007 | ViewModel | DataSource | ❌ | Must go through Repository |
| L008 | ViewModel | Worker | ❌ | Must go through Repository (see R006) |
| L009 | ViewModel | Util | ✅ | Via import |
| L010 | ViewModel | UI | ❌ | ViewModels must not import UI composables |
| L011 | Repository | DataSource | ✅ | Via interface only |
| L012 | Repository | Worker | ❌ | Circular dependency risk (see V002) |
| L013 | Repository | Widget | ❌ | Circular dependency risk (see V003, V004) |
| L014 | Repository | UI | ❌ | Clean Architecture violation |
| L015 | Repository | ViewModel | ❌ | Repository must not depend on ViewModel |
| L016 | Repository | Network | ✅ | Via HttpClientProvider |
| L017 | Repository | Util | ✅ | For pure utility functions |
| L018 | DataSource | Repository | ❌ | DataSource must not depend on Repository |
| L019 | DataSource | Any outer layer | ❌ | Must be the innermost layer |
| L020 | Worker | DataSource | ✅ | Expected — workers access DB directly |
| L021 | Worker | Repository | ❌ | Must access data directly (not through Repository) |
| L022 | Worker | UI | ❌ | Workers must not import UI classes |
| L023 | Sync | DataSource | ✅ | Expected |
| L024 | Sync | Repository | ❌ | Must access data directly |
| L025 | Sync | Widget | ❌ | Circular dependency risk (see V004) |
| L026 | Notification | DataSource | ✅ | Expected |
| L027 | Notification | Any outer layer | ❌ | Must be independent |
| L028 | Widget | DataSource | ✅ | Expected |
| L029 | Widget | Repository | ❌ | Must access data directly |
| L030 | Util | DataSource | ❌ | Must be pure functions only |

## Exception Policy

Exceptions to these rules are allowed only with:
1. Documented rationale in this file
2. A migration plan to eliminate the exception
3. Expiry date for the exception

### Current Exceptions

| Exception ID | Rule Violated | Location | Rationale | Expiry |
|-------------|--------------|----------|-----------|--------|
| E001 | L007 | MapViewModel.kt | Accesses DAOs directly (historical) | Post-migration TBD |
| E002 | L007 | ChatViewModel.kt | Accesses DAOs directly (historical) | Post-migration TBD |
| E003 | L007 | HomeViewModel.kt | Accesses DAOs directly (historical) | Post-migration TBD |
| E004 | L007 | FeedViewModel.kt | Accesses DAOs directly (historical) | Post-migration TBD |
| E005 | L007 | CalendarViewModel.kt | Accesses DAOs directly (historical) | Post-migration TBD |
| E006 | L007 | PartnerProfileViewModel.kt | Accesses DAOs directly (historical) | Post-migration TBD |
| E007 | L007 | ChatSettingsViewModel.kt | Accesses DAOs directly (historical) | Post-migration TBD |
| E008 | L007 | LogsScreen.kt | Accesses DAOs directly (historical) | Post-migration TBD |
| E009 | L007 | DetailedLogsScreen.kt | Accesses DAOs directly (historical) | Post-migration TBD |
| E010 | L007 | ProfileScreen.kt | Accesses DAOs directly (historical) | Post-migration TBD |
| E011 | L007 | StorageManagementScreen.kt | Accesses DAOs directly (historical) | Post-migration TBD |
| E012 | L007 | ShareActivity.kt | Accesses DAOs directly (historical) | Post-migration TBD |
| E013 | L007 | SettingsScreen.kt | Accesses DAOs directly (historical) | Post-migration TBD |
| E014 | L007 | CameraViewModel.kt | Accesses DAOs directly (historical) | Post-migration TBD |
| E015 | L012 | LocalChatRepository.kt | Schedules MessageSenderWorker directly | Post-migration TBD |
| E016 | L013 | LocalUserRepository.kt | Updates LovynWidget directly | Post-migration TBD |
| E017 | L013 | LovynSyncServer.kt | Updates LovynWidget directly | Post-migration TBD |
| E018 | L030 | Logger.kt | Accesses database for log persistence | Post-migration TBD |
| E019 | L030 | GeocoderUtils.kt | Accesses database for geocode cache | Post-migration TBD |
| E020 | L030 | BackupManager.kt | Accesses database for backup | Post-migration TBD |

## Enforcement

1. **Phase 1**: Manual verification during code review against these rules
2. **Phase 2**: Automated checks via Konsist or custom Gradle task
3. **Phase 3 (target)**: CI pipeline blocks PRs with new violations
