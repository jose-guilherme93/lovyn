package com.example.lovyn.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.model.UserStatus
import com.example.lovyn.data.repository.RepositoryProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val userRepository = RepositoryProvider.getUserRepository(application)
    private val settingsDao = DatabaseProvider.getDatabase(application).settingsDao()
    
    private val _partnerStatus = MutableStateFlow<UserStatus?>(null)
    val partnerStatus: StateFlow<UserStatus?> = _partnerStatus

    private val _anniversaryDate = MutableStateFlow(0L)
    val anniversaryDate: StateFlow<Long> = _anniversaryDate

    private val _meetingDate = MutableStateFlow(0L)
    val meetingDate: StateFlow<Long> = _meetingDate

    init {
        startObservingPartner("partner")
        observeSettings()
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsDao.getSettings().collectLatest { settings ->
                settings?.let {
                    _anniversaryDate.value = it.anniversaryDate
                    _meetingDate.value = it.meetingDate
                    // Tenta buscar status do parceiro via rede
                    val ip = it.partnerAddress.ifBlank { it.partnerIp }
                    if (ip.isNotBlank()) {
                        fetchPartnerInfo(ip)
                    }
                }
            }
        }
    }

    private fun fetchPartnerInfo(ip: String) {
        viewModelScope.launch {
            userRepository.fetchPartnerStatus(ip)
        }
    }

    fun sendSaudade() {
        viewModelScope.launch {
            val settings = settingsDao.getSettings().firstOrNull()
            val ip = settings?.let { s -> s.partnerAddress.ifBlank { s.partnerIp } } ?: ""
            val myName = settings?.myName ?: "Parceiro"
            if (ip.isNotBlank()) {
                userRepository.sendSaudade(ip, myName)
            }
        }
    }

    fun startObservingPartner(partnerId: String) {
        viewModelScope.launch {
            userRepository.observePartnerStatus(partnerId).collectLatest { status ->
                _partnerStatus.value = status
            }
        }
    }

    fun updateMyStatus(userId: String, status: UserStatus) {
        viewModelScope.launch {
            userRepository.updateStatus(userId, status)
        }
    }
}
