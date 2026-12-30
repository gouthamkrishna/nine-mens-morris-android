package com.ninemensmorris.app.engine

/**
 * Pure, stateless rules engine for Nine Men's Morris (Mills).
 *
 * Implements standard rules:
 * - Phase 1 (Placing): 9 pieces per player placed alternately on any empty intersection.
 * - Phase 2 (Moving): slide a piece along a board line to an adjacent empty intersection.
 * - Phase 3 (Flying, optional & enabled by default): when reduced to 3 pieces, a player may jump
 *   to any empty intersection on the board.
 * - Mills: forming a horizontal or vertical line of 3 allows removing 1 opponent piece.
 *   Pieces in an opponent's mill cannot be captured unless every opponent piece is in a mill.
 *   Forming two mills in one move still grants a single capture.
 * - Winning: reduce the opponent to fewer than 3 pieces (after placement) or leave them with
 *   no legal moves.
 * - Draws: threefold repetition or 50 full moves (100 plies) without a capture after placement.
 */
object NineMensMorrisEngine {
    const val FIFTY_MOVE_HALF_MOVE_LIMIT = 100
    const val THREEFOLD_REPETITION_LIMIT = 3

    fun createInitialState(config: GameConfig = GameConfig()): GameState = GameState(
        board = List(BoardTopology.POINT_COUNT) { null },
        currentPlayer = Player.ONE,
        unplacedOne = BoardTopology.PIECES_PER_PLAYER,
        unplacedTwo = BoardTopology.PIECES_PER_PLAYER,
        turnAction = TurnAction.PLACE,
        status = GameStatus.InProgress,
        config = config
    )

    fun isInMill(board: List<Player?>, position: Int, player: Player): Boolean {
        if (position !in 0 until BoardTopology.POINT_COUNT) return false
        if (board[position] != player) return false
        return BoardTopology.MILLS_BY_POINT[position].any { mill ->
            board[mill.a] == player && board[mill.b] == player && board[mill.c] == player
        }
    }

    fun formedMillsAt(board: List<Player?>, position: Int, player: Player): List<Mill> {
        if (position !in 0 until BoardTopology.POINT_COUNT) return emptyList()
        if (board[position] != player) return emptyList()
        return BoardTopology.MILLS_BY_POINT[position].filter { mill ->
            board[mill.a] == player && board[mill.b] == player && board[mill.c] == player
        }
    }

    fun allActiveMills(board: List<Player?>): List<Pair<Mill, Player>> {
        val result = mutableListOf<Pair<Mill, Player>>()
        for (mill in BoardTopology.MILLS) {
            val owner = board[mill.a] ?: continue
            if (board[mill.b] == owner && board[mill.c] == owner) {
                result.add(mill to owner)
            }
        }
        return result
    }

    /**
     * Returns all opponent piece indices that can legally be captured right now.
     * Pieces outside an opponent's mill must be chosen first; if all opponent pieces
     * are inside mills, any opponent piece on the board may be captured.
     */
    fun getCapturablePositions(state: GameState): Set<Int> {
        if (state.isGameOver || state.turnAction != TurnAction.CAPTURE) return emptySet()
        return capturablePositionsFor(state.board, state.currentPlayer.opponent())
    }

    private fun capturablePositionsFor(board: List<Player?>, targetPlayer: Player): Set<Int> {
        val opponentPositions = mutableListOf<Int>()
        val nonMillPositions = mutableSetOf<Int>()

        for (pos in 0 until BoardTopology.POINT_COUNT) {
            if (board[pos] == targetPlayer) {
                opponentPositions.add(pos)
                if (!isInMill(board, pos, targetPlayer)) {
                    nonMillPositions.add(pos)
                }
            }
        }
        return nonMillPositions.ifEmpty { opponentPositions.toSet() }
    }

    /**
     * Returns all valid target positions for moving the piece at [from].
     */
    fun getValidDestinations(state: GameState, from: Int): Set<Int> {
        if (state.isGameOver || state.turnAction != TurnAction.MOVE) return emptySet()
        if (from !in 0 until BoardTopology.POINT_COUNT) return emptySet()
        if (state.board[from] != state.currentPlayer) return emptySet()

        return destinationsFor(
            board = state.board,
            from = from,
            canFly = state.phaseOf(state.currentPlayer) == PlayerPhase.FLYING
        )
    }

    private fun destinationsFor(board: List<Player?>, from: Int, canFly: Boolean): Set<Int> {
        return if (canFly) {
            (0 until BoardTopology.POINT_COUNT).filterTo(mutableSetOf()) { board[it] == null }
        } else {
            BoardTopology.ADJACENCY[from].filterTo(mutableSetOf()) { board[it] == null }
        }
    }

    /**
     * Returns all board indices owned by the current player that have at least one legal move.
     */
    fun getMovablePositions(state: GameState): Set<Int> {
        if (state.isGameOver || state.turnAction != TurnAction.MOVE) return emptySet()
        val canFly = state.phaseOf(state.currentPlayer) == PlayerPhase.FLYING
        val result = mutableSetOf<Int>()
        for (pos in 0 until BoardTopology.POINT_COUNT) {
            if (state.board[pos] == state.currentPlayer &&
                destinationsFor(state.board, pos, canFly).isNotEmpty()
            ) {
                result.add(pos)
            }
        }
        return result
    }

    /**
     * Enumerates every legal [GameAction] from [state].
     * Useful both for validation and for future AI search algorithms.
     */
    fun getLegalActions(state: GameState): List<GameAction> {
        if (state.isGameOver) return emptyList()
        return when (state.turnAction) {
            TurnAction.PLACE -> {
                (0 until BoardTopology.POINT_COUNT)
                    .filter { state.board[it] == null }
                    .map { GameAction.Place(it) }
            }

            TurnAction.MOVE -> {
                val canFly = state.phaseOf(state.currentPlayer) == PlayerPhase.FLYING
                buildList {
                    for (from in 0 until BoardTopology.POINT_COUNT) {
                        if (state.board[from] == state.currentPlayer) {
                            for (to in destinationsFor(state.board, from, canFly)) {
                                add(GameAction.Move(from, to))
                            }
                        }
                    }
                }
            }

            TurnAction.CAPTURE -> {
                getCapturablePositions(state).sorted().map { GameAction.Capture(it) }
            }
        }
    }

    fun tryApplyAction(state: GameState, action: GameAction): GameState? = try {
        applyAction(state, action)
    } catch (_: IllegalArgumentException) {
        null
    }

    fun applyAction(state: GameState, action: GameAction): GameState {
        require(!state.isGameOver) { "Game is already over." }
        return when (action) {
            is GameAction.Place -> applyPlace(state, action.position)
            is GameAction.Move -> applyMove(state, action.from, action.to)
            is GameAction.Capture -> applyCapture(state, action.position)
        }
    }

    private fun applyPlace(state: GameState, position: Int): GameState {
        require(state.turnAction == TurnAction.PLACE) {
            "Cannot place a piece during ${state.turnAction}."
        }
        require(position in 0 until BoardTopology.POINT_COUNT) {
            "Position $position is out of bounds."
        }
        require(state.board[position] == null) {
            "Position $position is already occupied."
        }
        require(state.unplacedCount(state.currentPlayer) > 0) {
            "${state.currentPlayer} has no unplaced pieces left."
        }

        val nextBoard = state.board.toMutableList().apply { this[position] = state.currentPlayer }
        val nextUnplacedOne =
            if (state.currentPlayer == Player.ONE) state.unplacedOne - 1 else state.unplacedOne
        val nextUnplacedTwo =
            if (state.currentPlayer == Player.TWO) state.unplacedTwo - 1 else state.unplacedTwo

        val formed = formedMillsAt(nextBoard, position, state.currentPlayer)
        val canCapture = formed.isNotEmpty() &&
            capturablePositionsFor(nextBoard, state.currentPlayer.opponent()).isNotEmpty()

        val moveInfo = LastMoveInfo(player = state.currentPlayer, from = null, to = position)

        if (canCapture) {
            return state.copy(
                board = nextBoard,
                unplacedOne = nextUnplacedOne,
                unplacedTwo = nextUnplacedTwo,
                turnAction = TurnAction.CAPTURE,
                lastFormedMills = formed,
                lastMove = moveInfo
            )
        }

        return finalizeTurn(
            previous = state,
            nextBoard = nextBoard,
            nextUnplacedOne = nextUnplacedOne,
            nextUnplacedTwo = nextUnplacedTwo,
            didCapture = false,
            lastFormedMills = emptyList(),
            lastMove = moveInfo
        )
    }

    private fun applyMove(state: GameState, from: Int, to: Int): GameState {
        require(state.turnAction == TurnAction.MOVE) {
            "Cannot move a piece during ${state.turnAction}."
        }
        require(from in 0 until BoardTopology.POINT_COUNT && to in 0 until BoardTopology.POINT_COUNT) {
            "Move ($from -> $to) is out of bounds."
        }
        require(state.board[from] == state.currentPlayer) {
            "Position $from does not contain ${state.currentPlayer}'s piece."
        }
        require(state.board[to] == null) {
            "Destination $to is already occupied."
        }

        val canFly = state.phaseOf(state.currentPlayer) == PlayerPhase.FLYING
        if (!canFly) {
            require(to in BoardTopology.ADJACENCY[from]) {
                "Position $to is not adjacent to $from."
            }
        }

        val nextBoard = state.board.toMutableList().apply {
            this[from] = null
            this[to] = state.currentPlayer
        }

        val formed = formedMillsAt(nextBoard, to, state.currentPlayer)
        val canCapture = formed.isNotEmpty() &&
            capturablePositionsFor(nextBoard, state.currentPlayer.opponent()).isNotEmpty()

        val moveInfo = LastMoveInfo(player = state.currentPlayer, from = from, to = to)

        if (canCapture) {
            return state.copy(
                board = nextBoard,
                turnAction = TurnAction.CAPTURE,
                lastFormedMills = formed,
                lastMove = moveInfo
            )
        }

        return finalizeTurn(
            previous = state,
            nextBoard = nextBoard,
            nextUnplacedOne = state.unplacedOne,
            nextUnplacedTwo = state.unplacedTwo,
            didCapture = false,
            lastFormedMills = emptyList(),
            lastMove = moveInfo
        )
    }

    private fun applyCapture(state: GameState, position: Int): GameState {
        require(state.turnAction == TurnAction.CAPTURE) {
            "No capture is pending."
        }
        val capturable = getCapturablePositions(state)
        require(position in capturable) {
            "Position $position cannot be captured."
        }

        val nextBoard = state.board.toMutableList().apply { this[position] = null }
        val updatedLastMove = state.lastMove?.copy(captured = position)
            ?: LastMoveInfo(player = state.currentPlayer, captured = position)

        return finalizeTurn(
            previous = state,
            nextBoard = nextBoard,
            nextUnplacedOne = state.unplacedOne,
            nextUnplacedTwo = state.unplacedTwo,
            didCapture = true,
            lastFormedMills = state.lastFormedMills,
            lastMove = updatedLastMove
        )
    }

    private fun finalizeTurn(
        previous: GameState,
        nextBoard: List<Player?>,
        nextUnplacedOne: Int,
        nextUnplacedTwo: Int,
        didCapture: Boolean,
        lastFormedMills: List<Mill>,
        lastMove: LastMoveInfo
    ): GameState {
        val actingPlayer = previous.currentPlayer
        val nextPlayer = actingPlayer.opponent()
        val nextUnplacedForNext = if (nextPlayer == Player.ONE) nextUnplacedOne else nextUnplacedTwo
        val nextTurnAction = if (nextUnplacedForNext > 0) TurnAction.PLACE else TurnAction.MOVE
        val placementComplete = nextUnplacedOne == 0 && nextUnplacedTwo == 0

        val nextHalfMoves = when {
            !placementComplete -> 0
            didCapture -> 0
            else -> previous.halfMovesWithoutCapture + 1
        }

        val nextPositionCounts = if (placementComplete) {
            val key = positionKey(nextBoard, nextPlayer)
            previous.positionCounts.toMutableMap().apply {
                this[key] = (this[key] ?: 0) + 1
            }
        } else {
            emptyMap()
        }

        val nextStatus = evaluateGameStatus(
            board = nextBoard,
            actingPlayer = actingPlayer,
            nextPlayer = nextPlayer,
            nextUnplacedForNext = nextUnplacedForNext,
            placementComplete = placementComplete,
            config = previous.config,
            halfMovesWithoutCapture = nextHalfMoves,
            positionCounts = nextPositionCounts
        )

        return GameState(
            board = nextBoard,
            currentPlayer = nextPlayer,
            unplacedOne = nextUnplacedOne,
            unplacedTwo = nextUnplacedTwo,
            turnAction = nextTurnAction,
            status = nextStatus,
            config = previous.config,
            moveCount = previous.moveCount + 1,
            halfMovesWithoutCapture = nextHalfMoves,
            positionCounts = nextPositionCounts,
            lastFormedMills = lastFormedMills,
            lastMove = lastMove
        )
    }

    private fun evaluateGameStatus(
        board: List<Player?>,
        actingPlayer: Player,
        nextPlayer: Player,
        nextUnplacedForNext: Int,
        placementComplete: Boolean,
        config: GameConfig,
        halfMovesWithoutCapture: Int,
        positionCounts: Map<String, Int>
    ): GameStatus {
        // Win conditions apply once the next player has placed all of their pieces.
        if (nextUnplacedForNext == 0) {
            val nextOnBoard = board.count { it == nextPlayer }
            if (nextOnBoard < 3) {
                return GameStatus.Won(actingPlayer, WinReason.INSUFFICIENT_PIECES)
            }

            val nextCanFly = config.flyingEnabled && nextOnBoard == 3
            val hasAnyMove = (0 until BoardTopology.POINT_COUNT).any { pos ->
                board[pos] == nextPlayer && destinationsFor(board, pos, nextCanFly).isNotEmpty()
            }
            if (!hasAnyMove) {
                return GameStatus.Won(actingPlayer, WinReason.NO_LEGAL_MOVES)
            }
        }

        if (placementComplete) {
            if (halfMovesWithoutCapture >= FIFTY_MOVE_HALF_MOVE_LIMIT) {
                return GameStatus.Draw(DrawReason.FIFTY_MOVES_NO_CAPTURE)
            }
            val key = positionKey(board, nextPlayer)
            if ((positionCounts[key] ?: 0) >= THREEFOLD_REPETITION_LIMIT) {
                return GameStatus.Draw(DrawReason.THREEFOLD_REPETITION)
            }
        }

        return GameStatus.InProgress
    }

    private fun positionKey(board: List<Player?>, currentPlayer: Player): String {
        val sb = StringBuilder(BoardTopology.POINT_COUNT + 2)
        sb.append(if (currentPlayer == Player.ONE) '1' else '2')
        sb.append(':')
        for (cell in board) {
            sb.append(
                when (cell) {
                    Player.ONE -> '1'
                    Player.TWO -> '2'
                    null -> '.'
                }
            )
        }
        return sb.toString()
    }
}
