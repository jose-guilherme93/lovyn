package com.example.lovyn.data.model

import kotlinx.serialization.Serializable

data class User(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val profilePictureUrl: String = "",
    val partnerId: String? = null,
    val coupleId: String? = null,
    val status: UserStatus = UserStatus()
)

@Serializable
data class UserStatus(
    val deviceName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val lastUpdated: Long = System.currentTimeMillis(),
    val batteryLevel: Int = 0,
    val isCharging: Boolean = false,
    val vpnConnected: Boolean = false,
    val movementState: String = "stationary", // stationary, walking, driving
    val onlineStatus: String = "offline", // online, offline, sleeping
    val mood: String = "😊" // emoji or status text
)
