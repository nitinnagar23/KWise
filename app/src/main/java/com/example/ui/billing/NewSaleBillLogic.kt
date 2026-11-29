package com.example.ui.billing

import com.example.model.Customer
import com.example.model.Product
import com.example.ui.components.KwMoneyState
import com.example.ui.rates.RateCardDisplayConfig
import com.example.util.CurrencyUtils
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * Pure calculation and filtering logic for KhataWise New Sale Bill Guidelines v1.0.
 * Decoupled from Compose UI so all billing formulas, credit guards, Today's Rates tiles,
 * village filters, and edge-case validations can be fast unit-tested.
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
    ONLINE
}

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
    val lineTotal: BigDecimal
)

data class BillFinancialSummary(
    val itemsSubtotal: BigDecimal,
    val shippingRupees: BigDecimal,
    val billDiscountRupees: BigDecimal,
    val gstTaxRupees: BigDecimal,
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
 * Guidelines §5 & §6: Build the selling unit tiles offered by Today's Rates for [product].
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
                isLooseDecimal = false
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

/**
 * Picks the default selling unit for a product when added from Add Items (prefer Bag for bagged goods, else 1 kg).
 */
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
 * Guidelines §8: Line total = (Sale price × quantity) − item discount.
 * Percent discount is rounded to the nearest rupee on the line total.
 */
fun computeLineBreakdown(
    unitOption: BillUnitOption,
    quantity: BigDecimal,
    overrideUnitPrice: BigDecimal? = null,
    discountMode: ItemDiscountMode = ItemDiscountMode.RUPEE,
    discountValue: BigDecimal = BigDecimal.ZERO
): LineCalculationBreakdown {
    val safeQty = quantity.max(BigDecimal.ZERO)
    val effectivePrice = (overrideUnitPrice ?: unitOption.ratePerUnit).max(BigDecimal.ZERO)
    val totalKg = unitOption.kgPerUnit.multiply(safeQty)
        .setScale(CurrencyUtils.WEIGHT_SCALE, RoundingMode.HALF_UP)
    val gross = effectivePrice.multiply(safeQty)
        .setScale(0, RoundingMode.HALF_UP)
    val safeDiscountInput = discountValue.max(BigDecimal.ZERO)
    val rawDiscount = when (discountMode) {
        ItemDiscountMode.RUPEE -> safeDiscountInput.setScale(0, RoundingMode.HALF_UP)
        ItemDiscountMode.PERCENT -> gross.multiply(safeDiscountInput.min(BigDecimal("100")))
            .divide(BigDecimal("100"), 0, RoundingMode.HALF_UP)
    }
    val clampedDiscount = rawDiscount.min(gross).max(BigDecimal.ZERO)
    val lineTotal = gross.subtract(clampedDiscount).max(BigDecimal.ZERO)
    return LineCalculationBreakdown(
        unitOption = unitOption,
        quantity = safeQty,
        effectiveUnitPrice = effectivePrice,
        totalKg = totalKg,
        grossAmount = gross,
        discountRupees = clampedDiscount,
        lineTotal = lineTotal
    )
}

/**
 * Guidelines §8:
 * Bill amount = Items subtotal + shipping − bill discount (+ tax, only if GST is on)
 * Balance due = Bill amount − received (never below 0)
 * New udhari total = Customer's current balance + balance due
 */
fun computeBillSummary(
    itemsSubtotal: BigDecimal,
    shippingRupees: BigDecimal = BigDecimal.ZERO,
    billDiscountMode: ItemDiscountMode = ItemDiscountMode.RUPEE,
    billDiscountValue: BigDecimal = BigDecimal.ZERO,
    gstEnabled: Boolean = false,
    gstRatePercent: BigDecimal = BigDecimal("5"),
    receivedInput: BigDecimal = BigDecimal.ZERO,
    isWalkInCash: Boolean = false,
    customerCurrentUdhari: BigDecimal = BigDecimal.ZERO,
    customerCreditLimit: BigDecimal = BigDecimal.ZERO,
    autoBlockAtLimit: Boolean = false
): BillFinancialSummary {
    val safeSubtotal = itemsSubtotal.max(BigDecimal.ZERO).setScale(0, RoundingMode.HALF_UP)
    val safeShipping = shippingRupees.max(BigDecimal.ZERO).setScale(0, RoundingMode.HALF_UP)
    val baseBeforeDiscount = safeSubtotal.add(safeShipping)
    val safeDiscountInput = billDiscountValue.max(BigDecimal.ZERO)
    val rawBillDiscount = when (billDiscountMode) {
        ItemDiscountMode.RUPEE -> safeDiscountInput.setScale(0, RoundingMode.HALF_UP)
        ItemDiscountMode.PERCENT -> baseBeforeDiscount.multiply(safeDiscountInput.min(BigDecimal("100")))
            .divide(BigDecimal("100"), 0, RoundingMode.HALF_UP)
    }
    val clampedBillDiscount = rawBillDiscount.min(baseBeforeDiscount).max(BigDecimal.ZERO)
    val taxable = baseBeforeDiscount.subtract(clampedBillDiscount).max(BigDecimal.ZERO)
    val gstTax = if (gstEnabled && taxable > BigDecimal.ZERO) {
        taxable.multiply(gstRatePercent.max(BigDecimal.ZERO))
            .divide(BigDecimal("100"), 0, RoundingMode.HALF_UP)
    } else {
        BigDecimal.ZERO
    }
    val billAmount = taxable.add(gstTax).max(BigDecimal.ZERO)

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
        gstTaxRupees = gstTax,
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
 * Guidelines §4: Build `All · N` plus one chip per village with its count.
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
 * Guidelines §4: Filter customers by selected village chip and search across all 4 fields:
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
 * Determines customer money state for §3 & §4 (Only overdue is ruby!).
 */
fun resolveCustomerMoneyState(customer: Customer, isOverdue: Boolean): KwMoneyState = when {
    customer.totalUdhari <= BigDecimal.ZERO -> KwMoneyState.CLEAR
    isOverdue -> KwMoneyState.OVERDUE
    else -> KwMoneyState.HAS_UDHARI
}

/**
 * Guidelines §7: Format Credit Guard message patterns in terracotta.
 */
fun formatCreditGuardMessage(
    customer: Customer,
    isOverdue: Boolean,
    newUdhariTotal: BigDecimal,
    isReviewStep: Boolean
): String? {
    val hasLimit = customer.creditLimit > BigDecimal.ZERO
    val hasBalance = customer.totalUdhari > BigDecimal.ZERO
    if (!hasBalance && !hasLimit) return null

    return when {
        hasLimit && newUdhariTotal > customer.creditLimit && customer.getAutoBlockAtLimit() -> {
            "This bill is over the ${CurrencyUtils.formatInr(customer.creditLimit)} limit."
        }
        hasLimit -> {
            "Credit guard: new udhari total ${CurrencyUtils.formatInr(newUdhariTotal)} of the ${CurrencyUtils.formatInr(customer.creditLimit)} limit."
        }
        isOverdue && isReviewStep -> {
            "${customer.name} has ${CurrencyUtils.formatInr(customer.totalUdhari)} overdue. New udhari total: ${CurrencyUtils.formatInr(newUdhariTotal)}."
        }
        isOverdue -> {
            "Credit guard: this bill's due will be added to the overdue amount."
        }
        hasBalance && isReviewStep -> {
            "${customer.name} has ${CurrencyUtils.formatInr(customer.totalUdhari)} due. New udhari total: ${CurrencyUtils.formatInr(newUdhariTotal)}."
        }
        hasBalance -> {
            "Credit guard: this bill's due will be added to the existing balance (${CurrencyUtils.formatInr(customer.totalUdhari)})."
        }
        else -> null
    }
}

/**
 * Guidelines §10: Detect if the shop's Today's Rate changed after this line was added.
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
 * Guidelines §10: Save button enablement rules.
 */
fun canProceedToSaveBill(
    validLineCount: Int,
    isWalkInCash: Boolean,
    selectedCustomer: Customer?,
    hasZeroPriceLine: Boolean,
    isHardBlockedByLimit: Boolean,
    receivedExceedsBill: Boolean,
    isSaving: Boolean
): Boolean {
    if (isSaving) return false
    if (validLineCount <= 0) return false
    if (!isWalkInCash && selectedCustomer == null) return false
    if (hasZeroPriceLine) return false
    if (isHardBlockedByLimit) return false
    if (receivedExceedsBill) return false
    return true
}
