package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.OwnerAdminPolicy
import com.example.data.OwnerAdminRepository
import com.example.model.AnnouncementEntry
import com.example.model.AuditLogEntry
import com.example.model.DiceControlConfig
import com.example.model.LeaderboardEntry
import com.example.model.ManagedGameEvent
import com.example.model.MatchRoom
import com.example.model.OwnerDashboardStats
import com.example.model.PlayerReportEntry
import com.example.model.RewardConfigEntry
import com.example.model.SecurityAlertEntry
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import com.example.model.WalletTransaction
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class OwnerAdminViewModel(
    private val repository: OwnerAdminRepository,
    private val firebaseUser: FirebaseUser?
) : ViewModel() {

    private val _isVerifiedOwner = MutableStateFlow(false)
    val isVerifiedOwner: StateFlow<Boolean> = _isVerifiedOwner.asStateFlow()

    private val _isVerificationComplete = MutableStateFlow(false)
    val isVerificationComplete: StateFlow<Boolean> = _isVerificationComplete.asStateFlow()

    private val _hasCustomClaim = MutableStateFlow(false)
    val hasCustomClaim: StateFlow<Boolean> = _hasCustomClaim.asStateFlow()

    private val _twoFactorCount = MutableStateFlow(0)
    val twoFactorCount: StateFlow<Int> = _twoFactorCount.asStateFlow()

    private val _lastSessionVerifiedAtMs = MutableStateFlow(0L)
    private val _sessionSecondsRemaining = MutableStateFlow((OwnerAdminPolicy.OWNER_SESSION_TTL_MS / 1000L).toInt())
    val sessionSecondsRemaining: StateFlow<Int> = _sessionSecondsRemaining.asStateFlow()

    private val _isSessionExpired = MutableStateFlow(false)
    val isSessionExpired: StateFlow<Boolean> = _isSessionExpired.asStateFlow()

    private val _users = MutableStateFlow<List<UserProfile>>(emptyList())
    val users: StateFlow<List<UserProfile>> = _users.asStateFlow()

    private val _matchRooms = MutableStateFlow<List<MatchRoom>>(emptyList())
    val matchRooms: StateFlow<List<MatchRoom>> = _matchRooms.asStateFlow()

    private val _voiceRooms = MutableStateFlow<List<VoiceRoom>>(emptyList())
    val voiceRooms: StateFlow<List<VoiceRoom>> = _voiceRooms.asStateFlow()

    private val _diceConfig = MutableStateFlow(DiceControlConfig())
    val diceConfig: StateFlow<DiceControlConfig> = _diceConfig.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AuditLogEntry>>(emptyList())
    val auditLogs: StateFlow<List<AuditLogEntry>> = _auditLogs.asStateFlow()

    private val _securityAlerts = MutableStateFlow<List<SecurityAlertEntry>>(emptyList())
    val securityAlerts: StateFlow<List<SecurityAlertEntry>> = _securityAlerts.asStateFlow()

    private val _reports = MutableStateFlow<List<PlayerReportEntry>>(emptyList())
    val reports: StateFlow<List<PlayerReportEntry>> = _reports.asStateFlow()

    private val _managedEvents = MutableStateFlow<List<ManagedGameEvent>>(emptyList())
    val managedEvents: StateFlow<List<ManagedGameEvent>> = _managedEvents.asStateFlow()

    private val _rewardConfig = MutableStateFlow(RewardConfigEntry())
    val rewardConfig: StateFlow<RewardConfigEntry> = _rewardConfig.asStateFlow()

    private val _announcements = MutableStateFlow<List<AnnouncementEntry>>(emptyList())
    val announcements: StateFlow<List<AnnouncementEntry>> = _announcements.asStateFlow()

    private val _inspectedTransactions = MutableStateFlow<List<WalletTransaction>>(emptyList())
    val inspectedTransactions: StateFlow<List<WalletTransaction>> = _inspectedTransactions.asStateFlow()

    private val _globalTransactions = MutableStateFlow<List<WalletTransaction>>(emptyList())
    val globalTransactions: StateFlow<List<WalletTransaction>> = _globalTransactions.asStateFlow()

    private val _leaderboardSnapshot = MutableStateFlow<List<LeaderboardEntry>>(emptyList())

    private val _feedback = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedback = _feedback.asSharedFlow()

    private var streamJobs: List<Job> = emptyList()
    private var sessionTimerJob: Job? = null

    val dashboardStats: StateFlow<OwnerDashboardStats> = combine(
        _users,
        _leaderboardSnapshot,
        _matchRooms,
        _reports,
        _rewardConfig,
        _managedEvents,
        _voiceRooms
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        OwnerAdminPolicy.computeDashboardStats(
            users = arr[0] as List<UserProfile>,
            leaderboard = arr[1] as List<LeaderboardEntry>,
            rooms = arr[2] as List<MatchRoom>,
            reports = arr[3] as List<PlayerReportEntry>,
            rewardConfig = arr[4] as RewardConfigEntry,
            events = arr[5] as List<ManagedGameEvent>,
            voiceRooms = arr[6] as List<VoiceRoom>
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = OwnerDashboardStats()
    )

    val analyticsSnapshot: StateFlow<OwnerAdminPolicy.AnalyticsSnapshot> = combine(
        _users,
        _leaderboardSnapshot,
        _matchRooms,
        _globalTransactions,
        _managedEvents
    ) { users, lb, rooms, txs, events ->
        OwnerAdminPolicy.computeAnalyticsSnapshot(
            users = users,
            leaderboard = lb,
            rooms = rooms,
            transactions = txs,
            events = events
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = OwnerAdminPolicy.AnalyticsSnapshot()
    )

    val suspiciousTransactions: StateFlow<List<WalletTransaction>> = _globalTransactions
        .map { OwnerAdminPolicy.detectSuspiciousTransactions(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val duplicateClusters: StateFlow<List<OwnerAdminPolicy.DuplicateAccountCluster>> = _users
        .map { OwnerAdminPolicy.detectDuplicateAccounts(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            val res = repository.verifyOwnerSessionDetails(firebaseUser, forceRefresh = false).getOrNull()
            val verified = res?.verified == true
            _isVerifiedOwner.value = verified
            _hasCustomClaim.value = res?.hasCustomClaim == true
            _twoFactorCount.value = res?.twoFactorCount ?: 0
            _isVerificationComplete.value = true
            if (verified) {
                _lastSessionVerifiedAtMs.value = System.currentTimeMillis()
                _isSessionExpired.value = false
                startAdminStreams()
                startSessionCountdown()
            }
        }
    }

    fun refreshOwnerSession() {
        viewModelScope.launch {
            val res = repository.verifyOwnerSessionDetails(firebaseUser, forceRefresh = true).getOrNull()
            val verified = res?.verified == true
            _isVerifiedOwner.value = verified
            _hasCustomClaim.value = res?.hasCustomClaim == true
            _twoFactorCount.value = res?.twoFactorCount ?: 0
            if (verified) {
                _lastSessionVerifiedAtMs.value = System.currentTimeMillis()
                _isSessionExpired.value = false
                _feedback.tryEmit("Owner session re-verified.")
                if (streamJobs.isEmpty()) startAdminStreams()
                startSessionCountdown()
            } else {
                _isSessionExpired.value = true
                _feedback.tryEmit("Owner verification failed.")
            }
        }
    }

    fun touchSessionActivity() {
        if (_isVerifiedOwner.value && !_isSessionExpired.value) {
            _lastSessionVerifiedAtMs.value = System.currentTimeMillis()
        }
    }

    private fun startSessionCountdown() {
        sessionTimerJob?.cancel()
        sessionTimerJob = viewModelScope.launch {
            while (true) {
                val lastMs = _lastSessionVerifiedAtMs.value
                val nowMs = System.currentTimeMillis()
                val remainingMs = (OwnerAdminPolicy.OWNER_SESSION_TTL_MS - (nowMs - lastMs)).coerceAtLeast(0L)
                _sessionSecondsRemaining.value = (remainingMs / 1000L).toInt()
                _isSessionExpired.value = OwnerAdminPolicy.isSessionExpired(lastMs, nowMs)
                delay(1000L)
            }
        }
    }

    fun updateLeaderboardSnapshot(entries: List<LeaderboardEntry>) {
        _leaderboardSnapshot.value = entries
    }

    fun reportUnauthorizedNavigationAttempt(route: String) {
        viewModelScope.launch {
            repository.logUnauthorizedAttempt(
                route = route,
                reason = "Non-owner attempted to open protected Owner Command Center route."
            )
        }
    }

    private fun startAdminStreams() {
        streamJobs.forEach { it.cancel() }
        streamJobs = listOf(
            viewModelScope.launch {
                repository.observeAllUsers().catch { }.collect { _users.value = it }
            },
            viewModelScope.launch {
                repository.observeAllMatchRooms().catch { }.collect { _matchRooms.value = it }
            },
            viewModelScope.launch {
                repository.observeDiceControlConfig().catch { }.collect { _diceConfig.value = it }
            },
            viewModelScope.launch {
                repository.observeAuditLogs().catch { }.collect { _auditLogs.value = it }
            },
            viewModelScope.launch {
                repository.observeSecurityAlerts().catch { }.collect { _securityAlerts.value = it }
            },
            viewModelScope.launch {
                repository.observePlayerReports().catch { }.collect { _reports.value = it }
            },
            viewModelScope.launch {
                repository.observeManagedEvents().catch { }.collect { _managedEvents.value = it }
            },
            viewModelScope.launch {
                repository.observeRewardConfig().catch { }.collect { _rewardConfig.value = it }
            },
            viewModelScope.launch {
                repository.observeAnnouncements().catch { }.collect { _announcements.value = it }
            },
            viewModelScope.launch {
                repository.observeRecentGlobalTransactions().catch { }.collect { _globalTransactions.value = it }
            },
            viewModelScope.launch {
                repository.observeAllVoiceRooms().catch { }.collect { _voiceRooms.value = it }
            }
        )
    }

    fun inspectPlayerTransactions(targetUid: String) {
        touchSessionActivity()
        viewModelScope.launch {
            repository.fetchPlayerTransactions(targetUid)
                .onSuccess { _inspectedTransactions.value = it }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Failed to load transactions") }
        }
    }

    fun configureTestDice(
        enabled: Boolean,
        forcedValue: Int,
        targetRoomId: String,
        skinId: String
    ) {
        touchSessionActivity()
        viewModelScope.launch {
            repository.configureTestDice(enabled, forcedValue, targetRoomId, skinId)
                .onSuccess {
                    _feedback.tryEmit(
                        if (enabled) "Test dice armed ($forcedValue) for private dev testing."
                        else "Test dice disabled (random rolls restored)."
                    )
                }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Failed to update test dice") }
        }
    }

    fun resetTestDice(targetRoomId: String = "") {
        touchSessionActivity()
        viewModelScope.launch {
            repository.resetTestDice(targetRoomId)
                .onSuccess { _feedback.tryEmit("Test dice configuration reset.") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Reset failed") }
        }
    }

    suspend fun createPrivateTestMatch(ownerProfile: UserProfile, forcedValue: Int, maxPlayers: Int): Result<MatchRoom> {
        touchSessionActivity()
        return repository.createPrivateTestMatch(ownerProfile, forcedValue, maxPlayers)
            .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Could not create test match") }
    }

    fun toggleSuspension(targetUid: String, suspend: Boolean, reason: String) {
        touchSessionActivity()
        viewModelScope.launch {
            repository.setPlayerSuspension(targetUid, suspend, reason)
                .onSuccess {
                    _feedback.tryEmit(if (suspend) "Account suspended & logged." else "Account restored & logged.")
                }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Moderation action failed") }
        }
    }

    fun grantPromotionalReward(targetUid: String, currency: String, amount: Int, reason: String) {
        touchSessionActivity()
        viewModelScope.launch {
            repository.grantPromotionalReward(targetUid, currency, amount, reason)
                .onSuccess { _feedback.tryEmit(it) }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Grant failed") }
        }
    }

    fun resolveReport(reportId: String, status: String, note: String) {
        touchSessionActivity()
        viewModelScope.launch {
            repository.resolveReport(reportId, status, note)
                .onSuccess { _feedback.tryEmit("Report updated -> $status") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Could not update report") }
        }
    }

    fun saveEvent(
        eventId: String?,
        title: String,
        subtitle: String,
        badge: String,
        rewardCoins: Int,
        rewardDiamonds: Int,
        targetWins: Int,
        metricType: String,
        active: Boolean,
        eventType: String = "EVENT",
        entryStake: Int = 0,
        startDateLabel: String = "",
        endDateLabel: String = ""
    ) {
        touchSessionActivity()
        viewModelScope.launch {
            repository.saveManagedEvent(
                eventId, title, subtitle, badge, rewardCoins, rewardDiamonds, targetWins, metricType, active,
                eventType, entryStake, startDateLabel, endDateLabel
            )
                .onSuccess { _feedback.tryEmit(if (eventType == "TOURNAMENT") "Tournament saved!" else "Live event saved!") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Failed to save event") }
        }
    }

    fun saveRewardConfig(config: RewardConfigEntry) {
        touchSessionActivity()
        viewModelScope.launch {
            repository.saveRewardConfig(config)
                .onSuccess { _feedback.tryEmit("System & Economy config saved!") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Failed to save config") }
        }
    }

    fun publishAnnouncement(
        announcementId: String?,
        title: String,
        message: String,
        priority: String,
        active: Boolean
    ) {
        touchSessionActivity()
        viewModelScope.launch {
            repository.publishAnnouncement(announcementId, title, message, priority, active)
                .onSuccess { _feedback.tryEmit("Announcement updated!") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Failed to publish announcement") }
        }
    }

    fun closeRoom(roomId: String, reason: String) {
        touchSessionActivity()
        viewModelScope.launch {
            repository.closeRoomAsOwner(roomId, reason)
                .onSuccess { _feedback.tryEmit("Room closed and audited.") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Failed to close room") }
        }
    }

    fun closeVoiceRoom(roomId: String, reason: String) {
        touchSessionActivity()
        viewModelScope.launch {
            repository.closeVoiceRoomAsOwner(roomId, reason)
                .onSuccess { _feedback.tryEmit("AGPS Voice room closed and audited.") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "Failed to close voice room") }
        }
    }

    override fun onCleared() {
        super.onCleared()
        sessionTimerJob?.cancel()
        streamJobs.forEach { it.cancel() }
    }
}
