package com.example.lovyn.data.repository

import android.content.Context
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.dao.CallDao
import com.example.lovyn.data.local.dao.FeedPostDao
import com.example.lovyn.data.local.dao.MessageDao
import com.example.lovyn.data.local.entity.CallLogEntity
import com.example.lovyn.data.local.entity.FeedPostEntity
import com.example.lovyn.data.local.entity.MessageEntity
import com.example.lovyn.data.model.CallDirection
import com.example.lovyn.data.model.CallState
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class MockDataProviderTest {
    private lateinit var context: Context
    private lateinit var messageDao: MessageDao
    private lateinit var feedPostDao: FeedPostDao
    private lateinit var callDao: CallDao
    private lateinit var provider: MockDataProvider

    @Before
    fun setup() {
        mockkStatic(android.util.Log::class)
        every { android.util.Log.e(any(), any()) } returns 0
        every { android.util.Log.e(any(), any(), any()) } returns 0

        context = mockk(relaxed = true)
        every { context.applicationContext } returns context

        messageDao = mockk(relaxed = true)
        feedPostDao = mockk(relaxed = true)
        callDao = mockk(relaxed = true)

        val mockDatabase = mockk<com.example.lovyn.data.local.AppDatabase>(relaxed = true)
        every { mockDatabase.messageDao() } returns messageDao
        every { mockDatabase.feedPostDao() } returns feedPostDao
        every { mockDatabase.callDao() } returns callDao

        mockkObject(DatabaseProvider)
        every { DatabaseProvider.getDatabase(any()) } returns mockDatabase

        provider = MockDataProvider(context)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `populateMockData inserts messages`() = runTest {
        provider.populateMockData()
        coVerify(exactly = 3) { messageDao.insertMessage(any()) }
    }

    @Test
    fun `populateMockData inserts feed posts`() = runTest {
        provider.populateMockData()
        coVerify(exactly = 2) { feedPostDao.insertPost(any()) }
    }

    @Test
    fun `populateMockData inserts call logs`() = runTest {
        provider.populateMockData()
        coVerify(exactly = 3) { callDao.insertCall(any()) }
    }

    @Test
    fun `populateMockData messages have debug partner uuid as sender`() = runTest {
        provider.populateMockData()
        coVerify {
            messageDao.insertMessage(match { it.senderId == MockDataProvider.DEBUG_PARTNER_UUID })
        }
    }

    @Test
    fun `populateMockData feed posts have debug partner uuid as authorUuid`() = runTest {
        provider.populateMockData()
        coVerify {
            feedPostDao.insertPost(match { it.authorUuid == MockDataProvider.DEBUG_PARTNER_UUID })
        }
    }

    @Test
    fun `populateMockData call logs have debug partner uuid`() = runTest {
        provider.populateMockData()
        coVerify {
            callDao.insertCall(match { it.partnerUuid == MockDataProvider.DEBUG_PARTNER_UUID })
        }
    }

    @Test
    fun `clearMockData deletes all messages`() = runTest {
        provider.clearMockData()
        coVerify { messageDao.deleteAll() }
    }

    @Test
    fun `clearMockData deletes all feed posts`() = runTest {
        provider.clearMockData()
        coVerify { feedPostDao.deleteAll() }
    }

    @Test
    fun `clearMockData deletes all call logs`() = runTest {
        provider.clearMockData()
        coVerify { callDao.deleteAll() }
    }

    @Test
    fun `debug partner uuid is defined`() {
        assertEquals("debug-partner-uuid", MockDataProvider.DEBUG_PARTNER_UUID)
    }
}
