package com.example.purchases

import com.example.model.Product
import com.example.model.PurchaseInvoice
import com.example.model.SupplierPayment
import com.example.util.CurrencyUtils
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class PurchasePaymentMode {
    UNPAID,
    CASH,
    UPI,
    BANK
}

data class OtherChargeDraft(
    val id: String,
    val name: String = "",
    val amountInput: String = ""
)

data class PurchaseBillTotals(
    val itemsSubtotal: BigDecimal,
    val loadCharge: BigDecimal,
    val unloadCharge: BigDecimal,
    val otherChargesTotal: BigDecimal,
    val chargesTotal: BigDecimal,
    val billTotal: BigDecimal,
    val paidNow: BigDecimal,
    val addedToKhata: BigDecimal,
    val paymentMode: PurchasePaymentMode
)

data class SupplierBillAllocation(
    val invoiceId: String,
    val invoiceNumber: String,
    val billDateMillis: Long,
    val dueDateMillis: Long,
    val unpaidBefore: BigDecimal,
    val allocatedAmount: BigDecimal,
    val remainingAfter: BigDecimal
)

data class SupplierDueInfo(
    val wholesalerName: String,
    val balanceSigned: BigDecimal,
    val amountOwed: BigDecimal,
    val advanceAmount: BigDecimal,
    val nextDueMillis: Long?,
    val isOverdue: Boolean,
    val overdueDays: Int,
    val dueStatusLabel: String
)

data class PaySupplierOutcome(
    val enteredAmount: BigDecimal,
    val stillOwed: BigDecimal,
    val advanceAmount: BigDecimal,
    val isClear: Boolean,
    val isAdvance: Boolean
)

data class SupplierDeleteEligibility(
    val canDelete: Boolean,
    val reason: String?
)

/**
 * Pure domain logic for the KhataWise Suppliers tab (Guidelines v1.0 §2–§12).
 * Zero Android framework dependencies so all rules can be tested fast on the JVM.
 */
object SuppliersLogic {

    const val DAY_MS: Long = 24L * 60L * 60L * 1000L

    private val GSTIN_REGEX = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$")

    private val BILINGUAL_ITEM_SYNONYMS: List<Pair<String, String>> = listOf(
        "bajra" to "बाजरा",
        "makka" to "मक्का",
        "maize" to "मक्का",
        "chana" to "चना",
        "gram" to "चना",
        "churi" to "चूरी",
        "khal" to "खल",
        "mustard" to "सरसों",
        "sarson" to "सरसों",
        "chokar" to "चोकर",
        "bran" to "चोकर",
        "wheat" to "गेहूं",
        "gehun" to "गेहूं",
        "binola" to "बिनौला",
        "cotton" to "बिनौला",
        "daliya" to "दलिया",
        "pashu" to "पशु",
        "feed" to "आहार",
        "aahar" to "आहार",
        "jowar" to "ज्वार",
        "gwar" to "ग्वार",
        "guar" to "ग्वार",
        "kapas" to "कपास",
        "barley" to "जौ",
        "jau" to "जौ",
        "oilcake" to "खली",
        "khali" to "खली",
        "mineral" to "मिनरल",
        "salt" to "नमक",
        "namak" to "नमक",
        "gur" to "गुड़",
        "jaggery" to "गुड़"
    )

    fun formatCountPlural(count: Int, singular: String, plural: String): String {
        return "$count ${if (count == 1) singular else plural}"
    }

    fun formatCreditPeriodLabel(creditPeriodDays: Int): String {
        return if (creditPeriodDays <= 0) "Cash only" else "$creditPeriodDays days credit"
    }

    fun formatSupplierListMetaLine(city: String, creditPeriodDays: Int): String {
        val cleanCity = city.trim()
        val credit = formatCreditPeriodLabel(creditPeriodDays)
        return if (cleanCity.isNotEmpty()) "$cleanCity · $credit" else credit
    }

    fun computeBillDueDateMillis(billDateMillis: Long, creditPeriodDays: Int): Long {
        val safeDays = creditPeriodDays.coerceAtLeast(0)
        return billDateMillis + safeDays * DAY_MS
    }

    /**
     * Settles supplier payments FIFO (oldest-first) across opening balance and invoices.
     * Returns a map of invoiceId -> remaining unpaid amount (only invoices with > 0 remaining).
     * Follows §10:
     * - Oldest-first payment settles the bill with the earliest date first.
     * - A part-paid bill stays at the top of the list.
     */
    fun computeUnpaidInvoiceBalances(
        openingBalance: BigDecimal,
        invoices: List<PurchaseInvoice>,
        payments: List<SupplierPayment>
    ): LinkedHashMap<String, BigDecimal> {
        val activeInvoices = invoices
            .filter { !it.isDeleted }
            .sortedWith(compareBy<PurchaseInvoice> { it.date }.thenBy { it.createdAt }.thenBy { it.id })

        var remainingPayments = payments
            .filter { !it.isDeleted && it.amount > BigDecimal.ZERO }
            .fold(BigDecimal.ZERO) { acc, p -> acc.add(p.amount) }

        val safeOpening = openingBalance.max(BigDecimal.ZERO)
        if (safeOpening > BigDecimal.ZERO && remainingPayments > BigDecimal.ZERO) {
            val appliedToOpening = remainingPayments.min(safeOpening)
            remainingPayments = remainingPayments.subtract(appliedToOpening).max(BigDecimal.ZERO)
        }

        val unpaidById = LinkedHashMap<String, BigDecimal>()
        for (inv in activeInvoices) {
            val billBalance = inv.totalInvoiceCost.subtract(inv.paidAmount).max(BigDecimal.ZERO)
            if (billBalance <= BigDecimal.ZERO) continue
            val applied = if (remainingPayments > BigDecimal.ZERO) {
                remainingPayments.min(billBalance)
            } else {
                BigDecimal.ZERO
            }
            remainingPayments = remainingPayments.subtract(applied).max(BigDecimal.ZERO)
            val remaining = billBalance.subtract(applied).max(BigDecimal.ZERO)
            if (remaining > BigDecimal.ZERO) {
                unpaidById[inv.id] = remaining
            }
        }
        return unpaidById
    }

    fun computeSupplierDueInfo(
        wholesalerName: String,
        openingBalance: BigDecimal,
        invoices: List<PurchaseInvoice>,
        payments: List<SupplierPayment>,
        creditPeriodDays: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): SupplierDueInfo {
        val activeInvoices = invoices.filter { !it.isDeleted }
        val activePayments = payments.filter { !it.isDeleted }

        val totalBills = activeInvoices.fold(BigDecimal.ZERO) { acc, inv -> acc.add(inv.totalInvoiceCost) }
        val paidOnBills = activeInvoices.fold(BigDecimal.ZERO) { acc, inv -> acc.add(inv.paidAmount) }
        val directPayments = activePayments.fold(BigDecimal.ZERO) { acc, p -> acc.add(p.amount) }

        val balanceSigned = openingBalance.max(BigDecimal.ZERO)
            .add(totalBills)
            .subtract(paidOnBills)
            .subtract(directPayments)

        val amountOwed = balanceSigned.max(BigDecimal.ZERO)
        val advanceAmount = if (balanceSigned < BigDecimal.ZERO) balanceSigned.abs() else BigDecimal.ZERO

        if (amountOwed <= BigDecimal.ZERO) {
            return SupplierDueInfo(
                wholesalerName = wholesalerName,
                balanceSigned = balanceSigned,
                amountOwed = BigDecimal.ZERO,
                advanceAmount = advanceAmount,
                nextDueMillis = null,
                isOverdue = false,
                overdueDays = 0,
                dueStatusLabel = if (advanceAmount > BigDecimal.ZERO) {
                    "Advance ${CurrencyUtils.formatInr(advanceAmount)}"
                } else {
                    "Clear"
                }
            )
        }

        val unpaidMap = computeUnpaidInvoiceBalances(openingBalance, activeInvoices, activePayments)
        val earliestUnpaidDueMillis = activeInvoices
            .filter { (unpaidMap[it.id] ?: BigDecimal.ZERO) > BigDecimal.ZERO }
            .minOfOrNull { computeBillDueDateMillis(it.date, creditPeriodDays) }

        if (earliestUnpaidDueMillis == null) {
            return SupplierDueInfo(
                wholesalerName = wholesalerName,
                balanceSigned = balanceSigned,
                amountOwed = amountOwed,
                advanceAmount = BigDecimal.ZERO,
                nextDueMillis = null,
                isOverdue = false,
                overdueDays = 0,
                dueStatusLabel = "Opening balance"
            )
        }

        val todayStart = startOfDayMillis(nowMillis)
        val dueStart = startOfDayMillis(earliestUnpaidDueMillis)
        val diffDays = com.example.util.ShopAnalytics.calendarDaysBetween(dueStart, todayStart)
        val isOverdue = diffDays > 0
        val dueLabel = when {
            isOverdue -> "Overdue ${formatCountPlural(diffDays, "day", "days")}"
            diffDays == 0 -> "Due today"
            else -> "Due ${formatShortDayMonth(earliestUnpaidDueMillis)}"
        }

        return SupplierDueInfo(
            wholesalerName = wholesalerName,
            balanceSigned = balanceSigned,
            amountOwed = amountOwed,
            advanceAmount = BigDecimal.ZERO,
            nextDueMillis = earliestUnpaidDueMillis,
            isOverdue = isOverdue,
            overdueDays = diffDays.coerceAtLeast(0),
            dueStatusLabel = dueLabel
        )
    }

    /**
     * Guidelines §3:
     * Up to 3 suppliers with nearest due dates. Overdue suppliers sort to the top (most overdue first),
     * followed by earliest upcoming due date. Hidden when nothing is owed.
     */
    fun sortDueSoonSuppliers(
        dueInfos: List<SupplierDueInfo>,
        limit: Int = 3
    ): List<SupplierDueInfo> {
        return dueInfos
            .filter { it.amountOwed > BigDecimal.ZERO }
            .sortedWith(
                compareByDescending<SupplierDueInfo> { it.isOverdue }
                    .thenByDescending { it.overdueDays }
                    .thenBy { it.nextDueMillis ?: Long.MAX_VALUE }
                    .thenByDescending { it.amountOwed }
            )
            .take(limit)
    }

    fun allocateOldestFirst(
        unpaidBills: List<Pair<PurchaseInvoice, BigDecimal>>,
        amountToPay: BigDecimal,
        creditPeriodDays: Int
    ): List<SupplierBillAllocation> {
        val sorted = unpaidBills
            .filter { it.second > BigDecimal.ZERO }
            .sortedWith(compareBy<Pair<PurchaseInvoice, BigDecimal>> { it.first.date }.thenBy { it.first.id })

        var remaining = amountToPay.max(BigDecimal.ZERO)
        return sorted.map { (inv, unpaid) ->
            val alloc = if (remaining > BigDecimal.ZERO) remaining.min(unpaid) else BigDecimal.ZERO
            remaining = remaining.subtract(alloc).max(BigDecimal.ZERO)
            SupplierBillAllocation(
                invoiceId = inv.id,
                invoiceNumber = inv.invoiceNumber,
                billDateMillis = inv.date,
                dueDateMillis = computeBillDueDateMillis(inv.date, creditPeriodDays),
                unpaidBefore = unpaid,
                allocatedAmount = alloc,
                remainingAfter = unpaid.subtract(alloc).max(BigDecimal.ZERO)
            )
        }
    }

    fun allocateChosenBills(
        unpaidBills: List<Pair<PurchaseInvoice, BigDecimal>>,
        chosenAmountsByInvoiceId: Map<String, BigDecimal>,
        creditPeriodDays: Int
    ): List<SupplierBillAllocation> {
        val sorted = unpaidBills
            .filter { it.second > BigDecimal.ZERO }
            .sortedWith(compareBy<Pair<PurchaseInvoice, BigDecimal>> { it.first.date }.thenBy { it.first.id })

        return sorted.map { (inv, unpaid) ->
            val rawChosen = chosenAmountsByInvoiceId[inv.id]?.max(BigDecimal.ZERO) ?: BigDecimal.ZERO
            val alloc = rawChosen.min(unpaid)
            SupplierBillAllocation(
                invoiceId = inv.id,
                invoiceNumber = inv.invoiceNumber,
                billDateMillis = inv.date,
                dueDateMillis = computeBillDueDateMillis(inv.date, creditPeriodDays),
                unpaidBefore = unpaid,
                allocatedAmount = alloc,
                remainingAfter = unpaid.subtract(alloc).max(BigDecimal.ZERO)
            )
        }
    }

    /**
     * Guidelines §5:
     * - Bill total = items + all charges
     * - Unpaid hides and zeroes Paid now
     * - Paid now cannot exceed bill total
     */
    fun computePurchaseBillTotals(
        itemsSubtotal: BigDecimal,
        loadCharge: BigDecimal,
        unloadCharge: BigDecimal,
        otherCharges: List<BigDecimal>,
        rawPaidNow: BigDecimal,
        paymentMode: PurchasePaymentMode
    ): PurchaseBillTotals {
        val safeItems = itemsSubtotal.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val safeLoad = loadCharge.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val safeUnload = unloadCharge.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val safeOther = otherCharges.fold(BigDecimal.ZERO) { acc, c ->
            acc.add(c.max(BigDecimal.ZERO))
        }.setScale(2, RoundingMode.HALF_UP)

        val chargesTotal = safeLoad.add(safeUnload).add(safeOther).setScale(2, RoundingMode.HALF_UP)
        val billTotal = safeItems.add(chargesTotal).setScale(2, RoundingMode.HALF_UP)

        val paidNow = when (paymentMode) {
            PurchasePaymentMode.UNPAID -> BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            else -> rawPaidNow.max(BigDecimal.ZERO).min(billTotal).setScale(2, RoundingMode.HALF_UP)
        }
        val addedToKhata = billTotal.subtract(paidNow).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)

        return PurchaseBillTotals(
            itemsSubtotal = safeItems,
            loadCharge = safeLoad,
            unloadCharge = safeUnload,
            otherChargesTotal = safeOther,
            chargesTotal = chargesTotal,
            billTotal = billTotal,
            paidNow = paidNow,
            addedToKhata = addedToKhata,
            paymentMode = paymentMode
        )
    }

    /**
     * Guidelines §8 & §10:
     * If paying more than owed, excess is saved as an advance (on-account).
     */
    fun computePaySupplierOutcome(
        currentOwed: BigDecimal,
        enteredAmount: BigDecimal
    ): PaySupplierOutcome {
        val safeOwed = currentOwed.max(BigDecimal.ZERO)
        val safeEntered = enteredAmount.max(BigDecimal.ZERO)
        return when {
            safeEntered > safeOwed -> PaySupplierOutcome(
                enteredAmount = safeEntered,
                stillOwed = BigDecimal.ZERO,
                advanceAmount = safeEntered.subtract(safeOwed),
                isClear = false,
                isAdvance = true
            )
            safeEntered.compareTo(safeOwed) == 0 -> PaySupplierOutcome(
                enteredAmount = safeEntered,
                stillOwed = BigDecimal.ZERO,
                advanceAmount = BigDecimal.ZERO,
                isClear = true,
                isAdvance = false
            )
            else -> PaySupplierOutcome(
                enteredAmount = safeEntered,
                stillOwed = safeOwed.subtract(safeEntered),
                advanceAmount = BigDecimal.ZERO,
                isClear = false,
                isAdvance = false
            )
        }
    }

    /**
     * Guidelines §9: Validate 15-character Indian GSTIN only when something is entered.
     */
    fun validateGstin(raw: String): Boolean {
        val cleaned = raw.trim().uppercase(Locale.ROOT)
        if (cleaned.isEmpty()) return true
        return cleaned.length == 15 && GSTIN_REGEX.matches(cleaned)
    }

    /**
     * Guidelines §10: A supplier who has bills or a non-zero balance cannot be deleted.
     */
    fun canDeleteSupplier(
        invoiceCount: Int,
        balanceSigned: BigDecimal
    ): SupplierDeleteEligibility {
        if (invoiceCount > 0) {
            return SupplierDeleteEligibility(
                canDelete = false,
                reason = "Can't delete a supplier who has purchase bills. Turn off Active supplier instead."
            )
        }
        if (balanceSigned.compareTo(BigDecimal.ZERO) != 0) {
            return SupplierDeleteEligibility(
                canDelete = false,
                reason = "Can't delete while a balance remains. Settle it first or turn off Active supplier."
            )
        }
        return SupplierDeleteEligibility(canDelete = true, reason = null)
    }

    /**
     * Guidelines §7.2:
     * - Matches both English and Hindi item names (including transliterations like "bajra" ↔ "बाजरा")
     * - If the supplier has an "Items supplied" list, shows those items first.
     */
    fun filterAndSortItemsForPicker(
        products: List<Product>,
        suppliedItemNames: List<String>,
        query: String
    ): List<Product> {
        val active = products.filter { !it.isDeleted }
        val q = query.trim().lowercase(Locale.ROOT)
        val filtered = if (q.isEmpty()) {
            active
        } else {
            val expandedQueries = buildSet {
                add(q)
                BILINGUAL_ITEM_SYNONYMS.forEach { (en, hi) ->
                    if (q.contains(en) || en.contains(q)) add(hi)
                    if (q.contains(hi) || hi.contains(q)) add(en)
                }
            }
            active.filter { prod ->
                val nameLower = prod.feedName.lowercase(Locale.ROOT)
                expandedQueries.any { token -> nameLower.contains(token) }
            }
        }

        val suppliedKeys = suppliedItemNames
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }

        return filtered.sortedWith(
            compareByDescending<Product> { prod ->
                val prodLower = prod.feedName.trim().lowercase(Locale.ROOT)
                suppliedKeys.any { sup ->
                    prodLower == sup || prodLower.contains(sup) || sup.contains(prodLower)
                }
            }.thenBy { it.feedName.trim().lowercase(Locale.ROOT) }
        )
    }

    fun hasDuplicateProductName(
        products: List<Product>,
        candidateName: String
    ): Boolean {
        val target = candidateName.trim().lowercase(Locale.ROOT)
        if (target.isEmpty()) return false
        return products.any { !it.isDeleted && it.feedName.trim().lowercase(Locale.ROOT) == target }
    }

    /**
     * Guidelines §8:
     * Chips: Full ₹x + up to two recent payment amounts (falling back to ₹10,000 and ₹5,000).
     */
    fun buildQuickPayAmounts(
        owedAmount: BigDecimal,
        recentPaymentAmounts: List<BigDecimal>
    ): List<Pair<String, BigDecimal>> {
        val result = mutableListOf<Pair<String, BigDecimal>>()
        val seen = mutableSetOf<BigDecimal>()

        if (owedAmount > BigDecimal.ZERO) {
            val normalizedOwed = owedAmount.stripTrailingZeros()
            result.add("Full ${CurrencyUtils.formatInr(owedAmount)}" to owedAmount)
            seen.add(normalizedOwed)
        }

        val candidates = mutableListOf<BigDecimal>()
        recentPaymentAmounts
            .filter { it > BigDecimal.ZERO }
            .forEach { candidates.add(it) }
        candidates.add(BigDecimal("10000"))
        candidates.add(BigDecimal("5000"))

        var extraCount = 0
        for (amt in candidates) {
            if (extraCount >= 2) break
            val norm = amt.stripTrailingZeros()
            if (seen.add(norm)) {
                result.add(CurrencyUtils.formatInr(amt) to amt)
                extraCount++
            }
        }
        return result
    }

    /**
     * Guidelines §10:
     * Deleting a purchase bill removes the stock it added. Returns true if any item's
     * current stock is lower than the invoice's purchased kg (meaning part of it was already sold).
     */
    fun hasSoldStockConflict(
        invoice: PurchaseInvoice,
        productsById: Map<String, Product>
    ): Boolean {
        val requiredByProd = mutableMapOf<String, BigDecimal>()
        for (item in invoice.getItems()) {
            if (item.totalKg > BigDecimal.ZERO) {
                requiredByProd[item.productId] =
                    (requiredByProd[item.productId] ?: BigDecimal.ZERO).add(item.totalKg)
            }
        }
        return requiredByProd.any { (prodId, reqKg) ->
            val currentStock = productsById[prodId]?.currentStockKg ?: return@any false
            currentStock < reqKg
        }
    }

    fun buildPurchaseChargesNote(
        paymentMode: PurchasePaymentMode,
        otherCharges: List<OtherChargeDraft>
    ): String {
        val parts = mutableListOf<String>()
        val modeLabel = when (paymentMode) {
            PurchasePaymentMode.UNPAID -> "Unpaid"
            PurchasePaymentMode.CASH -> "Paid via Cash"
            PurchasePaymentMode.UPI -> "Paid via UPI"
            PurchasePaymentMode.BANK -> "Paid via Bank"
        }
        parts.add(modeLabel)
        val namedCharges = otherCharges.mapNotNull { draft ->
            val amt = draft.amountInput.trim().replace(",", "").toBigDecimalOrNull() ?: BigDecimal.ZERO
            if (amt > BigDecimal.ZERO) {
                val label = draft.name.trim().ifBlank { "Delivery" }
                "$label ${CurrencyUtils.formatInr(amt)}"
            } else null
        }
        if (namedCharges.isNotEmpty()) {
            parts.add("Other charges: ${namedCharges.joinToString(", ")}")
        }
        return parts.joinToString(" · ")
    }

    fun startOfDayMillis(timeMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun formatShortDayMonth(timeMillis: Long): String {
        return SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(timeMillis))
    }
}
