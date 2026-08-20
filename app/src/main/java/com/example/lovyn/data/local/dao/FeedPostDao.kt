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

    @Query("SELECT * FROM feed_posts WHERE uuid = :uuid")
    suspend fun getPostByUuid(uuid: String): FeedPostEntity?

    @Query("SELECT id FROM feed_posts WHERE uuid = :uuid")
    suspend fun getIdByUuid(uuid: String): Long?

    @Query("UPDATE feed_posts SET parentPostId = :parentId WHERE uuid = :uuid")
    suspend fun updateParentIdByUuid(uuid: String, parentId: Long)

    @Query("SELECT * FROM feed_posts WHERE parentPostUuid = :parentUuid")
    suspend fun getPostsByParentUuid(parentUuid: String): List<FeedPostEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPost(post: FeedPostEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPosts(posts: List<FeedPostEntity>)

    @Update
    suspend fun updatePost(post: FeedPostEntity)

    @Query("DELETE FROM feed_posts WHERE id = :postId")
    suspend fun deletePost(postId: Long)

    @Query("SELECT * FROM feed_posts WHERE isSynced = 0")
    suspend fun getUnsyncedPosts(): List<FeedPostEntity>
    
    @Query("UPDATE feed_posts SET isHeartedByPartner = :isHearted WHERE id = :postId")
    suspend fun updatePartnerHeart(postId: Long, isHearted: Boolean)

    @Query("UPDATE feed_posts SET isHeartedByPartner = :isHearted WHERE uuid = :uuid")
    suspend fun updatePartnerHeartByUuid(uuid: String, isHearted: Boolean)

    @Query("UPDATE feed_posts SET reactionByMe = :reaction WHERE id = :postId")
    suspend fun updateMyReaction(postId: Long, reaction: String?)

    @Query("UPDATE feed_posts SET reactionByPartner = :reaction WHERE uuid = :uuid")
    suspend fun updatePartnerReactionByUuid(uuid: String, reaction: String?)

    @Query("UPDATE feed_posts SET replyCount = (SELECT COUNT(*) FROM feed_posts p2 WHERE p2.parentPostId = :postId) WHERE id = :postId")
    suspend fun updateReplyCount(postId: Long)

    @Query("SELECT * FROM feed_posts WHERE lastUpdated > :timestamp")
    suspend fun getPostsModifiedAfter(timestamp: Long): List<FeedPostEntity>

    @Query("SELECT MAX(lastUpdated) FROM feed_posts")
    suspend fun getMaxLastUpdated(): Long?

    @Query("SELECT * FROM feed_posts WHERE authorName = :authorName ORDER BY timestamp DESC")
    fun getPostsByAuthor(authorName: String): Flow<List<FeedPostEntity>>

    @Query("DELETE FROM feed_posts")
    suspend fun deleteAll()
}
