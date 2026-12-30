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
import androidx.compose.ui.graphics.PathEffect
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

    // One-shot smooth 180ms slide animation when a piece moves from -> to (zero idle redraws).
    val lastMove = gameState.lastMove
    val slideKey = if (lastMove?.from != null && lastMove.to != null && lastMove.captured == null) {
        Triple(gameState.moveCount, lastMove.from, lastMove.to)
    } else {
        null
    }
    val slideAnim = remember { Animatable(1f) }
    LaunchedEffect(slideKey) {
        if (slideKey != null) {
            slideAnim.snapTo(0f)
            slideAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
            )
        } else {
            slideAnim.snapTo(1f)
        }
    }
    val slideProgress = slideAnim.value

    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(colors.boardSurface, shape)
            .border(1.5.dp, colors.border, shape)
            .padding(18.dp)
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

            val pieceRadius = step * 0.33f
            val emptyDotRadius = step * 0.10f
            val activePlayerColor = playerFillColor(gameState.currentPlayer, colors)
            val activePlayerSoft = playerSoftColor(gameState.currentPlayer, colors)

            // 3. Subtle last-move origin marker & last-captured ghost ring
            if (lastMove?.from != null && lastMove.to != null) {
                drawCircle(
                    color = colors.lastMoveMarker.copy(alpha = 0.30f),
                    radius = step * 0.14f,
                    center = pointOffset(lastMove.from)
                )
            }
            val capturedPos = lastMove?.captured
            if (capturedPos != null && gameState.board[capturedPos] == null) {
                val capCenter = pointOffset(capturedPos)
                drawCircle(
                    color = colors.captureAccent.copy(alpha = 0.12f),
                    radius = pieceRadius * 0.85f,
                    center = capCenter
                )
                drawCircle(
                    color = colors.captureAccent.copy(alpha = 0.65f),
                    radius = pieceRadius * 0.85f,
                    center = capCenter,
                    style = Stroke(
                        width = 1.6.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    )
                )
            }

            // 4. Draw empty points & stationary pieces (defer sliding piece so it renders cleanly on top)
            val slidingTo = if (slideKey != null && slideProgress < 1f) slideKey.third else -1

            for (pos in 0 until BoardTopology.POINT_COUNT) {
                val center = pointOffset(pos)
                val owner = gameState.board[pos]

                if (owner == null) {
                    val isValidDest = interactionEnabled && pos in validDestinations
                    val isPlaceableHint = interactionEnabled &&
                        gameState.turnAction == TurnAction.PLACE &&
                        !gameState.isGameOver

                    if (isValidDest) {
                        // Tightened destination ring (0.70f) prevents overlap on the inner square
                        drawCircle(
                            color = activePlayerSoft,
                            radius = pieceRadius * 0.70f,
                            center = center
                        )
                        drawCircle(
                            color = activePlayerColor,
                            radius = pieceRadius * 0.70f,
                            center = center,
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                        drawCircle(
                            color = activePlayerColor,
                            radius = emptyDotRadius * 0.80f,
                            center = center
                        )
                    } else {
                        drawCircle(
                            color = if (isPlaceableHint) colors.emptyNode else colors.boardLine,
                            radius = emptyDotRadius,
                            center = center
                        )
                    }
                } else if (pos != slidingTo) {
                    val isSelected = interactionEnabled && pos == selectedPosition
                    val isCapturable = interactionEnabled && pos in capturablePositions
                    val isLastTarget = lastMove?.to == pos

                    drawPiece(
                        center = center,
                        owner = owner,
                        baseRadius = pieceRadius,
                        isSelected = isSelected,
                        isCapturable = isCapturable,
                        isLastTarget = isLastTarget,
                        capturePulse = capturePulse,
                        colors = colors
                    )
                }
            }

            // 5. Render currently sliding piece interpolated from -> to on top of the board
            if (slidingTo != -1 && slideKey != null) {
                val owner = gameState.board[slidingTo]
                if (owner != null) {
                    val startPt = pointOffset(slideKey.second)
                    val endPt = pointOffset(slidingTo)
                    val currentCenter = Offset(
                        x = startPt.x + (endPt.x - startPt.x) * slideProgress,
                        y = startPt.y + (endPt.y - startPt.y) * slideProgress
                    )
                    drawPiece(
                        center = currentCenter,
                        owner = owner,
                        baseRadius = pieceRadius,
                        isSelected = false,
                        isCapturable = false,
                        isLastTarget = true,
                        capturePulse = 0f,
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
    val radius = if (isSelected) baseRadius * 1.06f else baseRadius

    // Tightened selection halo (1.24f / 1.20f) keeps clean separation on inner square
    if (isSelected) {
        drawCircle(
            color = fillColor.copy(alpha = 0.16f),
            radius = radius * 1.24f,
            center = center
        )
        drawCircle(
            color = fillColor,
            radius = radius * 1.20f,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )
    }

    if (isCapturable) {
        val haloScale = 1.20f + 0.12f * capturePulse
        drawCircle(
            color = colors.captureSoft,
            radius = radius * haloScale,
            center = center
        )
        drawCircle(
            color = colors.captureAccent,
            radius = radius * haloScale,
            center = center,
            style = Stroke(width = 2.2.dp.toPx())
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
