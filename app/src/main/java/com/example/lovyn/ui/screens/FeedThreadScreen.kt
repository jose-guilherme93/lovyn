package com.example.lovyn.ui.screens

import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun FeedThreadScreen(
    postId: Long,
    onBack: () -> Unit,
    viewModel: FeedViewModel = viewModel()
) {
    val posts by viewModel.posts.collectAsState()
    val mainPost = remember(posts, postId) { posts.find { it.id == postId } }
    val replies by viewModel.getReplies(postId).collectAsState(initial = emptyList())
    val myName by viewModel.myName.collectAsState()
    val formatter = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
    
    var replyInput by remember { mutableStateOf("") }
    
    var editingPost by remember { mutableStateOf<com.example.lovyn.data.local.entity.FeedPostEntity?>(null) }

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
            TopAppBar(
                title = { Text("Thread", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        },
        bottomBar = {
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
                                    viewModel.stopRecording(true, parentPostId = postId)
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
                        viewModel.postToFeed(replyInput, parentPostId = postId)
                        replyInput = ""
                    }, enabled = replyInput.isNotBlank()) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            item {
                mainPost?.let {
                    FeedItem(
                        post = it,
                        formatter = formatter,
                        myName = myName,
                        onEdit = { p -> editingPost = p },
                        onDelete = { id -> viewModel.deletePost(it.id); onBack() },
                        onHeart = { viewModel.toggleHeart(it.id) },
                        onReply = { /* Stay here */ },
                        onClick = { /* Stay here */ }
                    )
                    HorizontalDivider(thickness = 8.dp, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                }
            }
            
            items(replies) { reply ->
                FeedItem(
                    post = reply,
                    formatter = formatter,
                    myName = myName,
                    onEdit = { p -> editingPost = p },
                    onDelete = { id -> viewModel.deletePost(reply.id) },
                    onHeart = { viewModel.toggleHeart(reply.id) },
                    onReply = { /* No nested threads for now */ },
                    onClick = { /* Stay here */ }
                )
                HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.5f))
            }
        }
    }
}
