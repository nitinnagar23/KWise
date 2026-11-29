package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

// KhataWise Color Palette Guidelines v2 (Obsidian Pine Dark & Warm Alabaster Light)
// Reading KwThemeState.isDark makes every theme-aware token react cleanly on theme switch.
object KwThemeState {
    var isDark by mutableStateOf(false)
}

private fun pick(light: Long, dark: Long): Color = Color(if (KwThemeState.isDark) dark else light)

// =========================================================================
// KhataWise v2 Core Tokens (Guidelines §2, §3, §4, §5, §6, §9, §11)
// =========================================================================

// Surfaces & Hairlines
val KwBg: Color get() = pick(0xFFF7F4EE, 0xFF0C100E)           // Warm Alabaster / Obsidian Pine canvas
val KwCard: Color get() = pick(0xFFFFFFFF, 0xFF141A17)         // Cards, list rows, bottom nav
val KwRaised: Color get() = pick(0xFFF0EDE6, 0xFF1C2420)       // Inputs, segmented controls, steppers
val KwSelected: Color get() = pick(0xFFFFFFFF, 0xFF28332E)     // Active segment surface (Guidelines v2.1 §2 & §8)
val KwBorder: Color get() = pick(0xFFE3DDD1, 0xFF26312C)       // 1px hairlines & card framing
val KwBorderStrong: Color get() = pick(0xFFD6CFC1, 0xFF33413A) // Active segment, off switch, light minus, sheet top line

// Typography Ink
val KwText: Color get() = pick(0xFF141F1A, 0xFFF4F1EA)         // Headings, amounts, hero total (never pure white/black)
val KwTextSecondary: Color get() = pick(0xFF4D5B54, 0xFFA7B2AC)// Village, father's name, subtitles, text on Raised
val KwTextMuted: Color get() = pick(0xFF66716B, 0xFF7E8B84)    // Hints & metadata on Canvas/Card (not on Raised)

// Primary Action (Jade / Forest)
val KwPrimary: Color get() = pick(0xFF0A5C44, 0xFF24B486)      // Solid buttons, active nav & tabs
val KwOnPrimary: Color get() = pick(0xFFFFFFFF, 0xFF04281D)    // Text & icons on Primary (8.0:1 light / 6.0:1 dark)
val KwFocusRing: Color
    get() = if (KwThemeState.isDark) Color(0xFF24B486).copy(alpha = 0.16f) else Color(0xFF0A5C44).copy(alpha = 0.14f)
val KwFilterActiveBg: Color get() = KwPrimary.copy(alpha = 0.16f)
val KwFilterActiveBorder: Color get() = KwPrimary.copy(alpha = 0.30f)

// Wheat Gold Accent (§6: Today's Rates, 2px hero hairline, avatar initials, pro badges ONLY)
val KwGoldText: Color get() = pick(0xFF8A5F10, 0xFFD9B675)     // Gold text (5.1:1 light / 9.2:1 dark)
val KwGoldLine: Color get() = pick(0xFF9A6B16, 0xFFD9B675)     // Gold hairlines & icons
val KwGoldPillBg: Color
    get() = if (KwThemeState.isDark) Color(0xFFD9B675).copy(alpha = 0.12f) else Color(0xFF9A6B16).copy(alpha = 0.10f)
val KwGoldPillBorder: Color get() = KwGoldLine.copy(alpha = 0.25f)

// Semantic Money States (§4 & §5)
// 1. Clear / Paid — Jade Green
val KwClear: Color get() = pick(0xFF126F51, 0xFF52C99A)
val KwClearPillBg: Color
    get() = if (KwThemeState.isDark) Color(0xFF52C99A).copy(alpha = 0.12f) else Color(0xFF126F51).copy(alpha = 0.10f)
val KwClearPillBorder: Color get() = KwClear.copy(alpha = 0.25f)

// 2. Has Udhari (Pending) — Terracotta
val KwUdhari: Color get() = pick(0xFFB85014, 0xFFE68A47)
val KwUdhariPillBg: Color
    get() = if (KwThemeState.isDark) Color(0xFFE68A47).copy(alpha = 0.12f) else Color(0xFFB85014).copy(alpha = 0.10f)
val KwUdhariPillBorder: Color get() = KwUdhari.copy(alpha = 0.25f)

// 3. Overdue — Ruby (strictly overdue money & delete confirm ONLY per Guidelines v2.1 §1 #3)
val KwOverdue: Color get() = pick(0xFFB0163A, 0xFFEC6478)
val KwOnOverdue: Color get() = pick(0xFFFFFFFF, 0xFF28060D)
val KwOverduePillBg: Color
    get() = if (KwThemeState.isDark) Color(0xFFEC6478).copy(alpha = 0.12f) else Color(0xFFB0163A).copy(alpha = 0.10f)
val KwOverduePillBorder: Color get() = KwOverdue.copy(alpha = 0.25f)

// Component Guidelines v2.1 §2 & §19 Layout Foundations
object KwTokens {
    const val SCREEN_PADDING_DP = 20
    const val RADIUS_CONTROL_DP = 14
    const val RADIUS_CARD_DP = 18
    const val RADIUS_SHEET_DP = 24
    const val BUTTON_HEIGHT_DP = 48
    const val INPUT_HEIGHT_DP = 52
    const val CHIP_VISUAL_HEIGHT_DP = 40
    const val MIN_TAP_AREA_DP = 44
    const val STEPPER_BTN_DP = 44
    const val SWITCH_WIDTH_DP = 52
    const val SWITCH_HEIGHT_DP = 30
    const val SWITCH_THUMB_DP = 24
    const val LIST_ROW_MIN_HEIGHT_DP = 72
    const val DISABLED_ALPHA = 0.40f
    const val SWITCH_DISABLED_ALPHA = 0.45f
    const val PRESS_SCALE = 0.98f
}

// =========================================================================
// Legacy-Compatible Semantic Aliases (automatically mapped to v2 tokens)
// =========================================================================

// Green: clear, paid, OK, primary action
val CGreen: Color get() = KwClear
val CGreenPrimary: Color get() = KwPrimary
val CGreenContainer: Color get() = KwClearPillBg
val OnCGreenContainer: Color get() = KwClear

// Terracotta / Amber: pending udhari, low stock, pending warning
val CAmber: Color get() = KwUdhari
val CAmberContainer: Color get() = KwUdhariPillBg
val OnCAmberContainer: Color get() = KwUdhari
val CAmberBg: Color get() = KwUdhariPillBg
val CAmberBorder: Color get() = KwUdhariPillBorder

// Ruby / Red: overdue, danger, money out
val CRedUdhari: Color get() = KwOverdue
val CRedUdhariBg: Color get() = KwOverduePillBg
val CRedUdhariBorder: Color get() = KwOverduePillBorder

// Proper MaterialTheme.colorScheme role mappings
val FlatDarkBg: Color
    @Composable
    get() = MaterialTheme.colorScheme.background

val FlatDarkSurface: Color
    @Composable
    get() = MaterialTheme.colorScheme.surface

val FlatDarkCard: Color
    @Composable
    get() = MaterialTheme.colorScheme.surfaceVariant

val FlatDarkBorder: Color
    @Composable
    get() = MaterialTheme.colorScheme.outline

val FlatDarkNav: Color
    @Composable
    get() = MaterialTheme.colorScheme.surfaceContainerLow

val FlatDarkInput: Color
    @Composable
    get() = MaterialTheme.colorScheme.surfaceContainerLowest

val FlatDarkInputBorder: Color
    @Composable
    get() = MaterialTheme.colorScheme.outlineVariant

val FlatTextPrimary: Color
    @Composable
    get() = MaterialTheme.colorScheme.onBackground

val FlatTextSecondary: Color
    @Composable
    get() = MaterialTheme.colorScheme.onSurfaceVariant

val FlatTextMuted: Color
    @Composable
    get() = MaterialTheme.colorScheme.inverseOnSurface

val NavyButtonBg: Color
    @Composable
    get() = MaterialTheme.colorScheme.tertiaryContainer

val NavyButtonText: Color
    @Composable
    get() = MaterialTheme.colorScheme.onTertiaryContainer

// Compatibility tokens
val ForestGreenPrimary: Color get() = KwPrimary
val ForestGreenLight = Color(0xFF24B486)
val ForestGreenDark = Color(0xFF04281D)
val ForestGreenContainer: Color get() = KwClearPillBg
val OnForestGreenContainer: Color get() = KwClear

// Secondary warm wheat/terracotta
val AmberWheatSecondary: Color get() = KwUdhari
val AmberWheatContainer: Color get() = KwUdhariPillBg
val OnAmberWheatContainer: Color get() = KwUdhari

// Tertiary ruby/overdue
val TerracottaTertiary: Color get() = KwOverdue
val TerracottaContainer: Color get() = KwOverduePillBg

// Neutrals
val CreamBackground: Color get() = KwBg
val SurfaceWhite: Color get() = KwCard
val SurfaceVariantWarm: Color get() = KwRaised
val OutlineWarm: Color get() = KwBorder

// Obsidian Pine Dark Palette constants
val ForestGreenPrimaryDark: Color get() = KwPrimary
val DarkBackground = Color(0xFF0C100E)
val DarkSurface = Color(0xFF141A17)
val DarkSurfaceVariant = Color(0xFF1C2420)
val DarkOutline = Color(0xFF26312C)

// Functional Status Colors
val StatusGreen: Color get() = KwClear
val StatusGreenBg: Color get() = KwClearPillBg
val StatusAmber: Color get() = KwUdhari
val StatusAmberBg: Color get() = KwUdhariPillBg
val StatusRed: Color get() = KwOverdue
val StatusRedBg: Color get() = KwOverduePillBg
val StatusBlue: Color get() = pick(0xFF0A5C44, 0xFF52C99A)
val StatusBlueBg: Color
    @Composable
    get() = KwRaised
