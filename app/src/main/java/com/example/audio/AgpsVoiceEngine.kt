package com.example.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

enum class VoiceConnectionState {
    IDLE,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    DISCONNECTED,
    NO_AGORA_APP_ID,
    ERROR
}

data class VoiceEngineUiState(
    val activeRoomId: String? = null,
    val activeChannelCode: String? = null,
    val connectionState: VoiceConnectionState = VoiceConnectionState.IDLE,
    val hasMicPermission: Boolean = false,
    val speakerEnabled: Boolean = true,
    val micEnabled: Boolean = false,
    val interruptedByCall: Boolean = false,
    val isAgoraConfigured: Boolean = false,
    val onlineRemoteAgoraUids: Set<Int> = emptySet(),
    val speakingVolumesByAgoraUid: Map<Int, Int> = emptyMap(),
    val localMicRms: Int = 0,
    val statusMessage: String = ""
)

/**
 * Real-time Android Voice Room Audio Controller backed by Agora RTC Voice SDK,
 * Android AudioManager / AudioFocusRequest, ConnectivityManager reconnection,
 * and hardware AudioRecord RMS metering when AGORA_APP_ID is not yet configured.
 */
class AgpsVoiceEngine(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var rtcEngine: RtcEngine? = null
    private var localMeterJob: Job? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var networkCallbackRegistered = false
    private var currentLocalAgoraUid: Int = 0
    private var desiredMicTransmit: Boolean = false
    private var lastJoinedChannel: String? = null

    private val _state = MutableStateFlow(
        VoiceEngineUiState(
            hasMicPermission = checkMicPermission(),
            isAgoraConfigured = isValidAgoraAppId(BuildConfig.AGORA_APP_ID)
        )
    )
    val state: StateFlow<VoiceEngineUiState> = _state.asStateFlow()

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS -> {
                _state.value = _state.value.copy(
                    interruptedByCall = true,
                    statusMessage = "Paused mic during phone call or system audio focus loss."
                )
                applyAudioTransmitState()
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (_state.value.interruptedByCall) {
                    _state.value = _state.value.copy(
                        interruptedByCall = false,
                        statusMessage = if (_state.value.isAgoraConfigured) "Voice connected" else "Local audio focus restored"
                    )
                    applyAudioTransmitState()
                }
            }
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val roomId = _state.value.activeRoomId ?: return
            val channel = lastJoinedChannel ?: return
            scope.launch {
                val engine = rtcEngine
                if (engine != null && _state.value.isAgoraConfigured) {
                    _state.value = _state.value.copy(
                        connectionState = VoiceConnectionState.RECONNECTING,
                        statusMessage = "Network restored — reconnecting voice..."
                    )
                    val joinedChannel = _state.value.activeChannelCode
                    if (joinedChannel != null && _state.value.connectionState != VoiceConnectionState.CONNECTED) {
                        rejoinAgoraChannel(channel, currentLocalAgoraUid)
                    }
                } else if (roomId.isNotBlank()) {
                    _state.value = _state.value.copy(
                        connectionState = VoiceConnectionState.NO_AGORA_APP_ID,
                        statusMessage = "Connected to room chat. Add AGORA_APP_ID in AI Studio Secrets for multi-device voice."
                    )
                }
            }
        }

        override fun onLost(network: Network) {
            if (_state.value.activeRoomId != null) {
                scope.launch {
                    _state.value = _state.value.copy(
                        connectionState = VoiceConnectionState.RECONNECTING,
                        statusMessage = "Connection interrupted — waiting for network..."
                    )
                }
            }
        }
    }

    private val agoraEventHandler = object : IRtcEngineEventHandler() {
        override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
            scope.launch {
                currentLocalAgoraUid = uid
                _state.value = _state.value.copy(
                    connectionState = VoiceConnectionState.CONNECTED,
                    statusMessage = "Live voice connected ($channel)"
                )
                applySpeakerRouting(_state.value.speakerEnabled)
                applyAudioTransmitState()
            }
        }

        override fun onConnectionStateChanged(state: Int, reason: Int) {
            scope.launch {
                val mapped = when (state) {
                    Constants.CONNECTION_STATE_CONNECTED -> VoiceConnectionState.CONNECTED
                    Constants.CONNECTION_STATE_CONNECTING -> VoiceConnectionState.CONNECTING
                    Constants.CONNECTION_STATE_RECONNECTING -> VoiceConnectionState.RECONNECTING
                    Constants.CONNECTION_STATE_FAILED -> VoiceConnectionState.ERROR
                    else -> VoiceConnectionState.DISCONNECTED
                }
                val msg = when (mapped) {
                    VoiceConnectionState.RECONNECTING -> "Reconnecting audio..."
                    VoiceConnectionState.ERROR -> "Voice connection failed (code $reason)."
                    VoiceConnectionState.CONNECTED -> "Live voice connected"
                    else -> _state.value.statusMessage
                }
                _state.value = _state.value.copy(connectionState = mapped, statusMessage = msg)
            }
        }

        override fun onUserJoined(uid: Int, elapsed: Int) {
            scope.launch {
                _state.value = _state.value.copy(
                    onlineRemoteAgoraUids = _state.value.onlineRemoteAgoraUids + uid
                )
            }
        }

        override fun onUserOffline(uid: Int, reason: Int) {
            scope.launch {
                _state.value = _state.value.copy(
                    onlineRemoteAgoraUids = _state.value.onlineRemoteAgoraUids - uid,
                    speakingVolumesByAgoraUid = _state.value.speakingVolumesByAgoraUid - uid
                )
            }
        }

        override fun onAudioVolumeIndication(speakers: Array<out AudioVolumeInfo>?, totalVolume: Int) {
            if (speakers == null) return
            val map = mutableMapOf<Int, Int>()
            speakers.forEach { info ->
                val mappedUid = if (info.uid == 0) currentLocalAgoraUid else info.uid
                if (info.volume >= 12) {
                    map[mappedUid] = info.volume.coerceIn(0, 255)
                }
            }
            scope.launch {
                val localVol = map[currentLocalAgoraUid] ?: 0
                _state.value = _state.value.copy(
                    speakingVolumesByAgoraUid = map,
                    localMicRms = localVol
                )
            }
        }

        override fun onError(err: Int) {
            Log.w(TAG, "Agora RTC error: $err")
            scope.launch {
                _state.value = _state.value.copy(
                    statusMessage = "Voice audio error ($err). Check AGORA_APP_ID token settings."
                )
            }
        }
    }

    fun checkMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun refreshMicPermission() {
        val granted = checkMicPermission()
        _state.value = _state.value.copy(hasMicPermission = granted)
        if (!granted) {
            desiredMicTransmit = false
        }
        applyAudioTransmitState()
    }

    fun joinVoiceRoom(
        roomId: String,
        roomCode: String,
        firebaseUid: String,
        canSpeakImmediately: Boolean
    ) {
        val channelName = sanitizeChannelName(roomId.ifBlank { roomCode })
        val agoraUid = agoraUidFor(firebaseUid)
        currentLocalAgoraUid = agoraUid
        desiredMicTransmit = canSpeakImmediately && checkMicPermission()

        if (_state.value.activeRoomId == roomId && _state.value.connectionState == VoiceConnectionState.CONNECTED) {
            updateSpeakPermission(desiredMicTransmit)
            return
        }

        requestAudioFocus()
        registerNetworkMonitor()
        applySpeakerRouting(_state.value.speakerEnabled)

        val configured = isValidAgoraAppId(BuildConfig.AGORA_APP_ID)
        _state.value = _state.value.copy(
            activeRoomId = roomId,
            activeChannelCode = channelName,
            hasMicPermission = checkMicPermission(),
            isAgoraConfigured = configured,
            micEnabled = desiredMicTransmit,
            interruptedByCall = false,
            onlineRemoteAgoraUids = emptySet(),
            speakingVolumesByAgoraUid = emptyMap()
        )

        if (!configured) {
            _state.value = _state.value.copy(
                connectionState = VoiceConnectionState.NO_AGORA_APP_ID,
                statusMessage = "Voice ready locally — add AGORA_APP_ID in AI Studio Secrets for cross-device audio."
            )
            applyAudioTransmitState()
            return
        }

        _state.value = _state.value.copy(
            connectionState = VoiceConnectionState.CONNECTING,
            statusMessage = "Connecting to voice channel $roomCode..."
        )
        ensureAgoraEngine()
        rejoinAgoraChannel(channelName, agoraUid)
    }

    private fun ensureAgoraEngine(): RtcEngine? {
        if (rtcEngine != null) return rtcEngine
        val appId = BuildConfig.AGORA_APP_ID.trim()
        if (!isValidAgoraAppId(appId)) return null
        return try {
            val config = RtcEngineConfig().apply {
                mContext = appContext
                mAppId = appId
                mEventHandler = agoraEventHandler
            }
            RtcEngine.create(config).apply {
                setChannelProfile(Constants.CHANNEL_PROFILE_LIVE_BROADCASTING)
                enableAudio()
                enableAudioVolumeIndication(240, 3, true)
                setDefaultAudioRoutetoSpeakerphone(_state.value.speakerEnabled)
                rtcEngine = this
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to initialize Agora RtcEngine", t)
            _state.value = _state.value.copy(
                connectionState = VoiceConnectionState.ERROR,
                statusMessage = "Voice SDK failed to start: ${t.localizedMessage ?: "unknown error"}"
            )
            null
        }
    }

    private fun rejoinAgoraChannel(channelName: String, agoraUid: Int) {
        val engine = rtcEngine ?: return
        lastJoinedChannel = channelName
        val canPublish = desiredMicTransmit && checkMicPermission() && !_state.value.interruptedByCall
        val options = ChannelMediaOptions().apply {
            channelProfile = Constants.CHANNEL_PROFILE_LIVE_BROADCASTING
            clientRoleType = if (canPublish) Constants.CLIENT_ROLE_BROADCASTER else Constants.CLIENT_ROLE_AUDIENCE
            autoSubscribeAudio = true
            publishMicrophoneTrack = canPublish
        }
        runCatching {
            engine.leaveChannel()
        }
        val code = engine.joinChannel(null, channelName, agoraUid, options)
        if (code != 0) {
            _state.value = _state.value.copy(
                connectionState = VoiceConnectionState.ERROR,
                statusMessage = "Agora joinChannel error ($code). Verify AGORA_APP_ID project certificate."
            )
        }
    }

    fun updateSpeakPermission(canTransmitMic: Boolean) {
        val permitted = canTransmitMic && checkMicPermission()
        desiredMicTransmit = permitted
        applyAudioTransmitState()
    }

    fun setSpeakerEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(speakerEnabled = enabled)
        applySpeakerRouting(enabled)
    }

    private fun applySpeakerRouting(enabled: Boolean) {
        runCatching {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val targetType = if (enabled) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                } else {
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
                val device = audioManager.availableCommunicationDevices.firstOrNull { it.type == targetType }
                if (device != null) {
                    audioManager.setCommunicationDevice(device)
                }
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = enabled
            }
            rtcEngine?.setEnableSpeakerphone(enabled)
        }
    }

    private fun applyAudioTransmitState() {
        val shouldTransmit = desiredMicTransmit &&
            checkMicPermission() &&
            !_state.value.interruptedByCall &&
            _state.value.activeRoomId != null

        _state.value = _state.value.copy(micEnabled = shouldTransmit)

        val engine = rtcEngine
        if (engine != null && _state.value.isAgoraConfigured) {
            stopLocalMicMeter()
            runCatching {
                engine.setClientRole(
                    if (shouldTransmit) Constants.CLIENT_ROLE_BROADCASTER else Constants.CLIENT_ROLE_AUDIENCE
                )
                engine.muteLocalAudioStream(!shouldTransmit)
            }
        } else {
            // Honest local RMS mic feedback ONLY when Agora App ID isn't configured yet
            if (shouldTransmit) {
                startLocalMicMeter()
            } else {
                stopLocalMicMeter()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocalMicMeter() {
        if (localMeterJob?.isActive == true || !checkMicPermission()) return
        localMeterJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(1024)

            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder?.release() }
                return@launch
            }

            val buffer = ShortArray(minBuf / 2)
            try {
                recorder.startRecording()
                while (isActive && desiredMicTransmit && !_state.value.interruptedByCall) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val v = buffer[i].toDouble()
                            sumSq += v * v
                        }
                        val rms = sqrt(sumSq / read)
                        val normalized = ((rms / 1800.0) * 255.0).toInt().coerceIn(0, 255)
                        val speakingMap = if (normalized >= 14) {
                            mapOf(currentLocalAgoraUid to normalized)
                        } else emptyMap()
                        _state.value = _state.value.copy(
                            localMicRms = normalized,
                            speakingVolumesByAgoraUid = speakingMap
                        )
                    }
                    delay(120L)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Local mic meter stopped: ${e.message}")
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                _state.value = _state.value.copy(localMicRms = 0, speakingVolumesByAgoraUid = emptyMap())
            }
        }
    }

    private fun stopLocalMicMeter() {
        localMeterJob?.cancel()
        localMeterJob = null
        val cleanedMap = _state.value.speakingVolumesByAgoraUid - currentLocalAgoraUid
        _state.value = _state.value.copy(
            localMicRms = 0,
            speakingVolumesByAgoraUid = cleanedMap
        )
    }

    fun leaveChannel() {
        desiredMicTransmit = false
        lastJoinedChannel = null
        stopLocalMicMeter()
        runCatching { rtcEngine?.leaveChannel() }
        abandonAudioFocus()
        unregisterNetworkMonitor()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            }
            audioManager.mode = AudioManager.MODE_NORMAL
        }
        _state.value = VoiceEngineUiState(
            hasMicPermission = checkMicPermission(),
            speakerEnabled = _state.value.speakerEnabled,
            isAgoraConfigured = isValidAgoraAppId(BuildConfig.AGORA_APP_ID),
            connectionState = VoiceConnectionState.IDLE
        )
    }

    fun release() {
        leaveChannel()
        runCatching { RtcEngine.destroy() }
        rtcEngine = null
        scope.cancel()
    }

    private fun requestAudioFocus() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setOnAudioFocusChangeListener(audioFocusListener)
                    .build()
                audioFocusRequest = req
                audioManager.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    audioFocusListener,
                    AudioManager.STREAM_VOICE_CALL,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
        }
    }

    private fun abandonAudioFocus() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(audioFocusListener)
            }
        }
    }

    private fun registerNetworkMonitor() {
        if (networkCallbackRegistered) return
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(request, networkCallback)
            networkCallbackRegistered = true
        }
    }

    private fun unregisterNetworkMonitor() {
        if (!networkCallbackRegistered) return
        runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
        networkCallbackRegistered = false
    }

    companion object {
        private const val TAG = "AgpsVoiceEngine"

        fun agoraUidFor(firebaseUid: String): Int {
            return (firebaseUid.hashCode() and 0x7FFFFFFF).coerceAtLeast(1)
        }

        fun isValidAgoraAppId(appId: String?): Boolean {
            val clean = appId?.trim().orEmpty()
            return clean.length >= 16 &&
                !clean.equals("YOUR_AGORA_APP_ID", ignoreCase = true) &&
                !clean.contains("PLACEHOLDER", ignoreCase = true)
        }

        fun sanitizeChannelName(raw: String): String {
            return raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifBlank { "ludo_agps_main" }
        }
    }
}
