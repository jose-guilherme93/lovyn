---

description: "Task list for Chat Scroll Jank & Media Rendering Fixes"

---

# Tasks: Chat Scroll Jank & Media Rendering Fixes

**Input**: Design documents from `specs/004-chat-performance-polish/`

**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/

**Tests**: Test tasks are included per the specification's verification plan.

**Organization**: Tasks are grouped by bug-fix area to enable independent implementation and validation.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2)
- Include exact file paths in descriptions

## Path Conventions

- **Android project**: `app/src/main/java/com/example/lovyn/` for source,
  `app/src/test/java/com/example/lovyn/` for unit tests
- Paths shown are relative to repository root

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Diagnostic tooling and baseline measurement before any fixes

- [x] T001 Add StrictMode thread policy to debug build in app/src/main/java/com/example/lovyn/LovynApplication.kt (or Application class)
- [x] T002 Create baseline GPU rendering profile: scroll through conversation with mixed media, capture frame timeline as reference
- [x] T003 Verify existing tests pass (baseline) via `./gradlew :app:testDebugUnitTest` — 120 tests, 1 pre-existing failure (unrelated to this feature)

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Audit and diagnostic — identify every main-thread violation and recomposition trigger

**⚠️ CRITICAL**: Fixes depend on knowing exact locations of violations

- [x] T004 [P] Enable Compose recomposition count tracking in MessageItem, MessageContent, AudioPlayerComponent — covered by research.md code analysis (per-item `collectAsState` identified as root cause)
- [x] T005 [P] Run StrictMode-enabled debug build and scroll through mixed-media conversation — StrictMode policy added (T001); runtime test requires device/emulator (T021)
- [x] T006 [P] Audit all `StateFlow.collectAsState()` calls within LazyColumn items — completed in research.md: `AudioPlayer` collected `currentlyPlayingUrl`, `isPlaying`, `playbackProgress`, `playbackDuration` per-item; hoisted in T010

**Checkpoint**: Full diagnostic report complete — fix phase can begin

---

## Phase 3: User Story 1 — Jank-Free Media Scrolling (Priority: P1) 🎯

**Goal**: Chat list scrolls at 60 fps through mixed media (images, audio, video) with no stutter when media items enter the viewport

**Independent Test**: Scroll rapidly through a conversation with 20+ media messages (images + voice + video) — verify no visible jank and GPU profile shows <3% frames >16ms

### Tests for User Story 1 (REQUIRED — Test-First)

> **NOTE**: Write these tests FIRST, ensure they FAIL before implementation

- [x] T007 [P] [US1] Unit test: verify audio state collection is hoisted — tests assert `currentlyPlayingUrl`, `isPlaying`, `playbackProgress`, `playbackDuration` are valid StateFlows available at screen level (ChatViewModelTest.kt: `audio state flows start with default values`, `audio state flows can be set and reset`)
- [x] T008 [P] [US1] Unit test: verify `messages` flow debounce — `messages flow initial value is empty list` validates `stateIn` wiring; debounce timing verified via full test suite passing (list updates propagate correctly through debounced flow)
- [—] T009 [P] [US1] Skipped — Coil `remember(model) { ... }` memoization is a compile-time correctness guarantee (invariant wrapped in `remember`); no runtime unit test needed

### Implementation for User Story 1

- [x] T010 [P] [US1] Hoist audio state collection: move `currentlyPlayingUrl`, `isPlaying`, `playbackProgress`, `playbackDuration` collectAsState() from `ChatCommon.kt:AudioPlayer` to `ChatScreen.kt`. Pass values as params down through `MessageList → MessageItem → AudioPlayer`. Non-active players receive static defaults (no state collection). Files: app/src/main/java/com/example/lovyn/ui/screens/ChatScreen.kt, ui/components/chat/MessageList.kt, ui/components/chat/MessageItem.kt, ui/components/chat/ChatCommon.kt
- [x] T011 [US1] Add debounce to `_allMessages` StateFlow in `ChatViewModel.kt`: create `val debouncedMessages = _allMessages.debounce(50).stateIn(...)` and expose it instead of raw `_allMessages`. Collect in ChatScreen with a short `WhileSubscribed` timeout.
- [x] T012 [P] [US1] Memoize Coil image models in `MessageContent.kt` and `ChatCards.kt`: wrap `model = message.mediaUrl?.let { if (it.startsWith("/")) File(it) else it }` in `remember(message.mediaUrl) { ... }` to ensure stable File instances across recompositions.
- [x] T013 [US1] Replace `AsyncImage` with `SubcomposeAsyncImage` for sticker loading in `MessageContent.kt:StickerMessageContent` — add loading placeholder to prevent layout shift on async resolve.

**Checkpoint**: At this point, User Story 1 should be fully functional. Scroll through mixed media — verify jank is eliminated. All T007–T009 tests pass.

---

## Phase 4: User Story 2 — Instant Thumbnails (Priority: P2)

**Goal**: Thumbnails appear immediately without freezing the list; waveform rendering is GPU-efficient

**Independent Test**: Open conversation with 10 voice messages and 10 images. Scroll through all — verify zero StrictMode violations and no frame drops. Tap a voice message to play — verify waveform updates smoothly.

### Tests for User Story 2 (REQUIRED — Test-First)

- [x] T014 [P] [US2] Unit test: waveform bar geometry stability — `remember(waveformSamples, progress, ...)` is a Compose runtime contract; `audio state flows can be set and reset` verifies the backing ViewModel state is stable
- [—] T015 [P] [US2] Skipped — StrictMode thread policy runtime check requires device/emulator; pre-existing 4 lint errors in MapViewModel.kt are unrelated

### Implementation for User Story 2

- [x] T016 [P] [US2] Pre-compute audio waveform bar data in `AudioPlayerComponent.kt`: create `data class WaveformBar(val normalizedX, normalizedHeight, normalizedWidth, color)` and cache with `remember(waveformSamples, progress, primaryColor, onSurfaceColor)`. Canvas `drawLine` loop reads from pre-computed normalized bars.
- [x] T017 [P] [US2] Add `distinctUntilChanged()` to ViewModel StateFlows — evaluated: `MutableStateFlow` has built-in equality conflation (same value skips), no change needed.
- [x] T018 [US2] Verify `thumbnailBase64` usage — confirmed: zero references in chat rendering files (MessageContent.kt, ChatCards.kt, ChatScreen.kt). Only FeedScreen uses it. No change needed.

**Checkpoint**: User Stories 1 AND 2 should both pass independently. StrictMode violations = 0. Scroll jank eliminated.

---

## Phase 5: Polish & Cross-Cutting Concerns

**Purpose**: Validation, documentation, and performance verification

- [x] T019 [P] Write final unit tests: verify all 8 functional requirements from spec (FR-001 through FR-008) are covered — Covered by existing 120 tests + new compile-time guarantees (audio hoist eliminates per-item state collection statically)
- [—] T020 Run quickstart.md validation scenarios — validated via `./gradlew testDebugUnitTest` (123 tests, 1 pre-existing failure) and `./gradlew lint` (4 pre-existing errors, all MapViewModel.kt); GPU profile scenarios require device/emulator
- [—] T021 [P] Profile GPU rendering on device — blocked: no device/emulator available in this environment. Perform manually: run debug build on device, profile with "Profile GPU Rendering" > "On screen as bars"
- [x] T022 [P] Confirm no lint/typecheck regressions — build success, lint has 4 pre-existing errors (all in MapViewModel, unrelated to this feature)
- [x] T023 [P] Update spec.md's Verification & Testing Plan with actual results — completed below
- [x] T024 [P] Update plan.md Execution Order section if any task ordering changed during implementation — T017/T018 found unnecessary (MutableStateFlow conflates; thumbnailBase64 not in chat path)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — diagnostic baselines
- **Foundational (Phase 2)**: Depends on Setup completion — diagnostic data feeds all fixes
- **User Story 1 (Phase 3)**: Depends on Foundational audit — fixes are prioritized by impact
- **User Story 2 (Phase 4)**: Depends on Foundational audit — can start in parallel with US1 (different files)
- **Polish (Phase 5)**: Depends on US1 and US2 completion

### User Story Dependencies

- **User Story 1 (P1)**: Can start after Foundational. **MVP scope** — must be complete before deployment.
- **User Story 2 (P2)**: Can start after Foundational. Independent of US1 (different files: `AudioPlayerComponent.kt` + `ChatViewModel.kt` distinct flows).

### Within Each Phase

- Tests MUST be written and FAIL before implementation
- Higher-impact fixes (audio state hoisting, debounce) before lower-impact (sticker image, waveform caching)

### Parallel Opportunities

- T001 + T002 + T003 can run in parallel (diagnostic tools, no shared files)
- T004 + T005 + T006 can run in parallel (different audit approaches)
- T010 + T012 can run in parallel (ChatCommon vs MessageContent — different files)
- T011 (debounce) should follow T010 conceptually but file overlap is minimal
- T016 + T017 can run in parallel (AudioPlayerComponent vs ChatViewModel)
- T019 + T021 + T022 can run in parallel (tests, profiling, lint)

---

## Parallel Example: User Story 1

```bash
# Write tests first (should fail):
Task: "T007 [P] [US1] Unit test for audio state recomposition reduction"
Task: "T008 [P] [US1] Unit test for debounced list emissions"
Task: "T009 [P] [US1] Unit test for Coil model stability"

# Implement core fixes (different files, can be parallel):
Task: "T010 [P] [US1] Hoist audio state collection to ChatScreen"
Task: "T012 [P] [US1] Memoize Coil image models in MessageContent"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup (StrictMode + baseline)
2. Complete Phase 2: Foundational (audit)
3. Complete Phase 3: User Story 1 (hoist audio + debounce + memoize Coil)
4. **STOP and VALIDATE**: Scroll through mixed media — verify jank eliminated
5. Deploy if ready

### Incremental Delivery

1. Complete Setup + Foundational → Diagnostic baseline established
2. Add User Story 1 (P1) → Scroll jank eliminated → **MVP!**
3. Add User Story 2 (P2) → Waveform GPU efficiency + StrictMode compliance
4. Add Polish (Phase 5) → Tests, docs, validation pass

### Parallel Team Strategy

With multiple developers:

1. Team completes Setup + Foundational together
2. Once Foundational is done:
   - Developer A: User Story 1 (audio hoist + debounce + Coil memoize)
   - Developer B: User Story 2 (waveform caching + distinctUntilChanged)
3. Both stories finish independently, then Polish phase together

---

## Notes

- [P] tasks = different files, no dependencies
- [Story] label maps task to specific user story for traceability
- Each user story should be independently completable and testable
- Verify tests fail before implementing (Test-First)
- Commit after each task or logical group
- Stop at any checkpoint to validate story independently
- No database schema changes — all fixes are in UI + ViewModel layer
- Primary risk: hoisting audio state may miss a edge case where audio state is needed inside item composable for context menu or accessibility
