package com.example.lovyn.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseProvider {
    private var db: AppDatabase? = null

    fun getDatabase(context: Context): AppDatabase {
        return db ?: synchronized(this) {
            val instance = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "lovyn-db"
            )
            .addMigrations(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16)
            .fallbackToDestructiveMigration()
            .build()
            db = instance
            instance
        }
    }

    private val MIGRATION_15_16 = object : Migration(15, 16) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE messages ADD COLUMN isEdited INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE mural_posts ADD COLUMN isEdited INTEGER NOT NULL DEFAULT 0")
        }
    }

    private val MIGRATION_14_15 = object : Migration(14, 15) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE messages ADD COLUMN reaction TEXT")
        }
    }

    private val MIGRATION_13_14 = object : Migration(13, 14) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS mural_posts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, authorName TEXT NOT NULL, content TEXT NOT NULL, timestamp INTEGER NOT NULL, isSynced INTEGER NOT NULL)")
        }
    }

    private val MIGRATION_12_13 = object : Migration(12, 13) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Migração para SettingsEntity
            db.execSQL("ALTER TABLE settings ADD COLUMN meetingDate INTEGER NOT NULL DEFAULT 0")
            
            // Migração para StatusLogEntity
            db.execSQL("ALTER TABLE status_logs ADD COLUMN isCharging INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE status_logs ADD COLUMN movementState TEXT")
            db.execSQL("ALTER TABLE status_logs ADD COLUMN mood TEXT")
        }
    }

    private val MIGRATION_11_12 = object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE chat_settings ADD COLUMN wallpaperPath TEXT")
        }
    }

    private val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE chat_settings ADD COLUMN partnerBubbleColor INTEGER NOT NULL DEFAULT -1052689")
        }
    }

    private val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE messages ADD COLUMN replyToId INTEGER")
            db.execSQL("ALTER TABLE messages ADD COLUMN replyToText TEXT")
        }
    }

    private val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE messages ADD COLUMN status TEXT NOT NULL DEFAULT 'PENDING'")
        }
    }

    private val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val cursor = db.query("PRAGMA table_info(messages)")
            val nameIndex = cursor.getColumnIndex("name")
            var exists = false
            if (nameIndex != -1) {
                while (cursor.moveToNext()) {
                    if ("mediaPath" == cursor.getString(nameIndex)) {
                        exists = true
                        break
                    }
                }
            }
            cursor.close()
            if (!exists) {
                db.execSQL("ALTER TABLE messages ADD COLUMN mediaPath TEXT")
            }
        }
    }

    private val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE settings ADD COLUMN partnerAddress TEXT NOT NULL DEFAULT ''")
        }
    }

    private val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val cursor = db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='chat_settings'")
            val tableExists = cursor.moveToFirst()
            cursor.close()

            if (tableExists) {
                db.execSQL("CREATE TABLE IF NOT EXISTS chat_settings_new (chatId TEXT PRIMARY KEY NOT NULL, bubbleColor INTEGER NOT NULL, lastUpdated INTEGER NOT NULL DEFAULT 0)")
                db.execSQL("INSERT INTO chat_settings_new (chatId, bubbleColor, lastUpdated) SELECT chatId, bubbleColor, 0 FROM chat_settings")
                db.execSQL("DROP TABLE chat_settings")
                db.execSQL("ALTER TABLE chat_settings_new RENAME TO chat_settings")
            } else {
                db.execSQL("CREATE TABLE IF NOT EXISTS chat_settings (chatId TEXT PRIMARY KEY NOT NULL, bubbleColor INTEGER NOT NULL, lastUpdated INTEGER NOT NULL DEFAULT 0)")
            }
        }
    }

    private val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE settings ADD COLUMN lastPartnerSeen INTEGER NOT NULL DEFAULT 0")
        }
    }
}
