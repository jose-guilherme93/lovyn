package com.example.lovyn.sync

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class CallRecorderTest {
    private lateinit var context: Context
    private lateinit var recorder: CallRecorder
    private val musicDir = File(System.getProperty("java.io.tmpdir"), "Music")
    private val callsDir = File(musicDir, "calls")

    @Before
    fun setup() {
        mockkStatic(android.util.Log::class)
        every { android.util.Log.e(any(), any()) } returns 0
        every { android.util.Log.e(any(), any(), any()) } returns 0
        every { android.util.Log.d(any(), any()) } returns 0

        callsDir.mkdirs()

        context = mockk(relaxed = true)
        every { context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) } returns musicDir
        every { context.filesDir } returns File(System.getProperty("java.io.tmpdir"))
    }

    @After
    fun tearDown() {
        callsDir.deleteRecursively()
        musicDir.deleteRecursively()
        unmockkAll()
    }

    @Test
    fun `startRecording creates directory and returns path`() = runTest {
        mockkConstructor(MediaRecorder::class)
        every { anyConstructed<MediaRecorder>().setAudioSource(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().setOutputFormat(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().setAudioEncoder(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().setAudioSamplingRate(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().setAudioEncodingBitRate(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().setOutputFile(any<String>()) } returns Unit
        every { anyConstructed<MediaRecorder>().setOnInfoListener(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().prepare() } returns Unit
        every { anyConstructed<MediaRecorder>().start() } returns Unit
        recorder = CallRecorder(context)

        val path = recorder.startRecording("call-1")
        assertNotNull(path)
        assertTrue(path!!.contains("call_call-1_"))
    }

    @Test
    fun `startRecording returns null on MediaRecorder exception`() = runTest {
        mockkConstructor(MediaRecorder::class)
        every { anyConstructed<MediaRecorder>().setAudioSource(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().setOutputFormat(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().setAudioEncoder(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().setAudioSamplingRate(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().setAudioEncodingBitRate(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().setOutputFile(any<String>()) } returns Unit
        every { anyConstructed<MediaRecorder>().setOnInfoListener(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().prepare() } throws RuntimeException("Failed")
        recorder = CallRecorder(context)

        val path = recorder.startRecording("call-2")
        assertNull(path)
    }

    @Test
    fun `stopRecording does not throw when not recording`() {
        recorder = CallRecorder(context)
        recorder.stopRecording()
    }

    @Test
    fun `isRecordingPartial returns false by default`() {
        recorder = CallRecorder(context)
        assertFalse(recorder.isRecordingPartial())
    }

    @Test
    fun `startRecording with callId produces correct path format`() = runTest {
        mockkConstructor(MediaRecorder::class)
        every { anyConstructed<MediaRecorder>().setAudioSource(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().setOutputFormat(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().setAudioEncoder(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().setAudioSamplingRate(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().setAudioEncodingBitRate(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().setOutputFile(any<String>()) } returns Unit
        every { anyConstructed<MediaRecorder>().setOnInfoListener(any()) } returns Unit
        every { anyConstructed<MediaRecorder>().prepare() } returns Unit
        every { anyConstructed<MediaRecorder>().start() } returns Unit
        recorder = CallRecorder(context)

        val path = recorder.startRecording("test-call")
        assertNotNull(path)
        assertTrue(path!!.contains("call_test-call_"))
    }
}
