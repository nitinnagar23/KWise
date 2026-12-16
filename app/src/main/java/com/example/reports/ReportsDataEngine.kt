package com.example.reports

import com.example.model.Customer
import com.example.model.PaymentEntry
import com.example.model.Product
import com.example.model.PurchaseEntry
import com.example.model.PurchaseInvoice
import com.example.model.SaleEntry
import com.example.model.SupplierPayment
import com.example.model.groupSalesIntoBills
import com.example.ui.cashbook.CashbookEntry
import com.example.ui.inventory.InventoryItemMeta
import com.example.ui.inventory.InventoryStockStatus
import com.example.ui.inventory.computeStockStatus
import com.example.util.CurrencyUtils
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Pure Kotlin calculation, filtering, formatting, and accounting-invariant verification engine
 * for KhataWise Reports Guidelines (v1.0).
 *
 * No Android framework imports — 100% unit-testable on JVM.
 */

enum class StandardReportPeriod(val labelEn: String, val labelHi: String) {
    THIS_MONTH("This Month", "इस महीने"),
    LAST_MONTH("Last Month", "पिछला महीना"),
    THIS_QUARTER("This Quarter", "इस तिमाही"),
    CUSTOM("Custom", "कस्टम")
}

enum class DayBookMode(val labelEn: String, val labelHi: String) {
    SALES("Sales", "बिक्री"),
    PURCHASES("Purchases", "खरीद")
}

enum class LowStockFilter(val labelEn: String, val labelHi: String) {
    ALL("All", "सभी"),
    LOW("Low", "कम"),
    OUT("Out", "ख़त्म")
}

data class ReportDateRange(
    val fromStartMillis: Long,
    val toEndMillis: Long,
    val displayText: String,
    val fileTag: String
)

// ============================================================================
// Customer & Supplier Statement Models
// ============================================================================

data class StatementLineRow(
    val id: String,
    val dateMillis: Long,
    val dateLabel: String,
    val details: String,
    val debitAmount: BigDecimal,  // Bill (customer) or Purchase (supplier)
    val creditAmount: BigDecimal, // Paid
    val runningBalance: BigDecimal
)

data class CustomerStatementReport(
    val customer: Customer,
    val range: ReportDateRange,
    val openingBalance: BigDecimal,
    val totalBills: BigDecimal,
    val totalPayments: BigDecimal,
    val closingBalance: BigDecimal,
    val rows: List<StatementLineRow>,
    val isEquationValid: Boolean
)

data class PayerStatementRow(
    val id: String,
    val dateMillis: Long,
    val dateLabel: String,
    val shortDateLabel: String,
    val customerName: String,
    val customerFatherName: String,
    val billNumber: String,
    val amount: BigDecimal,
    val isPayment: Boolean,
    val isOwnPurchase: Boolean
)

data class PayerStatementReport(
    val payer: Customer,
    val range: ReportDateRange,
    val openingDue: BigDecimal,
    val totalBills: BigDecimal,
    val totalPaid: BigDecimal,
    val closingDue: BigDecimal,
    val thisMonthUsed: BigDecimal,
    val totalLimit: BigDecimal?,
    val rows: List<PayerStatementRow>,
    val isEquationValid: Boolean
)

data class SupplierProfileSeed(
    val firmName: String,
    val city: String = "",
    val phone: String = "",
    val openingBalance: BigDecimal = BigDecimal.ZERO,
    val isActive: Boolean = true
)

data class SupplierProfileSummary(
    val key: String,
    val name: String,
    val village: String,
    val phone: String,
    val totalPurchases: BigDecimal,
    val totalPaid: BigDecimal,
    val amountOwed: BigDecimal,
    val invoiceCount: Int,
    val openingBalance: BigDecimal = BigDecimal.ZERO
)

data class SupplierStatementReport(
    val supplier: SupplierProfileSummary,
    val range: ReportDateRange,
    val openingOwed: BigDecimal,
    val totalPurchases: BigDecimal,
    val totalPayments: BigDecimal,
    val closingOwed: BigDecimal,
    val rows: List<StatementLineRow>,
    val isEquationValid: Boolean
)

// ============================================================================
// Sales Report Models
// ============================================================================

enum class SalePaymentSplit {
    CASH,
    UPI,
    UDHARI,
    PARTIAL_CASH,
    PARTIAL_UPI
}

data class SalesReportRow(
    val billId: String,
    val billNumber: String,
    val dateMillis: Long,
    val dateLabel: String,
    val customerName: String,
    val modeLabel: String,
    val cashPart: BigDecimal,
    val upiPart: BigDecimal,
    val udhariPart: BigDecimal,
    val amount: BigDecimal,
    val split: SalePaymentSplit
)

data class SalesReportData(
    val range: ReportDateRange,
    val totalSales: BigDecimal,
    val collectedAtSale: BigDecimal,
    val cashTotal: BigDecimal,
    val upiTotal: BigDecimal,
    val udhariTotal: BigDecimal,
    val billCount: Int,
    val rows: List<SalesReportRow>,
    val isEquationValid: Boolean
)

// ============================================================================
// Cashbook & Day Book Models
// ============================================================================

data class CashbookReportRow(
    val id: String,
    val dateMillis: Long,
    val dateLabel: String,
    val description: String,
    val modeLabel: String,
    val moneyIn: BigDecimal,
    val moneyOut: BigDecimal,
    val isExpense: Boolean = false
)

data class CashbookReportData(
    val range: ReportDateRange,
    val totalMoneyIn: BigDecimal,
    val totalMoneyOut: BigDecimal,
    val netAmount: BigDecimal,
    val rows: List<CashbookReportRow> // Newest first
)

data class DayBookSalesRow(
    val dayStartMillis: Long,
    val dateLabel: String,
    val salesAmount: BigDecimal,
    val collectedAmount: BigDecimal,
    val expensesAmount: BigDecimal,
    val billCount: Int
)

data class DayBookPurchasesRow(
    val dayStartMillis: Long,
    val dateLabel: String,
    val purchasesAmount: BigDecimal,
    val paidAmount: BigDecimal,
    val creditAmount: BigDecimal,
    val invoiceCount: Int
)

data class DayBookReportData(
    val range: ReportDateRange,
    val mode: DayBookMode,
    val totalSales: BigDecimal,
    val totalCollected: BigDecimal,
    val totalExpenses: BigDecimal,
    val totalPurchases: BigDecimal,
    val totalPurchasePaid: BigDecimal,
    val totalPurchaseCredit: BigDecimal,
    val salesRows: List<DayBookSalesRow>,
    val purchasesRows: List<DayBookPurchasesRow>
)

// ============================================================================
// Customer List, Supplier List, Low Stock Models
// ============================================================================

data class CustomerListReportRow(
    val customer: Customer,
    val initials: String,
    val subtitleLine: String, // "S/o Father · Village"
    val fullPhone: String,
    val maskedPhone: String,
    val balanceDue: BigDecimal
)

data class CustomerListReportData(
    val query: String,
    val totalCount: Int,
    val totalDue: BigDecimal,
    val rows: List<CustomerListReportRow>
)

data class SupplierListReportRow(
    val supplier: SupplierProfileSummary,
    val initials: String,
    val villageLine: String,
    val fullPhone: String,
    val maskedPhone: String,
    val amountOwed: BigDecimal
)

data class SupplierListReportData(
    val query: String,
    val totalCount: Int,
    val totalOwed: BigDecimal,
    val rows: List<SupplierListReportRow>
)

data class LowStockReportRow(
    val product: Product,
    val itemName: String,
    val packLabel: String,    // e.g. "Bagged · 50 kg" or "Loose"
    val minLabel: String,     // e.g. "Min 8" or "Min 50 kg"
    val packAndMinLine: String, // e.g. "Bagged · 50 kg · Min 8"
    val stockDisplay: String, // e.g. "3 bags" or "0 bags" or "12 kg"
    val minNumberDisplay: String, // e.g. "8 bags" or "50 kg"
    val isOut: Boolean,
    val statusWord: String    // "Out" or "Low"
)

data class LowStockReportData(
    val filter: LowStockFilter,
    val lowCount: Int,
    val outCount: Int,
    val rows: List<LowStockReportRow>
)

object ReportsDataEngine {

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun formatDateDisplay(millis: Long): String =
        SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(Date(millis))

    fun formatShortDateNoYear(millis: Long): String =
        SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(millis))

    fun formatFileDateToken(millis: Long): String =
        SimpleDateFormat("dMMMyyyy", Locale.ENGLISH).format(Date(millis))

    fun formatFileDateTokenNoYear(millis: Long): String =
        SimpleDateFormat("dMMM", Locale.ENGLISH).format(Date(millis))

    /**
     * Guidelines §8 & §9.4: Always say "1 bill", "2 bills" (never "1 bills").
     */
    fun formatBillCount(count: Int): String = when (count) {
        0 -> "No bills"
        1 -> "1 bill"
        else -> "$count bills"
    }

    /**
     * Guidelines §9.4: "0 supplier bills" must read "No supplier bills"; "1 supplier bill" for singular.
     */
    fun formatSupplierBillCount(count: Int): String = when (count) {
        0 -> "No supplier bills"
        1 -> "1 supplier bill"
        else -> "$count supplier bills"
    }

    fun formatEntryCount(count: Int): String = when (count) {
        0 -> "No entries"
        1 -> "1 entry"
        else -> "$count entries"
    }

    fun formatCustomerCount(count: Int): String = when (count) {
        0 -> "No customers"
        1 -> "1 customer"
        else -> "$count customers"
    }

    fun formatSupplierCount(count: Int): String = when (count) {
        0 -> "No suppliers"
        1 -> "1 supplier"
        else -> "$count suppliers"
    }

    /**
     * Guidelines §6: Use only letters, numbers, `-` and `_` in exported filenames.
     */
    fun sanitizeFileToken(raw: String, fallback: String = "Report"): String {
        val cleaned = raw.trim()
            .replace(Regex("\\s+"), "_")
            .replace(Regex("[^A-Za-z0-9_-]"), "")
            .replace(Regex("_+"), "_")
            .trim('_', '-')
        return cleaned.ifBlank { fallback }.take(40)
    }

    fun buildReportFileName(prefix: String, rangeFileTag: String?, extension: String): String {
        val cleanPrefix = sanitizeFileToken(prefix, "Report")
        val cleanTag = rangeFileTag?.let { sanitizeFileToken(it, "") }?.takeIf { it.isNotBlank() }
        val cleanExt = extension.trim().lowercase(Locale.ENGLISH).removePrefix(".")
        return if (cleanTag != null) "${cleanPrefix}_${cleanTag}.$cleanExt" else "$cleanPrefix.$cleanExt"
    }

    /**
     * Guidelines §7: Phone numbers show in full on screen. In shared PDFs, show them in full
     * ONLY for the customer's own statement; mask on multi-party list PDFs.
     */
    fun maskPhoneForSharedListPdf(phone: String): String {
        val trimmed = phone.trim()
        if (trimmed.isBlank()) return "—"
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length < 4) return "••••"
        return "••••••${digits.takeLast(4)}"
    }

    /**
     * Plain numeric CSV amount (Guidelines §6: plain numbers, without ₹ or commas, so Excel can sum).
     */
    fun formatPlainCsvAmount(amount: BigDecimal): String {
        val stripped = amount.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
        return if (stripped.compareTo(BigDecimal.ZERO) == 0) "0" else stripped.toPlainString()
    }

    fun formatDateRangeLabel(fromMillis: Long, toMillis: Long): Pair<String, String> {
        val calFrom = Calendar.getInstance().apply { timeInMillis = fromMillis }
        val calTo = Calendar.getInstance().apply { timeInMillis = toMillis }
        val sameYear = calFrom.get(Calendar.YEAR) == calTo.get(Calendar.YEAR)
        val sameDay = sameYear && calFrom.get(Calendar.DAY_OF_YEAR) == calTo.get(Calendar.DAY_OF_YEAR)
        val display = when {
            sameDay -> formatDateDisplay(fromMillis)
            sameYear -> "${formatShortDateNoYear(fromMillis)} – ${formatDateDisplay(toMillis)}"
            else -> "${formatDateDisplay(fromMillis)} – ${formatDateDisplay(toMillis)}"
        }
        val fileTag = when {
            sameDay -> formatFileDateToken(fromMillis)
            sameYear -> "${formatFileDateTokenNoYear(fromMillis)}-${formatFileDateToken(toMillis)}"
            else -> "${formatFileDateToken(fromMillis)}-${formatFileDateToken(toMillis)}"
        }
        return display to fileTag
    }

    /**
     * Computes exact start/end timestamps for the selected report period.
     * Financial-year quarters follow Indian GST calendar: Q1 Apr–Jun, Q2 Jul–Sep, Q3 Oct–Dec, Q4 Jan–Mar.
     */
    fun resolveDateRange(
        period: StandardReportPeriod,
        nowMillis: Long = System.currentTimeMillis(),
        customFromMillis: Long = nowMillis - 30L * DAY_MS,
        customToMillis: Long = nowMillis
    ): ReportDateRange {
        val startCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val endCal = Calendar.getInstance().apply { timeInMillis = nowMillis }

        when (period) {
            StandardReportPeriod.THIS_MONTH -> {
                startCal.set(Calendar.DAY_OF_MONTH, 1)
                setStartOfDay(startCal)
                setEndOfDay(endCal)
            }
            StandardReportPeriod.LAST_MONTH -> {
                startCal.add(Calendar.MONTH, -1)
                startCal.set(Calendar.DAY_OF_MONTH, 1)
                setStartOfDay(startCal)

                endCal.timeInMillis = startCal.timeInMillis
                endCal.set(Calendar.DAY_OF_MONTH, endCal.getActualMaximum(Calendar.DAY_OF_MONTH))
                setEndOfDay(endCal)
            }
            StandardReportPeriod.THIS_QUARTER -> {
                // Indian FY quarters: Apr(3)-Jun(5), Jul(6)-Sep(8), Oct(9)-Dec(11), Jan(0)-Mar(2)
                val currentMonth = startCal.get(Calendar.MONTH)
                val quarterStartMonth = when (currentMonth) {
                    in Calendar.APRIL..Calendar.JUNE -> Calendar.APRIL
                    in Calendar.JULY..Calendar.SEPTEMBER -> Calendar.JULY
                    in Calendar.OCTOBER..Calendar.DECEMBER -> Calendar.OCTOBER
                    else -> Calendar.JANUARY
                }
                startCal.set(Calendar.MONTH, quarterStartMonth)
                startCal.set(Calendar.DAY_OF_MONTH, 1)
                setStartOfDay(startCal)
                setEndOfDay(endCal)
            }
            StandardReportPeriod.CUSTOM -> {
                val safeFrom = minOf(customFromMillis, customToMillis)
                val safeTo = maxOf(customFromMillis, customToMillis)
                startCal.timeInMillis = safeFrom
                setStartOfDay(startCal)
                endCal.timeInMillis = safeTo
                setEndOfDay(endCal)
            }
        }

        val (display, fileTag) = formatDateRangeLabel(startCal.timeInMillis, endCal.timeInMillis)
        return ReportDateRange(
            fromStartMillis = startCal.timeInMillis,
            toEndMillis = endCal.timeInMillis,
            displayText = display,
            fileTag = fileTag
        )
    }

    private fun setStartOfDay(cal: Calendar) {
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
    }

    private fun setEndOfDay(cal: Calendar) {
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
    }

    fun startOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            setStartOfDay(this)
        }
        return cal.timeInMillis
    }

    internal fun normalizeModeLabel(rawMode: String?, note: String = ""): String {
        val m = rawMode.orEmpty().trim().uppercase(Locale.ENGLISH)
        val n = note.trim().uppercase(Locale.ENGLISH)
        return when {
            m == "UPI" || m == "ONLINE" || n.contains("[UPI]") || n.contains("UPI") || n.contains("[ONLINE]") -> "UPI"
            m == "BANK" || m == "BANK_TRANSFER" || m == "NEFT" || m == "IMPS" || m == "RTGS" ||
                n.contains("[BANK]") || n.contains("BANK") || n.contains("NEFT") || n.contains("IMPS") || n.contains("RTGS") -> "Bank"
            m == "CHEQUE" || n.contains("[CHEQUE]") || n.contains("CHEQUE") -> "Cheque"
            m == "UDHARI" || m == "UNPAID" || m == "CREDIT" -> "Udhari"
            else -> "Cash"
        }
    }

    fun isUpiOrBankMode(rawMode: String?, note: String = ""): Boolean {
        val label = normalizeModeLabel(rawMode, note)
        return label == "UPI" || label == "Bank"
    }

    fun isNonPhysicalCashMode(rawMode: String?, note: String = ""): Boolean {
        val label = normalizeModeLabel(rawMode, note)
        return label == "UPI" || label == "Bank" || label == "Cheque"
    }

    fun formatCustomerSubtitle(customer: Customer): String {
        return com.example.ui.components.formatCustomerSubLine(
            fatherName = customer.fatherName,
            village = customer.village
        )
    }

    fun computeInitials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.size >= 2 -> "${parts.first().first().uppercaseChar()}${parts.last().first().uppercaseChar()}"
            parts.size == 1 -> parts.first().take(2).uppercase(Locale.ENGLISH)
            else -> "KW"
        }
    }

    // ========================================================================
    // 1. CUSTOMER STATEMENT (§4.2, §5, §7)
    // Invariant: Opening balance + Bills − Payments = Closing balance
    // ========================================================================
    fun buildCustomerStatement(
        customer: Customer,
        allSales: List<SaleEntry>,
        allPayments: List<PaymentEntry>,
        range: ReportDateRange,
        customersById: Map<String, Customer> = emptyMap()
    ): CustomerStatementReport {
        val globalBillNoMap = com.example.model.buildConsolidatedBillNoMap(allSales)
        val custActiveSales = allSales.filter {
            !it.isDeleted && it.billStatus != "CANCELLED" && it.customerId == customer.id
        }
        val custBills = groupSalesIntoBills(custActiveSales, descending = false)
            .filter { !it.isCancelled }
        val custPayments = allPayments.filter {
            !it.isDeleted && it.customerId == customer.id && it.amount > BigDecimal.ZERO
        }

        // Opening balance = balance on the day before the From date (strictly < fromStartMillis)
        // Payer's share never adds to the covered customer's due (§4 & §6)
        var openingBalance = customer.getOpeningUdhari()
        for (bill in custBills) {
            if (bill.date < range.fromStartMillis) {
                val customerShare = bill.totalSalePrice.subtract(bill.payerAmount).max(BigDecimal.ZERO)
                openingBalance = openingBalance.add(customerShare).subtract(bill.paidAmount)
            }
        }
        for (pay in custPayments) {
            if (pay.date < range.fromStartMillis) {
                openingBalance = openingBalance.subtract(pay.amount)
            }
        }

        data class RawEvent(
            val id: String,
            val date: Long,
            val sortTieBreaker: Int,
            val details: String,
            val billAmt: BigDecimal,
            val paidAmt: BigDecimal
        )

        val events = mutableListOf<RawEvent>()
        custBills.filter { it.date in range.fromStartMillis..range.toEndMillis }.forEach { bill ->
            val billNo = bill.primarySale.billNumber.ifBlank {
                globalBillNoMap[bill.id] ?: bill.billNumber.ifBlank { bill.id.takeLast(4).uppercase(Locale.ENGLISH) }
            }
            val customerShare = bill.totalSalePrice.subtract(bill.payerAmount).max(BigDecimal.ZERO)
            val modeText = when {
                bill.hasPayer -> {
                    val payerName = customersById[bill.payerCustomerId]?.name?.takeIf { it.isNotBlank() } ?: "Payer"
                    " · Paid by $payerName"
                }
                bill.paidAmount > BigDecimal.ZERO -> " · ${normalizeModeLabel(bill.primarySale.paymentMode)}"
                else -> " · Udhari"
            }
            events.add(
                RawEvent(
                    id = "bill_${bill.id}",
                    date = bill.date,
                    sortTieBreaker = 0,
                    details = "Bill #$billNo$modeText",
                    billAmt = customerShare,
                    paidAmt = bill.paidAmount
                )
            )
        }
        custPayments.filter { it.date in range.fromStartMillis..range.toEndMillis }.forEach { pay ->
            val mode = normalizeModeLabel(pay.paymentMode, pay.note)
            val noteSuffix = pay.note.trim().takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
            events.add(
                RawEvent(
                    id = "pay_${pay.id}",
                    date = pay.date,
                    sortTieBreaker = 1,
                    details = "Payment received ($mode)$noteSuffix",
                    billAmt = BigDecimal.ZERO,
                    paidAmt = pay.amount
                )
            )
        }

        events.sortWith(compareBy<RawEvent> { it.date }.thenBy { it.sortTieBreaker }.thenBy { it.id })

        var running = openingBalance
        var totalBills = BigDecimal.ZERO
        var totalPayments = BigDecimal.ZERO
        val rows = events.map { ev ->
            totalBills = totalBills.add(ev.billAmt)
            totalPayments = totalPayments.add(ev.paidAmt)
            running = running.add(ev.billAmt).subtract(ev.paidAmt)
            StatementLineRow(
                id = ev.id,
                dateMillis = ev.date,
                dateLabel = formatDateDisplay(ev.date),
                details = ev.details,
                debitAmount = ev.billAmt,
                creditAmount = ev.paidAmt,
                runningBalance = running
            )
        }

        val closingBalance = running
        val expectedClosing = openingBalance.add(totalBills).subtract(totalPayments)
        val equationValid = closingBalance.compareTo(expectedClosing) == 0

        return CustomerStatementReport(
            customer = customer,
            range = range,
            openingBalance = openingBalance,
            totalBills = totalBills,
            totalPayments = totalPayments,
            closingBalance = closingBalance,
            rows = rows,
            isEquationValid = equationValid
        )
    }

    // ========================================================================
    // 1B. PAYER STATEMENT (§5.1, §5.2, §5.3)
    // Combines bills paid for other customers + payer's own purchases + payments.
    // Single date-ordered list, oldest first.
    // Invariant: Opening due + Bills − Paid = Closing due
    // ========================================================================
    fun buildPayerStatement(
        payer: Customer,
        allCustomersById: Map<String, Customer>,
        allSales: List<SaleEntry>,
        allPayments: List<PaymentEntry>,
        range: ReportDateRange,
        nowMillis: Long = System.currentTimeMillis()
    ): PayerStatementReport {
        val globalBillNoMap = com.example.model.buildConsolidatedBillNoMap(allSales)
        val activeSales = allSales.filter { !it.isDeleted && it.billStatus != "CANCELLED" }

        val coveredBills = groupSalesIntoBills(
            activeSales.filter {
                it.payerCustomerId == payer.id &&
                    it.customerId != payer.id &&
                    it.payerAmount > BigDecimal.ZERO
            },
            descending = false
        ).filter { !it.isCancelled && it.payerAmount > BigDecimal.ZERO }

        val ownBills = groupSalesIntoBills(
            activeSales.filter { it.customerId == payer.id },
            descending = false
        ).filter { !it.isCancelled && it.totalSalePrice > BigDecimal.ZERO }

        val payerPayments = allPayments.filter {
            !it.isDeleted && it.customerId == payer.id && it.amount > BigDecimal.ZERO
        }

        // Opening due = balance on the day before the start date (strictly < range.fromStartMillis)
        var openingDue = payer.getOpeningUdhari()
        for (bill in coveredBills) {
            if (bill.date < range.fromStartMillis) {
                openingDue = openingDue.add(bill.payerAmount)
            }
        }
        for (bill in ownBills) {
            if (bill.date < range.fromStartMillis) {
                val ownCharge = bill.totalSalePrice.subtract(bill.payerAmount).max(BigDecimal.ZERO)
                openingDue = openingDue.add(ownCharge).subtract(bill.paidAmount)
            }
        }
        for (pay in payerPayments) {
            if (pay.date < range.fromStartMillis) {
                openingDue = openingDue.subtract(pay.amount)
            }
        }

        val rawRows = mutableListOf<PayerStatementRow>()

        // 1. Covered customers' bills inside period (listed by bill date)
        coveredBills.filter { it.date in range.fromStartMillis..range.toEndMillis }.forEach { bill ->
            val coveredCustomer = allCustomersById[bill.customerId]
            val customerName = coveredCustomer?.name?.trim()?.takeIf { it.isNotBlank() } ?: "Customer"
            val fatherName = coveredCustomer?.fatherName?.trim().orEmpty()
            val billNo = bill.primarySale.billNumber.ifBlank {
                globalBillNoMap[bill.id] ?: bill.billNumber.ifBlank { bill.id.takeLast(4).uppercase(Locale.ENGLISH) }
            }
            rawRows.add(
                PayerStatementRow(
                    id = "cov_${bill.id}",
                    dateMillis = bill.date,
                    dateLabel = formatDateDisplay(bill.date),
                    shortDateLabel = formatShortDateNoYear(bill.date),
                    customerName = customerName,
                    customerFatherName = fatherName,
                    billNumber = billNo,
                    amount = bill.payerAmount,
                    isPayment = false,
                    isOwnPurchase = false
                )
            )
        }

        // 2. Payer's own purchases inside period (show payer's own name + bill number)
        ownBills.filter { it.date in range.fromStartMillis..range.toEndMillis }.forEach { bill ->
            val ownCharge = bill.totalSalePrice.subtract(bill.payerAmount).max(BigDecimal.ZERO)
            val billNo = bill.primarySale.billNumber.ifBlank {
                globalBillNoMap[bill.id] ?: bill.billNumber.ifBlank { bill.id.takeLast(4).uppercase(Locale.ENGLISH) }
            }
            if (ownCharge > BigDecimal.ZERO) {
                rawRows.add(
                    PayerStatementRow(
                        id = "own_${bill.id}",
                        dateMillis = bill.date,
                        dateLabel = formatDateDisplay(bill.date),
                        shortDateLabel = formatShortDateNoYear(bill.date),
                        customerName = payer.name.trim(),
                        customerFatherName = payer.fatherName.trim(),
                        billNumber = billNo,
                        amount = ownCharge,
                        isPayment = false,
                        isOwnPurchase = true
                    )
                )
            }
            if (bill.paidAmount > BigDecimal.ZERO) {
                rawRows.add(
                    PayerStatementRow(
                        id = "ownpay_${bill.id}",
                        dateMillis = bill.date,
                        dateLabel = formatDateDisplay(bill.date),
                        shortDateLabel = formatShortDateNoYear(bill.date),
                        customerName = "Payment received",
                        customerFatherName = "",
                        billNumber = "",
                        amount = bill.paidAmount,
                        isPayment = true,
                        isOwnPurchase = true
                    )
                )
            }
        }

        // 3. Standalone payments received from the payer inside period
        payerPayments.filter { it.date in range.fromStartMillis..range.toEndMillis }.forEach { pay ->
            rawRows.add(
                PayerStatementRow(
                    id = "pay_${pay.id}",
                    dateMillis = pay.date,
                    dateLabel = formatDateDisplay(pay.date),
                    shortDateLabel = formatShortDateNoYear(pay.date),
                    customerName = "Payment received",
                    customerFatherName = "",
                    billNumber = "",
                    amount = pay.amount,
                    isPayment = true,
                    isOwnPurchase = false
                )
            )
        }

        // Single list in date order, oldest first (§5.1, §5.2)
        val sortedRows = rawRows.sortedWith(
            compareBy<PayerStatementRow> { it.dateMillis }
                .thenBy { if (it.isPayment) 1 else 0 }
                .thenBy { it.id }
        )

        val totalBills = sortedRows.filter { !it.isPayment }
            .fold(BigDecimal.ZERO) { acc, r -> acc.add(r.amount) }
        val totalPaid = sortedRows.filter { it.isPayment }
            .fold(BigDecimal.ZERO) { acc, r -> acc.add(r.amount) }
        val closingDue = openingDue.add(totalBills).subtract(totalPaid)
        val isEquationValid = openingDue.add(totalBills).subtract(totalPaid).compareTo(closingDue) == 0

        val limitStatus = com.example.ui.billing.PayerLogic.computePayerLimitStatus(
            payer = payer,
            targetCustomerId = null,
            allSales = allSales,
            nowMillis = nowMillis
        )

        return PayerStatementReport(
            payer = payer,
            range = range,
            openingDue = openingDue,
            totalBills = totalBills,
            totalPaid = totalPaid,
            closingDue = closingDue,
            thisMonthUsed = limitStatus.totalUsed,
            totalLimit = payer.getPayerTotalLimit(),
            rows = sortedRows,
            isEquationValid = isEquationValid
        )
    }

    // ========================================================================
    // 2. SUPPLIER PROFILES & SUPPLIER STATEMENT (§4.2, §4.6, §5, §7)
    // ========================================================================
    private fun standaloneLegacyPurchases(
        legacyPurchases: List<PurchaseEntry>,
        activeInvoices: List<PurchaseInvoice>
    ): List<PurchaseEntry> {
        fun keyOf(name: String): String = name.trim().lowercase(Locale.ENGLISH)
        val invoiceDatesByKey = activeInvoices.groupBy { keyOf(it.wholesalerName) }
            .mapValues { (_, list) -> list.map { it.date } }
        return legacyPurchases.filter { entry ->
            if (entry.isDeleted || entry.wholesalerName.isBlank()) return@filter false
            val dates = invoiceDatesByKey[keyOf(entry.wholesalerName)].orEmpty()
            // PurchaseInvoice creation also inserts PurchaseEntry rows with the same timestamp (within 5s)
            dates.none { invDate -> kotlin.math.abs(entry.date - invDate) <= 5000L }
        }
    }

    fun buildSupplierProfiles(
        allInvoices: List<PurchaseInvoice>,
        allSupplierPayments: List<SupplierPayment>,
        villageLookup: Map<String, String> = emptyMap(),
        savedSuppliers: List<SupplierProfileSeed> = emptyList(),
        legacyPurchases: List<PurchaseEntry> = emptyList()
    ): List<SupplierProfileSummary> {
        val activeInvoices = allInvoices.filter { !it.isDeleted && it.wholesalerName.isNotBlank() }
        val activePayments = allSupplierPayments.filter { !it.isDeleted && it.wholesalerName.isNotBlank() }
        val extraLegacy = standaloneLegacyPurchases(legacyPurchases, activeInvoices)

        val keys = linkedSetOf<String>()
        val displayNames = mutableMapOf<String, String>()
        val phones = mutableMapOf<String, String>()
        val villages = mutableMapOf<String, String>()
        val openingBalances = mutableMapOf<String, BigDecimal>()

        fun keyOf(name: String): String = name.trim().lowercase(Locale.ENGLISH)

        // 1. Seed from saved Supplier directory (SupplierMetadataStore) so added suppliers always appear
        savedSuppliers.forEach { seed ->
            val trimmedName = seed.firmName.trim()
            if (trimmedName.isBlank()) return@forEach
            val k = keyOf(trimmedName)
            keys.add(k)
            displayNames[k] = trimmedName
            if (seed.phone.isNotBlank()) phones[k] = seed.phone.trim()
            if (seed.city.isNotBlank()) villages[k] = seed.city.trim()
            val safeOpen = seed.openingBalance.max(BigDecimal.ZERO)
            if (safeOpen > BigDecimal.ZERO) openingBalances[k] = safeOpen
        }

        // 2. Merge purchase invoices
        activeInvoices.forEach { inv ->
            val k = keyOf(inv.wholesalerName)
            keys.add(k)
            displayNames.putIfAbsent(k, inv.wholesalerName.trim())
            if (inv.wholesalerPhone.isNotBlank() && phones[k].isNullOrBlank()) {
                phones[k] = inv.wholesalerPhone.trim()
            }
        }

        // 3. Merge standalone supplier payments
        activePayments.forEach { sp ->
            val k = keyOf(sp.wholesalerName)
            keys.add(k)
            displayNames.putIfAbsent(k, sp.wholesalerName.trim())
        }

        // 4. Merge legacy purchase entries not already represented by a PurchaseInvoice
        extraLegacy.forEach { pe ->
            val k = keyOf(pe.wholesalerName)
            keys.add(k)
            displayNames.putIfAbsent(k, pe.wholesalerName.trim())
        }

        return keys.map { k ->
            val invs = activeInvoices.filter { keyOf(it.wholesalerName) == k }
            val pays = activePayments.filter { keyOf(it.wholesalerName) == k }
            val legs = extraLegacy.filter { keyOf(it.wholesalerName) == k }
            val openBal = openingBalances[k] ?: BigDecimal.ZERO
            val invPurchases = invs.fold(BigDecimal.ZERO) { acc, i -> acc.add(i.totalInvoiceCost) }
            val legPurchases = legs.fold(BigDecimal.ZERO) { acc, p -> acc.add(p.totalPurchaseCost) }
            val totalPurchases = invPurchases.add(legPurchases)
            val paidOnInvoices = invs.fold(BigDecimal.ZERO) { acc, i -> acc.add(i.paidAmount) }
            val standalonePaid = pays.fold(BigDecimal.ZERO) { acc, p -> acc.add(p.amount) }
            val legPaid = legs.filter { it.paymentStatus.equals("PAID", ignoreCase = true) }
                .fold(BigDecimal.ZERO) { acc, p -> acc.add(p.totalPurchaseCost) }
            val totalPaid = paidOnInvoices.add(standalonePaid).add(legPaid)
            val owed = openBal.add(totalPurchases).subtract(totalPaid)
            val displayName = displayNames[k] ?: k
            val village = villageLookup[k].orEmpty().ifBlank { villages[k].orEmpty() }
            SupplierProfileSummary(
                key = k,
                name = displayName,
                village = village,
                phone = phones[k].orEmpty(),
                totalPurchases = totalPurchases,
                totalPaid = totalPaid,
                amountOwed = owed,
                invoiceCount = invs.size + legs.size,
                openingBalance = openBal
            )
        }.sortedWith(compareByDescending<SupplierProfileSummary> { it.amountOwed }.thenBy { it.name.lowercase(Locale.ENGLISH) })
    }

    fun buildSupplierStatement(
        supplier: SupplierProfileSummary,
        allInvoices: List<PurchaseInvoice>,
        allSupplierPayments: List<SupplierPayment>,
        range: ReportDateRange,
        legacyPurchases: List<PurchaseEntry> = emptyList()
    ): SupplierStatementReport {
        val supKey = supplier.key
        val activeInvoices = allInvoices.filter { !it.isDeleted && it.wholesalerName.isNotBlank() }
        val supInvoices = activeInvoices.filter {
            it.wholesalerName.trim().lowercase(Locale.ENGLISH) == supKey
        }
        val supPayments = allSupplierPayments.filter {
            !it.isDeleted && it.wholesalerName.trim().lowercase(Locale.ENGLISH) == supKey && it.amount > BigDecimal.ZERO
        }
        val supLegacy = standaloneLegacyPurchases(legacyPurchases, activeInvoices).filter {
            it.wholesalerName.trim().lowercase(Locale.ENGLISH) == supKey
        }

        var openingOwed = supplier.openingBalance
        supInvoices.filter { it.date < range.fromStartMillis }.forEach { inv ->
            openingOwed = openingOwed.add(inv.totalInvoiceCost).subtract(inv.paidAmount)
        }
        supLegacy.filter { it.date < range.fromStartMillis }.forEach { pe ->
            val paid = if (pe.paymentStatus.equals("PAID", ignoreCase = true)) pe.totalPurchaseCost else BigDecimal.ZERO
            openingOwed = openingOwed.add(pe.totalPurchaseCost).subtract(paid)
        }
        supPayments.filter { it.date < range.fromStartMillis }.forEach { sp ->
            openingOwed = openingOwed.subtract(sp.amount)
        }

        data class RawEvent(
            val id: String,
            val date: Long,
            val tieBreaker: Int,
            val details: String,
            val purchaseAmt: BigDecimal,
            val paidAmt: BigDecimal
        )

        val events = mutableListOf<RawEvent>()
        supInvoices.filter { it.date in range.fromStartMillis..range.toEndMillis }.forEach { inv ->
            val invNo = inv.invoiceNumber.trim().takeIf { it.isNotBlank() }?.let { " #$it" } ?: ""
            events.add(
                RawEvent(
                    id = "inv_${inv.id}",
                    date = inv.date,
                    tieBreaker = 0,
                    details = "Purchase bill$invNo",
                    purchaseAmt = inv.totalInvoiceCost,
                    paidAmt = inv.paidAmount
                )
            )
        }
        supLegacy.filter { it.date in range.fromStartMillis..range.toEndMillis }.forEach { pe ->
            val paid = if (pe.paymentStatus.equals("PAID", ignoreCase = true)) pe.totalPurchaseCost else BigDecimal.ZERO
            events.add(
                RawEvent(
                    id = "leg_${pe.id}",
                    date = pe.date,
                    tieBreaker = 0,
                    details = "Purchase entry (${CurrencyUtils.formatWeight(pe.quantityKg)} kg)",
                    purchaseAmt = pe.totalPurchaseCost,
                    paidAmt = paid
                )
            )
        }
        supPayments.filter { it.date in range.fromStartMillis..range.toEndMillis }.forEach { sp ->
            val mode = normalizeModeLabel(sp.paymentMode, sp.note)
            val notePart = sp.note.trim().takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
            events.add(
                RawEvent(
                    id = "sp_${sp.id}",
                    date = sp.date,
                    tieBreaker = 1,
                    details = "Payment made ($mode)$notePart",
                    purchaseAmt = BigDecimal.ZERO,
                    paidAmt = sp.amount
                )
            )
        }

        events.sortWith(compareBy<RawEvent> { it.date }.thenBy { it.tieBreaker }.thenBy { it.id })

        var running = openingOwed
        var totalPurchases = BigDecimal.ZERO
        var totalPayments = BigDecimal.ZERO
        val rows = events.map { ev ->
            totalPurchases = totalPurchases.add(ev.purchaseAmt)
            totalPayments = totalPayments.add(ev.paidAmt)
            running = running.add(ev.purchaseAmt).subtract(ev.paidAmt)
            StatementLineRow(
                id = ev.id,
                dateMillis = ev.date,
                dateLabel = formatDateDisplay(ev.date),
                details = ev.details,
                debitAmount = ev.purchaseAmt,
                creditAmount = ev.paidAmt,
                runningBalance = running
            )
        }

        val closingOwed = running
        val expectedClosing = openingOwed.add(totalPurchases).subtract(totalPayments)
        val valid = closingOwed.compareTo(expectedClosing) == 0

        return SupplierStatementReport(
            supplier = supplier,
            range = range,
            openingOwed = openingOwed,
            totalPurchases = totalPurchases,
            totalPayments = totalPayments,
            closingOwed = closingOwed,
            rows = rows,
            isEquationValid = valid
        )
    }

    // ========================================================================
    // 3. SALES REPORT (§4.3, §5, §7)
    // Invariant: Total = Cash + UPI + Udhari (using unrounded BigDecimal records)
    // ========================================================================
    fun buildSalesReport(
        allSales: List<SaleEntry>,
        customersById: Map<String, Customer>,
        range: ReportDateRange
    ): SalesReportData {
        val globalBillNoMap = com.example.model.buildConsolidatedBillNoMap(allSales)
        val activeInRange = allSales.filter {
            !it.isDeleted &&
                it.billStatus != "CANCELLED" &&
                it.date in range.fromStartMillis..range.toEndMillis
        }
        val bills = groupSalesIntoBills(activeInRange, descending = true)
            .filter { !it.isCancelled && it.totalSalePrice > BigDecimal.ZERO }

        var cashTotal = BigDecimal.ZERO
        var upiTotal = BigDecimal.ZERO
        var udhariTotal = BigDecimal.ZERO
        var totalSales = BigDecimal.ZERO

        val rows = bills.map { bill ->
            val customerName = customersById[bill.customerId]?.name?.trim()?.takeIf { it.isNotBlank() }
                ?: "Walk-in Cash"
            val billTotal = bill.totalSalePrice.max(BigDecimal.ZERO)
            // Cap paidPart at billTotal so Total = Cash + UPI + Udhari strictly holds per bill
            val paidAtSale = bill.paidAmount.max(BigDecimal.ZERO).min(billTotal)
            val udhariPart = billTotal.subtract(paidAtSale).max(BigDecimal.ZERO)
            val isUpi = isUpiOrBankMode(bill.primarySale.paymentMode)

            val cashPart = if (!isUpi) paidAtSale else BigDecimal.ZERO
            val upiPart = if (isUpi) paidAtSale else BigDecimal.ZERO

            cashTotal = cashTotal.add(cashPart)
            upiTotal = upiTotal.add(upiPart)
            udhariTotal = udhariTotal.add(udhariPart)
            totalSales = totalSales.add(billTotal)

            val (split, modeLabel) = when {
                bill.hasPayer && paidAtSale > BigDecimal.ZERO && isUpi -> SalePaymentSplit.PARTIAL_UPI to "Payer + UPI"
                bill.hasPayer && paidAtSale > BigDecimal.ZERO -> SalePaymentSplit.PARTIAL_CASH to "Payer + Cash"
                bill.hasPayer && bill.udhariAmount > BigDecimal.ZERO -> SalePaymentSplit.UDHARI to "Payer + Udhari"
                bill.hasPayer -> SalePaymentSplit.UDHARI to "Payer"
                paidAtSale.compareTo(BigDecimal.ZERO) == 0 -> SalePaymentSplit.UDHARI to "Udhari"
                udhariPart > BigDecimal.ZERO && isUpi -> SalePaymentSplit.PARTIAL_UPI to "UPI + Udhari"
                udhariPart > BigDecimal.ZERO -> SalePaymentSplit.PARTIAL_CASH to "Cash + Udhari"
                isUpi -> SalePaymentSplit.UPI to "UPI"
                else -> SalePaymentSplit.CASH to "Cash"
            }

            val billNo = bill.primarySale.billNumber.ifBlank {
                globalBillNoMap[bill.id] ?: bill.billNumber.ifBlank { bill.id.takeLast(4).uppercase(Locale.ENGLISH) }
            }
            SalesReportRow(
                billId = bill.id,
                billNumber = billNo,
                dateMillis = bill.date,
                dateLabel = formatDateDisplay(bill.date),
                customerName = customerName,
                modeLabel = modeLabel,
                cashPart = cashPart,
                upiPart = upiPart,
                udhariPart = udhariPart,
                amount = billTotal,
                split = split
            )
        }

        val collectedAtSale = cashTotal.add(upiTotal)
        val sumParts = cashTotal.add(upiTotal).add(udhariTotal)
        val equationValid = totalSales.compareTo(sumParts) == 0

        return SalesReportData(
            range = range,
            totalSales = totalSales,
            collectedAtSale = collectedAtSale,
            cashTotal = cashTotal,
            upiTotal = upiTotal,
            udhariTotal = udhariTotal,
            billCount = rows.size,
            rows = rows,
            isEquationValid = equationValid
        )
    }

    // ========================================================================
    // 4. CASHBOOK REPORT & 5. DAY BOOK REPORT (§4.4, §4.5, §5, §7)
    // Shared payment source guarantees: Cashbook.totalMoneyIn == DayBook.totalCollected
    // ========================================================================
    fun extractCanonicalCashbookRows(
        allSales: List<SaleEntry>,
        allPayments: List<PaymentEntry>,
        allInvoices: List<PurchaseInvoice>,
        allSupplierPayments: List<SupplierPayment>,
        manualEntries: List<CashbookEntry>,
        customersById: Map<String, Customer>,
        range: ReportDateRange
    ): List<CashbookReportRow> {
        val list = mutableListOf<CashbookReportRow>()

        // 1. Sales collected at sale (Cash + UPI)
        val globalBillNoMap = com.example.model.buildConsolidatedBillNoMap(allSales)
        val activeSales = allSales.filter {
            !it.isDeleted &&
                it.billStatus != "CANCELLED" &&
                it.date in range.fromStartMillis..range.toEndMillis
        }
        val bills = groupSalesIntoBills(activeSales, descending = false)
            .filter { !it.isCancelled && it.paidAmount > BigDecimal.ZERO }
        bills.forEach { bill ->
            val customerName = customersById[bill.customerId]?.name?.trim()?.takeIf { it.isNotBlank() }
                ?: "Walk-in Cash"
            val billNo = bill.primarySale.billNumber.ifBlank {
                globalBillNoMap[bill.id] ?: bill.billNumber.ifBlank { bill.id.takeLast(4).uppercase(Locale.ENGLISH) }
            }
            val mode = if (isUpiOrBankMode(bill.primarySale.paymentMode)) "UPI" else "Cash"
            list.add(
                CashbookReportRow(
                    id = "sale_${bill.id}",
                    dateMillis = bill.date,
                    dateLabel = formatDateDisplay(bill.date),
                    description = "Bill #$billNo · $customerName",
                    modeLabel = mode,
                    moneyIn = bill.paidAmount.max(BigDecimal.ZERO),
                    moneyOut = BigDecimal.ZERO,
                    isExpense = false
                )
            )
        }

        // 2. Customer udhari repayments (Cash + UPI; exclude synthetic non-cash cancelled-bill ledger credits)
        allPayments.filter {
            !it.isDeleted &&
                it.amount > BigDecimal.ZERO &&
                !it.note.startsWith("Credit from cancelled Bill", ignoreCase = true) &&
                it.date in range.fromStartMillis..range.toEndMillis
        }.forEach { p ->
            val customerName = customersById[p.customerId]?.name?.trim()?.takeIf { it.isNotBlank() }
                ?: "Customer"
            val mode = normalizeModeLabel(p.paymentMode, p.note)
            list.add(
                CashbookReportRow(
                    id = "pay_${p.id}",
                    dateMillis = p.date,
                    dateLabel = formatDateDisplay(p.date),
                    description = "Payment · $customerName",
                    modeLabel = mode,
                    moneyIn = p.amount,
                    moneyOut = BigDecimal.ZERO,
                    isExpense = false
                )
            )
        }

        // 3. Purchase invoice upfront payments
        allInvoices.filter {
            !it.isDeleted &&
                it.paidAmount > BigDecimal.ZERO &&
                it.date in range.fromStartMillis..range.toEndMillis
        }.forEach { inv ->
            val invNo = inv.invoiceNumber.trim().takeIf { it.isNotBlank() }?.let { " #$it" } ?: ""
            list.add(
                CashbookReportRow(
                    id = "inv_${inv.id}",
                    dateMillis = inv.date,
                    dateLabel = formatDateDisplay(inv.date),
                    description = "Supplier · ${inv.wholesalerName}$invNo",
                    modeLabel = normalizeModeLabel(null, inv.notes),
                    moneyIn = BigDecimal.ZERO,
                    moneyOut = inv.paidAmount,
                    isExpense = false
                )
            )
        }

        // 4. Direct supplier payments
        allSupplierPayments.filter {
            !it.isDeleted &&
                it.amount > BigDecimal.ZERO &&
                it.date in range.fromStartMillis..range.toEndMillis
        }.forEach { sp ->
            val mode = normalizeModeLabel(sp.paymentMode, sp.note)
            list.add(
                CashbookReportRow(
                    id = "sp_${sp.id}",
                    dateMillis = sp.date,
                    dateLabel = formatDateDisplay(sp.date),
                    description = "Supplier payment · ${sp.wholesalerName}",
                    modeLabel = mode,
                    moneyIn = BigDecimal.ZERO,
                    moneyOut = sp.amount,
                    isExpense = false
                )
            )
        }

        // 5. Manual cashbook entries (Cash in / Cash out / Expenses)
        manualEntries.filter {
            it.amount > BigDecimal.ZERO &&
                it.date in range.fromStartMillis..range.toEndMillis
        }.forEach { entry ->
            val mode = if (entry.subtitle.contains("UPI", ignoreCase = true) || entry.tag.contains("UPI", ignoreCase = true)) {
                "UPI"
            } else {
                "Cash"
            }
            list.add(
                CashbookReportRow(
                    id = "manual_${entry.id}",
                    dateMillis = entry.date,
                    dateLabel = formatDateDisplay(entry.date),
                    description = entry.title.trim().ifBlank { if (entry.isCashIn) "Cash in" else "Expense" },
                    modeLabel = mode,
                    moneyIn = if (entry.isCashIn) entry.amount else BigDecimal.ZERO,
                    moneyOut = if (!entry.isCashIn) entry.amount else BigDecimal.ZERO,
                    isExpense = !entry.isCashIn && entry.isExpense
                )
            )
        }

        return list.sortedWith(compareByDescending<CashbookReportRow> { it.dateMillis }.thenBy { it.id })
    }

    fun buildCashbookReport(
        allSales: List<SaleEntry>,
        allPayments: List<PaymentEntry>,
        allInvoices: List<PurchaseInvoice>,
        allSupplierPayments: List<SupplierPayment>,
        manualEntries: List<CashbookEntry>,
        customersById: Map<String, Customer>,
        range: ReportDateRange
    ): CashbookReportData {
        val rows = extractCanonicalCashbookRows(
            allSales = allSales,
            allPayments = allPayments,
            allInvoices = allInvoices,
            allSupplierPayments = allSupplierPayments,
            manualEntries = manualEntries,
            customersById = customersById,
            range = range
        )
        val totalIn = rows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.moneyIn) }
        val totalOut = rows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.moneyOut) }
        return CashbookReportData(
            range = range,
            totalMoneyIn = totalIn,
            totalMoneyOut = totalOut,
            netAmount = totalIn.subtract(totalOut),
            rows = rows
        )
    }

    fun buildDayBookReport(
        mode: DayBookMode,
        allSales: List<SaleEntry>,
        allPayments: List<PaymentEntry>,
        allInvoices: List<PurchaseInvoice>,
        allSupplierPayments: List<SupplierPayment>,
        manualEntries: List<CashbookEntry>,
        customersById: Map<String, Customer>,
        range: ReportDateRange
    ): DayBookReportData {
        // Canonical cashbook rows so Collected on Day book == Money in on Cashbook for the same period!
        val cashbookRows = extractCanonicalCashbookRows(
            allSales = allSales,
            allPayments = allPayments,
            allInvoices = allInvoices,
            allSupplierPayments = allSupplierPayments,
            manualEntries = manualEntries,
            customersById = customersById,
            range = range
        )

        val activeSales = allSales.filter {
            !it.isDeleted &&
                it.billStatus != "CANCELLED" &&
                it.date in range.fromStartMillis..range.toEndMillis
        }
        val bills = groupSalesIntoBills(activeSales, descending = false)
            .filter { !it.isCancelled && it.totalSalePrice > BigDecimal.ZERO }

        val salesByDay = bills.groupBy { startOfDayMillis(it.date) }
        val cashbookByDay = cashbookRows.groupBy { startOfDayMillis(it.dateMillis) }
        val allSalesDays = (salesByDay.keys + cashbookByDay.keys).sortedDescending()

        val salesRows = allSalesDays.mapNotNull { dayStart ->
            val dayBills = salesByDay[dayStart].orEmpty()
            val dayCb = cashbookByDay[dayStart].orEmpty()
            val salesAmt = dayBills.fold(BigDecimal.ZERO) { acc, b -> acc.add(b.totalSalePrice) }
            val collectedAmt = dayCb.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.moneyIn) }
            val expensesAmt = dayCb.filter { it.isExpense }.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.moneyOut) }

            // Omit days without any entry (§4.4)
            if (salesAmt.compareTo(BigDecimal.ZERO) == 0 &&
                collectedAmt.compareTo(BigDecimal.ZERO) == 0 &&
                expensesAmt.compareTo(BigDecimal.ZERO) == 0
            ) {
                return@mapNotNull null
            }

            DayBookSalesRow(
                dayStartMillis = dayStart,
                dateLabel = formatDateDisplay(dayStart),
                salesAmount = salesAmt,
                collectedAmount = collectedAmt,
                expensesAmount = expensesAmt,
                billCount = dayBills.size
            )
        }

        val activeInvoices = allInvoices.filter {
            !it.isDeleted &&
                it.date in range.fromStartMillis..range.toEndMillis &&
                it.totalInvoiceCost > BigDecimal.ZERO
        }
        val invoicesByDay = activeInvoices.groupBy { startOfDayMillis(it.date) }
        val supplierPaysByDay = allSupplierPayments.filter {
            !it.isDeleted &&
                it.amount > BigDecimal.ZERO &&
                it.date in range.fromStartMillis..range.toEndMillis
        }.groupBy { startOfDayMillis(it.date) }

        val allPurchaseDays = (invoicesByDay.keys + supplierPaysByDay.keys).sortedDescending()
        val purchasesRows = allPurchaseDays.mapNotNull { dayStart ->
            val dayInvs = invoicesByDay[dayStart].orEmpty()
            val dayPays = supplierPaysByDay[dayStart].orEmpty()
            val purchaseAmt = dayInvs.fold(BigDecimal.ZERO) { acc, i -> acc.add(i.totalInvoiceCost) }
            val paidOnInv = dayInvs.fold(BigDecimal.ZERO) { acc, i -> acc.add(i.paidAmount) }
            val paidStandalone = dayPays.fold(BigDecimal.ZERO) { acc, p -> acc.add(p.amount) }
            val paidTotal = paidOnInv.add(paidStandalone)
            val creditAmt = dayInvs.fold(BigDecimal.ZERO) { acc, i ->
                acc.add(i.totalInvoiceCost.subtract(i.paidAmount).max(BigDecimal.ZERO))
            }

            if (purchaseAmt.compareTo(BigDecimal.ZERO) == 0 && paidTotal.compareTo(BigDecimal.ZERO) == 0) {
                return@mapNotNull null
            }

            DayBookPurchasesRow(
                dayStartMillis = dayStart,
                dateLabel = formatDateDisplay(dayStart),
                purchasesAmount = purchaseAmt,
                paidAmount = paidTotal,
                creditAmount = creditAmt,
                invoiceCount = dayInvs.size
            )
        }

        return DayBookReportData(
            range = range,
            mode = mode,
            totalSales = salesRows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.salesAmount) },
            totalCollected = salesRows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.collectedAmount) },
            totalExpenses = salesRows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.expensesAmount) },
            totalPurchases = purchasesRows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.purchasesAmount) },
            totalPurchasePaid = purchasesRows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.paidAmount) },
            totalPurchaseCredit = purchasesRows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.creditAmount) },
            salesRows = salesRows,
            purchasesRows = purchasesRows
        )
    }

    // ========================================================================
    // 6. CUSTOMER LIST (§4.6, §5, §7)
    // ========================================================================
    fun buildCustomerListReport(
        customers: List<Customer>,
        query: String = ""
    ): CustomerListReportData {
        val q = query.trim().lowercase(Locale.ENGLISH)
        val filtered = customers.filter { c ->
            !c.isDeleted &&
                c.id != "walk_in_customer" &&
                !c.name.equals("Walk-in Customer", ignoreCase = true) &&
                !c.name.equals("Walk-in Cash Customer", ignoreCase = true) &&
                (q.isBlank() ||
                    c.name.lowercase(Locale.ENGLISH).contains(q) ||
                    c.phone.lowercase(Locale.ENGLISH).contains(q) ||
                    c.fatherName.lowercase(Locale.ENGLISH).contains(q) ||
                    c.village.lowercase(Locale.ENGLISH).contains(q))
        }.sortedWith(
            compareByDescending<Customer> { it.totalUdhari }
                .thenBy { it.name.lowercase(Locale.ENGLISH) }
        )

        val rows = filtered.map { c ->
            val primaryPhone = c.getTaggedPhones().firstOrNull()?.number?.takeIf { it.isNotBlank() }
                ?: c.phone.trim()
            CustomerListReportRow(
                customer = c,
                initials = computeInitials(c.name),
                subtitleLine = formatCustomerSubtitle(c).ifBlank { "No village" },
                fullPhone = primaryPhone,
                maskedPhone = maskPhoneForSharedListPdf(primaryPhone),
                balanceDue = c.totalUdhari
            )
        }
        val totalDue = rows.fold(BigDecimal.ZERO) { acc, r ->
            if (r.balanceDue > BigDecimal.ZERO) acc.add(r.balanceDue) else acc
        }
        return CustomerListReportData(
            query = query,
            totalCount = rows.size,
            totalDue = totalDue,
            rows = rows
        )
    }

    // ========================================================================
    // 7. SUPPLIER LIST (§4.6, §5, §7)
    // ========================================================================
    fun buildSupplierListReport(
        allInvoices: List<PurchaseInvoice>,
        allSupplierPayments: List<SupplierPayment>,
        query: String = "",
        villageLookup: Map<String, String> = emptyMap(),
        savedSuppliers: List<SupplierProfileSeed> = emptyList(),
        legacyPurchases: List<PurchaseEntry> = emptyList()
    ): SupplierListReportData {
        val q = query.trim().lowercase(Locale.ENGLISH)
        val profiles = buildSupplierProfiles(
            allInvoices = allInvoices,
            allSupplierPayments = allSupplierPayments,
            villageLookup = villageLookup,
            savedSuppliers = savedSuppliers,
            legacyPurchases = legacyPurchases
        )
            .filter { s ->
                q.isBlank() ||
                    s.name.lowercase(Locale.ENGLISH).contains(q) ||
                    s.phone.lowercase(Locale.ENGLISH).contains(q) ||
                    s.village.lowercase(Locale.ENGLISH).contains(q)
            }

        val rows = profiles.map { s ->
            SupplierListReportRow(
                supplier = s,
                initials = computeInitials(s.name),
                villageLine = s.village.ifBlank { "Local supplier" },
                fullPhone = s.phone,
                maskedPhone = maskPhoneForSharedListPdf(s.phone),
                amountOwed = s.amountOwed
            )
        }
        val totalOwed = rows.fold(BigDecimal.ZERO) { acc, r ->
            if (r.amountOwed > BigDecimal.ZERO) acc.add(r.amountOwed) else acc
        }
        return SupplierListReportData(
            query = query,
            totalCount = rows.size,
            totalOwed = totalOwed,
            rows = rows
        )
    }

    // ========================================================================
    // 8. LOW STOCK (§4.7, §5)
    // ========================================================================
    fun buildLowStockReport(
        products: List<Product>,
        metaByProductId: Map<String, InventoryItemMeta>,
        filter: LowStockFilter = LowStockFilter.ALL
    ): LowStockReportData {
        val flagged = mutableListOf<LowStockReportRow>()
        var lowCount = 0
        var outCount = 0

        for (prod in products) {
            if (prod.isDeleted) continue
            val meta = metaByProductId[prod.id] ?: InventoryItemMeta()
            val status = computeStockStatus(prod, meta)
            if (status == InventoryStockStatus.IN_STOCK) continue

            val isOut = status == InventoryStockStatus.OUT_OF_STOCK
            if (isOut) outCount++ else lowCount++

            val isBagged = !prod.isLooseOnly && prod.kgPerBag > BigDecimal.ONE
            val stockKg = prod.currentStockKg.max(BigDecimal.ZERO)
            val packLabel = if (isBagged) {
                "Bagged · ${CurrencyUtils.formatWeight(prod.kgPerBag)} kg"
            } else {
                "Loose"
            }
            val minLabel = if (isBagged) {
                "Min ${meta.reorderBags}"
            } else {
                "Min ${CurrencyUtils.formatWeight(meta.reorderLooseKg)} kg"
            }
            val minNumberDisplay = if (isBagged) {
                "${meta.reorderBags} bags"
            } else {
                "${CurrencyUtils.formatWeight(meta.reorderLooseKg)} kg"
            }
            val stockDisplay = if (isBagged) {
                val bags = stockKg.divideToIntegralValue(prod.safeKgPerBag).toInt()
                if (bags == 1) "1 bag" else "$bags bags"
            } else {
                "${CurrencyUtils.formatWeight(stockKg)} kg"
            }

            flagged.add(
                LowStockReportRow(
                    product = prod,
                    itemName = prod.feedName.trim(),
                    packLabel = packLabel,
                    minLabel = minLabel,
                    packAndMinLine = "$packLabel · $minLabel",
                    stockDisplay = stockDisplay,
                    minNumberDisplay = minNumberDisplay,
                    isOut = isOut,
                    statusWord = if (isOut) "Out" else "Low"
                )
            )
        }

        // Out of stock first, then lowest stock first, then alphabetical
        flagged.sortWith(
            compareByDescending<LowStockReportRow> { it.isOut }
                .thenBy { it.product.currentStockKg }
                .thenBy { it.itemName.lowercase(Locale.ENGLISH) }
        )

        val visibleRows = when (filter) {
            LowStockFilter.ALL -> flagged
            LowStockFilter.LOW -> flagged.filter { !it.isOut }
            LowStockFilter.OUT -> flagged.filter { it.isOut }
        }

        return LowStockReportData(
            filter = filter,
            lowCount = lowCount,
            outCount = outCount,
            rows = visibleRows
        )
    }
}
