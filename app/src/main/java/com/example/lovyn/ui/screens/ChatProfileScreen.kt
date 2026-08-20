package com.example.lovyn.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.model.MessageType
import com.example.lovyn.ui.theme.*
import com.example.lovyn.ui.viewmodel.ChatSettingsViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatProfileScreen(
    chatId: String,
    partnerName: String,
    onBack: () -> Unit,
    onImageClick: (String) -> Unit = {},
    chatViewModel: ChatViewModel = viewModel(),
    settingsViewModel: ChatSettingsViewModel = viewModel()
) {
    val settings by settingsViewModel.getSettings(chatId).collectAsState()
    val globalSettings by DatabaseProvider.getDatabase(androidx.compose.ui.platform.LocalContext.current)
        .settingsDao().getSettings().collectAsState(initial = null)
    
    val messages by chatViewModel.messages.collectAsState()
    
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Mídias", "Áudios", "Links")

    val filteredMessages = remember(messages, selectedTabIndex) {
        when (selectedTabIndex) {
            0 -> messages.filter { it.type == MessageType.IMAGE || it.type == MessageType.VIDEO }
            1 -> messages.filter { it.type == MessageType.AUDIO }
            2 -> messages.filter { 
                it.type == MessageType.TEXT && 
                (it.text.contains("http://") || it.text.contains("https://")) 
            }
            else -> emptyList()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dados do Parceiro") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            item {
                // Header: Foto, Nome, Frase, Humor
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val photoPath = globalSettings?.partnerProfilePhotoPath
                    if (!photoPath.isNullOrBlank()) {
                        val bitmap = remember(photoPath) { BitmapFactory.decodeFile(photoPath) }
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(120.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            ProfilePlaceholder()
                        }
                    } else {
                        ProfilePlaceholder()
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = partnerName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    
                    if (!globalSettings?.partnerPhrase.isNullOrBlank()) {
                        Text(
                            text = globalSettings!!.partnerPhrase,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.Gray,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    if (!globalSettings?.partnerMood.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.padding(top = 12.dp)
                        ) {
                            Text(
                                text = globalSettings!!.partnerMood,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                fontSize = 18.sp
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)

                // Tabs
                ScrollableTabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.primary,
                    edgePadding = 16.dp,
                    divider = {}
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTabIndex == index,
                            onClick = { selectedTabIndex = index },
                            text = { Text(title, fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Normal) }
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (filteredMessages.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Nenhum item encontrado", color = Color.Gray)
                    }
                }
            } else {
                when (selectedTabIndex) {
                    0 -> { // Mídias (Grid)
                        item {
                            val rows = filteredMessages.chunked(3)
                            Column(modifier = Modifier.padding(horizontal = 2.dp)) {
                                rows.forEach { rowMessages ->
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        rowMessages.forEach { message ->
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .padding(2.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .clickable { onImageClick(message.id) }
                                            ) {
                                                AsyncImage(
                                                    model = message.mediaUrl,
                                                    contentDescription = null,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                                if (message.type == MessageType.VIDEO) {
                                                    Icon(
                                                        Icons.Default.PlayCircle,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.align(Alignment.Center).size(24.dp)
                                                    )
                                                }
                                            }
                                        }
                                        // Preencher espaços vazios na última linha
                                        if (rowMessages.size < 3) {
                                            repeat(3 - rowMessages.size) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> { // Áudios
                        lazyItems(filteredMessages) { message ->
                            AudioMediaItem(message)
                        }
                    }
                    2 -> { // Links
                        lazyItems(filteredMessages) { message ->
                            LinkMediaItem(message)
                        }
                    }
                }
            }
            
            item {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
fun AudioMediaItem(message: Message) {
    val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    val dateText = remember(message.timestamp) { sdf.format(Date(message.timestamp)) }
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text("Mensagem de voz", fontWeight = FontWeight.SemiBold)
            Text(dateText, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        }
    }
}

@Composable
fun LinkMediaItem(message: Message) {
    val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    val dateText = remember(message.timestamp) { sdf.format(Date(message.timestamp)) }
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Link, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = message.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.SemiBold
            )
            Text(dateText, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        }
    }
}

@Composable
fun ProfilePlaceholder() {
    Box(
        modifier = Modifier
            .size(120.dp)
            .clip(CircleShape)
            .background(Color.LightGray),
        contentAlignment = Alignment.Center
    ) {
        Text("❤️", fontSize = 48.sp)
    }
}
