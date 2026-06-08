package com.example.lovyn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.lovyn.ui.theme.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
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
    
    var showSaudadeDialog by remember { mutableStateOf(false) }
    var customMessage by remember { mutableStateOf("") }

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
                        // Online Status Badge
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
                        InfoRow(Icons.Default.DirectionsWalk, "Estado", when(status.movementState) {
                            "walking" -> "Caminhando"
                            "driving" -> "Dirigindo"
                            else -> "Parado"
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
