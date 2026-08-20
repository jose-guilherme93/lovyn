package com.example.lovyn.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.*
import com.example.lovyn.data.model.*
import com.example.lovyn.util.Logger
import io.ktor.client.*
import io.ktor.client.call.*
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

    private val client = com.example.lovyn.network.HttpClientProvider.getClient(appContext)

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val db = DatabaseProvider.getDatabase(applicationContext)
        val settings = db.settingsDao().getSettingsSync() ?: return@withContext Result.failure()
        val partnerIp = settings.partnerAddress.ifBlank { settings.partnerIp }
        val token = settings.pairingToken ?: return@withContext Result.failure()

        if (partnerIp.isBlank()) return@withContext Result.success()

        try {
            // T021: Chunked upload for pending media in queue
            val pendingQueue = db.outgoingQueueDao().getPendingQueueItems()
            pendingQueue.filter { it.contentType != "TEXT" && it.mediaLocalPath != null }.forEach { item ->
                val file = File(item.mediaLocalPath!!)
                if (file.exists() && file.length() > 256 * 1024) { // Only chunk if > 256KB
                    if (uploadMediaChunked(partnerIp, token, item.messageId, file)) {
                        db.outgoingQueueDao().recordAttempt(item.id, "DELIVERED")
                        db.messageDao().markAsSent(item.messageId)
                    }
                }
            }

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

            // 3. Limpeza Órfã: Remover arquivos que não estão mais referenciados por mensagens ou posts ativos
            cleanupOrphanedMedia()

            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    private suspend fun uploadMediaChunked(partnerIp: String, token: String, messageId: String, file: File): Boolean {
        val db = DatabaseProvider.getDatabase(applicationContext)
        var session = db.transferSessionDao().getActiveSession(messageId)
        
        if (session == null) {
            val checksum = computeFileChecksum(file)
            val response = try {
                client.post("https://$partnerIp:8443/media/init") {
                    header("X-Pairing-Token", token)
                    contentType(ContentType.Application.Json)
                    setBody(mapOf(
                        "messageId" to messageId,
                        "totalSize" to file.length().toString(),
                        "checksum" to checksum
                    ))
                }
            } catch (e: Exception) { return false }
            
            if (response.status != HttpStatusCode.OK) return false
            val initData = response.body<Map<String, String>>()
            val fileId = initData["fileId"] ?: return false
            
            session = TransferSessionEntity(
                id = fileId,
                messageId = messageId,
                fileId = fileId,
                totalSize = file.length(),
                checksum = checksum,
                chunkChecksums = "[]"
            )
            db.transferSessionDao().insert(session)
        }

        val startChunk = session.lastVerifiedChunk + 1
        val totalChunks = (file.length() + session.chunkSize - 1) / session.chunkSize
        
        file.inputStream().use { input ->
            input.skip(startChunk.toLong() * session.chunkSize)
            for (i in startChunk until totalChunks.toInt()) {
                val buffer = ByteArray(session.chunkSize)
                val bytesRead = input.read(buffer)
                if (bytesRead == -1) break
                val chunkData = if (bytesRead < session.chunkSize) buffer.copyOf(bytesRead) else buffer
                
                val res = client.post("https://$partnerIp:8443/media/chunk/${session.fileId}") {
                    header("X-Pairing-Token", token)
                    setBody(chunkData)
                }
                if (res.status == HttpStatusCode.OK) {
                    val received = res.body<Map<String, Long>>()["bytesReceived"] ?: 0L
                    db.transferSessionDao().updateProgress(session.id, received, i)
                } else return false
            }
        }

        val completeRes = client.post("https://$partnerIp:8443/media/complete/${session.fileId}") {
            header("X-Pairing-Token", token)
        }
        return completeRes.status == HttpStatusCode.OK
    }

    private fun computeFileChecksum(file: File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private suspend fun cleanupOrphanedMedia() {
        val db = DatabaseProvider.getDatabase(applicationContext)
        val activeMediaPaths = mutableSetOf<String>()
        
        // Coleta todos os caminhos de mídia válidos
        db.messageDao().getMessagesModifiedAfter(0).filter { !it.isDeleted && it.mediaPath != null }.forEach {
            it.mediaPath?.let { path -> activeMediaPaths.add(path) }
        }
        db.feedPostDao().getPostsModifiedAfter(0).filter { it.mediaUrl != null }.forEach {
            it.mediaUrl?.let { url -> activeMediaPaths.add(url) }
        }

        // Lista arquivos na pasta de mídias (assumindo filesDir como base principal)
        val mediaDir = applicationContext.filesDir
        mediaDir.listFiles()?.forEach { file ->
            // Só limpa arquivos que parecem ser mídias (ajuste as extensões se necessário)
            if (file.isFile && (file.name.endsWith(".jpg") || file.name.endsWith(".mp4") || file.name.endsWith(".webp") || file.name.endsWith(".m4a"))) {
                if (!activeMediaPaths.contains(file.absolutePath) && 
                    file.name != "my_profile.jpg" && file.name != "partner_profile.jpg" && file.name != "my_profile_raw.jpg") {
                    Logger.loc(applicationContext, "Limpando mídia órfã: ${file.name}")
                    file.delete()
                }
            }
        }
    }

    private suspend fun downloadMedia(ip: String, token: String, fileName: String, targetFile: File): Boolean {
        return try {
            val response: HttpResponse = client.get("https://$ip:8443/media/$fileName") {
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
