package com.example.ui.billing

import android.app.DatePickerDialog
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.repository.CattleFeedRepository
import com.example.data.repository.SaleItemRequest
import com.example.model.Customer
import com.example.model.Permission
import com.example.model.Product
import com.example.model.User
import com.example.model.can
import com.example.reminder.ReminderScheduler
import com.example.ui.components.KwFilterChip
import com.example.ui.components.KwMoneyState
import com.example.ui.components.KwPrimaryButton
import com.example.ui.components.KwSecondaryButton
import com.example.ui.components.KwSegmentedControl
import com.example.ui.components.KwStatusPill
import com.example.ui.estimate.VoiceBillFlowScreen
import com.example.ui.ledger.AddOrEditCustomerScreen
import com.example.ui.rates.loadProductRateDisplayConfig
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwCard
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
import com.example.util.tr
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class NewSaleBillScreenMode {
    COMPOSE_BILL,
    BILL_PREVIEW
}

private data class EditLineTarget(
    val product: Product,
    val existingLine: BillCartLine?,
    val autoFocusPrice: Boolean
)

/**
 * KhataWise New Sale Bill (Guidelines v2.0):
 * - Screen 1: One-screen New Sale Bill (Customer -> Bill items -> Extra charges -> Payment -> Private notes)
 *   with sticky header and sticky shadowless footer (BILL AMOUNT | UDHARI DUE + Save & Share Bill).
 * - Sheets 1a, 1b, 1c: Select customer, Add items, Edit item line.
 * - Screen 2: Unified Finished Bill Preview (BillPreviewScreen) with green saved banner, Share on WhatsApp,
 *   Picture, Edit, New bill, and ⋯ menu (Return items, Delete bill).
 */
@Composable
fun BillingScreen(
    repository: CattleFeedRepository,
    currentUser: User?,
    onBack: () -> Unit,
    billingViewModel: BillingViewModel = viewModel(),
    initialCartLines: List<BillCartLine>? = null,
    onInitialCartConsumed: () -> Unit = {},
    initialCustomerId: String? = null,
    onInitialCustomerConsumed: () -> Unit = {},
    onBillSavedSuccess: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val products by repository.allProducts.collectAsState(initial = emptyList())
    val customers by repository.allCustomers.collectAsState(initial = emptyList())
    val allSales by repository.allSales.collectAsState(initial = emptyList())
    val allPayments by repository.allPayments.collectAsState(initial = emptyList())
    val settings by repository.settingsFlow.collectAsState(initial = null)
    val hiddenFromBillingIds by com.example.ui.inventory.InventoryMetaPrefs.hiddenFromBillingFlow.collectAsState()
    LaunchedEffect(context) {
        com.example.ui.inventory.InventoryMetaPrefs.getHiddenFromBillingIds(context)
    }

    val selectedCustomer by billingViewModel.selectedCustomer.collectAsState()
    val isWalkInCash by billingViewModel.isWalkInCashCustomer.collectAsState()
    val paidAmountStr by billingViewModel.paidAmountStr.collectAsState()
    val promiseDateMillis by billingViewModel.promiseDateMillis.collectAsState()
    val customBillDateMillis by billingViewModel.customBillDateMillis.collectAsState()
    val customBillNumber by billingViewModel.customBillNumber.collectAsState()
    val shippingStr by billingViewModel.shippingStr.collectAsState()
    val billDiscountMode by billingViewModel.billDiscountMode.collectAsState()
    val billDiscountStr by billingViewModel.billDiscountStr.collectAsState()
    val paymentType by billingViewModel.paymentType.collectAsState()
    val selectedPayer by billingViewModel.selectedPayer.collectAsState()
    val payerAmountStr by billingViewModel.payerAmountStr.collectAsState()
    val payerRestMode by billingViewModel.payerRestMode.collectAsState()
    val privateNotes by billingViewModel.privateNotes.collectAsState()
    val notePhotoUri by billingViewModel.notePhotoUri.collectAsState()
    val generatedBill by billingViewModel.generatedBill.collectAsState()
    val lastSavedSaleIds by billingViewModel.lastSavedSaleIds.collectAsState()
    val lastSavedCustomerId by billingViewModel.lastSavedCustomerId.collectAsState()
    val cartLines = billingViewModel.cartLines

    // Hydrate Bill items card when launched from Calculator -> Convert to Sale (§8) or Inventory Quick Add
    LaunchedEffect(initialCartLines) {
        if (!initialCartLines.isNullOrEmpty()) {
            billingViewModel.resetBillForNewEntry()
            billingViewModel.cartLines.addAll(initialCartLines)
            onInitialCartConsumed()
        }
    }

    // Pre-select customer when launched from Customer Detail -> New Bill
    LaunchedEffect(initialCustomerId, customers) {
        val targetId = initialCustomerId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val matched = customers.firstOrNull { !it.isDeleted && it.id == targetId } ?: return@LaunchedEffect
        billingViewModel.selectCustomer(matched)
        onInitialCustomerConsumed()
    }

    var screenMode by remember { mutableStateOf(NewSaleBillScreenMode.COMPOSE_BILL) }
    var showSelectCustomerSheet by remember { mutableStateOf(false) }
    var showSelectPayerSheet by remember { mutableStateOf(false) }
    var activePayerLimitWarning by remember { mutableStateOf<PayerLimitWarning?>(null) }
    var showAddItemsSheet by remember { mutableStateOf(false) }
    var editLineTarget by remember { mutableStateOf<EditLineTarget?>(null) }
    var showDiscardSheet by remember { mutableStateOf(false) }
    var showEditHeaderDialog by remember { mutableStateOf(false) }
    var showAddCustomerScreen by remember { mutableStateOf(false) }
    var showVoiceScreen by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var lastSavedPreviewLines by remember { mutableStateOf<List<PreviewLineModel>>(emptyList()) }

    // Extra charges card stays open once any value is entered (Guidelines v2.0 §3)
    var showExtraCharges by remember {
        mutableStateOf(shippingStr.isNotBlank() || billDiscountStr.isNotBlank())
    }
    LaunchedEffect(shippingStr, billDiscountStr) {
        if (shippingStr.isNotBlank() || billDiscountStr.isNotBlank()) {
            showExtraCharges = true
        }
    }

    var showNotesSection by remember {
        mutableStateOf(privateNotes.isNotBlank() || !notePhotoUri.isNullOrBlank())
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            billingViewModel.setNotePhotoUri(uri.toString())
        }
    }

    val canOverrideRate = can(currentUser?.role, Permission.OVERRIDE_BILL_RATE)
    val canViewFullCustomer = can(currentUser?.role, Permission.VIEW_CUSTOMER_FULL)
    val extraPrefs = remember(context) { com.example.ui.settings.SettingsExtraPrefsStore(context) }
    val gstEnabled = extraPrefs.hasGstin && settings?.shopGstin?.isNotBlank() == true
    val pricesIncludeGst = extraPrefs.pricesIncludeGst
    val showGstSplitOnBills = extraPrefs.showGstSplitOnBills
    val shopName = settings?.shopName?.ifBlank { "KhataWise" } ?: "KhataWise"
    val shopUpiId = settings?.shopUpiId.orEmpty()
    val shopAddress = settings?.shopAddress.orEmpty()
    val shopPhone = settings?.shopPhone.orEmpty()
    val shopGstin = settings?.shopGstin.orEmpty()
    val savedUpiAccounts = remember(settings?.upiAccountsJson, settings?.shopUpiId, settings?.shopName) {
        com.example.upi.UpiQrLogic.resolveEffectiveAccounts(
            upiAccountsJson = settings?.upiAccountsJson,
            legacyShopUpiId = settings?.shopUpiId,
            shopName = settings?.shopName
        )
    }
    var deviceDefaultUpiId by remember(context, savedUpiAccounts) {
        mutableStateOf(com.example.upi.UpiDevicePrefs.getDefaultUpiAccountId(context))
    }
    var billUpiOverrideId by remember { mutableStateOf<String?>(null) }
    var showBillUpiPicker by remember { mutableStateOf(false) }
    var billUpiPickerIsDefault by remember { mutableStateOf(false) }
    var openQrAfterUpiPick by remember { mutableStateOf(false) }
    var showBillAddUpiForm by remember { mutableStateOf(false) }
    var showBillScanToPayQr by remember { mutableStateOf(false) }
    var billScanToPayAmount by remember { mutableStateOf(BigDecimal.ZERO) }

    val billUpiResolution = remember(savedUpiAccounts, deviceDefaultUpiId) {
        com.example.upi.UpiQrLogic.resolveDeviceActiveUpiAccount(savedUpiAccounts, deviceDefaultUpiId)
    }
    val activeBillUpiAccount = remember(savedUpiAccounts, billUpiOverrideId, billUpiResolution) {
        val override = billUpiOverrideId?.let { id -> savedUpiAccounts.firstOrNull { it.id == id } }
        override ?: (billUpiResolution as? com.example.upi.ActiveUpiResolution.Ready)?.account
    }

    // Active products ranked by sales frequency (most sold first, then A–Z); excludes items hidden from billing
    val activeProducts = remember(products, allSales, hiddenFromBillingIds) {
        val active = products.filter { !it.isDeleted && it.id !in hiddenFromBillingIds }
        if (allSales.isEmpty()) {
            active.sortedBy { it.feedName.lowercase(Locale.ROOT) }
        } else {
            val freqMap = HashMap<String, Int>()
            allSales.forEach { sale ->
                if (!sale.isDeleted) {
                    freqMap[sale.productId] = (freqMap[sale.productId] ?: 0) + 1
                }
            }
            active.sortedWith(
                compareByDescending<Product> { freqMap[it.id] ?: 0 }
                    .thenBy { it.feedName.lowercase(Locale.ROOT) }
            )
        }
    }

    // Live customer insights so overdue ruby rule matches Ledger identically
    val overdueCustomerIds = remember(customers, allSales, allPayments) {
        ShopAnalytics.computeCustomerInsights(customers, allSales, allPayments)
            .filter { it.isOverdue }
            .map { it.customer.id }
            .toSet()
    }

    val liveSelectedCustomer = remember(selectedCustomer, customers) {
        val id = selectedCustomer?.id ?: return@remember null
        customers.firstOrNull { it.id == id } ?: selectedCustomer
    }
    val liveSelectedPayer = remember(selectedPayer, customers, liveSelectedCustomer?.id) {
        val id = selectedPayer?.id ?: return@remember null
        if (id == liveSelectedCustomer?.id) return@remember null
        customers.firstOrNull { it.id == id } ?: selectedPayer
    }
    val isSelectedCustomerOverdue = liveSelectedCustomer?.id?.let { overdueCustomerIds.contains(it) } == true
    val isSelectedPayerOverdue = liveSelectedPayer?.id?.let { overdueCustomerIds.contains(it) } == true

    val rateConfigProvider: (Product) -> com.example.ui.rates.RateCardDisplayConfig = remember(context) {
        { prod -> loadProductRateDisplayConfig(context, prod) }
    }

    val detailedLines = billingViewModel.calculateDetailedCartLines(
        activeProducts = activeProducts,
        actorRole = currentUser?.role,
        rateConfigProvider = rateConfigProvider
    )

    val itemsSubtotalExactPaise = detailedLines.fold(BigDecimal.ZERO) { acc, (line, _, breakdown) ->
        val lineExact = line.exactAmountPaise ?: breakdown.exactLineAmountPaise
        acc.add(lineExact)
    }
    val itemsSubtotal = itemsSubtotalExactPaise
    val validLineCount = detailedLines.count { it.third.quantity > BigDecimal.ZERO }
    val hasZeroPriceLine = detailedLines.any { it.third.quantity > BigDecimal.ZERO && it.third.effectiveUnitPrice <= BigDecimal.ZERO }

    val shippingVal = (shippingStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
    val billDiscountVal = (billDiscountStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
    val isPayerMode = !isWalkInCash && paymentType == BillPaymentType.PAYER

    val baseBillSummary = computeBillSummary(
        itemsSubtotal = itemsSubtotal,
        shippingRupees = shippingVal,
        billDiscountMode = billDiscountMode,
        billDiscountValue = billDiscountVal,
        gstEnabled = gstEnabled,
        pricesIncludeGst = pricesIncludeGst,
        receivedInput = BigDecimal.ZERO,
        isWalkInCash = isWalkInCash,
        customerCurrentUdhari = liveSelectedCustomer?.totalUdhari ?: BigDecimal.ZERO,
        customerCreditLimit = liveSelectedCustomer?.creditLimit ?: BigDecimal.ZERO,
        autoBlockAtLimit = liveSelectedCustomer?.getAutoBlockAtLimit() == true
    )

    val payerAmountVal = (payerAmountStr.toBigDecimalOrNull() ?: BigDecimal.ZERO)
        .max(BigDecimal.ZERO)
        .setScale(0, RoundingMode.HALF_UP)
    val payerExceedsBill = isPayerMode && payerAmountVal > baseBillSummary.billAmount
    val customerRestAmount = if (isPayerMode && !payerExceedsBill) {
        baseBillSummary.billAmount.subtract(payerAmountVal).max(BigDecimal.ZERO)
    } else BigDecimal.ZERO
    val payerCustomerPaidNow = if (isPayerMode && customerRestAmount > BigDecimal.ZERO && payerRestMode != PayerRestPaymentMode.UNPAID) {
        customerRestAmount
    } else BigDecimal.ZERO
    val payerCustomerUdhariDue = if (isPayerMode && customerRestAmount > BigDecimal.ZERO && payerRestMode == PayerRestPaymentMode.UNPAID) {
        customerRestAmount
    } else BigDecimal.ZERO

    val rawReceivedInput = when {
        isWalkInCash -> baseBillSummary.billAmount
        isPayerMode -> baseBillSummary.billAmount.subtract(payerCustomerUdhariDue).max(BigDecimal.ZERO)
        paymentType == BillPaymentType.UNPAID -> BigDecimal.ZERO
        else -> (paidAmountStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
    }

    val billSummary = computeBillSummary(
        itemsSubtotal = itemsSubtotal,
        shippingRupees = shippingVal,
        billDiscountMode = billDiscountMode,
        billDiscountValue = billDiscountVal,
        gstEnabled = gstEnabled,
        pricesIncludeGst = pricesIncludeGst,
        receivedInput = rawReceivedInput,
        isWalkInCash = isWalkInCash,
        customerCurrentUdhari = liveSelectedCustomer?.totalUdhari ?: BigDecimal.ZERO,
        customerCreditLimit = liveSelectedCustomer?.creditLimit ?: BigDecimal.ZERO,
        autoBlockAtLimit = liveSelectedCustomer?.getAutoBlockAtLimit() == true
    )

    // Auto-default payer amount to full bill total if items are added while in Payer mode and field is blank
    LaunchedEffect(isPayerMode, billSummary.billAmount) {
        if (isPayerMode && payerAmountStr.isBlank() && billSummary.billAmount > BigDecimal.ZERO) {
            billingViewModel.setPayerAmountStr(billSummary.billAmount.setScale(0, RoundingMode.HALF_UP).toPlainString())
        }
    }

    // Evaluate Credit Guard using v2.0 §3 rules (quiet by default, hidden when clear with no limit or ₹0 balance due!)
    val creditGuard = remember(liveSelectedCustomer, isWalkInCash, isSelectedCustomerOverdue, billSummary.balanceDue, billSummary.newUdhariTotal) {
        evaluateCreditGuard(
            customer = liveSelectedCustomer,
            isWalkInCash = isWalkInCash,
            isOverdue = isSelectedCustomerOverdue,
            balanceDue = billSummary.balanceDue,
            newUdhariTotal = billSummary.newUdhariTotal
        )
    }

    val computedNextBillNumber = remember(allSales, settings?.nextBillNumber) {
        com.example.model.computeNextSequentialBillNumber(
            existingSales = allSales,
            storedNextBillNumber = settings?.nextBillNumber
        )
    }
    val effectiveBillNumber = customBillNumber ?: computedNextBillNumber.toString()
    val effectiveBillDateMillis = customBillDateMillis ?: remember { System.currentTimeMillis() }

    val payerLimitStatus = remember(liveSelectedPayer, liveSelectedCustomer?.id, allSales, effectiveBillDateMillis) {
        liveSelectedPayer?.let { payer ->
            PayerLogic.computePayerLimitStatus(
                payer = payer,
                targetCustomerId = liveSelectedCustomer?.id,
                allSales = allSales,
                nowMillis = effectiveBillDateMillis
            )
        }
    }
    val payerLimitLine = remember(liveSelectedCustomer?.name, payerLimitStatus) {
        if (liveSelectedCustomer != null && payerLimitStatus != null) {
            PayerLogic.formatLimitLine(liveSelectedCustomer.name, payerLimitStatus)
        } else null
    }
    val isPayerSplitValid = PayerLogic.isPayerSplitValid(
        selectedPayer = liveSelectedPayer,
        billCustomer = liveSelectedCustomer,
        isWalkInCash = isWalkInCash,
        billTotal = billSummary.billAmount,
        payerAmount = payerAmountVal
    )

    val canSaveBill = canProceedToSaveBill(
        validLineCount = validLineCount,
        isWalkInCash = isWalkInCash,
        selectedCustomer = liveSelectedCustomer,
        hasZeroPriceLine = hasZeroPriceLine,
        isHardBlockedByLimit = billSummary.isHardBlockedByLimit,
        receivedExceedsBill = !isPayerMode && billSummary.receivedExceedsBill,
        isSaving = isSaving,
        isPayerMode = isPayerMode,
        isPayerSplitValid = isPayerSplitValid
    )

    val msgSelectCustomer = tr("Please select a customer", "कृपया ग्राहक चुनें")
    val msgUnableToSaveBill = tr("Unable to save bill", "बिल सेव नहीं हो सका")
    val msgReceivedExceeds = tr("Received cannot be more than the bill amount.", "प्राप्त राशि बिल से अधिक नहीं हो सकती।")
    val msgUndoLabel = tr("Undo", "वापस लें")
    val msgBillUndone = tr("Bill undone. Stock & udhari restored.", "बिल रद्द किया गया। स्टॉक और उधारी वापस हो गए।")
    val msgBillDeleted = tr("Bill deleted & stock restored", "बिल हटाया गया और स्टॉक वापस किया गया")
    val isHindiUi = tr("en", "hi") == "hi"

    fun handleBackFromCompose() {
        if (cartLines.isNotEmpty()) {
            showDiscardSheet = true
        } else {
            onBack()
        }
    }

    fun executeSaveBill() {
        if (!canSaveBill) return
        if (billSummary.receivedExceedsBill) {
            scope.launch {
                snackbarHostState.showSnackbar(msgReceivedExceeds, duration = SnackbarDuration.Short)
            }
            return
        }

        val saleItems = detailedLines.mapNotNull { (_, prod, breakdown) ->
            if (breakdown.quantity <= BigDecimal.ZERO || breakdown.effectiveUnitPrice <= BigDecimal.ZERO) {
                return@mapNotNull null
            }
            when (breakdown.unitOption.unitType) {
                BillUnitType.BAG -> {
                    val bagCount = breakdown.quantity.setScale(0, RoundingMode.HALF_UP).toInt().coerceAtLeast(1)
                    SaleItemRequest(
                        productId = prod.id,
                        bags = bagCount,
                        looseKg = BigDecimal.ZERO,
                        customBagPrice = breakdown.effectiveUnitPrice,
                        customLoosePricePerKg = null,
                        lineDiscountAmount = breakdown.discountRupees
                    )
                }
                BillUnitType.FIVE_KG, BillUnitType.ONE_KG -> {
                    val pricePerKg = if (breakdown.unitOption.kgPerUnit > BigDecimal.ZERO) {
                        breakdown.effectiveUnitPrice.divide(breakdown.unitOption.kgPerUnit, 4, RoundingMode.HALF_UP)
                    } else breakdown.effectiveUnitPrice
                    SaleItemRequest(
                        productId = prod.id,
                        bags = 0,
                        looseKg = breakdown.totalKg,
                        customBagPrice = null,
                        customLoosePricePerKg = pricePerKg,
                        lineDiscountAmount = breakdown.discountRupees
                    )
                }
            }
        }
        if (saleItems.isEmpty()) return

        val allowZeroStockAny = cartLines.any { it.soldDespiteZeroStock } || detailedLines.any { (_, prod, breakdown) ->
            breakdown.totalKg > prod.currentStockKg
        }

        isSaving = true
        scope.launch {
            try {
                val targetCustomer = if (isWalkInCash) {
                    repository.getOrCreateWalkInCustomer(currentUser?.id ?: "")
                } else {
                    liveSelectedCustomer
                }

                if (targetCustomer == null) {
                    isSaving = false
                    Toast.makeText(context, msgSelectCustomer, Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val modeTag = when {
                    isWalkInCash && paymentType == BillPaymentType.ONLINE -> "UPI"
                    isWalkInCash -> "CASH"
                    isPayerMode && customerRestAmount > BigDecimal.ZERO -> when (payerRestMode) {
                        PayerRestPaymentMode.ONLINE -> "UPI"
                        PayerRestPaymentMode.UNPAID -> "PAYER"
                        PayerRestPaymentMode.CASH -> "CASH"
                    }
                    isPayerMode -> "PAYER"
                    paymentType == BillPaymentType.ONLINE -> "UPI"
                    paymentType == BillPaymentType.UNPAID -> "UDHARI"
                    else -> "CASH"
                }

                val effectivePaidToRecord = if (isPayerMode) payerCustomerPaidNow else billSummary.effectiveReceived
                val activeDueDate = if (!isWalkInCash && billSummary.balanceDue > BigDecimal.ZERO) promiseDateMillis else null

                val (createdSales, billData) = repository.recordMultiItemSale(
                    customerId = targetCustomer.id,
                    items = saleItems,
                    paidAmount = effectivePaidToRecord,
                    soldByUserId = currentUser?.id ?: "admin",
                    performedByRole = currentUser?.role,
                    paymentMode = modeTag,
                    customDateMillis = customBillDateMillis,
                    customBillNumber = customBillNumber,
                    shippingCharge = billSummary.shippingRupees,
                    billDiscountAmount = billSummary.billDiscountRupees,
                    billDiscountPercent = billSummary.billDiscountPercentApplied,
                    gstTaxAmount = billSummary.gstTaxRupees,
                    pricesIncludeGst = billSummary.gstInclusive,
                    dueDateMillis = activeDueDate,
                    isWalkInCash = isWalkInCash,
                    allowZeroStock = allowZeroStockAny,
                    payerCustomerId = if (isPayerMode) liveSelectedPayer?.id.orEmpty() else "",
                    payerAmount = if (isPayerMode) payerAmountVal else BigDecimal.ZERO
                )

                // Save v2.0 bill metadata so Finished Bill Preview is 100% consistent when reopened from All Bills!
                val storedLineMetas = detailedLines.mapIndexedNotNull { idx, (_, prod, breakdown) ->
                    val sale = createdSales.getOrNull(idx) ?: return@mapIndexedNotNull null
                    StoredBillLineMeta(
                        saleId = sale.id,
                        productId = prod.id,
                        unitType = breakdown.unitOption.unitType.name,
                        quantity = breakdown.quantity,
                        unitPrice = breakdown.effectiveUnitPrice,
                        lineDiscount = breakdown.discountRupees,
                        lineTotal = breakdown.lineTotal
                    )
                }
                val billDataWithRoundOff = billData.copy(
                    roundOffAmount = billSummary.roundOffRupees,
                    gstInclusive = billSummary.gstInclusive
                )
                BillExtraMetaStore.save(
                    context = context,
                    meta = StoredBillExtraMeta(
                        billNumber = billDataWithRoundOff.billNumber,
                        customerId = targetCustomer.id,
                        billDateMillis = billDataWithRoundOff.date,
                        itemsSubtotal = billSummary.itemsSubtotal,
                        shippingRupees = billSummary.shippingRupees,
                        billDiscountRupees = billSummary.billDiscountRupees,
                        billDiscountPercent = billSummary.billDiscountPercentApplied,
                        gstTaxRupees = billSummary.gstTaxRupees,
                        gstInclusive = billSummary.gstInclusive,
                        paymentMethod = modeTag,
                        dueDateMillis = activeDueDate,
                        privateNotes = privateNotes.trim(),
                        notePhotoUri = notePhotoUri,
                        isWalkInCash = isWalkInCash,
                        roundOffRupees = billSummary.roundOffRupees,
                        lines = storedLineMetas
                    )
                )

                lastSavedPreviewLines = detailedLines.mapIndexed { idx, (_, prod, breakdown) ->
                    PreviewLineModel(
                        saleId = createdSales.getOrNull(idx)?.id ?: prod.id,
                        displayName = cleanDisplayProductName(prod.feedName),
                        rateLineText = formatUniformRateLine(
                            unitType = breakdown.unitOption.unitType,
                            quantity = breakdown.quantity,
                            unitPrice = breakdown.effectiveUnitPrice
                        ),
                        lineDiscountRupees = breakdown.discountRupees,
                        adjustmentRupees = BigDecimal.ZERO,
                        lineTotalRupees = breakdown.lineTotal
                    )
                }

                if (!isWalkInCash && billSummary.balanceDue > BigDecimal.ZERO && activeDueDate != null && canViewFullCustomer) {
                    val updatedCust = targetCustomer.copy(
                        totalUdhari = billData.newTotalUdhari,
                        promiseDate = activeDueDate
                    )
                    repository.saveCustomer(updatedCust, currentUser)
                    ReminderScheduler.schedulePromiseReminder(
                        context = context,
                        customerId = updatedCust.id,
                        customerName = updatedCust.name,
                        udhariAmount = CurrencyUtils.formatInr(billData.newTotalUdhari),
                        promiseDateMillis = activeDueDate
                    )
                }

                val savedIds = createdSales.map { it.id }
                billingViewModel.setGeneratedBill(billDataWithRoundOff, savedIds, targetCustomer.id)
                onBillSavedSuccess()
                screenMode = NewSaleBillScreenMode.BILL_PREVIEW
                isSaving = false
            } catch (e: Exception) {
                isSaving = false
                Toast.makeText(context, e.message ?: msgUnableToSaveBill, Toast.LENGTH_LONG).show()
            }
        }
    }

    // Full-screen Add New Customer (existing screen unchanged per Guidelines v2.0 §2)
    if (showAddCustomerScreen) {
        AddOrEditCustomerScreen(
            existingCustomer = null,
            currentUserId = currentUser?.id ?: "admin",
            currentUserRole = currentUser?.role,
            onCancel = { showAddCustomerScreen = false },
            onSaveCustomer = { newCust ->
                scope.launch {
                    try {
                        repository.saveCustomer(newCust, currentUser)
                        billingViewModel.selectCustomer(newCust)
                        showAddCustomerScreen = false
                        showSelectCustomerSheet = false
                    } catch (e: Exception) {
                        Toast.makeText(context, e.message ?: "Unable to add customer", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
        return
    }

    // Full-screen Voice Bill Flow
    if (showVoiceScreen) {
        VoiceBillFlowScreen(
            products = activeProducts,
            customers = customers.filter { !it.isDeleted },
            onClose = { showVoiceScreen = false },
            onAddItemsToBill = { resolvedItems, matchedCustomer ->
                if (matchedCustomer != null) {
                    billingViewModel.selectCustomer(matchedCustomer)
                }
                resolvedItems.forEach { item ->
                    val cfg = rateConfigProvider(item.product)
                    val options = buildBillUnitOptions(item.product, cfg)
                    val isBag = item.bags > 0 && options.any { it.unitType == BillUnitType.BAG }
                    val unitOpt = if (isBag) {
                        options.first { it.unitType == BillUnitType.BAG }
                    } else {
                        options.firstOrNull { it.unitType == BillUnitType.ONE_KG } ?: options.first()
                    }
                    val qty = if (isBag) BigDecimal(item.bags)
                    else (item.looseKg.toBigDecimalOrNull() ?: BigDecimal.ONE).max(BigDecimal.ONE)
                    val existingIdx = cartLines.indexOfFirst { it.productId == item.product.id }
                    val newLine = BillCartLine(
                        productId = item.product.id,
                        bagsCount = if (unitOpt.unitType == BillUnitType.BAG) qty.toInt() else 0,
                        looseKgStr = if (unitOpt.unitType == BillUnitType.BAG) "" else qty.stripTrailingZeros().toPlainString(),
                        unitType = unitOpt.unitType,
                        unitQtyStr = qty.stripTrailingZeros().toPlainString(),
                        snapshotUnitRate = unitOpt.ratePerUnit
                    )
                    if (existingIdx >= 0) {
                        cartLines[existingIdx] = newLine
                    } else {
                        cartLines.add(newLine)
                    }
                }
                showVoiceScreen = false
            }
        )
        return
    }

    // =========================================================================
    // SCREEN 2: UNIFIED FINISHED BILL PREVIEW (Guidelines v2.0 §6)
    // =========================================================================
    if (screenMode == NewSaleBillScreenMode.BILL_PREVIEW && generatedBill != null) {
        val savedBill = generatedBill!!
        BillPreviewScreen(
            bill = savedBill,
            previewLines = lastSavedPreviewLines,
            customer = liveSelectedCustomer,
            isCustomerOverdue = isSelectedCustomerOverdue,
            shopName = shopName,
            shopUpiId = activeBillUpiAccount?.upiId?.ifBlank { shopUpiId } ?: shopUpiId,
            shopAddress = shopAddress,
            shopPhone = shopPhone,
            shopGstin = shopGstin,
            showSavedBanner = true,
            privateNotes = privateNotes.trim(),
            snackbarHostState = snackbarHostState,
            onBack = {
                billingViewModel.resetBillForNewEntry()
                onBack()
            },
            onEdit = {
                // Reopen this bill for editing by reverting the just-saved entries cleanly;
                // Extra charges stays open automatically if any shipping/discount was entered!
                scope.launch {
                    val custId = lastSavedCustomerId
                    if (lastSavedSaleIds.isNotEmpty() && !custId.isNullOrBlank()) {
                        repository.undoRecentSaleBill(lastSavedSaleIds, custId)
                        BillExtraMetaStore.remove(context, savedBill.billNumber, custId, lastSavedSaleIds)
                    }
                    billingViewModel.setGeneratedBill(null)
                    if (shippingStr.isNotBlank() || billDiscountStr.isNotBlank()) {
                        showExtraCharges = true
                    }
                    screenMode = NewSaleBillScreenMode.COMPOSE_BILL
                }
            },
            onNewBill = {
                billingViewModel.resetBillForNewEntry()
                showExtraCharges = false
                showNotesSection = false
                screenMode = NewSaleBillScreenMode.COMPOSE_BILL
            },
            onDeleteBill = {
                scope.launch {
                    val custId = lastSavedCustomerId
                    if (lastSavedSaleIds.isNotEmpty() && !custId.isNullOrBlank()) {
                        repository.undoRecentSaleBill(lastSavedSaleIds, custId)
                        BillExtraMetaStore.remove(context, savedBill.billNumber, custId, lastSavedSaleIds)
                    }
                    billingViewModel.resetBillForNewEntry()
                    Toast.makeText(context, msgBillDeleted, Toast.LENGTH_SHORT).show()
                    onBack()
                }
            }
        )
        return
    }

    // =========================================================================
    // SCREEN 1: ONE-SCREEN NEW SALE BILL (Guidelines v2.0 §3)
    // Scroll order: Customer -> Bill items -> Extra charges -> Payment -> Private notes
    // =========================================================================
    BackHandler { handleBackFromCompose() }

    val headerDateFmt = remember { SimpleDateFormat("d MMM yyyy", Locale.getDefault()) }
    val promiseShortFmt = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }

    Box(modifier = Modifier.fillMaxSize()) {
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
                    onClick = { handleBackFromCompose() },
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    color = KwRaised,
                    border = BorderStroke(1.dp, KwBorder),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .size(KwTokens.MIN_TAP_AREA_DP.dp)
                        .testTag("new_bill_back_btn")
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

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showEditHeaderDialog = true }
                ) {
                    Text(
                        text = tr("New sale bill", "नया बिक्री बिल"),
                        style = TextStyle(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 24.sp
                        ).forBilingualText(tr("New sale bill", "नया बिक्री बिल")),
                        color = KwText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Bill #$effectiveBillNumber · ${headerDateFmt.format(Date(effectiveBillDateMillis))}",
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

                // 48dp Raised voice mic button
                Surface(
                    onClick = { showVoiceScreen = true },
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    color = KwRaised,
                    border = BorderStroke(1.dp, KwBorder),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .size(KwTokens.BUTTON_HEIGHT_DP.dp)
                        .testTag("voice_bill_input_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = tr("Voice bill input", "बोलकर बिल दर्ज करें"),
                            tint = KwText,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        },
        bottomBar = {
            // Fixed shadowless footer (§3): Left BILL AMOUNT (24sp bold), Right UDHARI DUE (normal ink, NEVER ruby!) + Save & Share Bill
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("BILL AMOUNT", "बिल राशि"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = KwTextSecondary
                            )
                            Text(
                                text = CurrencyUtils.formatInr(billSummary.billAmount, false),
                                style = TextStyle(
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = KwText,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = tr("UDHARI DUE", "बाक़ी उधारी"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = KwTextSecondary
                            )
                            Text(
                                text = CurrencyUtils.formatInr(billSummary.balanceDue, false),
                                style = TextStyle(
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = if (billSummary.balanceDue > BigDecimal.ZERO) KwText else KwTextMuted,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val isOnlineQrSectionActive = paymentType == BillPaymentType.ONLINE ||
                        (isPayerMode && payerRestMode == PayerRestPaymentMode.ONLINE && customerRestAmount > BigDecimal.ZERO)
                    val onSaveBillClick: () -> Unit = {
                        if (isPayerMode && liveSelectedPayer != null && liveSelectedCustomer != null && payerLimitStatus != null) {
                            val warning = PayerLogic.evaluatePayerLimitWarning(
                                payer = liveSelectedPayer,
                                customer = liveSelectedCustomer,
                                newPayerAmount = payerAmountVal,
                                status = payerLimitStatus
                            )
                            if (warning != null) {
                                activePayerLimitWarning = warning
                            } else {
                                executeSaveBill()
                            }
                        } else {
                            executeSaveBill()
                        }
                    }

                    if (isOnlineQrSectionActive) {
                        KwSecondaryButton(
                            text = tr("Save & Share Bill", "बिल सेव और शेयर करें"),
                            enabled = canSaveBill && !isSaving,
                            onClick = onSaveBillClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("submit_sale_button")
                        )
                    } else {
                        KwPrimaryButton(
                            text = tr("Save & Share Bill", "बिल सेव और शेयर करें"),
                            enabled = canSaveBill,
                            isLoading = isSaving,
                            strongHaptic = true,
                            onClick = onSaveBillClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("submit_sale_button")
                        )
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // =================================================================
            // 1. CUSTOMER CARD (§3)
            // =================================================================
            item(key = "v2_customer_card") {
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = tr("CUSTOMER", "ग्राहक"),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.7.sp,
                                color = KwTextSecondary
                            )
                            Text(
                                text = tr("+ New customer", "+ नया ग्राहक"),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwPrimary,
                                modifier = Modifier
                                    .clickable { showAddCustomerScreen = true }
                                    .padding(vertical = 4.dp, horizontal = 4.dp)
                                    .testTag("step1_new_customer_btn")
                            )
                        }

                        KwSegmentedControl(
                            options = listOf(tr("Walk-in Cash", "नकद ग्राहक"), tr("Customer", "ग्राहक")),
                            selectedIndex = if (isWalkInCash) 0 else 1,
                            onSelect = { idx -> billingViewModel.toggleWalkInCash(idx == 0) },
                            optionTestTags = listOf("segment_walk_in_cash", "segment_customer")
                        )

                        if (!isWalkInCash) {
                            if (liveSelectedCustomer == null) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        onClick = { showSelectCustomerSheet = true },
                                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                                        color = KwRaised,
                                        border = BorderStroke(1.dp, KwBorder),
                                        shadowElevation = 0.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = KwTokens.INPUT_HEIGHT_DP.dp)
                                            .testTag("customer_search_trigger")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = null,
                                                tint = KwTextSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = tr("Search name, father, village, phone…", "नाम, पिता, गांव, फ़ोन खोजें…"),
                                                fontSize = 14.5.sp,
                                                color = KwTextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Text(
                                        text = tr("Select a customer", "एक ग्राहक चुनें"),
                                        fontSize = 12.5.sp,
                                        color = KwTextMuted
                                    )
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                                    color = KwRaised.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, KwBorder),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    KwBillCustomerRow(
                                        customer = liveSelectedCustomer,
                                        isOverdue = isSelectedCustomerOverdue,
                                        onClick = { showSelectCustomerSheet = true },
                                        trailingActionLabel = tr("Change", "बदलें")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // =================================================================
            // 2. BILL ITEMS CARD (§3)
            // =================================================================
            item(key = "v2_bill_items_card") {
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = tr("BILL ITEMS · ${detailedLines.size}", "बिल सामान · ${detailedLines.size}"),
                                style = TextStyle(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.7.sp,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = KwTextSecondary
                            )
                            if (detailedLines.isNotEmpty()) {
                                Text(
                                    text = tr("Tap unit to change", "इकाई बदलने के लिए टैप करें"),
                                    fontSize = 12.sp,
                                    color = KwTextMuted
                                )
                            }
                        }

                        if (detailedLines.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                                color = KwRaised.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, KwBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tr(
                                            "No items yet. Tap Add items or use voice.",
                                            "अभी कोई सामान नहीं है। सामान जोड़ें या बोलकर लिखें।"
                                        ),
                                        fontSize = 14.sp,
                                        color = KwTextSecondary
                                    )
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                detailedLines.forEachIndexed { idx, (line, prod, breakdown) ->
                                    val liveConfig = rateConfigProvider(prod)
                                    val rateChanged = hasLineRateChangedSinceAdded(line, prod, liveConfig)
                                    val exceedsStock = breakdown.totalKg > prod.currentStockKg
                                    val stockRemainingLabel = if (prod.isLooseOnly) {
                                        "${prod.currentStockKg.setScale(0, RoundingMode.DOWN).toPlainString()} kg"
                                    } else {
                                        val bagsLeft = prod.currentStockKg
                                            .divide(prod.safeKgPerBag, 0, RoundingMode.DOWN)
                                            .toInt()
                                            .coerceAtLeast(0)
                                        formatCountPlural(bagsLeft, "bag", "bags")
                                    }

                                    val unitPriceMeta = when (breakdown.unitOption.unitType) {
                                        BillUnitType.ONE_KG -> "${CurrencyUtils.formatInr(breakdown.effectiveUnitPrice, false)} per kg"
                                        else -> CurrencyUtils.formatInr(breakdown.effectiveUnitPrice, false)
                                    }
                                    val fullRateSub = if (breakdown.discountRupees > BigDecimal.ZERO) {
                                        "$unitPriceMeta · −${CurrencyUtils.formatInr(breakdown.discountRupees, false)}"
                                    } else {
                                        unitPriceMeta
                                    }

                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    editLineTarget = EditLineTarget(prod, line, autoFocusPrice = false)
                                                },
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                // Guidelines §8 #2: name wraps, never truncated, never duplicates pack size
                                                Text(
                                                    text = cleanDisplayProductName(prod.feedName),
                                                    style = TextStyle(
                                                        fontSize = 15.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        lineHeight = 22.sp
                                                    ).forBilingualText(prod.feedName),
                                                    color = KwText
                                                )
                                                Text(
                                                    text = fullRateSub,
                                                    style = TextStyle(
                                                        fontSize = 13.sp,
                                                        fontFeatureSettings = TabularNumsFeature
                                                    ),
                                                    color = KwTextSecondary
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = CurrencyUtils.formatInr(breakdown.lineTotal, false),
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

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Surface(
                                                onClick = {
                                                    editLineTarget = EditLineTarget(prod, line, autoFocusPrice = false)
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = KwRaised,
                                                border = BorderStroke(1.dp, KwBorder),
                                                shadowElevation = 0.dp,
                                                modifier = Modifier.defaultMinSize(minHeight = KwTokens.MIN_TAP_AREA_DP.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = breakdown.unitOption.label,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = KwText
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Default.KeyboardArrowDown,
                                                        contentDescription = null,
                                                        tint = KwTextSecondary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }

                                            KwBillStepper(
                                                quantityText = breakdown.quantity.stripTrailingZeros().toPlainString(),
                                                onDecrement = { billingViewModel.decrementOrRemoveProduct(prod) },
                                                onIncrement = {
                                                    billingViewModel.addOrIncrementProduct(
                                                        prod = prod,
                                                        rateConfig = liveConfig,
                                                        soldDespiteZeroStock = line.soldDespiteZeroStock
                                                    )
                                                },
                                                onQuantityClick = {
                                                    editLineTarget = EditLineTarget(prod, line, autoFocusPrice = false)
                                                }
                                            )
                                        }

                                        if (exceedsStock) {
                                            Text(
                                                text = tr("Only $stockRemainingLabel in stock", "स्टॉक में केवल $stockRemainingLabel बचा है"),
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = KwUdhari
                                            )
                                        }

                                        if (rateChanged) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = tr("Price changed since you added this", "जोड़ने के बाद भाव बदल गया है"),
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = KwUdhari,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = tr("Update", "अपडेट करें"),
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = KwPrimary,
                                                    modifier = Modifier.clickable {
                                                        val liveOptions = buildBillUnitOptions(prod, liveConfig)
                                                        val liveOpt = liveOptions.firstOrNull { it.unitType == line.unitType } ?: liveOptions.first()
                                                        val lineIdx = cartLines.indexOfFirst { it.id == line.id }
                                                        if (lineIdx >= 0) {
                                                            cartLines[lineIdx] = line.copy(
                                                                snapshotUnitRate = liveOpt.ratePerUnit,
                                                                unitPriceOverrideStr = ""
                                                            )
                                                        }
                                                    }
                                                )
                                            }
                                        }

                                        if (idx < detailedLines.lastIndex) {
                                            HorizontalDivider(thickness = 1.dp, color = KwBorder)
                                        }
                                    }
                                }
                            }
                        }

                        KwSecondaryButton(
                            text = tr("Add items", "सामान जोड़ें"),
                            leadingIcon = Icons.Default.Add,
                            onClick = { showAddItemsSheet = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("step1_add_items_btn")
                        )
                    }
                }
            }

            // =================================================================
            // 3. EXTRA CHARGES CARD (Inline on Screen 1, collapsible — §3)
            // =================================================================
            item(key = "v2_extra_charges_card") {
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
                                    text = tr("Extra charges", "अतिरिक्त शुल्क"),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwText
                                )
                                Text(
                                    text = if (showExtraCharges) {
                                        tr("Shipping, bill discount", "भाड़ा, बिल छूट")
                                    } else {
                                        tr("Shipping, discount", "भाड़ा, छूट")
                                    },
                                    fontSize = 12.5.sp,
                                    color = KwTextSecondary
                                )
                            }
                            Text(
                                text = if (showExtraCharges) tr("Hide", "छुपाएं") else tr("+ Add", "+ जोड़ें"),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwPrimary,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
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
                                                billingViewModel.setShippingStr(raw)
                                            }
                                        },
                                        placeholder = "0",
                                        prefixText = "₹",
                                        keyboardType = KeyboardType.Number,
                                        isTabular = true,
                                        modifier = Modifier.testTag("bill_shipping_input")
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
                                        options = listOf("₹", "%"),
                                        selectedIndex = if (billDiscountMode == ItemDiscountMode.RUPEE) 0 else 1,
                                        onSelect = { idx ->
                                            billingViewModel.setBillDiscountMode(
                                                if (idx == 0) ItemDiscountMode.RUPEE else ItemDiscountMode.PERCENT
                                            )
                                        }
                                    )
                                    KwBillFocusInputBox(
                                        value = billDiscountStr,
                                        onValueChange = { raw ->
                                            if (raw.isEmpty() || raw.matches(Regex("^\\d*\\.?\\d*$"))) {
                                                billingViewModel.setBillDiscountStr(raw)
                                            }
                                        },
                                        placeholder = "0",
                                        prefixText = if (billDiscountMode == ItemDiscountMode.RUPEE) "₹" else "%",
                                        keyboardType = KeyboardType.Number,
                                        isTabular = true,
                                        modifier = Modifier.testTag("bill_discount_input")
                                    )
                                }

                                // Raised Breakdown card (§3)
                                Surface(
                                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                                    color = KwRaised,
                                    border = BorderStroke(1.dp, KwBorder),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        InlineBreakdownRow(
                                            tr("Items", "सामान"),
                                            CurrencyUtils.formatInr(billSummary.itemsSubtotal, false)
                                        )
                                        if (billSummary.shippingRupees > BigDecimal.ZERO) {
                                            InlineBreakdownRow(
                                                tr("+ Shipping", "+ भाड़ा"),
                                                CurrencyUtils.formatInr(billSummary.shippingRupees, false)
                                            )
                                        }
                                        if (billSummary.billDiscountRupees > BigDecimal.ZERO) {
                                            val pctSuffix = billSummary.billDiscountPercentApplied?.let {
                                                " (${it.stripTrailingZeros().toPlainString()}%)"
                                            } ?: ""
                                            InlineBreakdownRow(
                                                tr("− Discount$pctSuffix", "− छूट$pctSuffix"),
                                                "−${CurrencyUtils.formatInr(billSummary.billDiscountRupees, false)}"
                                            )
                                        }
                                        if (gstEnabled && billSummary.gstTaxRupees > BigDecimal.ZERO) {
                                            InlineBreakdownRow(
                                                if (billSummary.gstInclusive) tr("Incl. GST (5%)", "GST सहित (5%)") else tr("+ GST (5%)", "+ GST (5%)"),
                                                CurrencyUtils.formatInr(billSummary.gstTaxRupees, false)
                                            )
                                            if (showGstSplitOnBills) {
                                                val cgst = billSummary.gstTaxRupees.divide(BigDecimal("2"), 2, RoundingMode.HALF_UP)
                                                val sgst = billSummary.gstTaxRupees.subtract(cgst)
                                                InlineBreakdownRow(
                                                    tr("CGST · SGST", "CGST · SGST"),
                                                    "${CurrencyUtils.formatInr(cgst, true)} · ${CurrencyUtils.formatInr(sgst, true)}"
                                                )
                                            }
                                        }
                                        if (billSummary.roundOffRupees.compareTo(BigDecimal.ZERO) != 0) {
                                            val sign = if (billSummary.roundOffRupees > BigDecimal.ZERO) "+ " else "− "
                                            InlineBreakdownRow(
                                                tr("Round off", "राउंड ऑफ"),
                                                "$sign${CurrencyUtils.formatInr(billSummary.roundOffRupees.abs(), true)}"
                                            )
                                        }
                                        HorizontalDivider(thickness = 1.dp, color = KwBorder)
                                        InlineBreakdownRow(
                                            tr("Bill amount", "कुल बिल राशि"),
                                            CurrencyUtils.formatInr(billSummary.billAmount, false),
                                            bold = true
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =================================================================
            // 4. PAYMENT CARD (Inline on Screen 1 — §3)
            // =================================================================
            item(key = "v2_payment_card") {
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = tr("PAYMENT", "भुगतान"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                            color = KwTextSecondary
                        )

                        val payOptions = if (isWalkInCash) {
                            listOf(tr("Cash", "नकद"), tr("Online", "ऑनलाइन"))
                        } else {
                            listOf(
                                tr("Unpaid", "उधार"),
                                tr("Cash", "नकद"),
                                tr("Online", "ऑनलाइन"),
                                tr("Payer", "पेयर")
                            )
                        }
                        val selectedPayIdx = if (isWalkInCash) {
                            if (paymentType == BillPaymentType.ONLINE) 1 else 0
                        } else {
                            when (paymentType) {
                                BillPaymentType.UNPAID -> 0
                                BillPaymentType.CASH -> 1
                                BillPaymentType.ONLINE -> 2
                                BillPaymentType.PAYER -> 3
                            }
                        }

                        KwSegmentedControl(
                            options = payOptions,
                            selectedIndex = selectedPayIdx,
                            onSelect = { idx ->
                                val nextType = if (isWalkInCash) {
                                    if (idx == 1) BillPaymentType.ONLINE else BillPaymentType.CASH
                                } else {
                                    when (idx) {
                                        0 -> BillPaymentType.UNPAID
                                        1 -> BillPaymentType.CASH
                                        2 -> BillPaymentType.ONLINE
                                        else -> BillPaymentType.PAYER
                                    }
                                }
                                billingViewModel.setPaymentType(nextType, billSummary.billAmount)
                            },
                            optionTestTags = if (isWalkInCash) {
                                listOf("pay_mode_cash", "pay_mode_online")
                            } else {
                                listOf("pay_mode_unpaid", "pay_mode_cash", "pay_mode_online", "pay_mode_payer")
                            }
                        )

                        if (isPayerMode) {
                            // =========================================================
                            // PAYER MODE (§2.2): Show ONLY Payer row, Payer pays,
                            // Customer pays the rest (if split), Limit line, Summary.
                            // =========================================================
                            // 1. Payer row (reuses Select customer component + 44dp Change button)
                            if (liveSelectedPayer == null) {
                                Surface(
                                    onClick = { showSelectPayerSheet = true },
                                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                                    color = KwRaised,
                                    border = BorderStroke(1.dp, KwBorder),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = KwTokens.INPUT_HEIGHT_DP.dp)
                                        .testTag("select_payer_trigger")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = null,
                                            tint = KwTextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = tr("Select payer", "पेयर चुनें"),
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = KwTextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                                    color = KwRaised.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, KwBorder),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("selected_payer_row")
                                ) {
                                    KwBillCustomerRow(
                                        customer = liveSelectedPayer,
                                        isOverdue = isSelectedPayerOverdue,
                                        onClick = { showSelectPayerSheet = true },
                                        changeButtonLabel = tr("Change", "बदलें")
                                    )
                                }
                            }

                            // 2. Payer pays amount field (defaults to full bill total)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = tr("Payer pays", "पेयर भुगतान राशि"),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwText
                                )
                                KwBillFocusInputBox(
                                    value = payerAmountStr,
                                    onValueChange = { raw ->
                                        if (raw.isEmpty() || raw.matches(Regex("^\\d*\\.?\\d*$"))) {
                                            billingViewModel.setPayerAmountStr(raw)
                                        }
                                    },
                                    placeholder = "0",
                                    prefixText = "₹",
                                    keyboardType = KeyboardType.Number,
                                    isTabular = true,
                                    modifier = Modifier.testTag("payer_amount_input")
                                )
                                if (payerExceedsBill) {
                                    Text(
                                        text = tr("More than the bill amount.", "राशि बिल से अधिक है।"),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = KwUdhari
                                    )
                                }
                            }

                            // 3. Customer pays the rest (ONLY shown if payer amount < bill total)
                            if (billSummary.billAmount > BigDecimal.ZERO && payerAmountVal < billSummary.billAmount && !payerExceedsBill) {
                                val customerFirstName = liveSelectedCustomer?.name?.trim()?.ifBlank { tr("Customer", "ग्राहक") }
                                    ?: tr("Customer", "ग्राहक")
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.testTag("payer_customer_rest_section")
                                ) {
                                    Text(
                                        text = tr(
                                            "$customerFirstName pays the rest · ${CurrencyUtils.formatInr(customerRestAmount, false)}",
                                            "$customerFirstName शेष भुगतान करेंगे · ${CurrencyUtils.formatInr(customerRestAmount, false)}"
                                        ),
                                        style = TextStyle(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = TabularNumsFeature
                                        ),
                                        color = KwText
                                    )
                                    KwSegmentedControl(
                                        options = listOf(
                                            tr("Cash", "नकद"),
                                            tr("Online", "ऑनलाइन"),
                                            tr("Unpaid", "उधार")
                                        ),
                                        selectedIndex = when (payerRestMode) {
                                            PayerRestPaymentMode.CASH -> 0
                                            PayerRestPaymentMode.ONLINE -> 1
                                            PayerRestPaymentMode.UNPAID -> 2
                                        },
                                        onSelect = { idx ->
                                            val mode = when (idx) {
                                                0 -> PayerRestPaymentMode.CASH
                                                1 -> PayerRestPaymentMode.ONLINE
                                                else -> PayerRestPaymentMode.UNPAID
                                            }
                                            billingViewModel.setPayerRestMode(mode)
                                        },
                                        optionTestTags = listOf("payer_rest_cash", "payer_rest_online", "payer_rest_unpaid")
                                    )

                                    if (payerRestMode == PayerRestPaymentMode.ONLINE && customerRestAmount > BigDecimal.ZERO) {
                                        com.example.ui.upi.OnlineUpiPaymentSection(
                                            accounts = savedUpiAccounts,
                                            selectedAccount = activeBillUpiAccount,
                                            needsDeviceDefaultSelection = billUpiResolution is com.example.upi.ActiveUpiResolution.NeedsDeviceDefaultSelection && billUpiOverrideId == null,
                                            amount = customerRestAmount,
                                            onChangeUpiClick = {
                                                billUpiPickerIsDefault = billUpiResolution is com.example.upi.ActiveUpiResolution.NeedsDeviceDefaultSelection && billUpiOverrideId == null
                                                openQrAfterUpiPick = false
                                                showBillUpiPicker = true
                                            },
                                            onAddUpiClick = { showBillAddUpiForm = true },
                                            onShowQrClick = {
                                                billScanToPayAmount = customerRestAmount
                                                if (activeBillUpiAccount == null && savedUpiAccounts.isNotEmpty()) {
                                                    billUpiPickerIsDefault = true
                                                    openQrAfterUpiPick = true
                                                    showBillUpiPicker = true
                                                } else {
                                                    showBillScanToPayQr = true
                                                }
                                            }
                                        )
                                    }
                                }
                            }

                            // 4. Limit line (ONLY shown if payer has a limit set, BEFORE this bill is added)
                            if (!payerLimitLine.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("payer_limit_line"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = null,
                                        tint = KwTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = payerLimitLine,
                                        style = TextStyle(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            fontFeatureSettings = TabularNumsFeature
                                        ),
                                        color = KwTextSecondary
                                    )
                                }
                            }

                            // 5. Small summary at bottom: Total, Payer, Customer
                            Surface(
                                shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                                color = KwRaised,
                                border = BorderStroke(1.dp, KwBorder),
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("payer_split_summary")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    InlineBreakdownRow(
                                        label = tr("Total", "कुल"),
                                        value = CurrencyUtils.formatInr(billSummary.billAmount, false),
                                        bold = true
                                    )
                                    val payerLabel = liveSelectedPayer?.name?.let { "${tr("Payer", "पेयर")} ($it)" }
                                        ?: tr("Payer", "पेयर")
                                    InlineBreakdownRow(
                                        label = payerLabel,
                                        value = CurrencyUtils.formatInr(payerAmountVal.min(billSummary.billAmount), false)
                                    )
                                    val customerRestSuffix = if (customerRestAmount > BigDecimal.ZERO) {
                                        val modeWord = when (payerRestMode) {
                                            PayerRestPaymentMode.CASH -> tr("Cash", "नकद")
                                            PayerRestPaymentMode.ONLINE -> tr("Online", "ऑनलाइन")
                                            PayerRestPaymentMode.UNPAID -> tr("Unpaid", "उधार")
                                        }
                                        " · $modeWord"
                                    } else ""
                                    InlineBreakdownRow(
                                        label = "${tr("Customer", "ग्राहक")}$customerRestSuffix",
                                        value = CurrencyUtils.formatInr(customerRestAmount, false)
                                    )
                                }
                            }
                        } else if (paymentType == BillPaymentType.UNPAID && !isWalkInCash) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = tr("Due date · optional", "भुगतान तारीख़ · वैकल्पिक"),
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
                                        selected = promiseDateMillis != null && kotlin.math.abs(promiseDateMillis!! - in7Days) < 86_400_000L,
                                        onClick = { billingViewModel.setPromiseDate(in7Days) }
                                    )
                                    KwFilterChip(
                                        label = tr("In 15 days", "15 दिन में"),
                                        selected = promiseDateMillis != null && kotlin.math.abs(promiseDateMillis!! - in15Days) < 86_400_000L,
                                        onClick = { billingViewModel.setPromiseDate(in15Days) }
                                    )
                                    KwFilterChip(
                                        label = if (promiseDateMillis != null) {
                                            "Due ${promiseShortFmt.format(Date(promiseDateMillis!!))}"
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
                                                    billingViewModel.setPromiseDate(chosen.timeInMillis)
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
                            // Cash or Online: Received field + Full / Half quick-fill chips
                            val fullBillStr = billSummary.billAmount.setScale(0, RoundingMode.HALF_UP).toPlainString()
                            val halfBill = billSummary.billAmount.divide(BigDecimal("2"), 0, RoundingMode.HALF_UP)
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
                                            billingViewModel.setCustomPaidAmount(raw)
                                        }
                                    },
                                    placeholder = "0",
                                    prefixText = "₹",
                                    keyboardType = KeyboardType.Number,
                                    enabled = !isWalkInCash,
                                    isTabular = true,
                                    modifier = Modifier.testTag("paid_amount_input")
                                )

                                if (!isWalkInCash && billSummary.billAmount > BigDecimal.ZERO) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        KwFilterChip(
                                            label = tr(
                                                "Full ${CurrencyUtils.formatInr(billSummary.billAmount, false)}",
                                                "पूरा ${CurrencyUtils.formatInr(billSummary.billAmount, false)}"
                                            ),
                                            selected = paidAmountStr == fullBillStr,
                                            onClick = { billingViewModel.setCustomPaidAmount(fullBillStr) }
                                        )
                                        KwFilterChip(
                                            label = tr(
                                                "Half ${CurrencyUtils.formatInr(halfBill, false)}",
                                                "आधा ${CurrencyUtils.formatInr(halfBill, false)}"
                                            ),
                                            selected = paidAmountStr == halfBillStr,
                                            onClick = { billingViewModel.setCustomPaidAmount(halfBillStr) }
                                        )
                                    }
                                }

                                if (billSummary.receivedExceedsBill) {
                                    Text(
                                        text = tr("More than the bill amount.", "प्राप्त राशि बिल से अधिक है।"),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = KwUdhari
                                    )
                                }

                                if (paymentType == BillPaymentType.ONLINE) {
                                    val onlineQrAmount = if (isWalkInCash) billSummary.billAmount else rawReceivedInput
                                    com.example.ui.upi.OnlineUpiPaymentSection(
                                        accounts = savedUpiAccounts,
                                        selectedAccount = activeBillUpiAccount,
                                        needsDeviceDefaultSelection = billUpiResolution is com.example.upi.ActiveUpiResolution.NeedsDeviceDefaultSelection && billUpiOverrideId == null,
                                        amount = onlineQrAmount,
                                        onChangeUpiClick = {
                                            billUpiPickerIsDefault = billUpiResolution is com.example.upi.ActiveUpiResolution.NeedsDeviceDefaultSelection && billUpiOverrideId == null
                                            openQrAfterUpiPick = false
                                            showBillUpiPicker = true
                                        },
                                        onAddUpiClick = { showBillAddUpiForm = true },
                                        onShowQrClick = {
                                            billScanToPayAmount = onlineQrAmount
                                            if (activeBillUpiAccount == null && savedUpiAccounts.isNotEmpty()) {
                                                billUpiPickerIsDefault = true
                                                openQrAfterUpiPick = true
                                                showBillUpiPicker = true
                                            } else {
                                                showBillScanToPayQr = true
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        // Balance due + Credit guard (hidden in Payer mode and when Balance due == ₹0!)
                        if (!isWalkInCash && !isPayerMode && billSummary.balanceDue > BigDecimal.ZERO) {
                            HorizontalDivider(thickness = 1.dp, color = KwBorder)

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
                                    text = CurrencyUtils.formatInr(billSummary.balanceDue, false),
                                    style = TextStyle(
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = TabularNumsFeature
                                    ),
                                    color = KwText // Never ruby!
                                )
                            }

                            // Credit Guard line (§3: quiet info by default, terracotta warning only when needed, NEVER ruby)
                            if (creditGuard != null && creditGuard.level != CreditGuardLevel.NONE) {
                                when (creditGuard.level) {
                                    CreditGuardLevel.QUIET_INFO -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Info,
                                                contentDescription = null,
                                                tint = KwTextSecondary,
                                                modifier = Modifier
                                                    .padding(top = 2.dp)
                                                    .size(16.dp)
                                            )
                                            Text(
                                                text = creditGuard.message,
                                                style = TextStyle(
                                                    fontSize = 13.sp,
                                                    lineHeight = 19.sp,
                                                    fontFeatureSettings = TabularNumsFeature
                                                ).forBilingualText(creditGuard.message),
                                                color = KwTextSecondary
                                            )
                                        }
                                    }

                                    CreditGuardLevel.WARNING, CreditGuardLevel.HARD_BLOCK -> {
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
                                                Row(
                                                    verticalAlignment = Alignment.Top,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Warning,
                                                        contentDescription = null,
                                                        tint = KwUdhari,
                                                        modifier = Modifier
                                                            .padding(top = 2.dp)
                                                            .size(16.dp)
                                                    )
                                                    Text(
                                                        text = creditGuard.message,
                                                        style = TextStyle(
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            lineHeight = 19.sp,
                                                            fontFeatureSettings = TabularNumsFeature
                                                        ).forBilingualText(creditGuard.message),
                                                        color = KwUdhari
                                                    )
                                                }
                                                if (creditGuard.level == CreditGuardLevel.HARD_BLOCK && billSummary.amountNeededToStayUnderLimit > BigDecimal.ZERO) {
                                                    KwSecondaryButton(
                                                        text = tr(
                                                            "Pay ${CurrencyUtils.formatInr(billSummary.amountNeededToStayUnderLimit, false)} now",
                                                            "अभी ${CurrencyUtils.formatInr(billSummary.amountNeededToStayUnderLimit, false)} जमा करें"
                                                        ),
                                                        onClick = {
                                                            billingViewModel.setPaymentType(BillPaymentType.CASH, billSummary.billAmount)
                                                            billingViewModel.setCustomPaidAmount(
                                                                billSummary.amountNeededToStayUnderLimit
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

                                    CreditGuardLevel.NONE -> Unit
                                }
                            }
                        }
                    }
                }
            }

            // =================================================================
            // 5. PRIVATE NOTES ROW (Dashed, never printed or shared — §3)
            // =================================================================
            item(key = "v2_private_notes_row") {
                if (!showNotesSection) {
                    KwBillDashedRowButton(
                        text = tr("Add notes or photos · private", "नोट या फ़ोटो जोड़ें · निजी"),
                        icon = Icons.AutoMirrored.Filled.NoteAdd,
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
                                .padding(16.dp),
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
                                    text = tr("Not printed or shared", "बिल पर नहीं दिखेगा"),
                                    fontSize = 12.sp,
                                    color = KwTextMuted
                                )
                            }
                            KwBillFocusInputBox(
                                value = privateNotes,
                                onValueChange = { billingViewModel.setPrivateNotes(it) },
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
                                    TextButton(onClick = { billingViewModel.setNotePhotoUri(null) }) {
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

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    // =========================================================================
    // SHEETS 1a, 1b, 1c & DIALOGS (Unchanged from v1 per §4)
    // =========================================================================

    if (showSelectCustomerSheet) {
        SelectCustomerSheet(
            customers = customers,
            overdueCustomerIds = overdueCustomerIds,
            onSelectCustomer = { customer ->
                billingViewModel.selectCustomer(customer)
                showSelectCustomerSheet = false
            },
            onAddNewCustomer = {
                showSelectCustomerSheet = false
                showAddCustomerScreen = true
            },
            onDismiss = { showSelectCustomerSheet = false }
        )
    }

    if (showSelectPayerSheet) {
        val payerLimitsByCustomerId = remember(customers, liveSelectedCustomer?.id, allSales, effectiveBillDateMillis) {
            customers.associate { candidate ->
                candidate.id to PayerLogic.computeSheetLimitLeftAmount(
                    candidate = candidate,
                    targetCustomerId = liveSelectedCustomer?.id,
                    allSales = allSales,
                    nowMillis = effectiveBillDateMillis
                )
            }
        }
        SelectCustomerSheet(
            customers = customers,
            overdueCustomerIds = overdueCustomerIds,
            onSelectCustomer = { payer ->
                billingViewModel.selectPayer(payer)
                showSelectPayerSheet = false
            },
            onDismiss = { showSelectPayerSheet = false },
            showAddNewCustomer = false,
            title = tr("Select payer", "पेयर चुनें"),
            excludeCustomerId = liveSelectedCustomer?.id,
            limitLeftByCustomerId = payerLimitsByCustomerId
        )
    }

    // Payer limit warning dialog (§2.3: warns, never blocks)
    activePayerLimitWarning?.let { warning ->
        AlertDialog(
            onDismissRequest = { activePayerLimitWarning = null },
            containerColor = KwCard,
            title = {
                Text(
                    text = warning.title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwText
                )
            },
            text = {
                Text(
                    text = warning.body,
                    style = TextStyle(
                        fontSize = 14.5.sp,
                        lineHeight = 21.sp,
                        fontFeatureSettings = TabularNumsFeature
                    ),
                    color = KwTextSecondary
                )
            },
            confirmButton = {
                KwPrimaryButton(
                    text = tr("Change amount", "राशि बदलें"),
                    onClick = { activePayerLimitWarning = null },
                    modifier = Modifier.testTag("payer_limit_warning_change_btn")
                )
            },
            dismissButton = {
                KwSecondaryButton(
                    text = tr("Continue anyway", "फिर भी जारी रखें"),
                    onClick = {
                        activePayerLimitWarning = null
                        executeSaveBill()
                    },
                    modifier = Modifier.testTag("payer_limit_warning_continue_btn")
                )
            }
        )
    }

    if (showAddItemsSheet) {
        AddItemsSheet(
            products = activeProducts,
            cartLines = cartLines,
            rateConfigProvider = rateConfigProvider,
            detailedLines = detailedLines,
            onIncrementProduct = { prod, allowZero ->
                billingViewModel.addOrIncrementProduct(
                    prod = prod,
                    rateConfig = rateConfigProvider(prod),
                    soldDespiteZeroStock = allowZero
                )
            },
            onDecrementProduct = { prod ->
                billingViewModel.decrementOrRemoveProduct(prod)
            },
            onEditProductLine = { prod, focusPrice ->
                val existing = cartLines.firstOrNull { it.productId == prod.id }
                showAddItemsSheet = false
                editLineTarget = EditLineTarget(prod, existing, autoFocusPrice = focusPrice)
            },
            onDismiss = { showAddItemsSheet = false }
        )
    }

    editLineTarget?.let { target ->
        val rateConfig = rateConfigProvider(target.product)
        EditItemLineSheet(
            product = target.product,
            existingLine = target.existingLine,
            rateConfig = rateConfig,
            canOverrideRate = canOverrideRate,
            gstEnabled = gstEnabled,
            autoFocusPrice = target.autoFocusPrice,
            onSaveLine = { updatedLine ->
                val idx = cartLines.indexOfFirst { it.productId == updatedLine.productId }
                if (idx >= 0) {
                    cartLines[idx] = updatedLine
                } else {
                    cartLines.add(updatedLine)
                }
                editLineTarget = null
            },
            onRemoveLine = if (target.existingLine != null) {
                {
                    val removedLine = target.existingLine
                    val removedIndex = cartLines.indexOfFirst { it.id == removedLine.id }
                    if (removedIndex >= 0) {
                        cartLines.removeAt(removedIndex)
                    }
                    editLineTarget = null
                    val removedMsg = if (isHindiUi) {
                        "${target.product.feedName} हटाया गया"
                    } else {
                        "Removed ${target.product.feedName}"
                    }
                    scope.launch {
                        val res = snackbarHostState.showSnackbar(
                            message = removedMsg,
                            actionLabel = msgUndoLabel,
                            duration = SnackbarDuration.Short
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            val restoreIdx = removedIndex.coerceIn(0, cartLines.size)
                            cartLines.add(restoreIdx, removedLine)
                        }
                    }
                }
            } else null,
            onDismiss = { editLineTarget = null }
        )
    }

    if (showDiscardSheet) {
        DiscardBillConfirmSheet(
            itemCount = cartLines.size,
            onKeepEditing = { showDiscardSheet = false },
            onDiscard = {
                showDiscardSheet = false
                billingViewModel.resetBillForNewEntry()
                onBack()
            }
        )
    }

    if (showEditHeaderDialog) {
        EditBillHeaderDialog(
            currentBillNumber = effectiveBillNumber,
            currentDateMillis = effectiveBillDateMillis,
            onSave = { billNo, dateMs ->
                billingViewModel.setCustomBillNumber(billNo)
                billingViewModel.setCustomBillDateMillis(dateMs)
                showEditHeaderDialog = false
            },
            onDismiss = { showEditHeaderDialog = false }
        )
    }

    if (showBillUpiPicker && savedUpiAccounts.isNotEmpty()) {
        com.example.ui.upi.SelectUpiAccountSheet(
            accounts = savedUpiAccounts,
            selectedAccountId = activeBillUpiAccount?.id,
            deviceDefaultId = deviceDefaultUpiId,
            isSettingDeviceDefault = billUpiPickerIsDefault,
            onSelect = { picked ->
                if (billUpiPickerIsDefault) {
                    com.example.upi.UpiDevicePrefs.setDefaultUpiAccountId(context, picked.id)
                    deviceDefaultUpiId = picked.id
                }
                billUpiOverrideId = picked.id
                showBillUpiPicker = false
                if (openQrAfterUpiPick) {
                    openQrAfterUpiPick = false
                    showBillScanToPayQr = true
                }
            },
            onAddNewUpiId = {
                showBillUpiPicker = false
                openQrAfterUpiPick = false
                showBillAddUpiForm = true
            },
            onDismiss = {
                showBillUpiPicker = false
                openQrAfterUpiPick = false
            }
        )
    }

    if (showBillAddUpiForm) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showBillAddUpiForm = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            com.example.ui.upi.AddOrEditUpiIdScreen(
                existingAccounts = savedUpiAccounts,
                editingAccount = null,
                isCurrentlyDefault = false,
                defaultPayeeNameHint = shopName,
                onSave = { label, upiId, payeeName, makeDefault ->
                    val result = com.example.upi.UpiQrLogic.saveUpiAccount(
                        accounts = savedUpiAccounts,
                        currentDefaultId = deviceDefaultUpiId,
                        editingId = null,
                        label = label,
                        upiId = upiId,
                        payeeName = payeeName,
                        makeDefault = makeDefault,
                        nowMillis = System.currentTimeMillis(),
                        newId = "upi_${java.util.UUID.randomUUID().toString().take(8)}"
                    )
                    com.example.upi.UpiDevicePrefs.setDefaultUpiAccountId(context, result.deviceDefaultId)
                    deviceDefaultUpiId = result.deviceDefaultId
                    billUpiOverrideId = result.affectedAccount?.id
                    scope.launch { repository.saveUpiAccounts(result.accounts) }
                    showBillAddUpiForm = false
                },
                onBack = { showBillAddUpiForm = false }
            )
        }
    }

    if (showBillScanToPayQr) {
        val customerLabel = if (isWalkInCash) "Walk-in" else liveSelectedCustomer?.name.orEmpty()
        val qrSubtitle = if (customerLabel.isNotBlank()) {
            "Bill #$effectiveBillNumber · $customerLabel"
        } else {
            "Bill #$effectiveBillNumber"
        }
        com.example.ui.upi.ScanToPayQrScreen(
            subtitle = qrSubtitle,
            amount = billScanToPayAmount,
            accounts = savedUpiAccounts,
            initialAccountId = activeBillUpiAccount?.id,
            defaultPayeeNameHint = shopName,
            onSaveAccounts = { updatedAccounts, newDefaultId ->
                com.example.upi.UpiDevicePrefs.setDefaultUpiAccountId(context, newDefaultId)
                deviceDefaultUpiId = newDefaultId
                scope.launch { repository.saveUpiAccounts(updatedAccounts) }
            },
            onPaymentReceived = {
                showBillScanToPayQr = false
                if (isPayerMode && liveSelectedPayer != null && liveSelectedCustomer != null && payerLimitStatus != null) {
                    val warning = PayerLogic.evaluatePayerLimitWarning(
                        payer = liveSelectedPayer,
                        customer = liveSelectedCustomer,
                        newPayerAmount = payerAmountVal,
                        status = payerLimitStatus
                    )
                    if (warning != null) {
                        activePayerLimitWarning = warning
                    } else {
                        executeSaveBill()
                    }
                } else {
                    executeSaveBill()
                }
            },
            onDismiss = {
                // Leaving without pressing Payment received saves NOTHING!
                showBillScanToPayQr = false
            }
        )
    }
    }
}

@Composable
private fun InlineBreakdownRow(label: String, value: String, bold: Boolean = false) {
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
                fontSize = if (bold) 15.5.sp else 13.5.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
                fontFeatureSettings = TabularNumsFeature
            ),
            color = KwText
        )
    }
}
