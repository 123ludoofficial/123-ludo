package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.GuestAccountPolicy
import com.example.model.MatchConfig
import com.example.model.MatchInviteEntry
import com.example.model.MatchRoom
import com.example.model.PlayerColor
import com.example.model.UserProfile
import com.example.ui.components.CoinGlyph
import com.example.ui.components.Dimensional3DButton
import com.example.ui.components.GlassCard
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.Ultra3DChip
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.example.ui.components.Ultra3DIconBezel
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldShadow
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LudoBlue
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoRed
import com.example.ui.theme.LudoYellow
import com.example.ui.theme.SapphireBright
import com.example.ui.theme.SapphireDeep
import com.example.ui.theme.SapphireShadow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchmakingScreen(
    isOnlineMode: Boolean,
    profile: UserProfile,
    waitingRooms: List<MatchRoom>,
    myActiveRooms: List<MatchRoom> = emptyList(),
    onlinePlayersCount: Int = 0,
    searchingQueueCount: Int = 0,
    incomingInvites: List<MatchInviteEntry> = emptyList(),
    onBack: () -> Unit,
    onStartBotMatch: (MatchConfig) -> Unit,
    onAutoMatchOnline: suspend (Int, Int) -> Result<MatchRoom> = { _, _ -> Result.failure(UnsupportedOperationException()) },
    onCreateOnlineRoom: suspend (Int, Int) -> Result<MatchRoom>,
    onJoinRoomByCode: suspend (String) -> Result<MatchRoom> = { Result.failure(UnsupportedOperationException()) },
    onJoinOnlineRoom: suspend (MatchRoom) -> Result<MatchRoom>,
    onRespondMatchInvite: suspend (MatchInviteEntry, Boolean) -> Result<MatchRoom?> = { _, _ -> Result.success(null) },
    onLeaveWaitingRoom: suspend (String) -> Result<Unit> = { Result.success(Unit) },
    onUpgradeAccount: () -> Unit = {},
    onOpenRoomsHub: () -> Unit = {},
    onEnterOnlineGame: (MatchConfig) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var maxPlayers by remember { mutableIntStateOf(4) }
    var entryStake by remember { mutableIntStateOf(500) }
    var selectedColor by remember { mutableStateOf(PlayerColor.RED) }
    var vsComputer by remember { mutableStateOf(true) }
    var activeWaitingRoom by remember { mutableStateOf<MatchRoom?>(null) }
    var roomCodeInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val radarAnim = rememberInfiniteTransition(label = "radar")
    val radarAngle by radarAnim.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing)),
        label = "angle"
    )

    fun shareInvite(code: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(
                Intent.EXTRA_TEXT,
                "Join my 123 LUDO PAKISTAN match! Enter Room Code: $code"
            )
            type = "text/plain"
        }
        context.startActivity(Intent.createChooser(sendIntent, "Invite Friends to 123 Ludo"))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Ultra3DIconBezel(
                glyph = Ultra3DGlyph.BACK,
                contentDescription = "Back",
                onClick = onBack,
                testTag = "matchmaking_back"
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = if (isOnlineMode) "Online Multiplayer" else "Offline Arena",
                style = MaterialTheme.typography.headlineMedium,
                color = GoldBright
            )
        }

        // Live Real Player Availability Strip (never bots)
        if (isOnlineMode) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(EmeraldBright)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "$onlinePlayersCount Online Players",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldBright
                    )
                }
                Text(
                    text = "$searchingQueueCount In Queue • ${waitingRooms.size} Rooms",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldBright
                )
            }
            Spacer(Modifier.height(8.dp))
            Dimensional3DButton(
                text = "Open Multiplayer Room Hub",
                onClick = onOpenRoomsHub,
                height = 42.dp,
                topColor = SapphireBright,
                bottomColor = SapphireDeep,
                lipColor = SapphireShadow,
                leadingContent = { Ultra3DIcon(Ultra3DGlyph.ROOM, accentColor = GoldBright, modifier = Modifier.size(18.dp)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                testTag = "matchmaking_open_rooms_hub"
            )
        }

        // Incoming Friend Game Invites
        if (isOnlineMode && incomingInvites.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            val invite = incomingInvites.first()
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                borderColor = GoldBright,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Invite from ${invite.fromName}",
                            style = MaterialTheme.typography.labelLarge,
                            color = GoldBright
                        )
                        Text(
                            text = "Room ${invite.roomCode} • ${invite.maxPlayers}P • ${invite.entryStake} Coins",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                    Dimensional3DButton(
                        text = "Join",
                        enabled = !busy,
                        onClick = {
                            busy = true
                            scope.launch {
                                onRespondMatchInvite(invite, true)
                                    .onSuccess { joined ->
                                        busy = false
                                        if (joined != null) {
                                            onEnterOnlineGame(
                                                MatchConfig(
                                                    isOnline = true,
                                                    maxPlayers = joined.maxPlayers,
                                                    entryStake = joined.entryStake,
                                                    onlineRoomId = joined.id,
                                                    roomCode = joined.roomCode
                                                )
                                            )
                                        }
                                    }
                                    .onFailure {
                                        busy = false
                                        errorMsg = it.localizedMessage ?: "Invite unavailable"
                                    }
                            }
                        },
                        height = 40.dp,
                        modifier = Modifier.width(96.dp),
                        testTag = "matchmaking_accept_invite"
                    )
                }
            }
        }

        // Reconnect Banner for active/waiting online rooms
        if (isOnlineMode && myActiveRooms.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            val resumeRoom = myActiveRooms.first()
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                borderColor = EmeraldBright,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (resumeRoom.status == "PLAYING") "Match In Progress" else "Active Waiting Room",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldBright
                        )
                        Text(
                            text = "Room ${resumeRoom.roomCode} • ${resumeRoom.memberUids.size}/${resumeRoom.maxPlayers} Players",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                    Dimensional3DButton(
                        text = "Reconnect",
                        onClick = {
                            onEnterOnlineGame(
                                MatchConfig(
                                    isOnline = true,
                                    maxPlayers = resumeRoom.maxPlayers,
                                    entryStake = resumeRoom.entryStake,
                                    onlineRoomId = resumeRoom.id,
                                    roomCode = resumeRoom.roomCode
                                )
                            )
                        },
                        leadingContent = { Ultra3DIcon(Ultra3DGlyph.SWAP, accentColor = TextPrimary, modifier = Modifier.size(18.dp)) },
                        height = 40.dp,
                        modifier = Modifier.width(136.dp),
                        testTag = "reconnect_match_button"
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Animated Radar & 4 Player Slots Card
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val room = activeWaitingRoom
                val filledCount = room?.memberUids?.size ?: 1
                Text(
                    text = if (room != null) "Room ${room.roomCode} • $filledCount/${room.maxPlayers} Players"
                    else if (isOnlineMode) "Configure Online Arena"
                    else if (vsComputer) "Vs Computer ($maxPlayers Players)"
                    else "Pass & Play ($maxPlayers Players)",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier.size(164.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension / 2f
                        // Concave 3D radar dome lens backdrop
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color(0x550F4D3F), Color(0x66061C2E), Color(0xAA030B14)),
                                center = Offset(c.x - r * 0.15f, c.y - r * 0.15f),
                                radius = r * 1.15f
                            ),
                            radius = r * 0.96f,
                            center = c
                        )
                        listOf(0.35f, 0.65f, 0.95f).forEach { factor ->
                            drawCircle(
                                color = if (factor == 0.95f) GoldPrimary.copy(alpha = 0.55f) else EmeraldBright.copy(alpha = 0.28f),
                                radius = r * factor,
                                center = c,
                                style = Stroke(width = if (factor == 0.95f) 3.5f else 2f)
                            )
                        }
                        // Soft glowing radar sweep wedge
                        drawArc(
                            brush = Brush.sweepGradient(
                                0f to Color.Transparent,
                                0.14f to EmeraldBright.copy(alpha = 0.34f),
                                0.16f to Color.Transparent,
                                center = c
                            ),
                            startAngle = radarAngle - 50f,
                            sweepAngle = 50f,
                            useCenter = true
                        )
                        val rad = Math.toRadians(radarAngle.toDouble())
                        drawLine(
                            brush = Brush.linearGradient(listOf(Color.White, EmeraldBright, Color.Transparent)),
                            start = c,
                            end = Offset(
                                c.x + (r * 0.95f * cos(rad)).toFloat(),
                                c.y + (r * 0.95f * sin(rad)).toFloat()
                            ),
                            strokeWidth = 5f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(listOf(Color.White, GoldBright, GoldDeep)),
                            radius = 6f,
                            center = c
                        )
                    }

                    val slot1Filled = if (!isOnlineMode) maxPlayers >= 3 else filledCount >= 2
                    val slot2Filled = if (!isOnlineMode) maxPlayers >= 2 else filledCount >= 3
                    val slot3Filled = if (!isOnlineMode) maxPlayers == 4 else filledCount >= 4

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            PlayerAvatarBadge(profile.avatarIndex, profile.frameId, size = 42.dp)
                            SlotAvatarOrBlank(isFilled = slot1Filled, idx = 1)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            SlotAvatarOrBlank(isFilled = slot2Filled, idx = 2)
                            SlotAvatarOrBlank(isFilled = slot3Filled, idx = 3)
                        }
                    }
                }

                if (room != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Dimensional3DButton(
                            text = "Invite (${room.roomCode})",
                            onClick = { shareInvite(room.roomCode) },
                            leadingContent = { Ultra3DIcon(Ultra3DGlyph.SHARE, accentColor = TextPrimary, modifier = Modifier.size(18.dp)) },
                            height = 40.dp,
                            topColor = SapphireBright,
                            bottomColor = SapphireDeep,
                            lipColor = SapphireShadow,
                            modifier = Modifier.weight(1f),
                            testTag = "share_room_invite_button"
                        )
                        Dimensional3DButton(
                            text = "Cancel",
                            onClick = {
                                scope.launch {
                                    onLeaveWaitingRoom(room.id)
                                    activeWaitingRoom = null
                                }
                            },
                            height = 40.dp,
                            topColor = DangerRed,
                            bottomColor = Color(0xFF7F1D1D),
                            lipColor = Color(0xFF450A0A),
                            modifier = Modifier.width(104.dp),
                            testTag = "leave_waiting_room_button"
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Match Settings Card
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (!isOnlineMode) {
                    Text("Game Mode", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Ultra3DChip(
                            selected = vsComputer,
                            onClick = { vsComputer = true },
                            selectedTopColor = EmeraldBright,
                            selectedBottomColor = EmeraldPrimary,
                            selectedLipColor = Color(0xFF024833),
                            leadingIcon = {
                                Ultra3DIcon(
                                    glyph = Ultra3DGlyph.BOT,
                                    accentColor = if (vsComputer) BgAbyss else GoldBright,
                                    modifier = Modifier.size(17.dp)
                                )
                            },
                            label = {
                                Text(
                                    "Vs Computer",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (vsComputer) BgAbyss else TextPrimary
                                )
                            },
                            modifier = Modifier.testTag("mode_vs_computer")
                        )
                        Ultra3DChip(
                            selected = !vsComputer,
                            onClick = { vsComputer = false },
                            selectedTopColor = GoldBright,
                            selectedBottomColor = GoldPrimary,
                            selectedLipColor = GoldShadow,
                            leadingIcon = {
                                Ultra3DIcon(
                                    glyph = Ultra3DGlyph.SOCIAL,
                                    accentColor = if (!vsComputer) BgAbyss else GoldBright,
                                    modifier = Modifier.size(17.dp)
                                )
                            },
                            label = {
                                Text(
                                    "Pass & Play",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (!vsComputer) BgAbyss else TextPrimary
                                )
                            },
                            modifier = Modifier.testTag("mode_pass_and_play")
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }

                Text("Players", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(2, 3, 4).forEach { count ->
                        val selected = maxPlayers == count
                        Ultra3DChip(
                            selected = selected,
                            onClick = { maxPlayers = count },
                            selectedTopColor = EmeraldBright,
                            selectedBottomColor = EmeraldPrimary,
                            selectedLipColor = Color(0xFF024833),
                            label = {
                                Text(
                                    "$count Players",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) BgAbyss else TextPrimary
                                )
                            },
                            modifier = Modifier.testTag("players_chip_$count")
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Entry Stake", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(500, 2500, 10000).forEach { stake ->
                        val selected = entryStake == stake
                        Ultra3DChip(
                            selected = selected,
                            onClick = { entryStake = stake },
                            selectedTopColor = GoldBright,
                            selectedBottomColor = GoldPrimary,
                            selectedLipColor = GoldShadow,
                            leadingIcon = { CoinGlyph(Modifier.size(16.dp)) },
                            label = {
                                Text(
                                    "$stake",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) BgAbyss else TextPrimary
                                )
                            },
                            modifier = Modifier.testTag("stake_chip_$stake")
                        )
                    }
                }

                if (!isOnlineMode) {
                    Spacer(Modifier.height(12.dp))
                    Text("Your Pawn Color", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PlayerColor.entries.forEach { color ->
                            val swatch = when (color) {
                                PlayerColor.RED -> LudoRed
                                PlayerColor.GREEN -> LudoGreen
                                PlayerColor.YELLOW -> LudoYellow
                                PlayerColor.BLUE -> LudoBlue
                            }
                            val selected = selectedColor == color
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .shadow(if (selected) 8.dp else 4.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(Color.White.copy(alpha = 0.72f), swatch, swatch.copy(alpha = 0.75f)),
                                            center = Offset(18f, 18f),
                                            radius = 85f
                                        )
                                    )
                                    .border(
                                        width = if (selected) 3.dp else 1.25.dp,
                                        color = if (selected) GoldBright else Color.White.copy(alpha = 0.45f),
                                        shape = CircleShape
                                    )
                                    .clickable { selectedColor = color }
                                    .testTag("color_pick_${color.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Ultra3DIcon(
                                        glyph = Ultra3DGlyph.CHECK,
                                        accentColor = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (errorMsg != null) {
            Spacer(Modifier.height(10.dp))
            Text(errorMsg!!, color = DangerRed, style = MaterialTheme.typography.bodyMedium)
        }

        Spacer(Modifier.height(14.dp))

        if (!isOnlineMode) {
            Dimensional3DButton(
                text = if (vsComputer) "START $maxPlayers-PLAYER AI MATCH" else "START $maxPlayers-PLAYER PASS & PLAY",
                onClick = {
                    if (profile.coins < entryStake) {
                        errorMsg = "Need $entryStake Coins to enter this table."
                    } else {
                        onStartBotMatch(
                            MatchConfig(
                                isOnline = false,
                                maxPlayers = maxPlayers,
                                entryStake = entryStake,
                                preferredColor = selectedColor,
                                vsComputer = vsComputer
                            )
                        )
                    }
                },
                leadingContent = { Ultra3DIcon(Ultra3DGlyph.BOLT, accentColor = TextPrimary, modifier = Modifier.size(18.dp)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                testTag = "start_bot_match_button"
            )
        } else {
            // Auto-matchmaking & Room Hosting actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Dimensional3DButton(
                    text = "AUTO MATCH",
                    enabled = !busy,
                    onClick = {
                        errorMsg = null
                        if (profile.coins < entryStake) {
                            errorMsg = "Need $entryStake Coins to enter."
                            return@Dimensional3DButton
                        }
                        busy = true
                        scope.launch {
                            onAutoMatchOnline(maxPlayers, entryStake)
                                .onSuccess { room ->
                                    busy = false
                                    onEnterOnlineGame(
                                        MatchConfig(
                                            isOnline = true,
                                            maxPlayers = room.maxPlayers,
                                            entryStake = room.entryStake,
                                            onlineRoomId = room.id,
                                            roomCode = room.roomCode
                                        )
                                    )
                                }
                                .onFailure { err ->
                                    busy = false
                                    errorMsg = err.localizedMessage ?: "Matchmaking failed"
                                }
                        }
                    },
                    leadingContent = { Ultra3DIcon(Ultra3DGlyph.BOLT, accentColor = TextPrimary, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1f),
                    testTag = "auto_match_button"
                )

                Dimensional3DButton(
                    text = if (activeWaitingRoom == null) "CREATE ROOM" else "ENTER ROOM",
                    enabled = !busy,
                    onClick = {
                        errorMsg = null
                        val currentRoom = activeWaitingRoom
                        if (currentRoom != null) {
                            onEnterOnlineGame(
                                MatchConfig(
                                    isOnline = true,
                                    maxPlayers = currentRoom.maxPlayers,
                                    entryStake = currentRoom.entryStake,
                                    onlineRoomId = currentRoom.id,
                                    roomCode = currentRoom.roomCode
                                )
                            )
                        } else if (profile.coins < entryStake) {
                            errorMsg = "Need $entryStake Coins to host this room."
                        } else {
                            busy = true
                            scope.launch {
                                onCreateOnlineRoom(maxPlayers, entryStake)
                                    .onSuccess { created ->
                                        activeWaitingRoom = created
                                        busy = false
                                    }
                                    .onFailure { err ->
                                        busy = false
                                        errorMsg = err.localizedMessage ?: "Failed to create room"
                                    }
                            }
                        }
                    },
                    topColor = SapphireBright,
                    bottomColor = SapphireDeep,
                    lipColor = SapphireShadow,
                    leadingContent = { Ultra3DIcon(Ultra3DGlyph.ADD, accentColor = TextPrimary, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1f),
                    testTag = "create_online_room_button"
                )
            }

            Spacer(Modifier.height(12.dp))

            // Join Friend by Room Code
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = roomCodeInput,
                        onValueChange = { roomCodeInput = it },
                        placeholder = { Text("Friend Room Code (e.g. PK4821)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = GoldPrimary.copy(alpha = 0.4f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("join_room_code_input")
                    )
                    Spacer(Modifier.width(8.dp))
                    Dimensional3DButton(
                        text = "Join",
                        enabled = !busy && roomCodeInput.isNotBlank(),
                        onClick = {
                            errorMsg = null
                            busy = true
                            scope.launch {
                                onJoinRoomByCode(roomCodeInput)
                                    .onSuccess { joined ->
                                        busy = false
                                        roomCodeInput = ""
                                        onEnterOnlineGame(
                                            MatchConfig(
                                                isOnline = true,
                                                maxPlayers = joined.maxPlayers,
                                                entryStake = joined.entryStake,
                                                onlineRoomId = joined.id,
                                                roomCode = joined.roomCode
                                            )
                                        )
                                    }
                                    .onFailure { err ->
                                        busy = false
                                        errorMsg = err.localizedMessage ?: "Room not found"
                                    }
                            }
                        },
                        height = 48.dp,
                        modifier = Modifier.width(86.dp),
                        testTag = "join_room_by_code_button"
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Open Waiting Rooms List
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Open Pakistan Rooms (${waitingRooms.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldBright
                    )
                    Spacer(Modifier.height(8.dp))
                    if (waitingRooms.isEmpty()) {
                        Text(
                            text = "No open rooms yet — tap Auto Match or Create Room above!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    } else {
                        waitingRooms.forEach { room ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .shadow(6.dp, RoundedCornerShape(14.dp), ambientColor = Color.Black, spotColor = Color.Black)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xCC11304E), Color(0xCC091B2E))
                                        )
                                    )
                                    .border(1.dp, GoldPrimary.copy(alpha = 0.38f), RoundedCornerShape(14.dp))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = "Room ${room.roomCode} • ${room.playerNames.firstOrNull() ?: "Host"}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "${room.memberUids.size}/${room.maxPlayers} Players • ${room.entryStake} Coins",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                    }
                                    Dimensional3DButton(
                                        text = "Join",
                                        onClick = {
                                            busy = true
                                            scope.launch {
                                                onJoinOnlineRoom(room)
                                                    .onSuccess { joined ->
                                                        busy = false
                                                        onEnterOnlineGame(
                                                            MatchConfig(
                                                                isOnline = true,
                                                                maxPlayers = joined.maxPlayers,
                                                                entryStake = joined.entryStake,
                                                                onlineRoomId = joined.id,
                                                                roomCode = joined.roomCode
                                                            )
                                                        )
                                                    }
                                                    .onFailure { err ->
                                                        busy = false
                                                        errorMsg = err.localizedMessage ?: "Failed to join"
                                                    }
                                            }
                                        },
                                        height = 38.dp,
                                        topColor = SapphireBright,
                                        bottomColor = SapphireDeep,
                                        lipColor = SapphireShadow,
                                        modifier = Modifier.width(96.dp),
                                        testTag = "join_room_${room.roomCode}"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlotAvatarOrBlank(isFilled: Boolean, idx: Int) {
    if (isFilled) {
        PlayerAvatarBadge(avatarIndex = idx, size = 42.dp)
    } else {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(0x55061528))
                .border(1.5.dp, GoldPrimary.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("?", color = TextSecondary, style = MaterialTheme.typography.titleMedium)
        }
    }
}
