package com.example.lovyn.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.lovyn.data.local.DatabaseProvider
import java.io.File
import java.security.MessageDigest

class IntegrityVerificationWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val db = DatabaseProvider.getDatabase(applicationContext)
        val unverified = db.messageDao().getUnverifiedMessages()
        var verified = 0
        var mismatches = 0

        for (entity in unverified) {
            val checksum = entity.checksum ?: continue
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                if (entity.text.isNotBlank()) {
                    digest.update(entity.text.toByteArray(Charsets.UTF_8))
                }
                val mediaPath = entity.mediaPath
                if (mediaPath != null) {
                    val file = File(mediaPath.removePrefix("file://"))
                    if (file.exists()) {
                        digest.update(file.readBytes())
                    }
                }
                val computed = digest.digest().joinToString("") { "%02x".format(it) }
                val match = computed == checksum
                db.messageDao().updateIntegrityStatus(entity.id, match)
                if (match) verified++ else mismatches++
            } catch (e: Exception) {
                e.printStackTrace()
                mismatches++
            }
        }

        val total = verified + mismatches
        if (total > 0) {
            android.util.Log.d("IntegrityWorker", "Verified $total messages: $verified OK, $mismatches mismatches")
        }

        return Result.success()
    }
}
