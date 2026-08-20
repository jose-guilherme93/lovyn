package com.example.lovyn.ui.screens

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.util.HostnameSanitizer
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class OnboardingViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsRepository = RepositoryProvider.getSettingsRepository(application)
    private val userProfileRepository = RepositoryProvider.getUserProfileRepository(application)

    var name: String by mutableStateOf("Test")
    var surname: String by mutableStateOf("User")
    var email: String by mutableStateOf("test@example.com")
    var birthDate: Long by mutableStateOf(System.currentTimeMillis())
    var tailscaleToken: String by mutableStateOf("")
    var currentStep: OnboardingStep by mutableStateOf(OnboardingStep.PERSONAL_INFO)
    var isCompleting: Boolean by mutableStateOf(false)

    val displayName: String get() = "$name $surname".trim()

    fun getGeneratedHostname(pCode: String): String {
        val sanitized = HostnameSanitizer.sanitizeSimple(name.take(15))
        val suffix = pCode.lowercase().replace("-", "").takeLast(6)
        return "$sanitized-$suffix"
    }

    fun complete(onDone: () -> Unit) {
        if (isCompleting) return
        isCompleting = true

        viewModelScope.launch {
            val settingsBefore = settingsRepository.getSettingsSync()
                ?: com.example.lovyn.data.local.entity.SettingsEntity()
            val pCode = settingsBefore.pairingCode.ifBlank { com.example.lovyn.data.local.entity.SettingsEntity.generatePairingCode() }
            
            val tsHostname = getGeneratedHostname(pCode)
            val dateStr = if (birthDate > 0) {
                SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(birthDate))
            } else ""

            userProfileRepository.saveOrCreateProfile(
                displayName = displayName,
                email = email,
                dateOfBirth = dateStr,
                deviceHostname = tsHostname
            )

            settingsRepository.updateSettings(settingsBefore.copy(
                myName = displayName,
                mySurname = surname,
                myEmail = email,
                myBirthDate = birthDate,
                tailscaleAuthKey = tailscaleToken,
                isOnboardingCompleted = true,
                tailscaleHostname = tsHostname,
                pairingCode = pCode,
                vpnAutoConnect = true
            ))

            // T077: Iniciar o serviço PRIMEIRO. Ele se encarregará de conectar o VPN se vpnAutoConnect estiver true.
            val context = getApplication<Application>()
            val intent = android.content.Intent(context, com.example.lovyn.sync.ConnectivityService::class.java)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            
            // Opcional: Solicitar conexão imediata via manager se necessário, 
            // mas o ConnectivityService já faz isso no onStartCommand.

            onDone()
        }
    }
}
