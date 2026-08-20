package com.example.lovyn.data.repository

import com.example.lovyn.data.model.*
import com.example.lovyn.data.local.entity.MessageEntity
import kotlinx.coroutines.flow.Flow
import java.io.File

interface IChatRepository {
    fun getMessages(coupleId: String, limit: Int = 50, offset: Int = 0): Flow<List<Message>>
    fun getLatestMessages(coupleId: String, limit: Int = 50): Flow<List<Message>>
    fun getAllMessages(coupleId: String): Flow<List<Message>>
    suspend fun sendMessage(coupleId: String, message: Message): String
    suspend fun updateReaction(messageId: String, reaction: String?)
    suspend fun deleteMessage(messageId: String)
    suspend fun updateUploadProgress(messageId: String, progress: Float)
    suspend fun updateChatSettings(settings: com.example.lovyn.data.local.entity.ChatSettings)

    suspend fun sendVoiceMessage(partnerId: String, audioFile: File, durationMs: Long, waveform: ByteArray): String
    fun searchMessages(query: String, limit: Int = 50): Flow<List<MessageSearchResult>>
    fun getMediaForPartner(partnerId: String, mediaType: MediaType? = null): Flow<List<MessageEntity>>
    fun getStorageBreakdown(): Flow<StorageBreakdown>
    suspend fun setTheme(themeId: Long)
    suspend fun setWallpaper(path: String?, dimLevel: Float)

    fun getPendingCount(): Flow<Int>
    fun getHasFailedMessages(): Flow<Boolean>
}
