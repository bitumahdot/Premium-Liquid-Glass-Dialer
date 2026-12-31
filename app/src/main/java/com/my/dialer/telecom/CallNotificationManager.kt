package com.my.dialer.telecom

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.my.dialer.IncomingCallActivity
import com.my.dialer.R
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.DialerPreferences
import com.my.dialer.data.ImageLoader

/**
 * Native Android Notification.CallStyle (API 31+) with API 26-30 RemoteViews fallback.
 * Fixed H-12: FLAG_INSISTENT only applied when heads-up alert is actively ringing (not silentShadeOnly).
 */
object CallNotificationManager {
    private const val CH_ONGOING = "premium_dialer_callstyle_ongoing_v5"
    private const val CH_INCOMING = "premium_dialer_callstyle_incoming_v5"
    private const val CH_INCOMING_CUSTOM_SILENT = "premium_dialer_callstyle_incoming_custom_v5"
    private const val NOTIF_ID = 7701

    private fun ensureChannels(c: Context) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.createNotificationChannel(
            NotificationChannel(CH_ONGOING, "Ongoing Calls", NotificationManager.IMPORTANCE_DEFAULT).apply {
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_INCOMING_CUSTOM_SILENT, "Incoming Calls (Custom Ringtone)", NotificationManager.IMPORTANCE_HIGH).apply {
                setShowBadge(false)
                setSound(null, null)
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_INCOMING, "Incoming Calls", NotificationManager.IMPORTANCE_HIGH).apply {
                setShowBadge(false)
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
    }

    private fun createMonogramAvatar(title: String): Bitmap {
        val size = 160
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF007AFF.toInt() }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, bgPaint)
        val ch = title.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 72f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val fm = textPaint.fontMetrics
        val baseline = size / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(ch, size / 2f, baseline, textPaint)
        return out
    }

    private fun bindPopupBackground(rv: RemoteViews, bgBmp: Bitmap?) {
        if (bgBmp != null) {
            rv.setImageViewBitmap(R.id.ivNotifBgImage, bgBmp)
            rv.setViewVisibility(R.id.ivNotifBgImage, View.VISIBLE)
            rv.setInt(R.id.notifGlassLayer, "setBackgroundResource", R.drawable.bg_notif_liquid_scrim)
        } else {
            rv.setViewVisibility(R.id.ivNotifBgImage, View.GONE)
            rv.setInt(R.id.notifGlassLayer, "setBackgroundResource", R.drawable.bg_notif_liquid_glass)
        }
    }

    private fun bindAvatar(rv: RemoteViews, title: String, avatarBmp: Bitmap?) {
        val initial = title.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
        if (avatarBmp != null) {
            rv.setImageViewBitmap(R.id.ivNotifAvatar, avatarBmp)
            rv.setViewVisibility(R.id.ivNotifAvatar, View.VISIBLE)
            rv.setViewVisibility(R.id.tvNotifInitial, View.GONE)
        } else {
            rv.setTextViewText(R.id.tvNotifInitial, initial)
            rv.setViewVisibility(R.id.tvNotifInitial, View.VISIBLE)
            rv.setViewVisibility(R.id.ivNotifAvatar, View.GONE)
        }
    }

    fun show(
        c: Context,
        name: String,
        number: String,
        photoUri: String?,
        incoming: Boolean,
        answered: Boolean,
        startMs: Long,
        speaker: Boolean,
        muted: Boolean,
        allowFullScreenIntent: Boolean = false,
        service: Service? = null,
        silentShadeOnly: Boolean = false
    ) {
        if (incoming && IncomingCallActivity.isUiVisible) {
            cancel(c, service)
            return
        }
        ensureChannels(c)
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val formattedNum = if (number.isNotBlank()) DialerFormatter.formatForDisplay(number) else "Phone Call"
        val title = if (name.isNotBlank() && name != number) name else formattedNum
        val avatarBmp = ImageLoader.loadCircularSync(c, photoUri, 160) ?: createMonogramAvatar(title)

        val openIntent = Intent(c, IncomingCallActivity::class.java).apply {
            action = "com.my.dialer.action.OPEN_ACTIVE_CALL"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(IncomingCallActivity.EXTRA_NAME, title)
            putExtra(IncomingCallActivity.EXTRA_PHONE, number)
            putExtra(IncomingCallActivity.EXTRA_PHOTO_URI, photoUri)
            putExtra(IncomingCallActivity.EXTRA_MODE, if (incoming) IncomingCallActivity.MODE_INCOMING else IncomingCallActivity.MODE_OUTGOING)
            putExtra(IncomingCallActivity.EXTRA_FROM_TELECOM, true)
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val contentPi = PendingIntent.getActivity(c, 100, openIntent, piFlags)
        val hangupPi = PendingIntent.getBroadcast(c, 101, Intent(c, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_HANGUP), piFlags)
        val ansPi = PendingIntent.getBroadcast(c, 102, Intent(c, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_ANSWER), piFlags)
        val spkPi = PendingIntent.getBroadcast(c, 103, Intent(c, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_TOGGLE_SPEAKER), piFlags)
        val mutPi = PendingIntent.getBroadcast(c, 104, Intent(c, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_TOGGLE_MUTE), piFlags)

        val useHighHeadsUp = incoming && !silentShadeOnly
        val hasCustomRingtone = !DialerPreferences.getCustomRingtoneUri(c).isNullOrBlank()
        val incomingCh = if (hasCustomRingtone) CH_INCOMING_CUSTOM_SILENT else CH_INCOMING
        val builder = Notification.Builder(c, if (useHighHeadsUp) incomingCh else CH_ONGOING)
            .setSmallIcon(R.drawable.ic_phone)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(!useHighHeadsUp)
            .setColor(0xFF007AFF.toInt())
            .setCategory(Notification.CATEGORY_CALL)
            .setVisibility(Notification.VISIBILITY_PUBLIC)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val callerPerson = Person.Builder()
                .setName(title)
                .setIcon(Icon.createWithBitmap(avatarBmp))
                .setImportant(true)
                .build()
            if (incoming) {
                val style = Notification.CallStyle.forIncomingCall(callerPerson, hangupPi, ansPi)
                    .setAnswerButtonColorHint(0xFF16A34A.toInt())
                    .setDeclineButtonColorHint(0xFFDC2626.toInt())
                builder.setStyle(style)
                builder.setContentText("Incoming call")
                if (allowFullScreenIntent) builder.setFullScreenIntent(contentPi, true)
            } else {
                val style = Notification.CallStyle.forOngoingCall(callerPerson, hangupPi)
                    .setDeclineButtonColorHint(0xFFDC2626.toInt())
                builder.setStyle(style)
                builder.setContentText(if (answered) "Ongoing call" else "Calling...")
                if (answered && startMs > 0L) {
                    builder.setWhen(startMs).setUsesChronometer(true).setShowWhen(true)
                } else {
                    builder.setWhen(System.currentTimeMillis()).setUsesChronometer(false).setShowWhen(true)
                }
                builder.addAction(
                    Notification.Action.Builder(
                        Icon.createWithResource(c, R.drawable.ic_speaker),
                        if (speaker) "Speaker on" else "Speaker",
                        spkPi
                    ).build()
                )
                builder.addAction(
                    Notification.Action.Builder(
                        Icon.createWithResource(c, R.drawable.ic_mic_off),
                        if (muted) "Unmute" else "Mute",
                        mutPi
                    ).build()
                )
            }
        } else {
            val compactBgBmp = ImageLoader.loadRoundedBgSync(c, DialerPreferences.getPopupBgUri(c), 720, 144, 42f)
            val bigBgBmp = ImageLoader.loadRoundedBgSync(c, DialerPreferences.getPopupBgUri(c), 720, 260, 52f)
            builder.setContentTitle(title)
            builder.setContentText(if (incoming) "Incoming call" else if (answered) "Ongoing call" else "Calling...")
            if (incoming) {
                val compactViews = RemoteViews(c.packageName, R.layout.notification_incoming_call).apply {
                    setTextViewText(R.id.tvNotifCallerName, title)
                    bindAvatar(this, title, avatarBmp)
                    bindPopupBackground(this, compactBgBmp)
                    setOnClickPendingIntent(R.id.llNotifTapOpen, contentPi)
                    setOnClickPendingIntent(R.id.btnNotifDecline, hangupPi)
                    setOnClickPendingIntent(R.id.btnNotifAnswer, ansPi)
                }
                val bigViews = RemoteViews(c.packageName, R.layout.notification_incoming_big).apply {
                    setTextViewText(R.id.tvNotifCallerName, title)
                    bindAvatar(this, title, avatarBmp)
                    bindPopupBackground(this, bigBgBmp)
                    setOnClickPendingIntent(R.id.llNotifTapOpen, contentPi)
                    setOnClickPendingIntent(R.id.btnNotifDecline, hangupPi)
                    setOnClickPendingIntent(R.id.btnNotifAnswer, ansPi)
                }
                builder.setCustomContentView(compactViews)
                builder.setCustomHeadsUpContentView(compactViews)
                builder.setCustomBigContentView(bigViews)
                if (allowFullScreenIntent) builder.setFullScreenIntent(contentPi, true)
            } else {
                val compactOngoing = RemoteViews(c.packageName, R.layout.notification_ongoing_compact).apply {
                    setTextViewText(R.id.tvNotifCallerName, title)
                    setTextViewText(R.id.tvNotifStatus, if (answered) "Ongoing call" else "Calling...")
                    bindAvatar(this, title, avatarBmp)
                    bindPopupBackground(this, compactBgBmp)
                    if (answered && startMs > 0L) {
                        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
                        setChronometer(R.id.chronoNotifCall, SystemClock.elapsedRealtime() - elapsed, null, true)
                        setViewVisibility(R.id.chronoNotifCall, View.VISIBLE)
                    } else {
                        setViewVisibility(R.id.chronoNotifCall, View.GONE)
                    }
                    setOnClickPendingIntent(R.id.llOngoingTapOpen, contentPi)
                    setOnClickPendingIntent(R.id.btnNotifHangup, hangupPi)
                }
                val bigOngoing = RemoteViews(c.packageName, R.layout.notification_ongoing_call).apply {
                    setTextViewText(R.id.tvNotifCallerName, title)
                    setTextViewText(R.id.tvNotifStatus, if (answered) "Ongoing call" else "Calling...")
                    bindAvatar(this, title, avatarBmp)
                    bindPopupBackground(this, bigBgBmp)
                    if (answered && startMs > 0L) {
                        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
                        setChronometer(R.id.chronoNotifCall, SystemClock.elapsedRealtime() - elapsed, null, true)
                        setViewVisibility(R.id.chronoNotifCall, View.VISIBLE)
                    } else {
                        setViewVisibility(R.id.chronoNotifCall, View.GONE)
                    }
                    setInt(R.id.btnNotifSpeaker, "setBackgroundResource", if (speaker) R.drawable.bg_notif_btn_active_blue else R.drawable.bg_notif_btn_glass)
                    setInt(R.id.btnNotifMute, "setBackgroundResource", if (muted) R.drawable.bg_notif_btn_active_amber else R.drawable.bg_notif_btn_glass)
                    setTextViewText(R.id.tvNotifMute, if (muted) "Unmute" else "Mute")
                    setOnClickPendingIntent(R.id.llOngoingTapOpen, contentPi)
                    setOnClickPendingIntent(R.id.btnNotifSpeaker, spkPi)
                    setOnClickPendingIntent(R.id.btnNotifMute, mutPi)
                    setOnClickPendingIntent(R.id.btnNotifHangup, hangupPi)
                }
                if (answered && startMs > 0L) builder.setWhen(startMs).setUsesChronometer(true)
                builder.setCustomContentView(compactOngoing)
                builder.setCustomBigContentView(bigOngoing)
            }
        }

        val built = builder.build()
        if (useHighHeadsUp) {
            built.flags = built.flags or Notification.FLAG_INSISTENT
        }

        var posted = false
        if (service != null) {
            posted = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    service.startForeground(NOTIF_ID, built, ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL)
                } else {
                    service.startForeground(NOTIF_ID, built)
                }
                true
            }.getOrDefault(false)
        }
        if (!posted) {
            posted = runCatching { nm.notify(NOTIF_ID, built); true }.getOrDefault(false)
        }
        if (!posted) {
            runCatching {
                val fb = Notification.Builder(c, if (useHighHeadsUp) incomingCh else CH_ONGOING)
                    .setSmallIcon(R.drawable.ic_phone)
                    .setContentTitle(title)
                    .setContentText(if (incoming) "Incoming call" else if (answered) "Ongoing call" else "Calling...")
                    .setContentIntent(contentPi)
                    .setOngoing(true)
                    .setCategory(Notification.CATEGORY_CALL)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .build()
                nm.notify(NOTIF_ID, fb)
            }
        }
    }

    fun cancel(c: Context, service: Service? = null) {
        DialerInCallService.stopIncomingHeadsUpKeepAlive()
        val svc = service ?: DialerInCallService.activeService()
        if (svc != null) {
            runCatching {
                svc.stopForeground(Service.STOP_FOREGROUND_REMOVE)
            }
        }
        (c.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.cancel(NOTIF_ID)
    }
}
