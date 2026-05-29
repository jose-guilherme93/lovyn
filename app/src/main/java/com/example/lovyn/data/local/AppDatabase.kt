package com.example.lovyn.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.lovyn.data.local.dao.ChatSettingsDao
import com.example.lovyn.data.local.dao.MessageDao
import com.example.lovyn.data.local.dao.MuralPostDao
import com.example.lovyn.data.local.dao.SettingsDao
import com.example.lovyn.data.local.dao.StatusLogDao
import com.example.lovyn.data.local.entity.ChatSettings
import com.example.lovyn.data.local.entity.MessageEntity
import com.example.lovyn.data.local.entity.MuralPostEntity
import com.example.lovyn.data.local.entity.SettingsEntity
import com.example.lovyn.data.local.entity.StatusLogEntity


@Database(entities = [ChatSettings::class, MessageEntity::class, StatusLogEntity::class, SettingsEntity::class, MuralPostEntity::class], version = 16)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chatSettingsDao(): ChatSettingsDao
    abstract fun messageDao(): MessageDao
    abstract fun settingsDao(): SettingsDao
    abstract fun statusLogDao(): StatusLogDao
    abstract fun muralPostDao(): MuralPostDao
}
