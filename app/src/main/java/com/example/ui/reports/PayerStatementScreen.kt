package com.example.ui.reports

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Customer
import com.example.model.PaymentEntry
import com.example.model.SaleEntry
import com.example.reports.PayerStatementReport
import com.example.reports.PayerStatementRow
import com.example.reports.ReportExportBuilders
import com.example.reports.ReportShopHeaderInfo
import com.example.reports.ReportsDataEngine
import com.example.reports.StandardReportPeriod
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwTokens
import com.example.ui.theme.KwUdhari
import com.example.ui.theme.TabularNumsFeature
import com.example.ui.theme.forBilingualText
import com.example.util.CurrencyUtils
import com.example.util.tr
import java.math.BigDecimal

/**
 * Combined Payer Statement Screen (§5.1):
 * - Header: payer name, "Payer statement · <date range>"
 * - Boxes: Closing due, and This month with "of ₹x limit" (only when a limit is set)
 * - One date-ordered list, oldest first:
 *   - Bill row: Date · Customer name (S/o Father if present) · #BillNo · Amount
 *   - Payer's own purchases show payer's own name + bill number
 *   - Payment received row in Clear green with minus sign (−₹x)
 * - Totals card: Opening due, Bills, Paid, Closing due
 * - Sticky bottom buttons: Share (secondary) and PDF (green primary)
 */
@Composable
fun PayerStatementScreen(
    payer: Customer,
    allCustomers: List<Customer>,
    allSales: List<SaleEntry>,
    allPayments: List<PaymentEntry>,
    shopHeader: ReportShopHeaderInfo,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val exportController = rememberReportExportController()
    val customersById = remember(allCustomers) { allCustomers.associateBy { it.id } }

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

    val report = remember(payer, customersById, allSales, allPayments, activeRange) {
        ReportsDataEngine.buildPayerStatement(
            payer = payer,
            allCustomersById = customersById,
            allSales = allSales,
            allPayments = allPayments,
            range = activeRange
        )
    }

    val canExport = report.isEquationValid &&
        (report.rows.isNotEmpty() || report.openingDue.compareTo(BigDecimal.ZERO) != 0)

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
                    exportController.exportPdf(
                        context = context,
                        subject = "${report.payer.name} · Payer statement (${report.range.displayText})",
                        shareImmediately = true
                    ) {
                        ReportExportBuilders.buildPayerStatementPdf(report, shopHeader)
                    }
                },
                onRightClick = {
                    exportController.exportPdf(
                        context = context,
                        subject = "${report.payer.name} · Payer statement (${report.range.displayText})",
                        shareImmediately = false
                    ) {
                        ReportExportBuilders.buildPayerStatementPdf(report, shopHeader)
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("payer_statement_screen"),
            contentPadding = PaddingValues(
                horizontal = KwTokens.SCREEN_PADDING_DP.dp,
                vertical = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ReportScreenHeader(
                    title = payer.name,
                    subtitle = "Payer statement · ${activeRange.displayText}",
                    onBack = onBack,
                    backTag = "payer_statement_back_btn"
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
                    tagPrefix = "payer_stmt_period"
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
                PayerStatementSummaryBoxes(report = report)
            }

            if (report.rows.isEmpty()) {
                item {
                    ReportEmptyStateCard(
                        message = tr("No entries in this period.", "इस अवधि में कोई प्रविष्टि नहीं है।")
                    )
                }
            } else {
                item {
                    PayerStatementEntriesCard(rows = report.rows)
                }
            }

            item {
                PayerStatementTotalsCard(report = report)
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
fun PayerStatementSummaryBoxes(
    report: PayerStatementReport,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ReportSummaryBox(
            label = tr("Closing due", "अंतिम बकाया"),
            value = ReportExportBuilders.formatSignedRupees(report.closingDue),
            helper = ReportsDataEngine.formatEntryCount(report.rows.size),
            valueColor = when {
                report.closingDue > BigDecimal.ZERO -> KwUdhari
                report.closingDue < BigDecimal.ZERO -> KwClear
                else -> KwText
            },
            modifier = Modifier.weight(1f)
        )
        if (report.totalLimit != null) {
            ReportSummaryBox(
                label = tr("This month", "इस महीने"),
                value = CurrencyUtils.formatInr(report.thisMonthUsed),
                helper = "of ${CurrencyUtils.formatInr(report.totalLimit)} limit",
                valueColor = if (report.thisMonthUsed > report.totalLimit) KwUdhari else KwText,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun PayerStatementEntriesCard(
    rows: List<PayerStatementRow>,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder),
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            rows.forEachIndexed { idx, row ->
                PayerStatementRowItem(row = row)
                if (idx < rows.lastIndex) {
                    HorizontalDivider(
                        color = KwBorder,
                        thickness = 1.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PayerStatementRowItem(row: PayerStatementRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (row.isPayment) {
                Text(
                    text = "${row.shortDateLabel} · Payment received",
                    style = TextStyle(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = TabularNumsFeature
                    ),
                    color = KwClear,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                val fatherDisplay = com.example.ui.components.formatRelationName(row.customerFatherName)
                    .takeIf { it.isNotBlank() }
                val metaParts = buildList {
                    add(row.shortDateLabel)
                    if (fatherDisplay != null) add(fatherDisplay)
                    if (row.billNumber.isNotBlank()) add("#${row.billNumber}")
                }.joinToString(" · ")

                Text(
                    text = row.customerName,
                    style = TextStyle(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    ).forBilingualText(row.customerName),
                    color = KwText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = metaParts,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontFeatureSettings = TabularNumsFeature
                    ).forBilingualText(metaParts),
                    color = KwTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Text(
            text = if (row.isPayment) {
                "−${CurrencyUtils.formatInr(row.amount)}"
            } else {
                CurrencyUtils.formatInr(row.amount)
            },
            style = TextStyle(
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = TabularNumsFeature
            ),
            color = if (row.isPayment) KwClear else KwText,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun PayerStatementTotalsCard(
    report: PayerStatementReport,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PayerTotalLineRow(
                label = tr("Opening due", "शुरुआती बकाया"),
                value = ReportExportBuilders.formatSignedRupees(report.openingDue),
                valueColor = KwText
            )
            PayerTotalLineRow(
                label = tr("Bills", "बिल"),
                value = CurrencyUtils.formatInr(report.totalBills),
                valueColor = KwText
            )
            PayerTotalLineRow(
                label = tr("Paid", "भुगतान"),
                value = if (report.totalPaid > BigDecimal.ZERO) {
                    "−${CurrencyUtils.formatInr(report.totalPaid)}"
                } else {
                    CurrencyUtils.formatInr(BigDecimal.ZERO)
                },
                valueColor = if (report.totalPaid > BigDecimal.ZERO) KwClear else KwText
            )
            HorizontalDivider(color = KwBorder, thickness = 1.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("Balance due", "कुल बकाया"),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwText
                )
                Text(
                    text = ReportExportBuilders.formatSignedRupees(report.closingDue),
                    style = TextStyle(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = TabularNumsFeature
                    ),
                    color = when {
                        report.closingDue > BigDecimal.ZERO -> KwUdhari
                        report.closingDue < BigDecimal.ZERO -> KwClear
                        else -> KwText
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun PayerTotalLineRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = KwTextSecondary
        )
        Text(
            text = value,
            style = TextStyle(
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = TabularNumsFeature
            ),
            color = valueColor,
            maxLines = 1,
            softWrap = false
        )
    }
}
