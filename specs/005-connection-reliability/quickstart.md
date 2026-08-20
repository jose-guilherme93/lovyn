# Quickstart: Connection Reliability & Send Status

## Prerequisites

- Two Android devices (or emulators) with the app installed and paired
- Both devices on the same network (or reachable via configured IP)
- Debug build with StrictMode enabled (T001 from previous feature)

## Validation Scenarios

### Scenario 1: Send Status Visual Feedback

**Goal**: Verify every sent message shows correct status transitions.

**Steps**:
1. Open the chat on Device A
2. Send a text message → observe PENDING (clock/spinner) immediately
3. Wait for delivery → observe transition to SENT (single check) within 5 seconds
4. Device B receives the message → observe transition to DELIVERED (double check, blue) on Device A within 10 seconds
5. Device B opens the chat and the message is visible on screen → observe transition to READ (filled double check or distinct icon) on Device A within 5 seconds

**Expected**: All 4 status transitions visible. Each icon is unambiguous. Icons are consistently positioned (bottom-right of message bubble).

**To run**: Manual on paired devices. No automated test covers this end-to-end.

---

### Scenario 2: Upload Progress for Media

**Goal**: Verify media upload shows visible progress.

**Steps**:
1. On Device A, take a photo or select a large image (>5MB) from gallery
2. Send it via the chat
3. Observe the message bubble: a progress indicator (linear progress bar or percentage text) is visible during upload
4. Progress reaches 100% before the status transitions to SENT
5. Repeat for a video file and a voice note

**Expected**: Progress indicator visible inside/on the message bubble during SENDING_WITH_PROGRESS state. Indicator disappears or is replaced by the status icon when upload completes.

**To run**: Manual on paired devices. Large files ensure the progress window is long enough to observe.

---

### Scenario 3: Offline Queue & Auto-Send

**Goal**: Verify messages queue when offline and auto-send on reconnect.

**Steps**:
1. Enable Airplane Mode on Device A
2. Send 3 messages (text, image, file) → each shows PENDING status with "offline" indicator
3. Verify a pending count badge or banner shows "3 messages waiting to send"
4. Disable Airplane Mode (restore connectivity)
5. Within 30 seconds, observe all 3 messages transition to SENT → DELIVERED automatically (no manual retry)

**Expected**: No messages lost. All 3 transition without user intervention. Pending count clears.

**To run**: Manual on one device (airplane mode toggle). Monitor the chat list.

---

### Scenario 4: Connection Quality Indicator

**Goal**: Verify connection quality indicator updates correctly.

**Steps**:
1. With both devices online and the app open on Device A → observe green "connected" indicator in the chat screen top bar
2. Enable Airplane Mode on Device A → within 5 seconds, indicator changes to "offline" (red/orange) and shows a banner "offline — messages will be sent when connection returns"
3. Send a message while offline → it shows PENDING
4. Disable Airplane Mode → within 5 seconds, indicator returns to "connected" (green), pending message is sent automatically

**Expected**: Indicator updates within 5 seconds of each network state change. Indicator is visible from the chat screen (not just the home screen).

**To run**: Manual on one device. Toggle airplane mode, observe indicator.

---

### Scenario 5: Data Integrity Check

**Goal**: Verify checksum computation and on-demand verification.

**Steps**:
1. Send and receive at least 5 messages between two devices (mix of text and media)
2. On Device A, navigate to Settings → Data Integrity → "Verify All"
3. The system reports: "X messages verified, 0 mismatches" within 30 seconds
4. Manually corrupt a stored message in the database (simulate by editing the Room DB file using `adb shell`):
   ```bash
   adb shell
   sqlite3 /data/data/com.example.lovyn/databases/lovyn.db
   UPDATE messages SET text = 'CORRUPTED' WHERE id = '<some_message_id>';
   .exit
   ```
5. Run "Verify All" again → the corrupted message is flagged as a mismatch
6. The integrity warning icon appears on the corrupted message in the chat

**Expected**: On-demand integrity check detects corruption. Warning indicator shown on affected messages.

**To run**: Mixed manual + adb. Integrity worker can also be unit-tested.

---

### Scenario 6: Read Receipt Privacy Toggle

**Goal**: Verify read receipts can be disabled.

**Steps**:
1. With both devices online and read receipts enabled (default), Device B opens a message from Device A → Device A sees READ status
2. Device B navigates to Settings → Privacy → disable "Read Receipts"
3. Device A sends a new message to Device B
4. Device B opens and reads the message
5. Device A's status transitions to DELIVERED but does NOT transition to READ
6. Device B re-enables read receipts → next message sent from A to B shows READ when B views it

**Expected**: Toggle takes effect within 60 seconds. Messages sent after toggle-off never show READ. Messages sent before continue their existing status.

**To run**: Manual on two paired devices. Cross-check read status visibility on sender's screen.

---

## Automated Test Commands

```bash
# Run all unit tests (including new status/integrity tests)
./gradlew testDebugUnitTest

# Run lint to check for regressions
./gradlew lint

# Run specific test class
./gradlew testDebugUnitTest --tests "com.example.lovyn.ui.screens.ChatViewModelTest"
./gradlew testDebugUnitTest --tests "com.example.lovyn.worker.MessageSenderWorkerTest"
```

## Expected Baseline

- **Unit tests**: All existing 120+ tests pass (1 pre-existing failure unrelated to this feature). New tests for status transitions, DAO queries, checksum computation, and integrity verification pass.
- **Lint**: 0 new errors (4 pre-existing errors in MapViewModel.kt are unrelated).
- **StrictMode**: 0 thread violations during chat scroll simulation (requires manual device testing).
