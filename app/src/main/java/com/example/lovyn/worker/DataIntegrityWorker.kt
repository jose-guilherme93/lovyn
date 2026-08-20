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
import java.io.File
import com.example.lovyn.worker.MediaSyncWorker

class DataIntegrityWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {

    private val client = com.example.lovyn.network.HttpClientProvider.getClient(appContext)

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val forceFull = inputData.getBoolean("force_full", false)
        val db = DatabaseProvider.getDatabase(applicationContext)
        val settings = db.settingsDao().getSettingsSync() ?: return@withContext Result.failure()

        // Se o IP estiver presente, permitimos o worker rodar
        val partnerIp = settings.partnerAddress.ifBlank { settings.partnerIp }
        if (partnerIp.isBlank()) return@withContext Result.success()

        try {
            val tokenToUse = settings.pairingToken ?: return@withContext Result.failure()

            // 1. Fetch Partner Manifest
            val partnerManifest: SyncManifest = client.get("https://$partnerIp:8443/sync/manifest") {
                header("X-Pairing-Token", tokenToUse)
            }.body()

            val myLastSync = if (forceFull) 0L else settings.lastSyncTimestamp
            
            // 2. Determine if we need to pull
            val partnerMaxUpdate = maxOf(partnerManifest.lastMessageUpdate, partnerManifest.lastFeedUpdate, partnerManifest.lastCalendarUpdate)
            
            if (partnerMaxUpdate > myLastSync || forceFull) {
                Logger.loc(applicationContext, if (forceFull) "Iniciando recuperação TOTAL de dados" else "Puxando dados do parceiro desde $myLastSync")
                
                // 3. Pull Data (since 0 if forceFull)
                val payload: SyncDataPayload = client.get("https://$partnerIp:8443/sync/data?since=$myLastSync") {
                    header("X-Pairing-Token", tokenToUse)
                }.body()

                // 4. Integrate Data (Merge and Upsert)
                payload.messages.forEach { remoteMsg ->
                    val existing = db.messageDao().getMessageById(remoteMsg.id)
                    
                    // If remote is deleted, ensure local is marked as deleted and file is gone
                    if (remoteMsg.isDeleted) {
                        existing?.mediaPath?.let { path ->
                            try {
                                val file = File(path)
                                if (file.exists()) file.delete()
                            } catch (e: Exception) {}
                        }
                    }

                    val toInsert = if (existing != null && !existing.mediaPath.isNullOrBlank()) {
                        // Preserva o caminho local se o arquivo existir
                        if (File(existing.mediaPath).exists()) {
                            remoteMsg.copy(mediaPath = existing.mediaPath)
                        } else remoteMsg
                    } else remoteMsg
                    db.messageDao().insertMessage(toInsert)
                }
                
                payload.feedPosts.forEach { remotePost ->
                    val existing = db.feedPostDao().getPostByUuid(remotePost.uuid)
                    val localParentId = remotePost.parentPostUuid?.let { db.feedPostDao().getIdByUuid(it) }
                    
                    var toInsert = remotePost.copy(parentPostId = localParentId ?: remotePost.parentPostId)
                    
                    if (existing != null && !existing.mediaUrl.isNullOrBlank()) {
                        if (File(existing.mediaUrl).exists()) {
                            toInsert = toInsert.copy(mediaUrl = existing.mediaUrl)
                        }
                    }
                    db.feedPostDao().insertPost(toInsert)
                }

                db.calendarTaskDao().insertTasks(payload.calendarTasks)
                
                val count = payload.messages.size + payload.feedPosts.size + payload.calendarTasks.size
                Logger.loc(applicationContext, "Sincronização concluída: $count itens processados")

                // Agendar MediaSync se houver novos itens
                if (count > 0) {
                    val mediaWork = androidx.work.OneTimeWorkRequestBuilder<MediaSyncWorker>()
                        .setConstraints(androidx.work.Constraints.Builder().setRequiredNetworkType(androidx.work.NetworkType.CONNECTED).build())
                        .build()
                    androidx.work.WorkManager.getInstance(applicationContext).enqueue(mediaWork)
                }

                // Update our last sync timestamp
                db.settingsDao().updateLastSync(partnerMaxUpdate)
            }

            // 5. Check if we need to push (handled by existing workers mostly, 
            // but we could also check for unsynced local data here if needed)

            Result.success()
        } catch (e: Exception) {
            android.util.Log.e("DataIntegrityWorker", "Erro na sincronização delta", e)
            Result.retry()
        }
    }
}
