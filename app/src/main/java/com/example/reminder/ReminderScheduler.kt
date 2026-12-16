package com.example.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.model.Customer
import com.example.ui.settings.SettingsExtraPrefsStore
import java.math.BigDecimal
import java.util.Calendar
import java.util.Locale

object ReminderScheduler {
    private const val REMINDER_PREFS = "khatawise_promise_reminders"
    private const val PRE_REMINDER_REQUEST_XOR = 0x5A5A

    fun parseReminderAlertHour(label: String): Int {
        val cleaned = label.trim().uppercase(Locale.ENGLISH)
        val match = Regex("""(\d{1,2})\s*(AM|PM)?""").find(cleaned) ?: return 9
        val rawHour = match.groupValues[1].toIntOrNull() ?: return 9
        val period = match.groupValues[2]
        return when (period) {
            "AM" -> if (rawHour == 12) 0 else rawHour.coerceIn(0, 23)
            "PM" -> if (rawHour == 12) 12 else (rawHour + 12).coerceIn(0, 23)
            else -> rawHour.coerceIn(0, 23)
        }
    }

    fun isInQuietHours(hourOfDay: Int): Boolean = hourOfDay >= 21 || hourOfDay < 8

    fun nextMorningAfterQuietHoursMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            if (get(Calendar.HOUR_OF_DAY) >= 21) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun dayBucket(timeMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
    }

    fun hasReminderFiredForDate(context: Context, customerId: String, dateMillis: Long): Boolean {
        val prefs = context.getSharedPreferences(REMINDER_PREFS, Context.MODE_PRIVATE)
        return prefs.getString("fired_$customerId", null) == dayBucket(dateMillis)
    }

    fun markReminderFiredForDate(
        context: Context,
        customerId: String,
        dateMillis: Long = System.currentTimeMillis()
    ) {
        val prefs = context.getSharedPreferences(REMINDER_PREFS, Context.MODE_PRIVATE)
        prefs.edit().putString("fired_$customerId", dayBucket(dateMillis)).apply()
    }

    fun clearReminderFiredRecord(context: Context, customerId: String) {
        val prefs = context.getSharedPreferences(REMINDER_PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .remove("fired_$customerId")
            .remove("fired_${customerId}_pre")
            .apply()
    }

    private fun scheduleAlarmInternal(
        alarmManager: AlarmManager,
        triggerTime: Long,
        pendingIntent: PendingIntent
    ) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerTime,
                        pendingIntent
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerTime,
                        pendingIntent
                    )
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerTime,
                    pendingIntent
                )
            }
        } catch (e: SecurityException) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
        }
    }

    fun scheduleDelayedMorningReminder(
        context: Context,
        customerId: String,
        customerName: String,
        customerPhone: String,
        udhariAmount: String,
        isPreReminder: Boolean = false
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerTime = nextMorningAfterQuietHoursMillis(System.currentTimeMillis())
        val requestCode = if (isPreReminder) customerId.hashCode() xor PRE_REMINDER_REQUEST_XOR else customerId.hashCode()
        val intent = Intent(context, PromiseReminderReceiver::class.java).apply {
            putExtra(PromiseReminderReceiver.EXTRA_CUSTOMER_ID, customerId)
            putExtra(PromiseReminderReceiver.EXTRA_CUSTOMER_NAME, customerName)
            putExtra(PromiseReminderReceiver.EXTRA_CUSTOMER_PHONE, customerPhone)
            putExtra(PromiseReminderReceiver.EXTRA_UDHARI_AMOUNT, udhariAmount)
            putExtra(PromiseReminderReceiver.EXTRA_IS_PRE_REMINDER, isPreReminder)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarmInternal(alarmManager, triggerTime, pendingIntent)
    }

    fun scheduleCustomerReminder(
        context: Context,
        customer: Customer,
        udhariAmountOverride: String? = null,
        isRescheduleAfterBootOrUpdate: Boolean = false
    ) {
        val promiseDate = customer.promiseDate ?: return
        val extraPrefs = SettingsExtraPrefsStore(context)
        if (!extraPrefs.remOnPromiseDate && !extraPrefs.rem1DayBeforePromise && !extraPrefs.remWhenOverdue) {
            cancelReminder(context, customer.id)
            return
        }

        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Compare against start of day so same-day promises stored at midnight still fire;
        // allow past promises only when overdue reminders are enabled.
        if (promiseDate < startOfToday && !extraPrefs.remWhenOverdue) return

        val alertHour = parseReminderAlertHour(extraPrefs.reminderAlertTime)
        val quietHoursEnabled = extraPrefs.reminderQuietHours
        val now = System.currentTimeMillis()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val cleanAmountStr = udhariAmountOverride
            ?.replace("₹", "")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: customer.totalUdhari.stripTrailingZeros().toPlainString()

        fun adjustForQuietHours(timeMillis: Long): Long {
            if (!quietHoursEnabled) return timeMillis
            val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
            return if (isInQuietHours(cal.get(Calendar.HOUR_OF_DAY))) {
                nextMorningAfterQuietHoursMillis(timeMillis)
            } else {
                timeMillis
            }
        }

        // 1) Schedule 1-day-before pre-reminder when enabled and still in the future
        if (extraPrefs.rem1DayBeforePromise && promiseDate > startOfToday) {
            val preCal = Calendar.getInstance().apply {
                timeInMillis = promiseDate
                add(Calendar.DAY_OF_YEAR, -1)
                set(Calendar.HOUR_OF_DAY, alertHour)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (preCal.timeInMillis > now && !hasReminderFiredForDate(context, "${customer.id}_pre", preCal.timeInMillis)) {
                val preTrigger = adjustForQuietHours(preCal.timeInMillis)
                val preIntent = Intent(context, PromiseReminderReceiver::class.java).apply {
                    putExtra(PromiseReminderReceiver.EXTRA_CUSTOMER_ID, customer.id)
                    putExtra(PromiseReminderReceiver.EXTRA_CUSTOMER_NAME, customer.name)
                    putExtra(PromiseReminderReceiver.EXTRA_CUSTOMER_PHONE, customer.phone)
                    putExtra(PromiseReminderReceiver.EXTRA_UDHARI_AMOUNT, cleanAmountStr)
                    putExtra(PromiseReminderReceiver.EXTRA_IS_PRE_REMINDER, true)
                }
                val prePendingIntent = PendingIntent.getBroadcast(
                    context,
                    customer.id.hashCode() xor PRE_REMINDER_REQUEST_XOR,
                    preIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                scheduleAlarmInternal(alarmManager, preTrigger, prePendingIntent)
            }
        }

        // 2) Schedule promise-day (or overdue) reminder if enabled
        val shouldScheduleMain = (promiseDate >= startOfToday && extraPrefs.remOnPromiseDate) ||
            (promiseDate < startOfToday && extraPrefs.remWhenOverdue)
        if (!shouldScheduleMain) return

        val calendar = Calendar.getInstance().apply {
            timeInMillis = if (promiseDate < startOfToday) now else promiseDate
            set(Calendar.HOUR_OF_DAY, alertHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val firedReferenceDate = if (promiseDate < startOfToday) now else promiseDate
        if (isRescheduleAfterBootOrUpdate || calendar.timeInMillis <= now) {
            if (hasReminderFiredForDate(context, customer.id, firedReferenceDate)) {
                return
            }
        }

        val intent = Intent(context, PromiseReminderReceiver::class.java).apply {
            putExtra(PromiseReminderReceiver.EXTRA_CUSTOMER_ID, customer.id)
            putExtra(PromiseReminderReceiver.EXTRA_CUSTOMER_NAME, customer.name)
            putExtra(PromiseReminderReceiver.EXTRA_CUSTOMER_PHONE, customer.phone)
            putExtra(PromiseReminderReceiver.EXTRA_UDHARI_AMOUNT, cleanAmountStr)
            putExtra(PromiseReminderReceiver.EXTRA_IS_PRE_REMINDER, false)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            customer.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val rawTriggerTime = if (calendar.timeInMillis <= now) {
            now + 60_000L // fire shortly if already past alert time on the selected date and not yet fired today
        } else {
            calendar.timeInMillis
        }
        val triggerTime = adjustForQuietHours(rawTriggerTime)

        scheduleAlarmInternal(alarmManager, triggerTime, pendingIntent)
    }

    fun schedulePromiseReminder(
        context: Context,
        customerId: String,
        customerName: String,
        udhariAmount: String,
        promiseDateMillis: Long,
        customerPhone: String = ""
    ) {
        clearReminderFiredRecord(context, customerId)
        val parsedAmount = udhariAmount
            .replace("₹", "")
            .replace(",", "")
            .trim()
            .toBigDecimalOrNull() ?: BigDecimal.ZERO

        val tempCustomer = Customer(
            id = customerId,
            name = customerName,
            phone = customerPhone,
            totalUdhari = parsedAmount,
            promiseDate = promiseDateMillis
        )
        scheduleCustomerReminder(
            context = context,
            customer = tempCustomer,
            udhariAmountOverride = udhariAmount.replace("₹", "").trim(),
            isRescheduleAfterBootOrUpdate = false
        )
    }

    fun cancelReminder(context: Context, customerId: String) {
        clearReminderFiredRecord(context, customerId)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, PromiseReminderReceiver::class.java)
        listOf(customerId.hashCode(), customerId.hashCode() xor PRE_REMINDER_REQUEST_XOR).forEach { reqCode ->
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }
}
