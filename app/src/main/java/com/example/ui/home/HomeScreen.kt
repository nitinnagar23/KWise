package com.example.ui.home

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import com.example.model.buildConsolidatedBillNoMap
import com.example.ui.bills.BillSummaryCard
import com.example.ui.bills.UnifiedBillInspectorOverlay
import com.example.ui.collections.UnifiedRecordPaymentDialog
import com.example.ui.theme.pickerThemedContext
import com.example.ui.theme.kw
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.PashuAaharApp
import com.example.data.repository.CattleFeedRepository
import com.example.model.Permission
import com.example.model.Role
import com.example.model.SaleEntry
import com.example.model.User
import com.example.model.can
import com.example.sync.FirestoreSyncState
import com.example.ui.search.GlobalSearchScreen
import com.example.ui.theme.CAmber
import com.example.ui.theme.CGreen
import com.example.ui.theme.CGreenContainer
import com.example.ui.theme.CGreenPrimary
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwClearPillBg
import com.example.ui.theme.KwClearPillBorder
import com.example.ui.theme.KwGoldPillBg
import com.example.ui.theme.KwGoldPillBorder
import com.example.ui.theme.KwGoldText
import com.example.ui.theme.KwOnPrimary
import com.example.ui.theme.KwOverdue
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwUdhari
import com.example.ui.theme.KwUdhariPillBg
import com.example.ui.theme.KwUdhariPillBorder
import com.example.ui.theme.CRedUdhari
import com.example.ui.theme.FlatDarkBg
import com.example.ui.theme.FlatDarkBorder
import com.example.ui.theme.FlatDarkCard
import com.example.ui.theme.FlatTextMuted
import com.example.ui.theme.FlatTextPrimary
import com.example.ui.theme.FlatTextSecondary
import com.example.util.CurrencyUtils
import com.example.util.ShopAnalytics
import com.example.util.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun HomeScreen(
    repository: CattleFeedRepository,
    currentUser: User?,
    onNavigateToNewBill: () -> Unit = {},
    onNavigateToSettings: () -> Unit,
    onNavigateToDailyRates: () -> Unit,
    onNavigateToEstimate: () -> Unit = {},
    onNavigateToLedger: () -> Unit = {},
    onNavigateToPurchases: () -> Unit = {},
    onNavigateToCustomers: () -> Unit = onNavigateToLedger,
    onNavigateToInventory: () -> Unit = onNavigateToSettings,
    onNavigateToBills: () -> Unit = onNavigateToSettings,
    onNavigateToCollections: () -> Unit = onNavigateToLedger,
    onNavigateToStaff: () -> Unit = onNavigateToSettings,
    onNavigateToQuickQr: (() -> Unit)? = null,
    onSelectCustomer: (String) -> Unit = { onNavigateToCustomers() }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val products by repository.allProducts.collectAsState(initial = emptyList())
    val customers by repository.allCustomers.collectAsState(initial = emptyList())
    val sales by repository.allSales.collectAsState(initial = emptyList())
    val payments by repository.allPayments.collectAsState(initial = emptyList())
    val settings by repository.settingsFlow.collectAsState(initial = null)
    val syncState by PashuAaharApp.instance.firestoreSyncEngine.syncState.collectAsState()

    val isLightTheme = MaterialTheme.colorScheme.background.red > 0.5f
    val isHindi = settings?.language == "hi"
    var showQuickQrDialog by remember { mutableStateOf(false) }
    val savedUpiAccounts = remember(settings?.upiAccountsJson, settings?.shopUpiId, settings?.shopName) {
        com.example.upi.UpiQrLogic.resolveEffectiveAccounts(
            upiAccountsJson = settings?.upiAccountsJson,
            legacyShopUpiId = settings?.shopUpiId,
            shopName = settings?.shopName
        )
    }

    val canEditTodaySales = can(currentUser?.role, Permission.EDIT_TODAY_SALES)
    val canAccessInventory = can(currentUser?.role, Permission.ACCESS_INVENTORY)
    val canAccessCollections = can(currentUser?.role, Permission.ACCESS_COLLECTIONS)
    val canViewCustomerFull = can(currentUser?.role, Permission.VIEW_CUSTOMER_FULL)

    // Dynamic clock so startOfToday updates automatically across midnight without going stale
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    val startOfToday = remember(nowMillis / 60_000L) {
        ShopAnalytics.getStartOfTodayMillis(nowMillis)
    }

    val activeProducts = remember(products) { products.filter { !it.isDeleted } }
    val productsMap = remember(activeProducts) { activeProducts.associateBy { it.id } }
    val customersMap = remember(customers) { customers.associateBy { it.id } }

    val activeSales = remember(sales) {
        sales.filter { !it.isDeleted && it.billStatus != "CANCELLED" }
    }
    val todaySales = remember(activeSales, startOfToday) {
        activeSales.filter { it.date >= startOfToday }.sortedByDescending { it.date }
    }

    val auditLogs by repository.allBillAuditLogs.collectAsState(initial = emptyList())
    val editedSaleIds = remember(auditLogs) {
        auditLogs.filter { it.actionType == "EDIT" }.map { it.saleId }.toSet()
    }
    val billNoMap = remember(sales) { buildConsolidatedBillNoMap(sales) }
    val todayGroupedBills = remember(activeSales, startOfToday) {
        com.example.model.groupSalesIntoBills(activeSales, descending = true)
            .filter { it.date >= startOfToday }
    }
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    var showQuickCollectDialog by remember { mutableStateOf(false) }
    var showGlobalSearch by remember { mutableStateOf(false) }
    var selectedSaleForInspector by remember { mutableStateOf<SaleEntry?>(null) }

    if (selectedSaleForInspector != null) {
        UnifiedBillInspectorOverlay(
            primarySale = selectedSaleForInspector!!,
            repository = repository,
            currentUser = currentUser,
            onClose = { selectedSaleForInspector = null },
            onOpenAllBills = onNavigateToBills
        )
        return
    }

    if (showGlobalSearch) {
        GlobalSearchScreen(
            repository = repository,
            currentUser = currentUser,
            onCancel = { showGlobalSearch = false },
            onSelectCustomer = { custId ->
                showGlobalSearch = false
                onSelectCustomer(custId)
            },
            onNavigateToBills = {
                showGlobalSearch = false
                onNavigateToBills()
            },
            onNavigateToInventory = {
                showGlobalSearch = false
                onNavigateToInventory()
            },
            onNavigateToSuppliers = {
                showGlobalSearch = false
                onNavigateToPurchases()
            },
            onNavigateToCollections = {
                showGlobalSearch = false
                onNavigateToCollections()
            },
            onNavigateToStaff = {
                showGlobalSearch = false
                onNavigateToStaff()
            }
        )
        return
    }

    val primaryForestGreen = KwPrimary
    val primaryForestGreenTextOn = KwOnPrimary
    val udhariCrimsonRed = KwOverdue
    val lowStockAmber = KwUdhari

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FlatDarkBg),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // -------------------------------------------------------------
        // 1. TOP HEADER: Shop Name, User · Role Pill, and Synced Pill
        // (No "Numbers hidden" tab per user instructions)
        // -------------------------------------------------------------
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = settings?.shopName?.ifBlank { "KhataWise Store" } ?: "KhataWise Store",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 23.sp,
                            letterSpacing = (-0.3).sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = FlatTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${currentUser?.name ?: "Admin"} ·",
                            style = MaterialTheme.typography.bodyMedium,
                            color = FlatTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        val roleLabel = when (currentUser?.role) {
                            Role.ADMINISTRATOR -> tr("Admin", "एडमिन")
                            Role.MANAGER -> tr("Manager", "मैनेजर")
                            else -> tr("Staff", "स्टाफ")
                        }
                        val rolePillBg = KwRaised
                        val rolePillFg = FlatTextSecondary

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = rolePillBg,
                            border = BorderStroke(1.dp, FlatDarkBorder)
                        ) {
                            Text(
                                text = roleLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = rolePillFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                val pendingSyncCount = remember(sales, payments, customers, products) {
                    sales.count { !it.isDeleted && it.syncStatus != com.example.model.SyncStatus.SYNCED } +
                        payments.count { !it.isDeleted && it.syncStatus != com.example.model.SyncStatus.SYNCED } +
                        customers.count { !it.isDeleted && it.syncStatus != com.example.model.SyncStatus.SYNCED } +
                        products.count { !it.isDeleted && it.syncStatus != com.example.model.SyncStatus.SYNCED }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable { showGlobalSearch = true }
                            .testTag("home_search_btn"),
                        shape = CircleShape,
                        color = FlatDarkCard,
                        border = BorderStroke(1.dp, FlatDarkBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = tr("Search customers, bills, and stock", "ग्राहक, बिल और स्टॉक खोजें"),
                                tint = FlatTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    SyncStatusPill(
                        syncState = syncState,
                        pendingSyncCount = pendingSyncCount,
                        onSyncClick = {
                            PashuAaharApp.instance.firestoreSyncEngine.triggerSync()
                            val msg = if (isHindi) "क्लाउड के साथ सिंक हो रहा है…" else "Syncing with Cloud…"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }

        // 1B. OFFLINE & SYNC BANNER (Shown under the header when offline, syncing, failed, or backup reminder)
        item {
            val pendingSyncCount = remember(sales, payments, customers, products) {
                sales.count { !it.isDeleted && it.syncStatus != com.example.model.SyncStatus.SYNCED } +
                    payments.count { !it.isDeleted && it.syncStatus != com.example.model.SyncStatus.SYNCED } +
                    customers.count { !it.isDeleted && it.syncStatus != com.example.model.SyncStatus.SYNCED } +
                    products.count { !it.isDeleted && it.syncStatus != com.example.model.SyncStatus.SYNCED }
            }
            val lastSyncMs = settings?.lastSyncTime ?: 0L
            val daysSinceBackup = if (lastSyncMs > 0L) {
                ((nowMillis - lastSyncMs) / (24L * 60L * 60L * 1000L)).toInt().coerceAtLeast(0)
            } else 0

            com.example.ui.components.OfflineAndSyncBanner(
                syncState = syncState,
                pendingChangesCount = pendingSyncCount,
                lastBackupDaysAgo = daysSinceBackup,
                onRetrySync = {
                    PashuAaharApp.instance.firestoreSyncEngine.triggerSync()
                },
                onBackupNow = {
                    PashuAaharApp.instance.firestoreSyncEngine.triggerSync()
                }
            )
        }

        // -------------------------------------------------------------
        // 2. QUICK ACTION PILLS: Today's Rates & QR Code
        // -------------------------------------------------------------
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onNavigateToDailyRates() }
                        .testTag("header_daily_rates_button"),
                    shape = RoundedCornerShape(16.dp),
                    color = KwGoldPillBg,
                    border = BorderStroke(1.dp, KwGoldPillBorder)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = tr("Today's Rates", "आज का भाव"),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = KwGoldText,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            if (onNavigateToQuickQr != null) onNavigateToQuickQr()
                            else showQuickQrDialog = true
                        }
                        .testTag("header_quick_qr_button"),
                    shape = RoundedCornerShape(16.dp),
                    color = KwRaised,
                    border = BorderStroke(1.dp, FlatDarkBorder)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCode2,
                            contentDescription = null,
                            tint = KwPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tr("QR Code", "QR कोड"),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = FlatTextPrimary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // -------------------------------------------------------------
        // 3. ONE LARGE "New Bill" PRIMARY BUTTON
        // -------------------------------------------------------------
        item {
            Button(
                onClick = onNavigateToNewBill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = KwPrimary,
                    contentColor = KwOnPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("open_new_bill_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.ShoppingCart,
                    contentDescription = null,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = tr("New bill", "नया बिल"),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // -------------------------------------------------------------
        // 5. TODAY'S SALES SECTION HEADER
        // -------------------------------------------------------------
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("Today's Sales", "आज की बिक्री"),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 19.sp,
                        letterSpacing = (-0.2).sp
                    ),
                    fontWeight = FontWeight.Bold,
                    color = FlatTextPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("All Bills →", "सभी बिल →"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = primaryForestGreen,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onNavigateToBills() }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("home_open_all_bills_btn")
                    )
                }
            }
        }

        // -------------------------------------------------------------
        // 6. TODAY'S SALES LIST (Unified BillSummaryCard + UnifiedBillInspectorOverlay)
        // -------------------------------------------------------------
        if (todayGroupedBills.isEmpty()) {
            item {
                com.example.ui.components.EmptyBillsTodayStateCard(
                    onNewBill = onNavigateToNewBill
                )
            }
        } else {
            items(todayGroupedBills, key = { "today_sale_${it.id}" }) { bill ->
                val shortNo = bill.primarySale.billNumber.ifBlank {
                    billNoMap[bill.id] ?: bill.billNumber.ifBlank { bill.id.takeLast(4).uppercase() }
                }
                val isEdited = bill.isEdited || bill.items.any { editedSaleIds.contains(it.id) }
                Box(modifier = Modifier.testTag("edit_today_sale_${bill.id}")) {
                    BillSummaryCard(
                        bill = bill,
                        shortBillNo = shortNo,
                        customer = customersMap[bill.customerId],
                        product = productsMap[bill.primarySale.productId],
                        timeFormatted = timeFormat.format(Date(bill.date)),
                        isEdited = isEdited,
                        onClick = { selectedSaleForInspector = bill.primarySale }
                    )
                }
            }
        }
    }

    // Quick Collect Udhari Dialog (Unified across Home, Ledger, and Collections)
    if (showQuickCollectDialog && canAccessCollections) {
        UnifiedRecordPaymentDialog(
            customers = customers,
            initialCustomer = null,
            allowCustomerChange = true,
            savedUpiAccounts = savedUpiAccounts,
            defaultPayeeNameHint = settings?.shopName?.ifBlank { "KhataWise Store" } ?: "KhataWise Store",
            onSaveUpiAccounts = { updatedAccounts ->
                if (updatedAccounts != savedUpiAccounts) {
                    scope.launch {
                        try {
                            repository.saveUpiAccounts(updatedAccounts, actor = currentUser)
                        } catch (e: SecurityException) {
                            Toast.makeText(context, e.message ?: "Only Admin can update shop UPI accounts", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            onDismiss = { showQuickCollectDialog = false },
            onConfirmPayment = { cust, amt, note, customDateMillis ->
                scope.launch {
                    repository.recordPayment(
                        customerId = cust.id,
                        amount = amt,
                        note = note.ifBlank { "Cash received" },
                        collectedByUserId = currentUser?.id ?: "admin",
                        performedByRole = currentUser?.role,
                        customDateMillis = customDateMillis
                    )
                    showQuickCollectDialog = false
                    Toast.makeText(
                        context,
                        "Recorded ${CurrencyUtils.formatInr(amt)} from ${cust.name}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    if (showQuickQrDialog) {
        com.example.ui.upi.QuickQrDialog(
            accounts = savedUpiAccounts,
            defaultPayeeNameHint = settings?.shopName?.ifBlank { "KhataWise Store" } ?: "KhataWise Store",
            onSaveAccounts = { updatedAccounts, newDefaultId ->
                com.example.upi.UpiDevicePrefs.setDefaultUpiAccountId(context, newDefaultId)
                if (updatedAccounts != savedUpiAccounts) {
                    scope.launch {
                        try {
                            repository.saveUpiAccounts(updatedAccounts, actor = currentUser)
                        } catch (e: SecurityException) {
                            Toast.makeText(context, e.message ?: "Only Admin can update shop UPI accounts", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            onDismiss = { showQuickQrDialog = false }
        )
    }
}

private data class SyncPillSpec(
    val label: String,
    val dotColor: Color,
    val textColor: Color,
    val bgColor: Color,
    val borderColor: Color
)

@Composable
private fun SyncStatusPill(
    syncState: FirestoreSyncState,
    pendingSyncCount: Int = 0,
    onSyncClick: () -> Unit
) {
    val spec = when {
        syncState is FirestoreSyncState.Syncing || pendingSyncCount > 0 -> SyncPillSpec(
            label = if (pendingSyncCount > 0) tr("Syncing $pendingSyncCount…", "सिंक $pendingSyncCount…") else tr("Syncing…", "सिंक…"),
            dotColor = KwUdhari,
            textColor = KwUdhari,
            bgColor = KwUdhariPillBg,
            borderColor = KwUdhariPillBorder
        )
        syncState is FirestoreSyncState.Error -> SyncPillSpec(
            label = tr("Retry sync", "पुनः सिंक"),
            dotColor = KwUdhari,
            textColor = KwUdhari,
            bgColor = KwUdhariPillBg,
            borderColor = KwUdhariPillBorder
        )
        syncState is FirestoreSyncState.Unauthenticated -> SyncPillSpec(
            label = tr("Offline", "ऑफ़लाइन"),
            dotColor = KwTextSecondary,
            textColor = KwTextSecondary,
            bgColor = KwRaised,
            borderColor = KwBorder
        )
        else -> SyncPillSpec(
            label = tr("Synced", "सिंक है"),
            dotColor = KwClear,
            textColor = KwClear,
            bgColor = KwClearPillBg,
            borderColor = KwClearPillBorder
        )
    }

    Surface(
        onClick = onSyncClick,
        shape = RoundedCornerShape(50),
        color = spec.bgColor,
        border = BorderStroke(1.dp, spec.borderColor),
        shadowElevation = 0.dp,
        modifier = Modifier.testTag("home_sync_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(spec.dotColor)
            )
            Text(
                text = spec.label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                fontWeight = FontWeight.Bold,
                color = spec.textColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FriendlyEmptyRegisterIllustration(
    onCreateBill: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCreateBill() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = FlatDarkCard),
        border = BorderStroke(1.dp, FlatDarkBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Canvas(modifier = Modifier.size(72.dp)) {
                val stroke = Stroke(width = 3.dp.toPx())
                drawRoundRect(
                    color = kw(0xFFE1F5EB),
                    topLeft = Offset(size.width * 0.15f, size.height * 0.1f),
                    size = Size(size.width * 0.7f, size.height * 0.8f),
                    cornerRadius = CornerRadius(12.dp.toPx())
                )
                drawRoundRect(
                    color = kw(0xFF0E6F43),
                    topLeft = Offset(size.width * 0.15f, size.height * 0.1f),
                    size = Size(size.width * 0.7f, size.height * 0.8f),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                    style = stroke
                )
                for (i in 1..3) {
                    val y = size.height * (0.25f + i * 0.15f)
                    drawLine(
                        color = kw(0xFFD97706),
                        start = Offset(size.width * 0.28f, y),
                        end = Offset(size.width * 0.72f, y),
                        strokeWidth = 3.dp.toPx()
                    )
                }
            }
            Text(
                text = tr("No Bills Recorded Today Yet", "आज अभी तक कोई बिल दर्ज नहीं है"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = FlatTextPrimary
            )
            Text(
                text = tr(
                    "Tap 'New Bill' above to record your first cattle feed or grain sale in seconds.",
                    "अपनी पहली पशु आहार या अनाज बिक्री दर्ज करने के लिए ऊपर 'नया बिल' पर टैप करें।"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = FlatTextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
