package com.ninemensmorris.app.engine

/**
 * Coordinates of a point on the canonical 7x7 Nine Men's Morris grid (columns and rows 0..6).
 */
data class BoardPoint(
    val index: Int,
    val col: Int,
    val row: Int,
    val label: String
)

/**
 * A mill: three collinear connected points on the board.
 */
data class Mill(
    val a: Int,
    val b: Int,
    val c: Int
) {
    val points: List<Int> = listOf(a, b, c)

    operator fun contains(position: Int): Boolean =
        position == a || position == b || position == c
}

/**
 * Immutable topology of the standard 24-point Nine Men's Morris board.
 *
 * Ring indexing (clockwise from top-left):
 * - Outer square:  0..7
 * - Middle square: 8..15
 * - Inner square:  16..23
 */
object BoardTopology {
    const val POINT_COUNT = 24
    const val PIECES_PER_PLAYER = 9

    val POINTS: List<BoardPoint> = listOf(
        // Outer square (0..7)
        BoardPoint(0, 0, 0, "a7"),
        BoardPoint(1, 3, 0, "d7"),
        BoardPoint(2, 6, 0, "g7"),
        BoardPoint(3, 6, 3, "g4"),
        BoardPoint(4, 6, 6, "g1"),
        BoardPoint(5, 3, 6, "d1"),
        BoardPoint(6, 0, 6, "a1"),
        BoardPoint(7, 0, 3, "a4"),
        // Middle square (8..15)
        BoardPoint(8, 1, 1, "b6"),
        BoardPoint(9, 3, 1, "d6"),
        BoardPoint(10, 5, 1, "f6"),
        BoardPoint(11, 5, 3, "f4"),
        BoardPoint(12, 5, 5, "f2"),
        BoardPoint(13, 3, 5, "d2"),
        BoardPoint(14, 1, 5, "b2"),
        BoardPoint(15, 1, 3, "b4"),
        // Inner square (16..23)
        BoardPoint(16, 2, 2, "c5"),
        BoardPoint(17, 3, 2, "d5"),
        BoardPoint(18, 4, 2, "e5"),
        BoardPoint(19, 4, 3, "e4"),
        BoardPoint(20, 4, 4, "e3"),
        BoardPoint(21, 3, 4, "d3"),
        BoardPoint(22, 2, 4, "c3"),
        BoardPoint(23, 2, 3, "c4")
    )

    /**
     * All 16 legal horizontal and vertical mills on the Nine Men's Morris board.
     */
    val MILLS: List<Mill> = listOf(
        // Outer square
        Mill(0, 1, 2),
        Mill(2, 3, 4),
        Mill(4, 5, 6),
        Mill(6, 7, 0),
        // Middle square
        Mill(8, 9, 10),
        Mill(10, 11, 12),
        Mill(12, 13, 14),
        Mill(14, 15, 8),
        // Inner square
        Mill(16, 17, 18),
        Mill(18, 19, 20),
        Mill(20, 21, 22),
        Mill(22, 23, 16),
        // Connecting spokes
        Mill(1, 9, 17),
        Mill(3, 11, 19),
        Mill(5, 13, 21),
        Mill(7, 15, 23)
    )

    /**
     * Every point lies on exactly 2 mills.
     */
    val MILLS_BY_POINT: List<List<Mill>> = List(POINT_COUNT) { idx ->
        MILLS.filter { idx in it }
    }

    /**
     * All 32 undirected edges connecting adjacent intersections.
     */
    val EDGES: List<Pair<Int, Int>> = buildList {
        for (mill in MILLS) {
            add(mill.a to mill.b)
            add(mill.b to mill.c)
        }
    }

    /**
     * Precomputed adjacency list for each point (degree 2 for corners, 3 for outer/inner midpoints, 4 for middle midpoints).
     */
    val ADJACENCY: List<List<Int>> = List(POINT_COUNT) { idx ->
        val neighbors = mutableSetOf<Int>()
        for ((u, v) in EDGES) {
            if (u == idx) neighbors.add(v)
            if (v == idx) neighbors.add(u)
        }
        neighbors.sorted()
    }
}
