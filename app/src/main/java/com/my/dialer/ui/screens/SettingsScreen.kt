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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.my.dialer.R
import com.my.dialer.data.ThemeMode
import com.my.dialer.ui.components.GlassAvatar
import com.my.dialer.ui.components.GlassDialogFrame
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
    onPreviewCallScreen: () -> Unit,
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Authentic iOS Profile Card at top of Settings
            item {
                val shape = RoundedCornerShape(24.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(palette.surfaceGlass)
                        .border(0.85.dp, palette.cardBorderBrush, shape)
                        .clickable { showProfileDialog = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassAvatar(
                        photoUri = null,
                        initial = state.profileName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "M",
                        size = 56.dp,
                        fontSizeSp = 22f
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.profileName,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (state.isDefaultDialer) "Default Phone App • Active" else "Tap to edit profile & caller ID",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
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

            item {
                IosSettingsGroup(title = "Popups, Banners & Preview") {
                    IosSettingsRow(
                        iconRes = R.drawable.ic_bell,
                        badgeColor = Color(0xFFFF3B30),
                        title = "Notifications",
                        value = if (state.canPostNotifications) "On" else "Allow",
                        onClick = onOpenNotificationSettings
                    )
                    IosDivider()
                    IosSettingsRow(
                        iconRes = R.drawable.ic_settings,
                        badgeColor = Color(0xFF007AFF),
                        title = "Floating Popup Overlay",
                        value = if (state.canDrawOverlays) "On" else "Allow",
                        onClick = onOpenOverlayPermission
                    )
                    IosDivider()
                    IosSettingsRow(
                        iconRes = R.drawable.ic_info,
                        badgeColor = Color(0xFFFF9500),
                        title = "Full-Screen Alerts",
                        value = if (state.canUseFullScreenIntent) "On" else "Allow",
                        onClick = onOpenFullScreenIntentSettings
                    )
                    IosDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PillActionButton(
                            label = "Popup",
                            iconRes = R.drawable.ic_call_incoming,
                            filled = true,
                            onClick = onTestFloatingPopup,
                            modifier = Modifier.weight(1f)
                        )
                        PillActionButton(
                            label = "Banner",
                            iconRes = R.drawable.ic_bell,
                            onClick = onTestHeadsUpBanner,
                            modifier = Modifier.weight(1f)
                        )
                        PillActionButton(
                            label = "Call UI",
                            iconRes = R.drawable.ic_phone,
                            onClick = onPreviewCallScreen,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                IosSettingsGroup(title = "General") {
                    IosSettingsRow(
                        iconRes = R.drawable.ic_phone,
                        badgeColor = Color(0xFF34C759),
                        title = "Default Phone App",
                        value = if (state.isDefaultDialer) "Active" else "Set",
                        onClick = onRequestDefaultDialer
                    )
                    IosDivider()
                    IosSettingsRow(
                        iconRes = R.drawable.ic_sun,
                        badgeColor = Color(0xFF5856D6),
                        title = "Appearance",
                        value = state.themeMode.label,
                        onClick = { showAppearanceDialog = true }
                    )
                }
            }

            item {
                IosSettingsGroup(title = "Personalization") {
                    IosSettingsRow(
                        iconRes = R.drawable.ic_video,
                        badgeColor = Color(0xFFAF52DE),
                        title = "Wallpapers & Video",
                        value = "Customize",
                        onClick = { showWallpapersDialog = true }
                    )
                    IosDivider()
                    IosSettingsRow(
                        iconRes = R.drawable.ic_sun,
                        badgeColor = Color(0xFFFF9500),
                        title = "Call Poster Brightness",
                        value = "${state.callBgBrightness}%",
                        onClick = { showBrightnessDialog = true }
                    )
                    IosDivider()
                    IosSettingsRow(
                        iconRes = R.drawable.ic_volume,
                        badgeColor = Color(0xFFFF2D55),
                        title = "Ringtone",
                        value = state.customRingtoneName.take(16),
                        onClick = { showRingtoneDialog = true }
                    )
                }
            }

            item {
                IosSettingsGroup(title = "Sounds & Haptics") {
                    IosSettingsToggleRow(
                        iconRes = R.drawable.ic_volume,
                        badgeColor = Color(0xFF007AFF),
                        title = "Dialpad Tones",
                        checked = state.soundEnabled,
                        backdrop = backdrop,
                        onCheckedChange = onSetSoundEnabled
                    )
                    IosDivider()
                    IosSettingsToggleRow(
                        iconRes = R.drawable.ic_settings,
                        badgeColor = Color(0xFF34C759),
                        title = "Keypad Vibration",
                        checked = state.vibrationEnabled,
                        backdrop = backdrop,
                        onCheckedChange = onSetVibrationEnabled
                    )
                    IosDivider()
                    IosSettingsToggleRow(
                        iconRes = R.drawable.ic_bell,
                        badgeColor = Color(0xFFFF9500),
                        title = "Vibrate on Connect",
                        checked = state.vibrateOnConnectEnabled,
                        backdrop = backdrop,
                        onCheckedChange = onSetVibrateOnConnect
                    )
                    IosDivider()
                    IosSettingsToggleRow(
                        iconRes = R.drawable.ic_call_outgoing,
                        badgeColor = Color(0xFF32ADE6),
                        title = "Swipe Cards to Call",
                        checked = state.swipeCardsEnabled,
                        backdrop = backdrop,
                        onCheckedChange = onSetSwipeCardsEnabled
                    )
                    IosDivider()
                    IosSettingsToggleRow(
                        iconRes = R.drawable.ic_shield,
                        badgeColor = Color(0xFF5856D6),
                        title = "Confirm Outgoing Calls",
                        checked = state.swipeConfirmCallEnabled,
                        backdrop = backdrop,
                        onCheckedChange = onSetSwipeConfirmEnabled
                    )
                }
            }

            item {
                IosSettingsGroup(title = "Call Handling") {
                    IosSettingsRow(
                        iconRes = R.drawable.ic_keypad,
                        badgeColor = Color(0xFF34C759),
                        title = "Speed Dial (2–9)",
                        value = "${state.speedDials.count { it.value.isNotBlank() }} set",
                        onClick = { showSpeedDialDialog = true }
                    )
                    IosDivider()
                    IosSettingsRow(
                        iconRes = R.drawable.ic_message,
                        badgeColor = Color(0xFF007AFF),
                        title = "Quick Responses",
                        value = "${state.quickReplies.size}",
                        onClick = { showQuickRepliesDialog = true }
                    )
                    IosDivider()
                    IosSettingsRow(
                        iconRes = R.drawable.ic_block,
                        badgeColor = Color(0xFFFF3B30),
                        title = "Blocked Numbers",
                        value = "${state.blockedNumbers.size}",
                        onClick = { showBlockedDialog = true }
                    )
                }
            }

            item {
                IosSettingsGroup(title = "About") {
                    IosSettingsRow(
                        iconRes = R.drawable.ic_info,
                        badgeColor = Color(0xFF8E8E93),
                        title = "Premium Dialer",
                        value = "v2.0.0",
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
        GlassDialogFrame(title = "Call Poster Brightness", onDismiss = { showBrightnessDialog = false }) {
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
                        DialogChoiceRow("$key  •  $assigned") { editingDigit = key }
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
                text = "iOS-inspired Dialer powered by Jetpack Compose and Kyant0/AndroidLiquidGlass (Backdrop 2.0.2).\n\nIncoming & Active Call UI restored from NewProject20 design with full Popup ↔ Fullscreen shared morph transitions and launcher/exit animations.\n\nPackage: com.my.dialer • v2.0.0",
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
private fun IosSettingsGroup(
    title: String,
    content: @Composable () -> Unit
) {
    val palette = LocalDialerGlass.current
    val shape = RoundedCornerShape(24.dp)
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title.uppercase(),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            color = palette.textTertiary,
            modifier = Modifier.padding(start = 14.dp, bottom = 6.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(palette.surfaceGlass)
                .border(0.85.dp, palette.cardBorderBrush, shape)
        ) {
            content()
        }
    }
}

@Composable
private fun IosDivider() {
    HorizontalDivider(
        color = LocalDialerGlass.current.divider,
        thickness = 0.5.dp,
        modifier = Modifier.padding(start = 56.dp, end = 14.dp)
    )
}

@Composable
private fun IosIconBadge(iconRes: Int, color: Color) {
    Box(
        modifier = Modifier
            .size(29.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun IosSettingsRow(
    iconRes: Int,
    badgeColor: Color,
    title: String,
    value: String,
    onClick: () -> Unit
) {
    val palette = LocalDialerGlass.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IosIconBadge(iconRes, badgeColor)
        Spacer(Modifier.width(13.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            maxLines = 1
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = palette.textTertiary,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun IosSettingsToggleRow(
    iconRes: Int,
    badgeColor: Color,
    title: String,
    checked: Boolean,
    backdrop: Backdrop,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalDialerGlass.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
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
            IosIconBadge(iconRes, badgeColor)
            Spacer(Modifier.width(13.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
