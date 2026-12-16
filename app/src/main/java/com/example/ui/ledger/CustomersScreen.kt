package com.example.ui.ledger

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.CattleFeedRepository
import com.example.model.Customer
import com.example.model.Permission
import com.example.model.User
import com.example.model.can
import com.example.ui.components.KwPrimaryButton
import com.example.ui.components.KwSecondaryButton
import com.example.ui.theme.KwBg
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwBorderStrong
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwFilterActiveBg
import com.example.ui.theme.KwFilterActiveBorder
import com.example.ui.theme.KwFocusRing
import com.example.ui.theme.KwGoldText
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwSelected
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextMuted
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwTokens
import com.example.ui.theme.TabularNumsFeature
import com.example.ui.theme.forBilingualText
import com.example.util.tr
import kotlinx.coroutines.launch

/**
 * Settings -> Contacts: Plain customer directory (phone Contacts style).
 * - Only name, "S/o father", and village on each row (no udhari hero card, amounts, or status pills;
 *   money & collections live in the Ledger tab).
 * - Search covers name, father's name, village, and phone numbers.
 * - Horizontally scrolling village chips ("All · N", "Gohra · 5", ...) + Sort button ("A–Z").
 * - Flat rows grouped under wheat-gold letter headers with an interactive A–Z rail on the right
 *   (shown only for Name A–Z and Name Z–A sorts).
 * - Import stays in the header; Add customer stays as the single green bottom button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(
    repository: CattleFeedRepository,
    currentUser: User?,
    onCustomerClick: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val allCustomers by repository.allCustomers.collectAsState(initial = emptyList())
    val allSales by repository.allSales.collectAsState(initial = emptyList())

    val canAddCustomer = can(currentUser?.role, Permission.ADD_CUSTOMER)

    val activeCustomers = remember(allCustomers) { allCustomers.filter { !it.isDeleted } }

    var showAddCustomerDialog by remember { mutableStateOf(false) }
    var showImportCustomersFlow by remember { mutableStateOf(false) }

    if (showAddCustomerDialog) {
        AddOrEditCustomerScreen(
            existingCustomer = null,
            currentUserId = currentUser?.id.orEmpty(),
            currentUserRole = currentUser?.role,
            onCancel = { showAddCustomerDialog = false },
            onSaveCustomer = { newCust ->
                scope.launch {
                    try {
                        repository.saveCustomer(newCust, actorRole = currentUser?.role)
                        showAddCustomerDialog = false
                    } catch (e: Exception) {
                        android.widget.Toast.makeText(
                            context,
                            e.localizedMessage ?: "Failed to save customer",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        )
        return
    }

    if (showImportCustomersFlow) {
        ImportCustomersFlowScreen(
            existingCustomers = activeCustomers,
            currentUserId = currentUser?.id.orEmpty(),
            onClose = { showImportCustomersFlow = false },
            onImportCustomersBatch = { batch ->
                scope.launch {
                    batch.forEach { c ->
                        try {
                            repository.saveCustomer(c, actorRole = currentUser?.role)
                        } catch (_: Exception) {
                        }
                    }
                }
            }
        )
        return
    }

    BackHandler { onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KwBg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ================================================================
            // 1. HEADER: Back | "Contacts" + count | "Import"
            // ================================================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = KwTokens.SCREEN_PADDING_DP.dp,
                        end = KwTokens.SCREEN_PADDING_DP.dp,
                        top = 14.dp,
                        bottom = 10.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onBack,
                    modifier = Modifier
                        .size(KwTokens.MIN_TAP_AREA_DP.dp)
                        .testTag("customers_back_btn"),
                    shape = RoundedCornerShape(13.dp),
                    color = KwCard,
                    border = BorderStroke(1.dp, KwBorder),
                    shadowElevation = 0.dp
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
                        text = tr("Contacts", "संपर्क"),
                        style = TextStyle(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 28.sp
                        ).forBilingualText(tr("Contacts", "संपर्क")),
                        color = KwText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val countText = if (activeCustomers.size == 1) {
                        tr("1 customer", "1 ग्राहक")
                    } else {
                        "${activeCustomers.size} ${tr("customers", "ग्राहक")}"
                    }
                    Text(
                        text = countText,
                        style = TextStyle(
                            fontSize = 13.sp,
                            fontFeatureSettings = TabularNumsFeature
                        ),
                        color = KwTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (canAddCustomer) {
                    Surface(
                        onClick = { showImportCustomersFlow = true },
                        shape = RoundedCornerShape(13.dp),
                        color = KwCard,
                        border = BorderStroke(1.dp, KwBorder),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .defaultMinSize(minHeight = KwTokens.MIN_TAP_AREA_DP.dp)
                            .testTag("customers_import_btn")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = tr("Import", "इम्पोर्ट"),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = KwPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // ================================================================
            // 2-4. SHARED DIRECTORY CONTENT (Search, Village chips, Sort, List + A-Z Rail)
            // ================================================================
            ContactsDirectoryContent(
                allCustomers = allCustomers,
                allSales = allSales,
                canAddCustomer = canAddCustomer,
                onCustomerClick = onCustomerClick,
                onImportCustomers = { showImportCustomersFlow = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            // ================================================================
            // 5. SINGLE PINNED GREEN PRIMARY BUTTON ("+ Add customer")
            // ================================================================
            if (canAddCustomer) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(KwBg)
                        .navigationBarsPadding()
                        .padding(
                            horizontal = KwTokens.SCREEN_PADDING_DP.dp,
                            vertical = 12.dp
                        )
                ) {
                    KwPrimaryButton(
                        text = tr("Add customer", "ग्राहक जोड़ें"),
                        leadingIcon = Icons.Default.Add,
                        onClick = { showAddCustomerDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customers_add_fab")
                    )
                }
            }
        }
    }
}

/**
 * Shared Contacts Directory layout (Search + Village Chips + Sort + Grouped A-Z List + Details Icon),
 * reused by both Settings -> Contacts and Ledger -> Customers tab.
 */
@Composable
internal fun ContactsDirectoryContent(
    allCustomers: List<Customer>,
    allSales: List<com.example.model.SaleEntry>,
    canAddCustomer: Boolean,
    onCustomerClick: (String) -> Unit,
    onImportCustomers: () -> Unit,
    modifier: Modifier = Modifier,
    searchTestTag: String = "contacts_search_input",
    listTestTag: String = "contacts_directory_list",
    listBottomPadding: Dp = 16.dp,
    alphaRailBottomPadding: Dp = 6.dp,
    onFabExpandedChange: (Boolean) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val activeCustomers = remember(allCustomers) { allCustomers.filter { !it.isDeleted } }
    val lastBilledMap = remember(allSales) { buildCustomerLastBilledMap(allSales) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedVillageKey by remember { mutableStateOf<String?>(null) }
    var sortOption by remember { mutableStateOf(ContactsSortOption.NAME_AZ) }
    var showSortSheet by remember { mutableStateOf(false) }

    val villageChips = remember(activeCustomers) { buildContactsVillageChips(activeCustomers) }

    LaunchedEffect(villageChips, selectedVillageKey) {
        if (selectedVillageKey != null && villageChips.none { it.key == selectedVillageKey }) {
            selectedVillageKey = null
        }
    }

    val filteredCustomers = remember(activeCustomers, searchQuery, selectedVillageKey) {
        filterContactsDirectory(
            customers = activeCustomers,
            query = searchQuery,
            selectedVillageKey = selectedVillageKey
        )
    }

    val sections = remember(filteredCustomers, sortOption, lastBilledMap) {
        buildContactsSections(
            filteredCustomers = filteredCustomers,
            sortOption = sortOption,
            lastBilledByCustomerId = lastBilledMap
        )
    }

    val (letterToFlatIndex, flatIndexToLetter) = remember(sections) {
        val l2i = LinkedHashMap<String, Int>()
        val i2l = HashMap<Int, String>()
        var cursor = 0
        sections.forEach { sec ->
            if (sec.headerTitle != null) {
                l2i[sec.headerTitle] = cursor
                i2l[cursor] = sec.headerTitle
                cursor += 1
            }
            sec.customers.forEach { _ ->
                if (sec.headerTitle != null) {
                    i2l[cursor] = sec.headerTitle
                }
                cursor += 1
            }
        }
        l2i to i2l
    }

    val listState = rememberLazyListState()
    val showsAlphaRail = sortOption.showsAlphaRail && filteredCustomers.isNotEmpty()

    val isFabExpanded by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 40
        }
    }
    LaunchedEffect(isFabExpanded) {
        onFabExpandedChange(isFabExpanded)
    }

    val currentVisibleLetter by remember(flatIndexToLetter, sections) {
        derivedStateOf {
            flatIndexToLetter[listState.firstVisibleItemIndex]
                ?: sections.firstOrNull()?.headerTitle
        }
    }

    val railLetters = remember(letterToFlatIndex) {
        val base = ContactsAlphabetRailLetters.toMutableList()
        if (letterToFlatIndex.containsKey("#")) base.add("#")
        base
    }

    Column(modifier = modifier) {
        // SEARCH BAR (name, father, village, phone)
        ContactsSearchField(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            testTag = searchTestTag,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // VILLAGE CHIPS (scrolling horizontally) + SORT BUTTON ("A–Z")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(villageChips, key = { it.key ?: "__ALL__" }) { chip ->
                    val selected = selectedVillageKey == chip.key
                    val chipText = if (chip.key == null) {
                        "${tr("All", "सभी")} · ${chip.count}"
                    } else {
                        "${com.example.ui.components.normalizeDisplayName(chip.label)} · ${chip.count}"
                    }
                    Surface(
                        onClick = { selectedVillageKey = chip.key },
                        shape = RoundedCornerShape(50),
                        color = if (selected) KwFilterActiveBg else KwRaised,
                        border = BorderStroke(
                            1.dp,
                            if (selected) KwFilterActiveBorder else KwBorder
                        ),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .height(KwTokens.CHIP_VISUAL_HEIGHT_DP.dp)
                            .testTag("contacts_village_chip_${chip.key ?: "all"}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = chipText,
                                style = TextStyle(
                                    fontSize = 13.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontFeatureSettings = TabularNumsFeature
                                ),
                                color = if (selected) KwPrimary else KwTextSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Surface(
                onClick = { showSortSheet = true },
                shape = RoundedCornerShape(50),
                color = KwRaised,
                border = BorderStroke(1.dp, KwBorder),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .height(KwTokens.CHIP_VISUAL_HEIGHT_DP.dp)
                    .testTag("contacts_sort_btn")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 13.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapVert,
                        contentDescription = tr("Sort contacts", "संपर्क क्रमबद्ध करें"),
                        tint = KwTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = sortOption.chipLabel,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // FLAT GROUPED CONTACTS LIST + RIGHT A–Z INDEX RAIL
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (activeCustomers.isEmpty()) {
                ContactsEmptyState(
                    title = tr("No contacts yet", "अभी कोई संपर्क नहीं है"),
                    subtitle = tr(
                        "Add your first customer or import from your phone contacts.",
                        "पहला ग्राहक जोड़ें या अपने फ़ोन कॉन्टैक्ट्स से इम्पोर्ट करें।"
                    ),
                    actionLabel = if (canAddCustomer) tr("Import contacts", "संपर्क इम्पोर्ट करें") else null,
                    onAction = if (canAddCustomer) onImportCustomers else null,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else if (filteredCustomers.isEmpty()) {
                ContactsEmptyState(
                    title = tr("No matching contacts", "कोई मिलता-जुलता संपर्क नहीं मिला"),
                    subtitle = tr(
                        "Try a different name, father's name, village, or phone number.",
                        "कोई अन्य नाम, पिता का नाम, गाँव या मोबाइल नंबर खोजें।"
                    ),
                    actionLabel = tr("Clear filters", "फ़िल्टर हटाएं"),
                    onAction = {
                        searchQuery = ""
                        selectedVillageKey = null
                    },
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                val rightContentPad = if (showsAlphaRail) 34.dp else KwTokens.SCREEN_PADDING_DP.dp

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(listTestTag),
                    contentPadding = PaddingValues(top = 4.dp, bottom = listBottomPadding)
                ) {
                    sections.forEach { section ->
                        if (section.headerTitle != null) {
                            item(key = "header_${section.headerKey}") {
                                Text(
                                    text = section.headerTitle,
                                    style = TextStyle(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 20.sp
                                    ),
                                    color = KwGoldText,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = KwTokens.SCREEN_PADDING_DP.dp,
                                            end = rightContentPad,
                                            top = 12.dp,
                                            bottom = 4.dp
                                        )
                                )
                            }
                        }

                        items(
                            items = section.customers,
                            key = { it.id }
                        ) { customer ->
                            val isLastInSection = customer.id == section.customers.lastOrNull()?.id
                            ContactDirectoryRow(
                                customer = customer,
                                rightPaddingDp = rightContentPad.value,
                                showBottomDivider = !isLastInSection,
                                onClick = { onCustomerClick(customer.id) }
                            )
                        }
                    }
                }

                if (showsAlphaRail) {
                    ContactsAlphaIndexRail(
                        letters = railLetters,
                        populatedLetters = letterToFlatIndex.keys,
                        activeLetter = currentVisibleLetter,
                        onSelectLetter = { letter ->
                            val targetIndex = letterToFlatIndex[letter]
                            if (targetIndex != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scope.launch {
                                    listState.scrollToItem(targetIndex)
                                }
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 4.dp, top = 6.dp, bottom = alphaRailBottomPadding)
                    )
                }
            }
        }
    }

    if (showSortSheet) {
        ContactsSortBottomSheet(
            selectedOption = sortOption,
            onSelectOption = { chosen ->
                sortOption = chosen
                showSortSheet = false
                scope.launch {
                    listState.scrollToItem(0)
                }
            },
            onDismiss = { showSortSheet = false }
        )
    }
}

@Composable
private fun ContactsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "contacts_search_input"
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(KwTokens.RADIUS_CONTROL_DP.dp)

    Box(
        modifier = modifier
            .then(
                if (focused) {
                    Modifier
                        .border(3.dp, KwFocusRing, RoundedCornerShape(16.dp))
                        .padding(2.dp)
                } else Modifier
            )
            .height(48.dp)
            .clip(shape)
            .background(KwCard)
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) KwPrimary else KwBorder,
                shape = shape
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = KwTextMuted,
                modifier = Modifier.size(19.dp)
            )
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = tr(
                            "Search name, father, village, phone...",
                            "नाम, पिता, गाँव या मोबाइल खोजें..."
                        ),
                        fontSize = 14.5.sp,
                        color = KwTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = KwText
                    ),
                    cursorBrush = SolidColor(KwPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                        .testTag(testTag)
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = tr("Clear search", "खोज हटाएं"),
                    tint = KwTextMuted,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable { onQueryChange("") }
                )
            }
        }
    }
}

@Composable
private fun ContactDirectoryRow(
    customer: Customer,
    rightPaddingDp: Float,
    showBottomDivider: Boolean,
    onClick: () -> Unit
) {
    val displayName = remember(customer.name) {
        com.example.ui.components.normalizeDisplayName(customer.name)
    }
    val subLine = remember(customer.fatherName, customer.village) {
        formatContactDirectorySubLine(customer)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("contact_row_${customer.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = KwTokens.SCREEN_PADDING_DP.dp,
                    end = rightPaddingDp.dp,
                    top = 11.dp,
                    bottom = 11.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(KwRaised),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = customer.getInitials(),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwGoldText,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Names wrap cleanly instead of truncating ("Yogesh N...")
                Text(
                    text = displayName,
                    style = TextStyle(
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 22.sp
                    ).forBilingualText(displayName),
                    color = KwText,
                    maxLines = 2
                )
                if (subLine.isNotEmpty()) {
                    Text(
                        text = subLine,
                        style = TextStyle(
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp
                        ).forBilingualText(subLine),
                        color = KwTextSecondary,
                        maxLines = 2
                    )
                }
            }

            Surface(
                onClick = onClick,
                shape = CircleShape,
                color = KwRaised,
                border = BorderStroke(1.dp, KwBorder),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("customer_details_icon_${customer.id}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = tr("Customer details", "ग्राहक विवरण"),
                        tint = KwPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        if (showBottomDivider) {
            HorizontalDivider(
                thickness = 1.dp,
                color = KwBorder,
                modifier = Modifier.padding(
                    start = KwTokens.SCREEN_PADDING_DP.dp,
                    end = rightPaddingDp.dp
                )
            )
        }
    }
}

@Composable
private fun ContactsAlphaIndexRail(
    letters: List<String>,
    populatedLetters: Set<String>,
    activeLetter: String?,
    onSelectLetter: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var railHeightPx by remember { mutableStateOf(1) }
    var lastScrubbedLetter by remember { mutableStateOf<String?>(null) }

    fun letterAtOffsetY(y: Float): String? {
        if (letters.isEmpty() || railHeightPx <= 0) return null
        val fraction = (y / railHeightPx.toFloat()).coerceIn(0f, 0.9999f)
        val idx = (fraction * letters.size).toInt().coerceIn(0, letters.lastIndex)
        return letters[idx]
    }

    Column(
        modifier = modifier
            .width(24.dp)
            .fillMaxHeight()
            .onSizeChanged { railHeightPx = it.height.coerceAtLeast(1) }
            .pointerInput(letters, populatedLetters) {
                detectTapGestures { offset ->
                    val chosen = letterAtOffsetY(offset.y)
                    if (chosen != null && chosen in populatedLetters) {
                        onSelectLetter(chosen)
                    }
                }
            }
            .pointerInput(letters, populatedLetters) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        val chosen = letterAtOffsetY(offset.y)
                        if (chosen != null && chosen in populatedLetters) {
                            lastScrubbedLetter = chosen
                            onSelectLetter(chosen)
                        }
                    },
                    onVerticalDrag = { change, _ ->
                        val chosen = letterAtOffsetY(change.position.y)
                        if (chosen != null && chosen in populatedLetters && chosen != lastScrubbedLetter) {
                            lastScrubbedLetter = chosen
                            onSelectLetter(chosen)
                        }
                    },
                    onDragEnd = { lastScrubbedLetter = null },
                    onDragCancel = { lastScrubbedLetter = null }
                )
            }
            .testTag("contacts_alpha_rail"),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        letters.forEach { letter ->
            val hasContacts = letter in populatedLetters
            val isCurrent = letter == activeLetter && hasContacts

            Box(
                modifier = Modifier
                    .size(18.dp)
                    .then(
                        if (isCurrent) {
                            Modifier
                                .clip(CircleShape)
                                .background(KwFilterActiveBg)
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = letter,
                    fontSize = 10.sp,
                    fontWeight = if (hasContacts) FontWeight.Bold else FontWeight.Normal,
                    color = when {
                        isCurrent -> KwPrimary
                        hasContacts -> KwText
                        else -> KwTextMuted.copy(alpha = 0.45f)
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContactsSortBottomSheet(
    selectedOption: ContactsSortOption,
    onSelectOption: (ContactsSortOption) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = KwBg,
        shape = RoundedCornerShape(
            topStart = KwTokens.RADIUS_SHEET_DP.dp,
            topEnd = KwTokens.RADIUS_SHEET_DP.dp
        ),
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(KwBorderStrong)
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = KwTokens.SCREEN_PADDING_DP.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Header: "Sort contacts" + X button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = tr("Sort contacts", "संपर्क क्रमबद्ध करें"),
                    style = TextStyle(
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 27.sp
                    ).forBilingualText(tr("Sort contacts", "संपर्क क्रमबद्ध करें")),
                    color = KwText
                )

                Surface(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(13.dp),
                    color = KwCard,
                    border = BorderStroke(1.dp, KwBorder),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .size(KwTokens.MIN_TAP_AREA_DP.dp)
                        .semantics { contentDescription = "Close sort sheet" }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = KwText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // 6 Sort options
            ContactsSortOption.entries.forEach { option ->
                val isSelected = option == selectedOption
                val labelText = when (option) {
                    ContactsSortOption.NAME_AZ -> tr("Name A–Z", "नाम A–Z")
                    ContactsSortOption.NAME_ZA -> tr("Name Z–A", "नाम Z–A")
                    ContactsSortOption.VILLAGE -> tr("Village", "गाँव")
                    ContactsSortOption.FATHER_NAME -> tr("Father's name", "पिता का नाम")
                    ContactsSortOption.RECENTLY_ADDED -> tr("Recently added", "हाल ही में जोड़े गए")
                    ContactsSortOption.RECENTLY_BILLED -> tr("Recently billed", "हाल ही में बिल किए गए")
                }
                val subText = when (option) {
                    ContactsSortOption.NAME_AZ -> tr("Default", "डिफ़ॉल्ट")
                    ContactsSortOption.VILLAGE -> tr("Grouped by village", "गाँव के अनुसार समूहित")
                    else -> null
                }

                if (isSelected) {
                    Surface(
                        onClick = { onSelectOption(option) },
                        shape = RoundedCornerShape(14.dp),
                        color = KwSelected,
                        border = BorderStroke(1.dp, KwBorderStrong),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .testTag("sort_option_${option.name}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = labelText,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = KwText
                                )
                                if (subText != null) {
                                    Text(
                                        text = subText,
                                        fontSize = 12.5.sp,
                                        color = KwTextSecondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = tr("Selected", "चयनित"),
                                tint = KwPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectOption(option) }
                            .defaultMinSize(minHeight = 52.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("sort_option_${option.name}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = labelText,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KwText
                            )
                            if (subText != null) {
                                Text(
                                    text = subText,
                                    fontSize = 12.5.sp,
                                    color = KwTextSecondary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Quiet note directing money sorting to Ledger tab
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = KwTextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = tr(
                        "To manage udhari or overdue collections, use the Collections tab.",
                        "उधारी या बकाया वसूली के लिए वसूली टैब का उपयोग करें।"
                    ),
                    fontSize = 13.sp,
                    color = KwTextSecondary
                )
            }
        }
    }
}

@Composable
private fun ContactsEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(KwRaised)
                .border(1.dp, KwBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Contacts,
                contentDescription = null,
                tint = KwTextSecondary,
                modifier = Modifier.size(26.dp)
            )
        }
        Text(
            text = title,
            fontSize = 17.5.sp,
            fontWeight = FontWeight.Bold,
            color = KwText,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
            color = KwTextSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(4.dp))
            KwSecondaryButton(
                text = actionLabel,
                onClick = onAction
            )
        }
    }
}
