package com.example.ui.ledger

import com.example.model.Customer
import com.example.model.GroupedSaleBill
import com.example.model.PaymentEntry
import com.example.model.Product
import com.example.util.CurrencyUtils
import com.example.util.CustomerInsight
import com.example.util.ShopAnalytics
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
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
    val monthHeader: String,
    val clearedBillDetails: List<Pair<String, Long>> = emptyList()
)

sealed class ProfilePromiseState {
    data object Hidden : ProfilePromiseState()
    data object NoDate : ProfilePromiseState()
    data class Promised(val dateLabel: String) : ProfilePromiseState()
    data class Overdue(val daysLate: Int, val label: String) : ProfilePromiseState()
}

data class KhataEventDisplay(
    val headline: String,
    val subtitle: String,
    val isPaymentReceived: Boolean,
    val isFullyPaidBill: Boolean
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
 * Formats a bill's raw paymentMode ("CASH", "UPI", "ONLINE", "BANK", etc.) into a clean display label.
 * Keeps naming consistent across the app: Cash, UPI, Bank (never mixes Online and UPI).
 */
fun formatBillPaymentModeLabel(rawMode: String): String {
    return when (rawMode.trim().uppercase(Locale.ROOT)) {
        "UPI", "ONLINE", "GPAY", "PHONEPE", "PAYTM" -> "UPI"
        "BANK", "BANK_TRANSFER", "NEFT", "IMPS" -> "Bank"
        "MIXED", "SPLIT" -> "Split"
        "UDHARI", "CREDIT" -> "Udhari"
        "CASH", "" -> "Cash"
        else -> {
            val upper = rawMode.trim().uppercase(Locale.ROOT)
            when {
                upper.contains("UPI") || upper.contains("ONLINE") ||
                    upper.contains("GPAY") || upper.contains("PHONEPE") || upper.contains("PAYTM") -> "UPI"
                upper.contains("BANK") || upper.contains("NEFT") || upper.contains("IMPS") -> "Bank"
                else -> rawMode.trim().lowercase(Locale.ROOT)
                    .replaceFirstChar { it.titlecase(Locale.getDefault()) }
            }
        }
    }
}

/**
 * Formats a repayment's payment mode using PaymentEntry.paymentMode first, then falling back to note tags.
 * Keeps naming consistent: Cash, UPI, Bank (never mixes Online and UPI).
 */
fun resolveRepaymentModeLabel(payment: PaymentEntry): String {
    val noteUpper = payment.note.uppercase(Locale.ROOT)
    val modeUpper = payment.paymentMode.trim().uppercase(Locale.ROOT)
    return when {
        noteUpper.contains("[UPI]") || modeUpper.contains("UPI") || modeUpper.contains("ONLINE") ||
            modeUpper.contains("GPAY") || modeUpper.contains("PHONEPE") || modeUpper.contains("PAYTM") -> "UPI"
        noteUpper.contains("[BANK]") || modeUpper.contains("BANK") || modeUpper.contains("NEFT") || modeUpper.contains("IMPS") -> "Bank"
        noteUpper.contains("[CASH]") || modeUpper == "CASH" -> "Cash"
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
    val clearedDetailsByPaymentId = HashMap<String, List<Pair<String, Long>>>()

    for (payment in activePaymentsAsc) {
        var remainingPayment = payment.amount.max(BigDecimal.ZERO)
        val appliedBills = LinkedHashMap<String, Pair<String, Long>>()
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
                val shortNo = shortNoByBillId[directBill.id] ?: directBill.id.takeLast(4)
                appliedBills[directBill.id] = shortNo to directBill.date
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
                    val shortNo = shortNoByBillId[bill.id] ?: bill.id.takeLast(4)
                    appliedBills[bill.id] = shortNo to bill.date
                }
            }
        }

        val clearedList = appliedBills.values.toList()
        clearedDetailsByPaymentId[payment.id] = clearedList
        appliedLabelByPaymentId[payment.id] = formatAppliedToLabel(
            clearedBills = clearedList,
            appliedToOpening = appliedToOpening,
            rawNote = payment.note,
            nowMillis = nowMillis,
            locale = locale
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
            monthHeader = monthFmt.format(Date(pay.date)),
            clearedBillDetails = clearedDetailsByPaymentId[pay.id].orEmpty()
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

/**
 * Formats a date as "5 Dec" (or "5 Dec 2025" when alwaysShowYear is true or year differs from nowMillis).
 */
fun formatProfileDate(
    dateMillis: Long,
    nowMillis: Long = System.currentTimeMillis(),
    alwaysShowYear: Boolean = false,
    locale: Locale = Locale.getDefault()
): String {
    val targetCal = Calendar.getInstance().apply { timeInMillis = dateMillis }
    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val includeYear = alwaysShowYear || targetCal.get(Calendar.YEAR) != nowCal.get(Calendar.YEAR)
    val pattern = if (includeYear) "d MMM yyyy" else "d MMM"
    return SimpleDateFormat(pattern, locale).format(Date(dateMillis))
}

/**
 * Formats a timestamp as "5 Dec · 7:12 AM" (12-hour AM/PM), adding the year when not current year.
 */
fun formatProfileDateTime(
    dateMillis: Long,
    nowMillis: Long = System.currentTimeMillis(),
    locale: Locale = Locale.getDefault()
): String {
    val datePart = formatProfileDate(dateMillis, nowMillis, alwaysShowYear = false, locale = locale)
    val timePart = SimpleDateFormat("h:mm a", locale).format(Date(dateMillis))
    return "$datePart · $timePart"
}

/**
 * Formats INR amount, or masks digits when the eye toggle is active.
 */
fun formatMaskedInr(amount: BigDecimal, masked: Boolean): String {
    return if (masked) "₹••••" else CurrencyUtils.formatInr(amount)
}

/**
 * Computes the promise date line state for the Customer Profile summary card & Repayments tab.
 * - No udhari -> Hidden
 * - Udhari without promise date -> NoDate
 * - Udhari past promise date -> Overdue ("Overdue 1 day" / "Overdue N days")
 * - Udhari on/before promise date -> Promised (e.g. "15 Dec", or with year if not current year)
 */
fun formatProfilePromiseLine(
    hasUdhari: Boolean,
    promiseDateMillis: Long?,
    nowMillis: Long = System.currentTimeMillis(),
    locale: Locale = Locale.getDefault()
): ProfilePromiseState {
    if (!hasUdhari) return ProfilePromiseState.Hidden
    if (promiseDateMillis == null || promiseDateMillis <= 0L) return ProfilePromiseState.NoDate

    val startOfToday = ShopAnalytics.getStartOfTodayMillis(nowMillis)
    val startOfPromise = ShopAnalytics.getStartOfTodayMillis(promiseDateMillis)
    if (startOfPromise < startOfToday) {
        val daysLate = ShopAnalytics.calendarDaysBetween(startOfPromise, startOfToday).coerceAtLeast(1)
        val unit = if (daysLate == 1) "day" else "days"
        return ProfilePromiseState.Overdue(daysLate = daysLate, label = "Overdue $daysLate $unit")
    }
    return ProfilePromiseState.Promised(
        dateLabel = formatProfileDate(promiseDateMillis, nowMillis, alwaysShowYear = false, locale = locale)
    )
}

/**
 * Computes the total billed amount for a month section on the Bills tab.
 */
fun computeBillSectionTotal(items: List<CustomerBillHistoryItem>): BigDecimal {
    return items.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.bill.totalSalePrice) }
}

/**
 * Computes the total received amount for a month section on the Repayments tab.
 */
fun computeRepaymentSectionTotal(items: List<CustomerRepaymentHistoryItem>): BigDecimal {
    return items.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.payment.amount.max(BigDecimal.ZERO)) }
}

/**
 * Formats a Khata ledger event without +/- signs, using "Added" / "Received" wording:
 * - Udhari bill: "Added ₹300 · Bill 1005"
 * - Repayment: "Received ₹450 · UPI"
 * - Paid bill: "₹300 · Paid by UPI"
 * - Opening udhari: "Added ₹500 · Opening"
 */
fun formatKhataEventDisplay(
    row: CustomerLedgerRow,
    paidBillTotal: BigDecimal? = null,
    paidBillMode: String? = null,
    masked: Boolean = false
): KhataEventDisplay {
    return if (!row.isBill) {
        val mode = formatBillPaymentModeLabel(row.paymentMode)
        val amtText = formatMaskedInr(row.creditPaid.max(BigDecimal.ZERO), masked)
        KhataEventDisplay(
            headline = "Received $amtText · $mode",
            subtitle = if (row.receiptCode.isNotBlank()) "Receipt #${row.receiptCode}" else row.subtitle,
            isPaymentReceived = true,
            isFullyPaidBill = false
        )
    } else if (row.id.startsWith("opening_")) {
        val amtText = formatMaskedInr(row.debitUdhari.max(BigDecimal.ZERO), masked)
        KhataEventDisplay(
            headline = "Added $amtText · Opening",
            subtitle = "Opening balance",
            isPaymentReceived = false,
            isFullyPaidBill = false
        )
    } else if (row.debitUdhari > BigDecimal.ZERO) {
        val amtText = formatMaskedInr(row.debitUdhari, masked)
        val billLabel = if (row.billShortCode.isNotBlank()) "Bill ${row.billShortCode}" else row.title
        KhataEventDisplay(
            headline = "Added $amtText · $billLabel",
            subtitle = row.subtitle,
            isPaymentReceived = false,
            isFullyPaidBill = false
        )
    } else {
        val total = paidBillTotal?.max(BigDecimal.ZERO) ?: BigDecimal.ZERO
        val mode = formatBillPaymentModeLabel(paidBillMode ?: row.paymentMode)
        val amtText = formatMaskedInr(total, masked)
        val billSub = if (row.billShortCode.isNotBlank()) "Bill ${row.billShortCode}" else row.title
        KhataEventDisplay(
            headline = "$amtText · Paid by $mode",
            subtitle = billSub,
            isPaymentReceived = false,
            isFullyPaidBill = true
        )
    }
}

/**
 * Formats the trust score explanation lines matching ShopAnalytics.computeCustomerInsights exactly.
 */
fun computeCustomerTrustExplanation(insight: CustomerInsight?): List<String> {
    val lines = mutableListOf<String>()
    lines.add("Base score starts at 75 for a new customer.")
    if (insight != null && insight.totalPurchased > BigDecimal.ZERO) {
        val ratio = insight.totalPaid
            .divide(insight.totalPurchased, 4, RoundingMode.HALF_UP)
            .multiply(BigDecimal("100"))
            .toInt()
            .coerceIn(0, 100)
        val ratioScore = 40 + (ratio * 50) / 100
        lines.add("Repayment history: $ratio% paid across ${insight.orderCount} bill(s) → $ratioScore pts.")
        if (insight.orderCount >= 5 && ratio >= 85) {
            lines.add("Loyal buyer bonus (5+ bills & 85%+ paid): +10 pts.")
        }
    } else {
        lines.add("No bills yet — repayment score activates after the first bill.")
    }
    if (insight?.isOverCreditLimit == true) {
        lines.add("Over credit limit: −15 pts.")
    }
    if (insight?.isOverdue == true) {
        val penalty = (insight.overdueDays * 2).coerceIn(10, 40)
        val unit = if (insight.overdueDays == 1) "day" else "days"
        lines.add("Past promise date (${insight.overdueDays} $unit late): −$penalty pts.")
    }
    if (insight != null && insight.currentUdhari.compareTo(BigDecimal.ZERO) <= 0 && insight.totalPurchased > BigDecimal.ZERO) {
        lines.add("All bills clear: score stays at least 90.")
    }
    lines.add("Scale: 85–100 Excellent · 65–84 Good · 45–64 Watch · below 45 Risk.")
    return lines
}

private fun formatAppliedToLabel(
    clearedBills: List<Pair<String, Long>>,
    appliedToOpening: Boolean,
    rawNote: String,
    nowMillis: Long,
    locale: Locale
): String? {
    val formattedBills = clearedBills.map { (shortNo, dateMillis) ->
        val dateText = formatProfileDate(dateMillis, nowMillis, alwaysShowYear = false, locale = locale)
        "#$shortNo ($dateText)"
    }
    val billsText = when {
        formattedBills.isEmpty() -> null
        formattedBills.size == 1 -> formattedBills[0]
        formattedBills.size == 2 -> "${formattedBills[0]} and ${formattedBills[1]}"
        else -> "${formattedBills[0]}, ${formattedBills[1]} and ${formattedBills.size - 2} more"
    }
    return when {
        billsText != null && appliedToOpening -> "Cleared opening balance and $billsText"
        billsText != null -> "Cleared $billsText"
        appliedToOpening -> "Cleared opening balance"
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
