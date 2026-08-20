# Lovyn Architecture Rules for AI Agents

This project follows **Clean Architecture** with strict layer rules enforced by `ArchitectureLayerTest.kt` (via Konsist).

## Layer Dependency Direction

```
UI → ViewModel → Repository (interface) → Repository (impl) → Data (Room/Network)
```

- **UI** (`ui/screens/`, `ui/components/`, `ui/viewmodel/`): depends on ViewModel + Util
- **ViewModel** (`ui/viewmodel/`, `ui/screens/*ViewModel.kt`): depends on Repository (via interface) + Util
- **Repository** (`data/repository/`): depends on DataSource + Network + Util
- **DataSource** (`data/local/`, `data/model/`): innermost layer — no dependencies outward
- **Worker/Sync/Notification/Widget**: depend on DataSource only
- **Util** (`util/`): PURE functions only — NO data layer access

## Key Forbidden Patterns (Konsist-enforced)

| Pattern | Rule | Example |
|---------|------|---------|
| ViewModel → DAO | L007 | ❌ `settingsDao().getSettings()` — use `SettingsRepository` |
| UI → DAO | L003 | ❌ `db.messageDao()` in screen — go through ViewModel |
| Repository → Worker | L012 | ❌ `MessageSenderWorker` import — use `IWorkerEnqueuer` |
| Repository → Widget | L013 | ❌ `LovynWidget` import — use `IWidgetUpdater` |
| Util → DataSource | L030 | ❌ `DatabaseProvider` in util — use repository interface |

## Migration Policy (Room Database)

- `fallbackToDestructiveMigration()` is **forbidden** (removed in T040).
- Always write explicit `Migration` objects for schema changes.
- The current DB version chain: 1→2→3→4→5→...→40 is fully covered.

## Quick Reference

- Run tests: `./gradlew :app:testDebugUnitTest`
- Architecture rules: `specs/coding_standards.md` (Architecture section)
- Full layer rules: `specs/002-modular-codebase-analysis/contracts/layer-rules.md`
- DB policy: `specs/database_policy.md`
- Testing policy: `specs/testing_policy.md`
