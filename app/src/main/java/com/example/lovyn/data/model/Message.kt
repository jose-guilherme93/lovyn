package com.example.lovyn.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Message(
    val id: String = "",
    val senderId: String = "",
    val text: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val type: MessageType = MessageType.TEXT,
    val mediaUrl: String? = null,
    val status: MessageStatus = MessageStatus.SENT,
    val replyToId: String? = null,
    val replyToText: String? = null,
    val reaction: String? = null,
    val isEdited: Boolean = false
)

@Serializable
enum class MessageStatus {
    PENDING, SENT, DELIVERED
}

@Serializable
enum class MessageType {
    TEXT, IMAGE, VIDEO, AUDIO, LOCATION, STICKER
}
