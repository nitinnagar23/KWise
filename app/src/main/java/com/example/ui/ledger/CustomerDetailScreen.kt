package com.example.ui.ledger

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.model.Customer
import com.example.model.GroupedSaleBill
import com.example.model.Permission
import com.example.model.Product
import com.example.model.SaleEntry
import com.example.model.User
import com.example.model.buildConsolidatedBillNoMap
import com.example.model.can
import com.example.model.canEditCustomerBasic
import com.example.model.groupSalesIntoBills
import com.example.reminder.ReminderScheduler
import com.example.reports.ReportExportBuilders
import com.example.ui.billing.PayerLogic
import com.example.ui.bills.UnifiedBillInspectorOverlay
import com.example.ui.components.DeleteCustomerConfirmationDialog
import com.example.ui.components.KwFilterChip
import com.example.ui.components.KwPrimaryButton
import com.example.ui.components.KwSecondaryButton
import com.example.ui.components.normalizeDisplayName
import com.example.ui.reports.PayerStatementScreen
import com.example.ui.settings.SettingsExtraPrefsStore
import com.example.ui.settings.renderReminderMessageFromTemplate
import com.example.ui.settings.sendRenderedCustomerReminder
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwClearPillBg
import com.example.ui.theme.KwClearPillBorder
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
import java.util.Calendar
import java.util.Locale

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
 * Customer Profile screen (opened from Ledger -> Customers).
 *
 * Structure is identical across all three tabs (Khata, Bills, Repayments):
 *  - Compact header: Back | Uniform soft-green avatar | Wrapped name + Relation · Village | Call, WhatsApp, Edit (or Add phone)
 *  - Summary card: Status icon + Outstanding amount (with eye toggle) | Promise date line | Credit limit bar (only when due > 0)
 *  - Collapsed Details section (closed by default): Mobile, Village, Credit limit & auto-block, Trust score (tappable explanation)
 *  - Tabs: Khata | Bills | Repayments
 *  - Pinned bottom actions on every tab: Collect udhari (disabled when balance is ₹0) | New bill
 */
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

    val nowMillis = remember(customer.promiseDate, customer.totalUdhari, sales.size, payments.size) {
        System.currentTimeMillis()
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
        PayerLogic.isCustomerAPayer(customerId, sales)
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

    val customerInsight = remember(customer, customerSales, customerPayments, nowMillis) {
        ShopAnalytics.computeCustomerInsights(
            listOf(customer),
            customerSales,
            customerPayments,
            nowMillis
        ).firstOrNull()
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Khata, 1 = Bills, 2 = Repayments
    var selectedBillFilter by remember { mutableStateOf(CustomerBillFilter.ALL) }
    var activeOverlay by remember { mutableStateOf(CustomerDetailOverlay.NONE) }
    var lastRecordedReceipt by remember { mutableStateOf<RecordedRepaymentReceipt?>(null) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var selectedSaleForInspector by remember { mutableStateOf<SaleEntry?>(null) }
    var selectedRepaymentForReceipt by remember { mutableStateOf<CustomerRepaymentHistoryItem?>(null) }
    var showOpeningBalanceDialog by remember { mutableStateOf(false) }
    var showTrustScoreDialog by remember { mutableStateOf(false) }
    var detailsExpanded by rememberSaveable { mutableStateOf(false) }
    var maskAmounts by rememberSaveable { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val isHeaderCompact by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 56
        }
    }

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
    val displayCustomerName = normalizeDisplayName(customer.name)

    // Full-screen overlays
    when (activeOverlay) {
        CustomerDetailOverlay.STATEMENT -> {
            if (isPayerCustomer) {
                val shopHeader = remember(settings) {
                    ReportExportBuilders.buildShopHeader(settings)
                }
                PayerStatementScreen(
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
                    val normalizedMode = formatBillPaymentModeLabel(mode)
                    val taggedNote = if (noteText.isNotBlank()) "[$normalizedMode] $noteText" else "[$normalizedMode] Paid at shop"
                    scope.launch {
                        try {
                            val savedPayment = repository.recordPayment(
                                customerId = customer.id,
                                amount = amount,
                                note = taggedNote,
                                paymentMode = normalizedMode,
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
                                customerName = displayCustomerName,
                                customerPhone = customer.phone,
                                amountReceived = amount,
                                outstandingBefore = beforeBal,
                                balanceNow = liveAfterBal,
                                paymentMode = normalizedMode,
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
                    customerName = displayCustomerName,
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
                                Toast.makeText(
                                    context,
                                    e.message ?: "Cannot delete payer with open due",
                                    Toast.LENGTH_LONG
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

    val hasUdhari = customer.totalUdhari > BigDecimal.ZERO
    val promiseDateMillis = customer.promiseDate
    val promiseState = remember(hasUdhari, promiseDateMillis, nowMillis) {
        formatProfilePromiseLine(
            hasUdhari = hasUdhari,
            promiseDateMillis = promiseDateMillis,
            nowMillis = nowMillis,
            locale = Locale.getDefault()
        )
    }
    val isOverdue = promiseState is ProfilePromiseState.Overdue

    // Summary status spec: distinct shape + color + screen-reader contentDescription
    val summaryStatusIcon = when {
        isOverdue -> Icons.Default.Warning
        hasUdhari -> Icons.Outlined.Schedule
        else -> Icons.Default.CheckCircle
    }
    val summaryStatusTint = when {
        isOverdue -> KwOverdue
        hasUdhari -> KwUdhari
        else -> KwClear
    }
    val summaryStatusDescription = when {
        isOverdue -> tr("Overdue", "देरी")
        hasUdhari -> tr("Udhari due", "उधारी बाकी")
        else -> tr("Clear", "क्लियर")
    }
    val outstandingInkColor = when {
        isOverdue -> KwOverdue
        hasUdhari -> KwText
        else -> KwTextMuted
    }

    val taggedPhones = remember(customer) { customer.getTaggedPhones() }
    val primaryPhoneNumber = remember(taggedPhones, customer.phone) {
        taggedPhones.firstOrNull()?.number?.takeIf { it.isNotBlank() } ?: customer.phone.trim()
    }
    val headerSubtitle = remember(customer.fatherName, customer.village) {
        formatContactDirectorySubLine(customer)
    }

    val groupedCustomerBills = remember(customerSales) {
        groupSalesIntoBills(customerSales, descending = true)
    }
    val billById = remember(groupedCustomerBills) {
        val map = HashMap<String, GroupedSaleBill>()
        groupedCustomerBills.forEach { bill ->
            map[bill.id] = bill
            bill.items.forEach { sale -> map[sale.id] = bill }
        }
        map
    }
    val payerSaleById = remember(payerCoveredSales) {
        payerCoveredSales.associateBy { it.id }
    }

    val accountHistory = remember(customer, groupedCustomerBills, customerPayments, billNoMap, isOverdue, customersById, nowMillis) {
        buildCustomerAccountHistory(
            customer = customer,
            groupedBills = groupedCustomerBills,
            payments = customerPayments,
            billNoMap = billNoMap,
            isCustomerOverdue = isOverdue,
            customersById = customersById,
            nowMillis = nowMillis
        )
    }
    val repaymentById = remember(accountHistory.repaymentsDesc) {
        accountHistory.repaymentsDesc.associateBy { it.payment.id }
    }

    val openPromiseDatePicker: () -> Unit = {
        val cal = Calendar.getInstance()
        if (promiseDateMillis != null && promiseDateMillis > 0L) {
            cal.timeInMillis = promiseDateMillis
        }
        DatePickerDialog(
            pickerThemedContext(context),
            { _, y, m, d ->
                cal.set(y, m, d, 9, 0, 0)
                cal.set(Calendar.MILLISECOND, 0)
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
    }

    val openReminderMessage: (String, String) -> Unit = { targetPhone, channelOverride ->
        val extraPrefs = SettingsExtraPrefsStore(context)
        val isHindi = settings?.language == "hi"
        val templateId = if (isOverdue) "overdue_notice" else "due_reminder"
        val amtFormatted = CurrencyUtils.formatInr(customer.totalUdhari)
        val promiseFormatted = promiseDateMillis?.takeIf { it > 0L }?.let {
            formatProfileDate(it, nowMillis, alwaysShowYear = false, locale = Locale.getDefault())
        } ?: if (isHindi) "आज" else "today"
        val rendered = renderReminderMessageFromTemplate(
            extraPrefs = extraPrefs,
            templateId = templateId,
            isHindi = isHindi,
            customerName = displayCustomerName,
            amountFormatted = amtFormatted,
            promiseDateFormatted = promiseFormatted,
            balanceFormatted = amtFormatted,
            shopName = shopName,
            shopUpi = shopUpi
        )
        sendRenderedCustomerReminder(
            context = context,
            phone = targetPhone,
            renderedMessage = rendered,
            channel = channelOverride
        )
    }

    // Dialogs for row taps & Trust score explanation
    selectedRepaymentForReceipt?.let { repItem ->
        RepaymentReceiptDialog(
            repItem = repItem,
            customerName = displayCustomerName,
            currentBalance = customer.totalUdhari,
            nowMillis = nowMillis,
            masked = maskAmounts,
            onShareReceipt = {
                val receiptObj = RecordedRepaymentReceipt(
                    receiptNumber = repItem.receiptCode,
                    customerName = displayCustomerName,
                    customerPhone = primaryPhoneNumber,
                    amountReceived = repItem.payment.amount,
                    outstandingBefore = customer.totalUdhari.add(repItem.payment.amount),
                    balanceNow = customer.totalUdhari,
                    paymentMode = repItem.modeLabel,
                    newPromiseDateMillis = if (hasUdhari) customer.promiseDate else null
                )
                shareReceiptViaWhatsApp(context, receiptObj, shopName)
            },
            onDismiss = { selectedRepaymentForReceipt = null }
        )
    }

    if (showOpeningBalanceDialog) {
        OpeningBalanceInfoDialog(
            openingAmount = customer.getOpeningUdhari(),
            recordedAtMillis = customer.createdAt,
            masked = maskAmounts,
            onDismiss = { showOpeningBalanceDialog = false }
        )
    }

    if (showTrustScoreDialog) {
        TrustScoreExplanationDialog(
            score = customerInsight?.trustScore ?: 75,
            badge = customerInsight?.trustBadge ?: "Good",
            explanationLines = computeCustomerTrustExplanation(customerInsight),
            onDismiss = { showTrustScoreDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KwBg)
    ) {
        // ====================================================================
        // UNIFIED HEADER (same on all 3 tabs, compact when scrolled)
        // ====================================================================
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = KwBg,
            shadowElevation = 0.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = KwTokens.SCREEN_PADDING_DP.dp,
                            vertical = if (isHeaderCompact) 6.dp else 10.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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

                    // Small uniform soft-green avatar for every customer
                    Box(
                        modifier = Modifier
                            .size(if (isHeaderCompact) 32.dp else 38.dp)
                            .clip(CircleShape)
                            .background(KwClearPillBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = customer.getInitials(),
                            fontSize = if (isHeaderCompact) 12.sp else 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwClear,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = displayCustomerName,
                            style = TextStyle(
                                fontSize = if (isHeaderCompact) 16.sp else 18.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = if (isHeaderCompact) 20.sp else 23.sp
                            ).forBilingualText(displayCustomerName),
                            color = KwText,
                            maxLines = if (isHeaderCompact) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("compact_header_customer_name")
                        )
                        if (!isHeaderCompact && headerSubtitle.isNotBlank()) {
                            Text(
                                text = headerSubtitle,
                                fontSize = 12.5.sp,
                                lineHeight = 16.sp,
                                color = KwTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Header actions: Call, WhatsApp, Edit (or Add phone when missing)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (primaryPhoneNumber.isNotBlank()) {
                            HeaderIconButton(
                                icon = Icons.Outlined.Call,
                                contentDescription = tr("Call customer", "ग्राहक को कॉल करें"),
                                tint = KwText,
                                testTagName = "customer_header_call_btn",
                                onClick = {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$primaryPhoneNumber"))
                                    safeStartActivity(context, intent, "No phone app available")
                                }
                            )
                            HeaderIconButton(
                                icon = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = tr("WhatsApp customer", "व्हाट्सएप संदेश"),
                                tint = KwPrimary,
                                testTagName = "send_hindi_whatsapp_reminder_btn",
                                onClick = {
                                    openReminderMessage(primaryPhoneNumber, "WhatsApp")
                                }
                            )
                        } else if (canEditBasic) {
                            Surface(
                                onClick = { activeOverlay = CustomerDetailOverlay.EDIT_CUSTOMER },
                                shape = RoundedCornerShape(12.dp),
                                color = KwRaised,
                                border = BorderStroke(1.dp, KwBorder),
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = KwTokens.MIN_TAP_AREA_DP.dp)
                                    .testTag("customer_add_phone_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Call,
                                        contentDescription = null,
                                        tint = KwPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = tr("Add phone", "नंबर जोड़ें"),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwPrimary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        if (canEditBasic) {
                            HeaderIconButton(
                                icon = Icons.Outlined.Edit,
                                contentDescription = tr("Edit customer", "ग्राहक संपादित करें"),
                                tint = KwText,
                                testTagName = "edit_customer_btn",
                                onClick = { activeOverlay = CustomerDetailOverlay.EDIT_CUSTOMER }
                            )
                        }
                    }
                }
                if (isHeaderCompact) {
                    HorizontalDivider(color = KwBorder, thickness = 1.dp)
                }
            }
        }

        // ====================================================================
        // SCROLLABLE BODY (same Summary card, collapsed Details, Tabs on all 3)
        // ====================================================================
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "profile_summary_and_tabs") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // --------------------------------------------------------
                    // UNIFIED SUMMARY CARD (identical on all 3 tabs)
                    // --------------------------------------------------------
                    if (canViewFull) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp)
                                .padding(top = 4.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = KwCard,
                            border = BorderStroke(1.dp, KwBorder),
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Line 1: Status icon + Outstanding amount + Eye toggle
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = summaryStatusIcon,
                                            contentDescription = summaryStatusDescription,
                                            tint = summaryStatusTint,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Text(
                                            text = formatMaskedInr(customer.totalUdhari, maskAmounts),
                                            style = TextStyle(
                                                fontSize = 30.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = TabularNumsFeature
                                            ),
                                            color = outstandingInkColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.testTag("customer_outstanding_amount")
                                        )
                                    }

                                    // Eye toggle button (>= 48dp tap target)
                                    Box(
                                        modifier = Modifier
                                            .size(KwTokens.MIN_TAP_AREA_DP.dp)
                                            .clip(CircleShape)
                                            .clickable { maskAmounts = !maskAmounts }
                                            .testTag("customer_mask_amount_toggle"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (maskAmounts) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                            contentDescription = if (maskAmounts) {
                                                tr("Show amounts", "राशि दिखाएं")
                                            } else {
                                                tr("Hide amounts", "राशि छिपाएं")
                                            },
                                            tint = KwTextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                // Line 2: Promise date line (hidden completely when no udhari)
                                when (promiseState) {
                                    ProfilePromiseState.Hidden -> Unit
                                    is ProfilePromiseState.Promised -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 32.dp)
                                                .then(
                                                    if (canEditFull) {
                                                        Modifier.clickable { openPromiseDatePicker() }
                                                    } else Modifier
                                                )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CalendarToday,
                                                contentDescription = tr("Promise date", "वादा तारीख"),
                                                tint = KwTextSecondary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = tr("Promised ${promiseState.dateLabel}", "वादा ${promiseState.dateLabel}"),
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = KwTextSecondary,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                    is ProfilePromiseState.Overdue -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 32.dp)
                                                .then(
                                                    if (canEditFull) {
                                                        Modifier.clickable { openPromiseDatePicker() }
                                                    } else Modifier
                                                )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CalendarToday,
                                                contentDescription = tr("Overdue promise date", "देरी वाली वादा तारीख"),
                                                tint = KwOverdue,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = promiseState.label,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = KwOverdue,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                    ProfilePromiseState.NoDate -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = tr("No date set", "तारीख सेट नहीं"),
                                                fontSize = 13.5.sp,
                                                color = KwTextSecondary
                                            )
                                            if (canEditFull) {
                                                TextButton(
                                                    onClick = openPromiseDatePicker,
                                                    modifier = Modifier
                                                        .defaultMinSize(minHeight = KwTokens.MIN_TAP_AREA_DP.dp)
                                                        .testTag("summary_set_promise_date_btn")
                                                ) {
                                                    Text(
                                                        text = tr("Set date", "तारीख सेट करें"),
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = KwPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Credit limit bar: shown ONLY when balance > ₹0 and a credit limit is configured
                                if (hasUdhari && customer.creditLimit > BigDecimal.ZERO) {
                                    val progressRatio = (customer.totalUdhari.toFloat() / customer.creditLimit.toFloat())
                                        .coerceIn(0.03f, 1f)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 2.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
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
                                        Text(
                                            text = "${formatMaskedInr(customer.totalUdhari, maskAmounts)} of ${formatMaskedInr(customer.creditLimit, maskAmounts)} limit",
                                            style = TextStyle(
                                                fontSize = 12.5.sp,
                                                fontFeatureSettings = TabularNumsFeature
                                            ),
                                            color = KwTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // --------------------------------------------------------
                    // COLLAPSED DETAILS SECTION (no data visible until opened)
                    // --------------------------------------------------------
                    Surface(
                        onClick = { detailsExpanded = !detailsExpanded },
                        color = KwBg,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp)
                            .defaultMinSize(minHeight = KwTokens.MIN_TAP_AREA_DP.dp)
                            .testTag("customer_details_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = tr("Details", "विवरण"),
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwTextSecondary
                            )
                            Icon(
                                imageVector = if (detailsExpanded) {
                                    Icons.Default.KeyboardArrowDown
                                } else {
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight
                                },
                                contentDescription = if (detailsExpanded) {
                                    tr("Collapse details", "विवरण छुपाएं")
                                } else {
                                    tr("Expand details", "विवरण खोलें")
                                },
                                tint = KwTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = detailsExpanded) {
                        CustomerDetailsExpandedCard(
                            customer = customer,
                            taggedPhones = taggedPhones,
                            trustScore = customerInsight?.trustScore ?: 75,
                            trustBadge = customerInsight?.trustBadge ?: "Good",
                            canEditBasic = canEditBasic,
                            onCall = { phone ->
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                safeStartActivity(context, intent, "No phone app available")
                            },
                            onWhatsApp = { phone ->
                                openReminderMessage(phone, "WhatsApp")
                            },
                            onAddPhone = { activeOverlay = CustomerDetailOverlay.EDIT_CUSTOMER },
                            onOpenTrustExplanation = { showTrustScoreDialog = true }
                        )
                    }

                    // --------------------------------------------------------
                    // TABS: Khata | Bills | Repayments
                    // --------------------------------------------------------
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
                                modifier = Modifier.defaultMinSize(minHeight = KwTokens.MIN_TAP_AREA_DP.dp),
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
            }

            when (selectedTab) {
                0 -> {
                    // ========================================================
                    // TAB 0: KHATA (newest first, date with year, Added/Received,
                    // every row opens its bill or receipt, Statement link)
                    // ========================================================
                    item(key = "khata_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = KwTokens.SCREEN_PADDING_DP.dp,
                                    vertical = 6.dp
                                ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("Ledger", "लेजर"),
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwText
                            )
                            if (canViewFull) {
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = KwTokens.MIN_TAP_AREA_DP.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { activeOverlay = CustomerDetailOverlay.STATEMENT }
                                        .padding(horizontal = 8.dp)
                                        .testTag("open_customer_statement_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tr("Statement →", "स्टेटमेंट →"),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwPrimary
                                    )
                                }
                            }
                        }
                    }

                    item(key = "khata_rows_card") {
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
                                        text = tr("No transactions yet", "अभी तक कोई लेन-देन नहीं"),
                                        fontSize = 14.sp,
                                        color = KwTextSecondary
                                    )
                                }
                            } else {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    ledgerRowsDesc.forEachIndexed { idx, row ->
                                        val linkedBill = if (row.id.startsWith("sale_")) {
                                            billById[row.id.removePrefix("sale_")]
                                        } else null
                                        val linkedPayerSale = if (row.id.startsWith("payer_sale_")) {
                                            payerSaleById[row.id.removePrefix("payer_sale_")]
                                        } else null
                                        val linkedRepayment = if (row.id.startsWith("pay_")) {
                                            repaymentById[row.id.removePrefix("pay_")]
                                        } else null
                                        val display = formatKhataEventDisplay(
                                            row = row,
                                            paidBillTotal = linkedBill?.totalSalePrice,
                                            paidBillMode = linkedBill?.primarySale?.paymentMode,
                                            masked = maskAmounts
                                        )
                                        val dateWithYear = formatProfileDate(
                                            dateMillis = row.dateMillis,
                                            nowMillis = nowMillis,
                                            alwaysShowYear = true,
                                            locale = Locale.getDefault()
                                        )

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 56.dp)
                                                .clickable {
                                                    when {
                                                        linkedBill != null -> selectedSaleForInspector = linkedBill.primarySale
                                                        linkedPayerSale != null -> selectedSaleForInspector = linkedPayerSale
                                                        linkedRepayment != null -> selectedRepaymentForReceipt = linkedRepayment
                                                        row.id.startsWith("opening_") -> showOpeningBalanceDialog = true
                                                    }
                                                }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = display.headline,
                                                    style = TextStyle(
                                                        fontSize = 14.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFeatureSettings = TabularNumsFeature
                                                    ).forBilingualText(display.headline),
                                                    color = when {
                                                        display.isPaymentReceived -> KwClear
                                                        display.isFullyPaidBill -> KwTextSecondary
                                                        else -> KwText
                                                    },
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = dateWithYear,
                                                    fontSize = 12.5.sp,
                                                    color = KwTextSecondary,
                                                    maxLines = 1
                                                )
                                            }

                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "Bal ${formatMaskedInr(row.runningBalance, maskAmounts)}",
                                                    style = TextStyle(
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontFeatureSettings = TabularNumsFeature
                                                    ),
                                                    color = KwText,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                                Text(
                                                    text = when {
                                                        linkedBill != null || linkedPayerSale != null -> tr("View bill", "बिल देखें")
                                                        linkedRepayment != null -> tr("View receipt", "रसीद देखें")
                                                        else -> tr("Details", "विवरण")
                                                    },
                                                    fontSize = 11.5.sp,
                                                    color = KwPrimary,
                                                    maxLines = 1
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
                    // TAB 1: BILLS (consistent KwFilterChip, Due-only summary
                    // card, month total beside heading, 1-line items, clean pill)
                    // ========================================================
                    val summary = accountHistory.billsSummary

                    item(key = "bills_filter_chips") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KwFilterChip(
                                label = "${tr("All", "सभी")} · ${summary.allCount}",
                                selected = selectedBillFilter == CustomerBillFilter.ALL,
                                onClick = { selectedBillFilter = CustomerBillFilter.ALL }
                            )
                            KwFilterChip(
                                label = "${tr("Udhari", "उधारी")} · ${summary.udhariCount}",
                                selected = selectedBillFilter == CustomerBillFilter.UDHARI,
                                onClick = { selectedBillFilter = CustomerBillFilter.UDHARI }
                            )
                            KwFilterChip(
                                label = "${tr("Paid", "भुगतान")} · ${summary.paidCount}",
                                selected = selectedBillFilter == CustomerBillFilter.PAID,
                                onClick = { selectedBillFilter = CustomerBillFilter.PAID }
                            )
                        }
                    }

                    if (canViewFull) {
                        item(key = "bills_summary") {
                            if (summary.totalDue > BigDecimal.ZERO) {
                                if (summary.hasAnyPayerBill) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp)
                                            .padding(bottom = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        SummaryMetricTile(
                                            modifier = Modifier.weight(1f),
                                            label = tr("Due", "बाकी"),
                                            value = formatMaskedInr(summary.totalDue, maskAmounts),
                                            valueColor = if (isOverdue) KwOverdue else KwText
                                        )
                                        SummaryMetricTile(
                                            modifier = Modifier.weight(1f),
                                            label = tr("Paid by payers", "पेयर द्वारा भुगतान"),
                                            value = formatMaskedInr(summary.paidByPayersThisMonth, maskAmounts),
                                            valueColor = KwText,
                                            subLabel = tr("This month", "इस महीने")
                                        )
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
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            SummaryMetricColumn(
                                                modifier = Modifier.weight(1f),
                                                label = tr("Billed", "कुल बिल"),
                                                value = formatMaskedInr(summary.totalBilled, maskAmounts),
                                                valueColor = KwText,
                                                alignment = Alignment.Start
                                            )
                                            SummaryMetricColumn(
                                                modifier = Modifier.weight(1f),
                                                label = tr("Received", "प्राप्त"),
                                                value = formatMaskedInr(summary.totalReceived, maskAmounts),
                                                valueColor = KwText,
                                                alignment = Alignment.CenterHorizontally
                                            )
                                            SummaryMetricColumn(
                                                modifier = Modifier.weight(1f),
                                                label = tr("Due", "बाकी"),
                                                value = formatMaskedInr(summary.totalDue, maskAmounts),
                                                valueColor = if (isOverdue) KwOverdue else KwText,
                                                alignment = Alignment.End
                                            )
                                        }
                                    }
                                }
                            } else if (summary.allCount > 0) {
                                val billWord = if (summary.allCount == 1) tr("bill", "बिल") else tr("bills", "बिल")
                                val oneLineText = if (summary.hasAnyPayerBill) {
                                    "${summary.allCount} $billWord · ${formatMaskedInr(summary.totalBilled, maskAmounts)} · ${tr("Settled", "निपटारा")}"
                                } else {
                                    "${summary.allCount} $billWord · ${formatMaskedInr(summary.totalBilled, maskAmounts)} ${tr("billed", "कुल")} · ${tr("All paid", "सब भुगतान")}"
                                }
                                Text(
                                    text = oneLineText,
                                    style = TextStyle(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFeatureSettings = TabularNumsFeature
                                    ),
                                    color = KwTextSecondary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp)
                                        .padding(bottom = 6.dp)
                                )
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
                        item(key = "bills_empty") {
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
                            val monthTotal = computeBillSectionTotal(section.items)
                            item(key = "bill_month_${section.monthHeader}") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = KwTokens.SCREEN_PADDING_DP.dp,
                                            end = KwTokens.SCREEN_PADDING_DP.dp,
                                            top = 14.dp,
                                            bottom = 6.dp
                                        ),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = section.monthHeader,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwGoldText
                                    )
                                    Text(
                                        text = formatMaskedInr(monthTotal, maskAmounts),
                                        style = TextStyle(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = TabularNumsFeature
                                        ),
                                        color = KwTextSecondary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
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
                                        timeFormatted = formatProfileDateTime(historyItem.bill.date, nowMillis),
                                        isEdited = isEdited,
                                        masked = maskAmounts,
                                        onClick = { selectedSaleForInspector = historyItem.bill.primarySale }
                                    )
                                }
                            }
                        }

                        if (summary.hasAnyPayerBill) {
                            item(key = "payer_exclusion_note") {
                                Text(
                                    text = "Amounts paid by a payer are not added to $displayCustomerName's due.",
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
                    // TAB 2: REPAYMENTS (hide promise card when no udhari,
                    // cleared bills with dates, labeled "Share receipt",
                    // empty state "No payments yet" + Collect udhari button)
                    // ========================================================
                    if (hasUdhari) {
                        val hasPromiseDate = promiseDateMillis != null && promiseDateMillis > 0L
                        val promisedAmt = customer.getPromisedAmount() ?: customer.totalUdhari

                        item(key = "repayments_promise_card") {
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
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = tr("Promise date", "वादा तारीख"),
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = KwText
                                        )
                                        when (promiseState) {
                                            is ProfilePromiseState.Overdue -> {
                                                Text(
                                                    text = promiseState.label,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = KwOverdue
                                                )
                                            }
                                            is ProfilePromiseState.Promised -> {
                                                Text(
                                                    text = promiseState.dateLabel,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = KwUdhari
                                                )
                                            }
                                            else -> {
                                                Text(
                                                    text = tr("No date set", "तारीख सेट नहीं"),
                                                    fontSize = 13.sp,
                                                    color = KwTextSecondary
                                                )
                                            }
                                        }
                                    }

                                    val promiseBodyText = when (promiseState) {
                                        is ProfilePromiseState.Overdue -> tr(
                                            "$displayCustomerName promised ${formatMaskedInr(promisedAmt, maskAmounts)} by ${formatProfileDate(promiseDateMillis!!, nowMillis)}.",
                                            "$displayCustomerName ने ${formatProfileDate(promiseDateMillis!!, nowMillis)} तक ${formatMaskedInr(promisedAmt, maskAmounts)} देने का वादा किया था।"
                                        )
                                        is ProfilePromiseState.Promised -> tr(
                                            "$displayCustomerName promised to pay ${formatMaskedInr(promisedAmt, maskAmounts)} by ${promiseState.dateLabel}.",
                                            "$displayCustomerName ${promiseState.dateLabel} तक ${formatMaskedInr(promisedAmt, maskAmounts)} देंगे।"
                                        )
                                        else -> tr(
                                            "Set a date when $displayCustomerName will pay ${formatMaskedInr(customer.totalUdhari, maskAmounts)}.",
                                            "$displayCustomerName ${formatMaskedInr(customer.totalUdhari, maskAmounts)} कब देंगे, तारीख सेट करें।"
                                        )
                                    }
                                    Text(
                                        text = promiseBodyText,
                                        fontSize = 13.5.sp,
                                        lineHeight = 19.sp,
                                        color = KwTextSecondary
                                    )

                                    if (canEditFull) {
                                        KwSecondaryButton(
                                            text = if (hasPromiseDate) {
                                                tr("Change date", "तारीख बदलें")
                                            } else {
                                                tr("Set date", "तारीख सेट करें")
                                            },
                                            leadingIcon = Icons.Outlined.CalendarToday,
                                            onClick = openPromiseDatePicker,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("set_promise_date_btn")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val repaymentCount = accountHistory.repaymentsDesc.size

                    item(key = "repayments_header") {
                        val repaymentCountWord = if (repaymentCount == 1) tr("payment", "भुगतान") else tr("payments", "भुगतान")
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
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwText
                            )
                            Text(
                                text = "${formatMaskedInr(accountHistory.totalRepaymentsReceived, maskAmounts)} · $repaymentCount $repaymentCountWord",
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
                        item(key = "repayments_empty") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 12.dp),
                                shape = RoundedCornerShape(18.dp),
                                color = KwCard,
                                border = BorderStroke(1.dp, KwBorder),
                                shadowElevation = 0.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = tr("No payments yet", "अभी तक कोई भुगतान नहीं"),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KwTextSecondary
                                    )
                                    if (canAccessCollections) {
                                        KwPrimaryButton(
                                            text = tr("Collect udhari", "उधारी वसूलें"),
                                            onClick = { activeOverlay = CustomerDetailOverlay.COLLECT_UDHARI },
                                            enabled = hasUdhari
                                        )
                                        if (!hasUdhari) {
                                            Text(
                                                text = tr("No udhari due to collect", "वसूलने के लिए कोई उधारी बाकी नहीं"),
                                                fontSize = 12.5.sp,
                                                color = KwTextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        repaymentMonthSections.forEach { section ->
                            val monthTotal = computeRepaymentSectionTotal(section.items)
                            item(key = "repayment_month_${section.monthHeader}") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = KwTokens.SCREEN_PADDING_DP.dp,
                                            end = KwTokens.SCREEN_PADDING_DP.dp,
                                            top = 10.dp,
                                            bottom = 6.dp
                                        ),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = section.monthHeader,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwGoldText
                                    )
                                    Text(
                                        text = formatMaskedInr(monthTotal, maskAmounts),
                                        style = TextStyle(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = TabularNumsFeature
                                        ),
                                        color = KwTextSecondary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            items(section.items, key = { it.payment.id }) { repItem ->
                                val pay = repItem.payment
                                Surface(
                                    onClick = { selectedRepaymentForReceipt = repItem },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 5.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    color = KwCard,
                                    border = BorderStroke(1.dp, KwBorder),
                                    shadowElevation = 0.dp
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(KwClearPillBg),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ArrowDownward,
                                                    contentDescription = tr("Payment received", "भुगतान प्राप्त"),
                                                    tint = KwClear,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }

                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = formatMaskedInr(pay.amount, maskAmounts),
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
                                                    text = "${repItem.modeLabel} · ${formatProfileDateTime(pay.date, nowMillis)}",
                                                    fontSize = 13.sp,
                                                    color = KwTextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        if (!repItem.appliedToLabel.isNullOrBlank()) {
                                            Text(
                                                text = repItem.appliedToLabel,
                                                fontSize = 13.sp,
                                                color = KwTextSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        HorizontalDivider(color = KwBorder.copy(alpha = 0.7f), thickness = 1.dp)

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = KwTokens.MIN_TAP_AREA_DP.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        val receiptObj = RecordedRepaymentReceipt(
                                                            receiptNumber = repItem.receiptCode,
                                                            customerName = displayCustomerName,
                                                            customerPhone = primaryPhoneNumber,
                                                            amountReceived = pay.amount,
                                                            outstandingBefore = customer.totalUdhari.add(pay.amount),
                                                            balanceNow = customer.totalUdhari,
                                                            paymentMode = repItem.modeLabel,
                                                            newPromiseDateMillis = if (hasUdhari) customer.promiseDate else null
                                                        )
                                                        shareReceiptViaWhatsApp(context, receiptObj, shopName)
                                                    }
                                                    .padding(horizontal = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Share,
                                                    contentDescription = null,
                                                    tint = KwPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = tr("Share receipt", "रसीद भेजें"),
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = KwPrimary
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

        // ====================================================================
        // PINNED BOTTOM ACTION BAR ON EVERY TAB (Khata, Bills, Repayments)
        // Collect udhari stays visible but disabled with explanatory line at ₹0
        // ====================================================================
        if (canViewFull) {
            HorizontalDivider(color = KwBorder, thickness = 1.dp)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = KwBg,
                shadowElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!hasUdhari && canAccessCollections) {
                        Text(
                            text = tr(
                                "No udhari due to collect",
                                "वसूलने के लिए कोई उधारी बाकी नहीं"
                            ),
                            fontSize = 12.5.sp,
                            color = KwTextSecondary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (canAccessCollections) {
                            KwPrimaryButton(
                                text = tr("Collect udhari", "उधारी वसूलें"),
                                onClick = { activeOverlay = CustomerDetailOverlay.COLLECT_UDHARI },
                                enabled = hasUdhari,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("collect_payment_btn")
                            )
                        }

                        KwSecondaryButton(
                            text = tr("New bill", "नया बिल"),
                            onClick = onNavigateToNewBill,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("customer_new_bill_btn")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    testTagName: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .size(KwTokens.MIN_TAP_AREA_DP.dp)
            .testTag(testTagName),
        shape = RoundedCornerShape(13.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder),
        shadowElevation = 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun CustomerDetailsExpandedCard(
    customer: Customer,
    taggedPhones: List<com.example.model.TaggedMobileNumber>,
    trustScore: Int,
    trustBadge: String,
    canEditBasic: Boolean,
    onCall: (String) -> Unit,
    onWhatsApp: (String) -> Unit,
    onAddPhone: () -> Unit,
    onOpenTrustExplanation: () -> Unit
) {
    val trustTier = resolveCustomerTrustTier(trustScore, trustBadge)
    val (trustBg, trustBorder, trustFg) = when (trustTier) {
        CustomerTrustTier.POSITIVE -> Triple(KwClearPillBg, KwClearPillBorder, KwClear)
        CustomerTrustTier.CAUTION -> Triple(KwUdhariPillBg, KwUdhariPillBorder, KwUdhari)
        CustomerTrustTier.RISK -> Triple(KwOverduePillBg, KwOverduePillBorder, KwOverdue)
    }
    val trustIcon = when (trustTier) {
        CustomerTrustTier.POSITIVE -> Icons.Default.Check
        CustomerTrustTier.CAUTION -> Icons.Outlined.Schedule
        CustomerTrustTier.RISK -> Icons.Default.Warning
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp)
            .padding(bottom = 10.dp),
        shape = RoundedCornerShape(16.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder),
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Mobile number(s)
            if (taggedPhones.isNotEmpty()) {
                taggedPhones.forEachIndexed { idx, tp ->
                    if (idx > 0) {
                        HorizontalDivider(color = KwBorder.copy(alpha = 0.6f), thickness = 1.dp)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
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
                                    fontSize = 14.5.sp,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HeaderIconButton(
                                icon = Icons.Outlined.Call,
                                contentDescription = tr("Call ${tp.number}", "कॉल करें ${tp.number}"),
                                tint = KwPrimary,
                                testTagName = if (idx == 0) "customer_call_header_btn" else "customer_call_btn_$idx",
                                onClick = { onCall(tp.number) }
                            )
                            HeaderIconButton(
                                icon = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = tr("WhatsApp ${tp.number}", "व्हाट्सएप ${tp.number}"),
                                tint = KwPrimary,
                                testTagName = "customer_whatsapp_btn_$idx",
                                onClick = { onWhatsApp(tp.number) }
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = tr("Mobile", "मोबाइल"),
                            fontSize = 12.sp,
                            color = KwTextSecondary
                        )
                        Text(
                            text = tr("No mobile saved", "मोबाइल नंबर नहीं है"),
                            fontSize = 14.sp,
                            color = KwTextMuted
                        )
                    }
                    if (canEditBasic) {
                        TextButton(
                            onClick = onAddPhone,
                            modifier = Modifier.defaultMinSize(minHeight = KwTokens.MIN_TAP_AREA_DP.dp)
                        ) {
                            Text(
                                text = tr("Add phone", "नंबर जोड़ें"),
                                fontWeight = FontWeight.Bold,
                                color = KwPrimary
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = KwBorder, thickness = 1.dp)

            // Village / area
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = tr("Village / area", "गाँव / क्षेत्र"),
                    fontSize = 12.sp,
                    color = KwTextSecondary
                )
                val cleanVillage = normalizeDisplayName(customer.village)
                Text(
                    text = cleanVillage.ifBlank { tr("Not added", "दर्ज नहीं") },
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (cleanVillage.isNotBlank()) KwText else KwTextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = KwBorder, thickness = 1.dp)

            // Credit limit & auto-block
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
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
                        text = "${CurrencyUtils.formatInr(customer.creditLimit)} · $autoBlockLabel",
                        style = TextStyle(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = TabularNumsFeature
                        ),
                        color = KwText
                    )
                } else {
                    Text(
                        text = tr("No limit", "कोई सीमा नहीं"),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )
                }
            }

            HorizontalDivider(color = KwBorder, thickness = 1.dp)

            // Trust score (tappable to see how it is calculated)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = KwTokens.MIN_TAP_AREA_DP.dp)
                    .clickable(onClick = onOpenTrustExplanation)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("customer_trust_pill"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = tr("Trust score", "ट्रस्ट स्कोर"),
                        fontSize = 12.sp,
                        color = KwTextSecondary
                    )
                    Text(
                        text = tr("Tap to see how it is calculated", "गणना देखने के लिए टैप करें"),
                        fontSize = 12.sp,
                        color = KwPrimary
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = trustBg,
                    border = BorderStroke(1.dp, trustBorder),
                    shadowElevation = 0.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = trustIcon,
                            contentDescription = trustBadge,
                            tint = trustFg,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "$trustScore · $trustBadge",
                            style = TextStyle(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumsFeature
                            ),
                            color = trustFg,
                            maxLines = 1,
                            softWrap = false
                        )
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = tr("How trust score is calculated", "ट्रस्ट स्कोर कैसे बनता है"),
                            tint = trustFg,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(
    modifier: Modifier,
    label: String,
    value: String,
    valueColor: Color,
    subLabel: String? = null
) {
    Surface(
        modifier = modifier,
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
            Text(text = label, fontSize = 12.sp, color = KwTextSecondary)
            Text(
                text = value,
                style = TextStyle(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = TabularNumsFeature
                ),
                color = valueColor,
                maxLines = 1,
                softWrap = false
            )
            if (subLabel != null) {
                Text(text = subLabel, fontSize = 11.5.sp, color = KwTextSecondary)
            }
        }
    }
}

@Composable
private fun SummaryMetricColumn(
    modifier: Modifier,
    label: String,
    value: String,
    valueColor: Color,
    alignment: Alignment.Horizontal
) {
    Column(
        modifier = modifier,
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(text = label, fontSize = 12.sp, color = KwTextSecondary)
        Text(
            text = value,
            style = TextStyle(
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = TabularNumsFeature
            ),
            color = valueColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

private data class StatusPillSpec(
    val bg: Color,
    val border: Color,
    val fg: Color,
    val label: String,
    val icon: ImageVector,
    val contentDescription: String
)

/**
 * Bill card on Customer Profile -> Bills tab:
 * - Bill number + Edited tag (if edited) + 12-hour AM/PM date & time + total amount
 * - Item names truncated to 1 line
 * - Clean status pill: Paid, Udhari, Cleared, Overdue, Returned, Cancelled (no amount inside pill)
 */
@Composable
private fun CustomerAccountBillRowCard(
    historyItem: CustomerBillHistoryItem,
    product: Product?,
    timeFormatted: String,
    isEdited: Boolean,
    masked: Boolean,
    onClick: () -> Unit
) {
    val bill = historyItem.bill
    val productSummary = remember(bill, product) {
        formatCustomerBillProductSummary(bill, product)
    }

    val badgeSpec = when (historyItem.displayStatus) {
        CustomerBillDisplayStatus.OVERDUE -> StatusPillSpec(
            bg = KwOverduePillBg,
            border = KwOverduePillBorder,
            fg = KwOverdue,
            label = tr("Overdue", "देरी"),
            icon = Icons.Default.Warning,
            contentDescription = tr("Overdue bill", "देरी वाला बिल")
        )
        CustomerBillDisplayStatus.UDHARI -> StatusPillSpec(
            bg = KwUdhariPillBg,
            border = KwUdhariPillBorder,
            fg = KwUdhari,
            label = tr("Udhari", "उधारी"),
            icon = Icons.Outlined.Schedule,
            contentDescription = tr("Udhari bill", "उधारी बिल")
        )
        CustomerBillDisplayStatus.CLEARED_LATER -> StatusPillSpec(
            bg = KwClearPillBg,
            border = KwClearPillBorder,
            fg = KwClear,
            label = tr("Cleared", "क्लियर"),
            icon = Icons.Default.CheckCircle,
            contentDescription = tr("Cleared udhari bill", "क्लियर बिल")
        )
        CustomerBillDisplayStatus.PAID_UPFRONT -> StatusPillSpec(
            bg = KwClearPillBg,
            border = KwClearPillBorder,
            fg = KwClear,
            label = tr("Paid", "भुगतान"),
            icon = Icons.Default.CheckCircle,
            contentDescription = tr("Paid bill", "भुगतान किया बिल")
        )
        CustomerBillDisplayStatus.RETURNED -> StatusPillSpec(
            bg = KwUdhariPillBg,
            border = KwUdhariPillBorder,
            fg = KwUdhari,
            label = tr("Returned", "वापसी"),
            icon = Icons.Outlined.Schedule,
            contentDescription = tr("Returned bill", "वापस बिल")
        )
        CustomerBillDisplayStatus.CANCELLED -> StatusPillSpec(
            bg = KwRaised,
            border = KwBorder,
            fg = KwTextSecondary,
            label = tr("Cancelled", "रद्द"),
            icon = Icons.Outlined.Schedule,
            contentDescription = tr("Cancelled bill", "रद्द बिल")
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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumsFeature
                            ),
                            color = KwText,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (isEdited) {
                            Text(
                                text = tr("Edited", "संपादित"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwTextSecondary
                            )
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
                    text = formatMaskedInr(bill.totalSalePrice, masked),
                    style = TextStyle(
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = TabularNumsFeature
                    ),
                    color = KwText,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = productSummary,
                    style = TextStyle(
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    ).forBilingualText(productSummary),
                    color = KwTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = badgeSpec.icon,
                            contentDescription = badgeSpec.contentDescription,
                            tint = badgeSpec.fg,
                            modifier = Modifier.size(13.5.dp)
                        )
                        Text(
                            text = badgeSpec.label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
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

@Composable
private fun RepaymentReceiptDialog(
    repItem: CustomerRepaymentHistoryItem,
    customerName: String,
    currentBalance: BigDecimal,
    nowMillis: Long,
    masked: Boolean,
    onShareReceipt: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KwCard,
        title = {
            Text(
                text = tr("Receipt #${repItem.receiptCode}", "रसीद #${repItem.receiptCode}"),
                fontWeight = FontWeight.Bold,
                color = KwText
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = customerName,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwText
                )
                Text(
                    text = "${tr("Received", "प्राप्त")}: ${formatMaskedInr(repItem.payment.amount, masked)}",
                    style = TextStyle(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = TabularNumsFeature
                    ),
                    color = KwClear
                )
                Text(
                    text = "${tr("Method", "तरीका")}: ${repItem.modeLabel}",
                    fontSize = 13.5.sp,
                    color = KwTextSecondary
                )
                Text(
                    text = "${tr("Date & time", "तारीख और समय")}: ${formatProfileDateTime(repItem.payment.date, nowMillis)}",
                    fontSize = 13.5.sp,
                    color = KwTextSecondary
                )
                if (!repItem.appliedToLabel.isNullOrBlank()) {
                    Text(
                        text = repItem.appliedToLabel,
                        fontSize = 13.5.sp,
                        color = KwText
                    )
                }
                Text(
                    text = "${tr("Current balance", "वर्तमान बाकी")}: ${formatMaskedInr(currentBalance, masked)}",
                    style = TextStyle(
                        fontSize = 13.5.sp,
                        fontFeatureSettings = TabularNumsFeature
                    ),
                    color = KwTextSecondary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onShareReceipt) {
                Text(
                    text = tr("Share receipt", "रसीद भेजें"),
                    fontWeight = FontWeight.Bold,
                    color = KwPrimary
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = tr("Close", "बंद करें"), color = KwTextSecondary)
            }
        }
    )
}

@Composable
private fun OpeningBalanceInfoDialog(
    openingAmount: BigDecimal,
    recordedAtMillis: Long,
    masked: Boolean,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KwCard,
        title = {
            Text(
                text = tr("Opening balance", "शुरुआती बाकी"),
                fontWeight = FontWeight.Bold,
                color = KwText
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "${tr("Amount", "राशि")}: ${formatMaskedInr(openingAmount, masked)}",
                    style = TextStyle(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = TabularNumsFeature
                    ),
                    color = KwText
                )
                Text(
                    text = "${tr("Added on", "दर्ज तारीख")}: ${formatProfileDate(recordedAtMillis, alwaysShowYear = true)}",
                    fontSize = 13.5.sp,
                    color = KwTextSecondary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = tr("Close", "बंद करें"), color = KwPrimary, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun TrustScoreExplanationDialog(
    score: Int,
    badge: String,
    explanationLines: List<String>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KwCard,
        title = {
            Text(
                text = tr("Trust score: $score · $badge", "ट्रस्ट स्कोर: $score · $badge"),
                fontWeight = FontWeight.Bold,
                color = KwText
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                explanationLines.forEach { line ->
                    Text(
                        text = "• $line",
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        color = KwTextSecondary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = tr("Got it", "समझ गया"), color = KwPrimary, fontWeight = FontWeight.Bold)
            }
        }
    )
}

private fun sendWhatsAppToCustomer(
    context: Context,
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
    context: Context,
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
