package com.example.lovyn.util

import android.content.Context
import com.example.lovyn.data.local.entity.SettingsEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.Serializable

object DebugModeProvider {
    private const val PREFS_NAME = "lovyn_debug_prefs"
    private const val KEY_DEBUG_MODE = "is_debug_mode"
    private const val KEY_ORIGINAL_SETTINGS = "original_settings_json"

    fun isDebugMode(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_DEBUG_MODE, false)
    }

    fun setDebugMode(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_DEBUG_MODE, enabled).apply()
    }

    fun saveOriginalSettings(context: Context, settings: SettingsEntity) {
        val json = Json.encodeToString(settings)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_ORIGINAL_SETTINGS, json).apply()
    }

    fun getOriginalSettings(context: Context): SettingsEntity? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_ORIGINAL_SETTINGS, null) ?: return null
        return try {
            Json.decodeFromString<SettingsEntity>(json)
        } catch (e: Exception) {
            null
        }
    }

    fun clearOriginalSettings(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_ORIGINAL_SETTINGS).apply()
    }
}
