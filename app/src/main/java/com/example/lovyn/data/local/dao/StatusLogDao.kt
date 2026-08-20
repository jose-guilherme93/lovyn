package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.StatusLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StatusLogDao {
    @Insert
    suspend fun insertLog(log: StatusLogEntity)

    @Query("SELECT * FROM status_logs ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<StatusLogEntity>>

    @Query("DELETE FROM status_logs")
    suspend fun deleteAllLogs()

    @Query("DELETE FROM status_logs WHERE timestamp < :time")
    suspend fun deleteOldLogs(time: Long)

    @Query("SELECT * FROM status_logs WHERE userId = :userId ORDER BY timestamp DESC LIMIT 1")
    fun getLatestStatus(userId: String): Flow<StatusLogEntity?>

    @Query("SELECT * FROM status_logs WHERE userId = :userId ORDER BY timestamp DESC")
    fun getLogsForUser(userId: String): Flow<List<StatusLogEntity>>

    @Query("SELECT * FROM status_logs WHERE userId = :userId AND timestamp >= :since ORDER BY timestamp ASC")
    suspend fun getLogsForUserSync(userId: String, since: Long): List<StatusLogEntity>

    @Query("SELECT * FROM status_logs WHERE userId = :userId AND timestamp BETWEEN :start AND :end ORDER BY timestamp ASC")
    suspend fun getLogsInRange(userId: String, start: Long, end: Long): List<StatusLogEntity>
}
