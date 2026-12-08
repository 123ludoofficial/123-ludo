package com.example.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.LeaderboardEntry
import com.example.model.MatchRoom
import com.example.model.PlayerReportEntry
import com.example.model.RewardConfigEntry
import com.example.model.UserProfile
import com.example.model.WalletTransaction
import com.example.ui.components.Ultra3DChip
import com.example.ui.components.Ultra3DCompactButton
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon

@Composable
internal fun PlayersManagementTab(
    users: List<UserProfile>,
    leaderboard: List<LeaderboardEntry>,
    rooms: List<MatchRoom>,
    reports: List<PlayerReportEntry>,
    inspectedTx: List<WalletTransaction>,
    onInspectTransactions: (String) -> Unit,
    onGrantCoins: (uid: String, currency: String, amount: Int, reason: String) -> Unit,
    onToggleSuspension: (uid: String, suspend: Boolean, reason: String) -> Unit,
    onResolveReport: (reportId: String, status: String, note: String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") }
    var reportCategoryFilter by remember { mutableStateOf("ALL") }

    var profileInspectTarget by remember { mutableStateOf<UserProfile?>(null) }
    var grantTarget by remember { mutableStateOf<UserProfile?>(null) }
    var suspendTarget by remember { mutableStateOf<UserProfile?>(null) }
    var ledgerTarget by remember { mutableStateOf<UserProfile?>(null) }
    var reportTarget by remember { mutableStateOf<PlayerReportEntry?>(null) }

    val statusByUid = remember(leaderboard) {
        leaderboard.associate { it.userId to it.status }
    }

    val filteredUsers = remember(users, search, filterMode) {
        val q = search.trim().lowercase()
        users.filter { u ->
            val matchesQuery = q.isEmpty() ||
                u.displayName.lowercase().contains(q) ||
                u.playerCode.lowercase().contains(q) ||
                u.userId.lowercase().contains(q)
            val matchesFilter = when (filterMode) {
                "GUEST" -> u.isGuestAccount
                "GOOGLE" -> u.accountType.equals("GOOGLE", ignoreCase = true)
                "SUSPENDED" -> u.suspended
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search player name, PK-ID, or UID") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AdminCyan,
                    unfocusedBorderColor = AdminBorder,
                    focusedTextColor = AdminTextPrimary,
                    unfocusedTextColor = AdminTextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_player_search")
            )
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "ALL" to "All (${users.size})",
                    "GUEST" to "Guests",
                    "GOOGLE" to "Google",
                    "SUSPENDED" to "Suspended (${users.count { it.suspended }})",
                    "REPORTS" to "Reports (${reports.count { it.status == "OPEN" }})"
                ).forEach { (key, label) ->
                    val selected = filterMode == key
                    Ultra3DChip(
                        selected = selected,
                        onClick = { filterMode = key },
                        selectedTopColor = AdminCyan,
                        selectedBottomColor = AdminElectricBlue,
                        selectedLipColor = AdminObsidian,
                        unselectedTopColor = AdminSurfaceAlt,
                        unselectedBottomColor = AdminCharcoal,
                        unselectedLipColor = AdminObsidian,
                        label = {
                            Text(
                                label,
                                color = if (selected) AdminObsidian else AdminTextPrimary,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    )
                }
            }
        }

        if (filterMode == "REPORTS") {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("ALL", "ROOM", "CHAT", "CHEATING", "HARASSMENT", "BUG").forEach { cat ->
                        val selected = reportCategoryFilter == cat
                        Ultra3DChip(
                            selected = selected,
                            onClick = { reportCategoryFilter = cat },
                            selectedTopColor = AdminGold,
                            selectedBottomColor = AdminGoldDeep,
                            selectedLipColor = AdminObsidian,
                            unselectedTopColor = AdminSurfaceAlt,
                            unselectedBottomColor = AdminCharcoal,
                            unselectedLipColor = AdminObsidian,
                            label = {
                                Text(
                                    cat,
                                    color = if (selected) AdminObsidian else AdminTextPrimary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }
            }
            val visibleReports = if (reportCategoryFilter == "ALL") {
                reports
            } else {
                reports.filter { it.category.equals(reportCategoryFilter, ignoreCase = true) }
            }
            if (visibleReports.isEmpty()) {
                item {
                    AdminGlassCard {
                        Text("No player reports queued in this category.", color = AdminTextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                items(visibleReports, key = { it.id.ifBlank { it.reporterUid + it.description } }) { rep ->
                    AdminGlassCard(borderColor = if (rep.status == "OPEN") AdminRed else AdminBorder) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${rep.category} • ${rep.targetPlayerCode.ifBlank { "General" }}", color = AdminGold, style = MaterialTheme.typography.labelLarge)
                                AdminStatusPill(rep.status, if (rep.status == "OPEN") AdminRed else AdminEmerald)
                            }
                            Text(rep.description, color = AdminTextPrimary, style = MaterialTheme.typography.bodySmall)
                            Text("Reporter: ${rep.reporterName} • ${formatTimestampShort(rep.createdAt)}", color = AdminTextSecondary, style = MaterialTheme.typography.labelSmall)
                            if (rep.status == "OPEN" || rep.status == "REVIEWED") {
                                Ultra3DCompactButton(
                                    text = "Review / Resolve",
                                    onClick = { reportTarget = rep },
                                    topColor = AdminCyan,
                                    bottomColor = AdminElectricBlue,
                                    lipColor = AdminObsidian,
                                    textColor = AdminObsidian,
                                    borderColor = Color.White.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            items(filteredUsers, key = { it.userId }) { player ->
                val presence = statusByUid[player.userId] ?: "OFFLINE"
                AdminGlassCard(borderColor = if (player.suspended) AdminRed else AdminBorder) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(player.displayName, style = MaterialTheme.typography.titleMedium, color = AdminTextPrimary)
                                Text(
                                    "${player.playerCode} • ${player.accountType} • $presence",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (presence == "OFFLINE") AdminTextSecondary else AdminEmerald
                                )
                            }
                            AdminStatusPill(
                                label = if (player.suspended) "SUSPENDED" else "ACTIVE",
                                color = if (player.suspended) AdminRed else AdminEmerald
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Coins: ${player.coins}", style = MaterialTheme.typography.labelLarge, color = AdminGold)
                            Text("Gems: ${player.diamonds}", style = MaterialTheme.typography.labelLarge, color = AdminCyan)
                            Text("${player.wins}W / ${player.matchesPlayed}M", style = MaterialTheme.typography.labelSmall, color = AdminTextSecondary)
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Ultra3DCompactButton(
                                text = "Profile",
                                onClick = { profileInspectTarget = player },
                                outlined = true,
                                textColor = AdminCyan,
                                borderColor = AdminCyan.copy(alpha = 0.55f),
                                leadingGlyph = Ultra3DGlyph.PROFILE,
                                modifier = Modifier.weight(1f)
                            )
                            Ultra3DCompactButton(
                                text = "Reward",
                                onClick = { grantTarget = player },
                                outlined = true,
                                textColor = AdminGold,
                                borderColor = AdminGold.copy(alpha = 0.6f),
                                leadingGlyph = Ultra3DGlyph.GIFT,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_grant_btn_${player.playerCode}")
                            )
                            val actionTint = if (player.suspended) AdminEmerald else AdminRed
                            Ultra3DCompactButton(
                                text = if (player.suspended) "Restore" else "Ban",
                                onClick = { suspendTarget = player },
                                outlined = true,
                                textColor = actionTint,
                                borderColor = actionTint.copy(alpha = 0.6f),
                                leadingGlyph = if (player.suspended) Ultra3DGlyph.CHECK else Ultra3DGlyph.CLOSE,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    profileInspectTarget?.let { target ->
        val playerMatches = remember(rooms, target.userId) {
            rooms.filter { target.userId in it.memberUids }
        }
        PlayerDetailDialog(
            player = target,
            onlineStatus = statusByUid[target.userId] ?: "OFFLINE",
            matchHistory = playerMatches,
            onInspectLedger = {
                profileInspectTarget = null
                ledgerTarget = target
                onInspectTransactions(target.userId)
            },
            onDismiss = { profileInspectTarget = null }
        )
    }

    grantTarget?.let { target ->
        GrantCurrencyDialog(
            player = target,
            onDismiss = { grantTarget = null },
            onConfirm = { currency, amount, reason ->
                onGrantCoins(target.userId, currency, amount, reason)
                grantTarget = null
            }
        )
    }

    suspendTarget?.let { target ->
        SuspendAccountDialog(
            player = target,
            onDismiss = { suspendTarget = null },
            onConfirm = { reason ->
                onToggleSuspension(target.userId, !target.suspended, reason)
                suspendTarget = null
            }
        )
    }

    ledgerTarget?.let { target ->
        InspectTransactionsDialog(
            player = target,
            transactions = inspectedTx,
            onDismiss = { ledgerTarget = null }
        )
    }

    reportTarget?.let { rep ->
        ResolveReportDialog(
            report = rep,
            onDismiss = { reportTarget = null },
            onConfirm = { status, note ->
                onResolveReport(rep.id, status, note)
                reportTarget = null
            }
        )
    }
}

@Composable
internal fun EconomyManagementTab(
    users: List<UserProfile>,
    totalCoinsCirculation: Long,
    globalTransactions: List<WalletTransaction>,
    suspiciousTransactions: List<WalletTransaction>,
    inspectedTx: List<WalletTransaction>,
    rewardConfig: RewardConfigEntry,
    onInspectTransactions: (String) -> Unit,
    onGrantCoins: (uid: String, currency: String, amount: Int, reason: String) -> Unit,
    onSaveRewardConfig: (RewardConfigEntry) -> Unit
) {
    var subTab by remember { mutableStateOf("LEDGER") }
    var search by remember { mutableStateOf("") }
    var grantTarget by remember { mutableStateOf<UserProfile?>(null) }
    var ledgerTarget by remember { mutableStateOf<UserProfile?>(null) }

    var welcomeDraft by remember(rewardConfig.welcomeCoins) { mutableStateOf(rewardConfig.welcomeCoins.toString()) }
    var dailyBaseDraft by remember(rewardConfig.dailyBaseCoins) { mutableStateOf(rewardConfig.dailyBaseCoins.toString()) }
    var grandChestDraft by remember(rewardConfig.dailyGrandChestCoins) { mutableStateOf(rewardConfig.dailyGrandChestCoins.toString()) }
    var matchWinCoinsDraft by remember(rewardConfig.matchWinBonusCoins) { mutableStateOf(rewardConfig.matchWinBonusCoins.toString()) }
    var matchWinXpDraft by remember(rewardConfig.matchWinXp) { mutableStateOf(rewardConfig.matchWinXp.toString()) }
    var referralDraft by remember(rewardConfig.referralRewardCoins) { mutableStateOf(rewardConfig.referralRewardCoins.toString()) }
    var jackpotDraft by remember(rewardConfig.wheelJackpotCoins) { mutableStateOf(rewardConfig.wheelJackpotCoins.toString()) }
    var confirmRewardSave by remember { mutableStateOf(false) }

    val matchingUsers = remember(users, search) {
        val q = search.trim().lowercase()
        users.filter {
            q.isEmpty() || it.displayName.lowercase().contains(q) || it.playerCode.lowercase().contains(q)
        }.take(12)
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AdminSegmentedSubTabs(
            tabs = listOf(
                "LEDGER" to "Coins & Ledger",
                "REWARDS" to "Reward Rules"
            ),
            selectedKey = subTab,
            onSelect = { subTab = it },
            accent = AdminGold
        )

        if (subTab == "LEDGER") {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                item {
                    AnimatedKpiCard(
                        label = "Total Coin Circulation",
                        numericValue = 0,
                        formattedOverride = "${formatCompact(totalCoinsCirculation)} Coins",
                        accent = AdminGold,
                        icon = Icons.Filled.AccountBalanceWallet
                    )
                }

                if (suspiciousTransactions.isNotEmpty()) {
                    item {
                        AdminGlassCard(borderColor = AdminRed.copy(alpha = 0.7f)) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Ultra3DIcon(Ultra3DGlyph.WARNING, accentColor = AdminRed, modifier = Modifier.size(19.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Suspicious Transactions (${suspiciousTransactions.size})", style = MaterialTheme.typography.titleSmall, color = AdminRed)
                                }
                                suspiciousTransactions.take(4).forEach { tx ->
                                    Text(
                                        text = "• ${tx.title}: ${tx.amount} ${tx.currency} (${tx.userId.take(8)}...)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AdminTextPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search player balances by name or PK-ID") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AdminGold,
                            unfocusedBorderColor = AdminBorder,
                            focusedTextColor = AdminTextPrimary,
                            unfocusedTextColor = AdminTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                items(matchingUsers, key = { it.userId }) { player ->
                    AdminGlassCard(borderColor = AdminBorder, contentPadding = PaddingValues(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${player.displayName} (${player.playerCode})", style = MaterialTheme.typography.labelLarge, color = AdminTextPrimary)
                                Text("${player.coins} Coins • ${player.diamonds} Gems", style = MaterialTheme.typography.labelSmall, color = AdminGold)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = { grantTarget = player }) {
                                    Text("+ Grant", color = AdminEmerald, fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = {
                                    ledgerTarget = player
                                    onInspectTransactions(player.userId)
                                }) {
                                    Text("History", color = AdminCyan)
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Global Transaction History (${globalTransactions.size})", style = MaterialTheme.typography.titleMedium, color = AdminTextPrimary)
                }
                if (globalTransactions.isEmpty()) {
                    item {
                        AdminGlassCard {
                            Text("Tap History on any player above or await live transactions.", style = MaterialTheme.typography.bodySmall, color = AdminTextSecondary)
                        }
                    }
                } else {
                    items(globalTransactions.take(15), key = { it.id.ifBlank { it.userId + it.title + it.createdAt?.nanoseconds } }) { tx ->
                        AdminGlassCard(contentPadding = PaddingValues(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.title, style = MaterialTheme.typography.labelLarge, color = AdminTextPrimary)
                                    Text("${tx.category} • UID ${tx.userId.take(8)} • ${formatTimestampShort(tx.createdAt)}", style = MaterialTheme.typography.labelSmall, color = AdminTextSecondary)
                                }
                                Text(
                                    text = "${if (tx.amount >= 0) "+" else ""}${tx.amount} ${tx.currency.take(1)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (tx.amount >= 0) AdminEmerald else AdminRed
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                item {
                    AdminGlassCard(borderColor = AdminGold.copy(alpha = 0.5f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Daily, Match & Referral Rewards", style = MaterialTheme.typography.titleMedium, color = AdminGold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AdminNumberField(dailyBaseDraft, { dailyBaseDraft = it }, "Daily Day 1", Modifier.weight(1f))
                                AdminNumberField(grandChestDraft, { grandChestDraft = it }, "Day 7 Chest", Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AdminNumberField(matchWinCoinsDraft, { matchWinCoinsDraft = it }, "Match Win Coins", Modifier.weight(1f))
                                AdminNumberField(matchWinXpDraft, { matchWinXpDraft = it }, "Match Win XP", Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AdminNumberField(referralDraft, { referralDraft = it }, "Referral Reward", Modifier.weight(1f))
                                AdminNumberField(jackpotDraft, { jackpotDraft = it }, "Wheel Jackpot", Modifier.weight(1f))
                            }
                            AdminNumberField(welcomeDraft, { welcomeDraft = it }, "New Account Welcome Coins", Modifier.fillMaxWidth())

                            Ultra3DCompactButton(
                                text = "Save Economy Config",
                                onClick = { confirmRewardSave = true },
                                topColor = AdminGold,
                                bottomColor = AdminGoldDeep,
                                lipColor = AdminObsidian,
                                textColor = AdminObsidian,
                                borderColor = Color.White.copy(alpha = 0.7f),
                                leadingGlyph = Ultra3DGlyph.SAVE,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_economy_rewards_btn")
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmRewardSave) {
        AlertDialog(
            onDismissRequest = { confirmRewardSave = false },
            containerColor = AdminSurface,
            title = { Text("Confirm Economy Update", color = AdminGold) },
            text = {
                Text(
                    "Update global daily, match win, and referral reward parameters on the backend? This action will be recorded in the audit log.",
                    color = AdminTextSecondary
                )
            },
            confirmButton = {
                Ultra3DCompactButton(
                    text = "Confirm & Log",
                    onClick = {
                        confirmRewardSave = false
                        onSaveRewardConfig(
                            rewardConfig.copy(
                                welcomeCoins = welcomeDraft.toIntOrNull() ?: 5000,
                                dailyBaseCoins = dailyBaseDraft.toIntOrNull() ?: 500,
                                dailyGrandChestCoins = grandChestDraft.toIntOrNull() ?: 15000,
                                matchWinBonusCoins = matchWinCoinsDraft.toIntOrNull() ?: 250,
                                matchWinXp = matchWinXpDraft.toIntOrNull() ?: 250,
                                referralRewardCoins = referralDraft.toIntOrNull() ?: 1000,
                                wheelJackpotCoins = jackpotDraft.toIntOrNull() ?: 10000
                            )
                        )
                    },
                    topColor = AdminGold,
                    bottomColor = AdminGoldDeep,
                    lipColor = AdminObsidian,
                    textColor = AdminObsidian,
                    borderColor = Color.White.copy(alpha = 0.7f)
                )
            },
            dismissButton = {
                TextButton(onClick = { confirmRewardSave = false }) { Text("Cancel", color = AdminTextSecondary) }
            }
        )
    }

    grantTarget?.let { target ->
        GrantCurrencyDialog(
            player = target,
            onDismiss = { grantTarget = null },
            onConfirm = { currency, amount, reason ->
                onGrantCoins(target.userId, currency, amount, reason)
                grantTarget = null
            }
        )
    }

    ledgerTarget?.let { target ->
        InspectTransactionsDialog(
            player = target,
            transactions = inspectedTx,
            onDismiss = { ledgerTarget = null }
        )
    }
}

@Composable
internal fun PlayerDetailDialog(
    player: UserProfile,
    onlineStatus: String,
    matchHistory: List<MatchRoom>,
    onInspectLedger: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AdminSurface,
        title = { Text("${player.displayName} (${player.playerCode})", color = AdminGold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Account Type: ${player.accountType}", color = AdminTextPrimary, style = MaterialTheme.typography.bodySmall)
                Text("Presence Status: $onlineStatus", color = AdminEmerald, style = MaterialTheme.typography.bodySmall)
                Text("Registered: ${formatTimestampShort(player.createdAt)}", color = AdminTextSecondary, style = MaterialTheme.typography.bodySmall)
                if (player.linkedEmail.isNotBlank()) {
                    Text("Email: ${player.linkedEmail}", color = AdminCyan, style = MaterialTheme.typography.bodySmall)
                }
                Text("Wallet: ${player.coins} Coins • ${player.diamonds} Diamonds", color = AdminGold, style = MaterialTheme.typography.labelLarge)
                Text("Career: ${player.wins} Wins / ${player.matchesPlayed} Matches • ${player.captures} Captures", color = AdminTextPrimary, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                Text("Online Room History (${matchHistory.size})", color = AdminCyan, style = MaterialTheme.typography.labelLarge)
                if (matchHistory.isEmpty()) {
                    Text("No online rooms recorded yet.", color = AdminTextSecondary, style = MaterialTheme.typography.bodySmall)
                } else {
                    matchHistory.take(5).forEach { r ->
                        Text("• ${r.roomCode} (${r.maxPlayers}P) — ${r.status}", color = AdminTextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Ultra3DCompactButton(
                text = "Coin Ledger",
                onClick = onInspectLedger,
                topColor = AdminCyan,
                bottomColor = AdminElectricBlue,
                lipColor = AdminObsidian,
                textColor = AdminObsidian,
                borderColor = Color.White.copy(alpha = 0.65f),
                leadingGlyph = Ultra3DGlyph.WALLET
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = AdminTextSecondary) }
        }
    )
}

@Composable
internal fun GrantCurrencyDialog(
    player: UserProfile,
    onDismiss: () -> Unit,
    onConfirm: (currency: String, amount: Int, reason: String) -> Unit
) {
    var currency by remember { mutableStateOf("COINS") }
    var amountText by remember { mutableStateOf("5000") }
    var reason by remember { mutableStateOf("Royal Promotional Bonus") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AdminSurface,
        title = { Text("Issue Promotional Reward", color = AdminGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Target: ${player.displayName} (${player.playerCode})", color = AdminTextSecondary, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Ultra3DChip(
                        selected = currency == "COINS",
                        onClick = { currency = "COINS" },
                        selectedTopColor = AdminGold,
                        selectedBottomColor = AdminGoldDeep,
                        selectedLipColor = AdminObsidian,
                        unselectedTopColor = AdminSurfaceAlt,
                        unselectedBottomColor = AdminCharcoal,
                        unselectedLipColor = AdminObsidian,
                        label = { Text("Coins", color = if (currency == "COINS") AdminObsidian else AdminTextPrimary) }
                    )
                    Ultra3DChip(
                        selected = currency == "DIAMONDS",
                        onClick = { currency = "DIAMONDS" },
                        selectedTopColor = AdminCyan,
                        selectedBottomColor = AdminElectricBlue,
                        selectedLipColor = AdminObsidian,
                        unselectedTopColor = AdminSurfaceAlt,
                        unselectedBottomColor = AdminCharcoal,
                        unselectedLipColor = AdminObsidian,
                        label = { Text("Diamonds", color = if (currency == "DIAMONDS") AdminObsidian else AdminTextPrimary) }
                    )
                }
                AdminNumberField(amountText, { amountText = it }, "Amount (1 - 1,000,000)", Modifier.fillMaxWidth())
                AdminTextField(reason, { reason = it }, "Server Audit Reason")
            }
        },
        confirmButton = {
            Ultra3DCompactButton(
                text = "Grant & Log",
                onClick = {
                    val amt = amountText.toIntOrNull() ?: 0
                    if (amt > 0 && reason.trim().length >= 3) {
                        onConfirm(currency, amt, reason)
                    }
                },
                topColor = AdminGold,
                bottomColor = AdminGoldDeep,
                lipColor = AdminObsidian,
                textColor = AdminObsidian,
                borderColor = Color.White.copy(alpha = 0.7f),
                leadingGlyph = Ultra3DGlyph.GIFT
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = AdminTextSecondary) }
        }
    )
}

@Composable
internal fun SuspendAccountDialog(
    player: UserProfile,
    onDismiss: () -> Unit,
    onConfirm: (reason: String) -> Unit
) {
    var reason by remember { mutableStateOf("Fair-play or chat policy violation") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AdminSurface,
        title = { Text(if (player.suspended) "Restore Player Account" else "Suspend Player Account", color = if (player.suspended) AdminEmerald else AdminRed) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${player.displayName} (${player.playerCode})", color = AdminTextPrimary)
                if (!player.suspended) {
                    AdminTextField(reason, { reason = it }, "Suspension Reason")
                } else {
                    Text("This will immediately restore access to matches & rewards.", color = AdminTextSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Ultra3DCompactButton(
                text = if (player.suspended) "Restore Account" else "Confirm Suspend",
                onClick = { onConfirm(reason) },
                topColor = if (player.suspended) AdminEmerald else AdminRed,
                bottomColor = if (player.suspended) Color(0xFF047857) else Color(0xFF991B1B),
                lipColor = AdminObsidian,
                textColor = if (player.suspended) AdminObsidian else AdminTextPrimary,
                borderColor = Color.White.copy(alpha = 0.6f)
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = AdminTextSecondary) }
        }
    )
}

@Composable
internal fun InspectTransactionsDialog(
    player: UserProfile,
    transactions: List<WalletTransaction>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AdminSurface,
        title = { Text("Ledger: ${player.displayName}", color = AdminCyan) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (transactions.isEmpty()) {
                    Text("No transactions recorded yet.", color = AdminTextSecondary)
                } else {
                    transactions.forEach { tx ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(AdminSurfaceAlt)
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.title, color = AdminTextPrimary, style = MaterialTheme.typography.labelLarge)
                                Text(tx.category, color = AdminTextSecondary, style = MaterialTheme.typography.labelSmall)
                            }
                            Text(
                                text = "${if (tx.amount >= 0) "+" else ""}${tx.amount} ${tx.currency.take(1)}",
                                color = if (tx.amount >= 0) AdminEmerald else AdminRed,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = AdminCyan) }
        }
    )
}

@Composable
internal fun ResolveReportDialog(
    report: PlayerReportEntry,
    onDismiss: () -> Unit,
    onConfirm: (status: String, note: String) -> Unit
) {
    var status by remember { mutableStateOf("RESOLVED") }
    var note by remember { mutableStateOf("Reviewed by Owner") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AdminSurface,
        title = { Text("Moderate Report", color = AdminCyan) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(report.description, color = AdminTextSecondary, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Ultra3DChip(
                        selected = status == "RESOLVED",
                        onClick = { status = "RESOLVED" },
                        selectedTopColor = AdminEmerald,
                        selectedBottomColor = Color(0xFF047857),
                        selectedLipColor = AdminObsidian,
                        unselectedTopColor = AdminSurfaceAlt,
                        unselectedBottomColor = AdminCharcoal,
                        unselectedLipColor = AdminObsidian,
                        label = { Text("Resolve", color = if (status == "RESOLVED") AdminObsidian else AdminTextPrimary) }
                    )
                    Ultra3DChip(
                        selected = status == "DISMISSED",
                        onClick = { status = "DISMISSED" },
                        selectedTopColor = AdminCyan,
                        selectedBottomColor = AdminElectricBlue,
                        selectedLipColor = AdminObsidian,
                        unselectedTopColor = AdminSurfaceAlt,
                        unselectedBottomColor = AdminCharcoal,
                        unselectedLipColor = AdminObsidian,
                        label = { Text("Dismiss", color = if (status == "DISMISSED") AdminObsidian else AdminTextPrimary) }
                    )
                }
                AdminTextField(note, { note = it }, "Moderator Note")
            }
        },
        confirmButton = {
            Ultra3DCompactButton(
                text = "Save Decision",
                onClick = { onConfirm(status, note) },
                topColor = AdminCyan,
                bottomColor = AdminElectricBlue,
                lipColor = AdminObsidian,
                textColor = AdminObsidian,
                borderColor = Color.White.copy(alpha = 0.65f)
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = AdminTextSecondary) }
        }
    )
}
