package com.example.lovyn.data.repository

import com.example.lovyn.data.local.entity.ChatSettings
import com.example.lovyn.data.local.entity.MessageEntity
import com.example.lovyn.data.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File

class MockChatRepository : IChatRepository {
    private val messages = mutableListOf(
        Message(senderId = "Parceiro", text = "Oi amor!"),
        Message(senderId = "Eu", text = "Oi! Tudo bem?")
    )

    override fun getMessages(coupleId: String, limit: Int, offset: Int): Flow<List<Message>> = flow {
        while (true) {
            val paged = messages.asReversed().drop(offset).take(limit)
            emit(paged)
            delay(2000)
        }
    }

    override fun getAllMessages(coupleId: String): Flow<List<Message>> = flow {
        while (true) {
            emit(messages.toList())
            delay(2000)
        }
    }

    override fun getLatestMessages(coupleId: String, limit: Int): Flow<List<Message>> = flow {
        while (true) {
            emit(messages.asReversed().take(limit))
            delay(2000)
        }
    }

    override suspend fun sendMessage(coupleId: String, message: Message): String {
        messages.add(message)
        return message.id
    }

    override suspend fun updateReaction(messageId: String, reaction: String?) {
        val index = messages.indexOfFirst { it.id == messageId }
        if (index != -1) {
            messages[index] = messages[index].copy(reaction = reaction)
        }
    }

    override suspend fun deleteMessage(messageId: String) {
        val index = messages.indexOfFirst { it.id == messageId }
        if (index != -1) {
            messages[index] = messages[index].copy(isDeleted = true)
        }
    }

    override suspend fun updateUploadProgress(messageId: String, progress: Float) {
        // Mock progress update
    }

    override suspend fun updateChatSettings(settings: ChatSettings) {
        // Mock chat settings update
    }

    override suspend fun sendVoiceMessage(partnerId: String, audioFile: File, durationMs: Long, waveform: ByteArray): String {
        val msg = Message(senderId = "Eu", text = "Áudio", type = MessageType.AUDIO, mediaUrl = audioFile.absolutePath)
        messages.add(msg)
        return msg.id
    }

    override fun searchMessages(query: String, limit: Int): Flow<List<MessageSearchResult>> = flow {
        emit(emptyList())
    }

    override fun getMediaForPartner(partnerId: String, mediaType: MediaType?): Flow<List<MessageEntity>> = flow {
        emit(emptyList())
    }

    override fun getStorageBreakdown(): Flow<StorageBreakdown> = flow {
        emit(StorageBreakdown(0, 0L, 0L, emptyList(), 0L))
    }

    override fun getPendingCount(): Flow<Int> = flow { emit(0) }

    override fun getHasFailedMessages(): Flow<Boolean> = flow { emit(false) }

    override suspend fun setTheme(themeId: Long) { }

    override suspend fun setWallpaper(path: String?, dimLevel: Float) { }
}
