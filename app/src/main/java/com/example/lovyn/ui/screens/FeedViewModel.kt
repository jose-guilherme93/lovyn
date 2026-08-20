package com.example.lovyn.ui.screens

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.util.Logger
import com.example.lovyn.util.MediaUtils
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.io.File
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.MediaMetadataRetriever
import android.graphics.BitmapFactory
import kotlinx.coroutines.delay

class FeedViewModel(application: Application) : AndroidViewModel(application) {
    private val feedPostDao = RepositoryProvider.getFeedPostDao(application)
    private val settingsRepository = RepositoryProvider.getSettingsRepository(application)

    private val _pageSize = 30
    private val _offset = MutableStateFlow(0)
    
    fun loadMore() {
        _offset.value += _pageSize
    }
    
    val posts = _offset.flatMapLatest { offset ->
        feedPostDao.getPagedRootPosts(_pageSize, offset)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myName = settingsRepository.getGlobalSettings()
        .map { it.myName }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsRepository.getGlobalSettings().value.myName)

    val myUuid = settingsRepository.getGlobalSettings()
        .map { it.myUuid }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsRepository.getGlobalSettings().value.myUuid)

    val partnerName = settingsRepository.getGlobalSettings()
        .map { it.partnerName }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsRepository.getGlobalSettings().value.partnerName)

    val partnerUuid = settingsRepository.getGlobalSettings()
        .map { it.partnerUuid }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsRepository.getGlobalSettings().value.partnerUuid)

    val partnerPhotoPath = settingsRepository.getGlobalSettings()
        .map { it.partnerProfilePhotoPath }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsRepository.getGlobalSettings().value.partnerProfilePhotoPath)

    // Audio Playback State
    private var mediaPlayer: MediaPlayer? = null
    val currentlyPlayingUrl = MutableStateFlow<String?>(null)
    val playbackProgress = MutableStateFlow(0f)
    val playbackDuration = MutableStateFlow(0)
    val playbackPosition = MutableStateFlow(0)
    val isPlaying = MutableStateFlow(false)

    // Audio Recording State
    private var mediaRecorder: MediaRecorder? = null
    private var audioFile: File? = null
    val isRecording = MutableStateFlow(false)
    val isRecordingLocked = MutableStateFlow(false)
    private var recordingStartTime: Long = 0L

    fun toggleAudio(url: String) {
        if (currentlyPlayingUrl.value == url) {
            if (this@FeedViewModel.isPlaying.value) {
                mediaPlayer?.pause()
                this@FeedViewModel.isPlaying.value = false
            } else {
                mediaPlayer?.start()
                this@FeedViewModel.isPlaying.value = true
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
                    val bytes = android.util.Base64.decode(url, android.util.Base64.DEFAULT)
                    val tempFile = File.createTempFile("temp_feed_audio", ".mp3", getApplication<Application>().cacheDir)
                    tempFile.writeBytes(bytes)
                    setDataSource(tempFile.absolutePath)
                }
                prepare()
                playbackDuration.value = duration
                start()
                this@FeedViewModel.isPlaying.value = true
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
        this@FeedViewModel.isPlaying.value = false
        playbackProgress.value = 0f
        playbackPosition.value = 0
    }

    private fun startProgressUpdate() {
        viewModelScope.launch {
            while (this@FeedViewModel.isPlaying.value) {
                mediaPlayer?.let {
                    playbackPosition.value = it.currentPosition
                    playbackProgress.value = it.currentPosition.toFloat() / it.duration
                }
                delay(100)
            }
        }
    }

    fun startRecording() {
        val context = getApplication<Application>()
        audioFile = File(context.cacheDir, "feed_recording_${System.currentTimeMillis()}.mp3")
        recordingStartTime = System.currentTimeMillis()
        
        try {
            mediaRecorder = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                android.media.MediaRecorder(context)
            } else {
                android.media.MediaRecorder()
            }.apply {
                setAudioSource(android.media.MediaRecorder.AudioSource.MIC)
                setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC)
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

    fun stopRecording(shouldSend: Boolean, parentPostId: Long? = null) {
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
            attachAudioToFeed(audioFile!!)
        } else if (audioFile != null) {
            audioFile?.delete()
        }
    }

    private fun attachAudioToFeed(file: File) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val fileName = "feed_audio_${System.currentTimeMillis()}.mp3"
            val permanentFile = File(context.filesDir, fileName)
            file.copyTo(permanentFile)
            
            selectedMediaUri.value = Uri.fromFile(permanentFile)
            selectedMediaType.value = "AUDIO"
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

    val selectedMediaUri = MutableStateFlow<Uri?>(null)
    val selectedMediaType = MutableStateFlow<String?>(null) // "IMAGE" or "VIDEO"

    private val client by lazy { com.example.lovyn.network.HttpClientProvider.getClient(getApplication()) }

    init {
        retryUnsyncedPosts()
    }

    private fun retryUnsyncedPosts() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val unsynced = feedPostDao.getUnsyncedPosts()
                val settings = settingsRepository.getGlobalSettings().firstOrNull()
                val ip = settings?.partnerAddress?.ifBlank { settings.partnerIp } ?: return@withContext
                
                for (post in unsynced) {
                    try {
                        Logger.feed(getApplication(), "Sincronização", "Retentando sincronizar post: ${post.uuid}")
                        val parentUuid = post.parentPostUuid ?: post.parentPostId?.let { feedPostDao.getPostById(it)?.uuid }
                        val token = settings?.pairingToken ?: ""
                        
                        val response = client.post("https://$ip:8443/feed_post") {
                            header("X-Pairing-Token", token)
                            
                            val mediaFile = post.mediaUrl?.let { File(it) }
                            if (mediaFile != null && mediaFile.exists() && post.mediaType != "LINK") {
                                setBody(MultiPartFormDataContent(
                                    formData {
                                        append("uuid", post.uuid)
                                        append("authorName", post.authorName)
                                        append("authorUuid", post.authorUuid)
                                        append("content", post.content)
                                        append("timestamp", post.timestamp.toString())
                                        append("mediaType", post.mediaType ?: "")
                                        append("parentPostId", parentUuid ?: "")
                                        append("mediaWidth", post.mediaWidth.toString())
                                        append("mediaHeight", post.mediaHeight.toString())
                                        append("file", mediaFile.readBytes(), Headers.build {
                                            append(HttpHeaders.ContentType, when(post.mediaType) {
                                                "IMAGE" -> "image/jpeg"
                                                "VIDEO" -> "video/mp4"
                                                "AUDIO" -> "audio/mpeg"
                                                else -> "application/octet-stream"
                                            })
                                            append(HttpHeaders.ContentDisposition, "filename=\"${mediaFile.name}\"")
                                        })
                                    }
                                ))
                            } else {
                                contentType(ContentType.Application.Json)
                                setBody(mapOf(
                                    "uuid" to post.uuid,
                                    "authorName" to post.authorName,
                                    "authorUuid" to post.authorUuid,
                                    "authorPhotoBase64" to "",
                                    "content" to post.content,
                                    "timestamp" to post.timestamp.toString(),
                                    "mediaType" to (post.mediaType ?: ""),
                                    "mediaUrl" to (post.mediaUrl ?: ""),
                                    "linkTitle" to (post.linkTitle ?: ""),
                                    "linkDescription" to (post.linkDescription ?: ""),
                                    "linkImage" to (post.linkImage ?: ""),
                                    "parentPostId" to (parentUuid ?: ""),
                                    "mediaWidth" to post.mediaWidth.toString(),
                                    "mediaHeight" to post.mediaHeight.toString()
                                ))
                            }
                        }
                        if (response.status.isSuccess()) {
                            feedPostDao.updatePost(post.copy(isSynced = true))
                        }
                    } catch (e: Exception) {
                        Logger.feed(getApplication(), "Sincronização", "Falha na retentativa: ${e.message}")
                    }
                }
            }
        }
    }



    fun postToFeed(content: String, parentPostId: Long? = null) {
        if (content.isBlank() && selectedMediaUri.value == null) return
        
        Logger.feed(getApplication(), "Novo Post", "Criando post: ${content.take(20)}...")
        viewModelScope.launch {
            val settings = settingsRepository.getGlobalSettings().firstOrNull()
            val myName = settings?.myName?.ifBlank { "Eu" } ?: "Eu"
            
            var mediaType = selectedMediaType.value
            var mediaUrl = ""
            var mediaWidth = 0
            var mediaHeight = 0
            var thumbnailBase64: String? = null
            
            // Handle Media
            val uri = selectedMediaUri.value
            if (uri != null && mediaType != null) {
                try {
                    // Gerar thumbnail em background imediatamente
                    thumbnailBase64 = withContext(Dispatchers.IO) {
                        MediaUtils.generateThumbnail(getApplication(), uri)
                    }

                    val ext = when(mediaType) {
                        "IMAGE" -> "jpg"
                        "VIDEO" -> "mp4"
                        "AUDIO" -> "mp3"
                        else -> "bin"
                    }
                    val fileName = "feed_${System.currentTimeMillis()}.$ext"
                    val file = File(getApplication<Application>().filesDir, fileName)

                    if (uri.scheme == "file") {
                        val sourceFile = File(uri.path!!)
                        if (sourceFile.exists()) {
                            sourceFile.copyTo(file, overwrite = true)
                        }
                    } else {
                        getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                            file.outputStream().use { output -> input.copyTo(output) }
                        }
                    }
                    mediaUrl = file.absolutePath

                    // Get dimensions
                    if (mediaType == "IMAGE") {
                        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(mediaUrl, options)
                        mediaWidth = options.outWidth
                        mediaHeight = options.outHeight
                    } else if (mediaType == "VIDEO") {
                        val retriever = MediaMetadataRetriever()
                        try {
                            retriever.setDataSource(mediaUrl)
                            mediaWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt() ?: 0
                            mediaHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt() ?: 0

                            // Check for rotation
                            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toInt() ?: 0
                            if (rotation == 90 || rotation == 270) {
                                val temp = mediaWidth
                                mediaWidth = mediaHeight
                                mediaHeight = temp
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        } finally {
                            retriever.release()
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            // Extract link and get preview if any (only if no image/video)
            val url = if (mediaType == null) extractUrl(content) else null
            var linkTitle: String? = null
            var linkDesc: String? = null
            var linkImg: String? = null
            
            if (url != null) {
                mediaType = "LINK"
                mediaUrl = url
                try {
                    val preview = fetchLinkPreview(url)
                    linkTitle = preview["title"]
                    linkDesc = preview["description"]
                    linkImg = preview["image"]
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            val newPost = com.example.lovyn.data.local.entity.FeedPostEntity(
                authorName = myName,
                authorUuid = myUuid.value,
                authorPhotoPath = settings?.myProfilePhotoPath,
                content = content,
                timestamp = System.currentTimeMillis(),
                isSynced = false,
                parentPostId = parentPostId,
                parentPostUuid = parentPostId?.let { feedPostDao.getPostById(it)?.uuid },
                mediaType = mediaType,
                mediaUrl = mediaUrl,
                linkTitle = linkTitle,
                linkDescription = linkDesc,
                linkImage = linkImg,
                mediaWidth = mediaWidth,
                mediaHeight = mediaHeight,
                thumbnailBase64 = thumbnailBase64
            )
            
            val id = feedPostDao.insertPost(newPost)
            if (parentPostId != null) {
                feedPostDao.updateReplyCount(parentPostId)
            }
            
            // Reset selection
            selectedMediaUri.value = null
            selectedMediaType.value = null
            
            // Sync with partner
            val ip = settings?.partnerAddress?.ifBlank { settings.partnerIp }
            val token = settings?.pairingToken ?: ""
            if (!ip.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    try {
                        Logger.feed(getApplication(), "Sincronização", "Iniciando sincronização de post: ${newPost.uuid}")
                        
                        val parentUuid = newPost.parentPostUuid

                        val authorPhotoBase64 = settings?.myProfilePhotoPath?.let { path ->
                            MediaUtils.processAndCompressProfilePhoto(path, 256)
                        }

                        val response = client.post("https://$ip:8443/feed_post") {
                            header("X-Pairing-Token", token)
                            
                            if (uri != null && mediaType != "LINK") {
                                setBody(MultiPartFormDataContent(
                                    formData {
                                        append("uuid", newPost.uuid)
                                        append("authorName", myName)
                                        append("authorUuid", myUuid.value)
                                        append("authorPhotoBase64", authorPhotoBase64 ?: "")
                                        append("content", content)
                                        append("timestamp", newPost.timestamp.toString())
                                        append("mediaType", mediaType ?: "")
                                        append("linkTitle", newPost.linkTitle ?: "")
                                        append("linkDescription", newPost.linkDescription ?: "")
                                        append("linkImage", newPost.linkImage ?: "")
                                        append("parentPostId", parentUuid ?: "")
                                        append("mediaWidth", mediaWidth.toString())
                                        append("mediaHeight", mediaHeight.toString())
                                        
                                        val bytes = getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                        val actualFileName = if (mediaUrl.isNotBlank()) mediaUrl.substringAfterLast('/') else "feed_media.jpg"
                                        
                                        if (bytes != null) {
                                            append("file", bytes, Headers.build {
                                                append(HttpHeaders.ContentType, when(mediaType) {
                                                    "IMAGE" -> "image/jpeg"
                                                    "VIDEO" -> "video/mp4"
                                                    "AUDIO" -> "audio/mpeg"
                                                    else -> "application/octet-stream"
                                                })
                                                append(HttpHeaders.ContentDisposition, "filename=\"$actualFileName\"")
                                            })
                                        }
                                    }
                                ))
                            } else {
                                contentType(ContentType.Application.Json)
                                setBody(mapOf(
                                    "uuid" to newPost.uuid,
                                    "authorName" to myName,
                                    "authorUuid" to myUuid.value,
                                    "authorPhotoBase64" to (authorPhotoBase64 ?: ""),
                                    "content" to content,
                                    "timestamp" to newPost.timestamp.toString(),
                                    "mediaType" to (newPost.mediaType ?: ""),
                                    "mediaUrl" to (newPost.mediaUrl ?: ""),
                                    "linkTitle" to (newPost.linkTitle ?: ""),
                                    "linkDescription" to (newPost.linkDescription ?: ""),
                                    "linkImage" to (newPost.linkImage ?: ""),
                                    "parentPostId" to (parentUuid ?: ""),
                                    "mediaWidth" to mediaWidth.toString(),
                                    "mediaHeight" to mediaHeight.toString()
                                ))
                            }
                        }
                        
                        if (response.status.isSuccess()) {
                            feedPostDao.updatePost(newPost.copy(id = id, isSynced = true))
                            Logger.feed(getApplication(), "Sincronização", "Post sincronizado com sucesso: ${newPost.uuid}")
                        } else {
                            Logger.feed(getApplication(), "Sincronização", "Erro ao sincronizar post: ${response.status}")
                        }
                    } catch (e: Exception) {
                        Logger.feed(getApplication(), "Sincronização", "Falha crítica na sincronização: ${e.message}")
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    fun editPost(postId: Long, newContent: String) {
        Logger.feed(getApplication(), "Edição", "Editando post $postId")
        viewModelScope.launch {
            val original = feedPostDao.getPostById(postId) ?: return@launch
            val updated = original.copy(content = newContent, isEdited = true, isSynced = false)
            feedPostDao.updatePost(updated)
            
            val settings = settingsRepository.getGlobalSettings().firstOrNull()
            val ip = settings?.partnerAddress?.ifBlank { settings.partnerIp }
            val token = settings?.pairingToken ?: ""
            if (!ip.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    try {
                        client.post("https://$ip:8443/feed_post_edit") {
                            header("X-Pairing-Token", token)
                            contentType(ContentType.Application.Json)
                            setBody(mapOf(
                                "uuid" to original.uuid,
                                "content" to newContent
                            ))
                        }
                        feedPostDao.updatePost(updated.copy(isSynced = true))
                    } catch (e: Exception) {
                        Logger.log(getApplication(), "Erro ao sincronizar edição: ${e.message}", Logger.Level.ERROR)
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    fun deletePost(postId: Long) {
        Logger.feed(getApplication(), "Exclusão", "Removendo post $postId")
        viewModelScope.launch {
            val original = feedPostDao.getPostById(postId) ?: return@launch
            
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

            // Delete locally
            feedPostDao.deletePost(postId)
            
            // Sync delete with partner
            val settings = settingsRepository.getGlobalSettings().firstOrNull()
            val ip = settings?.partnerAddress?.ifBlank { settings.partnerIp }
            val token = settings?.pairingToken ?: ""
            if (!ip.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    try {
                        client.post("https://$ip:8443/feed_post_delete") {
                            header("X-Pairing-Token", token)
                            contentType(ContentType.Application.Json)
                            setBody(mapOf(
                                "uuid" to original.uuid
                            ))
                        }
                    } catch (e: Exception) {
                        Logger.log(getApplication(), "Erro ao sincronizar exclusão: ${e.message}", Logger.Level.ERROR)
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    fun toggleHeart(postId: Long) {
        Logger.feed(getApplication(), "Reação", "Curtindo/Descurtindo post $postId")
        viewModelScope.launch {
            val post = feedPostDao.getPostById(postId) ?: return@launch
            val newHearted = !post.isHeartedByMe
            val newReaction = if (newHearted) "HEART" else null
            
            val updated = post.copy(isHeartedByMe = newHearted, reactionByMe = newReaction)
            feedPostDao.updatePost(updated)
            
            val settings = settingsRepository.getGlobalSettings().firstOrNull()
            val ip = settings?.partnerAddress?.ifBlank { settings.partnerIp }
            val token = settings?.pairingToken ?: ""
            if (!ip.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    try {
                        client.post("https://$ip:8443/feed_post_reaction") {
                            header("X-Pairing-Token", token)
                            contentType(ContentType.Application.Json)
                            setBody(mapOf(
                                "uuid" to post.uuid,
                                "isHearted" to newHearted.toString(),
                                "reaction" to (newReaction ?: "")
                            ))
                        }
                    } catch (e: Exception) {
                        Logger.log(getApplication(), "Erro ao sincronizar reação: ${e.message}", Logger.Level.ERROR)
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    fun setReaction(postId: Long, reaction: String?) {
        viewModelScope.launch {
            val post = feedPostDao.getPostById(postId) ?: return@launch
            val isHearted = reaction == "HEART"
            
            val updated = post.copy(reactionByMe = reaction, isHeartedByMe = isHearted)
            feedPostDao.updatePost(updated)
            
            val settings = settingsRepository.getGlobalSettings().firstOrNull()
            val ip = settings?.partnerAddress?.ifBlank { settings.partnerIp }
            val token = settings?.pairingToken ?: ""
            if (!ip.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    try {
                        client.post("https://$ip:8443/feed_post_reaction") {
                            header("X-Pairing-Token", token)
                            contentType(ContentType.Application.Json)
                            setBody(mapOf(
                                "uuid" to post.uuid,
                                "reaction" to (reaction ?: ""),
                                "isHearted" to isHearted.toString()
                            ))
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    fun getReplies(parentId: Long): Flow<List<com.example.lovyn.data.local.entity.FeedPostEntity>> {
        return feedPostDao.getReplies(parentId)
    }

    private fun extractUrl(text: String): String? {
        val urlRegex = "(https?://[^\\s]+)".toRegex()
        return urlRegex.find(text)?.value
    }

    private suspend fun fetchLinkPreview(url: String): Map<String, String> = withContext(Dispatchers.IO) {
        val response: HttpResponse = client.get(url)
        val html = response.bodyAsText()
        val doc = Jsoup.parse(html)
        val title = doc.select("meta[property=og:title]").attr("content").ifBlank { doc.title() }
        val desc = doc.select("meta[property=og:description]").attr("content")
        val image = doc.select("meta[property=og:image]").attr("content")
        
        mapOf("title" to title, "description" to desc, "image" to image)
    }
}
