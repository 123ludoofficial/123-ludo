package com.example.data

import android.content.Context
import com.example.R
import com.example.engine.LudoGameEngine
import com.example.model.AgpsGiftItem
import com.example.model.AnnouncementEntry
import com.example.model.FriendEntry
import com.example.model.FriendRequestEntry
import com.example.model.LeaderboardEntry
import com.example.model.ManagedGameEvent
import com.example.model.MatchHistoryEntry
import com.example.model.MatchInviteEntry
import com.example.model.MatchPlayer
import com.example.model.MatchRoom
import com.example.model.MatchmakingQueueEntry
import com.example.model.NotificationEntry
import com.example.model.PlayerColor
import com.example.model.RewardConfigEntry
import com.example.model.RoomChatMessage
import com.example.model.StoreItem
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import com.example.model.VoiceRoomGiftRecord
import com.example.model.VoiceRoomMessage
import com.example.model.WalletTransaction
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Transaction
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LudoRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val localCache: LocalProfileCacheStore? = null
) {
    constructor(context: Context) : this(
        db = getConfiguredFirestore(context),
        auth = Firebase.auth,
        localCache = LocalProfileCacheStore(context.applicationContext)
    )

    companion object {
        fun getConfiguredFirestore(context: Context): FirebaseFirestore {
            val db = FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
            try {
                db.firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder()
                            .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                            .build()
                    )
                    .build()
            } catch (_: IllegalStateException) {
                // Firestore instance already started; persistent settings already active
            }
            return db
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")
    }

    fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun isOfflineOrNetworkError(error: Throwable): Boolean {
        if (error is TimeoutCancellationException) return true
        if (error is FirebaseNetworkException) return true
        val fs = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return fs?.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
            fs?.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
    }

    private suspend fun allocateUniquePlayerCode(uid: String, isGuest: Boolean): String {
        var candidate = GuestAccountPolicy.generatePlayerCode(uid, isGuest = isGuest)
        for (attempt in 0 until 5) {
            val collision = withTimeoutOrNull(4_000L) {
                runCatching {
                    db.collection("leaderboard")
                        .whereEqualTo("playerCode", candidate)
                        .limit(1)
                        .get()
                        .await()
                }.getOrNull()
            } ?: return candidate
            val conflict = collision.documents.firstOrNull { it.id != uid }
            if (conflict == null) return candidate
            candidate = GuestAccountPolicy.generateRandomUniquePlayerCode(isGuest = isGuest)
        }
        return candidate
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile observation" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeTransactions(userId: String): Flow<List<WalletTransaction>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/transactions"
        emitAll(
            db.collection("users").document(uid).collection("transactions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        WalletTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMatchHistory(userId: String): Flow<List<MatchHistoryEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/match_history"
        emitAll(
            db.collection("users").document(uid).collection("match_history")
                .limit(30)
                .snapshots()
                .map { snap ->
                    val remote = snap.toObjects(
                        MatchHistoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { entry ->
                        val resolvedMs = entry.playedAtMs.takeIf { it > 0L }
                            ?: entry.createdAt?.toDate()?.time
                            ?: 0L
                        entry.copy(playedAtMs = resolvedMs)
                    }
                    val cached = localCache?.loadMatchHistory(uid).orEmpty()
                    val merged = (remote + cached)
                        .distinctBy { it.id.ifBlank { "${it.playedAtMs}_${it.modeLabel}" } }
                        .sortedByDescending { it.playedAtMs }
                        .take(30)
                    localCache?.saveMatchHistory(uid, merged)
                    merged
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    emit(localCache?.loadMatchHistory(uid).orEmpty())
                }
        )
    }

    fun observeFriends(userId: String): Flow<List<FriendEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/friends"
        emitAll(
            db.collection("users").document(uid).collection("friends")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FriendEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeIncomingFriendRequests(userId: String): Flow<List<FriendRequestEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "friend_requests"
        emitAll(
            db.collection("friend_requests")
                .whereEqualTo("toUid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FriendRequestEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.status == "PENDING" }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeOutgoingFriendRequests(userId: String): Flow<List<FriendRequestEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "friend_requests"
        emitAll(
            db.collection("friend_requests")
                .whereEqualTo("fromUid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FriendRequestEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.status == "PENDING" }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeIncomingMatchInvites(userId: String): Flow<List<MatchInviteEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "match_invites"
        emitAll(
            db.collection("match_invites")
                .whereEqualTo("toUid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        MatchInviteEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.status == "PENDING" }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMatchmakingQueue(): Flow<List<MatchmakingQueueEntry>> = flow {
        val uid = requireUserId()
        val path = "matchmaking_queue"
        emitAll(
            db.collection("matchmaking_queue")
                .whereEqualTo("status", "SEARCHING")
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        MatchmakingQueueEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeNotifications(userId: String): Flow<List<NotificationEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        NotificationEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereEqualTo("publicEntry", true)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareByDescending<LeaderboardEntry> { it.wins }.thenByDescending { it.coins })
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observePublicWaitingRooms(): Flow<List<MatchRoom>> = flow {
        val uid = requireUserId()
        val path = "match_rooms"
        emitAll(
            db.collection("match_rooms")
                .whereEqualTo("status", "WAITING")
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        MatchRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { room ->
                        !room.isPrivateRoom && !room.locked && uid !in room.kickedUids
                    }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeWaitingRooms(): Flow<List<MatchRoom>> = flow {
        val uid = requireUserId()
        val path = "match_rooms"
        emitAll(
            db.collection("match_rooms")
                .whereEqualTo("status", "WAITING")
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        MatchRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { room ->
                        uid !in room.kickedUids && (!room.isPrivateRoom || uid in room.memberUids)
                    }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMyActiveRooms(userId: String): Flow<List<MatchRoom>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "match_rooms"
        emitAll(
            db.collection("match_rooms")
                .whereArrayContains("memberUids", uid)
                .limit(10)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        MatchRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter {
                        (it.status == "PLAYING" || it.status == "WAITING") &&
                            uid !in it.forfeitedUids
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMatchRoom(roomId: String): Flow<MatchRoom?> = flow {
        val uid = requireUserId()
        val path = "match_rooms/$roomId"
        emitAll(
            db.collection("match_rooms").document(roomId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            MatchRoom::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeRoomMessages(roomId: String): Flow<List<RoomChatMessage>> = flow {
        val uid = requireUserId()
        val path = "match_rooms/$roomId/messages"
        emitAll(
            db.collection("match_rooms").document(roomId)
                .collection("messages")
                .limit(80)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        RoomChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    emit(emptyList())
                }
        )
    }

    suspend fun logRoomErrorAlert(route: String, reason: String) {
        val uid = auth.currentUser?.uid ?: return
        runCatching {
            db.collection("security_alerts").document().set(
                mapOf(
                    "actorUid" to uid,
                    "route" to route.take(64).ifBlank { "room_hub" },
                    "reason" to reason.take(200).ifBlank { "Room operation failed" },
                    "category" to "ROOM_ERROR",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    fun observeActiveAnnouncements(): Flow<List<AnnouncementEntry>> = flow {
        requireUserId()
        emitAll(
            db.collection("announcements")
                .whereEqualTo("active", true)
                .limit(10)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AnnouncementEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeLiveEvents(): Flow<List<ManagedGameEvent>> = flow {
        requireUserId()
        emitAll(
            db.collection("game_events")
                .whereEqualTo("active", true)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ManagedGameEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeRewardConfig(): Flow<RewardConfigEntry> = flow {
        requireUserId()
        emitAll(
            db.collection("app_config").document("rewards")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            RewardConfigEntry::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: RewardConfigEntry()
                    } else RewardConfigEntry()
                }
                .catch { emit(RewardConfigEntry()) }
        )
    }

    suspend fun submitPlayerReport(
        profile: UserProfile,
        targetPlayerCode: String,
        category: String,
        description: String
    ): Result<String> {
        val cleanDesc = description.trim().take(300)
        if (cleanDesc.length < 5) {
            return Result.failure(IllegalArgumentException("Describe the issue (min 5 characters)."))
        }
        val safeCategory = if (category in listOf("CHEATING", "ABUSE", "BUG", "PAYMENT", "ROOM", "CHAT", "VOICE_ROOM", "OTHER")) {
            category
        } else {
            "BUG"
        }
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "submitPlayerReportServer",
                mapOf(
                    "targetPlayerCode" to targetPlayerCode.trim().uppercase(Locale.US).take(16),
                    "category" to safeCategory,
                    "description" to cleanDesc
                )
            ).map { "Report submitted to Owner Support." }
        }
        val uid = requireUserId()
        val ref = db.collection("player_reports").document()
        return try {
            ref.set(
                mapOf(
                    "reporterUid" to uid,
                    "reporterName" to profile.displayName.take(30),
                    "targetUid" to "",
                    "targetPlayerCode" to targetPlayerCode.trim().uppercase(Locale.US).take(20),
                    "category" to safeCategory,
                    "description" to cleanDesc,
                    "status" to "OPEN",
                    "adminNote" to "",
                    "resolvedByUid" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success("Report submitted to Owner Support.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    suspend fun ensureUserProfileInitialized(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val userRef = db.collection("users").document(uid)
        val providerIds = user.providerData.map { it.providerId }
        val resolvedType = GuestAccountPolicy.resolveAccountType(user.isAnonymous, providerIds)
        val isGuest = resolvedType == "GUEST"
        val resolvedEmail = if (isGuest) "" else (user.email ?: "").trim().take(120)
        val cachedProfile = localCache?.loadProfile(uid)
        val guestMigration = if (!user.isAnonymous) {
            localCache?.consumePendingLocalGuestMigration()
        } else null

        val fallbackName = if (isGuest) {
            cachedProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: GuestAccountPolicy.generateGuestDisplayName(uid)
        } else {
            (user.displayName ?: user.email?.substringBefore("@") ?: cachedProfile?.displayName ?: "Pakistan Player")
                .trim()
                .take(30)
                .ifBlank { "Pakistan Player" }
        }

        return try {
            withTimeout(12_000L) {
                val snap = userRef.get().await()
                if (!snap.exists()) {
                    val playerCode = cachedProfile?.playerCode?.takeIf {
                        GuestAccountPolicy.isValidPlayerCodeFormat(it)
                    } ?: allocateUniquePlayerCode(uid, isGuest = isGuest)
                    val configuredWelcome = withTimeoutOrNull(3_000L) {
                        runCatching {
                            db.collection("app_config").document("rewards").get().await()
                                .getLong("welcomeCoins")?.toInt()?.coerceIn(100, 100_000)
                        }.getOrNull()
                    } ?: 5000
                    val startAvatar = (guestMigration?.profile?.avatarIndex ?: cachedProfile?.avatarIndex ?: 0).coerceIn(0, 7)
                    val startFrame = guestMigration?.profile?.frameId ?: cachedProfile?.frameId ?: "royal_gold"
                    val userPayload = mapOf(
                        "userId" to uid,
                        "playerCode" to playerCode,
                        "displayName" to fallbackName,
                        "avatarIndex" to startAvatar,
                        "frameId" to "royal_gold",
                        "accountType" to resolvedType,
                        "linkedEmail" to resolvedEmail,
                        "suspended" to false,
                        "suspensionReason" to "",
                        "level" to 1,
                        "xp" to 0,
                        "coins" to configuredWelcome,
                        "diamonds" to 50,
                        "matchesPlayed" to 0,
                        "wins" to 0,
                        "captures" to 0,
                        "winStreak" to 0,
                        "dailyStreakDay" to 0,
                        "lastDailyClaimDayKey" to "",
                        "lastWheelSpinDayKey" to "",
                        "unlockedSkins" to listOf("ivory_gold", "royal_emerald", "royal_gold"),
                        "equippedDiceSkin" to "ivory_gold",
                        "equippedBoardSkin" to "royal_emerald",
                        "soundEnabled" to (guestMigration?.profile?.soundEnabled ?: true),
                        "musicEnabled" to (guestMigration?.profile?.musicEnabled ?: true),
                        "hapticsEnabled" to (guestMigration?.profile?.hapticsEnabled ?: true),
                        "autoMoveEnabled" to (guestMigration?.profile?.autoMoveEnabled ?: false),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    userRef.set(userPayload).await()

                    val initialProfile = UserProfile(
                        id = uid,
                        userId = uid,
                        playerCode = playerCode,
                        displayName = fallbackName,
                        avatarIndex = startAvatar,
                        frameId = startFrame,
                        accountType = resolvedType,
                        linkedEmail = resolvedEmail,
                        level = 1,
                        xp = 0,
                        coins = configuredWelcome,
                        diamonds = 50
                    )
                    if (localCache?.loadProfile(uid) == null) {
                        localCache?.saveProfile(uid, initialProfile)
                    }

                    val lbPayload = mapOf(
                        "userId" to uid,
                        "playerCode" to playerCode,
                        "displayName" to fallbackName,
                        "avatarIndex" to initialProfile.avatarIndex,
                        "frameId" to "royal_gold",
                        "level" to 1,
                        "wins" to 0,
                        "coins" to configuredWelcome,
                        "status" to "ONLINE",
                        "publicEntry" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    runCatching { db.collection("leaderboard").document(uid).set(lbPayload).await() }

                    runCatching {
                        addTransactionInternal(uid, "Welcome Starter Bonus", "COINS", configuredWelcome, "STARTER_BONUS")
                        addTransactionInternal(uid, "Welcome Royal Gems", "DIAMONDS", 50, "STARTER_BONUS")
                        addNotificationInternal(
                            uid,
                            if (isGuest) "Welcome Guest Champion!" else "Welcome to 123 Ludo Pakistan!",
                            if (isGuest) {
                                "Your ID $playerCode & $configuredWelcome Coins are ready. Link Google or Email anytime in Profile Settings to back up your progress."
                            } else if (guestMigration != null) {
                                "Your local Guest coins, gems, skins, and match progress have been safely synced to your Google account."
                            } else {
                                "Claim your Day 1 chest in Daily Rewards and spin the Lucky Wheel."
                            },
                            "REWARD"
                        )
                    }
                    if (guestMigration != null) {
                        applyMigratedLocalGuestProgress(uid, guestMigration, isNewAccount = true)
                    }
                } else {
                    val existingProfile = snap.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    val storedType = snap.getString("accountType")
                    val storedEmail = snap.getString("linkedEmail") ?: ""
                    val needsAccountSync = storedType == null ||
                        (storedType == "GUEST" && resolvedType != "GUEST") ||
                        (resolvedEmail.isNotBlank() && storedEmail != resolvedEmail)
                    if (needsAccountSync) {
                        userRef.update(
                            mapOf(
                                "accountType" to resolvedType,
                                "linkedEmail" to resolvedEmail,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    if (existingProfile != null) {
                        val syncedProfile = existingProfile.copy(
                            accountType = if (needsAccountSync) resolvedType else existingProfile.accountType,
                            linkedEmail = if (needsAccountSync) resolvedEmail else existingProfile.linkedEmail
                        )
                        localCache?.saveProfile(uid, syncedProfile)
                    }
                    if (guestMigration != null) {
                        applyMigratedLocalGuestProgress(uid, guestMigration, isNewAccount = false)
                    }
                    updatePresenceStatus("ONLINE")
                }
                syncPendingOfflineProgress(uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            seedOfflineFallbackProfileIfNeeded(uid, resolvedType, resolvedEmail, fallbackName, cachedProfile)
            Result.success(Unit)
        } catch (e: Exception) {
            if (isOfflineOrNetworkError(e)) {
                seedOfflineFallbackProfileIfNeeded(uid, resolvedType, resolvedEmail, fallbackName, cachedProfile)
                return Result.success(Unit)
            }
            handleFirestoreError(e, OperationType.WRITE, userRef.path)
            Result.failure(e)
        }
    }

    private suspend fun applyMigratedLocalGuestProgress(
        uid: String,
        migration: LocalGuestMigrationData,
        isNewAccount: Boolean
    ) {
        val g = migration.profile
        val rawCoinsDelta = g.coins - 5000
        val rawDiamondsDelta = g.diamonds - 50
        val coinsDelta = if (isNewAccount) rawCoinsDelta else rawCoinsDelta.coerceAtLeast(0)
        val diamondsDelta = if (isNewAccount) rawDiamondsDelta else rawDiamondsDelta.coerceAtLeast(0)
        val extraSkins = g.unlockedSkins.filter { it !in listOf("ivory_gold", "royal_emerald", "royal_gold") }
        val hasProgress = coinsDelta != 0 ||
            diamondsDelta != 0 ||
            g.xp > 0 ||
            g.matchesPlayed > 0 ||
            extraSkins.isNotEmpty() ||
            g.dailyStreakDay > 0 ||
            migration.matchHistory.isNotEmpty()
        if (!hasProgress) return

        val userRef = db.collection("users").document(uid)
        val lbRef = db.collection("leaderboard").document(uid)
        val updated = runCatching {
            db.runTransaction { tx ->
                val fresh = tx.get(userRef).toObject(UserProfile::class.java)
                    ?: throw IllegalStateException("Profile not found")
                val lbSnap = tx.get(lbRef)
                val newCoins = (fresh.coins + coinsDelta).coerceAtLeast(0)
                val newDiamonds = (fresh.diamonds + diamondsDelta).coerceAtLeast(0)
                val totalXp = (fresh.xp + g.xp.coerceAtLeast(0)).coerceAtLeast(0)
                val newLevel = (1 + totalXp / 500).coerceIn(1, 999)
                val newWins = (fresh.wins + g.wins.coerceAtLeast(0)).coerceAtLeast(0)
                val newMatches = (fresh.matchesPlayed + g.matchesPlayed.coerceAtLeast(0)).coerceAtLeast(0)
                val newCaptures = (fresh.captures + g.captures.coerceAtLeast(0)).coerceAtLeast(0)
                val mergedSkins = (fresh.unlockedSkins + g.unlockedSkins).distinct().take(30)
                val resolvedFrame = if (isNewAccount && g.frameId in mergedSkins) g.frameId else fresh.frameId
                val resolvedDice = if (isNewAccount && g.equippedDiceSkin in mergedSkins) g.equippedDiceSkin else fresh.equippedDiceSkin
                val resolvedBoard = if (isNewAccount && g.equippedBoardSkin in mergedSkins) g.equippedBoardSkin else fresh.equippedBoardSkin

                tx.update(
                    userRef,
                    mapOf(
                        "coins" to newCoins,
                        "diamonds" to newDiamonds,
                        "xp" to totalXp,
                        "level" to newLevel,
                        "matchesPlayed" to newMatches,
                        "wins" to newWins,
                        "captures" to newCaptures,
                        "winStreak" to maxOf(fresh.winStreak, g.winStreak),
                        "dailyStreakDay" to maxOf(fresh.dailyStreakDay, g.dailyStreakDay),
                        "lastDailyClaimDayKey" to fresh.lastDailyClaimDayKey.ifBlank { g.lastDailyClaimDayKey },
                        "lastWheelSpinDayKey" to fresh.lastWheelSpinDayKey.ifBlank { g.lastWheelSpinDayKey },
                        "unlockedSkins" to mergedSkins,
                        "frameId" to resolvedFrame,
                        "equippedDiceSkin" to resolvedDice,
                        "equippedBoardSkin" to resolvedBoard,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (lbSnap.exists()) {
                    tx.update(
                        lbRef,
                        mapOf(
                            "coins" to newCoins,
                            "wins" to newWins,
                            "level" to newLevel,
                            "frameId" to resolvedFrame,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (coinsDelta != 0) {
                    writeTransactionInTx(
                        tx = tx,
                        uid = uid,
                        title = "Guest Progress Synced",
                        currency = "COINS",
                        amount = coinsDelta,
                        category = if (coinsDelta >= 0) "MATCH_WIN" else "MATCH_ENTRY"
                    )
                }
                if (diamondsDelta != 0) {
                    writeTransactionInTx(
                        tx = tx,
                        uid = uid,
                        title = "Guest Gems Synced",
                        currency = "DIAMONDS",
                        amount = diamondsDelta,
                        category = "DAILY_REWARD"
                    )
                }
                migration.matchHistory.take(15).forEachIndexed { idx, entry ->
                    val tsMs = (entry.playedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()) + idx
                    val docId = entry.id.ifBlank { "guest_mig_$tsMs" }
                    val histRef = db.collection("users").document(uid)
                        .collection("match_history").document(docId)
                    tx.set(
                        histRef,
                        mapOf(
                            "userId" to uid,
                            "modeLabel" to entry.modeLabel.take(32).ifBlank { "Vs Smart Bots" },
                            "won" to entry.won,
                            "entryStake" to entry.entryStake.coerceAtLeast(0),
                            "netCoins" to entry.netCoins,
                            "captures" to entry.captures.coerceAtLeast(0),
                            "xpEarned" to entry.xpEarned.coerceAtLeast(0),
                            "offlineRecorded" to true,
                            "playedAtMs" to tsMs,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                fresh.copy(
                    coins = newCoins,
                    diamonds = newDiamonds,
                    xp = totalXp,
                    level = newLevel,
                    matchesPlayed = newMatches,
                    wins = newWins,
                    captures = newCaptures,
                    unlockedSkins = mergedSkins,
                    frameId = resolvedFrame,
                    equippedDiceSkin = resolvedDice,
                    equippedBoardSkin = resolvedBoard
                )
            }.await()
        }.getOrNull()
        if (updated != null) {
            localCache?.saveProfile(uid, updated)
        }
    }

    private fun seedOfflineFallbackProfileIfNeeded(
        uid: String,
        resolvedType: String,
        resolvedEmail: String,
        fallbackName: String,
        cachedProfile: UserProfile?
    ) {
        if (cachedProfile == null) {
            val isGuest = resolvedType == "GUEST"
            localCache?.saveProfile(
                uid,
                UserProfile(
                    id = uid,
                    userId = uid,
                    playerCode = GuestAccountPolicy.generatePlayerCode(uid, isGuest = isGuest),
                    displayName = fallbackName,
                    accountType = resolvedType,
                    linkedEmail = resolvedEmail,
                    coins = 5000,
                    diamonds = 50
                )
            )
        }
    }

    suspend fun syncPendingOfflineProgress(uid: String) {
        val pending = localCache?.loadPendingOfflineDelta(uid) ?: return
        if (pending.matchesDelta <= 0 && pending.historyRecords.isEmpty()) return
        val userRef = db.collection("users").document(uid)
        val lbRef = db.collection("leaderboard").document(uid)
        val synced = runCatching {
            withTimeout(8_000L) {
                db.runTransaction { tx ->
                    val fresh = tx.get(userRef).toObject(UserProfile::class.java)
                        ?: throw IllegalStateException("Profile not found")
                    val lbSnap = tx.get(lbRef)
                    val newCoins = (fresh.coins + pending.coinsDelta).coerceAtLeast(0)
                    val totalXp = (fresh.xp + pending.xpDelta).coerceAtLeast(0)
                    val newLevel = (1 + totalXp / 500).coerceIn(1, 999)
                    val newWins = (fresh.wins + pending.winsDelta).coerceAtLeast(0)
                    val newStreak = if (pending.streakResetsToZero) {
                        pending.streakWinsToAdd.coerceAtLeast(0)
                    } else {
                        (fresh.winStreak + pending.streakWinsToAdd).coerceAtLeast(0)
                    }
                    tx.update(
                        userRef,
                        mapOf(
                            "coins" to newCoins,
                            "xp" to totalXp,
                            "level" to newLevel,
                            "matchesPlayed" to (fresh.matchesPlayed + pending.matchesDelta),
                            "wins" to newWins,
                            "captures" to (fresh.captures + pending.capturesDelta).coerceAtLeast(0),
                            "winStreak" to newStreak,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (lbSnap.exists()) {
                        tx.update(
                            lbRef,
                            mapOf(
                                "coins" to newCoins,
                                "wins" to newWins,
                                "level" to newLevel,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    if (pending.coinsDelta != 0) {
                        writeTransactionInTx(
                            tx = tx,
                            uid = uid,
                            title = "Offline Match Summary (${pending.matchesDelta})",
                            currency = "COINS",
                            amount = pending.coinsDelta,
                            category = if (pending.coinsDelta >= 0) "MATCH_WIN" else "MATCH_ENTRY"
                        )
                    }
                    pending.historyRecords.take(20).forEach { entry ->
                        val docId = entry.id.ifBlank { "offline_${entry.playedAtMs}" }
                        val histRef = db.collection("users").document(uid)
                            .collection("match_history").document(docId)
                        tx.set(
                            histRef,
                            mapOf(
                                "userId" to uid,
                                "modeLabel" to entry.modeLabel.take(32).ifBlank { "Offline Bot Match" },
                                "won" to entry.won,
                                "entryStake" to entry.entryStake.coerceAtLeast(0),
                                "netCoins" to entry.netCoins,
                                "captures" to entry.captures.coerceAtLeast(0),
                                "xpEarned" to entry.xpEarned.coerceAtLeast(0),
                                "offlineRecorded" to true,
                                "playedAtMs" to entry.playedAtMs.coerceAtLeast(0L),
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    fresh.copy(
                        coins = newCoins,
                        xp = totalXp,
                        level = newLevel,
                        matchesPlayed = fresh.matchesPlayed + pending.matchesDelta,
                        wins = newWins,
                        captures = fresh.captures + pending.capturesDelta,
                        winStreak = newStreak
                    )
                }.await()
            }
        }.getOrNull()

        if (synced != null) {
            localCache.clearPendingOfflineDelta(uid)
            localCache.saveProfile(uid, synced)
        }
    }

    suspend fun upgradeGuestAccountRecord(
        accountType: String,
        linkedEmail: String
    ): Result<Unit> {
        val uid = requireUserId()
        val safeType = if (accountType in listOf("GOOGLE", "EMAIL")) accountType else "GOOGLE"
        val cleanEmail = linkedEmail.trim().take(120)
        val userRef = db.collection("users").document(uid)
        return try {
            userRef.update(
                mapOf(
                    "accountType" to safeType,
                    "linkedEmail" to cleanEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            localCache?.loadProfile(uid)?.let { cached ->
                localCache.saveProfile(uid, cached.copy(accountType = safeType, linkedEmail = cleanEmail))
            }
            runCatching {
                val methodLabel = if (safeType == "GOOGLE") "Google" else "Email"
                addNotificationInternal(
                    uid,
                    "Account Upgraded ($methodLabel)",
                    "Your Player ID, coin balance, skins, and career progress are now safely linked.",
                    "REWARD"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun updatePresenceStatus(status: String) {
        val uid = auth.currentUser?.uid ?: return
        val safeStatus = if (status in listOf("ONLINE", "IN_GAME", "OFFLINE")) status else "ONLINE"
        val lbRef = db.collection("leaderboard").document(uid)
        runCatching {
            val snap = lbRef.get().await()
            if (snap.exists()) {
                lbRef.update(
                    mapOf(
                        "status" to safeStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    private fun writeTransactionInTx(
        tx: Transaction,
        uid: String,
        title: String,
        currency: String,
        amount: Int,
        category: String
    ) {
        val txRef = db.collection("users").document(uid).collection("transactions").document()
        tx.set(
            txRef,
            mapOf(
                "userId" to uid,
                "title" to title.take(80),
                "currency" to currency,
                "amount" to amount,
                "category" to category,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
    }

    private suspend fun addTransactionInternal(
        uid: String,
        title: String,
        currency: String,
        amount: Int,
        category: String
    ) {
        val txRef = db.collection("users").document(uid).collection("transactions").document()
        txRef.set(
            mapOf(
                "userId" to uid,
                "title" to title.take(80),
                "currency" to currency,
                "amount" to amount,
                "category" to category,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    private suspend fun addNotificationInternal(
        uid: String,
        title: String,
        body: String,
        type: String
    ) {
        val ref = db.collection("users").document(uid).collection("notifications").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "title" to title.take(80),
                "body" to body.take(200),
                "type" to type,
                "unread" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    private suspend fun syncLeaderboardSnapshot(profile: UserProfile, status: String = "ONLINE") {
        val lbRef = db.collection("leaderboard").document(profile.userId)
        val snap = lbRef.get().await()
        if (snap.exists()) {
            lbRef.update(
                mapOf(
                    "displayName" to profile.displayName.take(30),
                    "avatarIndex" to profile.avatarIndex.coerceIn(0, 7),
                    "frameId" to profile.frameId,
                    "level" to profile.level.coerceAtLeast(1),
                    "wins" to profile.wins.coerceAtLeast(0),
                    "coins" to profile.coins.coerceAtLeast(0),
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            lbRef.set(
                mapOf(
                    "userId" to profile.userId,
                    "playerCode" to profile.playerCode,
                    "displayName" to profile.displayName.take(30),
                    "avatarIndex" to profile.avatarIndex.coerceIn(0, 7),
                    "frameId" to profile.frameId,
                    "level" to profile.level.coerceAtLeast(1),
                    "wins" to profile.wins.coerceAtLeast(0),
                    "coins" to profile.coins.coerceAtLeast(0),
                    "status" to status,
                    "publicEntry" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun updateProfileDetails(
        current: UserProfile,
        displayName: String,
        avatarIndex: Int,
        frameId: String
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanName = displayName.trim().take(30)
        require(cleanName.isNotEmpty()) { "Display name cannot be empty" }
        val userRef = db.collection("users").document(uid)
        return try {
            userRef.update(
                mapOf(
                    "displayName" to cleanName,
                    "avatarIndex" to avatarIndex.coerceIn(0, 7),
                    "frameId" to frameId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val updatedLocal = current.copy(
                displayName = cleanName,
                avatarIndex = avatarIndex.coerceIn(0, 7),
                frameId = frameId
            )
            localCache?.saveProfile(uid, updatedLocal)
            syncLeaderboardSnapshot(updatedLocal)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        soundEnabled: Boolean,
        musicEnabled: Boolean,
        hapticsEnabled: Boolean,
        autoMoveEnabled: Boolean,
        boardSkin: String,
        diceSkin: String
    ): Result<Unit> {
        val uid = requireUserId()
        localCache?.loadProfile(uid)?.let { cached ->
            localCache.saveProfile(
                uid,
                cached.copy(
                    soundEnabled = soundEnabled,
                    musicEnabled = musicEnabled,
                    hapticsEnabled = hapticsEnabled,
                    autoMoveEnabled = autoMoveEnabled,
                    equippedBoardSkin = boardSkin,
                    equippedDiceSkin = diceSkin
                )
            )
        }
        val userRef = db.collection("users").document(uid)
        return try {
            withTimeout(6_000L) {
                userRef.update(
                    mapOf(
                        "soundEnabled" to soundEnabled,
                        "musicEnabled" to musicEnabled,
                        "hapticsEnabled" to hapticsEnabled,
                        "autoMoveEnabled" to autoMoveEnabled,
                        "equippedBoardSkin" to boardSkin,
                        "equippedDiceSkin" to diceSkin,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            Result.success(Unit)
        } catch (e: Exception) {
            if (isOfflineOrNetworkError(e)) return Result.success(Unit)
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun claimDailyReward(profile: UserProfile): Result<String> {
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction("claimDailyRewardServer")
                .map { it.optString("message", "Daily reward claimed!") }
        }
        val uid = requireUserId()
        val today = todayKey()
        val userRef = db.collection("users").document(uid)
        val lbRef = db.collection("leaderboard").document(uid)
        return try {
            val resultMsg = db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val fresh = snap.toObject(UserProfile::class.java)
                    ?: throw IllegalStateException("Profile not found")
                val lbSnap = tx.get(lbRef)
                if (fresh.lastDailyClaimDayKey == today) {
                    throw IllegalStateException("Today's chest has already been claimed!")
                }
                val nextDay = if (fresh.dailyStreakDay >= 7) 1 else fresh.dailyStreakDay + 1
                val reward = GameCatalog.dailyRewards[(nextDay - 1).coerceIn(0, 6)]
                val newCoins = fresh.coins + reward.coins
                val newDiamonds = fresh.diamonds + reward.diamonds

                tx.update(
                    userRef,
                    mapOf(
                        "coins" to newCoins,
                        "diamonds" to newDiamonds,
                        "dailyStreakDay" to nextDay,
                        "lastDailyClaimDayKey" to today,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (lbSnap.exists()) {
                    tx.update(
                        lbRef,
                        mapOf("coins" to newCoins, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                writeTransactionInTx(tx, uid, "Daily Reward (${reward.title})", "COINS", reward.coins, "DAILY_REWARD")
                writeTransactionInTx(tx, uid, "Daily Bonus Gems", "DIAMONDS", reward.diamonds, "DAILY_REWARD")
                "Claimed +${reward.coins} Coins & +${reward.diamonds} Diamonds!"
            }.await()
            Result.success(resultMsg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException) handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun spinLuckyWheel(
        profile: UserProfile,
        sliceIndex: Int,
        useFreeDailySpin: Boolean
    ): Result<String> {
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "spinLuckyWheelServer",
                mapOf("useFreeDailySpin" to useFreeDailySpin)
            ).map { "Won ${it.optString("label", "Reward")}!" }
        }
        val uid = requireUserId()
        val today = todayKey()
        val slice = GameCatalog.wheelSlices[sliceIndex.coerceIn(0, GameCatalog.wheelSlices.lastIndex)]
        val spinCostDiamonds = if (useFreeDailySpin) 0 else 10
        val userRef = db.collection("users").document(uid)
        val lbRef = db.collection("leaderboard").document(uid)
        return try {
            db.runTransaction { tx ->
                val fresh = tx.get(userRef).toObject(UserProfile::class.java)
                    ?: throw IllegalStateException("Profile not found")
                val lbSnap = tx.get(lbRef)
                if (useFreeDailySpin && fresh.lastWheelSpinDayKey == today) {
                    throw IllegalStateException("Free daily spin already used today.")
                }
                if (!useFreeDailySpin && fresh.diamonds < spinCostDiamonds) {
                    throw IllegalStateException("Not enough Diamonds (10 needed).")
                }
                val newCoins = fresh.coins + slice.coins
                val newDiamonds = (fresh.diamonds - spinCostDiamonds + slice.diamonds).coerceAtLeast(0)
                val updates = mutableMapOf<String, Any>(
                    "coins" to newCoins,
                    "diamonds" to newDiamonds,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (useFreeDailySpin) updates["lastWheelSpinDayKey"] = today
                tx.update(userRef, updates)
                if (lbSnap.exists()) {
                    tx.update(lbRef, mapOf("coins" to newCoins, "updatedAt" to FieldValue.serverTimestamp()))
                }
                if (slice.coins > 0) {
                    writeTransactionInTx(tx, uid, "Lucky Wheel (${slice.label})", "COINS", slice.coins, "LUCKY_WHEEL")
                }
                if (slice.diamonds > 0) {
                    writeTransactionInTx(tx, uid, "Lucky Wheel (${slice.label})", "DIAMONDS", slice.diamonds, "LUCKY_WHEEL")
                }
                if (spinCostDiamonds > 0) {
                    writeTransactionInTx(tx, uid, "Lucky Wheel Extra Spin", "DIAMONDS", -spinCostDiamonds, "LUCKY_WHEEL")
                }
            }.await()
            Result.success("Won ${slice.label}!")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException) handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun purchaseStoreItem(profile: UserProfile, item: StoreItem): Result<String> {
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "purchaseStoreItemServer",
                mapOf("itemId" to item.id)
            ).map { it.optString("message", "Purchase completed!") }
        }
        val uid = requireUserId()
        val userRef = db.collection("users").document(uid)
        val lbRef = db.collection("leaderboard").document(uid)
        return try {
            val resultMessage = db.runTransaction { tx ->
                val fresh = tx.get(userRef).toObject(UserProfile::class.java)
                    ?: throw IllegalStateException("Profile not found")
                val lbSnap = tx.get(lbRef)

                if (item.skinId != null && item.skinId in fresh.unlockedSkins) {
                    val equipUpdates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
                    when (item.skinType) {
                        "DICE" -> equipUpdates["equippedDiceSkin"] = item.skinId
                        "BOARD" -> equipUpdates["equippedBoardSkin"] = item.skinId
                        "FRAME" -> equipUpdates["frameId"] = item.skinId
                    }
                    tx.update(userRef, equipUpdates)
                    if (item.skinType == "FRAME" && lbSnap.exists()) {
                        tx.update(lbRef, mapOf("frameId" to item.skinId, "updatedAt" to FieldValue.serverTimestamp()))
                    }
                    return@runTransaction "Equipped ${item.title}!"
                }

                if (fresh.coins < item.costCoins) throw IllegalStateException("Insufficient Gold Coins!")
                if (fresh.diamonds < item.costDiamonds) throw IllegalStateException("Insufficient Diamonds!")

                val newCoins = (fresh.coins - item.costCoins + item.rewardCoins).coerceAtLeast(0)
                val newDiamonds = (fresh.diamonds - item.costDiamonds + item.rewardDiamonds).coerceAtLeast(0)
                val newSkins = if (item.skinId != null && item.skinId !in fresh.unlockedSkins) {
                    (fresh.unlockedSkins + item.skinId).take(30)
                } else {
                    fresh.unlockedSkins
                }

                val updates = mutableMapOf<String, Any>(
                    "coins" to newCoins,
                    "diamonds" to newDiamonds,
                    "unlockedSkins" to newSkins,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (item.skinId != null) {
                    when (item.skinType) {
                        "DICE" -> updates["equippedDiceSkin"] = item.skinId
                        "BOARD" -> updates["equippedBoardSkin"] = item.skinId
                        "FRAME" -> updates["frameId"] = item.skinId
                    }
                }
                tx.update(userRef, updates)
                if (lbSnap.exists()) {
                    val lbPatch = mutableMapOf<String, Any>(
                        "coins" to newCoins,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (item.skinType == "FRAME" && item.skinId != null) lbPatch["frameId"] = item.skinId
                    tx.update(lbRef, lbPatch)
                }
                if (item.costCoins > 0) {
                    writeTransactionInTx(tx, uid, "Purchased ${item.title}", "COINS", -item.costCoins, "STORE_PURCHASE")
                }
                if (item.costDiamonds > 0) {
                    writeTransactionInTx(tx, uid, "Purchased ${item.title}", "DIAMONDS", -item.costDiamonds, "STORE_PURCHASE")
                }
                if (item.rewardCoins > 0) {
                    writeTransactionInTx(tx, uid, item.title, "COINS", item.rewardCoins, "STORE_PURCHASE")
                }
                if (item.rewardDiamonds > 0) {
                    writeTransactionInTx(tx, uid, item.title, "DIAMONDS", item.rewardDiamonds, "STORE_PURCHASE")
                }
                "Unlocked ${item.title}!"
            }.await()
            Result.success(resultMessage)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException) handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchOutcome(
        profile: UserProfile,
        won: Boolean,
        entryStake: Int,
        potPayout: Int,
        capturesMade: Int,
        modeLabel: String = "Ludo Match"
    ): Result<Unit> {
        val uid = requireUserId()
        val userRef = db.collection("users").document(uid)
        val lbRef = db.collection("leaderboard").document(uid)
        val nowMs = System.currentTimeMillis()
        val netCoinsDelta = if (won) (potPayout - entryStake) else -entryStake
        val xpGain = if (won) 250 else 75
        val matchId = "m_$nowMs"
        val cleanMode = modeLabel.trim().take(32).ifBlank { "Ludo Match" }

        localCache?.saveProfile(uid, profile)

        return try {
            val updated = withTimeout(6_000L) {
                db.runTransaction { tx ->
                    val fresh = tx.get(userRef).toObject(UserProfile::class.java)
                        ?: throw IllegalStateException("Profile not found")
                    val lbSnap = tx.get(lbRef)
                    val newCoins = (fresh.coins + netCoinsDelta).coerceAtLeast(0)
                    val totalXp = fresh.xp + xpGain
                    val newLevel = (1 + totalXp / 500).coerceAtMost(999)
                    val newWins = if (won) fresh.wins + 1 else fresh.wins
                    val newStreak = if (won) fresh.winStreak + 1 else 0

                    tx.update(
                        userRef,
                        mapOf(
                            "coins" to newCoins,
                            "xp" to totalXp,
                            "level" to newLevel,
                            "matchesPlayed" to (fresh.matchesPlayed + 1),
                            "wins" to newWins,
                            "captures" to (fresh.captures + capturesMade),
                            "winStreak" to newStreak,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (lbSnap.exists()) {
                        tx.update(
                            lbRef,
                            mapOf(
                                "coins" to newCoins,
                                "wins" to newWins,
                                "level" to newLevel,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    if (won && potPayout > 0) {
                        writeTransactionInTx(tx, uid, "Ludo Match Victory", "COINS", potPayout - entryStake, "MATCH_WIN")
                    } else if (entryStake > 0) {
                        writeTransactionInTx(tx, uid, "Ludo Match Entry", "COINS", -entryStake, "MATCH_ENTRY")
                    }
                    val histRef = db.collection("users").document(uid)
                        .collection("match_history").document(matchId)
                    tx.set(
                        histRef,
                        mapOf(
                            "userId" to uid,
                            "modeLabel" to cleanMode,
                            "won" to won,
                            "entryStake" to entryStake.coerceAtLeast(0),
                            "netCoins" to netCoinsDelta,
                            "captures" to capturesMade.coerceAtLeast(0),
                            "xpEarned" to xpGain,
                            "offlineRecorded" to false,
                            "playedAtMs" to nowMs,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    fresh.copy(
                        coins = newCoins,
                        xp = totalXp,
                        level = newLevel,
                        matchesPlayed = fresh.matchesPlayed + 1,
                        wins = newWins,
                        captures = fresh.captures + capturesMade,
                        winStreak = newStreak
                    )
                }.await()
            }
            localCache?.saveProfile(uid, updated)
            val newEntry = MatchHistoryEntry(
                id = matchId,
                userId = uid,
                modeLabel = cleanMode,
                won = won,
                entryStake = entryStake.coerceAtLeast(0),
                netCoins = netCoinsDelta,
                captures = capturesMade.coerceAtLeast(0),
                xpEarned = xpGain,
                offlineRecorded = false,
                playedAtMs = nowMs,
                createdAt = Timestamp(nowMs / 1000L, 0)
            )
            localCache?.saveMatchHistory(
                uid,
                (listOf(newEntry) + localCache.loadMatchHistory(uid)).distinctBy { it.id }.take(30)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            if (localCache != null) {
                localCache.recordOfflineMatch(uid, won, entryStake, potPayout, capturesMade, cleanMode)
                return Result.success(Unit)
            }
            Result.failure(e)
        } catch (e: Exception) {
            if (isOfflineOrNetworkError(e) && localCache != null) {
                localCache.recordOfflineMatch(uid, won, entryStake, potPayout, capturesMade, cleanMode)
                return Result.success(Unit)
            }
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendFriendRequestByPlayerCode(
        profile: UserProfile,
        playerCodeInput: String
    ): Result<String> {
        val uid = requireUserId()
        val cleanCode = GuestAccountPolicy.normalizePlayerCodeInput(playerCodeInput)
        if (!GuestAccountPolicy.isValidPlayerCodeFormat(cleanCode)) {
            return Result.failure(IllegalArgumentException("Enter a valid Player ID (e.g. 123G-847291 or PK-849210)."))
        }
        return try {
            val querySnap = db.collection("leaderboard")
                .whereEqualTo("publicEntry", true)
                .whereEqualTo("playerCode", cleanCode)
                .limit(1)
                .get()
                .await()

            val targetDoc = querySnap.documents.firstOrNull()
                ?: return Result.failure(IllegalStateException("No player found with ID $cleanCode"))
            val target = targetDoc.toObject(LeaderboardEntry::class.java)
                ?: return Result.failure(IllegalStateException("Invalid player profile"))

            if (target.userId == uid) {
                return Result.failure(IllegalArgumentException("You cannot send a friend request to yourself."))
            }

            val existingFriend = db.collection("users").document(uid)
                .collection("friends").document(target.userId).get().await()
            if (existingFriend.exists()) {
                return Result.success("${target.displayName} is already your friend!")
            }

            val requestId = "${uid}__${target.userId}"
            val reqRef = db.collection("friend_requests").document(requestId)
            val existingReq = reqRef.get().await()
            if (existingReq.exists()) {
                val status = existingReq.getString("status")
                if (status == "PENDING") {
                    return Result.success("Friend request already sent to ${target.displayName}.")
                }
                reqRef.delete().await()
            }

            reqRef.set(
                mapOf(
                    "fromUid" to uid,
                    "fromPlayerCode" to profile.playerCode,
                    "fromName" to profile.displayName.take(30),
                    "fromAvatarIndex" to profile.avatarIndex.coerceIn(0, 7),
                    "fromLevel" to profile.level.coerceIn(1, 999),
                    "toUid" to target.userId,
                    "toPlayerCode" to target.playerCode,
                    "toName" to target.displayName.take(30),
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success("Friend request sent to ${target.displayName}!")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "friend_requests")
            Result.failure(e)
        }
    }

    suspend fun respondFriendRequest(
        request: FriendRequestEntry,
        myProfile: UserProfile,
        accept: Boolean
    ): Result<String> {
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "respondFriendRequestServer",
                mapOf("requestId" to request.id, "accept" to accept)
            ).map { if (accept) "Accepted ${request.fromName}!" else "Declined request." }
        }
        val uid = requireUserId()
        val requestDocId = request.id.ifBlank { "${request.fromUid}__${request.toUid}" }
        val reqRef = db.collection("friend_requests").document(requestDocId)
        val myFriendRef = db.collection("users").document(uid).collection("friends").document(request.fromUid)
        val senderFriendRef = db.collection("users").document(request.fromUid).collection("friends").document(uid)

        return try {
            db.runTransaction { tx ->
                tx.update(
                    reqRef,
                    mapOf(
                        "status" to if (accept) "ACCEPTED" else "DECLINED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (accept) {
                    tx.set(
                        myFriendRef,
                        mapOf(
                            "userId" to uid,
                            "friendUid" to request.fromUid,
                            "friendPlayerCode" to request.fromPlayerCode,
                            "friendName" to request.fromName.take(30),
                            "friendAvatarIndex" to request.fromAvatarIndex.coerceIn(0, 7),
                            "friendLevel" to request.fromLevel.coerceAtLeast(1),
                            "status" to "ONLINE",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        senderFriendRef,
                        mapOf(
                            "userId" to request.fromUid,
                            "friendUid" to uid,
                            "friendPlayerCode" to myProfile.playerCode,
                            "friendName" to myProfile.displayName.take(30),
                            "friendAvatarIndex" to myProfile.avatarIndex.coerceIn(0, 7),
                            "friendLevel" to myProfile.level.coerceAtLeast(1),
                            "status" to "ONLINE",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(if (accept) "${request.fromName} added to Friends!" else "Request declined.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "friend_requests/$requestDocId")
            Result.failure(e)
        }
    }

    suspend fun removeFriend(friendUid: String): Result<Unit> {
        val uid = requireUserId()
        val ref = db.collection("users").document(uid).collection("friends").document(friendUid)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun sendFriendMatchInvite(
        profile: UserProfile,
        friend: FriendEntry,
        room: MatchRoom
    ): Result<String> {
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "inviteFriendToRoomServer",
                mapOf("toUid" to friend.friendUid, "roomId" to room.id)
            ).map { "Invited ${friend.friendName} to Room ${room.roomCode}!" }
        }
        val uid = requireUserId()
        val inviteRef = db.collection("match_invites").document()
        return try {
            inviteRef.set(
                mapOf(
                    "fromUid" to uid,
                    "fromName" to profile.displayName.take(30),
                    "fromAvatarIndex" to profile.avatarIndex.coerceIn(0, 7),
                    "toUid" to friend.friendUid,
                    "roomId" to room.id,
                    "roomCode" to room.roomCode,
                    "maxPlayers" to room.maxPlayers,
                    "entryStake" to room.entryStake,
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success("Invited ${friend.friendName} to Room ${room.roomCode}!")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, inviteRef.path)
            Result.failure(e)
        }
    }

    suspend fun respondMatchInvite(
        invite: MatchInviteEntry,
        profile: UserProfile,
        accept: Boolean
    ): Result<MatchRoom?> {
        val uid = requireUserId()
        val inviteRef = db.collection("match_invites").document(invite.id)
        return try {
            inviteRef.update(
                mapOf(
                    "status" to if (accept) "ACCEPTED" else "DECLINED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (!accept) return Result.success(null)

            val roomSnap = db.collection("match_rooms").document(invite.roomId).get().await()
            val room = roomSnap.toObject(
                MatchRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Invited room is no longer available."))

            if (uid in room.memberUids) {
                return Result.success(room)
            }
            joinOnlineMatchRoom(room, profile).map { it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, inviteRef.path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationsRead(notifications: List<NotificationEntry>): Result<Unit> {
        val uid = requireUserId()
        return try {
            notifications.filter { it.unread && it.id.isNotBlank() }.forEach { item ->
                db.collection("users").document(uid)
                    .collection("notifications").document(item.id)
                    .update(mapOf("unread" to false))
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/notifications")
            Result.failure(e)
        }
    }

    private suspend fun upsertMatchmakingQueueStatus(
        profile: UserProfile,
        maxPlayers: Int,
        entryStake: Int,
        status: String,
        matchedRoomId: String = ""
    ) {
        val uid = profile.userId
        val queueRef = db.collection("matchmaking_queue").document(uid)
        runCatching {
            if (status == "CANCELLED") {
                queueRef.delete().await()
                return
            }
            val existing = queueRef.get().await()
            if (existing.exists()) {
                queueRef.update(
                    mapOf(
                        "playerCode" to profile.playerCode,
                        "displayName" to profile.displayName.take(30),
                        "avatarIndex" to profile.avatarIndex.coerceIn(0, 7),
                        "maxPlayers" to maxPlayers,
                        "entryStake" to entryStake,
                        "status" to status,
                        "matchedRoomId" to matchedRoomId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                queueRef.set(
                    mapOf(
                        "userId" to uid,
                        "playerCode" to profile.playerCode,
                        "displayName" to profile.displayName.take(30),
                        "avatarIndex" to profile.avatarIndex.coerceIn(0, 7),
                        "maxPlayers" to maxPlayers,
                        "entryStake" to entryStake,
                        "status" to status,
                        "matchedRoomId" to matchedRoomId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun clearMatchmakingQueue() {
        val uid = auth.currentUser?.uid ?: return
        runCatching {
            db.collection("matchmaking_queue").document(uid).delete().await()
        }
    }

    suspend fun createOnlineMatchRoom(
        profile: UserProfile,
        maxPlayers: Int,
        entryStake: Int
    ): Result<MatchRoom> {
        val uid = requireUserId()
        val roomRef = db.collection("match_rooms").document()
        val code = "PK" + ((1000..9999).random())
        val payload = mapOf(
            "roomCode" to code,
            "roomName" to "${profile.displayName.take(20)}'s Match".take(40),
            "hostUid" to uid,
            "status" to "WAITING",
            "visibility" to "PUBLIC",
            "hasPassword" to false,
            "passwordSalt" to "",
            "passwordHash" to "",
            "ruleVariant" to "CLASSIC",
            "locked" to false,
            "maxPlayers" to maxPlayers,
            "entryStake" to entryStake,
            "memberUids" to listOf(uid),
            "playerNames" to listOf(profile.displayName.take(30)),
            "playerAvatars" to listOf(profile.avatarIndex.coerceIn(0, 7)),
            "playerCodes" to listOf(profile.playerCode),
            "playerLevels" to listOf(profile.level.coerceAtLeast(1)),
            "readyUids" to listOf(uid),
            "kickedUids" to emptyList<String>(),
            "closeReason" to "",
            "currentTurnIndex" to 0,
            "lastDiceValue" to 0,
            "consecutiveSixes" to 0,
            "winnerIndex" to -1,
            "boardTokensFlat" to List(16) { -1 },
            "turnNonce" to 0,
            "turnDurationSec" to 15,
            "forfeitedUids" to emptyList<String>(),
            "turnStartedAt" to FieldValue.serverTimestamp(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            roomRef.set(payload).await()
            upsertMatchmakingQueueStatus(profile, maxPlayers, entryStake, "SEARCHING", roomRef.id)
            val created = roomRef.get().await().toObject(
                MatchRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: MatchRoom(
                id = roomRef.id,
                roomCode = code,
                roomName = payload["roomName"] as String,
                hostUid = uid,
                maxPlayers = maxPlayers,
                entryStake = entryStake,
                memberUids = listOf(uid),
                playerNames = listOf(profile.displayName.take(30)),
                playerAvatars = listOf(profile.avatarIndex.coerceIn(0, 7)),
                playerCodes = listOf(profile.playerCode),
                playerLevels = listOf(profile.level.coerceAtLeast(1)),
                readyUids = listOf(uid)
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun createCustomRoom(
        profile: UserProfile,
        roomName: String,
        visibility: String,
        password: String?,
        maxPlayers: Int,
        entryStake: Int,
        ruleVariant: String,
        turnDurationSec: Int,
        myActiveRooms: List<MatchRoom>,
        recentCreationTimestampsMs: List<Long>
    ): Result<MatchRoom> {
        val uid = requireUserId()
        val activeHostedCount = myActiveRooms.count { it.hostUid == uid && (it.status == "WAITING" || it.status == "PLAYING") }
        RoomSecurityPolicy.checkRoomCreationRateLimit(recentCreationTimestampsMs, activeHostedCount)
            .onFailure { return Result.failure(it) }
        if (profile.coins < entryStake) {
            return Result.failure(IllegalStateException("Need $entryStake Coins to create this room."))
        }
        val cleanPwd = password?.trim().orEmpty()
        if (cleanPwd.isNotEmpty() && cleanPwd.length !in RoomSecurityPolicy.MIN_PASSWORD_LENGTH..RoomSecurityPolicy.MAX_PASSWORD_LENGTH) {
            return Result.failure(IllegalArgumentException("Password must be 4–24 characters."))
        }
        val safeVisibility = if (visibility.equals("PRIVATE", ignoreCase = true)) "PRIVATE" else "PUBLIC"
        val safeRule = if (ruleVariant in listOf("CLASSIC", "FAST_SPAWN", "NO_MERCY")) ruleVariant else "CLASSIC"
        val safePlayers = maxPlayers.coerceIn(2, 4)
        val safeTurn = turnDurationSec.coerceIn(10, 30)
        val cleanName = RoomSecurityPolicy.sanitizeRoomName(roomName)

        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "createCustomRoomServer",
                mapOf(
                    "roomName" to cleanName,
                    "visibility" to safeVisibility,
                    "password" to cleanPwd,
                    "maxPlayers" to safePlayers,
                    "entryStake" to entryStake.coerceAtLeast(0),
                    "ruleVariant" to safeRule,
                    "turnDurationSec" to safeTurn
                )
            ).mapCatching { json ->
                val roomId = json.getString("roomId")
                val snap = db.collection("match_rooms").document(roomId).get().await()
                snap.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Created room could not be loaded.")
            }
        }

        val salt = if (cleanPwd.isNotEmpty()) RoomSecurityPolicy.generateSaltHex() else ""
        val hash = if (cleanPwd.isNotEmpty()) RoomSecurityPolicy.hashPassword(cleanPwd, salt) else ""
        val roomRef = db.collection("match_rooms").document()
        val code = "PK" + ((1000..9999).random())
        val payload = mapOf(
            "roomCode" to code,
            "roomName" to cleanName,
            "hostUid" to uid,
            "status" to "WAITING",
            "visibility" to safeVisibility,
            "hasPassword" to (cleanPwd.isNotEmpty()),
            "passwordSalt" to salt,
            "passwordHash" to hash,
            "ruleVariant" to safeRule,
            "locked" to false,
            "maxPlayers" to safePlayers,
            "entryStake" to entryStake.coerceAtLeast(0),
            "memberUids" to listOf(uid),
            "playerNames" to listOf(profile.displayName.take(30)),
            "playerAvatars" to listOf(profile.avatarIndex.coerceIn(0, 7)),
            "playerCodes" to listOf(profile.playerCode),
            "playerLevels" to listOf(profile.level.coerceAtLeast(1)),
            "readyUids" to listOf(uid),
            "kickedUids" to emptyList<String>(),
            "closeReason" to "",
            "currentTurnIndex" to 0,
            "lastDiceValue" to 0,
            "consecutiveSixes" to 0,
            "winnerIndex" to -1,
            "boardTokensFlat" to List(16) { -1 },
            "turnNonce" to 0,
            "turnDurationSec" to safeTurn,
            "forfeitedUids" to emptyList<String>(),
            "turnStartedAt" to FieldValue.serverTimestamp(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            roomRef.set(payload).await()
            val created = roomRef.get().await().toObject(
                MatchRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: MatchRoom(
                id = roomRef.id,
                roomCode = code,
                roomName = cleanName,
                hostUid = uid,
                visibility = safeVisibility,
                hasPassword = cleanPwd.isNotEmpty(),
                ruleVariant = safeRule,
                maxPlayers = safePlayers,
                entryStake = entryStake.coerceAtLeast(0),
                memberUids = listOf(uid),
                playerNames = listOf(profile.displayName.take(30)),
                playerAvatars = listOf(profile.avatarIndex.coerceIn(0, 7)),
                playerCodes = listOf(profile.playerCode),
                playerLevels = listOf(profile.level.coerceAtLeast(1)),
                readyUids = listOf(uid),
                turnDurationSec = safeTurn
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, roomRef.path)
            logRoomErrorAlert("create_room", e.localizedMessage ?: "Room creation failed")
            Result.failure(e)
        }
    }

    suspend fun findOrCreateAutoMatchRoom(
        profile: UserProfile,
        maxPlayers: Int,
        entryStake: Int
    ): Result<MatchRoom> {
        val uid = requireUserId()
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "joinOrAutoMatchServer",
                mapOf("maxPlayers" to maxPlayers, "entryStake" to entryStake)
            ).mapCatching { json ->
                val roomId = json.getString("roomId")
                val snap = db.collection("match_rooms").document(roomId).get().await()
                snap.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Matched room unavailable")
            }
        }
        return try {
            upsertMatchmakingQueueStatus(profile, maxPlayers, entryStake, "SEARCHING")
            val waitingSnap = db.collection("match_rooms")
                .whereEqualTo("status", "WAITING")
                .limit(25)
                .get()
                .await()
            val candidate = waitingSnap.toObjects(
                MatchRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).firstOrNull { room ->
                room.maxPlayers == maxPlayers &&
                    room.entryStake == entryStake &&
                    !room.isPrivateRoom &&
                    !room.hasPassword &&
                    !room.locked &&
                    uid !in room.kickedUids &&
                    room.memberUids.size < room.maxPlayers &&
                    uid !in room.memberUids
            }
            if (candidate != null) {
                joinOnlineMatchRoom(candidate, profile)
            } else {
                createOnlineMatchRoom(profile, maxPlayers, entryStake)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "match_rooms")
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(roomCodeInput: String, profile: UserProfile): Result<MatchRoom> {
        val uid = requireUserId()
        val cleanCode = roomCodeInput.trim().uppercase(Locale.US)
        if (cleanCode.length < 4) {
            return Result.failure(IllegalArgumentException("Enter a valid Room Code (e.g. PK4821)."))
        }
        return try {
            val waitingSnap = db.collection("match_rooms")
                .whereEqualTo("status", "WAITING")
                .limit(30)
                .get()
                .await()
            val match = waitingSnap.toObjects(
                MatchRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).firstOrNull { it.roomCode.equals(cleanCode, ignoreCase = true) }

            if (match != null) {
                return joinOnlineMatchRoom(match, profile)
            }

            // Reconnection by Room Code for rooms this player already belongs to
            val mySnap = db.collection("match_rooms")
                .whereArrayContains("memberUids", uid)
                .limit(10)
                .get()
                .await()
            val reconnect = mySnap.toObjects(
                MatchRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).firstOrNull {
                it.roomCode.equals(cleanCode, ignoreCase = true) &&
                    it.status != "FINISHED" &&
                    it.status != "CLOSED" &&
                    uid !in it.forfeitedUids
            } ?: return Result.failure(IllegalStateException("Room $cleanCode not found or already finished."))

            Result.success(reconnect)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "match_rooms")
            Result.failure(e)
        }
    }

    suspend fun joinCustomRoomByCode(
        codeOrLinkInput: String,
        passwordInput: String?,
        profile: UserProfile,
        myOtherActiveRoomCode: String?
    ): Result<MatchRoom> {
        val uid = requireUserId()
        val extracted = RoomSecurityPolicy.extractRoomCodeFromDeepLink(codeOrLinkInput)
            ?: return Result.failure(IllegalArgumentException("Enter a valid Room ID or invite link (e.g. PK4821)."))

        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "joinRoomByCodeServer",
                mapOf(
                    "roomCode" to extracted,
                    "password" to passwordInput.orEmpty()
                )
            ).mapCatching { json ->
                val roomId = json.getString("roomId")
                val snap = db.collection("match_rooms").document(roomId).get().await()
                snap.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Joined room could not be loaded.")
            }
        }

        return try {
            val mySnap = db.collection("match_rooms")
                .whereArrayContains("memberUids", uid)
                .limit(10)
                .get()
                .await()
            val existingMemberRoom = mySnap.toObjects(
                MatchRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).firstOrNull { it.roomCode.equals(extracted, ignoreCase = true) && it.status !in listOf("FINISHED", "CLOSED") }

            if (existingMemberRoom != null) {
                RoomSecurityPolicy.validateJoinEligibility(existingMemberRoom, uid, profile.coins, passwordInput, null)
                    .onFailure { return Result.failure(it) }
                return Result.success(existingMemberRoom)
            }

            val waitingSnap = db.collection("match_rooms")
                .whereEqualTo("roomCode", extracted)
                .limit(10)
                .get()
                .await()
            val candidate = waitingSnap.toObjects(
                MatchRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).firstOrNull { it.status == "WAITING" }
                ?: waitingSnap.toObjects(
                    MatchRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).firstOrNull()
                ?: return Result.failure(IllegalStateException("No active room found with ID $extracted."))

            joinCustomLobbyRoom(candidate, passwordInput, profile, myOtherActiveRoomCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "match_rooms")
            logRoomErrorAlert("join_room_by_code", e.localizedMessage ?: "Failed to join $extracted")
            Result.failure(e)
        }
    }

    suspend fun joinCustomLobbyRoom(
        room: MatchRoom,
        passwordInput: String?,
        profile: UserProfile,
        myOtherActiveRoomCode: String?
    ): Result<MatchRoom> {
        val uid = requireUserId()
        val ref = db.collection("match_rooms").document(room.id)
        return try {
            val updated = db.runTransaction { tx ->
                val freshSnap = tx.get(ref)
                val fresh = freshSnap.toObject(
                    MatchRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Room no longer exists.")

                val otherActive = if (myOtherActiveRoomCode.equals(fresh.roomCode, ignoreCase = true)) null else myOtherActiveRoomCode
                RoomSecurityPolicy.validateJoinEligibility(
                    room = fresh,
                    uid = uid,
                    userCoins = profile.coins,
                    passwordInput = passwordInput,
                    myOtherActiveRoomCode = otherActive
                ).getOrThrow()

                if (uid in fresh.memberUids) return@runTransaction fresh

                val newMembers = fresh.memberUids + uid
                val newNames = fresh.playerNames + profile.displayName.take(30)
                val newAvatars = fresh.playerAvatars + profile.avatarIndex.coerceIn(0, 7)
                val newCodes = (fresh.playerCodes + profile.playerCode).take(4)
                val newLevels = (fresh.playerLevels + profile.level.coerceAtLeast(1)).take(4)

                tx.update(
                    ref,
                    mapOf(
                        "memberUids" to newMembers,
                        "playerNames" to newNames,
                        "playerAvatars" to newAvatars,
                        "playerCodes" to newCodes,
                        "playerLevels" to newLevels,
                        "turnStartedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                fresh.copy(
                    memberUids = newMembers,
                    playerNames = newNames,
                    playerAvatars = newAvatars,
                    playerCodes = newCodes,
                    playerLevels = newLevels
                )
            }.await()
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException && e !is IllegalArgumentException) {
                handleFirestoreError(e, OperationType.UPDATE, ref.path)
                logRoomErrorAlert("join_lobby", e.localizedMessage ?: "Join lobby failed")
            }
            Result.failure(e)
        }
    }

    suspend fun quickJoinPublicRoom(
        profile: UserProfile,
        myOtherActiveRoomCode: String?
    ): Result<MatchRoom> {
        val uid = requireUserId()
        if (!myOtherActiveRoomCode.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Leave active room ($myOtherActiveRoomCode) before quick joining."))
        }
        return try {
            val waitingSnap = db.collection("match_rooms")
                .whereEqualTo("status", "WAITING")
                .limit(30)
                .get()
                .await()
            val candidate = waitingSnap.toObjects(
                MatchRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).firstOrNull { room ->
                !room.isPrivateRoom &&
                    !room.hasPassword &&
                    !room.locked &&
                    uid !in room.kickedUids &&
                    uid !in room.memberUids &&
                    room.memberUids.size < room.maxPlayers &&
                    profile.coins >= room.entryStake
            }
            if (candidate != null) {
                joinCustomLobbyRoom(candidate, null, profile, myOtherActiveRoomCode)
            } else {
                createCustomRoom(
                    profile = profile,
                    roomName = "${profile.displayName.take(18)}'s Public Room",
                    visibility = "PUBLIC",
                    password = null,
                    maxPlayers = 4,
                    entryStake = 500,
                    ruleVariant = "CLASSIC",
                    turnDurationSec = 15,
                    myActiveRooms = emptyList(),
                    recentCreationTimestampsMs = emptyList()
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "match_rooms")
            Result.failure(e)
        }
    }

    suspend fun toggleRoomReady(roomId: String): Result<Boolean> {
        val uid = requireUserId()
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "updateRoomLobbyServer",
                mapOf("roomId" to roomId, "action" to "TOGGLE_READY")
            ).map { it.optBoolean("ready", true) }
        }
        val ref = db.collection("match_rooms").document(roomId)
        return try {
            val isReadyNow = db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(MatchRoom::class.java)
                    ?: throw IllegalStateException("Room not found.")
                if (fresh.status != "WAITING") throw IllegalStateException("Room is no longer in lobby.")
                if (uid !in fresh.memberUids) throw IllegalStateException("You are not seated in this room.")
                val currentlyReady = uid in fresh.readyUids
                val nextReady = if (currentlyReady) fresh.readyUids - uid else (fresh.readyUids + uid).distinct()
                tx.update(
                    ref,
                    mapOf(
                        "readyUids" to nextReady,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                !currentlyReady
            }.await()
            Result.success(isReadyNow)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException) handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomLobbySettings(
        roomId: String,
        roomName: String,
        visibility: String,
        maxPlayers: Int,
        entryStake: Int,
        ruleVariant: String,
        turnDurationSec: Int
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanName = RoomSecurityPolicy.sanitizeRoomName(roomName)
        val safeVisibility = if (visibility.equals("PRIVATE", ignoreCase = true)) "PRIVATE" else "PUBLIC"
        val safeRule = if (ruleVariant in listOf("CLASSIC", "FAST_SPAWN", "NO_MERCY")) ruleVariant else "CLASSIC"
        val safePlayers = maxPlayers.coerceIn(2, 4)
        val safeTurn = turnDurationSec.coerceIn(10, 30)
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "updateRoomLobbyServer",
                mapOf(
                    "roomId" to roomId,
                    "action" to "UPDATE_SETTINGS",
                    "roomName" to cleanName,
                    "visibility" to safeVisibility,
                    "maxPlayers" to safePlayers,
                    "entryStake" to entryStake.coerceAtLeast(0),
                    "ruleVariant" to safeRule,
                    "turnDurationSec" to safeTurn
                )
            ).map { Unit }
        }
        val ref = db.collection("match_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(MatchRoom::class.java)
                    ?: throw IllegalStateException("Room not found.")
                if (fresh.hostUid != uid) throw IllegalStateException("Only the Room Host can edit settings.")
                if (fresh.status != "WAITING") throw IllegalStateException("Cannot edit settings once match starts.")
                if (safePlayers < fresh.memberUids.size) {
                    throw IllegalStateException("Cannot shrink seats below ${fresh.memberUids.size} seated players.")
                }
                tx.update(
                    ref,
                    mapOf(
                        "roomName" to cleanName,
                        "visibility" to safeVisibility,
                        "maxPlayers" to safePlayers,
                        "entryStake" to entryStake.coerceAtLeast(0),
                        "ruleVariant" to safeRule,
                        "turnDurationSec" to safeTurn,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException) handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun setRoomLocked(roomId: String, locked: Boolean): Result<Unit> {
        val uid = requireUserId()
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "updateRoomLobbyServer",
                mapOf("roomId" to roomId, "action" to "SET_LOCK", "locked" to locked)
            ).map { Unit }
        }
        val ref = db.collection("match_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(MatchRoom::class.java)
                    ?: throw IllegalStateException("Room not found.")
                if (fresh.hostUid != uid) throw IllegalStateException("Only the Room Host can lock/unlock.")
                if (fresh.status != "WAITING") throw IllegalStateException("Only WAITING lobbies can be locked.")
                tx.update(
                    ref,
                    mapOf(
                        "locked" to locked,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException) handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun kickRoomPlayer(roomId: String, targetUid: String): Result<Unit> {
        val uid = requireUserId()
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "updateRoomLobbyServer",
                mapOf("roomId" to roomId, "action" to "KICK", "targetUid" to targetUid)
            ).map { Unit }
        }
        val ref = db.collection("match_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(MatchRoom::class.java)
                    ?: throw IllegalStateException("Room not found.")
                if (fresh.hostUid != uid) throw IllegalStateException("Only the Room Host can kick players.")
                if (fresh.status != "WAITING") throw IllegalStateException("Cannot kick after match starts.")
                if (targetUid == uid) throw IllegalStateException("Host cannot kick themselves.")
                val idx = fresh.memberUids.indexOf(targetUid)
                if (idx < 0) throw IllegalStateException("Player already left the lobby.")
                tx.update(
                    ref,
                    mapOf(
                        "memberUids" to fresh.memberUids.filterIndexed { i, _ -> i != idx },
                        "playerNames" to fresh.playerNames.filterIndexed { i, _ -> i != idx },
                        "playerAvatars" to fresh.playerAvatars.filterIndexed { i, _ -> i != idx },
                        "playerCodes" to fresh.playerCodes.filterIndexed { i, _ -> i != idx },
                        "playerLevels" to fresh.playerLevels.filterIndexed { i, _ -> i != idx },
                        "readyUids" to fresh.readyUids.filterNot { it == targetUid },
                        "kickedUids" to (fresh.kickedUids + targetUid).distinct().take(20),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException) handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun transferRoomHost(roomId: String, targetUid: String): Result<Unit> {
        val uid = requireUserId()
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "updateRoomLobbyServer",
                mapOf("roomId" to roomId, "action" to "TRANSFER_HOST", "targetUid" to targetUid)
            ).map { Unit }
        }
        val ref = db.collection("match_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(MatchRoom::class.java)
                    ?: throw IllegalStateException("Room not found.")
                if (fresh.hostUid != uid) throw IllegalStateException("Only the current Host can transfer ownership.")
                if (targetUid !in fresh.memberUids) throw IllegalStateException("Selected player is not in the room.")
                tx.update(
                    ref,
                    mapOf(
                        "hostUid" to targetUid,
                        "readyUids" to (fresh.readyUids + targetUid).distinct(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException) handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun closeWaitingRoom(roomId: String, reason: String = "Closed by Host"): Result<Unit> {
        val uid = requireUserId()
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "updateRoomLobbyServer",
                mapOf("roomId" to roomId, "action" to "CLOSE_ROOM", "reason" to reason)
            ).map { Unit }
        }
        val ref = db.collection("match_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(MatchRoom::class.java)
                    ?: return@runTransaction
                if (fresh.hostUid != uid) throw IllegalStateException("Only the Room Host can close this room.")
                if (fresh.status != "WAITING") throw IllegalStateException("Only WAITING rooms can be closed here.")
                tx.update(
                    ref,
                    mapOf(
                        "status" to "CLOSED",
                        "locked" to true,
                        "closeReason" to reason.take(160),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            clearMatchmakingQueue()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException) handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun sendRoomChatMessage(
        roomId: String,
        profile: UserProfile,
        rawText: String,
        messageType: String = "TEXT"
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanText = RoomSecurityPolicy.moderateChatMessage(rawText)
            .getOrElse { return Result.failure(it) }
        val safeType = if (messageType in listOf("TEXT", "QUICK", "EMOJI", "SYSTEM")) messageType else "TEXT"

        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "sendRoomChatServer",
                mapOf("roomId" to roomId, "text" to cleanText, "messageType" to safeType)
            ).map { Unit }
        }

        val msgRef = db.collection("match_rooms").document(roomId)
            .collection("messages").document()
        return try {
            msgRef.set(
                mapOf(
                    "roomId" to roomId,
                    "senderUid" to uid,
                    "senderName" to profile.displayName.take(30),
                    "senderAvatarIndex" to profile.avatarIndex.coerceIn(0, 7),
                    "senderPlayerCode" to profile.playerCode,
                    "text" to cleanText,
                    "messageType" to safeType,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun joinOnlineMatchRoom(room: MatchRoom, profile: UserProfile): Result<MatchRoom> {
        val uid = requireUserId()
        val ref = db.collection("match_rooms").document(room.id)
        return try {
            val updatedRoom = db.runTransaction { tx ->
                val freshSnap = tx.get(ref)
                val fresh = freshSnap.toObject(
                    MatchRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Room no longer exists.")

                if (uid in fresh.memberUids) return@runTransaction fresh
                if (fresh.status != "WAITING") throw IllegalStateException("Match already started.")
                if (fresh.locked) throw IllegalStateException("Room is locked by Host.")
                if (uid in fresh.kickedUids) throw IllegalStateException("You were removed from this room.")
                if (fresh.memberUids.size >= fresh.maxPlayers) throw IllegalStateException("Room is already full.")

                val newMembers = fresh.memberUids + uid
                val newNames = fresh.playerNames + profile.displayName.take(30)
                val newAvatars = fresh.playerAvatars + profile.avatarIndex.coerceIn(0, 7)
                val newCodes = (fresh.playerCodes + profile.playerCode).take(4)
                val newLevels = (fresh.playerLevels + profile.level.coerceAtLeast(1)).take(4)
                val newStatus = if (newMembers.size >= fresh.maxPlayers) "PLAYING" else "WAITING"

                tx.update(
                    ref,
                    mapOf(
                        "memberUids" to newMembers,
                        "playerNames" to newNames,
                        "playerAvatars" to newAvatars,
                        "playerCodes" to newCodes,
                        "playerLevels" to newLevels,
                        "status" to newStatus,
                        "turnStartedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                fresh.copy(
                    memberUids = newMembers,
                    playerNames = newNames,
                    playerAvatars = newAvatars,
                    playerCodes = newCodes,
                    playerLevels = newLevels,
                    status = newStatus
                )
            }.await()
            upsertMatchmakingQueueStatus(
                profile = profile,
                maxPlayers = updatedRoom.maxPlayers,
                entryStake = updatedRoom.entryStake,
                status = if (updatedRoom.status == "PLAYING") "MATCHED" else "SEARCHING",
                matchedRoomId = updatedRoom.id
            )
            Result.success(updatedRoom)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException) handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun startOnlineMatchNow(roomId: String): Result<Unit> {
        val uid = requireUserId()
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "updateRoomLobbyServer",
                mapOf("roomId" to roomId, "action" to "START_GAME")
            ).map { Unit }
        }
        val ref = db.collection("match_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(MatchRoom::class.java)
                    ?: throw IllegalStateException("Room not found.")
                if (fresh.hostUid != uid) throw IllegalStateException("Only the Room Host can start the match.")
                if (fresh.memberUids.size < 2) throw IllegalStateException("At least 2 players required to start.")
                tx.update(
                    ref,
                    mapOf(
                        "status" to "PLAYING",
                        "turnStartedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException) handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun syncOnlineDiceRoll(
        roomId: String,
        diceValue: Int,
        currentTurnIndex: Int,
        consecutiveSixes: Int,
        nextNonce: Int,
        resetTimer: Boolean,
        diceHistory: List<Int> = emptyList()
    ): Result<Unit> {
        requireUserId()
        val ref = db.collection("match_rooms").document(roomId)
        return try {
            val payload = mutableMapOf<String, Any>(
                "lastDiceValue" to diceValue.coerceIn(1, 6),
                "currentTurnIndex" to currentTurnIndex.coerceIn(0, 3),
                "consecutiveSixes" to consecutiveSixes.coerceIn(0, 3),
                "turnNonce" to nextNonce,
                "diceHistory" to diceHistory.takeLast(30),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (resetTimer) {
                payload["turnStartedAt"] = FieldValue.serverTimestamp()
            }
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun syncOnlineMatchMove(
        roomId: String,
        status: String,
        currentTurnIndex: Int,
        lastDiceValue: Int,
        consecutiveSixes: Int,
        winnerIndex: Int,
        boardTokensFlat: List<Int>,
        nextNonce: Int,
        diceHistory: List<Int> = emptyList()
    ): Result<Unit> {
        requireUserId()
        val ref = db.collection("match_rooms").document(roomId)
        return try {
            ref.update(
                mapOf(
                    "status" to status,
                    "currentTurnIndex" to currentTurnIndex,
                    "lastDiceValue" to lastDiceValue,
                    "consecutiveSixes" to consecutiveSixes,
                    "winnerIndex" to winnerIndex,
                    "boardTokensFlat" to boardTokensFlat,
                    "diceHistory" to diceHistory.takeLast(30),
                    "turnNonce" to nextNonce,
                    "turnStartedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun leaveOnlineMatchRoom(roomId: String): Result<Unit> {
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "leaveMatchRoomServer",
                mapOf("roomId" to roomId)
            ).map { Unit }
        }
        val uid = requireUserId()
        val ref = db.collection("match_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) return@runTransaction
                val room = snap.toObject(MatchRoom::class.java) ?: return@runTransaction
                if (uid !in room.memberUids || room.status == "FINISHED") return@runTransaction

                if (room.status == "WAITING") {
                    if (room.hostUid == uid && room.memberUids.size <= 1) {
                        tx.delete(ref)
                    } else if (room.hostUid != uid) {
                        val removeIdx = room.memberUids.indexOf(uid)
                        if (removeIdx >= 0) {
                            val nextMembers = room.memberUids.filterIndexed { i, _ -> i != removeIdx }
                            val nextNames = room.playerNames.filterIndexed { i, _ -> i != removeIdx }
                            val nextAvatars = room.playerAvatars.filterIndexed { i, _ -> i != removeIdx }
                            val nextCodes = room.playerCodes.filterIndexed { i, _ -> i != removeIdx }
                            val nextLevels = room.playerLevels.filterIndexed { i, _ -> i != removeIdx }
                            val nextReady = room.readyUids.filterNot { it == uid }
                            tx.update(
                                ref,
                                mapOf(
                                    "memberUids" to nextMembers,
                                    "playerNames" to nextNames,
                                    "playerAvatars" to nextAvatars,
                                    "playerCodes" to nextCodes,
                                    "playerLevels" to nextLevels,
                                    "readyUids" to nextReady,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    } else {
                        tx.update(
                            ref,
                            mapOf(
                                "status" to "CLOSED",
                                "locked" to true,
                                "closeReason" to "Closed by Host",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    return@runTransaction
                }

                val nextForfeited = (room.forfeitedUids + uid).distinct().take(4)
                val seatMapping = when (room.maxPlayers) {
                    2 -> listOf(0, 2)
                    3 -> listOf(0, 1, 2)
                    else -> listOf(0, 1, 2, 3)
                }
                val players = PlayerColor.entries.map { color ->
                    val seat = color.seatIndex
                    val mIdx = seatMapping.indexOf(seat)
                    val memberUid = room.memberUids.getOrNull(mIdx)
                    val active = memberUid != null && memberUid !in nextForfeited
                    MatchPlayer(
                        seatIndex = seat,
                        color = color,
                        uid = memberUid.orEmpty(),
                        displayName = room.playerNames.getOrNull(mIdx) ?: "Player",
                        avatarIndex = room.playerAvatars.getOrNull(mIdx) ?: seat,
                        isBot = false,
                        isActiveSeat = active
                    )
                }
                val activeSeats = players.filter { it.isActiveSeat }
                val tokens = List(4) { s -> List(4) { t -> room.boardTokensFlat.getOrElse(s * 4 + t) { -1 } } }
                val mySeat = players.firstOrNull { it.uid == uid }?.seatIndex

                if (activeSeats.size <= 1) {
                    val remainingWinner = activeSeats.firstOrNull()?.seatIndex ?: -1
                    tx.update(
                        ref,
                        mapOf(
                            "forfeitedUids" to nextForfeited,
                            "status" to "FINISHED",
                            "winnerIndex" to remainingWinner,
                            "turnNonce" to room.turnNonce + 1,
                            "turnStartedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val nextTurn = if (mySeat == room.currentTurnIndex) {
                        LudoGameEngine.nextActiveTurnSeat(players, tokens, room.currentTurnIndex)
                    } else {
                        room.currentTurnIndex
                    }
                    tx.update(
                        ref,
                        mapOf(
                            "forfeitedUids" to nextForfeited,
                            "currentTurnIndex" to nextTurn,
                            "turnNonce" to room.turnNonce + 1,
                            "turnStartedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            clearMatchmakingQueue()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun cancelWaitingRoom(roomId: String): Result<Unit> {
        requireUserId()
        val ref = db.collection("match_rooms").document(roomId)
        return try {
            ref.delete().await()
            clearMatchmakingQueue()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    // --- AGPS Voice Chat Rooms ---

    fun observeLiveVoiceRooms(): Flow<List<VoiceRoom>> = flow {
        val uid = requireUserId()
        val path = "voice_rooms"
        emitAll(
            db.collection("voice_rooms")
                .whereEqualTo("status", "LIVE")
                .limit(40)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        VoiceRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { room ->
                        uid !in room.kickedUids
                    }.sortedWith(
                        compareByDescending<VoiceRoom> { it.activeSpeakerCount }
                            .thenByDescending { it.memberUids.size }
                            .thenByDescending { it.totalGiftsValue }
                            .thenByDescending { it.updatedAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    emit(emptyList())
                }
        )
    }

    fun observeVoiceRoom(roomId: String): Flow<VoiceRoom?> = flow {
        val uid = requireUserId()
        val path = "voice_rooms/$roomId"
        emitAll(
            db.collection("voice_rooms").document(roomId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            VoiceRoom::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeVoiceRoomMessages(roomId: String): Flow<List<VoiceRoomMessage>> = flow {
        val uid = requireUserId()
        val path = "voice_rooms/$roomId/messages"
        emitAll(
            db.collection("voice_rooms").document(roomId)
                .collection("messages")
                .limit(80)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        VoiceRoomMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    emit(emptyList())
                }
        )
    }

    fun observeVoiceRoomGifts(roomId: String): Flow<List<VoiceRoomGiftRecord>> = flow {
        val uid = requireUserId()
        val path = "voice_rooms/$roomId/gifts"
        emitAll(
            db.collection("voice_rooms").document(roomId)
                .collection("gifts")
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        VoiceRoomGiftRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    emit(emptyList())
                }
        )
    }

    suspend fun createVoiceRoom(
        profile: UserProfile,
        roomName: String,
        announcement: String,
        welcomeMessage: String,
        category: String,
        visibility: String,
        password: String?,
        seatCount: Int
    ): Result<VoiceRoom> {
        val uid = requireUserId()
        val cleanPwd = password?.trim().orEmpty()
        if (cleanPwd.isNotEmpty() && cleanPwd.length !in RoomSecurityPolicy.MIN_PASSWORD_LENGTH..RoomSecurityPolicy.MAX_PASSWORD_LENGTH) {
            return Result.failure(IllegalArgumentException("Password must be 4–24 characters."))
        }
        val cleanName = AgpsPolicy.sanitizeRoomName(roomName)
        val cleanAnnouncement = AgpsPolicy.sanitizeAnnouncement(announcement)
        val cleanWelcome = AgpsPolicy.sanitizeWelcomeMessage(welcomeMessage)
        val safeCategory = AgpsPolicy.sanitizeCategory(category)
        val safeVisibility = if (visibility.equals("PRIVATE", ignoreCase = true)) "PRIVATE" else "PUBLIC"
        val safeSeats = seatCount.coerceIn(AgpsPolicy.MIN_SEAT_COUNT, AgpsPolicy.MAX_SEAT_COUNT)
        val salt = if (cleanPwd.isNotEmpty()) RoomSecurityPolicy.generateSaltHex() else ""
        val hash = if (cleanPwd.isNotEmpty()) RoomSecurityPolicy.hashPassword(cleanPwd, salt) else ""

        val seatUids = MutableList(safeSeats) { if (it == 0) uid else "" }
        val seatNames = MutableList(safeSeats) { if (it == 0) profile.displayName.take(30).ifBlank { "Host" } else "" }
        val seatAvatars = MutableList(safeSeats) { if (it == 0) profile.avatarIndex.coerceIn(0, 7) else 0 }
        val seatLevels = MutableList(safeSeats) { if (it == 0) profile.level.coerceIn(1, 999) else 1 }
        val seatCodes = MutableList(safeSeats) { if (it == 0) profile.playerCode.take(16).ifBlank { "PK-100000" } else "" }
        val seatMutedSelf = MutableList(safeSeats) { false }
        val seatMutedByOwner = MutableList(safeSeats) { false }
        val seatLocked = MutableList(safeSeats) { false }

        val roomRef = db.collection("voice_rooms").document()
        val code = "VP" + ((1000..9999).random())
        val payload = mapOf(
            "roomCode" to code,
            "roomName" to cleanName,
            "announcement" to cleanAnnouncement,
            "welcomeMessage" to cleanWelcome,
            "category" to safeCategory,
            "ownerUid" to uid,
            "ownerName" to profile.displayName.take(30).ifBlank { "Host" },
            "ownerAvatarIndex" to profile.avatarIndex.coerceIn(0, 7),
            "ownerPlayerCode" to profile.playerCode.take(16).ifBlank { "PK-100000" },
            "ownerLevel" to profile.level.coerceIn(1, 999),
            "visibility" to safeVisibility,
            "hasPassword" to (cleanPwd.isNotEmpty()),
            "passwordSalt" to salt,
            "passwordHash" to hash,
            "status" to "LIVE",
            "seatCount" to safeSeats,
            "seatUids" to seatUids,
            "seatNames" to seatNames,
            "seatAvatars" to seatAvatars,
            "seatLevels" to seatLevels,
            "seatCodes" to seatCodes,
            "seatMutedSelf" to seatMutedSelf,
            "seatMutedByOwner" to seatMutedByOwner,
            "seatLocked" to seatLocked,
            "memberUids" to listOf(uid),
            "kickedUids" to emptyList<String>(),
            "activeSpeakerCount" to 1,
            "totalGiftsValue" to 0,
            "closeReason" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            roomRef.set(payload).await()
            val msgRef = roomRef.collection("messages").document()
            runCatching {
                msgRef.set(
                    mapOf(
                        "roomId" to roomRef.id,
                        "senderUid" to uid,
                        "senderName" to profile.displayName.take(30).ifBlank { "Host" },
                        "senderAvatarIndex" to profile.avatarIndex.coerceIn(0, 7),
                        "senderPlayerCode" to profile.playerCode.take(16).ifBlank { "PK-100000" },
                        "text" to cleanWelcome.take(AgpsPolicy.MAX_MESSAGE_LENGTH),
                        "messageType" to "WELCOME",
                        "giftId" to "",
                        "giftAmount" to 0,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val created = roomRef.get().await().toObject(
                VoiceRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: VoiceRoom(
                id = roomRef.id,
                roomCode = code,
                roomName = cleanName,
                announcement = cleanAnnouncement,
                welcomeMessage = cleanWelcome,
                category = safeCategory,
                ownerUid = uid,
                ownerName = profile.displayName.take(30),
                ownerAvatarIndex = profile.avatarIndex.coerceIn(0, 7),
                ownerPlayerCode = profile.playerCode,
                ownerLevel = profile.level.coerceIn(1, 999),
                visibility = safeVisibility,
                hasPassword = cleanPwd.isNotEmpty(),
                seatCount = safeSeats,
                seatUids = seatUids,
                seatNames = seatNames,
                seatAvatars = seatAvatars,
                seatLevels = seatLevels,
                seatCodes = seatCodes,
                seatMutedSelf = seatMutedSelf,
                seatMutedByOwner = seatMutedByOwner,
                seatLocked = seatLocked,
                memberUids = listOf(uid),
                activeSpeakerCount = 1
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun joinVoiceRoom(
        room: VoiceRoom,
        passwordInput: String?,
        profile: UserProfile
    ): Result<VoiceRoom> {
        val uid = requireUserId()
        val ref = db.collection("voice_rooms").document(room.id)
        return try {
            var justJoined = false
            val updated = db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(
                    VoiceRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Voice room no longer exists.")
                AgpsPolicy.validateRoomJoin(fresh, uid, passwordInput).getOrThrow()
                if (uid in fresh.memberUids) return@runTransaction fresh
                justJoined = true
                val nextMembers = (fresh.memberUids + uid).distinct().take(AgpsPolicy.MAX_MEMBERS)
                tx.update(
                    ref,
                    mapOf(
                        "memberUids" to nextMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                fresh.copy(memberUids = nextMembers)
            }.await()
            if (justJoined) {
                runCatching {
                    db.collection("voice_rooms").document(updated.id).collection("messages").document().set(
                        mapOf(
                            "roomId" to updated.id,
                            "senderUid" to uid,
                            "senderName" to profile.displayName.take(30).ifBlank { "Player" },
                            "senderAvatarIndex" to profile.avatarIndex.coerceIn(0, 7),
                            "senderPlayerCode" to profile.playerCode.take(16).ifBlank { "PK-100000" },
                            "text" to "${profile.displayName.take(24)} entered the voice lounge 🎙️",
                            "messageType" to "SYSTEM",
                            "giftId" to "",
                            "giftAmount" to 0,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException && e !is IllegalArgumentException) {
                handleFirestoreError(e, OperationType.UPDATE, ref.path)
            }
            Result.failure(e)
        }
    }

    suspend fun joinVoiceRoomByCodeOrLink(
        codeOrLinkInput: String,
        passwordInput: String?,
        profile: UserProfile
    ): Result<VoiceRoom> {
        requireUserId()
        val code = AgpsPolicy.extractVoiceRoomCode(codeOrLinkInput)
            ?: return Result.failure(IllegalArgumentException("Enter a valid Voice Room ID or invite link (e.g. VP4821)."))
        return try {
            val snap = db.collection("voice_rooms")
                .whereEqualTo("roomCode", code)
                .limit(5)
                .get()
                .await()
            val candidate = snap.toObjects(
                VoiceRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).firstOrNull { it.status == "LIVE" }
                ?: return Result.failure(IllegalStateException("No live voice room found with code $code."))
            joinVoiceRoom(candidate, passwordInput, profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "voice_rooms")
            Result.failure(e)
        }
    }

    suspend fun leaveVoiceRoom(roomId: String): Result<Unit> {
        val uid = requireUserId()
        val ref = db.collection("voice_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) return@runTransaction
                val room = snap.toObject(VoiceRoom::class.java) ?: return@runTransaction
                if (room.status == "CLOSED") return@runTransaction

                val seatCleaned = AgpsPolicy.applyLeaveSeat(room, uid)
                val remainingMembers = room.memberUids.filterNot { it == uid }

                if (room.ownerUid == uid) {
                    if (remainingMembers.isEmpty()) {
                        tx.update(
                            ref,
                            mapOf(
                                "seatUids" to seatCleaned.seatUids,
                                "seatNames" to seatCleaned.seatNames,
                                "seatAvatars" to seatCleaned.seatAvatars,
                                "seatLevels" to seatCleaned.seatLevels,
                                "seatCodes" to seatCleaned.seatCodes,
                                "seatMutedSelf" to seatCleaned.seatMutedSelf,
                                "seatMutedByOwner" to seatCleaned.seatMutedByOwner,
                                "memberUids" to emptyList<String>(),
                                "activeSpeakerCount" to 0,
                                "status" to "CLOSED",
                                "closeReason" to "Room ended by Host",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        val nextSeatedIdx = seatCleaned.seatUids.indexOfFirst { it.isNotBlank() && it != uid }
                        val nextOwnerUid = if (nextSeatedIdx >= 0) seatCleaned.seatUids[nextSeatedIdx] else remainingMembers.first()
                        val nextOwnerName = if (nextSeatedIdx >= 0) seatCleaned.seatNames[nextSeatedIdx].ifBlank { "Host" } else "Member"
                        val nextOwnerAvatar = if (nextSeatedIdx >= 0) seatCleaned.seatAvatars[nextSeatedIdx] else 0
                        val nextOwnerLevel = if (nextSeatedIdx >= 0) seatCleaned.seatLevels[nextSeatedIdx] else 1
                        val nextOwnerCode = if (nextSeatedIdx >= 0) seatCleaned.seatCodes[nextSeatedIdx].ifBlank { "PK-100000" } else "PK-100000"
                        tx.update(
                            ref,
                            mapOf(
                                "seatUids" to seatCleaned.seatUids,
                                "seatNames" to seatCleaned.seatNames,
                                "seatAvatars" to seatCleaned.seatAvatars,
                                "seatLevels" to seatCleaned.seatLevels,
                                "seatCodes" to seatCleaned.seatCodes,
                                "seatMutedSelf" to seatCleaned.seatMutedSelf,
                                "seatMutedByOwner" to seatCleaned.seatMutedByOwner,
                                "memberUids" to remainingMembers,
                                "activeSpeakerCount" to seatCleaned.activeSpeakerCount,
                                "ownerUid" to nextOwnerUid,
                                "ownerName" to nextOwnerName,
                                "ownerAvatarIndex" to nextOwnerAvatar,
                                "ownerLevel" to nextOwnerLevel,
                                "ownerPlayerCode" to nextOwnerCode,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                } else {
                    tx.update(
                        ref,
                        mapOf(
                            "memberUids" to remainingMembers,
                            "seatUids" to seatCleaned.seatUids,
                            "seatNames" to seatCleaned.seatNames,
                            "seatAvatars" to seatCleaned.seatAvatars,
                            "seatLevels" to seatCleaned.seatLevels,
                            "seatCodes" to seatCleaned.seatCodes,
                            "seatMutedSelf" to seatCleaned.seatMutedSelf,
                            "activeSpeakerCount" to seatCleaned.activeSpeakerCount,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun takeVoiceSeat(roomId: String, seatIndex: Int, profile: UserProfile): Result<Unit> {
        val uid = requireUserId()
        val ref = db.collection("voice_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(VoiceRoom::class.java)
                    ?: throw IllegalStateException("Voice room not found.")
                val next = AgpsPolicy.applyTakeSeat(fresh, seatIndex, profile.copy(userId = uid)).getOrThrow()
                tx.update(
                    ref,
                    mapOf(
                        "memberUids" to next.memberUids,
                        "seatUids" to next.seatUids,
                        "seatNames" to next.seatNames,
                        "seatAvatars" to next.seatAvatars,
                        "seatLevels" to next.seatLevels,
                        "seatCodes" to next.seatCodes,
                        "seatMutedSelf" to next.seatMutedSelf,
                        "activeSpeakerCount" to next.activeSpeakerCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException && e !is IllegalArgumentException) {
                handleFirestoreError(e, OperationType.UPDATE, ref.path)
            }
            Result.failure(e)
        }
    }

    suspend fun leaveVoiceSeat(roomId: String): Result<Unit> {
        val uid = requireUserId()
        val ref = db.collection("voice_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(VoiceRoom::class.java)
                    ?: throw IllegalStateException("Voice room not found.")
                val next = AgpsPolicy.applyLeaveSeat(fresh, uid)
                tx.update(
                    ref,
                    mapOf(
                        "seatUids" to next.seatUids,
                        "seatNames" to next.seatNames,
                        "seatAvatars" to next.seatAvatars,
                        "seatLevels" to next.seatLevels,
                        "seatCodes" to next.seatCodes,
                        "seatMutedSelf" to next.seatMutedSelf,
                        "activeSpeakerCount" to next.activeSpeakerCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun toggleSelfMuteVoiceSeat(roomId: String, mute: Boolean): Result<Unit> {
        val uid = requireUserId()
        val ref = db.collection("voice_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(VoiceRoom::class.java)
                    ?: throw IllegalStateException("Voice room not found.")
                val idx = fresh.seatUids.indexOf(uid)
                if (idx < 0) throw IllegalStateException("Take a mic seat before unmuting.")
                val nextSelfMuted = MutableList(fresh.seatCount) { i ->
                    if (i == idx) mute else fresh.seatMutedSelf.getOrElse(i) { false }
                }
                val active = AgpsPolicy.countActiveSpeakers(fresh.seatUids, nextSelfMuted, fresh.seatMutedByOwner)
                tx.update(
                    ref,
                    mapOf(
                        "seatMutedSelf" to nextSelfMuted,
                        "activeSpeakerCount" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException) handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun ownerSetSeatLocked(roomId: String, seatIndex: Int, locked: Boolean): Result<Unit> {
        val uid = requireUserId()
        val ref = db.collection("voice_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(VoiceRoom::class.java)
                    ?: throw IllegalStateException("Voice room not found.")
                if (fresh.ownerUid != uid) throw IllegalStateException("Only the Room Owner can lock/unlock seats.")
                val count = fresh.seatCount.coerceIn(AgpsPolicy.MIN_SEAT_COUNT, AgpsPolicy.MAX_SEAT_COUNT)
                if (seatIndex !in 0 until count) throw IllegalArgumentException("Invalid seat index.")
                val nextLocked = MutableList(count) { i ->
                    if (i == seatIndex) locked else fresh.seatLocked.getOrElse(i) { false }
                }
                val uids = MutableList(count) { i -> fresh.seatUids.getOrElse(i) { "" } }
                val names = MutableList(count) { i -> fresh.seatNames.getOrElse(i) { "" } }
                val avatars = MutableList(count) { i -> fresh.seatAvatars.getOrElse(i) { 0 } }
                val levels = MutableList(count) { i -> fresh.seatLevels.getOrElse(i) { 1 } }
                val codes = MutableList(count) { i -> fresh.seatCodes.getOrElse(i) { "" } }
                val mSelf = MutableList(count) { i -> fresh.seatMutedSelf.getOrElse(i) { false } }
                val mOwner = MutableList(count) { i -> fresh.seatMutedByOwner.getOrElse(i) { false } }
                if (locked && uids[seatIndex].isNotBlank() && uids[seatIndex] != uid) {
                    uids[seatIndex] = ""
                    names[seatIndex] = ""
                    avatars[seatIndex] = 0
                    levels[seatIndex] = 1
                    codes[seatIndex] = ""
                    mSelf[seatIndex] = false
                    mOwner[seatIndex] = false
                }
                val active = AgpsPolicy.countActiveSpeakers(uids, mSelf, mOwner)
                tx.update(
                    ref,
                    mapOf(
                        "seatLocked" to nextLocked,
                        "seatUids" to uids,
                        "seatNames" to names,
                        "seatAvatars" to avatars,
                        "seatLevels" to levels,
                        "seatCodes" to codes,
                        "seatMutedSelf" to mSelf,
                        "seatMutedByOwner" to mOwner,
                        "activeSpeakerCount" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException && e !is IllegalArgumentException) handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun ownerMuteSeat(roomId: String, seatIndex: Int, muted: Boolean): Result<Unit> {
        val uid = requireUserId()
        val ref = db.collection("voice_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(VoiceRoom::class.java)
                    ?: throw IllegalStateException("Voice room not found.")
                if (fresh.ownerUid != uid) throw IllegalStateException("Only the Room Owner can mute members.")
                val count = fresh.seatCount.coerceIn(AgpsPolicy.MIN_SEAT_COUNT, AgpsPolicy.MAX_SEAT_COUNT)
                if (seatIndex !in 0 until count) throw IllegalArgumentException("Invalid seat index.")
                val nextMutedOwner = MutableList(count) { i ->
                    if (i == seatIndex) muted else fresh.seatMutedByOwner.getOrElse(i) { false }
                }
                val active = AgpsPolicy.countActiveSpeakers(fresh.seatUids, fresh.seatMutedSelf, nextMutedOwner)
                tx.update(
                    ref,
                    mapOf(
                        "seatMutedByOwner" to nextMutedOwner,
                        "activeSpeakerCount" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException) handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun ownerKickFromVoiceRoom(roomId: String, targetUid: String): Result<Unit> {
        val uid = requireUserId()
        if (targetUid == uid) return Result.failure(IllegalArgumentException("You cannot kick yourself."))
        val ref = db.collection("voice_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(VoiceRoom::class.java)
                    ?: throw IllegalStateException("Voice room not found.")
                if (fresh.ownerUid != uid) throw IllegalStateException("Only the Room Owner can remove members.")
                val seatCleaned = AgpsPolicy.applyLeaveSeat(fresh, targetUid)
                val nextMembers = fresh.memberUids.filterNot { it == targetUid }
                val nextKicked = (fresh.kickedUids + targetUid).distinct().take(30)
                tx.update(
                    ref,
                    mapOf(
                        "memberUids" to nextMembers,
                        "kickedUids" to nextKicked,
                        "seatUids" to seatCleaned.seatUids,
                        "seatNames" to seatCleaned.seatNames,
                        "seatAvatars" to seatCleaned.seatAvatars,
                        "seatLevels" to seatCleaned.seatLevels,
                        "seatCodes" to seatCleaned.seatCodes,
                        "seatMutedSelf" to seatCleaned.seatMutedSelf,
                        "seatMutedByOwner" to seatCleaned.seatMutedByOwner,
                        "activeSpeakerCount" to seatCleaned.activeSpeakerCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException && e !is IllegalArgumentException) handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun ownerUpdateVoiceRoomDetails(
        roomId: String,
        roomName: String,
        announcement: String,
        welcomeMessage: String,
        category: String,
        visibility: String,
        newPassword: String?,
        clearPassword: Boolean
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanPwd = newPassword?.trim().orEmpty()
        if (!clearPassword && cleanPwd.isNotEmpty() &&
            cleanPwd.length !in RoomSecurityPolicy.MIN_PASSWORD_LENGTH..RoomSecurityPolicy.MAX_PASSWORD_LENGTH
        ) {
            return Result.failure(IllegalArgumentException("Password must be 4–24 characters."))
        }
        val ref = db.collection("voice_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(VoiceRoom::class.java)
                    ?: throw IllegalStateException("Voice room not found.")
                if (fresh.ownerUid != uid) throw IllegalStateException("Only the Room Owner can edit room details.")
                val updates = mutableMapOf<String, Any>(
                    "roomName" to AgpsPolicy.sanitizeRoomName(roomName),
                    "announcement" to AgpsPolicy.sanitizeAnnouncement(announcement),
                    "welcomeMessage" to AgpsPolicy.sanitizeWelcomeMessage(welcomeMessage),
                    "category" to AgpsPolicy.sanitizeCategory(category),
                    "visibility" to if (visibility.equals("PRIVATE", ignoreCase = true)) "PRIVATE" else "PUBLIC",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (clearPassword) {
                    updates["hasPassword"] = false
                    updates["passwordSalt"] = ""
                    updates["passwordHash"] = ""
                } else if (cleanPwd.isNotEmpty()) {
                    val salt = RoomSecurityPolicy.generateSaltHex()
                    val hash = RoomSecurityPolicy.hashPassword(cleanPwd, salt)
                    updates["hasPassword"] = true
                    updates["passwordSalt"] = salt
                    updates["passwordHash"] = hash
                }
                tx.update(ref, updates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException && e !is IllegalArgumentException) handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun ownerTransferVoiceRoomOwnership(roomId: String, newOwnerUid: String): Result<Unit> {
        val uid = requireUserId()
        val ref = db.collection("voice_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(VoiceRoom::class.java)
                    ?: throw IllegalStateException("Voice room not found.")
                if (fresh.ownerUid != uid) throw IllegalStateException("Only the Room Owner can transfer ownership.")
                if (newOwnerUid !in fresh.memberUids) throw IllegalStateException("Target member is no longer in this room.")
                val seatIdx = fresh.seatUids.indexOf(newOwnerUid)
                val targetName = if (seatIdx >= 0) fresh.seatNames[seatIdx].ifBlank { "Host" } else "Host"
                val targetAvatar = if (seatIdx >= 0) fresh.seatAvatars[seatIdx].coerceIn(0, 7) else 0
                val targetLevel = if (seatIdx >= 0) fresh.seatLevels[seatIdx].coerceIn(1, 999) else 1
                val targetCode = if (seatIdx >= 0) fresh.seatCodes[seatIdx].ifBlank { "PK-100000" } else "PK-100000"
                tx.update(
                    ref,
                    mapOf(
                        "ownerUid" to newOwnerUid,
                        "ownerName" to targetName,
                        "ownerAvatarIndex" to targetAvatar,
                        "ownerLevel" to targetLevel,
                        "ownerPlayerCode" to targetCode,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException) handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun ownerCloseVoiceRoom(roomId: String, reason: String = "Closed by Room Host"): Result<Unit> {
        val uid = requireUserId()
        val ref = db.collection("voice_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val fresh = tx.get(ref).toObject(VoiceRoom::class.java)
                    ?: throw IllegalStateException("Voice room not found.")
                if (fresh.ownerUid != uid) throw IllegalStateException("Only the Room Owner can close this room.")
                tx.update(
                    ref,
                    mapOf(
                        "status" to "CLOSED",
                        "closeReason" to reason.trim().ifBlank { "Closed by Room Host" }.take(160),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException) handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun sendVoiceRoomMessage(
        roomId: String,
        profile: UserProfile,
        rawText: String,
        messageType: String = "TEXT",
        giftId: String = "",
        giftAmount: Int = 0
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanText = AgpsPolicy.sanitizeVoiceMessage(rawText).getOrElse { return Result.failure(it) }
        val safeType = if (messageType in listOf("TEXT", "EMOJI", "GIFT", "SYSTEM", "WELCOME")) messageType else "TEXT"
        val msgRef = db.collection("voice_rooms").document(roomId).collection("messages").document()
        return try {
            msgRef.set(
                mapOf(
                    "roomId" to roomId,
                    "senderUid" to uid,
                    "senderName" to profile.displayName.take(30).ifBlank { "Player" },
                    "senderAvatarIndex" to profile.avatarIndex.coerceIn(0, 7),
                    "senderPlayerCode" to profile.playerCode.take(16).ifBlank { "PK-100000" },
                    "text" to cleanText,
                    "messageType" to safeType,
                    "giftId" to giftId.take(32),
                    "giftAmount" to giftAmount.coerceAtLeast(0),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendVoiceRoomGift(
        roomId: String,
        senderProfile: UserProfile,
        recipientUid: String,
        recipientName: String,
        gift: AgpsGiftItem
    ): Result<String> {
        val uid = requireUserId()
        AgpsPolicy.validateGiftSend(senderProfile.copy(userId = uid), recipientUid, gift)
            .onFailure { return Result.failure(it) }

        val senderRef = db.collection("users").document(uid)
        val senderLbRef = db.collection("leaderboard").document(uid)
        val roomRef = db.collection("voice_rooms").document(roomId)
        val giftRef = roomRef.collection("gifts").document()
        val msgRef = roomRef.collection("messages").document()

        return try {
            db.runTransaction { tx ->
                // All reads MUST happen before any writes
                val freshSender = tx.get(senderRef).toObject(UserProfile::class.java)
                    ?: throw IllegalStateException("Profile not found.")
                val senderLbSnap = tx.get(senderLbRef)
                val freshRoom = tx.get(roomRef).toObject(VoiceRoom::class.java)
                    ?: throw IllegalStateException("Voice room no longer exists.")

                if (freshRoom.status != "LIVE") throw IllegalStateException("Voice room is closed.")
                if (uid !in freshRoom.memberUids) throw IllegalStateException("Join the voice room before sending gifts.")

                if (gift.currency == "DIAMONDS") {
                    if (freshSender.diamonds < gift.cost) throw IllegalStateException("Need ${gift.cost} Diamonds.")
                } else {
                    if (freshSender.coins < gift.cost) throw IllegalStateException("Need ${gift.cost} Coins.")
                }

                val nextCoins = if (gift.currency == "COINS") (freshSender.coins - gift.cost).coerceAtLeast(0) else freshSender.coins
                val nextDiamonds = if (gift.currency == "DIAMONDS") (freshSender.diamonds - gift.cost).coerceAtLeast(0) else freshSender.diamonds

                tx.update(
                    senderRef,
                    mapOf(
                        "coins" to nextCoins,
                        "diamonds" to nextDiamonds,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (gift.currency == "COINS" && senderLbSnap.exists()) {
                    tx.update(
                        senderLbRef,
                        mapOf("coins" to nextCoins, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                writeTransactionInTx(
                    tx = tx,
                    uid = uid,
                    title = "Sent ${gift.name} to ${recipientName.take(20)}",
                    currency = gift.currency,
                    amount = -gift.cost,
                    category = "VOICE_GIFT_SENT"
                )
                tx.update(
                    roomRef,
                    mapOf(
                        "totalGiftsValue" to (freshRoom.totalGiftsValue + gift.cost),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    giftRef,
                    mapOf(
                        "roomId" to roomId,
                        "senderUid" to uid,
                        "senderName" to freshSender.displayName.take(30).ifBlank { "Player" },
                        "senderPlayerCode" to freshSender.playerCode.take(16).ifBlank { "PK-100000" },
                        "recipientUid" to recipientUid,
                        "recipientName" to recipientName.take(30).ifBlank { "Member" },
                        "giftId" to gift.id,
                        "giftName" to gift.name.take(40),
                        "currency" to gift.currency,
                        "costAmount" to gift.cost,
                        "receiverReward" to gift.receiverReward,
                        "claimed" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    msgRef,
                    mapOf(
                        "roomId" to roomId,
                        "senderUid" to uid,
                        "senderName" to freshSender.displayName.take(30).ifBlank { "Player" },
                        "senderAvatarIndex" to freshSender.avatarIndex.coerceIn(0, 7),
                        "senderPlayerCode" to freshSender.playerCode.take(16).ifBlank { "PK-100000" },
                        "text" to "${gift.emoji} Sent ${gift.name} to ${recipientName.take(24)} (${gift.cost} ${gift.currency.lowercase()})",
                        "messageType" to "GIFT",
                        "giftId" to gift.id,
                        "giftAmount" to gift.cost,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success("Sent ${gift.emoji} ${gift.name} to $recipientName!")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException && e !is IllegalArgumentException) {
                handleFirestoreError(e, OperationType.WRITE, giftRef.path)
            }
            Result.failure(e)
        }
    }

    suspend fun claimReceivedVoiceGifts(roomId: String, gifts: List<VoiceRoomGiftRecord>): Int {
        val uid = auth.currentUser?.uid ?: return 0
        val unclaimedMine = gifts.filter { it.recipientUid == uid && !it.claimed && it.id.isNotBlank() && it.receiverReward > 0 }
        if (unclaimedMine.isEmpty()) return 0
        var claimedCount = 0
        val userRef = db.collection("users").document(uid)
        val lbRef = db.collection("leaderboard").document(uid)
        for (gift in unclaimedMine) {
            val giftRef = db.collection("voice_rooms").document(roomId).collection("gifts").document(gift.id)
            val ok = runCatching {
                db.runTransaction { tx ->
                    val gSnap = tx.get(giftRef)
                    val freshGift = gSnap.toObject(VoiceRoomGiftRecord::class.java) ?: return@runTransaction false
                    if (freshGift.claimed || freshGift.recipientUid != uid || freshGift.receiverReward <= 0) {
                        return@runTransaction false
                    }
                    val freshUser = tx.get(userRef).toObject(UserProfile::class.java) ?: return@runTransaction false
                    val lbSnap = tx.get(lbRef)
                    val nextCoins = if (freshGift.currency == "COINS") freshUser.coins + freshGift.receiverReward else freshUser.coins
                    val nextDiamonds = if (freshGift.currency == "DIAMONDS") freshUser.diamonds + freshGift.receiverReward else freshUser.diamonds

                    tx.update(giftRef, mapOf("claimed" to true))
                    tx.update(
                        userRef,
                        mapOf(
                            "coins" to nextCoins,
                            "diamonds" to nextDiamonds,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (freshGift.currency == "COINS" && lbSnap.exists()) {
                        tx.update(lbRef, mapOf("coins" to nextCoins, "updatedAt" to FieldValue.serverTimestamp()))
                    }
                    writeTransactionInTx(
                        tx = tx,
                        uid = uid,
                        title = "Received ${freshGift.giftName} from ${freshGift.senderName.take(20)}",
                        currency = freshGift.currency,
                        amount = freshGift.receiverReward,
                        category = "VOICE_GIFT_RECEIVED"
                    )
                    true
                }.await()
            }.getOrDefault(false)
            if (ok) claimedCount++
        }
        return claimedCount
    }
}
