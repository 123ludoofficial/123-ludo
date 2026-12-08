package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.LeaderboardEntry
import com.example.model.MatchRoom
import com.example.model.UserProfile
import com.example.ui.components.Ultra3DCompactButton
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.example.ui.components.Ultra3DIconBezel
import com.example.viewmodel.OwnerAdminViewModel
import kotlinx.coroutines.launch

private enum class OwnerNavTab(
    val label: String,
    val glyph: Ultra3DGlyph,
    val tag: String
) {
    DASHBOARD("Dashboard", Ultra3DGlyph.ANALYTICS, "admin_tab_dashboard"),
    PLAYERS("Players", Ultra3DGlyph.SOCIAL, "admin_tab_players"),
    GAMES("Games", Ultra3DGlyph.DICE, "admin_tab_games"),
    ECONOMY("Economy", Ultra3DGlyph.WALLET, "admin_tab_economy"),
    SETTINGS("Settings", Ultra3DGlyph.SETTINGS, "admin_tab_settings")
}

@Composable
fun OwnerAdminPanelScreen(
    ownerProfile: UserProfile,
    adminViewModel: OwnerAdminViewModel,
    leaderboardEntries: List<LeaderboardEntry> = emptyList(),
    onBack: () -> Unit,
    onLaunchPrivateTestMatch: (MatchRoom) -> Unit
) {
    val isVerifiedOwner by adminViewModel.isVerifiedOwner.collectAsStateWithLifecycle()
    val isVerificationComplete by adminViewModel.isVerificationComplete.collectAsStateWithLifecycle()
    val isSessionExpired by adminViewModel.isSessionExpired.collectAsStateWithLifecycle()

    BackHandler { onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(AdminObsidian, AdminCharcoal, AdminObsidian))
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        if (!isVerificationComplete) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = AdminCyan)
                Spacer(Modifier.height(12.dp))
                Text("Verifying Owner Authority...", color = AdminTextPrimary, style = MaterialTheme.typography.titleMedium)
            }
            return@Box
        }

        if (!isVerifiedOwner) {
            LaunchedEffect(Unit) {
                adminViewModel.reportUnauthorizedNavigationAttempt("ROUTE_OWNER_PANEL")
            }
            UnauthorizedOwnerBlockedScreen(onBack = onBack)
            return@Box
        }

        if (isSessionExpired) {
            SessionExpiredLockScreen(
                onReverify = { adminViewModel.refreshOwnerSession() },
                onBack = onBack
            )
            return@Box
        }

        val stats by adminViewModel.dashboardStats.collectAsStateWithLifecycle()
        val analytics by adminViewModel.analyticsSnapshot.collectAsStateWithLifecycle()
        val users by adminViewModel.users.collectAsStateWithLifecycle()
        val rooms by adminViewModel.matchRooms.collectAsStateWithLifecycle()
        val voiceRooms by adminViewModel.voiceRooms.collectAsStateWithLifecycle()
        val diceConfig by adminViewModel.diceConfig.collectAsStateWithLifecycle()
        val auditLogs by adminViewModel.auditLogs.collectAsStateWithLifecycle()
        val securityAlerts by adminViewModel.securityAlerts.collectAsStateWithLifecycle()
        val reports by adminViewModel.reports.collectAsStateWithLifecycle()
        val events by adminViewModel.managedEvents.collectAsStateWithLifecycle()
        val rewardConfig by adminViewModel.rewardConfig.collectAsStateWithLifecycle()
        val announcements by adminViewModel.announcements.collectAsStateWithLifecycle()
        val inspectedTx by adminViewModel.inspectedTransactions.collectAsStateWithLifecycle()
        val globalTx by adminViewModel.globalTransactions.collectAsStateWithLifecycle()
        val suspiciousTx by adminViewModel.suspiciousTransactions.collectAsStateWithLifecycle()
        val duplicateClusters by adminViewModel.duplicateClusters.collectAsStateWithLifecycle()
        val hasCustomClaim by adminViewModel.hasCustomClaim.collectAsStateWithLifecycle()
        val twoFactorCount by adminViewModel.twoFactorCount.collectAsStateWithLifecycle()
        val sessionSecsRemaining by adminViewModel.sessionSecondsRemaining.collectAsStateWithLifecycle()

        var selectedTab by remember { mutableStateOf(OwnerNavTab.DASHBOARD) }
        val scope = rememberCoroutineScope()

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 480.dp),
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    AdminGlassCard(borderColor = AdminCyan.copy(alpha = 0.45f), contentPadding = PaddingValues(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Ultra3DIconBezel(
                                    glyph = Ultra3DGlyph.BACK,
                                    contentDescription = "Back",
                                    onClick = onBack,
                                    testTag = "admin_back_button",
                                    size = 38.dp,
                                    iconSize = 18.dp,
                                    topColor = AdminSurfaceAlt,
                                    bottomColor = AdminCharcoal,
                                    lipColor = AdminObsidian,
                                    borderColor = AdminCyan.copy(alpha = 0.65f),
                                    accentColor = AdminTextPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Ultra3DIcon(
                                            glyph = Ultra3DGlyph.SHIELD,
                                            accentColor = AdminGold,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = "SUPER OWNER CENTER",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                            color = AdminGold
                                        )
                                    }
                                    val mins = (sessionSecsRemaining / 60).coerceAtLeast(0)
                                    val secs = (sessionSecsRemaining % 60).coerceAtLeast(0)
                                    Text(
                                        text = "${ownerProfile.linkedEmail.ifBlank { ownerProfile.playerCode }} • ${String.format("%02d:%02d", mins, secs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AdminTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            AdminStatusPill(
                                label = stats.serverStatus,
                                color = when (stats.serverStatus) {
                                    "ONLINE" -> AdminEmerald
                                    "DEGRADED" -> AdminAmber
                                    else -> AdminRed
                                }
                            )
                        }
                    }
                }
            },
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.2.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(AdminBorder, AdminCyan.copy(alpha = 0.7f), AdminGold.copy(alpha = 0.7f), AdminBorder)
                                )
                            )
                    )
                    NavigationBar(
                        containerColor = AdminSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        OwnerNavTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    adminViewModel.touchSessionActivity()
                                    selectedTab = tab
                                },
                                icon = {
                                    Ultra3DIcon(
                                        glyph = tab.glyph,
                                        accentColor = if (selected) AdminGold else AdminTextSecondary,
                                        secondaryColor = if (selected) AdminCyan else AdminBorder,
                                        animated = selected,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = AdminGold,
                                    selectedTextColor = AdminGold,
                                    indicatorColor = AdminElectricBlue.copy(alpha = 0.28f),
                                    unselectedIconColor = AdminTextSecondary,
                                    unselectedTextColor = AdminTextSecondary
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                when (selectedTab) {
                    OwnerNavTab.DASHBOARD -> OwnerDashboardAnalyticsTab(
                        stats = stats,
                        analytics = analytics,
                        users = users,
                        rooms = rooms,
                        auditLogs = auditLogs,
                        securityAlerts = securityAlerts
                    )
                    OwnerNavTab.PLAYERS -> PlayersManagementTab(
                        users = users,
                        leaderboard = leaderboardEntries,
                        rooms = rooms,
                        reports = reports,
                        inspectedTx = inspectedTx,
                        onInspectTransactions = { uid -> adminViewModel.inspectPlayerTransactions(uid) },
                        onGrantCoins = { uid, currency, amount, reason ->
                            adminViewModel.grantPromotionalReward(uid, currency, amount, reason)
                        },
                        onToggleSuspension = { uid, suspend, reason ->
                            adminViewModel.toggleSuspension(uid, suspend, reason)
                        },
                        onResolveReport = { reportId, status, note ->
                            adminViewModel.resolveReport(reportId, status, note)
                        }
                    )
                    OwnerNavTab.GAMES -> GamesAndDiceTab(
                        ownerProfile = ownerProfile,
                        rooms = rooms,
                        voiceRooms = voiceRooms,
                        diceConfig = diceConfig,
                        rewardConfig = rewardConfig,
                        events = events,
                        auditLogs = auditLogs,
                        securityAlerts = securityAlerts,
                        onConfigureDice = { enabled, value, roomId, skin ->
                            adminViewModel.configureTestDice(enabled, value, roomId, skin)
                        },
                        onResetDice = { roomId -> adminViewModel.resetTestDice(roomId) },
                        onCreatePrivateTestMatch = { forcedVal, maxP ->
                            scope.launch {
                                adminViewModel.createPrivateTestMatch(ownerProfile, forcedVal, maxP)
                                    .onSuccess { room -> onLaunchPrivateTestMatch(room) }
                            }
                        },
                        onEnterTestRoom = { room -> onLaunchPrivateTestMatch(room) },
                        onCloseRoom = { roomId, reason -> adminViewModel.closeRoom(roomId, reason) },
                        onCloseVoiceRoom = { roomId, reason -> adminViewModel.closeVoiceRoom(roomId, reason) },
                        onSaveRewardConfig = { cfg -> adminViewModel.saveRewardConfig(cfg) },
                        onSaveEvent = { id, title, sub, badge, coins, gems, target, metric, active, evType, stake, startD, endD ->
                            adminViewModel.saveEvent(
                                id, title, sub, badge, coins, gems, target, metric, active,
                                evType, stake, startD, endD
                            )
                        }
                    )
                    OwnerNavTab.ECONOMY -> EconomyManagementTab(
                        users = users,
                        totalCoinsCirculation = stats.totalCoinsInCirculation,
                        globalTransactions = globalTx,
                        suspiciousTransactions = suspiciousTx,
                        inspectedTx = inspectedTx,
                        rewardConfig = rewardConfig,
                        onInspectTransactions = { uid -> adminViewModel.inspectPlayerTransactions(uid) },
                        onGrantCoins = { uid, currency, amount, reason ->
                            adminViewModel.grantPromotionalReward(uid, currency, amount, reason)
                        },
                        onSaveRewardConfig = { cfg -> adminViewModel.saveRewardConfig(cfg) }
                    )
                    OwnerNavTab.SETTINGS -> SystemAndSecurityTab(
                        ownerProfile = ownerProfile,
                        rewardConfig = rewardConfig,
                        announcements = announcements,
                        reports = reports,
                        auditLogs = auditLogs,
                        securityAlerts = securityAlerts,
                        suspiciousTransactions = suspiciousTx,
                        duplicateClusters = duplicateClusters,
                        hasCustomClaim = hasCustomClaim,
                        twoFactorCount = twoFactorCount,
                        sessionSecondsRemaining = sessionSecsRemaining,
                        onSaveRewardConfig = { cfg -> adminViewModel.saveRewardConfig(cfg) },
                        onPublishAnnouncement = { id, title, msg, prio, active ->
                            adminViewModel.publishAnnouncement(id, title, msg, prio, active)
                        },
                        onResolveReport = { reportId, status, note ->
                            adminViewModel.resolveReport(reportId, status, note)
                        },
                        onRefreshOwnerSession = { adminViewModel.refreshOwnerSession() }
                    )
                }
            }
        }
    }
}

@Composable
private fun UnauthorizedOwnerBlockedScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 460.dp)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .shadow(12.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(AdminRed.copy(alpha = 0.34f), AdminCharcoal)))
                .border(2.dp, AdminRed, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Ultra3DIcon(glyph = Ultra3DGlyph.LOCK, accentColor = AdminRed, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("OWNER ACCESS RESTRICTED", style = MaterialTheme.typography.titleLarge, color = AdminRed)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "This Enterprise Owner Control Center requires verified Owner authentication. This unauthorized attempt has been logged.",
            style = MaterialTheme.typography.bodyMedium,
            color = AdminTextSecondary
        )
        Spacer(Modifier.height(20.dp))
        Ultra3DCompactButton(
            text = "Return Safely",
            onClick = onBack,
            topColor = AdminCyan,
            bottomColor = AdminElectricBlue,
            lipColor = AdminObsidian,
            textColor = AdminObsidian,
            borderColor = Color.White.copy(alpha = 0.65f),
            leadingGlyph = Ultra3DGlyph.BACK,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("unauthorized_admin_back_btn")
        )
    }
}

@Composable
private fun SessionExpiredLockScreen(
    onReverify: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 460.dp)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(70.dp)
                .shadow(12.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(AdminGold.copy(alpha = 0.36f), AdminCharcoal)))
                .border(1.8.dp, AdminGold, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Ultra3DIcon(glyph = Ultra3DGlyph.LOCK, accentColor = AdminGold, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("OWNER SESSION EXPIRED", style = MaterialTheme.typography.titleLarge, color = AdminGold)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "For security, inactive Owner Control Center sessions automatically expire after 15 minutes. Re-verify your Firebase session to continue.",
            style = MaterialTheme.typography.bodyMedium,
            color = AdminTextSecondary
        )
        Spacer(Modifier.height(20.dp))
        Ultra3DCompactButton(
            text = "Re-Verify Owner Session",
            onClick = onReverify,
            topColor = AdminGold,
            bottomColor = AdminGoldDeep,
            lipColor = AdminObsidian,
            textColor = AdminObsidian,
            borderColor = Color.White.copy(alpha = 0.7f),
            leadingGlyph = Ultra3DGlyph.SHIELD,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reverify_expired_session_btn")
        )
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onBack) {
            Text("Exit Control Center", color = AdminTextSecondary)
        }
    }
}
