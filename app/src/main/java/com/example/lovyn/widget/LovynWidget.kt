package com.example.lovyn.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.unit.sp
import com.example.lovyn.data.local.DatabaseProvider
import kotlinx.coroutines.flow.firstOrNull
import java.util.Calendar
import java.util.concurrent.TimeUnit

class LovynWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = DatabaseProvider.getDatabase(context)
        val latestStatus = db.statusLogDao().getLatestStatus("partner").firstOrNull()
        val settings = db.settingsDao().getSettings().firstOrNull()
        
        val meetingDate = settings?.meetingDate ?: 0L
        
        val timeSinceMeeting = if (meetingDate > 0L) {
            val now = Calendar.getInstance()
            val met = Calendar.getInstance().apply { timeInMillis = meetingDate }
            val years = now.get(Calendar.YEAR) - met.get(Calendar.YEAR)
            val totalDays = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - meetingDate)
            if (years > 0) "$years a, ${totalDays % 365} d" else "$totalDays dias"
        } else "Lovyn"

        provideContent {
            GlanceTheme {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(Color.White)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = settings?.partnerName?.ifBlank { "Amor" } ?: "Amor",
                        style = TextStyle(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = timeSinceMeeting,
                        style = TextStyle(fontSize = 12.dp.value.sp)
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val battery = latestStatus?.batteryLevel ?: 0
                        Text(
                            text = "$battery% ${if(battery > 20) "🔋" else "🪫"}",
                            style = TextStyle(fontWeight = FontWeight.Medium)
                        )
                    }
                }
            }
        }
    }
}
