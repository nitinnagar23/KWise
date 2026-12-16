package com.example.ui.reports

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Customer
import com.example.model.PaymentEntry
import com.example.model.PurchaseEntry
import com.example.model.PurchaseInvoice
import com.example.model.SaleEntry
import com.example.model.SupplierPayment
import com.example.reports.ReportExportBuilders
import com.example.reports.ReportShopHeaderInfo
import com.example.reports.ReportsDataEngine
import com.example.reports.StandardReportPeriod
import com.example.reports.StatementLineRow
import com.example.reports.SupplierProfileSeed
import com.example.reports.SupplierProfileSummary
import com.example.ui.billing.SelectCustomerSheet
import com.example.ui.billing.SelectSupplierSheet
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwBorderStrong
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwGoldText
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextMuted
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwTokens
import com.example.ui.theme.KwUdhari
import com.example.util.CurrencyUtils
import com.example.util.tr
import java.math.BigDecimal

// ============================================================================
// 1. CUSTOMER STATEMENT REPORT SCREEN (§4.2)
// ============================================================================

@Composable
fun CustomerStatementReportScreen(
    customers: List<Customer>,
    allSales: List<SaleEntry>,
    allPayments: List<PaymentEntry>,
    shopHeader: ReportShopHeaderInfo,
    onBack: () -> Unit,
    initialCustomerId: String? = null
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val exportController = rememberReportExportController()

    val eligibleCustomers = remember(customers) {
        customers.filter { c ->
            !c.isDeleted &&
                c.id != "walk_in_customer" &&
                !c.name.equals("Walk-in Customer", ignoreCase = true) &&
                !c.name.equals("Walk-in Cash Customer", ignoreCase = true)
        }.sortedWith(
            compareByDescending<Customer> { it.totalUdhari }
                .thenBy { it.name.lowercase() }
        )
    }

    var selectedCustomerId by remember(initialCustomerId) {
        mutableStateOf(initialCustomerId)
    }
    val resolvedCustomerId = remember(eligibleCustomers, selectedCustomerId) {
        selectedCustomerId?.takeIf { id -> eligibleCustomers.any { it.id == id } }
    }
    var showCustomerPicker by remember { mutableStateOf(false) }

    val overdueCustomerIds = remember(eligibleCustomers, allSales) {
        val thirtyDaysAgo = System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L
        val oldestUnpaidByCustomer = mutableMapOf<String, Long>()
        allSales.forEach { s ->
            if (!s.isDeleted && s.billStatus != "CANCELLED" && s.udhariAmount > BigDecimal.ZERO) {
                val cur = oldestUnpaidByCustomer[s.customerId]
                if (cur == null || s.date < cur) {
                    oldestUnpaidByCustomer[s.customerId] = s.date
                }
            }
        }
        eligibleCustomers.filter { c ->
            c.totalUdhari > BigDecimal.ZERO && (oldestUnpaidByCustomer[c.id] ?: Long.MAX_VALUE) < thirtyDaysAgo
        }.map { it.id }.toSet()
    }

    var selectedPeriod by remember { mutableStateOf(StandardReportPeriod.THIS_MONTH) }
    val initialRange = remember { ReportsDataEngine.resolveDateRange(StandardReportPeriod.THIS_MONTH) }
    var customFromMillis by remember { mutableLongStateOf(initialRange.fromStartMillis) }
    var customToMillis by remember { mutableLongStateOf(initialRange.toEndMillis) }

    val activeRange = remember(selectedPeriod, customFromMillis, customToMillis) {
        ReportsDataEngine.resolveDateRange(
            period = selectedPeriod,
            customFromMillis = customFromMillis,
            customToMillis = customToMillis
        )
    }

    val customersById = remember(customers) { customers.associateBy { it.id } }

    val selectedCustomer = remember(eligibleCustomers, resolvedCustomerId) {
        eligibleCustomers.firstOrNull { it.id == resolvedCustomerId }
    }

    val isSelectedPayer = remember(selectedCustomer, allSales) {
        selectedCustomer != null && com.example.ui.billing.PayerLogic.isCustomerAPayer(selectedCustomer.id, allSales)
    }

    val payerReport = remember(selectedCustomer, isSelectedPayer, customersById, allSales, allPayments, activeRange) {
        if (selectedCustomer != null && isSelectedPayer) {
            ReportsDataEngine.buildPayerStatement(
                payer = selectedCustomer,
                allCustomersById = customersById,
                allSales = allSales,
                allPayments = allPayments,
                range = activeRange
            )
        } else null
    }

    val report = remember(selectedCustomer, isSelectedPayer, customersById, allSales, allPayments, activeRange) {
        if (selectedCustomer != null && !isSelectedPayer) {
            ReportsDataEngine.buildCustomerStatement(
                customer = selectedCustomer,
                allSales = allSales,
                allPayments = allPayments,
                range = activeRange,
                customersById = customersById
            )
        } else null
    }

    val canExport = if (payerReport != null) {
        payerReport.isEquationValid &&
            (payerReport.rows.isNotEmpty() || payerReport.openingDue.compareTo(BigDecimal.ZERO) != 0)
    } else {
        report != null && (report.rows.isNotEmpty() || report.openingBalance.compareTo(BigDecimal.ZERO) != 0)
    }

    Scaffold(
        containerColor = KwBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            ReportFixedBottomExportBar(
                leftLabel = tr("Share", "शेयर"),
                rightLabel = "PDF",
                enabled = canExport,
                controller = exportController,
                leftKind = ActiveExportKind.SHARE_PDF,
                rightKind = ActiveExportKind.PDF,
                onLeftClick = {
                    val pr = payerReport
                    if (pr != null) {
                        exportController.exportPdf(
                            context = context,
                            subject = "${pr.payer.name} · Payer statement (${pr.range.displayText})",
                            shareImmediately = true
                        ) {
                            ReportExportBuilders.buildPayerStatementPdf(pr, shopHeader)
                        }
                    } else {
                        val r = report ?: return@ReportFixedBottomExportBar
                        exportController.exportPdf(
                            context = context,
                            subject = "${r.customer.name} · Customer statement (${r.range.displayText})",
                            shareImmediately = true
                        ) {
                            ReportExportBuilders.buildCustomerStatementPdf(r, shopHeader)
                        }
                    }
                },
                onRightClick = {
                    val pr = payerReport
                    if (pr != null) {
                        exportController.exportPdf(
                            context = context,
                            subject = "${pr.payer.name} · Payer statement (${pr.range.displayText})",
                            shareImmediately = false
                        ) {
                            ReportExportBuilders.buildPayerStatementPdf(pr, shopHeader)
                        }
                    } else {
                        val r = report ?: return@ReportFixedBottomExportBar
                        exportController.exportPdf(
                            context = context,
                            subject = "${r.customer.name} · Customer statement (${r.range.displayText})",
                            shareImmediately = false
                        ) {
                            ReportExportBuilders.buildCustomerStatementPdf(r, shopHeader)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("customer_statement_report_screen"),
            contentPadding = PaddingValues(
                horizontal = KwTokens.SCREEN_PADDING_DP.dp,
                vertical = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ReportScreenHeader(
                    title = if (payerReport != null) {
                        payerReport.payer.name
                    } else {
                        tr("Customer statement", "ग्राहक स्टेटमेंट")
                    },
                    subtitle = if (payerReport != null) {
                        "Payer statement · ${activeRange.displayText}"
                    } else {
                        tr("Bills and payments", "बिल और भुगतान")
                    },
                    onBack = onBack,
                    backTag = "customer_statement_back_btn"
                )
            }

            // Party Picker Card (§4.2)
            item {
                PartyPickerFieldCard(
                    label = if (payerReport != null) tr("PAYER", "पेयर") else tr("CUSTOMER", "ग्राहक"),
                    selectedName = selectedCustomer?.name ?: tr("Select a customer", "ग्राहक चुनें"),
                    selectedSubtitle = selectedCustomer?.let { c ->
                        val sub = ReportsDataEngine.formatCustomerSubtitle(c)
                        val phone = c.getTaggedPhones().firstOrNull()?.number?.takeIf { it.isNotBlank() } ?: c.phone.trim()
                        listOf(sub, phone).filter { it.isNotBlank() }.joinToString(" · ")
                    } ?: tr("Tap to search customers", "ग्राहक खोजने के लिए टैप करें"),
                    enabled = eligibleCustomers.isNotEmpty(),
                    testTag = "customer_statement_picker_btn",
                    onClick = { showCustomerPicker = true }
                )
            }

            // Period Chips + Date Range + From/To Pickers (§4.2)
            item {
                StandardReportPeriodChipsRow(
                    selectedPeriod = selectedPeriod,
                    onSelectPeriod = { period ->
                        selectedPeriod = period
                        if (period != StandardReportPeriod.CUSTOM) {
                            val r = ReportsDataEngine.resolveDateRange(period)
                            customFromMillis = r.fromStartMillis
                            customToMillis = r.toEndMillis
                        }
                    },
                    tagPrefix = "cust_stmt_period"
                )
            }

            item {
                ReportCustomDateFieldsRow(
                    fromMillis = activeRange.fromStartMillis,
                    toMillis = activeRange.toEndMillis,
                    onFromChanged = { picked ->
                        customFromMillis = picked
                        customToMillis = maxOf(activeRange.toEndMillis, picked)
                        selectedPeriod = StandardReportPeriod.CUSTOM
                    },
                    onToChanged = { picked ->
                        customToMillis = picked
                        customFromMillis = minOf(activeRange.fromStartMillis, picked)
                        selectedPeriod = StandardReportPeriod.CUSTOM
                    }
                )
            }

            item {
                Text(
                    text = activeRange.displayText,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = KwTextSecondary,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                )
            }

            if (payerReport != null) {
                item {
                    PayerStatementSummaryBoxes(report = payerReport)
                }
                if (payerReport.rows.isEmpty()) {
                    item {
                        ReportEmptyStateCard(
                            message = tr("No entries in this period.", "इस अवधि में कोई प्रविष्टि नहीं है।")
                        )
                    }
                } else {
                    item {
                        PayerStatementEntriesCard(rows = payerReport.rows)
                    }
                }
                item {
                    PayerStatementTotalsCard(report = payerReport)
                }
            } else if (selectedCustomer == null) {
                item {
                    if (eligibleCustomers.isEmpty()) {
                        ReportEmptyStateCard(
                            message = tr("No customers available yet.", "अभी कोई ग्राहक उपलब्ध नहीं है।")
                        )
                    } else {
                        Surface(
                            onClick = { showCustomerPicker = true },
                            shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                            color = KwCard,
                            border = BorderStroke(1.dp, KwBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = tr("Select a customer to view statement", "स्टेटमेंट देखने के लिए ग्राहक चुनें"),
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwText
                                )
                                Text(
                                    text = tr("Tap here or choose from the customer picker above", "ऊपर ग्राहक चुनें पर टैप करें"),
                                    fontSize = 13.sp,
                                    color = KwTextSecondary
                                )
                            }
                        }
                    }
                }
            } else if (report == null) {
                item {
                    ReportEmptyStateCard(
                        message = tr("No customers available yet.", "अभी कोई ग्राहक उपलब्ध नहीं है।")
                    )
                }
            } else {
                // 2 Summary Boxes: Opening due & Closing due
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ReportSummaryBox(
                            label = tr("Opening due", "शुरुआती बकाया"),
                            value = ReportExportBuilders.formatSignedRupees(report.openingBalance),
                            helper = tr("Before ${ReportsDataEngine.formatDateDisplay(report.range.fromStartMillis)}", "शुरुआत से पहले"),
                            valueColor = if (report.openingBalance > BigDecimal.ZERO) KwUdhari else KwText,
                            modifier = Modifier.weight(1f)
                        )
                        ReportSummaryBox(
                            label = tr("Closing due", "अंतिम बकाया"),
                            value = ReportExportBuilders.formatSignedRupees(report.closingBalance),
                            helper = ReportsDataEngine.formatEntryCount(report.rows.size),
                            valueColor = when {
                                report.closingBalance > BigDecimal.ZERO -> KwUdhari
                                report.closingBalance < BigDecimal.ZERO -> KwClear
                                else -> KwText
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Entries Card with Running Balance + Total Row
                if (report.rows.isEmpty()) {
                    item {
                        ReportEmptyStateCard()
                    }
                } else {
                    item {
                        StatementEntriesCard(
                            openingLabel = tr("Opening balance", "शुरुआती बकाया"),
                            openingDate = ReportsDataEngine.formatDateDisplay(report.range.fromStartMillis),
                            openingAmount = report.openingBalance,
                            debitWord = tr("Bill", "बिल"),
                            rows = report.rows,
                            totalDebit = report.totalBills,
                            totalCredit = report.totalPayments,
                            closingBalance = report.closingBalance
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showCustomerPicker) {
        SelectCustomerSheet(
            customers = eligibleCustomers,
            overdueCustomerIds = overdueCustomerIds,
            onSelectCustomer = { customer ->
                selectedCustomerId = customer.id
                showCustomerPicker = false
            },
            onAddNewCustomer = null,
            showAddNewCustomer = false,
            onDismiss = { showCustomerPicker = false }
        )
    }
}

// ============================================================================
// 2. SUPPLIER STATEMENT REPORT SCREEN (§4.2)
// ============================================================================

@Composable
fun SupplierStatementReportScreen(
    allInvoices: List<PurchaseInvoice>,
    allSupplierPayments: List<SupplierPayment>,
    shopHeader: ReportShopHeaderInfo,
    onBack: () -> Unit,
    savedSuppliers: List<SupplierProfileSeed> = emptyList(),
    legacyPurchases: List<PurchaseEntry> = emptyList()
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val exportController = rememberReportExportController()

    val suppliers = remember(allInvoices, allSupplierPayments, savedSuppliers, legacyPurchases) {
        ReportsDataEngine.buildSupplierProfiles(
            allInvoices = allInvoices,
            allSupplierPayments = allSupplierPayments,
            savedSuppliers = savedSuppliers,
            legacyPurchases = legacyPurchases
        )
    }

    var selectedSupplierKey by remember { mutableStateOf<String?>(null) }
    val resolvedSupplierKey = remember(suppliers, selectedSupplierKey) {
        selectedSupplierKey?.takeIf { k -> suppliers.any { it.key == k } }
    }
    var showSupplierPicker by remember { mutableStateOf(false) }

    var selectedPeriod by remember { mutableStateOf(StandardReportPeriod.THIS_MONTH) }
    val initialRange = remember { ReportsDataEngine.resolveDateRange(StandardReportPeriod.THIS_MONTH) }
    var customFromMillis by remember { mutableLongStateOf(initialRange.fromStartMillis) }
    var customToMillis by remember { mutableLongStateOf(initialRange.toEndMillis) }

    val activeRange = remember(selectedPeriod, customFromMillis, customToMillis) {
        ReportsDataEngine.resolveDateRange(
            period = selectedPeriod,
            customFromMillis = customFromMillis,
            customToMillis = customToMillis
        )
    }

    val selectedSupplier: SupplierProfileSummary? = remember(suppliers, resolvedSupplierKey) {
        suppliers.firstOrNull { it.key == resolvedSupplierKey }
    }

    val report = remember(selectedSupplier, allInvoices, allSupplierPayments, legacyPurchases, activeRange) {
        selectedSupplier?.let { sup ->
            ReportsDataEngine.buildSupplierStatement(
                supplier = sup,
                allInvoices = allInvoices,
                allSupplierPayments = allSupplierPayments,
                range = activeRange,
                legacyPurchases = legacyPurchases
            )
        }
    }

    val canExport = report != null && (report.rows.isNotEmpty() || report.openingOwed.compareTo(BigDecimal.ZERO) != 0)

    Scaffold(
        containerColor = KwBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            ReportFixedBottomExportBar(
                leftLabel = tr("Share", "शेयर"),
                rightLabel = "PDF",
                enabled = canExport,
                controller = exportController,
                leftKind = ActiveExportKind.SHARE_PDF,
                rightKind = ActiveExportKind.PDF,
                onLeftClick = {
                    val r = report ?: return@ReportFixedBottomExportBar
                    exportController.exportPdf(
                        context = context,
                        subject = "${r.supplier.name} · Supplier statement (${r.range.displayText})",
                        shareImmediately = true
                    ) {
                        ReportExportBuilders.buildSupplierStatementPdf(r, shopHeader)
                    }
                },
                onRightClick = {
                    val r = report ?: return@ReportFixedBottomExportBar
                    exportController.exportPdf(
                        context = context,
                        subject = "${r.supplier.name} · Supplier statement (${r.range.displayText})",
                        shareImmediately = false
                    ) {
                        ReportExportBuilders.buildSupplierStatementPdf(r, shopHeader)
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("supplier_statement_report_screen"),
            contentPadding = PaddingValues(
                horizontal = KwTokens.SCREEN_PADDING_DP.dp,
                vertical = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ReportScreenHeader(
                    title = tr("Supplier statement", "सप्लायर स्टेटमेंट"),
                    subtitle = tr("Purchases and payments", "खरीद और भुगतान"),
                    onBack = onBack,
                    backTag = "supplier_statement_back_btn"
                )
            }

            item {
                PartyPickerFieldCard(
                    label = tr("SUPPLIER", "सप्लायर"),
                    selectedName = selectedSupplier?.name ?: tr("Select a supplier", "सप्लायर चुनें"),
                    selectedSubtitle = selectedSupplier?.let { s ->
                        listOf(s.village, s.phone).filter { it.isNotBlank() }.joinToString(" · ")
                            .ifBlank { ReportsDataEngine.formatSupplierBillCount(s.invoiceCount) }
                    } ?: tr("Tap to search suppliers", "सप्लायर खोजने के लिए टैप करें"),
                    enabled = suppliers.isNotEmpty(),
                    testTag = "supplier_statement_picker_btn",
                    onClick = { showSupplierPicker = true }
                )
            }

            item {
                StandardReportPeriodChipsRow(
                    selectedPeriod = selectedPeriod,
                    onSelectPeriod = { period ->
                        selectedPeriod = period
                        if (period != StandardReportPeriod.CUSTOM) {
                            val r = ReportsDataEngine.resolveDateRange(period)
                            customFromMillis = r.fromStartMillis
                            customToMillis = r.toEndMillis
                        }
                    },
                    tagPrefix = "sup_stmt_period"
                )
            }

            item {
                ReportCustomDateFieldsRow(
                    fromMillis = activeRange.fromStartMillis,
                    toMillis = activeRange.toEndMillis,
                    onFromChanged = { picked ->
                        customFromMillis = picked
                        customToMillis = maxOf(activeRange.toEndMillis, picked)
                        selectedPeriod = StandardReportPeriod.CUSTOM
                    },
                    onToChanged = { picked ->
                        customToMillis = picked
                        customFromMillis = minOf(activeRange.fromStartMillis, picked)
                        selectedPeriod = StandardReportPeriod.CUSTOM
                    }
                )
            }

            item {
                Text(
                    text = activeRange.displayText,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = KwTextSecondary,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                )
            }

            if (selectedSupplier == null) {
                item {
                    if (suppliers.isEmpty()) {
                        ReportEmptyStateCard(
                            message = tr("No suppliers added yet.", "अभी कोई सप्लायर नहीं जोड़ा गया है।")
                        )
                    } else {
                        Surface(
                            onClick = { showSupplierPicker = true },
                            shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                            color = KwCard,
                            border = BorderStroke(1.dp, KwBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = tr("Select a supplier to view statement", "स्टेटमेंट देखने के लिए सप्लायर चुनें"),
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwText
                                )
                                Text(
                                    text = tr("Tap here or choose from the supplier picker above", "ऊपर सप्लायर चुनें पर टैप करें"),
                                    fontSize = 13.sp,
                                    color = KwTextSecondary
                                )
                            }
                        }
                    }
                }
            } else if (report == null) {
                item {
                    ReportEmptyStateCard(
                        message = tr("No suppliers added yet.", "अभी कोई सप्लायर नहीं जोड़ा गया है।")
                    )
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ReportSummaryBox(
                            label = tr("Opening owed", "शुरुआती बकाया"),
                            value = ReportExportBuilders.formatSignedRupees(report.openingOwed),
                            helper = tr("Before ${ReportsDataEngine.formatDateDisplay(report.range.fromStartMillis)}", "शुरुआत से पहले"),
                            valueColor = if (report.openingOwed > BigDecimal.ZERO) KwUdhari else KwText,
                            modifier = Modifier.weight(1f)
                        )
                        ReportSummaryBox(
                            label = tr("You owe", "आपका बकाया"),
                            value = ReportExportBuilders.formatSignedRupees(report.closingOwed),
                            helper = ReportsDataEngine.formatEntryCount(report.rows.size),
                            valueColor = when {
                                report.closingOwed > BigDecimal.ZERO -> KwUdhari
                                report.closingOwed < BigDecimal.ZERO -> KwClear
                                else -> KwText
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (report.rows.isEmpty() && report.openingOwed.compareTo(BigDecimal.ZERO) == 0) {
                    item {
                        ReportEmptyStateCard()
                    }
                } else {
                    item {
                        StatementEntriesCard(
                            openingLabel = tr("Opening owed", "शुरुआती बकाया"),
                            openingDate = ReportsDataEngine.formatDateDisplay(report.range.fromStartMillis),
                            openingAmount = report.openingOwed,
                            debitWord = tr("Purchase", "खरीद"),
                            rows = report.rows,
                            totalDebit = report.totalPurchases,
                            totalCredit = report.totalPayments,
                            closingBalance = report.closingOwed
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showSupplierPicker) {
        SelectSupplierSheet(
            suppliers = suppliers,
            onSelectSupplier = { supplier ->
                selectedSupplierKey = supplier.key
                showSupplierPicker = false
            },
            onDismiss = { showSupplierPicker = false }
        )
    }
}

// ============================================================================
// 3. CUSTOMER LIST REPORT SCREEN (§4.6)
// ============================================================================

@Composable
fun CustomerListReportScreen(
    customers: List<Customer>,
    shopHeader: ReportShopHeaderInfo,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val exportController = rememberReportExportController()
    var searchQuery by remember { mutableStateOf("") }

    val report = remember(customers, searchQuery) {
        ReportsDataEngine.buildCustomerListReport(customers = customers, query = searchQuery)
    }

    val canExport = report.rows.isNotEmpty()

    Scaffold(
        containerColor = KwBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            ReportFixedBottomExportBar(
                leftLabel = tr("Excel / CSV", "Excel / CSV"),
                rightLabel = "PDF",
                enabled = canExport,
                controller = exportController,
                onLeftClick = {
                    exportController.exportCsv(
                        context = context,
                        subject = "Customer list"
                    ) {
                        Result.success(ReportExportBuilders.buildCustomerListCsv(report))
                    }
                },
                onRightClick = {
                    exportController.exportPdf(
                        context = context,
                        subject = "Customer list"
                    ) {
                        Result.success(ReportExportBuilders.buildCustomerListPdf(report, shopHeader))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("customer_list_report_screen"),
            contentPadding = PaddingValues(
                horizontal = KwTokens.SCREEN_PADDING_DP.dp,
                vertical = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ReportScreenHeader(
                    title = tr("Customer list", "ग्राहक सूची"),
                    subtitle = tr("Name, father, village, phone, balance", "नाम, पिता, गाँव, फ़ोन, बकाया"),
                    onBack = onBack,
                    backTag = "customer_list_back_btn"
                )
            }

            // 52dp Search Field (§4.6)
            item {
                ReportSearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = tr("Search name or phone", "नाम या फ़ोन खोजें"),
                    testTag = "customer_list_search_input"
                )
            }

            // 2 Summary Boxes: Count & Total due
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReportSummaryBox(
                        label = tr("Customers", "ग्राहक"),
                        value = report.totalCount.toString(),
                        helper = tr("Sorted by due", "बकाया के क्रम में"),
                        modifier = Modifier.weight(1f)
                    )
                    ReportSummaryBox(
                        label = tr("Total due", "कुल बकाया"),
                        value = CurrencyUtils.formatInr(report.totalDue),
                        helper = "${report.rows.count { it.balanceDue > BigDecimal.ZERO }} ${tr("with udhari", "उधारी वाले")}",
                        valueColor = if (report.totalDue > BigDecimal.ZERO) KwUdhari else KwText,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (report.rows.isEmpty()) {
                item {
                    ReportEmptyStateCard(
                        message = if (searchQuery.isNotBlank()) {
                            tr("No matching customers found.", "कोई मिलता हुआ ग्राहक नहीं मिला।")
                        } else {
                            tr("No customers added yet.", "अभी कोई ग्राहक नहीं जोड़ा गया है।")
                        }
                    )
                }
            } else {
                item {
                    Surface(
                        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                        color = KwCard,
                        border = BorderStroke(1.dp, KwBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            report.rows.forEachIndexed { idx, row ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        color = KwBorder,
                                        thickness = 1.dp,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                                PartyListRowItem(
                                    initials = row.initials,
                                    name = row.customer.name,
                                    subtitle = row.subtitleLine,
                                    balanceText = if (row.balanceDue > BigDecimal.ZERO) {
                                        CurrencyUtils.formatInr(row.balanceDue)
                                    } else {
                                        tr("Clear", "क्लियर")
                                    },
                                    balanceIsDue = row.balanceDue > BigDecimal.ZERO,
                                    fullPhone = row.fullPhone
                                )
                            }

                            HorizontalDivider(color = KwBorderStrong, thickness = 1.dp)

                            // Total Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = tr("Total", "कुल"),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwText
                                    )
                                    Text(
                                        text = ReportsDataEngine.formatCustomerCount(report.totalCount),
                                        fontSize = 13.sp,
                                        color = KwTextSecondary
                                    )
                                }
                                Text(
                                    text = CurrencyUtils.formatInr(report.totalDue),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (report.totalDue > BigDecimal.ZERO) KwUdhari else KwText,
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

// ============================================================================
// 4. SUPPLIER LIST REPORT SCREEN (§4.6)
// ============================================================================

@Composable
fun SupplierListReportScreen(
    allInvoices: List<PurchaseInvoice>,
    allSupplierPayments: List<SupplierPayment>,
    shopHeader: ReportShopHeaderInfo,
    onBack: () -> Unit,
    savedSuppliers: List<SupplierProfileSeed> = emptyList(),
    legacyPurchases: List<PurchaseEntry> = emptyList()
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val exportController = rememberReportExportController()
    var searchQuery by remember { mutableStateOf("") }

    val report = remember(allInvoices, allSupplierPayments, savedSuppliers, legacyPurchases, searchQuery) {
        ReportsDataEngine.buildSupplierListReport(
            allInvoices = allInvoices,
            allSupplierPayments = allSupplierPayments,
            query = searchQuery,
            savedSuppliers = savedSuppliers,
            legacyPurchases = legacyPurchases
        )
    }

    val canExport = report.rows.isNotEmpty()

    Scaffold(
        containerColor = KwBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            ReportFixedBottomExportBar(
                leftLabel = tr("Excel / CSV", "Excel / CSV"),
                rightLabel = "PDF",
                enabled = canExport,
                controller = exportController,
                onLeftClick = {
                    exportController.exportCsv(
                        context = context,
                        subject = "Supplier list"
                    ) {
                        Result.success(ReportExportBuilders.buildSupplierListCsv(report))
                    }
                },
                onRightClick = {
                    exportController.exportPdf(
                        context = context,
                        subject = "Supplier list"
                    ) {
                        Result.success(ReportExportBuilders.buildSupplierListPdf(report, shopHeader))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("supplier_list_report_screen"),
            contentPadding = PaddingValues(
                horizontal = KwTokens.SCREEN_PADDING_DP.dp,
                vertical = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ReportScreenHeader(
                    title = tr("Supplier list", "सप्लायर सूची"),
                    subtitle = tr("Name, village, phone, amount owed", "नाम, गाँव, फ़ोन, बकाया राशि"),
                    onBack = onBack,
                    backTag = "supplier_list_back_btn"
                )
            }

            item {
                ReportSearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = tr("Search supplier or phone", "सप्लायर या फ़ोन खोजें"),
                    testTag = "supplier_list_search_input"
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReportSummaryBox(
                        label = tr("Suppliers", "सप्लायर"),
                        value = report.totalCount.toString(),
                        helper = tr("Sorted by owed", "बकाया के क्रम में"),
                        modifier = Modifier.weight(1f)
                    )
                    ReportSummaryBox(
                        label = tr("You owe", "आपका बकाया"),
                        value = CurrencyUtils.formatInr(report.totalOwed),
                        helper = "${report.rows.count { it.amountOwed > BigDecimal.ZERO }} ${tr("pending", "बाकी")}",
                        valueColor = if (report.totalOwed > BigDecimal.ZERO) KwUdhari else KwText,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (report.rows.isEmpty()) {
                item {
                    ReportEmptyStateCard(
                        message = if (searchQuery.isNotBlank()) {
                            tr("No matching suppliers found.", "कोई मिलता हुआ सप्लायर नहीं मिला।")
                        } else {
                            tr("No suppliers added yet.", "अभी कोई सप्लायर नहीं जोड़ा गया है।")
                        }
                    )
                }
            } else {
                item {
                    Surface(
                        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                        color = KwCard,
                        border = BorderStroke(1.dp, KwBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            report.rows.forEachIndexed { idx, row ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        color = KwBorder,
                                        thickness = 1.dp,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                                PartyListRowItem(
                                    initials = row.initials,
                                    name = row.supplier.name,
                                    subtitle = row.villageLine,
                                    balanceText = if (row.amountOwed > BigDecimal.ZERO) {
                                        CurrencyUtils.formatInr(row.amountOwed)
                                    } else {
                                        tr("Clear", "क्लियर")
                                    },
                                    balanceIsDue = row.amountOwed > BigDecimal.ZERO,
                                    fullPhone = row.fullPhone
                                )
                            }

                            HorizontalDivider(color = KwBorderStrong, thickness = 1.dp)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = tr("Total", "कुल"),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwText
                                    )
                                    Text(
                                        text = ReportsDataEngine.formatSupplierCount(report.totalCount),
                                        fontSize = 13.sp,
                                        color = KwTextSecondary
                                    )
                                }
                                Text(
                                    text = CurrencyUtils.formatInr(report.totalOwed),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (report.totalOwed > BigDecimal.ZERO) KwUdhari else KwText,
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

// ============================================================================
// Shared Private Components for Statements & Party Lists
// ============================================================================

@Composable
private fun PartyPickerFieldCard(
    label: String,
    selectedName: String,
    selectedSubtitle: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwTextSecondary,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = selectedName,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (selectedSubtitle.isNotBlank()) {
                    Text(
                        text = selectedSubtitle,
                        fontSize = 13.sp,
                        color = KwTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = KwTextSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun StatementEntriesCard(
    openingLabel: String,
    openingDate: String,
    openingAmount: BigDecimal,
    debitWord: String,
    rows: List<StatementLineRow>,
    totalDebit: BigDecimal,
    totalCredit: BigDecimal,
    closingBalance: BigDecimal
) {
    Surface(
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Opening row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KwRaised)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = openingLabel,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwText
                    )
                    Text(
                        text = openingDate,
                        fontSize = 12.5.sp,
                        color = KwTextSecondary
                    )
                }
                Text(
                    text = ReportExportBuilders.formatSignedRupees(openingAmount),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (openingAmount > BigDecimal.ZERO) KwUdhari else KwText,
                    style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum")
                )
            }

            rows.forEach { row ->
                HorizontalDivider(
                    color = KwBorder,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 68.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = row.details,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val movementText = buildString {
                            append(row.dateLabel)
                            if (row.debitAmount > BigDecimal.ZERO) {
                                append(" · $debitWord ${CurrencyUtils.formatInr(row.debitAmount)}")
                            }
                            if (row.creditAmount > BigDecimal.ZERO) {
                                append(" · ${tr("Paid", "भुगतान")} ${CurrencyUtils.formatInr(row.creditAmount)}")
                            }
                        }
                        Text(
                            text = movementText,
                            fontSize = 13.sp,
                            color = if (row.debitAmount.compareTo(BigDecimal.ZERO) == 0 && row.creditAmount > BigDecimal.ZERO) {
                                KwClear
                            } else {
                                KwTextSecondary
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = ReportExportBuilders.formatSignedRupees(row.runningBalance),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                row.runningBalance > BigDecimal.ZERO -> KwUdhari
                                row.runningBalance < BigDecimal.ZERO -> KwClear
                                else -> KwText
                            },
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum")
                        )
                        Text(
                            text = tr("Balance", "बकाया"),
                            fontSize = 11.5.sp,
                            color = KwTextMuted
                        )
                    }
                }
            }

            HorizontalDivider(color = KwBorderStrong, thickness = 1.dp)

            // Total Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Total", "कुल"),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = KwText
                    )
                    Text(
                        text = "$debitWord ${CurrencyUtils.formatInr(totalDebit)} · ${tr("Paid", "भुगतान")} ${CurrencyUtils.formatInr(totalCredit)}",
                        fontSize = 13.sp,
                        color = KwTextSecondary,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                    )
                }
                Text(
                    text = ReportExportBuilders.formatSignedRupees(closingBalance),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        closingBalance > BigDecimal.ZERO -> KwUdhari
                        closingBalance < BigDecimal.ZERO -> KwClear
                        else -> KwText
                    },
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

@Composable
private fun PartyListRowItem(
    initials: String,
    name: String,
    subtitle: String,
    balanceText: String,
    balanceIsDue: Boolean,
    fullPhone: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = KwTokens.LIST_ROW_MIN_HEIGHT_DP.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 40dp Gold Initial Avatar (§4.6)
        Surface(
            shape = CircleShape,
            color = KwRaised,
            border = BorderStroke(1.dp, KwBorder),
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = initials,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwGoldText
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = name,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = KwText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = KwTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = balanceText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (balanceIsDue) KwUdhari else KwText,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.End,
                style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum")
            )
            if (fullPhone.isNotBlank()) {
                Text(
                    text = fullPhone,
                    fontSize = 12.5.sp,
                    color = KwTextSecondary,
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

@Composable
private fun ReportSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    testTag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
            Text(
                text = placeholder,
                fontSize = 15.sp,
                color = KwTextMuted
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = KwTextSecondary,
                modifier = Modifier.size(20.dp)
            )
        },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = tr("Clear", "साफ़ करें"),
                        tint = KwTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = KwCard,
            unfocusedContainerColor = KwCard,
            focusedBorderColor = KwPrimary,
            unfocusedBorderColor = KwBorder,
            focusedTextColor = KwText,
            unfocusedTextColor = KwText
        ),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = KwTokens.INPUT_HEIGHT_DP.dp)
            .testTag(testTag)
    )
}
