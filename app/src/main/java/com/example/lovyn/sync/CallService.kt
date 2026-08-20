package com.example.lovyn.sync

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.lovyn.MainActivity
import com.example.lovyn.R
import com.example.lovyn.data.model.CallState
import com.example.lovyn.data.model.CallUiState
import com.example.lovyn.data.model.IceCandidateMessage
import androidx.core.app.Person
import com.example.lovyn.network.CallSignalingManager
import com.example.lovyn.ui.CallActivity
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.data.local.entity.CallLogEntity
import com.example.lovyn.data.model.CallDirection
import com.example.lovyn.notification.NotificationHelper
import org.webrtc.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class CallService : Service(), PeerConnection.Observer {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var webRTCManager: WebRTCManager? = null
    private var signalingManager: CallSignalingManager? = null
    private var callRecorder: CallRecorder? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var proximityWakeLock: PowerManager.WakeLock? = null
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var scoBroadcastReceiver: BroadcastReceiver? = null
    private var isScoConnected: Boolean = false
    
    private val _callState = MutableStateFlow(CallState.IDLE)
    val callState = _callState.asStateFlow()
    
    private val _isMuted = MutableStateFlow(false)
    val isMuted = _isMuted.asStateFlow()
    
    private val _isSpeakerOn = MutableStateFlow(false)
    val isSpeakerOn = _isSpeakerOn.asStateFlow()
    
    private val _isRecording = MutableStateFlow(false)
    val isRecording = _isRecording.asStateFlow()

    private val _partnerName = MutableStateFlow("Parceiro")
    val partnerNameFlow = _partnerName.asStateFlow()

    private val _partnerPhoto = MutableStateFlow<String?>(null)
    val partnerPhotoFlow = _partnerPhoto.asStateFlow()

    // T060: Collision detection state
    private val _collisionDetected = MutableStateFlow(false)
    val collisionDetected = _collisionDetected.asStateFlow()

    private var currentCallId: String? = null
    
    private var callTimeoutJob: Job? = null
    private var retryCount = 0
    private val maxRetries = 2
    private val retryIntervalMs = 5000L
    private val callTimeoutMs = 30000L

    private var networkLostTime: Long = 0
    private val iceRestartThresholdMs = 15000L

    inner class CallBinder : Binder() {
        fun getService(): CallService = this@CallService
    }

    override fun onBind(intent: Intent?): IBinder = CallBinder()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "END_CALL" -> terminateCall()
            "ACCEPT_CALL" -> acceptCall()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onCreate() {
        super.onCreate()
        NotificationHelper(this)

        signalingManager = RepositoryProvider.getCallSignalingManager(this)
        webRTCManager = WebRTCManager(this, this)
        callRecorder = CallRecorder(this)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        setupSignalingListeners()
        setupAudio()
        setupNetworkCallback()
    }

    private fun setupAudio() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        proximityWakeLock = powerManager.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "Lovyn:CallProximity")

        // T059: Audio routing — earpiece by default for voice calls
        audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
        audioManager?.isSpeakerphoneOn = false
    }

    private fun setupNetworkCallback() {
        val vpnManager = RepositoryProvider.getVpnTunnelManager(this)
        serviceScope.launch {
            vpnManager.state.collect { vpnState ->
                if (vpnState.status == VpnConnectionStatus.CONNECTED && _callState.value == CallState.CONNECTED) {
                    com.example.lovyn.util.Logger.net(this@CallService, "VPN reconectada durante chamada. Reiniciando ICE.")
                    webRTCManager?.restartIce()
                }
            }
        }

        networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (networkLostTime > 0 && System.currentTimeMillis() - networkLostTime < iceRestartThresholdMs) {
                    serviceScope.launch {
                        webRTCManager?.restartIce()
                    }
                }
                networkLostTime = 0
            }

            override fun onLost(network: Network) {
                networkLostTime = System.currentTimeMillis()
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        connectivityManager?.registerNetworkCallback(request, networkCallback!!)
    }

    private fun setupBluetoothSco() {
        scoBroadcastReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED) {
                    isScoConnected = when (intent.getIntExtra(AudioManager.EXTRA_SCO_AUDIO_STATE, -1)) {
                        AudioManager.SCO_AUDIO_STATE_CONNECTED -> true
                        AudioManager.SCO_AUDIO_STATE_DISCONNECTED -> false
                        else -> isScoConnected
                    }
                }
            }
        }
        val filter = IntentFilter(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(scoBroadcastReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(scoBroadcastReceiver, filter)
        }
    }

    private fun setupSignalingListeners() {
        LovynSyncServer.onCallOfferReceived = { offer ->
            serviceScope.launch {
                handleIncomingOffer(offer)
            }
        }
        LovynSyncServer.onCallAnswerReceived = { answer ->
            serviceScope.launch {
                handleIncomingAnswer(answer)
            }
        }
        LovynSyncServer.onIceCandidateReceived = { candidate ->
            serviceScope.launch {
                webRTCManager?.addIceCandidate(candidate)
            }
        }
        LovynSyncServer.onCallHangupReceived = {
            serviceScope.launch {
                terminateCall()
            }
        }
    }

    private fun showCallNotification(state: String) {
        val intent = Intent(this, CallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val endCallIntent = Intent(this, CallService::class.java).apply {
            action = "END_CALL"
        }
        val endCallPendingIntent = PendingIntent.getService(
            this, 1, endCallIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val acceptCallIntent = Intent(this, CallService::class.java).apply {
            action = "ACCEPT_CALL"
        }
        val acceptCallPendingIntent = PendingIntent.getService(
            this, 2, acceptCallIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, "lovyn_call_channel")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(_partnerName.value)
            .setContentText(state)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .setFullScreenIntent(pendingIntent, true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val person = Person.Builder()
                .setName(_partnerName.value)
                .build()
            
            val style = if (_callState.value == CallState.RINGING_INCOMING) {
                NotificationCompat.CallStyle.forIncomingCall(person, endCallPendingIntent, acceptCallPendingIntent)
            } else {
                NotificationCompat.CallStyle.forOngoingCall(person, endCallPendingIntent)
            }
            builder.setStyle(style)
        } else {
            if (_callState.value == CallState.RINGING_INCOMING) {
                builder.addAction(android.R.drawable.ic_menu_call, "Atender", acceptCallPendingIntent)
            }
            builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, "Encerrar", endCallPendingIntent)
        }

        startForeground(1005, builder.build())
    }

    suspend fun startOutgoingCall(partnerUuid: String, name: String) {
        _collisionDetected.value = false
        val settings = RepositoryProvider.getSettingsRepository(this).getSettingsSync()
        _partnerName.value = settings?.partnerName ?: name
        _partnerPhoto.value = settings?.partnerProfilePhotoPath
        currentCallId = UUID.randomUUID().toString()
        startedAt = System.currentTimeMillis()
        retryCount = 0
        _callState.value = CallState.RINGING_OUTGOING

        val callDao = RepositoryProvider.getCallDao(this)
        callDao.insertCall(CallLogEntity(
            id = currentCallId!!,
            partnerUuid = partnerUuid,
            direction = CallDirection.OUTGOING,
            state = CallState.RINGING_OUTGOING,
            startedAt = startedAt
        ))

        showCallNotification("Chamando...")

        if (com.example.lovyn.util.DebugModeProvider.isDebugMode(this)) {
            simulateCallLoopback()
            return
        }

        webRTCManager?.createPeerConnection()
        sendOfferWithRetry()
        startCallTimeout()
    }

    private fun simulateCallLoopback() {
        callTimeoutJob?.cancel()
        callTimeoutJob = serviceScope.launch {
            delay(1500)
            _callState.value = CallState.CONNECTED
            val callDao = RepositoryProvider.getCallDao(this@CallService)
            callDao.updateCallState(currentCallId ?: "", CallState.CONNECTED)
            requestAudioFocus()
            setupBluetoothSco()
            audioManager?.startBluetoothSco()
            try {
                recordingPath = callRecorder?.startRecording(currentCallId ?: "")
            } catch (_: Exception) {}
            _isRecording.value = recordingPath != null
            showCallNotification("Conectado")
        }
    }

    private fun sendOfferWithRetry() {
        webRTCManager?.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(p0: SessionDescription?) {
                val desc = p0 ?: return
                serviceScope.launch {
                    webRTCManager?.setLocalDescription(desc, object : SimpleSdpObserver() {})
                    val success = signalingManager?.sendOffer(com.example.lovyn.data.model.CallOffer(desc.description))
                    if (success != true) {
                        if (retryCount < maxRetries) {
                            retryCount++
                            serviceScope.launch {
                                delay(retryIntervalMs)
                                sendOfferWithRetry()
                            }
                        } else {
                            serviceScope.launch {
                                handleCallTimeout()
                            }
                        }
                    }
                }
            }

            override fun onCreateFailure(p0: String?) {
                serviceScope.launch {
                    if (retryCount < maxRetries) {
                        retryCount++
                        delay(retryIntervalMs)
                        sendOfferWithRetry()
                    } else {
                        handleCallTimeout()
                    }
                }
            }
        })
    }

    private fun startCallTimeout() {
        callTimeoutJob?.cancel()
        callTimeoutJob = serviceScope.launch {
            delay(callTimeoutMs)
            if (_callState.value == CallState.RINGING_OUTGOING || _callState.value == CallState.RINGING_INCOMING ||
                _callState.value == CallState.CONNECTING_WEBRTC) {
                handleCallTimeout()
            }
        }
    }

    private suspend fun handleCallTimeout() {
        if (_callState.value == CallState.RINGING_OUTGOING || _callState.value == CallState.RINGING_INCOMING ||
            _callState.value == CallState.CONNECTING_WEBRTC) {
            _callState.value = CallState.DECLINED
            val callDao = RepositoryProvider.getCallDao(this)
            val callId = currentCallId ?: ""
            callDao.updateCallState(callId, CallState.DECLINED)
            showMissedCallNotification()
            cleanup()
        }
    }

    private fun showMissedCallNotification() {
        val intent = Intent(this, CallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, "lovyn_call_channel")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Chamada perdida")
            .setContentText("Chamada de ${_partnerName.value} não foi atendida")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()
        val manager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(1006, notification)
    }

    private suspend fun handleIncomingOffer(offer: com.example.lovyn.data.model.CallOffer) {
        // T060/T061: Collision detection
        if (_callState.value == CallState.RINGING_OUTGOING) {
            val settings = RepositoryProvider.getSettingsRepository(this).getSettingsSync()
            val myUuid = settings?.myUuid ?: ""
            val partnerUuid = settings?.partnerUuid ?: ""

            if (myUuid > partnerUuid) {
                // We win — continue our outgoing call, reject incoming
                signalingManager?.sendHangup(com.example.lovyn.data.model.CallHangup(currentCallId ?: ""))
                return
            } else {
                // We lose — cancel outgoing, accept incoming
                handleCollisionLoser()
                processIncomingOffer(offer)
                return
            }
        }

        if (_callState.value != CallState.IDLE) {
            signalingManager?.sendHangup(com.example.lovyn.data.model.CallHangup("busy"))
            return
        }

        processIncomingOffer(offer)
    }

    private suspend fun processIncomingOffer(offer: com.example.lovyn.data.model.CallOffer) {
        val settings = RepositoryProvider.getSettingsRepository(this).getSettingsSync()
        _partnerName.value = settings?.partnerName ?: "Parceiro"
        _partnerPhoto.value = settings?.partnerProfilePhotoPath
        
        currentCallId = UUID.randomUUID().toString()
        startedAt = System.currentTimeMillis()
        _callState.value = CallState.RINGING_INCOMING

        val callDao = RepositoryProvider.getCallDao(this)
        callDao.insertCall(CallLogEntity(
            id = currentCallId!!,
            partnerUuid = settings?.partnerUuid ?: "",
            direction = CallDirection.INCOMING,
            state = CallState.RINGING_INCOMING,
            startedAt = startedAt
        ))

        // T062: Full-screen intent via notification
        showCallNotification("Chamada recebida")
        
        tempOffer = offer
        startCallTimeout()
    }

    // T061: Handle COLLISION_LOSER transition
    fun handleCollisionLoser() {
        serviceScope.launch {
            _collisionDetected.value = true
            com.example.lovyn.util.Logger.net(this@CallService, "Colisão detectada. UUID menor. Convertendo para chamada recebida.")
        }
    }

    private var tempOffer: com.example.lovyn.data.model.CallOffer? = null
    private var recordingPath: String? = null
    private var startedAt: Long = 0

    fun acceptCall() {
        val offer = tempOffer ?: return
        serviceScope.launch {
            val callDao = RepositoryProvider.getCallDao(this@CallService)
            callDao.updateCallState(currentCallId ?: "", CallState.CONNECTING_WEBRTC)

            _callState.value = CallState.CONNECTING_WEBRTC
            webRTCManager?.createPeerConnection()
            webRTCManager?.setRemoteDescription(
                SessionDescription(SessionDescription.Type.OFFER, offer.sessionDescription),
                object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        webRTCManager?.createAnswer(object : SimpleSdpObserver() {
                            override fun onCreateSuccess(p0: SessionDescription?) {
                                val desc = p0 ?: return
                                serviceScope.launch {
                                    webRTCManager?.setLocalDescription(desc, object : SimpleSdpObserver() {})
                                    signalingManager?.sendAnswer(com.example.lovyn.data.model.CallAnswer(desc.description))
                                }
                            }
                        })
                    }
                }
            )
        }
    }

    private fun handleIncomingAnswer(answer: com.example.lovyn.data.model.CallAnswer) {
        webRTCManager?.setRemoteDescription(
            SessionDescription(SessionDescription.Type.ANSWER, answer.sessionDescription),
            object : SimpleSdpObserver() {}
        )
    }

    fun setMuted(muted: Boolean) {
        _isMuted.value = muted
        webRTCManager?.setAudioEnabled(!muted)
    }

    fun setSpeakerOn(on: Boolean) {
        _isSpeakerOn.value = on
        // T059: Audio routing — toggle between earpiece and speaker
        audioManager?.isSpeakerphoneOn = on
        if (on) {
            audioManager?.stopBluetoothSco()
            audioManager?.mode = AudioManager.MODE_NORMAL
        } else {
            audioManager?.startBluetoothSco()
            audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
        }
    }

    fun terminateCall(reason: String? = null) {
        callTimeoutJob?.cancel()
        serviceScope.launch {
            signalingManager?.sendHangup(com.example.lovyn.data.model.CallHangup(currentCallId ?: ""))
            cleanup()
        }
    }

    private fun cleanup() {
        callTimeoutJob?.cancel()
        val endedAt = System.currentTimeMillis()
        val duration = ((endedAt - startedAt) / 1000).toInt()
        val finalState = if (_callState.value == CallState.CONNECTED) CallState.DISCONNECTED else _callState.value
        
        abandonAudioFocus()
        if (proximityWakeLock?.isHeld == true) proximityWakeLock?.release()
        
        try {
            audioManager?.stopBluetoothSco()
        } catch (_: Exception) {}
        
        try {
            scoBroadcastReceiver?.let { unregisterReceiver(it) }
        } catch (_: Exception) {}
        
        try {
            networkCallback?.let { connectivityManager?.unregisterNetworkCallback(it) }
        } catch (_: Exception) {}

        _collisionDetected.value = false

        serviceScope.launch {
            val callDao = RepositoryProvider.getCallDao(this@CallService)
            callDao.updateCallEnd(currentCallId ?: "", finalState, endedAt, duration, recordingPath)
        }

        callRecorder?.stopRecording()
        webRTCManager?.close()
        _callState.value = CallState.IDLE
        _isMuted.value = false
        _isSpeakerOn.value = false
        _isRecording.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    // PeerConnection.Observer implementation
    override fun onIceCandidate(candidate: IceCandidate) {
        serviceScope.launch {
            signalingManager?.sendIceCandidate(IceCandidateMessage(candidate.sdp, candidate.sdpMid, candidate.sdpMLineIndex))
        }
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val playbackAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(playbackAttributes)
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener { focusChange ->
                    when (focusChange) {
                        AudioManager.AUDIOFOCUS_LOSS -> {
                            webRTCManager?.setAudioEnabled(false)
                            audioManager?.setStreamVolume(
                                AudioManager.STREAM_VOICE_CALL, 0, 0
                            )
                        }
                        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                            webRTCManager?.setAudioEnabled(false)
                        }
                        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                            audioManager?.setStreamVolume(
                                AudioManager.STREAM_VOICE_CALL,
                                (audioManager?.getStreamVolume(AudioManager.STREAM_VOICE_CALL) ?: 5) / 2,
                                0
                            )
                        }
                        AudioManager.AUDIOFOCUS_GAIN -> {
                            webRTCManager?.setAudioEnabled(true)
                            audioManager?.setStreamVolume(
                                AudioManager.STREAM_VOICE_CALL,
                                audioManager?.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL) ?: 5,
                                0
                            )
                        }
                    }
                }
                .build()
            focusRequest?.let { audioManager?.requestAudioFocus(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager?.requestAudioFocus(null, AudioManager.STREAM_VOICE_CALL, AudioManager.AUDIOFOCUS_GAIN)
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager?.abandonAudioFocus(null)
        }
    }

    override fun onConnectionChange(newState: PeerConnection.PeerConnectionState) {
        when (newState) {
            PeerConnection.PeerConnectionState.CONNECTED -> {
                callTimeoutJob?.cancel()
                _callState.value = CallState.CONNECTED
                serviceScope.launch {
                    val callDao = RepositoryProvider.getCallDao(this@CallService)
                    callDao.updateCallState(currentCallId ?: "", CallState.CONNECTED)
                    recordingPath = callRecorder?.startRecording(currentCallId ?: "")
                    _isRecording.value = recordingPath != null
                }
                requestAudioFocus()
                setupBluetoothSco()
                audioManager?.startBluetoothSco()
                audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
                if (proximityWakeLock?.isHeld == false) proximityWakeLock?.acquire()
            }
            PeerConnection.PeerConnectionState.DISCONNECTED, 
            PeerConnection.PeerConnectionState.FAILED, 
            PeerConnection.PeerConnectionState.CLOSED -> terminateCall()
            else -> {}
        }
    }

    override fun onSignalingChange(p0: PeerConnection.SignalingState?) {}
    override fun onIceConnectionChange(p0: PeerConnection.IceConnectionState?) {}
    override fun onIceConnectionReceivingChange(p0: Boolean) {}
    override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {}
    override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) {}
    override fun onAddStream(p0: MediaStream?) {}
    override fun onRemoveStream(p0: MediaStream?) {}
    override fun onDataChannel(p0: DataChannel?) {}
    override fun onRenegotiationNeeded() {}
    override fun onAddTrack(p0: RtpReceiver?, p1: Array<out MediaStream>?) {}
}

open class SimpleSdpObserver : SdpObserver {
    override fun onCreateSuccess(p0: SessionDescription?) {}
    override fun onSetSuccess() {}
    override fun onCreateFailure(p0: String?) {}
    override fun onSetFailure(p0: String?) {}
}
