package com.my.dialer

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.widget.RemoteViews
import android.app.Dialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.app.Service
import android.content.pm.ServiceInfo
import android.app.UiModeManager
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.provider.OpenableColumns
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.Settings
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.TelecomManager
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.graphics.PixelFormat
import android.view.ContextThemeWrapper
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.window.OnBackInvokedDispatcher
import android.window.OnBackInvokedCallback
import android.view.Choreographer
import android.view.WindowManager
import android.view.WindowInsetsController
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.RadioButton
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import com.example.liquidglass.LiquidGlassView
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.lang.ref.WeakReference
import java.util.concurrent.Executors
import kotlin.math.abs

// ============================================================================
// 1. DATA MODELS
// ============================================================================
enum class CallType { MISSED, INCOMING, OUTGOING }

data class CallLogItem(
    val id: String,
    val name: String,
    val phone: String,
    val timestamp: Long,
    val type: CallType,
    val photoUri: String? = null
) {
    fun displayName(): String = name.ifBlank { phone.ifBlank { "Unknown" } }
    fun initial(): String = displayName().firstOrNull()?.uppercaseChar()?.toString() ?: "#"
}

data class ContactItem(
    val id: String,
    val name: String,
    val phone: String,
    val photoUri: String? = null
) {
    fun initial(): String = name.firstOrNull()?.uppercaseChar()?.toString() ?: "#"
}

data class FavoriteItem(
    val name: String,
    val phone: String,
    val photoUri: String? = null
) {
    fun initial(): String = name.ifBlank { phone }.firstOrNull()?.uppercaseChar()?.toString() ?: "#"
}

// ============================================================================
// 2. PREFERENCES, THEME & CUSTOM BACKGROUNDS (ThemeManager)
// ============================================================================
object ThemeManager {
    private const val PREFS = "premium_dialer_single_prefs"
    const val MODE_LIGHT = 0
    const val MODE_DARK = 1
    const val MODE_SYSTEM = 2

    private fun p(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun getThemeMode(c: Context): Int = p(c).getInt("theme_mode", MODE_LIGHT)
    fun setThemeMode(c: Context, mode: Int) {
        p(c).edit().putInt("theme_mode", mode).apply()
        applySavedTheme(c)
    }

    fun applySavedTheme(c: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val umm = c.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
            when (getThemeMode(c)) {
                MODE_LIGHT -> umm?.setApplicationNightMode(UiModeManager.MODE_NIGHT_NO)
                MODE_DARK -> umm?.setApplicationNightMode(UiModeManager.MODE_NIGHT_YES)
                else -> umm?.setApplicationNightMode(UiModeManager.MODE_NIGHT_AUTO)
            }
        }
    }

    fun isSoundEnabled(c: Context) = p(c).getBoolean("dial_sound", true)
    fun setSoundEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("dial_sound", v).apply()
    fun isVibrationEnabled(c: Context) = p(c).getBoolean("dial_vibe", true)
    fun setVibrationEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("dial_vibe", v).apply()
    fun isSwipeCardsEnabled(c: Context) = p(c).getBoolean("swipe_cards", true)
    fun setSwipeCardsEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("swipe_cards", v).apply()
    fun isSwipeConfirmCallEnabled(c: Context) = p(c).getBoolean("swipe_confirm", false)
    fun setSwipeConfirmCallEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("swipe_confirm", v).apply()
    fun isVibrateOnConnectEnabled(c: Context) = p(c).getBoolean("vibrate_on_connect", true)
    fun setVibrateOnConnectEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("vibrate_on_connect", v).apply()
    fun getQuickReplies(c: Context): List<String> = listOf(
        "Can't talk now. What's up?",
        "I'll call you right back.",
        "I'm in a meeting. Text me?",
        "On my way!"
    )

    fun getProfileName(c: Context) = p(c).getString("profile_name", "My Profile") ?: "My Profile"
    fun setProfileName(c: Context, v: String) = p(c).edit().putString("profile_name", v.ifBlank { "My Profile" }).apply()

    fun getCallBgUri(c: Context): String? = p(c).getString("call_bg_uri", null)
    fun isCallBgVideo(c: Context): Boolean = p(c).getBoolean("call_bg_video", false)
    fun setCallBg(c: Context, uri: String?, isVideo: Boolean) = p(c).edit().putString("call_bg_uri", uri).putBoolean("call_bg_video", isVideo).apply()

    fun getAppBgUri(c: Context): String? = p(c).getString("app_bg_uri", null)
    fun isAppBgVideo(c: Context): Boolean = p(c).getBoolean("app_bg_video", false)
    fun setAppBg(c: Context, uri: String?, isVideo: Boolean) = p(c).edit().putString("app_bg_uri", uri).putBoolean("app_bg_video", isVideo).apply()
    fun getPopupBgUri(c: Context): String? = p(c).getString("popup_bg_uri", null)
    fun setPopupBg(c: Context, uri: String?) = p(c).edit().putString("popup_bg_uri", uri).apply()
    fun getCallBgBrightness(c: Context): Int = p(c).getInt("call_bg_brightness", 100).coerceIn(40, 180)
    fun setCallBgBrightness(c: Context, pct: Int) = p(c).edit().putInt("call_bg_brightness", pct.coerceIn(40, 180)).apply()
    fun getCustomRingtoneUri(c: Context): String? = p(c).getString("custom_ringtone_uri", null)
    fun getCustomRingtoneName(c: Context): String = p(c).getString("custom_ringtone_name", null)?.takeIf { it.isNotBlank() } ?: "Default System Ringtone"
    fun setCustomRingtone(c: Context, uri: String?, name: String?) {
        p(c).edit()
            .putString("custom_ringtone_uri", uri)
            .putString("custom_ringtone_name", name)
            .apply()
    }

    fun getBlockedNumbers(c: Context): MutableList<String> {
        val out = mutableListOf<String>()
        runCatching {
            val arr = JSONArray(p(c).getString("blocked_list", "[]") ?: "[]")
            for (i in 0 until arr.length()) out.add(arr.getString(i))
        }
        return out
    }

    fun isBlocked(c: Context, phone: String): Boolean {
        val norm = DialerLogic.normalizeNumber(phone)
        return norm.isNotEmpty() && getBlockedNumbers(c).any { DialerLogic.normalizeNumber(it) == norm }
    }

    fun addBlockedNumber(c: Context, phone: String) {
        val norm = DialerLogic.normalizeNumber(phone)
        if (norm.isEmpty() || isBlocked(c, norm)) return
        val list = getBlockedNumbers(c).apply { add(phone.trim()) }
        p(c).edit().putString("blocked_list", JSONArray(list).toString()).apply()
    }

    fun removeBlockedNumber(c: Context, phone: String) {
        val norm = DialerLogic.normalizeNumber(phone)
        val list = getBlockedNumbers(c).filterNot { DialerLogic.normalizeNumber(it) == norm }
        p(c).edit().putString("blocked_list", JSONArray(list).toString()).apply()
    }

    fun getFavorites(c: Context): MutableList<FavoriteItem> {
        val out = mutableListOf<FavoriteItem>()
        runCatching {
            val arr = JSONArray(p(c).getString("favorites_list", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(FavoriteItem(o.optString("n"), o.optString("p"), o.optString("u").ifBlank { null }))
            }
        }
        return out
    }

    fun isFavorite(c: Context, phone: String): Boolean {
        val norm = DialerLogic.normalizeNumber(phone)
        return norm.isNotEmpty() && getFavorites(c).any { DialerLogic.normalizeNumber(it.phone) == norm }
    }

    fun addFavorite(c: Context, item: FavoriteItem): Boolean {
        if (isFavorite(c, item.phone)) return false
        val list = getFavorites(c).apply { add(item) }
        saveFavorites(c, list)
        return true
    }

    fun removeFavorite(c: Context, phone: String) {
        val norm = DialerLogic.normalizeNumber(phone)
        saveFavorites(c, getFavorites(c).filterNot { DialerLogic.normalizeNumber(it.phone) == norm })
    }

    private fun saveFavorites(c: Context, list: List<FavoriteItem>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("n", it.name).put("p", it.phone).put("u", it.photoUri ?: ""))
        }
        p(c).edit().putString("favorites_list", arr.toString()).apply()
    }

    fun getSpeedDial(c: Context, digit: String): String = p(c).getString("speed_$digit", "") ?: ""
    fun setSpeedDial(c: Context, digit: String, phone: String) = p(c).edit().putString("speed_$digit", phone.trim()).apply()
}

// ============================================================================
// 3. UI HELPERS: AvatarHelper, ViewAnimHelper, GlassToast, GlassDialog
// ============================================================================
object AvatarHelper {
    private val ovalOutline = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setOval(0, 0, view.width, view.height)
        }
    }

    fun bind(iv: ImageView, tv: TextView, photoUri: String?, initial: String) {
        iv.outlineProvider = ovalOutline
        iv.clipToOutline = true
        iv.scaleType = ImageView.ScaleType.CENTER_CROP
        if (!photoUri.isNullOrBlank()) {
            try {
                iv.setImageURI(Uri.parse(photoUri))
                if (iv.drawable != null) {
                    iv.visibility = View.VISIBLE
                    tv.visibility = View.GONE
                    return
                }
            } catch (_: Exception) {
            }
        }
        iv.visibility = View.GONE
        tv.visibility = View.VISIBLE
        tv.text = initial
    }
}

object ViewAnimHelper {
    private val ease = PathInterpolator(0.2f, 0f, 0f, 1f)

    fun playTap(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        view.animate().cancel()
        view.animate().scaleX(0.96f).scaleY(0.96f).setDuration(65L).setInterpolator(ease)
            .withEndAction {
                view.animate().scaleX(1f).scaleY(1f).setDuration(120L).setInterpolator(ease).start()
            }.start()
    }

    @SuppressLint("ClickableViewAccessibility")
    fun attachSwipeToCall(cardView: View, isSwipeEnabled: () -> Boolean, onTap: () -> Unit, onSwipeCall: () -> Unit) {
        var downX = 0f
        var downY = 0f
        var swiping = false
        cardView.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = ev.rawX; downY = ev.rawY; swiping = false; true }
                MotionEvent.ACTION_MOVE -> {
                    if (!isSwipeEnabled()) return@setOnTouchListener false
                    val dx = ev.rawX - downX
                    val dy = ev.rawY - downY
                    if (!swiping && dx > 24f && abs(dx) > abs(dy) * 1.4f) {
                        swiping = true
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    if (swiping) {
                        val c = dx.coerceIn(0f, 220f)
                        v.translationX = c
                        v.alpha = 1f - c / 600f
                    }
                    swiping
                }
                MotionEvent.ACTION_UP -> {
                    if (swiping) {
                        val moved = v.translationX
                        v.animate().translationX(0f).alpha(1f).setDuration(180L).setInterpolator(ease).start()
                        if (moved >= 140f) {
                            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            onSwipeCall()
                        }
                        true
                    } else {
                        if (abs(ev.rawX - downX) < 18f && abs(ev.rawY - downY) < 18f) {
                            playTap(v)
                            onTap()
                        }
                        true
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (swiping) v.animate().translationX(0f).alpha(1f).setDuration(160L).start()
                    swiping = false
                    false
                }
                else -> false
            }
        }
    }
}

object GlassToast {
    private const val TAG = "single_glass_toast"
    private val handler = Handler(Looper.getMainLooper())
    private var runnable: Runnable? = null
    private val ease = PathInterpolator(0.2f, 0f, 0f, 1f)

    fun show(context: Context, message: CharSequence, longDuration: Boolean = false) {
        var ctx: Context? = context
        var act: Activity? = null
        while (ctx is ContextWrapper) {
            if (ctx is Activity) { act = ctx; break }
            ctx = ctx.baseContext
        }
        if (act == null || act.isFinishing || act.isDestroyed) {
            Toast.makeText(context.applicationContext, message, if (longDuration) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
            return
        }
        val activity = act
        activity.runOnUiThread {
            val root = activity.findViewById<ViewGroup>(android.R.id.content) ?: return@runOnUiThread
            root.findViewWithTag<View>(TAG)?.let { root.removeView(it) }
            runnable?.let { handler.removeCallbacks(it) }

            val v = LayoutInflater.from(activity).inflate(R.layout.view_glass_toast, root, false)
            v.tag = TAG
            val tv = v.findViewById<TextView>(R.id.tvGlassToastMessage)
            val glass = v.findViewById<LiquidGlassView>(R.id.glassToastContainer)
            tv.text = message
            val isCall = activity is IncomingCallActivity
            if (isCall) {
                glass.setGlassTint(Color.parseColor("#141824"), 0.78f)
                tv.setTextColor(Color.WHITE)
            }
            val d = activity.resources.displayMetrics.density
            val lp = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = ((if (isCall) 118 else 86) * d).toInt() }
            v.alpha = 0f
            v.translationY = 14f * d
            root.addView(v, lp)
            v.animate().alpha(1f).translationY(0f).setDuration(180L).setInterpolator(ease).start()

            val r = Runnable {
                v.animate().alpha(0f).translationY(10f * d).setDuration(160L)
                    .withEndAction { (v.parent as? ViewGroup)?.removeView(v) }.start()
            }
            runnable = r
            handler.postDelayed(r, if (longDuration) 2800L else 1900L)
        }
    }
}

object GlassDialog {
    class Builder(private val context: Context) {
        private var title: CharSequence? = null
        private var message: CharSequence? = null
        private var customView: View? = null
        private var items: Array<out CharSequence>? = null
        private var itemsListener: ((DialogInterface, Int) -> Unit)? = null
        private var singleItems: Array<out CharSequence>? = null
        private var singleChecked = -1
        private var singleListener: ((DialogInterface, Int) -> Unit)? = null
        private var multiItems: Array<out CharSequence>? = null
        private var multiChecked: BooleanArray? = null
        private var multiListener: ((DialogInterface, Int, Boolean) -> Unit)? = null
        private var posText: CharSequence? = null
        private var posListener: ((DialogInterface, Int) -> Unit)? = null
        private var negText: CharSequence? = null
        private var negListener: ((DialogInterface, Int) -> Unit)? = null

        fun setTitle(t: CharSequence?) = apply { title = t }
        fun setMessage(m: CharSequence?) = apply { message = m }
        fun setView(v: View) = apply { customView = v }
        fun setItems(arr: Array<out CharSequence>, l: (DialogInterface, Int) -> Unit) = apply { items = arr; itemsListener = l }
        fun setSingleChoiceItems(arr: Array<out CharSequence>, checked: Int, l: (DialogInterface, Int) -> Unit) = apply {
            singleItems = arr; singleChecked = checked; singleListener = l
        }
        fun setMultiChoiceItems(arr: Array<out CharSequence>, checked: BooleanArray, l: (DialogInterface, Int, Boolean) -> Unit) = apply {
            multiItems = arr; multiChecked = checked; multiListener = l
        }
        fun setPositiveButton(t: CharSequence, l: ((DialogInterface, Int) -> Unit)? = null) = apply { posText = t; posListener = l }
        fun setNegativeButton(t: CharSequence, l: ((DialogInterface, Int) -> Unit)? = null) = apply { negText = t; negListener = l }

        fun show(): Dialog {
            val dialog = Dialog(context)
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val root = LayoutInflater.from(context).inflate(R.layout.view_glass_dialog, null)
            dialog.setContentView(root)
            dialog.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setGravity(Gravity.CENTER)
                setDimAmount(0.36f)
            }
            val d = context.resources.displayMetrics.density
            val dp = { v: Int -> (v * d).toInt() }
            val tvTitle = root.findViewById<TextView>(R.id.tvGlassDialogTitle)
            val tvMsg = root.findViewById<TextView>(R.id.tvGlassDialogMessage)
            val scroll = root.findViewById<ScrollView>(R.id.scrollGlassDialogBody)
            val body = root.findViewById<LinearLayout>(R.id.glassDialogBodyContainer)
            val btnBar = root.findViewById<LinearLayout>(R.id.glassDialogButtons)
            val btnPos = root.findViewById<TextView>(R.id.btnGlassPositive)
            val btnNeg = root.findViewById<TextView>(R.id.btnGlassNegative)

            if (!title.isNullOrBlank()) { tvTitle.text = title; tvTitle.visibility = View.VISIBLE }
            if (!message.isNullOrBlank()) { tvMsg.text = message; tvMsg.visibility = View.VISIBLE }
            var hasBody = false
            customView?.let { cv -> (cv.parent as? ViewGroup)?.removeView(cv); body.addView(cv); hasBody = true }
            items?.let { arr ->
                hasBody = true
                arr.forEachIndexed { i, label ->
                    body.addView(TextView(context).apply {
                        text = label
                        textSize = 14.5f
                        setTextColor(context.getColor(R.color.text_primary))
                        setBackgroundResource(R.drawable.bg_frosted_chip)
                        setPadding(dp(16), dp(12), dp(16), dp(12))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                        setOnClickListener { ViewAnimHelper.playTap(it); itemsListener?.invoke(dialog, i); dialog.dismiss() }
                    })
                }
            }
            singleItems?.let { arr ->
                hasBody = true
                val rbs = mutableListOf<RadioButton>()
                arr.forEachIndexed { i, label ->
                    val rb = RadioButton(context).apply {
                        text = label; textSize = 14.5f; isChecked = i == singleChecked
                        setTextColor(context.getColor(R.color.text_primary))
                        setBackgroundResource(R.drawable.bg_frosted_chip)
                        setPadding(dp(12), dp(10), dp(14), dp(10))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                    }
                    rbs.add(rb)
                    rb.setOnClickListener { rbs.forEachIndexed { j, o -> o.isChecked = j == i }; singleListener?.invoke(dialog, i) }
                    body.addView(rb)
                }
            }
            multiItems?.let { arr ->
                hasBody = true
                val chk = multiChecked ?: BooleanArray(arr.size)
                arr.forEachIndexed { i, label ->
                    body.addView(CheckBox(context).apply {
                        text = label; textSize = 14.5f; isChecked = i < chk.size && chk[i]
                        setTextColor(context.getColor(R.color.text_primary))
                        setBackgroundResource(R.drawable.bg_frosted_chip)
                        setPadding(dp(12), dp(10), dp(14), dp(10))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                        setOnCheckedChangeListener { _, c -> if (i < chk.size) chk[i] = c; multiListener?.invoke(dialog, i, c) }
                    })
                }
            }
            if (hasBody) scroll.visibility = View.VISIBLE
            var hasBtn = false
            if (!negText.isNullOrBlank()) {
                btnNeg.text = negText; btnNeg.visibility = View.VISIBLE; hasBtn = true
                btnNeg.setOnClickListener { negListener?.invoke(dialog, DialogInterface.BUTTON_NEGATIVE); dialog.dismiss() }
            }
            if (!posText.isNullOrBlank()) {
                btnPos.text = posText; btnPos.visibility = View.VISIBLE; hasBtn = true
                btnPos.setOnClickListener { posListener?.invoke(dialog, DialogInterface.BUTTON_POSITIVE); dialog.dismiss() }
            }
            if (hasBtn) btnBar.visibility = View.VISIBLE
            dialog.show()
            return dialog
        }
    }
}

// ============================================================================
// 4. CALLING, PERMISSIONS, TELECOM & ASYNC DATA LOADER (DialerLogic)
// ============================================================================
object DialerLogic {
    const val REQ_CALL_PHONE = 4101
    const val REQ_ESSENTIAL = 4102
    const val REQ_DEFAULT_DIALER = 4103

    private val bgExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var toneGenerator: ToneGenerator? = null
    private var pendingNumber: String? = null
    private var pendingName = ""
    private var pendingPhoto: String? = null
    private var promptedPerms = false
    private var promptedDefault = false

    @Volatile var cachedCalls: List<CallLogItem> = emptyList()
    @Volatile var cachedContacts: List<ContactItem> = emptyList()

    fun normalizeNumber(raw: String): String = buildString {
        for (c in raw) if (c.isDigit() || c == '+' || c == '*' || c == '#') append(c)
    }

    fun isValidDialableNumber(raw: String): Boolean {
        val n = normalizeNumber(raw)
        return n.isNotEmpty() && n.any { it.isDigit() || it == '*' || it == '#' }
    }

    fun formatForDisplay(raw: String): String {
        if (raw.length <= 4 || raw.contains('*') || raw.contains('#')) return raw
        val d = raw.filter { it.isDigit() }
        if (raw.startsWith("+91") && d.length == 12) return "+91 ${d.substring(2, 7)} ${d.substring(7)}"
        if (d.length == 10 && !raw.startsWith("+")) return "${d.substring(0, 5)} ${d.substring(5)}"
        return raw
    }

    fun formatTimestamp(ts: Long): String {
        val now = Calendar.getInstance()
        val cal = Calendar.getInstance().apply { timeInMillis = ts }
        val sameYear = now.get(Calendar.YEAR) == cal.get(Calendar.YEAR)
        val dayDiff = now.get(Calendar.DAY_OF_YEAR) - cal.get(Calendar.DAY_OF_YEAR)
        return when {
            sameYear && dayDiff == 0 -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ts))
            sameYear && dayDiff == 1 -> "Yesterday"
            else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(ts))
        }
    }

    fun vibrateShort(c: Context, durationMs: Long = 25L) {
        runCatching {
            @Suppress("DEPRECATION")
            val v = c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (v != null && v.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) v.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
                else @Suppress("DEPRECATION") v.vibrate(durationMs)
            }
        }
    }

    fun playKeyFeedback(c: Context, key: String) {
        if (ThemeManager.isVibrationEnabled(c)) {
            runCatching {
                @Suppress("DEPRECATION")
                val v = c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (v != null && v.hasVibrator()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) v.vibrate(VibrationEffect.createOneShot(16L, VibrationEffect.DEFAULT_AMPLITUDE))
                    else @Suppress("DEPRECATION") v.vibrate(16L)
                }
            }
        }
        if (ThemeManager.isSoundEnabled(c)) {
            val tone = when (key) {
                "0" -> ToneGenerator.TONE_DTMF_0; "1" -> ToneGenerator.TONE_DTMF_1; "2" -> ToneGenerator.TONE_DTMF_2
                "3" -> ToneGenerator.TONE_DTMF_3; "4" -> ToneGenerator.TONE_DTMF_4; "5" -> ToneGenerator.TONE_DTMF_5
                "6" -> ToneGenerator.TONE_DTMF_6; "7" -> ToneGenerator.TONE_DTMF_7; "8" -> ToneGenerator.TONE_DTMF_8
                "9" -> ToneGenerator.TONE_DTMF_9; "*" -> ToneGenerator.TONE_DTMF_S; "#" -> ToneGenerator.TONE_DTMF_P
                else -> ToneGenerator.TONE_DTMF_0
            }
            runCatching {
                if (toneGenerator == null) toneGenerator = ToneGenerator(AudioManager.STREAM_DTMF, 65)
                toneGenerator?.startTone(tone, 95)
            }
        }
    }

    fun ensureEssentialPermissions(activity: Activity) {
        if (promptedPerms) return
        promptedPerms = true
        val perms = mutableListOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.WRITE_CALL_LOG,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.RECORD_AUDIO
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) perms.add(Manifest.permission.ANSWER_PHONE_CALLS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = perms.filter { activity.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) activity.requestPermissions(missing.toTypedArray(), REQ_ESSENTIAL)
    }

    fun isDefaultDialer(c: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = c.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleHeld(RoleManager.ROLE_DIALER)) return@runCatching true
        }
        (c.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager)?.defaultDialerPackage == c.packageName
    }.getOrDefault(false)

    fun requestDefaultDialer(activity: Activity, silentIfDefault: Boolean = false) {
        if (silentIfDefault && promptedDefault) return
        if (isDefaultDialer(activity)) {
            if (!silentIfDefault) GlassToast.show(activity, "Already set as Default Phone App")
            return
        }
        promptedDefault = true
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = activity.getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                    @Suppress("DEPRECATION")
                    activity.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER), REQ_DEFAULT_DIALER)
                    return
                }
            }
            @Suppress("DEPRECATION")
            val i = Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).putExtra(
                TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, activity.packageName
            )
            activity.startActivity(i)
        }.onFailure {
            if (!silentIfDefault) GlassToast.show(activity, "Open Settings > Default apps > Phone app", true)
        }
    }

    fun initiateCall(context: Context, rawNumber: String, name: String = "", photoUri: String? = null) {
        val number = normalizeNumber(rawNumber)
        if (!isValidDialableNumber(number)) {
            GlassToast.show(context, "Enter a valid phone number")
            return
        }
        if (ThemeManager.isBlocked(context, number)) {
            GlassDialog.Builder(context)
                .setTitle("Blocked Number")
                .setMessage("$number is blocked. Call anyway?")
                .setPositiveButton("Call Anyway") { _, _ -> proceedCall(context, number, name, photoUri) }
                .setNegativeButton("Cancel")
                .show()
            return
        }
        proceedCall(context, number, name, photoUri)
    }

    private fun proceedCall(context: Context, number: String, name: String, photoUri: String?) {
        if (ThemeManager.isSwipeConfirmCallEnabled(context)) {
            val i = Intent(context, IncomingCallActivity::class.java).apply {
                putExtra(IncomingCallActivity.EXTRA_NAME, name)
                putExtra(IncomingCallActivity.EXTRA_PHONE, number)
                putExtra(IncomingCallActivity.EXTRA_PHOTO_URI, photoUri)
                putExtra(IncomingCallActivity.EXTRA_MODE, IncomingCallActivity.MODE_INCOMING)
                putExtra(IncomingCallActivity.EXTRA_FROM_TELECOM, false)
            }
            context.startActivity(i)
            return
        }
        placeRealCallNow(context, number, name, photoUri)
    }

    fun placeRealCallNow(context: Context, rawNumber: String, name: String = "", photoUri: String? = null) {
        val number = normalizeNumber(rawNumber)
        if (!isValidDialableNumber(number)) {
            GlassToast.show(context, "Enter a valid phone number")
            return
        }
        if (context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            pendingNumber = number; pendingName = name; pendingPhoto = photoUri
            if (context is Activity) {
                context.requestPermissions(arrayOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE), REQ_CALL_PHONE)
                GlassToast.show(context, "Allow Phone permission to place call")
            } else {
                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            return
        }
        runCatching {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            if (tm != null) {
                tm.placeCall(Uri.fromParts("tel", number, null), Bundle())
                return
            }
        }
        runCatching {
            val i = Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(number)))
            if (context !is Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(i)
        }.onFailure {
            GlassToast.show(context, "Unable to place call. Check SIM or permissions.")
        }
    }

    fun handleCallPermissionResult(activity: Activity, reqCode: Int, results: IntArray): Boolean {
        if (reqCode != REQ_CALL_PHONE) return false
        val num = pendingNumber; pendingNumber = null
        if (results.isNotEmpty() && results[0] == PackageManager.PERMISSION_GRANTED && !num.isNullOrEmpty()) {
            placeRealCallNow(activity, num, pendingName, pendingPhoto)
        } else {
            GlassToast.show(activity, "Phone Call permission is required")
        }
        return true
    }

    fun loadCallLogAsync(context: Context, onLoaded: (List<CallLogItem>) -> Unit) {
        val app = context.applicationContext
        bgExecutor.execute {
            val list = mutableListOf<CallLogItem>()
            if (app.checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED) {
                runCatching {
                    val proj = arrayOf(CallLog.Calls._ID, CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.TYPE, CallLog.Calls.CACHED_PHOTO_URI)
                    app.contentResolver.query(CallLog.Calls.CONTENT_URI, proj, null, null, "${CallLog.Calls.DATE} DESC")?.use { cur ->
                        var count = 0
                        while (cur.moveToNext() && count < 150) {
                            val type = when (cur.getInt(4)) {
                                CallLog.Calls.MISSED_TYPE -> CallType.MISSED
                                CallLog.Calls.INCOMING_TYPE -> CallType.INCOMING
                                else -> CallType.OUTGOING
                            }
                            list.add(CallLogItem(cur.getString(0) ?: "", cur.getString(1) ?: "", cur.getString(2) ?: "", cur.getLong(3), type, cur.getString(5)))
                            count++
                        }
                    }
                }
            }
            cachedCalls = list
            mainHandler.post { onLoaded(list) }
        }
    }

    fun loadContactsAsync(context: Context, onLoaded: (List<ContactItem>) -> Unit) {
        val app = context.applicationContext
        bgExecutor.execute {
            val map = LinkedHashMap<String, ContactItem>()
            if (app.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                runCatching {
                    val proj = arrayOf(
                        ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER,
                        ContactsContract.CommonDataKinds.Phone.PHOTO_URI
                    )
                    app.contentResolver.query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI, proj, null, null,
                        "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
                    )?.use { cur ->
                        while (cur.moveToNext()) {
                            val id = cur.getString(0) ?: continue
                            val name = cur.getString(1)?.trim().orEmpty()
                            val phone = cur.getString(2)?.trim().orEmpty()
                            if (name.isEmpty() || phone.isEmpty()) continue
                            val key = "${name.lowercase()}_${normalizeNumber(phone)}"
                            if (!map.containsKey(key)) {
                                map[key] = ContactItem(id, name, phone, cur.getString(3))
                            }
                        }
                    }
                }
            }
            val list = map.values.toList()
            cachedContacts = list
            mainHandler.post { onLoaded(list) }
        }
    }
}

// ============================================================================
// 5. LIVE CALL NOTIFICATION + RECEIVER + INCALL SERVICE
// ============================================================================
object CustomRingtonePlayer {
    private var mediaPlayer: MediaPlayer? = null
    private var fallbackRingtone: Ringtone? = null
    @Volatile var isPlaying: Boolean = false
        private set

    fun startForIncomingCall(c: Context) {
        val uriStr = ThemeManager.getCustomRingtoneUri(c) ?: return
        val am = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am != null && am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        playInternal(c.applicationContext, uriStr, loop = true)
    }

    fun preview(c: Context, uriStr: String): Boolean {
        if (isPlaying) {
            stop()
            return false
        }
        playInternal(c.applicationContext, uriStr, loop = false)
        return isPlaying
    }

    private fun playInternal(appCtx: Context, uriStr: String, loop: Boolean) {
        stop()
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return
        val startedMp = runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(appCtx, uri)
                isLooping = loop
                setOnCompletionListener {
                    if (!loop) stop()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            isPlaying = true
            true
        }.getOrDefault(false)

        if (!startedMp) {
            runCatching {
                val rt = RingtoneManager.getRingtone(appCtx, uri)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    rt?.isLooping = loop
                }
                rt?.play()
                fallbackRingtone = rt
                isPlaying = rt != null
            }
        }
    }

    fun stop() {
        isPlaying = false
        runCatching {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
        mediaPlayer = null
        runCatching { fallbackRingtone?.stop() }
        fallbackRingtone = null
    }
}

/**
 * Centralized motion design tokens for the ColorOS 17 + iOS-inspired Call UI motion system.
 * All entrance, exit, and lower-border full-screen expansion phases derive from these shared tokens
 * and automatically respect Android's Settings.Global.ANIMATOR_DURATION_SCALE (reduced/disabled motion).
 */
/**
 * Reusable zero-allocation ViewOutlineProvider for 90 Hz / 120 Hz smooth corner-radius morphing.
 * Updates radius in place and invalidates outline without allocating per-frame objects.
 */
class DynamicRoundOutlineProvider(var radiusPx: Float) : ViewOutlineProvider() {
    override fun getOutline(view: View, outline: Outline) {
        outline.setRoundRect(0, 0, view.width, view.height, radiusPx.coerceAtLeast(0f))
    }
}

object CallMotionTokens {
    const val PRESS_DOWN_MS = 60L
    const val PRESS_RELEASE_MS = 95L
    const val POPUP_ENTER_DURATION = 340L
    const val POPUP_EXIT_DURATION = 260L
    const val EXTEND_DURATION = 420L
    const val REVERSE_EXTEND_DURATION = 360L
    const val ACCEPT_COMMIT_DURATION = 340L
    const val DECLINE_DISMISS_DURATION = 300L

    const val POPUP_CORNER_DP = 24f
    const val CAPSULE_CORNER_DP = 36f

    val primaryEaseOut = PathInterpolator(0.20f, 1.0f, 0.30f, 1.0f)
    val secondaryEaseInOut = PathInterpolator(0.38f, 0.0f, 0.22f, 1.0f)

    fun getAnimatorScale(c: Context): Float = runCatching {
        Settings.Global.getFloat(c.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f).coerceAtLeast(0f)

    fun isMotionDisabled(c: Context): Boolean = getAnimatorScale(c) <= 0.01f

    fun phaseProgress(masterT: Float, start: Float, end: Float): Float {
        if (end <= start) return if (masterT >= end) 1f else 0f
        return ((masterT - start) / (end - start)).coerceIn(0f, 1f)
    }
}

enum class CallUiState {
    IDLE,
    INCOMING_POPUP_ENTERING,
    INCOMING_POPUP_VISIBLE,
    POPUP_EXPANDING_TO_FULLSCREEN,
    FULLSCREEN_INCOMING,
    COLLAPSING_TO_POPUP,
    ANSWER_REQUESTED,
    ANSWER_EXIT_ANIMATING,
    ONGOING_CALL,
    DECLINE_REQUESTED,
    DECLINE_EXIT_ANIMATING,
    EXTERNAL_DISMISS_ANIMATING,
    CLEANUP
}

object CallPresentationCoordinator {
    private const val TAG = "PremiumDialerCallUI"
    private const val DEBUG_LOGS = false

    @Volatile var state: CallUiState = CallUiState.IDLE
        private set
    @Volatile var activeSessionId: Long = 0L
        private set
    @Volatile var activeTransitionToken: Long = 0L
        private set

    @Volatile var lastKnownPopupScreenRect: RectF? = null

    @Volatile var tapT0Ns: Long = 0L
    @Volatile var tapT1Ns: Long = 0L
    @Volatile var tapT2Ns: Long = 0L
    @Volatile var tapT3Ns: Long = 0L
    @Volatile var tapT4Ns: Long = 0L
    @Volatile var tapT5Ns: Long = 0L
    @Volatile var tapT6Ns: Long = 0L

    private var frameMonitorActive = false
    private var lastFrameNs = 0L
    private var frameCount = 0
    private var jankFrames90Hz = 0
    private var maxFrameMs = 0.0
    private var monitorLabel = ""
    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!frameMonitorActive) return
            if (lastFrameNs > 0L) {
                val dtMs = (frameTimeNanos - lastFrameNs) / 1_000_000.0
                frameCount++
                if (dtMs > maxFrameMs) maxFrameMs = dtMs
                if (dtMs > 12.2) jankFrames90Hz++
            }
            lastFrameNs = frameTimeNanos
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun startFramePacingMonitor(label: String) {
        if (!DEBUG_LOGS) return
        stopFramePacingMonitor()
        monitorLabel = label
        frameMonitorActive = true
        lastFrameNs = 0L
        frameCount = 0
        jankFrames90Hz = 0
        maxFrameMs = 0.0
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    fun stopFramePacingMonitor() {
        if (!frameMonitorActive) return
        frameMonitorActive = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        if (DEBUG_LOGS && frameCount > 0) {
            logEvent(
                "FRAME_PACING_90HZ",
                "label=$monitorLabel frames=$frameCount over12ms=$jankFrames90Hz maxFrameMs=${String.format(Locale.US, "%.2f", maxFrameMs)}"
            )
        }
    }

    fun nowMs(): Long = SystemClock.elapsedRealtime()

    fun log(msg: String) {
        if (DEBUG_LOGS) {
            Log.d(TAG, "[t=${nowMs()}ms s=$activeSessionId tr=$activeTransitionToken state=$state] $msg")
        }
    }

    fun logEvent(event: String, detail: String = "") {
        if (DEBUG_LOGS) {
            val suffix = if (detail.isNotEmpty()) " $detail" else ""
            Log.d(TAG, "[t=${nowMs()}ms s=$activeSessionId tr=$activeTransitionToken state=$state] $event$suffix")
        }
    }

    fun resetLatencyTrace(t0Ns: Long) {
        tapT0Ns = t0Ns; tapT1Ns = 0L; tapT2Ns = 0L; tapT3Ns = 0L; tapT4Ns = 0L; tapT5Ns = 0L; tapT6Ns = 0L
    }

    fun logLatencySummary() {
        if (!DEBUG_LOGS || tapT0Ns <= 0L) return
        fun deltaMs(ts: Long): String = if (ts >= tapT0Ns) String.format(Locale.US, "%.2fms", (ts - tapT0Ns) / 1_000_000.0) else "n/a"
        logEvent(
            "EXPANSION_LATENCY_SUMMARY",
            "T1_accept=${deltaMs(tapT1Ns)} T2_bounds=${deltaMs(tapT2Ns)} T3_animStart=${deltaMs(tapT3Ns)} " +
                "T4_firstFrame=${deltaMs(tapT4Ns)} T5_destReady=${deltaMs(tapT5Ns)} T6_done=${deltaMs(tapT6Ns)}"
        )
    }

    fun isExitAnimating(): Boolean =
        state == CallUiState.ANSWER_EXIT_ANIMATING ||
        state == CallUiState.DECLINE_EXIT_ANIMATING ||
        state == CallUiState.EXTERNAL_DISMISS_ANIMATING

    fun isActionOrExitInProgress(): Boolean =
        state == CallUiState.ANSWER_REQUESTED ||
        state == CallUiState.DECLINE_REQUESTED ||
        isExitAnimating()

    fun startNewSession(): Long {
        val next = ++activeSessionId
        activeTransitionToken = 0L
        lastKnownPopupScreenRect = null
        state = CallUiState.IDLE
        logEvent("SESSION_START", "session=$next")
        return next
    }

    fun transitionTo(newState: CallUiState, reason: String, sessionId: Long = activeSessionId): Boolean {
        if (sessionId != activeSessionId && newState != CallUiState.IDLE && newState != CallUiState.CLEANUP) {
            logEvent("STALE_CALLBACK_IGNORED", "target=$newState reason=$reason staleSession=$sessionId")
            return false
        }
        val prev = state
        if (prev == newState) return true
        state = newState
        log("state $prev -> $newState ($reason)")
        return true
    }

    fun beginPopupExpand(): Long {
        if (state != CallUiState.INCOMING_POPUP_ENTERING &&
            state != CallUiState.INCOMING_POPUP_VISIBLE &&
            state != CallUiState.COLLAPSING_TO_POPUP
        ) {
            logEvent("STALE_CALLBACK_IGNORED", "beginPopupExpand in state=$state")
            return 0L
        }
        val token = ++activeTransitionToken
        state = CallUiState.POPUP_EXPANDING_TO_FULLSCREEN
        logEvent("POPUP_TAP_ACCEPTED", "token=$token")
        return token
    }

    fun beginCollapseToPopup(): Long {
        if (state != CallUiState.FULLSCREEN_INCOMING && state != CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
            logEvent("STALE_CALLBACK_IGNORED", "beginCollapseToPopup in state=$state")
            return 0L
        }
        val token = ++activeTransitionToken
        state = CallUiState.COLLAPSING_TO_POPUP
        logEvent("BACK_COLLAPSE_START", "token=$token")
        return token
    }

    fun completeCollapseToPopup(token: Long) {
        if (token == activeTransitionToken && state == CallUiState.COLLAPSING_TO_POPUP) {
            state = CallUiState.INCOMING_POPUP_VISIBLE
            stopFramePacingMonitor()
            logEvent("BACK_COLLAPSE_END", "token=$token")
        }
    }

    fun onActivityFirstFrameTakeover(token: Long) {
        log("onActivityFirstFrameTakeover token=$token")
        if (token != 0L && token == activeTransitionToken && state == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
            FloatingCallPopupManager.detachForSeamlessTakeover(token)
        }
    }

    fun completePopupExpand(token: Long) {
        if (token == activeTransitionToken && state == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
            state = CallUiState.FULLSCREEN_INCOMING
            tapT6Ns = SystemClock.elapsedRealtimeNanos()
            stopFramePacingMonitor()
            logEvent("EXPANSION_END", "token=$token")
            logLatencySummary()
        }
    }

    fun resetToIdleIfNotExiting(reason: String) {
        if (isExitAnimating()) return
        state = CallUiState.IDLE
        activeTransitionToken = 0L
        stopFramePacingMonitor()
    }

    fun forceIdle(reason: String) {
        state = CallUiState.IDLE
        activeTransitionToken = 0L
        stopFramePacingMonitor()
    }
}

object FloatingCallPopupManager {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val bgExecutor = Executors.newSingleThreadExecutor()
    private val actionAnimController = PopupActionAnimationController()

    private var windowManager: WindowManager? = null
    private var popupView: View? = null
    private var attachedSessionId: Long = 0L
    private var currentTitle: String = ""
    private var takeoverWatchdog: Runnable? = null

    private var cachedAvatarUri: String? = null
    private var cachedAvatarBmp: Bitmap? = null
    private var cachedBgUri: String? = null
    private var cachedBgBmp: Bitmap? = null
    private val tmpScreenLoc = IntArray(2)

    @Volatile var isShowing: Boolean = false
        private set
    @Volatile private var showGeneration: Long = 0L
    @Volatile private var actionHandled: Boolean = false
    @Volatile private var pendingTakeoverToken: Long = 0L
    @Volatile private var exitAnimRunning: Boolean = false

    fun canShowOverlay(c: Context): Boolean = runCatching { Settings.canDrawOverlays(c) }.getOrDefault(false)
    fun isExitAnimationRunning(): Boolean = exitAnimRunning || CallPresentationCoordinator.isExitAnimating()

    fun getCurrentLivePopupScreenRect(): RectF? {
        val v = popupView ?: return null
        val anchor = v.findViewById<View>(R.id.floatingPopupGlass) ?: v.findViewById<View>(R.id.floatingPopupBody) ?: v
        if (anchor.width <= 0 || anchor.height <= 0) return null
        anchor.getLocationOnScreen(tmpScreenLoc)
        val sx = anchor.scaleX.coerceIn(0.4f, 1.8f)
        val sy = anchor.scaleY.coerceIn(0.4f, 1.8f)
        val w = (anchor.width * sx).coerceAtLeast(1f)
        val h = (anchor.height * sy).coerceAtLeast(1f)
        val rect = RectF(tmpScreenLoc[0].toFloat(), tmpScreenLoc[1].toFloat(), tmpScreenLoc[0] + w, tmpScreenLoc[1] + h)
        CallPresentationCoordinator.lastKnownPopupScreenRect = RectF(rect)
        return rect
    }

    fun setReverseTakeoverAlpha(alpha: Float) {
        val v = popupView ?: return
        val card = v.findViewById<View>(R.id.floatingPopupGlass) ?: v
        card.alpha = alpha.coerceIn(0f, 1f)
    }

    fun finalizeReverseTakeoverInteractive() {
        val v = popupView ?: return
        val card = v.findViewById<View>(R.id.floatingPopupGlass) ?: v
        card.alpha = 1f
        v.findViewById<View>(R.id.floatingPopupBody)?.isEnabled = true
        v.findViewById<View>(R.id.btnFloatAnswer)?.isEnabled = true
        v.findViewById<View>(R.id.btnFloatDecline)?.isEnabled = true
        actionHandled = false
        getCurrentLivePopupScreenRect()
    }

    private fun cancelWatchdog() {
        takeoverWatchdog?.let { mainHandler.removeCallbacks(it) }
        takeoverWatchdog = null
    }

    private fun measureStatusBarHeight(c: Context, root: View? = null): Int {
        val density = c.resources.displayMetrics.density
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && root != null) {
            val top = runCatching { root.rootWindowInsets?.getInsets(WindowInsets.Type.statusBars())?.top ?: 0 }.getOrDefault(0)
            if (top > 0) return top
        }
        return runCatching {
            val rid = c.resources.getIdentifier("status_bar_height", "dimen", "android")
            if (rid > 0) c.resources.getDimensionPixelSize(rid) else (28 * density).toInt()
        }.getOrDefault((28 * density).toInt())
    }

    private fun computeCenteredFocalX(v: View): Float {
        val dm = v.resources.displayMetrics
        var safeLeft = 0f
        var safeRight = 0f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                v.rootWindowInsets?.displayCutout?.let { dc ->
                    safeLeft = dc.safeInsetLeft.toFloat()
                    safeRight = dc.safeInsetRight.toFloat()
                }
            }
        }
        return safeLeft + (dm.widthPixels - safeLeft - safeRight) * 0.5f
    }

    fun showImmediateForReverseTakeover(
        c: Context,
        sessionId: Long,
        name: String,
        number: String,
        photoUri: String?,
        initialAlpha: Float = 1f
    ): Boolean {
        if (!canShowOverlay(c) || !DialerInCallService.isIncomingRingingActive() || DialerInCallService.isDeviceLockedOrScreenOff(c)) {
            return false
        }
        val ok = attachPopupInternal(c, sessionId, name, number, photoUri, skipEntrance = true, initialAlpha = initialAlpha)
        if (ok && initialAlpha < 0.99f) {
            popupView?.let { v ->
                v.findViewById<View>(R.id.floatingPopupBody)?.isEnabled = true
                v.findViewById<View>(R.id.btnFloatAnswer)?.isEnabled = false
                v.findViewById<View>(R.id.btnFloatDecline)?.isEnabled = false
            }
        }
        return ok
    }

    fun show(c: Context, sessionId: Long, name: String, number: String, photoUri: String?): Boolean {
        val st = CallPresentationCoordinator.state
        if (!canShowOverlay(c) ||
            IncomingCallActivity.isUiVisible ||
            DialerInCallService.isDeviceLockedOrScreenOff(c) ||
            !DialerInCallService.isIncomingRingingActive() ||
            st == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN ||
            st == CallUiState.FULLSCREEN_INCOMING ||
            st == CallUiState.COLLAPSING_TO_POPUP ||
            st == CallUiState.ONGOING_CALL ||
            CallPresentationCoordinator.isActionOrExitInProgress()
        ) {
            return false
        }

        val formattedNum = if (number.isNotBlank()) DialerLogic.formatForDisplay(number) else "Incoming Call"
        val title = if (name.isNotBlank() && name != number) name else formattedNum

        if (isShowing && popupView != null && attachedSessionId == sessionId) {
            mainHandler.post {
                val v = popupView ?: return@post
                if (attachedSessionId != sessionId) return@post
                if (currentTitle != title) {
                    currentTitle = title
                    v.findViewById<TextView>(R.id.tvFloatCallerName)?.text = title
                }
            }
            return true
        }

        val gen = ++showGeneration
        CallPresentationCoordinator.transitionTo(CallUiState.INCOMING_POPUP_ENTERING, "popup.show", sessionId)
        mainHandler.post {
            if (gen != showGeneration ||
                sessionId != CallPresentationCoordinator.activeSessionId ||
                CallPresentationCoordinator.state != CallUiState.INCOMING_POPUP_ENTERING ||
                IncomingCallActivity.isUiVisible ||
                DialerInCallService.isDeviceLockedOrScreenOff(c) ||
                !DialerInCallService.isIncomingRingingActive()
            ) {
                return@post
            }
            attachPopupInternal(c, sessionId, name, number, photoUri, skipEntrance = false, initialAlpha = 1f)
        }
        return true
    }

    private fun attachPopupInternal(
        c: Context,
        sessionId: Long,
        name: String,
        number: String,
        photoUri: String?,
        skipEntrance: Boolean,
        initialAlpha: Float
    ): Boolean {
        if (popupView != null) detachImmediateInternal("replace_stale_session")
        val formattedNum = if (number.isNotBlank()) DialerLogic.formatForDisplay(number) else "Incoming Call"
        val title = if (name.isNotBlank() && name != number) name else formattedNum

        return runCatching {
            val appCtx = c.applicationContext
            val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return false
            val density = appCtx.resources.displayMetrics.density
            val themed = ContextThemeWrapper(appCtx, R.style.Theme_PremiumDialer)
            val v = LayoutInflater.from(themed).inflate(R.layout.view_floating_call_popup, null)
            CallPresentationCoordinator.logEvent("POPUP_CREATED", "session=$sessionId skipEntrance=$skipEntrance")

            val cardWrap = v.findViewById<View>(R.id.floatingPopupGlass)
            val floatBody = v.findViewById<View>(R.id.floatingPopupBody)
            val floatScrim = v.findViewById<View>(R.id.floatingPopupScrim)
            val lowerCue = v.findViewById<View>(R.id.floatingLowerEdgeCue)
            val blueMorphOverlay = v.findViewById<View>(R.id.floatingAnswerBlueMorphOverlay)
            val avatarWrap = v.findViewById<View>(R.id.floatingAvatarWrap)
            val callerNameTv = v.findViewById<TextView>(R.id.tvFloatCallerName)
            val btnRow = v.findViewById<View>(R.id.floatingBtnRow)
            val tvInit = v.findViewById<TextView>(R.id.tvFloatInitial)
            val ivAv = v.findViewById<ImageView>(R.id.ivFloatAvatar)
            val btnDecline = v.findViewById<View>(R.id.btnFloatDecline)
            val btnAnswer = v.findViewById<View>(R.id.btnFloatAnswer)

            actionAnimController.attachRoundOutline(floatBody, CallMotionTokens.POPUP_CORNER_DP * density)
            floatBody?.setBackgroundResource(R.drawable.bg_notif_liquid_glass)
            floatScrim?.background = null
            blueMorphOverlay?.visibility = View.GONE
            blueMorphOverlay?.alpha = 0f

            currentTitle = title
            callerNameTv?.text = title
            val ch = title.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
            tvInit?.text = ch
            tvInit?.visibility = View.VISIBLE
            ivAv?.visibility = View.GONE

            val popupBgUri = ThemeManager.getPopupBgUri(appCtx)
            if (!photoUri.isNullOrBlank() && photoUri == cachedAvatarUri && cachedAvatarBmp != null) {
                ivAv?.setImageBitmap(cachedAvatarBmp); ivAv?.visibility = View.VISIBLE; tvInit?.visibility = View.GONE
            } else if (!photoUri.isNullOrBlank()) {
                bgExecutor.execute {
                    val bmp = CallNotificationManager.loadCircularAvatar(appCtx, photoUri)
                    if (bmp != null) {
                        cachedAvatarUri = photoUri; cachedAvatarBmp = bmp
                        mainHandler.post {
                            if (popupView === v && attachedSessionId == sessionId) {
                                ivAv?.setImageBitmap(bmp); ivAv?.visibility = View.VISIBLE; tvInit?.visibility = View.GONE
                            }
                        }
                    }
                }
            }
            if (!popupBgUri.isNullOrBlank()) {
                if (popupBgUri == cachedBgUri && cachedBgBmp != null) {
                    floatBody?.background = BitmapDrawable(appCtx.resources, cachedBgBmp)
                    floatScrim?.setBackgroundResource(R.drawable.bg_notif_liquid_scrim)
                } else {
                    bgExecutor.execute {
                        val bgBmp = CallNotificationManager.loadRoundedBgBitmap(appCtx, popupBgUri, 900, 320, 48f)
                        if (bgBmp != null) {
                            cachedBgUri = popupBgUri; cachedBgBmp = bgBmp
                            mainHandler.post {
                                if (popupView === v && attachedSessionId == sessionId) {
                                    floatBody?.background = BitmapDrawable(appCtx.resources, bgBmp)
                                    floatScrim?.setBackgroundResource(R.drawable.bg_notif_liquid_scrim)
                                }
                            }
                        }
                    }
                }
            }

            actionHandled = false
            pendingTakeoverToken = 0L
            exitAnimRunning = false

            val lockCheck = { actionHandled || exitAnimRunning }
            actionAnimController.attachTactilePress(floatBody, 0.988f, lockCheck)
            actionAnimController.attachTactilePress(btnAnswer, 0.945f, lockCheck)
            actionAnimController.attachTactilePress(btnDecline, 0.945f, lockCheck)

            // HERO TRANSITION: Instant live retarget if collapsing, else zero-delay Extend!
            floatBody?.setOnClickListener {
                val t0 = SystemClock.elapsedRealtimeNanos()
                if (actionHandled || exitAnimRunning) return@setOnClickListener

                // CASE 02 (Rapid Reverse -> Reopen): Retarget live collapsing Activity directly from current p!
                if (CallPresentationCoordinator.state == CallUiState.COLLAPSING_TO_POPUP &&
                    IncomingCallActivity.tryRetargetActiveCollapseToExtend()
                ) {
                    detachImmediateInternal("live_retarget_to_fullscreen")
                    return@setOnClickListener
                }

                val token = CallPresentationCoordinator.beginPopupExpand()
                if (token == 0L) return@setOnClickListener

                CallPresentationCoordinator.resetLatencyTrace(t0)
                CallPresentationCoordinator.startFramePacingMonitor("popup_to_fullscreen")
                actionHandled = true
                pendingTakeoverToken = token
                floatBody.isEnabled = false
                btnDecline?.isEnabled = false
                btnAnswer?.isEnabled = false
                CallPresentationCoordinator.tapT1Ns = SystemClock.elapsedRealtimeNanos()

                actionAnimController.cancelActive()
                cancelWatchdog()
                val anchor = cardWrap ?: floatBody
                anchor.animate().cancel()
                floatBody.animate().cancel()
                floatBody.scaleX = 1f; floatBody.scaleY = 1f
                anchor.alpha = 1f

                anchor.getLocationOnScreen(tmpScreenLoc)
                val curScaleX = anchor.scaleX.coerceIn(0.5f, 1.5f)
                val curScaleY = anchor.scaleY.coerceIn(0.5f, 1.5f)
                val pWidth = (anchor.width * curScaleX).toInt().coerceAtLeast((260f * density).toInt())
                val pHeight = (anchor.height * curScaleY).toInt().coerceAtLeast((108f * density).toInt())
                val pLeft = tmpScreenLoc[0]
                val pTop = tmpScreenLoc[1]
                CallPresentationCoordinator.lastKnownPopupScreenRect = RectF(
                    pLeft.toFloat(), pTop.toFloat(), (pLeft + pWidth).toFloat(), (pTop + pHeight).toFloat()
                )
                CallPresentationCoordinator.tapT2Ns = SystemClock.elapsedRealtimeNanos()

                if (!CallMotionTokens.isMotionDisabled(appCtx)) {
                    lowerCue?.visibility = View.VISIBLE
                    lowerCue?.alpha = 0.84f
                    CallPresentationCoordinator.tapT3Ns = SystemClock.elapsedRealtimeNanos()
                    anchor.postOnAnimation {
                        if (CallPresentationCoordinator.tapT4Ns == 0L) {
                            CallPresentationCoordinator.tapT4Ns = SystemClock.elapsedRealtimeNanos()
                        }
                    }
                } else {
                    CallPresentationCoordinator.tapT3Ns = SystemClock.elapsedRealtimeNanos()
                    CallPresentationCoordinator.tapT4Ns = CallPresentationCoordinator.tapT3Ns
                }

                runCatching {
                    appCtx.startActivity(Intent(appCtx, IncomingCallActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION
                        )
                        putExtra(IncomingCallActivity.EXTRA_NAME, title)
                        putExtra(IncomingCallActivity.EXTRA_PHONE, number)
                        putExtra(IncomingCallActivity.EXTRA_PHOTO_URI, photoUri)
                        putExtra(IncomingCallActivity.EXTRA_MODE, IncomingCallActivity.MODE_INCOMING)
                        putExtra(IncomingCallActivity.EXTRA_FROM_TELECOM, true)
                        putExtra(IncomingCallActivity.EXTRA_FROM_POPUP, true)
                        putExtra(IncomingCallActivity.EXTRA_TRANSITION_TOKEN, token)
                        putExtra(IncomingCallActivity.EXTRA_POPUP_LEFT, pLeft)
                        putExtra(IncomingCallActivity.EXTRA_POPUP_TOP, pTop)
                        putExtra(IncomingCallActivity.EXTRA_POPUP_WIDTH, pWidth)
                        putExtra(IncomingCallActivity.EXTRA_POPUP_HEIGHT, pHeight)
                    })
                }.onFailure {
                    CallPresentationCoordinator.stopFramePacingMonitor()
                    actionHandled = false; pendingTakeoverToken = 0L
                    floatBody.isEnabled = true; btnDecline?.isEnabled = true; btnAnswer?.isEnabled = true
                    lowerCue?.visibility = View.GONE
                    CallPresentationCoordinator.transitionTo(CallUiState.INCOMING_POPUP_VISIBLE, "launch_failed")
                }

                val wd = Runnable {
                    if (pendingTakeoverToken == token && CallPresentationCoordinator.state == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
                        pendingTakeoverToken = 0L
                        if (IncomingCallActivity.isUiVisible) {
                            detachImmediateInternal("watchdog_ui_visible")
                            CallPresentationCoordinator.completePopupExpand(token)
                        } else {
                            actionHandled = false
                            floatBody.isEnabled = true; btnDecline?.isEnabled = true; btnAnswer?.isEnabled = true
                            lowerCue?.visibility = View.GONE
                            CallPresentationCoordinator.transitionTo(CallUiState.INCOMING_POPUP_VISIBLE, "watchdog_recover")
                        }
                    }
                }
                takeoverWatchdog = wd
                mainHandler.postDelayed(wd, 650L)
            }

            btnDecline?.setOnClickListener { btn ->
                val cur = CallPresentationCoordinator.state
                if (actionHandled || (cur != CallUiState.INCOMING_POPUP_ENTERING && cur != CallUiState.INCOMING_POPUP_VISIBLE)) return@setOnClickListener
                actionHandled = true
                btn.isEnabled = false; btnAnswer?.isEnabled = false; floatBody?.isEnabled = false
                btn.animate().cancel()
                btn.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                DialerInCallService.disconnectCallFromUi("popup_decline")
            }

            btnAnswer?.setOnClickListener { btn ->
                val cur = CallPresentationCoordinator.state
                if (actionHandled || (cur != CallUiState.INCOMING_POPUP_ENTERING && cur != CallUiState.INCOMING_POPUP_VISIBLE)) return@setOnClickListener
                actionHandled = true
                btn.isEnabled = false; btnDecline?.isEnabled = false; floatBody?.isEnabled = false
                btn.animate().cancel()
                btn.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                val ok = DialerInCallService.answerCallFromPopup()
                if (ok) {
                    startVisibleExitAnimation(ExitKind.ANSWER, "popup_answer", delayMs = 0L)
                } else {
                    actionHandled = false
                    btn.isEnabled = true; btnDecline?.isEnabled = true; floatBody?.isEnabled = true
                    btn.scaleX = 1f; btn.scaleY = 1f
                }
            }

            val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
            }
            @Suppress("DEPRECATION")
            val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON

            v.setPadding(0, measureStatusBarHeight(appCtx), 0, 0)
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType,
                flags,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = 0
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }

            val animTarget = cardWrap ?: v
            val motionDisabled = skipEntrance || CallMotionTokens.isMotionDisabled(appCtx)

            if (motionDisabled) {
                animTarget.alpha = initialAlpha.coerceIn(0f, 1f)
            } else {
                animTarget.translationY = -16f * density
                animTarget.scaleX = 0.94f; animTarget.scaleY = 0.93f; animTarget.alpha = 0f
                avatarWrap?.alpha = 0f; avatarWrap?.scaleX = 0.93f; avatarWrap?.scaleY = 0.93f
                callerNameTv?.alpha = 0f; callerNameTv?.translationY = 5f * density
                btnRow?.alpha = 0f; btnRow?.translationY = 7f * density
            }

            wm.addView(v, lp)
            windowManager = wm
            popupView = v
            attachedSessionId = sessionId
            isShowing = true

            if (motionDisabled) {
                animTarget.post { if (popupView === v && animTarget.width > 0) getCurrentLivePopupScreenRect() }
                if (!skipEntrance) {
                    CallPresentationCoordinator.transitionTo(CallUiState.INCOMING_POPUP_VISIBLE, "entrance_reduced_motion", sessionId)
                }
                return true
            }

            animTarget.post {
                if (popupView !== v || CallPresentationCoordinator.state != CallUiState.INCOMING_POPUP_ENTERING) return@post
                actionAnimController.playEntrance(animTarget, floatBody, avatarWrap, callerNameTv, btnRow, density) {
                    getCurrentLivePopupScreenRect()
                    if (CallPresentationCoordinator.state == CallUiState.INCOMING_POPUP_ENTERING) {
                        CallPresentationCoordinator.transitionTo(CallUiState.INCOMING_POPUP_VISIBLE, "entrance_done", sessionId)
                    }
                }
            }
            true
        }.getOrDefault(false)
    }

    enum class ExitKind { ANSWER, DECLINE, EXTERNAL }

    fun startVisibleExitAnimation(kind: ExitKind, reason: String, delayMs: Long = 0L, onDone: (() -> Unit)? = null) {
        showGeneration++
        if (exitAnimRunning) return
        val targetState = when (kind) {
            ExitKind.ANSWER -> CallUiState.ANSWER_EXIT_ANIMATING
            ExitKind.DECLINE -> CallUiState.DECLINE_EXIT_ANIMATING
            ExitKind.EXTERNAL -> CallUiState.EXTERNAL_DISMISS_ANIMATING
        }
        exitAnimRunning = true
        CallPresentationCoordinator.transitionTo(targetState, "exit:$reason")

        val runExit = Runnable {
            val v = popupView
            if (v == null) {
                exitAnimRunning = false
                if (kind == ExitKind.ANSWER) CallPresentationCoordinator.transitionTo(CallUiState.ONGOING_CALL, "exit_no_view_answer")
                else CallPresentationCoordinator.forceIdle("exit_no_view:$reason")
                onDone?.invoke()
                return@Runnable
            }
            cancelWatchdog()

            if (CallMotionTokens.isMotionDisabled(v.context)) {
                exitAnimRunning = false
                detachImmediateInternal("exit_reduced_motion:$reason")
                if (kind == ExitKind.ANSWER && DialerInCallService.hasActiveLiveCall()) {
                    CallPresentationCoordinator.transitionTo(CallUiState.ONGOING_CALL, "answer_exit_reduced")
                } else if (!DialerInCallService.hasActiveLiveCall()) {
                    CallPresentationCoordinator.forceIdle("exit_reduced:$reason")
                }
                onDone?.invoke()
                return@Runnable
            }

            val density = v.resources.displayMetrics.density
            val target = v.findViewById<View>(R.id.floatingPopupGlass) ?: v
            val floatBody = v.findViewById<View>(R.id.floatingPopupBody)
            val headerRow = v.findViewById<View>(R.id.floatingHeaderRow)
            val btnRow = v.findViewById<View>(R.id.floatingBtnRow)
            val btnDecline = v.findViewById<View>(R.id.btnFloatDecline)
            val btnAnswer = v.findViewById<View>(R.id.btnFloatAnswer)
            val lowerCue = v.findViewById<View>(R.id.floatingLowerEdgeCue)
            val blueOverlay = v.findViewById<View>(R.id.floatingAnswerBlueMorphOverlay)

            val finishCallback: (Boolean) -> Unit = { _ ->
                CallPresentationCoordinator.stopFramePacingMonitor()
                exitAnimRunning = false
                detachImmediateInternal("exit_done:$reason")
                if (kind == ExitKind.ANSWER && DialerInCallService.hasActiveLiveCall()) {
                    CallPresentationCoordinator.transitionTo(CallUiState.ONGOING_CALL, "accept_commit_done")
                } else if (!DialerInCallService.hasActiveLiveCall()) {
                    CallPresentationCoordinator.forceIdle("exit_done:$reason")
                }
                onDone?.invoke()
            }

            if (kind == ExitKind.ANSWER && target.width > 0 && target.height > 0) {
                CallPresentationCoordinator.startFramePacingMonitor("accept_centered_commit")
                actionAnimController.playAcceptCommit(
                    target, floatBody, headerRow, btnRow, btnAnswer, btnDecline, lowerCue, blueOverlay,
                    computeCenteredFocalX(v), density, finishCallback
                )
            } else {
                CallPresentationCoordinator.startFramePacingMonitor(if (kind == ExitKind.DECLINE) "decline_dismiss" else "external_dismiss")
                actionAnimController.playDismiss(
                    kind == ExitKind.DECLINE, target, floatBody, headerRow, btnRow, btnAnswer, btnDecline,
                    lowerCue, blueOverlay, density, finishCallback
                )
            }
        }
        if (delayMs > 0L) mainHandler.postDelayed(runExit, delayMs)
        else if (Looper.myLooper() == Looper.getMainLooper()) runExit.run()
        else mainHandler.post(runExit)
    }

    fun detachForSeamlessTakeover(token: Long) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            if (token == pendingTakeoverToken || CallPresentationCoordinator.state == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
                pendingTakeoverToken = 0L
                detachImmediateInternal("seamless_activity_takeover")
            }
        } else {
            mainHandler.post { detachForSeamlessTakeover(token) }
        }
    }

    fun dismissImmediate(reason: String = "immediate", force: Boolean = false) {
        if (!force && isExitAnimationRunning()) return
        showGeneration++
        if (Looper.myLooper() == Looper.getMainLooper()) detachImmediateInternal(reason)
        else mainHandler.post { detachImmediateInternal(reason) }
    }

    private fun detachImmediateInternal(reason: String) {
        actionAnimController.cancelActive()
        cancelWatchdog()
        val v = popupView
        val wm = windowManager
        popupView = null
        windowManager = null
        attachedSessionId = 0L
        pendingTakeoverToken = 0L
        isShowing = false
        actionHandled = false
        exitAnimRunning = false
        if (v != null && wm != null) {
            v.animate().cancel()
            runCatching { wm.removeViewImmediate(v) }
            CallPresentationCoordinator.logEvent("POPUP_REMOVED", "reason=$reason")
        }
    }
}

object CallNotificationManager {
    private const val CH_ONGOING = "premium_dialer_callstyle_ongoing_v4"
    private const val CH_INCOMING = "premium_dialer_callstyle_incoming_v4"
    private const val CH_INCOMING_CUSTOM_SILENT = "premium_dialer_callstyle_incoming_custom_v5"
    private const val NOTIF_ID = 7701

    private fun ensureChannels(c: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            // IMPORTANCE_DEFAULT (silent, no vibration) puts Ongoing Call at TOP of notification shade
            // (just like Google Phone, never buried in "Silent") without popping up over Full-Screen Call UI!
            nm.createNotificationChannel(
                NotificationChannel(CH_ONGOING, "Ongoing Calls", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    setShowBadge(false)
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
            )
            // IMPORTANCE_HIGH silent channel when Custom Ringtone is active (prevents double ringtone!)
            nm.createNotificationChannel(
                NotificationChannel(CH_INCOMING_CUSTOM_SILENT, "Incoming Calls (Custom Ringtone)", NotificationManager.IMPORTANCE_HIGH).apply {
                    setShowBadge(false)
                    setSound(null, null)
                    enableVibration(true)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
            )
            // IMPORTANCE_HIGH for Incoming Call heads-up popup (Google Phone CallStyle)
            nm.createNotificationChannel(
                NotificationChannel(CH_INCOMING, "Incoming Calls", NotificationManager.IMPORTANCE_HIGH).apply {
                    setShowBadge(false)
                    setSound(null, null)
                    enableVibration(true)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
            )
        }
    }

    fun loadCircularAvatar(c: Context, photoUri: String?): Bitmap? {
        if (photoUri.isNullOrBlank()) return null
        return runCatching {
            val src = c.contentResolver.openInputStream(Uri.parse(photoUri))?.use { BitmapFactory.decodeStream(it) } ?: return null
            val size = minOf(src.width, src.height).coerceAtLeast(1)
            val x = (src.width - size) / 2
            val y = (src.height - size) / 2
            val squared = Bitmap.createBitmap(src, x, y, size, size)
            val target = 160
            val scaled = Bitmap.createScaledBitmap(squared, target, target, true)
            val out = Bitmap.createBitmap(target, target, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            canvas.drawCircle(target / 2f, target / 2f, target / 2f, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(scaled, 0f, 0f, paint)
            out
        }.getOrNull()
    }

    private fun createMonogramAvatar(title: String): Bitmap {
        val size = 160
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2563EB.toInt() }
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

    fun loadRoundedBgBitmap(c: Context, uriStr: String?, reqW: Int = 720, reqH: Int = 180, radiusPx: Float = 52f): Bitmap? {
        if (uriStr.isNullOrBlank()) return null
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            c.contentResolver.openInputStream(Uri.parse(uriStr))?.use { BitmapFactory.decodeStream(it, null, opts) }
            val sample = maxOf(1, minOf(opts.outWidth / reqW.coerceAtLeast(1), opts.outHeight / reqH.coerceAtLeast(1)))
            val decOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val src = c.contentResolver.openInputStream(Uri.parse(uriStr))?.use { BitmapFactory.decodeStream(it, null, decOpts) } ?: return null
            val scale = maxOf(reqW.toFloat() / src.width.coerceAtLeast(1), reqH.toFloat() / src.height.coerceAtLeast(1))
            val sw = (src.width * scale).toInt().coerceAtLeast(reqW)
            val sh = (src.height * scale).toInt().coerceAtLeast(reqH)
            val scaled = Bitmap.createScaledBitmap(src, sw, sh, true)
            val cropped = Bitmap.createBitmap(scaled, (sw - reqW) / 2, (sh - reqH) / 2, reqW, reqH)
            val out = Bitmap.createBitmap(reqW, reqH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            canvas.drawRoundRect(RectF(0f, 0f, reqW.toFloat(), reqH.toFloat()), radiusPx, radiusPx, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(cropped, 0f, 0f, paint)
            out
        }.getOrNull()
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
        // Hide incoming heads-up/mini notification whenever Full-Screen Call UI is already visible!
        if (incoming && IncomingCallActivity.isUiVisible) {
            cancel(c, service)
            return
        }
        ensureChannels(c)
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val formattedNum = if (number.isNotBlank()) DialerLogic.formatForDisplay(number) else "Phone Call"
        val title = if (name.isNotBlank() && name != number) name else formattedNum
        val avatarBmp = loadCircularAvatar(c, photoUri) ?: createMonogramAvatar(title)

        val openIntent = Intent(c, IncomingCallActivity::class.java).apply {
            action = "com.my.dialer.action.OPEN_ACTIVE_CALL"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(IncomingCallActivity.EXTRA_NAME, title)
            putExtra(IncomingCallActivity.EXTRA_PHONE, number)
            putExtra(IncomingCallActivity.EXTRA_PHOTO_URI, photoUri)
            putExtra(IncomingCallActivity.EXTRA_MODE, if (incoming) IncomingCallActivity.MODE_INCOMING else IncomingCallActivity.MODE_OUTGOING)
            putExtra(IncomingCallActivity.EXTRA_FROM_TELECOM, true)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val contentPi = PendingIntent.getActivity(c, 100, openIntent, flags)
        val hangupPi = PendingIntent.getBroadcast(c, 101, Intent(c, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_HANGUP), flags)
        val ansPi = PendingIntent.getBroadcast(c, 102, Intent(c, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_ANSWER), flags)
        val spkPi = PendingIntent.getBroadcast(c, 103, Intent(c, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_TOGGLE_SPEAKER), flags)
        val mutPi = PendingIntent.getBroadcast(c, 104, Intent(c, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_TOGGLE_MUTE), flags)

        val useHighHeadsUp = incoming && !silentShadeOnly

        val incomingCh = if (!ThemeManager.getCustomRingtoneUri(c).isNullOrBlank()) CH_INCOMING_CUSTOM_SILENT else CH_INCOMING
        val b = Notification.Builder(c, if (useHighHeadsUp) incomingCh else CH_ONGOING)
            .setSmallIcon(R.drawable.ic_phone)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(!useHighHeadsUp)
            .setColor(0xFF1A73E8.toInt())
            .setCategory(Notification.CATEGORY_CALL)
            .setVisibility(Notification.VISIBILITY_PUBLIC)

        // Always use native Notification.CallStyle on API 31+:
        // - Unlocks the native Blue Status Bar Call Chip ([📞 00:27] -> tap to open Call UI!)
        // - Keeps the Ongoing & Incoming Call card auto-expanded in the Notification Shade!
        // (Custom Popup Background Image renders on the Floating LiquidGlassView Popup overlay!)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // EXACT GOOGLE PHONE NATIVE CALLSTYLE (API 31+):
            // - Circular avatar with phone badge
            // - Incoming: Red Decline pill + Green Answer pill, stays pinned during full ring, 1-tap opens Full-Screen!
            // - Ongoing: Live chronometer (00:04), Red Hang up + Speaker + Mute pills + status bar call chip!
            val callerPerson = Person.Builder()
                .setName(title)
                .setIcon(Icon.createWithBitmap(avatarBmp))
                .setImportant(true)
                .build()

            if (incoming) {
                val callStyle = Notification.CallStyle.forIncomingCall(callerPerson, hangupPi, ansPi)
                    .setAnswerButtonColorHint(0xFF16A34A.toInt())
                    .setDeclineButtonColorHint(0xFFDC2626.toInt())
                b.setStyle(callStyle)
                b.setContentText("Incoming call")
                if (allowFullScreenIntent) {
                    b.setFullScreenIntent(contentPi, true)
                }
            } else {
                val callStyle = Notification.CallStyle.forOngoingCall(callerPerson, hangupPi)
                    .setDeclineButtonColorHint(0xFFDC2626.toInt())
                b.setStyle(callStyle)
                b.setContentText(if (answered) "Ongoing call" else "Calling...")
                if (answered && startMs > 0L) {
                    b.setWhen(startMs)
                    b.setUsesChronometer(true)
                    b.setShowWhen(true)
                } else {
                    b.setWhen(System.currentTimeMillis())
                    b.setUsesChronometer(false)
                    b.setShowWhen(true)
                }
                b.addAction(
                    Notification.Action.Builder(
                        Icon.createWithResource(c, R.drawable.ic_speaker),
                        if (speaker) "Speaker on" else "Speaker",
                        spkPi
                    ).build()
                )
                b.addAction(
                    Notification.Action.Builder(
                        Icon.createWithResource(c, R.drawable.ic_mic_off),
                        if (muted) "Unmute" else "Mute",
                        mutPi
                    ).build()
                )
            }
        } else {
            // Custom Popup Background Image mode (or API 26-30 fallback):
            // - Compact view = exact 56dp (zero bottom clipping of avatar, name, number, or buttons!)
            // - Expanded big view = spacious 118dp card with full Red Decline & Green Answer pills!
            val compactBgBmp = loadRoundedBgBitmap(c, ThemeManager.getPopupBgUri(c), 720, 144, 42f)
            val bigBgBmp = loadRoundedBgBitmap(c, ThemeManager.getPopupBgUri(c), 720, 260, 52f)
            b.setContentTitle(title)
            b.setContentText(if (incoming) "Incoming call" else if (answered) "Ongoing call" else "Calling...")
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
                b.setCustomContentView(compactViews)
                b.setCustomHeadsUpContentView(compactViews)
                b.setCustomBigContentView(bigViews)
                if (allowFullScreenIntent) b.setFullScreenIntent(contentPi, true)
            } else {
                val compactOngoing = RemoteViews(c.packageName, R.layout.notification_ongoing_compact).apply {
                    setTextViewText(R.id.tvNotifCallerName, title)
                    setTextViewText(R.id.tvNotifStatus, if (answered) "Ongoing call" else "Calling...")
                    bindAvatar(this, title, avatarBmp)
                    bindPopupBackground(this, compactBgBmp)
                    if (answered && startMs > 0L) {
                        val elapsed = System.currentTimeMillis() - startMs
                        setChronometer(R.id.chronoNotifCall, SystemClock.elapsedRealtime() - elapsed.coerceAtLeast(0L), null, true)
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
                        val elapsed = System.currentTimeMillis() - startMs
                        setChronometer(R.id.chronoNotifCall, SystemClock.elapsedRealtime() - elapsed.coerceAtLeast(0L), null, true)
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
                if (answered && startMs > 0L) { b.setWhen(startMs); b.setUsesChronometer(true) }
                b.setCustomContentView(compactOngoing)
                b.setCustomBigContentView(bigOngoing)
            }
        }

        val built = b.build()
        if (incoming) {
            // Keep incoming CallStyle heads-up pinned until user answers/declines or caller hangs up!
            built.flags = built.flags or Notification.FLAG_INSISTENT
        }

        // Android 12-15 requires Notification.CallStyle to be posted via startForeground(FOREGROUND_SERVICE_TYPE_PHONE_CALL)
        // on the active InCallService; otherwise nm.notify() throws IllegalArgumentException!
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
            posted = runCatching {
                nm.notify(NOTIF_ID, built)
                true
            }.getOrDefault(false)
        }
        // Tier-3 guaranteed fallback if CallStyle is rejected when service is unavailable
        if (!posted) {
            runCatching {
                val fbCh = if (incoming) (if (!ThemeManager.getCustomRingtoneUri(c).isNullOrBlank()) CH_INCOMING_CUSTOM_SILENT else CH_INCOMING) else CH_ONGOING
                val fb = Notification.Builder(c, fbCh)
                    .setSmallIcon(R.drawable.ic_phone)
                    .setContentTitle(title)
                    .setContentText(if (incoming) "Incoming call" else if (answered) "Ongoing call" else "Calling...")
                    .setContentIntent(contentPi)
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setOnlyAlertOnce(!incoming)
                    .setCategory(Notification.CATEGORY_CALL)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                if (incoming) {
                    val rv = RemoteViews(c.packageName, R.layout.notification_incoming_call).apply {
                        setTextViewText(R.id.tvNotifCallerName, title)
                            bindAvatar(this, title, avatarBmp)
                        setOnClickPendingIntent(R.id.llNotifTapOpen, contentPi)
                        setOnClickPendingIntent(R.id.btnNotifDecline, hangupPi)
                        setOnClickPendingIntent(R.id.btnNotifAnswer, ansPi)
                    }
                    fb.setCustomContentView(rv)
                    fb.setCustomHeadsUpContentView(rv)
                } else {
                    if (answered && startMs > 0L) { fb.setWhen(startMs); fb.setUsesChronometer(true) }
                    fb.addAction(Notification.Action.Builder(Icon.createWithResource(c, R.drawable.ic_call_decline), "Hang up", hangupPi).build())
                    fb.addAction(Notification.Action.Builder(Icon.createWithResource(c, R.drawable.ic_speaker), if (speaker) "Speaker on" else "Speaker", spkPi).build())
                    fb.addAction(Notification.Action.Builder(Icon.createWithResource(c, R.drawable.ic_mic_off), if (muted) "Unmute" else "Mute", mutPi).build())
                }
                val fbNotif = fb.build()
                if (incoming) fbNotif.flags = fbNotif.flags or Notification.FLAG_INSISTENT
                nm.notify(NOTIF_ID, fbNotif)
            }
        }
    }

    fun cancel(c: Context, service: Service? = null) {
        DialerInCallService.stopIncomingHeadsUpKeepAlive()
        val svc = service ?: DialerInCallService.activeService()
        if (svc != null) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    svc.stopForeground(Service.STOP_FOREGROUND_REMOVE)
                } else {
                    @Suppress("DEPRECATION") svc.stopForeground(true)
                }
            }
        }
        (c.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.cancel(NOTIF_ID)
    }
}

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_HANGUP -> { DialerInCallService.disconnectCallFromUi("notif_hangup"); CallNotificationManager.cancel(context) }
            ACTION_ANSWER -> { DialerInCallService.answerCallFromNotification() }
            ACTION_TOGGLE_SPEAKER -> DialerInCallService.toggleSpeakerFromNotification(context)
            ACTION_TOGGLE_MUTE -> DialerInCallService.toggleMuteFromNotification(context)
        }
    }
    companion object {
        const val ACTION_HANGUP = "com.my.dialer.action.CALL_HANGUP"
        const val ACTION_ANSWER = "com.my.dialer.action.CALL_ANSWER"
        const val ACTION_TOGGLE_SPEAKER = "com.my.dialer.action.CALL_TOGGLE_SPEAKER"
        const val ACTION_TOGGLE_MUTE = "com.my.dialer.action.CALL_TOGGLE_MUTE"
    }
}

class DialerInCallService : InCallService() {
    private var activeCallback: Call.Callback? = null
    override fun onCreate() { super.onCreate(); serviceInstance = this }
    override fun onDestroy() {
        super.onDestroy()
        CustomRingtonePlayer.stop()
        stopIncomingHeadsUpKeepAlive()
        // If Decline/External exit animation is actively playing on ApplicationContext overlay, let it finish cleanly!
        if (!FloatingCallPopupManager.isExitAnimationRunning()) {
            FloatingCallPopupManager.dismissImmediate("service_onDestroy")
            CallPresentationCoordinator.resetToIdleIfNotExiting("service_onDestroy")
        } else {
            CallPresentationCoordinator.log("service.onDestroy preserving active popup exit animation")
        }
        CallNotificationManager.cancel(this)
        if (serviceInstance == this) serviceInstance = null
    }

    private fun resolveCallerInfo(number: String, fallbackName: String): Pair<String, String?> {
        if (number.isBlank()) return fallbackName to null
        return runCatching {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME, ContactsContract.PhoneLookup.PHOTO_URI),
                null, null, null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val n = c.getString(0)?.takeIf { it.isNotBlank() } ?: fallbackName
                    val p = c.getString(1)
                    return@runCatching n to p
                }
            }
            fallbackName to null
        }.getOrDefault(fallbackName to null)
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        serviceInstance = this; currentCall = call
        val sessionId = CallPresentationCoordinator.startNewSession()
        activeNumber = call.details?.handle?.schemeSpecificPart ?: ""
        val rawName = call.details?.callerDisplayName ?: ""
        val (resolvedName, resolvedPhoto) = resolveCallerInfo(activeNumber, rawName)
        activeName = resolvedName
        activePhotoUri = resolvedPhoto
        isEndingCall = false
        incomingRinging = call.state == Call.STATE_RINGING
        answeredState = call.state == Call.STATE_ACTIVE
        startMs = if (answeredState) System.currentTimeMillis() else 0L
        speakerOn = false; mutedOn = false
        if (incomingRinging) {
            CustomRingtonePlayer.startForIncomingCall(this)
        } else {
            CustomRingtonePlayer.stop()
        }

        val cb = object : Call.Callback() {
            override fun onStateChanged(call: Call, state: Int) {
                super.onStateChanged(call, state)
                if (sessionId != CallPresentationCoordinator.activeSessionId) return
                CallPresentationCoordinator.log("Telecom onStateChanged=$state")
                when (state) {
                    Call.STATE_ACTIVE -> {
                        incomingRinging = false; answeredState = true; isEndingCall = false
                        CustomRingtonePlayer.stop()
                        stopIncomingHeadsUpKeepAlive()
                        if (!FloatingCallPopupManager.isExitAnimationRunning()) {
                            if (FloatingCallPopupManager.isShowing) {
                                FloatingCallPopupManager.startVisibleExitAnimation(FloatingCallPopupManager.ExitKind.ANSWER, "STATE_ACTIVE")
                            } else {
                                CallPresentationCoordinator.transitionTo(CallUiState.ONGOING_CALL, "STATE_ACTIVE", sessionId)
                            }
                        }
                        if (startMs == 0L) startMs = System.currentTimeMillis()
                        refreshNotif(this@DialerInCallService); listener?.onCallAnswered()
                    }
                    Call.STATE_HOLDING -> {
                        CustomRingtonePlayer.stop()
                        refreshNotif(this@DialerInCallService); listener?.onCallHoldChanged(true)
                    }
                    Call.STATE_DISCONNECTED, Call.STATE_DISCONNECTING -> {
                        isEndingCall = true; currentCall = null; incomingRinging = false; answeredState = false; startMs = 0L
                        CustomRingtonePlayer.stop()
                        stopIncomingHeadsUpKeepAlive()
                        if (!FloatingCallPopupManager.isExitAnimationRunning() && FloatingCallPopupManager.isShowing) {
                            FloatingCallPopupManager.startVisibleExitAnimation(FloatingCallPopupManager.ExitKind.EXTERNAL, "STATE_DISCONNECTED")
                        }
                        CallNotificationManager.cancel(this@DialerInCallService)
                        CallPresentationCoordinator.resetToIdleIfNotExiting("STATE_DISCONNECTED")
                        listener?.onCallDisconnected()
                    }
                }
            }
        }
        activeCallback = cb; call.registerCallback(cb)

        // Deterministic single-mode routing:
        // 1) Outgoing call OR Incoming on Lock Screen / Screen Off -> Full-Screen ONLY (never popup!)
        // 2) Incoming while unlocked -> Floating Popup ONLY (never auto-launch full-screen Activity!)
        val locked = isDeviceLockedOrScreenOff(this)
        val launchFullScreen = !incomingRinging || locked || !FloatingCallPopupManager.canShowOverlay(this)
        CallPresentationCoordinator.log("onCallAdded route: incoming=$incomingRinging locked=$locked overlayOk=${FloatingCallPopupManager.canShowOverlay(this)} -> fullScreen=$launchFullScreen")

        if (launchFullScreen) {
            stopIncomingHeadsUpKeepAlive()
            FloatingCallPopupManager.dismissImmediate("route_fullscreen", force = true)
            CallPresentationCoordinator.transitionTo(
                if (incomingRinging) CallUiState.FULLSCREEN_INCOMING else CallUiState.ONGOING_CALL,
                "onCallAdded_fullscreen",
                sessionId
            )
            if (incomingRinging) {
                CallNotificationManager.cancel(this)
            } else {
                refreshNotif(this)
            }
            startActivity(Intent(this, IncomingCallActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(IncomingCallActivity.EXTRA_NAME, activeName)
                putExtra(IncomingCallActivity.EXTRA_PHONE, activeNumber)
                putExtra(IncomingCallActivity.EXTRA_PHOTO_URI, activePhotoUri)
                putExtra(IncomingCallActivity.EXTRA_MODE, if (incomingRinging) IncomingCallActivity.MODE_INCOMING else IncomingCallActivity.MODE_OUTGOING)
                putExtra(IncomingCallActivity.EXTRA_FROM_TELECOM, true)
            })
        } else {
            // Unlocked with overlay permission -> Single Floating Popup ONLY + silent shade notification
            val showedOverlay = FloatingCallPopupManager.show(this, sessionId, activeName, activeNumber, activePhotoUri)
            CallNotificationManager.show(
                this, activeName, activeNumber, activePhotoUri,
                incoming = true, answered = false, startMs = 0L,
                speaker = false, muted = false,
                allowFullScreenIntent = false,
                service = this,
                silentShadeOnly = showedOverlay
            )
            if (!showedOverlay) {
                startIncomingHeadsUpKeepAlive()
            }
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        activeCallback?.let { call.unregisterCallback(it) }; activeCallback = null
        if (currentCall == call || currentCall == null) {
            isEndingCall = true
            currentCall = null
            incomingRinging = false
            answeredState = false
            startMs = 0L
            CustomRingtonePlayer.stop()
            stopIncomingHeadsUpKeepAlive()
            if (!FloatingCallPopupManager.isExitAnimationRunning() && FloatingCallPopupManager.isShowing) {
                FloatingCallPopupManager.startVisibleExitAnimation(FloatingCallPopupManager.ExitKind.EXTERNAL, "onCallRemoved")
            }
            CallNotificationManager.cancel(this)
            CallPresentationCoordinator.resetToIdleIfNotExiting("onCallRemoved")
        }
        listener?.onCallDisconnected()
    }

    interface CallStateListener { fun onCallAnswered(); fun onCallHoldChanged(holding: Boolean); fun onCallDisconnected() }

    companion object {
        private var serviceInstance: DialerInCallService? = null
        var currentCall: Call? = null
        var listener: CallStateListener? = null
        private var activeName = ""; private var activeNumber = ""; private var activePhotoUri: String? = null
        @Volatile private var incomingRinging = false
        @Volatile private var answeredState = false
        @Volatile private var isEndingCall = false
        private var startMs = 0L; private var speakerOn = false; private var mutedOn = false

        fun isDeviceLockedOrScreenOff(c: Context): Boolean {
            val pm = c.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val km = c.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            return pm?.isInteractive == false || km?.isKeyguardLocked == true
        }

        fun isIncomingRingingActive(): Boolean = currentCall != null && incomingRinging && !answeredState && !isEndingCall
        fun hasActiveLiveCall(): Boolean = currentCall != null && !isEndingCall

        fun hasUsageAccess(c: Context): Boolean {
            return runCatching {
                val appOps = c.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
                @Suppress("DEPRECATION")
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
                } else {
                    appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
                }
                mode == AppOpsManager.MODE_ALLOWED
            }.getOrDefault(false)
        }

        private fun getHomeLauncherPackages(c: Context): Set<String> {
            return runCatching {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                val resolved = c.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                resolved.mapNotNull { it.activityInfo?.packageName }.toSet()
            }.getOrDefault(emptySet())
        }

        private fun isUserOnHomeScreen(c: Context): Boolean {
            if (!hasUsageAccess(c)) return false
            return runCatching {
                val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return false
                val now = System.currentTimeMillis()
                val events = usm.queryEvents(now - 120_000L, now)
                val event = UsageEvents.Event()
                var lastPkg: String? = null
                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    @Suppress("DEPRECATION")
                    val isResumed = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
                    if (isResumed && !event.packageName.isNullOrBlank()) {
                        lastPkg = event.packageName
                    }
                }
                if (lastPkg == null) false else getHomeLauncherPackages(c).contains(lastPkg)
            }.getOrDefault(false)
        }

        fun shouldLaunchFullScreen(c: Context): Boolean {
            val pm = c.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val km = c.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            val screenOff = pm?.isInteractive == false
            val screenLocked = km?.isKeyguardLocked == true
            if (screenOff || screenLocked) return true
            return isUserOnHomeScreen(c)
        }

        private val keepAliveHandler = Handler(Looper.getMainLooper())
        private val keepAliveRunnable = object : Runnable {
            override fun run() {
                val svc = serviceInstance ?: return
                if (currentCall != null && incomingRinging && !answeredState && !isEndingCall && !IncomingCallActivity.isUiVisible && !FloatingCallPopupManager.isShowing && !isDeviceLockedOrScreenOff(svc)) {
                    CallNotificationManager.show(
                        svc, activeName, activeNumber, activePhotoUri,
                        incoming = true, answered = false, startMs = 0L,
                        speaker = false, muted = false,
                        allowFullScreenIntent = false,
                        service = svc,
                        silentShadeOnly = false
                    )
                    keepAliveHandler.postDelayed(this, 4500L)
                }
            }
        }

        fun startIncomingHeadsUpKeepAlive() {
            keepAliveHandler.removeCallbacks(keepAliveRunnable)
            keepAliveHandler.postDelayed(keepAliveRunnable, 4500L)
        }

        fun stopIncomingHeadsUpKeepAlive() {
            keepAliveHandler.removeCallbacks(keepAliveRunnable)
        }

        fun activeService(): Service? = serviceInstance
        fun isCurrentlyAnswered(): Boolean = currentCall != null && answeredState
        fun getCallStartMs(): Long = startMs
        fun isSpeakerActive(): Boolean = speakerOn
        fun isMuteActive(): Boolean = mutedOn

        private fun refreshNotif(c: Context) {
            val st = CallPresentationCoordinator.state
            // NEVER interfere during expansion, decline, or active popup exit!
            if (st == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN || st == CallUiState.COLLAPSING_TO_POPUP || st == CallUiState.DECLINE_REQUESTED || st == CallUiState.DECLINE_EXIT_ANIMATING || st == CallUiState.EXTERNAL_DISMISS_ANIMATING) {
                CallPresentationCoordinator.log("refreshNotif skipped in state=$st")
                return
            }
            if (currentCall != null && !isEndingCall) {
                val locked = isDeviceLockedOrScreenOff(c)
                if (locked) {
                    FloatingCallPopupManager.dismissImmediate("refreshNotif_locked")
                    stopIncomingHeadsUpKeepAlive()
                    if (incomingRinging && !answeredState) return
                }
                val isPopupState = st == CallUiState.INCOMING_POPUP_ENTERING || st == CallUiState.INCOMING_POPUP_VISIBLE
                val canShowPopup = incomingRinging && !answeredState && !IncomingCallActivity.isUiVisible && !locked && isPopupState
                val showedOverlay = if (canShowPopup) {
                    FloatingCallPopupManager.show(c, CallPresentationCoordinator.activeSessionId, activeName, activeNumber, activePhotoUri)
                } else {
                    // Only dismiss if NOT running a visible Answer/Decline exit animation!
                    if ((!incomingRinging || answeredState || IncomingCallActivity.isUiVisible) && !FloatingCallPopupManager.isExitAnimationRunning()) {
                        FloatingCallPopupManager.dismissImmediate("refreshNotif_not_ringing_or_ui_vis")
                    }
                    false
                }
                if (!incomingRinging || answeredState || IncomingCallActivity.isUiVisible || showedOverlay || locked) {
                    stopIncomingHeadsUpKeepAlive()
                } else {
                    startIncomingHeadsUpKeepAlive()
                }
                CallNotificationManager.show(
                    c, activeName, activeNumber, activePhotoUri,
                    incomingRinging, answeredState, startMs, speakerOn, mutedOn,
                    allowFullScreenIntent = false,
                    service = serviceInstance,
                    silentShadeOnly = showedOverlay
                )
            } else {
                stopIncomingHeadsUpKeepAlive()
                FloatingCallPopupManager.dismissImmediate("refreshNotif_no_call")
            }
        }

        fun refreshNotificationFromUi(c: Context) {
            refreshNotif(c)
        }

        fun answerCallFromPopup(): Boolean {
            val c = currentCall ?: return false
            if (isEndingCall || CallPresentationCoordinator.state == CallUiState.ANSWER_REQUESTED || CallPresentationCoordinator.state == CallUiState.ANSWER_EXIT_ANIMATING) return false
            CallPresentationCoordinator.transitionTo(CallUiState.ANSWER_REQUESTED, "answerCallFromPopup")
            CustomRingtonePlayer.stop()
            stopIncomingHeadsUpKeepAlive()
            c.answer(0)
            return true
        }
        fun answerCallFromNotification() {
            val c = currentCall ?: return
            if (isEndingCall || CallPresentationCoordinator.state == CallUiState.ANSWER_REQUESTED || CallPresentationCoordinator.state == CallUiState.ANSWER_EXIT_ANIMATING) return
            CallPresentationCoordinator.transitionTo(CallUiState.ANSWER_REQUESTED, "answerCallFromNotification")
            CustomRingtonePlayer.stop()
            stopIncomingHeadsUpKeepAlive()
            if (FloatingCallPopupManager.isShowing) {
                FloatingCallPopupManager.startVisibleExitAnimation(FloatingCallPopupManager.ExitKind.ANSWER, "notif_answer")
            }
            c.answer(0)
        }
        fun answerCall() {
            val c = currentCall ?: return
            if (isEndingCall || CallPresentationCoordinator.state == CallUiState.ANSWER_REQUESTED || CallPresentationCoordinator.state == CallUiState.ANSWER_EXIT_ANIMATING) return
            CallPresentationCoordinator.transitionTo(CallUiState.ANSWER_REQUESTED, "answerCall")
            CustomRingtonePlayer.stop()
            stopIncomingHeadsUpKeepAlive()
            FloatingCallPopupManager.dismissImmediate("answerCall_fullscreen")
            c.answer(0)
        }
        fun disconnectCallFromUi(source: String = "ui") {
            if (isEndingCall && currentCall == null) return
            isEndingCall = true
            incomingRinging = false
            answeredState = false
            CallPresentationCoordinator.transitionTo(CallUiState.DECLINE_REQUESTED, "disconnect:$source")
            CustomRingtonePlayer.stop()
            stopIncomingHeadsUpKeepAlive()
            if (source == "popup_decline" || FloatingCallPopupManager.isShowing) {
                FloatingCallPopupManager.startVisibleExitAnimation(FloatingCallPopupManager.ExitKind.DECLINE, source, delayMs = 95L)
            } else {
                FloatingCallPopupManager.dismissImmediate("disconnect:$source")
            }
            val c = currentCall
            currentCall = null
            c?.disconnect()
            serviceInstance?.let { CallNotificationManager.cancel(it) }
        }
        fun disconnectCall(animatePopupCollapse: Boolean = false) {
            disconnectCallFromUi(if (animatePopupCollapse) "popup_decline" else "fullscreen_end")
        }
        fun setHold(h: Boolean) { if (h) currentCall?.hold() else currentCall?.unhold() }
        @Suppress("DEPRECATION")
        fun setSpeakerEnabled(enabled: Boolean) {
            speakerOn = enabled
            runCatching { serviceInstance?.setAudioRoute(if (enabled) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE) }
            serviceInstance?.let { refreshNotif(it) }
        }
        fun setMutedEnabled(muted: Boolean) {
            mutedOn = muted
            runCatching { serviceInstance?.setMuted(muted) }
            serviceInstance?.let { refreshNotif(it) }
        }
        fun toggleSpeakerFromNotification(c: Context) { setSpeakerEnabled(!speakerOn); refreshNotif(c) }
        fun toggleMuteFromNotification(c: Context) { setMutedEnabled(!mutedOn); refreshNotif(c) }
    }
}

// ============================================================================
// 6. SINGLE-ACTIVITY ULTRA-FAST MAIN APP (0ms Tab Switch, 120fps Lists)
// ============================================================================
class DialerAppActivity : Activity() {

    private var activeTab = 0 // 0=Recents (default!), 1=Dialer, 2=Contacts, 3=Favorites, 4=Settings
    private val tabViews = arrayOfNulls<View>(5)
    private val navContainers = arrayOfNulls<LinearLayout>(5)
    private val navIcons = arrayOfNulls<ImageView>(5)
    private val navLabels = arrayOfNulls<TextView>(5)

    private lateinit var appBackdrop: FrameLayout
    private lateinit var tabHost: FrameLayout
    private lateinit var bottomNavContainer: FrameLayout

    // Recents state
    private var recentsFilter = 0 // 0=All, 1=Missed, 2=Incoming, 3=Outgoing
    private var recentsQuery = ""
    private var recentsAdapter: SimpleRecentsAdapter? = null
    private var recentsChipViews: List<TextView> = emptyList()

    // Dialer state
    private var dialedNumber = ""
    private var dialerHero: View? = null
    private var dialerActive: View? = null
    private var tvDialedNumber: TextView? = null
    private var tvDialerMatchName: TextView? = null
    private var btnDialerClear: View? = null
    private var dialerMatchesAdapter: SimpleContactsAdapter? = null

    // Contacts state
    private var contactsQuery = ""
    private var contactsAdapter: SimpleContactsAdapter? = null

    // Favorites state
    private var favoritesAdapter: SimpleFavoritesAdapter? = null

    // Settings dynamic labels
    private var tvSettingsProfile: TextView? = null
    private var tvAppearanceSub: TextView? = null
    private var tvRingtoneSub: TextView? = null

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dialer_app)

        appBackdrop = findViewById(R.id.appBackdrop)
        tabHost = findViewById(R.id.tabHostContainer)
        bottomNavContainer = findViewById(R.id.bottomNavContainer)

        setupEdgeToEdge()
        applyAppBackdrop()
        buildBottomNav()
        switchTab(0, animate = false) // Always launch on Recents!
        playMainAppOpenAnim()

        handleIncomingIntent(intent)
        DialerLogic.ensureEssentialPermissions(this)
        if (!DialerLogic.isDefaultDialer(this)) {
            window.decorView.postDelayed({
                if (!isFinishing && !isDestroyed) DialerLogic.requestDefaultDialer(this, silentIfDefault = true)
            }, 600L)
        }
        refreshAllDataAsync()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private var mainNeedsOpenAnim = false

    override fun onResume() {
        super.onResume()
        if (mainNeedsOpenAnim) {
            mainNeedsOpenAnim = false
            playMainAppOpenAnim()
        }
        applyAppBackdrop()
        refreshAllDataAsync()
    }

    override fun onPause() {
        super.onPause()
        mainNeedsOpenAnim = true
    }

    private fun playMainAppOpenAnim() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, R.anim.app_open_enter, R.anim.app_close_exit)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(R.anim.app_open_enter, R.anim.app_close_exit)
            }
        }
        val rootView = window?.decorView?.findViewById<View>(android.R.id.content) ?: return
        rootView.animate().cancel()
        rootView.alpha = 0f
        rootView.scaleX = 0.90f
        rootView.scaleY = 0.90f
        rootView.post {
            rootView.pivotX = rootView.width / 2f
            rootView.pivotY = rootView.height / 2f
            rootView.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(240L)
                .setInterpolator(PathInterpolator(0.16f, 1.0f, 0.30f, 1.0f))
                .start()
        }
    }

    override fun finish() {
        super.finish()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, R.anim.app_open_enter, R.anim.app_close_exit)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(0, R.anim.app_close_exit)
            }
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "tel") {
            val num = DialerLogic.normalizeNumber(data.schemeSpecificPart.orEmpty())
            if (num.isNotEmpty()) {
                dialedNumber = num
                switchTab(1, animate = false)
                renderDialerState()
            }
        }
    }

    private fun setupEdgeToEdge() {
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        val isNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            val flags = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (!isNight) flags else 0, flags)
        } else {
            @Suppress("DEPRECATION")
            var sys = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            if (!isNight) {
                @Suppress("DEPRECATION")
                sys = sys or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            }
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = sys
        }
        val root = findViewById<View>(R.id.appRootFrame)
        root.setOnApplyWindowInsetsListener { _, insets ->
            val top = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) insets.getInsets(WindowInsets.Type.statusBars()).top
            else @Suppress("DEPRECATION") insets.systemWindowInsetTop
            val bottom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            else @Suppress("DEPRECATION") insets.systemWindowInsetBottom
            tabHost.setPadding(0, top, 0, 0)
            bottomNavContainer.setPadding(dp(12), 0, dp(12), bottom + dp(4))
            insets
        }
        root.requestApplyInsets()
    }

    private fun applyAppBackdrop() {
        appBackdrop.removeAllViews()
        val uriStr = ThemeManager.getAppBgUri(this)
        if (uriStr.isNullOrBlank()) {
            appBackdrop.setBackgroundResource(R.drawable.bg_glass_backdrop)
            return
        }
        val uri = Uri.parse(uriStr)
        val isNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        if (ThemeManager.isAppBgVideo(this)) {
            val vv = VideoView(this).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER)
            }
            runCatching {
                vv.setVideoURI(uri)
                vv.setOnPreparedListener { mp -> mp.isLooping = true; mp.setVolume(0f, 0f); vv.start() }
                vv.setOnErrorListener { _, _, _ -> true }
                appBackdrop.addView(vv)
            }
        } else {
            val iv = ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            runCatching { iv.setImageURI(uri); appBackdrop.addView(iv) }
        }
        appBackdrop.addView(View(this).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(if (isNight) Color.parseColor("#7A000000") else Color.parseColor("#55FFFFFF"))
        })
    }

    private fun buildBottomNav() {
        val row = findViewById<LinearLayout>(R.id.bottomNavRow)
        val specs = listOf(
            Pair("Recents", R.drawable.ic_recents),
            Pair("Dialer", R.drawable.ic_phone),
            Pair("Contacts", R.drawable.ic_contacts),
            Pair("Favorites", R.drawable.ic_star_filled),
            Pair("Settings", R.drawable.ic_settings)
        )
        specs.forEachIndexed { idx, (label, iconRes) ->
            val tab = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                isClickable = true; isFocusable = true
            }
            val iv = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
                setImageResource(iconRes)
            }
            val tv = TextView(this).apply {
                text = label; textSize = 10.5f; maxLines = 1
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(2) }
            }
            tab.addView(iv); tab.addView(tv)
            tab.setOnClickListener { ViewAnimHelper.playTap(it); switchTab(idx, animate = true) }
            navContainers[idx] = tab; navIcons[idx] = iv; navLabels[idx] = tv
            row.addView(tab)
        }
    }

    private fun switchTab(index: Int, animate: Boolean) {
        activeTab = index
        val activeColor = getColor(R.color.nav_active)
        val inactiveColor = getColor(R.color.nav_inactive)
        for (i in 0 until 5) {
            val sel = i == index
            navIcons[i]?.setColorFilter(if (sel) activeColor else inactiveColor)
            navLabels[i]?.setTextColor(if (sel) activeColor else inactiveColor)
            navContainers[i]?.setBackgroundResource(if (sel) R.drawable.bg_nav_active_pill else 0)
        }
        val targetView = tabViews[index] ?: createTabView(index).also {
            tabViews[index] = it
            tabHost.addView(it, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
        for (i in 0 until 5) {
            tabViews[i]?.visibility = if (i == index) View.VISIBLE else View.GONE
        }
        if (animate) {
            targetView.alpha = 0.86f
            targetView.animate().alpha(1f).setDuration(140L).start()
        }
        if (index == 0) updateRecentsList()
        if (index == 1) renderDialerState()
        if (index == 2) updateContactsList()
        if (index == 3) updateFavoritesList()
        if (index == 4) refreshSettingsLabels()
    }

    private fun createTabView(index: Int): View = when (index) {
        0 -> buildRecentsTab()
        1 -> buildDialerTab()
        2 -> buildContactsTab()
        3 -> buildFavoritesTab()
        else -> buildSettingsTab()
    }

    // ---- TAB 0: RECENTS ----
    private fun buildRecentsTab(): View {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val header = buildHeader("Recents", R.drawable.ic_search) {
            val et = EditText(this).apply { hint = "Search name or number..."; setText(recentsQuery); setTextColor(getColor(R.color.text_primary)) }
            GlassDialog.Builder(this).setTitle("Search Recents").setView(et)
                .setPositiveButton("Search") { _, _ -> recentsQuery = et.text.toString().trim(); updateRecentsList() }
                .setNegativeButton("Clear") { _, _ -> recentsQuery = ""; updateRecentsList() }.show()
        }
        root.addView(header)

        val chipScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; setPadding(dp(16), 0, dp(16), dp(10)); clipToPadding = false }
        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val chipLabels = listOf("All", "Missed", "Incoming", "Outgoing")
        recentsChipViews = chipLabels.mapIndexed { idx, txt ->
            TextView(this).apply {
                text = txt; textSize = 13f; gravity = Gravity.CENTER; setPadding(dp(16), 0, dp(16), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)).apply { marginEnd = dp(8) }
                setOnClickListener { ViewAnimHelper.playTap(it); recentsFilter = idx; styleRecentsChips(); updateRecentsList() }
            }.also { chipRow.addView(it) }
        }
        chipScroll.addView(chipRow); root.addView(chipScroll)
        styleRecentsChips()

        val lv = ListView(this).apply {
            divider = ColorDrawable(Color.TRANSPARENT); dividerHeight = dp(8)
            setPadding(dp(16), dp(2), dp(16), dp(96)); clipToPadding = false; isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        recentsAdapter = SimpleRecentsAdapter(
            onCall = { DialerLogic.initiateCall(this, it.phone, it.displayName(), it.photoUri) },
            onTap = { showContactToolsDialog(it.displayName(), it.phone, it.photoUri) }
        )
        lv.adapter = recentsAdapter
        root.addView(lv)
        updateRecentsList()
        return root
    }

    private fun styleRecentsChips() {
        recentsChipViews.forEachIndexed { idx, tv ->
            val sel = idx == recentsFilter
            tv.setBackgroundResource(if (sel) R.drawable.bg_chip_selected else R.drawable.bg_frosted_chip)
            tv.setTextColor(getColor(if (sel) R.color.text_on_primary else R.color.text_primary))
        }
    }

    private fun updateRecentsList() {
        val q = recentsQuery.lowercase()
        val filtered = DialerLogic.cachedCalls.filter { item ->
            val passTab = when (recentsFilter) {
                1 -> item.type == CallType.MISSED
                2 -> item.type == CallType.INCOMING
                3 -> item.type == CallType.OUTGOING
                else -> true
            }
            val passQ = q.isEmpty() || item.displayName().lowercase().contains(q) || item.phone.contains(q)
            passTab && passQ
        }
        recentsAdapter?.submit(filtered)
    }

    // ---- TAB 1: DIALER (LiquidGlass Keypad) ----
    private fun buildDialerTab(): View {
        val v = LayoutInflater.from(this).inflate(R.layout.view_dialer_tab, tabHost, false)
        dialerHero = v.findViewById(R.id.dialerHero)
        dialerActive = v.findViewById(R.id.dialerActive)
        tvDialedNumber = v.findViewById(R.id.tvDialedNumber)
        tvDialerMatchName = v.findViewById(R.id.tvDialerMatchName)
        btnDialerClear = v.findViewById(R.id.btnDialerClear)

        val lv = v.findViewById<ListView>(R.id.lvDialerMatches)
        dialerMatchesAdapter = SimpleContactsAdapter(
            onCall = { DialerLogic.initiateCall(this, it.phone, it.name, it.photoUri) },
            onTap = { dialedNumber = DialerLogic.normalizeNumber(it.phone); renderDialerState() }
        )
        lv.adapter = dialerMatchesAdapter

        val keys = listOf(
            R.id.key1 to "1", R.id.key2 to "2", R.id.key3 to "3",
            R.id.key4 to "4", R.id.key5 to "5", R.id.key6 to "6",
            R.id.key7 to "7", R.id.key8 to "8", R.id.key9 to "9",
            R.id.keyStar to "*", R.id.key0 to "0", R.id.keyHash to "#"
        )
        keys.forEach { (id, digit) ->
            val kv = v.findViewById<View>(id)
            kv.setOnClickListener {
                ViewAnimHelper.playTap(it)
                DialerLogic.playKeyFeedback(this, digit)
                if (dialedNumber.length < 24) dialedNumber += digit
                renderDialerState()
            }
            if (digit == "0") {
                kv.setOnLongClickListener {
                    if (dialedNumber.length < 24) dialedNumber += "+"
                    renderDialerState(); true
                }
            } else if (digit in "2".."9") {
                kv.setOnLongClickListener {
                    val sd = ThemeManager.getSpeedDial(this, digit)
                    if (sd.isNotEmpty()) DialerLogic.initiateCall(this, sd)
                    else GlassToast.show(this, "No speed dial set for $digit")
                    true
                }
            }
        }

        v.findViewById<View>(R.id.btnDialerCall).setOnClickListener {
            ViewAnimHelper.playTap(it)
            if (dialedNumber.isBlank()) {
                val last = DialerLogic.cachedCalls.firstOrNull()?.phone.orEmpty()
                if (last.isNotEmpty()) { dialedNumber = DialerLogic.normalizeNumber(last); renderDialerState() }
                else GlassToast.show(this, "Enter a phone number")
            } else {
                val match = DialerLogic.cachedContacts.firstOrNull { DialerLogic.normalizeNumber(it.phone) == DialerLogic.normalizeNumber(dialedNumber) }
                DialerLogic.initiateCall(this, dialedNumber, match?.name.orEmpty(), match?.photoUri)
            }
        }
        v.findViewById<View>(R.id.btnDialerBackspace).apply {
            setOnClickListener {
                ViewAnimHelper.playTap(it)
                if (dialedNumber.isNotEmpty()) { dialedNumber = dialedNumber.dropLast(1); renderDialerState() }
            }
            setOnLongClickListener { dialedNumber = ""; renderDialerState(); true }
        }
        v.findViewById<View>(R.id.btnDialerAddContact).setOnClickListener {
            ViewAnimHelper.playTap(it)
            startActivity(Intent(Intent.ACTION_INSERT).apply {
                type = ContactsContract.Contacts.CONTENT_TYPE
                if (dialedNumber.isNotBlank()) putExtra(ContactsContract.Intents.Insert.PHONE, dialedNumber)
            })
        }
        btnDialerClear?.setOnClickListener { dialedNumber = ""; renderDialerState() }
        return v
    }

    private fun renderDialerState() {
        val active = dialedNumber.isNotEmpty()
        dialerHero?.visibility = if (active) View.GONE else View.VISIBLE
        dialerActive?.visibility = if (active) View.VISIBLE else View.GONE
        btnDialerClear?.visibility = if (active) View.VISIBLE else View.GONE
        if (active) {
            tvDialedNumber?.text = DialerLogic.formatForDisplay(dialedNumber)
            val norm = DialerLogic.normalizeNumber(dialedNumber)
            val matches = DialerLogic.cachedContacts.filter {
                DialerLogic.normalizeNumber(it.phone).contains(norm) || it.name.lowercase().contains(norm)
            }.take(5)
            dialerMatchesAdapter?.submit(matches)
            val exact = matches.firstOrNull { DialerLogic.normalizeNumber(it.phone) == norm }
            tvDialerMatchName?.text = exact?.name.orEmpty()
            tvDialerMatchName?.visibility = if (exact != null) View.VISIBLE else View.GONE
        }
    }

    // ---- TAB 2: CONTACTS ----
    private fun buildContactsTab(): View {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(buildHeader("Contacts", R.drawable.ic_add) {
            startActivity(Intent(Intent.ACTION_INSERT).apply { type = ContactsContract.Contacts.CONTENT_TYPE })
        })
        val searchBox = EditText(this).apply {
            hint = "Search contacts..."
            setHintTextColor(getColor(R.color.text_secondary))
            setTextColor(getColor(R.color.text_primary))
            textSize = 14.5f; isSingleLine = true
            setBackgroundResource(R.drawable.bg_frosted_chip)
            setPadding(dp(16), 0, dp(16), 0)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44)).apply {
                setMargins(dp(16), 0, dp(16), dp(10))
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) { contactsQuery = s?.toString().orEmpty(); updateContactsList() }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        root.addView(searchBox)

        val lv = ListView(this).apply {
            divider = ColorDrawable(Color.TRANSPARENT); dividerHeight = dp(8)
            setPadding(dp(16), dp(2), dp(16), dp(96)); clipToPadding = false; isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        contactsAdapter = SimpleContactsAdapter(
            onCall = { DialerLogic.initiateCall(this, it.phone, it.name, it.photoUri) },
            onTap = { showContactToolsDialog(it.name, it.phone, it.photoUri) }
        )
        lv.adapter = contactsAdapter
        root.addView(lv)
        updateContactsList()
        return root
    }

    private fun updateContactsList() {
        val q = contactsQuery.trim().lowercase()
        val list = if (q.isEmpty()) DialerLogic.cachedContacts else DialerLogic.cachedContacts.filter {
            it.name.lowercase().contains(q) || it.phone.contains(q)
        }
        contactsAdapter?.submit(list)
    }

    // ---- TAB 3: FAVORITES ----
    private fun buildFavoritesTab(): View {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(buildHeader("Favorites", R.drawable.ic_add) { showAddFavoriteDialog() })
        val lv = ListView(this).apply {
            divider = ColorDrawable(Color.TRANSPARENT); dividerHeight = dp(8)
            setPadding(dp(16), dp(4), dp(16), dp(96)); clipToPadding = false; isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        favoritesAdapter = SimpleFavoritesAdapter(
            onCall = { DialerLogic.initiateCall(this, it.phone, it.name, it.photoUri) },
            onRemove = { ThemeManager.removeFavorite(this, it.phone); updateFavoritesList(); GlassToast.show(this, "Removed from Favorites") },
            onTap = { showContactToolsDialog(it.name, it.phone, it.photoUri) }
        )
        lv.adapter = favoritesAdapter
        root.addView(lv)
        updateFavoritesList()
        return root
    }

    private fun updateFavoritesList() {
        favoritesAdapter?.submit(ThemeManager.getFavorites(this))
    }

    private fun showAddFavoriteDialog() {
        val contacts = DialerLogic.cachedContacts
        if (contacts.isEmpty()) {
            GlassToast.show(this, "No contacts loaded yet")
            return
        }
        val labels = contacts.map { "${it.name} (${it.phone})" }.toTypedArray()
        GlassDialog.Builder(this).setTitle("Add Favorite").setItems(labels) { _, which ->
            val c = contacts[which]
            if (ThemeManager.addFavorite(this, FavoriteItem(c.name, c.phone, c.photoUri))) {
                updateFavoritesList(); GlassToast.show(this, "Added ${c.name} to Favorites")
            } else GlassToast.show(this, "Already in Favorites")
        }.setNegativeButton("Cancel").show()
    }

    // ---- TAB 4: SETTINGS ----
    private fun buildSettingsTab(): View {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(buildHeader("Settings", R.drawable.ic_phone) { DialerLogic.requestDefaultDialer(this, false) })

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false; clipToPadding = false; setPadding(dp(16), dp(4), dp(16), dp(96))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val iosBadgeColors = intArrayOf(
            0xFFFF453A.toInt(), // Coral Red
            0xFF34C759.toInt(), // Emerald Green
            0xFFAF52DE.toInt(), // Purple
            0xFFFF9500.toInt(), // Amber Orange
            0xFF5856D6.toInt(), // Indigo
            0xFF14B8A6.toInt(), // Teal
            0xFFFF2D55.toInt(), // Rose Pink
            0xFF475569.toInt()  // Slate
        )
        var badgeIdx = 0
        fun addRow(title: String, subtitle: String?, iconRes: Int, onClick: () -> Unit): TextView? {
            var subTv: TextView? = null
            val badgeColor = iosBadgeColors[badgeIdx++ % iosBadgeColors.size]
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_frosted_row)
                setPadding(dp(14), dp(13), dp(14), dp(13))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(9) }
                setOnClickListener { ViewAnimHelper.playTap(it); onClick() }
            }
            val iconBadge = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(14) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(10).toFloat()
                    setColor(badgeColor)
                }
                addView(ImageView(this@DialerAppActivity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                    setImageResource(iconRes)
                    setColorFilter(Color.WHITE)
                })
            }
            row.addView(iconBadge)
            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            textCol.addView(TextView(this).apply { text = title; textSize = 15f; setTextColor(getColor(R.color.text_primary)); typeface = Typeface.DEFAULT_BOLD })
            if (subtitle != null) {
                subTv = TextView(this).apply { text = subtitle; textSize = 12.5f; setTextColor(getColor(R.color.text_secondary)) }
                textCol.addView(subTv)
            }
            row.addView(textCol)
            row.addView(ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
                setImageResource(R.drawable.ic_chevron_right); setColorFilter(getColor(R.color.text_secondary))
            })
            col.addView(row)
            return subTv
        }

        tvSettingsProfile = addRow("My Profile", ThemeManager.getProfileName(this), R.drawable.ic_person) { showProfileDialog() }
        addRow("Default Phone App", "Set Premium Dialer as default", R.drawable.ic_phone) { DialerLogic.requestDefaultDialer(this, false) }
        addRow(
            "Popup Notification Background",
            if (ThemeManager.getPopupBgUri(this) != null) "Custom image active (Tap to change or reset)" else "Add custom background image for call popup",
            R.drawable.ic_settings
        ) {
            val opts = arrayOf("Choose Popup Background Image", "Reset to Default LiquidGlass")
            GlassDialog.Builder(this).setTitle("Popup Notification Background").setItems(opts) { _, w ->
                if (w == 0) launchImageOnlyPicker(REQ_PICK_POPUP_BG)
                else { ThemeManager.setPopupBg(this, null); GlassToast.show(this, "Popup background reset to LiquidGlass") }
            }.setNegativeButton("Cancel").show()
        }
        addRow(
            "Call Wallpaper Brightness",
            "${ThemeManager.getCallBgBrightness(this)}% (Tap to increase or decrease)",
            R.drawable.ic_settings
        ) {
            showCallBrightnessDialog()
        }
        addRow(
            "Floating LiquidGlass Call Popup",
            if (FloatingCallPopupManager.canShowOverlay(this)) "Active (Persistent LiquidGlass banner in apps)" else "Tap to allow Display over other apps",
            R.drawable.ic_settings
        ) {
            runCatching {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                GlassToast.show(this, "Allow Display over other apps for LiquidGlass popup")
            }
        }
        addRow(
            "Home Screen Full-Screen Calls",
            if (DialerInCallService.hasUsageAccess(this)) "Active (Full-screen on Lock/Home, Popup in apps)" else "Tap to allow Usage Access for Home Screen detection",
            R.drawable.ic_settings
        ) {
            runCatching {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                GlassToast.show(this, "Enable Usage Access for Premium Dialer")
            }
        }
        addRow("Wallpaper & Video Background", "Custom Photo / Video for Call UI & App UI", R.drawable.ic_video) { showBackgroundDialog() }
        tvAppearanceSub = addRow("Appearance", "Light / Dark / System", R.drawable.ic_sun) { showAppearanceDialog() }
        tvRingtoneSub = addRow("Custom Ringtone", ThemeManager.getCustomRingtoneName(this), R.drawable.ic_volume) { showCustomRingtoneDialog() }
        addRow("Sounds & Vibration", "Dialpad tones and haptic feedback", R.drawable.ic_volume) { showSoundsDialog() }
        addRow("Call Behavior", "Swipe-to-call & confirm options", R.drawable.ic_settings) { showCallBehaviorDialog() }
        addRow("Speed Dial (2-9)", "Long-press keypad digits to call", R.drawable.ic_keypad) { showSpeedDialDialog() }
        addRow("Blocked Numbers", "Manage blocked callers", R.drawable.ic_block) { showBlockedDialog() }
        addRow("About Premium Dialer", "v13 Single-File LiquidGlass Edition", R.drawable.ic_info) {
            GlassDialog.Builder(this).setTitle("Premium Dialer")
                .setMessage("Ultra-fast single-file Kotlin Dialer powered by LiquidGlass with 0ms tab switching and live call notifications.")
                .setPositiveButton("OK").show()
        }

        scroll.addView(col); root.addView(scroll)
        refreshSettingsLabels()
        return root
    }

    private fun refreshSettingsLabels() {
        tvSettingsProfile?.text = ThemeManager.getProfileName(this)
        tvRingtoneSub?.text = ThemeManager.getCustomRingtoneName(this)
        tvAppearanceSub?.text = when (ThemeManager.getThemeMode(this)) {
            ThemeManager.MODE_DARK -> "Dark Mode"
            ThemeManager.MODE_SYSTEM -> "Follow System"
            else -> "Light Mode"
        }
    }

    private fun buildHeader(title: String, actionIcon: Int, onAction: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(10), dp(16), dp(10))
            addView(TextView(this@DialerAppActivity).apply {
                text = title; textSize = 28f; typeface = Typeface.DEFAULT_BOLD
                setTextColor(getColor(R.color.text_primary))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(ImageButton(this@DialerAppActivity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
                setBackgroundResource(R.drawable.bg_frosted_chip)
                setImageResource(actionIcon); setColorFilter(getColor(R.color.text_primary))
                setOnClickListener { ViewAnimHelper.playTap(it); onAction() }
            })
        }
    }

    // ---- CONTACT CALLING INFO & TOOLS DIALOG ----
    private fun showContactToolsDialog(name: String, phone: String, photoUri: String?) {
        val isFav = ThemeManager.isFavorite(this, phone)
        val isBlk = ThemeManager.isBlocked(this, phone)
        val opts = arrayOf(
            "Call ${DialerLogic.formatForDisplay(phone)}",
            "Send SMS",
            if (isFav) "Remove from Favorites" else "Add to Favorites",
            "Copy Number",
            if (isBlk) "Unblock Number" else "Block Number"
        )
        GlassDialog.Builder(this).setTitle(name.ifBlank { phone }).setItems(opts) { _, w ->
            when (w) {
                0 -> DialerLogic.initiateCall(this, phone, name, photoUri)
                1 -> runCatching { startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(phone)))) }
                2 -> {
                    if (isFav) ThemeManager.removeFavorite(this, phone)
                    else ThemeManager.addFavorite(this, FavoriteItem(name.ifBlank { phone }, phone, photoUri))
                    updateFavoritesList()
                    GlassToast.show(this, if (isFav) "Removed from Favorites" else "Added to Favorites")
                }
                3 -> {
                    (getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText("phone", phone))
                    GlassToast.show(this, "Number copied")
                }
                4 -> {
                    if (isBlk) ThemeManager.removeBlockedNumber(this, phone) else ThemeManager.addBlockedNumber(this, phone)
                    GlassToast.show(this, if (isBlk) "Number unblocked" else "Number blocked")
                }
            }
        }.setNegativeButton("Close").show()
    }

    // ---- SETTINGS DIALOGS (All LiquidGlass) ----
    private fun showProfileDialog() {
        val et = EditText(this).apply { setText(ThemeManager.getProfileName(this@DialerAppActivity)); setTextColor(getColor(R.color.text_primary)) }
        GlassDialog.Builder(this).setTitle("Edit Profile Name").setView(et)
            .setPositiveButton("Save") { _, _ -> ThemeManager.setProfileName(this, et.text.toString()); refreshSettingsLabels(); GlassToast.show(this, "Profile updated") }
            .setNegativeButton("Cancel").show()
    }

    private fun showAppearanceDialog() {
        val modes = arrayOf("Light Mode", "Dark Mode", "Follow System")
        GlassDialog.Builder(this).setTitle("Appearance").setSingleChoiceItems(modes, ThemeManager.getThemeMode(this)) { d, w ->
            ThemeManager.setThemeMode(this, w); refreshSettingsLabels(); d.dismiss(); recreate()
        }.setNegativeButton("Cancel").show()
    }

    private fun showSoundsDialog() {
        val opts = arrayOf("Dialpad Tones", "Keypad Vibration")
        val chk = booleanArrayOf(ThemeManager.isSoundEnabled(this), ThemeManager.isVibrationEnabled(this))
        GlassDialog.Builder(this).setTitle("Sounds & Vibration").setMultiChoiceItems(opts, chk) { _, _, _ -> }
            .setPositiveButton("Save") { _, _ ->
                ThemeManager.setSoundEnabled(this, chk[0]); ThemeManager.setVibrationEnabled(this, chk[1])
                GlassToast.show(this, "Sound settings saved")
            }.setNegativeButton("Cancel").show()
    }

    private fun showCallBehaviorDialog() {
        val opts = arrayOf("Swipe Cards to Call", "Swipe Screen to Confirm Call")
        val chk = booleanArrayOf(ThemeManager.isSwipeCardsEnabled(this), ThemeManager.isSwipeConfirmCallEnabled(this))
        GlassDialog.Builder(this).setTitle("Call Behavior").setMultiChoiceItems(opts, chk) { _, _, _ -> }
            .setPositiveButton("Save") { _, _ ->
                ThemeManager.setSwipeCardsEnabled(this, chk[0]); ThemeManager.setSwipeConfirmCallEnabled(this, chk[1])
                GlassToast.show(this, "Call behavior saved")
            }.setNegativeButton("Cancel").show()
    }

    private fun showSpeedDialDialog() {
        val digits = (2..9).map { d -> "$d -> ${ThemeManager.getSpeedDial(this, d.toString()).ifBlank { "Not set" }}" }.toTypedArray()
        GlassDialog.Builder(this).setTitle("Speed Dial").setItems(digits) { _, idx ->
            val digit = (idx + 2).toString()
            val et = EditText(this).apply { hint = "Phone number"; setText(ThemeManager.getSpeedDial(this@DialerAppActivity, digit)); setTextColor(getColor(R.color.text_primary)) }
            GlassDialog.Builder(this).setTitle("Speed Dial $digit").setView(et)
                .setPositiveButton("Save") { _, _ -> ThemeManager.setSpeedDial(this, digit, et.text.toString()); GlassToast.show(this, "Speed dial $digit updated") }
                .setNegativeButton("Cancel").show()
        }.setNegativeButton("Close").show()
    }

    private fun showBlockedDialog() {
        val list = ThemeManager.getBlockedNumbers(this)
        val items = (list.map { "Unblock: $it" } + "Add Number to Block").toTypedArray()
        GlassDialog.Builder(this).setTitle("Blocked Numbers").setItems(items) { _, w ->
            if (w < list.size) {
                ThemeManager.removeBlockedNumber(this, list[w]); GlassToast.show(this, "Unblocked ${list[w]}")
            } else {
                val et = EditText(this).apply { hint = "+91..."; setTextColor(getColor(R.color.text_primary)) }
                GlassDialog.Builder(this).setTitle("Block Number").setView(et)
                    .setPositiveButton("Block") { _, _ -> ThemeManager.addBlockedNumber(this, et.text.toString()); GlassToast.show(this, "Number blocked") }
                    .setNegativeButton("Cancel").show()
            }
        }.setNegativeButton("Close").show()
    }

    private fun showCallBrightnessDialog() {
        val current = ThemeManager.getCallBgBrightness(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(4))
        }
        val tvVal = TextView(this).apply {
            text = "Brightness: $current%"
            setTextColor(getColor(R.color.text_primary))
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, 0, 0, dp(10))
        }
        val seek = SeekBar(this).apply {
            max = 140 // 40%..180%
            progress = (current - 40).coerceIn(0, 140)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    tvVal.text = "Brightness: ${p + 40}%"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        val presets = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        }
        listOf(70 to "Dim", 100 to "Normal", 140 to "Bright", 180 to "Max").forEach { (pct, lbl) ->
            val btn = TextView(this).apply {
                text = lbl
                setTextColor(getColor(R.color.text_primary))
                textSize = 12f
                setBackgroundResource(R.drawable.bg_frosted_chip)
                setPadding(dp(12), dp(7), dp(12), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(6)
                }
                setOnClickListener { seek.progress = (pct - 40).coerceIn(0, 140) }
            }
            presets.addView(btn)
        }
        box.addView(tvVal); box.addView(seek); box.addView(presets)
        GlassDialog.Builder(this)
            .setTitle("Call Wallpaper Brightness")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                val v = seek.progress + 40
                ThemeManager.setCallBgBrightness(this, v)
                GlassToast.show(this, "Call wallpaper brightness set to $v%")
                tabViews[4]?.let { old -> (old.parent as? ViewGroup)?.removeView(old) }
                tabViews[4] = null
                if (activeTab == 4) switchTab(4, false)
            }
            .setNegativeButton("Cancel")
            .show()
    }

    private fun showBackgroundDialog() {
        val opts = arrayOf(
            "Call UI Background (Image / Video)",
            "App UI Background (Image / Video)",
            "Popup Notification Background (Image)",
            "Reset Call UI Background",
            "Reset App UI Background",
            "Reset Popup Notification Background"
        )
        GlassDialog.Builder(this).setTitle("Wallpaper & Video Background").setItems(opts) { _, w ->
            when (w) {
                0 -> launchMediaPicker(REQ_PICK_CALL_BG)
                1 -> launchMediaPicker(REQ_PICK_APP_BG)
                2 -> launchImageOnlyPicker(REQ_PICK_POPUP_BG)
                3 -> { ThemeManager.setCallBg(this, null, false); GlassToast.show(this, "Call UI background reset") }
                4 -> { ThemeManager.setAppBg(this, null, false); applyAppBackdrop(); GlassToast.show(this, "App UI background reset") }
                5 -> { ThemeManager.setPopupBg(this, null); GlassToast.show(this, "Popup notification background reset") }
            }
        }.setNegativeButton("Cancel").show()
    }

    private fun launchImageOnlyPicker(req: Int) {
        runCatching {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            @Suppress("DEPRECATION") startActivityForResult(i, req)
        }.onFailure { GlassToast.show(this, "Unable to open image picker") }
    }

    private fun showCustomRingtoneDialog() {
        val currentUri = ThemeManager.getCustomRingtoneUri(this)
        val currentName = ThemeManager.getCustomRingtoneName(this)
        val previewLabel = if (CustomRingtonePlayer.isPlaying) "Stop Ringtone Preview" else "Preview Current Ringtone"
        val items = arrayOf(
            "Choose Audio File (MP3 / WAV / OGG)",
            "Choose System Ringtone",
            previewLabel,
            "Reset to Default Ringtone"
        )
        GlassDialog.Builder(this)
            .setTitle("Custom Ringtone ($currentName)")
            .setItems(items) { _, w ->
                when (w) {
                    0 -> launchAudioFilePicker()
                    1 -> launchSystemRingtonePicker()
                    2 -> {
                        if (CustomRingtonePlayer.isPlaying) {
                            CustomRingtonePlayer.stop()
                            GlassToast.show(this, "Ringtone preview stopped")
                        } else if (!currentUri.isNullOrBlank()) {
                            val playing = CustomRingtonePlayer.preview(this, currentUri)
                            GlassToast.show(this, if (playing) "Playing: $currentName" else "Unable to play ringtone")
                        } else {
                            val defUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)?.toString()
                            if (!defUri.isNullOrBlank()) {
                                CustomRingtonePlayer.preview(this, defUri)
                                GlassToast.show(this, "Playing Default System Ringtone")
                            }
                        }
                    }
                    3 -> {
                        CustomRingtonePlayer.stop()
                        ThemeManager.setCustomRingtone(this, null, null)
                        refreshSettingsLabels()
                        GlassToast.show(this, "Ringtone reset to Default")
                    }
                }
            }
            .setNegativeButton("Close") { _, _ -> CustomRingtonePlayer.stop() }
            .show()
    }

    private fun launchAudioFilePicker() {
        CustomRingtonePlayer.stop()
        runCatching {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "audio/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            @Suppress("DEPRECATION") startActivityForResult(intent, REQ_PICK_RINGTONE_FILE)
        }.onFailure { GlassToast.show(this, "Unable to open audio picker") }
    }

    private fun launchSystemRingtonePicker() {
        CustomRingtonePlayer.stop()
        runCatching {
            val existing = ThemeManager.getCustomRingtoneUri(this)?.let { runCatching { Uri.parse(it) }.getOrNull() }
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Custom Ringtone")
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existing)
            }
            @Suppress("DEPRECATION") startActivityForResult(intent, REQ_PICK_SYSTEM_RINGTONE)
        }.onFailure { GlassToast.show(this, "Unable to open system ringtones") }
    }

    private fun resolveAudioDisplayName(uri: Uri): String {
        runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val name = c.getString(0)?.trim()
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        runCatching {
            val title = RingtoneManager.getRingtone(this, uri)?.getTitle(this)?.trim()
            if (!title.isNullOrBlank()) return title
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "Custom Ringtone"
    }

    private fun launchMediaPicker(req: Int) {
        runCatching {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            @Suppress("DEPRECATION") startActivityForResult(i, req)
        }.onFailure { GlassToast.show(this, "Unable to open media picker") }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        if (requestCode == REQ_PICK_SYSTEM_RINGTONE) {
            @Suppress("DEPRECATION")
            val pickedUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (pickedUri != null) {
                val title = resolveAudioDisplayName(pickedUri)
                ThemeManager.setCustomRingtone(this, pickedUri.toString(), title)
                refreshSettingsLabels()
                GlassToast.show(this, "Ringtone set: $title")
            }
            return
        }
        val uri = data?.data ?: return
        runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        if (requestCode == REQ_PICK_RINGTONE_FILE) {
            val title = resolveAudioDisplayName(uri)
            ThemeManager.setCustomRingtone(this, uri.toString(), title)
            refreshSettingsLabels()
            GlassToast.show(this, "Custom ringtone set: $title")
            return
        }
        val mime = contentResolver.getType(uri).orEmpty().lowercase()
        val isVid = mime.startsWith("video/") || uri.toString().lowercase().let { it.endsWith(".mp4") || it.endsWith(".mkv") || it.endsWith(".webm") }
        when (requestCode) {
            REQ_PICK_CALL_BG -> { ThemeManager.setCallBg(this, uri.toString(), isVid); GlassToast.show(this, if (isVid) "Call UI video set" else "Call UI image set") }
            REQ_PICK_APP_BG -> { ThemeManager.setAppBg(this, uri.toString(), isVid); applyAppBackdrop(); GlassToast.show(this, if (isVid) "App UI video set" else "App UI image set") }
            REQ_PICK_POPUP_BG -> { ThemeManager.setPopupBg(this, uri.toString()); DialerInCallService.refreshNotificationFromUi(this); GlassToast.show(this, "Popup notification background image set") }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (DialerLogic.handleCallPermissionResult(this, requestCode, grantResults)) return
        refreshAllDataAsync()
    }

    private fun refreshAllDataAsync() {
        DialerLogic.loadCallLogAsync(this) { if (!isFinishing) updateRecentsList() }
        DialerLogic.loadContactsAsync(this) { if (!isFinishing) { updateContactsList(); if (activeTab == 1) renderDialerState() } }
    }

    // ---- ULTRA-FAST ADAPTERS (Zero GPU Blur per Row = 120fps) ----
    private fun createRowShell(): Pair<LinearLayout, RowRefs> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.bg_frosted_row)
            setPadding(dp(14), dp(11), dp(14), dp(11))
        }
        val avatarBox = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)) }
        val tvInit = TextView(this).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundResource(R.drawable.bg_avatar_circle); gravity = Gravity.CENTER
            setTextColor(getColor(R.color.primary_blue)); textSize = 16f; typeface = Typeface.DEFAULT_BOLD
        }
        val ivAv = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            visibility = View.GONE
        }
        avatarBox.addView(tvInit); avatarBox.addView(ivAv); row.addView(avatarBox)

        val mid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(12); marginEnd = dp(8) }
        }
        val topLine = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val tvName = TextView(this).apply {
            textSize = 15.5f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; typeface = Typeface.DEFAULT_BOLD
            setTextColor(getColor(R.color.text_primary))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvTime = TextView(this).apply { textSize = 11.5f; setTextColor(getColor(R.color.text_tertiary)) }
        topLine.addView(tvName); topLine.addView(tvTime); mid.addView(topLine)

        val subLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(3) }
        }
        val ivType = ImageView(this).apply { layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginEnd = dp(5) }; visibility = View.GONE }
        val tvSub = TextView(this).apply { textSize = 12.5f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setTextColor(getColor(R.color.text_secondary)) }
        subLine.addView(ivType); subLine.addView(tvSub); mid.addView(subLine)
        row.addView(mid)

        val btnExtra = ImageButton(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(6) }
            setBackgroundResource(R.drawable.bg_frosted_chip); isFocusable = false; visibility = View.GONE
        }
        val btnCall = ImageButton(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            setBackgroundResource(R.drawable.bg_pill_icon_blue); setImageResource(R.drawable.ic_phone)
            setColorFilter(getColor(R.color.primary_blue)); isFocusable = false
        }
        row.addView(btnExtra); row.addView(btnCall)
        return row to RowRefs(tvInit, ivAv, tvName, tvTime, ivType, tvSub, btnExtra, btnCall)
    }

    private data class RowRefs(
        val tvInit: TextView, val ivAv: ImageView, val tvName: TextView, val tvTime: TextView,
        val ivType: ImageView, val tvSub: TextView, val btnExtra: ImageButton, val btnCall: ImageButton
    )

    private inner class SimpleRecentsAdapter(val onCall: (CallLogItem) -> Unit, val onTap: (CallLogItem) -> Unit) : BaseAdapter() {
        private val list = mutableListOf<CallLogItem>()
        fun submit(items: List<CallLogItem>) { list.clear(); list.addAll(items); notifyDataSetChanged() }
        override fun getCount() = list.size
        override fun getItem(p: Int) = list[p]
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(p: Int, cv: View?, parent: ViewGroup?): View {
            val v: View; val r: RowRefs
            if (cv == null) { val pair = createRowShell(); v = pair.first; r = pair.second; v.tag = r } else { v = cv; r = cv.tag as RowRefs }
            val item = list[p]
            r.tvName.text = item.displayName()
            r.tvTime.text = DialerLogic.formatTimestamp(item.timestamp)
            AvatarHelper.bind(r.ivAv, r.tvInit, item.photoUri, item.initial())
            r.ivType.visibility = View.VISIBLE
            val ph = DialerLogic.formatForDisplay(item.phone)
            when (item.type) {
                CallType.MISSED -> { r.ivType.setImageResource(R.drawable.ic_call_missed); r.ivType.setColorFilter(getColor(R.color.call_missed)); r.tvName.setTextColor(getColor(R.color.call_missed)); r.tvSub.text = "Missed · $ph" }
                CallType.INCOMING -> { r.ivType.setImageResource(R.drawable.ic_call_incoming); r.ivType.setColorFilter(getColor(R.color.call_incoming)); r.tvName.setTextColor(getColor(R.color.text_primary)); r.tvSub.text = "Incoming · $ph" }
                CallType.OUTGOING -> { r.ivType.setImageResource(R.drawable.ic_call_outgoing); r.ivType.setColorFilter(getColor(R.color.call_outgoing)); r.tvName.setTextColor(getColor(R.color.text_primary)); r.tvSub.text = "Outgoing · $ph" }
            }
            r.btnCall.setOnClickListener { ViewAnimHelper.playTap(it); onCall(item) }
            ViewAnimHelper.attachSwipeToCall(v, { ThemeManager.isSwipeCardsEnabled(this@DialerAppActivity) }, { onTap(item) }, { onCall(item) })
            return v
        }
    }

    private inner class SimpleContactsAdapter(val onCall: (ContactItem) -> Unit, val onTap: (ContactItem) -> Unit) : BaseAdapter() {
        private val list = mutableListOf<ContactItem>()
        fun submit(items: List<ContactItem>) { list.clear(); list.addAll(items); notifyDataSetChanged() }
        override fun getCount() = list.size
        override fun getItem(p: Int) = list[p]
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(p: Int, cv: View?, parent: ViewGroup?): View {
            val v: View; val r: RowRefs
            if (cv == null) { val pair = createRowShell(); v = pair.first; r = pair.second; v.tag = r } else { v = cv; r = cv.tag as RowRefs }
            val item = list[p]
            r.tvName.text = item.name; r.tvName.setTextColor(getColor(R.color.text_primary))
            r.tvTime.text = ""; r.ivType.visibility = View.GONE
            r.tvSub.text = DialerLogic.formatForDisplay(item.phone)
            AvatarHelper.bind(r.ivAv, r.tvInit, item.photoUri, item.initial())
            r.btnCall.setOnClickListener { ViewAnimHelper.playTap(it); onCall(item) }
            ViewAnimHelper.attachSwipeToCall(v, { ThemeManager.isSwipeCardsEnabled(this@DialerAppActivity) }, { onTap(item) }, { onCall(item) })
            return v
        }
    }

    private inner class SimpleFavoritesAdapter(val onCall: (FavoriteItem) -> Unit, val onRemove: (FavoriteItem) -> Unit, val onTap: (FavoriteItem) -> Unit) : BaseAdapter() {
        private val list = mutableListOf<FavoriteItem>()
        fun submit(items: List<FavoriteItem>) { list.clear(); list.addAll(items); notifyDataSetChanged() }
        override fun getCount() = list.size
        override fun getItem(p: Int) = list[p]
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(p: Int, cv: View?, parent: ViewGroup?): View {
            val v: View; val r: RowRefs
            if (cv == null) { val pair = createRowShell(); v = pair.first; r = pair.second; v.tag = r } else { v = cv; r = cv.tag as RowRefs }
            val item = list[p]
            r.tvName.text = item.name; r.tvName.setTextColor(getColor(R.color.text_primary))
            r.tvTime.text = ""; r.ivType.visibility = View.GONE
            r.tvSub.text = DialerLogic.formatForDisplay(item.phone)
            AvatarHelper.bind(r.ivAv, r.tvInit, item.photoUri, item.initial())
            r.btnExtra.visibility = View.VISIBLE; r.btnExtra.setImageResource(R.drawable.ic_star_filled); r.btnExtra.setColorFilter(getColor(R.color.warning_amber))
            r.btnExtra.setOnClickListener { ViewAnimHelper.playTap(it); onRemove(item) }
            r.btnCall.setOnClickListener { ViewAnimHelper.playTap(it); onCall(item) }
            ViewAnimHelper.attachSwipeToCall(v, { ThemeManager.isSwipeCardsEnabled(this@DialerAppActivity) }, { onTap(item) }, { onCall(item) })
            return v
        }
    }

    companion object {
        private const val REQ_PICK_CALL_BG = 5201
        private const val REQ_PICK_APP_BG = 5202
        private const val REQ_PICK_POPUP_BG = 5203
        private const val REQ_PICK_RINGTONE_FILE = 5204
        private const val REQ_PICK_SYSTEM_RINGTONE = 5205
    }
}

// ============================================================================
// 7. LIQUIDGLASS INCOMING / IN-CALL ACTIVITY
// ============================================================================
class IncomingCallActivity : Activity(), DialerInCallService.CallStateListener {

    private var posterAnimator: ObjectAnimator? = null
    private var incomingDotAnimator: ObjectAnimator? = null
    private var promptShimmerAnimator: ObjectAnimator? = null
    private var waveAnimator: AnimatorSet? = null
    private var toneGenerator: ToneGenerator? = null
    private var mediaRecorder: MediaRecorder? = null
    private var currentRecordingPath: String? = null

    private val timerHandler = Handler(Looper.getMainLooper())
    private var elapsedSeconds = 0
    private var isCallActive = false
    private var isCallAnswered = false
    private var isFromTelecom = false
    private var isSilenced = false
    private var isMuted = false
    private var isSpeakerOn = false
    private var isBluetoothOn = false
    private var isVideoMode = false
    private var isOnHold = false
    private var isRecording = false
    private var isSheetExpanded = false
    private var isQuickReplyOpen = false
    private var needsFluidOpenAnim = false
    private var isSeamlessPopupExpandPending = false
    private var transitionController: FullScreenTransitionController? = null
    private var skipFinishTransition = false
    private var callerDisplayName = ""
    private var callerPhotoUriStr: String? = null
    private var backInvokedCallback: Any? = null

    private var callerPhone: String = ""

    private lateinit var callTransitionScrim: View
    private lateinit var callLowerBorderGlow: View
    private lateinit var callSurfaceContainer: FrameLayout
    private lateinit var callForegroundContainer: FrameLayout
    private lateinit var ivCallerPoster: ImageView
    private lateinit var posterHeader: LinearLayout
    private lateinit var posterScrim: View
    private lateinit var incomingDot: View
    private lateinit var tvCallStatus: TextView
    private lateinit var tvSlidePrompt: TextView
    private lateinit var slideAcceptThumb: View
    private lateinit var glassStatusPill: LiquidGlassView
    private lateinit var btnDeclineGlass: LiquidGlassView
    private lateinit var slideAnswerTrack: LiquidGlassView
    private lateinit var inCallGlassDock: LiquidGlassView
    private lateinit var waveContainer: LinearLayout
    private lateinit var incomingContainer: LinearLayout
    private lateinit var inCallContainer: LinearLayout
    private lateinit var quickReplyGlassSheet: LiquidGlassView
    private lateinit var expandableGlassSheet: LiquidGlassView
    private lateinit var sheetControlsGrid: LinearLayout
    private lateinit var sheetKeypadPanel: LinearLayout
    private lateinit var tvDialedDigits: TextView
    private lateinit var ivMore: ImageView

    private lateinit var btnSpeaker: View
    private lateinit var btnMute: View
    private lateinit var btnAddCall: View
    private lateinit var btnVideo: View
    private lateinit var btnHold: View
    private lateinit var btnRecord: View
    private lateinit var ivRecord: ImageView
    private lateinit var tvRecord: TextView

    private val timerRunnable = object : Runnable {
        override fun run() {
            if (isCallAnswered && !isOnHold) {
                elapsedSeconds++
                updateActiveStatusText()
            }
            if (isCallAnswered) {
                timerHandler.postDelayed(this, 1000L)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        val transitionToken = intent.getLongExtra(EXTRA_TRANSITION_TOKEN, 0L)
        isSeamlessPopupExpandPending = intent.getBooleanExtra(EXTRA_FROM_POPUP, false) && transitionToken != 0L
        CallPresentationCoordinator.log("IncomingCallActivity.onCreate fromPopup=$isSeamlessPopupExpandPending token=$transitionToken")
        if (isSeamlessPopupExpandPending) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
                } else {
                    @Suppress("DEPRECATION")
                    overridePendingTransition(0, 0)
                }
            }
        } else if (CallPresentationCoordinator.state != CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
            FloatingCallPopupManager.dismissImmediate("activity_onCreate")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { window.setDecorFitsSystemWindows(false) } else { @Suppress("DEPRECATION") window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION }
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        setContentView(R.layout.activity_incoming_call)

        toneGenerator = runCatching { ToneGenerator(AudioManager.STREAM_DTMF, 65) }.getOrNull()
        DialerInCallService.listener = this

        bindViews()
        configureLiquidGlass()
        startAmbientAnimations()
        setupIncomingInteractions()
        setupInCallInteractions()
        applyCallerExtras()
        registerPlatformBackHandler()
        // Defer hidden DTMF keypad inflation off the critical tap-to-destination-ready path
        callSurfaceContainer.post { if (!isFinishing && !isDestroyed) buildDtmfKeypad() }
    }

    private fun bindViews() {
        callTransitionScrim = findViewById(R.id.callTransitionScrim)
        callLowerBorderGlow = findViewById(R.id.callLowerBorderGlow)
        callSurfaceContainer = findViewById(R.id.callSurfaceContainer)
        callForegroundContainer = findViewById(R.id.callForegroundContainer)
        applySystemBarAndCutoutInsets()
        ivCallerPoster = findViewById(R.id.ivCallerPoster)
        posterHeader = findViewById(R.id.posterHeader)
        posterScrim = findViewById(R.id.posterScrim)
        incomingDot = findViewById(R.id.incomingDot)
        tvCallStatus = findViewById(R.id.tvCallStatus)
        tvSlidePrompt = findViewById(R.id.tvSlidePrompt)
        slideAcceptThumb = findViewById(R.id.slideAcceptThumb)
        glassStatusPill = findViewById(R.id.glassStatusPill)
        btnDeclineGlass = findViewById(R.id.btnDeclineGlass)
        slideAnswerTrack = findViewById(R.id.slideAnswerTrack)
        inCallGlassDock = findViewById(R.id.inCallGlassDock)
        waveContainer = findViewById(R.id.waveContainer)
        incomingContainer = findViewById(R.id.incomingContainer)
        inCallContainer = findViewById(R.id.inCallContainer)
        quickReplyGlassSheet = findViewById(R.id.quickReplyGlassSheet)
        expandableGlassSheet = findViewById(R.id.expandableGlassSheet)
        sheetControlsGrid = findViewById(R.id.sheetControlsGrid)
        sheetKeypadPanel = findViewById(R.id.sheetKeypadPanel)
        tvDialedDigits = findViewById(R.id.tvDialedDigits)
        ivMore = findViewById(R.id.ivMore)

        btnSpeaker = findViewById(R.id.btnSpeaker)
        btnMute = findViewById(R.id.btnMute)
        btnAddCall = findViewById(R.id.btnAddCall)
        btnVideo = findViewById(R.id.btnVideo)
        btnHold = findViewById(R.id.btnHold)
        btnRecord = findViewById(R.id.btnRecord)
        ivRecord = findViewById(R.id.ivRecord)
        tvRecord = findViewById(R.id.tvRecord)
        transitionController = FullScreenTransitionController(
            callSurfaceContainer, callTransitionScrim, callLowerBorderGlow,
            ivCallerPoster, posterHeader, incomingContainer
        )
        activeInstanceRef = WeakReference(this)
    }

    private fun configureLiquidGlass() {
        val btnRemind = findViewById<LiquidGlassView>(R.id.btnRemind)
        val btnMessage = findViewById<LiquidGlassView>(R.id.btnMessage)
        val btnSilence = findViewById<LiquidGlassView>(R.id.btnSilence)

        val pressableGlass = listOf(
            glassStatusPill, btnRemind, btnMessage, btnSilence,
            btnDeclineGlass, quickReplyGlassSheet, inCallGlassDock, expandableGlassSheet
        )
        pressableGlass.forEach { glass ->
            glass.enableDynamicBackground = true
            glass.enableSensorHighlight = false
            glass.enablePressEffect = true
            glass.pressScale = 1.04f
            glass.refractionFalloff = 2.0f
            glass.dispersionStrength = 0.12f
            glass.collectFrameStats = false
        }

        slideAnswerTrack.enableDynamicBackground = true
        slideAnswerTrack.enableSensorHighlight = false
        slideAnswerTrack.enablePressEffect = false
        slideAnswerTrack.refractionFalloff = 2.0f
        slideAnswerTrack.dispersionStrength = 0.16f
        slideAnswerTrack.collectFrameStats = false
    }

    private fun applyCallerExtras() {
        val callerName = intent.getStringExtra(EXTRA_NAME).orEmpty()
        callerPhone = intent.getStringExtra(EXTRA_PHONE).orEmpty()
        val photoUri = intent.getStringExtra(EXTRA_PHOTO_URI)
        callerDisplayName = callerName
        callerPhotoUriStr = photoUri
        val mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_INCOMING
        isFromTelecom = intent.getBooleanExtra(EXTRA_FROM_TELECOM, false)

        val tvName = findViewById<TextView>(R.id.tvCallerName)
        val tvNum = findViewById<TextView>(R.id.tvCallerNumber)
        tvNum?.visibility = View.GONE
        val hasSavedName = callerName.isNotBlank() && callerName != callerPhone
        val displayTitle = if (hasSavedName) callerName else if (callerPhone.isNotBlank()) DialerLogic.formatForDisplay(callerPhone) else "Unknown"
        tvName?.text = displayTitle
        // Keep Contact Name huge (54sp) and Unknown Number big & crisp (36sp) so it fits cleanly!
        tvName?.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (hasSavedName && displayTitle.length <= 14) 54f else if (hasSavedName) 40f else 36f)
        if (!photoUri.isNullOrBlank()) {
            try {
                ivCallerPoster.setImageURI(Uri.parse(photoUri))
            } catch (_: Exception) {
            }
        }
        applyCustomCallBackdrop()

        val replies = ThemeManager.getQuickReplies(this)
        findViewById<TextView>(R.id.replyOption1).text = replies[0]
        findViewById<TextView>(R.id.replyOption2).text = replies[1]
        findViewById<TextView>(R.id.replyOption3).text = replies[2]

        val fromPopup = intent.getBooleanExtra(EXTRA_FROM_POPUP, false)
        if (fromPopup) {
            isSeamlessPopupExpandPending = true
            runPopupToFullScreenContinuousExpand()
            if (DialerInCallService.isCurrentlyAnswered()) {
                syncWithAlreadyAnsweredCall()
            } else if (mode == MODE_OUTGOING) {
                enterRingingOutgoingState()
            }
        } else {
            applyFluidOpeningAnimation()
            if (DialerInCallService.isCurrentlyAnswered()) {
                syncWithAlreadyAnsweredCall()
            } else if (mode == MODE_OUTGOING) {
                enterRingingOutgoingState()
            } else {
                playEntranceChoreography()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        isClosingWithAnim = false
        needsFluidOpenAnim = false
        val newName = intent.getStringExtra(EXTRA_NAME).orEmpty()
        val newPhone = intent.getStringExtra(EXTRA_PHONE).orEmpty()
        if (newName.isNotBlank() || newPhone.isNotBlank()) {
            val hasSavedName = newName.isNotBlank() && newName != newPhone
            val displayTitle = if (hasSavedName) newName else DialerLogic.formatForDisplay(newPhone)
            findViewById<TextView>(R.id.tvCallerName)?.let { tv ->
                tv.text = displayTitle
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (hasSavedName && displayTitle.length <= 14) 54f else if (hasSavedName) 40f else 36f)
            }
            findViewById<TextView>(R.id.tvCallerNumber)?.visibility = View.GONE
        }
        if (intent.getBooleanExtra(EXTRA_FROM_POPUP, false)) {
            isSeamlessPopupExpandPending = true
            runPopupToFullScreenContinuousExpand()
        } else {
            applyFluidOpeningAnimation()
        }
        if (DialerInCallService.isCurrentlyAnswered()) {
            syncWithAlreadyAnsweredCall()
        }
    }

    private fun applySystemBarAndCutoutInsets() {
        val baseHoriz = dp(20)
        val baseTop = dp(18)
        val baseBottom = dp(24)
        callForegroundContainer.setOnApplyWindowInsetsListener { view, insets ->
            val topInset: Int
            val bottomInset: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val sys = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                topInset = sys.top
                bottomInset = sys.bottom
            } else {
                @Suppress("DEPRECATION")
                val cutTop = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) insets.displayCutout?.safeInsetTop ?: 0 else 0
                @Suppress("DEPRECATION")
                topInset = maxOf(insets.systemWindowInsetTop, cutTop)
                @Suppress("DEPRECATION")
                bottomInset = insets.systemWindowInsetBottom
            }
            view.setPadding(baseHoriz, topInset + baseTop, baseHoriz, bottomInset + baseBottom)
            insets
        }
        callForegroundContainer.requestApplyInsets()
    }

    /**
     * HERO TRANSITION: ColorOS 17 + iOS-inspired Lower-Border-Origin Full-Screen Expansion (960ms).
     * - Converts captured popup screen-space Rect into destination-local view coordinates ONCE.
     * - Guards against zero-sized destination before layout.
     * - Drives ALL geometry (lower-border downward sweep, horizontal spread, top rise, corner morph,
     *   scrim, lower-border glow, poster settle, header glide, controls reveal) from ONE master progress t!
     * - Respects Android ANIMATOR_DURATION_SCALE == 0 (instant accessible reveal, never hidden).
     */
    private fun resolvePopupScreenRect(): RectF? {
        FloatingCallPopupManager.getCurrentLivePopupScreenRect()?.let { return it }
        CallPresentationCoordinator.lastKnownPopupScreenRect?.let { return it }
        val density = resources.displayMetrics.density
        val l = intent.getIntExtra(EXTRA_POPUP_LEFT, -1)
        val t = intent.getIntExtra(EXTRA_POPUP_TOP, -1)
        val w = intent.getIntExtra(EXTRA_POPUP_WIDTH, -1)
        val h = intent.getIntExtra(EXTRA_POPUP_HEIGHT, -1)
        return if (l >= 0 && t >= 0 && w > 0 && h > 0) {
            RectF(l.toFloat(), t.toFloat(), (l + w).toFloat(), (t + h).toFloat())
        } else null
    }

    private fun runPopupToFullScreenContinuousExpand() {
        val controller = transitionController ?: return
        val token = intent.getLongExtra(EXTRA_TRANSITION_TOKEN, 0L)
        intent.removeExtra(EXTRA_FROM_POPUP)
        intent.removeExtra(EXTRA_TRANSITION_TOKEN)

        controller.extendFromPopup(
            popupBoundsProvider = { resolvePopupScreenRect() },
            motionDisabled = CallMotionTokens.isMotionDisabled(this),
            onFirstFrameReady = { _ ->
                isSeamlessPopupExpandPending = false
                CallPresentationCoordinator.onActivityFirstFrameTakeover(token)
            },
            onCompleted = { _, normal ->
                isSeamlessPopupExpandPending = false
                CallPresentationCoordinator.completePopupExpand(token)
                if (normal) {
                    incomingContainer.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED)
                }
            }
        )
    }

    /**
     * CASE 02 (Rapid Reverse -> Reopen): Retargets active collapse directly back to Full-Screen
     * from current rendered progress with ZERO Activity recreation or snap!
     */
    fun retargetCollapseBackToFullScreen(): Boolean {
        val controller = transitionController ?: return false
        if (CallPresentationCoordinator.state != CallUiState.COLLAPSING_TO_POPUP) return false
        val token = CallPresentationCoordinator.beginPopupExpand()
        if (token == 0L) return false
        isClosingWithAnim = false
        skipFinishTransition = false
        controller.retargetToFullScreen { _, normal ->
            CallPresentationCoordinator.completePopupExpand(token)
            if (normal) {
                incomingContainer.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED)
            }
        }
        return true
    }

    private fun startReverseCollapseToPopup(): Boolean {
        val controller = transitionController ?: return false
        if (isClosingWithAnim || CallPresentationCoordinator.state == CallUiState.COLLAPSING_TO_POPUP) return true
        if (!DialerInCallService.isIncomingRingingActive() ||
            isCallAnswered ||
            !FloatingCallPopupManager.canShowOverlay(this) ||
            DialerInCallService.isDeviceLockedOrScreenOff(this)
        ) {
            return false
        }

        val wasMidExpand = controller.isRunning ||
            CallPresentationCoordinator.state == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN
        val collapseToken = CallPresentationCoordinator.beginCollapseToPopup()
        if (collapseToken == 0L) return false

        isClosingWithAnim = true
        if (wasMidExpand) {
            FloatingCallPopupManager.dismissImmediate("back_mid_expand_cleanup", force = true)
        }

        CallPresentationCoordinator.startFramePacingMonitor("fullscreen_to_popup_collapse")
        var popupPreAttached = false
        controller.reverseToPopup(
            popupBoundsProvider = { resolvePopupScreenRect() },
            fromCurrentIfMidExpand = wasMidExpand,
            motionDisabled = CallMotionTokens.isMotionDisabled(this),
            onTailCrossfade = { curP ->
                if (curP <= 0.26f) {
                    if (!popupPreAttached && DialerInCallService.isIncomingRingingActive() && !isCallAnswered) {
                        popupPreAttached = FloatingCallPopupManager.showImmediateForReverseTakeover(
                            this@IncomingCallActivity,
                            CallPresentationCoordinator.activeSessionId,
                            callerDisplayName,
                            callerPhone,
                            callerPhotoUriStr,
                            initialAlpha = 0f
                        )
                    }
                    if (popupPreAttached) {
                        val crossT = ((0.26f - curP) / 0.26f).coerceIn(0f, 1f)
                        FloatingCallPopupManager.setReverseTakeoverAlpha(crossT)
                        callSurfaceContainer.alpha = (1f - crossT * 0.85f).coerceIn(0.15f, 1f)
                    }
                }
            },
            onCompleted = { gen, normal ->
                if (normal) {
                    completeReverseCollapseHandoff(collapseToken, gen, popupPreAttached)
                } else {
                    isClosingWithAnim = false
                    callSurfaceContainer.alpha = 1f
                }
            }
        )
        return true
    }

    private fun completeReverseCollapseHandoff(collapseToken: Long, gen: Long, alreadyAttached: Boolean) {
        if (isFinishing || isDestroyed) {
            isClosingWithAnim = false
            return
        }
        val controller = transitionController
        if (controller == null || controller.currentGeneration != gen) {
            isClosingWithAnim = false
            return
        }
        if (DialerInCallService.isIncomingRingingActive() && !isCallAnswered) {
            val attached = if (alreadyAttached && FloatingCallPopupManager.isShowing) {
                FloatingCallPopupManager.finalizeReverseTakeoverInteractive()
                true
            } else {
                FloatingCallPopupManager.showImmediateForReverseTakeover(
                    this,
                    CallPresentationCoordinator.activeSessionId,
                    callerDisplayName,
                    callerPhone,
                    callerPhotoUriStr,
                    initialAlpha = 1f
                )
            }
            if (attached) {
                CallPresentationCoordinator.completeCollapseToPopup(collapseToken)
                // Token-guarded postOnAnimation: if user retargets Extend before next frame, finish() is aborted!
                callSurfaceContainer.postOnAnimation {
                    if (transitionController?.currentGeneration == gen &&
                        CallPresentationCoordinator.state == CallUiState.INCOMING_POPUP_VISIBLE
                    ) {
                        skipFinishTransition = true
                        isClosingWithAnim = false
                        finish()
                    }
                }
                return
            }
        }
        if (alreadyAttached) {
            FloatingCallPopupManager.dismissImmediate("collapse_handoff_not_ringing", force = true)
        }
        callSurfaceContainer.alpha = 1f
        CallPresentationCoordinator.resetToIdleIfNotExiting("collapse_fallback")
        skipFinishTransition = false
        isClosingWithAnim = false
        finish()
    }

    private fun registerPlatformBackHandler() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val cb = OnBackInvokedCallback { handleBackAction() }
                onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb)
                backInvokedCallback = cb
            }
        }
    }

    private fun handleBackAction() {
        CallPresentationCoordinator.logEvent("BACK_RECEIVED", "state=${CallPresentationCoordinator.state}")
        if (isClosingWithAnim) return
        if (startReverseCollapseToPopup()) return

        val rootView = window?.decorView?.findViewById<View>(android.R.id.content)
        if (rootView != null) {
            isClosingWithAnim = true
            rootView.animate().cancel()
            rootView.pivotX = rootView.width * 0.5f
            rootView.pivotY = rootView.height * 0.08f
            rootView.animate()
                .alpha(0f)
                .scaleX(0.86f)
                .scaleY(0.86f)
                .translationY(-40f * resources.displayMetrics.density)
                .setDuration(220L)
                .setInterpolator(CallMotionTokens.secondaryEaseInOut)
                .withEndAction {
                    isClosingWithAnim = false
                    finish()
                }
                .start()
        } else {
            finish()
        }
    }

    private fun applyFluidOpeningAnimation() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, R.anim.call_open_enter, R.anim.call_close_exit)
                overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, R.anim.app_open_enter, R.anim.call_close_exit)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(R.anim.call_open_enter, R.anim.call_close_exit)
            }
        }
        val rootView = window?.decorView?.findViewById<View>(android.R.id.content) ?: return
        val isLockScreen = DialerInCallService.isDeviceLockedOrScreenOff(this)
        val fluidCurve = PathInterpolator(0.16f, 1.0f, 0.30f, 1.0f)
        rootView.animate().cancel()
        if (isLockScreen) {
            // Silky-smooth Lock Screen radial bloom + cinematic poster settle + staggered controls
            rootView.alpha = 0f
            rootView.scaleX = 0.94f
            rootView.scaleY = 0.94f
            rootView.translationY = 24f * resources.displayMetrics.density
            ivCallerPoster.animate().cancel()
            ivCallerPoster.scaleX = 1.12f
            ivCallerPoster.scaleY = 1.12f
            posterHeader.animate().cancel()
            posterHeader.alpha = 0f
            posterHeader.translationY = -26f * resources.displayMetrics.density
            incomingContainer.animate().cancel()
            incomingContainer.alpha = 0f
            incomingContainer.translationY = 52f * resources.displayMetrics.density
            rootView.post {
                rootView.pivotX = rootView.width / 2f
                rootView.pivotY = rootView.height / 2f
                rootView.animate()
                    .alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                    .setDuration(360L).setInterpolator(fluidCurve).start()
                ivCallerPoster.animate()
                    .scaleX(1.0f).scaleY(1.0f)
                    .setDuration(440L).setInterpolator(fluidCurve).start()
                posterHeader.animate()
                    .alpha(1f).translationY(0f)
                    .setStartDelay(55L).setDuration(340L).setInterpolator(fluidCurve).start()
                incomingContainer.animate()
                    .alpha(1f).translationY(0f)
                    .setStartDelay(95L).setDuration(360L).setInterpolator(fluidCurve).start()
            }
        } else {
            rootView.alpha = 0f
            rootView.scaleX = 0.78f
            rootView.scaleY = 0.78f
            rootView.translationY = -88f * resources.displayMetrics.density
            rootView.post {
                rootView.pivotX = rootView.width / 2f
                rootView.pivotY = rootView.height * 0.12f
                rootView.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .translationY(0f)
                    .setDuration(310L)
                    .setInterpolator(fluidCurve)
                    .start()
            }
        }
    }

    private fun syncWithAlreadyAnsweredCall() {
        val startMs = DialerInCallService.getCallStartMs()
        val realElapsed = if (startMs > 0L) ((System.currentTimeMillis() - startMs) / 1000L).toInt().coerceAtLeast(0) else elapsedSeconds
        isCallActive = true
        isCallAnswered = true
        elapsedSeconds = realElapsed
        isSpeakerOn = DialerInCallService.isSpeakerActive()
        isMuted = DialerInCallService.isMuteActive()
        incomingContainer.visibility = View.GONE
        inCallContainer.visibility = View.VISIBLE
        incomingDotAnimator?.cancel()
        incomingDot.visibility = View.GONE
        waveContainer.visibility = View.VISIBLE
        setCallControlsEnabled(true)
        updateStatusPillMood()
        updateActiveStatusText()
        startWaveAnimation()
        timerHandler.removeCallbacks(timerRunnable)
        timerHandler.postDelayed(timerRunnable, 1000L)
    }

    private fun enterRingingOutgoingState() {
        isCallActive = true
        isCallAnswered = false
        incomingContainer.visibility = View.GONE
        inCallContainer.visibility = View.VISIBLE
        incomingDot.visibility = View.VISIBLE
        waveContainer.visibility = View.GONE
        tvCallStatus.text = "RINGING..."
        glassStatusPill.setGlassTint(Color.parseColor("#0A84FF"), 0.28f)
        setCallControlsEnabled(false)

        // Tap status pill to simulate/confirm answer when testing without Telecom active call
        glassStatusPill.setOnClickListener {
            if (!isCallAnswered && !isFromTelecom) {
                onCallAnswered()
            }
        }
    }

    private fun setCallControlsEnabled(enabled: Boolean) {
        val alphaVal = if (enabled) 1.0f else 0.38f
        val controls = listOf(btnMute, btnAddCall, btnVideo, btnHold, btnRecord)
        for (v in controls) {
            v.isEnabled = enabled
            v.animate().alpha(alphaVal).setDuration(180L).start()
        }
    }

    override fun onCallAnswered() {
        runOnUiThread {
            if (isCallAnswered) return@runOnUiThread
            isCallAnswered = true
            isCallActive = true
            elapsedSeconds = 0
            incomingDotAnimator?.cancel()
            incomingDot.visibility = View.GONE
            waveContainer.visibility = View.VISIBLE
            setCallControlsEnabled(true)
            updateStatusPillMood()
            updateActiveStatusText()
            startWaveAnimation()
            if (ThemeManager.isVibrateOnConnectEnabled(this)) {
                DialerLogic.vibrateShort(this, 35L)
            }
            timerHandler.removeCallbacks(timerRunnable)
            timerHandler.postDelayed(timerRunnable, 1000L)
        }
    }

    override fun onCallHoldChanged(holding: Boolean) {
        runOnUiThread {
            isOnHold = holding
            updateWaveformState()
            updateStatusPillMood()
            updateActiveStatusText()
        }
    }

    override fun onCallDisconnected() {
        runOnUiThread {
            if (transitionController?.isRunning == true || CallPresentationCoordinator.state == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN || CallPresentationCoordinator.state == CallUiState.COLLAPSING_TO_POPUP) {
                transitionController?.cancel()
                FloatingCallPopupManager.dismissImmediate("call_disconnected_mid_transition", force = true)
            }
            stopRecordingIfActive()
        runCatching { findViewById<VideoView>(R.id.videoCallBackdrop)?.stopPlayback() }
            isCallActive = false
            isCallAnswered = false
            timerHandler.removeCallbacks(timerRunnable)
            finish()
        }
    }

    private fun startAmbientAnimations() {
        // Photo & Video kept 100% stable (no zoom-in / zoom-out animation)
        ivCallerPoster.scaleX = 1f
        ivCallerPoster.scaleY = 1f
        ivCallerPoster.translationY = 0f

        incomingDotAnimator = ObjectAnimator.ofFloat(incomingDot, "alpha", 0.25f, 1.0f).apply {
            duration = 750L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            start()
        }

        promptShimmerAnimator = ObjectAnimator.ofFloat(tvSlidePrompt, "alpha", 0.45f, 1.0f).apply {
            duration = 1200L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            start()
        }
    }

    private fun playEntranceChoreography() {
        posterHeader.alpha = 0f
        posterHeader.translationY = -36f
        posterHeader.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(420L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        incomingContainer.alpha = 0f
        incomingContainer.translationY = 72f
        incomingContainer.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(90L)
            .setDuration(460L)
            .setInterpolator(OvershootInterpolator(1.08f))
            .start()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupIncomingInteractions() {
        val btnRemind = findViewById<LiquidGlassView>(R.id.btnRemind)
        val btnMessage = findViewById<LiquidGlassView>(R.id.btnMessage)
        val btnSilence = findViewById<LiquidGlassView>(R.id.btnSilence)
        val tvSilence = findViewById<TextView>(R.id.tvSilence)

        btnDeclineGlass.setOnClickListener { btn ->
            if (isClosingWithAnim) return@setOnClickListener
            isClosingWithAnim = true
            btn.isEnabled = false
            btn.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            DialerInCallService.disconnectCall()
            if (CallMotionTokens.isMotionDisabled(this)) {
                finish()
                return@setOnClickListener
            }
            callSurfaceContainer.animate().cancel()
            callSurfaceContainer.pivotX = callSurfaceContainer.width * 0.5f
            callSurfaceContainer.pivotY = callSurfaceContainer.height * 0.5f
            callSurfaceContainer.animate()
                .scaleX(0.94f)
                .scaleY(0.94f)
                .alpha(0f)
                .setDuration(240L)
                .setInterpolator(CallMotionTokens.secondaryEaseInOut)
                .withEndAction {
                    skipFinishTransition = true
                    finish()
                }
                .start()
        }

        var downRawX = 0f
        var maxSlide = 0f
        var hitThreshold = false

        slideAcceptThumb.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.parent.requestDisallowInterceptTouchEvent(true)
                    downRawX = event.rawX
                    maxSlide = (slideAnswerTrack.width - v.width - dp(14)).toFloat().coerceAtLeast(100f)
                    hitThreshold = false
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    v.animate().scaleX(1.06f).scaleY(1.06f).setDuration(90L).start()
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val clamped = (event.rawX - downRawX).coerceIn(0f, maxSlide)
                    v.translationX = clamped
                    val progress = (clamped / maxSlide).coerceIn(0f, 1f)
                    tvSlidePrompt.alpha = (1f - progress * 1.4f).coerceIn(0f, 1f)
                    slideAnswerTrack.setGlassTint(Color.parseColor("#30D158"), 0.18f + progress * 0.42f)

                    if (progress >= 0.72f && !hitThreshold) {
                        hitThreshold = true
                        v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val moved = abs(v.translationX)
                    val isComplete = moved >= maxSlide * 0.72f && event.actionMasked == MotionEvent.ACTION_UP

                    if (isComplete) {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        if (isFromTelecom) {
                            DialerInCallService.answerCall()
                            switchToInCallUi()
                        } else if (callerPhone.isNotEmpty()) {
                            DialerLogic.placeRealCallNow(this, callerPhone, findViewById<TextView>(R.id.tvCallerName)?.text?.toString().orEmpty())
                            finish()
                        } else {
                            switchToInCallUi()
                        }
                    } else {
                        v.animate()
                            .translationX(0f)
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(260L)
                            .setInterpolator(OvershootInterpolator(1.5f))
                            .start()
                        tvSlidePrompt.animate().alpha(1f).setDuration(200L).start()
                        slideAnswerTrack.setGlassTint(Color.parseColor("#30D158"), 0.18f)
                        if (moved < dp(12) && event.actionMasked == MotionEvent.ACTION_UP) {
                            GlassToast.show(this, "Swipe right to answer")
                        }
                    }
                    true
                }

                else -> false
            }
        }

        btnRemind.setOnClickListener {
            bounceTap(it)
            GlassToast.show(this, "Reminder set for 1 hour")
        }

        btnMessage.setOnClickListener {
            bounceTap(it)
            toggleQuickReplySheet()
        }

        btnSilence.setOnClickListener {
            bounceTap(it)
            isSilenced = !isSilenced
            if (isSilenced) CustomRingtonePlayer.stop()
            btnSilence.setGlassTint(
                if (isSilenced) Color.parseColor("#FF9F0A") else Color.TRANSPARENT,
                if (isSilenced) 0.40f else 0f
            )
            tvSilence.text = if (isSilenced) "Silenced" else "Silence"
        }

        listOf(R.id.replyOption1, R.id.replyOption2, R.id.replyOption3).forEach { id ->
            findViewById<TextView>(id).setOnClickListener { v ->
                bounceTap(v)
                val msg = (v as TextView).text
                GlassToast.show(this, "Sent: $msg")
                DialerInCallService.disconnectCall()
                finish()
            }
        }
    }

    private fun setupInCallInteractions() {
        val ivSpeaker = findViewById<ImageView>(R.id.ivSpeaker)
        val ivMute = findViewById<ImageView>(R.id.ivMute)
        val btnMore = findViewById<View>(R.id.btnMore)
        val btnEndCall = findViewById<View>(R.id.btnEndCall)
        val ivHold = findViewById<ImageView>(R.id.ivHold)
        val btnBluetooth = findViewById<View>(R.id.btnBluetooth)
        val ivBluetooth = findViewById<ImageView>(R.id.ivBluetooth)
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        btnSpeaker.setOnClickListener {
            bounceTap(it)
            isSpeakerOn = !isSpeakerOn
            runCatching {
                DialerInCallService.setSpeakerEnabled(isSpeakerOn)
                if (audioManager != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        if (isSpeakerOn) {
                            val speaker = audioManager.availableCommunicationDevices.firstOrNull {
                                it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                            }
                            if (speaker != null) {
                                audioManager.setCommunicationDevice(speaker)
                            }
                        } else {
                            audioManager.clearCommunicationDevice()
                        }
                    }
                    audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = isSpeakerOn
                }
            }
            btnSpeaker.setBackgroundResource(
                if (isSpeakerOn) R.drawable.bg_dock_btn_active else R.drawable.bg_dock_btn_idle
            )
            ivSpeaker.setColorFilter(if (isSpeakerOn) Color.BLACK else Color.WHITE)
            updateDockMoodTint()
        }

        btnMute.setOnClickListener {
            if (!isCallAnswered) return@setOnClickListener
            bounceTap(it)
            isMuted = !isMuted
            runCatching { DialerInCallService.setMutedEnabled(isMuted); audioManager?.isMicrophoneMute = isMuted }
            btnMute.setBackgroundResource(
                if (isMuted) R.drawable.bg_dock_btn_active else R.drawable.bg_dock_btn_idle
            )
            ivMute.setColorFilter(if (isMuted) Color.BLACK else Color.WHITE)
            updateWaveformState()
            updateStatusPillMood()
            updateActiveStatusText()
        }

        btnMore.setOnClickListener {
            bounceTap(it)
            toggleExpandableSheet()
        }

        btnEndCall.setOnClickListener {
            bounceTap(it)
            stopRecordingIfActive()
            DialerInCallService.disconnectCall()
            isCallActive = false
            isCallAnswered = false
            timerHandler.removeCallbacks(timerRunnable)
            GlassToast.show(this, "Call Ended")
            finish()
        }

        btnRecord.setOnClickListener {
            if (!isCallAnswered) return@setOnClickListener
            bounceTap(it)
            toggleCallRecording()
        }

        btnHold.setOnClickListener {
            if (!isCallAnswered) return@setOnClickListener
            bounceTap(it)
            isOnHold = !isOnHold
            DialerInCallService.setHold(isOnHold)
            btnHold.setBackgroundResource(
                if (isOnHold) R.drawable.bg_dock_btn_hold else R.drawable.bg_dock_btn_idle
            )
            ivHold.setColorFilter(if (isOnHold) Color.BLACK else Color.WHITE)
            posterScrim.animate().alpha(if (isOnHold) 1.0f else 0.85f).setDuration(240L).start()
            posterHeader.animate().alpha(if (isOnHold) 0.72f else 1.0f).setDuration(240L).start()
            expandableGlassSheet.setGlassTint(
                if (isOnHold) Color.parseColor("#FF9F0A") else Color.TRANSPARENT,
                if (isOnHold) 0.18f else 0f
            )
            updateWaveformState()
            updateStatusPillMood()
            updateActiveStatusText()
        }

        btnBluetooth.setOnClickListener {
            bounceTap(it)
            isBluetoothOn = !isBluetoothOn
            btnBluetooth.setBackgroundResource(
                if (isBluetoothOn) R.drawable.bg_dock_btn_active else R.drawable.bg_dock_btn_idle
            )
            ivBluetooth.setColorFilter(if (isBluetoothOn) Color.BLACK else Color.WHITE)
        }

        btnVideo.setOnClickListener {
            if (!isCallAnswered) return@setOnClickListener
            bounceTap(it)
            isVideoMode = !isVideoMode
            btnVideo.setBackgroundResource(
                if (isVideoMode) R.drawable.bg_dock_btn_active else R.drawable.bg_dock_btn_idle
            )
            updateDockMoodTint()
            GlassToast.show(this, if (isVideoMode) "Video Call Mode On" else "Audio Call Mode")
        }

        findViewById<View>(R.id.btnKeypad).setOnClickListener {
            bounceTap(it)
            showKeypadInSheet(true)
        }

        findViewById<View>(R.id.btnKeypadBack).setOnClickListener {
            bounceTap(it)
            showKeypadInSheet(false)
        }

        findViewById<View>(R.id.btnKeypadBackspace).setOnClickListener {
            bounceTap(it)
            val current = tvDialedDigits.text.toString()
            if (current.isNotEmpty()) {
                tvDialedDigits.text = current.dropLast(1)
            }
        }

        btnAddCall.setOnClickListener {
            if (!isCallAnswered) return@setOnClickListener
            bounceTap(it)
            startActivity(Intent(this, DialerAppActivity::class.java))
        }
    }

    private fun toggleCallRecording() {
        if (isRecording) {
            stopRecordingIfActive()
            return
        }
        if (this.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            this.requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_RECORD_AUDIO)
            return
        }
        startRecording()
    }

    private fun startRecording() {
        try {
            val dir = File(getExternalFilesDir(Environment.DIRECTORY_MUSIC), "CallRecordings")
            if (!dir.exists()) dir.mkdirs()
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val safeNum = callerPhone.filter { it.isDigit() }.ifBlank { "unknown" }
            val outFile = File(dir, "Call_${safeNum}_$stamp.m4a")
            currentRecordingPath = outFile.absolutePath

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96000)
                setAudioSamplingRate(44100)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            isRecording = true
            btnRecord.setBackgroundResource(R.drawable.bg_dock_btn_hold)
            ivRecord.setColorFilter(Color.BLACK)
            tvRecord.text = "Recording"
            GlassToast.show(this, "Recording started")
        } catch (_: Exception) {
            isRecording = false
            GlassToast.show(this, "Unable to start recording")
        }
    }

    private fun stopRecordingIfActive() {
        if (!isRecording) return
        try {
            mediaRecorder?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaRecorder?.release()
        } catch (_: Exception) {
        }
        mediaRecorder = null
        isRecording = false
        btnRecord.setBackgroundResource(R.drawable.bg_dock_btn_idle)
        ivRecord.setColorFilter(Color.WHITE)
        tvRecord.text = "Record"
        GlassToast.show(this, "Recording saved")
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_RECORD_AUDIO &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            startRecording()
        }
    }

    private fun updateDockMoodTint() {
        when {
            isVideoMode -> inCallGlassDock.setGlassTint(Color.parseColor("#AF52DE"), 0.24f)
            isSpeakerOn -> inCallGlassDock.setGlassTint(Color.parseColor("#0A84FF"), 0.22f)
            else -> inCallGlassDock.setGlassTint(Color.TRANSPARENT, 0f)
        }
    }

    private fun updateStatusPillMood() {
        when {
            isOnHold -> glassStatusPill.setGlassTint(Color.parseColor("#FF9F0A"), 0.36f)
            isMuted -> glassStatusPill.setGlassTint(Color.parseColor("#FF453A"), 0.34f)
            else -> glassStatusPill.setGlassTint(Color.parseColor("#30D158"), 0.24f)
        }
    }

    private fun updateWaveformState() {
        val paused = isMuted || isOnHold
        waveContainer.animate().alpha(if (paused) 0.25f else 1.0f).setDuration(180L).start()
        if (paused) waveAnimator?.pause() else waveAnimator?.resume()
    }

    private fun buildDtmfKeypad() {
        val grid = findViewById<GridLayout>(R.id.dtmfGrid)
        grid.removeAllViews()

        val keys = listOf(
            Triple("1", "", ToneGenerator.TONE_DTMF_1),
            Triple("2", "ABC", ToneGenerator.TONE_DTMF_2),
            Triple("3", "DEF", ToneGenerator.TONE_DTMF_3),
            Triple("4", "GHI", ToneGenerator.TONE_DTMF_4),
            Triple("5", "JKL", ToneGenerator.TONE_DTMF_5),
            Triple("6", "MNO", ToneGenerator.TONE_DTMF_6),
            Triple("7", "PQRS", ToneGenerator.TONE_DTMF_7),
            Triple("8", "TUV", ToneGenerator.TONE_DTMF_8),
            Triple("9", "WXYZ", ToneGenerator.TONE_DTMF_9),
            Triple("*", "", ToneGenerator.TONE_DTMF_S),
            Triple("0", "+", ToneGenerator.TONE_DTMF_0),
            Triple("#", "", ToneGenerator.TONE_DTMF_P)
        )
        val sizePx = dp(60)
        val marginPx = dp(8)

        keys.forEach { (digit, letters, tone) ->
            val keyLayout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.bg_dock_btn_idle)
                isClickable = true
                isFocusable = true
                layoutParams = GridLayout.LayoutParams().apply {
                    width = sizePx
                    height = sizePx
                    setMargins(marginPx, marginPx / 2, marginPx, marginPx / 2)
                }

                addView(TextView(context).apply {
                    text = digit
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                })

                if (letters.isNotEmpty()) {
                    addView(TextView(context).apply {
                        text = letters
                        setTextColor(Color.parseColor("#99FFFFFF"))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f)
                        letterSpacing = 0.08f
                        gravity = Gravity.CENTER
                        includeFontPadding = false
                    })
                }

                setOnClickListener { v ->
                    bounceTap(v)
                    tvDialedDigits.append(digit)
                    toneGenerator?.startTone(tone, 110)
                }
            }
            grid.addView(keyLayout)
        }
    }

    private fun showKeypadInSheet(show: Boolean) {
        if (show) {
            sheetControlsGrid.visibility = View.GONE
            sheetKeypadPanel.alpha = 0f
            sheetKeypadPanel.visibility = View.VISIBLE
            sheetKeypadPanel.animate().alpha(1f).setDuration(200L).start()
        } else {
            sheetKeypadPanel.visibility = View.GONE
            sheetControlsGrid.alpha = 0f
            sheetControlsGrid.visibility = View.VISIBLE
            sheetControlsGrid.animate().alpha(1f).setDuration(200L).start()
        }
    }

    private fun toggleQuickReplySheet() {
        isQuickReplyOpen = !isQuickReplyOpen
        if (isQuickReplyOpen) {
            quickReplyGlassSheet.visibility = View.VISIBLE
            quickReplyGlassSheet.alpha = 0f
            quickReplyGlassSheet.translationY = 42f
            quickReplyGlassSheet.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(250L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        } else {
            quickReplyGlassSheet.animate()
                .alpha(0f)
                .translationY(42f)
                .setDuration(180L)
                .withEndAction { quickReplyGlassSheet.visibility = View.GONE }
                .start()
        }
    }

    private fun switchToInCallUi() {
        if (isCallAnswered) return
        incomingDotAnimator?.cancel()
        promptShimmerAnimator?.cancel()
        isCallActive = true
        isCallAnswered = true
        elapsedSeconds = 0
        incomingDot.visibility = View.GONE
        waveContainer.visibility = View.VISIBLE
        setCallControlsEnabled(true)
        updateStatusPillMood()
        updateActiveStatusText()
        startWaveAnimation()

        incomingContainer.animate()
            .alpha(0f)
            .translationY(40f)
            .setDuration(210L)
            .withEndAction {
                incomingContainer.visibility = View.GONE
                inCallContainer.alpha = 0f
                inCallContainer.translationY = 48f
                inCallContainer.visibility = View.VISIBLE
                inCallContainer.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(300L)
                    .setInterpolator(OvershootInterpolator(1.05f))
                    .start()
            }
            .start()

        timerHandler.postDelayed(timerRunnable, 1000L)
    }

    private fun toggleExpandableSheet() {
        isSheetExpanded = !isSheetExpanded
        ivMore.animate()
            .rotation(if (isSheetExpanded) 180f else 0f)
            .setDuration(220L)
            .start()

        if (isSheetExpanded) {
            expandableGlassSheet.visibility = View.VISIBLE
            expandableGlassSheet.alpha = 0f
            expandableGlassSheet.translationY = 52f
            expandableGlassSheet.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(270L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        } else {
            expandableGlassSheet.animate()
                .alpha(0f)
                .translationY(52f)
                .setDuration(200L)
                .withEndAction {
                    expandableGlassSheet.visibility = View.GONE
                    showKeypadInSheet(false)
                }
                .start()
        }
    }

    private fun updateActiveStatusText() {
        if (!isCallAnswered) {
            tvCallStatus.text = "RINGING..."
            return
        }
        if (isOnHold) {
            tvCallStatus.text = "ON HOLD"
            return
        }
        val mins = elapsedSeconds / 60
        val secs = elapsedSeconds % 60
        val timeStr = String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
        tvCallStatus.text = if (isMuted) "MUTED • $timeStr" else timeStr
    }

    private fun startWaveAnimation() {
        val bars = listOf(
            findViewById<View>(R.id.waveBar1) to 320L,
            findViewById<View>(R.id.waveBar2) to 460L,
            findViewById<View>(R.id.waveBar3) to 370L,
            findViewById<View>(R.id.waveBar4) to 510L
        )
        val anims = bars.map { (view, dur) ->
            ObjectAnimator.ofFloat(view, "scaleY", 0.3f, 1.4f).apply {
                duration = dur
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
            }
        }
        waveAnimator = AnimatorSet().apply {
            playTogether(anims)
            start()
        }
    }

    private fun bounceTap(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        view.animate()
            .scaleX(0.89f)
            .scaleY(0.89f)
            .setDuration(75L)
            .withEndAction {
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(160L)
                    .setInterpolator(OvershootInterpolator(2.1f))
                    .start()
            }
            .start()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    override fun onStop() {
        super.onStop()
        // Pause all infinite ambient animations when off-screen to prevent background CPU/GPU drain!
        posterAnimator?.pause()
        incomingDotAnimator?.pause()
        promptShimmerAnimator?.pause()
        waveAnimator?.pause()
        isClosingWithAnim = false
        transitionController?.dispose()
        transitionController = null
        if (activeInstanceRef?.get() === this) activeInstanceRef = null
        callSurfaceContainer.clipToOutline = false
        callSurfaceContainer.outlineProvider = ViewOutlineProvider.BACKGROUND
        callTransitionScrim.visibility = View.GONE
        callLowerBorderGlow.visibility = View.GONE
        window?.decorView?.findViewById<View>(android.R.id.content)?.let { rv ->
            rv.animate().cancel()
            rv.alpha = 1f
            rv.scaleX = 1f
            rv.scaleY = 1f
            rv.translationY = 0f
        }
    }

    override fun onResume() {
        super.onResume()
        posterAnimator?.resume()
        incomingDotAnimator?.resume()
        promptShimmerAnimator?.resume()
        if (isCallAnswered) waveAnimator?.resume()
        isClosingWithAnim = false
        isUiVisible = true
        CallPresentationCoordinator.log("IncomingCallActivity.onResume seamless=$isSeamlessPopupExpandPending")
        if (!isSeamlessPopupExpandPending && CallPresentationCoordinator.state != CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
            FloatingCallPopupManager.dismissImmediate("activity_onResume")
            if (!isCallAnswered && DialerInCallService.hasActiveLiveCall()) {
                CallPresentationCoordinator.transitionTo(CallUiState.FULLSCREEN_INCOMING, "activity_onResume")
            }
        }
        applyCallWallpaperBrightness()
        if (needsFluidOpenAnim) {
            needsFluidOpenAnim = false
            val stNow = CallPresentationCoordinator.state
            if (!isSeamlessPopupExpandPending &&
                stNow != CallUiState.POPUP_EXPANDING_TO_FULLSCREEN &&
                stNow != CallUiState.COLLAPSING_TO_POPUP
            ) {
                applyFluidOpeningAnimation()
            }
        }
        if (DialerInCallService.isCurrentlyAnswered()) {
            syncWithAlreadyAnsweredCall()
            DialerInCallService.refreshNotificationFromUi(this)
        } else if (!isCallAnswered) {
            CallNotificationManager.cancel(this)
        } else {
            DialerInCallService.refreshNotificationFromUi(this)
        }
    }

    private var isClosingWithAnim = false

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        handleBackAction()
    }

    override fun finish() {
        super.finish()
        runCatching {
            if (skipFinishTransition) {
                skipFinishTransition = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
                } else {
                    @Suppress("DEPRECATION")
                    overridePendingTransition(0, 0)
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, R.anim.app_open_enter, R.anim.call_close_exit)
                } else {
                    @Suppress("DEPRECATION")
                    overridePendingTransition(0, R.anim.call_close_exit)
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        isUiVisible = false
        needsFluidOpenAnim = true
        val st = CallPresentationCoordinator.state
        CallPresentationCoordinator.log("IncomingCallActivity.onPause finishing=$isFinishing state=$st")
        if (st == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN || st == CallUiState.COLLAPSING_TO_POPUP || st == CallUiState.INCOMING_POPUP_VISIBLE) return
        if (!isFinishing && !isClosingWithAnim && DialerInCallService.hasActiveLiveCall()) {
            DialerInCallService.refreshNotificationFromUi(this)
        } else if (!CallPresentationCoordinator.isActionOrExitInProgress()) {
            FloatingCallPopupManager.dismissImmediate("activity_onPause_ending")
        }
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (backInvokedCallback as? OnBackInvokedCallback)?.let { cb ->
                runCatching { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(cb) }
            }
            backInvokedCallback = null
        }
        isUiVisible = false
        stopRecordingIfActive()
        if (DialerInCallService.listener == this) {
            DialerInCallService.listener = null
        }
        isCallActive = false
        isCallAnswered = false
        transitionController?.cancel()
        if (activeInstanceRef?.get() === this) {
            activeInstanceRef = null
        }
        CallPresentationCoordinator.stopFramePacingMonitor()
        timerHandler.removeCallbacks(timerRunnable)
        posterAnimator?.cancel()
        incomingDotAnimator?.cancel()
        promptShimmerAnimator?.cancel()
        waveAnimator?.cancel()
        toneGenerator?.release()
        super.onDestroy()
    }


    private fun applyCustomCallBackdrop() {
        val videoView = findViewById<VideoView>(R.id.videoCallBackdrop)
        val uriStr = ThemeManager.getCallBgUri(this)
        if (uriStr.isNullOrBlank()) {
            videoView?.visibility = View.GONE
            ivCallerPoster.visibility = View.VISIBLE
            applyCallWallpaperBrightness()
            return
        }
        val uri = Uri.parse(uriStr)
        if (ThemeManager.isCallBgVideo(this)) {
            try {
                ivCallerPoster.visibility = View.GONE
                videoView.visibility = View.VISIBLE
                videoView.setVideoURI(uri)
                videoView.setOnPreparedListener { mp ->
                    mp.isLooping = true
                    mp.setVolume(0f, 0f)
                    videoView.start()
                }
                videoView.setOnErrorListener { _, _, _ ->
                    videoView.visibility = View.GONE
                    ivCallerPoster.visibility = View.VISIBLE
                    true
                }
            } catch (_: Exception) {
                videoView?.visibility = View.GONE
                ivCallerPoster.visibility = View.VISIBLE
            }
        } else {
            try {
                videoView?.visibility = View.GONE
                ivCallerPoster.visibility = View.VISIBLE
                ivCallerPoster.setImageURI(uri)
            } catch (_: Exception) {
            }
        }
        applyCallWallpaperBrightness()
    }

    private fun applyCallWallpaperBrightness() {
        val pct = ThemeManager.getCallBgBrightness(this)
        val scale = (pct / 100f).coerceIn(0.4f, 1.8f)
        val lift = if (pct > 100) (pct - 100) * 0.65f else 0f
        val cm = ColorMatrix(floatArrayOf(
            scale, 0f, 0f, 0f, lift,
            0f, scale, 0f, 0f, lift,
            0f, 0f, scale, 0f, lift,
            0f, 0f, 0f, 1f, 0f
        ))
        ivCallerPoster.colorFilter = ColorMatrixColorFilter(cm)
        val scrim = findViewById<View>(R.id.posterScrim)
        if (scrim != null) {
            // Higher brightness reduces dark scrim so both photo & video wallpapers look brighter & clearer!
            val scrimAlpha = when {
                pct >= 150 -> 0.08f
                pct > 100 -> 0.65f - ((pct - 100) / 50f) * 0.57f
                else -> 0.65f + ((100 - pct) / 60f) * 0.35f
            }.coerceIn(0.05f, 1.0f)
            scrim.alpha = scrimAlpha
        }
    }

    companion object {
        private const val REQ_RECORD_AUDIO = 2001
        const val EXTRA_NAME = "extra_call_name"
        const val EXTRA_PHONE = "extra_call_phone"
        const val EXTRA_PHOTO_URI = "extra_call_photo_uri"
        const val EXTRA_MODE = "extra_call_mode"
        const val EXTRA_FROM_TELECOM = "extra_from_telecom"
        const val EXTRA_FROM_POPUP = "extra_from_popup"
        const val EXTRA_TRANSITION_TOKEN = "extra_transition_token"
        const val EXTRA_POPUP_LEFT = "extra_popup_left"
        const val EXTRA_POPUP_TOP = "extra_popup_top"
        const val EXTRA_POPUP_WIDTH = "extra_popup_width"
        const val EXTRA_POPUP_HEIGHT = "extra_popup_height"
        @Volatile var isUiVisible: Boolean = false
        @Volatile private var activeInstanceRef: WeakReference<IncomingCallActivity>? = null

        fun tryRetargetActiveCollapseToExtend(): Boolean {
            val act = activeInstanceRef?.get() ?: return false
            if (act.isFinishing || act.isDestroyed) return false
            return act.retargetCollapseBackToFullScreen()
        }
        const val MODE_INCOMING = "INCOMING"
        const val MODE_OUTGOING = "OUTGOING"
    }
}
