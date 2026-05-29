package com.example.lovyn.data.repository

import com.example.lovyn.data.model.Message
import kotlinx.coroutines.flow.Flow

interface IChatRepository {
    fun getMessages(coupleId: String, limit: Int = 50, offset: Int = 0): Flow<List<Message>>
    suspend fun sendMessage(coupleId: String, message: Message): Long
    suspend fun updateReaction(messageId: Long, reaction: String?)
    suspend fun updateChatSettings(settings: com.example.lovyn.data.local.entity.ChatSettings)
}
