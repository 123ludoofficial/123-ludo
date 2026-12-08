package com.example.ui.admin

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AuditLogEntry
import com.example.model.DiceControlConfig
import com.example.model.DiceSkin
import com.example.model.ManagedGameEvent
import com.example.model.MatchRoom
import com.example.model.RewardConfigEntry
import com.example.model.SecurityAlertEntry
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import com.example.ui.board.Dice3D
import com.example.ui.components.Ultra3DChip
import com.example.ui.components.Ultra3DCompactButton
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.example.ui.components.Ultra3DSwitch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

@Composable
internal fun GamesAndDiceTab(
    ownerProfile: UserProfile,
    rooms: List<MatchRoom>,
    voiceRooms: List<VoiceRoom> = emptyList(),
    diceConfig: DiceControlConfig,
    rewardConfig: RewardConfigEntry = RewardConfigEntry(),
    events: List<ManagedGameEvent>,
    auditLogs: List<AuditLogEntry>,
    securityAlerts: List<SecurityAlertEntry> = emptyList(),
    onConfigureDice: (enabled: Boolean, forcedValue: Int, targetRoomId: String, skinId: String) -> Unit,
    onResetDice: (targetRoomId: String) -> Unit,
    onCreatePrivateTestMatch: (forcedValue: Int, maxPlayers: Int) -> Unit,
    onEnterTestRoom: (MatchRoom) -> Unit,
    onCloseRoom: (roomId: String, reason: String) -> Unit = { _, _ -> },
    onCloseVoiceRoom: (roomId: String, reason: String) -> Unit = { _, _ -> },
    onSaveRewardConfig: (RewardConfigEntry) -> Unit = {},
    onSaveEvent: (
        id: String?, title: String, sub: String, badge: String,
        coins: Int, gems: Int, target: Int, metric: String, active: Boolean,
        eventType: String, entryStake: Int, startDate: String, endDate: String
    ) -> Unit
) {
    var subTab by remember { mutableStateOf("MONITOR") }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AdminSegmentedSubTabs(
            tabs = listOf(
                "MONITOR" to "Rooms & Live Games",
                "AGPS" to "AGPS Voice",
                "DICE_LAB" to "Dice Lab",
                "TOURNAMENTS" to "Tournaments & Events"
            ),
            selectedKey = subTab,
            onSelect = { subTab = it },
            accent = AdminCyan
        )

        when (subTab) {
            "MONITOR" -> LiveGamesMonitorSection(
                rooms = rooms,
                auditLogs = auditLogs,
                securityAlerts = securityAlerts,
                onCloseRoom = onCloseRoom
            )
            "AGPS" -> AgpsVoiceMonitorSection(
                voiceRooms = voiceRooms,
                rewardConfig = rewardConfig,
                onCloseVoiceRoom = onCloseVoiceRoom,
                onSaveRewardConfig = onSaveRewardConfig
            )
            "DICE_LAB" -> DiceControllerSection(
                ownerProfile = ownerProfile,
                diceConfig = diceConfig,
                rooms = rooms,
                auditLogs = auditLogs,
                onConfigureDice = onConfigureDice,
                onResetDice = onResetDice,
                onCreatePrivateTestMatch = onCreatePrivateTestMatch,
                onEnterTestRoom = onEnterTestRoom
            )
            else -> EventsTournamentsSection(events = events, onSaveEvent = onSaveEvent)
        }
    }
}

@Composable
private fun LiveGamesMonitorSection(
    rooms: List<MatchRoom>,
    auditLogs: List<AuditLogEntry>,
    securityAlerts: List<SecurityAlertEntry>,
    onCloseRoom: (roomId: String, reason: String) -> Unit
) {
    var statusFilter by remember { mutableStateOf("ACTIVE") }
    var searchQuery by remember { mutableStateOf("") }
    var inspectRoom by remember { mutableStateOf<MatchRoom?>(null) }
    var closeTargetRoom by remember { mutableStateOf<MatchRoom?>(null) }

    val filteredRooms = remember(rooms, statusFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        rooms.filter { r ->
            val matchesFilter = when (statusFilter) {
                "ACTIVE" -> r.status == "PLAYING" || r.status == "WAITING"
                "PUBLIC" -> !r.isPrivateRoom && !r.testMatch && r.status != "FINISHED" && r.status != "CLOSED"
                "PRIVATE" -> r.isPrivateRoom && !r.testMatch && r.status != "FINISHED" && r.status != "CLOSED"
                "COMPLETED" -> r.status == "FINISHED"
                "CLOSED" -> r.status == "CLOSED"
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                r.roomCode.lowercase().contains(q) ||
                r.roomName.lowercase().contains(q) ||
                r.id.lowercase().contains(q) ||
                r.playerNames.any { it.lowercase().contains(q) }
            matchesFilter && matchesQuery
        }
    }
    val gameErrorLogs = remember(auditLogs) {
        auditLogs.filter { it.severity == "CRITICAL" || it.severity == "WARNING" || it.action.contains("ROOM") }.take(6)
    }
    val roomAlerts = remember(securityAlerts) {
        securityAlerts.filter { it.category == "ROOM_ERROR" }.take(6)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            AdminGlassCard(borderColor = AdminEmerald.copy(alpha = 0.55f)) {
                Text(
                    text = "Room & Fair-Play Monitor: Public/Private rooms run on deterministic rules. Owner may inspect state and close non-compliant rooms (audited).",
                    style = MaterialTheme.typography.bodySmall,
                    color = AdminTextSecondary
                )
            }
        }
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search Room ID, code, name, or player") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AdminCyan,
                    unfocusedBorderColor = AdminBorder,
                    focusedTextColor = AdminTextPrimary,
                    unfocusedTextColor = AdminTextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_room_search")
            )
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "ACTIVE" to "Ongoing (${rooms.count { it.status == "PLAYING" || it.status == "WAITING" }})",
                    "PUBLIC" to "Public (${rooms.count { !it.isPrivateRoom && !it.testMatch && (it.status == "PLAYING" || it.status == "WAITING") }})",
                    "PRIVATE" to "Private (${rooms.count { it.isPrivateRoom && !it.testMatch && (it.status == "PLAYING" || it.status == "WAITING") }})",
                    "COMPLETED" to "Completed (${rooms.count { it.status == "FINISHED" }})",
                    "CLOSED" to "Closed (${rooms.count { it.status == "CLOSED" }})",
                    "ALL" to "All (${rooms.size})"
                ).forEach { (k, lbl) ->
                    val isSelected = statusFilter == k
                    Ultra3DChip(
                        selected = isSelected,
                        onClick = { statusFilter = k },
                        selectedTopColor = AdminCyan,
                        selectedBottomColor = AdminElectricBlue,
                        selectedLipColor = AdminObsidian,
                        unselectedTopColor = AdminSurfaceAlt,
                        unselectedBottomColor = AdminCharcoal,
                        unselectedLipColor = AdminObsidian,
                        label = {
                            Text(
                                lbl,
                                color = if (isSelected) AdminObsidian else AdminTextPrimary,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    )
                }
            }
        }

        if (filteredRooms.isEmpty()) {
            item {
                AdminGlassCard {
                    Text("No rooms match this filter right now.", style = MaterialTheme.typography.bodySmall, color = AdminTextSecondary)
                }
            }
        } else {
            items(filteredRooms.take(30), key = { it.id.ifBlank { it.roomCode } }) { room ->
                val createdMs = room.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                val updatedMs = room.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                val durationMin = (((if (room.status == "FINISHED" || room.status == "CLOSED") updatedMs else System.currentTimeMillis()) - createdMs) / 60000L).coerceAtLeast(0L)
                val pillColor = when (room.status) {
                    "PLAYING" -> AdminEmerald
                    "FINISHED" -> AdminGold
                    "CLOSED" -> AdminRed
                    else -> AdminCyan
                }
                AdminGlassCard(borderColor = if (room.testMatch) AdminCyan else if (room.status == "CLOSED") AdminRed.copy(alpha = 0.5f) else AdminBorder) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${room.roomName.ifBlank { "Royal Room" }} • ${room.roomCode} (${room.maxPlayers}P)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AdminTextPrimary
                                )
                                Text(
                                    text = "${if (room.testMatch) "DEV TEST" else room.visibility} • ${room.ruleVariant}" +
                                        (if (room.hasPassword) " • PW PROTECTED" else "") +
                                        (if (room.locked) " • LOCKED" else ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (room.isPrivateRoom) AdminAmber else AdminCyan
                                )
                            }
                            AdminStatusPill(
                                label = room.status,
                                color = pillColor
                            )
                        }
                        Text("Room ID: ${room.id.take(20)} • Host: ${room.playerNames.firstOrNull().orEmpty().ifBlank { room.hostUid.take(8) }}", style = MaterialTheme.typography.labelSmall, color = AdminTextSecondary)
                        Text("Players (${room.memberUids.size}/${room.maxPlayers}): ${room.playerNames.joinToString()}", style = MaterialTheme.typography.bodySmall, color = AdminTextPrimary)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Stake: ${room.entryStake} • ${durationMin}m • Turn ${room.turnDurationSec}s", style = MaterialTheme.typography.labelSmall, color = AdminGold)
                            Text(
                                text = "Forfeit: ${room.forfeitedUids.size} • Kicked: ${room.kickedUids.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (room.forfeitedUids.isNotEmpty() || room.kickedUids.isNotEmpty()) AdminAmber else AdminTextSecondary
                            )
                        }
                        if (room.diceHistory.isNotEmpty()) {
                            Text("Dice Log: ${room.diceHistory.takeLast(10).joinToString(" -> ")}", style = MaterialTheme.typography.labelSmall, color = AdminCyan)
                        }
                        if (room.closeReason.isNotBlank()) {
                            Text("Close Reason: ${room.closeReason}", style = MaterialTheme.typography.labelSmall, color = AdminRed)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Ultra3DCompactButton(
                                text = "Inspect",
                                onClick = { inspectRoom = room },
                                outlined = true,
                                textColor = AdminCyan,
                                borderColor = AdminCyan.copy(alpha = 0.65f),
                                leadingGlyph = Ultra3DGlyph.HELP,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_inspect_room_${room.roomCode}")
                            )
                            if (room.status == "WAITING" || room.status == "PLAYING") {
                                Ultra3DCompactButton(
                                    text = "Close Room",
                                    onClick = { closeTargetRoom = room },
                                    outlined = true,
                                    textColor = AdminRed,
                                    borderColor = AdminRed.copy(alpha = 0.65f),
                                    leadingGlyph = Ultra3DGlyph.CLOSE,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_close_room_${room.roomCode}")
                                )
                            }
                        }
                    }
                }
            }
        }

        if (roomAlerts.isNotEmpty()) {
            item {
                AdminGlassCard(borderColor = AdminRed.copy(alpha = 0.6f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Recent Room Security Alerts (${roomAlerts.size})", style = MaterialTheme.typography.titleSmall, color = AdminRed)
                        roomAlerts.forEach { al ->
                            Text("• ${al.route}: ${al.reason}", style = MaterialTheme.typography.bodySmall, color = AdminTextSecondary)
                        }
                    }
                }
            }
        }

        if (gameErrorLogs.isNotEmpty()) {
            item {
                Text("Room & Engine Audit Warnings (${gameErrorLogs.size})", style = MaterialTheme.typography.titleMedium, color = AdminAmber)
            }
            items(gameErrorLogs, key = { it.id.ifBlank { it.action + it.targetId } }) { err ->
                AuditLogRowCard(err)
            }
        }
    }

    inspectRoom?.let { r ->
        AlertDialog(
            onDismissRequest = { inspectRoom = null },
            containerColor = AdminSurface,
            title = { Text("Inspect Room ${r.roomCode}", color = AdminCyan) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text("Name: ${r.roomName.ifBlank { "Royal Room" }}", color = AdminTextPrimary, style = MaterialTheme.typography.bodySmall)
                    Text("Room ID: ${r.id}", color = AdminTextSecondary, style = MaterialTheme.typography.labelSmall)
                    Text("Status: ${r.status} • Visibility: ${r.visibility}", color = AdminGold, style = MaterialTheme.typography.bodySmall)
                    Text("Password Protected: ${if (r.hasPassword) "Yes (hashed)" else "No"}", color = AdminCyan, style = MaterialTheme.typography.bodySmall)
                    Text("Locked: ${if (r.locked) "Yes" else "No"} • Rule: ${r.ruleVariant} (${r.turnDurationSec}s)", color = AdminTextPrimary, style = MaterialTheme.typography.bodySmall)
                    Text("Stake: ${r.entryStake} Coins • Max Players: ${r.maxPlayers}", color = AdminGold, style = MaterialTheme.typography.bodySmall)
                    Text("Host UID: ${r.hostUid}", color = AdminTextSecondary, style = MaterialTheme.typography.labelSmall)
                    Text("Participants (${r.memberUids.size}):", color = AdminEmerald, style = MaterialTheme.typography.labelLarge)
                    r.memberUids.forEachIndexed { idx, uid ->
                        val name = r.playerNames.getOrElse(idx) { "Player ${idx + 1}" }
                        val code = r.playerCodes.getOrElse(idx) { "" }
                        val ready = if (uid in r.readyUids) "READY" else "WAIT"
                        Text("• $name ${if (code.isNotBlank()) "($code)" else ""} [$ready]", color = AdminTextPrimary, style = MaterialTheme.typography.labelSmall)
                    }
                    Text("Kicked UIDs: ${r.kickedUids.size} • Forfeited: ${r.forfeitedUids.size}", color = AdminAmber, style = MaterialTheme.typography.labelSmall)
                    if (r.diceHistory.isNotEmpty()) {
                        Text("Recent Dice: ${r.diceHistory.takeLast(12).joinToString(", ")}", color = AdminCyan, style = MaterialTheme.typography.labelSmall)
                    }
                    if (r.closeReason.isNotBlank()) {
                        Text("Close Reason: ${r.closeReason}", color = AdminRed, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectRoom = null }) { Text("Close", color = AdminCyan) }
            }
        )
    }

    closeTargetRoom?.let { target ->
        var reason by remember(target.id) { mutableStateOf("Closed by Owner moderation") }
        AlertDialog(
            onDismissRequest = { closeTargetRoom = null },
            containerColor = AdminSurface,
            title = { Text("Close Room ${target.roomCode}?", color = AdminRed) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Immediately terminate \"${target.roomName.ifBlank { target.roomCode }}\" and log this action to the audit trail.",
                        color = AdminTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    AdminTextField(reason, { reason = it }, "Closure Reason")
                }
            },
            confirmButton = {
                Ultra3DCompactButton(
                    text = "Confirm Close",
                    onClick = {
                        onCloseRoom(target.id, reason.trim().ifBlank { "Closed by Owner moderation" })
                        closeTargetRoom = null
                    },
                    topColor = AdminRed,
                    bottomColor = Color(0xFF991B1B),
                    lipColor = AdminObsidian,
                    textColor = AdminTextPrimary,
                    borderColor = Color.White.copy(alpha = 0.55f)
                )
            },
            dismissButton = {
                TextButton(onClick = { closeTargetRoom = null }) { Text("Cancel", color = AdminTextSecondary) }
            }
        )
    }
}

@Composable
private fun DiceControllerSection(
    ownerProfile: UserProfile,
    diceConfig: DiceControlConfig,
    rooms: List<MatchRoom>,
    auditLogs: List<AuditLogEntry>,
    onConfigureDice: (enabled: Boolean, forcedValue: Int, targetRoomId: String, skinId: String) -> Unit,
    onResetDice: (targetRoomId: String) -> Unit,
    onCreatePrivateTestMatch: (forcedValue: Int, maxPlayers: Int) -> Unit,
    onEnterTestRoom: (MatchRoom) -> Unit
) {
    val testRooms = rooms.filter { it.testMatch && it.status != "FINISHED" }
    val activePublicRooms = rooms.filter { !it.testMatch && it.status != "FINISHED" }

    var enabledDraft by remember(diceConfig.enabled) { mutableStateOf(diceConfig.enabled) }
    var forcedValDraft by remember(diceConfig.forcedValue) {
        mutableIntStateOf(if (diceConfig.forcedValue in 1..6) diceConfig.forcedValue else 6)
    }
    var selectedRoomId by remember(diceConfig.targetRoomId, testRooms.size) {
        mutableStateOf(
            diceConfig.targetRoomId.takeIf { id -> testRooms.any { it.id == id } }
                ?: testRooms.firstOrNull()?.id.orEmpty()
        )
    }
    var selectedSkin by remember(diceConfig.testAnimationSkin) {
        mutableStateOf(diceConfig.testAnimationSkin.ifBlank { ownerProfile.equippedDiceSkin })
    }
    var testPlayersCount by remember { mutableIntStateOf(2) }
    var previewRolling by remember { mutableStateOf(false) }

    // Sandbox token movement & capture animation state
    val tokenHopProgress = remember { Animatable(0f) }
    val captureBurstAlpha = remember { Animatable(0f) }
    var sandboxCaptured by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item {
            AdminGlassCard(borderColor = AdminEmerald) {
                Row(verticalAlignment = Alignment.Top) {
                    Ultra3DIcon(glyph = Ultra3DGlyph.SHIELD, accentColor = AdminEmerald, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Owner-Only Dev Dice Control Center", style = MaterialTheme.typography.titleMedium, color = AdminEmerald)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "Public competitive matches strictly enforce cryptographic random dice. Controlled dice ONLY apply inside private DEV TEST rooms and every action is audited.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AdminTextSecondary
                        )
                    }
                }
            }
        }

        item {
            AdminGlassCard(borderColor = AdminGold.copy(alpha = 0.65f)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Test Dice Control", style = MaterialTheme.typography.titleMedium, color = AdminTextPrimary)
                            Text("Applies only to selected private DEV TEST room", style = MaterialTheme.typography.labelSmall, color = AdminTextSecondary)
                        }
                        Ultra3DSwitch(
                            checked = enabledDraft,
                            onCheckedChange = { enabledDraft = it },
                            activeTrackTop = AdminGold,
                            activeTrackBottom = AdminGoldDeep,
                            modifier = Modifier.testTag("owner_dice_enable_switch")
                        )
                    }

                    Text("Select Test Dice Value (1 - 6)", style = MaterialTheme.typography.labelLarge, color = AdminGold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (v in 1..6) {
                            val selected = forcedValDraft == v
                            val shape = RoundedCornerShape(10.dp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .shadow(if (selected) 7.dp else 3.dp, shape)
                                    .clip(shape)
                                    .background(AdminObsidian)
                                    .clickable { forcedValDraft = v }
                                    .testTag("owner_dice_pick_$v")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(bottom = 2.5.dp)
                                        .clip(shape)
                                        .background(
                                            if (selected) Brush.verticalGradient(listOf(Color(0xFFFFEA9F), AdminGold, AdminGoldDeep))
                                            else Brush.verticalGradient(listOf(AdminSurfaceAlt, AdminCharcoal))
                                        )
                                        .border(
                                            1.2.dp,
                                            if (selected) Brush.verticalGradient(listOf(Color.White, AdminGold))
                                            else Brush.verticalGradient(listOf(AdminBorder, Color(0x18FFFFFF))),
                                            shape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$v",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (selected) AdminObsidian else AdminTextPrimary,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Dice3D(
                            value = forcedValDraft,
                            isRolling = previewRolling,
                            isInteractive = !previewRolling,
                            skinId = selectedSkin,
                            soundEnabled = ownerProfile.soundEnabled,
                            hapticsEnabled = ownerProfile.hapticsEnabled,
                            onRollClick = {
                                if (!previewRolling) {
                                    scope.launch {
                                        previewRolling = true
                                        delay(490)
                                        previewRolling = false
                                    }
                                }
                            },
                            size = 68.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("3D Dice Animation Tester", style = MaterialTheme.typography.titleSmall, color = AdminTextPrimary)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DiceSkin.entries.forEach { skin ->
                                    val isSkinSel = selectedSkin == skin.id
                                    Ultra3DChip(
                                        selected = isSkinSel,
                                        onClick = { selectedSkin = skin.id },
                                        selectedTopColor = AdminCyan,
                                        selectedBottomColor = AdminElectricBlue,
                                        selectedLipColor = AdminObsidian,
                                        unselectedTopColor = AdminSurfaceAlt,
                                        unselectedBottomColor = AdminCharcoal,
                                        unselectedLipColor = AdminObsidian,
                                        label = {
                                            Text(
                                                skin.displayName.substringBefore(" "),
                                                color = if (isSkinSel) AdminObsidian else AdminTextPrimary,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    )
                                }
                            }
                            Ultra3DCompactButton(
                                text = "Test Dice Roll ($forcedValDraft)",
                                onClick = {
                                    if (!previewRolling) {
                                        scope.launch {
                                            previewRolling = true
                                            delay(490)
                                            previewRolling = false
                                        }
                                    }
                                },
                                outlined = true,
                                textColor = AdminCyan,
                                borderColor = AdminCyan.copy(alpha = 0.6f),
                                leadingGlyph = Ultra3DGlyph.DICE,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("test_dice_anim_btn")
                            )
                        }
                    }

                    // Interactive Token Hop & Capture Animation Sandbox
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(5.dp, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.verticalGradient(listOf(AdminCharcoal, AdminObsidian)))
                            .border(1.1.dp, AdminBorder, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Token Movement & Capture Sandbox", style = MaterialTheme.typography.labelLarge, color = AdminCyan)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            val steps = 6
                            val cellW = size.width / (steps + 1)
                            for (i in 0..steps) {
                                val cx = cellW * (i + 0.5f)
                                drawRoundRect(
                                    color = Color.Black.copy(alpha = 0.45f),
                                    topLeft = Offset(cx - 15f, size.height / 2f - 14f),
                                    size = Size(32f, 32f),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                                drawRoundRect(
                                    color = if (i == forcedValDraft) AdminGold.copy(alpha = 0.30f) else AdminSurfaceAlt,
                                    topLeft = Offset(cx - 16f, size.height / 2f - 16f),
                                    size = Size(32f, 32f),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                                drawRoundRect(
                                    color = if (i == forcedValDraft) AdminGold.copy(alpha = 0.7f) else AdminBorder.copy(alpha = 0.6f),
                                    topLeft = Offset(cx - 16f, size.height / 2f - 16f),
                                    size = Size(32f, 32f),
                                    cornerRadius = CornerRadius(6f, 6f),
                                    style = Stroke(width = 1.4f)
                                )
                            }
                            // Target opponent token waiting at forcedValDraft cell unless captured
                            if (!sandboxCaptured) {
                                val oppX = cellW * (forcedValDraft + 0.5f)
                                drawCircle(Color.Black.copy(alpha = 0.45f), radius = 12f, center = Offset(oppX, size.height / 2f + 2.5f))
                                drawCircle(
                                    brush = Brush.radialGradient(listOf(Color(0xFFFF8BA7), Color(0xFFE11D48), Color(0xFF881337)), center = Offset(oppX - 3f, size.height / 2f - 3f), radius = 14f),
                                    radius = 12f,
                                    center = Offset(oppX, size.height / 2f)
                                )
                            }
                            // Capture ring burst
                            if (captureBurstAlpha.value > 0.02f) {
                                val burstX = cellW * (forcedValDraft + 0.5f)
                                drawCircle(
                                    color = AdminGold.copy(alpha = captureBurstAlpha.value),
                                    radius = 16f + (1f - captureBurstAlpha.value) * 28f,
                                    center = Offset(burstX, size.height / 2f),
                                    style = Stroke(width = 3.5f)
                                )
                            }
                            // Moving Owner token with hop arc
                            val t = tokenHopProgress.value * forcedValDraft.toFloat()
                            val activeX = cellW * (t + 0.5f)
                            val hopArc = -sin((t - t.toInt()) * Math.PI).toFloat() * 14f
                            drawCircle(Color.Black.copy(alpha = 0.45f), radius = 13f, center = Offset(activeX, size.height / 2f + 3f))
                            drawCircle(
                                brush = Brush.radialGradient(listOf(Color(0xFFA7F3D0), AdminEmerald, Color(0xFF047857)), center = Offset(activeX - 4f, size.height / 2f + hopArc - 4f), radius = 16f),
                                radius = 13f,
                                center = Offset(activeX, size.height / 2f + hopArc)
                            )
                            drawCircle(Color.White.copy(alpha = 0.85f), radius = 4.2f, center = Offset(activeX - 3f, size.height / 2f + hopArc - 4f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Ultra3DCompactButton(
                                text = "Test Hop ($forcedValDraft)",
                                onClick = {
                                    scope.launch {
                                        sandboxCaptured = false
                                        tokenHopProgress.snapTo(0f)
                                        tokenHopProgress.animateTo(1f, tween(durationMillis = 520))
                                    }
                                },
                                outlined = true,
                                textColor = AdminEmerald,
                                borderColor = AdminEmerald.copy(alpha = 0.6f),
                                modifier = Modifier.weight(1f)
                            )
                            Ultra3DCompactButton(
                                text = "Test Capture",
                                onClick = {
                                    scope.launch {
                                        sandboxCaptured = false
                                        tokenHopProgress.snapTo(0f)
                                        tokenHopProgress.animateTo(1f, tween(durationMillis = 480))
                                        sandboxCaptured = true
                                        captureBurstAlpha.snapTo(1f)
                                        captureBurstAlpha.animateTo(0f, spring(stiffness = Spring.StiffnessLow))
                                    }
                                },
                                outlined = true,
                                textColor = AdminGold,
                                borderColor = AdminGold.copy(alpha = 0.6f),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Text("Private Test Match Target", style = MaterialTheme.typography.labelLarge, color = AdminCyan)
                    if (testRooms.isEmpty()) {
                        Text(
                            "No active DEV TEST room. Launch one below to test live gameplay with controlled dice.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AdminTextSecondary
                        )
                    } else {
                        testRooms.forEach { tr ->
                            val isSelected = selectedRoomId == tr.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) AdminCyan.copy(alpha = 0.16f) else AdminSurfaceAlt)
                                    .border(1.dp, if (isSelected) AdminCyan else AdminBorder, RoundedCornerShape(10.dp))
                                    .clickable { selectedRoomId = tr.id }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("${tr.roomCode} (${tr.maxPlayers}P DEV TEST)", style = MaterialTheme.typography.labelLarge, color = AdminCyan)
                                    Text(
                                        "Last roll: ${tr.lastDiceValue} • Forced: ${if (tr.testDiceEnabled) tr.forcedDiceValue else "OFF"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AdminTextSecondary
                                    )
                                }
                                TextButton(onClick = { onEnterTestRoom(tr) }) {
                                    Text("Open", color = AdminGold)
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Ultra3DCompactButton(
                            text = "Save Dice Config",
                            onClick = { onConfigureDice(enabledDraft, forcedValDraft, selectedRoomId, selectedSkin) },
                            topColor = AdminGold,
                            bottomColor = AdminGoldDeep,
                            lipColor = AdminObsidian,
                            textColor = AdminObsidian,
                            borderColor = Color.White.copy(alpha = 0.7f),
                            leadingGlyph = Ultra3DGlyph.SAVE,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("apply_test_dice_btn")
                        )
                        Ultra3DCompactButton(
                            text = "Reset",
                            onClick = {
                                enabledDraft = false
                                onResetDice(selectedRoomId)
                            },
                            outlined = true,
                            textColor = AdminRed,
                            borderColor = AdminRed.copy(alpha = 0.65f),
                            leadingGlyph = Ultra3DGlyph.SWAP,
                            modifier = Modifier.testTag("reset_test_dice_btn")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Seats:", style = MaterialTheme.typography.labelMedium, color = AdminTextSecondary)
                        listOf(2, 3, 4).forEach { count ->
                            val isCountSel = testPlayersCount == count
                            Ultra3DChip(
                                selected = isCountSel,
                                onClick = { testPlayersCount = count },
                                selectedTopColor = AdminEmerald,
                                selectedBottomColor = Color(0xFF047857),
                                selectedLipColor = AdminObsidian,
                                unselectedTopColor = AdminSurfaceAlt,
                                unselectedBottomColor = AdminCharcoal,
                                unselectedLipColor = AdminObsidian,
                                label = {
                                    Text(
                                        "${count}P",
                                        color = if (isCountSel) AdminObsidian else AdminTextPrimary,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }
                    }

                    Ultra3DCompactButton(
                        text = "Launch Private Dev Test Match (${testPlayersCount}P)",
                        onClick = {
                            onCreatePrivateTestMatch(if (enabledDraft) forcedValDraft else 0, testPlayersCount)
                        },
                        topColor = AdminEmerald,
                        bottomColor = Color(0xFF047857),
                        lipColor = AdminObsidian,
                        textColor = AdminObsidian,
                        borderColor = Color.White.copy(alpha = 0.7f),
                        leadingGlyph = Ultra3DGlyph.BOLT,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("launch_private_test_match_btn")
                    )
                }
            }
        }

        item {
            Text(
                text = "Active Games Dice & Engine Events (${activePublicRooms.size} Public / ${testRooms.size} Dev Test)",
                style = MaterialTheme.typography.titleMedium,
                color = AdminTextPrimary
            )
        }
        items(rooms.take(15), key = { it.id.ifBlank { it.roomCode } }) { room ->
            AdminGlassCard(borderColor = if (room.testMatch) AdminCyan else AdminBorder, contentPadding = PaddingValues(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${room.roomCode} • ${room.status}", style = MaterialTheme.typography.labelLarge, color = AdminTextPrimary)
                        AdminStatusPill(if (room.testMatch) "DEV TEST" else "PUBLIC RANDOM", if (room.testMatch) AdminCyan else AdminEmerald)
                    }
                    Text("Players: ${room.playerNames.joinToString()} • Turn: Seat ${room.currentTurnIndex} • Last Dice: ${room.lastDiceValue}", style = MaterialTheme.typography.bodySmall, color = AdminTextSecondary)
                    if (room.diceHistory.isNotEmpty()) {
                        Text("Rolls: ${room.diceHistory.takeLast(12).joinToString(" → ")}", style = MaterialTheme.typography.labelSmall, color = AdminGold)
                    }
                }
            }
        }

        val engineEvents = auditLogs.filter { it.action.contains("DICE") || it.action.contains("TEST_MATCH") }.take(5)
        if (engineEvents.isNotEmpty()) {
            item {
                Text("Dice Controller Audit Events", style = MaterialTheme.typography.titleSmall, color = AdminGold)
            }
            items(engineEvents, key = { it.id.ifBlank { it.action + it.targetId } }) { log ->
                AuditLogRowCard(log)
            }
        }
    }
}

@Composable
private fun EventsTournamentsSection(
    events: List<ManagedGameEvent>,
    onSaveEvent: (
        id: String?, title: String, sub: String, badge: String,
        coins: Int, gems: Int, target: Int, metric: String, active: Boolean,
        eventType: String, entryStake: Int, startDate: String, endDate: String
    ) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            AdminGlassCard(borderColor = AdminGold.copy(alpha = 0.5f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Events & Tournaments (${events.size})", style = MaterialTheme.typography.titleMedium, color = AdminGold)
                        Text("Configure entry stakes, start/end dates & prize pools.", style = MaterialTheme.typography.labelSmall, color = AdminTextSecondary)
                    }
                    Ultra3DCompactButton(
                        text = "Create",
                        onClick = { showCreateDialog = true },
                        topColor = AdminGold,
                        bottomColor = AdminGoldDeep,
                        lipColor = AdminObsidian,
                        textColor = AdminObsidian,
                        borderColor = Color.White.copy(alpha = 0.7f),
                        leadingGlyph = Ultra3DGlyph.ADD
                    )
                }
            }
        }

        if (events.isEmpty()) {
            item {
                AdminGlassCard {
                    Text(
                        "No custom cloud tournaments published yet. Tap Create to launch a live tournament or daily event.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AdminTextSecondary
                    )
                }
            }
        } else {
            items(events, key = { it.id.ifBlank { it.title } }) { ev ->
                AdminGlassCard(borderColor = if (ev.active) AdminEmerald.copy(alpha = 0.55f) else AdminBorder) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.title, style = MaterialTheme.typography.titleSmall, color = AdminTextPrimary)
                                Text(ev.subtitle, style = MaterialTheme.typography.bodySmall, color = AdminTextSecondary)
                            }
                            Ultra3DSwitch(
                                checked = ev.active,
                                onCheckedChange = { nextActive ->
                                    onSaveEvent(
                                        ev.id, ev.title, ev.subtitle, ev.badge,
                                        ev.rewardCoins, ev.rewardDiamonds, ev.targetWins, ev.metricType, nextActive,
                                        ev.eventType, ev.entryStake, ev.startDateLabel, ev.endDateLabel
                                    )
                                }
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            AdminStatusPill("${ev.eventType} • Entry ${ev.entryStake}", AdminCyan)
                            Text("${ev.rewardCoins} Coins / ${ev.rewardDiamonds} Gems", style = MaterialTheme.typography.labelLarge, color = AdminGold)
                        }
                        Text(
                            text = "Participants: ${ev.participantCount} • Window: ${ev.startDateLabel.ifBlank { "Now" }} → ${ev.endDateLabel.ifBlank { "Ongoing" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AdminTextSecondary
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateEventOrTournamentDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { title, sub, badge, coins, gems, target, metric, eventType, stake, startD, endD ->
                onSaveEvent(null, title, sub, badge, coins, gems, target, metric, true, eventType, stake, startD, endD)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun CreateEventOrTournamentDialog(
    onDismiss: () -> Unit,
    onSave: (
        title: String, sub: String, badge: String,
        coins: Int, gems: Int, target: Int, metric: String,
        eventType: String, stake: Int, startD: String, endD: String
    ) -> Unit
) {
    var eventType by remember { mutableStateOf("TOURNAMENT") }
    var title by remember { mutableStateOf("Pakistan Champions League") }
    var sub by remember { mutableStateOf("Win 5 online matches to claim the royal cup pool") }
    var badge by remember { mutableStateOf("TOURNAMENT") }
    var stake by remember { mutableStateOf("500") }
    var coins by remember { mutableStateOf("15000") }
    var gems by remember { mutableStateOf("75") }
    var target by remember { mutableStateOf("5") }
    var metric by remember { mutableStateOf("WINS") }
    var startDate by remember { mutableStateOf("2026-12-07") }
    var endDate by remember { mutableStateOf("2026-12-14") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AdminSurface,
        title = { Text("Create Event / Tournament", color = AdminGold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Ultra3DChip(
                        selected = eventType == "TOURNAMENT",
                        onClick = { eventType = "TOURNAMENT" },
                        selectedTopColor = AdminGold,
                        selectedBottomColor = AdminGoldDeep,
                        selectedLipColor = AdminObsidian,
                        unselectedTopColor = AdminSurfaceAlt,
                        unselectedBottomColor = AdminCharcoal,
                        unselectedLipColor = AdminObsidian,
                        label = { Text("Tournament", color = if (eventType == "TOURNAMENT") AdminObsidian else AdminTextPrimary) }
                    )
                    Ultra3DChip(
                        selected = eventType == "EVENT",
                        onClick = { eventType = "EVENT" },
                        selectedTopColor = AdminCyan,
                        selectedBottomColor = AdminElectricBlue,
                        selectedLipColor = AdminObsidian,
                        unselectedTopColor = AdminSurfaceAlt,
                        unselectedBottomColor = AdminCharcoal,
                        unselectedLipColor = AdminObsidian,
                        label = { Text("Daily Event", color = if (eventType == "EVENT") AdminObsidian else AdminTextPrimary) }
                    )
                }
                AdminTextField(title, { title = it }, "Title")
                AdminTextField(sub, { sub = it }, "Subtitle")
                AdminTextField(badge, { badge = it }, "Badge")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AdminNumberField(stake, { stake = it }, "Entry Coins", Modifier.weight(1f))
                    AdminNumberField(target, { target = it }, "Target Count", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AdminNumberField(coins, { coins = it }, "Prize Coins", Modifier.weight(1f))
                    AdminNumberField(gems, { gems = it }, "Prize Gems", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AdminTextField(startDate, { startDate = it }, "Start Date", Modifier.weight(1f))
                    AdminTextField(endDate, { endDate = it }, "End Date", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Ultra3DChip(
                        selected = metric == "WINS",
                        onClick = { metric = "WINS" },
                        selectedTopColor = AdminGold,
                        selectedBottomColor = AdminGoldDeep,
                        selectedLipColor = AdminObsidian,
                        unselectedTopColor = AdminSurfaceAlt,
                        unselectedBottomColor = AdminCharcoal,
                        unselectedLipColor = AdminObsidian,
                        label = { Text("Wins", color = if (metric == "WINS") AdminObsidian else AdminTextPrimary) }
                    )
                    Ultra3DChip(
                        selected = metric == "CAPTURES",
                        onClick = { metric = "CAPTURES" },
                        selectedTopColor = AdminCyan,
                        selectedBottomColor = AdminElectricBlue,
                        selectedLipColor = AdminObsidian,
                        unselectedTopColor = AdminSurfaceAlt,
                        unselectedBottomColor = AdminCharcoal,
                        unselectedLipColor = AdminObsidian,
                        label = { Text("Captures", color = if (metric == "CAPTURES") AdminObsidian else AdminTextPrimary) }
                    )
                }
            }
        },
        confirmButton = {
            Ultra3DCompactButton(
                text = "Publish",
                onClick = {
                    onSave(
                        title, sub, badge,
                        coins.toIntOrNull() ?: 5000,
                        gems.toIntOrNull() ?: 25,
                        target.toIntOrNull() ?: 3,
                        metric,
                        eventType,
                        stake.toIntOrNull() ?: 0,
                        startDate,
                        endDate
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
            TextButton(onClick = onDismiss) { Text("Cancel", color = AdminTextSecondary) }
        }
    )
}

@Composable
private fun AgpsVoiceMonitorSection(
    voiceRooms: List<VoiceRoom>,
    rewardConfig: RewardConfigEntry,
    onCloseVoiceRoom: (roomId: String, reason: String) -> Unit,
    onSaveRewardConfig: (RewardConfigEntry) -> Unit
) {
    var statusFilter by remember { mutableStateOf("LIVE") }
    var searchQuery by remember { mutableStateOf("") }
    var closeTargetRoom by remember { mutableStateOf<VoiceRoom?>(null) }

    var agpsEnabledDraft by remember(rewardConfig.agpsEnabled) { mutableStateOf(rewardConfig.agpsEnabled) }
    var agpsGiftsDraft by remember(rewardConfig.agpsGiftsEnabled) { mutableStateOf(rewardConfig.agpsGiftsEnabled) }
    var agpsGuestSpeakDraft by remember(rewardConfig.agpsGuestSpeakAllowed) { mutableStateOf(rewardConfig.agpsGuestSpeakAllowed) }
    var agpsMaxSeatsDraft by remember(rewardConfig.agpsMaxSeats) { mutableIntStateOf(rewardConfig.agpsMaxSeats.coerceIn(6, 10)) }

    val liveCount = remember(voiceRooms) { voiceRooms.count { it.status == "LIVE" } }
    val totalSpeakers = remember(voiceRooms) { voiceRooms.filter { it.status == "LIVE" }.sumOf { it.activeSpeakerCount } }
    val totalGifts = remember(voiceRooms) { voiceRooms.sumOf { it.totalGiftsValue } }

    val filteredVoiceRooms = remember(voiceRooms, statusFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        voiceRooms.filter { room ->
            val matchesFilter = when (statusFilter) {
                "LIVE" -> room.status == "LIVE"
                "CLOSED" -> room.status == "CLOSED"
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                room.roomName.lowercase().contains(q) ||
                room.roomCode.lowercase().contains(q) ||
                room.id.lowercase().contains(q) ||
                room.ownerName.lowercase().contains(q) ||
                room.ownerPlayerCode.lowercase().contains(q) ||
                room.ownerUid.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            AdminGlassCard(borderColor = AdminCyan.copy(alpha = 0.6f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("AGPS Voice Chat Control", style = MaterialTheme.typography.titleMedium, color = AdminCyan)
                        AdminStatusPill("$liveCount LIVE", if (liveCount > 0) AdminEmerald else AdminTextSecondary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Live Rooms", style = MaterialTheme.typography.labelSmall, color = AdminTextSecondary)
                            Text("$liveCount", style = MaterialTheme.typography.titleMedium, color = AdminEmerald)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Active Mics", style = MaterialTheme.typography.labelSmall, color = AdminTextSecondary)
                            Text("$totalSpeakers", style = MaterialTheme.typography.titleMedium, color = AdminCyan)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Voice Gifts", style = MaterialTheme.typography.labelSmall, color = AdminTextSecondary)
                            Text("$totalGifts", style = MaterialTheme.typography.titleMedium, color = AdminGold)
                        }
                    }
                }
            }
        }

        item {
            AdminGlassCard(borderColor = AdminGold.copy(alpha = 0.55f)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("AGPS Global Room Settings", style = MaterialTheme.typography.titleSmall, color = AdminGold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable AGPS Voice System", style = MaterialTheme.typography.bodySmall, color = AdminTextPrimary)
                            Text("Allow players to host and join live voice rooms", style = MaterialTheme.typography.labelSmall, color = AdminTextSecondary)
                        }
                        Ultra3DSwitch(
                            checked = agpsEnabledDraft,
                            onCheckedChange = { agpsEnabledDraft = it },
                            modifier = Modifier.testTag("admin_agps_enabled_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Voice Room Gifts", style = MaterialTheme.typography.bodySmall, color = AdminTextPrimary)
                            Text("Allow coin & diamond gift sending in lounges", style = MaterialTheme.typography.labelSmall, color = AdminTextSecondary)
                        }
                        Ultra3DSwitch(
                            checked = agpsGiftsDraft,
                            onCheckedChange = { agpsGiftsDraft = it },
                            modifier = Modifier.testTag("admin_agps_gifts_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Allow Guest Voice Mics", style = MaterialTheme.typography.bodySmall, color = AdminTextPrimary)
                            Text("Permit Firebase guest accounts to take mic seats", style = MaterialTheme.typography.labelSmall, color = AdminTextSecondary)
                        }
                        Ultra3DSwitch(
                            checked = agpsGuestSpeakDraft,
                            onCheckedChange = { agpsGuestSpeakDraft = it },
                            modifier = Modifier.testTag("admin_agps_guest_speak_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Max Mic Seats:", style = MaterialTheme.typography.labelMedium, color = AdminTextSecondary)
                        listOf(6, 8, 10).forEach { count ->
                            val sel = agpsMaxSeatsDraft == count
                            Ultra3DChip(
                                selected = sel,
                                onClick = { agpsMaxSeatsDraft = count },
                                selectedTopColor = AdminCyan,
                                selectedBottomColor = AdminElectricBlue,
                                selectedLipColor = AdminObsidian,
                                unselectedTopColor = AdminSurfaceAlt,
                                unselectedBottomColor = AdminCharcoal,
                                unselectedLipColor = AdminObsidian,
                                label = {
                                    Text(
                                        "$count Seats",
                                        color = if (sel) AdminObsidian else AdminTextPrimary,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }
                    }
                    Ultra3DCompactButton(
                        text = "Save AGPS Policy",
                        onClick = {
                            onSaveRewardConfig(
                                rewardConfig.copy(
                                    agpsEnabled = agpsEnabledDraft,
                                    agpsGiftsEnabled = agpsGiftsDraft,
                                    agpsGuestSpeakAllowed = agpsGuestSpeakDraft,
                                    agpsMaxSeats = agpsMaxSeatsDraft
                                )
                            )
                        },
                        topColor = AdminGold,
                        bottomColor = AdminGoldDeep,
                        lipColor = AdminObsidian,
                        textColor = AdminObsidian,
                        borderColor = Color.White.copy(alpha = 0.7f),
                        leadingGlyph = Ultra3DGlyph.SAVE,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_save_agps_policy_btn")
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search Room Name, Code (VP...), or Owner") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AdminCyan,
                    unfocusedBorderColor = AdminBorder,
                    focusedTextColor = AdminTextPrimary,
                    unfocusedTextColor = AdminTextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_agps_search")
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "LIVE" to "Live (${voiceRooms.count { it.status == "LIVE" }})",
                    "CLOSED" to "Closed (${voiceRooms.count { it.status == "CLOSED" }})",
                    "ALL" to "All (${voiceRooms.size})"
                ).forEach { (key, label) ->
                    val sel = statusFilter == key
                    Ultra3DChip(
                        selected = sel,
                        onClick = { statusFilter = key },
                        selectedTopColor = AdminCyan,
                        selectedBottomColor = AdminElectricBlue,
                        selectedLipColor = AdminObsidian,
                        unselectedTopColor = AdminSurfaceAlt,
                        unselectedBottomColor = AdminCharcoal,
                        unselectedLipColor = AdminObsidian,
                        label = {
                            Text(
                                label,
                                color = if (sel) AdminObsidian else AdminTextPrimary,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    )
                }
            }
        }

        if (filteredVoiceRooms.isEmpty()) {
            item {
                AdminGlassCard {
                    Text(
                        "No AGPS voice rooms match this filter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AdminTextSecondary
                    )
                }
            }
        } else {
            items(filteredVoiceRooms.take(35), key = { it.id.ifBlank { it.roomCode } }) { room ->
                val isLive = room.status == "LIVE"
                AdminGlassCard(
                    borderColor = if (isLive) AdminEmerald.copy(alpha = 0.55f) else AdminRed.copy(alpha = 0.45f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${room.roomName.ifBlank { "Voice Lounge" }} • ${room.roomCode}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AdminTextPrimary
                                )
                                Text(
                                    text = "${room.category} • ${room.visibility}" +
                                        if (room.hasPassword) " • PW PROTECTED" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (room.isPrivateRoom) AdminAmber else AdminCyan
                                )
                            }
                            AdminStatusPill(
                                label = room.status,
                                color = if (isLive) AdminEmerald else AdminRed
                            )
                        }
                        Text(
                            text = "ID: ${room.id.take(18)} • Owner: ${room.ownerName.ifBlank { room.ownerUid.take(8) }} (${room.ownerPlayerCode})",
                            style = MaterialTheme.typography.labelSmall,
                            color = AdminTextSecondary
                        )
                        Text(
                            text = "${room.activeSpeakerCount}/${room.seatCount} Mics • ${room.memberUids.size} Members • 🎁 ${room.totalGiftsValue}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AdminGold
                        )
                        if (room.announcement.isNotBlank()) {
                            Text(
                                text = "Notice: ${room.announcement}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AdminTextPrimary
                            )
                        }
                        if (room.closeReason.isNotBlank()) {
                            Text(
                                text = "Closed Reason: ${room.closeReason}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AdminRed
                            )
                        }
                        if (isLive) {
                            Ultra3DCompactButton(
                                text = "Close Voice Room",
                                onClick = { closeTargetRoom = room },
                                outlined = true,
                                textColor = AdminRed,
                                borderColor = AdminRed.copy(alpha = 0.65f),
                                leadingGlyph = Ultra3DGlyph.CLOSE,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_close_voice_room_${room.roomCode}")
                            )
                        }
                    }
                }
            }
        }
    }

    closeTargetRoom?.let { target ->
        var reason by remember(target.id) { mutableStateOf("Closed by Owner moderation") }
        AlertDialog(
            onDismissRequest = { closeTargetRoom = null },
            containerColor = AdminSurface,
            title = { Text("Close Voice Room ${target.roomCode}?", color = AdminRed) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Terminate \"${target.roomName.ifBlank { target.roomCode }}\" and disconnect all speakers & listeners.",
                        color = AdminTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    AdminTextField(reason, { reason = it }, "Closure Reason")
                }
            },
            confirmButton = {
                Ultra3DCompactButton(
                    text = "Confirm Close",
                    onClick = {
                        onCloseVoiceRoom(target.id, reason.trim().ifBlank { "Closed by Owner moderation" })
                        closeTargetRoom = null
                    },
                    topColor = AdminRed,
                    bottomColor = Color(0xFF991B1B),
                    lipColor = AdminObsidian,
                    textColor = AdminTextPrimary,
                    borderColor = Color.White.copy(alpha = 0.55f)
                )
            },
            dismissButton = {
                TextButton(onClick = { closeTargetRoom = null }) { Text("Cancel", color = AdminTextSecondary) }
            }
        )
    }
}
