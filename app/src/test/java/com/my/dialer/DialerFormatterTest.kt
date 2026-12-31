package com.my.dialer

import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.DialerTab
import com.my.dialer.data.ThemeMode
import com.my.dialer.telecom.CallPresentationCoordinator
import com.my.dialer.telecom.CallUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class DialerFormatterTest {

    @Test
    fun normalizeNumber_keepsDialableCharsOnly() {
        assertEquals("+919876543210", DialerFormatter.normalizeNumber("+91 98765-43210"))
        assertEquals("*#06#", DialerFormatter.normalizeNumber("*#06# "))
        assertEquals("1234", DialerFormatter.normalizeNumber("(12) abc 34"))
    }

    @Test
    fun isValidDialableNumber_rejectsEmptyOrPunctuation() {
        assertFalse(DialerFormatter.isValidDialableNumber(""))
        assertFalse(DialerFormatter.isValidDialableNumber("   -()  "))
        assertFalse(DialerFormatter.isValidDialableNumber("+"))
        assertTrue(DialerFormatter.isValidDialableNumber("*123#"))
        assertTrue(DialerFormatter.isValidDialableNumber("+1 415 555 0199"))
    }

    @Test
    fun formatForDisplay_formatsIndianAndUsNumbers() {
        assertEquals("+91 98765 43210", DialerFormatter.formatForDisplay("+919876543210"))
        assertEquals("+1 (415) 555-0199", DialerFormatter.formatForDisplay("+14155550199"))
        assertEquals("98765 43210", DialerFormatter.formatForDisplay("9876543210"))
        assertEquals("*#06#", DialerFormatter.formatForDisplay("*#06#"))
    }

    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("00:00", DialerFormatter.formatDuration(0))
        assertEquals("01:05", DialerFormatter.formatDuration(65))
        assertEquals("1:02:03", DialerFormatter.formatDuration(3723))
    }

    @Test
    fun formatTimestamp_handlesYearBoundaryYesterday() {
        val jan1 = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 1, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dec31 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 31, 22, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals("Yesterday", DialerFormatter.formatTimestamp(dec31, nowMs = jan1))
    }

    @Test
    fun toT9Digits_mapsAlphabetAccurately() {
        assertEquals("5646", DialerFormatter.toT9Digits("John"))
        assertEquals("25423", DialerFormatter.toT9Digits("Alice"))
        assertEquals("666 323", DialerFormatter.toT9Digits("Mom Dad"))
    }

    @Test
    fun matchesContactQuery_supportsTextDigitsAndT9() {
        assertTrue(DialerFormatter.matchesContactQuery("John Carter", "+14155550100", "5646"))
        assertTrue(DialerFormatter.matchesContactQuery("John Carter", "+14155550100", "2278"))
        assertTrue(DialerFormatter.matchesContactQuery("John Carter", "+14155550100", "carter"))
        assertTrue(DialerFormatter.matchesContactQuery("John Carter", "+14155550100", "0100"))
        assertFalse(DialerFormatter.matchesContactQuery("John Carter", "+14155550100", "9999"))
    }

    @Test
    fun numbersMatch_ignoresCountryCodeForTenDigitMatches() {
        assertTrue(DialerFormatter.numbersMatch("+91 98765 43210", "9876543210"))
        assertTrue(DialerFormatter.numbersMatch("+1 (415) 555-0199", "4155550199"))
        assertFalse(DialerFormatter.numbersMatch("9876543210", "9876543211"))
    }

    @Test
    fun themeModeAndTabRoundTrip() {
        assertEquals(ThemeMode.DARK, ThemeMode.fromStorage(1))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage(99))
        assertEquals(DialerTab.KEYPAD, DialerTab.fromIndex(3))
        assertEquals(DialerTab.RECENTS, DialerTab.fromIndex(-1))
    }

    @Test
    fun callPresentationCoordinator_stateTransitionsAndStaleTokens() {
        val s1 = CallPresentationCoordinator.startNewSession()
        assertEquals(CallUiState.IDLE, CallPresentationCoordinator.state)
        assertTrue(CallPresentationCoordinator.transitionTo(CallUiState.INCOMING_POPUP_VISIBLE, s1))
        val expandToken = CallPresentationCoordinator.beginPopupExpand()
        assertNotEquals(0L, expandToken)
        assertEquals(CallUiState.POPUP_EXPANDING_TO_FULLSCREEN, CallPresentationCoordinator.state)

        // Stale session transition must be rejected
        assertFalse(CallPresentationCoordinator.transitionTo(CallUiState.ONGOING_CALL, s1 - 1))

        CallPresentationCoordinator.completePopupExpand(expandToken)
        assertEquals(CallUiState.FULLSCREEN_INCOMING, CallPresentationCoordinator.state)

        CallPresentationCoordinator.forceIdle()
        assertEquals(CallUiState.IDLE, CallPresentationCoordinator.state)
    }
}
