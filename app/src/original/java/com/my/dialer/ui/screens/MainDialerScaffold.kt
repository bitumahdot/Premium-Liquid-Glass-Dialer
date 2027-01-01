package com.my.dialer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.my.dialer.R
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.DialerTab
import com.my.dialer.telecom.DialerInCallService
import com.my.dialer.ui.components.AmbientLiquidBackdrop
import com.my.dialer.ui.components.GlassAvatar
import com.my.dialer.ui.components.GlassDialogFrame
import com.my.dialer.ui.components.GlassModalHost
import com.my.dialer.ui.components.GlassToastHost
import com.my.dialer.ui.components.LiquidGlassBannerHost
import com.my.dialer.ui.components.LiquidGlassBottomNav
import com.my.dialer.ui.components.LocalGlassModalHost
import com.my.dialer.ui.components.PillActionButton
import com.my.dialer.ui.theme.LocalDialerGlass
import com.my.dialer.ui.viewmodel.DialerUiState
import com.my.dialer.ui.viewmodel.DialerViewModel

/**
 * High-FPS iOS 26 Root Scaffold with zero-cycle GPU-cached Kyant0 Backdrop:
 *   Layer 0: bgBackdrop -> static GPU-cached aurora / wallpaper (sampled directly by Tab Bar,
 *                          Keypad keys, Search bar, Header pills, Toasts, and Modals -> locked 60/120fps!).
 */
@Composable
fun MainDialerScaffold(
    state: DialerUiState,
    viewModel: DialerViewModel,
    onRequestPermissions: () -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onTestFloatingPopup: () -> Unit,
    onTestHeadsUpBanner: () -> Unit,
    onPreviewCallScreen: () -> Unit,
    onReturnToActiveCall: () -> Unit,
    onInitiateCall: (name: String, phone: String, photoUri: String?) -> Unit,
    onConfirmCallNow: (name: String, phone: String, photoUri: String?) -> Unit,
    onCallVoicemail: () -> Unit,
    onSpeedDial: (String) -> Unit,
    onSendSms: (String) -> Unit,
    onShareContact: (name: String, phone: String) -> Unit,
    onCopyNumber: (String) -> Unit,
    onAddContact: (String) -> Unit,
    onEditSystemContact: (String) -> Unit,
    onPickCallBg: () -> Unit,
    onPickAppBg: () -> Unit,
    onPickPopupBg: () -> Unit,
    onPickRingtoneFile: () -> Unit,
    onPickSystemRingtone: () -> Unit,
    onPreviewRingtone: () -> Unit,
    onStopRingtonePreview: () -> Unit
) {
    val bgBackdrop = rememberLayerBackdrop()
    val modalHost = remember { GlassModalHost() }
    val palette = LocalDialerGlass.current
    val activeCall by DialerInCallService.activeCall.collectAsState()

    BackHandler(enabled = modalHost.isVisible || state.isSearchOpen || state.selectedContactDetail != null) {
        when {
            modalHost.isVisible -> modalHost.requestDismiss()
            state.selectedContactDetail != null -> viewModel.closeContactDetails()
            state.isSearchOpen -> viewModel.closeSearch()
        }
    }

    LaunchedEffect(modalHost.isVisible) {
        if (!modalHost.isVisible) {
            kotlinx.coroutines.delay(240L)
            modalHost.clearIfHidden()
        }
    }

    CompositionLocalProvider(LocalGlassModalHost provides modalHost) {
        Box(modifier = Modifier.fillMaxSize()) {
            // LAYER 0: GPU-cached iOS 26 Aurora / Custom Wallpaper
            AmbientLiquidBackdrop(
                customBgUri = state.appBgUri,
                isVideo = state.appBgIsVideo,
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(bgBackdrop)
            )

            // LAYER 1: Active Tab Screen — directional iOS spring slide + scale + fade
            AnimatedContent(
                targetState = state.selectedTab,
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    val enterOffset: (Int) -> Int = { if (forward) it / 8 else -it / 8 }
                    val exitOffset: (Int) -> Int = { if (forward) -it / 10 else it / 10 }
                    (fadeIn(tween(185)) +
                        slideInHorizontally(spring(dampingRatio = 0.84f, stiffness = 460f), enterOffset) +
                        scaleIn(tween(200), initialScale = 0.965f)) togetherWith
                        (fadeOut(tween(120)) +
                            slideOutHorizontally(tween(160), exitOffset) +
                            scaleOut(tween(150), targetScale = 0.98f))
                },
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = if (activeCall != null) 66.dp else 0.dp),
                label = "iosTabSwitch"
            ) { tab ->
                when (tab) {
                    DialerTab.FAVORITES -> FavoritesScreen(
                        state = state,
                        backdrop = bgBackdrop,
                        onCall = onInitiateCall,
                        onMessage = onSendSms,
                        onShare = onShareContact,
                        onCopy = onCopyNumber,
                        onOpenDetails = viewModel::openContactDetails,
                        onAddFavorite = viewModel::addFavorite,
                        onRemoveFavorite = viewModel::removeFavorite,
                        onToggleBlock = viewModel::toggleBlocked,
                        onOpenSearch = viewModel::openSearch
                    )

                    DialerTab.RECENTS -> RecentsScreen(
                        state = state,
                        backdrop = bgBackdrop,
                        onSelectFilter = viewModel::setRecentsFilter,
                        onRequestPermission = onRequestPermissions,
                        onOpenSearch = viewModel::openSearch,
                        onCall = onInitiateCall,
                        onMessage = onSendSms,
                        onCopy = onCopyNumber,
                        onShare = onShareContact,
                        onOpenDetails = viewModel::openContactDetails,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onToggleBlock = viewModel::toggleBlocked,
                        onDeleteEntry = viewModel::deleteCallLogEntry,
                        onClearAllHistory = viewModel::clearCallLog
                    )

                    DialerTab.CONTACTS -> ContactsScreen(
                        state = state,
                        backdrop = bgBackdrop,
                        onQueryChange = viewModel::updateContactsQuery,
                        onRequestPermission = onRequestPermissions,
                        onAddContact = { onAddContact("") },
                        onCall = onInitiateCall,
                        onMessage = onSendSms,
                        onCopy = onCopyNumber,
                        onShare = onShareContact,
                        onOpenDetails = viewModel::openContactDetails,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onToggleBlock = viewModel::toggleBlocked,
                        onEditSystemContact = onEditSystemContact
                    )

                    DialerTab.KEYPAD -> KeypadScreen(
                        state = state,
                        backdrop = bgBackdrop,
                        onAppendDigit = viewModel::appendDialDigit,
                        onSetNumber = viewModel::setDialedNumber,
                        onBackspace = viewModel::backspaceDialDigit,
                        onClear = viewModel::clearDialedNumber,
                        onCall = onInitiateCall,
                        onCallVoicemail = onCallVoicemail,
                        onSpeedDial = onSpeedDial,
                        onAddContact = onAddContact
                    )

                    DialerTab.SETTINGS -> SettingsScreen(
                        state = state,
                        backdrop = bgBackdrop,
                        onRequestDefaultDialer = onRequestDefaultDialer,
                        onOpenOverlayPermission = onOpenOverlayPermission,
                        onOpenFullScreenIntentSettings = onOpenFullScreenIntentSettings,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                        onTestFloatingPopup = onTestFloatingPopup,
                        onTestHeadsUpBanner = onTestHeadsUpBanner,
                        onPreviewCallScreen = onPreviewCallScreen,
                        onPickCallBg = onPickCallBg,
                        onPickAppBg = onPickAppBg,
                        onPickPopupBg = onPickPopupBg,
                        onResetCallBg = viewModel::resetCallBg,
                        onResetAppBg = viewModel::resetAppBg,
                        onResetPopupBg = viewModel::resetPopupBg,
                        onPickRingtoneFile = onPickRingtoneFile,
                        onPickSystemRingtone = onPickSystemRingtone,
                        onPreviewRingtone = onPreviewRingtone,
                        onResetRingtone = {
                            onStopRingtonePreview()
                            viewModel.resetRingtone()
                        },
                        onSetThemeMode = viewModel::setThemeMode,
                        onSetProfileName = viewModel::setProfileName,
                        onSetSoundEnabled = viewModel::setSoundEnabled,
                        onSetVibrationEnabled = viewModel::setVibrationEnabled,
                        onSetSwipeCardsEnabled = viewModel::setSwipeCardsEnabled,
                        onSetSwipeConfirmEnabled = viewModel::setSwipeConfirmCallEnabled,
                        onSetVibrateOnConnect = viewModel::setVibrateOnConnectEnabled,
                        onSetCallBgBrightness = viewModel::setCallBgBrightness,
                        onSetSpeedDial = viewModel::setSpeedDial,
                        onSetQuickReplies = viewModel::setQuickReplies,
                        onToggleBlock = viewModel::toggleBlocked
                    )
                }
            }

            // LAYER 2A: Live Active Call Return Banner
            LiquidGlassBannerHost(
                visible = activeCall != null,
                title = activeCall?.let {
                    it.name.ifBlank { DialerFormatter.formatForDisplay(it.phone) }.ifBlank { "Active Call" }
                }.orEmpty(),
                subtitle = when {
                    activeCall?.isRinging == true -> "Incoming call • Tap to open"
                    activeCall?.isOnHold == true -> "On hold • Tap to return"
                    else -> "Active call • Tap to return"
                },
                accentColor = if (activeCall?.isOnHold == true) palette.accentAmber else palette.accentGreen,
                iconRes = R.drawable.ic_phone,
                backdrop = bgBackdrop,
                onClick = onReturnToActiveCall,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            )

            // LAYER 2B: Silky 60/120fps Floating iOS 26 Liquid Glass Tab Bar
            AnimatedVisibility(
                visible = !state.isSearchOpen && state.selectedContactDetail == null,
                enter = fadeIn(tween(180)) + slideInVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)) { it / 2 },
                exit = fadeOut(tween(130)) + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                LiquidGlassBottomNav(
                    selectedTab = state.selectedTab,
                    backdrop = bgBackdrop,
                    onSelectTab = viewModel::selectTab
                )
            }

            // LAYER 2C: Dedicated Search Overlay
            AnimatedVisibility(
                visible = state.isSearchOpen,
                enter = fadeIn(tween(180)) + slideInVertically(spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium)) { it / 10 },
                exit = fadeOut(tween(140)) + slideOutVertically { it / 10 },
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.backgroundBase.copy(alpha = 0.92f))
                ) {
                    SearchScreen(
                        state = state,
                        backdrop = bgBackdrop,
                        onQueryChange = viewModel::updateGlobalSearchQuery,
                        onClose = viewModel::closeSearch,
                        onCall = onInitiateCall,
                        onOpenDetails = viewModel::openContactDetails,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    )
                }
            }

            // LAYER 2D: Dedicated Contact Details Overlay
            AnimatedVisibility(
                visible = state.selectedContactDetail != null,
                enter = fadeIn(tween(200)) + slideInHorizontally(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)) { it / 3 },
                exit = fadeOut(tween(150)) + slideOutHorizontally { it / 3 },
                modifier = Modifier.fillMaxSize()
            ) {
                state.selectedContactDetail?.let { detail ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.backgroundBase.copy(alpha = 0.94f))
                    ) {
                        ContactDetailsScreen(
                            target = detail,
                            state = state,
                            backdrop = bgBackdrop,
                            onBack = viewModel::closeContactDetails,
                            onCall = onInitiateCall,
                            onMessage = onSendSms,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onShare = onShareContact,
                            onCopy = onCopyNumber,
                            onToggleBlock = viewModel::toggleBlocked,
                            onEditSystemContact = onEditSystemContact,
                            onAddContact = onAddContact,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                        )
                    }
                }
            }

            // Confirm Outgoing Call Dialog
            state.pendingConfirmCall?.let { target ->
                GlassDialogFrame(
                    title = "Confirm Outgoing Call",
                    onDismiss = viewModel::dismissConfirmCall
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        GlassAvatar(photoUri = target.photoUri, initial = target.initial(), size = 64.dp, fontSizeSp = 24f)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = target.displayName(),
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                        Text(
                            text = DialerFormatter.formatForDisplay(target.phone),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        Spacer(Modifier.height(18.dp))
                        SlideToAnswerTrack(
                            backdrop = bgBackdrop,
                            promptLabel = "Slide to call ››",
                            onAnswered = {
                                viewModel.dismissConfirmCall()
                                onConfirmCallNow(target.displayName(), target.phone, target.photoUri)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            PillActionButton(label = "Cancel", onClick = viewModel::dismissConfirmCall)
                        }
                    }
                }
            }

            // LAYER 3: In-window Liquid Glass Modal & Action Sheet Overlay
            AnimatedVisibility(
                visible = modalHost.isVisible && modalHost.activeContent != null,
                enter = fadeIn(tween(170)),
                exit = fadeOut(tween(140)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = if (palette.isDark) 0.48f else 0.28f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { modalHost.requestDismiss() }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedVisibility(
                        visible = modalHost.isVisible,
                        enter = scaleIn(
                            animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium),
                            initialScale = 0.90f
                        ) + fadeIn(tween(150)),
                        exit = scaleOut(tween(130), targetScale = 0.93f) + fadeOut(tween(130))
                    ) {
                        modalHost.activeContent?.invoke(bgBackdrop) {
                            modalHost.requestDismiss()
                        }
                    }
                }
            }

            // LAYER 4: Liquid Glass Toast Pill
            GlassToastHost(
                message = state.toastMessage,
                backdrop = bgBackdrop,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 90.dp)
            )
        }
    }
}
