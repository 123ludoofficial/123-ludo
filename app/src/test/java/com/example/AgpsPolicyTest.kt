package com.example

import com.example.data.AgpsPolicy
import com.example.data.OwnerAdminPolicy
import com.example.data.RoomSecurityPolicy
import com.example.model.RewardConfigEntry
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgpsPolicyTest {

    @Test
    fun extractVoiceRoomCode_parsesDirectCodesAndLinks() {
        assertEquals("VP4821", AgpsPolicy.extractVoiceRoomCode("VP4821"))
        assertEquals("VP4821", AgpsPolicy.extractVoiceRoomCode("vp4821"))
        assertEquals("VP9912", AgpsPolicy.extractVoiceRoomCode("ludo123://agps?code=vp9912"))
        assertEquals("VP9912", AgpsPolicy.extractVoiceRoomCode("https://123ludo.pk/agps?code=VP9912"))
        assertEquals("VP5501", AgpsPolicy.extractVoiceRoomCode("https://123ludo.pk/agps/vp5501"))
        assertNull(AgpsPolicy.extractVoiceRoomCode(null))
        assertNull(AgpsPolicy.extractVoiceRoomCode("   "))
        assertNull(AgpsPolicy.extractVoiceRoomCode("https://123ludo.pk/agps"))
    }

    @Test
    fun parseSeats_normalizesBoundsAndPopulatesSeatFields() {
        val room = VoiceRoom(
            id = "vr_1",
            seatCount = 8,
            seatUids = listOf("u1", ""),
            seatNames = listOf("Ali", ""),
            seatAvatars = listOf(3),
            seatLevels = listOf(12),
            seatCodes = listOf("PK-111111"),
            seatMutedSelf = listOf(true),
            seatMutedByOwner = listOf(false),
            seatLocked = listOf(false, true)
        )
        val seats = AgpsPolicy.parseSeats(room)
        assertEquals(8, seats.size)
        assertTrue(seats[0].isOccupied)
        assertEquals("Ali", seats[0].name)
        assertTrue(seats[0].isMuted)
        assertFalse(seats[1].isOccupied)
        assertTrue(seats[1].isLocked)
        assertFalse(seats[7].isLocked)
    }

    @Test
    fun applyTakeSeat_and_applyLeaveSeat_respectLocksKicksAndSwitch() {
        val alice = UserProfile(userId = "u_alice", displayName = "Alice", playerCode = "PK-222222", level = 7, avatarIndex = 2)
        val room = VoiceRoom(
            id = "vr_2",
            status = "LIVE",
            seatCount = 8,
            seatUids = MutableList(8) { "" }.apply { set(0, "u_host") },
            seatNames = MutableList(8) { "" }.apply { set(0, "Host") },
            seatLocked = MutableList(8) { i -> i == 3 },
            memberUids = listOf("u_host", "u_alice"),
            kickedUids = listOf("u_banned")
        )

        // Locked seat rejected
        assertTrue(AgpsPolicy.applyTakeSeat(room, 3, alice).isFailure)

        // Occupied seat rejected
        assertTrue(AgpsPolicy.applyTakeSeat(room, 0, alice).isFailure)

        // Kicked user rejected
        val banned = alice.copy(userId = "u_banned")
        assertTrue(AgpsPolicy.applyTakeSeat(room, 1, banned).isFailure)

        // Valid seat #1 succeeds
        val seated = AgpsPolicy.applyTakeSeat(room, 1, alice).getOrThrow()
        assertEquals("u_alice", seated.seatUids[1])
        assertEquals(2, seated.activeSpeakerCount)

        // Switching from seat #1 to seat #2 clears seat #1 cleanly
        val moved = AgpsPolicy.applyTakeSeat(seated, 2, alice).getOrThrow()
        assertEquals("", moved.seatUids[1])
        assertEquals("u_alice", moved.seatUids[2])
        assertEquals(2, moved.activeSpeakerCount)

        // Leaving seat moves user to listener state
        val left = AgpsPolicy.applyLeaveSeat(moved, "u_alice")
        assertEquals("", left.seatUids[2])
        assertEquals(1, left.activeSpeakerCount)
    }

    @Test
    fun validateRoomJoin_checksPasswordClosedAndKickedStates() {
        val salt = RoomSecurityPolicy.generateSaltHex()
        val hash = RoomSecurityPolicy.hashPassword("Chai@123", salt)
        val privateRoom = VoiceRoom(
            id = "vr_priv",
            roomCode = "VP7788",
            visibility = "PRIVATE",
            hasPassword = true,
            passwordSalt = salt,
            passwordHash = hash,
            status = "LIVE",
            memberUids = listOf("host"),
            kickedUids = listOf("bad_user")
        )

        assertTrue(AgpsPolicy.validateRoomJoin(privateRoom, "bob", null).isFailure)
        assertTrue(AgpsPolicy.validateRoomJoin(privateRoom, "bob", "wrong").isFailure)
        assertTrue(AgpsPolicy.validateRoomJoin(privateRoom, "bob", "Chai@123").isSuccess)
        assertTrue(AgpsPolicy.validateRoomJoin(privateRoom, "bad_user", "Chai@123").isFailure)
        assertTrue(AgpsPolicy.validateRoomJoin(privateRoom.copy(status = "CLOSED"), "bob", "Chai@123").isFailure)
    }

    @Test
    fun validateGiftSend_enforcesNonSelfAndBalances() {
        val coinGift = AgpsPolicy.GIFT_CATALOG.first { it.currency == "COINS" }
        val gemGift = AgpsPolicy.GIFT_CATALOG.first { it.currency == "DIAMONDS" }
        val poorUser = UserProfile(userId = "u1", coins = 10, diamonds = 0)
        val richUser = UserProfile(userId = "u1", coins = 5000, diamonds = 100)

        assertTrue(AgpsPolicy.validateGiftSend(richUser, "u1", coinGift).isFailure)
        assertTrue(AgpsPolicy.validateGiftSend(poorUser, "u2", coinGift).isFailure)
        assertTrue(AgpsPolicy.validateGiftSend(poorUser, "u2", gemGift).isFailure)
        assertTrue(AgpsPolicy.validateGiftSend(richUser, "u2", coinGift).isSuccess)
        assertTrue(AgpsPolicy.validateGiftSend(richUser, "u2", gemGift).isSuccess)
    }

    @Test
    fun ownerDashboardStats_countsLiveVoiceRoomsAndActiveSpeakers() {
        val voiceRooms = listOf(
            VoiceRoom(id = "v1", status = "LIVE", activeSpeakerCount = 3),
            VoiceRoom(id = "v2", status = "LIVE", activeSpeakerCount = 2),
            VoiceRoom(id = "v3", status = "CLOSED", activeSpeakerCount = 4)
        )
        val stats = OwnerAdminPolicy.computeDashboardStats(
            users = emptyList(),
            leaderboard = emptyList(),
            rooms = emptyList(),
            reports = emptyList(),
            rewardConfig = RewardConfigEntry(),
            voiceRooms = voiceRooms
        )
        assertEquals(2, stats.activeVoiceRooms)
        assertEquals(5, stats.totalVoiceSpeakers)
    }
}
