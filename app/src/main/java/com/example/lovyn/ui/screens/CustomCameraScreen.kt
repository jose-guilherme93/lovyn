package com.example.lovyn.ui.screens

import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lovyn.ui.viewmodel.CameraViewModel
import java.util.concurrent.Executor

@Composable
fun CustomCameraScreen(
    onMediaCaptured: (Uri, Boolean) -> Unit,
    onBack: () -> Unit,
    viewModel: CameraViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraSelector by viewModel.cameraSelector.collectAsState()
    val flashMode by viewModel.flashMode.collectAsState()
    val isRecording by viewModel.isRecording.collectAsState()

    val previewView = remember { PreviewView(context) }
    val imageCapture = remember { 
        ImageCapture.Builder()
            .setFlashMode(flashMode)
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build() 
    }
    val recorder = remember { 
        Recorder.Builder()
            .setQualitySelector(QualitySelector.from(Quality.SD, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)))
            .build() 
    }
    val videoCapture = remember { VideoCapture.withOutput(recorder) }
    val preview = remember { Preview.Builder().build() }

    var captureMode by remember { mutableStateOf(CameraMode.PHOTO) }
    var isCapturing by remember { mutableStateOf(false) }

    LaunchedEffect(flashMode) {
        imageCapture.flashMode = flashMode
    }

    LaunchedEffect(cameraSelector, captureMode) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            
            try {
                cameraProvider.unbindAll()
                
                val useCases = mutableListOf<androidx.camera.core.UseCase>(preview)
                if (captureMode == CameraMode.PHOTO) {
                    useCases.add(imageCapture)
                } else {
                    useCases.add(videoCapture)
                }

                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    *useCases.toTypedArray()
                )
                preview.setSurfaceProvider(previewView.surfaceProvider)
            } catch (e: Exception) {
                android.util.Log.e("CustomCamera", "Binding failed", e)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        // Close Button (Floating)
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .statusBarsPadding()
                .padding(16.dp)
                .align(Alignment.TopStart)
                .background(Color.Black.copy(alpha = 0.4f), CircleShape)
        ) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
        }

        // Flash Control
        IconButton(
            onClick = { viewModel.toggleFlash() },
            modifier = Modifier
                .statusBarsPadding()
                .padding(16.dp)
                .align(Alignment.TopEnd)
                .background(Color.Black.copy(alpha = 0.4f), CircleShape)
        ) {
            Icon(
                imageVector = when (flashMode) {
                    ImageCapture.FLASH_MODE_ON -> Icons.Default.FlashOn
                    ImageCapture.FLASH_MODE_AUTO -> Icons.Default.FlashAuto
                    else -> Icons.Default.FlashOff
                },
                contentDescription = "Flash",
                tint = Color.White
            )
        }

        // Bottom Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding() // CRÍTICO: Sobe acima dos botões do Android 15
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Mode Selector
            Row(
                modifier = Modifier.padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Text(
                    "VÍDEO",
                    color = if (captureMode == CameraMode.VIDEO) Color.Yellow else Color.White,
                    modifier = Modifier.clickable { 
                        if (!isRecording) {
                            captureMode = CameraMode.VIDEO 
                            isCapturing = false
                        }
                    }
                )
                Text(
                    "FOTO",
                    color = if (captureMode == CameraMode.PHOTO) Color.Yellow else Color.White,
                    modifier = Modifier.clickable { 
                        if (!isRecording) {
                            captureMode = CameraMode.PHOTO 
                            isCapturing = false
                        }
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Gallery Shortcut (Placeholder)
                IconButton(onClick = { /* TODO: Open Gallery */ }) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery", tint = Color.White)
                }

                // Shutter Button
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .border(4.dp, Color.White, CircleShape)
                        .padding(8.dp)
                        .background(if (isRecording || isCapturing) Color.Red else Color.White, CircleShape)
                        .clickable(enabled = !isCapturing || isRecording) {
                            if (captureMode == CameraMode.PHOTO) {
                                isCapturing = true
                                viewModel.takePhoto(
                                    context,
                                    imageCapture,
                                    onImageCaptured = { 
                                        isCapturing = false
                                        onMediaCaptured(it, true)
                                    },
                                    onError = { 
                                        isCapturing = false
                                        android.util.Log.e("CustomCamera", "Photo capture failed", it) 
                                    }
                                )
                            } else {
                                viewModel.captureVideo(
                                    context,
                                    videoCapture,
                                    onVideoCaptured = { onMediaCaptured(it, false) },
                                    onError = { android.util.Log.e("CustomCamera", "Video capture failed: $it") }
                                )
                            }
                        }
                )

                // Flip Camera
                IconButton(onClick = { viewModel.toggleCamera() }) {
                    Icon(Icons.Default.FlipCameraAndroid, contentDescription = "Flip", tint = Color.White)
                }
            }
        }
    }
}

enum class CameraMode {
    PHOTO, VIDEO
}
