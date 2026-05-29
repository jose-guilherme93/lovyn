package com.example.lovyn.worker

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.model.UserStatus
import com.example.lovyn.data.local.entity.StatusLogEntity
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.flow.firstOrNull

class StatusSyncWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val db = DatabaseProvider.getDatabase(applicationContext)
        val settings = db.settingsDao().getSettings().firstOrNull() ?: return Result.failure()
        
        val batteryStatus: Intent? = IntentFilter(Intent.ACTION_BATTERY_CHANGED).let { filter ->
            applicationContext.registerReceiver(null, filter)
        }
        val batteryLevel = batteryStatus?.let { intent ->
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            (level * 100 / scale.toFloat()).toInt()
        } ?: 0

        val currentStatus = UserStatus(
            batteryLevel = batteryLevel,
            latitude = 0.0,
            longitude = 0.0,
            lastUpdated = System.currentTimeMillis()
        )

        db.statusLogDao().insertLog(StatusLogEntity(
            userId = "me",
            batteryLevel = currentStatus.batteryLevel,
            latitude = currentStatus.latitude,
            longitude = currentStatus.longitude
        ))

        val oneMonthAgo = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000)
        db.statusLogDao().deleteOldLogs(oneMonthAgo)

        val addresses = listOfNotNull(
            settings.partnerIp.takeIf { it.isNotBlank() },
            settings.partnerAddress.takeIf { it.isNotBlank() }
        ).distinct()

        if (addresses.isNotEmpty()) {
            val client = HttpClient { 
                install(ContentNegotiation) { json() }
            }
            try {
                var updateSuccess = false
                for (address in addresses) {
                    try {
                        val response = client.post("http://$address:8080/status_update") {
                            contentType(ContentType.Application.Json)
                            setBody(currentStatus)
                        }
                        if (response.status == HttpStatusCode.OK) {
                            updateSuccess = true
                            db.settingsDao().updateLastSeen(System.currentTimeMillis())
                            break
                        }
                    } catch (e: Exception) {
                        // Tentar próximo
                    }
                }
                if (!updateSuccess) return Result.retry()
            } catch (e: Exception) {
                return Result.retry()
            } finally {
                client.close()
            }
        }

        return Result.success()
    }
}
