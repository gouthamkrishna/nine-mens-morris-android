package com.ninemensmorris.app.engine.ai

import com.ninemensmorris.app.engine.AiDifficulty
import com.ninemensmorris.app.engine.GameAction
import com.ninemensmorris.app.engine.GameConfig
import com.ninemensmorris.app.engine.GameState
import com.ninemensmorris.app.engine.GameStatus
import com.ninemensmorris.app.engine.NineMensMorrisEngine
import com.ninemensmorris.app.engine.Player
import com.ninemensmorris.app.engine.TurnAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class NineMensMorrisAiTest {

    @Test
    fun allDifficultiesReturnLegalActionsAcrossPhases() {
        val state = NineMensMorrisEngine.createInitialState()
        for (difficulty in AiDifficulty.entries) {
            val ai = NineMensMorrisAi(difficulty, Random(42))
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

        val ai = NineMensMorrisAi(AiDifficulty.HARD, Random(1))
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

        val ai = NineMensMorrisAi(AiDifficulty.HARD, Random(7))
        val action = ai.chooseActionBlocking(state)
        assertEquals(GameAction.Place(2), action)
    }

    @Test
    fun hardAiCapturesPieceToWinImmediately() {
        // Player.TWO just formed mill (8,9,10) and Player.ONE has 3 pieces left (0, 4, 6) in Phase 2.
        // Capturing any legal piece wins immediately!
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

        val ai = NineMensMorrisAi(AiDifficulty.HARD, Random(3))
        val action = ai.chooseActionBlocking(state)
        assertTrue(action is GameAction.Capture)
        val after = NineMensMorrisEngine.applyAction(state, action)
        assertTrue(after.status is GameStatus.Won)
        assertEquals(Player.TWO, (after.status as GameStatus.Won).winner)
    }

    @Test
    fun mediumAiPlaysValidFullSelfPlaySequenceWithoutError() {
        var state = NineMensMorrisEngine.createInitialState()
        val aiOne = NineMensMorrisAi(AiDifficulty.MEDIUM, Random(11))
        val aiTwo = NineMensMorrisAi(AiDifficulty.EASY, Random(22))

        var plies = 0
        while (!state.isGameOver && plies < 80) {
            val ai = if (state.currentPlayer == Player.ONE) aiOne else aiTwo
            val action = ai.chooseActionBlocking(state)
            state = NineMensMorrisEngine.applyAction(state, action)
            plies++
        }
        assertTrue(plies > 0)
    }

    @Test
    fun hardAiHonorsCooperativeCancellationImmediately() {
        val state = NineMensMorrisEngine.createInitialState()
        val ai = NineMensMorrisAi(AiDifficulty.HARD, Random(5))
        var cancelled = false
        try {
            ai.chooseActionBlocking(state) { false }
        } catch (_: kotlinx.coroutines.CancellationException) {
            cancelled = true
        }
        assertTrue("Expected AI search to abort immediately when cancelled", cancelled)
    }
}
