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
                    FastCache.setString(FastCache.KEY_MY_NAME, it.myName)
                    FastCache.setString(FastCache.KEY_PARTNER_NAME, it.partnerName)
                    FastCache.setString(FastCache.KEY_MY_PHOTO, it.myProfilePhotoPath)
                    FastCache.setString(FastCache.KEY_PARTNER_PHOTO, it.partnerProfilePhotoPath)
                    FastCache.setString(FastCache.KEY_MY_PHRASE, it.myPhrase)
                    FastCache.setString(FastCache.KEY_PARTNER_PHRASE, it.partnerPhrase)
                    FastCache.setString(FastCache.KEY_MY_MOOD, it.myMood)
                    FastCache.setString(FastCache.KEY_PARTNER_MOOD, it.partnerMood)
                    FastCache.setLong(FastCache.KEY_ANNIVERSARY_DATE, it.anniversaryDate)
                    FastCache.setLong(FastCache.KEY_MEETING_DATE, it.meetingDate)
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
                    partnerName = FastCache.getString(FastCache.KEY_PARTNER_NAME),
                    myProfilePhotoPath = FastCache.getString(FastCache.KEY_MY_PHOTO).ifBlank { null },
                    partnerProfilePhotoPath = FastCache.getString(FastCache.KEY_PARTNER_PHOTO).ifBlank { null },
                    myPhrase = FastCache.getString(FastCache.KEY_MY_PHRASE),
                    partnerPhrase = FastCache.getString(FastCache.KEY_PARTNER_PHRASE),
                    myMood = FastCache.getString(FastCache.KEY_MY_MOOD),
                    partnerMood = FastCache.getString(FastCache.KEY_PARTNER_MOOD),
                    anniversaryDate = FastCache.getLong(FastCache.KEY_ANNIVERSARY_DATE),
                    meetingDate = FastCache.getLong(FastCache.KEY_MEETING_DATE)
                )
            )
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

        val defaultMyColor = -14330522 // Default from original code
        val defaultPartnerColor = -1052689 // Default from original code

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
