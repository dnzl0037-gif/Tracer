package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Dark OLED-first tokens
val DarkBackgroundOled = Color(0xFF000000)
val DarkBackgroundSoft = Color(0xFF07090C)
val DarkSurface = Color(0xFF0B0D10)
val DarkRaisedSurface = Color(0xFF12151A)
val DarkHairline = Color(0xFF1C2026)
val DarkTextPrimary = Color(0xFFE8ECEF)
val DarkTextSecondary = Color(0xFF8A929C)
val DarkTextDisabled = Color(0xFF4A515A)

// Light tokens
val LightBackground = Color(0xFFF7F9FB)
val LightSurface = Color(0xFFFFFFFF)
val LightRaisedSurface = Color(0xFFEDF1F5)
val LightHairline = Color(0xFFDCE2E9)
val LightTextPrimary = Color(0xFF0F141A)
val LightTextSecondary = Color(0xFF525E6B)
val LightTextDisabled = Color(0xFF9AA4AF)

// Semantic status colors
val ProfitGreenDark = Color(0xFF2EBD85)
val LossRedDark = Color(0xFFF0616D)
val WarningAmberDark = Color(0xFFE0A93B)

val ProfitGreenLight = Color(0xFF138A5B)
val LossRedLight = Color(0xFFC93B47)
val WarningAmberLight = Color(0xFFB37D14)

// Color-blind friendly (Blue / Orange)
val ColorBlindProfitDark = Color(0xFF4DA3FF)
val ColorBlindLossDark = Color(0xFFF59E0B)
val ColorBlindProfitLight = Color(0xFF1D63D8)
val ColorBlindLossLight = Color(0xFFC26408)

enum class AccentOption(val key: String, val label: String, val darkColor: Color, val lightColor: Color) {
    SLATE_BLUE("slate_blue", "Slate Blue", Color(0xFF7DA8FF), Color(0xFF3366CC)),
    SAGE_TEAL("sage_teal", "Sage Teal", Color(0xFF6BC4A6), Color(0xFF1E8765)),
    MUTED_AMBER("muted_amber", "Warm Sand", Color(0xFFD6A85A), Color(0xFF9E6E1F)),
    DUSK_INDIGO("dusk_indigo", "Dusk Indigo", Color(0xFFA799FF), Color(0xFF5A4FCF)),
    FROST_CYAN("frost_cyan", "Frost Cyan", Color(0xFF7EC8E3), Color(0xFF1B7B9C));

    companion object {
        fun fromKey(key: String?): AccentOption =
            entries.firstOrNull { it.key == key } ?: SLATE_BLUE
    }
}

@Immutable
data class TracerColors(
    val background: Color,
    val surface: Color,
    val raisedSurface: Color,
    val hairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textDisabled: Color,
    val profit: Color,
    val loss: Color,
    val warning: Color,
    val accent: Color,
    val onAccent: Color,
    val isDark: Boolean,
)

val LocalTracerColors = staticCompositionLocalOf {
    TracerColors(
        background = DarkBackgroundOled,
        surface = DarkSurface,
        raisedSurface = DarkRaisedSurface,
        hairline = DarkHairline,
        textPrimary = DarkTextPrimary,
        textSecondary = DarkTextSecondary,
        textDisabled = DarkTextDisabled,
        profit = ProfitGreenDark,
        loss = LossRedDark,
        warning = WarningAmberDark,
        accent = AccentOption.SLATE_BLUE.darkColor,
        onAccent = Color(0xFF06101E),
        isDark = true,
    )
}
