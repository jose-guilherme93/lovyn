# Tasks: Chat UX Enhancements

**Input**: Design documents from `specs/008-chat-ux-enhancements/`

**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/

**Tests**: Not requested — no test tasks included.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

- **Mobile**: Android project under `app/src/main/java/com/example/lovyn/`
- All paths are relative to `app/src/main/java/com/example/lovyn/` unless starting with `app/src/`

---

## Phase 1: Context & Understanding

**Purpose**: Read existing code to understand current patterns before implementing.

- [ ] T001 Read ChatViewModel in `ui/screens/ChatViewModel.kt` — understand current state management, multi-select, pagination, media sending, attachment handling
- [ ] T002 Read ChatScreen in `ui/screens/ChatScreen.kt` — understand layout, selection toolbar, dialogs
- [ ] T003 Read MessageList in `ui/components/chat/MessageList.kt` — understand LazyColumn, pagination, scroll-to-bottom FAB
- [ ] T004 Read MessageItem in `ui/components/chat/MessageItem.kt` — understand bubble layout, gestures, context menu, reactions
- [ ] T005 Read MessageContent in `ui/components/chat/MessageContent.kt` — understand type dispatch, FileMessageContent, image/video rendering
- [ ] T006 Read ChatBottomBar in `ui/components/chat/ChatBottomBar.kt` — understand input bar, attachment sheet, emoji picker, recording UI
- [ ] T007 Read ChatCommon in `ui/components/chat/ChatCommon.kt` — understand shared components: MessageStatusIcon, PartnerStatusText, AudioPlayer
- [ ] T008 Read ChatTopBar in `ui/components/chat/ChatTopBar.kt` — understand toolbar, selection counter, actions
- [ ] T009 Read ChatCards in `ui/components/chat/ChatCards.kt` — understand LinkPreviewCard, MessageInfoDialog
- [ ] T010 Read MessageDao in `data/local/dao/MessageDao.kt` — understand query patterns

**Checkpoint**: Codebase patterns understood

---

## Phase 2: User Story 1 - Date Headers Between Messages (Priority: P1) 🎯 MVP

**Goal**: Display date separators ("Hoje", "Ontem", day name, "dd/MM/aaaa") between message groups with sticky scroll behavior

**Independent Test**: Open chat with messages from different days — date headers appear between day boundaries and stick while scrolling

- [ ] T011 [P] [US1] Create DateHeader composable in `ui/components/chat/ChatCommon.kt` — horizontal line with centered date label text
- [ ] T012 [P] [US1] Create `dateGroupLabel(timestamp: Long, now: LocalDate): String` utility function — returns "Hoje", "Ontem", day name (e.g. "sábado"), or "dd/MM/yyyy"
- [ ] T013 [US1] Add `dateGroupedMessages: List<DateGroup>` state to ChatViewModel in `ui/screens/ChatViewModel.kt` — group `_messages` by LocalDate using function from T012, expose as StateFlow
- [ ] T014 [US1] Rewrite MessageList in `ui/components/chat/MessageList.kt` — use `stickyHeader { DateHeader(label) }` for each date group + `items { MessageItem(...) }` per message, preserve existing pagination and reverse layout
- [ ] T015 [US1] Update ChatScreen in `ui/screens/ChatScreen.kt` — pass `dateGroupedMessages` to MessageList instead of flat message list, ensure pagination triggers on scroll to oldest group
- [ ] T016 [US1] Verify single-date chats show date header without breaking layout

**Checkpoint**: Date headers with sticky scroll working and testable

---

## Phase 3: User Story 2 - Select All in Multi-Select Mode (Priority: P1)

**Goal**: Add "Selecionar tudo" toggle in multi-select mode with auto-select of newly loaded messages and confirmation dialog for bulk delete

**Independent Test**: Long-press message → toolbar shows "Selecionar tudo" → tap to select all visible → tap delete → confirmation dialog shown

- [ ] T017 [P] [US2] Add `isSelectAllMode: Boolean`, `selectAll()`, `deselectAll()` to ChatViewModel in `ui/screens/ChatViewModel.kt` — on selectAll, add all loaded message IDs to selectedMessages and set flag for auto-selecting paginated items
- [ ] T018 [P] [US2] Add `showDeleteConfirmation: Boolean`, `confirmDeleteSelected()`, `dismissDeleteConfirmation()` to ChatViewModel in `ui/screens/ChatViewModel.kt`
- [ ] T019 [US2] Add "Selecionar tudo" / "Desselecionar tudo" toggle to selection toolbar in `ui/components/chat/ChatTopBar.kt` — visible when `isSelectionMode && selectedMessages.isNotEmpty()`
- [ ] T020 [US2] Add bulk delete confirmation dialog to ChatScreen in `ui/screens/ChatScreen.kt` — "Deseja apagar X mensagens selecionadas?" with "Cancelar" and "Apagar" buttons
- [ ] T021 [US2] Wire delete action in selection toolbar — show confirmation when >= 2 selected, proceed directly for single message
- [ ] T022 [US2] Verify select-all persists across pagination — scroll up, newly loaded messages auto-selected

**Checkpoint**: Multi-select with select-all and bulk delete confirmation working

---

## Phase 4: User Story 3 - GIF Support via Local Picker (Priority: P2)

**Goal**: Add GIF option to attachment sheet, pick from device gallery, send and render as animated loop

**Independent Test**: Tap attachment → GIF → pick GIF → sent and plays animated in chat

- [ ] T023 [P] [US3] Add `AttachmentOption.GIF` to attachment options in `ui/screens/ChatViewModel.kt` — positioned between gallery and document in the sheet
- [ ] T024 [P] [US3] Add "GIF" button to attachment bottom sheet in `ui/components/chat/ChatBottomBar.kt` — launches `PickVisualMedia` or `GetContent` filtered to `image/gif`
- [ ] T025 [US3] Handle GIF picker result in ChatViewModel in `ui/screens/ChatViewModel.kt` — detect `image/gif` MIME, skip MediaOptimizer compression, send raw file
- [ ] T026 [US3] Render GIF in MessageContent in `ui/components/chat/MessageContent.kt` — use Coil AsyncImage with animated GIF decoder for messages where MIME type is GIF
- [ ] T027 [US3] Add empty state for GIF picker — snackbar "Nenhum GIF encontrado no dispositivo" when device has no GIFs
- [ ] T028 [US3] Verify received GIFs autoplay in loop in chat bubble

**Checkpoint**: GIF picker, sending, and animated rendering working

---

## Phase 5: User Story 4 - Per-Message Disappearing Timer (Priority: P2)

**Goal**: Set timer (24h/7d/90d) on media/files before sending — timer icon ONLY in media preview toolbar, NOT in input bar or attachment menu

**Independent Test**: Select photo/file to send → timer icon in preview toolbar → select 24h → send → timer icon on bubble → disappears after expiry

- [ ] T029 [P] [US4] Add `TimerDuration` enum in `ui/screens/ChatViewModel.kt` or `data/model/ChatModels.kt` — HOURS_24(86_400_000L), DAYS_7(604_800_000L), DAYS_90(7_776_000_000L) with label and millis
- [ ] T030 [P] [US4] Add `showTimerPicker`, `selectedTimerDuration` state + actions (`showTimerPicker()`, `dismissTimerPicker()`, `selectTimerDuration(duration)`, `clearTimerSelection()`) to ChatViewModel in `ui/screens/ChatViewModel.kt`
- [ ] T031 [US4] Add timer icon button to the media/file preview toolbar in `ui/screens/ChatScreen.kt` — visible ONLY when a media/file is selected for sending (in the preview area before confirming send), NOT in ChatBottomBar or attachment menu
- [ ] T032 [US4] Add timer duration picker bottom sheet in `ui/screens/ChatScreen.kt` — 3 options (24h, 7d, 90d), "Sem timer" option to clear, triggered from timer icon in preview toolbar
- [ ] T033 [US4] Modify media/file sending in ChatViewModel in `ui/screens/ChatViewModel.kt` — if `selectedTimerDuration != null`, set `expiresAt = System.currentTimeMillis() + selectedTimerDuration.millis` on outgoing message; clear after send
- [ ] T034 [P] [US4] Add timer icon indicator to MessageItem in `ui/components/chat/MessageItem.kt` — show small timer icon on message bubbles where `expiresAt != null`
- [ ] T035 [P] [US4] Add timer queries to MessageDao in `data/local/dao/MessageDao.kt` — `getExpiredMessages(now)` and `markExpiredAsDeleted(now)` per data-model.md
- [ ] T036 [US4] Add expiry cleanup logic to ChatViewModel in `ui/screens/ChatViewModel.kt` — run on chat open and every 60s via LaunchedEffect, call DAO, soft-delete expired messages, clean up media files
- [ ] T037 [US4] Apply 5-minute clock skew tolerance — don't delete messages within 5 min of calculated expiry
- [ ] T038 [US4] Add best-effort sync for timer deletion — send deletion command via existing sync mechanism when message expires
- [ ] T039 [US4] Verify no timer icon appears when typing text-only messages

**Checkpoint**: Timer picker in media preview, sending with expiry, and auto-deletion working

---

## Phase 6: User Story 5 - Document Bubble Redesign (Priority: P2)

**Goal**: Redesign document/file bubbles with file-type icon, name, size, date, progress bar, and optional thumbnail

**Independent Test**: Send PDF → bubble shows PDF icon, filename, size, date, progress during upload

- [ ] T040 [P] [US5] Add file-type icon drawables in `app/src/main/res/drawable/` — `ic_pdf.xml`, `ic_doc.xml`, `ic_xls.xml`, `ic_file.xml`
- [ ] T041 [P] [US5] Add `fileTypeIcon(mimeType: String?): Int` mapping function in `ui/components/chat/ChatCommon.kt` — PDF→ic_pdf, Word→ic_doc, Excel→ic_xls, others→ic_file
- [ ] T042 [P] [US5] Add `formatFileSize(bytes: Long): String` utility in `ui/components/chat/ChatCommon.kt` or `util/` — formats bytes to KB/MB/GB
- [ ] T043 [US5] Redesign FileMessageContent in `ui/components/chat/MessageContent.kt` — new layout: large file-type icon left, metadata column (name, size, date) right, progress bar bottom, optional thumbnail top
- [ ] T044 [US5] Wire progress bar in FileMessageContent — bind to existing `uploadProgress` for sending or download progress for receiving
- [ ] T045 [US5] Add thumbnail generation — use PdfRenderer for PDF first page, ThumbnailUtils for video; on failure, omit thumbnail gracefully
- [ ] T046 [US5] Verify tap-to-open preserved — tap opens with system Intent(ACTION_VIEW)
- [ ] T047 [US5] Verify large files (>100MB) display correctly with size warning

**Checkpoint**: Document bubbles fully redesigned

---

## Phase 7: User Story 6 - Chat Space Optimization (Priority: P2)

**Goal**: Make chat layout compact like WhatsApp — tighter bubbles, thinner bars, more messages per screen

**Independent Test**: Open chat — visibly more messages fit on screen, input bar and top bar are thinner

- [ ] T048 [P] [US6] Reduce vertical spacing between message bubbles in `ui/components/chat/MessageList.kt` — 2-4dp gap between items, remove redundant padding
- [ ] T049 [P] [US6] Compact ChatBottomBar in `ui/components/chat/ChatBottomBar.kt` — reduce height to 48-52dp, minimize TextField and icon padding
- [ ] T050 [P] [US6] Compact ChatTopBar in `ui/components/chat/ChatTopBar.kt` — reduce padding, tighten partner info row
- [ ] T051 [P] [US6] Set max bubble width to ~75% screen width in `ui/components/chat/MessageItem.kt` — text messages should not stretch full width
- [ ] T052 [P] [US6] Reduce horizontal padding of LazyColumn in `ui/components/chat/MessageList.kt` or `ui/screens/ChatScreen.kt` — maximize bubble area
- [ ] T053 [US6] Verify at least 20% more messages visible per screen compared to current layout

**Checkpoint**: Chat layout matches WhatsApp density

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Final integration, backward compatibility, and verification

- [ ] T054 [P] Verify all 6 features work together without conflicts — especially ChatViewModel state additions (timer, select-all, GIF, date grouping)
- [ ] T055 [P] Verify backward compatibility — all existing chat features (send, receive, react, reply, edit, delete, search, audio, video, stickers) continue working identically
- [ ] T056 [P] Verify offline behavior — timer expiry works offline (local enforcement), date headers from local timestamps
- [ ] T057 Build and run `./gradlew :app:assembleDebug` — no compilation errors
- [ ] T058 Run unit tests — `./gradlew :app:testDebugUnitTest` — all existing tests pass
- [ ] T059 Run quickstart.md validation scenarios for all 6 features

**Checkpoint**: Full feature set complete and verified

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1**: No dependencies — start immediately
- **Phase 2 (US1)**: Depends on Phase 1
- **Phase 3 (US2)**: Depends on Phase 1 — independent of US1
- **Phase 4 (US3)**: Depends on Phase 1 — independent of US1/US2
- **Phase 5 (US4)**: Depends on Phase 1 — independent of US1/US2/US3
- **Phase 6 (US5)**: Depends on Phase 1 — independent of other stories
- **Phase 7 (US6)**: Depends on Phase 1 — touches MessageList, ChatBottomBar, ChatTopBar (overlap with US1)
- **Phase 8**: Depends on all US phases

### User Story Dependencies

- **US1 (P1)**: No dependencies on other stories
- **US2 (P1)**: No dependencies on other stories
- **US3 (P2)**: No dependencies on other stories
- **US4 (P2)**: No dependencies on other stories
- **US5 (P2)**: No dependencies on other stories
- **US6 (P2)**: No dependencies on other stories, but shares files with US1 (MessageList) and US3 (ChatBottomBar)

### Within Each User Story

Tasks within a story are sequential unless marked [P]

### Parallel Opportunities

- All Phase 1 context tasks (T001-T010) run in parallel
- Within each US, [P] tasks run in parallel
- US1–US6 are all independent after Phase 1 (but US6 shares some files with US1/US3)
- Phase 8 [P] tasks run in parallel

---

## Parallel Example: User Story 1

```bash
Task: T011 "Create DateHeader composable in ChatCommon.kt"
Task: T012 "Create dateGroupLabel utility function"
```

## Parallel Example: User Story 4

```bash
Task: T029 "Add TimerDuration enum"
Task: T030 "Add timer state to ChatViewModel"
Task: T034 "Add timer icon to MessageItem"
Task: T035 "Add timer queries to MessageDao"
```

## Parallel Example: User Story 5

```bash
Task: T040 "Add file-type icon drawables"
Task: T041 "Add fileTypeIcon mapping function"
Task: T042 "Add formatFileSize utility"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1
2. Complete Phase 2 (US1 — Date Headers)
3. **STOP and VALIDATE**: Date headers work independently
4. Deploy/demo if ready

### Incremental Delivery

1. Phase 1 → Codebase understood
2. US1 (Date Headers) → Test → Deploy
3. US2 (Select All) → Test → Deploy
4. US3 (GIF) → Test → Deploy
5. US4 (Timer) → Test → Deploy
6. US5 (Document Bubble) → Test → Deploy
7. US6 (Space Optimization) → Test → Deploy
8. Each story adds value without breaking previous ones

### Parallel Team Strategy

With multiple developers:

1. All developers complete Phase 1 together
2. After Phase 1:
   - Developer A: US1 + US6 (shared MessageList file)
   - Developer B: US2 + US3
   - Developer C: US4 + US5
3. Stories integrate independently
4. All verify Phase 8 together

---

## Notes

- [P] tasks = different files, no dependencies on each other
- [US] label maps task to specific user story
- Each user story is independently completable and testable
- No test tasks (not requested)
- Commit after each task or logical group
- Stop at any checkpoint to validate independently
