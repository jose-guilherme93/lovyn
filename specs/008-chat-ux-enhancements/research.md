# Research: Chat UX Enhancements

**Phase**: 0 | **Date**: 2026-06-15 | **Feature**: [spec.md](specs/008-chat-ux-enhancements/spec.md)

## Overview

All ambiguities from the spec were resolved during the clarify phase. This document validates technology choices and confirms best practices for each feature.

---

## 1. Sticky Date Headers

**Decision**: Use Compose `LazyColumn` `stickyHeader` API

**Rationale**: The `stickyHeader {}` DSL is purpose-built for this pattern (WhatsApp-style date headers). It pins the header for the current date group at the top of the list while scrolling, and transitions to the next group's header at the boundary. No custom scroll state management needed.

**Alternatives considered**:
- Manual header insertion via item composition — lacks true sticky behavior
- Custom `LazyListState` offset tracking — reinvents what the framework provides

**Implementation notes**:
- Group messages by date (by comparing timestamps down to day granularity)
- Pass list of `(dateLabel, List<Message>)` to `LazyColumn`
- Wrap date group in `stickyHeader { DateHeader(label) }` followed by `items { MessageItem(...) }`
- Date formatting: use `java.time` APIs — `LocalDate.now().isEqual()` for "Hoje", `minusDays(1)` for "Ontem", day-of-week for current week, `DateTimeFormatter.ofPattern("dd/MM/yyyy")` for older

---

## 2. GIF Support (Local Picker)

**Decision**: Extend existing image picker to accept GIF MIME type (`image/gif`); use Coil with animated GIF decoder; skip compression pipeline for GIFs

**Rationale**:
- Coil already handles animated GIFs via its built-in `ImageDecoderDecoder` (API 28+) — no extra dependency
- The existing `ActivityResultContracts.GetContent()` or `PickVisualMedia` can filter `image/gif`
- GIFs lose animation if compressed (JPEG/WebP conversion strips frames), so they must bypass the compression pipeline

**Alternatives considered**:
- Custom GIF parser — unnecessary complexity
- Treating GIFs as video — wrong playback semantics

**Implementation notes**:
- In attachment bottom sheet, add "GIF" option that launches `PickVisualMedia(ActivityResultContracts.PickVisualMedia.ImageOnly)` with GIF as accepted MIME
- On selection, check MIME type in ViewModel — if `image/gif`, skip `MediaOptimizer` and send raw file
- In `MessageContent.kt`, wrap GIF in Coil `AsyncImage` or `SubcomposeAsyncImage` with `ImageRequest.Builder` that sets appropriate size constraints

---

## 3. Per-Message Disappearing Timer

**Decision**: Reuse existing `Message.expiresAt` field; enforce expiry independently per device (timestamp trust model); add timer duration selection UI

**Rationale**:
- `expiresAt` already exists in `Message` and `MessageEntity` — no migration needed
- Independent calculation per device avoids server coordination complexity
- Clock skew tolerance of 5 minutes mitigates common device time drift

**Alternatives considered**:
- Server-coordinated expiry — requires new API endpoints and sync protocol
- Sender-driven deletion — receiver could miss deletion if offline

**Implementation notes**:
- Add `timerDuration` field (or reuse `expiresAt` by setting `currentTime + duration` at send time)
- Timer picker: bottom sheet with 3 options (24h, 7d, 90d) accessible ONLY from the media/file preview toolbar (not input bar, not attachment menu)
- In `MessageDao`, add query: `SELECT * FROM messages WHERE expiresAt IS NOT NULL AND expiresAt < :now` — run periodically or on chat open
- Display timer icon on messages with `expiresAt` set; optional countdown via `LaunchedEffect` observing remaining time
- On expiry: soft-delete (mark `isDeleted = true`) and clean up media files

---

## 4. "Selecionar Tudo" in Multi-Select

**Decision**: Add toggle button to existing selection toolbar; extend selection state to auto-select newly loaded pages

**Rationale**: The existing multi-select infrastructure (`isSelectionMode`, `selectedMessages`) in `ChatViewModel` is well-structured. The addition is a single action that selects all currently loaded messages and sets a flag to auto-select future loaded messages.

**Implementation notes**:
- Add `selectAll()` and `deselectAll()` to `ChatViewModel`
- Track `isSelectAllMode` boolean — when true, newly loaded messages in the pagination callback are automatically added to `selectedMessages`
- Selection toolbar gets a "Selecionar tudo" / "Desselecionar tudo" toggle
- Delete action: when `selectedMessages.size > 1`, show confirmation dialog "Deseja apagar X mensagens selecionadas?" before proceeding

---

## 5. Document Bubble Redesign

**Decision**: Redesign `FileMessageContent` in `MessageContent.kt` with file-type icon, metadata row, progress bar, and optional thumbnail

**Rationale**: Current file bubble is minimal. The redesigned bubble matches WhatsApp's visual density.

**Alternatives considered**:
- Separate composable — unnecessary; `MessageContent.kt` already dispatches by type
- In-app document viewer — out of scope; use system default viewer on tap

**Implementation notes**:
- File-type icon: Map MIME type to drawable resource — PDF (`ic_pdf`), Word (`ic_doc`), Excel (`ic_xls`), generic (`ic_file`)
- Metadata: file name (single line, ellipsize), file size (formatted), date/time
- Progress bar: show during `uploadProgress > 0 && uploadProgress < 1` (send) or when downloading from network (receive)
- Thumbnail: use `PdfRenderer` for PDFs (first page), `ThumbnailUtils` for images — on failure, omit thumbnail and show only icon + metadata
- Tap behavior: same as current — open with system `Intent(ACTION_VIEW)`
