package com.example.lovyn.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Sd
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lovyn.ui.screens.MediaQuality

@Composable
fun QualitySelectionDialog(
    currentQuality: MediaQuality,
    standardResolution: String,
    standardSize: String,
    hdResolution: String,
    hdSize: String,
    onQualitySelected: (MediaQuality) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("CONCLUÍDO", color = MaterialTheme.colorScheme.primary)
            }
        },
        title = {
            Text(
                text = "Qualidade da mídia",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.selectableGroup()) {
                Text(
                    "As fotos em alta definição são mais nítidas. As fotos padrão usam menos espaço de armazenamento e são enviadas mais rapidamente.",
                    fontSize = 14.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                QualityOption(
                    title = "Qualidade padrão",
                    resolution = standardResolution,
                    size = standardSize,
                    selected = currentQuality == MediaQuality.STANDARD,
                    icon = Icons.Default.Sd,
                    onClick = { onQualitySelected(MediaQuality.STANDARD) }
                )

                Spacer(modifier = Modifier.height(8.dp))

                QualityOption(
                    title = "Alta definição",
                    resolution = hdResolution,
                    size = hdSize,
                    selected = currentQuality == MediaQuality.HD,
                    icon = Icons.Default.Hd,
                    onClick = { onQualitySelected(MediaQuality.HD) }
                )
            }
        },
        containerColor = Color(0xFF232D36), // WhatsApp dark theme color
        titleContentColor = Color.White,
        textContentColor = Color.White
    )
}

@Composable
private fun QualityOption(
    title: String,
    resolution: String,
    size: String,
    selected: Boolean,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            )
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null, // Handled by Row selectable
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
                unselectedColor = Color.Gray
            )
        )
        
        Spacer(modifier = Modifier.width(12.dp))
        
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(text = "$resolution • $size", fontSize = 14.sp, color = Color.Gray)
        }

        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
