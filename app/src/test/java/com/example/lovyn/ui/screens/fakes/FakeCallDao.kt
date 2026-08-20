package com.example.lovyn.ui.screens.fakes

import com.example.lovyn.data.local.dao.CallDao
import com.example.lovyn.data.local.entity.CallLogEntity
import com.example.lovyn.data.model.CallState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeCallDao : CallDao {

    private val _calls = MutableStateFlow<List<CallLogEntity>>(emptyList())

    override fun getCallHistory(partnerUuid: String): Flow<List<CallLogEntity>> {
        return _calls.map { list ->
            list.filter { it.partnerUuid == partnerUuid }
                .sortedByDescending { it.startedAt }
        }
    }

    override fun getRecentCalls(): Flow<List<CallLogEntity>> {
        return _calls.map { list ->
            list.sortedByDescending { it.startedAt }.take(50)
        }
    }

    override suspend fun insertCall(call: CallLogEntity) {
        _calls.value = _calls.value.filter { it.id != call.id } + call
    }

    override suspend fun updateCallEnd(callId: String, state: CallState, endedAt: Long, duration: Int, recordingPath: String?) {
        _calls.value = _calls.value.map {
            if (it.id == callId) it.copy(
                state = state,
                endedAt = endedAt,
                durationSeconds = duration,
                recordingFilePath = recordingPath
            ) else it
        }
    }

    override suspend fun updateCallState(callId: String, state: CallState) {
        _calls.value = _calls.value.map {
            if (it.id == callId) it.copy(state = state) else it
        }
    }

    override suspend fun deleteCall(call: CallLogEntity) {
        _calls.value = _calls.value.filter { it.id != call.id }
    }

    override suspend fun deleteCallById(callId: String) {
        _calls.value = _calls.value.filter { it.id != callId }
    }

    override suspend fun deleteAll() {
        _calls.value = emptyList()
    }

    fun reset() {
        _calls.value = emptyList()
    }

    val currentCalls: List<CallLogEntity> get() = _calls.value
}
