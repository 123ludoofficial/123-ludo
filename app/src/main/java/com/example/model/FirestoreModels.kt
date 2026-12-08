package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val playerCode: String = "PK-100000",
    val displayName: String = "Champion",
    val avatarIndex: Int = 0,
    val frameId: String = "royal_gold",
    val accountType: String = "GUEST",
    val linkedEmail: String = "",
    val suspended: Boolean = false,
    val suspensionReason: String = "",
    val level: Int = 1,
    val xp: Int = 0,
    val coins: Int = 5000,
    val diamonds: Int = 50,
    val matchesPlayed: Int = 0,
    val wins: Int = 0,
    val captures: Int = 0,
    val winStreak: Int = 0,
    val dailyStreakDay: Int = 0,
    val lastDailyClaimDayKey: String = "",
    val lastWheelSpinDayKey: String = "",
    val unlockedSkins: List<String> = listOf("ivory_gold", "royal_emerald", "royal_gold"),
    val equippedDiceSkin: String = "ivory_gold",
    val equippedBoardSkin: String = "royal_emerald",
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val autoMoveEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val isGuestAccount: Boolean
        get() = accountType.equals("GUEST", ignoreCase = true)

    @get:Exclude
    val accountTypeLabel: String
        get() = when (accountType.uppercase()) {
            "GOOGLE" -> "Verified • Google"
            "EMAIL" -> "Verified • Email"
            else -> "Guest"
        }
}

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val currency: String = "COINS",
    val amount: Int = 0,
    val category: String = "STARTER_BONUS",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchHistoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val modeLabel: String = "Ludo Match",
    val won: Boolean = false,
    val entryStake: Int = 0,
    val netCoins: Int = 0,
    val captures: Int = 0,
    val xpEarned: Int = 0,
    val offlineRecorded: Boolean = false,
    val playedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val friendUid: String = "",
    val friendPlayerCode: String = "",
    val friendName: String = "",
    val friendAvatarIndex: Int = 0,
    val friendLevel: Int = 1,
    val status: String = "ONLINE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "REWARD",
    val unread: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val playerCode: String = "",
    val displayName: String = "",
    val avatarIndex: Int = 0,
    val frameId: String = "royal_gold",
    val level: Int = 1,
    val wins: Int = 0,
    val coins: Int = 0,
    val status: String = "ONLINE",
    val publicEntry: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendRequestEntry(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val fromPlayerCode: String = "",
    val fromName: String = "",
    val fromAvatarIndex: Int = 0,
    val fromLevel: Int = 1,
    val toUid: String = "",
    val toPlayerCode: String = "",
    val toName: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchInviteEntry(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val fromAvatarIndex: Int = 0,
    val toUid: String = "",
    val roomId: String = "",
    val roomCode: String = "",
    val maxPlayers: Int = 4,
    val entryStake: Int = 500,
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchmakingQueueEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val playerCode: String = "",
    val displayName: String = "",
    val avatarIndex: Int = 0,
    val maxPlayers: Int = 4,
    val entryStake: Int = 500,
    val status: String = "SEARCHING",
    val matchedRoomId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val roomName: String = "Royal Room",
    val hostUid: String = "",
    val status: String = "WAITING",
    val visibility: String = "PUBLIC",
    val hasPassword: Boolean = false,
    val passwordSalt: String = "",
    val passwordHash: String = "",
    val ruleVariant: String = "CLASSIC",
    val locked: Boolean = false,
    val maxPlayers: Int = 4,
    val entryStake: Int = 500,
    val memberUids: List<String> = emptyList(),
    val playerNames: List<String> = emptyList(),
    val playerAvatars: List<Int> = emptyList(),
    val playerCodes: List<String> = emptyList(),
    val playerLevels: List<Int> = emptyList(),
    val readyUids: List<String> = emptyList(),
    val kickedUids: List<String> = emptyList(),
    val closeReason: String = "",
    val currentTurnIndex: Int = 0,
    val lastDiceValue: Int = 0,
    val consecutiveSixes: Int = 0,
    val winnerIndex: Int = -1,
    val boardTokensFlat: List<Int> = List(16) { -1 },
    val turnNonce: Int = 0,
    val turnDurationSec: Int = 15,
    val forfeitedUids: List<String> = emptyList(),
    val testMatch: Boolean = false,
    val testDiceEnabled: Boolean = false,
    val forcedDiceValue: Int = 0,
    val diceHistory: List<Int> = emptyList(),
    @ServerTimestamp val turnStartedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val isPrivateRoom: Boolean
        get() = visibility.equals("PRIVATE", ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class RoomChatMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderAvatarIndex: Int = 0,
    val senderPlayerCode: String = "",
    val text: String = "",
    val messageType: String = "TEXT",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminRegistryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val role: String = "OWNER",
    val customClaimVerified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DiceControlConfig(
    @DocumentId val id: String = "",
    val enabled: Boolean = false,
    val forcedValue: Int = 6,
    val targetRoomId: String = "",
    val testAnimationSkin: String = "ivory_gold",
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetId: String = "",
    val details: String = "",
    val severity: String = "INFO",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SecurityAlertEntry(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val route: String = "",
    val reason: String = "",
    val category: String = "UNAUTHORIZED_ACCESS",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlayerReportEntry(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val reporterName: String = "",
    val targetUid: String = "",
    val targetPlayerCode: String = "",
    val category: String = "CHEATING",
    val description: String = "",
    val status: String = "OPEN",
    val adminNote: String = "",
    val resolvedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ManagedGameEvent(
    @DocumentId val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val badge: String = "LIVE EVENT",
    val eventType: String = "EVENT",
    val entryStake: Int = 0,
    val rewardCoins: Int = 5000,
    val rewardDiamonds: Int = 30,
    val targetWins: Int = 3,
    val metricType: String = "WINS",
    val startDateLabel: String = "",
    val endDateLabel: String = "",
    val participantCount: Int = 0,
    val active: Boolean = true,
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RewardConfigEntry(
    @DocumentId val id: String = "rewards",
    val welcomeCoins: Int = 5000,
    val dailyBaseCoins: Int = 500,
    val dailyGrandChestCoins: Int = 15000,
    val wheelJackpotCoins: Int = 10000,
    val matchWinXp: Int = 250,
    val matchWinBonusCoins: Int = 250,
    val referralRewardCoins: Int = 1000,
    val supportedModes: List<String> = listOf("ONLINE_2P", "ONLINE_4P", "VS_BOT", "LOCAL_PASS"),
    val notificationsEnabled: Boolean = true,
    val maintenanceMode: Boolean = false,
    val serverStatus: String = "ONLINE",
    val agpsEnabled: Boolean = true,
    val agpsMaxSeats: Int = 8,
    val agpsGiftsEnabled: Boolean = true,
    val agpsGuestSpeakAllowed: Boolean = false,
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AnnouncementEntry(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val priority: String = "INFO",
    val active: Boolean = true,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class OwnerDashboardStats(
    val totalPlayers: Int = 0,
    val onlinePlayers: Int = 0,
    val activeGames: Int = 0,
    val totalActiveRooms: Int = 0,
    val publicRooms: Int = 0,
    val privateRooms: Int = 0,
    val totalPlayersInRooms: Int = 0,
    val roomsCreated24h: Int = 0,
    val completedMatches: Int = 0,
    val ongoingTournaments: Int = 0,
    val guestAccounts: Int = 0,
    val googleAccounts: Int = 0,
    val emailAccounts: Int = 0,
    val totalCoinsInCirculation: Long = 0L,
    val newRegistrations24h: Int = 0,
    val totalMatchesPlayed: Int = 0,
    val totalWins: Int = 0,
    val openReports: Int = 0,
    val activeVoiceRooms: Int = 0,
    val totalVoiceSpeakers: Int = 0,
    val serverStatus: String = "ONLINE"
)

enum class StoreCategory { COINS, DIAMONDS, SKINS }

data class StoreItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: StoreCategory,
    val costDiamonds: Int = 0,
    val costCoins: Int = 0,
    val rewardCoins: Int = 0,
    val rewardDiamonds: Int = 0,
    val skinId: String? = null,
    val skinType: String? = null // "DICE", "BOARD", "FRAME"
)

data class DailyRewardDay(
    val day: Int,
    val title: String,
    val coins: Int,
    val diamonds: Int,
    val isGrandChest: Boolean = false
)

data class WheelSlice(
    val label: String,
    val coins: Int = 0,
    val diamonds: Int = 0,
    val accentHex: Long
)

data class GameEvent(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val rewardCoins: Int,
    val rewardDiamonds: Int,
    val targetWins: Int,
    val metricType: String = "WINS",
    val eventType: String = "EVENT",
    val entryStake: Int = 0,
    val startDateLabel: String = "",
    val endDateLabel: String = "",
    val participantCount: Int = 0
)

@Keep
@IgnoreExtraProperties
data class VoiceRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val roomName: String = "123 Ludo Voice Lounge",
    val announcement: String = "",
    val welcomeMessage: String = "Welcome! Tap a mic seat to speak and send gifts.",
    val category: String = "POPULAR",
    val ownerUid: String = "",
    val ownerName: String = "",
    val ownerAvatarIndex: Int = 0,
    val ownerPlayerCode: String = "PK-100000",
    val ownerLevel: Int = 1,
    val visibility: String = "PUBLIC",
    val hasPassword: Boolean = false,
    val passwordSalt: String = "",
    val passwordHash: String = "",
    val status: String = "LIVE",
    val seatCount: Int = 8,
    val seatUids: List<String> = List(8) { "" },
    val seatNames: List<String> = List(8) { "" },
    val seatAvatars: List<Int> = List(8) { 0 },
    val seatLevels: List<Int> = List(8) { 1 },
    val seatCodes: List<String> = List(8) { "" },
    val seatMutedSelf: List<Boolean> = List(8) { false },
    val seatMutedByOwner: List<Boolean> = List(8) { false },
    val seatLocked: List<Boolean> = List(8) { false },
    val memberUids: List<String> = emptyList(),
    val kickedUids: List<String> = emptyList(),
    val activeSpeakerCount: Int = 0,
    val totalGiftsValue: Int = 0,
    val closeReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val isPrivateRoom: Boolean
        get() = visibility.equals("PRIVATE", ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class VoiceRoomMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderAvatarIndex: Int = 0,
    val senderPlayerCode: String = "",
    val text: String = "",
    val messageType: String = "TEXT",
    val giftId: String = "",
    val giftAmount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceRoomGiftRecord(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderPlayerCode: String = "",
    val recipientUid: String = "",
    val recipientName: String = "",
    val giftId: String = "",
    val giftName: String = "",
    val currency: String = "COINS",
    val costAmount: Int = 0,
    val receiverReward: Int = 0,
    val claimed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class AgpsGiftItem(
    val id: String,
    val name: String,
    val subtitle: String,
    val emoji: String,
    val currency: String, // "COINS" or "DIAMONDS"
    val cost: Int,
    val receiverReward: Int,
    val accentHex: Long
)

