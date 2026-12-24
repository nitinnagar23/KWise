package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwBorderStrong
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwClearPillBg
import com.example.ui.theme.KwClearPillBorder
import com.example.ui.theme.KwFilterActiveBg
import com.example.ui.theme.KwFilterActiveBorder
import com.example.ui.theme.KwOnOverdue
import com.example.ui.theme.KwOnPrimary
import com.example.ui.theme.KwOverdue
import com.example.ui.theme.KwOverduePillBg
import com.example.ui.theme.KwOverduePillBorder
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwSelected
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextMuted
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwTokens
import com.example.ui.theme.KwUdhari
import com.example.ui.theme.KwUdhariPillBg
import com.example.ui.theme.KwUdhariPillBorder
import com.example.ui.theme.TabularNumsFeature
import com.example.ui.theme.forBilingualText
import com.example.util.tr

/**
 * Pure helper functions for KhataWise Component Design Guidelines v2.1
 * (unit-tested in ExampleUnitTest).
 */
enum class KwMoneyState {
    CLEAR,
    HAS_UDHARI,
    OVERDUE
}

/**
 * Guidelines v2.1 §6 — Amount Color Rule:
 * - Clear (₹0): Muted text
 * - Has Udhari: Primary text
 * - Overdue: Ruby (#B0163A light, #EC6478 dark)
 * Only overdue amounts are colored so ruby stands out in a long list.
 */
fun kwAmountColorForState(state: KwMoneyState): Color = when (state) {
    KwMoneyState.CLEAR -> KwTextMuted
    KwMoneyState.HAS_UDHARI -> KwText
    KwMoneyState.OVERDUE -> KwOverdue
}

private val RELATION_PREFIX_REGEX = Regex("""^(s/o|w/o|d/o|c/o)\s+(.+)$""", RegexOption.IGNORE_CASE)

/**
 * Normalizes Latin-script names into clean title case while preserving Devanagari/other scripts
 * and multi-word spacing (e.g. "customer" -> "Customer", "sample name" -> "Sample Name").
 */
fun normalizeDisplayName(raw: String): String {
    val trimmed = raw.trim().replace(Regex("\\s+"), " ")
    if (trimmed.isEmpty()) return ""
    return trimmed.split(" ").joinToString(" ") { word ->
        if (word.isEmpty()) return@joinToString word
        val hasUppercaseInterior = word.drop(1).any { it.isUpperCase() }
        if (hasUppercaseInterior) {
            // Preserve intentional mixed/uppercase tokens like "McDonald" or "SBI"
            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.ENGLISH) else it.toString() }
        } else {
            word.lowercase(java.util.Locale.ENGLISH).replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(java.util.Locale.ENGLISH) else it.toString()
            }
        }
    }
}

val RELATION_PREFIX_OPTIONS: List<String> = listOf("S/o", "W/o", "D/o", "C/o")

/**
 * Splits a stored father/guardian string into a canonical prefix ("S/o", "W/o", "D/o", "C/o")
 * and bare person name for editing in forms.
 */
fun splitRelationPrefix(rawFatherOrGuardian: String): Pair<String, String> {
    val cleaned = rawFatherOrGuardian.trim().replace(Regex("\\s+"), " ")
    if (cleaned.isEmpty()) return "S/o" to ""
    val match = RELATION_PREFIX_REGEX.matchEntire(cleaned)
    return if (match != null) {
        val canonicalPrefix = when (match.groupValues[1].lowercase(java.util.Locale.ENGLISH)) {
            "w/o" -> "W/o"
            "d/o" -> "D/o"
            "c/o" -> "C/o"
            else -> "S/o"
        }
        canonicalPrefix to match.groupValues[2].trim()
    } else {
        "S/o" to cleaned
    }
}

/**
 * Encodes a prefix + guardian name for backwards-compatible storage in Customer.fatherName.
 * Default "S/o" stores the normalized bare name; "W/o", "D/o", "C/o" persist the prefix.
 */
fun encodeRelationName(prefix: String, rawGuardianName: String): String {
    val normalizedName = normalizeDisplayName(rawGuardianName)
    if (normalizedName.isEmpty()) return ""
    val canonicalPrefix = when (prefix.trim().lowercase(java.util.Locale.ENGLISH)) {
        "w/o" -> "W/o"
        "d/o" -> "D/o"
        "c/o" -> "C/o"
        else -> "S/o"
    }
    return if (canonicalPrefix == "S/o") normalizedName else "$canonicalPrefix $normalizedName"
}

/**
 * Formats a relation/guardian name with canonical prefix ("S/o", "W/o", "D/o", "C/o")
 * and title-cased name (e.g. "guardian" -> "S/o Guardian", "w/o sample" -> "W/o Sample").
 */
fun formatRelationName(rawFatherOrGuardian: String): String {
    val cleaned = rawFatherOrGuardian.trim().replace(Regex("\\s+"), " ")
    if (cleaned.isEmpty()) return ""
    val (canonicalPrefix, rawPersonName) = splitRelationPrefix(cleaned)
    val personName = normalizeDisplayName(rawPersonName)
    return if (personName.isEmpty()) "" else "$canonicalPrefix $personName"
}

/**
 * Deterministic muted warm pastel tint pair (background, foreground) for customer avatars
 * so adjacent customers with identical initials (e.g. Sample A & Sample B -> SA) stay visually distinct.
 */
fun customerAvatarColors(name: String, isDarkTheme: Boolean): Pair<Color, Color> {
    val lightPalette = listOf(
        Color(0xFFF3EBDC) to Color(0xFF7A561E), // Warm wheat gold
        Color(0xFFE3F0E8) to Color(0xFF1F6A4A), // Soft sage
        Color(0xFFF5E6E1) to Color(0xFF914830), // Muted terracotta blush
        Color(0xFFE4ECF4) to Color(0xFF2B567C), // Soft slate blue
        Color(0xFFEEE8F4) to Color(0xFF5D437B)  // Muted plum lavender
    )
    val darkPalette = listOf(
        Color(0xFF2D271C) to Color(0xFFE5C486), // Warm wheat dark
        Color(0xFF1E2D26) to Color(0xFF7FD1A6), // Soft sage dark
        Color(0xFF31221E) to Color(0xFFE8A48A), // Terracotta dark
        Color(0xFF1E2934) to Color(0xFF93BCE0), // Slate blue dark
        Color(0xFF292233) to Color(0xFFC5A8E6)  // Plum lavender dark
    )
    val palette = if (isDarkTheme) darkPalette else lightPalette
    val key = name.trim().lowercase(java.util.Locale.ENGLISH)
    val index = ((key.hashCode() and 0x7FFFFFFF) % palette.size)
    return palette[index]
}

/**
 * Guidelines v2.1 §10 — Customer row Line 2:
 * Put relation ("S/o" / "W/o" / "D/o" / "C/o") name first, then village (e.g. "S/o Guardian Name · Village")
 * so the guardian's name is never truncated ahead of the village.
 */
fun formatCustomerSubLine(fatherName: String, village: String, phone: String = ""): String {
    val parts = mutableListOf<String>()
    val formattedRelation = formatRelationName(fatherName)
    val cleanVillage = normalizeDisplayName(village)
    val cleanPhone = phone.trim()
    if (formattedRelation.isNotEmpty()) {
        parts.add(formattedRelation)
    }
    if (cleanVillage.isNotEmpty()) {
        parts.add(cleanVillage)
    }
    if (cleanPhone.isNotEmpty() && parts.size < 2) {
        parts.add(cleanPhone)
    }
    return parts.joinToString(" · ")
}

/**
 * Reads system reduced-motion preference (ANIMATOR_DURATION_SCALE == 0f) per Guidelines v2.1 §15 & §16.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Throwable) {
            false
        }
    }
}

private fun darkenBy8Percent(color: Color): Color =
    Color.Black.copy(alpha = 0.08f).compositeOver(color)

/**
 * Guidelines v2.1 §4 — Primary Button:
 * Solid green, KwOnPrimary text, 48dp height, 14dp radius.
 * Pressed: darken ~8% & scale 0.98. Disabled: 40% opacity. Loading: spinner replaces label & ignores taps.
 */
@Composable
fun KwPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    strongHaptic: Boolean = false,
    containerColor: Color = KwPrimary,
    contentColor: Color = KwOnPrimary
) {
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val clickableEnabled = enabled && !isLoading

    val scale by animateFloatAsState(
        targetValue = if (isPressed && clickableEnabled && !reducedMotion) KwTokens.PRESS_SCALE else 1f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 130),
        label = "kwPrimaryScale"
    )
    val bgColor = if (isPressed && clickableEnabled) darkenBy8Percent(containerColor) else containerColor
    val effectiveAlpha = if (!enabled && !isLoading) KwTokens.DISABLED_ALPHA else 1f

    val labelStyle = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 22.5.sp,
        fontFeatureSettings = TabularNumsFeature
    ).forBilingualText(text)

    Surface(
        modifier = modifier
            .scale(scale)
            .alpha(effectiveAlpha)
            .defaultMinSize(minHeight = KwTokens.BUTTON_HEIGHT_DP.dp)
            .clip(RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp))
            .clickable(
                enabled = clickableEnabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button
            ) {
                if (strongHaptic) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                onClick()
            },
        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
        color = bgColor,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = contentColor,
                    strokeWidth = 2.2.dp
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Text(
                        text = text,
                        style = labelStyle,
                        color = contentColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Guidelines v2.1 §4 — Secondary Button:
 * Raised surface, 1px Border, optional leading icon, 48dp height, 14dp radius.
 */
@Composable
fun KwSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true
) {
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reducedMotion) KwTokens.PRESS_SCALE else 1f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 130),
        label = "kwSecondaryScale"
    )
    val bgColor = if (isPressed && enabled) darkenBy8Percent(KwRaised) else KwRaised
    val labelStyle = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 22.5.sp,
        fontFeatureSettings = TabularNumsFeature
    ).forBilingualText(text)

    Surface(
        modifier = modifier
            .scale(scale)
            .alpha(if (enabled) 1f else KwTokens.DISABLED_ALPHA)
            .defaultMinSize(minHeight = KwTokens.BUTTON_HEIGHT_DP.dp)
            .clip(RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
        color = bgColor,
        border = BorderStroke(1.dp, KwBorder),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = KwText,
                    modifier = Modifier.size(19.dp)
                )
            }
            Text(
                text = text,
                style = labelStyle,
                color = KwText,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Guidelines v2.1 §4 — Quiet Button:
 * Neutral tonal fill, leading icon (e.g. Share), 48dp height, 14dp radius.
 */
@Composable
fun KwQuietButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true
) {
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reducedMotion) KwTokens.PRESS_SCALE else 1f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 130),
        label = "kwQuietScale"
    )
    val bgColor = if (isPressed && enabled) darkenBy8Percent(KwRaised) else KwRaised
    val labelStyle = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 22.5.sp,
        fontFeatureSettings = TabularNumsFeature
    ).forBilingualText(text)

    Surface(
        modifier = modifier
            .scale(scale)
            .alpha(if (enabled) 1f else KwTokens.DISABLED_ALPHA)
            .defaultMinSize(minHeight = KwTokens.BUTTON_HEIGHT_DP.dp)
            .clip(RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
        color = bgColor,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = KwText,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                style = labelStyle,
                color = KwText,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Guidelines v2.1 §5 — Semantic Status Pill:
 * Always pairs color + 14dp icon + 12.5sp semibold label (5dp gap), 12% dark / 10% light bg, 1dp 25% border.
 */
@Composable
fun KwStatusPill(
    state: KwMoneyState,
    label: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
    selected: Boolean = false
) {
    val (fg, bg, border, icon) = when (state) {
        KwMoneyState.CLEAR -> StatusPillQuad(KwClear, KwClearPillBg, KwClearPillBorder, Icons.Default.CheckCircle)
        KwMoneyState.HAS_UDHARI -> StatusPillQuad(KwUdhari, KwUdhariPillBg, KwUdhariPillBorder, Icons.Default.Schedule)
        KwMoneyState.OVERDUE -> StatusPillQuad(KwOverdue, KwOverduePillBg, KwOverduePillBorder, Icons.Default.Warning)
    }
    val textStyle = TextStyle(
        fontSize = if (compact) 11.5.sp else 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = if (compact) 16.sp else 19.sp,
        fontFeatureSettings = TabularNumsFeature
    ).forBilingualText(label)

    val effectiveBorder = if (selected) BorderStroke(1.5.dp, fg) else BorderStroke(1.dp, border)
    val clickableMod = if (onClick != null) {
        modifier
            .clip(RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick)
    } else {
        modifier
    }

    Surface(
        modifier = clickableMod,
        shape = RoundedCornerShape(50),
        color = bg,
        border = effectiveBorder,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 9.dp,
                vertical = if (compact) 3.dp else 4.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(if (compact) 12.5.dp else 14.dp)
            )
            Text(
                text = label,
                style = textStyle,
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class StatusPillQuad(
    val fg: Color,
    val bg: Color,
    val border: Color,
    val icon: ImageVector
)

/**
 * Guidelines v2.1 §8 — Segmented Control:
 * Track = Raised, Active segment = Selected (#28332E dark / #FFFFFF light) + 1dp Border strong + KwText semibold.
 * NEVER uses solid green for the active segment.
 */
@Composable
fun KwSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    optionTestTags: List<String?> = emptyList()
) {
    val reducedMotion = rememberReducedMotion()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp))
            .background(KwRaised)
            .border(1.dp, KwBorder, RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { idx, label ->
            val isSelected = idx == selectedIndex
            val segBg by animateColorAsState(
                targetValue = if (isSelected) KwSelected else Color.Transparent,
                animationSpec = tween(if (reducedMotion) 0 else 150),
                label = "segBg_$idx"
            )
            val segFg by animateColorAsState(
                targetValue = if (isSelected) KwText else KwTextSecondary,
                animationSpec = tween(if (reducedMotion) 0 else 150),
                label = "segFg_$idx"
            )
            val tag = optionTestTags.getOrNull(idx)
            val style = TextStyle(
                fontSize = 14.5.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                lineHeight = 22.sp
            ).forBilingualText(label)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(segBg)
                    .then(
                        if (isSelected) {
                            Modifier.border(1.dp, KwBorderStrong, RoundedCornerShape(10.dp))
                        } else {
                            Modifier
                        }
                    )
                    .clickable(role = Role.Tab) { onSelect(idx) }
                    .then(if (tag != null) Modifier.testTag(tag) else Modifier)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = style,
                    color = segFg,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Guidelines v2.1 §8 — Filter Chip:
 * 40px visual height inside a 44px minimum tap area.
 * Inactive: Raised + 1dp Border + Secondary text.
 * Active: 16% green tint + Primary green text + 1dp 30% green border.
 */
@Composable
fun KwFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val bg by animateColorAsState(
        targetValue = if (selected) KwFilterActiveBg else KwRaised,
        animationSpec = tween(if (reducedMotion) 0 else 150),
        label = "chipBg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) KwFilterActiveBorder else KwBorder,
        animationSpec = tween(if (reducedMotion) 0 else 150),
        label = "chipBorder"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) KwPrimary else KwTextSecondary,
        animationSpec = tween(if (reducedMotion) 0 else 150),
        label = "chipFg"
    )
    val textStyle = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 19.5.sp
    ).forBilingualText(label)

    // 44dp minimum tap wrapper enclosing a 40dp visual pill
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = KwTokens.MIN_TAP_AREA_DP.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Checkbox,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = bg,
            border = BorderStroke(1.dp, border),
            shadowElevation = 0.dp,
            modifier = Modifier.height(KwTokens.CHIP_VISUAL_HEIGHT_DP.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 14.dp)
            ) {
                Text(
                    text = label,
                    style = textStyle,
                    color = fg,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Guidelines v2.1 §9 — Switch:
 * 52 × 30dp track, 24dp thumb, 1dp border.
 * On: KwPrimary track, KwOnPrimary thumb.
 * Off: KwRaised track, KwBorderStrong outline, KwTextMuted thumb.
 * Disabled: 45% opacity, not tappable.
 */
@Composable
fun KwSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescriptionText: String? = null
) {
    val reducedMotion = rememberReducedMotion()
    val trackColor by animateColorAsState(
        targetValue = if (checked) KwPrimary else KwRaised,
        animationSpec = tween(if (reducedMotion) 0 else 150),
        label = "kwSwitchTrack"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) KwPrimary else KwBorderStrong,
        animationSpec = tween(if (reducedMotion) 0 else 150),
        label = "kwSwitchBorder"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) KwOnPrimary else KwTextMuted,
        animationSpec = tween(if (reducedMotion) 0 else 150),
        label = "kwSwitchThumb"
    )
    val thumbOffsetX by animateDpAsState(
        targetValue = if (checked) 24.dp else 3.dp,
        animationSpec = tween(if (reducedMotion) 0 else 150),
        label = "kwSwitchThumbX"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = KwTokens.SWITCH_WIDTH_DP.dp, minHeight = KwTokens.MIN_TAP_AREA_DP.dp)
            .alpha(if (enabled) 1f else KwTokens.SWITCH_DISABLED_ALPHA)
            .then(
                if (contentDescriptionText != null) {
                    Modifier.semantics { contentDescription = contentDescriptionText }
                } else Modifier
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch
            ) { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(KwTokens.SWITCH_WIDTH_DP.dp)
                .height(KwTokens.SWITCH_HEIGHT_DP.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(trackColor)
                .border(1.dp, borderColor, RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffsetX)
                    .size(KwTokens.SWITCH_THUMB_DP.dp)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}

/**
 * Guidelines v2.1 §9 — Full-row tappable switch row.
 */
@Composable
fun KwSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                role = Role.Switch
            ) { onCheckedChange(!checked) }
            .padding(contentPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = TextStyle(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 23.sp
                ).forBilingualText(title),
                color = if (enabled) KwText else KwTextSecondary
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 19.5.sp
                    ).forBilingualText(subtitle),
                    color = KwTextSecondary
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        KwSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            contentDescriptionText = title
        )
    }
}

/**
 * Guidelines v2.1 §4 & §13 — Delete Confirmation Bottom Sheet:
 * 24dp top radius, drag handle, Card surface with Border strong top line.
 * Shows target name, optional amount & date. Solid Ruby Delete button + neutral Cancel.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KwDeleteConfirmSheet(
    title: String,
    targetName: String,
    detailLine: String? = null,
    confirmLabel: String = tr("Delete", "हटाएं"),
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = KwTokens.RADIUS_SHEET_DP.dp,
            topEnd = KwTokens.RADIUS_SHEET_DP.dp
        ),
        containerColor = KwCard,
        tonalElevation = 0.dp,
        dragHandle = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(KwBorderStrong)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(KwBorderStrong)
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(KwOverduePillBg)
                        .border(1.dp, KwOverduePillBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = null,
                        tint = KwOverdue,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = title,
                    style = TextStyle(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 26.sp
                    ).forBilingualText(title),
                    color = KwText
                )
            }

            Surface(
                shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                color = KwRaised,
                border = BorderStroke(1.dp, KwBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = targetName,
                        style = TextStyle(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 24.sp
                        ).forBilingualText(targetName),
                        color = KwText
                    )
                    if (!detailLine.isNullOrBlank()) {
                        Text(
                            text = detailLine,
                            style = TextStyle(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                lineHeight = 20.sp,
                                fontFeatureSettings = TabularNumsFeature
                            ).forBilingualText(detailLine),
                            color = KwTextSecondary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KwSecondaryButton(
                    text = tr("Cancel", "रद्द करें"),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                KwPrimaryButton(
                    text = confirmLabel,
                    leadingIcon = Icons.Outlined.Delete,
                    onClick = onConfirmDelete,
                    containerColor = KwOverdue,
                    contentColor = KwOnOverdue,
                    strongHaptic = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("confirm_delete_sheet_btn")
                )
            }
        }
    }
}
