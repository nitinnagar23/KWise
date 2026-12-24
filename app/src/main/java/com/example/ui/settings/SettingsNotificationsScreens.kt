package com.example.ui.settings

import com.example.ui.theme.kw
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppSettings
import com.example.model.Customer
import com.example.model.Product
import com.example.model.SaleEntry
import com.example.sync.FirestoreSyncState
import com.example.ui.inventory.InventoryItemMeta
import com.example.ui.inventory.InventoryStockStatus
import com.example.ui.inventory.computeStockStatus
import com.example.ui.inventory.formatProductStockShort
import com.example.ui.inventory.isProductLowStock
import com.example.util.CurrencyUtils
import com.example.util.ShopAnalytics
import com.example.util.safeStartActivity
import com.example.util.tr
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class NotificationCategory {
    ALL,
    DUE,
    STOCK,
    SYNC
}

data class ShopNotificationItem(
    val id: String,
    val category: NotificationCategory,
    val isToday: Boolean,
    val title: String,
    val body: String,
    val timeLabel: String,
    val icon: ImageVector,
    val iconTint: Color,
    val iconBg: Color,
    val unreadDotColor: Color,
    val primaryActionLabel: String? = null,
    val onPrimaryAction: (() -> Unit)? = null,
    val secondaryActionLabel: String? = null,
    val onSecondaryAction: (() -> Unit)? = null
)

fun dailyNotificationId(baseId: String, nowMillis: Long = System.currentTimeMillis()): String {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    return "${baseId}_${cal.get(Calendar.YEAR)}_${cal.get(Calendar.DAY_OF_YEAR)}"
}

fun renderReminderMessageFromTemplate(
    extraPrefs: SettingsExtraPrefsStore,
    templateId: String,
    isHindi: Boolean,
    customerName: String,
    amountFormatted: String,
    promiseDateFormatted: String,
    balanceFormatted: String,
    shopName: String,
    shopUpi: String
): String {
    val rawTemplate = extraPrefs.getTemplateBody(templateId, if (isHindi) "hi" else "en")
    val cleanUpi = shopUpi.trim()
    val processedTemplate = if (cleanUpi.isBlank()) {
        rawTemplate
            .replace(
                Regex(
                    """(?:[.\s।]*(?:Pay\s+(?:by|via)\s+UPI|via\s+UPI|UPI\s*से\s*भुगतान\s*करें|UPI\s*आईडी|UPI)\s*:?\s*\{upi\}[.\s।]*)""",
                    RegexOption.IGNORE_CASE
                ),
                ""
            )
            .replace("{upi}", "")
    } else {
        rawTemplate.replace("{upi}", cleanUpi)
    }

    val amtNoSymbol = amountFormatted.trim().removePrefix("₹").trim()
    val balNoSymbol = balanceFormatted.trim().removePrefix("₹").trim()

    return processedTemplate
        .replace("{name}", customerName.trim().ifBlank { if (isHindi) "ग्राहक" else "Customer" })
        .replace("{amount}", amtNoSymbol)
        .replace("{date}", promiseDateFormatted.trim())
        .replace("{balance}", balNoSymbol)
        .replace("{shop}", shopName.trim().ifBlank { "KhataWise Store" })
        .replace(Regex("""\s{2,}"""), " ")
        .trim()
}

fun sendRenderedCustomerReminder(
    context: Context,
    phone: String,
    renderedMessage: String,
    channel: String
) {
    val phoneDigits = phone.filter { it.isDigit() }
    if (channel.equals("SMS", ignoreCase = true)) {
        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phoneDigits")).apply {
            putExtra("sms_body", renderedMessage)
        }
        val launched = safeStartActivity(
            context = context,
            intent = smsIntent,
            fallbackMessage = "No SMS app found on this device"
        )
        if (!launched) {
            Toast.makeText(context, renderedMessage, Toast.LENGTH_LONG).show()
        }
    } else {
        val formattedPhone = if (phoneDigits.length == 10) "91$phoneDigits" else phoneDigits
        val waUri = if (formattedPhone.isNotBlank()) {
            Uri.parse("https://wa.me/$formattedPhone?text=${Uri.encode(renderedMessage)}")
        } else {
            Uri.parse("https://wa.me/?text=${Uri.encode(renderedMessage)}")
        }
        val waIntent = Intent(Intent.ACTION_VIEW, waUri)
        val launched = safeStartActivity(
            context = context,
            intent = waIntent,
            fallbackMessage = "WhatsApp or browser not available"
        )
        if (!launched) {
            Toast.makeText(context, renderedMessage, Toast.LENGTH_LONG).show()
        }
    }
}

fun buildLiveShopNotifications(
    customers: List<Customer>,
    products: List<Product>,
    sales: List<SaleEntry>,
    settings: AppSettings?,
    syncState: FirestoreSyncState,
    extraPrefs: SettingsExtraPrefsStore,
    onSendCustomerReminder: (Customer) -> Unit,
    onNavigateToCollections: () -> Unit,
    onNavigateToInventory: () -> Unit,
    onDismissNotification: (String) -> Unit,
    onBackupNow: () -> Unit,
    context: Context? = null
): List<ShopNotificationItem> {
    val dismissed = extraPrefs.dismissedNotificationIds
    val isHindi = settings?.language == "hi"
    val now = System.currentTimeMillis()
    val startOfToday = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val endOfToday = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis

    val alertTimeLabel = extraPrefs.reminderAlertTime.ifBlank { "10 AM" }
    val todayLabel = if (isHindi) "आज" else "Today"
    val items = mutableListOf<ShopNotificationItem>()

    // 1. Overdue customers (promiseDate < startOfToday and totalUdhari > 0)
    val overdueCustomers = customers.filter {
        !it.isDeleted &&
            it.totalUdhari > BigDecimal.ZERO &&
            it.promiseDate != null &&
            it.promiseDate!! < startOfToday
    }.sortedBy { it.promiseDate }

    overdueCustomers.take(5).forEach { cust ->
        val notifId = dailyNotificationId("overdue_${cust.id}", now)
        if (notifId !in dismissed) {
            val daysOverdue = ShopAnalytics.calendarDaysBetween(cust.promiseDate ?: startOfToday, startOfToday)
                .coerceAtLeast(1)
            val amtFormatted = CurrencyUtils.formatInr(cust.totalUdhari)
            val promiseFormatted = SimpleDateFormat("dd MMM", Locale.getDefault())
                .format(Date(cust.promiseDate ?: now))
            val villageSuffix = if (cust.village.isNotBlank()) " ${cust.village}." else ""
            items.add(
                ShopNotificationItem(
                    id = notifId,
                    category = NotificationCategory.DUE,
                    isToday = true,
                    title = if (isHindi) {
                        "${cust.name} $daysOverdue दिन से ओवरड्यू हैं"
                    } else {
                        "${cust.name} is $daysOverdue days overdue"
                    },
                    body = if (isHindi) {
                        "$amtFormatted का वायदा $promiseFormatted को था।$villageSuffix"
                    } else {
                        "$amtFormatted promised for $promiseFormatted.$villageSuffix"
                    },
                    timeLabel = "$todayLabel · $alertTimeLabel",
                    icon = Icons.Default.AccessTime,
                    iconTint = KwRed,
                    iconBg = KwRedSoft,
                    unreadDotColor = KwGreen,
                    primaryActionLabel = if (isHindi) "रिमाइंडर भेजें" else "Send reminder",
                    onPrimaryAction = { onSendCustomerReminder(cust) },
                    secondaryActionLabel = if (isHindi) "वसूली" else "Collect",
                    onSecondaryAction = onNavigateToCollections
                )
            )
        }
    }

    // 2. Collections due today summary (only customers with an actual promise date on/before today)
    val dueTodayCustomers = customers.filter {
        !it.isDeleted &&
            it.totalUdhari > BigDecimal.ZERO &&
            it.promiseDate != null &&
            it.promiseDate!! <= endOfToday
    }
    if (dueTodayCustomers.isNotEmpty()) {
        val notifId = dailyNotificationId("collections_due_today", now)
        if (notifId !in dismissed) {
            val totalDueAmt = dueTodayCustomers.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.totalUdhari) }
            val namesPreview = dueTodayCustomers.take(3).joinToString(", ") {
                "${it.name} (${CurrencyUtils.formatInr(it.totalUdhari)})"
            }
            items.add(
                ShopNotificationItem(
                    id = notifId,
                    category = NotificationCategory.DUE,
                    isToday = true,
                    title = if (isHindi) {
                        "आज ${dueTodayCustomers.size} वसूली देय · ${CurrencyUtils.formatInr(totalDueAmt)}"
                    } else {
                        "${dueTodayCustomers.size} collections due today · ${CurrencyUtils.formatInr(totalDueAmt)}"
                    },
                    body = namesPreview,
                    timeLabel = "$todayLabel · $alertTimeLabel",
                    icon = Icons.Default.Schedule,
                    iconTint = KwAmber,
                    iconBg = KwAmberSoft,
                    unreadDotColor = KwGreen,
                    primaryActionLabel = if (isHindi) "वसूली देखें" else "View collections",
                    onPrimaryAction = onNavigateToCollections
                )
            )
        }
    }

    // 3. Low / Out of stock items (handles both bagged and loose-only products accurately)
    val reorderSuggestions = try {
        ShopAnalytics.computeReorderSuggestions(products, sales)
    } catch (_: Throwable) {
        emptyList()
    }
    val lowProducts = products.filter { p ->
        !p.isDeleted && if (context != null) {
            isProductLowStock(context, p)
        } else {
            computeStockStatus(p, InventoryItemMeta()) != InventoryStockStatus.IN_STOCK
        }
    }
    lowProducts.take(4).forEach { prod ->
        val notifId = dailyNotificationId("stock_${prod.id}", now)
        if (notifId !in dismissed) {
            val isOut = prod.currentStockKg <= BigDecimal.ZERO
            val stockShort = formatProductStockShort(prod, isHindi)
            val suggestion = reorderSuggestions.find { it.product.id == prod.id }
            items.add(
                ShopNotificationItem(
                    id = notifId,
                    category = NotificationCategory.STOCK,
                    isToday = true,
                    title = if (isOut) {
                        if (isHindi) "${prod.feedName} का स्टॉक खत्म हो गया" else "${prod.feedName} is out of stock"
                    } else {
                        if (isHindi) "${prod.feedName} का स्टॉक कम है" else "${prod.feedName} is running low"
                    },
                    body = if (isOut) {
                        val reorderHint = if (suggestion != null) {
                            if (isHindi) " सुझाया गया ऑर्डर: ${suggestion.suggestedOrderKg.toInt()} किलो।"
                            else " Suggested reorder: ${suggestion.suggestedOrderKg.toInt()} kg."
                        } else ""
                        if (isHindi) "स्टॉक शून्य है।$reorderHint" else "Out of stock.$reorderHint"
                    } else {
                        if (isHindi) {
                            "$stockShort शेष (${prod.currentStockKg.stripTrailingZeros().toPlainString()} किलो)।"
                        } else {
                            "$stockShort left (${prod.currentStockKg.stripTrailingZeros().toPlainString()} kg)."
                        }
                    },
                    timeLabel = todayLabel,
                    icon = Icons.Default.Inventory2,
                    iconTint = if (isOut) KwRed else KwAmber,
                    iconBg = if (isOut) KwRedSoft else KwAmberSoft,
                    unreadDotColor = KwGreen,
                    primaryActionLabel = if (isHindi) "रीऑर्डर सूची" else "Reorder list",
                    onPrimaryAction = onNavigateToInventory,
                    secondaryActionLabel = if (isHindi) "हटाएं" else "Dismiss",
                    onSecondaryAction = { onDismissNotification(notifId) }
                )
            )
        }
    }

    // 4. Backup age reminder
    val lastBackup = extraPrefs.lastDriveBackupMillis
    val backupDaysAgo = if (lastBackup > 0L) {
        ShopAnalytics.calendarDaysBetween(lastBackup, now).coerceAtLeast(0)
    } else {
        -1
    }
    val backupNotifId = dailyNotificationId("drive_backup_reminder", now)
    if ((backupDaysAgo < 0 || backupDaysAgo >= 3) && backupNotifId !in dismissed) {
        val lastBackupDateLabel = if (lastBackup > 0L) {
            SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(lastBackup))
        } else {
            todayLabel
        }
        items.add(
            ShopNotificationItem(
                id = backupNotifId,
                category = NotificationCategory.SYNC,
                isToday = false,
                title = if (lastBackup > 0L) {
                    if (isHindi) "$backupDaysAgo दिनों से कोई बैकअप नहीं हुआ" else "No backup in $backupDaysAgo days"
                } else {
                    if (isHindi) "अभी तक कोई बैकअप नहीं लिया गया" else "No backup taken yet"
                },
                body = if (lastBackup > 0L) {
                    if (isHindi) {
                        "अंतिम बैकअप $lastBackupDateLabel को था। सुरक्षित रहने के लिए अभी बैकअप लें।"
                    } else {
                        "Last backup was $lastBackupDateLabel. Connect to Wi-Fi or back up now."
                    }
                } else {
                    if (isHindi) {
                        "अपने बिल और ग्राहक खाते की सुरक्षित कॉपी सेव करके रखें।"
                    } else {
                        "Keep a safe copy of your bills and customer khata backed up."
                    }
                },
                timeLabel = lastBackupDateLabel,
                icon = Icons.Default.CloudOff,
                iconTint = KwAmber,
                iconBg = KwAmberSoft,
                unreadDotColor = Color.Transparent,
                secondaryActionLabel = if (isHindi) "अभी बैकअप लें" else "Back up now",
                onSecondaryAction = onBackupNow
            )
        )
    }

    // 5. Sync status notification
    val lastSyncTime = settings?.lastSyncTime ?: 0L
    if (lastSyncTime > 0L || syncState is FirestoreSyncState.Success) {
        val totalSyncedRecords = customers.size + products.size + sales.size
        items.add(
            ShopNotificationItem(
                id = "sync_success_info",
                category = NotificationCategory.SYNC,
                isToday = false,
                title = if (isHindi) "$totalSyncedRecords रिकॉर्ड सिंक किए गए" else "Synced $totalSyncedRecords records",
                body = if (isHindi) {
                    "इस फ़ोन के सभी बदलाव क्लाउड में सुरक्षित हैं।"
                } else {
                    "All changes from this phone are safe in the cloud."
                },
                timeLabel = if (lastSyncTime > 0L) {
                    SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(lastSyncTime))
                } else {
                    todayLabel
                },
                icon = Icons.Default.Check,
                iconTint = KwGreenDark,
                iconBg = KwGreenSoft,
                unreadDotColor = Color.Transparent
            )
        )
    }

    return items
}

// ============================================================================
// PAGE 8: NOTIFICATIONS SUB-SCREEN
// ============================================================================
@Composable
fun NotificationsSubScreen(
    customers: List<Customer>,
    products: List<Product>,
    sales: List<SaleEntry>,
    settings: AppSettings?,
    syncState: FirestoreSyncState,
    extraPrefs: SettingsExtraPrefsStore,
    onBack: () -> Unit,
    onOpenRemindersSettings: () -> Unit,
    onNavigateToCollections: () -> Unit,
    onNavigateToInventory: () -> Unit,
    onBackupNow: (onCompleted: (Long) -> Unit) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current

    var selectedCategory by remember { mutableStateOf(NotificationCategory.ALL) }
    var refreshTrigger by remember { mutableStateOf(0) }

    val sendCustomerReminder: (Customer) -> Unit = { cust ->
        val isHindi = settings?.language == "hi"
        val shopName = settings?.shopName?.ifBlank { "KhataWise Store" } ?: "KhataWise Store"
        val upi = settings?.shopUpiId?.trim().orEmpty()
        val promiseDateFormatted = cust.promiseDate?.let {
            SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(it))
        } ?: if (isHindi) "आज" else "today"
        val amtFormatted = CurrencyUtils.formatInr(cust.totalUdhari)
        val rendered = renderReminderMessageFromTemplate(
            extraPrefs = extraPrefs,
            templateId = "overdue_notice",
            isHindi = isHindi,
            customerName = cust.name,
            amountFormatted = amtFormatted,
            promiseDateFormatted = promiseDateFormatted,
            balanceFormatted = amtFormatted,
            shopName = shopName,
            shopUpi = upi
        )
        sendRenderedCustomerReminder(
            context = context,
            phone = cust.phone,
            renderedMessage = rendered,
            channel = extraPrefs.reminderChannel
        )
    }

    val allNotifications = remember(customers, products, sales, settings, syncState, refreshTrigger) {
        buildLiveShopNotifications(
            customers = customers,
            products = products,
            sales = sales,
            settings = settings,
            syncState = syncState,
            extraPrefs = extraPrefs,
            onSendCustomerReminder = sendCustomerReminder,
            onNavigateToCollections = onNavigateToCollections,
            onNavigateToInventory = onNavigateToInventory,
            onDismissNotification = { id ->
                extraPrefs.dismissedNotificationIds = extraPrefs.dismissedNotificationIds + id
                refreshTrigger++
            },
            onBackupNow = {
                onBackupNow { completedAt ->
                    extraPrefs.lastDriveBackupMillis = completedAt
                    refreshTrigger++
                }
            },
            context = context
        )
    }

    val readIds = remember(refreshTrigger) { extraPrefs.readNotificationIds }

    val dueCount = allNotifications.count { it.category == NotificationCategory.DUE }
    val stockCount = allNotifications.count { it.category == NotificationCategory.STOCK }
    val syncCount = allNotifications.count { it.category == NotificationCategory.SYNC }

    val filteredNotifications = remember(allNotifications, selectedCategory) {
        if (selectedCategory == NotificationCategory.ALL) {
            allNotifications
        } else {
            allNotifications.filter { it.category == selectedCategory }
        }
    }

    val todayList = filteredNotifications.filter { it.isToday }
    val earlierList = filteredNotifications.filter { !it.isToday }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KwPageBg)
            .testTag("notifications_subscreen")
    ) {
        SettingsSubScreenHeader(
            title = tr("Notifications", "सूचनाएं"),
            subtitle = tr("Reminders and alerts", "रिमाइंडर और अलर्ट"),
            onBack = onBack,
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = tr("Mark all read", "सभी पढ़े चिह्नित करें"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = KwGreenDark,
                        modifier = Modifier
                            .clickable {
                                extraPrefs.readNotificationIds = allNotifications.map { it.id }.toSet()
                                refreshTrigger++
                            }
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                            .testTag("mark_all_read_btn")
                    )

                    Surface(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenRemindersSettings() }
                            .testTag("open_reminders_settings_btn"),
                        shape = RoundedCornerShape(10.dp),
                        color = KwPageBg
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = tr("Reminders settings", "रिमाइंडर सेटिंग्स"),
                                tint = KwTextPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        )

        // Filter Chips Row: All | Due | Stock | Sync
        Surface(
            color = KwCardBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NotificationFilterTabChip(
                        label = tr("All", "सभी"),
                        count = allNotifications.size,
                        selected = selectedCategory == NotificationCategory.ALL,
                        onClick = { selectedCategory = NotificationCategory.ALL }
                    )
                    NotificationFilterTabChip(
                        label = tr("Due", "बकाया"),
                        count = dueCount,
                        selected = selectedCategory == NotificationCategory.DUE,
                        onClick = { selectedCategory = NotificationCategory.DUE }
                    )
                    NotificationFilterTabChip(
                        label = tr("Stock", "स्टॉक"),
                        count = stockCount,
                        selected = selectedCategory == NotificationCategory.STOCK,
                        onClick = { selectedCategory = NotificationCategory.STOCK }
                    )
                    NotificationFilterTabChip(
                        label = tr("Sync", "सिंक"),
                        count = syncCount,
                        selected = selectedCategory == NotificationCategory.SYNC,
                        onClick = { selectedCategory = NotificationCategory.SYNC }
                    )
                }
                HorizontalDivider(color = KwBorder, thickness = 1.dp)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filteredNotifications.isEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = KwCardBg),
                    border = BorderStroke(1.dp, KwBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            modifier = Modifier.size(54.dp),
                            shape = CircleShape,
                            color = KwGreenSoft
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsNone,
                                    contentDescription = null,
                                    tint = KwGreenDark,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = tr("All caught up!", "सब अपडेटेड है!"),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwTextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = tr(
                                "No pending alerts in this category right now.",
                                "इस श्रेणी में अभी कोई लंबित अलर्ट नहीं है।"
                            ),
                            fontSize = 13.sp,
                            color = KwTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                if (todayList.isNotEmpty()) {
                    FieldSectionLabel(text = tr("TODAY", "आज"))
                    todayList.forEach { item ->
                        NotificationCardRow(
                            item = item,
                            isRead = item.id in readIds
                        )
                    }
                }

                if (earlierList.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    FieldSectionLabel(text = tr("EARLIER", "पहले"))
                    earlierList.forEach { item ->
                        NotificationCardRow(
                            item = item,
                            isRead = item.id in readIds
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationFilterTabChip(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(10.dp),
        color = if (selected) KwNavy else KwPageBg,
        border = BorderStroke(1.dp, if (selected) KwNavy else KwBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else KwTextPrimary
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (selected) Color.White.copy(alpha = 0.2f) else KwCardBg
            ) {
                Text(
                    text = count.toString(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) Color.White else KwTextSecondary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun NotificationCardRow(
    item: ShopNotificationItem,
    isRead: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = KwCardBg),
        border = BorderStroke(1.dp, KwBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(12.dp),
                color = item.iconBg
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = item.iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.title,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = KwTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (!isRead && item.unreadDotColor != Color.Transparent) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(item.unreadDotColor)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = item.body,
                    fontSize = 13.sp,
                    color = KwTextSecondary,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.timeLabel,
                    fontSize = 11.5.sp,
                    color = KwTextMuted
                )

                if (item.primaryActionLabel != null || item.secondaryActionLabel != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.primaryActionLabel != null && item.onPrimaryAction != null) {
                            Button(
                                onClick = item.onPrimaryAction,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = KwGreen),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                    horizontal = 14.dp,
                                    vertical = 6.dp
                                ),
                                modifier = Modifier.defaultMinSize(minHeight = 38.dp)
                            ) {
                                Text(
                                    text = item.primaryActionLabel,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (item.secondaryActionLabel != null && item.onSecondaryAction != null) {
                            OutlinedButton(
                                onClick = item.onSecondaryAction,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, KwBorder),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                    horizontal = 14.dp,
                                    vertical = 6.dp
                                ),
                                modifier = Modifier.defaultMinSize(minHeight = 38.dp)
                            ) {
                                Text(
                                    text = item.secondaryActionLabel,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = KwTextPrimary,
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
    }
}

// ============================================================================
// PAGE 9: REMINDERS (WHATSAPP & SMS) SUB-SCREEN
// ============================================================================
@Composable
fun RemindersSubScreen(
    extraPrefs: SettingsExtraPrefsStore,
    currentLanguageCode: String,
    onBack: () -> Unit,
    onEditTemplate: (MessageTemplateConfig) -> Unit
) {
    BackHandler { onBack() }

    var channel by remember { mutableStateOf(extraPrefs.reminderChannel) }
    var rem1DayBefore by remember { mutableStateOf(extraPrefs.rem1DayBeforePromise) }
    var remOnPromise by remember { mutableStateOf(extraPrefs.remOnPromiseDate) }
    var remOverdue by remember { mutableStateOf(extraPrefs.remWhenOverdue) }
    var remThankYou by remember { mutableStateOf(extraPrefs.remThankYouAfterPayment) }
    var alertTime by remember { mutableStateOf(extraPrefs.reminderAlertTime) }
    var quietHours by remember { mutableStateOf(extraPrefs.reminderQuietHours) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KwPageBg)
            .testTag("reminders_subscreen")
    ) {
        SettingsSubScreenHeader(
            title = tr("Reminders", "रिमाइंडर"),
            subtitle = tr("WhatsApp and SMS", "WhatsApp और SMS"),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Segmented Toggle: WhatsApp | SMS
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = KwCardBg,
                border = BorderStroke(1.dp, KwBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("WhatsApp", "SMS").forEach { option ->
                        val selected = channel == option
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable {
                                    channel = option
                                    extraPrefs.reminderChannel = option
                                },
                            shape = RoundedCornerShape(9.dp),
                            color = if (selected) KwNavy else Color.Transparent
                        ) {
                            Text(
                                text = option,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else KwTextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            // Info Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = kw(0xFFECFDF5),
                border = BorderStroke(1.dp, kw(0xFFA7F3D0))
            ) {
                Text(
                    text = if (channel == "WhatsApp") {
                        tr(
                            "Messages open in your WhatsApp. You tap Send. Nothing goes out without you.",
                            "मैसेज आपके WhatsApp में खुलते हैं। आप स्वयं Send दबाते हैं। आपकी अनुमति के बिना कुछ नहीं जाता।"
                        )
                    } else {
                        tr(
                            "Messages open in your SMS app. You tap Send. Nothing goes out without you.",
                            "मैसेज आपके SMS ऐप में खुलते हैं। आप स्वयं Send दबाते हैं।"
                        )
                    },
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = kw(0xFF065F46),
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }

            // AUTO REMINDERS FOR UDHARI
            Column {
                FieldSectionLabel(text = tr("AUTO REMINDERS FOR UDHARI", "उधारी के लिए ऑटो रिमाइंडर"))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = KwCardBg),
                    border = BorderStroke(1.dp, KwBorder)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ReminderSwitchRow(
                            title = tr("1 day before promise date", "वादे की तारीख से 1 दिन पहले"),
                            subtitle = tr("Reminder is ready for you to send", "भेजने के लिए रिमाइंडर तैयार रहता है"),
                            checked = rem1DayBefore,
                            onCheckedChange = {
                                rem1DayBefore = it
                                extraPrefs.rem1DayBeforePromise = it
                            }
                        )
                        HorizontalDivider(color = KwBorder, modifier = Modifier.padding(horizontal = 14.dp))
                        ReminderSwitchRow(
                            title = tr("On the promise date", "वादे की तारीख वाले दिन"),
                            subtitle = tr("Morning alert", "सुबह का अलर्ट"),
                            checked = remOnPromise,
                            onCheckedChange = {
                                remOnPromise = it
                                extraPrefs.remOnPromiseDate = it
                            }
                        )
                        HorizontalDivider(color = KwBorder, modifier = Modifier.padding(horizontal = 14.dp))
                        ReminderSwitchRow(
                            title = tr("When overdue", "ओवरड्यू होने पर"),
                            subtitle = tr("Every 3 days until paid", "भुगतान होने तक हर 3 दिन में"),
                            checked = remOverdue,
                            onCheckedChange = {
                                remOverdue = it
                                extraPrefs.remWhenOverdue = it
                            }
                        )
                        HorizontalDivider(color = KwBorder, modifier = Modifier.padding(horizontal = 14.dp))
                        ReminderSwitchRow(
                            title = tr("Thank you after payment", "भुगतान के बाद धन्यवाद संदेश"),
                            subtitle = tr("Receipt message after a repayment", "भुगतान मिलने के बाद रसीद संदेश"),
                            checked = remThankYou,
                            onCheckedChange = {
                                remThankYou = it
                                extraPrefs.remThankYouAfterPayment = it
                            }
                        )
                    }
                }
            }

            // ALERT TIME
            Column {
                FieldSectionLabel(text = tr("ALERT TIME", "अलर्ट का समय"))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = KwCardBg),
                    border = BorderStroke(1.dp, KwBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("8 AM", "10 AM", "6 PM").forEach { slot ->
                                val selected = alertTime == slot
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            alertTime = slot
                                            extraPrefs.reminderAlertTime = slot
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) KwNavy else KwPageBg
                                ) {
                                    Text(
                                        text = slot,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else KwTextPrimary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 9.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = KwBorder)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr("Quiet hours", "शांत घंटे (Quiet hours)"),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = KwTextPrimary
                                )
                                Text(
                                    text = tr("No alerts 9 PM – 8 AM", "रात 9 बजे से सुबह 8 बजे तक कोई अलर्ट नहीं"),
                                    fontSize = 12.sp,
                                    color = KwTextSecondary
                                )
                            }
                            Switch(
                                checked = quietHours,
                                onCheckedChange = {
                                    quietHours = it
                                    extraPrefs.reminderQuietHours = it
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = KwGreen,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = kw(0xFFD1D5DB)
                                )
                            )
                        }
                    }
                }
            }

            // MESSAGE TEMPLATES
            Column {
                FieldSectionLabel(text = tr("MESSAGE TEMPLATES", "मैसेज टेम्पलेट"))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = KwCardBg),
                    border = BorderStroke(1.dp, KwBorder)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        DEFAULT_MESSAGE_TEMPLATES.forEachIndexed { idx, tpl ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    color = KwBorder,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                            val bodyPreview = extraPrefs.getTemplateBody(tpl.id, currentLanguageCode)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onEditTemplate(tpl) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("template_row_${tpl.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tr(tpl.titleEn, tpl.titleHi),
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KwTextPrimary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = bodyPreview,
                                        fontSize = 12.sp,
                                        color = KwTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = tr("Edit", "बदलें"),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = KwGreenDark
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = tr(
                    "SMS uses your SIM. Your carrier may charge for messages.",
                    "SMS आपके SIM का उपयोग करता है। आपका ऑपरेटर संदेशों के लिए शुल्क ले सकता है।"
                ),
                fontSize = 12.sp,
                color = KwTextSecondary,
                modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
            )
        }
    }
}

@Composable
private fun ReminderSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = KwTextPrimary
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = KwTextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = KwGreen,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = kw(0xFFD1D5DB)
            )
        )
    }
}

// ============================================================================
// PAGE 10: EDIT TEMPLATE SUB-SCREEN
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditMessageTemplateSubScreen(
    template: MessageTemplateConfig,
    settings: AppSettings?,
    extraPrefs: SettingsExtraPrefsStore,
    onBack: () -> Unit,
    onTemplateSaved: () -> Unit
) {
    BackHandler { onBack() }

    var editingLang by remember { mutableStateOf("en") }
    var messageBody by remember(template.id, editingLang) {
        mutableStateOf(extraPrefs.getTemplateBody(template.id, editingLang))
    }

    val variables = listOf("{name}", "{amount}", "{date}", "{shop}", "{upi}", "{balance}")

    val shopNameForPreview = settings?.shopName?.ifBlank { "Shop Name" } ?: "Shop Name"
    val upiForPreview = settings?.shopUpiId?.ifBlank { "name@bank" } ?: "name@bank"

    val renderedSamplePreview = remember(messageBody, shopNameForPreview, upiForPreview) {
        messageBody
            .replace("{name}", "Customer 1")
            .replace("{amount}", "0")
            .replace("{date}", java.text.SimpleDateFormat("d MMM", java.util.Locale.ENGLISH).format(java.util.Date()))
            .replace("{shop}", shopNameForPreview)
            .replace("{upi}", upiForPreview)
            .replace("{balance}", "0")
    }

    val charCount = renderedSamplePreview.length
    val smsSegments = ((charCount - 1).coerceAtLeast(0) / 160) + 1

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KwPageBg)
            .testTag("edit_template_subscreen")
    ) {
        SettingsSubScreenHeader(
            title = tr("Edit template", "टेम्पलेट बदलें"),
            subtitle = tr(template.titleEn, template.titleHi),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Segmented Language Toggle: English | हिंदी
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = KwCardBg,
                border = BorderStroke(1.dp, KwBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("en" to "English", "hi" to "हिंदी").forEach { (code, label) ->
                        val selected = editingLang == code
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable {
                                    editingLang = code
                                    messageBody = extraPrefs.getTemplateBody(template.id, code)
                                },
                            shape = RoundedCornerShape(9.dp),
                            color = if (selected) KwNavy else Color.Transparent
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else KwTextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            // MESSAGE Input Box
            Column {
                FieldSectionLabel(text = tr("MESSAGE", "संदेश"))
                OutlinedTextField(
                    value = messageBody,
                    onValueChange = { messageBody = it },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = KwCardBg,
                        unfocusedContainerColor = KwCardBg,
                        focusedBorderColor = KwGreen,
                        unfocusedBorderColor = KwGreen,
                        focusedTextColor = KwTextPrimary,
                        unfocusedTextColor = KwTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("template_message_input")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = tr("Tap a field below to add it", "नीचे दिए गए फ़ील्ड को जोड़ने के लिए टैप करें"),
                        fontSize = 12.sp,
                        color = KwTextSecondary
                    )
                    Text(
                        text = "${messageBody.length} ${tr("characters", "अक्षर")}",
                        fontSize = 12.sp,
                        color = KwTextSecondary
                    )
                }
            }

            // Variable Chips: {name}, {amount}, {date}, {shop}, {upi}, {balance}
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                variables.forEach { token ->
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val needsSpace = messageBody.isNotEmpty() && !messageBody.endsWith(" ")
                                messageBody = if (needsSpace) "$messageBody $token" else "$messageBody$token"
                            }
                            .testTag("var_chip_$token"),
                        shape = RoundedCornerShape(8.dp),
                        color = KwGreenSoft
                    ) {
                        Text(
                            text = token,
                            fontSize = 12.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = KwGreenDark,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Message preview (WhatsApp style bubble)
            Column {
                FieldSectionLabel(text = tr("Message preview", "मैसेज प्रीव्यू"))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = kw(0xFFE7F8E9)
                ) {
                    Box(modifier = Modifier.padding(14.dp)) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = KwCardBg,
                            shadowElevation = 1.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = renderedSamplePreview,
                                    fontSize = 13.5.sp,
                                    color = KwTextPrimary,
                                    lineHeight = 19.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = java.text.SimpleDateFormat("h:mm a", java.util.Locale.ENGLISH).format(java.util.Date()),
                                    fontSize = 11.sp,
                                    color = KwTextMuted,
                                    modifier = Modifier.align(Alignment.End)
                                )
                            }
                        }
                    }
                }
            }

            // As SMS Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = KwCardBg),
                border = BorderStroke(1.dp, KwBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = tr("As SMS", "SMS के रूप में"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = KwTextPrimary
                        )
                        Text(
                            text = "$charCount of 160 characters · $smsSegments ${if (smsSegments == 1) "message" else "messages"}",
                            fontSize = 12.sp,
                            color = KwTextSecondary
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (smsSegments == 1) KwGreenSoft else KwAmberSoft
                    ) {
                        Text(
                            text = if (smsSegments == 1) "OK" else "$smsSegments SMS",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (smsSegments == 1) KwGreenDark else KwAmber,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Reset to default
            Text(
                text = tr("Reset to default", "डिफ़ॉल्ट पर रीसेट करें"),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = KwTextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        messageBody = extraPrefs.resetTemplateBody(template.id, editingLang)
                    }
                    .padding(vertical = 8.dp)
                    .testTag("reset_template_default_btn")
            )
        }

        // Bottom Bar: Cancel | Save template
        Surface(
            color = KwCardBg,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onBack,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, KwBorder),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(0.4f)
                        .height(50.dp)
                ) {
                    Text(
                        text = tr("Cancel", "रद्द करें"),
                        fontWeight = FontWeight.Bold,
                        color = KwTextPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = {
                        extraPrefs.setTemplateBody(template.id, editingLang, messageBody.trim())
                        onTemplateSaved()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KwGreen),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(0.6f)
                        .height(50.dp)
                        .testTag("save_template_btn")
                ) {
                    Text(
                        text = tr("Save template", "टेम्पलेट सेव करें"),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
