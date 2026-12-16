package com.example.ui.purchases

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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.PashuAaharApp
import com.example.data.repository.CattleFeedRepository
import com.example.model.PurchaseInvoice
import com.example.model.SupplierKhataSummary
import com.example.model.SupplierPayment
import com.example.model.User
import com.example.purchases.SupplierDueInfo
import com.example.purchases.SuppliersLogic
import com.example.ui.components.KwPrimaryButton
import com.example.ui.components.KwSecondaryButton
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwClear
import com.example.ui.theme.KwGoldText
import com.example.ui.theme.KwOverdue
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwTokens
import com.example.ui.theme.KwUdhari
import com.example.ui.theme.TabularNumsFeature
import com.example.util.CurrencyUtils
import com.example.util.tr
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.Locale

private enum class SuppliersSubScreen {
    MAIN_TABS,
    SUPPLIER_KHATA,
    ADD_EDIT_SUPPLIER,
    NEW_PURCHASE_BILL,
    PAY_SUPPLIER,
    SUPPLIER_STATEMENT
}

@Composable
fun PurchasesScreen(
    repository: CattleFeedRepository,
    currentUser: User?,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val securityConfig by remember { com.example.security.AppSecurityPreferences.getInstance(context) }.configFlow.collectAsState()

    // Data streams
    val purchaseInvoices by repository.allPurchaseInvoices.collectAsState(initial = emptyList())
    val legacyPurchases by repository.allPurchases.collectAsState(initial = emptyList())
    val supplierPayments by repository.allSupplierPayments.collectAsState(initial = emptyList())
    val rawSupplierSummaries by repository.supplierSummaries.collectAsState(initial = emptyList())
    val products by repository.allProducts.collectAsState(initial = emptyList())
    val settings by repository.settingsFlow.collectAsState(initial = null)

    // Metadata store (city, contactPerson, phones, creditPeriodDays, itemsSupplied, openingBalance, active)
    var metadataVersion by remember { mutableIntStateOf(0) }
    val metadataMap = remember(metadataVersion) {
        SupplierMetadataStore.loadAll(context)
    }

    // Merge repository supplier summaries with saved SupplierMetadataStore profiles (preserving signed balance for advances)
    val supplierSummaries = remember(rawSupplierSummaries, metadataMap) {
        val map = mutableMapOf<String, SupplierKhataSummary>()
        rawSupplierSummaries.forEach { s ->
            val key = s.wholesalerName.trim().lowercase(Locale.ROOT)
            val meta = metadataMap[key]
            val openBal = meta?.openingBalance?.max(BigDecimal.ZERO) ?: BigDecimal.ZERO
            val phone = s.wholesalerPhone.ifBlank { meta?.primaryPhone ?: "" }
            val existing = map[key]
            if (existing == null) {
                val totalPurch = s.totalPurchases.add(openBal)
                val bal = totalPurch.subtract(s.totalPaid)
                map[key] = s.copy(
                    wholesalerPhone = phone,
                    totalPurchases = totalPurch,
                    balancePayable = bal
                )
            } else {
                val mergedPurch = existing.totalPurchases.add(s.totalPurchases)
                val mergedPaid = existing.totalPaid.add(s.totalPaid)
                val mergedBal = mergedPurch.subtract(mergedPaid)
                map[key] = existing.copy(
                    wholesalerPhone = existing.wholesalerPhone.ifBlank { phone },
                    totalPurchases = mergedPurch,
                    totalPaid = mergedPaid,
                    balancePayable = mergedBal,
                    invoiceCount = existing.invoiceCount + s.invoiceCount,
                    lastTransactionDate = maxOf(existing.lastTransactionDate, s.lastTransactionDate)
                )
            }
        }
        metadataMap.forEach { (key, meta) ->
            if (!map.containsKey(key)) {
                val openBal = meta.openingBalance.max(BigDecimal.ZERO)
                map[key] = SupplierKhataSummary(
                    wholesalerName = meta.firmName,
                    wholesalerPhone = meta.primaryPhone,
                    totalPurchases = openBal,
                    totalPaid = BigDecimal.ZERO,
                    balancePayable = openBal,
                    invoiceCount = 0,
                    lastTransactionDate = 0L
                )
            }
        }
        map.values.sortedWith(
            compareByDescending<SupplierKhataSummary> { it.balancePayable.max(BigDecimal.ZERO) }
                .thenBy { it.wholesalerName.trim().lowercase(Locale.ROOT) }
        )
    }

    // Live due dates, overdue counts, and signed balances computed via SuppliersLogic (§10)
    val dueInfoMap = remember(supplierSummaries, purchaseInvoices, supplierPayments, metadataMap) {
        val invByKey = purchaseInvoices.groupBy { it.wholesalerName.trim().lowercase(Locale.ROOT) }
        val payByKey = supplierPayments.groupBy { it.wholesalerName.trim().lowercase(Locale.ROOT) }
        val now = System.currentTimeMillis()
        supplierSummaries.associate { s ->
            val key = s.wholesalerName.trim().lowercase(Locale.ROOT)
            val meta = metadataMap[key]
            key to SuppliersLogic.computeSupplierDueInfo(
                wholesalerName = s.wholesalerName,
                openingBalance = meta?.openingBalance ?: BigDecimal.ZERO,
                invoices = invByKey[key].orEmpty(),
                payments = payByKey[key].orEmpty(),
                creditPeriodDays = meta?.creditPeriodDays ?: 15,
                nowMillis = now
            )
        }
    }

    // Navigation & dialog states
    // 0 -> Home, 1 -> Suppliers, 2 -> Bills, 3 -> Payments
    var selectedTab by remember { mutableIntStateOf(0) }
    var directoryInitialFilter by remember { mutableStateOf("All") }
    var currentSubScreen by remember { mutableStateOf(SuppliersSubScreen.MAIN_TABS) }
    var selectedSupplierNameForKhata by remember { mutableStateOf<String?>(null) }
    var supplierMetadataToEdit by remember { mutableStateOf<SupplierProfileMetadata?>(null) }
    var preselectedSupplierForNewBill by remember { mutableStateOf<String?>(null) }
    var preselectedSupplierForPayment by remember { mutableStateOf<SupplierKhataSummary?>(null) }
    var returnToKhataAfterSubScreen by remember { mutableStateOf(false) }

    var selectedInvoiceForDetails by remember { mutableStateOf<PurchaseInvoice?>(null) }
    var selectedPaymentForEdit by remember { mutableStateOf<SupplierPayment?>(null) }

    // Staff access check
    if (!com.example.model.can(currentUser?.role, com.example.model.Permission.ACCESS_SUPPLIERS)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(KwBg)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp))
                    .background(KwCard)
                    .border(1.dp, KwBorder, RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp))
                    .padding(24.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = null,
                        tint = KwUdhari,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "Access restricted",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = KwText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Purchases and wholesaler ledger is restricted to managers and administrators only.",
                        color = KwTextSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        return
    }

    // Active supplier names only (inactive suppliers hidden in Select supplier and new bills per §6 & §9)
    val activeWholesalerNames = remember(supplierSummaries, legacyPurchases, metadataMap) {
        val names = mutableSetOf<String>()
        supplierSummaries.forEach { names.add(it.wholesalerName) }
        legacyPurchases.forEach { names.add(it.wholesalerName) }
        names
            .filter { name ->
                val meta = metadataMap[name.trim().lowercase(Locale.ROOT)]
                meta?.isActiveSupplier != false
            }
            .sorted()
    }

    // Active sub-screens
    when (currentSubScreen) {
        SuppliersSubScreen.SUPPLIER_KHATA -> {
            val activeSummary = remember(supplierSummaries, selectedSupplierNameForKhata) {
                supplierSummaries.find {
                    it.wholesalerName.equals(selectedSupplierNameForKhata ?: "", ignoreCase = true)
                } ?: selectedSupplierNameForKhata?.let { SupplierKhataSummary(wholesalerName = it) }
            }
            if (activeSummary != null) {
                val meta = metadataMap[activeSummary.wholesalerName.trim().lowercase(Locale.ROOT)]
                SupplierKhataScreen(
                    summary = activeSummary,
                    repository = repository,
                    metadata = meta,
                    onBack = { currentSubScreen = SuppliersSubScreen.MAIN_TABS },
                    onEditSupplier = {
                        supplierMetadataToEdit = meta ?: SupplierProfileMetadata(
                            firmName = activeSummary.wholesalerName,
                            phones = if (activeSummary.wholesalerPhone.isNotBlank()) {
                                listOf(SupplierPhoneItem(activeSummary.wholesalerPhone, "Owner"))
                            } else emptyList()
                        )
                        returnToKhataAfterSubScreen = true
                        currentSubScreen = SuppliersSubScreen.ADD_EDIT_SUPPLIER
                    },
                    onNewPurchaseBill = {
                        preselectedSupplierForNewBill = activeSummary.wholesalerName
                        returnToKhataAfterSubScreen = true
                        currentSubScreen = SuppliersSubScreen.NEW_PURCHASE_BILL
                    },
                    onPaySupplier = {
                        preselectedSupplierForPayment = activeSummary
                        returnToKhataAfterSubScreen = true
                        currentSubScreen = SuppliersSubScreen.PAY_SUPPLIER
                    },
                    onOpenStatement = {
                        currentSubScreen = SuppliersSubScreen.SUPPLIER_STATEMENT
                    }
                )
            } else {
                currentSubScreen = SuppliersSubScreen.MAIN_TABS
            }
        }

        SuppliersSubScreen.ADD_EDIT_SUPPLIER -> {
            val toastSavedMsg = tr("Supplier saved", "सप्लायर सेव किया गया")
            val toastDeletedMsg = tr("Supplier deleted", "सप्लायर हटाया गया")
            val editingSummary = remember(supplierSummaries, supplierMetadataToEdit) {
                val targetName = supplierMetadataToEdit?.firmName ?: ""
                supplierSummaries.find { it.wholesalerName.equals(targetName, ignoreCase = true) }
            }
            AddEditSupplierScreen(
                existingMetadata = supplierMetadataToEdit,
                allProducts = products,
                balancePayable = editingSummary?.balancePayable ?: BigDecimal.ZERO,
                hasPurchaseBills = (editingSummary?.invoiceCount ?: 0) > 0,
                onBack = {
                    currentSubScreen = if (returnToKhataAfterSubScreen && selectedSupplierNameForKhata != null) {
                        SuppliersSubScreen.SUPPLIER_KHATA
                    } else {
                        SuppliersSubScreen.MAIN_TABS
                    }
                },
                onSaveSupplier = { savedMeta ->
                    val prevName = supplierMetadataToEdit?.firmName?.trim().orEmpty()
                    val nextName = savedMeta.firmName.trim()
                    SupplierMetadataStore.saveProfile(
                        context = context,
                        profile = savedMeta,
                        previousFirmName = prevName.ifBlank { null }
                    )
                    if (prevName.isNotBlank() && !prevName.equals(nextName, ignoreCase = false)) {
                        scope.launch {
                            try {
                                repository.renameSupplier(prevName, nextName)
                            } catch (_: Exception) {}
                        }
                    }
                    metadataVersion++
                    selectedSupplierNameForKhata = savedMeta.firmName
                    Toast.makeText(context, toastSavedMsg, Toast.LENGTH_SHORT).show()
                    currentSubScreen = if (returnToKhataAfterSubScreen) {
                        SuppliersSubScreen.SUPPLIER_KHATA
                    } else {
                        selectedTab = 1
                        SuppliersSubScreen.MAIN_TABS
                    }
                },
                onDeleteSupplier = if (supplierMetadataToEdit != null) {
                    {
                        val firmToDelete = supplierMetadataToEdit?.firmName ?: ""
                        if (firmToDelete.isNotBlank()) {
                            SupplierMetadataStore.deleteProfile(context, firmToDelete)
                            metadataVersion++
                        }
                        selectedSupplierNameForKhata = null
                        Toast.makeText(context, toastDeletedMsg, Toast.LENGTH_SHORT).show()
                        selectedTab = 1
                        currentSubScreen = SuppliersSubScreen.MAIN_TABS
                    }
                } else null
            )
        }

        SuppliersSubScreen.NEW_PURCHASE_BILL -> {
            val toastBillSavedMsg = tr("Purchase bill saved", "खरीद बिल सेव किया गया")
            NewPurchaseBillScreen(
                products = products,
                existingSuppliers = activeWholesalerNames,
                preselectedSupplier = preselectedSupplierForNewBill,
                metadataMap = metadataMap,
                supplierSummaries = supplierSummaries,
                onBack = {
                    currentSubScreen = if (returnToKhataAfterSubScreen && selectedSupplierNameForKhata != null) {
                        SuppliersSubScreen.SUPPLIER_KHATA
                    } else {
                        SuppliersSubScreen.MAIN_TABS
                    }
                },
                onSaveNewSupplier = { savedMeta ->
                    SupplierMetadataStore.saveProfile(context = context, profile = savedMeta)
                    metadataVersion++
                },
                onSaveNewProduct = { newProd ->
                    repository.saveProduct(newProd, actor = currentUser)
                },
                onSaveInvoice = { wholesaler, phone, invNum, items, ladhan, utaar, kiraya, paid, notes, billDateMillis ->
                    val hasInvalidItem = items.isEmpty() || items.any { req ->
                        (req.bags <= 0 && req.looseKg <= BigDecimal.ZERO) ||
                            (req.customBagPrice != null && req.customBagPrice <= BigDecimal.ZERO) ||
                            (req.customPricePerKg != null && req.customPricePerKg <= BigDecimal.ZERO)
                    }
                    if (hasInvalidItem) {
                        Toast.makeText(
                            context,
                            "Enter a valid rate and quantity for every item",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        scope.launch {
                            try {
                                repository.recordPurchaseInvoice(
                                    wholesalerName = wholesaler,
                                    wholesalerPhone = phone,
                                    invoiceNumber = invNum,
                                    items = items,
                                    ladhan = ladhan,
                                    utaar = utaar,
                                    gaadiKiraya = kiraya,
                                    paidAmount = paid,
                                    notes = notes,
                                    recordedByUserId = currentUser?.id ?: "",
                                    dateMillis = billDateMillis
                                )
                                Toast.makeText(context, toastBillSavedMsg, Toast.LENGTH_SHORT).show()
                                currentSubScreen = if (returnToKhataAfterSubScreen && selectedSupplierNameForKhata != null) {
                                    SuppliersSubScreen.SUPPLIER_KHATA
                                } else {
                                    SuppliersSubScreen.MAIN_TABS
                                }
                            } catch (e: Exception) {
                                Toast.makeText(
                                    context,
                                    e.message ?: "Unable to save purchase bill",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                }
            )
        }

        SuppliersSubScreen.PAY_SUPPLIER -> {
            val targetSummary = preselectedSupplierForPayment
                ?: supplierSummaries.firstOrNull { it.balancePayable > BigDecimal.ZERO }
                ?: supplierSummaries.firstOrNull()
            PaySupplierFlowScreen(
                initialSummary = targetSummary,
                allSummaries = supplierSummaries,
                allInvoices = purchaseInvoices,
                allPayments = supplierPayments,
                metadataMap = metadataMap,
                dueInfoMap = dueInfoMap,
                repository = repository,
                currentUser = currentUser,
                onBack = {
                    currentSubScreen = if (returnToKhataAfterSubScreen && selectedSupplierNameForKhata != null) {
                        SuppliersSubScreen.SUPPLIER_KHATA
                    } else {
                        SuppliersSubScreen.MAIN_TABS
                    }
                },
                onViewSupplierKhata = { wholesaler ->
                    selectedSupplierNameForKhata = wholesaler
                    currentSubScreen = SuppliersSubScreen.SUPPLIER_KHATA
                },
                onDone = {
                    currentSubScreen = if (returnToKhataAfterSubScreen && selectedSupplierNameForKhata != null) {
                        SuppliersSubScreen.SUPPLIER_KHATA
                    } else {
                        SuppliersSubScreen.MAIN_TABS
                    }
                }
            )
        }

        SuppliersSubScreen.SUPPLIER_STATEMENT -> {
            val activeSummary = remember(supplierSummaries, selectedSupplierNameForKhata) {
                supplierSummaries.find {
                    it.wholesalerName.equals(selectedSupplierNameForKhata ?: "", ignoreCase = true)
                } ?: selectedSupplierNameForKhata?.let { SupplierKhataSummary(wholesalerName = it) }
            }
            if (activeSummary != null) {
                val meta = metadataMap[activeSummary.wholesalerName.trim().lowercase(Locale.ROOT)]
                SupplierStatementScreen(
                    summary = activeSummary,
                    metadata = meta,
                    repository = repository,
                    settings = settings,
                    currentUser = currentUser,
                    onBack = {
                        currentSubScreen = SuppliersSubScreen.SUPPLIER_KHATA
                    }
                )
            } else {
                currentSubScreen = SuppliersSubScreen.MAIN_TABS
            }
        }

        SuppliersSubScreen.MAIN_TABS -> {
            if (onBack != null) {
                BackHandler { onBack() }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(KwBg)
            ) {
                // Header (§3): back button, Suppliers, subtitle "Purchases, payments and khata"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onBack != null) {
                        Surface(
                            onClick = onBack,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("suppliers_back_btn"),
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
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("Suppliers", "सप्लायर"),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwText
                        )
                        Text(
                            text = tr("Purchases, payments and khata", "खरीद, भुगतान और खाता"),
                            fontSize = 13.sp,
                            color = KwTextSecondary
                        )
                    }

                    if (securityConfig.sensitiveLockEnabled &&
                        securityConfig.lockSuppliers &&
                        (securityConfig.sensitivePinHash.isNotBlank() || securityConfig.sensitiveBiometricEnabled)
                    ) {
                        Surface(
                            onClick = { PashuAaharApp.setSensitiveUnlocked(false) },
                            shape = RoundedCornerShape(50),
                            color = KwRaised,
                            border = BorderStroke(1.dp, KwBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Lock",
                                    tint = KwTextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = tr("Lock", "लॉक"),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwText
                                )
                            }
                        }
                    }
                }

                // §2 Tabs: Home | Suppliers | Bills | Payments
                // Equal width at normal font scale; switches to ScrollableTabRow on large system font
                // so labels are NEVER cut with "…".
                val tabs = listOf(
                    Triple(0, tr("Home", "होम"), "tab_home"),
                    Triple(1, tr("Suppliers", "सप्लायर"), "tab_hisab_kitab"),
                    Triple(2, tr("Bills", "बिल"), "tab_invoices"),
                    Triple(3, tr("Payments", "भुगतान"), "tab_payments")
                )
                val useScrollableTabs = LocalDensity.current.fontScale > 1.15f

                if (useScrollableTabs) {
                    ScrollableTabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = KwBg,
                        contentColor = KwPrimary,
                        edgePadding = 12.dp,
                        indicator = { tabPositions ->
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = KwPrimary,
                                height = 3.dp
                            )
                        },
                        divider = {
                            HorizontalDivider(color = KwBorder, thickness = 1.dp)
                        }
                    ) {
                        tabs.forEach { (idx, title, tag) ->
                            val isSelected = selectedTab == idx
                            Tab(
                                selected = isSelected,
                                onClick = {
                                    if (idx == 1) directoryInitialFilter = "All"
                                    selectedTab = idx
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 46.dp)
                                    .testTag(tag),
                                text = {
                                    Text(
                                        text = title,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) KwPrimary else KwTextSecondary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                    }
                } else {
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = KwBg,
                        contentColor = KwPrimary,
                        indicator = { tabPositions ->
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = KwPrimary,
                                height = 3.dp
                            )
                        },
                        divider = {
                            HorizontalDivider(color = KwBorder, thickness = 1.dp)
                        }
                    ) {
                        tabs.forEach { (idx, title, tag) ->
                            val isSelected = selectedTab == idx
                            Tab(
                                selected = isSelected,
                                onClick = {
                                    if (idx == 1) directoryInitialFilter = "All"
                                    selectedTab = idx
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 46.dp)
                                    .testTag(tag),
                                text = {
                                    Text(
                                        text = title,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) KwPrimary else KwTextSecondary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                    }
                }

                when (selectedTab) {
                    0 -> {
                        SuppliersHomeTabView(
                            supplierSummaries = supplierSummaries,
                            invoices = purchaseInvoices,
                            payments = supplierPayments,
                            dueInfoMap = dueInfoMap,
                            onAddSupplier = {
                                supplierMetadataToEdit = null
                                returnToKhataAfterSubScreen = false
                                currentSubScreen = SuppliersSubScreen.ADD_EDIT_SUPPLIER
                            },
                            onNewPurchaseBill = {
                                preselectedSupplierForNewBill = null
                                returnToKhataAfterSubScreen = false
                                currentSubScreen = SuppliersSubScreen.NEW_PURCHASE_BILL
                            },
                            onPaySupplier = {
                                preselectedSupplierForPayment = supplierSummaries.firstOrNull { it.balancePayable > BigDecimal.ZERO }
                                returnToKhataAfterSubScreen = false
                                currentSubScreen = SuppliersSubScreen.PAY_SUPPLIER
                            },
                            onOpenSupplierKhata = { summary ->
                                selectedSupplierNameForKhata = summary.wholesalerName
                                currentSubScreen = SuppliersSubScreen.SUPPLIER_KHATA
                            }
                        )
                    }

                    1 -> {
                        SuppliersDirectoryTabView(
                            supplierSummaries = supplierSummaries,
                            invoices = purchaseInvoices,
                            payments = supplierPayments,
                            metadataMap = metadataMap,
                            dueInfoMap = dueInfoMap,
                            initialFilter = directoryInitialFilter,
                            onOpenKhata = { summary ->
                                selectedSupplierNameForKhata = summary.wholesalerName
                                currentSubScreen = SuppliersSubScreen.SUPPLIER_KHATA
                            },
                            onAddSupplierClick = {
                                supplierMetadataToEdit = null
                                returnToKhataAfterSubScreen = false
                                currentSubScreen = SuppliersSubScreen.ADD_EDIT_SUPPLIER
                            }
                        )
                    }

                    2 -> {
                        PurchaseBillsTabView(
                            invoices = purchaseInvoices,
                            onInvoiceClick = { inv -> selectedInvoiceForDetails = inv },
                            onAddPurchaseBillClick = {
                                preselectedSupplierForNewBill = null
                                returnToKhataAfterSubScreen = false
                                currentSubScreen = SuppliersSubScreen.NEW_PURCHASE_BILL
                            }
                        )
                    }

                    3 -> {
                        SupplierPaymentsTabView(
                            payments = supplierPayments,
                            invoices = purchaseInvoices,
                            supplierSummaries = supplierSummaries,
                            onPaymentClick = { payment ->
                                selectedPaymentForEdit = payment
                            },
                            onAddPaymentClick = {
                                preselectedSupplierForPayment = supplierSummaries.firstOrNull { it.balancePayable > BigDecimal.ZERO }
                                returnToKhataAfterSubScreen = false
                                currentSubScreen = SuppliersSubScreen.PAY_SUPPLIER
                            }
                        )
                    }
                }
            }
        }
    }

    val billDeletedMsg = tr("Purchase bill deleted", "खरीद बिल हटाया गया")
    val paymentUpdatedMsg = tr("Payment updated", "भुगतान अपडेट किया गया")
    val paymentDeletedMsg = tr("Payment deleted", "भुगतान हटाया गया")

    // Invoice Details Dialog (supports sharing & deleting with §10 sold-stock warning)
    selectedInvoiceForDetails?.let { invoice ->
        PurchaseInvoiceDetailsDialog(
            invoice = invoice,
            products = products,
            onDeleteInvoice = { allowSoldOverride ->
                scope.launch {
                    try {
                        repository.softDeletePurchaseInvoice(
                            invoiceId = invoice.id,
                            allowSoldStockOverride = allowSoldOverride
                        )
                        selectedInvoiceForDetails = null
                        Toast.makeText(context, billDeletedMsg, Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, e.message ?: "Could not delete bill", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDismiss = { selectedInvoiceForDetails = null }
        )
    }

    // Payment Edit / Delete Sheet (§8: editing or deleting updates balance, due dates and Cashbook)
    selectedPaymentForEdit?.let { payment ->
        EditSupplierPaymentSheet(
            payment = payment,
            onSave = { newAmt, newMode, newNote, newDate ->
                scope.launch {
                    try {
                        repository.updateSupplierPayment(
                            paymentId = payment.id,
                            amount = newAmt,
                            paymentMode = newMode,
                            note = newNote,
                            dateMillis = newDate
                        )
                        selectedPaymentForEdit = null
                        Toast.makeText(context, paymentUpdatedMsg, Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, e.message ?: "Could not update payment", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDelete = {
                scope.launch {
                    try {
                        repository.softDeleteSupplierPayment(payment.id)
                        selectedPaymentForEdit = null
                        Toast.makeText(context, paymentDeletedMsg, Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, e.message ?: "Could not delete payment", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onOpenKhata = {
                val targetName = payment.wholesalerName
                selectedPaymentForEdit = null
                selectedSupplierNameForKhata = targetName
                currentSubScreen = SuppliersSubScreen.SUPPLIER_KHATA
            },
            onDismiss = { selectedPaymentForEdit = null }
        )
    }
}

@Composable
private fun SuppliersHomeTabView(
    supplierSummaries: List<SupplierKhataSummary>,
    invoices: List<PurchaseInvoice>,
    payments: List<SupplierPayment>,
    dueInfoMap: Map<String, SupplierDueInfo>,
    onAddSupplier: () -> Unit,
    onNewPurchaseBill: () -> Unit,
    onPaySupplier: () -> Unit,
    onOpenSupplierKhata: (SupplierKhataSummary) -> Unit
) {
    val nowMillis = remember { System.currentTimeMillis() }
    val thirtyDaysAgo = remember { nowMillis - 30L * SuppliersLogic.DAY_MS }

    val totalOwed = remember(dueInfoMap, supplierSummaries) {
        if (dueInfoMap.isNotEmpty()) {
            dueInfoMap.values.fold(BigDecimal.ZERO) { acc, d -> acc.add(d.amountOwed) }
        } else {
            supplierSummaries.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.balancePayable.max(BigDecimal.ZERO)) }
        }
    }
    val suppliersToPayCount = remember(dueInfoMap, supplierSummaries) {
        if (dueInfoMap.isNotEmpty()) {
            dueInfoMap.values.count { it.amountOwed > BigDecimal.ZERO }
        } else {
            supplierSummaries.count { it.balancePayable > BigDecimal.ZERO }
        }
    }

    val purchases30DaysTotal = remember(invoices, thirtyDaysAgo) {
        invoices.filter { !it.isDeleted && it.date >= thirtyDaysAgo }
            .fold(BigDecimal.ZERO) { acc, inv -> acc.add(inv.totalInvoiceCost) }
    }
    val bills30DaysCount = remember(invoices, thirtyDaysAgo) {
        invoices.count { !it.isDeleted && it.date >= thirtyDaysAgo }
    }

    val paid30DaysTotal = remember(payments, invoices, thirtyDaysAgo) {
        val paySum = payments.filter { !it.isDeleted && it.date >= thirtyDaysAgo }
            .fold(BigDecimal.ZERO) { acc, p -> acc.add(p.amount) }
        val invPaidSum = invoices.filter { !it.isDeleted && it.date >= thirtyDaysAgo }
            .fold(BigDecimal.ZERO) { acc, inv -> acc.add(inv.paidAmount) }
        paySum.add(invPaidSum)
    }
    val payments30DaysCount = remember(payments, invoices, thirtyDaysAgo) {
        val payCnt = payments.count { !it.isDeleted && it.date >= thirtyDaysAgo }
        val invPaidCnt = invoices.count { !it.isDeleted && it.date >= thirtyDaysAgo && it.paidAmount > BigDecimal.ZERO }
        payCnt + invPaidCnt
    }

    val dueSoonList = remember(dueInfoMap) {
        SuppliersLogic.sortDueSoonSuppliers(dueInfoMap.values.toList(), limit = 3)
    }
    val summaryByKey = remember(supplierSummaries) {
        supplierSummaries.associateBy { it.wholesalerName.trim().lowercase(Locale.ROOT) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(KwBg)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // §3: You owe suppliers card (with Empty State when no suppliers yet)
        item(key = "home_owe_card") {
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
                        text = tr("YOU OWE SUPPLIERS", "सप्लायरों को देना है"),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = KwTextSecondary,
                        letterSpacing = 0.7.sp
                    )

                    if (supplierSummaries.isEmpty()) {
                        Text(
                            text = CurrencyUtils.formatInr(BigDecimal.ZERO),
                            style = TextStyle(
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumsFeature
                            ),
                            color = KwText
                        )
                        Text(
                            text = tr("Add your first supplier", "अपना पहला सप्लायर जोड़ें"),
                            fontSize = 14.sp,
                            color = KwTextSecondary
                        )
                        KwPrimaryButton(
                            text = tr("Add supplier", "सप्लायर जोड़ें"),
                            onClick = onAddSupplier,
                            leadingIcon = Icons.Default.Add,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_empty_add_supplier_btn")
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = CurrencyUtils.formatInr(totalOwed),
                                style = TextStyle(
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = if (totalOwed > BigDecimal.ZERO) KwUdhari else KwText
                            )
                            Text(
                                text = SuppliersLogic.formatCountPlural(
                                    suppliersToPayCount,
                                    "supplier to pay",
                                    "suppliers to pay"
                                ),
                                fontSize = 13.5.sp,
                                color = KwTextSecondary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KwPrimaryButton(
                                text = tr("Purchase bill", "खरीद बिल"),
                                onClick = onNewPurchaseBill,
                                leadingIcon = Icons.Default.Add,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_purchase_fab")
                            )
                            KwSecondaryButton(
                                text = tr("Pay supplier", "भुगतान करें"),
                                onClick = onPaySupplier,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pay_supplier_btn")
                            )
                        }
                    }
                }
            }
        }

        // §3: Two boxes — Purchases & Paid (Last 30 days + singular/plural count)
        item(key = "home_30d_boxes") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                    color = KwCard,
                    border = BorderStroke(1.dp, KwBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = tr("Purchases", "खरीद"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwText
                        )
                        Text(
                            text = tr("Last 30 days", "पिछले 30 दिन"),
                            fontSize = 12.sp,
                            color = KwTextSecondary
                        )
                        Text(
                            text = CurrencyUtils.formatInr(purchases30DaysTotal),
                            style = TextStyle(
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumsFeature
                            ),
                            color = KwText
                        )
                        Text(
                            text = SuppliersLogic.formatCountPlural(bills30DaysCount, "bill", "bills"),
                            fontSize = 12.5.sp,
                            color = KwTextSecondary
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                    color = KwCard,
                    border = BorderStroke(1.dp, KwBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = tr("Paid", "भुगतान"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KwText
                        )
                        Text(
                            text = tr("Last 30 days", "पिछले 30 दिन"),
                            fontSize = 12.sp,
                            color = KwTextSecondary
                        )
                        Text(
                            text = CurrencyUtils.formatInr(paid30DaysTotal),
                            style = TextStyle(
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumsFeature
                            ),
                            color = KwClear
                        )
                        Text(
                            text = SuppliersLogic.formatCountPlural(payments30DaysCount, "payment", "payments"),
                            fontSize = 12.5.sp,
                            color = KwTextSecondary
                        )
                    }
                }
            }
        }

        // §3: Due soon card (up to 3 suppliers, overdue first in ruby with "Overdue"; hidden when nothing is owed)
        if (dueSoonList.isNotEmpty()) {
            item(key = "home_due_soon_card") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tr("Due soon", "जल्द देय"),
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = KwText,
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(KwTokens.RADIUS_CARD_DP.dp),
                        color = KwCard,
                        border = BorderStroke(1.dp, KwBorder)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            dueSoonList.forEachIndexed { idx, dueInfo ->
                                val key = dueInfo.wholesalerName.trim().lowercase(Locale.ROOT)
                                val summary = summaryByKey[key]
                                    ?: SupplierKhataSummary(
                                        wholesalerName = dueInfo.wholesalerName,
                                        balancePayable = dueInfo.balanceSigned
                                    )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = KwTokens.LIST_ROW_MIN_HEIGHT_DP.dp)
                                        .clickable { onOpenSupplierKhata(summary) }
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                        .testTag("due_soon_row_${dueInfo.wholesalerName}"),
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
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(KwRaised)
                                                .border(1.dp, KwBorder, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = supplierInitials(dueInfo.wholesalerName),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = KwGoldText
                                            )
                                        }

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = dueInfo.wholesalerName,
                                                fontSize = 15.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                lineHeight = 21.sp,
                                                color = KwText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = dueInfo.dueStatusLabel,
                                                fontSize = 13.sp,
                                                fontWeight = if (dueInfo.isOverdue) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (dueInfo.isOverdue) KwOverdue else KwTextSecondary
                                            )
                                        }
                                    }

                                    Text(
                                        text = CurrencyUtils.formatInr(dueInfo.amountOwed),
                                        style = TextStyle(
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = TabularNumsFeature,
                                            textAlign = TextAlign.End
                                        ),
                                        color = if (dueInfo.isOverdue) KwOverdue else KwUdhari
                                    )
                                }

                                if (idx < dueSoonList.lastIndex) {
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
    }
}
