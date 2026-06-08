package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "feed_posts")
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
    
    // Reactions
    val isHeartedByMe: Boolean = false,
    val isHeartedByPartner: Boolean = false
)
