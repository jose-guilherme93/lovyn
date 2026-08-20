package com.example.lovyn.ui.screens.fakes

import com.example.lovyn.data.local.dao.MessageDao
import com.example.lovyn.data.local.dao.SettingsDao
import com.example.lovyn.data.local.entity.MessageEntity
import com.example.lovyn.data.local.entity.SettingsEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map

class FakeMessageDao : MessageDao {

    private val _messages = MutableStateFlow<List<MessageEntity>>(emptyList())

    override fun getAllMessages(): Flow<List<MessageEntity>> = _messages

    override fun getPagedMessages(limit: Int, offset: Int): Flow<List<MessageEntity>> {
        return _messages.map { messages ->
            messages.sortedByDescending { it.timestamp }
                .drop(offset)
                .take(limit)
        }
    }

    override suspend fun insertMessage(message: MessageEntity) {
        _messages.value = _messages.value.filter { it.id != message.id } + message
    }

    override suspend fun insertMessages(messages: List<MessageEntity>) {
        _messages.value = _messages.value.toMutableList().apply {
            messages.forEach { msg ->
                removeAll { it.id == msg.id }
                add(msg)
            }
        }
    }

    override suspend fun getMessageById(id: String): MessageEntity? {
        return _messages.value.find { it.id == id }
    }

    override suspend fun markAsSent(id: String) {
        _messages.value = _messages.value.map {
            if (it.id == id) it.copy(status = "SENT") else it
        }
    }

    override suspend fun markAsFailed(id: String) {
        _messages.value = _messages.value.map {
            if (it.id == id) it.copy(status = "FAILED") else it
        }
    }

    override suspend fun updateUploadProgress(id: String, progress: Float) {
        _messages.value = _messages.value.map {
            if (it.id == id) it.copy(uploadProgress = progress) else it
        }
    }

    override suspend fun markAsSynced(id: String) {
        _messages.value = _messages.value.map {
            if (it.id == id) it.copy(isSynced = true) else it
        }
    }

    override suspend fun updateReaction(id: String, reaction: String?) {
        _messages.value = _messages.value.map {
            if (it.id == id) it.copy(reaction = reaction) else it
        }
    }

    override suspend fun markAsDeleted(id: String) {
        _messages.value = _messages.value.map {
            if (it.id == id) it.copy(isDeleted = true) else it
        }
    }

    override suspend fun getMessagesModifiedAfter(timestamp: Long): List<MessageEntity> {
        return _messages.value.filter { it.lastUpdated > timestamp }
    }

    override suspend fun getMaxLastUpdated(): Long? {
        return _messages.value.maxOfOrNull { it.lastUpdated }
    }

    override fun getMessagesByType(type: String): Flow<List<MessageEntity>> {
        return _messages.map { list -> list.filter { it.type == type && !it.isDeleted } }
    }

    override fun getSumFileSizeByType(type: String): Flow<Long?> {
        return _messages.map { list ->
            list.filter { it.type == type && !it.isDeleted }
                .mapNotNull { it.fileSize }
                .sum()
        }
    }

    override fun getTotalMediaSize(): Flow<Long?> {
        return _messages.map { list ->
            list.filter { !it.isDeleted }
                .mapNotNull { it.fileSize }
                .sum()
        }
    }

    override fun getAllMediaMessages(): Flow<List<MessageEntity>> {
        return _messages.map { list ->
            list.filter { it.mediaPath != null && !it.isDeleted }
                .sortedByDescending { it.timestamp }
        }
    }

    override suspend fun deleteMessagesByIds(ids: List<String>) {
        _messages.value = _messages.value.filter { it.id !in ids }
    }

    override fun searchMessages(query: String, limit: Int): Flow<List<MessageEntity>> {
        return emptyFlow()
    }

    override fun getMediaByType(mediaType: String): Flow<List<MessageEntity>> {
        return emptyFlow()
    }

    override fun getAllMedia(): Flow<List<MessageEntity>> {
        return _messages.map { list ->
            list.filter { it.mediaPath != null && !it.isDeleted }
                .sortedByDescending { it.timestamp }
        }
    }

    fun reset() {
        _messages.value = emptyList()
    }

    val currentMessages: List<MessageEntity> get() = _messages.value

    override suspend fun markAsDelivered(id: String, timestamp: Long) {
        _messages.value = _messages.value.map {
            if (it.id == id) it.copy(status = "DELIVERED", deliveredAt = timestamp, isSynced = true) else it
        }
    }

    override suspend fun markAsUploading(messageId: String, progress: Float) {
        _messages.value = _messages.value.map {
            if (it.id == messageId) it.copy(status = "SENDING_WITH_PROGRESS", uploadProgress = progress) else it
        }
    }

    override suspend fun markAsRead(messageId: String, timestamp: Long) {
        _messages.value = _messages.value.map {
            if (it.id == messageId) it.copy(status = "READ", readAt = timestamp) else it
        }
    }

    override suspend fun updateMessageStatus(messageId: String, status: String) {
        _messages.value = _messages.value.map {
            if (it.id == messageId) it.copy(status = status) else it
        }
    }

    override fun getMessagesByStatus(status: String): Flow<List<MessageEntity>> {
        return _messages.map { list -> list.filter { it.status == status } }
    }

    override suspend fun updateChecksum(messageId: String, checksum: String) {
        _messages.value = _messages.value.map {
            if (it.id == messageId) it.copy(checksum = checksum, integrityVerified = true) else it
        }
    }

    override suspend fun updateIntegrityStatus(messageId: String, verified: Boolean) {
        _messages.value = _messages.value.map {
            if (it.id == messageId) it.copy(integrityVerified = verified) else it
        }
    }

    override suspend fun getPendingCount(): Int {
        return _messages.value.count { it.status == "PENDING" || it.status == "SENDING_WITH_PROGRESS" }
    }

    override fun getPendingCountFlow(): Flow<Int> {
        return _messages.map { list ->
            list.count { it.status == "PENDING" || it.status == "SENDING_WITH_PROGRESS" }
        }
    }

    override fun hasFailedMessagesFlow(): Flow<Boolean> {
        return _messages.map { list ->
            list.any { it.status == "FAILED" }
        }
    }

    override suspend fun getFailedMessages(): List<MessageEntity> {
        return _messages.value.filter { it.status == "FAILED" }
    }

    override suspend fun getReadMessages(): List<MessageEntity> {
        return _messages.value.filter { it.status == "READ" }
    }

    override suspend fun getUnverifiedMessages(): List<MessageEntity> {
        return _messages.value.filter { it.checksum != null && !it.integrityVerified }
    }

    override suspend fun getSentButNotDelivered(): List<MessageEntity> {
        return _messages.value.filter { it.status == "SENT" }
    }

    override suspend fun getExpiredMessages(now: Long): List<MessageEntity> {
        return _messages.value.filter { it.expiresAt != null && it.expiresAt < now && !it.isDeleted }
    }

    override suspend fun markExpiredAsDeleted(now: Long) {
        _messages.value = _messages.value.map {
            if (it.expiresAt != null && it.expiresAt < now && !it.isDeleted) {
                it.copy(isDeleted = true)
            } else it
        }
    }

    override suspend fun deleteAll() {
        _messages.value = emptyList()
    }
}

class FakeSettingsDao : SettingsDao {

    private val _settings = MutableStateFlow<SettingsEntity?>(null)

    override fun getSettings(): Flow<SettingsEntity?> = _settings

    override suspend fun updateSettings(settings: SettingsEntity) {
        _settings.value = settings
    }

    override suspend fun updateLastSeen(timestamp: Long) {
        _settings.value = _settings.value?.copy(lastPartnerSeen = timestamp)
    }

    override suspend fun updateLastSync(timestamp: Long) {
        _settings.value = _settings.value?.copy(lastSyncTimestamp = timestamp)
    }

    override suspend fun getSettingsSync(): SettingsEntity? = _settings.value

    override suspend fun updateMyCert(fingerprint: String, timestamp: Long) {
        _settings.value = _settings.value?.copy(myCertFingerprint = fingerprint, lastCertRotation = timestamp)
    }

    override suspend fun updatePartnerCert(fingerprint: String) {
        _settings.value = _settings.value?.copy(partnerCertFingerprint = fingerprint)
    }

    override suspend fun updateVpnConnectedAt(timestamp: Long) {
        _settings.value = _settings.value?.copy(vpnLastConnectedAt = timestamp)
    }

    override suspend fun setVpnAutoConnect(enabled: Boolean) {
        _settings.value = _settings.value?.copy(vpnAutoConnect = enabled)
    }

    override suspend fun markLinkUsed(timestamp: Long) {
        _settings.value = _settings.value?.copy(linkUsedAt = timestamp)
    }

    override suspend fun resetLinkTracking() {
        _settings.value = _settings.value?.copy(
            linkCode = "",
            linkUsedAt = 0,
            linkGeneratedAt = 0
        )
    }

    fun reset() {
        _settings.value = null
    }
}
