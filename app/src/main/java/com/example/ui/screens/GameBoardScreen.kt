package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.LudoSoundEffects
import com.example.model.LudoGameState
import com.example.model.MatchPlayer
import com.example.model.PlayerColor
import com.example.model.RoomChatMessage
import com.example.model.RoomRuleVariant
import com.example.model.TurnPhase
import com.example.model.UserProfile
import com.example.ui.board.Dice3D
import com.example.ui.board.LudoBoardCanvas
import com.example.ui.components.CoinGlyph
import com.example.ui.components.Dimensional3DButton
import com.example.ui.components.GlassCard
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.RoomChatDialog
import com.example.ui.components.RoyalBackdrop
import com.example.ui.components.Trophy3DArt
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.example.ui.components.Ultra3DIconBezel
import com.example.ui.theme.BgAbyss
import androidx.compose.ui.draw.shadow
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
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
import com.example.viewmodel.LudoMatchViewModel

@Composable
fun GameBoardScreen(
    profile: UserProfile,
    matchViewModel: LudoMatchViewModel,
    onToggleSound: () -> Unit,
    onMatchFinishedRecord: (won: Boolean, stake: Int, payout: Int, captures: Int, modeLabel: String) -> Unit,
    onExitToHome: () -> Unit,
    onPlayAgain: () -> Unit,
    roomMessages: List<RoomChatMessage> = emptyList(),
    mutedChatUids: Set<String> = emptySet(),
    onSendRoomChat: (roomId: String, text: String, type: String) -> Unit = { _, _, _ -> },
    onToggleMuteChat: (targetUid: String) -> Unit = {},
    onReportRoomChat: (RoomChatMessage) -> Unit = {}
) {
    val context = LocalContext.current
    val gameState by matchViewModel.gameState.collectAsStateWithLifecycle()
    val recorded by matchViewModel.outcomeRecorded.collectAsStateWithLifecycle()
    var showExitConfirm by remember { mutableStateOf(false) }
    var showRulesDialog by remember { mutableStateOf(false) }
    var showQuickChat by remember { mutableStateOf(false) }

    BackHandler {
        if (gameState?.phase == TurnPhase.GAME_OVER) onExitToHome() else showExitConfirm = true
    }

    val state = gameState
    if (state == null) {
        RoyalBackdrop {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = GoldPrimary)
            }
        }
        return
    }

    val potAmount = state.config.entryStake *
        state.startingPlayerCount.coerceAtLeast(state.players.count { it.isActiveSeat })
    val myPlayer = state.players.firstOrNull { it.uid == profile.userId } ?: state.players.first()
    val winnerSeat = state.finishingOrder.firstOrNull()
    val didWin = winnerSeat == myPlayer.seatIndex

    LaunchedEffect(profile.soundEnabled, profile.autoMoveEnabled) {
        matchViewModel.syncPreferences(profile.soundEnabled, profile.autoMoveEnabled)
    }

    LaunchedEffect(state.phase, recorded) {
        if (state.phase == TurnPhase.GAME_OVER && !recorded) {
            matchViewModel.markOutcomeRecorded()
            val modeLabel = when {
                state.config.isOnline -> "Online Arena"
                state.config.vsComputer -> "Vs Smart Bots"
                else -> "Pass & Play"
            }
            onMatchFinishedRecord(didWin, state.config.entryStake, potAmount, myPlayer.capturesMade, modeLabel)
        }
    }

    RoyalBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top HUD Bar: [<] [≡]  —  [Match Pot]  —  [💬] [🔊]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ultra3DIconBezel(
                        glyph = Ultra3DGlyph.BACK,
                        contentDescription = "Leave Match",
                        onClick = { showExitConfirm = true },
                        size = 42.dp,
                        iconSize = 19.dp,
                        accentColor = TextPrimary,
                        testTag = "game_back_button"
                    )
                    Ultra3DIconBezel(
                        glyph = Ultra3DGlyph.HELP,
                        contentDescription = "Match Rules & Fair Play Info",
                        onClick = { showRulesDialog = true },
                        size = 42.dp,
                        iconSize = 19.dp,
                        accentColor = GoldBright,
                        testTag = "game_menu_button"
                    )
                }

                // Live Match Pot 3D Beveled Plaque (or Dev Test Badge)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xE0081B2E),
                    shadowElevation = 8.dp,
                    modifier = Modifier.border(
                        1.4.dp,
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.7f),
                                if (state.config.isTestMatch) Color(0xFF38BDF8) else GoldPrimary,
                                Color(0x33000000)
                            )
                        ),
                        RoundedCornerShape(50)
                    )
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (state.config.isTestMatch) "DEV TEST MATCH" else "Match Pot",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = if (state.config.isTestMatch) Color(0xFF38BDF8) else TextSecondary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CoinGlyph(Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (state.config.isTestMatch) "Sandbox (${state.config.roomCode.orEmpty()})" else "$potAmount Coins",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = if (state.config.isTestMatch) Color(0xFF38BDF8) else GoldBright
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ultra3DIconBezel(
                        glyph = Ultra3DGlyph.CHAT,
                        contentDescription = "Quick Chat",
                        onClick = { showQuickChat = !showQuickChat },
                        size = 42.dp,
                        iconSize = 19.dp,
                        accentColor = GoldBright,
                        testTag = "quick_chat_button"
                    )
                    Ultra3DIconBezel(
                        glyph = if (profile.soundEnabled) Ultra3DGlyph.SOUND_ON else Ultra3DGlyph.SOUND_OFF,
                        contentDescription = "Sound",
                        onClick = onToggleSound,
                        size = 42.dp,
                        iconSize = 19.dp,
                        accentColor = if (profile.soundEnabled) EmeraldBright else TextPrimary,
                        testTag = "game_sound_toggle"
                    )
                }
            }

            // Top Player HUDs: Green (Left) & Yellow (Right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PlayerHudTray(
                    player = state.players[PlayerColor.GREEN.seatIndex],
                    isActiveTurn = state.currentTurnIndex == PlayerColor.GREEN.seatIndex,
                    secondsLeft = state.turnSecondsRemaining,
                    reaction = state.activeReactionText?.takeIf { it.first == PlayerColor.GREEN.seatIndex }?.second,
                    modifier = Modifier.width(88.dp)
                )
                PlayerHudTray(
                    player = state.players[PlayerColor.YELLOW.seatIndex],
                    isActiveTurn = state.currentTurnIndex == PlayerColor.YELLOW.seatIndex,
                    secondsLeft = state.turnSecondsRemaining,
                    reaction = state.activeReactionText?.takeIf { it.first == PlayerColor.YELLOW.seatIndex }?.second,
                    modifier = Modifier.width(88.dp)
                )
            }

            // Center 15x15 Symmetrical 3D Ludo Board
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                LudoBoardCanvas(
                    state = state,
                    boardSkinId = profile.equippedBoardSkin,
                    isHumanTurn = matchViewModel.isLocalHumanTurn(),
                    onTokenTapped = { matchViewModel.selectToken(it) }
                )

                if (state.isWaitingOnlinePlayers) {
                    val joinedCount = state.players.count { it.isActiveSeat }
                    val isHost = state.onlineHostUid == profile.userId
                    val code = state.config.roomCode ?: ""
                    GlassCard(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .widthIn(max = 310.dp),
                        borderColor = GoldBright,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Room $code",
                                style = MaterialTheme.typography.headlineMedium,
                                color = GoldBright
                            )
                            Text(
                                text = "Joined Players: $joinedCount / ${state.config.maxPlayers}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(10.dp))
                            Dimensional3DButton(
                                text = "Share Invite Code",
                                onClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join my 123 LUDO PAKISTAN room! Code: $code"
                                        )
                                        type = "text/plain"
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Invite to 123 Ludo"))
                                },
                                leadingContent = { Ultra3DIcon(Ultra3DGlyph.SHARE, accentColor = TextPrimary, modifier = Modifier.size(18.dp)) },
                                topColor = SapphireBright,
                                bottomColor = SapphireDeep,
                                lipColor = SapphireShadow,
                                height = 42.dp,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "waiting_overlay_share_btn"
                            )
                            if (isHost && joinedCount >= 2) {
                                Spacer(Modifier.height(8.dp))
                                Dimensional3DButton(
                                    text = "Start Match Now",
                                    onClick = { matchViewModel.startOnlineHostGameNow() },
                                    leadingContent = { Ultra3DIcon(Ultra3DGlyph.BOLT, accentColor = GoldBright, modifier = Modifier.size(18.dp)) },
                                    height = 44.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "waiting_overlay_start_btn"
                                )
                            }
                        }
                    }
                }

                if (showQuickChat && (!state.config.isOnline || state.config.onlineRoomId == null)) {
                    QuickChatBar(
                        onPick = { msg ->
                            showQuickChat = false
                            matchViewModel.sendQuickReaction(msg)
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp)
                    )
                }
            }

            // Fixed-height Status Banner so board geometry never shifts or shakes
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = state.statusMessage,
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Bottom Player HUDs: Red (Left) — Dice Tray (Center) — Blue (Right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PlayerHudTray(
                    player = state.players[PlayerColor.RED.seatIndex],
                    isActiveTurn = state.currentTurnIndex == PlayerColor.RED.seatIndex,
                    secondsLeft = state.turnSecondsRemaining,
                    reaction = state.activeReactionText?.takeIf { it.first == PlayerColor.RED.seatIndex }?.second,
                    modifier = Modifier.width(86.dp)
                )

                Dice3D(
                    value = state.diceValue,
                    isRolling = state.phase == TurnPhase.ROLLING,
                    isInteractive = state.phase == TurnPhase.WAITING_ROLL && matchViewModel.isLocalHumanTurn(),
                    skinId = profile.equippedDiceSkin,
                    soundEnabled = profile.soundEnabled,
                    hapticsEnabled = profile.hapticsEnabled,
                    onRollClick = { matchViewModel.rollDice() },
                    size = 64.dp
                )

                PlayerHudTray(
                    player = state.players[PlayerColor.BLUE.seatIndex],
                    isActiveTurn = state.currentTurnIndex == PlayerColor.BLUE.seatIndex,
                    secondsLeft = state.turnSecondsRemaining,
                    reaction = state.activeReactionText?.takeIf { it.first == PlayerColor.BLUE.seatIndex }?.second,
                    modifier = Modifier.width(86.dp)
                )
            }
        }

        // Victory / Defeat & Full Game Results Overlay
        if (state.phase == TurnPhase.GAME_OVER) {
            GameResultsOverlay(
                state = state,
                didWin = didWin,
                potAmount = potAmount,
                soundEnabled = profile.soundEnabled,
                onPlayAgain = onPlayAgain,
                onHome = onExitToHome
            )
        }
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text(if (state.isWaitingOnlinePlayers) "Leave Waiting Room?" else "Leave Match?") },
            text = {
                Text(
                    if (state.isWaitingOnlinePlayers) {
                        "Cancel or leave this waiting room? You can host or rejoin anytime."
                    } else {
                        "Leaving an active Ludo match forfeits your entry stake."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showExitConfirm = false
                    matchViewModel.leaveOnlineMatchIfActive()
                    onExitToHome()
                }) {
                    Text("Leave", color = DangerRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("Stay")
                }
            }
        )
    }
    if (showQuickChat && state.config.isOnline && state.config.onlineRoomId != null) {
        val roomId = state.config.onlineRoomId
        RoomChatDialog(
            roomCode = state.config.roomCode ?: "ROOM",
            currentUserId = profile.userId,
            messages = roomMessages,
            mutedUids = mutedChatUids,
            onSendMessage = { text, type ->
                onSendRoomChat(roomId, text, type)
                if (type != "TEXT") matchViewModel.sendQuickReaction(text)
            },
            onToggleMute = onToggleMuteChat,
            onReportMessage = onReportRoomChat,
            onDismiss = { showQuickChat = false }
        )
    }

    if (showRulesDialog) {
        val variant = RoomRuleVariant.fromId(state.config.ruleVariant)
        AlertDialog(
            onDismissRequest = { showRulesDialog = false },
            containerColor = com.example.ui.theme.BgDeepSapphire,
            titleContentColor = GoldBright,
            textContentColor = TextPrimary,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "123 Ludo Guide (${variant.label})",
                        style = MaterialTheme.typography.titleLarge,
                        color = GoldBright,
                        modifier = Modifier.weight(1f)
                    )
                    com.example.ui.components.Ultra3DIconBezel(
                        glyph = com.example.ui.components.Ultra3DGlyph.CLOSE,
                        contentDescription = "Close Guide",
                        onClick = { showRulesDialog = false },
                        size = 36.dp,
                        iconSize = 16.dp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "• Mode: ${variant.summary}\n" +
                            "• Rolling a 6 or capturing an opponent earns a bonus roll.\n" +
                            "• Star cells & colored start cells are safe zones.\n" +
                            "• Move all 4 tokens around the board and into the center crown by exact roll.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "123 LUDO — PAKISTAN • Fair Play Certified\nCryptographic random dice & synchronized turns active.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showRulesDialog = false }) {
                    Text("Got It", color = GoldBright)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRulesDialog = false
                    showExitConfirm = true
                }) { Text("Leave Match", color = DangerRed) }
            }
        )
    }
}

@Composable
private fun PlayerHudTray(
    player: MatchPlayer,
    isActiveTurn: Boolean,
    secondsLeft: Int,
    reaction: String?,
    modifier: Modifier = Modifier
) {
    val seatColor = when (player.color) {
        PlayerColor.RED -> LudoRed
        PlayerColor.GREEN -> LudoGreen
        PlayerColor.YELLOW -> LudoYellow
        PlayerColor.BLUE -> LudoBlue
    }
    val borderColor = if (isActiveTurn) GoldBright else seatColor.copy(alpha = 0.55f)

    Box(modifier = modifier) {
        GlassCard(
            cornerRadius = 14.dp,
            borderColor = borderColor,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isActiveTurn && player.isActiveSeat) {
                        CircularProgressIndicator(
                            progress = { (secondsLeft / 15f).coerceIn(0f, 1f) },
                            modifier = Modifier.size(44.dp),
                            color = GoldBright,
                            trackColor = seatColor.copy(alpha = 0.25f),
                            strokeWidth = 3.dp
                        )
                    }
                    PlayerAvatarBadge(
                        avatarIndex = player.avatarIndex,
                        size = 38.dp
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (player.isActiveSeat) player.displayName else "Open",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = if (player.isActiveSeat) TextPrimary else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isActiveTurn && player.isActiveSeat) "${secondsLeft}s" else player.color.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = if (isActiveTurn) GoldBright else seatColor
                )
            }
        }

        if (reaction != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(10.dp))
                    .background(GoldBright)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(reaction, color = BgAbyss, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun QuickChatBar(
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val phrases = listOf("Salam!", "Good Roll!", "Watch Out!", "GG!", "Haha!")
    GlassCard(
        modifier = modifier,
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            phrases.forEach { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldBright,
                    modifier = Modifier
                        .shadow(4.dp, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF153452), Color(0xFF0A1D30))))
                        .border(1.dp, GoldPrimary.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .clickable { onPick(text) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun GameResultsOverlay(
    state: LudoGameState,
    didWin: Boolean,
    potAmount: Int,
    soundEnabled: Boolean,
    onPlayAgain: () -> Unit,
    onHome: () -> Unit
) {
    val rankedPlayers = state.players
        .filter { it.isActiveSeat }
        .sortedWith(
            compareByDescending<MatchPlayer> { state.finishingOrder.indexOf(it.seatIndex).let { idx -> if (idx >= 0) 100 - idx else -1 } }
                .thenByDescending { state.finishedCount(it.seatIndex) }
                .thenByDescending { state.tokensProgress[it.seatIndex].sum() }
        )

    val enterScale = remember { Animatable(0.86f) }
    val enterAlpha = remember { Animatable(0f) }
    var countersActive by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (didWin) {
            LudoSoundEffects.playVictoryFanfare(soundEnabled)
        }
        countersActive = true
        enterAlpha.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        enterScale.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 320f))
    }

    val targetCoinDelta = if (didWin) potAmount else state.config.entryStake
    val targetXpGain = if (didWin) 250 else 75
    val animatedCoins by animateIntAsState(
        targetValue = if (countersActive) targetCoinDelta else 0,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "results_coins"
    )
    val animatedXp by animateIntAsState(
        targetValue = if (countersActive) targetXpGain else 0,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "results_xp"
    )

    val confettiPhase: Float
    val badgeGlow: Float
    if (didWin) {
        val confettiAnim = rememberInfiniteTransition(label = "confetti")
        val animPhase by confettiAnim.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
            label = "phase"
        )
        val animBadge by confettiAnim.animateFloat(
            initialValue = 0.7f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "badge"
        )
        confettiPhase = animPhase
        badgeGlow = animBadge
    } else {
        confettiPhase = 0f
        badgeGlow = 1f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE0040D1A))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        if (didWin) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val colors = listOf(GoldBright, GoldPrimary, EmeraldBright, SapphireBright, LudoYellow)
                // Cinematic warm golden crown spotlight
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(GoldBright.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.32f),
                        radius = size.minDimension * 0.72f
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.32f),
                    radius = size.minDimension * 0.72f
                )
                for (i in 0 until 24) {
                    val baseX = ((i * 73) % 100) / 100f * size.width
                    val sway = kotlin.math.sin((confettiPhase * 6.283f + i).toDouble()).toFloat() * 18f
                    val x = baseX + sway
                    val y = (((i * 37) / 100f + confettiPhase) % 1f) * size.height
                    val pieceColor = colors[i % colors.size].copy(alpha = 0.72f)
                    if (i % 3 == 0) {
                        drawCircle(color = pieceColor, radius = 6f, center = Offset(x, y))
                    } else {
                        rotate(degrees = (confettiPhase * 360f + i * 40f), pivot = Offset(x, y)) {
                            drawRect(
                                color = pieceColor,
                                topLeft = Offset(x - 5f, y - 9f),
                                size = Size(10f, 18f)
                            )
                        }
                    }
                }
            }
        }

        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .graphicsLayer {
                    scaleX = enterScale.value
                    scaleY = enterScale.value
                    alpha = enterAlpha.value
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (didWin) "VICTORY!" else "DEFEAT",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (didWin) GoldBright else SapphireBright
                )

                Spacer(Modifier.height(4.dp))

                // Trophy flanked by two tilted floating reward cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    GlassCard(
                        modifier = Modifier
                            .width(106.dp)
                            .graphicsLayer { rotationZ = -6f },
                        cornerRadius = 14.dp,
                        borderColor = GoldBright,
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CoinGlyph(Modifier.size(26.dp), animate = didWin)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (didWin) "+$animatedCoins" else "-$animatedCoins",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (didWin) GoldBright else DangerRed
                            )
                            Text("Coins", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }

                    Trophy3DArt(
                        isVictory = didWin,
                        modifier = Modifier.size(116.dp)
                    )

                    GlassCard(
                        modifier = Modifier
                            .width(106.dp)
                            .graphicsLayer { rotationZ = 6f },
                        cornerRadius = 14.dp,
                        borderColor = EmeraldBright,
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Ultra3DIcon(Ultra3DGlyph.STAR, accentColor = EmeraldBright, animated = didWin, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "+$animatedXp",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldBright
                            )
                            Text("XP Points", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Royal Sapphire Rank Ribbon Banner with winner pulse
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            if (didWin) {
                                val s = 0.98f + (badgeGlow - 0.7f) * 0.14f
                                scaleX = s
                                scaleY = s
                            }
                        }
                        .shadow(8.dp, RoundedCornerShape(50))
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(SapphireDeep, SapphireBright, SapphireDeep)))
                        .border(1.4.dp, GoldBright.copy(alpha = badgeGlow), RoundedCornerShape(50))
                        .padding(horizontal = 24.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (didWin) "1st Place Champion" else "Final Match Standings",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Ranked Game Results Breakdown
                Text(
                    text = "Match Results",
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldBright,
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(Modifier.height(6.dp))

                rankedPlayers.forEachIndexed { rankIdx, player ->
                    val finished = state.finishedCount(player.seatIndex)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (rankIdx == 0) Color(0x4410B981) else Color(0x440B1F36))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "#${rankIdx + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (rankIdx == 0) GoldBright else TextSecondary,
                                modifier = Modifier.width(28.dp)
                            )
                            PlayerAvatarBadge(player.avatarIndex, size = 32.dp)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = player.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "$finished/4 Home • ${player.capturesMade} Captures",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Text(
                            text = if (rankIdx == 0) "+$potAmount" else "-${state.config.entryStake}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (rankIdx == 0) GoldBright else DangerRed
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Dimensional3DButton(
                        text = "Home",
                        onClick = onHome,
                        topColor = SapphireBright,
                        bottomColor = SapphireDeep,
                        lipColor = SapphireShadow,
                        leadingContent = { Ultra3DIcon(Ultra3DGlyph.HOME, accentColor = TextPrimary, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.weight(1f),
                        testTag = "results_home_button"
                    )
                    Dimensional3DButton(
                        text = "Play Again",
                        onClick = onPlayAgain,
                        topColor = EmeraldBright,
                        bottomColor = EmeraldDeep,
                        leadingContent = { Ultra3DIcon(Ultra3DGlyph.BOLT, accentColor = GoldBright, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.weight(1f),
                        testTag = "results_play_again_button"
                    )
                }
            }
        }
    }
}
