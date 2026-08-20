package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.OutgoingQueueItemEntity

@Dao
interface OutgoingQueueDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: OutgoingQueueItemEntity)

    @Update
    suspend fun update(item: OutgoingQueueItemEntity)

    @Query("SELECT * FROM outgoing_queue WHERE id = :id")
    suspend fun getById(id: String): OutgoingQueueItemEntity?

    @Query("UPDATE outgoing_queue SET status = :status, lastAttemptAt = :now, attemptCount = attemptCount + 1, lastError = :error WHERE id = :id")
    suspend fun recordAttempt(id: String, status: String, now: Long = System.currentTimeMillis(), error: String? = null)

    @Query("SELECT SUM(mediaOriginalSize) FROM outgoing_queue WHERE status = 'QUEUED' OR status = 'SENDING'")
    suspend fun getTotalQueuedBytes(): Long?

    @Query("SELECT * FROM outgoing_queue WHERE status = 'QUEUED' OR status = 'SENDING' ORDER BY createdAt ASC")
    suspend fun getPendingQueueItems(): List<OutgoingQueueItemEntity>

    @Query("SELECT COUNT(*) FROM outgoing_queue WHERE status != 'DELIVERED' AND status != 'FAILED'")
    suspend fun getQueueDepth(): Int

    @Query("SELECT * FROM outgoing_queue WHERE status = 'FAILED' AND lastAttemptAt > :since")
    suspend fun getRecentlyFailedItems(since: Long): List<OutgoingQueueItemEntity>

    @Query("DELETE FROM outgoing_queue WHERE status = 'DELIVERED' AND createdAt < :threshold")
    suspend fun cleanDeliveredItems(threshold: Long)
}
