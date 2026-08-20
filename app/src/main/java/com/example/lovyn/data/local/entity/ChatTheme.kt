package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_theme")
data class ChatTheme(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val primaryColor: Long,
    val secondaryColor: Long,
    val bubbleColorSelf: Long,
    val bubbleColorOther: Long,
    val backgroundColor: Long,
    val textColorPrimary: Long,
    val textColorSecondary: Long,
    val isDefault: Boolean = false
)
