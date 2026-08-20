package com.example.lovyn.data.model

import kotlinx.serialization.Serializable

enum class CallState {
    IDLE,
    RINGING_INCOMING,
    RINGING_OUTGOING,
    CONNECTING_WEBRTC,
    CONNECTED,
    COLLISION_LOSER,
    DECLINED,
    DISCONNECTED,
    // Backward-compatible aliases used throughout the codebase and persisted in Room
    RINGING,
    CONNECTING,
    ENDED,
    MISSED,
    REJECTED
}

enum class CallDirection {
    INCOMING,
    OUTGOING
}

data class CallUiState(
    val callState: CallState = CallState.IDLE,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isRecording: Boolean = false,
    val elapsedSeconds: Int = 0,
    val partnerName: String = "",
    val partnerPhoto: String? = null,
    val errorMessage: String? = null
)

@Serializable
data class CallOffer(
    val sessionDescription: String,
    val type: String = "offer"
)

@Serializable
data class CallAnswer(
    val sessionDescription: String,
    val type: String = "answer"
)

@Serializable
data class IceCandidateMessage(
    val sdp: String,
    val sdpMid: String,
    val sdpMLineIndex: Int
)

@Serializable
data class CallHangup(
    val callId: String
)
