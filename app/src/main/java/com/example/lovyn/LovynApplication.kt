package com.example.lovyn

import android.app.Application
import android.os.StrictMode
import com.example.lovyn.BuildConfig
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.lovyn.worker.StatusSyncWorker
import com.example.lovyn.worker.FileCleanupWorker
import com.example.lovyn.worker.DataIntegrityWorker
import java.util.concurrent.TimeUnit

import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.ImageDecoderDecoder
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.lovyn.util.FastCache

class LovynApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectAll()
                    .penaltyLog()
                    .build()
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectAll()
                    .penaltyLog()
                    .build()
            )
        }
        FastCache.init(this)
        try {
            // O serviço é iniciado na MainActivity para garantir o contexto e permissões
            setupStatusSync()
            setupFileCleanup()
            setupDataIntegritySync()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20) // Limita cache de memória a 20% do heap (que agora é largeHeap)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(100L * 1024 * 1024) // 100MB disk cache
                    .build()
            }
            .components {
                add(ImageDecoderDecoder.Factory())
                add(VideoFrameDecoder.Factory())
            }
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
    }

    private fun setupStatusSync() {
        val workRequest = PeriodicWorkRequestBuilder<StatusSyncWorker>(15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "status_sync",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }

    private fun setupFileCleanup() {
        val workRequest = PeriodicWorkRequestBuilder<FileCleanupWorker>(1, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "file_cleanup",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }

    private fun setupDataIntegritySync() {
        val workRequest = PeriodicWorkRequestBuilder<DataIntegrityWorker>(15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "data_integrity",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }
}
