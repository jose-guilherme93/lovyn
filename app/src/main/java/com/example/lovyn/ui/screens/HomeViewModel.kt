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
import kotlinx.coroutines.launch

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val userRepository = RepositoryProvider.getUserRepository(application)
    private val settingsDao = DatabaseProvider.getDatabase(application).settingsDao()
    
    private val _partnerStatus = MutableStateFlow<UserStatus?>(null)
    val partnerStatus: StateFlow<UserStatus?> = _partnerStatus

    private val _anniversaryDate = MutableStateFlow(0L)
    val anniversaryDate: StateFlow<Long> = _anniversaryDate

    init {
        startObservingPartner("partner")
        observeSettings()
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsDao.getSettings().collectLatest { settings ->
                settings?.let {
                    _anniversaryDate.value = it.anniversaryDate
                }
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
