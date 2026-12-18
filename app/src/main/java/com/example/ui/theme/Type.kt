package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val GeistFontFamily = FontFamily(
    Font(R.font.geist, FontWeight.Normal),
    Font(R.font.geist, FontWeight.SemiBold),
)

val GeistMonoFontFamily = FontFamily(
    Font(R.font.geist_mono, FontWeight.Normal),
    Font(R.font.geist_mono, FontWeight.SemiBold),
)

// Scale: 11 / 13 / 15 / 17 / 24 / 40. Weights 400 and 600 only.
fun buildTracerTypography(scaleMultiplier: Float = 1f): Typography {
    fun s(size: Float) = (size * scaleMultiplier).sp
    return Typography(
        displayLarge = TextStyle(
            fontFamily = GeistMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = s(40f),
            lineHeight = s(44f),
            fontFeatureSettings = "tnum",
        ),
        headlineMedium = TextStyle(
            fontFamily = GeistFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = s(24f),
            lineHeight = s(30f),
        ),
        titleMedium = TextStyle(
            fontFamily = GeistFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = s(17f),
            lineHeight = s(24f),
        ),
        bodyLarge = TextStyle(
            fontFamily = GeistFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = s(17f),
            lineHeight = s(25.5f),
        ),
        bodyMedium = TextStyle(
            fontFamily = GeistFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = s(15f),
            lineHeight = s(21f),
        ),
        bodySmall = TextStyle(
            fontFamily = GeistFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = s(13f),
            lineHeight = s(18.2f),
        ),
        labelLarge = TextStyle(
            fontFamily = GeistFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = s(15f),
            lineHeight = s(20f),
        ),
        labelMedium = TextStyle(
            fontFamily = GeistFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = s(13f),
            lineHeight = s(16f),
        ),
        labelSmall = TextStyle(
            fontFamily = GeistFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = s(11f),
            lineHeight = s(14f),
            letterSpacing = 0.8.sp,
        ),
    )
}

object TracerTextStyles {
    val mono40 = TextStyle(
        fontFamily = GeistMonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        fontFeatureSettings = "tnum",
    )
    val mono24 = TextStyle(
        fontFamily = GeistMonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 26.4.sp,
        fontFeatureSettings = "tnum",
    )
    val mono17 = TextStyle(
        fontFamily = GeistMonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 18.7.sp,
        fontFeatureSettings = "tnum",
    )
    val mono15 = TextStyle(
        fontFamily = GeistMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 16.5.sp,
        fontFeatureSettings = "tnum",
    )
    val mono13 = TextStyle(
        fontFamily = GeistMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 14.3.sp,
        fontFeatureSettings = "tnum",
    )
    val mono11 = TextStyle(
        fontFamily = GeistMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 12.1.sp,
        fontFeatureSettings = "tnum",
    )
}
