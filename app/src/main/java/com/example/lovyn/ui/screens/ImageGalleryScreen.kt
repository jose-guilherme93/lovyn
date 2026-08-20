package com.example.lovyn.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.lovyn.data.model.MessageType
import androidx.compose.ui.viewinterop.AndroidView
import android.net.Uri
import java.io.File

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageGalleryScreen(
    viewModel: ChatViewModel,
    initialMessageId: String,
    onBack: () -> Unit
) {
    val messages by viewModel.messages.collectAsState()
    val imageMessages = remember(messages) {
        messages.filter { (it.type == MessageType.IMAGE || it.type == MessageType.VIDEO) && it.mediaUrl != null }.reversed()
    }
    
    val initialIndex = remember(imageMessages, initialMessageId) {
        val index = imageMessages.indexOfFirst { it.id == initialMessageId }
        if (index >= 0) index else 0
    }

    if (imageMessages.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Nenhuma mídia encontrada", color = Color.White)
            TextButton(onClick = onBack) { Text("Voltar") }
        }
        return
    }

    val pagerState = rememberPagerState(initialPage = initialIndex) { imageMessages.size }

    Scaffold(
        containerColor = Color.Black,
        topBar = {
            TopAppBar(
                title = {
                    val currentMessage = imageMessages.getOrNull(pagerState.currentPage)
                    Column {
                        Text(
                            text = currentMessage?.senderId ?: "",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        currentMessage?.let {
                            Text(
                                text = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
                                    .format(java.util.Date(it.timestamp)),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.LightGray
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black.copy(alpha = 0.5f),
                    titleContentColor = Color.White
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Color.Black)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                pageSpacing = 16.dp
            ) { page ->
                val message = imageMessages[page]
                val isVideo = message.type == MessageType.VIDEO

                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (isVideo) {
                        val context = androidx.compose.ui.platform.LocalContext.current
                        val videoUri = remember(message.mediaUrl) {
                            if (message.mediaUrl?.startsWith("/") == true) {
                                Uri.fromFile(File(message.mediaUrl))
                            } else {
                                try {
                                    val tempFile = File(context.cacheDir, "temp_video_play_${message.id}.mp4")
                                    if (!tempFile.exists() && message.mediaUrl != null) {
                                        val bytes = Base64.decode(message.mediaUrl, Base64.DEFAULT)
                                        tempFile.writeBytes(bytes)
                                    }
                                    Uri.fromFile(tempFile)
                                } catch (e: Exception) {
                                    null
                                }
                            }
                        }

                        if (videoUri != null) {
                            val exoPlayer = remember(videoUri) {
                                androidx.media3.exoplayer.ExoPlayer.Builder(context).build().apply {
                                    setMediaItem(androidx.media3.common.MediaItem.fromUri(videoUri))
                                    prepare()
                                    playWhenReady = true
                                }
                            }
                            DisposableEffect(exoPlayer) {
                                onDispose { exoPlayer.release() }
                            }
                            AndroidView(
                                factory = {
                                    androidx.media3.ui.PlayerView(it).apply {
                                        player = exoPlayer
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text("Erro ao carregar vídeo", color = Color.White)
                        }
                    } else {
                        val bitmap = remember(message.mediaUrl) {
                            try {
                                val data = message.mediaUrl ?: ""
                                when {
                                    data.startsWith("/") || data.startsWith("file:") -> {
                                        BitmapFactory.decodeFile(data)
                                    }
                                    data.length > 200 && (data.startsWith("/") || data.startsWith("iVBO") || data.startsWith("/9j/")) -> {
                                        val cleanBase64 = data.replace("\n", "").replace("\r", "")
                                        val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
                                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                    }
                                    else -> null
                                }
                            } catch (e: Exception) {
                                null
                            }
                        }
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Text("Erro ao carregar imagem", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
