package com.example.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.AppDatabase
import com.example.ui.settings.SettingsExtraPrefsStore
import com.example.util.CurrencyUtils
import com.example.util.ShopAnalytics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.Calendar

class PromiseReminderReceiver : BroadcastReceiver() {
    companion object {
        const val CHANNEL_ID = "pashu_aahar_reminders"
        const val CHANNEL_NAME = "Payment Promise Reminders"
        const val EXTRA_CUSTOMER_ID = "extra_customer_id"
        const val EXTRA_CUSTOMER_NAME = "extra_customer_name"
        const val EXTRA_CUSTOMER_PHONE = "extra_customer_phone"
        const val EXTRA_UDHARI_AMOUNT = "extra_udhari_amount"
        const val EXTRA_IS_PRE_REMINDER = "extra_is_pre_reminder"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val customerId = intent.getStringExtra(EXTRA_CUSTOMER_ID) ?: return
        val initialName = intent.getStringExtra(EXTRA_CUSTOMER_NAME) ?: "Customer"
        val initialPhone = intent.getStringExtra(EXTRA_CUSTOMER_PHONE) ?: ""
        val isPreReminder = intent.getBooleanExtra(EXTRA_IS_PRE_REMINDER, false)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val extraPrefs = SettingsExtraPrefsStore(context)
                val liveCustomer = runCatching {
                    AppDatabase.getInstance(context).customerDao().getCustomerById(customerId)
                }.getOrNull()

                val startOfToday = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val endOfToday = ShopAnalytics.getEndOfDayMillis()
                val livePromiseDate = liveCustomer?.promiseDate

                // Skip notification if customer was deleted, settled, or had their promise date cleared
                if (liveCustomer == null ||
                    liveCustomer.isDeleted ||
                    liveCustomer.totalUdhari <= BigDecimal.ZERO ||
                    livePromiseDate == null
                ) {
                    return@launch
                }

                // Honor user reminder trigger toggles
                val isDueTomorrow = livePromiseDate > endOfToday && livePromiseDate <= endOfToday + 36L * 3_600_000L
                val isOverdue = livePromiseDate < startOfToday
                if (isPreReminder) {
                    if (!extraPrefs.rem1DayBeforePromise || !isDueTomorrow) return@launch
                } else {
                    if (livePromiseDate > endOfToday) return@launch
                    if (isOverdue && !extraPrefs.remWhenOverdue) return@launch
                    if (!isOverdue && !extraPrefs.remOnPromiseDate) return@launch
                }

                val customerName = liveCustomer.name.takeIf { it.isNotBlank() } ?: initialName
                val customerPhone = liveCustomer.phone.takeIf { it.isNotBlank() } ?: initialPhone

                // Defer notification to 8:00 AM if quiet hours (9 PM - 8 AM) are enabled
                val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                if (extraPrefs.reminderQuietHours && ReminderScheduler.isInQuietHours(currentHour)) {
                    ReminderScheduler.scheduleDelayedMorningReminder(
                        context = context,
                        customerId = customerId,
                        customerName = customerName,
                        customerPhone = customerPhone,
                        udhariAmount = liveCustomer.totalUdhari.stripTrailingZeros().toPlainString(),
                        isPreReminder = isPreReminder
                    )
                    return@launch
                }

                val formattedDue = CurrencyUtils.formatInr(liveCustomer.totalUdhari)

                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return@launch
                createChannel(notificationManager)

                val openAppIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(EXTRA_CUSTOMER_ID, customerId)
                }
                val openPendingIntent = PendingIntent.getActivity(
                    context,
                    customerId.hashCode(),
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val publicNotification = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("KhataWise Payment Reminder")
                    .setContentText("Unlock device to view promised payment details")
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .build()

                val title = when {
                    isPreReminder -> "Payment Due Tomorrow: $customerName"
                    isOverdue -> "Overdue Payment: $customerName"
                    else -> "Payment Due Today: $customerName"
                }
                val body = when {
                    isPreReminder -> "Upcoming promised payment tomorrow. Outstanding: $formattedDue"
                    isOverdue -> "Promised payment is overdue. Outstanding: $formattedDue"
                    else -> "Promised payment for cattle feed. Outstanding: $formattedDue"
                }

                val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    .setPublicVersion(publicNotification)
                    .setAutoCancel(true)
                    .setContentIntent(openPendingIntent)

                if (customerPhone.isNotBlank()) {
                    val callIntent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", customerPhone, null))
                    val callPendingIntent = PendingIntent.getActivity(
                        context,
                        customerId.hashCode() + 1,
                        callIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    builder.addAction(android.R.drawable.ic_menu_call, "Call Customer", callPendingIntent)
                }

                val notificationId = if (isPreReminder) customerId.hashCode() xor 0x5A5A else customerId.hashCode()
                val notified = runCatching {
                    notificationManager.notify(notificationId, builder.build())
                }.isSuccess
                if (notified) {
                    val firedKey = if (isPreReminder) "${customerId}_pre" else customerId
                    ReminderScheduler.markReminderFiredForDate(
                        context = context,
                        customerId = firedKey,
                        dateMillis = System.currentTimeMillis()
                    )
                }
            } finally {
                pendingResult?.finish()
            }
        }
    }

    private fun createChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Reminders for customer promise-to-pay dates"
                enableVibration(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
            }
            manager.createNotificationChannel(channel)
        }
    }
}
