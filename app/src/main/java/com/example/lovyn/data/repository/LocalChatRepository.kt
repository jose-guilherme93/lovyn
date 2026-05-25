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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map

class LocalChatRepository(
    private val messageDao: MessageDao,
    private val settingsDao: SettingsDao
) : IChatRepository {

    private val client by lazy {
        HttpClient {
            install(ContentNegotiation) {
                json()
            }
        }
    }

    override fun getMessages(coupleId: String): Flow<List<Message>> {
        return messageDao.getAllMessages().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun sendMessage(coupleId: String, message: Message) {
        val entity = MessageEntity(senderId = message.senderId, text = message.text)
        messageDao.insertMessage(entity)
        
        try {
            val settings = settingsDao.getSettings().firstOrNull()
            val partnerIp = settings?.partnerIp ?: ""
            if (partnerIp.isNotBlank()) {
                client.post("http://$partnerIp:8080/message") {
                    contentType(ContentType.Application.Json)
                    setBody(message)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun MessageEntity.toDomain() = Message(
        id = id.toString(),
        senderId = senderId,
        text = text,
        timestamp = timestamp,
        type = MessageType.valueOf(type)
    )
}
