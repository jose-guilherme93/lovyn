package com.example.lovyn

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.lovyn.sync.LovynSyncServer
import com.example.lovyn.ui.MainScreen
import com.example.lovyn.ui.theme.LovynTheme

import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        
        // Garante que o app lide com o teclado de forma nativa no Android 15
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // Iniciar o serviço em primeiro plano para garantir sincronização em background
        val serviceIntent = android.content.Intent(this, com.example.lovyn.sync.ConnectivityService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val requestPermissionLauncher = registerForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
            ) { isGranted: Boolean ->
                // Permissão tratada
            }
            requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            LovynTheme {
                MainScreen()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // Não paramos mais o servidor aqui, ele roda no ConnectivityService
    }
}
