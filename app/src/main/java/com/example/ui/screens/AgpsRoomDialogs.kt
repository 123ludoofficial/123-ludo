package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AgpsPolicy
import com.example.model.AgpsGiftItem
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import com.example.model.VoiceRoomGiftRecord
import com.example.ui.components.CoinGlyph
import com.example.ui.components.DiamondGlyph
import com.example.ui.components.Dimensional3DButton
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.Ultra3DChip
import com.example.ui.components.Ultra3DCompactButton
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.BgDeepSapphire
import com.example.ui.theme.DangerDeep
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
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
internal fun agpsDialogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = DiamondBright,
    unfocusedBorderColor = SapphirePrimary.copy(alpha = 0.55f),
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = DiamondBright,
    unfocusedLabelColor = TextSecondary
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateVoiceRoomDialog(
    defaultSeatCount: Int,
    profile: UserProfile,
    onDismiss: () -> Unit,
    onCreate: (
        roomName: String,
        announcement: String,
        welcomeMessage: String,
        category: String,
        visibility: String,
        password: String?,
        seatCount: Int
    ) -> Unit
) {
    var roomName by remember { mutableStateOf("${profile.displayName.take(18)}'s Mehfil") }
    var announcement by remember { mutableStateOf("Respectful Urdu/English voice chat • Have fun!") }
    var welcomeMessage by remember { mutableStateOf("السلام علیکم! Welcome to our 123 Ludo Voice Lounge!") }
    var category by remember { mutableStateOf("POPULAR") }
    var visibility by remember { mutableStateOf("PUBLIC") }
    var password by remember { mutableStateOf("") }
    var seatCount by remember { mutableIntStateOf(defaultSeatCount.coerceIn(6, 10)) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF10193B),
        title = {
            Text(
                "Create AGPS Voice Room",
                style = MaterialTheme.typography.titleLarge,
                color = GoldBright
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = roomName,
                    onValueChange = { roomName = it.take(40) },
                    label = { Text("Room Title") },
                    singleLine = true,
                    colors = agpsDialogFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("agps_create_name_input")
                )

                Text("Category", style = MaterialTheme.typography.labelLarge, color = DiamondBright)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AgpsPolicy.ALLOWED_CATEGORIES.forEach { cat ->
                        val selected = category == cat
                        Ultra3DChip(
                            selected = selected,
                            onClick = { category = cat },
                            selectedTopColor = DiamondBright,
                            selectedBottomColor = SapphirePrimary,
                            selectedLipColor = BgAbyss,
                            label = {
                                Text(
                                    text = cat.replace("_", " "),
                                    color = if (selected) BgAbyss else TextPrimary,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        )
                    }
                }

                Text("Mic Seats", style = MaterialTheme.typography.labelLarge, color = DiamondBright)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(6, 8, 10).forEach { count ->
                        val selected = seatCount == count
                        Ultra3DChip(
                            selected = selected,
                            onClick = { seatCount = count },
                            selectedTopColor = GoldBright,
                            selectedBottomColor = GoldDeep,
                            selectedLipColor = GoldShadow,
                            label = {
                                Text(
                                    "$count Mics",
                                    color = if (selected) BgAbyss else TextPrimary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }

                Text("Privacy", style = MaterialTheme.typography.labelLarge, color = DiamondBright)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("PUBLIC", "PRIVATE").forEach { vis ->
                        val selected = visibility == vis
                        Ultra3DChip(
                            selected = selected,
                            onClick = { visibility = vis },
                            selectedTopColor = if (vis == "PRIVATE") GoldBright else EmeraldBright,
                            selectedBottomColor = if (vis == "PRIVATE") GoldDeep else EmeraldDeep,
                            selectedLipColor = BgAbyss,
                            label = {
                                Text(
                                    vis,
                                    color = if (selected) BgAbyss else TextPrimary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }

                if (visibility == "PRIVATE") {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it.take(24) },
                        label = { Text("Room Password (4–24 chars)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = agpsDialogFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("agps_create_password_input")
                    )
                }

                OutlinedTextField(
                    value = announcement,
                    onValueChange = { announcement = it.take(180) },
                    label = { Text("Room Announcement") },
                    maxLines = 2,
                    colors = agpsDialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = welcomeMessage,
                    onValueChange = { welcomeMessage = it.take(180) },
                    label = { Text("Welcome Banner (English / اردو)") },
                    maxLines = 2,
                    colors = agpsDialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (localError != null) {
                    Text(localError!!, color = DangerRed, style = MaterialTheme.typography.labelMedium)
                }
            }
        },
        confirmButton = {
            Dimensional3DButton(
                text = "Go Live",
                onClick = {
                    val trimmedPwd = password.trim()
                    if (visibility == "PRIVATE" && trimmedPwd.isNotEmpty() && trimmedPwd.length < 4) {
                        localError = "Password must be at least 4 characters."
                    } else {
                        localError = null
                        onCreate(
                            roomName,
                            announcement,
                            welcomeMessage,
                            category,
                            visibility,
                            trimmedPwd.takeIf { visibility == "PRIVATE" && it.isNotEmpty() },
                            seatCount
                        )
                    }
                },
                height = 46.dp,
                testTag = "agps_confirm_create_btn"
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
fun VoiceRoomPasswordDialog(
    roomLabel: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var pwd by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF10193B),
        title = { Text("Enter Password • $roomLabel", color = GoldBright) },
        text = {
            OutlinedTextField(
                value = pwd,
                onValueChange = { pwd = it.take(24) },
                label = { Text("Room Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = agpsDialogFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agps_join_password_input")
            )
        },
        confirmButton = {
            Ultra3DCompactButton(
                text = "Unlock & Enter",
                onClick = { if (pwd.isNotBlank()) onSubmit(pwd) },
                enabled = pwd.isNotBlank(),
                modifier = Modifier.testTag("agps_join_password_submit")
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
fun RoomOwnerControlsDialog(
    room: VoiceRoom,
    onDismiss: () -> Unit,
    onUpdateDetails: (
        roomName: String,
        announcement: String,
        welcomeMessage: String,
        category: String,
        visibility: String,
        newPassword: String?,
        clearPassword: Boolean
    ) -> Unit,
    onToggleSeatLock: (seatIndex: Int, locked: Boolean) -> Unit,
    onToggleSeatMute: (seatIndex: Int, muted: Boolean) -> Unit,
    onKickMember: (uid: String, name: String) -> Unit,
    onTransferOwner: (uid: String, name: String) -> Unit,
    onCloseRoom: () -> Unit
) {
    var roomName by remember(room.roomName) { mutableStateOf(room.roomName) }
    var announcement by remember(room.announcement) { mutableStateOf(room.announcement) }
    var welcome by remember(room.welcomeMessage) { mutableStateOf(room.welcomeMessage) }
    var category by remember(room.category) { mutableStateOf(room.category) }
    var visibility by remember(room.visibility) { mutableStateOf(room.visibility) }
    var newPassword by remember { mutableStateOf("") }
    var clearPassword by remember { mutableStateOf(false) }

    val seats = remember(room) { AgpsPolicy.parseSeats(room) }
    val otherSeatedMembers = remember(seats, room.ownerUid) {
        seats.filter { it.isOccupied && it.uid != room.ownerUid }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF10193B),
        title = {
            Text(
                "Room Owner Controls",
                style = MaterialTheme.typography.titleLarge,
                color = GoldBright
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = roomName,
                    onValueChange = { roomName = it.take(40) },
                    label = { Text("Room Name") },
                    singleLine = true,
                    colors = agpsDialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = announcement,
                    onValueChange = { announcement = it.take(200) },
                    label = { Text("Announcement Banner") },
                    maxLines = 2,
                    colors = agpsDialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = welcome,
                    onValueChange = { welcome = it.take(200) },
                    label = { Text("Welcome Note") },
                    maxLines = 2,
                    colors = agpsDialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AgpsPolicy.ALLOWED_CATEGORIES.forEach { cat ->
                        val sel = category == cat
                        Ultra3DChip(
                            selected = sel,
                            onClick = { category = cat },
                            selectedTopColor = DiamondBright,
                            selectedBottomColor = SapphirePrimary,
                            selectedLipColor = BgAbyss,
                            label = { Text(cat, color = if (sel) BgAbyss else TextPrimary, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("PUBLIC", "PRIVATE").forEach { vis ->
                        val sel = visibility == vis
                        Ultra3DChip(
                            selected = sel,
                            onClick = { visibility = vis },
                            selectedTopColor = GoldBright,
                            selectedBottomColor = GoldDeep,
                            selectedLipColor = GoldShadow,
                            label = { Text(vis, color = if (sel) BgAbyss else TextPrimary, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it.take(24)
                        if (it.isNotEmpty()) clearPassword = false
                    },
                    label = { Text(if (room.hasPassword) "New Password (leave blank to keep)" else "Set Optional Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = agpsDialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (room.hasPassword) {
                    TextButton(onClick = {
                        clearPassword = true
                        newPassword = ""
                    }) {
                        Text(
                            if (clearPassword) "Password will be removed on Save" else "Remove Room Password",
                            color = if (clearPassword) EmeraldBright else DangerRed
                        )
                    }
                }

                Ultra3DCompactButton(
                    text = "Save Room Details",
                    onClick = {
                        onUpdateDetails(
                            roomName,
                            announcement,
                            welcome,
                            category,
                            visibility,
                            newPassword.takeIf { it.isNotBlank() },
                            clearPassword
                        )
                    },
                    topColor = EmeraldBright,
                    bottomColor = EmeraldDeep,
                    leadingGlyph = Ultra3DGlyph.SAVE,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Seat Locks", style = MaterialTheme.typography.labelLarge, color = DiamondBright)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    seats.forEach { seat ->
                        Ultra3DChip(
                            selected = seat.isLocked,
                            onClick = { onToggleSeatLock(seat.index, !seat.isLocked) },
                            selectedTopColor = DangerRed,
                            selectedBottomColor = DangerDeep,
                            selectedLipColor = BgAbyss,
                            label = {
                                Text(
                                    text = if (seat.isLocked) "#${seat.index + 1} Locked" else "#${seat.index + 1} Open",
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }

                if (otherSeatedMembers.isNotEmpty()) {
                    Text("Speaker Moderation", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                    otherSeatedMembers.forEach { seat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF172554))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("#${seat.index + 1} ${seat.name}", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
                                Text(
                                    text = if (seat.isMutedByOwner) "Owner Muted" else "Allowed to Speak",
                                    color = if (seat.isMutedByOwner) DangerRed else EmeraldBright,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { onToggleSeatMute(seat.index, !seat.isMutedByOwner) }) {
                                    Text(if (seat.isMutedByOwner) "Unmute" else "Mute", color = DiamondBright, fontSize = 11.sp)
                                }
                                TextButton(onClick = { onTransferOwner(seat.uid, seat.name) }) {
                                    Text("Host", color = GoldBright, fontSize = 11.sp)
                                }
                                TextButton(onClick = { onKickMember(seat.uid, seat.name) }) {
                                    Text("Kick", color = DangerRed, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Ultra3DCompactButton(
                    text = "Close Room Permanently",
                    onClick = onCloseRoom,
                    topColor = DangerRed,
                    bottomColor = DangerDeep,
                    leadingGlyph = Ultra3DGlyph.CLOSE,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = GoldBright)
            }
        }
    )
}

@Composable
fun AgpsGiftCatalogDialog(
    room: VoiceRoom,
    profile: UserProfile,
    giftsHistory: List<VoiceRoomGiftRecord>,
    initialRecipientUid: String?,
    giftsEnabled: Boolean,
    onDismiss: () -> Unit,
    onSendGift: (recipientUid: String, recipientName: String, gift: AgpsGiftItem) -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Send Gift, 1 = History
    val seats = remember(room) { AgpsPolicy.parseSeats(room) }
    val candidates = remember(seats, room, profile.userId) {
        val list = mutableListOf<Pair<String, String>>()
        if (room.ownerUid.isNotBlank() && room.ownerUid != profile.userId) {
            list.add(room.ownerUid to "${room.ownerName} (Host)")
        }
        seats.filter { it.isOccupied && it.uid != profile.userId && it.uid != room.ownerUid }.forEach { seat ->
            list.add(seat.uid to "#${seat.index + 1} ${seat.name}")
        }
        list.distinctBy { it.first }
    }
    var selectedRecipientUid by remember(candidates, initialRecipientUid) {
        mutableStateOf(
            initialRecipientUid?.takeIf { id -> candidates.any { it.first == id } }
                ?: candidates.firstOrNull()?.first.orEmpty()
        )
    }
    var selectedGift by remember { mutableStateOf(AgpsPolicy.GIFT_CATALOG.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF10193B),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("3D Voice Gifts", style = MaterialTheme.typography.titleLarge, color = GoldBright)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ultra3DChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        selectedTopColor = GoldBright,
                        selectedBottomColor = GoldDeep,
                        selectedLipColor = GoldShadow,
                        label = {
                            Text("Catalog", color = if (activeTab == 0) BgAbyss else TextPrimary, style = MaterialTheme.typography.labelSmall)
                        }
                    )
                    Ultra3DChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        selectedTopColor = DiamondBright,
                        selectedBottomColor = SapphirePrimary,
                        selectedLipColor = BgAbyss,
                        label = {
                            Text("History (${giftsHistory.size})", color = if (activeTab == 1) BgAbyss else TextPrimary, style = MaterialTheme.typography.labelSmall)
                        }
                    )
                }
            }
        },
        text = {
            if (activeTab == 1) {
                if (giftsHistory.isEmpty()) {
                    Text(
                        "No gifts sent in this voice room yet. Be the first to send a Royal Rose!",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(giftsHistory.take(30), key = { it.id.ifBlank { "${it.senderUid}_${it.giftId}_${it.createdAt?.seconds}" } }) { rec ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF182555))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${rec.senderName} -> ${rec.recipientName}", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        "${rec.giftName} • +${rec.receiverReward} ${rec.currency.lowercase()}",
                                        color = GoldBright,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                Text(
                                    text = if (rec.claimed) "Claimed" else "Delivered",
                                    color = if (rec.claimed) EmeraldBright else DiamondBright,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            } else if (!giftsEnabled) {
                Text(
                    "Voice room gifting is currently paused by the Owner.",
                    color = GoldBright,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CoinGlyph(Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${profile.coins}", color = GoldBright, style = MaterialTheme.typography.labelMedium)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DiamondGlyph(Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${profile.diamonds}", color = DiamondBright, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Text("Send To", style = MaterialTheme.typography.labelLarge, color = DiamondBright)
                    if (candidates.isEmpty()) {
                        Text(
                            "Wait for another player or host to join the room to send a gift.",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            candidates.forEach { (uid, label) ->
                                val sel = selectedRecipientUid == uid
                                Ultra3DChip(
                                    selected = sel,
                                    onClick = { selectedRecipientUid = uid },
                                    selectedTopColor = DiamondBright,
                                    selectedBottomColor = SapphirePrimary,
                                    selectedLipColor = BgAbyss,
                                    label = {
                                        Text(
                                            text = label,
                                            color = if (sel) BgAbyss else TextPrimary,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }

                    Text("Choose Gift", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                    AgpsPolicy.GIFT_CATALOG.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { gift ->
                                val isSel = selectedGift.id == gift.id
                                val accent = Color(gift.accentHex)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .shadow(if (isSel) 8.dp else 3.dp, RoundedCornerShape(14.dp))
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isSel) Brush.verticalGradient(listOf(accent.copy(alpha = 0.38f), Color(0xFF172554)))
                                            else Brush.verticalGradient(listOf(Color(0xFF1D2C64), Color(0xFF0E173B)))
                                        )
                                        .border(
                                            width = if (isSel) 1.6.dp else 1.dp,
                                            color = if (isSel) GoldBright else accent.copy(alpha = 0.45f),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable { selectedGift = gift }
                                        .padding(10.dp)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(gift.emoji, fontSize = 26.sp)
                                        Spacer(Modifier.height(4.dp))
                                        Text(gift.name, color = TextPrimary, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                        Text(
                                            text = "${gift.cost} ${if (gift.currency == "DIAMONDS") "Gems" else "Coins"}",
                                            color = if (gift.currency == "DIAMONDS") DiamondBright else GoldBright,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                            if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (activeTab == 0 && giftsEnabled && candidates.isNotEmpty()) {
                val recName = candidates.firstOrNull { it.first == selectedRecipientUid }?.second ?: "Member"
                Dimensional3DButton(
                    text = "Send ${selectedGift.emoji} (${selectedGift.cost})",
                    onClick = {
                        onSendGift(selectedRecipientUid, recName, selectedGift)
                        onDismiss()
                    },
                    height = 46.dp,
                    testTag = "agps_send_gift_confirm"
                )
            } else {
                TextButton(onClick = onDismiss) { Text("Close", color = GoldBright) }
            }
        },
        dismissButton = {
            if (activeTab == 0 && giftsEnabled && candidates.isNotEmpty()) {
                TextButton(onClick = onDismiss) { Text("Close", color = TextSecondary) }
            }
        }
    )
}

@Composable
fun AgpsGamesQuickLauncherDialog(
    onDismiss: () -> Unit,
    onPlayBots: () -> Unit,
    onPlayOnline: () -> Unit,
    onOpenLudoRooms: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF10193B),
        title = {
            Text("Play Ludo From Voice Room", color = GoldBright, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Launch a Ludo match right now. You will return smoothly after or anytime from the AGPS tab.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Dimensional3DButton(
                    text = "Online Matchmaking",
                    onClick = {
                        onDismiss()
                        onPlayOnline()
                    },
                    topColor = EmeraldBright,
                    bottomColor = EmeraldDeep,
                    height = 48.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                Dimensional3DButton(
                    text = "Multiplayer Ludo Rooms",
                    onClick = {
                        onDismiss()
                        onOpenLudoRooms()
                    },
                    topColor = GoldBright,
                    bottomColor = GoldDeep,
                    lipColor = GoldShadow,
                    textColor = BgAbyss,
                    height = 48.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                Dimensional3DButton(
                    text = "Play VS Smart Bots",
                    onClick = {
                        onDismiss()
                        onPlayBots()
                    },
                    topColor = SapphireBright,
                    bottomColor = SapphireDeep,
                    height = 48.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = TextSecondary) }
        }
    )
}

@Composable
fun VoiceRoomReportDialog(
    room: VoiceRoom,
    onDismiss: () -> Unit,
    onSubmitReport: (description: String) -> Unit
) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF10193B),
        title = { Text("Report Room ${room.roomCode}", color = DangerRed) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Flag abusive audio, harassment, or scam behavior directly to the 123 Ludo Owner Moderation Center.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(260) },
                    label = { Text("Describe issue (min 5 chars)") },
                    maxLines = 3,
                    colors = agpsDialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Ultra3DCompactButton(
                text = "Submit Report",
                onClick = {
                    if (note.trim().length >= 5) {
                        onSubmitReport("AGPS Voice Room ${room.roomCode} (${room.roomName}): ${note.trim()}")
                        onDismiss()
                    }
                },
                enabled = note.trim().length >= 5,
                topColor = DangerRed,
                bottomColor = DangerDeep
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}
