package com.example.lovyn.data.repository

import android.content.Context
import com.example.lovyn.data.local.dao.CallDao
import com.example.lovyn.data.local.entity.CallLogEntity
import com.example.lovyn.data.model.CallDirection
import com.example.lovyn.data.model.CallState
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class LocalCallRepositoryTest {
    private lateinit var callDao: CallDao
    private lateinit var context: Context
    private lateinit var repository: LocalCallRepository

    @Before
    fun setup() {
        mockkStatic(android.util.Log::class)
        every { android.util.Log.e(any(), any()) } returns 0
        every { android.util.Log.e(any(), any(), any()) } returns 0

        callDao = mockk(relaxed = true)
        context = mockk(relaxed = true)
        repository = LocalCallRepository(callDao, context)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `getCallHistory delegates to dao`() = runTest {
        val calls = listOf(
            CallLogEntity(id = "c1", partnerUuid = "p1", direction = CallDirection.OUTGOING, state = CallState.ENDED, startedAt = 1000L)
        )
        every { callDao.getCallHistory("p1") } returns flowOf(calls)

        val result = repository.getCallHistory("p1").first()
        assertEquals(1, result.size)
        assertEquals("c1", result[0].id)
    }

    @Test
    fun `deleteCall deletes audio file and then dao entry`() = runTest {
        val tempFile = File.createTempFile("recording", ".aac")
        tempFile.writeText("test audio data")
        val call = CallLogEntity(
            id = "c1", partnerUuid = "p1", direction = CallDirection.OUTGOING,
            state = CallState.ENDED, startedAt = 1000L, recordingFilePath = tempFile.absolutePath
        )

        repository.deleteCall(call)

        assertTrue(!tempFile.exists())
        coVerify { callDao.deleteCall(call) }
    }

    @Test
    fun `deleteCall handles null recordingFilePath`() = runTest {
        val call = CallLogEntity(
            id = "c1", partnerUuid = "p1", direction = CallDirection.OUTGOING,
            state = CallState.ENDED, startedAt = 1000L, recordingFilePath = null
        )

        repository.deleteCall(call)
        coVerify { callDao.deleteCall(call) }
    }

    @Test
    fun `deleteCall handles nonexistent recording file`() = runTest {
        val call = CallLogEntity(
            id = "c1", partnerUuid = "p1", direction = CallDirection.OUTGOING,
            state = CallState.ENDED, startedAt = 1000L, recordingFilePath = "/nonexistent/path.aac"
        )

        repository.deleteCall(call)
        coVerify { callDao.deleteCall(call) }
    }

    @Test
    fun `deleteCallById delegates to dao`() = runTest {
        repository.deleteCallById("c1")
        coVerify { callDao.deleteCallById("c1") }
    }
}
