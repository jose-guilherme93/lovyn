package com.example.lovyn.data.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.util.Base64
import java.util.UUID

object ByteArraySerializer : KSerializer<ByteArray> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("ByteArray", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: ByteArray) = encoder.encodeString(Base64.getEncoder().encodeToString(value))
    override fun deserialize(decoder: Decoder): ByteArray = Base64.getDecoder().decode(decoder.decodeString())
}

@Serializable
data class Message(
    val id: String = UUID.randomUUID().toString(),
    val senderId: String = "",
    val text: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val editTimestamp: Long? = null,
    val type: MessageType = MessageType.TEXT,
    val mediaUrl: String? = null,
    val fileName: String? = null,
    val fileSize: Long? = null,
    val expiresAt: Long? = null,
    val status: MessageStatus = MessageStatus.SENT,
    val replyToId: String? = null,
    val replyToText: String? = null,
    val reaction: String? = null,
    val thumbnailBase64: String? = null,
    val uploadProgress: Float = 0f,
    val isEdited: Boolean = false,
    val isDeleted: Boolean = false,
    val audioDurationMs: Long? = null,
    @Serializable(with = ByteArraySerializer::class)
    val audioWaveform: ByteArray? = null,
    val checksum: String? = null,
    val integrityVerified: Boolean = false,
    val deliveredAt: Long? = null,
    val readAt: Long? = null,
    val queueStatus: String? = null
)

@Serializable
enum class MessageStatus {
    PENDING, SENDING, SENDING_WITH_PROGRESS, SENT, DELIVERED, READ, FAILED
}

@Serializable
enum class MessageType {
    TEXT, IMAGE, VIDEO, AUDIO, LOCATION, STICKER, FILE, VIDEO_NOTE, GIF
}
