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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
    CLEAR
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

    val watchThreshold = settings?.watchThreshold ?: BigDecimal("2000")
    val criticalThreshold = settings?.criticalThreshold ?: BigDecimal("5000")

    var showAddCustomerDialog by remember { mutableStateOf(false) }
    var showImportCustomersFlow by remember { mutableStateOf(false) }
    var showRecordPaymentDialog by remember { mutableStateOf(false) }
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
                    repository.saveCustomer(cust, actorRole = currentUser?.role)
                    showAddCustomerDialog = false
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

    val dueCustomersCount = remember(customers) {
        customers.count { !it.isDeleted && it.totalUdhari > BigDecimal.ZERO }
    }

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
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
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
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${customers.size} ${tr("customers", "ग्राहक")} · $dueCustomersCount ${tr("due", "बाकी")}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FlatTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .clickable { onNavigateToBills() }
                        .testTag("ledger_header_bills_btn"),
                    shape = CircleShape,
                    color = FlatDarkCard,
                    border = BorderStroke(1.dp, FlatDarkBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Receipt,
                            contentDescription = tr("All bills & audit", "सभी बिल और ऑडिट"),
                            tint = FlatTextPrimary,
                            modifier = Modifier.size(19.dp)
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = tr("Customers", "ग्राहक"),
                                fontWeight = if (activeTab == 0) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = if (activeTab == 0) LedgerBrandGreen else FlatTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = FlatDarkInput
                            ) {
                                Text(
                                    text = customers.size.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = FlatTextPrimary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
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
                        onImportCustomers = { showImportCustomersFlow = true }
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
            // Pinned bottom action bar above nav bar (Guidelines §10: don't float buttons over list content)
            if (activeTab == 0 || activeTab == 1 || (activeTab == 2 && canAccessCollections)) {
                HorizontalDivider(color = FlatDarkBorder, thickness = 1.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(FlatDarkBg)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Button(
                        onClick = {
                            when (activeTab) {
                                0 -> showAddCustomerDialog = true
                                1 -> onNavigateToNewBill()
                                2 -> if (canAccessCollections) showRecordPaymentDialog = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("ledger_fab"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KwPrimary,
                            contentColor = KwOnPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = when (activeTab) {
                                0 -> "Add Customer"
                                1 -> "New Bill"
                                else -> "Record Repayment"
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when (activeTab) {
                                0 -> tr("Add customer", "ग्राहक जोड़ें")
                                1 -> tr("New bill", "नया बिल")
                                else -> tr("Record repayment", "वसूली दर्ज करें")
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showRecordPaymentDialog && canAccessCollections) {
        RecordPaymentDialog(
            customers = customers,
            currentUserId = currentUser?.id ?: "",
            onDismiss = { showRecordPaymentDialog = false },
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
                    showRecordPaymentDialog = false
                }
            }
        )
    }
}

@Composable
fun CustomersTab(
    customers: List<Customer>,
    canViewCustomerFull: Boolean = true,
    watchThreshold: BigDecimal,
    criticalThreshold: BigDecimal,
    onCustomerClick: (String) -> Unit,
    onAddCustomer: () -> Unit = {},
    onImportCustomers: () -> Unit = {}
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf(CustomerFilterTab.ALL) }
    var sortByUdhariDesc by remember { mutableStateOf(true) }
    // Only hide Total outstanding Amount, never hide per-customer amount
    var hideTotalUdhari by remember { mutableStateOf(true) }

    val filteredCustomers = remember(customers, searchQuery, filterTab, sortByUdhariDesc, canViewCustomerFull) {
        customers
            .filter { c ->
                val matchesSearch = c.name.contains(searchQuery, ignoreCase = true) ||
                        c.village.contains(searchQuery, ignoreCase = true) ||
                        c.phone.contains(searchQuery, ignoreCase = true)
                val matchesFilter = when (filterTab) {
                    CustomerFilterTab.ALL -> true
                    CustomerFilterTab.UDHARI_ONLY -> c.totalUdhari > BigDecimal.ZERO
                    CustomerFilterTab.CLEAR -> c.totalUdhari <= BigDecimal.ZERO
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

    Column(modifier = Modifier.fillMaxSize()) {
        // Total market udhari Hero Card (Guidelines §4 & §6: 2px wheat gold top hairline, normal hero text color)
        if (canViewCustomerFull) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 6.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { hideTotalUdhari = !hideTotalUdhari }
                    .testTag("toggle_total_udhari_button"),
                shape = RoundedCornerShape(18.dp),
                color = FlatDarkCard,
                border = BorderStroke(1.dp, FlatDarkBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Thin 2px wheat gold accent line across top of Total market udhari hero card (§6 #2)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(KwGoldLine)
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
                            Text(
                                text = if (hideTotalUdhari) "₹ ••••" else CurrencyUtils.formatInr(totalOutstandingUdhari),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = FlatTextPrimary,
                                modifier = Modifier.testTag("total_market_udhari_text")
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = KwUdhariPillBg,
                            border = BorderStroke(1.dp, KwUdhariPillBorder)
                        ) {
                            Text(
                                text = "$dueAccountsCount ${tr("accounts due", "खाते बाकी")}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = KwUdhari,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Search Input (Raised surface with Secondary text placeholder per Guidelines §7 Known Limits)
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = tr("Search name, village, phone...", "नाम, गाँव, फ़ोन खोजें..."),
                    color = FlatTextSecondary,
                    fontSize = 14.5.sp
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = FlatTextSecondary
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = tr("Clear search", "सर्च साफ़ करें"), tint = FlatTextSecondary)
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
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("customer_search_input"),
            shape = RoundedCornerShape(16.dp)
        )

        // Filter Chips ("All", "Udhari only", "Clear", "Import") + Pinned Sort Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // "All" pill
                val isAll = filterTab == CustomerFilterTab.ALL
                val allPillBg by animateColorAsState(
                    targetValue = if (isAll) KwPrimary else FlatDarkCard,
                    animationSpec = tween(durationMillis = 150),
                    label = "allPillBg"
                )
                val allPillFg by animateColorAsState(
                    targetValue = if (isAll) KwOnPrimary else FlatTextPrimary,
                    animationSpec = tween(durationMillis = 150),
                    label = "allPillFg"
                )
                Surface(
                    onClick = { filterTab = CustomerFilterTab.ALL },
                    shape = RoundedCornerShape(50),
                    color = allPillBg,
                    border = if (isAll) null else BorderStroke(1.dp, FlatDarkBorder),
                    modifier = Modifier.height(36.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    ) {
                        Text(
                            text = tr("All", "सभी"),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = allPillFg,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // "Udhari only" pill (Terracotta semantic)
                val isUdhariOnly = filterTab == CustomerFilterTab.UDHARI_ONLY
                val udhariPillBg by animateColorAsState(
                    targetValue = if (isUdhariOnly) KwUdhari else KwUdhariPillBg,
                    animationSpec = tween(durationMillis = 150),
                    label = "udhariPillBg"
                )
                val udhariPillFg by animateColorAsState(
                    targetValue = if (isUdhariOnly) KwOnPrimary else KwUdhari,
                    animationSpec = tween(durationMillis = 150),
                    label = "udhariPillFg"
                )
                Surface(
                    onClick = {
                        filterTab = if (isUdhariOnly) CustomerFilterTab.ALL else CustomerFilterTab.UDHARI_ONLY
                    },
                    shape = RoundedCornerShape(50),
                    color = udhariPillBg,
                    border = if (isUdhariOnly) null else BorderStroke(1.dp, KwUdhariPillBorder),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("filter_udhari_checkbox")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    ) {
                        Text(
                            text = tr("Udhari only", "केवल उधारी"),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = udhariPillFg,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // "Clear" pill (Jade semantic)
                val isClearOnly = filterTab == CustomerFilterTab.CLEAR
                val clearPillBg by animateColorAsState(
                    targetValue = if (isClearOnly) KwClear else KwClearPillBg,
                    animationSpec = tween(durationMillis = 150),
                    label = "clearPillBg"
                )
                val clearPillFg by animateColorAsState(
                    targetValue = if (isClearOnly) KwOnPrimary else KwClear,
                    animationSpec = tween(durationMillis = 150),
                    label = "clearPillFg"
                )
                Surface(
                    onClick = {
                        filterTab = if (isClearOnly) CustomerFilterTab.ALL else CustomerFilterTab.CLEAR
                    },
                    shape = RoundedCornerShape(50),
                    color = clearPillBg,
                    border = if (isClearOnly) null else BorderStroke(1.dp, KwClearPillBorder),
                    modifier = Modifier.height(36.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    ) {
                        Text(
                            text = tr("Clear", "क्लियर"),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = clearPillFg,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Pinned Sort pill button — uniform 36.dp height, never crushed or wrapped
            Surface(
                onClick = { sortByUdhariDesc = !sortByUdhariDesc },
                shape = RoundedCornerShape(50),
                color = FlatDarkInput,
                border = BorderStroke(1.dp, FlatDarkBorder),
                modifier = Modifier
                    .height(36.dp)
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
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = tr("Sort", "क्रम"),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = FlatTextPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filteredCustomers.isEmpty()) {
                item {
                    if (searchQuery.isNotBlank()) {
                        com.example.ui.components.NoSearchResultsStateCard(
                            query = searchQuery,
                            onClearSearch = { searchQuery = "" }
                        )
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
    val initials = remember(customer.name) { customerInitials(customer.name) }

    // Guidelines §4 & §5: Clear (Jade + Check), Has Udhari (Terracotta + Clock), Overdue (Ruby + Warning)
    val isClearState = customer.totalUdhari <= BigDecimal.ZERO
    val todayStart = remember { com.example.util.ShopAnalytics.getStartOfTodayMillis(System.currentTimeMillis()) }
    val diffDaysFromPromise = remember(customer.promiseDate, todayStart) {
        customer.promiseDate?.let { promiseDate ->
            val promiseDayStart = com.example.util.ShopAnalytics.getStartOfTodayMillis(promiseDate)
            ((todayStart - promiseDayStart) / (24L * 60L * 60L * 1000L)).toInt()
        }
    }
    val isOverdueState = !isClearState && (
        (diffDaysFromPromise != null && diffDaysFromPromise > 0) ||
            statusChip == CustomerStatusChip.OVER_LIMIT ||
            customer.totalUdhari >= criticalThreshold
        )

    val badgeText = when {
        isClearState -> tr("Clear", "क्लियर")
        diffDaysFromPromise != null && diffDaysFromPromise > 0 ->
            tr(
                "Overdue $diffDaysFromPromise ${if (diffDaysFromPromise == 1) "day" else "days"}",
                "बकाया $diffDaysFromPromise दिन"
            )
        diffDaysFromPromise != null && diffDaysFromPromise == 0 -> tr("Due today", "आज बाकी")
        diffDaysFromPromise != null && diffDaysFromPromise < 0 -> {
            val dueIn = -diffDaysFromPromise
            tr(
                "Due $dueIn ${if (dueIn == 1) "day" else "days"}",
                "$dueIn दिन में देय"
            )
        }
        statusChip == CustomerStatusChip.OVER_LIMIT -> tr("Over limit", "लिमिट पार")
        customer.totalUdhari >= criticalThreshold -> tr("Overdue", "बकाया")
        else -> tr("Has Udhari", "उधारी है")
    }

    val statusColor = when {
        isClearState -> KwClear
        isOverdueState -> KwOverdue
        else -> KwUdhari
    }
    val badgeBg = when {
        isClearState -> KwClearPillBg
        isOverdueState -> KwOverduePillBg
        else -> KwUdhariPillBg
    }
    val badgeBorder = when {
        isClearState -> KwClearPillBorder
        isOverdueState -> KwOverduePillBorder
        else -> KwUdhariPillBorder
    }
    val statusIcon = when {
        isClearState -> Icons.Default.CheckCircle
        isOverdueState -> Icons.Default.Warning
        else -> Icons.Default.Schedule
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("customer_item_${customer.id}"),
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
            // 2-Letter Initials Avatar Circle (Guidelines §6 #2: Wheat gold initials on Raised)
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(KwRaised)
                    .border(1.dp, FlatDarkBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = KwGoldText
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Name & Village · Father's Name · Phone
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = customer.name,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FlatTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val subText = buildString {
                    if (customer.village.isNotBlank()) append(customer.village)
                    if (customer.fatherName.isNotBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append("S/o ${customer.fatherName}")
                    }
                    if (customer.phone.isNotBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(customer.phone)
                    }
                }
                if (subText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subText,
                        fontSize = 13.5.sp,
                        color = FlatTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Right-side Amount colored with its Status Color (§4) + Status Pill (§5 recipe)
            Column(horizontalAlignment = Alignment.End) {
                if (canViewCustomerFull) {
                    Text(
                        text = if (customer.totalUdhari <= BigDecimal.ZERO) {
                            "₹0"
                        } else {
                            CurrencyUtils.formatInr(customer.totalUdhari)
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = statusColor
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (!canViewCustomerFull) {
                                tr(statusChip.labelEn, statusChip.labelHi)
                            } else {
                                badgeText
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = statusColor,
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
            val isUpi = pay.note.contains("upi", ignoreCase = true) ||
                pay.note.contains("gpay", ignoreCase = true) ||
                pay.note.contains("phonepe", ignoreCase = true) ||
                pay.note.contains("paytm", ignoreCase = true) ||
                pay.note.contains("online", ignoreCase = true) ||
                pay.note.contains("bank", ignoreCase = true)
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
                        val isUpi = pay.note.contains("upi", ignoreCase = true) ||
                            pay.note.contains("gpay", ignoreCase = true) ||
                            pay.note.contains("phonepe", ignoreCase = true) ||
                            pay.note.contains("paytm", ignoreCase = true) ||
                            pay.note.contains("online", ignoreCase = true) ||
                            pay.note.contains("bank", ignoreCase = true)
                        val modeLabel = if (isUpi) "UPI" else "Cash"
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

@Composable
fun RecordPaymentDialog(
    customers: List<Customer>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onPaymentRecorded: (customerId: String, amount: BigDecimal, note: String, customDateMillis: Long?) -> Unit
) {
    UnifiedRecordPaymentDialog(
        customers = customers,
        initialCustomer = if (customers.size == 1) customers.first() else null,
        allowCustomerChange = customers.size != 1,
        onDismiss = onDismiss,
        onConfirmPayment = { customer, amount, note, customDateMillis ->
            onPaymentRecorded(customer.id, amount, note, customDateMillis)
        }
    )
}
