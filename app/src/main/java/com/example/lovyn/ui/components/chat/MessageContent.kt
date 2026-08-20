package com.example.lovyn.ui.components.chat

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.model.MessageStatus
import com.example.lovyn.ui.components.VideoPlayer
import com.example.lovyn.ui.screens.ChatViewModel
import com.example.lovyn.util.StickerManager
import java.io.File

@Composable
fun TextMessageContent(
    message: Message,
    isMe: Boolean,
    contentColor: Color,
    timeText: String,
    viewModel: ChatViewModel
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = message.text,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor
        )
        Row(
            modifier = Modifier.align(Alignment.End),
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
            if (isMe) {
                Spacer(Modifier.width(4.dp))
                MessageStatusIcon(message.status, contentColor.copy(alpha = 0.7f), uploadProgress = message.uploadProgress, onRetry = { viewModel.retryMessage(message.id) })
            }
            IntegrityWarningIcon(message.integrityVerified, message.checksum, contentColor.copy(alpha = 0.7f))
        }
    }
}

@Composable
fun ImageVideoMessageContent(
    message: Message,
    isMe: Boolean,
    contentColor: Color,
    timeText: String,
    onImageClick: (String) -> Unit,
    viewModel: ChatViewModel
) {
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 400.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onImageClick(message.id) }
        ) {
            if (isMe && message.uploadProgress < 1f) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LinearProgressIndicator(
                            progress = { message.uploadProgress.coerceIn(0f, 1f) },
                            modifier = Modifier.width(120.dp).height(4.dp),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.2f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${(message.uploadProgress * 100).toInt()}%",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
            if (message.type == com.example.lovyn.data.model.MessageType.IMAGE) {
                AsyncImage(
                    model = message.mediaUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f/9f).background(Color.Black)) {
                    Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(48.dp).align(Alignment.Center))
                }
            }
        }
        if (message.text.isNotBlank()) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
            )
        }
        Row(
            modifier = Modifier.align(Alignment.End),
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
            if (isMe) {
                Spacer(Modifier.width(4.dp))
                MessageStatusIcon(message.status, contentColor.copy(alpha = 0.7f), uploadProgress = message.uploadProgress, onRetry = { viewModel.retryMessage(message.id) })
            }
            IntegrityWarningIcon(message.integrityVerified, message.checksum, contentColor.copy(alpha = 0.7f))
        }
    }
}

@Composable
fun GifMessageContent(
    message: Message,
    isMe: Boolean,
    contentColor: Color,
    timeText: String,
    onImageClick: (String) -> Unit,
    viewModel: ChatViewModel
) {
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 400.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onImageClick(message.id) }
        ) {
            AsyncImage(
                model = message.mediaUrl,
                contentDescription = "GIF",
                modifier = Modifier.fillMaxWidth(),
                contentScale = ContentScale.Crop
            )
        }
        Row(
            modifier = Modifier.align(Alignment.End),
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
            if (isMe) {
                Spacer(Modifier.width(4.dp))
                MessageStatusIcon(message.status, contentColor.copy(alpha = 0.7f), uploadProgress = message.uploadProgress, onRetry = { viewModel.retryMessage(message.id) })
            }
        }
    }
}

@androidx.media3.common.util.UnstableApi
@Composable
fun VideoNoteMessageContent(
    message: Message,
    isMe: Boolean,
    contentColor: Color,
    timeText: String,
    viewModel: ChatViewModel
) {
    Box(modifier = Modifier.size(240.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.1f))) {
        if (message.mediaUrl != null) {
            VideoPlayer(
                uri = Uri.parse(message.mediaUrl),
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                loop = true,
                mute = true,
                maxLoops = 2
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Vídeo expirado", color = contentColor.copy(alpha = 0.5f))
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
                .background(Color.Black.copy(alpha = 0.4f), CircleShape)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (message.expiresAt != null) {
                    Icon(Icons.Default.Timer, null, modifier = Modifier.size(10.dp), tint = Color.White)
                    Spacer(Modifier.width(2.dp))
                }
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = Color.White
                )
                if (isMe) {
                    Spacer(Modifier.width(2.dp))
                    MessageStatusIcon(message.status, Color.White, uploadProgress = message.uploadProgress, onRetry = { viewModel.retryMessage(message.id) })
                }
                IntegrityWarningIcon(message.integrityVerified, message.checksum, Color.White)
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun StickerMessageContent(
    message: Message,
    isMe: Boolean,
    timeText: String,
    isSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    onStickerTap: (String) -> Unit,
    onReaction: (String) -> Unit,
    showMenu: MutableState<Boolean>,
    viewModel: ChatViewModel
) {
    val hAlign = if (isMe) Alignment.CenterEnd else Alignment.CenterStart
    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = hAlign) {
        Column(horizontalAlignment = if (isMe) Alignment.End else Alignment.Start) {
            Box(
                modifier = Modifier
                    .size(160.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .combinedClickable(
                        onClick = {
                            if (isSelectionMode) onToggleSelection()
                            else message.mediaUrl?.let { onStickerTap(it) }
                        },
                        onLongClick = {
                            if (isSelectionMode) onToggleSelection()
                            else showMenu.value = true
                        }
                    )
            ) {
                AsyncImage(
                    model = message.mediaUrl,
                    contentDescription = "Sticker",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (message.expiresAt != null) {
                    Icon(Icons.Default.Timer, null, modifier = Modifier.size(10.dp), tint = Color.Gray)
                    Spacer(Modifier.width(2.dp))
                }
                Text(timeText, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = Color.Gray)
                if (isMe) {
                    Spacer(Modifier.width(2.dp))
                    MessageStatusIcon(message.status, Color.Gray, uploadProgress = message.uploadProgress, onRetry = { viewModel.retryMessage(message.id) })
                }
                IntegrityWarningIcon(message.integrityVerified, message.checksum, Color.Gray)
            }
        }
    }
}

@Composable
fun FileMessageContent(
    message: Message,
    isMe: Boolean,
    contentColor: Color,
    timeText: String,
    viewModel: ChatViewModel
) {
    val context = LocalContext.current
    val mimeType = remember(message.fileName) {
        android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(
            message.fileName?.substringAfterLast('.', "")
        )
    }
    val icon = when {
        mimeType == "application/pdf" -> Icons.Default.PictureAsPdf
        mimeType?.startsWith("image/") == true -> Icons.Default.Image
        mimeType?.startsWith("video/") == true -> Icons.Default.VideoFile
        mimeType?.contains("word") == true -> Icons.Default.Description
        mimeType?.contains("excel") == true -> Icons.Default.TableChart
        else -> Icons.AutoMirrored.Filled.InsertDriveFile
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                message.mediaUrl?.let { path ->
                    val file = File(path)
                    if (file.exists()) {
                        try {
                            val uri = androidx.core.content.FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.provider",
                                file
                            )
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, mimeType)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            android.widget.Toast.makeText(context, "Não foi possível abrir o arquivo", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
    ) {
        Row(
            modifier = Modifier
                .padding(8.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (message.thumbnailBase64 != null) {
                AsyncImage(
                    model = remember(message.thumbnailBase64) {
                        android.util.Base64.decode(message.thumbnailBase64, android.util.Base64.DEFAULT)
                    },
                    contentDescription = null,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(contentColor.copy(alpha = 0.1f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = contentColor, modifier = Modifier.size(28.dp))
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = message.fileName ?: "Arquivo",
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sizeText = remember(message.fileSize) {
                    val bytes = message.fileSize ?: 0L
                    when {
                        bytes < 1024 -> "$bytes B"
                        bytes < 1024 * 1024 -> String.format("%.1f KB", bytes / 1024f)
                        else -> String.format("%.1f MB", bytes / (1024f * 1024f))
                    }
                }
                Text(
                    text = "$sizeText • $timeText",
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.6f)
                )
            }
        }

        if (isMe && message.uploadProgress < 1f && (message.status == MessageStatus.SENDING_WITH_PROGRESS || message.status == MessageStatus.PENDING || message.status == MessageStatus.SENDING)) {
            LinearProgressIndicator(
                progress = { message.uploadProgress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
                color = contentColor,
                trackColor = contentColor.copy(alpha = 0.1f)
            )
        }
    }
}
