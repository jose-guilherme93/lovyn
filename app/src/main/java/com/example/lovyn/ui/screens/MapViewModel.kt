package com.example.lovyn.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.SettingsEntity
import com.example.lovyn.data.model.UserStatus
import com.example.lovyn.data.repository.RepositoryProvider
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MapViewModel(application: Application) : AndroidViewModel(application) {
    private val userRepository = RepositoryProvider.getUserRepository(application)
    private val settingsDao = DatabaseProvider.getDatabase(application).settingsDao()
    private val statusLogDao = DatabaseProvider.getDatabase(application).statusLogDao()

    val settings: StateFlow<SettingsEntity?> = settingsDao.getSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val myStatus: StateFlow<UserStatus?> = statusLogDao.getLatestStatus("me")
        .map { log ->
            log?.let {
                UserStatus(
                    latitude = it.latitude,
                    longitude = it.longitude,
                    batteryLevel = it.batteryLevel,
                    lastUpdated = it.timestamp
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val partnerStatus: StateFlow<UserStatus?> = userRepository.observePartnerStatus("partner")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun refreshPartnerStatus() {
        viewModelScope.launch {
            val currentSettings = settings.value
            val ip = currentSettings?.let { it.partnerAddress.ifBlank { it.partnerIp } } ?: ""
            if (ip.isNotBlank()) {
                userRepository.fetchPartnerStatus(ip)
            }
        }
    }
}
