# Data Model: Codebase Modularization & Analysis

## Entities

### Module

A logical grouping of code with a single responsibility and well-defined
boundaries.

| Field | Type | Description |
|-------|------|-------------|
| name | String | Package name (e.g., `data.repository`) |
| layer | Layer | Architectural layer assignment |
| responsibility | String | One-line description of what the module does |
| publicApi | PublicAPI[] | Documented entry points for external consumers |
| internalClasses | String[] | Classes internal to the module (not for external use) |
| dependencies | Dependency[] | Modules this module depends on |
| consumers | String[] | Modules that depend on this module |
| status | ModuleStatus | Whether module is compliant, has exceptions, or needs refactoring |

### Layer

An architectural tier that enforces dependency direction and access rules.

| Field | Type | Description |
|-------|------|-------------|
| name | String | Layer name (ui, viewmodel, repository, dataSource, util) |
| allowedDependencies | Layer[] | Layers this layer may depend on |
| forbiddenDependencies | Layer[] | Layers this layer MUST NOT depend on |
| allowedAccessPattern | String | How modules in this layer access other layers (e.g., "interface only") |

### PublicAPI

A documented entry point that a module exposes to other modules.

| Field | Type | Description |
|-------|------|-------------|
| className | String | Fully qualified class/interface name |
| kind | String | `interface`, `abstract class`, `sealed class`, `object` |
| visibility | String | `public` or `internal` |
| consumers | String[] | Known consumer modules |
| description | String | What this API provides |

### ArchitecturalViolation

A recorded violation of the architecture rules.

| Field | Type | Description |
|-------|------|-------------|
| id | String | Unique identifier (V001, V002, ...) |
| severity | ViolationSeverity | Critical / Major / Minor |
| category | String | Layer violation / Circular dependency / Data loss risk / Doc drift |
| location | String | File path and line number |
| sourceLayer | String | Layer where the violation originates |
| targetLayer | String | Layer being accessed incorrectly |
| description | String | What is wrong and why |
| migration | String | Steps to resolve the violation |
| status | ViolationStatus | Open / In Progress / Resolved / Accepted with exception |

### MigrationPlan

A prioritized step to refactor the codebase toward the target architecture.

| Field | Type | Description |
|-------|------|-------------|
| stepNumber | Int | Order in the sequence |
| violationIds | String[] | Violation IDs this step addresses |
| description | String | What to do |
| risk | RiskLevel | Low / Medium / High |
| estimatedEffort | String | Developer-days or hours |
| prerequisites | Int[] | Step numbers that must be complete first |
| acceptanceCriteria | String | How to verify this step is done |

## Enums

### Layer (as enum values)

- `ui` — Compose screens, components, theme
- `viewmodel` — ViewModel classes (may have nested ViewModels)
- `repository` — Repository interfaces and implementations
- `dataSource` — Room DAOs, entities, DatabaseProvider, network providers
- `util` — Pure algorithmic/formatting utilities (no data access)
- `worker` — Background WorkManager workers
- `sync` — Sync server and connectivity
- `notification` — Push notification helpers
- `widget` — App widget components

### ViolationSeverity

- `critical` — Data loss, circular deps preventing compilation, security issues
- `major` — Layer violations that significantly impact testability/maintainability
- `minor` — Documentation gaps, style inconsistencies

### ViolationStatus

- `open` — Identified but not addressed
- `inProgress` — Work underway
- `resolved` — Fix applied and verified
- `acceptedWithException` — Intentional exception with documented rationale and expiry

### RiskLevel

- `low` — Mechanical change, no functional impact
- `medium` — Some logic changes needed, existing behavior preserved
- `high` — Significant refactoring with risk of regression

## State Transitions

### Module Compliance Lifecycle

```
Non-compliant → [Audit] → Violation logged
                                            ↘
                        [Refactor] → Compliant → [Verify] → Enforced
                                            ↗
                    [Accept with exception] → Accepted (with expiry date)
```

### Violation Lifecycle

```
Open → In Progress → Resolved → [Re-verify] → Closed
  ↘                                                       ↘
    → Accepted with Exception → [Expiry] → Re-opened → In Progress
```

## Validation Rules

| Rule | Applies To | Condition |
|------|-----------|-----------|
| R001 | All layers | No layer may have a circular dependency |
| R002 | All layers | Dependencies must flow inward (UI → ViewModel → Repository → DataSource) |
| R003 | ViewModel | Must not import `data.local.DatabaseProvider` or `data.local.entity.*` |
| R004 | ViewModel | Must access data through repository interfaces only |
| R005 | UI Screen | Must not import `data.local.*` or `data.model.*` directly |
| R006 | Repository | Must not import `ui.*`, `worker.*`, `widget.*`, or `notification.*` |
| R007 | Util | Must not import `data.local.DatabaseProvider` (pure functions only) |
| R008 | All layers | New public API must have a documented contract before use by other modules |
