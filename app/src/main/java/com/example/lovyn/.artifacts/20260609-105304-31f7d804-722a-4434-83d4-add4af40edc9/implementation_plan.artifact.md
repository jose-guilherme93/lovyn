# Camera and UI Fixes Plan

Fix photo orientation issues, usability of long-press camera/video recording, and video note styling in chat.

## Proposed Changes

### Camera Component
Fixes the photo rotation issue by passing the correct orientation to the `ImageCapture` metadata.

#### [CameraViewModel.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/viewmodel/CameraViewModel.kt)
- Update `takePhoto` to set `imageCapture.targetRotation` based on `context.display?.rotation`.

### Chat Component
Fixes major UI/UX bugs in the chat screen recording process and styling.

#### [ChatScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/ChatScreen.kt)
- **Video Note Recording**:
    - Replace `detectTapGestures` with `pointerInteropFilter` for the camera button to correctly handle `ACTION_UP` (stop recording on release if not locked).
    - Add visual feedback during recording: show a Lock icon and "Swipe up" arrow above the button.
    - Fix the "double send" bug: ensure the send button in the overlay stops the recording and triggers the send immediately.
    - **Fix Delete Button**: Introduce a `isCanceled` flag in the recording state to ensure that closing the overlay via the delete button does not trigger a message send during camera disposal.
- **Video Note Styling**:
    - Update `ChatBubble` to apply `clip(CircleShape)` directly to the `VideoPlayer` and its container.
    - Ensure `VideoPlayer` uses `RESIZE_MODE_ZOOM` to fill the circle properly.

#### [HomeScreen.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/ui/screens/HomeScreen.kt)
- Update the recording button in the "Mural" section to show the recording lock UI (Lock icon and arrows) during long press, matching the chat behavior.

### Utilities Component
Enhance media processing to ensure consistency.

#### [MediaUtils.kt](file:///home/joseti/StudioProjects/lovyn/app/src/main/java/com/example/lovyn/util/MediaUtils.kt)
- Ensure `generateThumbnail` also respects rotation for video frames by checking `MediaMetadataRetriever` metadata.

## Verification Plan

### Manual Verification
- **Photo Rotation**: Take photos in portrait and landscape modes using the custom camera and verify they appear correctly in chat and feed.
- **Recording Lock UI**: Long press the camera/mic buttons in Chat and Home. Verify the lock icon appears and sliding up actually locks it.
- **Release to Send**: Long press, record, and release. Verify it sends immediately (if not locked).
- **Locked Send**: Long press, slide up to lock, release. Continue recording, then press the send button. Verify it sends on the first tap.
- **Video Note Styling**: Send a video note and verify it appears as a perfect circle in the chat bubble without square artifacts.
