# Quickstart: Chat UX Enhancements

**Phase**: 1 | **Date**: 2026-06-15 | **Feature**: [spec.md](specs/008-chat-ux-enhancements/spec.md)

## Prerequisites

- Android Studio Hedgehog (2023.1.1) or later
- Device/emulator with API 26+ and Google Play services
- At least one chat partner connection established (for sync tests)

## Setup

```bash
git checkout 008-chat-ux-enhancements
```

No new API keys, dependencies, or build configuration changes required.

---

## Validation Scenarios

### 1. Date Headers

| Step | Action | Expected |
|------|--------|----------|
| 1 | Open chat with messages from multiple days | "Hoje" header above today's messages |
| 2 | Scroll up past midnight boundary | "Ontem" header appears, sticks to top while scrolling within that group |
| 3 | Scroll to messages from 3 days ago | Day name shown (e.g., "sábado") |
| 4 | Scroll to messages older than 7 days | Full date shown (e.g., "15/06/2026") |

### 2. Select All

| Step | Action | Expected |
|------|--------|----------|
| 1 | Long-press a message | Toolbar shows "Selecionar tudo" button |
| 2 | Tap "Selecionar tudo" | All messages selected, counter updates |
| 3 | Tap delete | Confirmation dialog: "Deseja apagar X mensagens selecionadas?" |
| 4 | Tap "Selecionar tudo" again | All messages deselected |

### 3. GIF Support

| Step | Action | Expected |
|------|--------|----------|
| 1 | Tap attachment button | Attachment sheet shows "GIF" option |
| 2 | Tap "GIF" | Device gallery opens filtered to GIFs |
| 3 | Select a GIF | GIF sent, plays animated loop in bubble |
| 4 | Receive a GIF from partner | GIF plays animated loop in bubble |

### 4. Disappearing Timer

| Step | Action | Expected |
|------|--------|----------|
| 1 | Tap timer icon in input bar | Duration picker shows 24h / 7d / 90d |
| 2 | Select 24h | Timer icon shown on bubble after sending |
| 3 | Wait 24h (or mock timestamp) | Message disappears from both devices |
| 4 | Send message without timer | Normal permanent message (backward compatible) |
| 5 | Send message with media + 7d timer | Media and message both deleted after 7 days |

### 5. Document Bubble

| Step | Action | Expected |
|------|--------|----------|
| 1 | Send a PDF | Bubble shows PDF icon, filename, size, date |
| 2 | Download a received document | Progress bar visible during transfer |
| 3 | After download completes | Thumbnail preview shown (first page of PDF) |
| 4 | Send a file with broken thumbnail gen | No thumbnail area, icon + metadata still visible |
| 5 | Tap document bubble | Opens with system viewer |

## Key Files

| File | Purpose |
|------|---------|
| `data/local/dao/MessageDao.kt` | New timer queries |
| `data/model/Message.kt` | `expiresAt` field (existing, reused) |
| `ui/screens/ChatViewModel.kt` | New state: timer, select-all, GIF |
| `ui/components/chat/MessageItem.kt` | Timer icon, document bubble layout |
| `ui/components/chat/MessageList.kt` | Sticky date headers, select-all in toolbar |
| `ui/components/chat/MessageContent.kt` | Document redesign, GIF rendering |
| `ui/components/chat/ChatBottomBar.kt` | Timer picker, GIF attachment option |
| `ui/components/chat/ChatCommon.kt` | Date header composable |

## Commands

```bash
# Build
./gradlew :app:assembleDebug

# Unit tests
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.ui.screens.ChatViewModelTest"
./gradlew :app:testDebugUnitTest --tests "com.example.lovyn.data.repository.LocalChatRepositoryTest"

# Instrumented tests
./gradlew :app:connectedAndroidTest
```
