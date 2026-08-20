# Quickstart: Codebase Modularization & Analysis

## Prerequisites

- Bash shell
- Android Studio or IntelliJ IDEA (for source navigation)
- `git` for branch management

## Audit Verification

### 1. Run Architecture Dependency Analysis

```bash
# Generate a package-level dependency graph
find app/src/main/java/com/example/lovyn -name "*.kt" -exec grep -h "^import com.example.lovyn" {} \; \
  | sort | uniq -c | sort -rn \
  > build/dependency-report.txt
```

**Expected**: A sorted list of all cross-package imports, grouped by frequency.
This is the raw data for the audit report.

### 2. Verify Layer Violations

Check that ViewModels and UI screens do NOT import directly from `data.local`:

```bash
# Count direct data.local imports in UI-layer files
echo "=== ViewModels with direct data.local imports ==="
grep -rn "import com.example.lovyn.data.local" \
  app/src/main/java/com/example/lovyn/ui/screens/*ViewModel.kt \
  app/src/main/java/com/example/lovyn/ui/viewmodel/ || echo "None found (PASS)"

echo "=== Screens with direct data.local imports ==="
grep -rn "import com.example.lovyn.data.local" \
  app/src/main/java/com/example/lovyn/ui/screens/*Screen.kt || echo "None found (PASS)"
```

**Expected (final)**: Zero results for both commands. All violations have been resolved by the US2 refactoring (T020-T045).

### 3. Verify Circular Dependencies

Check that Repository layer does NOT import from Worker, Widget, or UI:

```bash
echo "=== Repository imports from outer layers ==="
grep -rn "import com.example.lovyn.worker\|import com.example.lovyn.widget\|import com.example.lovyn.ui" \
  app/src/main/java/com/example/lovyn/data/repository/ || echo "None found (PASS)"
```

**Expected (final)**: Zero results. ViewModels now use repository interfaces, not DAOs directly. Repositories use `IWorkerEnqueuer`/`IWidgetUpdater` interfaces instead of concrete class imports.

### 4. Verify Utility Layer Purity

Check that util package does NOT import from data.local:

```bash
echo "=== Util imports from data.local ==="
grep -rn "import com.example.lovyn.data.local" \
  app/src/main/java/com/example/lovyn/util/ || echo "None found (PASS)"
```

**Expected (final)**: Zero results. Utility classes (Logger, GeocoderUtils, BackupManager) now use repository interfaces injected via `RepositoryProvider` instead of importing `DatabaseProvider` or DAOs directly.

## Build Verification

```bash
# Full build — must pass after every refactoring step
./gradlew assembleDebug

# Unit tests (includes architecture tests and repository tests)
./gradlew testDebugUnitTest

# Architecture tests only
./gradlew testDebugUnitTest --tests "*ArchitectureLayerTest*"

# Repository tests only
./gradlew testDebugUnitTest --tests "*data.repository*"

# Instrumented tests
./gradlew connectedDebugAndroidTest
```

**Expected**: BUILD SUCCESSFUL. `testDebugUnitTest` passes with 0 architecture violations, 2 pre-existing test failures (flaky `ChatViewModelTest` + `MapViewModelTest`). All repository tests (LogRepositoryImpl, GeocodeCacheRepositoryImpl, LocalChatRepository, LocalUserRepository) pass.

## Documentation Validation

```bash
# Verify violation register is in sync with actual code
# (manual review — compare research.md Violation Register against grep results)
```

## Enforcement Checks (Final)

Architecture rules are enforced automatically via Konsist in `ArchitectureLayerTest.kt`:

```bash
# Run architecture validation (part of default test suite)
./gradlew testDebugUnitTest --tests "*ArchitectureLayerTest*"

# Expected: "BUILD SUCCESSFUL" — zero layer violations
```

## References

- [Data Model](data-model.md) — entity definitions and validation rules
- [Module APIs](contracts/module-apis.md) — public API contracts per module
- [Layer Rules](contracts/layer-rules.md) — dependency direction rules and exceptions
- [Violation Register](research.md#consolidated-violation-register) — all known architectural violations
