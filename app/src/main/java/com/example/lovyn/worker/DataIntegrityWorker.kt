package com.example.lovyn.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.SettingsEntity
import com.example.lovyn.data.model.SyncDataPayload
import com.example.lovyn.data.model.SyncManifest
import com.example.lovyn.util.Logger
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class DataIntegrityWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {

    private val client = HttpClient {
        install(ContentNegotiation) {
            json(Json { 
                ignoreUnknownKeys = true 
            })
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val db = DatabaseProvider.getDatabase(applicationContext)
        val settings = db.settingsDao().getSettingsSync() ?: return@withContext Result.failure()

        if (!settings.isPairingAuthorized) return@withContext Result.success()

        val partnerIp = settings.partnerAddress.ifBlank { settings.partnerIp }
        if (partnerIp.isBlank()) return@withContext Result.retry()

        try {
            // 1. Fetch Partner Manifest
            val partnerManifest: SyncManifest = client.get("http://$partnerIp:8080/sync/manifest") {
                header("X-Pairing-Token", settings.pairingToken)
            }.body()

            val myLastSync = settings.lastSyncTimestamp
            
            // 2. Determine if we need to pull
            val partnerMaxUpdate = maxOf(partnerManifest.lastMessageUpdate, partnerManifest.lastFeedUpdate, partnerManifest.lastCalendarUpdate)
            
            if (partnerMaxUpdate > myLastSync) {
                Logger.loc(applicationContext, "Puxando dados do parceiro desde $myLastSync")
                
                // 3. Pull Data
                val payload: SyncDataPayload = client.get("http://$partnerIp:8080/sync/data?since=$myLastSync") {
                    header("X-Pairing-Token", settings.pairingToken)
                }.body()

                // 4. Integrate Data (Upsert)
                payload.messages.forEach { db.messageDao().insertMessage(it) }
                payload.feedPosts.forEach { db.feedPostDao().insertPost(it) }
                payload.calendarTasks.forEach { db.calendarTaskDao().insertTask(it) }
                
                // Update our last sync timestamp
                db.settingsDao().updateLastSync(partnerMaxUpdate)
            }

            // 5. Check if we need to push (handled by existing workers mostly, 
            // but we could also check for unsynced local data here if needed)

            Result.success()
        } catch (e: Exception) {
            android.util.Log.e("DataIntegrityWorker", "Erro na sincronização delta", e)
            Result.retry()
        } finally {
            client.close()
        }
    }
}
