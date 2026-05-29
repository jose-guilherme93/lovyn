package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_settings")
data class ChatSettings(
    @PrimaryKey val chatId: String,
    val bubbleColor: Int,
    val partnerBubbleColor: Int = -1052689,
    val wallpaperPath: String? = null,
    val lastUpdated: Long = System.currentTimeMillis()
)
