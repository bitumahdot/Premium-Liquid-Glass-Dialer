package com.my.dialer.telecom

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.my.dialer.R
import com.my.dialer.data.DialerFormatter

/**
 * Schedules real follow-up call reminder notifications via AlarmManager (replacing legacy fake toast).
 */
object CallReminderScheduler {
    private const val CH_REMINDERS = "premium_dialer_call_reminders"
    const val EXTRA_REMINDER_NAME = "extra_reminder_name"
    const val EXTRA_REMINDER_PHONE = "extra_reminder_phone"

    fun scheduleReminder(context: Context, name: String, phone: String, delayMinutes: Int = 60): Boolean {
        if (phone.isBlank()) return false
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L
        val reqCode = (phone.hashCode() and 0x7FFF) + 9000
        val intent = Intent(appCtx, CallActionReceiver::class.java).apply {
            action = CallActionReceiver.ACTION_CALL_REMINDER
            putExtra(EXTRA_REMINDER_NAME, name)
            putExtra(EXTRA_REMINDER_PHONE, phone)
        }
        val pi = PendingIntent.getBroadcast(
            appCtx,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            true
        }.getOrDefault(false)
    }

    fun showReminderNotification(context: Context, name: String, phone: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.createNotificationChannel(
            NotificationChannel(CH_REMINDERS, "Call Reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Reminders to return missed or silenced calls"
            }
        )
        val label = name.ifBlank { DialerFormatter.formatForDisplay(phone) }
        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(phone)))
        val contentPi = PendingIntent.getActivity(
            context,
            (phone.hashCode() and 0x7FFF) + 9100,
            dialIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = Notification.Builder(context, CH_REMINDERS)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle("Call back $label")
            .setContentText(DialerFormatter.formatForDisplay(phone))
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify((phone.hashCode() and 0x7FFF) + 9200, notif) }
    }
}
