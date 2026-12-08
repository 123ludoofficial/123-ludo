package com.example.data

import com.example.model.UserProfile
import java.security.MessageDigest
import java.security.SecureRandom

object GuestAccountPolicy {
    const val VIP_ONLINE_MIN_STAKE = 10_000
    const val GUEST_ID_PREFIX = "123G-"
    const val STANDARD_ID_PREFIX = "PK-"

    private val secureRandom = SecureRandom()

    private val guestTitles = listOf(
        "Shaheen",
        "Sultan",
        "Qalandar",
        "Ghazi",
        "Badshah",
        "Sikandar",
        "Sher",
        "Zafar",
        "Nawab",
        "Chakor"
    )

    fun generatePlayerCode(uid: String, isGuest: Boolean = true): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
        val unsigned = ((digest[0].toLong() and 0xFFL) shl 24) or
            ((digest[1].toLong() and 0xFFL) shl 16) or
            ((digest[2].toLong() and 0xFFL) shl 8) or
            (digest[3].toLong() and 0xFFL)
        val num = (unsigned % 900_000L) + 100_000L
        val prefix = if (isGuest) GUEST_ID_PREFIX else STANDARD_ID_PREFIX
        return "$prefix$num"
    }

    fun generateRandomUniquePlayerCode(isGuest: Boolean = true): String {
        val num = secureRandom.nextInt(900_000) + 100_000
        val prefix = if (isGuest) GUEST_ID_PREFIX else STANDARD_ID_PREFIX
        return "$prefix$num"
    }

    fun generateGuestDisplayName(uid: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
        val hash = ((digest[4].toInt() and 0x7F) shl 16) or
            ((digest[5].toInt() and 0xFF) shl 8) or
            (digest[6].toInt() and 0xFF)
        val title = guestTitles[hash % guestTitles.size]
        val suffix = (hash % 900) + 100
        return "Guest $title $suffix".take(30)
    }

    fun resolveAccountType(isAnonymous: Boolean, providerIds: List<String>): String {
        if (isAnonymous) return "GUEST"
        if ("google.com" in providerIds) return "GOOGLE"
        if ("password" in providerIds) return "EMAIL"
        return "GOOGLE"
    }

    /**
     * Authenticated Guest players are allowed full normal gameplay across all online
     * matchmaking stakes, public/private rooms, invites, chat, and tournaments.
     */
    fun isVipTableRestrictedForGuest(
        @Suppress("UNUSED_PARAMETER") profile: UserProfile,
        @Suppress("UNUSED_PARAMETER") isOnlineMode: Boolean,
        @Suppress("UNUSED_PARAMETER") entryStake: Int
    ): Boolean = false

    fun normalizePlayerCodeInput(raw: String): String =
        raw.trim().uppercase()

    fun isValidPlayerCodeFormat(code: String): Boolean {
        val clean = normalizePlayerCodeInput(code)
        return clean.length in 3..16 && (
            clean.startsWith(GUEST_ID_PREFIX) ||
                clean.startsWith(STANDARD_ID_PREFIX) ||
                clean.all { it.isLetterOrDigit() || it == '-' }
            )
    }
}
