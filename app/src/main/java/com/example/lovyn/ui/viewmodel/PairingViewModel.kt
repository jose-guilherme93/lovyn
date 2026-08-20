package com.example.lovyn.ui.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.model.PairingRequest
import com.example.lovyn.data.model.PairingResponse
import com.example.lovyn.di.AppModule
import com.example.lovyn.network.HttpClientProvider
import com.example.lovyn.util.Logger
import com.example.lovyn.data.repository.RepositoryProvider
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.NetworkInterface

class PairingViewModel(application: Application) : AndroidViewModel(application) {
    private val httpClient by lazy { HttpClientProvider.getClient(application) }
    private val settingsRepository = RepositoryProvider.getSettingsRepository(application)
    private val tlsManager = RepositoryProvider.getTlsManager(application)
    
    var connectionStatus by mutableStateOf("IDLE")
    var lastError by mutableStateOf<String?>(null)

    fun pairWithCode(code: String) {
        viewModelScope.launch {
            connectionStatus = "DISCOVERING"
            lastError = null
            
            // 1. Try Local Network Discovery
            val localIp = findPartnerInLocalNetwork(code)
            if (localIp != null) {
                executePairing(code, localIp)
                return@launch
            }
            
            // 2. Try Last Known IP
            val settings = settingsRepository.getSettingsSync()
            if (settings?.partnerIp?.isNotBlank() == true) {
                if (executePairing(code, settings.partnerIp)) return@launch
            }

            // 3. Fallback/Error
            connectionStatus = "ERROR"
            lastError = "Não foi possível encontrar o parceiro. Verifique se ambos estão na mesma rede ou com VPN ativa."
        }
    }

    private suspend fun findPartnerInLocalNetwork(code: String): String? = withContext(Dispatchers.IO) {
        // Simple scan of local subnet (e.g., 192.168.1.x)
        // In a real app, use NSD (Network Service Discovery) or mDNS
        // For now, return null to fallback or implement a basic scan if possible
        null
    }

    private suspend fun executePairing(code: String, ip: String): Boolean {
        return try {
            connectionStatus = "PAIRING"
            val context = getApplication<Application>()
            val current = settingsRepository.getSettingsSync() ?: com.example.lovyn.data.local.entity.SettingsEntity()
            
            val myCertEntity = tlsManager.getOrCreateMyCert()
            val myCertX509 = tlsManager.getMyCertificate()
            val myCertPem = myCertX509?.let { tlsManager.exportCertToPem(it) }
            val myIp = RepositoryProvider.getVpnTunnelManager(context).getTailscaleIp()

            val request = PairingRequest(
                pairingCode = code,
                deviceName = current.myName,
                userUuid = current.myUuid,
                certificatePem = myCertPem,
                fingerprintSha256 = myCertEntity.fingerprintSha256,
                tailscaleIp = myIp
            )

            val response: PairingResponse = httpClient.post("https://$ip:10443/pair/request") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.body()

            if (response.status == "SUCCESS" && response.pairingToken != null) {
                val finalIp = response.tailscaleIp ?: ip
                settingsRepository.updateSettings(current.copy(
                    partnerAddress = finalIp,
                    partnerIp = ip,
                    pairingToken = response.pairingToken,
                    isPaired = true,
                    partnerName = response.partnerName ?: "Parceiro",
                    partnerUuid = response.userUuid ?: "",
                    connectionStatus = "CONNECTED"
                ))
                connectionStatus = "SUCCESS"
                true
            } else {
                lastError = "Código inválido ou erro no parceiro"
                connectionStatus = "ERROR"
                false
            }
        } catch (e: Exception) {
            lastError = e.localizedMessage
            connectionStatus = "ERROR"
            false
        }
    }
}
