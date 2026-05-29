package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val senderId: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val type: String = "TEXT",
    val mediaPath: String? = null,
    val status: String = "PENDING",
    val isSynced: Boolean = false,
    val replyToId: Long? = null,
    val replyToText: String? = null,
    val reaction: String? = null,
    val isEdited: Boolean = false
)
