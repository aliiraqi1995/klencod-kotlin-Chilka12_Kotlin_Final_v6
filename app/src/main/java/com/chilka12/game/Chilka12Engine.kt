package com.chilka12.game

import kotlin.random.Random

enum class Player {
    ONE, TWO;

    fun opponent(): Player = if (this == ONE) TWO else ONE
}

enum class GamePhase {
    PLACEMENT, MOVEMENT, CAPTURE, GAME_OVER
}

enum class SoundEvent {
    NONE, PLACE, CAPTURE
}

data class GameState(
    val board: List<Player?> = List(24) { null },
    val currentPlayer: Player = Player.ONE,
    val phase: GamePhase = GamePhase.PLACEMENT,
    val unplacedPieces: Map<Player, Int> = mapOf(Player.ONE to 12, Player.TWO to 12),
    val selectedPoint: Int? = null,
    val lastMove: Pair<Int?, Int>? = null,
    val lastCapturedPoint: Int? = null,
    val removedFromHandCount: Map<Player, Int> = mapOf(Player.ONE to 0, Player.TWO to 0),
    val winner: Player? = null,
    val aiEnabled: Boolean = true,
    val soundEvent: SoundEvent = SoundEvent.NONE,
    val statusMessage: String = ""
)

object Chilka12Engine {
    val points: List<Pair<Float, Float>> = listOf(
        // Outer ring (0..7)
        0.08f to 0.08f, 0.50f to 0.08f, 0.92f to 0.08f,
        0.92f to 0.50f, 0.92f to 0.92f, 0.50f to 0.92f,
        0.08f to 0.92f, 0.08f to 0.50f,
        // Middle ring (8..15)
        0.22f to 0.22f, 0.50f to 0.22f, 0.78f to 0.22f,
        0.78f to 0.50f, 0.78f to 0.78f, 0.50f to 0.78f,
        0.22f to 0.78f, 0.22f to 0.50f,
        // Inner ring (16..23)
        0.36f to 0.36f, 0.50f to 0.36f, 0.64f to 0.36f,
        0.64f to 0.50f, 0.64f to 0.64f, 0.50f to 0.64f,
        0.36f to 0.64f, 0.36f to 0.50f
    )

    val lines: List<List<Int>> = listOf(
        // Outer square
        listOf(0, 1, 2), listOf(2, 3, 4), listOf(4, 5, 6), listOf(6, 7, 0),
        // Middle square
        listOf(8, 9, 10), listOf(10, 11, 12), listOf(12, 13, 14), listOf(14, 15, 8),
        // Inner square
        listOf(16, 17, 18), listOf(18, 19, 20), listOf(20, 21, 22), listOf(22, 23, 16),
        // Radial & mid connectors
        listOf(1, 9, 17), listOf(3, 11, 19), listOf(5, 13, 21), listOf(7, 15, 23),
        listOf(0, 8, 16), listOf(2, 10, 18), listOf(4, 12, 20), listOf(6, 14, 22)
    )

    val adjacent: Map<Int, List<Int>> = buildMap {
        for (i in 0 until 24) {
            val set = mutableSetOf<Int>()
            for (line in lines) {
                val idx = line.indexOf(i)
                if (idx != -1) {
                    if (idx > 0) set.add(line[idx - 1])
                    if (idx < line.lastIndex) set.add(line[idx + 1])
                }
            }
            put(i, set.toList())
        }
    }

    fun isMillAt(board: List<Player?>, index: Int, player: Player): Boolean {
        if (board[index] != player) return false
        return lines.any { line ->
            index in line && line.all { board[it] == player }
        }
    }

    fun countPieces(board: List<Player?>, player: Player): Int =
        board.count { it == player }

    fun validDestinationsFor(board: List<Player?>, fromIndex: Int, player: Player): List<Int> {
        if (board[fromIndex] != player) return emptyList()
        val canFly = countPieces(board, player) <= 3
        return (0 until 24).filter { dest ->
            board[dest] == null && (canFly || dest in adjacent[fromIndex].orEmpty())
        }
    }

    fun hasAnyValidMove(board: List<Player?>, player: Player): Boolean {
        for (i in 0 until 24) {
            if (board[i] == player && validDestinationsFor(board, i, player).isNotEmpty()) {
                return true
            }
        }
        return false
    }

    fun capturableTargets(board: List<Player?>, opponent: Player): List<Int> {
        val allOpp = (0 until 24).filter { board[it] == opponent }
        val nonMillOpp = allOpp.filter { !isMillAt(board, it, opponent) }
        return nonMillOpp.ifEmpty { allOpp }
    }

    fun tapPoint(state: GameState, index: Int): GameState {
        if (state.phase == GamePhase.GAME_OVER) return state

        return when (state.phase) {
            GamePhase.PLACEMENT -> handlePlacement(state, index)
            GamePhase.MOVEMENT -> handleMovement(state, index)
            GamePhase.CAPTURE -> handleCapture(state, index)
            GamePhase.GAME_OVER -> state
        }
    }

    private fun applyMillReward(baseState: GameState, capturer: Player): GameState {
        val opponent = capturer.opponent()
        val oppHand = baseState.unplacedPieces[opponent] ?: 0

        // Rule: During placement or movement, if opponent still has pieces in hand (even 1),
        // remove 1 piece from opponent's hand and set it aside (do NOT remove from board).
        if (oppHand > 0) {
            val newUnplaced = baseState.unplacedPieces.toMutableMap().apply {
                this[opponent] = oppHand - 1
            }
            val newRemoved = baseState.removedFromHandCount.toMutableMap().apply {
                this[opponent] = (this[opponent] ?: 0) + 1
            }
            val updated = baseState.copy(
                unplacedPieces = newUnplaced,
                removedFromHandCount = newRemoved,
                selectedPoint = null,
                soundEvent = SoundEvent.CAPTURE
            )
            return advanceTurnAfterAction(updated, capturer)
        }

        val targets = capturableTargets(baseState.board, opponent)
        if (targets.isEmpty()) {
            return advanceTurnAfterAction(
                baseState.copy(selectedPoint = null, soundEvent = SoundEvent.CAPTURE),
                capturer
            )
        }

        return baseState.copy(
            phase = GamePhase.CAPTURE,
            selectedPoint = null,
            soundEvent = SoundEvent.CAPTURE
        )
    }

    private fun handlePlacement(state: GameState, index: Int): GameState {
        if (state.board[index] != null) return state
        val remaining = state.unplacedPieces[state.currentPlayer] ?: 0
        if (remaining <= 0) return state

        val newBoard = state.board.toMutableList().apply { this[index] = state.currentPlayer }
        val newUnplaced = state.unplacedPieces.toMutableMap().apply {
            this[state.currentPlayer] = remaining - 1
        }

        val placedState = state.copy(
            board = newBoard,
            unplacedPieces = newUnplaced,
            selectedPoint = null,
            lastMove = null to index,
            lastCapturedPoint = null,
            soundEvent = SoundEvent.PLACE
        )

        if (isMillAt(newBoard, index, state.currentPlayer)) {
            return applyMillReward(placedState, state.currentPlayer)
        }

        return advanceTurnAfterAction(placedState, state.currentPlayer)
    }

    private fun handleMovement(state: GameState, index: Int): GameState {
        val current = state.currentPlayer
        val selected = state.selectedPoint

        if (selected == null) {
            if (state.board[index] == current && validDestinationsFor(state.board, index, current).isNotEmpty()) {
                return state.copy(selectedPoint = index, soundEvent = SoundEvent.NONE)
            }
            return state
        }

        if (index == selected) {
            return state.copy(selectedPoint = null, soundEvent = SoundEvent.NONE)
        }

        if (state.board[index] == current && validDestinationsFor(state.board, index, current).isNotEmpty()) {
            return state.copy(selectedPoint = index, soundEvent = SoundEvent.NONE)
        }

        if (state.board[index] != null) return state
        if (index !in validDestinationsFor(state.board, selected, current)) return state

        val newBoard = state.board.toMutableList().apply {
            this[selected] = null
            this[index] = current
        }

        val movedState = state.copy(
            board = newBoard,
            selectedPoint = null,
            lastMove = selected to index,
            lastCapturedPoint = null,
            soundEvent = SoundEvent.PLACE
        )

        if (isMillAt(newBoard, index, current)) {
            return applyMillReward(movedState, current)
        }

        return advanceTurnAfterAction(movedState, current)
    }

    private fun handleCapture(state: GameState, index: Int): GameState {
        val opponent = state.currentPlayer.opponent()
        if (state.board[index] != opponent) return state

        val targets = capturableTargets(state.board, opponent)
        if (index !in targets) return state

        val newBoard = state.board.toMutableList().apply { this[index] = null }
        val totalUnplaced = (state.unplacedPieces[Player.ONE] ?: 0) + (state.unplacedPieces[Player.TWO] ?: 0)

        val afterCapture = state.copy(
            board = newBoard,
            selectedPoint = null,
            lastCapturedPoint = index,
            soundEvent = SoundEvent.CAPTURE
        )

        if (totalUnplaced == 0 && countPieces(newBoard, opponent) < 3) {
            return afterCapture.copy(
                phase = GamePhase.GAME_OVER,
                winner = state.currentPlayer,
                statusMessage = if (state.currentPlayer == Player.ONE) "فاز اللاعب الأول" else "فاز اللاعب الثاني"
            )
        }

        return advanceTurnAfterAction(afterCapture, state.currentPlayer)
    }

    private fun advanceTurnAfterAction(state: GameState, actor: Player): GameState {
        val totalUnplaced = (state.unplacedPieces[Player.ONE] ?: 0) + (state.unplacedPieces[Player.TWO] ?: 0)
        if (totalUnplaced > 0) {
            val opp = actor.opponent()
            val nextPlayer = if ((state.unplacedPieces[opp] ?: 0) > 0) opp else actor
            return state.copy(
                currentPlayer = nextPlayer,
                phase = GamePhase.PLACEMENT,
                selectedPoint = null
            )
        }

        // Movement phase:
        // - If opponent has valid moves, pass turn to opponent.
        // - If opponent is blocked (0 valid moves), their attempt drops and turn passes back to actor.
        // - If actor also has 0 valid moves, the game ends cleanly.
        val opp = actor.opponent()
        if (hasAnyValidMove(state.board, opp)) {
            return state.copy(
                currentPlayer = opp,
                phase = GamePhase.MOVEMENT,
                selectedPoint = null
            )
        }

        if (hasAnyValidMove(state.board, actor)) {
            return state.copy(
                currentPlayer = actor,
                phase = GamePhase.MOVEMENT,
                selectedPoint = null
            )
        }

        return state.copy(
            phase = GamePhase.GAME_OVER,
            winner = actor,
            selectedPoint = null,
            statusMessage = if (actor == Player.ONE) "فاز اللاعب الأول" else "فاز اللاعب الثاني"
        )
    }

    fun computeAiMove(state: GameState): Int? {
        if (state.phase == GamePhase.GAME_OVER || state.currentPlayer != Player.TWO) return null

        return when (state.phase) {
            GamePhase.PLACEMENT -> {
                val empty = (0 until 24).filter { state.board[it] == null }
                if (empty.isEmpty()) return null
                val millSpot = empty.firstOrNull { spot ->
                    val test = state.board.toMutableList().apply { this[spot] = Player.TWO }
                    isMillAt(test, spot, Player.TWO)
                }
                if (millSpot != null) return millSpot

                val blockSpot = empty.firstOrNull { spot ->
                    val test = state.board.toMutableList().apply { this[spot] = Player.ONE }
                    isMillAt(test, spot, Player.ONE)
                }
                if (blockSpot != null) return blockSpot

                empty[Random.nextInt(empty.size)]
            }
            GamePhase.CAPTURE -> {
                val targets = capturableTargets(state.board, Player.ONE)
                targets.randomOrNull()
            }
            GamePhase.MOVEMENT -> {
                if (state.selectedPoint == null) {
                    val movable = (0 until 24).filter { idx ->
                        state.board[idx] == Player.TWO && validDestinationsFor(state.board, idx, Player.TWO).isNotEmpty()
                    }
                    movable.randomOrNull()
                } else {
                    val from = state.selectedPoint
                    val destinations = validDestinationsFor(state.board, from, Player.TWO)
                    val millDest = destinations.firstOrNull { dest ->
                        val test = state.board.toMutableList().apply {
                            this[from] = null
                            this[dest] = Player.TWO
                        }
                        isMillAt(test, dest, Player.TWO)
                    }
                    millDest ?: destinations.randomOrNull()
                }
            }
            GamePhase.GAME_OVER -> null
        }
    }
}
