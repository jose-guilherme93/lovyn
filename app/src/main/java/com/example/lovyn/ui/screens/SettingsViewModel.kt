package com.example.lovyn.ui.screens

import android.app.Application
import android.content.Context
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.lovyn.data.local.entity.SettingsEntity
import com.example.lovyn.data.model.PairingResponse
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.network.HttpClientProvider
import com.example.lovyn.sync.VpnConnectionStatus
import com.example.lovyn.util.Logger
import com.example.lovyn.util.PairingLinkBuilder
import io.ktor.client.call.*
import io.ktor.client.plugins.*
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsRepository = RepositoryProvider.getSettingsRepository(application)
    private val userProfileRepository = RepositoryProvider.getUserProfileRepository(application)
    private val httpClient by lazy { HttpClientProvider.getClient(application) }
    private val dateFormatter = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    var myName by mutableStateOf("")
    var myRole by mutableStateOf("NONE")
    var partnerName by mutableStateOf("")
    var partnerIp by mutableStateOf("")
    var partnerAddress by mutableStateOf("")
    var pairingCode by mutableStateOf("")
    var isPaired by mutableStateOf(false)
    var anniversaryDate by mutableStateOf("")
    var meetingDate by mutableStateOf("")
    var isBdsmModeEnabled by mutableStateOf(false)
    var bdsmRole by mutableStateOf("NONE")
    var blueskyHandle by mutableStateOf("")
    var blueskyAppPassword by mutableStateOf("")
    var partnerBlueskyHandle by mutableStateOf("")
    var trackingMode by mutableStateOf("BALANCED")
    var readReceiptsEnabled by mutableStateOf(true)
    var isDebugMode by mutableStateOf(false)
    var connectionStatus by mutableStateOf("DISCONNECTED")
    var lastConnectionError by mutableStateOf<String?>(null)
    var myCertFingerprint by mutableStateOf<String?>(null)
    var partnerCertFingerprint by mutableStateOf<String?>(null)
    var pairingCodeInput by mutableStateOf("")
    var statusMessage by mutableStateOf("")
    var isConnecting by mutableStateOf(false)
    var partnerIpInput by mutableStateOf("")
    var tailscaleAuthKey by mutableStateOf("")
    var tailscaleHostname by mutableStateOf("")
    var showSavedMessage by mutableStateOf(false)
    var showPersistentNotification by mutableStateOf(false)

    val vpnState = RepositoryProvider.getVpnTunnelManager(application).state

    init {
        viewModelScope.launch {
            settingsRepository.getGlobalSettings().collectLatest { settings ->
                myName = settings.myName
                myRole = settings.myRole
                partnerName = settings.partnerName
                partnerIp = settings.partnerIp
                partnerAddress = settings.partnerAddress
                pairingCode = settings.pairingCode
                isPaired = settings.isPaired
                anniversaryDate = if (settings.anniversaryDate > 0) dateFormatter.format(Date(settings.anniversaryDate)) else ""
                meetingDate = if (settings.meetingDate > 0) dateFormatter.format(Date(settings.meetingDate)) else ""
                isBdsmModeEnabled = settings.isBdsmModeEnabled
                bdsmRole = settings.bdsmRole
                blueskyHandle = settings.blueskyHandle
                blueskyAppPassword = settings.blueskyAppPassword
                partnerBlueskyHandle = settings.partnerBlueskyHandle
                trackingMode = settings.trackingMode
                readReceiptsEnabled = settings.readReceiptsEnabled
                connectionStatus = settings.connectionStatus
                lastConnectionError = settings.lastConnectionError
                myCertFingerprint = settings.myCertFingerprint
                partnerCertFingerprint = settings.partnerCertFingerprint
                showPersistentNotification = settings.showPersistentNotification
                partnerIpInput = settings.partnerIpInput
                pairingCodeInput = settings.pairingCodeInput
                tailscaleAuthKey = settings.tailscaleAuthKey
                tailscaleHostname = settings.tailscaleHostname
            }
        }

        viewModelScope.launch {
            userProfileRepository.getProfile().collectLatest { profile ->
                profile?.let {
                    tailscaleHostname = it.deviceHostname.ifBlank { tailscaleHostname }
                }
            }
        }
    }

    private fun parseDate(dateStr: String): Long {
        return try {
            dateFormatter.parse(dateStr)?.time ?: 0L
        } catch (e: Exception) {
            0L
        }
    }

    fun save() {
        viewModelScope.launch {
            val current = settingsRepository.getSettingsSync() ?: SettingsEntity()
            settingsRepository.updateSettings(current.copy(
                myName = myName,
                myRole = myRole,
                partnerName = partnerName,
                partnerIp = partnerIp,
                partnerAddress = partnerAddress,
                pairingCode = pairingCode,
                isPaired = isPaired,
                anniversaryDate = parseDate(anniversaryDate),
                meetingDate = parseDate(meetingDate),
                isBdsmModeEnabled = isBdsmModeEnabled,
                bdsmRole = bdsmRole,
                blueskyHandle = blueskyHandle,
                blueskyAppPassword = blueskyAppPassword,
                partnerBlueskyHandle = partnerBlueskyHandle,
                trackingMode = trackingMode,
                readReceiptsEnabled = readReceiptsEnabled,
                showPersistentNotification = showPersistentNotification,
                partnerIpInput = partnerIpInput,
                pairingCodeInput = pairingCodeInput,
                tailscaleAuthKey = tailscaleAuthKey,
                tailscaleHostname = tailscaleHostname
            ))
            val profile = userProfileRepository.getProfileSync()
            if (profile != null && tailscaleHostname != profile.deviceHostname) {
                userProfileRepository.saveProfile(profile.copy(
                    deviceHostname = tailscaleHostname,
                    updatedAt = System.currentTimeMillis()
                ))
            }
            showSavedMessage = true
        }
    }

    fun toggleBdsmMode() {
        isBdsmModeEnabled = !isBdsmModeEnabled
        save()
    }

    fun toggleDebugMode() {
        isDebugMode = !isDebugMode
        // Implementation omitted for brevity or matches original
    }

    fun generatePairingCode() {
        pairingCode = SettingsEntity.generatePairingCode()
        save()
    }

    fun generatePairingLink(context: Context): String {
        val myIp = RepositoryProvider.getVpnTunnelManager(context).getTailscaleIp() ?: "0.0.0.0"
        return PairingLinkBuilder.buildUri(pairingCode, myIp, myName, myCertFingerprint)
    }

    fun triggerFullSync() {
        val workRequest = OneTimeWorkRequestBuilder<com.example.lovyn.worker.IntegrityVerificationWorker>()
            .setInputData(workDataOf("force_full" to true))
            .build()
        WorkManager.getInstance(getApplication()).enqueue(workRequest)
    }

    fun onPairingCodeInputChanged(input: String) {
        // Remove all non-alphanumeric
        val clean = input.replace(Regex("[^A-Z0-9]"), "").uppercase()
        
        // Auto-format: LOV-XXX-XXX
        pairingCodeInput = when {
            clean.isEmpty() -> ""
            clean.startsWith("LOV") -> {
                val body = clean.removePrefix("LOV")
                if (body.isEmpty()) "LOV-"
                else if (body.length <= 3) "LOV-$body"
                else if (body.length <= 6) "LOV-${body.substring(0, 3)}-${body.substring(3)}"
                else "LOV-${body.substring(0, 3)}-${body.substring(3, 6)}"
            }
            else -> {
                if (clean.length <= 3) "LOV-$clean"
                else if (clean.length <= 6) "LOV-${clean.substring(0, 3)}-${clean.substring(3)}"
                else "LOV-${clean.substring(0, 3)}-${clean.substring(3, 6)}"
            }
        }
        save()
    }

    fun pairManual(fingerprint: String? = null) {
        if (pairingCodeInput.length >= 11) {
            viewModelScope.launch {
                try {
                    val context = getApplication<Application>()
                    isConnecting = true
                    connectionStatus = "CONNECTING"
                    statusMessage = "Iniciando processo de vinculação..."
                    lastConnectionError = null
                    
                    save()

                    val vpnManager = RepositoryProvider.getVpnTunnelManager(context)
                    val settings = settingsRepository.getSettingsSync()
                    
                    if (settings?.tailscaleAuthKey.isNullOrBlank()) {
                        isConnecting = false
                        connectionStatus = "ERROR"
                        statusMessage = "Erro: Auth Key ausente"
                        lastConnectionError = "Configure sua Auth Key do Tailscale primeiro!"
                        return@launch
                    }

                    if (vpnManager.state.value.status != VpnConnectionStatus.CONNECTED) {
                        statusMessage = "Ativando VPN segura (Tailscale)..."
                        Logger.i(context, "Pairing", "VPN offline. Tentando ativar para pareamento...")
                        val profile = userProfileRepository.getProfileSync()
                        val hostname = profile?.deviceHostname?.takeIf { it.isNotBlank() } ?: settings.tailscaleHostname.ifBlank { settings.pairingCode }
                        vpnManager.connect(settings.tailscaleAuthKey, hostname)
                        
                        var vpnRetries = 0
                        while (vpnManager.state.value.status != VpnConnectionStatus.CONNECTED && vpnRetries < 45) {
                            kotlinx.coroutines.delay(1000)
                            vpnRetries++
                            if (vpnRetries % 5 == 0) statusMessage = "Aguardando VPN... (${vpnRetries}s)"
                        }
                        
                        if (vpnManager.state.value.status != VpnConnectionStatus.CONNECTED) {
                            isConnecting = false
                            connectionStatus = "ERROR"
                            statusMessage = "Erro: VPN não conectou"
                            lastConnectionError = "Não foi possível ativar a VPN segura a tempo."
                            return@launch
                        }
                    }

                    statusMessage = "VPN Conectada. Descobrindo parceiro..."
                    
                    val addresses = mutableListOf<String>()
                    if (partnerIpInput.isNotBlank()) {
                        addresses.add(partnerIpInput)
                    }
                    
                    val cleanCode = pairingCodeInput.lowercase().replace("-", "")
                    if (cleanCode.isNotBlank()) {
                        // T077: Tenta o hostname baseado no código de pareamento (suffix)
                        // mas também o hostname completo se for o caso
                        if (!addresses.contains(cleanCode)) {
                            addresses.add(cleanCode)
                        }
                    }
                    
                    if (settings?.partnerIp?.isNotBlank() == true && !addresses.contains(settings.partnerIp)) {
                        addresses.add(settings.partnerIp)
                    }

                    Logger.i(context, "Pairing", "Iniciando descoberta automática em: $addresses")
                    
                    var success = false
                    for (targetIp in addresses) {
                        try {
                            statusMessage = "Tentando conexão em: $targetIp"
                            HttpClientProvider.resetClient()
                            val tlsManager = RepositoryProvider.getTlsManager(context)
                            val myCertEntity = tlsManager.getOrCreateMyCert()
                            val myCertPem = tlsManager.getMyCertificate()?.let { tlsManager.exportCertToPem(it) }
                            val myIp = RepositoryProvider.getVpnTunnelManager(context).getTailscaleIp()

                            val pairingRequest = com.example.lovyn.data.model.PairingRequest(
                                pairingCode = pairingCodeInput,
                                deviceName = myName,
                                certificatePem = myCertPem,
                                fingerprintSha256 = myCertEntity.fingerprintSha256,
                                tailscaleIp = myIp
                            )

                            val url = "http://$targetIp:10080/pair/request"
                            Logger.i(context, "Pairing", "Tentando pareamento em: $url")

                            val response: PairingResponse = httpClient.post(url) {
                                contentType(ContentType.Application.Json)
                                setBody(pairingRequest)
                                timeout { requestTimeoutMillis = 15000 }
                            }.body()

                            if (response.status == "SUCCESS" && response.pairingToken != null) {
                                statusMessage = "Handshake aceito! Sincronizando certificados..."
                                if (response.certificatePem != null && response.userUuid != null) {
                                    tlsManager.storePartnerCert(response.certificatePem!!, response.userUuid!!)
                                }
                                val finalPartnerAddress = response.tailscaleIp ?: targetIp
                                val current = settingsRepository.getSettingsSync() ?: SettingsEntity()
                                settingsRepository.updateSettings(current.copy(
                                    partnerAddress = finalPartnerAddress,
                                    partnerIp = targetIp,
                                    pairingToken = response.pairingToken,
                                    isPaired = true,
                                    partnerName = response.partnerName ?: partnerName,
                                    partnerUuid = response.userUuid ?: "",
                                    connectionStatus = "CONNECTED",
                                    lastConnectionError = null,
                                    partnerCertFingerprint = fingerprint ?: response.fingerprintSha256
                                ))
                                isPaired = true
                                connectionStatus = "CONNECTED"
                                statusMessage = "Vinculado com sucesso!"
                                triggerFullSync()
                                success = true
                                break
                            }
                        } catch (e: Exception) {
                            Logger.w(context, "Pairing", "Falha ao tentar $targetIp: ${e.message}")
                        }
                    }

                    isConnecting = false
                    if (!success) {
                        connectionStatus = "ERROR"
                        statusMessage = "Parceiro não encontrado"
                        lastConnectionError = "Não foi possível conectar ao parceiro. Verifique se ambos estão com internet e com o Tailscale ativo."
                    }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) {
                        Logger.w(getApplication(), "Pairing", "Processo de pareamento cancelado (Job was cancelled).")
                        // Não mudamos para ERROR se for cancelamento proposital (ex: saída da tela)
                        // mas se persistir, informamos o usuário.
                        statusMessage = "Conexão interrompida. Tente novamente."
                    } else {
                        isConnecting = false
                        connectionStatus = "ERROR"
                        statusMessage = "Erro fatal no pareamento"
                        lastConnectionError = "Erro: ${e.localizedMessage ?: "Falha desconhecida"}"
                        Logger.e(getApplication(), "Pairing", "Exceção no pairManual: ${e.message}")
                    }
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
                    val hostname = if (tailscaleHostname.isBlank()) {
                        generateAndSaveHostname()
                    } else {
                        tailscaleHostname
                    }
                    vpnManager.connect(settings.tailscaleAuthKey, hostname)
                }
            } else {
                vpnManager.disconnect()
            }
        }
    }

    private suspend fun generateAndSaveHostname(): String {
        val sanitized = com.example.lovyn.util.HostnameSanitizer.sanitizeSimple(myName.take(20))
        val tsHostname = if (sanitized.length < 3) com.example.lovyn.util.HostnameSanitizer.generateDefault() else sanitized
        
        val current = settingsRepository.getSettingsSync() ?: com.example.lovyn.data.local.entity.SettingsEntity()
        settingsRepository.updateSettings(current.copy(tailscaleHostname = tsHostname))
        tailscaleHostname = tsHostname

        val profile = userProfileRepository.getProfileSync()
        if (profile != null) {
            userProfileRepository.saveProfile(profile.copy(
                deviceHostname = tsHostname,
                updatedAt = System.currentTimeMillis()
            ))
        }
        return tsHostname
    }
}
