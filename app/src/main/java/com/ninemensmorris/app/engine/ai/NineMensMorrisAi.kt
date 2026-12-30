package com.ninemensmorris.app.engine.ai

import com.ninemensmorris.app.engine.AiDifficulty
import com.ninemensmorris.app.engine.GameAction
import com.ninemensmorris.app.engine.GameState
import com.ninemensmorris.app.engine.NineMensMorrisEngine
import com.ninemensmorris.app.engine.PlayerController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Nine Men's Morris AI powered by [BitboardAiEngine]:
 * - [AiDifficulty.EASY]: casual beginner-friendly play (shallow 1-ply awareness + controlled mistakes).
 * - [AiDifficulty.MEDIUM]: tactical 3-ply bitboard search with light move variety.
 * - [AiDifficulty.HARD]: full iterative-deepening Negamax + Alpha-Beta (PVS) + Zobrist Transposition Table
 *   up to depth 12 within a 650ms time budget, typically reaching depth 7–10+ with double-mill shuttle
 *   and fork awareness.
 */
class NineMensMorrisAi(
    val difficulty: AiDifficulty,
    private val random: Random = Random.Default,
    private val hardTimeBudgetMs: Long = DEFAULT_HARD_TIME_MS
) : PlayerController {

    companion object {
        const val DEFAULT_HARD_TIME_MS = 650L
    }

    override suspend fun chooseAction(state: GameState): GameAction =
        chooseActionWithStatsAsync(state).action

    internal suspend fun chooseActionWithStatsAsync(state: GameState): BitboardAiEngine.SearchResult =
        withContext(Dispatchers.Default) {
            chooseActionWithStats(state) { isActive }
        }

    fun chooseActionBlocking(
        state: GameState,
        isActiveCheck: () -> Boolean = { true }
    ): GameAction = chooseActionWithStats(state, isActiveCheck).action

    internal fun chooseActionWithStats(
        state: GameState,
        isActiveCheck: () -> Boolean = { true }
    ): BitboardAiEngine.SearchResult {
        if (!isActiveCheck()) throw CancellationException("AI search cancelled")

        val legalActions = NineMensMorrisEngine.getLegalActions(state)
        require(legalActions.isNotEmpty()) { "No legal actions available for AI." }
        if (legalActions.size == 1) {
            return BitboardAiEngine.SearchResult(
                action = legalActions.first(),
                score = 0,
                depthReached = 1,
                nodesVisited = 1
            )
        }

        return when (difficulty) {
            AiDifficulty.EASY -> {
                if (random.nextFloat() < 0.45f) {
                    BitboardAiEngine.searchBestAction(
                        state = state,
                        maxDepth = 1,
                        timeLimitMs = 40L,
                        jitter = 90,
                        random = random,
                        isActiveCheck = isActiveCheck
                    )
                } else {
                    BitboardAiEngine.SearchResult(
                        action = legalActions[random.nextInt(legalActions.size)],
                        score = 0,
                        depthReached = 0,
                        nodesVisited = 1
                    )
                }
            }

            AiDifficulty.MEDIUM -> {
                BitboardAiEngine.searchBestAction(
                    state = state,
                    maxDepth = 3,
                    timeLimitMs = 150L,
                    jitter = 30,
                    random = random,
                    isActiveCheck = isActiveCheck
                )
            }

            AiDifficulty.HARD -> {
                BitboardAiEngine.searchBestAction(
                    state = state,
                    maxDepth = 12,
                    timeLimitMs = hardTimeBudgetMs,
                    jitter = 0,
                    random = random,
                    isActiveCheck = isActiveCheck
                )
            }
        }
    }
}
