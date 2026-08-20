package com.example.lovyn.sync

import android.content.Context
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.*
import com.example.lovyn.data.model.*
import com.example.lovyn.notification.NotificationHelper
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.server.plugins.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.netty.*
import io.ktor.server.engine.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.http.content.*
import io.ktor.server.netty.NettyApplicationRequest
import io.netty.handler.ssl.SslHandler
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import android.util.Base64
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.compose.runtime.mutableStateMapOf
import com.example.lovyn.data.repository.IWidgetUpdater
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.util.MediaUtils
import java.io.File
import java.util.UUID

object LovynSyncServer {
    private var server: ApplicationEngine? = null
    var isAppActive: Boolean = false
    var isUserInChat: Boolean = false
    var lastUserActivity: Long = System.currentTimeMillis()
    var isTyping: Boolean = false
    var isRecordingAudio: Boolean = false
    var isRecordingVideo: Boolean = false

    // Signaling Cache
    val pendingOffers = mutableStateMapOf<String, CallOffer>()
    val pendingAnswers = mutableStateMapOf<String, CallAnswer>()
    val pendingIceCandidates = mutableStateMapOf<String, MutableList<IceCandidateMessage>>()
    var onCallOfferReceived: ((CallOffer) -> Unit)? = null
    var onCallAnswerReceived: ((CallAnswer) -> Unit)? = null
    var onIceCandidateReceived: ((IceCandidateMessage) -> Unit)? = null
    var onCallHangupReceived: ((CallHangup) -> Unit)? = null

    var widgetUpdater: IWidgetUpdater? = null

    private val jsonConfig = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private suspend fun validateToken(call: ApplicationCall, settings: SettingsEntity?, context: Context): Boolean {
        if (settings == null) return false
        
        val token = call.request.headers["X-Pairing-Token"]

        // Se não tiver token configurado, não permite nada além do endpoint público de pareamento
        if (settings.pairingToken == null) return false

        // US2: Em conexões HTTPS (porta 8443), tentamos validar o certificado mTLS
        // mas NÃO rejeitamos se o certificado não for apresentado — o servidor Netty
        // não está configurado com setNeedClientAuth(true) porque o Ktor não expõe essa
        // configuração no sslConnector. A autenticação primária é feita via token.
        // A validação do certificado cliente é complementar para logging e futuro uso.
        if (call.request.local.serverPort == 8443) {
            try {
                val nettyRequest = call.request as? NettyApplicationRequest
                val sslHandler = nettyRequest?.context?.pipeline()?.get(SslHandler::class.java)
                val sslSession = sslHandler?.engine()?.session

                val clientCert = try {
                    sslSession?.peerCertificates?.firstOrNull() as? java.security.cert.X509Certificate
                } catch (e: Exception) {
                    null
                }

                if (clientCert != null) {
                    val tlsManager = RepositoryProvider.getTlsManager(context)
                    val clientFingerprint = tlsManager.computeFingerprint(clientCert)
                    val pinnedFingerprint = settings.partnerCertFingerprint
                    if (pinnedFingerprint != null && pinnedFingerprint != clientFingerprint) {
                        com.example.lovyn.util.Logger.e(context, "TLS", "REJEITADO: Certificado cliente mismatch! $clientFingerprint != $pinnedFingerprint")
                        return false
                    }
                    if (pinnedFingerprint != null) {
                        com.example.lovyn.util.Logger.i(context, "TLS", "mTLS: Certificado cliente validado com sucesso.")
                    }
                } else {
                    com.example.lovyn.util.Logger.w(context, "TLS", "Conexão sem certificado de cliente em porta segura. " +
                            "A autenticação via token será usada como fallback.")
                }
            } catch (e: Exception) {
                com.example.lovyn.util.Logger.w(context, "TLS", "Erro ao validar mTLS: ${e.message}")
            }
        }

        val isValid = token == settings.pairingToken
        
        if (isValid) {
            val remoteHost = call.request.origin.remoteHost
            if (remoteHost != "127.0.0.1" && remoteHost != "0.0.0.0" && remoteHost != settings.partnerAddress) {
                // T077: Update partner address to ensure we can reach them back
                CoroutineScope(Dispatchers.IO).launch {
                    val db = DatabaseProvider.getDatabase(context)
                    db.settingsDao().updateSettings(settings.copy(
                        partnerAddress = remoteHost,
                        lastPartnerSeen = System.currentTimeMillis()
                    ))
                }
            }
        }

        return isValid
    }

    fun start(context: Context) {
        if (server != null) return
        
        // T077: Disable Netty native transport to avoid noisy (and sometimes fatal) errors on Android
        System.setProperty("io.netty.transport.noNative", "true")
        
        val handler = CoroutineExceptionHandler { _, exception ->
            com.example.lovyn.util.Logger.e(context, "SyncServer", "Critical server error: ${exception.message}")
            exception.printStackTrace()
        }

        CoroutineScope(Dispatchers.IO + SupervisorJob() + handler).launch {
            try {
                val tlsManager = RepositoryProvider.getTlsManager(context)
                // T077: Ensure certificate is valid and cached in PKCS12 file BEFORE starting server
                tlsManager.getOrCreateMyCert()

                val keyStorePassword = "temporary-password"
                val keyStore = tlsManager.getSslKeyStore(keyStorePassword)
                
                // T077: Debug log and safety check
                if (!keyStore.containsAlias("lovyn-identity") || keyStore.getCertificateChain("lovyn-identity") == null) {
                    com.example.lovyn.util.Logger.e(context, "SyncServer", "Identidade TLS corrompida ou ausente! Tentando recuperar...")
                    tlsManager.rotateCert() // This will regenerate everything
                    return@launch // Stop this attempt, rotateCert will eventually trigger a restart if needed or next start will work
                }

                val environment = applicationEngineEnvironment {
                    // Port 8443: HTTPS para sync de dados
                    // NOTA: Não configuramos trustStore nem setNeedClientAuth aqui porque o Ktor
                    // não expõe essas opções no sslConnector. A validação do certificado do parceiro
                    // é feita manualmente no validateToken() e no HttpClientProvider.
                    sslConnector(
                        keyStore = keyStore,
                        keyAlias = "lovyn-identity",
                        keyStorePassword = { keyStorePassword.toCharArray() },
                        privateKeyPassword = { keyStorePassword.toCharArray() }
                    ) {
                        port = 8443
                        host = "0.0.0.0"
                    }

                    // Port 8080: Plain HTTP for initial discovery and pairing (token-only validation)
                    connector {
                        port = 8080
                        host = "0.0.0.0"
                    }

                    module {
                        install(ContentNegotiation) {
                            json(jsonConfig)
                        }
                        routing {
                            // Public Pairing Endpoint
                            post("/pair/request") {
                                val request = call.receive<PairingRequest>()
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                
                                val remoteHost = call.request.origin.remoteHost
                                com.example.lovyn.util.Logger.net(context, "Recebida requisição de pareamento de: ${request.deviceName} (${remoteHost}) com código ${request.pairingCode}")

                                if (settings != null && settings.pairingCode == request.pairingCode) {
                                    // Single-use link check
                                    if (settings.linkCode == request.pairingCode && settings.linkUsedAt > 0) {
                                        com.example.lovyn.util.Logger.w(context, "Network", "Falha no pareamento: Link já utilizado.")
                                        call.respond(PairingResponse("LINK_ALREADY_USED"))
                                        return@post
                                    }

                                    // Se já temos um token, retornamos ele. Se não, geramos um novo.
                                    val tokenToReturn = settings.pairingToken ?: UUID.randomUUID().toString()
                                    
                                    com.example.lovyn.util.Logger.net(context, "Código de pareamento válido! Retornando token.")

                                    // TLS: Save partner cert if provided
                                    if (request.certificatePem != null && request.userUuid.isNotBlank()) {
                                        RepositoryProvider.getTlsManager(context).storePartnerCert(
                                            request.certificatePem,
                                            request.userUuid
                                        )
                                    }

                                    // T077: Automatic IP update from pairing request
                                    val finalPartnerAddress = if (request.tailscaleIp?.isNotBlank() == true) {
                                        request.tailscaleIp
                                    } else if (remoteHost != "127.0.0.1" && remoteHost != "0.0.0.0") {
                                        remoteHost
                                    } else {
                                        settings.partnerAddress
                                    }

                                    db.settingsDao().updateSettings(settings.copy(
                                        pairingToken = tokenToReturn,
                                        isPairingAuthorized = true,
                                        partnerName = request.deviceName,
                                        partnerUuid = request.userUuid,
                                        partnerAddress = finalPartnerAddress,
                                        isPaired = true,
                                        connectionStatus = "CONNECTED",
                                        linkUsedAt = if (settings.linkCode == request.pairingCode) System.currentTimeMillis() else settings.linkUsedAt
                                    ))

                                    // TLS: Return my cert
                                    val tlsManager = RepositoryProvider.getTlsManager(context)
                                    val myCertEntity = tlsManager.getOrCreateMyCert()
                                    val myCertX509 = tlsManager.getMyCertificate()
                                    val myCertPem = myCertX509?.let { tlsManager.exportCertToPem(it) }

                                    // T077: Return my IP to the partner
                                    val vpnManager = RepositoryProvider.getVpnTunnelManager(context)
                                    val myIp = vpnManager.getTailscaleIp()

                                    call.respond(PairingResponse(
                                        status = "SUCCESS",
                                        pairingToken = tokenToReturn,
                                        partnerName = settings.myName,
                                        userUuid = settings.myUuid,
                                        certificatePem = myCertPem,
                                        fingerprintSha256 = myCertEntity.fingerprintSha256,
                                        tailscaleIp = myIp
                                    ))

                                    // Reinicia o servidor para recarregar trustStore e certificados
                                    com.example.lovyn.util.Logger.i(context, "SyncServer", "Pareamento concluído. Reiniciando servidor para recarregar configurações TLS...")
                                    CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                                        delay(500)
                                        stop()
                                        start(context)
                                    }
                                } else {
                                    com.example.lovyn.util.Logger.w(context, "Network", "Falha no pareamento: Código ${request.pairingCode} é inválido (esperado: ${settings?.pairingCode})")
                                    call.respond(PairingResponse("INVALID_CODE"))
                                }
                            }

                            // Protected Endpoints
                            get("/status") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@get
                                }

                                call.respond(mapOf(
                                    "status" to "online",
                                    "isAppActive" to isAppActive,
                                    "inChat" to isUserInChat,
                                    "lastActivity" to lastUserActivity,
                                    "isTyping" to isTyping,
                                    "isRecordingAudio" to isRecordingAudio,
                                    "isRecordingVideo" to isRecordingVideo
                                ))
                            }

                            get("/sync/manifest") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@get
                                }

                                val manifest = SyncManifest(
                                    lastMessageUpdate = db.messageDao().getMaxLastUpdated() ?: 0,
                                    lastFeedUpdate = db.feedPostDao().getMaxLastUpdated() ?: 0,
                                    lastCalendarUpdate = db.calendarTaskDao().getMaxLastUpdated() ?: 0
                                )
                                call.respond(manifest)
                            }

                            get("/sync/data") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@get
                                }

                                val since = call.request.queryParameters["since"]?.toLongOrNull() ?: 0
                                val payload = SyncDataPayload(
                                    messages = db.messageDao().getMessagesModifiedAfter(since),
                                    feedPosts = db.feedPostDao().getPostsModifiedAfter(since),
                                    calendarTasks = db.calendarTaskDao().getTasksModifiedAfter(since)
                                )
                                call.respond(payload)
                            }

                            get("/media/{filename}") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@get
                                }
                                
                                val filename = call.parameters["filename"] ?: return@get call.respond(HttpStatusCode.BadRequest)
                                val file = File(context.filesDir, filename)
                                
                                if (file.exists()) {
                                    call.respondFile(file)
                                } else {
                                    // Tenta procurar em outros diretórios se necessário (ex: external)
                                    val externalFile = File(context.getExternalFilesDir(null), filename)
                                    if (externalFile.exists()) {
                                        call.respondFile(externalFile)
                                    } else {
                                        call.respond(HttpStatusCode.NotFound)
                                    }
                                }
                            }

                            get("/partner_info") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@get
                                }
                                
                                // Tenta obter a última localização enviada por nós
                                val latestLog = db.statusLogDao().getLatestStatus("me").firstOrNull()
                                
                                val photoBase64 = settings?.myProfilePhotoPath?.let { path ->
                                    try {
                                        val file = File(path)
                                        if (file.exists()) {
                                            MediaUtils.processAndCompressProfilePhoto(path, 256)
                                        } else null
                                    } catch (e: Exception) { null }
                                }

                                val status = UserStatus(
                                    deviceName = settings?.myName ?: "Parceiro",
                                    batteryLevel = getBatteryLevel(context),
                                    vpnConnected = isVpnConnected(context),
                                    latitude = latestLog?.latitude ?: 0.0,
                                    longitude = latestLog?.longitude ?: 0.0,
                                    lastUpdated = System.currentTimeMillis(),
                                    onlineStatus = if (isAppActive) "online" else "offline",
                                    mood = settings?.myMood ?: "😊",
                                    phrase = settings?.myPhrase ?: "",
                                    profilePhotoBase64 = photoBase64,
                                    blueskyHandle = settings?.blueskyHandle ?: "",
                                    userUuid = settings?.myUuid ?: "",
                                    locationArrivalTime = latestLog?.arrivalTime,
                                    batchVersion = 2
                                )
                                call.respond(status)
                            }

                            get("/sync/location_history") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@get
                                }

                                val since = call.request.queryParameters["since"]?.toLongOrNull() ?: 0
                                val logs = db.statusLogDao().getLogsForUserSync("me", since)
                                
                                val statusList = logs.map { log ->
                                    UserStatus(
                                        latitude = log.latitude,
                                        longitude = log.longitude,
                                        batteryLevel = log.batteryLevel,
                                        lastUpdated = log.timestamp,
                                        locationArrivalTime = log.arrivalTime
                                    )
                                }
                                call.respond(statusList)
                            }

                            post("/sync/location_batch") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                val statuses = call.receive<List<UserStatus>>()
                                
                                statuses.forEach { status ->
                                    db.statusLogDao().insertLog(
                                        StatusLogEntity(
                                            userId = "partner",
                                            batteryLevel = status.batteryLevel,
                                            latitude = status.latitude,
                                            longitude = status.longitude,
                                            timestamp = status.lastUpdated,
                                            movementState = status.movementState.name,
                                            arrivalTime = status.locationArrivalTime
                                        )
                                    )
                                }
                                
                                call.respond(mapOf("result" to "ok", "synced" to statuses.size))
                            }
                            
                            post("/saudade") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                val data = call.receive<Map<String, String>>()
                                val senderName = data["senderName"] ?: "Seu amor"
                                val customMessage = data["message"]
                                
                                val notificationText = if (customMessage.isNullOrBlank()) {
                                    "$senderName está sentindo saudades! ❤️"
                                } else {
                                    customMessage
                                }

                                NotificationHelper(context).showSaudadeNotification(
                                    senderName,
                                    notificationText
                                )
                                call.respond(mapOf("result" to "ok"))
                            }

                            post("/status_update") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                val status = call.receive<UserStatus>()
                                val remoteHost = call.request.origin.remoteHost
                                
                                com.example.lovyn.util.Logger.loc(context, "Status recebido do parceiro (${remoteHost}): Bat:${status.batteryLevel}% Pos:${status.latitude},${status.longitude}")

                                // Log de status
                                db.statusLogDao().insertLog(
                                    StatusLogEntity(
                                        userId = "partner",
                                        batteryLevel = status.batteryLevel,
                                        latitude = status.latitude,
                                        longitude = status.longitude,
                                        timestamp = status.lastUpdated,
                                        mood = status.mood,
                                        onlineStatus = status.onlineStatus,
                                        arrivalTime = status.locationArrivalTime
                                    )
                                )

                                // Atualiza configurações globais do parceiro (push-based sync)
                                if (settings != null) {
                                    var partnerPhotoPath = settings.partnerProfilePhotoPath
                                    if (status.profilePhotoBase64 != null) {
                                        try {
                                            val bytes = Base64.decode(status.profilePhotoBase64, Base64.DEFAULT)
                                            val file = File(context.filesDir, "partner_profile.jpg")
                                            file.writeBytes(bytes)
                                            partnerPhotoPath = file.absolutePath
                                        } catch (e: Exception) {
                                            e.printStackTrace()
                                        }
                                    }

                                    db.settingsDao().updateSettings(settings.copy(
                                        partnerName = if (status.deviceName.isNotBlank()) status.deviceName else settings.partnerName,
                                        partnerMood = status.mood,
                                        partnerPhrase = status.phrase,
                                        partnerProfilePhotoPath = partnerPhotoPath,
                                        partnerBlueskyHandle = if (status.blueskyHandle.isNotBlank()) status.blueskyHandle else settings.partnerBlueskyHandle,
                                        partnerUuid = if (status.userUuid.isNotBlank()) status.userUuid else settings.partnerUuid,
                                        lastPartnerSeen = System.currentTimeMillis()
                                    ))
                                    
                                    widgetUpdater?.updateAllWidgets()
                                }

                                call.respond(mapOf("result" to "ok"))
                            }

                            post("/message") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                var msg: Message? = null
                                var savedPath: String? = null

                                if (call.request.contentType().match(ContentType.MultiPart.FormData)) {
                                    val multipart = call.receiveMultipart()
                                    multipart.forEachPart { part ->
                                        when (part) {
                                            is PartData.FormItem -> {
                                                if (part.name == "message") {
                                                    msg = Json.decodeFromString<Message>(part.value)
                                                }
                                            }
                                            is PartData.FileItem -> {
                                                val fileName = part.originalFileName?.let { File(it).name } ?: "received_${System.currentTimeMillis()}.bin"
                                                val file = File(context.filesDir, fileName)
                                                part.streamProvider().use { input ->
                                                    file.outputStream().use { output ->
                                                        input.copyTo(output)
                                                    }
                                                }
                                                savedPath = file.absolutePath
                                            }
                                            else -> part.dispose()
                                        }
                                    }
                                } else {
                                    msg = call.receive<Message>()
                                    // Fallback para Base64 se ainda vier assim (compatibilidade)
                                    if (msg?.mediaUrl != null && msg!!.mediaUrl!!.length > 1000) {
                                        try {
                                            val mediaBytes = Base64.decode(msg!!.mediaUrl, Base64.DEFAULT)
                                            val ext = when(msg!!.type) {
                                                com.example.lovyn.data.model.MessageType.IMAGE -> "jpg"
                                                com.example.lovyn.data.model.MessageType.AUDIO -> "mp3"
                                                com.example.lovyn.data.model.MessageType.VIDEO -> "mp4"
                                                else -> "bin"
                                            }
                                            val fileName = "received_legacy_${System.currentTimeMillis()}.$ext"
                                            val file = File(context.filesDir, fileName)
                                            file.writeBytes(mediaBytes)
                                            savedPath = file.absolutePath
                                        } catch (e: Exception) { e.printStackTrace() }
                                    }
                                }

                                if (msg != null) {
                                    // T022: Deduplication and Conflict Resolution (Last Writer Wins)
                                    val existingMsg = db.messageDao().getMessageById(msg!!.id)
                                    if (existingMsg != null) {
                                        // If it's an edit or reaction change, only update if the incoming one is newer
                                        val incomingEditTime = msg!!.editTimestamp ?: msg!!.timestamp
                                        val existingEditTime = existingMsg.editTimestamp ?: existingMsg.timestamp
                                        
                                        if (incomingEditTime > existingEditTime) {
                                            db.messageDao().insertMessage(
                                                existingMsg.copy(
                                                    text = msg!!.text,
                                                    editTimestamp = msg!!.editTimestamp,
                                                    isEdited = msg!!.isEdited,
                                                    isDeleted = msg!!.isDeleted,
                                                    reaction = msg!!.reaction,
                                                    lastUpdated = System.currentTimeMillis()
                                                )
                                            )
                                            call.respond(mapOf("result" to "updated"))
                                        } else {
                                            call.respond(mapOf("result" to "stale"))
                                        }
                                        return@post
                                    }

                                    val receivedChecksum = msg!!.checksum?.let { remoteChecksum ->
                                        try {
                                            val digest = java.security.MessageDigest.getInstance("SHA-256")
                                            
                                            // ALWAYS update with text first for consistency
                                            if (msg!!.text.isNotBlank()) {
                                                digest.update(msg!!.text.toByteArray(Charsets.UTF_8))
                                            }

                                            // THEN update with media bytes
                                            if (savedPath != null) {
                                                val file = File(savedPath!!)
                                                if (file.exists()) {
                                                    digest.update(file.readBytes())
                                                }
                                            }
                                            
                                            val localHash = digest.digest().joinToString("") { "%02x".format(it) }
                                            localHash == remoteChecksum
                                        } catch (e: Exception) {
                                            false
                                        }
                                    } ?: false

                                    val integrityVerified = msg!!.checksum == null || receivedChecksum

                                    db.messageDao().insertMessage(
                                        MessageEntity(
                                            id = msg!!.id,
                                            senderId = msg!!.senderId,
                                            text = msg!!.text,
                                            timestamp = msg!!.timestamp,
                                            editTimestamp = msg!!.editTimestamp,
                                            type = msg!!.type.name,
                                            isSynced = true,
                                            status = "DELIVERED",
                                            checksum = msg!!.checksum,
                                            integrityVerified = integrityVerified,
                                            replyToId = msg!!.replyToId,
                                            replyToText = msg!!.replyToText,
                                            mediaPath = savedPath ?: msg!!.mediaUrl,
                                            fileName = msg!!.fileName,
                                            fileSize = msg!!.fileSize,
                                            expiresAt = msg!!.expiresAt,
                                            isEdited = msg!!.isEdited,
                                            isDeleted = msg!!.isDeleted,
                                            reaction = msg!!.reaction,
                                            audioDurationMs = msg!!.audioDurationMs,
                                            audioWaveform = msg!!.audioWaveform
                                        )
                                    )
                                    
                                    NotificationHelper(context).showChatNotification(
                                        msg!!.senderId,
                                        if (msg!!.text.isNotBlank()) msg!!.text else "Arquivo recebido"
                                    )

                                    // Send delivery ack back to sender
                                    try {
                                        val finalPartnerAddress = settings?.partnerAddress ?: ""

                                        if (finalPartnerAddress.isNotBlank()) {
                                            val ackStatus = if (integrityVerified) "DELIVERED" else "FAILED"
                                            val ack = DeliveryAck(
                                                messageId = msg!!.id,
                                                status = ackStatus,
                                                checksumReceived = msg!!.checksum,
                                                timestamp = System.currentTimeMillis()
                                            )
                                            val token = call.request.headers["X-Pairing-Token"]
                                            CoroutineScope(Dispatchers.IO).launch {
                                                try {
                                                    val client = com.example.lovyn.network.HttpClientProvider.getClient(context)
                                                    client.post("https://$finalPartnerAddress:8443/message_ack") {
                                                        header("X-Pairing-Token", token ?: "")
                                                        contentType(ContentType.Application.Json)
                                                        setBody(ack)
                                                    }
                                                } catch (e: Exception) {
                                                    e.printStackTrace()
                                                }
                                            }
                                        }
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }
                                }
                                call.respond(mapOf("result" to "ok"))
                            }

                            post("/mural_post") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                // Deprecated: mural_post handled as feed_post
                                call.respond(mapOf("result" to "deprecated"))
                            }

                            post("/feed_post") {
                                try {
                                    val db = DatabaseProvider.getDatabase(context)
                                    val settings = db.settingsDao().getSettingsSync()
                                    if (!validateToken(call, settings, context)) {
                                        call.respond(HttpStatusCode.Unauthorized)
                                        return@post
                                    }

                                    var uuid = java.util.UUID.randomUUID().toString()
                                    var author = "Parceiro"
                                    var authorUuid = ""
                                    var authorPhotoBase64 = ""
                                    var content = ""
                                    var timestamp = System.currentTimeMillis()
                                    var mediaType: String? = null
                                    var mediaUrl: String? = null
                                    var linkTitle: String? = null
                                    var linkDescription: String? = null
                                    var linkImage: String? = null
                                    var parentPostUuid: String? = null
                                    var savedPath: String? = null
                                    var mediaWidth = 0
                                    var mediaHeight = 0

                                    if (call.request.contentType().match(ContentType.MultiPart.FormData)) {
                                        val multipart = call.receiveMultipart()
                                        multipart.forEachPart { part ->
                                            when (part) {
                                                is PartData.FormItem -> {
                                                    when (part.name) {
                                                        "uuid" -> uuid = part.value
                                                        "authorName" -> author = part.value
                                                        "authorUuid" -> authorUuid = part.value
                                                        "authorPhotoBase64" -> authorPhotoBase64 = part.value
                                                        "content" -> content = part.value
                                                        "timestamp" -> timestamp = part.value.toLongOrNull() ?: timestamp
                                                        "mediaType" -> mediaType = part.value.takeIf { it.isNotBlank() }
                                                        "mediaUrl" -> mediaUrl = part.value // Legacy fallback within multipart
                                                        "linkTitle" -> linkTitle = part.value
                                                        "linkDescription" -> linkDescription = part.value
                                                        "linkImage" -> linkImage = part.value
                                                        "parentPostId" -> parentPostUuid = part.value.takeIf { it.isNotBlank() }
                                                        "parentPostUuid" -> parentPostUuid = part.value.takeIf { it.isNotBlank() }
                                                        "mediaWidth" -> mediaWidth = part.value.toIntOrNull() ?: 0
                                                        "mediaHeight" -> mediaHeight = part.value.toIntOrNull() ?: 0
                                                    }
                                                }
                                                is PartData.FileItem -> {
                                                    val fileName = part.originalFileName?.let { File(it).name } ?: "received_feed_${System.currentTimeMillis()}.jpg"
                                                    val file = File(context.filesDir, fileName)
                                                    part.streamProvider().use { input ->
                                                        file.outputStream().use { output -> input.copyTo(output) }
                                                    }
                                                    savedPath = file.absolutePath
                                                }
                                                else -> part.dispose()
                                            }
                                        }
                                        mediaUrl = savedPath ?: mediaUrl
                                    } else {
                                        val data = call.receive<Map<String, String>>()
                                        uuid = data["uuid"] ?: uuid
                                        author = data["authorName"] ?: author
                                        authorUuid = data["authorUuid"] ?: ""
                                        authorPhotoBase64 = data["authorPhotoBase64"] ?: ""
                                        content = data["content"] ?: ""
                                        timestamp = data["timestamp"]?.toLongOrNull() ?: timestamp
                                        mediaType = data["mediaType"].takeIf { it?.isNotBlank() == true }
                                        mediaUrl = data["mediaUrl"]
                                        linkTitle = data["linkTitle"]
                                        linkDescription = data["linkDescription"]
                                        linkImage = data["linkImage"]
                                        parentPostUuid = data["parentPostUuid"] ?: data["parentPostId"].takeIf { it?.isNotBlank() == true }
                                        mediaWidth = data["mediaWidth"]?.toIntOrNull() ?: 0
                                        mediaHeight = data["mediaHeight"]?.toIntOrNull() ?: 0
                                    }
                                    
                                    com.example.lovyn.util.Logger.feed(context, "Recebimento", "Recebendo post: $uuid de $author")
                                    
                                    var authorPhotoPath: String? = null
                                    if (authorPhotoBase64.isNotEmpty()) {
                                        try {
                                            val bytes = Base64.decode(authorPhotoBase64, Base64.DEFAULT)
                                            val file = File(context.filesDir, "author_${author.hashCode()}.jpg")
                                            file.writeBytes(bytes)
                                            authorPhotoPath = file.absolutePath
                                        } catch (e: Exception) {
                                            e.printStackTrace()
                                        }
                                    }

                                    // Process Media if base64 and not a simple URL/path
                                    if (mediaType != null && mediaType != "LINK" && mediaUrl != null && !mediaUrl.startsWith("/")) {
                                        try {
                                            val bytes = Base64.decode(mediaUrl, Base64.DEFAULT)
                                            val ext = when(mediaType) {
                                                "IMAGE" -> "jpg"
                                                "AUDIO" -> "mp3"
                                                "VIDEO" -> "mp4"
                                                else -> "bin"
                                            }
                                            val fileName = "received_feed_legacy_${System.currentTimeMillis()}.$ext"
                                            val file = File(context.filesDir, fileName)
                                            file.writeBytes(bytes)
                                            mediaUrl = file.absolutePath
                                        } catch (e: Exception) {
                                            com.example.lovyn.util.Logger.feed(context, "Recebimento", "Erro ao salvar mídia legada do post: ${e.message}")
                                        }
                                    }

                                    // Resolve parent post ID from UUID if needed
                                    val parentId = parentPostUuid?.let { db.feedPostDao().getPostByUuid(it)?.id }

                                    val existing = db.feedPostDao().getPostByUuid(uuid)
                                    if (existing == null) {
                                        db.feedPostDao().insertPost(
                                            FeedPostEntity(
                                                uuid = uuid,
                                                authorName = author,
                                                authorUuid = authorUuid,
                                                authorPhotoPath = authorPhotoPath,
                                                content = content,
                                                timestamp = timestamp,
                                                isSynced = true,
                                                mediaType = mediaType,
                                                mediaUrl = mediaUrl,
                                                linkTitle = linkTitle,
                                                linkDescription = linkDescription,
                                                linkImage = linkImage,
                                                parentPostId = parentId,
                                                parentPostUuid = parentPostUuid,
                                                mediaWidth = mediaWidth,
                                                mediaHeight = mediaHeight
                                            )
                                        )
                                        if (parentId != null) {
                                            db.feedPostDao().updateReplyCount(parentId)
                                        }
                                    }
                                    
                                    NotificationHelper(context).showFeedNotification(
                                        author,
                                        content,
                                        uuid
                                    )
                                    call.respond(mapOf("result" to "ok"))
                                } catch (e: Exception) {
                                    com.example.lovyn.util.Logger.feed(context, "Erro Crítico", "Falha ao processar /feed_post: ${e.message}")
                                    call.respond(HttpStatusCode.InternalServerError, mapOf("error" to e.message))
                                }
                            }

                            post("/feed_post_edit") {
                                try {
                                    val db = DatabaseProvider.getDatabase(context)
                                    val settings = db.settingsDao().getSettingsSync()
                                    if (!validateToken(call, settings, context)) {
                                        call.respond(HttpStatusCode.Unauthorized)
                                        return@post
                                    }
                                    val data = call.receive<Map<String, String>>()
                                    val uuid = data["uuid"]
                                    val newContent = data["content"] ?: ""
                                    
                                    if (uuid != null) {
                                        val original = db.feedPostDao().getPostByUuid(uuid)
                                        if (original != null) {
                                            db.feedPostDao().updatePost(original.copy(
                                                content = newContent,
                                                isEdited = true
                                            ))
                                        }
                                    }
                                    call.respond(mapOf("result" to "ok"))
                                } catch (e: Exception) {
                                    call.respond(HttpStatusCode.InternalServerError, mapOf("error" to e.message))
                                }
                            }

                            post("/feed_post_delete") {
                                try {
                                    val db = DatabaseProvider.getDatabase(context)
                                    val settings = db.settingsDao().getSettingsSync()
                                    if (!validateToken(call, settings, context)) {
                                        call.respond(HttpStatusCode.Unauthorized)
                                        return@post
                                    }
                                    val data = call.receive<Map<String, String>>()
                                    val uuid = data["uuid"]
                                    
                                    if (uuid != null) {
                                        val original = db.feedPostDao().getPostByUuid(uuid)
                                        if (original != null) {
                                            // Delete physical file if exists
                                            original.mediaUrl?.let { url ->
                                                try {
                                                    val file = File(url)
                                                    if (file.exists()) {
                                                        file.delete()
                                                    }
                                                } catch (e: Exception) {
                                                    e.printStackTrace()
                                                }
                                            }
                                            db.feedPostDao().deletePost(original.id)
                                        }
                                    }
                                    call.respond(mapOf("result" to "ok"))
                                } catch (e: Exception) {
                                    call.respond(HttpStatusCode.InternalServerError, mapOf("error" to e.message))
                                }
                            }

                            post("/feed_post_reaction") {
                                try {
                                    val db = DatabaseProvider.getDatabase(context)
                                    val settings = db.settingsDao().getSettingsSync()
                                    if (!validateToken(call, settings, context)) {
                                        call.respond(HttpStatusCode.Unauthorized)
                                        return@post
                                    }
                                    val data = call.receive<Map<String, String>>()
                                    val uuid = data["uuid"]
                                    val reaction = data["reaction"]?.takeIf { it.isNotBlank() }
                                    val isHearted = data["isHearted"]?.toBoolean() ?: (reaction == "HEART")
                                    
                                    if (uuid != null) {
                                        db.feedPostDao().updatePartnerHeartByUuid(uuid, isHearted)
                                        db.feedPostDao().updatePartnerReactionByUuid(uuid, reaction)
                                    }
                                    call.respond(mapOf("result" to "ok"))
                                } catch (e: Exception) {
                                    call.respond(HttpStatusCode.InternalServerError, mapOf("error" to e.message))
                                }
                            }

                            post("/message_edit") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                val data = call.receive<Map<String, String>>()
                                val messageId = data["messageId"]
                                val newText = data["text"] ?: ""
                                
                                if (messageId != null && newText.isNotBlank()) {
                                    val original = db.messageDao().getMessageById(messageId)
                                    if (original != null) {
                                        db.messageDao().insertMessage(original.copy(
                                            text = newText, 
                                            isEdited = true, 
                                            editTimestamp = System.currentTimeMillis()
                                        ))
                                    }
                                }
                                call.respond(mapOf("result" to "ok"))
                            }

                            post("/message_reaction") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                val data = call.receive<Map<String, String>>()
                                val messageId = data["messageId"]
                                val reaction = data["reaction"]?.takeIf { it.isNotBlank() }
                                
                                if (messageId != null) {
                                    db.messageDao().updateReaction(messageId, reaction)
                                }
                                call.respond(mapOf("result" to "ok"))
                            }

                            post("/message_delete") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                val data = call.receive<Map<String, String>>()
                                val messageId = data["messageId"]
                                
                                if (messageId != null) {
                                    val original = db.messageDao().getMessageById(messageId)
                                    if (original != null) {
                                        // Delete physical file if exists
                                        original.mediaPath?.let { path ->
                                            try {
                                                val file = File(path)
                                                if (file.exists()) {
                                                    file.delete()
                                                }
                                            } catch (e: Exception) {
                                                e.printStackTrace()
                                            }
                                        }
                                    }
                                    db.messageDao().markAsDeleted(messageId)
                                }
                                call.respond(mapOf("result" to "ok"))
                            }

                            post("/read_receipt") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                val receipt = call.receive<ReadReceipt>()
                                db.messageDao().markAsRead(receipt.messageId, receipt.readAt)
                                call.respond(mapOf("result" to "ok"))
                            }

                            post("/message_ack") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                val ack = call.receive<DeliveryAck>()
                                if (ack.status == "DELIVERED") {
                                    db.messageDao().markAsDelivered(ack.messageId, ack.timestamp)
                                } else if (ack.status == "FAILED") {
                                    db.messageDao().markAsFailed(ack.messageId)
                                }
                                call.respond(mapOf("result" to "ok"))
                            }

                            // US2: Chunked Media Upload Endpoints
                            post("/media/init") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                val initReq = call.receive<Map<String, String>>()
                                val messageId = initReq["messageId"] ?: return@post call.respond(HttpStatusCode.BadRequest)
                                val totalSize = initReq["totalSize"]?.toLongOrNull() ?: 0L
                                val checksum = initReq["checksum"] ?: ""

                                val fileId = UUID.randomUUID().toString()
                                val tempFile = File(context.cacheDir, "upload_$fileId")
                                tempFile.createNewFile()

                                db.transferSessionDao().insert(
                                    TransferSessionEntity(
                                        id = fileId,
                                        messageId = messageId,
                                        fileId = fileId,
                                        totalSize = totalSize,
                                        checksum = checksum,
                                        chunkChecksums = "[]",
                                        state = "IN_PROGRESS"
                                    )
                                )
                                call.respond(mapOf("fileId" to fileId))
                            }

                            post("/media/chunk/{fileId}") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                val fileId = call.parameters["fileId"] ?: return@post call.respond(HttpStatusCode.BadRequest)
                                val session = db.transferSessionDao().getById(fileId)
                                if (session == null) return@post call.respond(HttpStatusCode.NotFound)

                                val bytes = call.receive<ByteArray>()
                                val tempFile = File(context.cacheDir, "upload_$fileId")
                                tempFile.appendBytes(bytes)

                                val newSize = session.bytesTransferred + bytes.size
                                val newChunkIndex = session.lastVerifiedChunk + 1
                                db.transferSessionDao().updateProgress(fileId, newSize, newChunkIndex)
                                
                                call.respond(mapOf("bytesReceived" to newSize))
                            }

                            post("/media/complete/{fileId}") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                val fileId = call.parameters["fileId"] ?: return@post call.respond(HttpStatusCode.BadRequest)
                                val session = db.transferSessionDao().getById(fileId)
                                if (session == null) return@post call.respond(HttpStatusCode.NotFound)

                                val tempFile = File(context.cacheDir, "upload_$fileId")
                                val finalFile = File(context.filesDir, "received_$fileId")
                                tempFile.renameTo(finalFile)
                                
                                db.transferSessionDao().update(session.copy(state = "COMPLETED", updatedAt = System.currentTimeMillis()))
                                call.respond(mapOf("result" to "ok", "path" to finalFile.absolutePath))
                            }

                            post("/queue/batch") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                val messages = call.receive<List<Message>>()
                                val results = messages.map { msg ->
                                    val existing = db.messageDao().getMessageById(msg.id)
                                    if (existing == null) {
                                        db.messageDao().insertMessage(
                                            MessageEntity(
                                                id = msg.id,
                                                senderId = msg.senderId,
                                                text = msg.text,
                                                timestamp = msg.timestamp,
                                                type = msg.type.name,
                                                status = "DELIVERED",
                                                isSynced = true
                                            )
                                        )
                                        msg.id to "INSERTED"
                                    } else {
                                        msg.id to "DUPLICATE"
                                    }
                                }.toMap()
                                call.respond(results)
                            }

                            get("/queue/status") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@get
                                }
                                val depth = db.outgoingQueueDao().getQueueDepth()
                                call.respond(mapOf(
                                    "depth" to depth,
                                    "pendingCount" to depth // Approximation
                                ))
                            }

                            post("/calendar_task") {
                                try {
                                    val db = DatabaseProvider.getDatabase(context)
                                    val settings = db.settingsDao().getSettingsSync()
                                    if (!validateToken(call, settings, context)) {
                                        call.respond(HttpStatusCode.Unauthorized)
                                        return@post
                                    }
                                    val data = call.receive<Map<String, String>>()
                                    val uuid = data["uuid"] ?: java.util.UUID.randomUUID().toString()
                                    val title = data["title"] ?: ""
                                    val description = data["description"] ?: ""
                                    val creatorName = data["creatorName"] ?: "Parceiro"
                                    val creatorPhotoPath = data["creatorPhotoPath"]
                                    val timestamp = data["timestamp"]?.toLongOrNull() ?: System.currentTimeMillis()
                                    val dueDate = data["dueDate"]?.toLongOrNull() ?: System.currentTimeMillis()
                                    val isCompleted = data["isCompleted"]?.toBoolean() ?: false
                                    val completedAt = data["completedAt"]?.toLongOrNull()
                                    var mediaUrl = data["mediaUrl"]
                                    val mediaBase64 = data["mediaBase64"]
                                    val linkUrl = data["linkUrl"]

                                    if (!mediaBase64.isNullOrBlank()) {
                                        try {
                                            val bytes = Base64.decode(mediaBase64, Base64.DEFAULT)
                                            val file = File(context.filesDir, "received_cal_${System.currentTimeMillis()}.jpg")
                                            file.writeBytes(bytes)
                                            mediaUrl = file.absolutePath
                                        } catch (e: Exception) {
                                            e.printStackTrace()
                                        }
                                    }

                                    db.calendarTaskDao().insertTask(
                                        CalendarTaskEntity(
                                            uuid = uuid,
                                            title = title,
                                            description = description,
                                            creatorName = creatorName,
                                            creatorPhotoPath = creatorPhotoPath,
                                            timestamp = timestamp,
                                            dueDate = dueDate,
                                            isCompleted = isCompleted,
                                            completedAt = completedAt,
                                            isSynced = true,
                                            mediaPath = mediaUrl,
                                            linkUrl = linkUrl
                                        )
                                    )

                                    if (creatorName != settings?.myName) {
                                        NotificationHelper(context).showCalendarNotification(
                                            title,
                                            creatorName
                                        )
                                    }
                                    call.respond(mapOf("result" to "ok"))
                                } catch (e: Exception) {
                                    call.respond(HttpStatusCode.InternalServerError, mapOf("error" to e.message))
                                }
                            }

                            post("/calendar_task_delete") {
                                try {
                                    val db = DatabaseProvider.getDatabase(context)
                                    val settings = db.settingsDao().getSettingsSync()
                                    if (!validateToken(call, settings, context)) {
                                        call.respond(HttpStatusCode.Unauthorized)
                                        return@post
                                    }
                                    val data = call.receive<Map<String, String>>()
                                    val uuid = data["uuid"] ?: ""
                                    if (uuid.isNotBlank()) {
                                        db.calendarTaskDao().deleteTask(uuid)
                                    }
                                    call.respond(mapOf("result" to "ok"))
                                } catch (e: Exception) {
                                    call.respond(HttpStatusCode.InternalServerError, mapOf("error" to e.message))
                                }
                            }

                            post("/calendar_task_check") {
                                try {
                                    val db = DatabaseProvider.getDatabase(context)
                                    val settings = db.settingsDao().getSettingsSync()
                                    if (!validateToken(call, settings, context)) {
                                        call.respond(HttpStatusCode.Unauthorized)
                                        return@post
                                    }
                                    val data = call.receive<Map<String, String>>()
                                    val uuid = data["uuid"] ?: ""
                                    val isCompleted = data["isCompleted"]?.toBoolean() ?: false
                                    val completedAt = data["completedAt"]?.toLongOrNull()
                                    
                                    if (uuid.isNotBlank()) {
                                        val task = db.calendarTaskDao().getTaskByUuid(uuid)
                                        db.calendarTaskDao().updateTaskStatus(uuid, isCompleted, completedAt, true)

                                        if (isCompleted && task != null) {
                                            NotificationHelper(context).showCalendarNotification(
                                                "Tarefa concluída: ${task.title}",
                                                "Parceiro"
                                            )
                                        }
                                    }
                                    call.respond(mapOf("result" to "ok"))
                                } catch (e: Exception) {
                                    call.respond(HttpStatusCode.InternalServerError, mapOf("error" to e.message))
                                }
                            }

                            post("/chat_settings") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                
                                val data = call.receive<Map<String, String>>()
                                val chatId = data["chatId"] ?: "default_chat_id"
                                val bubbleColor = data["bubbleColor"]?.toIntOrNull()
                                val partnerBubbleColor = data["partnerBubbleColor"]?.toIntOrNull()
                                val wallpaperBytesBase64 = data["wallpaperBytes"]
                                
                                val current = db.chatSettingsDao().getChatSettingsSync(chatId)
                                
                                var finalWallpaperPath = current?.wallpaperPath
                                if (!wallpaperBytesBase64.isNullOrBlank()) {
                                    try {
                                        val bytes = Base64.decode(wallpaperBytesBase64, Base64.DEFAULT)
                                        val file = File(context.filesDir, "wallpaper_${System.currentTimeMillis()}.jpg")
                                        file.writeBytes(bytes)
                                        finalWallpaperPath = file.absolutePath
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }
                                }
                                
                                val finalSettings = ChatSettings(
                                    chatId = chatId,
                                    bubbleColor = bubbleColor ?: current?.bubbleColor ?: 0xFF90A4AE.toInt(),
                                    partnerBubbleColor = partnerBubbleColor ?: current?.partnerBubbleColor ?: 0xFF78909C.toInt(),
                                    wallpaperPath = finalWallpaperPath,
                                    lastUpdated = System.currentTimeMillis()
                                )
                                
                                db.chatSettingsDao().updateChatSettings(finalSettings)
                                call.respond(mapOf("result" to "ok"))
                            }

                            // Call Signaling Endpoints
                            post("/call/offer") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                val offer = call.receive<CallOffer>()
                                onCallOfferReceived?.invoke(offer)
                                call.respond(mapOf("result" to "ok"))
                            }

                            post("/call/answer") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                val answer = call.receive<CallAnswer>()
                                onCallAnswerReceived?.invoke(answer)
                                call.respond(mapOf("result" to "ok"))
                            }

                            post("/call/ice_candidate") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                val candidate = call.receive<IceCandidateMessage>()
                                onIceCandidateReceived?.invoke(candidate)
                                call.respond(mapOf("result" to "ok"))
                            }

                            post("/call/hangup") {
                                val db = DatabaseProvider.getDatabase(context)
                                val settings = db.settingsDao().getSettingsSync()
                                if (!validateToken(call, settings, context)) {
                                    call.respond(HttpStatusCode.Unauthorized)
                                    return@post
                                }
                                val hangup = call.receive<CallHangup>()
                                onCallHangupReceived?.invoke(hangup)
                                call.respond(mapOf("result" to "ok"))
                            }
                        }
                    }
                }
                
                val engine = embeddedServer(Netty, environment)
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
