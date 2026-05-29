package com.example.lovyn

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.lovyn.worker.StatusSyncWorker
import java.util.concurrent.TimeUnit

class LovynApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            // O serviço é iniciado na MainActivity para garantir o contexto e permissões
            setupStatusSync()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun setupStatusSync() {
        val workRequest = PeriodicWorkRequestBuilder<StatusSyncWorker>(15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "status_sync",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }
}
