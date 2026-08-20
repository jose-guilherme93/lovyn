package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.TransferSessionEntity

@Dao
interface TransferSessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: TransferSessionEntity)

    @Update
    suspend fun update(session: TransferSessionEntity)

    @Query("SELECT * FROM transfer_sessions WHERE messageId = :messageId AND state = 'IN_PROGRESS'")
    suspend fun getActiveSession(messageId: String): TransferSessionEntity?

    @Query("SELECT * FROM transfer_sessions WHERE id = :id")
    suspend fun getById(id: String): TransferSessionEntity?

    @Query("UPDATE transfer_sessions SET bytesTransferred = :bytes, lastVerifiedChunk = :chunk, updatedAt = :now WHERE id = :id")
    suspend fun updateProgress(id: String, bytes: Long, chunk: Int, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM transfer_sessions WHERE state = 'COMPLETED' OR (state = 'FAILED' AND updatedAt < :threshold)")
    suspend fun cleanOldSessions(threshold: Long)
}
