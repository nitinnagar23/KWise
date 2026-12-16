package com.example.ui.billing

import com.example.model.Customer
import com.example.model.Product
import com.example.model.SaleEntry
import com.example.ui.components.KwMoneyState
import com.example.ui.rates.RateCardDisplayConfig
import com.example.util.CurrencyUtils
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * Pure calculation, credit-guard, filtering, and data-consistency formatting logic
 * for KhataWise New Sale Bill Guidelines v2.0.
 * Decoupled from Compose UI so all formulas and edge cases are fast unit-tested.
 */

enum class BillUnitType {
    ONE_KG,
    FIVE_KG,
    BAG
}

enum class ItemDiscountMode {
    RUPEE,
    PERCENT
}

enum class BillPaymentType {
    UNPAID,
    CASH,
    ONLINE,
    PAYER
}

/**
 * Guidelines v2.0 §3 — Credit Guard severity levels.
 * Credit guard is NEVER ruby.
 */
enum class CreditGuardLevel {
    NONE,
    QUIET_INFO,  // Secondary text + info icon
    WARNING,     // Terracotta + warning icon (Save stays enabled)
    HARD_BLOCK   // Terracotta + warning icon (Save disabled + option to take more payment)
}

data class CreditGuardDisplay(
    val level: CreditGuardLevel,
    val message: String
)

data class BillUnitOption(
    val unitType: BillUnitType,
    val label: String,
    val shortUnitLabel: String,
    val kgPerUnit: BigDecimal,
    val ratePerUnit: BigDecimal,
    val isLooseDecimal: Boolean
)

data class LineCalculationBreakdown(
    val unitOption: BillUnitOption,
    val quantity: BigDecimal,
    val effectiveUnitPrice: BigDecimal,
    val totalKg: BigDecimal,
    val grossAmount: BigDecimal,
    val discountRupees: BigDecimal,
    val lineTotal: BigDecimal,
    val exactLineAmountPaise: BigDecimal = lineTotal.setScale(2, RoundingMode.HALF_UP)
)

data class BillFinancialSummary(
    val itemsSubtotal: BigDecimal,
    val shippingRupees: BigDecimal,
    val billDiscountRupees: BigDecimal,
    val billDiscountPercentApplied: BigDecimal?,
    val gstTaxRupees: BigDecimal,
    val gstInclusive: Boolean = false,
    val roundOffRupees: BigDecimal = BigDecimal.ZERO,
    val billAmount: BigDecimal,
    val receivedInput: BigDecimal,
    val effectiveReceived: BigDecimal,
    val receivedExceedsBill: Boolean,
    val balanceDue: BigDecimal,
    val newUdhariTotal: BigDecimal,
    val isOverCreditLimit: Boolean,
    val isHardBlockedByLimit: Boolean,
    val amountNeededToStayUnderLimit: BigDecimal
)

data class VillageChipCount(
    val village: String?, // null = All
    val label: String,
    val count: Int
)

/**
 * Guidelines v2.0 §8 — Reconciled preview line item ensuring line total ALWAYS matches
 * price × quantity − discount (and exposing any legacy difference as an explicit adjustment).
 */
data class PreviewLineModel(
    val saleId: String,
    val displayName: String,
    val rateLineText: String,
    val lineDiscountRupees: BigDecimal,
    val adjustmentRupees: BigDecimal,
    val lineTotalRupees: BigDecimal
)

/**
 * Guidelines v2.0 §4c & §1: Build the selling unit tiles offered by Today's Rates for [product].
 * A rate the shop does not offer is omitted.
 */
fun buildBillUnitOptions(
    product: Product,
    config: RateCardDisplayConfig = RateCardDisplayConfig(
        show1Kg = true,
        show5Kg = !product.feedName.contains("Wheat Bran", ignoreCase = true) &&
            !product.feedName.contains("Choker", ignoreCase = true),
        showBag = !product.isLooseOnly && product.kgPerBag > BigDecimal.ONE
    )
): List<BillUnitOption> {
    val options = mutableListOf<BillUnitOption>()
    val price1Kg = product.per1KgPrice.setScale(0, RoundingMode.HALF_UP)
    val price5Kg = (config.custom5KgPrice?.takeIf { it > BigDecimal.ZERO } ?: product.per5KgPrice)
        .setScale(0, RoundingMode.HALF_UP)
    val bagKg = product.safeKgPerBag
    val bagKgStr = bagKg.stripTrailingZeros().toPlainString()
    val priceBag = product.bagSellingPrice.setScale(0, RoundingMode.HALF_UP)

    if (config.show1Kg) {
        options.add(
            BillUnitOption(
                unitType = BillUnitType.ONE_KG,
                label = "1 kg",
                shortUnitLabel = "kg",
                kgPerUnit = BigDecimal.ONE,
                ratePerUnit = price1Kg,
                isLooseDecimal = true
            )
        )
    }
    if (config.show5Kg) {
        options.add(
            BillUnitOption(
                unitType = BillUnitType.FIVE_KG,
                label = "5 kg",
                shortUnitLabel = "× 5 kg",
                kgPerUnit = BigDecimal("5"),
                ratePerUnit = price5Kg,
                isLooseDecimal = true
            )
        )
    }
    if (config.showBag && !product.isLooseOnly && bagKg > BigDecimal.ONE) {
        options.add(
            BillUnitOption(
                unitType = BillUnitType.BAG,
                label = "Bag · $bagKgStr kg",
                shortUnitLabel = "bag",
                kgPerUnit = bagKg,
                ratePerUnit = priceBag,
                isLooseDecimal = false
            )
        )
    }

    if (options.isEmpty()) {
        options.add(
            BillUnitOption(
                unitType = BillUnitType.ONE_KG,
                label = "1 kg",
                shortUnitLabel = "kg",
                kgPerUnit = BigDecimal.ONE,
                ratePerUnit = price1Kg,
                isLooseDecimal = true
            )
        )
    }
    return options
}

fun defaultBillUnitOption(
    product: Product,
    config: RateCardDisplayConfig = RateCardDisplayConfig(
        show1Kg = true,
        show5Kg = true,
        showBag = !product.isLooseOnly && product.kgPerBag > BigDecimal.ONE
    )
): BillUnitOption {
    val options = buildBillUnitOptions(product, config)
    return options.firstOrNull { it.unitType == BillUnitType.BAG }
        ?: options.firstOrNull { it.unitType == BillUnitType.ONE_KG }
        ?: options.first()
}

/**
 * Guidelines v2.0 §5: Line total = (Sale price × quantity) − item discount.
 * Whole rupees only; percent discount rounded to nearest rupee.
 */
fun computeLineBreakdown(
    unitOption: BillUnitOption,
    quantity: BigDecimal,
    overrideUnitPrice: BigDecimal? = null,
    discountMode: ItemDiscountMode = ItemDiscountMode.RUPEE,
    discountValue: BigDecimal = BigDecimal.ZERO
): LineCalculationBreakdown {
    val safeQty = quantity.max(BigDecimal.ZERO)
    val effectivePrice = (overrideUnitPrice ?: unitOption.ratePerUnit)
        .max(BigDecimal.ZERO)
        .setScale(0, RoundingMode.HALF_UP)
    val totalKg = unitOption.kgPerUnit.multiply(safeQty)
        .setScale(CurrencyUtils.WEIGHT_SCALE, RoundingMode.HALF_UP)
    val exactGrossPaise = effectivePrice.multiply(safeQty).setScale(2, RoundingMode.HALF_UP)
    val gross = exactGrossPaise.setScale(0, RoundingMode.HALF_UP)
    val safeDiscountInput = discountValue.max(BigDecimal.ZERO)
    val rawDiscount = when (discountMode) {
        ItemDiscountMode.RUPEE -> safeDiscountInput.setScale(0, RoundingMode.HALF_UP)
        ItemDiscountMode.PERCENT -> gross.multiply(safeDiscountInput.min(BigDecimal("100")))
            .divide(BigDecimal("100"), 0, RoundingMode.HALF_UP)
    }
    val clampedDiscount = rawDiscount.min(gross).max(BigDecimal.ZERO)
    val lineTotal = gross.subtract(clampedDiscount).max(BigDecimal.ZERO)
    val exactLinePaise = exactGrossPaise.subtract(clampedDiscount).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
    return LineCalculationBreakdown(
        unitOption = unitOption,
        quantity = safeQty,
        effectiveUnitPrice = effectivePrice,
        totalKg = totalKg,
        grossAmount = gross,
        discountRupees = clampedDiscount,
        lineTotal = lineTotal,
        exactLineAmountPaise = exactLinePaise
    )
}

/**
 * Guidelines v2.0 §5:
 * Bill discount = entered ₹, or percent of (Items + Shipping) rounded to nearest rupee
 * Bill amount = Items + Shipping − Bill discount (+ tax, only if GST is on)
 * Balance due = Bill amount − Received (never below 0)
 * New udhari total = Customer's current balance + Balance due
 */
fun computeBillSummary(
    itemsSubtotal: BigDecimal,
    shippingRupees: BigDecimal = BigDecimal.ZERO,
    billDiscountMode: ItemDiscountMode = ItemDiscountMode.RUPEE,
    billDiscountValue: BigDecimal = BigDecimal.ZERO,
    gstEnabled: Boolean = false,
    gstRatePercent: BigDecimal = BigDecimal("5"),
    pricesIncludeGst: Boolean = false,
    receivedInput: BigDecimal = BigDecimal.ZERO,
    isWalkInCash: Boolean = false,
    customerCurrentUdhari: BigDecimal = BigDecimal.ZERO,
    customerCreditLimit: BigDecimal = BigDecimal.ZERO,
    autoBlockAtLimit: Boolean = false
): BillFinancialSummary {
    val exactSubtotalPaise = itemsSubtotal.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
    val safeSubtotal = exactSubtotalPaise.setScale(0, RoundingMode.HALF_UP)
    val safeShipping = shippingRupees.max(BigDecimal.ZERO).setScale(0, RoundingMode.HALF_UP)
    val baseBeforeDiscount = safeSubtotal.add(safeShipping)
    val safeDiscountInput = billDiscountValue.max(BigDecimal.ZERO)
    val appliedPercent = if (billDiscountMode == ItemDiscountMode.PERCENT && safeDiscountInput > BigDecimal.ZERO) {
        safeDiscountInput.min(BigDecimal("100")).stripTrailingZeros()
    } else null
    val rawBillDiscount = when (billDiscountMode) {
        ItemDiscountMode.RUPEE -> safeDiscountInput.setScale(0, RoundingMode.HALF_UP)
        ItemDiscountMode.PERCENT -> baseBeforeDiscount.multiply(safeDiscountInput.min(BigDecimal("100")))
            .divide(BigDecimal("100"), 0, RoundingMode.HALF_UP)
    }
    val clampedBillDiscount = rawBillDiscount.min(baseBeforeDiscount).max(BigDecimal.ZERO)
    val taxable = baseBeforeDiscount.subtract(clampedBillDiscount).max(BigDecimal.ZERO)
    val safeGstRate = gstRatePercent.max(BigDecimal.ZERO)
    val effectiveInclusive = gstEnabled && pricesIncludeGst
    val gstTax = if (gstEnabled && taxable > BigDecimal.ZERO && safeGstRate > BigDecimal.ZERO) {
        if (pricesIncludeGst) {
            taxable.multiply(safeGstRate)
                .divide(BigDecimal("100").add(safeGstRate), 0, RoundingMode.HALF_UP)
        } else {
            taxable.multiply(safeGstRate)
                .divide(BigDecimal("100"), 0, RoundingMode.HALF_UP)
        }
    } else {
        BigDecimal.ZERO
    }
    val billAmount = if (effectiveInclusive) {
        taxable.max(BigDecimal.ZERO)
    } else {
        taxable.add(gstTax).max(BigDecimal.ZERO)
    }
    val roundOff = safeSubtotal.setScale(2, RoundingMode.HALF_UP)
        .subtract(exactSubtotalPaise)
        .let { if (it.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else it }

    val safeReceivedInput = receivedInput.max(BigDecimal.ZERO).setScale(0, RoundingMode.HALF_UP)
    val receivedExceedsBill = !isWalkInCash && safeReceivedInput > billAmount
    val effectiveReceived = if (isWalkInCash) billAmount else safeReceivedInput.min(billAmount)
    val balanceDue = if (isWalkInCash) BigDecimal.ZERO else billAmount.subtract(effectiveReceived).max(BigDecimal.ZERO)
    val newUdhariTotal = if (isWalkInCash) BigDecimal.ZERO else customerCurrentUdhari.add(balanceDue)

    val hasLimit = !isWalkInCash && customerCreditLimit > BigDecimal.ZERO
    val isOverLimit = hasLimit && balanceDue > BigDecimal.ZERO && newUdhariTotal > customerCreditLimit
    val isHardBlocked = isOverLimit && autoBlockAtLimit
    val excessOverLimit = if (isOverLimit) newUdhariTotal.subtract(customerCreditLimit).max(BigDecimal.ZERO) else BigDecimal.ZERO
    val amountNeededToStayUnderLimit = if (isOverLimit) {
        effectiveReceived.add(excessOverLimit).min(billAmount)
    } else {
        BigDecimal.ZERO
    }

    return BillFinancialSummary(
        itemsSubtotal = safeSubtotal,
        shippingRupees = safeShipping,
        billDiscountRupees = clampedBillDiscount,
        billDiscountPercentApplied = appliedPercent,
        gstTaxRupees = gstTax,
        gstInclusive = effectiveInclusive,
        roundOffRupees = roundOff,
        billAmount = billAmount,
        receivedInput = safeReceivedInput,
        effectiveReceived = effectiveReceived,
        receivedExceedsBill = receivedExceedsBill,
        balanceDue = balanceDue,
        newUdhariTotal = newUdhariTotal,
        isOverCreditLimit = isOverLimit,
        isHardBlockedByLimit = isHardBlocked,
        amountNeededToStayUnderLimit = amountNeededToStayUnderLimit
    )
}

/**
 * Guidelines v2.0 §3 — Credit Guard Rule:
 * - Balance due is ₹0 -> NONE (no line)
 * - Over limit + Auto-block ON -> HARD_BLOCK ("This bill is over the ₹10,000 limit.")
 * - Customer has overdue amount -> WARNING ("Yogesh Nagar has ₹3,078 overdue. New udhari total: ₹4,398.")
 * - New total >= half of credit limit (or over limit with Auto-block OFF) -> WARNING
 * - No overdue & new total < half of limit -> QUIET_INFO ("New udhari total ₹150 of the ₹10,000 limit.")
 * - Clear customer with no credit limit -> NONE
 */
fun evaluateCreditGuard(
    customer: Customer?,
    isWalkInCash: Boolean,
    isOverdue: Boolean,
    balanceDue: BigDecimal,
    newUdhariTotal: BigDecimal
): CreditGuardDisplay? {
    if (isWalkInCash || customer == null || balanceDue <= BigDecimal.ZERO) return null

    val hasLimit = customer.creditLimit > BigDecimal.ZERO
    val halfLimit = if (hasLimit) {
        customer.creditLimit.divide(BigDecimal("2"), 2, RoundingMode.HALF_UP)
    } else BigDecimal.ZERO

    return when {
        hasLimit && newUdhariTotal > customer.creditLimit && customer.getAutoBlockAtLimit() -> {
            CreditGuardDisplay(
                level = CreditGuardLevel.HARD_BLOCK,
                message = "This bill is over the ${CurrencyUtils.formatInr(customer.creditLimit)} limit."
            )
        }
        isOverdue -> {
            CreditGuardDisplay(
                level = CreditGuardLevel.WARNING,
                message = "${customer.name} has ${CurrencyUtils.formatInr(customer.totalUdhari)} overdue. New udhari total: ${CurrencyUtils.formatInr(newUdhariTotal)}."
            )
        }
        hasLimit && newUdhariTotal > customer.creditLimit -> {
            CreditGuardDisplay(
                level = CreditGuardLevel.WARNING,
                message = "New udhari total ${CurrencyUtils.formatInr(newUdhariTotal)} is over the ${CurrencyUtils.formatInr(customer.creditLimit)} limit."
            )
        }
        hasLimit && newUdhariTotal >= halfLimit -> {
            CreditGuardDisplay(
                level = CreditGuardLevel.WARNING,
                message = "New udhari total ${CurrencyUtils.formatInr(newUdhariTotal)} of the ${CurrencyUtils.formatInr(customer.creditLimit)} limit."
            )
        }
        hasLimit -> {
            CreditGuardDisplay(
                level = CreditGuardLevel.QUIET_INFO,
                message = "New udhari total ${CurrencyUtils.formatInr(newUdhariTotal)} of the ${CurrencyUtils.formatInr(customer.creditLimit)} limit."
            )
        }
        customer.totalUdhari > BigDecimal.ZERO -> {
            CreditGuardDisplay(
                level = CreditGuardLevel.QUIET_INFO,
                message = "New udhari total: ${CurrencyUtils.formatInr(newUdhariTotal)}."
            )
        }
        else -> null
    }
}

/**
 * Backward-compatible wrapper kept for existing callers/tests.
 */
fun formatCreditGuardMessage(
    customer: Customer,
    isOverdue: Boolean,
    newUdhariTotal: BigDecimal,
    isReviewStep: Boolean
): String? {
    val balanceDue = newUdhariTotal.subtract(customer.totalUdhari).max(BigDecimal.ZERO)
    return evaluateCreditGuard(
        customer = customer,
        isWalkInCash = false,
        isOverdue = isOverdue,
        balanceDue = if (balanceDue > BigDecimal.ZERO) balanceDue else BigDecimal.ONE,
        newUdhariTotal = newUdhariTotal
    )?.message
}

/**
 * Guidelines v2.0 §4a: Build `All · N` plus one chip per village with its count.
 */
fun buildVillageChipCounts(customers: List<Customer>): List<VillageChipCount> {
    val active = customers.filter { !it.isDeleted }
    val chips = mutableListOf(
        VillageChipCount(village = null, label = "All · ${active.size}", count = active.size)
    )
    val grouped = active
        .map { it.village.trim() }
        .filter { it.isNotEmpty() }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.lowercase(Locale.ROOT) })

    grouped.forEach { (village, count) ->
        chips.add(VillageChipCount(village = village, label = "$village · $count", count = count))
    }
    return chips
}

/**
 * Guidelines v2.0 §4a: Filter customers by selected village chip and search across all 4 fields:
 * name, father's name, village, phone. Sorted A–Z by default.
 */
fun filterBillCustomers(
    customers: List<Customer>,
    selectedVillage: String?,
    searchQuery: String
): List<Customer> {
    val active = customers.filter { !it.isDeleted }
    val villageFiltered = if (selectedVillage.isNullOrBlank()) {
        active
    } else {
        active.filter { it.village.trim().equals(selectedVillage.trim(), ignoreCase = true) }
    }
    val q = searchQuery.trim()
    val searched = if (q.isEmpty()) {
        villageFiltered
    } else {
        villageFiltered.filter { c ->
            c.name.contains(q, ignoreCase = true) ||
                c.fatherName.contains(q, ignoreCase = true) ||
                c.village.contains(q, ignoreCase = true) ||
                c.phone.contains(q, ignoreCase = true) ||
                c.getTaggedPhones().any { it.number.contains(q, ignoreCase = true) }
        }
    }
    return searched.sortedBy { it.name.trim().lowercase(Locale.ROOT) }
}

/**
 * Determines customer money state (Only overdue is ruby!).
 */
fun resolveCustomerMoneyState(customer: Customer, isOverdue: Boolean): KwMoneyState = when {
    customer.totalUdhari <= BigDecimal.ZERO -> KwMoneyState.CLEAR
    isOverdue -> KwMoneyState.OVERDUE
    else -> KwMoneyState.HAS_UDHARI
}

/**
 * Guidelines v2.0 §8 #5 — Correct plurals ("1 item" vs "2 items", "1 customer" vs "2 customers").
 */
fun formatCountPlural(count: Int, singular: String, plural: String): String =
    if (count == 1) "1 $singular" else "$count $plural"

/**
 * Guidelines v2.0 §8 #2 — Item names are shown once; never append pack size to a name.
 */
fun cleanDisplayProductName(feedName: String?): String =
    feedName?.trim()?.takeIf { it.isNotBlank() } ?: "Cattle Feed"

/**
 * Guidelines v2.0 §8 #3 & #4 — Uniform whole-rupee per-unit rate formatting everywhere:
 * e.g. `5 kg × ₹28 per kg`, `1 bag × ₹1,390`, `2 bags × ₹1,390`, `2 × 5 kg × ₹210`.
 */
fun formatUniformRateLine(
    unitType: BillUnitType,
    quantity: BigDecimal,
    unitPrice: BigDecimal
): String {
    val qtyClean = quantity.stripTrailingZeros().toPlainString()
    val priceText = CurrencyUtils.formatInr(unitPrice, includeDecimals = false)
    return when (unitType) {
        BillUnitType.BAG -> {
            val qtyInt = quantity.setScale(0, RoundingMode.HALF_UP).toInt()
            val bagWord = if (qtyInt == 1) "1 bag" else "$qtyInt bags"
            "$bagWord × $priceText"
        }
        BillUnitType.FIVE_KG -> {
            val totalKg = quantity.multiply(BigDecimal("5")).stripTrailingZeros().toPlainString()
            val perKg = unitPrice.divide(BigDecimal("5"), 0, RoundingMode.HALF_UP)
            "$totalKg kg × ${CurrencyUtils.formatInr(perKg, false)} per kg"
        }
        BillUnitType.ONE_KG -> {
            "$qtyClean kg × $priceText per kg"
        }
    }
}

/**
 * Guidelines v2.0 §8 #1 — Reconciles a persisted SaleEntry for Screen 2 (Bill Preview) so that
 * `price × quantity − discount` ALWAYS equals the shown line total (or surfaces any legacy
 * discrepancy as a visible `adjustmentRupees` row so numbers never silently mismatch).
 */
fun reconcileSaleLineForPreview(
    sale: SaleEntry,
    product: Product?,
    metaLine: StoredBillLineMeta?,
    billLevelAdjustmentOnThisLine: BigDecimal = BigDecimal.ZERO
): PreviewLineModel {
    val displayName = cleanDisplayProductName(product?.feedName)

    if (metaLine != null && metaLine.quantity > BigDecimal.ZERO) {
        val unitType = runCatching { BillUnitType.valueOf(metaLine.unitType) }.getOrDefault(BillUnitType.ONE_KG)
        val gross = metaLine.unitPrice.multiply(metaLine.quantity).setScale(0, RoundingMode.HALF_UP)
        val expected = gross.subtract(metaLine.lineDiscount).max(BigDecimal.ZERO)
        val rawActual = metaLine.lineTotal.setScale(0, RoundingMode.HALF_UP)
        val saleWithoutBillAdj = sale.totalSalePrice.subtract(billLevelAdjustmentOnThisLine)
            .max(BigDecimal.ZERO)
            .setScale(0, RoundingMode.HALF_UP)
        // If metaLine.lineTotal accidentally included bill-level adjustment or stale price while
        // unitPrice × quantity − discount matches the net sale line (or differs from rawActual),
        // reconcile so rate × qty − discount ALWAYS equals the displayed lineTotalRupees (§9.7).
        val reconciledUnitPrice = if (rawActual.compareTo(expected) != 0 &&
            saleWithoutBillAdj.compareTo(expected) != 0 &&
            metaLine.lineDiscount.compareTo(BigDecimal.ZERO) == 0 &&
            metaLine.quantity.compareTo(BigDecimal.ZERO) > 0
        ) {
            rawActual.divide(metaLine.quantity, 0, RoundingMode.HALF_UP)
        } else {
            metaLine.unitPrice.setScale(0, RoundingMode.HALF_UP)
        }
        val reconciledGross = reconciledUnitPrice.multiply(metaLine.quantity).setScale(0, RoundingMode.HALF_UP)
        val reconciledLineTotal = reconciledGross.subtract(metaLine.lineDiscount).max(BigDecimal.ZERO)
        val diff = if (saleWithoutBillAdj.compareTo(reconciledLineTotal) == 0) {
            BigDecimal.ZERO
        } else {
            rawActual.subtract(reconciledLineTotal)
        }
        val rateText = formatUniformRateLine(unitType, metaLine.quantity, reconciledUnitPrice)
        return PreviewLineModel(
            saleId = sale.id,
            displayName = displayName,
            rateLineText = rateText,
            lineDiscountRupees = metaLine.lineDiscount.setScale(0, RoundingMode.HALF_UP),
            adjustmentRupees = diff,
            lineTotalRupees = reconciledLineTotal
        )
    }

    // Legacy SaleEntry without BillExtraMetaStore snapshot: subtract any known bill-level adjustment
    val rawLineTotal = sale.totalSalePrice.subtract(billLevelAdjustmentOnThisLine)
        .max(BigDecimal.ZERO)
        .setScale(0, RoundingMode.HALF_UP)

    val isExactBags = product != null &&
        !product.isLooseOnly &&
        product.kgPerBag > BigDecimal.ZERO &&
        sale.quantityKg >= product.kgPerBag &&
        sale.quantityKg.remainder(product.kgPerBag).compareTo(BigDecimal.ZERO) == 0

    return if (isExactBags && product != null) {
        val bags = sale.quantityKg.divide(product.kgPerBag, 0, RoundingMode.DOWN)
        val derivedBagPrice = if (bags > BigDecimal.ZERO) {
            rawLineTotal.divide(bags, 0, RoundingMode.HALF_UP)
        } else {
            sale.pricePerKgAtSale.multiply(product.kgPerBag).setScale(0, RoundingMode.HALF_UP)
        }
        val expected = derivedBagPrice.multiply(bags).setScale(0, RoundingMode.HALF_UP)
        val diff = rawLineTotal.subtract(expected)
        PreviewLineModel(
            saleId = sale.id,
            displayName = displayName,
            rateLineText = formatUniformRateLine(BillUnitType.BAG, bags, derivedBagPrice),
            lineDiscountRupees = BigDecimal.ZERO,
            adjustmentRupees = diff,
            lineTotalRupees = rawLineTotal
        )
    } else {
        val derivedKgPrice = if (sale.quantityKg > BigDecimal.ZERO) {
            rawLineTotal.divide(sale.quantityKg, 0, RoundingMode.HALF_UP)
        } else {
            sale.pricePerKgAtSale.setScale(0, RoundingMode.HALF_UP)
        }
        val expected = derivedKgPrice.multiply(sale.quantityKg).setScale(0, RoundingMode.HALF_UP)
        val diff = rawLineTotal.subtract(expected)
        PreviewLineModel(
            saleId = sale.id,
            displayName = displayName,
            rateLineText = formatUniformRateLine(BillUnitType.ONE_KG, sale.quantityKg, derivedKgPrice),
            lineDiscountRupees = BigDecimal.ZERO,
            adjustmentRupees = diff,
            lineTotalRupees = rawLineTotal
        )
    }
}

fun formatPaymentMethodDisplay(paymentMode: String, paidAmount: BigDecimal): String {
    if (paidAmount <= BigDecimal.ZERO) return "Unpaid"
    return when (paymentMode.trim().uppercase(Locale.ROOT)) {
        "UPI", "ONLINE", "BANK" -> "Online"
        "UDHARI", "UNPAID" -> "Unpaid"
        else -> "Cash"
    }
}

fun formatBillSavedBanner(
    customerName: String,
    isWalkInCash: Boolean,
    udhariDue: BigDecimal,
    payerName: String = "",
    payerAmount: BigDecimal = BigDecimal.ZERO
): String {
    if (payerAmount > BigDecimal.ZERO && payerName.isNotBlank()) {
        return if (udhariDue > BigDecimal.ZERO) {
            "Bill saved · ${payerName.trim()} ${CurrencyUtils.formatInr(payerAmount, false)} · ${CurrencyUtils.formatInr(udhariDue, false)} to ${customerName.trim()}'s udhari"
        } else {
            "Bill saved · Paid by ${payerName.trim()}"
        }
    }
    return if (isWalkInCash || udhariDue <= BigDecimal.ZERO) {
        "Bill saved · Paid in full"
    } else {
        "Bill saved · ${CurrencyUtils.formatInr(udhariDue)} added to ${customerName.trim()}'s udhari"
    }
}

/**
 * Guidelines v2.0 §10: Detect if the shop's Today's Rate changed after this line was added.
 */
fun hasLineRateChangedSinceAdded(
    line: BillCartLine,
    liveProduct: Product,
    liveConfig: RateCardDisplayConfig
): Boolean {
    val snapshot = line.snapshotUnitRate ?: return false
    if (line.unitPriceOverrideStr.isNotBlank()) return false
    val options = buildBillUnitOptions(liveProduct, liveConfig)
    val currentRate = options.firstOrNull { it.unitType == line.unitType }?.ratePerUnit
        ?: defaultBillUnitOption(liveProduct, liveConfig).ratePerUnit
    return currentRate.compareTo(snapshot) != 0
}

/**
 * Guidelines v2.0 §10: Save button enablement rules.
 * Note: per §10, if Received > Bill amount, terracotta note is shown and Save stays enabled until corrected.
 * In Payer mode (§2.2): Save is disabled until a valid payer is chosen and payer + customer == bill total.
 */
fun canProceedToSaveBill(
    validLineCount: Int,
    isWalkInCash: Boolean,
    selectedCustomer: Customer?,
    hasZeroPriceLine: Boolean,
    isHardBlockedByLimit: Boolean,
    receivedExceedsBill: Boolean = false,
    isSaving: Boolean,
    isPayerMode: Boolean = false,
    isPayerSplitValid: Boolean = true
): Boolean {
    if (isSaving) return false
    if (validLineCount <= 0) return false
    if (!isWalkInCash && selectedCustomer == null) return false
    if (hasZeroPriceLine) return false
    if (isHardBlockedByLimit) return false
    if (isPayerMode && (isWalkInCash || !isPayerSplitValid)) return false
    return true
}
