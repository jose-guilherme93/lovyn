package com.example.lovyn.util

import android.content.Context
import android.content.SharedPreferences
import com.example.lovyn.data.local.entity.SettingsEntity
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DebugModeProviderTest {
    private lateinit var context: Context
    private lateinit var prefs: SharedPreferences
    private lateinit var editor: SharedPreferences.Editor

    @Before
    fun setup() {
        mockkStatic(android.util.Log::class)
        every { android.util.Log.e(any(), any()) } returns 0
        every { android.util.Log.e(any(), any(), any()) } returns 0

        editor = mockk(relaxed = true)
        prefs = mockk(relaxed = true)
        context = mockk(relaxed = true)

        every { context.applicationContext } returns context
        every { context.getSharedPreferences("lovyn_debug_prefs", Context.MODE_PRIVATE) } returns prefs
        every { prefs.edit() } returns editor
        every { editor.putBoolean(any(), any()) } returns editor
        every { editor.putString(any(), any()) } returns editor
        every { editor.remove(any()) } returns editor
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `isDebugMode returns false by default`() {
        every { prefs.getBoolean("is_debug_mode", false) } returns false
        assertFalse(DebugModeProvider.isDebugMode(context))
    }

    @Test
    fun `isDebugMode returns true after setDebugMode true`() {
        every { prefs.getBoolean("is_debug_mode", false) } returns true
        assertTrue(DebugModeProvider.isDebugMode(context))
    }

    @Test
    fun `setDebugMode stores value`() {
        DebugModeProvider.setDebugMode(context, true)
        verify { editor.putBoolean("is_debug_mode", true) }
        verify { editor.apply() }
    }

    @Test
    fun `setDebugMode false stores false`() {
        DebugModeProvider.setDebugMode(context, false)
        verify { editor.putBoolean("is_debug_mode", false) }
        verify { editor.apply() }
    }

    @Test
    fun `saveOriginalSettings stores settings as json`() {
        val settings = SettingsEntity(partnerName = "Test", partnerUuid = "uuid-123")
        DebugModeProvider.saveOriginalSettings(context, settings)
        verify { editor.putString("original_settings_json", any()) }
        verify { editor.apply() }
    }

    @Test
    fun `getOriginalSettings returns null when no saved settings`() {
        every { prefs.getString("original_settings_json", null) } returns null
        val result = DebugModeProvider.getOriginalSettings(context)
        assertNull(result)
    }

    @Test
    fun `getOriginalSettings returns settings when saved`() {
        val settings = SettingsEntity(partnerName = "Test", partnerUuid = "uuid-123")
        val json = kotlinx.serialization.json.Json.encodeToString(settings)
        every { prefs.getString("original_settings_json", null) } returns json
        val result = DebugModeProvider.getOriginalSettings(context)
        assertNotNull(result)
        assertTrue(result!!.partnerName == "Test")
        assertTrue(result.partnerUuid == "uuid-123")
    }

    @Test
    fun `clearOriginalSettings removes key`() {
        DebugModeProvider.clearOriginalSettings(context)
        verify { editor.remove("original_settings_json") }
        verify { editor.apply() }
    }
}
