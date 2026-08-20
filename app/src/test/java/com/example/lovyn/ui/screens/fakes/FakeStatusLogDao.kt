package com.example.lovyn.ui.screens.fakes

import com.example.lovyn.data.local.dao.StatusLogDao
import com.example.lovyn.data.local.entity.StatusLogEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeStatusLogDao : StatusLogDao {

    private val _logs = MutableStateFlow<List<StatusLogEntity>>(emptyList())

    override suspend fun insertLog(log: StatusLogEntity) {
        val id = if (log.id == 0L) (_logs.value.maxOfOrNull { it.id } ?: 0) + 1 else log.id
        _logs.value = _logs.value + log.copy(id = id)
    }

    override fun getAllLogs(): Flow<List<StatusLogEntity>> = _logs

    override suspend fun deleteAllLogs() {
        _logs.value = emptyList()
    }

    override suspend fun deleteOldLogs(time: Long) {
        _logs.value = _logs.value.filter { it.timestamp >= time }
    }

    override fun getLatestStatus(userId: String): Flow<StatusLogEntity?> {
        return _logs.map { logs ->
            logs.filter { it.userId == userId }
                .maxByOrNull { it.timestamp }
        }
    }

    override fun getLogsForUser(userId: String): Flow<List<StatusLogEntity>> {
        return _logs.map { logs -> logs.filter { it.userId == userId } }
    }

    override suspend fun getLogsForUserSync(userId: String, since: Long): List<StatusLogEntity> {
        return _logs.value.filter { it.userId == userId && it.timestamp >= since }
    }

    override suspend fun getLogsInRange(userId: String, start: Long, end: Long): List<StatusLogEntity> {
        return _logs.value.filter { it.userId == userId && it.timestamp in start until end }
    }

    fun reset() {
        _logs.value = emptyList()
    }

    val allLogs: List<StatusLogEntity> get() = _logs.value
}
