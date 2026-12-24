package com.example.ui.purchases

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.PurchaseInvoiceItemRequest
import com.example.model.Product
import com.example.model.PurchaseInvoice
import com.example.model.SupplierKhataSummary
import com.example.purchases.OtherChargeDraft
import com.example.purchases.PurchasePaymentMode
import com.example.purchases.SuppliersLogic
import com.example.reports.SupplierProfileSummary
import com.example.ui.billing.DiscardBillConfirmSheet
import com.example.ui.billing.KwBillDashedRowButton
import com.example.ui.billing.KwBillFocusInputBox
import com.example.ui.billing.SelectSupplierSheet
import com.example.ui.components.KwPrimaryButton
import com.example.ui.components.KwSecondaryButton
import com.example.ui.components.KwSegmentedControl
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwClearPillBg
import com.example.ui.theme.KwOnPrimary
import com.example.ui.theme.KwOverdue
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextMuted
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwTokens
import com.example.ui.theme.KwUdhari
import com.example.ui.theme.KwUdhariPillBg
import com.example.ui.theme.TabularNumsFeature
import com.example.ui.theme.pickerThemedContext
import com.example.util.BillGenerator
import com.example.util.CurrencyUtils
import com.example.util.tr
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

class PurchaseItemEditState(
    val id: String = UUID.randomUUID().toString(),
    selectedProduct: Product? = null,
    initialBags: String = "",
    initialLooseKg: String = "",
    initialBagRate: String = "",
    initialKgRate: String = ""
) {
    var selectedProduct by mutableStateOf(selectedProduct)
    var bagsInput by mutableStateOf(initialBags)
    var looseKgInput by mutableStateOf(initialLooseKg)
    var customBagPriceInput by mutableStateOf(initialBagRate)
    var customKgPriceInput by mutableStateOf(initialKgRate)
}

@Composable
internal fun DashedActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingPlus: Boolean = true
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp))
            .background(KwCard)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRoundRect(
                color = KwPrimary,
                cornerRadius = CornerRadius(
                    KwTokens.RADIUS_CONTROL_DP.dp.toPx(),
                    KwTokens.RADIUS_CONTROL_DP.dp.toPx()
                ),
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )
            )
        }
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (leadingPlus) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = KwPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = KwPrimary
            )
        }
    }
}

// ============================================================================
// §9 ADD / EDIT SUPPLIER FULL SCREEN
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditSupplierScreen(
    existingMetadata: SupplierProfileMetadata?,
    allProducts: List<Product>,
    balancePayable: BigDecimal = BigDecimal.ZERO,
    hasPurchaseBills: Boolean = false,
    onBack: () -> Unit,
    onSaveSupplier: (SupplierProfileMetadata) -> Unit,
    onDeleteSupplier: (() -> Unit)? = null
) {
    BackHandler { onBack() }

    val isEditing = existingMetadata != null
    var firmName by remember(existingMetadata) { mutableStateOf(existingMetadata?.firmName ?: "") }
    var contactPerson by remember(existingMetadata) { mutableStateOf(existingMetadata?.contactPerson ?: "") }

    val phonesState = remember(existingMetadata) {
        val initial = existingMetadata?.phones?.takeIf { it.isNotEmpty() }
            ?.map { item ->
                val stripped = item.number.trim().removePrefix("+91").trim()
                item.copy(number = stripped)
            }
            ?: listOf(SupplierPhoneItem(number = "", tag = "Owner"))
        mutableStateListOf(*initial.toTypedArray())
    }

    var city by remember(existingMetadata) { mutableStateOf(existingMetadata?.city ?: "") }
    var gstin by remember(existingMetadata) { mutableStateOf(existingMetadata?.gstin ?: "") }

    val selectedItems = remember(existingMetadata) {
        val initial = existingMetadata?.itemsSupplied.orEmpty()
        mutableStateListOf(*initial.toTypedArray())
    }

    var showChooseItemsSheet by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    var creditPeriodDays by remember(existingMetadata) {
        mutableIntStateOf(existingMetadata?.creditPeriodDays ?: 15)
    }
    var openingBalanceStr by remember(existingMetadata) {
        val initBal = existingMetadata?.openingBalance ?: BigDecimal.ZERO
        mutableStateOf(if (initBal > BigDecimal.ZERO) initBal.stripTrailingZeros().toPlainString() else "")
    }
    var notes by remember(existingMetadata) { mutableStateOf(existingMetadata?.notes ?: "") }
    var isActiveSupplier by remember(existingMetadata) {
        mutableStateOf(existingMetadata?.isActiveSupplier ?: true)
    }
    var remindBeforeDueDate by remember(existingMetadata) {
        mutableStateOf(existingMetadata?.remindBeforeDueDate ?: true)
    }

    var showFirmRequiredError by remember { mutableStateOf(false) }
    var gstinError by remember { mutableStateOf<String?>(null) }

    val deleteEligibility = remember(hasPurchaseBills, balancePayable) {
        SuppliersLogic.canDeleteSupplier(
            invoiceCount = if (hasPurchaseBills) 1 else 0,
            balanceSigned = balancePayable
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KwBg)
    ) {
        // Header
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
                    .testTag("add_supplier_back_btn"),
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
                    text = if (isEditing) tr("Edit supplier", "सप्लायर बदलें") else tr("Add supplier", "सप्लायर जोड़ें"),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwText
                )
                Text(
                    text = if (isEditing) {
                        existingMetadata?.firmName?.ifBlank { firmName }.orEmpty().ifBlank { tr("Update supplier details", "सप्लायर जानकारी") }
                    } else {
                        tr("New supplier details", "नए सप्लायर की जानकारी")
                    },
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
            // 1. Supplier or firm name * (ONLY required field — ruby label + "Required" text below when empty on save)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("Supplier or firm name *", "सप्लायर या फर्म का नाम *"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (showFirmRequiredError) KwOverdue else KwTextSecondary
                )
                KwBillFocusInputBox(
                    value = firmName,
                    onValueChange = {
                        firmName = it
                        showFirmRequiredError = false
                    },
                    placeholder = tr("e.g. Supplier Firm Name", "जैसे सप्लायर फर्म का नाम"),
                    modifier = Modifier.testTag("supplier_firm_name_input")
                )
                if (showFirmRequiredError) {
                    Text(
                        text = tr("Required", "आवश्यक"),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwOverdue
                    )
                }
            }

            // 2. Contact person (Optional)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("Contact person", "संपर्क व्यक्ति"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )
                KwBillFocusInputBox(
                    value = contactPerson,
                    onValueChange = { contactPerson = it },
                    placeholder = tr("Optional", "वैकल्पिक"),
                    modifier = Modifier.testTag("supplier_contact_person_input")
                )
            }

            // 3. Mobile number (+91 field, + Add another number; NO mobile tags per §9)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr("Mobile number", "मोबाइल नंबर"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )

                phonesState.forEachIndexed { idx, phoneItem ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KwBillFocusInputBox(
                            value = phoneItem.number,
                            onValueChange = { updated ->
                                phonesState[idx] = phoneItem.copy(number = updated.filter { it.isDigit() || it == ' ' })
                            },
                            placeholder = tr("10-digit mobile number", "10 अंकों का मोबाइल नंबर"),
                            prefixText = "+91",
                            keyboardType = KeyboardType.Phone,
                            isTabular = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (phonesState.size > 1) {
                            Surface(
                                onClick = { phonesState.removeAt(idx) },
                                modifier = Modifier.size(44.dp),
                                shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                                color = KwRaised,
                                border = BorderStroke(1.dp, KwBorder)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = tr("Remove number", "नंबर हटाएं"),
                                        tint = KwTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = tr("+ Add another number", "+ एक और नंबर जोड़ें"),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            phonesState.add(SupplierPhoneItem(number = "", tag = "Office"))
                        }
                        .padding(vertical = 4.dp)
                )
            }

            // 4. City or area (Optional)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("City or area", "शहर या क्षेत्र"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )
                KwBillFocusInputBox(
                    value = city,
                    onValueChange = { city = it },
                    placeholder = tr("e.g. City or area", "जैसे शहर या क्षेत्र")
                )
            }

            // 5. GSTIN (optional) — FULL WIDTH so all 15 characters show on one line (§9)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("GSTIN (optional)", "GSTIN (वैकल्पिक)"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (gstinError != null) KwOverdue else KwTextSecondary
                )
                KwBillFocusInputBox(
                    value = gstin,
                    onValueChange = { raw ->
                        gstin = raw.uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }.take(15)
                        gstinError = null
                    },
                    placeholder = "15-character GSTIN",
                    isTabular = true,
                    modifier = Modifier.testTag("supplier_gstin_input")
                )
                if (gstinError != null) {
                    Text(
                        text = gstinError!!,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwOverdue
                    )
                }
            }

            // 6. Items supplied — chosen items as green chips + dashed Choose items button (§9)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr("Items supplied", "सप्लाई किए जाने वाले आइटम"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )

                if (selectedItems.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        selectedItems.forEach { itemLabel ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = KwPrimary
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, top = 7.dp, end = 8.dp, bottom = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = itemLabel,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KwOnPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = tr("Remove", "हटाएं"),
                                        tint = KwOnPrimary,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { selectedItems.remove(itemLabel) }
                                    )
                                }
                            }
                        }
                    }
                }

                DashedActionButton(
                    text = tr("Choose items", "आइटम चुनें"),
                    leadingPlus = true,
                    onClick = { showChooseItemsSheet = true },
                    modifier = Modifier.testTag("supplier_choose_items_btn")
                )
            }

            // 7. Credit period: Cash only | 7 days | 15 days | 30 days
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr("Credit period", "उधार अवधि"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )
                val creditOptions = listOf(0, 7, 15, 30)
                val creditLabels = listOf(
                    tr("Cash only", "नकद"),
                    tr("7 days", "7 दिन"),
                    tr("15 days", "15 दिन"),
                    tr("30 days", "30 दिन")
                )
                val selectedCreditIdx = creditOptions.indexOf(creditPeriodDays).coerceAtLeast(0)
                KwSegmentedControl(
                    options = creditLabels,
                    selectedIndex = selectedCreditIdx,
                    onSelect = { idx -> creditPeriodDays = creditOptions[idx] }
                )
            }

            // 8. Notes (Optional)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("Notes", "नोट्स"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )
                KwBillFocusInputBox(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = tr("Optional", "वैकल्पिक")
                )
            }

            // 9 & 10. Active supplier + Remind me before due date Switches
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                color = KwCard,
                border = BorderStroke(1.dp, KwBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("Active supplier", "सक्रिय सप्लायर"),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwText
                            )
                            Text(
                                text = tr(
                                    "Off hides the supplier when making purchase bills",
                                    "बंद करने पर खरीद बिल बनाते समय यह सप्लायर नहीं दिखेगा"
                                ),
                                fontSize = 12.5.sp,
                                color = KwTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = isActiveSupplier,
                            onCheckedChange = { isActiveSupplier = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = KwPrimary,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = KwBorder
                            ),
                            modifier = Modifier.testTag("supplier_active_switch")
                        )
                    }

                    HorizontalDivider(color = KwBorder, thickness = 1.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("Remind me before due date", "देय तिथि से पहले याद दिलाएं"),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwText
                            )
                            Text(
                                text = tr(
                                    "2 days before each payment is due",
                                    "प्रत्येक भुगतान देय होने से 2 दिन पहले"
                                ),
                                fontSize = 12.5.sp,
                                color = KwTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = remindBeforeDueDate,
                            onCheckedChange = { remindBeforeDueDate = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = KwPrimary,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = KwBorder
                            )
                        )
                    }
                }
            }

            // 11. Opening balance (you owe)
            if (hasPurchaseBills) {
                val lockedOpenBal = existingMetadata?.openingBalance ?: BigDecimal.ZERO
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                    color = KwRaised,
                    border = BorderStroke(1.dp, KwBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("Opening balance (you owe)", "शुरुआती बकाया (देना है)"),
                                fontSize = 13.5.sp,
                                color = KwTextSecondary
                            )
                            Text(
                                text = CurrencyUtils.formatInr(lockedOpenBal),
                                style = TextStyle(
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = KwText
                            )
                        }
                        Text(
                            text = tr(
                                "Can’t be changed after the first purchase bill.",
                                "पहले खरीद बिल के बाद इसे बदला नहीं जा सकता।"
                            ),
                            fontSize = 12.5.sp,
                            color = KwTextSecondary
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr("Opening balance (you owe)", "शुरुआती बकाया (देना है)"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwTextSecondary
                    )
                    KwBillFocusInputBox(
                        value = openingBalanceStr,
                        onValueChange = { raw -> openingBalanceStr = raw.filter { it.isDigit() || it == '.' } },
                        placeholder = "0",
                        prefixText = "₹",
                        keyboardType = KeyboardType.Decimal,
                        isTabular = true
                    )
                }
            }

            // Delete supplier guard (§10: cannot delete if supplier has bills or a balance)
            if (isEditing && onDeleteSupplier != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = tr("Delete supplier", "सप्लायर हटाएं"),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (deleteEligibility.canDelete) KwOverdue else KwTextMuted,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = deleteEligibility.canDelete) {
                                showDeleteConfirmDialog = true
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("delete_supplier_btn")
                    )
                    if (!deleteEligibility.canDelete && deleteEligibility.reason != null) {
                        Text(
                            text = deleteEligibility.reason,
                            fontSize = 12.5.sp,
                            color = KwTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }

        // Sticky Bottom Bar: Cancel | Save supplier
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
                val invalidGstinMessage = tr(
                    "Enter a valid 15-character GSTIN",
                    "कृपया 15 अक्षरों का सही GSTIN दर्ज करें"
                )
                KwPrimaryButton(
                    text = if (isEditing) tr("Save changes", "बदलाव सेव करें") else tr("Save supplier", "सप्लायर सेव करें"),
                    onClick = {
                        var hasErr = false
                        if (firmName.isBlank()) {
                            showFirmRequiredError = true
                            hasErr = true
                        }
                        if (!SuppliersLogic.validateGstin(gstin)) {
                            gstinError = invalidGstinMessage
                            hasErr = true
                        }
                        if (hasErr) return@KwPrimaryButton

                        val openBal = if (hasPurchaseBills) {
                            existingMetadata?.openingBalance ?: BigDecimal.ZERO
                        } else {
                            openingBalanceStr.trim().replace(",", "").toBigDecimalOrNull() ?: BigDecimal.ZERO
                        }
                        val cleanedPhones = phonesState.mapNotNull { item ->
                            val digits = item.number.trim()
                            if (digits.isBlank()) null
                            else item.copy(number = if (digits.startsWith("+")) digits else "+91 $digits")
                        }

                        onSaveSupplier(
                            SupplierProfileMetadata(
                                firmName = firmName.trim(),
                                contactPerson = contactPerson.trim(),
                                phones = cleanedPhones,
                                city = city.trim(),
                                gstin = gstin.trim().uppercase(Locale.ROOT),
                                itemsSupplied = selectedItems.toList(),
                                creditPeriodDays = creditPeriodDays,
                                openingBalance = openBal.max(BigDecimal.ZERO),
                                notes = notes.trim(),
                                isActiveSupplier = isActiveSupplier,
                                remindBeforeDueDate = remindBeforeDueDate
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1.35f)
                        .testTag("save_supplier_btn")
                )
            }
        }
    }

    if (showChooseItemsSheet) {
        PurchaseSelectItemSheet(
            products = allProducts,
            multiSelect = true,
            initiallySelectedNames = selectedItems.toList(),
            onConfirmMultiSelect = { chosen ->
                selectedItems.clear()
                selectedItems.addAll(chosen)
                showChooseItemsSheet = false
            },
            onDismiss = { showChooseItemsSheet = false }
        )
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            containerColor = KwCard,
            title = {
                Text(
                    text = tr("Delete supplier?", "सप्लायर हटाएं?"),
                    fontWeight = FontWeight.Bold,
                    color = KwText
                )
            },
            text = {
                Text(
                    text = tr(
                        "Remove ${firmName.ifBlank { "this supplier" }} from your suppliers list?",
                        "क्या आप इस सप्लायर को सूची से हटाना चाहते हैं?"
                    ),
                    color = KwTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onDeleteSupplier?.invoke()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = KwOverdue, contentColor = Color.White)
                ) {
                    Text(tr("Delete", "हटाएं"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text(tr("Cancel", "रद्द करें"), color = KwTextSecondary)
                }
            }
        )
    }
}

// ============================================================================
// §5 NEW PURCHASE BILL FULL SCREEN
// ============================================================================

@Composable
fun NewPurchaseBillScreen(
    products: List<Product>,
    existingSuppliers: List<String>,
    preselectedSupplier: String?,
    metadataMap: Map<String, SupplierProfileMetadata>,
    supplierSummaries: List<SupplierKhataSummary> = emptyList(),
    onBack: () -> Unit,
    onSaveNewSupplier: ((SupplierProfileMetadata) -> Unit)? = null,
    onSaveNewProduct: (suspend (Product) -> Unit)? = null,
    onSaveInvoice: (
        wholesalerName: String,
        wholesalerPhone: String,
        invoiceNumber: String,
        items: List<PurchaseInvoiceItemRequest>,
        ladhan: BigDecimal,
        utaar: BigDecimal,
        gaadiKiraya: BigDecimal,
        paidAmount: BigDecimal,
        notes: String,
        dateMillis: Long
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedSupplier by remember(preselectedSupplier) { mutableStateOf(preselectedSupplier ?: "") }
    var billDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val itemsState = remember { mutableStateListOf<PurchaseItemEditState>() }

    // Sub-sheets & full-screen overlays
    var showSelectSupplierSheet by remember { mutableStateOf(false) }
    var showAddSupplierOverlay by remember { mutableStateOf(false) }

    var itemBeingEdited by remember { mutableStateOf<PurchaseItemEditState?>(null) }
    var editingOriginalItem by remember { mutableStateOf<PurchaseItemEditState?>(null) }
    var isAddingNewItem by remember { mutableStateOf(false) }
    var showSelectItemSheet by remember { mutableStateOf(false) }
    var showNewItemOverlay by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    // Extra charges (§5: Labour · Load, Labour · Unload, Other charge + Amount, + Add another charge)
    var loadChargeInput by remember { mutableStateOf("") }
    var unloadChargeInput by remember { mutableStateOf("") }
    val otherCharges = remember {
        mutableStateListOf(
            OtherChargeDraft(id = UUID.randomUUID().toString(), name = "", amountInput = "")
        )
    }

    // Payment (§5: Unpaid | Cash | UPI | Bank)
    var paymentMode by remember { mutableStateOf(PurchasePaymentMode.UNPAID) }
    var paidNowInput by remember { mutableStateOf("") }
    var userEditedPaidNow by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Local product list mirror so a newly created item is immediately selectable even before Flow emits
    val localAddedProducts = remember { mutableStateListOf<Product>() }
    val allProducts = remember(products, localAddedProducts.size) {
        val byId = LinkedHashMap<String, Product>()
        products.forEach { byId[it.id] = it }
        localAddedProducts.forEach { byId[it.id] = it }
        byId.values.toList()
    }

    // Handle Back with unsaved items confirmation (§5)
    val handleBack: () -> Unit = {
        if (itemsState.isNotEmpty()) {
            showDiscardDialog = true
        } else {
            onBack()
        }
    }

    // Full-screen inline Add Supplier flow (§6 -> §9 -> returns with new supplier selected!)
    if (showAddSupplierOverlay) {
        AddEditSupplierScreen(
            existingMetadata = null,
            allProducts = allProducts,
            onBack = { showAddSupplierOverlay = false },
            onSaveSupplier = { savedMeta ->
                onSaveNewSupplier?.invoke(savedMeta)
                selectedSupplier = savedMeta.firmName
                showAddSupplierOverlay = false
            }
        )
        return
    }

    // Full-screen inline New Item flow (§7.2 -> §7.3 -> returns to Add item with new item selected & rate filled!)
    if (showNewItemOverlay) {
        val unableToSaveItemMsg = tr("Unable to save new item", "नया आइटम सेव नहीं हो सका")
        PurchaseNewItemScreen(
            existingProducts = allProducts,
            onBack = { showNewItemOverlay = false },
            onSaveProduct = { newProd ->
                scope.launch {
                    try {
                        onSaveNewProduct?.invoke(newProd)
                        localAddedProducts.add(newProd)
                    } catch (e: Exception) {
                        android.widget.Toast.makeText(
                            context,
                            e.message ?: unableToSaveItemMsg,
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                        return@launch
                    }
                }
                val editing = itemBeingEdited ?: PurchaseItemEditState().also {
                    isAddingNewItem = true
                    itemBeingEdited = it
                }
                editing.selectedProduct = newProd
                if (!newProd.isLooseOnly && newProd.kgPerBag > BigDecimal.ONE) {
                    editing.customBagPriceInput = newProd.averagePurchaseCostPerKg
                        .multiply(newProd.kgPerBag)
                        .setScale(2, RoundingMode.HALF_UP)
                        .stripTrailingZeros()
                        .toPlainString()
                }
                editing.customKgPriceInput = newProd.averagePurchaseCostPerKg
                    .setScale(2, RoundingMode.HALF_UP)
                    .stripTrailingZeros()
                    .toPlainString()
                showNewItemOverlay = false
            }
        )
        return
    }

    BackHandler { handleBack() }

    val shortDateFormat = remember { SimpleDateFormat("d MMM", Locale.ENGLISH) }
    val fullDateFormat = remember { SimpleDateFormat("d MMM yyyy", Locale.ENGLISH) }

    // Live totals via SuppliersLogic (§5)
    var itemsSubtotal = BigDecimal.ZERO
    itemsState.forEach { itemsSubtotal = itemsSubtotal.add(calculatePurchaseItemLineTotal(it)) }

    val loadCharge = loadChargeInput.trim().replace(",", "").toBigDecimalOrNull() ?: BigDecimal.ZERO
    val unloadCharge = unloadChargeInput.trim().replace(",", "").toBigDecimalOrNull() ?: BigDecimal.ZERO
    val otherChargeAmounts = otherCharges.map {
        it.amountInput.trim().replace(",", "").toBigDecimalOrNull() ?: BigDecimal.ZERO
    }
    val rawBillTotalBeforePaid = itemsSubtotal
        .add(loadCharge.max(BigDecimal.ZERO))
        .add(unloadCharge.max(BigDecimal.ZERO))
        .add(otherChargeAmounts.fold(BigDecimal.ZERO) { acc, v -> acc.add(v.max(BigDecimal.ZERO)) })

    val rawPaidNow = when {
        paymentMode == PurchasePaymentMode.UNPAID -> BigDecimal.ZERO
        !userEditedPaidNow -> rawBillTotalBeforePaid
        else -> paidNowInput.trim().replace(",", "").toBigDecimalOrNull() ?: BigDecimal.ZERO
    }

    val totals = SuppliersLogic.computePurchaseBillTotals(
        itemsSubtotal = itemsSubtotal,
        loadCharge = loadCharge,
        unloadCharge = unloadCharge,
        otherCharges = otherChargeAmounts,
        rawPaidNow = rawPaidNow,
        paymentMode = paymentMode
    )

    val paidExceedsTotal = paymentMode != PurchasePaymentMode.UNPAID &&
        userEditedPaidNow &&
        rawPaidNow > totals.billTotal

    val selectedSupplierKey = selectedSupplier.trim().lowercase(Locale.ROOT)
    val selectedMeta = metadataMap[selectedSupplierKey]
    val selectedSummary = remember(supplierSummaries, selectedSupplierKey) {
        supplierSummaries.firstOrNull {
            it.wholesalerName.trim().lowercase(Locale.ROOT) == selectedSupplierKey
        }
    }
    val supplierSubtitle = remember(selectedMeta, selectedSummary) {
        val cityPart = selectedMeta?.city?.trim().orEmpty()
        val bal = selectedSummary?.balancePayable ?: BigDecimal.ZERO
        val balPart = when {
            bal > BigDecimal.ZERO -> "You owe ${CurrencyUtils.formatInr(bal)}"
            bal < BigDecimal.ZERO -> "Advance ${CurrencyUtils.formatInr(bal.abs())}"
            else -> ""
        }
        listOf(cityPart, balPart).filter { it.isNotBlank() }.joinToString(" · ")
    }

    val canSaveBill = selectedSupplier.isNotBlank() && itemsState.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KwBg)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = handleBack,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("new_purchase_bill_back_btn"),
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
                    text = tr("New purchase bill", "नया खरीद बिल"),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwText
                )
                Text(
                    text = tr("From supplier", "सप्लायर से खरीद"),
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
            // 1. SUPPLIER (§5: same component as Select customer in customer billing)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("Supplier", "सप्लायर"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )
                SelectedSupplierRowCard(
                    supplierName = selectedSupplier,
                    subtitle = supplierSubtitle,
                    onSelectOrChange = { showSelectSupplierSheet = true },
                    modifier = Modifier.testTag("purchase_wholesaler_input")
                )
            }

            // 2. DATE (§5: full-width field, default "Today, 13 Dec")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("Date", "तारीख"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )
                val isBillToday = remember(billDateMillis) {
                    val nowCal = Calendar.getInstance()
                    val billCal = Calendar.getInstance().apply { timeInMillis = billDateMillis }
                    nowCal.get(Calendar.YEAR) == billCal.get(Calendar.YEAR) &&
                        nowCal.get(Calendar.DAY_OF_YEAR) == billCal.get(Calendar.DAY_OF_YEAR)
                }
                Surface(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = billDateMillis }
                        DatePickerDialog(
                            pickerThemedContext(context),
                            { _, y, m, d ->
                                val picked = Calendar.getInstance().apply {
                                    set(Calendar.YEAR, y)
                                    set(Calendar.MONTH, m)
                                    set(Calendar.DAY_OF_MONTH, d)
                                }
                                billDateMillis = picked.timeInMillis
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp),
                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                    color = KwCard,
                    border = BorderStroke(1.dp, KwBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isBillToday) {
                                "Today, ${shortDateFormat.format(Date(billDateMillis))}"
                            } else {
                                fullDateFormat.format(Date(billDateMillis))
                            },
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwText
                        )
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = null,
                            tint = KwTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // 3. ITEMS (§5: one card with wrapping names, qty × rate, amount, chevron + dashed Add item)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                color = KwCard,
                border = BorderStroke(1.dp, KwBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = tr("Items", "आइटम"),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = KwText
                    )

                    itemsState.forEachIndexed { index, itemState ->
                        val prod = itemState.selectedProduct
                        val prodTitle = prod?.feedName ?: tr("Item", "आइटम")
                        val itemTotal = calculatePurchaseItemLineTotal(itemState)
                        val itemSubtitle = formatPurchaseItemSubtitle(itemState)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    isAddingNewItem = false
                                    editingOriginalItem = itemState
                                    itemBeingEdited = PurchaseItemEditState().apply {
                                        selectedProduct = itemState.selectedProduct
                                        bagsInput = itemState.bagsInput
                                        looseKgInput = itemState.looseKgInput
                                        customBagPriceInput = itemState.customBagPriceInput
                                        customKgPriceInput = itemState.customKgPriceInput
                                    }
                                }
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = prodTitle,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 21.sp,
                                    color = KwText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = itemSubtitle,
                                    fontSize = 13.sp,
                                    color = KwTextSecondary
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = CurrencyUtils.formatInr(itemTotal),
                                    style = TextStyle(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = TabularNumsFeature,
                                        textAlign = TextAlign.End
                                    ),
                                    color = KwText
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = tr("Edit item", "आइटम बदलें"),
                                    tint = KwTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        if (index < itemsState.lastIndex) {
                            HorizontalDivider(color = KwBorder, thickness = 1.dp)
                        }
                    }

                    DashedActionButton(
                        text = tr("Add item", "आइटम जोड़ें"),
                        leadingPlus = true,
                        onClick = {
                            val newItem = PurchaseItemEditState()
                            isAddingNewItem = true
                            itemBeingEdited = newItem
                            showSelectItemSheet = true
                        },
                        modifier = Modifier.testTag("add_item_row_btn")
                    )
                }
            }

            // 4. EXTRA CHARGES (§5: Optional tag; Labour · Load & Labour · Unload; Other charge + Amount; + Add another charge; NO Hindi words!)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                color = KwCard,
                border = BorderStroke(1.dp, KwBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Extra charges", "अतिरिक्त खर्च"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwText
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = KwRaised,
                            border = BorderStroke(1.dp, KwBorder)
                        ) {
                            Text(
                                text = tr("Optional", "वैकल्पिक"),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwTextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }

                    // Side by side: Labour · Load & Labour · Unload
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Labour · Load",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwTextSecondary
                            )
                            KwBillFocusInputBox(
                                value = loadChargeInput,
                                onValueChange = { raw -> loadChargeInput = raw.filter { it.isDigit() || it == '.' } },
                                placeholder = "0",
                                prefixText = "₹",
                                keyboardType = KeyboardType.Decimal,
                                isTabular = true,
                                modifier = Modifier.testTag("ladhan_input")
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Labour · Unload",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwTextSecondary
                            )
                            KwBillFocusInputBox(
                                value = unloadChargeInput,
                                onValueChange = { raw -> unloadChargeInput = raw.filter { it.isDigit() || it == '.' } },
                                placeholder = "0",
                                prefixText = "₹",
                                keyboardType = KeyboardType.Decimal,
                                isTabular = true,
                                modifier = Modifier.testTag("utaar_input")
                            )
                        }
                    }

                    // Dynamic Other charge rows (default empty name with placeholder "Delivery" + Amount)
                    otherCharges.forEachIndexed { idx, draft ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(
                                modifier = Modifier.weight(1.15f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (idx == 0) {
                                    Text(
                                        text = "Other charge",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KwTextSecondary
                                    )
                                }
                                KwBillFocusInputBox(
                                    value = draft.name,
                                    onValueChange = { newName ->
                                        otherCharges[idx] = draft.copy(name = newName)
                                    },
                                    placeholder = "Delivery"
                                )
                            }

                            Column(
                                modifier = Modifier.weight(0.85f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (idx == 0) {
                                    Text(
                                        text = "Amount",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KwTextSecondary
                                    )
                                }
                                KwBillFocusInputBox(
                                    value = draft.amountInput,
                                    onValueChange = { raw ->
                                        otherCharges[idx] = draft.copy(amountInput = raw.filter { it.isDigit() || it == '.' })
                                    },
                                    placeholder = "0",
                                    prefixText = "₹",
                                    keyboardType = KeyboardType.Decimal,
                                    isTabular = true,
                                    modifier = if (idx == 0) Modifier.testTag("gaadi_kiraya_input") else Modifier
                                )
                            }

                            if (otherCharges.size > 1) {
                                Surface(
                                    onClick = { otherCharges.removeAt(idx) },
                                    modifier = Modifier.size(44.dp),
                                    shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp),
                                    color = KwRaised,
                                    border = BorderStroke(1.dp, KwBorder)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = tr("Remove charge", "खर्च हटाएं"),
                                            tint = KwTextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "+ Add another charge",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                otherCharges.add(
                                    OtherChargeDraft(id = UUID.randomUUID().toString(), name = "", amountInput = "")
                                )
                            }
                            .padding(vertical = 2.dp)
                            .testTag("add_another_charge_btn")
                    )
                }
            }

            // 5. PAYMENT (§5: Segmented Unpaid | Cash | UPI | Bank + Paid now field hidden when Unpaid)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                color = KwCard,
                border = BorderStroke(1.dp, KwBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = tr("Payment", "भुगतान"),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = KwText
                    )

                    val modeOptions = listOf(
                        PurchasePaymentMode.UNPAID,
                        PurchasePaymentMode.CASH,
                        PurchasePaymentMode.UPI,
                        PurchasePaymentMode.BANK
                    )
                    val modeLabels = listOf(
                        tr("Unpaid", "बाकी"),
                        tr("Cash", "नकद"),
                        "UPI",
                        tr("Bank", "बैंक")
                    )
                    KwSegmentedControl(
                        options = modeLabels,
                        selectedIndex = modeOptions.indexOf(paymentMode).coerceAtLeast(0),
                        onSelect = { idx ->
                            val nextMode = modeOptions[idx]
                            paymentMode = nextMode
                            if (nextMode == PurchasePaymentMode.UNPAID) {
                                userEditedPaidNow = false
                                paidNowInput = ""
                            } else if (!userEditedPaidNow) {
                                paidNowInput = totals.billTotal.stripTrailingZeros().toPlainString()
                            }
                        }
                    )

                    if (paymentMode != PurchasePaymentMode.UNPAID) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = tr("Paid now", "अभी दिया"),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwTextSecondary
                            )
                            val displayedPaid = if (userEditedPaidNow) {
                                paidNowInput
                            } else {
                                if (totals.billTotal > BigDecimal.ZERO) {
                                    totals.billTotal.stripTrailingZeros().toPlainString()
                                } else ""
                            }
                            KwBillFocusInputBox(
                                value = displayedPaid,
                                onValueChange = { raw ->
                                    userEditedPaidNow = true
                                    paidNowInput = raw.filter { it.isDigit() || it == '.' }
                                },
                                placeholder = "0",
                                prefixText = "₹",
                                keyboardType = KeyboardType.Decimal,
                                isTabular = true,
                                modifier = Modifier.testTag("purchase_paid_input")
                            )
                            if (paidExceedsTotal) {
                                Text(
                                    text = tr(
                                        "Paid now cannot be more than the bill total (${CurrencyUtils.formatInr(totals.billTotal)}).",
                                        "अभी दिया गया भुगतान बिल कुल (${CurrencyUtils.formatInr(totals.billTotal)}) से अधिक नहीं हो सकता।"
                                    ),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwOverdue
                                )
                            }
                        }
                    }
                }
            }

            // 6. SUMMARY CARD (§5: Items, Charges, Bill total, Paid now in Clear green, Added to supplier khata)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                color = KwCard,
                border = BorderStroke(1.dp, KwBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryRow(
                        label = tr("Items", "आइटम"),
                        amountText = CurrencyUtils.formatInr(totals.itemsSubtotal),
                        valueColor = KwText
                    )
                    SummaryRow(
                        label = tr("Charges", "खर्च"),
                        amountText = CurrencyUtils.formatInr(totals.chargesTotal),
                        valueColor = KwText
                    )
                    HorizontalDivider(color = KwBorder, thickness = 1.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Bill total", "बिल कुल"),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwText
                        )
                        Text(
                            text = CurrencyUtils.formatInr(totals.billTotal),
                            style = TextStyle(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumsFeature,
                                textAlign = TextAlign.End
                            ),
                            color = KwText
                        )
                    }
                    SummaryRow(
                        label = tr("Paid now", "अभी दिया"),
                        amountText = CurrencyUtils.formatInr(totals.paidNow),
                        valueColor = KwClear,
                        isBoldValue = true
                    )
                    SummaryRow(
                        label = tr("Added to supplier khata", "सप्लायर खाते में जोड़ा गया"),
                        amountText = CurrencyUtils.formatInr(totals.addedToKhata),
                        valueColor = if (totals.addedToKhata > BigDecimal.ZERO) KwUdhari else KwText,
                        isBoldValue = true
                    )
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = KwOverdue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        // Fixed Bottom Bar: Cancel | Save purchase bill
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
                    onClick = handleBack,
                    modifier = Modifier.weight(1f)
                )
                val selectSupplierFirstMsg = tr("Select a supplier first", "कृपया सप्लायर चुनें")
                val addAtLeastOneItemMsg = tr("Add at least one item", "कृपया कम से कम एक आइटम जोड़ें")
                KwPrimaryButton(
                    text = tr("Save purchase bill", "खरीद बिल सेव करें"),
                    enabled = canSaveBill && !paidExceedsTotal,
                    onClick = {
                        if (selectedSupplier.isBlank()) {
                            errorMessage = selectSupplierFirstMsg
                            return@KwPrimaryButton
                        }
                        val reqItems = mutableListOf<PurchaseInvoiceItemRequest>()
                        for (item in itemsState) {
                            val prod = item.selectedProduct ?: continue
                            val bags = item.bagsInput.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
                            val loose = item.looseKgInput.trim().toBigDecimalOrNull()?.max(BigDecimal.ZERO) ?: BigDecimal.ZERO
                            if (bags == 0 && loose <= BigDecimal.ZERO) continue
                            val customBag = item.customBagPriceInput.trim().toBigDecimalOrNull()
                            val customKg = item.customKgPriceInput.trim().toBigDecimalOrNull()
                            reqItems.add(
                                PurchaseInvoiceItemRequest(
                                    productId = prod.id,
                                    bags = bags,
                                    looseKg = loose,
                                    customBagPrice = customBag,
                                    customPricePerKg = customKg
                                )
                            )
                        }
                        if (reqItems.isEmpty()) {
                            errorMessage = addAtLeastOneItemMsg
                            return@KwPrimaryButton
                        }
                        val metaPhone = metadataMap[selectedSupplier.trim().lowercase(Locale.ROOT)]?.primaryPhone ?: ""
                        val invNo = "P-${(System.currentTimeMillis() / 1000) % 900 + 100}"
                        val builtNote = SuppliersLogic.buildPurchaseChargesNote(paymentMode, otherCharges.toList())
                        onSaveInvoice(
                            selectedSupplier.trim(),
                            metaPhone,
                            invNo,
                            reqItems,
                            totals.loadCharge,
                            totals.unloadCharge,
                            totals.otherChargesTotal,
                            totals.paidNow,
                            builtNote,
                            billDateMillis
                        )
                    },
                    modifier = Modifier
                        .weight(1.45f)
                        .testTag("submit_purchase_invoice_btn")
                )
            }
        }
    }

    // §6 Select Supplier Sheet (inactive suppliers hidden; + Add new supplier opens full Add supplier screen!)
    if (showSelectSupplierSheet) {
        val pickerSuppliers = remember(existingSuppliers, supplierSummaries, metadataMap) {
            val summaryByKey = supplierSummaries.associateBy { it.wholesalerName.trim().lowercase(Locale.ROOT) }
            val allNames = (existingSuppliers + supplierSummaries.map { it.wholesalerName })
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase(Locale.ROOT) }
            allNames.mapNotNull { supName ->
                val key = supName.lowercase(Locale.ROOT)
                val meta = metadataMap[key]
                if (meta?.isActiveSupplier == false) return@mapNotNull null
                val sum = summaryByKey[key]
                SupplierProfileSummary(
                    key = key,
                    name = supName,
                    village = meta?.city?.trim().orEmpty(),
                    phone = meta?.primaryPhone?.trim().orEmpty().ifBlank { sum?.wholesalerPhone.orEmpty() },
                    totalPurchases = sum?.totalPurchases ?: BigDecimal.ZERO,
                    totalPaid = sum?.totalPaid ?: BigDecimal.ZERO,
                    amountOwed = sum?.balancePayable ?: BigDecimal.ZERO,
                    invoiceCount = sum?.invoiceCount ?: 0
                )
            }
        }
        SelectSupplierSheet(
            suppliers = pickerSuppliers,
            onSelectSupplier = { picked ->
                selectedSupplier = picked.name
                errorMessage = null
                showSelectSupplierSheet = false
            },
            onDismiss = { showSelectSupplierSheet = false },
            onAddNewSupplier = {
                showSelectSupplierSheet = false
                showAddSupplierOverlay = true
            }
        )
    }

    // §7.1 Add / Edit Item Sheet (shown when editing an item and Select Item sheet is not open)
    val activeEditingItem = itemBeingEdited
    if (activeEditingItem != null && !showSelectItemSheet) {
        PurchaseAddItemSheet(
            itemState = activeEditingItem,
            isNewItem = isAddingNewItem,
            canDelete = !isAddingNewItem,
            onOpenSelectItem = { showSelectItemSheet = true },
            onDeleteItem = {
                editingOriginalItem?.let { itemsState.remove(it) } ?: itemsState.remove(activeEditingItem)
                editingOriginalItem = null
                itemBeingEdited = null
            },
            onConfirm = {
                val orig = editingOriginalItem
                if (!isAddingNewItem && orig != null) {
                    orig.selectedProduct = activeEditingItem.selectedProduct
                    orig.bagsInput = activeEditingItem.bagsInput
                    orig.looseKgInput = activeEditingItem.looseKgInput
                    orig.customBagPriceInput = activeEditingItem.customBagPriceInput
                    orig.customKgPriceInput = activeEditingItem.customKgPriceInput
                } else if (!itemsState.contains(activeEditingItem)) {
                    itemsState.add(activeEditingItem)
                }
                errorMessage = null
                editingOriginalItem = null
                itemBeingEdited = null
            },
            onDismiss = {
                editingOriginalItem = null
                itemBeingEdited = null
            }
        )
    }

    // §7.2 Select Item Sheet (supplier's itemsSupplied sorted first; + Add new item opens full New item screen!)
    if (showSelectItemSheet) {
        val suppliedNames = selectedMeta?.itemsSupplied.orEmpty()
        PurchaseSelectItemSheet(
            products = allProducts,
            suppliedItemNames = suppliedNames,
            multiSelect = false,
            onSelectSingle = { pickedProd ->
                val target = itemBeingEdited ?: PurchaseItemEditState().also {
                    isAddingNewItem = true
                    itemBeingEdited = it
                }
                target.selectedProduct = pickedProd
                if (!pickedProd.isLooseOnly && pickedProd.kgPerBag > BigDecimal.ONE) {
                    val bagRate = pickedProd.averagePurchaseCostPerKg
                        .multiply(pickedProd.kgPerBag)
                        .setScale(2, RoundingMode.HALF_UP)
                    target.customBagPriceInput = if (bagRate > BigDecimal.ZERO) bagRate.stripTrailingZeros().toPlainString() else ""
                    if (target.bagsInput.isBlank() && target.looseKgInput.isBlank()) {
                        target.bagsInput = "10"
                    }
                } else {
                    target.bagsInput = ""
                    target.customBagPriceInput = ""
                }
                val kgRate = pickedProd.averagePurchaseCostPerKg.setScale(2, RoundingMode.HALF_UP)
                target.customKgPriceInput = if (kgRate > BigDecimal.ZERO) kgRate.stripTrailingZeros().toPlainString() else ""
                showSelectItemSheet = false
            },
            onAddNewItem = {
                showSelectItemSheet = false
                showNewItemOverlay = true
            },
            onDismiss = {
                showSelectItemSheet = false
                if (isAddingNewItem && itemBeingEdited?.selectedProduct == null) {
                    itemBeingEdited = null
                }
            }
        )
    }

    // §5 Discard confirmation when tapping Back with unsaved items
    if (showDiscardDialog) {
        DiscardBillConfirmSheet(
            itemCount = itemsState.size,
            onKeepEditing = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onBack()
            }
        )
    }
}

@Composable
private fun SummaryRow(
    label: String,
    amountText: String,
    valueColor: Color,
    isBoldValue: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = KwTextSecondary
        )
        Text(
            text = amountText,
            style = TextStyle(
                fontSize = 15.sp,
                fontWeight = if (isBoldValue) FontWeight.Bold else FontWeight.SemiBold,
                fontFeatureSettings = TabularNumsFeature,
                textAlign = TextAlign.End
            ),
            color = valueColor
        )
    }
}

private fun formatPurchaseItemSubtitle(item: PurchaseItemEditState): String {
    val prod = item.selectedProduct ?: return ""
    val bags = item.bagsInput.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
    val loose = item.looseKgInput.trim().toBigDecimalOrNull()?.max(BigDecimal.ZERO) ?: BigDecimal.ZERO
    val customBag = item.customBagPriceInput.trim().toBigDecimalOrNull()
    val customKg = item.customKgPriceInput.trim().toBigDecimalOrNull()
    val defaultPurchaseBag = prod.averagePurchaseCostPerKg.multiply(prod.safeKgPerBag).setScale(2, RoundingMode.HALF_UP)
    val effectiveBag = customBag ?: defaultPurchaseBag
    val effectiveKg = customKg ?: prod.averagePurchaseCostPerKg

    return when {
        !prod.isLooseOnly && bags > 0 && loose.compareTo(BigDecimal.ZERO) == 0 -> {
            "${SuppliersLogic.formatCountPlural(bags, "bag", "bags")} × ${CurrencyUtils.formatInr(effectiveBag)}"
        }
        !prod.isLooseOnly && bags > 0 && loose > BigDecimal.ZERO -> {
            "${SuppliersLogic.formatCountPlural(bags, "bag", "bags")} + ${CurrencyUtils.formatWeight(loose)} kg"
        }
        else -> {
            "${CurrencyUtils.formatWeight(loose)} kg × ${CurrencyUtils.formatInr(effectiveKg)}"
        }
    }
}

// ============================================================================
// PURCHASE INVOICE DETAILS DIALOG (§10 Sold-stock delete warning + §11 Clean English labels)
// ============================================================================

@Composable
fun PurchaseInvoiceDetailsDialog(
    invoice: PurchaseInvoice,
    products: List<Product> = emptyList(),
    onDeleteInvoice: ((allowSoldStockOverride: Boolean) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    val items = remember(invoice) { invoice.getItems() }
    val shortNo = remember(invoice) { formatShortPurchaseBillNo(invoice.invoiceNumber, 1) }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    val productsById = remember(products) { products.associateBy { it.id } }
    val hasSoldConflict = remember(invoice, productsById) {
        SuppliersLogic.hasSoldStockConflict(invoice, productsById)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KwCard,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Purchase #$shortNo",
                        fontWeight = FontWeight.Bold,
                        color = KwText
                    )
                    Text(
                        text = "${invoice.wholesalerName} · ${dateFormat.format(Date(invoice.date))}",
                        fontSize = 12.5.sp,
                        color = KwTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val isPaid = invoice.balanceAmount <= BigDecimal.ZERO
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isPaid) KwClearPillBg else KwUdhariPillBg
                ) {
                    Text(
                        text = if (isPaid) "Paid" else if (invoice.paidAmount > BigDecimal.ZERO) "Part paid" else "Unpaid",
                        color = if (isPaid) KwClear else KwUdhari,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items.forEach { item ->
                    val qtyDesc = if (item.bags > 0) {
                        SuppliersLogic.formatCountPlural(item.bags, "bag", "bags")
                    } else {
                        "${CurrencyUtils.formatWeight(item.totalKg)} kg"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "${item.feedName} × $qtyDesc",
                            fontSize = 13.5.sp,
                            color = KwText,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            text = CurrencyUtils.formatInr(item.itemCost),
                            style = TextStyle(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumsFeature,
                                textAlign = TextAlign.End
                            ),
                            color = KwText
                        )
                    }
                }

                val extra = invoice.ladhan.add(invoice.utaar).add(invoice.gaadiKiraya)
                if (extra > BigDecimal.ZERO) {
                    HorizontalDivider(color = KwBorder)
                    if (invoice.ladhan > BigDecimal.ZERO) {
                        SummaryRow("Labour · Load", CurrencyUtils.formatInr(invoice.ladhan), KwText)
                    }
                    if (invoice.utaar > BigDecimal.ZERO) {
                        SummaryRow("Labour · Unload", CurrencyUtils.formatInr(invoice.utaar), KwText)
                    }
                    if (invoice.gaadiKiraya > BigDecimal.ZERO) {
                        SummaryRow("Other charges", CurrencyUtils.formatInr(invoice.gaadiKiraya), KwText)
                    }
                }

                HorizontalDivider(color = KwBorder)

                SummaryRow("Bill total", CurrencyUtils.formatInr(invoice.totalInvoiceCost), KwText, isBoldValue = true)
                SummaryRow("Paid now", CurrencyUtils.formatInr(invoice.paidAmount), KwClear, isBoldValue = true)
                if (invoice.balanceAmount > BigDecimal.ZERO) {
                    SummaryRow("Added to supplier khata", CurrencyUtils.formatInr(invoice.balanceAmount), KwUdhari, isBoldValue = true)
                }

                if (onDeleteInvoice != null) {
                    HorizontalDivider(color = KwBorder)
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = KwOverdue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tr("Delete purchase bill", "खरीद बिल हटाएं"),
                            color = KwOverdue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { BillGenerator.sharePurchaseInvoice(context, invoice) },
                colors = ButtonDefaults.buttonColors(containerColor = KwPrimary, contentColor = KwOnPrimary)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(tr("Share", "शेयर"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Close", "बंद करें"), color = KwTextSecondary)
            }
        }
    )

    if (showDeleteConfirm && onDeleteInvoice != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = KwCard,
            title = {
                Text(
                    text = tr("Delete purchase bill?", "खरीद बिल हटाएं?"),
                    fontWeight = FontWeight.Bold,
                    color = KwText
                )
            },
            text = {
                Text(
                    text = if (hasSoldConflict) {
                        tr(
                            "Stock for this item is already sold. Delete anyway?",
                            "इस आइटम का स्टॉक पहले ही बिक चुका है। फिर भी हटाएं?"
                        )
                    } else {
                        tr(
                            "Deleting this bill will remove the stock it added and update the supplier balance and Cashbook.",
                            "यह बिल हटाने से जुड़ा स्टॉक हट जाएगा और सप्लायर खाता व कैशबुक अपडेट होंगे।"
                        )
                    },
                    color = KwTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteInvoice(hasSoldConflict)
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

@Composable
fun RecordSupplierPaymentDialog(
    wholesalerName: String,
    outstandingBalance: BigDecimal,
    availableSuppliers: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onRecordPayment: (selectedWholesaler: String, amount: BigDecimal, paymentMode: String, note: String) -> Unit
) {
    var chosenSupplier by remember(wholesalerName, availableSuppliers) {
        mutableStateOf(wholesalerName.ifBlank { availableSuppliers.firstOrNull() ?: "" })
    }
    var supplierDropdownOpen by remember { mutableStateOf(false) }
    var amountInput by remember { mutableStateOf("") }
    var paymentMode by remember { mutableStateOf("CASH") }
    var noteInput by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KwCard,
        title = {
            Column {
                Text(
                    text = tr("Pay supplier", "सप्लायर भुगतान"),
                    fontWeight = FontWeight.Bold,
                    color = KwText
                )
                if (chosenSupplier.isNotBlank()) {
                    Text(
                        text = chosenSupplier,
                        fontSize = 13.sp,
                        color = KwPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (wholesalerName.isBlank() && availableSuppliers.isNotEmpty()) {
                    SelectedSupplierRowCard(
                        supplierName = chosenSupplier,
                        subtitle = "",
                        onSelectOrChange = { supplierDropdownOpen = true }
                    )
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
                        onValueChange = { amountInput = it.filter { c -> c.isDigit() || c == '.' } },
                        placeholder = "0",
                        prefixText = "₹",
                        keyboardType = KeyboardType.Decimal,
                        isTabular = true,
                        modifier = Modifier.testTag("supplier_pay_amount_input")
                    )
                }

                val modes = listOf("CASH", "UPI", "BANK")
                KwSegmentedControl(
                    options = listOf("Cash", "UPI", "Bank"),
                    selectedIndex = modes.indexOf(paymentMode).coerceAtLeast(0),
                    onSelect = { paymentMode = modes[it] }
                )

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

                if (error != null) {
                    Text(error!!, color = KwOverdue, fontSize = 12.5.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountInput.trim().replace(",", "").toBigDecimalOrNull() ?: BigDecimal.ZERO
                    if (amt <= BigDecimal.ZERO) {
                        error = "Enter a valid payment amount"
                        return@Button
                    }
                    onRecordPayment(chosenSupplier, amt, paymentMode, noteInput.trim())
                },
                colors = ButtonDefaults.buttonColors(containerColor = KwPrimary, contentColor = KwOnPrimary),
                modifier = Modifier.testTag("confirm_supplier_payment_btn")
            ) {
                Text(tr("Save payment", "भुगतान सेव करें"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Cancel", "रद्द करें"), color = KwTextSecondary)
            }
        }
    )

    if (supplierDropdownOpen) {
        val pickerSuppliers = remember(availableSuppliers) {
            availableSuppliers.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase(Locale.ROOT) }
                .map { supName ->
                    SupplierProfileSummary(
                        key = supName.lowercase(Locale.ROOT),
                        name = supName,
                        village = "",
                        phone = "",
                        totalPurchases = BigDecimal.ZERO,
                        totalPaid = BigDecimal.ZERO,
                        amountOwed = BigDecimal.ZERO,
                        invoiceCount = 0
                    )
                }
        }
        SelectSupplierSheet(
            suppliers = pickerSuppliers,
            onSelectSupplier = { picked ->
                chosenSupplier = picked.name
                supplierDropdownOpen = false
            },
            onDismiss = { supplierDropdownOpen = false }
        )
    }
}
