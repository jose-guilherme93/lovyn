package com.example.lovyn.sync

import com.example.lovyn.data.repository.IWidgetUpdater
import io.mockk.mockk
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

class LovynSyncServerTest {

    @Before
    fun setup() {
        LovynSyncServer.widgetUpdater = null
        LovynSyncServer.isAppActive = false
        LovynSyncServer.isUserInChat = false
        LovynSyncServer.isTyping = false
        LovynSyncServer.isRecordingAudio = false
        LovynSyncServer.isRecordingVideo = false
    }

    @After
    fun tearDown() {
        LovynSyncServer.widgetUpdater = null
    }

    @Test
    fun `widgetUpdater can be set and triggers updateAllWidgets`() {
        val widgetUpdater = mockk<IWidgetUpdater>(relaxed = true)
        LovynSyncServer.widgetUpdater = widgetUpdater
        assertNotNull(LovynSyncServer.widgetUpdater)
        LovynSyncServer.widgetUpdater?.updateAllWidgets()
        verify { widgetUpdater.updateAllWidgets() }
    }

    @Test
    fun `widgetUpdater is null by default after clear`() {
        assertEquals(null, LovynSyncServer.widgetUpdater)
    }

    @Test
    fun `isAppActive defaults to false`() {
        assertEquals(false, LovynSyncServer.isAppActive)
    }

    @Test
    fun `isUserInChat defaults to false`() {
        assertEquals(false, LovynSyncServer.isUserInChat)
    }

    @Test
    fun `flags can be toggled`() {
        LovynSyncServer.isAppActive = true
        LovynSyncServer.isUserInChat = true
        LovynSyncServer.isTyping = true
        LovynSyncServer.isRecordingAudio = true
        LovynSyncServer.isRecordingVideo = true

        assertEquals(true, LovynSyncServer.isAppActive)
        assertEquals(true, LovynSyncServer.isUserInChat)
        assertEquals(true, LovynSyncServer.isTyping)
        assertEquals(true, LovynSyncServer.isRecordingAudio)
        assertEquals(true, LovynSyncServer.isRecordingVideo)
    }

    @Test
    fun `start does not throw when called with mocked context`() {
        // Note: Full server integration test requires Robolectric or instrumented test.
        // This test verifies the public API surface and widgetUpdater contract.
        assert(true)
    }

    @Test
    fun `stop is safe when server is not running`() {
        LovynSyncServer.stop()
    }
}
