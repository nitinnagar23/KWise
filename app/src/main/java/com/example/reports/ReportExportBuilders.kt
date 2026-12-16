package com.example.reports

import com.example.model.AppSettings
import com.example.model.Product
import com.example.model.PurchaseInvoice
import com.example.model.SaleEntry
import com.example.model.groupSalesIntoBills
import com.example.ui.inventory.InventoryItemMeta
import com.example.ui.inventory.InventoryStockStatus
import com.example.ui.inventory.computeStockStatus
import com.example.ui.inventory.formatProductCardTitle
import com.example.ui.inventory.formatProductQuantityLabel
import com.example.ui.settings.SettingsExtraPrefsStore
import com.example.util.CurrencyUtils
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Pure mappers turning each KhataWise report model into exact A4 PDF specs (§5)
 * and UTF-8-with-BOM CSV specs (§6) with strict §7 invariants enforced.
 */
object ReportExportBuilders {

    fun buildShopHeader(settings: AppSettings?, extraPrefs: SettingsExtraPrefsStore? = null): ReportShopHeaderInfo {
        val shopName = settings?.shopName?.trim()?.takeIf { it.isNotBlank() } ?: "KhataWise Store"
        val villageOrAddr = extraPrefs?.villageCity?.trim()?.takeIf { it.isNotBlank() }
            ?: settings?.shopAddress?.trim().orEmpty()
        val phone = settings?.shopPhone?.trim().orEmpty()
        return ReportShopHeaderInfo(
            shopName = shopName,
            villageOrAddress = villageOrAddr,
            phone = phone
        )
    }

    // ------------------------------------------------------------------------
    // 1. Customer Statement (Columns: Date · Details · Bill · Paid · Balance)
    // ------------------------------------------------------------------------
    fun buildCustomerStatementPdf(
        report: CustomerStatementReport,
        shop: ReportShopHeaderInfo
    ): Result<ReportPdfSpec> {
        // §7: Opening + Bills − Payments = Closing must hold before creating the file
        if (!report.isEquationValid) {
            return Result.failure(IllegalStateException("Customer statement totals do not reconcile."))
        }
        val partySubtitle = listOfNotNull(
            ReportsDataEngine.formatCustomerSubtitle(report.customer).takeIf { it.isNotBlank() },
            // §7: Full phone shown ONLY on customer's own statement
            report.customer.getTaggedPhones().firstOrNull()?.number?.takeIf { it.isNotBlank() }
                ?: report.customer.phone.trim().takeIf { it.isNotBlank() }
        ).joinToString(" · ")

        val firstToken = report.customer.name.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
        val fileName = ReportsDataEngine.buildReportFileName(
            prefix = "${firstToken}_Statement",
            rangeFileTag = report.range.fileTag,
            extension = "pdf"
        )

        val pdfRows = mutableListOf<List<String>>()
        pdfRows.add(
            listOf(
                ReportsDataEngine.formatDateDisplay(report.range.fromStartMillis),
                "Opening balance",
                "—",
                "—",
                formatSignedRupees(report.openingBalance)
            )
        )
        report.rows.forEach { r ->
            pdfRows.add(
                listOf(
                    r.dateLabel,
                    r.details,
                    if (r.debitAmount > BigDecimal.ZERO) CurrencyUtils.formatInr(r.debitAmount) else "—",
                    if (r.creditAmount > BigDecimal.ZERO) CurrencyUtils.formatInr(r.creditAmount) else "—",
                    formatSignedRupees(r.runningBalance)
                )
            )
        }

        val finalLabel = if (report.closingBalance < BigDecimal.ZERO) "Advance credit" else "Balance due"
        val finalAmount = if (report.closingBalance < BigDecimal.ZERO) {
            "${CurrencyUtils.formatInr(report.closingBalance.abs())} Cr"
        } else {
            CurrencyUtils.formatInr(report.closingBalance)
        }

        return Result.success(
            ReportPdfSpec(
                fileName = fileName,
                shop = shop,
                reportTitle = "Customer statement",
                periodText = report.range.displayText,
                partyBlock = PdfPartyBlock(
                    label = "Customer",
                    name = report.customer.name,
                    subtitleLine = partySubtitle
                ),
                summaryBoxes = listOf(
                    PdfSummaryBox(
                        label = "Opening due",
                        value = formatSignedRupees(report.openingBalance),
                        helper = "Before ${ReportsDataEngine.formatDateDisplay(report.range.fromStartMillis)}"
                    ),
                    PdfSummaryBox(
                        label = "Closing due",
                        value = formatSignedRupees(report.closingBalance),
                        helper = ReportsDataEngine.formatEntryCount(report.rows.size)
                    )
                ),
                columns = listOf(
                    PdfColumnSpec("Date", 1.15f, PdfColumnAlign.LEFT),
                    PdfColumnSpec("Details", 2.35f, PdfColumnAlign.LEFT),
                    PdfColumnSpec("Bill", 1.0f, PdfColumnAlign.RIGHT),
                    PdfColumnSpec("Paid", 1.0f, PdfColumnAlign.RIGHT),
                    PdfColumnSpec("Balance", 1.15f, PdfColumnAlign.RIGHT, boldValues = true)
                ),
                rows = pdfRows,
                totalRow = listOf(
                    "Total",
                    ReportsDataEngine.formatEntryCount(report.rows.size),
                    CurrencyUtils.formatInr(report.totalBills),
                    CurrencyUtils.formatInr(report.totalPayments),
                    formatSignedRupees(report.closingBalance)
                ),
                finalAmountBox = PdfFinalAmountBox(
                    label = finalLabel,
                    amount = finalAmount
                )
            )
        )
    }

    // ------------------------------------------------------------------------
    // 1B. Payer Statement (§5.2 & §5.3)
    // Columns: Date | Customer name | Amount (NO bill numbers!)
    // Four boxes above list (Opening due, Bills, Paid, Closing due)
    // Boxed Balance due below list, 13 pt row text size.
    // File name: Sharma-Dairy_Payer-statement_1Dec-31Dec2026.pdf
    // ------------------------------------------------------------------------
    fun buildPayerStatementPdf(
        report: PayerStatementReport,
        shop: ReportShopHeaderInfo
    ): Result<ReportPdfSpec> {
        val expectedClosing = report.openingDue.add(report.totalBills).subtract(report.totalPaid)
        if (!report.isEquationValid || expectedClosing.compareTo(report.closingDue) != 0) {
            return Result.failure(IllegalStateException("Payer statement totals do not reconcile."))
        }

        val partySubtitle = listOfNotNull(
            ReportsDataEngine.formatCustomerSubtitle(report.payer).takeIf { it.isNotBlank() },
            report.payer.getTaggedPhones().firstOrNull()?.number?.takeIf { it.isNotBlank() }
                ?: report.payer.phone.trim().takeIf { it.isNotBlank() }
        ).joinToString(" · ")

        val hyphenName = report.payer.name.trim()
            .replace(Regex("\\s+"), "-")
            .replace(Regex("[^A-Za-z0-9-]"), "")
            .replace(Regex("-+"), "-")
            .trim('-')
            .ifBlank { "Payer" }
            .take(40)
        val fileName = "${hyphenName}_Payer-statement_${report.range.fileTag}.pdf"

        val pdfRows = report.rows.map { row ->
            if (row.isPayment) {
                listOf(
                    row.shortDateLabel,
                    "Payment received",
                    "−${CurrencyUtils.formatInr(row.amount)}"
                )
            } else {
                val fatherLine = com.example.ui.components.formatRelationName(row.customerFatherName)
                    .takeIf { it.isNotBlank() }
                val customerCell = if (fatherLine != null) {
                    "${row.customerName}\n$fatherLine"
                } else {
                    row.customerName
                }
                listOf(
                    row.shortDateLabel,
                    customerCell,
                    CurrencyUtils.formatInr(row.amount)
                )
            }
        }

        val finalLabel = if (report.closingDue < BigDecimal.ZERO) "Advance credit" else "Balance due"
        val finalAmount = if (report.closingDue < BigDecimal.ZERO) {
            "${CurrencyUtils.formatInr(report.closingDue.abs())} Cr"
        } else {
            CurrencyUtils.formatInr(report.closingDue)
        }

        return Result.success(
            ReportPdfSpec(
                fileName = fileName,
                shop = shop,
                reportTitle = "Payer statement",
                periodText = report.range.displayText,
                partyBlock = PdfPartyBlock(
                    label = "Payer",
                    name = report.payer.name,
                    subtitleLine = partySubtitle
                ),
                summaryBoxes = listOf(
                    PdfSummaryBox(
                        label = "Opening due",
                        value = formatSignedRupees(report.openingDue)
                    ),
                    PdfSummaryBox(
                        label = "Bills",
                        value = CurrencyUtils.formatInr(report.totalBills)
                    ),
                    PdfSummaryBox(
                        label = "Paid",
                        value = CurrencyUtils.formatInr(report.totalPaid)
                    ),
                    PdfSummaryBox(
                        label = "Closing due",
                        value = formatSignedRupees(report.closingDue)
                    )
                ),
                columns = listOf(
                    PdfColumnSpec("Date", 1.2f, PdfColumnAlign.LEFT),
                    PdfColumnSpec("Customer name", 3.4f, PdfColumnAlign.LEFT),
                    PdfColumnSpec("Amount", 1.4f, PdfColumnAlign.RIGHT, boldValues = true)
                ),
                rows = pdfRows,
                totalRow = null,
                finalAmountBox = PdfFinalAmountBox(
                    label = finalLabel,
                    amount = finalAmount
                ),
                rowFontSizePt = 13f
            )
        )
    }

    fun buildPayerStatementShareText(
        report: PayerStatementReport,
        shop: ReportShopHeaderInfo
    ): String {
        return buildString {
            appendLine("*${shop.shopName} — Payer statement*")
            appendLine("${report.payer.name} · ${report.range.displayText}")
            appendLine("Opening due: ${formatSignedRupees(report.openingDue)}")
            appendLine("Bills: ${CurrencyUtils.formatInr(report.totalBills)}")
            appendLine("Paid: ${CurrencyUtils.formatInr(report.totalPaid)}")
            appendLine("Balance due: ${formatSignedRupees(report.closingDue)}")
        }.trim()
    }

    // ------------------------------------------------------------------------
    // 2. Supplier Statement (Columns: Date · Details · Purchase · Paid · Balance)
    // ------------------------------------------------------------------------
    fun buildSupplierStatementPdf(
        report: SupplierStatementReport,
        shop: ReportShopHeaderInfo
    ): Result<ReportPdfSpec> {
        if (!report.isEquationValid) {
            return Result.failure(IllegalStateException("Supplier statement totals do not reconcile."))
        }
        val partySubtitle = listOfNotNull(
            report.supplier.village.takeIf { it.isNotBlank() },
            report.supplier.phone.takeIf { it.isNotBlank() }
        ).joinToString(" · ")

        val firstToken = report.supplier.name.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
        val fileName = ReportsDataEngine.buildReportFileName(
            prefix = "${firstToken}_Supplier_Statement",
            rangeFileTag = report.range.fileTag,
            extension = "pdf"
        )

        val pdfRows = mutableListOf<List<String>>()
        pdfRows.add(
            listOf(
                ReportsDataEngine.formatDateDisplay(report.range.fromStartMillis),
                "Opening owed",
                "—",
                "—",
                formatSignedRupees(report.openingOwed)
            )
        )
        report.rows.forEach { r ->
            pdfRows.add(
                listOf(
                    r.dateLabel,
                    r.details,
                    if (r.debitAmount > BigDecimal.ZERO) CurrencyUtils.formatInr(r.debitAmount) else "—",
                    if (r.creditAmount > BigDecimal.ZERO) CurrencyUtils.formatInr(r.creditAmount) else "—",
                    formatSignedRupees(r.runningBalance)
                )
            )
        }

        val finalLabel = if (report.closingOwed < BigDecimal.ZERO) "Supplier advance" else "You owe"
        val finalAmount = if (report.closingOwed < BigDecimal.ZERO) {
            "${CurrencyUtils.formatInr(report.closingOwed.abs())} Cr"
        } else {
            CurrencyUtils.formatInr(report.closingOwed)
        }

        return Result.success(
            ReportPdfSpec(
                fileName = fileName,
                shop = shop,
                reportTitle = "Supplier statement",
                periodText = report.range.displayText,
                partyBlock = PdfPartyBlock(
                    label = "Supplier",
                    name = report.supplier.name,
                    subtitleLine = partySubtitle
                ),
                summaryBoxes = listOf(
                    PdfSummaryBox(
                        label = "Opening owed",
                        value = formatSignedRupees(report.openingOwed),
                        helper = "Before ${ReportsDataEngine.formatDateDisplay(report.range.fromStartMillis)}"
                    ),
                    PdfSummaryBox(
                        label = "You owe",
                        value = formatSignedRupees(report.closingOwed),
                        helper = ReportsDataEngine.formatEntryCount(report.rows.size)
                    )
                ),
                columns = listOf(
                    PdfColumnSpec("Date", 1.15f, PdfColumnAlign.LEFT),
                    PdfColumnSpec("Details", 2.35f, PdfColumnAlign.LEFT),
                    PdfColumnSpec("Purchase", 1.0f, PdfColumnAlign.RIGHT),
                    PdfColumnSpec("Paid", 1.0f, PdfColumnAlign.RIGHT),
                    PdfColumnSpec("Balance", 1.15f, PdfColumnAlign.RIGHT, boldValues = true)
                ),
                rows = pdfRows,
                totalRow = listOf(
                    "Total",
                    ReportsDataEngine.formatEntryCount(report.rows.size),
                    CurrencyUtils.formatInr(report.totalPurchases),
                    CurrencyUtils.formatInr(report.totalPayments),
                    formatSignedRupees(report.closingOwed)
                ),
                finalAmountBox = PdfFinalAmountBox(
                    label = finalLabel,
                    amount = finalAmount
                )
            )
        )
    }

    // ------------------------------------------------------------------------
    // 3. Sales Report (Columns: Date · Bill · Customer · Mode · Amount)
    // ------------------------------------------------------------------------
    fun buildSalesReportPdf(
        report: SalesReportData,
        shop: ReportShopHeaderInfo
    ): ReportPdfSpec {
        val fileName = ReportsDataEngine.buildReportFileName("Sales", report.range.fileTag, "pdf")
        return ReportPdfSpec(
            fileName = fileName,
            shop = shop,
            reportTitle = "Sales report",
            periodText = report.range.displayText,
            summaryBoxes = listOf(
                PdfSummaryBox(
                    label = "Total sales",
                    value = CurrencyUtils.formatInr(report.totalSales),
                    helper = ReportsDataEngine.formatBillCount(report.billCount)
                ),
                PdfSummaryBox(
                    label = "Collected",
                    value = CurrencyUtils.formatInr(report.collectedAtSale),
                    helper = "Cash ${CurrencyUtils.formatInr(report.cashTotal)} · UPI ${CurrencyUtils.formatInr(report.upiTotal)}"
                ),
                PdfSummaryBox(
                    label = "Udhari",
                    value = CurrencyUtils.formatInr(report.udhariTotal),
                    helper = "Added to khata"
                )
            ),
            columns = listOf(
                PdfColumnSpec("Date", 1.15f, PdfColumnAlign.LEFT),
                PdfColumnSpec("Bill", 0.85f, PdfColumnAlign.LEFT),
                PdfColumnSpec("Customer", 2.15f, PdfColumnAlign.LEFT),
                PdfColumnSpec("Mode", 1.15f, PdfColumnAlign.LEFT),
                PdfColumnSpec("Amount", 1.15f, PdfColumnAlign.RIGHT, boldValues = true)
            ),
            rows = report.rows.map { r ->
                listOf(r.dateLabel, "#${r.billNumber}", r.customerName, r.modeLabel, CurrencyUtils.formatInr(r.amount))
            },
            totalRow = listOf(
                "Total",
                ReportsDataEngine.formatBillCount(report.billCount),
                "",
                "Cash+UPI+Udhari",
                CurrencyUtils.formatInr(report.totalSales)
            )
        )
    }

    fun buildSalesReportCsv(report: SalesReportData): ReportCsvSpec {
        val fileName = ReportsDataEngine.buildReportFileName("Sales", report.range.fileTag, "csv")
        return ReportCsvSpec(
            fileName = fileName,
            headers = listOf("Date", "Bill", "Customer", "Mode", "Cash", "UPI", "Udhari", "Amount"),
            rows = report.rows.map { r ->
                listOf(
                    r.dateLabel,
                    "#${r.billNumber}",
                    r.customerName,
                    r.modeLabel,
                    ReportsDataEngine.formatPlainCsvAmount(r.cashPart),
                    ReportsDataEngine.formatPlainCsvAmount(r.upiPart),
                    ReportsDataEngine.formatPlainCsvAmount(r.udhariPart),
                    ReportsDataEngine.formatPlainCsvAmount(r.amount)
                )
            },
            totalRow = listOf(
                "Total",
                ReportsDataEngine.formatBillCount(report.billCount),
                "",
                "",
                ReportsDataEngine.formatPlainCsvAmount(report.cashTotal),
                ReportsDataEngine.formatPlainCsvAmount(report.upiTotal),
                ReportsDataEngine.formatPlainCsvAmount(report.udhariTotal),
                ReportsDataEngine.formatPlainCsvAmount(report.totalSales)
            )
        )
    }

    // ------------------------------------------------------------------------
    // 4. Day Book (Sales: Date · Sales · Collected · Expenses)
    //             (Purchases: Date · Purchases · Paid · Credit)
    // ------------------------------------------------------------------------
    fun buildDayBookPdf(
        report: DayBookReportData,
        shop: ReportShopHeaderInfo
    ): ReportPdfSpec {
        val prefix = if (report.mode == DayBookMode.SALES) "Day-book" else "Day-book_Purchases"
        val fileName = ReportsDataEngine.buildReportFileName(prefix, report.range.fileTag, "pdf")
        return if (report.mode == DayBookMode.SALES) {
            ReportPdfSpec(
                fileName = fileName,
                shop = shop,
                reportTitle = "Day book · Sales",
                periodText = report.range.displayText,
                summaryBoxes = listOf(
                    PdfSummaryBox("Total sales", CurrencyUtils.formatInr(report.totalSales), "${report.salesRows.size} active days"),
                    PdfSummaryBox("Collected", CurrencyUtils.formatInr(report.totalCollected), "Expenses ${CurrencyUtils.formatInr(report.totalExpenses)}")
                ),
                columns = listOf(
                    PdfColumnSpec("Date", 1.5f, PdfColumnAlign.LEFT),
                    PdfColumnSpec("Sales", 1.2f, PdfColumnAlign.RIGHT),
                    PdfColumnSpec("Collected", 1.2f, PdfColumnAlign.RIGHT),
                    PdfColumnSpec("Expenses", 1.2f, PdfColumnAlign.RIGHT, boldValues = true)
                ),
                rows = report.salesRows.map { r ->
                    listOf(
                        r.dateLabel,
                        CurrencyUtils.formatInr(r.salesAmount),
                        CurrencyUtils.formatInr(r.collectedAmount),
                        CurrencyUtils.formatInr(r.expensesAmount)
                    )
                },
                totalRow = listOf(
                    "Total",
                    CurrencyUtils.formatInr(report.totalSales),
                    CurrencyUtils.formatInr(report.totalCollected),
                    CurrencyUtils.formatInr(report.totalExpenses)
                )
            )
        } else {
            ReportPdfSpec(
                fileName = fileName,
                shop = shop,
                reportTitle = "Day book · Purchases",
                periodText = report.range.displayText,
                summaryBoxes = listOf(
                    PdfSummaryBox("Total purchases", CurrencyUtils.formatInr(report.totalPurchases), "${report.purchasesRows.size} active days"),
                    PdfSummaryBox("Paid", CurrencyUtils.formatInr(report.totalPurchasePaid), "Credit ${CurrencyUtils.formatInr(report.totalPurchaseCredit)}")
                ),
                columns = listOf(
                    PdfColumnSpec("Date", 1.5f, PdfColumnAlign.LEFT),
                    PdfColumnSpec("Purchases", 1.2f, PdfColumnAlign.RIGHT),
                    PdfColumnSpec("Paid", 1.2f, PdfColumnAlign.RIGHT),
                    PdfColumnSpec("Credit", 1.2f, PdfColumnAlign.RIGHT, boldValues = true)
                ),
                rows = report.purchasesRows.map { r ->
                    listOf(
                        r.dateLabel,
                        CurrencyUtils.formatInr(r.purchasesAmount),
                        CurrencyUtils.formatInr(r.paidAmount),
                        CurrencyUtils.formatInr(r.creditAmount)
                    )
                },
                totalRow = listOf(
                    "Total",
                    CurrencyUtils.formatInr(report.totalPurchases),
                    CurrencyUtils.formatInr(report.totalPurchasePaid),
                    CurrencyUtils.formatInr(report.totalPurchaseCredit)
                )
            )
        }
    }

    fun buildDayBookCsv(report: DayBookReportData): ReportCsvSpec {
        val prefix = if (report.mode == DayBookMode.SALES) "Day-book" else "Day-book_Purchases"
        val fileName = ReportsDataEngine.buildReportFileName(prefix, report.range.fileTag, "csv")
        return if (report.mode == DayBookMode.SALES) {
            ReportCsvSpec(
                fileName = fileName,
                headers = listOf("Date", "Sales", "Collected", "Expenses"),
                rows = report.salesRows.map { r ->
                    listOf(
                        r.dateLabel,
                        ReportsDataEngine.formatPlainCsvAmount(r.salesAmount),
                        ReportsDataEngine.formatPlainCsvAmount(r.collectedAmount),
                        ReportsDataEngine.formatPlainCsvAmount(r.expensesAmount)
                    )
                },
                totalRow = listOf(
                    "Total",
                    ReportsDataEngine.formatPlainCsvAmount(report.totalSales),
                    ReportsDataEngine.formatPlainCsvAmount(report.totalCollected),
                    ReportsDataEngine.formatPlainCsvAmount(report.totalExpenses)
                )
            )
        } else {
            ReportCsvSpec(
                fileName = fileName,
                headers = listOf("Date", "Purchases", "Paid", "Credit"),
                rows = report.purchasesRows.map { r ->
                    listOf(
                        r.dateLabel,
                        ReportsDataEngine.formatPlainCsvAmount(r.purchasesAmount),
                        ReportsDataEngine.formatPlainCsvAmount(r.paidAmount),
                        ReportsDataEngine.formatPlainCsvAmount(r.creditAmount)
                    )
                },
                totalRow = listOf(
                    "Total",
                    ReportsDataEngine.formatPlainCsvAmount(report.totalPurchases),
                    ReportsDataEngine.formatPlainCsvAmount(report.totalPurchasePaid),
                    ReportsDataEngine.formatPlainCsvAmount(report.totalPurchaseCredit)
                )
            )
        }
    }

    // ------------------------------------------------------------------------
    // 5. Cashbook (Columns: Date · Details · Mode · In · Out)
    // ------------------------------------------------------------------------
    fun buildCashbookPdf(
        report: CashbookReportData,
        shop: ReportShopHeaderInfo
    ): ReportPdfSpec {
        val fileName = ReportsDataEngine.buildReportFileName("Cashbook", report.range.fileTag, "pdf")
        return ReportPdfSpec(
            fileName = fileName,
            shop = shop,
            reportTitle = "Cashbook",
            periodText = report.range.displayText,
            summaryBoxes = listOf(
                PdfSummaryBox("Money in", CurrencyUtils.formatInr(report.totalMoneyIn), ReportsDataEngine.formatEntryCount(report.rows.count { it.moneyIn > BigDecimal.ZERO })),
                PdfSummaryBox("Money out", CurrencyUtils.formatInr(report.totalMoneyOut), "Net ${formatSignedRupees(report.netAmount)}")
            ),
            columns = listOf(
                PdfColumnSpec("Date", 1.1f, PdfColumnAlign.LEFT),
                PdfColumnSpec("Details", 2.4f, PdfColumnAlign.LEFT),
                PdfColumnSpec("Mode", 0.85f, PdfColumnAlign.LEFT),
                PdfColumnSpec("In", 1.05f, PdfColumnAlign.RIGHT),
                PdfColumnSpec("Out", 1.05f, PdfColumnAlign.RIGHT, boldValues = true)
            ),
            rows = report.rows.map { r ->
                listOf(
                    r.dateLabel,
                    r.description,
                    r.modeLabel,
                    if (r.moneyIn > BigDecimal.ZERO) CurrencyUtils.formatInr(r.moneyIn) else "—",
                    if (r.moneyOut > BigDecimal.ZERO) CurrencyUtils.formatInr(r.moneyOut) else "—"
                )
            },
            totalRow = listOf(
                "Net",
                formatSignedRupees(report.netAmount),
                "",
                CurrencyUtils.formatInr(report.totalMoneyIn),
                CurrencyUtils.formatInr(report.totalMoneyOut)
            )
        )
    }

    fun buildCashbookCsv(report: CashbookReportData): ReportCsvSpec {
        val fileName = ReportsDataEngine.buildReportFileName("Cashbook", report.range.fileTag, "csv")
        return ReportCsvSpec(
            fileName = fileName,
            headers = listOf("Date", "Details", "Mode", "In", "Out"),
            rows = report.rows.map { r ->
                listOf(
                    r.dateLabel,
                    r.description,
                    r.modeLabel,
                    ReportsDataEngine.formatPlainCsvAmount(r.moneyIn),
                    ReportsDataEngine.formatPlainCsvAmount(r.moneyOut)
                )
            },
            totalRow = listOf(
                "Net",
                ReportsDataEngine.formatPlainCsvAmount(report.netAmount),
                "",
                ReportsDataEngine.formatPlainCsvAmount(report.totalMoneyIn),
                ReportsDataEngine.formatPlainCsvAmount(report.totalMoneyOut)
            )
        )
    }

    // ------------------------------------------------------------------------
    // 6. Customer List (Columns: Name · Father and village · Phone · Due)
    // §7: Phone numbers are masked in multi-party shared PDFs
    // ------------------------------------------------------------------------
    fun buildCustomerListPdf(
        report: CustomerListReportData,
        shop: ReportShopHeaderInfo,
        asOfMillis: Long = System.currentTimeMillis()
    ): ReportPdfSpec {
        val dateToken = ReportsDataEngine.formatFileDateToken(asOfMillis)
        val fileName = ReportsDataEngine.buildReportFileName("Customer_list", dateToken, "pdf")
        return ReportPdfSpec(
            fileName = fileName,
            shop = shop,
            reportTitle = "Customer list",
            periodText = "As of ${ReportsDataEngine.formatDateDisplay(asOfMillis)}",
            summaryBoxes = listOf(
                PdfSummaryBox("Customers", report.totalCount.toString(), if (report.query.isNotBlank()) "Filter: ${report.query}" else "All active"),
                PdfSummaryBox("Total due", CurrencyUtils.formatInr(report.totalDue), "${report.rows.count { it.balanceDue > BigDecimal.ZERO }} with udhari")
            ),
            columns = listOf(
                PdfColumnSpec("Name", 1.7f, PdfColumnAlign.LEFT),
                PdfColumnSpec("Father and village", 2.0f, PdfColumnAlign.LEFT),
                PdfColumnSpec("Phone", 1.25f, PdfColumnAlign.LEFT),
                PdfColumnSpec("Due", 1.15f, PdfColumnAlign.RIGHT, boldValues = true)
            ),
            rows = report.rows.map { r ->
                listOf(
                    r.customer.name,
                    r.subtitleLine,
                    r.maskedPhone, // §7 privacy: masked on multi-party PDFs
                    if (r.balanceDue > BigDecimal.ZERO) CurrencyUtils.formatInr(r.balanceDue) else "Clear"
                )
            },
            totalRow = listOf(
                "Total",
                ReportsDataEngine.formatCustomerCount(report.totalCount),
                "",
                CurrencyUtils.formatInr(report.totalDue)
            )
        )
    }

    fun buildCustomerListCsv(
        report: CustomerListReportData,
        asOfMillis: Long = System.currentTimeMillis()
    ): ReportCsvSpec {
        val dateToken = ReportsDataEngine.formatFileDateToken(asOfMillis)
        val fileName = ReportsDataEngine.buildReportFileName("Customer_list", dateToken, "csv")
        return ReportCsvSpec(
            fileName = fileName,
            headers = listOf("Name", "Father", "Village", "Phone", "Due"),
            rows = report.rows.map { r ->
                listOf(
                    r.customer.name,
                    r.customer.fatherName,
                    r.customer.village,
                    r.fullPhone,
                    ReportsDataEngine.formatPlainCsvAmount(r.balanceDue.max(BigDecimal.ZERO))
                )
            },
            totalRow = listOf(
                "Total",
                ReportsDataEngine.formatCustomerCount(report.totalCount),
                "",
                "",
                ReportsDataEngine.formatPlainCsvAmount(report.totalDue)
            )
        )
    }

    // ------------------------------------------------------------------------
    // 7. Supplier List (Columns: Name · Village · Phone · You owe)
    // ------------------------------------------------------------------------
    fun buildSupplierListPdf(
        report: SupplierListReportData,
        shop: ReportShopHeaderInfo,
        asOfMillis: Long = System.currentTimeMillis()
    ): ReportPdfSpec {
        val dateToken = ReportsDataEngine.formatFileDateToken(asOfMillis)
        val fileName = ReportsDataEngine.buildReportFileName("Supplier_list", dateToken, "pdf")
        return ReportPdfSpec(
            fileName = fileName,
            shop = shop,
            reportTitle = "Supplier list",
            periodText = "As of ${ReportsDataEngine.formatDateDisplay(asOfMillis)}",
            summaryBoxes = listOf(
                PdfSummaryBox("Suppliers", report.totalCount.toString(), if (report.query.isNotBlank()) "Filter: ${report.query}" else "All suppliers"),
                PdfSummaryBox("You owe", CurrencyUtils.formatInr(report.totalOwed), "${report.rows.count { it.amountOwed > BigDecimal.ZERO }} pending")
            ),
            columns = listOf(
                PdfColumnSpec("Name", 1.9f, PdfColumnAlign.LEFT),
                PdfColumnSpec("Village", 1.6f, PdfColumnAlign.LEFT),
                PdfColumnSpec("Phone", 1.3f, PdfColumnAlign.LEFT),
                PdfColumnSpec("You owe", 1.2f, PdfColumnAlign.RIGHT, boldValues = true)
            ),
            rows = report.rows.map { r ->
                listOf(
                    r.supplier.name,
                    r.villageLine,
                    r.maskedPhone, // §7 privacy: masked on multi-party PDFs
                    if (r.amountOwed > BigDecimal.ZERO) CurrencyUtils.formatInr(r.amountOwed) else "Clear"
                )
            },
            totalRow = listOf(
                "Total",
                ReportsDataEngine.formatSupplierCount(report.totalCount),
                "",
                CurrencyUtils.formatInr(report.totalOwed)
            )
        )
    }

    fun buildSupplierListCsv(
        report: SupplierListReportData,
        asOfMillis: Long = System.currentTimeMillis()
    ): ReportCsvSpec {
        val dateToken = ReportsDataEngine.formatFileDateToken(asOfMillis)
        val fileName = ReportsDataEngine.buildReportFileName("Supplier_list", dateToken, "csv")
        return ReportCsvSpec(
            fileName = fileName,
            headers = listOf("Name", "Village", "Phone", "You owe"),
            rows = report.rows.map { r ->
                listOf(
                    r.supplier.name,
                    r.villageLine,
                    r.fullPhone,
                    ReportsDataEngine.formatPlainCsvAmount(r.amountOwed.max(BigDecimal.ZERO))
                )
            },
            totalRow = listOf(
                "Total",
                ReportsDataEngine.formatSupplierCount(report.totalCount),
                "",
                ReportsDataEngine.formatPlainCsvAmount(report.totalOwed)
            )
        )
    }

    // ------------------------------------------------------------------------
    // 8. Low Stock (Columns: Item · Pack · Stock · Min · Status)
    // ------------------------------------------------------------------------
    fun buildLowStockPdf(
        report: LowStockReportData,
        shop: ReportShopHeaderInfo,
        asOfMillis: Long = System.currentTimeMillis()
    ): ReportPdfSpec {
        val dateToken = ReportsDataEngine.formatFileDateToken(asOfMillis)
        val fileName = ReportsDataEngine.buildReportFileName("Low_stock", dateToken, "pdf")
        return ReportPdfSpec(
            fileName = fileName,
            shop = shop,
            reportTitle = "Low stock",
            periodText = "As of ${ReportsDataEngine.formatDateDisplay(asOfMillis)}",
            summaryBoxes = listOf(
                PdfSummaryBox("Low", report.lowCount.toString(), "Below minimum"),
                PdfSummaryBox("Out", report.outCount.toString(), "Out of stock")
            ),
            columns = listOf(
                PdfColumnSpec("Item", 2.2f, PdfColumnAlign.LEFT),
                PdfColumnSpec("Pack", 1.35f, PdfColumnAlign.LEFT),
                PdfColumnSpec("Stock", 0.95f, PdfColumnAlign.RIGHT),
                PdfColumnSpec("Min", 0.9f, PdfColumnAlign.RIGHT),
                PdfColumnSpec("Status", 0.8f, PdfColumnAlign.RIGHT, boldValues = true)
            ),
            rows = report.rows.map { r ->
                listOf(r.itemName, r.packLabel, r.stockDisplay, r.minNumberDisplay, r.statusWord)
            },
            totalRow = listOf(
                "Total",
                "${report.rows.size} items",
                "",
                "Low ${report.lowCount}",
                "Out ${report.outCount}"
            )
        )
    }

    fun buildLowStockCsv(
        report: LowStockReportData,
        asOfMillis: Long = System.currentTimeMillis()
    ): ReportCsvSpec {
        val dateToken = ReportsDataEngine.formatFileDateToken(asOfMillis)
        val fileName = ReportsDataEngine.buildReportFileName("Low_stock", dateToken, "csv")
        return ReportCsvSpec(
            fileName = fileName,
            headers = listOf("Item", "Pack", "Stock", "Min", "Status"),
            rows = report.rows.map { r ->
                listOf(r.itemName, r.packLabel, r.stockDisplay, r.minNumberDisplay, r.statusWord)
            }
        )
    }

    // ------------------------------------------------------------------------
    // Existing GST Report & Stock Report real PDF/CSV exports (§9.1)
    // ------------------------------------------------------------------------
    fun isNilRatedFeedProduct(prod: Product?): Boolean {
        val name = prod?.feedName.orEmpty()
        return prod?.isLooseOnly == true ||
            name.contains("Gud", ignoreCase = true) ||
            name.contains("Salt", ignoreCase = true) ||
            name.contains("Makka", ignoreCase = true) ||
            name.contains("Wheat", ignoreCase = true)
    }

    fun buildGstReportPdf(
        shop: ReportShopHeaderInfo,
        gstin: String,
        periodDateRangeText: String,
        filteredSales: List<SaleEntry>,
        filteredPurchases: List<PurchaseInvoice>,
        productsMap: Map<String, Product>
    ): ReportPdfSpec {
        val groupedBills = groupSalesIntoBills(filteredSales)
        val taxable2309 = filteredSales.filter { s ->
            !isNilRatedFeedProduct(productsMap[s.productId])
        }.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.totalSalePrice.max(BigDecimal.ZERO)) }
            .setScale(0, RoundingMode.HALF_UP)
        val nilRated = filteredSales.filter { s ->
            isNilRatedFeedProduct(productsMap[s.productId])
        }.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.totalSalePrice.max(BigDecimal.ZERO)) }
            .setScale(0, RoundingMode.HALF_UP)
        val totalTaxable = taxable2309.add(nilRated)
        val cgst = taxable2309.multiply(BigDecimal("0.025")).setScale(0, RoundingMode.HALF_UP)
        val sgst = taxable2309.multiply(BigDecimal("0.025")).setScale(0, RoundingMode.HALF_UP)
        val totalGst = cgst.add(sgst)
        // Purchase invoice tax breakup is not captured separately; never fabricate a percentage ITC
        val inputTax = BigDecimal.ZERO
        val netPayable = totalGst.subtract(inputTax).max(BigDecimal.ZERO)

        val dateToken = ReportsDataEngine.sanitizeFileToken(periodDateRangeText.replace("–", "-"), "Report")
        val fileName = ReportsDataEngine.buildReportFileName("GST_report", dateToken, "pdf")
        return ReportPdfSpec(
            fileName = fileName,
            shop = shop,
            reportTitle = "GST report",
            periodText = "$periodDateRangeText · GSTIN ${gstin.ifBlank { "Not configured" }}",
            summaryBoxes = listOf(
                PdfSummaryBox("Taxable sales", CurrencyUtils.formatInr(totalTaxable), ReportsDataEngine.formatBillCount(groupedBills.size)),
                PdfSummaryBox("GST collected", CurrencyUtils.formatInr(totalGst), "CGST ${CurrencyUtils.formatInr(cgst)} · SGST ${CurrencyUtils.formatInr(sgst)}"),
                PdfSummaryBox("Net GST payable", CurrencyUtils.formatInr(netPayable), "ITC not recorded (${ReportsDataEngine.formatSupplierBillCount(filteredPurchases.size)})")
            ),
            columns = listOf(
                PdfColumnSpec("HSN", 0.9f, PdfColumnAlign.LEFT),
                PdfColumnSpec("Category", 2.2f, PdfColumnAlign.LEFT),
                PdfColumnSpec("Taxable", 1.15f, PdfColumnAlign.RIGHT),
                PdfColumnSpec("Rate", 0.8f, PdfColumnAlign.RIGHT),
                PdfColumnSpec("Tax", 1.05f, PdfColumnAlign.RIGHT, boldValues = true)
            ),
            rows = listOf(
                listOf("2309", "Cattle feed & oil cakes", CurrencyUtils.formatInr(taxable2309), "5%", CurrencyUtils.formatInr(totalGst)),
                listOf("1005", "Loose / Nil-rated feed", CurrencyUtils.formatInr(nilRated), "0%", "₹0")
            ),
            totalRow = listOf(
                "Total",
                "ITC ₹0 (not recorded)",
                CurrencyUtils.formatInr(totalTaxable),
                "",
                CurrencyUtils.formatInr(netPayable)
            )
        )
    }

    fun buildGstReportCsv(
        gstin: String,
        periodDateRangeText: String,
        filteredSales: List<SaleEntry>,
        filteredPurchases: List<PurchaseInvoice>,
        productsMap: Map<String, Product>
    ): ReportCsvSpec {
        val taxable2309 = filteredSales.filter { s ->
            !isNilRatedFeedProduct(productsMap[s.productId])
        }.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.totalSalePrice.max(BigDecimal.ZERO)) }
            .setScale(0, RoundingMode.HALF_UP)
        val nilRated = filteredSales.filter { s ->
            isNilRatedFeedProduct(productsMap[s.productId])
        }.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.totalSalePrice.max(BigDecimal.ZERO)) }
            .setScale(0, RoundingMode.HALF_UP)
        val cgst = taxable2309.multiply(BigDecimal("0.025")).setScale(0, RoundingMode.HALF_UP)
        val sgst = taxable2309.multiply(BigDecimal("0.025")).setScale(0, RoundingMode.HALF_UP)
        val totalGst = cgst.add(sgst)
        val inputTax = BigDecimal.ZERO
        val netPayable = totalGst.subtract(inputTax).max(BigDecimal.ZERO)

        val dateToken = ReportsDataEngine.sanitizeFileToken(periodDateRangeText.replace("–", "-"), "Report")
        val fileName = ReportsDataEngine.buildReportFileName("GST_report", dateToken, "csv")
        return ReportCsvSpec(
            fileName = fileName,
            headers = listOf("GSTIN", "Period", "HSN", "Category", "TaxableSales", "CGST", "SGST", "TotalGST", "InputTaxCredit", "NetPayable"),
            rows = listOf(
                listOf(
                    gstin.ifBlank { "Not configured" },
                    periodDateRangeText,
                    "2309",
                    "Cattle feed & oil cakes",
                    ReportsDataEngine.formatPlainCsvAmount(taxable2309),
                    ReportsDataEngine.formatPlainCsvAmount(cgst),
                    ReportsDataEngine.formatPlainCsvAmount(sgst),
                    ReportsDataEngine.formatPlainCsvAmount(totalGst),
                    ReportsDataEngine.formatPlainCsvAmount(inputTax),
                    ReportsDataEngine.formatPlainCsvAmount(netPayable)
                ),
                listOf(
                    gstin.ifBlank { "Not configured" },
                    periodDateRangeText,
                    "1005",
                    "Loose / Nil-rated feed",
                    ReportsDataEngine.formatPlainCsvAmount(nilRated),
                    "0",
                    "0",
                    "0",
                    "0",
                    "0"
                )
            )
        )
    }

    fun buildStockReportPdf(
        shop: ReportShopHeaderInfo,
        products: List<Product>,
        metaMap: Map<String, InventoryItemMeta>,
        asOfMillis: Long = System.currentTimeMillis()
    ): ReportPdfSpec {
        var totalCost = BigDecimal.ZERO
        var totalSell = BigDecimal.ZERO
        val pdfRows = products.filter { !it.isDeleted }.map { prod ->
            val stockKg = prod.currentStockKg.max(BigDecimal.ZERO)
            val costPerKg = if (prod.averagePurchaseCostPerKg > BigDecimal.ZERO) prod.averagePurchaseCostPerKg else prod.sellingPricePerKg
            val sellPerKg = if (prod.sellingPricePerKg > BigDecimal.ZERO) prod.sellingPricePerKg else prod.looseSellingPricePerKg
            val itemCost = stockKg.multiply(costPerKg).setScale(0, RoundingMode.HALF_UP)
            val itemSell = stockKg.multiply(sellPerKg).setScale(0, RoundingMode.HALF_UP)
            totalCost = totalCost.add(itemCost)
            totalSell = totalSell.add(itemSell)
            val status = computeStockStatus(prod, metaMap[prod.id] ?: InventoryItemMeta())
            val statusLabel = when (status) {
                InventoryStockStatus.OUT_OF_STOCK -> "Out"
                InventoryStockStatus.LOW -> "Low"
                InventoryStockStatus.IN_STOCK -> "OK"
            }
            listOf(
                formatProductCardTitle(prod),
                formatProductQuantityLabel(prod),
                CurrencyUtils.formatInr(itemCost),
                CurrencyUtils.formatInr(itemSell),
                statusLabel
            )
        }
        val dateToken = ReportsDataEngine.formatFileDateToken(asOfMillis)
        val fileName = ReportsDataEngine.buildReportFileName("Stock_report", dateToken, "pdf")
        return ReportPdfSpec(
            fileName = fileName,
            shop = shop,
            reportTitle = "Stock report",
            periodText = "As of ${ReportsDataEngine.formatDateDisplay(asOfMillis)}",
            summaryBoxes = listOf(
                PdfSummaryBox("Cost value", CurrencyUtils.formatInr(totalCost), "${pdfRows.size} items"),
                PdfSummaryBox("Selling value", CurrencyUtils.formatInr(totalSell), "Potential profit ${CurrencyUtils.formatInr(totalSell.subtract(totalCost).max(BigDecimal.ZERO))}")
            ),
            columns = listOf(
                PdfColumnSpec("Item", 2.3f, PdfColumnAlign.LEFT),
                PdfColumnSpec("Stock", 1.0f, PdfColumnAlign.RIGHT),
                PdfColumnSpec("Cost", 1.15f, PdfColumnAlign.RIGHT),
                PdfColumnSpec("Selling", 1.15f, PdfColumnAlign.RIGHT, boldValues = true),
                PdfColumnSpec("Status", 0.65f, PdfColumnAlign.RIGHT)
            ),
            rows = pdfRows,
            totalRow = listOf(
                "Total",
                "${pdfRows.size} items",
                CurrencyUtils.formatInr(totalCost),
                CurrencyUtils.formatInr(totalSell),
                ""
            )
        )
    }

    fun buildStockReportCsv(
        products: List<Product>,
        metaMap: Map<String, InventoryItemMeta>,
        asOfMillis: Long = System.currentTimeMillis()
    ): ReportCsvSpec {
        var totalCost = BigDecimal.ZERO
        var totalSell = BigDecimal.ZERO
        val csvRows = products.filter { !it.isDeleted }.map { prod ->
            val stockKg = prod.currentStockKg.max(BigDecimal.ZERO)
            val costPerKg = if (prod.averagePurchaseCostPerKg > BigDecimal.ZERO) prod.averagePurchaseCostPerKg else prod.sellingPricePerKg
            val sellPerKg = if (prod.sellingPricePerKg > BigDecimal.ZERO) prod.sellingPricePerKg else prod.looseSellingPricePerKg
            val itemCost = stockKg.multiply(costPerKg).setScale(0, RoundingMode.HALF_UP)
            val itemSell = stockKg.multiply(sellPerKg).setScale(0, RoundingMode.HALF_UP)
            totalCost = totalCost.add(itemCost)
            totalSell = totalSell.add(itemSell)
            val status = computeStockStatus(prod, metaMap[prod.id] ?: InventoryItemMeta())
            val statusLabel = when (status) {
                InventoryStockStatus.OUT_OF_STOCK -> "Out"
                InventoryStockStatus.LOW -> "Low"
                InventoryStockStatus.IN_STOCK -> "OK"
            }
            listOf(
                formatProductCardTitle(prod),
                formatProductQuantityLabel(prod),
                ReportsDataEngine.formatPlainCsvAmount(stockKg),
                ReportsDataEngine.formatPlainCsvAmount(itemCost),
                ReportsDataEngine.formatPlainCsvAmount(itemSell),
                statusLabel
            )
        }
        val dateToken = ReportsDataEngine.formatFileDateToken(asOfMillis)
        val fileName = ReportsDataEngine.buildReportFileName("Stock_report", dateToken, "csv")
        return ReportCsvSpec(
            fileName = fileName,
            headers = listOf("Item", "Stock", "StockKg", "CostValue", "SellingValue", "Status"),
            rows = csvRows,
            totalRow = listOf(
                "Total",
                "${csvRows.size} items",
                "",
                ReportsDataEngine.formatPlainCsvAmount(totalCost),
                ReportsDataEngine.formatPlainCsvAmount(totalSell),
                ""
            )
        )
    }

    fun formatSignedRupees(amount: BigDecimal): String {
        return when {
            amount.compareTo(BigDecimal.ZERO) < 0 -> "−${CurrencyUtils.formatInr(amount.abs())}"
            else -> CurrencyUtils.formatInr(amount)
        }
    }
}
