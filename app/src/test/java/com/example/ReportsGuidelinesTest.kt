package com.example

import com.example.model.Customer
import com.example.model.PaymentEntry
import com.example.model.PaymentStatus
import com.example.model.Product
import com.example.model.PurchaseEntry
import com.example.model.PurchaseInvoice
import com.example.model.SaleEntry
import com.example.model.SupplierPayment
import com.example.reports.DayBookMode
import com.example.reports.LowStockFilter
import com.example.reports.ReportExportBuilders
import com.example.reports.ReportExportEngine
import com.example.reports.ReportShopHeaderInfo
import com.example.reports.ReportsDataEngine
import com.example.reports.StandardReportPeriod
import com.example.reports.SupplierProfileSeed
import com.example.ui.billing.reconcileSaleLineForPreview
import com.example.ui.cashbook.CashbookEntry
import com.example.ui.inventory.InventoryItemMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.util.Calendar

class ReportsGuidelinesTest {

    private val shopHeader = ReportShopHeaderInfo(
        shopName = "Sample Shop",
        villageOrAddress = "Village A",
        phone = "9000000001"
    )

    private fun dateMillis(year: Int, monthOneBased: Int, day: Int, hour: Int = 10): Long {
        return Calendar.getInstance().apply {
            set(year, monthOneBased - 1, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun rangeDec1To9(): com.example.reports.ReportDateRange {
        return ReportsDataEngine.resolveDateRange(
            period = StandardReportPeriod.CUSTOM,
            customFromMillis = dateMillis(2026, 12, 1, 0),
            customToMillis = dateMillis(2026, 12, 9, 23)
        )
    }

    private fun makeSale(
        id: String,
        billNumber: String,
        customerId: String,
        productId: String = "p1",
        quantityKg: BigDecimal = BigDecimal("50"),
        pricePerKg: BigDecimal = BigDecimal("30"),
        totalSalePrice: BigDecimal,
        paidAmount: BigDecimal,
        paymentMode: String = "CASH",
        date: Long,
        isDeleted: Boolean = false,
        billStatus: String = "ACTIVE"
    ): SaleEntry {
        val udhari = totalSalePrice.subtract(paidAmount).max(BigDecimal.ZERO)
        val status = when {
            paidAmount >= totalSalePrice && totalSalePrice > BigDecimal.ZERO -> PaymentStatus.PAID
            paidAmount > BigDecimal.ZERO -> PaymentStatus.PARTIAL
            else -> PaymentStatus.UNPAID
        }
        return SaleEntry(
            id = id,
            date = date,
            customerId = customerId,
            productId = productId,
            quantityKg = quantityKg,
            pricePerKgAtSale = pricePerKg,
            costPerKgAtSale = BigDecimal("25"),
            totalSalePrice = totalSalePrice,
            paidAmount = paidAmount,
            udhariAmount = udhari,
            paymentStatus = status,
            soldByUserId = "u_admin",
            billStatus = billStatus,
            billNumber = billNumber,
            paymentMode = paymentMode,
            isDeleted = isDeleted
        )
    }

    private fun makePayment(
        id: String,
        customerId: String,
        amount: BigDecimal,
        paymentMode: String = "CASH",
        date: Long
    ): PaymentEntry = PaymentEntry(
        id = id,
        date = date,
        customerId = customerId,
        amount = amount,
        collectedByUserId = "u_admin",
        paymentMode = paymentMode
    )

    @Test
    fun customerStatement_equationHolds_normalNoBillsNoPaymentsAndAdvance() {
        val cust = Customer(
            id = "c1",
            name = "Customer A",
            fatherName = "Guardian A",
            village = "Village A",
            phone = "9000000001",
            totalUdhari = BigDecimal("1850")
        )
        val range = rangeDec1To9()

        val priorBill = makeSale(
            id = "s_prior",
            billNumber = "100",
            customerId = "c1",
            totalSalePrice = BigDecimal("1000"),
            paidAmount = BigDecimal("400"),
            paymentMode = "CASH",
            date = dateMillis(2026, 11, 20)
        )
        val decBill = makeSale(
            id = "s_dec1",
            billNumber = "101",
            customerId = "c1",
            totalSalePrice = BigDecimal("1500.50"),
            paidAmount = BigDecimal("250.50"),
            paymentMode = "UPI",
            date = dateMillis(2026, 12, 3)
        )
        val deletedBill = makeSale(
            id = "s_del",
            billNumber = "102",
            customerId = "c1",
            totalSalePrice = BigDecimal("9999"),
            paidAmount = BigDecimal.ZERO,
            date = dateMillis(2026, 12, 4),
            isDeleted = true
        )
        val cancelledBill = makeSale(
            id = "s_can",
            billNumber = "103",
            customerId = "c1",
            totalSalePrice = BigDecimal("8888"),
            paidAmount = BigDecimal.ZERO,
            date = dateMillis(2026, 12, 5),
            billStatus = "CANCELLED"
        )
        val decPayment = makePayment(
            id = "pay_1",
            customerId = "c1",
            amount = BigDecimal("300"),
            paymentMode = "CASH",
            date = dateMillis(2026, 12, 6)
        )

        // 1) Normal case: opening 600 + bills 1500.50 - payments (250.50 + 300) = 1550.00
        val normal = ReportsDataEngine.buildCustomerStatement(
            customer = cust,
            allSales = listOf(priorBill, decBill, deletedBill, cancelledBill),
            allPayments = listOf(decPayment),
            range = range
        )
        assertTrue(normal.isEquationValid)
        assertEquals(0, BigDecimal("600").compareTo(normal.openingBalance))
        assertEquals(0, BigDecimal("1500.50").compareTo(normal.totalBills))
        assertEquals(0, BigDecimal("550.50").compareTo(normal.totalPayments))
        assertEquals(0, BigDecimal("1550.00").compareTo(normal.closingBalance))
        assertEquals(2, normal.rows.size)

        // Verify full phone on Customer's own statement PDF (§7)
        val stmtPdf = ReportExportBuilders.buildCustomerStatementPdf(normal, shopHeader).getOrThrow()
        assertTrue(stmtPdf.partyBlock!!.subtitleLine.contains("9000000001"))
        assertTrue(stmtPdf.fileName.matches(Regex("^[A-Za-z0-9_-]+\\.pdf$")))

        // 2) No bills in period (payments only)
        val noBills = ReportsDataEngine.buildCustomerStatement(
            customer = cust,
            allSales = listOf(priorBill),
            allPayments = listOf(decPayment),
            range = range
        )
        assertTrue(noBills.isEquationValid)
        assertEquals(0, BigDecimal("300").compareTo(noBills.closingBalance))

        // 3) No payments in period (bills only)
        val noPayments = ReportsDataEngine.buildCustomerStatement(
            customer = cust,
            allSales = listOf(priorBill, decBill),
            allPayments = emptyList(),
            range = range
        )
        assertTrue(noPayments.isEquationValid)
        assertEquals(0, BigDecimal("1850.00").compareTo(noPayments.closingBalance))

        // 4) Negative / advance balance (customer overpays)
        val advancePay = makePayment(
            id = "pay_adv",
            customerId = "c1",
            amount = BigDecimal("2500"),
            paymentMode = "UPI",
            date = dateMillis(2026, 12, 7)
        )
        val advance = ReportsDataEngine.buildCustomerStatement(
            customer = cust,
            allSales = listOf(priorBill),
            allPayments = listOf(advancePay),
            range = range
        )
        assertTrue(advance.isEquationValid)
        assertEquals(0, BigDecimal("-1900").compareTo(advance.closingBalance))
        val advPdf = ReportExportBuilders.buildCustomerStatementPdf(advance, shopHeader).getOrThrow()
        assertEquals("Advance credit", advPdf.finalAmountBox!!.label)
    }

    @Test
    fun supplierStatement_equationHolds() {
        val range = rangeDec1To9()
        val invBefore = PurchaseInvoice(
            id = "inv0",
            wholesalerName = "Supplier A",
            wholesalerPhone = "9000000002",
            invoiceNumber = "SA-1",
            totalInvoiceCost = BigDecimal("10000"),
            paidAmount = BigDecimal("4000"),
            date = dateMillis(2026, 11, 25)
        )
        val invDec = PurchaseInvoice(
            id = "inv1",
            wholesalerName = "Supplier A",
            wholesalerPhone = "9000000002",
            invoiceNumber = "SA-2",
            totalInvoiceCost = BigDecimal("8500"),
            paidAmount = BigDecimal("2500"),
            date = dateMillis(2026, 12, 4)
        )
        val spDec = SupplierPayment(
            id = "sp1",
            wholesalerName = "Supplier A",
            amount = BigDecimal("3000"),
            paymentMode = "UPI",
            date = dateMillis(2026, 12, 7)
        )

        val profiles = ReportsDataEngine.buildSupplierProfiles(listOf(invBefore, invDec), listOf(spDec))
        assertEquals(1, profiles.size)
        val stmt = ReportsDataEngine.buildSupplierStatement(profiles.first(), listOf(invBefore, invDec), listOf(spDec), range)

        assertTrue(stmt.isEquationValid)
        assertEquals(0, BigDecimal("6000").compareTo(stmt.openingOwed))
        assertEquals(0, BigDecimal("8500").compareTo(stmt.totalPurchases))
        assertEquals(0, BigDecimal("5500").compareTo(stmt.totalPayments))
        assertEquals(0, BigDecimal("9000").compareTo(stmt.closingOwed))
    }

    @Test
    fun salesReport_totalEqualsCashPlusUpiPlusUdhari_andExcludesDeletedCancelled() {
        val range = rangeDec1To9()
        val c1 = Customer(id = "c1", name = "Customer B")
        val sales = listOf(
            makeSale(
                id = "s1", billNumber = "201", customerId = "c1",
                totalSalePrice = BigDecimal("1200.50"), paidAmount = BigDecimal("1200.50"),
                paymentMode = "CASH", date = dateMillis(2026, 12, 2)
            ),
            makeSale(
                id = "s2", billNumber = "202", customerId = "c1",
                totalSalePrice = BigDecimal("1500.25"), paidAmount = BigDecimal("500.25"),
                paymentMode = "UPI", date = dateMillis(2026, 12, 5)
            ),
            makeSale(
                id = "s3", billNumber = "203", customerId = "c1",
                totalSalePrice = BigDecimal("800.00"), paidAmount = BigDecimal.ZERO,
                paymentMode = "UDHARI", date = dateMillis(2026, 12, 8)
            ),
            makeSale(
                id = "s4", billNumber = "204", customerId = "c1",
                totalSalePrice = BigDecimal("5000"), paidAmount = BigDecimal("5000"),
                paymentMode = "CASH", date = dateMillis(2026, 12, 8), isDeleted = true
            ),
            makeSale(
                id = "s5", billNumber = "205", customerId = "c1",
                totalSalePrice = BigDecimal("4000"), paidAmount = BigDecimal("4000"),
                paymentMode = "UPI", date = dateMillis(2026, 12, 8), billStatus = "CANCELLED"
            )
        )

        val report = ReportsDataEngine.buildSalesReport(sales, mapOf("c1" to c1), range)
        assertTrue(report.isEquationValid)
        assertEquals(3, report.billCount)
        assertEquals(0, BigDecimal("3500.75").compareTo(report.totalSales))
        assertEquals(0, BigDecimal("1200.50").compareTo(report.cashTotal))
        assertEquals(0, BigDecimal("500.25").compareTo(report.upiTotal))
        assertEquals(0, BigDecimal("1800.00").compareTo(report.udhariTotal))
        assertEquals(0, report.totalSales.compareTo(report.cashTotal + report.upiTotal + report.udhariTotal))
        // Newest first
        assertEquals("203", report.rows.first().billNumber)
    }

    @Test
    fun cashbookMoneyIn_equals_dayBookCollected_andZeroEntryDaysOmitted() {
        val range = rangeDec1To9()
        val c1 = Customer(id = "c1", name = "ग्राहक ए")
        val sales = listOf(
            makeSale(
                id = "s1", billNumber = "301", customerId = "c1",
                totalSalePrice = BigDecimal("1450"), paidAmount = BigDecimal("1450"),
                paymentMode = "CASH", date = dateMillis(2026, 12, 2)
            )
        )
        val payments = listOf(
            makePayment(
                id = "p1", customerId = "c1", amount = BigDecimal("600"),
                paymentMode = "UPI", date = dateMillis(2026, 12, 6)
            )
        )
        val manual = listOf(
            CashbookEntry(
                id = "m1", title = "Tea & loading", subtitle = "Cash", tag = "Expense",
                amount = BigDecimal("150"), isCashIn = false, isExpense = true,
                date = dateMillis(2026, 12, 6)
            )
        )

        val cashbook = ReportsDataEngine.buildCashbookReport(
            allSales = sales,
            allPayments = payments,
            allInvoices = emptyList(),
            allSupplierPayments = emptyList(),
            manualEntries = manual,
            customersById = mapOf("c1" to c1),
            range = range
        )
        val dayBook = ReportsDataEngine.buildDayBookReport(
            mode = DayBookMode.SALES,
            allSales = sales,
            allPayments = payments,
            allInvoices = emptyList(),
            allSupplierPayments = emptyList(),
            manualEntries = manual,
            customersById = mapOf("c1" to c1),
            range = range
        )

        // §7: Collected on Day book MUST equal Money in on Cashbook for the same period
        assertEquals(0, cashbook.totalMoneyIn.compareTo(dayBook.totalCollected))
        assertEquals(0, BigDecimal("2050").compareTo(cashbook.totalMoneyIn))
        assertEquals(0, BigDecimal("150").compareTo(cashbook.totalMoneyOut))
        assertEquals(0, BigDecimal("1900").compareTo(cashbook.netAmount))

        // Only 2 active days (Dec 2 & Dec 6); empty days Dec 1,3,4,5,7,8,9 are omitted (§4.4)
        assertEquals(2, dayBook.salesRows.size)
        assertEquals(0, BigDecimal("150").compareTo(dayBook.totalExpenses))
    }

    @Test
    fun customerAndSupplierLists_sortedHighestDueFirst_andPhonesMaskedOnListPdfs() {
        val cLow = Customer(id = "c1", name = "Customer A", fatherName = "Guardian A", village = "Village A", phone = "9000000001", totalUdhari = BigDecimal("500"))
        val cHigh = Customer(id = "c2", name = "Customer B", fatherName = "Guardian B", village = "Village B", phone = "9000000002", totalUdhari = BigDecimal("4200"))
        val cClear = Customer(id = "c3", name = "Customer C", fatherName = "Guardian C", village = "Village C", phone = "9000000003", totalUdhari = BigDecimal.ZERO)

        val listReport = ReportsDataEngine.buildCustomerListReport(listOf(cLow, cHigh, cClear))
        assertEquals(listOf("Customer B", "Customer A", "Customer C"), listReport.rows.map { it.customer.name })
        assertEquals("9000000002", listReport.rows.first().fullPhone)
        assertEquals("••••••0002", listReport.rows.first().maskedPhone)

        // §7: Multi-party Customer List PDF masks phone numbers
        val listPdf = ReportExportBuilders.buildCustomerListPdf(listReport, shopHeader)
        assertTrue(listPdf.rows.all { row -> !row[2].contains("9000000002") && !row[2].contains("9000000001") })
        assertEquals("••••••0002", listPdf.rows.first()[2])

        // Search filter works by name or phone
        val filtered = ReportsDataEngine.buildCustomerListReport(listOf(cLow, cHigh, cClear), query = "0001")
        assertEquals(1, filtered.totalCount)
        assertEquals("Customer A", filtered.rows.first().customer.name)
    }

    @Test
    fun lowStockReport_filtersAndCountsCorrectly() {
        val pOut = Product(id = "p1", feedName = "Chana Chilka", kgPerBag = BigDecimal("50"), currentStockKg = BigDecimal.ZERO, isLooseOnly = false)
        val pLow = Product(id = "p2", feedName = "Binola Khal", kgPerBag = BigDecimal("50"), currentStockKg = BigDecimal("150"), isLooseOnly = false)
        val pOk = Product(id = "p3", feedName = "Makka Dalia", kgPerBag = BigDecimal("50"), currentStockKg = BigDecimal("1000"), isLooseOnly = false)
        val metas = mapOf(
            "p1" to InventoryItemMeta(reorderBags = 8),
            "p2" to InventoryItemMeta(reorderBags = 8),
            "p3" to InventoryItemMeta(reorderBags = 5)
        )

        val all = ReportsDataEngine.buildLowStockReport(listOf(pOut, pLow, pOk), metas, LowStockFilter.ALL)
        assertEquals(1, all.outCount)
        assertEquals(1, all.lowCount)
        assertEquals(2, all.rows.size)
        // Out first, then Low
        assertEquals("Out", all.rows[0].statusWord)
        assertEquals("Low", all.rows[1].statusWord)
        assertTrue(all.rows[1].packAndMinLine.contains("Bagged · 50 kg · Min 8"))

        val outOnly = ReportsDataEngine.buildLowStockReport(listOf(pOut, pLow, pOk), metas, LowStockFilter.OUT)
        assertEquals(1, outOnly.rows.size)
        assertEquals("Chana Chilka", outOnly.rows.first().itemName)

        val lowOnly = ReportsDataEngine.buildLowStockReport(listOf(pOut, pLow, pOk), metas, LowStockFilter.LOW)
        assertEquals(1, lowOnly.rows.size)
        assertEquals("Binola Khal", lowOnly.rows.first().itemName)
    }

    @Test
    fun pluralization_filenameSanitization_andIndianFyQuarter() {
        // §9.4 pluralization
        assertEquals("No bills", ReportsDataEngine.formatBillCount(0))
        assertEquals("1 bill", ReportsDataEngine.formatBillCount(1))
        assertEquals("2 bills", ReportsDataEngine.formatBillCount(2))
        assertEquals("No supplier bills", ReportsDataEngine.formatSupplierBillCount(0))
        assertEquals("1 supplier bill", ReportsDataEngine.formatSupplierBillCount(1))
        assertEquals("4 supplier bills", ReportsDataEngine.formatSupplierBillCount(4))

        // §6 filename sanitization (only [A-Za-z0-9_-])
        val cleanName = ReportsDataEngine.buildReportFileName("Customer & Sons / Stmt!", "1Dec-9Dec2026", "pdf")
        assertTrue(cleanName.matches(Regex("^[A-Za-z0-9_-]+\\.pdf$")))

        // Indian FY Quarter: Dec 9 2026 -> Oct 1 – Dec 9 2026
        val q3 = ReportsDataEngine.resolveDateRange(
            period = StandardReportPeriod.THIS_QUARTER,
            nowMillis = dateMillis(2026, 12, 9)
        )
        assertEquals("1 Oct – 9 Dec 2026", q3.displayText)
    }

    @Test
    fun csvExport_includesUtf8Bom_hindiText_plainNumbers_andFormulaSafety() {
        val cHindi = Customer(id = "c1", name = "ग्राहक ए", fatherName = "=SUM(A1:A2)", village = "गाँव ए", phone = "9000000001", totalUdhari = BigDecimal("12500.50"))
        val report = ReportsDataEngine.buildCustomerListReport(listOf(cHindi))
        val csvSpec = ReportExportBuilders.buildCustomerListCsv(report, asOfMillis = dateMillis(2026, 12, 9))
        val csvContent = ReportExportEngine.buildCsvContentWithBom(csvSpec)

        assertTrue("CSV must start with UTF-8 BOM", csvContent.startsWith("\uFEFF"))
        assertTrue("Hindi name preserved", csvContent.contains("ग्राहक ए"))
        assertTrue("Plain number without rupee/comma", csvContent.contains(",12500.5"))
        assertFalse("CSV amounts must not contain rupee symbol", csvContent.contains("₹"))
        assertTrue("Formula injection neutralized", csvContent.contains("'=SUM(A1:A2)"))
    }

    @Test
    fun billCheckReconciliation_fixesChanaChilkaPriceMismatch() {
        // §9.7: Chana Chilka 1 bag (50 kg) with stale pricePerKg (₹27.80 -> ₹1,390/bag)
        // but actual billed totalSalePrice ₹1,450 must reconcile rate line to ₹1,450 (not ₹1,390)!
        val chana = Product(
            id = "p_chana",
            feedName = "Chana Chilka",
            kgPerBag = BigDecimal("50"),
            isLooseOnly = false
        )
        val sale = makeSale(
            id = "s_chana",
            billNumber = "401",
            customerId = "c1",
            productId = "p_chana",
            quantityKg = BigDecimal("50"),
            pricePerKg = BigDecimal("27.80"), // 27.80 * 50 = 1390 (stale)
            totalSalePrice = BigDecimal("1450"),
            paidAmount = BigDecimal("1450"),
            date = dateMillis(2026, 12, 8)
        )
        val preview = reconcileSaleLineForPreview(
            sale = sale,
            product = chana,
            metaLine = null
        )
        assertTrue("Rate line must reflect ₹1,450, was: ${preview.rateLineText}", preview.rateLineText.contains("1,450"))
        assertEquals(0, BigDecimal("1450").compareTo(preview.lineTotalRupees))
        assertEquals(0, BigDecimal.ZERO.compareTo(preview.adjustmentRupees))
    }

    @Test
    fun supplierListAndStatement_includeSavedSuppliersWithoutInvoices_andHonorOpeningBalance() {
        val range = rangeDec1To9()
        val seeds = listOf(
            SupplierProfileSeed(
                firmName = "Supplier B",
                city = "City B",
                phone = "9000000022",
                openingBalance = BigDecimal("5000")
            ),
            SupplierProfileSeed(
                firmName = "Supplier C",
                city = "City C",
                phone = "9000000033",
                openingBalance = BigDecimal("2000")
            )
        )
        val priorInv = PurchaseInvoice(
            id = "inv_c_prior",
            wholesalerName = "Supplier C",
            invoiceNumber = "SC-1",
            totalInvoiceCost = BigDecimal("4000"),
            paidAmount = BigDecimal("1000"),
            date = dateMillis(2026, 11, 20)
        )
        val decInv = PurchaseInvoice(
            id = "inv_c_dec",
            wholesalerName = "Supplier C",
            invoiceNumber = "SC-2",
            totalInvoiceCost = BigDecimal("3000"),
            paidAmount = BigDecimal("500"),
            date = dateMillis(2026, 12, 3)
        )
        val decPay = SupplierPayment(
            id = "sp_c_dec",
            wholesalerName = "Supplier C",
            amount = BigDecimal("1500"),
            paymentMode = "BANK",
            date = dateMillis(2026, 12, 5)
        )

        val listReport = ReportsDataEngine.buildSupplierListReport(
            allInvoices = listOf(priorInv, decInv),
            allSupplierPayments = listOf(decPay),
            savedSuppliers = seeds
        )
        assertEquals(2, listReport.totalCount)
        // Sorted highest owed first: Supplier C (6000), Supplier B (5000)
        assertEquals(listOf("Supplier C", "Supplier B"), listReport.rows.map { it.supplier.name })
        assertEquals(0, BigDecimal("11000").compareTo(listReport.totalOwed))
        val supplierBRow = listReport.rows[1]
        assertEquals("City B", supplierBRow.supplier.village)
        assertEquals("••••••0022", supplierBRow.maskedPhone)
        assertEquals(0, BigDecimal("5000").compareTo(supplierBRow.supplier.amountOwed))

        // Supplier with 0 invoices still produces valid statement honoring openingBalance
        val supplierBStmt = ReportsDataEngine.buildSupplierStatement(
            supplier = supplierBRow.supplier,
            allInvoices = listOf(priorInv, decInv),
            allSupplierPayments = listOf(decPay),
            range = range
        )
        assertTrue(supplierBStmt.isEquationValid)
        assertEquals(0, BigDecimal("5000").compareTo(supplierBStmt.openingOwed))
        assertEquals(0, BigDecimal.ZERO.compareTo(supplierBStmt.totalPurchases))
        assertEquals(0, BigDecimal.ZERO.compareTo(supplierBStmt.totalPayments))
        assertEquals(0, BigDecimal("5000").compareTo(supplierBStmt.closingOwed))

        // Supplier with openingBalance + prior invoice + in-period activity satisfies equation
        val supplierCStmt = ReportsDataEngine.buildSupplierStatement(
            supplier = listReport.rows[0].supplier,
            allInvoices = listOf(priorInv, decInv),
            allSupplierPayments = listOf(decPay),
            range = range
        )
        assertTrue(supplierCStmt.isEquationValid)
        assertEquals(0, BigDecimal("5000").compareTo(supplierCStmt.openingOwed))
        assertEquals(0, BigDecimal("3000").compareTo(supplierCStmt.totalPurchases))
        assertEquals(0, BigDecimal("2000").compareTo(supplierCStmt.totalPayments))
        assertEquals(0, BigDecimal("6000").compareTo(supplierCStmt.closingOwed))
    }

    @Test
    fun supplierReports_includeStandaloneLegacyPurchase_andAvoidDoubleCountingInvoiceLinkedPurchase() {
        val range = rangeDec1To9()
        val invTime = dateMillis(2026, 12, 4, 10)
        val invoice = PurchaseInvoice(
            id = "inv_d",
            wholesalerName = "Supplier D",
            invoiceNumber = "SD-10",
            totalInvoiceCost = BigDecimal("8000"),
            paidAmount = BigDecimal("2000"),
            date = invTime
        )
        // Companion PurchaseEntry written at the same time as the PurchaseInvoice — MUST NOT double-count
        val linkedPurchaseEntry = PurchaseEntry(
            id = "pe_linked",
            date = invTime + 500L,
            wholesalerName = "Supplier D",
            productId = "p1",
            quantityKg = BigDecimal("200"),
            totalPurchaseCost = BigDecimal("8000"),
            paymentStatus = "UNPAID",
            recordedByUserId = "u_admin"
        )
        // Genuine standalone legacy PurchaseEntry — MUST appear
        val standaloneLegacy = PurchaseEntry(
            id = "pe_legacy",
            date = dateMillis(2026, 12, 6, 11),
            wholesalerName = "Supplier E",
            productId = "p2",
            quantityKg = BigDecimal("150"),
            totalPurchaseCost = BigDecimal("4500"),
            paymentStatus = "UNPAID",
            recordedByUserId = "u_admin"
        )

        val listReport = ReportsDataEngine.buildSupplierListReport(
            allInvoices = listOf(invoice),
            allSupplierPayments = emptyList(),
            legacyPurchases = listOf(linkedPurchaseEntry, standaloneLegacy)
        )
        assertEquals(2, listReport.totalCount)
        val supplierD = listReport.rows.first { it.supplier.name == "Supplier D" }.supplier
        val supplierE = listReport.rows.first { it.supplier.name == "Supplier E" }.supplier
        assertEquals(0, BigDecimal("8000").compareTo(supplierD.totalPurchases))
        assertEquals(0, BigDecimal("6000").compareTo(supplierD.amountOwed))
        assertEquals(1, supplierD.invoiceCount)

        assertEquals(0, BigDecimal("4500").compareTo(supplierE.totalPurchases))
        assertEquals(0, BigDecimal("4500").compareTo(supplierE.amountOwed))

        val supplierEStmt = ReportsDataEngine.buildSupplierStatement(
            supplier = supplierE,
            allInvoices = listOf(invoice),
            allSupplierPayments = emptyList(),
            range = range,
            legacyPurchases = listOf(linkedPurchaseEntry, standaloneLegacy)
        )
        assertTrue(supplierEStmt.isEquationValid)
        assertEquals(1, supplierEStmt.rows.size)
        assertEquals(0, BigDecimal("4500").compareTo(supplierEStmt.closingOwed))
    }

    @Test
    fun cashbook_purchaseInvoicePaidViaUpi_isTaggedUpiInsteadOfCash() {
        val range = rangeDec1To9()
        val upiInv = PurchaseInvoice(
            id = "inv_upi",
            wholesalerName = "Supplier A",
            invoiceNumber = "SA-99",
            totalInvoiceCost = BigDecimal("5000"),
            paidAmount = BigDecimal("3200"),
            notes = "Paid via UPI",
            date = dateMillis(2026, 12, 5)
        )
        val cashbook = ReportsDataEngine.buildCashbookReport(
            allSales = emptyList(),
            allPayments = emptyList(),
            allInvoices = listOf(upiInv),
            allSupplierPayments = emptyList(),
            manualEntries = emptyList(),
            customersById = emptyMap(),
            range = range
        )
        assertEquals(1, cashbook.rows.size)
        assertEquals("UPI", cashbook.rows.first().modeLabel)
        assertEquals(0, BigDecimal("3200").compareTo(cashbook.totalMoneyOut))
        assertEquals(0, BigDecimal("3200").compareTo(cashbook.rows.first().moneyOut))
    }
}
