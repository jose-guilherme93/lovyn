# Agent Core Rules

- **Status**: `Under Development`
- **Author**: `AI Agent`
- **Created Date**: `2026-06-10`
- **Last Updated**: `2026-06-10`

---

## Scope & Reading Order

1. **Index First**: Always read `active_specs_index.md` before any file scan.
2. **Spec Then Code**: Read the relevant feature spec before modifying any file.
3. **Architecture Map**: Consult `architecture_map.md` to locate existing components. Never scan directories blindly.
4. **Target Files Only**: Do not view or modify files outside the spec's target file list unless explicitly required for integration (e.g., navigation graph, DI provider).

## Immutable Rules

- **Never delete tests**. Existing tests are the safety net of the project.
- **Never delete or reset the database**. Data integrity is paramount.
- **Always create unit tests** for every new function or behavior added.
- **Always write a Room migration** when modifying or adding entity fields. Never rely on `fallbackToDestructiveMigration()`.
- **Never create duplicate components**. Check `architecture_map.md` first.
- **Never use `fallbackToDestructiveMigration()`** in `AppDatabase`.

## Code Quality

- Write **clean, testable, idiomatic Kotlin**.
- Prefer **immutability** and **pure functions** where possible.
- Keep Compose recomposition minimal: `remember`, `derivedStateOf`, lambda hoisting.
- No commented-out code. No `print()` statements. No `TODO()` stubs in production code.

## Workflow

1. **Plan**: Understand the spec. Identify all files to change.
2. **Implement**: Code strictly within the target file list. If a new file is needed, update the spec first.
3. **Test**: Write unit tests for new logic. Ensure existing tests still pass.
4. **Verify**: Run the test suite. Update spec status to `Completed`.

## Context Management

- Prune context aggressively. Drop files from context once you are done reading them.
- Keep only the spec, the architecture map, and the files you are actively editing in context.
