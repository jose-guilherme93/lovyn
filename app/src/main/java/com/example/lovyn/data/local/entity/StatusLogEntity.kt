package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "status_logs")
data class StatusLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String, // "me" or "partner"
    val batteryLevel: Int,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long = System.currentTimeMillis()
)
