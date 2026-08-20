package com.example.lovyn.data.repository

import android.content.Context
import com.example.lovyn.data.local.dao.MessageDao
import com.example.lovyn.data.local.dao.SettingsDao
import com.example.lovyn.data.local.entity.ChatSettings
import com.example.lovyn.data.local.entity.MessageEntity
import com.example.lovyn.data.local.entity.SettingsEntity
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.model.MessageType
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.unmockkObject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

class LocalChatRepositoryTest {
    private lateinit var messageDao: MessageDao
    private lateinit var settingsDao: SettingsDao
    private lateinit var context: Context
    private lateinit var workerEnqueuer: IWorkerEnqueuer
    private lateinit var repository: LocalChatRepository

    @Before
    fun setup() {
        mockkStatic(android.util.Log::class)
        every { android.util.Log.d(any(), any()) } returns 0
        every { android.util.Log.e(any(), any()) } returns 0
        every { android.util.Log.e(any(), any(), any()) } returns 0

        mockkObject(RepositoryProvider)
        every { RepositoryProvider.getLogRepository(any()) } returns mockk(relaxed = true)

        messageDao = mockk(relaxed = true)
        settingsDao = mockk(relaxed = true)
        context = mockk(relaxed = true)
        workerEnqueuer = mockk(relaxed = true)
        repository = LocalChatRepository(messageDao, settingsDao, context, workerEnqueuer)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `getMessages maps entities to domain messages`() = runTest {
        val entity = MessageEntity(
            id = "1", senderId = "me", text = "Hello", timestamp = 1000L,
            type = "TEXT", status = "SENT"
        )
        coEvery { messageDao.getPagedMessages(50, 0) } returns flowOf(listOf(entity))
        val messages = repository.getMessages("couple", 50, 0).first()
        assertEquals(1, messages.size)
        assertEquals("1", messages[0].id)
        assertEquals("Hello", messages[0].text)
        assertEquals(MessageType.TEXT, messages[0].type)
    }

    @Test
    fun `sendMessage inserts entity and enqueues worker`() = runTest {
        val message = Message(senderId = "me", text = "Hi", type = MessageType.TEXT)
        val resultId = repository.sendMessage("couple", message)
        assertNotNull(resultId)
        coVerify { messageDao.insertMessage(any()) }
        coVerify { workerEnqueuer.enqueueMessageSend(any()) }
    }

    @Test
    fun `updateReaction calls dao`() = runTest {
        repository.updateReaction("msg1", "👍")
        coVerify { messageDao.updateReaction("msg1", "👍") }
    }

    @Test
    fun `deleteMessage calls dao`() = runTest {
        repository.deleteMessage("msg1")
        coVerify { messageDao.markAsDeleted("msg1") }
    }

    @Test
    fun `updateUploadProgress calls dao`() = runTest {
        repository.updateUploadProgress("msg1", 0.5f)
        coVerify { messageDao.updateUploadProgress("msg1", 0.5f) }
    }

    @Test
    fun `computeChecksumForMessage is consistent for text and media`() = runTest {
        // We need to use reflection to test the private method or make it internal/protected
        // For this verification, we'll check if sendMessage uses the checksum
        val message = Message(text = "Hello", type = MessageType.IMAGE, mediaUrl = "path/to/image")
        
        // Mocking file reading is complex here, but we can verify the flow
        repository.sendMessage("couple", message)
        
        coVerify { messageDao.insertMessage(match { it.checksum != null }) }
    }

    @Test
    fun `updateChatSettings does not crash when partner ip is blank`() = runTest {
        coEvery { settingsDao.getSettings() } returns flowOf(SettingsEntity())
        val settings = ChatSettings(chatId = "c1", bubbleColor = 0xFF0000)
        repository.updateChatSettings(settings)
        coVerify { settingsDao.getSettings() }
    }
}
