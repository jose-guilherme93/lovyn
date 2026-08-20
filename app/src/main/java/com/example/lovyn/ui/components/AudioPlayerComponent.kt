package com.example.lovyn.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class WaveformBar(
    val normalizedX: Float,
    val normalizedHeight: Float,
    val normalizedWidth: Float,
    val color: Color
)

@Composable
fun AudioPlayerComponent(
    isPlaying: Boolean,
    progress: Float,
    durationMs: Int,
    waveform: ByteArray?,
    onPlayPause: () -> Unit,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val waveformSamples = remember(waveform) {
        waveform?.let { bytes ->
            if (bytes.isNotEmpty()) {
                bytes.map { it.toFloat() / 127f }
            } else null
        }
    }
    val seconds = durationMs / 1000
    val minutes = seconds / 60
    val secs = seconds % 60
    val durationText = String.format("%02d:%02d", minutes, secs)
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface

    val bars = remember(waveformSamples, progress, primaryColor, onSurfaceColor) {
        val barCount = waveformSamples?.size ?: 40
        val progressIndex = (progress * barCount).toInt()
        val gapFraction = 0.1f
        List(barCount) { i ->
            val amplitude = waveformSamples?.getOrElse(i) { 0.5f } ?: 0.5f
            val isPlayed = i <= progressIndex
            WaveformBar(
                normalizedX = (i + gapFraction).toFloat() / barCount,
                normalizedHeight = amplitude * 0.8f,
                normalizedWidth = (1f - gapFraction * 2) / barCount,
                color = if (isPlayed) primaryColor
                        else onSurfaceColor.copy(alpha = 0.3f)
            )
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPlayPause, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pausar" else "Tocar",
                tint = primaryColor
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .clickable { }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerY = size.height / 2f
                bars.forEach { bar ->
                    val x = bar.normalizedX * size.width
                    val height = bar.normalizedHeight * size.height
                    val width = bar.normalizedWidth * size.width
                    drawLine(
                        color = bar.color,
                        start = Offset(x, centerY - height / 2f),
                        end = Offset(x, centerY + height / 2f),
                        strokeWidth = width
                    )
                }
            }
        }

        Text(
            text = durationText,
            fontSize = 12.sp,
            color = onSurfaceColor.copy(alpha = 0.6f),
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}
