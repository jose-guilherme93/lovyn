package com.example.lovyn.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Parcelable
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*

import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import coil.compose.AsyncImage
import com.example.lovyn.data.local.entity.ChatSettings
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.model.MessageStatus
import com.example.lovyn.data.model.MessageType
import com.example.lovyn.network.ConnectionQuality
import com.example.lovyn.ui.components.MessageSearchSheet
import com.example.lovyn.ui.components.chat.*
import com.example.lovyn.ui.viewmodel.ChatSettingsViewModel
import com.example.lovyn.util.StickerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import java.io.File
import androidx.media3.common.util.UnstableApi

@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun ChatScreen(
    viewModel: ChatViewModel = viewModel(),
    settingsViewModel: ChatSettingsViewModel = viewModel(),
    partnerId: String? = null,
    highlightMessageId: String? = null,
    capturedMedia: MediaPreviewData? = null,
    onMediaHandled: () -> Unit = {},
    onImageClick: (String) -> Unit = {},
    onCameraOpen: () -> Unit = {},
    onBack: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onNavigateToMedia: () -> Unit = {},
    onNavigateToCall: () -> Unit = {},
) {
    val isSearchActive by viewModel.isSearchActive.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val searchResultCount by viewModel.searchResultCount.collectAsState()
    val highlightedMessageId by viewModel.highlightedMessageId.collectAsState()

    val messages by viewModel.messages.collectAsState()
    val dateGroupedMessages by viewModel.dateGroupedMessages.collectAsState()
    val selectedMessageIds by viewModel.selectedMessageIds.collectAsState()
    val isSelectAllMode by viewModel.isSelectAllMode.collectAsState()
    val showDeleteConfirmation by viewModel.showDeleteConfirmation.collectAsState()
    val selectedTimerDuration by viewModel.selectedTimerDuration.collectAsState()

    var pendingMediaUri by remember { mutableStateOf<Uri?>(null) }
    var pendingMediaType by remember { mutableStateOf<String?>(null) }

    // Audio state — collected once at screen level, not per-item
    val currentlyPlayingUrl by viewModel.currentlyPlayingUrl.collectAsState()
    val isAudioPlaying by viewModel.isPlaying.collectAsState()
    val playbackProgress by viewModel.playbackProgress.collectAsState()
    val playbackDuration by viewModel.playbackDuration.collectAsState()
    val chatSettings by remember(partnerId) { 
        settingsViewModel.getSettings(partnerId ?: "Partner") 
    }.collectAsState()
    val partnerName by viewModel.partnerName.collectAsState()
    val connectionQuality by viewModel.connectionQuality.collectAsState()
    val pendingCount by viewModel.pendingCount.collectAsState()
    val partnerPhotoPath by viewModel.partnerPhotoPath.collectAsState()
    
    val isOnline by viewModel.isPartnerOnline.collectAsState()
    val partnerUuid by viewModel.partnerUuid.collectAsState()
    val isTyping by viewModel.isPartnerTyping.collectAsState()
    val isRecordingAudio by viewModel.isPartnerRecordingAudio.collectAsState()
    val isRecordingVideo by viewModel.isPartnerRecordingVideo.collectAsState()
    val isPaused by viewModel.isPartnerInChat.collectAsState()
    val lastSeen by viewModel.lastSeen.collectAsState()
    val myName by viewModel.myName.collectAsState()
    val hasFailedMessages by viewModel.hasFailedMessages.collectAsState()

    var textState by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }

    // Read receipts
    // With reverseLayout=true: index 0 = newest (bottom), higher index = older (top)
    val shouldLoadMore by remember {
        derivedStateOf {
            val total = messages.size + dateGroupedMessages.size
            val firstVisible = listState.firstVisibleItemIndex
            val visibleCount = listState.layoutInfo.visibleItemsInfo.size
            total > 0 && !viewModel.isLoadingMore.value && viewModel.hasMore.value &&
                (firstVisible + visibleCount) >= total - 5
        }
    }
    LaunchedEffect(shouldLoadMore, viewModel.hasMore, viewModel.isLoadingMore) {
        if (shouldLoadMore && viewModel.hasMore.value && !viewModel.isLoadingMore.value) {
            viewModel.loadMoreMessages()
        }
    }

    // Read receipts: detect first visible incoming (non-me) message and send receipt
    val visibleMessages by remember {
        derivedStateOf {
            val visibleItems = listState.layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) return@derivedStateOf null
            
            visibleItems.firstNotNullOfOrNull { item ->
                messages.find { it.id == item.key }
            }
        }
    }
    LaunchedEffect(visibleMessages) {
        val msg = visibleMessages ?: return@LaunchedEffect
        if (!msg.isDeleted && msg.senderId != myName && msg.status != MessageStatus.READ) {
            viewModel.sendReadReceipt(msg.id)
        }
    }

    // Selection Mode State
    val isSelectionMode by remember { derivedStateOf { selectedMessageIds.isNotEmpty() } }

    // UI States
    var showEmojiPicker by remember { mutableStateOf(false) }
    var showStickerPicker by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }
    var showWallpaperPicker by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf<Message?>(null) }
    var editingMessage by remember { mutableStateOf<Message?>(null) }
    var showTimerPicker by remember { mutableStateOf(false) }

    // Media States
    val isRecording by viewModel.isRecording.collectAsState()
    val isRecordingLocked by viewModel.isRecordingLocked.collectAsState()
    val isVideoNoteRecording by viewModel.isRecordingVideoNote.collectAsState()
    val isVideoNoteLocked by viewModel.isRecordingVideoNoteLocked.collectAsState()
    
    val recordingDuration by viewModel.recordingDuration.collectAsState()
    var videoNotePreviewUri by remember { mutableStateOf<Uri?>(null) }
    var isVideoNoteCanceled by remember { mutableStateOf(false) }

    val initialMediaPreview = capturedMedia
    val onCloseMediaPreview = onMediaHandled

    LaunchedEffect(initialMediaPreview) {
        if (initialMediaPreview != null) {
            // Handle media preview if needed, or viewModel.sendImage(...)
            // viewModel.sendImage(initialMediaPreview.uri, "", initialMediaPreview.isImage)
            onCloseMediaPreview()
        }
    }

    // Video Note Recording State
    var videoNoteIsRecording by remember { mutableStateOf(false) }

    val clipboardManager = LocalClipboardManager.current

    // Media Pickers
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.sendImage(it, "", false) }
    }

    // Gallery picker for photos/videos using GetContent (simpler and more compatible)
    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { 
            pendingMediaUri = it
            pendingMediaType = context.contentResolver.getType(it) ?: ""
        }
    }

    // Document picker for files
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { 
            pendingMediaUri = it
            pendingMediaType = "application/octet-stream"
        }
    }

    // GIF picker
    val gifPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { 
            pendingMediaUri = it
            pendingMediaType = "image/gif"
        }
    }

    // Attachment bottom sheet state
    var showAttachmentSheet by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.all { it }) {
            // Permissions granted
        } else {
            Toast.makeText(context, "Permissões negadas", Toast.LENGTH_SHORT).show()
        }
    }

    fun clearSelection() {
        viewModel.deselectAll()
    }

    fun toggleMessageSelection(message: Message) {
        viewModel.toggleSelection(message.id)
    }

    fun deleteSelectedMessages() {
        viewModel.requestDeleteSelected()
    }

    fun copySelectedMessages() {
        val selected = messages.filter { selectedMessageIds.contains(it.id) }
        val text = selected.sortedBy { it.timestamp }.joinToString("\n") { it.text }
        clipboardManager.setText(AnnotatedString(text))
        clearSelection()
        Toast.makeText(context, "Mensagens copiadas", Toast.LENGTH_SHORT).show()
    }

    // Chat Theme Colors
    val myBubbleColor = remember(chatSettings.bubbleColor) {
        if (chatSettings.bubbleColor == -14112101) Color(0xFF005C4B) // Verde escuro (WhatsApp style)
        else Color(chatSettings.bubbleColor)
    }
    val partnerBubbleColor = remember(chatSettings.partnerBubbleColor) {
        if (chatSettings.partnerBubbleColor == -1052689) Color(0xFF202C33) // Cinza muito escuro (WhatsApp style)
        else Color(chatSettings.partnerBubbleColor)
    }

    val myBubbleBrush = remember(myBubbleColor) { Brush.linearGradient(listOf(myBubbleColor, myBubbleColor.copy(alpha = 0.85f))) }
    val partnerBubbleBrush = remember(partnerBubbleColor) { Brush.linearGradient(listOf(partnerBubbleColor, partnerBubbleColor.copy(alpha = 0.85f))) }

    // Wallpaper state
    var wallpaperExists by remember { mutableStateOf(false) }
    LaunchedEffect(chatSettings.wallpaperPath) {
        wallpaperExists = withContext(Dispatchers.IO) {
            chatSettings.wallpaperPath?.let { File(it).exists() } ?: false
        }
    }
    val wallpaperAlpha = remember(chatSettings.wallpaperDimLevel) {
        1f - chatSettings.wallpaperDimLevel.coerceIn(0f, 1f)
    }

    Scaffold(
        topBar = {
            Column {
                if (com.example.lovyn.util.DebugModeProvider.isDebugMode(context)) {
                    com.example.lovyn.ui.components.DebugBanner()
                }

                ChatTopBar(
                isSelectionMode = isSelectionMode,
                selectedCount = selectedMessageIds.size,
                isSelectAllMode = isSelectAllMode,
                partnerName = partnerName,
                partnerPhotoPath = partnerPhotoPath,
                isOnline = isOnline,
                lastSeen = lastSeen,
                isTyping = isTyping,
                isRecordingAudio = isRecordingAudio,
                isRecordingVideo = isRecordingVideo,
                isPaused = isPaused,
                onBack = onBack,
                onClearSelection = ::clearSelection,
                onSelectAllToggle = { if (isSelectAllMode) viewModel.deselectAll() else viewModel.selectAll() },
                onDeleteSelected = ::deleteSelectedMessages,
                onCopySelected = ::copySelectedMessages,
                onSearchToggle = { viewModel.isSearchActive.value = it; if (!it) viewModel.searchQuery.value = "" },
                searchQuery = searchQuery,
                onSearchQueryChange = { viewModel.searchQuery.value = it },
                isSearchActive = isSearchActive,
                connectionQuality = connectionQuality,
                pendingCount = pendingCount,
                onMoreClick = { showMoreMenu = true },
                onProfileClick = onProfileClick,
                onCallClick = {
                    val intent = Intent(context, com.example.lovyn.ui.CallActivity::class.java).apply {
                        putExtra("PARTNER_NAME", partnerName)
                        putExtra("PARTNER_UUID", partnerUuid)
                        putExtra("ACTION", "START_CALL")
                    }
                    context.startActivity(intent)
                },
                isDebugMode = com.example.lovyn.util.DebugModeProvider.isDebugMode(context)
            )
            }
        },
        bottomBar = {
            @UnstableApi
            ChatBottomBar(
                textState = textState,
                onTextChange = { textState = it; viewModel.setTyping(it.isNotBlank()) },
                replyingTo = viewModel.replyingTo.collectAsState().value,
                editingMessage = editingMessage,
                onCloseReplyOrEdit = { editingMessage = null; viewModel.replyingTo.value = null; if (editingMessage != null) textState = "" },
                onAttachmentClick = { showAttachmentSheet = true },
                onCameraLongClick = { 
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        isVideoNoteCanceled = false
                        viewModel.isRecordingVideoNote.value = true
                    } else {
                        permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                    }
                },
                onCameraClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        onCameraOpen()
                    } else {
                        permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                    }
                },
                onVideoNoteStop = { isCanceled ->
                    if (isCanceled) {
                        isVideoNoteCanceled = true
                        viewModel.isRecordingVideoNote.value = false
                        videoNotePreviewUri = null
                    } else {
                        viewModel.isRecordingVideoNoteLocked.value = false
                    }
                },
                onVideoNoteLock = { viewModel.isRecordingVideoNoteLocked.value = true },
                onSendClick = {
                    if (isRecording) {
                        viewModel.stopRecording(true)
                    } else if (editingMessage != null) {
                        viewModel.editMessage(editingMessage!!.id, textState)
                        editingMessage = null
                        textState = ""
                    } else {
                        viewModel.sendMessage(textState)
                        textState = ""
                    }
                },
                onMicDown = { _, _ -> 
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        viewModel.startRecording() 
                    } else {
                        permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                    }
                },
                onMicMove = { _, _ -> /* Mic drag logic handled in component */ },
                onMicUp = { isCanceled -> viewModel.stopRecording(!isCanceled) },
                onMicLock = { viewModel.toggleRecordLock() },
                isRecording = isRecording,
                isRecordingLocked = isRecordingLocked,
                recordingDuration = recordingDuration,
                isVideoNoteRecording = isVideoNoteRecording,
                isVideoNoteLocked = isVideoNoteLocked,
                showEmojiPicker = showEmojiPicker,
                onEmojiPickerToggle = { showEmojiPicker = it },
                onEmojiSelected = { textState += it },
                onStickerSelected = { viewModel.sendSticker(it); showEmojiPicker = false },
                onStickerToggle = { showStickerPicker = it },
                showStickerPicker = showStickerPicker,
                focusRequester = focusRequester,
                onImagePasted = { viewModel.sendImage(it, "", false) }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            // Offline banner
            if (connectionQuality == ConnectionQuality.OFFLINE) {
                Surface(
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                    color = Color(0xFFF44336).copy(alpha = 0.9f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.WifiOff, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        val bannerText = if (pendingCount > 0) "Offline — $pendingCount mensagens serão enviadas quando a conexão retornar"
                            else "Offline — mensagens serão enviadas quando a conexão retornar"
                        Text(bannerText, color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Wallpaper
            if (wallpaperExists) {
                AsyncImage(
                    model = File(chatSettings.wallpaperPath!!),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alpha = wallpaperAlpha
                )
            } else {
                Box(modifier = Modifier.fillMaxSize().background(Color(chatSettings.bubbleColor).copy(alpha = 0.1f)))
            }

            @UnstableApi
            MessageList(
                dateGroupedMessages = dateGroupedMessages,
                listState = listState,
                myId = myName,
                highlightedMessageId = highlightedMessageId,
                selectedMessageIds = selectedMessageIds,
                isSelectionMode = isSelectionMode,
                myBubbleColor = myBubbleColor,
                partnerBubbleColor = partnerBubbleColor,
                myBubbleBrush = myBubbleBrush,
                partnerBubbleBrush = partnerBubbleBrush,
                onImageClick = onImageClick,
                onReply = { viewModel.replyingTo.value = it },
                onEdit = { editingMessage = it; textState = it.text },
                onReplyClick = { id -> 
                    viewModel.highlightedMessageId.value = id
                    scope.launch {
                        val index = messages.indexOfFirst { it.id == id }
                        // Note: scroll index will be slightly off due to headers, 
                        // but animateScrollToItem with key would be better.
                        // For now we use the index in the flat list which is an approximation.
                        if (index != -1) listState.animateScrollToItem(index)
                        delay(2000)
                        viewModel.highlightedMessageId.value = null
                    }
                },
                onStickerTap = { /* Sticker action */ },
                onToggleSelection = ::toggleMessageSelection,
                viewModel = viewModel,
                currentlyPlayingUrl = currentlyPlayingUrl,
                isPlaying = isAudioPlaying,
                playbackProgress = playbackProgress,
                playbackDuration = playbackDuration
            )

            if (pendingMediaUri != null) {
                MediaPreviewOverlay(
                    uri = pendingMediaUri!!,
                    mimeType = pendingMediaType ?: "",
                    timerDuration = selectedTimerDuration,
                    onTimerClick = { showTimerPicker = true },
                    onCancel = { pendingMediaUri = null },
                    onSend = { caption ->
                        val uri = pendingMediaUri!!
                        val type = pendingMediaType ?: ""
                        when {
                            type == "image/gif" -> viewModel.sendGif(uri)
                            type.startsWith("image/") -> viewModel.sendImage(uri, caption, false)
                            type.startsWith("video/") -> viewModel.sendVideo(uri, caption, null)
                            else -> viewModel.sendFile(uri, null)
                        }
                        pendingMediaUri = null
                    }
                )
            }

            if (hasFailedMessages) {
                Surface(
                    modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(bottom = 56.dp),
                    color = Color(0xFFF44336).copy(alpha = 0.9f),
                    onClick = { viewModel.retryAllFailed() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.Refresh, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Tentar novamente todas as mensagens", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (isSearchActive) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    MessageSearchSheet(
                        searchQuery = searchQuery,
                        onQueryChange = { viewModel.searchQuery.value = it },
                        results = searchResults,
                        resultCount = searchResultCount,
                        onResultClick = { messageId ->
                            viewModel.highlightedMessageId.value = messageId
                            viewModel.isSearchActive.value = false
                            scope.launch {
                                val index = messages.indexOfFirst { it.id == messageId }
                                if (index != -1) listState.animateScrollToItem(index)
                                delay(2000)
                                viewModel.highlightedMessageId.value = null
                            }
                        },
                        onClose = { viewModel.isSearchActive.value = false; viewModel.searchQuery.value = "" }
                    )
                }
            }

            if (isVideoNoteRecording) {
                @UnstableApi
            VideoNoteRecorderOverlay(
                    isPreviewMode = videoNotePreviewUri != null,
                    isLocked = isVideoNoteLocked,
                    duration = recordingDuration,
                    previewUri = videoNotePreviewUri,
                    onClose = {
                        isVideoNoteCanceled = true
                        videoNoteIsRecording = false
                        viewModel.isRecordingVideoNote.value = false
                        viewModel.isRecordingVideoNoteLocked.value = false
                        videoNotePreviewUri = null
                    },
                    onRecordComplete = { uri ->
                        if (!isVideoNoteCanceled) {
                            if (isVideoNoteLocked) {
                                videoNotePreviewUri = uri
                            } else {
                                viewModel.sendVideoNote(uri)
                                viewModel.isRecordingVideoNote.value = false
                            }
                            videoNoteIsRecording = false
                        }
                    },
                    onLock = { viewModel.isRecordingVideoNoteLocked.value = true },
                    onSend = {
                        videoNotePreviewUri?.let { viewModel.sendVideoNote(it) }
                        viewModel.isRecordingVideoNote.value = false
                        viewModel.isRecordingVideoNoteLocked.value = false
                        videoNotePreviewUri = null
                        videoNoteIsRecording = false
                    },
                    onUpdateDuration = { viewModel.recordingDuration.value = it },
                    isCanceled = isVideoNoteCanceled,
                    isRecording = videoNoteIsRecording,
                    onStartRecording = { videoNoteIsRecording = true },
                    onStopRecording = { videoNoteIsRecording = false },
                    onCancel = {
                        isVideoNoteCanceled = true
                        videoNoteIsRecording = false
                    }
                )
            }
        }
    }

    DropdownMenu(
        expanded = showMoreMenu,
        onDismissRequest = { showMoreMenu = false }
    ) {
        DropdownMenuItem(
            text = { Text("Tema") },
            onClick = {
                showMoreMenu = false
                showThemePicker = true
            },
            leadingIcon = { Icon(Icons.Default.Palette, null) }
        )
        DropdownMenuItem(
            text = { Text("Papel de Parede") },
            onClick = {
                showMoreMenu = false
                showWallpaperPicker = true
            },
            leadingIcon = { Icon(Icons.Default.Wallpaper, null) }
        )
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissDeleteConfirmation() },
            title = { Text("Apagar mensagens") },
            text = { Text("Deseja apagar as ${selectedMessageIds.size} mensagens selecionadas?") },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.confirmDeleteSelected() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Apagar")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissDeleteConfirmation() }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showTimerPicker) {
        TimerDurationPicker(
            selectedDuration = selectedTimerDuration,
            onDurationSelected = { viewModel.selectTimerDuration(it) },
            onDismiss = { showTimerPicker = false }
        )
    }

    if (showThemePicker) {
        ThemePickerDialog(
            onDismiss = { showThemePicker = false },
            onThemeSelected = { bubble, bg ->
                settingsViewModel.updateBubbleColor(partnerId ?: "Partner", bubble.toArgb())
                showThemePicker = false
            }
        )
    }

    if (showWallpaperPicker) {
        WallpaperPickerDialog(
            currentWallpaperPath = chatSettings.wallpaperPath,
            currentDimLevel = chatSettings.wallpaperDimLevel,
            onWallpaperSelected = { path ->
                settingsViewModel.updateWallpaper(partnerId ?: "Partner", path, chatSettings.wallpaperDimLevel)
            },
            onDimLevelChanged = { level ->
                settingsViewModel.updateWallpaper(partnerId ?: "Partner", chatSettings.wallpaperPath, level)
            },
            onRemoveWallpaper = {
                settingsViewModel.updateWallpaper(partnerId ?: "Partner", null, 0f)
            },
            onDismiss = { showWallpaperPicker = false }
        )
    }

    if (showInfoDialog != null) {
        MessageInfoDialog(
            message = showInfoDialog!!,
            onDismiss = { showInfoDialog = null },
            viewModel = viewModel
        )
    }

    // Attachment Bottom Sheet (WhatsApp-style)
    if (showAttachmentSheet) {
        AttachmentBottomSheet(
            onDismiss = { showAttachmentSheet = false },
            onCameraClick = {
                showAttachmentSheet = false
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    onCameraOpen()
                } else {
                    permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                }
            },
            onGalleryClick = {
                showAttachmentSheet = false
                mediaPickerLauncher.launch("image/*,video/*")
            },
            onGifClick = {
                showAttachmentSheet = false
                gifPickerLauncher.launch("image/gif")
            },
            onVideoClick = {
                showAttachmentSheet = false
                mediaPickerLauncher.launch("image/*,video/*")
            },
            onDocumentClick = {
                showAttachmentSheet = false
                documentPickerLauncher.launch(arrayOf("*/*"))
            },
            onAudioClick = {
                showAttachmentSheet = false
                // Audio is handled by mic button hold
                Toast.makeText(context, "Segure o microfone para gravar áudio", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
fun MediaPreviewOverlay(
    uri: Uri,
    mimeType: String,
    timerDuration: com.example.lovyn.ui.screens.TimerDuration?,
    onTimerClick: () -> Unit,
    onCancel: () -> Unit,
    onSend: (String) -> Unit
) {
    var caption by remember { mutableStateOf("") }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(enabled = false) {}
    ) {
        // Media Content
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (mimeType.startsWith("image/")) {
                AsyncImage(
                    model = uri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.Fit
                )
            } else {
                Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(64.dp))
            }
        }

        // Top Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onCancel) {
                Icon(Icons.Default.Close, null, tint = Color.White)
            }
            IconButton(onClick = onTimerClick) {
                Icon(
                    if (timerDuration != null) Icons.Default.Timer else Icons.Default.TimerOff,
                    null,
                    tint = if (timerDuration != null) MaterialTheme.colorScheme.primary else Color.White
                )
            }
        }

        // Bottom Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            TextField(
                value = caption,
                onValueChange = { caption = it },
                placeholder = { Text("Adicionar legenda...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.DarkGray.copy(alpha = 0.5f), RoundedCornerShape(24.dp)),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )
            Spacer(Modifier.height(16.dp))
            FloatingActionButton(
                onClick = { onSend(caption) },
                modifier = Modifier.align(Alignment.End),
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Send, null)
            }
        }
    }
}

@Parcelize
data class MediaPreviewData(
    val uri: Uri,
    val isImage: Boolean,
    val uriList: List<Uri> = emptyList()
) : Parcelable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttachmentBottomSheet(
    onDismiss: () -> Unit,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onGifClick: () -> Unit,
    onVideoClick: () -> Unit,
    onDocumentClick: () -> Unit,
    onAudioClick: () -> Unit
) {
    val items = listOf(
        AttachmentItem("Câmera", Icons.Default.CameraAlt, MaterialTheme.colorScheme.primary, onCameraClick),
        AttachmentItem("Fotos e Vídeos", Icons.Default.PhotoLibrary, Color(0xFF00C853), onGalleryClick),
        AttachmentItem("GIF", Icons.Default.Gif, Color(0xFFFF9800), onGifClick),
        AttachmentItem("Documento", Icons.Default.InsertDriveFile, MaterialTheme.colorScheme.secondary, onDocumentClick),
        AttachmentItem("Áudio", Icons.Default.Mic, MaterialTheme.colorScheme.tertiary, onAudioClick),
    )

    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    
    // Show the bottom sheet immediately
    LaunchedEffect(Unit) {
        scope.launch { sheetState.show() }
    }

    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Text(
                text = "Anexar",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp)
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clickable { item.onClick() }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(item.color.copy(alpha = 0.15f), CircleShape)
                                .padding(end = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = item.color,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

data class AttachmentItem(
    val title: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val color: Color,
    val onClick: () -> Unit
)
