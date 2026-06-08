package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "calendar_tasks")
data class CalendarTaskEntity(
    @PrimaryKey val uuid: String,
    val title: String,
    val description: String,
    val creatorName: String,
    val creatorPhotoPath: String?,
    val timestamp: Long,
    val dueDate: Long?,
    val isCompleted: Boolean,
    val completedAt: Long?,
    val isSynced: Boolean = false
)
