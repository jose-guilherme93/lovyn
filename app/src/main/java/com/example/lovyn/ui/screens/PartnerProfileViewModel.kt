package com.example.lovyn.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.model.UserStatus
import com.example.lovyn.data.repository.BskyPost
import com.example.lovyn.data.repository.RepositoryProvider
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class PartnerProfileViewModel(application: Application) : AndroidViewModel(application) {
    private val userRepository = RepositoryProvider.getUserRepository(application)
    private val bskyRepository = RepositoryProvider.getBlueskyRepository()
    private val settingsRepository = RepositoryProvider.getSettingsRepository(application)
    private val messageDao = RepositoryProvider.getMessageDao(application)
    private val feedPostDao = RepositoryProvider.getFeedPostDao(application)
    private val callRepository = RepositoryProvider.getCallRepository(application)

    val partnerStatus: StateFlow<UserStatus> = userRepository.observePartnerStatus("partner")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserStatus())

    val settings = settingsRepository.getGlobalSettings()

    private val _partnerPhotos = MutableStateFlow<List<com.example.lovyn.data.local.entity.MessageEntity>>(emptyList())
    val partnerPhotos: StateFlow<List<com.example.lovyn.data.local.entity.MessageEntity>> = _partnerPhotos

    private val _partnerPosts = MutableStateFlow<List<com.example.lovyn.data.local.entity.FeedPostEntity>>(emptyList())
    val partnerPosts: StateFlow<List<com.example.lovyn.data.local.entity.FeedPostEntity>> = _partnerPosts

    private val _bskyPosts = MutableStateFlow<List<BskyPost>>(emptyList())
    val bskyPosts: StateFlow<List<BskyPost>> = _bskyPosts

    private val _callHistory = MutableStateFlow<List<com.example.lovyn.data.local.entity.CallLogEntity>>(emptyList())
    val callHistory: StateFlow<List<com.example.lovyn.data.local.entity.CallLogEntity>> = _callHistory

    init {
        loadPartnerData()
        observeBluesky()
    }

    private fun loadPartnerData() {
        viewModelScope.launch {
            callRepository.getCallHistory(settings.value.partnerUuid).collect { calls ->
                _callHistory.value = calls
            }
        }
        viewModelScope.launch {
            messageDao.getMessagesByType("IMAGE").collectLatest { messages ->
                _partnerPhotos.value = messages.filter { it.senderId != settings.value.myName }.take(10)
            }
        }
        viewModelScope.launch {
            feedPostDao.getPostsByAuthor(settings.value.partnerName).collectLatest { posts ->
                _partnerPosts.value = posts.take(5)
            }
        }
    }

    private fun observeBluesky() {
        viewModelScope.launch {
            settings.collectLatest { s ->
                if (s.partnerBlueskyHandle.isNotBlank()) {
                    // Tenta logar se tivermos nossas credenciais, mas tenta buscar o feed de qualquer forma
                    if (s.blueskyHandle.isNotBlank() && s.blueskyAppPassword.isNotBlank()) {
                        bskyRepository.login(s.blueskyHandle, s.blueskyAppPassword)
                    }
                    
                    val posts = bskyRepository.getAuthorFeed(s.partnerBlueskyHandle)
                    if (posts.isNotEmpty()) {
                        _bskyPosts.value = posts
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

    fun deleteCall(call: com.example.lovyn.data.local.entity.CallLogEntity) {
        viewModelScope.launch {
            callRepository.deleteCall(call)
        }
    }
}
