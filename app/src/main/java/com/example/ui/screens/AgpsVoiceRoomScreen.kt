package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.VoiceConnectionState
import com.example.data.AgpsPolicy
import com.example.model.RewardConfigEntry
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import com.example.model.VoiceRoomMessage
import com.example.ui.components.CoinGlyph
import com.example.ui.components.DiamondGlyph
import com.example.ui.components.Dimensional3DButton
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.Ultra3DCompactButton
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.example.ui.components.Ultra3DIconBezel
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.DangerDeep
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DiamondBright
import com.example.ui.theme.DiamondCyan
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldShadow
import com.example.ui.theme.SapphireBright
import com.example.ui.theme.SapphireDeep
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AgpsViewModel

@Composable
fun AgpsVoiceRoomScreen(
    roomId: String,
    profile: UserProfile,
    rewardConfig: RewardConfigEntry,
    agpsViewModel: AgpsViewModel,
    onExitRoom: () -> Unit,
    onOpenBotsGame: () -> Unit,
    onOpenOnlineGame: () -> Unit,
    onOpenLudoRooms: () -> Unit,
    onSubmitReport: (category: String, targetCode: String, desc: String) -> Unit
) {
    val context = LocalContext.current
    val room by agpsViewModel.activeRoom.collectAsStateWithLifecycle()
    val messages by agpsViewModel.messages.collectAsStateWithLifecycle()
    val gifts by agpsViewModel.gifts.collectAsStateWithLifecycle()
    val engineState by agpsViewModel.voiceEngineState.collectAsStateWithLifecycle()
    val giftOverlay by agpsViewModel.activeGiftOverlay.collectAsStateWithLifecycle()

    val canGuestSpeak = !profile.isGuestAccount || rewardConfig.agpsGuestSpeakAllowed

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        agpsViewModel.refreshMicPermission()
        if (granted) {
            val active = room ?: return@rememberLauncherForActivityResult
            val idx = active.seatUids.indexOf(profile.userId)
            if (idx >= 0 && active.seatMutedSelf.getOrElse(idx) { false }) {
                agpsViewModel.toggleSelfMic(roomId, profile)
            }
        }
    }

    LaunchedEffect(roomId, canGuestSpeak) {
        agpsViewModel.attachRoomSession(roomId, canJoinSpeak = canGuestSpeak)
    }

    DisposableEffect(roomId) {
        onDispose {
            agpsViewModel.detachAudioOnlyIfExitingRoom()
        }
    }

    BackHandler {
        agpsViewModel.leaveRoomAndAudio(roomId) {
            onExitRoom()
        }
    }

    var messageDraft by remember { mutableStateOf("") }
    var showEmojiBar by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showOwnerControls by remember { mutableStateOf(false) }
    var showGiftsModal by remember { mutableStateOf(false) }
    var initialGiftRecipientUid by remember { mutableStateOf<String?>(null) }
    var showGamesSheet by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var selectedSeatAction by remember { mutableStateOf<AgpsPolicy.SeatUiInfo?>(null) }

    val chatListState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            chatListState.animateScrollToItem(messages.lastIndex)
        }
    }

    fun shareVoiceRoom(r: VoiceRoom) {
        val shareText = "Join my 123 LUDO AGPS Voice Room \"${r.roomName}\"!\n" +
            "Room Code: ${r.roomCode}\nLink: ${AgpsPolicy.buildVoiceShareLink(r.roomCode)}"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "Invite to Voice Room"))
    }

    fun copyRoomCode(code: String) {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cb?.setPrimaryClip(ClipData.newPlainText("123 Ludo Voice Room Code", code))
    }

    val currentRoom = room
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0A1238),
                        Color(0xFF1A1B54),
                        Color(0xFF14123D),
                        Color(0xFF080D29)
                    )
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        if (currentRoom == null || currentRoom.status == "CLOSED" || profile.userId in currentRoom.kickedUids) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 480.dp)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Ultra3DIcon(
                    glyph = Ultra3DGlyph.AGPS_MIC,
                    accentColor = DiamondBright,
                    secondaryColor = GoldBright,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = when {
                        currentRoom != null && profile.userId in currentRoom.kickedUids -> "Removed from Voice Room"
                        currentRoom?.status == "CLOSED" -> currentRoom.closeReason.ifBlank { "Voice Room Ended" }
                        else -> "Connecting to Voice Lounge..."
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = GoldBright,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Dimensional3DButton(
                    text = "Back to AGPS Lobby",
                    onClick = {
                        agpsViewModel.detachAudioOnlyIfExitingRoom()
                        onExitRoom()
                    },
                    modifier = Modifier.width(220.dp)
                )
            }
            return@Box
        }

        val isRoomOwner = currentRoom.ownerUid == profile.userId
        val seats = remember(currentRoom) { AgpsPolicy.parseSeats(currentRoom) }
        val mySeatIndex = remember(seats, profile.userId) {
            seats.indexOfFirst { it.uid == profile.userId }
        }
        val mySeat = seats.getOrNull(mySeatIndex)
        val isMyMicActive = mySeat != null && !mySeat.isMuted && engineState.micEnabled

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 480.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.ime)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 1. Top User Profile + Currencies + Room Controls (Share / More / Exit)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    PlayerAvatarBadge(
                        avatarIndex = profile.avatarIndex,
                        frameId = profile.frameId,
                        level = profile.level,
                        size = 40.dp
                    )
                    Spacer(Modifier.width(7.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.displayName,
                            color = TextPrimary,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CoinGlyph(Modifier.size(12.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("${profile.coins}", color = GoldBright, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                DiamondGlyph(Modifier.size(12.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("${profile.diamonds}", color = DiamondBright, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ultra3DIconBezel(
                        glyph = Ultra3DGlyph.SHARE,
                        contentDescription = "Share Room",
                        onClick = { shareVoiceRoom(currentRoom) },
                        size = 36.dp,
                        iconSize = 17.dp,
                        topColor = Color(0xFF1F306E),
                        bottomColor = Color(0xFF101945),
                        accentColor = DiamondBright,
                        testTag = "agps_room_share_btn"
                    )
                    Box {
                        Ultra3DIconBezel(
                            glyph = Ultra3DGlyph.SETTINGS,
                            contentDescription = "Room Options",
                            onClick = { showMoreMenu = true },
                            size = 36.dp,
                            iconSize = 17.dp,
                            topColor = Color(0xFF28246A),
                            bottomColor = Color(0xFF131340),
                            accentColor = GoldBright,
                            testTag = "agps_room_menu_btn"
                        )
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            modifier = Modifier.background(Color(0xFF131A44))
                        ) {
                            if (isRoomOwner) {
                                DropdownMenuItem(
                                    text = { Text("Room Owner Controls", color = GoldBright) },
                                    onClick = {
                                        showMoreMenu = false
                                        showOwnerControls = true
                                    }
                                )
                            }
                            if (mySeatIndex >= 0) {
                                DropdownMenuItem(
                                    text = { Text("Step Down from Mic #${mySeatIndex + 1}", color = DiamondBright) },
                                    onClick = {
                                        showMoreMenu = false
                                        agpsViewModel.leaveSeat(roomId)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Gift Catalog & History", color = TextPrimary) },
                                onClick = {
                                    showMoreMenu = false
                                    initialGiftRecipientUid = null
                                    showGiftsModal = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Copy Room Code (${currentRoom.roomCode})", color = TextPrimary) },
                                onClick = {
                                    showMoreMenu = false
                                    copyRoomCode(currentRoom.roomCode)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Report Room", color = DangerRed) },
                                onClick = {
                                    showMoreMenu = false
                                    showReportDialog = true
                                }
                            )
                        }
                    }
                    Ultra3DIconBezel(
                        glyph = Ultra3DGlyph.EXIT,
                        contentDescription = "Leave Voice Room",
                        onClick = {
                            agpsViewModel.leaveRoomAndAudio(roomId) { onExitRoom() }
                        },
                        size = 36.dp,
                        iconSize = 17.dp,
                        topColor = Color(0xFF7F1D1D),
                        bottomColor = Color(0xFF450A0A),
                        borderColor = DangerRed.copy(alpha = 0.7f),
                        accentColor = Color.White,
                        testTag = "agps_room_exit_btn"
                    )
                }
            }

            // 2. Room Header Bar: Host Info + Code + Audio Telemetry + Listeners Count
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xCC212A6E), Color(0xCC31206B), Color(0xCC1B2259))
                        )
                    )
                    .border(1.dp, DiamondBright.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = currentRoom.roomName,
                                color = GoldBright,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (currentRoom.hasPassword) Text("🔒", fontSize = 11.sp)
                        }
                        Text(
                            text = "Host: ${currentRoom.ownerName} • ID ${currentRoom.roomCode} • ${currentRoom.memberUids.size} Online",
                            color = TextSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Audio State Pill (tappable if mic permission missing)
                    val audioBadgeColor = when {
                        !engineState.hasMicPermission -> GoldBright
                        engineState.interruptedByCall -> DangerRed
                        engineState.connectionState == VoiceConnectionState.CONNECTED -> EmeraldBright
                        engineState.connectionState == VoiceConnectionState.RECONNECTING -> GoldBright
                        engineState.connectionState == VoiceConnectionState.NO_AGORA_APP_ID -> DiamondBright
                        else -> TextSecondary
                    }
                    val audioBadgeText = when {
                        !engineState.hasMicPermission -> "Tap Mic Perm"
                        engineState.interruptedByCall -> "Call Paused"
                        engineState.connectionState == VoiceConnectionState.CONNECTED -> "LIVE VOICE"
                        engineState.connectionState == VoiceConnectionState.RECONNECTING -> "Reconnecting"
                        engineState.connectionState == VoiceConnectionState.NO_AGORA_APP_ID -> "Local Mic Ready"
                        else -> "Connecting"
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(audioBadgeColor.copy(alpha = 0.16f))
                            .border(1.dp, audioBadgeColor.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                            .clickable(enabled = !engineState.hasMicPermission) {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = audioBadgeText,
                            color = audioBadgeColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 3. Pinned Announcement (supports Urdu & English seamlessly)
            if (currentRoom.announcement.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x88172554))
                        .border(0.8.dp, GoldPrimary.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "📢 ${currentRoom.announcement}",
                        color = Color(0xFFFFECB3),
                        style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Content),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 4. Central Cosmic Mic Seats Grid (4 columns x 2 rows for 8 seats)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x991C2266), Color(0xAA251A62), Color(0x99121742))
                        )
                    )
                    .border(1.1.dp, DiamondBright.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                val columns = if (seats.size <= 6) 3 else 4
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    seats.chunked(columns).forEach { rowSeats ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Top
                        ) {
                            rowSeats.forEach { seat ->
                                val volume = if (seat.isOccupied) {
                                    val agoraVol = engineState.speakingVolumesByAgoraUid[agpsViewModel.agoraUidFor(seat.uid)] ?: 0
                                    if (seat.uid == profile.userId) maxOf(agoraVol, engineState.localMicRms) else agoraVol
                                } else 0
                                VoiceMicSeatOrb(
                                    seat = seat,
                                    isHostSeat = seat.uid.isNotBlank() && seat.uid == currentRoom.ownerUid,
                                    isSpeaking = seat.isOccupied && !seat.isMuted && volume >= 12,
                                    isCurrentUser = seat.uid == profile.userId,
                                    onClick = {
                                        if (!seat.isOccupied && !seat.isLocked && !isRoomOwner) {
                                            if (canGuestSpeak) {
                                                agpsViewModel.takeSeat(roomId, seat.index, profile)
                                                if (!engineState.hasMicPermission) {
                                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            }
                                        } else {
                                            selectedSeatAction = seat
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowSeats.size < columns) {
                                repeat(columns - rowSeats.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // 5. Real-Time Welcome + Urdu/English Chat + Gifts Feed
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x660B1136))
                    .border(1.dp, SapphirePrimary.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                LazyColumn(
                    state = chatListState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (messages.none { it.messageType == "WELCOME" }) {
                        item {
                            VoiceChatMessageCard(
                                message = VoiceRoomMessage(
                                    id = "welcome_static",
                                    senderName = currentRoom.ownerName,
                                    text = currentRoom.welcomeMessage,
                                    messageType = "WELCOME"
                                )
                            )
                        }
                    }
                    items(messages, key = { it.id.ifBlank { "${it.senderUid}_${it.text.hashCode()}" } }) { msg ->
                        VoiceChatMessageCard(message = msg)
                    }
                }

                // Animated 3D Gift Burst Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = giftOverlay != null,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    giftOverlay?.let { g ->
                        val emoji = AgpsPolicy.GIFT_CATALOG.firstOrNull { it.id == g.giftId }?.emoji ?: "🎁"
                        Box(
                            modifier = Modifier
                                .shadow(12.dp, RoundedCornerShape(18.dp))
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xEE4C1D95), Color(0xEE1D4ED8), Color(0xEE7C2D12))
                                    )
                                )
                                .border(1.5.dp, GoldBright, RoundedCornerShape(18.dp))
                                .clickable { agpsViewModel.dismissGiftCelebration() }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(emoji, fontSize = 30.sp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "${g.senderName} sent ${g.giftName}!",
                                        color = GoldBright,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                                    )
                                    Text(
                                        text = "To ${g.recipientName} (+${g.receiverReward} ${g.currency.lowercase()})",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Optional Quick Emoji & Urdu/English Greetings Drawer
            AnimatedVisibility(visible = showEmojiBar) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xEE131C4A))
                        .border(1.dp, DiamondBright.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AgpsPolicy.QUICK_EMOJIS.forEach { emoji ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF1F2D6B))
                                    .clickable {
                                        agpsViewModel.sendTextOrEmoji(roomId, profile, emoji, isEmoji = true)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(emoji, fontSize = 18.sp)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AgpsPolicy.QUICK_GREETINGS.forEach { greet ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF282369))
                                    .clickable {
                                        agpsViewModel.sendTextOrEmoji(roomId, profile, greet, isEmoji = false)
                                        showEmojiBar = false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = greet,
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Content)
                                )
                            }
                        }
                    }
                }
            }

            // 6. Yalla-Ludo Inspired Bottom Voice Control Dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Speaker Toggle
                Ultra3DIconBezel(
                    glyph = if (engineState.speakerEnabled) Ultra3DGlyph.SPEAKER_ON else Ultra3DGlyph.SPEAKER_OFF,
                    contentDescription = if (engineState.speakerEnabled) "Mute Speaker" else "Enable Speaker",
                    onClick = { agpsViewModel.toggleSpeaker() },
                    size = 40.dp,
                    iconSize = 19.dp,
                    topColor = if (engineState.speakerEnabled) Color(0xFF1D4ED8) else Color(0xFF334155),
                    bottomColor = Color(0xFF0B1438),
                    accentColor = if (engineState.speakerEnabled) DiamondBright else TextSecondary,
                    testTag = "agps_speaker_toggle_btn"
                )

                // Microphone Toggle
                Ultra3DIconBezel(
                    glyph = if (isMyMicActive) Ultra3DGlyph.MIC_ON else Ultra3DGlyph.MIC_OFF,
                    contentDescription = if (isMyMicActive) "Mute Mic" else "Speak on Mic",
                    onClick = {
                        if (!canGuestSpeak) return@Ultra3DIconBezel
                        if (!engineState.hasMicPermission) {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            agpsViewModel.toggleSelfMic(roomId, profile)
                        }
                    },
                    size = 40.dp,
                    iconSize = 19.dp,
                    topColor = if (isMyMicActive) Color(0xFF0EA5E9) else Color(0xFF471A2F),
                    bottomColor = Color(0xFF121238),
                    borderColor = if (isMyMicActive) DiamondBright else DangerRed.copy(alpha = 0.7f),
                    accentColor = Color.White,
                    testTag = "agps_mic_toggle_btn"
                )

                // Emoji Toggle
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(Color(0xFF28317A), Color(0xFF131946))))
                        .border(1.dp, GoldPrimary.copy(alpha = 0.6f), CircleShape)
                        .clickable { showEmojiBar = !showEmojiBar }
                        .testTag("agps_emoji_toggle_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text("😊", fontSize = 18.sp)
                }

                // "Say Something" Input Pill + Send
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xAA0C1338))
                        .border(1.dp, SapphireBright.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (messageDraft.isEmpty()) {
                            Text("Say Something...", color = TextSecondary.copy(alpha = 0.7f), fontSize = 12.sp)
                        }
                        BasicTextField(
                            value = messageDraft,
                            onValueChange = { messageDraft = it.take(AgpsPolicy.MAX_MESSAGE_LENGTH) },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = TextPrimary,
                                fontSize = 12.sp,
                                textDirection = TextDirection.Content
                            ),
                            cursorBrush = SolidColor(DiamondBright),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("agps_chat_input")
                        )
                    }
                    if (messageDraft.isNotBlank()) {
                        Ultra3DIconBezel(
                            glyph = Ultra3DGlyph.SEND,
                            contentDescription = "Send Message",
                            onClick = {
                                agpsViewModel.sendTextOrEmoji(roomId, profile, messageDraft, isEmoji = false)
                                messageDraft = ""
                            },
                            size = 34.dp,
                            iconSize = 16.dp,
                            topColor = DiamondBright,
                            bottomColor = SapphireDeep,
                            accentColor = BgAbyss,
                            testTag = "agps_chat_send_btn"
                        )
                    }
                }

                // Games Button
                Ultra3DIconBezel(
                    glyph = Ultra3DGlyph.GAMEPAD,
                    contentDescription = "Launch Ludo Game",
                    onClick = { showGamesSheet = true },
                    size = 40.dp,
                    iconSize = 20.dp,
                    topColor = Color(0xFF10B981),
                    bottomColor = Color(0xFF047857),
                    accentColor = GoldBright,
                    testTag = "agps_games_btn"
                )

                // Gift Button
                Ultra3DIconBezel(
                    glyph = Ultra3DGlyph.GIFT,
                    contentDescription = "Send Gift",
                    onClick = {
                        initialGiftRecipientUid = currentRoom.ownerUid.takeIf { it != profile.userId }
                        showGiftsModal = true
                    },
                    size = 42.dp,
                    iconSize = 22.dp,
                    topColor = Color(0xFFEC4899),
                    bottomColor = Color(0xFF9D174D),
                    borderColor = GoldBright,
                    accentColor = GoldBright,
                    testTag = "agps_gift_btn"
                )
            }
        }

    // Contextual Mic Seat Action Dialog
    selectedSeatAction?.let { seat ->
        AlertDialog(
            onDismissRequest = { selectedSeatAction = null },
            containerColor = Color(0xFF10193B),
            title = {
                Text(
                    text = if (seat.isOccupied) "Mic #${seat.index + 1} • ${seat.name}" else "Mic Seat #${seat.index + 1}",
                    color = GoldBright
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (seat.isOccupied) {
                        Text(
                            text = "Player ID: ${seat.playerCode} • LV ${seat.level}",
                            color = DiamondBright,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (!seat.isOccupied && !seat.isLocked) {
                        Dimensional3DButton(
                            text = "Take Mic Seat #${seat.index + 1}",
                            enabled = canGuestSpeak,
                            onClick = {
                                selectedSeatAction = null
                                agpsViewModel.takeSeat(roomId, seat.index, profile)
                                if (!engineState.hasMicPermission) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            height = 44.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (seat.uid == profile.userId) {
                        Ultra3DCompactButton(
                            text = if (seat.isMutedSelf) "Unmute My Mic" else "Mute My Mic",
                            onClick = {
                                selectedSeatAction = null
                                agpsViewModel.toggleSelfMic(roomId, profile)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Ultra3DCompactButton(
                            text = "Step Down (Leave Seat)",
                            onClick = {
                                selectedSeatAction = null
                                agpsViewModel.leaveSeat(roomId)
                            },
                            topColor = SapphireBright,
                            bottomColor = SapphireDeep,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (seat.isOccupied && rewardConfig.agpsGiftsEnabled) {
                        Ultra3DCompactButton(
                            text = "Send Gift to ${seat.name}",
                            onClick = {
                                initialGiftRecipientUid = seat.uid
                                selectedSeatAction = null
                                showGiftsModal = true
                            },
                            topColor = GoldBright,
                            bottomColor = GoldDeep,
                            lipColor = GoldShadow,
                            textColor = BgAbyss,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (isRoomOwner) {
                        Ultra3DCompactButton(
                            text = if (seat.isLocked) "Unlock Mic #${seat.index + 1}" else "Lock Mic #${seat.index + 1}",
                            onClick = {
                                selectedSeatAction = null
                                agpsViewModel.ownerToggleSeatLock(roomId, seat.index, !seat.isLocked)
                            },
                            outlined = true,
                            textColor = GoldBright,
                            borderColor = GoldPrimary,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (seat.isOccupied && seat.uid != profile.userId) {
                            Ultra3DCompactButton(
                                text = if (seat.isMutedByOwner) "Allow Speaker Audio" else "Owner Mute Speaker",
                                onClick = {
                                    selectedSeatAction = null
                                    agpsViewModel.ownerToggleSeatMute(roomId, seat.index, !seat.isMutedByOwner)
                                },
                                outlined = true,
                                textColor = DiamondBright,
                                borderColor = DiamondCyan,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Ultra3DCompactButton(
                                text = "Transfer Host Ownership",
                                onClick = {
                                    selectedSeatAction = null
                                    agpsViewModel.ownerTransferOwnership(roomId, seat.uid, seat.name)
                                },
                                outlined = true,
                                textColor = EmeraldBright,
                                borderColor = EmeraldBright,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Ultra3DCompactButton(
                                text = "Kick ${seat.name}",
                                onClick = {
                                    selectedSeatAction = null
                                    agpsViewModel.ownerKickMember(roomId, seat.uid, seat.name)
                                },
                                topColor = DangerRed,
                                bottomColor = DangerDeep,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedSeatAction = null }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }

    if (showOwnerControls && isRoomOwner) {
        RoomOwnerControlsDialog(
            room = currentRoom,
            onDismiss = { showOwnerControls = false },
            onUpdateDetails = { name, ann, wel, cat, vis, pwd, clearPwd ->
                agpsViewModel.ownerUpdateRoomDetails(roomId, name, ann, wel, cat, vis, pwd, clearPwd)
                showOwnerControls = false
            },
            onToggleSeatLock = { seatIdx, locked -> agpsViewModel.ownerToggleSeatLock(roomId, seatIdx, locked) },
            onToggleSeatMute = { seatIdx, muted -> agpsViewModel.ownerToggleSeatMute(roomId, seatIdx, muted) },
            onKickMember = { uid, name -> agpsViewModel.ownerKickMember(roomId, uid, name) },
            onTransferOwner = { uid, name -> agpsViewModel.ownerTransferOwnership(roomId, uid, name) },
            onCloseRoom = {
                showOwnerControls = false
                agpsViewModel.ownerCloseRoom(roomId) { onExitRoom() }
            }
        )
    }

    if (showGiftsModal) {
        AgpsGiftCatalogDialog(
            room = currentRoom,
            profile = profile,
            giftsHistory = gifts,
            initialRecipientUid = initialGiftRecipientUid,
            giftsEnabled = rewardConfig.agpsGiftsEnabled,
            onDismiss = { showGiftsModal = false },
            onSendGift = { recUid, recName, gift ->
                agpsViewModel.sendGift(roomId, profile, recUid, recName, gift)
            }
        )
    }

    if (showGamesSheet) {
        AgpsGamesQuickLauncherDialog(
            onDismiss = { showGamesSheet = false },
            onPlayBots = onOpenBotsGame,
            onPlayOnline = onOpenOnlineGame,
            onOpenLudoRooms = onOpenLudoRooms
        )
    }

    if (showReportDialog) {
        VoiceRoomReportDialog(
            room = currentRoom,
            onDismiss = { showReportDialog = false },
            onSubmitReport = { desc ->
                onSubmitReport("VOICE_ROOM", currentRoom.ownerPlayerCode, desc)
            }
        )
    }
    }
}

@Composable
private fun VoiceMicSeatOrb(
    seat: AgpsPolicy.SeatUiInfo,
    isHostSeat: Boolean,
    isSpeaking: Boolean,
    isCurrentUser: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "mic_pulse_${seat.index}")
    val ringScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "ring_scale"
    )

    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("agps_seat_${seat.index + 1}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(62.dp)) {
            if (isSpeaking) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .graphicsLayer {
                            scaleX = ringScale
                            scaleY = ringScale
                        }
                        .border(2.2.dp, DiamondBright, CircleShape)
                        .background(DiamondBright.copy(alpha = 0.16f), CircleShape)
                )
            }
            if (seat.isOccupied) {
                PlayerAvatarBadge(
                    avatarIndex = seat.avatarIndex,
                    frameId = if (isHostSeat) "royal_gold" else "sapphire_vip",
                    size = 50.dp
                )
                if (isHostSeat) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(CircleShape)
                            .background(GoldBright)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text("👑", fontSize = 9.sp)
                    }
                }
                if (seat.isMuted) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (seat.isMutedByOwner) DangerRed else GoldDeep)
                            .border(1.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Ultra3DIcon(
                            glyph = Ultra3DGlyph.MIC_OFF,
                            accentColor = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0xFF28327A), Color(0xFF141B4D))
                            )
                        )
                        .border(
                            1.2.dp,
                            if (seat.isLocked) DangerRed.copy(alpha = 0.7f) else SapphireBright.copy(alpha = 0.45f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Ultra3DIcon(
                        glyph = if (seat.isLocked) Ultra3DGlyph.LOCK else Ultra3DGlyph.MIC_ON,
                        accentColor = if (seat.isLocked) DangerRed else DiamondBright.copy(alpha = 0.85f),
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
        Text(
            text = when {
                seat.isOccupied -> if (isCurrentUser) "${seat.name.take(8)} (You)" else seat.name.take(10)
                seat.isLocked -> "Locked #${seat.index + 1}"
                else -> "Seat #${seat.index + 1}"
            },
            color = when {
                isHostSeat -> GoldBright
                seat.isOccupied -> TextPrimary
                else -> TextSecondary
            },
            fontSize = 10.sp,
            fontWeight = if (seat.isOccupied) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun VoiceChatMessageCard(message: VoiceRoomMessage) {
    val bgColor = when (message.messageType) {
        "GIFT" -> Color(0x6692400E)
        "WELCOME" -> Color(0x661E3A8A)
        "SYSTEM" -> Color(0x44334155)
        else -> Color(0x55172554)
    }
    val borderColor = when (message.messageType) {
        "GIFT" -> GoldBright.copy(alpha = 0.65f)
        "WELCOME" -> DiamondBright.copy(alpha = 0.55f)
        "SYSTEM" -> Color.Transparent
        else -> SapphireBright.copy(alpha = 0.28f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(0.8.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        when (message.messageType) {
            "SYSTEM" -> {
                Text(
                    text = message.text,
                    color = DiamondBright,
                    style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Content)
                )
            }
            "WELCOME" -> {
                Text(
                    text = "✨ ${message.text}",
                    color = GoldBright,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        textDirection = TextDirection.Content
                    )
                )
            }
            "GIFT" -> {
                Text(
                    text = "${message.senderName}: ${message.text}",
                    color = GoldBright,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Bold,
                        textDirection = TextDirection.Content
                    )
                )
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${message.senderName}: ",
                        color = DiamondBright,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = message.text,
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content)
                    )
                }
            }
        }
    }
}
