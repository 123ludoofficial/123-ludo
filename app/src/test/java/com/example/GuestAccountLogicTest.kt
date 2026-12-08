package com.example

import com.example.data.GuestAccountPolicy
import com.example.data.LocalProfileCacheStore
import com.example.model.UserProfile
import com.example.ui.auth.isAnonymousAuthUnavailableError
import com.example.ui.auth.mapAuthErrorMessage
import com.google.firebase.FirebaseNetworkException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class GuestAccountLogicTest {

    @Test
    fun `guest player ID uses 123G prefix and standard ID uses PK prefix`() {
        val guestCodeA = GuestAccountPolicy.generatePlayerCode("guest_uid_alpha_1", isGuest = true)
        val guestCodeB = GuestAccountPolicy.generatePlayerCode("guest_uid_beta_2", isGuest = true)
        val stdCode = GuestAccountPolicy.generatePlayerCode("google_uid_alpha_1", isGuest = false)

        assertTrue(guestCodeA.startsWith("123G-"))
        assertEquals(11, guestCodeA.length)
        assertNotEquals(guestCodeA, guestCodeB)
        assertTrue(GuestAccountPolicy.isValidPlayerCodeFormat(guestCodeA))

        assertTrue(stdCode.startsWith("PK-"))
        assertEquals(9, stdCode.length)
        assertTrue(GuestAccountPolicy.isValidPlayerCodeFormat(stdCode))

        val randomGuest = GuestAccountPolicy.generateRandomUniquePlayerCode(isGuest = true)
        assertTrue(GuestAccountPolicy.isValidPlayerCodeFormat(randomGuest))
        assertTrue(randomGuest.startsWith("123G-"))

        val nameA = GuestAccountPolicy.generateGuestDisplayName("guest_uid_alpha_1")
        assertTrue(nameA.startsWith("Guest "))
        assertTrue(nameA.length in 6..30)
    }

    @Test
    fun `resolveAccountType distinguishes guest, google, and email providers`() {
        assertEquals("GUEST", GuestAccountPolicy.resolveAccountType(isAnonymous = true, providerIds = emptyList()))
        assertEquals("GOOGLE", GuestAccountPolicy.resolveAccountType(isAnonymous = false, providerIds = listOf("firebase", "google.com")))
        assertEquals("EMAIL", GuestAccountPolicy.resolveAccountType(isAnonymous = false, providerIds = listOf("firebase", "password")))
    }

    @Test
    fun `upgrading guest account preserves player ID, coins, level, wins, and skins`() {
        val guestProfile = UserProfile(
            userId = "guest_uid_1",
            playerCode = "123G-542198",
            displayName = "Guest Shaheen 482",
            avatarIndex = 0,
            accountType = "GUEST",
            linkedEmail = "",
            level = 4,
            xp = 1650,
            coins = 12_400,
            diamonds = 95,
            wins = 7,
            unlockedSkins = listOf("ivory_gold", "royal_emerald", "royal_gold", "jade_dice")
        )
        assertTrue(guestProfile.isGuestAccount)
        assertEquals("Guest", guestProfile.accountTypeLabel)

        val upgraded = guestProfile.copy(
            accountType = "GOOGLE",
            linkedEmail = "shaheen@example.com"
        )
        assertFalse(upgraded.isGuestAccount)
        assertEquals("Verified • Google", upgraded.accountTypeLabel)
        assertEquals(guestProfile.playerCode, upgraded.playerCode)
        assertEquals(guestProfile.coins, upgraded.coins)
        assertEquals(guestProfile.diamonds, upgraded.diamonds)
        assertEquals(guestProfile.level, upgraded.level)
        assertEquals(guestProfile.wins, upgraded.wins)
        assertEquals(guestProfile.unlockedSkins, upgraded.unlockedSkins)
    }

    @Test
    fun `guest access policy does not lock any stake tiers`() {
        val guest = UserProfile(accountType = "GUEST")
        val google = UserProfile(accountType = "GOOGLE")

        assertFalse(GuestAccountPolicy.isVipTableRestrictedForGuest(guest, isOnlineMode = false, entryStake = 10_000))
        assertFalse(GuestAccountPolicy.isVipTableRestrictedForGuest(guest, isOnlineMode = true, entryStake = 500))
        assertFalse(GuestAccountPolicy.isVipTableRestrictedForGuest(guest, isOnlineMode = true, entryStake = 10_000))
        assertFalse(GuestAccountPolicy.isVipTableRestrictedForGuest(google, isOnlineMode = true, entryStake = 10_000))
    }

    @Test
    fun `anonymous auth unavailable errors trigger clean local guest fallback`() {
        assertTrue(
            isAnonymousAuthUnavailableError(
                IllegalStateException("This operation is restricted to administrators only. [ ADMIN_ONLY_OPERATION ]")
            )
        )
        assertTrue(
            isAnonymousAuthUnavailableError(
                RuntimeException("Firebase auth/admin-restricted-operation")
            )
        )
        assertFalse(isAnonymousAuthUnavailableError(IllegalArgumentException("Invalid display name")))

        val networkMsg = mapAuthErrorMessage(FirebaseNetworkException("No network"), "Authentication failed")
        assertTrue(networkMsg.contains("internet", ignoreCase = true))
    }

    @Test
    fun `local guest cache persists 5000 starter coins, 50 gems, offline matches, and migration`() {
        val context = RuntimeEnvironment.getApplication()
        val store = LocalProfileCacheStore(context)
        store.clearActiveLocalGuestSession()

        val created = store.createOrResumeLocalGuestSession()
        assertTrue(created.playerCode.startsWith("123G-"))
        assertEquals(5000, created.coins)
        assertEquals(50, created.diamonds)
        assertEquals(created.userId, store.getActiveLocalGuestUid())

        val afterMatch = store.recordOfflineMatch(
            uid = created.userId,
            won = true,
            entryStake = 500,
            potPayout = 2000,
            capturesMade = 2,
            modeLabel = "Vs Smart Bots",
            queueCloudSyncDelta = false
        )
        assertNotNull(afterMatch)
        assertEquals(6500, afterMatch!!.coins)
        assertEquals(1, afterMatch.wins)
        assertEquals(1, store.loadMatchHistory(created.userId).size)

        store.prepareLocalGuestMigrationIfActive()
        val migration = store.consumePendingLocalGuestMigration()
        assertNotNull(migration)
        assertEquals(6500, migration!!.profile.coins)
        assertEquals(1, migration.matchHistory.size)
        assertNull(store.getActiveLocalGuestUid())
    }
}
