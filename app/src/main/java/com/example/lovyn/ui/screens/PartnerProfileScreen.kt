package com.example.lovyn.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.lovyn.data.model.CallDirection
import com.example.lovyn.data.model.CallState
import com.example.lovyn.data.model.MovementState
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.sync.VpnConnectionStatus
import com.example.lovyn.ui.theme.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun PartnerProfileScreen(
    onNavigateBack: () -> Unit,
    viewModel: PartnerProfileViewModel = viewModel()
) {
    val status by viewModel.partnerStatus.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val photos by viewModel.partnerPhotos.collectAsState()
    val posts by viewModel.partnerPosts.collectAsState()
    val bskyPosts by viewModel.bskyPosts.collectAsState()
    val calls by viewModel.callHistory.collectAsState()
    
    var showSaudadeDialog by remember { mutableStateOf(false) }
    var customMessage by remember { mutableStateOf("") }
    var deleteConfirmCall by remember { mutableStateOf<com.example.lovyn.data.local.entity.CallLogEntity?>(null) }

    // T064/T065: VPN state and cert info
    val currentContext = androidx.compose.ui.platform.LocalContext.current
    val vpnManager = remember { RepositoryProvider.getVpnTunnelManager(currentContext) }
    val vpnState by vpnManager.state.collectAsState()

    deleteConfirmCall?.let { callToDelete ->
        AlertDialog(
            onDismissRequest = { deleteConfirmCall = null },
            title = { Text("Apagar chamada") },
            text = { Text("Tem certeza que deseja apagar esta chamada? A gravação também será removida.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCall(callToDelete)
                        deleteConfirmCall = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) { Text("Apagar") }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmCall = null }) { Text("Cancelar") }
            }
        )
    }

    if (showSaudadeDialog) {
        AlertDialog(
            onDismissRequest = { showSaudadeDialog = false },
            title = { Text("Enviar Saudade ❤️") },
            text = {
                Column {
                    Text("Envie um sinal de que você está pensando no seu amor.")
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customMessage,
                        onValueChange = { customMessage = it },
                        placeholder = { Text("Mensagem personalizada (opcional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.sendSaudade(customMessage.ifBlank { null })
                        showSaudadeDialog = false
                        customMessage = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LovePink)
                ) { Text("Enviar") }
            },
            dismissButton = {
                TextButton(onClick = { showSaudadeDialog = false }) { Text("Cancelar") }
            }
        )
    }

    Scaffold(
        topBar = {
            Column {
                if (com.example.lovyn.util.DebugModeProvider.isDebugMode(androidx.compose.ui.platform.LocalContext.current)) {
                    com.example.lovyn.ui.components.DebugBanner()
                }

                TopAppBar(
                    title = { Text("Perfil do Parceiro", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Header Section
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(modifier = Modifier.size(120.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(LoveLightPink)
                        ) {
                            if (settings.partnerProfilePhotoPath != null) {
                                AsyncImage(
                                    model = File(settings.partnerProfilePhotoPath!!),
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text("❤️", fontSize = 48.sp, modifier = Modifier.align(Alignment.Center))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .padding(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(if (status.onlineStatus == "online") Color(0xFF4CAF50) else Color.Gray)
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Text(
                        text = settings.partnerName.ifBlank { "Parceiro" },
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = LovePink
                    )
                    
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = status.mood.ifBlank { settings.partnerMood.ifBlank { "😊" } },
                            fontSize = 24.sp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = settings.partnerPhrase.ifBlank { "Oi amor! ❤️" },
                            style = MaterialTheme.typography.bodyLarge,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            color = Color.Gray,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Quick Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { showSaudadeDialog = true },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = LovePink),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Favorite, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Saudade")
                    }
                }
            }

            // Status Info
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        InfoRow(Icons.Default.BatteryChargingFull, "Bateria", "${status.batteryLevel}%")
                        val ip = settings.partnerAddress.ifBlank { settings.partnerIp }
                        if (ip.isNotBlank()) {
                            InfoRow(Icons.Default.Dns, "IP Tailscale", ip)
                        }

                        // T064: VPN connection state
                        val vpnDisplay = when (vpnState.status) {
                            VpnConnectionStatus.CONNECTED -> "Conectado"
                            VpnConnectionStatus.CONNECTING -> "Conectando..."
                            VpnConnectionStatus.ERROR -> "Erro"
                            VpnConnectionStatus.DISCONNECTED -> "Desconectado"
                        }
                        InfoRow(Icons.Default.VpnLock, "VPN", vpnDisplay)

                        // T065: Certificate fingerprint and last rotation
                        if (settings.partnerCertFingerprint != null) {
                            val fp = settings.partnerCertFingerprint?.take(16)?.chunked(4)?.joinToString(" ")
                            InfoRow(Icons.Default.Lock, "Certificado", fp ?: "")
                        }
                        if (settings.lastCertRotation != null && settings.lastCertRotation!! > 0L) {
                            val date = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(settings.lastCertRotation!!))
                            InfoRow(Icons.Default.Update, "Última rotação", date)
                        }

                        if (settings.partnerBlueskyHandle.isNotBlank()) {
                            InfoRow(Icons.Default.Cloud, "Bluesky", "@${settings.partnerBlueskyHandle}")
                        }
                        InfoRow(Icons.AutoMirrored.Filled.DirectionsWalk, "Estado", when(status.movementState) {
                            MovementState.WALKING -> "Caminhando"
                            MovementState.DRIVING -> "Dirigindo"
                            MovementState.STATIONARY -> "Parado"
                            MovementState.BACKGROUND_STATIONARY -> "Em repouso"
                        })
                    }
                }
            }

            // Photos Section
            if (photos.isNotEmpty()) {
                item {
                    Text("Últimas Fotos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(photos) { photo ->
                            AsyncImage(
                                model = photo.mediaPath?.let { File(it) },
                                contentDescription = null,
                                modifier = Modifier
                                    .size(150.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }

            // Call History Section
            if (calls.isNotEmpty()) {
                item {
                    Text("Histórico de Chamadas", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                }
                items(calls) { call ->
                    CallHistoryItem(
                        call = call,
                        onDelete = { deleteConfirmCall = call },
                        onPlay = { }
                    )
                }
            }

            // Mural Section
            if (posts.isNotEmpty()) {
                item {
                    Text("Atividade no Mural", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        posts.forEach { post ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(post.content, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(post.timestamp)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.Gray
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bluesky Section
            if (bskyPosts.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Cloud, contentDescription = null, tint = Color(0xFF0085FF))
                        Spacer(Modifier.width(8.dp))
                        Text("Bluesky", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        bskyPosts.forEach { post ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F7FF))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(post.record.text)
                                    Text(
                                        "Postado em: ${post.record.createdAt.substring(0, 10)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.Gray
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = LovePink)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.Gray, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CallHistoryItem(
    call: com.example.lovyn.data.local.entity.CallLogEntity,
    onDelete: () -> Unit,
    onPlay: () -> Unit
) {
    var isPlaying by remember { mutableStateOf(false) }
    var showPlayer by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val isPartialRecording = call.recordingFilePath?.endsWith(".partial") == true
    val displayRecordingPath = call.recordingFilePath?.removeSuffix(".partial")
    val exoPlayer = remember {
        if (displayRecordingPath != null) {
            ExoPlayer.Builder(context).build().apply {
                val file = File(displayRecordingPath!!)
                if (file.exists()) {
                    setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
                    prepare()
                }
            }
        } else null
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer?.release()
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isPartialRecording) {
                    Surface(
                        color = Color(0xFFFF9800).copy(alpha = 0.15f),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            "PARCIAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFF9800),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
                val icon = when (call.direction) {
                    CallDirection.INCOMING -> if (call.state == CallState.DECLINED) Icons.Default.CallMissed else Icons.Default.CallReceived
                    CallDirection.OUTGOING -> Icons.Default.CallMade
                }
                val color = if (call.state == CallState.DECLINED) Color.Red else Color.Green

                Icon(icon, contentDescription = null, tint = color)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (call.state) {
                            CallState.DISCONNECTED -> "Chamada efetuada"
                            CallState.DECLINED -> "Chamada perdida"
                            else -> "Chamada"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(call.startedAt)) +
                               (call.durationSeconds?.let { " • ${it / 60}:${String.format("%02d", it % 60)}" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )
                }

                if (call.recordingFilePath != null) {
                    IconButton(onClick = {
                        showPlayer = !showPlayer
                        if (showPlayer) {
                            exoPlayer?.play()
                            isPlaying = true
                        } else {
                            exoPlayer?.pause()
                            isPlaying = false
                        }
                    }) {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pausar" else "Ouvir"
                        )
                    }
                }

                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Apagar", tint = Color.Gray)
                }
            }
            if (showPlayer && exoPlayer != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = true
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
    }
}
