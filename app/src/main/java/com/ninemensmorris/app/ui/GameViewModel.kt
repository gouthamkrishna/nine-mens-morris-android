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
    val undoUsedOne: Boolean = false,
    val undoUsedTwo: Boolean = false,
    val undoOwner: Player? = null,
    val canUndo: Boolean = false,
    val showRulesSheet: Boolean = false
) {
    fun hasUndoRemaining(player: Player): Boolean = when (player) {
        Player.ONE -> !undoUsedOne
        Player.TWO -> !undoUsedTwo
    }
}

class GameViewModel @JvmOverloads constructor(
    private val aiThinkDelayMs: Long = 380L,
    private val aiCaptureDelayMs: Long = 460L
) : ViewModel() {

    private companion object {
        // Bounded history keeps memory strictly O(1): once-per-player undo never needs more than a few recent plies.
        const val MAX_HISTORY_SIZE = 8
    }

    private val history = ArrayDeque<GameState>()
    private var aiJob: Job? = null
    private var pendingAiCapture: Int? = null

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
            base = current.copy(
                screen = AppScreen.PLAYING,
                showRulesSheet = false,
                isAiThinking = false,
                undoUsedOne = false,
                undoUsedTwo = false
            )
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
                undoUsedOne = false,
                undoUsedTwo = false,
                undoOwner = null,
                canUndo = false
            )
        }
    }

    /**
     * Undoes the most recent player turn, strictly capped at once per game per player.
     * - In Local 2 Players: consumes the undo allowance of the player whose last action is reverted.
     * - In Play vs AI: rolls back past any AI reply to the human player's previous turn and consumes
     *   the human player's single undo for this game.
     */
    fun undo() {
        val current = _uiState.value
        if (!current.canUndo || history.isEmpty()) return

        val actingUndoOwner = current.undoOwner ?: return
        if (!current.hasUndoRemaining(actingUndoOwner)) return

        cancelAiJob()
        val mode = current.gameState.config.mode

        val targetState: GameState = when (mode) {
            GameMode.LocalTwoPlayer -> history.removeLast()
            is GameMode.VsAi -> {
                var popped = history.removeLast()
                while (popped.currentPlayer == mode.aiPlayer && history.isNotEmpty()) {
                    popped = history.removeLast()
                }
                popped
            }
        }

        val nextBase = current.copy(
            isAiThinking = false,
            undoUsedOne = current.undoUsedOne || actingUndoOwner == Player.ONE,
            undoUsedTwo = current.undoUsedTwo || actingUndoOwner == Player.TWO
        )

        _uiState.value = buildUiState(
            gameState = targetState,
            base = nextBase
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
        pushHistory(currentUi.gameState)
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
            val minPauseMs = if (state.turnAction == TurnAction.CAPTURE) aiCaptureDelayMs else aiThinkDelayMs
            val startMs = System.currentTimeMillis()

            val cachedCapture = if (state.turnAction == TurnAction.CAPTURE) pendingAiCapture else null
            pendingAiCapture = null

            val action: GameAction = if (
                cachedCapture != null &&
                cachedCapture in NineMensMorrisEngine.getCapturablePositions(state)
            ) {
                GameAction.Capture(cachedCapture)
            } else {
                val ai = NineMensMorrisAi(mode.difficulty)
                val result = ai.chooseActionWithStatsAsync(state)
                pendingAiCapture = result.plannedCapture
                result.action
            }

            val elapsedMs = System.currentTimeMillis() - startMs
            val remainingDelayMs = minPauseMs - elapsedMs
            if (remainingDelayMs > 0L) delay(remainingDelayMs)

            val latest = _uiState.value
            if (latest.screen != AppScreen.PLAYING || latest.gameState != state) return@launch

            val nextState = NineMensMorrisEngine.tryApplyAction(state, action) ?: return@launch
            pushHistory(state)
            _uiState.value = buildUiState(
                gameState = nextState,
                base = latest.copy(isAiThinking = false)
            )

            scheduleAiTurnIfNeeded()
        }
    }

    private fun pushHistory(state: GameState) {
        history.addLast(state)
        while (history.size > MAX_HISTORY_SIZE) {
            history.removeFirst()
        }
    }

    private fun cancelAiJob() {
        aiJob?.cancel()
        aiJob = null
        pendingAiCapture = null
    }

    private fun resolveUndoOwner(state: GameState): Player? {
        if (history.isEmpty() || state.isGameOver) return null
        return when (val mode = state.config.mode) {
            GameMode.LocalTwoPlayer -> history.last().currentPlayer
            is GameMode.VsAi -> {
                val human = mode.aiPlayer.opponent()
                if (history.any { it.currentPlayer == human }) human else null
            }
        }
    }

    private fun buildUiState(
        gameState: GameState,
        base: GameUiState = GameUiState()
    ): GameUiState {
        val owner = resolveUndoOwner(gameState)
        val canUndoNow = owner != null && base.hasUndoRemaining(owner)
        return base.copy(
            gameState = gameState,
            selectedPosition = null,
            validDestinations = emptySet(),
            movablePositions = NineMensMorrisEngine.getMovablePositions(gameState),
            capturablePositions = NineMensMorrisEngine.getCapturablePositions(gameState),
            activeMills = NineMensMorrisEngine.allActiveMills(gameState.board),
            undoOwner = owner,
            canUndo = canUndoNow
        )
    }

    override fun onCleared() {
        cancelAiJob()
        super.onCleared()
    }
}
