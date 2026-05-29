package com.example.lovyn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

import com.example.lovyn.data.model.UserStatus

@Composable
fun HomeScreen(
    homeViewModel: HomeViewModel = viewModel(),
    relViewModel: RelationshipViewModel = viewModel()
) {
    val partnerStatus by homeViewModel.partnerStatus.collectAsState()
    val anniversaryDate by homeViewModel.anniversaryDate.collectAsState()
    val meetingDate by homeViewModel.meetingDate.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Lovyn",
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = (-1).sp
            )
        )
        
        Spacer(modifier = Modifier.height(24.dp))

        PartnerStatusCard(partnerStatus)

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            QuickActionButton(Icons.Default.Notifications, "Sinal") { }
            QuickActionButton(Icons.Default.Favorite, "Saudade") { 
                homeViewModel.sendSaudade()
            }
            QuickActionButton(Icons.Default.AddBox, "Widget") { }
        }

        Spacer(modifier = Modifier.height(32.dp))
        VirtualPetCard()
        Spacer(modifier = Modifier.height(24.dp))
        HistoryCard(relViewModel, anniversaryDate, meetingDate)
        
        Spacer(modifier = Modifier.height(48.dp))
    }
}

@Composable
fun PartnerStatusCard(status: UserStatus?) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .shadow(12.dp, shape = RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp)) {
            Column(modifier = Modifier.align(Alignment.TopStart)) {
                Text(
                    status?.deviceName?.ifBlank { "Meu Amor ❤️" } ?: "Meu Amor ❤️",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
                
                val lastSeenStr = if (status?.lastUpdated != null && status.lastUpdated > 0) {
                    val sdf = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                    "Visto às ${sdf.format(java.util.Date(status.lastUpdated))}"
                } else "Offline"
                
                Text(
                    text = lastSeenStr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.LocationOn, 
                        contentDescription = null, 
                        tint = MaterialTheme.colorScheme.primary, 
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        " Localização atualizada", 
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (status?.vpnConnected == true) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Shield, 
                            contentDescription = null, 
                            tint = Color(0xFF4CAF50), 
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            " Conectado via Tailscale", 
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF4CAF50),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Column(modifier = Modifier.align(Alignment.TopEnd), horizontalAlignment = Alignment.End) {
                Text(status?.mood ?: "😊", fontSize = 48.sp)
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val batteryLevel = status?.batteryLevel ?: 0
                    val batteryIcon = when {
                        batteryLevel > 80 -> Icons.Default.BatteryFull
                        batteryLevel > 50 -> Icons.Default.Battery5Bar
                        batteryLevel > 20 -> Icons.Default.Battery3Bar
                        else -> Icons.Default.BatteryAlert
                    }
                    Icon(
                        imageVector = batteryIcon,
                        tint = if (batteryLevel < 20) Color.Red else Color(0xFF4CAF50),
                        modifier = Modifier.size(24.dp),
                        contentDescription = null
                    )
                    Text(
                        " $batteryLevel%", 
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black
                    )
                }
                if (status?.isCharging == true) {
                    Text("Carregando...", style = MaterialTheme.typography.labelSmall, color = Color(0xFF4CAF50))
                }
            }
        }
    }
}

@Composable
fun QuickActionButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon, 
                contentDescription = null, 
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(28.dp)
            )
        }
        Text(
            label, 
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), 
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
fun VirtualPetCard() {
    Card(
        modifier = Modifier.fillMaxWidth().height(110.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD))
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🐱", fontSize = 48.sp)
            Spacer(modifier = Modifier.width(20.dp))
            Column {
                Text("Bibi está com fome!", fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { 0.3f },
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.White
                )
            }
        }
    }
}

@Composable
fun HistoryCard(relViewModel: RelationshipViewModel, anniversaryDate: Long, meetingDate: Long) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text("Nossa História", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            
            Text(
                "Juntos há ${relViewModel.getDaysTogether(anniversaryDate)} dias",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Black
            )
            
            Text(
                "Nos conhecemos há ${relViewModel.getTimeSinceMeeting(meetingDate)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                "Próximo aniversário: ${relViewModel.getNextAnniversary(anniversaryDate)}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
