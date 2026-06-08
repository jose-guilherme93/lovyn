package com.example.lovyn.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.FeedPostEntity
import com.example.lovyn.data.local.entity.MessageEntity
import com.example.lovyn.data.model.UserStatus
import com.example.lovyn.data.repository.BskyPost
import com.example.lovyn.data.repository.RepositoryProvider
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class PartnerProfileViewModel(application: Application) : AndroidViewModel(application) {
    private val userRepository = RepositoryProvider.getUserRepository(application)
    private val bskyRepository = RepositoryProvider.getBlueskyRepository()
    private val settingsRepository = RepositoryProvider.getSettingsRepository(application)
    private val db = DatabaseProvider.getDatabase(application)

    val partnerStatus: StateFlow<UserStatus> = userRepository.observePartnerStatus("partner")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserStatus())

    val settings = settingsRepository.getGlobalSettings()

    private val _partnerPhotos = MutableStateFlow<List<MessageEntity>>(emptyList())
    val partnerPhotos: StateFlow<List<MessageEntity>> = _partnerPhotos

    private val _partnerPosts = MutableStateFlow<List<FeedPostEntity>>(emptyList())
    val partnerPosts: StateFlow<List<FeedPostEntity>> = _partnerPosts

    private val _bskyPosts = MutableStateFlow<List<BskyPost>>(emptyList())
    val bskyPosts: StateFlow<List<BskyPost>> = _bskyPosts

    init {
        loadPartnerData()
        observeBluesky()
    }

    private fun loadPartnerData() {
        viewModelScope.launch {
            // Últimas fotos do parceiro no chat
            db.messageDao().getMessagesByType("IMAGE").collectLatest { messages ->
                _partnerPhotos.value = messages.filter { it.senderId != settings.value.myName }.take(10)
            }
        }
        viewModelScope.launch {
            // Últimos posts do parceiro no mural
            db.feedPostDao().getPostsByAuthor(settings.value.partnerName).collectLatest { posts ->
                _partnerPosts.value = posts.take(5)
            }
        }
    }

    private fun observeBluesky() {
        viewModelScope.launch {
            settings.collectLatest { s ->
                if (s.blueskyHandle.isNotBlank() && s.blueskyAppPassword.isNotBlank()) {
                    val loggedIn = bskyRepository.login(s.blueskyHandle, s.blueskyAppPassword)
                    if (loggedIn && s.partnerBlueskyHandle.isNotBlank()) {
                        _bskyPosts.value = bskyRepository.getAuthorFeed(s.partnerBlueskyHandle)
                    }
                }
            }
        }
    }

    fun sendSaudade(customMessage: String? = null) {
        viewModelScope.launch {
            val s = settings.value
            val ip = s.partnerAddress.ifBlank { s.partnerIp }
            if (ip.isNotBlank()) {
                userRepository.sendSaudade(ip, s.myName, customMessage)
            }
        }
    }
}
