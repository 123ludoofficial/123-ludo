package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.model.UserProfile
import com.example.ui.components.Dimensional3DButton
import com.example.ui.components.GoogleG3DCrest
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.BgDeepSapphire
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.SapphireBright
import com.example.ui.theme.SapphireDeep
import com.example.ui.theme.SapphireShadow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.border

@Composable
fun UpgradeAccountDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onUpgradeSuccess: (accountType: String, linkedEmail: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val isLocalOnlyGuest = Firebase.auth.currentUser == null

    var showEmailForm by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = BgDeepSapphire,
        titleContentColor = GoldBright,
        textContentColor = TextPrimary,
        icon = {
            Ultra3DIcon(
                glyph = Ultra3DGlyph.SHIELD,
                accentColor = GoldBright,
                secondaryColor = EmeraldBright,
                modifier = Modifier.size(36.dp)
            )
        },
        title = {
            Text(
                text = "Link Google Account",
                style = MaterialTheme.typography.headlineSmall,
                color = GoldBright,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(4.dp, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.verticalGradient(listOf(Color(0x99073C2E), Color(0x99042119))))
                        .border(1.dp, EmeraldBright.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Ultra3DIcon(
                            glyph = Ultra3DGlyph.LOCK,
                            accentColor = EmeraldBright,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isLocalOnlyGuest) {
                                "Sign in with Google to unlock Online Multiplayer & Ranked Leaderboards while keeping ${profile.coins} Coins, ${profile.diamonds} Gems & Level ${profile.level}."
                            } else {
                                "Keeps ID ${profile.playerCode}, ${profile.coins} Coins, Level ${profile.level}, skins & friends intact."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldBright
                        )
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerRed
                    )
                }

                Button(
                    onClick = {
                        errorMsg = null
                        busy = true
                        linkGuestWithGoogle(
                            context = context,
                            credentialManager = credentialManager,
                            onLinkSuccess = { linkedEmail ->
                                busy = false
                                onUpgradeSuccess("GOOGLE", linkedEmail)
                                onDismiss()
                            },
                            onLinkError = { err ->
                                busy = false
                                errorMsg = err
                            },
                            onCancelled = { busy = false },
                            scope = scope
                        )
                    },
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .shadow(6.dp, RoundedCornerShape(14.dp))
                        .testTag("upgrade_link_google_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = BgAbyss
                    ),
                    border = BorderStroke(1.5.dp, GoldBright)
                ) {
                    if (busy && !showEmailForm) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = BgAbyss, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Linking Google...", color = BgAbyss, style = MaterialTheme.typography.labelLarge)
                    } else {
                        GoogleG3DCrest(modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Link Google Account", color = BgAbyss, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (!isLocalOnlyGuest && !showEmailForm) {
                    Dimensional3DButton(
                        text = "Link Email Account",
                        enabled = !busy,
                        onClick = {
                            errorMsg = null
                            showEmailForm = true
                        },
                        height = 50.dp,
                        topColor = SapphireBright,
                        bottomColor = SapphireDeep,
                        lipColor = SapphireShadow,
                        leadingContent = { Icon(Icons.Filled.Email, contentDescription = null, tint = TextPrimary) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "upgrade_link_email_button"
                    )
                } else if (!isLocalOnlyGuest) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null, tint = GoldBright) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = GoldPrimary.copy(alpha = 0.45f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upgrade_email_input")
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Create Password (6+ chars)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = GoldBright) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = GoldPrimary.copy(alpha = 0.45f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upgrade_password_input")
                    )
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = { Text("Confirm Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = GoldBright) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = GoldPrimary.copy(alpha = 0.45f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upgrade_confirm_password_input")
                    )
                    Dimensional3DButton(
                        text = if (busy) "Linking Email..." else "Save & Link Email",
                        enabled = !busy,
                        onClick = {
                            errorMsg = null
                            if (password != confirmPassword) {
                                errorMsg = "Passwords do not match."
                                return@Dimensional3DButton
                            }
                            busy = true
                            linkGuestWithEmail(
                                email = email,
                                password = password,
                                onLinkSuccess = { linkedEmail ->
                                    busy = false
                                    onUpgradeSuccess("EMAIL", linkedEmail)
                                    onDismiss()
                                },
                                onLinkError = { err ->
                                    busy = false
                                    errorMsg = err
                                },
                                scope = scope
                            )
                        },
                        height = 48.dp,
                        topColor = SapphireBright,
                        bottomColor = SapphireDeep,
                        lipColor = SapphireShadow,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "upgrade_submit_email_button"
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = { if (!busy) onDismiss() },
                modifier = Modifier.testTag("upgrade_dialog_cancel")
            ) {
                Text("Later", color = TextSecondary)
            }
        }
    )
}
