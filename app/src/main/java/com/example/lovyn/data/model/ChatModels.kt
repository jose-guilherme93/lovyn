package com.example.lovyn.data.model

import com.example.lovyn.data.local.entity.MessageEntity

enum class MediaType { PHOTO, VIDEO, VOICE, DOCUMENT, ALL }

data class MessageSearchResult(
    val messageEntity: MessageEntity,
    val snippet: String,
    val matchStartIndex: Int,
    val matchEndIndex: Int
)

data class ConversationStorage(
    val conversationId: String,
    val conversationName: String,
    val messageCount: Int,
    val totalMediaBytes: Long,
    val totalTextBytes: Long
)

data class StorageBreakdown(
    val totalMessages: Int = 0,
    val totalMediaSizeBytes: Long = 0L,
    val totalTextSizeBytes: Long = 0L,
    val perConversation: List<ConversationStorage> = emptyList(),
    val smartCleanupEligibleBytes: Long = 0L,
    val imageBytes: Long = 0L,
    val videoBytes: Long = 0L,
    val audioBytes: Long = 0L,
    val documentBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val mediaRetentionDays: Int = 30,
    val smartCleanupEnabled: Boolean = true
)

enum class AudioRecorderState {
    IDLE, RECORDING, PREVIEW, PLAYING, SENT, CANCELLED
}
