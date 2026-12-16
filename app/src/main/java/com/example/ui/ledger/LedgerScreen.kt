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
    onNavigateToBills: () -> Unit = {},
    initialTabRequest: Int? = null,
    onConsumeInitialTabRequest: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(initialTabRequest ?: 0) }

    val customers by repository.allCustomers.collectAsState(initial = emptyList())
    val sales by repository.allSales.collectAsState(initial = emptyList())
    val payments by repository.allPayments.collectAsState(initial = emptyList())
    val products by repository.allProducts.collectAsState(initial = emptyList())
    val auditLogs by repository.allBillAuditLogs.collectAsState(initial = emptyList())
    val settings by repository.settingsFlow.collectAsState(initial = null)

    val canViewCustomerFull = can(currentUser?.role, Permission.VIEW_CUSTOMER_FULL)
    val canAccessCollections = can(currentUser?.role, Permission.ACCESS_COLLECTIONS)
    val canAddCustomer = can(currentUser?.role, Permission.ADD_CUSTOMER)
    val activeCustomersCount = remember(customers) { customers.count { !it.isDeleted } }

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

    LaunchedEffect(initialTabRequest, maxTabs) {
        val requested = initialTabRequest
        if (requested != null) {
            val target = requested.coerceIn(0, maxTabs - 1)
            selectedTab = target
            pagerState.scrollToPage(target)
            onConsumeInitialTabRequest()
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
                        text = "$activeCustomersCount ${if (activeCustomersCount == 1) tr("customer", "ग्राहक") else tr("customers", "ग्राहक")}",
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
                        sales = sales,
                        canAddCustomer = canAddCustomer,
                        onCustomerClick = onCustomerClick,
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
        if ((activeTab == 0 && canAddCustomer) || activeTab == 1 || (activeTab == 2 && canAccessCollections)) {
            val fabLabel = when (activeTab) {
                0 -> tr("Add customer", "ग्राहक जोड़ें")
                1 -> tr("New bill", "नया बिल")
                else -> tr("Record repayment", "वसूली दर्ज करें")
            }
            ExtendedFloatingActionButton(
                onClick = {
                    when (activeTab) {
                        0 -> if (canAddCustomer) showAddCustomerDialog = true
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

@Composable
fun CustomersTab(
    customers: List<Customer>,
    sales: List<SaleEntry> = emptyList(),
    canAddCustomer: Boolean = true,
    onCustomerClick: (String) -> Unit,
    onImportCustomers: () -> Unit = {},
    onFabExpandedChange: (Boolean) -> Unit = {}
) {
    ContactsDirectoryContent(
        allCustomers = customers,
        allSales = sales,
        canAddCustomer = canAddCustomer,
        onCustomerClick = onCustomerClick,
        onImportCustomers = onImportCustomers,
        searchTestTag = "customer_search_input",
        listTestTag = "contacts_directory_list",
        listBottomPadding = 96.dp,
        alphaRailBottomPadding = 84.dp,
        onFabExpandedChange = onFabExpandedChange,
        modifier = Modifier
            .fillMaxSize()
            .background(FlatDarkBg)
            .padding(top = 12.dp)
    )
}

private fun customerInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "?"
    }
}

internal data class CustomerCardTextLines(
    val fullName: String,
    val relationLine: String,
    val addressLine: String
)

internal fun buildCustomerCardTextLines(customer: Customer): CustomerCardTextLines =
    CustomerCardTextLines(
        fullName = com.example.ui.components.normalizeDisplayName(customer.name),
        relationLine = com.example.ui.components.formatRelationName(customer.fatherName),
        addressLine = com.example.ui.components.normalizeDisplayName(customer.village)
    )

internal fun customerStatusIconLabel(
    state: com.example.ui.components.KwMoneyState,
    isHindi: Boolean
): String = when (state) {
    com.example.ui.components.KwMoneyState.OVERDUE -> if (isHindi) "बकाया" else "Overdue"
    com.example.ui.components.KwMoneyState.HAS_UDHARI -> if (isHindi) "उधारी बाकी" else "Due"
    com.example.ui.components.KwMoneyState.CLEAR -> if (isHindi) "चुकता" else "Clear"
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
    val lines = remember(customer.name, customer.fatherName, customer.village) {
        buildCustomerCardTextLines(customer)
    }
    val initials = remember(lines.fullName) { customerInitials(lines.fullName) }
    val isDarkTheme = MaterialTheme.colorScheme.background.red < 0.5f
    val avatarBg = if (isDarkTheme) Color(0xFF1E2D26) else Color(0xFFE3F0E8)
    val avatarFg = if (isDarkTheme) Color(0xFF7FD1A6) else Color(0xFF1F6A4A)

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

    val moneyState = when {
        isSettledState -> com.example.ui.components.KwMoneyState.CLEAR
        isOverdueState -> com.example.ui.components.KwMoneyState.OVERDUE
        else -> com.example.ui.components.KwMoneyState.HAS_UDHARI
    }
    val amountColor = com.example.ui.components.kwAmountColorForState(moneyState)
    val isHindi = com.example.util.LocalAppLanguage.current == "hi"

    val (statusIcon, statusTint, statusTag) = when (moneyState) {
        com.example.ui.components.KwMoneyState.OVERDUE -> Triple(
            Icons.Default.Warning,
            KwOverdue,
            "customer_status_icon_overdue"
        )
        com.example.ui.components.KwMoneyState.HAS_UDHARI -> Triple(
            Icons.Default.Schedule,
            KwUdhari,
            "customer_status_icon_due"
        )
        com.example.ui.components.KwMoneyState.CLEAR -> Triple(
            Icons.Default.CheckCircle,
            KwClear,
            "customer_status_icon_clear"
        )
    }
    val statusContentDescription = remember(moneyState, isHindi) {
        customerStatusIconLabel(moneyState, isHindi)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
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
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: 38dp initials circle in the same soft green for everyone
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(avatarBg)
                    .border(1.dp, avatarFg.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = avatarFg
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Middle + Right:
            // Line 1: Full Name (wraps up to 2 lines) | Status Icon + ₹ Amount on one line, level with name
            // Line 2: S/o / W/o / D/o / C/o (only if present)
            // Line 3: Address / Village (only if present)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = lines.fullName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.5.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FlatTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 1.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = statusContentDescription,
                            tint = statusTint,
                            modifier = Modifier
                                .size(16.dp)
                                .testTag(statusTag)
                        )
                        if (canViewCustomerFull) {
                            Text(
                                text = if (customer.totalUdhari <= BigDecimal.ZERO) {
                                    "₹0"
                                } else {
                                    CurrencyUtils.formatInr(customer.totalUdhari)
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.5.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = amountColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                if (lines.relationLine.isNotEmpty()) {
                    Text(
                        text = lines.relationLine,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp
                        ),
                        color = FlatTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (lines.addressLine.isNotEmpty()) {
                    Text(
                        text = lines.addressLine,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp
                        ),
                        color = FlatTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
        // Filter Pills: All | Cash | UPI (Received Today / This Month card merged into Collections)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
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
