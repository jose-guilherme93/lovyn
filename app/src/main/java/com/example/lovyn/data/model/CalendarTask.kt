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
    val dueDate: Long = System.currentTimeMillis(), // Obrigatório para o calendário
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val assignedTo: String? = null,
    val mediaPath: String? = null,
    val linkUrl: String? = null
)
