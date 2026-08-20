package com.example.lovyn.data.repository

import android.content.Context
import com.example.lovyn.data.local.dao.OutgoingQueueDao
import com.example.lovyn.data.local.dao.TransferSessionDao
import com.example.lovyn.data.local.entity.OutgoingQueueItemEntity
import com.example.lovyn.util.StorageMonitor
import com.example.lovyn.util.StorageSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

// Removing Hilt annotations for manual DI consistency
class OfflineDeliveryRepository(
    private val context: Context,
    private val outgoingQueueDao: OutgoingQueueDao,
    private val transferSessionDao: TransferSessionDao,
    private val storageMonitor: StorageMonitor
) {
    suspend fun enqueueMessage(item: OutgoingQueueItemEntity) {
        val snapshot = storageMonitor.getStorageSnapshot()
        if (snapshot.isBlocked) {
            throw IllegalStateException("Storage threshold exceeded (90%). Cannot enqueue new messages.")
        }
        outgoingQueueDao.insert(item)
    }

    suspend fun updateQueueStatus(id: String, status: String, error: String? = null) {
        outgoingQueueDao.recordAttempt(id, status, System.currentTimeMillis(), error)
    }

    suspend fun getPendingItems(): List<OutgoingQueueItemEntity> {
        return outgoingQueueDao.getPendingQueueItems()
    }

    fun getStorageStatus(): Flow<StorageSnapshot> = flow {
        while(true) {
            emit(storageMonitor.getStorageSnapshot())
            kotlinx.coroutines.delay(10000)
        }
    }
    
    suspend fun getTotalQueuedBytes(): Long {
        return outgoingQueueDao.getTotalQueuedBytes() ?: 0L
    }
}
