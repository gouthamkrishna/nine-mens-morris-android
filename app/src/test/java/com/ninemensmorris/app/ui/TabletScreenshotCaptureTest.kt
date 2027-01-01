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
import com.ninemensmorris.app.engine.Mill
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
 * Renders pixel-accurate Jetpack Compose Play Store screenshots for both
 * 7-inch tablets (600x960dp / 960x600dp @ xhdpi -> 1200x1920 / 1920x1200 px) and
 * 10-inch tablets (800x1280dp / 1280x800dp @ xhdpi -> 1600x2560 / 2560x1600 px)
 * using Robolectric's native Skia graphics engine.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabletScreenshotCaptureTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val outputDir = File(
        System.getProperty("screenshot.output.dir") ?: "build/outputs/tablet_screenshots"
    ).apply { mkdirs() }

    private fun midGameUiState(themeMode: ThemeMode): GameUiState {
        val board = MutableList<Player?>(24) { null }.apply {
            // Player 1 (You)
            this[1] = Player.ONE
            this[7] = Player.ONE
            this[10] = Player.ONE
            this[19] = Player.ONE
            this[22] = Player.ONE
            this[23] = Player.ONE
            // Player 2 (AI Hard) with active mills (12, 13, 14) and (8, 15, 14)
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

    private fun millCaptureUiState(themeMode: ThemeMode): GameUiState {
        val board = MutableList<Player?>(24) { null }.apply {
            // Player 1 (You) just completed mill (0, 1, 2)
            this[0] = Player.ONE
            this[1] = Player.ONE
            this[2] = Player.ONE
            this[9] = Player.ONE
            this[15] = Player.ONE
            this[21] = Player.ONE
            // Player 2 (AI Medium) has a protected mill (12, 13, 14) + 3 removable pieces (11, 16, 18)
            this[12] = Player.TWO
            this[13] = Player.TWO
            this[14] = Player.TWO
            this[11] = Player.TWO
            this[16] = Player.TWO
            this[18] = Player.TWO
        }
        val state = GameState(
            board = board,
            currentPlayer = Player.ONE,
            unplacedOne = 0,
            unplacedTwo = 0,
            turnAction = TurnAction.CAPTURE,
            status = GameStatus.InProgress,
            config = GameConfig(mode = GameMode.VsAi(AiDifficulty.MEDIUM, Player.TWO), flyingEnabled = true),
            moveCount = 24,
            lastFormedMills = listOf(Mill(0, 1, 2)),
            lastMove = LastMoveInfo(player = Player.ONE, from = 3, to = 2)
        )
        return GameUiState(
            screen = AppScreen.PLAYING,
            themeMode = themeMode,
            gameState = state,
            selectedPosition = null,
            validDestinations = emptySet(),
            movablePositions = emptySet(),
            capturablePositions = NineMensMorrisEngine.getCapturablePositions(state),
            activeMills = NineMensMorrisEngine.allActiveMills(board),
            canUndo = true,
            undoOwner = Player.ONE
        )
    }

    private fun flyingPhaseUiState(themeMode: ThemeMode): GameUiState {
        val board = MutableList<Player?>(24) { null }.apply {
            // Player 1 (You) down to 3 pieces -> Phase 3 FLYING!
            this[4] = Player.ONE
            this[14] = Player.ONE
            this[18] = Player.ONE
            // Player 2 (AI Hard) has 5 pieces including mill (0, 1, 2)
            this[0] = Player.TWO
            this[1] = Player.TWO
            this[2] = Player.TWO
            this[9] = Player.TWO
            this[11] = Player.TWO
        }
        val state = GameState(
            board = board,
            currentPlayer = Player.ONE,
            unplacedOne = 0,
            unplacedTwo = 0,
            turnAction = TurnAction.MOVE,
            status = GameStatus.InProgress,
            config = GameConfig(mode = GameMode.VsAi(AiDifficulty.HARD, Player.TWO), flyingEnabled = true),
            moveCount = 34,
            lastMove = LastMoveInfo(player = Player.TWO, from = 10, to = 11)
        )
        return GameUiState(
            screen = AppScreen.PLAYING,
            themeMode = themeMode,
            gameState = state,
            selectedPosition = 4,
            validDestinations = NineMensMorrisEngine.getValidDestinations(state, 4),
            movablePositions = NineMensMorrisEngine.getMovablePositions(state),
            capturablePositions = emptySet(),
            activeMills = NineMensMorrisEngine.allActiveMills(board),
            canUndo = true,
            undoOwner = Player.ONE
        )
    }

    private fun renderHome(themeMode: ThemeMode, relativePath: String) {
        composeRule.setContent {
            NineMensMorrisTheme(themeMode = themeMode) {
                HomeScreen(
                    themeMode = themeMode,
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
        saveRootPng(relativePath)
    }

    private fun renderGame(uiState: GameUiState, relativePath: String) {
        composeRule.setContent {
            NineMensMorrisTheme(themeMode = uiState.themeMode) {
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
        saveRootPng(relativePath)
    }

    private fun saveRootPng(relativePath: String) {
        // Advance clock cleanly instead of waiting indefinitely on the pulsing capture animation
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(250L)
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
        val outFile = File(outputDir, relativePath)
        outFile.parentFile?.mkdirs()
        FileOutputStream(outFile).use { stream ->
            requireNotNull(bitmap).compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        assertTrue(outFile.exists() && outFile.length() > 1024L)
    }

    // ==================== 7-INCH TABLET (1200x1920 / 1920x1200) ====================

    @Test
    @Config(sdk = [34], qualifiers = "w600dp-h960dp-xhdpi")
    fun capture7Inch01HomeDark() {
        renderHome(ThemeMode.DARK, "7-inch/tablet-7in-01-home-dark.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w960dp-h600dp-xhdpi")
    fun capture7Inch02GameLandscapeDark() {
        renderGame(midGameUiState(ThemeMode.DARK), "7-inch/tablet-7in-02-game-landscape-dark.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w960dp-h600dp-xhdpi")
    fun capture7Inch03MillCaptureLight() {
        renderGame(millCaptureUiState(ThemeMode.LIGHT), "7-inch/tablet-7in-03-mill-capture-light.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w600dp-h960dp-xhdpi")
    fun capture7Inch04GamePortraitLight() {
        renderGame(midGameUiState(ThemeMode.LIGHT), "7-inch/tablet-7in-04-game-portrait-light.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w960dp-h600dp-xhdpi")
    fun capture7Inch05FlyingDark() {
        renderGame(flyingPhaseUiState(ThemeMode.DARK), "7-inch/tablet-7in-05-flying-dark.png")
    }

    // ==================== 10-INCH TABLET (1600x2560 / 2560x1600) ====================

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h1280dp-xhdpi")
    fun capture10Inch01HomeDark() {
        renderHome(ThemeMode.DARK, "10-inch/tablet-10in-01-home-dark.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h800dp-xhdpi")
    fun capture10Inch02GameLandscapeDark() {
        renderGame(midGameUiState(ThemeMode.DARK), "10-inch/tablet-10in-02-game-landscape-dark.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h800dp-xhdpi")
    fun capture10Inch03MillCaptureLight() {
        renderGame(millCaptureUiState(ThemeMode.LIGHT), "10-inch/tablet-10in-03-mill-capture-light.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h1280dp-xhdpi")
    fun capture10Inch04GamePortraitLight() {
        renderGame(midGameUiState(ThemeMode.LIGHT), "10-inch/tablet-10in-04-game-portrait-light.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h800dp-xhdpi")
    fun capture10Inch05FlyingDark() {
        renderGame(flyingPhaseUiState(ThemeMode.DARK), "10-inch/tablet-10in-05-flying-dark.png")
    }
}
