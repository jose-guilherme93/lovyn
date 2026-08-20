# Architecture Quickstart (5-minute read)

## Layer Structure

```
  UI ──→ ViewModel ──→ Repository ──→ DataSource
   │                      │
   └── Util (pure funcs)  └── Network, Worker*, Widget*
```

- **UI** (`ui/screens/`, `ui/components/`, `ui/viewmodel/`): Compose screens and ViewModels.
- **Repository** (`data/repository/`): Interfaces and implementations that abstract data access.
- **DataSource** (`data/local/`, `data/model/`): Room DAOs, entities, domain models.
- **Worker/Sync/Notification/Widget** (`worker/`, `sync/`, `notification/`, `widget/`): Background infra — depend on DataSource only.
- **Util** (`util/`): **Pure functions only** — never import `DatabaseProvider` or DAOs.

\* Workers and Widgets are accessed from repositories through interfaces (`IWorkerEnqueuer`, `IWidgetUpdater`) to avoid circular dependencies.

## Layer Rules (L001-L030)

30 rules enforce dependency direction. Key highlights:

| Do | Don't |
|----|-------|
| ViewModel → Repository (via interface) | ❌ ViewModel → DAO |
| Repository → DataSource (via DAO) | ❌ Repository → Worker/Widget |
| Util → pure functions | ❌ Util → DatabaseProvider |
| Worker → DataSource (direct) | ❌ Worker → Repository |

Full rule table: `specs/coding_standards.md` → Architecture section.

## Running Architecture Tests

```bash
# All unit tests (includes architecture)
./gradlew :app:testDebugUnitTest

# Architecture tests only
./gradlew :app:testDebugUnitTest --tests "*ArchitectureLayerTest*"

# Repository tests only
./gradlew :app:testDebugUnitTest --tests "*data.repository*"
```

## Adding a New Feature

1. Define domain model in `data/model/`.
2. Create/update Room entity + DAO in `data/local/`.
3. Write migration in `DatabaseProvider.kt` (no `fallbackToDestructiveMigration()`).
4. Create repository interface in `data/repository/` + impl.
5. Wire in `RepositoryProvider.kt` or Hilt `AppModule.kt`.
6. Use repository from ViewModel — never import DAO directly.
7. Add unit tests for the repository (CO coverage for all public methods).
8. Verify: `./gradlew :app:testDebugUnitTest` passes.

## Key References

| What | Where |
|------|-------|
| Full layer rules | `specs/002-modular-codebase-analysis/contracts/layer-rules.md` |
| Coding standards | `specs/coding_standards.md` |
| Database policy | `specs/database_policy.md` |
| Testing policy | `specs/testing_policy.md` |
| Architecture enforcement test | `app/src/test/java/.../ArchitectureLayerTest.kt` |
| Architecture definitions | `app/src/test/java/.../ArchitectureDefinition.kt` |
| Architecture map | `specs/architecture_map.md` |
