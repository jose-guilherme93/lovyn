package com.example.lovyn.ui.screens

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.ktor.client.*
import io.ktor.client.call.body
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.http.*
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import android.util.Base64
import java.io.File
import android.media.MediaRecorder
import android.media.MediaPlayer
import com.example.lovyn.util.DateUtils
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import com.example.lovyn.data.repository.SettingsRepository
import com.example.lovyn.network.ConnectionMonitor
import com.example.lovyn.network.ConnectionQuality
import com.example.lovyn.data.model.AudioRecorderState
import com.example.lovyn.data.model.MessageStatus
import com.example.lovyn.data.model.StorageBreakdown
import com.example.lovyn.util.MediaOptimizer
import com.example.lovyn.util.StorageManager

data class DateGroup(
    val label: String,
    val messages: List<Message>
)

enum class AttachmentOption {
    CAMERA, GALLERY, GIF, DOCUMENT, AUDIO
}

enum class TimerDuration(val label: String, val millis: Long) {
    HOURS_24("24 horas", 24 * 3600 * 1000L),
    DAYS_7("7 dias", 7 * 24 * 3600 * 1000L),
    DAYS_90("90 dias", 90 * 24 * 3600 * 1000L)
}

@OptIn(kotlinx.coroutines.FlowPreview::class)
class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val chatRepository = RepositoryProvider.getChatRepository(application)
    private val settingsRepository = RepositoryProvider.getSettingsRepository(application)
    private val connectionMonitor = ConnectionMonitor.getInstance(application)

    val connectionQuality: StateFlow<ConnectionQuality> = connectionMonitor.connectionQuality

    private val _pendingCount = MutableStateFlow(0)
    val pendingCount: StateFlow<Int> = _pendingCount

    private val _hasFailedMessages = MutableStateFlow(false)
    val hasFailedMessages: StateFlow<Boolean> = _hasFailedMessages
    
    private val _limit = MutableStateFlow(50)
    private val _offset = MutableStateFlow(0)
    private val _hasMore = MutableStateFlow(true)
    private val _isLoadingMore = MutableStateFlow(false)
    
    // Messages flow - reactive to database changes
    val messages: StateFlow<List<Message>> = _limit
        .flatMapLatest { currentLimit ->
            chatRepository.getLatestMessages("couple_id", currentLimit)
        }
        .debounce(50)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
    
    val hasMore: StateFlow<Boolean> = _hasMore
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore

    val dateGroupedMessages: StateFlow<List<DateGroup>> = messages
        .map { msgs ->
            msgs.groupBy {
                Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
            }.map { (date, groupMsgs) ->
                DateGroup(
                    label = DateUtils.dateGroupLabel(groupMsgs.first().timestamp),
                    messages = groupMsgs
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Audio Playback State
    private var mediaPlayer: MediaPlayer? = null
    val currentlyPlayingUrl = MutableStateFlow<String?>(null)
    val playbackProgress = MutableStateFlow(0f)
    val playbackDuration = MutableStateFlow(0)
    val playbackPosition = MutableStateFlow(0)
    val isPlaying = MutableStateFlow(false)

    val partnerName = settingsRepository.getGlobalSettings()
        .map { it.partnerName }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsRepository.getGlobalSettings().value.partnerName)

    val partnerUuid = settingsRepository.getGlobalSettings()
        .map { it.partnerUuid }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsRepository.getGlobalSettings().value.partnerUuid)

    val partnerPhotoPath = settingsRepository.getGlobalSettings()
        .map { it.partnerProfilePhotoPath }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsRepository.getGlobalSettings().value.partnerProfilePhotoPath)

    val myName = settingsRepository.getGlobalSettings()
        .map { it.myName }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsRepository.getGlobalSettings().value.myName)

    // Selection Mode
    private val _selectedMessageIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedMessageIds: StateFlow<Set<String>> = _selectedMessageIds

    private val _isSelectAllMode = MutableStateFlow(false)
    val isSelectAllMode: StateFlow<Boolean> = _isSelectAllMode

    private val _showDeleteConfirmation = MutableStateFlow(false)
    val showDeleteConfirmation: StateFlow<Boolean> = _showDeleteConfirmation

    private val _selectedTimerDuration = MutableStateFlow<TimerDuration?>(null)
    val selectedTimerDuration: StateFlow<TimerDuration?> = _selectedTimerDuration

    private var lastReadReceiptTime = 0L

    init {
        viewModelScope.launch {
            messages.collect { msgs ->
                if (_isSelectAllMode.value) {
                    _selectedMessageIds.value = msgs.map { it.id }.toSet()
                }
            }
        }
        viewModelScope.launch {
            chatRepository.getHasFailedMessages().collect {
                _hasFailedMessages.value = it
            }
        }
        viewModelScope.launch {
            chatRepository.getPendingCount().collect {
                _pendingCount.value = it
            }
        }
    }

    fun retryAllFailed() {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val dao = RepositoryProvider.getMessageDao(ctx)
            val failed = dao.getFailedMessages()
            val enqueuer = com.example.lovyn.worker.WorkerEnqueuerImpl(ctx)
            for (entity in failed) {
                dao.updateMessageStatus(entity.id, "PENDING")
                enqueuer.enqueueMessageSend(
                    com.example.lovyn.data.model.Message(id = entity.id)
                )
            }
        }
    }

    fun sendReadReceipt(messageId: String) {
        val settings = settingsRepository.getGlobalSettings().value
        if (!settings.readReceiptsEnabled) return
        viewModelScope.launch {
            val messageDao = RepositoryProvider.getMessageDao(getApplication())
            val msg = messageDao.getMessageById(messageId)
            if (msg == null || msg.status == "READ" || msg.senderId == myName.value) return@launch
            
            val now = System.currentTimeMillis()
            if (now - lastReadReceiptTime < 1000) return@launch
            lastReadReceiptTime = now

            messageDao.markAsRead(messageId, now)
            val address = settings.partnerAddress.takeIf { it.isNotBlank() } ?: return@launch
            val token = settings.pairingToken ?: return@launch
            try {
                val client = com.example.lovyn.network.HttpClientProvider.getClient(getApplication())
                client.post("https://$address:8443/read_receipt") {
                    header("X-Pairing-Token", token)
                    contentType(io.ktor.http.ContentType.Application.Json)
                    setBody(com.example.lovyn.data.model.ReadReceipt(messageId = messageId, readAt = now))
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun toggleAudio(url: String) {
        if (currentlyPlayingUrl.value == url) {
            if (this@ChatViewModel.isPlaying.value) {
                mediaPlayer?.pause()
                this@ChatViewModel.isPlaying.value = false
            } else {
                mediaPlayer?.start()
                this@ChatViewModel.isPlaying.value = true
                startProgressUpdate()
            }
        } else {
            playAudio(url)
        }
    }

    fun seekTo(url: String, progress: Float) {
        if (currentlyPlayingUrl.value == url) {
            mediaPlayer?.let {
                val newPosition = (progress * it.duration).toInt()
                it.seekTo(newPosition)
                playbackPosition.value = newPosition
                playbackProgress.value = progress
            }
        }
    }

    private fun playAudio(url: String) {
        stopAudio()
        currentlyPlayingUrl.value = url
        try {
            mediaPlayer = MediaPlayer().apply {
                if (url.startsWith("/") || url.startsWith("file:")) {
                    setDataSource(url)
                } else {
                    val bytes = Base64.decode(url, Base64.DEFAULT)
                    val tempFile = File.createTempFile("temp_audio", ".mp3", getApplication<Application>().cacheDir)
                    tempFile.writeBytes(bytes)
                    setDataSource(tempFile.absolutePath)
                }
                prepare()
                playbackDuration.value = duration
                start()
                this@ChatViewModel.isPlaying.value = true
                setOnCompletionListener {
                    stopAudio()
                }
            }
            startProgressUpdate()
        } catch (e: Exception) {
            e.printStackTrace()
            stopAudio()
        }
    }

    private fun stopAudio() {
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
        currentlyPlayingUrl.value = null
        this@ChatViewModel.isPlaying.value = false
        playbackProgress.value = 0f
        playbackPosition.value = 0
    }

    private fun startProgressUpdate() {
        viewModelScope.launch {
            while (this@ChatViewModel.isPlaying.value) {
                mediaPlayer?.let {
                    playbackPosition.value = it.currentPosition
                    playbackProgress.value = it.currentPosition.toFloat() / it.duration
                }
                delay(100)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopAudio()
        try {
            mediaRecorder?.stop()
            mediaRecorder?.reset()
            mediaRecorder?.release()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        mediaRecorder = null
    }

    val isPartnerOnline = MutableStateFlow(false)
    val isPartnerInChat = MutableStateFlow(false)
    val isSearchActive = MutableStateFlow(false)
    val searchQuery = MutableStateFlow("")
    val searchResults: StateFlow<List<com.example.lovyn.data.model.MessageSearchResult>> =
        searchQuery
            .flatMapLatest { query ->
                if (query.isBlank()) {
                    kotlinx.coroutines.flow.flowOf(emptyList())
                } else {
                    chatRepository.searchMessages(query)
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(3000), emptyList())
    val highlightedMessageId = MutableStateFlow<String?>(null)
    val searchResultCount = MutableStateFlow(0)

    val isPartnerTyping = MutableStateFlow(false)
    val isPartnerRecordingAudio = MutableStateFlow(false)
    val isPartnerRecordingVideo = MutableStateFlow(false)

    val storageBreakdown = chatRepository.getStorageBreakdown()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StorageBreakdown())
    val isStorageLow = MutableStateFlow(false)
    val lastSeen = MutableStateFlow(0L)
    val replyingTo = MutableStateFlow<Message?>(null)

    val audioRecorderState = MutableStateFlow(AudioRecorderState.IDLE)
    private var mediaRecorder: MediaRecorder? = null
    private var audioFile: File? = null
    val isRecording = MutableStateFlow(false)
    val isRecordingLocked = MutableStateFlow(false)
    val isRecordingVideoNote = MutableStateFlow(false)
    val isRecordingVideoNoteLocked = MutableStateFlow(false)
    val recordingDuration = MutableStateFlow(0L)
    private var recordingStartTime: Long = 0L

    fun editMessage(messageId: String, newText: String) {
        if (newText.isBlank()) return
        viewModelScope.launch {
            val messageDao = RepositoryProvider.getMessageDao(getApplication())
            val original = messageDao.getMessageById(messageId) ?: return@launch
            
            if (System.currentTimeMillis() - original.timestamp > 7200000) {
                Logger.e(getApplication(), "Chat", "Erro: Limite de 2 horas para edição expirou")
                return@launch
            }

            val updated = original.copy(
                text = newText, 
                isEdited = true, 
                editTimestamp = System.currentTimeMillis(),
                isSynced = false
            )
            messageDao.insertMessage(updated)
            
            val settings = settingsRepository.getGlobalSettings().firstOrNull()
            val ip = settings?.partnerAddress?.ifBlank { settings.partnerIp }
            if (!ip.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    try {
                        val client = com.example.lovyn.network.HttpClientProvider.getClient(getApplication())
                        client.post("https://$ip:8443/message_edit") {
                            contentType(ContentType.Application.Json)
                            setBody(mapOf(
                                "messageId" to messageId,
                                "text" to newText
                            ))
                        }
                        messageDao.markAsSynced(messageId)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            val messageDao = RepositoryProvider.getMessageDao(getApplication())
            val msg = messageDao.getMessageById(messageId)
            
            msg?.mediaPath?.let { path ->
                try {
                    val file = File(path)
                    if (file.exists()) {
                        file.delete()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            chatRepository.deleteMessage(messageId)
            
            val settings = settingsRepository.getGlobalSettings().firstOrNull()
            val ip = settings?.partnerAddress?.ifBlank { settings.partnerIp }
            if (!ip.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    try {
                        val client = com.example.lovyn.network.HttpClientProvider.getClient(getApplication())
                        client.post("https://$ip:8443/message_delete") {
                            contentType(ContentType.Application.Json)
                            setBody(mapOf("messageId" to messageId))
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    fun getMessageInfo(messageId: String): Map<String, String> {
        val msg = messages.value.find { it.id == messageId } ?: return emptyMap()
        val info = mutableMapOf<String, String>()
        
        info["Tipo"] = msg.type.name
        val sdf = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm:ss", java.util.Locale.getDefault())
        info["Enviada em"] = sdf.format(java.util.Date(msg.timestamp))
        
        if (msg.isEdited && msg.editTimestamp != null) {
            info["Editada em"] = sdf.format(java.util.Date(msg.editTimestamp))
        }

        if (msg.type == com.example.lovyn.data.model.MessageType.TEXT) {
            val bytes = msg.text.toByteArray().size
            info["Tamanho"] = "$bytes bytes"
            info["Caracteres"] = msg.text.length.toString()
        } else if (msg.mediaUrl != null) {
            try {
                val file = File(msg.mediaUrl)
                if (file.exists()) {
                    val sizeMb = file.length() / (1024.0 * 1024.0)
                    info["Peso"] = String.format("%.2f MB", sizeMb)
                    info["Caminho"] = file.name
                }
            } catch (e: Exception) {
                info["Erro"] = "Não foi possível ler metadados"
            }
        }
        
        return info
    }

    fun reactToMessage(messageId: String, emoji: String?) {
        viewModelScope.launch {
            chatRepository.updateReaction(messageId, emoji)
            
            // Sincronizar via Ktor com o parceiro
            val settings = settingsRepository.getGlobalSettings().firstOrNull()
            val ip = settings?.partnerAddress?.ifBlank { settings.partnerIp }
            if (!ip.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    try {
                        val client = com.example.lovyn.network.HttpClientProvider.getClient(getApplication())
                        client.post("https://$ip:8443/message_reaction") {
                            contentType(ContentType.Application.Json)
                            setBody(mapOf(
                                "messageId" to messageId,
                                "reaction" to (emoji ?: "")
                            ))
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    init {
        viewModelScope.launch {
            checkPartnerStatus()
        }
        viewModelScope.launch {
            while (true) {
                cleanupExpiredMessages()
                delay(60000)
            }
        }
    }

    private suspend fun cleanupExpiredMessages() {
        val now = System.currentTimeMillis()
        val dao = RepositoryProvider.getMessageDao(getApplication())
        // Apply 5-minute tolerance (don't delete messages within 5 min of calculated expiry time)
        val tolerance = 5 * 60 * 1000L
        val expired = dao.getExpiredMessages(now - tolerance)
        for (msg in expired) {
            deleteMessage(msg.id)
        }
    }

    fun loadMoreMessages() {
        if (_isLoadingMore.value || !_hasMore.value) return
        viewModelScope.launch {
            _isLoadingMore.value = true
            try {
                val currentLimit = _limit.value
                val newLimit = currentLimit + 50
                _limit.value = newLimit
                
                // Check if we reached the end of the history
                val lastBatch = chatRepository.getLatestMessages("couple_id", newLimit).first()
                _hasMore.value = lastBatch.size >= newLimit
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    fun startRecording() {
        if (isRecording.value) return
        audioRecorderState.value = AudioRecorderState.RECORDING
        recordingStartTime = System.currentTimeMillis()
        viewModelScope.launch {
            isRecording.value = true
            while (isRecording.value) {
                recordingDuration.value = System.currentTimeMillis() - recordingStartTime
                if (recordingDuration.value > 300_000) {
                    stopRecording(true)
                    break
                }
                delay(100)
            }
        }
        com.example.lovyn.sync.LovynSyncServer.isRecordingAudio = true
        val context = getApplication<Application>()
        audioFile = File(context.cacheDir, "recording_${System.currentTimeMillis()}.mp3")
        recordingStartTime = System.currentTimeMillis()
        
        try {
            mediaRecorder = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                MediaRecorder()
            }.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioEncodingBitRate(128000)
                setAudioSamplingRate(44100)
                setOutputFile(audioFile?.absolutePath)
                prepare()
                start()
            }
            isRecording.value = true
            isRecordingLocked.value = false
        } catch (e: Exception) {
            e.printStackTrace()
            isRecording.value = false
            audioRecorderState.value = AudioRecorderState.CANCELLED
            isRecordingLocked.value = false
        }
    }

    fun toggleRecordLock() {
        isRecordingLocked.value = true
    }

    fun stopRecording(shouldSend: Boolean) {
        com.example.lovyn.sync.LovynSyncServer.isRecordingAudio = false
        val duration = System.currentTimeMillis() - recordingStartTime
        
        try {
            mediaRecorder?.stop()
            mediaRecorder?.reset()
            mediaRecorder?.release()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        mediaRecorder = null
        isRecording.value = false
        recordingDuration.value = 0L
        isRecordingLocked.value = false

        if (shouldSend && duration > 1000 && audioFile != null && audioFile!!.exists() && audioFile!!.length() > 0) {
            audioRecorderState.value = AudioRecorderState.PREVIEW
            sendAudio(audioFile!!)
        } else if (audioFile != null) {
            audioFile?.delete()
            audioRecorderState.value = AudioRecorderState.CANCELLED
        } else {
            audioRecorderState.value = AudioRecorderState.CANCELLED
        }
    }

    private fun sendAudio(file: File) {
        audioRecorderState.value = AudioRecorderState.SENT
        viewModelScope.launch {
            val context = getApplication<Application>()
            val fileName = "audio_${System.currentTimeMillis()}.mp3"
            val permanentFile = File(context.filesDir, fileName)
            withContext(Dispatchers.IO) {
                file.copyTo(permanentFile)
            }

            val domainMessage = Message(
                senderId = myName.value.trim().ifBlank { "Eu" },
                text = "Áudio",
                type = com.example.lovyn.data.model.MessageType.AUDIO,
                mediaUrl = permanentFile.absolutePath
            )
            chatRepository.sendMessage("couple_id", domainMessage)
        }
    }

    fun sendVideoNote(uri: Uri) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            try {
                val thumb = withContext(Dispatchers.IO) {
                    com.example.lovyn.util.MediaUtils.generateThumbnail(context, uri)
                }

                val fileName = "vid_note_${System.currentTimeMillis()}.mp4"
                val permanentFile = File(context.filesDir, fileName)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        permanentFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                }
                
                val domainMessage = Message(
                    senderId = myName.value.trim().ifBlank { "Eu" },
                    text = "Mensagem de vídeo",
                    type = com.example.lovyn.data.model.MessageType.VIDEO_NOTE,
                    mediaUrl = permanentFile.absolutePath,
                    fileName = fileName,
                    fileSize = permanentFile.length(),
                    thumbnailBase64 = thumb
                )
                chatRepository.sendMessage("couple_id", domainMessage)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private suspend fun checkPartnerStatus() {
        val client = com.example.lovyn.network.HttpClientProvider.getClient(getApplication())
        try {
            while (true) {
                val settings = settingsRepository.getSettingsSync()
                val tokenToUse = settings?.pairingToken ?: return
                val addresses = listOfNotNull(
                    settings.partnerIp.takeIf { it.isNotBlank() },
                    settings.partnerAddress.takeIf { it.isNotBlank() }
                ).distinct()

                var online = false
                var anySuccess = false
                for (addr in addresses) {
                    try {
                        val response: io.ktor.client.statement.HttpResponse = withContext(Dispatchers.IO) {
                            client.get("https://$addr:8443/status") {
                                header("X-Pairing-Token", tokenToUse)
                                timeout {
                                    requestTimeoutMillis = 3000
                                    connectTimeoutMillis = 3000
                                }
                            }
                        }
                        if (response.status.value == 200) {
                            val body = response.body<Map<String, JsonElement>>()
                            val isAppActiveValue = body["isAppActive"]?.jsonPrimitive?.booleanOrNull ?: false
                            val inChat = body["inChat"]?.jsonPrimitive?.booleanOrNull ?: false
                            val typing = body["isTyping"]?.jsonPrimitive?.booleanOrNull ?: false
                            val recordingAudio = body["isRecordingAudio"]?.jsonPrimitive?.booleanOrNull ?: false
                            val recordingVideo = body["isRecordingVideo"]?.jsonPrimitive?.booleanOrNull ?: false
                            val lastActivity = body["lastActivity"]?.jsonPrimitive?.longOrNull ?: 0L

                            online = isAppActiveValue
                            isPartnerInChat.value = inChat
                            isPartnerTyping.value = typing
                            isPartnerRecordingAudio.value = recordingAudio
                            isPartnerRecordingVideo.value = recordingVideo

                            if (lastActivity > 0) {
                                lastSeen.value = lastActivity
                                settingsRepository.updateLastSeen(lastActivity)
                            }
                            anySuccess = true
                            break
                        }
                    } catch (e: Exception) {
                        // Logger.e(getApplication(), "Chat", "Error polling $addr: ${e.message}")
                    }
                }
                
                if (!anySuccess) {
                    // Se falhar em todos os endereços, assume offline
                    online = false
                    isPartnerInChat.value = false
                    isPartnerTyping.value = false
                    isPartnerRecordingAudio.value = false
                    isPartnerRecordingVideo.value = false
                }
                
                isPartnerOnline.value = online
                
                if (isPartnerInChat.value || isPartnerTyping.value) {
                    delay(2000) // Mais frequente se estiver interagindo
                } else {
                    delay(8000) // Poupando bateria mas mantendo atualizado
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun sendSticker(stickerUrl: String) {
        viewModelScope.launch {
            val domainMessage = Message(
                senderId = myName.value.trim().ifBlank { "Eu" },
                text = "Figurinha",
                type = com.example.lovyn.data.model.MessageType.STICKER,
                mediaUrl = stickerUrl,
                expiresAt = getAndClearExpiresAt()
            )
            chatRepository.sendMessage("couple_id", domainMessage)
        }
    }

    fun setTyping(typing: Boolean) {
        com.example.lovyn.sync.LovynSyncServer.isTyping = typing
    }

    fun setInChat(inChat: Boolean) {
        com.example.lovyn.sync.LovynSyncServer.isUserInChat = inChat
    }

    // Selection Actions
    fun toggleSelection(messageId: String) {
        val current = _selectedMessageIds.value
        if (current.contains(messageId)) {
            _selectedMessageIds.value = current - messageId
            _isSelectAllMode.value = false
        } else {
            _selectedMessageIds.value = current + messageId
        }
    }

    fun selectAll() {
        val allIds = messages.value.map { it.id }.toSet()
        _selectedMessageIds.value = allIds
        _isSelectAllMode.value = true
    }

    fun deselectAll() {
        _selectedMessageIds.value = emptySet()
        _isSelectAllMode.value = false
    }

    fun requestDeleteSelected() {
        if (_selectedMessageIds.value.size >= 2) {
            _showDeleteConfirmation.value = true
        } else if (_selectedMessageIds.value.isNotEmpty()) {
            confirmDeleteSelected()
        }
    }

    fun confirmDeleteSelected() {
        viewModelScope.launch {
            val ids = _selectedMessageIds.value.toList()
            // We use a separate list to avoid ConcurrentModificationException if we were using the set directly while deleting
            ids.forEach { deleteMessage(it) }
            deselectAll()
            _showDeleteConfirmation.value = false
        }
    }

    fun dismissDeleteConfirmation() {
        _showDeleteConfirmation.value = false
    }

    fun selectTimerDuration(duration: TimerDuration?) {
        _selectedTimerDuration.value = duration
    }

    private fun getAndClearExpiresAt(): Long? {
        val duration = _selectedTimerDuration.value ?: return null
        val expiresAt = System.currentTimeMillis() + duration.millis
        _selectedTimerDuration.value = null
        return expiresAt
    }

    fun sendMessage(text: String) {
        viewModelScope.launch {
            com.example.lovyn.sync.LovynSyncServer.lastUserActivity = System.currentTimeMillis()
            val currentMyName = myName.value.trim().ifBlank { "Eu" }
            val reply = replyingTo.value
            val newMessage = Message(
                senderId = currentMyName, 
                text = text,
                replyToId = reply?.id,
                replyToText = reply?.text,
                expiresAt = getAndClearExpiresAt()
            )
            chatRepository.sendMessage("couple_id", newMessage)
            replyingTo.value = null
            
            val sizeKb = text.toByteArray().size / 1024.0
            Logger.chat(getApplication(), "Mensagem enviada (${String.format("%.2f", sizeKb)}KB): ${text.take(20)}...")
        }
    }

    fun retryMessage(messageId: String) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val messageDao = RepositoryProvider.getMessageDao(ctx)
            val entity = messageDao.getMessageById(messageId)
            if (entity != null) {
                messageDao.updateMessageStatus(messageId, "PENDING")
                com.example.lovyn.worker.WorkerEnqueuerImpl(ctx).enqueueMessageSend(
                    com.example.lovyn.data.model.Message(id = entity.id)
                )
            }
        }
    }

    fun sendImage(uri: Uri, caption: String = "", forceHD: Boolean = false) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            try {
                if (forceHD) {
                    checkStorageWarning(context)
                }
                val thumb = withContext(Dispatchers.IO) {
                    com.example.lovyn.util.MediaUtils.generateThumbnail(context, uri)
                }

                val fileName = "img_${System.currentTimeMillis()}.webp"
                val permanentFile = File(context.filesDir, fileName)

                withContext(Dispatchers.IO) {
                    if (forceHD || uri.toString().startsWith("file://") || uri.toString().contains("cache") || uri.toString().contains("filesDir")) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            permanentFile.outputStream().use { output -> input.copyTo(output) }
                        }
                    } else {
                        val inputBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        if (inputBytes != null && MediaOptimizer.shouldCompressImage(File(context.cacheDir, "temp"))) {
                            val result = MediaOptimizer.optimizeImageBytes(context, inputBytes, permanentFile)
                            if (result != null) {
                                val sizeKb = result.compressedSizeBytes / 1024.0
                                Logger.chat(context, "Imagem comprimida (${String.format("%.2f", sizeKb)}KB, economia ${((1 - result.compressedSizeBytes.toDouble() / result.originalSizeBytes) * 100).toInt()}%)")
                            }
                        } else {
                            val base64Data = com.example.lovyn.util.MediaUtils.compressAndEncodeImage(context, uri)
                            if (base64Data != null) {
                                val bytes = android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT)
                                permanentFile.writeBytes(bytes)
                            } else {
                                context.contentResolver.openInputStream(uri)?.use { input ->
                                    permanentFile.outputStream().use { output -> input.copyTo(output) }
                                }
                            }
                        }
                    }
                }

                val domainMessage = Message(
                    senderId = myName.value.trim().ifBlank { "Eu" },
                    text = caption.ifBlank { "Foto" },
                    type = com.example.lovyn.data.model.MessageType.IMAGE,
                    mediaUrl = permanentFile.absolutePath,
                    fileName = fileName,
                    fileSize = permanentFile.length(),
                    thumbnailBase64 = thumb,
                    expiresAt = getAndClearExpiresAt()
                )
                chatRepository.sendMessage("couple_id", domainMessage)

                val sizeKb = permanentFile.length() / 1024.0
                Logger.chat(context, "Imagem enviada (${String.format("%.2f", sizeKb)}KB) HD=$forceHD: $fileName")
            } catch (e: Exception) {
                Logger.e(context, "Chat", "Erro ao enviar imagem: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    fun sendGif(uri: Uri) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            try {
                val fileName = "gif_${System.currentTimeMillis()}.gif"
                val permanentFile = File(context.filesDir, fileName)
                
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        permanentFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                }
                
                val domainMessage = Message(
                    senderId = myName.value.trim().ifBlank { "Eu" },
                    text = "GIF",
                    type = com.example.lovyn.data.model.MessageType.GIF,
                    mediaUrl = permanentFile.absolutePath,
                    fileName = fileName,
                    fileSize = permanentFile.length(),
                    expiresAt = getAndClearExpiresAt()
                )
                chatRepository.sendMessage("couple_id", domainMessage)
            } catch (e: Exception) {
                Logger.e(context, "Chat", "Erro ao enviar GIF: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    fun sendVideo(uri: Uri, caption: String = "", expirationHours: Int? = null) {
        com.example.lovyn.sync.LovynSyncServer.isRecordingVideo = false // Ensure flag is reset
        viewModelScope.launch {
            val context = getApplication<Application>()
            try {
                val thumb = withContext(Dispatchers.IO) {
                    com.example.lovyn.util.MediaUtils.generateThumbnail(context, uri)
                }

                val fileName = "vid_${System.currentTimeMillis()}.mp4"
                val permanentFile = File(context.filesDir, fileName)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        permanentFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                }
                
                val domainMessage = Message(
                    senderId = myName.value.trim().ifBlank { "Eu" },
                    text = caption.ifBlank { "Vídeo" },
                    type = com.example.lovyn.data.model.MessageType.VIDEO,
                    mediaUrl = permanentFile.absolutePath,
                    fileName = fileName,
                    fileSize = permanentFile.length(),
                    expiresAt = expirationHours?.let { System.currentTimeMillis() + it * 3600 * 1000L } ?: getAndClearExpiresAt(),
                    thumbnailBase64 = thumb
                )
                chatRepository.sendMessage("couple_id", domainMessage)
                
                val sizeMb = permanentFile.length() / (1024.0 * 1024.0)
                Logger.chat(context, "Vídeo enviado (${String.format("%.2f", sizeMb)}MB): $fileName")
            } catch (e: Exception) {
                Logger.e(context, "Chat", "Erro ao enviar vídeo: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    private fun checkStorageWarning(context: android.content.Context) {
        viewModelScope.launch {
            val info = StorageManager.getStorageInfo(context)
            isStorageLow.value = info.isLow
        }
    }

    fun sendFile(uri: Uri, expirationHours: Int? = null) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            try {
                var fileName = "file_${System.currentTimeMillis()}"
                var fileSize: Long = 0
                
                withContext(Dispatchers.IO) {
                    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                        if (cursor.moveToFirst()) {
                            fileName = cursor.getString(nameIndex)
                            fileSize = cursor.getLong(sizeIndex)
                        }
                    }
                }

                if (fileSize > 120 * 1024 * 1024) {
                    Logger.e(context, "Chat", "Arquivo muito grande (>120MB): $fileName")
                    return@launch
                }

                val permanentFile = File(context.filesDir, fileName)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        permanentFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                }

                val domainMessage = Message(
                    senderId = myName.value.trim().ifBlank { "Eu" },
                    text = "",
                    type = com.example.lovyn.data.model.MessageType.FILE,
                    mediaUrl = permanentFile.absolutePath,
                    fileName = fileName,
                    fileSize = permanentFile.length(),
                    expiresAt = expirationHours?.let { System.currentTimeMillis() + it * 3600 * 1000L } ?: getAndClearExpiresAt()
                )
                chatRepository.sendMessage("couple_id", domainMessage)
                
                Logger.chat(context, "Arquivo enviado: $fileName")
            } catch (e: Exception) {
                Logger.e(context, "Chat", "Erro ao enviar arquivo: ${e.message}")
                e.printStackTrace()
            }
        }
    }
}
