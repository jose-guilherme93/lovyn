package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.StatusLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StatusLogDao {
    @Insert
    suspend fun insertLog(log: StatusLogEntity)

    @Query("SELECT * FROM status_logs WHERE userId = :userId ORDER BY timestamp DESC LIMIT 1")
    fun getLatestStatus(userId: String): Flow<StatusLogEntity?>

    @Query("DELETE FROM status_logs WHERE timestamp < :threshold")
    suspend fun deleteOldLogs(threshold: Long)
}
