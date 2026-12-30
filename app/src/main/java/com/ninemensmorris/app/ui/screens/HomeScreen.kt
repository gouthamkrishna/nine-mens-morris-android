package com.ninemensmorris.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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
import com.ninemensmorris.app.engine.AiDifficulty
import com.ninemensmorris.app.ui.theme.AppTheme
import com.ninemensmorris.app.ui.theme.FlatColors
import com.ninemensmorris.app.ui.theme.ThemeMode

@Composable
fun HomeScreen(
    themeMode: ThemeMode,
    flyingEnabled: Boolean,
    selectedAiDifficulty: AiDifficulty,
    humanPlaysFirst: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleFlying: (Boolean) -> Unit,
    onSelectAiDifficulty: (AiDifficulty) -> Unit,
    onSelectHumanPlaysFirst: (Boolean) -> Unit,
    onStartLocalTwoPlayer: () -> Unit,
    onStartVsAi: () -> Unit,
    onOpenRules: () -> Unit
) {
    val colors = AppTheme.colors

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
    ) {
        val viewportHeight = maxHeight

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewportHeight)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Emblem + Minimalist Title
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MinimalMorrisLogo(colors = colors, modifier = Modifier.size(80.dp))

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "NINE MEN'S MORRIS",
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "MILLS · CLASSIC STRATEGY",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.6.sp,
                            color = colors.textSecondary
                        )
                    }
                }

                // Mode cards
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Card 1: Play vs AI (Easy / Medium / Hard + Side toggle)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.boardSurface)
                            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Play vs AI",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Single player against computer",
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                            }

                            // Compact 1st / 2nd side selector with lifted active contrast
                            Row(
                                modifier = Modifier
                                    .background(colors.surface, RoundedCornerShape(10.dp))
                                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                SideChip(
                                    label = "1st",
                                    dotColor = colors.playerOne,
                                    selected = humanPlaysFirst,
                                    colors = colors,
                                    onClick = { onSelectHumanPlaysFirst(true) }
                                )
                                SideChip(
                                    label = "2nd",
                                    dotColor = colors.playerTwo,
                                    selected = !humanPlaysFirst,
                                    colors = colors,
                                    onClick = { onSelectHumanPlaysFirst(false) }
                                )
                            }
                        }

                        // Difficulty Segmented Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AiDifficulty.entries.forEach { tier ->
                                val isSelected = tier == selectedAiDifficulty
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) colors.primaryButtonBg else colors.surface)
                                        .border(
                                            width = 1.dp,
                                            color = if (isSelected) colors.primaryButtonBg else colors.border,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { onSelectAiDifficulty(tier) }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tier.label,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) colors.primaryButtonText else colors.textSecondary
                                    )
                                }
                            }
                        }

                        // Start vs AI CTA
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.primaryButtonBg)
                                .clickable(onClick = onStartVsAi)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Start vs AI (${selectedAiDifficulty.label})",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primaryButtonText
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Start vs AI",
                                tint = colors.primaryButtonText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Card 2: Local 2 Players
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.boardSurface)
                            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                            .clickable(onClick = onStartLocalTwoPlayer)
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Local 2 Players",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Pass & play on the same device",
                                fontSize = 12.5.sp,
                                color = colors.textSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Start Local 2 Players",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Card 3: Settings (Flying Rule + Theme Mode)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.boardSurface)
                            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Flying Rule Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Flying Rule (3 Pieces)",
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Jump to any empty point when down to 3",
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                            }
                            Switch(
                                checked = flyingEnabled,
                                onCheckedChange = onToggleFlying,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.primaryButtonText,
                                    checkedTrackColor = colors.primaryButtonBg,
                                    uncheckedThumbColor = colors.textSecondary,
                                    uncheckedTrackColor = colors.surface,
                                    uncheckedBorderColor = colors.border
                                )
                            )
                        }

                        // Divider hairline
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(colors.border)
                        )

                        // Theme Mode Segmented Control (System / Light / Dark) with elevated Dark contrast
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Appearance",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.surface, RoundedCornerShape(10.dp))
                                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                ThemeMode.entries.forEach { mode ->
                                    val selected = mode == themeMode
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selected) colors.surfaceElevated else Color.Transparent)
                                            .border(
                                                width = if (selected) 1.dp else 0.dp,
                                                color = if (selected) colors.surfaceElevatedBorder else Color.Transparent,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .clickable { onSelectThemeMode(mode) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = mode.label,
                                            fontSize = 12.5.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) colors.textPrimary else colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }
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
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "How to Play",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun SideChip(
    label: String,
    dotColor: Color,
    selected: Boolean,
    colors: FlatColors,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) colors.surfaceElevated else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) colors.surfaceElevatedBorder else Color.Transparent,
                shape = RoundedCornerShape(7.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(dotColor, CircleShape)
        )
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) colors.textPrimary else colors.textSecondary
        )
    }
}

@Composable
private fun MinimalMorrisLogo(
    colors: FlatColors,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val pad = w * 0.14f
        val outer = w - pad * 2f
        val innerPad = w * 0.30f
        val inner = w - innerPad * 2f
        val mid = w / 2f
        val stroke = Stroke(width = 2.5.dp.toPx())

        drawRect(
            color = colors.textPrimary,
            topLeft = Offset(pad, pad),
            size = Size(outer, outer),
            style = stroke
        )
        drawRect(
            color = colors.textPrimary,
            topLeft = Offset(innerPad, innerPad),
            size = Size(inner, inner),
            style = stroke
        )
        val spokeStroke = 2.5.dp.toPx()
        drawLine(colors.textPrimary, Offset(mid, pad), Offset(mid, innerPad), spokeStroke, StrokeCap.Round)
        drawLine(colors.textPrimary, Offset(w - pad, mid), Offset(w - innerPad, mid), spokeStroke, StrokeCap.Round)
        drawLine(colors.textPrimary, Offset(mid, w - pad), Offset(mid, w - innerPad), spokeStroke, StrokeCap.Round)
        drawLine(colors.textPrimary, Offset(pad, mid), Offset(innerPad, mid), spokeStroke, StrokeCap.Round)

        drawLine(
            color = colors.millAccent,
            start = Offset(pad, pad),
            end = Offset(w - pad, pad),
            strokeWidth = 3.5.dp.toPx(),
            cap = StrokeCap.Round
        )

        val dotR = w * 0.075f
        drawCircle(colors.playerOne, dotR, Offset(pad, pad))
        drawCircle(colors.playerOne, dotR, Offset(mid, pad))
        drawCircle(colors.playerOne, dotR, Offset(w - pad, pad))

        drawCircle(colors.playerTwo, dotR, Offset(innerPad, w - innerPad))
        drawCircle(colors.playerTwo, dotR, Offset(w - innerPad, w - innerPad))
    }
}
