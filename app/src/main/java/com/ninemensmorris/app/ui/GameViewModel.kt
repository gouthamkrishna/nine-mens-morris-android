package com.ninemensmorris.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ninemensmorris.app.engine.AiDifficulty
import com.ninemensmorris.app.engine.GameAction
import com.ninemensmorris.app.engine.GameConfig
import com.ninemensmorris.app.engine.GameMode
import com.ninemensmorris.app.engine.GameState
import com.ninemensmorris.app.engine.Mill
import com.ninemensmorris.app.engine.NineMensMorrisEngine
import com.ninemensmorris.app.engine.Player
import com.ninemensmorris.app.engine.TurnAction
import com.ninemensmorris.app.engine.ai.NineMensMorrisAi
import com.ninemensmorris.app.ui.theme.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppScreen {
    HOME,
    PLAYING
}

data class GameUiState(
    val screen: AppScreen = AppScreen.HOME,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val flyingEnabled: Boolean = true,
    val selectedAiDifficulty: AiDifficulty = AiDifficulty.MEDIUM,
    val humanPlaysFirst: Boolean = true,
    val gameState: GameState = NineMensMorrisEngine.createInitialState(),
    val selectedPosition: Int? = null,
    val validDestinations: Set<Int> = emptySet(),
    val movablePositions: Set<Int> = emptySet(),
    val capturablePositions: Set<Int> = emptySet(),
    val activeMills: List<Pair<Mill, Player>> = emptyList(),
    val isAiThinking: Boolean = false,
    val canUndo: Boolean = false,
    val showRulesSheet: Boolean = false
)

class GameViewModel @JvmOverloads constructor(
    private val aiThinkDelayMs: Long = 380L,
    private val aiCaptureDelayMs: Long = 460L
) : ViewModel() {

    private val history = ArrayDeque<GameState>()
    private var aiJob: Job? = null

    private val _uiState = MutableStateFlow(buildUiState(NineMensMorrisEngine.createInitialState()))
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun cycleThemeMode() {
        _uiState.update { it.copy(themeMode = it.themeMode.next()) }
    }

    fun setFlyingEnabled(enabled: Boolean) {
        _uiState.update { it.copy(flyingEnabled = enabled) }
    }

    fun setAiDifficulty(difficulty: AiDifficulty) {
        _uiState.update { it.copy(selectedAiDifficulty = difficulty) }
    }

    fun setHumanPlaysFirst(first: Boolean) {
        _uiState.update { it.copy(humanPlaysFirst = first) }
    }

    fun setShowRules(visible: Boolean) {
        _uiState.update { it.copy(showRulesSheet = visible) }
    }

    fun startLocalTwoPlayerGame() {
        val current = _uiState.value
        startGameWithConfig(
            GameConfig(
                mode = GameMode.LocalTwoPlayer,
                flyingEnabled = current.flyingEnabled
            )
        )
    }

    fun startVsAiGame() {
        val current = _uiState.value
        val aiPlayer = if (current.humanPlaysFirst) Player.TWO else Player.ONE
        startGameWithConfig(
            GameConfig(
                mode = GameMode.VsAi(
                    difficulty = current.selectedAiDifficulty,
                    aiPlayer = aiPlayer
                ),
                flyingEnabled = current.flyingEnabled
            )
        )
    }

    private fun startGameWithConfig(config: GameConfig) {
        cancelAiJob()
        history.clear()
        val initial = NineMensMorrisEngine.createInitialState(config)
        val current = _uiState.value
        _uiState.value = buildUiState(
            gameState = initial,
            base = current.copy(screen = AppScreen.PLAYING, showRulesSheet = false, isAiThinking = false)
        )
        scheduleAiTurnIfNeeded()
    }

    fun restartGame() {
        startGameWithConfig(_uiState.value.gameState.config)
    }

    fun returnHome() {
        cancelAiJob()
        history.clear()
        _uiState.update {
            it.copy(
                screen = AppScreen.HOME,
                selectedPosition = null,
                validDestinations = emptySet(),
                isAiThinking = false,
                canUndo = false
            )
        }
    }

    fun undo() {
        val current = _uiState.value
        if (history.isEmpty()) return

        cancelAiJob()
        val mode = current.gameState.config.mode

        val targetState: GameState = when (mode) {
            GameMode.LocalTwoPlayer -> history.removeLast()
            is GameMode.VsAi -> {
                // Roll back past AI replies so Undo lands cleanly on the human's previous decision.
                var popped = history.removeLast()
                while (popped.currentPlayer == mode.aiPlayer && history.isNotEmpty()) {
                    popped = history.removeLast()
                }
                popped
            }
        }

        _uiState.value = buildUiState(
            gameState = targetState,
            base = current.copy(isAiThinking = false)
        )
        scheduleAiTurnIfNeeded()
    }

    fun onPointTapped(position: Int) {
        val currentUi = _uiState.value
        val state = currentUi.gameState
        if (state.isGameOver || currentUi.isAiThinking) return

        val mode = state.config.mode
        if (mode is GameMode.VsAi && state.currentPlayer == mode.aiPlayer) return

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
            base = currentUi.copy(isAiThinking = false)
        )
        scheduleAiTurnIfNeeded()
    }

    private fun scheduleAiTurnIfNeeded() {
        val currentUi = _uiState.value
        if (currentUi.screen != AppScreen.PLAYING) return

        val state = currentUi.gameState
        if (state.isGameOver) return

        val mode = state.config.mode as? GameMode.VsAi ?: return
        if (state.currentPlayer != mode.aiPlayer) return

        cancelAiJob()
        _uiState.update { it.copy(isAiThinking = true, selectedPosition = null, validDestinations = emptySet()) }

        aiJob = viewModelScope.launch {
            val pauseMs = if (state.turnAction == TurnAction.CAPTURE) aiCaptureDelayMs else aiThinkDelayMs
            if (pauseMs > 0L) delay(pauseMs)

            val ai = NineMensMorrisAi(mode.difficulty)
            val action = ai.chooseAction(state)

            // Guard against stale job after undo/restart
            val latest = _uiState.value
            if (latest.screen != AppScreen.PLAYING || latest.gameState != state) return@launch

            val nextState = NineMensMorrisEngine.tryApplyAction(state, action) ?: return@launch
            history.addLast(state)
            _uiState.value = buildUiState(
                gameState = nextState,
                base = latest.copy(isAiThinking = false)
            )

            // If the AI formed a mill, it still has a pending capture turn; schedule it cleanly.
            scheduleAiTurnIfNeeded()
        }
    }

    private fun cancelAiJob() {
        aiJob?.cancel()
        aiJob = null
    }

    private fun canUndoInCurrentState(state: GameState): Boolean {
        if (history.isEmpty()) return false
        val mode = state.config.mode
        return when (mode) {
            GameMode.LocalTwoPlayer -> true
            is GameMode.VsAi -> history.any { it.currentPlayer != mode.aiPlayer }
        }
    }

    private fun buildUiState(
        gameState: GameState,
        base: GameUiState = GameUiState()
    ): GameUiState {
        return base.copy(
            gameState = gameState,
            selectedPosition = null,
            validDestinations = emptySet(),
            movablePositions = NineMensMorrisEngine.getMovablePositions(gameState),
            capturablePositions = NineMensMorrisEngine.getCapturablePositions(gameState),
            activeMills = NineMensMorrisEngine.allActiveMills(gameState.board),
            canUndo = canUndoInCurrentState(gameState)
        )
    }

    override fun onCleared() {
        cancelAiJob()
        super.onCleared()
    }
}
