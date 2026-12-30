package com.ninemensmorris.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninemensmorris.app.ui.theme.FlatPalette

@Composable
fun HomeScreen(
    flyingEnabled: Boolean,
    onToggleFlying: (Boolean) -> Unit,
    onStartLocalTwoPlayer: () -> Unit,
    onOpenRules: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FlatPalette.Background)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        // Emblem + Minimalist Title
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MinimalMorrisLogo(modifier = Modifier.size(88.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "NINE MEN'S MORRIS",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    color = FlatPalette.TextPrimary
                )
                Text(
                    text = "MILLS · CLASSIC STRATEGY",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.6.sp,
                    color = FlatPalette.TextSecondary
                )
            }
        }

        // Mode selection & rule options
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Primary CTA: Local 2 Players
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(FlatPalette.PlayerOne)
                    .clickable(onClick = onStartLocalTwoPlayer)
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Local 2 Players",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FlatPalette.BoardSurface
                    )
                    Text(
                        text = "Pass & play on the same device",
                        fontSize = 13.sp,
                        color = FlatPalette.BoardSurface.copy(alpha = 0.72f)
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Start Local 2 Players",
                    tint = FlatPalette.BoardSurface
                )
            }

            // Roadmap placeholder: vs AI (Easy / Medium / Hard)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(FlatPalette.Surface)
                    .border(1.dp, FlatPalette.Border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Play vs AI",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FlatPalette.TextSecondary
                    )
                    Box(
                        modifier = Modifier
                            .background(FlatPalette.Background, RoundedCornerShape(6.dp))
                            .border(1.dp, FlatPalette.Border, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "COMING NEXT",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = FlatPalette.TextMuted
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Easy", "Medium", "Hard").forEach { tier ->
                        Box(
                            modifier = Modifier
                                .background(FlatPalette.Background.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = tier,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = FlatPalette.TextMuted
                            )
                        }
                    }
                }
            }

            // Flying Rule Toggle Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(FlatPalette.BoardSurface)
                    .border(1.dp, FlatPalette.Border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Flying Rule (3 Pieces)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FlatPalette.TextPrimary
                    )
                    Text(
                        text = "Jump to any empty point when down to 3 pieces",
                        fontSize = 12.sp,
                        color = FlatPalette.TextSecondary
                    )
                }
                Switch(
                    checked = flyingEnabled,
                    onCheckedChange = onToggleFlying,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = FlatPalette.BoardSurface,
                        checkedTrackColor = FlatPalette.PlayerOne,
                        uncheckedThumbColor = FlatPalette.TextSecondary,
                        uncheckedTrackColor = FlatPalette.Surface,
                        uncheckedBorderColor = FlatPalette.Border
                    )
                )
            }
        }

        // Bottom Rules Link
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenRules)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                contentDescription = null,
                tint = FlatPalette.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "How to Play",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = FlatPalette.TextSecondary
            )
        }
    }
}

@Composable
private fun MinimalMorrisLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val pad = w * 0.14f
        val outer = w - pad * 2f
        val innerPad = w * 0.30f
        val inner = w - innerPad * 2f
        val mid = w / 2f
        val stroke = Stroke(width = 2.5.dp.toPx())

        drawRect(
            color = FlatPalette.TextPrimary,
            topLeft = Offset(pad, pad),
            size = Size(outer, outer),
            style = stroke
        )
        drawRect(
            color = FlatPalette.TextPrimary,
            topLeft = Offset(innerPad, innerPad),
            size = Size(inner, inner),
            style = stroke
        )
        // Spokes
        val spokeStroke = 2.5.dp.toPx()
        drawLine(FlatPalette.TextPrimary, Offset(mid, pad), Offset(mid, innerPad), spokeStroke, StrokeCap.Round)
        drawLine(FlatPalette.TextPrimary, Offset(w - pad, mid), Offset(w - innerPad, mid), spokeStroke, StrokeCap.Round)
        drawLine(FlatPalette.TextPrimary, Offset(mid, w - pad), Offset(mid, w - innerPad), spokeStroke, StrokeCap.Round)
        drawLine(FlatPalette.TextPrimary, Offset(pad, mid), Offset(innerPad, mid), spokeStroke, StrokeCap.Round)

        // Mill gold highlight along top outer edge
        drawLine(
            color = FlatPalette.MillAccent,
            start = Offset(pad, pad),
            end = Offset(w - pad, pad),
            strokeWidth = 3.5.dp.toPx(),
            cap = StrokeCap.Round
        )

        val dotR = w * 0.075f
        // Obsidian mill on top
        drawCircle(FlatPalette.PlayerOne, dotR, Offset(pad, pad))
        drawCircle(FlatPalette.PlayerOne, dotR, Offset(mid, pad))
        drawCircle(FlatPalette.PlayerOne, dotR, Offset(w - pad, pad))

        // Terracotta pieces on inner bottom
        drawCircle(FlatPalette.PlayerTwo, dotR, Offset(innerPad, w - innerPad))
        drawCircle(FlatPalette.PlayerTwo, dotR, Offset(w - innerPad, w - innerPad))
    }
}
