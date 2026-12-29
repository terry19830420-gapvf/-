package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.model.InterpretLanguage

@Immutable
data class TaiVietExtendedColors(
    val zhAccent: Color,
    val zhOnAccent: Color,
    val zhContainer: Color,
    val zhOnContainer: Color,
    val viAccent: Color,
    val viOnAccent: Color,
    val viContainer: Color,
    val viOnContainer: Color,
    val readyGreen: Color,
    val readyGreenContainer: Color,
    val warningAmber: Color,
    val warningAmberContainer: Color,
    val cardElevated: Color,
) {
    fun accentFor(language: InterpretLanguage): Color = when (language) {
        InterpretLanguage.ZH_TW -> zhAccent
        InterpretLanguage.VI_VN -> viAccent
    }

    fun onAccentFor(language: InterpretLanguage): Color = when (language) {
        InterpretLanguage.ZH_TW -> zhOnAccent
        InterpretLanguage.VI_VN -> viOnAccent
    }

    fun containerFor(language: InterpretLanguage): Color = when (language) {
        InterpretLanguage.ZH_TW -> zhContainer
        InterpretLanguage.VI_VN -> viContainer
    }

    fun onContainerFor(language: InterpretLanguage): Color = when (language) {
        InterpretLanguage.ZH_TW -> zhOnContainer
        InterpretLanguage.VI_VN -> viOnContainer
    }
}

private val LightExtendedColors = TaiVietExtendedColors(
    zhAccent = CeladonPrimary,
    zhOnAccent = CeladonOnPrimary,
    zhContainer = CeladonContainer,
    zhOnContainer = CeladonOnContainer,
    viAccent = TerracottaSecondary,
    viOnAccent = TerracottaOnSecondary,
    viContainer = TerracottaContainer,
    viOnContainer = TerracottaOnContainer,
    readyGreen = ReadyGreen,
    readyGreenContainer = ReadyGreenContainer,
    warningAmber = AmberStatus,
    warningAmberContainer = AmberContainer,
    cardElevated = AlabasterSurface,
)

private val DarkExtendedColors = TaiVietExtendedColors(
    zhAccent = DarkCeladonPrimary,
    zhOnAccent = DarkCeladonOnPrimary,
    zhContainer = DarkCeladonContainer,
    zhOnContainer = DarkCeladonOnContainer,
    viAccent = DarkTerracottaSecondary,
    viOnAccent = DarkTerracottaOnSecondary,
    viContainer = DarkTerracottaContainer,
    viOnContainer = DarkTerracottaOnContainer,
    readyGreen = DarkReadyGreen,
    readyGreenContainer = DarkReadyGreenContainer,
    warningAmber = DarkAmberStatus,
    warningAmberContainer = DarkAmberContainer,
    cardElevated = CharcoalSurface,
)

val LocalTaiVietColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = CeladonPrimary,
    onPrimary = CeladonOnPrimary,
    primaryContainer = CeladonContainer,
    onPrimaryContainer = CeladonOnContainer,
    secondary = TerracottaSecondary,
    onSecondary = TerracottaOnSecondary,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = TerracottaOnContainer,
    background = WarmIvoryBackground,
    onBackground = InkOnSurface,
    surface = AlabasterSurface,
    onSurface = InkOnSurface,
    surfaceVariant = WarmTintSurfaceVariant,
    onSurfaceVariant = MutedInk,
    outline = OutlineStone,
    outlineVariant = WarmTintSurfaceVariant,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkCeladonPrimary,
    onPrimary = DarkCeladonOnPrimary,
    primaryContainer = DarkCeladonContainer,
    onPrimaryContainer = DarkCeladonOnContainer,
    secondary = DarkTerracottaSecondary,
    onSecondary = DarkTerracottaOnSecondary,
    secondaryContainer = DarkTerracottaContainer,
    onSecondaryContainer = DarkTerracottaOnContainer,
    background = CharcoalBackground,
    onBackground = LightInkOnDark,
    surface = CharcoalSurface,
    onSurface = LightInkOnDark,
    surfaceVariant = CharcoalSurfaceVariant,
    onSurfaceVariant = MutedInkOnDark,
    outline = OutlineCharcoal,
    outlineVariant = CharcoalSurfaceVariant,
)

@Composable
fun TaiVietTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalTaiVietColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}

object TaiVietTokens {
    val colors: TaiVietExtendedColors
        @Composable get() = LocalTaiVietColors.current
}
