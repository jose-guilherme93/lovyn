package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.UserProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile LIMIT 1")
    fun getProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile LIMIT 1")
    suspend fun getProfileSync(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity): Long

    @Query("UPDATE user_profile SET deviceHostname = :hostname, updatedAt = :timestamp WHERE id = :id")
    suspend fun updateHostname(id: Long, hostname: String, timestamp: Long = System.currentTimeMillis())
}
