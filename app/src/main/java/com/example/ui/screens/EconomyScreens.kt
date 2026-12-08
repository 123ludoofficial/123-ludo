package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameCatalog
import com.example.model.GameEvent
import com.example.model.ManagedGameEvent
import com.example.model.StoreCategory
import com.example.model.StoreItem
import com.example.model.UserProfile
import com.example.model.WalletTransaction
import com.example.ui.components.CoinGlyph
import com.example.ui.components.DiamondGlyph
import com.example.ui.components.Dimensional3DButton
import com.example.ui.components.GlassCard
import com.example.ui.components.Ultra3DChip
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.example.ui.components.Ultra3DIconBezel
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DiamondBright
import com.example.ui.theme.DiamondCyan
import com.example.ui.theme.DiamondDeep
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldShadow
import com.example.ui.theme.SapphireBright
import com.example.ui.theme.SapphireDeep
import com.example.ui.theme.SapphireShadow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun StoreScreen(
    profile: UserProfile,
    onPurchaseOrEquip: (StoreItem) -> Unit,
    onOpenCoinWallet: () -> Unit,
    onOpenDiamondWallet: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val categories = listOf(StoreCategory.COINS, StoreCategory.DIAMONDS, StoreCategory.SKINS)
    val tabTitles = listOf("Coins", "Diamonds", "3D Skins")
    val filtered = GameCatalog.storeItems.filter { it.category == categories[selectedTab] }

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
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Royal Store",
                style = MaterialTheme.typography.headlineMedium,
                color = GoldBright
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Dimensional3DButton(
                    text = "Coin Wallet",
                    onClick = onOpenCoinWallet,
                    height = 34.dp,
                    topColor = GoldPrimary,
                    bottomColor = GoldDeep,
                    textColor = BgAbyss,
                    modifier = Modifier.width(114.dp),
                    testTag = "store_coin_wallet_btn"
                )
                Dimensional3DButton(
                    text = "Gems",
                    onClick = onOpenDiamondWallet,
                    height = 34.dp,
                    topColor = DiamondBright,
                    bottomColor = DiamondDeep,
                    textColor = BgAbyss,
                    modifier = Modifier.width(82.dp),
                    testTag = "store_diamond_wallet_btn"
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .shadow(6.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black, spotColor = Color.Black)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF071625), Color(0xFF0C243D))))
                .border(1.1.dp, GoldPrimary.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabTitles.forEachIndexed { idx, title ->
                val selected = selectedTab == idx
                val glyph = when (idx) {
                    0 -> Ultra3DGlyph.WALLET
                    1 -> Ultra3DGlyph.STAR
                    else -> Ultra3DGlyph.DICE
                }
                Ultra3DChip(
                    selected = selected,
                    onClick = { selectedTab = idx },
                    selectedTopColor = GoldBright,
                    selectedBottomColor = GoldPrimary,
                    selectedLipColor = GoldShadow,
                    leadingIcon = {
                        Ultra3DIcon(
                            glyph = glyph,
                            accentColor = if (selected) BgAbyss else GoldBright,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) BgAbyss else TextPrimary
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("store_tab_$idx")
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 18.dp)
        ) {
            items(filtered.chunked(2), key = { row -> row.joinToString("_") { it.id } }) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { item ->
                        StoreProductGridCard(
                            item = item,
                            profile = profile,
                            onPurchaseOrEquip = { onPurchaseOrEquip(item) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // VIP Crown Showcase Banner matching reference Store panel
            item(key = "vip_showcase_banner") {
                val vipItem = GameCatalog.storeItems.firstOrNull { it.id == "skin_frame_vip" }
                if (vipItem != null) {
                    val vipOwned = vipItem.skinId in profile.unlockedSkins
                    val vipEquipped = vipItem.skinId == profile.frameId
                    GlassCard(
                        borderColor = GoldBright,
                        backgroundBrush = Brush.horizontalGradient(
                            listOf(Color(0xEE182E54), Color(0xEE0B3A2F), Color(0xEE2B2007))
                        ),
                        contentPadding = PaddingValues(14.dp)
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
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .shadow(8.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                                        .clip(CircleShape)
                                        .background(Brush.radialGradient(listOf(Color.White, GoldBright, GoldPrimary, GoldDeep)))
                                        .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Ultra3DIcon(
                                        glyph = Ultra3DGlyph.CROWN,
                                        accentColor = BgAbyss,
                                        modifier = Modifier.size(30.dp),
                                        animated = true
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "VIP CROWN SHOWCASE",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = GoldBright
                                    )
                                    Text(
                                        text = vipItem.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Dimensional3DButton(
                                text = when {
                                    vipEquipped -> "Equipped"
                                    vipOwned -> "Equip"
                                    else -> "${vipItem.costDiamonds} Gems"
                                },
                                enabled = !vipEquipped,
                                onClick = { onPurchaseOrEquip(vipItem) },
                                height = 40.dp,
                                topColor = GoldBright,
                                bottomColor = GoldDeep,
                                lipColor = Color(0xFF6A4504),
                                textColor = BgAbyss,
                                modifier = Modifier.width(108.dp),
                                testTag = "store_vip_banner_btn"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreProductGridCard(
    item: StoreItem,
    profile: UserProfile,
    onPurchaseOrEquip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOwned = item.skinId != null && item.skinId in profile.unlockedSkins
    val isEquipped = item.skinId != null && (
        item.skinId == profile.equippedDiceSkin ||
            item.skinId == profile.equippedBoardSkin ||
            item.skinId == profile.frameId
        )
    val actionText = when {
        isEquipped -> "Equipped"
        isOwned -> "Equip"
        item.costDiamonds > 0 -> "${item.costDiamonds} Gems"
        else -> "${item.costCoins} Coins"
    }

    GlassCard(
        modifier = modifier,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .shadow(7.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.radialGradient(listOf(Color(0xFF144B3D), Color(0xFF08222C), Color(0xFF04101B))))
                    .border(
                        1.3.dp,
                        Brush.verticalGradient(listOf(GoldBright.copy(alpha = 0.7f), GoldPrimary.copy(alpha = 0.35f))),
                        RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (item.category == StoreCategory.DIAMONDS || (item.costCoins > 0 && item.rewardDiamonds > 0)) {
                    DiamondGlyph(Modifier.size(34.dp))
                } else if (item.category == StoreCategory.COINS) {
                    CoinGlyph(Modifier.size(34.dp))
                } else {
                    Ultra3DIcon(
                        glyph = if (item.id.contains("dice", ignoreCase = true)) Ultra3DGlyph.DICE else Ultra3DGlyph.TROPHY,
                        accentColor = GoldBright,
                        modifier = Modifier.size(34.dp),
                        animated = true
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
                color = TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Spacer(Modifier.height(10.dp))
            Dimensional3DButton(
                text = actionText,
                enabled = !isEquipped,
                onClick = onPurchaseOrEquip,
                height = 38.dp,
                topColor = if (isOwned) SapphireBright else EmeraldBright,
                bottomColor = if (isOwned) SapphireDeep else EmeraldDeep,
                lipColor = if (isOwned) SapphireShadow else Color(0xFF024833),
                modifier = Modifier.fillMaxWidth(),
                testTag = "store_buy_${item.id}"
            )
        }
    }
}

@Composable
fun WalletScreen(
    initialTabIsDiamond: Boolean,
    profile: UserProfile,
    transactions: List<WalletTransaction>,
    onBack: () -> Unit,
    onOpenStore: () -> Unit
) {
    var selectedTab by remember(initialTabIsDiamond) { mutableIntStateOf(if (initialTabIsDiamond) 1 else 0) }
    val filterCurrency = if (selectedTab == 0) "COINS" else "DIAMONDS"
    val filteredTx = transactions.filter { it.currency == filterCurrency }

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
                testTag = "wallet_back"
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = if (selectedTab == 0) "Coin Wallet" else "Diamond Wallet",
                style = MaterialTheme.typography.headlineMedium,
                color = GoldBright
            )
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color(0x880B2036),
            contentColor = GoldBright,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .clip(RoundedCornerShape(14.dp))
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Gold Coins") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Diamonds") })
        }

        Spacer(Modifier.height(12.dp))

        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedTab == 0) CoinGlyph(Modifier.size(44.dp)) else DiamondGlyph(Modifier.size(44.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (selectedTab == 0) "Available Gold Coins" else "Available Diamonds",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Text(
                            text = if (selectedTab == 0) "${profile.coins}" else "${profile.diamonds}",
                            style = MaterialTheme.typography.headlineLarge,
                            color = if (selectedTab == 0) GoldBright else DiamondBright
                        )
                    }
                }
                Dimensional3DButton(
                    text = "Store",
                    onClick = onOpenStore,
                    height = 42.dp,
                    modifier = Modifier.width(96.dp),
                    testTag = "wallet_open_store"
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = "Recent Ledger",
            style = MaterialTheme.typography.titleMedium,
            color = GoldBright,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
        )
        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 18.dp)
        ) {
            if (filteredTx.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "No transactions recorded yet. Play a match or claim Daily Rewards!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(filteredTx, key = { it.id.ifBlank { it.title + it.amount } }) { tx ->
                    GlassCard(contentPadding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(tx.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(tx.category.replace('_', ' '), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            Text(
                                text = if (tx.amount >= 0) "+${tx.amount}" else "${tx.amount}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (tx.amount >= 0) EmeraldBright else DangerRed
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DailyRewardsScreen(
    profile: UserProfile,
    todayKey: String,
    onBack: () -> Unit,
    onClaimToday: () -> Unit
) {
    val alreadyClaimedToday = profile.lastDailyClaimDayKey == todayKey
    val currentTargetDay = if (profile.dailyStreakDay >= 7 && !alreadyClaimedToday) 1
    else if (alreadyClaimedToday) profile.dailyStreakDay
    else profile.dailyStreakDay + 1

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
                testTag = "daily_back"
            )
            Spacer(Modifier.width(10.dp))
            Text("7-Day Daily Rewards", style = MaterialTheme.typography.headlineMedium, color = GoldBright)
        }

        Spacer(Modifier.height(10.dp))

        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Mystery Chest Streak: ${profile.dailyStreakDay}/7 Days",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (profile.dailyStreakDay / 7f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50)),
                    color = EmeraldBright,
                    trackColor = Color(0x44000000)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Days 1..6 Grid (3 columns x 2 rows) + Day 7 Large Lucky Chest Banner
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            for (row in 0 until 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (col in 0 until 3) {
                        val reward = GameCatalog.dailyRewards[row * 3 + col]
                        val isClaimed = reward.day <= profile.dailyStreakDay && !(profile.dailyStreakDay == 7 && !alreadyClaimedToday)
                        val isCurrent = reward.day == currentTargetDay && !alreadyClaimedToday
                        DailyRewardTileCard(
                            title = reward.title,
                            coins = reward.coins,
                            diamonds = reward.diamonds,
                            isClaimed = isClaimed,
                            isCurrent = isCurrent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            val day7 = GameCatalog.dailyRewards[6]
            val day7Claimed = profile.dailyStreakDay == 7 && alreadyClaimedToday
            val day7Current = currentTargetDay == 7 && !alreadyClaimedToday
            DailyRewardGrandChestCard(
                title = "DAY 7 • ${day7.title.uppercase()}",
                coins = day7.coins,
                diamonds = day7.diamonds,
                isClaimed = day7Claimed,
                isCurrent = day7Current,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(18.dp))

        Dimensional3DButton(
            text = if (alreadyClaimedToday) "COME BACK TOMORROW" else "CLAIM DAY $currentTargetDay CHEST",
            enabled = !alreadyClaimedToday,
            onClick = onClaimToday,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            testTag = "claim_daily_reward_button"
        )
    }
}

@Composable
private fun DailyRewardTileCard(
    title: String,
    coins: Int,
    diamonds: Int,
    isClaimed: Boolean,
    isCurrent: Boolean,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        borderColor = when {
            isCurrent -> GoldBright
            isClaimed -> EmeraldBright
            else -> GoldPrimary.copy(alpha = 0.30f)
        },
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                color = if (isCurrent) GoldBright else TextPrimary
            )
            Spacer(Modifier.height(6.dp))
            if (isClaimed) {
                Ultra3DIcon(
                    glyph = Ultra3DGlyph.CHECK,
                    accentColor = EmeraldBright,
                    modifier = Modifier.size(30.dp)
                )
            } else {
                Ultra3DIcon(
                    glyph = Ultra3DGlyph.GIFT,
                    accentColor = if (isCurrent) GoldBright else GoldPrimary,
                    modifier = Modifier.size(32.dp),
                    animated = isCurrent
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoinGlyph(Modifier.size(13.dp))
                Spacer(Modifier.width(3.dp))
                Text("$coins", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = GoldBright)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                DiamondGlyph(Modifier.size(13.dp))
                Spacer(Modifier.width(3.dp))
                Text("$diamonds", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = DiamondBright)
            }
        }
    }
}

@Composable
private fun DailyRewardGrandChestCard(
    title: String,
    coins: Int,
    diamonds: Int,
    isClaimed: Boolean,
    isCurrent: Boolean,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        borderColor = if (isCurrent) GoldBright else EmeraldBright.copy(alpha = 0.6f),
        backgroundBrush = Brush.horizontalGradient(listOf(Color(0xEE18304F), Color(0xEE0B3A2C), Color(0xEE2B1F06))),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(8.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color.White, GoldBright, GoldPrimary, GoldDeep)))
                        .border(1.4.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Ultra3DIcon(
                        glyph = if (isClaimed) Ultra3DGlyph.CHECK else Ultra3DGlyph.GIFT,
                        accentColor = BgAbyss,
                        modifier = Modifier.size(28.dp),
                        animated = isCurrent && !isClaimed
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = GoldBright)
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoinGlyph(Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("$coins", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                        Spacer(Modifier.width(10.dp))
                        DiamondGlyph(Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("$diamonds", style = MaterialTheme.typography.labelLarge, color = DiamondBright)
                    }
                }
            }
        }
    }
}

@Composable
fun LuckyWheelScreen(
    profile: UserProfile,
    todayKey: String,
    onBack: () -> Unit,
    onSpinAwarded: (sliceIndex: Int, usedFreeDaily: Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    val rotation = remember { Animatable(0f) }
    var spinning by remember { mutableStateOf(false) }
    var lastResult by remember { mutableStateOf<String?>(null) }
    val freeAvailable = profile.lastWheelSpinDayKey != todayKey
    val slices = GameCatalog.wheelSlices

    fun triggerSpin(useFree: Boolean) {
        if (spinning) return
        if (!useFree && profile.diamonds < 10) return
        spinning = true
        lastResult = null
        val targetSlice = Random.nextInt(slices.size)
        val sliceAngle = 360f / slices.size
        // Top pointer sits at 270 deg in Canvas coordinates
        val desiredMod = (270f - (targetSlice * sliceAngle + sliceAngle / 2f) + 360f) % 360f
        val currentMod = rotation.value % 360f
        val delta = (desiredMod - currentMod + 360f) % 360f + 360f * 5f
        scope.launch {
            rotation.animateTo(
                targetValue = rotation.value + delta,
                animationSpec = tween(durationMillis = 3200, easing = CubicBezierEasing(0.12f, 0.85f, 0.2f, 1f))
            )
            spinning = false
            lastResult = "Won ${slices[targetSlice].label}!"
            onSpinAwarded(targetSlice, useFree)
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
                testTag = "wheel_back"
            )
            Spacer(Modifier.width(10.dp))
            Text("24K Lucky Wheel", style = MaterialTheme.typography.headlineMedium, color = GoldBright)
        }

        Spacer(Modifier.height(10.dp))

        // Wheel & Pointer
        Box(
            modifier = Modifier.size(280.dp),
            contentAlignment = Alignment.Center
        ) {
            // Static 3D base drop shadow & outer pedestal rim
            Canvas(modifier = Modifier.size(268.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension / 2f
                drawCircle(
                    color = Color(0xAA000000),
                    radius = r * 1.02f,
                    center = Offset(center.x, center.y + 10f)
                )
                drawCircle(
                    brush = Brush.verticalGradient(listOf(GoldShadow, Color(0xFF281603))),
                    radius = r,
                    center = Offset(center.x, center.y + 6f)
                )
            }
            Canvas(
                modifier = Modifier
                    .size(260.dp)
                    .graphicsLayer { rotationZ = rotation.value }
            ) {
                val sweep = 360f / slices.size
                val r = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                slices.forEachIndexed { idx, slice ->
                    val baseCol = Color(slice.accentHex)
                    drawArc(
                        brush = Brush.radialGradient(
                            listOf(Color.White.copy(alpha = 0.35f), baseCol, baseCol.copy(alpha = 0.72f)),
                            center = center,
                            radius = r
                        ),
                        startAngle = idx * sweep,
                        sweepAngle = sweep,
                        useCenter = true,
                        topLeft = Offset.Zero,
                        size = size
                    )
                    drawArc(
                        color = GoldBright.copy(alpha = 0.85f),
                        startAngle = idx * sweep,
                        sweepAngle = sweep,
                        useCenter = true,
                        topLeft = Offset.Zero,
                        size = size,
                        style = Stroke(width = 3f)
                    )
                }

                // Specular satin top glaze over wheel segments
                drawCircle(
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.16f), Color.Transparent, Color.Black.copy(alpha = 0.22f))
                    ),
                    radius = r,
                    center = center
                )

                // Outer golden rim & LED bulbs
                drawCircle(
                    brush = Brush.linearGradient(listOf(Color.White, GoldBright, GoldPrimary, GoldDeep)),
                    radius = r,
                    center = center,
                    style = Stroke(width = 16f)
                )
                for (i in 0 until 16) {
                    val ang = Math.toRadians((i * 22.5).toDouble())
                    val bulbPos = Offset(
                        center.x + (r * cos(ang)).toFloat(),
                        center.y + (r * sin(ang)).toFloat()
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            if (i % 2 == 0) listOf(Color.White, DiamondBright, DiamondDeep)
                            else listOf(Color.White, GoldBright, GoldDeep)
                        ),
                        radius = 5.5f,
                        center = bulbPos
                    )
                }
                // Center 3D Metallic Hub
                drawCircle(Color(0x88000000), r * 0.23f, Offset(center.x, center.y + 4f))
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.White, GoldBright, GoldPrimary, GoldDeep),
                        center = Offset(center.x - r * 0.06f, center.y - r * 0.06f)
                    ),
                    radius = r * 0.21f,
                    center = center
                )
                drawCircle(
                    color = GoldShadow,
                    radius = r * 0.21f,
                    center = center,
                    style = Stroke(width = 3f)
                )
            }

            // Sculpted 3D Pointer Jewel
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .size(30.dp)
            ) {
                val ptrShadow = Path().apply {
                    moveTo(0f, 3f)
                    lineTo(size.width, 3f)
                    lineTo(size.width / 2f, size.height + 3f)
                    close()
                }
                drawPath(ptrShadow, Color(0x88000000))
                val ptr = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width / 2f, size.height)
                    close()
                }
                drawPath(ptr, Brush.linearGradient(listOf(Color.White, GoldBright, GoldDeep)))
                drawPath(ptr, color = BgAbyss, style = Stroke(2.2f))
                drawCircle(DiamondBright, 4.5f, Offset(size.width / 2f, size.height * 0.26f))
            }
        }

        Spacer(Modifier.height(12.dp))

        // Prize Legend Grid
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            contentPadding = PaddingValues(12.dp)
        ) {
            Column {
                Text("Prize Segments", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                Spacer(Modifier.height(6.dp))
                slices.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { s ->
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(s.accentHex))
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(s.label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }

        if (lastResult != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = lastResult!!,
                style = MaterialTheme.typography.headlineMedium,
                color = EmeraldBright,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(14.dp))

        Dimensional3DButton(
            text = if (freeAvailable) "SPIN NOW (FREE DAILY)" else "SPIN AGAIN (10 GEMS)",
            enabled = !spinning && (freeAvailable || profile.diamonds >= 10),
            onClick = { triggerSpin(freeAvailable) },
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            testTag = "spin_wheel_button"
        )
    }
}

@Composable
fun EventsScreen(
    profile: UserProfile,
    managedEvents: List<ManagedGameEvent> = emptyList(),
    onBack: () -> Unit,
    onPlayNow: () -> Unit
) {
    val activeManaged = managedEvents.filter { it.active }.map { m ->
        GameEvent(
            id = m.id,
            title = m.title,
            subtitle = m.subtitle,
            badge = m.badge,
            rewardCoins = m.rewardCoins,
            rewardDiamonds = m.rewardDiamonds,
            targetWins = m.targetWins,
            metricType = m.metricType,
            eventType = m.eventType,
            entryStake = m.entryStake,
            startDateLabel = m.startDateLabel,
            endDateLabel = m.endDateLabel,
            participantCount = m.participantCount
        )
    }
    val displayEvents = if (activeManaged.isNotEmpty()) activeManaged + GameCatalog.liveEvents else GameCatalog.liveEvents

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
                testTag = "events_back"
            )
            Spacer(Modifier.width(10.dp))
            Text("Pakistan Events", style = MaterialTheme.typography.headlineMedium, color = GoldBright)
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 18.dp)
        ) {
            items(displayEvents, key = { it.id }) { event ->
                val currentProgress = if (event.metricType == "CAPTURES" || event.id == "islamabad_masters") profile.captures else profile.wins
                val ratio = (currentProgress.toFloat() / event.targetWins.toFloat()).coerceIn(0f, 1f)
                GlassCard {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (event.eventType == "TOURNAMENT") "${event.badge} • TOURNAMENT" else event.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBright,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(EmeraldBright.copy(alpha = 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CoinGlyph(Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("${event.rewardCoins}", style = MaterialTheme.typography.labelSmall, color = GoldBright)
                                Spacer(Modifier.width(8.dp))
                                DiamondGlyph(Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("${event.rewardDiamonds}", style = MaterialTheme.typography.labelSmall, color = DiamondBright)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(event.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text(event.subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        if (event.eventType == "TOURNAMENT" || event.startDateLabel.isNotBlank() || event.entryStake > 0) {
                            Spacer(Modifier.height(4.dp))
                            val metaParts = buildList {
                                if (event.startDateLabel.isNotBlank() || event.endDateLabel.isNotBlank()) {
                                    add("${event.startDateLabel.ifBlank { "Now" }} -> ${event.endDateLabel.ifBlank { "Open" }}")
                                }
                                if (event.entryStake > 0) add("Entry ${event.entryStake} Coins")
                                if (event.participantCount > 0) add("${event.participantCount} Players")
                            }
                            if (metaParts.isNotEmpty()) {
                                Text(
                                    text = metaParts.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldBright
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50)),
                            color = GoldBright,
                            trackColor = Color(0x44000000)
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${currentProgress.coerceAtMost(event.targetWins)} / ${event.targetWins} Completed",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Dimensional3DButton(
                                text = "Play",
                                onClick = onPlayNow,
                                height = 36.dp,
                                modifier = Modifier.width(86.dp),
                                testTag = "event_play_${event.id}"
                            )
                        }
                    }
                }
            }
        }
    }
}
