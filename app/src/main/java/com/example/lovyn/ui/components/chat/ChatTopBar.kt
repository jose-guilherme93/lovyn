package com.example.lovyn.ui.components.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.lovyn.network.ConnectionQuality

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatTopBar(
    isSelectionMode: Boolean,
    selectedCount: Int,
    isSelectAllMode: Boolean = false,
    partnerName: String,
    partnerPhotoPath: String?,
    isOnline: Boolean,
    lastSeen: Long,
    isTyping: Boolean,
    isRecordingAudio: Boolean,
    isRecordingVideo: Boolean,
    isPaused: Boolean,
    onBack: () -> Unit,
    onClearSelection: () -> Unit,
    onSelectAllToggle: () -> Unit = {},
    onDeleteSelected: () -> Unit,
    onCopySelected: () -> Unit,
    onSearchToggle: (Boolean) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isSearchActive: Boolean,
    onMoreClick: () -> Unit,
    connectionQuality: ConnectionQuality = ConnectionQuality.CONNECTED_STABLE,
    pendingCount: Int = 0,
    isStickerMode: Boolean = false,
    onAddSticker: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onCallClick: () -> Unit = {},
    isDebugMode: Boolean = false
) {
    TopAppBar(
        windowInsets = WindowInsets(0),
        title = {
            if (isSelectionMode) {
                Text("$selectedCount selecionadas", style = MaterialTheme.typography.titleMedium)
            } else if (isSearchActive) {
                TextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Pesquisar...", fontSize = 16.sp) },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    singleLine = true
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onProfileClick() }
                ) {
                    Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.LightGray)) {
                        if (partnerPhotoPath != null) {
                            AsyncImage(
                                model = partnerPhotoPath,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(Icons.Default.Person, null, modifier = Modifier.align(Alignment.Center).size(24.dp), tint = Color.White)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val dotColor = when (connectionQuality) {
                                ConnectionQuality.CONNECTED_STABLE -> Color(0xFF4CAF50)
                                ConnectionQuality.CONNECTED_UNSTABLE -> Color(0xFFFF9800)
                                ConnectionQuality.CONNECTING -> Color(0xFF2196F3)
                                ConnectionQuality.OFFLINE -> Color(0xFFF44336)
                                ConnectionQuality.ERROR -> Color(0xFFF44336)
                            }
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
                            Spacer(Modifier.width(6.dp))
                            Text(partnerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            if (isDebugMode) {
                                Spacer(Modifier.width(6.dp))
                                Surface(
                                    color = Color(0xFFFFD600).copy(alpha = 0.3f),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        "DEV",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF000000).copy(alpha = 0.6f),
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PartnerStatusText(isOnline, isTyping, isRecordingAudio, isRecordingVideo, isPaused, lastSeen)
                            if (connectionQuality == ConnectionQuality.OFFLINE && pendingCount > 0) {
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    color = Color(0xFFF44336).copy(alpha = 0.15f),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        "$pendingCount pendentes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFF44336),
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        navigationIcon = {
            IconButton(onClick = {
                if (isSelectionMode) onClearSelection()
                else if (isSearchActive) onSearchToggle(false)
                else onBack()
            }, modifier = Modifier.size(48.dp)) {
                Icon(
                    if (isSelectionMode || isSearchActive) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack, 
                    contentDescription = "Voltar",
                    modifier = Modifier.size(24.dp)
                )
            }
        },
        actions = {
            if (isSelectionMode) {
                IconButton(onClick = onSelectAllToggle, modifier = Modifier.size(40.dp)) {
                    Icon(
                        if (isSelectAllMode) Icons.Default.Deselect else Icons.Default.SelectAll,
                        if (isSelectAllMode) "Desselecionar tudo" else "Selecionar tudo",
                        modifier = Modifier.size(22.dp)
                    )
                }
                if (isStickerMode) {
                    IconButton(onClick = onAddSticker, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.Add, "Adicionar Sticker", modifier = Modifier.size(22.dp)) }
                } else {
                    IconButton(onClick = onCopySelected, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.ContentCopy, "Copiar", modifier = Modifier.size(22.dp)) }
                    IconButton(onClick = onDeleteSelected, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.Delete, "Apagar", modifier = Modifier.size(22.dp)) }
                }
            } else if (isSearchActive) {
                // No extra actions in search
            } else {
                IconButton(onClick = onCallClick, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.Call, "Chamada de Voz", modifier = Modifier.size(22.dp)) }
                IconButton(onClick = { onSearchToggle(true) }, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.Search, "Pesquisar", modifier = Modifier.size(22.dp)) }
                IconButton(onClick = onMoreClick, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.MoreVert, "Mais", modifier = Modifier.size(22.dp)) }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
        )
    )
}
