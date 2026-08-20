package com.example.lovyn.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.lovyn.util.Logger
import tsnetlib.Tsnetlib
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

enum class VpnConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

data class VpnConnectionState(
    val status: VpnConnectionStatus = VpnConnectionStatus.DISCONNECTED,
    val localIp: String? = null,
    val dnsName: String? = null,
    val lastError: String? = null,
    val retryCount: Int = 0,
    val connectedSince: Long? = null
)

class VpnTunnelManager(private val context: Context) {
    private val _state = MutableStateFlow(VpnConnectionState())
    val state = _state.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var connectionJob: Job? = null
    private var monitorJob: Job? = null
    
    private var lastAuthKey: String? = null
    private var lastHostname: String? = null
    private var lastPersistedStatus: VpnConnectionStatus? = null

    fun connect(authKey: String, hostname: String) {
        if (authKey.isBlank()) {
            Logger.e(context, "TSNET", "AuthKey vazia. Não é possível iniciar tsnet.")
            _state.value = _state.value.copy(
                status = VpnConnectionStatus.ERROR,
                lastError = "AuthKey is empty"
            )
            persistConnectionEvent(VpnConnectionStatus.ERROR, "AuthKey is empty")
            return
        }

        // T077: Clean hostname for Tailscale (must be lowercase, no spaces, only alphanumeric and hyphens)
        val cleanHostname = hostname.lowercase()
            .replace(Regex("[^a-z0-9-]"), "-")
            .trim('-')

        // US: Evita reconectar se já estiver conectado ou conectando com os mesmos parâmetros
        if ((state.value.status == VpnConnectionStatus.CONNECTED || state.value.status == VpnConnectionStatus.CONNECTING) &&
            authKey == lastAuthKey && cleanHostname == lastHostname) {
            Logger.i(context, "TSNET", "Já está em processo de conexão ou conectado com os mesmos parâmetros. Ignorando chamada redundante.")
            return
        }

        lastAuthKey = authKey
        lastHostname = cleanHostname

        Logger.i(context, "TSNET", "Iniciando Tailscale embarcado com hostname: $cleanHostname")
        connectionJob?.cancel()
        connectionJob = scope.launch {
            try {
                // Pequeno atraso para garantir que as configurações foram persistidas
                delay(500)
                _state.value = _state.value.copy(status = VpnConnectionStatus.CONNECTING)
                persistConnectionEvent(VpnConnectionStatus.CONNECTING)
                
                val tsDir = File(context.filesDir, "tsnet").apply { 
                    if (!exists()) mkdirs() 
                }
                Logger.i(context, "TSNET", "Diretório tsnet: ${tsDir.absolutePath} (writable: ${tsDir.canWrite()})")
                
                withContext(Dispatchers.IO) {
                    try {
                        Logger.i(context, "TSNET", "Chamando Tsnetlib.start... (AuthKey: ${authKey.take(8)}...)")
                        Tsnetlib.start(tsDir.absolutePath, cleanHostname, authKey)
                        // T077: Chamada explícita para forçar o srv.Up() se necessário
                        Tsnetlib.bringUp()
                    } catch (e: Exception) {
                        Logger.e(context, "TSNET", "Falha crítica no Tsnetlib.start: ${e.message}")
                        throw e
                    }
                }

                // Monitorar até obter IP. GetIP() chama srv.Up() internamente no Go.
                var retries = 0
                val timeoutSeconds = 120 // Aumentado para 120s para conexões lentas
                Logger.i(context, "TSNET", "Iniciando monitoramento de IP do Tailscale...")
                
                while (retries < timeoutSeconds) {
                    val ip = Tsnetlib.getIP()
                    val dns = Tsnetlib.getDNSName()
                    
                    if (!ip.isNullOrBlank()) {
                        Logger.i(context, "TSNET", "Tailscale conectado com sucesso! IP: $ip, DNS: $dns")
                        
                        // T077: Iniciar proxies para o servidor Ktor local
                        // Proxy Tailscale:10080 -> Local:8080 (Pairing)
                        // Proxy Tailscale:10443 -> Local:8443 (Sync/HTTPS)
                        try {
                            Tsnetlib.proxy(10080, "127.0.0.1:8080")
                            Tsnetlib.proxy(10443, "127.0.0.1:8443")
                            Logger.i(context, "TSNET", "Proxies tsnet iniciados (10080->8080, 10443->8443)")
                        } catch (e: Exception) {
                            Logger.e(context, "TSNET", "Erro ao iniciar proxies: ${e.message}")
                        }

                        _state.value = VpnConnectionState(
                            status = VpnConnectionStatus.CONNECTED,
                            localIp = ip,
                            dnsName = dns,
                            connectedSince = System.currentTimeMillis()
                        )
                        persistConnectionEvent(VpnConnectionStatus.CONNECTED)
                        startMonitoring()
                        return@launch
                    }
                    
                    delay(1000)
                    retries++
                    if (retries % 5 == 0) {
                        Logger.i(context, "TSNET", "Aguardando conexão Tailscale... ($retries s)")
                    }
                }

                Logger.e(context, "TSNET", "Timeout ao aguardar IP do Tailscale.")
                _state.value = _state.value.copy(
                    status = VpnConnectionStatus.ERROR,
                    lastError = "Connection timeout"
                )
                persistConnectionEvent(VpnConnectionStatus.ERROR, "Connection timeout")
            } catch (e: Exception) {
                Logger.e(context, "TSNET", "Erro ao iniciar tsnet: ${e.message}")
                _state.value = _state.value.copy(
                    status = VpnConnectionStatus.ERROR,
                    lastError = e.message
                )
                persistConnectionEvent(VpnConnectionStatus.ERROR, e.message)
            }
        }
    }

    fun disconnect() {
        Logger.i(context, "TSNET", "Encerrando Tailscale...")
        connectionJob?.cancel()
        monitorJob?.cancel()
        scope.launch {
            try {
                Tsnetlib.stop()
                _state.value = VpnConnectionState(status = VpnConnectionStatus.DISCONNECTED)
                persistConnectionEvent(VpnConnectionStatus.DISCONNECTED)
                Logger.i(context, "TSNET", "Tailscale encerrado.")
            } catch (e: Exception) {
                Logger.e(context, "TSNET", "Erro ao parar tsnet: ${e.message}")
            }
        }
    }

    private fun startMonitoring() {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            while (isActive) {
                val ip = Tsnetlib.getIP()
                val dns = Tsnetlib.getDNSName()
                val currentState = _state.value
                
                if (!ip.isNullOrBlank() && currentState.status != VpnConnectionStatus.CONNECTED) {
                    _state.value = currentState.copy(
                        status = VpnConnectionStatus.CONNECTED,
                        localIp = ip,
                        dnsName = dns,
                        connectedSince = currentState.connectedSince ?: System.currentTimeMillis()
                    )
                    persistConnectionEvent(VpnConnectionStatus.CONNECTED)
                } else if (ip.isNullOrBlank() && currentState.status == VpnConnectionStatus.CONNECTED) {
                    Logger.w(context, "TSNET", "Monitor: IP Tailscale perdido.")
                    _state.value = currentState.copy(
                        status = VpnConnectionStatus.DISCONNECTED,
                        localIp = null,
                        dnsName = null
                    )
                    persistConnectionEvent(VpnConnectionStatus.DISCONNECTED)
                }
                delay(10000)
            }
        }
    }

    private fun persistConnectionEvent(newStatus: VpnConnectionStatus, error: String? = null) {
        if (newStatus == lastPersistedStatus) return
        lastPersistedStatus = newStatus
        scope.launch {
            try {
                val settingsRepo = com.example.lovyn.data.repository.RepositoryProvider.getSettingsRepository(context)
                val settings = settingsRepo.getSettingsSync() ?: return@launch
                val history = mutableListOf<String>()
                val currentJson = settings.connectionHistory
                if (currentJson.isNotBlank() && currentJson != "[]") {
                    try {
                        val json = org.json.JSONArray(currentJson)
                        for (i in 0 until json.length()) {
                            history.add(json.getJSONObject(i).toString())
                        }
                    } catch (_: Exception) {}
                }
                val entry = org.json.JSONObject().apply {
                    put("status", newStatus.name)
                    put("timestamp", System.currentTimeMillis())
                    if (error != null) put("error", error)
                }
                history.add(entry.toString())
                if (history.size > 10) {
                    val excess = history.size - 10
                    repeat(excess) { if (history.isNotEmpty()) history.removeFirst() }
                }
                val arr = org.json.JSONArray(history.toTypedArray())
                settingsRepo.updateSettings(settings.copy(connectionHistory = arr.toString()))
            } catch (_: Exception) {}
        }
    }

    fun getTailscaleIp(): String? {
        val ip = Tsnetlib.getIP()
        return if (ip.isNullOrBlank()) null else ip
    }

    fun getTailscaleDnsName(): String? {
        val dns = Tsnetlib.getDNSName()
        return if (dns.isNullOrBlank()) null else dns
    }

    fun isTailscaleInstalled(): Boolean = true // Always true because it's embedded

    fun openTailscaleInPlayStore() {}
    fun launchTailscaleApp() {}
    
    fun stop() {
        disconnect()
        scope.cancel()
    }
}
