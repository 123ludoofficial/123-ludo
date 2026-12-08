package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AgpsVoiceEngine
import com.example.audio.VoiceEngineUiState
import com.example.data.AgpsPolicy
import com.example.data.LudoRepository
import com.example.model.AgpsGiftItem
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import com.example.model.VoiceRoomGiftRecord
import com.example.model.VoiceRoomMessage
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class AgpsViewModel(
    appContext: Context,
    private val repository: LudoRepository,
    private val currentUserId: String,
    private val firebaseUser: FirebaseUser?
) : ViewModel() {

    private val voiceEngine = AgpsVoiceEngine(appContext)
    val voiceEngineState: StateFlow<VoiceEngineUiState> = voiceEngine.state

    private val _liveVoiceRooms = MutableStateFlow<List<VoiceRoom>>(emptyList())
    val liveVoiceRooms: StateFlow<List<VoiceRoom>> = _liveVoiceRooms.asStateFlow()

    private val _activeRoom = MutableStateFlow<VoiceRoom?>(null)
    val activeRoom: StateFlow<VoiceRoom?> = _activeRoom.asStateFlow()

    private val _messages = MutableStateFlow<List<VoiceRoomMessage>>(emptyList())
    val messages: StateFlow<List<VoiceRoomMessage>> = _messages.asStateFlow()

    private val _gifts = MutableStateFlow<List<VoiceRoomGiftRecord>>(emptyList())
    val gifts: StateFlow<List<VoiceRoomGiftRecord>> = _gifts.asStateFlow()

    private val _activeGiftOverlay = MutableStateFlow<VoiceRoomGiftRecord?>(null)
    val activeGiftOverlay: StateFlow<VoiceRoomGiftRecord?> = _activeGiftOverlay.asStateFlow()

    private val _feedback = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val feedback = _feedback.asSharedFlow()

    private val _recentRoomCodes = MutableStateFlow<List<String>>(emptyList())
    val recentRoomCodes: StateFlow<List<String>> = _recentRoomCodes.asStateFlow()

    private val seenGiftIds = mutableSetOf<String>()
    private var liveRoomsJob: Job? = null
    private var roomJob: Job? = null
    private var messagesJob: Job? = null
    private var giftsJob: Job? = null
    private var overlayDismissJob: Job? = null
    private var initializedAudioChannelRoomId: String? = null

    init {
        if (firebaseUser != null) {
            liveRoomsJob = viewModelScope.launch {
                repository.observeLiveVoiceRooms()
                    .catch { emit(emptyList()) }
                    .collect { _liveVoiceRooms.value = it }
            }
        }
    }

    fun refreshMicPermission() {
        voiceEngine.refreshMicPermission()
        syncSpeakRoleWithRoom(_activeRoom.value)
    }

    fun attachRoomSession(roomId: String, canJoinSpeak: Boolean = true) {
        if (firebaseUser == null || roomId.isBlank()) return
        if (initializedAudioChannelRoomId == roomId && roomJob?.isActive == true) return

        roomJob?.cancel()
        messagesJob?.cancel()
        giftsJob?.cancel()
        seenGiftIds.clear()
        _activeGiftOverlay.value = null
        initializedAudioChannelRoomId = roomId

        roomJob = viewModelScope.launch {
            repository.observeVoiceRoom(roomId)
                .catch {
                    _feedback.tryEmit("Voice room stream interrupted.")
                    emit(null)
                }
                .collect { room ->
                    _activeRoom.value = room
                    if (room == null || room.status == "CLOSED") {
                        voiceEngine.leaveChannel()
                        return@collect
                    }
                    if (currentUserId in room.kickedUids) {
                        voiceEngine.leaveChannel()
                        _feedback.tryEmit("You were removed from ${room.roomName} by the Room Owner.")
                        return@collect
                    }
                    if (room.roomCode.isNotBlank()) {
                        _recentRoomCodes.value = (listOf(room.roomCode) + _recentRoomCodes.value).distinct().take(10)
                    }
                    val mySeatIndex = room.seatUids.indexOf(currentUserId)
                    val isMutedSelf = if (mySeatIndex >= 0) room.seatMutedSelf.getOrElse(mySeatIndex) { false } else true
                    val isMutedOwner = if (mySeatIndex >= 0) room.seatMutedByOwner.getOrElse(mySeatIndex) { false } else true
                    val shouldTransmit = canJoinSpeak && mySeatIndex >= 0 && !isMutedSelf && !isMutedOwner

                    if (voiceEngineState.value.activeRoomId != room.id) {
                        voiceEngine.joinVoiceRoom(
                            roomId = room.id,
                            roomCode = room.roomCode,
                            firebaseUid = currentUserId,
                            canSpeakImmediately = shouldTransmit
                        )
                    } else {
                        voiceEngine.updateSpeakPermission(shouldTransmit)
                    }
                }
        }

        messagesJob = viewModelScope.launch {
            repository.observeVoiceRoomMessages(roomId)
                .catch { emit(emptyList()) }
                .collect { _messages.value = it }
        }

        giftsJob = viewModelScope.launch {
            repository.observeVoiceRoomGifts(roomId)
                .catch { emit(emptyList()) }
                .collect { giftList ->
                    val isFirstLoad = seenGiftIds.isEmpty() && giftList.size > 1
                    _gifts.value = giftList
                    giftList.firstOrNull()?.let { newest ->
                        if (newest.id.isNotBlank() && newest.id !in seenGiftIds) {
                            if (!isFirstLoad) {
                                showGiftCelebration(newest)
                            }
                        }
                    }
                    giftList.forEach { if (it.id.isNotBlank()) seenGiftIds.add(it.id) }

                    // Automatically claim incoming gifts addressed to current user
                    val claimed = repository.claimReceivedVoiceGifts(roomId, giftList)
                    if (claimed > 0) {
                        _feedback.tryEmit("Claimed $claimed voice room gift reward!")
                    }
                }
        }
    }

    private fun syncSpeakRoleWithRoom(room: VoiceRoom?) {
        if (room == null || room.status != "LIVE") {
            voiceEngine.updateSpeakPermission(false)
            return
        }
        val idx = room.seatUids.indexOf(currentUserId)
        val selfMuted = if (idx >= 0) room.seatMutedSelf.getOrElse(idx) { false } else true
        val ownerMuted = if (idx >= 0) room.seatMutedByOwner.getOrElse(idx) { false } else true
        voiceEngine.updateSpeakPermission(idx >= 0 && !selfMuted && !ownerMuted)
    }

    private fun showGiftCelebration(gift: VoiceRoomGiftRecord) {
        overlayDismissJob?.cancel()
        _activeGiftOverlay.value = gift
        overlayDismissJob = viewModelScope.launch {
            delay(3600L)
            if (_activeGiftOverlay.value?.id == gift.id) {
                _activeGiftOverlay.value = null
            }
        }
    }

    fun dismissGiftCelebration() {
        _activeGiftOverlay.value = null
    }

    fun detachAudioOnlyIfExitingRoom() {
        initializedAudioChannelRoomId = null
        roomJob?.cancel()
        messagesJob?.cancel()
        giftsJob?.cancel()
        _activeRoom.value = null
        _messages.value = emptyList()
        _gifts.value = emptyList()
        _activeGiftOverlay.value = null
        voiceEngine.leaveChannel()
    }

    suspend fun createAndEnterVoiceRoom(
        profile: UserProfile,
        roomName: String,
        announcement: String,
        welcomeMessage: String,
        category: String,
        visibility: String,
        password: String?,
        seatCount: Int
    ): Result<VoiceRoom> {
        return repository.createVoiceRoom(
            profile = profile,
            roomName = roomName,
            announcement = announcement,
            welcomeMessage = welcomeMessage,
            category = category,
            visibility = visibility,
            password = password,
            seatCount = seatCount
        ).onFailure { _feedback.tryEmit(it.localizedMessage ?: "Could not create voice room.") }
    }

    suspend fun joinVoiceRoom(room: VoiceRoom, passwordInput: String?, profile: UserProfile): Result<VoiceRoom> {
        return repository.joinVoiceRoom(room, passwordInput, profile)
            .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Failed to join voice room.") }
    }

    suspend fun joinByCodeOrLink(codeOrLink: String, passwordInput: String?, profile: UserProfile): Result<VoiceRoom> {
        return repository.joinVoiceRoomByCodeOrLink(codeOrLink, passwordInput, profile)
            .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Could not join room code.") }
    }

    fun leaveRoomAndAudio(roomId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            detachAudioOnlyIfExitingRoom()
            repository.leaveVoiceRoom(roomId)
            onDone()
        }
    }

    fun toggleSpeaker() {
        voiceEngine.setSpeakerEnabled(!voiceEngineState.value.speakerEnabled)
    }

    fun toggleSelfMic(roomId: String, profile: UserProfile) {
        val room = _activeRoom.value ?: return
        val seatIdx = room.seatUids.indexOf(currentUserId)
        if (seatIdx < 0) {
            // Auto-claim first unlocked empty seat if listener taps Mic
            val openIdx = room.seatUids.indexOfFirst { idxUid -> idxUid.isBlank() }
            val unlockedOpenIdx = (0 until room.seatCount).firstOrNull { i ->
                room.seatUids.getOrElse(i) { "" }.isBlank() && !room.seatLocked.getOrElse(i) { false }
            }
            if (unlockedOpenIdx != null) {
                takeSeat(roomId, unlockedOpenIdx, profile)
            } else {
                _feedback.tryEmit("All mic seats are occupied or locked. Tap a free seat when open.")
            }
            return
        }
        if (room.seatMutedByOwner.getOrElse(seatIdx) { false }) {
            _feedback.tryEmit("Muted by Room Owner.")
            return
        }
        val currentlySelfMuted = room.seatMutedSelf.getOrElse(seatIdx) { false }
        val nextMuted = !currentlySelfMuted
        viewModelScope.launch {
            repository.toggleSelfMuteVoiceSeat(roomId, nextMuted)
                .onSuccess {
                    voiceEngine.updateSpeakPermission(!nextMuted)
                }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Mic toggle failed") }
        }
    }

    fun takeSeat(roomId: String, seatIndex: Int, profile: UserProfile) {
        viewModelScope.launch {
            repository.takeVoiceSeat(roomId, seatIndex, profile)
                .onSuccess { _feedback.tryEmit("Seated at Mic #${seatIndex + 1}") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Could not take seat") }
        }
    }

    fun leaveSeat(roomId: String) {
        viewModelScope.launch {
            repository.leaveVoiceSeat(roomId)
                .onSuccess {
                    voiceEngine.updateSpeakPermission(false)
                    _feedback.tryEmit("Moved to listener lounge.")
                }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Could not leave seat") }
        }
    }

    fun ownerToggleSeatLock(roomId: String, seatIndex: Int, locked: Boolean) {
        viewModelScope.launch {
            repository.ownerSetSeatLocked(roomId, seatIndex, locked)
                .onSuccess {
                    _feedback.tryEmit(if (locked) "Mic #${seatIndex + 1} locked" else "Mic #${seatIndex + 1} unlocked")
                }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Lock action failed") }
        }
    }

    fun ownerToggleSeatMute(roomId: String, seatIndex: Int, muted: Boolean) {
        viewModelScope.launch {
            repository.ownerMuteSeat(roomId, seatIndex, muted)
                .onSuccess {
                    _feedback.tryEmit(if (muted) "Muted speaker on Mic #${seatIndex + 1}" else "Unmuted Mic #${seatIndex + 1}")
                }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Mute action failed") }
        }
    }

    fun ownerKickMember(roomId: String, targetUid: String, targetName: String) {
        viewModelScope.launch {
            repository.ownerKickFromVoiceRoom(roomId, targetUid)
                .onSuccess { _feedback.tryEmit("Removed $targetName from voice room.") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Kick failed") }
        }
    }

    fun ownerUpdateRoomDetails(
        roomId: String,
        roomName: String,
        announcement: String,
        welcomeMessage: String,
        category: String,
        visibility: String,
        newPassword: String?,
        clearPassword: Boolean
    ) {
        viewModelScope.launch {
            repository.ownerUpdateVoiceRoomDetails(
                roomId = roomId,
                roomName = roomName,
                announcement = announcement,
                welcomeMessage = welcomeMessage,
                category = category,
                visibility = visibility,
                newPassword = newPassword,
                clearPassword = clearPassword
            ).onSuccess { _feedback.tryEmit("Voice room settings updated.") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Update failed") }
        }
    }

    fun ownerTransferOwnership(roomId: String, targetUid: String, targetName: String) {
        viewModelScope.launch {
            repository.ownerTransferVoiceRoomOwnership(roomId, targetUid)
                .onSuccess { _feedback.tryEmit("Transferred Room Host to $targetName.") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Transfer failed") }
        }
    }

    fun ownerCloseRoom(roomId: String, reason: String = "Closed by Room Host", onClosed: () -> Unit = {}) {
        viewModelScope.launch {
            repository.ownerCloseVoiceRoom(roomId, reason)
                .onSuccess {
                    detachAudioOnlyIfExitingRoom()
                    _feedback.tryEmit("Voice room closed.")
                    onClosed()
                }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Failed to close room") }
        }
    }

    fun sendTextOrEmoji(roomId: String, profile: UserProfile, text: String, isEmoji: Boolean = false) {
        viewModelScope.launch {
            repository.sendVoiceRoomMessage(
                roomId = roomId,
                profile = profile,
                rawText = text,
                messageType = if (isEmoji) "EMOJI" else "TEXT"
            ).onFailure { _feedback.tryEmit(it.localizedMessage ?: "Message failed") }
        }
    }

    fun sendGift(
        roomId: String,
        senderProfile: UserProfile,
        recipientUid: String,
        recipientName: String,
        gift: AgpsGiftItem
    ) {
        viewModelScope.launch {
            repository.sendVoiceRoomGift(
                roomId = roomId,
                senderProfile = senderProfile,
                recipientUid = recipientUid,
                recipientName = recipientName,
                gift = gift
            ).onSuccess { msg -> _feedback.tryEmit(msg) }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Gift transaction failed") }
        }
    }

    fun agoraUidFor(uid: String): Int = AgpsVoiceEngine.agoraUidFor(uid)

    override fun onCleared() {
        super.onCleared()
        liveRoomsJob?.cancel()
        roomJob?.cancel()
        messagesJob?.cancel()
        giftsJob?.cancel()
        overlayDismissJob?.cancel()
        voiceEngine.release()
    }
}
