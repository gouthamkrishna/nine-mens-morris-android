package com.ninemensmorris.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ninemensmorris.app.ui.AppScreen
import com.ninemensmorris.app.ui.GameViewModel
import com.ninemensmorris.app.ui.components.RulesBottomSheet
import com.ninemensmorris.app.ui.screens.GameScreen
import com.ninemensmorris.app.ui.screens.HomeScreen
import com.ninemensmorris.app.ui.theme.NineMensMorrisTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NineMensMorrisTheme {
                val gameViewModel: GameViewModel = viewModel()
                val uiState by gameViewModel.uiState.collectAsState()

                when (uiState.screen) {
                    AppScreen.HOME -> HomeScreen(
                        flyingEnabled = uiState.flyingEnabled,
                        onToggleFlying = gameViewModel::setFlyingEnabled,
                        onStartLocalTwoPlayer = gameViewModel::startLocalTwoPlayerGame,
                        onOpenRules = { gameViewModel.setShowRules(true) }
                    )

                    AppScreen.PLAYING -> GameScreen(
                        uiState = uiState,
                        onPointTapped = gameViewModel::onPointTapped,
                        onUndo = gameViewModel::undo,
                        onRestart = gameViewModel::restartGame,
                        onBackHome = gameViewModel::returnHome,
                        onOpenRules = { gameViewModel.setShowRules(true) }
                    )
                }

                if (uiState.showRulesSheet) {
                    RulesBottomSheet(onDismiss = { gameViewModel.setShowRules(false) })
                }
            }
        }
    }
}
