package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode { SYSTEM, DARK, LIGHT }

val TracerShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
)

@Composable
fun TracerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    pureBlackOled: Boolean = true,
    accentOption: AccentOption = AccentOption.SLATE_BLUE,
    colorBlindPalette: Boolean = false,
    textScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val tracerColors = if (darkTheme) {
        TracerColors(
            background = if (pureBlackOled) DarkBackgroundOled else DarkBackgroundSoft,
            surface = DarkSurface,
            raisedSurface = DarkRaisedSurface,
            hairline = DarkHairline,
            textPrimary = DarkTextPrimary,
            textSecondary = DarkTextSecondary,
            textDisabled = DarkTextDisabled,
            profit = if (colorBlindPalette) ColorBlindProfitDark else ProfitGreenDark,
            loss = if (colorBlindPalette) ColorBlindLossDark else LossRedDark,
            warning = WarningAmberDark,
            accent = accentOption.darkColor,
            onAccent = Color(0xFF06101E),
            isDark = true,
        )
    } else {
        TracerColors(
            background = LightBackground,
            surface = LightSurface,
            raisedSurface = LightRaisedSurface,
            hairline = LightHairline,
            textPrimary = LightTextPrimary,
            textSecondary = LightTextSecondary,
            textDisabled = LightTextDisabled,
            profit = if (colorBlindPalette) ColorBlindProfitLight else ProfitGreenLight,
            loss = if (colorBlindPalette) ColorBlindLossLight else LossRedLight,
            warning = WarningAmberLight,
            accent = accentOption.lightColor,
            onAccent = Color.White,
            isDark = false,
        )
    }

    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = tracerColors.accent,
            onPrimary = tracerColors.onAccent,
            secondary = tracerColors.textSecondary,
            onSecondary = tracerColors.background,
            background = tracerColors.background,
            onBackground = tracerColors.textPrimary,
            surface = tracerColors.surface,
            onSurface = tracerColors.textPrimary,
            surfaceVariant = tracerColors.raisedSurface,
            onSurfaceVariant = tracerColors.textSecondary,
            outline = tracerColors.hairline,
            error = tracerColors.loss,
            onError = Color.Black,
        )
    } else {
        lightColorScheme(
            primary = tracerColors.accent,
            onPrimary = tracerColors.onAccent,
            secondary = tracerColors.textSecondary,
            onSecondary = tracerColors.surface,
            background = tracerColors.background,
            onBackground = tracerColors.textPrimary,
            surface = tracerColors.surface,
            onSurface = tracerColors.textPrimary,
            surfaceVariant = tracerColors.raisedSurface,
            onSurfaceVariant = tracerColors.textSecondary,
            outline = tracerColors.hairline,
            error = tracerColors.loss,
            onError = Color.White,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalTracerColors provides tracerColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = buildTracerTypography(textScale),
            shapes = TracerShapes,
            content = content,
        )
    }
}

object TracerThemeTokens {
    val colors: TracerColors
        @Composable get() = LocalTracerColors.current
}
