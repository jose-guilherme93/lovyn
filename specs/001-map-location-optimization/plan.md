# Implementation Plan: Map Location Optimization

**Branch**: `001-map-location-optimization` | **Date**: 2026-06-10 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/001-map-location-optimization/spec.md`

**Note**: This template is filled in by the `/speckit.plan` command. See `.specify/templates/plan-template.md` for the execution workflow.

## Summary

Optimize partner location tracking on the map by introducing adaptive GPS polling
based on movement state, batched network sync, efficient map rendering, and a
battery saver settings UI — reducing battery drain by at least 40% while keeping
the map fluid and responsive.

## Technical Context

**Language/Version**: Kotlin 2.0+, Java 17+

**Primary Dependencies**: Google Play Services Location, ActivityRecognition API,
osmdroid (map), Ktor Server (sync), Room (local storage)

**Storage**: Room (SQLite via Room) — location breadcrumbs, settings, place data

**Testing**: JUnit 4 + MockK (unit), Compose UI Test (instrumentation)

**Target Platform**: Android 8.0+ (API 26+), target SDK 34

**Project Type**: mobile-app (Android)

**Performance Goals**: <10% battery drain per 8h with 2h movement; map UI at
55+ fps during location updates; network sync batched to ≤1 request per 30s

**Constraints**: Offline-capable (queue + flush); backward-compatible sync
protocol via progressive fallback; 24h breadcrumb retention with adaptive
downsampling; stale partner marker visual indicator after 30 min

**Scale/Scope**: Single feature within existing Android app — modifies
MapViewModel, MapScreen, sync layer, and SettingsScreen; no new modules

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

### Principle I — Offline-First Architecture ✅
FR-006 (offline queue + flush) and FR-007 (background polling cessation)
directly satisfy this principle. Location data flows through Room (source of
truth) and syncs when connectivity resumes.

### Principle II — Privacy & Security ✅
No new data storage or sharing. Existing encrypted Room database and TLS
network rules apply unchanged. The feature only changes *how* existing data
is collected and transmitted, not *what* is stored.

### Principle III — Test-First (NON-NEGOTIABLE) ⚠️
Unit tests required for: movement state detection logic, polling interval
computation, batch coalescing, map marker animation. Instrumentation tests
for: settings toggle behavior, stale marker display. All tests MUST be
written before implementation.

### Principle IV — Modular Architecture ✅
Changes isolated to `ui/screens/` (MapViewModel, MapScreen),
`sync/` (LovynSyncServer — batching), `util/` (location utilities),
and `data/local/` (settings DAO for new tracking mode). No circular
dependencies introduced.

### Principle V — Observability & Reliability ✅
FR-011 adds structured logging for all adaptive behavior. Existing Logger
utility reused. Retry on sync is inherent to the queue-and-flush pattern.

### Gate Decision
PASS — all principles satisfied with noted test requirement. Complexity
Tracking will be filled if any violations are introduced during design.

## Project Structure

### Documentation (this feature)

```text
specs/001-map-location-optimization/
├── plan.md              # This file
├── research.md          # Phase 0 output
├── data-model.md        # Phase 1 output
├── quickstart.md        # Phase 1 output
├── contracts/           # Phase 1 output
├── checklists/
│   └── requirements.md  # Spec quality checklist
├── spec.md              # Feature specification
└── tasks.md             # Phase 2 output (/speckit.tasks)
```

### Source Code (repository root)

```text
app/src/main/java/com/example/lovyn/
├── ui/
│   └── screens/
│       ├── MapViewModel.kt       # MODIFY — adaptive polling, batching
│       ├── MapScreen.kt          # MODIFY — stale marker, animation
│       └── SettingsScreen.kt     # MODIFY — tracking mode preference
├── sync/
│   └── LovynSyncServer.kt       # MODIFY — batch endpoint, version negotiation
├── data/
│   ├── local/
│   │   └── entity/
│   │       ├── SettingsEntity.kt # MODIFY — add trackingMode field
│   │       └── StatusLogEntity.kt # (no change needed)
│   └── model/
│       └── UserStatus.kt        # MODIFY — add movementState, batchVersion fields
├── util/
│   └── LocationUtils.kt         # MODIFY — movement detection helpers
└── worker/
    └── LocationSyncWorker.kt    # NEW — batched sync worker

app/src/test/java/com/example/lovyn/
├── LocationUtilsTest.kt         # MODIFY — movement detection tests
├── ui/screens/
│   ├── MapViewModelTest.kt      # MODIFY — adaptive polling, batching tests
│   └── fakes/
│       ├── FakeSettingsDao.kt   # MODIFY — add trackingMode
│       └── FakeStatusLogDao.kt  # (no change)
```

**Structure Decision**: Single-project Android app. All changes stay within
existing package boundaries. No new modules or libraries needed.

## Complexity Tracking

> **Fill ONLY if Constitution Check has violations that must be justified**

No violations — all principles pass. This section intentionally left blank.
