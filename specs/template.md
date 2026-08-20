# Spec: [Short Feature/Bug Name]

- **Status**: `[Proposed / Under Development / Implemented]`
- **Author**: `[Name / Agent]`
- **Created Date**: `[YYYY-MM-DD]`
- **Last Updated**: `[YYYY-MM-DD]`

---

## 🎯 Goal & Context
Provide a brief, high-level description of what this specification addresses and the business/technical context (why we are doing this).

---

## 👥 User Stories & Requirements
List the core requirements of this change:
- **Story 1**: As a user, I want to... so that...
- **Story 2**: As a user, I want to... so that...
- **Requirement A**: The screen must handle edge-to-edge system bars correctly.
- **Requirement B**: Input field must handle keyboard padding (`imePadding()`).

---

## 🏗 Technical Design & Architecture
Outline the high-level architecture of this feature.
- **UI Layout**: Compose components to be used, preview structures.
- **ViewModel / State**: ViewModelState fields (`StateFlow`), side-effects.
- **Repository / Networking**: Methods needed, Ktor integrations.
- **Background Tasks**: WorkManager workers or foreground services.

---

## 🗄 Database & API Changes (If applicable)
Specify any data schema or API updates.
- **Room Entities**:
  - Add/modify fields in Entity class.
  - Define new `@Dao` queries.
  - Database version bump from `X` to `Y`.
  - Migration script details.
- **API Payloads**:
  - JSON format expected from API.

---

## 📂 Target Files Map
A list of all files that must be accessed. AI agents must limit their scope to these files:

### [NEW] Files
- `[file_basename](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/...)` - Purpose description.

### [MODIFY] Files
- `[file_basename](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/...)` - Describe edits.

### [DELETE] Files
- `[file_basename](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/...)` - Reason for removal.

---

## ✅ Verification & Testing Plan
How to verify this change works correctly:

### Automated Tests
- Command to run Unit tests: `./gradlew :app:testDebugUnitTest --tests "package.ClassName"`
- Command to run Instrumented tests: `./gradlew :app:connectedAndroidTest`

### Manual Verification
- [ ] Verify layout on light/dark theme.
- [ ] Verify keyboard does not overlap text field inputs (`imePadding`).
- [ ] Verify status bar / navigation bar paddings are correctly applied.
- [ ] Verify safe Room migration path by testing database upgrades.
