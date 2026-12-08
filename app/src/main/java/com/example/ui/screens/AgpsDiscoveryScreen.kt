package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import com.example.data.AgpsPolicy
import com.example.model.FriendEntry
import com.example.model.RewardConfigEntry
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import com.example.ui.components.Dimensional3DButton
import com.example.ui.components.GlassCard
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.Ultra3DChip
import com.example.ui.components.Ultra3DCompactButton
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DiamondBright
import com.example.ui.theme.DiamondCyan
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldShadow
import com.example.ui.theme.SapphireBright
import com.example.ui.theme.SapphireDeep
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun AgpsDiscoveryScreen(
    profile: UserProfile,
    liveVoiceRooms: List<VoiceRoom>,
    friends: List<FriendEntry>,
    recentRoomCodes: List<String>,
    rewardConfig: RewardConfigEntry,
    pendingVoiceCode: String?,
    onConsumePendingVoiceCode: () -> Unit,
    onCreateRoom: suspend (
        roomName: String,
        announcement: String,
        welcomeMessage: String,
        category: String,
        visibility: String,
        password: String?,
        seatCount: Int
    ) -> Result<VoiceRoom>,
    onJoinRoom: suspend (room: VoiceRoom, password: String?) -> Result<VoiceRoom>,
    onJoinByCodeOrLink: suspend (codeOrLink: String, password: String?) -> Result<VoiceRoom>,
    onEnterVoiceRoom: (roomId: String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf("ALL") } // ALL, POPULAR, RECOMMENDED, FRIENDS, MY_ROOMS
    var searchQuery by remember { mutableStateOf("") }
    var codeOrLinkInput by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var passwordPromptRoom by remember { mutableStateOf<VoiceRoom?>(null) }
    var passwordPromptCode by remember { mutableStateOf<String?>(null) }

    fun attemptJoinRoom(room: VoiceRoom, password: String?) {
        busy = true
        errorMsg = null
        scope.launch {
            onJoinRoom(room, password)
                .onSuccess { joined ->
                    busy = false
                    passwordPromptRoom = null
                    onEnterVoiceRoom(joined.id)
                }
                .onFailure { err ->
                    busy = false
                    val msg = err.localizedMessage ?: "Could not enter voice room."
                    if (msg.contains("Password required", ignoreCase = true) && password == null) {
                        passwordPromptRoom = room
                    } else {
                        errorMsg = msg
                    }
                }
        }
    }

    fun attemptJoinCode(codeOrLink: String, password: String?) {
        busy = true
        errorMsg = null
        scope.launch {
            onJoinByCodeOrLink(codeOrLink, password)
                .onSuccess { joined ->
                    busy = false
                    passwordPromptCode = null
                    codeOrLinkInput = ""
                    onEnterVoiceRoom(joined.id)
                }
                .onFailure { err ->
                    busy = false
                    val msg = err.localizedMessage ?: "Room ID not found."
                    if (msg.contains("Password required", ignoreCase = true) && password == null) {
                        passwordPromptCode = codeOrLink
                    } else {
                        errorMsg = msg
                    }
                }
        }
    }

    LaunchedEffect(pendingVoiceCode) {
        if (!pendingVoiceCode.isNullOrBlank()) {
            codeOrLinkInput = pendingVoiceCode
            onConsumePendingVoiceCode()
            attemptJoinCode(pendingVoiceCode, null)
        }
    }

    val friendUids = remember(friends) { friends.map { it.friendUid }.toSet() }
    val filteredRooms = remember(liveVoiceRooms, selectedTab, searchQuery, friendUids, recentRoomCodes, profile.userId) {
        val q = searchQuery.trim().lowercase()
        liveVoiceRooms.filter { r ->
            val matchesTab = when (selectedTab) {
                "POPULAR" -> r.category == "POPULAR" || r.memberUids.size >= 2 || r.totalGiftsValue > 0
                "RECOMMENDED" -> r.category == "RECOMMENDED" || r.category == "LUDO_PARTY" || r.activeSpeakerCount > 0
                "FRIENDS" -> r.ownerUid in friendUids || r.memberUids.any { it in friendUids }
                "MY_ROOMS" -> r.ownerUid == profile.userId || profile.userId in r.memberUids || r.roomCode in recentRoomCodes
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                r.roomName.lowercase().contains(q) ||
                r.roomCode.lowercase().contains(q) ||
                r.ownerName.lowercase().contains(q) ||
                r.category.lowercase().contains(q)
            matchesTab && matchesQuery
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A1438), Color(0xFF15194A), Color(0xFF0A1636))
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 480.dp)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 20.dp)
        ) {
            item {
                // Cosmic AGPS Hero Banner
                GlassCard(
                    cornerRadius = 22.dp,
                    borderColor = DiamondBright.copy(alpha = 0.7f),
                    backgroundBrush = Brush.verticalGradient(
                        listOf(Color(0xE81C2E6B), Color(0xEC161B4A), Color(0xF00B1130))
                    ),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Ultra3DIcon(
                                    glyph = Ultra3DGlyph.AGPS_MIC,
                                    accentColor = DiamondBright,
                                    secondaryColor = GoldBright,
                                    animated = true,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "AGPS VOICE ROOMS",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = GoldBright
                                    )
                                    Text(
                                        text = "${liveVoiceRooms.size} Live Lounges • Real-Time Audio",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DiamondBright
                                    )
                                }
                            }
                            Dimensional3DButton(
                                text = "+ Create Room",
                                enabled = !busy && rewardConfig.agpsEnabled,
                                onClick = { showCreateDialog = true },
                                topColor = DiamondBright,
                                bottomColor = SapphireDeep,
                                lipColor = BgAbyss,
                                textColor = BgAbyss,
                                height = 42.dp,
                                modifier = Modifier.width(136.dp),
                                testTag = "agps_create_room_btn"
                            )
                        }

                        if (!rewardConfig.agpsEnabled) {
                            Text(
                                text = "AGPS Voice Rooms are temporarily paused by Owner.",
                                color = DangerRed,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        // Quick Join by Code or Deep Link
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = codeOrLinkInput,
                                onValueChange = { codeOrLinkInput = it.take(80) },
                                placeholder = { Text("Enter Room ID (e.g. VP4821) or link", fontSize = 12.sp) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DiamondBright,
                                    unfocusedBorderColor = SapphireBright.copy(alpha = 0.45f),
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("agps_join_code_input")
                            )
                            Ultra3DCompactButton(
                                text = "Join",
                                enabled = !busy && codeOrLinkInput.isNotBlank() && rewardConfig.agpsEnabled,
                                onClick = { attemptJoinCode(codeOrLinkInput, null) },
                                topColor = GoldBright,
                                bottomColor = GoldDeep,
                                lipColor = GoldShadow,
                                textColor = BgAbyss,
                                modifier = Modifier.testTag("agps_join_code_btn")
                            )
                        }
                    }
                }
            }

            if (errorMsg != null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(DangerRed.copy(alpha = 0.22f))
                            .border(1.dp, DangerRed, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(errorMsg!!, color = Color(0xFFFCA5A5), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it.take(40) },
                    placeholder = { Text("Search voice rooms, hosts, or category...", fontSize = 12.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldBright,
                        unfocusedBorderColor = SapphirePrimary.copy(alpha = 0.45f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("agps_search_input")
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
                        "ALL" to "All Live (${liveVoiceRooms.size})",
                        "POPULAR" to "Popular",
                        "RECOMMENDED" to "Recommended",
                        "FRIENDS" to "Friends'",
                        "MY_ROOMS" to "My & Recent"
                    ).forEach { (key, label) ->
                        val selected = selectedTab == key
                        Ultra3DChip(
                            selected = selected,
                            onClick = { selectedTab = key },
                            selectedTopColor = DiamondBright,
                            selectedBottomColor = SapphirePrimary,
                            selectedLipColor = BgAbyss,
                            label = {
                                Text(
                                    text = label,
                                    color = if (selected) BgAbyss else TextPrimary,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        )
                    }
                }
            }

            if (filteredRooms.isEmpty()) {
                item {
                    GlassCard(
                        cornerRadius = 18.dp,
                        borderColor = SapphireBright.copy(alpha = 0.45f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Ultra3DIcon(
                                glyph = Ultra3DGlyph.AGPS_MIC,
                                accentColor = DiamondBright,
                                secondaryColor = GoldBright,
                                animated = true,
                                modifier = Modifier.size(54.dp)
                            )
                            Text(
                                text = "No Active Voice Rooms Here Yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Start your own Urdu/English mehfil with up to 10 mic seats and live 3D gifts!",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Dimensional3DButton(
                                text = "Host New Voice Room",
                                enabled = rewardConfig.agpsEnabled && !busy,
                                onClick = { showCreateDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "agps_empty_create_btn"
                            )
                        }
                    }
                }
            } else {
                items(filteredRooms, key = { it.id.ifBlank { it.roomCode } }) { room ->
                    VoiceRoomDiscoveryCard(
                        room = room,
                        busy = busy || !rewardConfig.agpsEnabled,
                        onJoinClick = { attemptJoinRoom(room, null) }
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateVoiceRoomDialog(
            defaultSeatCount = rewardConfig.agpsMaxSeats,
            profile = profile,
            onDismiss = { showCreateDialog = false },
            onCreate = { name, ann, wel, cat, vis, pwd, seats ->
                showCreateDialog = false
                busy = true
                errorMsg = null
                scope.launch {
                    onCreateRoom(name, ann, wel, cat, vis, pwd, seats)
                        .onSuccess { created ->
                            busy = false
                            onEnterVoiceRoom(created.id)
                        }
                        .onFailure {
                            busy = false
                            errorMsg = it.localizedMessage ?: "Room creation failed."
                        }
                }
            }
        )
    }

    passwordPromptRoom?.let { target ->
        VoiceRoomPasswordDialog(
            roomLabel = target.roomCode,
            onDismiss = { passwordPromptRoom = null },
            onSubmit = { pwd -> attemptJoinRoom(target, pwd) }
        )
    }

    passwordPromptCode?.let { targetCode ->
        VoiceRoomPasswordDialog(
            roomLabel = targetCode,
            onDismiss = { passwordPromptCode = null },
            onSubmit = { pwd -> attemptJoinCode(targetCode, pwd) }
        )
    }
}

@Composable
private fun VoiceRoomDiscoveryCard(
    room: VoiceRoom,
    busy: Boolean,
    onJoinClick: () -> Unit
) {
    val seats = remember(room) { AgpsPolicy.parseSeats(room) }
    val occupiedSeats = remember(seats) { seats.filter { it.isOccupied }.take(4) }

    GlassCard(
        cornerRadius = 20.dp,
        borderColor = if (room.hasPassword) GoldPrimary.copy(alpha = 0.65f) else DiamondBright.copy(alpha = 0.55f),
        backgroundBrush = Brush.verticalGradient(
            listOf(Color(0xE81C2C66), Color(0xEC121944), Color(0xF00A102E))
        ),
        contentPadding = PaddingValues(14.dp),
        onClick = { if (!busy) onJoinClick() }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    PlayerAvatarBadge(
                        avatarIndex = room.ownerAvatarIndex,
                        level = room.ownerLevel,
                        size = 46.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = room.roomName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Host: ${room.ownerName} • ${room.roomCode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = DiamondBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (room.hasPassword) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(GoldPrimary.copy(alpha = 0.22f))
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text("🔒", fontSize = 11.sp)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(EmeraldBright.copy(alpha = 0.2f))
                            .border(1.dp, EmeraldBright.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "LIVE",
                            color = EmeraldBright,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }
                }
            }

            if (room.announcement.isNotBlank()) {
                Text(
                    text = room.announcement,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    occupiedSeats.forEach { s ->
                        PlayerAvatarBadge(
                            avatarIndex = s.avatarIndex,
                            size = 24.dp
                        )
                    }
                    Text(
                        text = "${room.activeSpeakerCount}/${room.seatCount} Mics • ${room.memberUids.size} In Room",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (room.totalGiftsValue > 0) {
                        Text(
                            text = "🎁 ${room.totalGiftsValue}",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldBright
                        )
                    }
                    Box(
                        modifier = Modifier
                            .shadow(5.dp, CircleShape)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.verticalGradient(listOf(DiamondBright, SapphirePrimary)))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Enter",
                            color = BgAbyss,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }
                }
            }
        }
    }
}
