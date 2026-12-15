package com.example.webrtc

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoCapturer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import kotlin.math.abs
import kotlin.math.sin

class WebRtcCallEngine(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    val eglBase: EglBase = EglBase.create()

    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoCapturer: VideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrackInternal: VideoTrack? = null

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private val _iceState = MutableStateFlow("INITIALIZING")
    val iceState: StateFlow<String> = _iceState.asStateFlow()

    private val _audioLevels = MutableStateFlow(List(24) { 0.12f })
    val audioLevels: StateFlow<List<Float>> = _audioLevels.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _isSpeakerOn = MutableStateFlow(false)
    val isSpeakerOn: StateFlow<Boolean> = _isSpeakerOn.asStateFlow()

    private val _isCameraOff = MutableStateFlow(false)
    val isCameraOff: StateFlow<Boolean> = _isCameraOff.asStateFlow()

    private val _isBluetoothOn = MutableStateFlow(false)
    val isBluetoothOn: StateFlow<Boolean> = _isBluetoothOn.asStateFlow()

    private var statsJob: Job? = null
    private var previousAudioMode: Int = AudioManager.MODE_NORMAL
    private var previousSpeakerState: Boolean = false
    private var lastEnergy = 0.0
    private var remoteSdpSet = false
    private val pendingIceCandidates = mutableListOf<IceCandidate>()

    companion object {
        private const val TAG = "WebRtcCallEngine"
        @Volatile
        private var factoryInitialized = false

        private val ICE_URL_REGEX = Regex("""(?:turns?|stuns?):[^\s"',\]}]+""", RegexOption.IGNORE_CASE)

        internal fun buildIceServers(
            turnUrlsRaw: String = BuildConfig.TURN_SERVER_URL,
            turnUsername: String = BuildConfig.TURN_USERNAME,
            turnCredential: String = BuildConfig.TURN_CREDENTIAL
        ): List<PeerConnection.IceServer> {
            val servers = mutableListOf(
                PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer()
            )
            val extractedUrls = if (turnUrlsRaw.trim().startsWith("MY_")) {
                emptyList()
            } else {
                ICE_URL_REGEX.findAll(turnUrlsRaw).map { it.value.trim() }.distinct().toList()
            }

            val customStunUrls = extractedUrls.filter {
                it.startsWith("stun:", ignoreCase = true) || it.startsWith("stuns:", ignoreCase = true)
            }
            customStunUrls.forEach { stunUrl ->
                servers.add(PeerConnection.IceServer.builder(stunUrl).createIceServer())
            }

            val turnUrls = extractedUrls.filter {
                it.startsWith("turn:", ignoreCase = true) || it.startsWith("turns:", ignoreCase = true)
            }
            if (turnUrls.isNotEmpty()) {
                val turnBuilder = PeerConnection.IceServer.builder(turnUrls)
                val cleanUser = turnUsername.trim().trim('"', '\'')
                val cleanCred = turnCredential.trim().trim('"', '\'')
                if (cleanUser.isNotEmpty() && !cleanUser.startsWith("MY_")) {
                    turnBuilder.setUsername(cleanUser)
                }
                if (cleanCred.isNotEmpty() && !cleanCred.startsWith("MY_")) {
                    turnBuilder.setPassword(cleanCred)
                }
                servers.add(turnBuilder.createIceServer())
            }
            return servers
        }
    }

    fun startSession(
        isVideoCall: Boolean,
        isCaller: Boolean,
        offerSdp: String?,
        onLocalSdpCreated: (SessionDescription) -> Unit,
        onIceCandidateGenerated: (IceCandidate) -> Unit
    ) {
        try {
            previousAudioMode = audioManager.mode
            previousSpeakerState = audioManager.isSpeakerphoneOn
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            setSpeakerphone(isVideoCall)

            ensureFactory()
            val pcf = factory ?: return

            // Audio Track
            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            }
            audioSource = pcf.createAudioSource(audioConstraints)
            localAudioTrack = pcf.createAudioTrack("CHATING_AUDIO_0", audioSource).apply {
                setEnabled(true)
            }

            // Video Track
            if (isVideoCall) {
                setupLocalVideo(pcf)
            }

            val iceServers = buildIceServers()
            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
                rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
                continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
                iceCandidatePoolSize = 4
            }

            peerConnection = pcf.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
                override fun onSignalingChange(state: PeerConnection.SignalingState?) {}
                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                    _iceState.value = state?.name ?: "UNKNOWN"
                }
                override fun onIceConnectionReceivingChange(receiving: Boolean) {}
                override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}
                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate != null) onIceCandidateGenerated(candidate)
                }
                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
                override fun onAddStream(stream: MediaStream?) {
                    val track = stream?.videoTracks?.firstOrNull()
                    if (track != null) _remoteVideoTrack.value = track
                }
                override fun onRemoveStream(stream: MediaStream?) {}
                override fun onDataChannel(dc: DataChannel?) {}
                override fun onRenegotiationNeeded() {}
                override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                    val track = receiver?.track()
                    if (track is VideoTrack) {
                        _remoteVideoTrack.value = track
                    }
                }
            })

            val streamIds = listOf("CHATING_STREAM")
            localAudioTrack?.let { peerConnection?.addTrack(it, streamIds) }
            localVideoTrackInternal?.let { peerConnection?.addTrack(it, streamIds) }

            val sdpConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoCall) "true" else "false"))
            }

            if (isCaller) {
                _iceState.value = "CREATING_OFFER"
                peerConnection?.createOffer(object : SimpleSdpObserver("CreateOffer") {
                    override fun onCreateSuccess(desc: SessionDescription?) {
                        desc ?: return
                        peerConnection?.setLocalDescription(SimpleSdpObserver("SetLocalOffer"), desc)
                        _iceState.value = "RINGING"
                        onLocalSdpCreated(desc)
                    }
                }, sdpConstraints)
            } else if (!offerSdp.isNullOrBlank()) {
                _iceState.value = "ANSWERING"
                val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
                peerConnection?.setRemoteDescription(object : SimpleSdpObserver("SetRemoteOffer") {
                    override fun onSetSuccess() {
                        remoteSdpSet = true
                        drainPendingIceCandidates()
                        peerConnection?.createAnswer(object : SimpleSdpObserver("CreateAnswer") {
                            override fun onCreateSuccess(answer: SessionDescription?) {
                                answer ?: return
                                peerConnection?.setLocalDescription(SimpleSdpObserver("SetLocalAnswer"), answer)
                                _iceState.value = "CONNECTING"
                                onLocalSdpCreated(answer)
                            }
                        }, sdpConstraints)
                    }
                }, remoteOffer)
            }

            startAudioLevelSampler()
        } catch (e: Exception) {
            Log.e(TAG, "Error starting WebRTC session", e)
            _iceState.value = "ERROR"
        }
    }

    fun applyRemoteAnswer(answerSdp: String) {
        if (remoteSdpSet || answerSdp.isBlank()) return
        val pc = peerConnection ?: return
        val remoteAnswer = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver("SetRemoteAnswer") {
            override fun onSetSuccess() {
                remoteSdpSet = true
                drainPendingIceCandidates()
            }
        }, remoteAnswer)
    }

    fun addRemoteIceCandidate(sdpMid: String, sdpMLineIndex: Int, candidateStr: String) {
        val candidate = IceCandidate(sdpMid, sdpMLineIndex, candidateStr)
        if (remoteSdpSet) {
            peerConnection?.addIceCandidate(candidate)
        } else {
            pendingIceCandidates.add(candidate)
        }
    }

    private fun drainPendingIceCandidates() {
        val pc = peerConnection ?: return
        pendingIceCandidates.forEach { pc.addIceCandidate(it) }
        pendingIceCandidates.clear()
    }

    private fun ensureFactory() {
        if (!factoryInitialized) {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            factoryInitialized = true
        }
        if (factory == null) {
            factory = PeerConnectionFactory.builder()
                .setVideoEncoderFactory(DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true))
                .setVideoDecoderFactory(DefaultVideoDecoderFactory(eglBase.eglBaseContext))
                .createPeerConnectionFactory()
        }
    }

    private fun setupLocalVideo(pcf: PeerConnectionFactory) {
        val capturer = createCameraCapturer() ?: return
        videoCapturer = capturer
        surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", eglBase.eglBaseContext)
        videoSource = pcf.createVideoSource(capturer.isScreencast)
        capturer.initialize(surfaceTextureHelper, appContext, videoSource?.capturerObserver)
        try {
            capturer.startCapture(720, 1280, 30)
        } catch (e: Exception) {
            Log.w(TAG, "Camera startCapture failed: ${e.message}")
        }
        localVideoTrackInternal = pcf.createVideoTrack("CHATING_VIDEO_0", videoSource).apply {
            setEnabled(true)
        }
        _localVideoTrack.value = localVideoTrackInternal
    }

    private fun createCameraCapturer(): VideoCapturer? {
        return try {
            val enumerator = Camera2Enumerator(appContext)
            val deviceNames = enumerator.deviceNames
            val front = deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
            val back = deviceNames.firstOrNull { !enumerator.isFrontFacing(it) }
            val chosen = front ?: back ?: return null
            enumerator.createCapturer(chosen, null)
        } catch (e: Exception) {
            Log.w(TAG, "Camera2Enumerator unavailable: ${e.message}")
            null
        }
    }

    fun toggleMute(): Boolean {
        val next = !_isMuted.value
        _isMuted.value = next
        localAudioTrack?.setEnabled(!next)
        return next
    }

    fun toggleSpeaker(): Boolean {
        val next = !_isSpeakerOn.value
        setSpeakerphone(next)
        return next
    }

    @Suppress("DEPRECATION")
    private fun setSpeakerphone(enabled: Boolean) {
        _isSpeakerOn.value = enabled
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (enabled) {
                    val speaker = audioManager.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    }
                    if (speaker != null) audioManager.setCommunicationDevice(speaker)
                    else audioManager.isSpeakerphoneOn = true
                } else {
                    audioManager.clearCommunicationDevice()
                    audioManager.isSpeakerphoneOn = false
                }
            } else {
                audioManager.isSpeakerphoneOn = enabled
            }
        } catch (e: Exception) {
            Log.w(TAG, "Speaker toggle failed: ${e.message}")
        }
    }

    fun toggleCamera(): Boolean {
        val nextOff = !_isCameraOff.value
        _isCameraOff.value = nextOff
        localVideoTrackInternal?.setEnabled(!nextOff)
        return nextOff
    }

    fun switchCamera() {
        try {
            (videoCapturer as? CameraVideoCapturer)?.switchCamera(null)
        } catch (e: Exception) {
            Log.w(TAG, "Switch camera failed: ${e.message}")
        }
    }

    @Suppress("DEPRECATION")
    fun toggleBluetooth(): Boolean {
        val next = !_isBluetoothOn.value
        _isBluetoothOn.value = next
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (next) {
                    val bt = audioManager.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                    }
                    if (bt != null) audioManager.setCommunicationDevice(bt)
                } else {
                    audioManager.clearCommunicationDevice()
                    setSpeakerphone(_isSpeakerOn.value)
                }
            } else {
                if (next) {
                    audioManager.startBluetoothSco()
                    audioManager.isBluetoothScoOn = true
                } else {
                    audioManager.stopBluetoothSco()
                    audioManager.isBluetoothScoOn = false
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Bluetooth toggle failed: ${e.message}")
        }
        return next
    }

    private fun startAudioLevelSampler() {
        statsJob?.cancel()
        statsJob = scope.launch(Dispatchers.Default) {
            var phase = 0f
            while (isActive) {
                var measuredLevel = 0f
                val pc = peerConnection
                if (pc != null && !_isMuted.value) {
                    pc.getStats { report ->
                        for (stat in report.statsMap.values) {
                            val energy = (stat.members["totalAudioEnergy"] as? Number)?.toDouble()
                            val audioLevel = (stat.members["audioLevel"] as? Number)?.toDouble()
                            if (audioLevel != null && audioLevel > 0.0) {
                                measuredLevel = audioLevel.toFloat().coerceIn(0.1f, 1.0f)
                            } else if (energy != null && energy > lastEnergy) {
                                val delta = energy - lastEnergy
                                lastEnergy = energy
                                measuredLevel = (delta * 8.0).toFloat().coerceIn(0.15f, 1.0f)
                            }
                        }
                    }
                }
                phase += 0.35f
                val baseAmp = if (_isMuted.value) 0.06f else maxOf(measuredLevel, 0.32f)
                val bars = List(24) { idx ->
                    val centerDist = abs(idx - 11.5f) / 12f
                    val envelope = (1f - centerDist * 0.78f).coerceIn(0.14f, 1f)
                    val wave = 0.55f + 0.45f * sin(phase + idx * 0.55f)
                    (baseAmp * envelope * wave).coerceIn(0.08f, 1f)
                }
                _audioLevels.value = bars
                delay(90L)
            }
        }
    }

    fun release() {
        statsJob?.cancel()
        statsJob = null
        try {
            videoCapturer?.stopCapture()
        } catch (_: Exception) {}
        try {
            videoCapturer?.dispose()
            localVideoTrackInternal?.dispose()
            videoSource?.dispose()
            surfaceTextureHelper?.dispose()
            localAudioTrack?.dispose()
            audioSource?.dispose()
            peerConnection?.close()
            peerConnection?.dispose()
            factory?.dispose()
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing WebRTC resources: ${e.message}")
        } finally {
            videoCapturer = null
            localVideoTrackInternal = null
            _localVideoTrack.value = null
            _remoteVideoTrack.value = null
            videoSource = null
            surfaceTextureHelper = null
            localAudioTrack = null
            audioSource = null
            peerConnection = null
            factory = null
            remoteSdpSet = false
            pendingIceCandidates.clear()
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    audioManager.clearCommunicationDevice()
                }
                audioManager.isSpeakerphoneOn = previousSpeakerState
                audioManager.mode = previousAudioMode
            } catch (_: Exception) {}
            try {
                eglBase.release()
            } catch (_: Exception) {}
        }
    }

    private open class SimpleSdpObserver(private val tag: String) : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {
            Log.w(TAG, "$tag create failure: $error")
        }
        override fun onSetFailure(error: String?) {
            Log.w(TAG, "$tag set failure: $error")
        }
    }
}
