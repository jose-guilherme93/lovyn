# Spec-Driven Development (SDD) in Lovyn

Welcome! The Lovyn project adopts **Spec-Driven Development (SDD)** as its core workflow. This methodology helps human developers and AI coding assistants coordinate effectively, avoid regressions, and drastically reduce the number of tokens consumed during reasoning and editing.

---

## 💡 Why Spec-Driven Development?

1. **Context/Token Efficiency**: By defining the architecture and target files first, AI assistants do not need to scan the entire repository. They read *only* the specification and the exact files targeted.
2. **Clear Boundaries**: Specs clarify exact input/output boundaries, UI requirements, database schema changes, and migration rules before any code is written.
3. **No Hallucinated Components**: The [architecture_map.md](file:///home/joseti/StudioProjects/lovyn/specs/architecture_map.md) keeps a current view of where things are, preventing AI assistants from creating duplicated components or utilities.

---

## 📂 Directory Structure

```text
specs/
├── README.md              # This guide
├── template.md            # The specification blueprint
├── architecture_map.md    # Map of all packages, DB entities, and main flows
├── active_specs_index.md  # Registry of all specifications and their status
└── [feature-name].md      # Individual feature/bugfix specifications (e.g. login_flow.md)
```

---

## 🔄 The SDD Lifecycle

1. **Plan & Spec (Phase 1)**:
   - Identify the task or feature.
   - If no spec exists in `specs/`, create a new one using the blueprint in [template.md](file:///home/joseti/StudioProjects/lovyn/specs/template.md).
   - Register the new spec in [active_specs_index.md](file:///home/joseti/StudioProjects/lovyn/specs/active_specs_index.md) with status `Proposed` or `Under Development`.
   - Map all files that will be modified, created, or deleted.
   
2. **Implement & Code (Phase 2)**:
   - Perform code modifications *strictly* within the scope and target files defined in the spec.
   - If an unexpected file modification is required during implementation, update the spec's target list first.

3. **Verify & Close (Phase 3)**:
   - Complete unit/manual tests defined in the verification section of the spec.
   - Update the spec's status to `Implemented` in the active specs index.

---

## 🛠 Context Pruning Rules for AI Agents

To keep token usage at a minimum, AI assistants must adhere to:
- **Index Check first**: Do not run file scans on startup. Immediately read `specs/active_specs_index.md` and the relevant feature spec.
- **Strict File Access**: Do not view files outside the list of affected files in the spec, unless it is a database provider or navigation file that is explicitly required to glue the changes together.
- **Reference Architecture Map**: Avoid scanning directories. If you need to know where database tables, views, or ViewModels live, look at [architecture_map.md](file:///home/joseti/StudioProjects/lovyn/specs/architecture_map.md) instead.
