package com.example.lovyn.ui.components.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.lovyn.data.model.CallState

@Composable
fun ActiveCallScreen(
    partnerName: String,
    partnerPhoto: String? = null,
    callState: CallState,
    elapsedSeconds: Int,
    isMuted: Boolean,
    isSpeakerOn: Boolean = false,
    isRecording: Boolean = false,
    onMuteToggle: () -> Unit,
    onSpeakerToggle: () -> Unit = {},
    onEndCall: () -> Unit
) {
    val statusText = when(callState) {
        CallState.RINGING_OUTGOING -> "Chamando..."
        CallState.CONNECTING_WEBRTC -> "Conectando..."
        CallState.CONNECTED -> formatDuration(elapsedSeconds)
        else -> ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(32.dp)
            .semantics {
                contentDescription = "Chamada ativa com $partnerName, $statusText"
                liveRegion = LiveRegionMode.Assertive
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.semantics { contentDescription = "Informações da chamada" }
        ) {
            Spacer(modifier = Modifier.height(64.dp))
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(Color.LightGray)
            ) {
                if (partnerPhoto != null) {
                    AsyncImage(
                        model = partnerPhoto,
                        contentDescription = "Foto de $partnerName",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = "Foto de $partnerName",
                        modifier = Modifier.fillMaxSize(0.6f).align(Alignment.Center),
                        tint = Color.White
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = partnerName,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { contentDescription = "Chamada com $partnerName" }
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyLarge,
                color = if (callState == CallState.CONNECTED) MaterialTheme.colorScheme.primary else Color.Gray
            )
            if (isRecording && callState == CallState.CONNECTED) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.semantics { contentDescription = "Esta chamada está sendo gravada" }
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color.Red)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "REC",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Red,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = onMuteToggle) {
                    Icon(
                        if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = if (isMuted) "Ativar microfone" else "Desativar microfone",
                        modifier = Modifier.size(32.dp),
                        tint = if (isMuted) Color.Red else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onSpeakerToggle) {
                    Icon(
                        Icons.Default.VolumeUp,
                        contentDescription = if (isSpeakerOn) "Desativar alto-falante" else "Ativar alto-falante",
                        modifier = Modifier.size(32.dp),
                        tint = if (isSpeakerOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(modifier = Modifier.height(48.dp))
            FloatingActionButton(
                onClick = onEndCall,
                containerColor = Color.Red,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier.size(72.dp)
            ) {
                Icon(Icons.Default.CallEnd, contentDescription = "Encerrar chamada", modifier = Modifier.size(32.dp))
            }
            Spacer(modifier = Modifier.height(48.dp))
        }
    }
}

private fun formatDuration(seconds: Int): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return "%02d:%02d".format(mins, secs)
}
