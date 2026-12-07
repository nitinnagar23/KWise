package com.example.ui.ledger

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Schedule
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
import com.example.ui.bills.formatSaleItemQuantity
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
    val customerSales = remember(sales, customerId) {
        sales.filter { it.customerId == customerId && !it.isDeleted && it.billStatus != "CANCELLED" }
            .sortedByDescending { it.date }
    }
    val customerPayments = remember(payments, customerId) {
        payments.filter { it.customerId == customerId && !it.isDeleted }
            .sortedByDescending { it.date }
    }
    val editedSaleIds = remember(auditLogs) {
        auditLogs.filter { it.actionType == "EDIT" }.map { it.saleId }.toSet()
    }
    val billNoMap = remember(sales) { buildConsolidatedBillNoMap(sales) }

    val ledgerRowsAsc = remember(customer, customerSales, customerPayments) {
        buildCustomerLedgerRows(customer, customerSales, customerPayments)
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
            CustomerStatementScreen(
                customer = customer,
                ledgerRowsAsc = ledgerRowsAsc,
                settings = settings,
                onBack = { activeOverlay = CustomerDetailOverlay.NONE }
            )
            return
        }

        CustomerDetailOverlay.COLLECT_UDHARI -> {
            CollectUdhariScreen(
                customer = customer,
                onCancel = { activeOverlay = CustomerDetailOverlay.NONE },
                onConfirmCollect = { amount, mode, dateMillis, noteText, newPromiseMillis, sendWhatsapp ->
                    val beforeBal = customer.totalUdhari
                    val afterBal = beforeBal.subtract(amount)
                    val taggedNote = if (noteText.isNotBlank()) "[$mode] $noteText" else "[$mode] Paid at shop"
                    scope.launch {
                        val savedPayment = repository.recordPayment(
                            customerId = customer.id,
                            amount = amount,
                            note = taggedNote,
                            paymentMode = mode,
                            collectedByUserId = currentUser?.id.orEmpty(),
                            actorRole = currentUser?.role,
                            customDateMillis = dateMillis
                        )
                        if (newPromiseMillis != null || afterBal.compareTo(BigDecimal.ZERO) <= 0) {
                            val updatedCust = customer.copy(
                                totalUdhari = afterBal,
                                promiseDate = if (afterBal > BigDecimal.ZERO) newPromiseMillis else null
                            )
                            repository.saveCustomer(updatedCust, actorRole = currentUser?.role)
                            if (newPromiseMillis != null && afterBal > BigDecimal.ZERO) {
                                ReminderScheduler.scheduleCustomerReminder(context, updatedCust)
                            }
                        }
                        val recDigits = savedPayment.id.filter { it.isDigit() }.takeLast(3).padStart(3, '0').ifBlank { "317" }
                        val receiptObj = RecordedRepaymentReceipt(
                            receiptNumber = "R-$recDigits",
                            customerName = customer.name,
                            customerPhone = customer.phone,
                            amountReceived = amount,
                            outstandingBefore = beforeBal,
                            balanceNow = afterBal,
                            paymentMode = mode,
                            newPromiseDateMillis = if (afterBal > BigDecimal.ZERO) newPromiseMillis else null
                        )
                        lastRecordedReceipt = receiptObj
                        activeOverlay = CustomerDetailOverlay.REPAYMENT_SUCCESS
                        if (sendWhatsapp) {
                            shareReceiptViaWhatsApp(context, receiptObj, shopName)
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
                        repository.saveCustomer(updatedCustomer, actorRole = currentUser?.role)
                        activeOverlay = CustomerDetailOverlay.NONE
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
                            repository.deleteCustomer(customer.id, currentUser)
                            onBack()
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
    val dateTimeFmt = remember { SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()) }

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

    val taggedPhones = remember(customer) { customer.getTaggedPhones() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KwBg)
    ) {
        // ====================================================================
        // TOP BAR (Back button | Customer Name + "Customer account" | Edit)
        // ====================================================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 14.dp),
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
                            lineHeight = 27.sp
                        ).forBilingualText(customer.name),
                        color = KwText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tr("Customer account", "ग्राहक खाता"),
                        fontSize = 13.sp,
                        color = KwTextSecondary
                    )
                }
            }

            if (canEditBasic) {
                Spacer(modifier = Modifier.width(8.dp))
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
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // ====================================================================
        // SCROLLABLE CONTENT (Profile Card + Khata Card + Tabs + Tab Content)
        // ====================================================================
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp)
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
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(KwRaised),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = customer.getInitials(),
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwGoldText
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = customer.name,
                                        style = TextStyle(
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 26.sp
                                        ).forBilingualText(customer.name),
                                        color = KwText,
                                        maxLines = 2
                                    )
                                    if (customer.fatherName.isNotBlank()) {
                                        val fatherText = if (customer.fatherName.trim().startsWith("S/o", ignoreCase = true)) {
                                            customer.fatherName.trim()
                                        } else {
                                            "S/o ${customer.fatherName.trim()}"
                                        }
                                        Text(
                                            text = fatherText,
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
                                                    val msg = ShopAnalytics.buildSmartHindiUdhariReminder(
                                                        customer = customer,
                                                        shopName = shopName,
                                                        shopUpiId = shopUpi
                                                    )
                                                    sendWhatsAppToCustomer(context, tp.number, msg)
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
                } else {
                    // ========================================================
                    // COMPACT HEADER CARD ON BILLS & REPAYMENTS TABS
                    // Fix #1: Always displays customer.name (never village!)
                    // Fix #3: Amount uses ruby ONLY when overdue!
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(KwRaised),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = customer.getInitials(),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwGoldText
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = customer.name,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("compact_header_customer_name")
                                    )
                                    val compactSub = formatContactDirectorySubLine(customer)
                                        .ifBlank { customer.phone }
                                    if (compactSub.isNotBlank()) {
                                        Text(
                                            text = compactSub,
                                            fontSize = 13.sp,
                                            color = KwTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            if (canViewFull) {
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "OUTSTANDING",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwTextSecondary,
                                        letterSpacing = 0.5.sp
                                    )
                                    Text(
                                        text = CurrencyUtils.formatInr(customer.totalUdhari),
                                        style = TextStyle(
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = TabularNumsFeature
                                        ),
                                        color = outstandingInkColor
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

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
                    // TAB 1: CUSTOMER BILLS TAB (All | Udhari | Paid)
                    // Fix #4: No repeated customer name, no "Bin..." or "Part udhari" truncation!
                    // ========================================================
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    CustomerBillFilter.ALL to tr("All", "सभी"),
                                    CustomerBillFilter.UDHARI to tr("Udhari", "उधारी"),
                                    CustomerBillFilter.PAID to tr("Paid", "भुगतान किया")
                                ).forEach { (filter, label) ->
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
                                            text = label,
                                            fontSize = 13.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) KwPrimary else KwTextSecondary,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            Surface(
                                onClick = onNavigateToBills,
                                shape = RoundedCornerShape(50),
                                color = KwClearPillBg,
                                border = BorderStroke(1.dp, KwClearPillBorder),
                                shadowElevation = 0.dp,
                                modifier = Modifier.testTag("customer_bills_open_all_bills_btn")
                            ) {
                                Text(
                                    text = tr("All Bills →", "सभी बिल →"),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = KwClear,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    val groupedCustomerBills = groupSalesIntoBills(customerSales, descending = true)

                    val filteredBills = groupedCustomerBills.filter { bill ->
                        val due = bill.udhariAmount
                        when (selectedBillFilter) {
                            CustomerBillFilter.ALL -> true
                            CustomerBillFilter.UDHARI -> due > BigDecimal.ZERO
                            CustomerBillFilter.PAID -> due <= BigDecimal.ZERO
                        }
                    }

                    if (filteredBills.isEmpty()) {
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
                        items(filteredBills, key = { it.id }) { bill ->
                            val shortNo = bill.billNumber.ifBlank {
                                billNoMap[bill.id] ?: bill.id.filter { it.isDigit() }.takeLast(4).padStart(4, '0').ifBlank { "1042" }
                            }
                            val isEdited = bill.isEdited || bill.items.any { editedSaleIds.contains(it.id) }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 5.dp)
                            ) {
                                CustomerAccountBillRowCard(
                                    bill = bill,
                                    shortBillNo = shortNo,
                                    product = productMap[bill.primarySale.productId],
                                    timeFormatted = dateTimeFmt.format(Date(bill.date)),
                                    isEdited = isEdited,
                                    onClick = { selectedSaleForInspector = bill.primarySale }
                                )
                            }
                        }
                    }
                }

                2 -> {
                    // ========================================================
                    // TAB 2: REPAYMENTS TAB
                    // Fix #3: Terracotta for pending udhari, ruby ONLY when overdue!
                    // ========================================================
                    if (hasUdhari) {
                        item {
                            val promisedAmt = customer.getPromisedAmount() ?: customer.totalUdhari
                            val promiseTitle = if (promiseDateMillis != null && promiseDateMillis > 0L) {
                                "Promised ${CurrencyUtils.formatInr(promisedAmt)} for ${shortDateFmt.format(Date(promiseDateMillis))}"
                            } else {
                                "Outstanding udhari ${CurrencyUtils.formatInr(customer.totalUdhari)}"
                            }
                            val promiseSubtitle = when {
                                isOverdue -> "$daysLate days late · not paid yet"
                                promiseDateMillis != null && promiseDateMillis > 0L -> "Scheduled reminder · not paid yet"
                                else -> "Set a promise date or record repayment"
                            }

                            val alertBg = if (isOverdue) KwOverduePillBg else KwUdhariPillBg
                            val alertBorder = if (isOverdue) KwOverduePillBorder else KwUdhariPillBorder
                            val alertFg = if (isOverdue) KwOverdue else KwUdhari

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 14.dp),
                                shape = RoundedCornerShape(18.dp),
                                color = alertBg,
                                border = BorderStroke(1.dp, alertBorder),
                                shadowElevation = 0.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = promiseTitle,
                                            style = TextStyle(
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = TabularNumsFeature
                                            ),
                                            color = alertFg
                                        )
                                        Text(
                                            text = promiseSubtitle,
                                            fontSize = 13.sp,
                                            color = alertFg.copy(alpha = 0.88f)
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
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
                                                            val updated = customer.copy(promiseDate = target)
                                                            repository.saveCustomer(updated, actorRole = currentUser?.role)
                                                            ReminderScheduler.scheduleCustomerReminder(context, updated)
                                                        }
                                                    },
                                                    cal.get(Calendar.YEAR),
                                                    cal.get(Calendar.MONTH),
                                                    cal.get(Calendar.DAY_OF_MONTH)
                                                ).show()
                                            },
                                            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                                            color = KwCard,
                                            border = BorderStroke(1.dp, KwBorder),
                                            shadowElevation = 0.dp,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(KwTokens.BUTTON_HEIGHT_DP.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 10.dp)
                                            ) {
                                                Text(
                                                    text = tr("Change date", "तारीख बदलें"),
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = KwText,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        if (canAccessCollections) {
                                            KwPrimaryButton(
                                                text = tr("Collect now", "अभी वसूलें"),
                                                onClick = { activeOverlay = CustomerDetailOverlay.COLLECT_UDHARI },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val totalPaymentsSum = customerPayments.fold(BigDecimal.ZERO) { acc, p -> acc.add(p.amount) }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 10.dp),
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
                                text = "Total ${CurrencyUtils.formatInr(totalPaymentsSum)} · ${customerPayments.size}",
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = KwTextSecondary
                            )
                        }
                    }

                    if (customerPayments.isEmpty()) {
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
                        items(customerPayments, key = { it.id }) { pay ->
                            val recDigits = pay.id.filter { it.isDigit() }.takeLast(3).padStart(3, '0').ifBlank { "316" }
                            val receiptCode = "R-$recDigits"
                            val mode = extractPaymentModeFromNote(pay.note)

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 5.dp),
                                shape = RoundedCornerShape(18.dp),
                                color = KwCard,
                                border = BorderStroke(1.dp, KwBorder),
                                shadowElevation = 0.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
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
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = dateTimeFmt.format(Date(pay.date)),
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = KwText
                                        )
                                        Text(
                                            text = "$mode · Receipt #$receiptCode",
                                            fontSize = 13.sp,
                                            color = KwTextSecondary
                                        )
                                    }

                                    Text(
                                        text = CurrencyUtils.formatInr(pay.amount),
                                        style = TextStyle(
                                            fontSize = 16.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = TabularNumsFeature
                                        ),
                                        color = KwClear,
                                        maxLines = 1,
                                        softWrap = false
                                    )

                                    Surface(
                                        onClick = {
                                            val receiptObj = RecordedRepaymentReceipt(
                                                receiptNumber = receiptCode,
                                                customerName = customer.name,
                                                customerPhone = customer.phone,
                                                amountReceived = pay.amount,
                                                outstandingBefore = customer.totalUdhari.add(pay.amount),
                                                balanceNow = customer.totalUdhari,
                                                paymentMode = mode,
                                                newPromiseDateMillis = customer.promiseDate
                                            )
                                            shareReceiptViaWhatsApp(context, receiptObj, shopName)
                                        },
                                        modifier = Modifier.size(40.dp),
                                        shape = RoundedCornerShape(11.dp),
                                        color = KwRaised,
                                        shadowElevation = 0.dp
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.Download,
                                                contentDescription = tr("Share receipt", "रसीद भेजें"),
                                                tint = KwText,
                                                modifier = Modifier.size(18.dp)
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
}

private data class StatusPillSpec(
    val bg: androidx.compose.ui.graphics.Color,
    val border: androidx.compose.ui.graphics.Color,
    val fg: androidx.compose.ui.graphics.Color,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

/**
 * Dedicated bill row card for Customer Account -> Bills tab (Fix #4):
 * - Does NOT repeat the customer's name (already under this customer's account).
 * - Shows Bill # and date/time on the top row alongside the amount.
 * - Wraps full product & quantity details up to 2 lines so names never truncate ("Bin...").
 * - Status pills ("Part udhari", "Udhari", "Paid · Cash") never truncate or use ruby for non-overdue.
 */
@Composable
private fun CustomerAccountBillRowCard(
    bill: GroupedSaleBill,
    shortBillNo: String,
    product: Product?,
    timeFormatted: String,
    isEdited: Boolean,
    onClick: () -> Unit
) {
    val primarySale = bill.primarySale
    val productName = product?.feedName?.trim()?.ifBlank { "Cattle Feed" } ?: "Cattle Feed"
    val quantityDescriptor = remember(primarySale.quantityKg, product, bill.extraItemCount) {
        val base = formatSaleItemQuantity(primarySale.quantityKg, product)
        if (bill.extraItemCount > 0) "$base + ${bill.extraItemCount} more" else base
    }

    val (badgeLabel, badgeBg, badgeBorder, badgeFg) = when {
        bill.isCancelled -> Quad(tr("Cancelled", "रद्द"), KwOverduePillBg, KwOverduePillBorder, KwOverdue)
        bill.isReturned -> Quad(tr("Returned", "वापसी"), KwUdhariPillBg, KwUdhariPillBorder, KwUdhari)
        bill.paymentStatus == PaymentStatus.PAID -> Quad(tr("Paid · Cash", "नकद"), KwClearPillBg, KwClearPillBorder, KwClear)
        bill.paymentStatus == PaymentStatus.PARTIAL -> Quad(tr("Part udhari", "आंशिक उधारी"), KwUdhariPillBg, KwUdhariPillBorder, KwUdhari)
        else -> Quad(tr("Udhari", "उधारी"), KwUdhariPillBg, KwUdhariPillBorder, KwUdhari)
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
            // Top row: Bill # + Date/Time on left | Total Amount on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                ) {
                    Text(
                        text = "Bill #$shortBillNo",
                        style = TextStyle(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumsFeature
                        ),
                        color = KwText,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "· $timeFormatted",
                        fontSize = 12.5.sp,
                        color = KwTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = CurrencyUtils.formatInr(bill.totalSalePrice),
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

            // Bottom row: Full product + qty (wraps cleanly up to 2 lines) | Non-truncating Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$productName · $quantityDescriptor",
                    style = TextStyle(
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    ).forBilingualText(productName),
                    color = KwTextSecondary,
                    maxLines = 2,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = badgeBg,
                        border = BorderStroke(1.dp, badgeBorder),
                        shadowElevation = 0.dp
                    ) {
                        Text(
                            text = badgeLabel,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    if (isEdited) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = KwRaised,
                            border = BorderStroke(1.dp, KwBorder),
                            shadowElevation = 0.dp
                        ) {
                            Text(
                                text = tr("Edited", "संपादित"),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwTextSecondary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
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
    try {
        val uri = if (formattedPhone.isNotBlank()) {
            Uri.parse("https://api.whatsapp.com/send?phone=$formattedPhone&text=${Uri.encode(message)}")
        } else {
            Uri.parse("https://api.whatsapp.com/send?text=${Uri.encode(message)}")
        }
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: Exception) {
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
