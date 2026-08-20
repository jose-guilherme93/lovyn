package com.example.lovyn.data.local.dao

import com.example.lovyn.data.local.entity.CallLogEntity
import com.example.lovyn.data.model.CallDirection
import com.example.lovyn.data.model.CallState
import com.example.lovyn.ui.screens.fakes.FakeCallDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CallDaoTest {
    private lateinit var dao: FakeCallDao

    @Before
    fun setup() {
        dao = FakeCallDao()
    }

    @After
    fun tearDown() {
        dao.reset()
    }

    @Test
    fun `insertCall adds call to dao`() = runTest {
        val call = CallLogEntity(
            id = "call-1",
            partnerUuid = "partner-1",
            direction = CallDirection.OUTGOING,
            state = CallState.CONNECTING,
            startedAt = 1000L
        )
        dao.insertCall(call)
        assertEquals(1, dao.currentCalls.size)
    }

    @Test
    fun `insertCall replaces existing call with same id`() = runTest {
        val call1 = CallLogEntity(
            id = "call-1", partnerUuid = "p1", direction = CallDirection.OUTGOING,
            state = CallState.CONNECTING, startedAt = 1000L
        )
        val call2 = call1.copy(state = CallState.CONNECTED)
        dao.insertCall(call1)
        dao.insertCall(call2)
        assertEquals(1, dao.currentCalls.size)
        assertEquals(CallState.CONNECTED, dao.currentCalls.first().state)
    }

    @Test
    fun `getCallHistory returns calls for specific partner ordered by date`() = runTest {
        val call1 = CallLogEntity(id = "c1", partnerUuid = "p1", direction = CallDirection.OUTGOING, state = CallState.ENDED, startedAt = 3000L)
        val call2 = CallLogEntity(id = "c2", partnerUuid = "p1", direction = CallDirection.INCOMING, state = CallState.MISSED, startedAt = 2000L)
        val call3 = CallLogEntity(id = "c3", partnerUuid = "p2", direction = CallDirection.OUTGOING, state = CallState.ENDED, startedAt = 1000L)

        dao.insertCall(call1)
        dao.insertCall(call2)
        dao.insertCall(call3)

        val history = dao.getCallHistory("p1").first()
        assertEquals(2, history.size)
        assertEquals("c1", history[0].id)
        assertEquals("c2", history[1].id)
    }

    @Test
    fun `getRecentCalls returns last 50 calls`() = runTest {
        repeat(60) { i ->
            dao.insertCall(CallLogEntity(
                id = "c$i", partnerUuid = "p1", direction = CallDirection.OUTGOING,
                state = CallState.ENDED, startedAt = i.toLong()
            ))
        }
        val recent = dao.getRecentCalls().first()
        assertEquals(50, recent.size)
    }

    @Test
    fun `updateCallEnd sets state endedAt duration and recordingPath`() = runTest {
        dao.insertCall(CallLogEntity(
            id = "call-1", partnerUuid = "p1", direction = CallDirection.OUTGOING,
            state = CallState.CONNECTING, startedAt = 1000L
        ))
        dao.updateCallEnd("call-1", CallState.ENDED, 5000L, 4, "/path/rec.aac")

        val updated = dao.currentCalls.first()
        assertEquals(CallState.ENDED, updated.state)
        assertEquals(5000L, updated.endedAt)
        assertEquals(4, updated.durationSeconds)
        assertEquals("/path/rec.aac", updated.recordingFilePath)
    }

    @Test
    fun `updateCallState changes state only`() = runTest {
        dao.insertCall(CallLogEntity(
            id = "call-1", partnerUuid = "p1", direction = CallDirection.OUTGOING,
            state = CallState.CONNECTING, startedAt = 1000L
        ))
        dao.updateCallState("call-1", CallState.CONNECTED)
        assertEquals(CallState.CONNECTED, dao.currentCalls.first().state)
    }

    @Test
    fun `updateCallState on nonexistent call does nothing`() = runTest {
        dao.updateCallState("nonexistent", CallState.ENDED)
        assertTrue(dao.currentCalls.isEmpty())
    }

    @Test
    fun `deleteCall removes call from dao`() = runTest {
        val call = CallLogEntity(id = "c1", partnerUuid = "p1", direction = CallDirection.OUTGOING, state = CallState.ENDED, startedAt = 1000L)
        dao.insertCall(call)
        dao.deleteCall(call)
        assertTrue(dao.currentCalls.isEmpty())
    }

    @Test
    fun `deleteCallById removes call by id`() = runTest {
        dao.insertCall(CallLogEntity(id = "c1", partnerUuid = "p1", direction = CallDirection.OUTGOING, state = CallState.ENDED, startedAt = 1000L))
        dao.deleteCallById("c1")
        assertTrue(dao.currentCalls.isEmpty())
    }

    @Test
    fun `getCallHistory returns empty list for unknown partner`() = runTest {
        val history = dao.getCallHistory("unknown").first()
        assertTrue(history.isEmpty())
    }
}
