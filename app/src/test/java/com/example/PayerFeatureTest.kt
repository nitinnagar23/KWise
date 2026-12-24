package com.example

import com.example.model.Customer
import com.example.model.PaymentEntry
import com.example.model.SaleEntry
import com.example.model.groupSalesIntoBills
import com.example.reports.ReportDateRange
import com.example.reports.ReportExportBuilders
import com.example.reports.ReportShopHeaderInfo
import com.example.reports.ReportsDataEngine
import com.example.ui.billing.BillPaymentType
import com.example.ui.billing.PayerLogic
import com.example.ui.billing.PayerRestPaymentMode
import com.example.ui.billing.canProceedToSaveBill
import com.example.ui.ledger.buildCustomerAccountHistory
import com.example.ui.ledger.buildCustomerLedgerRows
import com.example.ui.ledger.formatCustomerBillPaymentCaption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.util.Calendar
import java.util.Locale

/**
 * Comprehensive JVM unit tests verifying all 15 checklist requirements of
 * KhataWise Payer Guidelines (v1.0).
 */
class PayerFeatureTest {

    private fun dateMillis(year: Int, month1Based: Int, day: Int, hour: Int = 12): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1Based - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun decRange(year: Int = 2026): ReportDateRange {
        val from = dateMillis(year, 12, 1, 0)
        val to = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 31)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
        val (display, tag) = ReportsDataEngine.formatDateRangeLabel(from, to)
        return ReportDateRange(from, to, display, tag)
    }

    private fun makeCustomer(
        id: String,
        name: String,
        fatherName: String = "",
        openingUdhari: BigDecimal = BigDecimal.ZERO,
        perCustomerLimit: BigDecimal? = null,
        totalLimit: BigDecimal? = null,
        monthEndDay: Int? = null
    ): Customer {
        val meta = Customer.serializeCustomerMeta(
            phones = listOf(com.example.model.TaggedMobileNumber("9000000001", "Self")),
            openingUdhari = openingUdhari,
            payerPerCustomerLimit = perCustomerLimit,
            payerTotalLimit = totalLimit,
            payerMonthEndDay = monthEndDay
        )
        return Customer(
            id = id,
            name = name,
            fatherName = fatherName,
            village = "Village A",
            phone = "9000000001",
            phonesJson = meta
        )
    }

    private fun makeSale(
        id: String,
        billNumber: String,
        customerId: String,
        date: Long,
        total: String,
        paid: String = "0",
        payerCustomerId: String = "",
        payerAmount: String = "0",
        paymentMode: String = "CASH"
    ): SaleEntry {
        val tot = BigDecimal(total)
        val p = BigDecimal(paid)
        val payAmt = BigDecimal(payerAmount)
        val udh = tot.subtract(p).subtract(payAmt).max(BigDecimal.ZERO)
        val status = when {
            udh.compareTo(BigDecimal.ZERO) == 0 -> com.example.model.PaymentStatus.PAID
            p.add(payAmt) > BigDecimal.ZERO -> com.example.model.PaymentStatus.PARTIAL
            else -> com.example.model.PaymentStatus.UNPAID
        }
        return SaleEntry(
            id = id,
            billNumber = billNumber,
            customerId = customerId,
            productId = "prod_1",
            quantityKg = BigDecimal("50"),
            pricePerKgAtSale = BigDecimal("32"),
            costPerKgAtSale = BigDecimal("28"),
            totalSalePrice = tot,
            paidAmount = p,
            udhariAmount = udh,
            paymentStatus = status,
            paymentMode = paymentMode,
            soldByUserId = "owner_1",
            date = date,
            payerCustomerId = payerCustomerId,
            payerAmount = payAmt
        )
    }

    // Checklist #1, #2, #3, #13: Payer & split validation + Walk-in blocked + self-payer blocked
    @Test
    fun splitBillValidation_andWalkInExclusion_andSelfPayerBlocked() {
        val payer = makeCustomer("payer_1", "Payer A")
        val cust = makeCustomer("cust_1", "Customer A")
        val total = BigDecimal("1450")

        // Full payer bill: valid
        assertTrue(PayerLogic.isPayerSplitValid(payer, cust, false, total, BigDecimal("1450")))

        // Split bill: ₹1,000 payer + ₹450 rest = ₹1,450
        assertTrue(PayerLogic.isPayerSplitValid(payer, cust, false, total, BigDecimal("1000")))

        // Invalid: payerAmount == 0 or > total or missing payer or self-payer or walk-in
        assertFalse(PayerLogic.isPayerSplitValid(payer, cust, false, total, BigDecimal.ZERO))
        assertFalse(PayerLogic.isPayerSplitValid(payer, cust, false, total, BigDecimal("1500")))
        assertFalse(PayerLogic.isPayerSplitValid(null, cust, false, total, BigDecimal("1000")))
        assertFalse(PayerLogic.isPayerSplitValid(cust, cust, false, total, BigDecimal("1000")))
        assertFalse(PayerLogic.isPayerSplitValid(payer, cust, true, total, BigDecimal("1000")))

        // Save button gating
        assertFalse(
            canProceedToSaveBill(
                validLineCount = 1,
                isWalkInCash = false,
                selectedCustomer = cust,
                hasZeroPriceLine = false,
                isHardBlockedByLimit = false,
                isSaving = false,
                isPayerMode = true,
                isPayerSplitValid = false
            )
        )
        assertTrue(
            canProceedToSaveBill(
                validLineCount = 1,
                isWalkInCash = false,
                selectedCustomer = cust,
                hasZeroPriceLine = false,
                isHardBlockedByLimit = false,
                isSaving = false,
                isPayerMode = true,
                isPayerSplitValid = true
            )
        )
        // Walk-in cash cannot save in payer mode
        assertFalse(
            canProceedToSaveBill(
                validLineCount = 1,
                isWalkInCash = true,
                selectedCustomer = null,
                hasZeroPriceLine = false,
                isHardBlockedByLimit = false,
                isSaving = false,
                isPayerMode = true,
                isPayerSplitValid = true
            )
        )
    }

    // Checklist #4 & #5: No limits, per-customer only, total only, both limits
    @Test
    fun payerLimits_serializationAndLimitLineFormatting() {
        val now = dateMillis(2026, 12, 10)
        val customerA = makeCustomer("c1", "Customer A")
        val noLimitPayer = makeCustomer("p0", "No Limit Payer")
        assertFalse(noLimitPayer.hasAnyPayerLimit())
        val s0 = PayerLogic.computePayerLimitStatus(noLimitPayer, "c1", emptyList(), now)
        assertNull(PayerLogic.formatLimitLine("Customer A", s0))
        assertNull(PayerLogic.evaluatePayerLimitWarning(noLimitPayer, customerA, BigDecimal("5000"), s0))

        val perCustOnly = makeCustomer("p1", "Payer A", perCustomerLimit = BigDecimal("5000"))
        assertEquals(BigDecimal("5000"), perCustOnly.getPayerPerCustomerLimit())
        assertNull(perCustOnly.getPayerTotalLimit())
        val s1 = PayerLogic.computePayerLimitStatus(perCustOnly, "c1", emptyList(), now)
        assertEquals("Customer A limit left ₹5,000", PayerLogic.formatLimitLine("Customer A", s1))

        val totalOnly = makeCustomer("p2", "Payer B", totalLimit = BigDecimal("25000"))
        assertNull(totalOnly.getPayerPerCustomerLimit())
        assertEquals(BigDecimal("25000"), totalOnly.getPayerTotalLimit())
        val s2 = PayerLogic.computePayerLimitStatus(totalOnly, "c1", emptyList(), now)
        assertEquals("Total left ₹25,000", PayerLogic.formatLimitLine("Customer A", s2))

        val both = makeCustomer(
            "p3",
            "Payer A",
            perCustomerLimit = BigDecimal("5000"),
            totalLimit = BigDecimal("25000"),
            monthEndDay = 14
        )
        assertEquals(14, both.getPayerMonthEndDay())
        val priorSale = makeSale(
            id = "s1",
            billNumber = "1001",
            customerId = "c1",
            date = dateMillis(2026, 12, 2),
            total = "1600",
            payerCustomerId = "p3",
            payerAmount = "1600"
        )
        val s3 = PayerLogic.computePayerLimitStatus(both, "c1", listOf(priorSale), now)
        assertEquals("Customer A limit left ₹3,400 · Total left ₹23,400", PayerLogic.formatLimitLine("Customer A", s3))
    }

    // Checklist #6: Limit exceeded warning (soft warning, non-blocking)
    @Test
    fun limitExceeded_producesExactWarningCopy() {
        val now = dateMillis(2026, 12, 10)
        val payer = makeCustomer("p1", "Payer A", perCustomerLimit = BigDecimal("2000"), totalLimit = BigDecimal("10000"))
        val customerA = makeCustomer("c1", "Customer A")
        val existing = makeSale("s1", "1001", "c1", dateMillis(2026, 12, 5), "1500", payerCustomerId = "p1", payerAmount = "1500")
        val status = PayerLogic.computePayerLimitStatus(payer, "c1", listOf(existing), now)
        val warning = PayerLogic.evaluatePayerLimitWarning(payer, customerA, BigDecimal("1000"), status)
        assertNotNull(warning)
        assertEquals("Over Customer A's limit", warning!!.title)
        assertTrue(warning.isPerCustomer)
        assertEquals(BigDecimal("500"), warning.overAmount)
    }

    // Checklist #7: Custom month end day resets on day + 1, clamps Feb
    @Test
    fun customMonthEndDay_resetsOnNextDay_andClampsFebruary() {
        // Month ends on 14 -> on Dec 10, cycle is Nov 15 .. Dec 14
        val dec10 = dateMillis(2026, 12, 10)
        val c1 = PayerLogic.computePayerMonthCycle(14, dec10)
        assertTrue(dateMillis(2026, 11, 15, 0) <= c1.startMillis && c1.startMillis <= dateMillis(2026, 11, 15, 1))
        assertTrue(dateMillis(2026, 12, 14, 23) <= c1.endMillis)

        // On Dec 15 (the day after 14), cycle resets to Dec 15 .. Jan 14
        val dec15 = dateMillis(2026, 12, 15)
        val c2 = PayerLogic.computePayerMonthCycle(14, dec15)
        assertTrue(dateMillis(2026, 12, 15, 0) <= c2.startMillis && c2.startMillis <= dateMillis(2026, 12, 15, 1))
        assertTrue(dateMillis(2027, 1, 14, 23) <= c2.endMillis)

        // Bill on Dec 10 is NOT counted in the Dec 15 .. Jan 14 cycle
        val payer = makeCustomer("p1", "Payer A", totalLimit = BigDecimal("5000"), monthEndDay = 14)
        val oldBill = makeSale("s1", "1001", "c1", dec10, "3000", payerCustomerId = "p1", payerAmount = "3000")
        val statusAfterReset = PayerLogic.computePayerLimitStatus(payer, "c1", listOf(oldBill), dec15)
        assertEquals(BigDecimal.ZERO, statusAfterReset.totalUsed)

        // Feb clamping: custom end day 31 in non-leap year 2026 -> Feb 28
        val feb10 = dateMillis(2026, 2, 10)
        val febCycle = PayerLogic.computePayerMonthCycle(31, feb10)
        val endCal = Calendar.getInstance().apply { timeInMillis = febCycle.endMillis }
        assertEquals(Calendar.FEBRUARY, endCal.get(Calendar.MONTH))
        assertEquals(28, endCal.get(Calendar.DAY_OF_MONTH))
    }

    // Checklist #8: Payer's own udhari purchases count toward total limit; own cash purchases do NOT
    @Test
    fun payerOwnPurchases_udhariCountsTowardTotalLimit_cashDoesNot() {
        val now = dateMillis(2026, 12, 10)
        val payer = makeCustomer("p1", "Payer A", totalLimit = BigDecimal("10000"))

        val coveredBill = makeSale("s1", "1001", "c1", dateMillis(2026, 12, 2), "1600", payerCustomerId = "p1", payerAmount = "1600")
        val ownUdhariBill = makeSale("s2", "1002", "p1", dateMillis(2026, 12, 4), "2000", paid = "0", paymentMode = "UDHARI")
        val ownCashBill = makeSale("s3", "1003", "p1", dateMillis(2026, 12, 5), "3500", paid = "3500", paymentMode = "CASH")

        val status = PayerLogic.computePayerLimitStatus(
            payer = payer,
            targetCustomerId = "c1",
            allSales = listOf(coveredBill, ownUdhariBill, ownCashBill),
            nowMillis = now
        )
        // 1600 (covered) + 2000 (own udhari) = 3600; 3500 cash NOT counted
        assertEquals(BigDecimal("3600"), status.totalUsed)
        assertEquals(BigDecimal("6400"), status.totalLeft)
    }

    // Checklist #2 & #14: Customer Account (covered customer) shows Paid by sub-lines, unchanged Due, and monthly Paid by payers
    @Test
    fun coveredCustomerAccount_sublinesDueExclusion_andMonthlyPaidByPayers() {
        val payer = makeCustomer("p1", "Payer A")
        val customerA = makeCustomer("c1", "Customer A", fatherName = "Guardian A")
        val customersById = mapOf(payer.id to payer, customerA.id to customerA)

        val fullPayerSale = makeSale(
            id = "s1",
            billNumber = "1041",
            customerId = "c1",
            date = dateMillis(2026, 12, 2),
            total = "1600",
            paid = "0",
            payerCustomerId = "p1",
            payerAmount = "1600",
            paymentMode = "PAYER"
        )
        val splitCashSale = makeSale(
            id = "s2",
            billNumber = "1042",
            customerId = "c1",
            date = dateMillis(2026, 12, 5),
            total = "1450",
            paid = "450",
            payerCustomerId = "p1",
            payerAmount = "1000",
            paymentMode = "CASH"
        )
        val splitUnpaidSale = makeSale(
            id = "s3",
            billNumber = "1043",
            customerId = "c1",
            date = dateMillis(2026, 12, 8),
            total = "1200",
            paid = "0",
            payerCustomerId = "p1",
            payerAmount = "800",
            paymentMode = "UDHARI"
        )
        val allSales = listOf(fullPayerSale, splitCashSale, splitUnpaidSale)
        val grouped = groupSalesIntoBills(allSales, descending = true)

        val history = buildCustomerAccountHistory(
            customer = customerA,
            groupedBills = grouped,
            payments = emptyList(),
            billNoMap = emptyMap(),
            isCustomerOverdue = false,
            customersById = customersById,
            nowMillis = dateMillis(2026, 12, 15)
        )

        assertTrue(history.billsSummary.hasAnyPayerBill)
        // Only Customer A's own udhari part (400 from bill 1043) counts toward Customer A's Due
        assertEquals(BigDecimal("400"), history.billsSummary.totalDue)
        // Paid by payers this month: 1600 + 1000 + 800 = 3400
        assertEquals(BigDecimal("3400"), history.billsSummary.paidByPayersThisMonth)

        val byNo = history.billsDesc.associateBy { it.shortBillNo }
        assertEquals("Paid by Payer A", formatCustomerBillPaymentCaption(byNo["1041"]!!))
        assertEquals("Payer A ₹1,000 · Cash ₹450", formatCustomerBillPaymentCaption(byNo["1042"]!!))
        assertEquals("Payer A ₹800 · Unpaid ₹400", formatCustomerBillPaymentCaption(byNo["1043"]!!))

        // Role check (#14): Payer A is a payer; Customer A is not
        assertTrue(PayerLogic.isCustomerAPayer(payer.id, allSales))
        assertFalse(PayerLogic.isCustomerAPayer(customerA.id, allSales))

        // Payer's own ledger rows include covered bills so running balance = 3400
        val payerLedger = buildCustomerLedgerRows(
            customer = payer,
            sales = emptyList(),
            payments = emptyList(),
            payerCoveredSales = allSales,
            customersById = customersById
        )
        assertEquals(3, payerLedger.size)
        assertEquals(BigDecimal("3400"), payerLedger.last().runningBalance)
    }

    // Checklist #9, #10, #11, #15: Payer Statement (app & PDF), oldest-first, own purchase, no bill numbers in PDF, no S/o when blank, Hindi names, equation check
    @Test
    fun payerStatement_appAndPdf_andPeriodOpeningDue_andBlankFatherName_andHindiNames() {
        val payer = makeCustomer("p1", "Payer A", totalLimit = BigDecimal("25000"))
        val customerA = makeCustomer("c1", "Customer A", fatherName = "Guardian A")
        val noFatherCust = makeCustomer("c2", "ग्राहक बी", fatherName = "")
        val customersById = mapOf(payer.id to payer, customerA.id to customerA, noFatherCust.id to noFatherCust)

        // Prior month bill (Nov 20): should land in Opening due for December
        val novCovered = makeSale(
            id = "s_nov",
            billNumber = "1020",
            customerId = "c1",
            date = dateMillis(2026, 11, 20),
            total = "1000",
            payerCustomerId = "p1",
            payerAmount = "1000"
        )
        // Dec 2: covered customer with father name
        val dec2Covered = makeSale(
            id = "s_dec2",
            billNumber = "1041",
            customerId = "c1",
            date = dateMillis(2026, 12, 2),
            total = "1600",
            payerCustomerId = "p1",
            payerAmount = "1600"
        )
        // Dec 5: payer's own udhari purchase
        val dec5Own = makeSale(
            id = "s_dec5",
            billNumber = "1044",
            customerId = "p1",
            date = dateMillis(2026, 12, 5),
            total = "2000",
            paid = "0",
            paymentMode = "UDHARI"
        )
        // Dec 7: payment received from payer
        val dec7Pay = PaymentEntry(
            id = "pay_1",
            customerId = "p1",
            amount = BigDecimal("1500"),
            date = dateMillis(2026, 12, 7),
            note = "[CASH] Part payment",
            paymentMode = "CASH",
            collectedByUserId = "owner_1"
        )
        // Dec 10: covered customer with Hindi name and NO father name
        val dec10Hindi = makeSale(
            id = "s_dec10",
            billNumber = "1050",
            customerId = "c2",
            date = dateMillis(2026, 12, 10),
            total = "900",
            payerCustomerId = "p1",
            payerAmount = "900"
        )

        val range = decRange(2026)
        val report = ReportsDataEngine.buildPayerStatement(
            payer = payer,
            allCustomersById = customersById,
            allSales = listOf(dec10Hindi, dec2Covered, novCovered, dec5Own),
            allPayments = listOf(dec7Pay),
            range = range,
            nowMillis = dateMillis(2026, 12, 15)
        )

        // Opening = 1000, Bills = 1600 + 2000 + 900 = 4500, Paid = 1500, Closing = 4000
        assertEquals(BigDecimal("1000"), report.openingDue)
        assertEquals(BigDecimal("4500"), report.totalBills)
        assertEquals(BigDecimal("1500"), report.totalPaid)
        assertEquals(BigDecimal("4000"), report.closingDue)
        assertTrue(report.isEquationValid)

        // Oldest first order
        assertEquals(4, report.rows.size)
        assertEquals("1041", report.rows[0].billNumber)
        assertEquals("Customer A", report.rows[0].customerName)
        assertEquals("1044", report.rows[1].billNumber)
        assertEquals("Payer A", report.rows[1].customerName) // Own purchase shows payer's own name
        assertTrue(report.rows[1].isOwnPurchase)
        assertTrue(report.rows[2].isPayment)
        assertEquals("Payment received", report.rows[2].customerName)
        assertEquals("1050", report.rows[3].billNumber)
        assertEquals("ग्राहक बी", report.rows[3].customerName)
        assertEquals("", report.rows[3].customerFatherName)

        // Build PDF spec (§5.2)
        val shop = ReportShopHeaderInfo("Sample Shop", "Village A", "9000000001")
        val pdfResult = ReportExportBuilders.buildPayerStatementPdf(report, shop)
        assertTrue(pdfResult.isSuccess)
        val spec = pdfResult.getOrThrow()

        assertEquals("Payer-A_Payer-statement_1Dec-31Dec2026.pdf", spec.fileName)
        assertEquals(13f, spec.rowFontSizePt, 0.01f)
        assertEquals(listOf("Date", "Customer name", "Amount"), spec.columns.map { it.title })
        assertEquals(4, spec.summaryBoxes.size)
        assertEquals(listOf("Opening due", "Bills", "Paid", "Closing due"), spec.summaryBoxes.map { it.label })
        assertEquals("Balance due", spec.finalAmountBox?.label)
        assertEquals("₹4,000", spec.finalAmountBox?.amount)

        // PDF must NOT contain any bill numbers
        val allPdfText = spec.rows.flatten().joinToString(" | ")
        assertFalse(allPdfText.contains("1041"))
        assertFalse(allPdfText.contains("1044"))
        assertFalse(allPdfText.contains("1050"))

        // Row 0 has S/o Guardian A; Row 2 is Payment received with minus sign; Row 3 has Hindi name with NO S/o and NO trailing newline
        assertEquals("Customer A\nS/o Guardian A", spec.rows[0][1])
        assertEquals("Payer A", spec.rows[1][1])
        assertEquals("Payment received", spec.rows[2][1])
        assertEquals("−₹1,500", spec.rows[2][2])
        assertEquals("ग्राहक बी", spec.rows[3][1])
        assertFalse(spec.rows[3][1].contains("S/o"))
        assertFalse(spec.rows[3][1].contains("\n"))

        // Refuses PDF if equation does not hold (§5.3)
        val corrupted = report.copy(closingDue = BigDecimal("9999"))
        assertTrue(ReportExportBuilders.buildPayerStatementPdf(corrupted, shop).isFailure)
    }

    // Checklist #12: Return reduction takes from payer's part first, then customer's part
    @Test
    fun returnAllocation_reducesPayerFirstThenCustomer() {
        // Bill ₹1,500: Payer ₹1,000, Customer cash ₹300, Customer udhari ₹200
        // Partial return of ₹600 -> taken completely from payer (payer becomes ₹400)
        val partial = PayerLogic.computePayerReturnAllocation(
            oldTotal = BigDecimal("1500"),
            oldPayerAmount = BigDecimal("1000"),
            oldCustomerPaid = BigDecimal("300"),
            oldCustomerUdhari = BigDecimal("200"),
            newTotal = BigDecimal("900")
        )
        assertEquals(0, BigDecimal("400").compareTo(partial.newPayerAmount))
        assertEquals(0, BigDecimal("300").compareTo(partial.newCustomerPaid))
        assertEquals(0, BigDecimal("200").compareTo(partial.newCustomerUdhari))

        // Larger return of ₹1,200 (newTotal ₹300) -> payer wiped to ₹0, remaining ₹200 taken from customer udhari
        val larger = PayerLogic.computePayerReturnAllocation(
            oldTotal = BigDecimal("1500"),
            oldPayerAmount = BigDecimal("1000"),
            oldCustomerPaid = BigDecimal("300"),
            oldCustomerUdhari = BigDecimal("200"),
            newTotal = BigDecimal("300")
        )
        assertEquals(0, BigDecimal.ZERO.compareTo(larger.newPayerAmount))
        assertEquals(0, BigDecimal("300").compareTo(larger.newCustomerPaid))
        assertEquals(0, BigDecimal.ZERO.compareTo(larger.newCustomerUdhari))
    }

    // §6 Reports integration: Sales counts full bill total; Cashbook never counts payer part until payer pays
    @Test
    fun reportsIntegration_salesAndCashbookRespectPayerRules() {
        val payer = makeCustomer("p1", "Payer A")
        val customerA = makeCustomer("c1", "Customer A")
        val customersById = mapOf(payer.id to payer, customerA.id to customerA)
        val range = decRange(2026)

        val splitBill = makeSale(
            id = "s1",
            billNumber = "1041",
            customerId = "c1",
            date = dateMillis(2026, 12, 2),
            total = "1450",
            paid = "450",
            payerCustomerId = "p1",
            payerAmount = "1000",
            paymentMode = "CASH"
        )
        val fullPayerBill = makeSale(
            id = "s2",
            billNumber = "1042",
            customerId = "c1",
            date = dateMillis(2026, 12, 3),
            total = "1600",
            paid = "0",
            payerCustomerId = "p1",
            payerAmount = "1600",
            paymentMode = "PAYER"
        )

        // Sales report: full bill total = 1450 + 1600 = 3050; Cash = 450; Udhari = 2600; equation valid
        val salesReport = ReportsDataEngine.buildSalesReport(
            allSales = listOf(splitBill, fullPayerBill),
            customersById = customersById,
            range = range
        )
        assertTrue(salesReport.isEquationValid)
        assertEquals(BigDecimal("3050"), salesReport.totalSales)
        assertEquals(BigDecimal("450"), salesReport.cashTotal)
        assertEquals(BigDecimal("2600"), salesReport.udhariTotal)
        assertEquals("Payer", salesReport.rows.first { it.billNumber == "1042" }.modeLabel)
        assertEquals("Payer + Cash", salesReport.rows.first { it.billNumber == "1041" }.modeLabel)

        // Cashbook BEFORE payer pays: ONLY real cash ₹450 appears (never ₹2,600 payer credit)
        val cbBefore = ReportsDataEngine.buildCashbookReport(
            allSales = listOf(splitBill, fullPayerBill),
            allPayments = emptyList(),
            allInvoices = emptyList(),
            allSupplierPayments = emptyList(),
            manualEntries = emptyList(),
            customersById = customersById,
            range = range
        )
        assertEquals(BigDecimal("450"), cbBefore.totalMoneyIn)

        // Cashbook AFTER payer pays ₹1,500: real money in = 450 + 1500 = 1950
        val payerRepayment = PaymentEntry(
            id = "pay_1",
            customerId = "p1",
            amount = BigDecimal("1500"),
            date = dateMillis(2026, 12, 10),
            note = "[UPI] Settlement",
            paymentMode = "UPI",
            collectedByUserId = "owner_1"
        )
        val cbAfter = ReportsDataEngine.buildCashbookReport(
            allSales = listOf(splitBill, fullPayerBill),
            allPayments = listOf(payerRepayment),
            allInvoices = emptyList(),
            allSupplierPayments = emptyList(),
            manualEntries = emptyList(),
            customersById = customersById,
            range = range
        )
        assertEquals(BigDecimal("1950"), cbAfter.totalMoneyIn)
    }
}
