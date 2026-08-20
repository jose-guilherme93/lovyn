package com.example.lovyn.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.lovyn.util.BackupManager
import com.example.lovyn.util.GoogleDriveManager
import com.example.lovyn.util.Logger

class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        Logger.system(applicationContext, "Iniciando backup automático para o Google Drive...")
        
        return try {
            val backupFile = BackupManager.createBackup(applicationContext)
            if (backupFile != null) {
                val success = GoogleDriveManager.uploadBackup(applicationContext, backupFile)
                if (success) {
                    Logger.system(applicationContext, "Backup automático concluído com sucesso!")
                    Result.success()
                } else {
                    Logger.e(applicationContext, "Backup", "Falha ao enviar backup automático para o Drive")
                    Result.retry()
                }
            } else {
                Logger.e(applicationContext, "Backup", "Falha ao criar arquivo de backup automático")
                Result.failure()
            }
        } catch (e: Exception) {
            Logger.e(applicationContext, "Backup", "Erro no worker de backup: ${e.message}")
            Result.failure()
        }
    }
}
