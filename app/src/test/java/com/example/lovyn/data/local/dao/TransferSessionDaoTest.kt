package com.example.lovyn.data.local.dao

import com.example.lovyn.data.local.entity.TransferSessionEntity
import com.example.lovyn.ui.screens.fakes.FakeTransferSessionDao
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class TransferSessionDaoTest {
    private lateinit var dao: FakeTransferSessionDao

    @Before
    fun setup() {
        dao = FakeTransferSessionDao()
    }

    @After
    fun tearDown() {
        dao.reset()
    }

    @Test
    fun `insert and getActiveSession`() = runTest {
        val session = TransferSessionEntity(
            id = "s1", messageId = "m1", fileId = "f1",
            totalSize = 1000, checksum = "abc", chunkChecksums = "[]"
        )
        dao.insert(session)
        val active = dao.getActiveSession("m1")
        assertNotNull(active)
        assertEquals("s1", active?.id)
    }

    @Test
    fun `updateProgress updates bytes and chunk`() = runTest {
        val session = TransferSessionEntity(
            id = "s1", messageId = "m1", fileId = "f1",
            totalSize = 1000, checksum = "abc", chunkChecksums = "[]"
        )
        dao.insert(session)
        dao.updateProgress("s1", 500, 1, now = 2000L)
        
        val updated = dao.sessions["s1"]
        assertEquals(500L, updated?.bytesTransferred)
        assertEquals(1, updated?.lastVerifiedChunk)
        assertEquals(2000L, updated?.updatedAt)
    }
}
