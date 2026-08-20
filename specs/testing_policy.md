# Testing Policy

- **Status**: `Final`
- **Author**: `AI Agent`
- **Created Date**: `2026-06-10`
- **Last Updated**: `2026-06-11`

---

## Cardinal Rules

1. **Never delete existing tests.** Every test is a safeguard against regressions.
2. **Always create unit tests for every new function or behavior.** If you add a public or internal function, it must have at least one corresponding test.
3. **Never comment out or disable tests** to make CI pass. Fix the code instead.
4. **Architecture tests (`ArchitectureLayerTest.kt`) must always pass.** They enforce layer rules L001-L030 and are part of the default `testDebugUnitTest` suite.

## Where to Place Tests

| Test Type | Location | Example |
| :--- | :--- | :--- |
| Unit test (ViewModel) | `app/src/test/java/com/example/lovyn/ui/screens/` | `ChatViewModelTest.kt` |
| Unit test (Repository) | `app/src/test/java/com/example/lovyn/data/repository/` | `LocalChatRepositoryTest.kt` |
| Unit test (Utility) | `app/src/test/java/com/example/lovyn/util/` | `MediaUtilsTest.kt` |
| Architecture test | `app/src/test/java/com/example/lovyn/` | `ArchitectureLayerTest.kt` |
| Instrumented test | `app/src/androidTest/java/com/example/lovyn/` | `ChatScreenTest.kt` |

## Naming

- Class: `{TargetClass}Test` (e.g., `ChatViewModelTest`).
- Method: `` `{description}` `` using backtick names for readability.
  ```kotlin
  @Test
  fun `sendMessage should add message to state when successful`()
  ```

## What to Test

- **ViewModel**: state transitions, side-effect emissions, error handling.
- **Repository**: data source selection, caching behavior, error mapping — every public method must have at least one test.
- **Repository interface impls**: verify delegation to DAOs and interaction with injected collaborators (workers, widgets).
- **Utility functions**: edge cases, null inputs, boundary values.
- **DAO queries**: use Room in-memory database in instrumented tests.
- **Architecture rules**: enforced by `ArchitectureLayerTest.kt` — verify dependency direction between all layers.

## What NOT to Test

- Composable rendering logic (prefer manual verification for UI).
- Generated code (Room migrations, data binding).
- Third-party library behavior.

## Running Tests

```bash
# Unit tests (includes architecture tests)
./gradlew :app:testDebugUnitTest

# Instrumented tests
./gradlew :app:connectedAndroidTest

# Single test class
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.ui.screens.ChatViewModelTest"

# Architecture tests only
./gradlew :app:testDebugUnitTest --tests "*ArchitectureLayerTest*"

# Repository tests only
./gradlew :app:testDebugUnitTest --tests "*data.repository*"
```

## Coverage Expectation

- Every new `if` branch in business logic must be covered.
- Every new `sealed class` / `sealed interface` branch must be covered.
- Error / exception paths must be tested, not just happy paths.
- Every repository implementation must have tests covering all public methods.
