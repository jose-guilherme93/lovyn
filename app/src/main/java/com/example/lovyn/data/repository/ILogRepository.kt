package com.example.lovyn.data.repository

import com.example.lovyn.data.local.entity.AppLogEntity
import com.example.lovyn.data.local.entity.LogLevel
import kotlinx.coroutines.flow.Flow

interface ILogRepository {
    suspend fun insertLog(level: LogLevel, tag: String, message: String, timestamp: Long = System.currentTimeMillis())
    suspend fun insertLogs(logs: List<AppLogEntity>)
    fun getAllLogs(): Flow<List<AppLogEntity>>
    fun getLogsByLevel(level: LogLevel): Flow<List<AppLogEntity>>
    suspend fun deleteAllLogs()
    suspend fun deleteOldestLogs(count: Int)
    suspend fun getLogCount(): Int
    suspend fun estimatedSize(): Long
}
