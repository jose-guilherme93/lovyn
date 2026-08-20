package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import java.util.UUID

@Entity(tableName = "messages")
@Serializable
data class MessageEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val senderId: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val editTimestamp: Long? = null,
    val type: String = "TEXT",
    val mediaPath: String? = null,
    val fileName: String? = null,
    val fileSize: Long? = null,
    val expiresAt: Long? = null,
    val uploadProgress: Float = 0f,
    val status: String = "PENDING",
    val isSynced: Boolean = false,
    val replyToId: String? = null,
    val replyToText: String? = null,
    val reaction: String? = null,
    val isEdited: Boolean = false,
    val isDeleted: Boolean = false,
    val thumbnailBase64: String? = null,
    val lastUpdated: Long = System.currentTimeMillis(),
    val audioDurationMs: Long? = null,
    val audioWaveform: ByteArray? = null,
    val checksum: String? = null,
    val integrityVerified: Boolean = false,
    val deliveredAt: Long? = null,
    val readAt: Long? = null,
    val audioLocalPath: String? = null,
    val mediaOriginalSize: Long? = null,
    val mediaCompressedSize: Long? = null,
    val mediaCleanupEligibleDate: Long? = null,
    val mediaLocalPath: String? = null,
    val queueStatus: String? = null,
    val deliveryLatencyMs: Long? = null
)
