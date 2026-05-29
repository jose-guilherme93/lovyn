package com.example.lovyn.data.repository

import com.example.lovyn.data.local.dao.MessageDao
import com.example.lovyn.data.local.dao.SettingsDao
import com.example.lovyn.data.local.entity.MessageEntity
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.model.MessageType
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import androidx.work.*
import com.example.lovyn.worker.MessageSenderWorker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map

class LocalChatRepository(
    private val messageDao: MessageDao,
    private val settingsDao: SettingsDao,
    private val context: android.content.Context
) : IChatRepository {

    private val workManager = WorkManager.getInstance(context)

    private val client by lazy {
        HttpClient {
            install(ContentNegotiation) {
                json()
            }
        }
    }

    override fun getMessages(coupleId: String, limit: Int, offset: Int): Flow<List<Message>> {
        return messageDao.getPagedMessages(limit, offset).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun sendMessage(coupleId: String, message: Message): Long {
        val entity = MessageEntity(
            senderId = message.senderId,
            text = message.text,
            type = message.type.name,
            mediaPath = message.mediaUrl, // Caminho local
            status = "PENDING",
            replyToId = message.replyToId?.toLongOrNull(),
            replyToText = message.replyToText
        )
        val messageId = messageDao.insertMessage(entity)
        
        val workRequest = OneTimeWorkRequestBuilder<MessageSenderWorker>()
            .setInputData(workDataOf("message_id" to messageId))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, WorkRequest.MIN_BACKOFF_MILLIS, java.util.concurrent.TimeUnit.MILLISECONDS)
            .build()
        
        workManager.enqueueUniqueWork(
            "send_message_$messageId",
            ExistingWorkPolicy.REPLACE,
            workRequest
        )

        return messageId
    }

    override suspend fun updateReaction(messageId: Long, reaction: String?) {
        messageDao.updateReaction(messageId, reaction)
        
        // Tenta sincronizar a reação imediatamente
        android.util.Log.d("LocalChatRepository", "Reaction updated for $messageId: $reaction")
        // Futura implementação: Enviar evento de reação via Ktor
    }

    override suspend fun updateChatSettings(settings: com.example.lovyn.data.local.entity.ChatSettings) {
        val globalSettings = settingsDao.getSettings().firstOrNull()
        val partnerIp = globalSettings?.let { it.partnerAddress.ifBlank { it.partnerIp } } ?: ""
        
        if (partnerIp.isNotBlank()) {
            try {
                client.post("http://$partnerIp:8080/chat_settings") {
                    contentType(ContentType.Application.Json)
                    setBody(settings)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun MessageEntity.toDomain(): Message {
        var finalMediaUrl: String? = mediaPath
        
        // Se temos um caminho de arquivo, verificamos se ele existe.
        // Se não existir, talvez o mediaUrl original fosse Base64 (em mensagens recebidas não salvas em arquivo)
        if (mediaPath != null) {
            try {
                val file = java.io.File(mediaPath)
                if (file.exists()) {
                    // Mantemos o caminho do arquivo, a UI sabe carregar
                    finalMediaUrl = mediaPath
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        return Message(
            id = id.toString(),
            senderId = senderId,
            text = text,
            timestamp = timestamp,
            type = MessageType.valueOf(type),
            mediaUrl = finalMediaUrl,
            status = com.example.lovyn.data.model.MessageStatus.valueOf(status),
            replyToId = replyToId?.toString(),
            replyToText = replyToText,
            reaction = reaction,
            isEdited = isEdited
        )
    }
}
