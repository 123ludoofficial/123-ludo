package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.LudoSoundEffects
import com.example.data.LudoRepository
import com.example.data.OwnerAdminPolicy
import com.example.engine.LudoBoardGeometry
import com.example.engine.LudoGameEngine
import com.example.model.BoardEffectEvent
import com.example.model.LudoGameState
import com.example.model.MatchConfig
import com.example.model.MatchPlayer
import com.example.model.MatchRoom
import com.example.model.PlayerColor
import com.example.model.TurnPhase
import com.example.model.UserProfile
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlin.random.Random

class LudoMatchViewModel(
    private val repository: LudoRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _gameState = MutableStateFlow<LudoGameState?>(null)
    val gameState: StateFlow<LudoGameState?> = _gameState.asStateFlow()

    private val _outcomeRecorded = MutableStateFlow(false)
    val outcomeRecorded: StateFlow<Boolean> = _outcomeRecorded.asStateFlow()

    private var timerJob: Job? = null
    private var botJob: Job? = null
    private var turnActionJob: Job? = null
    private var onlineRoomJob: Job? = null
    private var lastSyncedTurnNonce: Int = -1
    private var onlineTurnStartedAtMs: Long = System.currentTimeMillis()
    private var onlineTurnDurationSec: Int = 15
    private var autoMoveEnabled: Boolean = false
    private var soundEnabled: Boolean = true
    private var isVerifiedOwner: Boolean = false

    fun syncPreferences(sound: Boolean, autoMove: Boolean) {
        soundEnabled = sound
        autoMoveEnabled = autoMove
    }

    fun syncOwnerAccess(verifiedOwner: Boolean) {
        isVerifiedOwner = verifiedOwner
    }

    fun startBotMatch(config: MatchConfig, profile: UserProfile) {
        stopAllLoops()
        _outcomeRecorded.value = false
        autoMoveEnabled = profile.autoMoveEnabled
        soundEnabled = profile.soundEnabled

        val humanSeat = config.preferredColor.seatIndex
        val activeSeats = when (config.maxPlayers) {
            2 -> setOf(humanSeat, (humanSeat + 2) % 4)
            3 -> setOf(humanSeat, (humanSeat + 1) % 4, (humanSeat + 2) % 4)
            else -> setOf(0, 1, 2, 3)
        }

        val botNamesShuffled = com.example.data.GameCatalog.botNames.shuffled()
        var botCursor = 0
        var localHumanCursor = 2
        val players = PlayerColor.entries.map { color ->
            val seat = color.seatIndex
            val isPrimaryHuman = seat == humanSeat
            val isActive = seat in activeSeats
            when {
                isPrimaryHuman -> MatchPlayer(
                    seatIndex = seat,
                    color = color,
                    uid = profile.userId,
                    displayName = profile.displayName,
                    avatarIndex = profile.avatarIndex,
                    isBot = false,
                    isActiveSeat = true
                )
                !isActive -> MatchPlayer(
                    seatIndex = seat,
                    color = color,
                    uid = "empty_$seat",
                    displayName = "Empty",
                    avatarIndex = seat,
                    isBot = false,
                    isActiveSeat = false
                )
                config.vsComputer -> MatchPlayer(
                    seatIndex = seat,
                    color = color,
                    uid = "bot_$seat",
                    displayName = botNamesShuffled[botCursor++ % botNamesShuffled.size],
                    avatarIndex = (seat + 2) % 8,
                    isBot = true,
                    isActiveSeat = true
                )
                else -> MatchPlayer(
                    seatIndex = seat,
                    color = color,
                    uid = "local_${color.name.lowercase()}",
                    displayName = "Player ${localHumanCursor++} (${color.label})",
                    avatarIndex = (seat + 3) % 8,
                    isBot = false,
                    isActiveSeat = true
                )
            }
        }

        _gameState.value = LudoGameState(
            config = config,
            players = players,
            currentTurnIndex = humanSeat,
            phase = TurnPhase.WAITING_ROLL,
            startingPlayerCount = players.count { it.isActiveSeat }.coerceAtLeast(2),
            statusMessage = if (config.vsComputer) {
                "Your turn — Tap the dice to roll!"
            } else {
                "${players[humanSeat].displayName}'s turn — Tap the dice!"
            }
        )
        startTurnTimer()
    }

    fun attachOnlineRoom(roomId: String, config: MatchConfig, profile: UserProfile) {
        stopAllLoops()
        _outcomeRecorded.value = false
        autoMoveEnabled = profile.autoMoveEnabled
        soundEnabled = profile.soundEnabled
        lastSyncedTurnNonce = -1

        onlineRoomJob = viewModelScope.launch {
            repository.observeMatchRoom(roomId)
                .catch { /* Reconnect banner handles disconnected states cleanly */ }
                .collect { room ->
                    if (room != null) {
                        applyRemoteRoomSnapshot(room, config)
                    }
                }
        }
    }

    fun startOnlineHostGameNow() {
        val state = _gameState.value ?: return
        val roomId = state.config.onlineRoomId ?: return
        val activePlayersCount = state.players.count { it.isActiveSeat }
        if (activePlayersCount < 2) return
        viewModelScope.launch {
            repository.startOnlineMatchNow(roomId)
        }
    }

    fun leaveOnlineMatchIfActive() {
        val roomId = _gameState.value?.config?.onlineRoomId ?: return
        val isOnline = _gameState.value?.config?.isOnline == true
        stopAllLoops()
        if (isOnline) {
            viewModelScope.launch {
                repository.leaveOnlineMatchRoom(roomId)
            }
        }
    }

    private fun applyRemoteRoomSnapshot(room: MatchRoom, config: MatchConfig) {
        val currentState = _gameState.value
        val wasWaiting = currentState?.isWaitingOnlinePlayers == true
        val isWaitingNow = room.status == "WAITING"
        val isOver = room.status == "FINISHED" || room.winnerIndex in 0..3

        val roomTurnStartedMs = room.turnStartedAt?.toDate()?.time ?: System.currentTimeMillis()
        onlineTurnStartedAtMs = roomTurnStartedMs
        onlineTurnDurationSec = if (room.ruleVariant == "NO_MERCY") {
            minOf(room.turnDurationSec.coerceIn(5, 60), 12)
        } else {
            room.turnDurationSec.coerceIn(5, 60)
        }

        val activeOverride = if (room.testMatch && room.testDiceEnabled && room.forcedDiceValue in 1..6) {
            room.forcedDiceValue
        } else null

        // Do not overwrite our local SELECTING_TOKEN or ANIMATING_MOVE if turnNonce matches our already-applied local roll
        val activeCount = room.memberUids.size.coerceIn(1, 4)
        val nonForfeitedCount = room.memberUids.count { it !in room.forfeitedUids }
        if (currentState != null &&
            !wasWaiting &&
            !isWaitingNow &&
            !isOver &&
            room.turnNonce <= lastSyncedTurnNonce &&
            nonForfeitedCount == currentState.players.count { it.isActiveSeat }
        ) {
            if (currentState.testDiceOverride != activeOverride) {
                _gameState.value = currentState.copy(testDiceOverride = activeOverride)
            }
            return
        }

        lastSyncedTurnNonce = room.turnNonce
        val seatMapping = when (room.maxPlayers) {
            2 -> listOf(0, 2)
            3 -> listOf(0, 1, 2)
            else -> listOf(0, 1, 2, 3)
        }

        val isSoloTestRoom = room.testMatch && room.memberUids.size == 1
        val players = PlayerColor.entries.map { color ->
            val seat = color.seatIndex
            val memberIdx = seatMapping.indexOf(seat)
            val memberUid = room.memberUids.getOrNull(memberIdx)
            val forfeited = memberUid != null && memberUid in room.forfeitedUids
            if (memberIdx in 0 until activeCount && !forfeited) {
                MatchPlayer(
                    seatIndex = seat,
                    color = color,
                    uid = memberUid.orEmpty(),
                    displayName = room.playerNames.getOrElse(memberIdx) { "Player ${memberIdx + 1}" },
                    avatarIndex = room.playerAvatars.getOrElse(memberIdx) { seat },
                    isBot = false,
                    isActiveSeat = true
                )
            } else if (isSoloTestRoom && seat in seatMapping) {
                MatchPlayer(
                    seatIndex = seat,
                    color = color,
                    uid = "dev_test_bot_$seat",
                    displayName = "Dev Test Bot",
                    avatarIndex = seat,
                    isBot = true,
                    isActiveSeat = true
                )
            } else {
                MatchPlayer(
                    seatIndex = seat,
                    color = color,
                    uid = memberUid.orEmpty(),
                    displayName = if (forfeited) "Left Match" else "Open Seat",
                    avatarIndex = seat,
                    isBot = false,
                    isActiveSeat = false
                )
            }
        }

        val tokens = List(4) { seat ->
            List(4) { tok ->
                room.boardTokensFlat.getOrElse(seat * 4 + tok) { -1 }
            }
        }
        val finishingOrder = if (room.winnerIndex in 0..3) listOf(room.winnerIndex) else emptyList()
        val turnSeat = if (players[room.currentTurnIndex.coerceIn(0, 3)].isActiveSeat) {
            room.currentTurnIndex.coerceIn(0, 3)
        } else {
            players.firstOrNull { it.isActiveSeat }?.seatIndex ?: seatMapping.first()
        }
        val isMyTurn = players[turnSeat].uid == currentUserId

        val elapsedSec = ((System.currentTimeMillis() - onlineTurnStartedAtMs) / 1000L).toInt().coerceAtLeast(0)
        val initialRemaining = (onlineTurnDurationSec - elapsedSec).coerceIn(0, onlineTurnDurationSec)

        _gameState.value = LudoGameState(
            config = config.copy(
                maxPlayers = room.maxPlayers,
                entryStake = room.entryStake,
                onlineRoomId = room.id,
                roomCode = room.roomCode,
                isTestMatch = room.testMatch,
                ruleVariant = room.ruleVariant,
                turnDurationSec = onlineTurnDurationSec
            ),
            players = players,
            tokensProgress = tokens,
            currentTurnIndex = turnSeat,
            diceValue = room.lastDiceValue.coerceIn(1, 6),
            consecutiveSixes = room.consecutiveSixes,
            phase = if (isOver) TurnPhase.GAME_OVER else TurnPhase.WAITING_ROLL,
            finishingOrder = finishingOrder,
            turnSecondsRemaining = initialRemaining,
            isWaitingOnlinePlayers = isWaitingNow,
            onlineHostUid = room.hostUid,
            startingPlayerCount = if (isSoloTestRoom) 2 else room.memberUids.size.coerceIn(1, 4),
            diceHistory = room.diceHistory,
            testDiceOverride = activeOverride,
            statusMessage = when {
                isOver -> "${players[room.winnerIndex.coerceIn(0, 3)].displayName} wins!"
                isWaitingNow -> "Waiting for players (${activeCount}/${room.maxPlayers}) • Code ${room.roomCode}"
                room.testMatch && activeOverride != null && isMyTurn -> "DEV TEST (Forced $activeOverride) — Tap the dice!"
                isMyTurn -> "Your turn — Tap the dice!"
                else -> "${players[turnSeat].displayName}'s turn..."
            }
        )
        if (!isOver && !isWaitingNow) scheduleNextTurnBehavior() else timerJob?.cancel()
    }

    fun isLocalHumanTurn(): Boolean {
        val state = _gameState.value ?: return false
        if (state.isWaitingOnlinePlayers) return false
        val current = state.currentPlayer
        if (!current.isActiveSeat || current.isBot) return false
        return if (state.config.isOnline) current.uid == currentUserId else true
    }

    fun rollDice() {
        val state = _gameState.value ?: return
        if (state.phase != TurnPhase.WAITING_ROLL) return
        if (state.isWaitingOnlinePlayers) return
        if (turnActionJob?.isActive == true) return
        if (!isLocalHumanTurn() && !state.currentPlayer.isBot) return

        turnActionJob = viewModelScope.launch {
            _gameState.value = state.copy(phase = TurnPhase.ROLLING, statusMessage = "Rolling dice...")
            delay(480)
            val current = _gameState.value ?: return@launch
            val (rolled, _) = OwnerAdminPolicy.resolveDiceRoll(
                isTestMatch = current.config.isTestMatch,
                testDiceEnabled = current.testDiceOverride != null && !current.currentPlayer.isBot,
                forcedDiceValue = current.testDiceOverride ?: 0,
                isVerifiedOwner = isVerifiedOwner,
                randomNextInt = { Random.nextInt(1, 7) }
            )
            val updatedHistory = (current.diceHistory + rolled).takeLast(30)
            val seat = current.currentTurnIndex
            val newSixes = if (rolled == 6) current.consecutiveSixes + 1 else 0

            if (newSixes >= 3) {
                _gameState.value = current.copy(
                    diceValue = rolled,
                    diceHistory = updatedHistory,
                    consecutiveSixes = 0,
                    statusMessage = "Three 6s in a row! Turn forfeited."
                )
                delay(750)
                val nextSeat = LudoGameEngine.nextActiveTurnSeat(current.players, current.tokensProgress, seat)
                val updated = current.copy(
                    diceValue = rolled,
                    diceHistory = updatedHistory,
                    consecutiveSixes = 0,
                    currentTurnIndex = nextSeat,
                    phase = TurnPhase.WAITING_ROLL,
                    legalTokenIndices = emptyList(),
                    statusMessage = "Three 6s forfeited — ${current.players[nextSeat].displayName}'s turn!"
                )
                _gameState.value = updated
                syncOnlineMoveIfNeeded(updated)
                scheduleNextTurnBehavior()
                return@launch
            }

            val legal = LudoGameEngine.legalTokenIndices(
                progressList = current.tokensProgress[seat],
                dice = rolled,
                fastSpawn = (current.config.ruleVariant == "FAST_SPAWN")
            )
            if (legal.isEmpty()) {
                _gameState.value = current.copy(
                    diceValue = rolled,
                    diceHistory = updatedHistory,
                    statusMessage = "${current.currentPlayer.displayName} rolled $rolled — No legal moves."
                )
                delay(650)
                val nextSeat = LudoGameEngine.nextActiveTurnSeat(current.players, current.tokensProgress, seat)
                val updated = current.copy(
                    diceValue = rolled,
                    diceHistory = updatedHistory,
                    consecutiveSixes = 0,
                    currentTurnIndex = nextSeat,
                    phase = TurnPhase.WAITING_ROLL,
                    legalTokenIndices = emptyList(),
                    statusMessage = "${current.players[nextSeat].displayName}'s turn!"
                )
                _gameState.value = updated
                syncOnlineMoveIfNeeded(updated)
                scheduleNextTurnBehavior()
                return@launch
            }

            if ((legal.size == 1 && autoMoveEnabled && !current.currentPlayer.isBot) || current.currentPlayer.isBot) {
                val selectedToken = if (current.currentPlayer.isBot) {
                    _gameState.value = current.copy(
                        diceValue = rolled,
                        diceHistory = updatedHistory,
                        consecutiveSixes = newSixes,
                        statusMessage = "${current.currentPlayer.displayName} rolled $rolled..."
                    )
                    delay(480)
                    LudoGameEngine.chooseBestBotToken(current, seat, rolled, legal)
                } else {
                    _gameState.value = current.copy(
                        diceValue = rolled,
                        diceHistory = updatedHistory,
                        consecutiveSixes = newSixes,
                        statusMessage = "Rolled $rolled! Auto-moving token..."
                    )
                    delay(260)
                    legal.first()
                }
                executeTokenMove(seat, selectedToken, rolled, newSixes)
            } else {
                val awaitingSelection = current.copy(
                    diceValue = rolled,
                    diceHistory = updatedHistory,
                    consecutiveSixes = newSixes,
                    phase = TurnPhase.SELECTING_TOKEN,
                    legalTokenIndices = legal,
                    statusMessage = "Rolled $rolled! Select a glowing token."
                )
                _gameState.value = awaitingSelection
                // Sync the rolled dice face immediately so remote peers see the exact same dice result
                syncOnlineDiceRollIfNeeded(awaitingSelection, resetTimer = false)
            }
        }
    }

    fun selectToken(tokenIndex: Int) {
        val state = _gameState.value ?: return
        if (state.phase != TurnPhase.SELECTING_TOKEN) return
        if (turnActionJob?.isActive == true) return
        if (!isLocalHumanTurn()) return
        if (tokenIndex !in state.legalTokenIndices) return

        turnActionJob = viewModelScope.launch {
            executeTokenMove(
                seat = state.currentTurnIndex,
                tokenIndex = tokenIndex,
                dice = state.diceValue,
                sixes = state.consecutiveSixes
            )
        }
    }

    private suspend fun executeTokenMove(
        seat: Int,
        tokenIndex: Int,
        dice: Int,
        sixes: Int
    ) {
        val initial = _gameState.value ?: return
        val startProg = initial.tokensProgress[seat][tokenIndex]
        val outcome = LudoGameEngine.applyMove(initial, seat, tokenIndex, dice)

        // Step-by-step cell hopping along the valid 15x15 track (never cuts corners diagonally)
        _gameState.value = initial.copy(
            phase = TurnPhase.ANIMATING_MOVE,
            legalTokenIndices = emptyList(),
            activeMovingToken = seat to tokenIndex
        )
        if (startProg < 0) {
            LudoSoundEffects.playTokenHop(soundEnabled)
            delay(180)
        } else {
            val endProg = (startProg + dice).coerceAtMost(56)
            for (stepProg in (startProg + 1)..endProg) {
                val snap = _gameState.value ?: break
                val steppedTokens = snap.tokensProgress.mapIndexed { sIdx, list ->
                    if (sIdx == seat) list.mapIndexed { tIdx, p -> if (tIdx == tokenIndex) stepProg else p }
                    else list
                }
                _gameState.value = snap.copy(tokensProgress = steppedTokens)
                LudoSoundEffects.playTokenHop(soundEnabled)
                delay(88)
            }
        }

        val current = _gameState.value ?: return
        val updatedPlayers = current.players.mapIndexed { idx, player ->
            if (idx == seat && outcome.capturedOpponents.isNotEmpty()) {
                player.copy(capturesMade = player.capturesMade + outcome.capturedOpponents.size)
            } else player
        }

        val updatedFinishOrder = if (outcome.playerFinishedAll && seat !in current.finishingOrder) {
            current.finishingOrder + seat
        } else current.finishingOrder

        val activeSeatsRemaining = updatedPlayers.count { p ->
            p.isActiveSeat && outcome.nextProgress[p.seatIndex].any { it < 56 }
        }
        val isMatchFinished = updatedFinishOrder.isNotEmpty() && activeSeatsRemaining <= (updatedPlayers.count { it.isActiveSeat } - 1)
        val finishNow = outcome.playerFinishedAll || isMatchFinished

        val nextSeat = if (outcome.bonusTurnGranted && !finishNow) {
            seat
        } else {
            LudoGameEngine.nextActiveTurnSeat(updatedPlayers, outcome.nextProgress, seat)
        }

        val playerColor = current.players[seat].color
        val effectEvent = when {
            outcome.capturedOpponents.isNotEmpty() -> {
                LudoSoundEffects.playCapture(soundEnabled)
                val endPt = LudoBoardGeometry.tokenBoardPoint(playerColor, tokenIndex, outcome.nextProgress[seat][tokenIndex])
                BoardEffectEvent(System.nanoTime(), endPt.row, endPt.col, playerColor, isHomeFinish = false)
            }
            outcome.finishedTokenNow -> {
                LudoSoundEffects.playHomeFinish(soundEnabled)
                BoardEffectEvent(System.nanoTime(), 7.0f, 7.0f, playerColor, isHomeFinish = true)
            }
            else -> current.lastEffectEvent
        }

        val nextSixes = if (nextSeat == seat) sixes else 0
        val updated = current.copy(
            players = updatedPlayers,
            tokensProgress = outcome.nextProgress,
            currentTurnIndex = nextSeat,
            diceValue = dice,
            consecutiveSixes = nextSixes,
            phase = if (finishNow) TurnPhase.GAME_OVER else TurnPhase.WAITING_ROLL,
            legalTokenIndices = emptyList(),
            finishingOrder = updatedFinishOrder,
            statusMessage = outcome.message,
            activeMovingToken = null,
            lastEffectEvent = effectEvent
        )
        _gameState.value = updated
        onlineTurnStartedAtMs = System.currentTimeMillis()
        syncOnlineMoveIfNeeded(updated)

        if (finishNow) {
            timerJob?.cancel()
            botJob?.cancel()
        } else {
            scheduleNextTurnBehavior()
        }
    }

    fun sendQuickReaction(emojiText: String) {
        val state = _gameState.value ?: return
        val mySeat = state.players.firstOrNull { it.uid == currentUserId }?.seatIndex ?: return
        viewModelScope.launch {
            _gameState.value = state.copy(activeReactionText = mySeat to emojiText)
            delay(2200)
            val latest = _gameState.value ?: return@launch
            if (latest.activeReactionText?.first == mySeat) {
                _gameState.value = latest.copy(activeReactionText = null)
            }
        }
    }

    fun markOutcomeRecorded() {
        _outcomeRecorded.value = true
    }

    private fun scheduleNextTurnBehavior() {
        startTurnTimer()
        val state = _gameState.value ?: return
        if (!state.isWaitingOnlinePlayers &&
            state.phase == TurnPhase.WAITING_ROLL &&
            state.currentPlayer.isBot
        ) {
            botJob?.cancel()
            botJob = viewModelScope.launch {
                delay(620)
                rollDice()
            }
        }
    }

    private fun startTurnTimer() {
        timerJob?.cancel()
        val state = _gameState.value ?: return
        if (state.phase == TurnPhase.GAME_OVER || state.isWaitingOnlinePlayers) return
        if (!state.config.isOnline) {
            onlineTurnStartedAtMs = System.currentTimeMillis()
            onlineTurnDurationSec = 15
        }
        timerJob = viewModelScope.launch {
            while (true) {
                val cur = _gameState.value ?: break
                if (cur.phase == TurnPhase.GAME_OVER || cur.isWaitingOnlinePlayers) break
                val elapsed = ((System.currentTimeMillis() - onlineTurnStartedAtMs) / 1000L).toInt().coerceAtLeast(0)
                val remaining = (onlineTurnDurationSec - elapsed).coerceIn(0, onlineTurnDurationSec)
                _gameState.value = cur.copy(turnSecondsRemaining = remaining)
                if (remaining <= 0) break
                delay(500)
            }
            val timedOut = _gameState.value ?: return@launch
            if (timedOut.phase != TurnPhase.GAME_OVER &&
                !timedOut.isWaitingOnlinePlayers &&
                isLocalHumanTurn() &&
                turnActionJob?.isActive != true
            ) {
                if (timedOut.phase == TurnPhase.WAITING_ROLL) {
                    rollDice()
                } else if (timedOut.phase == TurnPhase.SELECTING_TOKEN && timedOut.legalTokenIndices.isNotEmpty()) {
                    selectToken(timedOut.legalTokenIndices.first())
                }
            }
        }
    }

    private fun syncOnlineDiceRollIfNeeded(state: LudoGameState, resetTimer: Boolean) {
        val roomId = state.config.onlineRoomId ?: return
        if (!state.config.isOnline) return
        lastSyncedTurnNonce = (lastSyncedTurnNonce.coerceAtLeast(0)) + 1
        val nonceToSend = lastSyncedTurnNonce
        viewModelScope.launch {
            repository.syncOnlineDiceRoll(
                roomId = roomId,
                diceValue = state.diceValue,
                currentTurnIndex = state.currentTurnIndex,
                consecutiveSixes = state.consecutiveSixes,
                nextNonce = nonceToSend,
                resetTimer = resetTimer,
                diceHistory = state.diceHistory
            )
        }
    }

    private fun syncOnlineMoveIfNeeded(state: LudoGameState) {
        val roomId = state.config.onlineRoomId ?: return
        if (!state.config.isOnline) return
        val flat = state.tokensProgress.flatten()
        val isOver = state.phase == TurnPhase.GAME_OVER
        val winner = state.finishingOrder.firstOrNull() ?: -1
        lastSyncedTurnNonce = (lastSyncedTurnNonce.coerceAtLeast(0)) + 1
        val nonceToSend = lastSyncedTurnNonce
        viewModelScope.launch {
            repository.syncOnlineMatchMove(
                roomId = roomId,
                status = if (isOver) "FINISHED" else "PLAYING",
                currentTurnIndex = state.currentTurnIndex,
                lastDiceValue = state.diceValue,
                consecutiveSixes = state.consecutiveSixes,
                winnerIndex = winner,
                boardTokensFlat = flat,
                nextNonce = nonceToSend,
                diceHistory = state.diceHistory
            )
        }
    }

    fun stopAllLoops() {
        timerJob?.cancel()
        botJob?.cancel()
        turnActionJob?.cancel()
        onlineRoomJob?.cancel()
    }

    override fun onCleared() {
        super.onCleared()
        stopAllLoops()
    }
}
