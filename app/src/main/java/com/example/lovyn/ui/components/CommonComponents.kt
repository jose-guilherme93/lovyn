package com.example.lovyn.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun VideoPlayer(
    uri: Uri, 
    modifier: Modifier = Modifier, 
    autoPlay: Boolean = true, 
    mute: Boolean = true,
    loop: Boolean = true,
    maxLoops: Int = Int.MAX_VALUE,
    resizeMode: Int = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT,
    onMuteToggle: ((Boolean) -> Unit)? = null
) {
    val context = LocalContext.current
    var isMuted by remember(uri) { mutableStateOf(mute) }
    var loopCount by remember(uri) { mutableIntStateOf(0) }
    
    val exoPlayer = remember(uri) {
        androidx.media3.exoplayer.ExoPlayer.Builder(context).build().apply {
            setMediaItem(androidx.media3.common.MediaItem.fromUri(uri))
            prepare()
            playWhenReady = autoPlay
            repeatMode = if (loop) androidx.media3.common.Player.REPEAT_MODE_ONE else androidx.media3.common.Player.REPEAT_MODE_OFF
            volume = if (isMuted) 0f else 1f
            
            addListener(object : androidx.media3.common.Player.Listener {
                override fun onMediaItemTransition(
                    mediaItem: androidx.media3.common.MediaItem?, 
                    reason: Int
                ) {
                    if (reason == androidx.media3.common.Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) {
                        loopCount++
                        if (loopCount >= maxLoops) {
                            pause()
                        }
                    }
                }
            })
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    Box(modifier = modifier.clickable { 
        if (!exoPlayer.isPlaying) {
            loopCount = 0 // Reset loop count on manual play
            exoPlayer.play()
        } else {
            exoPlayer.pause()
        }
    }) {
        AndroidView(
            factory = {
                androidx.media3.ui.PlayerView(context).apply {
                    player = exoPlayer
                    useController = false
                    this.resizeMode = resizeMode
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Botão de Mudo (Style Instagram)
        IconButton(
            onClick = { 
                isMuted = !isMuted
                exoPlayer.volume = if (isMuted) 0f else 1f
                onMuteToggle?.invoke(isMuted)
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                .size(32.dp)
        ) {
            Icon(
                imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                contentDescription = if (isMuted) "Ativar som" else "Desativar som",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
