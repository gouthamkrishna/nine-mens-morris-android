package com.ninemensmorris.app.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ninemensmorris.app.engine.BoardTopology
import com.ninemensmorris.app.engine.GameState
import com.ninemensmorris.app.engine.GameStatus
import com.ninemensmorris.app.engine.Player
import com.ninemensmorris.app.engine.PlayerPhase
import com.ninemensmorris.app.engine.TurnAction
import com.ninemensmorris.app.ui.GameUiState
import com.ninemensmorris.app.ui.components.MorrisBoardCanvas
import com.ninemensmorris.app.ui.components.playerFillColor
import com.ninemensmorris.app.ui.theme.FlatPalette

@Composable
fun GameScreen(
    uiState: GameUiState,
    onPointTapped: (Int) -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onBackHome: () -> Unit,
    onOpenRules: () -> Unit
) {
    val state = uiState.gameState

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FlatPalette.Background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. Minimal Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FlatIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back to menu",
                onClick = onBackHome
            )

            PhaseBadge(state = state)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FlatIconButton(
                    icon = Icons.AutoMirrored.Outlined.HelpOutline,
                    contentDescription = "How to play",
                    onClick = onOpenRules
                )
                FlatIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Restart game",
                    onClick = onRestart
                )
            }
        }

        // 2. Player 2 HUD (Top)
        PlayerHudCard(
            player = Player.TWO,
            state = state,
            isActive = !state.isGameOver && state.currentPlayer == Player.TWO
        )

        // 3. Status Prompt Strip + Board
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StatusBanner(
                state = state,
                hasSelection = uiState.selectedPosition != null
            )

            MorrisBoardCanvas(
                gameState = state,
                selectedPosition = uiState.selectedPosition,
                validDestinations = uiState.validDestinations,
                capturablePositions = uiState.capturablePositions,
                activeMills = uiState.activeMills,
                onPointTapped = onPointTapped
            )
        }

        // 4. Player 1 HUD (Bottom)
        PlayerHudCard(
            player = Player.ONE,
            state = state,
            isActive = !state.isGameOver && state.currentPlayer == Player.ONE
        )

        // 5. Bottom Controls (Undo & Move Count)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FlatActionPill(
                icon = Icons.AutoMirrored.Rounded.Undo,
                label = "Undo",
                enabled = uiState.canUndo,
                onClick = onUndo
            )

            Text(
                text = "MOVES · ${state.moveCount}",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                color = FlatPalette.TextMuted
            )

            FlatActionPill(
                icon = Icons.Rounded.Refresh,
                label = "Reset",
                enabled = state.moveCount > 0 || state.turnAction == TurnAction.CAPTURE,
                onClick = onRestart
            )
        }
    }

    if (state.isGameOver) {
        GameOverDialog(
            status = state.status,
            moveCount = state.moveCount,
            onPlayAgain = onRestart,
            onBackHome = onBackHome
        )
    }
}

@Composable
private fun PhaseBadge(state: GameState) {
    val isCapture = !state.isGameOver && state.turnAction == TurnAction.CAPTURE
    val label = when {
        state.isGameOver -> "GAME OVER"
        isCapture -> "MILL · CAPTURE"
        state.currentPhase == PlayerPhase.PLACING -> "PHASE 1 · PLACING"
        state.currentPhase == PlayerPhase.MOVING -> "PHASE 2 · MOVING"
        else -> "PHASE 3 · FLYING"
    }

    val bg = if (isCapture) FlatPalette.CaptureSoft else FlatPalette.Surface
    val borderColor = if (isCapture) FlatPalette.CaptureAccent else FlatPalette.Border
    val textColor = if (isCapture) FlatPalette.CaptureAccent else FlatPalette.TextPrimary

    Box(
        modifier = Modifier
            .background(bg, RoundedCornerShape(10.dp))
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = textColor
        )
    }
}

@Composable
private fun StatusBanner(
    state: GameState,
    hasSelection: Boolean
) {
    val (text, accentColor) = when (val status = state.status) {
        is GameStatus.Won -> "${status.winner.displayName} wins!" to playerFillColor(status.winner)
        is GameStatus.Draw -> "Game drawn" to FlatPalette.TextSecondary
        is GameStatus.InProgress -> {
            val name = state.currentPlayer.displayName
            val color = playerFillColor(state.currentPlayer)
            when (state.turnAction) {
                TurnAction.PLACE -> "$name — Tap an empty point to place" to color
                TurnAction.CAPTURE -> "$name formed a mill — Tap an opponent piece to remove" to FlatPalette.CaptureAccent
                TurnAction.MOVE -> {
                    val isFlying = state.currentPhase == PlayerPhase.FLYING
                    when {
                        hasSelection && isFlying -> "$name — Tap any empty point to fly" to color
                        hasSelection -> "$name — Tap a highlighted point to move" to color
                        isFlying -> "$name (Flying) — Select any piece" to color
                        else -> "$name — Select a piece to move" to color
                    }
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(FlatPalette.BoardSurface, RoundedCornerShape(12.dp))
            .border(1.dp, FlatPalette.Border, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(accentColor, CircleShape)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = FlatPalette.TextPrimary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PlayerHudCard(
    player: Player,
    state: GameState,
    isActive: Boolean
) {
    val playerColor = playerFillColor(player)
    val unplaced = state.unplacedCount(player)
    val onBoard = state.onBoardCount(player)
    val phase = state.phaseOf(player)

    val cardShape = RoundedCornerShape(14.dp)
    val borderColor = if (isActive) playerColor else FlatPalette.Border
    val borderWidth = if (isActive) 2.dp else 1.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(FlatPalette.BoardSurface, cardShape)
            .border(borderWidth, borderColor, cardShape)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .background(playerColor, CircleShape)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = player.displayName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FlatPalette.TextPrimary
                    )
                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .background(playerColor, RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "TURN",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = Color.White
                            )
                        }
                    }
                    if (phase == PlayerPhase.FLYING && !state.isGameOver) {
                        Box(
                            modifier = Modifier
                                .background(FlatPalette.MillAccent.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "FLY",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = FlatPalette.TextPrimary
                            )
                        }
                    }
                }
                val subtext = if (unplaced > 0) {
                    "Hand: $unplaced  ·  Board: $onBoard"
                } else {
                    "On board: $onBoard"
                }
                Text(
                    text = subtext,
                    fontSize = 12.sp,
                    color = FlatPalette.TextSecondary
                )
            }
        }

        // 9 minimalist piece pips: filled = in hand, ring = on board, muted = lost
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0 until BoardTopology.PIECES_PER_PLAYER) {
                when {
                    i < unplaced -> {
                        // Unplaced in hand (solid dot)
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(playerColor, CircleShape)
                        )
                    }

                    i < unplaced + onBoard -> {
                        // Active on board (crisp ring)
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .border(1.8.dp, playerColor, CircleShape)
                        )
                    }

                    else -> {
                        // Captured / lost (muted dot)
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(FlatPalette.LostPip, CircleShape)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlatIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(FlatPalette.BoardSurface)
            .border(1.dp, FlatPalette.Border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = FlatPalette.TextPrimary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun FlatActionPill(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val contentColor = if (enabled) FlatPalette.TextPrimary else FlatPalette.TextMuted
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) FlatPalette.BoardSurface else FlatPalette.Surface)
            .border(1.dp, FlatPalette.Border, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = contentColor
        )
    }
}

@Composable
private fun GameOverDialog(
    status: GameStatus,
    moveCount: Int,
    onPlayAgain: () -> Unit,
    onBackHome: () -> Unit
) {
    val title: String
    val subtitle: String
    val badgeColor: Color

    when (status) {
        is GameStatus.Won -> {
            title = "${status.winner.displayName} Wins"
            subtitle = status.reason.description
            badgeColor = playerFillColor(status.winner)
        }

        is GameStatus.Draw -> {
            title = "Draw"
            subtitle = status.reason.description
            badgeColor = FlatPalette.MillAccent
        }

        GameStatus.InProgress -> return
    }

    Dialog(onDismissRequest = {}) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(FlatPalette.BoardSurface, RoundedCornerShape(20.dp))
                .border(1.5.dp, FlatPalette.Border, RoundedCornerShape(20.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(badgeColor, CircleShape)
            )

            Text(
                text = title,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = FlatPalette.TextPrimary
            )

            Text(
                text = subtitle,
                fontSize = 14.sp,
                color = FlatPalette.TextSecondary,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Completed in $moveCount moves",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = FlatPalette.TextMuted
            )

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(FlatPalette.PlayerOne)
                    .clickable(onClick = onPlayAgain)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Play Again",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(FlatPalette.Background)
                    .border(1.dp, FlatPalette.Border, RoundedCornerShape(12.dp))
                    .clickable(onClick = onBackHome)
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Main Menu",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FlatPalette.TextPrimary
                )
            }
        }
    }
}
