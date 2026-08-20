package com.example.lovyn.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.model.PairingResponse
import com.example.lovyn.data.model.UserStatus
import com.example.lovyn.data.repository.RepositoryProvider
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.timeout
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.lovyn.worker.DataIntegrityWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val userRepository = RepositoryProvider.getUserRepository(application)
    private val chatRepository = RepositoryProvider.getChatRepository(application)
    private val settingsRepository = RepositoryProvider.getSettingsRepository(application)
    private val userProfileRepository = RepositoryProvider.getUserProfileRepository(application)
    private val feedPostDao = RepositoryProvider.getFeedPostDao(application)
    
    private val httpClient by lazy { com.example.lovyn.network.HttpClientProvider.getClient(getApplication()) }
    
    private val _partnerStatus = MutableStateFlow<UserStatus?>(null)
    val partnerStatus: StateFlow<UserStatus?> = _partnerStatus

    private val _anniversaryDate = MutableStateFlow(0L)
    val anniversaryDate: StateFlow<Long> = _anniversaryDate

    private val _meetingDate = MutableStateFlow(0L)
    val meetingDate: StateFlow<Long> = _meetingDate

    private val _partnerPhotoPath = MutableStateFlow<String?>(null)
    val partnerPhotoPath: StateFlow<String?> = _partnerPhotoPath

    private val _partnerPhrase = MutableStateFlow("")
    val partnerPhrase: StateFlow<String> = _partnerPhrase

    private val _partnerMood = MutableStateFlow("")
    val partnerMood: StateFlow<String> = _partnerMood

    private val _myName = MutableStateFlow("")
    val myName: StateFlow<String> = _myName

    private val _myPhotoPath = MutableStateFlow<String?>(null)
    val myPhotoPath: StateFlow<String?> = _myPhotoPath

    private val _connectionStatus = MutableStateFlow("DISCONNECTED")
    val connectionStatus: StateFlow<String> = _connectionStatus

    private val _connectionError = MutableStateFlow<String?>(null)
    val connectionError: StateFlow<String?> = _connectionError

    val vpnState = RepositoryProvider.getVpnTunnelManager(application).state
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.example.lovyn.sync.VpnConnectionState())

    val globalSettings = settingsRepository.getGlobalSettings()

    val lastMessages: StateFlow<List<Message>> = chatRepository.getMessages("couple_id", 2, 0)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val feedPosts = feedPostDao.getPagedRootPosts(10, 0)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        startObservingPartner("partner")
        observeSettings()
        
        // Check for phrase/mood expiration (24h)
        viewModelScope.launch {
            val settings = settingsRepository.getSettingsSync()
            if (settings != null) {
                val now = System.currentTimeMillis()
                val oneDay = 24 * 60 * 60 * 1000L
                
                var needsUpdate = false
                var newPhrase = settings.myPhrase
                var newMood = settings.myMood
                
                if (settings.myPhrase.isNotBlank() && now - settings.myPhraseLastUpdated > oneDay) {
                    newPhrase = ""
                    needsUpdate = true
                }
                
                if (settings.myMood.isNotBlank() && now - settings.myMoodLastUpdated > oneDay) {
                    newMood = ""
                    needsUpdate = true
                }
                
                if (needsUpdate) {
                    settingsRepository.updateSettings(settings.copy(
                        myPhrase = newPhrase,
                        myMood = newMood
                    ))
                }
            }
        }

        // Monitor connection status
        viewModelScope.launch {
            globalSettings.collect { settings ->
                _connectionStatus.value = settings.connectionStatus
                _connectionError.value = settings.lastConnectionError
                _myName.value = settings.myName
                _myPhotoPath.value = settings.myProfilePhotoPath
                _anniversaryDate.value = settings.anniversaryDate
                _meetingDate.value = settings.meetingDate
            }
        }

        viewModelScope.launch {
            val settings = settingsRepository.getSettingsSync() ?: com.example.lovyn.data.local.entity.SettingsEntity()
            
            if (settings.pairingCode.isBlank()) {
                val newCode = com.example.lovyn.data.local.entity.SettingsEntity.generatePairingCode()
                settingsRepository.updateSettings(settings.copy(pairingCode = newCode))
            }

            // T077: Iniciar Tailscale automaticamente se tiver AuthKey
            if (settings.tailscaleAuthKey.isNotBlank()) {
                val vpnManager = RepositoryProvider.getVpnTunnelManager(getApplication())
                if (vpnManager.state.value.status == com.example.lovyn.sync.VpnConnectionStatus.DISCONNECTED) {
                    val profile = userProfileRepository.getProfileSync()
                    val hostname = profile?.deviceHostname?.takeIf { it.isNotBlank() } ?: settings.tailscaleHostname.ifBlank { settings.pairingCode }
                    vpnManager.connect(settings.tailscaleAuthKey, hostname)
                }
            }

            val ip = settings.partnerAddress.ifBlank { settings.partnerIp }
            if (ip.isNotBlank()) {
                fetchPartnerInfo(ip)
            }
        }
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsRepository.getGlobalSettings().collectLatest { settings ->
                _anniversaryDate.value = settings.anniversaryDate
                _meetingDate.value = settings.meetingDate
                _partnerPhotoPath.value = settings.partnerProfilePhotoPath
                _partnerPhrase.value = settings.partnerPhrase
                _partnerMood.value = settings.partnerMood
                _myName.value = settings.myName
                _myPhotoPath.value = settings.myProfilePhotoPath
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
            val settings = settingsRepository.getGlobalSettings().firstOrNull()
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

    fun pairWithPartner(code: String, partnerIp: String, fingerprint: String? = null) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                try {
                    // T077: Se o partnerIp for apenas o código (LOV-XXX-XXX), resolve para o hostname Tailscale
                    val targetAddress = if (partnerIp.startsWith("LOV-", ignoreCase = true)) {
                        partnerIp.lowercase()
                    } else {
                        partnerIp
                    }

                    val context = getApplication<Application>()
                    com.example.lovyn.util.Logger.net(context, "Iniciando pareamento com $targetAddress...")
                    
                    val settings = settingsRepository.getSettingsSync() ?: com.example.lovyn.data.local.entity.SettingsEntity()
                    settingsRepository.updateSettings(settings.copy(
                        connectionStatus = "CONNECTING",
                        lastConnectionError = null
                    ))

                    // T077: Reset HttpClient to clear old pinning and ensure fresh TLS state
                    com.example.lovyn.network.HttpClientProvider.resetClient()

                    // TLS: Prepare my cert for exchange
                    val tlsManager = RepositoryProvider.getTlsManager(context)
                    val myCertEntity = tlsManager.getOrCreateMyCert()
                    val myCertX509 = tlsManager.getMyCertificate()
                    val myCertPem = myCertX509?.let { tlsManager.exportCertToPem(it) }

                    // T077: Automatic IP exchange
                    val myIp = RepositoryProvider.getVpnTunnelManager(context).getTailscaleIp()

                    val profile = userProfileRepository.getProfileSync()
                    val deviceHostname = profile?.deviceHostname?.takeIf { it.isNotBlank() } ?: settings.tailscaleHostname

                    val pairingRequest = com.example.lovyn.data.model.PairingRequest(
                        pairingCode = code,
                        deviceName = profile?.displayName?.takeIf { it.isNotBlank() } ?: settings.myName,
                        userUuid = settings.myUuid,
                        certificatePem = myCertPem,
                        fingerprintSha256 = myCertEntity.fingerprintSha256,
                        tailscaleIp = myIp,
                        linkCode = deviceHostname
                    )

                    // Pairing is done via Tailscale port 10080 (proxied to 8080) for discovery
                    val url = if (targetAddress.contains(":")) {
                        "http://$targetAddress/pair/request"
                    } else {
                        "http://$targetAddress:10080/pair/request"
                    }

                    com.example.lovyn.util.Logger.net(context, "Request pairing: $url")
                    val response = try {
                        val resp = httpClient.post(url) {
                            contentType(ContentType.Application.Json)
                            setBody(pairingRequest)
                            timeout { requestTimeoutMillis = 15000 }
                        }
                        com.example.lovyn.util.Logger.net(context, "Resposta HTTP recebida: ${resp.status}")
                        resp.body<PairingResponse>()
                    } catch (e: java.net.ConnectException) {
                        com.example.lovyn.util.Logger.e(context, "Network", "Conexão recusada em $targetAddress — servidor não está ouvindo?")
                        throw e
                    } catch (e: java.net.SocketTimeoutException) {
                        com.example.lovyn.util.Logger.e(context, "Network", "Timeout ao conectar em $targetAddress")
                        throw e
                    } catch (e: Exception) {
                        com.example.lovyn.util.Logger.e(context, "Network", "Falha no pareamento: ${e.javaClass.simpleName}: ${e.message}")
                        throw e
                    }

                    if (response.status == "SUCCESS" && response.pairingToken != null) {
                        com.example.lovyn.util.Logger.net(context, "Pareamento realizado com sucesso via Link/QR! Token recebido.")
                        
                        // TLS: Store partner cert
                        if (response.certificatePem != null && response.userUuid != null) {
                            tlsManager.storePartnerCert(response.certificatePem!!, response.userUuid!!)
                        }

                        // T077: Use IP from response if available
                        val finalPartnerAddress = response.tailscaleIp ?: partnerIp

                        settingsRepository.updateSettings(settings.copy(
                            pairingToken = response.pairingToken,
                            isPairingAuthorized = true,
                            partnerName = response.partnerName ?: "Parceiro",
                            partnerUuid = response.userUuid ?: "",
                            partnerAddress = finalPartnerAddress,
                            isPaired = true,
                            connectionStatus = "CONNECTED",
                            lastConnectionError = null,
                            partnerCertFingerprint = fingerprint ?: response.fingerprintSha256 // Trust linked fingerprint if provided
                        ))
                        
                        // T077: Reset again after storing new fingerprint to activate pinning
                        com.example.lovyn.network.HttpClientProvider.resetClient()
                        
                        // Force cache update
                        com.example.lovyn.util.FastCache.setString(com.example.lovyn.util.FastCache.KEY_PAIRING_CODE, settings.pairingCode)

                        // Trigger Full Sync immediately after successful pairing
                        val workRequest = OneTimeWorkRequestBuilder<com.example.lovyn.worker.DataIntegrityWorker>()
                            .setInputData(workDataOf("force_full" to true))
                            .build()
                        WorkManager.getInstance(getApplication()).enqueue(workRequest)
                    } else {
                        val errorMsg = when(response.status) {
                            "INVALID_CODE" -> "Código de pareamento inválido"
                            "LINK_ALREADY_USED" -> "Este link já foi utilizado. Gere um novo no dispositivo do parceiro."
                            else -> "Erro: ${response.status}"
                        }
                        com.example.lovyn.util.Logger.e(context, "Network", "Falha no pareamento: $errorMsg")
                        settingsRepository.updateSettings(settings.copy(
                            connectionStatus = "ERROR",
                            lastConnectionError = errorMsg
                        ))
                    }
                } catch (e: Exception) {
                    val context = getApplication<Application>()
                    val errorMsg = "Erro de conexão: ${e.localizedMessage ?: "Timeout ou Host inacessível"}"
                    com.example.lovyn.util.Logger.e(context, "Network", errorMsg)
                    e.printStackTrace()
                    
                    val settings = settingsRepository.getSettingsSync() ?: com.example.lovyn.data.local.entity.SettingsEntity()
                    settingsRepository.updateSettings(settings.copy(
                        connectionStatus = "ERROR",
                        lastConnectionError = errorMsg
                    ))
                }
            }
        }
    }

    fun toggleVpn() {
        viewModelScope.launch {
            val vpnManager = RepositoryProvider.getVpnTunnelManager(getApplication())
            val settings = settingsRepository.getSettingsSync()
            if (vpnState.value.status != com.example.lovyn.sync.VpnConnectionStatus.CONNECTED) {
                if (settings?.tailscaleAuthKey?.isNotBlank() == true) {
                    vpnManager.connect(settings.tailscaleAuthKey, settings.pairingCode)
                }
            } else {
                vpnManager.disconnect()
            }
        }
    }

    fun completeOnboarding(name: String, surname: String, email: String, birthDate: Long, tailscaleToken: String) {
        viewModelScope.launch {
            val settings = settingsRepository.getSettingsSync() ?: com.example.lovyn.data.local.entity.SettingsEntity()

            val displayName = "$name $surname".trim()
            val sanitized = com.example.lovyn.util.HostnameSanitizer.sanitizeSimple(name.take(20))
            val tsHostname = if (sanitized.length < 3) com.example.lovyn.util.HostnameSanitizer.generateDefault() else sanitized

            userProfileRepository.saveOrCreateProfile(
                displayName = displayName,
                email = email,
                dateOfBirth = if (birthDate > 0) java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(birthDate)) else "",
                deviceHostname = tsHostname
            )

            val updatedSettings = settings.copy(
                myName = displayName,
                mySurname = surname,
                myEmail = email,
                myBirthDate = birthDate,
                tailscaleAuthKey = tailscaleToken,
                isOnboardingCompleted = true,
                tailscaleHostname = tsHostname
            )
            settingsRepository.updateSettings(updatedSettings)

            // T077: Iniciar Tailscale imediatamente após onboarding
            if (tailscaleToken.isNotBlank()) {
                val vpnManager = RepositoryProvider.getVpnTunnelManager(getApplication())
                vpnManager.connect(tailscaleToken, tsHostname)
            }
        }
    }
}
