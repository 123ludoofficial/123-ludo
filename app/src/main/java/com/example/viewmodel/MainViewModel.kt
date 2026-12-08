package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LocalProfileCacheStore
import com.example.data.LudoRepository
import com.example.data.RecentRoomRecord
import com.example.data.RoomPreferencesStore
import com.example.model.AnnouncementEntry
import com.example.model.FriendEntry
import com.example.model.FriendRequestEntry
import com.example.model.LeaderboardEntry
import com.example.model.ManagedGameEvent
import com.example.model.MatchHistoryEntry
import com.example.model.MatchInviteEntry
import com.example.model.MatchRoom
import com.example.model.MatchmakingQueueEntry
import com.example.model.NotificationEntry
import com.example.model.RewardConfigEntry
import com.example.model.RoomChatMessage
import com.example.model.StoreItem
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.WalletTransaction
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: LudoRepository,
    private val currentUserId: String,
    private val firebaseUser: FirebaseUser?,
    private val roomPrefs: RoomPreferencesStore? = null,
    private val localCache: LocalProfileCacheStore? = null
) : ViewModel() {

    private val _feedback = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedback = _feedback.asSharedFlow()

    private val _pendingDeepLinkRoomCode = MutableStateFlow<String?>(null)
    val pendingDeepLinkRoomCode: StateFlow<String?> = _pendingDeepLinkRoomCode.asStateFlow()

    private val _recentRooms = MutableStateFlow(roomPrefs?.loadRecentRooms().orEmpty())
    val recentRooms: StateFlow<List<RecentRoomRecord>> = _recentRooms.asStateFlow()

    private val _mutedChatUids = MutableStateFlow(roomPrefs?.loadMutedUids().orEmpty())
    val mutedChatUids: StateFlow<Set<String>> = _mutedChatUids.asStateFlow()

    private val isLocalOnlyGuest: Boolean = (firebaseUser == null)

    private val _cachedProfile = MutableStateFlow(localCache?.loadProfile(currentUserId))
    private val _cachedHistory = MutableStateFlow(localCache?.loadMatchHistory(currentUserId).orEmpty())
    private val _cachedTransactions = MutableStateFlow(localCache?.loadTransactions(currentUserId).orEmpty())
    private val _profileRetryTick = MutableStateFlow(0)

    private val recentCreatedTimestampsMs = mutableListOf<Long>()

    init {
        if (firebaseUser != null) {
            viewModelScope.launch {
                repository.ensureUserProfileInitialized(firebaseUser)
                    .onSuccess { refreshLocalCacheSnapshots() }
                    .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Profile sync failed") }
            }
        }
    }

    fun refreshLocalCacheSnapshots() {
        _cachedProfile.value = localCache?.loadProfile(currentUserId)
        _cachedHistory.value = localCache?.loadMatchHistory(currentUserId).orEmpty()
        _cachedTransactions.value = localCache?.loadTransactions(currentUserId).orEmpty()
    }

    fun retryProfileSync() {
        val user = firebaseUser
        if (user != null) {
            viewModelScope.launch {
                repository.ensureUserProfileInitialized(user)
                    .onSuccess {
                        refreshLocalCacheSnapshots()
                        _profileRetryTick.value += 1
                    }
                    .onFailure {
                        _feedback.tryEmit(it.localizedMessage ?: "Still offline. Cached progress remains safe.")
                        _profileRetryTick.value += 1
                    }
            }
        } else {
            refreshLocalCacheSnapshots()
            _profileRetryTick.value += 1
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val profileState: StateFlow<UiState<UserProfile?>> = if (isLocalOnlyGuest) {
        _cachedProfile
            .map { cached ->
                val resolved = cached ?: localCache?.createOrResumeLocalGuestSession()
                if (resolved != null) UiState.Success(resolved) else UiState.Loading
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = localCache?.loadProfile(currentUserId)?.let { UiState.Success(it) } ?: UiState.Loading
            )
    } else {
        _profileRetryTick.flatMapLatest {
            combine(
                repository.observeUserProfile(currentUserId),
                _cachedProfile
            ) { remote, cached ->
                val hasPendingOffline = (localCache?.loadPendingOfflineDelta(currentUserId)?.matchesDelta ?: 0) > 0
                val resolved = when {
                    remote != null && hasPendingOffline -> cached ?: remote
                    remote != null -> {
                        localCache?.saveProfile(currentUserId, remote)
                        remote
                    }
                    else -> cached
                }
                if (resolved != null) {
                    UiState.Success(resolved)
                } else {
                    UiState.Loading
                }
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val fallback = _cachedProfile.value
                if (fallback != null) {
                    emit(UiState.Success(fallback))
                } else {
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing profile", rootError)
                    emit(UiState.Error(rootError.message ?: "Unable to connect. Check internet and tap Retry."))
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = localCache?.loadProfile(currentUserId)?.let { UiState.Success(it) } ?: UiState.Loading
        )
    }

    val matchHistoryState: StateFlow<UiState<List<MatchHistoryEntry>>> = if (isLocalOnlyGuest) {
        _cachedHistory
            .map { UiState.Success(it) as UiState<List<MatchHistoryEntry>> }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Success(localCache?.loadMatchHistory(currentUserId).orEmpty())
            )
    } else {
        combine(
            repository.observeMatchHistory(currentUserId),
            _cachedHistory
        ) { remote, cached ->
            val merged = (remote + cached)
                .distinctBy { it.id.ifBlank { "${it.playedAtMs}_${it.modeLabel}" } }
                .sortedByDescending { it.playedAtMs }
                .take(30)
            UiState.Success(merged) as UiState<List<MatchHistoryEntry>>
        }.catch { error ->
            if (error is CancellationException) throw error
            emit(UiState.Success(_cachedHistory.value))
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(localCache?.loadMatchHistory(currentUserId).orEmpty())
        )
    }

    val transactionsState: StateFlow<UiState<List<WalletTransaction>>> = if (isLocalOnlyGuest) {
        _cachedTransactions
            .map { UiState.Success(it) as UiState<List<WalletTransaction>> }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Success(localCache?.loadTransactions(currentUserId).orEmpty())
            )
    } else {
        repository.observeTransactions(currentUserId).toUiState("transactions")
    }

    val friendsState: StateFlow<UiState<List<FriendEntry>>> = if (isLocalOnlyGuest) {
        MutableStateFlow(UiState.Success(emptyList()))
    } else {
        repository.observeFriends(currentUserId).toUiState("friends")
    }

    val incomingFriendRequestsState: StateFlow<UiState<List<FriendRequestEntry>>> = if (isLocalOnlyGuest) {
        MutableStateFlow(UiState.Success(emptyList()))
    } else {
        repository.observeIncomingFriendRequests(currentUserId).toUiState("incomingFriendRequests")
    }

    val outgoingFriendRequestsState: StateFlow<UiState<List<FriendRequestEntry>>> = if (isLocalOnlyGuest) {
        MutableStateFlow(UiState.Success(emptyList()))
    } else {
        repository.observeOutgoingFriendRequests(currentUserId).toUiState("outgoingFriendRequests")
    }

    val incomingMatchInvitesState: StateFlow<UiState<List<MatchInviteEntry>>> = if (isLocalOnlyGuest) {
        MutableStateFlow(UiState.Success(emptyList()))
    } else {
        repository.observeIncomingMatchInvites(currentUserId).toUiState("incomingMatchInvites")
    }

    val matchmakingQueueState: StateFlow<UiState<List<MatchmakingQueueEntry>>> = if (isLocalOnlyGuest) {
        MutableStateFlow(UiState.Success(emptyList()))
    } else {
        repository.observeMatchmakingQueue().toUiState("matchmakingQueue")
    }

    val notificationsState: StateFlow<UiState<List<NotificationEntry>>> = if (isLocalOnlyGuest) {
        MutableStateFlow(UiState.Success(emptyList()))
    } else {
        repository.observeNotifications(currentUserId).toUiState("notifications")
    }

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = if (isLocalOnlyGuest) {
        MutableStateFlow(UiState.Success(emptyList()))
    } else {
        repository.observeLeaderboard().toUiState("leaderboard")
    }

    val waitingRoomsState: StateFlow<UiState<List<MatchRoom>>> = if (isLocalOnlyGuest) {
        MutableStateFlow(UiState.Success(emptyList()))
    } else {
        repository.observeWaitingRooms().toUiState("waitingRooms")
    }

    val publicWaitingRoomsState: StateFlow<UiState<List<MatchRoom>>> = if (isLocalOnlyGuest) {
        MutableStateFlow(UiState.Success(emptyList()))
    } else {
        repository.observePublicWaitingRooms().toUiState("publicWaitingRooms")
    }

    val myActiveRoomsState: StateFlow<UiState<List<MatchRoom>>> = if (isLocalOnlyGuest) {
        MutableStateFlow(UiState.Success(emptyList()))
    } else {
        repository.observeMyActiveRooms(currentUserId).toUiState("myActiveRooms")
    }

    val announcementsState: StateFlow<UiState<List<AnnouncementEntry>>> = if (isLocalOnlyGuest) {
        MutableStateFlow(UiState.Success(emptyList()))
    } else {
        repository.observeActiveAnnouncements().toUiState("announcements")
    }

    val liveEventsState: StateFlow<UiState<List<ManagedGameEvent>>> = if (isLocalOnlyGuest) {
        MutableStateFlow(UiState.Success(emptyList()))
    } else {
        repository.observeLiveEvents().toUiState("liveEvents")
    }

    val rewardConfigState: StateFlow<UiState<RewardConfigEntry>> = if (isLocalOnlyGuest) {
        MutableStateFlow(UiState.Success(RewardConfigEntry()))
    } else {
        repository.observeRewardConfig().toUiState("rewardConfig")
    }

    fun todayKey(): String = repository.todayKey()

    fun updatePresenceStatus(status: String) {
        if (isLocalOnlyGuest) return
        viewModelScope.launch {
            repository.updatePresenceStatus(status)
        }
    }

    fun updateProfile(displayName: String, avatarIndex: Int, frameId: String) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        if (isLocalOnlyGuest) {
            localCache?.updateLocalProfileDetails(currentUserId, displayName, avatarIndex, frameId)
                ?.onSuccess {
                    refreshLocalCacheSnapshots()
                    _feedback.tryEmit("Profile updated!")
                }
                ?.onFailure { _feedback.tryEmit(it.localizedMessage ?: "Could not update profile") }
            return
        }
        viewModelScope.launch {
            repository.updateProfileDetails(profile, displayName, avatarIndex, frameId)
                .onSuccess {
                    refreshLocalCacheSnapshots()
                    _feedback.tryEmit("Profile updated!")
                }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Could not update profile") }
        }
    }

    fun upgradeAccountType(accountType: String, linkedEmail: String) {
        if (isLocalOnlyGuest) return
        viewModelScope.launch {
            repository.upgradeGuestAccountRecord(accountType, linkedEmail)
                .onSuccess {
                    refreshLocalCacheSnapshots()
                    _feedback.tryEmit("Account upgraded! Your Player ID, coins & progress are safely backed up.")
                }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Account upgrade sync failed") }
        }
    }

    fun updateSettings(
        soundEnabled: Boolean,
        musicEnabled: Boolean,
        hapticsEnabled: Boolean,
        autoMoveEnabled: Boolean,
        boardSkin: String,
        diceSkin: String
    ) {
        if (isLocalOnlyGuest) {
            localCache?.updateLocalSettings(
                currentUserId, soundEnabled, musicEnabled, hapticsEnabled, autoMoveEnabled, boardSkin, diceSkin
            )?.onSuccess { refreshLocalCacheSnapshots() }
                ?.onFailure { _feedback.tryEmit(it.localizedMessage ?: "Could not save settings") }
            return
        }
        viewModelScope.launch {
            repository.updateSettings(
                soundEnabled, musicEnabled, hapticsEnabled, autoMoveEnabled, boardSkin, diceSkin
            )
                .onSuccess { refreshLocalCacheSnapshots() }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Could not save settings") }
        }
    }

    fun claimDailyReward() {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        if (isLocalOnlyGuest) {
            localCache?.claimLocalDailyReward(currentUserId, todayKey())
                ?.onSuccess {
                    refreshLocalCacheSnapshots()
                    _feedback.tryEmit(it)
                }
                ?.onFailure { _feedback.tryEmit(it.localizedMessage ?: "Already claimed today") }
            return
        }
        viewModelScope.launch {
            repository.claimDailyReward(profile)
                .onSuccess { _feedback.tryEmit(it) }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Already claimed today") }
        }
    }

    fun spinWheel(sliceIndex: Int, useFreeDaily: Boolean) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        if (isLocalOnlyGuest) {
            localCache?.spinLocalLuckyWheel(currentUserId, sliceIndex, useFreeDaily, todayKey())
                ?.onSuccess {
                    refreshLocalCacheSnapshots()
                    _feedback.tryEmit(it)
                }
                ?.onFailure { _feedback.tryEmit(it.localizedMessage ?: "Spin failed") }
            return
        }
        viewModelScope.launch {
            repository.spinLuckyWheel(profile, sliceIndex, useFreeDaily)
                .onSuccess { _feedback.tryEmit(it) }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Spin failed") }
        }
    }

    fun purchaseOrEquipItem(item: StoreItem) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        if (isLocalOnlyGuest) {
            localCache?.purchaseOrEquipLocalStoreItem(currentUserId, item)
                ?.onSuccess {
                    refreshLocalCacheSnapshots()
                    _feedback.tryEmit(it)
                }
                ?.onFailure { _feedback.tryEmit(it.localizedMessage ?: "Purchase failed") }
            return
        }
        viewModelScope.launch {
            repository.purchaseStoreItem(profile, item)
                .onSuccess { _feedback.tryEmit(it) }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Purchase failed") }
        }
    }

    fun sendFriendRequest(playerCode: String) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.sendFriendRequestByPlayerCode(profile, playerCode)
                .onSuccess { _feedback.tryEmit(it) }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Player not found") }
        }
    }

    fun respondFriendRequest(request: FriendRequestEntry, accept: Boolean) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.respondFriendRequest(request, profile, accept)
                .onSuccess { _feedback.tryEmit(it) }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Action failed") }
        }
    }

    fun removeFriend(friendUid: String) {
        viewModelScope.launch {
            repository.removeFriend(friendUid)
                .onSuccess { _feedback.tryEmit("Friend removed") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Failed to remove friend") }
        }
    }

    suspend fun inviteFriendToOnlineMatch(friend: FriendEntry): Result<MatchRoom> {
        val profile = (profileState.value as? UiState.Success)?.data
            ?: return Result.failure(IllegalStateException("Profile loading..."))
        val existingWaiting = (myActiveRoomsState.value as? UiState.Success)?.data
            ?.firstOrNull { it.status == "WAITING" && it.memberUids.size < it.maxPlayers }
        val roomResult = if (existingWaiting != null) {
            Result.success(existingWaiting)
        } else {
            repository.createOnlineMatchRoom(profile, maxPlayers = 4, entryStake = 500)
        }
        val room = roomResult.getOrElse {
            _feedback.tryEmit(it.localizedMessage ?: "Could not create room")
            return Result.failure(it)
        }
        repository.sendFriendMatchInvite(profile, friend, room)
            .onSuccess { _feedback.tryEmit(it) }
            .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Invite failed") }
        return Result.success(room)
    }

    suspend fun respondMatchInvite(invite: MatchInviteEntry, accept: Boolean): Result<MatchRoom?> {
        val profile = (profileState.value as? UiState.Success)?.data
            ?: return Result.failure(IllegalStateException("Profile loading..."))
        return repository.respondMatchInvite(invite, profile, accept)
            .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Failed to join room") }
    }

    fun markNotificationsRead() {
        val list = (notificationsState.value as? UiState.Success)?.data ?: return
        if (list.none { it.unread }) return
        viewModelScope.launch {
            repository.markNotificationsRead(list)
        }
    }

    fun recordMatchOutcome(
        won: Boolean,
        entryStake: Int,
        potPayout: Int,
        capturesMade: Int,
        modeLabel: String = "Ludo Match"
    ) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        if (isLocalOnlyGuest) {
            localCache?.recordOfflineMatch(
                uid = currentUserId,
                won = won,
                entryStake = entryStake,
                potPayout = potPayout,
                capturesMade = capturesMade,
                modeLabel = modeLabel,
                queueCloudSyncDelta = false
            )
            refreshLocalCacheSnapshots()
            return
        }
        viewModelScope.launch {
            repository.recordMatchOutcome(profile, won, entryStake, potPayout, capturesMade, modeLabel)
                .onSuccess { refreshLocalCacheSnapshots() }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Could not save match stats") }
        }
    }

    suspend fun createOnlineRoom(maxPlayers: Int, entryStake: Int): Result<MatchRoom> {
        val profile = (profileState.value as? UiState.Success)?.data
            ?: return Result.failure(IllegalStateException("Profile loading..."))
        return repository.createOnlineMatchRoom(profile, maxPlayers, entryStake)
    }

    suspend fun autoMatchOnlineRoom(maxPlayers: Int, entryStake: Int): Result<MatchRoom> {
        val profile = (profileState.value as? UiState.Success)?.data
            ?: return Result.failure(IllegalStateException("Profile loading..."))
        return repository.findOrCreateAutoMatchRoom(profile, maxPlayers, entryStake)
    }

    suspend fun joinOnlineRoomByCode(code: String): Result<MatchRoom> {
        val profile = (profileState.value as? UiState.Success)?.data
            ?: return Result.failure(IllegalStateException("Profile loading..."))
        return repository.joinRoomByCode(code, profile)
    }

    suspend fun joinOnlineRoom(room: MatchRoom): Result<MatchRoom> {
        val profile = (profileState.value as? UiState.Success)?.data
            ?: return Result.failure(IllegalStateException("Profile loading..."))
        return repository.joinOnlineMatchRoom(room, profile)
    }

    suspend fun leaveOrCancelOnlineRoom(roomId: String): Result<Unit> {
        return repository.leaveOnlineMatchRoom(roomId)
    }

    fun observeMatchRoom(roomId: String): Flow<MatchRoom?> =
        repository.observeMatchRoom(roomId)

    fun observeRoomMessages(roomId: String): Flow<List<RoomChatMessage>> =
        repository.observeRoomMessages(roomId)

    fun setPendingDeepLinkRoomCode(code: String?) {
        _pendingDeepLinkRoomCode.value = code?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
    }

    fun consumePendingDeepLinkRoomCode(): String? {
        val code = _pendingDeepLinkRoomCode.value
        _pendingDeepLinkRoomCode.value = null
        return code
    }

    fun recordVisitedRoom(room: MatchRoom) {
        if (room.id.isBlank() || room.roomCode.isBlank()) return
        val record = RecentRoomRecord(
            roomId = room.id,
            roomCode = room.roomCode,
            roomName = room.roomName.ifBlank { "Royal Room" },
            maxPlayers = room.maxPlayers,
            entryStake = room.entryStake,
            ruleVariant = room.ruleVariant,
            visitedAtMs = System.currentTimeMillis()
        )
        _recentRooms.value = roomPrefs?.recordVisitedRoom(record)
            ?: (listOf(record) + _recentRooms.value.filterNot { it.roomId == record.roomId }).take(10)
    }

    fun toggleMuteChatUser(targetUid: String) {
        if (targetUid.isBlank() || targetUid == currentUserId) return
        val updated = roomPrefs?.toggleMutedUid(targetUid)
            ?: _mutedChatUids.value.let { if (targetUid in it) it - targetUid else it + targetUid }
        _mutedChatUids.value = updated
        val muted = targetUid in updated
        _feedback.tryEmit(if (muted) "Player muted in chat." else "Player unmuted.")
    }

    private fun currentOtherActiveRoomCode(excludingRoomId: String? = null): String? {
        val rooms = (myActiveRoomsState.value as? UiState.Success)?.data.orEmpty()
        return rooms.firstOrNull {
            it.id != excludingRoomId && (it.status == "WAITING" || it.status == "PLAYING")
        }?.roomCode
    }

    suspend fun createCustomLobbyRoom(
        roomName: String,
        visibility: String,
        password: String?,
        maxPlayers: Int,
        entryStake: Int,
        ruleVariant: String,
        turnDurationSec: Int
    ): Result<MatchRoom> {
        val profile = (profileState.value as? UiState.Success)?.data
            ?: return Result.failure(IllegalStateException("Profile loading..."))
        val myActive = (myActiveRoomsState.value as? UiState.Success)?.data.orEmpty()
        val now = System.currentTimeMillis()
        recentCreatedTimestampsMs.removeAll { it < now - 10L * 60L * 1000L }
        return repository.createCustomRoom(
            profile = profile,
            roomName = roomName,
            visibility = visibility,
            password = password,
            maxPlayers = maxPlayers,
            entryStake = entryStake,
            ruleVariant = ruleVariant,
            turnDurationSec = turnDurationSec,
            myActiveRooms = myActive,
            recentCreationTimestampsMs = recentCreatedTimestampsMs.toList()
        ).onSuccess { room ->
            recentCreatedTimestampsMs += now
            recordVisitedRoom(room)
        }.onFailure {
            _feedback.tryEmit(it.localizedMessage ?: "Could not create room")
        }
    }

    suspend fun joinCustomRoomByCode(codeOrLink: String, password: String?): Result<MatchRoom> {
        val profile = (profileState.value as? UiState.Success)?.data
            ?: return Result.failure(IllegalStateException("Profile loading..."))
        return repository.joinCustomRoomByCode(
            codeOrLinkInput = codeOrLink,
            passwordInput = password,
            profile = profile,
            myOtherActiveRoomCode = currentOtherActiveRoomCode()
        ).onSuccess { recordVisitedRoom(it) }
    }

    suspend fun joinCustomLobbyRoom(room: MatchRoom, password: String?): Result<MatchRoom> {
        val profile = (profileState.value as? UiState.Success)?.data
            ?: return Result.failure(IllegalStateException("Profile loading..."))
        return repository.joinCustomLobbyRoom(
            room = room,
            passwordInput = password,
            profile = profile,
            myOtherActiveRoomCode = currentOtherActiveRoomCode(excludingRoomId = room.id)
        ).onSuccess { recordVisitedRoom(it) }
    }

    suspend fun quickJoinCustomPublicRoom(): Result<MatchRoom> {
        val profile = (profileState.value as? UiState.Success)?.data
            ?: return Result.failure(IllegalStateException("Profile loading..."))
        return repository.quickJoinPublicRoom(
            profile = profile,
            myOtherActiveRoomCode = currentOtherActiveRoomCode()
        ).onSuccess { recordVisitedRoom(it) }
    }

    fun inviteFriendToSpecificRoom(friend: FriendEntry, room: MatchRoom) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.sendFriendMatchInvite(profile, friend, room)
                .onSuccess { _feedback.tryEmit(it) }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Invite failed") }
        }
    }

    fun toggleRoomReady(roomId: String) {
        viewModelScope.launch {
            repository.toggleRoomReady(roomId)
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Could not update ready state") }
        }
    }

    fun updateRoomLobbySettings(
        roomId: String,
        roomName: String,
        visibility: String,
        maxPlayers: Int,
        entryStake: Int,
        ruleVariant: String,
        turnDurationSec: Int
    ) {
        viewModelScope.launch {
            repository.updateRoomLobbySettings(
                roomId, roomName, visibility, maxPlayers, entryStake, ruleVariant, turnDurationSec
            ).onSuccess {
                _feedback.tryEmit("Room settings updated!")
            }.onFailure {
                _feedback.tryEmit(it.localizedMessage ?: "Could not update settings")
            }
        }
    }

    fun setRoomLocked(roomId: String, locked: Boolean) {
        viewModelScope.launch {
            repository.setRoomLocked(roomId, locked)
                .onSuccess { _feedback.tryEmit(if (locked) "Room locked" else "Room unlocked") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Lock update failed") }
        }
    }

    fun kickRoomPlayer(roomId: String, targetUid: String) {
        viewModelScope.launch {
            repository.kickRoomPlayer(roomId, targetUid)
                .onSuccess { _feedback.tryEmit("Player removed from room.") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Could not remove player") }
        }
    }

    fun transferRoomHost(roomId: String, targetUid: String) {
        viewModelScope.launch {
            repository.transferRoomHost(roomId, targetUid)
                .onSuccess { _feedback.tryEmit("Host ownership transferred.") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Could not transfer host") }
        }
    }

    suspend fun startCustomLobbyMatch(roomId: String): Result<Unit> {
        return repository.startOnlineMatchNow(roomId)
            .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Cannot start match yet") }
    }

    suspend fun closeCustomLobbyRoom(roomId: String): Result<Unit> {
        return repository.closeWaitingRoom(roomId, "Closed by Room Host")
            .onSuccess { _feedback.tryEmit("Room closed.") }
            .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Could not close room") }
    }

    fun sendRoomChatMessage(roomId: String, text: String, messageType: String = "TEXT") {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.sendRoomChatMessage(roomId, profile, text, messageType)
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Message failed") }
        }
    }

    fun submitPlayerReport(category: String, targetPlayerCode: String, description: String) {
        if (isLocalOnlyGuest) {
            _feedback.tryEmit("Sign in with Google to submit online support reports.")
            return
        }
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.submitPlayerReport(profile, targetPlayerCode, category, description)
                .onSuccess { _feedback.tryEmit(it) }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Could not submit report") }
        }
    }

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private companion object {
        const val TAG = "MainVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
