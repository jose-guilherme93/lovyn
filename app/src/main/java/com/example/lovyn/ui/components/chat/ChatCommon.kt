package com.example.lovyn.ui.components.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.lovyn.data.model.MessageStatus
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lovyn.ui.screens.ChatViewModel
import com.example.lovyn.ui.components.AudioPlayerComponent

@Composable
fun DateHeader(label: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        HorizontalDivider(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f),
            shape = RoundedCornerShape(10.dp),
            tonalElevation = 0.5.dp
        ) {
            Text(
                text = label,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun MessageStatusIcon(
    status: MessageStatus,
    color: Color,
    uploadProgress: Float = 1f,
    onRetry: () -> Unit = {}
) {
    when (status) {
        MessageStatus.PENDING -> {
            if (uploadProgress in 0f..<1f) {
                LinearProgressIndicator(
                    progress = { uploadProgress },
                    modifier = Modifier.width(40.dp).height(2.dp),
                    color = color,
                    trackColor = color.copy(alpha = 0.2f)
                )
            } else {
                Icon(Icons.Default.Schedule, null, modifier = Modifier.size(11.dp), tint = color)
            }
        }
        MessageStatus.SENDING -> {
            CircularProgressIndicator(
                modifier = Modifier.size(11.dp),
                strokeWidth = 1.dp,
                color = color
            )
        }
        MessageStatus.SENDING_WITH_PROGRESS -> {
            LinearProgressIndicator(
                progress = { uploadProgress.coerceIn(0f, 1f) },
                modifier = Modifier.width(40.dp).height(2.dp),
                color = color,
                trackColor = color.copy(alpha = 0.2f)
            )
        }
        MessageStatus.SENT -> Icon(Icons.Default.Check, null, modifier = Modifier.size(11.dp), tint = color)
        MessageStatus.DELIVERED -> Icon(Icons.Default.DoneAll, null, modifier = Modifier.size(11.dp), tint = Color(0xFF34B7F1))
        MessageStatus.READ -> Icon(Icons.Default.DoneAll, null, modifier = Modifier.size(11.dp), tint = Color(0xFF34B7F1))
        MessageStatus.FAILED -> Icon(Icons.Default.Error, null, modifier = Modifier.size(11.dp).clickable { onRetry() }, tint = Color.Red)
    }
}

@Composable
fun PartnerStatusText(
    isOnline: Boolean,
    isTyping: Boolean,
    isRecordingAudio: Boolean,
    isRecordingVideo: Boolean,
    isPaused: Boolean,
    lastSeen: Long
) {
    val text = when {
        isTyping -> "digitando..."
        isRecordingAudio -> "gravando áudio..."
        isRecordingVideo -> "gravando vídeo..."
        isPaused -> "em pausa"
        isOnline -> "online"
        else -> {
            val now = System.currentTimeMillis()
            val diff = now - lastSeen
            when {
                diff < 60000 -> "visto por último agora"
                diff < 3600000 -> "visto por último há ${diff / 60000} min"
                else -> "visto por último hoje"
            }
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = if (isTyping || isRecordingAudio || isRecordingVideo || isOnline) MaterialTheme.colorScheme.primary else Color.Gray,
        fontWeight = if (isTyping || isRecordingAudio || isRecordingVideo) FontWeight.Bold else FontWeight.Normal
    )
}

@Composable
fun AudioPlayer(
    url: String?,
    waveform: ByteArray? = null,
    currentlyPlayingUrl: String?,
    isPlaying: Boolean,
    playbackProgress: Float,
    playbackDuration: Int,
    onToggleAudio: () -> Unit,
    onSeek: (Float) -> Unit
) {
    if (url == null) return
    val isActive = currentlyPlayingUrl == url

    AudioPlayerComponent(
        isPlaying = isActive && isPlaying,
        progress = if (isActive && playbackDuration > 0) playbackProgress else 0f,
        durationMs = if (isActive) playbackDuration else 0,
        waveform = waveform,
        onPlayPause = onToggleAudio,
        onSeek = if (isActive) onSeek else { _: Float -> }
    )
}

@Composable
fun IntegrityWarningIcon(integrityVerified: Boolean, checksum: String?, contentColor: Color) {
    if (checksum != null && !integrityVerified) {
        Icon(
            Icons.Default.Warning,
            null,
            modifier = Modifier.size(14.dp),
            tint = Color(0xFFFFA000)
        )
    }
}

fun formatTime(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return String.format(java.util.Locale.getDefault(), "%02d:%02d", m, s)
}
