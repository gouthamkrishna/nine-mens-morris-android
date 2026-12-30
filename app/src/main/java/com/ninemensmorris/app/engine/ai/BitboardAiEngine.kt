package com.ninemensmorris.app.engine.ai

import com.ninemensmorris.app.engine.BoardTopology
import com.ninemensmorris.app.engine.GameAction
import com.ninemensmorris.app.engine.GameState
import com.ninemensmorris.app.engine.Player
import com.ninemensmorris.app.engine.TurnAction
import kotlinx.coroutines.CancellationException
import kotlin.math.max
import kotlin.random.Random

/**
 * High-speed, allocation-minimal 24-bit bitboard search engine for Nine Men's Morris.
 *
 * Design highlights:
 * - Entire board state is represented as two 24-bit [Int] bitmasks (`p1Bits`, `p2Bits`).
 * - Atomic packed moves: `(type | from | to | capture)` packed into a single 32-bit [Int],
 *   so mill formation + capture is searched as one complete ply with zero horizon artifacts.
 * - Iterative Deepening Negamax + Alpha-Beta (PVS) with Principal Variation move ordering
 *   and killer moves.
 * - Fixed-size primitive-array Zobrist Transposition Table (~1 MB, zero GC churn).
 * - Rich Nine Men's Morris static evaluation: material, closed mills, actionable open mills,
 *   double-threat forks, double-mill shuttles, mobility, trapped pieces, and junction control.
 */
internal object BitboardAiEngine {

    const val ALL_24_MASK = (1 shl 24) - 1
    const val WIN_SCORE = 100_000
    const val MATE_THRESHOLD = 90_000
    const val INF = 1_000_000

    private const val MOVE_TYPE_PLACE = 0
    private const val MOVE_TYPE_MOVE = 1
    private const val MOVE_TYPE_CAPTURE_ONLY = 2
    private const val NO_POS = 31

    // Fixed-size Transposition Table: 65,536 entries (~1 MB total in primitive arrays)
    private const val TT_BITS = 16
    private const val TT_SIZE = 1 shl TT_BITS
    private const val TT_MASK = TT_SIZE - 1

    private const val TT_EXACT = 1
    private const val TT_LOWER = 2
    private const val TT_UPPER = 3

    private const val MAX_SEARCH_PLY = 32
    private const val MAX_MOVES_PER_PLY = 192

    // Precomputed bitmasks for all 16 mills
    val MILL_MASKS: IntArray = IntArray(BoardTopology.MILLS.size) { i ->
        val m = BoardTopology.MILLS[i]
        (1 shl m.a) or (1 shl m.b) or (1 shl m.c)
    }

    // For each point 0..23, the two mill bitmasks passing through it
    val MILL_MASK_0 = IntArray(24)
    val MILL_MASK_1 = IntArray(24)

    // For each point 0..23, bitmask of adjacent neighbors
    val ADJ_MASK = IntArray(24)

    // Strategic junction weights per phase
    val JUNCTION_WEIGHT_PHASE1 = IntArray(24)
    val JUNCTION_WEIGHT_PHASE2 = IntArray(24)

    // Deterministic Zobrist keys for incremental O(1) hashing
    private val ZOBRIST_P1 = LongArray(24)
    private val ZOBRIST_P2 = LongArray(24)
    private val ZOBRIST_UNPLACED_1 = LongArray(10)
    private val ZOBRIST_UNPLACED_2 = LongArray(10)
    private val ZOBRIST_SIDE_P2: Long
    private val ZOBRIST_FLYING: Long

    init {
        for (pos in 0 until 24) {
            val mills = BoardTopology.MILLS_BY_POINT[pos]
            MILL_MASK_0[pos] = (1 shl mills[0].a) or (1 shl mills[0].b) or (1 shl mills[0].c)
            MILL_MASK_1[pos] = (1 shl mills[1].a) or (1 shl mills[1].b) or (1 shl mills[1].c)

            var adj = 0
            for (n in BoardTopology.ADJACENCY[pos]) {
                adj = adj or (1 shl n)
            }
            ADJ_MASK[pos] = adj

            val degree = BoardTopology.ADJACENCY[pos].size
            JUNCTION_WEIGHT_PHASE1[pos] = when (degree) {
                4 -> 20
                3 -> 7
                else -> 1
            }
            JUNCTION_WEIGHT_PHASE2[pos] = when (degree) {
                4 -> 8
                3 -> 3
                else -> 0
            }
        }

        val rng = Random(0x5EED_9AA1_77B3_1234L)
        for (i in 0 until 24) {
            ZOBRIST_P1[i] = rng.nextLong()
            ZOBRIST_P2[i] = rng.nextLong()
        }
        for (i in 0..9) {
            ZOBRIST_UNPLACED_1[i] = rng.nextLong()
            ZOBRIST_UNPLACED_2[i] = rng.nextLong()
        }
        ZOBRIST_SIDE_P2 = rng.nextLong()
        ZOBRIST_FLYING = rng.nextLong()
    }

    data class SearchResult(
        val action: GameAction,
        val score: Int,
        val depthReached: Int,
        val nodesVisited: Int,
        val plannedCapture: Int? = null
    )

    // Packed move layout (20 bits):
    // bits 0..4:   to   (0..23, or 31 if none)
    // bits 5..9:   from (0..23, or 31 if none)
    // bits 10..14: cap  (0..23, or 31 if none)
    // bits 15..16: type (0=PLACE, 1=MOVE, 2=CAPTURE_ONLY)
    private fun packMove(type: Int, from: Int, to: Int, cap: Int): Int =
        (to and 0x1F) or
            ((from and 0x1F) shl 5) or
            ((cap and 0x1F) shl 10) or
            ((type and 0x3) shl 15)

    private fun moveTo(m: Int): Int = m and 0x1F
    private fun moveFrom(m: Int): Int = (m ushr 5) and 0x1F
    private fun moveCap(m: Int): Int = (m ushr 10) and 0x1F
    private fun moveType(m: Int): Int = (m ushr 15) and 0x3

    private fun decodeAction(packedMove: Int): GameAction = when (moveType(packedMove)) {
        MOVE_TYPE_PLACE -> GameAction.Place(moveTo(packedMove))
        MOVE_TYPE_MOVE -> GameAction.Move(moveFrom(packedMove), moveTo(packedMove))
        MOVE_TYPE_CAPTURE_ONLY -> GameAction.Capture(moveCap(packedMove))
        else -> error("Invalid packed move: $packedMove")
    }

    private fun isInMill(bits: Int, pos: Int): Boolean {
        val m0 = MILL_MASK_0[pos]
        if ((bits and m0) == m0) return true
        val m1 = MILL_MASK_1[pos]
        return (bits and m1) == m1
    }

    /**
     * Bitmask of all opponent pieces that are legally capturable.
     * Excludes pieces inside opponent mills unless every opponent piece is in a mill.
     */
    internal fun capturableMask(oppBits: Int): Int {
        var nonMill = 0
        var rem = oppBits
        while (rem != 0) {
            val pos = Integer.numberOfTrailingZeros(rem)
            rem = rem and (rem - 1)
            if (!isInMill(oppBits, pos)) {
                nonMill = nonMill or (1 shl pos)
            }
        }
        return if (nonMill != 0) nonMill else oppBits
    }

    private fun hasAnyMove(myBits: Int, oppBits: Int, myUnplaced: Int, flyingEnabled: Boolean): Boolean {
        val empty = ALL_24_MASK and (myBits or oppBits).inv()
        if (myUnplaced > 0) return empty != 0
        val count = Integer.bitCount(myBits)
        if (count < 3) return false
        if (flyingEnabled && count == 3) return empty != 0
        var rem = myBits
        while (rem != 0) {
            val pos = Integer.numberOfTrailingZeros(rem)
            rem = rem and (rem - 1)
            if ((ADJ_MASK[pos] and empty) != 0) return true
        }
        return false
    }

    private fun computeHash(
        p1: Int,
        p2: Int,
        u1: Int,
        u2: Int,
        sideIsP1: Boolean,
        flyingEnabled: Boolean
    ): Long {
        var h = ZOBRIST_UNPLACED_1[u1] xor ZOBRIST_UNPLACED_2[u2]
        if (!sideIsP1) h = h xor ZOBRIST_SIDE_P2
        if (flyingEnabled) h = h xor ZOBRIST_FLYING
        var r1 = p1
        while (r1 != 0) {
            val pos = Integer.numberOfTrailingZeros(r1)
            r1 = r1 and (r1 - 1)
            h = h xor ZOBRIST_P1[pos]
        }
        var r2 = p2
        while (r2 != 0) {
            val pos = Integer.numberOfTrailingZeros(r2)
            r2 = r2 and (r2 - 1)
            h = h xor ZOBRIST_P2[pos]
        }
        return h
    }

    /**
     * Generates all legal atomic full-turn moves for the side to move into [out] starting at [offset].
     * Returns the number of generated moves.
     */
    private fun generateMoves(
        myBits: Int,
        oppBits: Int,
        myUnplaced: Int,
        flyingEnabled: Boolean,
        out: IntArray,
        offset: Int
    ): Int {
        var count = 0
        val empty = ALL_24_MASK and (myBits or oppBits).inv()

        if (myUnplaced > 0) {
            var rem = empty
            while (rem != 0) {
                val to = Integer.numberOfTrailingZeros(rem)
                rem = rem and (rem - 1)
                val nextMy = myBits or (1 shl to)
                if (isInMill(nextMy, to) && oppBits != 0) {
                    var caps = capturableMask(oppBits)
                    while (caps != 0) {
                        val cap = Integer.numberOfTrailingZeros(caps)
                        caps = caps and (caps - 1)
                        out[offset + count++] = packMove(MOVE_TYPE_PLACE, NO_POS, to, cap)
                    }
                } else {
                    out[offset + count++] = packMove(MOVE_TYPE_PLACE, NO_POS, to, NO_POS)
                }
            }
            return count
        }

        val myCount = Integer.bitCount(myBits)
        if (myCount < 3) return 0
        val canFly = flyingEnabled && myCount == 3

        var pieces = myBits
        while (pieces != 0) {
            val from = Integer.numberOfTrailingZeros(pieces)
            pieces = pieces and (pieces - 1)
            val fromBit = 1 shl from
            var targets = if (canFly) empty else (ADJ_MASK[from] and empty)
            while (targets != 0) {
                val to = Integer.numberOfTrailingZeros(targets)
                targets = targets and (targets - 1)
                val nextMy = (myBits xor fromBit) or (1 shl to)
                if (isInMill(nextMy, to) && oppBits != 0) {
                    var caps = capturableMask(oppBits)
                    while (caps != 0) {
                        val cap = Integer.numberOfTrailingZeros(caps)
                        caps = caps and (caps - 1)
                        out[offset + count++] = packMove(MOVE_TYPE_MOVE, from, to, cap)
                    }
                } else {
                    out[offset + count++] = packMove(MOVE_TYPE_MOVE, from, to, NO_POS)
                }
            }
        }
        return count
    }

    /**
     * Public helper for unit tests to verify 100% move equivalence with [NineMensMorrisEngine].
     */
    internal fun generateRootActionsForVerification(state: GameState): Set<GameAction> {
        var p1 = 0
        var p2 = 0
        for (i in 0 until 24) {
            when (state.board[i]) {
                Player.ONE -> p1 = p1 or (1 shl i)
                Player.TWO -> p2 = p2 or (1 shl i)
                null -> Unit
            }
        }
        val sideIsP1 = state.currentPlayer == Player.ONE
        val myBits = if (sideIsP1) p1 else p2
        val oppBits = if (sideIsP1) p2 else p1

        val result = mutableSetOf<GameAction>()
        if (state.turnAction == TurnAction.CAPTURE) {
            var caps = capturableMask(oppBits)
            while (caps != 0) {
                val cap = Integer.numberOfTrailingZeros(caps)
                caps = caps and (caps - 1)
                result.add(GameAction.Capture(cap))
            }
            return result
        }

        val buf = IntArray(MAX_MOVES_PER_PLY)
        val n = generateMoves(
            myBits = myBits,
            oppBits = oppBits,
            myUnplaced = if (sideIsP1) state.unplacedOne else state.unplacedTwo,
            flyingEnabled = state.config.flyingEnabled,
            out = buf,
            offset = 0
        )
        for (i in 0 until n) {
            result.add(decodeAction(buf[i]))
        }
        return result
    }

    fun searchBestAction(
        state: GameState,
        maxDepth: Int,
        timeLimitMs: Long,
        jitter: Int,
        random: Random,
        isActiveCheck: () -> Boolean
    ): SearchResult {
        var p1 = 0
        var p2 = 0
        for (i in 0 until 24) {
            when (state.board[i]) {
                Player.ONE -> p1 = p1 or (1 shl i)
                Player.TWO -> p2 = p2 or (1 shl i)
                null -> Unit
            }
        }

        val sideIsP1 = state.currentPlayer == Player.ONE
        val flying = state.config.flyingEnabled
        val u1 = state.unplacedOne
        val u2 = state.unplacedTwo

        val ctx = SearchContext(
            flyingEnabled = flying,
            deadlineNanos = System.nanoTime() + timeLimitMs * 1_000_000L,
            isActiveCheck = isActiveCheck
        )

        val rootMoves = IntArray(MAX_MOVES_PER_PLY)
        val rootMoveCount: Int
        if (state.turnAction == TurnAction.CAPTURE) {
            val oppBits = if (sideIsP1) p2 else p1
            var caps = capturableMask(oppBits)
            var c = 0
            while (caps != 0) {
                val cap = Integer.numberOfTrailingZeros(caps)
                caps = caps and (caps - 1)
                rootMoves[c++] = packMove(MOVE_TYPE_CAPTURE_ONLY, NO_POS, NO_POS, cap)
            }
            rootMoveCount = c
        } else {
            rootMoveCount = generateMoves(
                myBits = if (sideIsP1) p1 else p2,
                oppBits = if (sideIsP1) p2 else p1,
                myUnplaced = if (sideIsP1) u1 else u2,
                flyingEnabled = flying,
                out = rootMoves,
                offset = 0
            )
        }

        require(rootMoveCount > 0) { "No legal moves found for bitboard AI." }
        if (rootMoveCount == 1) {
            return SearchResult(
                action = decodeAction(rootMoves[0]),
                score = 0,
                depthReached = 1,
                nodesVisited = 1
            )
        }

        // Track already-seen position hashes from the real game to avoid accidental draw repetitions when ahead
        val rootSeenTwice = HashSet<Long>()
        if (state.isPlacementComplete) {
            for ((key, cnt) in state.positionCounts) {
                if (cnt >= 2) {
                    parsePositionKeyHash(key, flying)?.let { rootSeenTwice.add(it) }
                }
            }
        }
        ctx.repetitionRiskHashes = rootSeenTwice

        // On an empty board, the four 4-way center junctions (9, 11, 13, 15) are rotationally identical.
        if (p1 == 0 && p2 == 0 && state.turnAction == TurnAction.PLACE && jitter == 0) {
            val centers = intArrayOf(9, 11, 13, 15)
            return SearchResult(
                action = GameAction.Place(centers[random.nextInt(centers.size)]),
                score = 0,
                depthReached = 1,
                nodesVisited = 1
            )
        }

        val rootHash = computeHash(p1, p2, u1, u2, sideIsP1, flying)
        val depthScores = IntArray(rootMoveCount)
        val completedScores = IntArray(rootMoveCount)
        val completedOrder = IntArray(rootMoveCount)
        var completedBestMove = rootMoves[0]
        var completedBestScore = 0
        var completedDepth = 0

        // Order initial root moves heuristically before depth 1
        orderMoveRange(
            moves = rootMoves,
            scores = ctx.orderScratch,
            offset = 0,
            count = rootMoveCount,
            myBits = if (sideIsP1) p1 else p2,
            oppBits = if (sideIsP1) p2 else p1,
            pvMove = 0,
            killer1 = 0,
            killer2 = 0
        )

        val cappedMaxDepth = maxDepth.coerceIn(1, MAX_SEARCH_PLY - 2)

        // Iterative Deepening: depth 1 -> 2 -> ... -> maxDepth until time budget expires
        for (depth in 1..cappedMaxDepth) {
            var bestMoveThisDepth = rootMoves[0]
            var bestScoreThisDepth = -INF
            var alpha = -INF
            val beta = INF
            var aborted = false

            // Keep previous depth's best move at index 0 for optimal alpha-beta pruning
            if (depth > 1) {
                promoteMoveToFront(rootMoves, rootMoveCount, completedBestMove)
            }

            for (i in 0 until rootMoveCount) {
                val m = rootMoves[i]
                val score = try {
                    evaluateRootChild(
                        ctx = ctx,
                        p1 = p1,
                        p2 = p2,
                        u1 = u1,
                        u2 = u2,
                        sideIsP1 = sideIsP1,
                        hash = rootHash,
                        move = m,
                        depth = depth - 1,
                        alpha = alpha,
                        beta = beta,
                        usePvs = i > 0 && jitter == 0
                    )
                } catch (_: SearchTimeoutException) {
                    aborted = true
                    break
                }

                depthScores[i] = score
                if (score > bestScoreThisDepth) {
                    bestScoreThisDepth = score
                    bestMoveThisDepth = m
                }
                alpha = if (jitter == 0) {
                    max(alpha, bestScoreThisDepth)
                } else {
                    // Leave a 1-point margin below the jitter window so fail-lows stay strictly below threshold
                    max(alpha, bestScoreThisDepth - jitter - 1)
                }
            }

            if (aborted) {
                break
            }

            completedDepth = depth
            completedBestMove = bestMoveThisDepth
            completedBestScore = bestScoreThisDepth
            System.arraycopy(rootMoves, 0, completedOrder, 0, rootMoveCount)
            System.arraycopy(depthScores, 0, completedScores, 0, rootMoveCount)

            // Stop early if we found a forced win or forced loss at this depth
            if (bestScoreThisDepth >= MATE_THRESHOLD || bestScoreThisDepth <= -MATE_THRESHOLD) {
                break
            }

            // Don't start another depth if more than 55% of time budget is already spent
            if (depth >= 2 && ctx.isPastSoftDeadline()) {
                break
            }
        }

        // For Hard (jitter == 0), always play the exact PV best move (PVS fail-lows can equal alpha).
        // For Easy/Medium (jitter > 0), sample among moves strictly inside the jitter window.
        val chosenPacked = if (jitter > 0 && completedDepth > 0) {
            val threshold = completedBestScore - jitter
            var candidateCount = 0
            val candidates = IntArray(rootMoveCount)
            for (i in 0 until rootMoveCount) {
                if (completedScores[i] >= threshold) {
                    candidates[candidateCount++] = completedOrder[i]
                }
            }
            if (candidateCount > 0) {
                candidates[random.nextInt(candidateCount)]
            } else {
                completedBestMove
            }
        } else {
            completedBestMove
        }

        val capPos = moveCap(chosenPacked)
        val plannedCap = if (moveType(chosenPacked) != MOVE_TYPE_CAPTURE_ONLY && capPos != NO_POS) {
            capPos
        } else {
            null
        }

        return SearchResult(
            action = decodeAction(chosenPacked),
            score = completedBestScore,
            depthReached = completedDepth.coerceAtLeast(1),
            nodesVisited = ctx.nodesVisited,
            plannedCapture = plannedCap
        )
    }

    private fun evaluateRootChild(
        ctx: SearchContext,
        p1: Int,
        p2: Int,
        u1: Int,
        u2: Int,
        sideIsP1: Boolean,
        hash: Long,
        move: Int,
        depth: Int,
        alpha: Int,
        beta: Int,
        usePvs: Boolean
    ): Int {
        var np1 = p1
        var np2 = p2
        var nu1 = u1
        var nu2 = u2
        var nhash = hash xor ZOBRIST_SIDE_P2

        val type = moveType(move)
        val from = moveFrom(move)
        val to = moveTo(move)
        val cap = moveCap(move)

        if (sideIsP1) {
            when (type) {
                MOVE_TYPE_PLACE -> {
                    np1 = np1 or (1 shl to)
                    nhash = nhash xor ZOBRIST_P1[to] xor ZOBRIST_UNPLACED_1[nu1] xor ZOBRIST_UNPLACED_1[nu1 - 1]
                    nu1--
                }

                MOVE_TYPE_MOVE -> {
                    np1 = (np1 xor (1 shl from)) or (1 shl to)
                    nhash = nhash xor ZOBRIST_P1[from] xor ZOBRIST_P1[to]
                }

                MOVE_TYPE_CAPTURE_ONLY -> Unit
            }
            if (cap != NO_POS) {
                np2 = np2 xor (1 shl cap)
                nhash = nhash xor ZOBRIST_P2[cap]
            }
        } else {
            when (type) {
                MOVE_TYPE_PLACE -> {
                    np2 = np2 or (1 shl to)
                    nhash = nhash xor ZOBRIST_P2[to] xor ZOBRIST_UNPLACED_2[nu2] xor ZOBRIST_UNPLACED_2[nu2 - 1]
                    nu2--
                }

                MOVE_TYPE_MOVE -> {
                    np2 = (np2 xor (1 shl from)) or (1 shl to)
                    nhash = nhash xor ZOBRIST_P2[from] xor ZOBRIST_P2[to]
                }

                MOVE_TYPE_CAPTURE_ONLY -> Unit
            }
            if (cap != NO_POS) {
                np1 = np1 xor (1 shl cap)
                nhash = nhash xor ZOBRIST_P1[cap]
            }
        }

        // Slight contempt against stepping into a known threefold repetition if ahead
        if (nu1 == 0 && nu2 == 0 && nhash in ctx.repetitionRiskHashes) {
            return 0
        }

        ctx.pathHashes[0] = hash
        ctx.pathHashes[1] = nhash

        return if (usePvs && depth >= 2) {
            var score = -negamax(ctx, np1, np2, nu1, nu2, !sideIsP1, nhash, depth, -(alpha + 1), -alpha, 1)
            if (score > alpha && score < beta) {
                score = -negamax(ctx, np1, np2, nu1, nu2, !sideIsP1, nhash, depth, -beta, -alpha, 1)
            }
            score
        } else {
            -negamax(ctx, np1, np2, nu1, nu2, !sideIsP1, nhash, depth, -beta, -alpha, 1)
        }
    }

    private fun negamax(
        ctx: SearchContext,
        p1: Int,
        p2: Int,
        u1: Int,
        u2: Int,
        sideIsP1: Boolean,
        hash: Long,
        depth: Int,
        alphaInit: Int,
        betaInit: Int,
        ply: Int
    ): Int {
        ctx.nodesVisited++
        if ((ctx.nodesVisited and 0x3FF) == 0) {
            if (!ctx.isActiveCheck()) throw CancellationException("AI search cancelled")
            if (System.nanoTime() >= ctx.deadlineNanos) throw SearchTimeoutException()
        }

        val myBits = if (sideIsP1) p1 else p2
        val oppBits = if (sideIsP1) p2 else p1
        val myUnplaced = if (sideIsP1) u1 else u2
        val oppUnplaced = if (sideIsP1) u2 else u1

        // 1. Terminal check for the side to move
        if (myUnplaced == 0) {
            val myCount = Integer.bitCount(myBits)
            if (myCount < 3 || !hasAnyMove(myBits, oppBits, 0, ctx.flyingEnabled)) {
                return -WIN_SCORE + ply
            }
        }

        // 2. Repetition check along the current search path (after placement)
        if (u1 == 0 && u2 == 0) {
            var back = ply - 2
            while (back >= 0) {
                if (ctx.pathHashes[back] == hash) return 0
                back -= 2
            }
        }

        // 3. Leaf evaluation
        if (depth <= 0 || ply >= MAX_SEARCH_PLY - 1) {
            return evaluateBitboard(myBits, oppBits, myUnplaced, oppUnplaced, ctx.flyingEnabled)
        }

        var alpha = alphaInit
        var beta = betaInit
        val origAlpha = alpha

        // 4. Transposition table lookup
        val ttIdx = (hash and TT_MASK.toLong()).toInt()
        var ttMove = 0
        val ttMetaEntry = ctx.ttMeta[ttIdx]
        val ttFlag = (ttMetaEntry ushr 22) and 0x3
        if (ttFlag != 0 && ctx.ttHash[ttIdx] == hash) {
            val ttDepth = (ttMetaEntry ushr 24) and 0xFF
            ttMove = ttMetaEntry and 0x3FFFF
            if (ttDepth >= depth) {
                val ttScore = decodeTtScore(ctx.ttValue[ttIdx], ply)
                when (ttFlag) {
                    TT_EXACT -> return ttScore
                    TT_LOWER -> alpha = max(alpha, ttScore)
                    TT_UPPER -> beta = if (ttScore < beta) ttScore else beta
                }
                if (alpha >= beta) return ttScore
            }
        }

        // 5. Generate & order moves into flat per-ply scratch buffer (zero allocations!)
        val offset = ply * MAX_MOVES_PER_PLY
        val moveCount = generateMoves(myBits, oppBits, myUnplaced, ctx.flyingEnabled, ctx.moveBuf, offset)
        if (moveCount == 0) {
            return -WIN_SCORE + ply
        }

        orderMoveRange(
            moves = ctx.moveBuf,
            scores = ctx.orderScratch,
            offset = offset,
            count = moveCount,
            myBits = myBits,
            oppBits = oppBits,
            pvMove = ttMove,
            killer1 = ctx.killer1[ply],
            killer2 = ctx.killer2[ply]
        )

        var bestScore = -INF
        var bestMove = ctx.moveBuf[offset]

        for (i in 0 until moveCount) {
            val m = ctx.moveBuf[offset + i]
            val type = moveType(m)
            val from = moveFrom(m)
            val to = moveTo(m)
            val cap = moveCap(m)

            var np1 = p1
            var np2 = p2
            var nu1 = u1
            var nu2 = u2
            var nhash = hash xor ZOBRIST_SIDE_P2

            if (sideIsP1) {
                if (type == MOVE_TYPE_PLACE) {
                    np1 = np1 or (1 shl to)
                    nhash = nhash xor ZOBRIST_P1[to] xor ZOBRIST_UNPLACED_1[nu1] xor ZOBRIST_UNPLACED_1[nu1 - 1]
                    nu1--
                } else {
                    np1 = (np1 xor (1 shl from)) or (1 shl to)
                    nhash = nhash xor ZOBRIST_P1[from] xor ZOBRIST_P1[to]
                }
                if (cap != NO_POS) {
                    np2 = np2 xor (1 shl cap)
                    nhash = nhash xor ZOBRIST_P2[cap]
                }
            } else {
                if (type == MOVE_TYPE_PLACE) {
                    np2 = np2 or (1 shl to)
                    nhash = nhash xor ZOBRIST_P2[to] xor ZOBRIST_UNPLACED_2[nu2] xor ZOBRIST_UNPLACED_2[nu2 - 1]
                    nu2--
                } else {
                    np2 = (np2 xor (1 shl from)) or (1 shl to)
                    nhash = nhash xor ZOBRIST_P2[from] xor ZOBRIST_P2[to]
                }
                if (cap != NO_POS) {
                    np1 = np1 xor (1 shl cap)
                    nhash = nhash xor ZOBRIST_P1[cap]
                }
            }

            ctx.pathHashes[ply + 1] = nhash

            val score = if (i == 0) {
                -negamax(ctx, np1, np2, nu1, nu2, !sideIsP1, nhash, depth - 1, -beta, -alpha, ply + 1)
            } else {
                // Principal Variation Search (zero-window scout followed by full re-search if needed)
                var s = -negamax(ctx, np1, np2, nu1, nu2, !sideIsP1, nhash, depth - 1, -(alpha + 1), -alpha, ply + 1)
                if (s > alpha && s < beta) {
                    s = -negamax(ctx, np1, np2, nu1, nu2, !sideIsP1, nhash, depth - 1, -beta, -alpha, ply + 1)
                }
                s
            }

            if (score > bestScore) {
                bestScore = score
                bestMove = m
            }
            if (score > alpha) {
                alpha = score
            }
            if (alpha >= beta) {
                // Record killer move for quiet moves that caused a beta cutoff
                if (cap == NO_POS && ctx.killer1[ply] != m) {
                    ctx.killer2[ply] = ctx.killer1[ply]
                    ctx.killer1[ply] = m
                }
                break
            }
        }

        // 6. Store in Transposition Table
        val flag = when {
            bestScore <= origAlpha -> TT_UPPER
            bestScore >= beta -> TT_LOWER
            else -> TT_EXACT
        }
        ctx.ttHash[ttIdx] = hash
        ctx.ttValue[ttIdx] = encodeTtScore(bestScore, ply)
        ctx.ttMeta[ttIdx] = ((depth and 0xFF) shl 24) or ((flag and 0x3) shl 22) or (bestMove and 0x3FFFF)

        return bestScore
    }

    private fun encodeTtScore(score: Int, ply: Int): Int = when {
        score >= MATE_THRESHOLD -> score + ply
        score <= -MATE_THRESHOLD -> score - ply
        else -> score
    }

    private fun decodeTtScore(score: Int, ply: Int): Int = when {
        score >= MATE_THRESHOLD -> score - ply
        score <= -MATE_THRESHOLD -> score + ply
        else -> score
    }

    private fun promoteMoveToFront(moves: IntArray, count: Int, target: Int) {
        for (i in 1 until count) {
            if (moves[i] == target) {
                System.arraycopy(moves, 0, moves, 1, i)
                moves[0] = target
                return
            }
        }
    }

    /**
     * In-place insertion sort of moves[offset until offset + count] by tactical priority.
     * Insertion sort on primitive arrays has zero allocations and is blazingly fast for ~10-40 moves.
     */
    private fun orderMoveRange(
        moves: IntArray,
        scores: IntArray,
        offset: Int,
        count: Int,
        myBits: Int,
        oppBits: Int,
        pvMove: Int,
        killer1: Int,
        killer2: Int
    ) {
        for (i in 0 until count) {
            val m = moves[offset + i]
            var s = 0
            if (m == pvMove) {
                s = 1_000_000
            } else {
                val cap = moveCap(m)
                val to = moveTo(m)
                val from = moveFrom(m)
                if (cap != NO_POS) {
                    s += 50_000 + JUNCTION_WEIGHT_PHASE1[cap] * 25
                    // Bonus for breaking an opponent 2-in-a-row threat with the capture
                    if (isPartOfTwoInRow(oppBits, myBits, cap)) s += 8_000
                }
                if (to != NO_POS) {
                    s += JUNCTION_WEIGHT_PHASE1[to] * 10
                    // Blocking an opponent's open 2-in-a-row is top quiet priority
                    if (isInMill(oppBits or (1 shl to), to)) s += 15_000
                }
                if (from != NO_POS) {
                    s -= JUNCTION_WEIGHT_PHASE1[from] * 3
                }
                if (m == killer1) s += 6_000
                else if (m == killer2) s += 4_000
            }
            scores[i] = s
        }

        // In-place descending insertion sort
        for (i in 1 until count) {
            val keyMove = moves[offset + i]
            val keyScore = scores[i]
            var j = i - 1
            while (j >= 0 && scores[j] < keyScore) {
                moves[offset + j + 1] = moves[offset + j]
                scores[j + 1] = scores[j]
                j--
            }
            moves[offset + j + 1] = keyMove
            scores[j + 1] = keyScore
        }
    }

    private fun isPartOfTwoInRow(targetBits: Int, blockerBits: Int, pos: Int): Boolean {
        val m0 = MILL_MASK_0[pos]
        if ((blockerBits and m0) == 0 && Integer.bitCount(targetBits and m0) == 2) return true
        val m1 = MILL_MASK_1[pos]
        return (blockerBits and m1) == 0 && Integer.bitCount(targetBits and m1) == 2
    }

    /**
     * Master-grade Nine Men's Morris static evaluation from the side-to-move's perspective.
     * Zero heap allocations (pure bitwise & integer arithmetic).
     */
    internal fun evaluateBitboard(
        myBits: Int,
        oppBits: Int,
        myUnplaced: Int,
        oppUnplaced: Int,
        flyingEnabled: Boolean
    ): Int {
        val myOnBoard = Integer.bitCount(myBits)
        val oppOnBoard = Integer.bitCount(oppBits)
        val myTotal = myOnBoard + myUnplaced
        val oppTotal = oppOnBoard + oppUnplaced

        val empty = ALL_24_MASK and (myBits or oppBits).inv()
        val isPlacing = myUnplaced > 0 || oppUnplaced > 0
        val myFlying = flyingEnabled && myUnplaced == 0 && myOnBoard == 3
        val oppFlying = flyingEnabled && oppUnplaced == 0 && oppOnBoard == 3

        // 1. Material advantage (phase-scaled)
        val pieceWeight = when {
            isPlacing -> 220
            myFlying || oppFlying -> 300
            else -> 260
        }
        var score = (myTotal - oppTotal) * pieceWeight

        // 2. Scan all 16 mills: closed mills, open 2-in-a-rows, actionable threats, and double-threat forks
        var myClosedMills = 0
        var oppClosedMills = 0
        var myClosedMask = 0
        var oppClosedMask = 0

        var myTwoInRow = 0
        var oppTwoInRow = 0
        var myActionableOpen = 0
        var oppActionableOpen = 0

        // Bitmasks of empty squares that complete at least 1 (seen1) or 2+ (seen2 = fork!) mills
        var myThreatOnce = 0
        var myThreatFork = 0
        var oppThreatOnce = 0
        var oppThreatFork = 0

        for (i in 0 until 16) {
            val mask = MILL_MASKS[i]
            val myIn = myBits and mask
            val oppIn = oppBits and mask

            if (oppIn == 0) {
                val cnt = Integer.bitCount(myIn)
                if (cnt == 3) {
                    myClosedMills++
                    myClosedMask = myClosedMask or mask
                } else if (cnt == 2) {
                    myTwoInRow++
                    val emptyBit = mask xor myIn
                    if ((myThreatOnce and emptyBit) != 0) {
                        myThreatFork = myThreatFork or emptyBit
                    } else {
                        myThreatOnce = myThreatOnce or emptyBit
                    }
                    // Check if immediately closable in Phase 2/3
                    if (!isPlacing) {
                        if (myFlying) {
                            myActionableOpen++
                        } else {
                            val emptyPos = Integer.numberOfTrailingZeros(emptyBit)
                            // Can a piece NOT already in this 2-in-a-row slide into emptyPos?
                            if ((ADJ_MASK[emptyPos] and (myBits and myIn.inv())) != 0) {
                                myActionableOpen++
                            }
                        }
                    }
                }
            } else if (myIn == 0) {
                val cnt = Integer.bitCount(oppIn)
                if (cnt == 3) {
                    oppClosedMills++
                    oppClosedMask = oppClosedMask or mask
                } else if (cnt == 2) {
                    oppTwoInRow++
                    val emptyBit = mask xor oppIn
                    if ((oppThreatOnce and emptyBit) != 0) {
                        oppThreatFork = oppThreatFork or emptyBit
                    } else {
                        oppThreatOnce = oppThreatOnce or emptyBit
                    }
                    if (!isPlacing) {
                        if (oppFlying) {
                            oppActionableOpen++
                        } else {
                            val emptyPos = Integer.numberOfTrailingZeros(emptyBit)
                            if ((ADJ_MASK[emptyPos] and (oppBits and oppIn.inv())) != 0) {
                                oppActionableOpen++
                            }
                        }
                    }
                }
            }
        }

        val millWeight = if (isPlacing) 55 else 75
        score += (myClosedMills - oppClosedMills) * millWeight
        score += (myTwoInRow - oppTwoInRow) * (if (isPlacing) 36 else 22)
        score += (myActionableOpen - oppActionableOpen) * 75

        // Double-threat forks (two open mills sharing one empty intersection)
        val forkWeight = if (isPlacing) 115 else 95
        score += (Integer.bitCount(myThreatFork) - Integer.bitCount(oppThreatFork)) * forkWeight

        // 3. Double-mill shuttle & openable mill detection (Phase 2 decisive weapon!)
        if (!isPlacing) {
            var myShuttles = 0
            var myOpenableMills = 0
            var mRem = myClosedMask
            while (mRem != 0) {
                val pos = Integer.numberOfTrailingZeros(mRem)
                mRem = mRem and (mRem - 1)
                var adjEmpty = ADJ_MASK[pos] and empty
                if (adjEmpty != 0) {
                    myOpenableMills++
                    val withoutPos = myBits xor (1 shl pos)
                    while (adjEmpty != 0) {
                        val e = Integer.numberOfTrailingZeros(adjEmpty)
                        adjEmpty = adjEmpty and (adjEmpty - 1)
                        if (isInMill(withoutPos or (1 shl e), e)) {
                            myShuttles++
                        }
                    }
                }
            }

            var oppShuttles = 0
            var oppOpenableMills = 0
            var oRem = oppClosedMask
            while (oRem != 0) {
                val pos = Integer.numberOfTrailingZeros(oRem)
                oRem = oRem and (oRem - 1)
                var adjEmpty = ADJ_MASK[pos] and empty
                if (adjEmpty != 0) {
                    oppOpenableMills++
                    val withoutPos = oppBits xor (1 shl pos)
                    while (adjEmpty != 0) {
                        val e = Integer.numberOfTrailingZeros(adjEmpty)
                        adjEmpty = adjEmpty and (adjEmpty - 1)
                        if (isInMill(withoutPos or (1 shl e), e)) {
                            oppShuttles++
                        }
                    }
                }
            }

            score += (myShuttles - oppShuttles) * 210
            score += (myOpenableMills - oppOpenableMills) * 25
        }

        // 4. Mobility, trapped pieces, and junction control
        var myMobility = 0
        var oppMobility = 0
        var myBlocked = 0
        var oppBlocked = 0
        var positional = 0

        val jWeights = if (isPlacing) JUNCTION_WEIGHT_PHASE1 else JUNCTION_WEIGHT_PHASE2

        var r1 = myBits
        while (r1 != 0) {
            val pos = Integer.numberOfTrailingZeros(r1)
            r1 = r1 and (r1 - 1)
            val free = Integer.bitCount(ADJ_MASK[pos] and empty)
            myMobility += free
            if (free == 0 && !myFlying) myBlocked++
            positional += jWeights[pos]
        }

        var r2 = oppBits
        while (r2 != 0) {
            val pos = Integer.numberOfTrailingZeros(r2)
            r2 = r2 and (r2 - 1)
            val free = Integer.bitCount(ADJ_MASK[pos] and empty)
            oppMobility += free
            if (free == 0 && !oppFlying) oppBlocked++
            positional -= jWeights[pos]
        }

        val mobilityWeight = if (isPlacing) 8 else 20
        val blockedWeight = if (isPlacing) 24 else 55
        score += (myMobility - oppMobility) * mobilityWeight
        score += (oppBlocked - myBlocked) * blockedWeight
        score += positional

        // 5. Tempo bonus for having the move
        score += 18

        return score
    }

    private fun parsePositionKeyHash(key: String, flyingEnabled: Boolean): Long? {
        if (key.length != 26 || key[1] != ':') return null
        val sideIsP1 = key[0] == '1'
        var p1 = 0
        var p2 = 0
        for (i in 0 until 24) {
            when (key[i + 2]) {
                '1' -> p1 = p1 or (1 shl i)
                '2' -> p2 = p2 or (1 shl i)
            }
        }
        return computeHash(p1, p2, 0, 0, sideIsP1, flyingEnabled)
    }

    private class SearchTimeoutException : RuntimeException(null, null, false, false)

    private class SearchContext(
        val flyingEnabled: Boolean,
        val deadlineNanos: Long,
        val isActiveCheck: () -> Boolean
    ) {
        private val startNanos = System.nanoTime()
        private val softDeadlineNanos = startNanos + ((deadlineNanos - startNanos) * 55L / 100L)

        var nodesVisited: Int = 0
        var repetitionRiskHashes: Set<Long> = emptySet()

        val ttHash = LongArray(TT_SIZE)
        val ttValue = IntArray(TT_SIZE)
        val ttMeta = IntArray(TT_SIZE)

        val moveBuf = IntArray(MAX_SEARCH_PLY * MAX_MOVES_PER_PLY)
        val orderScratch = IntArray(MAX_MOVES_PER_PLY)
        val killer1 = IntArray(MAX_SEARCH_PLY)
        val killer2 = IntArray(MAX_SEARCH_PLY)
        val pathHashes = LongArray(MAX_SEARCH_PLY + 2)

        fun isPastSoftDeadline(): Boolean = System.nanoTime() >= softDeadlineNanos
    }
}
