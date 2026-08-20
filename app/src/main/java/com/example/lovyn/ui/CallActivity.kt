package com.example.lovyn.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lovyn.data.model.CallState
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.ui.components.chat.ActiveCallScreen
import com.example.lovyn.ui.components.chat.IncomingCallScreen
import com.example.lovyn.ui.screens.CallViewModel
import kotlinx.coroutines.flow.map

class CallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val action = intent.getStringExtra("ACTION")
        val partnerUuid = intent.getStringExtra("PARTNER_UUID") ?: ""
        val partnerName = intent.getStringExtra("PARTNER_NAME") ?: "Parceiro"
        
        proximityController = com.example.lovyn.util.ProximityController(this)

        setContent {
            val viewModel: CallViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsState()

            // T067: VPN connection indicator
            val vpnManager = remember { RepositoryProvider.getVpnTunnelManager(applicationContext) }
            val vpnState by vpnManager.state.collectAsState()

            LaunchedEffect(uiState.callState) {
                if (uiState.callState == CallState.CONNECTED) {
                    proximityController?.acquire()
                    // T059: Audio routing — set earpiece as default when call connects
                    val audioManager = getSystemService(android.media.AudioManager::class.java)
                    audioManager?.mode = android.media.AudioManager.MODE_IN_COMMUNICATION
                    audioManager?.isSpeakerphoneOn = false
                } else if (uiState.callState == CallState.DISCONNECTED || uiState.callState == CallState.IDLE) {
                    proximityController?.release()
                }
            }

            LaunchedEffect(Unit) {
                if (action == "START_CALL") {
                    viewModel.initiateCall(partnerUuid, partnerName)
                }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // T067: Show "Call over VPN" indicator
                if (uiState.callState == CallState.CONNECTED) {
                    val vpnIndicator = if (vpnState.status == com.example.lovyn.sync.VpnConnectionStatus.CONNECTED) {
                        "Chamada criptografada via VPN"
                    } else {
                        "Chamada sem VPN"
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = vpnIndicator,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (vpnState.status == com.example.lovyn.sync.VpnConnectionStatus.CONNECTED)
                                androidx.compose.ui.graphics.Color(0xFF4CAF50)
                            else
                                androidx.compose.ui.graphics.Color(0xFFFF9800)
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (uiState.callState) {
                        CallState.RINGING_INCOMING, CallState.COLLISION_LOSER -> {
                            IncomingCallScreen(
                                partnerName = uiState.partnerName.ifBlank { "Parceiro" },
                                partnerPhoto = uiState.partnerPhoto,
                                onAccept = { viewModel.acceptCall() },
                                onReject = { 
                                    viewModel.rejectCall()
                                    finish()
                                }
                            )
                        }
                        CallState.RINGING_OUTGOING, CallState.CONNECTING_WEBRTC, CallState.CONNECTED -> {
                            ActiveCallScreen(
                                partnerName = uiState.partnerName.ifBlank { "Parceiro" },
                                partnerPhoto = uiState.partnerPhoto,
                                callState = uiState.callState,
                                elapsedSeconds = uiState.elapsedSeconds,
                                isMuted = uiState.isMuted,
                                isSpeakerOn = uiState.isSpeakerOn,
                                isRecording = uiState.isRecording,
                                onMuteToggle = { viewModel.toggleMute() },
                                onSpeakerToggle = { viewModel.toggleSpeaker() },
                                onEndCall = { 
                                    viewModel.endCall()
                                    finish()
                                }
                            )
                        }
                        CallState.DISCONNECTED, CallState.DECLINED -> {
                            finish()
                        }
                        CallState.IDLE -> {
                            com.example.lovyn.ui.components.chat.CallLoadingScreen(
                                partnerName = partnerName.ifBlank { "Parceiro" }
                            )
                        }
                        else -> {}
                    }
                }
            }
        }
    }

    private var proximityController: com.example.lovyn.util.ProximityController? = null

    override fun onDestroy() {
        super.onDestroy()
        proximityController?.release()
    }
}
