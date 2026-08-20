# Spec: Chat Screen Performance & Structural Fixes

- **Status**: `Completed`
- **Author**: `Antigravity`
- **Created Date**: `2026-06-09`
- **Last Updated**: `2026-06-09`

---

## 🎯 Goal & Context
The Chat Screen currently has several structural and performance issues that cause frame drops (jank) during scrolling and active audio/video note interactions. The goal is to optimize Jetpack Compose recomposition, eliminate main-thread file I/O operations, memoize list item properties, and resolve gesture and player lifecycle bugs.

---

## 👥 User Stories & Requirements
- **Requirement A**: The chat list must scroll smoothly without frame drops (60+ FPS).
- **Requirement B**: Playing an audio message must only recompose the playing audio bubble, not all audio bubbles or the whole screen.
- **Requirement C**: File existence checks (like wallpaper files) must not block the UI thread.
- **Requirement D**: Gestures (swipe-to-reply) must always work with the latest callbacks without restarting the gesture detector.
- **Requirement E**: Video player instances must be properly re-initialized when media URIs change.

---

## 🏗 Technical Design & Architecture

### 1. Wallpaper Loading Optimization
- Avoid calling `file.exists()` in the Composable body of `ChatScreen`.
- Move the disk check to a `LaunchedEffect` running on `Dispatchers.IO`. Store the status in a local state `wallpaperExists`.

### 2. Audio Player Recomposition Isolation
- Split the `AudioPlayer` component into `ActiveAudioPlayer` (which collects playback progress and duration state flows) and `InactiveAudioPlayer` (which only displays static play actions and does not observe progress flows).
- Only instantiate `ActiveAudioPlayer` when the current message media URL matches `currentlyPlayingUrl`.

### 3. Lambda memoization and hoisting
- Hoist lambdas like `onEdit`, `onDelete`, `onReply`, `onInfo`, and `onReplyClick` outside of the `LazyColumn` items builder and wrap them in `remember` / `rememberUpdatedState` blocks.
- Wrap item-specific lambdas like `onReaction` and `onToggleSelection` in `remember(message.id)` blocks inside the list.

### 4. Property Caching in List Items
- Wrap `isMe` in `remember(message.senderId, myName)` to avoid trimming strings on every recomposition.
- Wrap `isGrouped` in `remember(message, nextMessage)` to avoid recalculating intervals on every recomposition.

### 5. Video Note Player Lifecycle
- Fix `ExoPlayer` instantiation in `VideoPlayer` to use `remember(uri)` so it is re-created if the URI changes.
- Bind the `DisposableEffect` to the `exoPlayer` instance to correctly release resources.

### 6. Swipe-To-Reply Stale Closure
- Use `rememberUpdatedState(onReply)` inside `pointerInput` in `ChatBubble` to prevent the swipe gesture from capturing stale callback references.

---

## 📂 Target Files Map

### [MODIFY] Files
- `[ChatScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/ChatScreen.kt)` - Optimize Compose state, memoize lambdas, cache computed properties, split AudioPlayer, and fix wallpaper check.
- `[CommonComponents.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/components/CommonComponents.kt)` - Fix ExoPlayer lifecycle key in VideoPlayer.

---

## ✅ Verification & Testing Plan

### Manual Verification
- [ ] Verify scrolling is smooth on both text and media messages.
- [ ] Play an audio file and verify that other audio bubbles do not recompose (verified via layout inspection / logger).
- [ ] Verify swipe-to-reply registers the correct message even after scrolling.
- [ ] Change/apply a wallpaper and verify it displays instantly without blocking the app.
