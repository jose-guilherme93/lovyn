package com.example.lovyn.ui.components.chat

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.lovyn.data.model.Message

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageContextMenu(
    message: Message,
    isMe: Boolean,
    onDismiss: () -> Unit,
    onReaction: (String) -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onInfo: () -> Unit,
    onShare: () -> Unit,
    onCopyImage: () -> Unit,
    onReply: () -> Unit,
    onSelect: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(modifier = Modifier.padding(bottom = 32.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf("❤️", "😂", "😮", "😢", "🙏", "👍").forEach { emoji ->
                    TextButton(onClick = { onReaction(emoji) }) {
                        Text(emoji, style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
            
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            ContextMenuItem(Icons.AutoMirrored.Filled.Reply, "Responder", onReply)
            if (isMe && message.type == com.example.lovyn.data.model.MessageType.TEXT) {
                ContextMenuItem(Icons.Default.Edit, "Editar", onEdit)
            }
            ContextMenuItem(Icons.Default.ContentCopy, "Copiar texto", onCopy)
            if (message.mediaUrl != null) {
                ContextMenuItem(Icons.Default.ContentCopy, "Copiar mídia", onCopyImage)
            }
            ContextMenuItem(Icons.Default.Share, "Compartilhar", onShare)
            ContextMenuItem(Icons.Default.CheckCircle, "Selecionar", onSelect)
            ContextMenuItem(Icons.Default.Info, "Informações", onInfo)
            ContextMenuItem(Icons.Default.Delete, "Apagar", onDelete, color = Color.Red)
        }
    }
}

@Composable
fun ContextMenuItem(icon: ImageVector, label: String, onClick: () -> Unit, color: Color = MaterialTheme.colorScheme.onSurface) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge, color = color)
        }
    }
}
