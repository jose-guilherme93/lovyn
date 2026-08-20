# Spec: Map Feature Unit Tests

- **Status**: `Completed`
- **Author**: `AI Agent`
- **Created Date**: `2026-06-10`
- **Last Updated**: `2026-06-10`

---

## Goal & Context

The map feature has multiple layers: `LocationUtils` (distance/math), `MapViewModel` (state, timeline, places), and `MapUtils` (bitmap drawing). Currently only `LocationUtils.isPointInRadius()` has partial test coverage. This spec defines comprehensive unit tests for all testable map logic.

---

## User Stories & Requirements

- **Requirement A**: `LocationUtils.calculateDistance` must return correct Haversine distances for known coordinate pairs, including edge cases (same point, antipodes, poles).
- **Requirement B**: `LocationUtils.formatDistance` must format meters (<1000) as `"X m"` and kilometers as `"X.X km"`.
- **Requirement C**: `LocationUtils.isPointInRadius` must handle null-island (0,0) gracefully and return `false`.
- **Requirement D**: `MapViewModel.generateTimeline` must produce correct `StayEvent` sequences from location logs and saved places.
- **Requirement E**: `MapViewModel.addPlace` and `deletePlace` must call the DAO appropriately.
- **Requirement F**: `MapViewModel.refreshPartnerStatus` must fetch partner status and location history.

---

## Technical Design & Architecture

### Test Approach

- **JUnit 4** + **MockK** for ViewModel tests
- **Manual fakes** for `PlaceDao`, `StatusLogDao`, `SettingsDao`
- Pure function tests for `LocationUtils` need no mocking

### Target Files

| File | What to test |
| :--- | :--- |
| `LocationUtils.kt` | `calculateDistance`, `formatDistance`, `isPointInRadius` |
| `MapViewModel.kt` | `addPlace`, `deletePlace`, `loadMyTimeline`/`generateTimeline`, `refreshPartnerStatus` |
| `MapUtils.kt` | Pure logic helpers (non-bitmap) if any |

### Test Classes

```
app/src/test/java/com/example/lovyn/
├── LocationUtilsTest.kt        # Expand existing
├── ui/screens/
│   └── MapViewModelTest.kt     # New
│   └── fakes/
│       ├── FakePlaceDao.kt     # New
│       └── FakeStatusLogDao.kt # New
```

---

## Target Files Map

### [MODIFY] Files
- `LocationUtilsTest.kt` — Add calculateDistance, formatDistance, edge case tests

### [NEW] Files
- `FakePlaceDao.kt` — In-memory PlaceDao implementation
- `FakeStatusLogDao.kt` — In-memory StatusLogDao implementation
- `MapViewModelTest.kt` — ViewModel tests

---

## Verification & Testing Plan

### Automated Tests

```bash
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.LocationUtilsTest"
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.ui.screens.MapViewModelTest"
```

### Manual Verification
- [ ] All LocationUtils tests pass
- [ ] All MapViewModel tests pass
- [ ] No existing tests modified or deleted
