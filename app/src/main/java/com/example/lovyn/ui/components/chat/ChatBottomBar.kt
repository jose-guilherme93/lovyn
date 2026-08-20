package com.example.lovyn.ui.components.chat

import android.view.MotionEvent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.net.Uri
import androidx.compose.foundation.content.MediaType
import androidx.compose.foundation.content.consume
import androidx.compose.foundation.content.contentReceiver
import androidx.compose.foundation.content.hasMediaType
import kotlinx.coroutines.delay
import com.example.lovyn.data.model.Message
import androidx.media3.common.util.UnstableApi

@UnstableApi
@OptIn(ExperimentalComposeUiApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ChatBottomBar(
    textState: String,
    onTextChange: (String) -> Unit,
    replyingTo: Message?,
    editingMessage: Message?,
    onCloseReplyOrEdit: () -> Unit,
    onAttachmentClick: () -> Unit,
    onCameraLongClick: () -> Unit,
    onCameraClick: () -> Unit,
    onVideoNoteStop: (Boolean) -> Unit,
    onVideoNoteLock: () -> Unit,
    onSendClick: () -> Unit,
    onMicDown: (Float, Float) -> Unit,
    onMicMove: (Float, Float) -> Unit,
    onMicUp: (Boolean) -> Unit,
    onMicLock: () -> Unit = {},
    isRecording: Boolean,
    isRecordingLocked: Boolean,
    recordingDuration: Long,
    isVideoNoteRecording: Boolean,
    isVideoNoteLocked: Boolean,
    showEmojiPicker: Boolean,
    onEmojiPickerToggle: (Boolean) -> Unit,
    onEmojiSelected: (String) -> Unit,
    onStickerSelected: (String) -> Unit,
    onStickerToggle: (Boolean) -> Unit,
    showStickerPicker: Boolean,
    focusRequester: FocusRequester,
    onImagePasted: (Uri) -> Unit
) {
    var isCanceled by remember { mutableStateOf(false) }
    Surface(tonalElevation = 0.dp, modifier = Modifier.fillMaxWidth(), color = Color.Transparent) {
        Column(modifier = Modifier.navigationBarsPadding().imePadding()) {
            if (replyingTo != null || editingMessage != null) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f), modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(RoundedCornerShape(12.dp, 12.dp, 0.dp, 0.dp))) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (editingMessage != null) Icons.Default.Edit else Icons.AutoMirrored.Filled.Reply,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp).padding(end = 6.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (editingMessage != null) "Editar mensagem" else if (replyingTo?.senderId == "Partner") "Partner" else "Você",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 11.sp
                            )
                            Text(
                                text = (editingMessage ?: replyingTo)?.text ?: "",
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 13.sp
                            )
                        }
                        IconButton(onClick = onCloseReplyOrEdit, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Close, contentDescription = "Fechar", modifier = Modifier.size(18.dp)) }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, bottom = 6.dp, top = 2.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(24.dp))
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onEmojiPickerToggle(!showEmojiPicker) }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            if (showEmojiPicker) Icons.Default.Keyboard else Icons.Default.EmojiEmotions,
                            contentDescription = "Emoji",
                            tint = Color.Gray,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    if (isRecording) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Mic, null, Modifier.size(18.dp), Color.Red)
                            Spacer(Modifier.width(6.dp))
                            val min = (recordingDuration / 1000) / 60
                            val sec = (recordingDuration / 1000) % 60
                            Text(
                                text = String.format(java.util.Locale.getDefault(), "%02d:%02d", min, sec),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.Red,
                                fontSize = 15.sp
                            )
                            Spacer(Modifier.weight(1f))
                            if (isRecordingLocked) {
                                TextButton(onClick = { onMicUp(true) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                    Text("Cancelar", color = Color.Gray, fontSize = 14.sp)
                                }
                            } else {
                                Text(
                                    text = if (isCanceled) "Solte para cancelar" else "← deslize para cancelar",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isCanceled) Color.Red else Color.Gray,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    } else {
                        TextField(
                            value = textState,
                            onValueChange = onTextChange,
                            placeholder = { Text("Mensagem", color = Color.Gray, fontSize = 16.sp) },
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester)
                                .pointerInput(Unit) {
                                    detectTapGestures {
                                        onEmojiPickerToggle(false)
                                        focusRequester.requestFocus()
                                    }
                                }
                                .contentReceiver { content ->
                                    if (content.hasMediaType(MediaType.Image)) {
                                        content.consume { item ->
                                            item.uri?.let { uri ->
                                                onImagePasted(uri)
                                                true
                                            } ?: false
                                        }
                                    } else {
                                        content
                                    }
                                },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Default
                            ),
                            maxLines = 6,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedPlaceholderColor = Color.Gray,
                                unfocusedPlaceholderColor = Color.Gray
                            )
                        )
                    }

                    IconButton(onClick = onAttachmentClick, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Default.AttachFile,
                            contentDescription = "Anexar",
                            tint = Color.Gray,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    if (textState.isBlank() && !isRecording) {
                        var startY by remember { mutableFloatStateOf(0f) }
                        var isDown by remember { mutableStateOf(false) }
                        val haptic = LocalHapticFeedback.current

                        LaunchedEffect(isDown) {
                            if (isDown) {
                                delay(300)
                                if (isDown && !isVideoNoteRecording) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onCameraLongClick()
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .pointerInteropFilter {
                                    when (it.action) {
                                        MotionEvent.ACTION_DOWN -> {
                                            isDown = true
                                            startY = it.rawY
                                            true
                                        }
                                        MotionEvent.ACTION_MOVE -> {
                                            if (isVideoNoteRecording && !isVideoNoteLocked) {
                                                if (startY - it.rawY > 150) {
                                                    onVideoNoteLock()
                                                }
                                            }
                                            true
                                        }
                                        MotionEvent.ACTION_UP -> {
                                            if (isDown) {
                                                if (!isVideoNoteRecording) {
                                                    onCameraClick()
                                                } else if (!isVideoNoteLocked) {
                                                    onVideoNoteStop(false)
                                                }
                                                isDown = false
                                            }
                                            true
                                        }
                                        MotionEvent.ACTION_CANCEL -> {
                                            isDown = false
                                            if (isVideoNoteRecording && !isVideoNoteLocked) {
                                                onVideoNoteStop(false)
                                            }
                                            true
                                        }
                                        else -> false
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isVideoNoteRecording && !isVideoNoteLocked) {
                                Column(
                                    modifier = Modifier.offset(y = (-70).dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.Default.Lock,
                                        null,
                                        tint = Color.Gray.copy(alpha = 0.6f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Icon(
                                        Icons.Default.KeyboardArrowUp,
                                        null,
                                        tint = Color.Gray.copy(alpha = 0.6f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Icon(
                                Icons.Default.CameraAlt,
                                "Câmera",
                                tint = if (isVideoNoteRecording) Color.Red else Color.Gray,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                if (textState.isNotBlank()) {
                    IconButton(
                        onClick = onSendClick,
                        modifier = Modifier
                            .size(44.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                        colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White)
                    ) {
                        Icon(
                            if (editingMessage != null) Icons.Default.Check else Icons.AutoMirrored.Filled.Send,
                            "Enviar",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                } else if (!isVideoNoteRecording) {
                    var startY by remember { mutableFloatStateOf(0f) }
                    var startX by remember { mutableFloatStateOf(0f) }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(44.dp)
                    ) {
                        if (isRecording && !isRecordingLocked) {
                            Icon(
                                Icons.Default.Lock,
                                null,
                                Modifier
                                    .offset(y = (-60).dp)
                                    .size(18.dp),
                                Color.Gray.copy(alpha = 0.5f)
                            )
                            Icon(
                                Icons.Default.KeyboardArrowUp,
                                null,
                                Modifier
                                    .offset(y = (-44).dp)
                                    .size(18.dp),
                                Color.Gray.copy(alpha = 0.5f)
                            )
                        }
                        IconButton(
                            onClick = { if (isRecordingLocked) onSendClick() },
                            modifier = Modifier
                                .fillMaxSize()
                                .background(if (isRecording) Color.Red else MaterialTheme.colorScheme.primary, CircleShape)
                                .pointerInteropFilter {
                                    if (isRecordingLocked) return@pointerInteropFilter false
                                    when (it.action) {
                                        MotionEvent.ACTION_DOWN -> {
                                            startY = it.rawY; startX = it.rawX; isCanceled = false
                                            onMicDown(startY, startX)
                                            true
                                        }
                                        MotionEvent.ACTION_MOVE -> {
                                            onMicMove(it.rawY, it.rawX)
                                            if (startX - it.rawX > 150) {
                                                isCanceled = true
                                            } else if (startY - it.rawY > 150) {
                                                onMicLock()
                                            }
                                            true
                                        }
                                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                            onMicUp(isCanceled)
                                            true
                                        }
                                        else -> false
                                    }
                                },
                            colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White)
                        ) {
                            Icon(
                                if (isRecordingLocked) Icons.AutoMirrored.Filled.Send else if (isRecording) Icons.Default.Mic else Icons.Default.MicNone,
                                "Gravar Áudio",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            if (showEmojiPicker) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(8.dp)
                ) {
                    EmojiPickerGrid(
                        onEmojiSelected = onEmojiSelected,
                        onStickerClick = { onStickerToggle(!showStickerPicker) },
                        showStickers = showStickerPicker,
                        onStickerSelected = onStickerSelected
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerDurationPicker(
    selectedDuration: com.example.lovyn.ui.screens.TimerDuration?,
    onDurationSelected: (com.example.lovyn.ui.screens.TimerDuration?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp, start = 16.dp, end = 16.dp)
        ) {
            Text(
                "Mensagens temporárias",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(vertical = 16.dp)
            )
            Text(
                "As mensagens enviadas com timer serão apagadas automaticamente após o período selecionado.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Gray,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            com.example.lovyn.ui.screens.TimerDuration.entries.forEach { duration ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onDurationSelected(duration); onDismiss() }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selectedDuration == duration,
                        onClick = { onDurationSelected(duration); onDismiss() }
                    )
                    Text(duration.label, modifier = Modifier.padding(start = 8.dp))
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onDurationSelected(null); onDismiss() }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = selectedDuration == null,
                    onClick = { onDurationSelected(null); onDismiss() }
                )
                Text("Sem timer", modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}
