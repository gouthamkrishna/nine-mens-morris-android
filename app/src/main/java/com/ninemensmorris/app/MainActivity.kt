package com.ninemensmorris.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ninemensmorris.app.ui.AppScreen
import com.ninemensmorris.app.ui.GameViewModel
import com.ninemensmorris.app.ui.components.RulesBottomSheet
import com.ninemensmorris.app.ui.screens.GameScreen
import com.ninemensmorris.app.ui.screens.HomeScreen
import com.ninemensmorris.app.ui.theme.AppTheme
import com.ninemensmorris.app.ui.theme.NineMensMorrisTheme
import com.ninemensmorris.app.ui.theme.ThemePreferences

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val themePrefs = remember { ThemePreferences(applicationContext) }
            val gameViewModel: GameViewModel = viewModel()
            val uiState by gameViewModel.uiState.collectAsState()

            LaunchedEffect(Unit) {
                gameViewModel.setThemeMode(themePrefs.loadThemeMode())
            }

            NineMensMorrisTheme(themeMode = uiState.themeMode) {
                val isDark = AppTheme.colors.isDark
                LaunchedEffect(isDark) {
                    val barStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                    enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                }

                when (uiState.screen) {
                    AppScreen.HOME -> HomeScreen(
                        themeMode = uiState.themeMode,
                        flyingEnabled = uiState.flyingEnabled,
                        selectedAiDifficulty = uiState.selectedAiDifficulty,
                        humanPlaysFirst = uiState.humanPlaysFirst,
                        onSelectThemeMode = { mode ->
                            themePrefs.saveThemeMode(mode)
                            gameViewModel.setThemeMode(mode)
                        },
                        onToggleFlying = gameViewModel::setFlyingEnabled,
                        onSelectAiDifficulty = gameViewModel::setAiDifficulty,
                        onSelectHumanPlaysFirst = gameViewModel::setHumanPlaysFirst,
                        onStartLocalTwoPlayer = gameViewModel::startLocalTwoPlayerGame,
                        onStartVsAi = gameViewModel::startVsAiGame,
                        onOpenRules = { gameViewModel.setShowRules(true) }
                    )

                    AppScreen.PLAYING -> GameScreen(
                        uiState = uiState,
                        onPointTapped = gameViewModel::onPointTapped,
                        onUndo = gameViewModel::undo,
                        onRestart = gameViewModel::restartGame,
                        onBackHome = gameViewModel::returnHome,
                        onOpenRules = { gameViewModel.setShowRules(true) },
                        onCycleTheme = {
                            val next = uiState.themeMode.next()
                            themePrefs.saveThemeMode(next)
                            gameViewModel.setThemeMode(next)
                        }
                    )
                }

                if (uiState.showRulesSheet) {
                    RulesBottomSheet(onDismiss = { gameViewModel.setShowRules(false) })
                }
            }
        }
    }
}
