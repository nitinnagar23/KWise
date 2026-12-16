package com.example.ui.collections

import com.example.ui.theme.kw
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.Customer
import com.example.ui.components.KwFilterChip
import com.example.ui.components.KwSegmentedControl
import com.example.ui.components.KwSwitchRow
import com.example.ui.theme.FlatDarkBg
import com.example.ui.theme.FlatDarkBorder
import com.example.ui.theme.FlatDarkCard
import com.example.ui.theme.FlatTextMuted
import com.example.ui.theme.FlatTextPrimary
import com.example.ui.theme.FlatTextSecondary
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwUdhari
import com.example.ui.theme.KwUdhariPillBg
import com.example.ui.theme.KwUdhariPillBorder
import com.example.ui.theme.TabularNumsFeature
import com.example.util.CurrencyUtils
import com.example.util.ShopAnalytics
import com.example.util.tr
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal val ColBrandGreen: Color get() = kw(0xFF0E6F43)
internal val ColMintBg: Color get() = kw(0xFFDDF3E8)
internal val ColMintBorder: Color get() = kw(0xFFB7E4CE)
internal val ColCrimson: Color get() = kw(0xFFB91C1C)
internal val ColCrimsonSoftBg: Color get() = kw(0xFFFCE4E4)
internal val ColAmber: Color get() = kw(0xFFB45309)
internal val ColAmberText: Color get() = kw(0xFF8A4B08)
internal val ColAmberSoftBg: Color get() = kw(0xFFFCEBD2)
internal val ColBlue: Color get() = kw(0xFF1E3A8A)
internal val ColBlueBadgeText: Color get() = kw(0xFF1E40AF)
internal val ColBlueSoftBg: Color get() = kw(0xFFDCEBFA)
internal val ColBlueBannerBorder: Color get() = kw(0xFFB9D7F7)
internal val ColAvatarBg: Color get() = kw(0xFFE8EEF7)
internal val ColSoftGrayBtn: Color get() = kw(0xFFF3F3F8)
internal val ColNoDateBannerBg: Color get() = kw(0xFFF1F1F8)
internal val ColNoDatePillBg: Color get() = kw(0xFFECECF2)
internal val ColNoDatePillText: Color get() = kw(0xFF374151)
data class CustomerPromiseMeta(
    val promisedAmount: BigDecimal? = null,
    val note: String = "",
    val whatsappReminder: Boolean = true
)

object CollectionsPromisePrefs {
    private const val PREFS_NAME = "khatawise_collections_promise_prefs"

    fun load(context: Context, customerId: String): CustomerPromiseMeta {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val amtStr = prefs.getString("${customerId}_amount", null)
        val amt = amtStr?.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
        val note = prefs.getString("${customerId}_note", "") ?: ""
        val wa = prefs.getBoolean("${customerId}_wa", true)
        return CustomerPromiseMeta(
            promisedAmount = amt,
            note = note,
            whatsappReminder = wa
        )
    }

    fun save(context: Context, customerId: String, meta: CustomerPromiseMeta) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("${customerId}_amount", meta.promisedAmount?.toPlainString() ?: "")
            .putString("${customerId}_note", meta.note.trim())
            .putBoolean("${customerId}_wa", meta.whatsappReminder)
            .apply()
    }
}

internal fun computeCustomerInitials(name: String): String {
    val parts = name.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
        parts.size == 1 && parts[0].length >= 2 -> parts[0].take(2).uppercase()
        parts.size == 1 -> parts[0].uppercase()
        else -> "CU"
    }
}

internal enum class QuickPromiseOption(val labelEn: String, val labelHi: String, val daysOffset: Int?) {
    TODAY("Today", "आज", 0),
    TOMORROW("Tomorrow", "कल", 1),
    IN_3_DAYS("In 3 days", "3 दिन में", 3),
    IN_1_WEEK("In 1 week", "1 हफ़्ते में", 7),
    PICK_DATE("Pick date", "तारीख़ चुनें", null)
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun SetPromiseDateDialog(
    customer: Customer,
    existingMeta: CustomerPromiseMeta,
    startOfToday: Long,
    statusSubtitle: String,
    onDismiss: () -> Unit,
    onSavePromise: (
        promiseDateMillis: Long,
        promisedAmount: BigDecimal?,
        note: String,
        whatsappReminder: Boolean
    ) -> Unit
) {
    val defaultTomorrowMillis = ShopAnalytics.addCalendarDays(startOfToday, 1, hourOfDay = 12)

    var selectedDateMillis by remember {
        mutableLongStateOf(
            customer.promiseDate?.takeIf { it >= startOfToday } ?: defaultTomorrowMillis
        )
    }

    val selectedQuickOption = remember(selectedDateMillis, startOfToday) {
        val diffDays = ShopAnalytics.calendarDaysBetween(startOfToday, selectedDateMillis)
        when (diffDays) {
            0 -> QuickPromiseOption.TODAY
            1 -> QuickPromiseOption.TOMORROW
            3 -> QuickPromiseOption.IN_3_DAYS
            7 -> QuickPromiseOption.IN_1_WEEK
            else -> QuickPromiseOption.PICK_DATE
        }
    }

    var promisedAmountInput by remember {
        mutableStateOf(
            existingMeta.promisedAmount?.setScale(0, RoundingMode.HALF_UP)?.toPlainString()
                ?: customer.totalUdhari.setScale(0, RoundingMode.HALF_UP).toPlainString()
        )
    }
    var noteInput by remember { mutableStateOf(existingMeta.note) }
    var whatsappReminder by remember { mutableStateOf(existingMeta.whatsappReminder) }
    var showCalendarPicker by remember { mutableStateOf(false) }

    val fullDateFormatter = remember {
        SimpleDateFormat("EEEE, d MMM yyyy", Locale.ENGLISH)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = FlatDarkCard,
            border = BorderStroke(1.dp, FlatDarkBorder),
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                // 1. Header: Title + Close X button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("Set promise date", "भुगतान वादा तारीख़"),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = FlatTextPrimary
                    )
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        color = ColSoftGrayBtn,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("close_set_promise_dialog_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = tr("Close", "बंद करें"),
                                tint = FlatTextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 2. Customer Summary Box (OUTSTANDING is UNMASKED with NO eye icon per user instructions)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = kw(0xFFF8F8FC),
                        border = BorderStroke(1.dp, FlatDarkBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(ColAvatarBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = computeCustomerInitials(customer.name),
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ColBlue
                                    )
                                }
                                Column {
                                    Text(
                                        text = customer.name,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FlatTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = buildString {
                                        if (customer.village.isNotBlank()) {
                                            append(customer.village)
                                            append(" · ")
                                        }
                                        append(statusSubtitle)
                                    }
                                    Text(
                                        text = sub,
                                        fontSize = 12.5.sp,
                                        color = FlatTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = tr("OUTSTANDING", "बकाया"),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = FlatTextSecondary,
                                    letterSpacing = 0.5.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = CurrencyUtils.formatInr(customer.totalUdhari),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ColCrimson,
                                    modifier = Modifier.testTag("set_promise_outstanding_text")
                                )
                            }
                        }
                    }

                    // 3. PROMISED DATE Section
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = tr("PROMISED DATE", "वादा तारीख़"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextSecondary,
                            letterSpacing = 0.5.sp
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickPromiseOption.entries.forEach { option ->
                                val isSelected = selectedQuickOption == option
                                Surface(
                                    onClick = {
                                        if (option.daysOffset != null) {
                                            selectedDateMillis = ShopAnalytics.addCalendarDays(
                                                startOfToday,
                                                option.daysOffset,
                                                hourOfDay = 12
                                            )
                                        } else {
                                            showCalendarPicker = true
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = if (isSelected) ColBrandGreen else ColSoftGrayBtn,
                                    modifier = Modifier.testTag("promise_quick_${option.name.lowercase()}")
                                ) {
                                    Text(
                                        text = tr(option.labelEn, option.labelHi),
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else FlatTextPrimary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }

                        // Selected Date Banner
                        Surface(
                            onClick = { showCalendarPicker = true },
                            shape = RoundedCornerShape(14.dp),
                            color = ColBlueSoftBg,
                            border = BorderStroke(1.dp, ColBlueBannerBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("selected_promise_date_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarToday,
                                    contentDescription = null,
                                    tint = kw(0xFF0F4C81),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = fullDateFormatter.format(Date(selectedDateMillis)),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = kw(0xFF0F4C81)
                                )
                            }
                        }
                    }

                    // 4. PROMISED AMOUNT (OPTIONAL)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = tr("PROMISED AMOUNT (OPTIONAL)", "वादा राशि (वैकल्पिक)"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextSecondary,
                            letterSpacing = 0.5.sp
                        )
                        OutlinedTextField(
                            value = promisedAmountInput,
                            onValueChange = { promisedAmountInput = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                            leadingIcon = {
                                Text(
                                    text = "₹",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = FlatTextSecondary
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = FlatDarkCard,
                                unfocusedContainerColor = FlatDarkCard,
                                focusedBorderColor = ColBrandGreen,
                                unfocusedBorderColor = FlatDarkBorder,
                                focusedTextColor = FlatTextPrimary,
                                unfocusedTextColor = FlatTextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("promise_amount_input")
                        )
                    }

                    // 5. NOTE (OPTIONAL)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = tr("NOTE (OPTIONAL)", "नोट (वैकल्पिक)"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextSecondary,
                            letterSpacing = 0.5.sp
                        )
                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it },
                            placeholder = {
                                Text(
                                    text = tr("Will pay after crop sale", "फसल बिकने के बाद देंगे"),
                                    color = FlatTextMuted,
                                    fontSize = 14.5.sp
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = FlatDarkCard,
                                unfocusedContainerColor = FlatDarkCard,
                                focusedBorderColor = ColBrandGreen,
                                unfocusedBorderColor = FlatDarkBorder,
                                focusedTextColor = FlatTextPrimary,
                                unfocusedTextColor = FlatTextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("promise_note_input")
                        )
                    }

                    // 6. WhatsApp reminder Toggle Card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = FlatDarkCard,
                        border = BorderStroke(1.dp, FlatDarkBorder)
                    ) {
                        KwSwitchRow(
                            title = tr("WhatsApp reminder", "व्हाट्सएप रिमाइंडर"),
                            subtitle = tr("Sent 1 day before the date", "तारीख़ से 1 दिन पहले भेजा जाएगा"),
                            checked = whatsappReminder,
                            onCheckedChange = { whatsappReminder = it },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("promise_whatsapp_switch")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 7. Bottom Action Buttons: Cancel | Save promise
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, FlatDarkBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("cancel_promise_btn")
                    ) {
                        Text(
                            text = tr("Cancel", "रद्द करें"),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextPrimary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            val parsedAmt = promisedAmountInput.replace(",", "").trim()
                                .toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
                            onSavePromise(
                                selectedDateMillis,
                                parsedAmt,
                                noteInput.trim(),
                                whatsappReminder
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ColBrandGreen,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("save_promise_btn")
                    ) {
                        Text(
                            text = tr("Save promise", "वादा सेव करें"),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showCalendarPicker) {
        val initialUtcMillis = remember(selectedDateMillis) {
            val localCal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
            Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                set(Calendar.YEAR, localCal.get(Calendar.YEAR))
                set(Calendar.MONTH, localCal.get(Calendar.MONTH))
                set(Calendar.DAY_OF_MONTH, localCal.get(Calendar.DAY_OF_MONTH))
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showCalendarPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { pickedUtc ->
                            val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = pickedUtc
                            }
                            val localCal = Calendar.getInstance().apply {
                                set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                                set(Calendar.HOUR_OF_DAY, 9)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            selectedDateMillis = localCal.timeInMillis
                        }
                        showCalendarPicker = false
                    }
                ) {
                    Text(tr("Select", "चुनें"), color = ColBrandGreen, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCalendarPicker = false }) {
                    Text(tr("Cancel", "रद्द करें"), color = FlatTextSecondary)
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
fun CollectPaymentDialog(
    customer: Customer,
    savedUpiAccounts: List<com.example.upi.SavedUpiAccount> = emptyList(),
    defaultPayeeNameHint: String = "KhataWise Store",
    onSaveUpiAccounts: ((List<com.example.upi.SavedUpiAccount>) -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirmCollect: (amount: BigDecimal, note: String, customDateMillis: Long?) -> Unit
) {
    UnifiedRecordPaymentDialog(
        customers = listOf(customer),
        initialCustomer = customer,
        allowCustomerChange = false,
        savedUpiAccounts = savedUpiAccounts,
        defaultPayeeNameHint = defaultPayeeNameHint,
        onSaveUpiAccounts = onSaveUpiAccounts,
        onDismiss = onDismiss,
        onConfirmPayment = { _, amount, note, customDateMillis ->
            onConfirmCollect(amount, note, customDateMillis)
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnifiedRecordPaymentDialog(
    customers: List<Customer>,
    initialCustomer: Customer? = null,
    allowCustomerChange: Boolean = true,
    overdueCustomerIds: Set<String> = emptySet(),
    savedUpiAccounts: List<com.example.upi.SavedUpiAccount> = emptyList(),
    defaultPayeeNameHint: String = "KhataWise Store",
    onSaveUpiAccounts: ((List<com.example.upi.SavedUpiAccount>) -> Unit)? = null,
    initialAmountInput: String? = null,
    initialPayMode: String = "CASH",
    initialNoteInput: String = "",
    initialCustomDateMillis: Long? = null,
    onOpenScanToPayQr: ((customer: Customer, amount: BigDecimal, amountText: String, initialAccountId: String?, noteText: String, finalNote: String, customDateMillis: Long?) -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirmPayment: (customer: Customer, amount: BigDecimal, note: String, customDateMillis: Long?) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val eligibleCustomers = remember(customers) {
        customers.filter { c ->
            !c.isDeleted &&
                c.id != "walk_in_customer" &&
                !c.name.equals("Walk-in Customer", ignoreCase = true) &&
                !c.name.equals("Walk-in Cash Customer", ignoreCase = true)
        }.sortedWith(
            compareByDescending<Customer> { it.totalUdhari }
                .thenBy { it.name.lowercase() }
        )
    }
    var selectedCustomer by remember(initialCustomer?.id, eligibleCustomers) {
        mutableStateOf(
            initialCustomer?.let { init -> eligibleCustomers.firstOrNull { it.id == init.id } ?: init }
                ?: eligibleCustomers.firstOrNull { it.totalUdhari > BigDecimal.ZERO }
                ?: eligibleCustomers.firstOrNull()
        )
    }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var amountInput by remember(selectedCustomer?.id, initialAmountInput) {
        if (initialAmountInput != null && selectedCustomer?.id == initialCustomer?.id) {
            mutableStateOf(initialAmountInput)
        } else {
            val due = selectedCustomer?.totalUdhari ?: BigDecimal.ZERO
            mutableStateOf(
                if (due > BigDecimal.ZERO) due.setScale(0, RoundingMode.HALF_UP).toPlainString() else ""
            )
        }
    }
    var payMode by remember(initialPayMode) { mutableStateOf(initialPayMode) } // CASH or UPI
    var noteInput by remember(initialNoteInput) { mutableStateOf(initialNoteInput) }
    var customDateMillis by remember(initialCustomDateMillis) { mutableStateOf(initialCustomDateMillis) }

    // UPI QR account selection state
    var deviceDefaultUpiId by remember(context, savedUpiAccounts) {
        mutableStateOf(com.example.upi.UpiDevicePrefs.getDefaultUpiAccountId(context))
    }
    var upiOverrideId by remember { mutableStateOf<String?>(null) }
    var showUpiPicker by remember { mutableStateOf(false) }
    var upiPickerIsDefault by remember { mutableStateOf(false) }
    var openQrAfterUpiPick by remember { mutableStateOf(false) }
    var showAddUpiForm by remember { mutableStateOf(false) }
    var showFallbackQrDialog by remember { mutableStateOf(false) }

    val upiResolution = remember(savedUpiAccounts, deviceDefaultUpiId) {
        com.example.upi.UpiQrLogic.resolveDeviceActiveUpiAccount(savedUpiAccounts, deviceDefaultUpiId)
    }
    val activeUpiAccount = remember(savedUpiAccounts, upiOverrideId, upiResolution) {
        val override = upiOverrideId?.let { id -> savedUpiAccounts.firstOrNull { it.id == id } }
        override ?: (upiResolution as? com.example.upi.ActiveUpiResolution.Ready)?.account
    }

    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val activeTimestamp = customDateMillis ?: System.currentTimeMillis()
    val parsedAmount = amountInput.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = FlatDarkCard,
            border = BorderStroke(1.dp, FlatDarkBorder),
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("Collect payment", "भुगतान प्राप्त करें"),
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextPrimary
                        )
                        selectedCustomer?.let { cust ->
                            Text(
                                text = "${cust.name} · ${tr("Due", "बकाया")} ${CurrencyUtils.formatInr(cust.totalUdhari)}",
                                fontSize = 12.5.sp,
                                color = FlatTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        color = ColSoftGrayBtn,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = tr("Close", "बंद करें"),
                                tint = FlatTextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (allowCustomerChange) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tr("CUSTOMER", "ग्राहक"),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = FlatTextSecondary
                                )
                                if (selectedCustomer != null) {
                                    Text(
                                        text = tr("Change", "बदलें"),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ColBrandGreen,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { showCustomerPicker = true }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            val cust = selectedCustomer
                            Surface(
                                onClick = { showCustomerPicker = true },
                                shape = RoundedCornerShape(14.dp),
                                color = FlatDarkBg,
                                border = BorderStroke(1.dp, FlatDarkBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("collect_payment_customer_picker_btn")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (cust != null) {
                                        val initials = remember(cust.name) {
                                            cust.name.trim()
                                                .split(Regex("\\s+"))
                                                .filter { it.isNotBlank() }
                                                .take(2)
                                                .joinToString("") { it.first().uppercaseChar().toString() }
                                                .ifBlank { "C" }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(ColBrandGreen.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = initials,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ColBrandGreen
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = cust.name,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = FlatTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val subtitleText = com.example.ui.components.formatCustomerSubLine(
                                                fatherName = cust.fatherName,
                                                village = cust.village
                                            )
                                            if (subtitleText.isNotBlank()) {
                                                Text(
                                                    text = subtitleText,
                                                    fontSize = 12.5.sp,
                                                    color = FlatTextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = if (cust.totalUdhari > BigDecimal.ZERO) {
                                                    CurrencyUtils.formatInr(cust.totalUdhari)
                                                } else tr("Clear", "क्लियर"),
                                                style = TextStyle(
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = TabularNumsFeature
                                                ),
                                                color = if (cust.totalUdhari > BigDecimal.ZERO) KwUdhari else ColBrandGreen
                                            )
                                            if (cust.totalUdhari > BigDecimal.ZERO) {
                                                Text(
                                                    text = tr("Due", "बकाया"),
                                                    fontSize = 11.sp,
                                                    color = FlatTextSecondary
                                                )
                                            }
                                        }
                                    } else {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tr("Select a customer", "ग्राहक चुनें"),
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = FlatTextPrimary
                                            )
                                            Text(
                                                text = tr("Tap to search customers", "ग्राहक खोजने के लिए टैप करें"),
                                                fontSize = 12.5.sp,
                                                color = FlatTextSecondary
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = FlatTextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Amount + Quick chips
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = tr("AMOUNT RECEIVED (₹)", "प्राप्त राशि (₹)"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextSecondary
                        )
                        OutlinedTextField(
                            value = amountInput,
                            onValueChange = { amountInput = it.filter { c -> c.isDigit() || c == '.' } },
                            leadingIcon = {
                                Text("₹", fontWeight = FontWeight.Bold, color = FlatTextSecondary)
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = FlatDarkBg,
                                unfocusedContainerColor = FlatDarkBg,
                                focusedBorderColor = ColBrandGreen,
                                unfocusedBorderColor = FlatDarkBorder,
                                focusedTextColor = FlatTextPrimary,
                                unfocusedTextColor = FlatTextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("collect_payment_amount_input")
                        )

                        val due = selectedCustomer?.totalUdhari ?: BigDecimal.ZERO
                        val remainingAfter = due.subtract(parsedAmount).max(BigDecimal.ZERO)
                        val overpaid = if (parsedAmount > due && due > BigDecimal.ZERO) {
                            parsedAmount.subtract(due)
                        } else {
                            BigDecimal.ZERO
                        }

                        // Guidelines v2.1 §7: Live remaining balance helper + terracotta warning on overpayment
                        if (overpaid > BigDecimal.ZERO) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = KwUdhariPillBg,
                                border = BorderStroke(1.dp, KwUdhariPillBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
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
                                        text = tr(
                                            "${CurrencyUtils.formatInr(overpaid)} more than balance — will be recorded as advance",
                                            "बकाया से ${CurrencyUtils.formatInr(overpaid)} अधिक — एडवांस में जुड़ेगा"
                                        ),
                                        style = TextStyle(
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = TabularNumsFeature
                                        ),
                                        color = KwUdhari
                                    )
                                }
                            }
                        } else if (due > BigDecimal.ZERO) {
                            Text(
                                text = "${tr("Remaining balance", "शेष बकाया")}: ${CurrencyUtils.formatInr(remainingAfter)}",
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = if (remainingAfter.compareTo(BigDecimal.ZERO) == 0 && parsedAmount > BigDecimal.ZERO) KwClear else KwTextSecondary
                            )
                        }

                        // Quick-fill chips (§7 & §8: Full ₹X, +₹500, +₹1,000)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (due > BigDecimal.ZERO) {
                                val fullRounded = due.setScale(0, RoundingMode.HALF_UP)
                                KwFilterChip(
                                    label = "${tr("Full", "पूरा")} ${CurrencyUtils.formatInr(fullRounded)}",
                                    selected = parsedAmount.compareTo(fullRounded) == 0,
                                    onClick = { amountInput = fullRounded.toPlainString() }
                                )
                            }
                            KwFilterChip(
                                label = "+₹500",
                                selected = false,
                                onClick = {
                                    amountInput = parsedAmount.add(BigDecimal("500")).stripTrailingZeros().toPlainString()
                                }
                            )
                            KwFilterChip(
                                label = "+₹1,000",
                                selected = false,
                                onClick = {
                                    amountInput = parsedAmount.add(BigDecimal("1000")).stripTrailingZeros().toPlainString()
                                }
                            )
                        }
                    }

                    // Mode toggle: Cash | UPI / Bank (Guidelines v2.1 §8: KwSegmentedControl, never solid green)
                    KwSegmentedControl(
                        options = listOf(tr("Cash", "नकद"), tr("UPI / Bank", "यूपीआई / बैंक")),
                        selectedIndex = if (payMode == "CASH") 0 else 1,
                        onSelect = { idx -> payMode = if (idx == 0) "CASH" else "UPI" }
                    )

                    if (payMode == "UPI") {
                        val triggerOpenQr: (String?) -> Unit = { accountIdOverride ->
                            val cust = selectedCustomer
                            if (cust == null) {
                                showCustomerPicker = true
                            } else {
                                val finalUpiNote = buildString {
                                    append("UPI")
                                    if (noteInput.isNotBlank()) {
                                        append(" · ")
                                        append(noteInput.trim())
                                    }
                                }.ifBlank { "UPI collection" }
                                val hostCallback = onOpenScanToPayQr
                                if (hostCallback != null) {
                                    hostCallback(
                                        cust,
                                        parsedAmount,
                                        amountInput,
                                        accountIdOverride ?: activeUpiAccount?.id,
                                        noteInput,
                                        finalUpiNote,
                                        customDateMillis
                                    )
                                } else {
                                    showFallbackQrDialog = true
                                }
                            }
                        }

                        com.example.ui.upi.OnlineUpiPaymentSection(
                            accounts = savedUpiAccounts,
                            selectedAccount = activeUpiAccount,
                            needsDeviceDefaultSelection = upiResolution is com.example.upi.ActiveUpiResolution.NeedsDeviceDefaultSelection && upiOverrideId == null,
                            amount = parsedAmount,
                            onChangeUpiClick = {
                                upiPickerIsDefault = upiResolution is com.example.upi.ActiveUpiResolution.NeedsDeviceDefaultSelection && upiOverrideId == null
                                openQrAfterUpiPick = false
                                showUpiPicker = true
                            },
                            onAddUpiClick = { showAddUpiForm = true },
                            onShowQrClick = {
                                if (selectedCustomer == null) {
                                    showCustomerPicker = true
                                } else if (activeUpiAccount == null && savedUpiAccounts.isNotEmpty()) {
                                    upiPickerIsDefault = true
                                    openQrAfterUpiPick = true
                                    showUpiPicker = true
                                } else {
                                    triggerOpenQr(activeUpiAccount?.id)
                                }
                            }
                        )
                    }

                    // Note
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = tr("NOTE (OPTIONAL)", "नोट (वैकल्पिक)"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextSecondary
                        )
                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it },
                            placeholder = { Text(tr("Cash received at counter", "काउंटर पर नकद मिला"), fontSize = 13.5.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = FlatDarkBg,
                                unfocusedContainerColor = FlatDarkBg,
                                focusedBorderColor = ColBrandGreen,
                                unfocusedBorderColor = FlatDarkBorder,
                                focusedTextColor = FlatTextPrimary,
                                unfocusedTextColor = FlatTextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("collect_payment_note_input")
                        )
                    }

                    // Timing
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("PAYMENT TIMING", "भुगतान का समय"),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextSecondary
                            )
                            if (customDateMillis != null) {
                                Text(
                                    text = tr("Reset to Now", "अभी का समय"),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ColBrandGreen,
                                    modifier = Modifier.clickable { customDateMillis = null }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val cal = Calendar.getInstance().apply { timeInMillis = activeTimestamp }
                                    android.app.DatePickerDialog(
                                        com.example.ui.theme.pickerThemedContext(context),
                                        { _, y, m, d ->
                                            val updated = Calendar.getInstance().apply {
                                                timeInMillis = activeTimestamp
                                                set(Calendar.YEAR, y)
                                                set(Calendar.MONTH, m)
                                                set(Calendar.DAY_OF_MONTH, d)
                                            }
                                            customDateMillis = updated.timeInMillis
                                        },
                                        cal.get(Calendar.YEAR),
                                        cal.get(Calendar.MONTH),
                                        cal.get(Calendar.DAY_OF_MONTH)
                                    ).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, FlatDarkBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("collect_payment_custom_date_btn")
                            ) {
                                Text(
                                    text = dateFormatter.format(Date(activeTimestamp)),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FlatTextPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val cal = Calendar.getInstance().apply { timeInMillis = activeTimestamp }
                                    android.app.TimePickerDialog(
                                        com.example.ui.theme.pickerThemedContext(context),
                                        { _, hourOfDay, minute ->
                                            val updated = Calendar.getInstance().apply {
                                                timeInMillis = activeTimestamp
                                                set(Calendar.HOUR_OF_DAY, hourOfDay)
                                                set(Calendar.MINUTE, minute)
                                                set(Calendar.SECOND, 0)
                                            }
                                            customDateMillis = updated.timeInMillis
                                        },
                                        cal.get(Calendar.HOUR_OF_DAY),
                                        cal.get(Calendar.MINUTE),
                                        false
                                    ).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, FlatDarkBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("collect_payment_custom_time_btn")
                            ) {
                                Text(
                                    text = timeFormatter.format(Date(activeTimestamp)),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FlatTextPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, FlatDarkBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = tr("Cancel", "रद्द करें"),
                            fontWeight = FontWeight.Bold,
                            color = FlatTextPrimary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            val cust = selectedCustomer ?: return@Button
                            if (parsedAmount > BigDecimal.ZERO) {
                                val finalNote = buildString {
                                    if (payMode == "UPI") append("UPI")
                                    if (noteInput.isNotBlank()) {
                                        if (isNotEmpty()) append(" · ")
                                        append(noteInput.trim())
                                    }
                                }.ifBlank { if (payMode == "UPI") "UPI collection" else "Cash collection" }
                                onConfirmPayment(cust, parsedAmount, finalNote, customDateMillis)
                            }
                        },
                        enabled = selectedCustomer != null && parsedAmount > BigDecimal.ZERO,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = com.example.ui.theme.KwPrimary,
                            contentColor = com.example.ui.theme.KwOnPrimary,
                            disabledContainerColor = com.example.ui.theme.KwPrimary.copy(alpha = 0.45f),
                            disabledContentColor = com.example.ui.theme.KwOnPrimary.copy(alpha = 0.8f)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("confirm_collect_payment_btn")
                    ) {
                        Text(
                            text = tr("Record payment", "भुगतान सेव करें"),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showCustomerPicker && allowCustomerChange) {
        com.example.ui.billing.SelectCustomerSheet(
            customers = eligibleCustomers,
            overdueCustomerIds = overdueCustomerIds,
            onSelectCustomer = { picked ->
                selectedCustomer = picked
                showCustomerPicker = false
            },
            onAddNewCustomer = null,
            showAddNewCustomer = false,
            onDismiss = { showCustomerPicker = false }
        )
    }

    if (showUpiPicker && savedUpiAccounts.isNotEmpty()) {
        com.example.ui.upi.SelectUpiAccountSheet(
            accounts = savedUpiAccounts,
            selectedAccountId = activeUpiAccount?.id,
            deviceDefaultId = deviceDefaultUpiId,
            isSettingDeviceDefault = upiPickerIsDefault,
            onSelect = { picked ->
                if (upiPickerIsDefault) {
                    com.example.upi.UpiDevicePrefs.setDefaultUpiAccountId(context, picked.id)
                    deviceDefaultUpiId = picked.id
                }
                upiOverrideId = picked.id
                showUpiPicker = false
                if (openQrAfterUpiPick) {
                    openQrAfterUpiPick = false
                    val cust = selectedCustomer
                    if (cust != null) {
                        val finalUpiNote = buildString {
                            append("UPI")
                            if (noteInput.isNotBlank()) {
                                append(" · ")
                                append(noteInput.trim())
                            }
                        }.ifBlank { "UPI collection" }
                        val hostCallback = onOpenScanToPayQr
                        if (hostCallback != null) {
                            hostCallback(
                                cust,
                                parsedAmount,
                                amountInput,
                                picked.id,
                                noteInput,
                                finalUpiNote,
                                customDateMillis
                            )
                        } else {
                            showFallbackQrDialog = true
                        }
                    }
                }
            },
            onAddNewUpiId = {
                showUpiPicker = false
                openQrAfterUpiPick = false
                showAddUpiForm = true
            },
            onDismiss = {
                showUpiPicker = false
                openQrAfterUpiPick = false
            }
        )
    }

    if (showAddUpiForm) {
        Dialog(
            onDismissRequest = { showAddUpiForm = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            com.example.ui.upi.AddOrEditUpiIdScreen(
                existingAccounts = savedUpiAccounts,
                editingAccount = null,
                isCurrentlyDefault = false,
                defaultPayeeNameHint = defaultPayeeNameHint,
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
                    upiOverrideId = result.affectedAccount?.id
                    onSaveUpiAccounts?.invoke(result.accounts)
                    showAddUpiForm = false
                },
                onBack = { showAddUpiForm = false }
            )
        }
    }

    if (showFallbackQrDialog && selectedCustomer != null) {
        val cust = selectedCustomer!!
        com.example.ui.upi.ScanToPayQrDialog(
            subtitle = "Collect payment · ${cust.name}",
            amount = parsedAmount,
            accounts = savedUpiAccounts,
            initialAccountId = activeUpiAccount?.id,
            defaultPayeeNameHint = defaultPayeeNameHint,
            onSaveAccounts = { updatedAccounts, newDefaultId ->
                com.example.upi.UpiDevicePrefs.setDefaultUpiAccountId(context, newDefaultId)
                deviceDefaultUpiId = newDefaultId
                onSaveUpiAccounts?.invoke(updatedAccounts)
            },
            onPaymentReceived = {
                showFallbackQrDialog = false
                if (parsedAmount > BigDecimal.ZERO) {
                    val finalUpiNote = buildString {
                        append("UPI")
                        if (noteInput.isNotBlank()) {
                            append(" · ")
                            append(noteInput.trim())
                        }
                    }.ifBlank { "UPI collection" }
                    onConfirmPayment(cust, parsedAmount, finalUpiNote, customDateMillis)
                }
            },
            onDismiss = { showFallbackQrDialog = false }
        )
    }
}
