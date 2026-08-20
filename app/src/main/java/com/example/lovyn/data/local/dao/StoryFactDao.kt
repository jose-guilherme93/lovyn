package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.StoryFactEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StoryFactDao {
    @Query("SELECT * FROM story_facts ORDER BY date DESC")
    fun getAllFacts(): Flow<List<StoryFactEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFact(fact: StoryFactEntity): Long

    @Delete
    suspend fun deleteFact(fact: StoryFactEntity)

    @Query("SELECT * FROM story_facts WHERE isSynced = 0")
    suspend fun getUnsyncedFacts(): List<StoryFactEntity>

    @Query("UPDATE story_facts SET isSynced = 1 WHERE id = :id")
    suspend fun markAsSynced(id: Long)
}
