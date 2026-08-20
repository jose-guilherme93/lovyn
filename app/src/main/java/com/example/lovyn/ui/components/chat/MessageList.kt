package com.example.lovyn.ui.components.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.lovyn.data.model.Message
import com.example.lovyn.ui.screens.ChatViewModel
import com.example.lovyn.ui.screens.DateGroup
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@UnstableApi
@Composable
fun MessageList(
    dateGroupedMessages: List<DateGroup>,
    listState: LazyListState,
    myId: String,
    highlightedMessageId: String?,
    selectedMessageIds: Set<String>,
    isSelectionMode: Boolean,
    myBubbleColor: Color,
    partnerBubbleColor: Color,
    myBubbleBrush: Brush?,
    partnerBubbleBrush: Brush?,
    onImageClick: (String) -> Unit,
    onReply: (Message) -> Unit,
    onEdit: (Message) -> Unit,
    onReplyClick: (String) -> Unit,
    onStickerTap: (String) -> Unit,
    onToggleSelection: (Message) -> Unit,
    viewModel: ChatViewModel,
    currentlyPlayingUrl: String? = null,
    isPlaying: Boolean = false,
    playbackProgress: Float = 0f,
    playbackDuration: Int = 0
) {
    val scope = rememberCoroutineScope()
    val showScrollToBottom by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 5
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 80.dp),
            reverseLayout = true
        ) {
            dateGroupedMessages.forEach { group ->
                items(
                    items = group.messages,
                    key = { it.id },
                    contentType = { it.type }
                ) { message ->
                    MessageItem(
                        message = message,
                        isMe = message.senderId == myId,
                        isSelected = selectedMessageIds.contains(message.id),
                        myBubbleColor = myBubbleColor,
                        partnerBubbleColor = partnerBubbleColor,
                        myBubbleBrush = myBubbleBrush,
                        partnerBubbleBrush = partnerBubbleBrush,
                        isSelectionMode = isSelectionMode,
                        isHighlighted = message.id == highlightedMessageId,
                        showSelectionIndicator = isSelectionMode,
                        onImageClick = onImageClick,
                        onReply = onReply,
                        onReaction = { viewModel.reactToMessage(message.id, it) },
                        onReplyClick = onReplyClick,
                        onToggleSelection = { onToggleSelection(message) },
                        onStickerTap = onStickerTap,
                        onDelete = { viewModel.deleteMessage(it) },
                        onEdit = onEdit,
                        onInfo = { /* Show info dialog */ },
                        viewModel = viewModel,
                        currentlyPlayingUrl = currentlyPlayingUrl,
                        isPlaying = isPlaying,
                        playbackProgress = playbackProgress,
                        playbackDuration = playbackDuration
                    )
                }

                stickyHeader(key = group.label) {
                    DateHeader(label = group.label)
                }
            }
        }

        if (showScrollToBottom) {
            FloatingActionButton(
                onClick = { scope.launch { listState.animateScrollToItem(0) } },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
                    .size(40.dp),
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.ArrowDownward, null, modifier = Modifier.size(20.dp))
            }
        }
    }
}
