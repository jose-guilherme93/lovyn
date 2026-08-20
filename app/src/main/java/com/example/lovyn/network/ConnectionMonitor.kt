package com.example.lovyn.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.sync.VpnConnectionStatus
import com.example.lovyn.sync.VpnTunnelManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

enum class ConnectionQuality {
    CONNECTED_STABLE,
    CONNECTED_UNSTABLE,
    CONNECTING,
    OFFLINE,
    ERROR
}

class ConnectionMonitor private constructor(private val context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val scope = CoroutineScope(Dispatchers.IO)

    private val _connectionQuality = MutableStateFlow(ConnectionQuality.OFFLINE)
    val connectionQuality: StateFlow<ConnectionQuality> = _connectionQuality.asStateFlow()

    // T069: Expose VPN tunnel status
    private val _vpnStatus = MutableStateFlow<VpnConnectionStatus?>(null)
    val vpnStatus: StateFlow<VpnConnectionStatus?> = _vpnStatus.asStateFlow()

    // T069: Expose TLS handshake status
    private val _tlsHandshakeStatus = MutableStateFlow<TlsHandshakeStatus>(TlsHandshakeStatus.UNKNOWN)
    val tlsHandshakeStatus: StateFlow<TlsHandshakeStatus> = _tlsHandshakeStatus.asStateFlow()

    private val _syncResults = ArrayDeque<Boolean>(5)
    private var lastNetworkType: Int? = null
    private var vpnManager: VpnTunnelManager? = null

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            scope.launch {
                _connectionQuality.value = when {
                    _syncResults.size >= 5 && _syncResults.count { it } < 3 -> ConnectionQuality.CONNECTED_UNSTABLE
                    else -> ConnectionQuality.CONNECTING
                }
                val settings = com.example.lovyn.data.repository.RepositoryProvider.getSettingsRepository(context).getSettingsSync()
                if (settings?.vpnAutoConnect != false && settings?.tailscaleAuthKey?.isNotBlank() == true) {
                    val profile = com.example.lovyn.data.repository.RepositoryProvider.getUserProfileRepository(context).getProfileSync()
                    val hostname = profile?.deviceHostname?.takeIf { it.isNotBlank() } ?: settings.tailscaleHostname.ifBlank { settings.pairingCode }
                    com.example.lovyn.data.repository.RepositoryProvider.getVpnTunnelManager(context).connect(
                        settings.tailscaleAuthKey, hostname
                    )
                }
            }
        }

        override fun onLost(network: Network) {
            scope.launch {
                _connectionQuality.value = ConnectionQuality.OFFLINE
                _vpnStatus.value = VpnConnectionStatus.DISCONNECTED
                updateSettingsDisconnected()
            }
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val currentType = when {
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkCapabilities.TRANSPORT_WIFI
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkCapabilities.TRANSPORT_CELLULAR
                else -> -1
            }

            scope.launch {
                if (!hasInternet) {
                    _connectionQuality.value = ConnectionQuality.OFFLINE
                    _vpnStatus.value = VpnConnectionStatus.DISCONNECTED
                    updateSettingsDisconnected()
                } else {
                    if (lastNetworkType != null && lastNetworkType != currentType && currentType != -1) {
                        val settings = com.example.lovyn.data.repository.RepositoryProvider.getSettingsRepository(context).getSettingsSync()
                        if (settings?.tailscaleAuthKey?.isNotBlank() == true) {
                            val profile = com.example.lovyn.data.repository.RepositoryProvider.getUserProfileRepository(context).getProfileSync()
                            val hostname = profile?.deviceHostname?.takeIf { it.isNotBlank() } ?: settings.tailscaleHostname.ifBlank { settings.pairingCode }
                            com.example.lovyn.data.repository.RepositoryProvider.getVpnTunnelManager(context).connect(
                                settings.tailscaleAuthKey, hostname
                            )
                        }
                    }

                    if (_connectionQuality.value == ConnectionQuality.OFFLINE || _connectionQuality.value == ConnectionQuality.CONNECTING) {
                        _connectionQuality.value = when {
                            _syncResults.size >= 5 && _syncResults.count { it } < 3 -> ConnectionQuality.CONNECTED_UNSTABLE
                            else -> ConnectionQuality.CONNECTED_STABLE
                        }
                    }
                }
                lastNetworkType = currentType
            }
        }
    }

    init {
        connectivityManager?.let { cm ->
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, networkCallback)

            val activeNetwork = cm.activeNetwork
            val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
            _connectionQuality.value = if (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true) {
                ConnectionQuality.CONNECTED_STABLE
            } else {
                ConnectionQuality.OFFLINE
            }
        }

        // Observe VPN status
        vpnManager = com.example.lovyn.data.repository.RepositoryProvider.getVpnTunnelManager(context)
        scope.launch {
            vpnManager?.state?.collect { state ->
                _vpnStatus.value = state.status
            }
        }
    }

    // T069: Update TLS handshake status
    fun updateTlsHandshakeStatus(status: TlsHandshakeStatus) {
        _tlsHandshakeStatus.value = status
    }

    fun recordSyncSuccess() {
        _syncResults.addLast(true)
        if (_syncResults.size > 5) _syncResults.removeFirst()
        if (_connectionQuality.value == ConnectionQuality.CONNECTED_UNSTABLE) {
            _connectionQuality.value = ConnectionQuality.CONNECTED_STABLE
        }
    }

    fun recordSyncFailure() {
        _syncResults.addLast(false)
        if (_syncResults.size > 5) _syncResults.removeFirst()
        if (_syncResults.count { it } < 3 && _connectionQuality.value != ConnectionQuality.OFFLINE) {
            _connectionQuality.value = ConnectionQuality.CONNECTED_UNSTABLE
        }
    }

    fun forceCheck(): ConnectionQuality {
        val quality = connectivityManager?.let { cm ->
            val active = cm.activeNetwork
            val caps = active?.let { cm.getNetworkCapabilities(it) }
            if (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true) {
                when {
                    _syncResults.size >= 5 && _syncResults.count { it } < 3 -> ConnectionQuality.CONNECTED_UNSTABLE
                    else -> ConnectionQuality.CONNECTED_STABLE
                }
            } else {
                ConnectionQuality.OFFLINE
            }
        } ?: ConnectionQuality.OFFLINE
        _connectionQuality.value = quality
        return quality
    }

    private fun updateSettingsDisconnected() {
        scope.launch {
            try {
                val db = DatabaseProvider.getDatabase(context)
                val settings = db.settingsDao().getSettings().firstOrNull() ?: return@launch
                if (settings.connectionStatus != "DISCONNECTED") {
                    db.settingsDao().updateSettings(settings.copy(connectionStatus = "DISCONNECTED"))
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: ConnectionMonitor? = null

        fun getInstance(context: Context): ConnectionMonitor {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ConnectionMonitor(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}

// T069: TLS handshake status enum
enum class TlsHandshakeStatus {
    UNKNOWN,
    SUCCESS,
    FAILED_MISMATCH,
    FAILED_EXPIRED,
    FAILED_OTHER
}
