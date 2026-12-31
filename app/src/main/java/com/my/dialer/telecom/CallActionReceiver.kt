package com.my.dialer.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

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
        const val ACTION_HANGUP = "com.my.dialer.action.CALL_HANGUP"
        const val ACTION_ANSWER = "com.my.dialer.action.CALL_ANSWER"
        const val ACTION_TOGGLE_SPEAKER = "com.my.dialer.action.CALL_TOGGLE_SPEAKER"
        const val ACTION_TOGGLE_MUTE = "com.my.dialer.action.CALL_TOGGLE_MUTE"
        const val ACTION_CALL_REMINDER = "com.my.dialer.action.CALL_REMINDER"
    }
}
