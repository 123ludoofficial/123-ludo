package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GuestAccountPolicy
import com.example.data.RecentRoomRecord
import com.example.model.FriendEntry
import com.example.model.MatchConfig
import com.example.model.MatchInviteEntry
import com.example.model.MatchRoom
import com.example.model.RoomRuleVariant
import com.example.model.UserProfile
import com.example.ui.components.CoinGlyph
import com.example.ui.components.CurrencyPill
import com.example.ui.components.Dimensional3DButton
import com.example.ui.components.GlassCard
import com.example.ui.components.RoyalBackdrop
import com.example.ui.components.Ultra3DChip
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.example.ui.components.Ultra3DIconBezel
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldShadow
import com.example.ui.theme.SapphireBright
import com.example.ui.theme.SapphireDeep
import com.example.ui.theme.SapphireShadow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoomHubScreen(
    profile: UserProfile,
    publicRooms: List<MatchRoom>,
    allWaitingRooms: List<MatchRoom>,
    myActiveRooms: List<MatchRoom>,
    recentRooms: List<RecentRoomRecord>,
    friends: List<FriendEntry>,
    incomingInvites: List<MatchInviteEntry>,
    initialRoomCode: String?,
    onConsumeInitialRoomCode: () -> Unit,
    onBack: () -> Unit,
    onCreateRoom: suspend (
        roomName: String,
        visibility: String,
        password: String?,
        maxPlayers: Int,
        entryStake: Int,
        ruleVariant: String,
        turnDurationSec: Int
    ) -> Result<MatchRoom>,
    onQuickJoin: suspend () -> Result<MatchRoom>,
    onJoinByCode: suspend (codeOrLink: String, password: String?) -> Result<MatchRoom>,
    onJoinRoom: suspend (room: MatchRoom, password: String?) -> Result<MatchRoom>,
    onRespondInvite: suspend (invite: MatchInviteEntry, accept: Boolean) -> Result<MatchRoom?>,
    onOpenLobby: (roomId: String) -> Unit,
    onResumePlayingMatch: (MatchConfig) -> Unit,
    onOpenFriends: () -> Unit,
    onUpgradeAccount: () -> Unit
) {
    BackHandler { onBack() }

    val scope = rememberCoroutineScope()
    var selectedSection by remember { mutableIntStateOf(0) } // 0=Discover, 1=My Rooms, 2=Recent, 3=Friends
    var codeInput by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var passwordPromptTargetRoom by remember { mutableStateOf<MatchRoom?>(null) }
    var passwordPromptCode by remember { mutableStateOf<String?>(null) }

    fun navigateForRoom(room: MatchRoom) {
        if (room.status == "PLAYING") {
            onResumePlayingMatch(
                MatchConfig(
                    isOnline = true,
                    maxPlayers = room.maxPlayers,
                    entryStake = room.entryStake,
                    onlineRoomId = room.id,
                    roomCode = room.roomCode,
                    ruleVariant = room.ruleVariant,
                    turnDurationSec = room.turnDurationSec
                )
            )
        } else {
            onOpenLobby(room.id)
        }
    }

    fun attemptJoinByCode(code: String, password: String?) {
        busy = true
        errorMsg = null
        scope.launch {
            onJoinByCode(code, password)
                .onSuccess { joined ->
                    busy = false
                    passwordPromptCode = null
                    codeInput = ""
                    navigateForRoom(joined)
                }
                .onFailure { err ->
                    busy = false
                    val msg = err.localizedMessage ?: "Unable to join room."
                    if (msg.contains("Password required", ignoreCase = true) && password == null) {
                        passwordPromptCode = code
                    } else {
                        errorMsg = msg
                    }
                }
        }
    }

    LaunchedEffect(initialRoomCode) {
        if (!initialRoomCode.isNullOrBlank()) {
            codeInput = initialRoomCode
            onConsumeInitialRoomCode()
            attemptJoinByCode(initialRoomCode, null)
        }
    }

    val friendUids = remember(friends) { friends.map { it.friendUid }.toSet() }
    val friendsRooms = remember(allWaitingRooms, friendUids) {
        allWaitingRooms.filter { room ->
            room.hostUid in friendUids || room.memberUids.any { it in friendUids }
        }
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
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Ultra3DIconBezel(
                        glyph = Ultra3DGlyph.BACK,
                        contentDescription = "Back",
                        onClick = onBack,
                        testTag = "room_hub_back"
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Multiplayer Rooms",
                        style = MaterialTheme.typography.headlineMedium,
                        color = GoldBright
                    )
                }
                CurrencyPill(
                    amount = profile.coins,
                    isDiamond = false,
                    onAddClick = {},
                    testTag = "room_hub_coin_pill"
                )
            }

            Spacer(Modifier.height(10.dp))

            // Incoming Room Invites Banner
            if (incomingInvites.isNotEmpty()) {
                val invite = incomingInvites.first()
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 480.dp),
                    borderColor = GoldBright,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Room Invite from ${invite.fromName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = GoldBright
                        )
                        Text(
                            text = "Room ${invite.roomCode} • ${invite.maxPlayers}P • ${invite.entryStake} Coins",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Dimensional3DButton(
                                text = "Accept",
                                enabled = !busy,
                                onClick = {
                                    busy = true
                                    errorMsg = null
                                    scope.launch {
                                        onRespondInvite(invite, true)
                                            .onSuccess { joined ->
                                                busy = false
                                                if (joined != null) navigateForRoom(joined)
                                            }
                                            .onFailure { err ->
                                                busy = false
                                                val msg = err.localizedMessage ?: "Invite failed"
                                                if (msg.contains("Password required", ignoreCase = true)) {
                                                    passwordPromptCode = invite.roomCode
                                                } else {
                                                    errorMsg = msg
                                                }
                                            }
                                    }
                                },
                                height = 40.dp,
                                modifier = Modifier.weight(1f),
                                testTag = "room_hub_invite_accept"
                            )
                            Dimensional3DButton(
                                text = "Decline",
                                enabled = !busy,
                                onClick = {
                                    scope.launch { onRespondInvite(invite, false) }
                                },
                                height = 40.dp,
                                topColor = DangerRed,
                                bottomColor = Color(0xFF7F1D1D),
                                lipColor = Color(0xFF450A0A),
                                modifier = Modifier.weight(1f),
                                testTag = "room_hub_invite_decline"
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Primary Room Actions: Create Room & Quick Join
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Dimensional3DButton(
                    text = "CREATE ROOM",
                    enabled = !busy,
                    onClick = { showCreateDialog = true },
                    leadingContent = { Ultra3DIcon(Ultra3DGlyph.ADD, accentColor = TextPrimary, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1f),
                    testTag = "room_hub_create_button"
                )
                Dimensional3DButton(
                    text = "QUICK JOIN",
                    enabled = !busy,
                    onClick = {
                        busy = true
                        errorMsg = null
                        scope.launch {
                            onQuickJoin()
                                .onSuccess { joined ->
                                    busy = false
                                    navigateForRoom(joined)
                                }
                                .onFailure { err ->
                                    busy = false
                                    errorMsg = err.localizedMessage ?: "Quick Join unavailable"
                                }
                        }
                    },
                    topColor = GoldPrimary,
                    bottomColor = GoldDeep,
                    lipColor = GoldShadow,
                    textColor = BgAbyss,
                    leadingContent = { Ultra3DIcon(Ultra3DGlyph.BOLT, accentColor = BgAbyss, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1f),
                    testTag = "room_hub_quick_join_button"
                )
            }

            Spacer(Modifier.height(10.dp))

            // Join by Room ID or Deep Link
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it },
                        placeholder = { Text("Room ID or Invite Link (e.g. PK4821)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = GoldPrimary.copy(alpha = 0.4f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("room_hub_code_input")
                    )
                    Spacer(Modifier.width(8.dp))
                    Dimensional3DButton(
                        text = "Join",
                        enabled = !busy && codeInput.isNotBlank(),
                        onClick = { attemptJoinByCode(codeInput, null) },
                        topColor = SapphireBright,
                        bottomColor = SapphireDeep,
                        lipColor = SapphireShadow,
                        height = 48.dp,
                        modifier = Modifier.width(88.dp),
                        testTag = "room_hub_join_code_button"
                    )
                }
            }

            if (errorMsg != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = errorMsg!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = DangerRed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 480.dp)
                )
            }

            Spacer(Modifier.height(12.dp))

            // Segmented Room Lists Tabs
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "Discover (${publicRooms.size})" to Ultra3DGlyph.GLOBE,
                    "My Rooms (${myActiveRooms.size})" to Ultra3DGlyph.ROOM,
                    "Recent (${recentRooms.size})" to Ultra3DGlyph.EVENTS,
                    "Friends (${friendsRooms.size})" to Ultra3DGlyph.SOCIAL
                ).forEachIndexed { idx, (label, glyph) ->
                    val selected = selectedSection == idx
                    Ultra3DChip(
                        selected = selected,
                        onClick = { selectedSection = idx },
                        selectedTopColor = EmeraldBright,
                        selectedBottomColor = EmeraldPrimary,
                        selectedLipColor = Color(0xFF024833),
                        leadingIcon = {
                            Ultra3DIcon(
                                glyph = glyph,
                                accentColor = if (selected) BgAbyss else GoldBright,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) BgAbyss else TextPrimary
                            )
                        },
                        modifier = Modifier.testTag("room_hub_tab_$idx")
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Active Tab Content
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (selectedSection) {
                        0 -> {
                            Text("Public Rooms", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                            if (publicRooms.isEmpty()) {
                                Text(
                                    "No public rooms open right now. Tap Create Room or Quick Join above!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            } else {
                                publicRooms.forEach { room ->
                                    RoomSummaryRow(
                                        room = room,
                                        profile = profile,
                                        actionLabel = if (room.hasPassword) "Unlock" else "Join",
                                        onAction = {
                                            if (room.hasPassword && profile.userId !in room.memberUids) {
                                                passwordPromptTargetRoom = room
                                            } else {
                                                busy = true
                                                errorMsg = null
                                                scope.launch {
                                                    onJoinRoom(room, null)
                                                        .onSuccess { joined ->
                                                            busy = false
                                                            navigateForRoom(joined)
                                                        }
                                                        .onFailure {
                                                            busy = false
                                                            errorMsg = it.localizedMessage ?: "Could not join room"
                                                        }
                                                }
                                            }
                                        },
                                        onUpgrade = onUpgradeAccount
                                    )
                                }
                            }
                        }

                        1 -> {
                            Text("My Active Rooms", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                            if (myActiveRooms.isEmpty()) {
                                Text(
                                    "You are not currently seated in any active room.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            } else {
                                myActiveRooms.forEach { room ->
                                    RoomSummaryRow(
                                        room = room,
                                        profile = profile,
                                        actionLabel = if (room.status == "PLAYING") "Resume" else "Enter Lobby",
                                        onAction = { navigateForRoom(room) },
                                        onUpgrade = onUpgradeAccount
                                    )
                                }
                            }
                        }

                        2 -> {
                            Text("Recent Rooms", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                            if (recentRooms.isEmpty()) {
                                Text(
                                    "Rooms you host or join will appear here for fast rejoin.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            } else {
                                recentRooms.forEach { rec ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0x660B2239),
                                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.28f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${rec.roomName} (${rec.roomCode})",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${rec.maxPlayers}P • ${rec.entryStake} Coins • ${RoomRuleVariant.fromId(rec.ruleVariant).label}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary
                                                )
                                            }
                                            Dimensional3DButton(
                                                text = "Rejoin",
                                                enabled = !busy,
                                                onClick = { attemptJoinByCode(rec.roomCode, null) },
                                                height = 38.dp,
                                                topColor = SapphireBright,
                                                bottomColor = SapphireDeep,
                                                lipColor = SapphireShadow,
                                                modifier = Modifier.width(92.dp),
                                                testTag = "recent_rejoin_${rec.roomCode}"
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        3 -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Friends' Rooms", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                                Dimensional3DButton(
                                    text = "Friends List",
                                    onClick = onOpenFriends,
                                    height = 36.dp,
                                    topColor = SapphireBright,
                                    bottomColor = SapphireDeep,
                                    lipColor = SapphireShadow,
                                    modifier = Modifier.width(118.dp),
                                    testTag = "room_hub_open_friends"
                                )
                            }
                            if (friendsRooms.isEmpty()) {
                                Text(
                                    "None of your friends are hosting an open room right now.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            } else {
                                friendsRooms.forEach { room ->
                                    RoomSummaryRow(
                                        room = room,
                                        profile = profile,
                                        actionLabel = if (room.hasPassword) "Unlock" else "Join",
                                        onAction = {
                                            if (room.hasPassword) {
                                                passwordPromptTargetRoom = room
                                            } else {
                                                busy = true
                                                scope.launch {
                                                    onJoinRoom(room, null)
                                                        .onSuccess {
                                                            busy = false
                                                            navigateForRoom(it)
                                                        }
                                                        .onFailure {
                                                            busy = false
                                                            errorMsg = it.localizedMessage ?: "Failed to join friend's room"
                                                        }
                                                }
                                            }
                                        },
                                        onUpgrade = onUpgradeAccount
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateOrEditRoomDialog(
            profile = profile,
            isEditing = false,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, vis, pwd, maxP, stake, rule, timer ->
                showCreateDialog = false
                busy = true
                errorMsg = null
                scope.launch {
                    onCreateRoom(name, vis, pwd, maxP, stake, rule, timer)
                        .onSuccess { created ->
                            busy = false
                            onOpenLobby(created.id)
                        }
                        .onFailure { err ->
                            busy = false
                            errorMsg = err.localizedMessage ?: "Failed to create room"
                        }
                }
            }
        )
    }

    val targetRoomForPwd = passwordPromptTargetRoom
    if (targetRoomForPwd != null) {
        RoomPasswordPromptDialog(
            roomCode = targetRoomForPwd.roomCode,
            roomName = targetRoomForPwd.roomName,
            onDismiss = { passwordPromptTargetRoom = null },
            onSubmitPassword = { pwd ->
                passwordPromptTargetRoom = null
                busy = true
                errorMsg = null
                scope.launch {
                    onJoinRoom(targetRoomForPwd, pwd)
                        .onSuccess { joined ->
                            busy = false
                            navigateForRoom(joined)
                        }
                        .onFailure { err ->
                            busy = false
                            errorMsg = err.localizedMessage ?: "Incorrect password"
                        }
                }
            }
        )
    }

    val targetCodeForPwd = passwordPromptCode
    if (targetCodeForPwd != null) {
        RoomPasswordPromptDialog(
            roomCode = targetCodeForPwd,
            roomName = "Private Room",
            onDismiss = { passwordPromptCode = null },
            onSubmitPassword = { pwd ->
                attemptJoinByCode(targetCodeForPwd, pwd)
            }
        )
    }
}

@Composable
private fun RoomSummaryRow(
    room: MatchRoom,
    profile: UserProfile,
    actionLabel: String,
    onAction: () -> Unit,
    onUpgrade: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(14.dp), ambientColor = Color.Black, spotColor = Color.Black)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(Color(0xCC11304E), Color(0xCC081A2C))))
            .border(1.1.dp, GoldPrimary.copy(alpha = 0.38f), RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = room.roomName.ifBlank { "Room ${room.roomCode}" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (room.hasPassword) {
                        Ultra3DIcon(
                            glyph = Ultra3DGlyph.LOCK,
                            accentColor = GoldBright,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Text(
                    text = "ID ${room.roomCode} • Host: ${room.playerNames.firstOrNull() ?: "Host"} • ${RoomRuleVariant.fromId(room.ruleVariant).label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${room.memberUids.size}/${room.maxPlayers} Seated",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldBright
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoinGlyph(Modifier.size(13.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (room.entryStake == 0) "Free" else "${room.entryStake}",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldBright
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Dimensional3DButton(
                text = actionLabel,
                onClick = onAction,
                height = 40.dp,
                topColor = SapphireBright,
                bottomColor = SapphireDeep,
                lipColor = SapphireShadow,
                textColor = TextPrimary,
                modifier = Modifier.width(100.dp),
                testTag = "room_hub_join_${room.roomCode}"
            )
        }
    }
}
