# Implementation Plan: Chat UX Enhancements

**Branch**: `008-chat-ux-enhancements` | **Date**: 2026-06-15 | **Spec**: [spec.md](specs/008-chat-ux-enhancements/spec.md)

**Input**: Feature specification from `specs/008-chat-ux-enhancements/spec.md`

**Note**: This template is filled in by the `/speckit.plan` command. See `.specify/templates/plan-template.md` for the execution workflow.

## Summary

Implement 6 WhatsApp-like UI enhancements to the partner chat: date headers with sticky scroll, "Selecionar tudo" in multi-select mode, GIF support from device gallery, per-message disappearing timers (24h/7d/90d — only for media/files, not text), redesigned document bubbles with file-type icon/metadata/progress bar/thumbnail, and chat space optimization (compact layout). All features must preserve existing chat functionality and follow the offline-first architecture.

## Technical Context

**Language/Version**: Kotlin 1.9+, Jetpack Compose BOM

**Primary Dependencies**: Jetpack Compose, Room, Ktor Client, Hilt, Coil (image loading with animated GIF support), Media3/ExoPlayer (video), WorkManager

**Storage**: Room (SQLite) — existing MessageEntity with `expiresAt` field

**Testing**: JUnit 5, MockK, Compose UI Test, Turbine (Flow testing)

**Target Platform**: Android 8+ (minSdk 26), targetSdk 34+

**Project Type**: Mobile app (Android, single-module)

**Performance Goals**: 60 fps scrolling with sticky date headers; selection of 1000+ messages without jank; GIF playback at native frame rate

**Constraints**: Offline-first (Room as source of truth); no external API keys (GIF picker local-only); backward-compatible with existing chat data

**Scale/Scope**: 1-on-1 couple chat; single user pair per device

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

### Principle I — Offline-First Architecture
- ✅ **Pass**: All features operate on local data first (Room). Timer expiry is independently calculated on each device. GIF picker is local-only. Date headers are computed from local timestamps. Document bubbles display local metadata.
- **Risk**: Timer deletion sync (best-effort) — no server coordination. Mitigated by per-device independent enforcement.

### Principle II — Privacy & Security
- ✅ **Pass**: No new network endpoints. No user data exposed. Timer messages auto-delete media from local storage.

### Principle III — Test-First (NON-NEGOTIABLE)
- ✅ **Gate PASS**: Each feature has acceptance scenarios and independent tests defined in the spec.

### Principle IV — Modular Architecture
- ✅ **Pass**: All changes are within existing UI components layer (`ui/components/chat/`, `ui/screens/`) and extend existing ViewModel patterns. No new architectural layers introduced.

### Principle V — Observability & Reliability
- ✅ **Pass**: Timer expiry logging, GIF picker empty states, thumbnail generation failure gracefully handled.

## Project Structure

### Documentation (this feature)

```text
specs/008-chat-ux-enhancements/
├── plan.md              # This file (/speckit.plan command output)
├── research.md          # Phase 0 output (/speckit.plan command)
├── data-model.md        # Phase 1 output (/speckit.plan command)
├── quickstart.md        # Phase 1 output (/speckit.plan command)
├── contracts/           # Phase 1 output (/speckit.plan command)
└── tasks.md             # Phase 2 output (/speckit.tasks command - NOT created by /speckit.plan)
```

### Source Code (repository root)

```text
app/src/main/java/com/example/lovyn/
├── data/
│   ├── local/entity/        # MessageEntity, ChatSettings
│   ├── local/dao/           # MessageDao (timer queries)
│   ├── model/               # Message domain model (expiresAt)
│   └── repository/          # IChatRepository (timer logic)
├── ui/
│   ├── components/chat/     # MessageItem, MessageList, ChatBottomBar, ChatCommon, ChatCards, EmojiPicker
│   ├── screens/             # ChatScreen, ChatViewModel, ChatProfileScreen
│   └── viewmodel/           # ChatSettingsViewModel
├── util/                    # StickerManager, date formatting utils
└── worker/                  # MessageSenderWorker

app/src/test/java/com/example/lovyn/
├── data/repository/         # LocalChatRepositoryTest
└── ui/screens/              # ChatViewModelTest, fakes/
```

**Structure Decision**: Standard Android single-module layout. Changes are scoped to existing packages — no new modules or architectural layers needed. All UI features extend existing composables (MessageItem, ChatBottomBar, MessageList).

## Complexity Tracking

> No constitution violations — all principles satisfied without exceptions.

| Violation | Why Needed | Simpler Alternative Rejected Because |
|-----------|------------|-------------------------------------|
| — | — | — |
