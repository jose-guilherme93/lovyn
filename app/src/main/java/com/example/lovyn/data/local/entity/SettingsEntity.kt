package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    val myName: String = "",
    val partnerName: String = "",
    val partnerIp: String = "",
    val partnerAddress: String = "", // Nova URL (IP ou Tailscale Hostname)
    val lastPartnerSeen: Long = 0,
    val anniversaryDate: Long = 0,
    val meetingDate: Long = 0,
    val pairingCode: String = "",
    val isPaired: Boolean = false
)
