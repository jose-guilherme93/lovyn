package com.example.lovyn.ui.screens.fakes

import com.example.lovyn.data.local.dao.OutgoingQueueDao
import com.example.lovyn.data.local.entity.OutgoingQueueItemEntity

class FakeOutgoingQueueDao : OutgoingQueueDao {
    val items = mutableMapOf<String, OutgoingQueueItemEntity>()

    override suspend fun insert(item: OutgoingQueueItemEntity) {
        items[item.id] = item
    }

    override suspend fun update(item: OutgoingQueueItemEntity) {
        items[item.id] = item
    }

    override suspend fun getById(id: String): OutgoingQueueItemEntity? {
        return items[id]
    }

    override suspend fun recordAttempt(id: String, status: String, now: Long, error: String?) {
        val item = items[id]
        if (item != null) {
            items[id] = item.copy(
                status = status,
                lastAttemptAt = now,
                attemptCount = item.attemptCount + 1,
                lastError = error
            )
        }
    }

    override suspend fun getTotalQueuedBytes(): Long? {
        return items.values
            .filter { it.status == "QUEUED" || it.status == "SENDING" }
            .sumOf { it.mediaOriginalSize ?: 0L }
            .takeIf { it > 0 }
    }

    override suspend fun getPendingQueueItems(): List<OutgoingQueueItemEntity> {
        return items.values
            .filter { it.status == "QUEUED" || it.status == "SENDING" }
            .sortedBy { it.createdAt }
    }

    override suspend fun getQueueDepth(): Int {
        return items.values.count { it.status != "DELIVERED" && it.status != "FAILED" }
    }

    override suspend fun getRecentlyFailedItems(since: Long): List<OutgoingQueueItemEntity> {
        return items.values.filter { it.status == "FAILED" && (it.lastAttemptAt ?: 0L) > since }
    }

    override suspend fun cleanDeliveredItems(threshold: Long) {
        val toRemove = items.filter { it.value.status == "DELIVERED" && it.value.createdAt < threshold }.keys
        toRemove.forEach { items.remove(it) }
    }

    fun reset() {
        items.clear()
    }
}
