package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.ChatTheme
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatThemeDao {
    @Query("SELECT * FROM chat_theme")
    fun getAllThemes(): Flow<List<ChatTheme>>

    @Query("SELECT * FROM chat_theme WHERE id = :id")
    suspend fun getThemeById(id: Long): ChatTheme?

    @Query("SELECT * FROM chat_theme WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefaultTheme(): ChatTheme?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTheme(theme: ChatTheme): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertThemes(themes: List<ChatTheme>)

    @Query("DELETE FROM chat_theme")
    suspend fun clearAll()
}
