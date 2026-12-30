package com.ninemensmorris.app.ui

import androidx.lifecycle.ViewModel
import com.ninemensmorris.app.engine.GameAction
import com.ninemensmorris.app.engine.GameConfig
import com.ninemensmorris.app.engine.GameMode
import com.ninemensmorris.app.engine.GameState
import com.ninemensmorris.app.engine.Mill
import com.ninemensmorris.app.engine.NineMensMorrisEngine
import com.ninemensmorris.app.engine.Player
import com.ninemensmorris.app.engine.TurnAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AppScreen {
    HOME,
    PLAYING
}

data class GameUiState(
    val screen: AppScreen = AppScreen.HOME,
    val flyingEnabled: Boolean = true,
    val gameState: GameState = NineMensMorrisEngine.createInitialState(),
    val selectedPosition: Int? = null,
    val validDestinations: Set<Int> = emptySet(),
    val movablePositions: Set<Int> = emptySet(),
    val capturablePositions: Set<Int> = emptySet(),
    val activeMills: List<Pair<Mill, Player>> = emptyList(),
    val canUndo: Boolean = false,
    val showRulesSheet: Boolean = false
)

class GameViewModel : ViewModel() {

    private val history = ArrayDeque<GameState>()
    private val _uiState = MutableStateFlow(buildUiState(NineMensMorrisEngine.createInitialState()))
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    fun setFlyingEnabled(enabled: Boolean) {
        _uiState.update { it.copy(flyingEnabled = enabled) }
    }

    fun setShowRules(visible: Boolean) {
        _uiState.update { it.copy(showRulesSheet = visible) }
    }

    fun startLocalTwoPlayerGame() {
        history.clear()
        val config = GameConfig(
            mode = GameMode.LocalTwoPlayer,
            flyingEnabled = _uiState.value.flyingEnabled
        )
        val initial = NineMensMorrisEngine.createInitialState(config)
        _uiState.value = buildUiState(
            gameState = initial,
            screen = AppScreen.PLAYING,
            flyingEnabled = config.flyingEnabled,
            showRulesSheet = false
        )
    }

    fun restartGame() {
        val config = _uiState.value.gameState.config
        history.clear()
        val initial = NineMensMorrisEngine.createInitialState(config)
        _uiState.value = buildUiState(
            gameState = initial,
            screen = AppScreen.PLAYING,
            flyingEnabled = config.flyingEnabled,
            showRulesSheet = false
        )
    }

    fun returnHome() {
        history.clear()
        _uiState.update {
            it.copy(
                screen = AppScreen.HOME,
                selectedPosition = null,
                validDestinations = emptySet(),
                canUndo = false
            )
        }
    }

    fun undo() {
        val previous = history.removeLastOrNull() ?: return
        _uiState.value = buildUiState(
            gameState = previous,
            screen = _uiState.value.screen,
            flyingEnabled = _uiState.value.flyingEnabled,
            showRulesSheet = _uiState.value.showRulesSheet
        )
    }

    fun onPointTapped(position: Int) {
        val currentUi = _uiState.value
        val state = currentUi.gameState
        if (state.isGameOver) return

        when (state.turnAction) {
            TurnAction.PLACE -> {
                applyActionIfValid(GameAction.Place(position))
            }

            TurnAction.CAPTURE -> {
                applyActionIfValid(GameAction.Capture(position))
            }

            TurnAction.MOVE -> {
                val selected = currentUi.selectedPosition
                when {
                    selected == position -> {
                        // Tapping the selected piece again deselects it.
                        _uiState.update {
                            it.copy(selectedPosition = null, validDestinations = emptySet())
                        }
                    }

                    selected != null && position in currentUi.validDestinations -> {
                        applyActionIfValid(GameAction.Move(from = selected, to = position))
                    }

                    state.board[position] == state.currentPlayer &&
                        position in currentUi.movablePositions -> {
                        val destinations = NineMensMorrisEngine.getValidDestinations(state, position)
                        _uiState.update {
                            it.copy(
                                selectedPosition = position,
                                validDestinations = destinations
                            )
                        }
                    }

                    else -> {
                        if (selected != null) {
                            _uiState.update {
                                it.copy(selectedPosition = null, validDestinations = emptySet())
                            }
                        }
                    }
                }
            }
        }
    }

    private fun applyActionIfValid(action: GameAction) {
        val currentUi = _uiState.value
        val nextState = NineMensMorrisEngine.tryApplyAction(currentUi.gameState, action) ?: return
        history.addLast(currentUi.gameState)
        _uiState.value = buildUiState(
            gameState = nextState,
            screen = currentUi.screen,
            flyingEnabled = currentUi.flyingEnabled,
            showRulesSheet = currentUi.showRulesSheet
        )
    }

    private fun buildUiState(
        gameState: GameState,
        screen: AppScreen = AppScreen.HOME,
        flyingEnabled: Boolean = gameState.config.flyingEnabled,
        showRulesSheet: Boolean = false
    ): GameUiState {
        return GameUiState(
            screen = screen,
            flyingEnabled = flyingEnabled,
            gameState = gameState,
            selectedPosition = null,
            validDestinations = emptySet(),
            movablePositions = NineMensMorrisEngine.getMovablePositions(gameState),
            capturablePositions = NineMensMorrisEngine.getCapturablePositions(gameState),
            activeMills = NineMensMorrisEngine.allActiveMills(gameState.board),
            canUndo = history.isNotEmpty(),
            showRulesSheet = showRulesSheet
        )
    }
}
