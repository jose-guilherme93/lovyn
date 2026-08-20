package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "calendar_tasks")
@Serializable
data class CalendarTaskEntity(
    @PrimaryKey val uuid: String,
    val title: String,
    val description: String,
    val creatorName: String,
    val creatorPhotoPath: String?,
    val timestamp: Long,
    val dueDate: Long,
    val isCompleted: Boolean,
    val completedAt: Long?,
    val assignedTo: String? = null,
    val isSynced: Boolean = false,
    val mediaPath: String? = null,
    val linkUrl: String? = null,
    val lastUpdated: Long = System.currentTimeMillis()
)
