package com.example.ui.admin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.OnlinePrediction
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.OwnerAdminPolicy
import com.example.model.AuditLogEntry
import com.example.model.MatchRoom
import com.example.model.OwnerDashboardStats
import com.example.model.SecurityAlertEntry
import com.example.model.UserProfile
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon

@Composable
internal fun OwnerDashboardAnalyticsTab(
    stats: OwnerDashboardStats,
    analytics: OwnerAdminPolicy.AnalyticsSnapshot,
    users: List<UserProfile>,
    rooms: List<MatchRoom>,
    auditLogs: List<AuditLogEntry>,
    securityAlerts: List<SecurityAlertEntry>
) {
    var subTab by remember { mutableStateOf("OVERVIEW") }
    val activeRooms = remember(rooms) { rooms.filter { it.status != "FINISHED" && it.status != "CLOSED" } }
    val topHolders = remember(users) { users.sortedByDescending { it.coins }.take(5) }
    val dayLabels = remember { listOf("D-6", "D-5", "D-4", "D-3", "D-2", "Yest", "Today") }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AdminSegmentedSubTabs(
            tabs = listOf(
                "OVERVIEW" to "Live Overview",
                "ANALYTICS" to "Analytics Center"
            ),
            selectedKey = subTab,
            onSelect = { subTab = it },
            accent = AdminGold
        )

        if (subTab == "ANALYTICS") {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimatedKpiCard("Daily Active (DAU)", analytics.dailyActiveUsers, null, AdminCyan, Icons.Filled.OnlinePrediction, Modifier.weight(1f))
                        AnimatedKpiCard("Weekly Active (WAU)", analytics.weeklyActiveUsers, null, AdminEmerald, Icons.Filled.Group, Modifier.weight(1f))
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimatedKpiCard("Monthly Signups", analytics.monthlyRegistrations, null, AdminGold, Icons.Filled.PersonAdd, Modifier.weight(1f))
                        AnimatedKpiCard("Completion Rate", analytics.matchCompletionRatePct, "${analytics.matchCompletionRatePct}%", AdminElectricBlue, Icons.Filled.Analytics, Modifier.weight(1f))
                    }
                }

                item {
                    AdminGlassCard(borderColor = AdminCyan.copy(alpha = 0.5f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("7-Day Registrations & Active Player Trend", style = MaterialTheme.typography.titleMedium, color = AdminCyan)
                            Text("Bars = New Accounts • Gold Line = Daily Active Players", style = MaterialTheme.typography.labelSmall, color = AdminTextSecondary)
                            AdminVerticalBarChart(
                                values = analytics.dailyRegBuckets.mapIndexed { idx, reg ->
                                    maxOf(reg.toFloat(), analytics.onlineTrendBuckets.getOrElse(idx) { 0 }.toFloat())
                                },
                                labels = dayLabels,
                                barColor = AdminElectricBlue,
                                secondaryLineColor = AdminGold
                            )
                        }
                    }
                }

                item {
                    AdminGlassCard(borderColor = AdminGold.copy(alpha = 0.5f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("7-Day Coin Economy Volume Trend", style = MaterialTheme.typography.titleMedium, color = AdminGold)
                            val totalVol = analytics.coinEconomyBuckets.sum()
                            Text("7-Day Audited Coin Flow: ${formatCompact(totalVol)} Coins", style = MaterialTheme.typography.labelSmall, color = AdminTextSecondary)
                            AdminVerticalBarChart(
                                values = analytics.coinEconomyBuckets.map { it.toFloat() },
                                labels = dayLabels,
                                barColor = AdminGold,
                                secondaryLineColor = AdminEmerald
                            )
                        }
                    }
                }

                item {
                    AdminGlassCard(borderColor = AdminEmerald.copy(alpha = 0.5f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Guest vs Registered Accounts & Match Completion", style = MaterialTheme.typography.titleMedium, color = AdminEmerald)
                            val totalUsers = (analytics.guestCount + analytics.registeredCount).coerceAtLeast(1)
                            val guestFrac = analytics.guestCount.toFloat() / totalUsers
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(20.dp)
                            ) {
                                drawRoundRect(AdminSurfaceAlt, Offset.Zero, size, CornerRadius(10f, 10f))
                                drawRoundRect(
                                    Brush.verticalGradient(listOf(AdminAmber, AdminAmber.copy(alpha = 0.65f))),
                                    Offset.Zero,
                                    Size(size.width * guestFrac, size.height),
                                    CornerRadius(10f, 10f)
                                )
                                drawRoundRect(
                                    Brush.verticalGradient(listOf(AdminEmerald, AdminEmerald.copy(alpha = 0.65f))),
                                    Offset(size.width * guestFrac, 0f),
                                    Size(size.width * (1f - guestFrac), size.height),
                                    CornerRadius(10f, 10f)
                                )
                                drawRoundRect(
                                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent)),
                                    Offset.Zero,
                                    Size(size.width, size.height * 0.45f),
                                    CornerRadius(10f, 10f)
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Guest: ${analytics.guestCount}", style = MaterialTheme.typography.labelSmall, color = AdminAmber)
                                Text("Registered: ${analytics.registeredCount}", style = MaterialTheme.typography.labelSmall, color = AdminEmerald)
                                Text("Completed: ${analytics.completedMatchesCount}", style = MaterialTheme.typography.labelSmall, color = AdminCyan)
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(9.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimatedKpiCard("Registered Players", stats.totalPlayers, null, AdminCyan, Icons.Filled.Group, Modifier.weight(1f))
                        AnimatedKpiCard("Online Now", stats.onlinePlayers, null, AdminEmerald, Icons.Filled.Public, Modifier.weight(1f))
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimatedKpiCard("Active Matches", stats.activeGames, null, AdminGold, Icons.Filled.SportsEsports, Modifier.weight(1f))
                        AnimatedKpiCard("Completed Matches", stats.completedMatches, null, AdminElectricBlue, Icons.Filled.CheckCircle, Modifier.weight(1f))
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimatedKpiCard("Guest Accounts", stats.guestAccounts, null, AdminAmber, Icons.Filled.Group, Modifier.weight(1f))
                        AnimatedKpiCard("Verified Google", stats.googleAccounts, null, AdminEmerald, Icons.Filled.VerifiedUser, Modifier.weight(1f))
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimatedKpiCard("New Users Today", stats.newRegistrations24h, null, AdminCyan, Icons.Filled.PersonAdd, Modifier.weight(1f))
                        AnimatedKpiCard("Coins Circulation", 0, formatCompact(stats.totalCoinsInCirculation), AdminGold, Icons.Filled.MonetizationOn, Modifier.weight(1f))
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimatedKpiCard("Active Rooms", stats.totalActiveRooms, null, AdminCyan, Icons.Filled.MeetingRoom, Modifier.weight(1f))
                        AnimatedKpiCard("Public / Private", 0, "${stats.publicRooms} / ${stats.privateRooms}", AdminGold, Icons.Filled.Lock, Modifier.weight(1f))
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimatedKpiCard("Players in Rooms", stats.totalPlayersInRooms, null, AdminEmerald, Icons.Filled.Group, Modifier.weight(1f))
                        AnimatedKpiCard("Rooms Created 24h", stats.roomsCreated24h, null, AdminElectricBlue, Icons.Filled.Public, Modifier.weight(1f))
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimatedKpiCard("Live Tournaments", stats.ongoingTournaments, null, AdminGold, Icons.Filled.EmojiEvents, Modifier.weight(1f))
                        AnimatedKpiCard(
                            "Server Health",
                            0,
                            stats.serverStatus,
                            if (stats.serverStatus == "ONLINE") AdminEmerald else AdminAmber,
                            Icons.Filled.HealthAndSafety,
                            Modifier.weight(1f)
                        )
                    }
                }

                if (stats.openReports > 0 || securityAlerts.isNotEmpty()) {
                    item {
                        AdminGlassCard(borderColor = AdminRed.copy(alpha = 0.7f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Ultra3DIcon(Ultra3DGlyph.WARNING, accentColor = AdminRed, modifier = Modifier.size(19.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${stats.openReports} Open Reports • ${securityAlerts.size} Security Alerts",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = AdminRed
                                    )
                                }
                                AdminStatusPill("ACTION", AdminRed)
                            }
                        }
                    }
                }

                if (topHolders.isNotEmpty()) {
                    item {
                        AdminGlassCard(borderColor = AdminGold.copy(alpha = 0.45f)) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Top Player Balances", style = MaterialTheme.typography.titleMedium, color = AdminGold)
                                topHolders.forEach { p ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .shadow(3.dp, RoundedCornerShape(9.dp))
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(Brush.verticalGradient(listOf(AdminSurfaceAlt, AdminCharcoal)))
                                            .border(1.dp, AdminBorder.copy(alpha = 0.7f), RoundedCornerShape(9.dp))
                                            .padding(horizontal = 9.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${p.displayName} (${p.playerCode})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AdminTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1.4f)
                                        )
                                        Text(p.accountType, style = MaterialTheme.typography.labelSmall, color = AdminCyan, modifier = Modifier.weight(0.6f))
                                        Text(formatCompact(p.coins.toLong()), style = MaterialTheme.typography.labelLarge, color = AdminGold)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    AdminGlassCard(borderColor = AdminCyan.copy(alpha = 0.45f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Active Rooms Snapshot (${activeRooms.size})", style = MaterialTheme.typography.titleMedium, color = AdminCyan)
                            if (activeRooms.isEmpty()) {
                                Text("No active or waiting rooms.", style = MaterialTheme.typography.bodySmall, color = AdminTextSecondary)
                            } else {
                                activeRooms.take(4).forEach { r ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .shadow(3.dp, RoundedCornerShape(9.dp))
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(Brush.verticalGradient(listOf(AdminSurfaceAlt, AdminCharcoal)))
                                            .border(1.dp, AdminBorder.copy(alpha = 0.7f), RoundedCornerShape(9.dp))
                                            .padding(horizontal = 9.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${r.roomCode} (${r.maxPlayers}P)", style = MaterialTheme.typography.labelSmall, color = AdminTextPrimary)
                                        Text(
                                            text = if (r.testMatch) "DEV TEST" else r.visibility,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (r.testMatch) AdminCyan else if (r.isPrivateRoom) AdminAmber else AdminEmerald
                                        )
                                        Text(r.status, style = MaterialTheme.typography.labelSmall, color = AdminGold)
                                    }
                                }
                            }
                        }
                    }
                }

                if (securityAlerts.isNotEmpty()) {
                    item {
                        AdminGlassCard(borderColor = AdminRed.copy(alpha = 0.5f)) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Ultra3DIcon(Ultra3DGlyph.WARNING, accentColor = AdminRed, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Latest Blocked Attempts", style = MaterialTheme.typography.titleSmall, color = AdminRed)
                                }
                                securityAlerts.take(3).forEach { alert ->
                                    Text(
                                        text = "• ${alert.route}: ${alert.reason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AdminTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Recent Owner Activity Log", style = MaterialTheme.typography.titleMedium, color = AdminTextPrimary)
                }
                if (auditLogs.isEmpty()) {
                    item {
                        AdminGlassCard {
                            Text("No owner actions recorded yet.", style = MaterialTheme.typography.bodySmall, color = AdminTextSecondary)
                        }
                    }
                } else {
                    items(auditLogs.take(5), key = { it.id.ifBlank { it.action + it.targetId } }) { log ->
                        AuditLogRowCard(log)
                    }
                }
            }
        }
    }
}
