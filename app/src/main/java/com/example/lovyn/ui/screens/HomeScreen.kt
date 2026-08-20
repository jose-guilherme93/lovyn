package com.example.lovyn.ui.screens

import android.app.Application
import android.net.Uri
import android.view.MotionEvent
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.lovyn.data.model.UserStatus
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.local.entity.FeedPostEntity
import com.example.lovyn.ui.theme.*
import com.example.lovyn.util.PermissionUtils
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun HomeScreen(
    homeViewModel: HomeViewModel = viewModel(),
    feedViewModel: FeedViewModel = viewModel(),
    onNavigateToSettings: () -> Unit = {},
    onNavigateToMap: () -> Unit = {},
    onNavigateToChat: () -> Unit = {},
    onNavigateToCalendar: () -> Unit = {},
    onPartnerClick: () -> Unit = {},
    onPostClick: (Long) -> Unit = {}
) {
    val partnerStatus by homeViewModel.partnerStatus.collectAsState()
    val partnerPhotoPath by homeViewModel.partnerPhotoPath.collectAsState()
    val partnerPhrase by homeViewModel.partnerPhrase.collectAsState()
    val partnerMood by homeViewModel.partnerMood.collectAsState()
    
    val myName by feedViewModel.myName.collectAsState()
    val myPhotoPath by homeViewModel.myPhotoPath.collectAsState()
    val lastMessages by homeViewModel.lastMessages.collectAsState()
    
    val posts by feedViewModel.posts.collectAsState()
    val partnerName by feedViewModel.partnerName.collectAsState()
    val feedPartnerPhotoPath by feedViewModel.partnerPhotoPath.collectAsState()
    
    var textInput by remember { mutableStateOf("") }
    val formatter = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
    var editingPost by remember { mutableStateOf<FeedPostEntity?>(null) }

    val attachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val contentResolver = feedViewModel.getApplication<Application>().contentResolver
            val type = contentResolver.getType(uri)
            if (type?.startsWith("image") == true) {
                feedViewModel.selectedMediaUri.value = uri
                feedViewModel.selectedMediaType.value = "IMAGE"
            } else if (type?.startsWith("video") == true) {
                feedViewModel.selectedMediaUri.value = uri
                feedViewModel.selectedMediaType.value = "VIDEO"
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
                    feedViewModel.editPost(editingPost!!.id, editValue)
                    editingPost = null
                }) { Text("Salvar") }
            },
            dismissButton = {
                TextButton(onClick = { editingPost = null }) { Text("Cancelar") }
            }
        )
    }

    val feedPosts by homeViewModel.feedPosts.collectAsState()
    val settings by homeViewModel.globalSettings.collectAsState()
    val connectionStatus by homeViewModel.connectionStatus.collectAsState()
    val connectionError by homeViewModel.connectionError.collectAsState()
    val context = LocalContext.current

    val backgroundLocationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (!isGranted && !PermissionUtils.hasBackgroundLocationPermission(context)) {
            // Se o usuário negou ou não foi para as configurações, ainda podemos abrir as configurações gerais do app
            PermissionUtils.openAppSettings(context)
        }
    }

    val hasBackgroundPermission = remember(connectionStatus) {
        PermissionUtils.hasBackgroundLocationPermission(context)
    }

    Scaffold(
        topBar = {
            Column {
                if (com.example.lovyn.util.DebugModeProvider.isDebugMode(context)) {
                    com.example.lovyn.ui.components.DebugBanner()
                }

                HomeTopBar(
                    myPhotoPath = myPhotoPath,
                    onSettingsClick = onNavigateToSettings
                )
                
                // Permission Warning Banner
                if (!hasBackgroundPermission) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFFFEBEE))
                            .clickable {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                    backgroundLocationLauncher.launch(android.Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                                } else {
                                    PermissionUtils.openAppSettings(context)
                                }
                            }
                            .padding(vertical = 8.dp, horizontal = 16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.LocationOff,
                                contentDescription = null,
                                tint = Color(0xFFC62828),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    "Localização em segundo plano necessária",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFC62828),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Toque para conceder permissão 'Permitir o tempo todo'",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFC62828).copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }

                // Connection Status Banner
                val vpnState by homeViewModel.vpnState.collectAsState()
                
                // T063: VPN unavailable timeout tracking
                var vpnTimeoutReached by remember { mutableStateOf(false) }
                LaunchedEffect(vpnState.status) {
                    if (vpnState.status == com.example.lovyn.sync.VpnConnectionStatus.CONNECTING) {
                        delay(30000L)
                        if (vpnState.status == com.example.lovyn.sync.VpnConnectionStatus.CONNECTING) {
                            vpnTimeoutReached = true
                        }
                    } else {
                        vpnTimeoutReached = false
                    }
                }
                
                if (settings?.isPaired == true && (connectionStatus != "CONNECTED" || vpnState.status != com.example.lovyn.sync.VpnConnectionStatus.CONNECTED)) {
                    val isVpnError = vpnState.status == com.example.lovyn.sync.VpnConnectionStatus.ERROR
                    val isConnError = connectionStatus == "ERROR"
                    
                    val backgroundColor = if (isVpnError || isConnError) Color(0xFFFFEBEE) else Color(0xFFFFF3E0)
                    val textColor = if (isVpnError || isConnError) Color(0xFFC62828) else Color(0xFFE65100)
                    
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(backgroundColor)
                            .clickable { onNavigateToSettings() }
                            .padding(vertical = 4.dp, horizontal = 16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (isVpnError || isConnError) Icons.Default.Warning else Icons.Default.Sync,
                                contentDescription = null,
                                tint = textColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            val text = when {
                                isVpnError -> "Erro VPN: ${vpnState.lastError}"
                                isConnError -> "Erro de conexão: $connectionError"
                                vpnTimeoutReached -> "VPN indisponível — verifique sua conexão de internet"
                                vpnState.status == com.example.lovyn.sync.VpnConnectionStatus.CONNECTING -> "Estabelecendo VPN segura..."
                                else -> "Tentando conectar..."
                            }
                            Text(
                                text = text,
                                style = MaterialTheme.typography.labelSmall,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (settings?.isPaired == false) {
                ExtendedFloatingActionButton(
                    onClick = { 
                        if (settings?.isPaired == false) {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = android.content.ClipData.newPlainText("Lovyn Code", settings?.pairingCode)
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(context, "Código ${settings?.pairingCode} copiado!", Toast.LENGTH_SHORT).show()
                        }
                        onNavigateToSettings()
                    },
                    icon = { Icon(Icons.Default.Link, contentDescription = null) },
                    text = { Text(if (!settings?.pairingCode.isNullOrBlank()) "Copiar Código: ${settings?.pairingCode}" else "Conectar") },
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp) // Otimizado: menos espaço global
        ) {
            // Section 1: Optimized Partner Status
            item {
                PartnerStatusCard(
                    status = partnerStatus,
                    photoPath = partnerPhotoPath,
                    phrase = partnerPhrase,
                    mood = partnerMood,
                    onClick = onPartnerClick
                )
            }

            // Section 2: Action Buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp) // Otimizado
                ) {
                    MapButton(
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToMap
                    )
                    CalendarButton(
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToCalendar
                    )
                }
            }
            
            item {
                ChatButton(
                    modifier = Modifier.fillMaxWidth(),
                    lastMessages = lastMessages,
                    onClick = onNavigateToChat
                )
            }

            // Section 3: Post Input
            item {
                HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Mural do Casal",
                    style = MaterialTheme.typography.titleMedium, // Otimizado
                    fontWeight = FontWeight.Black,
                    color = LovePink
                )
                
                Card(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = RoundedCornerShape(20.dp), // Otimizado
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        val selectedMedia by feedViewModel.selectedMediaUri.collectAsState()
                        val selectedType by feedViewModel.selectedMediaType.collectAsState()

                        if (selectedMedia != null) {
                            Box(modifier = Modifier.fillMaxWidth().height(150.dp).padding(bottom = 8.dp)) {
                                AsyncImage(
                                    model = selectedMedia,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                IconButton(
                                    onClick = { 
                                        feedViewModel.selectedMediaUri.value = null
                                        feedViewModel.selectedMediaType.value = null
                                    },
                                    modifier = Modifier.align(Alignment.TopEnd).background(Color.Black.copy(0.5f), CircleShape)
                                ) { Icon(Icons.Default.Close, null, tint = Color.White) }
                            }
                        }

                        Row(verticalAlignment = Alignment.Top) {
                            TextField(
                                value = textInput,
                                onValueChange = { textInput = it },
                                modifier = Modifier.weight(1f),
                                placeholder = { Text("O que há de novo?") },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                )
                            )
                        }
                        
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { attachmentLauncher.launch("image/* video/*") }) {
                                    Icon(Icons.Default.AddPhotoAlternate, null, tint = LovePink)
                                }

                                val isRecording by feedViewModel.isRecording.collectAsState()
                                val isRecordingLocked by feedViewModel.isRecordingLocked.collectAsState()
                                var startY by remember { mutableFloatStateOf(0f) }

                                Box(contentAlignment = Alignment.Center) {
                                    if (isRecording && !isRecordingLocked) {
                                        Column(
                                            modifier = Modifier.offset(y = (-60).dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(Icons.Default.Lock, null, tint = Color.Gray.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                                            Icon(Icons.Default.KeyboardArrowUp, null, tint = Color.Gray.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    IconButton(
                                        onClick = { if (isRecordingLocked) feedViewModel.stopRecording(true) },
                                        modifier = Modifier.pointerInteropFilter {
                                            if (isRecordingLocked) return@pointerInteropFilter false
                                            when (it.action) {
                                                MotionEvent.ACTION_DOWN -> {
                                                    startY = it.rawY; feedViewModel.startRecording()
                                                    true
                                                }
                                                MotionEvent.ACTION_MOVE -> {
                                                    if (isRecording && !isRecordingLocked) {
                                                        if (startY - it.rawY > 100) feedViewModel.toggleRecordLock()
                                                    }
                                                    true
                                                }
                                                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                                    if (isRecording && !isRecordingLocked) feedViewModel.stopRecording(true)
                                                    true
                                                }
                                                else -> false
                                            }
                                        }
                                    ) {
                                        Icon(
                                            if (isRecordingLocked) Icons.Default.Send else Icons.Default.Mic,
                                            contentDescription = "Gravar",
                                            tint = if (isRecording) Color.Red else LovePink
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    feedViewModel.postToFeed(textInput)
                                    textInput = ""
                                },
                                enabled = textInput.isNotBlank() || selectedMedia != null,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = LovePink)
                            ) { Text("Postar") }
                        }
                    }
                }
            }

            // Section 4: Feed Posts
            if (posts.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Nada no feed ainda. ❤️", color = Color.Gray)
                    }
                }
            } else {
                items(posts) { post ->
                    HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.3f))
                    FeedItem(
                        post = post,
                        formatter = formatter,
                        myName = myName,
                        partnerName = partnerName,
                        partnerPhotoPath = feedPartnerPhotoPath,
                        onEdit = { editingPost = it },
                        onDelete = { feedViewModel.deletePost(it.id) },
                        onHeart = { feedViewModel.toggleHeart(post.id) },
                        onReply = { onPostClick(post.id) },
                        onClick = { onPostClick(post.id) },
                        viewModel = feedViewModel
                    )
                }
                
                item {
                    if (posts.size >= 30) {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                            Button(
                                onClick = { feedViewModel.loadMore() },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text("Carregar postagens antigas")
                            }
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
fun HomeTopBar(myPhotoPath: String?, onSettingsClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(LoveLightPink)
                .clickable { onSettingsClick() }
        ) {
            if (myPhotoPath != null) {
                AsyncImage(
                    model = File(myPhotoPath),
                    contentDescription = "Meu Perfil",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    modifier = Modifier.align(Alignment.Center),
                    tint = LovePink
                )
            }
        }

        Text(
            text = "Lovyn",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Black,
                color = LovePink,
                letterSpacing = (-1).sp
            )
        )
    }
}

@Composable
fun PartnerStatusCard(
    status: UserStatus?,
    photoPath: String?,
    phrase: String,
    mood: String,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Profile Photo with Online Indicator
            Box(modifier = Modifier.size(80.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(LoveLightPink)
                ) {
                    if (photoPath != null) {
                        AsyncImage(
                            model = File(photoPath),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text("❤️", fontSize = 32.sp, modifier = Modifier.align(Alignment.Center))
                    }
                }
                // Online Badge
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(if (status?.onlineStatus == "online") Color(0xFF4CAF50) else Color.Gray)
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = mood.ifBlank { status?.mood ?: "😊" },
                        fontSize = 20.sp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = status?.deviceName ?: "Parceiro",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = phrase.ifBlank { status?.phrase ?: "Oi amor! ❤️" },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Battery
                    Icon(
                        imageVector = Icons.Default.BatteryChargingFull,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = if ((status?.batteryLevel ?: 0) < 20) Color.Red else Color(0xFF4CAF50)
                    )
                    Text(
                        text = " ${status?.batteryLevel ?: 0}%",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    // Connection (Simulated WiFi/Signal)
                    Icon(
                        imageVector = if (status?.vpnConnected == true) Icons.Default.VpnLock else Icons.Default.Wifi,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = LoveBlue
                    )
                    Text(
                        text = if (status?.vpnConnected == true) " Seguro" else " WiFi",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
fun MapButton(modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier
            .height(140.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        color = LoveBlue.copy(alpha = 0.15f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(Icons.Default.LocationOn, contentDescription = null, tint = LoveBlue, modifier = Modifier.size(32.dp))
            Column {
                Text("Mapa", fontWeight = FontWeight.Black, color = LoveBlue)
                Text("Ver parceiro", style = MaterialTheme.typography.labelSmall, color = LoveBlue.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
fun CalendarButton(modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier
            .height(140.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        color = LovePink.copy(alpha = 0.15f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = LovePink, modifier = Modifier.size(32.dp))
            Column {
                Text("Calendário", fontWeight = FontWeight.Black, color = LovePink)
                Text("Planejar futuro", style = MaterialTheme.typography.labelSmall, color = LovePink.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
fun ChatButton(modifier: Modifier, lastMessages: List<Message>, onClick: () -> Unit) {
    Surface(
        modifier = modifier
            .wrapContentHeight() // Dynamic height based on content
            .clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        color = LovePeach.copy(alpha = 0.2f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = LovePeach, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Chat", fontWeight = FontWeight.Black, color = LovePeach)
                }
                if (lastMessages.isNotEmpty()) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(LovePink))
                }
            }
            
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (lastMessages.isEmpty()) {
                    Text("Nenhuma mensagem nova", style = MaterialTheme.typography.labelSmall, color = LovePeach.copy(alpha = 0.7f))
                } else {
                    lastMessages.forEach { msg ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                if (msg.type == com.example.lovyn.data.model.MessageType.IMAGE || msg.type == com.example.lovyn.data.model.MessageType.VIDEO) {
                                    if (msg.mediaUrl != null) {
                                        AsyncImage(
                                            model = File(msg.mediaUrl),
                                            contentDescription = null,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(180.dp) // Max height of a "normal photo"
                                                .clip(RoundedCornerShape(8.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                } else {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 5, // Limit large text to roughly photo size
                                        overflow = TextOverflow.Ellipsis,
                                        color = Color.DarkGray
                                    )
                                }
                            }
                        }
                    }
                    Text("Abrir chat completo", style = MaterialTheme.typography.labelSmall, color = LovePeach, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.End))
                }
            }
        }
    }
}
