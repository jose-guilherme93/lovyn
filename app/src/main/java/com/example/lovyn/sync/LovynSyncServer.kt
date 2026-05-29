package com.example.lovyn.sync

import android.content.Context
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.ChatSettings
import com.example.lovyn.data.local.entity.MessageEntity
import com.example.lovyn.data.local.entity.MuralPostEntity
import com.example.lovyn.data.local.entity.StatusLogEntity
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.model.UserStatus
import com.example.lovyn.notification.NotificationHelper
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.cio.*
import io.ktor.server.engine.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.firstOrNull
import android.util.Base64
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import java.io.File

object LovynSyncServer {
    private var server: ApplicationEngine? = null

    fun start(context: Context) {
        if (server != null) return
        
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Escuta em todas as interfaces (incluindo Tailscale)
                val engine = embeddedServer(CIO, port = 8080, host = "0.0.0.0") {
                    install(ContentNegotiation) {
                        json()
                    }
                    routing {
                        get("/status") {
                            call.respond(mapOf("status" to "online"))
                        }
                        get("/partner_info") {
                            // Este endpoint é chamado pelo parceiro para obter nossos dados
                            val db = DatabaseProvider.getDatabase(context)
                            val settings = db.settingsDao().getSettings().firstOrNull()
                            
                            // Tenta obter a última localização enviada por nós (ou poderíamos pegar em tempo real se tivéssemos permissão aqui)
                            // Para simplificar, vamos retornar o que está no banco ou valores padrão
                            val status = UserStatus(
                                deviceName = settings?.myName ?: "Parceiro",
                                batteryLevel = getBatteryLevel(context),
                                vpnConnected = isVpnConnected(context),
                                lastUpdated = System.currentTimeMillis()
                                // latitude e longitude poderiam vir de um LocationManager se quiséssemos tempo real
                            )
                            call.respond(status)
                        }
                        post("/saudade") {
                            val senderName = call.receive<Map<String, String>>()["senderName"] ?: "Alguém"
                            NotificationHelper(context).showNotification(
                                "Lovyn",
                                "$senderName sente saudades de você <3",
                                android.app.PendingIntent.getActivity(
                                    context, 0,
                                    android.content.Intent(context, com.example.lovyn.MainActivity::class.java),
                                    android.app.PendingIntent.FLAG_IMMUTABLE
                                )
                            )
                            call.respond(mapOf("result" to "ok"))
                        }
                        post("/status_update") {
                            val status = call.receive<UserStatus>()
                            val db = DatabaseProvider.getDatabase(context)
                            db.statusLogDao().insertLog(
                                StatusLogEntity(
                                    userId = "partner",
                                    batteryLevel = status.batteryLevel,
                                    latitude = status.latitude,
                                    longitude = status.longitude
                                )
                            )
                            call.respond(mapOf("result" to "ok"))
                        }
                        post("/message") {
                            val msg = call.receive<Message>()
                            val db = DatabaseProvider.getDatabase(context)
                            
                            var savedPath: String? = null
                            if (msg.mediaUrl != null && msg.type != com.example.lovyn.data.model.MessageType.TEXT) {
                                if (msg.mediaUrl.startsWith("http")) {
                                    savedPath = msg.mediaUrl
                                } else {
                                    try {
                                        val mediaBytes = android.util.Base64.decode(msg.mediaUrl, android.util.Base64.DEFAULT)
                                        val extension = when(msg.type) {
                                            com.example.lovyn.data.model.MessageType.IMAGE -> "jpg"
                                            com.example.lovyn.data.model.MessageType.AUDIO -> "mp3"
                                            com.example.lovyn.data.model.MessageType.VIDEO -> "mp4"
                                            else -> "bin"
                                        }
                                        val fileName = "received_${msg.type.name.lowercase()}_${System.currentTimeMillis()}.$extension"
                                        val file = java.io.File(context.filesDir, fileName)
                                        file.writeBytes(mediaBytes)
                                        savedPath = file.absolutePath
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                        // Fallback para o caso de não ser base64 válido mas ser um caminho/url
                                        savedPath = msg.mediaUrl
                                    }
                                }
                            }

                            db.messageDao().insertMessage(
                                MessageEntity(
                                    senderId = msg.senderId,
                                    text = msg.text,
                                    timestamp = msg.timestamp,
                                    type = msg.type.name,
                                    isSynced = true,
                                    status = "DELIVERED",
                                    replyToId = msg.replyToId?.toLongOrNull(),
                                    replyToText = msg.replyToText,
                                    mediaPath = savedPath,
                                    isEdited = msg.isEdited
                                )
                            )
                            
                            // Enviar confirmação de recebimento se possível (opcional, aqui apenas confirmamos o HTTP OK)

                            com.example.lovyn.util.Logger.log(context, "Nova mensagem recebida de ${msg.senderId}: ${msg.text}")
                            
                            val contentIntent = android.app.PendingIntent.getActivity(
                                context,
                                0,
                                android.content.Intent(context, com.example.lovyn.MainActivity::class.java).apply {
                                    flags = android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP
                                },
                                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                            )

                            NotificationHelper(context).showNotification(
                                msg.senderId,
                                msg.text,
                                contentIntent
                            )
                            call.respond(mapOf("result" to "ok"))
                        }
                        post("/mural_post") {
                            val postMap = call.receive<Map<String, String>>()
                            val author = postMap["authorName"] ?: "Parceiro"
                            val content = postMap["content"] ?: ""
                            val timestamp = postMap["timestamp"]?.toLongOrNull() ?: System.currentTimeMillis()
                            
                            val db = DatabaseProvider.getDatabase(context)
                            db.muralPostDao().insertPost(
                                MuralPostEntity(
                                    authorName = author,
                                    content = content,
                                    timestamp = timestamp,
                                    isSynced = true
                                )
                            )
                            
                            NotificationHelper(context).showNotification(
                                "Novo post no Mural",
                                "$author: $content",
                                android.app.PendingIntent.getActivity(
                                    context, 0,
                                    android.content.Intent(context, com.example.lovyn.MainActivity::class.java),
                                    android.app.PendingIntent.FLAG_IMMUTABLE
                                )
                            )
                            call.respond(mapOf("result" to "ok"))
                        }
                        post("/message_edit") {
                            val data = call.receive<Map<String, String>>()
                            val messageId = data["messageId"]?.toLongOrNull()
                            val newText = data["text"] ?: ""
                            
                            if (messageId != null && newText.isNotBlank()) {
                                val db = DatabaseProvider.getDatabase(context)
                                val original = db.messageDao().getMessageById(messageId)
                                if (original != null) {
                                    db.messageDao().insertMessage(original.copy(text = newText, isEdited = true))
                                }
                            }
                            call.respond(mapOf("result" to "ok"))
                        }
                        post("/message_reaction") {
                            val data = call.receive<Map<String, String>>()
                            val messageId = data["messageId"]?.toLongOrNull()
                            val reaction = data["reaction"]?.takeIf { it.isNotBlank() }
                            
                            if (messageId != null) {
                                val db = DatabaseProvider.getDatabase(context)
                                db.messageDao().updateReaction(messageId, reaction)
                            }
                            call.respond(mapOf("result" to "ok"))
                        }
                        post("/chat_settings") {
                            val received = call.receive<ChatSettings>()
                            val db = DatabaseProvider.getDatabase(context)
                            val current = db.chatSettingsDao().getChatSettingsSync(received.chatId)
                            
                            // Mantém o papel de parede local, pois o caminho do parceiro é inválido aqui
                            val finalSettings = received.copy(
                                wallpaperPath = current?.wallpaperPath
                            )
                            
                            db.chatSettingsDao().updateChatSettings(finalSettings)
                            call.respond(mapOf("result" to "ok"))
                        }
                    }
                }
                server = engine
                engine.start(wait = false)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun stop() {
        server?.stop(1000, 2000)
        server = null
    }

    private fun getBatteryLevel(context: Context): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    private fun isVpnConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork
        val caps = cm.getNetworkCapabilities(activeNetwork)
        return caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ?: false
    }
}
