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
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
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
import com.ninemensmorris.app.engine.GameMode
import com.ninemensmorris.app.engine.GameState
import com.ninemensmorris.app.engine.GameStatus
import com.ninemensmorris.app.engine.Player
import com.ninemensmorris.app.engine.PlayerPhase
import com.ninemensmorris.app.engine.TurnAction
import com.ninemensmorris.app.ui.GameUiState
import com.ninemensmorris.app.ui.components.MorrisBoardCanvas
import com.ninemensmorris.app.ui.components.playerFillColor
import com.ninemensmorris.app.ui.components.playerOnFillColor
import com.ninemensmorris.app.ui.theme.AppTheme
import com.ninemensmorris.app.ui.theme.FlatColors
import com.ninemensmorris.app.ui.theme.ThemeMode

@Composable
fun GameScreen(
    uiState: GameUiState,
    onPointTapped: (Int) -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onBackHome: () -> Unit,
    onOpenRules: () -> Unit,
    onCycleTheme: () -> Unit
) {
    val colors = AppTheme.colors
    val state = uiState.gameState
    val mode = state.config.mode

    // In VsAi mode, always seat the human player at the bottom and the AI at the top.
    val topPlayer: Player
    val bottomPlayer: Player
    when (mode) {
        GameMode.LocalTwoPlayer -> {
            topPlayer = Player.TWO
            bottomPlayer = Player.ONE
        }

        is GameMode.VsAi -> {
            topPlayer = mode.aiPlayer
            bottomPlayer = mode.aiPlayer.opponent()
        }
    }

    val themeIcon = when (uiState.themeMode) {
        ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
        ThemeMode.LIGHT -> Icons.Outlined.LightMode
        ThemeMode.DARK -> Icons.Outlined.DarkMode
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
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
                colors = colors,
                onClick = onBackHome
            )

            PhaseBadge(state = state, colors = colors)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FlatIconButton(
                    icon = themeIcon,
                    contentDescription = "Theme: ${uiState.themeMode.label}",
                    colors = colors,
                    onClick = onCycleTheme
                )
                FlatIconButton(
                    icon = Icons.AutoMirrored.Outlined.HelpOutline,
                    contentDescription = "How to play",
                    colors = colors,
                    onClick = onOpenRules
                )
            }
        }

        // 2. Top Player HUD
        PlayerHudCard(
            player = topPlayer,
            label = playerDisplayLabel(topPlayer, mode),
            state = state,
            isActive = !state.isGameOver && state.currentPlayer == topPlayer,
            colors = colors
        )

        // 3. Status Prompt Strip + Board
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StatusBanner(
                state = state,
                hasSelection = uiState.selectedPosition != null,
                isAiThinking = uiState.isAiThinking,
                colors = colors
            )

            MorrisBoardCanvas(
                gameState = state,
                selectedPosition = uiState.selectedPosition,
                validDestinations = uiState.validDestinations,
                capturablePositions = uiState.capturablePositions,
                activeMills = uiState.activeMills,
                interactionEnabled = !state.isGameOver && !uiState.isAiThinking,
                onPointTapped = onPointTapped
            )
        }

        // 4. Bottom Player HUD
        PlayerHudCard(
            player = bottomPlayer,
            label = playerDisplayLabel(bottomPlayer, mode),
            state = state,
            isActive = !state.isGameOver && state.currentPlayer == bottomPlayer,
            colors = colors
        )

        // 5. Bottom Controls (Undo, Moves, Reset)
        val undoLabel = when (mode) {
            is GameMode.VsAi -> {
                val human = mode.aiPlayer.opponent()
                val left = if (uiState.hasUndoRemaining(human)) 1 else 0
                "Undo ($left)"
            }

            GameMode.LocalTwoPlayer -> {
                val owner = uiState.undoOwner
                when {
                    owner == null -> "Undo"
                    uiState.hasUndoRemaining(owner) -> {
                        val tag = if (owner == Player.ONE) "P1" else "P2"
                        "Undo · $tag"
                    }

                    else -> "Undo used"
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FlatActionPill(
                icon = Icons.AutoMirrored.Rounded.Undo,
                label = undoLabel,
                enabled = uiState.canUndo,
                colors = colors,
                onClick = onUndo
            )

            Text(
                text = "MOVES · ${state.moveCount}",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                color = colors.textMuted
            )

            FlatActionPill(
                icon = Icons.Rounded.Refresh,
                label = "Reset",
                enabled = state.moveCount > 0 || state.turnAction == TurnAction.CAPTURE,
                colors = colors,
                onClick = onRestart
            )
        }
    }

    if (state.isGameOver) {
        GameOverDialog(
            status = state.status,
            mode = mode,
            moveCount = state.moveCount,
            colors = colors,
            onPlayAgain = onRestart,
            onBackHome = onBackHome
        )
    }
}

private fun playerDisplayLabel(player: Player, mode: GameMode): String = when (mode) {
    GameMode.LocalTwoPlayer -> player.displayName
    is GameMode.VsAi -> {
        if (player == mode.aiPlayer) "AI · ${mode.difficulty.label}" else "You"
    }
}

@Composable
private fun PhaseBadge(
    state: GameState,
    colors: FlatColors
) {
    val isCapture = !state.isGameOver && state.turnAction == TurnAction.CAPTURE
    val label = when {
        state.isGameOver -> "GAME OVER"
        isCapture -> "MILL · CAPTURE"
        state.currentPhase == PlayerPhase.PLACING -> "PHASE 1 · PLACING"
        state.currentPhase == PlayerPhase.MOVING -> "PHASE 2 · MOVING"
        else -> "PHASE 3 · FLYING"
    }

    val bg = if (isCapture) colors.captureSoft else colors.surface
    val borderColor = if (isCapture) colors.captureAccent else colors.border
    val textColor = if (isCapture) colors.captureAccent else colors.textPrimary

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
    hasSelection: Boolean,
    isAiThinking: Boolean,
    colors: FlatColors
) {
    val mode = state.config.mode
    val (text, accentColor) = when (val status = state.status) {
        is GameStatus.Won -> {
            val winnerText = when (mode) {
                GameMode.LocalTwoPlayer -> "${status.winner.displayName} wins!"
                is GameMode.VsAi -> if (status.winner == mode.aiPlayer) "AI wins!" else "You win!"
            }
            winnerText to playerFillColor(status.winner, colors)
        }

        is GameStatus.Draw -> "Game drawn" to colors.textSecondary
        GameStatus.InProgress -> {
            val name = playerDisplayLabel(state.currentPlayer, mode)
            val color = playerFillColor(state.currentPlayer, colors)

            if (isAiThinking) {
                val aiActionText = if (state.turnAction == TurnAction.CAPTURE) {
                    "$name formed a mill · Choosing capture…"
                } else {
                    "$name is thinking…"
                }
                aiActionText to color
            } else {
                when (state.turnAction) {
                    TurnAction.PLACE -> "$name — Tap an empty point to place" to color
                    TurnAction.CAPTURE -> "$name formed a mill — Tap an opponent piece to remove" to colors.captureAccent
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
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.boardSurface, RoundedCornerShape(12.dp))
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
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
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PlayerHudCard(
    player: Player,
    label: String,
    state: GameState,
    isActive: Boolean,
    colors: FlatColors
) {
    val playerColor = playerFillColor(player, colors)
    val onPlayerColor = playerOnFillColor(player, colors)
    val unplaced = state.unplacedCount(player)
    val onBoard = state.onBoardCount(player)
    val phase = state.phaseOf(player)

    val cardShape = RoundedCornerShape(14.dp)
    val borderColor = if (isActive) playerColor else colors.border
    val borderWidth = if (isActive) 2.dp else 1.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.boardSurface, cardShape)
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
                        text = label,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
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
                                color = onPlayerColor
                            )
                        }
                    }
                    if (phase == PlayerPhase.FLYING && !state.isGameOver) {
                        Box(
                            modifier = Modifier
                                .background(colors.millAccent.copy(alpha = 0.22f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "FLY",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = colors.textPrimary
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
                    color = colors.textSecondary
                )
            }
        }

        // 9 minimalist piece pips: filled = in hand, ring = on board, muted = lost
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0 until BoardTopology.PIECES_PER_PLAYER) {
                when {
                    i < unplaced -> {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(playerColor, CircleShape)
                        )
                    }

                    i < unplaced + onBoard -> {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .border(1.8.dp, playerColor, CircleShape)
                        )
                    }

                    else -> {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(colors.lostPip, CircleShape)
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
    colors: FlatColors,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.boardSurface)
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = colors.textPrimary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun FlatActionPill(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    colors: FlatColors,
    onClick: () -> Unit
) {
    val contentColor = if (enabled) colors.textPrimary else colors.textMuted
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) colors.boardSurface else colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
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
    mode: GameMode,
    moveCount: Int,
    colors: FlatColors,
    onPlayAgain: () -> Unit,
    onBackHome: () -> Unit
) {
    val title: String
    val subtitle: String
    val badgeColor: Color

    when (status) {
        is GameStatus.Won -> {
            title = when (mode) {
                GameMode.LocalTwoPlayer -> "${status.winner.displayName} Wins"
                is GameMode.VsAi -> if (status.winner == mode.aiPlayer) "AI Wins" else "You Win!"
            }
            subtitle = status.reason.description
            badgeColor = playerFillColor(status.winner, colors)
        }

        is GameStatus.Draw -> {
            title = "Draw"
            subtitle = status.reason.description
            badgeColor = colors.millAccent
        }

        GameStatus.InProgress -> return
    }

    Dialog(onDismissRequest = {}) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.boardSurface, RoundedCornerShape(20.dp))
                .border(1.5.dp, colors.border, RoundedCornerShape(20.dp))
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
                color = colors.textPrimary
            )

            Text(
                text = subtitle,
                fontSize = 14.sp,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Completed in $moveCount moves",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textMuted
            )

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primaryButtonBg)
                    .clickable(onClick = onPlayAgain)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Play Again",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primaryButtonText
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.background)
                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                    .clickable(onClick = onBackHome)
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Main Menu",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
            }
        }
    }
}
