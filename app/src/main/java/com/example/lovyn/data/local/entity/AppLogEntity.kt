package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class LogLevel {
    INFO, WARN, ERROR, CHAT, MAP, LOCATION, SYSTEM, NETWORK
}

@Entity(tableName = "app_logs")
data class AppLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val level: LogLevel,
    val tag: String,
    val message: String
)
