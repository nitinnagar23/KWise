package com.example.ui.collections

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.CattleFeedRepository
import com.example.model.Customer
import com.example.model.PaymentEntry
import com.example.model.SyncStatus
import com.example.model.User
import com.example.reminder.ReminderScheduler
import com.example.ui.theme.FlatDarkBg
import com.example.ui.theme.FlatDarkBorder
import com.example.ui.theme.FlatDarkCard
import com.example.ui.theme.FlatTextMuted
import com.example.ui.theme.FlatTextPrimary
import com.example.ui.theme.FlatTextSecondary
import com.example.ui.theme.KwGoldLine
import com.example.ui.theme.kw
import com.example.util.CurrencyUtils
import com.example.util.LocalAppLanguage
import com.example.util.ShopAnalytics
import com.example.util.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal enum class CollectionsTab {
    OVERDUE,
    TODAY,
    UPCOMING
}

internal data class CollectionsOverviewMetrics(
    val totalUdhari: BigDecimal,
    val dueAccountsCount: Int,
    val overdueTotal: BigDecimal,
    val overdueCount: Int,
    val receivedTodayTotal: BigDecimal,
    val receivedTodayCount: Int,
    val receivedMonthTotal: BigDecimal,
    val receivedMonthCount: Int
)

internal data class CollectionsBuckets(
    val overdue: List<Customer>,
    val today: List<Customer>,
    val dueLater: List<Customer>,
    val noDate: List<Customer>,
    val overdueTotal: BigDecimal,
    val todayTotal: BigDecimal,
    val dueLaterTotal: BigDecimal,
    val noDateTotal: BigDecimal
) {
    val hasNoDateCustomers: Boolean get() = noDate.isNotEmpty()
}

internal fun partitionCollectionsCustomers(
    customers: List<Customer>,
    startOfToday: Long,
    endOfToday: Long
): CollectionsBuckets {
    val udhariCustomers = customers.filter { !it.isDeleted && it.totalUdhari > BigDecimal.ZERO }

    val overdue = udhariCustomers
        .filter { it.promiseDate != null && it.promiseDate!! < startOfToday }
        .sortedBy { it.promiseDate ?: 0L }

    val today = udhariCustomers
        .filter { it.promiseDate != null && it.promiseDate!! in startOfToday..endOfToday }
        .sortedByDescending { it.totalUdhari }

    // Due later includes ALL future promise dates (not capped at 7 days)
    val dueLater = udhariCustomers
        .filter { it.promiseDate != null && it.promiseDate!! > endOfToday }
        .sortedBy { it.promiseDate ?: Long.MAX_VALUE }

    val noDate = udhariCustomers
        .filter { it.promiseDate == null }
        .sortedByDescending { it.totalUdhari }

    return CollectionsBuckets(
        overdue = overdue,
        today = today,
        dueLater = dueLater,
        noDate = noDate,
        overdueTotal = overdue.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.totalUdhari) },
        todayTotal = today.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.totalUdhari) },
        dueLaterTotal = dueLater.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.totalUdhari) },
        noDateTotal = noDate.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.totalUdhari) }
    )
}

internal fun computeCollectionsOverviewMetrics(
    customers: List<Customer>,
    payments: List<PaymentEntry>,
    nowMillis: Long,
    buckets: CollectionsBuckets
): CollectionsOverviewMetrics {
    val activeCustomers = customers.filter { !it.isDeleted }
    val totalUdhari = activeCustomers
        .filter { it.totalUdhari > BigDecimal.ZERO }
        .fold(BigDecimal.ZERO) { acc, c -> acc.add(c.totalUdhari) }
    val dueAccountsCount = activeCustomers.count { it.totalUdhari > BigDecimal.ZERO }

    val calNow = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val curYear = calNow.get(Calendar.YEAR)
    val curMonth = calNow.get(Calendar.MONTH)
    val curDay = calNow.get(Calendar.DAY_OF_YEAR)

    var todayTotal = BigDecimal.ZERO
    var todayCount = 0
    var monthTotal = BigDecimal.ZERO
    var monthCount = 0

    val cal = Calendar.getInstance()
    payments.forEach { pay ->
        if (pay.isDeleted) return@forEach
        cal.timeInMillis = pay.date
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH)
        val d = cal.get(Calendar.DAY_OF_YEAR)
        if (y == curYear && m == curMonth) {
            monthTotal = monthTotal.add(pay.amount)
            monthCount++
            if (d == curDay) {
                todayTotal = todayTotal.add(pay.amount)
                todayCount++
            }
        }
    }

    return CollectionsOverviewMetrics(
        totalUdhari = totalUdhari,
        dueAccountsCount = dueAccountsCount,
        overdueTotal = buckets.overdueTotal,
        overdueCount = buckets.overdue.size,
        receivedTodayTotal = todayTotal,
        receivedTodayCount = todayCount,
        receivedMonthTotal = monthTotal,
        receivedMonthCount = monthCount
    )
}

internal fun shouldShowRemindAll(
    tab: CollectionsTab,
    buckets: CollectionsBuckets
): Boolean = when (tab) {
    CollectionsTab.OVERDUE -> buckets.overdue.isNotEmpty()
    CollectionsTab.TODAY -> buckets.today.isNotEmpty()
    CollectionsTab.UPCOMING -> buckets.dueLater.isNotEmpty()
}

internal fun formatUdhariSinceLabel(sinceMillis: Long, isHindi: Boolean): String {
    val formattedDate = SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(sinceMillis))
    return if (isHindi) "$formattedDate से उधारी" else "Udhari since $formattedDate"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CollectionsScreen(
    repository: CattleFeedRepository,
    currentUser: User?,
    onBack: () -> Unit,
    onCustomerClick: (String) -> Unit = {},
    onOpenRepayments: () -> Unit = {}
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val isHindi = LocalAppLanguage.current == "hi"

    val customers by repository.allCustomers.collectAsState(initial = emptyList())
    val payments by repository.allPayments.collectAsState(initial = emptyList())
    val sales by repository.allSales.collectAsState(initial = emptyList())
    val settings by repository.settingsFlow.collectAsState(initial = null)

    var selectedTab by remember { mutableStateOf(CollectionsTab.OVERDUE) }
    var metaRefreshTick by remember { mutableIntStateOf(0) }
    var hideUdhariTotals by remember { mutableStateOf(true) }

    var customerForSetPromise by remember { mutableStateOf<Customer?>(null) }
    var customerForCollect by remember { mutableStateOf<Customer?>(null) }
    var remindQueueCustomers by remember { mutableStateOf<List<Customer>?>(null) }
    var showPromiseCustomerPicker by remember { mutableStateOf(false) }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(60_000L)
        }
    }

    val startOfToday = remember(nowMillis / 60_000L) {
        ShopAnalytics.getStartOfTodayMillis(nowMillis)
    }
    val endOfToday = remember(startOfToday) {
        ShopAnalytics.getEndOfDayMillis(startOfToday)
    }

    val promiseMetaMap = remember(customers, metaRefreshTick) {
        customers.associate { c ->
            c.id to CollectionsPromisePrefs.load(context, c.id)
        }
    }

    val buckets = remember(customers, startOfToday, endOfToday) {
        partitionCollectionsCustomers(
            customers = customers,
            startOfToday = startOfToday,
            endOfToday = endOfToday
        )
    }

    val overviewMetrics = remember(customers, payments, nowMillis / 60_000L, buckets) {
        computeCollectionsOverviewMetrics(
            customers = customers,
            payments = payments,
            nowMillis = nowMillis,
            buckets = buckets
        )
    }

    val udhariCustomers = remember(customers) {
        customers.filter { !it.isDeleted && it.totalUdhari > BigDecimal.ZERO }
    }

    // Repayments collected today (for the "Collected today" cards at the bottom of Today tab)
    val todayPayments = remember(payments, startOfToday, endOfToday) {
        payments
            .filter { !it.isDeleted && it.date in startOfToday..endOfToday }
            .sortedByDescending { it.date }
    }
    val customerById = remember(customers) {
        customers.associateBy { it.id }
    }

    val hasAnyPaymentByCustomer = remember(payments) {
        payments.filter { !it.isDeleted }.groupBy { it.customerId }
    }
    val oldestSaleDateByCustomer = remember(sales) {
        sales.filter { !it.isDeleted }
            .groupBy { it.customerId }
            .mapValues { (_, list) -> list.minOfOrNull { it.date } }
    }

    val noPhoneToastMsg = tr("No phone number recorded", "कोई फ़ोन नंबर दर्ज नहीं है")
    val promiseSavedMsg = tr("Promise date saved", "वादा तारीख़ सेव हो गई")
    val paymentCollectedMsg = tr("Payment recorded", "भुगतान दर्ज किया गया")
    val remindAllEmptyMsg = tr("No customers to remind in this tab", "इस टैब में रिमाइंड करने के लिए कोई ग्राहक नहीं है")

    fun dialCustomer(customer: Customer) {
        val primaryPhone = customer.phone.ifBlank {
            customer.getTaggedPhones().firstOrNull()?.number ?: ""
        }
        if (primaryPhone.isNotBlank()) {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$primaryPhone"))
            com.example.util.safeStartActivity(context, intent, "No phone app available")
        } else {
            Toast.makeText(context, noPhoneToastMsg, Toast.LENGTH_SHORT).show()
        }
    }

    fun sendWhatsAppReminder(customer: Customer) {
        val extraPrefs = com.example.ui.settings.SettingsExtraPrefsStore(context)
        val isHindiLang = settings?.language == "hi"
        val isOverdue = customer.promiseDate != null && customer.promiseDate!! < startOfToday
        val templateId = if (isOverdue) "overdue_notice" else "due_reminder"
        val amtFormatted = CurrencyUtils.formatInr(customer.totalUdhari)
        val promiseDateFormatted = customer.promiseDate?.let {
            SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(it))
        } ?: if (isHindiLang) "आज" else "today"
        val rendered = com.example.ui.settings.renderReminderMessageFromTemplate(
            extraPrefs = extraPrefs,
            templateId = templateId,
            isHindi = isHindiLang,
            customerName = customer.name,
            amountFormatted = amtFormatted,
            promiseDateFormatted = promiseDateFormatted,
            balanceFormatted = amtFormatted,
            shopName = settings?.shopName?.ifBlank { "KhataWise Store" } ?: "KhataWise Store",
            shopUpi = settings?.shopUpiId.orEmpty()
        )
        val primaryPhone = customer.phone.ifBlank {
            customer.getTaggedPhones().firstOrNull()?.number ?: ""
        }
        com.example.ui.settings.sendRenderedCustomerReminder(
            context = context,
            phone = primaryPhone,
            renderedMessage = rendered,
            channel = extraPrefs.reminderChannel
        )
    }

    fun remindAllInList(list: List<Customer>) {
        if (list.isEmpty()) {
            Toast.makeText(context, remindAllEmptyMsg, Toast.LENGTH_SHORT).show()
            return
        }
        if (list.size == 1) {
            sendWhatsAppReminder(list.first())
        } else {
            remindQueueCustomers = list
        }
    }

    val currentYear = remember(nowMillis / 60_000L) {
        Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.YEAR)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FlatDarkBg)
    ) {
        // 1. Pinned Top Header: Back button + Title/Subtitle + Calendar shortcut
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    onClick = onBack,
                    shape = RoundedCornerShape(13.dp),
                    color = FlatDarkCard,
                    border = BorderStroke(1.dp, FlatDarkBorder),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("collections_back_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("Back", "वापस"),
                            tint = FlatTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column {
                    Text(
                        text = tr("Collections", "वसूली"),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                        color = FlatTextPrimary
                    )
                    Text(
                        text = tr("Promises & reminders", "वादे और रिमाइंडर"),
                        fontSize = 13.sp,
                        color = FlatTextSecondary
                    )
                }
            }

            Surface(
                onClick = {
                    val tabCandidates = when (selectedTab) {
                        CollectionsTab.OVERDUE -> buckets.overdue
                        CollectionsTab.TODAY -> buckets.today
                        CollectionsTab.UPCOMING -> buckets.noDate.ifEmpty { buckets.dueLater }
                    }.ifEmpty { udhariCustomers }
                    when {
                        tabCandidates.isEmpty() -> {
                            Toast.makeText(context, remindAllEmptyMsg, Toast.LENGTH_SHORT).show()
                        }
                        tabCandidates.size == 1 -> {
                            customerForSetPromise = tabCandidates.first()
                        }
                        else -> {
                            showPromiseCustomerPicker = true
                        }
                    }
                },
                shape = RoundedCornerShape(13.dp),
                color = FlatDarkCard,
                border = BorderStroke(1.dp, FlatDarkBorder),
                modifier = Modifier
                    .size(44.dp)
                    .testTag("collections_calendar_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = tr("Set promise date", "वादा तारीख़ सेट करें"),
                        tint = FlatTextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // 2. Unified scrollable list: compact 4-metric overview card scrolls away, 3-tab bar sticks cleanly
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Summary Card (scrolls away naturally)
            item(key = "collections_overview_summary") {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
                    CollectionsOverviewSummaryCard(
                        metrics = overviewMetrics,
                        masked = hideUdhariTotals,
                        onToggleMask = { hideUdhariTotals = !hideUdhariTotals },
                        onOpenRepayments = onOpenRepayments
                    )
                }
            }

            // Sticky 3-Tab Bar: Overdue | Today | Upcoming (with amber dot when any customer has no date)
            stickyHeader(key = "collections_tab_bar") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(FlatDarkBg)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        CollectionsTabItem(
                            label = tr("Overdue", "बकाया"),
                            count = buckets.overdue.size,
                            badgeBg = ColCrimsonSoftBg,
                            badgeTextColor = ColCrimson,
                            selected = selectedTab == CollectionsTab.OVERDUE,
                            showAmberDot = false,
                            onClick = { selectedTab = CollectionsTab.OVERDUE },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_overdue")
                        )
                        CollectionsTabItem(
                            label = tr("Today", "आज"),
                            count = buckets.today.size,
                            badgeBg = ColAmberSoftBg,
                            badgeTextColor = ColAmberText,
                            selected = selectedTab == CollectionsTab.TODAY,
                            showAmberDot = false,
                            onClick = { selectedTab = CollectionsTab.TODAY },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_today")
                        )
                        CollectionsTabItem(
                            label = tr("Upcoming", "आगामी"),
                            count = buckets.dueLater.size,
                            badgeBg = ColBlueSoftBg,
                            badgeTextColor = ColBlueBadgeText,
                            selected = selectedTab == CollectionsTab.UPCOMING,
                            showAmberDot = buckets.hasNoDateCustomers,
                            onClick = { selectedTab = CollectionsTab.UPCOMING },
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("tab_upcoming")
                        )
                    }
                    HorizontalDivider(color = FlatDarkBorder)
                }
            }

            // Compact per-tab summary line + conditional Remind all button
            item(key = "tab_summary_${selectedTab.name}") {
                val showRemind = shouldShowRemindAll(selectedTab, buckets)
                val summaryText = when (selectedTab) {
                    CollectionsTab.OVERDUE -> if (buckets.overdue.isEmpty()) {
                        tr("No overdue promises", "कोई बकाया वादा नहीं")
                    } else {
                        "${buckets.overdue.size} ${tr("overdue", "बकाया")} · ${CurrencyUtils.formatInr(buckets.overdueTotal)}"
                    }
                    CollectionsTab.TODAY -> if (buckets.today.isEmpty()) {
                        tr("None due today", "आज कोई देय नहीं")
                    } else {
                        "${buckets.today.size} ${tr("due today", "आज देय")} · ${CurrencyUtils.formatInr(buckets.todayTotal)}"
                    }
                    CollectionsTab.UPCOMING -> if (buckets.dueLater.isEmpty()) {
                        tr("No dated promises", "कोई तय तारीख़ नहीं")
                    } else {
                        "${buckets.dueLater.size} ${tr("due later", "बाद में देय")} · ${CurrencyUtils.formatInr(buckets.dueLaterTotal)}"
                    }
                }
                val accentColor = when (selectedTab) {
                    CollectionsTab.OVERDUE -> if (buckets.overdue.isNotEmpty()) ColCrimson else FlatTextSecondary
                    CollectionsTab.TODAY -> if (buckets.today.isNotEmpty()) ColAmberText else FlatTextSecondary
                    CollectionsTab.UPCOMING -> if (buckets.dueLater.isNotEmpty()) ColBlueBadgeText else FlatTextSecondary
                }
                val remindTargetList = when (selectedTab) {
                    CollectionsTab.OVERDUE -> buckets.overdue
                    CollectionsTab.TODAY -> buckets.today
                    CollectionsTab.UPCOMING -> buckets.dueLater
                }

                TabSummaryLine(
                    summaryText = summaryText,
                    accentColor = accentColor,
                    showRemindAll = showRemind,
                    onRemindAll = { remindAllInList(remindTargetList) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }

            when (selectedTab) {
                CollectionsTab.OVERDUE -> {
                    if (buckets.overdue.isEmpty()) {
                        item(key = "overdue_empty") {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                EmptyCollectionsPlaceholder(
                                    text = tr(
                                        "No overdue collection promises pending.",
                                        "कोई अतिदेय वसूली वादा बाकी नहीं है।"
                                    )
                                )
                            }
                        }
                    } else {
                        val shortDateFmt = SimpleDateFormat("d MMM", Locale.ENGLISH)
                        items(buckets.overdue, key = { "overdue_${it.id}" }) { customer ->
                            val pDate = customer.promiseDate ?: startOfToday
                            val daysLate = ShopAnalytics.calendarDaysBetween(pDate, startOfToday).coerceAtLeast(1)
                            val meta = promiseMetaMap[customer.id] ?: CustomerPromiseMeta()
                            val hadPartialPayment = !hasAnyPaymentByCustomer[customer.id].isNullOrEmpty()
                            val promiseCaption = buildString {
                                append("Promised ${shortDateFmt.format(Date(pDate))}")
                                when {
                                    meta.note.isNotBlank() -> append(" · ${meta.note}")
                                    hadPartialPayment -> append(" · paid part, rest pending")
                                    else -> append(" · no payment yet")
                                }
                            }

                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                CollectionCustomerCard(
                                    customer = customer,
                                    statusPillText = "$daysLate ${if (daysLate == 1) "day late" else "days late"}",
                                    statusPillBg = ColCrimsonSoftBg,
                                    statusPillTextColor = ColCrimson,
                                    promiseCaption = promiseCaption,
                                    middleActionLabel = tr("Remind", "रिमाइंड"),
                                    middleActionOutlinedGreen = false,
                                    onCardClick = { onCustomerClick(customer.id) },
                                    onSetPromiseClick = { customerForSetPromise = customer },
                                    onCallClick = { dialCustomer(customer) },
                                    onMiddleActionClick = { sendWhatsAppReminder(customer) },
                                    onCollectClick = { customerForCollect = customer }
                                )
                            }
                        }
                    }
                }

                CollectionsTab.TODAY -> {
                    if (buckets.today.isEmpty() && todayPayments.isEmpty()) {
                        item(key = "today_empty") {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                com.example.ui.components.AllCaughtUpStateCard()
                            }
                        }
                    } else {
                        items(buckets.today, key = { "today_${it.id}" }) { customer ->
                            val meta = promiseMetaMap[customer.id] ?: CustomerPromiseMeta()
                            val promiseCaption = if (meta.note.isNotBlank()) {
                                "Promised today · ${meta.note}"
                            } else {
                                "Promised today"
                            }

                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                CollectionCustomerCard(
                                    customer = customer,
                                    statusPillText = tr("Due today", "आज देय"),
                                    statusPillBg = ColAmberSoftBg,
                                    statusPillTextColor = ColAmberText,
                                    promiseCaption = promiseCaption,
                                    middleActionLabel = tr("Remind", "रिमाइंड"),
                                    middleActionOutlinedGreen = false,
                                    onCardClick = { onCustomerClick(customer.id) },
                                    onSetPromiseClick = { customerForSetPromise = customer },
                                    onCallClick = { dialCustomer(customer) },
                                    onMiddleActionClick = { sendWhatsAppReminder(customer) },
                                    onCollectClick = { customerForCollect = customer }
                                )
                            }
                        }
                    }

                    if (todayPayments.isNotEmpty()) {
                        items(todayPayments, key = { "collected_${it.id}" }) { payment ->
                            val cust = customerById[payment.customerId]
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                CollectedTodayBannerCard(
                                    payment = payment,
                                    customer = cust
                                )
                            }
                        }
                    }
                }

                CollectionsTab.UPCOMING -> {
                    if (buckets.dueLater.isEmpty() && buckets.noDate.isEmpty()) {
                        item(key = "upcoming_all_empty") {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                EmptyCollectionsPlaceholder(
                                    text = tr(
                                        "No upcoming collection promises scheduled.",
                                        "कोई आगामी वसूली वादा निर्धारित नहीं है।"
                                    )
                                )
                            }
                        }
                    } else {
                        // Section 1: Due later (all future dates)
                        item(key = "upcoming_section_due_later") {
                            UpcomingSectionHeader(
                                title = tr("Due later", "बाद में देय"),
                                trailingText = "${buckets.dueLater.size} · ${CurrencyUtils.formatInr(buckets.dueLaterTotal)}",
                                trailingColor = ColBlueBadgeText,
                                showAmberDot = false,
                                modifier = Modifier
                                    .padding(start = 16.dp, end = 16.dp, top = 2.dp)
                                    .testTag("upcoming_due_later_section_header")
                            )
                        }

                        if (buckets.dueLater.isEmpty()) {
                            item(key = "upcoming_due_later_empty") {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = FlatDarkCard,
                                    border = BorderStroke(1.dp, FlatDarkBorder)
                                ) {
                                    Text(
                                        text = tr(
                                            "No future promise dates scheduled yet.",
                                            "अभी कोई आगामी वादा तारीख़ तय नहीं है।"
                                        ),
                                        fontSize = 13.sp,
                                        color = FlatTextMuted,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                                    )
                                }
                            }
                        } else {
                            val headerDateFmt = SimpleDateFormat("EEE d MMM", Locale.ENGLISH)
                            val headerDateWithYearFmt = SimpleDateFormat("EEE d MMM yyyy", Locale.ENGLISH)
                            val shortDateFmt = SimpleDateFormat("d MMM", Locale.ENGLISH)
                            val shortDateWithYearFmt = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH)
                            val calTemp = Calendar.getInstance()

                            val groupedUpcoming = buckets.dueLater.groupBy { c ->
                                val pDate = c.promiseDate ?: ShopAnalytics.addCalendarDays(startOfToday, 1)
                                ShopAnalytics.calendarDaysBetween(startOfToday, pDate).coerceAtLeast(1)
                            }

                            groupedUpcoming.forEach { (daysAhead, groupCustomers) ->
                                val sampleDate = groupCustomers.first().promiseDate
                                    ?: ShopAnalytics.addCalendarDays(startOfToday, daysAhead)
                                calTemp.timeInMillis = sampleDate
                                val isDifferentYear = calTemp.get(Calendar.YEAR) != currentYear
                                val formattedHeaderDate = (if (isDifferentYear) headerDateWithYearFmt else headerDateFmt)
                                    .format(Date(sampleDate))
                                    .uppercase(Locale.ENGLISH)
                                val sectionHeader = if (daysAhead == 1) {
                                    "TOMORROW · $formattedHeaderDate"
                                } else {
                                    formattedHeaderDate
                                }

                                item(key = "upcoming_date_header_$daysAhead") {
                                    Text(
                                        text = sectionHeader,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FlatTextSecondary,
                                        letterSpacing = 0.6.sp,
                                        modifier = Modifier.padding(start = 18.dp, end = 16.dp, top = 2.dp)
                                    )
                                }

                                items(groupCustomers, key = { "upcoming_${it.id}" }) { customer ->
                                    val meta = promiseMetaMap[customer.id] ?: CustomerPromiseMeta()
                                    val pDate = customer.promiseDate ?: sampleDate
                                    calTemp.timeInMillis = pDate
                                    val dateStr = (if (calTemp.get(Calendar.YEAR) != currentYear) shortDateWithYearFmt else shortDateFmt)
                                        .format(Date(pDate))
                                    val promiseCaption = when {
                                        meta.note.isNotBlank() -> {
                                            if (meta.note.startsWith("Promised", ignoreCase = true)) {
                                                meta.note
                                            } else {
                                                "Promised ${meta.note}"
                                            }
                                        }
                                        daysAhead == 1 -> "Promised for tomorrow"
                                        else -> "Promised for $dateStr"
                                    }

                                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                        CollectionCustomerCard(
                                            customer = customer,
                                            statusPillText = "In $daysAhead ${if (daysAhead == 1) "day" else "days"}",
                                            statusPillBg = ColBlueSoftBg,
                                            statusPillTextColor = ColBlueBadgeText,
                                            promiseCaption = promiseCaption,
                                            middleActionLabel = tr("Remind", "रिमाइंड"),
                                            middleActionOutlinedGreen = false,
                                            onCardClick = { onCustomerClick(customer.id) },
                                            onSetPromiseClick = { customerForSetPromise = customer },
                                            onCallClick = { dialCustomer(customer) },
                                            onMiddleActionClick = { sendWhatsAppReminder(customer) },
                                            onCollectClick = { customerForCollect = customer }
                                        )
                                    }
                                }
                            }
                        }

                        // Section 2: No date set (kept strictly separate from dated total)
                        if (buckets.noDate.isNotEmpty()) {
                            item(key = "upcoming_section_no_date") {
                                UpcomingSectionHeader(
                                    title = tr("No date set", "तारीख़ तय नहीं"),
                                    trailingText = "${buckets.noDate.size} · ${CurrencyUtils.formatInr(buckets.noDateTotal)}",
                                    trailingColor = ColAmberText,
                                    showAmberDot = true,
                                    modifier = Modifier
                                        .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                                        .testTag("upcoming_no_date_section_header")
                                )
                            }

                            items(buckets.noDate, key = { "nodate_${it.id}" }) { customer ->
                                val sinceMillis = oldestSaleDateByCustomer[customer.id] ?: customer.createdAt
                                val caption = formatUdhariSinceLabel(sinceMillis, isHindi)

                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    CollectionCustomerCard(
                                        customer = customer,
                                        statusPillText = tr("No date", "बिना तारीख़"),
                                        statusPillBg = ColAmberSoftBg,
                                        statusPillTextColor = ColAmberText,
                                        promiseCaption = caption,
                                        middleActionLabel = tr("Set date", "तारीख़ सेट करें"),
                                        middleActionOutlinedGreen = true,
                                        onCardClick = { onCustomerClick(customer.id) },
                                        onSetPromiseClick = { customerForSetPromise = customer },
                                        onCallClick = { dialCustomer(customer) },
                                        onMiddleActionClick = { customerForSetPromise = customer },
                                        onCollectClick = { customerForCollect = customer }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Set Promise Date Dialog
    if (customerForSetPromise != null) {
        val target = customerForSetPromise!!
        val existingMeta = promiseMetaMap[target.id] ?: CustomerPromiseMeta()
        val pDate = target.promiseDate
        val statusSubtitle = when {
            pDate == null -> "No date set"
            pDate < startOfToday -> {
                val late = ShopAnalytics.calendarDaysBetween(pDate, startOfToday).coerceAtLeast(1)
                "Overdue $late ${if (late == 1) "day" else "days"}"
            }
            pDate in startOfToday..endOfToday -> "Due today"
            else -> {
                val ahead = ShopAnalytics.calendarDaysBetween(startOfToday, pDate).coerceAtLeast(1)
                "Due in $ahead ${if (ahead == 1) "day" else "days"}"
            }
        }

        SetPromiseDateDialog(
            customer = target,
            existingMeta = existingMeta,
            startOfToday = startOfToday,
            statusSubtitle = statusSubtitle,
            onDismiss = { customerForSetPromise = null },
            onSavePromise = { selectedMillis, promisedAmt, note, whatsappReminder ->
                val updatedCustomer = target.copy(
                    promiseDate = selectedMillis,
                    updatedAt = System.currentTimeMillis(),
                    syncStatus = SyncStatus.PENDING
                )
                scope.launch {
                    try {
                        repository.saveCustomer(updatedCustomer, actorRole = currentUser?.role)
                        CollectionsPromisePrefs.save(
                            context = context,
                            customerId = target.id,
                            meta = CustomerPromiseMeta(
                                promisedAmount = promisedAmt,
                                note = note,
                                whatsappReminder = whatsappReminder
                            )
                        )
                        metaRefreshTick++
                        try {
                            ReminderScheduler.scheduleCustomerReminder(context, updatedCustomer)
                        } catch (_: Throwable) {}
                        Toast.makeText(context, promiseSavedMsg, Toast.LENGTH_SHORT).show()
                        customerForSetPromise = null
                    } catch (e: Throwable) {
                        Toast.makeText(context, e.message ?: "Unable to save promise date", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    // Remind All Queue Dialog
    remindQueueCustomers?.let { queue ->
        var sentIds by remember(queue) { mutableStateOf<Set<String>>(emptySet()) }
        AlertDialog(
            onDismissRequest = { remindQueueCustomers = null },
            containerColor = FlatDarkCard,
            title = {
                Text(
                    text = tr("Send reminders (${sentIds.size}/${queue.size})", "रिमाइंडर भेजें (${sentIds.size}/${queue.size})"),
                    fontWeight = FontWeight.Bold,
                    color = FlatTextPrimary
                )
            },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(300.dp)
                ) {
                    items(queue, key = { it.id }) { cust ->
                        val isSent = sentIds.contains(cust.id)
                        Surface(
                            onClick = {
                                sendWhatsAppReminder(cust)
                                sentIds = sentIds + cust.id
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = FlatDarkBg,
                            border = BorderStroke(1.dp, FlatDarkBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = com.example.ui.components.normalizeDisplayName(cust.name),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = FlatTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = CurrencyUtils.formatInr(cust.totalUdhari),
                                        fontSize = 12.sp,
                                        color = FlatTextSecondary
                                    )
                                }
                                Text(
                                    text = if (isSent) tr("Sent ✓", "भेजा गया ✓") else tr("WhatsApp ›", "व्हाट्सएप ›"),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSent) FlatTextSecondary else ColBrandGreen
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { remindQueueCustomers = null }) {
                    Text(tr("Done", "हो गया"), color = ColBrandGreen, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Calendar Customer Picker Dialog
    if (showPromiseCustomerPicker) {
        val pickerList = when (selectedTab) {
            CollectionsTab.OVERDUE -> buckets.overdue
            CollectionsTab.TODAY -> buckets.today
            CollectionsTab.UPCOMING -> buckets.noDate.ifEmpty { buckets.dueLater }
        }.ifEmpty { udhariCustomers }
        AlertDialog(
            onDismissRequest = { showPromiseCustomerPicker = false },
            containerColor = FlatDarkCard,
            title = {
                Text(
                    text = tr("Select customer for promise date", "वादा तारीख़ के लिए ग्राहक चुनें"),
                    fontWeight = FontWeight.Bold,
                    color = FlatTextPrimary
                )
            },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(300.dp)
                ) {
                    items(pickerList, key = { it.id }) { cust ->
                        Surface(
                            onClick = {
                                showPromiseCustomerPicker = false
                                customerForSetPromise = cust
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = FlatDarkBg,
                            border = BorderStroke(1.dp, FlatDarkBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = com.example.ui.components.normalizeDisplayName(cust.name),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = FlatTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (cust.village.isNotBlank()) {
                                        Text(
                                            text = com.example.ui.components.normalizeDisplayName(cust.village),
                                            fontSize = 12.sp,
                                            color = FlatTextSecondary
                                        )
                                    }
                                }
                                Text(
                                    text = CurrencyUtils.formatInr(cust.totalUdhari),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ColBrandGreen
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPromiseCustomerPicker = false }) {
                    Text(tr("Cancel", "रद्द करें"), color = FlatTextSecondary)
                }
            }
        )
    }

    // Collect Payment Dialog
    if (customerForCollect != null) {
        val target = customerForCollect!!
        val savedUpiAccounts = remember(settings?.upiAccountsJson, settings?.shopUpiId, settings?.shopName) {
            com.example.upi.UpiQrLogic.resolveEffectiveAccounts(
                upiAccountsJson = settings?.upiAccountsJson,
                legacyShopUpiId = settings?.shopUpiId,
                shopName = settings?.shopName
            )
        }
        CollectPaymentDialog(
            customer = target,
            savedUpiAccounts = savedUpiAccounts,
            defaultPayeeNameHint = settings?.shopName?.ifBlank { "KhataWise Store" } ?: "KhataWise Store",
            onSaveUpiAccounts = { updatedAccounts ->
                scope.launch {
                    repository.saveUpiAccounts(updatedAccounts)
                }
            },
            onDismiss = { customerForCollect = null },
            onConfirmCollect = { amount, note, customDateMillis ->
                scope.launch {
                    try {
                        repository.recordPayment(
                            customerId = target.id,
                            amount = amount,
                            note = note,
                            collectedByUserId = currentUser?.id ?: "",
                            actorRole = currentUser?.role,
                            customDateMillis = customDateMillis
                        )
                        Toast.makeText(context, paymentCollectedMsg, Toast.LENGTH_SHORT).show()
                    } catch (_: Throwable) {}
                    customerForCollect = null
                }
            }
        )
    }
}

@Composable
private fun CollectionsOverviewSummaryCard(
    metrics: CollectionsOverviewMetrics,
    masked: Boolean,
    onToggleMask: () -> Unit,
    onOpenRepayments: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("collections_overview_card"),
        shape = RoundedCornerShape(16.dp),
        color = FlatDarkCard,
        border = BorderStroke(1.dp, FlatDarkBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Subtle wheat-gold top accent hairline
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, KwGoldLine, KwGoldLine, Color.Transparent)
                        )
                    )
            )

            // Row 1: Total udhari | Overdue (tap toggles mask visibility)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleMask() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("collections_overview_udhari_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = tr("Total udhari", "कुल उधारी"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FlatTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = if (masked) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                            contentDescription = if (masked) {
                                tr("Show totals", "राशि दिखाएं")
                            } else {
                                tr("Hide totals", "राशि छिपाएं")
                            },
                            tint = FlatTextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = if (masked) "₹ ••••" else CurrencyUtils.formatInr(metrics.totalUdhari),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FlatTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("collections_overview_total_udhari")
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 10.dp)
                        .width(1.dp)
                        .height(34.dp)
                        .background(FlatDarkBorder)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = tr("Overdue", "बकाया"),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FlatTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (masked) "₹ ••••" else CurrencyUtils.formatInr(metrics.overdueTotal),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (metrics.overdueTotal > BigDecimal.ZERO) ColCrimson else FlatTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("collections_overview_overdue")
                    )
                }
            }

            HorizontalDivider(
                color = FlatDarkBorder,
                modifier = Modifier.padding(horizontal = 14.dp)
            )

            // Row 2: Received today | Received this month (tapping either opens Ledger -> Repayments)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenRepayments() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("collections_received_today_btn"),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = tr("Received today", "आज प्राप्त"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FlatTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = FlatTextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = CurrencyUtils.formatInr(metrics.receivedTodayTotal),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = ColBrandGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(30.dp)
                        .background(FlatDarkBorder)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenRepayments() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("collections_received_month_btn"),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = tr("Received this month", "इस महीने प्राप्त"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FlatTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = FlatTextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = CurrencyUtils.formatInr(metrics.receivedMonthTotal),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = ColBrandGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CollectionsTabItem(
    label: String,
    count: Int,
    badgeBg: Color,
    badgeTextColor: Color,
    selected: Boolean,
    showAmberDot: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable { onClick() }
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) ColBrandGreen else FlatTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeBg
            ) {
                Text(
                    text = count.toString(),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeTextColor,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
            if (showAmberDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(ColAmber)
                        .testTag("upcoming_no_date_dot")
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(if (selected) ColBrandGreen else Color.Transparent)
        )
    }
}

@Composable
private fun TabSummaryLine(
    summaryText: String,
    accentColor: Color,
    showRemindAll: Boolean,
    onRemindAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("collections_tab_summary_line"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = summaryText,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 4.dp)
        )

        if (showRemindAll) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                onClick = onRemindAll,
                shape = RoundedCornerShape(50),
                color = FlatDarkCard,
                border = BorderStroke(1.dp, ColBrandGreen),
                modifier = Modifier.testTag("remind_all_btn")
            ) {
                Text(
                    text = tr("Remind all", "सभी को याद दिलाएं"),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = ColBrandGreen,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun UpcomingSectionHeader(
    title: String,
    trailingText: String,
    trailingColor: Color,
    showAmberDot: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showAmberDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(ColAmber)
                )
            }
            Text(
                text = title.uppercase(Locale.ENGLISH),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = FlatTextSecondary
            )
        }
        Text(
            text = trailingText,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = trailingColor
        )
    }
}

@Composable
private fun CollectionCustomerCard(
    customer: Customer,
    statusPillText: String,
    statusPillBg: Color,
    statusPillTextColor: Color,
    promiseCaption: String,
    middleActionLabel: String,
    middleActionOutlinedGreen: Boolean,
    onCardClick: () -> Unit,
    onSetPromiseClick: () -> Unit,
    onCallClick: () -> Unit,
    onMiddleActionClick: () -> Unit,
    onCollectClick: () -> Unit
) {
    val displayName = remember(customer.name) {
        com.example.ui.components.normalizeDisplayName(customer.name)
    }
    val isDarkTheme = MaterialTheme.colorScheme.background.red < 0.5f
    val (avatarBg, avatarFg) = remember(displayName, isDarkTheme) {
        com.example.ui.components.customerAvatarColors(displayName, isDarkTheme)
    }
    val primaryPhone = remember(customer) {
        customer.phone.ifBlank {
            customer.getTaggedPhones().firstOrNull()?.number ?: ""
        }
    }
    val villageAndPhone = remember(customer.village, primaryPhone) {
        val cleanVillage = com.example.ui.components.normalizeDisplayName(customer.village)
        buildString {
            if (cleanVillage.isNotBlank()) {
                append(cleanVillage)
                if (primaryPhone.isNotBlank()) append(" · ")
            }
            append(primaryPhone)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCardClick() }
            .testTag("collection_customer_card_${customer.id}"),
        shape = RoundedCornerShape(18.dp),
        color = FlatDarkCard,
        border = BorderStroke(1.dp, FlatDarkBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Avatar + Name/Sub | UNMASKED Amount + Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(avatarBg)
                            .border(1.dp, avatarFg.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = computeCustomerInitials(displayName),
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = avatarFg
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = displayName,
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (villageAndPhone.isNotBlank()) {
                            Text(
                                text = villageAndPhone,
                                fontSize = 13.sp,
                                color = FlatTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = CurrencyUtils.formatInr(customer.totalUdhari),
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = ColCrimson,
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        modifier = Modifier.testTag("collection_customer_amount_${customer.id}")
                    )

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = statusPillBg,
                        modifier = Modifier.clickable { onSetPromiseClick() }
                    ) {
                        Text(
                            text = statusPillText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusPillTextColor,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Middle Promise Caption (tapping also opens Set promise date dialog)
            Text(
                text = promiseCaption,
                fontSize = 13.5.sp,
                color = FlatTextSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSetPromiseClick() }
            )

            // Bottom 3 Action Buttons Row: Call | Remind (or Set date) | Collect
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 1. Call Button
                Surface(
                    onClick = onCallClick,
                    shape = RoundedCornerShape(12.dp),
                    color = ColSoftGrayBtn,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("collection_call_btn_${customer.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Call,
                            contentDescription = null,
                            tint = FlatTextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tr("Call", "कॉल"),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextPrimary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 2. Middle Button: "Remind" or "Set date"
                if (middleActionOutlinedGreen) {
                    Surface(
                        onClick = onMiddleActionClick,
                        shape = RoundedCornerShape(12.dp),
                        color = FlatDarkCard,
                        border = BorderStroke(1.5.dp, ColBrandGreen),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .testTag("collection_set_date_btn_${customer.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = null,
                                tint = ColBrandGreen,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = middleActionLabel,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = ColBrandGreen,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = onMiddleActionClick,
                        shape = RoundedCornerShape(12.dp),
                        color = ColSoftGrayBtn,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .testTag("collection_remind_btn_${customer.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = null,
                                tint = FlatTextPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = middleActionLabel,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = FlatTextPrimary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 3. Collect Button
                Button(
                    onClick = onCollectClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ColBrandGreen,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("collection_collect_btn_${customer.id}")
                ) {
                    Text(
                        text = tr("Collect", "वसूलें"),
                        fontSize = 13.5.sp,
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
private fun CollectedTodayBannerCard(
    payment: PaymentEntry,
    customer: Customer?
) {
    val timeFormatter = remember { SimpleDateFormat("h:mm a", Locale.ENGLISH) }
    val custName = customer?.name?.let { com.example.ui.components.normalizeDisplayName(it) } ?: "Customer"
    val paidStatusLabel = if (customer != null && customer.totalUdhari <= BigDecimal.ZERO) {
        "$custName paid in full · ${timeFormatter.format(Date(payment.date))}"
    } else {
        "$custName paid ${CurrencyUtils.formatInr(payment.amount)} · ${timeFormatter.format(Date(payment.date))}"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("collected_today_card_${payment.id}"),
        shape = RoundedCornerShape(16.dp),
        color = ColMintBg,
        border = BorderStroke(1.dp, ColMintBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = tr("Collected today", "आज वसूला गया"),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = ColBrandGreen
                )
                Text(
                    text = paidStatusLabel,
                    fontSize = 13.sp,
                    color = kw(0xFF166534)
                )
            }

            Text(
                text = tr("Done", "पूरा हुआ"),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = ColBrandGreen
            )
        }
    }
}

@Composable
private fun EmptyCollectionsPlaceholder(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = FlatDarkCard,
        border = BorderStroke(1.dp, FlatDarkBorder)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 36.dp, horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontSize = 14.sp,
                color = FlatTextMuted,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
