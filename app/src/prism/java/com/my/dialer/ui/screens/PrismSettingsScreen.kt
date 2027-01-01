package com.my.dialer.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.my.dialer.R
import com.my.dialer.data.ThemeMode
import com.my.dialer.ui.components.PrismCard
import com.my.dialer.ui.components.PrismPillButton
import com.my.dialer.ui.theme.LocalPrismPalette
import com.my.dialer.ui.viewmodel.DialerUiState
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.PrismalGlass
import com.styropyr0.prismal.components.PrismalGlassSlider
import com.styropyr0.prismal.components.PrismalGlassToggle
import com.styropyr0.prismal.components.PrismalGradientGlassPanel
import com.styropyr0.prismal.components.PrismalSegmentedControl
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle

/**
 * Distinct Prism Settings screen showcasing native styropyr0/PrismalAGSL components:
 *  - PrismalGradientGlassPanel hero status card reporting live PrismalGlass.pipeline tier
 *  - PrismalSegmentedControl theme selector
 *  - PrismalGlassToggle switches & PrismalGlassSlider brightness control
 */
@Composable
fun PrismSettingsScreen(
    state: DialerUiState,
    backdrop: PrismalBackdrop,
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
    onSetSoundEnabled: (Boolean) -> Unit,
    onSetVibrationEnabled: (Boolean) -> Unit,
    onSetSwipeCardsEnabled: (Boolean) -> Unit,
    onSetSwipeConfirmEnabled: (Boolean) -> Unit,
    onSetVibrateOnConnect: (Boolean) -> Unit,
    onSetCallBgBrightness: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrismPalette.current
    val themes = listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM)
    val themeLabels = listOf("Quartz", "Obsidian", "Auto")
    var localBrightness by remember(state.callBgBrightness) { mutableStateOf(state.callBgBrightness.toFloat()) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("PRISM ENGINE", style = MaterialTheme.typography.labelSmall, color = palette.accentSecondary)
                Text("Control Studio", style = MaterialTheme.typography.headlineLarge, color = palette.textPrimary)
            }
        }

        // Hero PrismalGradientGlassPanel displaying live shader pipeline tier
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
            ) {
                PrismalGradientGlassPanel(
                    backdrop = backdrop,
                    height = 132.dp,
                    blurRadiusDp = 16.dp,
                    refractionHeightDp = 24.dp,
                    refractionAmountDp = 30.dp,
                    refractionTopWeight = 0.35f,
                    refractionMiddleWeight = 0.65f,
                    refractionBottomWeight = 0.25f,
                    chromaticAberration = 0.65f,
                    tint = palette.accentPrimary.copy(alpha = 0.28f)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.accentSecondary.copy(alpha = 0.22f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "TIER: ${PrismalGlass.pipeline.name.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accentSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background((if (state.isDefaultDialer) palette.accentGreen else palette.accentAmber).copy(alpha = 0.22f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (state.isDefaultDialer) "DEFAULT DIALER" else "NOT DEFAULT",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.isDefaultDialer) palette.accentGreen else palette.accentAmber
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = state.profileName.ifBlank { "Prism Dialer" },
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (PrismalGlass.supportsRefraction) {
                            "AGSL dispersion & SDF refraction active"
                        } else {
                            "Adaptive RenderEffect / frost active"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }
        }

        // Quick Previews (Popup, Banner, Fullscreen Call UI)
        item {
            PrismCard(backdrop = backdrop, shape = PrismalRoundedRectangle(24.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("LIVE PREVIEWS", style = MaterialTheme.typography.labelSmall, color = palette.accentPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PrismPillButton("Popup", isPrimary = false, onClick = onTestFloatingPopup, modifier = Modifier.weight(1f))
                        PrismPillButton("Banner", isPrimary = false, onClick = onTestHeadsUpBanner, modifier = Modifier.weight(1f))
                        PrismPillButton("Call UI", isPrimary = true, onClick = onPreviewCallScreen, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PrismPillButton(
                            if (state.isDefaultDialer) "Default Active" else "Set Default",
                            onClick = onRequestDefaultDialer,
                            modifier = Modifier.weight(1f)
                        )
                        PrismPillButton(
                            if (state.canDrawOverlays) "Overlay OK" else "Allow Overlay",
                            onClick = onOpenOverlayPermission,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PrismPillButton("Notifications", onClick = onOpenNotificationSettings, modifier = Modifier.weight(1f))
                        PrismPillButton("Full-Screen", onClick = onOpenFullScreenIntentSettings, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Theme Picker with PrismalSegmentedControl
        item {
            PrismCard(backdrop = backdrop, shape = PrismalRoundedRectangle(24.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("APPEARANCE", style = MaterialTheme.typography.labelSmall, color = palette.accentSecondary)
                    PrismalSegmentedControl(
                        labels = themeLabels,
                        selectedIndex = themes.indexOf(state.themeMode).coerceAtLeast(1),
                        onSelected = { idx -> themes.getOrNull(idx)?.let(onSetThemeMode) },
                        backdrop = backdrop,
                        textColor = palette.textPrimary,
                        height = 40.dp,
                        chromaticAberration = 0.5f,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Call Poster Brightness (${localBrightness.toInt()}%)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    PrismalGlassSlider(
                        value = { localBrightness },
                        onValueChange = {
                            localBrightness = it
                            onSetCallBgBrightness(it.toInt())
                        },
                        valueRange = 40f..160f,
                        visibilityThreshold = 1f,
                        backdrop = backdrop,
                        accentColor = palette.accentPrimary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Native PrismalGlassToggle switches
        item {
            PrismCard(backdrop = backdrop, shape = PrismalRoundedRectangle(24.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("HAPTICS & INTERACTION", style = MaterialTheme.typography.labelSmall, color = palette.accentPrimary)
                    PrismToggleRow("Keypad tones", state.soundEnabled, onSetSoundEnabled, backdrop, palette.accentSecondary)
                    PrismToggleRow("Touch vibration", state.vibrationEnabled, onSetVibrationEnabled, backdrop, palette.accentSecondary)
                    PrismToggleRow("Swipe cards to call", state.swipeCardsEnabled, onSetSwipeCardsEnabled, backdrop, palette.accentGreen)
                    PrismToggleRow("Confirm before calling", state.swipeConfirmCallEnabled, onSetSwipeConfirmEnabled, backdrop, palette.accentPrimary)
                    PrismToggleRow("Vibrate on connect", state.vibrateOnConnectEnabled, onSetVibrateOnConnect, backdrop, palette.accentGreen)
                }
            }
        }

        // Wallpapers & Ringtone
        item {
            PrismCard(backdrop = backdrop, shape = PrismalRoundedRectangle(24.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("MEDIA & SOUND", style = MaterialTheme.typography.labelSmall, color = palette.accentSecondary)
                    PrismActionRow("Call Poster", if (state.callBgUri != null) "Custom" else "Default", R.drawable.ic_sun, onPickCallBg, onResetCallBg.takeIf { state.callBgUri != null })
                    PrismActionRow("App Wallpaper", if (state.appBgUri != null) "Custom" else "Aurora", R.drawable.ic_sun, onPickAppBg, onResetAppBg.takeIf { state.appBgUri != null })
                    PrismActionRow("Popup Background", if (state.popupBgUri != null) "Custom" else "Default", R.drawable.ic_info, onPickPopupBg, onResetPopupBg.takeIf { state.popupBgUri != null })
                    PrismActionRow("Ringtone File", state.customRingtoneName.ifBlank { "System" }, R.drawable.ic_volume, onPickRingtoneFile, onResetRingtone.takeIf { state.customRingtoneName.isNotBlank() })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PrismPillButton("System Tone", onClick = onPickSystemRingtone, modifier = Modifier.weight(1f))
                        PrismPillButton("Preview Tone", isPrimary = true, onClick = onPreviewRingtone, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PrismToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    backdrop: PrismalBackdrop,
    accent: Color
) {
    val palette = LocalPrismPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
        PrismalGlassToggle(
            selected = { checked },
            onSelect = onCheckedChange,
            backdrop = backdrop,
            accentColor = accent
        )
    }
}

@Composable
private fun PrismActionRow(
    title: String,
    value: String,
    iconRes: Int,
    onClick: () -> Unit,
    onReset: (() -> Unit)?
) {
    val palette = LocalPrismPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(iconRes), null, tint = palette.accentSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = palette.textPrimary, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
        if (onReset != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                "Reset",
                style = MaterialTheme.typography.labelMedium,
                color = palette.accentRed,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onReset).padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
