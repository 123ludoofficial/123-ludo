package com.example.data

import com.example.model.DailyRewardDay
import com.example.model.GameEvent
import com.example.model.StoreCategory
import com.example.model.StoreItem
import com.example.model.WheelSlice

object GameCatalog {

    val dailyRewards: List<DailyRewardDay> = listOf(
        DailyRewardDay(1, "Day 1", coins = 500, diamonds = 5),
        DailyRewardDay(2, "Day 2", coins = 1000, diamonds = 10),
        DailyRewardDay(3, "Day 3", coins = 1500, diamonds = 20),
        DailyRewardDay(4, "Day 4", coins = 2500, diamonds = 25),
        DailyRewardDay(5, "Day 5", coins = 4000, diamonds = 35),
        DailyRewardDay(6, "Day 6", coins = 6000, diamonds = 50),
        DailyRewardDay(7, "Royal Chest", coins = 15000, diamonds = 120, isGrandChest = true)
    )

    val wheelSlices: List<WheelSlice> = listOf(
        WheelSlice("500 Coins", coins = 500, accentHex = 0xFF047857),
        WheelSlice("15 Gems", diamonds = 15, accentHex = 0xFF0284C7),
        WheelSlice("2,500 Coins", coins = 2500, accentHex = 0xFFB57C14),
        WheelSlice("50 Gems", diamonds = 50, accentHex = 0xFF1D4ED8),
        WheelSlice("1,000 Coins", coins = 1000, accentHex = 0xFF065F46),
        WheelSlice("Jackpot 10K", coins = 10000, diamonds = 25, accentHex = 0xFFB91C1C),
        WheelSlice("1,500 Coins", coins = 1500, accentHex = 0xFF0E7490),
        WheelSlice("30 Gems", diamonds = 30, accentHex = 0xFF6D28D9)
    )

    val storeItems: List<StoreItem> = listOf(
        // Coins packs (redeemable with earned Diamonds)
        StoreItem(
            id = "coins_5k",
            title = "5,000 Gold Coins",
            subtitle = "Starter Match Stack",
            category = StoreCategory.COINS,
            costDiamonds = 15,
            rewardCoins = 5000
        ),
        StoreItem(
            id = "coins_20k",
            title = "20,000 Gold Coins",
            subtitle = "Lahore High-Roller Vault",
            category = StoreCategory.COINS,
            costDiamonds = 50,
            rewardCoins = 20000
        ),
        StoreItem(
            id = "coins_60k",
            title = "60,000 Gold Coins",
            subtitle = "Royal Pakistan Treasury",
            category = StoreCategory.COINS,
            costDiamonds = 130,
            rewardCoins = 60000
        ),
        // Diamonds packs (redeemable with earned Gold Coins)
        StoreItem(
            id = "gems_25",
            title = "25 Royal Diamonds",
            subtitle = "Quick Gem Exchange",
            category = StoreCategory.DIAMONDS,
            costCoins = 2500,
            rewardDiamonds = 25
        ),
        StoreItem(
            id = "gems_100",
            title = "100 Royal Diamonds",
            subtitle = "VIP Gem Chest",
            category = StoreCategory.DIAMONDS,
            costCoins = 9000,
            rewardDiamonds = 100
        ),
        // 3D Skins & Frames
        StoreItem(
            id = "skin_dice_emerald",
            title = "Emerald Crystal Dice",
            subtitle = "Translucent glowing green 3D die",
            category = StoreCategory.SKINS,
            costDiamonds = 40,
            skinId = "emerald_crystal",
            skinType = "DICE"
        ),
        StoreItem(
            id = "skin_dice_ruby",
            title = "Imperial Ruby Dice",
            subtitle = "Crimson luxury bevels & gold pips",
            category = StoreCategory.SKINS,
            costDiamonds = 60,
            skinId = "ruby_imperial",
            skinType = "DICE"
        ),
        StoreItem(
            id = "skin_board_obsidian",
            title = "Obsidian Midnight Board",
            subtitle = "Dark slate marble & 24K gold grid",
            category = StoreCategory.SKINS,
            costCoins = 8000,
            skinId = "obsidian_gold",
            skinType = "BOARD"
        ),
        StoreItem(
            id = "skin_board_jade",
            title = "Lahore Jade Marble",
            subtitle = "Polished emerald-jade cell finish",
            category = StoreCategory.SKINS,
            costCoins = 6000,
            skinId = "lahore_jade",
            skinType = "BOARD"
        ),
        StoreItem(
            id = "skin_frame_vip",
            title = "Sapphire VIP Frame",
            subtitle = "Luminous royal avatar ring",
            category = StoreCategory.SKINS,
            costDiamonds = 35,
            skinId = "sapphire_vip",
            skinType = "FRAME"
        )
    )

    val liveEvents: List<GameEvent> = listOf(
        GameEvent(
            id = "karachi_cup",
            title = "Karachi Night Cup",
            subtitle = "Win 3 Ludo matches to unlock the Pearl Coast Bonus",
            badge = "LIVE EVENT",
            rewardCoins = 5000,
            rewardDiamonds = 30,
            targetWins = 3
        ),
        GameEvent(
            id = "lahore_league",
            title = "Lahore Royal League",
            subtitle = "Reach 10 wins overall to claim the Mughal Treasury",
            badge = "SEASON 1",
            rewardCoins = 12000,
            rewardDiamonds = 75,
            targetWins = 10
        ),
        GameEvent(
            id = "islamabad_masters",
            title = "Islamabad Masters",
            subtitle = "Capture 15 opponent tokens across matches",
            badge = "CHALLENGE",
            rewardCoins = 7500,
            rewardDiamonds = 45,
            targetWins = 15
        )
    )

    val botNames = listOf("Ahsan PK", "Hira Royal", "Usman King", "Zoya Khan", "Hamza Pro", "Sana Star")
    val avatarTitles = listOf(
        "Shaheen", "Noor", "Sultan", "Maham",
        "Tariq", "Ayesha", "Raza", "Zainab"
    )
}
