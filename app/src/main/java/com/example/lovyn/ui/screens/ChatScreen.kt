package com.example.lovyn.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import android.view.MotionEvent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.nativeCanvas
import android.graphics.Paint
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.luminance
import android.media.MediaPlayer
import java.io.File
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lovyn.ui.viewmodel.ChatSettingsViewModel
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.model.MessageType
import com.example.lovyn.data.model.MessageStatus
import android.util.Base64
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import coil.compose.AsyncImage


@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel = viewModel(),
    settingsViewModel: ChatSettingsViewModel = viewModel(),
    onImageClick: (String) -> Unit = {},
    onBack: () -> Unit = {}
) {
    val messages by viewModel.messages.collectAsState()
    val partnerName by viewModel.partnerName.collectAsState()
    val myName by viewModel.myName.collectAsState()
    val isOnline by viewModel.isPartnerOnline.collectAsState()
    val lastSeen by viewModel.lastSeen.collectAsState()
    val replyingTo by viewModel.replyingTo.collectAsState()
    val isRecording by viewModel.isRecording.collectAsState()
    val isRecordingLocked by viewModel.isRecordingLocked.collectAsState()

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }

    val chatId = "default_chat_id"
    val chatSettingsFlow = remember(chatId) { settingsViewModel.getSettings(chatId) }
    val chatSettings by chatSettingsFlow.collectAsState(initial = null)

    val globalBubbleColor = remember(chatSettings?.bubbleColor) {
        chatSettings?.let { Color(it.bubbleColor) } ?: Color(0xFF25D366)
    }

    var textState by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showAttachmentMenu by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showMediaPreview by remember { mutableStateOf<MediaPreviewData?>(null) }
    var hasNewMessagesBelow by remember { mutableStateOf(false) }
    var recordingDuration by remember { mutableLongStateOf(0L) }
    var pickingForMe by remember { mutableStateOf(true) }
    var showStickerPicker by remember { mutableStateOf(false) }
    var wasAtBottom by remember { mutableStateOf(true) }
    
    var editingMessage by remember { mutableStateOf<Message?>(null) }

    if (editingMessage != null) {
        var editValue by remember { mutableStateOf(editingMessage?.text ?: "") }
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Editar Mensagem") },
            text = {
                OutlinedTextField(
                    value = editValue,
                    onValueChange = { editValue = it },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.editMessage(editingMessage!!.id, editValue)
                    editingMessage = null
                }) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) { Text("Cancelar") }
            }
        )
    }

    LaunchedEffect(replyingTo) {
        if (replyingTo != null) {
            focusRequester.requestFocus()
        }
    }

    // Monitorar se está no final da conversa
    LaunchedEffect(listState.firstVisibleItemIndex) {
        val isCurrentlyAtBottom = listState.firstVisibleItemIndex == 0
        if (isCurrentlyAtBottom && !wasAtBottom) {
            hasNewMessagesBelow = false
        }
        wasAtBottom = isCurrentlyAtBottom
    }

    LaunchedEffect(messages.size) {
        if (listState.firstVisibleItemIndex > 2 && !wasAtBottom) {
            hasNewMessagesBelow = true
        } else if (wasAtBottom) {
            coroutineScope.launch {
                listState.animateScrollToItem(0)
            }
        }
    }

    fun saveWallpaperLocally(context: android.content.Context, uri: Uri): String? {
        return try {
            val fileName = "wallpaper_${System.currentTimeMillis()}.jpg"
            val file = java.io.File(context.filesDir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            file.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    val wallpaperLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            coroutineScope.launch {
                val path = saveWallpaperLocally(context, it)
                settingsViewModel.updateWallpaper(chatId, path)
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            showMediaPreview = MediaPreviewData(it, true)
        }
    }

    val videoGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            showMediaPreview = MediaPreviewData(it, false)
        }
    }

    var tempPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var tempVideoUri by remember { mutableStateOf<Uri?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        // Permissões tratadas
    }

    fun hasPermissions(vararg permissions: String): Boolean = permissions.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            tempPhotoUri?.let { showMediaPreview = MediaPreviewData(it, true) }
        }
    }

    val videoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        if (success) {
            tempVideoUri?.let { showMediaPreview = MediaPreviewData(it, false) }
        }
    }

    fun getTempUri(prefix: String, extension: String): Uri {
        val directory = java.io.File(context.cacheDir, "media").apply { mkdirs() }
        val file = java.io.File(directory, "${prefix}_${System.currentTimeMillis()}.$extension")
        try {
            if (file.exists()) {
                file.delete()
            }
            file.createNewFile()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            val startTime = System.currentTimeMillis()
            while (viewModel.isRecording.value) {
                recordingDuration = System.currentTimeMillis() - startTime
                kotlinx.coroutines.delay(100)
            }
        } else {
            recordingDuration = 0L
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Bar
        CenterAlignedTopAppBar(
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                }
            },
            title = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        partnerName.ifBlank { "Chat" },
                        style = MaterialTheme.typography.titleMedium
                    )
                    val statusText = if (isOnline) "Online" else {
                        if (lastSeen > 0) {
                            val sdf = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                            "Visto por último às ${sdf.format(java.util.Date(lastSeen))}"
                        } else {
                            "Offline"
                        }
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isOnline) Color.Green else Color.Gray
                    )
                }
            },
            actions = {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Opções")
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Mudar cor dos balões") },
                        onClick = {
                            showMenu = false
                            pickingForMe = true
                            showColorPicker = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Mudar papel de parede") },
                        onClick = {
                            showMenu = false
                            wallpaperLauncher.launch("image/*")
                        }
                    )
                }
            },
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                containerColor = Color.Transparent
            )
        )

        if (showColorPicker) {
            AlertDialog(
                onDismissRequest = { showColorPicker = false },
                title = { Text("Cor das Mensagens") },
                text = {
                    val colors = listOf(
                        Color(0xFF25D366), Color(0xFF128C7E), Color(0xFF075E54),
                        Color(0xFF34B7F1), Color(0xFF00AFF0), Color(0xFF2196F3),
                        Color(0xFFE57373), Color(0xFFF44336), Color(0xFFD32F2F),
                        Color(0xFFBA68C8), Color(0xFF9C27B0), Color(0xFF7B1FA2),
                        Color(0xFFFFB74D), Color(0xFFFF9800), Color(0xFFF57C00),
                        Color(0xFF90A4AE), Color(0xFF607D8B), Color(0xFF455A64),
                        Color(0xFFF0F0F0), Color(0xFFFFFFFF), Color(0xFF000000)
                    )

                    Column {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(50.dp),
                            modifier = Modifier.height(250.dp),
                            contentPadding = PaddingValues(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(colors.size) { index ->
                                val color = colors[index]
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .aspectRatio(1f)
                                        .background(color, RoundedCornerShape(25.dp))
                                        .clip(RoundedCornerShape(25.dp))
                                        .clickable {
                                            settingsViewModel.updateBubbleColor(chatId, color.toArgb())
                                            settingsViewModel.updatePartnerBubbleColor(chatId, color.toArgb())
                                            showColorPicker = false
                                        }
                                        .then(
                                            if (globalBubbleColor == color) {
                                                Modifier.background(Color.Black.copy(alpha = 0.2f))
                                            } else Modifier
                                        )
                                ) {
                                    if (globalBubbleColor == color) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = if (color.luminance() > 0.5f) Color.Black else Color.White,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showColorPicker = false }) { Text("Fechar") }
                }
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            // Papel de parede otimizado
            if (chatSettings?.wallpaperPath != null) {
                val wallpaperFile = remember(chatSettings?.wallpaperPath) {
                    java.io.File(chatSettings?.wallpaperPath!!)
                }
                if (wallpaperFile.exists()) {
                    AsyncImage(
                        model = wallpaperFile,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alpha = 0.4f
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (chatSettings?.wallpaperPath == null) Color(0xFF121212) else Color.Transparent)
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom),
                contentPadding = PaddingValues(
                    bottom = 12.dp,
                    top = 8.dp
                ),
                reverseLayout = true
            ) {
                items(
                    count = messages.size,
                    key = { index -> messages[index].id },
                    contentType = { index -> messages[index].type }
                ) { index ->
                    val message = messages[index]

                    // Lógica de stream (paginação)
                    if (index >= messages.size - 5) {
                        SideEffect {
                            viewModel.loadMoreMessages()
                        }
                    }

                    val nextMessage = if (index > 0) messages[index - 1] else null
                    val isGrouped = nextMessage != null &&
                            nextMessage.senderId == message.senderId &&
                            kotlin.math.abs(nextMessage.timestamp - message.timestamp) < 5000

                    val isMe = message.senderId == myName
                    val swipeState = rememberSwipeToDismissBoxState(
                        initialValue = SwipeToDismissBoxValue.Settled,
                        confirmValueChange = {
                            if (it == SwipeToDismissBoxValue.StartToEnd) {
                                viewModel.replyingTo.value = message
                                false
                            } else false
                        }
                    )

                    Column(
                        modifier = Modifier
                            .padding(top = if (isGrouped) 1.dp else 6.dp)
                            .animateItem()
                    ) {
                        SwipeToDismissBox(
                            state = swipeState,
                            backgroundContent = { },
                            content = { 
                                ChatBubble(
                                    message = message, 
                                    isMe = isMe, 
                                    bubbleColor = globalBubbleColor, 
                                    onImageClick = onImageClick,
                                    onReaction = { emoji ->
                                        viewModel.reactToMessage(message.id, emoji)
                                    }
                                ) 
                            },
                            enableDismissFromStartToEnd = true,
                            enableDismissFromEndToStart = false
                        )
                    }
                }
            }

            // Botão para ir para o fim da conversa
            val showScrollToBottom by remember {
                derivedStateOf { listState.firstVisibleItemIndex > 0 }
            }

            if (showScrollToBottom || hasNewMessagesBelow) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 16.dp, end = 16.dp)
                ) {
                    FloatingActionButton(
                        onClick = {
                            hasNewMessagesBelow = false
                            coroutineScope.launch {
                                listState.animateScrollToItem(0)
                            }
                        },
                        containerColor = if (hasNewMessagesBelow)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.surface,
                        contentColor = if (hasNewMessagesBelow)
                            Color.White
                        else
                            MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp)
                    ) {
                        BadgedBox(
                            badge = {
                                if (hasNewMessagesBelow) {
                                    Badge(
                                        containerColor = Color.Red,
                                        modifier = Modifier.offset(x = (-4).dp, y = (-4).dp)
                                    ) {
                                        Text("!")
                                    }
                                }
                            }
                        ) {
                            Icon(
                                Icons.Default.KeyboardArrowDown,
                                contentDescription = "Ir para mensagens recentes"
                            )
                        }
                    }
                }
            }
        }

        Surface(
            tonalElevation = 2.dp,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface)
                    .shadow(8.dp, clip = false)
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
            ) {
                if (replyingTo != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (replyingTo?.senderId == partnerName) partnerName else "Você",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = replyingTo?.text ?: "",
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            IconButton(onClick = { viewModel.replyingTo.value = null }) {
                                Icon(Icons.Default.Close, contentDescription = "Fechar")
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        IconButton(onClick = { showAttachmentMenu = true }) {
                            Icon(Icons.Default.Add, contentDescription = "Adicionar mídia")
                        }
                        DropdownMenu(
                            expanded = showAttachmentMenu,
                            onDismissRequest = { showAttachmentMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Galeria (Foto)") },
                                leadingIcon = { Icon(Icons.Default.PhotoLibrary, null) },
                                onClick = {
                                    showAttachmentMenu = false
                                    galleryLauncher.launch("image/*")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Câmera (Foto)") },
                                leadingIcon = { Icon(Icons.Default.CameraAlt, null) },
                                onClick = {
                                    showAttachmentMenu = false
                                    if (hasPermissions(Manifest.permission.CAMERA)) {
                                        val uri = getTempUri("photo", "jpg")
                                        tempPhotoUri = uri
                                        cameraLauncher.launch(uri)
                                    } else {
                                        permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Galeria (Vídeo)") },
                                leadingIcon = { Icon(Icons.Default.VideoLibrary, null) },
                                onClick = {
                                    showAttachmentMenu = false
                                    videoGalleryLauncher.launch("video/*")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Câmera (Vídeo)") },
                                leadingIcon = { Icon(Icons.Default.Videocam, null) },
                                onClick = {
                                    showAttachmentMenu = false
                                    if (hasPermissions(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) {
                                        val uri = getTempUri("video", "mp4")
                                        tempVideoUri = uri
                                        videoLauncher.launch(uri)
                                    } else {
                                        permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Figurinhas") },
                                leadingIcon = { Icon(Icons.Default.EmojiEmotions, null) },
                                onClick = {
                                    showAttachmentMenu = false
                                    showStickerPicker = true
                                }
                            )
                        }
                    }

                    if (isRecording) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Mic,
                                contentDescription = null,
                                tint = Color.Red,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            val minutes = (recordingDuration / 1000) / 60
                            val seconds = (recordingDuration / 1000) % 60
                            Text(
                                text = String.format("%02d:%02d", minutes, seconds),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.Red
                            )
                            Spacer(Modifier.weight(1f))
                            if (isRecordingLocked) {
                                TextButton(onClick = { viewModel.stopRecording(false) }) {
                                    Text("Cancelar", color = Color.Gray)
                                }
                            } else {
                                Text(
                                    text = "Deslize ← para cancelar ou ↑ para travar",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray
                                )
                            }
                        }
                    } else {
                        TextField(
                            value = textState,
                            onValueChange = { textState = it },
                            placeholder = { Text("Mensagem") },
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester)
                                .clip(RoundedCornerShape(24.dp)),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Send
                            ),
                            colors = TextFieldDefaults.colors(
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            )
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp).height(0.dp))

                    if (textState.isBlank()) {
                        IconButton(onClick = {
                            if (hasPermissions(Manifest.permission.CAMERA)) {
                                val uri = getTempUri("photo", "jpg")
                                tempPhotoUri = uri
                                cameraLauncher.launch(uri)
                            } else {
                                permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                            }
                        }) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Câmera", tint = Color.Gray)
                        }
                    }

                    if (textState.isNotBlank()) {
                        IconButton(
                            onClick = {
                                viewModel.sendMessage(textState)
                                textState = ""
                            },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar")
                        }
                    } else {
                        var startY by remember { mutableFloatStateOf(0f) }
                        var startX by remember { mutableFloatStateOf(0f) }
                        var isCanceled by remember { mutableStateOf(false) }

                        Box(contentAlignment = Alignment.Center) {
                            if (isRecording && !isRecordingLocked) {
                                Icon(
                                    Icons.Default.LockOpen,
                                    contentDescription = null,
                                    modifier = Modifier.offset(y = (-70).dp).size(20.dp),
                                    tint = Color.Gray.copy(alpha = 0.5f)
                                )
                                Icon(
                                    Icons.Default.KeyboardArrowUp,
                                    contentDescription = null,
                                    modifier = Modifier.offset(y = (-50).dp).size(20.dp),
                                    tint = Color.Gray.copy(alpha = 0.5f)
                                )
                            }
                            
                            IconButton(
                                onClick = {
                                    if (isRecordingLocked) {
                                        viewModel.stopRecording(true)
                                    }
                                },
                                modifier = Modifier
                                    .pointerInteropFilter {
                                        if (isRecordingLocked) return@pointerInteropFilter false
                                        
                                        when (it.action) {
                                            MotionEvent.ACTION_DOWN -> {
                                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                                    startY = it.rawY
                                                    startX = it.rawX
                                                    isCanceled = false
                                                    viewModel.startRecording()
                                                } else {
                                                    permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                                }
                                                true
                                            }
                                            MotionEvent.ACTION_MOVE -> {
                                                if (isRecording && !isRecordingLocked) {
                                                    val diffY = startY - it.rawY
                                                    val diffX = startX - it.rawX
                                                    
                                                    if (diffY > 150) {
                                                        viewModel.toggleRecordLock()
                                                    } else if (diffX > 150) {
                                                        isCanceled = true
                                                        viewModel.stopRecording(false)
                                                    }
                                                }
                                                true
                                            }
                                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                                if (isRecording && !isRecordingLocked && !isCanceled) {
                                                    viewModel.stopRecording(true)
                                                }
                                                true
                                            }
                                            else -> false
                                        }
                                    },
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = if (isRecording) Color.Red else MaterialTheme.colorScheme.primary,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    if (isRecordingLocked) Icons.AutoMirrored.Filled.Send 
                                    else if (isRecording) Icons.Default.Mic 
                                    else Icons.Default.MicNone,
                                    contentDescription = "Gravar Áudio"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMediaPreview != null) {
        MediaPreviewDialog(
            data = showMediaPreview!!,
            onDismiss = { showMediaPreview = null },
            onSend = { caption ->
                val data = showMediaPreview!!
                if (data.isImage) {
                    viewModel.sendImage(data.uri, caption)
                } else {
                    viewModel.sendVideo(data.uri, caption)
                }
                showMediaPreview = null
            }
        )
    }

    if (showStickerPicker) {
        StickerPickerDialog(
            onDismiss = { showStickerPicker = false },
            onStickerSelected = { stickerUrl ->
                viewModel.sendSticker(stickerUrl)
                showStickerPicker = false
            }
        )
    }
}


data class MediaPreviewData(val uri: Uri, val isImage: Boolean)

@Composable
fun MediaPreviewDialog(
    data: MediaPreviewData,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit
) {
    var caption by remember { mutableStateOf("") }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            color = Color.Black,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars) // Garante que não fique sob status/nav bars
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding() // Garante que o conteúdo suba com o teclado
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Fechar", tint = Color.White)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (data.isImage) {
                        val context = LocalContext.current
                        val bitmap = remember(data.uri) {
                            try {
                                context.contentResolver.openInputStream(data.uri)?.use {
                                    BitmapFactory.decodeStream(it)
                                }
                            } catch (e: Exception) {
                                e.printStackTrace()
                                null
                            }
                        }
                        bitmap?.let {
                            Image(
                                bitmap = it.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.PlayCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(64.dp))
                        }
                    }
                }

                Surface(
                    color = Color.Black.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextField(
                            value = caption,
                            onValueChange = { caption = it },
                            placeholder = { Text("Adicione uma legenda...", color = Color.LightGray) },
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(24.dp)),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Send
                            ),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFF202020),
                                unfocusedContainerColor = Color(0xFF202020),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = { onSend(caption) },
                            modifier = Modifier
                                .size(48.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                            colors = IconButtonDefaults.iconButtonColors(
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StickerPickerDialog(
    onDismiss: () -> Unit,
    onStickerSelected: (String) -> Unit
) {
    // Lista de figurinhas com URLs reais (substitua pelas suas)
    val stickers = listOf(
        "https://cdn-icons-png.flaticon.com/512/3233/3233483.png",
        "https://cdn-icons-png.flaticon.com/512/3233/3233486.png",
        "https://cdn-icons-png.flaticon.com/512/3233/3233488.png",
        "https://cdn-icons-png.flaticon.com/512/3233/3233491.png",
        "https://cdn-icons-png.flaticon.com/512/3233/3233494.png",
        "https://cdn-icons-png.flaticon.com/512/3233/3233497.png",
        "https://cdn-icons-png.flaticon.com/512/3233/3233500.png",
        "https://cdn-icons-png.flaticon.com/512/3233/3233503.png",
        "https://cdn-icons-png.flaticon.com/512/3233/3233506.png",
        "https://cdn-icons-png.flaticon.com/512/3233/3233509.png",
        "https://cdn-icons-png.flaticon.com/512/3233/3233512.png",
        "https://cdn-icons-png.flaticon.com/512/3233/3233515.png"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(400.dp)
                .clip(RoundedCornerShape(16.dp)),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Text(
                    text = "Escolha uma figurinha",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(stickers) { stickerUrl ->
                        Card(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clickable { onStickerSelected(stickerUrl) },
                            shape = RoundedCornerShape(12.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = stickerUrl,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Fechar")
                }
            }
        }
    }
}

@Composable
fun AudioPlayer(mediaUrl: String?) {
    var isPlaying by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var duration by remember { mutableIntStateOf(1) }
    var currentPosition by remember { mutableIntStateOf(0) }

    val mediaPlayer = remember { MediaPlayer() }
    val context = LocalContext.current

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            while (isPlaying) {
                currentPosition = mediaPlayer.currentPosition
                progress = currentPosition.toFloat() / duration
                kotlinx.coroutines.delay(100)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            mediaPlayer.release()
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(4.dp)
            .fillMaxWidth()
    ) {
        IconButton(onClick = {
            if (isPlaying) {
                mediaPlayer.pause()
                isPlaying = false
            } else {
                try {
                    mediaPlayer.reset()
                    if (mediaUrl?.startsWith("/") == true) {
                        mediaPlayer.setDataSource(mediaUrl)
                    } else if (mediaUrl != null) {
                        val bytes = Base64.decode(mediaUrl, Base64.DEFAULT)
                        val tempFile = File.createTempFile("temp_audio", ".mp3", context.cacheDir)
                        tempFile.writeBytes(bytes)
                        mediaPlayer.setDataSource(tempFile.absolutePath)
                    }
                    mediaPlayer.prepare()
                    duration = mediaPlayer.duration
                    mediaPlayer.start()
                    isPlaying = true
                    mediaPlayer.setOnCompletionListener {
                        isPlaying = false
                        currentPosition = 0
                        progress = 0f
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }) {
            Icon(
                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.LightGray.copy(alpha = 0.5f)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val currMin = (currentPosition / 1000) / 60
                val currSec = (currentPosition / 1000) % 60
                val durMin = (duration / 1000) / 60
                val durSec = (duration / 1000) % 60

                Text(
                    text = String.format("%02d:%02d", currMin, currSec),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray
                )
                Text(
                    text = String.format("%02d:%02d", durMin, durSec),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))
        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.Gray)
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ChatBubble(
    message: Message,
    isMe: Boolean,
    bubbleColor: Color,
    onImageClick: (String) -> Unit = {},
    onReaction: (String?) -> Unit = {},
    onEdit: (Message) -> Unit = {}
) {
    val alignment = if (isMe) Alignment.End else Alignment.Start
    val shape = if (isMe) {
        RoundedCornerShape(16.dp, 16.dp, 0.dp, 16.dp)
    } else {
        RoundedCornerShape(16.dp, 16.dp, 16.dp, 0.dp)
    }
    
    var showReactionPicker by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = alignment
    ) {
        Box {
            Surface(
                color = bubbleColor,
                shape = shape,
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { if (isMe && message.type == MessageType.TEXT) showMenu = true },
                        onDoubleClick = { showReactionPicker = true }
                    )
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    if (message.replyToText != null) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.padding(bottom = 4.dp)
                        ) {
                            Text(
                                text = message.replyToText,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp),
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }

                    when (message.type) {
                        MessageType.IMAGE, MessageType.VIDEO -> {
                            val context = LocalContext.current
                            val bitmap = remember(message.mediaUrl) {
                                try {
                                    val data = message.mediaUrl ?: ""
                                    when {
                                        data.startsWith("/") || data.startsWith("file:") -> {
                                            if (message.type == MessageType.VIDEO) {
                                                val retriever = android.media.MediaMetadataRetriever()
                                                try {
                                                    retriever.setDataSource(data)
                                                    retriever.getFrameAtTime(0)
                                                } catch (e: Exception) {
                                                    null
                                                } finally {
                                                    retriever.release()
                                                }
                                            } else {
                                                val b = BitmapFactory.decodeFile(data)
                                                try {
                                                    val exif = ExifInterface(data)
                                                    val orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                                                    val matrix = Matrix()
                                                    when (orientation) {
                                                        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                                                        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                                                        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                                                    }
                                                    if (orientation != ExifInterface.ORIENTATION_NORMAL) {
                                                        android.graphics.Bitmap.createBitmap(b, 0, 0, b.width, b.height, matrix, true)
                                                    } else b
                                                } catch (e: Exception) {
                                                    b
                                                }
                                            }
                                        }
                                        data.length > 200 && (data.startsWith("/") || data.startsWith("iVBO") || data.startsWith("/9j/")) -> {
                                            val cleanBase64 = data.replace("\n", "").replace("\r", "")
                                            val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
                                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                        }
                                        else -> null
                                    }
                                } catch (e: Exception) {
                                    null
                                }
                            }

                            Box(modifier = Modifier.fillMaxWidth().height(200.dp)) {
                                bitmap?.let {
                                    Image(
                                        bitmap = it.asImageBitmap(),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onImageClick(message.id) },
                                        contentScale = ContentScale.Crop
                                    )
                                    if (message.type == MessageType.VIDEO) {
                                        Icon(
                                            Icons.Default.PlayCircle,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.align(Alignment.Center).size(48.dp)
                                        )
                                    }
                                } ?: Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Gray.copy(alpha = 0.3f), RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (message.type == MessageType.VIDEO) Icons.Default.VideoLibrary else Icons.Default.Image,
                                        contentDescription = null,
                                        tint = Color.Gray
                                    )
                                }
                            }

                            if (message.text.isNotBlank() && message.text != "Foto" && message.text != "Vídeo") {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = message.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (bubbleColor.luminance() > 0.5f) Color.Black else Color.White
                                )
                            }
                        }
                        MessageType.AUDIO -> {
                            AudioPlayer(message.mediaUrl)
                        }
                        MessageType.STICKER -> {
                            Box(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                                AsyncImage(
                                    model = message.mediaUrl,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                            }
                        }
                        else -> {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (bubbleColor.luminance() > 0.5f) Color.Black else Color.White
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (message.isEdited) {
                            Text(
                                "editada  ",
                                style = MaterialTheme.typography.labelSmall,
                                fontStyle = FontStyle.Italic,
                                color = (if (bubbleColor.luminance() > 0.5f) Color.Black else Color.White).copy(alpha = 0.5f)
                            )
                        }
                        val sdf = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                        Text(
                            text = sdf.format(java.util.Date(message.timestamp)),
                            style = MaterialTheme.typography.labelSmall,
                            color = (if (bubbleColor.luminance() > 0.5f) Color.Black else Color.White).copy(alpha = 0.6f)
                        )
                        if (isMe) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = when (message.status) {
                                    MessageStatus.PENDING -> Icons.Default.Schedule
                                    MessageStatus.SENT -> Icons.Default.Check
                                    MessageStatus.DELIVERED -> Icons.Default.DoneAll
                                },
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = if (message.status == MessageStatus.DELIVERED) Color.Cyan else (if (bubbleColor.luminance() > 0.5f) Color.Black else Color.White).copy(alpha = 0.6f)
                            )
                        }
                    }
                }
                
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Editar") },
                        onClick = {
                            showMenu = false
                            onEdit(message)
                        }
                    )
                }
            }
            
            // Reação exibida no canto
            if (message.reaction != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .align(if (isMe) Alignment.BottomStart else Alignment.BottomEnd)
                        .offset(y = 8.dp, x = if (isMe) 8.dp else (-8).dp)
                        .shadow(2.dp, CircleShape)
                ) {
                    Text(
                        text = message.reaction,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        fontSize = 12.sp
                    )
                }
            }
        }

        if (showReactionPicker) {
            ReactionPicker(
                onEmojiSelected = { 
                    onReaction(it)
                    showReactionPicker = false
                },
                onDismiss = { showReactionPicker = false }
            )
        }
    }
}

@Composable
fun ReactionPicker(onEmojiSelected: (String?) -> Unit, onDismiss: () -> Unit) {
    val emojis = listOf("❤️", "😂", "😮", "😢", "🙏", "🔥", "👍")
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Row(
                modifier = Modifier.padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                emojis.forEach { emoji ->
                    Text(
                        text = emoji,
                        fontSize = 28.sp,
                        modifier = Modifier
                            .clickable { onEmojiSelected(emoji) }
                            .padding(4.dp)
                    )
                }
                // Opção para remover reação
                IconButton(onClick = { onEmojiSelected(null) }) {
                    Icon(Icons.Default.Close, contentDescription = "Remover Reação", modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
