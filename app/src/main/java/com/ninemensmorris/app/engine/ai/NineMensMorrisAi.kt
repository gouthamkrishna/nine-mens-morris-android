package com.ninemensmorris.app.engine.ai

import com.ninemensmorris.app.engine.AiDifficulty
import com.ninemensmorris.app.engine.BoardTopology
import com.ninemensmorris.app.engine.GameAction
import com.ninemensmorris.app.engine.GameState
import com.ninemensmorris.app.engine.GameStatus
import com.ninemensmorris.app.engine.NineMensMorrisEngine
import com.ninemensmorris.app.engine.Player
import com.ninemensmorris.app.engine.PlayerController
import com.ninemensmorris.app.engine.PlayerPhase
import com.ninemensmorris.app.engine.TurnAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Minimax + Alpha-Beta AI player for Nine Men's Morris with three distinct difficulty levels:
 * - [AiDifficulty.EASY]: casual heuristic with high randomness so beginners can win reliably.
 * - [AiDifficulty.MEDIUM]: shallow alpha-beta search with slight variety among strong moves.
 * - [AiDifficulty.HARD]: deeper alpha-beta search with move ordering, mill/fork heuristics,
 *   mobility scoring, and tactical capture evaluation.
 */
class NineMensMorrisAi(
    val difficulty: AiDifficulty,
    private val random: Random = Random.Default
) : PlayerController {

    private companion object {
        const val WIN_SCORE = 100_000
        const val INF = 1_000_000

        // Strategic intersection weights: 4-way middle midpoints > 3-way outer/inner midpoints > corners
        val POSITION_WEIGHT = IntArray(BoardTopology.POINT_COUNT) { pos ->
            when (BoardTopology.ADJACENCY[pos].size) {
                4 -> 10
                3 -> 5
                else -> 2
            }
        }
    }

    override suspend fun chooseAction(state: GameState): GameAction = withContext(Dispatchers.Default) {
        chooseActionBlocking(state) { isActive }
    }

    fun chooseActionBlocking(
        state: GameState,
        isActiveCheck: () -> Boolean = { true }
    ): GameAction {
        val legalActions = NineMensMorrisEngine.getLegalActions(state)
        require(legalActions.isNotEmpty()) { "No legal actions available for AI." }
        if (legalActions.size == 1) return legalActions.first()

        return when (difficulty) {
            AiDifficulty.EASY -> chooseEasyAction(state, legalActions)
            AiDifficulty.MEDIUM -> chooseSearchAction(
                state = state,
                legalActions = legalActions,
                depth = 2,
                jitter = 18,
                nodeBudget = 6_000,
                isActiveCheck = isActiveCheck
            )

            AiDifficulty.HARD -> {
                val depth = determineHardDepth(state)
                chooseSearchAction(
                    state = state,
                    legalActions = legalActions,
                    depth = depth,
                    jitter = 2,
                    nodeBudget = 45_000,
                    isActiveCheck = isActiveCheck
                )
            }
        }
    }

    private fun determineHardDepth(state: GameState): Int {
        if (state.turnAction == TurnAction.CAPTURE) return 4
        val phase = state.currentPhase
        val oppPhase = state.phaseOf(state.currentPlayer.opponent())
        return when {
            phase == PlayerPhase.PLACING -> 3
            phase == PlayerPhase.FLYING || oppPhase == PlayerPhase.FLYING -> 3
            else -> 4
        }
    }

    private fun chooseEasyAction(state: GameState, legalActions: List<GameAction>): GameAction {
        if (random.nextFloat() < 0.50f) {
            val ordered = orderActions(state, legalActions)
            val topPool = ordered.take(min(3, ordered.size))
            return topPool[random.nextInt(topPool.size)]
        }
        return legalActions[random.nextInt(legalActions.size)]
    }

    private fun chooseSearchAction(
        state: GameState,
        legalActions: List<GameAction>,
        depth: Int,
        jitter: Int,
        nodeBudget: Int,
        isActiveCheck: () -> Boolean
    ): GameAction {
        val aiPlayer = state.currentPlayer
        val ordered = orderActions(state, legalActions)
        val counter = SearchBudget(nodeBudget)

        var bestScore = -INF
        val scoredActions = mutableListOf<Pair<GameAction, Int>>()

        var alpha = -INF
        val beta = INF

        for (action in ordered) {
            if (!isActiveCheck()) throw CancellationException("AI search cancelled")
            val next = NineMensMorrisEngine.applyAction(state, action)
            val nextDepth = if (next.turnAction == TurnAction.CAPTURE) depth else depth - 1
            val score = alphaBeta(
                state = next,
                depth = nextDepth,
                alpha = alpha,
                beta = beta,
                aiPlayer = aiPlayer,
                budget = counter,
                isActiveCheck = isActiveCheck
            )
            scoredActions.add(action to score)
            if (score > bestScore) {
                bestScore = score
            }
            alpha = max(alpha, bestScore - jitter)
        }

        val candidates = scoredActions.filter { it.second >= bestScore - jitter }
        return candidates[random.nextInt(candidates.size)].first
    }

    private fun alphaBeta(
        state: GameState,
        depth: Int,
        alpha: Int,
        beta: Int,
        aiPlayer: Player,
        budget: SearchBudget,
        isActiveCheck: () -> Boolean
    ): Int {
        budget.visited++
        if ((budget.visited and 0xFF) == 0 && !isActiveCheck()) {
            throw CancellationException("AI search cancelled")
        }

        when (val status = state.status) {
            is GameStatus.Won -> {
                return if (status.winner == aiPlayer) WIN_SCORE + depth else -WIN_SCORE - depth
            }

            is GameStatus.Draw -> return 0
            GameStatus.InProgress -> Unit
        }

        if (depth <= 0 || budget.exceeded) {
            return evaluate(state, aiPlayer)
        }

        val legalActions = NineMensMorrisEngine.getLegalActions(state)
        if (legalActions.isEmpty()) {
            return evaluate(state, aiPlayer)
        }

        val ordered = orderActions(state, legalActions)
        val isMaximizing = state.currentPlayer == aiPlayer
        var a = alpha
        var b = beta

        if (isMaximizing) {
            var value = -INF
            for (action in ordered) {
                val next = NineMensMorrisEngine.applyAction(state, action)
                val nextDepth = if (next.turnAction == TurnAction.CAPTURE) depth else depth - 1
                val score = alphaBeta(next, nextDepth, a, b, aiPlayer, budget, isActiveCheck)
                value = max(value, score)
                a = max(a, value)
                if (a >= b || budget.exceeded) break
            }
            return value
        } else {
            var value = INF
            for (action in ordered) {
                val next = NineMensMorrisEngine.applyAction(state, action)
                val nextDepth = if (next.turnAction == TurnAction.CAPTURE) depth else depth - 1
                val score = alphaBeta(next, nextDepth, a, b, aiPlayer, budget, isActiveCheck)
                value = min(value, score)
                b = min(b, value)
                if (b <= a || budget.exceeded) break
            }
            return value
        }
    }

    /**
     * Orders actions heuristically (immediate mills, blocking opponent mills, high-value captures,
     * and central junctions first) so Alpha-Beta prunes aggressively.
     */
    private fun orderActions(state: GameState, actions: List<GameAction>): List<GameAction> {
        val player = state.currentPlayer
        val opponent = player.opponent()
        val board = state.board

        return actions.sortedByDescending { action ->
            when (action) {
                is GameAction.Place -> {
                    var score = POSITION_WEIGHT[action.position]
                    if (wouldCompleteMill(board, action.position, player, ignorePos = -1)) score += 200
                    if (wouldCompleteMill(board, action.position, opponent, ignorePos = -1)) score += 120
                    score
                }

                is GameAction.Move -> {
                    var score = POSITION_WEIGHT[action.to] - POSITION_WEIGHT[action.from] / 2
                    if (wouldCompleteMill(board, action.to, player, ignorePos = action.from)) score += 220
                    if (wouldCompleteMill(board, action.to, opponent, ignorePos = -1)) score += 80
                    score
                }

                is GameAction.Capture -> {
                    var score = POSITION_WEIGHT[action.position] * 2
                    // Capturing a piece that threatens an opponent mill is high priority
                    for (mill in BoardTopology.MILLS_BY_POINT[action.position]) {
                        var oppCount = 0
                        var emptyCount = 0
                        for (pt in mill.points) {
                            when (board[pt]) {
                                opponent -> oppCount++
                                null -> emptyCount++
                                else -> Unit
                            }
                        }
                        if (oppCount == 2 && emptyCount == 1) score += 90
                    }
                    // Capturing mobile opponent pieces helps trap them
                    score += BoardTopology.ADJACENCY[action.position].count { board[it] == null } * 8
                    score
                }
            }
        }
    }

    private fun wouldCompleteMill(
        board: List<Player?>,
        targetPos: Int,
        player: Player,
        ignorePos: Int
    ): Boolean {
        return BoardTopology.MILLS_BY_POINT[targetPos].any { mill ->
            mill.points.all { pt ->
                pt == targetPos || (pt != ignorePos && board[pt] == player)
            }
        }
    }

    /**
     * Static board evaluation from [aiPlayer]'s perspective.
     */
    internal fun evaluate(state: GameState, aiPlayer: Player): Int {
        when (val status = state.status) {
            is GameStatus.Won -> return if (status.winner == aiPlayer) WIN_SCORE else -WIN_SCORE
            is GameStatus.Draw -> return 0
            GameStatus.InProgress -> Unit
        }

        val opp = aiPlayer.opponent()
        val board = state.board

        var score = 0

        // 1. Material difference (total pieces remaining in hand + on board)
        val aiPieces = state.remainingTotalPieces(aiPlayer)
        val oppPieces = state.remainingTotalPieces(opp)
        score += (aiPieces - oppPieces) * 180

        // 2. Pending capture bonus
        if (state.turnAction == TurnAction.CAPTURE) {
            score += if (state.currentPlayer == aiPlayer) 140 else -140
        }

        // 3. Mills, 2-piece threats (open lines), and double-threat forks
        var aiMills = 0
        var oppMills = 0
        var aiTwoInRow = 0
        var oppTwoInRow = 0
        val aiThreatTargets = IntArray(BoardTopology.POINT_COUNT)
        val oppThreatTargets = IntArray(BoardTopology.POINT_COUNT)

        for (mill in BoardTopology.MILLS) {
            var aiCount = 0
            var oppCount = 0
            var emptyPos = -1
            for (pt in mill.points) {
                when (board[pt]) {
                    aiPlayer -> aiCount++
                    opp -> oppCount++
                    null -> emptyPos = pt
                    else -> Unit
                }
            }
            when {
                aiCount == 3 -> aiMills++
                oppCount == 3 -> oppMills++
                aiCount == 2 && oppCount == 0 -> {
                    aiTwoInRow++
                    if (emptyPos >= 0) aiThreatTargets[emptyPos]++
                }

                oppCount == 2 && aiCount == 0 -> {
                    oppTwoInRow++
                    if (emptyPos >= 0) oppThreatTargets[emptyPos]++
                }
            }
        }

        score += (aiMills - oppMills) * 45
        score += (aiTwoInRow - oppTwoInRow) * 28

        // Double threats (an empty intersection completing 2 mills at once)
        for (pos in 0 until BoardTopology.POINT_COUNT) {
            if (aiThreatTargets[pos] >= 2) score += 65
            if (oppThreatTargets[pos] >= 2) score -= 65
        }

        // 4. Mobility, blocked pieces, and junction control
        var aiMobility = 0
        var oppMobility = 0
        var aiBlocked = 0
        var oppBlocked = 0
        var positional = 0

        for (pos in 0 until BoardTopology.POINT_COUNT) {
            val owner = board[pos] ?: continue
            val freeNeighbors = BoardTopology.ADJACENCY[pos].count { board[it] == null }
            if (owner == aiPlayer) {
                aiMobility += freeNeighbors
                if (freeNeighbors == 0) aiBlocked++
                positional += POSITION_WEIGHT[pos]
            } else {
                oppMobility += freeNeighbors
                if (freeNeighbors == 0) oppBlocked++
                positional -= POSITION_WEIGHT[pos]
            }
        }

        val mobilityWeight = if (state.isPlacementComplete) 14 else 6
        score += (aiMobility - oppMobility) * mobilityWeight
        score += (oppBlocked - aiBlocked) * 24
        score += positional

        return score
    }

    private class SearchBudget(private val limit: Int) {
        var visited: Int = 0
        val exceeded: Boolean
            get() = visited >= limit
    }
}
