package com.example.lovyn.data.repository

import com.example.lovyn.data.local.entity.ChatSettings
import com.example.lovyn.data.model.Message
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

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

    override suspend fun sendMessage(coupleId: String, message: Message): Long {
        messages.add(message)
        return System.currentTimeMillis()
    }

    override suspend fun updateReaction(messageId: Long, reaction: String?) {
        // Mock reaction update
    }

    override suspend fun updateChatSettings(settings: ChatSettings) {
        // Mock chat settings update
    }
}
