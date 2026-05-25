package com.example.lovyn.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Message(
    val id: String = "",
    val senderId: String = "",
    val text: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val type: MessageType = MessageType.TEXT,
    val mediaUrl: String? = null
)

@Serializable
enum class MessageType {
    TEXT, IMAGE, VIDEO, AUDIO, LOCATION
}
