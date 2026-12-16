package com.example.ui.billing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BillAuditLog
import com.example.model.BillData
import com.example.model.Customer
import com.example.ui.components.KwDeleteConfirmSheet
import com.example.ui.components.KwMoneyState
import com.example.ui.components.KwPrimaryButton
import com.example.ui.components.KwSecondaryButton
import com.example.ui.components.KwStatusPill
import com.example.ui.components.QrCodeView
import com.example.ui.components.formatCustomerSubLine
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwClearPillBg
import com.example.ui.theme.KwClearPillBorder
import com.example.ui.theme.KwGoldPillBg
import com.example.ui.theme.KwGoldPillBorder
import com.example.ui.theme.KwGoldText
import com.example.ui.theme.KwOverdue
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
import com.example.util.BillGenerator
import com.example.util.CurrencyUtils
import com.example.util.tr
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ============================================================================
// SCREEN 2: UNIFIED FINISHED BILL PREVIEW (Guidelines v2.0 §6, §8, §9)
// Used BOTH immediately after saving a bill AND when opening a bill from All Bills / Ledger.
// ============================================================================

@Composable
fun BillPreviewScreen(
    bill: BillData,
    previewLines: List<PreviewLineModel>,
    customer: Customer?,
    isCustomerOverdue: Boolean,
    shopName: String,
    shopUpiId: String,
    shopAddress: String = "",
    shopPhone: String = "",
    shopGstin: String = "",
    showSavedBanner: Boolean,
    isOffline: Boolean = false,
    privateNotes: String = "",
    auditLogs: List<BillAuditLog> = emptyList(),
    isCancelled: Boolean = false,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onNewBill: (() -> Unit)? = null,
    onReturnItems: (() -> Unit)? = null,
    onDeleteBill: (() -> Unit)? = null
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val layoutConfig = remember(context) { com.example.util.BillLayoutConfig.fromContext(context) }
    val displayBillNo = remember(bill.billNumber, layoutConfig.billPrefix) {
        BillGenerator.formatDisplayBillNumber(bill.billNumber, layoutConfig.billPrefix)
    }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showDeleteConfirmSheet by remember { mutableStateOf(false) }

    val headerDateFmt = remember { SimpleDateFormat("d MMM yyyy · h:mm a", Locale.getDefault()) }
    val dueShortFmt = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }
    val deleteDateFmt = remember { SimpleDateFormat("d MMM yyyy", Locale.getDefault()) }
    val auditTimeFmt = remember { SimpleDateFormat("d MMM · h:mm a", Locale.getDefault()) }

    val displayShop = shopName.ifBlank { "KhataWise" }
    val isWalkIn = bill.isWalkInCash || bill.customerName.equals("Walk-in Cash", ignoreCase = true) ||
        bill.customerName.equals("Walk-in", ignoreCase = true)

    val customerInitials = remember(bill.customerName, isWalkIn) {
        if (isWalkIn) "WC"
        else bill.customerName
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "?" }
    }

    val customerSubLine = remember(bill.customerFatherName, bill.customerVillage, customer, isWalkIn) {
        if (isWalkIn) ""
        else {
            val father = bill.customerFatherName.ifBlank { customer?.fatherName.orEmpty() }
            val village = bill.customerVillage.ifBlank { customer?.village.orEmpty() }
            formatCustomerSubLine(father, village, "")
        }
    }

    // Status pill for customer card (Ruby ONLY for Overdue per §9!)
    val customerMoneyState = remember(customer, bill.newTotalUdhari, isCustomerOverdue, isWalkIn) {
        when {
            isWalkIn -> KwMoneyState.CLEAR
            isCustomerOverdue -> KwMoneyState.OVERDUE
            (customer?.totalUdhari ?: bill.newTotalUdhari) > BigDecimal.ZERO -> KwMoneyState.HAS_UDHARI
            else -> KwMoneyState.CLEAR
        }
    }
    val customerPillLabel = when (customerMoneyState) {
        KwMoneyState.CLEAR -> tr("Clear", "साफ़")
        KwMoneyState.HAS_UDHARI -> tr("Has Udhari", "उधारी है")
        KwMoneyState.OVERDUE -> tr("Overdue", "बकाया")
    }

    val paymentMethodLabel = remember(bill.paymentMode, bill.paidAmount) {
        formatPaymentMethodDisplay(bill.paymentMode, bill.paidAmount)
    }

    val hasAnyBreakdownExtra = bill.shippingCharge > BigDecimal.ZERO ||
        bill.billDiscountAmount > BigDecimal.ZERO ||
        bill.gstTaxAmount > BigDecimal.ZERO ||
        bill.roundOffAmount.compareTo(BigDecimal.ZERO) != 0

    val hasOverflowOptions = !isCancelled && (onReturnItems != null || onDeleteBill != null)

    Scaffold(
        containerColor = KwBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KwBg)
                    .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    onClick = onBack,
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    color = KwRaised,
                    border = BorderStroke(1.dp, KwBorder),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .size(KwTokens.MIN_TAP_AREA_DP.dp)
                        .testTag("bill_preview_back_btn")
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
                        text = tr("Bill $displayBillNo", "बिल $displayBillNo"),
                        style = TextStyle(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 24.sp,
                            fontFeatureSettings = TabularNumsFeature
                        ),
                        color = KwText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = headerDateFmt.format(Date(bill.date)),
                        style = TextStyle(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = TabularNumsFeature
                        ),
                        color = KwTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // ⋯ Overflow Menu (Return items, Delete bill — never standalone buttons in header per §6!)
                if (hasOverflowOptions) {
                    Box {
                        Surface(
                            onClick = { showOverflowMenu = true },
                            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                            color = KwRaised,
                            border = BorderStroke(1.dp, KwBorder),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .size(KwTokens.MIN_TAP_AREA_DP.dp)
                                .testTag("bill_preview_more_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.MoreHoriz,
                                    contentDescription = tr("More options", "अधिक विकल्प"),
                                    tint = KwText,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = KwCard
                        ) {
                            if (onReturnItems != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = tr("Return items", "सामान वापस करें"),
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = KwText
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Undo,
                                            contentDescription = null,
                                            tint = KwText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onReturnItems()
                                    }
                                )
                            }
                            if (onDeleteBill != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = tr("Delete bill", "बिल हटाएं"),
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = KwOverdue
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = null,
                                            tint = KwOverdue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showDeleteConfirmSheet = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            // Fixed shadowless footer actions (§6):
            // Primary "Share on WhatsApp" + row of 3 secondary buttons: Picture | Edit | New bill
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KwCard)
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(thickness = 1.dp, color = KwBorder)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KwPrimaryButton(
                        text = tr("Share on WhatsApp", "WhatsApp पर शेयर करें"),
                        leadingIcon = Icons.Default.Share,
                        onClick = {
                            BillGenerator.shareTextBill(
                                context = context,
                                bill = bill,
                                shopName = displayShop,
                                shopAddress = shopAddress,
                                shopPhone = shopPhone,
                                shopGstin = shopGstin,
                                shopUpiId = shopUpiId,
                                layoutConfig = layoutConfig
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preview_share_whatsapp_btn")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KwSecondaryButton(
                            text = tr("Picture", "फ़ोटो"),
                            leadingIcon = Icons.Default.Image,
                            onClick = {
                                BillGenerator.sharePictureBill(
                                    context = context,
                                    bill = bill,
                                    shopName = displayShop,
                                    shopAddress = shopAddress,
                                    shopPhone = shopPhone,
                                    shopGstin = shopGstin,
                                    shopUpiId = shopUpiId,
                                    layoutConfig = layoutConfig
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preview_picture_btn")
                        )

                        if (onEdit != null && !isCancelled) {
                            KwSecondaryButton(
                                text = tr("Edit", "बदलें"),
                                leadingIcon = Icons.Default.Edit,
                                onClick = onEdit,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("preview_edit_btn")
                            )
                        }

                        if (onNewBill != null) {
                            KwSecondaryButton(
                                text = tr("New bill", "नया बिल"),
                                leadingIcon = Icons.Default.Add,
                                onClick = onNewBill,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("preview_new_bill_btn")
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Optional green-tint saved banner (Entry state 1: right after saving)
            if (showSavedBanner) {
                item(key = "preview_saved_banner") {
                    val bannerText = formatBillSavedBanner(
                        customerName = bill.customerName,
                        isWalkInCash = isWalkIn,
                        udhariDue = bill.udhariAmount,
                        payerName = bill.payerName,
                        payerAmount = bill.payerAmount
                    )
                    Surface(
                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                        color = KwClearPillBg,
                        border = BorderStroke(1.dp, KwClearPillBorder),
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = KwClear,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = bannerText,
                                    style = TextStyle(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 20.sp,
                                        fontFeatureSettings = TabularNumsFeature
                                    ).forBilingualText(bannerText),
                                    color = KwClear
                                )
                            }
                            if (isOffline) {
                                Text(
                                    text = tr("Offline · Saved locally", "ऑफ़लाइन · फ़ोन में सेव किया गया"),
                                    fontSize = 12.sp,
                                    color = KwTextMuted,
                                    modifier = Modifier.padding(start = 26.dp)
                                )
                            }
                        }
                    }
                }
            } else if (isCancelled) {
                item(key = "preview_cancelled_banner") {
                    Surface(
                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                        color = KwUdhariPillBg,
                        border = BorderStroke(1.dp, KwUdhariPillBorder),
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = tr("This bill was cancelled.", "यह बिल रद्द किया जा चुका है।"),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwUdhari,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            // 2. Customer Card (§6: Wheat gold initials, name, S/o father · Village, Status pill)
            item(key = "preview_customer_card") {
                Surface(
                    shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                    color = KwCard,
                    border = BorderStroke(1.dp, KwBorder),
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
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
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(KwGoldPillBg)
                                .border(1.dp, KwGoldPillBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = customerInitials,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwGoldText
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (isWalkIn) tr("Walk-in Cash", "नकद ग्राहक") else bill.customerName,
                                style = TextStyle(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 22.sp
                                ).forBilingualText(bill.customerName),
                                color = KwText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (customerSubLine.isNotBlank()) {
                                Text(
                                    text = customerSubLine,
                                    style = TextStyle(
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp
                                    ).forBilingualText(customerSubLine),
                                    color = KwTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        KwStatusPill(
                            state = customerMoneyState,
                            label = customerPillLabel
                        )
                    }
                }
            }

            // 3. Bill Card (§6: ITEMS, breakdown with zero rows hidden, Bill amount, Received · Method, Udhari due + Due pill, New udhari total)
            item(key = "preview_bill_card") {
                Surface(
                    shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                    color = KwCard,
                    border = BorderStroke(1.dp, KwBorder),
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = tr("ITEMS", "सामान"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                            color = KwTextSecondary
                        )

                        previewLines.forEachIndexed { idx, line ->
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = line.displayName,
                                            style = TextStyle(
                                                fontSize = 15.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                lineHeight = 22.sp
                                            ).forBilingualText(line.displayName),
                                            color = KwText
                                        )
                                        Text(
                                            text = line.rateLineText,
                                            style = TextStyle(
                                                fontSize = 13.sp,
                                                fontFeatureSettings = TabularNumsFeature
                                            ),
                                            color = KwTextSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = CurrencyUtils.formatInr(line.lineTotalRupees, false),
                                        style = TextStyle(
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = TabularNumsFeature
                                        ),
                                        color = KwText,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                if (line.lineDiscountRupees > BigDecimal.ZERO) {
                                    PreviewSubRow(
                                        label = tr("Item discount", "सामान छूट"),
                                        value = "−${CurrencyUtils.formatInr(line.lineDiscountRupees, false)}"
                                    )
                                }
                                if (line.adjustmentRupees.compareTo(BigDecimal.ZERO) != 0) {
                                    val prefix = if (line.adjustmentRupees > BigDecimal.ZERO) "+" else "−"
                                    PreviewSubRow(
                                        label = tr("Adjustment", "समायोजन"),
                                        value = "$prefix${CurrencyUtils.formatInr(line.adjustmentRupees.abs(), false)}"
                                    )
                                }
                            }

                            if (idx < previewLines.lastIndex) {
                                HorizontalDivider(thickness = 1.dp, color = KwBorder)
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = KwBorder)

                        // Breakdown: Items, + Shipping, − Discount (with %), + GST (zero rows hidden!)
                        if (hasAnyBreakdownExtra) {
                            PreviewAmountRow(
                                label = tr("Items", "सामान"),
                                value = CurrencyUtils.formatInr(bill.itemsSubtotal, false)
                            )
                            if (bill.shippingCharge > BigDecimal.ZERO) {
                                PreviewAmountRow(
                                    label = tr("+ Shipping", "+ भाड़ा"),
                                    value = CurrencyUtils.formatInr(bill.shippingCharge, false)
                                )
                            }
                            if (bill.billDiscountAmount > BigDecimal.ZERO) {
                                val pctSuffix = bill.billDiscountPercent?.let {
                                    " (${it.stripTrailingZeros().toPlainString()}%)"
                                } ?: ""
                                PreviewAmountRow(
                                    label = tr("− Discount$pctSuffix", "− छूट$pctSuffix"),
                                    value = "−${CurrencyUtils.formatInr(bill.billDiscountAmount, false)}"
                                )
                            }
                            if (bill.gstTaxAmount > BigDecimal.ZERO) {
                                PreviewAmountRow(
                                    label = if (bill.gstInclusive) tr("Incl. GST", "GST सहित") else tr("+ GST", "+ GST"),
                                    value = CurrencyUtils.formatInr(bill.gstTaxAmount, false)
                                )
                                if (layoutConfig.showGstSplit) {
                                    val cgst = bill.gstTaxAmount.divide(BigDecimal("2"), 2, RoundingMode.HALF_UP)
                                    val sgst = bill.gstTaxAmount.subtract(cgst)
                                    PreviewSubRow(
                                        label = tr("CGST · SGST", "CGST · SGST"),
                                        value = "${CurrencyUtils.formatInr(cgst, true)} · ${CurrencyUtils.formatInr(sgst, true)}"
                                    )
                                }
                            }
                            if (bill.roundOffAmount.compareTo(BigDecimal.ZERO) != 0) {
                                val sign = if (bill.roundOffAmount > BigDecimal.ZERO) "+ " else "− "
                                PreviewAmountRow(
                                    label = tr("Round off", "राउंड ऑफ"),
                                    value = "$sign${CurrencyUtils.formatInr(bill.roundOffAmount.abs(), true)}"
                                )
                            }
                            HorizontalDivider(thickness = 1.dp, color = KwBorder)
                        }

                        // Bill amount (22sp bold, normal KwText)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = tr("Bill amount", "कुल बिल राशि"),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwText
                            )
                            Text(
                                text = CurrencyUtils.formatInr(bill.subtotal, false),
                                style = TextStyle(
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = KwText
                            )
                        }

                        // Payer share (when a payer covers part or all of the bill)
                        if (bill.payerAmount > BigDecimal.ZERO) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = tr(
                                        "Paid by ${bill.payerName.ifBlank { "Payer" }}",
                                        "भुगतानकर्ता: ${bill.payerName.ifBlank { "पेयर" }}"
                                    ),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwTextSecondary
                                )
                                Text(
                                    text = CurrencyUtils.formatInr(bill.payerAmount, false),
                                    style = TextStyle(
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = TabularNumsFeature
                                    ),
                                    color = KwClear
                                )
                            }
                        }

                        // Received · Cash / Online / Unpaid (hide when full payer bill with ₹0 cash/online)
                        if (bill.payerAmount <= BigDecimal.ZERO || bill.paidAmount > BigDecimal.ZERO) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = tr("Received · $paymentMethodLabel", "प्राप्त · $paymentMethodLabel"),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = KwTextSecondary
                                )
                                Text(
                                    text = CurrencyUtils.formatInr(bill.paidAmount, false),
                                    style = TextStyle(
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = TabularNumsFeature
                                    ),
                                    color = if (bill.paidAmount > BigDecimal.ZERO) KwClear else KwTextSecondary
                                )
                            }
                        }

                        // Udhari due + optional Due date pill (hidden when ₹0; NEVER ruby!)
                        if (!isWalkIn && bill.udhariAmount > BigDecimal.ZERO) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = tr("Udhari due", "बाक़ी उधारी"),
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KwUdhari
                                    )
                                    if (bill.dueDateMillis != null) {
                                        KwQuietTerracottaPill(
                                            text = "Due ${dueShortFmt.format(Date(bill.dueDateMillis))}"
                                        )
                                    }
                                }
                                Text(
                                    text = CurrencyUtils.formatInr(bill.udhariAmount, false),
                                    style = TextStyle(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = TabularNumsFeature
                                    ),
                                    color = KwText
                                )
                            }
                        }

                        // New udhari total (for Customer bills)
                        if (!isWalkIn) {
                            HorizontalDivider(thickness = 1.dp, color = KwBorder)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = tr("New udhari total", "कुल नई उधारी"),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwTextSecondary
                                )
                                Text(
                                    text = CurrencyUtils.formatInr(bill.newTotalUdhari, false),
                                    style = TextStyle(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = TabularNumsFeature
                                    ),
                                    color = if (isCustomerOverdue) KwOverdue else KwText
                                )
                            }
                        }

                        // Private notes (shopkeeper only, never shared)
                        if (privateNotes.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = KwRaised,
                                border = BorderStroke(1.dp, KwBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = tr("Private note · not shared", "निजी नोट · शेयर नहीं होगा"),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KwTextMuted
                                    )
                                    Text(
                                        text = privateNotes,
                                        fontSize = 13.5.sp,
                                        color = KwTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Optional Audit history (shown cleanly when opened from All Bills & edits/returns exist)
            if (!showSavedBanner && auditLogs.isNotEmpty()) {
                item(key = "preview_audit_card") {
                    Surface(
                        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                        color = KwCard,
                        border = BorderStroke(1.dp, KwBorder),
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = tr("HISTORY", "इतिहास"),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.7.sp,
                                color = KwTextSecondary
                            )
                            auditLogs.forEach { log ->
                                val title = when (log.actionType) {
                                    "EDIT" -> "Edited · ${log.productName} ${log.previousSummary} → ${log.newSummary}"
                                    "RETURN" -> "Returned · ${log.productName} (${log.newSummary})"
                                    "CANCEL" -> "Bill deleted · ${log.reason}"
                                    else -> "${log.actionType} · ${log.productName}"
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = title,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KwText
                                    )
                                    Text(
                                        text = "${auditTimeFmt.format(Date(log.timestamp))} · ${log.performedByUserName}",
                                        fontSize = 12.sp,
                                        color = KwTextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    // Delete bill confirmation bottom sheet (§6: customer, amount, date, solid ruby Delete + neutral Cancel)
    if (showDeleteConfirmSheet && onDeleteBill != null) {
        KwDeleteConfirmSheet(
            title = tr("Delete Bill $displayBillNo?", "बिल $displayBillNo हटाएं?"),
            targetName = if (isWalkIn) tr("Walk-in Cash", "नकद ग्राहक") else bill.customerName,
            detailLine = "${CurrencyUtils.formatInr(bill.subtotal, false)} · ${deleteDateFmt.format(Date(bill.date))}",
            confirmLabel = tr("Delete", "हटाएं"),
            onDismiss = { showDeleteConfirmSheet = false },
            onConfirmDelete = {
                showDeleteConfirmSheet = false
                onDeleteBill()
            }
        )
    }
}

@Composable
private fun PreviewAmountRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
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
            color = KwText
        )
    }
}

@Composable
private fun PreviewSubRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            color = KwTextMuted
        )
        Text(
            text = value,
            style = TextStyle(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = TabularNumsFeature
            ),
            color = KwTextSecondary
        )
    }
}
