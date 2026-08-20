package com.example.lovyn.ui.screens.fakes

import com.example.lovyn.data.local.dao.TransferSessionDao
import com.example.lovyn.data.local.entity.TransferSessionEntity

class FakeTransferSessionDao : TransferSessionDao {
    val sessions = mutableMapOf<String, TransferSessionEntity>()

    override suspend fun insert(session: TransferSessionEntity) {
        sessions[session.id] = session
    }

    override suspend fun update(session: TransferSessionEntity) {
        sessions[session.id] = session
    }

    override suspend fun getActiveSession(messageId: String): TransferSessionEntity? {
        return sessions.values.find { it.messageId == messageId && it.state == "IN_PROGRESS" }
    }

    override suspend fun getById(id: String): TransferSessionEntity? {
        return sessions[id]
    }

    override suspend fun updateProgress(id: String, bytes: Long, chunk: Int, now: Long) {
        val session = sessions[id]
        if (session != null) {
            sessions[id] = session.copy(
                bytesTransferred = bytes,
                lastVerifiedChunk = chunk,
                updatedAt = now
            )
        }
    }

    override suspend fun cleanOldSessions(threshold: Long) {
        val toRemove = sessions.filter { 
            it.value.state == "COMPLETED" || (it.value.state == "FAILED" && it.value.updatedAt < threshold) 
        }.keys
        toRemove.forEach { sessions.remove(it) }
    }

    fun reset() {
        sessions.clear()
    }
}
