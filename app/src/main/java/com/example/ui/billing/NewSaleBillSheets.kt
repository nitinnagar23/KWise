package com.example.ui.billing

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Customer
import com.example.model.Product
import com.example.reports.SupplierProfileSummary
import com.example.ui.components.KwDeleteConfirmSheet
import com.example.ui.components.KwFilterChip
import com.example.ui.components.KwMoneyState
import com.example.ui.components.KwPrimaryButton
import com.example.ui.components.KwSecondaryButton
import com.example.ui.components.KwSegmentedControl
import com.example.ui.components.KwStatusPill
import com.example.ui.components.formatCustomerSubLine
import com.example.ui.components.kwAmountColorForState
import com.example.ui.rates.RateCardDisplayConfig
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwBorderStrong
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwFilterActiveBg
import com.example.ui.theme.KwFocusRing
import com.example.ui.theme.KwGoldPillBg
import com.example.ui.theme.KwGoldPillBorder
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
import com.example.util.tr
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ============================================================================
// SHARED BUILDING BLOCKS (Guidelines v1.0 & Component Guidelines v2.1)
// ============================================================================

@Composable
fun KwBillSheetDragHandle() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(KwBorderStrong)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(KwBorderStrong)
        )
        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
fun KwBillSheetHeader(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = TextStyle(
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 25.sp
            ).forBilingualText(title),
            color = KwText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Surface(
            onClick = onClose,
            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
            color = KwRaised,
            border = BorderStroke(1.dp, KwBorder),
            shadowElevation = 0.dp,
            modifier = Modifier.size(KwTokens.MIN_TAP_AREA_DP.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = tr("Close", "बंद करें"),
                    tint = KwText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun KwBillFocusInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    prefixText: String? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    singleLine: Boolean = true,
    isTabular: Boolean = false
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isFocused) {
                    Modifier
                        .border(3.dp, KwFocusRing, RoundedCornerShape(16.dp))
                        .padding(2.dp)
                } else {
                    Modifier
                }
            )
            .defaultMinSize(minHeight = KwTokens.INPUT_HEIGHT_DP.dp)
            .clip(shape)
            .background(KwRaised)
            .border(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = if (isFocused) KwPrimary else KwBorder,
                shape = shape
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (leadingIcon != null) {
                leadingIcon()
            }
            if (!prefixText.isNullOrBlank()) {
                Text(
                    text = prefixText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )
            }
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = TextStyle(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal,
                            lineHeight = 22.sp
                        ).forBilingualText(placeholder),
                        color = KwTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    singleLine = singleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    textStyle = TextStyle(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (enabled) KwText else KwTextSecondary,
                        fontFeatureSettings = if (isTabular) TabularNumsFeature else null
                    ),
                    cursorBrush = SolidColor(KwPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                        .onFocusChanged { isFocused = it.isFocused }
                )
            }
            if (trailingContent != null) {
                trailingContent()
            }
        }
    }
}

@Composable
fun KwBillDashedRowButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dashColor = KwBorderStrong
    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp))
            .background(KwRaised.copy(alpha = 0.55f))
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRoundRect(
                color = dashColor,
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                ),
                cornerRadius = CornerRadius(KwTokens.RADIUS_CONTROL_DP.dp.toPx())
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = KwPrimary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = text,
                style = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 22.sp
                ).forBilingualText(text),
                color = KwPrimary
            )
        }
    }
}

/**
 * Ledger-identical Customer row used in Step 1 (selected customer) & Sheet 2 (Select Customer).
 * Follows Guidelines v1.0 §3 & §4 + Component Guidelines v2.1 §6 & §10:
 * - 44dp Wheat Gold avatar with initials
 * - Name + "S/o father · Village" sub-line
 * - Tabular right-aligned amount: Ruby ONLY if overdue; normal KwText for udhari; muted for clear.
 * - Semantic KwStatusPill below amount.
 */
@Composable
internal fun KwBillCustomerRow(
    customer: Customer,
    isOverdue: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingActionLabel: String? = null,
    extraSubLine: String? = null,
    changeButtonLabel: String? = null
) {
    val moneyState = resolveCustomerMoneyState(customer, isOverdue)
    val amountColor = kwAmountColorForState(moneyState)
    val subLine = formatCustomerSubLine(customer.fatherName, customer.village, customer.phone)
    val initials = remember(customer.name) {
        customer.name
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "?" }
    }
    val pillLabel = when (moneyState) {
        KwMoneyState.CLEAR -> tr("Clear", "साफ़")
        KwMoneyState.HAS_UDHARI -> tr("Udhari", "उधारी")
        KwMoneyState.OVERDUE -> tr("Overdue", "बकाया")
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = KwTokens.LIST_ROW_MIN_HEIGHT_DP.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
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
                text = initials,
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
                text = customer.name,
                style = TextStyle(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 22.sp
                ).forBilingualText(customer.name),
                color = KwText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subLine.isNotBlank()) {
                Text(
                    text = subLine,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 19.sp
                    ).forBilingualText(subLine),
                    color = KwTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!extraSubLine.isNullOrBlank()) {
                Text(
                    text = extraSubLine,
                    style = TextStyle(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = TabularNumsFeature
                    ).forBilingualText(extraSubLine),
                    color = KwPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!trailingActionLabel.isNullOrBlank()) {
                Text(
                    text = trailingActionLabel,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwPrimary
                )
            }
        }

        if (!changeButtonLabel.isNullOrBlank()) {
            Surface(
                onClick = onClick,
                shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                color = KwCard,
                border = BorderStroke(1.dp, KwBorderStrong),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .height(44.dp)
                    .testTag("payer_change_btn")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp)
                ) {
                    Text(
                        text = changeButtonLabel,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = CurrencyUtils.formatInr(customer.totalUdhari),
                    style = TextStyle(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = TabularNumsFeature
                    ),
                    color = amountColor,
                    maxLines = 1,
                    softWrap = false
                )
                KwStatusPill(state = moneyState, label = pillLabel)
            }
        }
    }
}

/**
 * 44dp accessible quantity stepper with tappable center value (opens inline or typed edit).
 * Used on Screen 1, Sheet 3 (Add Items), and Sheet 4 (Edit Item Line).
 */
@Composable
internal fun KwBillStepper(
    quantityText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    onQuantityClick: (() -> Unit)? = null,
    onQuantityValueChange: ((String) -> Unit)? = null,
    isDecimal: Boolean = false,
    decrementEnabled: Boolean = true
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            onClick = onDecrement,
            enabled = decrementEnabled,
            shape = RoundedCornerShape(12.dp),
            color = KwRaised,
            border = BorderStroke(1.dp, KwBorderStrong),
            shadowElevation = 0.dp,
            modifier = Modifier.size(KwTokens.STEPPER_BTN_DP.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = tr("Decrease quantity", "मात्रा घटाएं"),
                    tint = if (decrementEnabled) KwText else KwTextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (onQuantityValueChange != null) {
            Box(
                modifier = Modifier
                    .widthIn(min = 56.dp, max = 80.dp)
                    .height(KwTokens.STEPPER_BTN_DP.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(KwRaised)
                    .border(1.dp, KwBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicTextField(
                    value = quantityText,
                    onValueChange = { raw ->
                        val regex = if (isDecimal) Regex("^\\d*\\.?\\d*$") else Regex("^\\d*$")
                        if (raw.isEmpty() || raw.matches(regex)) {
                            onQuantityValueChange(raw)
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isDecimal) KeyboardType.Decimal else KeyboardType.Number
                    ),
                    textStyle = TextStyle(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = KwText,
                        textAlign = TextAlign.Center,
                        fontFeatureSettings = TabularNumsFeature
                    ),
                    cursorBrush = SolidColor(KwPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Surface(
                onClick = { onQuantityClick?.invoke() },
                enabled = onQuantityClick != null,
                shape = RoundedCornerShape(12.dp),
                color = KwCard,
                border = BorderStroke(1.dp, KwBorder),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .widthIn(min = 48.dp)
                    .height(KwTokens.STEPPER_BTN_DP.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 10.dp)
                ) {
                    Text(
                        text = quantityText,
                        style = TextStyle(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumsFeature
                        ),
                        color = KwText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Surface(
            onClick = onIncrement,
            shape = RoundedCornerShape(12.dp),
            color = KwPrimary,
            shadowElevation = 0.dp,
            modifier = Modifier.size(KwTokens.STEPPER_BTN_DP.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = tr("Increase quantity", "मात्रा बढ़ाएं"),
                    tint = com.example.ui.theme.KwOnPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
internal fun KwQuietTerracottaPill(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = KwUdhariPillBg,
        border = BorderStroke(1.dp, KwUdhariPillBorder),
        shadowElevation = 0.dp
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = TabularNumsFeature
            ).forBilingualText(text),
            color = KwUdhari,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

// ============================================================================
// SHEET 2: SELECT CUSTOMER (Guidelines v1.0 §4)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectCustomerSheet(
    customers: List<Customer>,
    overdueCustomerIds: Set<String>,
    onSelectCustomer: (Customer) -> Unit,
    onAddNewCustomer: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    showAddNewCustomer: Boolean = onAddNewCustomer != null,
    title: String? = null,
    excludeCustomerId: String? = null,
    limitLeftByCustomerId: Map<String, BigDecimal?> = emptyMap()
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedVillage by remember { mutableStateOf<String?>(null) }
    val searchFocusRequester = remember { FocusRequester() }

    val eligibleCustomers = remember(customers, excludeCustomerId) {
        customers.filter {
            it.id != "walk_in_customer" &&
                !it.name.equals("Walk-in", ignoreCase = true) &&
                !it.name.equals("Walk-in Cash Customer", ignoreCase = true) &&
                (excludeCustomerId.isNullOrBlank() || it.id != excludeCustomerId)
        }
    }

    val villageChips = remember(eligibleCustomers) { buildVillageChipCounts(eligibleCustomers) }
    val filteredCustomers = remember(eligibleCustomers, selectedVillage, searchQuery) {
        filterBillCustomers(eligibleCustomers, selectedVillage, searchQuery)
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
                title = title ?: tr("Select customer", "ग्राहक चुनें"),
                onClose = onDismiss
            )

            // Search input (auto-focused, green focus ring)
            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                KwBillFocusInputBox(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = tr("Search name, father, village, phone…", "नाम, पिता, गांव, फ़ोन खोजें…"),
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
                    modifier = Modifier.testTag("select_customer_search_input")
                )
            }

            // Village filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                villageChips.forEach { chip ->
                    KwFilterChip(
                        label = chip.label,
                        selected = selectedVillage == chip.village,
                        onClick = { selectedVillage = chip.village }
                    )
                }
            }

            // Count line (proper pluralization per Guidelines v2.0 §8 #5)
            val countLabel = tr(
                "${formatCountPlural(filteredCustomers.size, "customer", "customers")} · A–Z",
                "${filteredCustomers.size} ग्राहक · A–Z"
            )
            Text(
                text = countLabel,
                style = TextStyle(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = TabularNumsFeature
                ).forBilingualText(countLabel),
                color = KwTextMuted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // First row: dashed + New customer (shown in Bills; optional in Reports)
                if (showAddNewCustomer && onAddNewCustomer != null) {
                    item(key = "add_new_customer_row") {
                        KwBillDashedRowButton(
                            text = tr("+ New customer", "+ नया ग्राहक"),
                            icon = Icons.Default.PersonAdd,
                            onClick = onAddNewCustomer,
                            modifier = Modifier.testTag("sheet_new_customer_btn")
                        )
                    }
                }

                if (filteredCustomers.isEmpty()) {
                    item(key = "no_matching_customers") {
                        Surface(
                            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                            color = KwRaised,
                            border = BorderStroke(1.dp, KwBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = tr("No matching customers found.", "कोई मिलता-जुलता ग्राहक नहीं मिला।"),
                                fontSize = 14.sp,
                                color = KwTextSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(filteredCustomers, key = { it.id }) { customer ->
                        val limitLeft = limitLeftByCustomerId[customer.id]
                        val limitLine = limitLeft?.let {
                            tr(
                                "Limit left ${CurrencyUtils.formatInr(it, false)}",
                                "शेष सीमा ${CurrencyUtils.formatInr(it, false)}"
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                            color = KwCard,
                            border = BorderStroke(1.dp, KwBorder),
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            KwBillCustomerRow(
                                customer = customer,
                                isOverdue = overdueCustomerIds.contains(customer.id),
                                onClick = { onSelectCustomer(customer) },
                                extraSubLine = limitLine
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable Supplier Picker Bottom Sheet sharing the exact same Bills SelectCustomerSheet
 * design, search box, village/city filter chips with counts, Wheat Gold avatar, and status pills.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectSupplierSheet(
    suppliers: List<SupplierProfileSummary>,
    onSelectSupplier: (SupplierProfileSummary) -> Unit,
    onDismiss: () -> Unit,
    onAddNewSupplier: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedCity by remember { mutableStateOf<String?>(null) }
    val searchFocusRequester = remember { FocusRequester() }

    val cityChips = remember(suppliers) {
        val chips = mutableListOf(
            VillageChipCount(village = null, label = "All · ${suppliers.size}", count = suppliers.size)
        )
        suppliers
            .map { it.village.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.lowercase(Locale.ROOT) })
            .forEach { (city, count) ->
                chips.add(VillageChipCount(village = city, label = "$city · $count", count = count))
            }
        chips
    }

    val filteredSuppliers = remember(suppliers, selectedCity, searchQuery) {
        val cityFiltered = if (selectedCity.isNullOrBlank()) {
            suppliers
        } else {
            suppliers.filter { it.village.trim().equals(selectedCity!!.trim(), ignoreCase = true) }
        }
        val q = searchQuery.trim()
        val searched = if (q.isEmpty()) {
            cityFiltered
        } else {
            cityFiltered.filter { s ->
                s.name.contains(q, ignoreCase = true) ||
                    s.village.contains(q, ignoreCase = true) ||
                    s.phone.contains(q, ignoreCase = true)
            }
        }
        searched.sortedBy { it.name.trim().lowercase(Locale.ROOT) }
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
                title = tr("Select supplier", "सप्लायर चुनें"),
                onClose = onDismiss
            )

            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                KwBillFocusInputBox(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = tr("Search supplier, village, phone…", "सप्लायर, गाँव, फ़ोन खोजें…"),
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
                    modifier = Modifier.testTag("select_supplier_search_input")
                )
            }

            if (cityChips.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    cityChips.forEach { chip ->
                        KwFilterChip(
                            label = chip.label,
                            selected = selectedCity == chip.village,
                            onClick = { selectedCity = chip.village }
                        )
                    }
                }
            }

            val countLabel = tr(
                "${formatCountPlural(filteredSuppliers.size, "supplier", "suppliers")} · A–Z",
                "${filteredSuppliers.size} सप्लायर · A–Z"
            )
            Text(
                text = countLabel,
                style = TextStyle(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = TabularNumsFeature
                ).forBilingualText(countLabel),
                color = KwTextMuted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onAddNewSupplier != null) {
                    item(key = "add_new_supplier_row") {
                        KwBillDashedRowButton(
                            text = tr("Add new supplier", "नया सप्लायर जोड़ें"),
                            icon = Icons.Default.Add,
                            onClick = onAddNewSupplier,
                            modifier = Modifier.testTag("sheet_new_supplier_btn")
                        )
                    }
                }

                if (filteredSuppliers.isEmpty()) {
                    item(key = "no_matching_suppliers") {
                        Surface(
                            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                            color = KwRaised,
                            border = BorderStroke(1.dp, KwBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = tr("No matching suppliers found.", "कोई मिलता-जुलता सप्लायर नहीं मिला।"),
                                fontSize = 14.sp,
                                color = KwTextSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(filteredSuppliers, key = { it.key }) { supplier ->
                        Surface(
                            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                            color = KwCard,
                            border = BorderStroke(1.dp, KwBorder),
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            KwBillSupplierRow(
                                supplier = supplier,
                                onClick = { onSelectSupplier(supplier) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KwBillSupplierRow(
    supplier: SupplierProfileSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasOwed = supplier.amountOwed > BigDecimal.ZERO
    val hasAdvance = supplier.amountOwed < BigDecimal.ZERO
    val moneyState = if (hasOwed) KwMoneyState.HAS_UDHARI else KwMoneyState.CLEAR
    val amountColor = kwAmountColorForState(moneyState)
    val cityPart = supplier.village.trim()
    val balancePart = when {
        hasOwed -> "You owe ${CurrencyUtils.formatInr(supplier.amountOwed)}"
        hasAdvance -> "Advance ${CurrencyUtils.formatInr(supplier.amountOwed.abs())}"
        else -> ""
    }
    val subLine = listOf(cityPart, balancePart)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
        .ifBlank {
            supplier.phone.trim().ifBlank { tr("Saved supplier", "सेव किया गया सप्लायर") }
        }
    val initials = remember(supplier.name) {
        supplier.name
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "?" }
    }
    val pillLabel = when {
        hasOwed -> tr("You owe", "देना है")
        hasAdvance -> tr("Advance", "अग्रिम")
        else -> tr("Clear", "साफ़")
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = KwTokens.LIST_ROW_MIN_HEIGHT_DP.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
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
                text = initials,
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
                text = supplier.name,
                style = TextStyle(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 22.sp
                ).forBilingualText(supplier.name),
                color = KwText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subLine.isNotBlank()) {
                Text(
                    text = subLine,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 19.sp
                    ).forBilingualText(subLine),
                    color = KwTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = CurrencyUtils.formatInr(supplier.amountOwed.abs()),
                style = TextStyle(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = TabularNumsFeature
                ),
                color = amountColor,
                maxLines = 1,
                softWrap = false
            )
            KwStatusPill(state = moneyState, label = pillLabel)
        }
    }
}

// ============================================================================
// SHEET 3: ADD ITEMS (Guidelines v1.0 §5)
// ============================================================================

private enum class AddItemFilter {
    ALL,
    LOOSE_GRAIN,
    BAGGED,
    OUT_OF_STOCK
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddItemsSheet(
    products: List<Product>,
    cartLines: List<BillCartLine>,
    rateConfigProvider: (Product) -> RateCardDisplayConfig,
    detailedLines: List<Triple<BillCartLine, Product, LineCalculationBreakdown>>,
    onIncrementProduct: (Product, Boolean) -> Unit,
    onDecrementProduct: (Product) -> Unit,
    onEditProductLine: (Product, Boolean) -> Unit, // (product, autoFocusPrice)
    onDismiss: () -> Unit,
    isEstimateMode: Boolean = false
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(AddItemFilter.ALL) }
    var zeroStockConfirmProductId by remember { mutableStateOf<String?>(null) }

    val lineByProductId = remember(detailedLines) {
        detailedLines.associateBy { it.second.id }
    }
    val runningTotal = remember(detailedLines) {
        detailedLines.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.third.lineTotal) }
    }
    val filteredProducts = remember(products, searchQuery, activeFilter) {
        val q = searchQuery.trim()
        products.filter { prod ->
            val matchesQuery = q.isEmpty() || prod.feedName.contains(q, ignoreCase = true)
            val matchesFilter = when (activeFilter) {
                AddItemFilter.ALL -> true
                AddItemFilter.LOOSE_GRAIN -> prod.isLooseOnly
                AddItemFilter.BAGGED -> !prod.isLooseOnly
                AddItemFilter.OUT_OF_STOCK -> prod.currentStockKg <= BigDecimal.ZERO
            }
            matchesQuery && matchesFilter
        }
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
                .heightIn(min = 420.dp, max = 660.dp)
        ) {
            KwBillSheetHeader(
                title = tr("Add items", "सामान जोड़ें"),
                onClose = onDismiss
            )

            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                KwBillFocusInputBox(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = tr("Search item name…", "सामान का नाम खोजें…"),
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
                    modifier = Modifier.testTag("add_items_search_input")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KwFilterChip(
                    label = tr("All", "सभी"),
                    selected = activeFilter == AddItemFilter.ALL,
                    onClick = { activeFilter = AddItemFilter.ALL }
                )
                KwFilterChip(
                    label = tr("Loose grain", "खुला अनाज"),
                    selected = activeFilter == AddItemFilter.LOOSE_GRAIN,
                    onClick = { activeFilter = AddItemFilter.LOOSE_GRAIN }
                )
                KwFilterChip(
                    label = tr("Bagged", "कट्टा / बोरी"),
                    selected = activeFilter == AddItemFilter.BAGGED,
                    onClick = { activeFilter = AddItemFilter.BAGGED }
                )
                KwFilterChip(
                    label = tr("Out of stock", "स्टॉक खत्म"),
                    selected = activeFilter == AddItemFilter.OUT_OF_STOCK,
                    onClick = { activeFilter = AddItemFilter.OUT_OF_STOCK }
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredProducts.isEmpty()) {
                    item(key = "empty_products") {
                        Surface(
                            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                            color = KwRaised,
                            border = BorderStroke(1.dp, KwBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = tr("No items match this filter.", "इस फ़िल्टर से कोई सामान नहीं मिला।"),
                                fontSize = 14.sp,
                                color = KwTextSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(filteredProducts, key = { it.id }) { prod ->
                        val config = rateConfigProvider(prod)
                        val defaultUnit = defaultBillUnitOption(prod, config)
                        val inBillTriple = lineByProductId[prod.id]
                        val isInBill = inBillTriple != null
                        val isPriceZero = defaultUnit.ratePerUnit <= BigDecimal.ZERO
                        val isOutOfStock = prod.currentStockKg <= BigDecimal.ZERO
                        val showInlineZeroStockPrompt = zeroStockConfirmProductId == prod.id

                        val stockDisplay = remember(prod.currentStockKg, prod.safeKgPerBag, prod.isLooseOnly) {
                            if (prod.isLooseOnly) {
                                "${prod.currentStockKg.setScale(0, RoundingMode.DOWN).toPlainString()} kg"
                            } else {
                                val bagsLeft = prod.currentStockKg
                                    .divide(prod.safeKgPerBag, 0, RoundingMode.DOWN)
                                    .toInt()
                                    .coerceAtLeast(0)
                                "$bagsLeft"
                            }
                        }

                        val subLine = if (isInBill && inBillTriple != null) {
                            val b = inBillTriple.third
                            "${b.unitOption.label} · ${CurrencyUtils.formatInr(b.effectiveUnitPrice)}"
                        } else if (isPriceZero) {
                            if (isOutOfStock) tr("Stock 0", "स्टॉक 0")
                            else tr("Stock $stockDisplay", "स्टॉक $stockDisplay")
                        } else {
                            tr(
                                "Stock $stockDisplay · ${CurrencyUtils.formatInr(defaultUnit.ratePerUnit)}",
                                "स्टॉक $stockDisplay · ${CurrencyUtils.formatInr(defaultUnit.ratePerUnit)}"
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                            color = KwCard,
                            border = BorderStroke(1.dp, if (isInBill) KwPrimary.copy(alpha = 0.45f) else KwBorder),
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
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                if (isInBill) {
                                                    onEditProductLine(prod, false)
                                                } else if (isPriceZero) {
                                                    onEditProductLine(prod, true)
                                                }
                                            },
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                        Text(
                                            text = subLine,
                                            style = TextStyle(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                fontFeatureSettings = TabularNumsFeature
                                            ).forBilingualText(subLine),
                                            color = KwTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isPriceZero || isOutOfStock) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (isPriceZero) {
                                                    KwQuietTerracottaPill(tr("Set price", "भाव डालें"))
                                                }
                                                if (isOutOfStock) {
                                                    KwQuietTerracottaPill(tr("Out of stock · 0", "स्टॉक खत्म · 0"))
                                                }
                                            }
                                        }
                                    }

                                    if (isInBill && inBillTriple != null) {
                                        val qtyLabel = inBillTriple.third.quantity
                                            .stripTrailingZeros()
                                            .toPlainString()
                                        KwBillStepper(
                                            quantityText = qtyLabel,
                                            onDecrement = { onDecrementProduct(prod) },
                                            onIncrement = { onIncrementProduct(prod, isOutOfStock) },
                                            onQuantityClick = { onEditProductLine(prod, false) }
                                        )
                                    } else {
                                        Surface(
                                            onClick = {
                                                when {
                                                    isPriceZero -> {
                                                        // Guidelines §5: tapping Add opens Edit Item Line with price focused — never add silently at ₹0
                                                        onEditProductLine(prod, true)
                                                    }
                                                    isOutOfStock && !isEstimateMode -> {
                                                        zeroStockConfirmProductId = prod.id
                                                    }
                                                    else -> {
                                                        onIncrementProduct(prod, isOutOfStock)
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = KwRaised,
                                            border = BorderStroke(1.dp, KwBorder),
                                            shadowElevation = 0.dp,
                                            modifier = Modifier.defaultMinSize(minHeight = KwTokens.MIN_TAP_AREA_DP.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = null,
                                                    tint = KwText,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = tr("Add", "जोड़ें"),
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = KwText
                                                )
                                            }
                                        }
                                    }
                                }

                                // Guidelines §5: Inline confirmation for Out-of-stock item ("Stock is 0. Sell anyway?")
                                if (showInlineZeroStockPrompt) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = KwUdhariPillBg,
                                        border = BorderStroke(1.dp, KwUdhariPillBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = tr("Stock is 0. Sell anyway?", "स्टॉक 0 है। फिर भी बेचें?"),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = KwUdhari,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                TextButton(
                                                    onClick = { zeroStockConfirmProductId = null },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Text(
                                                        text = tr("Cancel", "रद्द"),
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = KwTextSecondary
                                                    )
                                                }
                                                TextButton(
                                                    onClick = {
                                                        zeroStockConfirmProductId = null
                                                        onIncrementProduct(prod, true)
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Text(
                                                        text = tr("Sell anyway", "फिर भी बेचें"),
                                                        fontSize = 13.sp,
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

            // Sticky shadowless bottom bar: item count + running total on left, primary Done on right
            HorizontalDivider(thickness = 1.dp, color = KwBorder)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KwCard)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val countText = if (isEstimateMode) {
                        tr(
                            formatCountPlural(cartLines.size, "item", "items"),
                            "${cartLines.size} सामान"
                        )
                    } else {
                        tr(
                            "${formatCountPlural(cartLines.size, "item", "items")} in bill",
                            "बिल में ${cartLines.size} सामान"
                        )
                    }
                    Text(
                        text = countText,
                        style = TextStyle(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = TabularNumsFeature
                        ).forBilingualText(countText),
                        color = KwTextSecondary
                    )
                    Text(
                        text = CurrencyUtils.formatInr(runningTotal),
                        style = TextStyle(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumsFeature
                        ),
                        color = KwText
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                KwPrimaryButton(
                    text = tr("Done", "हो गया"),
                    onClick = onDismiss,
                    modifier = Modifier
                        .widthIn(min = 124.dp)
                        .testTag("add_items_done_btn")
                )
            }
        }
    }
}

// ============================================================================
// SHEET 4: EDIT ITEM LINE (Guidelines v1.0 §6)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditItemLineSheet(
    product: Product,
    existingLine: BillCartLine?,
    rateConfig: RateCardDisplayConfig,
    canOverrideRate: Boolean,
    gstEnabled: Boolean,
    autoFocusPrice: Boolean,
    onSaveLine: (BillCartLine) -> Unit,
    onRemoveLine: (() -> Unit)?,
    onDismiss: () -> Unit,
    isEstimateMode: Boolean = false
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val unitOptions = remember(product.id, rateConfig) { buildBillUnitOptions(product, rateConfig) }
    val defaultOption = remember(unitOptions) {
        if (existingLine != null) {
            unitOptions.firstOrNull { it.unitType == existingLine.unitType } ?: unitOptions.first()
        } else {
            defaultBillUnitOption(product, rateConfig)
        }
    }

    var selectedUnitType by remember(product.id, existingLine?.id) { mutableStateOf(defaultOption.unitType) }
    val activeOption = unitOptions.firstOrNull { it.unitType == selectedUnitType } ?: unitOptions.first()

    var qtyStr by remember(product.id, existingLine?.id) {
        val initialQty = if (existingLine != null) {
            existingLine.unitQtyStr.ifBlank {
                if (existingLine.unitType == BillUnitType.BAG && existingLine.bagsCount > 0) {
                    existingLine.bagsCount.toString()
                } else {
                    existingLine.looseKgStr.ifBlank { "1" }
                }
            }
        } else {
            "1"
        }
        mutableStateOf(initialQty)
    }
    var priceStr by remember(product.id, existingLine?.id) {
        val initialPrice = existingLine?.unitPriceOverrideStr?.takeIf { it.isNotBlank() }
            ?: if (activeOption.ratePerUnit > BigDecimal.ZERO) activeOption.ratePerUnit.toPlainString() else ""
        mutableStateOf(initialPrice)
    }
    var discountMode by remember(product.id, existingLine?.id) {
        mutableStateOf(existingLine?.discountMode ?: ItemDiscountMode.RUPEE)
    }
    var discountStr by remember(product.id, existingLine?.id) {
        mutableStateOf(existingLine?.discountValueStr ?: "")
    }

    val priceFocusRequester = remember { FocusRequester() }
    LaunchedEffect(autoFocusPrice) {
        if (autoFocusPrice) {
            try {
                priceFocusRequester.requestFocus()
            } catch (_: Throwable) {}
        }
    }

    val canEditPrice = canOverrideRate
    val parsedQty = (qtyStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
    val parsedPrice = priceStr.toBigDecimalOrNull()?.max(BigDecimal.ZERO)
    val overridePrice = if (parsedPrice != null && parsedPrice.compareTo(activeOption.ratePerUnit) != 0) {
        parsedPrice
    } else if (activeOption.ratePerUnit <= BigDecimal.ZERO) {
        parsedPrice ?: BigDecimal.ZERO
    } else {
        null
    }
    val parsedDiscount = (discountStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
    val breakdown = computeLineBreakdown(
        unitOption = activeOption,
        quantity = parsedQty,
        overrideUnitPrice = overridePrice,
        discountMode = discountMode,
        discountValue = parsedDiscount
    )
    val lineGst = if (gstEnabled && breakdown.lineTotal > BigDecimal.ZERO) {
        breakdown.lineTotal.multiply(BigDecimal("5")).divide(BigDecimal("100"), 0, RoundingMode.HALF_UP)
    } else BigDecimal.ZERO

    val canSave = breakdown.quantity > BigDecimal.ZERO && breakdown.effectiveUnitPrice > BigDecimal.ZERO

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
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            KwBillSheetHeader(title = product.feedName, onClose = onDismiss)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Unit selector tiles from Today's Rates
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tr("SELLING UNIT", "बिक्री इकाई"),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        color = KwTextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        unitOptions.forEach { option ->
                            val isSelected = option.unitType == selectedUnitType
                            Surface(
                                onClick = {
                                    selectedUnitType = option.unitType
                                    priceStr = if (option.ratePerUnit > BigDecimal.ZERO) {
                                        option.ratePerUnit.toPlainString()
                                    } else {
                                        ""
                                    }
                                    if (!option.isLooseDecimal) {
                                        val rounded = parsedQty.setScale(0, RoundingMode.HALF_UP)
                                            .max(BigDecimal.ONE)
                                        qtyStr = rounded.toPlainString()
                                    }
                                },
                                shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                                color = if (isSelected) KwFilterActiveBg else KwRaised,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) KwPrimary else KwBorder
                                ),
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 62.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = option.label,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) KwPrimary else KwText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (option.ratePerUnit > BigDecimal.ZERO) {
                                            CurrencyUtils.formatInr(option.ratePerUnit)
                                        } else {
                                            tr("Set price", "भाव डालें")
                                        },
                                        style = TextStyle(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = TabularNumsFeature
                                        ),
                                        color = if (option.ratePerUnit <= BigDecimal.ZERO) KwUdhari
                                        else if (isSelected) KwPrimary else KwTextSecondary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Quantity stepper + typed number
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = tr("Quantity", "मात्रा"),
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwText
                        )
                        Text(
                            text = activeOption.label,
                            fontSize = 12.5.sp,
                            color = KwTextSecondary
                        )
                    }
                    KwBillStepper(
                        quantityText = qtyStr,
                        onDecrement = {
                            val step = BigDecimal.ONE
                            val next = parsedQty.subtract(step).max(if (activeOption.isLooseDecimal) BigDecimal("0.5") else BigDecimal.ONE)
                            qtyStr = next.stripTrailingZeros().toPlainString()
                        },
                        onIncrement = {
                            val next = parsedQty.add(BigDecimal.ONE)
                            qtyStr = next.stripTrailingZeros().toPlainString()
                        },
                        onQuantityValueChange = { qtyStr = it },
                        isDecimal = activeOption.isLooseDecimal,
                        decrementEnabled = parsedQty > BigDecimal.ONE || (activeOption.isLooseDecimal && parsedQty > BigDecimal("0.5"))
                    )
                }

                // 3. Sale price (52dp input)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr("Sale price (per ${activeOption.label})", "बिक्री भाव (प्रति ${activeOption.label})"),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwText
                    )
                    KwBillFocusInputBox(
                        value = priceStr,
                        onValueChange = { raw ->
                            if (canEditPrice && (raw.isEmpty() || raw.matches(Regex("^\\d*\\.?\\d*$")))) {
                                priceStr = raw
                            }
                        },
                        placeholder = tr("Enter price", "भाव लिखें"),
                        prefixText = "₹",
                        keyboardType = KeyboardType.Number,
                        enabled = canEditPrice,
                        focusRequester = if (autoFocusPrice) priceFocusRequester else null,
                        isTabular = true,
                        modifier = Modifier.testTag("edit_line_price_input")
                    )
                    val rateHelper = if (activeOption.ratePerUnit > BigDecimal.ZERO) {
                        if (isEstimateMode) {
                            if (canOverrideRate) {
                                tr(
                                    "Today's rate: ${CurrencyUtils.formatInr(activeOption.ratePerUnit)}. Change it only for this estimate.",
                                    "आज का भाव: ${CurrencyUtils.formatInr(activeOption.ratePerUnit)}। केवल इस पर्चे के लिए बदलें।"
                                )
                            } else {
                                tr(
                                    "Today's rate: ${CurrencyUtils.formatInr(activeOption.ratePerUnit)} (Admin only to override).",
                                    "आज का भाव: ${CurrencyUtils.formatInr(activeOption.ratePerUnit)} (भाव केवल एडमिन बदल सकते हैं)।"
                                )
                            }
                        } else if (canOverrideRate) {
                            tr(
                                "Today's rate: ${CurrencyUtils.formatInr(activeOption.ratePerUnit)}. Change it only for this bill.",
                                "आज का भाव: ${CurrencyUtils.formatInr(activeOption.ratePerUnit)}। केवल इस बिल के लिए बदलें।"
                            )
                        } else {
                            tr(
                                "Today's rate: ${CurrencyUtils.formatInr(activeOption.ratePerUnit)} (Admin only to override).",
                                "आज का भाव: ${CurrencyUtils.formatInr(activeOption.ratePerUnit)} (भाव केवल एडमिन बदल सकते हैं)।"
                            )
                        }
                    } else if (!canOverrideRate) {
                        tr("Price not set in Today's Rates. Ask Admin or Manager to set the rate.", "आज के भाव में रेट नहीं है। एडमिन या मैनेजर से भाव सेट करवाएं।")
                    } else if (isEstimateMode) {
                        tr("Price not set in Today's Rates. Enter price for this estimate.", "आज के भाव में रेट नहीं है। इस पर्चे का भाव दर्ज करें।")
                    } else {
                        tr("Price not set in Today's Rates. Enter sale price for this bill.", "आज के भाव में रेट नहीं है। इस बिल का भाव दर्ज करें।")
                    }
                    Text(
                        text = rateHelper,
                        fontSize = 12.5.sp,
                        color = if (activeOption.ratePerUnit <= BigDecimal.ZERO) KwUdhari else KwTextSecondary
                    )
                }

                // 4. Item discount (Rupee | Percent neutral segmented control)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tr("Item discount", "सामान छूट"),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwText
                    )
                    KwSegmentedControl(
                        options = listOf(tr("Rupee", "रुपये"), tr("Percent", "प्रतिशत")),
                        selectedIndex = if (discountMode == ItemDiscountMode.RUPEE) 0 else 1,
                        onSelect = { idx ->
                            discountMode = if (idx == 0) ItemDiscountMode.RUPEE else ItemDiscountMode.PERCENT
                        }
                    )
                    KwBillFocusInputBox(
                        value = discountStr,
                        onValueChange = { raw ->
                            if (raw.isEmpty() || raw.matches(Regex("^\\d*\\.?\\d*$"))) {
                                discountStr = raw
                            }
                        },
                        placeholder = if (discountMode == ItemDiscountMode.RUPEE) "0" else "0",
                        prefixText = if (discountMode == ItemDiscountMode.RUPEE) "₹" else "%",
                        keyboardType = KeyboardType.Number,
                        isTabular = true
                    )
                }

                // 5. Summary card (Rate - Discount = Line total; GST only if turned on)
                Surface(
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    color = KwRaised,
                    border = BorderStroke(1.dp, KwBorder),
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = tr("Rate (${qtyStr.ifBlank { "0" }} × ${CurrencyUtils.formatInr(breakdown.effectiveUnitPrice)})", "दर (${qtyStr.ifBlank { "0" }} × ${CurrencyUtils.formatInr(breakdown.effectiveUnitPrice)})"),
                                fontSize = 13.5.sp,
                                color = KwTextSecondary
                            )
                            Text(
                                text = CurrencyUtils.formatInr(breakdown.grossAmount),
                                style = TextStyle(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = KwText
                            )
                        }
                        if (breakdown.discountRupees > BigDecimal.ZERO) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = tr("Discount", "छूट"),
                                    fontSize = 13.5.sp,
                                    color = KwTextSecondary
                                )
                                Text(
                                    text = "− ${CurrencyUtils.formatInr(breakdown.discountRupees)}",
                                    style = TextStyle(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = TabularNumsFeature
                                    ),
                                    color = KwText
                                )
                            }
                        }
                        if (gstEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = tr("Est. GST (5%)", "अनुमानित GST (5%)"),
                                    fontSize = 13.5.sp,
                                    color = KwTextSecondary
                                )
                                Text(
                                    text = "+ ${CurrencyUtils.formatInr(lineGst)}",
                                    style = TextStyle(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = TabularNumsFeature
                                    ),
                                    color = KwText
                                )
                            }
                        }
                        HorizontalDivider(thickness = 1.dp, color = KwBorder)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("Line total", "लाइन कुल"),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwText
                            )
                            Text(
                                text = CurrencyUtils.formatInr(if (gstEnabled) breakdown.lineTotal.add(lineGst) else breakdown.lineTotal),
                                style = TextStyle(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = KwText
                            )
                        }
                    }
                }

                // 6. Action row: Destructive-tint Remove + Primary Save item
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (onRemoveLine != null) {
                        Surface(
                            onClick = onRemoveLine,
                            shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                            color = KwOverduePillBg,
                            border = BorderStroke(1.dp, KwOverduePillBorder),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .weight(0.85f)
                                .defaultMinSize(minHeight = KwTokens.BUTTON_HEIGHT_DP.dp)
                                .testTag("edit_line_remove_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = null,
                                    tint = KwOverdue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = tr("Remove", "हटाएं"),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwOverdue,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    KwPrimaryButton(
                        text = tr("Save item", "सामान सेव करें"),
                        enabled = canSave,
                        onClick = {
                            val cleanQty = breakdown.quantity.stripTrailingZeros().toPlainString()
                            val cleanOverride = if (parsedPrice != null && (parsedPrice.compareTo(activeOption.ratePerUnit) != 0 || activeOption.ratePerUnit <= BigDecimal.ZERO)) {
                                parsedPrice.stripTrailingZeros().toPlainString()
                            } else {
                                ""
                            }
                            val updatedLine = (existingLine ?: BillCartLine(productId = product.id)).copy(
                                unitType = activeOption.unitType,
                                unitQtyStr = cleanQty,
                                bagsCount = if (activeOption.unitType == BillUnitType.BAG) {
                                    breakdown.quantity.setScale(0, RoundingMode.HALF_UP).toInt()
                                } else 0,
                                looseKgStr = if (activeOption.unitType == BillUnitType.BAG) {
                                    ""
                                } else {
                                    breakdown.totalKg.stripTrailingZeros().toPlainString()
                                },
                                unitPriceOverrideStr = cleanOverride,
                                discountMode = discountMode,
                                discountValueStr = discountStr.trim(),
                                snapshotUnitRate = activeOption.ratePerUnit,
                                exactAmountPaise = null
                            )
                            onSaveLine(updatedLine)
                        },
                        modifier = Modifier
                            .weight(1.15f)
                            .testTag("edit_line_save_btn")
                    )
                }
            }
        }
    }
}

// ============================================================================
// DISCARD BILL CONFIRMATION SHEET (Guidelines v1.0 §10)
// ============================================================================

@Composable
fun DiscardBillConfirmSheet(
    itemCount: Int,
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit
) {
    KwDeleteConfirmSheet(
        title = tr("Discard this bill?", "क्या यह बिल रद्द करें?"),
        targetName = tr("Your unsaved items will be lost.", "आपके बिना सेव किए गए सामान हट जाएंगे।"),
        detailLine = tr(
            "${formatCountPlural(itemCount, "item", "items")} currently in this bill",
            "इस बिल में अभी $itemCount सामान हैं"
        ),
        confirmLabel = tr("Discard", "हटाएं"),
        onDismiss = onKeepEditing,
        onConfirmDelete = onDiscard
    )
}

// ============================================================================
// EDIT BILL NUMBER & DATE DIALOG (Guidelines v1.0 §3)
// ============================================================================

@Composable
fun EditBillHeaderDialog(
    currentBillNumber: String,
    currentDateMillis: Long,
    onSave: (billNumber: String, dateMillis: Long?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var billNumberInput by remember { mutableStateOf(currentBillNumber) }
    var selectedMillis by remember { mutableStateOf(currentDateMillis) }
    var useCustomDate by remember { mutableStateOf(true) }

    val dateFmt = remember { SimpleDateFormat("d MMM yyyy", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KwCard,
        titleContentColor = KwText,
        textContentColor = KwTextSecondary,
        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
        title = {
            Text(
                text = tr("Bill number & date", "बिल नंबर और तारीख़"),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = KwText
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr("Bill number", "बिल नंबर"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )
                    KwBillFocusInputBox(
                        value = billNumberInput,
                        onValueChange = { billNumberInput = it },
                        placeholder = currentBillNumber,
                        prefixText = "#",
                        isTabular = true
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tr("Bill date & time", "बिल की तारीख़ और समय"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KwSecondaryButton(
                            text = dateFmt.format(Date(selectedMillis)),
                            leadingIcon = Icons.Default.CalendarToday,
                            onClick = {
                                val cal = Calendar.getInstance().apply { timeInMillis = selectedMillis }
                                DatePickerDialog(
                                    pickerThemedContext(context),
                                    { _, y, m, d ->
                                        val updated = Calendar.getInstance().apply {
                                            timeInMillis = selectedMillis
                                            set(y, m, d)
                                        }
                                        selectedMillis = updated.timeInMillis
                                        useCustomDate = true
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        KwSecondaryButton(
                            text = timeFmt.format(Date(selectedMillis)),
                            leadingIcon = Icons.Default.Schedule,
                            onClick = {
                                val cal = Calendar.getInstance().apply { timeInMillis = selectedMillis }
                                TimePickerDialog(
                                    pickerThemedContext(context),
                                    { _, hour, minute ->
                                        val updated = Calendar.getInstance().apply {
                                            timeInMillis = selectedMillis
                                            set(Calendar.HOUR_OF_DAY, hour)
                                            set(Calendar.MINUTE, minute)
                                        }
                                        selectedMillis = updated.timeInMillis
                                        useCustomDate = true
                                    },
                                    cal.get(Calendar.HOUR_OF_DAY),
                                    cal.get(Calendar.MINUTE),
                                    false
                                ).show()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    TextButton(
                        onClick = {
                            selectedMillis = System.currentTimeMillis()
                            useCustomDate = false
                        }
                    ) {
                        Text(
                            text = tr("Reset to now", "अभी का समय रखें"),
                            color = KwPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {
            KwPrimaryButton(
                text = tr("Save", "सेव करें"),
                onClick = {
                    onSave(
                        billNumberInput.trim().ifBlank { currentBillNumber },
                        if (useCustomDate) selectedMillis else null
                    )
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = tr("Cancel", "रद्द करें"),
                    color = KwTextSecondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}
