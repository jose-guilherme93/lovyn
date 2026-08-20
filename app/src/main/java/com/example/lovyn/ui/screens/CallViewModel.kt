package com.example.lovyn.ui.screens

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.model.CallState
import com.example.lovyn.data.model.CallUiState
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.sync.CallService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CallRingingState(
    val state: CallState = CallState.IDLE,
    val incomingCallerUuid: String? = null,
    val collisionLoser: Boolean = false,
    val ringingStartedAt: Long = 0L
)

class CallViewModel(application: Application) : AndroidViewModel(application) {
    private var callService: CallService? = null
    private var isBound = false
    private val serviceDeferred = kotlinx.coroutines.CompletableDeferred<CallService>()

    private val _uiState = MutableStateFlow(CallUiState())
    val uiState = _uiState.asStateFlow()

    private val _ringingState = MutableStateFlow(CallRingingState())
    val ringingState = _ringingState.asStateFlow()

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as CallService.CallBinder
            val srv = binder.getService()
            callService = srv
            isBound = true
            serviceDeferred.complete(srv)
            observeCallState()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            callService = null
            isBound = false
        }
    }

    init {
        val intent = Intent(application, CallService::class.java)
        application.bindService(intent, connection, Context.BIND_AUTO_CREATE)
    }

    private var timerJob: kotlinx.coroutines.Job? = null

    private fun observeCallState() {
        viewModelScope.launch {
            callService?.let { service ->
                combine(
                    listOf(
                        service.callState,
                        service.isMuted,
                        service.isSpeakerOn,
                        service.isRecording,
                        service.partnerNameFlow,
                        service.partnerPhotoFlow,
                        service.collisionDetected
                    )
                ) { args ->
                    val state = args[0] as CallState
                    val muted = args[1] as Boolean
                    val speakerOn = args[2] as Boolean
                    val recording = args[3] as Boolean
                    val name = args[4] as String
                    val photo = args[5] as String?
                    val collision = args[6] as Boolean

                    _uiState.update {
                        it.copy(
                            callState = state,
                            isMuted = muted,
                            isSpeakerOn = speakerOn,
                            isRecording = recording,
                            partnerName = name,
                            partnerPhoto = photo
                        )
                    }

                    _ringingState.update {
                        it.copy(state = state, collisionLoser = collision)
                    }

                    manageTimer(state)
                }.collect { }
            }
        }
    }

    private fun manageTimer(state: CallState) {
        if (state == CallState.CONNECTED) {
            if (timerJob == null) {
                timerJob = viewModelScope.launch {
                    _uiState.update { it.copy(elapsedSeconds = 0) }
                    while (true) {
                        delay(1000L)
                        _uiState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
                    }
                }
            }
        } else {
            timerJob?.cancel()
            timerJob = null
        }
    }

    fun initiateCall(partnerUuid: String, name: String) {
        viewModelScope.launch {
            try {
                val service = serviceDeferred.await()
                val settings = RepositoryProvider.getSettingsRepository(getApplication()).getSettingsSync()

                // T060: Call collision detection — check if incoming call is already ringing
                if (_ringingState.value.state == CallState.RINGING_INCOMING) {
                    val myUuid = settings?.myUuid ?: ""
                    val partnerUuidFromSettings = settings?.partnerUuid ?: ""

                    // Compare UUIDs alphabetically — higher UUID wins
                    if (myUuid > partnerUuidFromSettings) {
                        // We win — cancel incoming, place outgoing
                        _ringingState.update { it.copy(collisionLoser = false) }
                        service.startOutgoingCall(partnerUuid, name)
                    } else {
                        // We lose — keep incoming ringing
                        _ringingState.update { it.copy(collisionLoser = true) }
                        service.handleCollisionLoser()
                    }
                    return@launch
                }

                service.startOutgoingCall(partnerUuid, name)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun acceptCall() {
        callService?.acceptCall()
    }

    fun rejectCall() {
        callService?.terminateCall("Rejected by user")
    }

    fun endCall() {
        callService?.terminateCall()
    }

    fun toggleMute() {
        val newMute = !uiState.value.isMuted
        _uiState.update { it.copy(isMuted = newMute) }
        callService?.setMuted(newMute)
    }

    fun toggleSpeaker() {
        val newSpeaker = !uiState.value.isSpeakerOn
        _uiState.update { it.copy(isSpeakerOn = newSpeaker) }
        callService?.setSpeakerOn(newSpeaker)
    }

    fun isCallActive(): Boolean {
        val state = uiState.value.callState
        return state == CallState.CONNECTING_WEBRTC || state == CallState.CONNECTED ||
                state == CallState.RINGING_INCOMING || state == CallState.RINGING_OUTGOING
    }

    fun showIncomingScreen(): Boolean {
        return uiState.value.callState == CallState.RINGING_INCOMING ||
                uiState.value.callState == CallState.COLLISION_LOSER
    }

    fun showOutgoingScreen(): Boolean {
        return uiState.value.callState == CallState.RINGING_OUTGOING ||
                uiState.value.callState == CallState.CONNECTING_WEBRTC
    }

    fun showActiveCallScreen(): Boolean {
        return uiState.value.callState == CallState.CONNECTED
    }

    override fun onCleared() {
        super.onCleared()
        if (isBound) {
            getApplication<Application>().unbindService(connection)
            isBound = false
        }
    }
}
