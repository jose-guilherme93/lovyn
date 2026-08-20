package com.example.lovyn.data.local.dao

import com.example.lovyn.data.local.entity.OutgoingQueueItemEntity
import com.example.lovyn.ui.screens.fakes.FakeOutgoingQueueDao
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class OutgoingQueueDaoTest {
    private lateinit var dao: FakeOutgoingQueueDao

    @Before
    fun setup() {
        dao = FakeOutgoingQueueDao()
    }

    @After
    fun tearDown() {
        dao.reset()
    }

    @Test
    fun `insert and getById`() = runTest {
        val item = OutgoingQueueItemEntity(
            id = "1", messageId = "msg1", contentType = "TEXT",
            payloadJson = "{}", maxAttempts = 10
        )
        dao.insert(item)
        val retrieved = dao.getById("1")
        assertNotNull(retrieved)
        assertEquals("msg1", retrieved?.messageId)
    }

    @Test
    fun `recordAttempt updates status and increments count`() = runTest {
        val item = OutgoingQueueItemEntity(
            id = "1", messageId = "msg1", contentType = "TEXT",
            payloadJson = "{}", maxAttempts = 10
        )
        dao.insert(item)
        dao.recordAttempt("1", "SENDING", now = 1000L)
        
        val updated = dao.getById("1")
        assertEquals("SENDING", updated?.status)
        assertEquals(1, updated?.attemptCount)
        assertEquals(1000L, updated?.lastAttemptAt)
    }

    @Test
    fun `getPendingQueueItems returns only pending items ordered by date`() = runTest {
        dao.insert(OutgoingQueueItemEntity(id = "1", messageId = "m1", contentType = "T", payloadJson = "{}", maxAttempts = 5, createdAt = 200, status = "QUEUED"))
        dao.insert(OutgoingQueueItemEntity(id = "2", messageId = "m2", contentType = "T", payloadJson = "{}", maxAttempts = 5, createdAt = 100, status = "SENDING"))
        dao.insert(OutgoingQueueItemEntity(id = "3", messageId = "m3", contentType = "T", payloadJson = "{}", maxAttempts = 5, createdAt = 300, status = "DELIVERED"))
        
        val pending = dao.getPendingQueueItems()
        assertEquals(2, pending.size)
        assertEquals("2", pending[0].id)
        assertEquals("1", pending[1].id)
    }
}
