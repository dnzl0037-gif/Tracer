package com.example.ui.theme

import androidx.compose.animation.core.CubicBezierEasing

enum class AnimationPreference { FULL, REDUCED, OFF }

object AppMotion {
    const val MICRO_MS = 120
    const val STANDARD_MS = 200
    const val TRANSITION_MS = 220
    const val MAX_SCREEN_MS = 300

    // Signature logo draw timings
    const val LOGO_ZIGZAG_MS = 450
    const val LOGO_ARROW_MS = 120
    const val LOGO_SPEED_LINE_MS = 160
    const val LOGO_SPEED_GAP_MS = 60
    const val LOGO_HOLD_MS = 150
    const val LOGO_HERO_MS = 350

    // Home reveal timings
    const val HOME_STAGGER_MS = 60
    const val HOME_ITEM_MS = 220
    const val HERO_TICKER_MS = 500
    const val SPARKLINE_DRAW_MS = 600
    const val RISK_METER_MS = 400

    // Charts & micro-interactions
    const val EQUITY_DRAW_MS = 700
    const val DRAWDOWN_FADE_MS = 250
    const val PERIOD_MORPH_MS = 350
    const val SHEET_SLIDE_MS = 240
    const val ROW_COLLAPSE_MS = 200
    const val HIGHLIGHT_FADE_MS = 800
    const val PRESS_SCALE = 0.97f

    val EaseOutCubic = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)
    val EaseInCubic = CubicBezierEasing(0.32f, 0f, 0.67f, 0f)
    val EaseInOutCubic = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
}
