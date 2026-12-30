package com.ninemensmorris.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    fun next(): ThemeMode = when (this) {
        SYSTEM -> LIGHT
        LIGHT -> DARK
        DARK -> SYSTEM
    }
}

@Immutable
data class FlatColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceElevatedBorder: Color,
    val boardSurface: Color,
    val border: Color,
    val boardLine: Color,
    val emptyNode: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val playerOne: Color,
    val playerOneInner: Color,
    val playerOneSoft: Color,
    val playerOneOnFill: Color,
    val playerTwo: Color,
    val playerTwoInner: Color,
    val playerTwoSoft: Color,
    val playerTwoOnFill: Color,
    val primaryButtonBg: Color,
    val primaryButtonText: Color,
    val millAccent: Color,
    val captureAccent: Color,
    val captureSoft: Color,
    val lastMoveMarker: Color,
    val lostPip: Color
)

val LightFlatColors = FlatColors(
    isDark = false,
    background = Color(0xFFF5F2EB),
    surface = Color(0xFFEAE5DB),
    surfaceElevated = Color(0xFFFBF9F5),
    surfaceElevatedBorder = Color(0xFFD6CFC1),
    boardSurface = Color(0xFFFBF9F5),
    border = Color(0xFFDAD4C7),
    boardLine = Color(0xFFBDB5A5),
    emptyNode = Color(0xFFA9A08F),
    textPrimary = Color(0xFF1E242B),
    textSecondary = Color(0xFF6B665D),
    textMuted = Color(0xFF969085),
    playerOne = Color(0xFF1E242B),       // Deep Obsidian
    playerOneInner = Color(0xFF424B57),
    playerOneSoft = Color(0x261E242B),
    playerOneOnFill = Color(0xFFFBF9F5),
    playerTwo = Color(0xFFD65A3E),       // Terracotta
    playerTwoInner = Color(0xFFE6836C),
    playerTwoSoft = Color(0x2AD65A3E),
    playerTwoOnFill = Color(0xFFFFFFFF),
    primaryButtonBg = Color(0xFF1E242B),
    primaryButtonText = Color(0xFFFBF9F5),
    millAccent = Color(0xFFE09F3E),      // Ochre gold
    captureAccent = Color(0xFFC93B3B),   // Flat crimson
    captureSoft = Color(0x22C93B3B),
    lastMoveMarker = Color(0xFF8C8579),
    lostPip = Color(0xFFD5CFC3)
)

val DarkFlatColors = FlatColors(
    isDark = true,
    background = Color(0xFF13161B),      // Matte Charcoal
    surface = Color(0xFF1D222A),         // Flat Slate
    surfaceElevated = Color(0xFF2C3442), // Clearly lifted active pill surface in Dark Mode
    surfaceElevatedBorder = Color(0xFF455064),
    boardSurface = Color(0xFF181C22),    // Matte Dark Board
    border = Color(0xFF2D3440),
    boardLine = Color(0xFF485263),
    emptyNode = Color(0xFF6C788C),
    textPrimary = Color(0xFFF2EFE9),     // Warm Ivory
    textSecondary = Color(0xFFA3ABB6),
    textMuted = Color(0xFF6F7785),
    playerOne = Color(0xFFEAE5DA),       // Crisp Alabaster (high contrast on dark slate)
    playerOneInner = Color(0xFFB8B0A0),
    playerOneSoft = Color(0x30EAE5DA),
    playerOneOnFill = Color(0xFF13161B),
    playerTwo = Color(0xFFE86F51),       // Vibrant Flat Terracotta
    playerTwoInner = Color(0xFFF49F8A),
    playerTwoSoft = Color(0x30E86F51),
    playerTwoOnFill = Color(0xFF13161B),
    primaryButtonBg = Color(0xFFEAE5DA),
    primaryButtonText = Color(0xFF13161B),
    millAccent = Color(0xFFF0B44C),      // Warm Gold
    captureAccent = Color(0xFFEF5350),   // Crisp Crimson
    captureSoft = Color(0x2BEF5350),
    lastMoveMarker = Color(0xFF7B8596),
    lostPip = Color(0xFF2E3542)
)

val LocalFlatColors = staticCompositionLocalOf { LightFlatColors }

object AppTheme {
    val colors: FlatColors
        @Composable
        @ReadOnlyComposable
        get() = LocalFlatColors.current
}

private fun materialSchemeFor(palette: FlatColors) = if (palette.isDark) {
    darkColorScheme(
        primary = palette.primaryButtonBg,
        onPrimary = palette.primaryButtonText,
        secondary = palette.playerTwo,
        onSecondary = palette.playerTwoOnFill,
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.boardSurface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surface,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.border,
        error = palette.captureAccent
    )
} else {
    lightColorScheme(
        primary = palette.primaryButtonBg,
        onPrimary = palette.primaryButtonText,
        secondary = palette.playerTwo,
        onSecondary = palette.playerTwoOnFill,
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.boardSurface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surface,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.border,
        error = palette.captureAccent
    )
}

private fun typographyFor(palette: FlatColors) = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        letterSpacing = 1.2.sp,
        color = palette.textPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = 0.2.sp,
        color = palette.textPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = palette.textPrimary
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 0.8.sp,
        color = palette.textSecondary
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.6.sp,
        color = palette.textSecondary
    )
)

@Composable
fun NineMensMorrisTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = if (useDark) DarkFlatColors else LightFlatColors

    CompositionLocalProvider(LocalFlatColors provides palette) {
        MaterialTheme(
            colorScheme = materialSchemeFor(palette),
            typography = typographyFor(palette),
            content = content
        )
    }
}
