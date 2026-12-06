package com.example.ui.estimate

import com.example.model.Product
import com.example.ui.billing.BillCartLine
import com.example.ui.billing.BillUnitType
import com.example.ui.billing.ItemDiscountMode
import com.example.ui.billing.buildBillUnitOptions
import com.example.ui.billing.cleanDisplayProductName
import com.example.ui.billing.computeLineBreakdown
import com.example.ui.billing.defaultBillUnitOption
import com.example.ui.billing.formatCountPlural
import com.example.ui.rates.RateCardDisplayConfig
import com.example.util.BudgetSplitMode
import com.example.util.CurrencyUtils
import com.example.util.roundDownToStepKg
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Pure calculation & formatting logic for KhataWise Calculator Guidelines v1.0.
 * Unit-tested independently of Compose UI.
 */

data class CalculatorRoundingOption(
    val stepKg: BigDecimal,
    val label: String
)

val CalculatorRoundingOptions: List<CalculatorRoundingOption> = listOf(
    CalculatorRoundingOption(BigDecimal("0.010"), "10 g"),
    CalculatorRoundingOption(BigDecimal("0.050"), "50 g"),
    CalculatorRoundingOption(BigDecimal("0.100"), "100 g"),
    CalculatorRoundingOption(BigDecimal("0.250"), "250 g"),
    CalculatorRoundingOption(BigDecimal("0.500"), "500 g"),
    CalculatorRoundingOption(BigDecimal("1.000"), "1 kg")
)

val DefaultCalculatorRoundingStepKg: BigDecimal = BigDecimal("0.100") // 100 g on first use (§6)

fun labelForRoundingStep(stepKg: BigDecimal): String =
    CalculatorRoundingOptions.firstOrNull { it.stepKg.compareTo(stepKg) == 0 }?.label
        ?: if (stepKg >= BigDecimal.ONE) {
            "${stepKg.stripTrailingZeros().toPlainString()} kg"
        } else {
            "${stepKg.multiply(BigDecimal("1000")).setScale(0, RoundingMode.HALF_UP)} g"
        }

/**
 * Represents one item in the Calculator.
 * Shared across Items mode and Budget mode so switching modes preserves items and
 * switching back to Items mode restores exact unit/quantity/override/discount (§2).
 */
data class CalculatorLineState(
    val id: String = java.util.UUID.randomUUID().toString(),
    val productId: String,
    // Items mode fields (mirror BillCartLine)
    val unitType: BillUnitType = BillUnitType.BAG,
    val unitQtyStr: String = "1",
    val unitPriceOverrideStr: String = "",
    val discountMode: ItemDiscountMode = ItemDiscountMode.RUPEE,
    val discountValueStr: String = "",
    val snapshotUnitRate: BigDecimal? = null,
    // Budget mode per-item inputs
    val ratioInputStr: String = "", // Empty counts as 1 (§6)
    val amountInputStr: String = "",
    val amountEditedSeq: Long = 0L,
    val weightInputStr: String = "",
    val weightEditedSeq: Long = 0L,
    // Budget mode lock state (supported in Equal, Ratio, Amount & Weight up to Total - 1 items)
    val isLocked: Boolean = false,
    val lockedWeightKg: BigDecimal? = null,
    val lockedBags: Int? = null,
    val lockedAmount: BigDecimal? = null,
    val lockedTargetAmount: BigDecimal? = null
)

data class CalculatorBudgetItemInput(
    val lineId: String,
    val productId: String,
    val productName: String,
    val ratePerKg: BigDecimal,
    val bagOnly: Boolean = false,
    val bagKg: BigDecimal = BigDecimal("50"),
    val bagRate: BigDecimal = BigDecimal.ZERO,
    val ratioInputStr: String = "",
    val amountInputStr: String = "",
    val weightInputStr: String = "",
    val isLocked: Boolean = false,
    val lockedWeightKg: BigDecimal? = null,
    val lockedBags: Int? = null,
    val lockedAmount: BigDecimal? = null,
    val lockedTargetAmount: BigDecimal? = null
)

data class CalculatorBudgetRowResult(
    val lineId: String,
    val productId: String,
    val productName: String,
    val bagOnly: Boolean,
    val bagKg: BigDecimal,
    val ratePerKg: BigDecimal,
    val bagRate: BigDecimal,
    val hasNoPrice: Boolean,
    val ratioError: String?,
    val isLocked: Boolean,
    val isAutoFilled: Boolean = false,
    val targetAmount: BigDecimal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
    val allocatedBags: Int,
    val allocatedKg: BigDecimal,
    val actualAmount: BigDecimal,
    val notEnoughBudgetForStep: Boolean
)

data class CalculatorBudgetResult(
    val budget: BigDecimal,
    val stepKg: BigDecimal,
    val stepLabel: String,
    val mode: BudgetSplitMode,
    val rows: List<CalculatorBudgetRowResult>,
    val totalWeightKg: BigDecimal,
    val totalUsedAmount: BigDecimal,
    val leftoverRupees: BigDecimal,
    val lockedTotalAmount: BigDecimal,
    val lockedCount: Int = 0,
    val maxLockableCount: Int = 0,
    val lockedExceedsBudget: Boolean,
    val amountModeExceedsBudget: Boolean,
    val weightModeExceedsBudget: Boolean,
    val hasAnyRatioError: Boolean,
    val allLocked: Boolean,
    val warningMessage: String?,
    val quietLeftoverNote: String?,
    val canConvertToSale: Boolean
)

/**
 * Formats an amount with paise (always 2 decimals, e.g. ₹247.80, ₹497.40, ₹2.60)
 * so Budget mode rows add up identically to the total (§6, §7).
 */
fun formatBudgetInrPaise(amount: BigDecimal): String =
    CurrencyUtils.formatInr(amount.setScale(2, RoundingMode.HALF_UP), includeDecimals = true)

/**
 * Formats whole-rupee display when exact integer, else 2 decimals (for warnings like "₹520" vs "₹520.50").
 */
fun formatBudgetInrSmart(amount: BigDecimal): String {
    val scaled = amount.setScale(2, RoundingMode.HALF_UP)
    val isWhole = scaled.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO) == 0
    return CurrencyUtils.formatInr(scaled, includeDecimals = !isWhole)
}

/**
 * Formats a clean numeric string without unnecessary trailing zeros for auto-filled input placeholders
 * (e.g., 300.00 -> "300", 166.67 -> "166.67", 9.000 -> "9", 5.900 -> "5.9").
 */
fun formatCleanDecimalInput(value: BigDecimal, maxScale: Int = 2): String {
    if (value.compareTo(BigDecimal.ZERO) <= 0) return "0"
    return value.setScale(maxScale, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
}

/**
 * Formats weight cleanly without unnecessary trailing zeros (e.g. "0 kg", "5.9 kg", "13.7 kg", "60 kg").
 */
fun formatCalculatorWeightKg(weightKg: BigDecimal): String {
    if (weightKg.compareTo(BigDecimal.ZERO) <= 0) return "0 kg"
    val clean = weightKg.setScale(3, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    return "$clean kg"
}

/**
 * Determines if [product] is sold only by the bag under Today's Rates config (no 1 kg or 5 kg unit).
 */
fun isProductBagOnlyForBudget(product: Product, config: RateCardDisplayConfig): Boolean =
    !product.isLooseOnly && !config.show1Kg && !config.show5Kg && config.showBag && product.kgPerBag > BigDecimal.ONE

/**
 * Resolves the effective per-kg rate for a Calculator line in Budget mode (respecting any
 * price override the shopkeeper set in Edit item line, without touching Today's Rates).
 */
fun resolveBudgetRateForLine(
    line: CalculatorLineState,
    product: Product,
    config: RateCardDisplayConfig
): Triple<Boolean, BigDecimal, BigDecimal> {
    val bagOnly = isProductBagOnlyForBudget(product, config)
    val overrideVal = line.unitPriceOverrideStr.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }

    if (bagOnly) {
        val effectiveBagRate = if (overrideVal != null && line.unitType == BillUnitType.BAG) {
            overrideVal
        } else {
            product.bagSellingPrice.max(BigDecimal.ZERO)
        }
        val derivedPerKg = if (product.safeKgPerBag > BigDecimal.ZERO && effectiveBagRate > BigDecimal.ZERO) {
            effectiveBagRate.divide(product.safeKgPerBag, 4, RoundingMode.HALF_UP)
        } else BigDecimal.ZERO
        return Triple(true, derivedPerKg, effectiveBagRate)
    }

    val effectivePerKg = when {
        overrideVal != null && line.unitType == BillUnitType.ONE_KG -> overrideVal
        overrideVal != null && line.unitType == BillUnitType.FIVE_KG ->
            overrideVal.divide(BigDecimal("5"), 4, RoundingMode.HALF_UP)
        overrideVal != null && line.unitType == BillUnitType.BAG && product.safeKgPerBag > BigDecimal.ZERO ->
            overrideVal.divide(product.safeKgPerBag, 4, RoundingMode.HALF_UP)
        product.per1KgPrice > BigDecimal.ZERO -> product.per1KgPrice
        product.effectiveLooseRatePerKg > BigDecimal.ZERO -> product.effectiveLooseRatePerKg
        else -> BigDecimal.ZERO
    }
    return Triple(false, effectivePerKg, product.bagSellingPrice.max(BigDecimal.ZERO))
}

/**
 * Pure Budget mode calculation engine implementing KhataWise Calculator Guidelines v1.0
 * with live auto-fill & Total-1 locking across Equal, Ratio, Amount, and Weight modes.
 */
fun calculateCalculatorBudgetSplit(
    budget: BigDecimal,
    items: List<CalculatorBudgetItemInput>,
    mode: BudgetSplitMode,
    stepKg: BigDecimal = DefaultCalculatorRoundingStepKg
): CalculatorBudgetResult {
    val cleanBudget = budget.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
    val effectiveStep = if (stepKg > BigDecimal.ZERO) stepKg else DefaultCalculatorRoundingStepKg
    val stepLabel = labelForRoundingStep(effectiveStep)
    val zeroMoney = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
    val zeroKg = BigDecimal.ZERO.setScale(3, RoundingMode.DOWN)

    if (items.isEmpty()) {
        return CalculatorBudgetResult(
            budget = cleanBudget,
            stepKg = effectiveStep,
            stepLabel = stepLabel,
            mode = mode,
            rows = emptyList(),
            totalWeightKg = zeroKg,
            totalUsedAmount = zeroMoney,
            leftoverRupees = cleanBudget,
            lockedTotalAmount = zeroMoney,
            lockedCount = 0,
            maxLockableCount = 0,
            lockedExceedsBudget = false,
            amountModeExceedsBudget = false,
            weightModeExceedsBudget = false,
            hasAnyRatioError = false,
            allLocked = false,
            warningMessage = null,
            quietLeftoverNote = if (cleanBudget <= BigDecimal.ZERO) "Enter a budget" else null,
            canConvertToSale = false
        )
    }

    fun itemHasNoPrice(item: CalculatorBudgetItemInput): Boolean =
        if (item.bagOnly) item.bagRate <= BigDecimal.ZERO else item.ratePerKg <= BigDecimal.ZERO

    val pricedCount = items.count { !itemHasNoPrice(it) }
    val maxLockableCount = (pricedCount - 1).coerceAtLeast(0)

    // Helper for computing weight & amount from an allocated rupee share
    fun allocateFromShare(item: CalculatorBudgetItemInput, share: BigDecimal): Pair<Int, Pair<BigDecimal, BigDecimal>> {
        val safeShare = share.max(BigDecimal.ZERO)
        if (item.bagOnly) {
            if (item.bagRate <= BigDecimal.ZERO) return 0 to (zeroKg to zeroMoney)
            val bags = safeShare.divideToIntegralValue(item.bagRate).toInt().coerceAtLeast(0)
            val kg = item.bagKg.multiply(BigDecimal(bags)).setScale(3, RoundingMode.HALF_UP)
            val amt = item.bagRate.multiply(BigDecimal(bags)).setScale(2, RoundingMode.HALF_UP)
            return bags to (kg to amt)
        } else {
            if (item.ratePerKg <= BigDecimal.ZERO) return 0 to (zeroKg to zeroMoney)
            val rawKg = safeShare.divide(item.ratePerKg, 8, RoundingMode.DOWN)
            val roundedKg = roundDownToStepKg(rawKg, effectiveStep)
            val amt = roundedKg.multiply(item.ratePerKg).setScale(2, RoundingMode.HALF_UP)
            return 0 to (roundedKg to amt)
        }
    }

    // Helper for reading a frozen locked item's (bags, kg, actualAmount, targetAmount)
    fun resolveLockedValues(item: CalculatorBudgetItemInput): Pair<Pair<Int, BigDecimal>, Pair<BigDecimal, BigDecimal>> {
        val lBags = if (item.bagOnly) (item.lockedBags ?: 0).coerceAtLeast(0) else 0
        val lKg = if (item.bagOnly) {
            item.bagKg.multiply(BigDecimal(lBags)).setScale(3, RoundingMode.HALF_UP)
        } else {
            (item.lockedWeightKg ?: BigDecimal.ZERO).max(BigDecimal.ZERO).setScale(3, RoundingMode.HALF_UP)
        }
        val lAmt = item.lockedAmount?.max(BigDecimal.ZERO)?.setScale(2, RoundingMode.HALF_UP)
            ?: if (item.bagOnly) item.bagRate.multiply(BigDecimal(lBags)).setScale(2, RoundingMode.HALF_UP)
            else lKg.multiply(item.ratePerKg).setScale(2, RoundingMode.HALF_UP)
        val lTarget = item.lockedTargetAmount?.max(BigDecimal.ZERO)?.setScale(2, RoundingMode.HALF_UP) ?: lAmt
        return (lBags to lKg) to (lAmt to lTarget)
    }

    // Helper that splits remaining rupees into `count` shares summing to `remaining` to the paisa
    fun splitEquallyToPaise(remaining: BigDecimal, count: Int): List<BigDecimal> {
        if (count <= 0) return emptyList()
        val safeRem = remaining.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        if (safeRem <= BigDecimal.ZERO) return List(count) { zeroMoney }
        val base = safeRem.divide(BigDecimal(count), 2, RoundingMode.DOWN)
        var used = BigDecimal.ZERO
        return List(count) { pos ->
            if (pos == count - 1) {
                safeRem.subtract(used).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
            } else {
                used = used.add(base)
                base
            }
        }
    }

    // 1. WEIGHT mode:
    // - Locked items keep their frozen weight & amount
    // - Manually typed items keep their exact entered weight (or whole bags if bag-only)
    // - All remaining unlocked items without a typed weight auto-fill equally from the remaining budget!
    if (mode == BudgetSplitMode.WEIGHT) {
        val lockedMap = HashMap<Int, Pair<Pair<Int, BigDecimal>, Pair<BigDecimal, BigDecimal>>>()
        val manualMap = HashMap<Int, Triple<Int, BigDecimal, BigDecimal>>() // idx -> (bags, kg, amt)
        val autoIndices = mutableListOf<Int>()
        var lockedTotal = BigDecimal.ZERO
        var manualTotal = BigDecimal.ZERO

        items.forEachIndexed { idx, item ->
            if (itemHasNoPrice(item)) return@forEachIndexed
            if (item.isLocked) {
                val lv = resolveLockedValues(item)
                lockedMap[idx] = lv
                lockedTotal = lockedTotal.add(lv.second.first)
            } else if (item.weightInputStr.trim().isNotEmpty()) {
                val typedVal = (item.weightInputStr.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
                val bags: Int
                val kg: BigDecimal
                val amt: BigDecimal
                if (item.bagOnly) {
                    bags = typedVal.setScale(0, RoundingMode.DOWN).toInt().coerceAtLeast(0)
                    kg = item.bagKg.multiply(BigDecimal(bags)).setScale(3, RoundingMode.HALF_UP)
                    amt = item.bagRate.multiply(BigDecimal(bags)).setScale(2, RoundingMode.HALF_UP)
                } else {
                    bags = 0
                    kg = typedVal.setScale(3, RoundingMode.HALF_UP)
                    amt = kg.multiply(item.ratePerKg).setScale(2, RoundingMode.HALF_UP)
                }
                manualMap[idx] = Triple(bags, kg, amt)
                manualTotal = manualTotal.add(amt)
            } else {
                autoIndices.add(idx)
            }
        }

        lockedTotal = lockedTotal.setScale(2, RoundingMode.HALF_UP)
        manualTotal = manualTotal.setScale(2, RoundingMode.HALF_UP)
        val lockedExceedsBudget = cleanBudget > BigDecimal.ZERO && lockedTotal > cleanBudget
        val fixedTotal = lockedTotal.add(manualTotal).setScale(2, RoundingMode.HALF_UP)
        val remainingForAuto = if (cleanBudget <= BigDecimal.ZERO || fixedTotal >= cleanBudget) {
            BigDecimal.ZERO
        } else {
            cleanBudget.subtract(fixedTotal).max(BigDecimal.ZERO)
        }
        val autoShares = splitEquallyToPaise(remainingForAuto, autoIndices.size)
        val autoShareByIdx = HashMap<Int, BigDecimal>()
        autoIndices.forEachIndexed { pos, idx -> autoShareByIdx[idx] = autoShares[pos] }

        val rows = items.mapIndexed { idx, item ->
            val hasNoPrice = itemHasNoPrice(item)
            when {
                hasNoPrice -> CalculatorBudgetRowResult(
                    lineId = item.lineId,
                    productId = item.productId,
                    productName = cleanDisplayProductName(item.productName),
                    bagOnly = item.bagOnly,
                    bagKg = item.bagKg,
                    ratePerKg = item.ratePerKg,
                    bagRate = item.bagRate,
                    hasNoPrice = true,
                    ratioError = null,
                    isLocked = false,
                    isAutoFilled = false,
                    targetAmount = zeroMoney,
                    allocatedBags = 0,
                    allocatedKg = zeroKg,
                    actualAmount = zeroMoney,
                    notEnoughBudgetForStep = false
                )
                lockedMap.containsKey(idx) -> {
                    val (bagsKg, amtTarget) = lockedMap[idx]!!
                    CalculatorBudgetRowResult(
                        lineId = item.lineId,
                        productId = item.productId,
                        productName = cleanDisplayProductName(item.productName),
                        bagOnly = item.bagOnly,
                        bagKg = item.bagKg,
                        ratePerKg = item.ratePerKg,
                        bagRate = item.bagRate,
                        hasNoPrice = false,
                        ratioError = null,
                        isLocked = true,
                        isAutoFilled = false,
                        targetAmount = amtTarget.first,
                        allocatedBags = bagsKg.first,
                        allocatedKg = bagsKg.second,
                        actualAmount = amtTarget.first,
                        notEnoughBudgetForStep = false
                    )
                }
                manualMap.containsKey(idx) -> {
                    val (bags, kg, amt) = manualMap[idx]!!
                    CalculatorBudgetRowResult(
                        lineId = item.lineId,
                        productId = item.productId,
                        productName = cleanDisplayProductName(item.productName),
                        bagOnly = item.bagOnly,
                        bagKg = item.bagKg,
                        ratePerKg = item.ratePerKg,
                        bagRate = item.bagRate,
                        hasNoPrice = false,
                        ratioError = null,
                        isLocked = false,
                        isAutoFilled = false,
                        targetAmount = amt,
                        allocatedBags = bags,
                        allocatedKg = kg,
                        actualAmount = amt,
                        notEnoughBudgetForStep = false
                    )
                }
                else -> {
                    val share = autoShareByIdx[idx] ?: zeroMoney
                    val (bags, kgAndAmt) = if (cleanBudget <= BigDecimal.ZERO || share <= BigDecimal.ZERO) {
                        0 to (zeroKg to zeroMoney)
                    } else {
                        allocateFromShare(item, share)
                    }
                    val notEnough = cleanBudget > BigDecimal.ZERO &&
                        fixedTotal < cleanBudget &&
                        kgAndAmt.first <= BigDecimal.ZERO
                    CalculatorBudgetRowResult(
                        lineId = item.lineId,
                        productId = item.productId,
                        productName = cleanDisplayProductName(item.productName),
                        bagOnly = item.bagOnly,
                        bagKg = item.bagKg,
                        ratePerKg = item.ratePerKg,
                        bagRate = item.bagRate,
                        hasNoPrice = false,
                        ratioError = null,
                        isLocked = false,
                        isAutoFilled = true,
                        targetAmount = share,
                        allocatedBags = bags,
                        allocatedKg = kgAndAmt.first,
                        actualAmount = kgAndAmt.second,
                        notEnoughBudgetForStep = notEnough
                    )
                }
            }
        }

        val totalUsed = rows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.actualAmount) }.setScale(2, RoundingMode.HALF_UP)
        val totalKg = rows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.allocatedKg) }.setScale(3, RoundingMode.HALF_UP)
        val overBudget = cleanBudget > BigDecimal.ZERO && (fixedTotal > cleanBudget || totalUsed > cleanBudget)
        val leftover = cleanBudget.subtract(totalUsed).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val warning = when {
            lockedExceedsBudget && manualTotal.compareTo(BigDecimal.ZERO) == 0 ->
                "Locked items use ${formatBudgetInrSmart(lockedTotal)}, more than the ${formatBudgetInrSmart(cleanBudget)} budget."
            overBudget -> "Weights cost ${formatBudgetInrSmart(totalUsed)}, more than the ${formatBudgetInrSmart(cleanBudget)} budget."
            else -> null
        }
        val minStepCostAmongAuto = rows
            .filter { !it.hasNoPrice && it.isAutoFilled }
            .map { r ->
                if (r.bagOnly) r.bagRate else r.ratePerKg.multiply(effectiveStep).setScale(2, RoundingMode.HALF_UP)
            }
            .minOrNull()
        val quietNote = when {
            cleanBudget <= BigDecimal.ZERO -> "Enter a budget"
            overBudget -> null
            leftover <= BigDecimal.ZERO -> null
            minStepCostAmongAuto != null && leftover < minStepCostAmongAuto ->
                "${formatBudgetInrPaise(leftover)} left, too small for another $stepLabel."
            else -> "${formatBudgetInrPaise(leftover)} left."
        }
        val pricedRows = rows.filter { !it.hasNoPrice }
        val lockedCount = pricedRows.count { it.isLocked }
        return CalculatorBudgetResult(
            budget = cleanBudget,
            stepKg = effectiveStep,
            stepLabel = stepLabel,
            mode = mode,
            rows = rows,
            totalWeightKg = totalKg,
            totalUsedAmount = totalUsed,
            leftoverRupees = leftover,
            lockedTotalAmount = lockedTotal,
            lockedCount = lockedCount,
            maxLockableCount = maxLockableCount,
            lockedExceedsBudget = lockedExceedsBudget,
            amountModeExceedsBudget = false,
            weightModeExceedsBudget = overBudget,
            hasAnyRatioError = false,
            allLocked = pricedRows.isNotEmpty() && lockedCount == pricedRows.size,
            warningMessage = warning,
            quietLeftoverNote = quietNote,
            canConvertToSale = cleanBudget > BigDecimal.ZERO && !overBudget && rows.any { it.allocatedKg > BigDecimal.ZERO && !it.hasNoPrice }
        )
    }

    // 2. AMOUNT mode:
    // - Locked items keep their frozen weight, actual amount, and locked target share
    // - Manually typed items get their exact typed ₹ share (rounded down to step)
    // - All remaining unlocked items without a typed amount auto-fill equally from the remaining budget!
    if (mode == BudgetSplitMode.AMOUNT) {
        val lockedMap = HashMap<Int, Pair<Pair<Int, BigDecimal>, Pair<BigDecimal, BigDecimal>>>()
        val manualTargets = HashMap<Int, BigDecimal>()
        val autoIndices = mutableListOf<Int>()
        var lockedActualTotal = BigDecimal.ZERO
        var lockedTargetTotal = BigDecimal.ZERO
        var manualTargetTotal = BigDecimal.ZERO

        items.forEachIndexed { idx, item ->
            if (itemHasNoPrice(item)) return@forEachIndexed
            if (item.isLocked) {
                val lv = resolveLockedValues(item)
                lockedMap[idx] = lv
                lockedActualTotal = lockedActualTotal.add(lv.second.first)
                lockedTargetTotal = lockedTargetTotal.add(lv.second.second)
            } else if (item.amountInputStr.trim().isNotEmpty()) {
                val typedAmt = (item.amountInputStr.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO)
                    .max(BigDecimal.ZERO)
                    .setScale(2, RoundingMode.HALF_UP)
                manualTargets[idx] = typedAmt
                manualTargetTotal = manualTargetTotal.add(typedAmt)
            } else {
                autoIndices.add(idx)
            }
        }

        lockedActualTotal = lockedActualTotal.setScale(2, RoundingMode.HALF_UP)
        lockedTargetTotal = lockedTargetTotal.setScale(2, RoundingMode.HALF_UP)
        manualTargetTotal = manualTargetTotal.setScale(2, RoundingMode.HALF_UP)

        val lockedExceedsBudget = cleanBudget > BigDecimal.ZERO && lockedActualTotal > cleanBudget
        val fixedTargetTotal = lockedTargetTotal.add(manualTargetTotal).setScale(2, RoundingMode.HALF_UP)
        val remainingForAuto = if (cleanBudget <= BigDecimal.ZERO || fixedTargetTotal >= cleanBudget) {
            BigDecimal.ZERO
        } else {
            cleanBudget.subtract(fixedTargetTotal).max(BigDecimal.ZERO)
        }
        val autoShares = splitEquallyToPaise(remainingForAuto, autoIndices.size)
        val autoShareByIdx = HashMap<Int, BigDecimal>()
        autoIndices.forEachIndexed { pos, idx -> autoShareByIdx[idx] = autoShares[pos] }

        val rows = items.mapIndexed { idx, item ->
            val hasNoPrice = itemHasNoPrice(item)
            when {
                hasNoPrice -> CalculatorBudgetRowResult(
                    lineId = item.lineId,
                    productId = item.productId,
                    productName = cleanDisplayProductName(item.productName),
                    bagOnly = item.bagOnly,
                    bagKg = item.bagKg,
                    ratePerKg = item.ratePerKg,
                    bagRate = item.bagRate,
                    hasNoPrice = true,
                    ratioError = null,
                    isLocked = false,
                    isAutoFilled = false,
                    targetAmount = zeroMoney,
                    allocatedBags = 0,
                    allocatedKg = zeroKg,
                    actualAmount = zeroMoney,
                    notEnoughBudgetForStep = false
                )
                lockedMap.containsKey(idx) -> {
                    val (bagsKg, amtTarget) = lockedMap[idx]!!
                    CalculatorBudgetRowResult(
                        lineId = item.lineId,
                        productId = item.productId,
                        productName = cleanDisplayProductName(item.productName),
                        bagOnly = item.bagOnly,
                        bagKg = item.bagKg,
                        ratePerKg = item.ratePerKg,
                        bagRate = item.bagRate,
                        hasNoPrice = false,
                        ratioError = null,
                        isLocked = true,
                        isAutoFilled = false,
                        targetAmount = amtTarget.second,
                        allocatedBags = bagsKg.first,
                        allocatedKg = bagsKg.second,
                        actualAmount = amtTarget.first,
                        notEnoughBudgetForStep = false
                    )
                }
                manualTargets.containsKey(idx) -> {
                    val typedAmt = manualTargets[idx]!!
                    val (bags, kgAndAmt) = if (cleanBudget <= BigDecimal.ZERO) {
                        0 to (zeroKg to zeroMoney)
                    } else {
                        allocateFromShare(item, typedAmt)
                    }
                    val notEnough = cleanBudget > BigDecimal.ZERO && typedAmt > BigDecimal.ZERO && kgAndAmt.first <= BigDecimal.ZERO
                    CalculatorBudgetRowResult(
                        lineId = item.lineId,
                        productId = item.productId,
                        productName = cleanDisplayProductName(item.productName),
                        bagOnly = item.bagOnly,
                        bagKg = item.bagKg,
                        ratePerKg = item.ratePerKg,
                        bagRate = item.bagRate,
                        hasNoPrice = false,
                        ratioError = null,
                        isLocked = false,
                        isAutoFilled = false,
                        targetAmount = typedAmt,
                        allocatedBags = bags,
                        allocatedKg = kgAndAmt.first,
                        actualAmount = kgAndAmt.second,
                        notEnoughBudgetForStep = notEnough
                    )
                }
                else -> {
                    val share = autoShareByIdx[idx] ?: zeroMoney
                    val (bags, kgAndAmt) = if (cleanBudget <= BigDecimal.ZERO || share <= BigDecimal.ZERO) {
                        0 to (zeroKg to zeroMoney)
                    } else {
                        allocateFromShare(item, share)
                    }
                    val notEnough = cleanBudget > BigDecimal.ZERO &&
                        fixedTargetTotal < cleanBudget &&
                        kgAndAmt.first <= BigDecimal.ZERO
                    CalculatorBudgetRowResult(
                        lineId = item.lineId,
                        productId = item.productId,
                        productName = cleanDisplayProductName(item.productName),
                        bagOnly = item.bagOnly,
                        bagKg = item.bagKg,
                        ratePerKg = item.ratePerKg,
                        bagRate = item.bagRate,
                        hasNoPrice = false,
                        ratioError = null,
                        isLocked = false,
                        isAutoFilled = true,
                        targetAmount = share,
                        allocatedBags = bags,
                        allocatedKg = kgAndAmt.first,
                        actualAmount = kgAndAmt.second,
                        notEnoughBudgetForStep = notEnough
                    )
                }
            }
        }

        val totalUsed = rows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.actualAmount) }.setScale(2, RoundingMode.HALF_UP)
        val totalKg = rows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.allocatedKg) }.setScale(3, RoundingMode.HALF_UP)
        val overBudget = cleanBudget > BigDecimal.ZERO && (fixedTargetTotal > cleanBudget || totalUsed > cleanBudget)
        val leftover = cleanBudget.subtract(totalUsed).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val warning = when {
            lockedExceedsBudget && manualTargetTotal.compareTo(BigDecimal.ZERO) == 0 ->
                "Locked items use ${formatBudgetInrSmart(lockedActualTotal)}, more than the ${formatBudgetInrSmart(cleanBudget)} budget."
            overBudget -> "More than the budget."
            else -> null
        }
        val minStepCostAmongAuto = rows
            .filter { !it.hasNoPrice && it.isAutoFilled }
            .map { r ->
                if (r.bagOnly) r.bagRate else r.ratePerKg.multiply(effectiveStep).setScale(2, RoundingMode.HALF_UP)
            }
            .minOrNull()
        val quietNote = when {
            cleanBudget <= BigDecimal.ZERO -> "Enter a budget"
            overBudget -> null
            leftover <= BigDecimal.ZERO -> null
            minStepCostAmongAuto != null && leftover < minStepCostAmongAuto ->
                "${formatBudgetInrPaise(leftover)} left, too small for another $stepLabel."
            else -> "${formatBudgetInrPaise(leftover)} left."
        }
        val pricedRows = rows.filter { !it.hasNoPrice }
        val lockedCount = pricedRows.count { it.isLocked }
        return CalculatorBudgetResult(
            budget = cleanBudget,
            stepKg = effectiveStep,
            stepLabel = stepLabel,
            mode = mode,
            rows = rows,
            totalWeightKg = totalKg,
            totalUsedAmount = totalUsed,
            leftoverRupees = leftover,
            lockedTotalAmount = lockedActualTotal,
            lockedCount = lockedCount,
            maxLockableCount = maxLockableCount,
            lockedExceedsBudget = lockedExceedsBudget,
            amountModeExceedsBudget = overBudget,
            weightModeExceedsBudget = false,
            hasAnyRatioError = false,
            allLocked = pricedRows.isNotEmpty() && lockedCount == pricedRows.size,
            warningMessage = warning,
            quietLeftoverNote = quietNote,
            canConvertToSale = cleanBudget > BigDecimal.ZERO && !overBudget && rows.any { it.allocatedKg > BigDecimal.ZERO && !it.hasNoPrice }
        )
    }

    // 3. EQUAL and RATIO modes (with Lock support!)
    // Frozen items keep their exact locked weight and amount regardless of budget/split changes (§6)
    val lockedResults = HashMap<Int, Triple<Int, BigDecimal, BigDecimal>>() // idx -> (bags, kg, amt)
    var lockedTotal = BigDecimal.ZERO
    val unlockedPricedIndices = mutableListOf<Int>()
    val ratioErrors = HashMap<Int, String>()
    val parsedRatios = HashMap<Int, BigDecimal>()

    items.forEachIndexed { idx, item ->
        val hasNoPrice = itemHasNoPrice(item)
        if (item.isLocked && !hasNoPrice) {
            val (bagsKg, amtTarget) = resolveLockedValues(item)
            lockedResults[idx] = Triple(bagsKg.first, bagsKg.second, amtTarget.first)
            lockedTotal = lockedTotal.add(amtTarget.first)
        } else if (!hasNoPrice) {
            unlockedPricedIndices.add(idx)
            if (mode == BudgetSplitMode.RATIO) {
                val raw = item.ratioInputStr.trim()
                if (raw.isEmpty()) {
                    parsedRatios[idx] = BigDecimal.ONE // Empty counts as 1 (§6)
                } else {
                    val v = raw.toBigDecimalOrNull()
                    if (v == null || v <= BigDecimal.ZERO) {
                        ratioErrors[idx] = "Enter more than 0"
                        parsedRatios[idx] = BigDecimal.ZERO
                    } else {
                        parsedRatios[idx] = v
                    }
                }
            }
        }
    }

    lockedTotal = lockedTotal.setScale(2, RoundingMode.HALF_UP)
    val lockedExceedsBudget = cleanBudget > BigDecimal.ZERO && lockedTotal > cleanBudget
    val unlockedBudget = if (cleanBudget <= BigDecimal.ZERO || lockedExceedsBudget) {
        BigDecimal.ZERO
    } else {
        cleanBudget.subtract(lockedTotal).max(BigDecimal.ZERO)
    }

    val totalRatioSum = if (mode == BudgetSplitMode.RATIO) {
        unlockedPricedIndices.fold(BigDecimal.ZERO) { acc, i -> acc.add(parsedRatios[i] ?: BigDecimal.ZERO) }
    } else BigDecimal.ZERO

    val rows = items.mapIndexed { idx, item ->
        val hasNoPrice = itemHasNoPrice(item)
        if (hasNoPrice) {
            CalculatorBudgetRowResult(
                lineId = item.lineId,
                productId = item.productId,
                productName = cleanDisplayProductName(item.productName),
                bagOnly = item.bagOnly,
                bagKg = item.bagKg,
                ratePerKg = item.ratePerKg,
                bagRate = item.bagRate,
                hasNoPrice = true,
                ratioError = null,
                isLocked = false,
                isAutoFilled = false,
                targetAmount = zeroMoney,
                allocatedBags = 0,
                allocatedKg = zeroKg,
                actualAmount = zeroMoney,
                notEnoughBudgetForStep = false
            )
        } else if (lockedResults.containsKey(idx)) {
            val (lBags, lKg, lAmt) = lockedResults[idx]!!
            CalculatorBudgetRowResult(
                lineId = item.lineId,
                productId = item.productId,
                productName = cleanDisplayProductName(item.productName),
                bagOnly = item.bagOnly,
                bagKg = item.bagKg,
                ratePerKg = item.ratePerKg,
                bagRate = item.bagRate,
                hasNoPrice = false,
                ratioError = null,
                isLocked = true,
                isAutoFilled = false,
                targetAmount = lAmt,
                allocatedBags = lBags,
                allocatedKg = lKg,
                actualAmount = lAmt,
                notEnoughBudgetForStep = false
            )
        } else if (cleanBudget <= BigDecimal.ZERO || lockedExceedsBudget) {
            CalculatorBudgetRowResult(
                lineId = item.lineId,
                productId = item.productId,
                productName = cleanDisplayProductName(item.productName),
                bagOnly = item.bagOnly,
                bagKg = item.bagKg,
                ratePerKg = item.ratePerKg,
                bagRate = item.bagRate,
                hasNoPrice = false,
                ratioError = ratioErrors[idx],
                isLocked = false,
                isAutoFilled = false,
                targetAmount = zeroMoney,
                allocatedBags = 0,
                allocatedKg = zeroKg,
                actualAmount = zeroMoney,
                notEnoughBudgetForStep = false
            )
        } else {
            val share = when (mode) {
                BudgetSplitMode.EQUAL -> {
                    if (unlockedPricedIndices.isNotEmpty()) {
                        unlockedBudget.divide(BigDecimal(unlockedPricedIndices.size), 8, RoundingMode.HALF_UP)
                    } else BigDecimal.ZERO
                }
                BudgetSplitMode.RATIO -> {
                    val r = parsedRatios[idx] ?: BigDecimal.ZERO
                    if (totalRatioSum > BigDecimal.ZERO && r > BigDecimal.ZERO) {
                        unlockedBudget.multiply(r).divide(totalRatioSum, 8, RoundingMode.HALF_UP)
                    } else BigDecimal.ZERO
                }
                else -> BigDecimal.ZERO
            }
            val (bags, kgAndAmt) = allocateFromShare(item, share)
            val notEnough = ratioErrors[idx] == null && kgAndAmt.first <= BigDecimal.ZERO
            CalculatorBudgetRowResult(
                lineId = item.lineId,
                productId = item.productId,
                productName = cleanDisplayProductName(item.productName),
                bagOnly = item.bagOnly,
                bagKg = item.bagKg,
                ratePerKg = item.ratePerKg,
                bagRate = item.bagRate,
                hasNoPrice = false,
                ratioError = ratioErrors[idx],
                isLocked = false,
                isAutoFilled = false,
                targetAmount = share.setScale(2, RoundingMode.HALF_UP),
                allocatedBags = bags,
                allocatedKg = kgAndAmt.first,
                actualAmount = kgAndAmt.second,
                notEnoughBudgetForStep = notEnough
            )
        }
    }

    val totalUsed = rows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.actualAmount) }.setScale(2, RoundingMode.HALF_UP)
    val totalKg = rows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.allocatedKg) }.setScale(3, RoundingMode.HALF_UP)
    val leftover = cleanBudget.subtract(totalUsed).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
    val pricedRows = rows.filter { !it.hasNoPrice }
    val lockedCount = pricedRows.count { it.isLocked }
    val allLocked = pricedRows.isNotEmpty() && lockedCount == pricedRows.size

    val warning = if (lockedExceedsBudget) {
        "Locked items use ${formatBudgetInrSmart(lockedTotal)}, more than the ${formatBudgetInrSmart(cleanBudget)} budget."
    } else null

    // Quiet leftover note (§6 & §12): e.g. "₹2.60 left, too small for another 100 g."
    val minStepCostAmongUnlocked = rows
        .filter { !it.hasNoPrice && !it.isLocked }
        .map { r ->
            if (r.bagOnly) r.bagRate else r.ratePerKg.multiply(effectiveStep).setScale(2, RoundingMode.HALF_UP)
        }
        .minOrNull()

    val quietNote = when {
        cleanBudget <= BigDecimal.ZERO -> "Enter a budget"
        lockedExceedsBudget -> null
        leftover <= BigDecimal.ZERO -> null
        allLocked -> "${formatBudgetInrPaise(leftover)} left."
        minStepCostAmongUnlocked != null && leftover < minStepCostAmongUnlocked ->
            "${formatBudgetInrPaise(leftover)} left, too small for another $stepLabel."
        else -> "${formatBudgetInrPaise(leftover)} left."
    }

    val hasValidRow = rows.any { it.allocatedKg > BigDecimal.ZERO && !it.hasNoPrice }
    val canConvert = cleanBudget > BigDecimal.ZERO &&
        !lockedExceedsBudget &&
        ratioErrors.isEmpty() &&
        hasValidRow

    return CalculatorBudgetResult(
        budget = cleanBudget,
        stepKg = effectiveStep,
        stepLabel = stepLabel,
        mode = mode,
        rows = rows,
        totalWeightKg = totalKg,
        totalUsedAmount = totalUsed,
        leftoverRupees = leftover,
        lockedTotalAmount = lockedTotal,
        lockedCount = lockedCount,
        maxLockableCount = maxLockableCount,
        lockedExceedsBudget = lockedExceedsBudget,
        amountModeExceedsBudget = false,
        weightModeExceedsBudget = false,
        hasAnyRatioError = ratioErrors.isNotEmpty(),
        allLocked = allLocked,
        warningMessage = warning,
        quietLeftoverNote = quietNote,
        canConvertToSale = canConvert
    )
}

/**
 * Pure helper for Amount & Weight edits:
 * Updates [lineId]'s typed input and guarantees that whenever there are at least 2 unlocked priced items
 * and every unlocked priced item would otherwise be manually filled, the oldest-edited OTHER unlocked
 * priced item is released back to Auto ("") so remaining budget automatically fills it.
 */
fun applyBudgetSmartEdit(
    lines: List<CalculatorLineState>,
    lineId: String,
    newValue: String,
    isWeightMode: Boolean,
    editSeq: Long,
    pricedLineIds: Set<String>
): List<CalculatorLineState> {
    val updated = lines.map { line ->
        if (line.id != lineId) {
            line
        } else if (isWeightMode) {
            line.copy(
                weightInputStr = newValue,
                weightEditedSeq = if (newValue.trim().isNotEmpty()) editSeq else 0L
            )
        } else {
            line.copy(
                amountInputStr = newValue,
                amountEditedSeq = if (newValue.trim().isNotEmpty()) editSeq else 0L
            )
        }
    }

    if (newValue.trim().isEmpty()) return updated

    val unlockedPriced = updated.filter { !it.isLocked && it.id in pricedLineIds }
    if (unlockedPriced.size < 2) return updated

    val anyAutoRemaining = unlockedPriced.any { l ->
        if (isWeightMode) l.weightInputStr.trim().isEmpty() else l.amountInputStr.trim().isEmpty()
    }
    if (anyAutoRemaining) return updated

    // All unlocked priced items are now manually filled -> release the oldest-edited OTHER unlocked item to Auto
    val oldestOther = unlockedPriced
        .filter { it.id != lineId }
        .minByOrNull { l -> if (isWeightMode) l.weightEditedSeq else l.amountEditedSeq }
        ?: return updated

    return updated.map { line ->
        if (line.id != oldestOther.id) {
            line
        } else if (isWeightMode) {
            line.copy(weightInputStr = "", weightEditedSeq = 0L)
        } else {
            line.copy(amountInputStr = "", amountEditedSeq = 0L)
        }
    }
}

/**
 * Enforces the `Total - 1` lock rule across priced items: at most `(pricedCount - 1).coerceAtLeast(0)`
 * items may remain locked at once. Excess locked items are unlocked from the end.
 */
fun enforceBudgetLockLimit(
    lines: List<CalculatorLineState>,
    pricedLineIds: Set<String>
): List<CalculatorLineState> {
    val maxLocks = (pricedLineIds.size - 1).coerceAtLeast(0)
    var keptLocked = 0
    return lines.map { line ->
        if (!line.isLocked) {
            line
        } else if (line.id !in pricedLineIds) {
            line.copy(
                isLocked = false,
                lockedWeightKg = null,
                lockedBags = null,
                lockedAmount = null,
                lockedTargetAmount = null
            )
        } else if (keptLocked < maxLocks) {
            keptLocked++
            line
        } else {
            line.copy(
                isLocked = false,
                lockedWeightKg = null,
                lockedBags = null,
                lockedAmount = null,
                lockedTargetAmount = null
            )
        }
    }
}

fun budgetModeListHeaderText(mode: BudgetSplitMode, itemCount: Int): String {
    val prefix = when (mode) {
        BudgetSplitMode.EQUAL -> "Split equally"
        BudgetSplitMode.RATIO -> "Split by ratio"
        BudgetSplitMode.AMOUNT -> "Split by amount"
        BudgetSplitMode.WEIGHT -> "Split by weight"
    }
    return "$prefix · ${formatCountPlural(itemCount, "item", "items")}"
}

/**
 * Converts Calculator Items-mode lines to [BillCartLine]s for the New Sale Bill (§8).
 */
fun convertCalculatorItemsToBillLines(
    lines: List<CalculatorLineState>,
    products: List<Product>,
    rateConfigProvider: (Product) -> RateCardDisplayConfig
): List<BillCartLine> {
    return lines.mapNotNull { line ->
        val prod = products.firstOrNull { it.id == line.productId } ?: return@mapNotNull null
        val config = rateConfigProvider(prod)
        val options = buildBillUnitOptions(prod, config)
        val unitOpt = options.firstOrNull { it.unitType == line.unitType } ?: defaultBillUnitOption(prod, config)
        val qty = (line.unitQtyStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
        if (qty <= BigDecimal.ZERO) return@mapNotNull null
        val overridePrice = line.unitPriceOverrideStr.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
        val discountVal = line.discountValueStr.toBigDecimalOrNull()?.max(BigDecimal.ZERO) ?: BigDecimal.ZERO
        val breakdown = computeLineBreakdown(
            unitOption = unitOpt,
            quantity = qty,
            overrideUnitPrice = overridePrice,
            discountMode = line.discountMode,
            discountValue = discountVal
        )
        if (breakdown.effectiveUnitPrice <= BigDecimal.ZERO) return@mapNotNull null
        BillCartLine(
            productId = prod.id,
            bagsCount = if (unitOpt.unitType == BillUnitType.BAG) qty.setScale(0, RoundingMode.HALF_UP).toInt() else 0,
            looseKgStr = if (unitOpt.unitType == BillUnitType.BAG) "" else breakdown.totalKg.stripTrailingZeros().toPlainString(),
            unitType = unitOpt.unitType,
            unitQtyStr = qty.stripTrailingZeros().toPlainString(),
            unitPriceOverrideStr = line.unitPriceOverrideStr,
            discountMode = line.discountMode,
            discountValueStr = line.discountValueStr,
            snapshotUnitRate = line.snapshotUnitRate ?: unitOpt.ratePerUnit
        )
    }
}

/**
 * Converts Calculator Budget-mode rows to [BillCartLine]s for the New Sale Bill (§8).
 * Each result row becomes a bill line in kg (or whole bags if sold only by the bag).
 */
fun convertCalculatorBudgetToBillLines(
    result: CalculatorBudgetResult,
    products: List<Product>
): List<BillCartLine> {
    return result.rows.mapNotNull { row ->
        if (row.hasNoPrice || row.allocatedKg <= BigDecimal.ZERO) return@mapNotNull null
        val prod = products.firstOrNull { it.id == row.productId } ?: return@mapNotNull null
        if (row.bagOnly && row.allocatedBags > 0) {
            val rateStr = if (row.bagRate.compareTo(prod.bagSellingPrice) != 0) {
                row.bagRate.stripTrailingZeros().toPlainString()
            } else ""
            BillCartLine(
                productId = prod.id,
                bagsCount = row.allocatedBags,
                looseKgStr = "",
                unitType = BillUnitType.BAG,
                unitQtyStr = row.allocatedBags.toString(),
                unitPriceOverrideStr = rateStr,
                snapshotUnitRate = row.bagRate
            )
        } else {
            val kgStr = row.allocatedKg.stripTrailingZeros().toPlainString()
            val rateStr = if (row.ratePerKg.compareTo(prod.per1KgPrice) != 0) {
                row.ratePerKg.stripTrailingZeros().toPlainString()
            } else ""
            BillCartLine(
                productId = prod.id,
                bagsCount = 0,
                looseKgStr = kgStr,
                unitType = BillUnitType.ONE_KG,
                unitQtyStr = kgStr,
                unitPriceOverrideStr = rateStr,
                snapshotUnitRate = row.ratePerKg,
                exactAmountPaise = row.actualAmount
            )
        }
    }
}
