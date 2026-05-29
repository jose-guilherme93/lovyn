package com.example.lovyn.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.MuralPostEntity
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MuralViewModel(application: Application) : AndroidViewModel(application) {
    private val db = DatabaseProvider.getDatabase(application)
    private val muralPostDao = db.muralPostDao()
    private val settingsDao = db.settingsDao()

    val posts = muralPostDao.getAllPosts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    
    private val client = HttpClient {
        install(ContentNegotiation) {
            json()
        }
    }

    fun editPost(postId: Long, newContent: String) {
        if (newContent.isBlank()) return
        viewModelScope.launch {
            val settings = settingsDao.getSettings().firstOrNull()
            val myName = settings?.myName?.ifBlank { "Eu" } ?: "Eu"
            
            val updatedPost = MuralPostEntity(
                id = postId,
                authorName = myName,
                content = newContent,
                timestamp = System.currentTimeMillis(), // Opcional: manter timestamp original?
                isSynced = false,
                isEdited = true
            )
            muralPostDao.updatePost(updatedPost)
            
            // Sincronizar edição
            val ip = settings?.partnerAddress?.ifBlank { settings.partnerIp }
            if (!ip.isNullOrBlank()) {
                try {
                    client.post("http://$ip:8080/mural_post_edit") {
                        contentType(ContentType.Application.Json)
                        setBody(mapOf(
                            "postId" to postId.toString(),
                            "authorName" to myName,
                            "content" to newContent,
                            "isEdited" to "true"
                        ))
                    }
                    muralPostDao.updatePost(updatedPost.copy(isSynced = true))
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    fun postToMural(content: String) {
        if (content.isBlank()) return
        
        viewModelScope.launch {
            val settings = settingsDao.getSettings().firstOrNull()
            val myName = settings?.myName?.ifBlank { "Eu" } ?: "Eu"
            
            val newPost = MuralPostEntity(
                authorName = myName,
                content = content,
                timestamp = System.currentTimeMillis(),
                isSynced = false
            )
            
            val id = muralPostDao.insertPost(newPost)
            
            // Tenta sincronizar com o parceiro
            val ip = settings?.partnerAddress?.ifBlank { settings.partnerIp }
            if (!ip.isNullOrBlank()) {
                try {
                    client.post("http://$ip:8080/mural_post") {
                        contentType(ContentType.Application.Json)
                        setBody(mapOf(
                            "authorName" to myName,
                            "content" to content,
                            "timestamp" to newPost.timestamp.toString()
                        ))
                    }
                    muralPostDao.updatePost(newPost.copy(id = id, isSynced = true))
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
}
