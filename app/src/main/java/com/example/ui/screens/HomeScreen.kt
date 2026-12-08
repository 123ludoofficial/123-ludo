package com.example.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AnnouncementEntry
import com.example.model.UserProfile
import com.example.ui.components.CurrencyPill
import com.example.ui.components.Dimensional3DButton
import com.example.ui.components.GlassCard
import com.example.ui.components.LudoBrandLogo
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.example.ui.components.Ultra3DIconBezel
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.DiamondBright
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldShadow
import com.example.ui.theme.SapphireBright
import com.example.ui.theme.SapphireDeep
import com.example.ui.theme.SapphireShadow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    profile: UserProfile,
    unreadNotifications: Int,
    onProfileClick: () -> Unit,
    onCoinWalletClick: () -> Unit,
    onDiamondWalletClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onOnlineGameClick: () -> Unit,
    onPlayWithBotClick: () -> Unit,
    onDailyRewardsClick: () -> Unit,
    onLuckyWheelClick: () -> Unit,
    onEventsClick: () -> Unit,
    onShopClick: () -> Unit,
    onFriendsClick: () -> Unit,
    onRoomsHubClick: () -> Unit = {},
    activeAnnouncement: AnnouncementEntry? = null,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val compactPhone = maxHeight < 680.dp
        val logoWidth = if (compactPhone) 232.dp else 276.dp
        val logoHeight = if (compactPhone) 168.dp else 204.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Unified Top Bar matching reference: Avatar + LV badge + ID on left; Coin & Diamond pills + Bell + Gear on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onProfileClick)
                    .padding(horizontal = 2.dp)
                    .testTag("home_profile_card")
            ) {
                PlayerAvatarBadge(
                    avatarIndex = profile.avatarIndex,
                    frameId = profile.frameId,
                    level = profile.level,
                    size = 50.dp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 88.dp)
                )
                Text(
                    text = "ID: ${profile.playerCode}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = TextSecondary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                CurrencyPill(
                    amount = profile.coins,
                    isDiamond = false,
                    onAddClick = onCoinWalletClick,
                    testTag = "top_coin_pill"
                )
                CurrencyPill(
                    amount = profile.diamonds,
                    isDiamond = true,
                    onAddClick = onDiamondWalletClick,
                    testTag = "top_diamond_pill"
                )
                Box {
                    Ultra3DIconBezel(
                        glyph = Ultra3DGlyph.BELL,
                        contentDescription = "Notifications",
                        onClick = onNotificationsClick,
                        size = 42.dp,
                        iconSize = 20.dp,
                        isCircle = false,
                        accentColor = GoldBright,
                        testTag = "notifications_button"
                    )
                    if (unreadNotifications > 0) {
                        Badge(
                            modifier = Modifier.align(Alignment.TopEnd)
                        ) {
                            Text(unreadNotifications.toString())
                        }
                    }
                }
                Ultra3DIconBezel(
                    glyph = Ultra3DGlyph.SETTINGS,
                    contentDescription = "Settings",
                    onClick = onSettingsClick,
                    size = 42.dp,
                    iconSize = 20.dp,
                    isCircle = false,
                    accentColor = TextPrimary,
                    testTag = "settings_button"
                )
            }
        }

        // Animated 123 LUDO PAKISTAN Brand Emblem scaled cleanly for Android phone heights
        LudoBrandLogo(
            width = logoWidth,
            height = logoHeight,
            modifier = Modifier.padding(vertical = if (compactPhone) 2.dp else 4.dp)
        )

        if (activeAnnouncement != null && activeAnnouncement.active) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                cornerRadius = 14.dp,
                borderColor = if (activeAnnouncement.priority == "MAINTENANCE") Color(0xFFF59E0B) else GoldBright,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = activeAnnouncement.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = GoldBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeAnnouncement.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Primary Mode Hero Cards (Exact Square-ish Side-by-Side Reference Layout)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HeroModeCard(
                title = "ONLINE\nGAME",
                glyph = Ultra3DGlyph.GLOBE,
                topColor = Color(0xFF0E7C5B),
                bottomColor = EmeraldDeep,
                lipColor = Color(0xFF023E2B),
                borderGradient = listOf(GoldBright, GoldPrimary, GoldBright),
                iconTint = GoldBright,
                titleColor = GoldBright,
                onClick = onOnlineGameClick,
                testTag = "online_game_button",
                modifier = Modifier.weight(1f)
            )
            HeroModeCard(
                title = "PLAY\nWITH BOT",
                glyph = Ultra3DGlyph.BOT,
                topColor = Color(0xFF1F4AB8),
                bottomColor = SapphireDeep,
                lipColor = SapphireShadow,
                borderGradient = listOf(DiamondBright, SapphireBright, DiamondBright),
                iconTint = DiamondBright,
                titleColor = DiamondBright,
                onClick = onPlayWithBotClick,
                testTag = "play_with_bot_button",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(10.dp))

        Dimensional3DButton(
            text = "MULTIPLAYER ROOMS • CREATE & JOIN",
            onClick = onRoomsHubClick,
            topColor = GoldPrimary,
            bottomColor = Color(0xFFB57C14),
            lipColor = Color(0xFF7A4B06),
            textColor = BgAbyss,
            height = 46.dp,
            leadingContent = {
                Ultra3DIcon(glyph = Ultra3DGlyph.ROOM, accentColor = BgAbyss, modifier = Modifier.size(21.dp))
            },
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .padding(horizontal = 4.dp),
            testTag = "home_rooms_hub_button"
        )

        Spacer(Modifier.height(10.dp))

        // Frosted Glass Feature Dock (Daily Rewards, Lucky Wheel, Events, Shop, Friends)
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .padding(horizontal = 2.dp),
            cornerRadius = 22.dp,
            borderColor = Color(0x55FFFFFF),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LobbyDockItem(
                    glyph = Ultra3DGlyph.GIFT,
                    label = "Daily\nRewards",
                    tint = DiamondBright,
                    onClick = onDailyRewardsClick,
                    testTag = "dock_daily_rewards"
                )
                LobbyDockItem(
                    glyph = Ultra3DGlyph.WHEEL,
                    label = "Lucky\nWheel",
                    tint = GoldBright,
                    onClick = onLuckyWheelClick,
                    testTag = "dock_lucky_wheel"
                )
                LobbyDockItem(
                    glyph = Ultra3DGlyph.EVENTS,
                    label = "Events",
                    tint = DiamondBright,
                    onClick = onEventsClick,
                    testTag = "dock_events"
                )
                LobbyDockItem(
                    glyph = Ultra3DGlyph.STORE,
                    label = "Shop",
                    tint = GoldPrimary,
                    onClick = onShopClick,
                    testTag = "dock_shop"
                )
                LobbyDockItem(
                    glyph = Ultra3DGlyph.SOCIAL,
                    label = "Friends",
                    tint = EmeraldBright,
                    onClick = onFriendsClick,
                    testTag = "dock_friends"
                )
            }
        }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun HeroModeCard(
    title: String,
    glyph: Ultra3DGlyph,
    topColor: Color,
    bottomColor: Color,
    lipColor: Color,
    borderGradient: List<Color>,
    iconTint: Color,
    titleColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(22.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val bottomLip by animateDpAsState(
        targetValue = if (pressed) 1.dp else 5.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 450f),
        label = "hero_lip"
    )
    val topPress by animateDpAsState(
        targetValue = if (pressed) 4.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 450f),
        label = "hero_top"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "hero_scale"
    )

    Box(
        modifier = modifier
            .aspectRatio(0.95f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                cameraDistance = 14f * density
                rotationX = if (pressed) 5f else 0f
            }
            .shadow(if (pressed) 6.dp else 16.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(lipColor)
            .padding(top = topPress, bottom = bottomLip)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(
                width = 2.2.dp,
                brush = Brush.linearGradient(borderGradient),
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = GoldBright),
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        // Specular gloss upper-half reflection overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.28f), Color.Transparent)
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .shadow(10.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.16f), Color(0x6604101C))))
                    .border(1.4.dp, iconTint.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Ultra3DIcon(
                    glyph = glyph,
                    accentColor = iconTint,
                    modifier = Modifier.size(44.dp),
                    animated = true
                )
            }
            Spacer(Modifier.height(10.dp))
            Box {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 23.sp
                    ),
                    color = Color(0x88000000),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 23.sp
                    ),
                    color = titleColor,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun LobbyDockItem(
    glyph: Ultra3DGlyph,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 460f),
        label = "dock_scale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                cameraDistance = 10f * density
                rotationX = if (pressed) 7f else 0f
            }
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = tint),
                onClick = onClick
            )
            .testTag(testTag)
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .shadow(7.dp, RoundedCornerShape(12.dp), ambientColor = Color.Black, spotColor = Color.Black)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF040D17))
                .padding(bottom = 2.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(tint.copy(alpha = 0.34f), Color(0xFF0A1D33))
                    )
                )
                .border(1.2.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.65f), tint.copy(alpha = 0.55f))), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Ultra3DIcon(
                glyph = glyph,
                accentColor = tint,
                modifier = Modifier.size(25.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
            color = TextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}
