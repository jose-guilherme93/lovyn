package com.example.lovyn.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.lovyn.data.local.entity.AppLogEntity
import com.example.lovyn.data.local.entity.LogLevel
import kotlinx.coroutines.flow.Flow

@Dao
interface AppLogDao {
    @Insert
    suspend fun insertLog(log: AppLogEntity)

    @Insert
    suspend fun insertLogs(logs: List<AppLogEntity>)

    @Query("SELECT * FROM app_logs ORDER BY timestamp DESC LIMIT 500")
    fun getAllLogs(): Flow<List<AppLogEntity>>

    @Query("SELECT * FROM app_logs WHERE level = :level ORDER BY timestamp DESC LIMIT 500")
    fun getLogsByLevel(level: LogLevel): Flow<List<AppLogEntity>>

    @Query("DELETE FROM app_logs")
    suspend fun deleteAllLogs()

    @Query("DELETE FROM app_logs WHERE id IN (SELECT id FROM app_logs ORDER BY timestamp ASC LIMIT :count)")
    suspend fun deleteOldestLogs(count: Int)

    @Query("SELECT COUNT(*) FROM app_logs")
    suspend fun getLogCount(): Int

    @Query("SELECT SUM(LENGTH(message) + 100) FROM app_logs") // Rough estimation of size in bytes
    suspend fun estimatedSize(): Long
}
