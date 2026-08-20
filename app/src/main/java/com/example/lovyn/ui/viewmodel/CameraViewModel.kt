package com.example.lovyn.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.video.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executor

class CameraViewModel : ViewModel() {
    private val _isRecording = MutableStateFlow(false)
    val isRecording = _isRecording.asStateFlow()

    private val _cameraSelector = MutableStateFlow(CameraSelector.DEFAULT_BACK_CAMERA)
    val cameraSelector = _cameraSelector.asStateFlow()

    private val _flashMode = MutableStateFlow(ImageCapture.FLASH_MODE_OFF)
    val flashMode = _flashMode.asStateFlow()

    private var recording: Recording? = null

    fun toggleCamera() {
        _cameraSelector.value = if (_cameraSelector.value == CameraSelector.DEFAULT_BACK_CAMERA) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
    }

    fun toggleFlash() {
        _flashMode.value = when (_flashMode.value) {
            ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
            ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
            else -> ImageCapture.FLASH_MODE_OFF
        }
    }

    fun takePhoto(
        context: Context,
        imageCapture: ImageCapture,
        onImageCaptured: (Uri) -> Unit,
        onError: (ImageCaptureException) -> Unit
    ) {
        val file = createFile(context, "jpg")
        
        // Fix rotation: Get display rotation and set it to imageCapture
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            context.display?.rotation?.let { rotation ->
                imageCapture.targetRotation = rotation
            }
        }

        val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()

        imageCapture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val savedUri = outputFileResults.savedUri ?: Uri.fromFile(file)
                    onImageCaptured(savedUri)
                }

                override fun onError(exception: ImageCaptureException) {
                    onError(exception)
                }
            }
        )
    }

    fun captureVideo(
        context: Context,
        videoCapture: VideoCapture<Recorder>,
        onVideoCaptured: (Uri) -> Unit,
        onError: (String) -> Unit
    ) {
        val currentRecording = recording
        if (currentRecording != null) {
            currentRecording.stop()
            recording = null
            _isRecording.value = false
            return
        }

        val file = createFile(context, "mp4")
        val outputOptions = FileOutputOptions.Builder(file).build()

        recording = videoCapture.output
            .prepareRecording(context, outputOptions)
            .apply { if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) withAudioEnabled() }
            .start(ContextCompat.getMainExecutor(context)) { event ->
                when (event) {
                    is VideoRecordEvent.Start -> {
                        _isRecording.value = true
                        com.example.lovyn.sync.LovynSyncServer.isRecordingVideo = true
                    }
                    is VideoRecordEvent.Finalize -> {
                        _isRecording.value = false
                        com.example.lovyn.sync.LovynSyncServer.isRecordingVideo = false
                        if (!event.hasError()) {
                            val savedUri = event.outputResults.outputUri
                            onVideoCaptured(if (savedUri == Uri.EMPTY) Uri.fromFile(file) else savedUri)
                        } else {
                            recording?.close()
                            recording = null
                            onError("Video capture failed: ${event.error}")
                        }
                    }
                }
            }
    }

    private fun createFile(context: Context, extension: String): File {
        val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
        val fileName = "LOVYN_${sdf.format(Date())}.$extension"
        val storageDir = context.getExternalFilesDir(null) ?: context.filesDir
        if (!storageDir.exists()) storageDir.mkdirs()
        return File(storageDir, fileName)
    }

    override fun onCleared() {
        super.onCleared()
        recording?.stop()
        recording?.close()
        recording = null
    }
}
