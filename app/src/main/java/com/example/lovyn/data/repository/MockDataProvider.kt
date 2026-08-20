package com.example.lovyn.data.repository

import android.content.Context
import com.example.lovyn.data.local.entity.CallLogEntity
import com.example.lovyn.data.local.entity.FeedPostEntity
import com.example.lovyn.data.local.entity.MessageEntity
import com.example.lovyn.data.model.CallDirection
import com.example.lovyn.data.model.CallState

class MockDataProvider(context: Context) {
    private val appCtx = context.applicationContext
    private val db = com.example.lovyn.data.local.DatabaseProvider.getDatabase(appCtx)
    private val messageDao = db.messageDao()
    private val feedPostDao = db.feedPostDao()
    private val callDao = db.callDao()

    companion object {
        const val DEBUG_PARTNER_UUID = "debug-partner-uuid"
        const val DEBUG_PARTNER_NAME = "Debug Partner"
        const val DEBUG_PARTNER_ADDRESS = "127.0.0.1"
        const val DEBUG_PAIRING_TOKEN = "debug-token"
    }

    suspend fun populateMockData() {
        val now = System.currentTimeMillis()

        // Messages
        val mockMessages = listOf(
            MessageEntity(text = "Olá! Isso é uma mensagem de teste.", senderId = DEBUG_PARTNER_UUID, timestamp = now - 60000, type = "TEXT"),
            MessageEntity(text = "Testando o modo debug :)", senderId = "", timestamp = now - 30000, type = "TEXT"),
            MessageEntity(text = "Modo debug funcionando!", senderId = DEBUG_PARTNER_UUID, timestamp = now, type = "TEXT")
        )
        mockMessages.forEach { messageDao.insertMessage(it) }

        // Feed posts (authorName is the required field, authorUuid stores the UUID)
        val mockPosts = listOf(
            FeedPostEntity(authorName = DEBUG_PARTNER_NAME, content = "Testando o app!", authorUuid = DEBUG_PARTNER_UUID, timestamp = now - 86400000),
            FeedPostEntity(authorName = DEBUG_PARTNER_NAME, content = "Modo debug ativado 🎉", authorUuid = DEBUG_PARTNER_UUID, timestamp = now)
        )
        mockPosts.forEach { feedPostDao.insertPost(it) }

        // Call logs
        val mockCalls = listOf(
            CallLogEntity(partnerUuid = DEBUG_PARTNER_UUID, direction = CallDirection.INCOMING, state = CallState.ENDED, startedAt = now - 300000, durationSeconds = 89),
            CallLogEntity(partnerUuid = DEBUG_PARTNER_UUID, direction = CallDirection.OUTGOING, state = CallState.ENDED, startedAt = now - 600000, durationSeconds = 152),
            CallLogEntity(partnerUuid = DEBUG_PARTNER_UUID, direction = CallDirection.INCOMING, state = CallState.MISSED, startedAt = now - 900000)
        )
        mockCalls.forEach { callDao.insertCall(it) }
    }

    suspend fun clearMockData() {
        messageDao.deleteAll()
        feedPostDao.deleteAll()
        callDao.deleteAll()
    }
}
