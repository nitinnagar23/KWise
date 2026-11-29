package com.example.ui.billing

import android.app.DatePickerDialog
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BillData
import com.example.model.Customer
import com.example.model.Product
import com.example.ui.components.KwFilterChip
import com.example.ui.components.KwMoneyState
import com.example.ui.components.KwPrimaryButton
import com.example.ui.components.KwQuietButton
import com.example.ui.components.KwSecondaryButton
import com.example.ui.components.KwSegmentedControl
import com.example.ui.components.KwStatusPill
import com.example.ui.components.QrCodeView
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwClearPillBg
import com.example.ui.theme.KwClearPillBorder
import com.example.ui.theme.KwGoldLine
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
import com.example.util.BillGenerator
import com.example.util.CurrencyUtils
import com.example.util.tr
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ============================================================================
// STEP 5: REVIEW & PAY (Guidelines v1.0 §7)
// ============================================================================

@Composable
fun NewSaleBillReviewScreen(
    billNumberLabel: String,
    billDateMillis: Long,
    isWalkInCash: Boolean,
    selectedCustomer: Customer?,
    isCustomerOverdue: Boolean,
    detailedLines: List<Triple<BillCartLine, Product, LineCalculationBreakdown>>,
    shippingStr: String,
    billDiscountMode: ItemDiscountMode,
    billDiscountStr: String,
    gstEnabled: Boolean,
    paymentType: BillPaymentType,
    paidAmountStr: String,
    promiseDateMillis: Long?,
    privateNotes: String,
    notePhotoUri: String?,
    summary: BillFinancialSummary,
    shopUpiId: String,
    isSaving: Boolean,
    canSave: Boolean,
    snackbarHostState: SnackbarHostState,
    onBackToEdit: () -> Unit,
    onSharePreview: () -> Unit,
    onShippingChange: (String) -> Unit,
    onBillDiscountModeChange: (ItemDiscountMode) -> Unit,
    onBillDiscountChange: (String) -> Unit,
    onPaymentTypeChange: (BillPaymentType) -> Unit,
    onPaidAmountChange: (String) -> Unit,
    onPromiseDateChange: (Long?) -> Unit,
    onPrivateNotesChange: (String) -> Unit,
    onNotePhotoUriChange: (String?) -> Unit,
    onConfirmSaveAndShare: () -> Unit
) {
    BackHandler { onBackToEdit() }

    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("d MMM yyyy", Locale.getDefault()) }
    val promiseShortFmt = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }

    var showExtraCharges by remember {
        mutableStateOf(
            shippingStr.isNotBlank() || billDiscountStr.isNotBlank() || gstEnabled
        )
    }
    var showNotesSection by remember {
        mutableStateOf(privateNotes.isNotBlank() || !notePhotoUri.isNullOrBlank())
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onNotePhotoUriChange(uri.toString())
        }
    }

    val customerTitle = if (isWalkInCash) {
        tr("Walk-in Cash", "नकद ग्राहक")
    } else {
        selectedCustomer?.name ?: tr("Customer", "ग्राहक")
    }
    val headerSubtitle = "Bill #$billNumberLabel · $customerTitle · ${dateFmt.format(Date(billDateMillis))}"

    val itemsPreviewLine = remember(detailedLines) {
        val names = detailedLines.map { it.second.feedName }
        when {
            names.isEmpty() -> ""
            names.size <= 2 -> names.joinToString(", ")
            else -> "${names.take(2).joinToString(", ")} + ${names.size - 2} more"
        }
    }

    val creditGuardText = remember(selectedCustomer, isCustomerOverdue, summary.newUdhariTotal, isWalkInCash) {
        if (isWalkInCash || selectedCustomer == null) null
        else formatCreditGuardMessage(
            customer = selectedCustomer,
            isOverdue = isCustomerOverdue,
            newUdhariTotal = summary.newUdhariTotal,
            isReviewStep = true
        )
    }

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
                    onClick = onBackToEdit,
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    color = KwRaised,
                    border = BorderStroke(1.dp, KwBorder),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .size(KwTokens.MIN_TAP_AREA_DP.dp)
                        .testTag("review_back_btn")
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
                        text = tr("Review & pay", "जांचें और भुगतान करें"),
                        style = TextStyle(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 24.sp
                        ).forBilingualText(tr("Review & pay", "जांचें और भुगतान करें")),
                        color = KwText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = headerSubtitle,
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

                Surface(
                    onClick = onSharePreview,
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    color = KwRaised,
                    border = BorderStroke(1.dp, KwBorder),
                    shadowElevation = 0.dp,
                    modifier = Modifier.size(KwTokens.MIN_TAP_AREA_DP.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = tr("Share preview", "बिल शेयर करें"),
                            tint = KwText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        },
        bottomBar = {
            // Sticky shadowless footer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KwCard)
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(thickness = 1.dp, color = KwBorder)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 14.dp)
                ) {
                    KwPrimaryButton(
                        text = tr(
                            "Save & Share Bill · ${CurrencyUtils.formatInr(summary.billAmount)}",
                            "बिल सेव और शेयर करें · ${CurrencyUtils.formatInr(summary.billAmount)}"
                        ),
                        onClick = onConfirmSaveAndShare,
                        enabled = canSave,
                        isLoading = isSaving,
                        strongHaptic = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("review_save_share_btn")
                    )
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
            // 1. Items summary row ("N items", preview, subtotal, Edit link)
            item(key = "review_items_summary") {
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
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = tr("${detailedLines.size} items", "${detailedLines.size} सामान"),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwText
                            )
                            if (itemsPreviewLine.isNotBlank()) {
                                Text(
                                    text = itemsPreviewLine,
                                    fontSize = 13.sp,
                                    color = KwTextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = CurrencyUtils.formatInr(summary.itemsSubtotal),
                                style = TextStyle(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = KwText
                            )
                            Text(
                                text = tr("Edit", "बदलें"),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwPrimary,
                                modifier = Modifier
                                    .clickable { onBackToEdit() }
                                    .padding(top = 2.dp)
                            )
                        }
                    }
                }
            }

            // 2. Extra charges (collapsed by default: Shipping, discount)
            item(key = "review_extra_charges") {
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
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showExtraCharges = !showExtraCharges },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr("Extra charges", "अतिरिक्त शुल्क / छूट"),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwText
                                )
                                Text(
                                    text = tr("Shipping, bill discount", "भाड़ा, बिल छूट"),
                                    fontSize = 12.5.sp,
                                    color = KwTextSecondary
                                )
                            }
                            Text(
                                text = if (showExtraCharges) tr("Hide", "छुपाएं") else tr("+ Add", "+ जोड़ें"),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwPrimary
                            )
                        }

                        AnimatedVisibility(visible = showExtraCharges) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                HorizontalDivider(thickness = 1.dp, color = KwBorder)

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = tr("Shipping / delivery", "भाड़ा / ढुलाई"),
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KwText
                                    )
                                    KwBillFocusInputBox(
                                        value = shippingStr,
                                        onValueChange = { raw ->
                                            if (raw.isEmpty() || raw.matches(Regex("^\\d*\\.?\\d*$"))) {
                                                onShippingChange(raw)
                                            }
                                        },
                                        placeholder = "0",
                                        prefixText = "₹",
                                        keyboardType = KeyboardType.Number,
                                        isTabular = true
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = tr("Bill discount", "बिल छूट"),
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KwText
                                    )
                                    KwSegmentedControl(
                                        options = listOf(tr("Rupee", "रुपये"), tr("Percent", "प्रतिशत")),
                                        selectedIndex = if (billDiscountMode == ItemDiscountMode.RUPEE) 0 else 1,
                                        onSelect = { idx ->
                                            onBillDiscountModeChange(
                                                if (idx == 0) ItemDiscountMode.RUPEE else ItemDiscountMode.PERCENT
                                            )
                                        }
                                    )
                                    KwBillFocusInputBox(
                                        value = billDiscountStr,
                                        onValueChange = { raw ->
                                            if (raw.isEmpty() || raw.matches(Regex("^\\d*\\.?\\d*$"))) {
                                                onBillDiscountChange(raw)
                                            }
                                        },
                                        placeholder = "0",
                                        prefixText = if (billDiscountMode == ItemDiscountMode.RUPEE) "₹" else "%",
                                        keyboardType = KeyboardType.Number,
                                        isTabular = true
                                    )
                                }

                                // Breakdown
                                Surface(
                                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                                    color = KwRaised,
                                    border = BorderStroke(1.dp, KwBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        BreakdownRow(tr("Items", "सामान"), CurrencyUtils.formatInr(summary.itemsSubtotal))
                                        if (summary.shippingRupees > BigDecimal.ZERO) {
                                            BreakdownRow(tr("+ Shipping", "+ भाड़ा"), CurrencyUtils.formatInr(summary.shippingRupees))
                                        }
                                        if (summary.billDiscountRupees > BigDecimal.ZERO) {
                                            BreakdownRow(tr("− Discount", "− छूट"), CurrencyUtils.formatInr(summary.billDiscountRupees))
                                        }
                                        if (gstEnabled) {
                                            BreakdownRow(tr("+ GST (5%)", "+ GST (5%)"), CurrencyUtils.formatInr(summary.gstTaxRupees))
                                        }
                                        HorizontalDivider(thickness = 1.dp, color = KwBorder)
                                        BreakdownRow(
                                            tr("Bill amount", "बिल राशि"),
                                            CurrencyUtils.formatInr(summary.billAmount),
                                            bold = true
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Bill amount hero card (26sp bold tabular, normal text color)
            item(key = "review_bill_amount") {
                Surface(
                    shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                    color = KwCard,
                    border = BorderStroke(1.dp, KwBorder),
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(KwGoldLine)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = tr("Bill amount", "कुल बिल राशि"),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwTextSecondary
                            )
                            Text(
                                text = CurrencyUtils.formatInr(summary.billAmount),
                                style = TextStyle(
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = KwText
                            )
                        }
                    }
                }
            }

            // 4. Payment segmented control (Walk-in Cash hides Unpaid!)
            item(key = "review_payment_card") {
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
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = tr("PAYMENT", "भुगतान"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                            color = KwTextSecondary
                        )

                        val options = if (isWalkInCash) {
                            listOf(tr("Cash", "नकद"), tr("Online", "ऑनलाइन"))
                        } else {
                            listOf(tr("Unpaid", "उधार"), tr("Cash", "नकद"), tr("Online", "ऑनलाइन"))
                        }
                        val selectedIndex = if (isWalkInCash) {
                            if (paymentType == BillPaymentType.ONLINE) 1 else 0
                        } else {
                            when (paymentType) {
                                BillPaymentType.UNPAID -> 0
                                BillPaymentType.CASH -> 1
                                BillPaymentType.ONLINE -> 2
                            }
                        }

                        KwSegmentedControl(
                            options = options,
                            selectedIndex = selectedIndex,
                            onSelect = { idx ->
                                val nextType = if (isWalkInCash) {
                                    if (idx == 1) BillPaymentType.ONLINE else BillPaymentType.CASH
                                } else {
                                    when (idx) {
                                        0 -> BillPaymentType.UNPAID
                                        1 -> BillPaymentType.CASH
                                        else -> BillPaymentType.ONLINE
                                    }
                                }
                                onPaymentTypeChange(nextType)
                            }
                        )

                        if (paymentType == BillPaymentType.UNPAID && !isWalkInCash) {
                            // Unpaid: hide Received, show optional due date chips
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = tr("Optional payment due date", "भुगतान की अनुमानित तारीख़ (वैकल्पिक)"),
                                    fontSize = 13.sp,
                                    color = KwTextSecondary
                                )
                                val nowCal = Calendar.getInstance()
                                val in7Days = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 7) }.timeInMillis
                                val in15Days = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 15) }.timeInMillis

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    KwFilterChip(
                                        label = tr("In 7 days", "7 दिन में"),
                                        selected = promiseDateMillis != null && kotlin.math.abs(promiseDateMillis - in7Days) < 86_400_000L,
                                        onClick = { onPromiseDateChange(in7Days) }
                                    )
                                    KwFilterChip(
                                        label = tr("In 15 days", "15 दिन में"),
                                        selected = promiseDateMillis != null && kotlin.math.abs(promiseDateMillis - in15Days) < 86_400_000L,
                                        onClick = { onPromiseDateChange(in15Days) }
                                    )
                                    KwFilterChip(
                                        label = if (promiseDateMillis != null) {
                                            tr("Due ${promiseShortFmt.format(Date(promiseDateMillis))}", "तारीख़ ${promiseShortFmt.format(Date(promiseDateMillis))}")
                                        } else {
                                            tr("Pick date", "तारीख़ चुनें")
                                        },
                                        selected = promiseDateMillis != null,
                                        onClick = {
                                            val cal = Calendar.getInstance()
                                            DatePickerDialog(
                                                pickerThemedContext(context),
                                                { _, y, m, d ->
                                                    val chosen = Calendar.getInstance().apply {
                                                        set(y, m, d, 9, 0, 0)
                                                    }
                                                    onPromiseDateChange(chosen.timeInMillis)
                                                },
                                                cal.get(Calendar.YEAR),
                                                cal.get(Calendar.MONTH),
                                                cal.get(Calendar.DAY_OF_MONTH)
                                            ).show()
                                        }
                                    )
                                }
                            }
                        } else {
                            // Cash or Online: show Received input + Full / Half quick-fill chips
                            val fullBillStr = summary.billAmount.setScale(0, RoundingMode.HALF_UP).toPlainString()
                            val halfBill = summary.billAmount.divide(BigDecimal("2"), 0, RoundingMode.HALF_UP)
                            val halfBillStr = halfBill.toPlainString()

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = tr("Received", "प्राप्त राशि"),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwText
                                )
                                KwBillFocusInputBox(
                                    value = if (isWalkInCash) fullBillStr else paidAmountStr,
                                    onValueChange = { raw ->
                                        if (!isWalkInCash && (raw.isEmpty() || raw.matches(Regex("^\\d*\\.?\\d*$")))) {
                                            onPaidAmountChange(raw)
                                        }
                                    },
                                    placeholder = "0",
                                    prefixText = "₹",
                                    keyboardType = KeyboardType.Number,
                                    enabled = !isWalkInCash,
                                    isTabular = true,
                                    modifier = Modifier.testTag("review_received_input")
                                )

                                if (!isWalkInCash && summary.billAmount > BigDecimal.ZERO) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        KwFilterChip(
                                            label = tr(
                                                "Full ${CurrencyUtils.formatInr(summary.billAmount)}",
                                                "पूरा ${CurrencyUtils.formatInr(summary.billAmount)}"
                                            ),
                                            selected = paidAmountStr == fullBillStr,
                                            onClick = { onPaidAmountChange(fullBillStr) }
                                        )
                                        KwFilterChip(
                                            label = tr(
                                                "Half ${CurrencyUtils.formatInr(halfBill)}",
                                                "आधा ${CurrencyUtils.formatInr(halfBill)}"
                                            ),
                                            selected = paidAmountStr == halfBillStr,
                                            onClick = { onPaidAmountChange(halfBillStr) }
                                        )
                                    }
                                }

                                if (summary.receivedExceedsBill) {
                                    Text(
                                        text = tr("More than the bill amount.", "प्राप्त राशि बिल से अधिक है।"),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = KwUdhari
                                    )
                                }

                                if (paymentType == BillPaymentType.ONLINE && shopUpiId.isNotBlank()) {
                                    Text(
                                        text = tr(
                                            "UPI QR code for $shopUpiId will be ready right after saving.",
                                            "सेव करने के तुरंत बाद $shopUpiId का UPI QR कोड दिखेगा।"
                                        ),
                                        fontSize = 12.5.sp,
                                        color = KwTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Balance due card (hidden when balance due == ₹0)
            if (!isWalkInCash && summary.balanceDue > BigDecimal.ZERO) {
                item(key = "review_balance_due") {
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
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = tr("Balance due", "बाक़ी राशि"),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwTextSecondary
                                )
                                KwStatusPill(
                                    state = KwMoneyState.HAS_UDHARI,
                                    label = tr("Goes to udhari", "उधारी में जुड़ेगा")
                                )
                            }

                            Text(
                                text = CurrencyUtils.formatInr(summary.balanceDue),
                                style = TextStyle(
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = KwText // Never ruby per Guidelines v1.0 §7
                            )

                            if (!creditGuardText.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = KwUdhariPillBg,
                                    border = BorderStroke(1.dp, KwUdhariPillBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = creditGuardText,
                                            style = TextStyle(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                lineHeight = 19.sp,
                                                fontFeatureSettings = TabularNumsFeature
                                            ).forBilingualText(creditGuardText),
                                            color = KwUdhari
                                        )
                                        if (summary.isHardBlockedByLimit && summary.amountNeededToStayUnderLimit > BigDecimal.ZERO) {
                                            KwSecondaryButton(
                                                text = tr(
                                                    "Pay ${CurrencyUtils.formatInr(summary.amountNeededToStayUnderLimit)} now",
                                                    "अभी ${CurrencyUtils.formatInr(summary.amountNeededToStayUnderLimit)} जमा करें"
                                                ),
                                                onClick = {
                                                    onPaymentTypeChange(BillPaymentType.CASH)
                                                    onPaidAmountChange(
                                                        summary.amountNeededToStayUnderLimit
                                                            .setScale(0, RoundingMode.HALF_UP)
                                                            .toPlainString()
                                                    )
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Notes or photos (dashed private row, optional)
            item(key = "review_notes_row") {
                if (!showNotesSection) {
                    KwBillDashedRowButton(
                        text = tr("Add notes or photos · private", "नोट या फ़ोटो जोड़ें · निजी"),
                        icon = Icons.Default.NoteAdd,
                        onClick = { showNotesSection = true }
                    )
                } else {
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
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tr("Private notes & photo", "निजी नोट और फ़ोटो"),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwText
                                )
                                Text(
                                    text = tr("Not printed on bill", "बिल पर नहीं दिखेगा"),
                                    fontSize = 12.sp,
                                    color = KwTextMuted
                                )
                            }
                            KwBillFocusInputBox(
                                value = privateNotes,
                                onValueChange = onPrivateNotesChange,
                                placeholder = tr("Write a private note for this bill…", "इस बिल के लिए निजी नोट लिखें…"),
                                singleLine = false
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                KwSecondaryButton(
                                    text = if (notePhotoUri.isNullOrBlank()) {
                                        tr("Attach photo", "फ़ोटो जोड़ें")
                                    } else {
                                        tr("Change photo", "फ़ोटो बदलें")
                                    },
                                    leadingIcon = Icons.Default.AttachFile,
                                    onClick = { photoPickerLauncher.launch("image/*") }
                                )
                                if (!notePhotoUri.isNullOrBlank()) {
                                    TextButton(onClick = { onNotePhotoUriChange(null) }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = null,
                                            tint = KwTextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = tr("Remove photo", "हटाएं"),
                                            color = KwTextSecondary,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun BreakdownRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = if (bold) 14.5.sp else 13.5.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) KwText else KwTextSecondary
        )
        Text(
            text = value,
            style = TextStyle(
                fontSize = if (bold) 15.sp else 13.5.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
                fontFeatureSettings = TabularNumsFeature
            ),
            color = KwText
        )
    }
}

// ============================================================================
// STEP 6: SAVED & SHARE BILL (Guidelines v1.0 §2 & §7)
// ============================================================================

@Composable
fun NewSaleBillSavedScreen(
    bill: BillData,
    shopName: String,
    shopUpiId: String,
    paymentType: BillPaymentType,
    snackbarHostState: SnackbarHostState,
    onNewBill: () -> Unit,
    onDone: () -> Unit
) {
    BackHandler { onDone() }

    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("d MMM yyyy · h:mm a", Locale.getDefault()) }

    val upiUri = remember(shopUpiId, shopName, bill.paidAmount, bill.billNumber) {
        if (shopUpiId.isBlank()) ""
        else {
            val encodedName = URLEncoder.encode(shopName.ifBlank { "KhataWise" }, "UTF-8")
            val amount = (if (bill.paidAmount > BigDecimal.ZERO) bill.paidAmount else bill.subtotal)
                .setScale(2, RoundingMode.HALF_UP)
                .toPlainString()
            "upi://pay?pa=${shopUpiId.trim()}&pn=$encodedName&am=$amount&cu=INR&tn=Bill%20${bill.billNumber}"
        }
    }

    Scaffold(
        containerColor = KwBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = KwTokens.SCREEN_PADDING_DP.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "saved_header_card") {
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
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(KwClearPillBg)
                                .border(1.dp, KwClearPillBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = KwClear,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        Text(
                            text = tr("Bill #${bill.billNumber} saved", "बिल #${bill.billNumber} सेव हुआ"),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwText
                        )
                        Text(
                            text = "${bill.customerName} · ${dateFmt.format(Date(bill.date))}",
                            fontSize = 13.5.sp,
                            color = KwTextSecondary
                        )

                        HorizontalDivider(thickness = 1.dp, color = KwBorder)

                        BreakdownRow(tr("Bill amount", "बिल राशि"), CurrencyUtils.formatInr(bill.subtotal), bold = true)
                        BreakdownRow(tr("Received", "प्राप्त राशि"), CurrencyUtils.formatInr(bill.paidAmount))
                        if (bill.udhariAmount > BigDecimal.ZERO) {
                            BreakdownRow(tr("Added to udhari", "उधारी में जुड़ा"), CurrencyUtils.formatInr(bill.udhariAmount))
                            BreakdownRow(tr("New udhari total", "कुल नई उधारी"), CurrencyUtils.formatInr(bill.newTotalUdhari), bold = true)
                        }
                    }
                }
            }

            // Show UPI QR if paid Online and shop UPI ID is configured
            if (paymentType == BillPaymentType.ONLINE && upiUri.isNotBlank()) {
                item(key = "saved_upi_qr") {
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
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = tr("Scan to pay via UPI", "UPI से भुगतान के लिए स्कैन करें"),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwText
                            )
                            QrCodeView(data = upiUri, size = 180.dp)
                            Text(
                                text = shopUpiId,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = KwTextSecondary
                            )
                        }
                    }
                }
            }

            // Share & Next Actions
            item(key = "saved_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    KwPrimaryButton(
                        text = tr("Share on WhatsApp", "WhatsApp पर शेयर करें"),
                        leadingIcon = Icons.Default.Share,
                        onClick = {
                            BillGenerator.shareTextBill(
                                context = context,
                                bill = bill,
                                shopName = shopName.ifBlank { "KhataWise" }
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("saved_share_whatsapp_btn")
                    )

                    KwSecondaryButton(
                        text = tr("Share picture receipt", "रसीद फ़ोटो शेयर करें"),
                        leadingIcon = Icons.Default.Image,
                        onClick = {
                            BillGenerator.sharePictureBill(
                                context = context,
                                bill = bill,
                                shopName = shopName.ifBlank { "KhataWise" }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KwQuietButton(
                            text = tr("New bill", "नया बिल"),
                            leadingIcon = Icons.Default.Add,
                            onClick = onNewBill,
                            modifier = Modifier.weight(1f)
                        )
                        KwQuietButton(
                            text = tr("Done", "हो गया"),
                            onClick = onDone,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
