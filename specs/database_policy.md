# Database Policy

- **Status**: `Final`
- **Author**: `AI Agent`
- **Created Date**: `2026-06-10`
- **Last Updated**: `2026-06-11`

---

## Cardinal Rules

1. **Never delete the database.** Even during development, use migrations to evolve the schema.
2. **Data integrity is always more important than convenience.**
3. **Always write a Room migration** when adding, modifying, or removing entity fields.
4. **`fallbackToDestructiveMigration()` is forbidden**. It was removed in T040 and replaced with proper no-op migrations for the initial gap (1→4) + a complete migration chain (4→40). If an unrecognized DB version is encountered, Room will throw an exception rather than silently delete data — this is the safer behavior.

## Migration Workflow

1. Bump the database version in `AppDatabase`:
   ```kotlin
   @Database(entities = [...], version = N) // increment from current
   ```
2. Write a `Migration` object with the SQL `ALTER TABLE` statements:
   ```kotlin
   val MIGRATION_A_B = object : Migration(A, B) {
       override fun migrate(database: SupportSQLiteDatabase) {
           database.execSQL("ALTER TABLE messages ADD COLUMN is_edited INTEGER NOT NULL DEFAULT 0")
       }
   }
   ```
3. Add the migration to `DatabaseProvider.addMigrations()`:
   ```kotlin
   .addMigrations(MIGRATION_A_B)
   ```
4. Test the migration path in an instrumented test using an in-memory database.

## Schema Version History

| From | To | Description |
|------|----|-------------|
| 1 | 2 | No-op (initial gap — exact schema at v1 unknown) |
| 2 | 3 | No-op (initial gap) |
| 3 | 4 | No-op (initial gap) |
| 4 | 5 | Add `status` column to messages |
| 5 | 6 | Add `mediaPath` column to messages |
| 6 | 7 | Add `partnerAddress` to settings |
| 7 | 8 | Rebuild chat_settings table (String PK) |
| 8 | 9 | Add `lastPartnerSeen` to settings |
| 9 | 10 | Add `replyToId`, `replyToText` to messages |
| 10 | 11 | Add `partnerBubbleColor` to chat_settings |
| 11 | 12 | Add `wallpaperPath` to chat_settings |
| 12 | 13 | Add `meetingDate` to settings; `isCharging`, `movementState`, `mood` to status_logs |
| 13 | 14 | Create `mural_posts` table |
| 14 | 15 | Add `reaction` to messages |
| 15 | 16 | Add `isEdited` to messages and mural_posts |
| 16 | 17 | Migrate message PK from Long to String; create `feed_posts` from mural_posts |
| 17 | 18 | Create `feed_posts` table |
| 18 | 19 | Add profile/phrase/mood fields to settings |
| 19 | 20 | Add `authorPhotoPath` to feed_posts |
| 20 | 21 | Add `uuid` to feed_posts |
| 21 | 22 | Add `onlineStatus` to status_logs; `anniversaryDate` to settings |
| 22 | 23 | Create `calendar_tasks` table |
| 23 | 24 | No-op (bridge) |
| 24 | 25 | Add `reactionByMe`, `reactionByPartner`, `replyCount` to feed_posts |
| 25 | 26 | Add `mediaPath`, `linkUrl` to calendar_tasks |
| 26 | 27 | Add `fileName`, `fileSize`, `expiresAt`, `uploadProgress` to messages |
| 27 | 28 | Create `app_logs` table |
| 28 | 29 | Add role/pairing fields to settings; `lastUpdated` to messages/feed_posts/calendar_tasks |
| 29 | 30 | No-op (version alignment) |
| 30 | 31 | Add `connectionStatus`, `lastConnectionError` to settings |
| 31 | 32 | Add `assignedTo` to calendar_tasks; BDSM fields to settings |
| 32 | 33 | Add Bluesky fields to settings |
| 33 | 34 | Add `mediaWidth`, `mediaHeight` to feed_posts |
| 34 | 35 | Add `myUuid`, `partnerUuid` to settings; `authorUuid` to feed_posts |
| 35 | 36 | Add `thumbnailBase64` to messages/feed_posts; `parentPostUuid` to feed_posts |
| 36 | 37 | Create `places` table |
| 37 | 38 | Add `arrivalTime` to status_logs |
| 38 | 39 | Create `geocode_cache` table |
| 39 | 40 | Add `trackingMode` to settings |

## Migration Testing

- Create a test that builds the database at the old version, inserts sample data, runs the migration, and verifies the data is intact.
- Verify both schema changes and data preservation.

## What Not to Do

| Forbidden | Why |
| :--- | :--- |
| `fallbackToDestructiveMigration()` | Silently wipes all user data across all tables. |
| Dropping and recreating tables | Destroys existing rows. Use `ALTER TABLE` or additive migrations. |
| Deleting `*.db` or `*.db-wal` files | Destroys user data irrecoverably. |
| Renaming entities without migration | Room crashes on startup. Use explicit `ALTER TABLE RENAME`. |

## Adding New Entities

- Add the new `@Entity` data class.
- Add it to the `entities` array in `@Database`.
- Write a migration that creates the new table:
  ```kotlin
  database.execSQL("CREATE TABLE IF NOT EXISTS new_table (id INTEGER PRIMARY KEY, ...)")
  ```
- Bump the version and register the migration.

## Removing Columns

Room does not support column removal directly. Strategy:
1. Create a new table with the desired schema.
2. Copy data from the old table to the new one.
3. Drop the old table.
4. Rename the new table to the original name.

## Schema Export

Room generates schema JSON in `app/schemas/`. Commit these files to version control to track schema history.
