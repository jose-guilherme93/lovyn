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
    val deviceName: String,
    val userUuid: String = "",
    val certificatePem: String? = null,
    val fingerprintSha256: String? = null,
    val linkCode: String? = null,
    val tailscaleIp: String? = null
)

@Serializable
data class PairingResponse(
    val status: String, // "SUCCESS", "INVALID_CODE", "LINK_ALREADY_USED", "ERROR"
    val pairingToken: String? = null,
    val partnerName: String? = null,
    val userUuid: String? = null,
    val certificatePem: String? = null,
    val fingerprintSha256: String? = null,
    val tailscaleIp: String? = null
)

@Serializable
data class DeliveryAck(
    val messageId: String,
    val status: String,
    val checksumReceived: String? = null,
    val timestamp: Long
)

@Serializable
data class ReadReceipt(
    val messageId: String,
    val readAt: Long
)

@Serializable
data class IntegrityReport(
    val totalMessages: Int = 0,
    val verifiedCount: Int = 0,
    val mismatchCount: Int = 0,
    val uncheckedCount: Int = 0,
    val mismatchedMessageIds: List<String> = emptyList()
)
