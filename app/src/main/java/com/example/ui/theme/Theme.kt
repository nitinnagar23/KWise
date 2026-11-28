package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// KhataWise Color Palette Guidelines v2:
// Dark Theme: Obsidian Pine (§2) & Light Theme: Warm Alabaster (§3)
val HighContrastDarkColorScheme = darkColorScheme(
    primary = Color(0xFF24B486),                 // Primary (solid buttons, active nav & tabs)
    onPrimary = Color(0xFF04281D),               // On primary (6.0:1 contrast)
    primaryContainer = Color(0xFF162C24),        // Clear / primary subtle tint on card
    onPrimaryContainer = Color(0xFF52C99A),      // Clear / paid jade
    secondary = Color(0xFFD9B675),               // Wheat gold accent
    onSecondary = Color(0xFF141A17),
    secondaryContainer = Color(0xFF2B271D),      // Gold subtle tint
    onSecondaryContainer = Color(0xFFD9B675),    // Gold text
    tertiary = Color(0xFFE68A47),                // Terracotta pending udhari
    onTertiary = Color(0xFF1C1208),
    tertiaryContainer = Color(0xFF1C2420),       // Raised neutral action container
    onTertiaryContainer = Color(0xFFF4F1EA),     // Warm primary text on raised
    error = Color(0xFFEC6478),                   // Ruby overdue
    onError = Color(0xFF2A0910),
    errorContainer = Color(0xFF2E1A1E),          // Ruby 12% tint over card
    onErrorContainer = Color(0xFFEC6478),        // Ruby text
    background = Color(0xFF0C100E),              // Canvas (Obsidian Pine)
    onBackground = Color(0xFFF4F1EA),            // Primary text (warm off-white)
    surface = Color(0xFF141A17),                 // Card & bottom nav
    onSurface = Color(0xFFF4F1EA),
    surfaceVariant = Color(0xFF141A17),          // Cards, list rows, panels
    onSurfaceVariant = Color(0xFFA7B2AC),        // Secondary text (8.1:1 on card)
    surfaceContainerLowest = Color(0xFF1C2420),  // Raised: inputs, segmented controls, steppers
    surfaceContainerLow = Color(0xFF141A17),     // Bars, bottom navigation
    surfaceContainer = Color(0xFF1C2420),        // Raised menus
    surfaceContainerHigh = Color(0xFF1C2420),    // Raised fills, dialogs
    surfaceContainerHighest = Color(0xFF26312C), // Hairlines / highest subtle surface
    inverseSurface = Color(0xFF1C2420),          // Snackbars
    inverseOnSurface = Color(0xFF7E8B84),        // Muted text (5.0:1 on card)
    outline = Color(0xFF26312C),                 // 1px hairlines and card framing
    outlineVariant = Color(0xFF26312C)           // Field borders
)

val CleanLightColorScheme = lightColorScheme(
    primary = Color(0xFF0A5C44),                 // Primary (solid buttons, active nav & tabs)
    onPrimary = Color(0xFFFFFFFF),               // On primary (8.0:1 contrast)
    primaryContainer = Color(0xFFE8F5EF),        // Clear flat tint
    onPrimaryContainer = Color(0xFF126F51),      // Clear / paid jade
    secondary = Color(0xFF8A5F10),               // Gold text (5.1:1 contrast)
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFBF4E6),      // Gold subtle tint
    onSecondaryContainer = Color(0xFF8A5F10),    // Gold text
    tertiary = Color(0xFFB85014),                // Terracotta pending udhari
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF0EDE6),       // Raised neutral action container
    onTertiaryContainer = Color(0xFF141F1A),     // Primary text on raised
    error = Color(0xFFB0163A),                   // Ruby overdue (7.0:1 on white)
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFDF0F3),          // Overdue flat tint
    onErrorContainer = Color(0xFFB0163A),        // Ruby text
    background = Color(0xFFF7F4EE),              // Canvas (Warm Alabaster)
    onBackground = Color(0xFF141F1A),            // Primary text (15.4:1 on bg)
    surface = Color(0xFFFFFFFF),                 // Card & bottom nav
    onSurface = Color(0xFF141F1A),
    surfaceVariant = Color(0xFFFFFFFF),          // Cards, list rows, panels
    onSurfaceVariant = Color(0xFF4D5B54),        // Secondary text (6.5:1 on bg)
    surfaceContainerLowest = Color(0xFFF0EDE6),  // Raised: inputs, segmented controls, steppers
    surfaceContainerLow = Color(0xFFFFFFFF),     // Bars, bottom navigation
    surfaceContainer = Color(0xFFF0EDE6),        // Raised menus
    surfaceContainerHigh = Color(0xFFF0EDE6),    // Raised fills, dialogs
    surfaceContainerHighest = Color(0xFFE3DDD1), // Hairlines / subtle surface
    inverseSurface = Color(0xFF141F1A),
    inverseOnSurface = Color(0xFF66716B),        // Muted text (4.6:1 on bg)
    outline = Color(0xFFE3DDD1),                 // 1px hairlines and card framing
    outlineVariant = Color(0xFFE3DDD1)           // Field borders
)

@Composable
fun KhataWiseTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    // Drives the theme-aware semantic colours (KwPrimary, KwClear, KwUdhari, KwOverdue, KwGoldText, ...) in Color.kt.
    KwThemeState.isDark = darkTheme
    val colorScheme = if (darkTheme) HighContrastDarkColorScheme else CleanLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    KhataWiseTheme(darkTheme = darkTheme, content = content)
}
