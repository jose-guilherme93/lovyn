package com.example.lovyn.data.model

import com.example.lovyn.data.local.entity.CalendarTaskEntity
import com.example.lovyn.data.local.entity.FeedPostEntity
import com.example.lovyn.data.local.entity.MessageEntity
import kotlinx.serialization.Serializable

@Serializable
data class SyncManifest(
    val lastMessageUpdate: Long = 0,
    val lastFeedUpdate: Long = 0,
    val lastCalendarUpdate: Long = 0
)

@Serializable
data class SyncDataPayload(
    val messages: List<MessageEntity> = emptyList(),
    val feedPosts: List<FeedPostEntity> = emptyList(),
    val calendarTasks: List<CalendarTaskEntity> = emptyList()
)

@Serializable
data class PairingRequest(
    val pairingCode: String,
    val deviceName: String
)

@Serializable
data class PairingResponse(
    val status: String, // "SUCCESS", "INVALID_CODE", "ERROR"
    val pairingToken: String? = null,
    val adminName: String? = null
)
