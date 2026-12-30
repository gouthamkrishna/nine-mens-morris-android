package com.ninemensmorris.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.ninemensmorris.app.ui.theme.AppTheme
import com.ninemensmorris.app.ui.theme.FlatColors
import kotlin.math.hypot

@Composable
fun MorrisBoardCanvas(
    gameState: GameState,
    selectedPosition: Int?,
    validDestinations: Set<Int>,
    capturablePositions: Set<Int>,
    activeMills: List<Pair<Mill, Player>>,
    interactionEnabled: Boolean,
    onPointTapped: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    val latestOnTap by rememberUpdatedState(onPointTapped)
    val latestEnabled by rememberUpdatedState(interactionEnabled)
    val newlyFormedSet = remember(gameState.lastFormedMills) { gameState.lastFormedMills.toSet() }

    // Run pulse animation ONLY while capture targets are visible; idle board incurs zero redraws.
    val shouldPulse = interactionEnabled && capturablePositions.isNotEmpty()
    val capturePulseAnim = remember { Animatable(0f) }
    LaunchedEffect(shouldPulse) {
        if (shouldPulse) {
            capturePulseAnim.animateTo(
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                )
            )
        } else {
            capturePulseAnim.snapTo(0f)
        }
    }
    val capturePulse = if (shouldPulse) capturePulseAnim.value else 0f

    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(colors.boardSurface, shape)
            .border(1.5.dp, colors.border, shape)
            .padding(20.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { tapOffset ->
                        if (!latestEnabled) return@detectTapGestures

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
                    color = colors.boardLine,
                    start = pointOffset(u),
                    end = pointOffset(v),
                    strokeWidth = lineStroke,
                    cap = StrokeCap.Round
                )
            }

            // 2. Highlight active mills with crisp flat gold accent lines
            for ((mill, _) in activeMills) {
                val isFresh = mill in newlyFormedSet
                drawLine(
                    color = if (isFresh) colors.millAccent else colors.millAccent.copy(alpha = 0.45f),
                    start = pointOffset(mill.a),
                    end = pointOffset(mill.c),
                    strokeWidth = if (isFresh) lineStroke * 2.1f else lineStroke * 1.45f,
                    cap = StrokeCap.Round
                )
            }

            // 3. Subtle last-move origin marker
            val lastMove = gameState.lastMove
            if (lastMove?.from != null && lastMove.to != null) {
                drawCircle(
                    color = colors.lastMoveMarker.copy(alpha = 0.30f),
                    radius = step * 0.14f,
                    center = pointOffset(lastMove.from)
                )
            }

            val pieceRadius = step * 0.34f
            val emptyDotRadius = step * 0.105f
            val activePlayerColor = playerFillColor(gameState.currentPlayer, colors)
            val activePlayerSoft = playerSoftColor(gameState.currentPlayer, colors)

            // 4. Draw all 24 points & pieces
            for (pos in 0 until BoardTopology.POINT_COUNT) {
                val center = pointOffset(pos)
                val owner = gameState.board[pos]

                if (owner == null) {
                    val isValidDest = interactionEnabled && pos in validDestinations
                    val isPlaceableHint = interactionEnabled &&
                        gameState.turnAction == TurnAction.PLACE &&
                        !gameState.isGameOver

                    if (isValidDest) {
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
                            color = if (isPlaceableHint) colors.emptyNode else colors.boardLine,
                            radius = emptyDotRadius,
                            center = center
                        )
                    }
                } else {
                    val isSelected = interactionEnabled && pos == selectedPosition
                    val isCapturable = interactionEnabled && pos in capturablePositions
                    val isLastPlacedOrMoved = lastMove?.to == pos && lastMove.captured == null

                    drawPiece(
                        center = center,
                        owner = owner,
                        baseRadius = pieceRadius,
                        isSelected = isSelected,
                        isCapturable = isCapturable,
                        isLastTarget = isLastPlacedOrMoved,
                        capturePulse = capturePulse,
                        colors = colors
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
    capturePulse: Float,
    colors: FlatColors
) {
    val fillColor = playerFillColor(owner, colors)
    val innerRingColor = playerInnerColor(owner, colors)
    val onFillColor = playerOnFillColor(owner, colors)
    val radius = if (isSelected) baseRadius * 1.1f else baseRadius

    if (isSelected) {
        drawCircle(
            color = fillColor.copy(alpha = 0.18f),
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

    if (isCapturable) {
        val haloScale = 1.24f + 0.14f * capturePulse
        drawCircle(
            color = colors.captureSoft,
            radius = radius * haloScale,
            center = center
        )
        drawCircle(
            color = colors.captureAccent,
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

    // Minimalist flat inner ring
    drawCircle(
        color = innerRingColor,
        radius = radius * 0.64f,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )

    if (isCapturable) {
        val crossSize = radius * 0.28f
        val stroke = 2.dp.toPx()
        drawLine(
            color = onFillColor,
            start = Offset(center.x - crossSize, center.y - crossSize),
            end = Offset(center.x + crossSize, center.y + crossSize),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = onFillColor,
            start = Offset(center.x + crossSize, center.y - crossSize),
            end = Offset(center.x - crossSize, center.y + crossSize),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    } else if (isLastTarget) {
        drawCircle(
            color = onFillColor.copy(alpha = 0.85f),
            radius = radius * 0.18f,
            center = center
        )
    }
}

fun playerFillColor(player: Player, colors: FlatColors): Color = when (player) {
    Player.ONE -> colors.playerOne
    Player.TWO -> colors.playerTwo
}

fun playerInnerColor(player: Player, colors: FlatColors): Color = when (player) {
    Player.ONE -> colors.playerOneInner
    Player.TWO -> colors.playerTwoInner
}

fun playerSoftColor(player: Player, colors: FlatColors): Color = when (player) {
    Player.ONE -> colors.playerOneSoft
    Player.TWO -> colors.playerTwoSoft
}

fun playerOnFillColor(player: Player, colors: FlatColors): Color = when (player) {
    Player.ONE -> colors.playerOneOnFill
    Player.TWO -> colors.playerTwoOnFill
}
