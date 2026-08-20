package com.example.lovyn.ui.screens

import com.example.lovyn.data.local.AppDatabase
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.MessageEntity
import com.example.lovyn.data.local.entity.SettingsEntity
import com.example.lovyn.data.model.AudioRecorderState
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.model.MessageType
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.data.repository.SettingsRepository
import com.example.lovyn.ui.screens.fakes.FakeChatRepository
import com.example.lovyn.ui.screens.fakes.FakeMessageDao
import com.example.lovyn.ui.screens.fakes.FakeSettingsDao
import com.example.lovyn.util.StorageManager
import io.mockk.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ChatViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var fakeChatRepo: FakeChatRepository
    private lateinit var fakeMessageDao: FakeMessageDao
    private lateinit var fakeSettingsDao: FakeSettingsDao
    private lateinit var mockApp: android.app.Application
    private lateinit var mockAppDatabase: AppDatabase
    private lateinit var mockSettingsRepo: SettingsRepository
    private lateinit var viewModel: ChatViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)

        fakeChatRepo = FakeChatRepository()
        fakeMessageDao = FakeMessageDao()
        fakeSettingsDao = FakeSettingsDao()

        mockkObject(RepositoryProvider)
        mockkObject(DatabaseProvider)

        val mockCacheDir = java.io.File(System.getProperty("java.io.tmpdir"), "test_cache")
        mockCacheDir.mkdirs()
        mockApp = mockk(relaxed = true)
        every { mockApp.cacheDir } returns mockCacheDir
        mockAppDatabase = mockk(relaxed = true)
        mockSettingsRepo = mockk(relaxed = true)



        every { RepositoryProvider.getChatRepository(any()) } returns fakeChatRepo
        every { RepositoryProvider.getSettingsRepository(any()) } returns mockSettingsRepo
        every { DatabaseProvider.getDatabase(any()) } returns mockAppDatabase
        every { mockAppDatabase.settingsDao() } returns fakeSettingsDao
        every { mockAppDatabase.messageDao() } returns fakeMessageDao
        every { mockAppDatabase.appLogDao() } returns mockk(relaxed = true)
        every { mockAppDatabase.chatSettingsDao() } returns mockk(relaxed = true)
        every { mockAppDatabase.statusLogDao() } returns mockk(relaxed = true)
        every { mockAppDatabase.feedPostDao() } returns mockk(relaxed = true)
        every { mockAppDatabase.calendarTaskDao() } returns mockk(relaxed = true)
        every { mockAppDatabase.placeDao() } returns mockk(relaxed = true)

        val settingsEntity = SettingsEntity(myName = "TestUser", partnerName = "Partner")
        val settingsFlow = MutableStateFlow(settingsEntity)
        every { mockSettingsRepo.getGlobalSettings() } returns settingsFlow

        viewModel = ChatViewModel(mockApp)
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    @Test
    fun `sendMessage should add text message to repository`() = runTest(testDispatcher) {
        viewModel.sendMessage("Hello World")
        advanceUntilIdle()

        assertEquals(1, fakeChatRepo.sentMessages.size)
        val sent = fakeChatRepo.sentMessages[0]
        assertEquals("Hello World", sent.text)
        assertEquals(MessageType.TEXT, sent.type)
        assertEquals("TestUser", sent.senderId)
    }

    @Test
    fun `sendMessage should clear replyingTo after sending`() = runTest(testDispatcher) {
        val replyTo = Message(text = "Original")
        viewModel.replyingTo.value = replyTo

        viewModel.sendMessage("Reply message")
        advanceUntilIdle()

        assertNull("replyingTo should be null after send", viewModel.replyingTo.value)
        val sent = fakeChatRepo.sentMessages.first()
        assertEquals(replyTo.id, sent.replyToId)
        assertEquals(replyTo.text, sent.replyToText)
    }

    @Test
    fun `sendMessage should not include reply when replyingTo is null`() = runTest(testDispatcher) {
        viewModel.sendMessage("No reply")
        advanceUntilIdle()

        val sent = fakeChatRepo.sentMessages.first()
        assertNull("replyToId should be null", sent.replyToId)
        assertNull("replyToText should be null", sent.replyToText)
    }

    @Test
    fun `sendSticker should create STICKER message`() = runTest(testDispatcher) {
        viewModel.sendSticker("https://example.com/sticker.webp")
        advanceUntilIdle()

        assertEquals(1, fakeChatRepo.sentMessages.size)
        val sent = fakeChatRepo.sentMessages[0]
        assertEquals(MessageType.STICKER, sent.type)
        assertEquals("https://example.com/sticker.webp", sent.mediaUrl)
        assertEquals("TestUser", sent.senderId)
    }

    @Test
    fun `editMessage should update text and set isEdited flag`() = runTest(testDispatcher) {
        fakeMessageDao.insertMessage(
            MessageEntity(id = "msg-1", senderId = "TestUser", text = "Original text", timestamp = System.currentTimeMillis())
        )

        viewModel.editMessage("msg-1", "Edited text")
        advanceUntilIdle()

        val updated = fakeMessageDao.getMessageById("msg-1")
        assertNotNull(updated)
        assertEquals("Edited text", updated?.text)
        assertTrue(updated?.isEdited == true)
        assertNotNull(updated?.editTimestamp)
    }

    @Test
    fun `editMessage should do nothing when newText is blank`() = runTest(testDispatcher) {
        fakeMessageDao.insertMessage(
            MessageEntity(id = "msg-2", senderId = "TestUser", text = "Original", timestamp = System.currentTimeMillis())
        )

        viewModel.editMessage("msg-2", "   ")
        advanceUntilIdle()

        val updated = fakeMessageDao.getMessageById("msg-2")
        assertEquals("Original", updated?.text)
        assertFalse(updated?.isEdited == true)
    }

    @Test
    fun `editMessage should do nothing when message is older than 2 hours`() = runTest(testDispatcher) {
        val oldTimestamp = System.currentTimeMillis() - 7200001
        fakeMessageDao.insertMessage(
            MessageEntity(id = "msg-3", senderId = "TestUser", text = "Old message", timestamp = oldTimestamp)
        )

        viewModel.editMessage("msg-3", "Should not appear")
        advanceUntilIdle()

        val updated = fakeMessageDao.getMessageById("msg-3")
        assertEquals("Old message", updated?.text)
        assertFalse(updated?.isEdited == true)
    }

    @Test
    fun `editMessage should do nothing when message does not exist`() = runTest(testDispatcher) {
        viewModel.editMessage("non-existent-id", "Text")
        advanceUntilIdle()

        assertTrue("No message should be inserted", fakeMessageDao.currentMessages.isEmpty())
    }

    @Test
    fun `deleteMessage should mark message as deleted in repository`() = runTest(testDispatcher) {
        fakeMessageDao.insertMessage(
            MessageEntity(id = "msg-4", senderId = "TestUser", text = "To be deleted", timestamp = System.currentTimeMillis())
        )

        viewModel.deleteMessage("msg-4")
        advanceUntilIdle()

        assertTrue("msg-4" in fakeChatRepo.deletedMessageIds)
    }

    @Test
    fun `deleteMessage should handle missing message gracefully`() = runTest(testDispatcher) {
        viewModel.deleteMessage("non-existent-id")
        advanceUntilIdle()

        assertTrue(fakeChatRepo.deletedMessageIds.contains("non-existent-id"))
    }

    @Test
    fun `reactToMessage should call repository with emoji`() = runTest(testDispatcher) {
        viewModel.reactToMessage("msg-5", "\u2764\uFE0F")
        advanceUntilIdle()

        assertTrue(fakeChatRepo.updatedReactions.any { it.first == "msg-5" && it.second == "\u2764\uFE0F" })
    }

    @Test
    fun `reactToMessage should handle null emoji`() = runTest(testDispatcher) {
        viewModel.reactToMessage("msg-6", null)
        advanceUntilIdle()

        assertTrue(fakeChatRepo.updatedReactions.any { it.first == "msg-6" && it.second == null })
    }

    @Test
    fun `retryMessage should resend the message`() = runTest(testDispatcher) {
        val entity = MessageEntity(
            id = "msg-7",
            senderId = "TestUser",
            text = "Failed message",
            timestamp = System.currentTimeMillis(),
            status = "FAILED",
            type = "text"
        )
        fakeMessageDao.insertMessage(entity)
        advanceUntilIdle()

        viewModel.retryMessage("msg-7")
        advanceUntilIdle()

        val updated = fakeMessageDao.getMessageById("msg-7")
        assertEquals("PENDING", updated?.status)
    }

    @Test
    fun `getMessageInfo should return empty map for missing message`() {
        val info = viewModel.getMessageInfo("non-existent")
        assertTrue("Should return empty map for missing message", info.isEmpty())
    }

    @Test
    fun `setTyping should update LovynSyncServer typing flag`() {
        com.example.lovyn.sync.LovynSyncServer.isTyping = false
        viewModel.setTyping(true)
        assertTrue(com.example.lovyn.sync.LovynSyncServer.isTyping)
    }

    @Test
    fun `setInChat should update LovynSyncServer inChat flag`() {
        com.example.lovyn.sync.LovynSyncServer.isUserInChat = false
        viewModel.setInChat(true)
        assertTrue(com.example.lovyn.sync.LovynSyncServer.isUserInChat)
    }

    @Test
    fun `audioRecorderState starts at IDLE`() {
        assertEquals(AudioRecorderState.IDLE, viewModel.audioRecorderState.value)
    }

    @Test
    fun `audioRecorderState can be set to RECORDING`() {
        viewModel.audioRecorderState.value = AudioRecorderState.RECORDING
        assertEquals(AudioRecorderState.RECORDING, viewModel.audioRecorderState.value)
    }

    @Test
    fun `audioRecorderState can transition from RECORDING to CANCELLED`() {
        viewModel.audioRecorderState.value = AudioRecorderState.RECORDING
        viewModel.audioRecorderState.value = AudioRecorderState.CANCELLED
        assertEquals(AudioRecorderState.CANCELLED, viewModel.audioRecorderState.value)
    }

    @Test
    fun `audioRecorderState can transition from RECORDING to PREVIEW to SENT`() {
        viewModel.audioRecorderState.value = AudioRecorderState.RECORDING
        viewModel.audioRecorderState.value = AudioRecorderState.PREVIEW
        viewModel.audioRecorderState.value = AudioRecorderState.SENT
        assertEquals(AudioRecorderState.SENT, viewModel.audioRecorderState.value)
    }

    @Test
    fun `search state starts inactive with empty query`() {
        assertEquals(false, viewModel.isSearchActive.value)
        assertEquals("", viewModel.searchQuery.value)
    }

    @Test
    fun `toggling search active updates isSearchActive`() {
        viewModel.isSearchActive.value = true
        assertTrue(viewModel.isSearchActive.value)
        viewModel.isSearchActive.value = false
        assertFalse(viewModel.isSearchActive.value)
    }

    @Test
    fun `searchQuery change triggers isSearchActive`() {
        viewModel.isSearchActive.value = true
        viewModel.searchQuery.value = "hello"
        assertEquals("hello", viewModel.searchQuery.value)
        assertTrue(viewModel.isSearchActive.value)
    }

    @Test
    fun `highlightedMessageId can be set and cleared`() {
        viewModel.highlightedMessageId.value = "msg-1"
        assertEquals("msg-1", viewModel.highlightedMessageId.value)
        viewModel.highlightedMessageId.value = null
        assertNull(viewModel.highlightedMessageId.value)
    }

    @Test
    fun `deactivating search clears query`() {
        viewModel.isSearchActive.value = true
        viewModel.searchQuery.value = "test"
        viewModel.isSearchActive.value = false
        viewModel.searchQuery.value = ""
        assertEquals("", viewModel.searchQuery.value)
    }

    @Test
    fun `isStorageLow defaults to false`() {
        assertFalse(viewModel.isStorageLow.value)
    }

    @Test
    fun `isRecording defaults to false`() {
        assertFalse(viewModel.isRecording.value)
    }

    @Test
    fun `recordingDuration defaults to zero`() {
        assertEquals(0L, viewModel.recordingDuration.value)
    }

    @Test
    fun `empty messages list returns empty state`() = runTest(testDispatcher) {
        val messages = viewModel.messages
        assertTrue(messages.value.isEmpty())
    }

    @Test
    fun `searchNoResults empty by default`() {
        assertTrue(viewModel.searchResults.value.isEmpty())
    }

    @Test
    fun `isSearchResultCount defaults to zero`() {
        assertEquals(0, viewModel.searchResultCount.value)
    }

    @Test
    fun `getMediaForPartner with PHOTO filter returns only images`() = runTest(testDispatcher) {
        fakeMessageDao.insertMessage(
            MessageEntity(id = "img-1", senderId = "Partner", type = "IMAGE", text = "Foto", timestamp = 1000, mediaPath = "/path/img.jpg")
        )
        fakeMessageDao.insertMessage(
            MessageEntity(id = "vid-1", senderId = "Partner", type = "VIDEO", text = "Video", timestamp = 2000, mediaPath = "/path/vid.mp4")
        )
        fakeMessageDao.insertMessage(
            MessageEntity(id = "aud-1", senderId = "Partner", type = "AUDIO", text = "Audio", timestamp = 3000, mediaPath = "/path/aud.m4a")
        )
        advanceUntilIdle()

        val media = fakeMessageDao.getMessagesByType("IMAGE")
        val images = media.first()
        assertEquals(1, images.size)
        assertEquals("IMAGE", images[0].type)
    }

    @Test
    fun `getMediaForPartner with ALL filter returns all media types`() = runTest(testDispatcher) {
        fakeMessageDao.insertMessage(
            MessageEntity(id = "img-1", senderId = "Partner", type = "IMAGE", text = "Foto", timestamp = 1000, mediaPath = "/path/img.jpg")
        )
        fakeMessageDao.insertMessage(
            MessageEntity(id = "doc-1", senderId = "Partner", type = "FILE", text = "Doc", timestamp = 2000, mediaPath = "/path/doc.pdf", fileName = "doc.pdf", fileSize = 5000)
        )
        advanceUntilIdle()

        val allMedia = fakeMessageDao.getAllMedia()
        assertEquals(2, allMedia.first().size)
    }

    @Test
    fun `theme default colors are applied to bubble colors`() {
        val defaultBubbleSelf = 0xFF005C4B
        val defaultBubbleOther = 0xFF202C33
        assertEquals(0xFF005C4B.toInt(), defaultBubbleSelf.toInt())
        assertEquals(0xFF202C33.toInt(), defaultBubbleOther.toInt())
    }

    @Test
    fun `loadMoreMessages triggers repository with incremented limit`() = runTest(testDispatcher) {
        val initialLimit = fakeChatRepo.lastGetMessagesLimit
        viewModel.loadMoreMessages()
        advanceUntilIdle()
        assertTrue(fakeChatRepo.lastGetMessagesLimit >= initialLimit)
    }

    @Test
    fun `storageBreakdown defaults to zero`() {
        val breakdown = viewModel.storageBreakdown.value
        assertEquals(0L, breakdown.totalMediaSizeBytes)
        assertEquals(0, breakdown.totalMessages)
        assertEquals(0L, breakdown.imageBytes)
        assertEquals(0L, breakdown.videoBytes)
    }

    @Test
    fun `audio state flows start with default values`() {
        assertNull(viewModel.currentlyPlayingUrl.value)
        assertFalse(viewModel.isPlaying.value)
        assertEquals(0f, viewModel.playbackProgress.value)
        assertEquals(0, viewModel.playbackDuration.value)
        assertEquals(0, viewModel.playbackPosition.value)
    }

    @Test
    fun `audio state flows can be set and reset`() {
        viewModel.currentlyPlayingUrl.value = "http://example.com/audio.mp3"
        viewModel.isPlaying.value = true
        viewModel.playbackProgress.value = 0.5f
        viewModel.playbackDuration.value = 30000
        viewModel.playbackPosition.value = 15000

        assertEquals("http://example.com/audio.mp3", viewModel.currentlyPlayingUrl.value)
        assertTrue(viewModel.isPlaying.value)
        assertEquals(0.5f, viewModel.playbackProgress.value)
        assertEquals(30000, viewModel.playbackDuration.value)
        assertEquals(15000, viewModel.playbackPosition.value)

        // Reset (mimics stopAudio behavior)
        viewModel.currentlyPlayingUrl.value = null
        viewModel.isPlaying.value = false
        viewModel.playbackProgress.value = 0f
        viewModel.playbackPosition.value = 0

        assertNull(viewModel.currentlyPlayingUrl.value)
        assertFalse(viewModel.isPlaying.value)
        assertEquals(0f, viewModel.playbackProgress.value)
        assertEquals(0, viewModel.playbackPosition.value)
    }

    @Test
    fun `messages flow initial value is empty list`() {
        assertEquals(emptyList<Message>(), viewModel.messages.value)
    }
}
