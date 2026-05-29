package com.example.lovyn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lovyn.data.local.entity.MuralPostEntity
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MuralScreen(viewModel: MuralViewModel = viewModel()) {
    val posts by viewModel.posts.collectAsState()
    var textInput by remember { mutableStateOf("") }
    val formatter = remember { SimpleDateFormat("dd 'de' MMM 'às' HH:mm", Locale.getDefault()) }
    
    var editingPost by remember { mutableStateOf<MuralPostEntity?>(null) }

    if (editingPost != null) {
        var editValue by remember { mutableStateOf(editingPost?.content ?: "") }
        AlertDialog(
            onDismissRequest = { editingPost = null },
            title = { Text("Editar Postagem") },
            text = {
                OutlinedTextField(
                    value = editValue,
                    onValueChange = { if (it.length <= 4000) editValue = it },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 10
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.editPost(editingPost!!.id, editValue)
                    editingPost = null
                }) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingPost = null }) { Text("Cancelar") }
            }
        )
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Mural do Amor", fontWeight = FontWeight.Black) },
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
            // Área de Postagem estilo "What's happening?"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text("❤️", fontSize = 20.sp)
                }
                
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                ) {
                    TextField(
                        value = textInput,
                        onValueChange = { if (it.length <= 4000) textInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("O que você está pensando?", fontSize = 18.sp) },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        maxLines = 10
                    )
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${textInput.length}/4000",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (textInput.length > 3900) Color.Red else Color.Gray
                        )
                        
                        Button(
                            onClick = {
                                viewModel.postToMural(textInput)
                                textInput = ""
                            },
                            enabled = textInput.isNotBlank(),
                            shape = RoundedCornerShape(24.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp)
                        ) {
                            Text("Postar", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.5f))

            // Lista de Posts (Twitter-style Feed)
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(posts) { post ->
                    MuralFeedItem(post, formatter, onEdit = { editingPost = it })
                    HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
fun MuralFeedItem(post: MuralPostEntity, formatter: SimpleDateFormat, onEdit: (MuralPostEntity) -> Unit) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Avatar
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(post.authorName.take(1).uppercase(), fontWeight = FontWeight.Bold)
        }

        Column(
            modifier = Modifier
                .padding(start = 12.dp)
                .weight(1f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = post.authorName,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "· ${formatter.format(Date(post.timestamp))}",
                        color = Color.Gray,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (post.isEdited) {
                        Text(
                            text = " · editada",
                            color = Color.Gray.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.labelSmall,
                            fontStyle = FontStyle.Italic
                        )
                    }
                }
                
                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(16.dp)
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = null,
                            tint = Color.Gray
                        )
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Editar") },
                            onClick = {
                                showMenu = false
                                onEdit(post)
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = parseMarkdown(post.content),
                style = MaterialTheme.typography.bodyLarge.copy(
                    lineHeight = 22.sp,
                    letterSpacing = 0.2.sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            
            if (!post.isSynced) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Sincronizando...",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                )
            }
        }
    }
}

fun parseMarkdown(text: String): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            when {
                text.startsWith("*", i) && text.indexOf("*", i + 1) != -1 -> {
                    val end = text.indexOf("*", i + 1)
                    withStyle(style = SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                }
                text.startsWith("_", i) && text.indexOf("_", i + 1) != -1 -> {
                    val end = text.indexOf("_", i + 1)
                    withStyle(style = SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                }
                else -> {
                    append(text[i])
                    i++
                }
            }
        }
    }
}
