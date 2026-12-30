package com.ninemensmorris.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.ninemensmorris.app.engine.BoardTopology
import com.ninemensmorris.app.engine.GameState
import com.ninemensmorris.app.engine.Mill
import com.ninemensmorris.app.engine.Player
import com.ninemensmorris.app.engine.TurnAction
import com.ninemensmorris.app.ui.theme.FlatPalette
import kotlin.math.hypot

@Composable
fun MorrisBoardCanvas(
    gameState: GameState,
    selectedPosition: Int?,
    validDestinations: Set<Int>,
    capturablePositions: Set<Int>,
    activeMills: List<Pair<Mill, Player>>,
    onPointTapped: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val latestOnTap by rememberUpdatedState(onPointTapped)

    // Subtle flat pulse used only for capturable targets so they stand out cleanly.
    val pulseTransition = rememberInfiniteTransition(label = "capturePulse")
    val capturePulse by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "capturePulseFactor"
    )

    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(FlatPalette.BoardSurface, shape)
            .border(1.5.dp, FlatPalette.Border, shape)
            .padding(20.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { tapOffset ->
                        val minDim = minOf(size.width, size.height).toFloat()
                        val padding = minDim * 0.08f
                        val gridSpan = minDim - padding * 2f
                        val step = gridSpan / 6f
                        val originX = (size.width - gridSpan) / 2f
                        val originY = (size.height - gridSpan) / 2f
                        val hitRadius = step * 0.48f

                        var bestIndex = -1
                        var bestDist = Float.MAX_VALUE
                        for (pt in BoardTopology.POINTS) {
                            val px = originX + pt.col * step
                            val py = originY + pt.row * step
                            val d = hypot(tapOffset.x - px, tapOffset.y - py)
                            if (d <= hitRadius && d < bestDist) {
                                bestDist = d
                                bestIndex = pt.index
                            }
                        }

                        if (bestIndex != -1) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnTap(bestIndex)
                        }
                    }
                }
        ) {
            val minDim = minOf(size.width, size.height)
            val padding = minDim * 0.08f
            val gridSpan = minDim - padding * 2f
            val step = gridSpan / 6f
            val originX = (size.width - gridSpan) / 2f
            val originY = (size.height - gridSpan) / 2f

            fun pointOffset(index: Int): Offset {
                val pt = BoardTopology.POINTS[index]
                return Offset(
                    x = originX + pt.col * step,
                    y = originY + pt.row * step
                )
            }

            // 1. Base board geometry lines (32 flat segments)
            val lineStroke = (step * 0.065f).coerceIn(2.dp.toPx(), 4.dp.toPx())
            for ((u, v) in BoardTopology.EDGES) {
                drawLine(
                    color = FlatPalette.BoardLine,
                    start = pointOffset(u),
                    end = pointOffset(v),
                    strokeWidth = lineStroke,
                    cap = StrokeCap.Round
                )
            }

            // 2. Highlight active mills with crisp flat gold accent lines
            val newlyFormedSet = gameState.lastFormedMills.toSet()
            for ((mill, _) in activeMills) {
                val isFresh = mill in newlyFormedSet
                drawLine(
                    color = if (isFresh) FlatPalette.MillAccent else FlatPalette.MillAccent.copy(alpha = 0.45f),
                    start = pointOffset(mill.a),
                    end = pointOffset(mill.c),
                    strokeWidth = if (isFresh) lineStroke * 2.1f else lineStroke * 1.45f,
                    cap = StrokeCap.Round
                )
            }

            // 3. Subtle last-move trail marker for positional clarity
            val lastMove = gameState.lastMove
            if (lastMove?.from != null && lastMove.to != null) {
                drawCircle(
                    color = FlatPalette.LastMoveMarker.copy(alpha = 0.25f),
                    radius = step * 0.14f,
                    center = pointOffset(lastMove.from)
                )
            }

            val pieceRadius = step * 0.34f
            val emptyDotRadius = step * 0.105f
            val activePlayerColor = playerFillColor(gameState.currentPlayer)
            val activePlayerSoft = playerSoftColor(gameState.currentPlayer)

            // 4. Draw all 24 points & pieces
            for (pos in 0 until BoardTopology.POINT_COUNT) {
                val center = pointOffset(pos)
                val owner = gameState.board[pos]

                if (owner == null) {
                    val isValidDest = pos in validDestinations
                    val isPlaceableHint = gameState.turnAction == TurnAction.PLACE && !gameState.isGameOver

                    if (isValidDest) {
                        // Crisp flat destination ring
                        drawCircle(
                            color = activePlayerSoft,
                            radius = pieceRadius * 0.82f,
                            center = center
                        )
                        drawCircle(
                            color = activePlayerColor,
                            radius = pieceRadius * 0.82f,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawCircle(
                            color = activePlayerColor,
                            radius = emptyDotRadius * 0.85f,
                            center = center
                        )
                    } else {
                        drawCircle(
                            color = if (isPlaceableHint) FlatPalette.EmptyNode else FlatPalette.BoardLine,
                            radius = emptyDotRadius,
                            center = center
                        )
                    }
                } else {
                    val isSelected = pos == selectedPosition
                    val isCapturable = pos in capturablePositions
                    val isLastPlacedOrMoved = lastMove?.to == pos && lastMove.captured == null

                    drawPiece(
                        center = center,
                        owner = owner,
                        baseRadius = pieceRadius,
                        isSelected = isSelected,
                        isCapturable = isCapturable,
                        isLastTarget = isLastPlacedOrMoved,
                        capturePulse = capturePulse
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawPiece(
    center: Offset,
    owner: Player,
    baseRadius: Float,
    isSelected: Boolean,
    isCapturable: Boolean,
    isLastTarget: Boolean,
    capturePulse: Float
) {
    val fillColor = playerFillColor(owner)
    val innerRingColor = playerInnerColor(owner)
    val radius = if (isSelected) baseRadius * 1.1f else baseRadius

    // Selection flat outer ring
    if (isSelected) {
        drawCircle(
            color = fillColor.copy(alpha = 0.16f),
            radius = radius * 1.38f,
            center = center
        )
        drawCircle(
            color = fillColor,
            radius = radius * 1.32f,
            center = center,
            style = Stroke(width = 2.2.dp.toPx())
        )
    }

    // Capturable crimson flat target halo
    if (isCapturable) {
        val haloScale = 1.24f + 0.14f * capturePulse
        drawCircle(
            color = FlatPalette.CaptureSoft,
            radius = radius * haloScale,
            center = center
        )
        drawCircle(
            color = FlatPalette.CaptureAccent,
            radius = radius * haloScale,
            center = center,
            style = Stroke(width = 2.5.dp.toPx())
        )
    }

    // Main flat circular disc
    drawCircle(
        color = fillColor,
        radius = radius,
        center = center
    )

    // Minimalist flat inner geometric ring
    drawCircle(
        color = innerRingColor,
        radius = radius * 0.64f,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )

    // Tiny center dot to indicate the most recent move or capture target
    if (isCapturable) {
        val crossSize = radius * 0.28f
        val stroke = 2.dp.toPx()
        drawLine(
            color = Color.White,
            start = Offset(center.x - crossSize, center.y - crossSize),
            end = Offset(center.x + crossSize, center.y + crossSize),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White,
            start = Offset(center.x + crossSize, center.y - crossSize),
            end = Offset(center.x - crossSize, center.y + crossSize),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    } else if (isLastTarget) {
        drawCircle(
            color = FlatPalette.BoardSurface.copy(alpha = 0.85f),
            radius = radius * 0.18f,
            center = center
        )
    }
}

fun playerFillColor(player: Player): Color = when (player) {
    Player.ONE -> FlatPalette.PlayerOne
    Player.TWO -> FlatPalette.PlayerTwo
}

fun playerInnerColor(player: Player): Color = when (player) {
    Player.ONE -> FlatPalette.PlayerOneInner
    Player.TWO -> FlatPalette.PlayerTwoInner
}

fun playerSoftColor(player: Player): Color = when (player) {
    Player.ONE -> FlatPalette.PlayerOneSoft
    Player.TWO -> FlatPalette.PlayerTwoSoft
}
