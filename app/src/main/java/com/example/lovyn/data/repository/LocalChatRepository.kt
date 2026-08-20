package com.example.lovyn.data.repository

import com.example.lovyn.data.local.dao.MessageDao
import com.example.lovyn.data.local.dao.SettingsDao
import com.example.lovyn.data.local.dao.ChatSettingsDao
import com.example.lovyn.data.local.dao.ChatThemeDao
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.MessageEntity
import com.example.lovyn.data.local.entity.ChatTheme
import com.example.lovyn.data.model.*
import com.example.lovyn.util.Logger
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class LocalChatRepository(
    private val messageDao: MessageDao,
    private val settingsDao: SettingsDao,
    private val context: android.content.Context,
    private val workerEnqueuer: IWorkerEnqueuer,
    private val chatSettingsDao: ChatSettingsDao = RepositoryProvider.getChatSettingsDao(context),
    private val chatThemeDao: ChatThemeDao = DatabaseProvider.getDatabase(context).chatThemeDao()
) : IChatRepository {

    private val client by lazy {
        com.example.lovyn.network.HttpClientProvider.getClient(context)
    }

    override fun getMessages(coupleId: String, limit: Int, offset: Int): Flow<List<Message>> {
        return messageDao.getPagedMessages(limit, offset).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun getAllMessages(coupleId: String): Flow<List<Message>> {
        return messageDao.getAllMessages().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun getLatestMessages(coupleId: String, limit: Int): Flow<List<Message>> {
        return messageDao.getPagedMessages(limit, 0).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun sendMessage(coupleId: String, message: Message): String {
        Logger.chat(context, "Enviando mensagem: ${message.text.take(20)}... (Tipo: ${message.type})")
        val checksum = computeChecksumForMessage(message)
        val entity = MessageEntity(
            id = message.id,
            senderId = message.senderId,
            text = message.text,
            type = message.type.name,
            mediaPath = message.mediaUrl, // Caminho local
            fileName = message.fileName,
            fileSize = message.fileSize,
            expiresAt = message.expiresAt,
            status = "PENDING",
            checksum = checksum,
            replyToId = message.replyToId,
            replyToText = message.replyToText,
            thumbnailBase64 = message.thumbnailBase64,
            audioDurationMs = message.audioDurationMs,
            audioWaveform = message.audioWaveform
        )
        messageDao.insertMessage(entity)
        
        // Use OfflineQueueManager to handle queueing and worker enqueuing
        val queueManager = RepositoryProvider.getOfflineQueueManager(context)
        val success = queueManager.queueMessage(message.copy(id = entity.id, checksum = checksum))
        
        if (!success) {
            messageDao.updateMessageStatus(entity.id, "FAILED")
        }

        return entity.id
    }

    override suspend fun updateReaction(messageId: String, reaction: String?) {
        Logger.chat(context, "Atualizando reação da mensagem $messageId para: $reaction")
        messageDao.updateReaction(messageId, reaction)
        
        // Tenta sincronizar a reação imediatamente
        android.util.Log.d("LocalChatRepository", "Reaction updated for $messageId: $reaction")
    }

    override suspend fun deleteMessage(messageId: String) {
        messageDao.markAsDeleted(messageId)
    }

    override suspend fun updateUploadProgress(messageId: String, progress: Float) {
        messageDao.updateUploadProgress(messageId, progress)
    }

    override suspend fun sendVoiceMessage(partnerId: String, audioFile: java.io.File, durationMs: Long, waveform: ByteArray): String {
        val checksum = withContext(Dispatchers.IO) {
            try {
                val digest = java.security.MessageDigest.getInstance("SHA-256")
                
                // ALWAYS update with text first for consistency with receiver (LovynSyncServer)
                digest.update("Áudio".toByteArray(Charsets.UTF_8))

                if (audioFile.exists()) {
                    digest.update(audioFile.readBytes())
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            } catch (e: Exception) {
                null
            }
        }
        val entity = MessageEntity(
            senderId = partnerId,
            text = "Áudio",
            type = "AUDIO",
            mediaPath = audioFile.absolutePath,
            audioDurationMs = durationMs,
            audioWaveform = waveform,
            checksum = checksum,
            status = "PENDING"
        )
        messageDao.insertMessage(entity)
        return entity.id
    }

    override fun searchMessages(query: String, limit: Int): Flow<List<MessageSearchResult>> {
        return messageDao.searchMessages(query, limit).map { entities ->
            entities.map { entity ->
                val snippet = entity.text
                val matchIndex = snippet.indexOf(query, ignoreCase = true).let {
                    if (it >= 0) it else 0
                }
                MessageSearchResult(
                    messageEntity = entity,
                    snippet = snippet,
                    matchStartIndex = matchIndex,
                    matchEndIndex = matchIndex + query.length
                )
            }
        }
    }

    override fun getMediaForPartner(partnerId: String, mediaType: MediaType?): Flow<List<MessageEntity>> {
        val typeStr = when (mediaType) {
            MediaType.PHOTO -> "IMAGE"
            MediaType.VIDEO -> "VIDEO"
            MediaType.VOICE -> "AUDIO"
            MediaType.DOCUMENT -> "FILE"
            else -> null
        }
        return if (typeStr != null) {
            messageDao.getMediaByType(typeStr)
        } else {
            messageDao.getAllMediaMessages()
        }
    }

    override fun getStorageBreakdown(): Flow<StorageBreakdown> {
        val imageSize = messageDao.getSumFileSizeByType("IMAGE")
        val videoSize = messageDao.getSumFileSizeByType("VIDEO")
        val audioSize = messageDao.getSumFileSizeByType("AUDIO")
        val fileSize = messageDao.getSumFileSizeByType("FILE")
        val totalSize = messageDao.getTotalMediaSize()
        return imageSize.combine(videoSize) { a, b -> a to b }
            .combine(audioSize) { (a, b), c -> Triple(a, b, c) }
            .combine(fileSize) { (a, b, c), d -> listOf(a, b, c, d) }
            .combine(totalSize) { sizes, total ->
                val imgSize = sizes.getOrElse(0) { 0L } ?: 0L
                val vidSize = sizes.getOrElse(1) { 0L } ?: 0L
                val audSize = sizes.getOrElse(2) { 0L } ?: 0L
                val docSize = sizes.getOrElse(3) { 0L } ?: 0L
                StorageBreakdown(
                    totalMessages = 0,
                    totalMediaSizeBytes = total ?: 0L,
                    totalTextSizeBytes = 0L,
                    perConversation = emptyList(),
                    smartCleanupEligibleBytes = 0L,
                    imageBytes = imgSize,
                    videoBytes = vidSize,
                    audioBytes = audSize,
                    documentBytes = docSize
                )
            }
    }

    override suspend fun setTheme(themeId: Long) {
        val settings = settingsDao.getSettings().firstOrNull() ?: return
        chatSettingsDao.setTheme(settings.myName, themeId)
    }

    override suspend fun setWallpaper(path: String?, dimLevel: Float) {
        val settings = settingsDao.getSettings().firstOrNull() ?: return
        chatSettingsDao.setWallpaper(settings.myName, path, dimLevel)
    }

    override fun getPendingCount(): Flow<Int> {
        return messageDao.getPendingCountFlow()
    }

    override fun getHasFailedMessages(): Flow<Boolean> {
        return messageDao.hasFailedMessagesFlow()
    }

    override suspend fun updateChatSettings(settings: com.example.lovyn.data.local.entity.ChatSettings) {
        Logger.chat(context, "Atualizando configurações do chat (Papel de parede/Cores)")
        val globalSettings = settingsDao.getSettings().firstOrNull()
        val partnerIp = globalSettings?.let { it.partnerAddress.ifBlank { it.partnerIp } } ?: ""
        
        if (partnerIp.isNotBlank()) {
            withContext(Dispatchers.IO) {
                try {
                    client.post("https://$partnerIp:8443/chat_settings") {
                        contentType(ContentType.Application.Json)
                        setBody(settings)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    private suspend fun computeChecksumForMessage(message: Message): String? {
        return withContext(Dispatchers.IO) {
            try {
                val digest = java.security.MessageDigest.getInstance("SHA-256")
                
                // ALWAYS update with text first for consistency
                if (!message.text.isNullOrBlank()) {
                    digest.update(message.text.toByteArray(Charsets.UTF_8))
                }

                // THEN update with media bytes if applicable
                when (message.type) {
                    MessageType.IMAGE, MessageType.VIDEO, MessageType.AUDIO, MessageType.FILE, MessageType.VIDEO_NOTE, MessageType.STICKER -> {
                        val path = message.mediaUrl
                        if (path != null) {
                            val file = java.io.File(path.removePrefix("file://"))
                            if (file.exists()) {
                                digest.update(file.readBytes())
                            }
                        }
                    }
                    else -> {}
                }

                digest.digest().joinToString("") { "%02x".format(it) }
            } catch (e: Exception) {
                null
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
            type = try { MessageType.valueOf(type) } catch (e: Exception) { MessageType.TEXT },
            mediaUrl = finalMediaUrl,
            fileName = fileName,
            fileSize = fileSize,
            expiresAt = expiresAt,
            status = try { com.example.lovyn.data.model.MessageStatus.valueOf(status) } catch (e: Exception) { com.example.lovyn.data.model.MessageStatus.FAILED },
            replyToId = replyToId,
            replyToText = replyToText,
            reaction = reaction,
            thumbnailBase64 = thumbnailBase64,
            uploadProgress = uploadProgress,
            isEdited = isEdited,
            editTimestamp = editTimestamp,
            isDeleted = isDeleted,
            audioDurationMs = audioDurationMs,
            audioWaveform = audioWaveform
        )
    }
}
