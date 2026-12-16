package com.example.ui.billing

import com.example.model.Customer
import com.example.model.SaleEntry
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class PayerRestPaymentMode {
    CASH,
    ONLINE,
    UNPAID
}

data class PayerMonthCycle(
    val startMillis: Long,
    val endMillis: Long,
    val label: String
)

data class PayerLimitStatus(
    val cycle: PayerMonthCycle,
    val perCustomerLimit: BigDecimal?,
    val perCustomerUsed: BigDecimal,
    val perCustomerLeft: BigDecimal?,
    val totalLimit: BigDecimal?,
    val totalUsed: BigDecimal,
    val totalLeft: BigDecimal?
) {
    val hasAnyLimit: Boolean get() = perCustomerLimit != null || totalLimit != null
}

data class PayerLimitWarning(
    val title: String,
    val body: String,
    val isPerCustomer: Boolean,
    val overAmount: BigDecimal
)

data class PayerReturnAllocation(
    val newPayerAmount: BigDecimal,
    val newCustomerPaid: BigDecimal,
    val newCustomerUdhari: BigDecimal
)

object PayerLogic {

    private fun formatInr(amount: BigDecimal): String {
        val rounded = amount.setScale(0, RoundingMode.HALF_UP)
        val isNeg = rounded < BigDecimal.ZERO
        val absVal = rounded.abs().toLong()
        val formatted = formatIndianLong(absVal)
        return if (isNeg) "-₹$formatted" else "₹$formatted"
    }

    private fun formatIndianLong(value: Long): String {
        val s = value.toString()
        if (s.length <= 3) return s
        val last3 = s.takeLast(3)
        val rest = s.dropLast(3)
        val sb = StringBuilder()
        var i = rest.length
        while (i > 0) {
            val start = (i - 2).coerceAtLeast(0)
            if (sb.isNotEmpty()) sb.insert(0, ',')
            sb.insert(0, rest.substring(start, i))
            i = start
        }
        sb.append(',').append(last3)
        return sb.toString()
    }

    /**
     * Computes the active monthly cycle for a payer.
     * - `monthEndDay == null`: standard calendar month (1st 00:00:00.000 to last day 23:59:59.999).
     * - `monthEndDay in 1..31`: custom day cycle. For example, `14` means each cycle runs
     *   from the 15th (00:00:00.000) through the 14th of the next month (23:59:59.999).
     *   If `monthEndDay` exceeds a month's actual number of days (e.g., 31 in February),
     *   it is clamped to that month's last day.
     */
    fun computePayerMonthCycle(
        monthEndDay: Int?,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): PayerMonthCycle {
        val nowCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val year = nowCal.get(Calendar.YEAR)
        val month = nowCal.get(Calendar.MONTH)
        val today = nowCal.get(Calendar.DAY_OF_MONTH)
        val maxDayThisMonth = nowCal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val startCal = Calendar.getInstance(timeZone)
        val endCal = Calendar.getInstance(timeZone)

        if (monthEndDay == null || monthEndDay !in 1..31) {
            startCal.set(year, month, 1, 0, 0, 0)
            startCal.set(Calendar.MILLISECOND, 0)
            endCal.set(year, month, maxDayThisMonth, 23, 59, 59)
            endCal.set(Calendar.MILLISECOND, 999)
        } else {
            val clampedEndThisMonth = monthEndDay.coerceIn(1, maxDayThisMonth)
            if (today <= clampedEndThisMonth) {
                // Cycle ends on clampedEndThisMonth of current month
                endCal.set(year, month, clampedEndThisMonth, 23, 59, 59)
                endCal.set(Calendar.MILLISECOND, 999)

                // Cycle starts the day after previous month's clamped end day
                val prevCal = Calendar.getInstance(timeZone).apply {
                    set(year, month, 1, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                    add(Calendar.MONTH, -1)
                }
                val prevMax = prevCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val clampedEndPrev = monthEndDay.coerceIn(1, prevMax)
                if (clampedEndPrev >= prevMax) {
                    startCal.set(year, month, 1, 0, 0, 0)
                    startCal.set(Calendar.MILLISECOND, 0)
                } else {
                    startCal.set(
                        prevCal.get(Calendar.YEAR),
                        prevCal.get(Calendar.MONTH),
                        clampedEndPrev + 1,
                        0, 0, 0
                    )
                    startCal.set(Calendar.MILLISECOND, 0)
                }
            } else {
                // Today is after this month's end day -> cycle started day after this month's end day
                startCal.set(year, month, clampedEndThisMonth + 1, 0, 0, 0)
                startCal.set(Calendar.MILLISECOND, 0)

                val nextCal = Calendar.getInstance(timeZone).apply {
                    set(year, month, 1, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                    add(Calendar.MONTH, 1)
                }
                val nextMax = nextCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val clampedEndNext = monthEndDay.coerceIn(1, nextMax)
                endCal.set(
                    nextCal.get(Calendar.YEAR),
                    nextCal.get(Calendar.MONTH),
                    clampedEndNext,
                    23, 59, 59
                )
                endCal.set(Calendar.MILLISECOND, 999)
            }
        }

        val fmt = SimpleDateFormat("d MMM", Locale.ENGLISH).apply { this.timeZone = timeZone }
        val label = "${fmt.format(Date(startCal.timeInMillis))} – ${fmt.format(Date(endCal.timeInMillis))}"
        return PayerMonthCycle(
            startMillis = startCal.timeInMillis,
            endMillis = endCal.timeInMillis,
            label = label
        )
    }

    /**
     * Computes dynamic limit usage for [payer] from saved [allSales] in the payer's current month cycle.
     * - Per-customer usage: sum of `payerAmount` on active bills where `payerCustomerId == payer.id`
     *   and `customerId == targetCustomerId` within the cycle.
     * - Total usage: sum of `payerAmount` across all covered customers' active bills in the cycle
     *   PLUS the payer's own udhari purchases (`totalSalePrice - paidAmount - payerAmount`, > 0)
     *   in the cycle. Cash/online paid own purchases do NOT count toward the total limit.
     */
    fun computePayerLimitStatus(
        payer: Customer,
        targetCustomerId: String?,
        allSales: List<SaleEntry>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): PayerLimitStatus {
        val cycle = computePayerMonthCycle(payer.getPayerMonthEndDay(), nowMillis, timeZone)
        val perCustomerLimit = payer.getPayerPerCustomerLimit()
        val totalLimit = payer.getPayerTotalLimit()

        var perCustomerUsed = BigDecimal.ZERO
        var totalUsed = BigDecimal.ZERO

        for (sale in allSales) {
            if (sale.isDeleted || sale.billStatus == "CANCELLED") continue
            if (sale.date < cycle.startMillis || sale.date > cycle.endMillis) continue

            if (sale.payerCustomerId == payer.id && sale.payerAmount > BigDecimal.ZERO) {
                totalUsed = totalUsed.add(sale.payerAmount)
                if (!targetCustomerId.isNullOrBlank() && sale.customerId == targetCustomerId) {
                    perCustomerUsed = perCustomerUsed.add(sale.payerAmount)
                }
            } else if (sale.customerId == payer.id) {
                // Payer's own purchases count toward total limit ONLY when on udhari
                val ownUdhari = sale.totalSalePrice
                    .subtract(sale.paidAmount)
                    .subtract(sale.payerAmount)
                    .max(BigDecimal.ZERO)
                if (ownUdhari > BigDecimal.ZERO) {
                    totalUsed = totalUsed.add(ownUdhari)
                }
            }
        }

        val perCustomerLeft = perCustomerLimit?.subtract(perCustomerUsed)
        val totalLeft = totalLimit?.subtract(totalUsed)

        return PayerLimitStatus(
            cycle = cycle,
            perCustomerLimit = perCustomerLimit,
            perCustomerUsed = perCustomerUsed,
            perCustomerLeft = perCustomerLeft,
            totalLimit = totalLimit,
            totalUsed = totalUsed,
            totalLeft = totalLeft
        )
    }

    /**
     * Formats the limit info line shown on the Billing screen BEFORE the new bill is added.
     * Returns null when the payer has neither limit set.
     */
    fun formatLimitLine(
        customerName: String,
        status: PayerLimitStatus
    ): String? {
        if (!status.hasAnyLimit) return null
        val parts = mutableListOf<String>()
        status.perCustomerLeft?.let { left ->
            val display = left.max(BigDecimal.ZERO)
            parts.add("$customerName limit left ${formatInr(display)}")
        }
        status.totalLeft?.let { left ->
            val display = left.max(BigDecimal.ZERO)
            parts.add("Total left ${formatInr(display)}")
        }
        return if (parts.isEmpty()) null else parts.joinToString(" · ")
    }

    /**
     * Evaluates whether adding [newPayerAmount] exceeds the payer's per-customer or total limit.
     * Returns null if within limits (or if no limits are set). Limits warn; they never block.
     */
    fun evaluatePayerLimitWarning(
        payer: Customer,
        customer: Customer,
        newPayerAmount: BigDecimal,
        status: PayerLimitStatus
    ): PayerLimitWarning? {
        if (newPayerAmount <= BigDecimal.ZERO) return null

        val perLimit = status.perCustomerLimit
        val perLeft = status.perCustomerLeft
        if (perLimit != null && perLeft != null && newPayerAmount > perLeft) {
            val overBy = newPayerAmount.subtract(perLeft).max(BigDecimal.ZERO)
            val leftDisplay = perLeft.max(BigDecimal.ZERO)
            return PayerLimitWarning(
                title = "Over ${customer.name}'s limit",
                body = "Payer pays ${formatInr(newPayerAmount)}. ${customer.name}'s limit left this month is ${formatInr(leftDisplay)}, so this bill is ${formatInr(overBy)} over.",
                isPerCustomer = true,
                overAmount = overBy
            )
        }

        val totLimit = status.totalLimit
        val totLeft = status.totalLeft
        if (totLimit != null && totLeft != null && newPayerAmount > totLeft) {
            val overBy = newPayerAmount.subtract(totLeft).max(BigDecimal.ZERO)
            val leftDisplay = totLeft.max(BigDecimal.ZERO)
            return PayerLimitWarning(
                title = "Over ${payer.name}'s total limit",
                body = "Payer pays ${formatInr(newPayerAmount)}. ${payer.name}'s total limit left this month is ${formatInr(leftDisplay)}, so this bill is ${formatInr(overBy)} over.",
                isPerCustomer = false,
                overAmount = overBy
            )
        }

        return null
    }

    /**
     * Validates that a payer bill is ready to save.
     */
    fun isPayerSplitValid(
        selectedPayer: Customer?,
        billCustomer: Customer?,
        isWalkInCash: Boolean,
        billTotal: BigDecimal,
        payerAmount: BigDecimal
    ): Boolean {
        if (isWalkInCash) return false
        if (selectedPayer == null || billCustomer == null) return false
        if (selectedPayer.id == billCustomer.id) return false
        if (billTotal <= BigDecimal.ZERO) return false
        if (payerAmount <= BigDecimal.ZERO) return false
        if (payerAmount > billTotal) return false
        return true
    }

    /**
     * Recalculates payer & customer parts when a bill total is reduced (return or edit).
     * Per Guidelines §6 & §9.3: the reduction is taken from the payer's part FIRST, then the customer's.
     */
    fun computePayerReturnAllocation(
        oldTotal: BigDecimal,
        oldPayerAmount: BigDecimal,
        oldCustomerPaid: BigDecimal,
        oldCustomerUdhari: BigDecimal,
        newTotal: BigDecimal,
        cashRefunded: BigDecimal = BigDecimal.ZERO
    ): PayerReturnAllocation {
        val safeNewTotal = newTotal.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val safeOldPayer = oldPayerAmount.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val safeOldPaid = oldCustomerPaid.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)

        val reduction = oldTotal.subtract(safeNewTotal).max(BigDecimal.ZERO)
        val payerReduction = reduction.min(safeOldPayer)
        val newPayer = safeOldPayer.subtract(payerReduction).min(safeNewTotal).max(BigDecimal.ZERO)
            .setScale(2, RoundingMode.HALF_UP)

        val validCashRefund = cashRefunded.max(BigDecimal.ZERO).min(safeOldPaid)
            .setScale(2, RoundingMode.HALF_UP)
        val newPaid = safeOldPaid.subtract(validCashRefund).max(BigDecimal.ZERO)
            .setScale(2, RoundingMode.HALF_UP)

        val newUdhari = safeNewTotal.subtract(newPayer).subtract(newPaid).max(BigDecimal.ZERO)
            .setScale(2, RoundingMode.HALF_UP)

        return PayerReturnAllocation(
            newPayerAmount = newPayer,
            newCustomerPaid = newPaid,
            newCustomerUdhari = newUdhari
        )
    }

    /**
     * Formats the customer-account sub-line for a bill that has a payer share:
     * - Full payer bill: "Paid by Sharma Dairy"
     * - Split bill: "Sharma Dairy ₹1,000 · Cash ₹450" (or Online / Unpaid)
     */
    fun formatCustomerBillPayerSubline(
        payerName: String,
        totalSalePrice: BigDecimal,
        payerAmount: BigDecimal,
        paidAmount: BigDecimal,
        udhariAmount: BigDecimal,
        paymentMode: String
    ): String {
        val cleanPayer = payerName.trim().ifBlank { "Payer" }
        val customerShare = totalSalePrice.subtract(payerAmount).max(BigDecimal.ZERO)
        if (customerShare <= BigDecimal.ZERO) {
            return "Paid by $cleanPayer"
        }
        val restParts = mutableListOf<String>()
        if (paidAmount > BigDecimal.ZERO) {
            val modeLabel = when (paymentMode.trim().uppercase(Locale.ROOT)) {
                "UPI", "ONLINE", "BANK" -> "Online"
                else -> "Cash"
            }
            restParts.add("$modeLabel ${formatInr(paidAmount)}")
        }
        if (udhariAmount > BigDecimal.ZERO) {
            restParts.add("Unpaid ${formatInr(udhariAmount)}")
        }
        if (restParts.isEmpty()) {
            return "Paid by $cleanPayer"
        }
        return "$cleanPayer ${formatInr(payerAmount)} · ${restParts.joinToString(" · ")}"
    }

    /**
     * Returns whether a customer has acted as a payer on any active non-cancelled bill.
     */
    fun isCustomerAPayer(customerId: String, allSales: List<SaleEntry>): Boolean {
        if (customerId.isBlank()) return false
        return allSales.any { sale ->
            !sale.isDeleted &&
                sale.billStatus != "CANCELLED" &&
                sale.payerCustomerId == customerId &&
                sale.payerAmount > BigDecimal.ZERO
        }
    }

    /**
     * Formats the "Limit left ₹x" badge shown on each row of the Select Payer sheet
     * when a customer has a monthly limit set.
     */
    fun computeSheetLimitLeftAmount(
        candidate: Customer,
        targetCustomerId: String?,
        allSales: List<SaleEntry>,
        nowMillis: Long = System.currentTimeMillis()
    ): BigDecimal? {
        if (!candidate.hasAnyPayerLimit()) return null
        val status = computePayerLimitStatus(candidate, targetCustomerId, allSales, nowMillis)
        val candidates = listOfNotNull(status.perCustomerLeft, status.totalLeft)
        if (candidates.isEmpty()) return null
        return candidates.minOrNull()?.max(BigDecimal.ZERO)
    }

    fun formatCycleHint(monthEndDay: Int?): String {
        if (monthEndDay == null || monthEndDay !in 1..31) {
            return "1st to last day of month"
        }
        val startDay = if (monthEndDay >= 31) 1 else monthEndDay + 1
        return "${ordinal(startDay)} to ${ordinal(monthEndDay)}"
    }

    private fun ordinal(day: Int): String {
        val mod100 = day % 100
        val suffix = if (mod100 in 11..13) {
            "th"
        } else {
            when (day % 10) {
                1 -> "st"
                2 -> "nd"
                3 -> "rd"
                else -> "th"
            }
        }
        return "$day$suffix"
    }
}
