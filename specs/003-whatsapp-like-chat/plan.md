# Implementation Plan: WhatsApp-like Chat Foundation

**Branch**: `002-modular-codebase-analysis` | **Date**: 2026-06-11 | **Spec**: [spec.md](spec.md)

**Note**: This template is filled in by the `/speckit.plan` command.

## Summary

Redesign the chat experience to match modern messaging standards: voice messages, media optimization for storage savings, customizable themes/wallpapers, partner profile media gallery, fast full-text message search, and buttery-smooth scrolling performance.

## Technical Context

**Language/Version**: Kotlin 1.9+, Java 17

**Primary Dependencies**: Jetpack Compose, Room (SQLite), ExoPlayer/Media3 for audio, CameraX for capture, Coil for image loading, Coroutines + Flow

**Storage**: Room database (SQLite) + app-local file system for media files  (DB version bump required)

**Testing**: JUnit 5, MockK, Compose UI Test, Turbine for Flow testing

**Target Platform**: Android 8.0+ (API 26+)

**Project Type**: Mobile app (Android, single module with package-by-feature organization)

**Performance Goals**: 60 fps chat scrolling, <1s to open conversation with 10k messages, search results in <500ms for 50k indexed messages

**Constraints**: <200ms scroll response time, <100MB additional storage for FTS index, offline-capable (no server dependency for search/indexing)

**Scale/Scope**: Single couple per device, up to 5 years of message history, ~50 new files (7 new + 8 modified)

## Constitution Check

*GATE: No constitution file found. Skipping.*

## Project Structure

### Documentation (this feature)

```text
specs/003-whatsapp-like-chat/
├── plan.md              # This file
├── research.md          # Phase 0 output
├── data-model.md        # Phase 1 output
├── quickstart.md        # Phase 1 output
├── contracts/           # Phase 1 output
└── tasks.md             # Phase 2 output (created by /speckit.tasks)
```

### Source Code (repository root)

```text
app/src/main/java/com/example/lovyn/
├── data/
│   ├── local/
│   │   ├── entity/
│   │   │   ├── MessageEntity.kt        # [MODIFY] Add audio/media fields
│   │   │   ├── ChatSettings.kt          # [MODIFY] Add theme/wallpaper fields
│   │   │   └── ChatTheme.kt             # [NEW] Theme definitions
│   │   ├── dao/
│   │   │   ├── MessageDao.kt            # [MODIFY] Add FTS + media queries
│   │   │   └── ChatSettingsDao.kt       # [MODIFY] Add theme/wallpaper queries
│   │   └── AppDatabase.kt              # [MODIFY] Add FTS, bump version
│   └── repository/
│       ├── IChatRepository.kt           # [MODIFY] Add audio/search methods
│       └── LocalChatRepository.kt       # [MODIFY] Implement new methods
├── ui/
│   ├── screens/
│   │   ├── ChatScreen.kt               # [MODIFY] Audio, themes, wallpaper, search, fluidity
│   │   ├── ChatViewModel.kt            # [MODIFY] Audio state, search state, media pipeline
│   │   ├── ChatProfileScreen.kt        # [MODIFY] Add media gallery tab
│   │   ├── ChatSettingsScreen.kt       # [MODIFY] Theme/wallpaper picker
│   │   └── MediaGalleryScreen.kt       # [NEW] Partner media gallery
│   └── components/
│       ├── AudioRecorderComponent.kt    # [NEW] Voice recording UI + controller
│       ├── AudioPlayerComponent.kt      # [NEW] Voice playback UI + waveform
│       └── MessageSearchSheet.kt        # [NEW] Search bottom sheet
├── util/
│   ├── MediaOptimizer.kt               # [NEW] Image/video compression
│   └── StorageManager.kt               # [NEW] Storage usage + cleanup
└── worker/
    └── FileCleanupWorker.kt            # [MODIFY] Handle smart cleanup schedule

app/src/test/java/com/example/lovyn/
├── ui/screens/
│   └── ChatViewModelTest.kt            # [MODIFY] Add audio, search, media tests
└── ... (existing test structure)
```

**Structure Decision**: Single Android module with package-by-feature organization — matches existing project structure. No new modules needed.

## Complexity Tracking

> No constitution violations to justify.
