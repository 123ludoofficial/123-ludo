package com.example.ui.screens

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BoardSkin
import com.example.model.DiceSkin
import com.example.model.MatchHistoryEntry
import com.example.model.UserProfile
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.ui.components.Dimensional3DButton
import com.example.ui.components.GlassCard
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.Ultra3DChip
import com.example.ui.components.Ultra3DCompactButton
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.example.ui.components.Ultra3DIconBezel
import com.example.ui.components.Ultra3DSwitch
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.BgDeepSapphire
import com.example.ui.theme.DangerDeep
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldShadow
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldShadow
import com.example.ui.theme.SapphireBright
import com.example.ui.theme.SapphireDeep
import com.example.ui.theme.SapphireShadow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ProfileScreen(
    profile: UserProfile,
    matchHistory: List<MatchHistoryEntry> = emptyList(),
    isVerifiedOwner: Boolean = false,
    onSaveProfile: (displayName: String, avatarIndex: Int, frameId: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCoinWallet: () -> Unit,
    onOpenDiamondWallet: () -> Unit,
    onUpgradeAccount: () -> Unit,
    onOpenOwnerPanel: () -> Unit = {},
    onSignOut: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var editing by remember { mutableStateOf(false) }
    var showGuestSignOutWarning by remember { mutableStateOf(false) }
    var copiedId by remember { mutableStateOf(false) }
    var nameDraft by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var avatarDraft by remember(profile.avatarIndex) { mutableIntStateOf(profile.avatarIndex) }

    LaunchedEffect(copiedId) {
        if (copiedId) {
            delay(1800)
            copiedId = false
        }
    }

    val winRate = if (profile.matchesPlayed > 0) (profile.wins * 100) / profile.matchesPlayed else 0
    val xpInLevel = profile.xp % 500

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Player Profile", style = MaterialTheme.typography.headlineMedium, color = GoldBright)
            Ultra3DIconBezel(
                glyph = Ultra3DGlyph.SETTINGS,
                contentDescription = "Settings",
                onClick = onOpenSettings,
                testTag = "profile_settings_icon"
            )
        }

        Spacer(Modifier.height(10.dp))

        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PlayerAvatarBadge(
                    avatarIndex = avatarDraft,
                    frameId = profile.frameId,
                    level = profile.level,
                    size = 82.dp
                )
                Spacer(Modifier.height(12.dp))

                if (editing) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { if (it.length <= 30) nameDraft = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = GoldPrimary.copy(alpha = 0.4f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Choose Avatar", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (i in 0 until 4) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .border(
                                        width = if (avatarDraft == i) 2.5.dp else 0.dp,
                                        color = if (avatarDraft == i) GoldBright else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { avatarDraft = i }
                                    .padding(2.dp)
                            ) {
                                PlayerAvatarBadge(avatarIndex = i, size = 44.dp)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (i in 4 until 8) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .border(
                                        width = if (avatarDraft == i) 2.5.dp else 0.dp,
                                        color = if (avatarDraft == i) GoldBright else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { avatarDraft = i }
                                    .padding(2.dp)
                            ) {
                                PlayerAvatarBadge(avatarIndex = i, size = 44.dp)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Dimensional3DButton(
                        text = "Save Profile",
                        onClick = {
                            if (nameDraft.isNotBlank()) {
                                onSaveProfile(nameDraft, avatarDraft, profile.frameId)
                                editing = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "save_profile_button"
                    )
                } else {
                    Text(profile.displayName, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "ID: ${profile.playerCode}",
                            style = MaterialTheme.typography.labelLarge,
                            color = GoldBright
                        )
                        Spacer(Modifier.width(6.dp))
                        Ultra3DIconBezel(
                            glyph = if (copiedId) Ultra3DGlyph.CHECK else Ultra3DGlyph.COPY,
                            contentDescription = if (copiedId) "Copied Player ID" else "Copy Player ID",
                            onClick = {
                                clipboardManager.setText(AnnotatedString(profile.playerCode))
                                copiedId = true
                            },
                            size = 36.dp,
                            iconSize = 16.dp,
                            accentColor = if (copiedId) EmeraldBright else GoldBright,
                            borderColor = if (copiedId) EmeraldBright.copy(alpha = 0.7f) else GoldPrimary.copy(alpha = 0.6f),
                            testTag = "copy_player_id_button"
                        )
                        if (copiedId) {
                            Spacer(Modifier.width(6.dp))
                            Text("Copied!", style = MaterialTheme.typography.labelSmall, color = EmeraldBright)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    AccountTypeBadgePill(profile = profile, testTag = "profile_account_type_badge")
                    if (!profile.isGuestAccount && profile.linkedEmail.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = profile.linkedEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Dimensional3DButton(
                        text = "Edit Avatar & Name",
                        onClick = { editing = true },
                        height = 40.dp,
                        topColor = SapphireBright,
                        bottomColor = SapphireDeep,
                        lipColor = SapphireShadow,
                        leadingContent = { Ultra3DIcon(Ultra3DGlyph.EDIT, accentColor = TextPrimary, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.width(210.dp),
                        testTag = "edit_profile_button"
                    )
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Level ${profile.level}", style = MaterialTheme.typography.labelLarge, color = EmeraldBright)
                    Text("$xpInLevel / 500 XP", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (xpInLevel / 500f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = GoldBright,
                    trackColor = Color(0x44000000)
                )
            }
        }

        if (profile.isGuestAccount) {
            Spacer(Modifier.height(12.dp))
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                borderColor = GoldBright,
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Ultra3DIcon(
                            glyph = Ultra3DGlyph.WARNING,
                            accentColor = GoldBright,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Back Up Your Guest Progress",
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldBright
                        )
                    }
                    Text(
                        text = "Sign in with Google to unlock Online Multiplayer & Ranked Leaderboards while keeping ID (${profile.playerCode}), ${profile.coins} Coins & ${profile.diamonds} Gems.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Dimensional3DButton(
                        text = "Upgrade Account",
                        onClick = onUpgradeAccount,
                        height = 46.dp,
                        topColor = EmeraldPrimary,
                        bottomColor = EmeraldDeep,
                        lipColor = EmeraldShadow,
                        leadingContent = { Ultra3DIcon(Ultra3DGlyph.SHIELD, accentColor = TextPrimary, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "profile_upgrade_account_button"
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Career Statistics Grid
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatTile("Matches", "${profile.matchesPlayed}", Modifier.weight(1f))
            StatTile("Wins", "${profile.wins}", Modifier.weight(1f))
            StatTile("Win Rate", "$winRate%", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatTile("Captures", "${profile.captures}", Modifier.weight(1f))
            StatTile("Win Streak", "${profile.winStreak}", Modifier.weight(1f))
            StatTile("Skins Owned", "${profile.unlockedSkins.size}", Modifier.weight(1f))
        }

        Spacer(Modifier.height(12.dp))

        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            contentPadding = PaddingValues(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Recent Match History (${matchHistory.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldBright
                )
                if (matchHistory.isEmpty()) {
                    Text(
                        text = "No matches recorded yet. Play Vs Smart Bots or Online Arena to build your record!",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                } else {
                    matchHistory.take(10).forEach { entry ->
                        val dateLabel = remember(entry.playedAtMs) {
                            if (entry.playedAtMs > 0L) {
                                SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(entry.playedAtMs))
                            } else {
                                "Recent"
                            }
                        }
                        val netSign = if (entry.netCoins >= 0) "+${entry.netCoins}" else "${entry.netCoins}"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x440B2239))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.modeLabel.ifBlank { "Ludo Match" },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "$dateLabel • ${entry.captures} captures" +
                                        if (entry.offlineRecorded) " • Local" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (entry.won) "WIN" else "LOSS",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (entry.won) EmeraldBright else DangerRed
                                )
                                Text(
                                    text = "$netSign Coins",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (entry.netCoins >= 0) GoldBright else TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Dimensional3DButton(
                text = "Coin Wallet",
                onClick = onOpenCoinWallet,
                height = 46.dp,
                modifier = Modifier.weight(1f),
                testTag = "profile_coin_wallet_btn"
            )
            Dimensional3DButton(
                text = "Gem Wallet",
                onClick = onOpenDiamondWallet,
                height = 46.dp,
                topColor = SapphireBright,
                bottomColor = SapphireDeep,
                lipColor = SapphireShadow,
                modifier = Modifier.weight(1f),
                testTag = "profile_diamond_wallet_btn"
            )
        }

        if (isVerifiedOwner && !profile.isGuestAccount) {
            Spacer(Modifier.height(12.dp))
            Dimensional3DButton(
                text = "Owner Command Center",
                onClick = onOpenOwnerPanel,
                topColor = Color(0xFF1E293B),
                bottomColor = Color(0xFF0B1220),
                lipColor = Color(0xFF04070D),
                textColor = GoldBright,
                leadingContent = { Ultra3DIcon(Ultra3DGlyph.SHIELD, accentColor = GoldBright, modifier = Modifier.size(18.dp)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                testTag = "profile_owner_panel_button"
            )
        }

        Spacer(Modifier.height(14.dp))

        Dimensional3DButton(
            text = "Sign Out",
            onClick = {
                if (profile.isGuestAccount) {
                    showGuestSignOutWarning = true
                } else {
                    onSignOut()
                }
            },
            topColor = DangerRed,
            bottomColor = DangerDeep,
            lipColor = Color(0xFF5C0A0A),
            leadingContent = { Ultra3DIcon(Ultra3DGlyph.EXIT, accentColor = TextPrimary, modifier = Modifier.size(18.dp)) },
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            testTag = "sign_out_button"
        )
    }

    if (showGuestSignOutWarning) {
        GuestSignOutWarningDialog(
            playerCode = profile.playerCode,
            onDismiss = { showGuestSignOutWarning = false },
            onUpgradeFirst = {
                showGuestSignOutWarning = false
                onUpgradeAccount()
            },
            onConfirmSignOut = {
                showGuestSignOutWarning = false
                onSignOut()
            }
        )
    }
}

@Composable
private fun AccountTypeBadgePill(
    profile: UserProfile,
    testTag: String
) {
    val accent = if (profile.isGuestAccount) GoldBright else EmeraldBright
    Row(
        modifier = Modifier
            .shadow(4.dp, RoundedCornerShape(50), ambientColor = Color.Black, spotColor = Color.Black)
            .clip(RoundedCornerShape(50))
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.24f), accent.copy(alpha = 0.08f))))
            .border(1.1.dp, accent.copy(alpha = 0.62f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Ultra3DIcon(
            glyph = if (profile.isGuestAccount) Ultra3DGlyph.PROFILE else Ultra3DGlyph.SHIELD,
            accentColor = accent,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "Account Type: ${profile.accountTypeLabel}",
            style = MaterialTheme.typography.labelMedium,
            color = accent
        )
    }
}

@Composable
private fun GuestSignOutWarningDialog(
    playerCode: String,
    onDismiss: () -> Unit,
    onUpgradeFirst: () -> Unit,
    onConfirmSignOut: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgDeepSapphire,
        titleContentColor = GoldBright,
        textContentColor = TextPrimary,
        icon = {
            Ultra3DIcon(
                glyph = Ultra3DGlyph.WARNING,
                accentColor = GoldBright,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text("Guest Account Not Backed Up", style = MaterialTheme.typography.titleLarge, color = GoldBright)
        },
        text = {
            Text(
                text = "Signing out from Guest mode will disconnect ID $playerCode from this device. Link Google first to protect your coins, gems, skins & match history.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        },
        confirmButton = {
            Dimensional3DButton(
                text = "Upgrade Account",
                onClick = onUpgradeFirst,
                height = 42.dp,
                topColor = EmeraldPrimary,
                bottomColor = EmeraldDeep,
                lipColor = EmeraldShadow,
                modifier = Modifier.fillMaxWidth(),
                testTag = "guest_signout_upgrade_btn"
            )
        },
        dismissButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Stay Signed In", color = TextSecondary)
                }
                TextButton(
                    onClick = onConfirmSignOut,
                    modifier = Modifier.testTag("guest_signout_confirm_btn")
                ) {
                    Text("Sign Out Anyway", color = DangerRed)
                }
            }
        }
    )
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = GoldBright)
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    profile: UserProfile,
    isVerifiedOwner: Boolean = false,
    onBack: () -> Unit,
    onUpgradeAccount: () -> Unit,
    onOpenOwnerPanel: () -> Unit = {},
    onSubmitReport: (category: String, targetPlayerCode: String, description: String) -> Unit = { _, _, _ -> },
    onSaveSettings: (
        sound: Boolean,
        music: Boolean,
        haptics: Boolean,
        autoMove: Boolean,
        boardSkin: String,
        diceSkin: String
    ) -> Unit,
    onSignOut: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var sound by remember(profile.soundEnabled) { mutableStateOf(profile.soundEnabled) }
    var music by remember(profile.musicEnabled) { mutableStateOf(profile.musicEnabled) }
    var haptics by remember(profile.hapticsEnabled) { mutableStateOf(profile.hapticsEnabled) }
    var autoMove by remember(profile.autoMoveEnabled) { mutableStateOf(profile.autoMoveEnabled) }
    var boardSkin by remember(profile.equippedBoardSkin) { mutableStateOf(profile.equippedBoardSkin) }
    var diceSkin by remember(profile.equippedDiceSkin) { mutableStateOf(profile.equippedDiceSkin) }
    var showGuestSignOutWarning by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var copiedId by remember { mutableStateOf(false) }

    LaunchedEffect(copiedId) {
        if (copiedId) {
            delay(1800)
            copiedId = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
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
                testTag = "settings_back"
            )
            Spacer(Modifier.width(10.dp))
            Text("Profile & Game Settings", style = MaterialTheme.typography.headlineMedium, color = GoldBright)
        }

        Spacer(Modifier.height(10.dp))

        // Account & Upgrade Section
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            borderColor = if (profile.isGuestAccount) GoldBright else EmeraldBright
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Account & Cloud Backup", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                AccountTypeBadgePill(profile = profile, testTag = "settings_account_type_badge")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Player ID: ${profile.playerCode}",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                    Ultra3DIconBezel(
                        glyph = if (copiedId) Ultra3DGlyph.CHECK else Ultra3DGlyph.COPY,
                        contentDescription = if (copiedId) "Copied Player ID" else "Copy Player ID",
                        onClick = {
                            clipboardManager.setText(AnnotatedString(profile.playerCode))
                            copiedId = true
                        },
                        size = 36.dp,
                        iconSize = 16.dp,
                        accentColor = if (copiedId) EmeraldBright else GoldBright,
                        borderColor = if (copiedId) EmeraldBright.copy(alpha = 0.7f) else GoldPrimary.copy(alpha = 0.6f),
                        testTag = "settings_copy_player_id_button"
                    )
                    if (copiedId) {
                        Text("Copied!", style = MaterialTheme.typography.labelSmall, color = EmeraldBright)
                    }
                }
                if (profile.isGuestAccount) {
                    Text(
                        text = "Sign in with Google to unlock Online Multiplayer & back up your Coins, Gems, Level & match history.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Dimensional3DButton(
                        text = "Upgrade Account",
                        onClick = onUpgradeAccount,
                        height = 46.dp,
                        topColor = EmeraldPrimary,
                        bottomColor = EmeraldDeep,
                        lipColor = EmeraldShadow,
                        leadingContent = { Ultra3DIcon(Ultra3DGlyph.SHIELD, accentColor = TextPrimary, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "settings_upgrade_account_button"
                    )
                } else {
                    Text(
                        text = if (profile.linkedEmail.isNotBlank()) "Linked: ${profile.linkedEmail}" else "Progress backed up safely.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldBright
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingToggleRow("Sound Effects", "Dice rolls, captures & fanfare", sound) {
                    sound = it
                    onSaveSettings(sound, music, haptics, autoMove, boardSkin, diceSkin)
                }
                SettingToggleRow("Ambient Music", "Royal lobby background audio", music) {
                    music = it
                    onSaveSettings(sound, music, haptics, autoMove, boardSkin, diceSkin)
                }
                SettingToggleRow("Haptic Vibration", "Tactile dice roll feedback", haptics) {
                    haptics = it
                    onSaveSettings(sound, music, haptics, autoMove, boardSkin, diceSkin)
                }
                SettingToggleRow("Auto-Move Single Token", "Automatically move when 1 legal move exists", autoMove) {
                    autoMove = it
                    onSaveSettings(sound, music, haptics, autoMove, boardSkin, diceSkin)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
        ) {
            Column {
                Text("Board Theme", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BoardSkin.entries.filter { it.id in profile.unlockedSkins }.forEach { skin ->
                        val selected = boardSkin == skin.id
                        Ultra3DChip(
                            selected = selected,
                            onClick = {
                                boardSkin = skin.id
                                onSaveSettings(sound, music, haptics, autoMove, boardSkin, diceSkin)
                            },
                            selectedTopColor = EmeraldBright,
                            selectedBottomColor = EmeraldPrimary,
                            selectedLipColor = Color(0xFF024833),
                            label = {
                                Text(
                                    skin.displayName,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) BgAbyss else TextPrimary
                                )
                            }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("3D Dice Skin", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DiceSkin.entries.filter { it.id in profile.unlockedSkins }.forEach { skin ->
                        val selected = diceSkin == skin.id
                        Ultra3DChip(
                            selected = selected,
                            onClick = {
                                diceSkin = skin.id
                                onSaveSettings(sound, music, haptics, autoMove, boardSkin, diceSkin)
                            },
                            selectedTopColor = GoldBright,
                            selectedBottomColor = GoldPrimary,
                            selectedLipColor = GoldShadow,
                            leadingIcon = {
                                Ultra3DIcon(
                                    glyph = Ultra3DGlyph.DICE,
                                    accentColor = if (selected) BgAbyss else GoldBright,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    skin.displayName,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) BgAbyss else TextPrimary
                                )
                            }
                        )
                    }
                }
            }
        }

        if (isVerifiedOwner && !profile.isGuestAccount) {
            Spacer(Modifier.height(12.dp))
            Dimensional3DButton(
                text = "Owner Command Center",
                onClick = onOpenOwnerPanel,
                topColor = Color(0xFF1E293B),
                bottomColor = Color(0xFF0B1220),
                lipColor = Color(0xFF04070D),
                textColor = GoldBright,
                leadingContent = { Ultra3DIcon(Ultra3DGlyph.SHIELD, accentColor = GoldBright, modifier = Modifier.size(18.dp)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                testTag = "settings_owner_panel_button"
            )
        }

        Spacer(Modifier.height(12.dp))

        Dimensional3DButton(
            text = "Report Player or Issue",
            onClick = { showReportDialog = true },
            height = 44.dp,
            topColor = SapphireBright,
            bottomColor = SapphireDeep,
            lipColor = SapphireShadow,
            leadingContent = { Ultra3DIcon(Ultra3DGlyph.FLAG, accentColor = TextPrimary, modifier = Modifier.size(18.dp)) },
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            testTag = "settings_report_issue_button"
        )

        Spacer(Modifier.height(12.dp))

        Dimensional3DButton(
            text = "Sign Out",
            onClick = {
                if (profile.isGuestAccount) {
                    showGuestSignOutWarning = true
                } else {
                    onSignOut()
                }
            },
            topColor = DangerRed,
            bottomColor = DangerDeep,
            lipColor = Color(0xFF5C0A0A),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            testTag = "settings_sign_out"
        )
    }

    if (showReportDialog) {
        PlayerReportSubmitDialog(
            onDismiss = { showReportDialog = false },
            onSubmit = { cat, targetCode, desc ->
                showReportDialog = false
                onSubmitReport(cat, targetCode, desc)
            }
        )
    }

    if (showGuestSignOutWarning) {
        GuestSignOutWarningDialog(
            playerCode = profile.playerCode,
            onDismiss = { showGuestSignOutWarning = false },
            onUpgradeFirst = {
                showGuestSignOutWarning = false
                onUpgradeAccount()
            },
            onConfirmSignOut = {
                showGuestSignOutWarning = false
                onSignOut()
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerReportSubmitDialog(
    onDismiss: () -> Unit,
    onSubmit: (category: String, targetCode: String, description: String) -> Unit
) {
    var category by remember { mutableStateOf("BUG") }
    var targetCode by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgDeepSapphire,
        titleContentColor = GoldBright,
        textContentColor = TextPrimary,
        title = { Text("Report Player or Issue", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("BUG", "CHEATING", "ABUSE", "ROOM", "CHAT", "PAYMENT").forEach { cat ->
                        val selected = category == cat
                        Ultra3DChip(
                            selected = selected,
                            onClick = { category = cat },
                            selectedTopColor = GoldBright,
                            selectedBottomColor = GoldPrimary,
                            selectedLipColor = GoldShadow,
                            label = { Text(cat, fontWeight = FontWeight.Bold, color = if (selected) BgAbyss else TextPrimary) }
                        )
                    }
                }
                OutlinedTextField(
                    value = targetCode,
                    onValueChange = { if (it.length <= 16) targetCode = it },
                    label = { Text("Player ID (optional, e.g. PK-123456)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 300) description = it },
                    label = { Text("Describe issue") },
                    minLines = 2,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Ultra3DCompactButton(
                text = "Submit Report",
                onClick = { onSubmit(category, targetCode, description) },
                leadingGlyph = Ultra3DGlyph.CHECK,
                modifier = Modifier.width(136.dp)
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Ultra3DSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
