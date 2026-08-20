# Feature Specification: Chat UX Enhancements

**Feature Branch**: `008-chat-ux-enhancements`

**Created**: 2026-06-15

**Status**: Draft

**Input**: User description: "melhorias de UI no chat com o parceiro: a experiência do chat deve ser o mais próximo possível com whatsapp. todas as funções que já existem no chat não devem alterar seu funcionamento"

## User Scenarios & Testing

### User Story 1 - Date Headers Between Messages (Priority: P1)

As a user, I want to see date separators ("Hoje", "Ontem", day of week, full date) between message groups in the chat, so I can easily orient myself in the conversation timeline.

**Why this priority**: Core navigation aid for any messaging app; low effort, high visual impact.

**Independent Test**: Can be verified by opening any chat with messages from different days and confirming date headers appear correctly.

**Acceptance Scenarios**:

1. **Given** a chat with messages from today, **When** the chat loads, **Then** a "Hoje" header is displayed before the first message of today
2. **Given** a chat with messages from yesterday and today, **When** scrolling up, **Then** an "Ontem" header appears between yesterday's and today's messages
3. **Given** a chat with messages from 3 days ago, **When** scrolling to that date, **Then** the day name (e.g., "sábado") is displayed as the header
4. **Given** a chat with messages older than 7 days, **When** scrolling to that date, **Then** the full date (e.g., "01/06/2026") is displayed as the header
5. **Given** the user sends a new message, **When** the day changes at midnight, **Then** a new "Hoje" header is automatically inserted

---

### User Story 2 - Select All in Multi-Select Mode (Priority: P1)

As a user, I want a "Selecionar tudo" button when I'm in message selection mode, so I can quickly manage multiple messages without tapping each one individually.

**Why this priority**: Directly requested by user for multi-select UX.

**Independent Test**: Can be verified by entering selection mode and tapping "Selecionar tudo" — all visible messages should be selected.

**Acceptance Scenarios**:

1. **Given** the user has entered multi-select mode by long-pressing a message, **When** the selection toolbar appears, **Then** a "Selecionar tudo" button is visible
2. **Given** the user taps "Selecionar tudo", **When** more messages are loaded by scrolling, **Then** newly loaded messages are also auto-selected
3. **Given** all messages are selected, **When** the user taps "Selecionar tudo" again, **Then** all messages are deselected

---

### User Story 3 - GIF Support via Local Picker (Priority: P2)

As a user, I want to send GIFs from my device's gallery in the chat, so I can express myself with animated images.

**Why this priority**: Enriches expressive communication but depends on device content.

**Independent Test**: Can be verified by opening the attachment picker, selecting a GIF from device gallery, and sending it.

**Acceptance Scenarios**:

1. **Given** the user taps the attachment button, **When** the attachment sheet opens, **Then** a "GIF" option is available
2. **Given** the user selects the GIF option, **When** the device gallery opens filtered to GIFs, **Then** the user can browse and select a GIF
3. **Given** the user selects a GIF, **When** it is sent, **Then** it plays automatically in the chat bubble
4. **Given** a received GIF, **When** viewed in chat, **Then** it plays in a loop automatically

---

### User Story 4 - Per-Message Disappearing Timer (Priority: P2)

As a user, I want to set a timer on media/files before sending them, so that sensitive messages disappear automatically after a set time.

**Why this priority**: Adds privacy control per-message, a hallmark WhatsApp feature. Timer only applies to media/file messages, not text-only messages (matching WhatsApp behavior).

**Independent Test**: Can be verified by selecting a media/file to send, tapping the timer icon in the preview toolbar, sending it, and confirming it disappears after the set duration.

**Acceptance Scenarios**:

1. **Given** the user selects a photo, video, file, or audio to send, **When** the media preview appears, **Then** a timer icon is visible in the preview toolbar
2. **Given** the user taps the timer icon in the media preview, **Then** a picker shows duration options (24h, 7d, 90d)
3. **Given** the user selects a duration, **When** they send the message, **Then** the message bubble shows a timer icon indicator
4. **Given** a timed message is sent, **When** the remaining time decreases, **Then** a visual countdown is shown on the message (optional: subtle indicator)
5. **Given** the timer expires, **When** the message is no longer visible in the chat, **Then** it is automatically removed from both sender and recipient views
6. **Given** a timed message includes media, **When** the timer expires, **Then** the media files are also deleted from local storage
7. **Given** the user is typing a text-only message, **When** the input bar is focused, **Then** NO timer icon is shown (timer is media/file-only)

---

### User Story 5 - Document Bubble Redesign (Priority: P2)

As a user, I want document/file messages to display rich information — file type icon, name, size, date, and download progress — so I can quickly identify and manage shared files.

**Why this priority**: Improves file-sharing UX to match WhatsApp's polished document bubbles.

**Independent Test**: Can be verified by sending or receiving a file and confirming all details and progress indicators are displayed.

**Acceptance Scenarios**:

1. **Given** a file message is sent or received, **When** it appears in chat, **Then** it displays a large file-type icon (PDF, Word, Excel, generic)
2. **Given** a file message, **When** displayed, **Then** it shows file name, file size, and date/time
3. **Given** the user downloads a received file, **When** the download is in progress, **Then** a progress bar is visible on the bubble
4. **Given** the file has finished downloading, **When** viewed, **Then** a thumbnail preview is shown if available (e.g., first page of PDF)
5. **Given** the user taps the file bubble, **When** the file is local, **Then** it opens with the system's default viewer

---

### User Story 6 - Chat Space Optimization (Priority: P2)

As a user, I want the chat layout to be compact and optimized like WhatsApp, so I can see more messages on screen without scrolling.

**Why this priority**: Improves information density and readability, making the chat feel more like a real messaging app.

**Independent Test**: Open any chat — message bubbles have tighter spacing, reduced padding, and more efficient use of horizontal and vertical space compared to the current layout.

**Acceptance Scenarios**:

1. **Given** the chat is open, **When** looking at message bubbles, **Then** vertical padding between bubbles is reduced to WhatsApp-like density (approximately 2-4dp gap)
2. **Given** the chat is open, **When** looking at the input bar, **Then** it uses minimal height with compact padding (matching WhatsApp's thin input bar)
3. **Given** the chat is open, **When** looking at the top bar, **Then** it uses minimal height without unnecessary spacing
4. **Given** the chat is open, **When** scrolling, **Then** more messages are visible per screen compared to the current layout (at least 20% more)
5. **Given** the chat is open, **When** bubble width is calculated, **Then** text bubbles use a maximum width of approximately 75% of screen (matching WhatsApp) instead of full width

---

### Edge Cases

- What happens when the user has no GIFs on their device? Show an empty state with suggestion to download GIFs.
- What happens when a timed message expires while the user is offline? The message is removed locally and the deletion syncs when back online.
- What happens when selecting "Selecionar tudo" with 1000+ messages? Selection should handle large lists without performance degradation.
- What happens with date headers during rapid message sending? The header should only appear on actual day boundary, not on every message.
- What happens when a document file is very large (>100MB)? Show the file info but warn about size; progress bar reflects download/send progress.
- What happens when device clocks are out of sync by more than 5 minutes? Timers may expire earlier or later than expected — a 5-minute tolerance window is applied before deletion to mitigate clock skew.
- What happens when the timer deletion sync message never reaches the partner? Each device enforces deletion independently based on local clock, so the message still disappears. The sync message is best-effort for UI consistency (e.g., removal from notification).
- What happens when a timed message is received after its timer has already expired locally? The message is shown briefly with an "expired" indicator and then removed.

## Requirements

### Functional Requirements

- **FR-001**: Chat MUST display date separator headers between messages from different days, following the pattern: "Hoje" for today, "Ontem" for yesterday, day name for current week, and "dd/mm/aaaa" for older dates
- **FR-002**: Date headers MUST use sticky scroll behavior — the current date section header pins to the top of the list while scrolling within that group, transitioning to the next date's header when crossing the boundary
- **FR-003**: Date headers MUST NOT interfere with the existing pagination/load-more mechanism
- **FR-004**: Multi-select mode MUST include a "Selecionar tudo" / "Desselecionar tudo" toggle button in the selection toolbar
- **FR-005**: "Selecionar tudo" MUST select all loaded messages and continue to auto-select newly loaded messages during scroll
- **FR-006**: The chat MUST provide a way to send GIFs from the device's local gallery/media store, accepting GIF MIME type in the media picker
- **FR-007**: GIFs MUST autoplay in a loop in the chat bubble and MUST bypass image compression to preserve animation
- **FR-008**: Users MUST be able to set a per-message expiration timer on media/files with options: 24 hours, 7 days, 90 days; timer MUST NOT be available for text-only messages
- **FR-009**: The timer picker MUST be accessible ONLY via a timer icon in the media/file preview toolbar (the screen shown after the user selects a photo, video, file, or audio to send); timer icons MUST NOT appear in the main input bar or attachment menu
- **FR-010**: Messages with an active timer MUST display a visual indicator (timer icon) on the bubble
- **FR-011**: When a timer expires, each device MUST independently remove the message from its local chat view, calculating expiry from the message's original send timestamp plus selected duration; sync of the deletion event is best-effort
- **FR-012**: Timed messages with media MUST also delete the associated media files from local storage upon expiration
- **FR-013**: Document/file bubbles MUST display a large contextual file-type icon (PDF, Word, Excel, image, generic)
- **FR-014**: Document bubbles MUST display file name, file size, and date/time
- **FR-015**: Document bubbles MUST show a download/send progress bar during transfer
- **FR-016**: Document bubbles MUST display a thumbnail preview when available (e.g., PDF first page); when thumbnail generation fails, omit the thumbnail area gracefully — show file-type icon + name + size + date without error placeholder
- **FR-017**: All new features MUST respect the existing offline-first architecture — operations MUST queue and sync when reconnected
- **FR-018**: All existing chat functionality MUST remain unchanged in behavior
- **FR-019**: When deleting 2+ messages via multi-select, a confirmation dialog MUST be shown: "Deseja apagar X mensagens selecionadas?"
- **FR-020**: Vertical spacing between message bubbles MUST be reduced to 2-4dp (WhatsApp density)
- **FR-021**: The input bar (ChatBottomBar) MUST use compact padding — matching WhatsApp's thin input height (approximately 48-52dp)
- **FR-022**: The top bar (ChatTopBar) MUST use compact padding, removing unnecessary spacing
- **FR-023**: Text message bubbles MUST have a maximum width of approximately 75% of screen width, aligned to the WhatsApp pattern
- **FR-024**: Overall chat layout padding (start/end of LazyColumn) MUST be reduced to maximize horizontal message area

### Key Entities

- **Message**: Existing domain model — the `expiresAt` field already exists and must be utilized for the timer feature. No new fields required for duration selection (store intended duration alongside the message metadata).
- **GifMedia**: GIPHY/online not used — GIFs are selected from the device's existing media store. No new entity required; reuse existing image/media sending pipeline with GIF format support.

## Success Criteria

### Measurable Outcomes

- **SC-001**: Date headers display correctly for all date boundaries (today, yesterday, this week, older) within a chat conversation
- **SC-002**: Users can select all visible messages with a single tap in multi-select mode
- **SC-003**: Users can send GIFs from device gallery and they autoplay in chat
- **SC-004**: Users can set a per-message timer (24h, 7d, 90d) before sending, with visible indicator on the bubble
- **SC-005**: Timed messages disappear from both sender and recipient views after expiration, including associated media files
- **SC-006**: Document bubbles show file-type icon, name, size, date, and download progress — matching WhatsApp's visual density
- **SC-007**: Timer icons appear ONLY in media/file preview, never in the main input bar or attachment menu
- **SC-008**: Chat layout is visibly more compact — at least 20% more messages visible per screen compared to current layout
- **SC-009**: All existing chat features continue to function identically after these UI enhancements

## Clarifications

### Session 2026-06-15

- Q: How does timer deletion sync when the partner's device is offline? → A: Timestamp trust — each device independently calculates expiry from the message's original send timestamp + selected duration, using its local clock. The deletion event is sent as a best-effort sync message when the deleting device is online, but each device enforces deletion independently. Clock skew of up to 5 minutes is tolerated (no deletion for messages within 5 min of the calculated expiry).
- Q: Should bulk delete ("Selecionar tudo" + delete) show a confirmation dialog? → A: Yes, a confirmation dialog "Deseja apagar X mensagens selecionadas?" when deleting 2+ messages in multi-select mode.
- Q: Does the existing media pipeline support GIFs, or does it need extension? → A: Extend the existing image pipeline — accept GIF MIME type in the picker, render animation frames in the composable, and suppress image compression for GIFs to preserve animation.
- Q: What does "sticky" mean for date headers — static, sticky scroll, or pinned top? → A: Sticky scroll headers — the current date section header pins to the top of the list while scrolling within that group (WhatsApp behavior).
- Q: What should the document bubble show when thumbnail generation fails? → A: Graceful fallback — simply omit the thumbnail area and show the file-type icon + name + size + date without any error placeholder.
- Q: Onde o botão de timer deve aparecer — na barra de input ou apenas no preview de mídia? → A: Apenas no preview de mídia/arquivo (após selecionar foto, vídeo, arquivo ou áudio para enviar), igual WhatsApp. Não deve aparecer na barra de input principal nem no menu de anexos. Timer só disponível para mídia/arquivo, não para mensagens de texto.
- Q: O layout do chat deve ser otimizado para maior densidade? → A: Sim. Reduzir padding vertical entre balões para 2-4dp, input bar compacto (48-52dp), top bar compacto, balões de texto com largura máxima de ~75% da tela, padding lateral reduzido.

## Assumptions

- No external GIF API key is required — GIF support is limited to local device GIFs selected from the media picker
- The existing `expiresAt` field on the Message entity will be repurposed for the per-message timer
- The existing media sending pipeline will be extended to support GIF format (likely already supported via image/video pipeline)
- Date header formatting follows the Brazilian Portuguese locale consistent with the rest of the app
- The existing multi-select state management in ChatViewModel will be extended with a "select all" action
- Document bubble redesign replaces the current file bubble layout entirely but preserves all existing interactions (tap to open, share, etc.)
