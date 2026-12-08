package com.example

import com.example.data.OwnerAdminPolicy
import com.example.data.RoomSecurityPolicy
import com.example.model.MatchRoom
import com.example.model.RewardConfigEntry
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class RoomSecurityPolicyTest {

    @Test
    fun passwordHashing_usesPerRoomSaltAndVerifiesCorrectly() {
        val saltA = RoomSecurityPolicy.generateSaltHex()
        val saltB = RoomSecurityPolicy.generateSaltHex()
        assertEquals(32, saltA.length)
        assertNotEquals(saltA, saltB)

        val hashA = RoomSecurityPolicy.hashPassword("Ludo@786", saltA)
        val hashB = RoomSecurityPolicy.hashPassword("Ludo@786", saltB)
        assertEquals(64, hashA.length)
        assertNotEquals(hashA, hashB)

        assertTrue(RoomSecurityPolicy.verifyPassword("Ludo@786", saltA, hashA))
        assertFalse(RoomSecurityPolicy.verifyPassword("WrongPass", saltA, hashA))
        assertFalse(RoomSecurityPolicy.verifyPassword("", saltA, hashA))
        assertFalse(RoomSecurityPolicy.verifyPassword("Ludo@786", "", hashA))
        assertFalse(RoomSecurityPolicy.verifyPassword("Ludo@786", saltA, ""))
    }

    @Test
    fun extractRoomCodeFromDeepLink_handlesAllSupportedFormats() {
        assertEquals("PK4821", RoomSecurityPolicy.extractRoomCodeFromDeepLink("ludo123://room/PK4821"))
        assertEquals("PK4821", RoomSecurityPolicy.extractRoomCodeFromDeepLink("ludo123://room?code=pk4821"))
        assertEquals("PK9911", RoomSecurityPolicy.extractRoomCodeFromDeepLink("https://123ludo.pk/room?code=pk9911"))
        assertEquals("PK7777", RoomSecurityPolicy.extractRoomCodeFromDeepLink("  pk7777 "))
        assertNull(RoomSecurityPolicy.extractRoomCodeFromDeepLink(null))
        assertNull(RoomSecurityPolicy.extractRoomCodeFromDeepLink("   "))
        assertNull(RoomSecurityPolicy.extractRoomCodeFromDeepLink("https://123ludo.pk/room"))
    }

    @Test
    fun moderateChatMessage_masksBlockedWordsAndEnforcesNonBlankLength() {
        assertTrue(RoomSecurityPolicy.moderateChatMessage("   ").isFailure)

        val masked = RoomSecurityPolicy.moderateChatMessage("Nice roll, no shit talk please!").getOrThrow()
        assertFalse(masked.contains("shit", ignoreCase = true))
        assertTrue(masked.contains("****"))

        val oversized = "A".repeat(220)
        val trimmed = RoomSecurityPolicy.moderateChatMessage(oversized).getOrThrow()
        assertEquals(RoomSecurityPolicy.MAX_CHAT_LENGTH, trimmed.length)
    }

    @Test
    fun checkRoomCreationRateLimit_enforcesHostedCapAndSlidingWindow() {
        val now = 1_000_000_000L
        assertTrue(
            RoomSecurityPolicy.checkRoomCreationRateLimit(
                recentCreatedTimestampsMs = listOf(now - 5000L, now - 2000L),
                myActiveHostedCount = 1,
                nowMs = now
            ).isSuccess
        )

        // Too many simultaneous hosted active rooms
        assertTrue(
            RoomSecurityPolicy.checkRoomCreationRateLimit(
                recentCreatedTimestampsMs = emptyList(),
                myActiveHostedCount = RoomSecurityPolicy.MAX_ACTIVE_HOSTED_ROOMS,
                nowMs = now
            ).isFailure
        )

        // Too many recent creations inside window
        val burst = List(RoomSecurityPolicy.MAX_CREATIONS_IN_WINDOW) { now - 1000L * (it + 1) }
        assertTrue(
            RoomSecurityPolicy.checkRoomCreationRateLimit(
                recentCreatedTimestampsMs = burst,
                myActiveHostedCount = 0,
                nowMs = now
            ).isFailure
        )

        // Stale timestamps outside 10-minute window are ignored
        val expired = List(10) { now - RoomSecurityPolicy.RATE_LIMIT_WINDOW_MS - 10_000L }
        assertTrue(
            RoomSecurityPolicy.checkRoomCreationRateLimit(
                recentCreatedTimestampsMs = expired,
                myActiveHostedCount = 0,
                nowMs = now
            ).isSuccess
        )
    }

    @Test
    fun validateJoinEligibility_enforcesLockKickPasswordCapacityBalanceAndDuplicateRooms() {
        val salt = RoomSecurityPolicy.generateSaltHex()
        val hash = RoomSecurityPolicy.hashPassword("Secret99", salt)
        val baseRoom = MatchRoom(
            id = "room_1",
            roomCode = "PK1234",
            hostUid = "host_1",
            status = "WAITING",
            visibility = "PRIVATE",
            hasPassword = true,
            passwordSalt = salt,
            passwordHash = hash,
            locked = false,
            maxPlayers = 4,
            entryStake = 500,
            memberUids = listOf("host_1")
        )

        // Missing or incorrect password rejected
        assertTrue(RoomSecurityPolicy.validateJoinEligibility(baseRoom, "bob", 1000, null, null).isFailure)
        assertTrue(RoomSecurityPolicy.validateJoinEligibility(baseRoom, "bob", 1000, "Wrong", null).isFailure)

        // Correct password passes
        assertTrue(RoomSecurityPolicy.validateJoinEligibility(baseRoom, "bob", 1000, "Secret99", null).isSuccess)

        // Duplicate active session rejected
        assertTrue(RoomSecurityPolicy.validateJoinEligibility(baseRoom, "bob", 1000, "Secret99", "PK9999").isFailure)

        // Locked room rejected
        assertTrue(RoomSecurityPolicy.validateJoinEligibility(baseRoom.copy(locked = true), "bob", 1000, "Secret99", null).isFailure)

        // Kicked user rejected
        assertTrue(RoomSecurityPolicy.validateJoinEligibility(baseRoom.copy(kickedUids = listOf("bob")), "bob", 1000, "Secret99", null).isFailure)

        // Insufficient coins rejected
        assertTrue(RoomSecurityPolicy.validateJoinEligibility(baseRoom, "bob", 200, "Secret99", null).isFailure)

        // Full room rejected
        val fullRoom = baseRoom.copy(maxPlayers = 2, memberUids = listOf("host_1", "alice"))
        assertTrue(RoomSecurityPolicy.validateJoinEligibility(fullRoom, "bob", 1000, "Secret99", null).isFailure)

        // Existing non-forfeited member can re-enter WAITING or PLAYING room without re-entering password
        val playingRoom = baseRoom.copy(status = "PLAYING", memberUids = listOf("host_1", "bob"))
        assertTrue(RoomSecurityPolicy.validateJoinEligibility(playingRoom, "bob", 1000, null, null).isSuccess)

        // Closed room rejects everyone
        val closedRoom = playingRoom.copy(status = "CLOSED")
        assertTrue(RoomSecurityPolicy.validateJoinEligibility(closedRoom, "bob", 1000, null, null).isFailure)
    }

    @Test
    fun ownerDashboardStats_countsActivePublicPrivateRoomsAndPlayersInRooms() {
        val now = 2_000_000_000L
        val recentTs = Timestamp(Date(now - 60_000L))
        val oldTs = Timestamp(Date(now - 72L * 3600_000L))

        val rooms = listOf(
            MatchRoom(
                id = "r1",
                status = "WAITING",
                visibility = "PUBLIC",
                memberUids = listOf("u1", "u2"),
                createdAt = recentTs
            ),
            MatchRoom(
                id = "r2",
                status = "PLAYING",
                visibility = "PRIVATE",
                memberUids = listOf("u3", "u4", "u5"),
                createdAt = recentTs
            ),
            MatchRoom(
                id = "r3",
                status = "CLOSED",
                visibility = "PRIVATE",
                memberUids = listOf("u6"),
                createdAt = oldTs
            ),
            MatchRoom(
                id = "r4",
                status = "FINISHED",
                visibility = "PUBLIC",
                memberUids = listOf("u7", "u8"),
                createdAt = oldTs
            )
        )

        val stats = OwnerAdminPolicy.computeDashboardStats(
            users = emptyList(),
            leaderboard = emptyList(),
            rooms = rooms,
            reports = emptyList(),
            rewardConfig = RewardConfigEntry(),
            nowMillis = now
        )

        assertEquals(2, stats.totalActiveRooms)
        assertEquals(1, stats.publicRooms)
        assertEquals(1, stats.privateRooms)
        assertEquals(5, stats.totalPlayersInRooms)
        assertEquals(2, stats.roomsCreated24h)
        assertEquals(1, stats.activeGames)
    }
}
