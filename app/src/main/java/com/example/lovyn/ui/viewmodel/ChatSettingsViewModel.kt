package com.example.lovyn.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.ChatSettings
import com.example.lovyn.data.repository.RepositoryProvider
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatSettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = DatabaseProvider.getDatabase(application).chatSettingsDao()
    private val repository = RepositoryProvider.getChatRepository(application)

    fun getSettings(chatId: String) = dao.getChatSettings(chatId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun updateBubbleColor(chatId: String, color: Int) {
        viewModelScope.launch {
            val current = dao.getChatSettingsSync(chatId)
            val settings = if (current != null) {
                current.copy(bubbleColor = color, lastUpdated = System.currentTimeMillis())
            } else {
                ChatSettings(chatId, color, color) // Use same color for both as requested
            }
            dao.updateChatSettings(settings)
            repository.updateChatSettings(settings)
        }
    }

    fun updatePartnerBubbleColor(chatId: String, color: Int) {
        viewModelScope.launch {
            val current = dao.getChatSettingsSync(chatId)
            val settings = if (current != null) {
                current.copy(partnerBubbleColor = color, lastUpdated = System.currentTimeMillis())
            } else {
                ChatSettings(chatId, color, color)
            }
            dao.updateChatSettings(settings)
            repository.updateChatSettings(settings)
        }
    }

    fun updateWallpaper(chatId: String, path: String?) {
        viewModelScope.launch {
            val current = dao.getChatSettingsSync(chatId)
            val settings = if (current != null) {
                current.copy(wallpaperPath = path, lastUpdated = System.currentTimeMillis())
            } else {
                ChatSettings(chatId, -14330522, -14330522, path)
            }
            dao.updateChatSettings(settings)
            repository.updateChatSettings(settings)
        }
    }
}
