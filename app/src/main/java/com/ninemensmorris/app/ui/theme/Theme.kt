package com.ninemensmorris.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Flat, high-contrast Bauhaus/stone color palette designed for zero-shadow visual clarity.
 */
object FlatPalette {
    val Background = Color(0xFFF5F2EB)
    val Surface = Color(0xFFEAE5DB)
    val BoardSurface = Color(0xFFFBF9F5)
    val Border = Color(0xFFDAD4C7)
    val BoardLine = Color(0xFFBDB5A5)
    val EmptyNode = Color(0xFFA9A08F)

    val TextPrimary = Color(0xFF1E242B)
    val TextSecondary = Color(0xFF6B665D)
    val TextMuted = Color(0xFF969085)

    val PlayerOne = Color(0xFF1E242B)      // Obsidian
    val PlayerOneInner = Color(0xFF424B57)
    val PlayerOneSoft = Color(0x261E242B)

    val PlayerTwo = Color(0xFFD65A3E)      // Terracotta
    val PlayerTwoInner = Color(0xFFE6836C)
    val PlayerTwoSoft = Color(0x2AD65A3E)

    val MillAccent = Color(0xFFE09F3E)     // Ochre gold
    val CaptureAccent = Color(0xFFC93B3B)  // Flat crimson
    val CaptureSoft = Color(0x22C93B3B)
    val LastMoveMarker = Color(0xFF8C8579)
    val LostPip = Color(0xFFD5CFC3)
}

private val LightColors = lightColorScheme(
    primary = FlatPalette.PlayerOne,
    onPrimary = Color.White,
    secondary = FlatPalette.PlayerTwo,
    onSecondary = Color.White,
    background = FlatPalette.Background,
    onBackground = FlatPalette.TextPrimary,
    surface = FlatPalette.BoardSurface,
    onSurface = FlatPalette.TextPrimary,
    surfaceVariant = FlatPalette.Surface,
    onSurfaceVariant = FlatPalette.TextSecondary,
    outline = FlatPalette.Border,
    error = FlatPalette.CaptureAccent
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        letterSpacing = 1.2.sp,
        color = FlatPalette.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = 0.2.sp,
        color = FlatPalette.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = FlatPalette.TextPrimary
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 0.8.sp,
        color = FlatPalette.TextSecondary
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.6.sp,
        color = FlatPalette.TextSecondary
    )
)

@Composable
fun NineMensMorrisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = AppTypography,
        content = content
    )
}
