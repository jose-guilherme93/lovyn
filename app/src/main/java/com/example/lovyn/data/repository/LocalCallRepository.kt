package com.example.lovyn.data.repository

import android.content.Context
import com.example.lovyn.data.local.entity.CallLogEntity
import com.example.lovyn.data.local.dao.CallDao
import kotlinx.coroutines.flow.Flow
import java.io.File

class LocalCallRepository(private val callDao: CallDao, private val context: Context) {
    fun getCallHistory(partnerUuid: String): Flow<List<CallLogEntity>> =
        callDao.getCallHistory(partnerUuid)

    suspend fun deleteCall(call: CallLogEntity) {
        call.recordingFilePath?.let { path ->
            try {
                val file = File(path)
                if (file.exists()) file.delete()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        callDao.deleteCall(call)
    }

    suspend fun deleteCallById(callId: String) {
        callDao.deleteCallById(callId)
    }
}
