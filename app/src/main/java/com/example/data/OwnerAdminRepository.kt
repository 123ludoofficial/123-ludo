package com.example.data

import com.example.model.AdminRegistryEntry
import com.example.model.AnnouncementEntry
import com.example.model.AuditLogEntry
import com.example.model.DiceControlConfig
import com.example.model.ManagedGameEvent
import com.example.model.MatchRoom
import com.example.model.PlayerReportEntry
import com.example.model.RewardConfigEntry
import com.example.model.SecurityAlertEntry
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import com.example.model.WalletTransaction
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Backend repository for the private Owner Command Center.
 * Every admin read & mutation verifies Firebase Auth + Owner claim/registry and appends
 * an immutable entry to `/audit_logs`. Unauthorized access attempts are rejected & logged.
 */
class OwnerAdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {

    data class OwnerSessionVerification(
        val verified: Boolean,
        val hasCustomClaim: Boolean,
        val twoFactorCount: Int
    )

    suspend fun verifyOwnerSessionDetails(user: FirebaseUser?, forceRefresh: Boolean = false): Result<OwnerSessionVerification> {
        if (user == null || user.isAnonymous) {
            return Result.success(OwnerSessionVerification(false, false, 0))
        }
        return try {
            val tokenResult = user.getIdToken(forceRefresh).await()
            val hasOwnerClaim = (tokenResult.claims["owner"] as? Boolean) == true
            val mfaCount = runCatching { user.multiFactor.enrolledFactors.size }.getOrDefault(0)
            val adminRef = db.collection("admins").document(user.uid)
            val adminSnap = runCatching { adminRef.get().await() }.getOrNull()
            val registry = adminSnap?.toObject(
                AdminRegistryEntry::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )

            val snapshot = OwnerAdminPolicy.OwnerAuthSnapshot(
                uid = user.uid,
                email = user.email,
                emailVerified = user.isEmailVerified,
                isAnonymous = user.isAnonymous,
                hasOwnerCustomClaim = hasOwnerClaim,
                registryEntry = registry
            )

            val authorized = OwnerAdminPolicy.isVerifiedOwner(snapshot)
            if (!authorized) {
                return Result.success(OwnerSessionVerification(false, hasOwnerClaim, mfaCount))
            }

            if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
                CloudFunctionsBridge.callFunction("bootstrapOwnerClaimServer")
            } else if (adminSnap == null || !adminSnap.exists()) {
                val email = user.email?.trim()?.lowercase().orEmpty()
                if (email == OwnerAdminPolicy.BOOTSTRAP_OWNER_EMAIL && user.isEmailVerified) {
                    adminRef.set(
                        mapOf(
                            "userId" to user.uid,
                            "email" to email,
                            "role" to "OWNER",
                            "customClaimVerified" to hasOwnerClaim,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    appendAuditLog(
                        action = "OWNER_SESSION_VERIFIED",
                        targetId = user.uid,
                        details = "Owner Command Center verified & registered ($email).",
                        severity = "INFO"
                    )
                }
            } else if (forceRefresh) {
                appendAuditLog(
                    action = "OWNER_SESSION_REFRESHED",
                    targetId = user.uid,
                    details = "Owner session re-verified (customClaim=$hasOwnerClaim, 2FA=$mfaCount).",
                    severity = "INFO"
                )
            }
            Result.success(OwnerSessionVerification(true, hasOwnerClaim, mfaCount))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(OwnerSessionVerification(false, false, 0))
        }
    }

    suspend fun verifyAndBootstrapOwnerAccess(user: FirebaseUser?): Result<Boolean> {
        return verifyOwnerSessionDetails(user, forceRefresh = false).map { it.verified }
    }

    suspend fun logUnauthorizedAttempt(route: String, reason: String) {
        val uid = auth.currentUser?.uid ?: return
        runCatching {
            db.collection("security_alerts").document().set(
                mapOf(
                    "actorUid" to uid,
                    "route" to route.take(64),
                    "reason" to reason.take(200),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    private suspend fun requireVerifiedOwner(): Pair<String, String> {
        val user = auth.currentUser
            ?: throw SecurityException("Owner sign-in required.")
        if (user.isAnonymous) {
            logUnauthorizedAttempt("OWNER_PANEL_MUTATION", "Guest attempted Owner action.")
            throw SecurityException("Guest accounts are permanently blocked from Owner controls.")
        }
        val tokenResult = user.getIdToken(false).await()
        val hasOwnerClaim = (tokenResult.claims["owner"] as? Boolean) == true
        val registry = runCatching {
            db.collection("admins").document(user.uid).get().await()
                .toObject(AdminRegistryEntry::class.java)
        }.getOrNull()

        val ok = OwnerAdminPolicy.isVerifiedOwner(
            OwnerAdminPolicy.OwnerAuthSnapshot(
                uid = user.uid,
                email = user.email,
                emailVerified = user.isEmailVerified,
                isAnonymous = user.isAnonymous,
                hasOwnerCustomClaim = hasOwnerClaim,
                registryEntry = registry
            )
        )
        if (!ok) {
            logUnauthorizedAttempt("OWNER_PANEL_MUTATION", "Non-owner ${user.uid} attempted admin mutation.")
            throw SecurityException("Owner authorization denied.")
        }
        return user.uid to (user.email ?: OwnerAdminPolicy.BOOTSTRAP_OWNER_EMAIL)
    }

    private suspend fun appendAuditLog(
        action: String,
        targetId: String,
        details: String,
        severity: String = "INFO"
    ) {
        val uid = auth.currentUser?.uid ?: return
        val email = auth.currentUser?.email ?: ""
        runCatching {
            db.collection("audit_logs").document().set(
                mapOf(
                    "actorUid" to uid,
                    "actorEmail" to email.take(120),
                    "action" to action.take(64),
                    "targetId" to targetId.take(128),
                    "details" to details.take(300),
                    "severity" to if (severity in listOf("INFO", "WARNING", "CRITICAL")) severity else "INFO",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        requireVerifiedOwner()
        emitAll(
            db.collection("users")
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.coins }
                }
                .catch { throw it }
        )
    }

    fun observeAllMatchRooms(): Flow<List<MatchRoom>> = flow {
        requireVerifiedOwner()
        emitAll(
            db.collection("match_rooms")
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { throw it }
        )
    }

    fun observeAllVoiceRooms(): Flow<List<VoiceRoom>> = flow {
        requireVerifiedOwner()
        emitAll(
            db.collection("voice_rooms")
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeDiceControlConfig(): Flow<DiceControlConfig> = flow {
        requireVerifiedOwner()
        emitAll(
            db.collection("dice_control_config").document("global_dev")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(DiceControlConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: DiceControlConfig()
                    } else {
                        DiceControlConfig()
                    }
                }
                .catch { throw it }
        )
    }

    fun observeAuditLogs(): Flow<List<AuditLogEntry>> = flow {
        requireVerifiedOwner()
        emitAll(
            db.collection("audit_logs")
                .limit(80)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { throw it }
        )
    }

    fun observeSecurityAlerts(): Flow<List<SecurityAlertEntry>> = flow {
        requireVerifiedOwner()
        emitAll(
            db.collection("security_alerts")
                .limit(40)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SecurityAlertEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { throw it }
        )
    }

    fun observePlayerReports(): Flow<List<PlayerReportEntry>> = flow {
        requireVerifiedOwner()
        emitAll(
            db.collection("player_reports")
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlayerReportEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { throw it }
        )
    }

    fun observeManagedEvents(): Flow<List<ManagedGameEvent>> = flow {
        requireVerifiedOwner()
        emitAll(
            db.collection("game_events")
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ManagedGameEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { throw it }
        )
    }

    fun observeRewardConfig(): Flow<RewardConfigEntry> = flow {
        requireVerifiedOwner()
        emitAll(
            db.collection("app_config").document("rewards")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(RewardConfigEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: RewardConfigEntry()
                    } else {
                        RewardConfigEntry()
                    }
                }
                .catch { throw it }
        )
    }

    fun observeAnnouncements(): Flow<List<AnnouncementEntry>> = flow {
        requireVerifiedOwner()
        emitAll(
            db.collection("announcements")
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AnnouncementEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { throw it }
        )
    }

    fun observeRecentGlobalTransactions(): Flow<List<WalletTransaction>> = flow {
        requireVerifiedOwner()
        emitAll(
            db.collectionGroup("transactions")
                .limit(80)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { emit(emptyList()) }
        )
    }

    suspend fun fetchPlayerTransactions(targetUid: String): Result<List<WalletTransaction>> {
        return try {
            requireVerifiedOwner()
            val snap = db.collection("users").document(targetUid).collection("transactions")
                .limit(40)
                .get()
                .await()
            val list = snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createPrivateTestMatch(ownerProfile: UserProfile, forcedValue: Int, maxPlayers: Int): Result<MatchRoom> {
        return try {
            val (ownerUid, _) = requireVerifiedOwner()
            val roomRef = db.collection("match_rooms").document()
            val code = "DEV" + ((100..999).random())
            val safeForced = forcedValue.coerceIn(0, 6)
            val payload = mapOf(
                "roomCode" to code,
                "hostUid" to ownerUid,
                "status" to "PLAYING",
                "maxPlayers" to maxPlayers.coerceIn(2, 4),
                "entryStake" to 0,
                "memberUids" to listOf(ownerUid),
                "playerNames" to listOf(ownerProfile.displayName.take(30)),
                "playerAvatars" to listOf(ownerProfile.avatarIndex.coerceIn(0, 7)),
                "currentTurnIndex" to 0,
                "lastDiceValue" to 0,
                "consecutiveSixes" to 0,
                "winnerIndex" to -1,
                "boardTokensFlat" to List(16) { -1 },
                "turnNonce" to 0,
                "turnDurationSec" to 30,
                "forfeitedUids" to emptyList<String>(),
                "testMatch" to true,
                "testDiceEnabled" to (safeForced in 1..6),
                "forcedDiceValue" to safeForced,
                "diceHistory" to emptyList<Int>(),
                "turnStartedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            roomRef.set(payload).await()
            configureTestDice(
                enabled = safeForced in 1..6,
                forcedValue = safeForced,
                targetRoomId = roomRef.id,
                skinId = ownerProfile.equippedDiceSkin
            )
            appendAuditLog(
                action = "PRIVATE_TEST_MATCH_CREATED",
                targetId = roomRef.id,
                details = "Created private dev test match $code (forcedDice=$safeForced).",
                severity = "INFO"
            )
            val created = roomRef.get().await().toObject(
                MatchRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: MatchRoom(id = roomRef.id, roomCode = code, hostUid = ownerUid, status = "PLAYING", testMatch = true)
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun configureTestDice(
        enabled: Boolean,
        forcedValue: Int,
        targetRoomId: String,
        skinId: String
    ): Result<Unit> {
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "configureTestDiceServer",
                mapOf(
                    "enabled" to enabled,
                    "forcedValue" to forcedValue.coerceIn(0, 6),
                    "targetRoomId" to targetRoomId,
                    "testAnimationSkin" to skinId
                )
            ).map { Unit }
        }
        return try {
            val (ownerUid, _) = requireVerifiedOwner()
            val safeForced = if (enabled) forcedValue.coerceIn(1, 6) else 0
            val cleanRoomId = targetRoomId.trim().take(128)

            if (cleanRoomId.isNotEmpty()) {
                val roomRef = db.collection("match_rooms").document(cleanRoomId)
                val snap = roomRef.get().await()
                if (!snap.exists()) throw IllegalStateException("Selected test room not found.")
                val isTestRoom = snap.getBoolean("testMatch") == true
                if (!isTestRoom) {
                    appendAuditLog(
                        action = "BLOCKED_PUBLIC_DICE_CONTROL",
                        targetId = cleanRoomId,
                        details = "Blocked test dice controller on public match room.",
                        severity = "CRITICAL"
                    )
                    throw SecurityException("Dice control is strictly restricted to private dev test matches.")
                }
                roomRef.update(
                    mapOf(
                        "testDiceEnabled" to enabled,
                        "forcedDiceValue" to safeForced,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            db.collection("dice_control_config").document("global_dev").set(
                mapOf(
                    "enabled" to enabled,
                    "forcedValue" to safeForced,
                    "targetRoomId" to cleanRoomId,
                    "testAnimationSkin" to skinId.ifBlank { "ivory_gold" }.take(32),
                    "updatedByUid" to ownerUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendAuditLog(
                action = "TEST_DICE_CONFIG_UPDATED",
                targetId = cleanRoomId.ifBlank { "global_dev" },
                details = "Test dice enabled=$enabled, value=$safeForced, skin=$skinId.",
                severity = "INFO"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resetTestDice(targetRoomId: String = ""): Result<Unit> {
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "resetTestDiceServer",
                mapOf("targetRoomId" to targetRoomId)
            ).map { Unit }
        }
        return try {
            val (ownerUid, _) = requireVerifiedOwner()
            db.collection("dice_control_config").document("global_dev").set(
                mapOf(
                    "enabled" to false,
                    "forcedValue" to 0,
                    "targetRoomId" to "",
                    "testAnimationSkin" to "ivory_gold",
                    "updatedByUid" to ownerUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (targetRoomId.isNotBlank()) {
                val roomRef = db.collection("match_rooms").document(targetRoomId)
                val snap = roomRef.get().await()
                if (snap.exists() && snap.getBoolean("testMatch") == true) {
                    roomRef.update(
                        mapOf(
                            "testDiceEnabled" to false,
                            "forcedDiceValue" to 0,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            appendAuditLog(
                action = "TEST_DICE_RESET",
                targetId = targetRoomId.ifBlank { "global_dev" },
                details = "Reset test dice configuration to random mode.",
                severity = "INFO"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setPlayerSuspension(targetUid: String, suspended: Boolean, reason: String): Result<Unit> {
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "suspendPlayerServer",
                mapOf("targetUid" to targetUid, "suspended" to suspended, "reason" to reason)
            ).map { Unit }
        }
        return try {
            val (ownerUid, _) = requireVerifiedOwner()
            if (targetUid == ownerUid) throw IllegalArgumentException("Owner cannot suspend own account.")
            val cleanReason = if (suspended) reason.trim().ifBlank { "Suspended by Owner" }.take(160) else ""
            db.collection("users").document(targetUid).update(
                mapOf(
                    "suspended" to suspended,
                    "suspensionReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendAuditLog(
                action = if (suspended) "PLAYER_SUSPENDED" else "PLAYER_UNSUSPENDED",
                targetId = targetUid,
                details = if (suspended) "Suspended $targetUid: $cleanReason" else "Restored $targetUid.",
                severity = if (suspended) "WARNING" else "INFO"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun grantPromotionalReward(
        targetUid: String,
        currency: String,
        amount: Int,
        reason: String
    ): Result<String> {
        OwnerAdminPolicy.validatePromotionalGrant(amount, reason).getOrElse { return Result.failure(it) }
        val safeCurrency = if (currency == "DIAMONDS") "DIAMONDS" else "COINS"
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "grantPlayerCoinsServer",
                mapOf(
                    "targetUid" to targetUid,
                    "currency" to safeCurrency,
                    "amount" to amount,
                    "reason" to reason.trim().take(80)
                )
            ).map { "Granted +$amount $safeCurrency!" }
        }
        return try {
            requireVerifiedOwner()
            val userRef = db.collection("users").document(targetUid)
            val lbRef = db.collection("leaderboard").document(targetUid)
            val cleanReason = reason.trim().take(80)

            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val target = snap.toObject(UserProfile::class.java)
                    ?: throw IllegalStateException("Player not found")
                val lbSnap = tx.get(lbRef)
                val nextCoins = if (safeCurrency == "COINS") target.coins + amount else target.coins
                val nextDiamonds = if (safeCurrency == "DIAMONDS") target.diamonds + amount else target.diamonds

                tx.update(
                    userRef,
                    mapOf(
                        "coins" to nextCoins,
                        "diamonds" to nextDiamonds,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (safeCurrency == "COINS" && lbSnap.exists()) {
                    tx.update(lbRef, mapOf("coins" to nextCoins, "updatedAt" to FieldValue.serverTimestamp()))
                }
                tx.set(
                    userRef.collection("transactions").document(),
                    mapOf(
                        "userId" to targetUid,
                        "title" to cleanReason,
                        "currency" to safeCurrency,
                        "amount" to amount,
                        "category" to "ADMIN_REWARD",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    userRef.collection("notifications").document(),
                    mapOf(
                        "userId" to targetUid,
                        "title" to "Royal Gift Credited!",
                        "body" to "Owner credited +$amount ${if (safeCurrency == "COINS") "Coins" else "Diamonds"}: $cleanReason".take(200),
                        "type" to "REWARD",
                        "unread" to true,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            appendAuditLog(
                action = "ADMIN_COIN_GRANT",
                targetId = targetUid,
                details = "Credited +$amount $safeCurrency ($cleanReason).",
                severity = "INFO"
            )
            Result.success("Credited +$amount $safeCurrency!")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resolveReport(reportId: String, status: String, adminNote: String): Result<Unit> {
        val safeStatus = if (status in listOf("OPEN", "REVIEWED", "RESOLVED", "DISMISSED")) status else "RESOLVED"
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "resolveReportServer",
                mapOf("reportId" to reportId, "status" to safeStatus, "adminNote" to adminNote)
            ).map { Unit }
        }
        return try {
            val (ownerUid, _) = requireVerifiedOwner()
            db.collection("player_reports").document(reportId).update(
                mapOf(
                    "status" to safeStatus,
                    "adminNote" to adminNote.trim().take(200),
                    "resolvedByUid" to ownerUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendAuditLog(
                action = "REPORT_STATUS_UPDATED",
                targetId = reportId,
                details = "Report marked $safeStatus: ${adminNote.take(100)}",
                severity = "INFO"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveManagedEvent(
        eventId: String?,
        title: String,
        subtitle: String,
        badge: String,
        rewardCoins: Int,
        rewardDiamonds: Int,
        targetWins: Int,
        metricType: String,
        active: Boolean,
        eventType: String = "EVENT",
        entryStake: Int = 0,
        startDateLabel: String = "",
        endDateLabel: String = ""
    ): Result<Unit> {
        val safeType = if (eventType == "TOURNAMENT") "TOURNAMENT" else "EVENT"
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "saveAdminEventServer",
                mapOf(
                    "eventId" to eventId,
                    "title" to title,
                    "subtitle" to subtitle,
                    "badge" to badge,
                    "eventType" to safeType,
                    "entryStake" to entryStake.coerceIn(0, 1_000_000),
                    "rewardCoins" to rewardCoins,
                    "rewardDiamonds" to rewardDiamonds,
                    "targetWins" to targetWins,
                    "metricType" to metricType,
                    "startDateLabel" to startDateLabel.take(24),
                    "endDateLabel" to endDateLabel.take(24),
                    "active" to active
                )
            ).map { Unit }
        }
        return try {
            val (ownerUid, _) = requireVerifiedOwner()
            val ref = if (!eventId.isNullOrBlank()) db.collection("game_events").document(eventId)
            else db.collection("game_events").document()
            val snap = ref.get().await()
            val createdAtValue = snap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            val prevParticipants = (snap.getLong("participantCount") ?: 0L).toInt().coerceAtLeast(0)
            ref.set(
                mapOf(
                    "title" to title.trim().ifBlank { "Pakistan Event" }.take(60),
                    "subtitle" to subtitle.trim().ifBlank { "Complete matches to earn rewards" }.take(140),
                    "badge" to badge.trim().ifBlank { if (safeType == "TOURNAMENT") "TOURNAMENT" else "LIVE EVENT" }.take(24),
                    "eventType" to safeType,
                    "entryStake" to entryStake.coerceIn(0, 1_000_000),
                    "rewardCoins" to rewardCoins.coerceAtLeast(0),
                    "rewardDiamonds" to rewardDiamonds.coerceAtLeast(0),
                    "targetWins" to targetWins.coerceIn(1, 1000),
                    "metricType" to if (metricType == "CAPTURES") "CAPTURES" else "WINS",
                    "startDateLabel" to startDateLabel.trim().take(24),
                    "endDateLabel" to endDateLabel.trim().take(24),
                    "participantCount" to prevParticipants,
                    "active" to active,
                    "updatedByUid" to ownerUid,
                    "createdAt" to createdAtValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendAuditLog(
                action = "EVENT_SAVED",
                targetId = ref.id,
                details = "Saved $safeType '${title.take(40)}' (stake=$entryStake, active=$active).",
                severity = "INFO"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveRewardConfig(config: RewardConfigEntry): Result<Unit> {
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "saveRewardConfigServer",
                mapOf(
                    "welcomeCoins" to config.welcomeCoins,
                    "dailyBaseCoins" to config.dailyBaseCoins,
                    "dailyGrandChestCoins" to config.dailyGrandChestCoins,
                    "wheelJackpotCoins" to config.wheelJackpotCoins,
                    "matchWinXp" to config.matchWinXp,
                    "matchWinBonusCoins" to config.matchWinBonusCoins,
                    "referralRewardCoins" to config.referralRewardCoins,
                    "supportedModes" to config.supportedModes,
                    "notificationsEnabled" to config.notificationsEnabled,
                    "maintenanceMode" to config.maintenanceMode,
                    "serverStatus" to config.serverStatus,
                    "agpsEnabled" to config.agpsEnabled,
                    "agpsMaxSeats" to config.agpsMaxSeats,
                    "agpsGiftsEnabled" to config.agpsGiftsEnabled,
                    "agpsGuestSpeakAllowed" to config.agpsGuestSpeakAllowed
                )
            ).map { Unit }
        }
        return try {
            val (ownerUid, _) = requireVerifiedOwner()
            val safeStatus = if (config.serverStatus in listOf("ONLINE", "DEGRADED", "MAINTENANCE")) {
                config.serverStatus
            } else "ONLINE"
            db.collection("app_config").document("rewards").set(
                mapOf(
                    "welcomeCoins" to config.welcomeCoins.coerceIn(0, 1_000_000),
                    "dailyBaseCoins" to config.dailyBaseCoins.coerceIn(0, 1_000_000),
                    "dailyGrandChestCoins" to config.dailyGrandChestCoins.coerceIn(0, 1_000_000),
                    "wheelJackpotCoins" to config.wheelJackpotCoins.coerceIn(0, 1_000_000),
                    "matchWinXp" to config.matchWinXp.coerceIn(0, 50_000),
                    "matchWinBonusCoins" to config.matchWinBonusCoins.coerceIn(0, 500_000),
                    "referralRewardCoins" to config.referralRewardCoins.coerceIn(0, 500_000),
                    "supportedModes" to config.supportedModes.take(10),
                    "notificationsEnabled" to config.notificationsEnabled,
                    "maintenanceMode" to config.maintenanceMode,
                    "serverStatus" to safeStatus,
                    "agpsEnabled" to config.agpsEnabled,
                    "agpsMaxSeats" to config.agpsMaxSeats.coerceIn(4, 10),
                    "agpsGiftsEnabled" to config.agpsGiftsEnabled,
                    "agpsGuestSpeakAllowed" to config.agpsGuestSpeakAllowed,
                    "updatedByUid" to ownerUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendAuditLog(
                action = "REWARD_CONFIG_UPDATED",
                targetId = "rewards",
                details = "Status=$safeStatus, Maint=${config.maintenanceMode}, DailyBase=${config.dailyBaseCoins}, Referral=${config.referralRewardCoins}.",
                severity = if (config.maintenanceMode) "WARNING" else "INFO"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun publishAnnouncement(
        announcementId: String?,
        title: String,
        message: String,
        priority: String,
        active: Boolean
    ): Result<Unit> {
        val safePriority = if (priority in listOf("INFO", "EVENT", "MAINTENANCE")) priority else "INFO"
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "publishAnnouncementServer",
                mapOf(
                    "announcementId" to announcementId,
                    "title" to title,
                    "message" to message,
                    "priority" to safePriority,
                    "active" to active
                )
            ).map { Unit }
        }
        return try {
            val (ownerUid, _) = requireVerifiedOwner()
            val ref = if (!announcementId.isNullOrBlank()) db.collection("announcements").document(announcementId)
            else db.collection("announcements").document()
            val snap = ref.get().await()
            val createdAtValue = snap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            ref.set(
                mapOf(
                    "title" to title.trim().ifBlank { "Announcement" }.take(60),
                    "message" to message.trim().ifBlank { "Welcome to 123 Ludo Pakistan!" }.take(220),
                    "priority" to safePriority,
                    "active" to active,
                    "createdByUid" to ownerUid,
                    "createdAt" to createdAtValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendAuditLog(
                action = "ANNOUNCEMENT_PUBLISHED",
                targetId = ref.id,
                details = "Announcement '${title.take(40)}' (active=$active, priority=$safePriority).",
                severity = "INFO"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun closeRoomAsOwner(roomId: String, reason: String): Result<Unit> {
        val cleanReason = reason.trim().ifBlank { "Closed by Owner moderation" }.take(160)
        if (CloudFunctionsBridge.SERVER_AUTHORITATIVE_FUNCTIONS_ENABLED) {
            return CloudFunctionsBridge.callFunction(
                "closeRoomAdminServer",
                mapOf("roomId" to roomId, "reason" to cleanReason)
            ).map { Unit }
        }
        return try {
            requireVerifiedOwner()
            val ref = db.collection("match_rooms").document(roomId)
            val snap = ref.get().await()
            if (!snap.exists()) throw IllegalStateException("Room not found.")
            val code = snap.getString("roomCode") ?: roomId.take(8)
            val vis = snap.getString("visibility") ?: "PUBLIC"
            ref.update(
                mapOf(
                    "status" to "CLOSED",
                    "locked" to true,
                    "closeReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendAuditLog(
                action = "ADMIN_ROOM_CLOSED",
                targetId = roomId,
                details = "Owner closed room $code ($vis): $cleanReason",
                severity = "WARNING"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun closeVoiceRoomAsOwner(roomId: String, reason: String): Result<Unit> {
        val cleanReason = reason.trim().ifBlank { "Closed by Owner moderation" }.take(160)
        return try {
            requireVerifiedOwner()
            val ref = db.collection("voice_rooms").document(roomId)
            val snap = ref.get().await()
            if (!snap.exists()) throw IllegalStateException("Voice room not found.")
            val code = snap.getString("roomCode") ?: roomId.take(8)
            val vis = snap.getString("visibility") ?: "PUBLIC"
            ref.update(
                mapOf(
                    "status" to "CLOSED",
                    "closeReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendAuditLog(
                action = "ADMIN_VOICE_ROOM_CLOSED",
                targetId = roomId,
                details = "Owner closed AGPS voice room $code ($vis): $cleanReason",
                severity = "WARNING"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
