package com.example.lovyn.worker

import android.content.Context
import androidx.work.*
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.model.MessageType
import com.example.lovyn.data.model.MessageStatus
import com.example.lovyn.data.repository.RepositoryProvider
import io.ktor.client.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.utils.io.*
import io.ktor.util.cio.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.flow.firstOrNull
import java.io.File
import android.util.Base64
import com.example.lovyn.network.ConnectionMonitor
import com.example.lovyn.network.HttpClientProvider
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class MessageSenderWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {

    private val client = HttpClientProvider.getClient(appContext)

    override suspend fun doWork(): Result {
        val messageId = inputData.getString("message_id") ?: return Result.failure()

        val db = DatabaseProvider.getDatabase(applicationContext)
        val messageEntity = db.messageDao().getMessageById(messageId) ?: return Result.failure()
        
        // Se a mensagem foi deletada, não tentamos enviar e paramos o worker
        if (messageEntity.isDeleted) {
            return Result.success()
        }

        // Se já foi enviada, sucesso
        if (messageEntity.status == "SENT" || messageEntity.status == "DELIVERED") return Result.success()

        val settings = db.settingsDao().getSettings().firstOrNull() ?: return Result.retry()
        val addresses = listOfNotNull(
            settings.partnerIp.takeIf { it.isNotBlank() },
            settings.partnerAddress.takeIf { it.isNotBlank() }
        ).distinct()

        if (addresses.isEmpty()) return Result.retry()

        val tokenToUse = settings.pairingToken ?: return Result.failure()

        val queueManager = RepositoryProvider.getOfflineQueueManager(applicationContext)
        
        // 48-hour expiry check
        val now = System.currentTimeMillis()
        if (now - messageEntity.timestamp > 48 * 3600 * 1000L) {
            db.messageDao().markAsFailed(messageId)
            queueManager.onDeliveryFailure(messageId, "Message expired after 48 hours")
            return Result.failure()
        }

        db.messageDao().updateMessageStatus(messageId, "SENDING_WITH_PROGRESS")
        queueManager.onDeliveryFailure(messageId, null) // To update lastAttemptAt and attemptCount
        // Actually I should have a better method for this.

        val messageToSend = Message(
            id = messageEntity.id,
            senderId = messageEntity.senderId,
            text = messageEntity.text,
            timestamp = messageEntity.timestamp,
            editTimestamp = messageEntity.editTimestamp,
            type = try { MessageType.valueOf(messageEntity.type) } catch (e: Exception) { MessageType.TEXT },
            mediaUrl = null, // Será enviado via multipart se for arquivo
            fileName = messageEntity.fileName,
            fileSize = messageEntity.fileSize,
            expiresAt = messageEntity.expiresAt,
            status = MessageStatus.SENT,
            replyToId = messageEntity.replyToId,
            replyToText = messageEntity.replyToText,
            isEdited = messageEntity.isEdited,
            isDeleted = messageEntity.isDeleted,
            reaction = messageEntity.reaction,
            thumbnailBase64 = messageEntity.thumbnailBase64,
            audioDurationMs = messageEntity.audioDurationMs,
            audioWaveform = messageEntity.audioWaveform,
            checksum = messageEntity.checksum
        )

        var sentSuccess = false
        val cleanPath = messageEntity.mediaPath?.removePrefix("file://")
        val file = cleanPath?.let { File(it) }

        for (address in addresses) {
            try {
                // US2: Use HTTPS on port 8443
                val baseUrl = "https://$address:8443"
                val response = if (file != null && file.exists()) {
                    // Enviar como Multipart para suportar arquivos grandes e streaming
                    client.post("$baseUrl/message") {
                        header("X-Pairing-Token", tokenToUse)
                        header("X-Retry-Count", runAttemptCount.toString())
                        messageToSend.expiresAt?.let { header("X-Message-Expires", it.toString()) }
                        setBody(MultiPartFormDataContent(
                            formData {
                                append("message", Json.encodeToString(messageToSend))
                                append("file", file.readBytes(), Headers.build {
                                    append(HttpHeaders.ContentType, getContentTypeForFile(file))
                                    append(HttpHeaders.ContentDisposition, "filename=\"${file.name}\"")
                                })
                            }
                        ))
                        onUpload { bytesSent, totalBytes ->
                            if (totalBytes > 0) {
                                val progress = bytesSent.toFloat() / totalBytes.toFloat()
                                db.messageDao().updateUploadProgress(messageId, progress)
                            }
                        }
                    }
                } else {
                    // Enviar como JSON (mensagens de texto puro)
                    client.post("$baseUrl/message") {
                        header("X-Pairing-Token", tokenToUse)
                        header("X-Retry-Count", runAttemptCount.toString())
                        messageToSend.expiresAt?.let { header("X-Message-Expires", it.toString()) }
                        contentType(ContentType.Application.Json)
                        setBody(messageToSend)
                    }
                }

                if (response.status == HttpStatusCode.OK) {
                    sentSuccess = true
                    ConnectionMonitor.getInstance(applicationContext).recordSyncSuccess()
                    break
                } else {
                    ConnectionMonitor.getInstance(applicationContext).recordSyncFailure()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                ConnectionMonitor.getInstance(applicationContext).recordSyncFailure()
            }
        }

        return if (sentSuccess) {
            db.messageDao().markAsSent(messageId)
            db.messageDao().updateUploadProgress(messageId, 1.0f)
            queueManager.onDeliverySuccess(messageId)
            Result.success()
        } else {
            if (runAttemptCount >= 50) { // Should be limited by 48h check above too
                db.messageDao().markAsFailed(messageId)
                queueManager.onDeliveryFailure(messageId, "Max attempts reached")
                Result.failure()
            } else {
                Result.retry()
            }
        }
    }

    private fun getContentTypeForFile(file: File): String {
        return when (file.extension.lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "mp4" -> "video/mp4"
            "mp3" -> "audio/mpeg"
            "pdf" -> "application/pdf"
            else -> "application/octet-stream"
        }
    }
}
