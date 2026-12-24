package com.example.ui.ledger

import java.util.Locale
import com.example.ui.theme.KwSurface
import com.example.ui.theme.kw
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.model.Customer
import com.example.model.Role
import com.example.model.SyncStatus
import com.example.model.TaggedMobileNumber
import com.example.util.CurrencyUtils
import com.example.util.tr
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.math.BigDecimal
import java.util.UUID
import androidx.compose.foundation.layout.PaddingValues

private val EditPageBg: Color get() = com.example.ui.theme.KwBg
private val EditCardBorder: Color get() = kw(0xFFE2E8F0)
private val EditNavyText: Color get() = kw(0xFF0F172A)
private val EditSubtleText: Color get() = kw(0xFF64748B)
private val EditBrandGreen: Color get() = kw(0xFF0E6F43)
private val EditSoftGreen: Color get() = kw(0xFFDDF5E7)
private val EditCrimsonRed: Color get() = kw(0xFFB91C1C)
private val EditSoftRed: Color get() = kw(0xFFFFF1F2)
// ============================================================================
// PAGE 8: ADD OR EDIT CUSTOMER SCREEN
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddOrEditCustomerScreen(
    existingCustomer: Customer? = null,
    currentUserId: String,
    currentUserRole: Role?,
    onCancel: () -> Unit,
    onSaveCustomer: (Customer) -> Unit,
    onRequestDeleteCustomer: (() -> Unit)? = null
) {
    BackHandler { onCancel() }

    val isEdit = existingCustomer != null
    val isDark = com.example.ui.theme.KwThemeState.isDark
    val fieldBg = if (isDark) Color(0xFF182230) else KwSurface
    val fieldBorder = if (isDark) Color(0xFF2A384B) else kw(0xFFCBD5E1)
    val chipUnselectedBg = if (isDark) Color(0xFF212D3E) else kw(0xFFEEF2F6)
    val dupBannerBg = if (isDark) Color(0xFF2D240F) else Color(0xFFFFFBEB)
    val dupBannerBorder = if (isDark) Color(0xFF5C4718) else Color(0xFFFDE68A)
    val dupBannerText = if (isDark) Color(0xFFF5BE4F) else Color(0xFFB45309)

    val initialRelation = remember(existingCustomer) {
        com.example.ui.components.splitRelationPrefix(existingCustomer?.fatherName.orEmpty())
    }
    var nameInput by remember(existingCustomer) { mutableStateOf(existingCustomer?.name.orEmpty()) }
    var relationPrefix by remember(existingCustomer) { mutableStateOf(initialRelation.first) }
    var fatherNameInput by remember(existingCustomer) { mutableStateOf(initialRelation.second) }
    var villageInput by remember(existingCustomer) { mutableStateOf(existingCustomer?.village.orEmpty()) }

    val mobileEntries = remember(existingCustomer) {
        val initial = existingCustomer?.getTaggedPhones()?.takeIf { it.isNotEmpty() }
            ?: listOf(TaggedMobileNumber("", "Self"))
        mutableStateListOf<TaggedMobileNumber>().apply { addAll(initial) }
    }

    val canEditCreditLimit = com.example.model.can(currentUserRole, com.example.model.Permission.EDIT_CREDIT_LIMIT)
    val initialLimit = existingCustomer?.creditLimit
        ?: if (canEditCreditLimit) BigDecimal("10000") else BigDecimal.ZERO
    var selectedLimitPreset by remember(existingCustomer, canEditCreditLimit) {
        val preset = when {
            initialLimit.compareTo(BigDecimal.ZERO) == 0 -> "NO_LIMIT"
            initialLimit.compareTo(BigDecimal("5000")) == 0 -> "5000"
            initialLimit.compareTo(BigDecimal("10000")) == 0 -> "10000"
            else -> "CUSTOM"
        }
        mutableStateOf(preset)
    }
    var customLimitInput by remember(existingCustomer) {
        mutableStateOf(if (initialLimit > BigDecimal.ZERO) initialLimit.stripTrailingZeros().toPlainString() else "")
    }

    val effectiveLimit = remember(selectedLimitPreset, customLimitInput) {
        when (selectedLimitPreset) {
            "NO_LIMIT" -> BigDecimal.ZERO
            "5000" -> BigDecimal("5000")
            "10000" -> BigDecimal("10000")
            else -> customLimitInput.trim().toBigDecimalOrNull()?.max(BigDecimal.ZERO) ?: BigDecimal.ZERO
        }
    }

    var autoBlockAtLimit by remember(existingCustomer) {
        mutableStateOf(existingCustomer?.getAutoBlockAtLimit() ?: true)
    }
    var blockUdhariNow by remember(existingCustomer) {
        mutableStateOf(existingCustomer?.getBlockUdhariNow() ?: false)
    }
    var reminderChannel by remember(existingCustomer) {
        mutableStateOf(existingCustomer?.getReminderChannel() ?: "WhatsApp")
    }
    var notesInput by remember(existingCustomer) {
        mutableStateOf(existingCustomer?.getNotes().orEmpty())
    }
    var payerPerCustomerLimitInput by remember(existingCustomer) {
        mutableStateOf(
            existingCustomer?.getPayerPerCustomerLimit()?.stripTrailingZeros()?.toPlainString().orEmpty()
        )
    }
    var payerTotalLimitInput by remember(existingCustomer) {
        mutableStateOf(
            existingCustomer?.getPayerTotalLimit()?.stripTrailingZeros()?.toPlainString().orEmpty()
        )
    }
    var payerMonthEndIsCustom by remember(existingCustomer) {
        mutableStateOf(existingCustomer?.getPayerMonthEndDay() != null)
    }
    var payerMonthEndDayInput by remember(existingCustomer) {
        mutableStateOf(existingCustomer?.getPayerMonthEndDay()?.toString().orEmpty())
    }
    var showMoreDetails by remember(existingCustomer) {
        mutableStateOf(
            isEdit && (
                (existingCustomer?.getBlockUdhariNow() == true) ||
                    (existingCustomer?.getNotes()?.isNotBlank() == true) ||
                    (existingCustomer?.getReminderChannel()?.equals("WhatsApp", ignoreCase = true) == false)
                )
        )
    }

    val currentUdhari = existingCustomer?.totalUdhari ?: BigDecimal.ZERO
    val phoneTags = listOf("Self", "Family", "Home", "Work", "WhatsApp", "Other")
    val nextTagSuggestions = listOf("Family", "Home", "Work", "Other")

    val existingCustomersFlow = remember {
        try {
            com.example.PashuAaharApp.instance.repository.allCustomers
        } catch (_: Throwable) {
            kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }
    val existingCustomers by androidx.compose.runtime.produceState(
        initialValue = emptyList<Customer>(),
        key1 = existingCustomersFlow
    ) {
        existingCustomersFlow.collect { value = it }
    }

    val savedVillageEntries = remember(existingCustomers) {
        val grouped = LinkedHashMap<String, Pair<String, Int>>()
        existingCustomers
            .filter { !it.isDeleted }
            .forEach { c ->
                val clean = c.village.trim().replace(Regex("\\s+"), " ")
                if (clean.isNotBlank() && !clean.equals("Walk-in", ignoreCase = true) && !clean.equals("Counter Cash", ignoreCase = true)) {
                    val key = clean.lowercase(Locale.ROOT)
                    val prev = grouped[key]
                    if (prev == null) {
                        grouped[key] = clean to 1
                    } else {
                        grouped[key] = prev.first to (prev.second + 1)
                    }
                }
            }
        grouped.values.sortedByDescending { it.second }
    }

    val displayedSavedVillages = remember(savedVillageEntries, villageInput) {
        val query = villageInput.trim()
        if (query.isEmpty() || savedVillageEntries.any { it.first.equals(query, ignoreCase = true) }) {
            savedVillageEntries
        } else {
            val matching = savedVillageEntries.filter { it.first.contains(query, ignoreCase = true) }
            if (matching.isNotEmpty()) matching else savedVillageEntries
        }
    }

    // Live similar / duplicate customer check once Name (+ Village) are filled
    val similarCustomers = remember(existingCustomers, nameInput, villageInput, existingCustomer?.id) {
        val qName = nameInput.trim().replace(Regex("\\s+"), " ")
        val qVillage = villageInput.trim().replace(Regex("\\s+"), " ")
        if (qName.length < 2) {
            emptyList()
        } else {
            val activeOthers = existingCustomers.filter { !it.isDeleted && it.id != existingCustomer?.id }
            val nameMatches = activeOthers.filter { c ->
                val cName = c.name.trim()
                cName.equals(qName, ignoreCase = true) ||
                    cName.startsWith("$qName ", ignoreCase = true) ||
                    qName.startsWith("$cName ", ignoreCase = true)
            }
            if (qVillage.isNotBlank()) {
                val sameVillage = nameMatches.filter { c ->
                    c.village.trim().equals(qVillage, ignoreCase = true) ||
                        c.village.trim().contains(qVillage, ignoreCase = true)
                }
                if (sameVillage.isNotEmpty()) sameVillage else nameMatches
            } else {
                nameMatches
            }
        }
    }

    val similarSummaryBanner = remember(similarCustomers, nameInput, villageInput, fatherNameInput) {
        if (similarCustomers.isEmpty()) {
            null
        } else {
            val first = similarCustomers.first()
            val firstIdentity = buildString {
                append(first.name.trim())
                if (first.fatherName.isNotBlank()) {
                    append(" c/o ${first.fatherName.trim()}")
                }
                if (first.village.isNotBlank()) {
                    append(", ${first.village.trim()}")
                }
            }
            val count = similarCustomers.size
            val base = if (count == 1) {
                "1 similar customer: $firstIdentity"
            } else {
                "$count similar customers: $firstIdentity +${count - 1} more"
            }
            if (fatherNameInput.isBlank()) {
                "$base · Add C/o / ref?"
            } else {
                base
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EditPageBg)
            .navigationBarsPadding()
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                onClick = onCancel,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("edit_customer_back_btn"),
                shape = RoundedCornerShape(13.dp),
                color = KwSurface,
                border = BorderStroke(1.dp, EditCardBorder)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = EditNavyText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column {
                Text(
                    text = if (isEdit) tr("Edit customer", "ग्राहक संपादित करें") else tr("Add customer", "नया ग्राहक जोड़ें"),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = EditNavyText
                )
                if (isEdit && nameInput.isNotBlank()) {
                    Text(
                        text = nameInput,
                        fontSize = 13.sp,
                        color = EditSubtleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. NAME * + GUARDIAN NAME (side by side with equal visual weight) + relation prefix selector
            val guardianLabel = when (relationPrefix) {
                "W/o" -> tr("Husband's name", "पति का नाम")
                "S/o" -> tr("Father's name", "पिता का नाम")
                "D/o" -> tr("Parent's name", "अभिभावक का नाम")
                else -> tr("Care of / Reference (C/o)", "केयर ऑफ / संदर्भ (C/o)")
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CustomerFormInputSection(
                        label = tr("Customer name *", "ग्राहक का नाम *"),
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        placeholder = tr("Customer name", "ग्राहक का नाम"),
                        testTag = "customer_form_name_input",
                        fieldBg = fieldBg,
                        fieldBorder = fieldBorder,
                        modifier = Modifier.weight(1f)
                    )

                    CustomerFormInputSection(
                        label = guardianLabel,
                        value = fatherNameInput,
                        onValueChange = { fatherNameInput = it },
                        placeholder = guardianLabel,
                        testTag = "customer_form_father_input",
                        fieldBg = fieldBg,
                        fieldBorder = if (similarCustomers.isNotEmpty() && fatherNameInput.isBlank()) dupBannerBorder else fieldBorder,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Compact relation prefix selector (S/o, W/o, D/o, C/o)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("Relation:", "संबंध:"),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = EditSubtleText
                    )
                    com.example.ui.components.RELATION_PREFIX_OPTIONS.forEach { prefix ->
                        val selected = relationPrefix == prefix
                        Surface(
                            onClick = { relationPrefix = prefix },
                            shape = RoundedCornerShape(50),
                            color = if (selected) EditBrandGreen else chipUnselectedBg,
                            border = if (selected) null else BorderStroke(1.dp, fieldBorder),
                            modifier = Modifier.testTag("customer_relation_prefix_$prefix")
                        ) {
                            Text(
                                text = prefix,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) Color.White else EditNavyText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // 2. MOBILE (+ compact Tag dropdown pill & inline "+ Add another number")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr("Mobile", "मोबाइल"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EditSubtleText
                )

                mobileEntries.forEachIndexed { idx, entry ->
                    var tagMenuExpanded by remember(idx, mobileEntries.size) { mutableStateOf(false) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Tag pill dropdown
                        Box {
                            Surface(
                                onClick = { tagMenuExpanded = true },
                                shape = RoundedCornerShape(50),
                                color = if (idx == 0) EditBrandGreen else chipUnselectedBg,
                                border = if (idx == 0) null else BorderStroke(1.dp, fieldBorder),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("customer_phone_tag_dropdown_$idx")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = entry.tag.ifBlank { "Self" },
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (idx == 0) Color.White else EditNavyText,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = tr("Select phone tag", "फ़ोन टैग चुनें"),
                                        tint = if (idx == 0) Color.White else EditSubtleText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = tagMenuExpanded,
                                onDismissRequest = { tagMenuExpanded = false },
                                containerColor = com.example.ui.theme.KwCard
                            ) {
                                phoneTags.forEach { tag ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = tag,
                                                fontWeight = if (entry.tag.equals(tag, ignoreCase = true)) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        onClick = {
                                            mobileEntries[idx] = entry.copy(tag = tag)
                                            tagMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Phone number box
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = fieldBg,
                            border = BorderStroke(1.dp, fieldBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "+91 ",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EditSubtleText
                                )
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                    if (entry.number.isEmpty()) {
                                        Text(
                                            text = tr("10-digit mobile number", "10 अंकों का मोबाइल नंबर"),
                                            fontSize = 15.sp,
                                            color = kw(0xFF94A3B8),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = entry.number,
                                        onValueChange = { next ->
                                            val digits = next.filter { it.isDigit() || it == ' ' }.take(12)
                                            mobileEntries[idx] = entry.copy(number = digits)
                                        },
                                        singleLine = true,
                                        cursorBrush = androidx.compose.ui.graphics.SolidColor(com.example.ui.theme.KwPrimary),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        textStyle = TextStyle(
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = EditNavyText
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("customer_phone_input_$idx")
                                    )
                                }
                            }
                        }

                        if (mobileEntries.size > 1 && idx > 0) {
                            Surface(
                                onClick = { mobileEntries.removeAt(idx) },
                                modifier = Modifier.size(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = chipUnselectedBg,
                                border = BorderStroke(1.dp, fieldBorder)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove number",
                                        tint = EditSubtleText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Inline green "+ Add another number (Family, Home, Work...)"
                Text(
                    text = tr(
                        "+ Add another number (Family, Home, Work...)",
                        "+ एक और नंबर जोड़ें (परिवार, घर, काम...)"
                    ),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EditBrandGreen,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            val nextTag = nextTagSuggestions.getOrElse((mobileEntries.size - 1).coerceAtLeast(0)) { "Other" }
                            mobileEntries.add(TaggedMobileNumber("", nextTag))
                        }
                        .padding(vertical = 4.dp)
                        .testTag("add_another_phone_btn")
                )

                val duplicateMobileMatches = remember(
                    existingCustomers,
                    mobileEntries.map { it.number },
                    existingCustomer?.id
                ) {
                    com.example.callerpopup.CallerPopupLogic.findDuplicateNumbers(
                        enteredNumbers = mobileEntries.map { it.number },
                        existingCustomers = existingCustomers,
                        excludeCustomerId = existingCustomer?.id
                    )
                }

                if (duplicateMobileMatches.isNotEmpty()) {
                    val dupOwner = duplicateMobileMatches.first().existingCustomer
                    val ownerLabel = buildString {
                        append(dupOwner.name.trim())
                        if (dupOwner.village.isNotBlank()) {
                            append(" (${dupOwner.village.trim()})")
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_duplicate_phone_banner"),
                        shape = RoundedCornerShape(12.dp),
                        color = dupBannerBg,
                        border = BorderStroke(1.dp, dupBannerBorder)
                    ) {
                        Text(
                            text = tr(
                                "This mobile number already belongs to $ownerLabel. If both customers keep it, Caller popup will show the most recently billed customer.",
                                "यह मोबाइल नंबर पहले से $ownerLabel के नाम पर सेव है। दोनों ग्राहकों के पास रहने पर कॉलर पॉपअप सबसे हाल ही में बिल किए गए ग्राहक को दिखाएगा।"
                            ),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = dupBannerText,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            // 3. AREA (+ Saved chips + Duplicate check banner)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomerFormInputSection(
                    label = tr("Area", "क्षेत्र"),
                    value = villageInput,
                    onValueChange = { villageInput = it },
                    placeholder = tr("Enter or select saved area", "क्षेत्र लिखें या नीचे से चुनें"),
                    testTag = "customer_form_village_input",
                    fieldBg = fieldBg,
                    fieldBorder = fieldBorder
                )

                if (displayedSavedVillages.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("customer_form_saved_villages_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = tr("Saved:", "सेव:"),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = EditSubtleText
                        )
                        displayedSavedVillages.forEach { (savedVillage, count) ->
                            val isSelected = villageInput.trim().replace(Regex("\\s+"), " ")
                                .equals(savedVillage, ignoreCase = true)
                            Surface(
                                onClick = { villageInput = savedVillage },
                                shape = RoundedCornerShape(50),
                                color = if (isSelected) EditBrandGreen else chipUnselectedBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) EditBrandGreen else fieldBorder
                                ),
                                modifier = Modifier.testTag(
                                    "saved_village_chip_${savedVillage.lowercase(Locale.ROOT).replace(" ", "_")}"
                                )
                            ) {
                                Text(
                                    text = "$savedVillage · $count",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else EditNavyText,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Live Duplicate / Similar Customer Check Banner
                if (similarSummaryBanner != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_similar_duplicate_banner"),
                        shape = RoundedCornerShape(12.dp),
                        color = dupBannerBg,
                        border = BorderStroke(1.dp, dupBannerBorder)
                    ) {
                        Text(
                            text = similarSummaryBanner,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = dupBannerText,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            // 4. CREDIT LIMIT CARD (with Auto-block inside)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = KwSurface,
                border = BorderStroke(1.dp, EditCardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = tr("Credit limit", "उधारी सीमा"),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = EditNavyText
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "NO_LIMIT" to tr("No limit", "कोई सीमा नहीं"),
                            "5000" to "₹5,000",
                            "10000" to "₹10,000",
                            "CUSTOM" to tr("Custom", "कस्टम")
                        ).forEach { (key, label) ->
                            val selected = selectedLimitPreset == key
                            Surface(
                                onClick = { selectedLimitPreset = key },
                                shape = RoundedCornerShape(50),
                                color = if (selected) EditBrandGreen else chipUnselectedBg
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else EditNavyText,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }

                    if (selectedLimitPreset == "CUSTOM") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = fieldBg,
                            border = BorderStroke(1.dp, fieldBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("₹ ", fontWeight = FontWeight.Bold, color = EditNavyText)
                                BasicTextField(
                                    value = customLimitInput,
                                    onValueChange = { next ->
                                        if (next.all { it.isDigit() }) customLimitInput = next
                                    },
                                    singleLine = true,
                                    cursorBrush = androidx.compose.ui.graphics.SolidColor(com.example.ui.theme.KwPrimary),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    textStyle = TextStyle(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EditNavyText
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    if (isEdit && effectiveLimit > BigDecimal.ZERO) {
                        val ratio = (currentUdhari.toFloat() / effectiveLimit.toFloat()).coerceIn(0f, 1f)
                        val remaining = effectiveLimit.subtract(currentUdhari).max(BigDecimal.ZERO)
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = if (ratio >= 1f) EditCrimsonRed else EditBrandGreen,
                            trackColor = chipUnselectedBg,
                            strokeCap = StrokeCap.Round
                        )
                        Text(
                            text = "${CurrencyUtils.formatInr(currentUdhari)} used · ${CurrencyUtils.formatInr(remaining)} left",
                            fontSize = 12.sp,
                            color = EditSubtleText
                        )
                    }

                    HorizontalDivider(color = EditCardBorder)

                    // Auto-block row inside Credit limit card
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val autoBlockLabel = if (effectiveLimit > BigDecimal.ZERO) {
                            tr(
                                "Auto-block at ${CurrencyUtils.formatInr(effectiveLimit)}",
                                "${CurrencyUtils.formatInr(effectiveLimit)} पर ऑटो-ब्लॉक"
                            )
                        } else {
                            tr("Auto-block at limit", "सीमा पर ऑटो-ब्लॉक")
                        }
                        Text(
                            text = autoBlockLabel,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (effectiveLimit > BigDecimal.ZERO) EditNavyText else EditSubtleText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        )
                        Switch(
                            checked = autoBlockAtLimit && effectiveLimit > BigDecimal.ZERO,
                            enabled = effectiveLimit > BigDecimal.ZERO,
                            onCheckedChange = { autoBlockAtLimit = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = EditBrandGreen,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = kw(0xFFD1D5DB)
                            )
                        )
                    }
                }
            }

            // 5. COLLAPSIBLE MORE DETAILS (Reminders · Notes · Block udhari)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (showMoreDetails) KwSurface else Color.Transparent)
                    .clickable { showMoreDetails = !showMoreDetails }
                    .testTag("customer_more_details_toggle")
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawRoundRect(
                        color = fieldBorder,
                        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("More details", "अतिरिक्त विवरण"),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = EditNavyText
                    )
                    Text(
                        text = tr(
                            "Reminders · Notes ${if (showMoreDetails) "▾" else "▸"}",
                            "रिमाइंडर · नोट्स ${if (showMoreDetails) "▾" else "▸"}"
                        ),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = EditSubtleText,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            AnimatedVisibility(visible = showMoreDetails) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // REMINDERS
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = tr("Reminders", "रिमाइंडर"),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EditSubtleText
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = chipUnselectedBg,
                            border = BorderStroke(1.dp, EditCardBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp)
                            ) {
                                listOf("WhatsApp", "SMS", "Both").forEach { ch ->
                                    val selected = reminderChannel.equals(ch, ignoreCase = true)
                                    Surface(
                                        onClick = { reminderChannel = ch },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) EditBrandGreen else Color.Transparent
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = ch,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) Color.White else EditNavyText,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // NOTES
                    CustomerFormInputSection(
                        label = tr("Notes", "नोट्स"),
                        value = notesInput,
                        onValueChange = { notesInput = it },
                        placeholder = tr("Pays after crop sale", "फसल बिकने के बाद भुगतान करता है"),
                        testTag = "customer_form_notes_input",
                        fieldBg = fieldBg,
                        fieldBorder = fieldBorder
                    )

                    // Block udhari now Card (Soft Red)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = EditSoftRed,
                        border = BorderStroke(1.dp, kw(0xFFFECDD3))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Text(
                                    text = tr("Block udhari now", "अभी उधारी बंद करें"),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EditCrimsonRed
                                )
                                Text(
                                    text = tr(
                                        "New bills must be paid in full. Existing udhari stays collectable.",
                                        "नए बिलों का पूरा भुगतान करना होगा। पुरानी उधारी वसूली जा सकेगी।"
                                    ),
                                    fontSize = 12.sp,
                                    color = EditSubtleText,
                                    lineHeight = 16.sp
                                )
                            }
                            Switch(
                                checked = blockUdhariNow,
                                onCheckedChange = { blockUdhariNow = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = EditCrimsonRed,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = kw(0xFFD1D5DB)
                                )
                            )
                        }
                    }
                }
            }

            // 6. PAYER LIMITS · OPTIONAL (§3)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_payer_limits_section"),
                shape = RoundedCornerShape(18.dp),
                color = KwSurface,
                border = BorderStroke(1.dp, EditCardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = tr("Payer limits · Optional", "पेयर सीमाएं · वैकल्पिक"),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = EditNavyText
                        )
                        Text(
                            text = tr(
                                "Fill only if this customer pays for others. Leave empty for no limit.",
                                "केवल तभी भरें जब यह ग्राहक दूसरों के लिए भुगतान करता हो। बिना सीमा के लिए खाली छोड़ दें।"
                            ),
                            fontSize = 12.5.sp,
                            color = EditSubtleText,
                            lineHeight = 17.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Limit per customer
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = tr("Limit per customer", "प्रति ग्राहक सीमा"),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EditSubtleText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = fieldBg,
                                border = BorderStroke(1.dp, fieldBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("₹ ", fontWeight = FontWeight.Bold, color = EditSubtleText)
                                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                        if (payerPerCustomerLimitInput.isEmpty()) {
                                            Text(
                                                text = tr("No limit", "कोई सीमा नहीं"),
                                                fontSize = 14.sp,
                                                color = kw(0xFF94A3B8),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = payerPerCustomerLimitInput,
                                            onValueChange = { next ->
                                                if (next.all { it.isDigit() } && next.length <= 9) {
                                                    payerPerCustomerLimitInput = next
                                                }
                                            },
                                            cursorBrush = androidx.compose.ui.graphics.SolidColor(com.example.ui.theme.KwPrimary),
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            textStyle = TextStyle(
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = EditNavyText
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("payer_per_customer_limit_input")
                                        )
                                    }
                                }
                            }
                        }

                        // Total limit
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = tr("Total limit", "कुल सीमा"),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EditSubtleText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = fieldBg,
                                border = BorderStroke(1.dp, fieldBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("₹ ", fontWeight = FontWeight.Bold, color = EditSubtleText)
                                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                        if (payerTotalLimitInput.isEmpty()) {
                                            Text(
                                                text = tr("No limit", "कोई सीमा नहीं"),
                                                fontSize = 14.sp,
                                                color = kw(0xFF94A3B8),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = payerTotalLimitInput,
                                            onValueChange = { next ->
                                                if (next.all { it.isDigit() } && next.length <= 9) {
                                                    payerTotalLimitInput = next
                                                }
                                            },
                                            cursorBrush = androidx.compose.ui.graphics.SolidColor(com.example.ui.theme.KwPrimary),
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            textStyle = TextStyle(
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = EditNavyText
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("payer_total_limit_input")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Month ends on: Last day | Custom day
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = tr("Month ends on", "महीना समाप्त होता है"),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EditSubtleText
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = chipUnselectedBg,
                            border = BorderStroke(1.dp, EditCardBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp)
                            ) {
                                listOf(
                                    false to tr("Last day", "अंतिम दिन"),
                                    true to tr("Custom day", "कस्टम दिन")
                                ).forEach { (isCustomOption, label) ->
                                    val selected = payerMonthEndIsCustom == isCustomOption
                                    Surface(
                                        onClick = {
                                            payerMonthEndIsCustom = isCustomOption
                                            if (!isCustomOption) {
                                                payerMonthEndDayInput = ""
                                            } else if (payerMonthEndDayInput.isBlank()) {
                                                payerMonthEndDayInput = "14"
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .testTag(if (isCustomOption) "payer_month_custom_day_btn" else "payer_month_last_day_btn"),
                                        shape = RoundedCornerShape(9.dp),
                                        color = if (selected) EditBrandGreen else Color.Transparent
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = label,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) Color.White else EditNavyText,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (payerMonthEndIsCustom) {
                            val parsedDay = payerMonthEndDayInput.toIntOrNull()?.coerceIn(1, 31)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .width(96.dp)
                                        .height(44.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = fieldBg,
                                    border = BorderStroke(1.dp, fieldBorder)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (payerMonthEndDayInput.isEmpty()) {
                                            Text("1–31", fontSize = 14.sp, color = kw(0xFF94A3B8))
                                        }
                                        BasicTextField(
                                            value = payerMonthEndDayInput,
                                            cursorBrush = androidx.compose.ui.graphics.SolidColor(com.example.ui.theme.KwPrimary),
                                            onValueChange = { next ->
                                                val digits = next.filter { it.isDigit() }.take(2)
                                                val num = digits.toIntOrNull()
                                                if (digits.isEmpty() || (num != null && num in 1..31)) {
                                                    payerMonthEndDayInput = digits
                                                }
                                            },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            textStyle = TextStyle(
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = EditNavyText
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("payer_month_end_day_input")
                                        )
                                    }
                                }
                                Text(
                                    text = if (parsedDay != null) {
                                        tr(
                                            "Each month runs ${com.example.ui.billing.PayerLogic.formatCycleHint(parsedDay)}",
                                            "प्रत्येक महीना: ${com.example.ui.billing.PayerLogic.formatCycleHint(parsedDay)}"
                                        )
                                    } else {
                                        tr("Enter day between 1 and 31", "1 से 31 के बीच दिन दर्ज करें")
                                    },
                                    fontSize = 12.5.sp,
                                    color = EditSubtleText,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Delete Customer Section (when editing)
            if (isEdit && onRequestDeleteCustomer != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TextButton(
                        onClick = onRequestDeleteCustomer,
                        modifier = Modifier.testTag("edit_customer_delete_btn")
                    ) {
                        Text(
                            text = tr("Delete customer", "ग्राहक हटाएं"),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = EditCrimsonRed,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (currentUdhari > BigDecimal.ZERO) {
                        Text(
                            text = tr(
                                "Can't delete while ${CurrencyUtils.formatInr(currentUdhari)} udhari is pending.",
                                "${CurrencyUtils.formatInr(currentUdhari)} उधारी बाकी होने पर हटाया नहीं जा सकता।"
                            ),
                            fontSize = 12.5.sp,
                            color = EditSubtleText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }

        // Bottom Sticky Bar (Cancel | Save customer)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = EditPageBg,
            border = BorderStroke(1.dp, EditCardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(0.65f)
                        .height(50.dp)
                ) {
                    Text(
                        text = tr("Cancel", "रद्द करें"),
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EditNavyText,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = {
                        val trimmedName = com.example.ui.components.normalizeDisplayName(nameInput)
                        if (trimmedName.isBlank()) return@Button
                        val cleanPhones = mobileEntries
                            .map { it.copy(number = it.number.trim()) }
                            .filter { it.number.isNotBlank() }
                        val primaryPhone = cleanPhones.firstOrNull()?.number.orEmpty()
                        val parsedPayerPerCustomerLimit = payerPerCustomerLimitInput.trim()
                            .toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
                        val parsedPayerTotalLimit = payerTotalLimitInput.trim()
                            .toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
                        val parsedPayerMonthEndDay = if (payerMonthEndIsCustom) {
                            payerMonthEndDayInput.trim().toIntOrNull()?.takeIf { it in 1..31 }
                        } else null
                        val metaJson = Customer.serializeCustomerMeta(
                            phones = cleanPhones,
                            autoBlockAtLimit = autoBlockAtLimit,
                            blockUdhariNow = blockUdhariNow,
                            reminderChannel = reminderChannel,
                            notes = notesInput.trim(),
                            promisedAmount = existingCustomer?.getPromisedAmount(),
                            openingUdhari = existingCustomer?.getOpeningUdhari() ?: BigDecimal.ZERO,
                            payerPerCustomerLimit = parsedPayerPerCustomerLimit,
                            payerTotalLimit = parsedPayerTotalLimit,
                            payerMonthEndDay = parsedPayerMonthEndDay
                        )
                        val normalizedInputVillage = com.example.ui.components.normalizeDisplayName(villageInput)
                        val canonicalVillage = savedVillageEntries
                            .firstOrNull { it.first.equals(normalizedInputVillage, ignoreCase = true) }
                            ?.first ?: normalizedInputVillage
                        val encodedGuardian = com.example.ui.components.encodeRelationName(relationPrefix, fatherNameInput)
                        val saved = (existingCustomer ?: Customer(
                            id = UUID.randomUUID().toString(),
                            name = trimmedName,
                            createdByUserId = currentUserId
                        )).copy(
                            name = trimmedName,
                            fatherName = encodedGuardian,
                            phone = primaryPhone,
                            phonesJson = metaJson,
                            village = canonicalVillage,
                            creditLimit = effectiveLimit,
                            updatedAt = System.currentTimeMillis(),
                            syncStatus = SyncStatus.PENDING
                        )
                        onSaveCustomer(saved)
                    },
                    enabled = nameInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EditBrandGreen,
                        contentColor = Color.White,
                        disabledContainerColor = EditBrandGreen.copy(alpha = 0.4f),
                        disabledContentColor = Color.White.copy(alpha = 0.7f)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.6f)
                        .height(50.dp)
                        .testTag("customer_form_save_btn"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = if (isEdit) tr("Save changes", "बदलाव सेव करें") else tr("Save customer", "ग्राहक सेव करें"),
                        fontSize = 15.5.sp,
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

@Composable
private fun CustomerFormInputSection(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    testTag: String,
    fieldBg: Color = KwSurface,
    fieldBorder: Color = EditCardBorder,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = EditSubtleText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp),
            color = fieldBg,
            border = BorderStroke(1.dp, fieldBorder)
        ) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.padding(horizontal = 14.dp)
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 14.5.sp,
                        color = kw(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(com.example.ui.theme.KwPrimary),
                    textStyle = TextStyle(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EditNavyText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(testTag)
                )
            }
        }
    }
}

// ============================================================================
// PAGES 9, 10, 11, 12: IMPORT CUSTOMERS FLOW (CONTACTS & EXCEL/CSV)
// ============================================================================

private enum class ImportSubStep {
    HUB,
    PICK_CONTACTS,
    EXCEL_MAPPING,
    IMPORT_SUCCESS
}

data class DeviceContactItem(
    val id: String,
    val name: String,
    val phone: String,
    val alreadyAdded: Boolean
) {
    fun initials(): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.size >= 2 -> "${parts.first().first().uppercaseChar()}${parts.last().first().uppercaseChar()}"
            parts.size == 1 -> parts.first().take(2).uppercase()
            else -> "C"
        }
    }
}

data class ParsedImportRow(
    val rowNumber: Int,
    val name: String,
    val phone: String,
    val village: String,
    val fatherName: String,
    val openingUdhari: BigDecimal,
    val creditLimit: BigDecimal,
    val status: String // "Ready", "Duplicate", "No name"
)

@Composable
fun ImportCustomersFlowScreen(
    existingCustomers: List<Customer>,
    currentUserId: String,
    onClose: () -> Unit,
    onImportCustomersBatch: (List<Customer>) -> Unit
) {
    val context = LocalContext.current
    var currentStep by remember { mutableStateOf(ImportSubStep.HUB) }

    BackHandler {
        if (currentStep == ImportSubStep.HUB) {
            onClose()
        } else {
            currentStep = ImportSubStep.HUB
        }
    }

    val existingPhoneSet = remember(existingCustomers) {
        existingCustomers
            .filter { !it.isDeleted }
            .flatMap { c ->
                val list = c.getTaggedPhones().map { it.number.filter { ch -> ch.isDigit() }.takeLast(10) }
                val main = c.phone.filter { ch -> ch.isDigit() }.takeLast(10)
                list + main
            }
            .filter { it.isNotBlank() }
            .toSet()
    }

    // Contacts state (Page 10)
    var deviceContacts by remember { mutableStateOf<List<DeviceContactItem>>(emptyList()) }
    var selectedContactIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var contactSearchQuery by remember { mutableStateOf("") }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            deviceContacts = queryRealDeviceContacts(context, existingPhoneSet)
            currentStep = ImportSubStep.PICK_CONTACTS
        } else {
            Toast.makeText(context, "Contacts permission is needed to pick phone contacts", Toast.LENGTH_SHORT).show()
        }
    }

    // Excel / CSV state (Page 11 & 12)
    var selectedFileName by remember { mutableStateOf("customers.csv") }
    var fileHeaders by remember { mutableStateOf<List<String>>(emptyList()) }
    var rawDataRows by remember { mutableStateOf<List<List<String>>>(emptyList()) }

    var nameColIndex by remember { mutableIntStateOf(0) }
    var mobileColIndex by remember { mutableIntStateOf(1) }
    var villageColIndex by remember { mutableIntStateOf(2) }
    var udhariColIndex by remember { mutableIntStateOf(3) }
    var limitColIndex by remember { mutableIntStateOf(-1) }
    var fatherColIndex by remember { mutableIntStateOf(-1) }

    var lastAddedCount by remember { mutableIntStateOf(0) }
    var lastSkippedRows by remember { mutableStateOf<List<ParsedImportRow>>(emptyList()) }
    var lastTotalOpeningUdhari by remember { mutableStateOf(BigDecimal.ZERO) }

    val csvFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val parsed = parseCsvFromUri(context, uri)
            if (parsed.first.isNotEmpty()) {
                selectedFileName = uri.lastPathSegment?.substringAfterLast('/') ?: "customers.csv"
                fileHeaders = parsed.first
                rawDataRows = parsed.second
                nameColIndex = parsed.first.indexOfFirst {
                    it.contains("name", true) && !it.contains("father", true) && !it.contains("care", true)
                }.takeIf { it >= 0 } ?: 0
                mobileColIndex = parsed.first.indexOfFirst {
                    it.contains("phone", true) || it.contains("mobile", true)
                }.takeIf { it >= 0 } ?: (1.coerceAtMost(parsed.first.lastIndex))
                villageColIndex = parsed.first.indexOfFirst {
                    it.contains("area", true) || it.contains("village", true) || it.contains("gaon", true) || it.contains("city", true)
                }.takeIf { it >= 0 } ?: (2.coerceAtMost(parsed.first.lastIndex))
                udhariColIndex = parsed.first.indexOfFirst {
                    it.contains("udhari", true) || it.contains("baki", true) || it.contains("opening", true)
                }.takeIf { it >= 0 } ?: (3.coerceAtMost(parsed.first.lastIndex))
                limitColIndex = parsed.first.indexOfFirst {
                    it.contains("limit", true)
                }
                fatherColIndex = parsed.first.indexOfFirst {
                    it.contains("care", true) || it.contains("c/o", true) || it.contains("ref", true) || it.contains("father", true) || it.contains("s/o", true) || it.contains("pita", true)
                }
                currentStep = ImportSubStep.EXCEL_MAPPING
            } else {
                Toast.makeText(context, "Could not read columns from selected file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    when (currentStep) {
        ImportSubStep.HUB -> {
            // ================================================================
            // PAGE 9: IMPORT CUSTOMERS HUB
            // ================================================================
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(EditPageBg)
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        onClick = onClose,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("import_customers_back_btn"),
                        shape = RoundedCornerShape(13.dp),
                        color = KwSurface,
                        border = BorderStroke(1.dp, EditCardBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = EditNavyText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = tr("Import customers", "ग्राहक इम्पोर्ट करें"),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = EditNavyText
                        )
                        Text(
                            text = tr("Add many at once", "एक साथ कई ग्राहक जोड़ें"),
                            fontSize = 13.sp,
                            color = EditSubtleText
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Option 1: From phone contacts
                    Surface(
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.READ_CONTACTS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                deviceContacts = queryRealDeviceContacts(context, existingPhoneSet)
                                currentStep = ImportSubStep.PICK_CONTACTS
                            } else {
                                contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_from_contacts_card"),
                        shape = RoundedCornerShape(18.dp),
                        color = KwSurface,
                        border = BorderStroke(1.dp, EditCardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    modifier = Modifier.size(48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = EditSoftGreen
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.GroupAdd,
                                            contentDescription = null,
                                            tint = EditBrandGreen,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = tr("From phone contacts", "फ़ोन कॉन्टैक्ट्स से"),
                                        fontSize = 16.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EditNavyText
                                    )
                                    Text(
                                        text = tr("Pick people from your contacts", "अपने फ़ोन कॉन्टैक्ट्स से लोगों को चुनें"),
                                        fontSize = 13.sp,
                                        color = EditSubtleText
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = EditSubtleText
                            )
                        }
                    }

                    // Option 2: From Excel or CSV
                    Surface(
                        onClick = { csvFileLauncher.launch("*/*") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_from_excel_card"),
                        shape = RoundedCornerShape(18.dp),
                        color = KwSurface,
                        border = BorderStroke(1.dp, EditCardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    modifier = Modifier.size(48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = kw(0xFFDBEAFE)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Description,
                                            contentDescription = null,
                                            tint = kw(0xFF1D4ED8),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = tr("From Excel or CSV", "Excel या CSV से"),
                                        fontSize = 16.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EditNavyText
                                    )
                                    Text(
                                        text = tr("Bring your old khata list with opening udhari", "पुरानी उधारी के साथ अपनी खाता सूची लाएं"),
                                        fontSize = 13.sp,
                                        color = EditSubtleText
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = EditSubtleText
                            )
                        }
                    }

                    // Using Excel? Info Card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = kw(0xFFF1F5F9),
                        border = BorderStroke(1.dp, EditCardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = tr("Using Excel?", "Excel का उपयोग कर रहे हैं?"),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = EditNavyText
                            )
                            Text(
                                text = tr(
                                    "Columns we can read: Name, Mobile, Area, Care of / Ref, Credit limit and Opening udhari.",
                                    "कॉलम जो हम पढ़ सकते हैं: Name, Mobile, Area, Care of / Ref, Credit limit और Opening udhari."
                                ),
                                fontSize = 13.5.sp,
                                color = EditSubtleText,
                                lineHeight = 19.sp
                            )
                            Surface(
                                onClick = { shareSampleCustomerCsvTemplate(context) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("download_sample_template_btn"),
                                shape = RoundedCornerShape(14.dp),
                                color = KwSurface,
                                border = BorderStroke(1.5.dp, EditBrandGreen)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = tr("Download sample template", "सैंपल टेम्पलेट डाउनलोड करें"),
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EditBrandGreen,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = tr(
                            "Duplicates are matched by mobile number and skipped.",
                            "डुप्लिकेट ग्राहकों को मोबाइल नंबर से पहचान कर छोड़ दिया जाता है।"
                        ),
                        fontSize = 12.5.sp,
                        color = EditSubtleText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                }
            }
        }

        ImportSubStep.PICK_CONTACTS -> {
            // ================================================================
            // PAGE 10: PICK CONTACTS SCREEN
            // ================================================================
            val filteredContacts = remember(deviceContacts, contactSearchQuery) {
                if (contactSearchQuery.isBlank()) deviceContacts
                else deviceContacts.filter {
                    it.name.contains(contactSearchQuery, ignoreCase = true) ||
                        it.phone.contains(contactSearchQuery, ignoreCase = true)
                }
            }
            val selectableContacts = remember(filteredContacts) {
                filteredContacts.filter { !it.alreadyAdded }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(EditPageBg)
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        onClick = { currentStep = ImportSubStep.HUB },
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(13.dp),
                        color = KwSurface,
                        border = BorderStroke(1.dp, EditCardBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = EditNavyText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = tr("Pick contacts", "कॉन्टैक्ट्स चुनें"),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = EditNavyText
                        )
                        Text(
                            text = tr("Select who to add", "चुनें कि किसे जोड़ना है"),
                            fontSize = 13.sp,
                            color = EditSubtleText
                        )
                    }
                }

                // Search bar
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = KwSurface,
                    border = BorderStroke(1.dp, EditCardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = EditSubtleText,
                            modifier = Modifier.size(20.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (contactSearchQuery.isEmpty()) {
                                Text(
                                    text = tr("Search contacts...", "कॉन्टैक्ट्स खोजें..."),
                                    fontSize = 14.5.sp,
                                    color = kw(0xFF94A3B8)
                                )
                            }
                            BasicTextField(
                                value = contactSearchQuery,
                                onValueChange = { contactSearchQuery = it },
                                singleLine = true,
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(com.example.ui.theme.KwPrimary),
                                textStyle = TextStyle(fontSize = 15.sp, color = EditNavyText),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // "<N> selected of <Total>" + "Select all"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedContactIds.size} selected of ${filteredContacts.size}",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = EditNavyText
                    )
                    Text(
                        text = tr("Select all", "सभी चुनें"),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = EditBrandGreen,
                        modifier = Modifier.clickable {
                            selectedContactIds = if (selectedContactIds.size == selectableContacts.size) {
                                emptySet()
                            } else {
                                selectableContacts.map { it.id }.toSet()
                            }
                        }
                    )
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = KwSurface,
                    border = BorderStroke(1.dp, EditCardBorder)
                ) {
                    if (filteredContacts.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tr("No phone contacts found on this device.", "इस फ़ोन में कोई कॉन्टैक्ट नहीं मिला।"),
                                fontSize = 14.sp,
                                color = EditSubtleText,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(filteredContacts, key = { it.id }) { item ->
                                val isChecked = selectedContactIds.contains(item.id)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !item.alreadyAdded) {
                                            selectedContactIds = if (isChecked) {
                                                selectedContactIds - item.id
                                            } else {
                                                selectedContactIds + item.id
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (!item.alreadyAdded) {
                                        Surface(
                                            modifier = Modifier.size(26.dp),
                                            shape = RoundedCornerShape(7.dp),
                                            color = if (isChecked) EditBrandGreen else KwSurface,
                                            border = if (isChecked) null else BorderStroke(1.5.dp, kw(0xFFCBD5E1))
                                        ) {
                                            if (isChecked) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.width(26.dp))
                                    }

                                    Surface(
                                        modifier = Modifier.size(40.dp),
                                        shape = CircleShape,
                                        color = kw(0xFFE2E8F0)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = item.initials(),
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = EditNavyText.copy(alpha = if (item.alreadyAdded) 0.5f else 1f)
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EditNavyText.copy(alpha = if (item.alreadyAdded) 0.5f else 1f)
                                        )
                                        Text(
                                            text = item.phone,
                                            fontSize = 13.sp,
                                            color = EditSubtleText.copy(alpha = if (item.alreadyAdded) 0.6f else 1f)
                                        )
                                    }

                                    if (item.alreadyAdded) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = kw(0xFFF1F5F9)
                                        ) {
                                            Text(
                                                text = tr("Already added", "पहले से जुड़ा है"),
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = EditSubtleText,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = kw(0xFFF1F5F9))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = KwSurface,
                    border = BorderStroke(1.dp, EditCardBorder)
                ) {
                    Button(
                        onClick = {
                            val chosen = deviceContacts.filter { selectedContactIds.contains(it.id) && !it.alreadyAdded }
                            if (chosen.isNotEmpty()) {
                                val created = chosen.map { c ->
                                    Customer(
                                        id = UUID.randomUUID().toString(),
                                        name = c.name.trim(),
                                        phone = c.phone.trim(),
                                        phonesJson = Customer.serializeCustomerMeta(
                                            phones = listOf(TaggedMobileNumber(c.phone.trim(), "Self"))
                                        ),
                                        createdByUserId = currentUserId,
                                        syncStatus = SyncStatus.PENDING
                                    )
                                }
                                onImportCustomersBatch(created)
                                onClose()
                            }
                        },
                        enabled = selectedContactIds.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EditBrandGreen,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .height(52.dp)
                            .testTag("confirm_add_contacts_btn")
                    ) {
                        Text(
                            text = "Add ${selectedContactIds.size} customers",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        ImportSubStep.EXCEL_MAPPING -> {
            // ================================================================
            // PAGE 11: IMPORT FROM EXCEL / CSV COLUMN MATCHING & PREVIEW
            // ================================================================
            val seenPhonesInFile = mutableSetOf<String>()
            val parsedRows = rawDataRows.mapIndexed { idx, cols ->
                val name = cols.getOrNull(nameColIndex)?.trim().orEmpty()
                val phone = cols.getOrNull(mobileColIndex)?.trim().orEmpty()
                val village = cols.getOrNull(villageColIndex)?.trim().orEmpty()
                val udhari = cols.getOrNull(udhariColIndex)?.replace("[^0-9.]".toRegex(), "")?.toBigDecimalOrNull() ?: BigDecimal.ZERO
                val limit = if (limitColIndex >= 0) {
                    cols.getOrNull(limitColIndex)?.replace("[^0-9.]".toRegex(), "")?.toBigDecimalOrNull() ?: BigDecimal.ZERO
                } else BigDecimal.ZERO
                val fatherName = if (fatherColIndex >= 0) {
                    cols.getOrNull(fatherColIndex)?.trim().orEmpty()
                } else ""
                val normPhone = phone.filter { it.isDigit() }.takeLast(10)
                val status = when {
                    name.isBlank() -> "No name"
                    normPhone.isNotBlank() && (existingPhoneSet.contains(normPhone) || !seenPhonesInFile.add(normPhone)) -> "Duplicate"
                    else -> "Ready"
                }
                ParsedImportRow(
                    rowNumber = idx + 2,
                    name = name,
                    phone = phone,
                    village = village,
                    fatherName = fatherName,
                    openingUdhari = udhari,
                    creditLimit = limit,
                    status = status
                )
            }

            val readyRows = parsedRows.filter { it.status == "Ready" }
            val duplicateCount = parsedRows.count { it.status == "Duplicate" }
            val noNameCount = parsedRows.count { it.status == "No name" }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(EditPageBg)
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        onClick = { currentStep = ImportSubStep.HUB },
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(13.dp),
                        color = KwSurface,
                        border = BorderStroke(1.dp, EditCardBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = EditNavyText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = tr("Import from Excel", "Excel से इम्पोर्ट करें"),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = EditNavyText
                        )
                        Text(
                            text = "$selectedFileName · ${rawDataRows.size} rows",
                            fontSize = 13.sp,
                            color = EditSubtleText
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Match your columns card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = KwSurface,
                        border = BorderStroke(1.dp, EditCardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column {
                                Text(
                                    text = tr("Match your columns", "अपने कॉलम मिलाएं"),
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EditNavyText
                                )
                                Text(
                                    text = tr("We guessed these. Change any that are wrong.", "हमने इनका अनुमान लगाया है। जो गलत हों उन्हें बदलें।"),
                                    fontSize = 12.5.sp,
                                    color = EditSubtleText
                                )
                            }

                            ColumnMapperRow("Name *", fileHeaders, nameColIndex, allowNotUsed = false) { nameColIndex = it }
                            HorizontalDivider(color = kw(0xFFF1F5F9))
                            ColumnMapperRow("Mobile", fileHeaders, mobileColIndex, allowNotUsed = true) { mobileColIndex = it }
                            HorizontalDivider(color = kw(0xFFF1F5F9))
                            ColumnMapperRow("Area", fileHeaders, villageColIndex, allowNotUsed = true) { villageColIndex = it }
                            HorizontalDivider(color = kw(0xFFF1F5F9))
                            ColumnMapperRow("Opening udhari", fileHeaders, udhariColIndex, allowNotUsed = true) { udhariColIndex = it }
                            HorizontalDivider(color = kw(0xFFF1F5F9))
                            ColumnMapperRow("Credit limit", fileHeaders, limitColIndex, allowNotUsed = true) { limitColIndex = it }
                        }
                    }

                    // Preview Card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = KwSurface,
                        border = BorderStroke(1.dp, EditCardBorder)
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
                                    text = tr("Preview", "प्रीव्यू"),
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EditNavyText
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(shape = RoundedCornerShape(50), color = EditSoftGreen) {
                                        Text(
                                            text = "${readyRows.size} ready",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EditBrandGreen,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    if (duplicateCount > 0) {
                                        Surface(shape = RoundedCornerShape(50), color = kw(0xFFFEF3C7)) {
                                            Text(
                                                text = "$duplicateCount",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = kw(0xFFB45309),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (noNameCount > 0) {
                                        Surface(shape = RoundedCornerShape(50), color = kw(0xFFFEE2E2)) {
                                            Text(
                                                text = "$noNameCount",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = EditCrimsonRed,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Text("NAME", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = EditSubtleText, modifier = Modifier.weight(1.1f))
                                Text("MOBILE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = EditSubtleText, modifier = Modifier.weight(1.1f))
                                Text("VILLAGE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = EditSubtleText, modifier = Modifier.weight(0.9f))
                                Text("UDHARI", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = EditSubtleText, textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
                                Text("STATUS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = EditSubtleText, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
                            }
                            HorizontalDivider(color = kw(0xFFF1F5F9))

                            parsedRows.take(15).forEach { r ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = r.name.ifBlank { "—" },
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EditNavyText,
                                        modifier = Modifier.weight(1.1f)
                                    )
                                    Text(
                                        text = r.phone,
                                        fontSize = 12.sp,
                                        color = EditNavyText,
                                        modifier = Modifier.weight(1.1f)
                                    )
                                    Text(
                                        text = r.village,
                                        fontSize = 12.sp,
                                        color = EditNavyText,
                                        modifier = Modifier.weight(0.9f)
                                    )
                                    Text(
                                        text = CurrencyUtils.formatInr(r.openingUdhari),
                                        fontSize = 12.sp,
                                        color = EditNavyText,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.8f)
                                    )
                                    Box(
                                        modifier = Modifier.weight(0.9f),
                                        contentAlignment = Alignment.CenterEnd
                                    ) {
                                        val (bg, fg) = when (r.status) {
                                            "Ready" -> EditSoftGreen to EditBrandGreen
                                            "Duplicate" -> kw(0xFFFEF3C7) to kw(0xFFB45309)
                                            else -> kw(0xFFFEE2E2) to EditCrimsonRed
                                        }
                                        Surface(shape = RoundedCornerShape(50), color = bg) {
                                            Text(
                                                text = r.status,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = fg,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = kw(0xFFF1F5F9))
                            }
                        }
                    }

                    Text(
                        text = tr(
                            "Duplicates and rows with no name are skipped. You can fix them in the file and import again.",
                            "डुप्लिकेट और बिना नाम वाली पंक्तियां छोड़ दी जाती हैं। आप उन्हें फ़ाइल में ठीक करके फिर से इम्पोर्ट कर सकते हैं।"
                        ),
                        fontSize = 12.5.sp,
                        color = EditSubtleText,
                        lineHeight = 18.sp
                    )
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = KwSurface,
                    border = BorderStroke(1.dp, EditCardBorder)
                ) {
                    Button(
                        onClick = {
                            val toCreate = readyRows.map { r ->
                                val meta = Customer.serializeCustomerMeta(
                                    phones = if (r.phone.isNotBlank()) listOf(TaggedMobileNumber(r.phone, "Self")) else emptyList(),
                                    openingUdhari = r.openingUdhari
                                )
                                Customer(
                                    id = UUID.randomUUID().toString(),
                                    name = r.name,
                                    fatherName = r.fatherName,
                                    phone = r.phone,
                                    phonesJson = meta,
                                    village = r.village,
                                    totalUdhari = r.openingUdhari,
                                    creditLimit = r.creditLimit,
                                    createdByUserId = currentUserId,
                                    syncStatus = SyncStatus.PENDING
                                )
                            }
                            lastAddedCount = toCreate.size
                            lastSkippedRows = parsedRows.filter { it.status != "Ready" }
                            lastTotalOpeningUdhari = readyRows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.openingUdhari) }
                            if (toCreate.isNotEmpty()) {
                                onImportCustomersBatch(toCreate)
                            }
                            currentStep = ImportSubStep.IMPORT_SUCCESS
                        },
                        enabled = readyRows.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EditBrandGreen,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .height(52.dp)
                            .testTag("confirm_import_excel_btn")
                    ) {
                        Text(
                            text = "Import ${readyRows.size} customers",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        ImportSubStep.IMPORT_SUCCESS -> {
            // ================================================================
            // PAGE 12: IMPORT COMPLETE SUMMARY SCREEN
            // ================================================================
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(EditPageBg)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(24.dp))

                Surface(
                    modifier = Modifier.size(84.dp),
                    shape = CircleShape,
                    color = EditSoftGreen
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = EditBrandGreen,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "$lastAddedCount ${tr("customers added", "ग्राहक जोड़े गए")}",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = EditNavyText
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "${lastSkippedRows.size} ${tr("rows were skipped.", "पंक्तियां छोड़ दी गईं।")}",
                    fontSize = 14.5.sp,
                    color = EditSubtleText
                )

                Spacer(modifier = Modifier.height(22.dp))

                // 3 KPI Boxes
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = KwSurface,
                        border = BorderStroke(1.dp, EditCardBorder)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("ADDED", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = EditSubtleText)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("$lastAddedCount", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = EditBrandGreen)
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = KwSurface,
                        border = BorderStroke(1.dp, EditCardBorder)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("SKIPPED", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = EditSubtleText)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("${lastSkippedRows.size}", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = kw(0xFFB45309))
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1.25f),
                        shape = RoundedCornerShape(16.dp),
                        color = KwSurface,
                        border = BorderStroke(1.dp, EditCardBorder)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("OPENING\nUDHARI", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = EditSubtleText, lineHeight = 12.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = CurrencyUtils.formatInr(lastTotalOpeningUdhari),
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = EditCrimsonRed,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (lastSkippedRows.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = KwSurface,
                        border = BorderStroke(1.dp, EditCardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = tr("Skipped rows", "छोड़ी गई पंक्तियां"),
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = EditNavyText
                            )
                            lastSkippedRows.take(5).forEach { skip ->
                                HorizontalDivider(color = kw(0xFFF1F5F9))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = skip.name.ifBlank { "(no name)" },
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EditNavyText
                                        )
                                        val reason = if (skip.status == "Duplicate") "mobile already used" else "name is missing"
                                        Text(
                                            text = "Row ${skip.rowNumber} · $reason",
                                            fontSize = 12.5.sp,
                                            color = EditSubtleText
                                        )
                                    }
                                    val isDup = skip.status == "Duplicate"
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (isDup) kw(0xFFFEF3C7) else kw(0xFFFEE2E2)
                                    ) {
                                        Text(
                                            text = skip.status,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDup) kw(0xFFB45309) else EditCrimsonRed,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = tr("Download skipped rows", "छोड़ी गई पंक्तियां डाउनलोड करें"),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = EditBrandGreen,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .clickable {
                                        shareSkippedRowsCsv(context, lastSkippedRows)
                                    }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EditBrandGreen,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("import_success_view_customers_btn")
                ) {
                    Text(
                        text = tr("View customers", "ग्राहक देखें"),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(onClick = { currentStep = ImportSubStep.HUB }) {
                    Text(
                        text = tr("Import more", "और इम्पोर्ट करें"),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = EditBrandGreen,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnMapperRow(
    fieldLabel: String,
    headers: List<String>,
    selectedIndex: Int,
    allowNotUsed: Boolean,
    onSelectIndex: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val colPrefix = if (selectedIndex in headers.indices) {
        val letter = ('A' + selectedIndex)
        "Column $letter · ${headers[selectedIndex]}"
    } else {
        "Not used"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = fieldLabel,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            color = EditNavyText,
            modifier = Modifier.weight(1f)
        )
        Box {
            Surface(
                onClick = { expanded = true },
                shape = RoundedCornerShape(12.dp),
                color = kw(0xFFF8FAFC),
                border = BorderStroke(1.dp, EditCardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = colPrefix,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = EditNavyText
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = EditSubtleText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = com.example.ui.theme.KwCard
            ) {
                if (allowNotUsed) {
                    DropdownMenuItem(
                        text = { Text("Not used") },
                        onClick = {
                            onSelectIndex(-1)
                            expanded = false
                        }
                    )
                }
                headers.forEachIndexed { idx, h ->
                    val letter = ('A' + idx)
                    DropdownMenuItem(
                        text = { Text("Column $letter · $h") },
                        onClick = {
                            onSelectIndex(idx)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

private fun queryRealDeviceContacts(
    context: Context,
    existingPhoneSet: Set<String>
): List<DeviceContactItem> {
    val result = mutableListOf<DeviceContactItem>()
    val seenPhones = mutableSetOf<String>()
    try {
        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone._ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null,
            null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )
        cursor?.use { c ->
            val idIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone._ID)
            val nameIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (c.moveToNext()) {
                val id = if (idIdx >= 0) c.getString(idIdx).orEmpty() else UUID.randomUUID().toString()
                val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty().trim() else ""
                val rawPhone = if (numIdx >= 0) c.getString(numIdx).orEmpty().trim() else ""
                val norm = rawPhone.filter { it.isDigit() }.takeLast(10)
                if (name.isNotBlank() && norm.length >= 10 && seenPhones.add(norm)) {
                    val formatted = if (norm.length == 10) "${norm.substring(0, 5)} ${norm.substring(5)}" else rawPhone
                    result.add(
                        DeviceContactItem(
                            id = id,
                            name = name,
                            phone = formatted,
                            alreadyAdded = existingPhoneSet.contains(norm)
                        )
                    )
                }
            }
        }
    } catch (_: Exception) {
    }
    return result
}

private fun splitDelimitedLine(line: String, delimiter: Char): List<String> {
    val result = mutableListOf<String>()
    val sb = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < line.length) {
        val ch = line[i]
        if (inQuotes) {
            if (ch == '"') {
                if (i + 1 < line.length && line[i + 1] == '"') {
                    sb.append('"')
                    i++
                } else {
                    inQuotes = false
                }
            } else {
                sb.append(ch)
            }
        } else {
            when (ch) {
                '"' -> inQuotes = true
                delimiter -> {
                    result.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        i++
    }
    result.add(sb.toString().trim())
    return result
}

private fun parseCsvFromUri(context: Context, uri: Uri): Pair<List<String>, List<List<String>>> {
    return try {
        val lines = mutableListOf<String>()
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream)).useLines { seq ->
                seq.forEach { line ->
                    val cleaned = line.removePrefix("\uFEFF")
                    if (cleaned.isNotBlank()) lines.add(cleaned)
                }
            }
        }
        if (lines.isEmpty()) return Pair(emptyList(), emptyList())
        val delimiter = if (lines.first().contains('\t')) '\t' else ','
        val headers = splitDelimitedLine(lines.first(), delimiter)
        val rows = lines.drop(1).map { row -> splitDelimitedLine(row, delimiter) }
        Pair(headers, rows)
    } catch (_: Exception) {
        Pair(emptyList(), emptyList())
    }
}

private fun shareSampleCustomerCsvTemplate(context: Context) {
    try {
        val csv = buildString {
            append('\uFEFF')
            appendLine("Name,Mobile,Area,Care of / Ref,Credit limit,Opening udhari")
            appendLine("Customer Name,9800000000,Area Name,Ref Name,10000,0")
        }
        val dir = File(context.cacheDir, "templates").apply { mkdirs() }
        val file = File(dir, "khatawise_customer_template.csv")
        FileOutputStream(file).use { it.write(csv.toByteArray(Charsets.UTF_8)) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newRawUri("Customer Template", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Download Sample Template").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        com.example.util.safeStartActivity(context, chooser, "No app found to open CSV template")
    } catch (_: Exception) {
        Toast.makeText(context, "Template ready: Name, Mobile, Area, Care of / Ref, Credit limit, Opening udhari", Toast.LENGTH_LONG).show()
    }
}

private fun shareSkippedRowsCsv(context: Context, skipped: List<ParsedImportRow>) {
    try {
        val csv = buildString {
            append('\uFEFF')
            appendLine("Row,Name,Mobile,Area,Opening udhari,Reason")
            skipped.forEach { r ->
                val safeName = com.example.util.BackupExportUtil.sanitizeCsvCell(r.name)
                val safePhone = com.example.util.BackupExportUtil.sanitizeCsvCell(r.phone)
                val safeVillage = com.example.util.BackupExportUtil.sanitizeCsvCell(r.village)
                val safeStatus = com.example.util.BackupExportUtil.sanitizeCsvCell(r.status.toString())
                appendLine("${r.rowNumber},\"$safeName\",\"$safePhone\",\"$safeVillage\",${r.openingUdhari.toPlainString()},\"$safeStatus\"")
            }
        }
        val dir = File(context.cacheDir, "templates").apply { mkdirs() }
        val file = File(dir, "skipped_customers.csv")
        FileOutputStream(file).use { it.write(csv.toByteArray(Charsets.UTF_8)) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newRawUri("Skipped Rows", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Download Skipped Rows").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        com.example.util.safeStartActivity(context, chooser, "No app found to share skipped rows")
    } catch (_: Exception) {
    }
}
