package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.RoomSecurityPolicy
import com.example.model.RoomChatMessage
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.BgDeepSapphire
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.SapphireBright
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun RoomChatDialog(
    roomCode: String,
    currentUserId: String,
    messages: List<RoomChatMessage>,
    mutedUids: Set<String>,
    onSendMessage: (text: String, messageType: String) -> Unit,
    onToggleMute: (targetUid: String) -> Unit,
    onReportMessage: (msg: RoomChatMessage) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    var reportTarget by remember { mutableStateOf<RoomChatMessage?>(null) }
    val visibleMessages = remember(messages, mutedUids) {
        messages.filter { it.senderUid == currentUserId || it.senderUid !in mutedUids }
    }
    val listState = rememberLazyListState()

    LaunchedEffect(visibleMessages.size) {
        if (visibleMessages.isNotEmpty()) {
            listState.animateScrollToItem(visibleMessages.lastIndex)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 460.dp)
                .fillMaxHeight(0.78f),
            borderColor = GoldPrimary,
            contentPadding = PaddingValues(14.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Room Chat • $roomCode",
                            style = MaterialTheme.typography.titleLarge,
                            color = GoldBright
                        )
                        Text(
                            text = if (mutedUids.isEmpty()) "Live encrypted lobby chat"
                            else "${mutedUids.size} player(s) muted",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Ultra3DIconBezel(
                        glyph = Ultra3DGlyph.CLOSE,
                        contentDescription = "Close Chat",
                        onClick = onDismiss,
                        size = 38.dp,
                        iconSize = 18.dp,
                        testTag = "room_chat_close"
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Quick Reactions (Emoji)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("🔥", "👏", "🎲", "😎", "👑").forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .shadow(4.dp, RoundedCornerShape(50), ambientColor = Color.Black, spotColor = Color.Black)
                                .clip(RoundedCornerShape(50))
                                .background(Brush.verticalGradient(listOf(Color(0xFF153657), Color(0xFF0A1D30))))
                                .border(1.1.dp, GoldPrimary.copy(alpha = 0.52f), RoundedCornerShape(50))
                                .clickable { onSendMessage(emoji, "EMOJI") }
                                .testTag("room_chat_emoji_$emoji"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(emoji, fontSize = 18.sp)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Quick Chat Presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Salam!", "Good Luck!", "Nice Roll!", "Hurry Up!", "GG!").forEach { phrase ->
                        Box(
                            modifier = Modifier
                                .shadow(3.dp, RoundedCornerShape(12.dp), ambientColor = Color.Black, spotColor = Color.Black)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.verticalGradient(listOf(Color(0xFF163B5E), Color(0xFF0A1F36))))
                                .border(1.1.dp, SapphireBright.copy(alpha = 0.52f), RoundedCornerShape(12.dp))
                                .clickable { onSendMessage(phrase, "QUICK") }
                                .testTag("room_chat_quick_${phrase.lowercase().replace(" ", "_")}")
                        ) {
                            Text(
                                text = phrase,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = SapphireBright,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Messages Feed
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x88051221))
                        .border(1.dp, GoldPrimary.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                        .padding(10.dp)
                ) {
                    if (visibleMessages.isEmpty()) {
                        Text(
                            text = "No messages yet. Say Salam or tap a quick reaction!",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(visibleMessages, key = { it.id.ifBlank { "${it.senderUid}_${it.text}_${it.hashCode()}" } }) { msg ->
                                val isMine = msg.senderUid == currentUserId
                                ChatBubbleRow(
                                    msg = msg,
                                    isMine = isMine,
                                    onMuteClick = { onToggleMute(msg.senderUid) },
                                    onReportClick = { reportTarget = msg }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Message Input Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= RoomSecurityPolicy.MAX_CHAT_LENGTH) draft = it },
                        placeholder = { Text("Type message...") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = GoldPrimary.copy(alpha = 0.4f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("room_chat_input")
                    )
                    Ultra3DIconBezel(
                        glyph = Ultra3DGlyph.SEND,
                        contentDescription = "Send Chat",
                        enabled = draft.isNotBlank(),
                        onClick = {
                            if (draft.isNotBlank()) {
                                onSendMessage(draft, "TEXT")
                                draft = ""
                            }
                        },
                        size = 48.dp,
                        iconSize = 21.dp,
                        topColor = if (draft.isNotBlank()) EmeraldBright else Color(0xFF1A2D42),
                        bottomColor = if (draft.isNotBlank()) EmeraldDeep else Color(0xFF0E1B2A),
                        lipColor = if (draft.isNotBlank()) Color(0xFF023E2B) else Color(0xFF060E18),
                        accentColor = if (draft.isNotBlank()) Color.White else TextSecondary,
                        borderColor = if (draft.isNotBlank()) GoldBright.copy(alpha = 0.7f) else Color(0x33FFFFFF),
                        testTag = "room_chat_send_button"
                    )
                }
            }
        }
    }

    val pendingReport = reportTarget
    if (pendingReport != null) {
        AlertDialog(
            onDismissRequest = { reportTarget = null },
            containerColor = BgDeepSapphire,
            title = { Text("Report Chat Message", color = GoldBright) },
            text = {
                Text(
                    "Report ${pendingReport.senderName} (${pendingReport.senderPlayerCode}) for abusive chat to Owner Moderation?",
                    color = TextPrimary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onReportMessage(pendingReport)
                    reportTarget = null
                }) {
                    Text("Report", color = DangerRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { reportTarget = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ChatBubbleRow(
    msg: RoomChatMessage,
    isMine: Boolean,
    onMuteClick: () -> Unit,
    onReportClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isMine) {
            PlayerAvatarBadge(avatarIndex = msg.senderAvatarIndex, size = 30.dp)
            Spacer(Modifier.width(6.dp))
        }
        Box(
            modifier = Modifier
                .widthIn(max = 260.dp)
                .shadow(4.dp, RoundedCornerShape(12.dp), ambientColor = Color.Black, spotColor = Color.Black)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (isMine) Brush.verticalGradient(listOf(EmeraldPrimary.copy(alpha = 0.78f), EmeraldDeep.copy(alpha = 0.86f)))
                    else Brush.verticalGradient(listOf(Color(0xDD153350), Color(0xDD0A1D31)))
                )
                .border(
                    1.1.dp,
                    if (isMine) EmeraldBright.copy(alpha = 0.55f) else GoldPrimary.copy(alpha = 0.35f),
                    RoundedCornerShape(12.dp)
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isMine) "You" else msg.senderName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isMine) EmeraldBright else GoldBright
                    )
                    if (!isMine) {
                        Ultra3DIcon(
                            glyph = Ultra3DGlyph.SOUND_OFF,
                            accentColor = TextSecondary,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable(onClick = onMuteClick)
                        )
                        Ultra3DIcon(
                            glyph = Ultra3DGlyph.FLAG,
                            accentColor = DangerRed,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable(onClick = onReportClick)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = msg.text,
                    style = if (msg.messageType == "EMOJI") {
                        MaterialTheme.typography.headlineSmall
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = TextPrimary
                )
            }
        }
    }
}
