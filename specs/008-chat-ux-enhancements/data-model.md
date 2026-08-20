# Data Model: Chat UX Enhancements

**Phase**: 1 | **Date**: 2026-06-15 | **Feature**: [spec.md](specs/008-chat-ux-enhancements/spec.md)

## Overview

No new database entities. All features reuse or extend existing data structures. Below are the affected entities and their modified semantics.

---

## 1. Message (Domain Model)

**File**: `app/src/main/java/com/example/lovyn/data/model/Message.kt`

No new fields. The existing `expiresAt` field is repurposed:

| Field | Type | Current | Changes |
|-------|------|---------|---------|
| `expiresAt` | `Long?` | Unused (field exists but no UI) | **Reused**: Set to `sendTimestamp + selectedDurationMs` when user activates timer. Existing `null` = no timer (backward compatible). |

**Validation**: `expiresAt` is set only when user explicitly selects a timer duration before sending. If no timer selected, `expiresAt` remains `null` — message is permanent.

---

## 2. MessageEntity (Room Entity)

**File**: `app/src/main/java/com/example/lovyn/data/local/entity/MessageEntity.kt`

Same as domain model — `expiresAt` field already exists. No database migration needed.

**DAO additions** (in `MessageDao.kt`):

```kotlin
// Query active (non-expired) messages excluding timed-out ones
@Query("SELECT * FROM messages WHERE chatId = :chatId AND isDeleted = 0 AND (expiresAt IS NULL OR expiresAt > :now) ORDER BY timestamp DESC LIMIT :limit OFFSET :offset")
fun getActiveMessages(chatId: String, now: Long, limit: Int, offset: Int): Flow<List<MessageEntity>>

// Find expired messages for cleanup
@Query("SELECT * FROM messages WHERE expiresAt IS NOT NULL AND expiresAt < :now AND isDeleted = 0")
suspend fun getExpiredMessages(now: Long): List<MessageEntity>

// Mark expired messages as deleted
@Query("UPDATE messages SET isDeleted = 1 WHERE expiresAt IS NOT NULL AND expiresAt < :now AND isDeleted = 0")
suspend fun markExpiredAsDeleted(now: Long): Int
```

---

## 3. ViewModel State

**File**: `app/src/main/java/com/example/lovyn/ui/screens/ChatViewModel.kt`

New state fields:

| Field | Type | Purpose |
|-------|------|---------|
| `isSelectAllMode` | `Boolean` | When true, newly loaded messages are auto-selected |
| `showTimerPicker` | `Boolean` | Controls visibility of timer duration bottom sheet |
| `selectedTimerDuration` | `TimerDuration?` | The duration chosen before sending current message |
| `showDeleteConfirmation` | `Boolean` | Controls visibility of bulk delete confirmation dialog |

New data type:

```kotlin
enum class TimerDuration(val label: String, val millis: Long) {
    HOURS_24("24h", 86_400_000L),
    DAYS_7("7 dias", 604_800_000L),
    DAYS_90("90 dias", 7_776_000_000L)
}
```

---

## 4. Message Status (Existing)

No changes. Timer messages use existing status flow (`PENDING → SENT → DELIVERED → READ`). On timer expiry, the message is soft-deleted (`isDeleted = true`) regardless of current status.

---

## 5. Data Flow Summary

```
User selects timer → ViewModel sets selectedTimerDuration
User sends message → ViewModel sets expiresAt = now + selectedTimerDuration.millis
                         → Repository saves MessageEntity with expiresAt
                         → WorkManager syncs to partner

Periodic check (on chat open / timer) → DAO.getExpiredMessages(now)
    → For each expired message:
        1. ViewModel sets isDeleted = true locally
        2. Media files deleted from local storage
        3. Best-effort sync notifies partner
```
