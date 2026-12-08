package com.example.data

import com.example.model.MatchRoom
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

/**
 * Pure Kotlin room security, password hashing, deep-link parsing,
 * rate-limiting, join validation, and chat moderation policy.
 * Never logs or exposes plaintext passwords or password hashes.
 */
object RoomSecurityPolicy {

    const val MAX_ACTIVE_HOSTED_ROOMS = 3
    const val MAX_CREATIONS_IN_WINDOW = 5
    const val RATE_LIMIT_WINDOW_MS = 10L * 60L * 1000L
    const val MAX_CHAT_LENGTH = 160
    const val MIN_PASSWORD_LENGTH = 4
    const val MAX_PASSWORD_LENGTH = 24

    private val secureRandom = SecureRandom()
    private val blockedWords = listOf(
        "fuck", "shit", "bitch", "asshole", "bastard", "dick", "cunt",
        "harami", "kamina", "kutte", "chutiya", "madarchod", "behenchod", "gandu"
    )

    fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPassword(password: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$salt:$password".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifyPassword(input: String, salt: String, expectedHash: String): Boolean {
        if (expectedHash.isBlank() || salt.isBlank() || input.isBlank()) return false
        val actualBytes = hashPassword(input, salt).toByteArray(Charsets.UTF_8)
        val expectedBytes = expectedHash.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(actualBytes, expectedBytes)
    }

    fun sanitizeRoomName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("\\s+"), " ").take(40)
        return cleaned.ifBlank { "Royal Room" }
    }

    fun buildRoomInviteLink(roomCode: String): String {
        val clean = roomCode.trim().uppercase(Locale.US)
        return "https://123ludo.pk/room?code=$clean"
    }

    fun extractRoomCodeFromDeepLink(rawUri: String?): String? {
        if (rawUri.isNullOrBlank()) return null
        val trimmed = rawUri.trim()
        // Support direct code entry or URI forms:
        // ludo123://room/PK4821, ludo123://room?code=PK4821, https://123ludo.pk/room?code=PK4821
        val plainMatch = Regex("^[A-Z0-9]{4,12}$").matches(trimmed.uppercase(Locale.US))
        if (plainMatch) return trimmed.uppercase(Locale.US)

        return runCatching {
            val uri = URI(trimmed)
            val query = uri.rawQuery.orEmpty()
            val queryCode = query.split("&")
                .mapNotNull { part ->
                    val kv = part.split("=", limit = 2)
                    if (kv.size == 2 && kv[0].equals("code", ignoreCase = true)) kv[1] else null
                }
                .firstOrNull()
            val segmentCode = uri.path
                ?.trim('/')
                ?.split('/')
                ?.lastOrNull { it.isNotBlank() && !it.equals("room", ignoreCase = true) }

            val candidate = (queryCode ?: segmentCode).orEmpty().trim().uppercase(Locale.US)
            if (candidate.matches(Regex("^[A-Z0-9]{4,12}$"))) candidate else null
        }.getOrNull()
    }

    fun moderateChatMessage(rawText: String): Result<String> {
        val collapsed = rawText.trim().replace(Regex("\\s+"), " ").take(MAX_CHAT_LENGTH)
        if (collapsed.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a message first."))
        }
        var filtered = collapsed
        blockedWords.forEach { word ->
            val regex = Regex("\\b${Regex.escape(word)}\\b", RegexOption.IGNORE_CASE)
            filtered = filtered.replace(regex) { match -> "*".repeat(match.value.length) }
        }
        return Result.success(filtered)
    }

    fun checkRoomCreationRateLimit(
        recentCreatedTimestampsMs: List<Long>,
        myActiveHostedCount: Int,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Unit> {
        if (myActiveHostedCount >= MAX_ACTIVE_HOSTED_ROOMS) {
            return Result.failure(
                IllegalStateException("Close an active room first (max $MAX_ACTIVE_HOSTED_ROOMS hosted rooms).")
            )
        }
        val windowStart = nowMs - RATE_LIMIT_WINDOW_MS
        val creationsInWindow = recentCreatedTimestampsMs.count { it in windowStart..nowMs }
        if (creationsInWindow >= MAX_CREATIONS_IN_WINDOW) {
            return Result.failure(
                IllegalStateException("Rate limit reached. Wait a moment before creating another room.")
            )
        }
        return Result.success(Unit)
    }

    fun validateJoinEligibility(
        room: MatchRoom,
        uid: String,
        userCoins: Int,
        passwordInput: String?,
        myOtherActiveRoomCode: String?
    ): Result<Unit> {
        if (uid in room.memberUids) {
            if (room.status == "FINISHED" || room.status == "CLOSED") {
                return Result.failure(IllegalStateException("Room ${room.roomCode} has already ended."))
            }
            if (uid in room.forfeitedUids) {
                return Result.failure(IllegalStateException("You forfeited this match and cannot rejoin."))
            }
            return Result.success(Unit)
        }

        if (!myOtherActiveRoomCode.isNullOrBlank()) {
            return Result.failure(
                IllegalStateException("Leave your active room ($myOtherActiveRoomCode) before joining another.")
            )
        }
        if (room.status != "WAITING") {
            return Result.failure(
                IllegalStateException(
                    if (room.status == "CLOSED") "Room ${room.roomCode} was closed."
                    else "Match has already started."
                )
            )
        }
        if (uid in room.kickedUids) {
            return Result.failure(IllegalStateException("You were removed from this room by the Host."))
        }
        if (room.locked) {
            return Result.failure(IllegalStateException("Room ${room.roomCode} is locked by the Host."))
        }
        if (room.memberUids.size >= room.maxPlayers) {
            return Result.failure(IllegalStateException("Room ${room.roomCode} is full (${room.maxPlayers}/${room.maxPlayers})."))
        }
        if (userCoins < room.entryStake) {
            return Result.failure(IllegalStateException("Need ${room.entryStake} Coins to join this room."))
        }
        if (room.hasPassword) {
            val pwd = passwordInput?.trim().orEmpty()
            if (pwd.isEmpty()) {
                return Result.failure(IllegalArgumentException("Password required for private room ${room.roomCode}."))
            }
            if (!verifyPassword(pwd, room.passwordSalt, room.passwordHash)) {
                return Result.failure(IllegalArgumentException("Incorrect room password."))
            }
        }
        return Result.success(Unit)
    }
}
