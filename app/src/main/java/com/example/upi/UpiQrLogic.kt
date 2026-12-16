package com.example.upi

import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.charset.StandardCharsets

/**
 * Pure JVM domain engine for KhataWise UPI QR (Guidelines v1.0).
 *
 * Covers:
 * - UPI payment URI generation (`upi://pay?pa=...&pn=...&am=...&cu=INR`, no `tn`, no `tr`)
 * - Amount & UPI ID validation
 * - ZXing Error Correction Level H QR matrix generation + geometry helpers
 * - Shared multi-UPI account serialization & per-device default resolution
 * - Indian money display & TalkBack label formatting
 */
data class SavedUpiAccount(
    val id: String,
    val label: String,
    val upiId: String,
    val payeeName: String,
    val createdAt: Long = 0L
)

enum class UpiAmountValidation {
    EMPTY,
    VALID,
    TOO_HIGH
}

data class QrMatrixData(
    val size: Int,
    val versionNumber: Int,
    val alignmentCenters: List<Pair<Int, Int>>,
    val modules: BooleanArray
) {
    fun isDark(x: Int, y: Int): Boolean {
        if (x !in 0 until size || y !in 0 until size) return false
        return modules[y * size + x]
    }
}

sealed class ActiveUpiResolution {
    data object NoAccounts : ActiveUpiResolution()
    data class NeedsDeviceDefaultSelection(val accounts: List<SavedUpiAccount>) : ActiveUpiResolution()
    data class Ready(val account: SavedUpiAccount) : ActiveUpiResolution()
}

data class UpiAccountMutationResult(
    val accounts: List<SavedUpiAccount>,
    val deviceDefaultId: String?,
    val affectedAccount: SavedUpiAccount? = null
)

object UpiQrLogic {
    val MAX_UPI_AMOUNT: BigDecimal = BigDecimal("100000")
    const val MAX_PAYEE_NAME_LENGTH: Int = 30
    const val QUIET_ZONE_MODULES: Int = 4
    const val CENTER_PAD_DIAMETER_FRACTION: Float = 0.24f
    const val CENTER_LOGO_DIAMETER_FRACTION: Float = 0.19f
    const val MODULE_DOT_DIAMETER_FRACTION: Float = 0.90f
    const val AMOUNT_TOO_HIGH_ERROR: String = "Amount is too high for UPI."

    private val UPI_ID_REGEX = Regex("^[A-Za-z0-9][A-Za-z0-9._-]*@[A-Za-z0-9][A-Za-z0-9.-]*[A-Za-z0-9]$")

    /**
     * Validates a UPI ID (`name@bank`).
     * Allows letters, numbers, `.`, `-`, `_` before `@`, and valid bank handle after `@`.
     */
    fun validateUpiId(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.contains(' ')) return false
        val atIndex = trimmed.indexOf('@')
        if (atIndex <= 0 || atIndex != trimmed.lastIndexOf('@')) return false
        val local = trimmed.substring(0, atIndex)
        val handle = trimmed.substring(atIndex + 1)
        if (local.length < 2 || handle.length < 2) return false
        if (local.contains("..") || handle.contains("..")) return false
        return UPI_ID_REGEX.matches(trimmed)
    }

    /**
     * Trims, collapses whitespace, and caps payee name at 30 characters.
     * Preserves Hindi / Unicode letters.
     */
    fun sanitizePayeeName(raw: String): String {
        val collapsed = raw.trim().replace(Regex("\\s+"), " ")
        if (collapsed.length <= MAX_PAYEE_NAME_LENGTH) return collapsed
        return collapsed.substring(0, MAX_PAYEE_NAME_LENGTH).trimEnd()
    }

    /**
     * Validates amount against UPI rules: strictly > 0 and <= ₹1,00,000.
     */
    fun validateUpiAmount(amount: BigDecimal?): UpiAmountValidation {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return UpiAmountValidation.EMPTY
        }
        val normalized = amount.setScale(2, RoundingMode.HALF_UP)
        if (normalized.compareTo(BigDecimal.ZERO) <= 0) {
            return UpiAmountValidation.EMPTY
        }
        return if (normalized.compareTo(MAX_UPI_AMOUNT) > 0) {
            UpiAmountValidation.TOO_HIGH
        } else {
            UpiAmountValidation.VALID
        }
    }

    /**
     * Parses raw amount input string cleanly into BigDecimal (ignoring commas/spaces).
     */
    fun parseAmountInput(raw: String): BigDecimal? {
        val cleaned = raw.replace(",", "").replace("₹", "").trim()
        if (cleaned.isEmpty() || cleaned == ".") return null
        return cleaned.toBigDecimalOrNull()
    }

    /**
     * Formats amount for UPI URI: 2 decimals, dot separator, no commas or ₹ sign.
     * Examples: 1450 -> "1450.00", 0.5 -> "0.50".
     */
    fun formatUpiAmount(amount: BigDecimal): String {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString()
    }

    /**
     * RFC 3986 UTF-8 percent-encoding where spaces become `%20` (never `+`).
     * Supports ASCII and full UTF-8 (including Hindi/Devanagari characters).
     */
    fun percentEncodeUpiParam(raw: String): String {
        val bytes = raw.toByteArray(StandardCharsets.UTF_8)
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val code = b.toInt() and 0xFF
            val isUnreserved = (code in 'A'.code..'Z'.code) ||
                (code in 'a'.code..'z'.code) ||
                (code in '0'.code..'9'.code) ||
                code == '-'.code ||
                code == '_'.code ||
                code == '.'.code ||
                code == '~'.code
            if (isUnreserved) {
                sb.append(code.toChar())
            } else {
                sb.append('%')
                val hex = code.toString(16).uppercase()
                if (hex.length == 1) sb.append('0')
                sb.append(hex)
            }
        }
        return sb.toString()
    }

    /**
     * Builds the exact NPCI UPI payment link:
     * `upi://pay?pa=<UPI ID>&pn=<Payee name>&am=<amount>&cu=INR`
     * (plus `&tn=<encoded note>` ONLY when the user explicitly provides a non-blank note).
     *
     * Rules:
     * - No `tr` (transaction reference).
     * - No `tn` when [note] is null or blank.
     * - Spaces encoded as `%20`.
     * - Amount fixed with 2 decimal places (`1450.00`, `0.50`).
     */
    fun buildUpiPaymentLink(
        upiId: String,
        payeeName: String,
        amount: BigDecimal,
        note: String? = null
    ): String {
        val cleanPa = upiId.trim()
        require(validateUpiId(cleanPa)) { "Invalid UPI ID: $upiId" }
        val amountState = validateUpiAmount(amount)
        require(amountState == UpiAmountValidation.VALID) {
            if (amountState == UpiAmountValidation.TOO_HIGH) AMOUNT_TOO_HIGH_ERROR else "Amount must be greater than 0"
        }
        val cleanPn = sanitizePayeeName(payeeName).ifBlank { cleanPa.substringBefore('@').take(MAX_PAYEE_NAME_LENGTH) }
        val encodedPn = percentEncodeUpiParam(cleanPn)
        val formattedAm = formatUpiAmount(amount)
        val cleanNote = note?.trim()?.replace(Regex("\\s+"), " ")?.take(50).orEmpty()
        return if (cleanNote.isNotEmpty()) {
            val encodedTn = percentEncodeUpiParam(cleanNote)
            "upi://pay?pa=$cleanPa&pn=$encodedPn&am=$formattedAm&cu=INR&tn=$encodedTn"
        } else {
            "upi://pay?pa=$cleanPa&pn=$encodedPn&am=$formattedAm&cu=INR"
        }
    }

    /**
     * Builds an open-amount (static) NPCI UPI payment link with no fixed `am` parameter:
     * `upi://pay?pa=<UPI ID>&pn=<Payee name>&cu=INR`
     * Used on the Home QR Code screen before the user optionally sets an amount.
     */
    fun buildOpenAmountUpiPaymentLink(
        upiId: String,
        payeeName: String
    ): String {
        val cleanPa = upiId.trim()
        require(validateUpiId(cleanPa)) { "Invalid UPI ID: $upiId" }
        val cleanPn = sanitizePayeeName(payeeName).ifBlank { cleanPa.substringBefore('@').take(MAX_PAYEE_NAME_LENGTH) }
        val encodedPn = percentEncodeUpiParam(cleanPn)
        return "upi://pay?pa=$cleanPa&pn=$encodedPn&cu=INR"
    }

    /**
     * Builds the exact cache filename per §6: `UPI-QR_<amount>.png` when fixed amount is set,
     * or `UPI-QR.png` for open-amount QR codes.
     * Whole rupee amounts omit `.00` (`UPI-QR_1450.png`); paise keep two decimals (`UPI-QR_0.50.png`).
     */
    fun buildShareFileName(amount: BigDecimal?): String {
        if (amount == null) return "UPI-QR.png"
        val scaled = amount.setScale(2, RoundingMode.HALF_UP)
        val stripped = scaled.stripTrailingZeros()
        val amountPart = if (stripped.scale() <= 0) {
            scaled.toBigInteger().toString()
        } else {
            scaled.toPlainString()
        }
        return "UPI-QR_${amountPart}.png"
    }

    /**
     * Formats money using Indian grouping (`₹1,450`, `₹1,00,000`, `₹0.50`, `₹1,450.50`).
     */
    fun formatIndianAmountDisplay(amount: BigDecimal): String {
        val scaled = amount.abs().setScale(2, RoundingMode.HALF_UP)
        val whole = scaled.toBigInteger().toString()
        val frac = scaled.remainder(BigDecimal.ONE).abs()
        val hasPaise = frac.compareTo(BigDecimal.ZERO) > 0
        val groupedWhole = formatIndianInteger(whole)
        val prefix = if (amount.compareTo(BigDecimal.ZERO) < 0) "-₹" else "₹"
        return if (hasPaise) {
            val paiseStr = scaled.toPlainString().substringAfter('.')
            "$prefix$groupedWhole.$paiseStr"
        } else {
            "$prefix$groupedWhole"
        }
    }

    /**
     * Formats raw user-typed keypad input (e.g. `"1500"`, `"100000"`, `"1500."`, `"1500.5"`)
     * into live Indian-grouped text (`"1,500"`, `"1,00,000"`, `"1,500."`, `"1,500.5"`, or `"0"` when empty).
     */
    fun formatAmountInputWithIndianGrouping(raw: String): String {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty()) return "0"
        val dotIdx = cleaned.indexOf('.')
        return if (dotIdx >= 0) {
            val wholeRaw = cleaned.substring(0, dotIdx).filter { it.isDigit() }.ifEmpty { "0" }
            val trimmedWhole = wholeRaw.trimStart('0').ifEmpty { "0" }
            val frac = cleaned.substring(dotIdx + 1).filter { it.isDigit() }.take(2)
            "${formatIndianInteger(trimmedWhole)}.$frac"
        } else {
            val wholeRaw = cleaned.filter { it.isDigit() }
            if (wholeRaw.isEmpty()) return "0"
            val trimmedWhole = wholeRaw.trimStart('0').ifEmpty { "0" }
            formatIndianInteger(trimmedWhole)
        }
    }

    /**
     * Applies a custom numeric keypad tap (`"0"`..`"9"`, `"."`, `"BACKSPACE"`, `"CLEAR"`)
     * to a raw amount string while enforcing UPI input bounds (max 7 whole digits, max 2 decimal places).
     */
    fun applyKeypadKey(currentRaw: String, key: String): String {
        return when (key) {
            "CLEAR" -> ""
            "BACKSPACE" -> {
                if (currentRaw.isEmpty()) "" else currentRaw.dropLast(1)
            }
            "." -> {
                if (currentRaw.contains('.')) currentRaw
                else if (currentRaw.isEmpty()) "0."
                else "$currentRaw."
            }
            else -> {
                if (key.length != 1 || !key[0].isDigit()) return currentRaw
                val dotIdx = currentRaw.indexOf('.')
                if (dotIdx >= 0) {
                    val fracLen = currentRaw.length - dotIdx - 1
                    if (fracLen >= 2) currentRaw else currentRaw + key
                } else {
                    if (currentRaw == "0") {
                        if (key == "0") "0" else key
                    } else if (currentRaw.length >= 7) {
                        currentRaw
                    } else {
                        currentRaw + key
                    }
                }
            }
        }
    }

    private fun formatIndianInteger(digits: String): String {
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val rest = digits.dropLast(3)
        val sb = StringBuilder()
        var i = rest.length
        while (i > 0) {
            val start = (i - 2).coerceAtLeast(0)
            if (sb.isNotEmpty()) sb.insert(0, ',')
            sb.insert(0, rest.substring(start, i))
            i = start
        }
        sb.append(',').append(lastThree)
        return sb.toString()
    }

    /**
     * TalkBack content description per §7:
     * `"UPI QR code for ₹1,450 to Shop UPI"` when amount is set, or
     * `"UPI QR code to Shop UPI"` for open-amount QR.
     */
    fun formatQrTalkBackLabel(amount: BigDecimal?, accountLabel: String): String {
        val cleanLabel = accountLabel.trim().ifBlank { "Shop UPI" }
        return if (amount == null) {
            "UPI QR code to $cleanLabel"
        } else {
            "UPI QR code for ${formatIndianAmountDisplay(amount)} to $cleanLabel"
        }
    }

    /**
     * Generates a raw ISO/IEC 18004 QR matrix at Error Correction Level H (30% recovery)
     * with UTF-8 encoding and zero margin, plus exact alignment pattern coordinates.
     */
    fun encodeQrMatrix(content: String): QrMatrixData {
        require(content.isNotBlank()) { "QR content cannot be blank" }
        val hints = hashMapOf<EncodeHintType, Any>(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 0
        )
        val qrCode = Encoder.encode(content, ErrorCorrectionLevel.H, hints)
        val matrix = qrCode.matrix ?: error("ZXing returned null QR matrix")
        val size = matrix.width
        require(size == matrix.height && size > 0) { "Invalid QR matrix dimensions: ${matrix.width}x${matrix.height}" }

        val modules = BooleanArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                modules[y * size + x] = matrix.get(x, y).toInt() != 0
            }
        }

        val coords = qrCode.version.alignmentPatternCenters
        val alignmentCenters = mutableListOf<Pair<Int, Int>>()
        for (cy in coords) {
            for (cx in coords) {
                // Skip the three corners occupied by the 7x7 finder patterns
                val overlapsTopLeft = cx <= 8 && cy <= 8
                val overlapsTopRight = cx >= size - 9 && cy <= 8
                val overlapsBottomLeft = cx <= 8 && cy >= size - 9
                if (!overlapsTopLeft && !overlapsTopRight && !overlapsBottomLeft) {
                    alignmentCenters.add(cx to cy)
                }
            }
        }

        return QrMatrixData(
            size = size,
            versionNumber = qrCode.version.versionNumber,
            alignmentCenters = alignmentCenters,
            modules = modules
        )
    }

    /**
     * Returns true if (x, y) belongs to one of the three 7x7 finder patterns.
     */
    fun isFinderPatternModule(x: Int, y: Int, size: Int): Boolean {
        val inTopLeft = x in 0..6 && y in 0..6
        val inTopRight = x in (size - 7) until size && y in 0..6
        val inBottomLeft = x in 0..6 && y in (size - 7) until size
        return inTopLeft || inTopRight || inBottomLeft
    }

    /**
     * Returns true if (x, y) belongs to one of the visible 5x5 alignment patterns
     * (excluding any alignment pattern covered by the center logo pad).
     */
    fun isVisibleAlignmentCenter(cx: Int, cy: Int, size: Int, padDiameterFraction: Float = CENTER_PAD_DIAMETER_FRACTION): Boolean {
        val center = size / 2f
        val padRadius = (size * padDiameterFraction) / 2f
        val dx = (cx + 0.5f) - center
        val dy = (cy + 0.5f) - center
        // If any corner of the 5x5 alignment pattern touches the white logo pad, suppress it
        // (Level H error correction absorbs the central region seamlessly).
        val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
        return dist - 2.9f > padRadius
    }

    fun isAlignmentPatternModule(
        x: Int,
        y: Int,
        alignmentCenters: List<Pair<Int, Int>>,
        size: Int,
        padDiameterFraction: Float = CENTER_PAD_DIAMETER_FRACTION
    ): Boolean {
        for ((cx, cy) in alignmentCenters) {
            if (kotlin.math.abs(x - cx) <= 2 && kotlin.math.abs(y - cy) <= 2) {
                return isVisibleAlignmentCenter(cx, cy, size, padDiameterFraction)
            }
        }
        return false
    }

    /**
     * Finder patterns, separators, timing lines, and format info modules MUST never be covered.
     */
    fun isProtectedFunctionalModule(x: Int, y: Int, size: Int): Boolean {
        // 8x8 finder + separator corners
        if (x <= 7 && y <= 7) return true
        if (x >= size - 8 && y <= 7) return true
        if (x <= 7 && y >= size - 8) return true
        // Timing patterns
        if (x == 6 || y == 6) return true
        // Format information around top-left, top-right, bottom-left
        if (x == 8 && (y <= 8 || y >= size - 8)) return true
        if (y == 8 && (x <= 8 || x >= size - 8)) return true
        return false
    }

    /**
     * Returns true if a data module falls inside the circular white logo pad at the center
     * and should NOT be drawn. Protected functional modules always return false.
     */
    fun isInsideCenterLogoPad(
        x: Int,
        y: Int,
        size: Int,
        padDiameterFraction: Float = CENTER_PAD_DIAMETER_FRACTION
    ): Boolean {
        if (isProtectedFunctionalModule(x, y, size)) return false
        val center = size / 2f
        val radius = (size * padDiameterFraction) / 2f + 0.35f
        val dx = (x + 0.5f) - center
        val dy = (y + 0.5f) - center
        return (dx * dx + dy * dy) <= (radius * radius)
    }

    // -------------------------------------------------------------------------
    // Shared Multi-UPI Account Serialization & Per-Device Default Rules (§5)
    // -------------------------------------------------------------------------

    fun serializeAccounts(accounts: List<SavedUpiAccount>): String {
        if (accounts.isEmpty()) return "[]"
        val sb = StringBuilder("[")
        accounts.forEachIndexed { index, acc ->
            if (index > 0) sb.append(',')
            sb.append('{')
            sb.append("\"id\":\"").append(escapeJson(acc.id)).append("\",")
            sb.append("\"label\":\"").append(escapeJson(acc.label)).append("\",")
            sb.append("\"upiId\":\"").append(escapeJson(acc.upiId)).append("\",")
            sb.append("\"payeeName\":\"").append(escapeJson(acc.payeeName)).append("\",")
            sb.append("\"createdAt\":").append(acc.createdAt)
            sb.append('}')
        }
        sb.append(']')
        return sb.toString()
    }

    fun deserializeAccounts(json: String?): List<SavedUpiAccount> {
        val raw = json?.trim().orEmpty()
        if (raw.isEmpty() || raw == "[]") return emptyList()
        if (!raw.startsWith("[") || !raw.endsWith("]")) return emptyList()
        val result = mutableListOf<SavedUpiAccount>()
        var i = 1
        val n = raw.length - 1
        while (i < n) {
            while (i < n && (raw[i].isWhitespace() || raw[i] == ',')) i++
            if (i >= n || raw[i] != '{') break
            val objStart = i
            var depth = 0
            var inString = false
            var escaped = false
            while (i < n) {
                val c = raw[i]
                if (inString) {
                    if (escaped) {
                        escaped = false
                    } else if (c == '\\') {
                        escaped = true
                    } else if (c == '"') {
                        inString = false
                    }
                } else {
                    when (c) {
                        '"' -> inString = true
                        '{' -> depth++
                        '}' -> {
                            depth--
                            if (depth == 0) {
                                i++
                                break
                            }
                        }
                    }
                }
                i++
            }
            val objStr = raw.substring(objStart, i)
            parseSingleAccountObject(objStr)?.let { result.add(it) }
        }
        return result
    }

    private fun parseSingleAccountObject(objStr: String): SavedUpiAccount? {
        val fields = parseFlatJsonObject(objStr)
        val id = fields["id"] ?: return null
        val upiId = fields["upiId"] ?: return null
        if (id.isBlank() || upiId.isBlank()) return null
        val label = fields["label"].orEmpty().ifBlank { "Shop UPI" }
        val payeeName = fields["payeeName"].orEmpty().ifBlank { label }
        val createdAt = fields["createdAt"]?.toLongOrNull() ?: 0L
        return SavedUpiAccount(
            id = id,
            label = label,
            upiId = upiId,
            payeeName = payeeName,
            createdAt = createdAt
        )
    }

    private fun parseFlatJsonObject(objStr: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        val n = objStr.length
        var i = 0
        while (i < n && objStr[i].isWhitespace()) i++
        if (i >= n || objStr[i] != '{') return map
        i++

        fun skipWs() {
            while (i < n && objStr[i].isWhitespace()) i++
        }

        fun readJsonString(): String? {
            if (i >= n || objStr[i] != '"') return null
            i++
            val sb = StringBuilder()
            var escaped = false
            while (i < n) {
                val c = objStr[i++]
                if (escaped) {
                    when (c) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (i + 4 <= n) {
                                val hex = objStr.substring(i, i + 4)
                                hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                                i += 4
                            }
                        }
                        else -> sb.append(c)
                    }
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    return sb.toString()
                } else {
                    sb.append(c)
                }
            }
            return sb.toString()
        }

        while (i < n) {
            skipWs()
            if (i < n && objStr[i] == ',') {
                i++
                continue
            }
            if (i >= n || objStr[i] == '}') break
            val key = readJsonString() ?: break
            skipWs()
            if (i >= n || objStr[i] != ':') break
            i++
            skipWs()
            if (i >= n) break
            val value = if (objStr[i] == '"') {
                readJsonString().orEmpty()
            } else {
                val start = i
                var depth = 0
                var inStr = false
                var esc = false
                while (i < n) {
                    val c = objStr[i]
                    if (inStr) {
                        if (esc) esc = false
                        else if (c == '\\') esc = true
                        else if (c == '"') inStr = false
                    } else {
                        when (c) {
                            '"' -> inStr = true
                            '{', '[' -> depth++
                            '}', ']' -> {
                                if (depth == 0) break
                                depth--
                            }
                            ',' -> if (depth == 0) break
                        }
                    }
                    i++
                }
                objStr.substring(start, i).trim()
            }
            map[key] = value
        }
        return map
    }

    private fun escapeJson(value: String): String {
        val sb = StringBuilder(value.length + 8)
        for (c in value) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    /**
     * Resolves the effective list of saved UPI IDs, transparently migrating a legacy
     * `AppSettings.shopUpiId` if `upiAccountsJson` has not been populated yet.
     */
    fun resolveEffectiveAccounts(
        upiAccountsJson: String?,
        legacyShopUpiId: String?,
        shopName: String?
    ): List<SavedUpiAccount> {
        val parsed = deserializeAccounts(upiAccountsJson)
        if (parsed.isNotEmpty()) return parsed
        val trimmedLegacy = legacyShopUpiId?.trim().orEmpty()
        if (trimmedLegacy.isBlank() || !validateUpiId(trimmedLegacy)) return emptyList()
        val fallbackPayee = sanitizePayeeName(shopName?.trim().orEmpty().ifBlank { "Shop" })
        return listOf(
            SavedUpiAccount(
                id = "legacy_primary_upi",
                label = "Shop UPI",
                upiId = trimmedLegacy,
                payeeName = fallbackPayee,
                createdAt = 1L
            )
        )
    }

    /**
     * Checks if the same UPI ID (case-insensitive) is already saved.
     */
    fun findDuplicateUpiAccount(
        accounts: List<SavedUpiAccount>,
        candidateUpiId: String,
        excludeId: String? = null
    ): SavedUpiAccount? {
        val normalized = candidateUpiId.trim().lowercase()
        if (normalized.isEmpty()) return null
        return accounts.firstOrNull {
            it.id != excludeId && it.upiId.trim().lowercase() == normalized
        }
    }

    /**
     * Resolves which UPI account this device should use by default per §5.3:
     * - No saved accounts -> NoAccounts
     * - Device default matches a saved account -> Ready(account)
     * - Device has no default yet (e.g. fresh/second phone with synced list) -> NeedsDeviceDefaultSelection
     */
    fun resolveDeviceActiveUpiAccount(
        accounts: List<SavedUpiAccount>,
        deviceDefaultId: String?
    ): ActiveUpiResolution {
        if (accounts.isEmpty()) return ActiveUpiResolution.NoAccounts
        if (!deviceDefaultId.isNullOrBlank()) {
            val match = accounts.firstOrNull { it.id == deviceDefaultId }
            if (match != null) return ActiveUpiResolution.Ready(match)
        }
        return ActiveUpiResolution.NeedsDeviceDefaultSelection(accounts)
    }

    /**
     * Adds or updates a UPI ID and applies §5.2 default rules:
     * - The first ID saved automatically becomes the default.
     * - If `makeDefault` is true, this ID becomes the device default.
     * - Otherwise preserves existing valid device default (or promotes this ID if none exists).
     */
    fun saveUpiAccount(
        accounts: List<SavedUpiAccount>,
        currentDefaultId: String?,
        editingId: String?,
        label: String,
        upiId: String,
        payeeName: String,
        makeDefault: Boolean,
        nowMillis: Long,
        newId: String
    ): UpiAccountMutationResult {
        val cleanLabel = label.trim().ifBlank { "Shop UPI" }
        val cleanUpiId = upiId.trim()
        val cleanPayee = sanitizePayeeName(payeeName).ifBlank { cleanLabel.take(MAX_PAYEE_NAME_LENGTH) }

        val updatedList: List<SavedUpiAccount>
        val savedAccount: SavedUpiAccount

        if (editingId != null && accounts.any { it.id == editingId }) {
            val existing = accounts.first { it.id == editingId }
            savedAccount = existing.copy(
                label = cleanLabel,
                upiId = cleanUpiId,
                payeeName = cleanPayee
            )
            updatedList = accounts.map { if (it.id == editingId) savedAccount else it }
        } else {
            savedAccount = SavedUpiAccount(
                id = newId,
                label = cleanLabel,
                upiId = cleanUpiId,
                payeeName = cleanPayee,
                createdAt = nowMillis
            )
            updatedList = accounts + savedAccount
        }

        val existingDefaultStillValid = currentDefaultId != null && updatedList.any { it.id == currentDefaultId }
        val nextDefaultId = when {
            updatedList.size == 1 -> savedAccount.id
            makeDefault -> savedAccount.id
            existingDefaultStillValid -> currentDefaultId
            else -> savedAccount.id
        }

        return UpiAccountMutationResult(
            accounts = updatedList,
            deviceDefaultId = nextDefaultId,
            affectedAccount = savedAccount
        )
    }

    /**
     * Deletes a UPI ID and enforces §5.2 rule:
     * - If deleting the default and others remain, uses `replacementDefaultId` if provided & valid,
     *   otherwise makes the oldest remaining ID the default.
     * - If the list becomes empty, default becomes null.
     */
    fun deleteUpiAccount(
        accounts: List<SavedUpiAccount>,
        currentDefaultId: String?,
        deleteId: String,
        replacementDefaultId: String? = null
    ): UpiAccountMutationResult {
        val remaining = accounts.filterNot { it.id == deleteId }
        if (remaining.isEmpty()) {
            return UpiAccountMutationResult(accounts = emptyList(), deviceDefaultId = null)
        }
        val nextDefaultId = when {
            currentDefaultId != null && currentDefaultId != deleteId && remaining.any { it.id == currentDefaultId } -> {
                currentDefaultId
            }
            replacementDefaultId != null && remaining.any { it.id == replacementDefaultId } -> {
                replacementDefaultId
            }
            else -> {
                remaining.minByOrNull { it.createdAt }?.id ?: remaining.first().id
            }
        }
        return UpiAccountMutationResult(
            accounts = remaining,
            deviceDefaultId = nextDefaultId
        )
    }
}
