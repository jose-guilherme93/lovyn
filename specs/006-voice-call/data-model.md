# Data Model: Chamada de Voz Peer-to-Peer via Tailscale

## Overview

Introduces one new entity (`CallLogEntity`), one new enum (`CallState`), and several runtime classes for WebRTC and signaling management. No existing entities are modified.

## New Entity: CallLogEntity

**File**: (new) `app/src/main/java/com/example/lovyn/data/local/entity/CallLogEntity.kt`

```kotlin
@Entity(tableName = "call_log")
data class CallLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val partnerUuid: String,
    val direction: CallDirection,
    val state: CallState,
    val startedAt: Long,
    val endedAt: Long? = null,
    val durationSeconds: Int? = null
)
```

| Column | Type | Description |
|--------|------|-------------|
| `id` | TEXT (PK) | UUID string |
| `partnerUuid` | TEXT | UUID of the call partner (from Settings) |
| `direction` | TEXT | `INCOMING` or `OUTGOING` |
| `state` | TEXT | One of `RINGING`, `CONNECTING`, `CONNECTED`, `ENDED`, `MISSED`, `REJECTED` |
| `startedAt` | INTEGER | Timestamp when call was initiated (epoch millis) |
| `endedAt` | INTEGER? | Timestamp when call ended (null if ongoing) |
| `durationSeconds` | INTEGER? | Computed on end; null if missed |
| `recordingFilePath` | TEXT? | Absolute path to the AAC recording file. Null if no recording (missed/rejected) or recording failed. |

## New Enum: CallState

**File**: (new or in `data/model/CallModels.kt`)

```kotlin
enum class CallState {
    IDLE,         // No active call
    RINGING,       // Incoming call received, user hasn't answered
    CONNECTING,    // Call accepted, WebRTC connecting
    CONNECTED,     // WebRTC peer connection established, audio flowing
    ENDED,         // Call ended normally by either side
    MISSED,        // Incoming call not answered (timeout or app killed)
    REJECTED       // Incoming call explicitly rejected
}
```

## New Enum: CallDirection

```kotlin
enum class CallDirection {
    INCOMING,
    OUTGOING
}
```

## New DAO: CallDao

**File**: (new) `app/src/main/java/com/example/lovyn/data/local/dao/CallDao.kt`

```kotlin
@Dao
interface CallDao {
    @Query("SELECT * FROM call_log WHERE partnerUuid = :partnerUuid ORDER BY startedAt DESC")
    fun getCallHistory(partnerUuid: String): Flow<List<CallLogEntity>>

    @Query("SELECT * FROM call_log ORDER BY startedAt DESC LIMIT 50")
    fun getRecentCalls(): Flow<List<CallLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCall(call: CallLogEntity)

    @Query("UPDATE call_log SET state = :state, endedAt = :endedAt, durationSeconds = :duration WHERE id = :callId")
    suspend fun updateCall(callId: String, state: CallState, endedAt: Long, duration: Int)

    @Query("UPDATE call_log SET state = :state WHERE id = :callId")
    suspend fun updateCallState(callId: String, state: CallState)
}
```

## Video Anticipation Hooks

Although v1 is audio-only, the architecture must anticipate video extension without breaking changes:

1. **PeerConnection**: Create with both audio and video `MediaTransceiver` (video transceiver set to `RtpTransceiver.RtpTransceiverDirection.INACTIVE`).
2. **EglBase**: Initialize `EglBase.create()` during `PeerConnectionFactory` setup (required for video rendering in future).
3. **Signaling**: SDP offers/answers include both audio and video media sections (video m-line with `port 0` or `INACTIVE` direction).
4. **CallUiState**: Future video state fields (e.g., `isVideoEnabled`) can be added without migrating existing data.

## Runtime State: CallUiState

**File**: (new) `app/src/main/java/com/example/lovyn/data/model/CallModels.kt`

```kotlin
data class CallUiState(
    val callState: CallState = CallState.IDLE,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val elapsedSeconds: Int = 0,
    val partnerName: String = "",
    val errorMessage: String? = null
)
```

## Runtime Class: SignalingMessage

**File**: (new) `app/src/main/java/com/example/lovyn/data/model/CallModels.kt`

```kotlin
@Serializable
data class CallOffer(
    val sessionDescription: String,
    val type: String  // "offer"
)

@Serializable
data class CallAnswer(
    val sessionDescription: String,
    val type: String  // "answer"
)

@Serializable
data class IceCandidateMessage(
    val sdp: String,
    val sdpMid: String,
    val sdpMLineIndex: Int
)

@Serializable
data class CallHangup(
    val callId: String
)
```

## Migration: MIGRATION_44_45

```sql
CREATE TABLE IF NOT EXISTS call_log (
    id TEXT NOT NULL PRIMARY KEY,
    partnerUuid TEXT NOT NULL,
    direction TEXT NOT NULL,
    state TEXT NOT NULL,
    startedAt INTEGER NOT NULL,
    endedAt INTEGER,
    durationSeconds INTEGER
);
```

No ALTER TABLE statements needed — this is a new table.

## Migration: MIGRATION_44_45 (with recording column)

```sql
CREATE TABLE IF NOT EXISTS call_log (
    id TEXT NOT NULL PRIMARY KEY,
    partnerUuid TEXT NOT NULL,
    direction TEXT NOT NULL,
    state TEXT NOT NULL,
    startedAt INTEGER NOT NULL,
    endedAt INTEGER,
    durationSeconds INTEGER,
    recordingFilePath TEXT
);
```

## Validation Rules

| Field | Rule |
|-------|------|
| `CallState` | Transitions: IDLE→RINGING→CONNECTING→CONNECTED→ENDED. MISSED/REJECTED are terminal from RINGING. |
| `durationSeconds` | Must be null when `state` is `MISSED` or `REJECTED`. Must be non-null when `state` is `ENDED`. |
| `partnerUuid` | Must match a known partner UUID in SettingsEntity. |
| `CallLogEntity.startedAt` | Must be set at call initiation time, before signaling begins. |
