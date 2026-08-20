package com.example.lovyn.ui.screens

import android.app.Application
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.lovyn.data.local.entity.FeedPostEntity
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import android.view.MotionEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.text.ClickableText
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.BitmapFactory
import com.example.lovyn.ui.components.VideoPlayer
import com.example.lovyn.ui.theme.LoveBlue
import com.example.lovyn.ui.theme.LovePeach
import com.example.lovyn.ui.theme.LovePink
import com.example.lovyn.util.Logger

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun FeedScreen(
    onPostClick: (Long) -> Unit,
    onCameraOpen: () -> Unit = {},
    viewModel: FeedViewModel = viewModel()
) {
    val posts by viewModel.posts.collectAsState()
    val myName by viewModel.myName.collectAsState()
    val myUuid by viewModel.myUuid.collectAsState()
    val partnerName by viewModel.partnerName.collectAsState()
    val partnerUuid by viewModel.partnerUuid.collectAsState()
    val partnerPhotoPath by viewModel.partnerPhotoPath.collectAsState()
    
    var textInput by remember { mutableStateOf("") }
    val formatter = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
    
    var editingPost by remember { mutableStateOf<FeedPostEntity?>(null) }
    var showCamera by remember { mutableStateOf(false) }

    if (showCamera) {
        Dialog(
            onDismissRequest = { showCamera = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            CustomCameraScreen(
                onMediaCaptured = { uri, isImage ->
                    viewModel.selectedMediaUri.value = uri
                    viewModel.selectedMediaType.value = if (isImage) "IMAGE" else "VIDEO"
                    showCamera = false
                },
                onBack = { showCamera = false }
            )
        }
    }

    val attachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val contentResolver = viewModel.getApplication<Application>().contentResolver
            val type = contentResolver.getType(uri)
            if (type?.startsWith("image") == true) {
                viewModel.selectedMediaUri.value = uri
                viewModel.selectedMediaType.value = "IMAGE"
            } else if (type?.startsWith("video") == true) {
                viewModel.selectedMediaUri.value = uri
                viewModel.selectedMediaType.value = "VIDEO"
            }
        }
    }

    if (editingPost != null) {
        var editValue by remember { mutableStateOf(editingPost?.content ?: "") }
        AlertDialog(
            onDismissRequest = { editingPost = null },
            title = { Text("Editar Postagem") },
            text = {
                OutlinedTextField(
                    value = editValue,
                    onValueChange = { editValue = it },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.editPost(editingPost!!.id, editValue)
                    editingPost = null
                }) { Text("Salvar") }
            },
            dismissButton = {
                TextButton(onClick = { editingPost = null }) { Text("Cancelar") }
            }
        )
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Feed do Casal", fontWeight = FontWeight.Black) },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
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
                // Post Input
                Column(modifier = Modifier.padding(16.dp)) {
                    val selectedMedia by viewModel.selectedMediaUri.collectAsState()
                    val selectedType by viewModel.selectedMediaType.collectAsState()

                    if (selectedMedia != null) {
                        Box(modifier = Modifier.fillMaxWidth().height(200.dp).padding(bottom = 8.dp)) {
                            when (selectedType) {
                                "IMAGE" -> {
                                    AsyncImage(
                                        model = selectedMedia,
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                "VIDEO" -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(Color.Black, RoundedCornerShape(8.dp)),
                                        contentAlignment = Alignment.Center
                                    ) { Icon(Icons.Default.PlayCircle, null, tint = Color.White) }
                                }
                                "AUDIO" -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(LovePink.copy(alpha = 0.1f), RoundedCornerShape(8.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(Icons.Default.Mic, null, tint = LovePink, modifier = Modifier.size(48.dp))
                                            Text("Áudio anexado", color = LovePink, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            IconButton(
                                onClick = { 
                                    viewModel.selectedMediaUri.value = null
                                    viewModel.selectedMediaType.value = null
                                },
                                modifier = Modifier.align(Alignment.TopEnd).background(Color.Black.copy(0.5f), CircleShape)
                            ) { Icon(Icons.Default.Close, null, tint = Color.White) }
                        }
                    }

                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) { Text("❤️") }
                        
                        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            TextField(
                                value = textInput,
                                onValueChange = { textInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("O que há de novo?") },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                )
                            )
                            Row(modifier = Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { attachmentLauncher.launch("image/* video/*") }) {
                                    Icon(Icons.Default.AddPhotoAlternate, null, tint = MaterialTheme.colorScheme.primary)
                                }
                                
                                IconButton(onClick = { showCamera = true }) {
                                    Icon(Icons.Default.CameraAlt, null, tint = MaterialTheme.colorScheme.primary)
                                }

                                val isRecording by viewModel.isRecording.collectAsState()
                                val isRecordingLocked by viewModel.isRecordingLocked.collectAsState()
                                var startY by remember { mutableFloatStateOf(0f) }

                                Box(contentAlignment = Alignment.Center) {
                                    if (isRecording && !isRecordingLocked) {
                                        Icon(Icons.Default.LockOpen, null, Modifier.offset(y = (-40).dp).size(18.dp), Color.Gray.copy(alpha = 0.5f))
                                    }
                                    IconButton(
                                        onClick = { if (isRecordingLocked) viewModel.stopRecording(true) },
                                        modifier = Modifier.pointerInteropFilter {
                                            if (isRecordingLocked) return@pointerInteropFilter false
                                            when (it.action) {
                                                MotionEvent.ACTION_DOWN -> {
                                                    startY = it.rawY; viewModel.startRecording()
                                                    true
                                                }
                                                MotionEvent.ACTION_MOVE -> {
                                                    if (isRecording && !isRecordingLocked) {
                                                        val diffY = startY - it.rawY
                                                        if (diffY > 100) viewModel.toggleRecordLock()
                                                    }
                                                    true
                                                }
                                                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                                    if (isRecording && !isRecordingLocked) viewModel.stopRecording(true)
                                                    true
                                                }
                                                else -> false
                                            }
                                        }
                                    ) {
                                        Icon(
                                            if (isRecordingLocked) Icons.AutoMirrored.Filled.Send else Icons.Default.Mic,
                                            contentDescription = "Gravar",
                                            tint = if (isRecording) Color.Red else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        viewModel.postToFeed(textInput)
                                        textInput = ""
                                    },
                                    enabled = textInput.isNotBlank() || selectedMedia != null,
                                    shape = RoundedCornerShape(20.dp)
                                ) { Text("Postar") }
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.5f))
            }

            items(posts) { post ->
                FeedItem(
                    post = post,
                    formatter = formatter,
                    myName = myName,
                    myUuid = myUuid,
                    partnerName = partnerName,
                    partnerUuid = partnerUuid,
                    partnerPhotoPath = partnerPhotoPath,
                    onEdit = { editingPost = it },
                    onDelete = { viewModel.deletePost(it.id) },
                    onHeart = { viewModel.toggleHeart(post.id) },
                    onReply = { onPostClick(post.id) },
                    onClick = { onPostClick(post.id) }
                )
                HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.5f))
            }
            
            item {
                if (posts.size >= 30) {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        Button(onClick = { viewModel.loadMore() }) {
                            Text("Carregar postagens antigas")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FeedItem(
    post: FeedPostEntity,
    formatter: SimpleDateFormat,
    myName: String,
    myUuid: String = "",
    partnerName: String = "",
    partnerUuid: String = "",
    partnerPhotoPath: String? = null,
    onEdit: (FeedPostEntity) -> Unit,
    onDelete: (FeedPostEntity) -> Unit,
    onHeart: () -> Unit,
    onReply: (FeedPostEntity) -> Unit,
    onClick: () -> Unit = {},
    viewModel: FeedViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    var showMenu by remember { mutableStateOf(false) }
    var showReactionPicker by remember { mutableStateOf(false) }

    // Use current partner info for partner's posts
    val isPartner = if (post.authorUuid.isNotBlank() && myUuid.isNotBlank()) {
        post.authorUuid != myUuid
    } else {
        post.authorName != myName
    }

    val displayAuthorName = if (isPartner) partnerName.ifBlank { post.authorName } else myName
    val displayPhotoPath = if (isPartner) {
        if (partnerPhotoPath != null) partnerPhotoPath else post.authorPhotoPath
    } else {
        post.authorPhotoPath
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 8.dp) // Otimizado
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp), // Otimizado
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (displayPhotoPath != null) {
                val photoFile = File(displayPhotoPath)
                AsyncImage(
                    model = if (photoFile.exists()) photoFile else displayPhotoPath,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp).clip(CircleShape), // Otimizado
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) { Text(displayAuthorName.take(1).uppercase(), fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }

            Column(modifier = Modifier.padding(start = 8.dp).weight(1f)) {
                Text(displayAuthorName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(formatter.format(Date(post.timestamp)), color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                    if (post.isEdited) {
                        Text(" · editada", color = Color.Gray, style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic)
                    }
                }
            }

            IconButton(onClick = { showMenu = true }, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.MoreVert, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                if (post.authorName == myName) {
                    DropdownMenuItem(text = { Text("Editar") }, onClick = { showMenu = false; onEdit(post) })
                    DropdownMenuItem(text = { Text("Apagar", color = Color.Red) }, onClick = { showMenu = false; onDelete(post) })
                } else {
                    DropdownMenuItem(text = { Text("Sem opções") }, onClick = { showMenu = false }, enabled = false)
                }
            }
        }

        if (post.content.isNotBlank()) {
            ClickableTextWithLinks(
                text = post.content,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        if (post.mediaType == "IMAGE") {
            val context = LocalContext.current
            val aspectRatio = if (post.mediaWidth > 0 && post.mediaHeight > 0) {
                (post.mediaWidth.toFloat() / post.mediaHeight.toFloat()).coerceIn(0.6f, 1.8f)
            } else 1f

            val thumbnailBitmap = remember(post.thumbnailBase64) {
                post.thumbnailBase64?.let { base64 ->
                    try {
                        val bytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    } catch (e: Exception) { null }
                }
            }

            AsyncImage(
                model = post.mediaUrl?.let { if (it.startsWith("/")) File(it) else it },
                contentDescription = null,
                placeholder = thumbnailBitmap?.let { BitmapPainter(it.asImageBitmap()) },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio)
                    .padding(vertical = 4.dp),
                contentScale = if (aspectRatio == 1f) ContentScale.Crop else ContentScale.Fit,
                onError = {
                    com.example.lovyn.util.Logger.e(context, "Feed", "Erro ao carregar imagem no feed: ${post.mediaUrl}")
                }
            )
        } else if (post.mediaType == "VIDEO") {
            val aspectRatio = if (post.mediaWidth > 0 && post.mediaHeight > 0) {
                (post.mediaWidth.toFloat() / post.mediaHeight.toFloat()).coerceIn(0.6f, 1.8f)
            } else 1f

            var isPlayerActive by remember { mutableStateOf(false) }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio)
                    .background(Color.Black)
                    .padding(vertical = 4.dp)
                    .clickable { isPlayerActive = true },
                contentAlignment = Alignment.Center
            ) {
                if (isPlayerActive && post.mediaUrl != null) {
                    VideoPlayer(uri = Uri.fromFile(File(post.mediaUrl)), autoPlay = true, mute = true)
                } else {
                    // Mostrar Thumbnail (Placeholder)
                    val thumbnailBitmap = remember(post.thumbnailBase64) {
                        post.thumbnailBase64?.let { base64 ->
                            try {
                                val bytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            } catch (e: Exception) { null }
                        }
                    }

                    if (thumbnailBitmap != null) {
                        androidx.compose.foundation.Image(
                            bitmap = thumbnailBitmap.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            alpha = 0.6f
                        )
                    } else {
                        AsyncImage(model = post.mediaUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.5f)
                    }
                    
                    Icon(
                        Icons.Default.PlayCircle, 
                        contentDescription = "Tocar Vídeo", 
                        tint = Color.White.copy(alpha = 0.8f), 
                        modifier = Modifier.size(64.dp)
                    )
                }
            }
        } else if (post.mediaType == "AUDIO") {
            Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                FeedAudioPlayer(post.mediaUrl, viewModel)
            }
        } else if (post.mediaType == "LINK" && post.linkTitle != null) {
            Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                LinkPreviewCard(
                    title = post.linkTitle,
                    description = post.linkDescription,
                    image = post.linkImage
                )
            }
        }

        // Partner Reaction Info
        if (post.reactionByPartner != null || post.isHeartedByPartner) {
            val partnerEmoji = when (post.reactionByPartner) {
                "HEART_EYES" -> "😍"
                "FIRE" -> "🔥"
                else -> "❤️"
            }
            Text(
                text = "$partnerEmoji $partnerName amou isso",
                style = MaterialTheme.typography.labelSmall,
                color = com.example.lovyn.ui.theme.LovePink,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Row(
                    modifier = Modifier
                        .clickable { showReactionPicker = true }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val reactionEmoji = when (post.reactionByMe) {
                        "HEART_EYES" -> "😍"
                        "FIRE" -> "🔥"
                        "HEART" -> "❤️"
                        else -> null
                    }

                    if (reactionEmoji != null) {
                        Text(reactionEmoji, fontSize = 20.sp)
                    } else {
                        Icon(
                            Icons.Default.FavoriteBorder,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                
                DropdownMenu(
                    expanded = showReactionPicker,
                    onDismissRequest = { showReactionPicker = false },
                    offset = DpOffset(0.dp, (-40).dp)
                ) {
                    Row(modifier = Modifier.padding(8.dp)) {
                        Text("❤️", fontSize = 24.sp, modifier = Modifier.clickable { viewModel.setReaction(post.id, "HEART"); showReactionPicker = false }.padding(8.dp))
                        Text("😍", fontSize = 24.sp, modifier = Modifier.clickable { viewModel.setReaction(post.id, "HEART_EYES"); showReactionPicker = false }.padding(8.dp))
                        Text("🔥", fontSize = 24.sp, modifier = Modifier.clickable { viewModel.setReaction(post.id, "FIRE"); showReactionPicker = false }.padding(8.dp))
                        Text("🚫", fontSize = 24.sp, modifier = Modifier.clickable { viewModel.setReaction(post.id, null); showReactionPicker = false }.padding(8.dp))
                    }
                }
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onReply(post) }.padding(8.dp)) {
                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(20.dp))
                if (post.replyCount > 0) {
                    Text(
                        text = " ${post.replyCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun ClickableTextWithLinks(text: String, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    val urlRegex = "(https?://[\\w-]+(\\.[\\w-]+)+(:\\d+)?(/\\S*)?)".toRegex()
    
    val annotatedString = buildAnnotatedString {
        var lastIndex = 0
        urlRegex.findAll(text).forEach { matchResult ->
            append(text.substring(lastIndex, matchResult.range.first))
            
            val url = matchResult.value
            pushStringAnnotation(tag = "URL", annotation = url)
            withStyle(style = SpanStyle(color = Color(0xFF2196F3), textDecoration = TextDecoration.Underline)) {
                append(url)
            }
            pop()
            lastIndex = matchResult.range.last + 1
        }
        append(text.substring(lastIndex))
    }

    Column(modifier = modifier) {
        ClickableText(
            text = annotatedString,
            style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
            onClick = { offset ->
                annotatedString.getStringAnnotations(tag = "URL", start = offset, end = offset)
                    .firstOrNull()?.let { annotation ->
                        uriHandler.openUri(annotation.item)
                    }
            }
        )
        
        // Platform Icons for URLs
        urlRegex.findAll(text).forEach { matchResult ->
            val url = matchResult.value
            val platform = when {
                url.contains("instagram.com") -> "Instagram" to "📸"
                url.contains("spotify.com") -> "Spotify" to "🎵"
                url.contains("music.youtube.com") -> "YouTube Music" to "🎧"
                url.contains("youtube.com") || url.contains("youtu.be") -> "YouTube" to "📺"
                else -> null
            }
            
            platform?.let { (name, icon) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp).clickable { uriHandler.openUri(url) }
                ) {
                    Text(icon, fontSize = 14.sp)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Abrir no $name",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )
                }
            }
        }
    }
}

@Composable
fun LinkPreviewCard(
    title: String?,
    description: String?,
    image: String?,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column {
            if (!image.isNullOrBlank()) {
                AsyncImage(
                    model = image,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    contentScale = ContentScale.Crop
                )
            }
            Column(modifier = Modifier.padding(8.dp)) {
                if (title != null) {
                    Text(
                        title,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!description.isNullOrBlank()) {
                    Text(
                        description,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedAudioPlayer(mediaUrl: String?, viewModel: FeedViewModel) {
    val isPlaying by viewModel.isPlaying.collectAsState()
    val progress by viewModel.playbackProgress.collectAsState()
    val duration by viewModel.playbackDuration.collectAsState()
    val currentPosition by viewModel.playbackPosition.collectAsState()
    val currentlyPlayingUrl by viewModel.currentlyPlayingUrl.collectAsState()

    val isThisAudioPlaying = currentlyPlayingUrl == mediaUrl

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            IconButton(onClick = { mediaUrl?.let { viewModel.toggleAudio(it) } }) { 
                Icon(if (isThisAudioPlaying && isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = MaterialTheme.colorScheme.primary) 
            }
            Column(modifier = Modifier.weight(1f)) {
                Slider(
                    value = if (isThisAudioPlaying) progress else 0f, 
                    onValueChange = { if (isThisAudioPlaying) mediaUrl?.let { url -> viewModel.seekTo(url, it) } },
                    modifier = Modifier.fillMaxWidth().height(24.dp),
                    colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary, inactiveTrackColor = Color.LightGray.copy(alpha = 0.5f)),
                    thumb = { Spacer(modifier = Modifier.size(12.dp).background(MaterialTheme.colorScheme.primary, CircleShape)) }
                )
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    val dPos = if (isThisAudioPlaying) currentPosition else 0
                    val dDur = if (isThisAudioPlaying) duration else 0
                    Text(text = String.format("%02d:%02d", (dPos / 1000) / 60, (dPos / 1000) % 60), style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text(text = String.format("%02d:%02d", (dDur / 1000) / 60, (dDur / 1000) % 60), style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun ThreadBottomSheet(
    post: FeedPostEntity,
    viewModel: FeedViewModel,
    formatter: SimpleDateFormat,
    myName: String,
    onDismiss: () -> Unit
) {
        val myUuid by viewModel.myUuid.collectAsState()
        val partnerUuid by viewModel.partnerUuid.collectAsState()
        val replies by viewModel.getReplies(post.id).collectAsState(initial = emptyList())
    val partnerName by viewModel.partnerName.collectAsState()
    val partnerPhotoPath by viewModel.partnerPhotoPath.collectAsState()
    var replyInput by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Text("Thread", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(16.dp))
            
            LazyColumn(modifier = Modifier.weight(1f)) {
                item {
                    FeedItem(
                        post = post,
                        formatter = formatter,
                        myName = myName,
                        myUuid = myUuid,
                        partnerName = partnerName,
                        partnerUuid = partnerUuid,
                        partnerPhotoPath = partnerPhotoPath,
                        onEdit = {},
                        onDelete = {},
                        onHeart = {},
                        onReply = {}
                    )
                    HorizontalDivider(thickness = 0.5.dp)
                }
                items(replies) { reply ->
                    FeedItem(
                        post = reply,
                        formatter = formatter,
                        myName = myName,
                        myUuid = myUuid,
                        partnerName = partnerName,
                        partnerUuid = partnerUuid,
                        partnerPhotoPath = partnerPhotoPath,
                        onEdit = {},
                        onDelete = {},
                        onHeart = {},
                        onReply = {}
                    )
                }
            }
            
            Surface(
                modifier = Modifier.fillMaxWidth(),
                tonalElevation = 8.dp,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextField(
                        value = replyInput,
                        onValueChange = { replyInput = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Responder...") },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )
                    
                    val isRecording by viewModel.isRecording.collectAsState()
                    var startY by remember { mutableFloatStateOf(0f) }

                    IconButton(
                        onClick = {},
                        modifier = Modifier.pointerInteropFilter {
                            when (it.action) {
                                MotionEvent.ACTION_DOWN -> {
                                    startY = it.rawY; viewModel.startRecording()
                                    true
                                }
                                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                    viewModel.stopRecording(true, parentPostId = post.id)
                                    true
                                }
                                else -> false
                            }
                        }
                    ) {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = "Gravar",
                            tint = if (isRecording) Color.Red else MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(onClick = {
                        viewModel.postToFeed(replyInput, parentPostId = post.id)
                        replyInput = ""
                    }, enabled = replyInput.isNotBlank()) {
                        Icon(Icons.Default.Send, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
