package com.example.ui.purchases

import com.example.ui.theme.pickerThemedContext
import com.example.ui.theme.KwSurface
import com.example.ui.theme.kw
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import com.example.util.safeStartActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.repository.CattleFeedRepository
import com.example.model.AppSettings
import com.example.model.PurchaseInvoice
import com.example.model.SupplierKhataSummary
import com.example.model.SupplierLedgerEntry
import com.example.model.User
import com.example.reports.SupplierProfileSummary
import com.example.ui.billing.SelectSupplierSheet
import com.example.ui.theme.FlatDarkBg
import com.example.ui.theme.FlatDarkBorder
import com.example.ui.theme.FlatDarkCard
import com.example.ui.theme.FlatTextMuted
import com.example.ui.theme.FlatTextPrimary
import com.example.ui.theme.FlatTextSecondary
import com.example.util.CurrencyUtils
import com.example.util.tr
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.focus.onFocusChanged
import com.example.model.SupplierPayment
import com.example.purchases.SupplierDueInfo
import com.example.purchases.SuppliersLogic
import com.example.ui.billing.KwBillFocusInputBox
import com.example.ui.billing.KwBillSheetDragHandle
import com.example.ui.billing.KwBillSheetHeader
import com.example.ui.components.KwFilterChip
import com.example.ui.components.KwPrimaryButton
import com.example.ui.components.KwSecondaryButton
import com.example.ui.components.KwSegmentedControl
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwClearPillBg
import com.example.ui.theme.KwOverdue
import com.example.ui.theme.KwOverduePillBg
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextMuted
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwTokens
import com.example.ui.theme.KwUdhari
import com.example.ui.theme.TabularNumsFeature

private val CashbookBannerBg: Color get() = KwRaised
private val CashbookBannerBorder: Color get() = KwBorder
private val CashbookBannerText: Color get() = KwTextSecondary
private val CashbookAddedCardBg: Color get() = KwRaised
private val StatementTableHeaderBg: Color get() = kw(0xFFF3F5F9)
private val AmberCoinColor: Color get() = kw(0xFFF59E0B)
// ============================================================================
// §8 PAY SUPPLIER FULL-SCREEN FLOW + VOUCHER CONFIRMATION
// ============================================================================
@Composable
fun PaySupplierFlowScreen(
    initialSummary: SupplierKhataSummary?,
    allSummaries: List<SupplierKhataSummary>,
    allInvoices: List<PurchaseInvoice>,
    allPayments: List<SupplierPayment> = emptyList(),
    metadataMap: Map<String, SupplierProfileMetadata>,
    dueInfoMap: Map<String, SupplierDueInfo> = emptyMap(),
    repository: CattleFeedRepository,
    currentUser: User?,
    onBack: () -> Unit,
    onViewSupplierKhata: (String) -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentStep by remember { mutableIntStateOf(1) } // 1 = Pay supplier form, 2 = Payment recorded

    val activeSummaries = remember(allSummaries, metadataMap) {
        allSummaries.filter { s ->
            val key = s.wholesalerName.trim().lowercase(Locale.ROOT)
            metadataMap[key]?.isActiveSupplier != false
        }
    }

    val hasSuppliers = activeSummaries.isNotEmpty() || initialSummary != null
    var selectedSummary by remember(initialSummary, activeSummaries) {
        mutableStateOf(
            initialSummary
                ?: activeSummaries.firstOrNull { it.balancePayable > BigDecimal.ZERO }
                ?: activeSummaries.firstOrNull()
                ?: SupplierKhataSummary(wholesalerName = "", balancePayable = BigDecimal.ZERO)
        )
    }
    var supplierDropdownOpen by remember { mutableStateOf(false) }

    // Snapshot values captured right before saving
    var confirmedOwedBefore by remember { mutableStateOf(BigDecimal.ZERO) }
    var confirmedPaidAmount by remember { mutableStateOf(BigDecimal.ZERO) }
    var confirmedRemainingOwed by remember { mutableStateOf(BigDecimal.ZERO) }
    var confirmedAdvance by remember { mutableStateOf(BigDecimal.ZERO) }

    val selectedKey = selectedSummary.wholesalerName.trim().lowercase(Locale.ROOT)
    val meta = metadataMap[selectedKey]
    val creditDays = meta?.creditPeriodDays ?: 15

    val supplierInvoices = remember(allInvoices, selectedKey) {
        allInvoices.filter { !it.isDeleted && it.wholesalerName.trim().lowercase(Locale.ROOT) == selectedKey }
    }
    val supplierPayments = remember(allPayments, selectedKey) {
        allPayments.filter { !it.isDeleted && it.wholesalerName.trim().lowercase(Locale.ROOT) == selectedKey }
    }

    val dueInfo = remember(dueInfoMap, selectedKey, supplierInvoices, supplierPayments, meta) {
        dueInfoMap[selectedKey] ?: SuppliersLogic.computeSupplierDueInfo(
            wholesalerName = selectedSummary.wholesalerName,
            openingBalance = meta?.openingBalance ?: BigDecimal.ZERO,
            invoices = supplierInvoices,
            payments = supplierPayments,
            creditPeriodDays = creditDays
        )
    }

    val owedBefore = dueInfo.amountOwed

    // §8: Default is EMPTY (not pre-filled!)
    var amountInput by remember(selectedSummary.wholesalerName) { mutableStateOf("") }
    var amountFieldFocused by remember { mutableStateOf(false) }

    val enteredAmount = remember(amountInput) {
        amountInput.replace(",", "").replace("₹", "").trim().toBigDecimalOrNull()?.max(BigDecimal.ZERO)
            ?: BigDecimal.ZERO
    }

    var paymentMode by remember { mutableStateOf("CASH") } // CASH, UPI, BANK
    var paymentTimestamp by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var payAgainstOldestFirst by remember { mutableStateOf(true) }
    var referenceNote by remember { mutableStateOf("") }
    var attachedReceiptUri by remember { mutableStateOf<Uri?>(null) }
    var recordedVoucherNo by remember { mutableStateOf("PV-024") }

    val receiptPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) attachedReceiptUri = uri
    }

    // Live unpaid bills after FIFO settlement of prior payments (§10)
    val unpaidBillsWithBalance = remember(supplierInvoices, supplierPayments, meta) {
        val unpaidMap = SuppliersLogic.computeUnpaidInvoiceBalances(
            openingBalance = meta?.openingBalance ?: BigDecimal.ZERO,
            invoices = supplierInvoices,
            payments = supplierPayments
        )
        supplierInvoices
            .mapNotNull { inv ->
                val rem = unpaidMap[inv.id] ?: return@mapNotNull null
                if (rem > BigDecimal.ZERO) inv to rem else null
            }
            .sortedBy { it.first.date }
    }

    // For "Choose bills" mode: per-bill editable pay amount strings
    val chosenBillAmounts = remember(selectedSummary.wholesalerName, unpaidBillsWithBalance) {
        androidx.compose.runtime.mutableStateMapOf<String, String>()
    }

    val shortDateFmt = remember { SimpleDateFormat("d MMM", Locale.ENGLISH) }
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.ENGLISH) }

    val outcome = remember(owedBefore, enteredAmount) {
        SuppliersLogic.computePaySupplierOutcome(owedBefore, enteredAmount)
    }

    // Recent payment amounts for Quick amounts chips (§8)
    val recentPaymentAmounts = remember(supplierPayments, allPayments) {
        (supplierPayments.sortedByDescending { it.date }.map { it.amount } +
            allPayments.sortedByDescending { it.date }.map { it.amount })
    }
    val quickOptions = remember(owedBefore, recentPaymentAmounts) {
        SuppliersLogic.buildQuickPayAmounts(owedBefore, recentPaymentAmounts)
    }

    val supplierCardSubtitle = remember(dueInfo, meta) {
        val parts = mutableListOf<String>()
        if (dueInfo.amountOwed > BigDecimal.ZERO) {
            if (dueInfo.nextDueMillis != null) {
                parts.add(if (dueInfo.isOverdue) dueInfo.dueStatusLabel else "Next due ${shortDateFmt.format(Date(dueInfo.nextDueMillis))}")
            }
            parts.add("You owe ${CurrencyUtils.formatInr(dueInfo.amountOwed)}")
        } else if (dueInfo.advanceAmount > BigDecimal.ZERO) {
            parts.add("Advance ${CurrencyUtils.formatInr(dueInfo.advanceAmount)}")
        } else {
            val city = meta?.city?.trim().orEmpty()
            if (city.isNotEmpty()) parts.add(city)
            parts.add("Clear")
        }
        parts.joinToString(" · ")
    }

    val allocations = remember(
        payAgainstOldestFirst,
        unpaidBillsWithBalance,
        enteredAmount,
        chosenBillAmounts.toMap(),
        creditDays
    ) {
        if (payAgainstOldestFirst) {
            SuppliersLogic.allocateOldestFirst(unpaidBillsWithBalance, enteredAmount, creditDays)
        } else {
            val parsedMap = chosenBillAmounts.mapValues { (_, str) ->
                str.trim().replace(",", "").toBigDecimalOrNull()?.max(BigDecimal.ZERO) ?: BigDecimal.ZERO
            }
            SuppliersLogic.allocateChosenBills(unpaidBillsWithBalance, parsedMap, creditDays)
        }
    }

    BackHandler {
        if (currentStep == 2) onDone() else onBack()
    }

    if (currentStep == 1) {
        val payEnabled = hasSuppliers && selectedSummary.wholesalerName.isNotBlank() && enteredAmount > BigDecimal.ZERO
        val payButtonText = if (enteredAmount > BigDecimal.ZERO) {
            "Pay ${CurrencyUtils.formatInr(enteredAmount)}"
        } else {
            tr("Pay", "भुगतान करें")
        }

        Scaffold(
            containerColor = KwBg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                Surface(
                    color = KwBg,
                    border = BorderStroke(1.dp, KwBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KwSecondaryButton(
                            text = tr("Cancel", "रद्द करें"),
                            onClick = onBack,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pay_supplier_cancel_btn")
                        )

                        KwPrimaryButton(
                            text = payButtonText,
                            enabled = payEnabled,
                            onClick = {
                                if (!payEnabled) return@KwPrimaryButton
                                val voucherNum = "PV-${String.format(Locale.US, "%03d", (System.currentTimeMillis() / 1000 % 90 + 10).toInt())}"
                                recordedVoucherNo = voucherNum
                                val finalNote = buildString {
                                    if (referenceNote.isNotBlank()) {
                                        append(referenceNote.trim())
                                    } else {
                                        val paidBills = allocations.filter { it.allocatedAmount > BigDecimal.ZERO }
                                        if (paidBills.isNotEmpty()) {
                                            val billLabels = paidBills.take(3).map { alloc ->
                                                "#${formatShortPurchaseBillNo(alloc.invoiceNumber, 1)}"
                                            }
                                            append("against ${billLabels.joinToString(", ")}")
                                        } else if (outcome.isAdvance) {
                                            append("Advance (on-account)")
                                        } else if (owedBefore > BigDecimal.ZERO) {
                                            append("against opening balance")
                                        } else {
                                            append("Voucher #$voucherNum")
                                        }
                                    }
                                }
                                confirmedOwedBefore = owedBefore
                                confirmedPaidAmount = enteredAmount
                                confirmedRemainingOwed = outcome.stillOwed
                                confirmedAdvance = outcome.advanceAmount
                                val noteWithReceipt = if (attachedReceiptUri != null) {
                                    runCatching {
                                        context.contentResolver.takePersistableUriPermission(
                                            attachedReceiptUri!!,
                                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                                        )
                                    }
                                    val base = finalNote.trim()
                                    if (base.isBlank()) "Receipt: ${attachedReceiptUri}" else "$base · Receipt: ${attachedReceiptUri}"
                                } else {
                                    finalNote
                                }
                                scope.launch {
                                    try {
                                        repository.recordSupplierPayment(
                                            wholesalerName = selectedSummary.wholesalerName,
                                            amount = enteredAmount,
                                            paymentMode = paymentMode,
                                            note = noteWithReceipt,
                                            recordedByUserId = currentUser?.id ?: "",
                                            dateMillis = paymentTimestamp
                                        )
                                        currentStep = 2
                                    } catch (e: Exception) {
                                        Toast.makeText(
                                            context,
                                            e.message ?: "Unable to record supplier payment",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1.35f)
                                .testTag("confirm_supplier_payment_btn")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onBack,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("pay_supplier_back_btn"),
                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                        color = KwCard,
                        border = BorderStroke(1.dp, KwBorder)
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

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = tr("Pay supplier", "सप्लायर को भुगतान करें"),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwText
                        )
                        Text(
                            text = tr("Record a payment", "भुगतान दर्ज करें"),
                            fontSize = 13.sp,
                            color = KwTextSecondary
                        )
                    }
                }

                // 1. Supplier (§8: same selected-supplier row as purchase bill)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr("Supplier", "सप्लायर"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )
                    SelectedSupplierRowCard(
                        supplierName = selectedSummary.wholesalerName,
                        subtitle = supplierCardSubtitle,
                        onSelectOrChange = { supplierDropdownOpen = true },
                        canChange = activeSummaries.size > 1
                    )
                }

                // 2. Amount paid (§8: large 24sp Bold field with green 2dp border while focused, default EMPTY)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tr("Amount paid", "भुगतान राशि"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                        color = KwCard,
                        border = BorderStroke(
                            width = if (amountFieldFocused) 2.dp else 1.dp,
                            color = if (amountFieldFocused) KwPrimary else KwBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "₹ ",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (amountFieldFocused || enteredAmount > BigDecimal.ZERO) KwPrimary else KwTextSecondary
                            )
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (amountInput.isEmpty()) {
                                    Text(
                                        text = "0",
                                        style = TextStyle(
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = TabularNumsFeature
                                        ),
                                        color = KwTextMuted
                                    )
                                }
                                BasicTextField(
                                    value = amountInput,
                                    onValueChange = { raw ->
                                        amountInput = raw.filter { it.isDigit() || it == '.' || it == ',' }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    textStyle = TextStyle(
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwText,
                                        fontFeatureSettings = TabularNumsFeature
                                    ),
                                    cursorBrush = SolidColor(KwPrimary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { amountFieldFocused = it.isFocused }
                                        .testTag("supplier_pay_amount_input")
                                )
                            }
                        }
                    }

                    // 3. Quick amounts (§8: Full ₹x + two recent amounts)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickOptions.forEach { (label, valAmt) ->
                            val isSelected = enteredAmount.compareTo(valAmt) == 0 && valAmt > BigDecimal.ZERO
                            KwFilterChip(
                                label = label,
                                selected = isSelected,
                                onClick = {
                                    amountInput = valAmt.stripTrailingZeros().toPlainString()
                                }
                            )
                        }
                    }
                }

                // 4. Payment mode (§8: Cash | UPI | Bank) + 5. Info card
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = tr("Payment mode", "भुगतान का माध्यम"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )

                    val modeKeys = listOf("CASH", "UPI", "BANK")
                    KwSegmentedControl(
                        options = listOf(tr("Cash", "नकद"), "UPI", tr("Bank", "बैंक")),
                        selectedIndex = modeKeys.indexOf(paymentMode).coerceAtLeast(0),
                        onSelect = { paymentMode = modeKeys[it] }
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                        color = CashbookBannerBg,
                        border = BorderStroke(1.dp, CashbookBannerBorder)
                    ) {
                        val modeDesc = when (paymentMode) {
                            "UPI" -> "UPI out"
                            "BANK" -> "bank transfer out"
                            else -> "cash out"
                        }
                        Text(
                            text = "${CurrencyUtils.formatInr(enteredAmount)} will be added to the Cashbook as $modeDesc.",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = CashbookBannerText,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                        )
                    }
                }

                // 6. Date and Time side by side
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = tr("Date", "तारीख"),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwTextSecondary
                        )
                        val isToday = remember(paymentTimestamp) {
                            val nowCal = Calendar.getInstance()
                            val txCal = Calendar.getInstance().apply { timeInMillis = paymentTimestamp }
                            nowCal.get(Calendar.YEAR) == txCal.get(Calendar.YEAR) &&
                                nowCal.get(Calendar.DAY_OF_YEAR) == txCal.get(Calendar.DAY_OF_YEAR)
                        }
                        val dateLabel = if (isToday) {
                            "Today, ${shortDateFmt.format(Date(paymentTimestamp))}"
                        } else {
                            shortDateFmt.format(Date(paymentTimestamp))
                        }

                        Surface(
                            onClick = {
                                val cal = Calendar.getInstance().apply { timeInMillis = paymentTimestamp }
                                DatePickerDialog(
                                    pickerThemedContext(context),
                                    { _, y, m, d ->
                                        val updated = Calendar.getInstance().apply {
                                            timeInMillis = paymentTimestamp
                                            set(Calendar.YEAR, y)
                                            set(Calendar.MONTH, m)
                                            set(Calendar.DAY_OF_MONTH, d)
                                        }
                                        paymentTimestamp = updated.timeInMillis
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 50.dp),
                            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                            color = KwCard,
                            border = BorderStroke(1.dp, KwBorder)
                        ) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp)
                            ) {
                                Text(
                                    text = dateLabel,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwText
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = tr("Time", "समय"),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwTextSecondary
                        )
                        Surface(
                            onClick = {
                                val cal = Calendar.getInstance().apply { timeInMillis = paymentTimestamp }
                                TimePickerDialog(
                                    pickerThemedContext(context),
                                    { _, hour, minute ->
                                        val updated = Calendar.getInstance().apply {
                                            timeInMillis = paymentTimestamp
                                            set(Calendar.HOUR_OF_DAY, hour)
                                            set(Calendar.MINUTE, minute)
                                        }
                                        paymentTimestamp = updated.timeInMillis
                                    },
                                    cal.get(Calendar.HOUR_OF_DAY),
                                    cal.get(Calendar.MINUTE),
                                    false
                                ).show()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 50.dp),
                            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                            color = KwCard,
                            border = BorderStroke(1.dp, KwBorder)
                        ) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp)
                            ) {
                                Text(
                                    text = timeFmt.format(Date(paymentTimestamp)),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwText
                                )
                            }
                        }
                    }
                }

                // 7. Pay against (§8: Oldest bills first | Choose bills)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = tr("Pay against", "किस बिल के विरुद्ध"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )

                    KwSegmentedControl(
                        options = listOf(
                            tr("Oldest bills first", "पुराने बिल पहले"),
                            tr("Choose bills", "बिल चुनें")
                        ),
                        selectedIndex = if (payAgainstOldestFirst) 0 else 1,
                        onSelect = { idx -> payAgainstOldestFirst = (idx == 0) }
                    )

                    if (unpaidBillsWithBalance.isEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                            color = KwCard,
                            border = BorderStroke(1.dp, KwBorder)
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
                                        text = if (owedBefore > BigDecimal.ZERO) {
                                            tr("Opening balance", "शुरुआती बकाया")
                                        } else {
                                            tr("Advance (on-account)", "अग्रिम भुगतान")
                                        },
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KwText
                                    )
                                    Text(
                                        text = if (owedBefore > BigDecimal.ZERO) {
                                            "Due ${CurrencyUtils.formatInr(owedBefore)}"
                                        } else {
                                            tr("No unpaid purchase bills", "कोई बकाया खरीद बिल नहीं")
                                        },
                                        fontSize = 12.5.sp,
                                        color = KwTextSecondary
                                    )
                                }
                                Text(
                                    text = CurrencyUtils.formatInr(enteredAmount),
                                    style = TextStyle(
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = TabularNumsFeature,
                                        textAlign = TextAlign.End
                                    ),
                                    color = KwClear
                                )
                            }
                        }
                    } else {
                        allocations.forEachIndexed { idx, alloc ->
                            val shortNo = formatShortPurchaseBillNo(alloc.invoiceNumber, idx + 1)
                            val isChosen = !payAgainstOldestFirst &&
                                (chosenBillAmounts[alloc.invoiceId]?.toBigDecimalOrNull() ?: BigDecimal.ZERO) > BigDecimal.ZERO

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                                color = KwCard,
                                border = BorderStroke(1.dp, if (isChosen) KwPrimary else KwBorder)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (!payAgainstOldestFirst) {
                                                Checkbox(
                                                    checked = isChosen,
                                                    onCheckedChange = { checked ->
                                                        if (checked) {
                                                            chosenBillAmounts[alloc.invoiceId] =
                                                                alloc.unpaidBefore.stripTrailingZeros().toPlainString()
                                                        } else {
                                                            chosenBillAmounts.remove(alloc.invoiceId)
                                                        }
                                                        val sumChosen = chosenBillAmounts.values.fold(BigDecimal.ZERO) { acc, s ->
                                                            acc.add(s.toBigDecimalOrNull()?.max(BigDecimal.ZERO) ?: BigDecimal.ZERO)
                                                        }
                                                        amountInput = if (sumChosen > BigDecimal.ZERO) {
                                                            sumChosen.stripTrailingZeros().toPlainString()
                                                        } else ""
                                                    },
                                                    colors = CheckboxDefaults.colors(checkedColor = KwPrimary)
                                                )
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "Bill #$shortNo · ${shortDateFmt.format(Date(alloc.billDateMillis))}",
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = KwText
                                                )
                                                Text(
                                                    text = "Unpaid ${CurrencyUtils.formatInr(alloc.unpaidBefore)} · Due ${shortDateFmt.format(Date(alloc.dueDateMillis))}",
                                                    fontSize = 12.5.sp,
                                                    color = KwTextSecondary
                                                )
                                            }
                                        }

                                        if (payAgainstOldestFirst) {
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = tr("Paying", "भुगतान"),
                                                    fontSize = 11.5.sp,
                                                    color = KwTextSecondary
                                                )
                                                Text(
                                                    text = CurrencyUtils.formatInr(alloc.allocatedAmount),
                                                    style = TextStyle(
                                                        fontSize = 15.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFeatureSettings = TabularNumsFeature,
                                                        textAlign = TextAlign.End
                                                    ),
                                                    color = if (alloc.allocatedAmount > BigDecimal.ZERO) KwClear else KwTextMuted
                                                )
                                            }
                                        }
                                    }

                                    // Per-bill editable pay amount in Choose bills mode (§8)
                                    if (!payAgainstOldestFirst) {
                                        KwBillFocusInputBox(
                                            value = chosenBillAmounts[alloc.invoiceId] ?: "",
                                            onValueChange = { raw ->
                                                val clean = raw.filter { it.isDigit() || it == '.' }
                                                val parsed = clean.toBigDecimalOrNull()
                                                val clampedStr = if (parsed != null && parsed > alloc.unpaidBefore) {
                                                    alloc.unpaidBefore.stripTrailingZeros().toPlainString()
                                                } else clean
                                                if (clampedStr.isBlank()) {
                                                    chosenBillAmounts.remove(alloc.invoiceId)
                                                } else {
                                                    chosenBillAmounts[alloc.invoiceId] = clampedStr
                                                }
                                                val sumChosen = chosenBillAmounts.values.fold(BigDecimal.ZERO) { acc, s ->
                                                    acc.add(s.toBigDecimalOrNull()?.max(BigDecimal.ZERO) ?: BigDecimal.ZERO)
                                                }
                                                amountInput = if (sumChosen > BigDecimal.ZERO) {
                                                    sumChosen.stripTrailingZeros().toPlainString()
                                                } else ""
                                            },
                                            placeholder = "Amount to pay on #$shortNo",
                                            prefixText = "₹",
                                            keyboardType = KeyboardType.Decimal,
                                            isTabular = true
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 8. Reference or note (optional) + Attach photo of receipt
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = tr("Reference or note", "रेफरेंस या नोट"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )

                    KwBillFocusInputBox(
                        value = referenceNote,
                        onValueChange = { referenceNote = it },
                        placeholder = tr("UTR or cheque number", "UTR या चेक नंबर"),
                        modifier = Modifier.testTag("supplier_pay_reference_input")
                    )

                    if (attachedReceiptUri != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                            color = KwClearPillBg,
                            border = BorderStroke(1.dp, KwClear)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tr("Receipt photo attached", "रसीद फोटो जोड़ी गई"),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwClear
                                )
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = tr("Remove photo", "फोटो हटाएं"),
                                    tint = KwClear,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { attachedReceiptUri = null }
                                )
                            }
                        }
                    } else {
                        DashedActionButton(
                            text = tr("Attach photo of receipt", "रसीद की फोटो जोड़ें"),
                            leadingPlus = true,
                            onClick = {
                                receiptPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )
                    }
                }

                // 9. Status card (§8: "You will still owe ₹x", Clear green when ₹0, "Advance ₹x" when overpaying!)
                val cardBg = if (outcome.isClear || outcome.isAdvance) KwClearPillBg else KwCard
                val cardBorder = if (outcome.isClear || outcome.isAdvance) KwClear.copy(alpha = 0.35f) else KwBorder
                val cardValueColor = when {
                    outcome.isClear || outcome.isAdvance -> KwClear
                    else -> KwUdhari
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (outcome.isAdvance) {
                                tr("Advance (on-account)", "अग्रिम राशि")
                            } else {
                                tr("You will still owe", "अभी भी देना बाकी")
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (outcome.isClear || outcome.isAdvance) KwClear else KwTextSecondary
                        )
                        Text(
                            text = if (outcome.isAdvance) {
                                "Advance ${CurrencyUtils.formatInr(outcome.advanceAmount)}"
                            } else {
                                CurrencyUtils.formatInr(outcome.stillOwed)
                            },
                            style = TextStyle(
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumsFeature
                            ),
                            color = cardValueColor
                        )
                    }
                }
            }
        }

        if (supplierDropdownOpen) {
            val pickerSuppliers = remember(activeSummaries, metadataMap) {
                activeSummaries.map { sup ->
                    val key = sup.wholesalerName.trim().lowercase(Locale.ROOT)
                    val m = metadataMap[key]
                    SupplierProfileSummary(
                        key = key,
                        name = sup.wholesalerName,
                        village = m?.city?.trim().orEmpty(),
                        phone = m?.primaryPhone?.trim().orEmpty().ifBlank { sup.wholesalerPhone },
                        totalPurchases = sup.totalPurchases,
                        totalPaid = sup.totalPaid,
                        amountOwed = sup.balancePayable,
                        invoiceCount = sup.invoiceCount
                    )
                }
            }
            SelectSupplierSheet(
                suppliers = pickerSuppliers,
                onSelectSupplier = { picked ->
                    activeSummaries.firstOrNull {
                        it.wholesalerName.equals(picked.name, ignoreCase = true)
                    }?.let { matched ->
                        selectedSummary = matched
                    }
                    supplierDropdownOpen = false
                },
                onDismiss = { supplierDropdownOpen = false }
            )
        }
    } else {
        // ============================================================
        // STEP 2: Payment Confirmation Screen
        // ============================================================
        val modeDisplay = when (paymentMode) {
            "UPI" -> "UPI"
            "BANK" -> "Bank"
            else -> "Cash"
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KwBg)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(28.dp))

            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(KwClearPillBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = KwClear,
                    modifier = Modifier.size(40.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "${CurrencyUtils.formatInr(confirmedPaidAmount)} paid",
                style = TextStyle(
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = TabularNumsFeature
                ),
                color = KwText
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "To ${selectedSummary.wholesalerName} · $modeDisplay · Voucher #$recordedVoucherNo",
                fontSize = 13.5.sp,
                color = KwTextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                color = KwCard,
                border = BorderStroke(1.dp, KwBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("You owed", "पहले बकाया था"),
                            fontSize = 14.sp,
                            color = KwTextSecondary
                        )
                        Text(
                            text = CurrencyUtils.formatInr(confirmedOwedBefore),
                            style = TextStyle(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumsFeature
                            ),
                            color = KwText
                        )
                    }

                    HorizontalDivider(color = KwBorder, thickness = 1.dp)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Paid today", "आज भुगतान किया"),
                            fontSize = 14.sp,
                            color = KwTextSecondary
                        )
                        Text(
                            text = "−${CurrencyUtils.formatInr(confirmedPaidAmount)}",
                            style = TextStyle(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumsFeature
                            ),
                            color = KwClear
                        )
                    }

                    HorizontalDivider(color = KwBorder, thickness = 1.dp)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (confirmedAdvance > BigDecimal.ZERO) tr("Advance", "अग्रिम") else tr("You owe now", "अब देना बाकी है"),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwText
                        )
                        Text(
                            text = if (confirmedAdvance > BigDecimal.ZERO) {
                                "Advance ${CurrencyUtils.formatInr(confirmedAdvance)}"
                            } else {
                                CurrencyUtils.formatInr(confirmedRemainingOwed)
                            },
                            style = TextStyle(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumsFeature
                            ),
                            color = if (confirmedRemainingOwed > BigDecimal.ZERO) KwUdhari else KwClear
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                color = CashbookAddedCardBg,
                border = BorderStroke(1.dp, KwBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = tr("Added to Cashbook", "कैशबुक में जोड़ा गया"),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = KwText
                    )
                    Text(
                        text = "$modeDisplay out ${CurrencyUtils.formatInr(confirmedPaidAmount)} · Supplier · ${selectedSummary.wholesalerName}",
                        fontSize = 13.sp,
                        color = KwTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            KwPrimaryButton(
                text = tr("Share payment slip", "भुगतान पर्ची शेयर करें"),
                onClick = {
                    val slipText = buildString {
                        append("*Payment Voucher #$recordedVoucherNo*\n")
                        append("To: *${selectedSummary.wholesalerName}*\n")
                        append("Mode: $modeDisplay\n")
                        append("------------------------\n")
                        append("Previous Balance: ${CurrencyUtils.formatInr(confirmedOwedBefore)}\n")
                        append("Paid Today: ${CurrencyUtils.formatInr(confirmedPaidAmount)}\n")
                        if (confirmedAdvance > BigDecimal.ZERO) {
                            append("Advance Balance: *${CurrencyUtils.formatInr(confirmedAdvance)}*\n")
                        } else {
                            append("Balance Payable Now: *${CurrencyUtils.formatInr(confirmedRemainingOwed)}*\n")
                        }
                    }
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, slipText)
                    }
                    safeStartActivity(
                        context,
                        Intent.createChooser(shareIntent, "Share payment slip"),
                        "No app found to share payment slip"
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("share_payment_slip_btn")
            )

            Spacer(modifier = Modifier.height(10.dp))

            TextButton(
                onClick = { onViewSupplierKhata(selectedSummary.wholesalerName) },
                modifier = Modifier.testTag("view_supplier_khata_after_pay_btn")
            ) {
                Text(
                    text = tr("View supplier khata", "सप्लायर खाता देखें"),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwPrimary
                )
            }

            TextButton(
                onClick = onDone,
                modifier = Modifier.testTag("supplier_pay_done_btn")
            ) {
                Text(
                    text = tr("Done", "हो गया"),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )
            }
        }
    }
}

// ============================================================================
// §8 EDIT / DELETE PAYMENT SHEET (From Payments Tab)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditSupplierPaymentSheet(
    payment: SupplierPayment,
    onSave: (amount: BigDecimal, paymentMode: String, note: String, dateMillis: Long) -> Unit,
    onDelete: () -> Unit,
    onOpenKhata: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountInput by remember(payment.id) { mutableStateOf(payment.amount.stripTrailingZeros().toPlainString()) }
    var paymentMode by remember(payment.id) {
        val m = payment.paymentMode.trim().uppercase(Locale.ROOT)
        mutableStateOf(
            when {
                m.contains("UPI") -> "UPI"
                m.contains("BANK") -> "BANK"
                else -> "CASH"
            }
        )
    }
    var noteInput by remember(payment.id) { mutableStateOf(payment.note) }
    var dateMillis by remember(payment.id) { mutableLongStateOf(payment.date) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val parsedAmount = amountInput.trim().replace(",", "").toBigDecimalOrNull() ?: BigDecimal.ZERO
    val dateFmt = remember { SimpleDateFormat("d MMM yyyy", Locale.ENGLISH) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = KwTokens.RADIUS_SHEET_DP.dp,
            topEnd = KwTokens.RADIUS_SHEET_DP.dp
        ),
        containerColor = KwCard,
        tonalElevation = 0.dp,
        dragHandle = { KwBillSheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            KwBillSheetHeader(
                title = tr("Edit payment", "भुगतान बदलें"),
                onClose = onDismiss
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = payment.wholesalerName,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = KwText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onOpenKhata) {
                        Text(
                            text = tr("View khata", "खाता देखें"),
                            color = KwPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr("Amount paid", "भुगतान राशि"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )
                    KwBillFocusInputBox(
                        value = amountInput,
                        onValueChange = { raw -> amountInput = raw.filter { it.isDigit() || it == '.' } },
                        placeholder = "0",
                        prefixText = "₹",
                        keyboardType = KeyboardType.Decimal,
                        isTabular = true
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr("Payment mode", "भुगतान का माध्यम"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )
                    val modeKeys = listOf("CASH", "UPI", "BANK")
                    KwSegmentedControl(
                        options = listOf(tr("Cash", "नकद"), "UPI", tr("Bank", "बैंक")),
                        selectedIndex = modeKeys.indexOf(paymentMode).coerceAtLeast(0),
                        onSelect = { paymentMode = modeKeys[it] }
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr("Date", "तारीख"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )
                    Surface(
                        onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
                            DatePickerDialog(
                                pickerThemedContext(context),
                                { _, y, m, d ->
                                    val updated = Calendar.getInstance().apply {
                                        timeInMillis = dateMillis
                                        set(Calendar.YEAR, y)
                                        set(Calendar.MONTH, m)
                                        set(Calendar.DAY_OF_MONTH, d)
                                    }
                                    dateMillis = updated.timeInMillis
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                        color = KwRaised,
                        border = BorderStroke(1.dp, KwBorder)
                    ) {
                        Text(
                            text = dateFmt.format(Date(dateMillis)),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwText,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr("Reference or note", "रेफरेंस या नोट"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )
                    KwBillFocusInputBox(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        placeholder = tr("UTR or cheque number", "UTR या चेक नंबर")
                    )
                }

                Surface(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    color = KwOverduePillBg,
                    border = BorderStroke(1.dp, KwOverdue.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = KwOverdue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tr("Delete payment", "भुगतान हटाएं"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwOverdue
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KwSecondaryButton(
                        text = tr("Cancel", "रद्द करें"),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    KwPrimaryButton(
                        text = tr("Save changes", "बदलाव सेव करें"),
                        enabled = parsedAmount > BigDecimal.ZERO,
                        onClick = {
                            if (parsedAmount > BigDecimal.ZERO) {
                                onSave(parsedAmount, paymentMode, noteInput.trim(), dateMillis)
                            }
                        },
                        modifier = Modifier.weight(1.3f)
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = KwCard,
            title = {
                Text(
                    text = tr("Delete payment?", "भुगतान हटाएं?"),
                    fontWeight = FontWeight.Bold,
                    color = KwText
                )
            },
            text = {
                Text(
                    text = tr(
                        "Deleting this payment will update the supplier balance, due dates and Cashbook.",
                        "यह भुगतान हटाने से सप्लायर खाता, देय तिथियां और कैशबुक अपडेट होंगे।"
                    ),
                    color = KwTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = KwOverdue, contentColor = Color.White)
                ) {
                    Text(tr("Delete", "हटाएं"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(tr("Cancel", "रद्द करें"), color = KwTextSecondary)
                }
            }
        )
    }
}

// ============================================================================
// PAGE 4: SUPPLIER STATEMENT SCREEN ("Statement · Sharma Traders")
// ============================================================================
private data class StatementRowItem(
    val dateMillis: Long,
    val dateText: String,
    val detailsText: String,
    val billAmount: BigDecimal?,
    val paidAmount: BigDecimal?,
    val runningBalance: BigDecimal
)

@Composable
fun SupplierStatementScreen(
    summary: SupplierKhataSummary,
    metadata: SupplierProfileMetadata?,
    repository: CattleFeedRepository,
    settings: AppSettings?,
    currentUser: User?,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var entries by remember { mutableStateOf<List<SupplierLedgerEntry>>(emptyList()) }

    LaunchedEffect(summary.wholesalerName, summary.balancePayable, summary.totalPurchases, summary.totalPaid) {
        entries = repository.getSupplierLedger(summary.wholesalerName)
    }

    var formatTab by remember { mutableIntStateOf(0) } // 0 = PDF, 1 = Image
    var selectedPeriod by remember { mutableStateOf("All time") } // This month, 3 months, All time, Custom
    var customStartMillis by remember { mutableLongStateOf(System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L) }
    var customEndMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val nowMillis = remember { System.currentTimeMillis() }
    val shortDateFmt = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }
    val fullDateFmt = remember { SimpleDateFormat("d MMM yyyy", Locale.getDefault()) }
    val numFmt = remember { NumberFormat.getNumberInstance(Locale("en", "IN")) }

    val cutoffStartMillis = remember(selectedPeriod, customStartMillis, nowMillis) {
        val cal = Calendar.getInstance()
        when (selectedPeriod) {
            "This month" -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.timeInMillis
            }
            "3 months" -> nowMillis - 90L * 24L * 60L * 60L * 1000L
            "Custom" -> customStartMillis
            else -> 0L
        }
    }

    val statementRows = remember(entries, metadata, cutoffStartMillis, selectedPeriod, customEndMillis) {
        val asc = entries.sortedWith(
            compareBy<SupplierLedgerEntry> { it.date }
                .thenBy { if (it is SupplierLedgerEntry.InvoiceEntry) 0 else 1 }
        )
        var running = metadata?.openingBalance ?: BigDecimal.ZERO
        val built = mutableListOf<StatementRowItem>()
        var invCounter = 1
        asc.forEach { entry ->
            when (entry) {
                is SupplierLedgerEntry.InvoiceEntry -> {
                    val inv = entry.invoice
                    val shortNo = formatShortPurchaseBillNo(inv.invoiceNumber, invCounter++)
                    running = running.add(inv.totalInvoiceCost.subtract(inv.paidAmount))
                    val itemsDesc = inv.getItems().joinToString(", ") { item ->
                        if (item.bags > 0) "${item.feedName} × ${item.bags} bags"
                        else "${item.feedName} × ${CurrencyUtils.formatWeight(item.totalKg)} kg"
                    }.ifBlank { "Cattle Feed" }
                    val charges = inv.ladhan.add(inv.utaar).add(inv.gaadiKiraya)
                    val chargesSuffix = if (charges > BigDecimal.ZERO) {
                        " (incl. charges ${CurrencyUtils.formatInr(charges)})"
                    } else ""
                    if (inv.date >= cutoffStartMillis && (selectedPeriod != "Custom" || inv.date <= customEndMillis)) {
                        built.add(
                            StatementRowItem(
                                dateMillis = inv.date,
                                dateText = shortDateFmt.format(Date(inv.date)),
                                detailsText = "Purchase #$shortNo · $itemsDesc$chargesSuffix",
                                billAmount = inv.totalInvoiceCost,
                                paidAmount = inv.paidAmount.takeIf { it > BigDecimal.ZERO },
                                runningBalance = running
                            )
                        )
                    }
                }
                is SupplierLedgerEntry.PaymentEntry -> {
                    val pay = entry.payment
                    running = running.subtract(pay.amount)
                    val modeLabel = when (pay.paymentMode.uppercase(Locale.ROOT)) {
                        "UPI" -> "UPI"
                        "BANK", "BANK_TRANSFER" -> "Bank"
                        "CHEQUE" -> "Cheque"
                        else -> "Cash"
                    }
                    if (pay.date >= cutoffStartMillis && (selectedPeriod != "Custom" || pay.date <= customEndMillis)) {
                        built.add(
                            StatementRowItem(
                                dateMillis = pay.date,
                                dateText = shortDateFmt.format(Date(pay.date)),
                                detailsText = "Payment · $modeLabel",
                                billAmount = null,
                                paidAmount = pay.amount,
                                runningBalance = running
                            )
                        )
                    }
                }
            }
        }
        built
    }

    val totalBillSum = remember(statementRows) {
        statementRows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.billAmount ?: BigDecimal.ZERO) }
    }
    val totalPaidSum = remember(statementRows) {
        statementRows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.paidAmount ?: BigDecimal.ZERO) }
    }

    val periodRangeLabel = remember(statementRows, nowMillis) {
        val firstDate = statementRows.firstOrNull()?.dateMillis ?: (nowMillis - 25L * 24L * 60L * 60L * 1000L)
        val lastDate = statementRows.lastOrNull()?.dateMillis ?: nowMillis
        "${shortDateFmt.format(Date(firstDate))} – ${fullDateFmt.format(Date(lastDate))}"
    }

    val shopName = settings?.shopName?.trim()?.ifBlank { "My Shop" } ?: "My Shop"
    val shopCity = settings?.shopAddress?.trim().orEmpty()
    val shopPhone = settings?.shopPhone?.trim().orEmpty()
    val shopSubtitleLine = listOfNotNull(
        shopCity.takeIf { it.isNotBlank() },
        shopPhone.takeIf { it.isNotBlank() }?.let { "Ph $it" }
    ).joinToString(" · ")
    val ownerName = currentUser?.name?.trim()?.ifBlank { shopName } ?: shopName

    val supplierCity = metadata?.city?.trim().orEmpty()
    val supplierPhone = summary.wholesalerPhone.trim().ifBlank { metadata?.primaryPhone?.trim().orEmpty() }
    val supplierGstin = metadata?.gstin?.trim().orEmpty()
    val periodClosingBalance = remember(statementRows, summary.balancePayable, selectedPeriod) {
        if (selectedPeriod == "Custom") {
            statementRows.lastOrNull()?.runningBalance ?: BigDecimal.ZERO
        } else {
            summary.balancePayable
        }
    }
    val creditDays = metadata?.creditPeriodDays ?: 15
    val nextDueDateMillis = remember(summary.lastTransactionDate, creditDays, nowMillis) {
        val base = if (summary.lastTransactionDate > 0L) summary.lastTransactionDate else nowMillis
        base + creditDays * 24L * 60L * 60L * 1000L
    }

    Scaffold(
        containerColor = FlatDarkBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Surface(
                color = FlatDarkBg,
                border = BorderStroke(1.dp, FlatDarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            shareOrSaveSupplierStatement(
                                context = context,
                                asPdf = formatTab == 0,
                                share = true,
                                shopName = shopName,
                                shopSubtitle = shopSubtitleLine,
                                supplierName = summary.wholesalerName,
                                periodLabel = periodRangeLabel,
                                rows = statementRows,
                                totalBill = totalBillSum,
                                totalPaid = totalPaidSum,
                                balancePayable = periodClosingBalance,
                                preparedBy = ownerName
                            )
                        },
                        modifier = Modifier
                            .weight(1.25f)
                            .height(50.dp)
                            .testTag("supplier_statement_share_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SupGreen,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = if (formatTab == 0) tr("Share PDF", "PDF शेयर करें") else tr("Share image", "इमेज शेयर करें"),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            shareOrSaveSupplierStatement(
                                context = context,
                                asPdf = formatTab == 0,
                                share = false,
                                shopName = shopName,
                                shopSubtitle = shopSubtitleLine,
                                supplierName = summary.wholesalerName,
                                periodLabel = periodRangeLabel,
                                rows = statementRows,
                                totalBill = totalBillSum,
                                totalPaid = totalPaidSum,
                                balancePayable = periodClosingBalance,
                                preparedBy = ownerName
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("supplier_statement_save_btn"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, SupGreen),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = FlatDarkCard,
                            contentColor = SupGreen
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = tr("Save", "सेव करें"),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = SupGreen,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        onClick = {
                            shareOrSaveSupplierStatement(
                                context = context,
                                asPdf = true,
                                share = true,
                                shopName = shopName,
                                shopSubtitle = shopSubtitleLine,
                                supplierName = summary.wholesalerName,
                                periodLabel = periodRangeLabel,
                                rows = statementRows,
                                totalBill = totalBillSum,
                                totalPaid = totalPaidSum,
                                balancePayable = periodClosingBalance,
                                preparedBy = ownerName
                            )
                        },
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("supplier_statement_print_btn"),
                        shape = RoundedCornerShape(14.dp),
                        color = FlatDarkCard,
                        border = BorderStroke(1.dp, FlatDarkBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Print,
                                contentDescription = "Print statement",
                                tint = FlatTextPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Bar: <- Statement (Sharma Traders) ... A4
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onBack,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("supplier_statement_back_btn"),
                    shape = RoundedCornerShape(13.dp),
                    color = FlatDarkCard,
                    border = BorderStroke(1.dp, FlatDarkBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = FlatTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Statement", "स्टेटमेंट"),
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = FlatTextPrimary
                    )
                    Text(
                        text = summary.wholesalerName,
                        fontSize = 13.sp,
                        color = FlatTextSecondary
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SupChipIdleBg
                ) {
                    Text(
                        text = "A4",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = FlatTextPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Segmented Toggle: PDF | Image
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = SupChipIdleBg
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(0 to "PDF", 1 to "Image").forEach { (idx, label) ->
                        val selected = formatTab == idx
                        Surface(
                            onClick = { formatTab = idx },
                            shape = RoundedCornerShape(11.dp),
                            color = if (selected) SupGreen else Color.Transparent,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else FlatTextPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Period Chips: This month | 3 months | All time | Custom
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("This month", "3 months", "All time", "Custom").forEach { period ->
                    val isSelected = selectedPeriod == period
                    Surface(
                        onClick = {
                            if (period == "Custom") {
                                val cal = Calendar.getInstance()
                                DatePickerDialog(
                                    pickerThemedContext(context),
                                    { _, y, m, d ->
                                        val pickedStart = Calendar.getInstance().apply {
                                            set(Calendar.YEAR, y)
                                            set(Calendar.MONTH, m)
                                            set(Calendar.DAY_OF_MONTH, d)
                                            set(Calendar.HOUR_OF_DAY, 0)
                                            set(Calendar.MINUTE, 0)
                                            set(Calendar.SECOND, 0)
                                            set(Calendar.MILLISECOND, 0)
                                        }
                                        customStartMillis = pickedStart.timeInMillis
                                        val endCal = Calendar.getInstance()
                                        DatePickerDialog(
                                            pickerThemedContext(context),
                                            { _, ey, em, ed ->
                                                val pickedEnd = Calendar.getInstance().apply {
                                                    set(Calendar.YEAR, ey)
                                                    set(Calendar.MONTH, em)
                                                    set(Calendar.DAY_OF_MONTH, ed)
                                                    set(Calendar.HOUR_OF_DAY, 23)
                                                    set(Calendar.MINUTE, 59)
                                                    set(Calendar.SECOND, 59)
                                                    set(Calendar.MILLISECOND, 999)
                                                }
                                                customEndMillis = maxOf(pickedEnd.timeInMillis, pickedStart.timeInMillis)
                                                selectedPeriod = "Custom"
                                            },
                                            endCal.get(Calendar.YEAR),
                                            endCal.get(Calendar.MONTH),
                                            endCal.get(Calendar.DAY_OF_MONTH)
                                        ).apply {
                                            setTitle("Select end date")
                                            datePicker.minDate = pickedStart.timeInMillis
                                        }.show()
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).apply {
                                    setTitle("Select start date")
                                }.show()
                            } else {
                                selectedPeriod = period
                            }
                        },
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) SupGreen else FlatDarkCard,
                        border = if (isSelected) null else BorderStroke(1.dp, FlatDarkBorder)
                    ) {
                        Text(
                            text = period,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else FlatTextPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // A4 Supplier Statement Preview Card (Page 4)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = FlatDarkCard,
                border = BorderStroke(1.dp, FlatDarkBorder),
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Top Green Bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .background(SupGreen)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Shop Branding & SUPPLIER STATEMENT Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                // KhataWise Green Icon Box with Amber Rupee Badge
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SupGreen),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(7.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(14.dp)
                                                .height(2.5.dp)
                                                .background(KwSurface, RoundedCornerShape(2.dp))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(11.dp)
                                                .height(2.5.dp)
                                                .background(KwSurface, RoundedCornerShape(2.dp))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(8.dp)
                                                .height(2.5.dp)
                                                .background(KwSurface, RoundedCornerShape(2.dp))
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(3.dp)
                                            .size(13.dp)
                                            .clip(CircleShape)
                                            .background(AmberCoinColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "₹",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = shopName,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FlatTextPrimary
                                    )
                                    if (shopSubtitleLine.isNotBlank()) {
                                        Text(
                                            text = shopSubtitleLine,
                                            fontSize = 11.5.sp,
                                            color = FlatTextSecondary
                                        )
                                    }
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "SUPPLIER STATEMENT",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SupGreen,
                                    letterSpacing = 0.4.sp
                                )
                                Text(
                                    text = "As on ${fullDateFmt.format(Date(nowMillis))}",
                                    fontSize = 11.5.sp,
                                    color = FlatTextSecondary
                                )
                            }
                        }

                        HorizontalDivider(color = FlatDarkBorder, thickness = 1.dp)

                        // SUPPLIER & PERIOD Info Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "SUPPLIER",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = FlatTextSecondary,
                                    letterSpacing = 0.6.sp
                                )
                                Text(
                                    text = summary.wholesalerName,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = FlatTextPrimary
                                )
                                val subGstin = listOfNotNull(
                                    supplierCity.takeIf { it.isNotBlank() },
                                    supplierPhone.takeIf { it.isNotBlank() },
                                    supplierGstin.takeIf { it.isNotBlank() }?.let { "GSTIN $it" }
                                ).joinToString(" · ")
                                if (subGstin.isNotBlank()) {
                                    Text(
                                        text = subGstin,
                                        fontSize = 11.5.sp,
                                        color = FlatTextSecondary
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "PERIOD",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = FlatTextSecondary,
                                    letterSpacing = 0.6.sp
                                )
                                Text(
                                    text = periodRangeLabel,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = FlatTextPrimary
                                )
                            }
                        }

                        // Table Header Row: DATE | DETAILS | BILL | PAID | BALANCE
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(StatementTableHeaderBg)
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "DATE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                modifier = Modifier.width(44.dp)
                            )
                            Text(
                                text = "DETAILS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "BILL",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(50.dp)
                            )
                            Text(
                                text = "PAID",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(50.dp)
                            )
                            Text(
                                text = "BALANCE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(58.dp)
                            )
                        }

                        // Table Rows
                        if (statementRows.isEmpty()) {
                            Text(
                                text = tr("No transactions in this period.", "इस अवधि में कोई लेन-देन नहीं है।"),
                                fontSize = 12.5.sp,
                                color = FlatTextSecondary,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            statementRows.forEachIndexed { idx, row ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = row.dateText,
                                        fontSize = 11.5.sp,
                                        color = FlatTextPrimary,
                                        modifier = Modifier.width(44.dp)
                                    )
                                    Text(
                                        text = row.detailsText,
                                        fontSize = 11.5.sp,
                                        color = FlatTextPrimary,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 4.dp)
                                    )
                                    Text(
                                        text = row.billAmount?.let { formatStatementNumber(it, numFmt) } ?: "",
                                        fontSize = 11.5.sp,
                                        color = FlatTextPrimary,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(50.dp)
                                    )
                                    Text(
                                        text = row.paidAmount?.let { formatStatementNumber(it, numFmt) } ?: "",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SupGreen,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(50.dp)
                                    )
                                    Text(
                                        text = formatStatementNumber(row.runningBalance, numFmt),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FlatTextPrimary,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(58.dp)
                                    )
                                }
                                if (idx < statementRows.lastIndex) {
                                    HorizontalDivider(color = FlatDarkBorder.copy(alpha = 0.6f), thickness = 0.8.dp)
                                }
                            }
                        }

                        HorizontalDivider(color = FlatTextPrimary, thickness = 1.5.dp)

                        // Total Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Spacer(modifier = Modifier.width(44.dp))
                            Text(
                                text = "Total",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = formatStatementNumber(totalBillSum, numFmt),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(50.dp)
                            )
                            Text(
                                text = formatStatementNumber(totalPaidSum, numFmt),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(50.dp)
                            )
                            Spacer(modifier = Modifier.width(58.dp))
                        }

                        // Amount payable to supplier (right aligned)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = tr("Amount payable to supplier", "सप्लायर को देय राशि"),
                                fontSize = 11.5.sp,
                                color = FlatTextSecondary
                            )
                            Text(
                                text = CurrencyUtils.formatInr(periodClosingBalance),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (periodClosingBalance > BigDecimal.ZERO) SupRed else SupGreen
                            )
                            if (periodClosingBalance > BigDecimal.ZERO) {
                                Text(
                                    text = "Next due ${shortDateFmt.format(Date(nextDueDateMillis))}",
                                    fontSize = 11.5.sp,
                                    color = FlatTextSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Signatures Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Prepared by $ownerName",
                                fontSize = 11.sp,
                                color = FlatTextSecondary
                            )
                            Text(
                                text = "Supplier’s signature",
                                fontSize = 11.sp,
                                color = FlatTextSecondary
                            )
                        }

                        Text(
                            text = "Made with KhataWise · Smart Shop Register",
                            fontSize = 10.5.sp,
                            color = FlatTextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

private fun shareOrSaveSupplierStatement(
    context: Context,
    asPdf: Boolean,
    share: Boolean,
    shopName: String,
    shopSubtitle: String,
    supplierName: String,
    periodLabel: String,
    rows: List<StatementRowItem>,
    totalBill: BigDecimal,
    totalPaid: BigDecimal,
    balancePayable: BigDecimal,
    preparedBy: String
) {
    try {
        val dir = File(context.cacheDir, "statements").apply { mkdirs() }
        val safeName = supplierName.replace(Regex("[^a-zA-Z0-9]"), "_").ifBlank { "Supplier" }
        val file = if (asPdf) {
            File(dir, "Statement_${safeName}.pdf")
        } else {
            File(dir, "Statement_${safeName}.png")
        }

        val width = 595
        val height = (520 + rows.size * 34).coerceAtLeast(842)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = android.graphics.Canvas(bitmap)
            canvas.drawColor(android.graphics.Color.WHITE)

            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            // Top green bar
            paint.color = android.graphics.Color.parseColor("#0E6F43")
            canvas.drawRect(0f, 0f, width.toFloat(), 10f, paint)

            // Shop header
            paint.color = android.graphics.Color.parseColor("#0F172A")
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 18f
            canvas.drawText(shopName, 32f, 46f, paint)

            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            paint.color = android.graphics.Color.parseColor("#64748B")
            paint.textSize = 12f
            canvas.drawText(shopSubtitle, 32f, 66f, paint)

            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.color = android.graphics.Color.parseColor("#0E6F43")
            paint.textAlign = Paint.Align.RIGHT
            paint.textSize = 14f
            canvas.drawText("SUPPLIER STATEMENT", (width - 32).toFloat(), 46f, paint)

            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            paint.color = android.graphics.Color.parseColor("#64748B")
            paint.textSize = 12f
            canvas.drawText("Period: $periodLabel", (width - 32).toFloat(), 66f, paint)
            paint.textAlign = Paint.Align.LEFT

            // Supplier title
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.color = android.graphics.Color.parseColor("#0F172A")
            paint.textSize = 16f
            canvas.drawText("Supplier: $supplierName", 32f, 106f, paint)

            var y = 142f
            paint.textSize = 12f
            paint.color = android.graphics.Color.parseColor("#475569")
            canvas.drawText("DATE", 32f, y, paint)
            canvas.drawText("DETAILS", 105f, y, paint)
            paint.textAlign = Paint.Align.RIGHT
            canvas.drawText("BILL", 400f, y, paint)
            canvas.drawText("PAID", 475f, y, paint)
            canvas.drawText("BALANCE", (width - 32).toFloat(), y, paint)
            paint.textAlign = Paint.Align.LEFT

            y += 12f
            paint.color = android.graphics.Color.parseColor("#CBD5E1")
            canvas.drawLine(32f, y, (width - 32).toFloat(), y, paint)
            y += 24f

            val numFmt = NumberFormat.getNumberInstance(Locale("en", "IN"))
            rows.forEach { r ->
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                paint.color = android.graphics.Color.parseColor("#0F172A")
                canvas.drawText(r.dateText, 32f, y, paint)
                val shortDet = if (r.detailsText.length > 34) r.detailsText.take(34) + "..." else r.detailsText
                canvas.drawText(shortDet, 105f, y, paint)

                paint.textAlign = Paint.Align.RIGHT
                r.billAmount?.let { canvas.drawText(formatStatementNumber(it, numFmt), 400f, y, paint) }
                r.paidAmount?.let {
                    paint.color = android.graphics.Color.parseColor("#0E6F43")
                    canvas.drawText(formatStatementNumber(it, numFmt), 475f, y, paint)
                }
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.color = android.graphics.Color.parseColor("#0F172A")
                canvas.drawText(formatStatementNumber(r.runningBalance, numFmt), (width - 32).toFloat(), y, paint)
                paint.textAlign = Paint.Align.LEFT
                y += 28f
            }

            canvas.drawLine(32f, y, (width - 32).toFloat(), y, paint)
            y += 24f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("Total", 105f, y, paint)
            paint.textAlign = Paint.Align.RIGHT
            canvas.drawText(formatStatementNumber(totalBill, numFmt), 400f, y, paint)
            canvas.drawText(formatStatementNumber(totalPaid, numFmt), 475f, y, paint)

            y += 40f
            paint.textSize = 18f
            paint.color = android.graphics.Color.parseColor("#B91C1C")
            canvas.drawText("Amount Payable: ${CurrencyUtils.formatInr(balancePayable)}", (width - 32).toFloat(), y, paint)

            y += 44f
            paint.textAlign = Paint.Align.LEFT
            paint.textSize = 11f
            paint.color = android.graphics.Color.parseColor("#64748B")
            canvas.drawText("Prepared by $preparedBy", 32f, y, paint)

            if (asPdf) {
                val pdfDoc = PdfDocument()
                try {
                    val pageInfo = PdfDocument.PageInfo.Builder(width, height, 1).create()
                    val page = pdfDoc.startPage(pageInfo)
                    page.canvas.drawBitmap(bitmap, 0f, 0f, null)
                    pdfDoc.finishPage(page)
                    FileOutputStream(file).use { out -> pdfDoc.writeTo(out) }
                } finally {
                    pdfDoc.close()
                }
            } else {
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            }
        } finally {
            bitmap.recycle()
        }

        if (!share) {
            Toast.makeText(context, "Saved ${file.name}", Toast.LENGTH_SHORT).show()
            return
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = if (asPdf) "application/pdf" else "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newRawUri("Supplier Statement", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "Share Supplier Statement").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        safeStartActivity(
            context,
            chooser,
            "No app found to share statement"
        )
    } catch (_: Exception) {
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Supplier Statement - $supplierName\nPeriod: $periodLabel\nPayable: ${CurrencyUtils.formatInr(balancePayable)}"
            )
        }
        safeStartActivity(
            context,
            Intent.createChooser(fallback, "Share Supplier Statement"),
            "No app found to share statement"
        )
    }
}

private fun formatStatementNumber(amount: BigDecimal, numFmt: NumberFormat): String {
    val scaled = amount.setScale(2, RoundingMode.HALF_UP)
    val stripped = scaled.stripTrailingZeros()
    return if (stripped.scale() <= 0) {
        numFmt.format(scaled.toLong())
    } else {
        val decimalsFmt = (numFmt.clone() as NumberFormat).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        decimalsFmt.format(scaled)
    }
}

