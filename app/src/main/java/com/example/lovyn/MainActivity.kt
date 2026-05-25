package com.example.lovyn

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.lovyn.sync.LovynSyncServer
import com.example.lovyn.ui.MainScreen
import com.example.lovyn.ui.theme.LovynTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            LovynSyncServer.start(applicationContext)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        setContent {
            LovynTheme {
                MainScreen()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            LovynSyncServer.stop()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
