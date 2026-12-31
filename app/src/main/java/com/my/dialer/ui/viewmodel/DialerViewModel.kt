package com.my.dialer.ui.viewmodel

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.my.dialer.data.CallLogItem
import com.my.dialer.data.CallType
import com.my.dialer.data.ContactDetailTarget
import com.my.dialer.data.ContactItem
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.DialerPreferences
import com.my.dialer.data.DialerRepository
import com.my.dialer.data.DialerTab
import com.my.dialer.data.FavoriteItem
import com.my.dialer.data.RecentsFilter
import com.my.dialer.data.ThemeMode
import com.my.dialer.telecom.CallNotificationManager
import com.my.dialer.telecom.FloatingCallPopupManager
import com.my.dialer.telecom.TelecomHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DialerUiState(
    val selectedTab: DialerTab = DialerTab.RECENTS,
    val callLog: List<CallLogItem> = emptyList(),
    val contacts: List<ContactItem> = emptyList(),
    val favorites: List<FavoriteItem> = emptyList(),
    val blockedNumbers: List<String> = emptyList(),
    val quickReplies: List<String> = DialerPreferences.defaultQuickReplies,
    val speedDials: Map<String, String> = emptyMap(),
    val recentsFilter: RecentsFilter = RecentsFilter.ALL,
    val contactsQuery: String = "",
    val globalSearchQuery: String = "",
    val isSearchOpen: Boolean = false,
    val dialedNumber: String = "",
    val selectedContactDetail: ContactDetailTarget? = null,
    val isLoading: Boolean = false,
    val hasCallLogPermission: Boolean = false,
    val hasContactsPermission: Boolean = false,
    val isDefaultDialer: Boolean = false,
    val canDrawOverlays: Boolean = false,
    val canPostNotifications: Boolean = true,
    val canUseFullScreenIntent: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val profileName: String = "My Profile",
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val swipeCardsEnabled: Boolean = true,
    val swipeConfirmCallEnabled: Boolean = false,
    val vibrateOnConnectEnabled: Boolean = true,
    val callBgUri: String? = null,
    val callBgIsVideo: Boolean = false,
    val appBgUri: String? = null,
    val appBgIsVideo: Boolean = false,
    val popupBgUri: String? = null,
    val callBgBrightness: Int = 100,
    val customRingtoneUri: String? = null,
    val customRingtoneName: String = "Default System Ringtone",
    val pendingConfirmCall: ContactDetailTarget? = null,
    val toastMessage: String? = null
) {
    val filteredRecents: List<CallLogItem>
        get() = callLog.filter { item ->
            when (recentsFilter) {
                RecentsFilter.ALL -> true
                RecentsFilter.MISSED -> item.type == CallType.MISSED
                RecentsFilter.INCOMING -> item.type == CallType.INCOMING
                RecentsFilter.OUTGOING -> item.type == CallType.OUTGOING
            }
        }

    val filteredContacts: List<ContactItem>
        get() = if (contactsQuery.isBlank()) contacts
        else contacts.filter { DialerFormatter.matchesContactQuery(it.name, it.phone, contactsQuery) }

    val dialerMatches: List<ContactItem>
        get() = if (dialedNumber.isBlank()) emptyList()
        else contacts.filter { DialerFormatter.matchesContactQuery(it.name, it.phone, dialedNumber) }.take(6)

    val exactDialerMatch: ContactItem?
        get() = if (dialedNumber.isBlank()) null
        else contacts.firstOrNull { DialerFormatter.numbersMatch(it.phone, dialedNumber) }
}

class DialerViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val _uiState = MutableStateFlow(DialerUiState())
    val uiState: StateFlow<DialerUiState> = _uiState.asStateFlow()

    init {
        DialerPreferences.ensureInitialized(appContext)
        syncPreferencesAndStatus()
        refreshData()
    }

    fun syncPreferencesAndStatus() {
        val c = appContext
        _uiState.update {
            it.copy(
                favorites = DialerPreferences.getFavorites(c),
                blockedNumbers = DialerPreferences.getBlockedNumbers(c),
                quickReplies = DialerPreferences.getQuickReplies(c),
                speedDials = DialerPreferences.getAllSpeedDials(c),
                themeMode = DialerPreferences.getThemeMode(c),
                profileName = DialerPreferences.getProfileName(c),
                soundEnabled = DialerPreferences.isSoundEnabled(c),
                vibrationEnabled = DialerPreferences.isVibrationEnabled(c),
                swipeCardsEnabled = DialerPreferences.isSwipeCardsEnabled(c),
                swipeConfirmCallEnabled = DialerPreferences.isSwipeConfirmCallEnabled(c),
                vibrateOnConnectEnabled = DialerPreferences.isVibrateOnConnectEnabled(c),
                callBgUri = DialerPreferences.getCallBgUri(c),
                callBgIsVideo = DialerPreferences.isCallBgVideo(c),
                appBgUri = DialerPreferences.getAppBgUri(c),
                appBgIsVideo = DialerPreferences.isAppBgVideo(c),
                popupBgUri = DialerPreferences.getPopupBgUri(c),
                callBgBrightness = DialerPreferences.getCallBgBrightness(c),
                customRingtoneUri = DialerPreferences.getCustomRingtoneUri(c),
                customRingtoneName = DialerPreferences.getCustomRingtoneName(c),
                hasCallLogPermission = c.checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED,
                hasContactsPermission = c.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED,
                isDefaultDialer = TelecomHelper.isDefaultDialer(c),
                canDrawOverlays = FloatingCallPopupManager.canShowOverlay(c),
                canPostNotifications = CallNotificationManager.canPostNotifications(c),
                canUseFullScreenIntent = CallNotificationManager.canUseFullScreenIntent(c)
            )
        }
    }

    fun refreshData() {
        syncPreferencesAndStatus()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val calls = DialerRepository.loadCallLog(appContext)
            val contacts = DialerRepository.loadContacts(appContext)
            _uiState.update {
                it.copy(
                    callLog = calls,
                    contacts = contacts,
                    isLoading = false
                )
            }
        }
    }

    fun selectTab(tab: DialerTab) {
        _uiState.update { it.copy(selectedTab = tab, isSearchOpen = false) }
    }

    fun setRecentsFilter(filter: RecentsFilter) {
        _uiState.update { it.copy(recentsFilter = filter) }
    }

    fun updateContactsQuery(q: String) {
        _uiState.update { it.copy(contactsQuery = q) }
    }

    fun openSearch() {
        _uiState.update { it.copy(isSearchOpen = true, globalSearchQuery = "") }
    }

    fun closeSearch() {
        _uiState.update { it.copy(isSearchOpen = false, globalSearchQuery = "") }
    }

    fun updateGlobalSearchQuery(q: String) {
        _uiState.update { it.copy(globalSearchQuery = q) }
    }

    fun appendDialDigit(digit: String) {
        _uiState.update { state ->
            if (state.dialedNumber.length >= 24) state
            else state.copy(dialedNumber = state.dialedNumber + digit)
        }
    }

    fun setDialedNumber(number: String) {
        _uiState.update { it.copy(dialedNumber = DialerFormatter.normalizeNumber(number).take(24)) }
    }

    fun backspaceDialDigit() {
        _uiState.update { it.copy(dialedNumber = it.dialedNumber.dropLast(1)) }
    }

    fun clearDialedNumber() {
        _uiState.update { it.copy(dialedNumber = "") }
    }

    fun openContactDetails(target: ContactDetailTarget) {
        _uiState.update { it.copy(selectedContactDetail = target, isSearchOpen = false) }
    }

    fun closeContactDetails() {
        _uiState.update { it.copy(selectedContactDetail = null) }
    }

    fun requestConfirmCall(target: ContactDetailTarget) {
        _uiState.update { it.copy(pendingConfirmCall = target) }
    }

    fun dismissConfirmCall() {
        _uiState.update { it.copy(pendingConfirmCall = null) }
    }

    fun toggleFavorite(name: String, phone: String, photoUri: String?) {
        val isFav = DialerPreferences.isFavorite(appContext, phone)
        if (isFav) {
            DialerPreferences.removeFavorite(appContext, phone)
            showToast("Removed from Favorites")
        } else {
            DialerPreferences.addFavorite(appContext, FavoriteItem(name.ifBlank { phone }, phone, photoUri))
            showToast("Added to Favorites")
        }
        syncPreferencesAndStatus()
    }

    fun removeFavorite(phone: String) {
        DialerPreferences.removeFavorite(appContext, phone)
        syncPreferencesAndStatus()
        showToast("Removed from Favorites")
    }

    fun addFavorite(contact: ContactItem) {
        if (DialerPreferences.addFavorite(appContext, FavoriteItem(contact.name, contact.phone, contact.photoUri))) {
            syncPreferencesAndStatus()
            showToast("Added ${contact.name} to Favorites")
        } else {
            showToast("Already in Favorites")
        }
    }

    fun toggleBlocked(phone: String) {
        val isBlk = DialerPreferences.isBlocked(appContext, phone)
        if (isBlk) {
            DialerPreferences.removeBlockedNumber(appContext, phone)
            showToast("Number unblocked")
        } else {
            if (DialerPreferences.addBlockedNumber(appContext, phone)) {
                showToast("Number blocked")
            } else {
                showToast("Enter a valid number to block")
            }
        }
        syncPreferencesAndStatus()
    }

    fun deleteCallLogEntry(id: String) {
        viewModelScope.launch {
            val ok = DialerRepository.deleteCallLogEntry(appContext, id)
            if (ok) {
                refreshData()
                showToast("Call removed from history")
            } else {
                showToast("Unable to delete call log entry")
            }
        }
    }

    fun clearCallLog() {
        viewModelScope.launch {
            val ok = DialerRepository.clearAllCallLog(appContext)
            if (ok) {
                refreshData()
                showToast("Call history cleared")
            } else {
                showToast("Unable to clear call history")
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        DialerPreferences.setThemeMode(appContext, mode)
        syncPreferencesAndStatus()
    }

    fun setProfileName(name: String) {
        DialerPreferences.setProfileName(appContext, name)
        syncPreferencesAndStatus()
        showToast("Profile updated")
    }

    fun setSoundEnabled(v: Boolean) {
        DialerPreferences.setSoundEnabled(appContext, v)
        syncPreferencesAndStatus()
    }

    fun setVibrationEnabled(v: Boolean) {
        DialerPreferences.setVibrationEnabled(appContext, v)
        syncPreferencesAndStatus()
    }

    fun setSwipeCardsEnabled(v: Boolean) {
        DialerPreferences.setSwipeCardsEnabled(appContext, v)
        syncPreferencesAndStatus()
    }

    fun setSwipeConfirmCallEnabled(v: Boolean) {
        DialerPreferences.setSwipeConfirmCallEnabled(appContext, v)
        syncPreferencesAndStatus()
    }

    fun setVibrateOnConnectEnabled(v: Boolean) {
        DialerPreferences.setVibrateOnConnectEnabled(appContext, v)
        syncPreferencesAndStatus()
    }

    fun setCallBgBrightness(pct: Int) {
        DialerPreferences.setCallBgBrightness(appContext, pct)
        syncPreferencesAndStatus()
    }

    fun setSpeedDial(digit: String, number: String): Boolean {
        val ok = DialerPreferences.setSpeedDial(appContext, digit, number)
        syncPreferencesAndStatus()
        showToast(if (ok) "Speed dial $digit updated" else "Enter a valid phone number")
        return ok
    }

    fun setQuickReplies(replies: List<String>) {
        DialerPreferences.setQuickReplies(appContext, replies)
        syncPreferencesAndStatus()
        showToast("Quick responses saved")
    }

    fun resetCallBg() {
        DialerPreferences.setCallBg(appContext, null, false)
        syncPreferencesAndStatus()
        showToast("Call wallpaper reset")
    }

    fun resetAppBg() {
        DialerPreferences.setAppBg(appContext, null, false)
        syncPreferencesAndStatus()
        showToast("App wallpaper reset")
    }

    fun resetPopupBg() {
        DialerPreferences.setPopupBg(appContext, null)
        syncPreferencesAndStatus()
        showToast("Popup background reset")
    }

    fun resetRingtone() {
        DialerPreferences.setCustomRingtone(appContext, null, null)
        syncPreferencesAndStatus()
        showToast("Ringtone reset to Default")
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
        viewModelScope.launch {
            delay(2100L)
            _uiState.update { if (it.toastMessage == message) it.copy(toastMessage = null) else it }
        }
    }
}
