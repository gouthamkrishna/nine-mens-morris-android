package com.ninemensmorris.app.engine.ai

import com.ninemensmorris.app.engine.AiDifficulty
import com.ninemensmorris.app.engine.BoardTopology
import com.ninemensmorris.app.engine.GameAction
import com.ninemensmorris.app.engine.GameConfig
import com.ninemensmorris.app.engine.GameState
import com.ninemensmorris.app.engine.NineMensMorrisEngine
import com.ninemensmorris.app.engine.Player
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/**
 * Plays a full realistic match against Hard AI (with a strong tactical Medium challenger playing
 * as Player 1 vs Hard AI playing as Player 2 at full 650ms budget) and logs every move, depth,
 * node count, and board snapshot for gameplay analysis.
 */
class HardAiPlaytestTest {

    @Test
    fun playFullGameAgainstHardAiAndLogTranscript() {
        val challenger = NineMensMorrisAi(AiDifficulty.MEDIUM, Random(77))
        val hardAi = NineMensMorrisAi(AiDifficulty.HARD, Random(88), hardTimeBudgetMs = 650L)

        var state = NineMensMorrisEngine.createInitialState(GameConfig(flyingEnabled = true))
        val log = StringBuilder()
        log.appendLine("=== FULL PLAYTEST: Challenger (P1 / Medium) vs Hard AI (P2 / 650ms) ===")

        var ply = 0
        var hardTotalMs = 0L
        var hardMoveCount = 0
        var hardMinDepth = Int.MAX_VALUE
        var hardMaxDepth = 0
        var hardTotalDepth = 0
        var p1Mills = 0
        var p2Mills = 0

        while (!state.isGameOver && ply < 220) {
            ply++
            val actor = state.currentPlayer
            val t0 = System.nanoTime()
            val stats = if (actor == Player.ONE) {
                challenger.chooseActionWithStats(state)
            } else {
                hardAi.chooseActionWithStats(state)
            }
            val elapsedMs = (System.nanoTime() - t0) / 1_000_000L

            if (actor == Player.TWO) {
                hardTotalMs += elapsedMs
                hardMoveCount++
                if (stats.depthReached < hardMinDepth) hardMinDepth = stats.depthReached
                if (stats.depthReached > hardMaxDepth) hardMaxDepth = stats.depthReached
                hardTotalDepth += stats.depthReached
            }

            val label = if (actor == Player.ONE) "P1(Chal)" else "P2(HARD)"
            val actionStr = formatAction(stats.action)
            log.appendLine(
                String.format(
                    "Ply %3d | %-8s | %-7s | %-14s | d=%2d | nodes=%7d | score=%7d | %4dms | pieces=(%d+%d vs %d+%d)",
                    ply,
                    label,
                    state.currentPhase.name,
                    actionStr,
                    stats.depthReached,
                    stats.nodesVisited,
                    stats.score,
                    elapsedMs,
                    state.onBoardCount(Player.ONE),
                    state.unplacedOne,
                    state.onBoardCount(Player.TWO),
                    state.unplacedTwo
                )
            )

            val prevAction = state.turnAction
            state = NineMensMorrisEngine.applyAction(state, stats.action)
            if (state.lastFormedMills.isNotEmpty() && prevAction != com.ninemensmorris.app.engine.TurnAction.CAPTURE) {
                if (actor == Player.ONE) p1Mills++ else p2Mills++
            }
        }

        log.appendLine()
        log.appendLine("=== FINAL OUTCOME ===")
        log.appendLine("Status: ${state.status}")
        log.appendLine("Total plies: $ply, Total turns: ${state.moveCount}")
        log.appendLine("Mills formed: P1=$p1Mills, P2(HARD)=$p2Mills")
        if (hardMoveCount > 0) {
            log.appendLine(
                "Hard AI stats: moves=$hardMoveCount, avgTime=${hardTotalMs / hardMoveCount}ms, " +
                    "depth min=$hardMinDepth avg=${"%.1f".format(hardTotalDepth.toDouble() / hardMoveCount)} max=$hardMaxDepth"
            )
        }
        log.appendLine()
        log.appendLine(renderAsciiBoard(state))

        val outFile = File("build/outputs/hard_ai_playtest.txt")
        outFile.parentFile?.mkdirs()
        outFile.writeText(log.toString())

        assertTrue("Expected full game to reach completion", state.isGameOver)
    }

    private fun formatAction(action: GameAction): String = when (action) {
        is GameAction.Place -> "Place(${BoardTopology.POINTS[action.position].label})"
        is GameAction.Move -> "Move(${BoardTopology.POINTS[action.from].label}->${BoardTopology.POINTS[action.to].label})"
        is GameAction.Capture -> "Cap(${BoardTopology.POINTS[action.position].label})"
    }

    private fun renderAsciiBoard(state: GameState): String {
        fun ch(i: Int): Char = when (state.board[i]) {
            Player.ONE -> '1'
            Player.TWO -> '2'
            null -> '.'
        }
        return """
            ${ch(0)}--------${ch(1)}--------${ch(2)}
            |        |        |
            |  ${ch(8)}-----${ch(9)}-----${ch(10)}  |
            |  |     |     |  |
            |  |  ${ch(16)}--${ch(17)}--${ch(18)}  |  |
            |  |  |     |  |  |
            ${ch(7)}--${ch(15)}--${ch(23)}     ${ch(19)}--${ch(11)}--${ch(3)}
            |  |  |     |  |  |
            |  |  ${ch(22)}--${ch(21)}--${ch(20)}  |  |
            |  |     |     |  |
            |  ${ch(14)}-----${ch(13)}-----${ch(12)}  |
            |        |        |
            ${ch(6)}--------${ch(5)}--------${ch(4)}
        """.trimIndent()
    }
}
