package com.example.lovyn.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.lovyn.data.local.dao.MessageDao
import com.example.lovyn.data.local.dao.SettingsDao
import com.example.lovyn.data.local.dao.StatusLogDao
import com.example.lovyn.data.local.entity.MessageEntity
import com.example.lovyn.data.local.entity.SettingsEntity
import com.example.lovyn.data.local.entity.StatusLogEntity

@Database(entities = [SettingsEntity::class, MessageEntity::class, StatusLogEntity::class], version = 3)
abstract class AppDatabase : RoomDatabase() {
    abstract fun settingsDao(): SettingsDao
    abstract fun messageDao(): MessageDao
    abstract fun statusLogDao(): StatusLogDao
}
