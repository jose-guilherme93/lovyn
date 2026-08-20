# Coding Standards

- **Status**: `Final`
- **Author**: `AI Agent`
- **Created Date**: `2026-06-10`
- **Last Updated**: `2026-06-11`

---

## Language & Style

- **Kotlin** with Jetpack Compose. Follow official Kotlin Coding Conventions.
- Use `val` over `var` unless mutation is strictly required.
- Use `private` visibility by default. Increase visibility only when needed.
- No wildcard imports (`import com.example.lovyn.*`). Explicit imports only.

## Composables

- **Hoist lambdas** outside `LazyColumn` items and wrap in `remember` / `rememberUpdatedState`.
- **Cache derived values** with `remember` or `derivedStateOf` instead of recomputing on every frame.
- **Avoid blocking calls** (file I/O, DB queries) in composable bodies. Use `LaunchedEffect` + `Dispatchers.IO`.
- **Use `DisposableEffect`** to manage lifecycle-aware resources (e.g., `ExoPlayer`, sensor listeners).
- **Wrap item-specific lambdas** in `remember(itemId)` to avoid unnecessary recomposition.

## ViewModels

- Expose state via `StateFlow` / `MutableStateFlow`. Never expose mutable state directly.
- Use `viewModelScope` for coroutine launch.
- Avoid Android framework references in ViewModels. Use repositories / use cases.

## Data Layer

- Room entities are `data class` annotated with `@Entity`.
- DAOs return `Flow<T>` for observable reads, `suspend fun` for writes.
- Repositories abstract data sources. ViewModels depend on interfaces, not concrete implementations.

## Naming Conventions

| Element | Convention | Example |
| :--- | :--- | :--- |
| Composable functions | PascalCase | `ChatBubble`, `AudioPlayer` |
| ViewModels | PascalCase + `ViewModel` suffix | `ChatViewModel` |
| Repositories | PascalCase + `Repository` suffix | `LocalChatRepository` |
| DAOs | PascalCase + `Dao` suffix | `MessageDao` |
| Entities | PascalCase + `Entity` suffix | `MessageEntity` |
| Test classes | Same name + `Test` suffix | `ChatViewModelTest` |

## Architecture

Strict **Clean Architecture** layers:

```
UI (Compose) → ViewModel → Repository (interface) → Repository (impl) → Data (Room / Network)
```

- UI layer never accesses DAOs or databases directly.
- ViewModels never access Android `Context`, `View`, or `Bundle`.
- Repositories handle data source orchestration and error mapping.

### Automated Enforcement (Layer Rules)

Rules L001-L030 are enforced automatically by `ArchitectureLayerTest.kt` (`app/src/test/java/com/example/lovyn/ArchitectureLayerTest.kt`) via Konsist. Run `./gradlew testDebugUnitTest` to verify.

| Rule ID | Source Layer | Target Layer | Allowed? | Notes |
|---------|-------------|--------------|----------|-------|
| L001 | UI | ViewModel | ✅ | Via `viewModel()` / constructor |
| L002 | UI | Repository | ❌ | Must go through ViewModel |
| L003 | UI | DataSource | ❌ | Direct DAO/entity access forbidden |
| L004 | UI | Worker | ❌ | Must enqueue via WorkManager only |
| L005 | UI | Util | ✅ | Via import |
| L006 | ViewModel | Repository | ✅ | Via interface only |
| L007 | ViewModel | DataSource | ❌ | Must go through Repository |
| L008 | ViewModel | Worker | ❌ | Must go through Repository |
| L009 | ViewModel | Util | ✅ | Via import |
| L010 | ViewModel | UI | ❌ | ViewModels must not import UI composables |
| L011 | Repository | DataSource | ✅ | Via interface only |
| L012 | Repository | Worker | ❌ | Circular dependency risk |
| L013 | Repository | Widget | ❌ | Circular dependency risk |
| L014 | Repository | UI | ❌ | Clean Architecture violation |
| L015 | Repository | ViewModel | ❌ | Repository must not depend on ViewModel |
| L016 | Repository | Network | ✅ | Via HttpClientProvider |
| L017 | Repository | Util | ✅ | For pure utility functions |
| L018 | DataSource | Repository | ❌ | DataSource must not depend on Repository |
| L019 | DataSource | Any outer layer | ❌ | Must be the innermost layer |
| L020 | Worker | DataSource | ✅ | Expected — workers access DB directly |
| L021 | Worker | Repository | ❌ | Must access data directly |
| L022 | Worker | UI | ❌ | Workers must not import UI classes |
| L023 | Sync | DataSource | ✅ | Expected |
| L024 | Sync | Repository | ❌ | Must access data directly |
| L025 | Sync | Widget | ❌ | Circular dependency risk |
| L026 | Notification | DataSource | ✅ | Expected |
| L027 | Notification | Any outer layer | ❌ | Must be independent |
| L028 | Widget | DataSource | ✅ | Expected |
| L029 | Widget | Repository | ❌ | Must access data directly |
| L030 | Util | DataSource | ❌ | Must be pure functions only |

For detailed rule definitions and exception policy, see `specs/002-modular-codebase-analysis/contracts/layer-rules.md`.

## What to Avoid

- `globalScope` — always use a scoped `CoroutineScope`.
- `runBlocking` in production code (acceptable only in tests).
- `!!` — prefer `?.let`, `?:`, or `requireNotNull()`.
- Mutable collections exposed from ViewModels — use `StateFlow` with immutable collections.
- Large composables — extract into smaller, focused components.
