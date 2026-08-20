package com.example.lovyn.util

import android.content.Context
import android.content.SharedPreferences

object FastCache {
    private const val PREFS_NAME = "lovyn_fast_cache"
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    fun getString(key: String, defaultValue: String = ""): String {
        return prefs?.getString(key, defaultValue) ?: defaultValue
    }

    fun setString(key: String, value: String?) {
        prefs?.edit()?.putString(key, value)?.apply()
    }

    fun getInt(key: String, defaultValue: Int = 0): Int {
        return prefs?.getInt(key, defaultValue) ?: defaultValue
    }

    fun setInt(key: String, value: Int) {
        prefs?.edit()?.putInt(key, value)?.apply()
    }

    fun getLong(key: String, defaultValue: Long = 0L): Long {
        return prefs?.getLong(key, defaultValue) ?: defaultValue
    }

    fun setLong(key: String, value: Long) {
        prefs?.edit()?.putLong(key, value)?.apply()
    }

    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean {
        return prefs?.getBoolean(key, defaultValue) ?: defaultValue
    }

    fun setBoolean(key: String, value: Boolean) {
        prefs?.edit()?.putBoolean(key, value)?.apply()
    }

    // Keys
    const val KEY_MY_NAME = "my_name"
    const val KEY_MY_SURNAME = "my_surname"
    const val KEY_MY_EMAIL = "my_email"
    const val KEY_MY_BIRTH_DATE = "my_birth_date"
    const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
    const val KEY_PARTNER_NAME = "partner_name"
    const val KEY_MY_PHOTO = "my_photo"
    const val KEY_PARTNER_PHOTO = "partner_photo"
    const val KEY_MY_PHRASE = "my_phrase"
    const val KEY_PARTNER_PHRASE = "partner_phrase"
    const val KEY_MY_MOOD = "my_mood"
    const val KEY_PARTNER_MOOD = "partner_mood"
    const val KEY_WALLPAPER = "wallpaper_" // Prefixo para chatId
    const val KEY_BUBBLE_COLOR = "bubble_color_"
    const val KEY_PARTNER_BUBBLE_COLOR = "partner_bubble_color_"
    const val KEY_ANNIVERSARY_DATE = "anniversary_date"
    const val KEY_MEETING_DATE = "meeting_date"
    const val KEY_PAIRING_CODE = "pairing_code"
    const val KEY_BSKY_HANDLE = "bsky_handle"
    const val KEY_BSKY_PASS = "bsky_pass"
    const val KEY_PARTNER_BSKY = "partner_bsky"
    const val KEY_PARTNER_IP_INPUT = "partner_ip_input"
    const val KEY_PAIRING_CODE_INPUT = "pairing_code_input"
    const val KEY_TAILSCALE_AUTH_KEY = "tailscale_auth_key"
}
