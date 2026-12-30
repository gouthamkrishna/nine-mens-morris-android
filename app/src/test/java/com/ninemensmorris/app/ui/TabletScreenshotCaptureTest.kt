package com.ninemensmorris.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.ninemensmorris.app.engine.AiDifficulty
import com.ninemensmorris.app.engine.GameConfig
import com.ninemensmorris.app.engine.GameMode
import com.ninemensmorris.app.engine.GameState
import com.ninemensmorris.app.engine.GameStatus
import com.ninemensmorris.app.engine.LastMoveInfo
import com.ninemensmorris.app.engine.NineMensMorrisEngine
import com.ninemensmorris.app.engine.Player
import com.ninemensmorris.app.engine.TurnAction
import com.ninemensmorris.app.ui.screens.GameScreen
import com.ninemensmorris.app.ui.screens.HomeScreen
import com.ninemensmorris.app.ui.theme.NineMensMorrisTheme
import com.ninemensmorris.app.ui.theme.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Renders pixel-accurate Jetpack Compose tablet screenshots (portrait 800x1280dp and
 * landscape 1280x800dp) using Robolectric's native Skia graphics engine.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabletScreenshotCaptureTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val outputDir = File(
        System.getProperty("screenshot.output.dir") ?: "build/outputs/tablet_screenshots"
    ).apply { mkdirs() }

    private fun sampleMidGameUiState(themeMode: ThemeMode): GameUiState {
        val board = MutableList<Player?>(24) { null }.apply {
            // Player 1 (Human)
            this[1] = Player.ONE
            this[7] = Player.ONE
            this[10] = Player.ONE
            this[19] = Player.ONE
            this[22] = Player.ONE
            this[23] = Player.ONE
            // Player 2 (AI Hard) with active mill (12, 13, 14) and (8, 15, 14)
            this[5] = Player.TWO
            this[8] = Player.TWO
            this[12] = Player.TWO
            this[13] = Player.TWO
            this[14] = Player.TWO
            this[15] = Player.TWO
            this[16] = Player.TWO
            this[20] = Player.TWO
            this[21] = Player.TWO
        }
        val state = GameState(
            board = board,
            currentPlayer = Player.ONE,
            unplacedOne = 0,
            unplacedTwo = 0,
            turnAction = TurnAction.MOVE,
            status = GameStatus.InProgress,
            config = GameConfig(mode = GameMode.VsAi(AiDifficulty.HARD, Player.TWO), flyingEnabled = true),
            moveCount = 18,
            lastMove = LastMoveInfo(player = Player.TWO, from = null, to = 16, captured = 9)
        )
        return GameUiState(
            screen = AppScreen.PLAYING,
            themeMode = themeMode,
            gameState = state,
            selectedPosition = 19,
            validDestinations = NineMensMorrisEngine.getValidDestinations(state, 19),
            movablePositions = NineMensMorrisEngine.getMovablePositions(state),
            capturablePositions = emptySet(),
            activeMills = NineMensMorrisEngine.allActiveMills(board),
            canUndo = true,
            undoOwner = Player.ONE
        )
    }

    private fun saveRootPng(filename: String) {
        composeRule.waitForIdle()
        var bitmap: Bitmap? = null
        composeRule.runOnUiThread {
            val view = composeRule.activity.window.decorView.rootView
            val w = view.width.coerceAtLeast(1)
            val h = view.height.coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            view.draw(canvas)
            bitmap = bmp
        }
        val outFile = File(outputDir, filename)
        FileOutputStream(outFile).use { stream ->
            requireNotNull(bitmap).compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        assertTrue(outFile.exists() && outFile.length() > 1024L)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h1280dp-xhdpi")
    fun capturePortraitTabletHomeDark() {
        composeRule.setContent {
            NineMensMorrisTheme(themeMode = ThemeMode.DARK) {
                HomeScreen(
                    themeMode = ThemeMode.DARK,
                    flyingEnabled = true,
                    selectedAiDifficulty = AiDifficulty.HARD,
                    humanPlaysFirst = true,
                    onSelectThemeMode = {},
                    onToggleFlying = {},
                    onSelectAiDifficulty = {},
                    onSelectHumanPlaysFirst = {},
                    onStartLocalTwoPlayer = {},
                    onStartVsAi = {},
                    onOpenRules = {}
                )
            }
        }
        saveRootPng("tablet_portrait_home_dark.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h1280dp-xhdpi")
    fun capturePortraitTabletGameLight() {
        val uiState = sampleMidGameUiState(ThemeMode.LIGHT)
        composeRule.setContent {
            NineMensMorrisTheme(themeMode = ThemeMode.LIGHT) {
                GameScreen(
                    uiState = uiState,
                    onPointTapped = {},
                    onUndo = {},
                    onRestart = {},
                    onBackHome = {},
                    onOpenRules = {},
                    onCycleTheme = {}
                )
            }
        }
        saveRootPng("tablet_portrait_game_light.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h800dp-xhdpi")
    fun captureLandscapeTabletHomeDark() {
        composeRule.setContent {
            NineMensMorrisTheme(themeMode = ThemeMode.DARK) {
                HomeScreen(
                    themeMode = ThemeMode.DARK,
                    flyingEnabled = true,
                    selectedAiDifficulty = AiDifficulty.HARD,
                    humanPlaysFirst = true,
                    onSelectThemeMode = {},
                    onToggleFlying = {},
                    onSelectAiDifficulty = {},
                    onSelectHumanPlaysFirst = {},
                    onStartLocalTwoPlayer = {},
                    onStartVsAi = {},
                    onOpenRules = {}
                )
            }
        }
        saveRootPng("tablet_landscape_home_dark.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h800dp-xhdpi")
    fun captureLandscapeTabletGameDark() {
        val uiState = sampleMidGameUiState(ThemeMode.DARK)
        composeRule.setContent {
            NineMensMorrisTheme(themeMode = ThemeMode.DARK) {
                GameScreen(
                    uiState = uiState,
                    onPointTapped = {},
                    onUndo = {},
                    onRestart = {},
                    onBackHome = {},
                    onOpenRules = {},
                    onCycleTheme = {}
                )
            }
        }
        saveRootPng("tablet_landscape_game_dark.png")
    }
}
