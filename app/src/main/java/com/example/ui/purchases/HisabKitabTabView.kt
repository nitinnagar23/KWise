package com.example.ui.purchases

import com.example.ui.theme.kw
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.CattleFeedRepository
import com.example.model.PurchaseInvoice
import com.example.model.SupplierKhataSummary
import com.example.model.SupplierLedgerEntry
import com.example.ui.theme.FlatDarkBg
import com.example.ui.theme.FlatDarkBorder
import com.example.ui.theme.FlatDarkCard
import com.example.ui.theme.FlatTextMuted
import com.example.ui.theme.FlatTextPrimary
import com.example.ui.theme.FlatTextSecondary
import com.example.util.CurrencyUtils
import com.example.util.safeStartActivity
import com.example.util.tr
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import com.example.model.SupplierPayment
import com.example.purchases.SupplierDueInfo
import com.example.purchases.SuppliersLogic
import com.example.ui.billing.KwBillFocusInputBox
import com.example.ui.components.KwFilterChip
import com.example.ui.components.KwPrimaryButton
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwClearPillBg
import com.example.ui.theme.KwGoldPillBg
import com.example.ui.theme.KwGoldPillBorder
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
import com.example.ui.theme.KwUdhariPillBg
import com.example.ui.theme.TabularNumsFeature
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign

internal val SupGreen: Color get() = KwPrimary
internal val SupGreenSoft: Color get() = KwClearPillBg
internal val SupRed: Color get() = KwUdhari
internal val SupRedSoft: Color get() = KwUdhariPillBg
internal val SupOverdue: Color get() = KwOverdue
internal val SupOverdueSoft: Color get() = KwOverduePillBg
internal val SupBlue: Color get() = KwPrimary
internal val SupBlueSoft: Color get() = KwRaised
internal val SupAvatarBg: Color get() = KwRaised
internal val SupAvatarText: Color get() = KwGoldText
internal val SupChipIdleBg: Color get() = KwRaised
data class SupplierPhoneItem(
    val number: String,
    val tag: String = "Owner" // Owner, Office, WhatsApp, Accounts, Other
)

data class SupplierProfileMetadata(
    val firmName: String,
    val contactPerson: String = "",
    val phones: List<SupplierPhoneItem> = emptyList(),
    val city: String = "",
    val gstin: String = "",
    val itemsSupplied: List<String> = emptyList(),
    val creditPeriodDays: Int = 15, // 0 = Cash only, 7, 15, 30
    val openingBalance: BigDecimal = BigDecimal.ZERO,
    val notes: String = "",
    val isActiveSupplier: Boolean = true,
    val remindBeforeDueDate: Boolean = true
) {
    val primaryPhone: String
        get() = phones.firstOrNull()?.number?.takeIf { it.isNotBlank() } ?: ""
}

object SupplierMetadataStore {
    private const val PREF_NAME = "supplier_metadata_prefs"
    private const val KEY_PROFILES = "profiles_json"

    fun loadAll(context: Context): Map<String, SupplierProfileMetadata> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PROFILES, null) ?: return emptyMap()
        return try {
            val arr = JSONArray(raw)
            val map = mutableMapOf<String, SupplierProfileMetadata>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val firmName = obj.optString("firmName").trim()
                if (firmName.isBlank()) continue
                val phonesArr = obj.optJSONArray("phones") ?: JSONArray()
                val phones = mutableListOf<SupplierPhoneItem>()
                for (j in 0 until phonesArr.length()) {
                    val pObj = phonesArr.getJSONObject(j)
                    phones.add(
                        SupplierPhoneItem(
                            number = pObj.optString("number"),
                            tag = pObj.optString("tag", "Owner")
                        )
                    )
                }
                val itemsArr = obj.optJSONArray("itemsSupplied") ?: JSONArray()
                val items = mutableListOf<String>()
                for (j in 0 until itemsArr.length()) {
                    val itStr = itemsArr.optString(j)
                    if (itStr.isNotBlank()) items.add(itStr)
                }
                val profile = SupplierProfileMetadata(
                    firmName = firmName,
                    contactPerson = obj.optString("contactPerson"),
                    phones = phones,
                    city = obj.optString("city"),
                    gstin = obj.optString("gstin"),
                    itemsSupplied = items,
                    creditPeriodDays = obj.optInt("creditPeriodDays", 15),
                    openingBalance = obj.optString("openingBalance", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                    notes = obj.optString("notes"),
                    isActiveSupplier = obj.optBoolean("isActiveSupplier", true),
                    remindBeforeDueDate = obj.optBoolean("remindBeforeDueDate", true)
                )
                map[firmName.lowercase(Locale.ROOT)] = profile
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveProfile(context: Context, profile: SupplierProfileMetadata, previousFirmName: String? = null) {
        val existing = loadAll(context).toMutableMap()
        if (!previousFirmName.isNullOrBlank()) {
            existing.remove(previousFirmName.trim().lowercase(Locale.ROOT))
        }
        existing[profile.firmName.trim().lowercase(Locale.ROOT)] = profile.copy(firmName = profile.firmName.trim())
        persistMap(context, existing)
    }

    fun deleteProfile(context: Context, firmName: String) {
        val existing = loadAll(context).toMutableMap()
        existing.remove(firmName.trim().lowercase(Locale.ROOT))
        persistMap(context, existing)
    }

    private fun persistMap(context: Context, map: Map<String, SupplierProfileMetadata>) {
        val arr = JSONArray()
        map.values.forEach { item ->
            val obj = JSONObject()
            obj.put("firmName", item.firmName)
            obj.put("contactPerson", item.contactPerson)
            val phonesArr = JSONArray()
            item.phones.forEach { p ->
                val pObj = JSONObject()
                pObj.put("number", p.number)
                pObj.put("tag", p.tag)
                phonesArr.put(pObj)
            }
            obj.put("phones", phonesArr)
            obj.put("city", item.city)
            obj.put("gstin", item.gstin)
            val itemsArr = JSONArray()
            item.itemsSupplied.forEach { itemsArr.put(it) }
            obj.put("itemsSupplied", itemsArr)
            obj.put("creditPeriodDays", item.creditPeriodDays)
            obj.put("openingBalance", item.openingBalance.toPlainString())
            obj.put("notes", item.notes)
            obj.put("isActiveSupplier", item.isActiveSupplier)
            obj.put("remindBeforeDueDate", item.remindBeforeDueDate)
            arr.put(obj)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PROFILES, arr.toString())
            .apply()
    }
}

internal fun supplierInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.getDefault())
        parts.size == 1 -> parts[0].take(2).uppercase(Locale.getDefault())
        else -> "SP"
    }
}

internal fun formatShortPurchaseBillNo(invoiceNumber: String, indexHint: Int = 0): String {
    val cleaned = invoiceNumber.trim()
    if (cleaned.startsWith("P-", ignoreCase = true)) return cleaned.uppercase(Locale.ROOT)
    val digits = cleaned.filter { it.isDigit() }.takeLast(3)
    return if (digits.isNotEmpty()) {
        "P-$digits"
    } else {
        "P-${200 + indexHint}"
    }
}

@Composable
fun SuppliersDirectoryTabView(
    supplierSummaries: List<SupplierKhataSummary>,
    invoices: List<PurchaseInvoice>,
    payments: List<SupplierPayment> = emptyList(),
    metadataMap: Map<String, SupplierProfileMetadata>,
    dueInfoMap: Map<String, SupplierDueInfo> = emptyMap(),
    initialFilter: String = "All",
    onOpenKhata: (SupplierKhataSummary) -> Unit,
    onAddSupplierClick: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    // Normalized filter values: "All", "Due", "Clear"
    var selectedFilter by remember(initialFilter) {
        val norm = when (initialFilter) {
            "You owe", "Due" -> "Due"
            "Settled", "Clear" -> "Clear"
            else -> "All"
        }
        mutableStateOf(norm)
    }
    var showInactive by remember { mutableStateOf(false) }

    val hasInactiveSuppliers = remember(supplierSummaries, metadataMap) {
        supplierSummaries.any { s ->
            val key = s.wholesalerName.trim().lowercase(Locale.ROOT)
            metadataMap[key]?.isActiveSupplier == false
        }
    }

    val computedDueMap = remember(supplierSummaries, invoices, payments, metadataMap, dueInfoMap) {
        if (dueInfoMap.isNotEmpty()) {
            dueInfoMap
        } else {
            val invByKey = invoices.groupBy { it.wholesalerName.trim().lowercase(Locale.ROOT) }
            val payByKey = payments.groupBy { it.wholesalerName.trim().lowercase(Locale.ROOT) }
            supplierSummaries.associate { s ->
                val key = s.wholesalerName.trim().lowercase(Locale.ROOT)
                val meta = metadataMap[key]
                key to SuppliersLogic.computeSupplierDueInfo(
                    wholesalerName = s.wholesalerName,
                    openingBalance = meta?.openingBalance ?: BigDecimal.ZERO,
                    invoices = invByKey[key].orEmpty(),
                    payments = payByKey[key].orEmpty(),
                    creditPeriodDays = meta?.creditPeriodDays ?: 15
                )
            }
        }
    }

    val filteredAndSorted = remember(
        supplierSummaries,
        searchQuery,
        selectedFilter,
        showInactive,
        metadataMap,
        computedDueMap
    ) {
        supplierSummaries
            .filter { summary ->
                val key = summary.wholesalerName.trim().lowercase(Locale.ROOT)
                val meta = metadataMap[key]
                val isActive = meta?.isActiveSupplier != false
                if (!showInactive && !isActive) return@filter false

                val city = meta?.city ?: ""
                val phone = summary.wholesalerPhone.ifBlank { meta?.primaryPhone ?: "" }
                val matchesSearch = if (searchQuery.isBlank()) {
                    true
                } else {
                    val q = searchQuery.trim()
                    summary.wholesalerName.contains(q, ignoreCase = true) ||
                        city.contains(q, ignoreCase = true) ||
                        phone.contains(q, ignoreCase = true)
                }

                val owed = computedDueMap[key]?.amountOwed ?: summary.balancePayable.max(BigDecimal.ZERO)
                val matchesFilter = when (selectedFilter) {
                    "Due" -> owed > BigDecimal.ZERO
                    "Clear" -> owed <= BigDecimal.ZERO
                    else -> true
                }

                matchesSearch && matchesFilter
            }
            .sortedWith(
                compareByDescending<SupplierKhataSummary> { s ->
                    val key = s.wholesalerName.trim().lowercase(Locale.ROOT)
                    computedDueMap[key]?.amountOwed ?: s.balancePayable.max(BigDecimal.ZERO)
                }.thenBy { it.wholesalerName.trim().lowercase(Locale.ROOT) }
            )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KwBg)
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Search field (52dp tall): "Search supplier" (name, city or phone)
            item(key = "suppliers_search") {
                KwBillFocusInputBox(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = tr("Search supplier", "सप्लायर खोजें"),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = KwTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingContent = if (searchQuery.isNotBlank()) {
                        {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = tr("Clear search", "साफ़ करें"),
                                tint = KwTextSecondary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { searchQuery = "" }
                            )
                        }
                    } else null,
                    modifier = Modifier.testTag("suppliers_search_input")
                )
            }

            // Chips: All | Due | Clear (+ optional Show inactive)
            item(key = "suppliers_filter_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        "All" to tr("All", "सभी"),
                        "Due" to tr("Due", "बाकी"),
                        "Clear" to tr("Clear", "साफ़")
                    ).forEach { (key, label) ->
                        KwFilterChip(
                            label = label,
                            selected = selectedFilter == key,
                            onClick = { selectedFilter = key },
                            modifier = Modifier.testTag("suppliers_filter_${key.lowercase(Locale.ROOT)}")
                        )
                    }

                    if (hasInactiveSuppliers || showInactive) {
                        KwFilterChip(
                            label = tr("Show inactive", "निष्क्रिय दिखाएं"),
                            selected = showInactive,
                            onClick = { showInactive = !showInactive },
                            modifier = Modifier.testTag("suppliers_show_inactive_chip")
                        )
                    }
                }
            }

            if (filteredAndSorted.isEmpty()) {
                item(key = "suppliers_empty") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                        color = KwCard,
                        border = BorderStroke(1.dp, KwBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (supplierSummaries.isEmpty()) {
                                    tr("Add your first supplier", "अपना पहला सप्लायर जोड़ें")
                                } else {
                                    tr("No matching suppliers found", "कोई सप्लायर नहीं मिला")
                                },
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwText
                            )
                            Text(
                                text = if (supplierSummaries.isEmpty()) {
                                    tr("Track purchases, payments and khata in one place.", "खरीद, भुगतान और खाता एक ही जगह देखें।")
                                } else {
                                    tr("Try another search or filter.", "कोई अन्य खोज या फ़िल्टर आज़माएँ।")
                                },
                                fontSize = 13.sp,
                                color = KwTextSecondary
                            )
                        }
                    }
                }
            } else {
                // §4: One card with a row per supplier
                item(key = "suppliers_list_card") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                        color = KwCard,
                        border = BorderStroke(1.dp, KwBorder)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            filteredAndSorted.forEachIndexed { idx, summary ->
                                val key = summary.wholesalerName.trim().lowercase(Locale.ROOT)
                                val meta = metadataMap[key]
                                val isInactive = meta?.isActiveSupplier == false
                                val dueInfo = computedDueMap[key]
                                val amountOwed = dueInfo?.amountOwed ?: summary.balancePayable.max(BigDecimal.ZERO)
                                val advanceAmt = dueInfo?.advanceAmount
                                    ?: if (summary.balancePayable < BigDecimal.ZERO) summary.balancePayable.abs() else BigDecimal.ZERO
                                val creditDays = meta?.creditPeriodDays ?: 15
                                val metaLine = SuppliersLogic.formatSupplierListMetaLine(
                                    city = meta?.city.orEmpty(),
                                    creditPeriodDays = creditDays
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = KwTokens.LIST_ROW_MIN_HEIGHT_DP.dp)
                                        .clickable { onOpenKhata(summary) }
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                        .testTag("supplier_card_${summary.wholesalerName}"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 12.dp),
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
                                                text = supplierInitials(summary.wholesalerName),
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
                                                text = summary.wholesalerName,
                                                fontSize = 15.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                lineHeight = 21.sp,
                                                color = if (isInactive) KwTextSecondary else KwText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (isInactive) "$metaLine · Inactive" else metaLine,
                                                fontSize = 13.sp,
                                                color = KwTextSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        when {
                                            amountOwed > BigDecimal.ZERO -> {
                                                Text(
                                                    text = CurrencyUtils.formatInr(amountOwed),
                                                    style = TextStyle(
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFeatureSettings = TabularNumsFeature,
                                                        textAlign = TextAlign.End
                                                    ),
                                                    color = KwUdhari
                                                )
                                                val dueText = dueInfo?.dueStatusLabel ?: ""
                                                if (dueText.isNotBlank()) {
                                                    Text(
                                                        text = dueText,
                                                        fontSize = 12.5.sp,
                                                        fontWeight = if (dueInfo?.isOverdue == true) FontWeight.SemiBold else FontWeight.Medium,
                                                        color = if (dueInfo?.isOverdue == true) KwOverdue else KwTextSecondary,
                                                        textAlign = TextAlign.End
                                                    )
                                                }
                                            }
                                            advanceAmt > BigDecimal.ZERO -> {
                                                Text(
                                                    text = "Advance ${CurrencyUtils.formatInr(advanceAmt)}",
                                                    style = TextStyle(
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontFeatureSettings = TabularNumsFeature,
                                                        textAlign = TextAlign.End
                                                    ),
                                                    color = KwClear
                                                )
                                            }
                                            else -> {
                                                Text(
                                                    text = tr("Clear", "साफ़"),
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = KwText,
                                                    textAlign = TextAlign.End
                                                )
                                            }
                                        }
                                    }
                                }

                                if (idx < filteredAndSorted.lastIndex) {
                                    HorizontalDivider(
                                        color = KwBorder,
                                        thickness = 1.dp,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // §4: Fixed bottom bar with green Add supplier button
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = KwBg,
            border = BorderStroke(1.dp, KwBorder)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                KwPrimaryButton(
                    text = tr("Add supplier", "सप्लायर जोड़ें"),
                    onClick = onAddSupplierClick,
                    leadingIcon = Icons.Default.Add,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_supplier_fab")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SupplierKhataScreen(
    summary: SupplierKhataSummary,
    repository: CattleFeedRepository,
    metadata: SupplierProfileMetadata?,
    onBack: () -> Unit,
    onEditSupplier: () -> Unit,
    onNewPurchaseBill: () -> Unit,
    onPaySupplier: () -> Unit,
    onOpenStatement: () -> Unit = {}
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var entries by remember { mutableStateOf<List<SupplierLedgerEntry>>(emptyList()) }
    var newestFirst by remember { mutableStateOf(true) }
    val shortDateFormat = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }

    LaunchedEffect(summary.wholesalerName, summary.balancePayable, summary.totalPurchases, summary.totalPaid) {
        entries = repository.getSupplierLedger(summary.wholesalerName)
    }

    val city = metadata?.city?.trim().orEmpty()
    val phone = summary.wholesalerPhone.ifBlank { metadata?.primaryPhone ?: "" }
    val headerSubtitle = listOf(city, phone).filter { it.isNotBlank() }.joinToString(" · ")

    val invoiceProducts = remember(entries, metadata) {
        val fromInvoices = entries.filterIsInstance<SupplierLedgerEntry.InvoiceEntry>()
            .flatMap { it.invoice.getItems().map { item -> item.feedName } }
        (metadata?.itemsSupplied.orEmpty() + fromInvoices).filter { it.isNotBlank() }.distinct()
    }

    val creditDays = metadata?.creditPeriodDays ?: 15
    val lastPurchaseDate = remember(entries, summary.lastTransactionDate) {
        entries.filterIsInstance<SupplierLedgerEntry.InvoiceEntry>()
            .maxOfOrNull { it.invoice.date } ?: summary.lastTransactionDate
    }
    val nextDueDateMillis = remember(lastPurchaseDate, creditDays) {
        if (lastPurchaseDate > 0L && creditDays > 0) {
            lastPurchaseDate + creditDays * 24L * 60L * 60L * 1000L
        } else 0L
    }

    // Compute chronological running balance for each entry (invoices before payments on equal timestamps)
    val openingBalanceAmt = remember(metadata) { metadata?.openingBalance ?: BigDecimal.ZERO }
    val entriesWithRunningBalance = remember(entries, openingBalanceAmt, newestFirst) {
        val asc = entries.sortedWith(
            compareBy<SupplierLedgerEntry> { it.date }
                .thenBy { if (it is SupplierLedgerEntry.InvoiceEntry) 0 else 1 }
        )
        var running = openingBalanceAmt
        val computed = asc.mapIndexed { idx, entry ->
            when (entry) {
                is SupplierLedgerEntry.InvoiceEntry -> {
                    running = running.add(entry.invoice.totalInvoiceCost.subtract(entry.invoice.paidAmount))
                }
                is SupplierLedgerEntry.PaymentEntry -> {
                    running = running.subtract(entry.payment.amount)
                }
            }
            Triple(entry, running, idx)
        }
        if (newestFirst) computed.reversed() else computed
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FlatDarkBg)
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp)
    ) {
        // Header matching Suppliers · Khata.pdf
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
                    .testTag("supplier_khata_back_btn"),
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
                    text = summary.wholesalerName,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = FlatTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = headerSubtitle,
                    fontSize = 13.sp,
                    color = FlatTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = onOpenStatement,
                    modifier = Modifier
                        .size(42.dp)
                        .testTag("supplier_khata_statement_btn"),
                    shape = RoundedCornerShape(13.dp),
                    color = FlatDarkCard,
                    border = BorderStroke(1.dp, FlatDarkBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = "Supplier statement",
                            tint = FlatTextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Surface(
                    onClick = onEditSupplier,
                    modifier = Modifier
                        .size(42.dp)
                        .testTag("supplier_khata_edit_btn"),
                    shape = RoundedCornerShape(13.dp),
                    color = FlatDarkCard,
                    border = BorderStroke(1.dp, FlatDarkBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit supplier",
                            tint = FlatTextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Surface(
                    onClick = {
                        if (phone.isNotBlank()) {
                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                            safeStartActivity(context, dialIntent, "No phone app available")
                        }
                    },
                    modifier = Modifier
                        .size(42.dp)
                        .testTag("supplier_khata_call_btn"),
                    shape = RoundedCornerShape(13.dp),
                    color = FlatDarkCard,
                    border = BorderStroke(1.dp, FlatDarkBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Phone,
                            contentDescription = "Call supplier",
                            tint = SupGreen,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // YOU OWE Hero Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = FlatDarkCard,
                border = BorderStroke(1.dp, FlatDarkBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = tr("YOU OWE", "देना बाकी"),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = FlatTextSecondary,
                        letterSpacing = 0.7.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = CurrencyUtils.formatInr(summary.balancePayable),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (summary.balancePayable > BigDecimal.ZERO) SupRed else SupGreen
                        )

                        if (lastPurchaseDate > 0L) {
                            Text(
                                text = "Last bought ${shortDateFormat.format(Date(lastPurchaseDate))}",
                                fontSize = 13.sp,
                                color = FlatTextSecondary,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        invoiceProducts.take(3).forEach { prodName ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = SupChipIdleBg
                            ) {
                                Text(
                                    text = prodName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = FlatTextPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SupChipIdleBg
                        ) {
                            Text(
                                text = if (creditDays > 0) "Credit $creditDays days" else "Cash only",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }

                        if (summary.balancePayable > BigDecimal.ZERO && nextDueDateMillis > 0L) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = SupBlueSoft
                            ) {
                                Text(
                                    text = "Next due ${shortDateFormat.format(Date(nextDueDateMillis))}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SupBlue,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Two Action Buttons: + Purchase bill | Pay supplier
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onNewPurchaseBill,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("khata_new_purchase_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SupGreen,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tr("Purchase bill", "खरीद बिल"),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onPaySupplier,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pay_from_khata_btn"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, SupGreen),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = FlatDarkCard,
                        contentColor = SupGreen
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = tr("Pay supplier", "भुगतान करें"),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = SupGreen,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Khata Statement Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = FlatDarkCard,
                border = BorderStroke(1.dp, FlatDarkBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Khata", "खाता"),
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextPrimary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("Statement", "स्टेटमेंट"),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SupGreen,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onOpenStatement() }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("khata_open_statement_link")
                            )
                            Text(
                                text = if (newestFirst) tr("Newest first", "नया पहले") else tr("Oldest first", "पुराना पहले"),
                                fontSize = 13.sp,
                                color = FlatTextSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { newestFirst = !newestFirst }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = FlatDarkBorder, thickness = 1.dp)

                    if (entriesWithRunningBalance.isEmpty() && openingBalanceAmt <= BigDecimal.ZERO) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tr("No khata entries recorded yet.", "अभी तक कोई लेन-देन दर्ज नहीं है।"),
                                fontSize = 13.5.sp,
                                color = FlatTextMuted
                            )
                        }
                    } else {
                        if (!newestFirst && openingBalanceAmt > BigDecimal.ZERO) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tr("Open", "शुरू"),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FlatTextSecondary,
                                    modifier = Modifier.width(52.dp)
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = tr("Opening balance", "शुरुआती बकाया"),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FlatTextPrimary
                                    )
                                    Text(
                                        text = tr("Previous payable balance", "पिछला बकाया"),
                                        fontSize = 12.5.sp,
                                        color = FlatTextSecondary
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "+${CurrencyUtils.formatInr(openingBalanceAmt)}",
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SupRed
                                    )
                                    Text(
                                        text = "Bal ${CurrencyUtils.formatInr(openingBalanceAmt)}",
                                        fontSize = 12.sp,
                                        color = FlatTextSecondary
                                    )
                                }
                            }
                            if (entriesWithRunningBalance.isNotEmpty()) {
                                HorizontalDivider(color = FlatDarkBorder, thickness = 1.dp)
                            }
                        }
                        entriesWithRunningBalance.forEachIndexed { index, (entry, runningBal, idx) ->
                            when (entry) {
                                is SupplierLedgerEntry.PaymentEntry -> {
                                    val pay = entry.payment
                                    val modeTitle = when (pay.paymentMode.uppercase(Locale.ROOT)) {
                                        "UPI" -> "UPI"
                                        "BANK", "BANK_TRANSFER" -> "Bank"
                                        "CHEQUE" -> "Cheque"
                                        else -> "Cash"
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = shortDateFormat.format(Date(pay.date)),
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = FlatTextSecondary,
                                            modifier = Modifier.width(52.dp)
                                        )

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "Payment · $modeTitle",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = FlatTextPrimary
                                            )
                                            Text(
                                                text = pay.note.ifBlank { "Part payment" },
                                                fontSize = 12.5.sp,
                                                color = FlatTextSecondary
                                            )
                                        }

                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "−${CurrencyUtils.formatInr(pay.amount)}",
                                                fontSize = 15.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = SupGreen
                                            )
                                            Text(
                                                text = "Bal ${CurrencyUtils.formatInr(runningBal)}",
                                                fontSize = 12.sp,
                                                color = FlatTextSecondary
                                            )
                                        }
                                    }
                                }

                                is SupplierLedgerEntry.InvoiceEntry -> {
                                    val inv = entry.invoice
                                    val shortNo = formatShortPurchaseBillNo(inv.invoiceNumber, idx + 1)
                                    val itemsDesc = inv.getItems().joinToString(", ") { item ->
                                        if (item.bags > 0) "${item.feedName} × ${item.bags} bags"
                                        else "${item.feedName} × ${CurrencyUtils.formatWeight(item.totalKg)} kg"
                                    }.ifBlank { "Cattle Feed" }
                                    val charges = inv.ladhan.add(inv.utaar).add(inv.gaadiKiraya)
                                    val chargesPart = if (charges > BigDecimal.ZERO) " + charges ${CurrencyUtils.formatInr(charges)}" else ""
                                    val paidPart = if (inv.balanceAmount.compareTo(BigDecimal.ZERO) == 0) {
                                        "paid in full"
                                    } else {
                                        "paid ${CurrencyUtils.formatInr(inv.paidAmount)}"
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = shortDateFormat.format(Date(inv.date)),
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = FlatTextSecondary,
                                            modifier = Modifier.width(52.dp)
                                        )

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "Purchase #$shortNo",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = FlatTextPrimary
                                            )
                                            Text(
                                                text = "$itemsDesc$chargesPart · $paidPart",
                                                fontSize = 12.5.sp,
                                                color = FlatTextSecondary
                                            )
                                        }

                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            val addedKhata = inv.balanceAmount
                                            Text(
                                                text = if (addedKhata > BigDecimal.ZERO) {
                                                    "+${CurrencyUtils.formatInr(addedKhata)}"
                                                } else {
                                                    "₹0"
                                                },
                                                fontSize = 15.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (addedKhata > BigDecimal.ZERO) SupRed else FlatTextPrimary
                                            )
                                            Text(
                                                text = "Bal ${CurrencyUtils.formatInr(runningBal)}",
                                                fontSize = 12.sp,
                                                color = FlatTextSecondary
                                            )
                                        }
                                    }
                                }
                            }

                            if (index < entriesWithRunningBalance.lastIndex) {
                                HorizontalDivider(color = FlatDarkBorder, thickness = 1.dp)
                            }
                        }

                        if (newestFirst && openingBalanceAmt > BigDecimal.ZERO) {
                            if (entriesWithRunningBalance.isNotEmpty()) {
                                HorizontalDivider(color = FlatDarkBorder, thickness = 1.dp)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tr("Open", "शुरू"),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FlatTextSecondary,
                                    modifier = Modifier.width(52.dp)
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = tr("Opening balance", "शुरुआती बकाया"),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FlatTextPrimary
                                    )
                                    Text(
                                        text = tr("Previous payable balance", "पिछला बकाया"),
                                        fontSize = 12.5.sp,
                                        color = FlatTextSecondary
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "+${CurrencyUtils.formatInr(openingBalanceAmt)}",
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SupRed
                                    )
                                    Text(
                                        text = "Bal ${CurrencyUtils.formatInr(openingBalanceAmt)}",
                                        fontSize = 12.sp,
                                        color = FlatTextSecondary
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
