package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.RoomSecurityPolicy
import com.example.model.FriendEntry
import com.example.model.MatchConfig
import com.example.model.MatchRoom
import com.example.model.PlayerColor
import com.example.model.RoomChatMessage
import com.example.model.RoomRuleVariant
import com.example.model.UserProfile
import com.example.ui.components.Dimensional3DButton
import com.example.ui.components.GlassCard
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.RoomChatDialog
import com.example.ui.components.RoyalBackdrop
import com.example.ui.components.Ultra3DCompactButton
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.example.ui.components.Ultra3DIconBezel
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.BgDeepSapphire
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldShadow
import com.example.ui.theme.LudoBlue
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoRed
import com.example.ui.theme.LudoYellow
import com.example.ui.theme.SapphireBright
import com.example.ui.theme.SapphireDeep
import com.example.ui.theme.SapphireShadow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoomLobbyScreen(
    roomId: String,
    profile: UserProfile,
    roomFlow: Flow<MatchRoom?>,
    messagesFlow: Flow<List<RoomChatMessage>>,
    friends: List<FriendEntry>,
    mutedUids: Set<String>,
    onToggleReady: (String) -> Unit,
    onUpdateSettings: (String, String, String, Int, Int, String, Int) -> Unit,
    onSetLocked: (String, Boolean) -> Unit,
    onKickPlayer: (String, String) -> Unit,
    onTransferHost: (String, String) -> Unit,
    onInviteFriend: (FriendEntry, MatchRoom) -> Unit,
    onSendChat: (String, String, String) -> Unit,
    onToggleMute: (String) -> Unit,
    onReport: (category: String, targetCode: String, description: String) -> Unit,
    onStartMatch: suspend (String) -> Result<Unit>,
    onCloseRoom: suspend (String) -> Result<Unit>,
    onLeaveRoom: suspend (String) -> Result<Unit>,
    onEnterPlayingMatch: (MatchConfig) -> Unit,
    onExitToHub: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val room by roomFlow.collectAsStateWithLifecycle(initialValue = null)
    val messages by messagesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var initialWaitElapsed by remember(roomId) { mutableStateOf(false) }
    var showChat by remember { mutableStateOf(false) }
    var showInviteFriends by remember { mutableStateOf(false) }
    var showEditSettings by remember { mutableStateOf(false) }
    var showCloseConfirm by remember { mutableStateOf(false) }
    var kickTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(roomId) {
        delay(2200)
        initialWaitElapsed = true
    }

    LaunchedEffect(room?.status) {
        val current = room
        if (current != null && current.status == "PLAYING") {
            onEnterPlayingMatch(
                MatchConfig(
                    isOnline = true,
                    maxPlayers = current.maxPlayers,
                    entryStake = current.entryStake,
                    onlineRoomId = current.id,
                    roomCode = current.roomCode,
                    isTestMatch = current.testMatch,
                    ruleVariant = current.ruleVariant,
                    turnDurationSec = current.turnDurationSec
                )
            )
        }
    }

    BackHandler {
        val current = room
        if (current == null || current.status == "CLOSED" || profile.userId in current.kickedUids) {
            onExitToHub()
        } else {
            scope.launch {
                onLeaveRoom(current.id)
                onExitToHub()
            }
        }
    }

    val currentRoom = room
    if (currentRoom == null) {
        RoyalBackdrop {
            Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                if (!initialWaitElapsed) {
                    CircularProgressIndicator(color = GoldPrimary)
                } else {
                    GlassCard(modifier = Modifier.widthIn(max = 380.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Room Unavailable", style = MaterialTheme.typography.headlineSmall, color = GoldBright)
                            Text("This room was closed or no longer exists.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Dimensional3DButton(
                                text = "Return to Room Hub",
                                onClick = onExitToHub,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "lobby_unavailable_exit"
                            )
                        }
                    }
                }
            }
        }
        return
    }

    if (profile.userId in currentRoom.kickedUids || currentRoom.status == "CLOSED") {
        val reason = if (profile.userId in currentRoom.kickedUids) {
            "You were removed from ${currentRoom.roomName} by the Host."
        } else {
            currentRoom.closeReason.ifBlank { "This room has been closed." }
        }
        RoyalBackdrop {
            Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                GlassCard(modifier = Modifier.widthIn(max = 380.dp), borderColor = DangerRed) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (profile.userId in currentRoom.kickedUids) "Removed from Room" else "Room Closed",
                            style = MaterialTheme.typography.headlineSmall,
                            color = DangerRed
                        )
                        Text(reason, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Dimensional3DButton(
                            text = "Back to Room Hub",
                            onClick = onExitToHub,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "lobby_closed_exit"
                        )
                    }
                }
            }
        }
        return
    }

    val isHost = currentRoom.hostUid == profile.userId
    val isReady = profile.userId in currentRoom.readyUids
    val seatMapping = when (currentRoom.maxPlayers) {
        2 -> listOf(0, 2)
        3 -> listOf(0, 1, 2)
        else -> listOf(0, 1, 2, 3)
    }

    fun copyRoomCode() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Room ID", currentRoom.roomCode))
        Toast.makeText(context, "Copied Room ID ${currentRoom.roomCode}", Toast.LENGTH_SHORT).show()
    }

    fun shareInviteLink() {
        val link = RoomSecurityPolicy.buildRoomInviteLink(currentRoom.roomCode)
        val intent = Intent(Intent.ACTION_SEND).apply {
            putExtra(
                Intent.EXTRA_TEXT,
                "Join my 123 LUDO PAKISTAN room '${currentRoom.roomName}'!\nRoom ID: ${currentRoom.roomCode}\n$link"
            )
            type = "text/plain"
        }
        context.startActivity(Intent.createChooser(intent, "Share Room Invite"))
    }

    RoyalBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Ultra3DIconBezel(
                        glyph = Ultra3DGlyph.BACK,
                        contentDescription = "Leave Lobby",
                        onClick = {
                            scope.launch {
                                onLeaveRoom(currentRoom.id)
                                onExitToHub()
                            }
                        },
                        testTag = "lobby_back_button"
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = currentRoom.roomName.ifBlank { "Room ${currentRoom.roomCode}" },
                            style = MaterialTheme.typography.titleLarge,
                            color = GoldBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "ID: ${currentRoom.roomCode} • ${currentRoom.memberUids.size}/${currentRoom.maxPlayers} Players",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                if (isHost) {
                    Ultra3DIconBezel(
                        glyph = if (currentRoom.locked) Ultra3DGlyph.LOCK else Ultra3DGlyph.UNLOCK,
                        contentDescription = if (currentRoom.locked) "Unlock Room" else "Lock Room",
                        onClick = { onSetLocked(currentRoom.id, !currentRoom.locked) },
                        accentColor = if (currentRoom.locked) DangerRed else EmeraldBright,
                        borderColor = if (currentRoom.locked) DangerRed.copy(alpha = 0.7f) else EmeraldBright.copy(alpha = 0.7f),
                        testTag = "lobby_lock_toggle"
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Room Badges Strip
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                contentPadding = PaddingValues(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LobbyInfoPill(currentRoom.visibility, if (currentRoom.isPrivateRoom) GoldBright else EmeraldBright)
                    if (currentRoom.hasPassword) LobbyInfoPill("PASSWORD", GoldPrimary)
                    if (currentRoom.locked) LobbyInfoPill("LOCKED", DangerRed)
                    LobbyInfoPill(RoomRuleVariant.fromId(currentRoom.ruleVariant).label, SapphireBright)
                    LobbyInfoPill("${currentRoom.turnDurationSec}s Turn", TextPrimary)
                    LobbyInfoPill(if (currentRoom.entryStake == 0) "Free Match" else "${currentRoom.entryStake} Coins", GoldBright)
                }
            }

            Spacer(Modifier.height(10.dp))

            // 4-Seat Lobby Player Cards
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Seated Players", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                        Text(
                            text = "${currentRoom.readyUids.size}/${currentRoom.memberUids.size} Ready",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldBright
                        )
                    }

                    seatMapping.forEachIndexed { memberIdx, seatIdx ->
                        val color = PlayerColor.fromSeat(seatIdx)
                        val seatColor = when (color) {
                            PlayerColor.RED -> LudoRed
                            PlayerColor.GREEN -> LudoGreen
                            PlayerColor.YELLOW -> LudoYellow
                            PlayerColor.BLUE -> LudoBlue
                        }
                        val memberUid = currentRoom.memberUids.getOrNull(memberIdx)
                        if (memberUid != null) {
                            val name = currentRoom.playerNames.getOrElse(memberIdx) { "Player ${memberIdx + 1}" }
                            val avatar = currentRoom.playerAvatars.getOrElse(memberIdx) { seatIdx }
                            val playerCode = currentRoom.playerCodes.getOrElse(memberIdx) { "PK-PLAYER" }
                            val level = currentRoom.playerLevels.getOrElse(memberIdx) { 1 }
                            val seatIsHost = memberUid == currentRoom.hostUid
                            val seatReady = seatIsHost || memberUid in currentRoom.readyUids

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(6.dp, RoundedCornerShape(14.dp), ambientColor = Color.Black, spotColor = Color.Black)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Brush.verticalGradient(listOf(Color(0xD9102A46), Color(0xD9071728))))
                                    .border(
                                        width = 1.2.dp,
                                        color = if (seatReady) EmeraldBright.copy(alpha = 0.6f) else GoldPrimary.copy(alpha = 0.3f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Box(
                                            modifier = Modifier
                                                .size(11.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.radialGradient(
                                                        listOf(Color.White.copy(alpha = 0.8f), seatColor)
                                                    )
                                                )
                                                .border(0.8.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        PlayerAvatarBadge(avatarIndex = avatar, level = level, size = 40.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = name,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (seatIsHost) {
                                                    Ultra3DIcon(
                                                        glyph = Ultra3DGlyph.CROWN,
                                                        accentColor = GoldBright,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "$playerCode • ${if (seatIsHost) "HOST" else if (seatReady) "READY" else "WAITING"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (seatReady) EmeraldBright else GoldBright
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (isHost && memberUid != profile.userId) {
                                            Ultra3DIconBezel(
                                                glyph = Ultra3DGlyph.SWAP,
                                                contentDescription = "Transfer Host",
                                                onClick = { onTransferHost(currentRoom.id, memberUid) },
                                                size = 38.dp,
                                                iconSize = 18.dp,
                                                accentColor = GoldBright
                                            )
                                            Ultra3DIconBezel(
                                                glyph = Ultra3DGlyph.REMOVE_USER,
                                                contentDescription = "Kick Player",
                                                onClick = { kickTarget = memberUid to name },
                                                size = 38.dp,
                                                iconSize = 18.dp,
                                                accentColor = DangerRed,
                                                borderColor = DangerRed.copy(alpha = 0.6f),
                                                testTag = "lobby_kick_$memberUid"
                                            )
                                        } else if (memberUid != profile.userId) {
                                            Ultra3DIconBezel(
                                                glyph = Ultra3DGlyph.FLAG,
                                                contentDescription = "Report Player",
                                                onClick = {
                                                    onReport("ROOM", playerCode, "Reported player $name in Room ${currentRoom.roomCode}")
                                                },
                                                size = 38.dp,
                                                iconSize = 18.dp,
                                                accentColor = DangerRed,
                                                borderColor = DangerRed.copy(alpha = 0.55f)
                                            )
                                        } else if (seatReady) {
                                            Ultra3DIcon(
                                                glyph = Ultra3DGlyph.CHECK,
                                                accentColor = EmeraldBright,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0x4408192B),
                                border = BorderStroke(1.dp, seatColor.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${color.label} Seat — Open",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                    TextButton(onClick = { showInviteFriends = true }) {
                                        Text("+ Invite", color = GoldBright)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Invite / Share / Copy / Room Chat Bar
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Dimensional3DButton(
                    text = "Copy ID",
                    onClick = { copyRoomCode() },
                    height = 42.dp,
                    topColor = SapphireBright,
                    bottomColor = SapphireDeep,
                    lipColor = SapphireShadow,
                    leadingContent = { Ultra3DIcon(Ultra3DGlyph.COPY, accentColor = TextPrimary, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.weight(1f),
                    testTag = "lobby_copy_code"
                )
                Dimensional3DButton(
                    text = "Share Link",
                    onClick = { shareInviteLink() },
                    height = 42.dp,
                    topColor = SapphireBright,
                    bottomColor = SapphireDeep,
                    lipColor = SapphireShadow,
                    leadingContent = { Ultra3DIcon(Ultra3DGlyph.SHARE, accentColor = TextPrimary, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.weight(1f),
                    testTag = "lobby_share_link"
                )
                Dimensional3DButton(
                    text = "Invite",
                    onClick = { showInviteFriends = true },
                    height = 42.dp,
                    topColor = GoldPrimary,
                    bottomColor = GoldDeep,
                    lipColor = GoldShadow,
                    textColor = BgAbyss,
                    leadingContent = { Ultra3DIcon(Ultra3DGlyph.SOCIAL, accentColor = BgAbyss, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.weight(1f),
                    testTag = "lobby_invite_friends"
                )
                Dimensional3DButton(
                    text = "Chat (${messages.size})",
                    onClick = { showChat = true },
                    height = 42.dp,
                    leadingContent = { Ultra3DIcon(Ultra3DGlyph.CHAT, accentColor = TextPrimary, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.weight(1f),
                    testTag = "lobby_open_chat"
                )
            }

            Spacer(Modifier.height(12.dp))

            // Host Control Footer OR Member Ready Footer
            if (isHost) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 480.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Dimensional3DButton(
                        text = "Edit Rules",
                        onClick = { showEditSettings = true },
                        height = 44.dp,
                        topColor = SapphireBright,
                        bottomColor = SapphireDeep,
                        lipColor = SapphireShadow,
                        leadingContent = { Ultra3DIcon(Ultra3DGlyph.EDIT, accentColor = TextPrimary, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f),
                        testTag = "lobby_edit_settings"
                    )
                    Dimensional3DButton(
                        text = "Close Room",
                        onClick = { showCloseConfirm = true },
                        height = 44.dp,
                        topColor = DangerRed,
                        bottomColor = Color(0xFF7F1D1D),
                        lipColor = Color(0xFF450A0A),
                        modifier = Modifier.weight(1f),
                        testTag = "lobby_close_room"
                    )
                }
                Spacer(Modifier.height(10.dp))
                val canStart = currentRoom.memberUids.size >= 2 && !busy
                Dimensional3DButton(
                    text = if (currentRoom.memberUids.size < 2) "WAITING FOR PLAYERS (${currentRoom.memberUids.size}/${currentRoom.maxPlayers})" else "START MATCH NOW",
                    enabled = canStart,
                    onClick = {
                        busy = true
                        scope.launch {
                            onStartMatch(currentRoom.id)
                            busy = false
                        }
                    },
                    leadingContent = { Ultra3DIcon(Ultra3DGlyph.BOLT, accentColor = TextPrimary, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 480.dp),
                    testTag = "lobby_start_match_button"
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 480.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Dimensional3DButton(
                        text = if (isReady) "READY ✓" else "READY UP",
                        onClick = { onToggleReady(currentRoom.id) },
                        topColor = if (isReady) GoldPrimary else EmeraldPrimary,
                        bottomColor = if (isReady) GoldDeep else EmeraldDeep,
                        lipColor = if (isReady) GoldShadow else Color(0xFF024833),
                        textColor = if (isReady) BgAbyss else TextPrimary,
                        modifier = Modifier.weight(1f),
                        testTag = "lobby_ready_button"
                    )
                    Dimensional3DButton(
                        text = "Leave",
                        onClick = {
                            scope.launch {
                                onLeaveRoom(currentRoom.id)
                                onExitToHub()
                            }
                        },
                        topColor = DangerRed,
                        bottomColor = Color(0xFF7F1D1D),
                        lipColor = Color(0xFF450A0A),
                        leadingContent = { Ultra3DIcon(Ultra3DGlyph.EXIT, accentColor = TextPrimary, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.width(120.dp),
                        testTag = "lobby_leave_button"
                    )
                }
            }
        }
    }

    if (showChat) {
        RoomChatDialog(
            roomCode = currentRoom.roomCode,
            currentUserId = profile.userId,
            messages = messages,
            mutedUids = mutedUids,
            onSendMessage = { text, type -> onSendChat(currentRoom.id, text, type) },
            onToggleMute = onToggleMute,
            onReportMessage = { msg ->
                onReport(
                    "CHAT",
                    msg.senderPlayerCode,
                    "Room ${currentRoom.roomCode} chat abuse by ${msg.senderName}: ${msg.text.take(80)}"
                )
            },
            onDismiss = { showChat = false }
        )
    }

    if (showInviteFriends) {
        AlertDialog(
            onDismissRequest = { showInviteFriends = false },
            containerColor = BgDeepSapphire,
            title = { Text("Invite Friends to ${currentRoom.roomCode}", color = GoldBright) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (friends.isEmpty()) {
                        Text("Add friends from the Friends screen to send instant invites.", color = TextSecondary)
                    } else {
                        friends.forEach { friend ->
                            val alreadySeated = friend.friendUid in currentRoom.memberUids
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    PlayerAvatarBadge(avatarIndex = friend.friendAvatarIndex, size = 34.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(friend.friendName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Text(friend.friendPlayerCode, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                }
                                TextButton(
                                    enabled = !alreadySeated,
                                    onClick = {
                                        onInviteFriend(friend, currentRoom)
                                        showInviteFriends = false
                                    }
                                ) {
                                    Text(
                                        text = if (alreadySeated) "Seated" else "Invite",
                                        color = if (alreadySeated) TextSecondary else EmeraldBright
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showInviteFriends = false }) {
                    Text("Close", color = GoldBright)
                }
            }
        )
    }

    if (showEditSettings) {
        CreateOrEditRoomDialog(
            profile = profile,
            isEditing = true,
            initialRoomName = currentRoom.roomName,
            initialVisibility = currentRoom.visibility,
            initialMaxPlayers = currentRoom.maxPlayers,
            initialEntryStake = currentRoom.entryStake,
            initialRuleVariant = currentRoom.ruleVariant,
            initialTurnDurationSec = currentRoom.turnDurationSec,
            minAllowedPlayers = currentRoom.memberUids.size.coerceAtLeast(2),
            onDismiss = { showEditSettings = false },
            onConfirm = { name, vis, _, maxP, stake, rule, timer ->
                showEditSettings = false
                onUpdateSettings(currentRoom.id, name, vis, maxP, stake, rule, timer)
            }
        )
    }

    if (showCloseConfirm) {
        AlertDialog(
            onDismissRequest = { showCloseConfirm = false },
            containerColor = BgDeepSapphire,
            title = { Text("Close Room ${currentRoom.roomCode}?", color = DangerRed) },
            text = { Text("Closing this room will disconnect all waiting players.", color = TextPrimary) },
            confirmButton = {
                TextButton(onClick = {
                    showCloseConfirm = false
                    scope.launch {
                        onCloseRoom(currentRoom.id)
                        onExitToHub()
                    }
                }) {
                    Text("Close Room", color = DangerRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloseConfirm = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    val kickPair = kickTarget
    if (kickPair != null) {
        AlertDialog(
            onDismissRequest = { kickTarget = null },
            containerColor = BgDeepSapphire,
            title = { Text("Remove ${kickPair.second}?", color = DangerRed) },
            text = { Text("They will be removed from the lobby and blocked from rejoining this room.", color = TextPrimary) },
            confirmButton = {
                TextButton(onClick = {
                    val uidToKick = kickPair.first
                    kickTarget = null
                    onKickPlayer(currentRoom.id, uidToKick)
                }) {
                    Text("Kick", color = DangerRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { kickTarget = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun LobbyInfoPill(text: String, accent: Color) {
    Box(
        modifier = Modifier
            .shadow(3.dp, RoundedCornerShape(50), ambientColor = Color.Black, spotColor = Color.Black)
            .clip(RoundedCornerShape(50))
            .background(
                Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.24f), accent.copy(alpha = 0.08f))
                )
            )
            .border(1.1.dp, accent.copy(alpha = 0.62f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
            color = accent
        )
    }
}
