package com.example.ui.reports

import android.app.DatePickerDialog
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.CattleFeedRepository
import com.example.model.Permission
import com.example.model.Role
import com.example.model.User
import com.example.model.can
import com.example.reports.ReportExportBuilders
import com.example.reports.ReportsDataEngine
import com.example.reports.StandardReportPeriod
import com.example.reports.SupplierProfileSeed
import com.example.ui.cashbook.CashbookManualPrefs
import com.example.ui.inventory.InventoryMetaPrefs
import com.example.ui.purchases.SupplierMetadataStore
import com.example.ui.settings.SettingsExtraPrefsStore
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwGoldLine
import com.example.ui.theme.KwGoldText
import com.example.ui.theme.KwOnPrimary
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextMuted
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwTokens
import com.example.ui.theme.pickerThemedContext
import com.example.util.tr
import java.util.Calendar

/**
 * All Reports Hub Screen (Guidelines §2 & §3)
 *
 * Groups every downloadable/printable KhataWise report into clean category cards:
 * Customer, Bills, Day book, Inventory, Supplier, and GST.
 */
enum class AllReportsCategoryFilter(val labelEn: String, val labelHi: String) {
    ALL("All", "सभी"),
    CUSTOMER("Customer", "ग्राहक"),
    BILLS("Bills", "बिल"),
    DAY_BOOK("Day book", "रोज़नामचा"),
    INVENTORY("Inventory", "स्टॉक"),
    SUPPLIER("Supplier", "सप्लायर"),
    GST("GST", "GST")
}

internal enum class AllReportTarget {
    CUSTOMER_STATEMENT,
    CUSTOMER_LIST,
    SALES_REPORT,
    CASHBOOK,
    DAY_BOOK,
    STOCK_REPORT,
    LOW_STOCK,
    SUPPLIER_STATEMENT,
    SUPPLIER_LIST,
    GST_REPORT
}

private data class AllReportItemSpec(
    val target: AllReportTarget,
    val titleEn: String,
    val titleHi: String,
    val descriptionEn: String,
    val descriptionHi: String,
    val icon: ImageVector,
    val testTag: String
)

private data class AllReportGroupSpec(
    val category: AllReportsCategoryFilter,
    val headerEn: String,
    val headerHi: String,
    val items: List<AllReportItemSpec>
)

@Composable
internal fun AllReportsScreen(
    repository: CattleFeedRepository,
    currentUser: User?,
    onBack: () -> Unit,
    onOpenGstSettings: (() -> Unit)? = null,
    initialReport: AllReportTarget? = null,
    embeddedCatalogOnly: Boolean = false,
    onSelectEmbeddedReport: ((AllReportTarget) -> Unit)? = null
) {
    val context = LocalContext.current
    val allUsers by repository.allUsers.collectAsState(initial = emptyList())
    val adminName = remember(allUsers) {
        allUsers.firstOrNull { !it.isDeleted && it.role == Role.ADMINISTRATOR }?.name?.takeIf { it.isNotBlank() }
            ?: "Admin"
    }
    val accessRequestedToast = tr("Access request sent to Admin.", "एडमिन को एक्सेस का अनुरोध भेजा गया।")

    if (!can(currentUser?.role, Permission.ACCESS_REPORTS)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(KwBg)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            com.example.ui.components.ReportsAdminOnlyErrorCard(
                adminName = adminName,
                onRequestAccess = {
                    Toast.makeText(context, accessRequestedToast, Toast.LENGTH_SHORT).show()
                }
            )
        }
        return
    }

    val settings by repository.settingsFlow.collectAsState(initial = null)
    val customers by repository.allCustomers.collectAsState(initial = emptyList())
    val products by repository.allProducts.collectAsState(initial = emptyList())
    val sales by repository.allSales.collectAsState(initial = emptyList())
    val payments by repository.allPayments.collectAsState(initial = emptyList())
    val purchases by repository.allPurchases.collectAsState(initial = emptyList())
    val purchaseInvoices by repository.allPurchaseInvoices.collectAsState(initial = emptyList())
    val supplierPayments by repository.allSupplierPayments.collectAsState(initial = emptyList())

    val extraPrefs = remember(context) { SettingsExtraPrefsStore(context) }
    val shopHeader = remember(settings, extraPrefs) {
        ReportExportBuilders.buildShopHeader(settings, extraPrefs)
    }
    val manualCashbookEntries = remember(context) {
        CashbookManualPrefs.loadManualEntries(context)
    }
    val productsMap = remember(products) { products.associateBy { it.id } }
    val inventoryMetaMap = remember(products, purchases, purchaseInvoices) {
        products.associate { prod ->
            prod.id to InventoryMetaPrefs.loadMeta(context, prod, purchases, purchaseInvoices)
        }
    }
    var selectedCategory by remember { mutableStateOf(AllReportsCategoryFilter.ALL) }
    var activeReport by remember(initialReport) { mutableStateOf(initialReport) }
    val closeActiveReport: () -> Unit = {
        if (initialReport != null) {
            onBack()
        } else {
            activeReport = null
        }
    }

    // Reload saved supplier directory whenever entering a supplier report so newly added suppliers always appear
    val savedSupplierSeeds = remember(context, activeReport, purchaseInvoices.size, supplierPayments.size) {
        SupplierMetadataStore.loadAll(context).values.map { meta ->
            SupplierProfileSeed(
                firmName = meta.firmName,
                city = meta.city,
                phone = meta.primaryPhone,
                openingBalance = meta.openingBalance,
                isActive = meta.isActiveSupplier
            )
        }
    }

    // Custom date range state when GST report is launched from All Reports
    var gstCustomStart by remember {
        mutableLongStateOf(ReportsDataEngine.resolveDateRange(StandardReportPeriod.THIS_MONTH).fromStartMillis)
    }
    var gstCustomEnd by remember {
        mutableLongStateOf(ReportsDataEngine.resolveDateRange(StandardReportPeriod.THIS_MONTH).toEndMillis)
    }
    var gstUseCustomRange by remember { mutableStateOf(false) }

    BackHandler(enabled = activeReport != null) {
        closeActiveReport()
    }

    when (if (embeddedCatalogOnly) null else activeReport) {
        AllReportTarget.CUSTOMER_STATEMENT -> {
            CustomerStatementReportScreen(
                customers = customers,
                allSales = sales,
                allPayments = payments,
                shopHeader = shopHeader,
                onBack = closeActiveReport
            )
            return
        }
        AllReportTarget.CUSTOMER_LIST -> {
            CustomerListReportScreen(
                customers = customers,
                shopHeader = shopHeader,
                onBack = closeActiveReport
            )
            return
        }
        AllReportTarget.SALES_REPORT -> {
            SalesReportScreen(
                allSales = sales,
                customers = customers,
                shopHeader = shopHeader,
                onBack = closeActiveReport
            )
            return
        }
        AllReportTarget.CASHBOOK -> {
            CashbookReportScreen(
                allSales = sales,
                allPayments = payments,
                allInvoices = purchaseInvoices,
                allSupplierPayments = supplierPayments,
                manualEntries = manualCashbookEntries,
                customers = customers,
                shopHeader = shopHeader,
                onBack = closeActiveReport
            )
            return
        }
        AllReportTarget.DAY_BOOK -> {
            DayBookReportScreen(
                allSales = sales,
                allPayments = payments,
                allInvoices = purchaseInvoices,
                allSupplierPayments = supplierPayments,
                manualEntries = manualCashbookEntries,
                customers = customers,
                shopHeader = shopHeader,
                onBack = closeActiveReport
            )
            return
        }
        AllReportTarget.STOCK_REPORT -> {
            StockReportScreen(
                products = products,
                purchases = purchases,
                invoices = purchaseInvoices,
                onBack = closeActiveReport,
                shopHeader = shopHeader
            )
            return
        }
        AllReportTarget.LOW_STOCK -> {
            LowStockReportScreen(
                products = products,
                metaByProductId = inventoryMetaMap,
                shopHeader = shopHeader,
                onBack = closeActiveReport
            )
            return
        }
        AllReportTarget.SUPPLIER_STATEMENT -> {
            SupplierStatementReportScreen(
                allInvoices = purchaseInvoices,
                allSupplierPayments = supplierPayments,
                shopHeader = shopHeader,
                onBack = closeActiveReport,
                savedSuppliers = savedSupplierSeeds,
                legacyPurchases = purchases
            )
            return
        }
        AllReportTarget.SUPPLIER_LIST -> {
            SupplierListReportScreen(
                allInvoices = purchaseInvoices,
                allSupplierPayments = supplierPayments,
                shopHeader = shopHeader,
                onBack = closeActiveReport,
                savedSuppliers = savedSupplierSeeds,
                legacyPurchases = purchases
            )
            return
        }
        AllReportTarget.GST_REPORT -> {
            val gstRange = remember(gstUseCustomRange, gstCustomStart, gstCustomEnd) {
                if (gstUseCustomRange) {
                    ReportsDataEngine.resolveDateRange(
                        period = StandardReportPeriod.CUSTOM,
                        customFromMillis = gstCustomStart,
                        customToMillis = gstCustomEnd
                    )
                } else {
                    ReportsDataEngine.resolveDateRange(StandardReportPeriod.THIS_MONTH)
                }
            }
            val gstSales = remember(sales, gstRange) {
                sales.filter {
                    !it.isDeleted && it.billStatus != "CANCELLED" &&
                        it.date in gstRange.fromStartMillis..gstRange.toEndMillis
                }
            }
            val gstPurchases = remember(purchaseInvoices, gstRange) {
                purchaseInvoices.filter {
                    !it.isDeleted && it.date in gstRange.fromStartMillis..gstRange.toEndMillis
                }
            }
            GstReportScreen(
                gstinNumber = settings?.shopGstin.orEmpty(),
                periodDateRangeText = gstRange.displayText,
                filteredSales = gstSales,
                filteredPurchases = gstPurchases,
                productsMap = productsMap,
                onBack = closeActiveReport,
                allSales = sales,
                allPurchases = purchaseInvoices,
                onSelectCustomDate = {
                    val calStart = Calendar.getInstance().apply { timeInMillis = gstCustomStart }
                    DatePickerDialog(
                        pickerThemedContext(context),
                        { _, y1, m1, d1 ->
                            val startPicked = Calendar.getInstance().apply {
                                set(y1, m1, d1, 0, 0, 0)
                                set(Calendar.MILLISECOND, 0)
                            }.timeInMillis
                            val calEnd = Calendar.getInstance().apply { timeInMillis = gstCustomEnd }
                            DatePickerDialog(
                                pickerThemedContext(context),
                                { _, y2, m2, d2 ->
                                    val endPicked = Calendar.getInstance().apply {
                                        set(y2, m2, d2, 23, 59, 59)
                                        set(Calendar.MILLISECOND, 999)
                                    }.timeInMillis
                                    gstCustomStart = minOf(startPicked, endPicked)
                                    gstCustomEnd = maxOf(startPicked, endPicked)
                                    gstUseCustomRange = true
                                },
                                calEnd.get(Calendar.YEAR),
                                calEnd.get(Calendar.MONTH),
                                calEnd.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        calStart.get(Calendar.YEAR),
                        calStart.get(Calendar.MONTH),
                        calStart.get(Calendar.DAY_OF_MONTH)
                    ).show()
                },
                shopHeader = shopHeader,
                onOpenGstSettings = onOpenGstSettings
            )
            return
        }
        null -> Unit
    }

    val allGroups = remember {
        listOf(
            AllReportGroupSpec(
                category = AllReportsCategoryFilter.CUSTOMER,
                headerEn = "CUSTOMER",
                headerHi = "ग्राहक",
                items = listOf(
                    AllReportItemSpec(
                        target = AllReportTarget.CUSTOMER_STATEMENT,
                        titleEn = "Customer statement",
                        titleHi = "ग्राहक स्टेटमेंट",
                        descriptionEn = "One customer's bills and payments",
                        descriptionHi = "एक ग्राहक के बिल और भुगतान",
                        icon = Icons.Outlined.ReceiptLong,
                        testTag = "all_reports_item_customer_statement"
                    ),
                    AllReportItemSpec(
                        target = AllReportTarget.CUSTOMER_LIST,
                        titleEn = "Customer list",
                        titleHi = "ग्राहक सूची",
                        descriptionEn = "Name, father, village, phone, balance",
                        descriptionHi = "नाम, पिता, गाँव, फ़ोन, बकाया",
                        icon = Icons.Outlined.Groups,
                        testTag = "all_reports_item_customer_list"
                    )
                )
            ),
            AllReportGroupSpec(
                category = AllReportsCategoryFilter.BILLS,
                headerEn = "BILLS",
                headerHi = "बिल",
                items = listOf(
                    AllReportItemSpec(
                        target = AllReportTarget.SALES_REPORT,
                        titleEn = "Sales report",
                        titleHi = "बिक्री रिपोर्ट",
                        descriptionEn = "All sales, split into cash, UPI and udhari",
                        descriptionHi = "सभी बिक्री, नकद, UPI और उधारी में",
                        icon = Icons.Outlined.Receipt,
                        testTag = "all_reports_item_sales"
                    ),
                    AllReportItemSpec(
                        target = AllReportTarget.CASHBOOK,
                        titleEn = "Cashbook",
                        titleHi = "कैशबुक",
                        descriptionEn = "Money in and out",
                        descriptionHi = "आए और गए पैसे",
                        icon = Icons.Outlined.AccountBalanceWallet,
                        testTag = "all_reports_item_cashbook"
                    )
                )
            ),
            AllReportGroupSpec(
                category = AllReportsCategoryFilter.DAY_BOOK,
                headerEn = "DAY BOOK",
                headerHi = "रोज़नामचा",
                items = listOf(
                    AllReportItemSpec(
                        target = AllReportTarget.DAY_BOOK,
                        titleEn = "Day book",
                        titleHi = "रोज़नामचा",
                        descriptionEn = "Sales and purchases for each day",
                        descriptionHi = "हर दिन की बिक्री और खरीद",
                        icon = Icons.AutoMirrored.Outlined.MenuBook,
                        testTag = "all_reports_item_day_book"
                    )
                )
            ),
            AllReportGroupSpec(
                category = AllReportsCategoryFilter.INVENTORY,
                headerEn = "INVENTORY",
                headerHi = "स्टॉक",
                items = listOf(
                    AllReportItemSpec(
                        target = AllReportTarget.STOCK_REPORT,
                        titleEn = "Stock report",
                        titleHi = "स्टॉक रिपोर्ट",
                        descriptionEn = "Stock, cost and selling value",
                        descriptionHi = "स्टॉक, लागत और बिक्री मूल्य",
                        icon = Icons.Outlined.Inventory2,
                        testTag = "all_reports_item_stock"
                    ),
                    AllReportItemSpec(
                        target = AllReportTarget.LOW_STOCK,
                        titleEn = "Low stock",
                        titleHi = "कम स्टॉक",
                        descriptionEn = "Items below minimum, and out of stock",
                        descriptionHi = "न्यूनतम से कम और ख़त्म माल",
                        icon = Icons.Outlined.WarningAmber,
                        testTag = "all_reports_item_low_stock"
                    )
                )
            ),
            AllReportGroupSpec(
                category = AllReportsCategoryFilter.SUPPLIER,
                headerEn = "SUPPLIER",
                headerHi = "सप्लायर",
                items = listOf(
                    AllReportItemSpec(
                        target = AllReportTarget.SUPPLIER_STATEMENT,
                        titleEn = "Supplier statement",
                        titleHi = "सप्लायर स्टेटमेंट",
                        descriptionEn = "What you owe each supplier",
                        descriptionHi = "हर सप्लायर का हिसाब और बकाया",
                        icon = Icons.Outlined.LocalShipping,
                        testTag = "all_reports_item_supplier_statement"
                    ),
                    AllReportItemSpec(
                        target = AllReportTarget.SUPPLIER_LIST,
                        titleEn = "Supplier list",
                        titleHi = "सप्लायर सूची",
                        descriptionEn = "Name, village, phone, amount owed",
                        descriptionHi = "नाम, गाँव, फ़ोन, बकाया राशि",
                        icon = Icons.Outlined.Storefront,
                        testTag = "all_reports_item_supplier_list"
                    )
                )
            ),
            AllReportGroupSpec(
                category = AllReportsCategoryFilter.GST,
                headerEn = "GST",
                headerHi = "GST",
                items = listOf(
                    AllReportItemSpec(
                        target = AllReportTarget.GST_REPORT,
                        titleEn = "GST report",
                        titleHi = "GST रिपोर्ट",
                        descriptionEn = "GSTR-1 and 3B summary",
                        descriptionHi = "GSTR-1 और 3B सारांश",
                        icon = Icons.Outlined.Percent,
                        testTag = "all_reports_item_gst"
                    )
                )
            )
        )
    }

    val visibleGroups = remember(selectedCategory, allGroups) {
        if (selectedCategory == AllReportsCategoryFilter.ALL) {
            allGroups
        } else {
            allGroups.filter { it.category == selectedCategory }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(KwBg)
            .then(if (embeddedCatalogOnly) Modifier else Modifier.navigationBarsPadding())
            .testTag("all_reports_screen"),
        contentPadding = PaddingValues(
            horizontal = KwTokens.SCREEN_PADDING_DP.dp,
            vertical = 14.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Header (§3) — hidden when embedded inside unified ReportsScreen tabs
        if (!embeddedCatalogOnly) {
            item {
                ReportScreenHeader(
                    title = tr("All reports", "सभी रिपोर्ट"),
                    subtitle = tr("View, print and share", "देखें, प्रिंट और शेयर करें"),
                    onBack = onBack,
                    backTag = "all_reports_back_btn"
                )
            }
        }

        // 2. Category Filter Chips (40dp pill, only selected is Primary green)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AllReportsCategoryFilter.entries.forEach { cat ->
                    val selected = selectedCategory == cat
                    Surface(
                        onClick = { selectedCategory = cat },
                        shape = RoundedCornerShape(50),
                        color = if (selected) KwPrimary else KwRaised,
                        border = if (selected) null else BorderStroke(1.dp, KwBorder),
                        modifier = Modifier
                            .height(KwTokens.CHIP_VISUAL_HEIGHT_DP.dp)
                            .testTag("all_reports_filter_${cat.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Text(
                                text = tr(cat.labelEn, cat.labelHi),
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

        // 3. Grouped Cards (radius 18, 1px Border, Gold 13/700 uppercase header)
        visibleGroups.forEach { group ->
            item(key = "group_${group.category.name}") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = tr(group.headerEn, group.headerHi),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = KwGoldText,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.padding(start = 2.dp, top = 4.dp)
                    )

                    Surface(
                        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                        color = KwCard,
                        border = BorderStroke(1.dp, KwBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            group.items.forEachIndexed { idx, spec ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        color = KwBorder,
                                        thickness = 1.dp,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                                AllReportListRow(
                                    spec = spec,
                                    onClick = {
                                        if (onSelectEmbeddedReport != null) {
                                            onSelectEmbeddedReport(spec.target)
                                        } else {
                                            activeReport = spec.target
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AllReportListRow(
    spec: AllReportItemSpec,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = KwTokens.LIST_ROW_MIN_HEIGHT_DP.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(spec.testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 40x40 icon tile (Raised fill, 1px Border, Gold line icon)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = KwRaised,
            border = BorderStroke(1.dp, KwBorder),
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = KwGoldLine,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = tr(spec.titleEn, spec.titleHi),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = KwText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = tr(spec.descriptionEn, spec.descriptionHi),
                fontSize = 13.sp,
                color = KwTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = KwTextMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}
