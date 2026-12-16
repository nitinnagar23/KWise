package com.example.ui.ledger

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import com.example.ui.bills.BillSummaryCard
import com.example.ui.bills.UnifiedBillInspectorOverlay
import com.example.ui.bills.UnifiedBillsContent
import com.example.ui.collections.UnifiedRecordPaymentDialog
import com.example.model.buildConsolidatedBillNoMap
import com.example.ui.theme.pickerThemedContext
import com.example.ui.theme.CGreenPrimary
import com.example.ui.theme.kw
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.Calendar
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import com.example.util.safeStartActivity
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.CattleFeedRepository
import com.example.model.Customer
import com.example.model.CustomerStatusChip
import com.example.model.PaymentEntry
import com.example.model.Permission
import com.example.model.Product
import com.example.model.SaleEntry
import com.example.model.User
import com.example.model.can
import com.example.model.getCustomerStatusChip
import com.example.ui.home.QuickAddCustomerDialog
import com.example.ui.theme.CAmber
import com.example.ui.theme.CAmberBg
import com.example.ui.theme.CGreen
import com.example.ui.theme.CRedUdhari
import com.example.ui.theme.CRedUdhariBg
import com.example.ui.theme.CRedUdhariBorder
import com.example.ui.theme.FlatDarkBg
import com.example.ui.theme.FlatDarkBorder
import com.example.ui.theme.FlatDarkCard
import com.example.ui.theme.FlatDarkInput
import com.example.ui.theme.FlatDarkInputBorder
import com.example.ui.theme.FlatDarkNav
import com.example.ui.theme.FlatTextMuted
import com.example.ui.theme.FlatTextPrimary
import com.example.ui.theme.FlatTextSecondary
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBg
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwClearPillBg
import com.example.ui.theme.KwClearPillBorder
import com.example.ui.theme.KwGoldLine
import com.example.ui.theme.KwGoldText
import com.example.ui.theme.KwOnPrimary
import com.example.ui.theme.KwOverdue
import com.example.ui.theme.KwOverduePillBg
import com.example.ui.theme.KwOverduePillBorder
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwUdhari
import com.example.ui.theme.KwUdhariPillBg
import com.example.ui.theme.KwUdhariPillBorder
import com.example.util.CurrencyUtils
import com.example.util.tr
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val LedgerBrandGreen: Color get() = KwPrimary
private val LedgerMintBg: Color get() = KwClearPillBg
private val LedgerCrimson: Color get() = KwOverdue
private val LedgerCrimsonSoftBg: Color get() = KwOverduePillBg
private val LedgerAvatarBg: Color get() = KwRaised
private val LedgerAvatarText: Color get() = KwGoldText
private enum class CustomerFilterTab {
    ALL,
    UDHARI_ONLY,
    OVERDUE,
    SETTLED
}

internal fun isCustomerOverdueForLedger(
    customer: Customer,
    criticalThreshold: BigDecimal,
    todayStartMillis: Long
): Boolean {
    if (customer.totalUdhari <= BigDecimal.ZERO) return false
    val promiseOverdue = customer.promiseDate?.let { p ->
        com.example.util.ShopAnalytics.getStartOfTodayMillis(p) < todayStartMillis
    } == true
    return promiseOverdue ||
        getCustomerStatusChip(customer) == CustomerStatusChip.OVER_LIMIT ||
        customer.totalUdhari >= criticalThreshold
}

internal fun formatCompactLedgerBadge(
    isSettled: Boolean,
    diffDaysFromPromise: Int?,
    isOverLimit: Boolean,
    isCritical: Boolean,
    isHindi: Boolean
): String = when {
    isSettled -> if (isHindi) "चुकता" else "Settled"
    diffDaysFromPromise != null && diffDaysFromPromise > 0 ->
        if (isHindi) "बकाया ${diffDaysFromPromise} दिन" else "Overdue ${diffDaysFromPromise}d"
    diffDaysFromPromise != null && diffDaysFromPromise == 0 ->
        if (isHindi) "आज देय" else "Due today"
    diffDaysFromPromise != null && diffDaysFromPromise < 0 -> {
        val dueIn = -diffDaysFromPromise
        if (isHindi) "${dueIn} दिन में" else "Due ${dueIn}d"
    }
    isOverLimit -> if (isHindi) "लिमिट पार" else "Over limit"
    isCritical -> if (isHindi) "बकाया" else "Overdue"
    else -> if (isHindi) "बाकी" else "Due"
}

@Composable
fun LedgerScreen(
    repository: CattleFeedRepository,
    currentUser: User?,
    onCustomerClick: (String) -> Unit,
    onNavigateToNewBill: () -> Unit = {},
    onNavigateToBills: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }

    val customers by repository.allCustomers.collectAsState(initial = emptyList())
    val sales by repository.allSales.collectAsState(initial = emptyList())
    val payments by repository.allPayments.collectAsState(initial = emptyList())
    val products by repository.allProducts.collectAsState(initial = emptyList())
    val auditLogs by repository.allBillAuditLogs.collectAsState(initial = emptyList())
    val settings by repository.settingsFlow.collectAsState(initial = null)

    val canViewCustomerFull = can(currentUser?.role, Permission.VIEW_CUSTOMER_FULL)
    val canAccessCollections = can(currentUser?.role, Permission.ACCESS_COLLECTIONS)

    val context = LocalContext.current
    val watchThreshold = settings?.watchThreshold ?: BigDecimal("2000")
    val criticalThreshold = settings?.criticalThreshold ?: BigDecimal("5000")

    val savedUpiAccounts = remember(settings?.upiAccountsJson, settings?.shopUpiId, settings?.shopName) {
        com.example.upi.UpiQrLogic.resolveEffectiveAccounts(
            upiAccountsJson = settings?.upiAccountsJson,
            legacyShopUpiId = settings?.shopUpiId,
            shopName = settings?.shopName
        )
    }
    val overdueCustomerIds = remember(customers, sales) {
        val thirtyDaysAgo = System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L
        val oldestUnpaidByCustomer = mutableMapOf<String, Long>()
        sales.forEach { s ->
            if (!s.isDeleted && s.billStatus != "CANCELLED" && s.udhariAmount > BigDecimal.ZERO) {
                val cur = oldestUnpaidByCustomer[s.customerId]
                if (cur == null || s.date < cur) {
                    oldestUnpaidByCustomer[s.customerId] = s.date
                }
            }
        }
        customers.filter { c ->
            !c.isDeleted && c.totalUdhari > BigDecimal.ZERO &&
                (oldestUnpaidByCustomer[c.id] ?: Long.MAX_VALUE) < thirtyDaysAgo
        }.map { it.id }.toSet()
    }

    var showAddCustomerDialog by remember { mutableStateOf(false) }
    var showImportCustomersFlow by remember { mutableStateOf(false) }
    var showRecordPaymentDialog by remember { mutableStateOf(false) }
    var pendingQrCollect by remember { mutableStateOf<PendingLedgerQrCollect?>(null) }
    var restoredCollectDraft by remember { mutableStateOf<PendingLedgerQrCollect?>(null) }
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

    if (showAddCustomerDialog) {
        AddOrEditCustomerScreen(
            existingCustomer = null,
            currentUserId = currentUser?.id.orEmpty(),
            currentUserRole = currentUser?.role,
            onCancel = { showAddCustomerDialog = false },
            onSaveCustomer = { cust ->
                scope.launch {
                    try {
                        repository.saveCustomer(cust, actorRole = currentUser?.role)
                        showAddCustomerDialog = false
                    } catch (e: Exception) {
                        android.widget.Toast.makeText(
                            context,
                            e.localizedMessage ?: "Failed to save customer",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        )
        return
    }

    if (showImportCustomersFlow) {
        ImportCustomersFlowScreen(
            existingCustomers = customers,
            currentUserId = currentUser?.id.orEmpty(),
            onClose = { showImportCustomersFlow = false },
            onImportCustomersBatch = { batch ->
                scope.launch {
                    batch.forEach { c ->
                        try {
                            repository.saveCustomer(c, actorRole = currentUser?.role)
                        } catch (_: Exception) {}
                    }
                }
            }
        )
        return
    }

    // Ensure selectedTab is valid when role cannot access Repayments tab
    val maxTabs = if (canAccessCollections) 3 else 2
    if (selectedTab >= maxTabs) {
        selectedTab = 0
    }

    val pagerState = rememberPagerState(
        initialPage = selectedTab.coerceIn(0, maxTabs - 1),
        pageCount = { maxTabs }
    )

    LaunchedEffect(pagerState.currentPage) {
        if (selectedTab != pagerState.currentPage) {
            selectedTab = pagerState.currentPage
        }
    }

    val activeTab = pagerState.currentPage.coerceIn(0, maxTabs - 1)
    var isCustomersFabExpanded by remember { mutableStateOf(true) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(FlatDarkBg)
        ) {
            // Unified Top-Level Tab Header (matches Home & Settings header rhythm)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Ledger", "खाता"),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 23.sp,
                            letterSpacing = (-0.3).sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = FlatTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${customers.size} ${if (customers.size == 1) tr("customer", "ग्राहक") else tr("customers", "ग्राहक")}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FlatTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { onNavigateToBills() }
                        .testTag("ledger_header_bills_btn"),
                    shape = RoundedCornerShape(50),
                    color = FlatDarkCard,
                    border = BorderStroke(1.dp, FlatDarkBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Receipt,
                            contentDescription = tr("All bills & audit", "सभी बिल और ऑडिट"),
                            tint = FlatTextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tr("Bills", "बिल"),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FlatTextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Header Tabs: Customers, Sales Ledger, and (for Admin/Manager) Repayments
            TabRow(
                selectedTabIndex = activeTab,
                containerColor = FlatDarkBg,
                contentColor = FlatTextPrimary,
                indicator = { tabPositions ->
                    if (activeTab < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[activeTab]),
                            color = LedgerBrandGreen,
                            height = 2.5.dp
                        )
                    }
                },
                divider = {
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(FlatDarkBorder))
                }
            ) {
                Tab(
                    selected = activeTab == 0,
                    onClick = {
                        selectedTab = 0
                        scope.launch { pagerState.animateScrollToPage(0) }
                    },
                    text = {
                        Text(
                            text = tr("Customers", "ग्राहक"),
                            fontWeight = if (activeTab == 0) FontWeight.Bold else FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = if (activeTab == 0) LedgerBrandGreen else FlatTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = {
                        selectedTab = 1
                        scope.launch { pagerState.animateScrollToPage(1) }
                    },
                    text = {
                        Text(
                            text = tr("Sales ledger", "बिक्री खाता"),
                            fontWeight = if (activeTab == 1) FontWeight.Bold else FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = if (activeTab == 1) LedgerBrandGreen else FlatTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                if (canAccessCollections) {
                    Tab(
                        selected = activeTab == 2,
                        onClick = {
                            selectedTab = 2
                            scope.launch { pagerState.animateScrollToPage(2) }
                        },
                        text = {
                            Text(
                                text = tr("Repayments", "वसूली"),
                                fontWeight = if (activeTab == 2) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = if (activeTab == 2) LedgerBrandGreen else FlatTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                beyondViewportPageCount = 1
            ) { page ->
                when (page) {
                    0 -> CustomersTab(
                        customers = customers,
                        canViewCustomerFull = canViewCustomerFull,
                        watchThreshold = watchThreshold,
                        criticalThreshold = criticalThreshold,
                        onCustomerClick = onCustomerClick,
                        onAddCustomer = { showAddCustomerDialog = true },
                        onImportCustomers = { showImportCustomersFlow = true },
                        onFabExpandedChange = { isCustomersFabExpanded = it }
                    )
                    1 -> SalesTab(
                        sales = sales,
                        products = products,
                        customers = customers,
                        editedSaleIds = remember(auditLogs) {
                            auditLogs.filter { it.actionType == "EDIT" }.map { it.saleId }.toSet()
                        },
                        canViewCustomerFull = canViewCustomerFull,
                        onInspectBill = { sale -> selectedSaleForInspector = sale },
                        onNewBill = onNavigateToNewBill,
                        onNavigateToBills = onNavigateToBills
                    )
                    2 -> if (canAccessCollections) {
                        PaymentsTab(
                            payments = payments,
                            customers = customers
                        )
                    }
                }
            }
        }

        // Floating pill CTA anchored bottom-right (collapses to compact "+" on scroll in Customers tab)
        if (activeTab == 0 || activeTab == 1 || (activeTab == 2 && canAccessCollections)) {
            val fabLabel = when (activeTab) {
                0 -> tr("Add customer", "ग्राहक जोड़ें")
                1 -> tr("New bill", "नया बिल")
                else -> tr("Record repayment", "वसूली दर्ज करें")
            }
            ExtendedFloatingActionButton(
                onClick = {
                    when (activeTab) {
                        0 -> showAddCustomerDialog = true
                        1 -> onNavigateToNewBill()
                        2 -> if (canAccessCollections) {
                            restoredCollectDraft = null
                            showRecordPaymentDialog = true
                        }
                    }
                },
                expanded = if (activeTab == 0) isCustomersFabExpanded else true,
                icon = {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = fabLabel
                    )
                },
                text = {
                    Text(
                        text = fabLabel,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                shape = RoundedCornerShape(50),
                containerColor = KwPrimary,
                contentColor = KwOnPrimary,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 4.dp,
                    pressedElevation = 6.dp
                ),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
                    .testTag("ledger_fab")
            )
        }

        val activeQrCollect = pendingQrCollect
        if (activeQrCollect != null) {
            com.example.ui.upi.ScanToPayQrScreen(
                subtitle = "Collect payment · ${activeQrCollect.customer.name}",
                amount = activeQrCollect.amount,
                accounts = savedUpiAccounts,
                initialAccountId = activeQrCollect.initialAccountId,
                defaultPayeeNameHint = settings?.shopName?.ifBlank { "KhataWise Store" } ?: "KhataWise Store",
                onSaveAccounts = { updatedAccounts, newDefaultId ->
                    com.example.upi.UpiDevicePrefs.setDefaultUpiAccountId(context, newDefaultId)
                    scope.launch {
                        repository.saveUpiAccounts(updatedAccounts)
                    }
                },
                onPaymentReceived = {
                    val item = activeQrCollect
                    pendingQrCollect = null
                    restoredCollectDraft = null
                    showRecordPaymentDialog = false
                    scope.launch {
                        repository.recordPayment(
                            customerId = item.customer.id,
                            amount = item.amount,
                            note = item.finalNote,
                            collectedByUserId = currentUser?.id ?: "",
                            actorRole = currentUser?.role,
                            customDateMillis = item.customDateMillis
                        )
                    }
                },
                onDismiss = {
                    restoredCollectDraft = activeQrCollect
                    pendingQrCollect = null
                }
            )
        }
    }

    if (showRecordPaymentDialog && canAccessCollections && pendingQrCollect == null) {
        val draft = restoredCollectDraft
        RecordPaymentDialog(
            customers = customers,
            currentUserId = currentUser?.id ?: "",
            overdueCustomerIds = overdueCustomerIds,
            savedUpiAccounts = savedUpiAccounts,
            defaultPayeeNameHint = settings?.shopName?.ifBlank { "KhataWise Store" } ?: "KhataWise Store",
            onSaveUpiAccounts = { updatedAccounts ->
                scope.launch {
                    repository.saveUpiAccounts(updatedAccounts)
                }
            },
            initialCustomer = draft?.customer,
            initialAmountInput = draft?.amountText,
            initialPayMode = if (draft != null) "UPI" else "CASH",
            initialNoteInput = draft?.noteText ?: "",
            initialCustomDateMillis = draft?.customDateMillis,
            onOpenScanToPayQr = { customer, amount, amountText, initialAccountId, noteText, finalNote, customDateMillis ->
                pendingQrCollect = PendingLedgerQrCollect(
                    customer = customer,
                    amount = amount,
                    amountText = amountText,
                    initialAccountId = initialAccountId,
                    noteText = noteText,
                    finalNote = finalNote,
                    customDateMillis = customDateMillis
                )
            },
            onDismiss = {
                restoredCollectDraft = null
                showRecordPaymentDialog = false
            },
            onPaymentRecorded = { custId, amt, note, customDateMillis ->
                scope.launch {
                    repository.recordPayment(
                        customerId = custId,
                        amount = amt,
                        note = note,
                        collectedByUserId = currentUser?.id ?: "",
                        actorRole = currentUser?.role,
                        customDateMillis = customDateMillis
                    )
                    restoredCollectDraft = null
                    showRecordPaymentDialog = false
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CustomersTab(
    customers: List<Customer>,
    canViewCustomerFull: Boolean = true,
    watchThreshold: BigDecimal,
    criticalThreshold: BigDecimal,
    onCustomerClick: (String) -> Unit,
    onAddCustomer: () -> Unit = {},
    onImportCustomers: () -> Unit = {},
    onFabExpandedChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var searchQuery by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf(CustomerFilterTab.ALL) }
    var sortByUdhariDesc by remember { mutableStateOf(true) }
    // Only hide Total outstanding Amount, never hide per-customer amount
    var hideTotalUdhari by remember { mutableStateOf(true) }

    val isFabExpanded by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 40
        }
    }
    LaunchedEffect(isFabExpanded) {
        onFabExpandedChange(isFabExpanded)
    }

    val todayStartHero = remember { com.example.util.ShopAnalytics.getStartOfTodayMillis(System.currentTimeMillis()) }

    val filteredCustomers = remember(
        customers,
        searchQuery,
        filterTab,
        sortByUdhariDesc,
        canViewCustomerFull,
        criticalThreshold,
        todayStartHero
    ) {
        customers
            .filter { c ->
                val matchesSearch = c.name.contains(searchQuery, ignoreCase = true) ||
                    c.fatherName.contains(searchQuery, ignoreCase = true) ||
                    c.village.contains(searchQuery, ignoreCase = true) ||
                    c.phone.contains(searchQuery, ignoreCase = true)
                val matchesFilter = when (filterTab) {
                    CustomerFilterTab.ALL -> true
                    CustomerFilterTab.UDHARI_ONLY -> c.totalUdhari > BigDecimal.ZERO
                    CustomerFilterTab.OVERDUE -> isCustomerOverdueForLedger(c, criticalThreshold, todayStartHero)
                    CustomerFilterTab.SETTLED -> c.totalUdhari <= BigDecimal.ZERO
                }
                matchesSearch && matchesFilter
            }
            .sortedWith(
                if (sortByUdhariDesc && canViewCustomerFull) {
                    compareByDescending<Customer> { it.totalUdhari }
                        .thenBy { it.name.lowercase() }
                } else {
                    compareBy { it.name.lowercase() }
                }
            )
    }

    val totalOutstandingUdhari = remember(customers) {
        customers.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.totalUdhari) }
    }
    val dueAccountsCount = remember(customers) {
        customers.count { it.totalUdhari > BigDecimal.ZERO }
    }
    val overdueAccountsCount = remember(customers, criticalThreshold, todayStartHero) {
        customers.count { c -> isCustomerOverdueForLedger(c, criticalThreshold, todayStartHero) }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Total market udhari Hero Card scrolls naturally with the list to reclaim vertical space
        if (canViewCustomerFull) {
            item(key = "hero_summary") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { hideTotalUdhari = !hideTotalUdhari }
                        .testTag("toggle_total_udhari_button"),
                    shape = RoundedCornerShape(18.dp),
                    color = FlatDarkCard,
                    border = BorderStroke(1.dp, FlatDarkBorder)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Thin 2px wheat gold line along the top, fading at both ends
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            KwGoldLine,
                                            KwGoldLine,
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = tr("Total market udhari", "कुल बाज़ार उधारी"),
                                    fontSize = 13.sp,
                                    color = FlatTextSecondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (hideTotalUdhari) "₹ ••••" else CurrencyUtils.formatInr(totalOutstandingUdhari),
                                        style = MaterialTheme.typography.headlineLarge.copy(
                                            fontSize = 28.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.5).sp,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = FlatTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("total_market_udhari_text")
                                    )
                                    Icon(
                                        imageVector = if (hideTotalUdhari) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                        contentDescription = if (hideTotalUdhari) {
                                            tr("Show total udhari", "कुल उधारी दिखाएं")
                                        } else {
                                            tr("Hide total udhari", "कुल उधारी छिपाएं")
                                        },
                                        tint = FlatTextMuted,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                com.example.ui.components.KwStatusPill(
                                    state = com.example.ui.components.KwMoneyState.HAS_UDHARI,
                                    label = "$dueAccountsCount ${tr("accounts due", "खाते बाकी")}",
                                    selected = filterTab == CustomerFilterTab.UDHARI_ONLY,
                                    onClick = {
                                        filterTab = if (filterTab == CustomerFilterTab.UDHARI_ONLY) {
                                            CustomerFilterTab.ALL
                                        } else {
                                            CustomerFilterTab.UDHARI_ONLY
                                        }
                                    },
                                    modifier = Modifier.testTag("summary_due_filter_pill")
                                )
                                if (overdueAccountsCount > 0) {
                                    com.example.ui.components.KwStatusPill(
                                        state = com.example.ui.components.KwMoneyState.OVERDUE,
                                        label = "$overdueAccountsCount ${tr("overdue", "बकाया")}",
                                        selected = filterTab == CustomerFilterTab.OVERDUE,
                                        onClick = {
                                            filterTab = if (filterTab == CustomerFilterTab.OVERDUE) {
                                                CustomerFilterTab.ALL
                                            } else {
                                                CustomerFilterTab.OVERDUE
                                            }
                                        },
                                        modifier = Modifier.testTag("summary_overdue_filter_pill")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sticky compact search bar & filter chips once summary card scrolls away
        stickyHeader(key = "search_and_filters") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(FlatDarkBg)
                    .padding(top = 2.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = tr("Search name, village, phone...", "नाम, गाँव, फ़ोन खोजें..."),
                            color = FlatTextMuted,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = FlatTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = tr("Clear search", "सर्च साफ़ करें"),
                                    tint = FlatTextSecondary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = KwRaised,
                        unfocusedContainerColor = KwRaised,
                        focusedBorderColor = KwPrimary,
                        unfocusedBorderColor = FlatDarkBorder,
                        focusedTextColor = FlatTextPrimary,
                        unfocusedTextColor = FlatTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("customer_search_input"),
                    shape = RoundedCornerShape(14.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.example.ui.components.KwFilterChip(
                            label = tr("All", "सभी"),
                            selected = filterTab == CustomerFilterTab.ALL,
                            onClick = { filterTab = CustomerFilterTab.ALL }
                        )

                        val isUdhariOnly = filterTab == CustomerFilterTab.UDHARI_ONLY
                        com.example.ui.components.KwFilterChip(
                            label = tr("Udhari", "उधारी"),
                            selected = isUdhariOnly,
                            onClick = {
                                filterTab = if (isUdhariOnly) CustomerFilterTab.ALL else CustomerFilterTab.UDHARI_ONLY
                            },
                            modifier = Modifier.testTag("filter_udhari_checkbox")
                        )

                        val isOverdueOnly = filterTab == CustomerFilterTab.OVERDUE
                        com.example.ui.components.KwFilterChip(
                            label = if (overdueAccountsCount > 0) {
                                "${tr("Overdue", "बकाया")} ($overdueAccountsCount)"
                            } else {
                                tr("Overdue", "बकाया")
                            },
                            selected = isOverdueOnly,
                            onClick = {
                                filterTab = if (isOverdueOnly) CustomerFilterTab.ALL else CustomerFilterTab.OVERDUE
                            },
                            modifier = Modifier.testTag("filter_overdue_chip")
                        )

                        val isSettledOnly = filterTab == CustomerFilterTab.SETTLED
                        com.example.ui.components.KwFilterChip(
                            label = tr("Settled", "चुकता"),
                            selected = isSettledOnly,
                            onClick = {
                                filterTab = if (isSettledOnly) CustomerFilterTab.ALL else CustomerFilterTab.SETTLED
                            },
                            modifier = Modifier.testTag("filter_settled_chip")
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            onClick = { sortByUdhariDesc = !sortByUdhariDesc },
                            shape = RoundedCornerShape(50),
                            color = KwRaised,
                            border = BorderStroke(1.dp, FlatDarkBorder),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("customer_sort_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapVert,
                                    contentDescription = null,
                                    tint = FlatTextPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = tr("Sort", "क्रम"),
                                    fontSize = 12.5.sp,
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
            }
        }

        if (filteredCustomers.isEmpty()) {
            item(key = "empty_state") {
                if (searchQuery.isNotBlank()) {
                    com.example.ui.components.NoSearchResultsStateCard(
                        query = searchQuery,
                        onClearSearch = { searchQuery = "" }
                    )
                } else if (filterTab != CustomerFilterTab.ALL) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = FlatDarkCard,
                        border = BorderStroke(1.dp, FlatDarkBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = tr("No customers match this filter", "इस फ़िल्टर में कोई ग्राहक नहीं है"),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                color = FlatTextPrimary
                            )
                            TextButton(onClick = { filterTab = CustomerFilterTab.ALL }) {
                                Text(
                                    text = tr("Show all customers", "सभी ग्राहक दिखाएं"),
                                    color = KwPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else {
                    com.example.ui.components.EmptyCustomersStateCard(
                        onAddCustomer = onAddCustomer,
                        onImportContacts = onImportCustomers
                    )
                }
            }
        } else {
            items(filteredCustomers, key = { it.id }) { customer ->
                CustomerCardItem(
                    customer = customer,
                    canViewCustomerFull = canViewCustomerFull,
                    watchThreshold = watchThreshold,
                    criticalThreshold = criticalThreshold,
                    onClick = { onCustomerClick(customer.id) },
                    onCallClick = {
                        if (customer.phone.isNotBlank()) {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${customer.phone}"))
                            safeStartActivity(context, intent, "No phone app available")
                        }
                    }
                )
            }
        }
    }
}

private fun customerInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "?"
    }
}

@Composable
fun CustomerCardItem(
    customer: Customer,
    canViewCustomerFull: Boolean = true,
    watchThreshold: BigDecimal,
    criticalThreshold: BigDecimal,
    onClick: () -> Unit,
    onCallClick: () -> Unit
) {
    val statusChip = remember(customer) { getCustomerStatusChip(customer) }
    val displayName = remember(customer.name) { com.example.ui.components.normalizeDisplayName(customer.name) }
    val initials = remember(displayName) { customerInitials(displayName) }
    val isDarkTheme = MaterialTheme.colorScheme.background.red < 0.5f
    val (avatarBg, avatarFg) = remember(displayName, isDarkTheme) {
        com.example.ui.components.customerAvatarColors(displayName, isDarkTheme)
    }

    val isSettledState = customer.totalUdhari <= BigDecimal.ZERO
    val todayStart = remember { com.example.util.ShopAnalytics.getStartOfTodayMillis(System.currentTimeMillis()) }
    val diffDaysFromPromise = remember(customer.promiseDate, todayStart) {
        customer.promiseDate?.let { promiseDate ->
            com.example.util.ShopAnalytics.calendarDaysBetween(promiseDate, todayStart)
        }
    }
    val isOverdueState = !isSettledState && (
        (diffDaysFromPromise != null && diffDaysFromPromise > 0) ||
            statusChip == CustomerStatusChip.OVER_LIMIT ||
            customer.totalUdhari >= criticalThreshold
        )

    val isHindi = com.example.util.LocalAppLanguage.current == "hi"
    val badgeText = remember(isSettledState, diffDaysFromPromise, statusChip, customer.totalUdhari, criticalThreshold, isHindi) {
        formatCompactLedgerBadge(
            isSettled = isSettledState,
            diffDaysFromPromise = diffDaysFromPromise,
            isOverLimit = statusChip == CustomerStatusChip.OVER_LIMIT,
            isCritical = customer.totalUdhari >= criticalThreshold,
            isHindi = isHindi
        )
    }

    val moneyState = when {
        isSettledState -> com.example.ui.components.KwMoneyState.CLEAR
        isOverdueState -> com.example.ui.components.KwMoneyState.OVERDUE
        else -> com.example.ui.components.KwMoneyState.HAS_UDHARI
    }
    val amountColor = com.example.ui.components.kwAmountColorForState(moneyState)
    val subText = remember(customer.fatherName, customer.village, customer.phone) {
        com.example.ui.components.formatCustomerSubLine(
            fatherName = customer.fatherName,
            village = customer.village,
            phone = customer.phone
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 72.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("customer_item_${customer.id}"),
        shape = RoundedCornerShape(16.dp),
        color = FlatDarkCard,
        border = BorderStroke(1.dp, FlatDarkBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Deterministic soft-tinted 44dp avatar circle
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(avatarBg)
                    .border(1.dp, avatarFg.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = avatarFg
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Two width-aligned rows:
            // Row 1: Customer Name (full flex width) + Balance right-aligned on same baseline
            // Row 2: Relation · Village (flex width) + Compact status pill right-aligned
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FlatTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .alignByBaseline()
                    )

                    if (canViewCustomerFull) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (customer.totalUdhari <= BigDecimal.ZERO) {
                                "₹0"
                            } else {
                                CurrencyUtils.formatInr(customer.totalUdhari)
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = amountColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.alignByBaseline()
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (subText.isNotEmpty()) {
                        Text(
                            text = subText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            ),
                            color = FlatTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    com.example.ui.components.KwStatusPill(
                        state = moneyState,
                        label = if (!canViewCustomerFull) {
                            tr(statusChip.labelEn, statusChip.labelHi)
                        } else {
                            badgeText
                        },
                        compact = true
                    )
                }
            }
        }
    }
}

private enum class SalesFilterType {
    ALL,
    UDHARI,
    PAID
}

private enum class RepaymentFilterType {
    ALL,
    CASH,
    UPI
}

private fun formatSectionDateHeader(timestamp: Long): String {
    val calNow = java.util.Calendar.getInstance()
    val todayYear = calNow.get(java.util.Calendar.YEAR)
    val todayDay = calNow.get(java.util.Calendar.DAY_OF_YEAR)

    val calTarget = java.util.Calendar.getInstance().apply { timeInMillis = timestamp }
    val targetYear = calTarget.get(java.util.Calendar.YEAR)
    val targetDay = calTarget.get(java.util.Calendar.DAY_OF_YEAR)

    return when {
        todayYear == targetYear && todayDay == targetDay -> "TODAY"
        todayYear == targetYear && todayDay - targetDay == 1 -> "YESTERDAY"
        else -> SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(timestamp)).uppercase(Locale.getDefault())
    }
}

@Composable
fun SalesTab(
    sales: List<SaleEntry>,
    products: List<Product>,
    customers: List<Customer>,
    editedSaleIds: Set<String> = emptySet(),
    canViewCustomerFull: Boolean = true,
    onInspectBill: (SaleEntry) -> Unit = {},
    onNewBill: () -> Unit = {},
    onNavigateToBills: () -> Unit = {}
) {
    UnifiedBillsContent(
        sales = sales,
        customers = customers,
        products = products,
        editedSaleIds = editedSaleIds,
        onInspectBill = onInspectBill,
        onEmptyNewBill = onNewBill,
        onOpenAllBills = onNavigateToBills,
        enablePagerSwipe = false,
        bottomContentPadding = 96.dp,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
fun PaymentsTab(
    payments: List<PaymentEntry>,
    customers: List<Customer>
) {
    var selectedFilter by remember { mutableStateOf(RepaymentFilterType.ALL) }
    val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val customerMap = remember(customers) { customers.associateBy { it.id } }

    val activePayments = remember(payments) {
        payments.filter { !it.isDeleted }.sortedByDescending { it.date }
    }

    val (todayTotal, todayCount, monthTotal, monthCount) = remember(activePayments) {
        val calNow = java.util.Calendar.getInstance()
        val curYear = calNow.get(java.util.Calendar.YEAR)
        val curMonth = calNow.get(java.util.Calendar.MONTH)
        val curDay = calNow.get(java.util.Calendar.DAY_OF_YEAR)

        var tTotal = BigDecimal.ZERO
        var tCount = 0
        var mTotal = BigDecimal.ZERO
        var mCount = 0

        val cal = java.util.Calendar.getInstance()
        activePayments.forEach { pay ->
            cal.timeInMillis = pay.date
            val y = cal.get(java.util.Calendar.YEAR)
            val m = cal.get(java.util.Calendar.MONTH)
            val d = cal.get(java.util.Calendar.DAY_OF_YEAR)
            if (y == curYear && m == curMonth) {
                mTotal = mTotal.add(pay.amount)
                mCount++
                if (d == curDay) {
                    tTotal = tTotal.add(pay.amount)
                    tCount++
                }
            }
        }
        listOf(tTotal to tCount, mTotal to mCount).let {
            Quadruple(tTotal, tCount, mTotal, mCount)
        }
    }

    val filteredPayments = remember(activePayments, selectedFilter) {
        activePayments.filter { pay ->
            val modeUpper = pay.paymentMode.trim().uppercase()
            val isUpi = when {
                modeUpper.contains("UPI") || modeUpper.contains("ONLINE") || modeUpper.contains("BANK") ||
                    modeUpper.contains("GPAY") || modeUpper.contains("PHONEPE") || modeUpper.contains("PAYTM") -> true
                modeUpper == "CASH" -> false
                else -> pay.note.contains("upi", ignoreCase = true) ||
                    pay.note.contains("gpay", ignoreCase = true) ||
                    pay.note.contains("phonepe", ignoreCase = true) ||
                    pay.note.contains("paytm", ignoreCase = true) ||
                    pay.note.contains("online", ignoreCase = true) ||
                    pay.note.contains("bank", ignoreCase = true)
            }
            when (selectedFilter) {
                RepaymentFilterType.ALL -> true
                RepaymentFilterType.CASH -> !isUpi
                RepaymentFilterType.UPI -> isUpi
            }
        }
    }

    val groupedPayments = remember(filteredPayments) {
        filteredPayments.groupBy { formatSectionDateHeader(it.date) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Summary Card: RECEIVED TODAY | THIS MONTH
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 6.dp),
            shape = RoundedCornerShape(18.dp),
            color = FlatDarkCard,
            border = BorderStroke(1.dp, FlatDarkBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("RECEIVED TODAY", "आज प्राप्त"),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = FlatTextSecondary,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = CurrencyUtils.formatInr(todayTotal),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = LedgerBrandGreen,
                        modifier = Modifier.testTag("repayments_received_today_text")
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$todayCount ${if (todayCount == 1) tr("payment", "भुगतान") else tr("payments", "भुगतान")}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FlatTextSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(48.dp)
                        .background(FlatDarkBorder)
                )

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("THIS MONTH", "इस महीने"),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = FlatTextSecondary,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = CurrencyUtils.formatInr(monthTotal),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = LedgerBrandGreen,
                        modifier = Modifier.testTag("repayments_this_month_text")
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$monthCount ${if (monthCount == 1) tr("payment", "भुगतान") else tr("payments", "भुगतान")}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FlatTextSecondary
                    )
                }
            }
        }

        // Filter Pills: All | Cash | UPI
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val filterOptions = listOf(
                RepaymentFilterType.ALL to tr("All", "सभी"),
                RepaymentFilterType.CASH to tr("Cash", "नकद"),
                RepaymentFilterType.UPI to tr("UPI", "यूपीआई")
            )
            filterOptions.forEach { (type, label) ->
                val isSelected = selectedFilter == type
                val chipBg by animateColorAsState(
                    targetValue = if (isSelected) LedgerBrandGreen else FlatDarkCard,
                    animationSpec = tween(durationMillis = 150),
                    label = "repayFilterBg_${type.name}"
                )
                val chipFg by animateColorAsState(
                    targetValue = if (isSelected) Color.White else FlatTextPrimary,
                    animationSpec = tween(durationMillis = 150),
                    label = "repayFilterFg_${type.name}"
                )
                Surface(
                    onClick = { selectedFilter = type },
                    shape = RoundedCornerShape(50),
                    color = chipBg,
                    border = if (isSelected) null else BorderStroke(1.dp, FlatDarkBorder),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 36.dp)
                        .testTag("repayments_filter_${type.name.lowercase()}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = chipFg
                        )
                    }
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (filteredPayments.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(tr("No repayments recorded yet", "अभी कोई वसूली दर्ज नहीं है"), color = FlatTextMuted)
                    }
                }
            } else {
                groupedPayments.forEach { (sectionHeader, sectionPayments) ->
                    item(key = "pay_header_$sectionHeader") {
                        Text(
                            text = sectionHeader,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextSecondary,
                            letterSpacing = 0.6.dp.value.sp,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 2.dp)
                        )
                    }
                    items(sectionPayments, key = { it.id }) { pay ->
                        val cust = customerMap[pay.customerId]
                        val custName = cust?.name ?: tr("Customer", "ग्राहक")
                        val initials = remember(custName) { customerInitials(custName) }
                        val modeUpper = pay.paymentMode.trim().uppercase()
                        val modeLabel = when {
                            modeUpper.contains("BANK") -> "Bank"
                            modeUpper.contains("UPI") || modeUpper.contains("ONLINE") ||
                                modeUpper.contains("GPAY") || modeUpper.contains("PHONEPE") || modeUpper.contains("PAYTM") -> "UPI"
                            modeUpper == "CASH" -> "Cash"
                            pay.note.contains("bank", ignoreCase = true) -> "Bank"
                            pay.note.contains("upi", ignoreCase = true) ||
                                pay.note.contains("gpay", ignoreCase = true) ||
                                pay.note.contains("phonepe", ignoreCase = true) ||
                                pay.note.contains("paytm", ignoreCase = true) ||
                                pay.note.contains("online", ignoreCase = true) -> "UPI"
                            else -> "Cash"
                        }
                        val currentBalance = cust?.totalUdhari ?: BigDecimal.ZERO

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("repayment_item_${pay.id}"),
                            shape = RoundedCornerShape(18.dp),
                            color = FlatDarkCard,
                            border = BorderStroke(1.dp, FlatDarkBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Left: 44.dp Circular Initials Avatar
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(LedgerAvatarBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = initials,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.5.sp,
                                        color = LedgerAvatarText
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                // Middle: Customer Name + "Cash · 10:42 AM"
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = custName,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FlatTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "$modeLabel · ${timeFormat.format(Date(pay.date))}",
                                        fontSize = 13.sp,
                                        color = FlatTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                // Right: +₹1,000 + Unhidden Balance or Concentric Cleared pill (NO hidden amounts!)
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "+${CurrencyUtils.formatInr(pay.amount)}",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = LedgerBrandGreen
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    if (currentBalance <= BigDecimal.ZERO) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = LedgerMintBg
                                        ) {
                                            Text(
                                                text = tr("Cleared", "क्लियर"),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = LedgerBrandGreen,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "${tr("Balance", "बाक़ी")} ${CurrencyUtils.formatInr(currentBalance)}",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = FlatTextSecondary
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
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private data class PendingLedgerQrCollect(
    val customer: Customer,
    val amount: BigDecimal,
    val amountText: String,
    val initialAccountId: String?,
    val noteText: String,
    val finalNote: String,
    val customDateMillis: Long?
)

@Composable
fun RecordPaymentDialog(
    customers: List<Customer>,
    currentUserId: String,
    overdueCustomerIds: Set<String> = emptySet(),
    savedUpiAccounts: List<com.example.upi.SavedUpiAccount> = emptyList(),
    defaultPayeeNameHint: String = "KhataWise Store",
    onSaveUpiAccounts: ((List<com.example.upi.SavedUpiAccount>) -> Unit)? = null,
    initialCustomer: Customer? = null,
    initialAmountInput: String? = null,
    initialPayMode: String = "CASH",
    initialNoteInput: String = "",
    initialCustomDateMillis: Long? = null,
    onOpenScanToPayQr: ((customer: Customer, amount: BigDecimal, amountText: String, initialAccountId: String?, noteText: String, finalNote: String, customDateMillis: Long?) -> Unit)? = null,
    onDismiss: () -> Unit,
    onPaymentRecorded: (customerId: String, amount: BigDecimal, note: String, customDateMillis: Long?) -> Unit
) {
    UnifiedRecordPaymentDialog(
        customers = customers,
        initialCustomer = initialCustomer ?: if (customers.size == 1) customers.first() else null,
        allowCustomerChange = customers.size != 1,
        overdueCustomerIds = overdueCustomerIds,
        savedUpiAccounts = savedUpiAccounts,
        defaultPayeeNameHint = defaultPayeeNameHint,
        onSaveUpiAccounts = onSaveUpiAccounts,
        initialAmountInput = initialAmountInput,
        initialPayMode = initialPayMode,
        initialNoteInput = initialNoteInput,
        initialCustomDateMillis = initialCustomDateMillis,
        onOpenScanToPayQr = onOpenScanToPayQr,
        onDismiss = onDismiss,
        onConfirmPayment = { customer, amount, note, customDateMillis ->
            onPaymentRecorded(customer.id, amount, note, customDateMillis)
        }
    )
}
