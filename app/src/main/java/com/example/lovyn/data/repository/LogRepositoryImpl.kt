package com.example.lovyn.data.repository

import com.example.lovyn.data.local.dao.AppLogDao
import com.example.lovyn.data.local.entity.AppLogEntity
import com.example.lovyn.data.local.entity.LogLevel
import kotlinx.coroutines.flow.Flow

class LogRepositoryImpl(private val appLogDao: AppLogDao) : ILogRepository {
    override suspend fun insertLog(level: LogLevel, tag: String, message: String, timestamp: Long) {
        appLogDao.insertLog(AppLogEntity(timestamp = timestamp, level = level, tag = tag, message = message))
    }

    override suspend fun insertLogs(logs: List<AppLogEntity>) {
        appLogDao.insertLogs(logs)
    }

    override fun getAllLogs(): Flow<List<AppLogEntity>> {
        return appLogDao.getAllLogs()
    }

    override fun getLogsByLevel(level: LogLevel): Flow<List<AppLogEntity>> {
        return appLogDao.getLogsByLevel(level)
    }

    override suspend fun deleteAllLogs() {
        appLogDao.deleteAllLogs()
    }

    override suspend fun deleteOldestLogs(count: Int) {
        appLogDao.deleteOldestLogs(count)
    }

    override suspend fun getLogCount(): Int {
        return appLogDao.getLogCount()
    }

    override suspend fun estimatedSize(): Long {
        return appLogDao.estimatedSize()
    }
}
