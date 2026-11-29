package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// KhataWise Guidelines v2 §8:
// Inter (Latin & numbers) + Noto Sans Devanagari (Hindi), tabular-nums for all rupee amounts.
// Scale: 28 (screen titles, bold), 30-32 (hero total, bold, tight tracking),
// 17 (names and amounts, semibold), 14.5 (body, medium), 12.5 (captions and pills, semibold).
val KhataFontFamily: FontFamily = FontFamily.SansSerif

const val TabularNumsFeature = "tnum"

val Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = KhataFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        lineHeight = 52.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = TabularNumsFeature
    ),
    displayMedium = TextStyle(
        fontFamily = KhataFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.45).sp,
        fontFeatureSettings = TabularNumsFeature
    ),
    // Hero total: 30-32px bold with slight negative letter spacing
    headlineLarge = TextStyle(
        fontFamily = KhataFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 31.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = TabularNumsFeature
    ),
    // Screen titles: 28px bold
    headlineMedium = TextStyle(
        fontFamily = KhataFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 35.sp,
        letterSpacing = (-0.35).sp,
        fontFeatureSettings = TabularNumsFeature
    ),
    headlineSmall = TextStyle(
        fontFamily = KhataFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.25).sp,
        fontFeatureSettings = TabularNumsFeature
    ),
    titleLarge = TextStyle(
        fontFamily = KhataFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = TabularNumsFeature
    ),
    // Names and amounts: 17px semibold
    titleMedium = TextStyle(
        fontFamily = KhataFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 25.5.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = TabularNumsFeature
    ),
    titleSmall = TextStyle(
        fontFamily = KhataFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 22.5.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = TabularNumsFeature
    ),
    bodyLarge = TextStyle(
        fontFamily = KhataFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = TabularNumsFeature
    ),
    // Body: 14.5px medium (1.5x line-height for Devanagari matra clearance)
    bodyMedium = TextStyle(
        fontFamily = KhataFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.5.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = TabularNumsFeature
    ),
    bodySmall = TextStyle(
        fontFamily = KhataFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.15.sp,
        fontFeatureSettings = TabularNumsFeature
    ),
    labelLarge = TextStyle(
        fontFamily = KhataFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = TabularNumsFeature
    ),
    // Captions and pills: 12.5px semibold (1.5x line-height for Hindi pills/labels)
    labelMedium = TextStyle(
        fontFamily = KhataFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = TabularNumsFeature
    ),
    labelSmall = TextStyle(
        fontFamily = KhataFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.5.sp,
        lineHeight = 17.5.sp,
        letterSpacing = 0.15.sp,
        fontFeatureSettings = TabularNumsFeature
    )
)

/**
 * Guidelines v2.1 §3: Returns true if the string contains any Devanagari (Hindi) code point
 * so labels can add ~1.05em size and 1.5x line-height without clipping matras (ि ी ु ू े).
 */
fun containsDevanagari(text: String): Boolean =
    text.any { ch -> ch in '\u0900'..'\u097F' }

fun TextStyle.forBilingualText(text: String): TextStyle {
    if (!containsDevanagari(text)) return this
    val bumpedSize = (fontSize.value * 1.05f).sp
    return copy(
        fontSize = bumpedSize,
        lineHeight = (bumpedSize.value * 1.5f).sp
    )
}
