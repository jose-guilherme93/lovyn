package com.example.lovyn.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.MessageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

class FileCleanupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val db = DatabaseProvider.getDatabase(applicationContext)
        val now = System.currentTimeMillis()
        val allMessages = db.messageDao().getAllMessages().first()

        withContext(Dispatchers.IO) {
            allMessages.forEach { msg ->
                if (msg.mediaCleanupEligibleDate != null && msg.mediaCleanupEligibleDate < now && msg.mediaLocalPath != null) {
                    try {
                        val file = File(msg.mediaLocalPath)
                        if (file.exists()) {
                            file.delete()
                            db.messageDao().insertMessage(msg.copy(mediaLocalPath = null))
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                if (msg.expiresAt != null && msg.expiresAt < now && msg.mediaPath != null) {
                    try {
                        val file = File(msg.mediaPath)
                        if (file.exists()) {
                            file.delete()
                            db.messageDao().insertMessage(msg.copy(mediaPath = null))
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }

        return Result.success()
    }
}
