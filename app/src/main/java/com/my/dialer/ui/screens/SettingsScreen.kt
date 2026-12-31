package com.my.dialer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.my.dialer.R
import com.my.dialer.data.ThemeMode
import com.my.dialer.ui.components.GlassDialogFrame
import com.my.dialer.ui.components.GlassRowCard
import com.my.dialer.ui.components.PillActionButton
import com.my.dialer.ui.components.ScreenHeader
import com.my.dialer.ui.components.liquid.LiquidSlider
import com.my.dialer.ui.components.liquid.LiquidToggle
import com.my.dialer.ui.theme.LocalDialerGlass
import com.my.dialer.ui.viewmodel.DialerUiState

@Composable
fun SettingsScreen(
    state: DialerUiState,
    backdrop: Backdrop,
    onRequestDefaultDialer: () -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onTestFloatingPopup: () -> Unit,
    onTestHeadsUpBanner: () -> Unit,
    onPickCallBg: () -> Unit,
    onPickAppBg: () -> Unit,
    onPickPopupBg: () -> Unit,
    onResetCallBg: () -> Unit,
    onResetAppBg: () -> Unit,
    onResetPopupBg: () -> Unit,
    onPickRingtoneFile: () -> Unit,
    onPickSystemRingtone: () -> Unit,
    onPreviewRingtone: () -> Unit,
    onResetRingtone: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetProfileName: (String) -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onSetVibrationEnabled: (Boolean) -> Unit,
    onSetSwipeCardsEnabled: (Boolean) -> Unit,
    onSetSwipeConfirmEnabled: (Boolean) -> Unit,
    onSetVibrateOnConnect: (Boolean) -> Unit,
    onSetCallBgBrightness: (Int) -> Unit,
    onSetSpeedDial: (digit: String, phone: String) -> Boolean,
    onSetQuickReplies: (List<String>) -> Unit,
    onToggleBlock: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDialerGlass.current

    var showProfileDialog by remember { mutableStateOf(false) }
    var showAppearanceDialog by remember { mutableStateOf(false) }
    var showBrightnessDialog by remember { mutableStateOf(false) }
    var showWallpapersDialog by remember { mutableStateOf(false) }
    var showRingtoneDialog by remember { mutableStateOf(false) }
    var showSpeedDialDialog by remember { mutableStateOf(false) }
    var showQuickRepliesDialog by remember { mutableStateOf(false) }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Settings",
            backdrop = backdrop,
            trailingActionIcon = R.drawable.ic_phone,
            trailingContentDescription = "Set as default phone app",
            onTrailingClick = onRequestDefaultDialer
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SettingsSectionLabel("General")
                GlassRowCard(shape = RoundedCornerShape(24.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsRow(
                            iconRes = R.drawable.ic_person,
                            title = "My Profile",
                            subtitle = state.profileName,
                            onClick = { showProfileDialog = true }
                        )
                        SettingsDivider()
                        SettingsRow(
                            iconRes = R.drawable.ic_phone,
                            title = "Default Phone App",
                            subtitle = if (state.isDefaultDialer) "Active default dialer" else "Tap to set as default",
                            accentIcon = state.isDefaultDialer,
                            onClick = onRequestDefaultDialer
                        )
                        SettingsDivider()
                        SettingsRow(
                            iconRes = R.drawable.ic_sun,
                            title = "Appearance",
                            subtitle = "${state.themeMode.label} theme",
                            onClick = { showAppearanceDialog = true }
                        )
                    }
                }
            }

            item {
                SettingsSectionLabel("Popups, Banners & Alerts")
                GlassRowCard(shape = RoundedCornerShape(24.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsRow(
                            iconRes = R.drawable.ic_bell,
                            title = "Notifications Permission",
                            subtitle = if (state.canPostNotifications) "Allowed · Heads-up banners enabled" else "Tap to allow call banners",
                            accentIcon = state.canPostNotifications,
                            onClick = onOpenNotificationSettings
                        )
                        SettingsDivider()
                        SettingsRow(
                            iconRes = R.drawable.ic_settings,
                            title = "Floating Incoming Call Popup",
                            subtitle = if (state.canDrawOverlays) "Overlay permission granted" else "Tap to allow display over apps",
                            accentIcon = state.canDrawOverlays,
                            onClick = onOpenOverlayPermission
                        )
                        SettingsDivider()
                        SettingsRow(
                            iconRes = R.drawable.ic_info,
                            title = "Full-Screen Call Alerts",
                            subtitle = if (state.canUseFullScreenIntent) "Enabled on lock screen" else "Tap to enable full-screen alerts",
                            accentIcon = state.canUseFullScreenIntent,
                            onClick = onOpenFullScreenIntentSettings
                        )
                        SettingsDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PillActionButton(
                                label = "Test Popup",
                                iconRes = R.drawable.ic_call_incoming,
                                filled = true,
                                onClick = onTestFloatingPopup,
                                modifier = Modifier.weight(1f)
                            )
                            PillActionButton(
                                label = "Test Banner",
                                iconRes = R.drawable.ic_bell,
                                filled = false,
                                onClick = onTestHeadsUpBanner,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                SettingsSectionLabel("Personalization")
                GlassRowCard(shape = RoundedCornerShape(24.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsRow(
                            iconRes = R.drawable.ic_video,
                            title = "Wallpapers & Video Background",
                            subtitle = "Call UI, app backdrop, and popup image",
                            onClick = { showWallpapersDialog = true }
                        )
                        SettingsDivider()
                        SettingsRow(
                            iconRes = R.drawable.ic_sun,
                            title = "Call Wallpaper Brightness",
                            subtitle = "${state.callBgBrightness}%",
                            onClick = { showBrightnessDialog = true }
                        )
                        SettingsDivider()
                        SettingsRow(
                            iconRes = R.drawable.ic_volume,
                            title = "Custom Ringtone",
                            subtitle = state.customRingtoneName,
                            onClick = { showRingtoneDialog = true }
                        )
                    }
                }
            }

            item {
                SettingsSectionLabel("Calling & Audio")
                GlassRowCard(shape = RoundedCornerShape(24.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsToggleRow(
                            iconRes = R.drawable.ic_volume,
                            title = "Dialpad Tones",
                            subtitle = "Play DTMF tone on key press",
                            checked = state.soundEnabled,
                            backdrop = backdrop,
                            onCheckedChange = onSetSoundEnabled
                        )
                        SettingsDivider()
                        SettingsToggleRow(
                            iconRes = R.drawable.ic_settings,
                            title = "Keypad Vibration",
                            subtitle = "Subtle haptic feedback on tap",
                            checked = state.vibrationEnabled,
                            backdrop = backdrop,
                            onCheckedChange = onSetVibrationEnabled
                        )
                        SettingsDivider()
                        SettingsToggleRow(
                            iconRes = R.drawable.ic_bell,
                            title = "Vibrate on Connect",
                            subtitle = "Pulse once when a call is answered",
                            checked = state.vibrateOnConnectEnabled,
                            backdrop = backdrop,
                            onCheckedChange = onSetVibrateOnConnect
                        )
                        SettingsDivider()
                        SettingsToggleRow(
                            iconRes = R.drawable.ic_call_outgoing,
                            title = "Swipe Cards to Call",
                            subtitle = "Swipe right on contacts and recents",
                            checked = state.swipeCardsEnabled,
                            backdrop = backdrop,
                            onCheckedChange = onSetSwipeCardsEnabled
                        )
                        SettingsDivider()
                        SettingsToggleRow(
                            iconRes = R.drawable.ic_shield,
                            title = "Confirm Outgoing Calls",
                            subtitle = "Slide to confirm before dialing",
                            checked = state.swipeConfirmCallEnabled,
                            backdrop = backdrop,
                            onCheckedChange = onSetSwipeConfirmEnabled
                        )
                    }
                }
            }

            item {
                SettingsSectionLabel("Call Handling")
                GlassRowCard(shape = RoundedCornerShape(24.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsRow(
                            iconRes = R.drawable.ic_keypad,
                            title = "Speed Dial (2–9)",
                            subtitle = "Long-press keypad digits to call",
                            onClick = { showSpeedDialDialog = true }
                        )
                        SettingsDivider()
                        SettingsRow(
                            iconRes = R.drawable.ic_message,
                            title = "Quick Responses",
                            subtitle = "${state.quickReplies.size} custom replies",
                            onClick = { showQuickRepliesDialog = true }
                        )
                        SettingsDivider()
                        SettingsRow(
                            iconRes = R.drawable.ic_block,
                            title = "Blocked Numbers",
                            subtitle = "${state.blockedNumbers.size} blocked",
                            onClick = { showBlockedDialog = true }
                        )
                    }
                }
            }

            item {
                SettingsSectionLabel("About")
                GlassRowCard(shape = RoundedCornerShape(24.dp)) {
                    SettingsRow(
                        iconRes = R.drawable.ic_info,
                        title = "Premium Dialer",
                        subtitle = "v2.0.0 · Compose + Kyant0 AndroidLiquidGlass",
                        onClick = { showAboutDialog = true }
                    )
                }
            }
        }
    }

    if (showProfileDialog) {
        var text by remember { mutableStateOf(state.profileName) }
        GlassDialogFrame(title = "Edit Profile Name", onDismiss = { showProfileDialog = false }) {
            GlassTextField(value = text, onValueChange = { text = it }, placeholder = "Your name")
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                PillActionButton(label = "Cancel", onClick = { showProfileDialog = false })
                PillActionButton(label = "Save", filled = true, onClick = {
                    onSetProfileName(text)
                    showProfileDialog = false
                })
            }
        }
    }

    if (showAppearanceDialog) {
        GlassDialogFrame(title = "Appearance", onDismiss = { showAppearanceDialog = false }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    val selected = mode == state.themeMode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (selected) palette.accentBlueSoft else palette.surfaceGlassSubtle)
                            .border(
                                0.85.dp,
                                if (selected) palette.accentBlue.copy(alpha = 0.5f) else palette.divider,
                                RoundedCornerShape(18.dp)
                            )
                            .clickable {
                                onSetThemeMode(mode)
                                showAppearanceDialog = false
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (selected) palette.accentBlue else palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showBrightnessDialog) {
        var sliderVal by remember { mutableFloatStateOf(state.callBgBrightness.toFloat()) }
        GlassDialogFrame(title = "Call Wallpaper Brightness", onDismiss = { showBrightnessDialog = false }) {
            Text(
                text = "${sliderVal.toInt()}%",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )
            Spacer(Modifier.height(14.dp))
            LiquidSlider(
                value = sliderVal,
                onValueChange = { sliderVal = it },
                valueRange = 40f..180f,
                backdrop = backdrop,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(70 to "Dim", 100 to "Normal", 140 to "Bright", 180 to "Max").forEach { (v, lbl) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surfaceGlassSubtle)
                            .clickable { sliderVal = v.toFloat() }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                PillActionButton(label = "Cancel", onClick = { showBrightnessDialog = false })
                PillActionButton(label = "Save", filled = true, onClick = {
                    onSetCallBgBrightness(sliderVal.toInt())
                    showBrightnessDialog = false
                })
            }
        }
    }

    if (showWallpapersDialog) {
        GlassDialogFrame(title = "Wallpapers & Backgrounds", onDismiss = { showWallpapersDialog = false }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DialogChoiceRow("Call UI Photo / Video") { showWallpapersDialog = false; onPickCallBg() }
                DialogChoiceRow("App UI Photo / Video") { showWallpapersDialog = false; onPickAppBg() }
                DialogChoiceRow("Incoming Popup Background") { showWallpapersDialog = false; onPickPopupBg() }
                DialogChoiceRow("Reset Call UI Background", destructive = true) { showWallpapersDialog = false; onResetCallBg() }
                DialogChoiceRow("Reset App UI Background", destructive = true) { showWallpapersDialog = false; onResetAppBg() }
                DialogChoiceRow("Reset Popup Background", destructive = true) { showWallpapersDialog = false; onResetPopupBg() }
            }
        }
    }

    if (showRingtoneDialog) {
        GlassDialogFrame(title = "Custom Ringtone", onDismiss = { showRingtoneDialog = false }) {
            Text(
                text = "Current: ${state.customRingtoneName}",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DialogChoiceRow("Choose Audio File (MP3 / WAV / OGG)") { showRingtoneDialog = false; onPickRingtoneFile() }
                DialogChoiceRow("Choose System Ringtone") { showRingtoneDialog = false; onPickSystemRingtone() }
                DialogChoiceRow("Preview / Stop Current Ringtone") { onPreviewRingtone() }
                DialogChoiceRow("Reset to Default Ringtone", destructive = true) { showRingtoneDialog = false; onResetRingtone() }
            }
        }
    }

    if (showSpeedDialDialog) {
        var editingDigit by remember { mutableStateOf<String?>(null) }
        GlassDialogFrame(
            title = if (editingDigit == null) "Speed Dial (2–9)" else "Speed Dial $editingDigit",
            onDismiss = { showSpeedDialDialog = false }
        ) {
            val d = editingDigit
            if (d == null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (2..9).forEach { digit ->
                        val key = digit.toString()
                        val assigned = state.speedDials[key].orEmpty().ifBlank { "Not set" }
                        DialogChoiceRow("$key  ·  $assigned") { editingDigit = key }
                    }
                }
            } else {
                var num by remember(d) { mutableStateOf(state.speedDials[d].orEmpty()) }
                GlassTextField(value = num, onValueChange = { num = it }, placeholder = "Phone number (blank to clear)")
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                    PillActionButton(label = "Back", onClick = { editingDigit = null })
                    PillActionButton(label = "Save", filled = true, onClick = {
                        if (onSetSpeedDial(d, num)) editingDigit = null
                    })
                }
            }
        }
    }

    if (showQuickRepliesDialog) {
        var draft by remember { mutableStateOf(state.quickReplies.joinToString("\n")) }
        GlassDialogFrame(title = "Quick Responses", onDismiss = { showQuickRepliesDialog = false }) {
            Text(
                text = "One response per line (up to 6):",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(Modifier.height(8.dp))
            GlassTextField(value = draft, onValueChange = { draft = it }, placeholder = "Enter quick responses…", singleLine = false)
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                PillActionButton(label = "Cancel", onClick = { showQuickRepliesDialog = false })
                PillActionButton(label = "Save", filled = true, onClick = {
                    onSetQuickReplies(draft.lines())
                    showQuickRepliesDialog = false
                })
            }
        }
    }

    if (showBlockedDialog) {
        var newNumber by remember { mutableStateOf("") }
        GlassDialogFrame(title = "Blocked Numbers", onDismiss = { showBlockedDialog = false }) {
            GlassTextField(value = newNumber, onValueChange = { newNumber = it }, placeholder = "Add number to block")
            Spacer(Modifier.height(10.dp))
            PillActionButton(
                label = "Block Number",
                filled = true,
                onClick = {
                    if (newNumber.isNotBlank()) {
                        onToggleBlock(newNumber)
                        newNumber = ""
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            if (state.blockedNumbers.isEmpty()) {
                Text("No blocked numbers", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.blockedNumbers.forEach { num ->
                        DialogChoiceRow("Unblock: $num", destructive = true) { onToggleBlock(num) }
                    }
                }
            }
        }
    }

    if (showAboutDialog) {
        GlassDialogFrame(title = "Premium Dialer", onDismiss = { showAboutDialog = false }) {
            Text(
                text = "Powered by Jetpack Compose, Material 3, and Kyant0/AndroidLiquidGlass (Backdrop 2.0.2) for real lens refraction, chromatic aberration, and spring-damped jelly motion.\n\nPackage: com.my.dialer\nVersion: 2.0.0\nCalls, contacts, history, notifications, DTMF, and audio routing run directly on native Android Telecom APIs.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                PillActionButton(label = "Done", filled = true, onClick = { showAboutDialog = false })
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    val palette = LocalDialerGlass.current
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = palette.textTertiary,
        modifier = Modifier.padding(start = 10.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsDivider() {
    val palette = LocalDialerGlass.current
    HorizontalDivider(
        color = palette.divider,
        thickness = 0.6.dp,
        modifier = Modifier.padding(start = 58.dp, end = 16.dp)
    )
}

@Composable
private fun SettingsRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    accentIcon: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalDialerGlass.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (accentIcon) palette.accentBlueSoft else palette.surfaceGlassSubtle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (accentIcon) palette.accentBlue else palette.textPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = palette.textTertiary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SettingsToggleRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    backdrop: Backdrop,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalDialerGlass.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClick = { onCheckedChange(!checked) }
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceGlassSubtle),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = if (checked) palette.accentBlue else palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        LiquidToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
            backdrop = backdrop
        )
    }
}

@Composable
private fun DialogChoiceRow(
    label: String,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalDialerGlass.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (destructive) palette.accentRedSoft else palette.surfaceGlassSubtle)
            .border(0.7.dp, palette.divider, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = if (destructive) palette.accentRed else palette.textPrimary
        )
    }
}

@Composable
private fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean = true
) {
    val palette = LocalDialerGlass.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surfaceGlassSubtle)
            .border(0.85.dp, palette.cardBorderBrush, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, style = MaterialTheme.typography.bodyLarge, color = palette.textTertiary)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
            cursorBrush = SolidColor(palette.accentBlue),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
