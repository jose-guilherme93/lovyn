package com.example.lovyn.ui.screens

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import com.example.lovyn.data.model.CallState
import com.example.lovyn.sync.CallService
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class CallViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var mockApp: Application
    private lateinit var mockCallService: CallService
    private lateinit var viewModel: CallViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)

        mockkStatic(android.util.Log::class)
        every { android.util.Log.e(any(), any()) } returns 0
        every { android.util.Log.e(any(), any(), any()) } returns 0
        every { android.util.Log.d(any(), any()) } returns 0

        mockCallService = mockk(relaxed = true)
        every { mockCallService.callState } returns MutableStateFlow(CallState.IDLE)
        every { mockCallService.isMuted } returns MutableStateFlow(false)
        every { mockCallService.isSpeakerOn } returns MutableStateFlow(false)
        every { mockCallService.isRecording } returns MutableStateFlow(false)

        val connectionSlot = slot<ServiceConnection>()
        mockApp = mockk(relaxed = true)
        every {
            mockApp.bindService(any<Intent>(), capture(connectionSlot), any<Int>())
        } answers {
            val binder = mockk<CallService.CallBinder>(relaxed = true)
            every { binder.getService() } returns mockCallService
            connectionSlot.captured.onServiceConnected(mockk(), binder)
            true
        }

        viewModel = CallViewModel(mockApp)
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    @Test
    fun `uiState starts with IDLE and defaults`() {
        assertEquals(CallState.IDLE, viewModel.uiState.value.callState)
        assertFalse(viewModel.uiState.value.isMuted)
        assertFalse(viewModel.uiState.value.isSpeakerOn)
        assertFalse(viewModel.uiState.value.isRecording)
        assertEquals("", viewModel.uiState.value.partnerName)
    }

    @Test
    fun `toggleMute flips isMuted and calls service`() {
        viewModel.toggleMute()
        assertTrue(viewModel.uiState.value.isMuted)
        verify { mockCallService.setMuted(true) }

        viewModel.toggleMute()
        assertFalse(viewModel.uiState.value.isMuted)
        verify { mockCallService.setMuted(false) }
    }

    @Test
    fun `toggleSpeaker flips isSpeakerOn and calls service`() {
        viewModel.toggleSpeaker()
        assertTrue(viewModel.uiState.value.isSpeakerOn)
        verify { mockCallService.setSpeakerOn(true) }

        viewModel.toggleSpeaker()
        assertFalse(viewModel.uiState.value.isSpeakerOn)
        verify { mockCallService.setSpeakerOn(false) }
    }

    @Test
    fun `isCallActive returns false for default IDLE state`() {
        assertFalse(viewModel.isCallActive())
    }

    @Test
    fun `showIncomingScreen returns false for default IDLE state`() {
        assertFalse(viewModel.showIncomingScreen())
    }

    @Test
    fun `showOutgoingScreen returns false for default IDLE state`() {
        assertFalse(viewModel.showOutgoingScreen())
    }

    @Test
    fun `showActiveCallScreen returns false for default IDLE state`() {
        assertFalse(viewModel.showActiveCallScreen())
    }

    @Test
    fun `acceptCall delegates to service`() {
        viewModel.acceptCall()
        verify { mockCallService.acceptCall() }
    }

    @Test
    fun `rejectCall delegates to service`() {
        viewModel.rejectCall()
        verify { mockCallService.terminateCall("Rejected by user") }
    }

    @Test
    fun `endCall delegates to service`() {
        viewModel.endCall()
        verify { mockCallService.terminateCall() }
    }

    @Test
    fun `initiateCall delegates to service`() = runTest(testDispatcher) {
        viewModel.initiateCall("partner-uuid", "Partner Name")
        testDispatcher.scheduler.advanceUntilIdle()
        coVerify { mockCallService.startOutgoingCall("partner-uuid", "Partner Name") }
    }
}
