package com.example.lovyn.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.lovyn.util.Logger
import java.io.BufferedReader
import java.io.InputStreamReader

class SystemLogWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        try {
            val process = Runtime.getRuntime().exec("logcat -d *:W") // Capture warnings and errors
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val logLines = mutableListOf<String>()
            var line: String?
            
            while (reader.readLine().also { line = it } != null) {
                logLines.add(line!!)
                if (logLines.size > 100) break // Don't overwhelm the DB in one go
            }
            
            logLines.forEach {
                Logger.system(applicationContext, it)
            }
            
            // Clear logcat buffer so next time we don't read the same logs
            Runtime.getRuntime().exec("logcat -c")
            
            return Result.success()
        } catch (e: Exception) {
            return Result.failure()
        }
    }
}
