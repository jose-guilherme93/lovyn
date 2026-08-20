package com.example.lovyn.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.app.PendingIntent
import android.media.AudioAttributes
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.example.lovyn.R

import android.net.Uri

class NotificationHelper(private val context: Context) {
    private val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val channelId = "lovyn_channel"
    private val callChannelId = "lovyn_call_channel"

    companion object {
        const val KEY_TEXT_REPLY = "key_text_reply"
        
        // Notification IDs
        const val ID_CHAT = 1001
        const val ID_FEED = 1002
        const val ID_CALENDAR = 1003
        const val ID_SAUDADE = 1004
        const val ID_DELIVERY_FAILURE = 1005
        const val ID_STORY = 1006
    }

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Lovyn Notifications", NotificationManager.IMPORTANCE_HIGH)
            manager.createNotificationChannel(channel)

            val callChannel = NotificationChannel(
                callChannelId,
                "Lovyn Calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificações de chamadas de voz"
                setSound(
                    android.provider.Settings.System.DEFAULT_RINGTONE_URI,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 1000)
            }
            manager.createNotificationChannel(callChannel)

            val deliveryChannel = NotificationChannel(
                "delivery_failures",
                "Falhas de Entrega",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificações quando uma mensagem não pôde ser entregue"
            }
            manager.createNotificationChannel(deliveryChannel)
        }
    }

    fun showDeliveryFailureNotification(messageId: String, textSnippet: String) {
        val intent = createDeepLinkIntent("lovyn://chat")
        val notification = NotificationCompat.Builder(context, "delivery_failures")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Falha ao enviar mensagem")
            .setContentText(textSnippet)
            .setAutoCancel(true)
            .setContentIntent(intent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify(messageId.hashCode(), notification)
    }

    fun cancelAll() {
        manager.cancelAll()
    }

    private fun createDeepLinkIntent(uriString: String): PendingIntent? {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(uriString),
            context,
            com.example.lovyn.MainActivity::class.java
        )
        return PendingIntent.getActivity(
            context,
            uriString.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showChatNotification(sender: String, message: String) {
        val intent = createDeepLinkIntent("lovyn://chat/latest")
        showNotification(sender, message, intent, ID_CHAT)
    }

    fun showFeedNotification(author: String, content: String, postId: String? = null) {
        val uri = if (postId != null) "lovyn://feed/thread/$postId" else "lovyn://feed"
        val intent = createDeepLinkIntent(uri)
        showNotification("Mural do Casal", "$author: $content", intent, ID_FEED)
    }

    fun showCalendarNotification(title: String, creator: String) {
        val intent = createDeepLinkIntent("lovyn://calendar")
        showNotification("Novo no Calendário", "$creator adicionou: $title", intent, ID_CALENDAR)
    }

    fun showSaudadeNotification(sender: String, message: String) {
        val intent = createDeepLinkIntent("lovyn://partner_hub")
        showNotification("Lovyn ❤️", message, intent, ID_SAUDADE)
    }

    fun showSecurityNotification(title: String, message: String) {
        val intent = createDeepLinkIntent("lovyn://pairing")
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setContentIntent(intent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ERROR)
            .build()
        manager.notify(9999, notification)
    }

    fun showStoryMilestoneNotification(title: String, years: Int = 0, months: Int = 0) {
        val timeLabel = when {
            years > 0 -> "Há $years ${if (years == 1) "ano" else "anos"}"
            months > 0 -> "Há $months ${if (months == 1) "mês" else "meses"}"
            else -> "Lembrança de hoje"
        }
        val intent = createDeepLinkIntent("lovyn://story")
        showNotification(timeLabel, "Nesse dia: $title. ❤️", intent, ID_STORY)
    }

    fun showNotification(title: String, message: String, contentIntent: PendingIntent? = null, notificationId: Int = 1001) {
        // Ação de resposta direta
        val remoteInput = RemoteInput.Builder(KEY_TEXT_REPLY)
            .setLabel("Responder...")
            .build()

        val replyIntent = Intent(context, ReplyReceiver::class.java)
        val replyPendingIntent = PendingIntent.getBroadcast(
            context,
            100,
            replyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )

        val replyAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_send,
            "Responder",
            replyPendingIntent
        ).addRemoteInput(remoteInput).build()

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .addAction(replyAction)
            .build()
            
        manager.notify(notificationId, notification)
    }
}
