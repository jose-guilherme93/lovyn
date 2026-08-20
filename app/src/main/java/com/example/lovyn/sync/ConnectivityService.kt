package com.example.lovyn.sync

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.lovyn.R
import com.example.lovyn.di.AppModule
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.util.Logger
import android.content.pm.ServiceInfo
import kotlinx.coroutines.*

class ConnectivityService : Service() {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val channelId = "lovyn_sync_channel"
    private var wakeLock: android.os.PowerManager.WakeLock? = null
    private var wifiLock: android.net.wifi.WifiManager.WifiLock? = null
    private lateinit var vpnTunnelManager: VpnTunnelManager

    override fun onCreate() {
        super.onCreate()
        
        vpnTunnelManager = RepositoryProvider.getVpnTunnelManager(applicationContext)

        scope.launch {
            val settingsRepo = RepositoryProvider.getSettingsRepository(applicationContext)
            val settings = settingsRepo.getSettingsSync()
            
            // T077: startForeground MUST be called if enabled.
            // On Android 12+, if the app is in background and this service is started, it MUST be foreground.
            // But since it's usually started from MainActivity, we can respect the user's choice.
            if (settings?.showPersistentNotification == true) {
                withContext(Dispatchers.Main) {
                    startForegroundCompat()
                }
            } else {
                // If disabled, we still might need to call it to avoid crash if started via startForegroundService
                // but we'll try to rely on startService from MainActivity
            }

            try {
                val powerManager = getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
                wakeLock = powerManager.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "Lovyn::SyncWakeLock").apply {
                    acquire()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            try {
                val wifiManager = applicationContext.getSystemService(android.content.Context.WIFI_SERVICE) as android.net.wifi.WifiManager
                wifiLock = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    wifiManager.createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF, "Lovyn::SyncWifiLock")
                } else {
                    @Suppress("DEPRECATION")
                    wifiManager.createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL, "Lovyn::SyncWifiLock")
                }.apply {
                    acquire()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            val appModule = AppModule(applicationContext)
            LovynSyncServer.widgetUpdater = appModule.widgetUpdater

            // LovynSyncServer.start launches its own background coroutine internally
            LovynSyncServer.start(applicationContext)
        }
    }



    private fun startForegroundCompat() {
        createNotificationChannel()
        try {
            val notification = createNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(1, notification)
            }
            Logger.i(this, "SYNC", "Service started in foreground.")
        } catch (e: Exception) {
            Logger.e(this, "SYNC", "Failed to start foreground service: ${e.message}")
            // Fallback for older versions or if it fails
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
               try { startForeground(1, createNotification()) } catch(e2: Exception) {}
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Lovyn Sync Service",
                NotificationManager.IMPORTANCE_MIN
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): android.app.Notification {
        return NotificationCompat.Builder(this, channelId)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setCategory(android.app.Notification.CATEGORY_SERVICE)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Start VPN tunnel if auto-connect is enabled (default false)
        scope.launch {
            // Ensure vpnTunnelManager is initialized
            if (!::vpnTunnelManager.isInitialized) {
                vpnTunnelManager = RepositoryProvider.getVpnTunnelManager(applicationContext)
            }
            
            val settingsRepo = RepositoryProvider.getSettingsRepository(applicationContext)
            val settings = settingsRepo.getSettingsSync() ?: return@launch
            
            if (settings.showPersistentNotification) {
                withContext(Dispatchers.Main) {
                    startForegroundCompat()
                }
            }
            
            // T077: Só tenta conectar se não estiver já conectado ou conectando
            val currentState = vpnTunnelManager.state.value.status
            if (settings.vpnAutoConnect && settings.tailscaleAuthKey.isNotBlank() && 
                currentState == VpnConnectionStatus.DISCONNECTED) {
                val hostname = settings.tailscaleHostname.ifBlank { settings.pairingCode }
                vpnTunnelManager.connect(settings.tailscaleAuthKey, hostname)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
            if (wifiLock?.isHeld == true) wifiLock?.release()
            vpnTunnelManager.disconnect()
            vpnTunnelManager.stop()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        LovynSyncServer.stop()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}