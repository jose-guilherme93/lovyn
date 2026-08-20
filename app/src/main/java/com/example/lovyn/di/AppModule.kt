package com.example.lovyn.di

import android.content.Context
import com.example.lovyn.data.local.AppDatabase
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.repository.*
import com.example.lovyn.util.StorageMonitor
import com.example.lovyn.worker.OfflineQueueManager
import com.example.lovyn.widget.WidgetUpdaterImpl
import com.example.lovyn.worker.WorkerEnqueuerImpl

// This is a manual DI module for now, as Hilt is not yet set up
class AppModule(private val context: Context) {
    val database: AppDatabase by lazy {
        DatabaseProvider.getDatabase(context)
    }

    val logRepository: ILogRepository by lazy {
        LogRepositoryImpl(database.appLogDao())
    }

    val geocodeCacheRepository: IGeocodeCacheRepository by lazy {
        GeocodeCacheRepositoryImpl(database.geocodeCacheDao())
    }

    val workerEnqueuer: IWorkerEnqueuer by lazy {
        WorkerEnqueuerImpl(context)
    }

    val widgetUpdater: IWidgetUpdater by lazy {
        WidgetUpdaterImpl(context)
    }

    val storageMonitor: StorageMonitor by lazy {
        StorageMonitor(context, database.outgoingQueueDao())
    }

    val offlineDeliveryRepository: OfflineDeliveryRepository by lazy {
        OfflineDeliveryRepository(
            context,
            database.outgoingQueueDao(),
            database.transferSessionDao(),
            storageMonitor
        )
    }

    val offlineQueueManager: OfflineQueueManager by lazy {
        OfflineQueueManager(context, offlineDeliveryRepository, workerEnqueuer)
    }
}
