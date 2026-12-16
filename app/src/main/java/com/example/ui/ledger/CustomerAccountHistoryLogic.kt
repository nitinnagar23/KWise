package com.example.ui.ledger

import com.example.model.Customer
import com.example.model.GroupedSaleBill
import com.example.model.PaymentEntry
import com.example.model.Product
import com.example.util.CurrencyUtils
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CustomerBillDisplayStatus {
    PAID_UPFRONT,
    CLEARED_LATER,
    UDHARI,
    OVERDUE,
    CANCELLED,
    RETURNED
}

data class CustomerBillHistoryItem(
    val bill: GroupedSaleBill,
    val shortBillNo: String,
    val paidUpfront: BigDecimal,
    val collectedLater: BigDecimal,
    val remainingDue: BigDecimal,
    val displayStatus: CustomerBillDisplayStatus,
    val paymentModeLabel: String,
    val monthHeader: String,
    val payerName: String = "",
    val payerAmount: BigDecimal = BigDecimal.ZERO,
    val payerSubline: String? = null
)

data class CustomerRepaymentHistoryItem(
    val payment: PaymentEntry,
    val receiptCode: String,
    val modeLabel: String,
    val appliedToLabel: String?,
    val monthHeader: String
)

data class CustomerAccountBillsSummary(
    val totalBilled: BigDecimal,
    val totalReceived: BigDecimal,
    val totalDue: BigDecimal,
    val allCount: Int,
    val udhariCount: Int,
    val paidCount: Int,
    val paidByPayersThisMonth: BigDecimal = BigDecimal.ZERO,
    val hasAnyPayerBill: Boolean = false
)

data class CustomerAccountHistorySnapshot(
    val billsDesc: List<CustomerBillHistoryItem>,
    val repaymentsDesc: List<CustomerRepaymentHistoryItem>,
    val billsSummary: CustomerAccountBillsSummary,
    val totalRepaymentsReceived: BigDecimal
)

data class MonthGroupedSection<T>(
    val monthHeader: String,
    val items: List<T>
)

/**
 * Formats a bill's raw paymentMode ("CASH", "UPI", "BANK", etc.) into a clean display label.
 */
fun formatBillPaymentModeLabel(rawMode: String): String {
    return when (rawMode.trim().uppercase(Locale.ROOT)) {
        "UPI" -> "UPI"
        "BANK", "BANK_TRANSFER", "NEFT", "IMPS" -> "Bank"
        "MIXED", "SPLIT" -> "Split"
        "UDHARI", "CREDIT" -> "Udhari"
        "CASH", "" -> "Cash"
        else -> rawMode.trim().lowercase(Locale.ROOT)
            .replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }
}

/**
 * Formats a repayment's payment mode using PaymentEntry.paymentMode first, then falling back to note tags.
 */
fun resolveRepaymentModeLabel(payment: PaymentEntry): String {
    val noteUpper = payment.note.uppercase(Locale.ROOT)
    return when {
        noteUpper.contains("[UPI]") || payment.paymentMode.equals("UPI", ignoreCase = true) -> "UPI"
        noteUpper.contains("[BANK]") || payment.paymentMode.equals("BANK", ignoreCase = true) -> "Bank"
        noteUpper.contains("[CASH]") || payment.paymentMode.equals("CASH", ignoreCase = true) -> "Cash"
        payment.paymentMode.isNotBlank() -> formatBillPaymentModeLabel(payment.paymentMode)
        else -> "Cash"
    }
}

/**
 * Formats the bill product headline for Customer Account -> Bills:
 * - Full primary product name (never repeats customer name)
 * - Clean "+ 1 item" / "+ N items" suffix when the bill has multiple line items.
 */
fun formatCustomerBillProductSummary(bill: GroupedSaleBill, primaryProduct: Product?): String {
    val baseName = primaryProduct?.feedName?.trim()?.ifBlank { "Cattle Feed" } ?: "Cattle Feed"
    val extra = bill.extraItemCount
    return when {
        extra == 1 -> "$baseName + 1 item"
        extra > 1 -> "$baseName + $extra items"
        else -> baseName
    }
}

/**
 * Formats the secondary payment line on a Customer Account bill card:
 * - Payer bills: "Paid by Sharma Dairy" or "Sharma Dairy ₹1,000 · Cash ₹450"
 * - "Paid ₹140 · ₹700 collected later" when upfront payment + later repayments exist
 * - "₹700 collected later" when bill started as full udhari and had repayments applied later
 * - "Paid ₹1,000 · Cash" when upfront payment was recorded at billing
 * - "No upfront payment · Udhari" when ₹0 paid upfront and ₹0 collected later
 */
fun formatCustomerBillPaymentCaption(item: CustomerBillHistoryItem): String {
    if (!item.payerSubline.isNullOrBlank()) {
        return item.payerSubline
    }
    val hasUpfront = item.paidUpfront > BigDecimal.ZERO
    val hasLater = item.collectedLater > BigDecimal.ZERO
    return when {
        hasUpfront && hasLater ->
            "Paid ${CurrencyUtils.formatInr(item.paidUpfront)} · ${CurrencyUtils.formatInr(item.collectedLater)} collected later"
        !hasUpfront && hasLater ->
            "${CurrencyUtils.formatInr(item.collectedLater)} collected later"
        hasUpfront ->
            "Paid ${CurrencyUtils.formatInr(item.paidUpfront)} · ${item.paymentModeLabel}"
        else ->
            "No upfront payment · Udhari"
    }
}

/**
 * Computes FIFO repayment allocation across a customer's opening udhari and credit bills.
 * Powers both:
 *  - Bills tab: exact `collectedLater`, `remainingDue`, `Cleared` vs `Udhari ₹X` pills,
 *    `All / Udhari / Paid` filter counts, and `Billed / Received / Due` (or `Due / Paid by payers`) summary strip.
 *  - Repayments tab: exact `Applied to Bill #XXXX` line per payment and month grouping.
 */
fun buildCustomerAccountHistory(
    customer: Customer,
    groupedBills: List<GroupedSaleBill>,
    payments: List<PaymentEntry>,
    billNoMap: Map<String, String>,
    isCustomerOverdue: Boolean,
    locale: Locale = Locale.getDefault(),
    customersById: Map<String, Customer> = emptyMap(),
    nowMillis: Long = System.currentTimeMillis()
): CustomerAccountHistorySnapshot {
    val monthFmt = SimpleDateFormat("MMMM yyyy", locale)
    val nowCal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
    val currentYear = nowCal.get(java.util.Calendar.YEAR)
    val currentMonth = nowCal.get(java.util.Calendar.MONTH)

    val activeBillsAsc = groupedBills
        .filter { !it.isCancelled }
        .sortedWith(compareBy<GroupedSaleBill> { it.date }.thenBy { it.id })

    val shortNoByBillId = activeBillsAsc.associate { bill ->
        val resolved = bill.billNumber.ifBlank {
            billNoMap[bill.id]
                ?: bill.id.filter { it.isDigit() }.takeLast(4).padStart(4, '0').ifBlank { "1001" }
        }
        bill.id to resolved
    }

    val billByAnySaleId = HashMap<String, GroupedSaleBill>()
    activeBillsAsc.forEach { bill ->
        billByAnySaleId[bill.id] = bill
        bill.items.forEach { sale -> billByAnySaleId[sale.id] = bill }
    }

    val remainingByBillId = linkedMapOf<String, BigDecimal>()
    val collectedLaterByBillId = linkedMapOf<String, BigDecimal>()
    activeBillsAsc.forEach { bill ->
        remainingByBillId[bill.id] = bill.udhariAmount.max(BigDecimal.ZERO)
        collectedLaterByBillId[bill.id] = BigDecimal.ZERO
    }

    val rawOpening = customer.getOpeningUdhari()
    var remainingOpeningUdhari = rawOpening.max(BigDecimal.ZERO)
    var remainingOpeningAdvance = if (rawOpening < BigDecimal.ZERO) rawOpening.abs() else BigDecimal.ZERO

    // Apply any opening advance credit (negative opening balance) FIFO across credit bills first
    if (remainingOpeningAdvance > BigDecimal.ZERO) {
        for (bill in activeBillsAsc) {
            if (remainingOpeningAdvance <= BigDecimal.ZERO) break
            val billDue = remainingByBillId[bill.id] ?: BigDecimal.ZERO
            if (billDue > BigDecimal.ZERO) {
                val applied = remainingOpeningAdvance.min(billDue)
                remainingByBillId[bill.id] = billDue.subtract(applied)
                collectedLaterByBillId[bill.id] =
                    (collectedLaterByBillId[bill.id] ?: BigDecimal.ZERO).add(applied)
                remainingOpeningAdvance = remainingOpeningAdvance.subtract(applied)
            }
        }
    }

    val activePaymentsAsc = payments
        .filter { !it.isDeleted }
        .sortedWith(compareBy<PaymentEntry> { it.date }.thenBy { it.id })

    val appliedLabelByPaymentId = HashMap<String, String?>()

    for (payment in activePaymentsAsc) {
        var remainingPayment = payment.amount.max(BigDecimal.ZERO)
        val appliedBillNos = LinkedHashSet<String>()
        var appliedToOpening = false

        // 1. Direct linkedSaleId match first (if specified)
        val directBill = payment.linkedSaleId?.let { billByAnySaleId[it] }
        if (directBill != null && remainingPayment > BigDecimal.ZERO) {
            val billDue = remainingByBillId[directBill.id] ?: BigDecimal.ZERO
            if (billDue > BigDecimal.ZERO) {
                val applied = remainingPayment.min(billDue)
                remainingByBillId[directBill.id] = billDue.subtract(applied)
                collectedLaterByBillId[directBill.id] =
                    (collectedLaterByBillId[directBill.id] ?: BigDecimal.ZERO).add(applied)
                remainingPayment = remainingPayment.subtract(applied)
                appliedBillNos.add(shortNoByBillId[directBill.id] ?: directBill.id.takeLast(4))
            }
        }

        // 2. Opening udhari (oldest obligation before bills)
        if (remainingPayment > BigDecimal.ZERO && remainingOpeningUdhari > BigDecimal.ZERO) {
            val applied = remainingPayment.min(remainingOpeningUdhari)
            remainingOpeningUdhari = remainingOpeningUdhari.subtract(applied)
            remainingPayment = remainingPayment.subtract(applied)
            appliedToOpening = true
        }

        // 3. FIFO across bills with remaining udhari (oldest bill first)
        if (remainingPayment > BigDecimal.ZERO) {
            for (bill in activeBillsAsc) {
                if (remainingPayment <= BigDecimal.ZERO) break
                val billDue = remainingByBillId[bill.id] ?: BigDecimal.ZERO
                if (billDue > BigDecimal.ZERO) {
                    val applied = remainingPayment.min(billDue)
                    remainingByBillId[bill.id] = billDue.subtract(applied)
                    collectedLaterByBillId[bill.id] =
                        (collectedLaterByBillId[bill.id] ?: BigDecimal.ZERO).add(applied)
                    remainingPayment = remainingPayment.subtract(applied)
                    appliedBillNos.add(shortNoByBillId[bill.id] ?: bill.id.takeLast(4))
                }
            }
        }

        appliedLabelByPaymentId[payment.id] = formatAppliedToLabel(
            appliedBillNos = appliedBillNos.toList(),
            appliedToOpening = appliedToOpening,
            rawNote = payment.note
        )
    }

    val billHistoryDesc = activeBillsAsc.reversed().map { bill ->
        val shortNo = shortNoByBillId[bill.id] ?: "1001"
        val paidUpfront = bill.paidAmount.max(BigDecimal.ZERO)
        val collectedLater = (collectedLaterByBillId[bill.id] ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
        val remainingDue = (remainingByBillId[bill.id] ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
        val status = when {
            bill.isCancelled -> CustomerBillDisplayStatus.CANCELLED
            remainingDue > BigDecimal.ZERO && isCustomerOverdue -> CustomerBillDisplayStatus.OVERDUE
            remainingDue > BigDecimal.ZERO -> CustomerBillDisplayStatus.UDHARI
            bill.isReturned -> CustomerBillDisplayStatus.RETURNED
            collectedLater > BigDecimal.ZERO -> CustomerBillDisplayStatus.CLEARED_LATER
            else -> CustomerBillDisplayStatus.PAID_UPFRONT
        }
        val payerName = if (bill.hasPayer) {
            customersById[bill.payerCustomerId]?.name?.takeIf { it.isNotBlank() } ?: "Payer"
        } else ""
        val payerSubline = if (bill.hasPayer) {
            com.example.ui.billing.PayerLogic.formatCustomerBillPayerSubline(
                payerName = payerName,
                totalSalePrice = bill.totalSalePrice,
                payerAmount = bill.payerAmount,
                paidAmount = bill.paidAmount,
                udhariAmount = bill.udhariAmount,
                paymentMode = bill.primarySale.paymentMode
            )
        } else null
        CustomerBillHistoryItem(
            bill = bill,
            shortBillNo = shortNo,
            paidUpfront = paidUpfront,
            collectedLater = collectedLater,
            remainingDue = remainingDue,
            displayStatus = status,
            paymentModeLabel = formatBillPaymentModeLabel(bill.primarySale.paymentMode),
            monthHeader = monthFmt.format(Date(bill.date)),
            payerName = payerName,
            payerAmount = bill.payerAmount,
            payerSubline = payerSubline
        )
    }

    val repaymentsDesc = activePaymentsAsc.reversed().map { pay ->
        val recDigits = pay.id.filter { it.isDigit() }.takeLast(3).padStart(3, '0').ifBlank { "316" }
        CustomerRepaymentHistoryItem(
            payment = pay,
            receiptCode = "R-$recDigits",
            modeLabel = resolveRepaymentModeLabel(pay),
            appliedToLabel = appliedLabelByPaymentId[pay.id],
            monthHeader = monthFmt.format(Date(pay.date))
        )
    }

    val totalBilled = billHistoryDesc.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.bill.totalSalePrice) }
    val totalReceived = billHistoryDesc.fold(BigDecimal.ZERO) { acc, item ->
        acc.add(item.paidUpfront).add(item.payerAmount.max(BigDecimal.ZERO)).add(item.collectedLater)
    }
    val totalDue = billHistoryDesc.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.remainingDue) }
    val hasAnyPayerBill = billHistoryDesc.any { it.bill.hasPayer }
    val paidByPayersThisMonth = billHistoryDesc.fold(BigDecimal.ZERO) { acc, item ->
        if (!item.bill.hasPayer) return@fold acc
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = item.bill.date }
        if (cal.get(java.util.Calendar.YEAR) == currentYear &&
            cal.get(java.util.Calendar.MONTH) == currentMonth
        ) {
            acc.add(item.payerAmount.max(BigDecimal.ZERO))
        } else acc
    }

    val udhariCount = billHistoryDesc.count { it.remainingDue > BigDecimal.ZERO }
    val paidCount = billHistoryDesc.count { it.remainingDue <= BigDecimal.ZERO }
    val totalRepaymentsReceived = repaymentsDesc.fold(BigDecimal.ZERO) { acc, item ->
        acc.add(item.payment.amount.max(BigDecimal.ZERO))
    }

    return CustomerAccountHistorySnapshot(
        billsDesc = billHistoryDesc,
        repaymentsDesc = repaymentsDesc,
        billsSummary = CustomerAccountBillsSummary(
            totalBilled = totalBilled,
            totalReceived = totalReceived,
            totalDue = totalDue,
            allCount = billHistoryDesc.size,
            udhariCount = udhariCount,
            paidCount = paidCount,
            paidByPayersThisMonth = paidByPayersThisMonth,
            hasAnyPayerBill = hasAnyPayerBill
        ),
        totalRepaymentsReceived = totalRepaymentsReceived
    )
}

/**
 * Groups an already-sorted list into month sections preserving order.
 */
fun <T> groupItemsByMonthHeader(
    items: List<T>,
    monthExtractor: (T) -> String
): List<MonthGroupedSection<T>> {
    val ordered = LinkedHashMap<String, MutableList<T>>()
    for (item in items) {
        val header = monthExtractor(item)
        ordered.getOrPut(header) { mutableListOf() }.add(item)
    }
    return ordered.entries.map { (header, list) ->
        MonthGroupedSection(monthHeader = header, items = list)
    }
}

private fun formatAppliedToLabel(
    appliedBillNos: List<String>,
    appliedToOpening: Boolean,
    rawNote: String
): String? {
    val billsText = when {
        appliedBillNos.isEmpty() -> null
        appliedBillNos.size == 1 -> "Bill #${appliedBillNos[0]}"
        appliedBillNos.size == 2 -> "Bill #${appliedBillNos[0]}, #${appliedBillNos[1]}"
        else -> "Bill #${appliedBillNos[0]} + ${appliedBillNos.size - 1} more"
    }
    return when {
        billsText != null && appliedToOpening -> "Applied to opening udhari & $billsText"
        billsText != null -> "Applied to $billsText"
        appliedToOpening -> "Applied to opening udhari"
        else -> {
            val cleanNote = rawNote
                .replace(Regex("""^\s*\[[^\]]+]\s*"""), "")
                .trim()
            if (cleanNote.isNotBlank() &&
                !cleanNote.equals("Paid at shop", ignoreCase = true) &&
                !cleanNote.equals("Cash received", ignoreCase = true)
            ) {
                cleanNote
            } else {
                "On account"
            }
        }
    }
}
