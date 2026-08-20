package com.example.lovyn.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseProvider {
    @Volatile
    private var db: AppDatabase? = null

    fun getDatabase(context: Context): AppDatabase {
        return db ?: synchronized(this) {
            val instance = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "lovyn-db"
            )
            .setJournalMode(androidx.room.RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .addMigrations(
                MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4,
                MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, 
                MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, 
                MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, 
                MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, 
                MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25,
                MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28, MIGRATION_28_29, MIGRATION_29_30,
                MIGRATION_30_31, MIGRATION_31_32, MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39,
                MIGRATION_39_40,
                MIGRATION_40_41,
                MIGRATION_41_42,
                MIGRATION_42_43,
                MIGRATION_43_44,
                MIGRATION_44_45,
                MIGRATION_45_46,
                MIGRATION_46_47,
                MIGRATION_47_48,
                MIGRATION_48_49,
                MIGRATION_49_50,
                MIGRATION_50_51,
                MIGRATION_51_52,
                MIGRATION_52_53,
                MIGRATION_53_54,
                MIGRATION_54_55
            )
            .fallbackToDestructiveMigration()
            .build()
            db = instance
            instance
        }
    }

    private val MIGRATION_46_47 = object : Migration(46, 47) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS outgoing_queue (
                    id TEXT NOT NULL PRIMARY KEY,
                    messageId TEXT NOT NULL,
                    contentType TEXT NOT NULL,
                    payloadJson TEXT NOT NULL,
                    mediaLocalPath TEXT,
                    mediaOriginalSize INTEGER,
                    createdAt INTEGER NOT NULL,
                    lastAttemptAt INTEGER,
                    attemptCount INTEGER NOT NULL,
                    maxAttempts INTEGER NOT NULL,
                    status TEXT NOT NULL,
                    lastError TEXT
                )
            """.trimIndent())

            db.execSQL("""
                CREATE TABLE IF NOT EXISTS transfer_sessions (
                    id TEXT NOT NULL PRIMARY KEY,
                    messageId TEXT NOT NULL,
                    fileId TEXT NOT NULL,
                    totalSize INTEGER NOT NULL,
                    chunkSize INTEGER NOT NULL,
                    bytesTransferred INTEGER NOT NULL,
                    lastVerifiedChunk INTEGER NOT NULL,
                    checksum TEXT NOT NULL,
                    chunkChecksums TEXT NOT NULL,
                    state TEXT NOT NULL,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                )
            """.trimIndent())

            if (!columnExists(db, "messages", "queueStatus")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN queueStatus TEXT")
            }
            if (!columnExists(db, "messages", "deliveryLatencyMs")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN deliveryLatencyMs INTEGER")
            }
        }
    }

    private val MIGRATION_45_46 = object : Migration(45, 46) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS call_log (
                    id TEXT NOT NULL PRIMARY KEY,
                    partnerUuid TEXT NOT NULL,
                    direction TEXT NOT NULL,
                    state TEXT NOT NULL,
                    startedAt INTEGER NOT NULL,
                    endedAt INTEGER,
                    durationSeconds INTEGER,
                    recordingFilePath TEXT
                )
            """.trimIndent())
        }
    }

    private val MIGRATION_44_45 = object : Migration(44, 45) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Drop ALL possible previous trigger names to be safe
            db.execSQL("DROP TRIGGER IF EXISTS messages_fts_ai")
            db.execSQL("DROP TRIGGER IF EXISTS messages_fts_ad")
            db.execSQL("DROP TRIGGER IF EXISTS messages_fts_au")
            db.execSQL("DROP TRIGGER IF EXISTS room_fts_content_sync_message_fts_BEFORE_UPDATE")
            db.execSQL("DROP TRIGGER IF EXISTS room_fts_content_sync_message_fts_BEFORE_DELETE")
            db.execSQL("DROP TRIGGER IF EXISTS room_fts_content_sync_message_fts_AFTER_UPDATE")
            db.execSQL("DROP TRIGGER IF EXISTS room_fts_content_sync_message_fts_AFTER_INSERT")

            // Recreate triggers with correct syntax
            db.execSQL("""
                CREATE TRIGGER room_fts_content_sync_message_fts_BEFORE_UPDATE BEFORE UPDATE ON `messages` BEGIN 
                    DELETE FROM `message_fts` WHERE `docid`=OLD.`rowid`; 
                END
            """.trimIndent())
            db.execSQL("""
                CREATE TRIGGER room_fts_content_sync_message_fts_BEFORE_DELETE BEFORE DELETE ON `messages` BEGIN 
                    DELETE FROM `message_fts` WHERE `docid`=OLD.`rowid`; 
                END
            """.trimIndent())
            db.execSQL("""
                CREATE TRIGGER room_fts_content_sync_message_fts_AFTER_UPDATE AFTER UPDATE ON `messages` BEGIN 
                    INSERT INTO `message_fts`(`docid`, `text`) VALUES (NEW.`rowid`, NEW.`text`); 
                END
            """.trimIndent())
            db.execSQL("""
                CREATE TRIGGER room_fts_content_sync_message_fts_AFTER_INSERT AFTER INSERT ON `messages` BEGIN 
                    INSERT INTO `message_fts`(`docid`, `text`) VALUES (NEW.`rowid`, NEW.`text`); 
                END
            """.trimIndent())
        }
    }

    private val MIGRATION_43_44 = object : Migration(43, 44) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val existingColumns = mutableListOf<String>().apply {
                val cursor = db.query("PRAGMA table_info(messages)")
                while (cursor.moveToNext()) {
                    add(cursor.getString(cursor.getColumnIndexOrThrow("name")))
                }
                cursor.close()
            }
            if (existingColumns.size < 31) {
                val allColumns = listOf(
                    "id", "senderId", "text", "timestamp", "editTimestamp",
                    "type", "mediaPath", "fileName", "fileSize", "expiresAt",
                    "uploadProgress", "status", "isSynced", "replyToId", "replyToText",
                    "reaction", "isEdited", "isDeleted", "thumbnailBase64", "lastUpdated",
                    "audioDurationMs", "audioWaveform", "checksum", "integrityVerified", "deliveredAt",
                    "readAt", "audioLocalPath", "mediaOriginalSize", "mediaCompressedSize",
                    "mediaCleanupEligibleDate", "mediaLocalPath"
                )
                val colDefs = listOf(
                    "id TEXT NOT NULL", "senderId TEXT NOT NULL", "text TEXT NOT NULL",
                    "timestamp INTEGER NOT NULL", "editTimestamp INTEGER",
                    "type TEXT NOT NULL", "mediaPath TEXT", "fileName TEXT", "fileSize INTEGER",
                    "expiresAt INTEGER", "uploadProgress REAL NOT NULL DEFAULT 0.0",
                    "status TEXT NOT NULL", "isSynced INTEGER NOT NULL", "replyToId TEXT",
                    "replyToText TEXT", "reaction TEXT", "isEdited INTEGER NOT NULL",
                    "isDeleted INTEGER NOT NULL", "thumbnailBase64 TEXT",
                    "lastUpdated INTEGER NOT NULL", "audioDurationMs INTEGER",
                    "audioWaveform BLOB", "checksum TEXT", "integrityVerified INTEGER NOT NULL",
                    "deliveredAt INTEGER", "readAt INTEGER", "audioLocalPath TEXT",
                    "mediaOriginalSize INTEGER", "mediaCompressedSize INTEGER",
                    "mediaCleanupEligibleDate INTEGER", "mediaLocalPath TEXT"
                )
                val selectExprs = allColumns.joinToString(",") { col ->
                    if (col in existingColumns) col else "NULL AS $col"
                }
                val colDefStr = colDefs.joinToString(",")
                db.execSQL("DROP TABLE IF EXISTS messages_backup")
                db.execSQL("ALTER TABLE messages RENAME TO messages_backup")
                db.execSQL("CREATE TABLE IF NOT EXISTS messages ($colDefStr, PRIMARY KEY(id))")
                db.execSQL("INSERT INTO messages SELECT $selectExprs FROM messages_backup")
                db.execSQL("DROP TABLE messages_backup")

                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_message_fts_BEFORE_UPDATE BEFORE UPDATE ON `messages` BEGIN DELETE FROM `message_fts` WHERE `docid`=OLD.`rowid`; END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_message_fts_BEFORE_DELETE BEFORE DELETE ON `messages` BEGIN DELETE FROM `message_fts` WHERE `docid`=OLD.`rowid`; END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_message_fts_AFTER_UPDATE AFTER UPDATE ON `messages` BEGIN INSERT INTO `message_fts`(`docid`, `text`) VALUES (NEW.`rowid`, NEW.`text`); END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_message_fts_AFTER_INSERT AFTER INSERT ON `messages` BEGIN INSERT INTO `message_fts`(`docid`, `text`) VALUES (NEW.`rowid`, NEW.`text`); END")
            }
            
            // Cleanup old triggers from 41_42 just in case
            db.execSQL("DROP TRIGGER IF EXISTS messages_fts_ai")
            db.execSQL("DROP TRIGGER IF EXISTS messages_fts_ad")
            db.execSQL("DROP TRIGGER IF EXISTS messages_fts_au")
            if (!columnExists(db, "settings", "readReceiptsEnabled")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN readReceiptsEnabled INTEGER NOT NULL DEFAULT 1")
            }
            if (!tableExists(db, "delivery_receipts")) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS delivery_receipts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        messageId TEXT NOT NULL,
                        status TEXT NOT NULL,
                        timestamp INTEGER NOT NULL,
                        details TEXT
                    )
                """.trimIndent())
            }
        }
    }

    private val MIGRATION_42_43 = object : Migration(42, 43) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "messages", "checksum")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN checksum TEXT")
            }
            if (!columnExists(db, "messages", "integrityVerified")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN integrityVerified INTEGER NOT NULL DEFAULT 0")
            }
            if (!columnExists(db, "messages", "deliveredAt")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN deliveredAt INTEGER")
            }
            if (!columnExists(db, "messages", "readAt")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN readAt INTEGER")
            }
            if (!columnExists(db, "settings", "readReceiptsEnabled")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN readReceiptsEnabled INTEGER NOT NULL DEFAULT 1")
            }
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS delivery_receipts (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    messageId TEXT NOT NULL,
                    status TEXT NOT NULL,
                    timestamp INTEGER NOT NULL,
                    details TEXT
                )
            """.trimIndent())
        }
    }

    private val MIGRATION_41_42 = object : Migration(41, 42) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("DROP TABLE IF EXISTS message_fts")
            db.execSQL("""
                CREATE VIRTUAL TABLE IF NOT EXISTS message_fts USING fts4(
                    `text`,
                    content=`messages`,
                    tokenize=unicode61
                )
            """.trimIndent())
            db.execSQL("INSERT INTO message_fts(message_fts) VALUES('rebuild')")
            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS messages_fts_ai AFTER INSERT ON messages BEGIN
                    INSERT INTO message_fts(rowid, `text`) VALUES (new.rowid, new.text);
                END
            """.trimIndent())
            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS messages_fts_ad AFTER DELETE ON messages BEGIN
                    INSERT INTO message_fts(message_fts, docid, `text`) VALUES('delete', old.rowid, old.text);
                END
            """.trimIndent())
            db.execSQL("""
                CREATE TRIGGER IF NOT EXISTS messages_fts_au AFTER UPDATE OF `text` ON messages BEGIN
                    INSERT INTO message_fts(message_fts, docid, `text`) VALUES('delete', old.rowid, old.text);
                    INSERT INTO message_fts(docid, `text`) VALUES (new.rowid, new.text);
                END
            """.trimIndent())
        }
    }

    private val MIGRATION_40_41 = object : Migration(40, 41) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "chat_settings", "themeId")) {
                db.execSQL("ALTER TABLE chat_settings ADD COLUMN themeId INTEGER NOT NULL DEFAULT 1")
            }
            if (!columnExists(db, "chat_settings", "wallpaperDimLevel")) {
                db.execSQL("ALTER TABLE chat_settings ADD COLUMN wallpaperDimLevel REAL NOT NULL DEFAULT 0.3")
            }
            if (!columnExists(db, "chat_settings", "autoDownloadWifiOnly")) {
                db.execSQL("ALTER TABLE chat_settings ADD COLUMN autoDownloadWifiOnly INTEGER NOT NULL DEFAULT 1")
            }
            if (!columnExists(db, "chat_settings", "mediaRetentionDays")) {
                db.execSQL("ALTER TABLE chat_settings ADD COLUMN mediaRetentionDays INTEGER NOT NULL DEFAULT 30")
            }
            if (!columnExists(db, "chat_settings", "smartCleanupEnabled")) {
                db.execSQL("ALTER TABLE chat_settings ADD COLUMN smartCleanupEnabled INTEGER NOT NULL DEFAULT 1")
            }
            if (!columnExists(db, "messages", "audioDurationMs")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN audioDurationMs INTEGER")
            }
            if (!columnExists(db, "messages", "audioWaveform")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN audioWaveform BLOB")
            }
            if (!columnExists(db, "messages", "audioLocalPath")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN audioLocalPath TEXT")
            }
            if (!columnExists(db, "messages", "mediaOriginalSize")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN mediaOriginalSize INTEGER")
            }
            if (!columnExists(db, "messages", "mediaCompressedSize")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN mediaCompressedSize INTEGER")
            }
            if (!columnExists(db, "messages", "mediaCleanupEligibleDate")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN mediaCleanupEligibleDate INTEGER")
            }
            if (!columnExists(db, "messages", "mediaLocalPath")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN mediaLocalPath TEXT")
            }
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS chat_theme (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    primaryColor INTEGER NOT NULL,
                    secondaryColor INTEGER NOT NULL,
                    bubbleColorSelf INTEGER NOT NULL,
                    bubbleColorOther INTEGER NOT NULL,
                    backgroundColor INTEGER NOT NULL,
                    textColorPrimary INTEGER NOT NULL,
                    textColorSecondary INTEGER NOT NULL,
                    isDefault INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            db.execSQL("""
                CREATE VIRTUAL TABLE IF NOT EXISTS message_fts USING fts4(
                    content TEXT,
                    content=messages
                )
            """.trimIndent())
        }
    }

    private val MIGRATION_39_40 = object : Migration(39, 40) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "settings", "trackingMode")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN trackingMode TEXT NOT NULL DEFAULT 'BALANCED'")
            }
        }
    }

    private val MIGRATION_38_39 = object : Migration(38, 39) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS geocode_cache (
                    latLonKey TEXT PRIMARY KEY NOT NULL,
                    address TEXT NOT NULL,
                    timestamp INTEGER NOT NULL
                )
            """.trimIndent())
        }
    }

    private val MIGRATION_37_38 = object : Migration(37, 38) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "status_logs", "arrivalTime")) {
                db.execSQL("ALTER TABLE status_logs ADD COLUMN arrivalTime INTEGER")
            }
        }
    }

    private val MIGRATION_36_37 = object : Migration(36, 37) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS places (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    emoji TEXT NOT NULL,
                    latitude REAL NOT NULL,
                    longitude REAL NOT NULL,
                    radiusMeters REAL NOT NULL DEFAULT 200.0
                )
            """.trimIndent())
        }
    }

    private val MIGRATION_35_36 = object : Migration(35, 36) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "messages", "thumbnailBase64")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN thumbnailBase64 TEXT")
            }
            if (!columnExists(db, "feed_posts", "thumbnailBase64")) {
                db.execSQL("ALTER TABLE feed_posts ADD COLUMN thumbnailBase64 TEXT")
            }
            if (!columnExists(db, "feed_posts", "parentPostUuid")) {
                db.execSQL("ALTER TABLE feed_posts ADD COLUMN parentPostUuid TEXT")
            }
        }
    }

    private val MIGRATION_34_35 = object : Migration(34, 35) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "settings", "myUuid")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN myUuid TEXT NOT NULL DEFAULT ''")
            }
            if (!columnExists(db, "settings", "partnerUuid")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN partnerUuid TEXT NOT NULL DEFAULT ''")
            }
            if (!columnExists(db, "feed_posts", "authorUuid")) {
                db.execSQL("ALTER TABLE feed_posts ADD COLUMN authorUuid TEXT NOT NULL DEFAULT ''")
            }
        }
    }

    private val MIGRATION_33_34 = object : Migration(33, 34) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "feed_posts", "mediaWidth")) {
                db.execSQL("ALTER TABLE feed_posts ADD COLUMN mediaWidth INTEGER NOT NULL DEFAULT 0")
            }
            if (!columnExists(db, "feed_posts", "mediaHeight")) {
                db.execSQL("ALTER TABLE feed_posts ADD COLUMN mediaHeight INTEGER NOT NULL DEFAULT 0")
            }
        }
    }

    private val MIGRATION_32_33 = object : Migration(32, 33) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "settings", "blueskyHandle")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN blueskyHandle TEXT NOT NULL DEFAULT ''")
            }
            if (!columnExists(db, "settings", "blueskyAppPassword")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN blueskyAppPassword TEXT NOT NULL DEFAULT ''")
            }
            if (!columnExists(db, "settings", "partnerBlueskyHandle")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN partnerBlueskyHandle TEXT NOT NULL DEFAULT ''")
            }
        }
    }

    private val MIGRATION_31_32 = object : Migration(31, 32) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // CalendarTaskEntity updates
            if (!columnExists(db, "calendar_tasks", "assignedTo")) {
                db.execSQL("ALTER TABLE calendar_tasks ADD COLUMN assignedTo TEXT")
            }

            // SettingsEntity updates
            if (!columnExists(db, "settings", "isBdsmModeEnabled")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN isBdsmModeEnabled INTEGER NOT NULL DEFAULT 0")
            }
            if (!columnExists(db, "settings", "bdsmRole")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN bdsmRole TEXT NOT NULL DEFAULT 'NONE'")
            }
        }
    }

    private val MIGRATION_30_31 = object : Migration(30, 31) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "settings", "connectionStatus")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN connectionStatus TEXT NOT NULL DEFAULT 'DISCONNECTED'")
            }
            if (!columnExists(db, "settings", "lastConnectionError")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN lastConnectionError TEXT")
            }
        }
    }

    private val MIGRATION_29_30 = object : Migration(29, 30) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // No schema changes between 29 and 30 based on AppDatabase.kt
            // Just ensuring version increment doesn't trigger fallback
        }
    }

    private val MIGRATION_27_28 = object : Migration(27, 28) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS app_logs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    timestamp INTEGER NOT NULL,
                    level TEXT NOT NULL,
                    tag TEXT NOT NULL,
                    message TEXT NOT NULL
                )
            """.trimIndent())
        }
    }

    private val MIGRATION_28_29 = object : Migration(28, 29) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // SettingsEntity updates
            if (!columnExists(db, "settings", "myRole")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN myRole TEXT NOT NULL DEFAULT 'NONE'")
            }
            if (!columnExists(db, "settings", "pairingToken")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN pairingToken TEXT")
            }
            if (!columnExists(db, "settings", "isPairingAuthorized")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN isPairingAuthorized INTEGER NOT NULL DEFAULT 0")
            }
            if (!columnExists(db, "settings", "lastSyncTimestamp")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN lastSyncTimestamp INTEGER NOT NULL DEFAULT 0")
            }

            // Sync Timestamps for Data Integrity
            if (!columnExists(db, "messages", "lastUpdated")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN lastUpdated INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE messages SET lastUpdated = timestamp")
            }
            if (!columnExists(db, "feed_posts", "lastUpdated")) {
                db.execSQL("ALTER TABLE feed_posts ADD COLUMN lastUpdated INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE feed_posts SET lastUpdated = timestamp")
            }
            if (!columnExists(db, "calendar_tasks", "lastUpdated")) {
                db.execSQL("ALTER TABLE calendar_tasks ADD COLUMN lastUpdated INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE calendar_tasks SET lastUpdated = timestamp")
            }
        }
    }

    private val MIGRATION_26_27 = object : Migration(26, 27) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "messages", "fileName")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN fileName TEXT")
            }
            if (!columnExists(db, "messages", "fileSize")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN fileSize INTEGER")
            }
            if (!columnExists(db, "messages", "expiresAt")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN expiresAt INTEGER")
            }
            if (!columnExists(db, "messages", "uploadProgress")) {
                db.execSQL("ALTER TABLE messages ADD COLUMN uploadProgress REAL NOT NULL DEFAULT 0.0")
            }
        }
    }

    private val MIGRATION_25_26 = object : Migration(25, 26) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "calendar_tasks", "mediaPath")) {
                db.execSQL("ALTER TABLE calendar_tasks ADD COLUMN mediaPath TEXT")
            }
            if (!columnExists(db, "calendar_tasks", "linkUrl")) {
                db.execSQL("ALTER TABLE calendar_tasks ADD COLUMN linkUrl TEXT")
            }
        }
    }

    private val MIGRATION_24_25 = object : Migration(24, 25) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "feed_posts", "reactionByMe")) {
                db.execSQL("ALTER TABLE feed_posts ADD COLUMN reactionByMe TEXT")
            }
            if (!columnExists(db, "feed_posts", "reactionByPartner")) {
                db.execSQL("ALTER TABLE feed_posts ADD COLUMN reactionByPartner TEXT")
            }
            if (!columnExists(db, "feed_posts", "replyCount")) {
                db.execSQL("ALTER TABLE feed_posts ADD COLUMN replyCount INTEGER NOT NULL DEFAULT 0")
            }
        }
    }

    private val MIGRATION_22_23 = object : Migration(22, 23) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS calendar_tasks (
                    uuid TEXT PRIMARY KEY NOT NULL,
                    title TEXT NOT NULL,
                    description TEXT NOT NULL,
                    creatorName TEXT NOT NULL,
                    creatorPhotoPath TEXT,
                    timestamp INTEGER NOT NULL,
                    dueDate INTEGER NOT NULL,
                    isCompleted INTEGER NOT NULL,
                    completedAt INTEGER,
                    isSynced INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
        }
    }

    private val MIGRATION_23_24 = object : Migration(23, 24) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Se já existir a tabela (do passo 23), garantimos que o campo dueDate existe
            // (Neste caso é redundante se o usuário pulou do 22 direto pro 24, 
            // mas o Room executa sequencialmente se definirmos 22-23 e 23-24)
        }
    }

    private val MIGRATION_21_22 = object : Migration(21, 22) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "status_logs", "onlineStatus")) {
                db.execSQL("ALTER TABLE status_logs ADD COLUMN onlineStatus TEXT")
            }
            if (!columnExists(db, "settings", "anniversaryDate")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN anniversaryDate INTEGER NOT NULL DEFAULT 0")
            }
        }
    }

    private val MIGRATION_20_21 = object : Migration(20, 21) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE feed_posts ADD COLUMN uuid TEXT NOT NULL DEFAULT ''")
            // Update existing rows with a random UUID if they are empty
            // SQLite doesn't have a built-in UUID function in all versions, 
            // but we can at least ensure they are not empty for uniqueness
            db.execSQL("UPDATE feed_posts SET uuid = hex(randomblob(16)) WHERE uuid = ''")
        }
    }

    private val MIGRATION_19_20 = object : Migration(19, 20) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE feed_posts ADD COLUMN authorPhotoPath TEXT")
        }
    }

    private val MIGRATION_18_19 = object : Migration(18, 19) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE settings ADD COLUMN myPhrase TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE settings ADD COLUMN myMood TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE settings ADD COLUMN myProfilePhotoPath TEXT")
            db.execSQL("ALTER TABLE settings ADD COLUMN partnerPhrase TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE settings ADD COLUMN partnerMood TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE settings ADD COLUMN partnerProfilePhotoPath TEXT")
        }
    }

    private val MIGRATION_17_18 = object : Migration(17, 18) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE feed_posts (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    authorName TEXT NOT NULL,
                    content TEXT NOT NULL,
                    timestamp INTEGER NOT NULL,
                    isSynced INTEGER NOT NULL,
                    isEdited INTEGER NOT NULL,
                    mediaType TEXT,
                    mediaUrl TEXT,
                    linkTitle TEXT,
                    linkDescription TEXT,
                    linkImage TEXT,
                    parentPostId INTEGER,
                    isHeartedByMe INTEGER NOT NULL,
                    isHeartedByPartner INTEGER NOT NULL
                )
            """.trimIndent())
            
            // Migrate existing mural posts to feed posts
            db.execSQL("""
                INSERT INTO feed_posts (id, authorName, content, timestamp, isSynced, isEdited, isHeartedByMe, isHeartedByPartner)
                SELECT id, authorName, content, timestamp, isSynced, isEdited, 0, 0 FROM mural_posts
            """.trimIndent())
        }
    }

    private val MIGRATION_16_17 = object : Migration(16, 17) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Room não permite alterar PK facilmente, então recriamos a tabela
            db.execSQL("""
                CREATE TABLE messages_new (
                    id TEXT PRIMARY KEY NOT NULL,
                    senderId TEXT NOT NULL,
                    text TEXT NOT NULL,
                    timestamp INTEGER NOT NULL,
                    editTimestamp INTEGER,
                    type TEXT NOT NULL,
                    mediaPath TEXT,
                    status TEXT NOT NULL,
                    isSynced INTEGER NOT NULL,
                    replyToId TEXT,
                    replyToText TEXT,
                    reaction TEXT,
                    isEdited INTEGER NOT NULL,
                    isDeleted INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
            
            // Copia dados antigos convertendo Long ID para String
            db.execSQL("""
                INSERT INTO messages_new (id, senderId, text, timestamp, type, mediaPath, status, isSynced, replyToId, replyToText, reaction, isEdited, isDeleted)
                SELECT CAST(id AS TEXT), senderId, text, timestamp, type, mediaPath, status, isSynced, CAST(replyToId AS TEXT), replyToText, reaction, isEdited, 0 FROM messages
            """.trimIndent())
            
            db.execSQL("DROP TABLE messages")
            db.execSQL("ALTER TABLE messages_new RENAME TO messages")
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
            if (!columnExists(db, "messages", "mediaPath")) {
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

    private val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // No-op: bridging gap from version 3 to 4 (schema at v3 unknown)
        }
    }

    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // No-op: bridging gap from version 2 to 3 (schema at v2 unknown)
        }
    }

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // No-op: bridging gap from version 1 to 2 (schema at v1 unknown)
        }
    }

    private val MIGRATION_48_49 = object : Migration(48, 49) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "settings", "linkCode")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN linkCode TEXT NOT NULL DEFAULT ''")
            }
            if (!columnExists(db, "settings", "linkUsedAt")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN linkUsedAt INTEGER NOT NULL DEFAULT 0")
            }
            if (!columnExists(db, "settings", "linkGeneratedAt")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN linkGeneratedAt INTEGER NOT NULL DEFAULT 0")
            }
        }
    }

    private val MIGRATION_49_50 = object : Migration(49, 50) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "settings", "showPersistentNotification")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN showPersistentNotification INTEGER NOT NULL DEFAULT 0")
            }
        }
    }

    private val MIGRATION_47_48 = object : Migration(47, 48) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS device_certs (
                    deviceUuid TEXT NOT NULL PRIMARY KEY,
                    alias TEXT NOT NULL,
                    subjectCn TEXT NOT NULL,
                    fingerprintSha256 TEXT NOT NULL,
                    notBefore INTEGER NOT NULL,
                    notAfter INTEGER NOT NULL,
                    keyAlgorithm TEXT NOT NULL DEFAULT 'RSA',
                    keySize INTEGER NOT NULL DEFAULT 2048,
                    serialNumber TEXT NOT NULL,
                    createdAt INTEGER NOT NULL,
                    isCurrent INTEGER NOT NULL DEFAULT 1
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS pinned_peer_certs (
                    partnerUuid TEXT NOT NULL PRIMARY KEY,
                    fingerprintSha256 TEXT NOT NULL,
                    pemBody TEXT NOT NULL,
                    subjectCn TEXT NOT NULL,
                    pairedAt INTEGER NOT NULL,
                    lastVerifiedAt INTEGER,
                    isTrusted INTEGER NOT NULL DEFAULT 1
                )
            """.trimIndent())
            if (!columnExists(db, "settings", "myCertFingerprint")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN myCertFingerprint TEXT")
            }
            if (!columnExists(db, "settings", "partnerCertFingerprint")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN partnerCertFingerprint TEXT")
            }
            if (!columnExists(db, "settings", "lastCertRotation")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN lastCertRotation INTEGER")
            }
            if (!columnExists(db, "settings", "vpnAutoConnect")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN vpnAutoConnect INTEGER NOT NULL DEFAULT 1")
            }
            if (!columnExists(db, "settings", "vpnLastConnectedAt")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN vpnLastConnectedAt INTEGER")
            }
        }
    }

    private val MIGRATION_50_51 = object : Migration(50, 51) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "settings", "mySurname")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN mySurname TEXT NOT NULL DEFAULT ''")
            }
            if (!columnExists(db, "settings", "myEmail")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN myEmail TEXT NOT NULL DEFAULT ''")
            }
            if (!columnExists(db, "settings", "myBirthDate")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN myBirthDate INTEGER NOT NULL DEFAULT 0")
            }
            if (!columnExists(db, "settings", "isOnboardingCompleted")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN isOnboardingCompleted INTEGER NOT NULL DEFAULT 0")
            }
            if (!columnExists(db, "settings", "tailscaleAuthKey")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN tailscaleAuthKey TEXT NOT NULL DEFAULT ''")
            }
        }
    }

    private val MIGRATION_51_52 = object : Migration(51, 52) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "settings", "partnerIpInput")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN partnerIpInput TEXT NOT NULL DEFAULT ''")
            }
            if (!columnExists(db, "settings", "pairingCodeInput")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN pairingCodeInput TEXT NOT NULL DEFAULT ''")
            }
        }
    }

    private val MIGRATION_52_53 = object : Migration(52, 53) {
        override fun migrate(db: SupportSQLiteDatabase) {
            if (!columnExists(db, "settings", "tailscaleHostname")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN tailscaleHostname TEXT NOT NULL DEFAULT ''")
            }
        }
    }

    private val MIGRATION_53_54 = object : Migration(53, 54) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // No-op: version bump only, no schema changes
        }
    }

    private val MIGRATION_54_55 = object : Migration(54, 55) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS user_profile (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    displayName TEXT NOT NULL DEFAULT '',
                    email TEXT NOT NULL DEFAULT '',
                    dateOfBirth TEXT NOT NULL DEFAULT '',
                    deviceHostname TEXT NOT NULL DEFAULT '',
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                )
            """.trimIndent())
            if (!columnExists(db, "settings", "userProfileId")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN userProfileId INTEGER")
            }
            if (!columnExists(db, "settings", "connectionHistory")) {
                db.execSQL("ALTER TABLE settings ADD COLUMN connectionHistory TEXT NOT NULL DEFAULT '[]'")
            }
        }
    }

    private fun tableExists(db: SupportSQLiteDatabase, tableName: String): Boolean {
        val cursor = db.query("SELECT count(*) FROM sqlite_master WHERE type='table' AND name='$tableName'")
        return cursor.moveToFirst() && cursor.getInt(0) > 0
    }

    private fun columnExists(db: SupportSQLiteDatabase, tableName: String, columnName: String): Boolean {
        val cursor = db.query("PRAGMA table_info($tableName)")
        val nameIndex = cursor.getColumnIndex("name")
        if (nameIndex != -1) {
            while (cursor.moveToNext()) {
                if (columnName == cursor.getString(nameIndex)) {
                    cursor.close()
                    return true
                }
            }
        }
        cursor.close()
        return false
    }
}
