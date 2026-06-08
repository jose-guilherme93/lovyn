package com.example.lovyn.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.FeedPostEntity
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.jsoup.Jsoup

class FeedViewModel(application: Application) : AndroidViewModel(application) {
    private val db = DatabaseProvider.getDatabase(application)
    private val feedPostDao = db.feedPostDao()
    private val settingsDao = db.settingsDao()

    private val _pageSize = 30
    private val _offset = MutableStateFlow(0)
    
    val posts = _offset.flatMapLatest { offset ->
        feedPostDao.getPagedRootPosts(_pageSize, offset)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val client = HttpClient {
        install(ContentNegotiation) {
            json()
        }
    }

    fun loadMore() {
        _offset.value += _pageSize
    }

    fun postToFeed(content: String, parentPostId: Long? = null) {
        if (content.isBlank()) return
        
        viewModelScope.launch {
            val settings = settingsDao.getSettings().firstOrNull()
            val myName = settings?.myName?.ifBlank { "Eu" } ?: "Eu"
            
            // Extract link and get preview if any
            val url = extractUrl(content)
            var linkTitle: String? = null
            var linkDesc: String? = null
            var linkImg: String? = null
            
            if (url != null) {
                try {
                    val preview = fetchLinkPreview(url)
                    linkTitle = preview["title"]
                    linkDesc = preview["description"]
                    linkImg = preview["image"]
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            val newPost = FeedPostEntity(
                authorName = myName,
                content = content,
                timestamp = System.currentTimeMillis(),
                isSynced = false,
                parentPostId = parentPostId,
                mediaType = if (url != null) "LINK" else null,
                mediaUrl = url,
                linkTitle = linkTitle,
                linkDescription = linkDesc,
                linkImage = linkImg
            )
            
            val id = feedPostDao.insertPost(newPost)
            
            // Sync with partner
            val ip = settings?.partnerAddress?.ifBlank { settings.partnerIp }
            if (!ip.isNullOrBlank()) {
                try {
                    client.post("http://$ip:8080/feed_post") {
                        contentType(ContentType.Application.Json)
                        setBody(mapOf(
                            "authorName" to myName,
                            "content" to content,
                            "timestamp" to newPost.timestamp.toString(),
                            "mediaType" to (newPost.mediaType ?: ""),
                            "mediaUrl" to (newPost.mediaUrl ?: ""),
                            "linkTitle" to (newPost.linkTitle ?: ""),
                            "linkDescription" to (newPost.linkDescription ?: ""),
                            "linkImage" to (newPost.linkImage ?: ""),
                            "parentPostId" to (parentPostId?.toString() ?: "")
                        ))
                    }
                    feedPostDao.updatePost(newPost.copy(id = id, isSynced = true))
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    fun editPost(postId: Long, newContent: String) {
        viewModelScope.launch {
            val original = feedPostDao.getPostById(postId) ?: return@launch
            val updated = original.copy(content = newContent, isEdited = true, isSynced = false)
            feedPostDao.updatePost(updated)
            
            val settings = settingsDao.getSettings().firstOrNull()
            val ip = settings?.partnerAddress?.ifBlank { settings.partnerIp }
            if (!ip.isNullOrBlank()) {
                try {
                    client.post("http://$ip:8080/feed_post_edit") {
                        contentType(ContentType.Application.Json)
                        setBody(mapOf("postId" to postId.toString(), "content" to newContent))
                    }
                    feedPostDao.updatePost(updated.copy(isSynced = true))
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    fun toggleHeart(postId: Long) {
        viewModelScope.launch {
            val post = feedPostDao.getPostById(postId) ?: return@launch
            val newHearted = !post.isHeartedByMe
            val updated = post.copy(isHeartedByMe = newHearted)
            feedPostDao.updatePost(updated)
            
            val settings = settingsDao.getSettings().firstOrNull()
            val ip = settings?.partnerAddress?.ifBlank { settings.partnerIp }
            if (!ip.isNullOrBlank()) {
                try {
                    client.post("http://$ip:8080/feed_post_reaction") {
                        contentType(ContentType.Application.Json)
                        setBody(mapOf("postId" to postId.toString(), "isHearted" to newHearted.toString()))
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    fun getReplies(parentId: Long): Flow<List<FeedPostEntity>> {
        return feedPostDao.getReplies(parentId)
    }

    private fun extractUrl(text: String): String? {
        val urlRegex = "(https?://[^\\s]+)".toRegex()
        return urlRegex.find(text)?.value
    }

    private suspend fun fetchLinkPreview(url: String): Map<String, String> {
        val response: HttpResponse = client.get(url)
        val html = response.bodyAsText()
        val doc = Jsoup.parse(html)
        val title = doc.select("meta[property=og:title]").attr("content").ifBlank { doc.title() }
        val desc = doc.select("meta[property=og:description]").attr("content")
        val image = doc.select("meta[property=og:image]").attr("content")
        
        return mapOf("title" to title, "description" to desc, "image" to image)
    }
}
