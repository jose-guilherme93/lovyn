# ViewModel State Contract: Chat UX Enhancements

**Type**: UI State | **Feature**: ChatScreen ↔ ChatViewModel

## New State Fields (ChatViewModelState / StateFlow)

```kotlin
data class ChatUiState(
    // ... existing fields unchanged ...

    // Multi-select
    val isSelectionMode: Boolean = false,
    val selectedMessages: Set<String> = emptySet(),
    val isSelectAllMode: Boolean = false,                          // NEW
    val showDeleteConfirmation: Boolean = false,                   // NEW

    // Timer
    val showTimerPicker: Boolean = false,                          // NEW
    val selectedTimerDuration: TimerDuration? = null,              // NEW

    // Date headers (computed from messages)
    val dateGroupedMessages: List<DateGroup> = emptyList(),        // NEW

    // Document/GIF
    val attachmentOptions: List<AttachmentOption> = listOf(        // MODIFIED: +GIF
        AttachmentOption.CAMERA,
        AttachmentOption.GALLERY,
        AttachmentOption.GIF,                                      // NEW
        AttachmentOption.DOCUMENT,
        AttachmentOption.AUDIO,
    )
)

data class DateGroup(
    val label: String,          // "Hoje", "Ontem", "sábado", "15/06/2026"
    val date: LocalDate,
    val messages: List<Message>
)

enum class TimerDuration(val label: String, val millis: Long) {
    HOURS_24("24h", 86_400_000L),
    DAYS_7("7 dias", 604_800_000L),
    DAYS_90("90 dias", 7_776_000_000L)
}
```

## New Actions / Events

```kotlin
sealed interface ChatAction {
    // ... existing actions unchanged ...

    data object ToggleSelectAll : ChatAction                          // NEW
    data object ConfirmDeleteSelected : ChatAction                    // NEW
    data object DismissDeleteConfirmation : ChatAction                // NEW
    data object ShowTimerPicker : ChatAction                          // NEW
    data object DismissTimerPicker : ChatAction                       // NEW
    data class SelectTimerDuration(val duration: TimerDuration) : ChatAction  // NEW
    data object ClearTimerSelection : ChatAction                      // NEW
    data class PickGif(val uri: Uri) : ChatAction                     // NEW
}
```

## Side Effects (Channel)

```kotlin
sealed interface ChatSideEffect {
    // ... existing effects unchanged ...

    data class ShowDeleteConfirmation(val count: Int) : ChatSideEffect  // NEW
    data object TimerPickerDismissed : ChatSideEffect                   // NEW
    data class GifPicked(val uri: Uri) : ChatSideEffect                 // NEW
}
```
