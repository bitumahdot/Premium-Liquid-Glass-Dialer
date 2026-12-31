package com.my.dialer.data

enum class CallType {
    MISSED,
    INCOMING,
    OUTGOING
}

enum class ThemeMode(val storageValue: Int, val label: String) {
    LIGHT(0, "Light"),
    DARK(1, "Dark"),
    SYSTEM(2, "System");

    companion object {
        fun fromStorage(value: Int): ThemeMode = entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}

enum class DialerTab(val index: Int, val label: String) {
    FAVORITES(0, "Favorites"),
    RECENTS(1, "Recents"),
    CONTACTS(2, "Contacts"),
    KEYPAD(3, "Keypad"),
    SETTINGS(4, "Settings");

    companion object {
        fun fromIndex(index: Int): DialerTab = entries.firstOrNull { it.index == index } ?: RECENTS
    }
}

enum class RecentsFilter(val label: String) {
    ALL("All"),
    MISSED("Missed"),
    INCOMING("Incoming"),
    OUTGOING("Outgoing")
}

data class CallLogItem(
    val id: String,
    val name: String,
    val phone: String,
    val timestamp: Long,
    val type: CallType,
    val photoUri: String? = null,
    val durationSeconds: Long = 0L
) {
    fun displayName(): String = name.ifBlank { phone.ifBlank { "Unknown" } }
    fun initial(): String = displayName().trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "#"
}

data class ContactItem(
    val id: String,
    val name: String,
    val phone: String,
    val photoUri: String? = null
) {
    fun initial(): String = name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "#"
}

data class FavoriteItem(
    val name: String,
    val phone: String,
    val photoUri: String? = null
) {
    fun displayName(): String = name.ifBlank { phone.ifBlank { "Unknown" } }
    fun initial(): String = displayName().trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "#"
}

data class ContactDetailTarget(
    val name: String,
    val phone: String,
    val photoUri: String? = null,
    val contactId: String? = null
) {
    fun displayName(): String = name.ifBlank { phone.ifBlank { "Unknown" } }
    fun initial(): String = displayName().trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "#"
}

data class ActiveCallSnapshot(
    val sessionId: Long = 0L,
    val name: String = "",
    val phone: String = "",
    val photoUri: String? = null,
    val isIncoming: Boolean = false,
    val isRinging: Boolean = false,
    val isActive: Boolean = false,
    val isOnHold: Boolean = false,
    val isDisconnecting: Boolean = false,
    val callStartMs: Long = 0L,
    val speakerOn: Boolean = false,
    val bluetoothOn: Boolean = false,
    val bluetoothAvailable: Boolean = false,
    val mutedOn: Boolean = false,
    val videoCapable: Boolean = false
) {
    fun displayName(): String = if (name.isNotBlank() && name != phone) name else {
        if (phone.isNotBlank()) DialerFormatter.formatForDisplay(phone) else "Unknown"
    }
    fun initial(): String = displayName().trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "#"
}
