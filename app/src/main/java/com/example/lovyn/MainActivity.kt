package com.example.lovyn

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.lovyn.sync.LovynSyncServer
import com.example.lovyn.ui.MainScreen
import com.example.lovyn.ui.theme.LovynTheme
import com.example.lovyn.util.Logger
import com.example.lovyn.util.PermissionUtils
import com.example.lovyn.worker.SystemLogWorker
import com.example.lovyn.worker.BackupWorker
import androidx.work.*
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.view.WindowCompat
import java.util.concurrent.TimeUnit

import androidx.activity.enableEdgeToEdge
import androidx.core.app.NotificationCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.widget.Toast
import android.net.Uri
import android.content.Intent
import com.example.lovyn.util.StickerManager

class MainActivity : ComponentActivity() {
    private lateinit var backgroundLocationLauncher: androidx.activity.result.ActivityResultLauncher<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Logger.system(this, "App criado (onCreate)")
        
        createNotificationChannel()
        
        lifecycleScope.launch(Dispatchers.IO) {
            scheduleSystemLogs()
            scheduleAutoBackup()
            scheduleLocationSync()
        }

        // Garante que o app lide com o teclado de forma nativa no Android 15
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // Iniciar o serviço de sincronização respeitando as configurações
        lifecycleScope.launch {
            val settingsRepo = com.example.lovyn.data.repository.RepositoryProvider.getSettingsRepository(applicationContext)
            val settings = settingsRepo.getSettingsSync()
            val serviceIntent = Intent(this@MainActivity, com.example.lovyn.sync.ConnectivityService::class.java)
            
            if (settings?.showPersistentNotification == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }
            } else {
                // Se desativado, inicia como serviço normal (será encerrado pelo sistema se o app for morto)
                try {
                    startService(serviceIntent)
                } catch (e: Exception) {
                    // Se falhar (ex: Android 12+ restrições de background), tentamos foreground como fallback
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        startForegroundService(serviceIntent)
                    }
                }
            }
        }

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val requestPermissionLauncher = registerForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
            ) { isGranted: Boolean ->
                // Permissão tratada
            }
            requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        backgroundLocationLauncher = registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            if (!isGranted && !PermissionUtils.hasBackgroundLocationPermission(this)) {
                Logger.system(this, "Permissão de localização em segundo plano não concedida")
            }
        }

        // Solicitar permissões de localização antecipadamente
        val locationPermissionLauncher = registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            val fineGranted = permissions.getOrDefault(android.Manifest.permission.ACCESS_FINE_LOCATION, false)
            val coarseGranted = permissions.getOrDefault(android.Manifest.permission.ACCESS_COARSE_LOCATION, false)
            
            if (fineGranted || coarseGranted) {
                // Se concedeu a básica, verificar background
                if (!PermissionUtils.hasBackgroundLocationPermission(this)) {
                    showBackgroundPermissionNotification()
                }
            }
        }
        
        locationPermissionLauncher.launch(arrayOf(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        ))

        handleIntent(intent)

        setContent {
            LovynTheme {
                MainScreen()
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: android.content.Intent?) {
        if (intent == null) return

        if (intent.getBooleanExtra("request_background_location", false) == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !PermissionUtils.hasBackgroundLocationPermission(this)) {
                backgroundLocationLauncher.launch(android.Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
        }

        // Handle Sticker Import from other apps
        val action = intent.action
        val type = intent.type
        if ((Intent.ACTION_SEND == action || Intent.ACTION_SEND_MULTIPLE == action) && type != null) {
            if (type.startsWith("image/webp") || type.startsWith("image/png")) {
                handleStickerImportIntent(intent)
            }
        }
    }

    private fun handleStickerImportIntent(intent: Intent) {
        val uris = mutableListOf<Uri>()
        if (Intent.ACTION_SEND == intent.action) {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { uris.add(it) }
        } else if (Intent.ACTION_SEND_MULTIPLE == intent.action) {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.let { uris.addAll(it) }
        }

        if (uris.isNotEmpty()) {
            lifecycleScope.launch(Dispatchers.IO) {
                val imported = StickerManager.importStickers(this@MainActivity, uris)
                withContext(Dispatchers.Main) {
                    if (imported.isNotEmpty()) {
                        Toast.makeText(this@MainActivity, "${imported.size} figurinhas adicionadas à sua coleção!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Avisos do Sistema"
            val descriptionText = "Notificações importantes sobre o funcionamento do app"
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel("system_alerts", name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)

            // Delivery Failures Channel
            val deliveryChannel = NotificationChannel(
                "delivery_failures",
                "Falhas de Entrega",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificações quando uma mensagem não pôde ser entregue"
            }
            notificationManager.createNotificationChannel(deliveryChannel)
        }
    }

    private fun showBackgroundPermissionNotification() {
        val intent = android.content.Intent(this, MainActivity::class.java).apply {
            putExtra("request_background_location", true)
            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = android.app.PendingIntent.getActivity(
            this, 0, intent,
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(this, "system_alerts")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Localização Necessária")
            .setContentText("Para que seu parceiro veja sua localização, mude para 'Permitir o tempo todo' nas configurações.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(1001, builder.build())
    }

    private fun scheduleSystemLogs() {
        val workRequest = PeriodicWorkRequestBuilder<SystemLogWorker>(1, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiresDeviceIdle(false).build())
            .build()
        
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "system_logs",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }

    private fun scheduleAutoBackup() {
        val workRequest = PeriodicWorkRequestBuilder<BackupWorker>(24, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresBatteryNotLow(true)
                .build())
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "auto_backup",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }

    private fun scheduleLocationSync() {
        val workRequest = PeriodicWorkRequestBuilder<com.example.lovyn.worker.LocationSyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build())
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "location_sync",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }

    override fun onStart() {
        super.onStart()
        Logger.system(this, "App em primeiro plano (onStart)")
        LovynSyncServer.isAppActive = true
        LovynSyncServer.lastUserActivity = System.currentTimeMillis()
    }

    override fun onStop() {
        super.onStop()
        Logger.system(this, "App em segundo plano (onStop)")
        LovynSyncServer.isAppActive = false
        LovynSyncServer.lastUserActivity = System.currentTimeMillis()
    }

    override fun onDestroy() {
        super.onDestroy()
        // Não paramos mais o servidor aqui, ele roda no ConnectivityService
    }
}
