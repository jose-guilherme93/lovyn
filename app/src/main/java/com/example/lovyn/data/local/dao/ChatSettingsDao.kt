package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.ChatSettings
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatSettingsDao {
    @Query("SELECT * FROM chat_settings WHERE chatId = :chatId")
    fun getChatSettings(chatId: String): Flow<ChatSettings?>

    @Query("SELECT * FROM chat_settings WHERE chatId = :chatId")
    suspend fun getChatSettingsSync(chatId: String): ChatSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateChatSettings(settings: ChatSettings)
}
