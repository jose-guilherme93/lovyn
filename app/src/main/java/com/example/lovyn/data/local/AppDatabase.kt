package com.example.lovyn.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.lovyn.data.local.dao.*
import com.example.lovyn.data.local.entity.*


import androidx.room.TypeConverters

@Database(
    entities = [
        ChatSettings::class,
        MessageEntity::class,
        StatusLogEntity::class,
        SettingsEntity::class,
        FeedPostEntity::class,
        CalendarTaskEntity::class,
        AppLogEntity::class,
        PlaceEntity::class,
        GeocodeCacheEntity::class,
        ChatTheme::class,
        MessageFts::class,
        DeliveryReceiptEntity::class,
        CallLogEntity::class,
        OutgoingQueueItemEntity::class,
        TransferSessionEntity::class,
        DeviceCertEntity::class,
        PinnedPeerCertEntity::class,
        StoryFactEntity::class,
        UserProfileEntity::class
    ],
    version = 55
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chatSettingsDao(): ChatSettingsDao
    abstract fun messageDao(): MessageDao
    abstract fun deliveryReceiptDao(): DeliveryReceiptDao
    abstract fun settingsDao(): SettingsDao
    abstract fun statusLogDao(): StatusLogDao
    abstract fun feedPostDao(): FeedPostDao
    abstract fun calendarTaskDao(): CalendarTaskDao
    abstract fun appLogDao(): AppLogDao
    abstract fun placeDao(): PlaceDao
    abstract fun geocodeCacheDao(): GeocodeCacheDao
    abstract fun chatThemeDao(): ChatThemeDao
    abstract fun callDao(): CallDao
    abstract fun outgoingQueueDao(): OutgoingQueueDao
    abstract fun transferSessionDao(): TransferSessionDao
    abstract fun deviceCertDao(): DeviceCertDao
    abstract fun pinnedPeerCertDao(): PinnedPeerCertDao
    abstract fun storyFactDao(): StoryFactDao
    abstract fun userProfileDao(): UserProfileDao
}
