package com.my.dialer.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Pure Kotlin phone number formatting, validation, timestamp formatting, and T9 matching utilities.
 */
object DialerFormatter {

    fun normalizeNumber(raw: String): String = buildString(raw.length) {
        for (c in raw) {
            if (c.isDigit() || c == '+' || c == '*' || c == '#' || c == ',' || c == ';') {
                append(c)
            }
        }
    }

    fun digitsOnly(raw: String): String = buildString(raw.length) {
        for (c in raw) {
            if (c.isDigit()) append(c)
        }
    }

    fun isValidDialableNumber(raw: String): Boolean {
        val normalized = normalizeNumber(raw)
        return normalized.any { it.isDigit() || it == '*' || it == '#' }
    }

    fun formatForDisplay(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.length <= 4 || trimmed.contains('*') || trimmed.contains('#')) return trimmed
        val digits = digitsOnly(trimmed)
        return when {
            trimmed.startsWith("+91") && digits.length == 12 ->
                "+91 ${digits.substring(2, 7)} ${digits.substring(7)}"
            trimmed.startsWith("+1") && digits.length == 11 ->
                "+1 (${digits.substring(1, 4)}) ${digits.substring(4, 7)}-${digits.substring(7)}"
            digits.length == 10 && !trimmed.startsWith("+") ->
                "${digits.substring(0, 5)} ${digits.substring(5)}"
            else -> trimmed
        }
    }

    fun formatDuration(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val mins = (safe % 3600L) / 60L
        val secs = safe % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    /**
     * Year-boundary-safe timestamp formatter ("h:mm a" today, "Yesterday", or "MMM d" / "MMM d, yyyy").
     */
    fun formatTimestamp(ts: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (ts <= 0L) return ""
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val targetCal = Calendar.getInstance().apply { timeInMillis = ts }

        val startOfToday = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val startOfTarget = Calendar.getInstance().apply {
            timeInMillis = ts
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val dayDiff = TimeUnit.MILLISECONDS.toDays(startOfToday - startOfTarget)
        return when {
            dayDiff == 0L -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ts))
            dayDiff == 1L -> "Yesterday"
            nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) ->
                SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(ts))
            else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(ts))
        }
    }

    /**
     * Converts text to its T9 numeric keypad sequence (e.g. "John" -> "5646").
     */
    fun toT9Digits(text: String): String = buildString(text.length) {
        for (ch in text.lowercase(Locale.US)) {
            when (ch) {
                'a', 'b', 'c' -> append('2')
                'd', 'e', 'f' -> append('3')
                'g', 'h', 'i' -> append('4')
                'j', 'k', 'l' -> append('5')
                'm', 'n', 'o' -> append('6')
                'p', 'q', 'r', 's' -> append('7')
                't', 'u', 'v' -> append('8')
                'w', 'x', 'y', 'z' -> append('9')
                in '0'..'9' -> append(ch)
                ' ' -> append(' ')
            }
        }
    }

    /**
     * Matches a dialpad/search query against a contact's name (text + T9) or phone number.
     */
    fun matchesContactQuery(name: String, phone: String, rawQuery: String): Boolean {
        val query = rawQuery.trim()
        if (query.isEmpty()) return true
        val lowerQ = query.lowercase(Locale.US)
        val normalizedQ = digitsOnly(query)
        val normalizedPhone = digitsOnly(phone)

        if (name.lowercase(Locale.US).contains(lowerQ)) return true
        if (phone.lowercase(Locale.US).contains(lowerQ)) return true
        if (normalizedQ.isNotEmpty()) {
            if (normalizedPhone.contains(normalizedQ)) return true
            val t9Compact = toT9Digits(name).replace(" ", "")
            if (t9Compact.contains(normalizedQ)) return true
            // Also match start of any word in the contact name
            if (toT9Digits(name).split(" ").any { it.startsWith(normalizedQ) }) return true
        }
        return false
    }

    fun numbersMatch(a: String, b: String): Boolean {
        val na = digitsOnly(a)
        val nb = digitsOnly(b)
        if (na.isEmpty() || nb.isEmpty()) {
            return normalizeNumber(a).equals(normalizeNumber(b), ignoreCase = true) && a.isNotBlank()
        }
        if (na == nb) return true
        if (na.length >= 10 && nb.length >= 10) {
            return na.takeLast(10) == nb.takeLast(10)
        }
        return false
    }
}
