package com.example.lovyn.util

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import com.example.lovyn.data.local.dao.MessageDao
import com.example.lovyn.data.model.MediaType
import com.example.lovyn.data.model.StorageBreakdown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

object StorageManager {

    private const val STORAGE_WARNING_THRESHOLD = 500L * 1024 * 1024 // 500MB

    data class StorageInfo(
        val freeBytes: Long,
        val totalBytes: Long,
        val isLow: Boolean
    )

    suspend fun getStorageInfo(context: Context): StorageInfo {
        return withContext(Dispatchers.IO) {
            try {
                val stat = StatFs(Environment.getDataDirectory().absolutePath)
                val freeBytes = stat.availableBytes
                val totalBytes = stat.totalBytes
                StorageInfo(
                    freeBytes = freeBytes,
                    totalBytes = totalBytes,
                    isLow = freeBytes < STORAGE_WARNING_THRESHOLD
                )
            } catch (e: Exception) {
                StorageInfo(0, 0, false)
            }
        }
    }

    fun calculateCleanupDate(retentionDays: Int): Long {
        return System.currentTimeMillis() + retentionDays * 24L * 60 * 60 * 1000
    }

    fun isEligibleForCleanup(cleanupEligibleDate: Long?): Boolean {
        return cleanupEligibleDate != null && cleanupEligibleDate < System.currentTimeMillis()
    }

    fun buildStorageBreakdown(
        imageSize: Long,
        videoSize: Long,
        audioSize: Long,
        fileSize: Long,
        freeBytes: Long,
        totalBytes: Long
    ): StorageBreakdown {
        return StorageBreakdown(
            totalMediaSizeBytes = imageSize + videoSize + audioSize + fileSize,
            imageBytes = imageSize,
            videoBytes = videoSize,
            audioBytes = audioSize,
            documentBytes = fileSize,
            freeBytes = freeBytes,
            totalBytes = totalBytes,
            mediaRetentionDays = 30,
            smartCleanupEnabled = true
        )
    }
}
