package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.MessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages ORDER BY timestamp ASC")
    fun getAllMessages(): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Query("UPDATE messages SET isSynced = 1 WHERE id = :id")
    suspend fun markAsSynced(id: Long)
}
