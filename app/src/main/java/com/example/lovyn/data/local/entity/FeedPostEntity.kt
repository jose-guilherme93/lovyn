package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "feed_posts")
@Serializable
data class FeedPostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val authorName: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false,
    val isEdited: Boolean = false,
    
    // Media support
    val mediaType: String? = null, // "IMAGE", "VIDEO", "LINK", null (TEXT)
    val mediaUrl: String? = null,

    // Link previews
    val linkTitle: String? = null,
    val linkDescription: String? = null,
    val linkImage: String? = null,
    
    // Threading
    val parentPostId: Long? = null,
    val parentPostUuid: String? = null,
    
    // Reactions
    val isHeartedByMe: Boolean = false,
    val isHeartedByPartner: Boolean = false,
    val reactionByMe: String? = null, // null, "HEART", "HEART_EYES", "FIRE"
    val reactionByPartner: String? = null,
    val replyCount: Int = 0,
    val authorPhotoPath: String? = null,
    val authorUuid: String = "",
    val uuid: String = java.util.UUID.randomUUID().toString(),
    val thumbnailBase64: String? = null,
    val lastUpdated: Long = System.currentTimeMillis(),
    val mediaWidth: Int = 0,
    val mediaHeight: Int = 0
)
