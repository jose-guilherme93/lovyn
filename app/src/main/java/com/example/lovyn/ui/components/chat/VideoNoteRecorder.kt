package com.example.lovyn.ui.components.chat

import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.camera.view.video.AudioConfig
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.camera.view.CameraController
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import android.view.MotionEvent
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.media3.common.util.UnstableApi
import androidx.compose.ui.ExperimentalComposeUiApi
import com.example.lovyn.ui.components.VideoPlayer
import java.io.File
import java.util.Locale

@UnstableApi
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun VideoNoteRecorderOverlay(
    isPreviewMode: Boolean,
    isLocked: Boolean,
    duration: Long,
    previewUri: Uri?,
    onClose: () -> Unit,
    onRecordComplete: (Uri) -> Unit,
    onLock: () -> Unit,
    onSend: () -> Unit,
    onUpdateDuration: (Long) -> Unit,
    isCanceled: Boolean = false,
    isRecording: Boolean = false,
    onStartRecording: () -> Unit = {},
    onStopRecording: () -> Unit = {},
    onCancel: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.7f))
            .clickable { /* Block clicks */ }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(280.dp)
                    .clip(CircleShape)
                    .background(Color.DarkGray)
            ) {
                if (isPreviewMode && previewUri != null) {
                    VideoPlayer(
                        uri = previewUri,
                        modifier = Modifier.fillMaxSize(),
                        resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                        loop = true
                    )
                } else {
                    VideoNoteRecorderWithHoldToRecord(
                        onRecordComplete = { if (!isCanceled) onRecordComplete(it) },
                        onUpdateDuration = onUpdateDuration,
                        onStopRequest = {},
                        isActive = true,
                        onStart = onStartRecording,
                        onStop = onStopRecording,
                        onCancel = onCancel
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            val min = (duration / 1000) / 60
            val sec = (duration / 1000) % 60
            Text(
                text = String.format(Locale.getDefault(), "%02d:%02d", min, sec),
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )

            // Visual indicator for hold-to-record
            if (!isPreviewMode && !isRecording) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Segure para gravar vídeo",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.7f)
                )
            } else if (!isPreviewMode && isRecording) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Solte para enviar",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Red
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(64.dp)
                        .background(Color.Gray.copy(alpha = 0.3f), CircleShape)
                ) {
                    Icon(Icons.Default.Delete, null, tint = Color.White, modifier = Modifier.size(32.dp))
                }

                if (!isLocked && !isPreviewMode) {
                    IconButton(onClick = onLock) {
                        Icon(
                            Icons.Default.LockOpen,
                            null,
                            tint = Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onSend,
                    modifier = Modifier
                        .size(80.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                ) {
                    Icon(
                        if (isPreviewMode) Icons.AutoMirrored.Filled.Send else Icons.Default.Stop,
                        null,
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun VideoNoteCameraPreview(
    onRecordComplete: (Uri) -> Unit,
    onUpdateDuration: (Long) -> Unit,
    onStopRequest: () -> Unit,
    isRecording: Boolean,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit
) {
    val context = LocalContext.current
    val cameraController = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.VIDEO_CAPTURE)
            cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
        }
    }

    var recording: androidx.camera.video.Recording? by remember { mutableStateOf(null) }
    var outputFile by remember { mutableStateOf<File?>(null) }
    var startTime by remember { mutableStateOf<Long>(0) }
    val scope = rememberCoroutineScope()

    // Start recording when isRecording becomes true
    LaunchedEffect(isRecording) {
        if (isRecording) {
            outputFile = File(context.cacheDir, "video_note_${System.currentTimeMillis()}.mp4")
            val outputOptions = FileOutputOptions.Builder(outputFile!!).build()
            startTime = System.currentTimeMillis()
            
            recording = cameraController.startRecording(
                outputOptions,
                AudioConfig.AUDIO_DISABLED,
                ContextCompat.getMainExecutor(context)
            ) { event: VideoRecordEvent ->
                when (event) {
                    is VideoRecordEvent.Start -> {
                        onStartRecording()
                    }
                    is VideoRecordEvent.Finalize -> {
                        if (!event.hasError()) {
                            onRecordComplete(event.outputResults.outputUri)
                        } else {
                            onRecordComplete(Uri.EMPTY)
                        }
                        onStopRecording()
                    }
                    is VideoRecordEvent.Status -> {
                        onUpdateDuration(event.recordingStats.recordedDurationNanos / 1_000_000)
                    }
                }
            }
        } else {
            recording?.stop()
            recording = null
            onStopRecording()
        }
    }

    AndroidView(
        factory = { ctx ->
            PreviewView(ctx).apply {
                controller = cameraController
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

// Hold-to-record wrapper that manages the recording state based on touch
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun VideoNoteRecorderWithHoldToRecord(
    onRecordComplete: (Uri) -> Unit,
    onUpdateDuration: (Long) -> Unit,
    onStopRequest: () -> Unit,
    isActive: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onCancel: () -> Unit
) {
    var isRecording by remember { mutableStateOf(false) }
    var isDraggingOut by remember { mutableStateOf(false) }
    var startY by remember { mutableFloatStateOf(0f) }
    val cancelThreshold = 100f // pixels to drag down to cancel

    val context = LocalContext.current
    val cameraController = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.VIDEO_CAPTURE)
            cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
        }
    }

    var recording: androidx.camera.video.Recording? by remember { mutableStateOf(null) }
    var outputFile by remember { mutableStateOf<File?>(null) }
    var startTime by remember { mutableStateOf<Long>(0) }
    val scope = rememberCoroutineScope()

    // Handle recording lifecycle
    LaunchedEffect(isRecording) {
        if (isRecording) {
            outputFile = File(context.cacheDir, "video_note_${System.currentTimeMillis()}.mp4")
            val outputOptions = FileOutputOptions.Builder(outputFile!!).build()
            startTime = System.currentTimeMillis()
            
            recording = cameraController.startRecording(
                outputOptions,
                AudioConfig.AUDIO_DISABLED,
                ContextCompat.getMainExecutor(context)
            ) { event: VideoRecordEvent ->
                when (event) {
                    is VideoRecordEvent.Start -> {
                        onStart()
                    }
                    is VideoRecordEvent.Finalize -> {
                        if (!event.hasError()) {
                            onRecordComplete(event.outputResults.outputUri)
                        } else {
                            onRecordComplete(Uri.EMPTY)
                        }
                        onStop()
                    }
                    is VideoRecordEvent.Status -> {
                        onUpdateDuration(event.recordingStats.recordedDurationNanos / 1_000_000)
                    }
                }
            }
        } else {
            recording?.stop()
            recording = null
            onStop()
        }
    }

    // Touch handling for hold-to-record
    AndroidView(
        factory = { ctx ->
            PreviewView(ctx).apply {
                controller = cameraController
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .pointerInteropFilter { event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        if (!isRecording && isActive) {
                            isRecording = true
                            startY = event.rawY
                            isDraggingOut = false
                        }
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (isRecording) {
                            val deltaY = event.rawY - startY
                            if (deltaY > cancelThreshold) {
                                isDraggingOut = true
                            } else {
                                isDraggingOut = false
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (isRecording) {
                            if (isDraggingOut) {
                                onCancel()
                            } else {
                                onStop()
                            }
                            isRecording = false
                            isDraggingOut = false
                        }
                        true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        if (isRecording) {
                            onCancel()
                            isRecording = false
                        }
                        true
                    }
                    else -> false
                }
            }
    )
}
