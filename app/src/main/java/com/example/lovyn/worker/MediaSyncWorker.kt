package com.example.lovyn.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.util.Logger
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

class MediaSyncWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {

    private val client = HttpClient {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val db = DatabaseProvider.getDatabase(applicationContext)
        val settings = db.settingsDao().getSettingsSync() ?: return@withContext Result.failure()
        val partnerIp = settings.partnerAddress.ifBlank { settings.partnerIp }
        val token = settings.pairingToken ?: return@withContext Result.failure()

        if (partnerIp.isBlank()) return@withContext Result.success()

        try {
            // 1. Verificar mensagens com mídia faltando
            val messages = db.messageDao().getMessagesModifiedAfter(0)
            messages.forEach { msg ->
                if (!msg.mediaPath.isNullOrBlank() && msg.type != "TEXT") {
                    val file = File(msg.mediaPath)
                    if (!file.exists()) {
                        val fileName = msg.fileName ?: file.name
                        // Se o caminho for absoluto mas de outro dispositivo, tentamos salvar na nossa pasta files
                        val localFile = if (msg.mediaPath.startsWith("/data/user")) {
                             File(applicationContext.filesDir, fileName)
                        } else file
                        
                        if (downloadMedia(partnerIp, token, fileName, localFile)) {
                            // Atualiza o caminho no banco se mudou
                            if (localFile.absolutePath != msg.mediaPath) {
                                db.messageDao().insertMessage(msg.copy(mediaPath = localFile.absolutePath))
                            }
                        }
                    }
                }
            }

            // 2. Verificar posts do feed com mídia faltando
            val posts = db.feedPostDao().getPostsModifiedAfter(0)
            posts.forEach { post ->
                if (!post.mediaUrl.isNullOrBlank() && post.mediaType != "LINK" && post.mediaType != null) {
                    val file = File(post.mediaUrl)
                    if (!file.exists()) {
                        val fileName = file.name
                        val localFile = if (post.mediaUrl.startsWith("/data/user")) {
                            File(applicationContext.filesDir, fileName)
                        } else file

                        if (downloadMedia(partnerIp, token, fileName, localFile)) {
                            if (localFile.absolutePath != post.mediaUrl) {
                                db.feedPostDao().updatePost(post.copy(mediaUrl = localFile.absolutePath))
                            }
                        }
                    }
                }
            }

            Result.success()
        } catch (e: Exception) {
            Result.retry()
        } finally {
            client.close()
        }
    }

    private suspend fun downloadMedia(ip: String, token: String, fileName: String, targetFile: File): Boolean {
        return try {
            val response: HttpResponse = client.get("http://$ip:8080/media/$fileName") {
                header("X-Pairing-Token", token)
            }
            if (response.status == HttpStatusCode.OK) {
                val bytes = response.readBytes()
                targetFile.writeBytes(bytes)
                Logger.chat(applicationContext, "Mídia recuperada: $fileName")
                true
            } else false
        } catch (e: Exception) {
            false
        }
    }
}
