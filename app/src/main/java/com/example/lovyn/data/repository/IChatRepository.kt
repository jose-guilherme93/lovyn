package com.example.lovyn.data.repository

import com.example.lovyn.data.model.Message
import kotlinx.coroutines.flow.Flow

interface IChatRepository {
    fun getMessages(coupleId: String): Flow<List<Message>>
    suspend fun sendMessage(coupleId: String, message: Message)
}
