package com.example.ui.ledger

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.CattleFeedRepository
import com.example.model.GroupedSaleBill
import com.example.model.PaymentStatus
import com.example.model.Permission
import com.example.model.Product
import com.example.model.SaleEntry
import com.example.model.User
import com.example.model.buildConsolidatedBillNoMap
import com.example.model.can
import com.example.model.canEditCustomerBasic
import com.example.model.groupSalesIntoBills
import com.example.reminder.ReminderScheduler
import com.example.ui.bills.UnifiedBillInspectorOverlay
import com.example.ui.components.DeleteCustomerConfirmationDialog
import com.example.ui.components.KwPrimaryButton
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwClearPillBg
import com.example.ui.theme.KwClearPillBorder
import com.example.ui.theme.KwFilterActiveBg
import com.example.ui.theme.KwFilterActiveBorder
import com.example.ui.theme.KwGoldText
import com.example.ui.theme.KwOverdue
import com.example.ui.theme.KwOverduePillBg
import com.example.ui.theme.KwOverduePillBorder
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextMuted
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwTokens
import com.example.ui.theme.KwUdhari
import com.example.ui.theme.KwUdhariPillBg
import com.example.ui.theme.KwUdhariPillBorder
import com.example.ui.theme.TabularNumsFeature
import com.example.ui.theme.forBilingualText
import com.example.ui.theme.pickerThemedContext
import com.example.util.CurrencyUtils
import com.example.util.ShopAnalytics
import com.example.util.safeStartActivity
import com.example.util.tr
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private enum class CustomerDetailOverlay {
    NONE,
    STATEMENT,
    COLLECT_UDHARI,
    REPAYMENT_SUCCESS,
    EDIT_CUSTOMER
}

private enum class CustomerBillFilter {
    ALL,
    UDHARI,
    PAID
}

/**
 * Customer Account screen (opened from Contacts or Ledger).
 * - Profile card: avatar initials in wheat gold, name, S/o, green positive Trust pill,
 *   mobile with Call & Message buttons, village/area, credit limit with Auto-block.
 * - Khata card: outstanding amount (neutral ink unless overdue, ruby ONLY when overdue),
 *   Has Udhari / Clear / Overdue pill, credit limit bar, single green Collect udhari CTA + New bill.
 * - Compact header on Bills/Repayments always shows customer's name (never village).
 * - Bill rows under this customer omit the repeated customer name and wrap product names cleanly.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerDetailScreen(
    customerId: String,
    repository: CattleFeedRepository,
    currentUser: User?,
    onBack: () -> Unit,
    onNavigateToNewBill: () -> Unit = {},
    onNavigateToBills: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val customers by repository.allCustomers.collectAsState(initial = emptyList())
    val customer = customers.find { it.id == customerId && !it.isDeleted }
    val sales by repository.allSales.collectAsState(initial = emptyList())
    val payments by repository.allPayments.collectAsState(initial = emptyList())
    val products by repository.allProducts.collectAsState(initial = emptyList())
    val auditLogs by repository.allBillAuditLogs.collectAsState(initial = emptyList())
    val settings by repository.settingsFlow.collectAsState(initial = null)

    if (customer == null) {
        BackHandler { onBack() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(KwBg),
            contentAlignment = Alignment.Center
        ) {
            Text(tr("Customer not found", "ग्राहक नहीं मिला"), color = KwTextSecondary)
        }
        return
    }

    val canViewFull = can(currentUser?.role, Permission.VIEW_CUSTOMER_FULL)
    val canEditFull = can(currentUser?.role, Permission.EDIT_CUSTOMER_FULL)
    val canEditBasic = canEditCustomerBasic(currentUser, customer)
    val canAccessCollections = can(currentUser?.role, Permission.ACCESS_COLLECTIONS)

    val productMap = remember(products) { products.associateBy { it.id } }
    val customersById = remember(customers) { customers.associateBy { it.id } }
    val customerSales = remember(sales, customerId) {
        sales.filter { it.customerId == customerId && !it.isDeleted && it.billStatus != "CANCELLED" }
            .sortedByDescending { it.date }
    }
    val payerCoveredSales = remember(sales, customerId) {
        sales.filter {
            it.payerCustomerId == customerId &&
                it.customerId != customerId &&
                !it.isDeleted &&
                it.billStatus != "CANCELLED" &&
                it.payerAmount > BigDecimal.ZERO
        }.sortedByDescending { it.date }
    }
    val isPayerCustomer = remember(sales, customerId) {
        com.example.ui.billing.PayerLogic.isCustomerAPayer(customerId, sales)
    }
    val customerPayments = remember(payments, customerId) {
        payments.filter { it.customerId == customerId && !it.isDeleted }
            .sortedByDescending { it.date }
    }
    val editedSaleIds = remember(auditLogs) {
        auditLogs.filter { it.actionType == "EDIT" }.map { it.saleId }.toSet()
    }
    val billNoMap = remember(sales) { buildConsolidatedBillNoMap(sales) }

    val ledgerRowsAsc = remember(customer, customerSales, customerPayments, payerCoveredSales, customersById) {
        buildCustomerLedgerRows(
            customer = customer,
            sales = customerSales,
            payments = customerPayments,
            payerCoveredSales = payerCoveredSales,
            customersById = customersById
        )
    }
    val ledgerRowsDesc = remember(ledgerRowsAsc) {
        ledgerRowsAsc.reversed()
    }

    val customerInsight = remember(customer, customerSales, customerPayments) {
        ShopAnalytics.computeCustomerInsights(
            listOf(customer),
            customerSales,
            customerPayments
        ).firstOrNull()
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Khata, 1 = Bills, 2 = Repayments
    var selectedBillFilter by remember { mutableStateOf(CustomerBillFilter.ALL) }
    var activeOverlay by remember { mutableStateOf(CustomerDetailOverlay.NONE) }
    var lastRecordedReceipt by remember { mutableStateOf<RecordedRepaymentReceipt?>(null) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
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

    val shopName = settings?.shopName?.ifBlank { "KhataWise Store" } ?: "KhataWise Store"
    val shopUpi = settings?.shopUpiId.orEmpty()

    // Full-screen overlays
    when (activeOverlay) {
        CustomerDetailOverlay.STATEMENT -> {
            if (isPayerCustomer) {
                val shopHeader = remember(settings) {
                    com.example.reports.ReportExportBuilders.buildShopHeader(settings)
                }
                com.example.ui.reports.PayerStatementScreen(
                    payer = customer,
                    allCustomers = customers,
                    allSales = sales,
                    allPayments = payments,
                    shopHeader = shopHeader,
                    onBack = { activeOverlay = CustomerDetailOverlay.NONE }
                )
            } else {
                CustomerStatementScreen(
                    customer = customer,
                    ledgerRowsAsc = ledgerRowsAsc,
                    settings = settings,
                    onBack = { activeOverlay = CustomerDetailOverlay.NONE }
                )
            }
            return
        }

        CustomerDetailOverlay.COLLECT_UDHARI -> {
            CollectUdhariScreen(
                customer = customer,
                settings = settings,
                onSaveUpiAccounts = { updatedAccounts ->
                    scope.launch {
                        repository.saveUpiAccounts(updatedAccounts)
                    }
                },
                onCancel = { activeOverlay = CustomerDetailOverlay.NONE },
                onConfirmCollect = { amount, mode, dateMillis, noteText, newPromiseMillis, sendWhatsapp ->
                    val beforeBal = customer.totalUdhari
                    val afterBal = beforeBal.subtract(amount)
                    val taggedNote = if (noteText.isNotBlank()) "[$mode] $noteText" else "[$mode] Paid at shop"
                    scope.launch {
                        try {
                            val savedPayment = repository.recordPayment(
                                customerId = customer.id,
                                amount = amount,
                                note = taggedNote,
                                paymentMode = mode,
                                collectedByUserId = currentUser?.id.orEmpty(),
                                actorRole = currentUser?.role,
                                customDateMillis = dateMillis
                            )
                            val refreshedCustomer = repository.getCustomerById(customer.id) ?: customer
                            val liveAfterBal = refreshedCustomer.totalUdhari
                            if (liveAfterBal.compareTo(BigDecimal.ZERO) <= 0) {
                                ReminderScheduler.cancelReminder(context, customer.id)
                                if (refreshedCustomer.promiseDate != null && canEditFull) {
                                    repository.saveCustomer(
                                        refreshedCustomer.copy(promiseDate = null),
                                        actorRole = currentUser?.role
                                    )
                                }
                            } else if (newPromiseMillis != null && canEditFull) {
                                val updatedCust = refreshedCustomer.copy(promiseDate = newPromiseMillis)
                                repository.saveCustomer(updatedCust, actorRole = currentUser?.role)
                                ReminderScheduler.scheduleCustomerReminder(context, updatedCust)
                            }
                            val recDigits = savedPayment.id.filter { it.isDigit() }.takeLast(3).padStart(3, '0').ifBlank { "317" }
                            val receiptObj = RecordedRepaymentReceipt(
                                receiptNumber = "R-$recDigits",
                                customerName = customer.name,
                                customerPhone = customer.phone,
                                amountReceived = amount,
                                outstandingBefore = beforeBal,
                                balanceNow = liveAfterBal,
                                paymentMode = mode,
                                newPromiseDateMillis = if (liveAfterBal > BigDecimal.ZERO) newPromiseMillis else null
                            )
                            lastRecordedReceipt = receiptObj
                            activeOverlay = CustomerDetailOverlay.REPAYMENT_SUCCESS
                            if (sendWhatsapp) {
                                shareReceiptViaWhatsApp(context, receiptObj, shopName)
                            }
                        } catch (e: Exception) {
                            Toast.makeText(
                                context,
                                e.localizedMessage ?: "Failed to record payment",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            )
            return
        }

        CustomerDetailOverlay.REPAYMENT_SUCCESS -> {
            val receipt = lastRecordedReceipt
            if (receipt != null) {
                RepaymentReceivedSuccessScreen(
                    receipt = receipt,
                    shopName = shopName,
                    onShareWhatsapp = {
                        shareReceiptViaWhatsApp(context, receipt, shopName)
                    },
                    onViewKhata = {
                        selectedTab = 0
                        activeOverlay = CustomerDetailOverlay.NONE
                    },
                    onDone = {
                        activeOverlay = CustomerDetailOverlay.NONE
                    }
                )
                return
            }
        }

        CustomerDetailOverlay.EDIT_CUSTOMER -> {
            AddOrEditCustomerScreen(
                existingCustomer = customer,
                currentUserId = currentUser?.id.orEmpty(),
                currentUserRole = currentUser?.role,
                onCancel = { activeOverlay = CustomerDetailOverlay.NONE },
                onSaveCustomer = { updatedCustomer ->
                    scope.launch {
                        try {
                            repository.saveCustomer(updatedCustomer, actorRole = currentUser?.role)
                            activeOverlay = CustomerDetailOverlay.NONE
                        } catch (e: Exception) {
                            Toast.makeText(
                                context,
                                e.localizedMessage ?: "Failed to save customer",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                },
                onRequestDeleteCustomer = if (canEditFull) {
                    { showDeleteConfirmDialog = true }
                } else null
            )
            if (showDeleteConfirmDialog) {
                DeleteCustomerConfirmationDialog(
                    customerName = customer.name,
                    pendingUdhari = customer.totalUdhari,
                    onCollectUdhari = {
                        showDeleteConfirmDialog = false
                        activeOverlay = CustomerDetailOverlay.COLLECT_UDHARI
                    },
                    onConfirmDelete = {
                        showDeleteConfirmDialog = false
                        scope.launch {
                            try {
                                repository.deleteCustomer(customer.id, currentUser)
                                onBack()
                            } catch (e: IllegalStateException) {
                                android.widget.Toast.makeText(
                                    context,
                                    e.message ?: "Cannot delete payer with open due",
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    onDismiss = { showDeleteConfirmDialog = false }
                )
            }
            return
        }

        CustomerDetailOverlay.NONE -> Unit
    }

    BackHandler { onBack() }

    val shortDateFmt = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }
    val billDateTimeFmt = remember { SimpleDateFormat("d MMM · h:mm a", Locale.getDefault()) }

    // Overdue calculation for promise date
    val promiseDateMillis = customer.promiseDate
    val daysLate = remember(promiseDateMillis, customer.totalUdhari) {
        if (promiseDateMillis != null && promiseDateMillis > 0L && customer.totalUdhari > BigDecimal.ZERO) {
            val diffMs = System.currentTimeMillis() - promiseDateMillis
            val days = TimeUnit.MILLISECONDS.toDays(diffMs).toInt()
            if (days > 0) days else 0
        } else 0
    }
    val hasUdhari = customer.totalUdhari > BigDecimal.ZERO
    val isOverdue = hasUdhari && daysLate > 0

    // Money color rule: Ruby is strictly for overdue money; pending udhari uses neutral KwText; clear uses KwClear
    val outstandingInkColor = when {
        isOverdue -> KwOverdue
        hasUdhari -> KwText
        else -> KwClear
    }

    val statusPillSpec = when {
        isOverdue -> StatusPillSpec(
            bg = KwOverduePillBg,
            border = KwOverduePillBorder,
            fg = KwOverdue,
            label = tr("Overdue", "देरी"),
            icon = Icons.Default.Warning
        )
        hasUdhari -> StatusPillSpec(
            bg = KwUdhariPillBg,
            border = KwUdhariPillBorder,
            fg = KwUdhari,
            label = tr("Has Udhari", "उधारी बाकी"),
            icon = Icons.Outlined.Schedule
        )
        else -> StatusPillSpec(
            bg = KwClearPillBg,
            border = KwClearPillBorder,
            fg = KwClear,
            label = tr("Clear", "क्लियर"),
            icon = Icons.Default.Check
        )
    }

    val taggedPhones = remember(customer) { customer.getTaggedPhones() }
    val primaryPhoneNumber = remember(taggedPhones, customer.phone) {
        taggedPhones.firstOrNull()?.number?.takeIf { it.isNotBlank() } ?: customer.phone.trim()
    }
    val compactSubLine = formatContactDirectorySubLine(customer)
        .ifBlank { tr("Customer account", "ग्राहक खाता") }

    val groupedCustomerBills = remember(customerSales) {
        groupSalesIntoBills(customerSales, descending = true)
    }
    val accountHistory = remember(customer, groupedCustomerBills, customerPayments, billNoMap, isOverdue, customersById) {
        buildCustomerAccountHistory(
            customer = customer,
            groupedBills = groupedCustomerBills,
            payments = customerPayments,
            billNoMap = billNoMap,
            isCustomerOverdue = isOverdue,
            customersById = customersById
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KwBg)
    ) {
        // ====================================================================
        // TOP BAR
        // - Khata tab: Back | Name + "Customer account" | Edit
        // - Bills / Repayments tabs: Back | Name + "S/o Father · Village" | Call + Edit
        // ====================================================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    onClick = onBack,
                    modifier = Modifier
                        .size(KwTokens.MIN_TAP_AREA_DP.dp)
                        .testTag("customer_khata_back_btn"),
                    shape = RoundedCornerShape(13.dp),
                    color = KwCard,
                    border = BorderStroke(1.dp, KwBorder),
                    shadowElevation = 0.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("Back", "वापस"),
                            tint = KwText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = customer.name,
                        style = TextStyle(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 26.sp
                        ).forBilingualText(customer.name),
                        color = KwText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("compact_header_customer_name")
                    )
                    Text(
                        text = if (selectedTab == 0) tr("Customer account", "ग्राहक खाता") else compactSubLine,
                        fontSize = 13.sp,
                        color = KwTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedTab != 0 && primaryPhoneNumber.isNotBlank()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Surface(
                        onClick = {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$primaryPhoneNumber"))
                            safeStartActivity(context, intent, "No phone app available")
                        },
                        modifier = Modifier
                            .size(KwTokens.MIN_TAP_AREA_DP.dp)
                            .testTag("customer_header_call_btn"),
                        shape = RoundedCornerShape(13.dp),
                        color = KwCard,
                        border = BorderStroke(1.dp, KwBorder),
                        shadowElevation = 0.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Call,
                                contentDescription = tr("Call customer", "ग्राहक को कॉल करें"),
                                tint = KwText,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                if (canEditBasic) {
                    if (selectedTab == 0 || primaryPhoneNumber.isBlank()) {
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Surface(
                        onClick = { activeOverlay = CustomerDetailOverlay.EDIT_CUSTOMER },
                        modifier = Modifier
                            .size(KwTokens.MIN_TAP_AREA_DP.dp)
                            .testTag("edit_customer_btn"),
                        shape = RoundedCornerShape(13.dp),
                        color = KwCard,
                        border = BorderStroke(1.dp, KwBorder),
                        shadowElevation = 0.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = tr("Edit customer", "ग्राहक संपादित करें"),
                                tint = KwText,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }

        // ====================================================================
        // SCROLLABLE CONTENT (Profile/Khata or Compact Outstanding + Tabs + Body)
        // ====================================================================
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                if (selectedTab == 0) {
                    // ========================================================
                    // CARD 1: PROFILE CARD
                    // ========================================================
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = KwCard,
                        border = BorderStroke(1.dp, KwBorder),
                        shadowElevation = 0.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            // Identity Row: Avatar + Name + S/o + Trust pill
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                val (detailAvatarBg, detailAvatarFg) = com.example.ui.components.customerAvatarColors(
                                    name = customer.name,
                                    isDarkTheme = com.example.ui.theme.KwThemeState.isDark
                                )
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(detailAvatarBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = customer.getInitials(),
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = detailAvatarFg
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    val displayCustomerName = com.example.ui.components.normalizeDisplayName(customer.name)
                                    Text(
                                        text = displayCustomerName,
                                        style = TextStyle(
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 26.sp
                                        ).forBilingualText(displayCustomerName),
                                        color = KwText,
                                        maxLines = 2
                                    )
                                    val relationText = com.example.ui.components.formatRelationName(customer.fatherName)
                                    if (relationText.isNotEmpty()) {
                                        Text(
                                            text = relationText,
                                            fontSize = 14.sp,
                                            color = KwTextSecondary
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    // Trust pill (Green for Good/Excellent, Terracotta for Watch, Ruby for Defaulter)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val score = customerInsight?.trustScore ?: 78
                                        val badgeLabel = customerInsight?.trustBadge ?: "Good"
                                        val trustTier = resolveCustomerTrustTier(score, badgeLabel)
                                        val (trustBg, trustBorder, trustFg) = when (trustTier) {
                                            CustomerTrustTier.POSITIVE -> Triple(KwClearPillBg, KwClearPillBorder, KwClear)
                                            CustomerTrustTier.CAUTION -> Triple(KwUdhariPillBg, KwUdhariPillBorder, KwUdhari)
                                            CustomerTrustTier.RISK -> Triple(KwOverduePillBg, KwOverduePillBorder, KwOverdue)
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = trustBg,
                                            border = BorderStroke(1.dp, trustBorder),
                                            shadowElevation = 0.dp,
                                            modifier = Modifier.testTag("customer_trust_pill")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            ) {
                                                if (trustTier == CustomerTrustTier.POSITIVE) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = trustFg,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                                Text(
                                                    text = "Trust $score · $badgeLabel",
                                                    style = TextStyle(
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFeatureSettings = TabularNumsFeature
                                                    ),
                                                    color = trustFg,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }

                                        if (isOverdue) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = KwOverduePillBg,
                                                border = BorderStroke(1.dp, KwOverduePillBorder),
                                                shadowElevation = 0.dp
                                            ) {
                                                Text(
                                                    text = "$daysLate days late",
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = KwOverdue,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = KwBorder, thickness = 1.dp)

                            // Mobile row(s) with Call & Message buttons
                            if (taggedPhones.isNotEmpty()) {
                                taggedPhones.forEachIndexed { idx, tp ->
                                    if (idx > 0) {
                                        HorizontalDivider(color = KwBorder.copy(alpha = 0.6f), thickness = 1.dp)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            if (idx == 0) {
                                                Text(
                                                    text = tr("Mobile", "मोबाइल"),
                                                    fontSize = 12.sp,
                                                    color = KwTextSecondary
                                                )
                                            }
                                            Text(
                                                text = buildAnnotatedString {
                                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = KwText)) {
                                                        append(tp.number)
                                                    }
                                                    if (tp.tag.isNotBlank()) {
                                                        withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = KwTextSecondary)) {
                                                            append(" · ${tp.tag}")
                                                        }
                                                    }
                                                },
                                                style = TextStyle(
                                                    fontSize = 15.sp,
                                                    fontFeatureSettings = TabularNumsFeature
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Surface(
                                                onClick = {
                                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${tp.number}"))
                                                    safeStartActivity(context, intent, "No phone app available")
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = KwRaised,
                                                shadowElevation = 0.dp,
                                                modifier = Modifier
                                                    .size(KwTokens.MIN_TAP_AREA_DP.dp)
                                                    .then(
                                                        if (idx == 0) Modifier.testTag("customer_call_header_btn") else Modifier
                                                    )
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Call,
                                                        contentDescription = tr("Call", "कॉल करें"),
                                                        tint = KwPrimary,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                            }

                                            Surface(
                                                onClick = {
                                                    val extraPrefs = com.example.ui.settings.SettingsExtraPrefsStore(context)
                                                    val isHindi = settings?.language == "hi"
                                                    val startOfToday = java.util.Calendar.getInstance().apply {
                                                        set(java.util.Calendar.HOUR_OF_DAY, 0)
                                                        set(java.util.Calendar.MINUTE, 0)
                                                        set(java.util.Calendar.SECOND, 0)
                                                        set(java.util.Calendar.MILLISECOND, 0)
                                                    }.timeInMillis
                                                    val isOverdue = customer.promiseDate != null && customer.promiseDate!! < startOfToday
                                                    val templateId = if (isOverdue) "overdue_notice" else "due_reminder"
                                                    val amtFormatted = CurrencyUtils.formatInr(customer.totalUdhari)
                                                    val promiseFormatted = customer.promiseDate?.let {
                                                        SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(it))
                                                    } ?: if (isHindi) "आज" else "today"
                                                    val rendered = com.example.ui.settings.renderReminderMessageFromTemplate(
                                                        extraPrefs = extraPrefs,
                                                        templateId = templateId,
                                                        isHindi = isHindi,
                                                        customerName = customer.name,
                                                        amountFormatted = amtFormatted,
                                                        promiseDateFormatted = promiseFormatted,
                                                        balanceFormatted = amtFormatted,
                                                        shopName = shopName,
                                                        shopUpi = shopUpi
                                                    )
                                                    com.example.ui.settings.sendRenderedCustomerReminder(
                                                        context = context,
                                                        phone = tp.number,
                                                        renderedMessage = rendered,
                                                        channel = extraPrefs.reminderChannel
                                                    )
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = KwRaised,
                                                shadowElevation = 0.dp,
                                                modifier = Modifier
                                                    .size(KwTokens.MIN_TAP_AREA_DP.dp)
                                                    .then(
                                                        if (idx == 0) Modifier.testTag("send_hindi_whatsapp_reminder_btn") else Modifier
                                                    )
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.ChatBubbleOutline,
                                                        contentDescription = tr("Message", "मैसेज भेजें"),
                                                        tint = KwPrimary,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = tr("Mobile", "मोबाइल"),
                                        fontSize = 12.sp,
                                        color = KwTextSecondary
                                    )
                                    Text(
                                        text = tr("Not set", "दर्ज नहीं"),
                                        fontSize = 14.5.sp,
                                        color = KwTextMuted
                                    )
                                }
                            }

                            HorizontalDivider(color = KwBorder, thickness = 1.dp)

                            // Village / area row
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = tr("Village / area", "गाँव / क्षेत्र"),
                                    fontSize = 12.sp,
                                    color = KwTextSecondary
                                )
                                Text(
                                    text = customer.village.ifBlank { tr("Not set", "दर्ज नहीं") },
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (customer.village.isNotBlank()) KwText else KwTextMuted
                                )
                            }

                            HorizontalDivider(color = KwBorder, thickness = 1.dp)

                            // Credit limit + Auto-block row
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = tr("Credit limit", "उधारी सीमा"),
                                    fontSize = 12.sp,
                                    color = KwTextSecondary
                                )
                                if (customer.creditLimit > BigDecimal.ZERO) {
                                    val autoBlockLabel = if (customer.getAutoBlockAtLimit()) {
                                        tr("Auto-block on", "ऑटो-ब्लॉक चालू")
                                    } else {
                                        tr("Auto-block off", "ऑटो-ब्लॉक बंद")
                                    }
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = KwText)) {
                                                append(CurrencyUtils.formatInr(customer.creditLimit))
                                            }
                                            withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = KwTextSecondary)) {
                                                append(" · $autoBlockLabel")
                                            }
                                        },
                                        style = TextStyle(
                                            fontSize = 15.sp,
                                            fontFeatureSettings = TabularNumsFeature
                                        )
                                    )
                                } else {
                                    Text(
                                        text = tr("No limit", "कोई सीमा नहीं"),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KwTextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // ========================================================
                    // CARD 2: KHATA / OUTSTANDING CARD
                    // ========================================================
                    if (canViewFull) {
                        Spacer(modifier = Modifier.height(14.dp))

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp),
                            shape = RoundedCornerShape(20.dp),
                            color = KwCard,
                            border = BorderStroke(1.dp, KwBorder),
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                // Top row: Outstanding amount + semantic status pill
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "OUTSTANDING",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = KwTextSecondary,
                                            letterSpacing = 0.7.sp
                                        )
                                        Text(
                                            text = CurrencyUtils.formatInr(customer.totalUdhari),
                                            style = TextStyle(
                                                fontSize = 34.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = TabularNumsFeature
                                            ),
                                            color = outstandingInkColor,
                                            modifier = Modifier.testTag("customer_outstanding_amount")
                                        )
                                    }

                                    val (pillBg, pillBorder, pillFg, pillLabel, pillIcon) = when {
                                        isOverdue -> StatusPillSpec(
                                            bg = KwOverduePillBg,
                                            border = KwOverduePillBorder,
                                            fg = KwOverdue,
                                            label = tr("Overdue", "देरी"),
                                            icon = Icons.Default.Warning
                                        )
                                        hasUdhari -> StatusPillSpec(
                                            bg = KwUdhariPillBg,
                                            border = KwUdhariPillBorder,
                                            fg = KwUdhari,
                                            label = tr("Has Udhari", "उधारी बाकी"),
                                            icon = Icons.Outlined.Schedule
                                        )
                                        else -> StatusPillSpec(
                                            bg = KwClearPillBg,
                                            border = KwClearPillBorder,
                                            fg = KwClear,
                                            label = tr("Clear", "क्लियर"),
                                            icon = Icons.Default.Check
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = pillBg,
                                        border = BorderStroke(1.dp, pillBorder),
                                        shadowElevation = 0.dp
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = pillIcon,
                                                contentDescription = null,
                                                tint = pillFg,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = pillLabel,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = pillFg,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                val limitVal = if (customer.creditLimit > BigDecimal.ZERO) customer.creditLimit else BigDecimal("10000")
                                val progressRatio = if (customer.totalUdhari > BigDecimal.ZERO) {
                                    (customer.totalUdhari.toFloat() / limitVal.toFloat()).coerceIn(0.03f, 1f)
                                } else 0f

                                LinearProgressIndicator(
                                    progress = { progressRatio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = when {
                                        isOverdue -> KwOverdue
                                        progressRatio >= 1f -> KwUdhari
                                        else -> KwPrimary
                                    },
                                    trackColor = KwRaised,
                                    strokeCap = StrokeCap.Round
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val limitText = if (customer.creditLimit > BigDecimal.ZERO) {
                                        "${CurrencyUtils.formatInr(customer.totalUdhari)} of ${CurrencyUtils.formatInr(customer.creditLimit)} limit"
                                    } else {
                                        "${CurrencyUtils.formatInr(customer.totalUdhari)} udhari · No limit"
                                    }
                                    Text(
                                        text = limitText,
                                        style = TextStyle(
                                            fontSize = 12.5.sp,
                                            fontFeatureSettings = TabularNumsFeature
                                        ),
                                        color = KwTextSecondary
                                    )
                                    if (promiseDateMillis != null && promiseDateMillis > 0L) {
                                        Text(
                                            text = "Promised ${shortDateFmt.format(Date(promiseDateMillis))}",
                                            fontSize = 12.5.sp,
                                            color = if (isOverdue) KwOverdue else KwTextSecondary
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                // Action Buttons: Collect udhari (the one green button) | New bill (neutral raised)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (canAccessCollections) {
                                        KwPrimaryButton(
                                            text = tr("Collect udhari", "उधारी वसूलें"),
                                            onClick = { activeOverlay = CustomerDetailOverlay.COLLECT_UDHARI },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("collect_payment_btn")
                                        )
                                    }

                                    Surface(
                                        onClick = onNavigateToNewBill,
                                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                                        color = KwRaised,
                                        border = BorderStroke(1.dp, KwBorder),
                                        shadowElevation = 0.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(KwTokens.BUTTON_HEIGHT_DP.dp)
                                            .testTag("customer_new_bill_btn")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        ) {
                                            Text(
                                                text = tr("New bill", "नया बिल"),
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = KwText,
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
                } else if (canViewFull) {
                    // ========================================================
                    // COMPACT OUTSTANDING CARD ON BILLS & REPAYMENTS TABS
                    // Matches Customer account · Bills / Repayments mockups
                    // ========================================================
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = KwCard,
                        border = BorderStroke(1.dp, KwBorder),
                        shadowElevation = 0.dp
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
                                    text = "OUTSTANDING",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = KwTextSecondary,
                                    letterSpacing = 0.7.sp
                                )
                                Text(
                                    text = CurrencyUtils.formatInr(customer.totalUdhari),
                                    style = TextStyle(
                                        fontSize = 30.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = TabularNumsFeature
                                    ),
                                    color = outstandingInkColor,
                                    modifier = Modifier.testTag("compact_outstanding_amount")
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = statusPillSpec.bg,
                                    border = BorderStroke(1.dp, statusPillSpec.border),
                                    shadowElevation = 0.dp
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = statusPillSpec.icon,
                                            contentDescription = null,
                                            tint = statusPillSpec.fg,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = statusPillSpec.label,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = statusPillSpec.fg,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                if (customer.creditLimit > BigDecimal.ZERO) {
                                    Text(
                                        text = "of ${CurrencyUtils.formatInr(customer.creditLimit)} limit",
                                        style = TextStyle(
                                            fontSize = 12.5.sp,
                                            fontFeatureSettings = TabularNumsFeature
                                        ),
                                        color = KwTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // ============================================================
                // TABS ROW: Khata | Bills | Repayments
                // ============================================================
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = KwBg,
                    contentColor = KwText,
                    indicator = { tabPositions ->
                        if (selectedTab < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = KwPrimary,
                                height = 2.5.dp
                            )
                        }
                    },
                    divider = {
                        HorizontalDivider(color = KwBorder, thickness = 1.dp)
                    }
                ) {
                    listOf(
                        0 to tr("Khata", "खाता"),
                        1 to tr("Bills", "बिल"),
                        2 to tr("Repayments", "भुगतान")
                    ).forEach { (idx, label) ->
                        val active = selectedTab == idx
                        Tab(
                            selected = active,
                            onClick = { selectedTab = idx },
                            text = {
                                Text(
                                    text = label,
                                    fontSize = 14.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (active) KwText else KwTextSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    // ========================================================
                    // TAB 0: KHATA LEDGER + "Statement →"
                    // ========================================================
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = KwTokens.SCREEN_PADDING_DP.dp,
                                    vertical = 12.dp
                                ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("Ledger", "लेजर"),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwText
                            )
                            if (canViewFull) {
                                Text(
                                    text = tr("Statement →", "स्टेटमेंट →"),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = KwPrimary,
                                    modifier = Modifier
                                        .clickable { activeOverlay = CustomerDetailOverlay.STATEMENT }
                                        .testTag("open_customer_statement_btn")
                                )
                            }
                        }
                    }

                    item {
                        var horizontalDragAccum by remember { mutableStateOf(0f) }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp)
                                .pointerInput(selectedTab) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { horizontalDragAccum = 0f },
                                        onHorizontalDrag = { _, dragAmount ->
                                            horizontalDragAccum += dragAmount
                                        },
                                        onDragEnd = {
                                            if (horizontalDragAccum < -90f && selectedTab < 2) {
                                                selectedTab += 1
                                            } else if (horizontalDragAccum > 90f && selectedTab > 0) {
                                                selectedTab -= 1
                                            }
                                            horizontalDragAccum = 0f
                                        }
                                    )
                                },
                            shape = RoundedCornerShape(18.dp),
                            color = KwCard,
                            border = BorderStroke(1.dp, KwBorder),
                            shadowElevation = 0.dp
                        ) {
                            if (ledgerRowsDesc.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tr("No transactions recorded yet", "अभी तक कोई लेन-देन दर्ज नहीं है"),
                                        fontSize = 14.sp,
                                        color = KwTextSecondary
                                    )
                                }
                            } else {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    ledgerRowsDesc.forEachIndexed { idx, row ->
                                        val linkedSale = remember(row.id, customerSales) {
                                            if (row.isBill) {
                                                val saleId = row.id.removePrefix("sale_")
                                                customerSales.find { it.id == saleId }
                                            } else null
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(
                                                    if (linkedSale != null) {
                                                        Modifier.clickable { selectedSaleForInspector = linkedSale }
                                                    } else Modifier
                                                )
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = shortDateFmt.format(Date(row.dateMillis)),
                                                fontSize = 13.sp,
                                                color = KwTextSecondary,
                                                modifier = Modifier.width(56.dp)
                                            )

                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = row.title,
                                                    fontSize = 15.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = KwText,
                                                    maxLines = 2
                                                )
                                                Text(
                                                    text = row.subtitle,
                                                    style = TextStyle(
                                                        fontSize = 13.sp,
                                                        fontFeatureSettings = TabularNumsFeature
                                                    ),
                                                    color = KwTextSecondary,
                                                    maxLines = 2
                                                )
                                            }

                                            Column(horizontalAlignment = Alignment.End) {
                                                val isBill = row.isBill
                                                val amt = if (isBill) row.debitUdhari else row.creditPaid
                                                Text(
                                                    text = (if (isBill) "+" else "−") + CurrencyUtils.formatInr(amt),
                                                    style = TextStyle(
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFeatureSettings = TabularNumsFeature
                                                    ),
                                                    // Neutral ink for bill debits (never ruby for non-overdue), green for repayments
                                                    color = if (isBill) KwText else KwClear,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                                Text(
                                                    text = "Bal ${CurrencyUtils.formatInr(row.runningBalance)}",
                                                    style = TextStyle(
                                                        fontSize = 12.5.sp,
                                                        fontFeatureSettings = TabularNumsFeature
                                                    ),
                                                    color = KwTextSecondary,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                        if (idx < ledgerRowsDesc.lastIndex) {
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
                    }
                }

                1 -> {
                    // ========================================================
                    // TAB 1: CUSTOMER BILLS TAB
                    // - Filter chips with live counts: All · N | Udhari · N | Paid · N
                    // - 3-column summary strip: Billed | Received | Due
                    // - Month-grouped bill cards (November 2026, October 2026)
                    // ========================================================
                    val summary = accountHistory.billsSummary

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(
                                Triple(CustomerBillFilter.ALL, tr("All", "सभी"), summary.allCount),
                                Triple(CustomerBillFilter.UDHARI, tr("Udhari", "उधारी"), summary.udhariCount),
                                Triple(CustomerBillFilter.PAID, tr("Paid", "भुगतान किया"), summary.paidCount)
                            ).forEach { (filter, label, count) ->
                                val selected = selectedBillFilter == filter
                                Surface(
                                    onClick = { selectedBillFilter = filter },
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) KwFilterActiveBg else KwRaised,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) KwFilterActiveBorder else KwBorder
                                    ),
                                    shadowElevation = 0.dp
                                ) {
                                    Text(
                                        text = "$label · $count",
                                        style = TextStyle(
                                            fontSize = 13.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontFeatureSettings = TabularNumsFeature
                                        ),
                                        color = if (selected) KwPrimary else KwTextSecondary,
                                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    // Top summary boxes (§4: when customer has payer-covered bills, show Due + Paid by payers for the month)
                    if (canViewFull) {
                        item {
                            if (summary.hasAnyPayerBill) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp)
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(16.dp),
                                        color = KwCard,
                                        border = BorderStroke(1.dp, KwBorder),
                                        shadowElevation = 0.dp
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = tr("Due", "बाकी"),
                                                fontSize = 12.sp,
                                                color = KwTextSecondary
                                            )
                                            Text(
                                                text = CurrencyUtils.formatInr(summary.totalDue),
                                                style = TextStyle(
                                                    fontSize = 18.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = TabularNumsFeature
                                                ),
                                                color = if (summary.totalDue > BigDecimal.ZERO) KwUdhari else KwText,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }

                                    Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(16.dp),
                                        color = KwCard,
                                        border = BorderStroke(1.dp, KwBorder),
                                        shadowElevation = 0.dp
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = tr("Paid by payers", "पेयर द्वारा भुगतान"),
                                                fontSize = 12.sp,
                                                color = KwTextSecondary
                                            )
                                            Text(
                                                text = CurrencyUtils.formatInr(summary.paidByPayersThisMonth),
                                                style = TextStyle(
                                                    fontSize = 18.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = TabularNumsFeature
                                                ),
                                                color = KwText,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            Text(
                                                text = tr("This month", "इस महीने"),
                                                fontSize = 11.5.sp,
                                                color = KwTextSecondary
                                            )
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp)
                                        .padding(bottom = 8.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    color = KwCard,
                                    border = BorderStroke(1.dp, KwBorder),
                                    shadowElevation = 0.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.Start,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = tr("Billed", "कुल बिल"),
                                                fontSize = 12.sp,
                                                color = KwTextSecondary
                                            )
                                            Text(
                                                text = CurrencyUtils.formatInr(summary.totalBilled),
                                                style = TextStyle(
                                                    fontSize = 17.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = TabularNumsFeature
                                                ),
                                                color = KwText,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = tr("Received", "प्राप्त"),
                                                fontSize = 12.sp,
                                                color = KwTextSecondary
                                            )
                                            Text(
                                                text = CurrencyUtils.formatInr(summary.totalReceived),
                                                style = TextStyle(
                                                    fontSize = 17.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = TabularNumsFeature
                                                ),
                                                color = KwText,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = tr("Due", "बाकी"),
                                                fontSize = 12.sp,
                                                color = KwTextSecondary
                                            )
                                            Text(
                                                text = CurrencyUtils.formatInr(summary.totalDue),
                                                style = TextStyle(
                                                    fontSize = 17.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = TabularNumsFeature
                                                ),
                                                color = if (isOverdue && summary.totalDue > BigDecimal.ZERO) KwOverdue else KwText,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val filteredBillItems = accountHistory.billsDesc.filter { item ->
                        when (selectedBillFilter) {
                            CustomerBillFilter.ALL -> true
                            CustomerBillFilter.UDHARI -> item.remainingDue > BigDecimal.ZERO
                            CustomerBillFilter.PAID -> item.remainingDue <= BigDecimal.ZERO
                        }
                    }

                    val billMonthSections = groupItemsByMonthHeader(filteredBillItems) { it.monthHeader }

                    if (filteredBillItems.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tr("No bills in this view", "इस श्रेणी में कोई बिल नहीं"),
                                    fontSize = 14.sp,
                                    color = KwTextSecondary
                                )
                            }
                        }
                    } else {
                        billMonthSections.forEach { section ->
                            item(key = "bill_month_${section.monthHeader}") {
                                Text(
                                    text = section.monthHeader,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = KwGoldText,
                                    modifier = Modifier.padding(
                                        start = KwTokens.SCREEN_PADDING_DP.dp,
                                        end = KwTokens.SCREEN_PADDING_DP.dp,
                                        top = 14.dp,
                                        bottom = 6.dp
                                    )
                                )
                            }

                            items(section.items, key = { it.bill.id }) { historyItem ->
                                val isEdited = historyItem.bill.isEdited ||
                                    historyItem.bill.items.any { editedSaleIds.contains(it.id) }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 5.dp)
                                ) {
                                    CustomerAccountBillRowCard(
                                        historyItem = historyItem,
                                        product = productMap[historyItem.bill.primarySale.productId],
                                        timeFormatted = billDateTimeFmt.format(Date(historyItem.bill.date)),
                                        isEdited = isEdited,
                                        onClick = { selectedSaleForInspector = historyItem.bill.primarySale }
                                    )
                                }
                            }
                        }

                        if (summary.hasAnyPayerBill) {
                            item(key = "payer_exclusion_note") {
                                Text(
                                    text = "Amounts paid by a payer are not added to ${customer.name}'s due.",
                                    fontSize = 12.5.sp,
                                    color = KwTextSecondary,
                                    modifier = Modifier.padding(
                                        horizontal = KwTokens.SCREEN_PADDING_DP.dp,
                                        vertical = 12.dp
                                    )
                                )
                            }
                        }
                    }
                }

                2 -> {
                    // ========================================================
                    // TAB 2: REPAYMENTS TAB
                    // - Promise date card (neutral KwCard with status pill + Set promise date CTA)
                    // - Payments received header ("₹700 · 2 payments")
                    // - Month-grouped repayment cards with green down-arrow, mode/date,
                    //   "Applied to Bill #XXXX", and Share receipt icon button
                    // ========================================================
                    val hasPromiseDate = promiseDateMillis != null && promiseDateMillis > 0L
                    val promisedAmt = customer.getPromisedAmount() ?: customer.totalUdhari

                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp)
                                .padding(top = 14.dp, bottom = 6.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = KwCard,
                            border = BorderStroke(1.dp, KwBorder),
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = tr("Promise date", "वादा तारीख"),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwText
                                    )

                                    val (pBg, pBorder, pFg, pLabel) = when {
                                        isOverdue -> Quad(
                                            KwOverduePillBg,
                                            KwOverduePillBorder,
                                            KwOverdue,
                                            "$daysLate days late"
                                        )
                                        hasPromiseDate && hasUdhari -> Quad(
                                            KwUdhariPillBg,
                                            KwUdhariPillBorder,
                                            KwUdhari,
                                            shortDateFmt.format(Date(promiseDateMillis!!))
                                        )
                                        else -> Quad(
                                            KwRaised,
                                            KwBorder,
                                            KwTextSecondary,
                                            tr("Not set", "सेट नहीं")
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = pBg,
                                        border = BorderStroke(1.dp, pBorder),
                                        shadowElevation = 0.dp
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CalendarToday,
                                                contentDescription = null,
                                                tint = pFg,
                                                modifier = Modifier.size(13.5.dp)
                                            )
                                            Text(
                                                text = pLabel,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = pFg,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }

                                val promiseBodyText = when {
                                    !hasUdhari -> tr(
                                        "No pending udhari for ${customer.name}. All bills are clear.",
                                        "${customer.name} की कोई उधारी बाकी नहीं है।"
                                    )
                                    isOverdue -> tr(
                                        "${customer.name} promised ${CurrencyUtils.formatInr(promisedAmt)} by ${shortDateFmt.format(Date(promiseDateMillis!!))}. It is now $daysLate days overdue.",
                                        "${customer.name} ने ${shortDateFmt.format(Date(promiseDateMillis!!))} तक ${CurrencyUtils.formatInr(promisedAmt)} देने का वादा किया था।"
                                    )
                                    hasPromiseDate -> tr(
                                        "${customer.name} promised to pay ${CurrencyUtils.formatInr(promisedAmt)} by ${shortDateFmt.format(Date(promiseDateMillis!!))}. You will get a reminder.",
                                        "${customer.name} ${shortDateFmt.format(Date(promiseDateMillis!!))} तक ${CurrencyUtils.formatInr(promisedAmt)} देंगे। आपको रिमाइंडर मिलेगा।"
                                    )
                                    else -> tr(
                                        "Set a date when ${customer.name} will pay the ${CurrencyUtils.formatInr(customer.totalUdhari)} udhari. You will get a reminder.",
                                        "${customer.name} ${CurrencyUtils.formatInr(customer.totalUdhari)} उधारी कब देंगे, उसकी तारीख सेट करें। आपको रिमाइंडर मिलेगा।"
                                    )
                                }

                                Text(
                                    text = promiseBodyText,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    color = KwTextSecondary
                                )

                                if (hasUdhari && canEditFull) {
                                    Surface(
                                        onClick = {
                                            val cal = Calendar.getInstance()
                                            if (promiseDateMillis != null && promiseDateMillis > 0L) {
                                                cal.timeInMillis = promiseDateMillis
                                            }
                                            DatePickerDialog(
                                                pickerThemedContext(context),
                                                { _, y, m, d ->
                                                    cal.set(y, m, d, 9, 0, 0)
                                                    val target = cal.timeInMillis
                                                    scope.launch {
                                                        try {
                                                            val updated = customer.copy(promiseDate = target)
                                                            repository.saveCustomer(updated, actorRole = currentUser?.role)
                                                            ReminderScheduler.scheduleCustomerReminder(context, updated)
                                                        } catch (e: Exception) {
                                                            Toast.makeText(
                                                                context,
                                                                e.localizedMessage ?: "Not permitted to set promise date",
                                                                Toast.LENGTH_LONG
                                                            ).show()
                                                        }
                                                    }
                                                },
                                                cal.get(Calendar.YEAR),
                                                cal.get(Calendar.MONTH),
                                                cal.get(Calendar.DAY_OF_MONTH)
                                            ).show()
                                        },
                                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                                        color = KwRaised,
                                        border = BorderStroke(1.dp, KwBorder),
                                        shadowElevation = 0.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(46.dp)
                                            .testTag("set_promise_date_btn")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CalendarToday,
                                                contentDescription = null,
                                                tint = KwText,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (hasPromiseDate) {
                                                    tr("Change promise date", "वादा तारीख बदलें")
                                                } else {
                                                    tr("Set promise date", "वादा तारीख सेट करें")
                                                },
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = KwText,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val repaymentCount = accountHistory.repaymentsDesc.size
                    val repaymentCountWord = if (repaymentCount == 1) "payment" else "payments"

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = KwTokens.SCREEN_PADDING_DP.dp,
                                    end = KwTokens.SCREEN_PADDING_DP.dp,
                                    top = 14.dp,
                                    bottom = 4.dp
                                ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("Payments received", "प्राप्त भुगतान"),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwText
                            )
                            Text(
                                text = "${CurrencyUtils.formatInr(accountHistory.totalRepaymentsReceived)} · $repaymentCount $repaymentCountWord",
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = KwTextSecondary
                            )
                        }
                    }

                    val repaymentMonthSections = groupItemsByMonthHeader(accountHistory.repaymentsDesc) { it.monthHeader }

                    if (accountHistory.repaymentsDesc.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tr("No repayments received yet", "अभी तक कोई भुगतान प्राप्त नहीं हुआ"),
                                    fontSize = 14.sp,
                                    color = KwTextSecondary
                                )
                            }
                        }
                    } else {
                        repaymentMonthSections.forEach { section ->
                            item(key = "repayment_month_${section.monthHeader}") {
                                Text(
                                    text = section.monthHeader,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = KwGoldText,
                                    modifier = Modifier.padding(
                                        start = KwTokens.SCREEN_PADDING_DP.dp,
                                        end = KwTokens.SCREEN_PADDING_DP.dp,
                                        top = 10.dp,
                                        bottom = 6.dp
                                    )
                                )
                            }

                            items(section.items, key = { it.payment.id }) { repItem ->
                                val pay = repItem.payment
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 5.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    color = KwCard,
                                    border = BorderStroke(1.dp, KwBorder),
                                    shadowElevation = 0.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(KwClearPillBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ArrowDownward,
                                                contentDescription = null,
                                                tint = KwClear,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = CurrencyUtils.formatInr(pay.amount),
                                                style = TextStyle(
                                                    fontSize = 17.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = TabularNumsFeature
                                                ),
                                                color = KwText,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            Text(
                                                text = "${repItem.modeLabel} · ${billDateTimeFmt.format(Date(pay.date))}",
                                                fontSize = 13.sp,
                                                color = KwTextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (!repItem.appliedToLabel.isNullOrBlank()) {
                                                Text(
                                                    text = repItem.appliedToLabel,
                                                    fontSize = 13.sp,
                                                    color = KwTextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    val receiptObj = RecordedRepaymentReceipt(
                                                        receiptNumber = repItem.receiptCode,
                                                        customerName = customer.name,
                                                        customerPhone = customer.phone,
                                                        amountReceived = pay.amount,
                                                        outstandingBefore = customer.totalUdhari.add(pay.amount),
                                                        balanceNow = customer.totalUdhari,
                                                        paymentMode = repItem.modeLabel,
                                                        newPromiseDateMillis = customer.promiseDate
                                                    )
                                                    shareReceiptViaWhatsApp(context, receiptObj, shopName)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Share,
                                                contentDescription = tr("Share receipt", "रसीद भेजें"),
                                                tint = KwTextSecondary,
                                                modifier = Modifier.size(20.dp)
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

        // ====================================================================
        // STICKY BOTTOM ACTION BAR ON BILLS & REPAYMENTS TABS
        // Matches mockups: Collect udhari (single green CTA) | New bill (raised)
        // ====================================================================
        if (selectedTab != 0 && canViewFull) {
            HorizontalDivider(color = KwBorder, thickness = 1.dp)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = KwBg,
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canAccessCollections) {
                        KwPrimaryButton(
                            text = tr("Collect udhari", "उधारी वसूलें"),
                            onClick = { activeOverlay = CustomerDetailOverlay.COLLECT_UDHARI },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("collect_payment_btn")
                        )
                    }

                    Surface(
                        onClick = onNavigateToNewBill,
                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                        color = KwRaised,
                        border = BorderStroke(1.dp, KwBorder),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(KwTokens.BUTTON_HEIGHT_DP.dp)
                            .testTag("customer_new_bill_btn")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = tr("New bill", "नया बिल"),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwText,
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
}

private data class StatusPillSpec(
    val bg: androidx.compose.ui.graphics.Color,
    val border: androidx.compose.ui.graphics.Color,
    val fg: androidx.compose.ui.graphics.Color,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

/**
 * Dedicated bill row card for Customer Account -> Bills tab:
 * - Top row: Bill # + date/time stacked on left, total amount on right.
 * - Middle row: Full product name (+ N item/items) wrapping cleanly without repeating customer name.
 * - Bottom row: Payment summary ("Paid ₹1,000 · Cash" or "Paid ₹140 · ₹700 collected later")
 *   paired with semantic status pill ("Udhari ₹515", "Cleared", "Paid", or "Overdue ₹515").
 */
@Composable
private fun CustomerAccountBillRowCard(
    historyItem: CustomerBillHistoryItem,
    product: Product?,
    timeFormatted: String,
    isEdited: Boolean,
    onClick: () -> Unit
) {
    val bill = historyItem.bill
    val productSummary = remember(bill, product) {
        formatCustomerBillProductSummary(bill, product)
    }
    val paymentCaption = remember(historyItem) {
        formatCustomerBillPaymentCaption(historyItem)
    }

    val badgeSpec = when (historyItem.displayStatus) {
        CustomerBillDisplayStatus.OVERDUE -> StatusPillSpec(
            bg = KwOverduePillBg,
            border = KwOverduePillBorder,
            fg = KwOverdue,
            label = "Overdue ${CurrencyUtils.formatInr(historyItem.remainingDue)}",
            icon = Icons.Default.Warning
        )
        CustomerBillDisplayStatus.UDHARI -> StatusPillSpec(
            bg = KwUdhariPillBg,
            border = KwUdhariPillBorder,
            fg = KwUdhari,
            label = "Udhari ${CurrencyUtils.formatInr(historyItem.remainingDue)}",
            icon = Icons.Outlined.Schedule
        )
        CustomerBillDisplayStatus.CLEARED_LATER -> StatusPillSpec(
            bg = KwClearPillBg,
            border = KwClearPillBorder,
            fg = KwClear,
            label = tr("Cleared", "क्लियर"),
            icon = Icons.Default.Check
        )
        CustomerBillDisplayStatus.PAID_UPFRONT -> StatusPillSpec(
            bg = KwClearPillBg,
            border = KwClearPillBorder,
            fg = KwClear,
            label = tr("Paid", "भुगतान"),
            icon = Icons.Default.Check
        )
        CustomerBillDisplayStatus.RETURNED -> StatusPillSpec(
            bg = KwUdhariPillBg,
            border = KwUdhariPillBorder,
            fg = KwUdhari,
            label = tr("Returned", "वापसी"),
            icon = Icons.Outlined.Schedule
        )
        CustomerBillDisplayStatus.CANCELLED -> StatusPillSpec(
            bg = KwRaised,
            border = KwBorder,
            fg = KwTextSecondary,
            label = tr("Cancelled", "रद्द"),
            icon = Icons.Outlined.Schedule
        )
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_bill_card_${bill.id}"),
        shape = RoundedCornerShape(16.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top row: Bill # + date/time on left | Total amount on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Bill #${historyItem.shortBillNo}",
                            style = TextStyle(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumsFeature
                            ),
                            color = KwText,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (isEdited) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = KwRaised,
                                border = BorderStroke(1.dp, KwBorder),
                                shadowElevation = 0.dp
                            ) {
                                Text(
                                    text = tr("Edited", "संपादित"),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwTextSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = timeFormatted,
                        fontSize = 12.5.sp,
                        color = KwTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = CurrencyUtils.formatInr(bill.totalSalePrice),
                    style = TextStyle(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = TabularNumsFeature
                    ),
                    color = KwText,
                    maxLines = 1,
                    softWrap = false
                )
            }

            // Middle line: Product summary (no repeated customer name, wraps cleanly)
            Text(
                text = productSummary,
                style = TextStyle(
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                ).forBilingualText(productSummary),
                color = KwText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Bottom row: Payment details caption on left | Semantic status pill on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = paymentCaption,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontFeatureSettings = TabularNumsFeature
                    ),
                    color = KwTextSecondary,
                    maxLines = 2,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                )

                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeSpec.bg,
                    border = BorderStroke(1.dp, badgeSpec.border),
                    shadowElevation = 0.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = badgeSpec.icon,
                            contentDescription = null,
                            tint = badgeSpec.fg,
                            modifier = Modifier.size(13.5.dp)
                        )
                        Text(
                            text = badgeSpec.label,
                            style = TextStyle(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumsFeature
                            ),
                            color = badgeSpec.fg,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun sendWhatsAppToCustomer(
    context: android.content.Context,
    rawPhone: String,
    message: String
) {
    val digits = rawPhone.filter { it.isDigit() }
    val formattedPhone = if (digits.length == 10) "91$digits" else digits
    val uri = if (formattedPhone.isNotBlank()) {
        Uri.parse("https://api.whatsapp.com/send?phone=$formattedPhone&text=${Uri.encode(message)}")
    } else {
        Uri.parse("https://api.whatsapp.com/send?text=${Uri.encode(message)}")
    }
    val launched = safeStartActivity(
        context,
        Intent(Intent.ACTION_VIEW, uri),
        "WhatsApp not available"
    )
    if (!launched) {
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        safeStartActivity(
            context,
            Intent.createChooser(share, "Share on WhatsApp"),
            "No app found to share message"
        )
    }
}

private fun shareReceiptViaWhatsApp(
    context: android.content.Context,
    receipt: RecordedRepaymentReceipt,
    shopName: String
) {
    val msg = buildString {
        appendLine("*$shopName — Payment Receipt #${receipt.receiptNumber}*")
        appendLine("Customer: ${receipt.customerName}")
        appendLine("Amount Received: ${CurrencyUtils.formatInr(receipt.amountReceived)} (${receipt.paymentMode})")
        appendLine("Outstanding Before: ${CurrencyUtils.formatInr(receipt.outstandingBefore)}")
        appendLine("Balance Now: ${CurrencyUtils.formatInr(receipt.balanceNow)}")
    }
    sendWhatsAppToCustomer(context, receipt.customerPhone, msg)
}
