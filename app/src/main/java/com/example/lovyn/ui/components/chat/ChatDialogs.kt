package com.example.lovyn.ui.components.chat

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.lovyn.util.StickerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun LocalStickerPicker(onDismiss: () -> Unit, onStickerSelected: (String) -> Unit) {
    val context = LocalContext.current
    var stickers by remember { mutableStateOf<List<File>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val list = StickerManager.listStickers(context)
            withContext(Dispatchers.Main) {
                stickers = list
                isLoading = false
            }
        }
    }

    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp))
        }
    } else if (stickers.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Nenhuma figurinha encontrada", color = Color.Gray)
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(80.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(8.dp)
        ) {
            items(stickers) { stickerFile ->
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onStickerSelected(stickerFile.absolutePath) }
                ) {
                    AsyncImage(
                        model = stickerFile,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }
            }
        }
    }
}

@Composable
fun ThemePickerDialog(onDismiss: () -> Unit, onThemeSelected: (Color, Color) -> Unit) {
    val themes = listOf(
        Pair(Color(0xFFE7FFDB), Color(0xFFFFFFFF)), // WhatsApp Light
        Pair(Color(0xFF202C33), Color(0xFF111B21)), // WhatsApp Dark
        Pair(Color(0xFFEEF1FF), Color(0xFFD2DAFF)), // Lovyn Blue
        Pair(Color(0xFFFFEBF0), Color(0xFFFFD1DC)), // Lovyn Pink
        Pair(Color(0xFFF0F2F5), Color(0xFFFFFFFF)), // Facebook
        Pair(Color(0xFF0084FF), Color(0xFF007AFF))  // Messenger
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Escolher Tema") },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.height(300.dp),
                contentPadding = PaddingValues(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(themes) { theme ->
                    Box(
                        modifier = Modifier
                            .height(80.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(theme.second)
                            .clickable { onThemeSelected(theme.first, theme.second) }
                            .padding(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp, 30.dp)
                                .clip(RoundedCornerShape(8.dp, 8.dp, 4.dp, 8.dp))
                                .background(theme.first)
                                .align(Alignment.CenterEnd)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperPickerDialog(
    currentWallpaperPath: String?,
    currentDimLevel: Float,
    onWallpaperSelected: (String) -> Unit,
    onDimLevelChanged: (Float) -> Unit,
    onRemoveWallpaper: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var dimLevel by remember { mutableFloatStateOf(currentDimLevel) }
    val context = LocalContext.current

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedUri = uri
            val path = uri.toString()
            onWallpaperSelected(path)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Papel de Parede") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (currentWallpaperPath != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, Color.Gray.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    ) {
                        AsyncImage(
                            model = File(currentWallpaperPath),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            alpha = 1f - dimLevel.coerceIn(0f, 1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Button(
                    onClick = { galleryLauncher.launch("image/*") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Escolher da Galeria")
                }

                Spacer(Modifier.height(16.dp))

                Text("Escurecimento", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(4.dp))
                Slider(
                    value = dimLevel,
                    onValueChange = { dimLevel = it },
                    onValueChangeFinished = { onDimLevelChanged(dimLevel) },
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("0%", style = MaterialTheme.typography.bodySmall)
                    Text("100%", style = MaterialTheme.typography.bodySmall)
                }

                if (currentWallpaperPath != null) {
                    Spacer(Modifier.height(12.dp))
                    TextButton(
                        onClick = {
                            onRemoveWallpaper()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)
                    ) {
                        Text("Remover Papel de Parede")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}
