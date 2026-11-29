package com.example.ui.billing

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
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
import com.example.model.BillData
import com.example.model.BillItem
import com.example.model.Customer
import com.example.model.Permission
import com.example.model.Product
import com.example.model.User
import com.example.model.can
import com.example.reminder.ReminderScheduler
import com.example.ui.components.KwPrimaryButton
import com.example.ui.components.KwSecondaryButton
import com.example.ui.components.KwSegmentedControl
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
import com.example.util.BillGenerator
import com.example.util.CurrencyUtils
import com.example.util.ShopAnalytics
import com.example.util.tr
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class NewSaleBillStep {
    EDIT,
    REVIEW,
    SAVED
}

private data class EditLineTarget(
    val product: Product,
    val existingLine: BillCartLine?,
    val autoFocusPrice: Boolean
)

/**
 * KhataWise New Sale Bill (Guidelines v1.0):
 * 1. New sale bill (Step 1)
 * 2. Select customer sheet (Sheet 2) + existing Add/Edit Customer screen
 * 3. Add items sheet (Sheet 3)
 * 4. Edit item line sheet (Sheet 4)
 * 5. Review & pay (Step 5)
 * 6. Saved & share with 5-second Undo + UPI QR (Step 6)
 */
@Composable
fun BillingScreen(
    repository: CattleFeedRepository,
    currentUser: User?,
    onBack: () -> Unit,
    billingViewModel: BillingViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val products by repository.allProducts.collectAsState(initial = emptyList())
    val customers by repository.allCustomers.collectAsState(initial = emptyList())
    val allSales by repository.allSales.collectAsState(initial = emptyList())
    val allPayments by repository.allPayments.collectAsState(initial = emptyList())
    val settings by repository.settingsFlow.collectAsState(initial = null)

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
    val privateNotes by billingViewModel.privateNotes.collectAsState()
    val notePhotoUri by billingViewModel.notePhotoUri.collectAsState()
    val generatedBill by billingViewModel.generatedBill.collectAsState()
    val lastSavedSaleIds by billingViewModel.lastSavedSaleIds.collectAsState()
    val lastSavedCustomerId by billingViewModel.lastSavedCustomerId.collectAsState()
    val cartLines = billingViewModel.cartLines

    var currentStep by remember { mutableStateOf(NewSaleBillStep.EDIT) }
    var showSelectCustomerSheet by remember { mutableStateOf(false) }
    var showAddItemsSheet by remember { mutableStateOf(false) }
    var editLineTarget by remember { mutableStateOf<EditLineTarget?>(null) }
    var showDiscardSheet by remember { mutableStateOf(false) }
    var showEditHeaderDialog by remember { mutableStateOf(false) }
    var showAddCustomerScreen by remember { mutableStateOf(false) }
    var showVoiceScreen by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val canOverrideRate = can(currentUser?.role, Permission.OVERRIDE_BILL_RATE)
    val canViewFullCustomer = can(currentUser?.role, Permission.VIEW_CUSTOMER_FULL)
    val gstEnabled = settings?.shopGstin?.isNotBlank() == true
    val shopName = settings?.shopName?.ifBlank { "KhataWise" } ?: "KhataWise"
    val shopUpiId = settings?.shopUpiId.orEmpty()

    // Active products ranked by sales frequency (most sold first, then A–Z)
    val activeProducts = remember(products, allSales) {
        val active = products.filter { !it.isDeleted }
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

    // Keep selectedCustomer synced with latest Room snapshot
    val liveSelectedCustomer = remember(selectedCustomer, customers) {
        val id = selectedCustomer?.id ?: return@remember null
        customers.firstOrNull { it.id == id } ?: selectedCustomer
    }
    val isSelectedCustomerOverdue = liveSelectedCustomer?.id?.let { overdueCustomerIds.contains(it) } == true

    val rateConfigProvider: (Product) -> com.example.ui.rates.RateCardDisplayConfig = remember(context) {
        { prod -> loadProductRateDisplayConfig(context, prod) }
    }

    val detailedLines = billingViewModel.calculateDetailedCartLines(
        activeProducts = activeProducts,
        actorRole = currentUser?.role,
        rateConfigProvider = rateConfigProvider
    )

    val itemsSubtotal = detailedLines.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.third.lineTotal) }
    val validLineCount = detailedLines.count { it.third.quantity > BigDecimal.ZERO }
    val hasZeroPriceLine = detailedLines.any { it.third.quantity > BigDecimal.ZERO && it.third.effectiveUnitPrice <= BigDecimal.ZERO }

    val shippingVal = (shippingStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
    val billDiscountVal = (billDiscountStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
    val rawReceivedInput = when {
        isWalkInCash -> itemsSubtotal.add(shippingVal) // exact billAmount handled inside computeBillSummary
        paymentType == BillPaymentType.UNPAID && currentStep == NewSaleBillStep.REVIEW -> BigDecimal.ZERO
        else -> (paidAmountStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
    }

    val billSummary = computeBillSummary(
        itemsSubtotal = itemsSubtotal,
        shippingRupees = shippingVal,
        billDiscountMode = billDiscountMode,
        billDiscountValue = billDiscountVal,
        gstEnabled = gstEnabled,
        receivedInput = rawReceivedInput,
        isWalkInCash = isWalkInCash,
        customerCurrentUdhari = liveSelectedCustomer?.totalUdhari ?: BigDecimal.ZERO,
        customerCreditLimit = liveSelectedCustomer?.creditLimit ?: BigDecimal.ZERO,
        autoBlockAtLimit = liveSelectedCustomer?.getAutoBlockAtLimit() == true
    )

    // Step 1 footer uses itemsSubtotal directly (before Step 5 extra charges)
    val step1PaidInput = if (isWalkInCash) {
        itemsSubtotal
    } else {
        (paidAmountStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO).min(itemsSubtotal)
    }
    val step1Due = if (isWalkInCash) BigDecimal.ZERO else itemsSubtotal.subtract(step1PaidInput).max(BigDecimal.ZERO)

    val effectiveBillNumber = customBillNumber ?: (settings?.nextBillNumber?.toString() ?: "1001")
    val effectiveBillDateMillis = customBillDateMillis ?: remember { System.currentTimeMillis() }

    val canContinueToReview = canProceedToSaveBill(
        validLineCount = validLineCount,
        isWalkInCash = isWalkInCash,
        selectedCustomer = liveSelectedCustomer,
        hasZeroPriceLine = hasZeroPriceLine,
        isHardBlockedByLimit = false,
        receivedExceedsBill = false,
        isSaving = isSaving
    )

    val canFinalSave = canProceedToSaveBill(
        validLineCount = validLineCount,
        isWalkInCash = isWalkInCash,
        selectedCustomer = liveSelectedCustomer,
        hasZeroPriceLine = hasZeroPriceLine,
        isHardBlockedByLimit = billSummary.isHardBlockedByLimit,
        receivedExceedsBill = billSummary.receivedExceedsBill,
        isSaving = isSaving
    )

    fun handleBackFromStep1() {
        if (cartLines.isNotEmpty()) {
            showDiscardSheet = true
        } else {
            onBack()
        }
    }

    fun buildPreviewBillData(): BillData {
        val cust = liveSelectedCustomer
        return BillData(
            billNumber = effectiveBillNumber,
            date = effectiveBillDateMillis,
            customerName = if (isWalkInCash) "Walk-in Cash" else cust?.name ?: "Customer",
            customerPhone = if (isWalkInCash) "" else cust?.phone.orEmpty(),
            customerVillage = if (isWalkInCash) "Counter Cash" else cust?.village.orEmpty(),
            items = detailedLines.map { (_, prod, breakdown) ->
                BillItem(
                    feedName = prod.feedName,
                    bags = if (breakdown.unitOption.unitType == BillUnitType.BAG) {
                        breakdown.quantity.setScale(0, RoundingMode.HALF_UP).toInt()
                    } else 0,
                    looseKg = if (breakdown.unitOption.unitType == BillUnitType.BAG) BigDecimal.ZERO else breakdown.totalKg,
                    totalKg = breakdown.totalKg,
                    pricePerKg = if (breakdown.totalKg > BigDecimal.ZERO) {
                        breakdown.lineTotal.divide(breakdown.totalKg, 2, RoundingMode.HALF_UP)
                    } else BigDecimal.ZERO,
                    itemTotal = breakdown.lineTotal
                )
            },
            subtotal = billSummary.billAmount,
            paidAmount = billSummary.effectiveReceived,
            udhariAmount = billSummary.balanceDue,
            previousUdhari = if (isWalkInCash) BigDecimal.ZERO else cust?.totalUdhari ?: BigDecimal.ZERO,
            newTotalUdhari = billSummary.newUdhariTotal,
            staffName = currentUser?.name ?: "Admin"
        )
    }

    val msgSelectCustomer = tr("Please select a customer", "कृपया ग्राहक चुनें")
    val msgUnableToSaveBill = tr("Unable to save bill", "बिल सेव नहीं हो सका")
    val msgUndoLabel = tr("Undo", "वापस लें")
    val msgBillUndone = tr("Bill undone. Stock & udhari restored.", "बिल रद्द किया गया। स्टॉक और उधारी वापस हो गए।")
    val isHindiUi = tr("en", "hi") == "hi"

    fun executeFinalSaveBill() {
        if (!canFinalSave) return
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
                    val existingWalkIn = customers.firstOrNull {
                        it.name.equals("Walk-in", ignoreCase = true) ||
                            it.name.equals("Walk-in Cash Customer", ignoreCase = true)
                    }
                    if (existingWalkIn != null) {
                        existingWalkIn
                    } else {
                        val walkIn = Customer(
                            name = "Walk-in",
                            village = "Counter Cash",
                            createdByUserId = currentUser?.id ?: ""
                        )
                        repository.saveCustomer(walkIn, currentUser)
                        walkIn
                    }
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
                    paymentType == BillPaymentType.ONLINE -> "UPI"
                    paymentType == BillPaymentType.UNPAID -> "UDHARI"
                    else -> "CASH"
                }

                val (createdSales, billData) = repository.recordMultiItemSale(
                    customerId = targetCustomer.id,
                    items = saleItems,
                    paidAmount = billSummary.effectiveReceived,
                    soldByUserId = currentUser?.id ?: "admin",
                    performedByRole = currentUser?.role,
                    paymentMode = modeTag,
                    customDateMillis = customBillDateMillis,
                    customBillNumber = customBillNumber,
                    shippingCharge = billSummary.shippingRupees,
                    billDiscountAmount = billSummary.billDiscountRupees,
                    gstTaxAmount = billSummary.gstTaxRupees,
                    allowZeroStock = allowZeroStockAny
                )

                if (!isWalkInCash && billSummary.balanceDue > BigDecimal.ZERO && promiseDateMillis != null && canViewFullCustomer) {
                    val updatedCust = targetCustomer.copy(
                        totalUdhari = billData.newTotalUdhari,
                        promiseDate = promiseDateMillis
                    )
                    repository.saveCustomer(updatedCust, currentUser)
                    ReminderScheduler.schedulePromiseReminder(
                        context = context,
                        customerId = updatedCust.id,
                        customerName = updatedCust.name,
                        udhariAmount = CurrencyUtils.formatInr(billData.newTotalUdhari),
                        promiseDateMillis = promiseDateMillis!!
                    )
                }

                val savedIds = createdSales.map { it.id }
                billingViewModel.setGeneratedBill(billData, savedIds, targetCustomer.id)
                currentStep = NewSaleBillStep.SAVED
                isSaving = false

                // 5-second Undo snackbar per Guidelines v1.0 §2 & §10
                val savedMsg = if (isHindiUi) {
                    "बिल #${billData.billNumber} सेव हुआ"
                } else {
                    "Bill #${billData.billNumber} saved"
                }
                val result = snackbarHostState.showSnackbar(
                    message = savedMsg,
                    actionLabel = msgUndoLabel,
                    duration = SnackbarDuration.Long
                )
                if (result == SnackbarResult.ActionPerformed) {
                    val undone = repository.undoRecentSaleBill(savedIds, targetCustomer.id)
                    if (undone) {
                        billingViewModel.setGeneratedBill(null)
                        currentStep = NewSaleBillStep.REVIEW
                        snackbarHostState.showSnackbar(
                            message = msgBillUndone,
                            duration = SnackbarDuration.Short
                        )
                    }
                }
            } catch (e: Exception) {
                isSaving = false
                Toast.makeText(context, e.message ?: msgUnableToSaveBill, Toast.LENGTH_LONG).show()
            }
        }
    }

    // Full-screen Add New Customer (existing screen unchanged per Guidelines v1.0 §2)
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

    // Full-screen Voice Bill Flow (Guidelines v1.0 §3 & Component Guidelines §15)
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

    // Step 6: Saved confirmation screen
    if (currentStep == NewSaleBillStep.SAVED && generatedBill != null) {
        NewSaleBillSavedScreen(
            bill = generatedBill!!,
            shopName = shopName,
            shopUpiId = shopUpiId,
            paymentType = paymentType,
            snackbarHostState = snackbarHostState,
            onNewBill = {
                billingViewModel.resetBillForNewEntry()
                currentStep = NewSaleBillStep.EDIT
            },
            onDone = {
                billingViewModel.resetBillForNewEntry()
                onBack()
            }
        )
        return
    }

    // Step 5: Review & Pay screen
    if (currentStep == NewSaleBillStep.REVIEW) {
        NewSaleBillReviewScreen(
            billNumberLabel = effectiveBillNumber,
            billDateMillis = effectiveBillDateMillis,
            isWalkInCash = isWalkInCash,
            selectedCustomer = liveSelectedCustomer,
            isCustomerOverdue = isSelectedCustomerOverdue,
            detailedLines = detailedLines,
            shippingStr = shippingStr,
            billDiscountMode = billDiscountMode,
            billDiscountStr = billDiscountStr,
            gstEnabled = gstEnabled,
            paymentType = paymentType,
            paidAmountStr = paidAmountStr,
            promiseDateMillis = promiseDateMillis,
            privateNotes = privateNotes,
            notePhotoUri = notePhotoUri,
            summary = billSummary,
            shopUpiId = shopUpiId,
            isSaving = isSaving,
            canSave = canFinalSave,
            snackbarHostState = snackbarHostState,
            onBackToEdit = { currentStep = NewSaleBillStep.EDIT },
            onSharePreview = {
                BillGenerator.shareTextBill(
                    context = context,
                    bill = buildPreviewBillData(),
                    shopName = shopName
                )
            },
            onShippingChange = { billingViewModel.setShippingStr(it) },
            onBillDiscountModeChange = { billingViewModel.setBillDiscountMode(it) },
            onBillDiscountChange = { billingViewModel.setBillDiscountStr(it) },
            onPaymentTypeChange = { nextType ->
                billingViewModel.setPaymentType(nextType, billSummary.billAmount)
            },
            onPaidAmountChange = { billingViewModel.setCustomPaidAmount(it) },
            onPromiseDateChange = { billingViewModel.setPromiseDate(it) },
            onPrivateNotesChange = { billingViewModel.setPrivateNotes(it) },
            onNotePhotoUriChange = { billingViewModel.setNotePhotoUri(it) },
            onConfirmSaveAndShare = { executeFinalSaveBill() }
        )
        return
    }

    // =========================================================================
    // STEP 1: NEW SALE BILL (Guidelines v1.0 §3)
    // =========================================================================
    BackHandler { handleBackFromStep1() }

    val headerDateFmt = remember { SimpleDateFormat("d MMM yyyy", Locale.getDefault()) }
    val step1CreditGuard = remember(liveSelectedCustomer, isSelectedCustomerOverdue, step1Due, isWalkInCash) {
        if (isWalkInCash || liveSelectedCustomer == null) null
        else formatCreditGuardMessage(
            customer = liveSelectedCustomer,
            isOverdue = isSelectedCustomerOverdue,
            newUdhariTotal = liveSelectedCustomer.totalUdhari.add(step1Due),
            isReviewStep = false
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
                    onClick = { handleBackFromStep1() },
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

                // 48dp Raised voice mic button (opens VoiceBillFlowScreen)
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
            // Sticky shadowless footer: TOTAL | PAID (editable) | DUE · UDHARI (normal text — NEVER ruby) + Save & Share Bill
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // TOTAL
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("TOTAL", "कुल"),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = KwTextSecondary
                            )
                            Text(
                                text = CurrencyUtils.formatInr(itemsSubtotal),
                                style = TextStyle(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = KwText,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // PAID (editable)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1.2f)
                        ) {
                            Text(
                                text = tr("PAID", "जमा"),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = KwTextSecondary
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            val displayedPaid = if (isWalkInCash) {
                                itemsSubtotal.setScale(0, RoundingMode.HALF_UP).toPlainString()
                            } else {
                                paidAmountStr
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(KwRaised)
                                    .border(1.dp, KwBorder, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "₹",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwTextSecondary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                    if (displayedPaid.isEmpty()) {
                                        Text(
                                            text = "0",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = KwTextMuted
                                        )
                                    }
                                    BasicTextField(
                                        value = displayedPaid,
                                        onValueChange = { raw ->
                                            if (!isWalkInCash && (raw.isEmpty() || raw.matches(Regex("^\\d*\\.?\\d*$")))) {
                                                billingViewModel.setCustomPaidAmount(raw)
                                            }
                                        },
                                        enabled = !isWalkInCash,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        textStyle = TextStyle(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = KwText,
                                            fontFeatureSettings = TabularNumsFeature
                                        ),
                                        cursorBrush = SolidColor(KwPrimary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("paid_amount_input")
                                    )
                                }
                            }
                        }

                        // DUE · UDHARI (normal text — NEVER ruby!)
                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = tr("DUE · UDHARI", "बाक़ी · उधारी"),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                                color = KwTextSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = CurrencyUtils.formatInr(step1Due),
                                style = TextStyle(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = if (step1Due > BigDecimal.ZERO) KwText else KwTextMuted,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    KwPrimaryButton(
                        text = tr("Save & Share Bill", "बिल सेव और शेयर करें"),
                        enabled = canContinueToReview,
                        onClick = {
                            // Carry over Paid from Step 1 to Step 5
                            if (isWalkInCash) {
                                billingViewModel.setPaymentType(BillPaymentType.CASH, billSummary.billAmount)
                            } else {
                                val entered = paidAmountStr.toBigDecimalOrNull() ?: BigDecimal.ZERO
                                if (entered > BigDecimal.ZERO) {
                                    if (paymentType == BillPaymentType.UNPAID) {
                                        billingViewModel.setPaymentType(BillPaymentType.CASH, billSummary.billAmount)
                                    }
                                    billingViewModel.setCustomPaidAmount(
                                        entered.setScale(0, RoundingMode.HALF_UP).toPlainString()
                                    )
                                } else {
                                    billingViewModel.setPaymentType(BillPaymentType.UNPAID, billSummary.billAmount)
                                }
                            }
                            currentStep = NewSaleBillStep.REVIEW
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("submit_sale_button")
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // =================================================================
            // 1. CUSTOMER CARD (Guidelines v1.0 §3)
            // =================================================================
            item(key = "step1_customer_card") {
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

                        // Neutral segmented control: Walk-in Cash | Customer
                        KwSegmentedControl(
                            options = listOf(tr("Walk-in Cash", "नकद ग्राहक"), tr("Customer", "ग्राहक")),
                            selectedIndex = if (isWalkInCash) 0 else 1,
                            onSelect = { idx ->
                                billingViewModel.toggleWalkInCash(idx == 0)
                            },
                            optionTestTags = listOf("segment_walk_in_cash", "segment_customer")
                        )

                        if (!isWalkInCash) {
                            if (liveSelectedCustomer == null) {
                                // Tappable 52dp search trigger + quiet hint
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
                                // Selected customer rendered like a Ledger row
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

                                if (!step1CreditGuard.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = KwUdhariPillBg,
                                        border = BorderStroke(1.dp, KwUdhariPillBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = step1CreditGuard,
                                            style = TextStyle(
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                lineHeight = 18.sp,
                                                fontFeatureSettings = TabularNumsFeature
                                            ).forBilingualText(step1CreditGuard),
                                            color = KwUdhari,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =================================================================
            // 2. BILL ITEMS CARD (Guidelines v1.0 §3)
            // =================================================================
            item(key = "step1_bill_items_card") {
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
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                        "$bagsLeft ${tr("bags", "कट्टे")}"
                                    }

                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        // Top row: wrapping item name + tabular line total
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
                                                Text(
                                                    text = prod.feedName,
                                                    style = TextStyle(
                                                        fontSize = 15.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        lineHeight = 22.sp
                                                    ).forBilingualText(prod.feedName),
                                                    color = KwText,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val rateMeta = if (breakdown.discountRupees > BigDecimal.ZERO) {
                                                    "${CurrencyUtils.formatInr(breakdown.effectiveUnitPrice)} · −${CurrencyUtils.formatInr(breakdown.discountRupees)}"
                                                } else {
                                                    CurrencyUtils.formatInr(breakdown.effectiveUnitPrice)
                                                }
                                                Text(
                                                    text = rateMeta,
                                                    style = TextStyle(
                                                        fontSize = 12.5.sp,
                                                        fontFeatureSettings = TabularNumsFeature
                                                    ),
                                                    color = KwTextSecondary
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = CurrencyUtils.formatInr(breakdown.lineTotal),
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

                                        // Bottom row: unit chip (Bag · 50 kg ▾) + 44dp stepper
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

                                        // Guidelines §10: Quiet terracotta note if quantity exceeds stock
                                        if (exceedsStock) {
                                            Text(
                                                text = tr("Only $stockRemainingLabel in stock", "स्टॉक में केवल $stockRemainingLabel बचा है"),
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = KwUdhari
                                            )
                                        }

                                        // Guidelines §10: Quiet terracotta note if Today's Rate changed after adding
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

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    // =========================================================================
    // SHEETS & DIALOGS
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
}
