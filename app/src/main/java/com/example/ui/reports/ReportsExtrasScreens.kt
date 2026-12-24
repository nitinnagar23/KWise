package com.example.ui.reports

import com.example.ui.theme.kw
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Product
import com.example.model.PurchaseEntry
import com.example.model.PurchaseInvoice
import com.example.model.SaleEntry
import com.example.reports.ReportCsvSpec
import com.example.reports.ReportExportBuilders
import com.example.reports.ReportPdfSpec
import com.example.reports.ReportShopHeaderInfo
import com.example.reports.ReportsDataEngine
import com.example.reports.PdfColumnAlign
import com.example.reports.PdfColumnSpec
import com.example.reports.PdfSummaryBox
import com.example.ui.cashbook.CashbookEntry
import com.example.ui.cashbook.CashbookManualPrefs
import com.example.ui.cashbook.ExpenseCategoryStore
import com.example.ui.inventory.InventoryFilter
import com.example.ui.inventory.InventoryItemMeta
import com.example.ui.inventory.InventoryMetaPrefs
import com.example.ui.inventory.InventoryStockStatus
import com.example.ui.inventory.computeStockStatus
import com.example.ui.inventory.formatProductCardTitle
import com.example.ui.inventory.formatProductQuantityLabel
import com.example.ui.theme.FlatDarkBg
import com.example.ui.theme.FlatDarkBorder
import com.example.ui.theme.FlatDarkCard
import com.example.ui.theme.FlatTextMuted
import com.example.ui.theme.FlatTextPrimary
import com.example.ui.theme.FlatTextSecondary
import com.example.util.CurrencyUtils
import com.example.util.tr
import androidx.compose.material3.MaterialTheme
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val RepExtraGreen: Color get() = kw(0xFF0E6F43)
private val RepExtraMintBg: Color get() = kw(0xFFDDF3E8)
private val RepExtraMintBorder: Color get() = kw(0xFFA7DFC2)
private val RepExtraRed: Color get() = kw(0xFFB91C1C)
private val RepExtraAmber: Color get() = kw(0xFFB45309)
private val RepExtraBlueInfoBg: Color get() = kw(0xFFE0F2FE)
private val RepExtraBlueInfoText: Color get() = kw(0xFF075985)
private val RepExtraChipIdle: Color get() = kw(0xFFF1F1F7)
enum class ExtraReportPeriod(val labelEn: String, val labelHi: String) {
    THIS_MONTH("This Month", "इस महीने"),
    LAST_MONTH("Last Month", "पिछले महीने"),
    THIS_QUARTER("This Quarter", "इस तिमाही"),
    THIS_YEAR("This Year", "इस वर्ष"),
    CUSTOM("Custom", "कस्टम")
}

private fun resolveExtraReportRange(
    period: ExtraReportPeriod,
    fallbackStart: Long,
    fallbackEnd: Long,
    fallbackLabel: String
): Triple<Long, Long, String> {
    if (period == ExtraReportPeriod.CUSTOM) {
        return Triple(fallbackStart, fallbackEnd, fallbackLabel)
    }
    val fmt = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH)
    val startCal = java.util.Calendar.getInstance()
    val endCal = java.util.Calendar.getInstance()
    when (period) {
        ExtraReportPeriod.THIS_MONTH -> {
            startCal.set(java.util.Calendar.DAY_OF_MONTH, 1)
        }
        ExtraReportPeriod.LAST_MONTH -> {
            startCal.add(java.util.Calendar.MONTH, -1)
            startCal.set(java.util.Calendar.DAY_OF_MONTH, 1)
            endCal.timeInMillis = startCal.timeInMillis
            endCal.set(java.util.Calendar.DAY_OF_MONTH, endCal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
        }
        ExtraReportPeriod.THIS_QUARTER -> {
            val qStartMonth = (startCal.get(java.util.Calendar.MONTH) / 3) * 3
            startCal.set(java.util.Calendar.MONTH, qStartMonth)
            startCal.set(java.util.Calendar.DAY_OF_MONTH, 1)
        }
        ExtraReportPeriod.THIS_YEAR -> {
            startCal.set(java.util.Calendar.MONTH, java.util.Calendar.JANUARY)
            startCal.set(java.util.Calendar.DAY_OF_MONTH, 1)
        }
        ExtraReportPeriod.CUSTOM -> Unit
    }
    startCal.set(java.util.Calendar.HOUR_OF_DAY, 0)
    startCal.set(java.util.Calendar.MINUTE, 0)
    startCal.set(java.util.Calendar.SECOND, 0)
    startCal.set(java.util.Calendar.MILLISECOND, 0)

    endCal.set(java.util.Calendar.HOUR_OF_DAY, 23)
    endCal.set(java.util.Calendar.MINUTE, 59)
    endCal.set(java.util.Calendar.SECOND, 59)
    endCal.set(java.util.Calendar.MILLISECOND, 999)

    val label = "${fmt.format(Date(startCal.timeInMillis))} – ${fmt.format(Date(endCal.timeInMillis))}"
    return Triple(startCal.timeInMillis, endCal.timeInMillis, label)
}

// ============================================================================
// PAGE 13: GST report screen
// ============================================================================
@Composable
fun GstReportScreen(
    gstinNumber: String,
    periodDateRangeText: String,
    filteredSales: List<SaleEntry>,
    filteredPurchases: List<PurchaseInvoice>,
    productsMap: Map<String, Product>,
    onBack: () -> Unit,
    onSelectCustomDate: () -> Unit,
    shopHeader: ReportShopHeaderInfo = ReportShopHeaderInfo("KhataWise Store", "", ""),
    onOpenGstSettings: (() -> Unit)? = null,
    allSales: List<SaleEntry>? = null,
    allPurchases: List<PurchaseInvoice>? = null
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val extraPrefs = remember(context) { com.example.ui.settings.SettingsExtraPrefsStore(context) }
    val defaultHsn = extraPrefs.defaultHsn.trim()
    val exportController = rememberReportExportController()

    var selectedPeriod by remember { mutableStateOf(ExtraReportPeriod.THIS_MONTH) }

    val (rangeStart, rangeEnd, activePeriodText) = remember(selectedPeriod, periodDateRangeText) {
        resolveExtraReportRange(selectedPeriod, 0L, Long.MAX_VALUE, periodDateRangeText)
    }

    val effectiveSales = remember(selectedPeriod, filteredSales, allSales, rangeStart, rangeEnd) {
        val base = if (selectedPeriod == ExtraReportPeriod.CUSTOM || allSales == null) {
            filteredSales
        } else {
            allSales.filter { !it.isDeleted && it.billStatus != "CANCELLED" && it.date in rangeStart..rangeEnd }
        }
        base.filter { !it.isDeleted && it.billStatus != "CANCELLED" }
    }

    val effectivePurchases = remember(selectedPeriod, filteredPurchases, allPurchases, rangeStart, rangeEnd) {
        if (selectedPeriod == ExtraReportPeriod.CUSTOM || allPurchases == null) {
            filteredPurchases.filter { !it.isDeleted }
        } else {
            allPurchases.filter { !it.isDeleted && it.date in rangeStart..rangeEnd }
        }
    }

    val groupedBills = remember(effectiveSales) {
        com.example.model.groupSalesIntoBills(
            effectiveSales,
            descending = true
        )
    }

    // Partition sales into Taxable vs Exempt / Nil rated
    val (taxable2309, nilRatedAmount) = remember(effectiveSales, productsMap) {
        var taxable = BigDecimal.ZERO
        var nilRated = BigDecimal.ZERO
        effectiveSales.forEach { sale ->
            val rev = sale.totalSalePrice.max(BigDecimal.ZERO)
            val prod = productsMap[sale.productId]
            if (ReportExportBuilders.isNilRatedFeedProduct(prod)) {
                nilRated = nilRated.add(rev)
            } else {
                taxable = taxable.add(rev)
            }
        }
        taxable.setScale(0, RoundingMode.HALF_UP) to nilRated.setScale(0, RoundingMode.HALF_UP)
    }

    val totalTaxableSales = remember(taxable2309, nilRatedAmount) {
        taxable2309.add(nilRatedAmount)
    }

    // 5% GST on taxable items (2.5% CGST + 2.5% SGST)
    val cgstCollected = remember(taxable2309) {
        taxable2309.multiply(BigDecimal("0.025")).setScale(0, RoundingMode.HALF_UP)
    }
    val sgstCollected = remember(taxable2309) {
        taxable2309.multiply(BigDecimal("0.025")).setScale(0, RoundingMode.HALF_UP)
    }
    val totalGstCollected = remember(cgstCollected, sgstCollected) {
        cgstCollected.add(sgstCollected)
    }

    // Purchase GST breakup is not separately entered on purchase invoices; do not fabricate a 3.8% credit
    val inputTaxOnPurchases = BigDecimal.ZERO

    val netGstPayable = remember(totalGstCollected, inputTaxOnPurchases) {
        totalGstCollected.subtract(inputTaxOnPurchases).max(BigDecimal.ZERO)
    }

    val isGstinConfigured = gstinNumber.trim().isNotBlank()
    val effectiveGstin = gstinNumber.trim().ifBlank { "Not configured" }

    Scaffold(
        containerColor = FlatDarkBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            ReportFixedBottomExportBar(
                leftLabel = "Excel / CSV",
                rightLabel = "PDF",
                enabled = effectiveSales.isNotEmpty() || effectivePurchases.isNotEmpty(),
                controller = exportController,
                onLeftClick = {
                    exportController.exportCsv(
                        context = context,
                        subject = "GST report ($activePeriodText)"
                    ) {
                        Result.success(
                            ReportExportBuilders.buildGstReportCsv(
                                gstin = gstinNumber,
                                periodDateRangeText = activePeriodText,
                                filteredSales = effectiveSales,
                                filteredPurchases = effectivePurchases,
                                productsMap = productsMap,
                                defaultHsn = defaultHsn
                            )
                        )
                    }
                },
                onRightClick = {
                    exportController.exportPdf(
                        context = context,
                        subject = "GST report ($activePeriodText)"
                    ) {
                        Result.success(
                            ReportExportBuilders.buildGstReportPdf(
                                shop = shopHeader,
                                gstin = gstinNumber,
                                periodDateRangeText = activePeriodText,
                                filteredSales = effectiveSales,
                                filteredPurchases = effectivePurchases,
                                productsMap = productsMap,
                                defaultHsn = defaultHsn
                            )
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        onClick = onBack,
                        shape = RoundedCornerShape(12.dp),
                        color = FlatDarkCard,
                        border = BorderStroke(1.dp, FlatDarkBorder),
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("gst_report_back_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = tr("Back", "वापस"),
                                tint = FlatTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("GST report", "GST रिपोर्ट"),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "GSTR-1 & 3B · GSTIN $effectiveGstin",
                                fontSize = 12.5.sp,
                                color = FlatTextSecondary
                            )
                            if (!isGstinConfigured && onOpenGstSettings != null) {
                                Text(
                                    text = tr("Set up →", "सेटअप करें →"),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RepExtraGreen,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onOpenGstSettings() }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                        .testTag("gst_setup_settings_link")
                                )
                            }
                        }
                    }
                }
            }

            // 2. Period Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExtraReportPeriod.entries.forEach { period ->
                        val isSelected = selectedPeriod == period
                        Surface(
                            onClick = {
                                selectedPeriod = period
                                if (period == ExtraReportPeriod.CUSTOM) {
                                    onSelectCustomDate()
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = if (isSelected) RepExtraGreen else RepExtraChipIdle,
                            modifier = Modifier.testTag("gst_period_${period.name.lowercase()}")
                        ) {
                            Text(
                                text = tr(period.labelEn, period.labelHi),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else FlatTextPrimary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // 3. Date range subtitle
            item {
                Text(
                    text = activePeriodText,
                    fontSize = 13.sp,
                    color = FlatTextSecondary
                )
            }

            // 4. Row 1: TAXABLE SALES & GST COLLECTED
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = FlatDarkCard,
                        border = BorderStroke(1.dp, FlatDarkBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = tr("TAXABLE SALES", "कर योग्य बिक्री"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = CurrencyUtils.formatInr(totalTaxableSales),
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary
                            )
                            Text(
                                text = ReportsDataEngine.formatBillCount(groupedBills.size),
                                fontSize = 12.5.sp,
                                color = FlatTextSecondary
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = FlatDarkCard,
                        border = BorderStroke(1.dp, FlatDarkBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = tr("GST COLLECTED", "एकत्रित GST"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = CurrencyUtils.formatInr(totalGstCollected),
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold,
                                color = RepExtraGreen
                            )
                            Text(
                                text = "CGST ${CurrencyUtils.formatInr(cgstCollected)} · SGST ${CurrencyUtils.formatInr(sgstCollected)}",
                                fontSize = 11.5.sp,
                                color = FlatTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 5. Row 2: INPUT TAX ON PURCHASES & NET GST PAYABLE
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = FlatDarkCard,
                        border = BorderStroke(1.dp, FlatDarkBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = tr("INPUT TAX ON PURCHASES", "खरीद पर इनपुट टैक्स"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                letterSpacing = 0.4.sp
                            )
                            Text(
                                text = CurrencyUtils.formatInr(inputTaxOnPurchases),
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary
                            )
                            Text(
                                text = tr("Not recorded (${effectivePurchases.size} bills)", "दर्ज नहीं (${effectivePurchases.size} बिल)"),
                                fontSize = 12.sp,
                                color = FlatTextSecondary
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = RepExtraMintBg,
                        border = BorderStroke(1.dp, RepExtraMintBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = tr("NET GST PAYABLE", "देय शुद्ध GST"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = RepExtraGreen,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = CurrencyUtils.formatInr(netGstPayable),
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold,
                                color = RepExtraGreen
                            )
                            Text(
                                text = tr("Output minus input", "आउटपुट घटाव इनपुट"),
                                fontSize = 12.5.sp,
                                color = RepExtraGreen
                            )
                        }
                    }
                }
            }

            // 6. HSN-WISE SUMMARY Table Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = FlatDarkCard,
                    border = BorderStroke(1.dp, FlatDarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = tr("HSN-WISE SUMMARY", "HSN-वार सारांश"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextSecondary,
                            letterSpacing = 0.5.sp
                        )

                        // Table Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "HSN · RATE",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                modifier = Modifier.weight(1.45f)
                            )
                            Text(
                                text = "TAXABLE",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.95f)
                            )
                            Text(
                                text = "CGST",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.75f)
                            )
                            Text(
                                text = "SGST",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.75f)
                            )
                        }

                        HorizontalDivider(color = FlatDarkBorder)

                        // Row 1: Taxable items
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.45f)) {
                                Text(
                                    text = "${defaultHsn.ifBlank { tr("Taxable", "कर-योग्य") }} · 5%",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = FlatTextPrimary
                                )
                                Text(
                                    text = tr("Taxable goods", "कर-योग्य सामान"),
                                    fontSize = 11.5.sp,
                                    color = FlatTextSecondary
                                )
                            }
                            Text(
                                text = CurrencyUtils.formatInr(taxable2309),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.95f)
                            )
                            Text(
                                text = CurrencyUtils.formatInr(cgstCollected),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.75f)
                            )
                            Text(
                                text = CurrencyUtils.formatInr(sgstCollected),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.75f)
                            )
                        }

                        HorizontalDivider(color = FlatDarkBorder.copy(alpha = 0.6f))

                        // Row 2: Nil rated
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.45f)) {
                                Text(
                                    text = tr("Exempt / Nil rated", "कर-मुक्त / Nil rated"),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = FlatTextPrimary
                                )
                                Text(
                                    text = tr("Loose or exempt items", "खुले या कर-मुक्त आइटम"),
                                    fontSize = 11.5.sp,
                                    color = FlatTextSecondary
                                )
                            }
                            Text(
                                text = CurrencyUtils.formatInr(nilRatedAmount),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.95f)
                            )
                            Text(
                                text = "₹0",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.75f)
                            )
                            Text(
                                text = "₹0",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.75f)
                            )
                        }

                        HorizontalDivider(color = FlatDarkBorder)

                        // Total Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("Total", "कुल"),
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary,
                                modifier = Modifier.weight(1.45f)
                            )
                            Text(
                                text = CurrencyUtils.formatInr(totalTaxableSales),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.95f)
                            )
                            Text(
                                text = CurrencyUtils.formatInr(cgstCollected),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.75f)
                            )
                            Text(
                                text = CurrencyUtils.formatInr(sgstCollected),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.75f)
                            )
                        }
                    }
                }
            }

            // 7. Info Banner
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = RepExtraBlueInfoBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = tr(
                            "Tax rates vary by item category. Verify HSN and GST rates with your CA before filing.",
                            "आइटम के अनुसार कर दरें अलग हो सकती हैं। रिटर्न भरने से पहले अपने CA से HSN और GST दरों की जांच करें।"
                        ),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RepExtraBlueInfoText,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

// ============================================================================
// PAGE 14: Stock report screen
// ============================================================================
@Composable
fun StockReportScreen(
    products: List<Product>,
    purchases: List<PurchaseEntry>,
    invoices: List<PurchaseInvoice>,
    onBack: () -> Unit,
    shopHeader: ReportShopHeaderInfo = ReportShopHeaderInfo("KhataWise Store", "", "")
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val exportController = rememberReportExportController()

    var selectedFilter by remember { mutableStateOf(InventoryFilter.ALL) }

    val metaMap = remember(products, purchases, invoices) {
        products.associate { prod ->
            prod.id to InventoryMetaPrefs.loadMeta(context, prod, purchases, invoices)
        }
    }

    val statusByProductId = remember(products, metaMap) {
        products.associate { prod ->
            val meta = metaMap[prod.id] ?: InventoryItemMeta()
            prod.id to computeStockStatus(prod, meta)
        }
    }

    val filteredProducts = remember(products, statusByProductId, selectedFilter) {
        products.filter { prod ->
            val status = statusByProductId[prod.id] ?: InventoryStockStatus.IN_STOCK
            when (selectedFilter) {
                InventoryFilter.ALL -> true
                InventoryFilter.LOW -> status == InventoryStockStatus.LOW
                InventoryFilter.OUT -> status == InventoryStockStatus.OUT_OF_STOCK
                InventoryFilter.BAGGED -> !prod.isLooseOnly && prod.kgPerBag > BigDecimal.ONE
                InventoryFilter.LOOSE -> prod.isLooseOnly || prod.kgPerBag <= BigDecimal.ONE
            }
        }
    }

    val totalCostValue = remember(products) {
        products.fold(BigDecimal.ZERO) { acc, prod ->
            val stockKg = prod.currentStockKg.max(BigDecimal.ZERO)
            val costPerKg = if (prod.averagePurchaseCostPerKg > BigDecimal.ZERO) {
                prod.averagePurchaseCostPerKg
            } else {
                prod.sellingPricePerKg
            }
            acc.add(stockKg.multiply(costPerKg))
        }.setScale(0, RoundingMode.HALF_UP)
    }

    val totalSellingValue = remember(products) {
        products.fold(BigDecimal.ZERO) { acc, prod ->
            val stockKg = prod.currentStockKg.max(BigDecimal.ZERO)
            val sellPerKg = if (prod.sellingPricePerKg > BigDecimal.ZERO) {
                prod.sellingPricePerKg
            } else {
                prod.looseSellingPricePerKg
            }
            acc.add(stockKg.multiply(sellPerKg))
        }.setScale(0, RoundingMode.HALF_UP)
    }

    val potentialProfit = remember(totalSellingValue, totalCostValue) {
        totalSellingValue.subtract(totalCostValue).max(BigDecimal.ZERO)
    }

    val marginPct = remember(potentialProfit, totalCostValue) {
        if (totalCostValue > BigDecimal.ZERO) {
            potentialProfit.multiply(BigDecimal(100)).divide(totalCostValue, 1, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }
    }

    val stockLossThisMonth = remember(products) {
        val monthStart = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.DAY_OF_MONTH, 1)
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
        }.timeInMillis
        val allAdj = InventoryMetaPrefs.loadAllAdjustmentsPublic(context)
            .filter { it.timestamp >= monthStart && it.deltaKg < BigDecimal.ZERO }
        allAdj.fold(BigDecimal.ZERO) { acc, adj ->
            if (adj.stockLossCost > BigDecimal.ZERO) {
                acc.add(adj.stockLossCost)
            } else {
                val p = products.find { it.id == adj.productId }
                val costKg = p?.averagePurchaseCostPerKg ?: BigDecimal.ZERO
                acc.add(adj.deltaKg.abs().multiply(costKg).setScale(0, RoundingMode.HALF_UP))
            }
        }
    }

    Scaffold(
        containerColor = FlatDarkBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            ReportFixedBottomExportBar(
                leftLabel = "Excel / CSV",
                rightLabel = "PDF",
                enabled = filteredProducts.isNotEmpty(),
                controller = exportController,
                onLeftClick = {
                    exportController.exportCsv(
                        context = context,
                        subject = "Stock report"
                    ) {
                        Result.success(
                            ReportExportBuilders.buildStockReportCsv(
                                products = filteredProducts,
                                metaMap = metaMap
                            )
                        )
                    }
                },
                onRightClick = {
                    exportController.exportPdf(
                        context = context,
                        subject = "Stock report"
                    ) {
                        Result.success(
                            ReportExportBuilders.buildStockReportPdf(
                                shop = shopHeader,
                                products = filteredProducts,
                                metaMap = metaMap
                            )
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        onClick = onBack,
                        shape = RoundedCornerShape(12.dp),
                        color = FlatDarkCard,
                        border = BorderStroke(1.dp, FlatDarkBorder),
                        modifier = Modifier
                            .size(42.dp)
                            .testTag("stock_report_back_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = tr("Back", "वापस"),
                                tint = FlatTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column {
                        Text(
                            text = tr("Stock report", "स्टॉक रिपोर्ट"),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextPrimary
                        )
                        Text(
                            text = "${products.size} items · Valuation & movement",
                            fontSize = 13.sp,
                            color = FlatTextSecondary
                        )
                    }
                }
            }

            // 2. KPI Cards: COST VALUE | SELLING VALUE
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = FlatDarkCard,
                        border = BorderStroke(1.dp, FlatDarkBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = tr("COST VALUE", "लागत मूल्य"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = CurrencyUtils.formatInr(totalCostValue),
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary
                            )
                            Text(
                                text = tr("At purchase price", "खरीद मूल्य पर"),
                                fontSize = 12.5.sp,
                                color = FlatTextSecondary
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = FlatDarkCard,
                        border = BorderStroke(1.dp, FlatDarkBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = tr("SELLING VALUE", "बिक्री मूल्य"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = CurrencyUtils.formatInr(totalSellingValue),
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold,
                                color = RepExtraGreen
                            )
                            Text(
                                text = tr("At today's rates", "आज के भाव पर"),
                                fontSize = 12.5.sp,
                                color = FlatTextSecondary
                            )
                        }
                    }
                }
            }

            // 3. Profit if all stock is sold Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = RepExtraMintBg,
                    border = BorderStroke(1.dp, RepExtraMintBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = tr("Profit if all stock is sold", "सारा स्टॉक बिकने पर मुनाफा"),
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = RepExtraGreen
                            )
                            Text(
                                text = "Selling minus cost · $marginPct% margin",
                                fontSize = 12.5.sp,
                                color = RepExtraGreen.copy(alpha = 0.85f)
                            )
                        }

                        Text(
                            text = CurrencyUtils.formatInr(potentialProfit),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = RepExtraGreen
                        )
                    }
                }
            }

            // 4. Filter Chips: All | Low | Out | Bagged | Loose
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InventoryFilter.entries.forEach { filter ->
                        val isSelected = selectedFilter == filter
                        Surface(
                            onClick = { selectedFilter = filter },
                            shape = RoundedCornerShape(50),
                            color = if (isSelected) RepExtraGreen else RepExtraChipIdle,
                            modifier = Modifier.testTag("stock_report_filter_${filter.name.lowercase()}")
                        ) {
                            Text(
                                text = tr(filter.labelEn, filter.labelHi),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else FlatTextPrimary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // 5. ITEM | STOCK | COST | SELL Table Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = FlatDarkCard,
                    border = BorderStroke(1.dp, FlatDarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ITEM",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                modifier = Modifier.weight(1.35f)
                            )
                            Text(
                                text = "STOCK",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.75f)
                            )
                            Text(
                                text = "COST",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.95f)
                            )
                            Text(
                                text = "SELL",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.95f)
                            )
                        }

                        HorizontalDivider(color = FlatDarkBorder)

                        if (filteredProducts.isEmpty()) {
                            Text(
                                text = tr("No items match this filter.", "इस फ़िल्टर में कोई आइटम नहीं है।"),
                                fontSize = 13.5.sp,
                                color = FlatTextMuted,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            var totalFilteredBags = 0
                            var totalFilteredLooseKg = BigDecimal.ZERO
                            var sumFilteredCost = BigDecimal.ZERO
                            var sumFilteredSell = BigDecimal.ZERO

                            filteredProducts.forEachIndexed { idx, prod ->
                                if (idx > 0) {
                                    HorizontalDivider(color = FlatDarkBorder.copy(alpha = 0.6f))
                                }

                                val status = statusByProductId[prod.id] ?: InventoryStockStatus.IN_STOCK
                                val stockColor = when (status) {
                                    InventoryStockStatus.OUT_OF_STOCK -> RepExtraRed
                                    InventoryStockStatus.LOW -> RepExtraAmber
                                    InventoryStockStatus.IN_STOCK -> FlatTextPrimary
                                }

                                val isBagged = !prod.isLooseOnly && prod.kgPerBag > BigDecimal.ONE
                                val stockKg = prod.currentStockKg.max(BigDecimal.ZERO)
                                if (isBagged) {
                                    totalFilteredBags += stockKg.divideToIntegralValue(prod.kgPerBag).toInt()
                                } else {
                                    totalFilteredLooseKg = totalFilteredLooseKg.add(stockKg)
                                }

                                val costPerKg = if (prod.averagePurchaseCostPerKg > BigDecimal.ZERO) {
                                    prod.averagePurchaseCostPerKg
                                } else {
                                    prod.sellingPricePerKg
                                }
                                val sellPerKg = if (prod.sellingPricePerKg > BigDecimal.ZERO) {
                                    prod.sellingPricePerKg
                                } else {
                                    prod.looseSellingPricePerKg
                                }

                                val itemCost = stockKg.multiply(costPerKg).setScale(0, RoundingMode.HALF_UP)
                                val itemSell = stockKg.multiply(sellPerKg).setScale(0, RoundingMode.HALF_UP)
                                sumFilteredCost = sumFilteredCost.add(itemCost)
                                sumFilteredSell = sumFilteredSell.add(itemSell)

                                val rateSub = if (isBagged) {
                                    val bagCost = costPerKg.multiply(prod.kgPerBag).setScale(0, RoundingMode.HALF_UP)
                                    "${CurrencyUtils.formatWeight(prod.kgPerBag)} kg · ${CurrencyUtils.formatInr(bagCost)}/bag"
                                } else {
                                    "Loose · ${CurrencyUtils.formatInr(costPerKg)}/kg"
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1.35f)
                                            .padding(end = 6.dp)
                                    ) {
                                        Text(
                                            text = formatProductCardTitle(prod),
                                            fontSize = 14.sp,
                                            lineHeight = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = FlatTextPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = rateSub,
                                            fontSize = 11.5.sp,
                                            color = FlatTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Text(
                                        text = formatProductQuantityLabel(prod),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = stockColor,
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        softWrap = false,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        modifier = Modifier.weight(0.75f)
                                    )

                                    Text(
                                        text = CurrencyUtils.formatInr(itemCost),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FlatTextPrimary,
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        softWrap = false,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        modifier = Modifier.weight(0.95f)
                                    )

                                    Text(
                                        text = CurrencyUtils.formatInr(itemSell),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FlatTextPrimary,
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        softWrap = false,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        modifier = Modifier.weight(0.95f)
                                    )
                                }
                            }

                            HorizontalDivider(color = FlatDarkBorder)

                            val totalStockLabel = buildString {
                                if (totalFilteredBags > 0) append("$totalFilteredBags bags")
                                if (totalFilteredLooseKg > BigDecimal.ZERO) {
                                    if (isNotEmpty()) append(" + ")
                                    append("${CurrencyUtils.formatWeight(totalFilteredLooseKg)} kg")
                                }
                                if (isEmpty()) append("0 bags")
                            }

                            // §9.3: Pack count sits on its own line under Total so Cost/Selling totals never clip
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1.6f)
                                        .padding(end = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = tr("Total", "कुल"),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FlatTextPrimary
                                    )
                                    Text(
                                        text = totalStockLabel,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FlatTextSecondary,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                                    )
                                }
                                Text(
                                    text = CurrencyUtils.formatInr(sumFilteredCost),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = FlatTextPrimary,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    softWrap = false,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    modifier = Modifier.weight(1.2f)
                                )
                                Text(
                                    text = CurrencyUtils.formatInr(sumFilteredSell),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RepExtraGreen,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    softWrap = false,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    modifier = Modifier.weight(1.2f)
                                )
                            }
                        }
                    }
                }
            }

            // 6. Stock loss footer note
            item {
                Text(
                    text = "Stock loss this month: ${CurrencyUtils.formatInr(stockLossThisMonth)}. Adjust from Inventory → Update stock.",
                    fontSize = 12.5.sp,
                    color = FlatTextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

// ============================================================================
// PAGE 15: Expense report screen
// ============================================================================
@Composable
fun ExpenseReportScreen(
    periodDateRangeText: String,
    totalRevenue: BigDecimal,
    filteredPurchases: List<PurchaseInvoice>,
    filterStartTime: Long,
    filterEndTime: Long,
    onBack: () -> Unit,
    onOpenStockReport: () -> Unit,
    onSelectCustomDate: () -> Unit,
    shopHeader: ReportShopHeaderInfo = ReportShopHeaderInfo("KhataWise Store", "", ""),
    allPurchases: List<PurchaseInvoice>? = null,
    allSales: List<SaleEntry>? = null
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val exportController = rememberReportExportController()

    var selectedPeriod by remember { mutableStateOf(ExtraReportPeriod.THIS_MONTH) }

    val (activeStart, activeEnd, activePeriodText) = remember(selectedPeriod, filterStartTime, filterEndTime, periodDateRangeText) {
        resolveExtraReportRange(selectedPeriod, filterStartTime, filterEndTime, periodDateRangeText)
    }

    val effectivePurchases = remember(selectedPeriod, filteredPurchases, allPurchases, activeStart, activeEnd) {
        if (selectedPeriod == ExtraReportPeriod.CUSTOM || allPurchases == null) {
            filteredPurchases.filter { !it.isDeleted }
        } else {
            allPurchases.filter { !it.isDeleted && it.date in activeStart..activeEnd }
        }
    }

    val effectiveRevenue = remember(selectedPeriod, totalRevenue, allSales, activeStart, activeEnd) {
        if (selectedPeriod == ExtraReportPeriod.CUSTOM || allSales == null) {
            totalRevenue
        } else {
            allSales.filter { !it.isDeleted && it.billStatus != "CANCELLED" && it.date in activeStart..activeEnd }
                .fold(BigDecimal.ZERO) { acc, s -> acc.add(s.totalSalePrice.max(BigDecimal.ZERO)) }
        }
    }

    val manualEntries = remember(activeStart, activeEnd) {
        CashbookManualPrefs.loadManualEntries(context)
            .filter { !it.isCashIn && it.isExpense && it.date in activeStart..activeEnd }
    }

    val categories = remember {
        ExpenseCategoryStore.loadCategories(context)
    }

    // Build combined expense entries from manual cashbook expenses + purchase invoice freight/hamali
    val allExpenseEntries = remember(manualEntries, effectivePurchases) {
        val list = mutableListOf<CashbookEntry>()
        list.addAll(manualEntries)

        val dateFmt = SimpleDateFormat("d MMM", Locale.ENGLISH)
        effectivePurchases.forEach { inv ->
            if (inv.gaadiKiraya > BigDecimal.ZERO) {
                list.add(
                    CashbookEntry(
                        id = "kiraya_${inv.id}",
                        date = inv.date,
                        title = "Transport",
                        subtitle = "${inv.wholesalerName} · Invoice #${inv.invoiceNumber} · ${dateFmt.format(Date(inv.date))}",
                        amount = inv.gaadiKiraya,
                        isCashIn = false,
                        tag = "EXPENSE",
                        isExpense = true
                    )
                )
            }
            val labourSum = inv.ladhan.add(inv.utaar)
            if (labourSum > BigDecimal.ZERO) {
                list.add(
                    CashbookEntry(
                        id = "labour_${inv.id}",
                        date = inv.date,
                        title = "Labour · Ladaan & Utaar",
                        subtitle = "${inv.wholesalerName} · Invoice #${inv.invoiceNumber} · ${dateFmt.format(Date(inv.date))}",
                        amount = labourSum,
                        isCashIn = false,
                        tag = "EXPENSE",
                        isExpense = true
                    )
                )
            }
        }
        list.sortedByDescending { it.amount }
    }

    val nonStockLossEntries = remember(allExpenseEntries) {
        allExpenseEntries.filter { !it.title.contains("Stock loss", ignoreCase = true) && it.tag != "STOCK LOSS" }
    }

    val stockLossTotal = remember(allExpenseEntries) {
        allExpenseEntries.filter { it.title.contains("Stock loss", ignoreCase = true) || it.tag == "STOCK LOSS" }
            .fold(BigDecimal.ZERO) { acc, e -> acc.add(e.amount) }
    }

    val totalExpenses = remember(nonStockLossEntries) {
        nonStockLossEntries.fold(BigDecimal.ZERO) { acc, e -> acc.add(e.amount) }
    }

    val pctOfSales = remember(totalExpenses, effectiveRevenue) {
        if (effectiveRevenue > BigDecimal.ZERO) {
            totalExpenses.multiply(BigDecimal(100)).divide(effectiveRevenue, 1, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }
    }

    data class CategoryBreakdown(
        val name: String,
        val colorHex: Long,
        val amount: BigDecimal,
        val pct: Int
    )

    val categoryBreakdowns = remember(nonStockLossEntries, categories, totalExpenses) {
        val regularCats = categories.filter { !it.isSystem }
        val matchedIds = mutableSetOf<String>()
        val breakdowns = regularCats.map { cat ->
            val matching = nonStockLossEntries.filter { e ->
                e.title.equals(cat.name, ignoreCase = true) ||
                    (cat.name.startsWith("Labour") && e.title.startsWith("Labour", ignoreCase = true))
            }
            matching.forEach { matchedIds.add(it.id) }
            val amt = matching.fold(BigDecimal.ZERO) { acc, e -> acc.add(e.amount) }
            val pct = if (totalExpenses > BigDecimal.ZERO) {
                amt.multiply(BigDecimal(100)).divide(totalExpenses, 0, RoundingMode.HALF_UP).toInt()
            } else 0
            CategoryBreakdown(cat.name, cat.colorHex, amt, pct)
        }.toMutableList()

        // Ensure unmatched / custom / "Other" expenses are included so BY CATEGORY sums to 100%
        val unmatched = nonStockLossEntries.filter { it.id !in matchedIds }
        if (unmatched.isNotEmpty()) {
            val otherAmt = unmatched.fold(BigDecimal.ZERO) { acc, e -> acc.add(e.amount) }
            val existingOtherIdx = breakdowns.indexOfFirst { it.name.equals("Other", ignoreCase = true) }
            if (existingOtherIdx >= 0) {
                val cur = breakdowns[existingOtherIdx]
                val combined = cur.amount.add(otherAmt)
                val pct = if (totalExpenses > BigDecimal.ZERO) {
                    combined.multiply(BigDecimal(100)).divide(totalExpenses, 0, RoundingMode.HALF_UP).toInt()
                } else 0
                breakdowns[existingOtherIdx] = cur.copy(amount = combined, pct = pct)
            } else {
                val pct = if (totalExpenses > BigDecimal.ZERO) {
                    otherAmt.multiply(BigDecimal(100)).divide(totalExpenses, 0, RoundingMode.HALF_UP).toInt()
                } else 0
                breakdowns.add(CategoryBreakdown("Other", 0xFF64748B, otherAmt, pct))
            }
        }
        breakdowns.sortedByDescending { it.amount }
    }

    val biggestCategory = categoryBreakdowns.firstOrNull { it.amount > BigDecimal.ZERO }
        ?: categoryBreakdowns.firstOrNull()

    Scaffold(
        containerColor = FlatDarkBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            ReportFixedBottomExportBar(
                leftLabel = "Excel / CSV",
                rightLabel = "PDF",
                enabled = nonStockLossEntries.isNotEmpty(),
                controller = exportController,
                onLeftClick = {
                    exportController.exportCsv(
                        context = context,
                        subject = "Expense report ($activePeriodText)"
                    ) {
                        val dateTag = ReportsDataEngine.sanitizeFileToken(activePeriodText.replace("–", "-"), "Report")
                        val fileName = ReportsDataEngine.buildReportFileName("Expenses", dateTag, "csv")
                        Result.success(
                            ReportCsvSpec(
                                fileName = fileName,
                                headers = listOf("Date", "Category", "Details", "Amount"),
                                rows = nonStockLossEntries.map { e ->
                                    listOf(
                                        ReportsDataEngine.formatDateDisplay(e.date),
                                        e.title,
                                        e.subtitle,
                                        ReportsDataEngine.formatPlainCsvAmount(e.amount)
                                    )
                                },
                                totalRow = listOf("Total", "", "", ReportsDataEngine.formatPlainCsvAmount(totalExpenses))
                            )
                        )
                    }
                },
                onRightClick = {
                    exportController.exportPdf(
                        context = context,
                        subject = "Expense report ($activePeriodText)"
                    ) {
                        val dateTag = ReportsDataEngine.sanitizeFileToken(activePeriodText.replace("–", "-"), "Report")
                        val fileName = ReportsDataEngine.buildReportFileName("Expenses", dateTag, "pdf")
                        Result.success(
                            ReportPdfSpec(
                                fileName = fileName,
                                shop = shopHeader,
                                reportTitle = "Expense report",
                                periodText = activePeriodText,
                                summaryBoxes = listOf(
                                    PdfSummaryBox("Total expenses", CurrencyUtils.formatInr(totalExpenses), "$pctOfSales% of sales"),
                                    PdfSummaryBox("Biggest", biggestCategory?.name ?: "—", biggestCategory?.let { "${CurrencyUtils.formatInr(it.amount)} · ${it.pct}%" } ?: "")
                                ),
                                columns = listOf(
                                    PdfColumnSpec("Date", 1.15f, PdfColumnAlign.LEFT),
                                    PdfColumnSpec("Category", 1.75f, PdfColumnAlign.LEFT),
                                    PdfColumnSpec("Details", 2.2f, PdfColumnAlign.LEFT),
                                    PdfColumnSpec("Amount", 1.1f, PdfColumnAlign.RIGHT, boldValues = true)
                                ),
                                rows = nonStockLossEntries.map { e ->
                                    listOf(
                                        ReportsDataEngine.formatDateDisplay(e.date),
                                        e.title,
                                        e.subtitle,
                                        CurrencyUtils.formatInr(e.amount)
                                    )
                                },
                                totalRow = listOf("Total", "", "${nonStockLossEntries.size} entries", CurrencyUtils.formatInr(totalExpenses))
                            )
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        onClick = onBack,
                        shape = RoundedCornerShape(12.dp),
                        color = FlatDarkCard,
                        border = BorderStroke(1.dp, FlatDarkBorder),
                        modifier = Modifier
                            .size(42.dp)
                            .testTag("expense_report_back_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = tr("Back", "वापस"),
                                tint = FlatTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column {
                        Text(
                            text = tr("Expense report", "ख़र्च रिपोर्ट"),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextPrimary
                        )
                        Text(
                            text = tr("From Cashbook & supplier bills", "कैशबुक और सप्लायर बिलों से"),
                            fontSize = 13.sp,
                            color = FlatTextSecondary
                        )
                    }
                }
            }

            // 2. Period Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExtraReportPeriod.entries.forEach { period ->
                        val isSelected = selectedPeriod == period
                        Surface(
                            onClick = {
                                selectedPeriod = period
                                if (period == ExtraReportPeriod.CUSTOM) {
                                    onSelectCustomDate()
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = if (isSelected) RepExtraGreen else RepExtraChipIdle,
                            modifier = Modifier.testTag("expense_period_${period.name.lowercase()}")
                        ) {
                            Text(
                                text = tr(period.labelEn, period.labelHi),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else FlatTextPrimary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // 3. Date Range Text
            item {
                Text(
                    text = activePeriodText,
                    fontSize = 13.sp,
                    color = FlatTextSecondary
                )
            }

            // 4. KPI Cards: TOTAL EXPENSES | BIGGEST
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = FlatDarkCard,
                        border = BorderStroke(1.dp, FlatDarkBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = tr("TOTAL EXPENSES", "कुल ख़र्च"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = CurrencyUtils.formatInr(totalExpenses),
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold,
                                color = RepExtraRed
                            )
                            Text(
                                text = "$pctOfSales% of sales",
                                fontSize = 12.5.sp,
                                color = FlatTextSecondary
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = FlatDarkCard,
                        border = BorderStroke(1.dp, FlatDarkBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = tr("BIGGEST", "सबसे बड़ा"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = biggestCategory?.name?.substringBefore(" · ") ?: "Transport",
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (biggestCategory != null) {
                                    "${CurrencyUtils.formatInr(biggestCategory.amount)} · ${biggestCategory.pct}%"
                                } else {
                                    "₹0 · 0%"
                                },
                                fontSize = 12.5.sp,
                                color = FlatTextSecondary
                            )
                        }
                    }
                }
            }

            // 5. BY CATEGORY Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = FlatDarkCard,
                    border = BorderStroke(1.dp, FlatDarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = tr("BY CATEGORY", "श्रेणी के अनुसार"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextSecondary,
                            letterSpacing = 0.5.sp
                        )

                        categoryBreakdowns.forEach { cb ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(Color(cb.colorHex))
                                        )
                                        Text(
                                            text = cb.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = FlatTextPrimary
                                        )
                                    }

                                    Text(
                                        text = "${CurrencyUtils.formatInr(cb.amount)} · ${cb.pct}%",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FlatTextPrimary
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(RepExtraChipIdle)
                                ) {
                                    val frac = (cb.pct / 100f).coerceIn(0f, 1f)
                                    if (frac > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(frac)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(50))
                                                .background(Color(cb.colorHex))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. BIGGEST ENTRIES Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = FlatDarkCard,
                    border = BorderStroke(1.dp, FlatDarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = tr("BIGGEST ENTRIES", "सबसे बड़ी प्रविष्टियां"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextSecondary,
                            letterSpacing = 0.5.sp
                        )

                        val topEntries = nonStockLossEntries.take(5)
                        if (topEntries.isEmpty()) {
                            Text(
                                text = tr("No expenses recorded in this period.", "इस अवधि में कोई ख़र्च दर्ज नहीं है।"),
                                fontSize = 13.5.sp,
                                color = FlatTextMuted,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            topEntries.forEachIndexed { idx, entry ->
                                if (idx > 0) {
                                    HorizontalDivider(color = FlatDarkBorder.copy(alpha = 0.6f))
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = entry.title,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = FlatTextPrimary
                                        )
                                        Text(
                                            text = entry.subtitle,
                                            fontSize = 12.sp,
                                            color = FlatTextSecondary
                                        )
                                    }

                                    Text(
                                        text = "−${CurrencyUtils.formatInr(entry.amount)}",
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FlatTextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 7. Stock loss link banner
            item {
                Surface(
                    onClick = onOpenStockReport,
                    shape = RoundedCornerShape(16.dp),
                    color = RepExtraChipIdle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_report_stock_loss_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = tr("Stock loss is shown in the Stock report", "स्टॉक नुकसान स्टॉक रिपोर्ट में दिखाया गया है"),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary
                            )
                            Text(
                                text = "${CurrencyUtils.formatInr(stockLossTotal)} this month from damaged / expired stock",
                                fontSize = 12.sp,
                                color = FlatTextSecondary
                            )
                        }

                        Text(
                            text = tr("View →", "देखें →"),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = RepExtraGreen
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportBottomBar(
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit
) {
    Surface(
        color = FlatDarkCard,
        border = BorderStroke(1.dp, FlatDarkBorder),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onExportCsv,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, FlatDarkBorder),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("report_export_excel_csv_btn")
            ) {
                Text(
                    text = "Excel / CSV",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = FlatTextPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onExportPdf,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RepExtraGreen,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("report_export_pdf_btn")
            ) {
                Text(
                    text = "PDF",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun sharePlainReport(context: Context, title: String, body: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, "$title\n\n$body")
    }
    com.example.util.safeStartActivity(
        context,
        Intent.createChooser(sendIntent, title),
        "No app found to share report"
    )
}
