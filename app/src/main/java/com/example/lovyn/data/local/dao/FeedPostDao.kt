package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.FeedPostEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FeedPostDao {
    @Query("SELECT * FROM feed_posts WHERE parentPostId IS NULL ORDER BY timestamp DESC LIMIT :limit OFFSET :offset")
    fun getPagedRootPosts(limit: Int, offset: Int): Flow<List<FeedPostEntity>>

    @Query("SELECT * FROM feed_posts WHERE parentPostId = :parentId ORDER BY timestamp ASC")
    fun getReplies(parentId: Long): Flow<List<FeedPostEntity>>

    @Query("SELECT * FROM feed_posts WHERE id = :postId")
    suspend fun getPostById(postId: Long): FeedPostEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPost(post: FeedPostEntity): Long

    @Update
    suspend fun updatePost(post: FeedPostEntity)

    @Query("DELETE FROM feed_posts WHERE id = :postId")
    suspend fun deletePost(postId: Long)

    @Query("SELECT * FROM feed_posts WHERE isSynced = 0")
    suspend fun getUnsyncedPosts(): List<FeedPostEntity>
    
    @Query("UPDATE feed_posts SET isHeartedByPartner = :isHearted WHERE id = :postId")
    suspend fun updatePartnerHeart(postId: Long, isHearted: Boolean)
}
