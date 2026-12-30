package com.ninemensmorris.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NineMensMorrisEngineTest {

    @Test
    fun topologyInvariantsAreExact() {
        assertEquals(24, BoardTopology.POINTS.size)
        assertEquals(16, BoardTopology.MILLS.size)
        assertEquals(32, BoardTopology.EDGES.size)

        // Every point belongs to exactly 2 mills.
        for (pos in 0 until BoardTopology.POINT_COUNT) {
            assertEquals("Point $pos mill count", 2, BoardTopology.MILLS_BY_POINT[pos].size)
        }

        // Adjacency is symmetric and degrees match the 3-square board.
        var degreeSum = 0
        for (u in 0 until BoardTopology.POINT_COUNT) {
            val neighbors = BoardTopology.ADJACENCY[u]
            degreeSum += neighbors.size
            for (v in neighbors) {
                assertTrue("Adjacency $u <-> $v not symmetric", u in BoardTopology.ADJACENCY[v])
            }
        }
        assertEquals(64, degreeSum)

        // Spot-check degrees: corner (0) -> 2, outer midpoint (1) -> 3, middle midpoint (9) -> 4
        assertEquals(listOf(1, 7), BoardTopology.ADJACENCY[0])
        assertEquals(listOf(0, 2, 9), BoardTopology.ADJACENCY[1])
        assertEquals(listOf(1, 8, 10, 17), BoardTopology.ADJACENCY[9])
    }

    @Test
    fun placementAlternatesAndRejectsOccupiedPoint() {
        var state = NineMensMorrisEngine.createInitialState()
        assertEquals(Player.ONE, state.currentPlayer)
        assertEquals(TurnAction.PLACE, state.turnAction)
        assertEquals(9, state.unplacedOne)
        assertEquals(9, state.unplacedTwo)

        state = NineMensMorrisEngine.applyAction(state, GameAction.Place(0))
        assertEquals(Player.ONE, state.board[0])
        assertEquals(Player.TWO, state.currentPlayer)
        assertEquals(8, state.unplacedOne)
        assertEquals(9, state.unplacedTwo)

        // Cannot place on already occupied point
        assertNull(NineMensMorrisEngine.tryApplyAction(state, GameAction.Place(0)))

        state = NineMensMorrisEngine.applyAction(state, GameAction.Place(8))
        assertEquals(Player.TWO, state.board[8])
        assertEquals(Player.ONE, state.currentPlayer)
        assertEquals(8, state.unplacedTwo)
    }

    @Test
    fun formingMillAllowsCaptureAndProtectsOpponentMills() {
        var state = NineMensMorrisEngine.createInitialState()
        // P1 builds mill on (0, 1, 2); P2 builds mill on (8, 9, 10) plus a loose piece on 12
        state = NineMensMorrisEngine.applyAction(state, GameAction.Place(0))  // P1
        state = NineMensMorrisEngine.applyAction(state, GameAction.Place(8))  // P2
        state = NineMensMorrisEngine.applyAction(state, GameAction.Place(1))  // P1
        state = NineMensMorrisEngine.applyAction(state, GameAction.Place(9))  // P2
        state = NineMensMorrisEngine.applyAction(state, GameAction.Place(6))  // P1 (non-mill)
        state = NineMensMorrisEngine.applyAction(state, GameAction.Place(10)) // P2 completes mill (8,9,10)!

        assertEquals(TurnAction.CAPTURE, state.turnAction)
        assertEquals(Player.TWO, state.currentPlayer)
        assertEquals(setOf(0, 1, 6), NineMensMorrisEngine.getCapturablePositions(state))

        // P2 captures P1's piece at 6
        state = NineMensMorrisEngine.applyAction(state, GameAction.Capture(6))
        assertNull(state.board[6])
        assertEquals(Player.ONE, state.currentPlayer)
        assertEquals(TurnAction.PLACE, state.turnAction)

        // P1 places 16, P2 places loose piece 12, then P1 completes mill (0, 1, 2)
        state = NineMensMorrisEngine.applyAction(state, GameAction.Place(16))
        state = NineMensMorrisEngine.applyAction(state, GameAction.Place(12))
        state = NineMensMorrisEngine.applyAction(state, GameAction.Place(2))

        assertEquals(TurnAction.CAPTURE, state.turnAction)
        assertEquals(Player.ONE, state.currentPlayer)
        // P2 has mill (8,9,10) AND loose piece 12 -> ONLY 12 is capturable!
        assertEquals(setOf(12), NineMensMorrisEngine.getCapturablePositions(state))
        assertNull(NineMensMorrisEngine.tryApplyAction(state, GameAction.Capture(8)))

        state = NineMensMorrisEngine.applyAction(state, GameAction.Capture(12))
        assertNull(state.board[12])
        assertEquals(Player.TWO, state.currentPlayer)
    }

    @Test
    fun allOpponentPiecesInMillsMayBeCaptured() {
        // Construct state where P1 forms a mill and ALL of P2's pieces are inside mill (8, 9, 10)
        val board = MutableList<Player?>(24) { null }.apply {
            this[0] = Player.ONE
            this[1] = Player.ONE
            this[8] = Player.TWO
            this[9] = Player.TWO
            this[10] = Player.TWO
        }
        val state = GameState(
            board = board,
            currentPlayer = Player.ONE,
            unplacedOne = 5,
            unplacedTwo = 5,
            turnAction = TurnAction.PLACE,
            status = GameStatus.InProgress,
            config = GameConfig()
        )

        val afterMill = NineMensMorrisEngine.applyAction(state, GameAction.Place(2))
        assertEquals(TurnAction.CAPTURE, afterMill.turnAction)
        assertEquals(setOf(8, 9, 10), NineMensMorrisEngine.getCapturablePositions(afterMill))

        val afterCapture = NineMensMorrisEngine.applyAction(afterMill, GameAction.Capture(9))
        assertNull(afterCapture.board[9])
        // Still in Phase 1 (P2 has 5 unplaced pieces), so P2 does NOT lose yet!
        assertEquals(GameStatus.InProgress, afterCapture.status)
    }

    @Test
    fun doubleMillGrantsSingleCapture() {
        // P1 has pieces at 1, 2, 6, 7. Placing at 0 forms BOTH (0,1,2) and (6,7,0).
        val board = MutableList<Player?>(24) { null }.apply {
            this[1] = Player.ONE
            this[2] = Player.ONE
            this[6] = Player.ONE
            this[7] = Player.ONE
            this[8] = Player.TWO
            this[12] = Player.TWO
        }
        val state = GameState(
            board = board,
            currentPlayer = Player.ONE,
            unplacedOne = 4,
            unplacedTwo = 4,
            turnAction = TurnAction.PLACE,
            status = GameStatus.InProgress,
            config = GameConfig()
        )

        val afterPlace = NineMensMorrisEngine.applyAction(state, GameAction.Place(0))
        assertEquals(2, afterPlace.lastFormedMills.size)
        assertEquals(TurnAction.CAPTURE, afterPlace.turnAction)

        val afterCapture = NineMensMorrisEngine.applyAction(afterPlace, GameAction.Capture(8))
        // Immediately advances to Player.TWO after a single capture
        assertEquals(Player.TWO, afterCapture.currentPlayer)
        assertEquals(TurnAction.PLACE, afterCapture.turnAction)
    }

    @Test
    fun phaseTwoRestrictsMovesToAdjacentEmptyPoints() {
        val board = MutableList<Player?>(24) { null }.apply {
            this[0] = Player.ONE
            this[2] = Player.ONE
            this[4] = Player.ONE
            this[6] = Player.ONE
            this[8] = Player.TWO
            this[10] = Player.TWO
            this[12] = Player.TWO
            this[14] = Player.TWO
        }
        val state = GameState(
            board = board,
            currentPlayer = Player.ONE,
            unplacedOne = 0,
            unplacedTwo = 0,
            turnAction = TurnAction.MOVE,
            status = GameStatus.InProgress,
            config = GameConfig(flyingEnabled = true)
        )

        assertEquals(PlayerPhase.MOVING, state.phaseOf(Player.ONE))
        assertEquals(setOf(1, 7), NineMensMorrisEngine.getValidDestinations(state, 0))

        // Non-adjacent destination rejected
        assertNull(NineMensMorrisEngine.tryApplyAction(state, GameAction.Move(0, 9)))

        // Adjacent destination accepted
        val next = NineMensMorrisEngine.applyAction(state, GameAction.Move(0, 1))
        assertNull(next.board[0])
        assertEquals(Player.ONE, next.board[1])
        assertEquals(Player.TWO, next.currentPlayer)
    }

    @Test
    fun flyingAppliesOnlyToPlayerWithThreePiecesWhenEnabled() {
        val board = MutableList<Player?>(24) { null }.apply {
            // P1 has 3 pieces -> FLYING
            this[0] = Player.ONE
            this[4] = Player.ONE
            this[16] = Player.ONE
            // P2 has 4 pieces -> MOVING
            this[8] = Player.TWO
            this[10] = Player.TWO
            this[12] = Player.TWO
            this[14] = Player.TWO
        }
        val state = GameState(
            board = board,
            currentPlayer = Player.ONE,
            unplacedOne = 0,
            unplacedTwo = 0,
            turnAction = TurnAction.MOVE,
            status = GameStatus.InProgress,
            config = GameConfig(flyingEnabled = true)
        )

        assertEquals(PlayerPhase.FLYING, state.phaseOf(Player.ONE))
        assertEquals(PlayerPhase.MOVING, state.phaseOf(Player.TWO))

        // P1 can fly from 0 across the board to 20
        val afterFly = NineMensMorrisEngine.applyAction(state, GameAction.Move(0, 20))
        assertEquals(Player.ONE, afterFly.board[20])
        assertEquals(Player.TWO, afterFly.currentPlayer)

        // P2 still cannot fly (must move adjacent)
        assertNull(NineMensMorrisEngine.tryApplyAction(afterFly, GameAction.Move(8, 22)))
        assertNotNull(NineMensMorrisEngine.tryApplyAction(afterFly, GameAction.Move(8, 9)))
    }

    @Test
    fun winByReducingOpponentToTwoPieces() {
        val board = MutableList<Player?>(24) { null }.apply {
            this[0] = Player.ONE
            this[1] = Player.ONE
            this[3] = Player.ONE // moves 3 -> 2 to form mill (0,1,2)
            this[6] = Player.ONE
            this[8] = Player.TWO
            this[10] = Player.TWO
            this[12] = Player.TWO // 3 pieces left
        }
        val state = GameState(
            board = board,
            currentPlayer = Player.ONE,
            unplacedOne = 0,
            unplacedTwo = 0,
            turnAction = TurnAction.MOVE,
            status = GameStatus.InProgress,
            config = GameConfig(flyingEnabled = true)
        )

        val afterMove = NineMensMorrisEngine.applyAction(state, GameAction.Move(3, 2))
        assertEquals(TurnAction.CAPTURE, afterMove.turnAction)

        val afterCapture = NineMensMorrisEngine.applyAction(afterMove, GameAction.Capture(12))
        assertEquals(
            GameStatus.Won(Player.ONE, WinReason.INSUFFICIENT_PIECES),
            afterCapture.status
        )
        assertTrue(afterCapture.isGameOver)
    }

    @Test
    fun winByBlockingOpponentWithNoLegalMoves() {
        // P2 has 4 pieces completely surrounded so none can move once P1 moves into position 9.
        // P2 at 0 (neighbors 1,7), 2 (neighbors 1,3), 4 (neighbors 3,5), 6 (neighbors 5,7).
        // P1 at 1, 3, 5, 15 (moves 15 -> 7 to seal the last escape!).
        val board = MutableList<Player?>(24) { null }.apply {
            this[0] = Player.TWO
            this[2] = Player.TWO
            this[4] = Player.TWO
            this[6] = Player.TWO

            this[1] = Player.ONE
            this[3] = Player.ONE
            this[5] = Player.ONE
            this[15] = Player.ONE
        }
        val state = GameState(
            board = board,
            currentPlayer = Player.ONE,
            unplacedOne = 0,
            unplacedTwo = 0,
            turnAction = TurnAction.MOVE,
            status = GameStatus.InProgress,
            config = GameConfig(flyingEnabled = true)
        )

        val afterBlock = NineMensMorrisEngine.applyAction(state, GameAction.Move(15, 7))
        assertEquals(
            GameStatus.Won(Player.ONE, WinReason.NO_LEGAL_MOVES),
            afterBlock.status
        )
    }

    @Test
    fun flyingDisabledAllowsBlockingPlayerWithThreePieces() {
        // P2 has 3 pieces at 0, 2, 4 (all corners); P1 blocks 1, 3, 5, and moves 15 -> 7.
        val board = MutableList<Player?>(24) { null }.apply {
            this[0] = Player.TWO
            this[2] = Player.TWO
            this[4] = Player.TWO

            this[1] = Player.ONE
            this[3] = Player.ONE
            this[5] = Player.ONE
            this[15] = Player.ONE
        }
        val stateNoFly = GameState(
            board = board,
            currentPlayer = Player.ONE,
            unplacedOne = 0,
            unplacedTwo = 0,
            turnAction = TurnAction.MOVE,
            status = GameStatus.InProgress,
            config = GameConfig(flyingEnabled = false)
        )

        val afterBlock = NineMensMorrisEngine.applyAction(stateNoFly, GameAction.Move(15, 7))
        assertEquals(GameStatus.Won(Player.ONE, WinReason.NO_LEGAL_MOVES), afterBlock.status)

        // With flying enabled, P2 is NOT blocked because P2 can fly to any empty intersection.
        val stateWithFly = stateNoFly.copy(config = GameConfig(flyingEnabled = true))
        val afterBlockWithFly = NineMensMorrisEngine.applyAction(stateWithFly, GameAction.Move(15, 7))
        assertEquals(GameStatus.InProgress, afterBlockWithFly.status)
    }

    @Test
    fun threefoldRepetitionTriggersDraw() {
        val board = MutableList<Player?>(24) { null }.apply {
            this[0] = Player.ONE
            this[2] = Player.ONE
            this[4] = Player.ONE
            this[6] = Player.ONE
            this[8] = Player.TWO
            this[10] = Player.TWO
            this[12] = Player.TWO
            this[14] = Player.TWO
        }
        var state = GameState(
            board = board,
            currentPlayer = Player.ONE,
            unplacedOne = 0,
            unplacedTwo = 0,
            turnAction = TurnAction.MOVE,
            status = GameStatus.InProgress,
            config = GameConfig()
        )

        // Repeat a 4-ply cycle (P1: 0->1, P2: 8->9, P1: 1->0, P2: 9->8) three times
        repeat(3) {
            if (!state.isGameOver) state = NineMensMorrisEngine.applyAction(state, GameAction.Move(0, 1))
            if (!state.isGameOver) state = NineMensMorrisEngine.applyAction(state, GameAction.Move(8, 9))
            if (!state.isGameOver) state = NineMensMorrisEngine.applyAction(state, GameAction.Move(1, 0))
            if (!state.isGameOver) state = NineMensMorrisEngine.applyAction(state, GameAction.Move(9, 8))
        }

        assertEquals(GameStatus.Draw(DrawReason.THREEFOLD_REPETITION), state.status)
    }

    @Test
    fun breakAndReformMillGrantsFreshCapture() {
        val board = MutableList<Player?>(24) { null }.apply {
            // P1 has existing mill (0, 1, 2) plus piece at 6
            this[0] = Player.ONE
            this[1] = Player.ONE
            this[2] = Player.ONE
            this[6] = Player.ONE
            // P2 has 4 pieces
            this[8] = Player.TWO
            this[10] = Player.TWO
            this[12] = Player.TWO
            this[14] = Player.TWO
        }
        var state = GameState(
            board = board,
            currentPlayer = Player.ONE,
            unplacedOne = 0,
            unplacedTwo = 0,
            turnAction = TurnAction.MOVE,
            status = GameStatus.InProgress,
            config = GameConfig()
        )

        // P1 breaks mill (2 -> 3)
        state = NineMensMorrisEngine.applyAction(state, GameAction.Move(2, 3))
        assertEquals(Player.TWO, state.currentPlayer)
        assertFalse(NineMensMorrisEngine.isInMill(state.board, 0, Player.ONE))

        // P2 moves (8 -> 9)
        state = NineMensMorrisEngine.applyAction(state, GameAction.Move(8, 9))

        // P1 reforms mill (3 -> 2) -> must trigger CAPTURE!
        state = NineMensMorrisEngine.applyAction(state, GameAction.Move(3, 2))
        assertEquals(TurnAction.CAPTURE, state.turnAction)
        assertEquals(Player.ONE, state.currentPlayer)
        assertTrue(NineMensMorrisEngine.isInMill(state.board, 2, Player.ONE))
    }
}
