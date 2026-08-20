package com.example.lovyn.data.repository

import android.content.Context
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.dao.*
import com.example.lovyn.di.AppModule

object RepositoryProvider {
    private var userRepo: IUserRepository? = null
    private var chatRepo: IChatRepository? = null
    private var calendarRepo: ICalendarRepository? = null
    private var settingsRepo: SettingsRepository? = null
    private var storyRepo: StoryRepository? = null
    private var bskyRepo: BlueskyRepository? = null
    private var callRepo: LocalCallRepository? = null
    private var vpnManager: com.example.lovyn.sync.VpnTunnelManager? = null
    private var tlsManager: com.example.lovyn.network.TlsManager? = null
    private var userProfileRepo: UserProfileRepository? = null

    fun getTlsManager(context: Context): com.example.lovyn.network.TlsManager {
        return tlsManager ?: synchronized(this) {
            val manager = com.example.lovyn.network.TlsManager(context.applicationContext)
            tlsManager = manager
            manager
        }
    }

    fun getUserProfileRepository(context: Context): UserProfileRepository {
        return userProfileRepo ?: synchronized(this) {
            val repo = UserProfileRepository(context.applicationContext)
            userProfileRepo = repo
            repo
        }
    }

    fun getVpnTunnelManager(context: Context): com.example.lovyn.sync.VpnTunnelManager {
        return vpnManager ?: synchronized(this) {
            val manager = com.example.lovyn.sync.VpnTunnelManager(context.applicationContext)
            vpnManager = manager
            manager
        }
    }

    fun getBlueskyRepository(): BlueskyRepository {
        return bskyRepo ?: synchronized(this) {
            val repo = BlueskyRepository()
            bskyRepo = repo
            repo
        }
    }

    fun getSettingsRepository(context: Context): SettingsRepository {
        return settingsRepo ?: synchronized(this) {
            val repo = SettingsRepository(context.applicationContext)
            settingsRepo = repo
            repo
        }
    }

    fun getStoryRepository(context: Context): StoryRepository {
        return storyRepo ?: synchronized(this) {
            val repo = StoryRepository(context.applicationContext)
            storyRepo = repo
            repo
        }
    }

    fun getUserRepository(context: Context): IUserRepository {
        return userRepo ?: synchronized(this) {
            val appCtx = context.applicationContext
            val appModule = AppModule(appCtx)
            val db = DatabaseProvider.getDatabase(appCtx)
            val repo = LocalUserRepository(db.statusLogDao(), db.settingsDao(), appCtx, appModule.widgetUpdater)
            userRepo = repo
            repo
        }
    }

    fun getChatRepository(context: Context): IChatRepository {
        return chatRepo ?: synchronized(this) {
            val appCtx = context.applicationContext
            val appModule = AppModule(appCtx)
            val db = DatabaseProvider.getDatabase(appCtx)
            val repo = LocalChatRepository(db.messageDao(), db.settingsDao(), appCtx, appModule.workerEnqueuer)
            chatRepo = repo
            repo
        }
    }

    fun getCalendarRepository(context: Context): ICalendarRepository {
        return calendarRepo ?: synchronized(this) {
            val db = DatabaseProvider.getDatabase(context)
            val repo = LocalCalendarRepository(db.calendarTaskDao(), db.settingsDao(), context.applicationContext)
            calendarRepo = repo
            repo
        }
    }

    fun getCallRepository(context: Context): LocalCallRepository {
        return callRepo ?: synchronized(this) {
            val db = DatabaseProvider.getDatabase(context)
            val repo = LocalCallRepository(db.callDao(), context.applicationContext)
            callRepo = repo
            repo
        }
    }

    // DAO accessors for ViewModels (bridge until proper repository interfaces exist)
    fun getStatusLogDao(context: Context): StatusLogDao =
        DatabaseProvider.getDatabase(context).statusLogDao()

    fun getPlaceDao(context: Context): PlaceDao =
        DatabaseProvider.getDatabase(context).placeDao()

    fun getFeedPostDao(context: Context): FeedPostDao =
        DatabaseProvider.getDatabase(context).feedPostDao()

    fun getMessageDao(context: Context): com.example.lovyn.data.local.dao.MessageDao =
        DatabaseProvider.getDatabase(context).messageDao()

    fun getChatSettingsDao(context: Context): ChatSettingsDao =
        DatabaseProvider.getDatabase(context).chatSettingsDao()

    fun getCallDao(context: Context): CallDao =
        DatabaseProvider.getDatabase(context).callDao()

    fun getLogRepository(context: Context): ILogRepository =
        LogRepositoryImpl(DatabaseProvider.getDatabase(context).appLogDao())

    fun getOfflineDeliveryRepository(context: Context): OfflineDeliveryRepository =
        AppModule(context.applicationContext).offlineDeliveryRepository

    fun getOfflineQueueManager(context: Context): com.example.lovyn.worker.OfflineQueueManager =
        AppModule(context.applicationContext).offlineQueueManager

    fun getGeocodeCacheRepository(context: Context): IGeocodeCacheRepository =
        GeocodeCacheRepositoryImpl(DatabaseProvider.getDatabase(context).geocodeCacheDao())

    fun getCallSignalingManager(context: Context): com.example.lovyn.network.CallSignalingManager {
        return if (com.example.lovyn.util.DebugModeProvider.isDebugMode(context)) {
            com.example.lovyn.sync.DebugSignalingManager(context)
        } else {
            com.example.lovyn.network.CallSignalingManager(context)
        }
    }

    fun checkpointDatabase(context: Context) {
        val db = DatabaseProvider.getDatabase(context)
        if (db.isOpen) {
            db.openHelper.writableDatabase.execSQL("PRAGMA checkpoint(FULL)")
        }
    }

    fun closeDatabase(context: Context) {
        DatabaseProvider.getDatabase(context).close()
    }
}
