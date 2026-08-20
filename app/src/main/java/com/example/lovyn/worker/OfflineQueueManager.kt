package com.example.lovyn.worker

import android.content.Context
import com.example.lovyn.data.local.entity.OutgoingQueueItemEntity
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.model.MessageType
import com.example.lovyn.data.repository.OfflineDeliveryRepository
import com.example.lovyn.data.repository.IWorkerEnqueuer
import com.example.lovyn.util.Logger
import com.example.lovyn.util.MediaEncryptionManager
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class OfflineQueueManager(
    private val context: Context,
    private val repository: OfflineDeliveryRepository,
    private val workerEnqueuer: IWorkerEnqueuer
) {
    suspend fun queueMessage(message: Message): Boolean {
        // T029: Encrypt media files on queue insert
        var localPath = message.mediaUrl
        if (localPath != null && message.type != MessageType.TEXT) {
            try {
                val originalFile = File(localPath)
                if (originalFile.exists()) {
                    val encryptedFile = File(context.filesDir, "enc_" + originalFile.name)
                    MediaEncryptionManager.encryptFile(context, originalFile, encryptedFile)
                    localPath = encryptedFile.absolutePath
                }
            } catch (e: Exception) {
                Logger.e(context, "Queue", "Failed to encrypt media: ${e.message}")
            }
        }

        val payloadJson = Json.encodeToString(message)
        val item = OutgoingQueueItemEntity(
            id = message.id,
            messageId = message.id,
            contentType = message.type.name,
            payloadJson = payloadJson,
            mediaLocalPath = localPath,
            mediaOriginalSize = message.fileSize,
            maxAttempts = 100, // Will be limited by 48h expiry in worker
            status = "QUEUED"
        )
        try {
            repository.enqueueMessage(item)
        } catch (e: IllegalStateException) {
            Logger.e(context, "Queue", e.message ?: "Storage limit exceeded")
            return false
        }
        workerEnqueuer.enqueueMessageSend(message.copy(mediaUrl = localPath))
        
        val depth = repository.getTotalQueuedBytes()
        Logger.system(context, "[Queue] Item added. Current depth: $depth bytes")
        return true
    }

    suspend fun onDeliverySuccess(messageId: String) {
        repository.updateQueueStatus(messageId, "DELIVERED")
        Logger.system(context, "[Delivery] Message $messageId delivered successfully")
    }

    suspend fun onDeliveryFailure(messageId: String, error: String?) {
        repository.updateQueueStatus(messageId, "FAILED", error)
        Logger.system(context, "[Delivery] Message $messageId failed attempt: $error")
    }
}
