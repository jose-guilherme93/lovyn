package com.example.lovyn.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.repository.RepositoryProvider
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChatSettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = RepositoryProvider.getChatRepository(application)
    private val settingsRepository = RepositoryProvider.getSettingsRepository(application)
    private val chatSettingsDao = RepositoryProvider.getChatSettingsDao(application)
    private val chatThemeDao = com.example.lovyn.data.local.DatabaseProvider.getDatabase(application).chatThemeDao()

    init {
        viewModelScope.launch {
            seedDefaultThemes()
        }
    }

    private suspend fun seedDefaultThemes() {
        val existing = chatThemeDao.getDefaultTheme()
        if (existing != null) return
        chatThemeDao.insertThemes(
            listOf(
                com.example.lovyn.data.local.entity.ChatTheme(
                    name = "Sistema (Padrão)",
                    primaryColor = 0xFF005C4BL,
                    secondaryColor = 0xFF202C33L,
                    bubbleColorSelf = 0xFF005C4BL,
                    bubbleColorOther = 0xFF202C33L,
                    backgroundColor = 0xFF0B141AL,
                    textColorPrimary = 0xFFE9EDF0L,
                    textColorSecondary = 0xFF8696A0L,
                    isDefault = true
                ),
                com.example.lovyn.data.local.entity.ChatTheme(
                    name = "Escuro",
                    primaryColor = 0xFF00A884L,
                    secondaryColor = 0xFF182229L,
                    bubbleColorSelf = 0xFF005C4BL,
                    bubbleColorOther = 0xFF182229L,
                    backgroundColor = 0xFF111B21L,
                    textColorPrimary = 0xFFD1D7DBL,
                    textColorSecondary = 0xFF667781L
                ),
                com.example.lovyn.data.local.entity.ChatTheme(
                    name = "Alto Contraste",
                    primaryColor = 0xFF000000L,
                    secondaryColor = 0xFFFFFFFFL,
                    bubbleColorSelf = 0xFF000000L,
                    bubbleColorOther = 0xFFFFFFFFL,
                    backgroundColor = 0xFFFFFFFFL,
                    textColorPrimary = 0xFF000000L,
                    textColorSecondary = 0xFF666666L
                ),
                com.example.lovyn.data.local.entity.ChatTheme(
                    name = "Pastel",
                    primaryColor = 0xFFB39DDBL,
                    secondaryColor = 0xFFF3E5F5L,
                    bubbleColorSelf = 0xFFCE93D8L,
                    bubbleColorOther = 0xFFE1BEE7L,
                    backgroundColor = 0xFFFCE4ECL,
                    textColorPrimary = 0xFF4A148CL,
                    textColorSecondary = 0xFF7B1FA2L
                ),
                com.example.lovyn.data.local.entity.ChatTheme(
                    name = "Vibrante",
                    primaryColor = 0xFFFF6F00L,
                    secondaryColor = 0xFFFFF8E1L,
                    bubbleColorSelf = 0xFFFF9800L,
                    bubbleColorOther = 0xFFFFE082L,
                    backgroundColor = 0xFFFFF3E0L,
                    textColorPrimary = 0xFF3E2723L,
                    textColorSecondary = 0xFF795548L
                )
            )
        )
    }

    fun getSettings(chatId: String): StateFlow<com.example.lovyn.data.local.entity.ChatSettings> {
        return settingsRepository.getChatSettings(chatId)
    }

    fun updateBubbleColor(chatId: String, color: Int) {
        viewModelScope.launch {
            val current = chatSettingsDao.getChatSettingsSync(chatId)
            val settings = if (current != null) {
                current.copy(bubbleColor = color, lastUpdated = System.currentTimeMillis())
            } else {
                com.example.lovyn.data.local.entity.ChatSettings(chatId, color, 0xFF202C33.toInt())
            }
            chatSettingsDao.updateChatSettings(settings)
            syncSettings(settings)
        }
    }

    fun updatePartnerBubbleColor(chatId: String, color: Int) {
        viewModelScope.launch {
            val current = chatSettingsDao.getChatSettingsSync(chatId)
            val settings = if (current != null) {
                current.copy(partnerBubbleColor = color, lastUpdated = System.currentTimeMillis())
            } else {
                com.example.lovyn.data.local.entity.ChatSettings(chatId, 0xFF005C4B.toInt(), color)
            }
            chatSettingsDao.updateChatSettings(settings)
            syncSettings(settings)
        }
    }

    private suspend fun syncSettings(settings: com.example.lovyn.data.local.entity.ChatSettings) {
        val globalSettings = settingsRepository.getGlobalSettings().firstOrNull()
        val partnerIp = globalSettings?.let { it.partnerAddress.ifBlank { it.partnerIp } } ?: ""
        val token = globalSettings?.pairingToken ?: "NO_TOKEN"
        
        if (partnerIp.isNotBlank()) {
            withContext(Dispatchers.IO) {
                try {
                    val client = com.example.lovyn.network.HttpClientProvider.getClient(getApplication())
                    client.post("https://$partnerIp:8443/chat_settings") {
                        header("X-Pairing-Token", token)
                        contentType(ContentType.Application.Json)
                        setBody(settings)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    fun updateWallpaper(chatId: String, path: String?, dimLevel: Float? = null) {
        viewModelScope.launch {
            val current = chatSettingsDao.getChatSettingsSync(chatId)
            val settings = if (current != null) {
                current.copy(
                    wallpaperPath = path,
                    wallpaperDimLevel = dimLevel ?: current.wallpaperDimLevel,
                    lastUpdated = System.currentTimeMillis()
                )
            } else {
                com.example.lovyn.data.local.entity.ChatSettings(
                    chatId, 0xFF005C4B.toInt(), 0xFF202C33.toInt(), path,
                    wallpaperDimLevel = dimLevel ?: 0.3f
                )
            }
            chatSettingsDao.updateChatSettings(settings)
            
            val globalSettings = settingsRepository.getGlobalSettings().firstOrNull()
            val partnerIp = globalSettings?.let { it.partnerAddress.ifBlank { it.partnerIp } } ?: ""
            val token = globalSettings?.pairingToken ?: "NO_TOKEN"
            
            if (partnerIp.isNotBlank() && path != null) {
                withContext(Dispatchers.IO) {
                    try {
                        val file = java.io.File(path)
                        if (file.exists()) {
                            val bytes = file.readBytes()
                            val base64 = android.util.Base64.encodeToString(bytes, android.util.Base64.DEFAULT)
                            
                            val client = com.example.lovyn.network.HttpClientProvider.getClient(getApplication())
                            client.post("https://$partnerIp:8443/chat_settings") {
                                header("X-Pairing-Token", token)
                                contentType(ContentType.Application.Json)
                                setBody(mapOf(
                                    "chatId" to settings.chatId,
                                    "bubbleColor" to settings.bubbleColor.toString(),
                                    "partnerBubbleColor" to settings.partnerBubbleColor.toString(),
                                    "wallpaperBytes" to base64
                                ))
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }
}
