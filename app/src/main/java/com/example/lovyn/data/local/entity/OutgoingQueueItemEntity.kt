package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "outgoing_queue")
data class OutgoingQueueItemEntity(
    @PrimaryKey val id: String, // Same as messageId
    val messageId: String,
    val contentType: String, // "TEXT", "IMAGE", "VIDEO", "VOICE", "FILE", "STICKER"
    val payloadJson: String,
    val mediaLocalPath: String? = null,
    val mediaOriginalSize: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val lastAttemptAt: Long? = null,
    val attemptCount: Int = 0,
    val maxAttempts: Int,
    val status: String = "QUEUED", // "QUEUED", "SENDING", "DELIVERED", "FAILED"
    val lastError: String? = null
)
