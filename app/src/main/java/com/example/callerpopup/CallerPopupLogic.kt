package com.example.callerpopup

import com.example.model.Customer
import java.util.Locale

import kotlin.math.roundToInt

enum class CallerPopupPosition {
    TOP,
    MIDDLE,
    BOTTOM,
    CUSTOM
}

enum class CallerPopupSize(
    val avatarSizeDp: Int,
    val cardPaddingDp: Int
) {
    COMPACT(avatarSizeDp = 40, cardPaddingDp = 10),
    REGULAR(avatarSizeDp = 48, cardPaddingDp = 14),
    LARGE(avatarSizeDp = 56, cardPaddingDp = 18)
}

enum class CallerPopupFontSize(
    val nameSp: Float,
    val sublineSp: Float
) {
    SMALL(nameSp = 17f, sublineSp = 13.5f),
    MEDIUM(nameSp = 19f, sublineSp = 14.5f),
    LARGE(nameSp = 22f, sublineSp = 16.5f)
}

enum class CallDirection {
    INCOMING,
    OUTGOING
}

data class CallerPopupConfig(
    val enabled: Boolean = true,
    val showIncoming: Boolean = true,
    val showOutgoing: Boolean = true,
    val showOnLockScreen: Boolean = true,
    val position: CallerPopupPosition = CallerPopupPosition.TOP,
    val customPositionPercent: Int = DEFAULT_CUSTOM_POSITION_PERCENT,
    val size: CallerPopupSize = CallerPopupSize.REGULAR,
    val fontSize: CallerPopupFontSize = CallerPopupFontSize.MEDIUM,
    val showFatherName: Boolean = true,
    val showVillage: Boolean = true,
    val fatherPrefix: String = DEFAULT_FATHER_PREFIX,
    val incomingLabel: String = DEFAULT_INCOMING_LABEL,
    val outgoingLabel: String = DEFAULT_OUTGOING_LABEL,
    val hasCompletedInitialSetup: Boolean = false,
    val oemBgPopupOpened: Boolean = false,
    val oemAutostartOpened: Boolean = false
) {
    companion object {
        const val DEFAULT_FATHER_PREFIX = "S/o"
        const val DEFAULT_INCOMING_LABEL = "Incoming"
        const val DEFAULT_OUTGOING_LABEL = "Outgoing"
        const val MAX_FATHER_PREFIX_LENGTH = 6
        const val MAX_DIRECTION_LABEL_LENGTH = 12
        const val DEFAULT_CUSTOM_POSITION_PERCENT = 28
    }
}

data class CallerIndexEntry(
    val customerId: String,
    val name: String,
    val fatherName: String,
    val village: String,
    val lastBilledAt: Long = 0L,
    val updatedAt: Long = 0L
)

data class CallerPopupPayload(
    val name: String,
    val fatherName: String,
    val village: String,
    val direction: CallDirection
)

data class CallerSublineParts(
    val fatherSegment: String,
    val villageSegment: String
) {
    val hasAnyContent: Boolean
        get() = fatherSegment.isNotBlank() || villageSegment.isNotBlank()

    fun joined(): String = when {
        fatherSegment.isNotBlank() && villageSegment.isNotBlank() -> "$fatherSegment · $villageSegment"
        fatherSegment.isNotBlank() -> fatherSegment
        villageSegment.isNotBlank() -> villageSegment
        else -> ""
    }
}

data class DuplicateNumberMatch(
    val normalizedNumber: String,
    val existingCustomer: Customer
)

/**
 * Pure domain logic for KhataWise Caller Popup (Guidelines v1.0).
 * No Android framework imports so every rule is deterministically unit-testable.
 */
object CallerPopupLogic {

    const val AUTO_DISMISS_CALL_MS = 20_000L
    const val AUTO_DISMISS_TEST_MS = 5_000L
    const val AUTO_DISMISS_POSITION_PICKER_MS = 45_000L
    const val FADE_ANIMATION_MS = 120L
    const val BOTTOM_SAFE_MARGIN_DP = 188
    const val CUSTOM_BOTTOM_MARGIN_DP = 24
    const val TOP_MARGIN_BELOW_STATUS_BAR_DP = 14
    const val HORIZONTAL_MARGIN_DP = 12

    fun clampCustomPositionPercent(percent: Int): Int = percent.coerceIn(0, 100)

    fun presetToPercent(
        position: CallerPopupPosition,
        customPositionPercent: Int = CallerPopupConfig.DEFAULT_CUSTOM_POSITION_PERCENT
    ): Int = when (position) {
        CallerPopupPosition.TOP -> 6
        CallerPopupPosition.MIDDLE -> 48
        CallerPopupPosition.BOTTOM -> 76
        CallerPopupPosition.CUSTOM -> clampCustomPositionPercent(customPositionPercent)
    }

    /**
     * Computes a screen-safe vertical Y offset (from screen top, Gravity.TOP) for CUSTOM position,
     * staying strictly below the status bar and above the system navigation bar.
     */
    fun computeCustomYOffsetPx(
        screenHeightPx: Int,
        statusBarHeightPx: Int,
        navBarHeightPx: Int,
        estimatedCardHeightPx: Int,
        topMarginPx: Int,
        bottomMarginPx: Int,
        customPositionPercent: Int
    ): Int {
        val minY = (statusBarHeightPx + topMarginPx).coerceAtLeast(0)
        val maxY = (screenHeightPx - navBarHeightPx - estimatedCardHeightPx - bottomMarginPx)
            .coerceAtLeast(minY)
        val fraction = clampCustomPositionPercent(customPositionPercent) / 100f
        return (minY + (maxY - minY) * fraction).roundToInt()
    }

    /**
     * Converts a live dragged Y offset (from screen top) back into a clamped 0..100 percentage.
     */
    fun computePercentFromYOffsetPx(
        yPx: Int,
        screenHeightPx: Int,
        statusBarHeightPx: Int,
        navBarHeightPx: Int,
        estimatedCardHeightPx: Int,
        topMarginPx: Int,
        bottomMarginPx: Int
    ): Int {
        val minY = (statusBarHeightPx + topMarginPx).coerceAtLeast(0)
        val maxY = (screenHeightPx - navBarHeightPx - estimatedCardHeightPx - bottomMarginPx)
            .coerceAtLeast(minY)
        val span = maxY - minY
        if (span <= 0) return 0
        val clampedY = yPx.coerceIn(minY, maxY)
        return (((clampedY - minY).toFloat() / span.toFloat()) * 100f)
            .roundToInt()
            .coerceIn(0, 100)
    }

    val SAMPLE_TEST_PAYLOAD = CallerPopupPayload(
        name = "Customer Name",
        fatherName = "Guardian",
        village = "Village",
        direction = CallDirection.INCOMING
    )

    /**
     * Normalizes a raw phone number to its last 10 digits per Guidelines §2.1:
     * - Strips spaces, dashes, `+91`, `91`, and leading `0`s.
     * - Numbers shorter than 10 digits are not matched (returns null).
     */
    fun normalizePhoneToLast10Digits(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val digitsOnly = raw.filter { it.isDigit() }
        if (digitsOnly.length < 10) return null

        var cleaned = digitsOnly
        // Strip leading country code 91 (from +91 or 91...) when longer than 10 digits
        if (cleaned.length > 10 && cleaned.startsWith("91")) {
            cleaned = cleaned.drop(2)
        }
        // Strip leading zeros (e.g., 098xxxxxxxx or 0091...)
        cleaned = cleaned.trimStart('0')
        if (cleaned.length > 10 && cleaned.startsWith("91")) {
            cleaned = cleaned.drop(2)
        }
        if (cleaned.length < 10) return null
        return cleaned.takeLast(10)
    }

    /**
     * Builds the local lookup map (normalized 10-digit key -> CallerIndexEntry).
     * - Deleted customers are excluded.
     * - Every tagged phone and legacy `phone` field on a customer is indexed.
     * - If two customers share the same number, selects the most recently billed one
     *   (falling back to most recently updated if neither has a bill).
     */
    fun buildPhoneIndex(
        customers: List<Customer>,
        lastBilledByCustomerId: Map<String, Long> = emptyMap()
    ): Map<String, CallerIndexEntry> {
        val index = LinkedHashMap<String, CallerIndexEntry>()

        for (customer in customers) {
            if (customer.isDeleted) continue
            val cleanName = customer.name.trim()
            if (cleanName.isBlank()) continue

            val entry = CallerIndexEntry(
                customerId = customer.id,
                name = cleanName,
                fatherName = customer.fatherName.trim(),
                village = customer.village.trim(),
                lastBilledAt = lastBilledByCustomerId[customer.id] ?: 0L,
                updatedAt = customer.updatedAt
            )

            val rawNumbers = LinkedHashSet<String>()
            if (customer.phone.isNotBlank()) {
                rawNumbers.add(customer.phone)
            }
            customer.getTaggedPhones().forEach { tagged ->
                if (tagged.number.isNotBlank()) {
                    rawNumbers.add(tagged.number)
                }
            }

            for (raw in rawNumbers) {
                val key = normalizePhoneToLast10Digits(raw) ?: continue
                val existing = index[key]
                if (existing == null || shouldReplaceDuplicate(existing, entry)) {
                    index[key] = entry
                }
            }
        }
        return index
    }

    private fun shouldReplaceDuplicate(
        current: CallerIndexEntry,
        candidate: CallerIndexEntry
    ): Boolean {
        if (candidate.lastBilledAt != current.lastBilledAt) {
            return candidate.lastBilledAt > current.lastBilledAt
        }
        return candidate.updatedAt > current.updatedAt
    }

    /**
     * Finds any active customer (other than [excludeCustomerId]) that already owns one of [enteredNumbers].
     * Used in Add Customer and Edit Customer to show a duplicate-number warning (§2.1).
     */
    fun findDuplicateNumbers(
        enteredNumbers: List<String>,
        existingCustomers: List<Customer>,
        excludeCustomerId: String?
    ): List<DuplicateNumberMatch> {
        val normalizedEntered = enteredNumbers.mapNotNull { normalizePhoneToLast10Digits(it) }.distinct()
        if (normalizedEntered.isEmpty()) return emptyList()

        val matches = mutableListOf<DuplicateNumberMatch>()
        val activeOthers = existingCustomers.filter { !it.isDeleted && it.id != excludeCustomerId }
        for (normalized in normalizedEntered) {
            val owner = activeOthers.firstOrNull { c ->
                val numbers = buildList {
                    if (c.phone.isNotBlank()) add(c.phone)
                    c.getTaggedPhones().forEach { add(it.number) }
                }
                numbers.any { normalizePhoneToLast10Digits(it) == normalized }
            }
            if (owner != null) {
                matches.add(DuplicateNumberMatch(normalized, owner))
            }
        }
        return matches
    }

    /**
     * Determines whether the popup should appear for an incoming or outgoing call (§1, §2, §7).
     */
    fun shouldShowPopup(
        config: CallerPopupConfig,
        direction: CallDirection,
        isPhoneLocked: Boolean,
        matchedEntry: CallerIndexEntry?
    ): Boolean {
        if (matchedEntry == null) return false
        if (!config.enabled) return false
        if (direction == CallDirection.INCOMING && !config.showIncoming) return false
        if (direction == CallDirection.OUTGOING && !config.showOutgoing) return false
        if (isPhoneLocked && !config.showOnLockScreen) return false
        return true
    }

    /**
     * Sanitizes wording inputs according to §4 limits:
     * Father prefix up to 6 characters, direction labels up to 12 characters.
     */
    fun clampFatherPrefix(raw: String): String =
        raw.take(CallerPopupConfig.MAX_FATHER_PREFIX_LENGTH)

    fun clampDirectionLabel(raw: String): String =
        raw.take(CallerPopupConfig.MAX_DIRECTION_LABEL_LENGTH)

    /**
     * Formats the second line (Father + Village) respecting §3 and §4 wording rules:
     * - Father's name always comes first so it is never cut off; village is cut first.
     * - Empty prefix shows the father's name alone.
     * - Father toggle off -> village only. Both off -> empty.
     */
    fun formatSubline(
        fatherName: String,
        village: String,
        config: CallerPopupConfig
    ): CallerSublineParts {
        val cleanFather = fatherName.trim()
        val cleanVillage = village.trim()
        val cleanPrefix = clampFatherPrefix(config.fatherPrefix).trim()

        val fatherPart = if (config.showFatherName && cleanFather.isNotBlank()) {
            if (cleanPrefix.isNotEmpty()) "$cleanPrefix $cleanFather" else cleanFather
        } else {
            ""
        }

        val villagePart = if (config.showVillage && cleanVillage.isNotBlank()) {
            cleanVillage
        } else {
            ""
        }

        return CallerSublineParts(
            fatherSegment = fatherPart,
            villageSegment = villagePart
        )
    }

    /**
     * Returns the visible direction tag label, or `null` if the label is empty (hides the tag per §4).
     */
    fun formatDirectionTag(
        direction: CallDirection,
        config: CallerPopupConfig
    ): String? {
        val raw = when (direction) {
            CallDirection.INCOMING -> config.incomingLabel
            CallDirection.OUTGOING -> config.outgoingLabel
        }
        val cleaned = clampDirectionLabel(raw).trim()
        return cleaned.takeIf { it.isNotEmpty() }
    }

    /**
     * Builds the TalkBack polite live-region announcement per §3 Accessibility:
     * Incoming: "Customer calling: Customer Name, son of Guardian, Village."
     * Outgoing: "Customer being called: Customer Name, son of Guardian, Village."
     */
    fun buildTalkBackAnnouncement(
        payload: CallerPopupPayload,
        config: CallerPopupConfig
    ): String {
        val prefix = when (payload.direction) {
            CallDirection.INCOMING -> "Customer calling:"
            CallDirection.OUTGOING -> "Customer being called:"
        }
        val parts = mutableListOf<String>()
        val name = payload.name.trim()
        if (name.isNotEmpty()) {
            parts.add(name)
        }
        val father = payload.fatherName.trim()
        if (config.showFatherName && father.isNotEmpty()) {
            parts.add("son of $father")
        }
        val village = payload.village.trim()
        if (config.showVillage && village.isNotEmpty()) {
            parts.add(village)
        }
        return "$prefix ${parts.joinToString(", ")}."
    }

    /**
     * Returns the first visible letter of the customer's name for the gold avatar badge (§3).
     */
    fun avatarInitial(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "?"
        val firstChar = trimmed.first()
        return firstChar.toString().uppercase(Locale.getDefault())
    }

    /**
     * Detects Devanagari script characters (U+0900..U+097F) for 1.05em & 1.5 line-height typography (§3).
     */
    fun containsDevanagari(text: String): Boolean {
        return text.any { ch -> ch in '\u0900'..'\u097F' }
    }

    /**
     * Steps 4 & 5 (Background pop-ups and Autostart) are shown ONLY on Xiaomi, Vivo, Oppo, and Realme (§5).
     */
    fun isRestrictedOemBrand(manufacturer: String?, brand: String?): Boolean {
        val combined = "${manufacturer.orEmpty()} ${brand.orEmpty()}".lowercase(Locale.ROOT)
        return combined.contains("xiaomi") ||
            combined.contains("redmi") ||
            combined.contains("poco") ||
            combined.contains("vivo") ||
            combined.contains("iqoo") ||
            combined.contains("oppo") ||
            combined.contains("realme")
    }

    /**
     * Setup screen Test popup button is enabled ONLY when steps 1 and 2 are Done (§5).
     */
    fun canEnableTestPopup(
        hasCallScreeningRole: Boolean,
        hasOverlayPermission: Boolean
    ): Boolean = hasCallScreeningRole && hasOverlayPermission

    /**
     * Settings screen quiet permission-lost banner (§7):
     * Shown when Android 10+, feature is enabled, initial setup was completed, and Overlay permission was revoked.
     */
    fun shouldShowPermissionLostBanner(
        config: CallerPopupConfig,
        isAndroid10Plus: Boolean,
        hasOverlayPermission: Boolean
    ): Boolean {
        return isAndroid10Plus &&
            config.enabled &&
            config.hasCompletedInitialSetup &&
            !hasOverlayPermission
    }
}
