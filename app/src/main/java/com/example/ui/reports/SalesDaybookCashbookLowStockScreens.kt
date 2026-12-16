package com.example.ui.reports

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Customer
import com.example.model.PaymentEntry
import com.example.model.Product
import com.example.model.PurchaseInvoice
import com.example.model.SaleEntry
import com.example.model.SupplierPayment
import com.example.reports.DayBookMode
import com.example.reports.LowStockFilter
import com.example.reports.ReportExportBuilders
import com.example.reports.ReportShopHeaderInfo
import com.example.reports.ReportsDataEngine
import com.example.reports.SalePaymentSplit
import com.example.reports.StandardReportPeriod
import com.example.ui.cashbook.CashbookEntry
import com.example.ui.inventory.InventoryItemMeta
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwBorderStrong
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwOnPrimary
import com.example.ui.theme.KwOverdue
import com.example.ui.theme.KwOverduePillBg
import com.example.ui.theme.KwOverduePillBorder
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwSelected
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwTokens
import com.example.ui.theme.KwUdhari
import com.example.ui.theme.KwUdhariPillBg
import com.example.ui.theme.KwUdhariPillBorder
import com.example.util.CurrencyUtils
import com.example.util.tr
import java.math.BigDecimal

// ============================================================================
// 5. SALES REPORT SCREEN (§4.3)
// ============================================================================

@Composable
fun SalesReportScreen(
    allSales: List<SaleEntry>,
    customers: List<Customer>,
    shopHeader: ReportShopHeaderInfo,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val exportController = rememberReportExportController()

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

    val report = remember(allSales, customersById, activeRange) {
        ReportsDataEngine.buildSalesReport(
            allSales = allSales,
            customersById = customersById,
            range = activeRange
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
                        subject = "Sales report (${report.range.displayText})"
                    ) {
                        Result.success(ReportExportBuilders.buildSalesReportCsv(report))
                    }
                },
                onRightClick = {
                    exportController.exportPdf(
                        context = context,
                        subject = "Sales report (${report.range.displayText})"
                    ) {
                        Result.success(ReportExportBuilders.buildSalesReportPdf(report, shopHeader))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("sales_report_screen"),
            contentPadding = PaddingValues(
                horizontal = KwTokens.SCREEN_PADDING_DP.dp,
                vertical = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ReportScreenHeader(
                    title = tr("Sales report", "बिक्री रिपोर्ट"),
                    subtitle = tr("Cash, UPI and udhari", "नकद, UPI और उधारी"),
                    onBack = onBack,
                    backTag = "sales_report_back_btn"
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
                    tagPrefix = "sales_report_period"
                )
            }

            if (selectedPeriod == StandardReportPeriod.CUSTOM) {
                item {
                    ReportCustomDateFieldsRow(
                        fromMillis = activeRange.fromStartMillis,
                        toMillis = activeRange.toEndMillis,
                        onFromChanged = { customFromMillis = it },
                        onToChanged = { customToMillis = it }
                    )
                }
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

            // 2 Summary Boxes: Total sales & Collected
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReportSummaryBox(
                        label = tr("Total sales", "कुल बिक्री"),
                        value = CurrencyUtils.formatInr(report.totalSales),
                        helper = ReportsDataEngine.formatBillCount(report.billCount),
                        modifier = Modifier.weight(1f)
                    )
                    ReportSummaryBox(
                        label = tr("Collected", "वसूली"),
                        value = CurrencyUtils.formatInr(report.collectedAtSale),
                        helper = tr("Cash & UPI at sale", "नकद व UPI बिक्री पर"),
                        valueColor = KwClear,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Split Card: Cash / UPI / Udhari (§4.3)
            item {
                Surface(
                    shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                    color = KwCard,
                    border = BorderStroke(1.dp, KwBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SplitColumnCell(
                            label = tr("CASH", "नकद"),
                            amount = CurrencyUtils.formatInr(report.cashTotal),
                            amountColor = KwText,
                            modifier = Modifier.weight(1f)
                        )
                        SplitColumnCell(
                            label = "UPI",
                            amount = CurrencyUtils.formatInr(report.upiTotal),
                            amountColor = KwText,
                            modifier = Modifier.weight(1f)
                        )
                        SplitColumnCell(
                            label = tr("UDHARI", "उधारी"),
                            amount = CurrencyUtils.formatInr(report.udhariTotal),
                            amountColor = if (report.udhariTotal > BigDecimal.ZERO) KwUdhari else KwText,
                            alignEnd = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (report.rows.isEmpty()) {
                item { ReportEmptyStateCard() }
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
                                val isUdhariRow = row.split == SalePaymentSplit.UDHARI ||
                                    row.split == SalePaymentSplit.PARTIAL_CASH ||
                                    row.split == SalePaymentSplit.PARTIAL_UPI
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
                                            text = "#${row.billNumber} · ${row.customerName}",
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = KwText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${row.dateLabel} · ${row.modeLabel}",
                                            fontSize = 13.sp,
                                            color = if (isUdhariRow) KwUdhari else KwTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                                        )
                                    }
                                    Text(
                                        text = CurrencyUtils.formatInr(row.amount),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isUdhariRow) KwUdhari else KwText,
                                        maxLines = 1,
                                        softWrap = false,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum")
                                    )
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
                                Column {
                                    Text(
                                        text = tr("Total", "कुल"),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwText
                                    )
                                    Text(
                                        text = ReportsDataEngine.formatBillCount(report.billCount),
                                        fontSize = 13.sp,
                                        color = KwTextSecondary
                                    )
                                }
                                Text(
                                    text = CurrencyUtils.formatInr(report.totalSales),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = KwText,
                                    maxLines = 1,
                                    softWrap = false,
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

@Composable
private fun SplitColumnCell(
    label: String,
    amount: String,
    amountColor: Color,
    alignEnd: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = KwTextSecondary,
            letterSpacing = 0.5.sp
        )
        Text(
            text = amount,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = amountColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum")
        )
    }
}

// ============================================================================
// 6. DAY BOOK REPORT SCREEN (§4.4)
// ============================================================================

@Composable
fun DayBookReportScreen(
    allSales: List<SaleEntry>,
    allPayments: List<PaymentEntry>,
    allInvoices: List<PurchaseInvoice>,
    allSupplierPayments: List<SupplierPayment>,
    manualEntries: List<CashbookEntry>,
    customers: List<Customer>,
    shopHeader: ReportShopHeaderInfo,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val exportController = rememberReportExportController()

    var selectedMode by remember { mutableStateOf(DayBookMode.SALES) }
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

    val report = remember(
        selectedMode,
        allSales,
        allPayments,
        allInvoices,
        allSupplierPayments,
        manualEntries,
        customersById,
        activeRange
    ) {
        ReportsDataEngine.buildDayBookReport(
            mode = selectedMode,
            allSales = allSales,
            allPayments = allPayments,
            allInvoices = allInvoices,
            allSupplierPayments = allSupplierPayments,
            manualEntries = manualEntries,
            customersById = customersById,
            range = activeRange
        )
    }

    val activeRowCount = if (selectedMode == DayBookMode.SALES) report.salesRows.size else report.purchasesRows.size
    val canExport = activeRowCount > 0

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
                        subject = "Day book (${report.range.displayText})"
                    ) {
                        Result.success(ReportExportBuilders.buildDayBookCsv(report))
                    }
                },
                onRightClick = {
                    exportController.exportPdf(
                        context = context,
                        subject = "Day book (${report.range.displayText})"
                    ) {
                        Result.success(ReportExportBuilders.buildDayBookPdf(report, shopHeader))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("day_book_report_screen"),
            contentPadding = PaddingValues(
                horizontal = KwTokens.SCREEN_PADDING_DP.dp,
                vertical = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ReportScreenHeader(
                    title = tr("Day book", "रोज़नामचा"),
                    subtitle = tr("Sales and purchases for each day", "हर दिन की बिक्री और खरीद"),
                    onBack = onBack,
                    backTag = "day_book_back_btn"
                )
            }

            // Segmented Control: Sales / Purchases (§4.4)
            item {
                Surface(
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    color = KwRaised,
                    border = BorderStroke(1.dp, KwBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DayBookMode.entries.forEach { mode ->
                            val selected = selectedMode == mode
                            Surface(
                                onClick = { selectedMode = mode },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) KwSelected else Color.Transparent,
                                border = if (selected) BorderStroke(1.dp, KwBorderStrong) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("day_book_mode_${mode.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = tr(mode.labelEn, mode.labelHi),
                                        fontSize = 14.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (selected) KwText else KwTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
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
                    tagPrefix = "day_book_period"
                )
            }

            if (selectedPeriod == StandardReportPeriod.CUSTOM) {
                item {
                    ReportCustomDateFieldsRow(
                        fromMillis = activeRange.fromStartMillis,
                        toMillis = activeRange.toEndMillis,
                        onFromChanged = { customFromMillis = it },
                        onToChanged = { customToMillis = it }
                    )
                }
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

            // 2 Summary Boxes matching mode
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (selectedMode == DayBookMode.SALES) {
                        val dayCountText = if (report.salesRows.size == 1) "1 active day" else "${report.salesRows.size} active days"
                        ReportSummaryBox(
                            label = tr("Total sales", "कुल बिक्री"),
                            value = CurrencyUtils.formatInr(report.totalSales),
                            helper = dayCountText,
                            modifier = Modifier.weight(1f)
                        )
                        ReportSummaryBox(
                            label = tr("Collected", "वसूली"),
                            value = CurrencyUtils.formatInr(report.totalCollected),
                            helper = "${tr("Expenses", "खर्च")} ${CurrencyUtils.formatInr(report.totalExpenses)}",
                            valueColor = KwClear,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        val dayCountText = if (report.purchasesRows.size == 1) "1 active day" else "${report.purchasesRows.size} active days"
                        ReportSummaryBox(
                            label = tr("Total purchases", "कुल खरीद"),
                            value = CurrencyUtils.formatInr(report.totalPurchases),
                            helper = dayCountText,
                            modifier = Modifier.weight(1f)
                        )
                        ReportSummaryBox(
                            label = tr("Paid", "भुगतान"),
                            value = CurrencyUtils.formatInr(report.totalPurchasePaid),
                            helper = "${tr("Credit", "उधार")} ${CurrencyUtils.formatInr(report.totalPurchaseCredit)}",
                            valueColor = if (report.totalPurchaseCredit > BigDecimal.ZERO) KwUdhari else KwText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (activeRowCount == 0) {
                item { ReportEmptyStateCard() }
            } else {
                item {
                    Surface(
                        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                        color = KwCard,
                        border = BorderStroke(1.dp, KwBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (selectedMode == DayBookMode.SALES) {
                                report.salesRows.forEachIndexed { idx, row ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            color = KwBorder,
                                            thickness = 1.dp,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 68.dp)
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = row.dateLabel,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = KwText
                                            )
                                            Text(
                                                text = CurrencyUtils.formatInr(row.salesAmount),
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = KwText,
                                                maxLines = 1,
                                                softWrap = false,
                                                style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum")
                                            )
                                        }
                                        Text(
                                            text = "${tr("Collected", "वसूली")} ${CurrencyUtils.formatInr(row.collectedAmount)} · ${tr("Expenses", "खर्च")} ${CurrencyUtils.formatInr(row.expensesAmount)}",
                                            fontSize = 13.sp,
                                            color = KwTextSecondary,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                                        )
                                    }
                                }

                                HorizontalDivider(color = KwBorderStrong, thickness = 1.dp)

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
                                            text = "${tr("Collected", "वसूली")} ${CurrencyUtils.formatInr(report.totalCollected)} · ${tr("Expenses", "खर्च")} ${CurrencyUtils.formatInr(report.totalExpenses)}",
                                            fontSize = 13.sp,
                                            color = KwTextSecondary,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                                        )
                                    }
                                    Text(
                                        text = CurrencyUtils.formatInr(report.totalSales),
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwText,
                                        maxLines = 1,
                                        softWrap = false,
                                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
                                    )
                                }
                            } else {
                                report.purchasesRows.forEachIndexed { idx, row ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            color = KwBorder,
                                            thickness = 1.dp,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 68.dp)
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = row.dateLabel,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = KwText
                                            )
                                            Text(
                                                text = CurrencyUtils.formatInr(row.purchasesAmount),
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = KwText,
                                                maxLines = 1,
                                                softWrap = false,
                                                style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum")
                                            )
                                        }
                                        Text(
                                            text = "${tr("Paid", "भुगतान")} ${CurrencyUtils.formatInr(row.paidAmount)} · ${tr("Credit", "उधार")} ${CurrencyUtils.formatInr(row.creditAmount)}",
                                            fontSize = 13.sp,
                                            color = if (row.creditAmount > BigDecimal.ZERO) KwUdhari else KwTextSecondary,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                                        )
                                    }
                                }

                                HorizontalDivider(color = KwBorderStrong, thickness = 1.dp)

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
                                            text = "${tr("Paid", "भुगतान")} ${CurrencyUtils.formatInr(report.totalPurchasePaid)} · ${tr("Credit", "उधार")} ${CurrencyUtils.formatInr(report.totalPurchaseCredit)}",
                                            fontSize = 13.sp,
                                            color = KwTextSecondary,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                                        )
                                    }
                                    Text(
                                        text = CurrencyUtils.formatInr(report.totalPurchases),
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwText,
                                        maxLines = 1,
                                        softWrap = false,
                                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
                                    )
                                }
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
// 7. CASHBOOK REPORT SCREEN (§4.5)
// ============================================================================

@Composable
fun CashbookReportScreen(
    allSales: List<SaleEntry>,
    allPayments: List<PaymentEntry>,
    allInvoices: List<PurchaseInvoice>,
    allSupplierPayments: List<SupplierPayment>,
    manualEntries: List<CashbookEntry>,
    customers: List<Customer>,
    shopHeader: ReportShopHeaderInfo,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val exportController = rememberReportExportController()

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

    val report = remember(
        allSales,
        allPayments,
        allInvoices,
        allSupplierPayments,
        manualEntries,
        customersById,
        activeRange
    ) {
        ReportsDataEngine.buildCashbookReport(
            allSales = allSales,
            allPayments = allPayments,
            allInvoices = allInvoices,
            allSupplierPayments = allSupplierPayments,
            manualEntries = manualEntries,
            customersById = customersById,
            range = activeRange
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
                        subject = "Cashbook (${report.range.displayText})"
                    ) {
                        Result.success(ReportExportBuilders.buildCashbookCsv(report))
                    }
                },
                onRightClick = {
                    exportController.exportPdf(
                        context = context,
                        subject = "Cashbook (${report.range.displayText})"
                    ) {
                        Result.success(ReportExportBuilders.buildCashbookPdf(report, shopHeader))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("cashbook_report_screen"),
            contentPadding = PaddingValues(
                horizontal = KwTokens.SCREEN_PADDING_DP.dp,
                vertical = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ReportScreenHeader(
                    title = tr("Cashbook", "कैशबुक"),
                    subtitle = tr("Money in and out", "आए और गए पैसे"),
                    onBack = onBack,
                    backTag = "cashbook_report_back_btn"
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
                    tagPrefix = "cashbook_report_period"
                )
            }

            if (selectedPeriod == StandardReportPeriod.CUSTOM) {
                item {
                    ReportCustomDateFieldsRow(
                        fromMillis = activeRange.fromStartMillis,
                        toMillis = activeRange.toEndMillis,
                        onFromChanged = { customFromMillis = it },
                        onToChanged = { customToMillis = it }
                    )
                }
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

            // 2 Summary Boxes: Money in (Clear green) & Money out (normal Text) (§4.5)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReportSummaryBox(
                        label = tr("Money in", "आए पैसे"),
                        value = CurrencyUtils.formatInr(report.totalMoneyIn),
                        helper = ReportsDataEngine.formatEntryCount(report.rows.count { it.moneyIn > BigDecimal.ZERO }),
                        valueColor = KwClear,
                        modifier = Modifier.weight(1f)
                    )
                    ReportSummaryBox(
                        label = tr("Money out", "गए पैसे"),
                        value = CurrencyUtils.formatInr(report.totalMoneyOut),
                        helper = ReportsDataEngine.formatEntryCount(report.rows.count { it.moneyOut > BigDecimal.ZERO }),
                        valueColor = KwText,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (report.rows.isEmpty()) {
                item { ReportEmptyStateCard() }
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
                                val isIn = row.moneyIn > BigDecimal.ZERO
                                val signedAmount = if (isIn) {
                                    "+${CurrencyUtils.formatInr(row.moneyIn)}"
                                } else {
                                    "−${CurrencyUtils.formatInr(row.moneyOut)}"
                                }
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
                                            text = row.description,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = KwText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${row.dateLabel} · ${row.modeLabel}",
                                            fontSize = 13.sp,
                                            color = KwTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                                        )
                                    }
                                    Text(
                                        text = signedAmount,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isIn) KwClear else KwText,
                                        maxLines = 1,
                                        softWrap = false,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum")
                                    )
                                }
                            }

                            HorizontalDivider(color = KwBorderStrong, thickness = 1.dp)

                            // Net Row (§4.5)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = tr("Net", "शुद्ध शेष"),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwText
                                    )
                                    Text(
                                        text = ReportsDataEngine.formatEntryCount(report.rows.size),
                                        fontSize = 13.sp,
                                        color = KwTextSecondary
                                    )
                                }
                                val netText = if (report.netAmount >= BigDecimal.ZERO) {
                                    "+${CurrencyUtils.formatInr(report.netAmount)}"
                                } else {
                                    "−${CurrencyUtils.formatInr(report.netAmount.abs())}"
                                }
                                Text(
                                    text = netText,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (report.netAmount >= BigDecimal.ZERO) KwClear else KwUdhari,
                                    maxLines = 1,
                                    softWrap = false,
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
// 8. LOW STOCK REPORT SCREEN (§4.7)
// ============================================================================

@Composable
fun LowStockReportScreen(
    products: List<Product>,
    metaByProductId: Map<String, InventoryItemMeta>,
    shopHeader: ReportShopHeaderInfo,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val exportController = rememberReportExportController()

    var selectedFilter by remember { mutableStateOf(LowStockFilter.ALL) }

    val report = remember(products, metaByProductId, selectedFilter) {
        ReportsDataEngine.buildLowStockReport(
            products = products,
            metaByProductId = metaByProductId,
            filter = selectedFilter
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
                        subject = "Low stock report"
                    ) {
                        Result.success(ReportExportBuilders.buildLowStockCsv(report))
                    }
                },
                onRightClick = {
                    exportController.exportPdf(
                        context = context,
                        subject = "Low stock report"
                    ) {
                        Result.success(ReportExportBuilders.buildLowStockPdf(report, shopHeader))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("low_stock_report_screen"),
            contentPadding = PaddingValues(
                horizontal = KwTokens.SCREEN_PADDING_DP.dp,
                vertical = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ReportScreenHeader(
                    title = tr("Low stock", "कम स्टॉक"),
                    subtitle = tr("Items below minimum, and out of stock", "न्यूनतम से कम और ख़त्म माल"),
                    onBack = onBack,
                    backTag = "low_stock_back_btn"
                )
            }

            // Filter Chips: All / Low / Out (§4.7)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LowStockFilter.entries.forEach { filter ->
                        val selected = selectedFilter == filter
                        Surface(
                            onClick = { selectedFilter = filter },
                            shape = RoundedCornerShape(50),
                            color = if (selected) KwPrimary else KwRaised,
                            border = if (selected) null else BorderStroke(1.dp, KwBorder),
                            modifier = Modifier
                                .height(KwTokens.CHIP_VISUAL_HEIGHT_DP.dp)
                                .testTag("low_stock_filter_${filter.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 18.dp)
                            ) {
                                Text(
                                    text = tr(filter.labelEn, filter.labelHi),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) KwOnPrimary else KwText,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // 2 Summary Boxes: Low (terracotta) & Out (ruby) (§4.7)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReportSummaryBox(
                        label = tr("Low", "कम"),
                        value = report.lowCount.toString(),
                        helper = tr("Below minimum", "न्यूनतम से कम"),
                        valueColor = if (report.lowCount > 0) KwUdhari else KwText,
                        modifier = Modifier.weight(1f)
                    )
                    ReportSummaryBox(
                        label = tr("Out", "ख़त्म"),
                        value = report.outCount.toString(),
                        helper = tr("Out of stock", "स्टॉक ख़त्म"),
                        valueColor = if (report.outCount > 0) KwOverdue else KwText,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (report.rows.isEmpty()) {
                item {
                    ReportEmptyStateCard(
                        message = tr("All items are well stocked.", "सभी वस्तुएँ पर्याप्त स्टॉक में हैं।")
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
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = KwTokens.LIST_ROW_MIN_HEIGHT_DP.dp)
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = row.itemName,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = KwText,
                                            maxLines = 2,
                                            lineHeight = 20.sp,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = row.packAndMinLine,
                                            fontSize = 13.sp,
                                            color = KwTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                                        )
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = row.stockDisplay,
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (row.isOut) KwOverdue else KwUdhari,
                                            maxLines = 1,
                                            softWrap = false,
                                            textAlign = TextAlign.End,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum")
                                        )
                                        // Icon + word pill so color is never the only signal (§8)
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (row.isOut) KwOverduePillBg else KwUdhariPillBg,
                                            border = BorderStroke(
                                                1.dp,
                                                if (row.isOut) KwOverduePillBorder else KwUdhariPillBorder
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (row.isOut) {
                                                        Icons.Outlined.ErrorOutline
                                                    } else {
                                                        Icons.Outlined.WarningAmber
                                                    },
                                                    contentDescription = null,
                                                    tint = if (row.isOut) KwOverdue else KwUdhari,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = if (row.isOut) tr("Out", "ख़त्म") else tr("Low", "कम"),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (row.isOut) KwOverdue else KwUdhari
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}
