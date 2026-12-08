package com.example.data

import com.example.model.AgpsGiftItem
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import java.net.URI
import java.util.Locale

/**
 * Pure Kotlin AGPS Voice Chat Room policy:
 * - Room & seat sanitization and array invariants
 * - Password hashing/verification (never exposes plaintext)
 * - Owner-only seat lock/mute/kick/transfer validation
 * - Gift catalog & atomic balance/reward calculations
 */
object AgpsPolicy {

    const val DEFAULT_SEAT_COUNT = 8
    const val MIN_SEAT_COUNT = 4
    const val MAX_SEAT_COUNT = 10
    const val MAX_MEMBERS = 50
    const val MAX_MESSAGE_LENGTH = 240
    const val MAX_ANNOUNCEMENT_LENGTH = 220

    val ALLOWED_CATEGORIES = listOf("POPULAR", "RECOMMENDED", "FRIENDS", "CHILL", "LUDO_PARTY")

    val QUICK_EMOJIS = listOf("👑", "🎙️", "🎲", "🔥", "❤️", "😂", "👏", "🌹", "⚡", "🇵🇰", "💎", "🏆")

    val QUICK_GREETINGS = listOf(
        "السلام علیکم! خوش آمدید 🇵🇰",
        "آؤ دوستو مل کر لڈو کھیلیں 🎲",
        "بہت شاندار آواز ہے! 👏",
        "Welcome everyone to the voice lounge! 🎙️",
        "Let's form a 4P squad!"
    )

    val GIFT_CATALOG = listOf(
        AgpsGiftItem(
            id = "rose",
            name = "Royal Rose",
            subtitle = "Sweet greeting",
            emoji = "🌹",
            currency = "COINS",
            cost = 100,
            receiverReward = 80,
            accentHex = 0xFFEF4444
        ),
        AgpsGiftItem(
            id = "chai",
            name = "Lahori Chai",
            subtitle = "Warm mehfil vibes",
            emoji = "☕",
            currency = "COINS",
            cost = 250,
            receiverReward = 200,
            accentHex = 0xFFF59E0B
        ),
        AgpsGiftItem(
            id = "cricket_six",
            name = "Champion Six",
            subtitle = "Stadium roar",
            emoji = "🏏",
            currency = "COINS",
            cost = 500,
            receiverReward = 400,
            accentHex = 0xFF10B981
        ),
        AgpsGiftItem(
            id = "golden_dice",
            name = "Golden Dice",
            subtitle = "Instant luck aura",
            emoji = "🎲",
            currency = "COINS",
            cost = 1000,
            receiverReward = 800,
            accentHex = 0xFFFFD700
        ),
        AgpsGiftItem(
            id = "badshah_crown",
            name = "Badshah Crown",
            subtitle = "VIP Royal honor",
            emoji = "👑",
            currency = "DIAMONDS",
            cost = 10,
            receiverReward = 8,
            accentHex = 0xFF38BDF8
        ),
        AgpsGiftItem(
            id = "shaheen_flight",
            name = "Shaheen Flight",
            subtitle = "Soaring legend",
            emoji = "🦅",
            currency = "DIAMONDS",
            cost = 25,
            receiverReward = 20,
            accentHex = 0xFF8B5CF6
        ),
        AgpsGiftItem(
            id = "minar_palace",
            name = "Minar-e-Pakistan",
            subtitle = "Grand celebration",
            emoji = "🕌",
            currency = "DIAMONDS",
            cost = 50,
            receiverReward = 40,
            accentHex = 0xFFF472B6
        )
    )

    data class SeatUiInfo(
        val index: Int,
        val uid: String,
        val name: String,
        val avatarIndex: Int,
        val level: Int,
        val playerCode: String,
        val isMutedSelf: Boolean,
        val isMutedByOwner: Boolean,
        val isLocked: Boolean
    ) {
        val isOccupied: Boolean get() = uid.isNotBlank()
        val isMuted: Boolean get() = isMutedSelf || isMutedByOwner
    }

    fun extractVoiceRoomCode(rawInput: String?): String? {
        if (rawInput.isNullOrBlank()) return null
        val trimmed = rawInput.trim()
        val upper = trimmed.uppercase(Locale.US)
        if (Regex("^[A-Z0-9]{4,12}$").matches(upper)) return upper
        return runCatching {
            val uri = URI(trimmed)
            val query = uri.rawQuery.orEmpty()
            val queryCode = query.split("&")
                .mapNotNull { part ->
                    val kv = part.split("=", limit = 2)
                    if (kv.size == 2 && kv[0].equals("code", ignoreCase = true)) kv[1] else null
                }
                .firstOrNull()
            val seg = uri.path?.trim('/')?.split('/')
                ?.lastOrNull { it.isNotBlank() && !it.equals("agps", ignoreCase = true) }
            val candidate = (queryCode ?: seg).orEmpty().trim().uppercase(Locale.US)
            if (candidate.matches(Regex("^[A-Z0-9]{4,12}$"))) candidate else null
        }.getOrNull()
    }

    fun buildVoiceShareLink(roomCode: String): String {
        val clean = roomCode.trim().uppercase(Locale.US)
        return "https://123ludo.pk/agps?code=$clean"
    }

    fun sanitizeRoomName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("\\s+"), " ").take(40)
        return cleaned.ifBlank { "123 Ludo Voice Lounge" }
    }

    fun sanitizeAnnouncement(raw: String): String {
        return raw.trim().replace(Regex("\\s+"), " ").take(MAX_ANNOUNCEMENT_LENGTH)
    }

    fun sanitizeWelcomeMessage(raw: String): String {
        return raw.trim().replace(Regex("\\s+"), " ").take(MAX_ANNOUNCEMENT_LENGTH)
            .ifBlank { "Welcome! Grab an open mic seat and enjoy 123 Ludo." }
    }

    fun sanitizeCategory(raw: String): String {
        val up = raw.trim().uppercase(Locale.US)
        return if (up in ALLOWED_CATEGORIES) up else "POPULAR"
    }

    fun sanitizeVoiceMessage(raw: String): Result<String> {
        val clean = raw.trim().replace(Regex("\\s+"), " ").take(MAX_MESSAGE_LENGTH)
        if (clean.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a message first."))
        }
        return Result.success(clean)
    }

    fun parseSeats(room: VoiceRoom): List<SeatUiInfo> {
        val count = room.seatCount.coerceIn(MIN_SEAT_COUNT, MAX_SEAT_COUNT)
        return List(count) { i ->
            SeatUiInfo(
                index = i,
                uid = room.seatUids.getOrElse(i) { "" },
                name = room.seatNames.getOrElse(i) { "" },
                avatarIndex = room.seatAvatars.getOrElse(i) { 0 }.coerceIn(0, 7),
                level = room.seatLevels.getOrElse(i) { 1 }.coerceAtLeast(1),
                playerCode = room.seatCodes.getOrElse(i) { "" },
                isMutedSelf = room.seatMutedSelf.getOrElse(i) { false },
                isMutedByOwner = room.seatMutedByOwner.getOrElse(i) { false },
                isLocked = room.seatLocked.getOrElse(i) { false }
            )
        }
    }

    fun validateRoomJoin(room: VoiceRoom, uid: String, passwordInput: String?): Result<Unit> {
        if (room.status == "CLOSED") {
            return Result.failure(IllegalStateException("This voice room has been closed."))
        }
        if (uid in room.kickedUids) {
            return Result.failure(IllegalStateException("You were removed from this voice room by the Room Owner."))
        }
        if (uid in room.memberUids) {
            return Result.success(Unit)
        }
        if (room.memberUids.size >= MAX_MEMBERS) {
            return Result.failure(IllegalStateException("Voice room is currently at max listener capacity ($MAX_MEMBERS)."))
        }
        if (room.hasPassword) {
            val pwd = passwordInput?.trim().orEmpty()
            if (pwd.isEmpty()) {
                return Result.failure(IllegalArgumentException("Password required to join private room ${room.roomCode}."))
            }
            if (!RoomSecurityPolicy.verifyPassword(pwd, room.passwordSalt, room.passwordHash)) {
                return Result.failure(IllegalArgumentException("Incorrect voice room password."))
            }
        }
        return Result.success(Unit)
    }

    fun countActiveSpeakers(seatUids: List<String>, mutedSelf: List<Boolean>, mutedByOwner: List<Boolean>): Int {
        var active = 0
        for (i in seatUids.indices) {
            if (seatUids[i].isNotBlank() && !mutedSelf.getOrElse(i) { false } && !mutedByOwner.getOrElse(i) { false }) {
                active += 1
            }
        }
        return active
    }

    fun applyTakeSeat(
        room: VoiceRoom,
        seatIndex: Int,
        profile: UserProfile
    ): Result<VoiceRoom> {
        if (room.status != "LIVE") {
            return Result.failure(IllegalStateException("Room is closed."))
        }
        val uid = profile.userId
        if (uid in room.kickedUids) {
            return Result.failure(IllegalStateException("You cannot take a seat after being kicked."))
        }
        val count = room.seatCount.coerceIn(MIN_SEAT_COUNT, MAX_SEAT_COUNT)
        if (seatIndex !in 0 until count) {
            return Result.failure(IllegalArgumentException("Invalid mic seat number."))
        }
        val uids = MutableList(count) { i -> room.seatUids.getOrElse(i) { "" } }
        val names = MutableList(count) { i -> room.seatNames.getOrElse(i) { "" } }
        val avatars = MutableList(count) { i -> room.seatAvatars.getOrElse(i) { 0 } }
        val levels = MutableList(count) { i -> room.seatLevels.getOrElse(i) { 1 } }
        val codes = MutableList(count) { i -> room.seatCodes.getOrElse(i) { "" } }
        val mutedSelf = MutableList(count) { i -> room.seatMutedSelf.getOrElse(i) { false } }
        val mutedOwner = MutableList(count) { i -> room.seatMutedByOwner.getOrElse(i) { false } }
        val locked = MutableList(count) { i -> room.seatLocked.getOrElse(i) { false } }

        if (locked[seatIndex]) {
            return Result.failure(IllegalStateException("Seat #${seatIndex + 1} is locked by the Room Owner."))
        }
        val currentOccupant = uids[seatIndex]
        if (currentOccupant.isNotBlank() && currentOccupant != uid) {
            return Result.failure(IllegalStateException("Seat #${seatIndex + 1} is already occupied."))
        }

        // Clear any previous seat held by this user
        val prevIdx = uids.indexOf(uid)
        val preservedOwnerMute = if (prevIdx >= 0) mutedOwner[prevIdx] else false
        if (prevIdx >= 0) {
            uids[prevIdx] = ""
            names[prevIdx] = ""
            avatars[prevIdx] = 0
            levels[prevIdx] = 1
            codes[prevIdx] = ""
            mutedSelf[prevIdx] = false
            mutedOwner[prevIdx] = false
        }

        uids[seatIndex] = uid
        names[seatIndex] = profile.displayName.take(30)
        avatars[seatIndex] = profile.avatarIndex.coerceIn(0, 7)
        levels[seatIndex] = profile.level.coerceIn(1, 999)
        codes[seatIndex] = profile.playerCode.take(16)
        mutedSelf[seatIndex] = false
        mutedOwner[seatIndex] = preservedOwnerMute

        val members = (room.memberUids + uid).distinct().take(MAX_MEMBERS)
        val activeSpeakers = countActiveSpeakers(uids, mutedSelf, mutedOwner)
        return Result.success(
            room.copy(
                memberUids = members,
                seatUids = uids,
                seatNames = names,
                seatAvatars = avatars,
                seatLevels = levels,
                seatCodes = codes,
                seatMutedSelf = mutedSelf,
                seatMutedByOwner = mutedOwner,
                activeSpeakerCount = activeSpeakers
            )
        )
    }

    fun applyLeaveSeat(room: VoiceRoom, uid: String): VoiceRoom {
        val count = room.seatCount.coerceIn(MIN_SEAT_COUNT, MAX_SEAT_COUNT)
        val uids = MutableList(count) { i -> room.seatUids.getOrElse(i) { "" } }
        val names = MutableList(count) { i -> room.seatNames.getOrElse(i) { "" } }
        val avatars = MutableList(count) { i -> room.seatAvatars.getOrElse(i) { 0 } }
        val levels = MutableList(count) { i -> room.seatLevels.getOrElse(i) { 1 } }
        val codes = MutableList(count) { i -> room.seatCodes.getOrElse(i) { "" } }
        val mutedSelf = MutableList(count) { i -> room.seatMutedSelf.getOrElse(i) { false } }
        val mutedOwner = MutableList(count) { i -> room.seatMutedByOwner.getOrElse(i) { false } }

        val idx = uids.indexOf(uid)
        if (idx >= 0) {
            uids[idx] = ""
            names[idx] = ""
            avatars[idx] = 0
            levels[idx] = 1
            codes[idx] = ""
            mutedSelf[idx] = false
            mutedOwner[idx] = false
        }
        val activeSpeakers = countActiveSpeakers(uids, mutedSelf, mutedOwner)
        return room.copy(
            seatUids = uids,
            seatNames = names,
            seatAvatars = avatars,
            seatLevels = levels,
            seatCodes = codes,
            seatMutedSelf = mutedSelf,
            seatMutedByOwner = mutedOwner,
            activeSpeakerCount = activeSpeakers
        )
    }

    fun validateGiftSend(sender: UserProfile, recipientUid: String, gift: AgpsGiftItem): Result<Unit> {
        if (recipientUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Select a valid recipient."))
        }
        if (recipientUid == sender.userId) {
            return Result.failure(IllegalArgumentException("Choose another participant or room host to receive your gift."))
        }
        if (gift.currency == "DIAMONDS") {
            if (sender.diamonds < gift.cost) {
                return Result.failure(IllegalStateException("Need ${gift.cost} Diamonds to send ${gift.name}."))
            }
        } else {
            if (sender.coins < gift.cost) {
                return Result.failure(IllegalStateException("Need ${gift.cost} Coins to send ${gift.name}."))
            }
        }
        return Result.success(Unit)
    }
}
