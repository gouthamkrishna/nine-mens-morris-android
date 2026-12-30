package com.ninemensmorris.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninemensmorris.app.engine.BoardTopology
import com.ninemensmorris.app.engine.Mill
import com.ninemensmorris.app.engine.Player
import com.ninemensmorris.app.ui.theme.AppTheme
import com.ninemensmorris.app.ui.theme.FlatColors
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private data class RulePage(
    val stepTag: String,
    val title: String,
    val body: String,
    val tip: String,
    val illustration: RuleIllustration
)

private enum class RuleIllustration {
    BOARD_AND_GOAL,
    PHASE_PLACING,
    MILL_AND_CAPTURE,
    PHASE_MOVING,
    PHASE_FLYING,
    WINNING_AND_DRAWS
}

private val RULE_PAGES = listOf(
    RulePage(
        stepTag = "OVERVIEW",
        title = "The Board & Goal",
        body = "Each player starts with 9 pieces on a 24-point grid of three connected squares. Line up 3 of your pieces horizontally or vertically to form a mill.",
        tip = "Control 4-way center junctions for maximum mobility.",
        illustration = RuleIllustration.BOARD_AND_GOAL
    ),
    RulePage(
        stepTag = "PHASE 1",
        title = "Placing Pieces",
        body = "Players take turns placing one piece at a time onto any empty intersection until all 18 pieces are on the board.",
        tip = "Build your own mills while blocking your opponent's open lines of two.",
        illustration = RuleIllustration.PHASE_PLACING
    ),
    RulePage(
        stepTag = "MILLS",
        title = "Capture & Mill Protection",
        body = "Completing a mill lets you remove 1 opponent piece. Pieces already inside an opponent's mill are protected unless all of their pieces are in mills.",
        tip = "Even a double mill in one move grants a single capture.",
        illustration = RuleIllustration.MILL_AND_CAPTURE
    ),
    RulePage(
        stepTag = "PHASE 2",
        title = "Moving & Reforming",
        body = "Once all 18 pieces are placed, slide one piece per turn along a line to an adjacent empty point. You can break a mill and close it again next turn to capture repeatedly.",
        tip = "A back-and-forth double mill can capture every turn.",
        illustration = RuleIllustration.PHASE_MOVING
    ),
    RulePage(
        stepTag = "PHASE 3",
        title = "Flying (3 Pieces Left)",
        body = "When Flying is enabled and you are reduced to exactly 3 pieces, your pieces may leap to any empty intersection on the board.",
        tip = "Flying applies individually—your opponent still slides until they reach 3.",
        illustration = RuleIllustration.PHASE_FLYING
    ),
    RulePage(
        stepTag = "ENDGAME",
        title = "Winning & Draws",
        body = "Win by reducing your opponent to 2 pieces (after placement) or trapping all their pieces with no legal moves.",
        tip = "Threefold repetition or 50 full moves without a capture results in a draw.",
        illustration = RuleIllustration.WINNING_AND_DRAWS
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesBottomSheet(onDismiss: () -> Unit) {
    val colors = AppTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pagerState = rememberPagerState(pageCount = { RULE_PAGES.size })
    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.boardSurface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .background(colors.border, CircleShape)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header with title and swipe counter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HOW TO PLAY",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                    color = colors.textPrimary
                )
                Text(
                    text = if (pagerState.currentPage == 0) {
                        "Swipe →  1 / ${RULE_PAGES.size}"
                    } else {
                        "${pagerState.currentPage + 1} / ${RULE_PAGES.size}"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textMuted
                )
            }

            // Swipeable illustrated pages
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth()
            ) { pageIndex ->
                val page = RULE_PAGES[pageIndex]
                RulePageContent(page = page, colors = colors)
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Flat pill dot indicator
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(RULE_PAGES.size) { idx ->
                    val selected = idx == pagerState.currentPage
                    val width by animateDpAsState(
                        targetValue = if (selected) 20.dp else 7.dp,
                        label = "dotWidth"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (selected) colors.textPrimary else colors.border,
                        label = "dotColor"
                    )
                    Box(
                        modifier = Modifier
                            .height(7.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(dotColor)
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(idx) }
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Bottom navigation row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isFirst = pagerState.currentPage == 0
                val isLast = pagerState.currentPage == RULE_PAGES.lastIndex

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isFirst) Color.Transparent else colors.surface)
                        .border(
                            width = 1.dp,
                            color = if (isFirst) Color.Transparent else colors.border,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable(enabled = !isFirst) {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 11.dp)
                ) {
                    Text(
                        text = "Back",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isFirst) Color.Transparent else colors.textPrimary
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.primaryButtonBg)
                        .clickable {
                            if (isLast) {
                                onDismiss()
                            } else {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            }
                        }
                        .padding(horizontal = 22.dp, vertical = 11.dp)
                ) {
                    Text(
                        text = if (isLast) "Got it" else "Next",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primaryButtonText
                    )
                }
            }
        }
    }
}

@Composable
private fun RulePageContent(
    page: RulePage,
    colors: FlatColors
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Graphic illustration frame
        Box(
            modifier = Modifier
                .size(216.dp)
                .background(colors.background, RoundedCornerShape(18.dp))
                .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            RuleGraphicCanvas(illustration = page.illustration, colors = colors)
        }

        if (page.illustration == RuleIllustration.MILL_AND_CAPTURE) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendPill(
                    marker = "×",
                    markerBg = colors.captureAccent,
                    markerText = Color.White,
                    label = "Removable",
                    colors = colors
                )
                LegendPill(
                    marker = "◌",
                    markerBg = colors.surface,
                    markerText = colors.textSecondary,
                    label = "Protected mill",
                    colors = colors
                )
            }
        }

        // Step tag pill
        Box(
            modifier = Modifier
                .background(colors.surface, RoundedCornerShape(6.dp))
                .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = page.stepTag,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
                color = colors.textSecondary
            )
        }

        Text(
            text = page.title,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )

        Text(
            text = page.body,
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )

        // Subtle strategy tip bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 9.dp)
        ) {
            Text(
                text = page.tip,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun LegendPill(
    marker: String,
    markerBg: Color,
    markerText: Color,
    label: String,
    colors: FlatColors
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .background(markerBg, CircleShape)
                .border(1.dp, colors.border, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = marker,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = markerText
            )
        }
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun RuleGraphicCanvas(
    illustration: RuleIllustration,
    colors: FlatColors
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val minDim = minOf(size.width, size.height)
        val pad = minDim * 0.1f
        val span = minDim - pad * 2f
        val step = span / 6f
        val ox = (size.width - span) / 2f
        val oy = (size.height - span) / 2f

        fun pt(index: Int): Offset {
            val p = BoardTopology.POINTS[index]
            return Offset(ox + p.col * step, oy + p.row * step)
        }

        val lineStroke = 2.dp.toPx()
        val pieceR = step * 0.34f

        // Base 24-point board lines
        for ((u, v) in BoardTopology.EDGES) {
            drawLine(
                color = colors.boardLine,
                start = pt(u),
                end = pt(v),
                strokeWidth = lineStroke,
                cap = StrokeCap.Round
            )
        }
        // Subtle intersection dots
        for (i in 0 until BoardTopology.POINT_COUNT) {
            drawCircle(
                color = colors.emptyNode.copy(alpha = 0.65f),
                radius = step * 0.08f,
                center = pt(i)
            )
        }

        when (illustration) {
            RuleIllustration.BOARD_AND_GOAL -> {
                // Highlight 4-way center junctions
                for (junction in listOf(9, 11, 13, 15)) {
                    drawCircle(
                        color = colors.millAccent.copy(alpha = 0.22f),
                        radius = pieceR * 1.15f,
                        center = pt(junction)
                    )
                }
                // Show example horizontal mill & vertical spoke mill
                drawMillLine(pt(0), pt(2), colors.millAccent, lineStroke * 2.2f)
                drawMillLine(pt(3), pt(19), colors.millAccent, lineStroke * 2.2f)

                for (p in listOf(0, 1, 2)) drawMiniPiece(pt(p), Player.ONE, pieceR, colors)
                for (p in listOf(3, 11, 19)) drawMiniPiece(pt(p), Player.TWO, pieceR, colors)
            }

            RuleIllustration.PHASE_PLACING -> {
                // Existing placed pieces
                for (p in listOf(1, 9, 14)) drawMiniPiece(pt(p), Player.ONE, pieceR, colors)
                for (p in listOf(3, 11, 22)) drawMiniPiece(pt(p), Player.TWO, pieceR, colors)

                // Highlight open target slots for placement
                for (target in listOf(17, 19, 15)) {
                    drawCircle(colors.playerOneSoft, pieceR * 0.9f, pt(target))
                    drawCircle(
                        color = colors.playerOne,
                        radius = pieceR * 0.9f,
                        center = pt(target),
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                }
            }

            RuleIllustration.MILL_AND_CAPTURE -> {
                // Player 1 forms top outer mill (0, 1, 2)
                drawMillLine(pt(0), pt(2), colors.millAccent, lineStroke * 2.3f)
                for (p in listOf(0, 1, 2)) drawMiniPiece(pt(p), Player.ONE, pieceR, colors)

                // Player 2 has a protected mill (12, 13, 14) AND a loose piece at 16
                drawMillLine(pt(12), pt(14), colors.boardLine, lineStroke * 1.9f)
                for (p in listOf(12, 13, 14)) {
                    drawMiniPiece(pt(p), Player.TWO, pieceR, colors)
                    // Subtle protected ring
                    drawCircle(
                        color = colors.textMuted,
                        radius = pieceR * 1.22f,
                        center = pt(p),
                        style = Stroke(
                            width = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                        )
                    )
                }
                // Loose piece at 16 is capturable!
                drawMiniPiece(pt(16), Player.TWO, pieceR, colors)
                drawCircle(colors.captureSoft, pieceR * 1.38f, pt(16))
                drawCircle(
                    color = colors.captureAccent,
                    radius = pieceR * 1.38f,
                    center = pt(16),
                    style = Stroke(width = 2.2.dp.toPx())
                )
                val x = pieceR * 0.28f
                val c = pt(16)
                drawLine(Color.White, Offset(c.x - x, c.y - x), Offset(c.x + x, c.y + x), 2.dp.toPx(), StrokeCap.Round)
                drawLine(Color.White, Offset(c.x + x, c.y - x), Offset(c.x - x, c.y + x), 2.dp.toPx(), StrokeCap.Round)
            }

            RuleIllustration.PHASE_MOVING -> {
                // Piece at 15 slides into 7 to complete left outer mill (6, 7, 0)
                drawMillLine(pt(6), pt(0), colors.millAccent.copy(alpha = 0.55f), lineStroke * 2f)
                for (p in listOf(0, 6)) drawMiniPiece(pt(p), Player.ONE, pieceR, colors)

                // Ghost origin + moving piece at 15 -> arrow to 7
                drawMiniPiece(pt(15), Player.ONE, pieceR, colors)
                drawCircle(colors.playerOneSoft, pieceR * 0.92f, pt(7))
                drawCircle(colors.playerOne, pieceR * 0.92f, pt(7), style = Stroke(1.8.dp.toPx()))
                drawArrow(
                    start = pt(15),
                    end = pt(7),
                    color = colors.millAccent,
                    strokeWidth = 2.4.dp.toPx(),
                    shortenBy = pieceR * 1.05f
                )

                // Opponent pieces elsewhere
                for (p in listOf(10, 11, 18, 20)) drawMiniPiece(pt(p), Player.TWO, pieceR, colors)
            }

            RuleIllustration.PHASE_FLYING -> {
                // Player 2 is down to 3 pieces (4, 14, 18) and flies 4 -> 16 across the board!
                for (p in listOf(4, 14, 18)) drawMiniPiece(pt(p), Player.TWO, pieceR, colors)
                for (p in listOf(0, 1, 9, 11, 12)) drawMiniPiece(pt(p), Player.ONE, pieceR, colors)

                // Target highlight at 16
                drawCircle(colors.playerTwoSoft, pieceR * 0.95f, pt(16))
                drawCircle(colors.playerTwo, pieceR * 0.95f, pt(16), style = Stroke(1.8.dp.toPx()))

                // Dashed jump arrow from 4 -> 16
                drawArrow(
                    start = pt(4),
                    end = pt(16),
                    color = colors.playerTwo,
                    strokeWidth = 2.2.dp.toPx(),
                    shortenBy = pieceR * 1.1f,
                    dashed = true
                )
            }

            RuleIllustration.WINNING_AND_DRAWS -> {
                // Blocked corner scenario: Player 2 corner pieces at 0 and 2 completely boxed in by Player 1 at 7, 1, 3
                for (p in listOf(0, 2)) {
                    drawMiniPiece(pt(p), Player.TWO, pieceR, colors)
                    drawCircle(
                        color = colors.captureAccent,
                        radius = pieceR * 1.28f,
                        center = pt(p),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
                for (p in listOf(7, 1, 3, 9, 11)) {
                    drawMiniPiece(pt(p), Player.ONE, pieceR, colors)
                }
                // Highlight the winning lock lines
                drawMillLine(pt(1), pt(9), colors.millAccent, lineStroke * 2f)
            }
        }
    }
}

private fun DrawScope.drawMillLine(start: Offset, end: Offset, color: Color, width: Float) {
    drawLine(color = color, start = start, end = end, strokeWidth = width, cap = StrokeCap.Round)
}

private fun DrawScope.drawMiniPiece(
    center: Offset,
    owner: Player,
    radius: Float,
    colors: FlatColors
) {
    val fill = if (owner == Player.ONE) colors.playerOne else colors.playerTwo
    val inner = if (owner == Player.ONE) colors.playerOneInner else colors.playerTwoInner
    drawCircle(color = fill, radius = radius, center = center)
    drawCircle(
        color = inner,
        radius = radius * 0.6f,
        center = center,
        style = Stroke(width = 1.2.dp.toPx())
    )
}

private fun DrawScope.drawArrow(
    start: Offset,
    end: Offset,
    color: Color,
    strokeWidth: Float,
    shortenBy: Float,
    dashed: Boolean = false
) {
    val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
    val sx = start.x + (cos(angle) * shortenBy).toFloat()
    val sy = start.y + (sin(angle) * shortenBy).toFloat()
    val ex = end.x - (cos(angle) * shortenBy).toFloat()
    val ey = end.y - (sin(angle) * shortenBy).toFloat()

    drawLine(
        color = color,
        start = Offset(sx, sy),
        end = Offset(ex, ey),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round,
        pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null
    )

    // Minimalist arrowhead
    val headLen = 8.dp.toPx()
    val wingAngle = Math.toRadians(28.0)
    val left = Offset(
        ex - (cos(angle - wingAngle) * headLen).toFloat(),
        ey - (sin(angle - wingAngle) * headLen).toFloat()
    )
    val right = Offset(
        ex - (cos(angle + wingAngle) * headLen).toFloat(),
        ey - (sin(angle + wingAngle) * headLen).toFloat()
    )
    drawLine(color, Offset(ex, ey), left, strokeWidth, StrokeCap.Round)
    drawLine(color, Offset(ex, ey), right, strokeWidth, StrokeCap.Round)
}
