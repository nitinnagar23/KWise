package com.example.ui.purchases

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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Product
import com.example.purchases.SuppliersLogic
import com.example.ui.billing.KwBillDashedRowButton
import com.example.ui.billing.KwBillFocusInputBox
import com.example.ui.billing.KwBillSheetDragHandle
import com.example.ui.billing.KwBillSheetHeader
import com.example.ui.components.KwPrimaryButton
import com.example.ui.components.KwSecondaryButton
import com.example.ui.components.KwSegmentedControl
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwGoldText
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
import com.example.util.CurrencyUtils
import com.example.util.tr
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import java.util.UUID

// ============================================================================
// SHARED SELECTED SUPPLIER CARD (Matches Customer Billing Select Customer §5 & §8)
// ============================================================================

@Composable
internal fun SelectedSupplierRowCard(
    supplierName: String,
    subtitle: String,
    onSelectOrChange: () -> Unit,
    modifier: Modifier = Modifier,
    emptyPlaceholder: String = tr("Select supplier", "सप्लायर चुनें"),
    canChange: Boolean = true
) {
    Surface(
        onClick = onSelectOrChange,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        color = KwCard,
        border = BorderStroke(1.dp, KwBorder)
    ) {
        if (supplierName.isBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = emptyPlaceholder,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = KwTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(KwRaised)
                            .border(1.dp, KwBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = supplierInitials(supplierName),
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwGoldText
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = supplierName,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 21.sp,
                            color = KwText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                fontSize = 13.sp,
                                color = KwTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (canChange) {
                    Surface(
                        onClick = onSelectOrChange,
                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                        color = KwRaised,
                        border = BorderStroke(1.dp, KwBorder),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("change_supplier_btn")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = tr("Change", "बदलें"),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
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
}

// ============================================================================
// §7.1 ADD ITEM SHEET
// ============================================================================

internal fun formatProductStockMeta(product: Product): String {
    return if (product.isLooseOnly || product.kgPerBag <= BigDecimal.ONE) {
        "Loose · Stock ${CurrencyUtils.formatWeight(product.currentStockKg)} kg"
    } else {
        val bags = product.currentStockKg.divide(product.safeKgPerBag, 0, RoundingMode.FLOOR).toInt()
        val packKg = CurrencyUtils.formatWeight(product.kgPerBag)
        "Pack · $packKg kg · Stock ${SuppliersLogic.formatCountPlural(bags, "pack", "packs")}"
    }
}

internal fun formatProductCompactMeta(product: Product): String {
    return if (product.isLooseOnly || product.kgPerBag <= BigDecimal.ONE) {
        "Loose · Stock ${CurrencyUtils.formatWeight(product.currentStockKg)} kg"
    } else {
        val bags = product.currentStockKg.divide(product.safeKgPerBag, 0, RoundingMode.FLOOR).toInt()
        "Pack · Stock ${SuppliersLogic.formatCountPlural(bags, "pack", "packs")}"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseAddItemSheet(
    itemState: PurchaseItemEditState,
    isNewItem: Boolean,
    canDelete: Boolean,
    onOpenSelectItem: () -> Unit,
    onDeleteItem: (() -> Unit)? = null,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val prod = itemState.selectedProduct
    val isBagged = prod != null && !prod.isLooseOnly && prod.kgPerBag > BigDecimal.ONE
    val packKgLabel = if (prod != null) CurrencyUtils.formatWeight(prod.kgPerBag) else "50"

    val computedLineTotal = calculatePurchaseItemLineTotal(itemState)
    val bagsVal = itemState.bagsInput.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
    val looseVal = itemState.looseKgInput.trim().toBigDecimalOrNull()?.max(BigDecimal.ZERO) ?: BigDecimal.ZERO
    val hasValidQty = prod != null && ((isBagged && bagsVal > 0) || looseVal > BigDecimal.ZERO) && computedLineTotal > BigDecimal.ZERO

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
                title = if (isNewItem) tr("Add item", "आइटम जोड़ें") else tr("Edit item", "आइटम बदलें"),
                onClose = onDismiss
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Item selector row (replaces old dropdown per §7.1)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr("Item", "आइटम"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )
                    Surface(
                        onClick = onOpenSelectItem,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("purchase_add_item_select_row"),
                        shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                        color = KwRaised,
                        border = BorderStroke(1.dp, KwBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = prod?.feedName ?: tr("Select item", "आइटम चुनें"),
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 21.sp,
                                    color = if (prod != null) KwText else KwTextMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (prod != null) {
                                    Text(
                                        text = formatProductCompactMeta(prod),
                                        fontSize = 12.5.sp,
                                        color = KwTextSecondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = tr("Choose item", "आइटम चुनें"),
                                tint = KwTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                if (prod != null) {
                    if (isBagged) {
                        // Row 1: Bags (50 kg) | Loose (kg)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Bags ($packKgLabel kg)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwTextSecondary
                                )
                                KwBillFocusInputBox(
                                    value = itemState.bagsInput,
                                    onValueChange = { raw ->
                                        itemState.bagsInput = raw.filter { it.isDigit() }
                                    },
                                    placeholder = "0",
                                    keyboardType = KeyboardType.Number,
                                    isTabular = true,
                                    modifier = Modifier.testTag("purchase_item_bags_input")
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = tr("Loose (kg)", "खुला (kg)"),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwTextSecondary
                                )
                                KwBillFocusInputBox(
                                    value = itemState.looseKgInput,
                                    onValueChange = { raw ->
                                        itemState.looseKgInput = raw.filter { it.isDigit() || it == '.' }
                                    },
                                    placeholder = tr("Optional", "वैकल्पिक"),
                                    keyboardType = KeyboardType.Decimal,
                                    isTabular = true,
                                    modifier = Modifier.testTag("purchase_item_loose_input")
                                )
                            }
                        }

                        // Row 2: Rate per bag (₹) | Rate per kg (₹)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Rate per bag (₹)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwTextSecondary
                                )
                                KwBillFocusInputBox(
                                    value = itemState.customBagPriceInput,
                                    onValueChange = { raw ->
                                        val clean = raw.filter { it.isDigit() || it == '.' }
                                        itemState.customBagPriceInput = clean
                                        val bagPrice = clean.toBigDecimalOrNull()
                                        if (clean.isBlank()) {
                                            itemState.customKgPriceInput = ""
                                        } else if (bagPrice != null && prod.safeKgPerBag > BigDecimal.ZERO) {
                                            itemState.customKgPriceInput = bagPrice
                                                .divide(prod.safeKgPerBag, 2, RoundingMode.HALF_UP)
                                                .stripTrailingZeros()
                                                .toPlainString()
                                        }
                                    },
                                    placeholder = "0",
                                    prefixText = "₹",
                                    keyboardType = KeyboardType.Decimal,
                                    isTabular = true,
                                    modifier = Modifier.testTag("purchase_item_bag_rate_input")
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Rate per kg (₹)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwTextSecondary
                                )
                                KwBillFocusInputBox(
                                    value = itemState.customKgPriceInput,
                                    onValueChange = { raw ->
                                        val clean = raw.filter { it.isDigit() || it == '.' }
                                        itemState.customKgPriceInput = clean
                                        val kgPrice = clean.toBigDecimalOrNull()
                                        if (clean.isBlank()) {
                                            itemState.customBagPriceInput = ""
                                        } else if (kgPrice != null && prod.safeKgPerBag > BigDecimal.ZERO) {
                                            itemState.customBagPriceInput = kgPrice
                                                .multiply(prod.safeKgPerBag)
                                                .setScale(2, RoundingMode.HALF_UP)
                                                .stripTrailingZeros()
                                                .toPlainString()
                                        }
                                    },
                                    placeholder = "0",
                                    prefixText = "₹",
                                    keyboardType = KeyboardType.Decimal,
                                    isTabular = true,
                                    modifier = Modifier.testTag("purchase_item_kg_rate_input")
                                )
                            }
                        }
                    } else {
                        // Loose-only item: hide unused bag fields (§7.1)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = tr("Loose (kg)", "खुला (kg)"),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwTextSecondary
                                )
                                KwBillFocusInputBox(
                                    value = itemState.looseKgInput,
                                    onValueChange = { raw ->
                                        itemState.looseKgInput = raw.filter { it.isDigit() || it == '.' }
                                    },
                                    placeholder = "0",
                                    keyboardType = KeyboardType.Decimal,
                                    isTabular = true,
                                    modifier = Modifier.testTag("purchase_item_loose_input")
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Rate per kg (₹)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwTextSecondary
                                )
                                KwBillFocusInputBox(
                                    value = itemState.customKgPriceInput,
                                    onValueChange = { raw ->
                                        itemState.customKgPriceInput = raw.filter { it.isDigit() || it == '.' }
                                    },
                                    placeholder = "0",
                                    prefixText = "₹",
                                    keyboardType = KeyboardType.Decimal,
                                    isTabular = true,
                                    modifier = Modifier.testTag("purchase_item_kg_rate_input")
                                )
                            }
                        }
                    }
                }

                // Item total line in 17sp Bold (§7.1)
                HorizontalDivider(color = KwBorder, thickness = 1.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("Item total", "आइटम कुल"),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )
                    Text(
                        text = CurrencyUtils.formatInr(computedLineTotal),
                        style = TextStyle(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumsFeature,
                            textAlign = TextAlign.End
                        ),
                        color = KwText
                    )
                }

                if (!isNewItem && canDelete && onDeleteItem != null) {
                    Surface(
                        onClick = onDeleteItem,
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
                                text = tr("Remove item", "आइटम हटाएं"),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwOverdue
                            )
                        }
                    }
                }

                // Cancel & Done buttons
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
                        text = tr("Done", "ठीक है"),
                        onClick = onConfirm,
                        enabled = hasValidQty,
                        modifier = Modifier
                            .weight(1.25f)
                            .testTag("purchase_add_item_done_btn")
                    )
                }
            }
        }
    }
}

// ============================================================================
// §7.2 SELECT ITEM SHEET (Single-select for Add item, Multi-select for Add supplier)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseSelectItemSheet(
    products: List<Product>,
    suppliedItemNames: List<String> = emptyList(),
    multiSelect: Boolean = false,
    initiallySelectedNames: List<String> = emptyList(),
    onSelectSingle: ((Product) -> Unit)? = null,
    onConfirmMultiSelect: ((List<String>) -> Unit)? = null,
    onAddNewItem: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }
    val selectedNames = remember(initiallySelectedNames) {
        mutableStateListOf(*initiallySelectedNames.distinct().toTypedArray())
    }

    val filteredProducts = remember(products, suppliedItemNames, searchQuery) {
        SuppliersLogic.filterAndSortItemsForPicker(
            products = products,
            suppliedItemNames = suppliedItemNames,
            query = searchQuery
        )
    }

    val suppliedKeys = remember(suppliedItemNames) {
        suppliedItemNames.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }
    }

    LaunchedEffect(Unit) {
        try {
            searchFocusRequester.requestFocus()
        } catch (_: Throwable) {}
    }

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
                .heightIn(min = 380.dp, max = 640.dp)
        ) {
            KwBillSheetHeader(
                title = tr("Select item", "आइटम चुनें"),
                onClose = onDismiss
            )

            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                KwBillFocusInputBox(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = tr("Search item (English or Hindi)", "आइटम खोजें (अंग्रेज़ी या हिंदी)"),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = KwTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingContent = if (searchQuery.isNotEmpty()) {
                        {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = tr("Clear search", "खोज साफ़ करें"),
                                tint = KwTextSecondary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { searchQuery = "" }
                            )
                        }
                    } else null,
                    focusRequester = searchFocusRequester,
                    modifier = Modifier.testTag("select_item_search_input")
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onAddNewItem != null) {
                    item(key = "add_new_item_row") {
                        KwBillDashedRowButton(
                            text = tr("Add new item", "नया आइटम जोड़ें"),
                            icon = Icons.Default.Add,
                            onClick = onAddNewItem,
                            modifier = Modifier.testTag("sheet_add_new_item_btn")
                        )
                    }
                }

                if (filteredProducts.isEmpty()) {
                    item(key = "empty_items") {
                        Surface(
                            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                            color = KwRaised,
                            border = BorderStroke(1.dp, KwBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = tr("No matching items found.", "कोई मिलता-जुलता आइटम नहीं मिला।"),
                                fontSize = 14.sp,
                                color = KwTextSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(filteredProducts, key = { it.id }) { prod ->
                        val prodLower = prod.feedName.trim().lowercase(Locale.ROOT)
                        val isSuppliedByThisSupplier = suppliedKeys.any { sup ->
                            prodLower == sup || prodLower.contains(sup) || sup.contains(prodLower)
                        }
                        val isChecked = multiSelect && selectedNames.any { it.equals(prod.feedName, ignoreCase = true) }

                        Surface(
                            onClick = {
                                if (multiSelect) {
                                    val existing = selectedNames.firstOrNull { it.equals(prod.feedName, ignoreCase = true) }
                                    if (existing != null) selectedNames.remove(existing)
                                    else selectedNames.add(prod.feedName)
                                } else {
                                    onSelectSingle?.invoke(prod)
                                }
                            },
                            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                            color = if (isChecked) KwRaised else KwCard,
                            border = BorderStroke(1.dp, if (isChecked) KwPrimary else KwBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("select_item_row_${prod.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 58.dp)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (multiSelect) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            val existing = selectedNames.firstOrNull { it.equals(prod.feedName, ignoreCase = true) }
                                            if (checked && existing == null) selectedNames.add(prod.feedName)
                                            else if (!checked && existing != null) selectedNames.remove(existing)
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = KwPrimary)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = prod.feedName,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 21.sp,
                                        color = KwText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatProductStockMeta(prod),
                                        fontSize = 12.5.sp,
                                        color = KwTextSecondary
                                    )
                                }

                                if (isSuppliedByThisSupplier && !multiSelect) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = KwRaised,
                                        border = BorderStroke(1.dp, KwPrimary.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = tr("Supplied", "सप्लाई"),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = KwPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (multiSelect) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = KwCard,
                    border = BorderStroke(1.dp, KwBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KwSecondaryButton(
                            text = tr("Cancel", "रद्द करें"),
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                        KwPrimaryButton(
                            text = tr("Done (${selectedNames.size})", "ठीक है (${selectedNames.size})"),
                            onClick = { onConfirmMultiSelect?.invoke(selectedNames.toList()) },
                            modifier = Modifier
                                .weight(1.25f)
                                .testTag("multi_select_items_done_btn")
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// §7.3 NEW ITEM FULL SCREEN (Opened from "+ Add new item")
// ============================================================================

@Composable
fun PurchaseNewItemScreen(
    existingProducts: List<Product>,
    onBack: () -> Unit,
    onSaveProduct: (Product) -> Unit
) {
    BackHandler { onBack() }

    var itemName by remember { mutableStateOf("") }
    var isBagged by remember { mutableStateOf(true) }
    var packSizeKgStr by remember { mutableStateOf("50") }
    var purchaseRateStr by remember { mutableStateOf("") }
    var sellingRateStr by remember { mutableStateOf("") }
    var minStockStr by remember { mutableStateOf("") }

    var showNameRequiredError by remember { mutableStateOf(false) }
    var showRateRequiredError by remember { mutableStateOf(false) }

    val isDuplicateName = remember(existingProducts, itemName) {
        SuppliersLogic.hasDuplicateProductName(existingProducts, itemName)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KwBg)
    ) {
        // Header (§7.3): New item / Added to your stock list
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("new_item_back_btn"),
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("New item", "नया आइटम"),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwText
                )
                Text(
                    text = tr("Added to your stock list", "आपकी स्टॉक सूची में जोड़ा जाएगा"),
                    fontSize = 13.sp,
                    color = KwTextSecondary
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Item name * (Required)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("Item name *", "आइटम का नाम *"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (showNameRequiredError) KwOverdue else KwTextSecondary
                )
                KwBillFocusInputBox(
                    value = itemName,
                    onValueChange = {
                        itemName = it
                        showNameRequiredError = false
                    },
                    placeholder = tr("e.g. Item name", "जैसे आइटम का नाम"),
                    modifier = Modifier.testTag("new_item_name_input")
                )
                if (showNameRequiredError) {
                    Text(
                        text = tr("Required", "आवश्यक"),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwOverdue
                    )
                } else if (isDuplicateName) {
                    Text(
                        text = tr(
                            "An item with this name already exists in your stock list.",
                            "इस नाम का आइटम आपकी स्टॉक सूची में पहले से मौजूद है।"
                        ),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwUdhari
                    )
                }
            }

            // Type: Bagged | Loose
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("Type", "प्रकार"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )
                KwSegmentedControl(
                    options = listOf(tr("Pack / Unit", "पैकेट / यूनिट"), tr("Loose", "खुला")),
                    selectedIndex = if (isBagged) 0 else 1,
                    onSelect = { idx -> isBagged = (idx == 0) }
                )
            }

            // Pack size (kg) — Bagged only
            if (isBagged) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr("Pack size (kg)", "पैक साइज़ (kg)"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )
                    KwBillFocusInputBox(
                        value = packSizeKgStr,
                        onValueChange = { raw -> packSizeKgStr = raw.filter { it.isDigit() || it == '.' } },
                        placeholder = "50",
                        keyboardType = KeyboardType.Decimal,
                        isTabular = true,
                        modifier = Modifier.testTag("new_item_pack_size_input")
                    )
                }
            }

            // Purchase rate per bag/kg (₹) * (Required)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isBagged) {
                        "Purchase rate per bag (₹) *"
                    } else {
                        "Purchase rate per kg (₹) *"
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (showRateRequiredError) KwOverdue else KwTextSecondary
                )
                KwBillFocusInputBox(
                    value = purchaseRateStr,
                    onValueChange = { raw ->
                        purchaseRateStr = raw.filter { it.isDigit() || it == '.' }
                        showRateRequiredError = false
                    },
                    placeholder = if (isBagged) "1300" else "26",
                    prefixText = "₹",
                    keyboardType = KeyboardType.Decimal,
                    isTabular = true,
                    modifier = Modifier.testTag("new_item_purchase_rate_input")
                )
                if (showRateRequiredError) {
                    Text(
                        text = tr("Required", "आवश्यक"),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwOverdue
                    )
                }
            }

            // Selling rate per bag/kg (₹) (Optional)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isBagged) {
                        "Selling rate per bag (₹)"
                    } else {
                        "Selling rate per kg (₹)"
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )
                KwBillFocusInputBox(
                    value = sellingRateStr,
                    onValueChange = { raw -> sellingRateStr = raw.filter { it.isDigit() || it == '.' } },
                    placeholder = tr("Optional", "वैकल्पिक"),
                    prefixText = "₹",
                    keyboardType = KeyboardType.Decimal,
                    isTabular = true,
                    modifier = Modifier.testTag("new_item_selling_rate_input")
                )
            }

            // Minimum stock (Optional)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("Minimum stock", "न्यूनतम स्टॉक"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )
                KwBillFocusInputBox(
                    value = minStockStr,
                    onValueChange = { raw -> minStockStr = raw.filter { it.isDigit() || it == '.' } },
                    placeholder = tr("Optional", "वैकल्पिक"),
                    keyboardType = KeyboardType.Decimal,
                    isTabular = true
                )
                Text(
                    text = tr("Low stock warning appears below this", "इससे कम स्टॉक होने पर चेतावनी दिखेगी"),
                    fontSize = 12.5.sp,
                    color = KwTextSecondary
                )
            }

            // Note card (§7.3)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                color = KwRaised,
                border = BorderStroke(1.dp, KwBorder)
            ) {
                Text(
                    text = tr(
                        "Stock starts at 0 and goes up when you save this purchase bill.",
                        "स्टॉक 0 से शुरू होगा और यह खरीद बिल सेव करने पर बढ़ जाएगा।"
                    ),
                    fontSize = 13.sp,
                    color = KwTextSecondary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        // Fixed bottom bar: Cancel | Save item
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = KwBg,
            border = BorderStroke(1.dp, KwBorder)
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
                    modifier = Modifier.weight(1f)
                )
                val saveContext = androidx.compose.ui.platform.LocalContext.current
                KwPrimaryButton(
                    text = tr("Save item", "आइटम सेव करें"),
                    onClick = {
                        val trimmedName = itemName.trim()
                        val purchaseRate = purchaseRateStr.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO
                        var hasError = false
                        if (trimmedName.isEmpty()) {
                            showNameRequiredError = true
                            hasError = true
                        }
                        if (purchaseRate <= BigDecimal.ZERO) {
                            showRateRequiredError = true
                            hasError = true
                        }
                        if (hasError) return@KwPrimaryButton

                        val kgPerBag = if (isBagged) {
                            packSizeKgStr.trim().toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
                                ?: BigDecimal("50")
                        } else {
                            BigDecimal.ONE
                        }
                        val costPerKg = if (isBagged) {
                            purchaseRate.divide(kgPerBag, 4, RoundingMode.HALF_UP)
                        } else {
                            purchaseRate.setScale(4, RoundingMode.HALF_UP)
                        }
                        val rawSelling = sellingRateStr.trim().toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
                        val sellingPerKg = if (rawSelling != null) {
                            if (isBagged) rawSelling.divide(kgPerBag, 4, RoundingMode.HALF_UP)
                            else rawSelling.setScale(4, RoundingMode.HALF_UP)
                        } else {
                            costPerKg
                        }

                        val newProduct = Product(
                            id = UUID.randomUUID().toString(),
                            feedName = trimmedName,
                            baseUnit = "kg",
                            kgPerBag = kgPerBag,
                            currentStockKg = BigDecimal.ZERO,
                            averagePurchaseCostPerKg = costPerKg,
                            sellingPricePerKg = sellingPerKg,
                            looseSellingPricePerKg = sellingPerKg,
                            isLooseOnly = !isBagged
                        )
                        val minStockVal = minStockStr.trim().toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
                        if (minStockVal != null) {
                            val existingMeta = com.example.ui.inventory.InventoryMetaPrefs.loadMeta(
                                context = saveContext,
                                product = newProduct,
                                purchases = emptyList(),
                                invoices = emptyList()
                            )
                            com.example.ui.inventory.InventoryMetaPrefs.saveMeta(
                                context = saveContext,
                                productId = newProduct.id,
                                meta = if (isBagged) {
                                    existingMeta.copy(reorderBags = minStockVal.toInt().coerceAtLeast(1))
                                } else {
                                    existingMeta.copy(reorderLooseKg = minStockVal)
                                }
                            )
                        }
                        onSaveProduct(newProduct)
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("new_item_save_btn")
                )
            }
        }
    }
}

internal fun calculatePurchaseItemLineTotal(item: PurchaseItemEditState): BigDecimal {
    val prod = item.selectedProduct ?: return BigDecimal.ZERO
    val bags = item.bagsInput.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
    val loose = item.looseKgInput.trim().toBigDecimalOrNull()?.max(BigDecimal.ZERO) ?: BigDecimal.ZERO
    val customBag = item.customBagPriceInput.trim().toBigDecimalOrNull()?.max(BigDecimal.ZERO)
    val customKg = item.customKgPriceInput.trim().toBigDecimalOrNull()?.max(BigDecimal.ZERO)

    val defaultPurchaseKg = prod.averagePurchaseCostPerKg
    val defaultPurchaseBag = if (!prod.isLooseOnly && prod.kgPerBag > BigDecimal.ONE) {
        defaultPurchaseKg.multiply(prod.kgPerBag).setScale(2, RoundingMode.HALF_UP)
    } else null

    val effectiveBag = customBag ?: when {
        customKg != null && !prod.isLooseOnly && prod.kgPerBag > BigDecimal.ONE ->
            customKg.multiply(prod.kgPerBag).setScale(2, RoundingMode.HALF_UP)
        else -> defaultPurchaseBag
    }
    val effectiveKg = customKg ?: when {
        customBag != null && !prod.isLooseOnly && prod.kgPerBag > BigDecimal.ONE ->
            customBag.divide(prod.kgPerBag, 4, RoundingMode.HALF_UP)
        else -> defaultPurchaseKg
    }

    return if (!prod.isLooseOnly && prod.kgPerBag > BigDecimal.ONE && effectiveBag != null) {
        effectiveBag.multiply(BigDecimal(bags)).add(effectiveKg.multiply(loose)).setScale(2, RoundingMode.HALF_UP)
    } else {
        val totalKg = prod.safeKgPerBag.multiply(BigDecimal(bags)).add(loose)
        effectiveKg.multiply(totalKg).setScale(2, RoundingMode.HALF_UP)
    }
}
