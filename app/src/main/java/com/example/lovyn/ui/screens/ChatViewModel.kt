package com.example.lovyn.ui.screens

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.MessageEntity
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.http.*
import android.util.Base64
import java.io.File
import android.media.MediaRecorder
import android.media.MediaPlayer
import java.util.UUID

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val chatRepository = RepositoryProvider.getChatRepository(application)
    private val settingsDao = DatabaseProvider.getDatabase(application).settingsDao()
    
    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages

    private var pageSize = 50
    private var isEndReached = false
    private var isPaginationLoading = false

    val partnerName = MutableStateFlow("")
    val myName = MutableStateFlow("")
    val isPartnerOnline = MutableStateFlow(false)
    val lastSeen = MutableStateFlow(0L)
    val replyingTo = MutableStateFlow<Message?>(null)

    private var mediaRecorder: MediaRecorder? = null
    private var audioFile: File? = null
    val isRecording = MutableStateFlow(false)
    val isRecordingLocked = MutableStateFlow(false)
    private var recordingStartTime: Long = 0L

    fun editMessage(messageId: String, newText: String) {
        if (newText.isBlank()) return
        viewModelScope.launch {
            val id = messageId.toLongOrNull() ?: return@launch
            val db = DatabaseProvider.getDatabase(getApplication())
            val original = db.messageDao().getMessageById(id) ?: return@launch
            
            val updated = original.copy(text = newText, isEdited = true, isSynced = false)
            db.messageDao().insertMessage(updated) // REPLACE
            
            // Sincronizar via Ktor
            val settings = settingsDao.getSettings().firstOrNull()
            val ip = settings?.partnerAddress?.ifBlank { settings.partnerIp }
            if (!ip.isNullOrBlank()) {
                try {
                    val client = HttpClient {
                        install(ContentNegotiation) {
                            json()
                        }
                    }
                    client.post("http://$ip:8080/message_edit") {
                        contentType(ContentType.Application.Json)
                        setBody(mapOf(
                            "messageId" to messageId,
                            "text" to newText
                        ))
                    }
                    db.messageDao().markAsSynced(id)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    fun reactToMessage(messageId: String, emoji: String?) {
        viewModelScope.launch {
            val id = messageId.toLongOrNull() ?: return@launch
            chatRepository.updateReaction(id, emoji)
            
            // Sincronizar via Ktor com o parceiro
            val settings = settingsDao.getSettings().firstOrNull()
            val ip = settings?.partnerAddress?.ifBlank { settings.partnerIp }
            if (!ip.isNullOrBlank()) {
                try {
                    val client = HttpClient {
                        install(ContentNegotiation) {
                            json()
                        }
                    }
                    client.post("http://$ip:8080/message_reaction") {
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

    init {
        viewModelScope.launch {
            settingsDao.getSettings().collectLatest { settings ->
                partnerName.value = settings?.partnerName ?: ""
                myName.value = settings?.myName ?: "Eu"
                lastSeen.value = settings?.lastPartnerSeen ?: 0L
            }
        }

        viewModelScope.launch {
            val settings = settingsDao.getSettings().firstOrNull()
            val ip = settings?.partnerIp ?: ""
            val address = settings?.partnerAddress ?: ""
            val addresses = listOfNotNull(
                ip.takeIf { it.isNotBlank() },
                address.takeIf { it.isNotBlank() }
            ).distinct()

            if (addresses.isNotEmpty()) {
                checkPartnerStatus(addresses)
            }
        }
        loadInitialMessages("couple_id")
    }

    private fun loadInitialMessages(coupleId: String) {
        isEndReached = false
        viewModelScope.launch {
            chatRepository.getMessages(coupleId, pageSize, 0).collectLatest {
                _messages.value = it
            }
        }
    }

    fun loadMoreMessages() {
        if (isPaginationLoading || isEndReached) return
        
        isPaginationLoading = true
        viewModelScope.launch {
            val currentCount = _messages.value.size
            chatRepository.getMessages("couple_id", pageSize, currentCount).firstOrNull()?.let { newMessages ->
                if (newMessages.isEmpty()) {
                    isEndReached = true
                } else {
                    _messages.value = _messages.value + newMessages
                }
            }
            isPaginationLoading = false
        }
    }

    fun startRecording() {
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
            isRecordingLocked.value = false
        }
    }

    fun toggleRecordLock() {
        isRecordingLocked.value = true
    }

    fun stopRecording(shouldSend: Boolean) {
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
        isRecordingLocked.value = false

        if (shouldSend && duration > 1000 && audioFile != null && audioFile!!.exists() && audioFile!!.length() > 0) {
            sendAudio(audioFile!!)
        } else if (audioFile != null) {
            audioFile?.delete()
        }
    }

    private fun sendAudio(file: File) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val fileName = "audio_${System.currentTimeMillis()}.mp3"
            val permanentFile = File(context.filesDir, fileName)
            file.copyTo(permanentFile)

            val domainMessage = Message(
                senderId = myName.value.ifBlank { "Eu" },
                text = "Áudio",
                type = com.example.lovyn.data.model.MessageType.AUDIO,
                mediaUrl = permanentFile.absolutePath
            )
            chatRepository.sendMessage("couple_id", domainMessage)
        }
    }

    private suspend fun checkPartnerStatus(addresses: List<String>) {
        val client = HttpClient { 
            install(ContentNegotiation) { json() }
        }
        try {
            while (true) {
                var online = false
                for (addr in addresses) {
                    try {
                        val response: io.ktor.client.statement.HttpResponse = withContext(Dispatchers.IO) {
                            client.get("http://$addr:8080/status")
                        }
                        if (response.status.value == 200) {
                            online = true
                            val now = System.currentTimeMillis()
                            lastSeen.value = now
                            settingsDao.updateLastSeen(now)
                            break
                        }
                    } catch (e: Exception) {
                    }
                }
                isPartnerOnline.value = online
                delay(15000) // Poupando bateria e rede
            }
        } finally {
            client.close()
        }
    }

    fun sendSticker(stickerUrl: String) {
        viewModelScope.launch {
            val domainMessage = Message(
                senderId = myName.value.ifBlank { "Eu" },
                text = "Figurinha",
                type = com.example.lovyn.data.model.MessageType.STICKER,
                mediaUrl = stickerUrl
            )
            chatRepository.sendMessage("couple_id", domainMessage)
        }
    }

    fun sendMessage(text: String) {
        viewModelScope.launch {
            val currentMyName = myName.value.ifBlank { "Eu" }
            val reply = replyingTo.value
            val newMessage = Message(
                senderId = currentMyName, 
                text = text,
                replyToId = reply?.id,
                replyToText = reply?.text
            )
            chatRepository.sendMessage("couple_id", newMessage)
            replyingTo.value = null
            Logger.log(getApplication(), "Mensagem enviada: ${newMessage.text}")
        }
    }

    fun sendImage(uri: Uri, caption: String = "") {
        viewModelScope.launch {
            val context = getApplication<Application>()
            try {
                val fileName = "img_${System.currentTimeMillis()}.jpg"
                val permanentFile = File(context.filesDir, fileName)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    permanentFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                val domainMessage = Message(
                    senderId = myName.value.ifBlank { "Eu" },
                    text = caption.ifBlank { "Foto" },
                    type = com.example.lovyn.data.model.MessageType.IMAGE,
                    mediaUrl = permanentFile.absolutePath
                )
                chatRepository.sendMessage("couple_id", domainMessage)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun sendVideo(uri: Uri, caption: String = "") {
        viewModelScope.launch {
            val context = getApplication<Application>()
            try {
                val fileName = "vid_${System.currentTimeMillis()}.mp4"
                val permanentFile = File(context.filesDir, fileName)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    permanentFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                val domainMessage = Message(
                    senderId = myName.value.ifBlank { "Eu" },
                    text = caption.ifBlank { "Vídeo" },
                    type = com.example.lovyn.data.model.MessageType.VIDEO,
                    mediaUrl = permanentFile.absolutePath
                )
                chatRepository.sendMessage("couple_id", domainMessage)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
