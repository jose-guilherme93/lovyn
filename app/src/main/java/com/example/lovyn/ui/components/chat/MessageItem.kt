package com.example.lovyn.ui.components.chat

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.model.MessageType
import com.example.lovyn.ui.screens.ChatViewModel
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@UnstableApi
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageItem(
    message: Message,
    isMe: Boolean,
    isSelected: Boolean,
    myBubbleColor: Color,
    partnerBubbleColor: Color,
    myBubbleBrush: Brush?,
    partnerBubbleBrush: Brush?,
    isSelectionMode: Boolean,
    isHighlighted: Boolean,
    showSelectionIndicator: Boolean,
    onImageClick: (String) -> Unit,
    onReply: (Message) -> Unit,
    onReaction: (String) -> Unit,
    onReplyClick: (String) -> Unit,
    onToggleSelection: () -> Unit,
    onStickerTap: (String) -> Unit,
    onDelete: (String) -> Unit,
    onEdit: (Message) -> Unit,
    onInfo: (Message) -> Unit,
    viewModel: ChatViewModel,
    currentlyPlayingUrl: String? = null,
    isPlaying: Boolean = false,
    playbackProgress: Float = 0f,
    playbackDuration: Int = 0
) {
    val telegramShapeMe = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
    val telegramShapePartner = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)

    val hAlign = if (isMe) Alignment.CenterEnd else Alignment.CenterStart
    val shape = if (isMe) telegramShapeMe else telegramShapePartner
    val isVideoNote by remember(message.type) { derivedStateOf { message.type == MessageType.VIDEO_NOTE } }
    val isSticker by remember(message.type) { derivedStateOf { message.type == MessageType.STICKER } }
    val highlightColor by animateColorAsState(
        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
        else if (isHighlighted) Color.Yellow.copy(alpha = 0.3f)
        else Color.Transparent,
        tween(500)
    )
    var showMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var hasTriggeredHaptic by remember { mutableStateOf(false) }

    val currentOnReply by rememberUpdatedState(onReply)

    var showBigHeart by remember { mutableStateOf(false) }
    val heartScale = remember { Animatable(0f) }
    val heartAlpha = remember { Animatable(0f) }

    LaunchedEffect(message.reaction) {
        if (message.reaction == "❤️") {
            showBigHeart = true
            launch {
                heartScale.animateTo(2.5f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                delay(500)
                heartScale.animateTo(0f, tween(300))
                showBigHeart = false
            }
            launch {
                heartAlpha.animateTo(1f, tween(200))
                delay(600)
                heartAlpha.animateTo(0f, tween(300))
            }
        }
    }

    val bubbleBrush = if (isMe) myBubbleBrush ?: SolidColor(myBubbleColor) else partnerBubbleBrush ?: SolidColor(partnerBubbleColor)
    val bubbleColor = if (isMe) myBubbleColor else partnerBubbleColor
    val contentColor = if (bubbleColor.luminance() > 0.5f) Color.Black else Color.White

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(highlightColor)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val newOffset = (offsetX.value + dragAmount).coerceIn(0f, 150f)
                        scope.launch { offsetX.snapTo(newOffset) }

                        if (newOffset >= 100f && !hasTriggeredHaptic) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            hasTriggeredHaptic = true
                        } else if (newOffset < 100f) {
                            hasTriggeredHaptic = false
                        }
                    },
                    onDragEnd = {
                        if (offsetX.value >= 100f) currentOnReply(message)
                        scope.launch { offsetX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                        hasTriggeredHaptic = false
                    },
                    onDragCancel = {
                        scope.launch { offsetX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                        hasTriggeredHaptic = false
                    }
                )
            }
            .padding(vertical = 1.dp, horizontal = 4.dp)
    ) {
        if (offsetX.value > 0f) {
            Box(
                modifier = Modifier.align(Alignment.CenterStart).padding(start = (offsetX.value / 4).dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Reply, null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = (offsetX.value / 100f).coerceIn(0f, 1f)),
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Box(
            modifier = Modifier.align(hAlign).offset { IntOffset(offsetX.value.roundToInt(), 0) },
            contentAlignment = Alignment.Center
        ) {
            val showMenuState = remember { mutableStateOf(false) }
            val timeText = remember(message.timestamp) {
                java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(message.timestamp))
            }

            if (isSticker) {
                StickerMessageContent(
                    message = message,
                    isMe = isMe,
                    timeText = timeText,
                    isSelectionMode = isSelectionMode,
                    onToggleSelection = onToggleSelection,
                    onStickerTap = onStickerTap,
                    onReaction = onReaction,
                    showMenu = showMenuState,
                    viewModel = viewModel
                )
                showMenu = showMenuState.value
            } else {
                Surface(
                    color = Color.Transparent,
                    shape = shape,
                    tonalElevation = 0.dp,
                    shadowElevation = if (isVideoNote) 0.dp else 0.5.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .then(
                            if (isVideoNote) Modifier
                            else Modifier.background(if (message.isDeleted) Color.Gray.copy(alpha = 0.2f) else Color.Transparent, shape)
                                .then(if (!message.isDeleted) Modifier.background(bubbleBrush, shape) else Modifier)
                        )
                        .combinedClickable(
                            onClick = {
                                if (isSelectionMode) {
                                    onToggleSelection()
                                } else if (message.type == MessageType.IMAGE || message.type == MessageType.VIDEO || message.type == MessageType.VIDEO_NOTE) {
                                    if (!isVideoNote) message.mediaUrl?.let { onImageClick(message.id) }
                                }
                            },
                            onDoubleClick = {
                                if (!message.isDeleted) onReaction("❤️")
                            },
                            onLongClick = {
                                if (isSelectionMode) {
                                    onToggleSelection()
                                } else {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    showMenuState.value = true
                                }
                            }
                        )
                ) {
                    Column(modifier = Modifier.padding(horizontal = if (isVideoNote) 0.dp else 4.dp, vertical = if (isVideoNote) 0.dp else 4.dp)) {
                        if (message.isDeleted) {
                            Text("Mensagem apagada", style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, color = Color.Gray, modifier = Modifier.padding(horizontal = 4.dp))
                        } else {
                            if (message.replyToText != null) {
                                Surface(
                                    color = contentColor.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.padding(bottom = 4.dp).fillMaxWidth().clickable { message.replyToId?.let { onReplyClick(it) } }
                                ) {
                                    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                                        Box(modifier = Modifier.fillMaxHeight().width(4.dp).background(contentColor.copy(alpha = 0.5f), RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp)))
                                        Text(
                                            text = message.replyToText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = contentColor.copy(alpha = 0.7f),
                                            modifier = Modifier.padding(8.dp),
                                            maxLines = 2,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.widthIn(min = 60.dp).padding(horizontal = 4.dp)) {
                                when (message.type) {
                                    MessageType.IMAGE, MessageType.VIDEO -> {
                                        ImageVideoMessageContent(message, isMe, contentColor, timeText, onImageClick, viewModel)
                                    }
                                    MessageType.GIF -> {
                                        GifMessageContent(message, isMe, contentColor, timeText, onImageClick, viewModel)
                                    }
                                    MessageType.VIDEO_NOTE -> {
                                        VideoNoteMessageContent(message, isMe, contentColor, timeText, viewModel)
                                    }
                                    MessageType.AUDIO -> {
                                        val audioUrl = message.mediaUrl
                                        Column {
                                            if (audioUrl != null) {
                                                AudioPlayer(
                                                    url = audioUrl,
                                                    waveform = message.audioWaveform,
                                                    currentlyPlayingUrl = currentlyPlayingUrl,
                                                    isPlaying = isPlaying,
                                                    playbackProgress = playbackProgress,
                                                    playbackDuration = playbackDuration,
                                                    onToggleAudio = { viewModel.toggleAudio(audioUrl) },
                                                    onSeek = { viewModel.seekTo(audioUrl, it) }
                                                )
                                            }
                                            if (isMe) {
                                                Spacer(Modifier.height(2.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (message.expiresAt != null) {
                                                        Icon(Icons.Default.Timer, null, modifier = Modifier.size(10.dp), tint = contentColor.copy(alpha = 0.7f))
                                                        Spacer(Modifier.width(2.dp))
                                                    }
                                                    Text(
                                                        text = timeText,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 10.sp,
                                                        color = contentColor.copy(alpha = 0.7f)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    MessageStatusIcon(message.status, contentColor.copy(alpha = 0.7f), uploadProgress = message.uploadProgress, onRetry = { viewModel.retryMessage(message.id) })
                                                }
                                            }
                                        }
                                    }
                                    MessageType.TEXT -> {
                                        TextMessageContent(message, isMe, contentColor, timeText, viewModel)
                                    }
                                    MessageType.FILE -> {
                                        FileMessageContent(message, isMe, contentColor, timeText, viewModel)
                                    }
                                    else -> {
                                        TextMessageContent(message, isMe, contentColor, timeText, viewModel)
                                    }
                                }
                            }
                        }
                    }
                }
                showMenu = showMenuState.value
            }

            if (message.reaction != null && !message.isDeleted) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .align(if (isMe) Alignment.BottomStart else Alignment.BottomEnd)
                        .offset(y = 12.dp, x = if (isMe) 8.dp else (-8).dp)
                        .shadow(2.dp, CircleShape)
                ) {
                    Text(text = message.reaction, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp), fontSize = 12.sp)
                }
            }

            if (showBigHeart) {
                Icon(
                    Icons.Default.Favorite,
                    contentDescription = null,
                    tint = Color.Red,
                    modifier = Modifier
                        .size(40.dp)
                        .scale(heartScale.value)
                        .alpha(heartAlpha.value)
                        .align(Alignment.Center)
                )
            }
        }
    }

    if (showMenu && !message.isDeleted) {
        MessageContextMenu(
            message = message,
            isMe = isMe,
            onDismiss = { showMenu = false },
            onReaction = { onReaction(it); showMenu = false },
            onCopy = { clipboardManager.setText(AnnotatedString(message.text)); showMenu = false },
            onDelete = { onDelete(message.id); showMenu = false },
            onEdit = { onEdit(message); showMenu = false },
            onInfo = { onInfo(message); showMenu = false },
            onShare = { context.startActivity(Intent.createChooser(Intent().apply { action = Intent.ACTION_SEND; putExtra(Intent.EXTRA_TEXT, message.text); type = "text/plain" }, "Compartilhar mensagem")); showMenu = false },
            onCopyImage = {
                message.mediaUrl?.let { url ->
                    val uri = if (url.startsWith("/")) Uri.fromFile(File(url)) else Uri.parse(url)
                    val clip = android.content.ClipData.newUri(context.contentResolver, "imagem", uri)
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(clip)
                    if (android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.S_V2) {
                        Toast.makeText(context, "Imagem copiada para o clipboard", Toast.LENGTH_SHORT).show()
                    }
                }
                showMenu = false
            },
            onReply = { onReply(message); showMenu = false },
            onSelect = { onToggleSelection(); showMenu = false }
        )
    }
}
