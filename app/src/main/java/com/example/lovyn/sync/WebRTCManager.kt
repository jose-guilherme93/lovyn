package com.example.lovyn.sync

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import com.example.lovyn.data.model.IceCandidateMessage
import org.webrtc.*
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class WebRTCManager(
    private val context: Context,
    private val peerConnectionObserver: PeerConnection.Observer
) {
    private var rootEglBase: EglBase? = null
    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var localAudioTrack: AudioTrack? = null
    private val webRTCThread = HandlerThread("WebRTCThread").apply { start() }
    private val webRTCHandler = Handler(webRTCThread.looper)

    init {
        val latch = CountDownLatch(1)
        webRTCHandler.post {
            try {
                val options = PeerConnectionFactory.InitializationOptions.builder(context)
                    .createInitializationOptions()
                PeerConnectionFactory.initialize(options)

                rootEglBase = EglBase.create()

                val factoryOptions = PeerConnectionFactory.Options()
                factory = PeerConnectionFactory.builder()
                    .setOptions(factoryOptions)
                    .setAudioDeviceModule(JavaAudioDeviceModule.builder(context).createAudioDeviceModule())
                    .createPeerConnectionFactory()
            } finally {
                latch.countDown()
            }
        }
        latch.await(5, TimeUnit.SECONDS)
    }

    fun createPeerConnection(): PeerConnection? {
        // T047: Removed Google STUN servers. Since we are on Tailscale VPN,
        // we use host-to-host direct connection over the 100.x.y.z interface.
        val iceServers = emptyList<PeerConnection.IceServer>()
        
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            // T048: Prefer host candidates (Tailscale IP)
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_ONCE
        }

        val latch = CountDownLatch(1)
        webRTCHandler.post {
            try {
                peerConnection = factory?.createPeerConnection(rtcConfig, peerConnectionObserver)
                setupLocalTracks()
            } finally {
                latch.countDown()
            }
        }
        latch.await(5, TimeUnit.SECONDS)
        return peerConnection
    }

    private fun setupLocalTracks() {
        val audioSource = factory?.createAudioSource(MediaConstraints())
        localAudioTrack = factory?.createAudioTrack("ARDAMSa0", audioSource)
        peerConnection?.addTrack(localAudioTrack, listOf("ARDAMSv0"))

        val videoTransceiverInit = RtpTransceiver.RtpTransceiverInit(
            RtpTransceiver.RtpTransceiverDirection.INACTIVE
        )
        peerConnection?.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO, videoTransceiverInit)
    }

    fun createOffer(observer: SdpObserver) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }
        webRTCHandler.post {
            peerConnection?.createOffer(observer, constraints)
        }
    }

    fun createAnswer(observer: SdpObserver) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }
        webRTCHandler.post {
            peerConnection?.createAnswer(observer, constraints)
        }
    }

    fun setLocalDescription(sdp: SessionDescription, observer: SdpObserver) {
        webRTCHandler.post {
            peerConnection?.setLocalDescription(observer, sdp)
        }
    }

    fun setRemoteDescription(sdp: SessionDescription, observer: SdpObserver) {
        webRTCHandler.post {
            peerConnection?.setRemoteDescription(observer, sdp)
        }
    }

    fun addIceCandidate(candidate: IceCandidateMessage) {
        val iceCandidate = IceCandidate(candidate.sdpMid, candidate.sdpMLineIndex, candidate.sdp)
        webRTCHandler.post {
            peerConnection?.addIceCandidate(iceCandidate)
        }
    }

    fun setAudioEnabled(enabled: Boolean) {
        localAudioTrack?.setEnabled(enabled)
    }

    fun restartIce() {
        webRTCHandler.post {
            peerConnection?.restartIce()
        }
    }

    fun close() {
        val latch = CountDownLatch(1)
        webRTCHandler.post {
            try {
                peerConnection?.dispose()
                peerConnection = null
                factory?.dispose()
                factory = null
                rootEglBase?.release()
                rootEglBase = null
            } finally {
                latch.countDown()
            }
        }
        latch.await(2, TimeUnit.SECONDS)
        webRTCThread.quitSafely()
    }
}
