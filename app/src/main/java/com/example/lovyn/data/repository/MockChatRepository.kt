package com.example.lovyn.data.repository

import com.example.lovyn.data.model.Message
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class MockChatRepository : IChatRepository {
    private val messages = mutableListOf(
        Message(senderId = "Parceiro", text = "Oi amor!"),
        Message(senderId = "Eu", text = "Oi! Tudo bem?")
    )

    override fun getMessages(coupleId: String): Flow<List<Message>> = flow {
        while (true) {
            emit(messages.toList())
            delay(2000)
        }
    }

    override suspend fun sendMessage(coupleId: String, message: Message) {
        messages.add(message)
    }
}
