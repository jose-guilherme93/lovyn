package com.example.lovyn.sync

import android.content.Context
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.MessageEntity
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

object LovynSyncServer {
    private var server: ApplicationEngine? = null

    fun start(context: Context) {
        if (server != null) return
        
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val engine = embeddedServer(CIO, port = 8080, host = "0.0.0.0") {
                    install(ContentNegotiation) {
                        json()
                    }
                    routing {
                        get("/status") {
                            call.respond(mapOf("status" to "online"))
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
                            db.messageDao().insertMessage(
                                MessageEntity(
                                    senderId = msg.senderId,
                                    text = msg.text,
                                    timestamp = msg.timestamp,
                                    type = msg.type.name,
                                    isSynced = true
                                )
                            )
                            NotificationHelper(context).showNotification(
                                "Nova mensagem",
                                msg.text
                            )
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
}
