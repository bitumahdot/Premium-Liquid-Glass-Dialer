package com.my.dialer.telecom

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.ContactsContract
import android.telecom.TelecomManager
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.DialerPreferences

/**
 * Native Android Telecom, haptic, DTMF, clipboard, SMS, and contact intent helpers.
 */
object TelecomHelper {
    @Volatile
    private var dtmfGenerator: ToneGenerator? = null

    fun isDefaultDialer(c: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = c.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleHeld(RoleManager.ROLE_DIALER)) return@runCatching true
        }
        (c.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager)?.defaultDialerPackage == c.packageName
    }.getOrDefault(false)

    fun createDefaultDialerIntent(context: Context): Intent? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                return@runCatching rm.createRequestRoleIntent(RoleManager.ROLE_DIALER)
            }
        }
        Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).putExtra(
            TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME,
            context.packageName
        )
    }.getOrNull()

    fun placeCall(context: Context, rawNumber: String): CallPlacementResult {
        val number = DialerFormatter.normalizeNumber(rawNumber)
        if (!DialerFormatter.isValidDialableNumber(number)) {
            return CallPlacementResult.INVALID_NUMBER
        }
        if (context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            // Fall back cleanly to system ACTION_DIAL only if permission denied, or signal caller to request permission
            return CallPlacementResult.NEEDS_PERMISSION
        }
        val placedViaTelecom = runCatching {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            if (tm != null) {
                tm.placeCall(Uri.fromParts("tel", number, null), Bundle())
                true
            } else false
        }.getOrDefault(false)

        if (placedViaTelecom) return CallPlacementResult.PLACED

        return runCatching {
            val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(number)))
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            CallPlacementResult.PLACED
        }.getOrDefault(CallPlacementResult.FAILED)
    }

    fun openDialerIntent(context: Context, rawNumber: String) {
        val number = DialerFormatter.normalizeNumber(rawNumber)
        runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)))
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun callVoicemail(context: Context): CallPlacementResult {
        val vm = runCatching {
            if (context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
                (context.getSystemService(Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager)?.voiceMailNumber
            } else null
        }.getOrNull()
        return if (!vm.isNullOrBlank()) {
            placeCall(context, vm)
        } else {
            runCatching {
                val intent = Intent(Intent.ACTION_CALL, Uri.parse("voicemail:"))
                if (context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
                    return CallPlacementResult.NEEDS_PERMISSION
                }
                if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                CallPlacementResult.PLACED
            }.getOrDefault(CallPlacementResult.FAILED)
        }
    }

    fun sendSms(context: Context, phone: String, body: String = "") {
        runCatching {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(phone))).apply {
                if (body.isNotBlank()) putExtra("sms_body", body)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun shareContact(context: Context, name: String, phone: String) {
        runCatching {
            val text = if (name.isNotBlank() && name != phone) "$name\n$phone" else phone
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(send, "Share contact")
            if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }

    fun insertContact(context: Context, phone: String = "") {
        runCatching {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                type = ContactsContract.Contacts.CONTENT_TYPE
                if (phone.isNotBlank()) putExtra(ContactsContract.Intents.Insert.PHONE, phone)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun viewOrEditSystemContact(context: Context, contactId: String?) {
        if (contactId.isNullOrBlank()) return
        runCatching {
            val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_URI, contactId)
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        }
    }

    fun vibrateShort(c: Context, durationMs: Long = 22L) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    fun playKeyFeedback(c: Context, key: String) {
        if (DialerPreferences.isVibrationEnabled(c)) {
            vibrateShort(c, 14L)
        }
        if (DialerPreferences.isSoundEnabled(c)) {
            val tone = when (key) {
                "0" -> ToneGenerator.TONE_DTMF_0
                "1" -> ToneGenerator.TONE_DTMF_1
                "2" -> ToneGenerator.TONE_DTMF_2
                "3" -> ToneGenerator.TONE_DTMF_3
                "4" -> ToneGenerator.TONE_DTMF_4
                "5" -> ToneGenerator.TONE_DTMF_5
                "6" -> ToneGenerator.TONE_DTMF_6
                "7" -> ToneGenerator.TONE_DTMF_7
                "8" -> ToneGenerator.TONE_DTMF_8
                "9" -> ToneGenerator.TONE_DTMF_9
                "*" -> ToneGenerator.TONE_DTMF_S
                "#" -> ToneGenerator.TONE_DTMF_P
                else -> ToneGenerator.TONE_DTMF_0
            }
            runCatching {
                if (dtmfGenerator == null) {
                    dtmfGenerator = ToneGenerator(AudioManager.STREAM_DTMF, 60)
                }
                dtmfGenerator?.startTone(tone, 85)
            }
        }
    }
}

enum class CallPlacementResult {
    PLACED,
    NEEDS_PERMISSION,
    INVALID_NUMBER,
    FAILED
}
