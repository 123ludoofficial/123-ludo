package com.example

import com.example.engine.LudoBoardGeometry
import com.example.engine.LudoGameEngine
import com.example.model.LudoGameState
import com.example.model.MatchConfig
import com.example.model.MatchPlayer
import com.example.model.PlayerColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LudoGameEngineTest {

    private fun fourPlayers() = PlayerColor.entries.map {
        MatchPlayer(it.seatIndex, it, "u${it.seatIndex}", it.label, 0, isBot = false, isActiveSeat = true)
    }

    @Test
    fun outerTrackHas52UniqueCellsAnd8SafeCells() {
        assertEquals(52, LudoBoardGeometry.outerTrack.size)
        assertEquals(52, LudoBoardGeometry.outerTrack.toSet().size)
        assertEquals(8, LudoBoardGeometry.safeOuterIndices.size)
        LudoBoardGeometry.outerTrack.forEach { (r, c) ->
            assertTrue(r in 0..14 && c in 0..14)
            val inCorner = (r < 6 && c < 6) || (r < 6 && c > 8) || (r > 8 && c < 6) || (r > 8 && c > 8)
            val inCenter = r in 6..8 && c in 6..8
            assertFalse("Track cell ($r,$c) must not overlap base or center", inCorner || inCenter)
        }
    }

    @Test
    fun allFourColorsHaveDistinctHomeStretchesAndValidBoardBounds() {
        val allStretchCells = mutableSetOf<Pair<Int, Int>>()
        PlayerColor.entries.forEach { color ->
            val stretch = LudoBoardGeometry.homeStretchCells(color)
            assertEquals(5, stretch.size)
            stretch.forEach { coord ->
                assertTrue(allStretchCells.add(coord))
            }
            for (prog in -1..56) {
                for (tok in 0..3) {
                    val pt = LudoBoardGeometry.tokenBoardPoint(color, tok, prog)
                    assertTrue(pt.row in 0f..14.5f && pt.col in 0f..14.5f)
                }
            }
            assertNull(LudoBoardGeometry.toOuterTrackIndex(color, -1))
            assertNull(LudoBoardGeometry.toOuterTrackIndex(color, 51))
            assertNull(LudoBoardGeometry.toOuterTrackIndex(color, 56))
        }
        assertEquals(20, allStretchCells.size)
    }

    @Test
    fun homeBaseExitRequiresSixAndGrantsBonusTurn() {
        val state = LudoGameState(
            config = MatchConfig(isOnline = false, maxPlayers = 4, entryStake = 500),
            players = fourPlayers()
        )
        for (dice in 1..5) {
            assertTrue(LudoGameEngine.legalTokenIndices(state.tokensProgress[0], dice).isEmpty())
        }
        assertEquals(listOf(0, 1, 2, 3), LudoGameEngine.legalTokenIndices(state.tokensProgress[0], 6))

        val outcome = LudoGameEngine.applyMove(state, seatIndex = 0, tokenIndex = 0, dice = 6)
        assertEquals(0, outcome.nextProgress[0][0])
        assertTrue(outcome.bonusTurnGranted)
        assertFalse(outcome.playerFinishedAll)
    }

    @Test
    fun exactHomeEntryPreventsOvershootAndDetectsWin() {
        val state = LudoGameState(
            config = MatchConfig(isOnline = false, maxPlayers = 4, entryStake = 500),
            players = fourPlayers(),
            tokensProgress = listOf(
                listOf(56, 56, 56, 54),
                listOf(0, -1, -1, -1),
                listOf(-1, -1, -1, -1),
                listOf(-1, -1, -1, -1)
            )
        )
        // Rolling 3 overshoots 56 -> illegal
        assertTrue(LudoGameEngine.legalTokenIndices(state.tokensProgress[0], 3).isEmpty())
        // Rolling 2 reaches exact 56 -> winning move
        assertEquals(listOf(3), LudoGameEngine.legalTokenIndices(state.tokensProgress[0], 2))

        val winOutcome = LudoGameEngine.applyMove(state, seatIndex = 0, tokenIndex = 3, dice = 2)
        assertEquals(56, winOutcome.nextProgress[0][3])
        assertTrue(winOutcome.finishedTokenNow)
        assertTrue(winOutcome.playerFinishedAll)
        assertFalse(winOutcome.bonusTurnGranted)
    }

    @Test
    fun captureSendsOpponentToHomeBaseExceptOnSafeStars() {
        val safeState = LudoGameState(
            config = MatchConfig(isOnline = false, maxPlayers = 4, entryStake = 500),
            players = fourPlayers(),
            tokensProgress = listOf(
                listOf(12, -1, -1, -1),
                listOf(0, -1, -1, -1),
                listOf(-1, -1, -1, -1),
                listOf(-1, -1, -1, -1)
            )
        )
        // Landing on Green's start square (outer index 13, safe) does NOT capture
        val safeOutcome = LudoGameEngine.applyMove(safeState, 0, 0, 1)
        assertTrue(safeOutcome.capturedOpponents.isEmpty())
        assertEquals(0, safeOutcome.nextProgress[1][0])

        // Landing on outer index 15 (unsafe) DOES capture Green and returns token to -1
        val unsafeState = safeState.copy(
            tokensProgress = listOf(
                listOf(13, -1, -1, -1),
                listOf(2, -1, -1, -1),
                listOf(-1, -1, -1, -1),
                listOf(-1, -1, -1, -1)
            )
        )
        val captureOutcome = LudoGameEngine.applyMove(unsafeState, 0, 0, 2)
        assertEquals(listOf(1 to 0), captureOutcome.capturedOpponents)
        assertEquals(-1, captureOutcome.nextProgress[1][0])
        assertTrue(captureOutcome.bonusTurnGranted)
        assertFalse(captureOutcome.playerFinishedAll)
    }

    @Test
    fun turnRotationSupports2P3P4PAndSkipsInactiveOrFinishedSeats() {
        val threePlayers = fourPlayers().map {
            if (it.seatIndex == 3) it.copy(isActiveSeat = false) else it
        }
        val tokens = listOf(
            listOf(10, -1, -1, -1),
            listOf(56, 56, 56, 56), // Green already finished
            listOf(4, -1, -1, -1),
            listOf(-1, -1, -1, -1) // Blue inactive
        )
        // From Red (0), next active unfinished seat must skip Green (1) -> Yellow (2)
        assertEquals(2, LudoGameEngine.nextActiveTurnSeat(threePlayers, tokens, 0))
        // From Yellow (2), next active unfinished seat must skip Blue (3) -> Red (0)
        assertEquals(0, LudoGameEngine.nextActiveTurnSeat(threePlayers, tokens, 2))
    }

    @Test
    fun aiStrategicallyChoosesCaptureAndFinishMoves() {
        val state = LudoGameState(
            config = MatchConfig(isOnline = false, maxPlayers = 4, entryStake = 500),
            players = fourPlayers(),
            tokensProgress = listOf(
                listOf(10, 54, 4, -1), // Red: token 1 can finish with dice 2, token 2 can move
                listOf(2, -1, -1, -1),
                listOf(-1, -1, -1, -1),
                listOf(-1, -1, -1, -1)
            )
        )
        val finishChoice = LudoGameEngine.chooseBestBotToken(state, seatIndex = 0, dice = 2, legalIndices = listOf(0, 1, 2))
        assertEquals(1, finishChoice)

        // Now test capture opportunity: Red token 0 at 13 captures Green at 2 (outer 15) on dice 2
        val captureState = state.copy(
            tokensProgress = listOf(
                listOf(13, 3, -1, -1),
                listOf(2, -1, -1, -1),
                listOf(-1, -1, -1, -1),
                listOf(-1, -1, -1, -1)
            )
        )
        val captureChoice = LudoGameEngine.chooseBestBotToken(captureState, seatIndex = 0, dice = 2, legalIndices = listOf(0, 1))
        assertEquals(0, captureChoice)
    }

    @Test
    fun allFourColorsCompleteFullTrackAndFinishExact56() {
        PlayerColor.entries.forEach { color ->
            val seat = color.seatIndex
            val nearWin = List(4) { s ->
                if (s == seat) listOf(56, 56, 56, 50) else listOf(-1, -1, -1, -1)
            }
            val state = LudoGameState(
                config = MatchConfig(isOnline = false, maxPlayers = 4, entryStake = 500),
                players = fourPlayers(),
                tokensProgress = nearWin
            )
            // Step from 50 -> 55 enters home stretch safely
            val stepOutcome = LudoGameEngine.applyMove(state, seat, tokenIndex = 3, dice = 5)
            assertEquals(55, stepOutcome.nextProgress[seat][3])
            assertFalse(stepOutcome.playerFinishedAll)

            // Exact roll of 1 completes 56
            val finishState = state.copy(tokensProgress = stepOutcome.nextProgress)
            val finishOutcome = LudoGameEngine.applyMove(finishState, seat, tokenIndex = 3, dice = 1)
            assertEquals(56, finishOutcome.nextProgress[seat][3])
            assertTrue(finishOutcome.finishedTokenNow)
            assertTrue(finishOutcome.playerFinishedAll)
        }
    }

    @Test
    fun twoPlayerModeAlternatesOppositeSeatsAndSafeStarsProtectTokens() {
        val twoPlayers = fourPlayers().map {
            it.copy(isActiveSeat = it.seatIndex == 0 || it.seatIndex == 2)
        }
        val tokens = List(4) { listOf(0, -1, -1, -1) }
        assertEquals(2, LudoGameEngine.nextActiveTurnSeat(twoPlayers, tokens, 0))
        assertEquals(0, LudoGameEngine.nextActiveTurnSeat(twoPlayers, tokens, 2))

        // Red (start 0) + 8 = outer 8 (Star safe cell). Yellow (start 26) at progress 34 = (26+34)%52 = 8.
        val starSafeState = LudoGameState(
            config = MatchConfig(isOnline = false, maxPlayers = 2, entryStake = 500),
            players = twoPlayers,
            tokensProgress = listOf(
                listOf(2, -1, -1, -1),
                listOf(-1, -1, -1, -1),
                listOf(34, -1, -1, -1),
                listOf(-1, -1, -1, -1)
            )
        )
        val starOutcome = LudoGameEngine.applyMove(starSafeState, seatIndex = 0, tokenIndex = 0, dice = 6)
        assertTrue(starOutcome.capturedOpponents.isEmpty())
        assertEquals(34, starOutcome.nextProgress[2][0])
    }
}
