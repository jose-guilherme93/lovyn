<!--
Sync Impact Report
===================
Version change: (template) 0.0.0 → 1.0.0
Bump rationale: Initial population from template — all 5 principles defined,
both additional sections filled, governance rules formalized.

Modified principles: N/A (all new)
Added sections:
  - Principle I: Offline-First Architecture
  - Principle II: Privacy & Security
  - Principle III: Test-First (NON-NEGOTIABLE)
  - Principle IV: Modular Architecture
  - Principle V: Observability & Reliability
  - Section: Technical Standards
  - Section: Development Workflow
  - Governance rules
Removed sections: N/A

Templates requiring updates:
  - .specify/templates/plan-template.md — ✅ already includes "Constitution Check" gate
  - .specify/templates/spec-template.md — ✅ no principle-specific constraints needed
  - .specify/templates/tasks-template.md — ✅ generic task categories fit all principles
  - .specify/templates/checklist-template.md — ⚠ pending: may need principle-aligned checklist items

Follow-up TODOs: None (all placeholders resolved)
-->

# Lovyn Constitution

## Core Principles

### I. Offline-First Architecture

The app MUST function meaningfully without network connectivity. Room
database MUST be the single source of truth. Background workers MUST queue
operations when offline and reconcile on reconnect. The UI MUST reflect sync
status transparently. No user-facing feature MAY degrade to an unusable state
when the network is unavailable.

### II. Privacy & Security

User data MUST be protected at rest and in transit. Local storage MUST use an
encrypted database (Room + SQLCipher). Network communication MUST use TLS.
Sensitive data — messages, locations, media — MUST NOT persist without
explicit user consent. Authentication tokens MUST be stored in Android
Keystore. All security-related failures MUST be logged and surfaced.

### III. Test-First (NON-NEGOTIABLE)

Tests MUST be written and approved before implementation. The Red-Green-Refactor
cycle MUST be strictly enforced. Unit tests MUST cover ViewModels, utilities,
and business logic. Instrumentation tests MUST cover database DAOs and critical
UI flows. Any feature submitted without corresponding tests MUST be rejected
at review.

### IV. Modular Architecture

Code MUST be organized into clear layers: data/local, data/model, network,
ui/components, ui/screens, worker, util, sync. Dependencies MUST flow inward:
UI -> ViewModel -> Repository -> DataSource. Shared components MUST be
extracted into reusable utilities. Feature boundaries MUST be respected to
enable independent testing. Circular dependencies are strictly forbidden.

### V. Observability & Reliability

Structured logging MUST be used throughout the application. Background workers
MUST implement retry logic with exponential backoff. Sync conflicts MUST be
detected and surfaced to the user. Crash reporting MUST be integrated. App
health indicators — sync status, error counts, worker state — MUST be
accessible for debugging.

## Technical Standards

- Kotlin + Jetpack Compose for UI layer
- Room as the persistent source of truth
- Hilt for dependency injection
- Kotlin Coroutines + Flow for all async operations
- Ktor client for HTTP networking
- Compose Navigation for screen routing
- Target SDK 34+, minimum SDK 26+
- Gradle Kotlin DSL for all build configuration
- Version catalog (libs.versions.toml) for dependency management

## Development Workflow

- All feature work MUST follow the speckit workflow: specify -> plan -> tasks -> implement
- Feature branches MUST use the `###-feature-name` numbering convention
- Commits MUST be atomic with descriptive messages
- Every specification MUST include a "Constitution Check" section
- Complexity MUST be justified when introducing new dependencies or
  architectural patterns — document in the Complexity Tracking table

## Governance

This constitution supersedes all ad-hoc practices and prior conventions.

Amendments require documented rationale, team approval, and a migration plan.
Versioning follows Semantic Versioning:
  - MAJOR — backward-incompatible principle removals or redefinitions
  - MINOR — new principles or materially expanded guidance
  - PATCH — clarifications, wording refinements, typo fixes

Every feature plan MUST include a "Constitution Check" gate that verifies
compliance before implementation begins. Violations MUST be recorded in the
Complexity Tracking section of the plan with a clear justification.

**Version**: 1.0.0 | **Ratified**: 2026-05-25 | **Last Amended**: 2026-06-10
