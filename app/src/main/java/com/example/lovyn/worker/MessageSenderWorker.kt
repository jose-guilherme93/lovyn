package com.example.lovyn.worker

import android.content.Context
import androidx.work.*
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.model.MessageType
import com.example.lovyn.data.model.MessageStatus
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.flow.firstOrNull
import java.io.File
import android.util.Base64

class MessageSenderWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {

    private val client = HttpClient {
        install(ContentNegotiation) {
            json()
        }
    }

    override suspend fun doWork(): Result {
        val messageId = inputData.getLong("message_id", -1L)
        if (messageId == -1L) return Result.failure()

        val db = DatabaseProvider.getDatabase(applicationContext)
        val messageEntity = db.messageDao().getMessageById(messageId) ?: return Result.failure()
        
        // Se já foi enviada, sucesso
        if (messageEntity.status == "SENT" || messageEntity.status == "DELIVERED") return Result.success()

        val settings = db.settingsDao().getSettings().firstOrNull() ?: return Result.retry()
        val addresses = listOfNotNull(
            settings.partnerIp.takeIf { it.isNotBlank() },
            settings.partnerAddress.takeIf { it.isNotBlank() }
        ).distinct()

        if (addresses.isEmpty()) return Result.retry()

        // Preparar Message para envio (converter mídia para Base64 se necessário)
        var mediaUrlToSend = messageEntity.mediaPath
        if (messageEntity.mediaPath != null && (messageEntity.mediaPath.startsWith("/") || messageEntity.mediaPath.startsWith("file:"))) {
            try {
                val file = File(messageEntity.mediaPath)
                if (file.exists()) {
                    val bytes = file.readBytes()
                    mediaUrlToSend = Base64.encodeToString(bytes, Base64.NO_WRAP)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        val messageToSend = Message(
            id = messageEntity.id.toString(),
            senderId = messageEntity.senderId,
            text = messageEntity.text,
            timestamp = messageEntity.timestamp,
            type = MessageType.valueOf(messageEntity.type),
            mediaUrl = mediaUrlToSend,
            status = MessageStatus.SENT,
            replyToId = messageEntity.replyToId?.toString(),
            replyToText = messageEntity.replyToText,
            isEdited = messageEntity.isEdited
        )

        var sentSuccess = false
        for (address in addresses) {
            try {
                val response = client.post("http://$address:8080/message") {
                    contentType(ContentType.Application.Json)
                    setBody(messageToSend)
                }
                if (response.status == HttpStatusCode.OK) {
                    sentSuccess = true
                    break
                }
            } catch (e: Exception) {
                // Tentar próximo endereço
            }
        }

        return if (sentSuccess) {
            db.messageDao().markAsSent(messageId)
            Result.success()
        } else {
            Result.retry()
        }
    }
}
