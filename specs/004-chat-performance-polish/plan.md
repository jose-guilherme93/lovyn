# Implementation Plan: Chat Scroll Jank & Media Rendering Fixes

**Branch**: `004-chat-performance-polish` | **Date**: 2026-06-12 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/004-chat-performance-polish/spec.md`

**Note**: This template is filled in by the `/speckit.plan` command. See `.specify/templates/plan-template.md` for the execution workflow.

## Summary

Fix chat list jank when scrolling through media messages (image, audio, video). Pure text scrolls smoothly. All media types are equally affected. Root cause is per-item main-thread work and unnecessary recomposition triggered by ViewModel state flows collected inside individual item composables. Fix strategy: hoist audio state collection out of item composables, debounce list emissions, use `SubcomposeAsyncImage` consistently, and cache expensive calculations.

## Technical Context

**Language/Version**: Kotlin 1.9+, Java 17

**Primary Dependencies**: Jetpack Comppose, Room (SQLite), ExoPlayer/Media3 for audio, Coil for image loading, Coroutines + Flow

**Storage**: Room database (SQLite) + app-local file system for media files (no DB changes expected)

**Testing**: JUnit 5, MockK, Compose UI Test, Turbine for Flow testing

**Target Platform**: Android 8.0+ (API 26+)

**Project Type**: Mobile app (Android, single module with package-by-feature organization)

**Performance Goals**: 60 fps chat scrolling through mixed media, zero frame drops when media items enter viewport, <3% janky frames

**Constraints**: No database schema changes, offline-capable, must not regress text-only scroll performance

**Scale/Scope**: Up to 5 years of message history, ~7 modified files (0 new, 0 deleted), all changes in UI + util layer

## Constitution Check

*GATE: No constitution file found. Skipping.*

## Project Structure

### Documentation (this feature)

```text
specs/004-chat-performance-polish/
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
├── ui/
│   ├── components/
│   │   └── chat/
│   │       ├── MessageItem.kt              # [MODIFY] Fix main-thread work, hoist audio state, cache heavy calcs
│   │       ├── MessageContent.kt           # [MODIFY] Use SubcomposeAsyncImage for sticker, cache file-size calc
│   │       ├── ChatCommon.kt               # [MODIFY] AudioPlayer: collect states once, not per-item
│   │       └── MessageList.kt              # [MODIFY] Debounce rapid list emissions, add stable keys per type
│   └── screens/
│       ├── ChatScreen.kt                   # [MODIFY] Hoist audio state collection above LazyColumn, add debounce
│       └── ChatViewModel.kt                # [MODIFY] Debounce status updates, pre-compute expensive values
├── util/
│   └── MediaUtils.kt                       # [MODIFY] Add file-based thumbnail cache, ensure async decode
```

app/src/test/java/com/example/lovyn/
└── (existing test structure, add performance tests)

```

**Structure Decision**: Single Android module with package-by-feature organization — matches existing project structure. All changes are bug fixes in existing files; no new files needed.

## Complexity Tracking

> No constitution violations to justify.
