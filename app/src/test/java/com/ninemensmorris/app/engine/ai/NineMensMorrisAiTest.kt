package com.ninemensmorris.app.engine.ai

import com.ninemensmorris.app.engine.AiDifficulty
import com.ninemensmorris.app.engine.GameAction
import com.ninemensmorris.app.engine.GameConfig
import com.ninemensmorris.app.engine.GameState
import com.ninemensmorris.app.engine.GameStatus
import com.ninemensmorris.app.engine.NineMensMorrisEngine
import com.ninemensmorris.app.engine.Player
import com.ninemensmorris.app.engine.TurnAction
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class NineMensMorrisAiTest {

    @Test
    fun bitboardMoveGenerationMatchesEngineAcrossAllPhases() {
        val rng = Random(2026)
        for (flying in listOf(true, false)) {
            repeat(6) {
                var state = NineMensMorrisEngine.createInitialState(GameConfig(flyingEnabled = flying))
                var plies = 0
                while (!state.isGameOver && plies < 120) {
                    val expected = NineMensMorrisEngine.getLegalActions(state).toSet()
                    val actual = BitboardAiEngine.generateRootActionsForVerification(state)
                    assertEquals(
                        "Mismatch at ply $plies (flying=$flying, action=${state.turnAction})",
                        expected,
                        actual
                    )
                    val chosen = expected.elementAt(rng.nextInt(expected.size))
                    state = NineMensMorrisEngine.applyAction(state, chosen)
                    plies++
                }
            }
        }
    }

    @Test
    fun allDifficultiesReturnLegalActionsAcrossPhases() {
        val state = NineMensMorrisEngine.createInitialState()
        for (difficulty in AiDifficulty.entries) {
            val ai = NineMensMorrisAi(difficulty, Random(42), hardTimeBudgetMs = 150L)
            val action = ai.chooseActionBlocking(state)
            assertTrue(action in NineMensMorrisEngine.getLegalActions(state))
        }
    }

    @Test
    fun hardAiCompletesImmediateMillDuringPlacement() {
        // AI (Player.TWO) has pieces at 8 and 9; placing at 10 immediately forms mill (8, 9, 10)
        val board = MutableList<Player?>(24) { null }.apply {
            this[0] = Player.ONE
            this[4] = Player.ONE
            this[6] = Player.ONE
            this[8] = Player.TWO
            this[9] = Player.TWO
        }
        val state = GameState(
            board = board,
            currentPlayer = Player.TWO,
            unplacedOne = 6,
            unplacedTwo = 7,
            turnAction = TurnAction.PLACE,
            status = GameStatus.InProgress,
            config = GameConfig()
        )

        val ai = NineMensMorrisAi(AiDifficulty.HARD, Random(1), hardTimeBudgetMs = 250L)
        val action = ai.chooseActionBlocking(state)
        assertEquals(GameAction.Place(10), action)
    }

    @Test
    fun hardAiBlocksOpponentImmediateMillThreat() {
        // Opponent (Player.ONE) threatens mill (0, 1, 2) at 2; AI (Player.TWO) has no immediate mill
        val board = MutableList<Player?>(24) { null }.apply {
            this[0] = Player.ONE
            this[1] = Player.ONE
            this[12] = Player.TWO
            this[22] = Player.TWO
        }
        val state = GameState(
            board = board,
            currentPlayer = Player.TWO,
            unplacedOne = 7,
            unplacedTwo = 7,
            turnAction = TurnAction.PLACE,
            status = GameStatus.InProgress,
            config = GameConfig()
        )

        val ai = NineMensMorrisAi(AiDifficulty.HARD, Random(7), hardTimeBudgetMs = 250L)
        val action = ai.chooseActionBlocking(state)
        assertEquals(GameAction.Place(2), action)
    }

    @Test
    fun hardAiCapturesPieceToWinImmediately() {
        val board = MutableList<Player?>(24) { null }.apply {
            this[0] = Player.ONE
            this[4] = Player.ONE
            this[6] = Player.ONE
            this[8] = Player.TWO
            this[9] = Player.TWO
            this[10] = Player.TWO
            this[12] = Player.TWO
        }
        val state = GameState(
            board = board,
            currentPlayer = Player.TWO,
            unplacedOne = 0,
            unplacedTwo = 0,
            turnAction = TurnAction.CAPTURE,
            status = GameStatus.InProgress,
            config = GameConfig()
        )

        val ai = NineMensMorrisAi(AiDifficulty.HARD, Random(3), hardTimeBudgetMs = 200L)
        val action = ai.chooseActionBlocking(state)
        assertTrue(action is GameAction.Capture)
        val after = NineMensMorrisEngine.applyAction(state, action)
        assertTrue(after.status is GameStatus.Won)
        assertEquals(Player.TWO, (after.status as GameStatus.Won).winner)
    }

    @Test
    fun hardAiReachesDeepSearchWithinTimeBudget() {
        // Mid-game Phase 2 position (6 pieces vs 6 pieces)
        val board = MutableList<Player?>(24) { null }.apply {
            this[0] = Player.ONE
            this[1] = Player.ONE
            this[9] = Player.ONE
            this[14] = Player.ONE
            this[15] = Player.ONE
            this[21] = Player.ONE

            this[2] = Player.TWO
            this[3] = Player.TWO
            this[11] = Player.TWO
            this[12] = Player.TWO
            this[13] = Player.TWO
            this[18] = Player.TWO
        }
        val state = GameState(
            board = board,
            currentPlayer = Player.TWO,
            unplacedOne = 0,
            unplacedTwo = 0,
            turnAction = TurnAction.MOVE,
            status = GameStatus.InProgress,
            config = GameConfig()
        )

        val ai = NineMensMorrisAi(AiDifficulty.HARD, Random(10), hardTimeBudgetMs = 400L)
        val stats = ai.chooseActionWithStats(state)
        println("Bitboard Hard AI Phase 2: depth=${stats.depthReached}, nodes=${stats.nodesVisited}, score=${stats.score}, action=${stats.action}")
        assertTrue(
            "Expected Hard AI to reach at least depth 6 in Phase 2, got ${stats.depthReached}",
            stats.depthReached >= 6
        )
        assertTrue(stats.action in NineMensMorrisEngine.getLegalActions(state))
    }

    @Test
    fun hardAiBeatsEasyAiInHeadToHeadMatch() {
        var hardWins = 0
        var easyWins = 0

        for (gameIdx in 0 until 4) {
            val hardIsP1 = (gameIdx % 2 == 0)
            val hardAi = NineMensMorrisAi(AiDifficulty.HARD, Random(100 + gameIdx), hardTimeBudgetMs = 90L)
            val easyAi = NineMensMorrisAi(AiDifficulty.EASY, Random(200 + gameIdx))

            var state = NineMensMorrisEngine.createInitialState()
            var plies = 0
            while (!state.isGameOver && plies < 180) {
                val isHardTurn = (state.currentPlayer == Player.ONE) == hardIsP1
                val action = if (isHardTurn) hardAi.chooseActionBlocking(state) else easyAi.chooseActionBlocking(state)
                state = NineMensMorrisEngine.applyAction(state, action)
                plies++
            }
            val status = state.status
            if (status is GameStatus.Won) {
                val hardWon = (status.winner == Player.ONE) == hardIsP1
                if (hardWon) hardWins++ else easyWins++
            }
        }

        println("Hard vs Easy match (4 games): Hard=$hardWins, Easy=$easyWins")
        assertEquals("Hard AI should never lose to Easy AI", 0, easyWins)
        assertTrue("Hard AI should win the majority of games vs Easy AI (got $hardWins)", hardWins >= 3)
    }

    @Test
    fun hardAiHonorsCooperativeCancellationImmediately() {
        val state = NineMensMorrisEngine.createInitialState()
        val ai = NineMensMorrisAi(AiDifficulty.HARD, Random(5))
        var cancelled = false
        try {
            ai.chooseActionBlocking(state) { false }
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue("Expected AI search to abort immediately when cancelled", cancelled)
    }
}
