package com.example

import com.example.data.OwnerAdminPolicy
import com.example.model.AdminRegistryEntry
import com.example.model.LeaderboardEntry
import com.example.model.ManagedGameEvent
import com.example.model.MatchRoom
import com.example.model.PlayerReportEntry
import com.example.model.RewardConfigEntry
import com.example.model.UserProfile
import com.example.model.WalletTransaction
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class OwnerAdminPolicyTest {

    @Test
    fun isVerifiedOwner_rejectsNullBlankAnonymousUnverifiedAndRegularUsers() {
        assertFalse(OwnerAdminPolicy.isVerifiedOwner(null))

        assertFalse(
            OwnerAdminPolicy.isVerifiedOwner(
                OwnerAdminPolicy.OwnerAuthSnapshot(
                    uid = "",
                    email = OwnerAdminPolicy.BOOTSTRAP_OWNER_EMAIL,
                    emailVerified = true,
                    isAnonymous = false,
                    hasOwnerCustomClaim = true,
                    registryEntry = null
                )
            )
        )

        // Guest/Anonymous accounts can never become administrators
        assertFalse(
            OwnerAdminPolicy.isVerifiedOwner(
                OwnerAdminPolicy.OwnerAuthSnapshot(
                    uid = "guest_1",
                    email = OwnerAdminPolicy.BOOTSTRAP_OWNER_EMAIL,
                    emailVerified = true,
                    isAnonymous = true,
                    hasOwnerCustomClaim = true,
                    registryEntry = AdminRegistryEntry(userId = "guest_1", role = "OWNER")
                )
            )
        )

        // Unverified bootstrap email without claim/registry is rejected
        assertFalse(
            OwnerAdminPolicy.isVerifiedOwner(
                OwnerAdminPolicy.OwnerAuthSnapshot(
                    uid = "owner_unverified",
                    email = OwnerAdminPolicy.BOOTSTRAP_OWNER_EMAIL,
                    emailVerified = false,
                    isAnonymous = false,
                    hasOwnerCustomClaim = false,
                    registryEntry = null
                )
            )
        )

        // Ordinary player is rejected
        assertFalse(
            OwnerAdminPolicy.isVerifiedOwner(
                OwnerAdminPolicy.OwnerAuthSnapshot(
                    uid = "player_1",
                    email = "player@example.com",
                    emailVerified = true,
                    isAnonymous = false,
                    hasOwnerCustomClaim = false,
                    registryEntry = null
                )
            )
        )
    }

    @Test
    fun isVerifiedOwner_acceptsVerifiedBootstrapEmailClaimOrRegistryEntry() {
        assertTrue(
            OwnerAdminPolicy.isVerifiedOwner(
                OwnerAdminPolicy.OwnerAuthSnapshot(
                    uid = "owner_1",
                    email = "  Pro3DFree2477@Gmail.com ",
                    emailVerified = true,
                    isAnonymous = false,
                    hasOwnerCustomClaim = false,
                    registryEntry = null
                )
            )
        )

        assertTrue(
            OwnerAdminPolicy.isVerifiedOwner(
                OwnerAdminPolicy.OwnerAuthSnapshot(
                    uid = "owner_2",
                    email = "admin@123ludo.pk",
                    emailVerified = true,
                    isAnonymous = false,
                    hasOwnerCustomClaim = true,
                    registryEntry = null
                )
            )
        )

        assertTrue(
            OwnerAdminPolicy.isVerifiedOwner(
                OwnerAdminPolicy.OwnerAuthSnapshot(
                    uid = "owner_3",
                    email = "admin@123ludo.pk",
                    emailVerified = true,
                    isAnonymous = false,
                    hasOwnerCustomClaim = false,
                    registryEntry = AdminRegistryEntry(
                        userId = "owner_3",
                        email = "admin@123ludo.pk",
                        role = "OWNER"
                    )
                )
            )
        )
    }

    @Test
    fun resolveDiceRoll_strictlyIsolatesOverridesToPrivateTestMatchesForVerifiedOwnerOnly() {
        // Competitive/public matches NEVER allow dice override, even for a verified Owner
        val publicRoomRoll = OwnerAdminPolicy.resolveDiceRoll(
            isTestMatch = false,
            testDiceEnabled = true,
            forcedDiceValue = 6,
            isVerifiedOwner = true,
            randomNextInt = { 3 }
        )
        assertEquals(3 to false, publicRoomRoll)

        // Non-owner in any room always gets random
        val nonOwnerTestRoll = OwnerAdminPolicy.resolveDiceRoll(
            isTestMatch = true,
            testDiceEnabled = true,
            forcedDiceValue = 6,
            isVerifiedOwner = false,
            randomNextInt = { 2 }
        )
        assertEquals(2 to false, nonOwnerTestRoll)

        // Owner with toggle disabled gets random
        val disabledTestRoll = OwnerAdminPolicy.resolveDiceRoll(
            isTestMatch = true,
            testDiceEnabled = false,
            forcedDiceValue = 6,
            isVerifiedOwner = true,
            randomNextInt = { 4 }
        )
        assertEquals(4 to false, disabledTestRoll)

        // Invalid forced value falls back to random
        val invalidForcedRoll = OwnerAdminPolicy.resolveDiceRoll(
            isTestMatch = true,
            testDiceEnabled = true,
            forcedDiceValue = 0,
            isVerifiedOwner = true,
            randomNextInt = { 5 }
        )
        assertEquals(5 to false, invalidForcedRoll)

        // Private dev test match + enabled + verified Owner + valid 1..6 succeeds
        val validControlledRoll = OwnerAdminPolicy.resolveDiceRoll(
            isTestMatch = true,
            testDiceEnabled = true,
            forcedDiceValue = 6,
            isVerifiedOwner = true,
            randomNextInt = { 1 }
        )
        assertEquals(6 to true, validControlledRoll)
    }

    @Test
    fun validatePromotionalGrant_enforcesBoundsAndAuditReason() {
        assertTrue(OwnerAdminPolicy.validatePromotionalGrant(0, "Bonus").isFailure)
        assertTrue(OwnerAdminPolicy.validatePromotionalGrant(1_000_001, "Bonus").isFailure)
        assertTrue(OwnerAdminPolicy.validatePromotionalGrant(5000, "ok").isFailure)
        assertTrue(OwnerAdminPolicy.validatePromotionalGrant(5000, "Eid Cup Reward").isSuccess)
    }

    @Test
    fun computeDashboardStats_aggregatesAccountsCoinsMatchesAndReports() {
        val nowMs = 1_750_000_000_000L
        val recentTs = Timestamp(Date(nowMs - 3_600_000L))
        val oldTs = Timestamp(Date(nowMs - 5L * 86_400_000L))

        val users = listOf(
            UserProfile(userId = "u1", accountType = "GUEST", coins = 5000, matchesPlayed = 4, wins = 1, createdAt = recentTs),
            UserProfile(userId = "u2", accountType = "GOOGLE", coins = 25000, matchesPlayed = 10, wins = 6, createdAt = oldTs),
            UserProfile(userId = "u3", accountType = "EMAIL", coins = 12000, matchesPlayed = 5, wins = 2, createdAt = recentTs)
        )
        val leaderboard = listOf(
            LeaderboardEntry(userId = "u1", status = "ONLINE"),
            LeaderboardEntry(userId = "u2", status = "IN_GAME"),
            LeaderboardEntry(userId = "u3", status = "OFFLINE")
        )
        val rooms = listOf(
            MatchRoom(id = "r1", status = "PLAYING"),
            MatchRoom(id = "r2", status = "WAITING")
        )
        val reports = listOf(
            PlayerReportEntry(id = "rep1", status = "OPEN"),
            PlayerReportEntry(id = "rep2", status = "REVIEWED"),
            PlayerReportEntry(id = "rep3", status = "RESOLVED")
        )
        val stats = OwnerAdminPolicy.computeDashboardStats(
            users = users,
            leaderboard = leaderboard,
            rooms = rooms,
            reports = reports,
            rewardConfig = RewardConfigEntry(serverStatus = "ONLINE"),
            nowMillis = nowMs
        )

        assertEquals(3, stats.totalPlayers)
        assertEquals(2, stats.onlinePlayers)
        assertEquals(1, stats.activeGames)
        assertEquals(1, stats.guestAccounts)
        assertEquals(1, stats.googleAccounts)
        assertEquals(1, stats.emailAccounts)
        assertEquals(42000L, stats.totalCoinsInCirculation)
        assertEquals(2, stats.newRegistrations24h)
        assertEquals(19, stats.totalMatchesPlayed)
        assertEquals(9, stats.totalWins)
        assertEquals(2, stats.openReports)
        assertEquals("ONLINE", stats.serverStatus)
    }

    @Test
    fun isSessionExpired_enforcesFifteenMinuteWindow() {
        val start = 1_750_000_000_000L
        assertTrue(OwnerAdminPolicy.isSessionExpired(0L, start))
        assertFalse(OwnerAdminPolicy.isSessionExpired(start, start + 5 * 60_000L))
        assertTrue(OwnerAdminPolicy.isSessionExpired(start, start + OwnerAdminPolicy.OWNER_SESSION_TTL_MS))
    }

    @Test
    fun computeAnalyticsSnapshot_calculatesDauWauTrendsCompletionAndTournaments() {
        val nowMs = 1_750_000_000_000L
        val todayTs = Timestamp(Date(nowMs - 2 * 3_600_000L))
        val threeDaysAgoTs = Timestamp(Date(nowMs - 3L * 86_400_000L))
        val users = listOf(
            UserProfile(userId = "u1", accountType = "GUEST", matchesPlayed = 4, wins = 2, createdAt = todayTs, updatedAt = todayTs),
            UserProfile(userId = "u2", accountType = "GOOGLE", matchesPlayed = 6, wins = 3, createdAt = threeDaysAgoTs, updatedAt = threeDaysAgoTs)
        )
        val leaderboard = listOf(LeaderboardEntry(userId = "u1", status = "ONLINE"))
        val rooms = listOf(
            MatchRoom(id = "r1", status = "FINISHED"),
            MatchRoom(id = "r2", status = "PLAYING")
        )
        val transactions = listOf(
            WalletTransaction(id = "t1", currency = "COINS", amount = 2500, createdAt = todayTs),
            WalletTransaction(id = "t2", currency = "COINS", amount = -500, createdAt = threeDaysAgoTs)
        )
        val events = listOf(
            ManagedGameEvent(id = "e1", eventType = "TOURNAMENT", active = true),
            ManagedGameEvent(id = "e2", eventType = "EVENT", active = true)
        )

        val snap = OwnerAdminPolicy.computeAnalyticsSnapshot(
            users = users,
            leaderboard = leaderboard,
            rooms = rooms,
            transactions = transactions,
            events = events,
            nowMillis = nowMs
        )

        assertEquals(1, snap.dailyActiveUsers)
        assertEquals(2, snap.weeklyActiveUsers)
        assertEquals(2, snap.monthlyRegistrations)
        assertEquals(50, snap.matchCompletionRatePct)
        assertEquals(1, snap.ongoingTournamentsCount)
        assertEquals(1, snap.guestCount)
        assertEquals(1, snap.registeredCount)
        assertEquals(2500L, snap.coinEconomyBuckets[6])
        assertEquals(500L, snap.coinEconomyBuckets[3])
    }

    @Test
    fun detectSuspiciousTransactions_and_duplicateAccounts_flagAnomaliesAccurately() {
        val txs = listOf(
            WalletTransaction(id = "normal", currency = "COINS", amount = 500, category = "MATCH_WIN"),
            WalletTransaction(id = "huge_coins", currency = "COINS", amount = 75_000, category = "MATCH_WIN"),
            WalletTransaction(id = "huge_gems", currency = "DIAMONDS", amount = 1_500, category = "ADMIN_REWARD"),
            WalletTransaction(id = "inflated_starter", currency = "COINS", amount = 25_000, category = "STARTER_BONUS")
        )
        val flagged = OwnerAdminPolicy.detectSuspiciousTransactions(txs)
        assertEquals(listOf("huge_coins", "huge_gems", "inflated_starter"), flagged.map { it.id })

        val users = listOf(
            UserProfile(userId = "u1", displayName = "Bilal Pro", linkedEmail = "shared@example.com"),
            UserProfile(userId = "u2", displayName = "Bilal Alt", linkedEmail = "Shared@example.com"),
            UserProfile(userId = "u3", displayName = "KingLudo", linkedEmail = "a@example.com"),
            UserProfile(userId = "u4", displayName = "kingludo", linkedEmail = "b@example.com")
        )
        val clusters = OwnerAdminPolicy.detectDuplicateAccounts(users)
        assertEquals(2, clusters.size)
        assertTrue(clusters.any { it.reason.contains("shared@example.com") })
        assertTrue(clusters.any { it.reason.contains("kingludo") })
    }
}
