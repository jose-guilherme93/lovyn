package com.example.lovyn.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lovyn.data.model.AudioRecorderState
import kotlinx.coroutines.delay

@Composable
fun AudioRecorderComponent(
    state: AudioRecorderState,
    durationMs: Long,
    onStartRecording: () -> Unit,
    onStopRecording: (shouldSend: Boolean) -> Unit,
    onCancelRecording: () -> Unit,
    modifier: Modifier = Modifier
) {
    val seconds = durationMs / 1000
    val minutes = seconds / 60
    val secs = seconds % 60
    val timeText = String.format("%02d:%02d", minutes, secs)
    val pulseAnim by animateFloatAsState(
        targetValue = if (state == AudioRecorderState.RECORDING) 1f else 0f,
        label = "pulse"
    )

    Box(modifier = modifier.fillMaxWidth()) {
        when (state) {
            AudioRecorderState.IDLE, AudioRecorderState.SENT, AudioRecorderState.CANCELLED -> {
                IconButton(
                    onClick = onStartRecording,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                ) {
                    Icon(
                        Icons.Default.Mic,
                        contentDescription = "Gravar áudio",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
            AudioRecorderState.RECORDING -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { onStopRecording(false) }) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Cancelar gravação",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                    Text(
                        text = timeText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.Red.copy(alpha = 0.5f + pulseAnim * 0.5f)
                    )
                    IconButton(onClick = { onStopRecording(true) }) {
                        Icon(
                            Icons.Default.Send,
                            contentDescription = "Enviar áudio",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            AudioRecorderState.PREVIEW -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = timeText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                    TextButton(onClick = onCancelRecording) {
                        Text("Cancelar")
                    }
                }
            }
            AudioRecorderState.PLAYING -> { }
        }
    }
}
