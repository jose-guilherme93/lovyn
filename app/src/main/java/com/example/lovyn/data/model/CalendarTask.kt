package com.example.lovyn.data.model

import kotlinx.serialization.Serializable

@Serializable
data class CalendarTask(
    val uuid: String,
    val title: String,
    val description: String = "",
    val creatorName: String,
    val creatorPhotoPath: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val dueDate: Long? = null,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null
)
