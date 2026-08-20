package com.example.lovyn.ui.screens.fakes

import com.example.lovyn.data.local.entity.ChatSettings
import com.example.lovyn.data.local.entity.MessageEntity
import com.example.lovyn.data.model.MediaType
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.model.MessageSearchResult
import com.example.lovyn.data.model.StorageBreakdown
import com.example.lovyn.data.repository.IChatRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import java.io.File

class FakeChatRepository : IChatRepository {

    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    private val _pendingCount = MutableStateFlow(0)
    private val _hasFailedMessages = MutableStateFlow(false)
    val sentMessages: List<Message> get() = _messages.value
    val sentMessageIds = mutableListOf<String>()
    var deletedMessageIds = mutableListOf<String>()
    var updatedReactions = mutableListOf<Pair<String, String?>>()
    var lastGetMessagesLimit = 0

    override fun getMessages(coupleId: String, limit: Int, offset: Int): Flow<List<Message>> {
        lastGetMessagesLimit = limit
        return _messages.map { messages ->
            messages.sortedByDescending { it.timestamp }
                .drop(offset)
                .take(limit)
        }
    }

    override fun getLatestMessages(coupleId: String, limit: Int): Flow<List<Message>> {
        return getMessages(coupleId, limit, 0)
    }

    override fun getAllMessages(coupleId: String): Flow<List<Message>> {
        return _messages
    }

    override suspend fun sendMessage(coupleId: String, message: Message): String {
        _messages.value = _messages.value + message
        sentMessageIds.add(message.id)
        return message.id
    }

    override suspend fun updateReaction(messageId: String, reaction: String?) {
        updatedReactions.add(messageId to reaction)
        _messages.value = _messages.value.map {
            if (it.id == messageId) it.copy(reaction = reaction) else it
        }
    }

    override suspend fun deleteMessage(messageId: String) {
        deletedMessageIds.add(messageId)
        _messages.value = _messages.value.filter { it.id != messageId }
    }

    override suspend fun updateUploadProgress(messageId: String, progress: Float) {
        _messages.value = _messages.value.map {
            if (it.id == messageId) it.copy(uploadProgress = progress) else it
        }
    }

    override suspend fun updateChatSettings(settings: ChatSettings) {
    }

    override suspend fun sendVoiceMessage(partnerId: String, audioFile: File, durationMs: Long, waveform: ByteArray): String {
        return ""
    }

    override fun searchMessages(query: String, limit: Int): Flow<List<MessageSearchResult>> {
        return emptyFlow()
    }

    override fun getMediaForPartner(partnerId: String, mediaType: MediaType?): Flow<List<MessageEntity>> {
        return emptyFlow()
    }

    override fun getStorageBreakdown(): Flow<StorageBreakdown> {
        return emptyFlow()
    }

    override suspend fun setTheme(themeId: Long) {}

    override suspend fun setWallpaper(path: String?, dimLevel: Float) {}

    override fun getPendingCount(): Flow<Int> = _pendingCount

    override fun getHasFailedMessages(): Flow<Boolean> = _hasFailedMessages

    fun setMessages(msgs: List<Message>) {
        _messages.value = msgs
    }

    fun setPendingCount(count: Int) {
        _pendingCount.value = count
    }

    fun setHasFailedMessages(hasFailed: Boolean) {
        _hasFailedMessages.value = hasFailed
    }

    fun reset() {
        _messages.value = emptyList()
        _pendingCount.value = 0
        _hasFailedMessages.value = false
        sentMessageIds.clear()
        deletedMessageIds.clear()
        updatedReactions.clear()
    }
}
