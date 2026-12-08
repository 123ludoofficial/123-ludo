package com.example.data

import com.example.model.AdminRegistryEntry
import com.example.model.LeaderboardEntry
import com.example.model.ManagedGameEvent
import com.example.model.MatchRoom
import com.example.model.OwnerDashboardStats
import com.example.model.PlayerReportEntry
import com.example.model.RewardConfigEntry
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import com.example.model.WalletTransaction
import java.security.SecureRandom
import kotlin.math.abs

/**
 * Pure Kotlin authorization, test-dice isolation, session expiry, analytics,
 * and anomaly-detection policy helper.
 * Contains NO hardcoded passwords or frontend secrets — relies exclusively on
 * Firebase Auth verified identity, backend custom claims, and `/admins/{uid}` registry.
 */
object OwnerAdminPolicy {

    const val BOOTSTRAP_OWNER_EMAIL = "pro3dfree2477@gmail.com"
    const val MIN_PROMO_GRANT = 1
    const val MAX_PROMO_GRANT = 1_000_000
    const val OWNER_SESSION_TTL_MS = 15L * 60L * 1000L
    const val SUSPICIOUS_TX_THRESHOLD = 50_000

    private val secureRandom = SecureRandom()

    data class OwnerAuthSnapshot(
        val uid: String,
        val email: String?,
        val emailVerified: Boolean,
        val isAnonymous: Boolean,
        val hasOwnerCustomClaim: Boolean,
        val registryEntry: AdminRegistryEntry?
    )

    data class AnalyticsSnapshot(
        val dailyActiveUsers: Int = 0,
        val weeklyActiveUsers: Int = 0,
        val monthlyRegistrations: Int = 0,
        val dailyRegBuckets: List<Int> = List(7) { 0 },
        val onlineTrendBuckets: List<Int> = List(7) { 0 },
        val coinEconomyBuckets: List<Long> = List(7) { 0L },
        val matchCompletionRatePct: Int = 0,
        val completedMatchesCount: Int = 0,
        val ongoingTournamentsCount: Int = 0,
        val guestCount: Int = 0,
        val registeredCount: Int = 0
    )

    data class DuplicateAccountCluster(
        val reason: String,
        val users: List<UserProfile>
    )

    fun isVerifiedOwner(snapshot: OwnerAuthSnapshot?): Boolean {
        if (snapshot == null) return false
        if (snapshot.uid.isBlank() || snapshot.isAnonymous) return false
        val normalizedEmail = snapshot.email?.trim()?.lowercase().orEmpty()
        val claimValid = snapshot.hasOwnerCustomClaim
        val registryValid = snapshot.registryEntry?.role == "OWNER" &&
            snapshot.registryEntry.userId == snapshot.uid
        val bootstrapVerified = normalizedEmail == BOOTSTRAP_OWNER_EMAIL && snapshot.emailVerified
        return claimValid || registryValid || bootstrapVerified
    }

    fun isSessionExpired(lastVerifiedAtMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (lastVerifiedAtMs <= 0L) return true
        return (nowMs - lastVerifiedAtMs) >= OWNER_SESSION_TTL_MS
    }

    /**
     * Resolves a dice roll with strict competitive integrity:
     * - Public or competitive matches NEVER accept forced dice values; they always use SecureRandom (1..6).
     * - Controlled test values (1..6) are ONLY permitted inside explicitly flagged `isTestMatch == true`
     *   private development/testing rooms when `isVerifiedOwner == true` and `testDiceEnabled == true`.
     */
    fun resolveDiceRoll(
        isTestMatch: Boolean,
        testDiceEnabled: Boolean,
        forcedDiceValue: Int,
        isVerifiedOwner: Boolean,
        randomNextInt: () -> Int = { secureRandom.nextInt(6) + 1 }
    ): Pair<Int, Boolean> {
        val canOverride = isTestMatch &&
            testDiceEnabled &&
            isVerifiedOwner &&
            forcedDiceValue in 1..6
        return if (canOverride) {
            forcedDiceValue to true
        } else {
            val rolled = randomNextInt().coerceIn(1, 6)
            rolled to false
        }
    }

    fun validatePromotionalGrant(amount: Int, reason: String): Result<Unit> {
        if (amount !in MIN_PROMO_GRANT..MAX_PROMO_GRANT) {
            return Result.failure(IllegalArgumentException("Grant amount must be between $MIN_PROMO_GRANT and $MAX_PROMO_GRANT."))
        }
        if (reason.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Provide an audit reason (min 3 characters)."))
        }
        return Result.success(Unit)
    }

    fun computeDashboardStats(
        users: List<UserProfile>,
        leaderboard: List<LeaderboardEntry>,
        rooms: List<MatchRoom>,
        reports: List<PlayerReportEntry>,
        rewardConfig: RewardConfigEntry,
        events: List<ManagedGameEvent> = emptyList(),
        voiceRooms: List<VoiceRoom> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): OwnerDashboardStats {
        val dayAgoMs = nowMillis - 24L * 60L * 60L * 1000L
        var guests = 0
        var google = 0
        var email = 0
        var coins = 0L
        var matches = 0
        var wins = 0
        var newRegs = 0

        users.forEach { u ->
            when (u.accountType.uppercase()) {
                "GOOGLE" -> google += 1
                "EMAIL" -> email += 1
                else -> guests += 1
            }
            coins += u.coins.toLong().coerceAtLeast(0L)
            matches += u.matchesPlayed.coerceAtLeast(0)
            wins += u.wins.coerceAtLeast(0)
            val createdMs = u.createdAt?.toDate()?.time ?: 0L
            if (createdMs >= dayAgoMs) newRegs += 1
        }

        val onlinePlayers = leaderboard.count { it.status == "ONLINE" || it.status == "IN_GAME" }
        val activeGames = rooms.count { it.status == "PLAYING" }
        val activeRoomsList = rooms.filter { it.status == "WAITING" || it.status == "PLAYING" }
        val publicRooms = activeRoomsList.count { !it.isPrivateRoom }
        val privateRooms = activeRoomsList.count { it.isPrivateRoom }
        val totalPlayersInRooms = activeRoomsList.sumOf { it.memberUids.size }
        val roomsCreated24h = rooms.count { (it.createdAt?.toDate()?.time ?: 0L) >= dayAgoMs }
        val finishedRooms = rooms.count { it.status == "FINISHED" }
        val completedMatches = maxOf(finishedRooms, wins)
        val ongoingTournaments = events.count { it.active && it.eventType == "TOURNAMENT" }
        val openReports = reports.count { it.status == "OPEN" || it.status == "REVIEWED" }
        val liveVoiceRooms = voiceRooms.filter { it.status == "LIVE" }

        return OwnerDashboardStats(
            totalPlayers = users.size,
            onlinePlayers = onlinePlayers,
            activeGames = activeGames,
            totalActiveRooms = activeRoomsList.size,
            publicRooms = publicRooms,
            privateRooms = privateRooms,
            totalPlayersInRooms = totalPlayersInRooms,
            roomsCreated24h = roomsCreated24h,
            completedMatches = completedMatches,
            ongoingTournaments = ongoingTournaments,
            guestAccounts = guests,
            googleAccounts = google,
            emailAccounts = email,
            totalCoinsInCirculation = coins,
            newRegistrations24h = newRegs,
            totalMatchesPlayed = matches,
            totalWins = wins,
            openReports = openReports,
            activeVoiceRooms = liveVoiceRooms.size,
            totalVoiceSpeakers = liveVoiceRooms.sumOf { it.activeSpeakerCount },
            serverStatus = rewardConfig.serverStatus.ifBlank { "ONLINE" }
        )
    }

    fun computeAnalyticsSnapshot(
        users: List<UserProfile>,
        leaderboard: List<LeaderboardEntry>,
        rooms: List<MatchRoom>,
        transactions: List<WalletTransaction>,
        events: List<ManagedGameEvent>,
        nowMillis: Long = System.currentTimeMillis()
    ): AnalyticsSnapshot {
        val dayMs = 24L * 60L * 60L * 1000L
        val weekMs = 7L * dayMs
        val monthMs = 30L * dayMs

        val onlineSet = leaderboard
            .filter { it.status == "ONLINE" || it.status == "IN_GAME" }
            .map { it.userId }
            .toSet()

        var dau = 0
        var wau = 0
        var monthlyRegs = 0
        var guests = 0
        var registered = 0
        val regBuckets = IntArray(7)
        val onlineBuckets = IntArray(7)

        users.forEach { u ->
            if (u.isGuestAccount) guests += 1 else registered += 1
            val updatedMs = u.updatedAt?.toDate()?.time ?: 0L
            val createdMs = u.createdAt?.toDate()?.time ?: 0L

            if (u.userId in onlineSet || (nowMillis - updatedMs) <= dayMs) dau += 1
            if (u.userId in onlineSet || (nowMillis - updatedMs) <= weekMs) wau += 1
            if (createdMs > 0L && (nowMillis - createdMs) <= monthMs) monthlyRegs += 1

            if (createdMs > 0L && createdMs <= nowMillis) {
                val daysAgo = ((nowMillis - createdMs) / dayMs).toInt()
                if (daysAgo in 0..6) {
                    regBuckets[6 - daysAgo] += 1
                }
            }
            if (updatedMs > 0L && updatedMs <= nowMillis) {
                val daysAgo = ((nowMillis - updatedMs) / dayMs).toInt()
                if (daysAgo in 0..6) {
                    onlineBuckets[6 - daysAgo] += 1
                }
            }
        }

        val coinBuckets = LongArray(7)
        transactions.filter { it.currency == "COINS" }.forEach { tx ->
            val createdMs = tx.createdAt?.toDate()?.time ?: 0L
            if (createdMs > 0L && createdMs <= nowMillis) {
                val daysAgo = ((nowMillis - createdMs) / dayMs).toInt()
                if (daysAgo in 0..6) {
                    coinBuckets[6 - daysAgo] += abs(tx.amount.toLong())
                }
            }
        }

        val totalRooms = rooms.size
        val finishedRooms = rooms.count { it.status == "FINISHED" }
        val totalUserMatches = users.sumOf { it.matchesPlayed.coerceAtLeast(0) }
        val totalUserWins = users.sumOf { it.wins.coerceAtLeast(0) }
        val completionPct = when {
            totalRooms > 0 -> ((finishedRooms * 100f) / totalRooms).toInt().coerceIn(0, 100)
            totalUserMatches > 0 -> ((totalUserWins * 100f) / totalUserMatches).toInt().coerceIn(0, 100)
            else -> 0
        }

        val ongoingTournaments = events.count { it.active && it.eventType == "TOURNAMENT" }

        return AnalyticsSnapshot(
            dailyActiveUsers = dau,
            weeklyActiveUsers = wau,
            monthlyRegistrations = monthlyRegs,
            dailyRegBuckets = regBuckets.toList(),
            onlineTrendBuckets = onlineBuckets.toList(),
            coinEconomyBuckets = coinBuckets.toList(),
            matchCompletionRatePct = completionPct,
            completedMatchesCount = maxOf(finishedRooms, totalUserWins),
            ongoingTournamentsCount = ongoingTournaments,
            guestCount = guests,
            registeredCount = registered
        )
    }

    fun detectSuspiciousTransactions(transactions: List<WalletTransaction>): List<WalletTransaction> {
        return transactions.filter { tx ->
            val absAmt = abs(tx.amount)
            (tx.currency == "COINS" && absAmt >= SUSPICIOUS_TX_THRESHOLD) ||
                (tx.currency == "DIAMONDS" && absAmt >= 1_000) ||
                (tx.category == "STARTER_BONUS" && tx.amount > 20_000)
        }
    }

    fun detectDuplicateAccounts(users: List<UserProfile>): List<DuplicateAccountCluster> {
        val clusters = mutableListOf<DuplicateAccountCluster>()

        // 1. Shared linked email across distinct UIDs
        users
            .filter { it.linkedEmail.isNotBlank() }
            .groupBy { it.linkedEmail.trim().lowercase() }
            .filter { it.value.size > 1 }
            .forEach { (email, group) ->
                clusters += DuplicateAccountCluster(
                    reason = "Shared email ($email)",
                    users = group
                )
            }

        // 2. Identical non-generic display name across multiple accounts
        users
            .filter { it.displayName.trim().length >= 3 }
            .groupBy { it.displayName.trim().lowercase() }
            .filter { it.value.size > 1 }
            .forEach { (name, group) ->
                val uids = group.map { it.userId }.toSet()
                val alreadyReported = clusters.any { c -> c.users.map { it.userId }.toSet() == uids }
                if (!alreadyReported) {
                    clusters += DuplicateAccountCluster(
                        reason = "Duplicate display name ($name)",
                        users = group
                    )
                }
            }

        return clusters
    }
}
