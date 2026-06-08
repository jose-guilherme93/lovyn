package com.example.lovyn.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.MessageEntity
import kotlinx.coroutines.flow.first
import java.io.File

class FileCleanupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val db = DatabaseProvider.getDatabase(applicationContext)
        val now = System.currentTimeMillis()
        
        // Esta é uma implementação simplificada. No mundo real, faríamos um @Query no DAO.
        // Como o DAO atual não tem essa query, vamos filtrar em memória por enquanto (ou adicionar ao DAO).
        val allMessages = db.messageDao().getAllMessages().first()
        
        allMessages.forEach { msg ->
            if (msg.expiresAt != null && msg.expiresAt < now && msg.mediaPath != null) {
                try {
                    val file = File(msg.mediaPath)
                    if (file.exists()) {
                        file.delete()
                        // Atualiza o banco para remover o caminho, mas mantém o registro da mensagem
                        db.messageDao().insertMessage(msg.copy(mediaPath = null))
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
        
        return Result.success()
    }
}
