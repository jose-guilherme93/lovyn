package com.example.lovyn.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class MovementState {
    STATIONARY, WALKING, DRIVING, BACKGROUND_STATIONARY
}

@Serializable
enum class TrackingMode {
    MAXIMUM_BATTERY, BALANCED, MAXIMUM_ACCURACY
}

@Serializable
data class UserStatus(
    val deviceName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val lastUpdated: Long = System.currentTimeMillis(),
    val batteryLevel: Int = 0,
    val isCharging: Boolean = false,
    val vpnConnected: Boolean = false,
    val movementState: MovementState = MovementState.STATIONARY,
    val onlineStatus: String = "offline", // online, offline, sleeping
    val mood: String = "😊", // emoji or status text
    val phrase: String = "",
    val currentPlaceName: String? = null,
    val currentPlaceEmoji: String? = null,
    val profilePhotoBase64: String? = null,
    val blueskyHandle: String = "",
    val userUuid: String = "",
    val locationArrivalTime: Long? = null,
    val batchVersion: Int = 1,
    val lastSyncTimestamp: Long = 0
)

@Serializable
data class StayEvent(
    val placeName: String,
    val emoji: String,
    val startTime: Long,
    val endTime: Long?,
    val latitude: Double,
    val longitude: Double
)
