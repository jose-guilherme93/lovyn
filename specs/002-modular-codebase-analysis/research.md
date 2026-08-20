# Research: Codebase Modularization & Analysis

## Phase 0 — Codebase Investigation Findings

### Decision 1: Layer violation scope

**Decision**: Systematic layer violation — 19 UI-layer files directly access
Room database/entities, bypassing repositories entirely.

**Rationale**: Every ViewModel injected with `DatabaseProvider` instead of
a repository interface creates a maintenance liability: changing the data layer
impacts ViewModels directly, and ViewModels cannot be unit-tested without an
actual database.

**Evidence**:
- `MapViewModel.kt`, `HomeViewModel.kt`, `ChatViewModel.kt`, `FeedViewModel.kt`,
  `CalendarViewModel.kt`, `PartnerProfileViewModel.kt`, `LogsScreen.kt`,
  `DetailedLogsScreen.kt`, `ProfileScreen.kt`, `StorageManagementScreen.kt`,
  `ChatSettingsViewModel.kt`, `SettingsScreen.kt`, `ChatScreen.kt`,
  `FeedScreen.kt`, `HomeScreen.kt`, `MapScreen.kt`, `ChatProfileScreen.kt`,
  `ShareActivity.kt`, `CameraViewModel.kt`
- Most access `DatabaseProvider.getDatabase()` then call DAO methods directly

**Alternatives considered**:
- Accept current state and only enforce going forward — rejected because
  existing violations set a bad precedent and make new developers copy the pattern
- Big-bang rewrite — rejected; incremental migration preserves history and
  reduces risk

### Decision 2: Circular dependencies detection

**Decision**: Two bidirectional circular dependency chains found:

1. `worker.MessageSenderWorker` ↔ `data.repository.LocalChatRepository`
   (via `androidx.work.*` import in LocalChatRepository)
2. `widget.LovynWidget` ↔ `data.repository.LocalUserRepository`
   (via `com.example.lovyn.widget.LovynWidget` import in LocalUserRepository)
3. `widget.LovynWidget` ↔ `sync.LovynSyncServer`
   (via `widget.LovynWidget` import in LovynSyncServer)

**Rationale**: Circular chains prevent independent compilation, testing, and
deployment of these modules. They also make the dependency graph hard to reason
about.

**Resolution strategy**: Extract the specific functionality (triggering a
work/update) behind an interface in the data layer, implemented by a service
in the outer layer via dependency injection.

### Decision 3: DatabaseProvider destructive migration

**Decision**: `DatabaseProvider.kt` uses `fallbackToDestructiveMigration()`
which contradicts `database_policy.md` rule forbidding it.

**Rationale**: Destructive migration deletes user data silently on schema
changes — catastrophic for a production app with user-generated content.

**Resolution**: Replace with proper migration strategy per existing
`database_policy.md` rules. Add a schema version history.

### Decision 4: Test coverage baseline

**Decision**: Only 2 ViewModels (ChatViewModel, MapViewModel) and 2 utilities
(LocationUtils, StickerManager) have tests. ~85+ source files across 15+
packages have zero coverage.

**Rationale**: Without test coverage, refactoring into proper layer boundaries
carries high risk of regression.

**Resolution**: Write repository-layer tests and integration tests as
prerequisites for any structural refactoring. Focus on the data layer first
since it is the most-depended-upon package.

### Decision 5: Utility layer data access

**Decision**: `util/Logger.kt`, `util/GeocoderUtils.kt`, and
`util/BackupManager.kt` access the database directly.

**Rationale**: This forces any class that needs logging or geocoding to
transitively depend on the Room database layer, violating the dependency
inversion principle.

**Resolution**: Move data-accessing utility functionality into dedicated
service/repository classes in the data layer. Keep `util` for pure algorithmic
and formatting functions only.

### Decision 6: Architecture enforcement tooling

**Decision**: Use Gradle's `archives`-based dependency analysis or a
lightweight architecture test framework (e.g., ArchUnit equivalent for Kotlin,
or a custom Gradle task with dependency checks).

**Rationale**: Manual review is insufficient — build-time enforcement ensures
violations are caught before merge.

**Alternatives considered**:
- Konsist library (Kotlin linter for architecture) — best option
- Custom Gradle plugin writing — more effort, less maintainable
- Manual code review — insufficient at scale

### Decision 7: Documentation updates needed

**Decision**: The existing `specs/coding_standards.md`, `testing_policy.md`,
and `database_policy.md` are marked "Under Development" and should be finalized
as part of this effort.

**Rationale**: Specs that are "under development" are not followed. Finalizing
them provides a single source of truth for all architectural rules.

---

## Consolidated Violation Register

| ID | Severity | Category | Location | Description |
|---|---|---|---|---|
| V001 | Critical | Layer Violation | 19 ViewModel/Screen files | Direct DAO/entity access bypassing repositories |
| V002 | Critical | Circular Dep | LocalChatRepository ↔ worker | Repository schedules WorkManager jobs directly |
| V003 | Critical | Circular Dep | LocalUserRepository ↔ widget | Repository triggers widget update directly |
| V004 | Critical | Circular Dep | LovynSyncServer ↔ widget | Server triggers widget update directly |
| V005 | Critical | Data Loss Risk | DatabaseProvider.kt:29 | `fallbackToDestructiveMigration()` destroys user data |
| V006 | Major | Layer Violation | util/Logger.kt, GeocoderUtils.kt, BackupManager.kt | Utility classes access database directly |
| V007 | Major | Test Gap | All packages except Chat, Map, LocationUtils | ~85+ source files untested |
| V008 | Minor | Doc Drift | specs/coding_standards.md | "Under Development" — rules defined but not enforced |
| V009 | Minor | Doc Drift | specs/database_policy.md | "Under Development" — rule forbidding destructive migration already violated |
| V010 | Minor | Doc Drift | specs/testing_policy.md | "Under Development" — coverage far below stated requirements |
