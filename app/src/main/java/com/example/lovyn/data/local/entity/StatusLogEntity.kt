package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "status_logs")
data class StatusLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val batteryLevel: Int,
    val isCharging: Boolean = false,
    val movementState: String? = null,
    val onlineStatus: String? = null,
    val mood: String? = null,
    val latitude: Double,
    val longitude: Double,
    val arrivalTime: Long? = null,
    val timestamp: Long = System.currentTimeMillis()
)
