package com.example.lovyn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lovyn.ui.viewmodel.ChatSettingsViewModel

@Composable
fun ChatProfileScreen(
    chatId: String,
    partnerName: String,
    viewModel: ChatSettingsViewModel = viewModel()
) {
    val settings by viewModel.getSettings(chatId).collectAsState()
    val currentColor = settings?.bubbleColor?.let { Color(it) } ?: Color(0xFFDCF8C6)

    Column(modifier = Modifier.padding(16.dp)) {
        Text(text = "Perfil de $partnerName", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(24.dp))
        Text("Cor dos balões:")
        
        Row(
            modifier = Modifier.padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val colors = listOf(Color(0xFFDCF8C6), Color(0xFFE3F2FD), Color(0xFFFCE4EC), Color(0xFFF3E5F5))
            colors.forEach { color ->
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(color, CircleShape)
                        .clickable { viewModel.updateBubbleColor(chatId, color.toArgb()) }
                )
            }
        }
    }
}
