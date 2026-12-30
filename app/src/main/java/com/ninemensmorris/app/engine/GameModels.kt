package com.ninemensmorris.app.engine

enum class Player(val displayName: String) {
    ONE("Player 1"),
    TWO("Player 2");

    fun opponent(): Player = when (this) {
        ONE -> TWO
        TWO -> ONE
    }
}

/**
 * Per-player phase in Nine Men's Morris.
 * Note that Phase 3 (Flying) applies individually to whichever player has been reduced to 3 pieces.
 */
enum class PlayerPhase(val label: String) {
    PLACING("Placing"),
    MOVING("Moving"),
    FLYING("Flying")
}

/**
 * The concrete action required from [GameState.currentPlayer] right now.
 */
enum class TurnAction {
    PLACE,
    MOVE,
    CAPTURE
}

enum class WinReason(val description: String) {
    INSUFFICIENT_PIECES("Opponent reduced to fewer than 3 pieces"),
    NO_LEGAL_MOVES("Opponent has no legal moves remaining")
}

enum class DrawReason(val description: String) {
    THREEFOLD_REPETITION("Same board position repeated three times"),
    FIFTY_MOVES_NO_CAPTURE("50 full moves completed without a capture")
}

sealed interface GameStatus {
    data object InProgress : GameStatus
    data class Won(val winner: Player, val reason: WinReason) : GameStatus
    data class Draw(val reason: DrawReason) : GameStatus
}

/**
 * Planned AI difficulty tiers for future single-player mode.
 */
enum class AiDifficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard")
}

/**
 * Supported and planned game modes. LocalTwoPlayer is implemented first;
 * VsAi is modeled now so an AI controller plugs cleanly into the same ViewModel and engine.
 */
sealed interface GameMode {
    data object LocalTwoPlayer : GameMode
    data class VsAi(
        val difficulty: AiDifficulty,
        val aiPlayer: Player = Player.TWO
    ) : GameMode
}

data class GameConfig(
    val mode: GameMode = GameMode.LocalTwoPlayer,
    val flyingEnabled: Boolean = true
)

sealed interface GameAction {
    data class Place(val position: Int) : GameAction
    data class Move(val from: Int, val to: Int) : GameAction
    data class Capture(val position: Int) : GameAction
}

data class LastMoveInfo(
    val player: Player,
    val from: Int? = null,
    val to: Int? = null,
    val captured: Int? = null
)

/**
 * Extension point for future AI players (Easy / Medium / Hard) to consume immutable [GameState]
 * and emit a legal [GameAction].
 */
interface PlayerController {
    suspend fun chooseAction(state: GameState): GameAction
}

/**
 * Complete, immutable snapshot of a Nine Men's Morris game.
 */
data class GameState(
    val board: List<Player?>,
    val currentPlayer: Player,
    val unplacedOne: Int,
    val unplacedTwo: Int,
    val turnAction: TurnAction,
    val status: GameStatus,
    val config: GameConfig,
    val moveCount: Int = 0,
    val halfMovesWithoutCapture: Int = 0,
    val positionCounts: Map<String, Int> = emptyMap(),
    val lastFormedMills: List<Mill> = emptyList(),
    val lastMove: LastMoveInfo? = null
) {
    val isGameOver: Boolean
        get() = status !is GameStatus.InProgress

    fun unplacedCount(player: Player): Int = when (player) {
        Player.ONE -> unplacedOne
        Player.TWO -> unplacedTwo
    }

    fun onBoardCount(player: Player): Int = board.count { it == player }

    fun remainingTotalPieces(player: Player): Int =
        unplacedCount(player) + onBoardCount(player)

    fun lostPiecesCount(player: Player): Int =
        BoardTopology.PIECES_PER_PLAYER - remainingTotalPieces(player)

    fun phaseOf(player: Player): PlayerPhase = when {
        unplacedCount(player) > 0 -> PlayerPhase.PLACING
        config.flyingEnabled && onBoardCount(player) == 3 -> PlayerPhase.FLYING
        else -> PlayerPhase.MOVING
    }

    val currentPhase: PlayerPhase
        get() = phaseOf(currentPlayer)

    val isPlacementComplete: Boolean
        get() = unplacedOne == 0 && unplacedTwo == 0
}
