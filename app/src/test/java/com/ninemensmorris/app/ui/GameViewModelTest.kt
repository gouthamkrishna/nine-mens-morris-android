package com.ninemensmorris.app.ui

import com.ninemensmorris.app.engine.Player
import com.ninemensmorris.app.engine.TurnAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameViewModelTest {

    @Test
    fun startGamePlaceUndoAndRestartFlow() {
        val vm = GameViewModel()
        assertEquals(AppScreen.HOME, vm.uiState.value.screen)

        vm.setFlyingEnabled(false)
        vm.startLocalTwoPlayerGame()

        assertEquals(AppScreen.PLAYING, vm.uiState.value.screen)
        assertFalse(vm.uiState.value.gameState.config.flyingEnabled)
        assertFalse(vm.uiState.value.canUndo)

        // Player 1 places at 0
        vm.onPointTapped(0)
        assertEquals(Player.ONE, vm.uiState.value.gameState.board[0])
        assertEquals(Player.TWO, vm.uiState.value.gameState.currentPlayer)
        assertTrue(vm.uiState.value.canUndo)

        // Undo reverts placement
        vm.undo()
        assertNull(vm.uiState.value.gameState.board[0])
        assertEquals(Player.ONE, vm.uiState.value.gameState.currentPlayer)
        assertFalse(vm.uiState.value.canUndo)

        // Place again and restart
        vm.onPointTapped(1)
        vm.onPointTapped(2)
        assertEquals(2, vm.uiState.value.gameState.moveCount)
        vm.restartGame()
        assertEquals(0, vm.uiState.value.gameState.moveCount)
        assertNull(vm.uiState.value.gameState.board[1])
        assertEquals(TurnAction.PLACE, vm.uiState.value.gameState.turnAction)
    }
}
