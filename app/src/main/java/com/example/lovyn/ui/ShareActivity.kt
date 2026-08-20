package com.example.lovyn.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Feed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.ui.theme.LovynTheme
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.util.*

class ShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val sharedText = if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT)
        } else null

        if (sharedText == null) {
            Toast.makeText(this, "Nada para compartilhar", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setContent {
            LovynTheme {
                ShareDialog(
                    text = sharedText,
                    onShareToChat = { shareToChat(sharedText) },
                    onShareToFeed = { shareToFeed(sharedText) },
                    onDismiss = { finish() }
                )
            }
        }
    }

    private fun shareToChat(text: String) {
        lifecycleScope.launch {
            val chatRepo = RepositoryProvider.getChatRepository(this@ShareActivity)
            val settingsRepository = RepositoryProvider.getSettingsRepository(this@ShareActivity)
            val settings = settingsRepository.getGlobalSettings().firstOrNull()
            val myName = settings?.myName?.ifBlank { "Eu" } ?: "Eu"
            
            val message = Message(
                id = UUID.randomUUID().toString(),
                senderId = myName,
                text = text,
                timestamp = System.currentTimeMillis()
            )
            chatRepo.sendMessage("couple_id", message)
            Toast.makeText(this@ShareActivity, "Compartilhado no Chat", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun shareToFeed(text: String) {
        lifecycleScope.launch {
            val settingsRepository = RepositoryProvider.getSettingsRepository(this@ShareActivity)
            val feedPostDao = RepositoryProvider.getFeedPostDao(this@ShareActivity)
            val settings = settingsRepository.getGlobalSettings().firstOrNull()
            val myName = settings?.myName?.ifBlank { "Eu" } ?: "Eu"
            
            val newPost = com.example.lovyn.data.local.entity.FeedPostEntity(
                authorName = myName,
                authorPhotoPath = settings?.myProfilePhotoPath,
                content = text,
                timestamp = System.currentTimeMillis()
            )
            feedPostDao.insertPost(newPost)
            Toast.makeText(this@ShareActivity, "Compartilhado no Feed", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareDialog(
    text: String,
    onShareToChat: () -> Unit,
    onShareToFeed: () -> Unit,
    onDismiss: () -> Unit
) {
    BasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(28.dp))
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "Compartilhar no Lovyn",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = text,
                    modifier = Modifier.padding(12.dp),
                    maxLines = 4,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ShareOption(
                    icon = Icons.AutoMirrored.Filled.Chat,
                    label = "Chat",
                    onClick = onShareToChat
                )
                ShareOption(
                    icon = Icons.AutoMirrored.Filled.Feed,
                    label = "Feed",
                    onClick = onShareToFeed
                )
            }
        }
    }
}

@Composable
fun ShareOption(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }.padding(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}
