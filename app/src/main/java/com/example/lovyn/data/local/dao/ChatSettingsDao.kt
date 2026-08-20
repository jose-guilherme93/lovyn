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

    @Query("UPDATE chat_settings SET themeId = :themeId WHERE chatId = :chatId")
    suspend fun setTheme(chatId: String, themeId: Long)

    @Query("UPDATE chat_settings SET wallpaperPath = :path, wallpaperDimLevel = :dimLevel WHERE chatId = :chatId")
    suspend fun setWallpaper(chatId: String, path: String?, dimLevel: Float)

    @Query("SELECT themeId FROM chat_settings WHERE chatId = :chatId")
    fun getActiveThemeId(chatId: String): Flow<Long?>
}
