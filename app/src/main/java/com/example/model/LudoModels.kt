package com.example.model

enum class PlayerColor(
    val label: String,
    val seatIndex: Int,
    val startTrackIndex: Int
) {
    RED("Red", 0, 0),
    GREEN("Green", 1, 13),
    YELLOW("Yellow", 2, 26),
    BLUE("Blue", 3, 39);

    companion object {
        fun fromSeat(seatIndex: Int): PlayerColor = entries[seatIndex.coerceIn(0, 3)]
    }
}

enum class BoardSkin(val id: String, val displayName: String) {
    ROYAL_EMERALD("royal_emerald", "Royal Ivory & Gold"),
    OBSIDIAN_GOLD("obsidian_gold", "Obsidian Midnight"),
    LAHORE_JADE("lahore_jade", "Lahore Jade Marble");

    companion object {
        fun fromId(id: String): BoardSkin = entries.firstOrNull { it.id == id } ?: ROYAL_EMERALD
    }
}

enum class DiceSkin(val id: String, val displayName: String) {
    IVORY_GOLD("ivory_gold", "24K Ivory & Gold"),
    EMERALD_CRYSTAL("emerald_crystal", "Emerald Crystal"),
    RUBY_IMPERIAL("ruby_imperial", "Imperial Ruby");

    companion object {
        fun fromId(id: String): DiceSkin = entries.firstOrNull { it.id == id } ?: IVORY_GOLD
    }
}

data class MatchPlayer(
    val seatIndex: Int,
    val color: PlayerColor,
    val uid: String,
    val displayName: String,
    val avatarIndex: Int,
    val isBot: Boolean,
    val isActiveSeat: Boolean = true,
    val capturesMade: Int = 0
)

enum class RoomRuleVariant(
    val id: String,
    val label: String,
    val summary: String
) {
    CLASSIC("CLASSIC", "Classic Royal", "Standard 123 Ludo rules (6 to deploy, safe stars)."),
    FAST_SPAWN("FAST_SPAWN", "Fast Spawn", "Roll a 1 or 6 to deploy a token from Home Base."),
    NO_MERCY("NO_MERCY", "Blitz Arena", "Fast turn timer & aggressive capture rewards.");

    companion object {
        fun fromId(id: String): RoomRuleVariant =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CLASSIC
    }
}

data class MatchConfig(
    val isOnline: Boolean,
    val maxPlayers: Int,
    val entryStake: Int,
    val preferredColor: PlayerColor = PlayerColor.RED,
    val vsComputer: Boolean = true,
    val onlineRoomId: String? = null,
    val roomCode: String? = null,
    val isTestMatch: Boolean = false,
    val ruleVariant: String = "CLASSIC",
    val turnDurationSec: Int = 15
)

enum class TurnPhase {
    WAITING_ROLL,
    ROLLING,
    SELECTING_TOKEN,
    ANIMATING_MOVE,
    GAME_OVER
}

data class BoardEffectEvent(
    val id: Long,
    val row: Float,
    val col: Float,
    val color: PlayerColor,
    val isHomeFinish: Boolean
)

data class LudoGameState(
    val config: MatchConfig,
    val players: List<MatchPlayer>,
    // 4 players x 4 tokens: -1 = in base, 0..50 = outer loop steps, 51..55 = home stretch, 56 = finished center
    val tokensProgress: List<List<Int>> = List(4) { List(4) { -1 } },
    val currentTurnIndex: Int = 0,
    val diceValue: Int = 6,
    val consecutiveSixes: Int = 0,
    val phase: TurnPhase = TurnPhase.WAITING_ROLL,
    val legalTokenIndices: List<Int> = emptyList(),
    val finishingOrder: List<Int> = emptyList(),
    val statusMessage: String = "Tap the dice to roll!",
    val turnSecondsRemaining: Int = 15,
    val activeReactionText: Pair<Int, String>? = null,
    val isWaitingOnlinePlayers: Boolean = false,
    val onlineHostUid: String? = null,
    val activeMovingToken: Pair<Int, Int>? = null,
    val lastEffectEvent: BoardEffectEvent? = null,
    val startingPlayerCount: Int = 2,
    val diceHistory: List<Int> = emptyList(),
    val testDiceOverride: Int? = null
) {
    val currentPlayer: MatchPlayer
        get() = players[currentTurnIndex]

    fun finishedCount(seatIndex: Int): Int =
        tokensProgress.getOrNull(seatIndex)?.count { it == 56 } ?: 0
}
