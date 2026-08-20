package com.example.lovyn.sync

import android.content.Context
import com.example.lovyn.data.model.CallAnswer
import com.example.lovyn.data.model.CallHangup
import com.example.lovyn.data.model.CallOffer
import com.example.lovyn.data.model.IceCandidateMessage
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DebugSignalingManagerTest {
    private lateinit var context: Context
    private lateinit var manager: DebugSignalingManager

    @Before
    fun setup() {
        mockkStatic(android.util.Log::class)
        every { android.util.Log.e(any(), any()) } returns 0
        every { android.util.Log.e(any(), any(), any()) } returns 0

        context = mockk(relaxed = true)
        manager = DebugSignalingManager(context)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `sendOffer returns true`() = runTest {
        val result = manager.sendOffer(CallOffer("sdp123"))
        assertTrue(result)
    }

    @Test
    fun `sendAnswer returns true`() = runTest {
        val result = manager.sendAnswer(CallAnswer("sdp456"))
        assertTrue(result)
    }

    @Test
    fun `sendIceCandidate returns true`() = runTest {
        val result = manager.sendIceCandidate(IceCandidateMessage("sdp", "0", 0))
        assertTrue(result)
    }

    @Test
    fun `sendHangup returns true`() = runTest {
        val result = manager.sendHangup(CallHangup("call-1"))
        assertTrue(result)
    }
}
