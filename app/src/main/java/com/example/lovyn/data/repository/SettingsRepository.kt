package com.example.lovyn.data.repository

import android.content.Context
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.ChatSettings
import com.example.lovyn.data.local.entity.SettingsEntity
import com.example.lovyn.util.FastCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class SettingsRepository(context: Context) {
    private val db = DatabaseProvider.getDatabase(context)
    private val settingsDao = db.settingsDao()
    private val chatSettingsDao = db.chatSettingsDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        FastCache.init(context)
        observeAndCacheGlobalSettings()
    }

    private fun observeAndCacheGlobalSettings() {
        scope.launch {
            settingsDao.getSettings().collectLatest { settings ->
                settings?.let {
                    if (it.myUuid.isBlank()) {
                        settingsDao.updateSettings(it.copy(myUuid = java.util.UUID.randomUUID().toString()))
                        return@collectLatest
                    }
                    FastCache.setString(FastCache.KEY_MY_NAME, it.myName)
                    FastCache.setString(FastCache.KEY_MY_SURNAME, it.mySurname)
                    FastCache.setString(FastCache.KEY_MY_EMAIL, it.myEmail)
                    FastCache.setLong(FastCache.KEY_MY_BIRTH_DATE, it.myBirthDate)
                    FastCache.setBoolean(FastCache.KEY_ONBOARDING_COMPLETED, it.isOnboardingCompleted)
                    FastCache.setString(FastCache.KEY_PARTNER_NAME, it.partnerName)
                    FastCache.setString(FastCache.KEY_MY_PHOTO, it.myProfilePhotoPath)
                    FastCache.setString(FastCache.KEY_PARTNER_PHOTO, it.partnerProfilePhotoPath)
                    FastCache.setString(FastCache.KEY_MY_PHRASE, it.myPhrase)
                    FastCache.setString(FastCache.KEY_PARTNER_PHRASE, it.partnerPhrase)
                    FastCache.setString(FastCache.KEY_MY_MOOD, it.myMood)
                    FastCache.setString(FastCache.KEY_PARTNER_MOOD, it.partnerMood)
                    FastCache.setLong(FastCache.KEY_ANNIVERSARY_DATE, it.anniversaryDate)
                    FastCache.setLong(FastCache.KEY_MEETING_DATE, it.meetingDate)
                    FastCache.setString(FastCache.KEY_PAIRING_CODE, it.pairingCode)
                    FastCache.setString(FastCache.KEY_BSKY_HANDLE, it.blueskyHandle)
                    FastCache.setString(FastCache.KEY_BSKY_PASS, it.blueskyAppPassword)
                    FastCache.setString(FastCache.KEY_PARTNER_BSKY, it.partnerBlueskyHandle)
                    FastCache.setString(FastCache.KEY_PARTNER_IP_INPUT, it.partnerIpInput)
                    FastCache.setString(FastCache.KEY_PAIRING_CODE_INPUT, it.pairingCodeInput)
                    FastCache.setString(FastCache.KEY_TAILSCALE_AUTH_KEY, it.tailscaleAuthKey)
                }
            }
        }
    }

    fun getGlobalSettings(): StateFlow<SettingsEntity> {
        return settingsDao.getSettings()
            .map { it ?: SettingsEntity() }
            .stateIn(
                scope = scope,
                started = SharingStarted.Eagerly,
                initialValue = SettingsEntity(
                    myName = FastCache.getString(FastCache.KEY_MY_NAME),
                    mySurname = FastCache.getString(FastCache.KEY_MY_SURNAME),
                    myEmail = FastCache.getString(FastCache.KEY_MY_EMAIL),
                    myBirthDate = FastCache.getLong(FastCache.KEY_MY_BIRTH_DATE),
                    isOnboardingCompleted = FastCache.getBoolean(FastCache.KEY_ONBOARDING_COMPLETED),
                    partnerName = FastCache.getString(FastCache.KEY_PARTNER_NAME),
                    myProfilePhotoPath = FastCache.getString(FastCache.KEY_MY_PHOTO).ifBlank { null },
                    partnerProfilePhotoPath = FastCache.getString(FastCache.KEY_PARTNER_PHOTO).ifBlank { null },
                    myPhrase = FastCache.getString(FastCache.KEY_MY_PHRASE),
                    partnerPhrase = FastCache.getString(FastCache.KEY_PARTNER_PHRASE),
                    myMood = FastCache.getString(FastCache.KEY_MY_MOOD),
                    partnerMood = FastCache.getString(FastCache.KEY_PARTNER_MOOD),
                    anniversaryDate = FastCache.getLong(FastCache.KEY_ANNIVERSARY_DATE),
                    meetingDate = FastCache.getLong(FastCache.KEY_MEETING_DATE),
                    pairingCode = FastCache.getString(FastCache.KEY_PAIRING_CODE),
                    blueskyHandle = FastCache.getString(FastCache.KEY_BSKY_HANDLE),
                    blueskyAppPassword = FastCache.getString(FastCache.KEY_BSKY_PASS),
                    partnerBlueskyHandle = FastCache.getString(FastCache.KEY_PARTNER_BSKY),
                    partnerIpInput = FastCache.getString(FastCache.KEY_PARTNER_IP_INPUT),
                    pairingCodeInput = FastCache.getString(FastCache.KEY_PAIRING_CODE_INPUT),
                    tailscaleAuthKey = FastCache.getString(FastCache.KEY_TAILSCALE_AUTH_KEY)
                )
            )
    }

    suspend fun updateSettings(settings: SettingsEntity) {
        settingsDao.updateSettings(settings)
    }

    suspend fun updateLastSeen(timestamp: Long) {
        settingsDao.updateLastSeen(timestamp)
    }

    suspend fun getSettingsSync(): SettingsEntity? {
        return settingsDao.getSettingsSync()
    }

    suspend fun updateMyCert(fingerprint: String, timestamp: Long) {
        settingsDao.updateMyCert(fingerprint, timestamp)
    }

    suspend fun updatePartnerCert(fingerprint: String) {
        settingsDao.updatePartnerCert(fingerprint)
    }

    suspend fun updateVpnConnectedAt(timestamp: Long) {
        settingsDao.updateVpnConnectedAt(timestamp)
    }

    suspend fun setVpnAutoConnect(enabled: Boolean) {
        settingsDao.setVpnAutoConnect(enabled)
    }

    suspend fun markLinkUsed(timestamp: Long = System.currentTimeMillis()) {
        settingsDao.markLinkUsed(timestamp)
    }

    suspend fun resetLinkTracking() {
        settingsDao.resetLinkTracking()
    }

    suspend fun isLinkUsed(code: String): Boolean {
        val settings = settingsDao.getSettingsSync()
        return settings?.linkCode == code && settings.linkUsedAt > 0
    }

    fun getChatSettings(chatId: String): StateFlow<ChatSettings> {
        // Observe and update cache for this specific chatId
        scope.launch {
            chatSettingsDao.getChatSettings(chatId).collectLatest { settings ->
                settings?.let {
                    FastCache.setInt(FastCache.KEY_BUBBLE_COLOR + chatId, it.bubbleColor)
                    FastCache.setInt(FastCache.KEY_PARTNER_BUBBLE_COLOR + chatId, it.partnerBubbleColor)
                    FastCache.setString(FastCache.KEY_WALLPAPER + chatId, it.wallpaperPath)
                }
            }
        }

        val defaultMyColor = -14330522 // Default from original code (handled as 0xFF005C4B in ChatScreen)
        val defaultPartnerColor = -1052689 // Default from original code (handled as 0xFF202C33 in ChatScreen)

        return chatSettingsDao.getChatSettings(chatId)
            .map { it ?: ChatSettings(chatId, defaultMyColor, defaultPartnerColor) }
            .stateIn(
                scope = scope,
                started = SharingStarted.Eagerly,
                initialValue = ChatSettings(
                    chatId = chatId,
                    bubbleColor = FastCache.getInt(FastCache.KEY_BUBBLE_COLOR + chatId, defaultMyColor),
                    partnerBubbleColor = FastCache.getInt(FastCache.KEY_PARTNER_BUBBLE_COLOR + chatId, defaultPartnerColor),
                    wallpaperPath = FastCache.getString(FastCache.KEY_WALLPAPER + chatId).ifBlank { null }
                )
            )
    }
}
