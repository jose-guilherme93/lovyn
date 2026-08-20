package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.MessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages ORDER BY timestamp ASC")
    fun getAllMessages(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages ORDER BY timestamp DESC LIMIT :limit OFFSET :offset")
    fun getPagedMessages(limit: Int, offset: Int): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<MessageEntity>)

    @Query("SELECT * FROM messages WHERE id = :id")
    suspend fun getMessageById(id: String): MessageEntity?

    @Query("UPDATE messages SET status = 'SENT' WHERE id = :id")
    suspend fun markAsSent(id: String)

    @Query("UPDATE messages SET status = 'FAILED' WHERE id = :id")
    suspend fun markAsFailed(id: String)

    @Query("UPDATE messages SET status = 'SENDING_WITH_PROGRESS', uploadProgress = :progress WHERE id = :messageId")
    suspend fun markAsUploading(messageId: String, progress: Float = 0f)

    @Query("UPDATE messages SET uploadProgress = :progress WHERE id = :messageId")
    suspend fun updateUploadProgress(messageId: String, progress: Float)

    @Query("UPDATE messages SET status = 'READ', readAt = :timestamp WHERE id = :messageId")
    suspend fun markAsRead(messageId: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE messages SET status = :status WHERE id = :messageId")
    suspend fun updateMessageStatus(messageId: String, status: String)

    @Query("SELECT * FROM messages WHERE status = :status ORDER BY timestamp ASC")
    fun getMessagesByStatus(status: String): Flow<List<MessageEntity>>

    @Query("UPDATE messages SET checksum = :checksum, integrityVerified = 1 WHERE id = :messageId")
    suspend fun updateChecksum(messageId: String, checksum: String)

    @Query("UPDATE messages SET integrityVerified = :verified WHERE id = :messageId")
    suspend fun updateIntegrityStatus(messageId: String, verified: Boolean)

    @Query("SELECT COUNT(*) FROM messages WHERE status = 'PENDING' OR status = 'SENDING_WITH_PROGRESS' OR status = 'SENDING'")
    suspend fun getPendingCount(): Int

    @Query("SELECT COUNT(*) FROM messages WHERE status = 'PENDING' OR status = 'SENDING_WITH_PROGRESS' OR status = 'SENDING'")
    fun getPendingCountFlow(): Flow<Int>

    @Query("SELECT EXISTS(SELECT 1 FROM messages WHERE status = 'FAILED')")
    fun hasFailedMessagesFlow(): Flow<Boolean>

    @Query("SELECT * FROM messages WHERE status = 'FAILED'")
    suspend fun getFailedMessages(): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE status = 'READ'")
    suspend fun getReadMessages(): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE checksum IS NOT NULL AND integrityVerified = 0")
    suspend fun getUnverifiedMessages(): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE status = 'SENT'")
    suspend fun getSentButNotDelivered(): List<MessageEntity>

    @Query("UPDATE messages SET isSynced = 1 WHERE id = :id")
    suspend fun markAsSynced(id: String)

    @Query("UPDATE messages SET reaction = :reaction WHERE id = :id")
    suspend fun updateReaction(id: String, reaction: String?)

    @Query("UPDATE messages SET isDeleted = 1 WHERE id = :id")
    suspend fun markAsDeleted(id: String)

    @Query("SELECT * FROM messages WHERE lastUpdated > :timestamp")
    suspend fun getMessagesModifiedAfter(timestamp: Long): List<MessageEntity>

    @Query("SELECT MAX(lastUpdated) FROM messages")
    suspend fun getMaxLastUpdated(): Long?

    @Query("UPDATE messages SET status = 'DELIVERED', deliveredAt = :timestamp, isSynced = 1 WHERE id = :id")
    suspend fun markAsDelivered(id: String, timestamp: Long = System.currentTimeMillis())

    @Query("SELECT * FROM messages WHERE type = :type AND isDeleted = 0 ORDER BY timestamp DESC")
    fun getMessagesByType(type: String): Flow<List<MessageEntity>>

    @Query("SELECT SUM(fileSize) FROM messages WHERE type = :type AND fileSize IS NOT NULL AND isDeleted = 0")
    fun getSumFileSizeByType(type: String): Flow<Long?>

    @Query("SELECT SUM(fileSize) FROM messages WHERE fileSize IS NOT NULL AND isDeleted = 0")
    fun getTotalMediaSize(): Flow<Long?>

    @Query("SELECT * FROM messages WHERE mediaPath IS NOT NULL AND isDeleted = 0 ORDER BY timestamp DESC")
    fun getAllMediaMessages(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE expiresAt IS NOT NULL AND expiresAt < :now AND isDeleted = 0")
    suspend fun getExpiredMessages(now: Long): List<MessageEntity>

    @Query("UPDATE messages SET isDeleted = 1 WHERE expiresAt IS NOT NULL AND expiresAt < :now AND isDeleted = 0")
    suspend fun markExpiredAsDeleted(now: Long)

    @Query("DELETE FROM messages WHERE id IN (:ids)")
    suspend fun deleteMessagesByIds(ids: List<String>)

    @Query("DELETE FROM messages")
    suspend fun deleteAll()

    @Query("""
        SELECT messages.* FROM messages
        JOIN message_fts ON messages.rowid = message_fts.rowid
        WHERE message_fts.text MATCH :query
        AND messages.isDeleted = 0
        ORDER BY messages.timestamp DESC
        LIMIT :limit
    """)
    fun searchMessages(query: String, limit: Int = 50): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE type = :mediaType AND isDeleted = 0 ORDER BY timestamp DESC")
    fun getMediaByType(mediaType: String): Flow<List<MessageEntity>>

    @Query("""
        SELECT * FROM messages 
        WHERE (type = 'IMAGE' OR type = 'VIDEO' OR type = 'AUDIO' OR type = 'FILE') 
        AND isDeleted = 0 ORDER BY timestamp DESC
    """)
    fun getAllMedia(): Flow<List<MessageEntity>>
}
