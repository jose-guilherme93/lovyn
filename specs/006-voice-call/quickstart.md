# Quickstart: Voice Call via Tailscale

## Step 1 — Dependencies

Add to `gradle/libs.versions.toml`:
```toml
[versions]
webrtc = "1.0.32006"

[libraries]
webrtc = { group = "org.webrtc", name = "google-webrtc", version.ref = "webrtc" }
```

Add to `app/build.gradle.kts`:
```kotlin
implementation(libs.webrtc)
```

## Step 2 — Manifest

Add to `app/src/main/AndroidManifest.xml`:
```xml
<uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />
<uses-permission android:name="android.permission.BLUETOOTH" />
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />

<service
    android:name=".sync.CallService"
    android:enabled="true"
    android:exported="false"
    android:foregroundServiceType="microphone|connectedDevice" />

<activity
    android:name=".ui.CallActivity"
    android:exported="false"
    android:launchMode="singleTop"
    android:showWhenLocked="true"
    android:turnScreenOn="true"
    android:theme="@android:style/Theme.NoTitleBar.Fullscreen" />
```

## Step 3 — Create Data Model

1. Create `data/model/CallModels.kt` with `CallState`, `CallDirection`, `CallUiState`, signaling data classes
2. Create `data/local/entity/CallLogEntity.kt`
3. Create `data/local/dao/CallDao.kt`
4. Add `CallDao` to `AppDatabase.kt`
5. Add MIGRATION_44_45 to `DatabaseProvider.kt`
6. Add `callDao` to `RepositoryProvider.kt`

## Step 4 — Signaling

1. Create `network/CallSignalingManager.kt` — wraps Ktor HTTP client calls to `/call/*` endpoints
2. Add 4 POST handlers to `LovynSyncServer.kt`: `/call/offer`, `/call/answer`, `/call/ice_candidate`, `/call/hangup`
3. Create `sync/WebRTCManager.kt` — PeerConnectionFactory init, PeerConnection lifecycle, audio track setup

## Step 5 — Recording

Create `sync/CallRecorder.kt`:
- Uses `MediaRecorder(AudioSource.VOICE_COMMUNICATION)` for bidirectional audio capture
- Output format: AAC in MP4 container
- File path: `{externalFilesDir}/Music/calls/call_{callId}.aac`
- Start on `CONNECTED` state, stop on `ENDED` or `MISSED`
- Handle errors: storage full → stop + flag partial recording
- Recording indicator in `ActiveCallScreen` composable

## Step 6 — Service

Create `sync/CallService.kt`:
- Foreground service with `FOREGROUND_SERVICE_TYPE_MICROPHONE`
- Own notification channel ("lovyn_call_channel")
- WebRTC audio processing on dedicated HandlerThread
- Audio focus handling
- Bluetooth SCO support
- Proximity sensor wake lock
- Lifecycle owner for CallRecorder (start/stop recording on call state changes)

## Step 6 — UI

1. Create `ui/screens/CallViewModel.kt`
2. Create call screen composables (`IncomingCallScreen`, `ActiveCallScreen`)
3. Create `ui/CallActivity.kt` (full-screen, singleTop)
4. Add call button to `ChatTopBar`

## Step 7 — Test

Run unit tests:
```bash
./gradlew :app:testDebugUnitTest --tests "*Call*"
```

Manual E2E test with two devices on same Tailscale network:
1. Open chat on Device A
2. Tap call button
3. Verify Device B shows incoming call UI
4. Accept on Device B
5. Verify bidirectional audio
6. Tap end call on either side
7. Verify call appears in PartnerProfileScreen history
