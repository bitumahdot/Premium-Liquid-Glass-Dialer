package com.my.dialer.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.my.dialer.BuildConfig

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_HANGUP -> {
                DialerInCallService.disconnectCallFromUi("notif_hangup")
                CallNotificationManager.cancel(context)
            }
            ACTION_ANSWER -> DialerInCallService.answerCallFromNotification()
            ACTION_TOGGLE_SPEAKER -> DialerInCallService.toggleSpeakerFromNotification(context)
            ACTION_TOGGLE_MUTE -> DialerInCallService.toggleMuteFromNotification(context)
            ACTION_CALL_REMINDER -> {
                val name = intent.getStringExtra(CallReminderScheduler.EXTRA_REMINDER_NAME).orEmpty()
                val phone = intent.getStringExtra(CallReminderScheduler.EXTRA_REMINDER_PHONE).orEmpty()
                if (phone.isNotBlank()) {
                    CallReminderScheduler.showReminderNotification(context, name, phone)
                }
            }
        }
    }

    companion object {
        const val ACTION_HANGUP = "${BuildConfig.APPLICATION_ID}.action.CALL_HANGUP"
        const val ACTION_ANSWER = "${BuildConfig.APPLICATION_ID}.action.CALL_ANSWER"
        const val ACTION_TOGGLE_SPEAKER = "${BuildConfig.APPLICATION_ID}.action.CALL_TOGGLE_SPEAKER"
        const val ACTION_TOGGLE_MUTE = "${BuildConfig.APPLICATION_ID}.action.CALL_TOGGLE_MUTE"
        const val ACTION_CALL_REMINDER = "${BuildConfig.APPLICATION_ID}.action.CALL_REMINDER"
    }
}
