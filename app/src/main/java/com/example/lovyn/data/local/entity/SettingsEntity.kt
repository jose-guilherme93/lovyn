package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "settings")
@Serializable
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    val myName: String = "",
    val mySurname: String = "",
    val myEmail: String = "",
    val myBirthDate: Long = 0,
    val isOnboardingCompleted: Boolean = false,
    val tailscaleAuthKey: String = "",
    val partnerName: String = "",
    val myPhrase: String = "",
    val myPhraseLastUpdated: Long = 0,
    val myMood: String = "",
    val myMoodLastUpdated: Long = 0,
    val myProfilePhotoPath: String? = null,
    val partnerPhrase: String = "",
    val partnerMood: String = "",
    val partnerProfilePhotoPath: String? = null,
    val partnerIp: String = "",
    val partnerAddress: String = "", // Nova URL (IP ou Tailscale Hostname)
    val lastPartnerSeen: Long = 0,
    val anniversaryDate: Long = 0,
    val meetingDate: Long = 0,
    val pairingCode: String = "",
    val isPaired: Boolean = false,
    val myRole: String = "NONE",
    val pairingToken: String? = null,
    val isPairingAuthorized: Boolean = false,
    val lastSyncTimestamp: Long = 0,
    val connectionStatus: String = "DISCONNECTED", // DISCONNECTED, CONNECTING, CONNECTED, ERROR
    val lastConnectionError: String? = null,
    val isBdsmModeEnabled: Boolean = false,
    val bdsmRole: String = "NONE", // NONE, DOM, SUB, SWITCH
    // Bluesky Integration
    val blueskyHandle: String = "",
    val blueskyAppPassword: String = "",
    val partnerBlueskyHandle: String = "",
    val myUuid: String = "",
    val partnerUuid: String = "",
    val trackingMode: String = "BALANCED",
    val readReceiptsEnabled: Boolean = true,
    // TLS & VPN Fields
    val myCertFingerprint: String? = null,
    val partnerCertFingerprint: String? = null,
    val lastCertRotation: Long? = null,
    val vpnAutoConnect: Boolean = false,
    val vpnLastConnectedAt: Long? = null,
    val tailscaleHostname: String = "",
    val showPersistentNotification: Boolean = false,
    val linkCode: String = "",
    val linkUsedAt: Long = 0,
    val linkGeneratedAt: Long = 0,
    val partnerIpInput: String = "",
    val pairingCodeInput: String = "",
    val userProfileId: Long? = null,
    val connectionHistory: String = "[]"
) {
    companion object {
        fun generatePairingCode(): String {
            return "LOV-${(100..999).random()}-${(100..999).random()}"
        }
    }
}
