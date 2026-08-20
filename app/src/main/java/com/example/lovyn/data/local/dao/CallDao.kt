package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.CallLogEntity
import com.example.lovyn.data.model.CallState
import kotlinx.coroutines.flow.Flow

@Dao
interface CallDao {
    @Query("SELECT * FROM call_log WHERE partnerUuid = :partnerUuid ORDER BY startedAt DESC")
    fun getCallHistory(partnerUuid: String): Flow<List<CallLogEntity>>

    @Query("SELECT * FROM call_log ORDER BY startedAt DESC LIMIT 50")
    fun getRecentCalls(): Flow<List<CallLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCall(call: CallLogEntity)

    @Query("UPDATE call_log SET state = :state, endedAt = :endedAt, durationSeconds = :duration, recordingFilePath = :recordingPath WHERE id = :callId")
    suspend fun updateCallEnd(callId: String, state: CallState, endedAt: Long, duration: Int, recordingPath: String?)

    @Query("UPDATE call_log SET state = :state WHERE id = :callId")
    suspend fun updateCallState(callId: String, state: CallState)

    @Delete
    suspend fun deleteCall(call: CallLogEntity)

    @Query("DELETE FROM call_log WHERE id = :callId")
    suspend fun deleteCallById(callId: String)

    @Query("DELETE FROM call_log")
    suspend fun deleteAll()
}
