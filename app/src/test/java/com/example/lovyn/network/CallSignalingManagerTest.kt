package com.example.lovyn.network

import android.content.Context
import com.example.lovyn.data.model.CallAnswer
import com.example.lovyn.data.model.CallHangup
import com.example.lovyn.data.model.CallOffer
import com.example.lovyn.data.model.IceCandidateMessage
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.data.repository.SettingsRepository
import com.example.lovyn.data.local.entity.SettingsEntity
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

class CallSignalingManagerTest {
    private lateinit var context: Context
    private lateinit var settingsRepo: SettingsRepository
    private lateinit var manager: CallSignalingManager
    private val settings = SettingsEntity(
        partnerAddress = "100.64.0.1",
        pairingToken = "test-token-123"
    )

    @Before
    fun setup() {
        mockkStatic(android.util.Log::class)
        every { android.util.Log.e(any(), any()) } returns 0
        every { android.util.Log.e(any(), any(), any()) } returns 0

        context = mockk(relaxed = true)
        settingsRepo = mockk(relaxed = true)

        mockkObject(RepositoryProvider)
        every { RepositoryProvider.getSettingsRepository(any()) } returns settingsRepo
        coEvery { settingsRepo.getSettingsSync() } returns settings

        manager = CallSignalingManager(context)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `sendOffer returns false when no partner address`() = runTest {
        coEvery { settingsRepo.getSettingsSync() } returns SettingsEntity()
        val result = manager.sendOffer(CallOffer("sdp123"))
        assertFalse(result)
    }

    @Test
    fun `sendOffer returns false when no pairing token`() = runTest {
        coEvery { settingsRepo.getSettingsSync() } returns SettingsEntity(partnerAddress = "100.64.0.1")
        val result = manager.sendOffer(CallOffer("sdp123"))
        assertFalse(result)
    }

    @Test
    fun `sendAnswer returns false when no partner address`() = runTest {
        coEvery { settingsRepo.getSettingsSync() } returns SettingsEntity()
        val result = manager.sendAnswer(CallAnswer("sdp456"))
        assertFalse(result)
    }

    @Test
    fun `sendIceCandidate returns false when no partner address`() = runTest {
        coEvery { settingsRepo.getSettingsSync() } returns SettingsEntity()
        val result = manager.sendIceCandidate(IceCandidateMessage("sdp", "0", 0))
        assertFalse(result)
    }

    @Test
    fun `sendHangup returns false when no partner address`() = runTest {
        coEvery { settingsRepo.getSettingsSync() } returns SettingsEntity()
        val result = manager.sendHangup(CallHangup("call-1"))
        assertFalse(result)
    }

    @Test
    fun `sendOffer returns false when settings are null`() = runTest {
        coEvery { settingsRepo.getSettingsSync() } returns null
        val result = manager.sendOffer(CallOffer("sdp123"))
        assertFalse(result)
    }
}
