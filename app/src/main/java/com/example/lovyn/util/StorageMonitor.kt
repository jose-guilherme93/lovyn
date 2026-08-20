package com.example.lovyn.util

import android.content.Context
import android.os.StatFs
import com.example.lovyn.data.local.dao.OutgoingQueueDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class StorageSnapshot(
    val totalBytes: Long,           // Total storage available to the app
    val freeBytes: Long,            // Current free bytes in app storage
    val queueBytes: Long,           // Bytes used by the offline queue
    val usagePercent: Float,        // (totalBytes - freeBytes) / totalBytes * 100
    val isBlocked: Boolean          // true when usagePercent >= 90
)

class StorageMonitor(
    private val context: Context,
    private val outgoingQueueDao: OutgoingQueueDao
) {

    suspend fun getStorageSnapshot(): StorageSnapshot = withContext(Dispatchers.IO) {
        val stat = StatFs(context.filesDir.absolutePath)
        val freeBytes = stat.availableBytes
        val totalBytes = stat.totalBytes
        val queueBytes = outgoingQueueDao.getTotalQueuedBytes() ?: 0L
        
        val usedBytes = totalBytes - freeBytes
        val usagePercent = if (totalBytes > 0) (usedBytes.toFloat() / totalBytes.toFloat()) * 100f else 0f
        
        StorageSnapshot(
            totalBytes = totalBytes,
            freeBytes = freeBytes,
            queueBytes = queueBytes,
            usagePercent = usagePercent,
            isBlocked = usagePercent >= 90f
        )
    }
}
