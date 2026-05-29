package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.MuralPostEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MuralPostDao {
    @Query("SELECT * FROM mural_posts ORDER BY timestamp DESC")
    fun getAllPosts(): Flow<List<MuralPostEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPost(post: MuralPostEntity): Long

    @Query("DELETE FROM mural_posts WHERE id = :postId")
    suspend fun deletePost(postId: Long)

    @Query("SELECT * FROM mural_posts WHERE isSynced = 0")
    suspend fun getUnsyncedPosts(): List<MuralPostEntity>
    
    @Update
    suspend fun updatePost(post: MuralPostEntity)
}
