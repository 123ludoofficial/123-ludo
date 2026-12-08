package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.credentials.CredentialManager
import com.example.BuildConfig
import com.example.ui.components.CoinGlyph
import com.example.ui.components.DiamondGlyph
import com.example.ui.components.Dimensional3DButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GoogleG3DCrest
import com.example.ui.components.LudoBrandLogo
import com.example.ui.components.RoyalBackdrop
import com.example.ui.components.Ultra3DCompactButton
import com.example.ui.components.Ultra3DDialogContainer
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.example.ui.components.Ultra3DIconBezel
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.BgDeepSapphire
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldShadow
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.SapphireBright
import com.example.ui.theme.SapphireDeep
import com.example.ui.theme.SapphireShadow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.ripple
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onLocalGuestSuccess: (localGuestUid: String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var loadingLabel by remember { mutableStateOf("Signing In...") }
    var loadingAction by remember { mutableStateOf<String?>(null) }
    var lastFailedAction by remember { mutableStateOf<String?>(null) }
    var isCheckingSession by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showExistingLoginDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isCheckingSession = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isCheckingSession = false
            },
            scope = scope
        )
    }

    val startGoogleLogin: () -> Unit = {
        errorMessage = null
        lastFailedAction = null
        loadingAction = "GOOGLE"
        loadingLabel = "Signing In with Google..."
        isLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                loadingAction = null
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                loadingAction = null
                lastFailedAction = "GOOGLE"
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
                loadingAction = null
            }
        )
    }

    val startGuestLogin: () -> Unit = {
        errorMessage = null
        lastFailedAction = null
        loadingAction = "GUEST"
        loadingLabel = "Entering Guest Arena..."
        isLoading = true
        signInAsGuest(
            context = context,
            onFirebaseAuthSuccess = {
                errorMessage = null
                lastFailedAction = null
                isLoading = false
                loadingAction = null
                onAuthSuccess()
            },
            onLocalGuestFallback = { localGuestUid ->
                errorMessage = null
                lastFailedAction = null
                isLoading = false
                loadingAction = null
                onLocalGuestSuccess(localGuestUid)
            },
            scope = scope
        )
    }

    RoyalBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Spacer(Modifier.height(14.dp))

                // Main Classic Branding: 123 LUDO PAKISTAN Emblem + Royal Arena Title
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LudoBrandLogo()
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Royal 3D Multiplayer Board Arena",
                        style = MaterialTheme.typography.titleMedium.copy(
                            letterSpacing = 0.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = GoldBright,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .width(140.dp)
                            .height(1.5.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, GoldPrimary.copy(alpha = 0.85f), Color.Transparent)
                                )
                            )
                    )
                }

                Spacer(Modifier.height(20.dp))

                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp),
                    cornerRadius = 22.dp,
                    borderColor = GoldPrimary.copy(alpha = 0.58f),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Enter the Royal Arena",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(16.dp))

                        // Starter Welcome Bonus Showcase
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0x66063427), Color(0x660A2542))
                                    )
                                )
                                .border(
                                    1.dp,
                                    GoldPrimary.copy(alpha = 0.38f),
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CoinGlyph(Modifier.size(22.dp))
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = "5,000 Coins",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = GoldBright
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(20.dp)
                                    .background(GoldPrimary.copy(alpha = 0.35f))
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                DiamondGlyph(Modifier.size(22.dp))
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = "50 Gems",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFF7DD3FC)
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AuthFeatureChip(
                                glyph = Ultra3DGlyph.SOCIAL,
                                label = "Online Rooms",
                                tint = EmeraldBright,
                                modifier = Modifier.weight(1f)
                            )
                            AuthFeatureChip(
                                glyph = Ultra3DGlyph.BOT,
                                label = "Smart Bots",
                                tint = SapphireBright,
                                modifier = Modifier.weight(1f)
                            )
                            AuthFeatureChip(
                                glyph = Ultra3DGlyph.TROPHY,
                                label = "PK Rank",
                                tint = GoldPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(Modifier.height(20.dp))

                        if (errorMessage != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x33EF4444))
                                    .border(1.dp, DangerRed.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = errorMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DangerRed,
                                    textAlign = TextAlign.Center
                                )
                                if (lastFailedAction != null) {
                                    TextButton(
                                        onClick = {
                                            if (lastFailedAction == "GUEST") startGuestLogin()
                                            else startGoogleLogin()
                                        },
                                        modifier = Modifier.testTag("auth_retry_button")
                                    ) {
                                        Text("Retry", color = GoldBright, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // 1. Continue with Google (3D Porcelain/Pearl White Keycap + 3D Google Crest)
                        run {
                            val googleEnabled = !isLoading && !isCheckingSession
                            val gInteract = remember { MutableInteractionSource() }
                            val gPressed by gInteract.collectIsPressedAsState()
                            val gOffset by animateDpAsState(
                                targetValue = if (gPressed && googleEnabled) 3.dp else 0.dp,
                                animationSpec = spring(dampingRatio = 0.62f, stiffness = 500f),
                                label = "g_btn_press"
                            )
                            val gScale by animateFloatAsState(
                                targetValue = if (gPressed && googleEnabled) 0.975f else 1f,
                                animationSpec = spring(dampingRatio = 0.65f, stiffness = 460f),
                                label = "g_btn_scale"
                            )
                            val gAlpha = if (googleEnabled) 1f else 0.6f
                            val gShape = RoundedCornerShape(16.dp)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .graphicsLayer {
                                        scaleX = gScale
                                        scaleY = gScale
                                        cameraDistance = 14f * density
                                        rotationX = if (gPressed && googleEnabled) 4f else 0f
                                    }
                                    .testTag("google_sign_in_button")
                                    .shadow(if (gPressed) 3.dp else 10.dp, gShape, ambientColor = Color.Black, spotColor = Color.Black)
                                    .clip(gShape)
                                    .clickable(
                                        enabled = googleEnabled,
                                        interactionSource = gInteract,
                                        indication = ripple(color = GoldPrimary),
                                        onClick = startGoogleLogin
                                    )
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .align(Alignment.BottomCenter)
                                        .clip(gShape)
                                        .background(Color(0xFFB3C0CF).copy(alpha = gAlpha))
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .offset(y = gOffset)
                                        .clip(gShape)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.White.copy(alpha = gAlpha), Color(0xFFF3F6FA).copy(alpha = gAlpha), Color(0xFFE3EAF2).copy(alpha = gAlpha))
                                            )
                                        )
                                        .border(1.5.dp, GoldBright.copy(alpha = gAlpha), gShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(22.dp)
                                            .align(Alignment.TopCenter)
                                            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.72f * gAlpha), Color.Transparent)))
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        if (isCheckingSession || (isLoading && loadingAction == "GOOGLE")) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(22.dp),
                                                color = BgAbyss,
                                                strokeWidth = 2.4.dp
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                text = if (isCheckingSession) "Restoring Session..." else loadingLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = BgAbyss
                                            )
                                        } else {
                                            GoogleG3DCrest(modifier = Modifier.size(24.dp))
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                text = "Continue with Google",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = BgAbyss
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(11.dp))

                        // 2. Continue as Guest (Instant Play, no email or password)
                        Dimensional3DButton(
                            text = if (isLoading && loadingAction == "GUEST") loadingLabel else "Continue as Guest",
                            enabled = !isLoading && !isCheckingSession,
                            onClick = startGuestLogin,
                            height = 52.dp,
                            topColor = EmeraldPrimary,
                            bottomColor = EmeraldDeep,
                            lipColor = EmeraldShadow,
                            leadingContent = {
                                if (isLoading && loadingAction == "GUEST") {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = TextPrimary,
                                        strokeWidth = 2.2.dp
                                    )
                                } else {
                                    Ultra3DIcon(
                                        glyph = Ultra3DGlyph.PROFILE,
                                        accentColor = TextPrimary,
                                        secondaryColor = GoldBright,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "guest_sign_in_button"
                        )

                        Spacer(Modifier.height(11.dp))

                        // 3. Login with Existing Account (Email/Password or Google)
                        Dimensional3DButton(
                            text = "Login with Existing Account",
                            enabled = !isLoading && !isCheckingSession,
                            onClick = {
                                errorMessage = null
                                showExistingLoginDialog = true
                            },
                            height = 52.dp,
                            topColor = SapphireBright,
                            bottomColor = SapphireDeep,
                            lipColor = SapphireShadow,
                            leadingContent = {
                                Ultra3DIcon(
                                    glyph = Ultra3DGlyph.LOCK,
                                    accentColor = GoldBright,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "existing_account_login_button"
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
            }

            // Subtle, Royal 3D "?" Help & Fair Play Button in Top-Right Corner
            Ultra3DIconBezel(
                glyph = Ultra3DGlyph.HELP,
                contentDescription = "Arena Guide & Fair Play Info",
                onClick = { showInfoDialog = true },
                size = 40.dp,
                iconSize = 20.dp,
                accentColor = GoldBright,
                testTag = "auth_help_button",
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 16.dp)
            )
        }
    }

    if (showInfoDialog) {
        AuthInfoModal(
            onDismiss = { showInfoDialog = false }
        )
    }

    if (showExistingLoginDialog) {
        ExistingAccountLoginDialog(
            onDismiss = { showExistingLoginDialog = false },
            onLoginSuccess = {
                showExistingLoginDialog = false
                onAuthSuccess()
            },
            onUseGoogleInstead = {
                showExistingLoginDialog = false
                startGoogleLogin()
            }
        )
    }
}

@Composable
private fun AuthInfoModal(
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                cornerRadius = 22.dp,
                borderColor = GoldPrimary.copy(alpha = 0.72f),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Royal Arena Guide",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = GoldBright
                            )
                            Text(
                                text = "123 LUDO PAKISTAN",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                                color = EmeraldBright
                            )
                        }
                        Ultra3DIconBezel(
                            glyph = Ultra3DGlyph.CLOSE,
                            contentDescription = "Close Guide",
                            onClick = onDismiss,
                            size = 36.dp,
                            iconSize = 16.dp,
                            accentColor = TextPrimary,
                            testTag = "auth_info_close_button"
                        )
                    }

                    HorizontalDivider(color = GoldPrimary.copy(alpha = 0.28f))

                    AuthInfoRow(
                        glyph = Ultra3DGlyph.PROFILE,
                        tint = EmeraldBright,
                        title = "Accounts & Cloud Sync",
                        body = "Play instantly as a Guest or sign in with Google or an existing account to save your coins & rank. You can link Google or Email anytime in Settings without losing your Player ID or balance."
                    )

                    AuthInfoRow(
                        glyph = Ultra3DGlyph.GIFT,
                        tint = GoldBright,
                        title = "Welcome Starter Bonus",
                        body = "New players receive 5,000 Coins and 50 Gems immediately to join Online Rooms, challenge Smart Bots, and climb PK Rank."
                    )

                    AuthInfoRow(
                        glyph = Ultra3DGlyph.SHIELD,
                        tint = SapphireBright,
                        title = "Fair Play Certified",
                        body = "123 LUDO — PAKISTAN • Fair Play Certified. Public matches use cryptographic random dice, synchronized room turns, and salted encrypted passwords for private rooms."
                    )

                    HorizontalDivider(color = GoldPrimary.copy(alpha = 0.2f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Version v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Ultra3DCompactButton(
                            text = "Close",
                            onClick = onDismiss,
                            outlined = true,
                            textColor = GoldBright,
                            modifier = Modifier.testTag("auth_info_got_it_button")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthInfoRow(
    glyph: Ultra3DGlyph,
    tint: Color,
    title: String,
    body: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(Color(0x990D243C), Color(0x99071422))))
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(tint.copy(alpha = 0.30f), Color(0xFF071524))))
                .border(1.dp, tint.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Ultra3DIcon(glyph = glyph, accentColor = tint, modifier = Modifier.size(19.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun ExistingAccountLoginDialog(
    onDismiss: () -> Unit,
    onLoginSuccess: () -> Unit,
    onUseGoogleInstead: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = BgDeepSapphire,
        titleContentColor = GoldBright,
        textContentColor = TextPrimary,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Existing Account",
                    style = MaterialTheme.typography.headlineSmall,
                    color = GoldBright
                )
                Ultra3DIconBezel(
                    glyph = Ultra3DGlyph.CLOSE,
                    contentDescription = "Close",
                    onClick = { if (!busy) onDismiss() },
                    size = 36.dp,
                    iconSize = 16.dp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (statusMessage != null) {
                    Text(
                        text = statusMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) DangerRed else EmeraldBright
                    )
                }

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
                        .testTag("existing_email_input")
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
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
                        .testTag("existing_password_input")
                )

                TextButton(
                    onClick = {
                        busy = true
                        statusMessage = null
                        sendPasswordReset(
                            email = email,
                            onSuccess = { msg ->
                                busy = false
                                isError = false
                                statusMessage = msg
                            },
                            onError = { err ->
                                busy = false
                                isError = true
                                statusMessage = err
                            },
                            scope = scope
                        )
                    },
                    enabled = !busy,
                    modifier = Modifier
                        .align(Alignment.End)
                        .testTag("forgot_password_button")
                ) {
                    Text("Forgot Password?", color = GoldBright)
                }

                Dimensional3DButton(
                    text = if (busy) "Signing In..." else "Sign In with Email",
                    enabled = !busy,
                    onClick = {
                        busy = true
                        statusMessage = null
                        signInWithEmail(
                            email = email,
                            password = password,
                            onAuthSuccess = {
                                busy = false
                                onLoginSuccess()
                            },
                            onAuthError = { err ->
                                busy = false
                                isError = true
                                statusMessage = err
                            },
                            scope = scope
                        )
                    },
                    height = 48.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "existing_email_submit_button"
                )

                com.example.ui.components.Ultra3DWhiteGoogleButton(
                    text = "Sign In with Saved Google Account",
                    onClick = onUseGoogleInstead,
                    enabled = !busy,
                    height = 46.dp,
                    testTag = "existing_google_login_button",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = { if (!busy) onDismiss() },
                modifier = Modifier.testTag("existing_login_cancel")
            ) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun AuthFeatureChip(
    glyph: Ultra3DGlyph,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .shadow(6.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(tint.copy(alpha = 0.34f), Color(0xFF0A1D33))
                    )
                )
                .border(1.3.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.65f), tint.copy(alpha = 0.55f))), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Ultra3DIcon(glyph = glyph, accentColor = tint, modifier = Modifier.size(23.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = TextPrimary.copy(alpha = 0.88f),
            textAlign = TextAlign.Center
        )
    }
}
