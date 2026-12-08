package com.example.data

import android.content.Context
import com.example.model.MatchHistoryEntry
import com.example.model.StoreItem
import com.example.model.UserProfile
import com.example.model.WalletTransaction
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

data class PendingOfflineMatchDelta(
    val coinsDelta: Int = 0,
    val xpDelta: Int = 0,
    val matchesDelta: Int = 0,
    val winsDelta: Int = 0,
    val capturesDelta: Int = 0,
    val streakResetsToZero: Boolean = false,
    val streakWinsToAdd: Int = 0,
    val historyRecords: List<MatchHistoryEntry> = emptyList()
)

data class LocalGuestMigrationData(
    val sourceGuestUid: String,
    val profile: UserProfile,
    val matchHistory: List<MatchHistoryEntry>,
    val transactions: List<WalletTransaction>
)

class LocalProfileCacheStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureRandom = SecureRandom()

    fun getActiveLocalGuestUid(): String? =
        prefs.getString(KEY_ACTIVE_LOCAL_GUEST_UID, null)?.takeIf { it.isNotBlank() }

    fun createOrResumeLocalGuestSession(): UserProfile {
        val existingUid = getActiveLocalGuestUid()
        if (existingUid != null) {
            val existingProfile = loadProfile(existingUid)
            if (existingProfile != null) return existingProfile
        }
        val uid = existingUid ?: generateLocalGuestUid()
        val guestCode = GuestAccountPolicy.generatePlayerCode(uid, isGuest = true)
        val guestName = GuestAccountPolicy.generateGuestDisplayName(uid)
        val profile = UserProfile(
            id = uid,
            userId = uid,
            playerCode = guestCode,
            displayName = guestName,
            avatarIndex = 0,
            frameId = "royal_gold",
            accountType = "GUEST",
            linkedEmail = "",
            level = 1,
            xp = 0,
            coins = 5000,
            diamonds = 50,
            unlockedSkins = listOf("ivory_gold", "royal_emerald", "royal_gold"),
            equippedDiceSkin = "ivory_gold",
            equippedBoardSkin = "royal_emerald"
        )
        saveProfile(uid, profile)
        if (loadTransactions(uid).isEmpty()) {
            val now = Timestamp.now()
            saveTransactions(
                uid,
                listOf(
                    WalletTransaction(
                        id = "starter_coins_$uid",
                        userId = uid,
                        title = "Welcome Starter Bonus",
                        currency = "COINS",
                        amount = 5000,
                        category = "STARTER_BONUS",
                        createdAt = now
                    ),
                    WalletTransaction(
                        id = "starter_gems_$uid",
                        userId = uid,
                        title = "Welcome Royal Gems",
                        currency = "DIAMONDS",
                        amount = 50,
                        category = "STARTER_BONUS",
                        createdAt = now
                    )
                )
            )
        }
        prefs.edit().putString(KEY_ACTIVE_LOCAL_GUEST_UID, uid).apply()
        return profile
    }

    fun clearActiveLocalGuestSession() {
        prefs.edit().remove(KEY_ACTIVE_LOCAL_GUEST_UID).apply()
    }

    fun prepareLocalGuestMigrationIfActive() {
        val activeUid = getActiveLocalGuestUid() ?: return
        prefs.edit().putString(KEY_PENDING_MIGRATION_GUEST_UID, activeUid).apply()
    }

    fun consumePendingLocalGuestMigration(): LocalGuestMigrationData? {
        val sourceUid = prefs.getString(KEY_PENDING_MIGRATION_GUEST_UID, null)
            ?.takeIf { it.isNotBlank() }
            ?: getActiveLocalGuestUid()
            ?: return null
        val profile = loadProfile(sourceUid) ?: return null
        val history = loadMatchHistory(sourceUid)
        val transactions = loadTransactions(sourceUid)
        prefs.edit()
            .remove(KEY_PENDING_MIGRATION_GUEST_UID)
            .remove(KEY_ACTIVE_LOCAL_GUEST_UID)
            .apply()
        return LocalGuestMigrationData(
            sourceGuestUid = sourceUid,
            profile = profile,
            matchHistory = history,
            transactions = transactions
        )
    }

    private fun generateLocalGuestUid(): String {
        val bytes = ByteArray(8)
        secureRandom.nextBytes(bytes)
        val hex = bytes.joinToString("") { "%02x".format(it) }
        return "local_guest_$hex"
    }

    fun saveProfile(uid: String, profile: UserProfile) {
        if (uid.isBlank() || profile.userId.isBlank()) return
        val json = profileToJson(profile)
        prefs.edit().putString("$KEY_PROFILE_PREFIX$uid", json.toString()).apply()
    }

    fun loadProfile(uid: String): UserProfile? {
        if (uid.isBlank()) return null
        val raw = prefs.getString("$KEY_PROFILE_PREFIX$uid", null).orEmpty()
        if (raw.isBlank()) return null
        return runCatching { jsonToProfile(JSONObject(raw)) }.getOrNull()
    }

    fun saveMatchHistory(uid: String, items: List<MatchHistoryEntry>) {
        if (uid.isBlank()) return
        val arr = JSONArray()
        items.take(MAX_HISTORY).forEach { entry ->
            arr.put(historyToJson(entry))
        }
        prefs.edit().putString("$KEY_HISTORY_PREFIX$uid", arr.toString()).apply()
    }

    fun loadMatchHistory(uid: String): List<MatchHistoryEntry> {
        if (uid.isBlank()) return emptyList()
        val raw = prefs.getString("$KEY_HISTORY_PREFIX$uid", null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(jsonToHistory(obj))
                }
            }.sortedByDescending { it.playedAtMs }.take(MAX_HISTORY)
        }.getOrDefault(emptyList())
    }

    fun saveTransactions(uid: String, items: List<WalletTransaction>) {
        if (uid.isBlank()) return
        val arr = JSONArray()
        items.take(MAX_TRANSACTIONS).forEach { tx ->
            arr.put(transactionToJson(tx))
        }
        prefs.edit().putString("$KEY_TX_PREFIX$uid", arr.toString()).apply()
    }

    fun loadTransactions(uid: String): List<WalletTransaction> {
        if (uid.isBlank()) return emptyList()
        val raw = prefs.getString("$KEY_TX_PREFIX$uid", null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(jsonToTransaction(obj))
                }
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }.take(MAX_TRANSACTIONS)
        }.getOrDefault(emptyList())
    }

    private fun appendTransaction(
        uid: String,
        title: String,
        currency: String,
        amount: Int,
        category: String
    ) {
        val nowMs = System.currentTimeMillis()
        val entry = WalletTransaction(
            id = "tx_${nowMs}_${secureRandom.nextInt(1000)}",
            userId = uid,
            title = title.take(80),
            currency = currency,
            amount = amount,
            category = category,
            createdAt = Timestamp(nowMs / 1000L, 0)
        )
        saveTransactions(uid, listOf(entry) + loadTransactions(uid))
    }

    fun updateLocalProfileDetails(
        uid: String,
        displayName: String,
        avatarIndex: Int,
        frameId: String
    ): Result<UserProfile> {
        val cleanName = displayName.trim().take(30)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Display name cannot be empty"))
        }
        val current = loadProfile(uid)
            ?: return Result.failure(IllegalStateException("Guest profile not found"))
        val updated = current.copy(
            displayName = cleanName,
            avatarIndex = avatarIndex.coerceIn(0, 7),
            frameId = frameId.ifBlank { current.frameId }
        )
        saveProfile(uid, updated)
        return Result.success(updated)
    }

    fun updateLocalSettings(
        uid: String,
        soundEnabled: Boolean,
        musicEnabled: Boolean,
        hapticsEnabled: Boolean,
        autoMoveEnabled: Boolean,
        boardSkin: String,
        diceSkin: String
    ): Result<UserProfile> {
        val current = loadProfile(uid)
            ?: return Result.failure(IllegalStateException("Guest profile not found"))
        val updated = current.copy(
            soundEnabled = soundEnabled,
            musicEnabled = musicEnabled,
            hapticsEnabled = hapticsEnabled,
            autoMoveEnabled = autoMoveEnabled,
            equippedBoardSkin = boardSkin,
            equippedDiceSkin = diceSkin
        )
        saveProfile(uid, updated)
        return Result.success(updated)
    }

    fun claimLocalDailyReward(uid: String, todayKey: String): Result<String> {
        val current = loadProfile(uid)
            ?: return Result.failure(IllegalStateException("Profile not found"))
        if (current.lastDailyClaimDayKey == todayKey) {
            return Result.failure(IllegalStateException("Today's chest has already been claimed!"))
        }
        val nextDay = if (current.dailyStreakDay >= 7) 1 else current.dailyStreakDay + 1
        val reward = GameCatalog.dailyRewards[(nextDay - 1).coerceIn(0, 6)]
        val updated = current.copy(
            coins = current.coins + reward.coins,
            diamonds = current.diamonds + reward.diamonds,
            dailyStreakDay = nextDay,
            lastDailyClaimDayKey = todayKey
        )
        saveProfile(uid, updated)
        appendTransaction(uid, "Daily Reward (${reward.title})", "COINS", reward.coins, "DAILY_REWARD")
        appendTransaction(uid, "Daily Bonus Gems", "DIAMONDS", reward.diamonds, "DAILY_REWARD")
        return Result.success("Claimed +${reward.coins} Coins & +${reward.diamonds} Diamonds!")
    }

    fun spinLocalLuckyWheel(
        uid: String,
        sliceIndex: Int,
        useFreeDailySpin: Boolean,
        todayKey: String
    ): Result<String> {
        val current = loadProfile(uid)
            ?: return Result.failure(IllegalStateException("Profile not found"))
        val slice = GameCatalog.wheelSlices[sliceIndex.coerceIn(0, GameCatalog.wheelSlices.lastIndex)]
        val spinCostDiamonds = if (useFreeDailySpin) 0 else 10
        if (useFreeDailySpin && current.lastWheelSpinDayKey == todayKey) {
            return Result.failure(IllegalStateException("Free daily spin already used today."))
        }
        if (!useFreeDailySpin && current.diamonds < spinCostDiamonds) {
            return Result.failure(IllegalStateException("Not enough Diamonds (10 needed)."))
        }
        val updated = current.copy(
            coins = current.coins + slice.coins,
            diamonds = (current.diamonds - spinCostDiamonds + slice.diamonds).coerceAtLeast(0),
            lastWheelSpinDayKey = if (useFreeDailySpin) todayKey else current.lastWheelSpinDayKey
        )
        saveProfile(uid, updated)
        if (slice.coins > 0) appendTransaction(uid, "Lucky Wheel (${slice.label})", "COINS", slice.coins, "LUCKY_WHEEL")
        if (slice.diamonds > 0) appendTransaction(uid, "Lucky Wheel (${slice.label})", "DIAMONDS", slice.diamonds, "LUCKY_WHEEL")
        if (spinCostDiamonds > 0) appendTransaction(uid, "Lucky Wheel Extra Spin", "DIAMONDS", -spinCostDiamonds, "LUCKY_WHEEL")
        return Result.success("Won ${slice.label}!")
    }

    fun purchaseOrEquipLocalStoreItem(uid: String, item: StoreItem): Result<String> {
        val current = loadProfile(uid)
            ?: return Result.failure(IllegalStateException("Profile not found"))
        if (item.skinId != null && item.skinId in current.unlockedSkins) {
            val updated = when (item.skinType) {
                "DICE" -> current.copy(equippedDiceSkin = item.skinId)
                "BOARD" -> current.copy(equippedBoardSkin = item.skinId)
                "FRAME" -> current.copy(frameId = item.skinId)
                else -> current
            }
            saveProfile(uid, updated)
            return Result.success("Equipped ${item.title}!")
        }
        if (current.coins < item.costCoins) {
            return Result.failure(IllegalStateException("Insufficient Gold Coins!"))
        }
        if (current.diamonds < item.costDiamonds) {
            return Result.failure(IllegalStateException("Insufficient Diamonds!"))
        }
        val newSkins = if (item.skinId != null && item.skinId !in current.unlockedSkins) {
            (current.unlockedSkins + item.skinId).take(30)
        } else {
            current.unlockedSkins
        }
        var updated = current.copy(
            coins = (current.coins - item.costCoins + item.rewardCoins).coerceAtLeast(0),
            diamonds = (current.diamonds - item.costDiamonds + item.rewardDiamonds).coerceAtLeast(0),
            unlockedSkins = newSkins
        )
        if (item.skinId != null) {
            updated = when (item.skinType) {
                "DICE" -> updated.copy(equippedDiceSkin = item.skinId)
                "BOARD" -> updated.copy(equippedBoardSkin = item.skinId)
                "FRAME" -> updated.copy(frameId = item.skinId)
                else -> updated
            }
        }
        saveProfile(uid, updated)
        if (item.costCoins > 0) appendTransaction(uid, "Purchased ${item.title}", "COINS", -item.costCoins, "STORE_PURCHASE")
        if (item.costDiamonds > 0) appendTransaction(uid, "Purchased ${item.title}", "DIAMONDS", -item.costDiamonds, "STORE_PURCHASE")
        if (item.rewardCoins > 0) appendTransaction(uid, item.title, "COINS", item.rewardCoins, "STORE_PURCHASE")
        if (item.rewardDiamonds > 0) appendTransaction(uid, item.title, "DIAMONDS", item.rewardDiamonds, "STORE_PURCHASE")
        return Result.success("Unlocked ${item.title}!")
    }

    fun recordOfflineMatch(
        uid: String,
        won: Boolean,
        entryStake: Int,
        potPayout: Int,
        capturesMade: Int,
        modeLabel: String,
        queueCloudSyncDelta: Boolean = true
    ): UserProfile? {
        if (uid.isBlank()) return null
        val current = loadProfile(uid) ?: UserProfile(
            userId = uid,
            playerCode = GuestAccountPolicy.generatePlayerCode(uid, isGuest = true),
            displayName = GuestAccountPolicy.generateGuestDisplayName(uid),
            accountType = "GUEST"
        )
        val netCoinsDelta = if (won) (potPayout - entryStake) else -entryStake
        val newCoins = (current.coins + netCoinsDelta).coerceAtLeast(0)
        val xpGain = if (won) 250 else 75
        val totalXp = current.xp + xpGain
        val newLevel = (1 + totalXp / 500).coerceAtMost(999)
        val newWins = if (won) current.wins + 1 else current.wins
        val newStreak = if (won) current.winStreak + 1 else 0

        val updated = current.copy(
            coins = newCoins,
            xp = totalXp,
            level = newLevel,
            matchesPlayed = current.matchesPlayed + 1,
            wins = newWins,
            captures = current.captures + capturesMade.coerceAtLeast(0),
            winStreak = newStreak
        )
        saveProfile(uid, updated)

        val nowMs = System.currentTimeMillis()
        val entry = MatchHistoryEntry(
            id = "offline_$nowMs",
            userId = uid,
            modeLabel = modeLabel.take(32),
            won = won,
            entryStake = entryStake,
            netCoins = netCoinsDelta,
            captures = capturesMade.coerceAtLeast(0),
            xpEarned = xpGain,
            offlineRecorded = true,
            playedAtMs = nowMs
        )
        val mergedHistory = (listOf(entry) + loadMatchHistory(uid))
            .distinctBy { it.id }
            .sortedByDescending { it.playedAtMs }
            .take(MAX_HISTORY)
        saveMatchHistory(uid, mergedHistory)

        if (won && potPayout > 0) {
            appendTransaction(uid, "Ludo Match Victory", "COINS", potPayout - entryStake, "MATCH_WIN")
        } else if (entryStake > 0) {
            appendTransaction(uid, "Ludo Match Entry", "COINS", -entryStake, "MATCH_ENTRY")
        }

        if (queueCloudSyncDelta) {
            val prevPending = loadPendingOfflineDelta(uid)
            val nextPending = prevPending.copy(
                coinsDelta = prevPending.coinsDelta + netCoinsDelta,
                xpDelta = prevPending.xpDelta + xpGain,
                matchesDelta = prevPending.matchesDelta + 1,
                winsDelta = prevPending.winsDelta + if (won) 1 else 0,
                capturesDelta = prevPending.capturesDelta + capturesMade.coerceAtLeast(0),
                streakResetsToZero = !won || prevPending.streakResetsToZero,
                streakWinsToAdd = if (won) prevPending.streakWinsToAdd + 1 else 0,
                historyRecords = (listOf(entry) + prevPending.historyRecords).take(MAX_HISTORY)
            )
            savePendingOfflineDelta(uid, nextPending)
        }
        return updated
    }

    fun loadPendingOfflineDelta(uid: String): PendingOfflineMatchDelta {
        if (uid.isBlank()) return PendingOfflineMatchDelta()
        val raw = prefs.getString("$KEY_PENDING_PREFIX$uid", null).orEmpty()
        if (raw.isBlank()) return PendingOfflineMatchDelta()
        return runCatching {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("historyRecords") ?: JSONArray()
            val hist = buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    add(jsonToHistory(item))
                }
            }
            PendingOfflineMatchDelta(
                coinsDelta = obj.optInt("coinsDelta", 0),
                xpDelta = obj.optInt("xpDelta", 0),
                matchesDelta = obj.optInt("matchesDelta", 0),
                winsDelta = obj.optInt("winsDelta", 0),
                capturesDelta = obj.optInt("capturesDelta", 0),
                streakResetsToZero = obj.optBoolean("streakResetsToZero", false),
                streakWinsToAdd = obj.optInt("streakWinsToAdd", 0),
                historyRecords = hist
            )
        }.getOrDefault(PendingOfflineMatchDelta())
    }

    fun clearPendingOfflineDelta(uid: String) {
        if (uid.isBlank()) return
        prefs.edit().remove("$KEY_PENDING_PREFIX$uid").apply()
    }

    private fun savePendingOfflineDelta(uid: String, delta: PendingOfflineMatchDelta) {
        val arr = JSONArray()
        delta.historyRecords.forEach { arr.put(historyToJson(it)) }
        val obj = JSONObject()
            .put("coinsDelta", delta.coinsDelta)
            .put("xpDelta", delta.xpDelta)
            .put("matchesDelta", delta.matchesDelta)
            .put("winsDelta", delta.winsDelta)
            .put("capturesDelta", delta.capturesDelta)
            .put("streakResetsToZero", delta.streakResetsToZero)
            .put("streakWinsToAdd", delta.streakWinsToAdd)
            .put("historyRecords", arr)
        prefs.edit().putString("$KEY_PENDING_PREFIX$uid", obj.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "ludo_profile_offline_cache"
        private const val KEY_ACTIVE_LOCAL_GUEST_UID = "active_local_guest_uid"
        private const val KEY_PENDING_MIGRATION_GUEST_UID = "pending_migration_guest_uid"
        private const val KEY_PROFILE_PREFIX = "profile_json_"
        private const val KEY_HISTORY_PREFIX = "history_json_"
        private const val KEY_TX_PREFIX = "tx_json_"
        private const val KEY_PENDING_PREFIX = "pending_delta_"
        private const val MAX_HISTORY = 30
        private const val MAX_TRANSACTIONS = 40

        fun profileToJson(p: UserProfile): JSONObject {
            val skins = JSONArray().apply { p.unlockedSkins.forEach { put(it) } }
            return JSONObject()
                .put("userId", p.userId)
                .put("playerCode", p.playerCode)
                .put("displayName", p.displayName)
                .put("avatarIndex", p.avatarIndex)
                .put("frameId", p.frameId)
                .put("accountType", p.accountType)
                .put("linkedEmail", p.linkedEmail)
                .put("suspended", p.suspended)
                .put("suspensionReason", p.suspensionReason)
                .put("level", p.level)
                .put("xp", p.xp)
                .put("coins", p.coins)
                .put("diamonds", p.diamonds)
                .put("matchesPlayed", p.matchesPlayed)
                .put("wins", p.wins)
                .put("captures", p.captures)
                .put("winStreak", p.winStreak)
                .put("dailyStreakDay", p.dailyStreakDay)
                .put("lastDailyClaimDayKey", p.lastDailyClaimDayKey)
                .put("lastWheelSpinDayKey", p.lastWheelSpinDayKey)
                .put("unlockedSkins", skins)
                .put("equippedDiceSkin", p.equippedDiceSkin)
                .put("equippedBoardSkin", p.equippedBoardSkin)
                .put("soundEnabled", p.soundEnabled)
                .put("musicEnabled", p.musicEnabled)
                .put("hapticsEnabled", p.hapticsEnabled)
                .put("autoMoveEnabled", p.autoMoveEnabled)
        }

        fun jsonToProfile(obj: JSONObject): UserProfile {
            val skinsArr = obj.optJSONArray("unlockedSkins")
            val skins = if (skinsArr != null) {
                buildList {
                    for (i in 0 until skinsArr.length()) {
                        val s = skinsArr.optString(i)
                        if (s.isNotBlank()) add(s)
                    }
                }.ifEmpty { listOf("ivory_gold", "royal_emerald", "royal_gold") }
            } else {
                listOf("ivory_gold", "royal_emerald", "royal_gold")
            }
            val uid = obj.optString("userId")
            return UserProfile(
                id = uid,
                userId = uid,
                playerCode = obj.optString("playerCode", GuestAccountPolicy.generatePlayerCode(uid)),
                displayName = obj.optString("displayName", "Guest Champion"),
                avatarIndex = obj.optInt("avatarIndex", 0),
                frameId = obj.optString("frameId", "royal_gold"),
                accountType = obj.optString("accountType", "GUEST"),
                linkedEmail = obj.optString("linkedEmail", ""),
                suspended = obj.optBoolean("suspended", false),
                suspensionReason = obj.optString("suspensionReason", ""),
                level = obj.optInt("level", 1).coerceAtLeast(1),
                xp = obj.optInt("xp", 0).coerceAtLeast(0),
                coins = obj.optInt("coins", 5000).coerceAtLeast(0),
                diamonds = obj.optInt("diamonds", 50).coerceAtLeast(0),
                matchesPlayed = obj.optInt("matchesPlayed", 0).coerceAtLeast(0),
                wins = obj.optInt("wins", 0).coerceAtLeast(0),
                captures = obj.optInt("captures", 0).coerceAtLeast(0),
                winStreak = obj.optInt("winStreak", 0).coerceAtLeast(0),
                dailyStreakDay = obj.optInt("dailyStreakDay", 0).coerceIn(0, 7),
                lastDailyClaimDayKey = obj.optString("lastDailyClaimDayKey", ""),
                lastWheelSpinDayKey = obj.optString("lastWheelSpinDayKey", ""),
                unlockedSkins = skins,
                equippedDiceSkin = obj.optString("equippedDiceSkin", "ivory_gold"),
                equippedBoardSkin = obj.optString("equippedBoardSkin", "royal_emerald"),
                soundEnabled = obj.optBoolean("soundEnabled", true),
                musicEnabled = obj.optBoolean("musicEnabled", true),
                hapticsEnabled = obj.optBoolean("hapticsEnabled", true),
                autoMoveEnabled = obj.optBoolean("autoMoveEnabled", false)
            )
        }

        private fun historyToJson(entry: MatchHistoryEntry): JSONObject {
            val ms = entry.playedAtMs.takeIf { it > 0L }
                ?: entry.createdAt?.toDate()?.time
                ?: System.currentTimeMillis()
            return JSONObject()
                .put("id", entry.id)
                .put("userId", entry.userId)
                .put("modeLabel", entry.modeLabel)
                .put("won", entry.won)
                .put("entryStake", entry.entryStake)
                .put("netCoins", entry.netCoins)
                .put("captures", entry.captures)
                .put("xpEarned", entry.xpEarned)
                .put("offlineRecorded", entry.offlineRecorded)
                .put("playedAtMs", ms)
        }

        private fun jsonToHistory(obj: JSONObject): MatchHistoryEntry {
            val ms = obj.optLong("playedAtMs", 0L)
            return MatchHistoryEntry(
                id = obj.optString("id"),
                userId = obj.optString("userId"),
                modeLabel = obj.optString("modeLabel", "Ludo Match"),
                won = obj.optBoolean("won", false),
                entryStake = obj.optInt("entryStake", 0),
                netCoins = obj.optInt("netCoins", 0),
                captures = obj.optInt("captures", 0),
                xpEarned = obj.optInt("xpEarned", 0),
                offlineRecorded = obj.optBoolean("offlineRecorded", false),
                playedAtMs = ms,
                createdAt = if (ms > 0L) Timestamp(ms / 1000L, 0) else null
            )
        }

        private fun transactionToJson(tx: WalletTransaction): JSONObject {
            val sec = tx.createdAt?.seconds ?: (System.currentTimeMillis() / 1000L)
            return JSONObject()
                .put("id", tx.id)
                .put("userId", tx.userId)
                .put("title", tx.title)
                .put("currency", tx.currency)
                .put("amount", tx.amount)
                .put("category", tx.category)
                .put("createdAtSec", sec)
        }

        private fun jsonToTransaction(obj: JSONObject): WalletTransaction {
            val sec = obj.optLong("createdAtSec", 0L)
            return WalletTransaction(
                id = obj.optString("id"),
                userId = obj.optString("userId"),
                title = obj.optString("title", "Wallet Update"),
                currency = obj.optString("currency", "COINS"),
                amount = obj.optInt("amount", 0),
                category = obj.optString("category", "STARTER_BONUS"),
                createdAt = if (sec > 0L) Timestamp(sec, 0) else null
            )
        }
    }
}
