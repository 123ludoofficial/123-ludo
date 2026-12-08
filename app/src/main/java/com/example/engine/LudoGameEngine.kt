package com.example.engine

import com.example.model.LudoGameState
import com.example.model.MatchPlayer
import com.example.model.PlayerColor

data class MoveOutcome(
    val nextProgress: List<List<Int>>,
    val capturedOpponents: List<Pair<Int, Int>>,
    val bonusTurnGranted: Boolean,
    val finishedTokenNow: Boolean,
    val playerFinishedAll: Boolean,
    val message: String
)

object LudoGameEngine {

    fun legalTokenIndices(progressList: List<Int>, dice: Int, fastSpawn: Boolean = false): List<Int> {
        if (dice !in 1..6) return emptyList()
        return progressList.indices.filter { idx ->
            val p = progressList[idx]
            when {
                p < 0 -> dice == 6 || (fastSpawn && dice == 1)
                p >= 56 -> false
                else -> p + dice <= 56
            }
        }
    }

    fun applyMove(
        state: LudoGameState,
        seatIndex: Int,
        tokenIndex: Int,
        dice: Int
    ): MoveOutcome {
        val currentTokens = state.tokensProgress.map { it.toMutableList() }
        val color = state.players[seatIndex].color
        val oldProgress = currentTokens[seatIndex][tokenIndex]
        val newProgress = if (oldProgress < 0) 0 else (oldProgress + dice).coerceAtMost(56)
        currentTokens[seatIndex][tokenIndex] = newProgress

        val captured = mutableListOf<Pair<Int, Int>>()
        val landedOuterIdx = LudoBoardGeometry.toOuterTrackIndex(color, newProgress)
        if (landedOuterIdx != null && landedOuterIdx !in LudoBoardGeometry.safeOuterIndices) {
            state.players.forEachIndexed { otherSeat, otherPlayer ->
                if (otherSeat != seatIndex && otherPlayer.isActiveSeat) {
                    currentTokens[otherSeat].forEachIndexed { otherTokenIdx, otherProg ->
                        val otherOuterIdx = LudoBoardGeometry.toOuterTrackIndex(otherPlayer.color, otherProg)
                        if (otherOuterIdx == landedOuterIdx) {
                            currentTokens[otherSeat][otherTokenIdx] = -1
                            captured += (otherSeat to otherTokenIdx)
                        }
                    }
                }
            }
        }

        val finishedNow = newProgress == 56
        val playerCompletedAll = currentTokens[seatIndex].all { it == 56 }
        val bonusTurn = !playerCompletedAll && (dice == 6 || captured.isNotEmpty() || finishedNow)

        val playerName = state.players[seatIndex].displayName
        val msg = when {
            playerCompletedAll -> "$playerName finished all 4 tokens!"
            captured.isNotEmpty() -> "$playerName captured an opponent! Bonus roll!"
            finishedNow -> "$playerName reached the Crown! Bonus roll!"
            oldProgress < 0 -> "$playerName deployed a token! Bonus roll!"
            dice == 6 -> "$playerName rolled a 6! Bonus roll!"
            else -> "$playerName moved $dice steps"
        }

        return MoveOutcome(
            nextProgress = currentTokens.map { it.toList() },
            capturedOpponents = captured,
            bonusTurnGranted = bonusTurn,
            finishedTokenNow = finishedNow,
            playerFinishedAll = playerCompletedAll,
            message = msg
        )
    }

    fun nextActiveTurnSeat(
        players: List<MatchPlayer>,
        tokensProgress: List<List<Int>>,
        currentSeat: Int
    ): Int {
        for (offset in 1..4) {
            val candidate = (currentSeat + offset) % 4
            val p = players[candidate]
            if (p.isActiveSeat && tokensProgress[candidate].any { it < 56 }) {
                return candidate
            }
        }
        return currentSeat
    }

    /**
     * Heuristic bot AI that evaluates every legal token move for captures,
     * safe landings, home-stretch entries, base exits, and danger avoidance.
     */
    fun chooseBestBotToken(
        state: LudoGameState,
        seatIndex: Int,
        dice: Int,
        legalIndices: List<Int>
    ): Int {
        if (legalIndices.isEmpty()) return 0
        if (legalIndices.size == 1) return legalIndices.first()

        val color = state.players[seatIndex].color
        return legalIndices.maxByOrNull { tokenIdx ->
            val oldProg = state.tokensProgress[seatIndex][tokenIdx]
            val newProg = if (oldProg < 0) 0 else oldProg + dice
            var score = 0

            // 1. Finishing a token inside the central crown
            if (newProg == 56) score += 160

            // 2. Entering colored home stretch (immune to captures)
            if (oldProg in 0..50 && newProg in 51..55) score += 90

            // 3. Exiting home base on a 6
            if (oldProg < 0 && newProg == 0) score += 72

            // 4. Capturing an opponent token on an unsafe outer square
            val targetOuter = LudoBoardGeometry.toOuterTrackIndex(color, newProg)
            if (targetOuter != null && targetOuter !in LudoBoardGeometry.safeOuterIndices) {
                val hitsOpponent = state.players.any { other ->
                    other.seatIndex != seatIndex && other.isActiveSeat &&
                        state.tokensProgress[other.seatIndex].any { otherP ->
                            LudoBoardGeometry.toOuterTrackIndex(other.color, otherP) == targetOuter
                        }
                }
                if (hitsOpponent) score += 130
            }

            // 5. Landing on a safe star/start cell
            val landingSafe = targetOuter != null && targetOuter in LudoBoardGeometry.safeOuterIndices
            if (landingSafe) score += 52

            // 6. Leaving an unsafe cell when an opponent is 1..6 steps behind
            val oldOuter = LudoBoardGeometry.toOuterTrackIndex(color, oldProg)
            val wasSafe = oldOuter == null || oldOuter in LudoBoardGeometry.safeOuterIndices
            if (!wasSafe && oldOuter != null) {
                val currentlyThreatened = state.players.any { other ->
                    other.seatIndex != seatIndex && other.isActiveSeat &&
                        state.tokensProgress[other.seatIndex].any { otherP ->
                            val oIdx = LudoBoardGeometry.toOuterTrackIndex(other.color, otherP)
                            oIdx != null && ((oldOuter - oIdx + 52) % 52) in 1..6
                        }
                }
                if (currentlyThreatened) score += 45
            }

            // 7. Caution: avoid leaving a safe square directly into an opponent's 1..6 strike zone
            if (wasSafe && !landingSafe && targetOuter != null) {
                val targetThreatened = state.players.any { other ->
                    other.seatIndex != seatIndex && other.isActiveSeat &&
                        state.tokensProgress[other.seatIndex].any { otherP ->
                            val oIdx = LudoBoardGeometry.toOuterTrackIndex(other.color, otherP)
                            oIdx != null && ((targetOuter - oIdx + 52) % 52) in 1..6
                        }
                }
                if (targetThreatened) score -= 24
            }

            // 8. Prefer advancing further tokens toward home
            score += newProg / 3
            score
        } ?: legalIndices.first()
    }
}
