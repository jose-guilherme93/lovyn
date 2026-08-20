package com.example.lovyn.ui.components.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun EmojiPickerGrid(
    onEmojiSelected: (String) -> Unit,
    onStickerClick: () -> Unit,
    showStickers: Boolean,
    onStickerSelected: (String) -> Unit
) {
    val emojis = listOf(
        "❤️", "😍", "😘", "🥰", "😊", "😂", "😭", "🥺",
        "🔥", "✨", "🙌", "🙏", "👍", "🤣", "🤔", "🙄",
        "😅", "😏", "🤤", "😈", "🤤", "😴", "🤫", "🤥",
        "🤡", "🤠", "🥳", "😎", "🤓", "🧐", "😕", "😟",
        "🙁", "☹️", "😮", "😯", "😲", "😳", "🥺", "😦"
    )

    Column {
        TabRow(selectedTabIndex = if (showStickers) 1 else 0) {
            Tab(selected = !showStickers, onClick = { if (showStickers) onStickerClick() }) {
                Icon(Icons.Default.EmojiEmotions, null, modifier = Modifier.padding(8.dp))
            }
            Tab(selected = showStickers, onClick = { if (!showStickers) onStickerClick() }) {
                Icon(Icons.Default.StickyNote2, null, modifier = Modifier.padding(8.dp))
            }
        }

        if (showStickers) {
            LocalStickerPicker(
                onDismiss = {},
                onStickerSelected = onStickerSelected
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(48.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(8.dp)
            ) {
                items(emojis) { emoji ->
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable { onEmojiSelected(emoji) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(emoji, fontSize = 24.sp)
                    }
                }
            }
        }
    }
}
