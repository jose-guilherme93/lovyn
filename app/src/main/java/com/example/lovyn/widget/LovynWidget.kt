package com.example.lovyn.widget

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.lovyn.data.local.DatabaseProvider
import kotlinx.coroutines.flow.firstOrNull
import com.example.lovyn.util.LocationUtils
import java.io.File
import androidx.glance.appwidget.cornerRadius
import androidx.glance.layout.Alignment
import androidx.glance.layout.ContentScale
import androidx.glance.text.FontStyle
import androidx.glance.ColorFilter
import androidx.glance.appwidget.updateAll
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import com.example.lovyn.MainActivity

import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import com.example.lovyn.util.MapUtils

class LovynWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = DatabaseProvider.getDatabase(context)
        val latestPartnerStatus = db.statusLogDao().getLatestStatus("partner").firstOrNull()
        val latestMyStatus = db.statusLogDao().getLatestStatus("me").firstOrNull()
        val settings = db.settingsDao().getSettings().firstOrNull()
        
        val partnerPhoto = settings?.partnerProfilePhotoPath?.let { path ->
            val file = File(path)
            if (file.exists()) {
                BitmapFactory.decodeFile(path)
            } else null
        }
        
        val myPhoto = settings?.myProfilePhotoPath?.let { path ->
            val file = File(path)
            if (file.exists()) {
                BitmapFactory.decodeFile(path)
            } else null
        }

        val distance = if (latestMyStatus != null && latestPartnerStatus != null) {
            LocationUtils.calculateDistance(
                latestMyStatus.latitude, latestMyStatus.longitude,
                latestPartnerStatus.latitude, latestPartnerStatus.longitude
            )
        } else null

        val mapBitmap = if (latestMyStatus != null && latestPartnerStatus != null) {
            MapUtils.getWidgetMapBitmap(
                context, 
                latestMyStatus.latitude, latestMyStatus.longitude,
                latestPartnerStatus.latitude, latestPartnerStatus.longitude,
                settings?.partnerProfilePhotoPath
            )
        } else null

        provideContent {
            GlanceTheme {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(Color.White)
                        .cornerRadius(28.dp)
                        .padding(12.dp)
                        .clickable(actionStartActivity<MainActivity>()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Map Section (Top)
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                            .background(Color(0xFFF8F9FA))
                            .cornerRadius(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (mapBitmap != null) {
                            Image(
                                provider = ImageProvider(mapBitmap),
                                contentDescription = "Mapa",
                                modifier = GlanceModifier.fillMaxSize().cornerRadius(20.dp),
                                contentScale = ContentScale.Crop
                            )
                            
                            // Distance Overlay on Map
                            if (distance != null) {
                                Box(
                                    modifier = GlanceModifier
                                        .padding(8.dp)
                                        .background(Color(0xFFFF85A1))
                                        .cornerRadius(12.dp)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = LocationUtils.formatDistance(distance),
                                        style = TextStyle(color = ColorProvider(Color.White), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        } else if (distance != null && distance <= 100.0) {
                            // Juntos Mode Fallback: Big Heart
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "❤️",
                                    style = TextStyle(fontSize = 120.sp)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    // Overlapping photos
                                    Box(modifier = GlanceModifier.size(45.dp).cornerRadius(22.dp)) {
                                        if (myPhoto != null) {
                                            Image(
                                                provider = ImageProvider(myPhoto),
                                                contentDescription = null,
                                                modifier = GlanceModifier.fillMaxSize().cornerRadius(22.dp),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Box(modifier = GlanceModifier.fillMaxSize().background(Color.LightGray).cornerRadius(22.dp)) {}
                                        }
                                    }
                                    Spacer(modifier = GlanceModifier.width((-15).dp))
                                    Box(modifier = GlanceModifier.size(45.dp).cornerRadius(22.dp)) {
                                        if (partnerPhoto != null) {
                                            Image(
                                                provider = ImageProvider(partnerPhoto),
                                                contentDescription = null,
                                                modifier = GlanceModifier.fillMaxSize().cornerRadius(22.dp),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Box(modifier = GlanceModifier.fillMaxSize().background(Color.LightGray).cornerRadius(22.dp)) {}
                                        }
                                    }
                                }
                                Text(
                                    text = "Juntos ❤️",
                                    modifier = GlanceModifier.padding(top = 100.dp),
                                    style = TextStyle(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = ColorProvider(Color(0xFFFF85A1))
                                    )
                                )
                            }
                        } else {
                            Text("Buscando localização...", style = TextStyle(fontSize = 12.sp, color = ColorProvider(Color.Gray)))
                        }
                    }

                    Spacer(modifier = GlanceModifier.height(12.dp))

                    // Status Section (Bottom)
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = settings?.partnerName?.ifBlank { "Amor" } ?: "Amor",
                                    style = TextStyle(
                                        fontWeight = FontWeight.Bold, 
                                        fontSize = 18.sp, 
                                        color = ColorProvider(Color(0xFFFF85A1))
                                    )
                                )
                                Spacer(modifier = GlanceModifier.width(8.dp))
                                Text(
                                    text = latestPartnerStatus?.mood ?: settings?.partnerMood ?: "😊",
                                    style = TextStyle(fontSize = 18.sp)
                                )
                            }
                            
                            val arrivalTime = latestPartnerStatus?.arrivalTime
                            val timeText = if (arrivalTime != null) {
                                val mins = (System.currentTimeMillis() - arrivalTime) / 60000
                                if (mins < 1) "Acabou de chegar"
                                else if (mins < 60) "Lá há ${mins}m"
                                else "Lá há ${mins / 60}h"
                            } else {
                                settings?.partnerPhrase?.ifBlank { "Oi amor! ❤️" } ?: "Oi amor! ❤️"
                            }

                            Text(
                                text = timeText,
                                style = TextStyle(
                                    fontSize = 13.sp, 
                                    color = ColorProvider(Color.DarkGray),
                                    fontStyle = FontStyle.Normal
                                ),
                                maxLines = 1
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            val battery = latestPartnerStatus?.batteryLevel ?: 0
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "$battery%",
                                    style = TextStyle(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = ColorProvider(if (battery < 20) Color.Red else Color(0xFF4CAF50))
                                    )
                                )
                                Text(
                                    text = if (battery > 20) " 🔋" else " 🪫",
                                    style = TextStyle(fontSize = 12.sp)
                                )
                                Spacer(modifier = GlanceModifier.width(8.dp))
                                // Refresh Button
                                Image(
                                    provider = ImageProvider(android.R.drawable.stat_notify_sync),
                                    contentDescription = "Atualizar",
                                    modifier = GlanceModifier.size(20.dp).clickable(actionRunCallback<RefreshAction>()),
                                    colorFilter = ColorFilter.tint(ColorProvider(Color(0xFFFF85A1)))
                                )
                            }
                            if (latestPartnerStatus != null) {
                                val timeDiff = System.currentTimeMillis() - latestPartnerStatus.timestamp
                                val updatedText = when {
                                    timeDiff < 60000 -> "Agora"
                                    timeDiff < 3600000 -> "${timeDiff / 60000}m atrás"
                                    else -> "${timeDiff / 3600000}h atrás"
                                }
                                Text(
                                    text = updatedText,
                                    style = TextStyle(fontSize = 10.sp, color = ColorProvider(Color.Gray))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        // Trigger sync
        val db = DatabaseProvider.getDatabase(context)
        val settings = db.settingsDao().getSettings().firstOrNull()
        val ip = settings?.let { it.partnerAddress.ifBlank { it.partnerIp } } ?: ""
        
        if (ip.isNotBlank()) {
            com.example.lovyn.data.repository.RepositoryProvider.getUserRepository(context).fetchPartnerStatus(ip)
        }
        
        // Update widget
        LovynWidget().updateAll(context)
    }
}
