package com.example.lovyn.ui.screens

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.util.MediaUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class StorageManagementViewModel(application: Application) : AndroidViewModel(application) {
    private val messageDao = RepositoryProvider.getMessageDao(application)

    val totalMediaSize: StateFlow<Long> = messageDao.getTotalMediaSize()
        .map { it ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val imageSize: StateFlow<Long> = messageDao.getSumFileSizeByType("IMAGE")
        .map { it ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val videoSize: StateFlow<Long> = messageDao.getSumFileSizeByType("VIDEO")
        .map { it ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val fileSize: StateFlow<Long> = messageDao.getSumFileSizeByType("FILE")
        .map { it ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val mediaMessages: StateFlow<List<com.example.lovyn.data.local.entity.MessageEntity>> = messageDao.getAllMediaMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedMessageIds = MutableStateFlow<Set<String>>(emptySet())

    fun toggleSelection(id: String) {
        val current = selectedMessageIds.value
        selectedMessageIds.value = if (current.contains(id)) {
            current - id
        } else {
            current + id
        }
    }

    fun clearSelection() {
        selectedMessageIds.value = emptySet()
    }

    fun deleteSelected() {
        val idsToDelete = selectedMessageIds.value.toList()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                // 1. Deletar arquivos físicos
                idsToDelete.forEach { id ->
                    val msg = mediaMessages.value.find { it.id == id }
                    msg?.mediaPath?.let { path ->
                        val file = File(path)
                        if (file.exists()) {
                            file.delete()
                        }
                    }
                }
                // 2. Deletar do banco (ou marcar como deletado)
                // Aqui vamos deletar de fato para liberar espaço no banco também
                messageDao.deleteMessagesByIds(idsToDelete)
            }
            clearSelection()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageManagementScreen(
    onBack: () -> Unit,
    viewModel: StorageManagementViewModel = viewModel()
) {
    val totalSize by viewModel.totalMediaSize.collectAsState()
    val imgSize by viewModel.imageSize.collectAsState()
    val vidSize by viewModel.videoSize.collectAsState()
    val fSize by viewModel.fileSize.collectAsState()
    val mediaItems by viewModel.mediaMessages.collectAsState()
    val selectedIds by viewModel.selectedMessageIds.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Gerenciar armazenamento", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
                    }
                },
                actions = {
                    if (selectedIds.isNotEmpty()) {
                        IconButton(onClick = { viewModel.deleteSelected() }) {
                            Icon(Icons.Default.Delete, "Apagar selecionados", tint = MaterialTheme.colorScheme.error)
                        }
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
            // Storage Summary Card
            StorageSummaryCard(totalSize, imgSize, vidSize, fSize)

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                "Mídias compartilhadas",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            if (mediaItems.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Nenhuma mídia encontrada", color = Color.Gray)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(mediaItems) { message ->
                        MediaStorageItem(
                            message = message,
                            isSelected = selectedIds.contains(message.id),
                            onClick = {
                                if (selectedIds.isNotEmpty()) {
                                    viewModel.toggleSelection(message.id)
                                } else {
                                    // Ver item? Por enquanto só seleciona para apagar igual WhatsApp
                                    viewModel.toggleSelection(message.id)
                                }
                            },
                            onLongClick = {
                                viewModel.toggleSelection(message.id)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StorageSummaryCard(total: Long, images: Long, videos: Long, files: Long) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Total ocupado por mídias", style = MaterialTheme.typography.labelMedium, color = Color.Gray)
            Text(
                text = MediaUtils.formatFileSize(total),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Simulating a bar chart
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(Color.LightGray.copy(alpha = 0.3f))
            ) {
                if (total > 0) {
                    val imgWeight = images.toFloat() / total
                    val vidWeight = videos.toFloat() / total
                    val fileWeight = files.toFloat() / total

                    if (imgWeight > 0) Box(modifier = Modifier.fillMaxHeight().weight(imgWeight).background(Color(0xFF4CAF50)))
                    if (vidWeight > 0) Box(modifier = Modifier.fillMaxHeight().weight(vidWeight).background(Color(0xFF2196F3)))
                    if (fileWeight > 0) Box(modifier = Modifier.fillMaxHeight().weight(fileWeight).background(Color(0xFFFFC107)))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendItem("Fotos", Color(0xFF4CAF50), images)
                LegendItem("Vídeos", Color(0xFF2196F3), videos)
                LegendItem("Arquivos", Color(0xFFFFC107), files)
            }
        }
    }
}

@Composable
fun LegendItem(label: String, color: Color, size: Long) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(4.dp))
        Column {
            Text(label, fontSize = 10.sp, color = Color.Gray)
            Text(MediaUtils.formatFileSize(size), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun MediaStorageItem(
    message: com.example.lovyn.data.local.entity.MessageEntity,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .border(
                width = if (isSelected) 3.dp else 0.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(4.dp)
            )
    ) {
        if (message.type == "IMAGE" || message.type == "VIDEO") {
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
                    modifier = Modifier.align(Alignment.Center).size(24.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Gray.copy(alpha = 0.2f))
                    .padding(4.dp),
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
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }

        // Overlay for size
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(
                MediaUtils.formatFileSize(message.fileSize ?: 0L),
                color = Color.White,
                fontSize = 9.sp
            )
        }

        if (isSelected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
            )
        }
    }
}
