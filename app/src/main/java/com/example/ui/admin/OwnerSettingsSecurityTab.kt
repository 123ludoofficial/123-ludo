package com.example.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.OwnerAdminPolicy
import com.example.model.AnnouncementEntry
import com.example.model.AuditLogEntry
import com.example.model.PlayerReportEntry
import com.example.model.RewardConfigEntry
import com.example.model.SecurityAlertEntry
import com.example.model.UserProfile
import com.example.model.WalletTransaction
import com.example.ui.components.Ultra3DChip
import com.example.ui.components.Ultra3DCompactButton
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.example.ui.components.Ultra3DSwitch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SystemAndSecurityTab(
    ownerProfile: UserProfile,
    rewardConfig: RewardConfigEntry,
    announcements: List<AnnouncementEntry>,
    reports: List<PlayerReportEntry>,
    auditLogs: List<AuditLogEntry>,
    securityAlerts: List<SecurityAlertEntry>,
    suspiciousTransactions: List<WalletTransaction>,
    duplicateClusters: List<OwnerAdminPolicy.DuplicateAccountCluster>,
    hasCustomClaim: Boolean,
    twoFactorCount: Int,
    sessionSecondsRemaining: Int,
    onSaveRewardConfig: (RewardConfigEntry) -> Unit,
    onPublishAnnouncement: (id: String?, title: String, msg: String, priority: String, active: Boolean) -> Unit,
    onResolveReport: (reportId: String, status: String, note: String) -> Unit,
    onRefreshOwnerSession: () -> Unit
) {
    var subTab by remember { mutableStateOf("SYSTEM") }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AdminSegmentedSubTabs(
            tabs = listOf(
                "SYSTEM" to "System",
                "SECURITY" to "Reports & Security",
                "SESSION" to "Auth & 2FA"
            ),
            selectedKey = subTab,
            onSelect = { subTab = it },
            accent = AdminCyan
        )

        when (subTab) {
            "SYSTEM" -> SystemConfigSection(
                rewardConfig = rewardConfig,
                announcements = announcements,
                onSaveRewardConfig = onSaveRewardConfig,
                onPublishAnnouncement = onPublishAnnouncement
            )
            "SECURITY" -> SecurityAndReportsSection(
                reports = reports,
                auditLogs = auditLogs,
                securityAlerts = securityAlerts,
                suspiciousTransactions = suspiciousTransactions,
                duplicateClusters = duplicateClusters,
                onResolveReport = onResolveReport
            )
            else -> OwnerAuthSessionSection(
                ownerProfile = ownerProfile,
                hasCustomClaim = hasCustomClaim,
                twoFactorCount = twoFactorCount,
                sessionSecondsRemaining = sessionSecondsRemaining,
                onRefreshOwnerSession = onRefreshOwnerSession
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SystemConfigSection(
    rewardConfig: RewardConfigEntry,
    announcements: List<AnnouncementEntry>,
    onSaveRewardConfig: (RewardConfigEntry) -> Unit,
    onPublishAnnouncement: (id: String?, title: String, msg: String, priority: String, active: Boolean) -> Unit
) {
    var annTitle by remember { mutableStateOf("") }
    var annMessage by remember { mutableStateOf("") }
    var annPriority by remember { mutableStateOf("INFO") }

    var statusDraft by remember(rewardConfig.serverStatus) { mutableStateOf(rewardConfig.serverStatus) }
    var maintDraft by remember(rewardConfig.maintenanceMode) { mutableStateOf(rewardConfig.maintenanceMode) }
    var notifDraft by remember(rewardConfig.notificationsEnabled) { mutableStateOf(rewardConfig.notificationsEnabled) }
    var modesDraft by remember(rewardConfig.supportedModes) { mutableStateOf(rewardConfig.supportedModes) }
    var showConfirmSave by remember { mutableStateOf(false) }

    val allModes = listOf(
        "ONLINE_2P" to "Online 2P",
        "ONLINE_4P" to "Online 4P",
        "VS_BOT" to "Vs Computer",
        "LOCAL_PASS" to "Local Pass & Play"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item {
            AdminGlassCard(borderColor = AdminCyan.copy(alpha = 0.5f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Ultra3DIcon(Ultra3DGlyph.BELL, accentColor = AdminCyan, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Broadcast Game Announcement", style = MaterialTheme.typography.titleMedium, color = AdminCyan)
                    }
                    AdminTextField(annTitle, { annTitle = it }, "Title (e.g. Weekend Royal Cup)")
                    AdminTextField(annMessage, { annMessage = it }, "Announcement body")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("INFO", "EVENT", "MAINTENANCE").forEach { prio ->
                            val selected = annPriority == prio
                            Ultra3DChip(
                                selected = selected,
                                onClick = { annPriority = prio },
                                selectedTopColor = AdminCyan,
                                selectedBottomColor = AdminElectricBlue,
                                selectedLipColor = AdminObsidian,
                                unselectedTopColor = AdminSurfaceAlt,
                                unselectedBottomColor = AdminCharcoal,
                                unselectedLipColor = AdminObsidian,
                                label = { Text(prio, color = if (selected) AdminObsidian else AdminTextPrimary) }
                            )
                        }
                    }
                    Ultra3DCompactButton(
                        text = "Publish Announcement",
                        onClick = {
                            if (annTitle.isNotBlank() && annMessage.isNotBlank()) {
                                onPublishAnnouncement(null, annTitle, annMessage, annPriority, true)
                                annTitle = ""
                                annMessage = ""
                            }
                        },
                        topColor = AdminCyan,
                        bottomColor = AdminElectricBlue,
                        lipColor = AdminObsidian,
                        textColor = AdminObsidian,
                        borderColor = Color.White.copy(alpha = 0.65f),
                        leadingGlyph = Ultra3DGlyph.SEND,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("publish_announcement_btn")
                    )
                    announcements.take(3).forEach { ann ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${if (ann.active) "[LIVE]" else "[OFF]"} ${ann.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ann.active) AdminEmerald else AdminTextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                onPublishAnnouncement(ann.id, ann.title, ann.message, ann.priority, !ann.active)
                            }) {
                                Text(if (ann.active) "Hide" else "Activate", color = AdminGold)
                            }
                        }
                    }
                }
            }
        }

        item {
            AdminGlassCard(borderColor = AdminEmerald.copy(alpha = 0.5f)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Server Health, Modes & Notifications", style = MaterialTheme.typography.titleMedium, color = AdminEmerald)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ONLINE", "DEGRADED", "MAINTENANCE").forEach { st ->
                            val selected = statusDraft == st
                            Ultra3DChip(
                                selected = selected,
                                onClick = { statusDraft = st },
                                selectedTopColor = if (st == "ONLINE") AdminEmerald else if (st == "DEGRADED") AdminAmber else AdminRed,
                                selectedBottomColor = if (st == "ONLINE") Color(0xFF047857) else if (st == "DEGRADED") Color(0xFFB45309) else Color(0xFF991B1B),
                                selectedLipColor = AdminObsidian,
                                unselectedTopColor = AdminSurfaceAlt,
                                unselectedBottomColor = AdminCharcoal,
                                unselectedLipColor = AdminObsidian,
                                label = { Text(st, color = if (selected) AdminObsidian else AdminTextPrimary) }
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Maintenance Mode Lock", color = AdminTextPrimary, style = MaterialTheme.typography.bodyMedium)
                        Ultra3DSwitch(
                            checked = maintDraft,
                            onCheckedChange = { maintDraft = it },
                            activeTrackTop = AdminRed,
                            activeTrackBottom = Color(0xFF991B1B)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Global Push/Reward Notifications", color = AdminTextPrimary, style = MaterialTheme.typography.bodyMedium)
                        Ultra3DSwitch(
                            checked = notifDraft,
                            onCheckedChange = { notifDraft = it },
                            activeTrackTop = AdminEmerald,
                            activeTrackBottom = Color(0xFF047857)
                        )
                    }
                    Text("Supported Game Modes", style = MaterialTheme.typography.labelLarge, color = AdminGold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        allModes.forEach { (key, label) ->
                            val enabled = key in modesDraft
                            Ultra3DChip(
                                selected = enabled,
                                onClick = {
                                    modesDraft = if (enabled && modesDraft.size > 1) {
                                        modesDraft - key
                                    } else if (!enabled) {
                                        modesDraft + key
                                    } else modesDraft
                                },
                                selectedTopColor = AdminCyan,
                                selectedBottomColor = AdminElectricBlue,
                                selectedLipColor = AdminObsidian,
                                unselectedTopColor = AdminSurfaceAlt,
                                unselectedBottomColor = AdminCharcoal,
                                unselectedLipColor = AdminObsidian,
                                label = { Text(label, color = if (enabled) AdminObsidian else AdminTextPrimary) }
                            )
                        }
                    }
                    Ultra3DCompactButton(
                        text = "Apply System Settings",
                        onClick = { showConfirmSave = true },
                        topColor = AdminEmerald,
                        bottomColor = Color(0xFF047857),
                        lipColor = AdminObsidian,
                        textColor = AdminObsidian,
                        borderColor = Color.White.copy(alpha = 0.7f),
                        leadingGlyph = Ultra3DGlyph.SAVE,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_reward_config_btn")
                    )
                }
            }
        }

        item {
            AdminGlassCard(borderColor = AdminBorder) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Application Build Telemetry", style = MaterialTheme.typography.titleSmall, color = AdminGold)
                    Text("App Version: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.bodySmall, color = AdminTextPrimary)
                    Text("Package ID: ${BuildConfig.APPLICATION_ID}", style = MaterialTheme.typography.labelSmall, color = AdminTextSecondary)
                    Text("Platform Target: Android Smartphone Exclusive (9:16)", style = MaterialTheme.typography.labelSmall, color = AdminCyan)
                }
            }
        }
    }

    if (showConfirmSave) {
        AlertDialog(
            onDismissRequest = { showConfirmSave = false },
            containerColor = AdminSurface,
            title = { Text("Confirm System Update", color = if (maintDraft) AdminRed else AdminEmerald) },
            text = {
                Text(
                    if (maintDraft) "Maintenance Mode is ON ($statusDraft). Confirm applying global server settings and logging this action?"
                    else "Save updated server status ($statusDraft), modes, and notification preferences to backend?",
                    color = AdminTextSecondary
                )
            },
            confirmButton = {
                Ultra3DCompactButton(
                    text = "Confirm & Log",
                    onClick = {
                        showConfirmSave = false
                        onSaveRewardConfig(
                            rewardConfig.copy(
                                maintenanceMode = maintDraft,
                                serverStatus = statusDraft,
                                notificationsEnabled = notifDraft,
                                supportedModes = modesDraft
                            )
                        )
                    },
                    topColor = if (maintDraft) AdminRed else AdminEmerald,
                    bottomColor = if (maintDraft) Color(0xFF991B1B) else Color(0xFF047857),
                    lipColor = AdminObsidian,
                    textColor = if (maintDraft) AdminTextPrimary else AdminObsidian,
                    borderColor = Color.White.copy(alpha = 0.65f)
                )
            },
            dismissButton = {
                TextButton(onClick = { showConfirmSave = false }) { Text("Cancel", color = AdminTextSecondary) }
            }
        )
    }
}

@Composable
private fun SecurityAndReportsSection(
    reports: List<PlayerReportEntry>,
    auditLogs: List<AuditLogEntry>,
    securityAlerts: List<SecurityAlertEntry>,
    suspiciousTransactions: List<WalletTransaction>,
    duplicateClusters: List<OwnerAdminPolicy.DuplicateAccountCluster>,
    onResolveReport: (reportId: String, status: String, note: String) -> Unit
) {
    var reportTarget by remember { mutableStateOf<PlayerReportEntry?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item {
            AdminGlassCard(borderColor = if (duplicateClusters.isNotEmpty()) AdminAmber else AdminEmerald) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Duplicate Account Detection (${duplicateClusters.size})", style = MaterialTheme.typography.titleSmall, color = AdminGold)
                    if (duplicateClusters.isEmpty()) {
                        Text("No colliding emails or rapid duplicate clusters detected.", style = MaterialTheme.typography.bodySmall, color = AdminTextSecondary)
                    } else {
                        duplicateClusters.take(4).forEach { cluster ->
                            Text("• ${cluster.reason}: ${cluster.users.joinToString { it.playerCode }}", style = MaterialTheme.typography.bodySmall, color = AdminAmber)
                        }
                    }
                }
            }
        }

        item {
            AdminGlassCard(borderColor = if (suspiciousTransactions.isNotEmpty()) AdminRed else AdminEmerald) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Abnormal Coin Transactions (${suspiciousTransactions.size})", style = MaterialTheme.typography.titleSmall, color = if (suspiciousTransactions.isNotEmpty()) AdminRed else AdminEmerald)
                    if (suspiciousTransactions.isEmpty()) {
                        Text("All recent coin & diamond ledger entries are within normal bounds.", style = MaterialTheme.typography.bodySmall, color = AdminTextSecondary)
                    } else {
                        suspiciousTransactions.take(4).forEach { tx ->
                            Text("• ${tx.title}: ${tx.amount} ${tx.currency} (${tx.userId.take(8)}...)", style = MaterialTheme.typography.bodySmall, color = AdminRed)
                        }
                    }
                }
            }
        }

        if (securityAlerts.isNotEmpty()) {
            item {
                AdminGlassCard(borderColor = AdminRed) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Ultra3DIcon(Ultra3DGlyph.WARNING, accentColor = AdminRed, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Auth Failures & Access Alerts (${securityAlerts.size})", style = MaterialTheme.typography.titleSmall, color = AdminRed)
                        }
                        securityAlerts.take(6).forEach { al ->
                            Text("• [${al.category}] ${al.route}: ${al.reason}", style = MaterialTheme.typography.bodySmall, color = AdminTextSecondary)
                        }
                    }
                }
            }
        }

        item {
            Text("Player Reports Queue (${reports.size})", style = MaterialTheme.typography.titleMedium, color = AdminGold)
        }
        if (reports.isEmpty()) {
            item {
                AdminGlassCard {
                    Text("No player reports pending.", style = MaterialTheme.typography.bodySmall, color = AdminTextSecondary)
                }
            }
        } else {
            items(reports.take(10), key = { it.id.ifBlank { it.reporterUid + it.description } }) { rep ->
                AdminGlassCard(borderColor = if (rep.status == "OPEN") AdminRed else AdminBorder) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${rep.category} • ${rep.targetPlayerCode.ifBlank { "General" }}", style = MaterialTheme.typography.labelLarge, color = AdminGold)
                            AdminStatusPill(rep.status, if (rep.status == "OPEN") AdminRed else AdminEmerald)
                        }
                        Text(rep.description, style = MaterialTheme.typography.bodySmall, color = AdminTextPrimary)
                        if (rep.status == "OPEN" || rep.status == "REVIEWED") {
                            Ultra3DCompactButton(
                                text = "Moderate",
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

        item {
            Text("Immutable Admin Audit Log (${auditLogs.size})", style = MaterialTheme.typography.titleMedium, color = AdminTextPrimary)
        }
        items(auditLogs.take(25), key = { it.id.ifBlank { it.action + it.createdAt?.nanoseconds } }) { log ->
            AuditLogRowCard(log)
        }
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
private fun OwnerAuthSessionSection(
    ownerProfile: UserProfile,
    hasCustomClaim: Boolean,
    twoFactorCount: Int,
    sessionSecondsRemaining: Int,
    onRefreshOwnerSession: () -> Unit
) {
    val mins = (sessionSecondsRemaining / 60).coerceAtLeast(0)
    val secs = (sessionSecondsRemaining % 60).coerceAtLeast(0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item {
            AdminGlassCard(borderColor = AdminGold.copy(alpha = 0.6f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Admin3DBadgeIcon(Icons.Filled.VerifiedUser, AdminGold)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Verified Super Owner Identity", style = MaterialTheme.typography.titleMedium, color = AdminGold)
                            Text(ownerProfile.linkedEmail.ifBlank { OwnerAdminPolicy.BOOTSTRAP_OWNER_EMAIL }, style = MaterialTheme.typography.bodySmall, color = AdminTextPrimary)
                        }
                    }
                    Text("Owner UID: ${ownerProfile.userId}", style = MaterialTheme.typography.labelSmall, color = AdminTextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdminStatusPill(
                            label = if (hasCustomClaim) "CUSTOM CLAIM: OWNER" else "BOOTSTRAP VERIFIED",
                            color = if (hasCustomClaim) AdminEmerald else AdminCyan
                        )
                        AdminStatusPill(
                            label = if (twoFactorCount > 0) "2FA ENROLLED ($twoFactorCount)" else "GOOGLE 2-STEP RECOMMENDED",
                            color = if (twoFactorCount > 0) AdminEmerald else AdminAmber
                        )
                    }
                }
            }
        }

        item {
            AdminGlassCard(borderColor = AdminCyan.copy(alpha = 0.55f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Ultra3DIcon(Ultra3DGlyph.SHIELD, accentColor = AdminCyan, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Automatic Session Expiration", style = MaterialTheme.typography.titleMedium, color = AdminCyan)
                    }
                    Text(
                        text = String.format("Session expires in %02d:%02d of inactivity", mins, secs),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold),
                        color = if (sessionSecondsRemaining < 120) AdminAmber else AdminEmerald
                    )
                    Text(
                        text = "Credentials are never stored in frontend code. Re-verifying forces a fresh Firebase Auth token check and logs to the immutable audit trail.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AdminTextSecondary
                    )
                    Ultra3DCompactButton(
                        text = "Re-Verify Owner Session",
                        onClick = onRefreshOwnerSession,
                        topColor = AdminCyan,
                        bottomColor = AdminElectricBlue,
                        lipColor = AdminObsidian,
                        textColor = AdminObsidian,
                        borderColor = Color.White.copy(alpha = 0.65f),
                        leadingGlyph = Ultra3DGlyph.LOCK,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("refresh_owner_session_btn")
                    )
                }
            }
        }
    }
}
