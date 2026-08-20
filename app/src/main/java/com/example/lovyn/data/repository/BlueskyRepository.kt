package com.example.lovyn.data.repository

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BskySession(
    val accessJwt: String,
    val handle: String,
    val did: String
)

@Serializable
data class BskyPost(
    val uri: String,
    val cid: String,
    val record: BskyRecord,
    val author: BskyAuthor? = null
)

@Serializable
data class BskyRecord(
    val text: String,
    val createdAt: String
)

@Serializable
data class BskyAuthor(
    val handle: String,
    val displayName: String? = null,
    val avatar: String? = null
)

@Serializable
data class BskyFeedResponse(
    val feed: List<BskyFeedItem>
)

@Serializable
data class BskyFeedItem(
    val post: BskyPost
)

class BlueskyRepository {
    private val client = HttpClient {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
            })
        }
        defaultRequest {
            header(HttpHeaders.UserAgent, "LovynApp/1.0 (Android)")
        }
    }

    private var session: BskySession? = null

    suspend fun login(identifier: String, appPassword: String): Boolean {
        return try {
            val response: BskySession = client.post("https://bsky.social/xrpc/com.atproto.server.createSession") {
                contentType(ContentType.Application.Json)
                setBody(mapOf(
                    "identifier" to identifier,
                    "password" to appPassword
                ))
            }.body()
            session = response
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun getAuthorFeed(handle: String): List<BskyPost> {
        return try {
            val response: BskyFeedResponse = client.get("https://bsky.social/xrpc/app.bsky.feed.getAuthorFeed") {
                parameter("actor", handle)
                parameter("limit", 10)
                session?.accessJwt?.let {
                    header("Authorization", "Bearer $it")
                }
            }.body()
            response.feed.map { it.post }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }
}
