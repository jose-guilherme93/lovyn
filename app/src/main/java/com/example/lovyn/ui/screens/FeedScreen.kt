package com.example.lovyn.ui.screens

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.lovyn.data.local.entity.FeedPostEntity
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(viewModel: FeedViewModel = viewModel()) {
    val posts by viewModel.posts.collectAsState()
    var textInput by remember { mutableStateOf("") }
    val formatter = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
    
    var editingPost by remember { mutableStateOf<FeedPostEntity?>(null) }
    var selectedThreadPost by remember { mutableStateOf<FeedPostEntity?>(null) }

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

    if (selectedThreadPost != null) {
        ThreadBottomSheet(
            post = selectedThreadPost!!,
            viewModel = viewModel,
            formatter = formatter,
            onDismiss = { selectedThreadPost = null }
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Post Input
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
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
                    Button(
                        onClick = {
                            viewModel.postToFeed(textInput)
                            textInput = ""
                        },
                        enabled = textInput.isNotBlank(),
                        modifier = Modifier.align(Alignment.End),
                        shape = RoundedCornerShape(20.dp)
                    ) { Text("Postar") }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.5f))

            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(posts) { post ->
                    FeedItem(
                        post = post,
                        formatter = formatter,
                        onEdit = { editingPost = it },
                        onHeart = { viewModel.toggleHeart(post.id) },
                        onReply = { selectedThreadPost = it }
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
}

@Composable
fun FeedItem(
    post: FeedPostEntity,
    formatter: SimpleDateFormat,
    onEdit: (FeedPostEntity) -> Unit,
    onHeart: () -> Unit,
    onReply: (FeedPostEntity) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) { Text(post.authorName.take(1).uppercase(), fontWeight = FontWeight.Bold) }

        Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(post.authorName, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(4.dp))
                Text("· ${formatter.format(Date(post.timestamp))}", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                if (post.isEdited) {
                    Text(" · editada", color = Color.Gray, style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic)
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { showMenu = true }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = null, tint = Color.Gray)
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(text = { Text("Editar") }, onClick = { showMenu = false; onEdit(post) })
                }
            }

            Text(post.content, style = MaterialTheme.typography.bodyLarge)

            if (post.mediaType == "LINK" && post.linkTitle != null) {
                LinkPreviewCard(post)
            }

            Row(modifier = Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.clickable { onHeart() }.padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val heartColor by animateColorAsState(
                        if (post.isHeartedByMe) Color.Red else Color.Gray,
                        label = "heartColor"
                    )
                    Icon(
                        if (post.isHeartedByMe) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        tint = heartColor,
                        modifier = Modifier.size(20.dp)
                    )
                    if (post.isHeartedByPartner) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.Default.Favorite, contentDescription = null, tint = Color.Red.copy(alpha = 0.5f), modifier = Modifier.size(12.dp))
                    }
                }
                
                Spacer(modifier = Modifier.width(16.dp))
                
                IconButton(onClick = { onReply(post) }, modifier = Modifier.size(20.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = Color.Gray)
                }
            }
        }
    }
}

@Composable
fun LinkPreviewCard(post: FeedPostEntity) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column {
            if (!post.linkImage.isNullOrBlank()) {
                AsyncImage(
                    model = post.linkImage,
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                    contentScale = ContentScale.Crop
                )
            }
            Column(modifier = Modifier.padding(8.dp)) {
                Text(post.linkTitle ?: "", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!post.linkDescription.isNullOrBlank()) {
                    Text(post.linkDescription, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadBottomSheet(
    post: FeedPostEntity,
    viewModel: FeedViewModel,
    formatter: SimpleDateFormat,
    onDismiss: () -> Unit
) {
    val replies by viewModel.getReplies(post.id).collectAsState(initial = emptyList())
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
                    FeedItem(post, formatter, {}, {}, {}) // Main post in thread
                    HorizontalDivider(thickness = 0.5.dp)
                }
                items(replies) { reply ->
                    FeedItem(reply, formatter, {}, {}, {}) // Replies
                }
            }
            
            Row(modifier = Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextField(
                    value = replyInput,
                    onValueChange = { replyInput = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Responder...") },
                    colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
                )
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
