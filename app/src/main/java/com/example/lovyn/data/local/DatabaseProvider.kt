package com.example.lovyn.data.local

import android.content.Context
import androidx.room.Room

object DatabaseProvider {
    private var db: AppDatabase? = null

    fun getDatabase(context: Context): AppDatabase {
        return db ?: synchronized(this) {
            val instance = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "lovyn-db"
            )
            .fallbackToDestructiveMigration()
            .build()
            db = instance
            instance
        }
    }
}
