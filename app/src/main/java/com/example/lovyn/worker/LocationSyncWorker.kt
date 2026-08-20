package com.example.lovyn.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.model.UserStatus
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.util.Logger
import kotlinx.coroutines.flow.firstOrNull

class LocationSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val db = DatabaseProvider.getDatabase(applicationContext)
        val settingsDao = db.settingsDao()
        val statusLogDao = db.statusLogDao()
        val userRepository = RepositoryProvider.getUserRepository(applicationContext)

        val settings = settingsDao.getSettings().firstOrNull() ?: return Result.success()
        val ip = settings.partnerAddress.ifBlank { settings.partnerIp }
        if (ip.isBlank()) return Result.success()

        // Get unsynced logs or just the latest if we are doing periodic sync
        // For simplicity in this foundational phase, we'll sync the last 10 logs
        // This will be refined in Phase 5 (US3)
        val logs = statusLogDao.getLogsForUserSync("me", settings.lastSyncTimestamp)
        if (logs.isEmpty()) return Result.success()

        val statuses = logs.map { log ->
            UserStatus(
                latitude = log.latitude,
                longitude = log.longitude,
                batteryLevel = log.batteryLevel,
                lastUpdated = log.timestamp,
                locationArrivalTime = log.arrivalTime
            )
        }

        Logger.loc(applicationContext, "LocationSyncWorker: Sincronizando ${statuses.size} localizações")
        val success = userRepository.updateStatusBatch(ip, statuses)

        return if (success) {
            val lastTimestamp = logs.maxOf { it.timestamp }
            settingsDao.updateSettings(settings.copy(lastSyncTimestamp = lastTimestamp))
            Result.success()
        } else {
            Result.retry()
        }
    }
}
