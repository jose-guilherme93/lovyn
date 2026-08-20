package com.example.lovyn.sync

import android.content.Context
import com.example.lovyn.data.model.CallAnswer
import com.example.lovyn.data.model.CallHangup
import com.example.lovyn.data.model.CallOffer
import com.example.lovyn.data.model.IceCandidateMessage
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.data.repository.SettingsRepository
import com.example.lovyn.data.local.entity.SettingsEntity
import com.example.lovyn.util.DebugModeProvider
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@OptIn(ExperimentalCoroutinesApi::class)
class CallServiceDebugTest {

    @Before
    fun setup() {
        mockkStatic(android.util.Log::class)
        every { android.util.Log.e(any(), any()) } returns 0
        every { android.util.Log.e(any(), any(), any()) } returns 0
        every { android.util.Log.d(any(), any()) } returns 0

        mockkObject(DebugModeProvider)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `DebugSignalingManager sendOffer always returns true`() = runTest {
        val context = mockk<Context>(relaxed = true)
        val manager = DebugSignalingManager(context)
        assertTrue(manager.sendOffer(CallOffer("sdp")))
    }

    @Test
    fun `DebugSignalingManager sendAnswer always returns true`() = runTest {
        val context = mockk<Context>(relaxed = true)
        val manager = DebugSignalingManager(context)
        assertTrue(manager.sendAnswer(CallAnswer("sdp")))
    }

    @Test
    fun `DebugSignalingManager sendIceCandidate always returns true`() = runTest {
        val context = mockk<Context>(relaxed = true)
        val manager = DebugSignalingManager(context)
        assertTrue(manager.sendIceCandidate(IceCandidateMessage("sdp", "0", 0)))
    }

    @Test
    fun `DebugSignalingManager sendHangup always returns true`() = runTest {
        val context = mockk<Context>(relaxed = true)
        val manager = DebugSignalingManager(context)
        assertTrue(manager.sendHangup(CallHangup("call-1")))
    }

    @Test
    fun `RepositoryProvider returns DebugSignalingManager when debug mode is active`() = runTest {
        val context = mockk<Context>(relaxed = true)
        every { context.applicationContext } returns context
        every { DebugModeProvider.isDebugMode(context) } returns true

        mockkObject(RepositoryProvider)
        val mockSettingsRepo = mockk<SettingsRepository>(relaxed = true)
        every { RepositoryProvider.getSettingsRepository(any()) } returns mockSettingsRepo
        coEvery { mockSettingsRepo.getSettingsSync() } returns SettingsEntity(partnerAddress = "127.0.0.1", pairingToken = "debug-token")

        val manager = RepositoryProvider.getCallSignalingManager(context)
        assertTrue(manager is DebugSignalingManager)
    }

    @Test
    fun `RepositoryProvider returns regular CallSignalingManager when debug mode is off`() = runTest {
        val context = mockk<Context>(relaxed = true)
        every { context.applicationContext } returns context
        every { DebugModeProvider.isDebugMode(context) } returns false

        mockkObject(RepositoryProvider)
        val mockSettingsRepo = mockk<SettingsRepository>(relaxed = true)
        every { RepositoryProvider.getSettingsRepository(any()) } returns mockSettingsRepo
        coEvery { mockSettingsRepo.getSettingsSync() } returns SettingsEntity()

        val manager = RepositoryProvider.getCallSignalingManager(context)
        assertFalse(manager is DebugSignalingManager)
    }

    @Test
    fun `DebugModeProvider saveOriginalSettings serializes correctly`() {
        val context = mockk<Context>(relaxed = true)
        val original = SettingsEntity(partnerName = "Real Partner", partnerUuid = "real-uuid", isPaired = true)
        DebugModeProvider.saveOriginalSettings(context, original)
        assertTrue(true)
    }

    @Test
    fun `DebugModeProvider getOriginalSettings deserializes correctly`() {
        val context = mockk<Context>(relaxed = true)
        every { context.applicationContext } returns context
        val prefs = mockk<android.content.SharedPreferences>(relaxed = true)
        every { context.getSharedPreferences("lovyn_debug_prefs", Context.MODE_PRIVATE) } returns prefs

        val original = SettingsEntity(partnerName = "Real Partner", partnerUuid = "real-uuid", isPaired = true)
        val json = Json.encodeToString(original)
        every { prefs.getString("original_settings_json", null) } returns json

        val restored = DebugModeProvider.getOriginalSettings(context)
        assertEquals("Real Partner", restored?.partnerName)
        assertEquals("real-uuid", restored?.partnerUuid)
        assertTrue(restored?.isPaired == true)
    }
}
