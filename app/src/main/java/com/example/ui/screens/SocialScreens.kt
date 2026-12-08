package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.example.model.FriendEntry
import com.example.model.FriendRequestEntry
import com.example.model.LeaderboardEntry
import com.example.model.MatchInviteEntry
import com.example.model.NotificationEntry
import com.example.model.UserProfile
import com.example.ui.components.CoinGlyph
import com.example.ui.components.Dimensional3DButton
import com.example.ui.components.GlassCard
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.example.ui.components.Ultra3DIconBezel
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.SapphireBright
import com.example.ui.theme.SapphireDeep
import com.example.ui.theme.SapphireShadow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun FriendsScreen(
    profile: UserProfile,
    friends: List<FriendEntry>,
    incomingRequests: List<FriendRequestEntry> = emptyList(),
    outgoingRequests: List<FriendRequestEntry> = emptyList(),
    incomingInvites: List<MatchInviteEntry> = emptyList(),
    leaderboardEntries: List<LeaderboardEntry> = emptyList(),
    onAddFriend: (String) -> Unit,
    onRespondFriendRequest: (FriendRequestEntry, Boolean) -> Unit = { _, _ -> },
    onRemoveFriend: (String) -> Unit,
    onInviteFriend: (FriendEntry) -> Unit = {},
    onRespondMatchInvite: (MatchInviteEntry, Boolean) -> Unit = { _, _ -> }
) {
    val clipboardManager = LocalClipboardManager.current
    var codeInput by remember { mutableStateOf("") }
    var copiedId by remember { mutableStateOf(false) }
    val liveStatusMap = remember(leaderboardEntries) {
        leaderboardEntries.associateBy { it.userId }
    }

    LaunchedEffect(copiedId) {
        if (copiedId) {
            delay(1800)
            copiedId = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Friends & Social",
            style = MaterialTheme.typography.headlineMedium,
            color = GoldBright,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .padding(top = 8.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Your Player ID: ${profile.playerCode}",
                style = MaterialTheme.typography.labelLarge,
                color = EmeraldBright
            )
            Spacer(Modifier.width(8.dp))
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
                testTag = "social_copy_player_id_button"
            )
            if (copiedId) {
                Spacer(Modifier.width(6.dp))
                Text("Copied!", style = MaterialTheme.typography.labelSmall, color = EmeraldBright)
            }
        }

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
                    value = codeInput,
                    onValueChange = { codeInput = it },
                    placeholder = { Text("Enter ID (e.g. 123G-847291)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = GoldPrimary.copy(alpha = 0.4f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("friend_code_input")
                )
                Spacer(Modifier.width(8.dp))
                Dimensional3DButton(
                    text = "Add",
                    onClick = {
                        if (codeInput.isNotBlank()) {
                            onAddFriend(codeInput)
                            codeInput = ""
                        }
                    },
                    leadingContent = { Ultra3DIcon(Ultra3DGlyph.SOCIAL, accentColor = TextPrimary, modifier = Modifier.size(18.dp)) },
                    height = 48.dp,
                    modifier = Modifier.width(96.dp),
                    testTag = "add_friend_button"
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 18.dp)
        ) {
            if (incomingInvites.isNotEmpty()) {
                item {
                    Text(
                        text = "Game Invites (${incomingInvites.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldBright,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
                items(incomingInvites, key = { "invite_${it.id}" }) { invite ->
                    GlassCard(
                        borderColor = GoldBright,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                PlayerAvatarBadge(invite.fromAvatarIndex, size = 40.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "${invite.fromName} invited you!",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "Room ${invite.roomCode} • ${invite.maxPlayers}P • ${invite.entryStake} Coins",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GoldBright
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Dimensional3DButton(
                                    text = "Join",
                                    onClick = { onRespondMatchInvite(invite, true) },
                                    height = 36.dp,
                                    modifier = Modifier.width(74.dp),
                                    testTag = "accept_invite_${invite.id}"
                                )
                                Ultra3DIconBezel(
                                    glyph = Ultra3DGlyph.CLOSE,
                                    contentDescription = "Decline Invite",
                                    onClick = { onRespondMatchInvite(invite, false) },
                                    size = 36.dp,
                                    iconSize = 16.dp,
                                    accentColor = DangerRed,
                                    borderColor = DangerRed.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }
            }

            if (incomingRequests.isNotEmpty()) {
                item {
                    Text(
                        text = "Friend Requests (${incomingRequests.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldBright,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
                items(incomingRequests, key = { "req_${it.id}" }) { req ->
                    GlassCard(
                        borderColor = EmeraldBright,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                PlayerAvatarBadge(req.fromAvatarIndex, level = req.fromLevel, size = 42.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(req.fromName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        text = "ID ${req.fromPlayerCode} • Lv.${req.fromLevel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Ultra3DIconBezel(
                                    glyph = Ultra3DGlyph.CHECK,
                                    contentDescription = "Accept Friend Request",
                                    onClick = { onRespondFriendRequest(req, true) },
                                    size = 38.dp,
                                    iconSize = 17.dp,
                                    accentColor = EmeraldBright,
                                    borderColor = EmeraldBright.copy(alpha = 0.7f),
                                    testTag = "accept_friend_${req.id}"
                                )
                                Ultra3DIconBezel(
                                    glyph = Ultra3DGlyph.CLOSE,
                                    contentDescription = "Decline Friend Request",
                                    onClick = { onRespondFriendRequest(req, false) },
                                    size = 38.dp,
                                    iconSize = 17.dp,
                                    accentColor = DangerRed,
                                    borderColor = DangerRed.copy(alpha = 0.65f),
                                    testTag = "decline_friend_${req.id}"
                                )
                            }
                        }
                    }
                }
            }

            if (outgoingRequests.isNotEmpty()) {
                item {
                    Text(
                        text = "Pending Sent Requests (${outgoingRequests.size}): " +
                            outgoingRequests.joinToString { it.toName },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }

            if (friends.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "No friends added yet. Share your ID (${profile.playerCode}) or search another Pakistan player's ID above!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(friends, key = { it.friendUid }) { friend ->
                    val liveLb = liveStatusMap[friend.friendUid]
                    val liveStatus = liveLb?.status ?: friend.status
                    val liveLevel = liveLb?.level ?: friend.friendLevel
                    val liveName = liveLb?.displayName ?: friend.friendName
                    val statusColor = when (liveStatus) {
                        "ONLINE" -> EmeraldBright
                        "IN_GAME" -> GoldBright
                        else -> TextSecondary
                    }
                    GlassCard(contentPadding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                PlayerAvatarBadge(
                                    avatarIndex = liveLb?.avatarIndex ?: friend.friendAvatarIndex,
                                    level = liveLevel,
                                    size = 44.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(liveName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(statusColor)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = "$liveStatus • ${friend.friendPlayerCode}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Dimensional3DButton(
                                    text = "Invite",
                                    onClick = { onInviteFriend(friend) },
                                    topColor = SapphireBright,
                                    bottomColor = SapphireDeep,
                                    lipColor = SapphireShadow,
                                    height = 36.dp,
                                    modifier = Modifier.width(80.dp),
                                    testTag = "invite_friend_${friend.friendUid}"
                                )
                                Ultra3DIconBezel(
                                    glyph = Ultra3DGlyph.REMOVE_USER,
                                    contentDescription = "Remove Friend",
                                    onClick = { onRemoveFriend(friend.friendUid) },
                                    size = 36.dp,
                                    iconSize = 17.dp,
                                    accentColor = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LeaderboardScreen(
    currentUid: String,
    entries: List<LeaderboardEntry>
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Pakistan Top Players",
            style = MaterialTheme.typography.headlineMedium,
            color = GoldBright,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .padding(top = 8.dp, bottom = 10.dp)
        )

        if (entries.isNotEmpty()) {
            // Top 3 Podium Showcase
            val top3 = entries.take(3)
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom
                ) {
                    top3.forEachIndexed { idx, entry ->
                        val podiumAccent = when (idx) {
                            0 -> GoldBright
                            1 -> Color(0xFFE2E8F0)
                            else -> Color(0xFFCD7F32)
                        }
                        val pedestalHeight = when (idx) {
                            0 -> 28.dp
                            1 -> 20.dp
                            else -> 15.dp
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Ultra3DIcon(
                                glyph = Ultra3DGlyph.TROPHY,
                                accentColor = podiumAccent,
                                modifier = Modifier.size(if (idx == 0) 30.dp else 23.dp),
                                animated = idx == 0
                            )
                            Spacer(Modifier.height(4.dp))
                            PlayerAvatarBadge(
                                avatarIndex = entry.avatarIndex,
                                frameId = entry.frameId,
                                level = entry.level,
                                size = if (idx == 0) 56.dp else 44.dp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = entry.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${entry.wins} Wins",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldBright
                            )
                            Spacer(Modifier.height(5.dp))
                            // Physical 3D extruded podium block
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.84f)
                                    .height(pedestalHeight)
                                    .shadow(4.dp, RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp), ambientColor = Color.Black, spotColor = Color.Black)
                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(podiumAccent.copy(alpha = 0.42f), podiumAccent.copy(alpha = 0.14f))
                                        )
                                    )
                                    .border(
                                        1.dp,
                                        podiumAccent.copy(alpha = 0.65f),
                                        RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "#${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = podiumAccent
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 18.dp)
        ) {
            if (entries.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "Rankings will populate as players complete matches.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                itemsIndexed(entries, key = { _, item -> item.userId }) { index, entry ->
                    val isMe = entry.userId == currentUid
                    GlassCard(
                        borderColor = if (isMe) EmeraldBright else GoldPrimary.copy(alpha = 0.3f),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (index < 3) GoldBright else TextSecondary,
                                    modifier = Modifier.width(36.dp)
                                )
                                PlayerAvatarBadge(entry.avatarIndex, entry.frameId, size = 40.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (isMe) "${entry.displayName} (You)" else entry.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isMe) EmeraldBright else TextPrimary
                                    )
                                    Text(
                                        text = "${entry.playerCode} • ${entry.wins} Wins",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CoinGlyph(Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("${entry.coins}", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<NotificationEntry>,
    onMarkAllRead: () -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) {
        onMarkAllRead()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Ultra3DIconBezel(
                glyph = Ultra3DGlyph.BACK,
                contentDescription = "Back",
                onClick = onBack,
                testTag = "notifications_back"
            )
            Spacer(Modifier.width(10.dp))
            Text("Notifications", style = MaterialTheme.typography.headlineMedium, color = GoldBright)
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 18.dp)
        ) {
            if (notifications.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "You're all caught up! Match invites and reward alerts appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(notifications, key = { it.id.ifBlank { it.title } }) { notif ->
                    GlassCard(contentPadding = PaddingValues(14.dp)) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(notif.title, style = MaterialTheme.typography.titleMedium, color = GoldBright)
                                Text(notif.type, style = MaterialTheme.typography.labelSmall, color = EmeraldBright)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(notif.body, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                    }
                }
            }
        }
    }
}
