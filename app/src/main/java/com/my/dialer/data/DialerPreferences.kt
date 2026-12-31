package com.my.dialer.data

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reactive SharedPreferences wrapper preserving original keys so existing user preferences migrate cleanly.
 */
object DialerPreferences {
    private const val PREFS = "premium_dialer_single_prefs"

    val defaultQuickReplies = listOf(
        "Can't talk now. What's up?",
        "I'll call you right back.",
        "I'm in a meeting. Text me?",
        "On my way!"
    )

    private val _themeModeFlow = MutableStateFlow(ThemeMode.SYSTEM)
    val themeModeFlow: StateFlow<ThemeMode> = _themeModeFlow.asStateFlow()

    private val _appBgRevision = MutableStateFlow(0)
    val appBgRevision: StateFlow<Int> = _appBgRevision.asStateFlow()

    @Volatile
    private var initialized = false

    private fun p(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun ensureInitialized(c: Context) {
        if (!initialized) {
            initialized = true
            _themeModeFlow.value = getThemeMode(c)
        }
    }

    fun getThemeMode(c: Context): ThemeMode =
        ThemeMode.fromStorage(p(c).getInt("theme_mode", ThemeMode.SYSTEM.storageValue))

    fun setThemeMode(c: Context, mode: ThemeMode) {
        p(c).edit().putInt("theme_mode", mode.storageValue).apply()
        _themeModeFlow.value = mode
        applySavedTheme(c)
    }

    fun applySavedTheme(c: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val umm = c.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
            when (getThemeMode(c)) {
                ThemeMode.LIGHT -> umm?.setApplicationNightMode(UiModeManager.MODE_NIGHT_NO)
                ThemeMode.DARK -> umm?.setApplicationNightMode(UiModeManager.MODE_NIGHT_YES)
                ThemeMode.SYSTEM -> umm?.setApplicationNightMode(UiModeManager.MODE_NIGHT_AUTO)
            }
        }
    }

    fun isSoundEnabled(c: Context): Boolean = p(c).getBoolean("dial_sound", true)
    fun setSoundEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("dial_sound", v).apply()

    fun isVibrationEnabled(c: Context): Boolean = p(c).getBoolean("dial_vibe", true)
    fun setVibrationEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("dial_vibe", v).apply()

    fun isSwipeCardsEnabled(c: Context): Boolean = p(c).getBoolean("swipe_cards", true)
    fun setSwipeCardsEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("swipe_cards", v).apply()

    fun isSwipeConfirmCallEnabled(c: Context): Boolean = p(c).getBoolean("swipe_confirm", false)
    fun setSwipeConfirmCallEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("swipe_confirm", v).apply()

    fun isVibrateOnConnectEnabled(c: Context): Boolean = p(c).getBoolean("vibrate_on_connect", true)
    fun setVibrateOnConnectEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("vibrate_on_connect", v).apply()

    fun getQuickReplies(c: Context): List<String> {
        val raw = p(c).getString("quick_replies_json", null) ?: return defaultQuickReplies
        val parsed = runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }.getOrNull()
        return if (parsed.isNullOrEmpty()) defaultQuickReplies else parsed
    }

    fun setQuickReplies(c: Context, replies: List<String>) {
        val cleaned = replies.map { it.trim() }.filter { it.isNotEmpty() }.take(6)
        val arr = JSONArray()
        (cleaned.ifEmpty { defaultQuickReplies }).forEach { arr.put(it) }
        p(c).edit().putString("quick_replies_json", arr.toString()).apply()
    }

    fun getProfileName(c: Context): String = p(c).getString("profile_name", "My Profile") ?: "My Profile"
    fun setProfileName(c: Context, v: String) =
        p(c).edit().putString("profile_name", v.trim().ifBlank { "My Profile" }).apply()

    fun getCallBgUri(c: Context): String? = p(c).getString("call_bg_uri", null)
    fun isCallBgVideo(c: Context): Boolean = p(c).getBoolean("call_bg_video", false)
    fun setCallBg(c: Context, uri: String?, isVideo: Boolean) =
        p(c).edit().putString("call_bg_uri", uri).putBoolean("call_bg_video", isVideo).apply()

    fun getAppBgUri(c: Context): String? = p(c).getString("app_bg_uri", null)
    fun isAppBgVideo(c: Context): Boolean = p(c).getBoolean("app_bg_video", false)
    fun setAppBg(c: Context, uri: String?, isVideo: Boolean) {
        p(c).edit().putString("app_bg_uri", uri).putBoolean("app_bg_video", isVideo).apply()
        _appBgRevision.value++
    }

    fun getPopupBgUri(c: Context): String? = p(c).getString("popup_bg_uri", null)
    fun setPopupBg(c: Context, uri: String?) = p(c).edit().putString("popup_bg_uri", uri).apply()

    fun getCallBgBrightness(c: Context): Int = p(c).getInt("call_bg_brightness", 100).coerceIn(40, 180)
    fun setCallBgBrightness(c: Context, pct: Int) =
        p(c).edit().putInt("call_bg_brightness", pct.coerceIn(40, 180)).apply()

    fun getCustomRingtoneUri(c: Context): String? = p(c).getString("custom_ringtone_uri", null)
    fun getCustomRingtoneName(c: Context): String =
        p(c).getString("custom_ringtone_name", null)?.takeIf { it.isNotBlank() } ?: "Default System Ringtone"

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
            for (i in 0 until arr.length()) {
                val entry = arr.optString(i).trim()
                if (entry.isNotEmpty()) out.add(entry)
            }
        }
        return out
    }

    fun isBlocked(c: Context, phone: String): Boolean {
        val norm = DialerFormatter.normalizeNumber(phone)
        return norm.isNotEmpty() && getBlockedNumbers(c).any { DialerFormatter.numbersMatch(it, norm) }
    }

    fun addBlockedNumber(c: Context, phone: String): Boolean {
        val trimmed = phone.trim()
        if (!DialerFormatter.isValidDialableNumber(trimmed) || isBlocked(c, trimmed)) return false
        val list = getBlockedNumbers(c).apply { add(trimmed) }
        p(c).edit().putString("blocked_list", JSONArray(list).toString()).apply()
        return true
    }

    fun removeBlockedNumber(c: Context, phone: String) {
        val list = getBlockedNumbers(c).filterNot { DialerFormatter.numbersMatch(it, phone) }
        p(c).edit().putString("blocked_list", JSONArray(list).toString()).apply()
    }

    fun getFavorites(c: Context): List<FavoriteItem> {
        val out = mutableListOf<FavoriteItem>()
        runCatching {
            val arr = JSONArray(p(c).getString("favorites_list", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val phone = o.optString("p").trim()
                if (phone.isNotEmpty()) {
                    out.add(FavoriteItem(o.optString("n"), phone, o.optString("u").ifBlank { null }))
                }
            }
        }
        return out
    }

    fun isFavorite(c: Context, phone: String): Boolean {
        if (!DialerFormatter.isValidDialableNumber(phone)) return false
        return getFavorites(c).any { DialerFormatter.numbersMatch(it.phone, phone) }
    }

    fun addFavorite(c: Context, item: FavoriteItem): Boolean {
        if (!DialerFormatter.isValidDialableNumber(item.phone) || isFavorite(c, item.phone)) return false
        val list = getFavorites(c).toMutableList().apply { add(item) }
        saveFavorites(c, list)
        return true
    }

    fun removeFavorite(c: Context, phone: String) {
        saveFavorites(c, getFavorites(c).filterNot { DialerFormatter.numbersMatch(it.phone, phone) })
    }

    private fun saveFavorites(c: Context, list: List<FavoriteItem>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("n", it.name).put("p", it.phone).put("u", it.photoUri ?: ""))
        }
        p(c).edit().putString("favorites_list", arr.toString()).apply()
    }

    fun getSpeedDial(c: Context, digit: String): String = p(c).getString("speed_$digit", "") ?: ""
    fun getAllSpeedDials(c: Context): Map<String, String> =
        (2..9).associate { it.toString() to getSpeedDial(c, it.toString()) }

    fun setSpeedDial(c: Context, digit: String, phone: String): Boolean {
        val trimmed = phone.trim()
        if (trimmed.isNotEmpty() && !DialerFormatter.isValidDialableNumber(trimmed)) return false
        p(c).edit().putString("speed_$digit", trimmed).apply()
        return true
    }
}
