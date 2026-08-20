package com.example.lovyn.sync

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import android.os.StatFs
import java.io.File

class CallRecorder(private val context: Context) {
    private var mediaRecorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var isPartial: Boolean = false

    fun startRecording(callId: String): String? {
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "calls")
        if (!dir.exists()) dir.mkdirs()
        
        if (!hasAvailableSpace(dir, 50 * 1024 * 1024L)) {
            return null
        }
        
        recordingFile = File(dir, "call_${callId}_${System.currentTimeMillis()}.aac")
        
        try {
            mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                MediaRecorder()
            }.apply {
                setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64000)
                setAudioSamplingRate(44100)
                setOutputFile(recordingFile?.absolutePath)
                setOnInfoListener { _, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED ||
                        what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                        isPartial = true
                        stopRecording()
                    }
                }
                prepare()
                start()
            }
            return recordingFile?.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            recordingFile?.let { file ->
                if (file.exists() && file.length() > 0) {
                    isPartial = true
                }
            }
            return null
        }
    }

    fun stopRecording(): String? {
        try {
            mediaRecorder?.apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    stop()
                } else {
                    @Suppress("DEPRECATION")
                    stop()
                }
                reset()
                release()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            isPartial = true
        } finally {
            mediaRecorder = null
        }
        return recordingFile?.absolutePath?.takeIf { isPartial }?.let { "$it.partial" }
    }

    fun isRecordingPartial(): Boolean = isPartial

    private fun hasAvailableSpace(dir: File, minBytes: Long): Boolean {
        try {
            val stat = StatFs(dir.path)
            val availableBytes = stat.availableBlocksLong * stat.blockSizeLong
            return availableBytes >= minBytes
        } catch (e: Exception) {
            return true
        }
    }
}
