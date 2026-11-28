package com.example.ui.theme

import android.content.Context
import android.view.ContextThemeWrapper
import androidx.compose.ui.graphics.Color
import com.example.R
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Theme-aware color mapper for KhataWise Color Palette Guidelines v2
 * (Warm Alabaster light theme & Obsidian Pine dark theme).
 *
 * Legacy cool-slate / old-brand literals are mapped directly to their exact v2
 * Warm Alabaster (light) and Obsidian Pine (dark) equivalents so the entire app
 * stays warm, consistent, and contrast-verified across all screens.
 */
fun kw(argb: Long): Color {
    if (!KwThemeState.isDark) {
        return Color(lightRemap[argb] ?: argb)
    }
    return Color(darkCache.getOrPut(argb) { darkRemap[argb] ?: toDark(argb) })
}

// Map legacy cool-slate / pre-v2 hexes in Light Mode to exact Warm Alabaster v2 tokens
private val lightRemap: Map<Long, Long> = mapOf(
    // Canvas (Warm Alabaster #F7F4EE)
    0xFFF6F8FBL to 0xFFF7F4EEL,
    0xFFF6F7F9L to 0xFFF7F4EEL,
    0xFFF8FAFCL to 0xFFF7F4EEL,
    0xFFF7F8FAL to 0xFFF7F4EEL,
    0xFFF6F5F0L to 0xFFF7F4EEL,
    0xFFFBFBF9L to 0xFFF7F4EEL,
    // Raised controls (#F0EDE6)
    0xFFF1F5F9L to 0xFFF0EDE6L,
    0xFFF1F1F7L to 0xFFF0EDE6L,
    0xFFEEF2F6L to 0xFFF0EDE6L,
    0xFFEFF3F8L to 0xFFF0EDE6L,
    0xFFEEF2F8L to 0xFFF0EDE6L,
    0xFFF3F5F9L to 0xFFF0EDE6L,
    0xFFF3F3F8L to 0xFFF0EDE6L,
    0xFFF3F3F9L to 0xFFF0EDE6L,
    0xFFF1F1F8L to 0xFFF0EDE6L,
    0xFFF1EFF7L to 0xFFF0EDE6L,
    0xFFECECF2L to 0xFFF0EDE6L,
    0xFFEEF0F6L to 0xFFF0EDE6L,
    0xFFEFECE6L to 0xFFF0EDE6L,
    0xFFEAE8E1L to 0xFFF0EDE6L,
    0xFFEAECEFL to 0xFFF0EDE6L,
    0xFFE8EEF7L to 0xFFF0EDE6L,
    0xFFE6EEF6L to 0xFFF0EDE6L,
    // Borders & hairlines (#E3DDD1)
    0xFFE3E8F0L to 0xFFE3DDD1L,
    0xFFE2E8F0L to 0xFFE3DDD1L,
    0xFFCBD5E1L to 0xFFE3DDD1L,
    0xFFD1D5DBL to 0xFFE3DDD1L,
    0xFFE5E4DCL to 0xFFE3DDD1L,
    0xFFE6E8ECL to 0xFFE3DDD1L,
    0xFFE2E2F0L to 0xFFE3DDD1L,
    // Primary ink (#141F1A)
    0xFF0F1F3DL to 0xFF141F1AL,
    0xFF0F172AL to 0xFF141F1AL,
    0xFF111827L to 0xFF141F1AL,
    0xFF0F1D2EL to 0xFF141F1AL,
    0xFF1E293BL to 0xFF141F1AL,
    // Secondary ink (#4D5B54)
    0xFF4B5B73L to 0xFF4D5B54L,
    0xFF525866L to 0xFF4D5B54L,
    0xFF64748BL to 0xFF4D5B54L,
    0xFF5A6578L to 0xFF4D5B54L,
    // Muted ink (#66716B)
    0xFF7B889CL to 0xFF66716BL,
    0xFF94A3B8L to 0xFF66716BL,
    0xFF6B7280L to 0xFF66716BL,
    // Primary Forest Green (#0A5C44)
    0xFF0E6F43L to 0xFF0A5C44L,
    0xFF0B7A55L to 0xFF0A5C44L,
    0xFF0B6B49L to 0xFF126F51L,
    0xFF0E623DL to 0xFF0A5C44L,
    0xFF15803DL to 0xFF0A5C44L,
    0xFF16A34AL to 0xFF0A5C44L,
    // Clear pill background (#E8F5EF)
    0xFFDDF3E8L to 0xFFE8F5EFL,
    0xFFE1F5EBL to 0xFFE8F5EFL,
    0xFFDCFCE7L to 0xFFE8F5EFL,
    0xFFDDF5EAL to 0xFFE8F5EFL,
    0xFFDDF5E7L to 0xFFE8F5EFL,
    0xFFF0FAF5L to 0xFFE8F5EFL,
    0xFFF2FAF6L to 0xFFE8F5EFL,
    // Udhari pending — Terracotta (#B85014 & #FDF2EA)
    0xFFB45309L to 0xFFB85014L,
    0xFFD97706L to 0xFFB85014L,
    0xFF8A4B08L to 0xFFB85014L,
    0xFF92400EL to 0xFFB85014L,
    0xFFFCEBD2L to 0xFFFDF2EAL,
    0xFFFEF3C7L to 0xFFFDF2EAL,
    0xFFFDEFD9L to 0xFFFDF2EAL,
    0xFFFEF6E7L to 0xFFFDF2EAL,
    0xFFFFF4E5L to 0xFFFDF2EAL,
    0xFFFDECCEL to 0xFFFDF2EAL,
    // Overdue — Ruby (#B0163A & #FDF0F3)
    0xFFB91C1CL to 0xFFB0163AL,
    0xFFDC2626L to 0xFFB0163AL,
    0xFF991B1BL to 0xFFB0163AL,
    0xFFFDE8E8L to 0xFFFDF0F3L,
    0xFFFCE4E4L to 0xFFFDF0F3L,
    0xFFFEE2E2L to 0xFFFDF0F3L,
    0xFFFDE4E4L to 0xFFFDF0F3L,
    0xFFFCE8E8L to 0xFFFDF0F3L
)

// Explicit Obsidian Pine dark remaps for core legacy palette literals
private val darkRemap: Map<Long, Long> = mapOf(
    0xFFFFFFFFL to 0xFF141A17L, // Card
    0xFFF6F8FBL to 0xFF0C100EL, // Canvas
    0xFFF6F7F9L to 0xFF0C100EL,
    0xFFF8FAFCL to 0xFF0C100EL,
    0xFFF7F4EEL to 0xFF0C100EL,
    0xFFF0EDE6L to 0xFF1C2420L, // Raised
    0xFFF1F5F9L to 0xFF1C2420L,
    0xFFE3DDD1L to 0xFF26312CL, // Border
    0xFFE3E8F0L to 0xFF26312CL,
    0xFFE2E8F0L to 0xFF26312CL,
    // Legacy green accents in untouched sub-screens: contrast-safe pine jade (works on #141A17 AND with white text)
    0xFF0E6F43L to 0xFF15805DL,
    0xFF0B7A55L to 0xFF15805DL,
    0xFF15803DL to 0xFF15805DL,
    0xFF16A34AL to 0xFF15805DL,
    0xFF0B6B49L to 0xFF52C99AL,
    // Semantic dark pill backgrounds (12% opacity over #141A17 card, preserving dominant hue)
    0xFFDDF3E8L to 0xFF162C24L,
    0xFFE1F5EBL to 0xFF162C24L,
    0xFFDCFCE7L to 0xFF162C24L,
    0xFFE8F5EFL to 0xFF162C24L,
    0xFFFDE8E8L to 0xFF2E1A1EL,
    0xFFFCE4E4L to 0xFF2E1A1EL,
    0xFFFEE2E2L to 0xFF2E1A1EL,
    0xFFFDF0F3L to 0xFF2E1A1EL,
    0xFFFCEBD2L to 0xFF2D231BL,
    0xFFFEF3C7L to 0xFF2D231BL,
    0xFFFDEFD9L to 0xFF2D231BL,
    0xFFFDF2EAL to 0xFF2D231BL,
    // Semantic status foregrounds
    0xFFB91C1CL to 0xFFEC6478L,
    0xFFDC2626L to 0xFFEC6478L,
    0xFFB0163AL to 0xFFEC6478L,
    0xFFB45309L to 0xFFE68A47L,
    0xFFD97706L to 0xFFE68A47L,
    0xFFB85014L to 0xFFE68A47L
)

private val darkCache = ConcurrentHashMap<Long, Long>()

private fun lin(c: Double): Double = if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
private fun lum(r: Int, g: Int, b: Int): Double =
    0.2126 * lin(r / 255.0) + 0.7152 * lin(g / 255.0) + 0.0722 * lin(b / 255.0)

private fun toDark(argb: Long): Long {
    val a = ((argb shr 24) and 0xFF).toInt()
    val r = ((argb shr 16) and 0xFF).toInt()
    val g = ((argb shr 8) and 0xFF).toInt()
    val b = (argb and 0xFF).toInt()
    if (a == 0 || (r == 0 && g == 0 && b == 0)) return argb

    val mx = max(r, max(g, b)); val mn = min(r, min(g, b))
    val chroma = (mx - mn) / 255.0
    val y = lum(r, g, b)
    val (h, s, l0) = rgbToHsl(r, g, b)

    // Light pastel semantic tints (green, red, amber, blue, purple) have low RGB chroma
    // because of high lightness, so detect them via HSL saturation / green dominance before
    // falling back to the Obsidian Pine neutral ramp.
    val isColored = chroma > 0.17 || (y >= 0.55 && chroma >= 0.03 && (s >= 0.43 || (g > r && g > b)))

    val (nr, ng, nb) = if (!isColored) {
        val v = when {
            y >= 0.97 -> 0x141A17  // Obsidian Pine Card
            y >= 0.80 -> 0x1C2420  // Obsidian Pine Raised
            y >= 0.55 -> 0x26312C  // Obsidian Pine Border
            y >= 0.12 -> 0x7E8B84  // Obsidian Pine Muted text
            y >= 0.06 -> 0xA7B2AC  // Obsidian Pine Secondary text
            else -> 0xF4F1EA       // Obsidian Pine Warm primary text
        }
        Triple((v shr 16) and 0xFF, (v shr 8) and 0xFF, v and 0xFF)
    } else {
        when {
            y >= 0.80 -> hslToRgb(h, min(max(s * 0.5, 0.35), 0.45), 0.16)
            y >= 0.55 -> hslToRgb(h, min(max(s * 0.5, 0.35), 0.45), 0.27)
            y >= 0.215 -> Triple(r, g, b)
            else -> {
                var l = l0
                var out = Triple(r, g, b)
                val sat = min(s, 0.75)
                while (l < 0.75) {
                    out = hslToRgb(h, sat, l)
                    if (lum(out.first, out.second, out.third) >= 0.26) break
                    l += 0.02
                }
                out
            }
        }
    }
    return (a.toLong() shl 24) or (nr.toLong() shl 16) or (ng.toLong() shl 8) or nb.toLong()
}

private fun rgbToHsl(r: Int, g: Int, b: Int): Triple<Double, Double, Double> {
    val rf = r / 255.0; val gf = g / 255.0; val bf = b / 255.0
    val mx = max(rf, max(gf, bf)); val mn = min(rf, min(gf, bf))
    val l = (mx + mn) / 2
    val d = mx - mn
    if (d == 0.0) return Triple(0.0, 0.0, l)
    val s = if (l > 0.5) d / (2 - mx - mn) else d / (mx + mn)
    val h = when (mx) {
        rf -> ((gf - bf) / d + (if (gf < bf) 6 else 0))
        gf -> ((bf - rf) / d + 2)
        else -> ((rf - gf) / d + 4)
    } / 6.0
    return Triple(h, s, l)
}

private fun hslToRgb(h: Double, s: Double, l: Double): Triple<Int, Int, Int> {
    if (s == 0.0) { val v = (l * 255).toInt(); return Triple(v, v, v) }
    val q = if (l < 0.5) l * (1 + s) else l + s - l * s
    val p = 2 * l - q
    fun hue(t0: Double): Double {
        var t = t0
        if (t < 0) t += 1.0
        if (t > 1) t -= 1.0
        return when {
            t < 1.0 / 6 -> p + (q - p) * 6 * t
            t < 1.0 / 2 -> q
            t < 2.0 / 3 -> p + (q - p) * (2.0 / 3 - t) * 6
            else -> p
        }
    }
    fun ch(v: Double) = (abs(v) * 255).toInt().coerceIn(0, 255)
    return Triple(ch(hue(h + 1.0 / 3)), ch(hue(h)), ch(hue(h - 1.0 / 3)))
}

/** White card/sheet background in Warm Alabaster light theme, Obsidian Pine Card (#141A17) in dark theme. */
val KwSurface: Color get() = if (KwThemeState.isDark) Color(0xFF141A17) else Color.White

/** Context whose theme makes android.app.DatePickerDialog / TimePickerDialog follow the in-app light/dark setting. */
fun pickerThemedContext(base: Context): Context =
    ContextThemeWrapper(
        base,
        if (KwThemeState.isDark) R.style.Theme_KhataWise_Picker_Dark else R.style.Theme_KhataWise_Picker_Light
    )
