package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.RoomSecurityPolicy
import com.example.model.RoomRuleVariant
import com.example.model.UserProfile
import com.example.ui.components.CoinGlyph
import com.example.ui.components.Ultra3DChip
import com.example.ui.components.Ultra3DCompactButton
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.example.ui.components.Ultra3DSwitch
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.BgDeepSapphire
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldShadow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateOrEditRoomDialog(
    profile: UserProfile,
    isEditing: Boolean,
    initialRoomName: String = "${profile.displayName.take(18)}'s Room",
    initialVisibility: String = "PUBLIC",
    initialMaxPlayers: Int = 4,
    initialEntryStake: Int = 500,
    initialRuleVariant: String = "CLASSIC",
    initialTurnDurationSec: Int = 15,
    minAllowedPlayers: Int = 2,
    onDismiss: () -> Unit,
    onConfirm: (
        roomName: String,
        visibility: String,
        password: String?,
        maxPlayers: Int,
        entryStake: Int,
        ruleVariant: String,
        turnDurationSec: Int
    ) -> Unit
) {
    var roomName by remember { mutableStateOf(initialRoomName) }
    var visibility by remember { mutableStateOf(initialVisibility) }
    var requirePassword by remember { mutableStateOf(false) }
    var passwordInput by remember { mutableStateOf("") }
    var showPwd by remember { mutableStateOf(false) }
    var maxPlayers by remember { mutableIntStateOf(initialMaxPlayers) }
    var entryStake by remember { mutableIntStateOf(initialEntryStake) }
    var ruleVariant by remember { mutableStateOf(initialRuleVariant) }
    var turnDurationSec by remember { mutableIntStateOf(initialTurnDurationSec) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgDeepSapphire,
        title = {
            Text(
                text = if (isEditing) "Edit Room Settings" else "Create Multiplayer Room",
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
                    onValueChange = { if (it.length <= 40) roomName = it },
                    label = { Text("Room Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = GoldPrimary.copy(alpha = 0.4f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_room_name_input")
                )

                Text("Visibility", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val isPublic = visibility == "PUBLIC"
                    Ultra3DChip(
                        selected = isPublic,
                        onClick = { visibility = "PUBLIC" },
                        selectedTopColor = EmeraldBright,
                        selectedBottomColor = EmeraldPrimary,
                        selectedLipColor = Color(0xFF024833),
                        leadingIcon = {
                            Ultra3DIcon(
                                glyph = Ultra3DGlyph.GLOBE,
                                accentColor = if (isPublic) BgAbyss else GoldBright,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Public", fontWeight = FontWeight.Bold, color = if (isPublic) BgAbyss else TextPrimary) },
                        modifier = Modifier.testTag("room_vis_public")
                    )
                    Ultra3DChip(
                        selected = !isPublic,
                        onClick = { visibility = "PRIVATE" },
                        selectedTopColor = GoldBright,
                        selectedBottomColor = GoldPrimary,
                        selectedLipColor = GoldShadow,
                        leadingIcon = {
                            Ultra3DIcon(
                                glyph = Ultra3DGlyph.LOCK,
                                accentColor = if (!isPublic) BgAbyss else GoldBright,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Private", fontWeight = FontWeight.Bold, color = if (!isPublic) BgAbyss else TextPrimary) },
                        modifier = Modifier.testTag("room_vis_private")
                    )
                }

                if (!isEditing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Optional Password", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            Text("Salted & hashed; never shared", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Ultra3DSwitch(
                            checked = requirePassword,
                            onCheckedChange = { requirePassword = it },
                            modifier = Modifier.testTag("room_password_switch")
                        )
                    }

                    if (requirePassword) {
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { if (it.length <= RoomSecurityPolicy.MAX_PASSWORD_LENGTH) passwordInput = it },
                            label = { Text("Room Password (4–24 chars)") },
                            singleLine = true,
                            visualTransformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPwd = !showPwd }) {
                                    Ultra3DIcon(
                                        glyph = if (showPwd) Ultra3DGlyph.VISIBILITY_OFF else Ultra3DGlyph.VISIBILITY_ON,
                                        accentColor = GoldBright,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = GoldPrimary.copy(alpha = 0.4f),
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_room_password_input")
                        )
                    }
                }

                Text("Players", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4).forEach { count ->
                        val selected = maxPlayers == count
                        val allowCount = count >= minAllowedPlayers
                        Ultra3DChip(
                            selected = selected,
                            onClick = { if (allowCount) maxPlayers = count },
                            enabled = allowCount,
                            selectedTopColor = EmeraldBright,
                            selectedBottomColor = EmeraldPrimary,
                            selectedLipColor = Color(0xFF024833),
                            label = {
                                Text(
                                    "${count}P",
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) BgAbyss else if (allowCount) TextPrimary else TextSecondary
                                )
                            },
                            modifier = Modifier.testTag("create_room_players_$count")
                        )
                    }
                }

                Text("Game Rules", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoomRuleVariant.entries.forEach { variant ->
                        val selected = ruleVariant == variant.id
                        Ultra3DChip(
                            selected = selected,
                            onClick = { ruleVariant = variant.id },
                            selectedTopColor = GoldBright,
                            selectedBottomColor = GoldPrimary,
                            selectedLipColor = GoldShadow,
                            label = {
                                Text(
                                    variant.label,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) BgAbyss else TextPrimary
                                )
                            },
                            modifier = Modifier.testTag("create_room_rule_${variant.id.lowercase()}")
                        )
                    }
                }
                Text(
                    text = RoomRuleVariant.fromId(ruleVariant).summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )

                Text("Entry Stake", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0, 500, 2500, 10000).forEach { stake ->
                        val selected = entryStake == stake
                        Ultra3DChip(
                            selected = selected,
                            onClick = { entryStake = stake },
                            selectedTopColor = EmeraldBright,
                            selectedBottomColor = EmeraldPrimary,
                            selectedLipColor = Color(0xFF024833),
                            leadingIcon = { CoinGlyph(Modifier.size(14.dp)) },
                            label = {
                                Text(
                                    if (stake == 0) "Free" else "$stake",
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) BgAbyss else TextPrimary
                                )
                            },
                            modifier = Modifier.testTag("create_room_stake_$stake")
                        )
                    }
                }

                Text("Turn Timer", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 15, 20, 30).forEach { sec ->
                        val selected = turnDurationSec == sec
                        Ultra3DChip(
                            selected = selected,
                            onClick = { turnDurationSec = sec },
                            selectedTopColor = GoldBright,
                            selectedBottomColor = GoldPrimary,
                            selectedLipColor = GoldShadow,
                            label = {
                                Text(
                                    "${sec}s",
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) BgAbyss else TextPrimary
                                )
                            },
                            modifier = Modifier.testTag("create_room_timer_$sec")
                        )
                    }
                }

                if (localError != null) {
                    Text(localError!!, style = MaterialTheme.typography.labelSmall, color = DangerRed)
                }
            }
        },
        confirmButton = {
            Ultra3DCompactButton(
                text = if (isEditing) "Save Rules" else "Create Room",
                onClick = {
                    val cleanPwd = if (!isEditing && requirePassword) passwordInput.trim() else null
                    if (cleanPwd != null && cleanPwd.length !in RoomSecurityPolicy.MIN_PASSWORD_LENGTH..RoomSecurityPolicy.MAX_PASSWORD_LENGTH) {
                        localError = "Password must be 4–24 characters."
                        return@Ultra3DCompactButton
                    }
                    if (profile.coins < entryStake) {
                        localError = "Need $entryStake Coins to enter this room."
                        return@Ultra3DCompactButton
                    }
                    localError = null
                    onConfirm(
                        roomName,
                        visibility,
                        cleanPwd,
                        maxPlayers,
                        entryStake,
                        ruleVariant,
                        turnDurationSec
                    )
                },
                leadingGlyph = Ultra3DGlyph.CHECK,
                modifier = Modifier
                    .width(136.dp)
                    .testTag("create_room_confirm_button")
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
fun RoomPasswordPromptDialog(
    roomCode: String,
    roomName: String,
    onDismiss: () -> Unit,
    onSubmitPassword: (String) -> Unit
) {
    var pwd by remember { mutableStateOf("") }
    var showPwd by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgDeepSapphire,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ultra3DIcon(Ultra3DGlyph.LOCK, accentColor = GoldBright, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text("Enter Room Password", color = GoldBright)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "$roomName ($roomCode) is password-protected.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { if (it.length <= RoomSecurityPolicy.MAX_PASSWORD_LENGTH) pwd = it },
                    label = { Text("Room Password") },
                    singleLine = true,
                    visualTransformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPwd = !showPwd }) {
                            Ultra3DIcon(
                                glyph = if (showPwd) Ultra3DGlyph.VISIBILITY_OFF else Ultra3DGlyph.VISIBILITY_ON,
                                accentColor = GoldBright,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = GoldPrimary.copy(alpha = 0.4f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .testTag("join_room_password_input")
                )
            }
        },
        confirmButton = {
            Ultra3DCompactButton(
                text = "Unlock & Join",
                enabled = pwd.isNotBlank(),
                onClick = { onSubmitPassword(pwd.trim()) },
                leadingGlyph = Ultra3DGlyph.UNLOCK,
                modifier = Modifier
                    .width(138.dp)
                    .testTag("join_room_password_confirm")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
