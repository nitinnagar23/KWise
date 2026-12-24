package com.example.ui.estimate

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.repository.CattleFeedRepository
import com.example.model.AppSettings
import com.example.model.Permission
import com.example.model.Product
import com.example.model.User
import com.example.model.can
import com.example.ui.billing.AddItemsSheet
import com.example.ui.billing.BillCartLine
import com.example.ui.billing.BillUnitOption
import com.example.ui.billing.BillUnitType
import com.example.ui.billing.EditItemLineSheet
import com.example.ui.billing.KwBillSheetDragHandle
import com.example.ui.billing.KwBillSheetHeader
import com.example.ui.billing.KwBillStepper
import com.example.ui.billing.KwQuietTerracottaPill
import com.example.ui.billing.LineCalculationBreakdown
import com.example.ui.billing.buildBillUnitOptions
import com.example.ui.billing.cleanDisplayProductName
import com.example.ui.billing.computeLineBreakdown
import com.example.ui.billing.defaultBillUnitOption
import com.example.ui.components.KwPrimaryButton
import com.example.ui.components.KwSecondaryButton
import com.example.ui.components.KwSegmentedControl
import com.example.ui.rates.RateCardDisplayConfig
import com.example.ui.rates.loadProductRateDisplayConfig
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwBorderStrong
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwFilterActiveBg
import com.example.ui.theme.KwFocusRing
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
import com.example.util.BudgetSplitMode
import com.example.util.CurrencyUtils
import com.example.util.tr
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

private data class CalcEditTarget(
    val product: Product,
    val line: CalculatorLineState?,
    val autoFocusPrice: Boolean
)

/**
 * KhataWise Calculator Tab — Guidelines v1.0:
 * - Starts completely empty (no preselected items, no quick kg chips, no ratio presets, no drafts).
 * - Clean header: Title "Calculator", subtitle "Estimate, then convert to sale", and Mic button only.
 * - Neutral mode switch: Items | Budget (preserves items across switches).
 * - Shared Add items picker & Edit item line sheet with New Sale Bill.
 * - Items mode: bill-identical item line with unit chip (opens unit sheet) + 44dp stepper with typed number.
 * - Budget mode: side-by-side Total budget & Round weight down to selector, Equal|Ratio|Amount|Weight,
 *   exact paise math, Lock weight in Equal/Ratio, quiet leftover note, terracotta warnings (never ruby).
 * - One way forward: Convert to Sale hands off directly to New Sale Bill and clears only once saved.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EstimateCalculatorScreen(
    repository: CattleFeedRepository,
    currentUser: User?,
    onBack: (() -> Unit)? = null,
    onNavigateToDailyRates: () -> Unit = {},
    onConvertToSale: (List<BillCartLine>, Boolean) -> Unit = { _, _ -> },
    calculatorViewModel: CalculatorViewModel = viewModel()
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(context) {
        calculatorViewModel.loadPreferencesIfNeeded(context)
    }

    val products by repository.allProducts.collectAsStateWithLifecycle(initialValue = emptyList())
    val customers by repository.allCustomers.collectAsStateWithLifecycle(initialValue = emptyList())
    val allSales by repository.allSales.collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by repository.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())

    val calcMode by calculatorViewModel.mode.collectAsState()
    val budgetText by calculatorViewModel.budgetText.collectAsState()
    val splitMode by calculatorViewModel.splitMode.collectAsState()
    val stepKg by calculatorViewModel.stepKg.collectAsState()
    val hasUsedLockBefore by calculatorViewModel.hasUsedLockBefore.collectAsState()
    val lines = calculatorViewModel.lines

    var showAddItemsSheet by remember { mutableStateOf(false) }
    var showVoiceScreen by remember { mutableStateOf(false) }
    var showRoundingSheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var unitSheetLineId by remember { mutableStateOf<String?>(null) }
    var editTarget by remember { mutableStateOf<CalcEditTarget?>(null) }

    val canOverrideRate = can(currentUser?.role, Permission.OVERRIDE_BILL_RATE)
    val extraPrefs = remember(context) { com.example.ui.settings.SettingsExtraPrefsStore(context) }
    val gstEnabled = extraPrefs.hasGstin && settings?.shopGstin?.isNotBlank() == true
    val shopName = settings?.shopName?.ifBlank { "KhataWise" } ?: "KhataWise"
    val hiddenFromBillingIds by com.example.ui.inventory.InventoryMetaPrefs.hiddenFromBillingFlow.collectAsState()
    LaunchedEffect(context) {
        com.example.ui.inventory.InventoryMetaPrefs.getHiddenFromBillingIds(context)
    }

    val activeProducts = remember(products, allSales, hiddenFromBillingIds) {
        val active = products.filter { !it.isDeleted && it.id !in hiddenFromBillingIds }
        if (allSales.isEmpty()) {
            active.sortedBy { it.feedName.lowercase(Locale.ROOT) }
        } else {
            val freq = HashMap<String, Int>()
            allSales.forEach { sale ->
                if (!sale.isDeleted) freq[sale.productId] = (freq[sale.productId] ?: 0) + 1
            }
            active.sortedWith(
                compareByDescending<Product> { freq[it.id] ?: 0 }
                    .thenBy { it.feedName.lowercase(Locale.ROOT) }
            )
        }
    }

    val rateConfigProvider: (Product) -> RateCardDisplayConfig = remember(context) {
        { prod -> loadProductRateDisplayConfig(context, prod) }
    }

    // Items mode detailed breakdowns (shared math with New Sale Bill)
    val detailedItemLines: List<Triple<CalculatorLineState, Product, LineCalculationBreakdown>> = lines.mapNotNull { line ->
        val prod = activeProducts.firstOrNull { it.id == line.productId } ?: return@mapNotNull null
        val config = rateConfigProvider(prod)
        val options = buildBillUnitOptions(prod, config)
        val unitOpt = options.firstOrNull { it.unitType == line.unitType } ?: defaultBillUnitOption(prod, config)
        val qty = (line.unitQtyStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
        val overridePrice = if (canOverrideRate || unitOpt.ratePerUnit <= BigDecimal.ZERO) {
            line.unitPriceOverrideStr.toBigDecimalOrNull()?.max(BigDecimal.ZERO)
        } else null
        val discountVal = line.discountValueStr.toBigDecimalOrNull()?.max(BigDecimal.ZERO) ?: BigDecimal.ZERO
        val breakdown = computeLineBreakdown(
            unitOption = unitOpt,
            quantity = qty,
            overrideUnitPrice = overridePrice,
            discountMode = line.discountMode,
            discountValue = discountVal
        )
        Triple(line, prod, breakdown)
    }

    val itemsTotalWeight = detailedItemLines.fold(BigDecimal.ZERO) { acc, (_, _, b) -> acc.add(b.totalKg) }
    val itemsTotalAmount = detailedItemLines.fold(BigDecimal.ZERO) { acc, (_, _, b) -> acc.add(b.lineTotal) }
    val itemsHasValidLine = detailedItemLines.any { (_, _, b) -> b.quantity > BigDecimal.ZERO && b.effectiveUnitPrice > BigDecimal.ZERO }

    // Budget mode calculation (Guidelines v1.0 §6 & §7)
    val budgetVal = (budgetText.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
    val budgetInputs = lines.mapNotNull { line ->
        val prod = activeProducts.firstOrNull { it.id == line.productId } ?: return@mapNotNull null
        val config = rateConfigProvider(prod)
        val (bagOnly, ratePerKg, bagRate) = resolveBudgetRateForLine(line, prod, config)
        CalculatorBudgetItemInput(
            lineId = line.id,
            productId = prod.id,
            productName = cleanDisplayProductName(prod.feedName),
            ratePerKg = ratePerKg,
            bagOnly = bagOnly,
            bagKg = prod.safeKgPerBag,
            bagRate = bagRate,
            ratioInputStr = line.ratioInputStr,
            amountInputStr = line.amountInputStr,
            weightInputStr = line.weightInputStr,
            isLocked = line.isLocked,
            lockedWeightKg = line.lockedWeightKg,
            lockedBags = line.lockedBags,
            lockedAmount = line.lockedAmount,
            lockedTargetAmount = line.lockedTargetAmount
        )
    }

    val pricedBudgetLineIds = budgetInputs
        .filter { !(if (it.bagOnly) it.bagRate <= BigDecimal.ZERO else it.ratePerKg <= BigDecimal.ZERO) }
        .map { it.lineId }
        .toSet()

    val budgetResult = calculateCalculatorBudgetSplit(
        budget = budgetVal,
        items = budgetInputs,
        mode = splitMode,
        stepKg = stepKg
    )

    // Guarantee Total - 1 lock limit even after removing items or clearing a product price
    LaunchedEffect(pricedBudgetLineIds, budgetResult.lockedCount, budgetResult.maxLockableCount) {
        if (budgetResult.lockedCount > budgetResult.maxLockableCount) {
            calculatorViewModel.enforceLockLimit(pricedBudgetLineIds)
        }
    }

    val hasAnyItems = detailedItemLines.isNotEmpty()
    val footerWeight = if (calcMode == CalculatorTabMode.ITEMS) itemsTotalWeight else budgetResult.totalWeightKg
    val canConvert = if (calcMode == CalculatorTabMode.ITEMS) {
        hasAnyItems && itemsHasValidLine
    } else {
        hasAnyItems && budgetResult.canConvertToSale
    }
    val canShare = if (calcMode == CalculatorTabMode.ITEMS) {
        hasAnyItems && itemsHasValidLine
    } else {
        hasAnyItems && budgetResult.rows.any { it.allocatedKg > BigDecimal.ZERO && !it.hasNoPrice }
    }

    // Hoisted localized strings for non-composable callbacks
    val msgLockSnackbar = tr("Weight locked. This item will not change.", "वजन लॉक हो गया। यह सामान नहीं बदलेगा।")
    val msgKeepOneUnlocked = tr(
        "Keep at least 1 item unlocked to balance the budget.",
        "बजट संतुलित रखने के लिए कम से कम 1 सामान अनलॉक रखें।"
    )
    val msgUndo = tr("Undo", "वापस लें")
    val msgRemovedPrefix = tr("Removed", "हटाया गया")

    // Voice Input Full-Screen Flow
    if (showVoiceScreen) {
        VoiceBillFlowScreen(
            products = activeProducts,
            customers = customers.filter { !it.isDeleted },
            onClose = { showVoiceScreen = false },
            onAddItemsToBill = { resolvedItems, _ ->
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
                    lines.add(
                        CalculatorLineState(
                            productId = item.product.id,
                            unitType = unitOpt.unitType,
                            unitQtyStr = qty.stripTrailingZeros().toPlainString(),
                            snapshotUnitRate = unitOpt.ratePerUnit
                        )
                    )
                }
                showVoiceScreen = false
            }
        )
        return
    }

    Scaffold(
        containerColor = KwBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            // Fixed shadowless footer (§2, §3, §5, §6, §12)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KwCard)
                    .then(if (onBack != null) Modifier.navigationBarsPadding() else Modifier)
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
                                text = tr("TOTAL WEIGHT", "कुल वजन"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = KwTextSecondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = formatCalculatorWeightKg(footerWeight),
                                style = TextStyle(
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = KwText,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.testTag("calculator_total_weight")
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.weight(1.2f)
                        ) {
                            val rightLabel = if (calcMode == CalculatorTabMode.BUDGET && budgetVal > BigDecimal.ZERO) {
                                tr(
                                    "USED OF ${formatBudgetInrSmart(budgetVal)}",
                                    "${formatBudgetInrSmart(budgetVal)} में से उपयोग"
                                )
                            } else {
                                tr("TOTAL AMOUNT", "कुल राशि")
                            }
                            val rightAmountText = if (calcMode == CalculatorTabMode.BUDGET) {
                                if (hasAnyItems && budgetResult.totalUsedAmount > BigDecimal.ZERO) {
                                    formatBudgetInrPaise(budgetResult.totalUsedAmount)
                                } else {
                                    "₹0"
                                }
                            } else {
                                CurrencyUtils.formatInr(itemsTotalAmount, false)
                            }
                            Text(
                                text = rightLabel,
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = KwTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = rightAmountText,
                                style = TextStyle(
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.3).sp,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = KwText,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.testTag("calculator_total_amount")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Share is hidden in empty state (§3), 120dp secondary button when items exist (§5, §6)
                        if (hasAnyItems) {
                            KwSecondaryButton(
                                text = tr("Share", "शेयर"),
                                leadingIcon = Icons.Default.Share,
                                enabled = canShare,
                                onClick = { showShareSheet = true },
                                modifier = Modifier
                                    .width(120.dp)
                                    .testTag("share_estimate_button")
                            )
                        }

                        KwPrimaryButton(
                            text = tr("Convert to Sale", "बिक्री में बदलें"),
                            enabled = canConvert,
                            strongHaptic = true,
                            onClick = {
                                val billLines = if (calcMode == CalculatorTabMode.ITEMS) {
                                    convertCalculatorItemsToBillLines(lines.toList(), activeProducts, rateConfigProvider)
                                } else {
                                    convertCalculatorBudgetToBillLines(budgetResult, activeProducts)
                                }
                                if (billLines.isNotEmpty()) {
                                    onConvertToSale(billLines, calcMode == CalculatorTabMode.BUDGET)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("convert_to_sale_button")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // 1. Clean Header: Title, subtitle, and mic button ONLY (§0, §2, §12)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Calculator", "कैलकुलेटर"),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 23.sp,
                            letterSpacing = (-0.3).sp
                        ).forBilingualText(tr("Calculator", "कैलकुलेटर")),
                        fontWeight = FontWeight.Bold,
                        color = KwText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = tr("Estimate, then convert to sale", "अंदाज़ा लगाएं, फिर बिक्री में बदलें"),
                        style = MaterialTheme.typography.bodyMedium.forBilingualText(
                            tr("Estimate, then convert to sale", "अंदाज़ा लगाएं, फिर बिक्री में बदलें")
                        ),
                        color = KwTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // 44dp+ Mic button (only action in header)
                val micDesc = tr("Voice input", "बोलकर सामान जोड़ें")
                Surface(
                    onClick = { showVoiceScreen = true },
                    shape = CircleShape,
                    color = KwRaised,
                    border = BorderStroke(1.dp, KwBorder),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .size(KwTokens.MIN_TAP_AREA_DP.dp)
                        .semantics { contentDescription = micDesc }
                        .testTag("open_voice_bill_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            tint = KwText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2. Neutral Mode Switch: Items | Budget (§2, §9, §10)
            KwSegmentedControl(
                options = listOf(tr("Items", "सामान"), tr("Budget", "बजट")),
                selectedIndex = if (calcMode == CalculatorTabMode.ITEMS) 0 else 1,
                onSelect = { idx ->
                    calculatorViewModel.setMode(if (idx == 0) CalculatorTabMode.ITEMS else CalculatorTabMode.BUDGET)
                },
                optionTestTags = listOf("calc_mode_items", "calc_mode_budget")
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 3. Content Area
            if (calcMode == CalculatorTabMode.ITEMS) {
                if (!hasAnyItems) {
                    // Empty State — Items mode (§3)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CalculatorEmptyState(
                            onAddItem = { showAddItemsSheet = true }
                        )
                    }
                } else {
                    // Items Mode List (§5)
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(detailedItemLines, key = { it.first.id }) { (line, prod, breakdown) ->
                            CalculatorItemsLineCard(
                                line = line,
                                product = prod,
                                breakdown = breakdown,
                                onCardTap = {
                                    editTarget = CalcEditTarget(
                                        product = prod,
                                        line = line,
                                        autoFocusPrice = breakdown.effectiveUnitPrice <= BigDecimal.ZERO
                                    )
                                },
                                onUnitChipClick = { unitSheetLineId = line.id },
                                onDecrement = {
                                    val next = breakdown.quantity.subtract(BigDecimal.ONE)
                                    if (next <= BigDecimal.ZERO) {
                                        val removed = calculatorViewModel.removeLineById(line.id)
                                        if (removed != null) {
                                            val prodName = cleanDisplayProductName(prod.feedName)
                                            scope.launch {
                                                val res = snackbarHostState.showSnackbar(
                                                    message = "$msgRemovedPrefix $prodName",
                                                    actionLabel = msgUndo,
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (res == SnackbarResult.ActionPerformed) {
                                                    calculatorViewModel.restoreLine(removed.first, removed.second)
                                                }
                                            }
                                        }
                                    } else {
                                        calculatorViewModel.updateLineById(line.id) {
                                            it.copy(unitQtyStr = next.stripTrailingZeros().toPlainString())
                                        }
                                    }
                                },
                                onIncrement = {
                                    val next = breakdown.quantity.add(BigDecimal.ONE)
                                    calculatorViewModel.updateLineById(line.id) {
                                        it.copy(unitQtyStr = next.stripTrailingZeros().toPlainString())
                                    }
                                },
                                onQuantityTyped = { typed ->
                                    calculatorViewModel.updateLineById(line.id) {
                                        it.copy(unitQtyStr = typed)
                                    }
                                }
                            )
                        }

                        item(key = "items_add_btn") {
                            Spacer(modifier = Modifier.height(2.dp))
                            KwSecondaryButton(
                                text = tr("Add item", "सामान जोड़ें"),
                                leadingIcon = Icons.Default.Add,
                                onClick = { showAddItemsSheet = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_estimate_item_button")
                            )
                        }
                    }
                }
            } else {
                // =============================================================
                // BUDGET MODE (§6, §7, §10, §11, §12)
                // =============================================================
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Budget Card (always visible & usable before items exist per §3!)
                    item(key = "budget_top_card") {
                        CalculatorBudgetTopCard(
                            budgetText = budgetText,
                            onBudgetChange = { raw ->
                                if (raw.isEmpty() || raw.matches(Regex("^\\d*\\.?\\d*$"))) {
                                    calculatorViewModel.setBudgetText(raw)
                                }
                            },
                            roundingStepLabel = labelForRoundingStep(stepKg),
                            onOpenRoundingSheet = { showRoundingSheet = true },
                            splitMode = splitMode,
                            onSelectSplitMode = { calculatorViewModel.setSplitMode(it) }
                        )
                    }

                    if (!hasAnyItems) {
                        item(key = "budget_empty_state") {
                            Spacer(modifier = Modifier.height(12.dp))
                            CalculatorEmptyState(
                                onAddItem = { showAddItemsSheet = true }
                            )
                        }
                    } else {
                        // 2. List header + optional first-time lock hint (§6, §12)
                        item(key = "budget_list_header") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                val headerLabel = budgetModeListHeaderText(splitMode, budgetResult.rows.size)
                                Text(
                                    text = headerLabel,
                                    style = TextStyle(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = TabularNumsFeature
                                    ),
                                    color = KwText,
                                    modifier = Modifier.testTag("budget_list_header")
                                )
                                val showLockHint = !hasUsedLockBefore && budgetResult.maxLockableCount > 0
                                if (showLockHint) {
                                    Text(
                                        text = tr(
                                            "Tap the lock to keep an item's weight.",
                                            "किसी सामान का वजन स्थिर रखने के लिए लॉक पर टैप करें।"
                                        ),
                                        fontSize = 12.5.sp,
                                        color = KwTextMuted
                                    )
                                }
                            }
                        }

                        // 3. Result Rows
                        items(budgetResult.rows, key = { it.lineId }) { row ->
                            val lineState = lines.firstOrNull { it.id == row.lineId } ?: return@items
                            val prod = activeProducts.firstOrNull { it.id == row.productId } ?: return@items
                            val showLockButton = !row.hasNoPrice && budgetResult.maxLockableCount > 0
                            val canToggleLock = row.isLocked || budgetResult.lockedCount < budgetResult.maxLockableCount

                            CalculatorBudgetResultCard(
                                row = row,
                                lineState = lineState,
                                splitMode = splitMode,
                                hasBudget = budgetVal > BigDecimal.ZERO,
                                showLockButton = showLockButton,
                                canToggleLock = canToggleLock,
                                onRowTap = {
                                    editTarget = CalcEditTarget(
                                        product = prod,
                                        line = lineState,
                                        autoFocusPrice = row.hasNoPrice
                                    )
                                },
                                onRatioChange = { newVal ->
                                    if (newVal.isEmpty() || newVal.matches(Regex("^-?\\d*\\.?\\d*$"))) {
                                        calculatorViewModel.updateLineById(row.lineId) {
                                            it.copy(ratioInputStr = newVal)
                                        }
                                    }
                                },
                                onAmountChange = { newVal ->
                                    if (newVal.isEmpty() || newVal.matches(Regex("^\\d*\\.?\\d*$"))) {
                                        calculatorViewModel.updateAmountInput(
                                            lineId = row.lineId,
                                            newValue = newVal,
                                            pricedLineIds = pricedBudgetLineIds
                                        )
                                    }
                                },
                                onWeightChange = { newVal ->
                                    if (newVal.isEmpty() || newVal.matches(Regex("^\\d*\\.?\\d*$"))) {
                                        calculatorViewModel.updateWeightInput(
                                            lineId = row.lineId,
                                            newValue = newVal,
                                            pricedLineIds = pricedBudgetLineIds
                                        )
                                    }
                                },
                                onToggleLock = {
                                    if (!lineState.isLocked && budgetResult.lockedCount >= budgetResult.maxLockableCount) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                message = msgKeepOneUnlocked,
                                                duration = SnackbarDuration.Short
                                            )
                                        }
                                    } else {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val lockingNow = !lineState.isLocked
                                        calculatorViewModel.updateLineById(row.lineId) { current ->
                                            if (lockingNow) {
                                                current.copy(
                                                    isLocked = true,
                                                    lockedWeightKg = row.allocatedKg,
                                                    lockedBags = if (row.bagOnly) row.allocatedBags else null,
                                                    lockedAmount = row.actualAmount,
                                                    lockedTargetAmount = row.targetAmount
                                                )
                                            } else {
                                                current.copy(
                                                    isLocked = false,
                                                    lockedWeightKg = null,
                                                    lockedBags = null,
                                                    lockedAmount = null,
                                                    lockedTargetAmount = null
                                                )
                                            }
                                        }
                                        if (lockingNow && calculatorViewModel.markLockUsed(context)) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    message = msgLockSnackbar,
                                                    duration = SnackbarDuration.Short
                                                )
                                            }
                                        }
                                    }
                                }
                            )
                        }

                        // 4. Add item secondary button
                        item(key = "budget_add_btn") {
                            Spacer(modifier = Modifier.height(2.dp))
                            KwSecondaryButton(
                                text = tr("Add item", "सामान जोड़ें"),
                                leadingIcon = Icons.Default.Add,
                                onClick = { showAddItemsSheet = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_budget_item_button")
                            )
                        }

                        // 5. Terracotta warning OR Quiet leftover note (§6, §10, §11, §12)
                        if (budgetResult.warningMessage != null) {
                            item(key = "budget_warning_note") {
                                Surface(
                                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                                    color = KwUdhariPillBg,
                                    border = BorderStroke(1.dp, KwUdhariPillBorder),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                            text = budgetResult.warningMessage,
                                            style = TextStyle(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                lineHeight = 19.sp,
                                                fontFeatureSettings = TabularNumsFeature
                                            ),
                                            color = KwUdhari,
                                            modifier = Modifier.testTag("budget_warning_text")
                                        )
                                    }
                                }
                            }
                        } else if (budgetResult.quietLeftoverNote != null) {
                            item(key = "budget_quiet_note") {
                                Text(
                                    text = budgetResult.quietLeftoverNote,
                                    style = TextStyle(
                                        fontSize = 12.5.sp,
                                        lineHeight = 18.sp,
                                        fontFeatureSettings = TabularNumsFeature
                                    ),
                                    color = KwTextMuted,
                                    modifier = Modifier
                                        .padding(horizontal = 2.dp, vertical = 2.dp)
                                        .testTag("budget_leftover_note")
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // =========================================================================
    // SHARED ITEM PICKER SHEET (Same as New Sale Bill, isEstimateMode = true — §4)
    // =========================================================================
    if (showAddItemsSheet) {
        val pickerCartLines = remember(lines.toList()) {
            lines.map { l ->
                BillCartLine(
                    id = l.id,
                    productId = l.productId,
                    unitType = l.unitType,
                    unitQtyStr = l.unitQtyStr,
                    unitPriceOverrideStr = l.unitPriceOverrideStr,
                    discountMode = l.discountMode,
                    discountValueStr = l.discountValueStr,
                    snapshotUnitRate = l.snapshotUnitRate
                )
            }
        }
        val pickerDetailedLines = remember(detailedItemLines) {
            detailedItemLines.map { (l, prod, b) ->
                Triple(
                    BillCartLine(
                        id = l.id,
                        productId = l.productId,
                        unitType = l.unitType,
                        unitQtyStr = l.unitQtyStr,
                        unitPriceOverrideStr = l.unitPriceOverrideStr,
                        discountMode = l.discountMode,
                        discountValueStr = l.discountValueStr,
                        snapshotUnitRate = l.snapshotUnitRate
                    ),
                    prod,
                    b
                )
            }
        }

        AddItemsSheet(
            products = activeProducts,
            cartLines = pickerCartLines,
            rateConfigProvider = rateConfigProvider,
            detailedLines = pickerDetailedLines,
            onIncrementProduct = { prod, _ ->
                calculatorViewModel.addOrIncrementProduct(
                    product = prod,
                    rateConfig = rateConfigProvider(prod)
                )
            },
            onDecrementProduct = { prod ->
                calculatorViewModel.decrementOrRemoveProduct(prod)
            },
            onEditProductLine = { prod, autoFocusPrice ->
                val existing = lines.firstOrNull { it.productId == prod.id }
                showAddItemsSheet = false
                editTarget = CalcEditTarget(
                    product = prod,
                    line = existing,
                    autoFocusPrice = autoFocusPrice
                )
            },
            onDismiss = { showAddItemsSheet = false },
            isEstimateMode = true
        )
    }

    // =========================================================================
    // SHARED EDIT ITEM LINE SHEET (Same as New Sale Bill, isEstimateMode = true — §5)
    // =========================================================================
    editTarget?.let { target ->
        val existingBillLine = target.line?.let { l ->
            BillCartLine(
                id = l.id,
                productId = l.productId,
                unitType = l.unitType,
                unitQtyStr = l.unitQtyStr,
                unitPriceOverrideStr = l.unitPriceOverrideStr,
                discountMode = l.discountMode,
                discountValueStr = l.discountValueStr,
                snapshotUnitRate = l.snapshotUnitRate
            )
        }

        EditItemLineSheet(
            product = target.product,
            existingLine = existingBillLine,
            rateConfig = rateConfigProvider(target.product),
            canOverrideRate = canOverrideRate,
            gstEnabled = gstEnabled,
            autoFocusPrice = target.autoFocusPrice,
            onSaveLine = { saved ->
                if (target.line != null) {
                    calculatorViewModel.updateLineById(target.line.id) { current ->
                        current.copy(
                            unitType = saved.unitType,
                            unitQtyStr = saved.unitQtyStr,
                            unitPriceOverrideStr = saved.unitPriceOverrideStr,
                            discountMode = saved.discountMode,
                            discountValueStr = saved.discountValueStr,
                            snapshotUnitRate = saved.snapshotUnitRate,
                            // Clear stale lock if rate changed so weight reflects updated rate cleanly
                            isLocked = if (saved.unitPriceOverrideStr != current.unitPriceOverrideStr) false else current.isLocked,
                            lockedWeightKg = if (saved.unitPriceOverrideStr != current.unitPriceOverrideStr) null else current.lockedWeightKg,
                            lockedBags = if (saved.unitPriceOverrideStr != current.unitPriceOverrideStr) null else current.lockedBags,
                            lockedAmount = if (saved.unitPriceOverrideStr != current.unitPriceOverrideStr) null else current.lockedAmount,
                            lockedTargetAmount = if (saved.unitPriceOverrideStr != current.unitPriceOverrideStr) null else current.lockedTargetAmount
                        )
                    }
                } else {
                    lines.add(
                        CalculatorLineState(
                            productId = target.product.id,
                            unitType = saved.unitType,
                            unitQtyStr = saved.unitQtyStr,
                            unitPriceOverrideStr = saved.unitPriceOverrideStr,
                            discountMode = saved.discountMode,
                            discountValueStr = saved.discountValueStr,
                            snapshotUnitRate = saved.snapshotUnitRate
                        )
                    )
                }
                editTarget = null
            },
            onRemoveLine = target.line?.let { lineToRemove ->
                {
                    val removed = calculatorViewModel.removeLineById(lineToRemove.id)
                    editTarget = null
                    if (removed != null) {
                        val prodName = cleanDisplayProductName(target.product.feedName)
                        scope.launch {
                            val res = snackbarHostState.showSnackbar(
                                message = "$msgRemovedPrefix $prodName",
                                actionLabel = msgUndo,
                                duration = SnackbarDuration.Short
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                calculatorViewModel.restoreLine(removed.first, removed.second)
                            }
                        }
                    }
                }
            },
            onDismiss = { editTarget = null },
            isEstimateMode = true
        )
    }

    // =========================================================================
    // UNIT PICKER SHEET (Small sheet of units from Today's Rates — §5, §14 #6)
    // =========================================================================
    unitSheetLineId?.let { lineId ->
        val line = lines.firstOrNull { it.id == lineId }
        val prod = line?.let { l -> activeProducts.firstOrNull { it.id == l.productId } }
        if (line != null && prod != null) {
            val config = rateConfigProvider(prod)
            val options = remember(prod.id, config) { buildBillUnitOptions(prod, config) }
            CalculatorUnitPickerSheet(
                productName = cleanDisplayProductName(prod.feedName),
                options = options,
                selectedUnitType = line.unitType,
                onSelectUnit = { option ->
                    calculatorViewModel.updateLineById(line.id) { current ->
                        val parsedQty = (current.unitQtyStr.toBigDecimalOrNull() ?: BigDecimal.ONE).max(BigDecimal.ONE)
                        val adjustedQty = if (option.unitType == BillUnitType.BAG) {
                            parsedQty.setScale(0, RoundingMode.HALF_UP).max(BigDecimal.ONE).toPlainString()
                        } else {
                            parsedQty.stripTrailingZeros().toPlainString()
                        }
                        current.copy(
                            unitType = option.unitType,
                            unitQtyStr = adjustedQty,
                            unitPriceOverrideStr = "",
                            snapshotUnitRate = option.ratePerUnit,
                            isLocked = false,
                            lockedWeightKg = null,
                            lockedBags = null,
                            lockedAmount = null
                        )
                    }
                    unitSheetLineId = null
                },
                onAddAnotherUnitLine = if (options.size > 1) {
                    {
                        val alternate = options.firstOrNull { it.unitType != line.unitType } ?: options.first()
                        lines.add(
                            CalculatorLineState(
                                productId = prod.id,
                                unitType = alternate.unitType,
                                unitQtyStr = "1",
                                snapshotUnitRate = alternate.ratePerUnit
                            )
                        )
                        unitSheetLineId = null
                    }
                } else null,
                onOpenTodaysRates = {
                    unitSheetLineId = null
                    onNavigateToDailyRates()
                },
                onDismiss = { unitSheetLineId = null }
            )
        } else {
            unitSheetLineId = null
        }
    }

    // =========================================================================
    // ROUND WEIGHT DOWN TO BOTTOM SHEET (§6, §9)
    // =========================================================================
    if (showRoundingSheet) {
        CalculatorRoundingStepSheet(
            selectedStepKg = stepKg,
            onSelectStep = { chosen ->
                calculatorViewModel.setRoundingStep(context, chosen)
                showRoundingSheet = false
            },
            onDismiss = { showRoundingSheet = false }
        )
    }

    // =========================================================================
    // SHARE ESTIMATE SHEET (Text & Picture labeled "Estimate" — §8)
    // =========================================================================
    if (showShareSheet) {
        val shareItems = remember(calcMode, detailedItemLines, budgetResult) {
            if (calcMode == CalculatorTabMode.ITEMS) {
                detailedItemLines.filter { it.third.quantity > BigDecimal.ZERO && it.third.effectiveUnitPrice > BigDecimal.ZERO }
                    .map { (_, prod, b) ->
                        val qtyStr = b.quantity.stripTrailingZeros().toPlainString()
                        val detail = when (b.unitOption.unitType) {
                            BillUnitType.BAG -> {
                                val n = b.quantity.setScale(0, RoundingMode.HALF_UP).toInt()
                                val word = if (n == 1) "1 bag" else "$n bags"
                                "$word × ${CurrencyUtils.formatInr(b.effectiveUnitPrice, false)}"
                            }
                            BillUnitType.FIVE_KG -> "$qtyStr × 5 kg × ${CurrencyUtils.formatInr(b.effectiveUnitPrice, false)}"
                            BillUnitType.ONE_KG -> "$qtyStr kg × ${CurrencyUtils.formatInr(b.effectiveUnitPrice, false)}/kg"
                        }
                        BillGenerator.EstimateShareItem(
                            name = cleanDisplayProductName(prod.feedName),
                            detailLine = detail,
                            weightDisplay = formatCalculatorWeightKg(b.totalKg),
                            amountDisplay = CurrencyUtils.formatInr(b.lineTotal, false)
                        )
                    }
            } else {
                budgetResult.rows.filter { it.allocatedKg > BigDecimal.ZERO && !it.hasNoPrice }
                    .map { row ->
                        val detail = if (row.bagOnly) {
                            val word = if (row.allocatedBags == 1) "1 bag" else "${row.allocatedBags} bags"
                            "$word × ${CurrencyUtils.formatInr(row.bagRate, false)}"
                        } else {
                            "${formatCalculatorWeightKg(row.allocatedKg)} × ${formatBudgetInrSmart(row.ratePerKg)}/kg"
                        }
                        BillGenerator.EstimateShareItem(
                            name = row.productName,
                            detailLine = detail,
                            weightDisplay = formatCalculatorWeightKg(row.allocatedKg),
                            amountDisplay = formatBudgetInrPaise(row.actualAmount)
                        )
                    }
            }
        }
        val totalWeightLabel = formatCalculatorWeightKg(footerWeight)
        val totalAmountLabel = if (calcMode == CalculatorTabMode.ITEMS) {
            CurrencyUtils.formatInr(itemsTotalAmount, false)
        } else {
            formatBudgetInrPaise(budgetResult.totalUsedAmount)
        }

        CalculatorShareEstimateSheet(
            onShareText = {
                showShareSheet = false
                BillGenerator.shareEstimateText(
                    context = context,
                    shopName = shopName,
                    dateMillis = System.currentTimeMillis(),
                    items = shareItems,
                    totalWeightDisplay = totalWeightLabel,
                    totalAmountDisplay = totalAmountLabel
                )
            },
            onSharePicture = {
                showShareSheet = false
                BillGenerator.shareEstimatePicture(
                    context = context,
                    shopName = shopName,
                    dateMillis = System.currentTimeMillis(),
                    items = shareItems,
                    totalWeightDisplay = totalWeightLabel,
                    totalAmountDisplay = totalAmountLabel
                )
            },
            onDismiss = { showShareSheet = false }
        )
    }
}

// ============================================================================
// EMPTY STATE (§3, §12)
// ============================================================================

@Composable
private fun CalculatorEmptyState(
    onAddItem: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(KwRaised)
                .border(1.dp, KwBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Calculate,
                contentDescription = null,
                tint = KwTextSecondary,
                modifier = Modifier.size(28.dp)
            )
        }

        Text(
            text = tr("No items yet", "अभी कोई सामान नहीं है"),
            style = TextStyle(
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 25.sp
            ).forBilingualText(tr("No items yet", "अभी कोई सामान नहीं है")),
            color = KwText,
            textAlign = TextAlign.Center
        )

        Text(
            text = tr(
                "Add an item to see its weight and price. Use the mic to say it instead.",
                "वजन और भाव देखने के लिए सामान जोड़ें। बोलकर जोड़ने के लिए माइक का उपयोग करें।"
            ),
            style = TextStyle(
                fontSize = 14.sp,
                lineHeight = 21.sp
            ).forBilingualText(
                tr(
                    "Add an item to see its weight and price. Use the mic to say it instead.",
                    "वजन और भाव देखने के लिए सामान जोड़ें। बोलकर जोड़ने के लिए माइक का उपयोग करें।"
                )
            ),
            color = KwTextSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(4.dp))

        KwPrimaryButton(
            text = tr("Add item", "सामान जोड़ें"),
            leadingIcon = Icons.Default.Add,
            onClick = onAddItem,
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .testTag("empty_add_item_button")
        )
    }
}

// ============================================================================
// ITEMS MODE LINE CARD (Same component structure as New Sale Bill — §5)
// ============================================================================

@Composable
private fun CalculatorItemsLineCard(
    line: CalculatorLineState,
    product: Product,
    breakdown: LineCalculationBreakdown,
    onCardTap: () -> Unit,
    onUnitChipClick: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onQuantityTyped: (String) -> Unit
) {
    val displayName = cleanDisplayProductName(product.feedName)
    val isPriceZero = breakdown.effectiveUnitPrice <= BigDecimal.ZERO
    val unitPriceSub = when {
        isPriceZero -> null
        breakdown.unitOption.unitType == BillUnitType.ONE_KG ->
            "${CurrencyUtils.formatInr(breakdown.effectiveUnitPrice, false)} / kg"
        else -> CurrencyUtils.formatInr(breakdown.effectiveUnitPrice, false)
    }
    val fullSub = if (unitPriceSub != null && breakdown.discountRupees > BigDecimal.ZERO) {
        "$unitPriceSub · −${CurrencyUtils.formatInr(breakdown.discountRupees, false)}"
    } else unitPriceSub

    val isDecimalUnit = breakdown.unitOption.unitType != BillUnitType.BAG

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
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top row: wraps up to 2 lines (never truncated), line total 17sp bold right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onCardTap),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = displayName,
                        style = TextStyle(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 22.sp
                        ).forBilingualText(displayName),
                        color = KwText,
                        maxLines = 2
                    )
                    if (isPriceZero) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            KwQuietTerracottaPill(tr("Set price", "भाव डालें"))
                            Text(
                                text = tr("Set a price to include this item", "इस सामान को जोड़ने के लिए भाव डालें"),
                                fontSize = 12.sp,
                                color = KwUdhari
                            )
                        }
                    } else if (fullSub != null) {
                        Text(
                            text = fullSub,
                            style = TextStyle(
                                fontSize = 13.sp,
                                fontFeatureSettings = TabularNumsFeature
                            ),
                            color = KwTextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = CurrencyUtils.formatInr(breakdown.lineTotal, false),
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

            // Bottom row: Unit chip on left + 44dp Stepper with typed number on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = onUnitChipClick,
                    shape = RoundedCornerShape(12.dp),
                    color = KwRaised,
                    border = BorderStroke(1.dp, KwBorder),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .defaultMinSize(minHeight = KwTokens.MIN_TAP_AREA_DP.dp)
                        .testTag("calc_unit_chip_${line.productId}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = breakdown.unitOption.label,
                            style = TextStyle(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = TabularNumsFeature
                            ).forBilingualText(breakdown.unitOption.label),
                            color = KwText
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = tr("Change unit", "इकाई बदलें"),
                            tint = KwTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                KwBillStepper(
                    quantityText = line.unitQtyStr,
                    onDecrement = onDecrement,
                    onIncrement = onIncrement,
                    onQuantityValueChange = onQuantityTyped,
                    isDecimal = isDecimalUnit
                )
            }
        }
    }
}

// ============================================================================
// BUDGET MODE TOP CARD (§6, §10, §12)
// ============================================================================

@Composable
private fun CalculatorBudgetTopCard(
    budgetText: String,
    onBudgetChange: (String) -> Unit,
    roundingStepLabel: String,
    onOpenRoundingSheet: () -> Unit,
    splitMode: BudgetSplitMode,
    onSelectSplitMode: (BudgetSplitMode) -> Unit
) {
    var budgetFocused by remember { mutableStateOf(false) }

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
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Side-by-side: Total budget (52dp, ₹ prefix, 22sp bold) + Round weight down to selector (52dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    modifier = Modifier.weight(1.15f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = tr("Total budget", "कुल बजट"),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val fieldShape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (budgetFocused) {
                                    Modifier
                                        .border(3.dp, KwFocusRing, RoundedCornerShape(16.dp))
                                        .padding(2.dp)
                                } else Modifier
                            )
                            .height(KwTokens.INPUT_HEIGHT_DP.dp)
                            .clip(fieldShape)
                            .background(KwBg)
                            .border(
                                width = if (budgetFocused) 1.5.dp else 1.dp,
                                color = if (budgetFocused) KwPrimary else KwBorderStrong,
                                shape = fieldShape
                            )
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "₹",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwTextSecondary
                            )
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (budgetText.isEmpty()) {
                                    Text(
                                        text = "0",
                                        style = TextStyle(
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = TabularNumsFeature
                                        ),
                                        color = KwTextMuted
                                    )
                                }
                                BasicTextField(
                                    value = budgetText,
                                    onValueChange = onBudgetChange,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    textStyle = TextStyle(
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwText,
                                        fontFeatureSettings = TabularNumsFeature
                                    ),
                                    cursorBrush = SolidColor(KwPrimary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { budgetFocused = it.isFocused }
                                        .testTag("budget_amount_input")
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(0.85f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = tr("Round weight down to", "वजन राउंड डाउन"),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        onClick = onOpenRoundingSheet,
                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                        color = KwBg,
                        border = BorderStroke(1.dp, KwBorderStrong),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(KwTokens.INPUT_HEIGHT_DP.dp)
                            .testTag("round_weight_dropdown_btn")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = roundingStepLabel,
                                style = TextStyle(
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = KwText,
                                maxLines = 1,
                                softWrap = false
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = tr("Select rounding step", "राउंडिंग स्टेप चुनें"),
                                tint = KwTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Neutral 4-segment control: Equal | Ratio | Amount | Weight (NO ratio presets!)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("Split by", "बांटने का तरीका"),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )
                val modes = listOf(
                    BudgetSplitMode.EQUAL,
                    BudgetSplitMode.RATIO,
                    BudgetSplitMode.AMOUNT,
                    BudgetSplitMode.WEIGHT
                )
                KwSegmentedControl(
                    options = listOf(
                        tr("Equal", "बराबर"),
                        tr("Ratio", "अनुपात"),
                        tr("Amount", "राशि"),
                        tr("Weight", "वजन")
                    ),
                    selectedIndex = modes.indexOf(splitMode).coerceAtLeast(0),
                    onSelect = { idx -> onSelectSplitMode(modes[idx]) },
                    optionTestTags = listOf(
                        "split_mode_equal",
                        "split_mode_ratio",
                        "split_mode_amount",
                        "split_mode_weight"
                    )
                )
            }
        }
    }
}

// ============================================================================
// BUDGET MODE RESULT ROW CARD (§6, §10, §11, §12, §13)
// ============================================================================

@Composable
private fun CalculatorBudgetResultCard(
    row: CalculatorBudgetRowResult,
    lineState: CalculatorLineState,
    splitMode: BudgetSplitMode,
    hasBudget: Boolean,
    showLockButton: Boolean,
    canToggleLock: Boolean,
    onRowTap: () -> Unit,
    onRatioChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onWeightChange: (String) -> Unit,
    onToggleLock: () -> Unit
) {
    val cardBg = if (row.isLocked) KwRaised else KwCard
    val cardBorder = if (row.isLocked) KwBorderStrong else KwBorder

    val weightDisplay = if (row.bagOnly) {
        if (row.allocatedBags == 1) "1 bag" else "${row.allocatedBags} bags"
    } else {
        formatCalculatorWeightKg(row.allocatedKg)
    }
    val amountDisplay = formatBudgetInrPaise(row.actualAmount)

    Surface(
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Left: Name (wraps) + Rate
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onRowTap),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = row.productName,
                        style = TextStyle(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 22.sp
                        ).forBilingualText(row.productName),
                        color = KwText,
                        maxLines = 2
                    )
                    if (row.hasNoPrice) {
                        KwQuietTerracottaPill(tr("Set price", "भाव डालें"))
                    } else if (row.bagOnly) {
                        Text(
                            text = tr(
                                "Sold by the pack · ${CurrencyUtils.formatInr(row.bagRate, false)} / pack",
                                "केवल पैकेट में · ${CurrencyUtils.formatInr(row.bagRate, false)} / पैकेट"
                            ),
                            style = TextStyle(
                                fontSize = 12.5.sp,
                                fontFeatureSettings = TabularNumsFeature
                            ),
                            color = KwTextSecondary
                        )
                    } else {
                        Text(
                            text = "${formatBudgetInrSmart(row.ratePerKg)} / kg",
                            style = TextStyle(
                                fontSize = 13.sp,
                                fontFeatureSettings = TabularNumsFeature
                            ),
                            color = KwTextSecondary
                        )
                    }
                }

                // Right: Weight (20sp bold) & Amount with paise (13sp secondary)
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = weightDisplay,
                        style = TextStyle(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumsFeature
                        ),
                        color = KwText,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = amountDisplay,
                        style = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = TabularNumsFeature
                        ),
                        color = KwTextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                // Far right: 44dp Lock button (up to Total - 1 items across Equal, Ratio, Amount & Weight)
                if (showLockButton) {
                    val lockDesc = when {
                        row.isLocked -> tr("Unlock weight", "वजन अनलॉक करें")
                        canToggleLock -> tr("Lock weight", "वजन लॉक करें")
                        else -> tr("Keep at least 1 item unlocked", "कम से कम 1 सामान अनलॉक रखें")
                    }
                    Surface(
                        onClick = onToggleLock,
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            row.isLocked -> KwRaised
                            canToggleLock -> KwBg
                            else -> KwBg.copy(alpha = 0.5f)
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                row.isLocked -> KwBorderStrong
                                canToggleLock -> KwBorder
                                else -> KwBorder.copy(alpha = 0.45f)
                            }
                        ),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .size(KwTokens.MIN_TAP_AREA_DP.dp)
                            .semantics { contentDescription = lockDesc }
                            .testTag("budget_lock_${row.productId}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (row.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = null,
                                tint = when {
                                    row.isLocked -> KwText
                                    canToggleLock -> KwTextMuted
                                    else -> KwTextMuted.copy(alpha = 0.35f)
                                },
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // Per-item input in Ratio, Amount, and Weight modes (44dp tall, §6)
            if (!row.hasNoPrice && splitMode != BudgetSplitMode.EQUAL && !row.isLocked) {
                val showAutoHint = hasBudget && row.isAutoFilled
                val spec = when (splitMode) {
                    BudgetSplitMode.RATIO -> InputSpec(
                        label = tr("Ratio share", "अनुपात हिस्सा"),
                        value = lineState.ratioInputStr,
                        placeholder = "1",
                        isAutoPlaceholder = false,
                        prefix = null,
                        keyboardType = KeyboardType.Decimal,
                        onChange = onRatioChange,
                        errorText = row.ratioError
                    )
                    BudgetSplitMode.AMOUNT -> InputSpec(
                        label = tr("Amount (₹)", "राशि (₹)"),
                        value = lineState.amountInputStr,
                        placeholder = if (showAutoHint) formatCleanDecimalInput(row.targetAmount, maxScale = 2) else "0",
                        isAutoPlaceholder = showAutoHint,
                        prefix = "₹",
                        keyboardType = KeyboardType.Decimal,
                        onChange = onAmountChange,
                        errorText = null
                    )
                    BudgetSplitMode.WEIGHT -> InputSpec(
                        label = if (row.bagOnly) tr("Packs", "पैकेट") else tr("Weight (kg)", "वजन (kg)"),
                        value = lineState.weightInputStr,
                        placeholder = if (showAutoHint) {
                            if (row.bagOnly) row.allocatedBags.toString()
                            else formatCleanDecimalInput(row.allocatedKg, maxScale = 3)
                        } else "0",
                        isAutoPlaceholder = showAutoHint,
                        prefix = null,
                        keyboardType = if (row.bagOnly) KeyboardType.Number else KeyboardType.Decimal,
                        onChange = onWeightChange,
                        errorText = null
                    )
                    BudgetSplitMode.EQUAL -> InputSpec("", "", "", false, null, KeyboardType.Number, {}, null)
                }

                BudgetRowInlineField(
                    label = spec.label,
                    value = spec.value,
                    placeholder = spec.placeholder,
                    isAutoPlaceholder = spec.isAutoPlaceholder,
                    prefix = spec.prefix,
                    keyboardType = spec.keyboardType,
                    onValueChange = spec.onChange,
                    errorText = spec.errorText
                )
            }

            // Inline item-level terracotta warnings (icon + text, never ruby — §10, §11)
            if (row.hasNoPrice) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = KwUdhari,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = tr("Set a price to include this item", "इस सामान को शामिल करने के लिए भाव डालें"),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = KwUdhari
                    )
                }
            } else if (row.notEnoughBudgetForStep) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = KwUdhari,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = tr("Not enough budget left for this item.", "इस सामान के लिए पर्याप्त बजट नहीं बचा।"),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = KwUdhari
                    )
                }
            }
        }
    }
}

private data class InputSpec(
    val label: String,
    val value: String,
    val placeholder: String,
    val isAutoPlaceholder: Boolean,
    val prefix: String?,
    val keyboardType: KeyboardType,
    val onChange: (String) -> Unit,
    val errorText: String?
)

@Composable
private fun BudgetRowInlineField(
    label: String,
    value: String,
    placeholder: String,
    isAutoPlaceholder: Boolean,
    prefix: String?,
    keyboardType: KeyboardType,
    onValueChange: (String) -> Unit,
    errorText: String?
) {
    var focused by remember { mutableStateOf(false) }
    val hasError = !errorText.isNullOrBlank()
    val shape = RoundedCornerShape(12.dp)
    val borderColor = when {
        hasError -> KwUdhari
        focused -> KwPrimary
        else -> KwBorderStrong
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = KwTextSecondary
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (focused && !hasError) {
                        Modifier
                            .border(3.dp, KwFocusRing, RoundedCornerShape(14.dp))
                            .padding(2.dp)
                    } else Modifier
                )
                .height(KwTokens.MIN_TAP_AREA_DP.dp)
                .clip(shape)
                .background(KwBg)
                .border(width = if (focused || hasError) 1.5.dp else 1.dp, color = borderColor, shape = shape)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!prefix.isNullOrBlank()) {
                    Text(
                        text = prefix,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = TextStyle(
                                fontSize = if (isAutoPlaceholder) 15.5.sp else 15.sp,
                                fontWeight = if (isAutoPlaceholder) FontWeight.SemiBold else FontWeight.Medium,
                                fontFeatureSettings = TabularNumsFeature
                            ),
                            color = if (isAutoPlaceholder) KwTextSecondary else KwTextMuted
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                        textStyle = TextStyle(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwText,
                            fontFeatureSettings = TabularNumsFeature
                        ),
                        cursorBrush = SolidColor(KwPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focused = it.isFocused }
                    )
                }
                if (value.isEmpty() && isAutoPlaceholder) {
                    Text(
                        text = tr("Auto", "ऑटो"),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = KwTextMuted
                    )
                }
            }
        }
        if (hasError) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = KwUdhari,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = errorText!!,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = KwUdhari
                )
            }
        }
    }
}

// ============================================================================
// SMALL BOTTOM SHEETS: UNIT PICKER, ROUNDING STEP, SHARE ESTIMATE (§5, §6, §8)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalculatorUnitPickerSheet(
    productName: String,
    options: List<BillUnitOption>,
    selectedUnitType: BillUnitType,
    onSelectUnit: (BillUnitOption) -> Unit,
    onAddAnotherUnitLine: (() -> Unit)?,
    onOpenTodaysRates: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = KwTokens.RADIUS_SHEET_DP.dp, topEnd = KwTokens.RADIUS_SHEET_DP.dp),
        containerColor = KwCard,
        tonalElevation = 0.dp,
        dragHandle = { KwBillSheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KwBillSheetHeader(title = productName, onClose = onDismiss)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { option ->
                    val isSelected = option.unitType == selectedUnitType
                    Surface(
                        onClick = { onSelectUnit(option) },
                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                        color = if (isSelected) KwFilterActiveBg else KwRaised,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) KwPrimary else KwBorder
                        ),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = option.label,
                                style = TextStyle(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = TabularNumsFeature
                                ).forBilingualText(option.label),
                                color = if (isSelected) KwPrimary else KwText
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (option.ratePerUnit > BigDecimal.ZERO) {
                                        CurrencyUtils.formatInr(option.ratePerUnit, false)
                                    } else {
                                        tr("Set price", "भाव डालें")
                                    },
                                    style = TextStyle(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = TabularNumsFeature
                                    ),
                                    color = if (option.ratePerUnit <= BigDecimal.ZERO) KwUdhari else KwText
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = KwPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (onAddAnotherUnitLine != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    KwSecondaryButton(
                        text = tr("Add another unit as separate line", "अलग इकाई में एक और लाइन जोड़ें"),
                        leadingIcon = Icons.Default.Add,
                        onClick = onAddAnotherUnitLine,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Quiet link to Today's Rates (§14 #6)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button, onClick = onOpenTodaysRates)
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocalOffer,
                        contentDescription = null,
                        tint = KwTextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = tr("Manage units in Today's Rates", "आज के भाव में इकाइयाँ बदलें"),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = KwTextSecondary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalculatorRoundingStepSheet(
    selectedStepKg: BigDecimal,
    onSelectStep: (BigDecimal) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = KwTokens.RADIUS_SHEET_DP.dp, topEnd = KwTokens.RADIUS_SHEET_DP.dp),
        containerColor = KwCard,
        tonalElevation = 0.dp,
        dragHandle = { KwBillSheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KwBillSheetHeader(
                title = tr("Round weight down to", "वजन राउंड डाउन करें"),
                onClose = onDismiss
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CalculatorRoundingOptions.forEach { option ->
                    val isSelected = selectedStepKg.compareTo(option.stepKg) == 0
                    Surface(
                        onClick = { onSelectStep(option.stepKg) },
                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                        color = if (isSelected) KwFilterActiveBg else KwRaised,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) KwPrimary else KwBorder
                        ),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = option.label,
                                style = TextStyle(
                                    fontSize = 15.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = if (isSelected) KwPrimary else KwText
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = KwPrimary,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalculatorShareEstimateSheet(
    onShareText: () -> Unit,
    onSharePicture: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = KwTokens.RADIUS_SHEET_DP.dp, topEnd = KwTokens.RADIUS_SHEET_DP.dp),
        containerColor = KwCard,
        tonalElevation = 0.dp,
        dragHandle = { KwBillSheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KwBillSheetHeader(
                title = tr("Share estimate", "पर्चा शेयर करें"),
                onClose = onDismiss
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = tr(
                        "Sends an estimate with today's date, items, weights and total — no bill number or udhari.",
                        "आज की तारीख़, सामान, वजन और कुल राशि के साथ पर्चा भेजा जाएगा — कोई बिल नंबर या उधारी नहीं।"
                    ),
                    fontSize = 13.sp,
                    color = KwTextSecondary
                )
                KwPrimaryButton(
                    text = tr("Share text", "टेक्स्ट शेयर करें"),
                    leadingIcon = Icons.Outlined.TextSnippet,
                    onClick = onShareText,
                    modifier = Modifier.fillMaxWidth()
                )
                KwSecondaryButton(
                    text = tr("Share picture", "फ़ोटो शेयर करें"),
                    leadingIcon = Icons.Default.Image,
                    onClick = onSharePicture,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
