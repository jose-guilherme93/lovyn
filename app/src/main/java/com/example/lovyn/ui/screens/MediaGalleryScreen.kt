package com.example.lovyn.ui.screens

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.lovyn.data.local.entity.MessageEntity
import com.example.lovyn.data.repository.RepositoryProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class MediaGalleryViewModel(application: Application) : AndroidViewModel(application) {
    private val messageDao = RepositoryProvider.getMessageDao(application)

    val allMedia: StateFlow<List<MessageEntity>> = messageDao.getAllMedia()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedFilter = MutableStateFlow("ALL")
    val selectedFilter: StateFlow<String> = _selectedFilter

    val filteredMedia: StateFlow<List<MessageEntity>> = combine(allMedia, _selectedFilter) { media, filter ->
        when (filter) {
            "ALL" -> media
            "PHOTO" -> media.filter { it.type == "IMAGE" }
            "VIDEO" -> media.filter { it.type == "VIDEO" }
            "DOCUMENT" -> media.filter { it.type == "FILE" }
            "VOICE" -> media.filter { it.type == "AUDIO" }
            else -> media
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedMediaItem = MutableStateFlow<MessageEntity?>(null)
    val selectedMediaItem: StateFlow<MessageEntity?> = _selectedMediaItem

    fun setFilter(filter: String) { _selectedFilter.value = filter }

    fun openViewer(item: MessageEntity) { _selectedMediaItem.value = item }
    fun closeViewer() { _selectedMediaItem.value = null }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaGalleryScreen(
    partnerName: String,
    onBack: () -> Unit,
    viewModel: MediaGalleryViewModel = viewModel()
) {
    val filteredMedia by viewModel.filteredMedia.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val selectedItem by viewModel.selectedMediaItem.collectAsState()

    val filters = listOf(
        "ALL" to "Todas",
        "PHOTO" to "Fotos",
        "VIDEO" to "Vídeos",
        "DOCUMENT" to "Docs",
        "VOICE" to "Áudios"
    )

    if (selectedItem != null) {
        FullScreenMediaViewer(
            item = selectedItem!!,
            onClose = { viewModel.closeViewer() }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mídias de $partnerName", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filters.forEach { (key, label) ->
                    FilterChip(
                        selected = selectedFilter == key,
                        onClick = { viewModel.setFilter(key) },
                        label = { Text(label, fontSize = 12.sp) },
                        leadingIcon = if (selectedFilter == key) {
                            { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
            }

            HorizontalDivider()

            if (filteredMedia.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (selectedFilter == "ALL") "Nenhuma mídia compartilhada"
                        else "Nenhum item encontrado",
                        color = Color.Gray
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(filteredMedia, key = { it.id }) { message ->
                        MediaGridItem(
                            message = message,
                            onClick = { viewModel.openViewer(message) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MediaGridItem(message: MessageEntity, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
    ) {
        when (message.type) {
            "IMAGE", "VIDEO" -> {
                AsyncImage(
                    model = message.mediaPath,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                if (message.type == "VIDEO") {
                    Icon(
                        Icons.Default.PlayCircle,
                        null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.align(Alignment.Center).size(28.dp)
                    )
                }
            }
            "AUDIO" -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Mic, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Gray.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.InsertDriveFile, null, tint = Color.Gray, modifier = Modifier.size(24.dp))
                        if (message.fileName != null) {
                            Text(
                                text = message.fileName,
                                fontSize = 8.sp,
                                color = Color.Gray,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(
                android.text.format.Formatter.formatShortFileSize(
                    androidx.compose.ui.platform.LocalContext.current,
                    message.fileSize ?: 0L
                ),
                color = Color.White,
                fontSize = 9.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullScreenMediaViewer(item: MessageEntity, onClose: () -> Unit) {
    val context = LocalContext.current
    val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            when (item.type) {
                                "IMAGE" -> "Foto"
                                "VIDEO" -> "Vídeo"
                                "AUDIO" -> "Áudio"
                                "FILE" -> item.fileName ?: "Documento"
                                else -> "Mídia"
                            },
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            sdf.format(Date(item.timestamp)),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            when (item.type) {
                "IMAGE" -> {
                    AsyncImage(
                        model = item.mediaPath,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentScale = ContentScale.Fit
                    )
                }
                "VIDEO" -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.PlayCircle,
                            null,
                            tint = Color.White,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Toque para reproduzir", color = Color.White.copy(alpha = 0.7f))
                    }
                }
                "AUDIO" -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Mic,
                            null,
                            tint = Color.White,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Mensagem de voz", color = Color.White.copy(alpha = 0.7f))
                    }
                }
                else -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.InsertDriveFile,
                            null,
                            tint = Color.White,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            item.fileName ?: "Documento",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}
