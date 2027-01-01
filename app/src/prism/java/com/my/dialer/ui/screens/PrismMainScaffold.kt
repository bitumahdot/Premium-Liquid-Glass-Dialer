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
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.DialerTab
import com.my.dialer.telecom.DialerInCallService
import com.my.dialer.ui.components.LocalPrismModalHost
import com.my.dialer.ui.components.PrismAuroraBackdrop
import com.my.dialer.ui.components.PrismAvatar
import com.my.dialer.ui.components.PrismBannerHost
import com.my.dialer.ui.components.PrismBottomNav
import com.my.dialer.ui.components.PrismDialogFrame
import com.my.dialer.ui.components.PrismModalHost
import com.my.dialer.ui.components.PrismPillButton
import com.my.dialer.ui.components.PrismToastHost
import com.my.dialer.ui.theme.LocalPrismPalette
import com.my.dialer.ui.viewmodel.DialerUiState
import com.my.dialer.ui.viewmodel.DialerViewModel
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import kotlinx.coroutines.delay

@Composable
fun PrismMainScaffold(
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
    onPickCallBg: () -> Unit,
    onPickAppBg: () -> Unit,
    onPickPopupBg: () -> Unit,
    onPickRingtoneFile: () -> Unit,
    onPickSystemRingtone: () -> Unit,
    onPreviewRingtone: () -> Unit,
    onStopRingtonePreview: () -> Unit
) {
    val bgBackdrop = rememberPrismalGlassLayer()
    val modalHost = remember { PrismModalHost() }
    val palette = LocalPrismPalette.current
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
            delay(220L)
            modalHost.clearIfHidden()
        }
    }

    CompositionLocalProvider(LocalPrismModalHost provides modalHost) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Static GPU-cached Obsidian-Aurora / Porcelain-Quartz prism backdrop
            PrismAuroraBackdrop(
                customBgUri = state.appBgUri,
                isVideo = state.appBgIsVideo,
                modifier = Modifier.fillMaxSize().prismalGlassLayer(bgBackdrop)
            )

            AnimatedContent(
                targetState = state.selectedTab,
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    val enterX: (Int) -> Int = { if (forward) it / 8 else -it / 8 }
                    val exitX: (Int) -> Int = { if (forward) -it / 10 else it / 10 }
                    (fadeIn(tween(185)) + slideInHorizontally(spring(dampingRatio = 0.84f, stiffness = 460f), enterX) +
                        scaleIn(tween(200), initialScale = 0.965f)) togetherWith
                        (fadeOut(tween(120)) + slideOutHorizontally(tween(160), exitX))
                },
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = if (activeCall != null) 66.dp else 0.dp),
                label = "prismTabSwitch"
            ) { tab ->
                when (tab) {
                    DialerTab.FAVORITES -> PrismFavoritesScreen(
                        state, bgBackdrop, onInitiateCall, onSendSms,
                        { n, p, ph, cid -> viewModel.openContactDetails(com.my.dialer.data.ContactDetailTarget(n, p, ph, cid)) },
                        { n, p, ph, cid -> viewModel.addFavorite(com.my.dialer.data.ContactItem(cid.orEmpty(), n, p, ph)) },
                        viewModel::removeFavorite, viewModel::openSearch
                    )
                    DialerTab.RECENTS -> PrismRecentsScreen(
                        state, bgBackdrop, viewModel::setRecentsFilter, onRequestPermissions, viewModel::openSearch,
                        onInitiateCall,
                        { n, p, ph, cid -> viewModel.openContactDetails(com.my.dialer.data.ContactDetailTarget(n, p, ph, cid)) },
                        viewModel::clearCallLog
                    )
                    DialerTab.CONTACTS -> PrismContactsScreen(
                        state, bgBackdrop, viewModel::updateContactsQuery, onRequestPermissions, { onAddContact("") },
                        onInitiateCall,
                        { n, p, ph, cid -> viewModel.openContactDetails(com.my.dialer.data.ContactDetailTarget(n, p, ph, cid)) },
                        { n, p, ph, _ -> viewModel.toggleFavorite(n, p, ph) }
                    )
                    DialerTab.KEYPAD -> PrismKeypadScreen(
                        state, bgBackdrop, viewModel::appendDialDigit, viewModel::setDialedNumber, viewModel::backspaceDialDigit,
                        viewModel::clearDialedNumber, onInitiateCall, onCallVoicemail, onSpeedDial, onAddContact
                    )
                    DialerTab.SETTINGS -> PrismSettingsScreen(
                        state, bgBackdrop, onRequestDefaultDialer, onOpenOverlayPermission, onOpenFullScreenIntentSettings,
                        onOpenNotificationSettings, onTestFloatingPopup, onTestHeadsUpBanner, onPreviewCallScreen,
                        onPickCallBg, onPickAppBg, onPickPopupBg, viewModel::resetCallBg, viewModel::resetAppBg, viewModel::resetPopupBg,
                        onPickRingtoneFile, onPickSystemRingtone, onPreviewRingtone, { onStopRingtonePreview(); viewModel.resetRingtone() },
                        viewModel::setThemeMode, viewModel::setSoundEnabled, viewModel::setVibrationEnabled,
                        viewModel::setSwipeCardsEnabled, viewModel::setSwipeConfirmCallEnabled,
                        viewModel::setVibrateOnConnectEnabled, viewModel::setCallBgBrightness
                    )
                }
            }

            PrismBannerHost(
                visible = activeCall != null,
                title = activeCall?.let { it.name.ifBlank { DialerFormatter.formatForDisplay(it.phone) }.ifBlank { "Active Call" } }.orEmpty(),
                subtitle = when {
                    activeCall?.isRinging == true -> "Incoming call • Tap to open"
                    activeCall?.isOnHold == true -> "On hold • Tap to return"
                    else -> "Active call • Tap to return"
                },
                accentColor = if (activeCall?.isOnHold == true) palette.accentAmber else palette.accentGreen,
                backdrop = bgBackdrop,
                onClick = onReturnToActiveCall,
                modifier = Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing)
            )

            AnimatedVisibility(
                visible = !state.isSearchOpen && state.selectedContactDetail == null,
                enter = fadeIn(tween(180)) + slideInVertically(spring(dampingRatio = 0.78f)) { it / 2 },
                exit = fadeOut(tween(130)) + slideOutVertically { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
            ) {
                PrismBottomNav(state.selectedTab, bgBackdrop, viewModel::selectTab)
            }

            AnimatedVisibility(
                visible = state.isSearchOpen,
                enter = fadeIn(tween(180)) + slideInVertically { it / 10 },
                exit = fadeOut(tween(130)) + slideOutVertically { it / 10 },
                modifier = Modifier.fillMaxSize()
            ) {
                Box(Modifier.fillMaxSize().background(palette.base.copy(alpha = 0.94f))) {
                    PrismSearchScreen(
                        state, bgBackdrop, viewModel::updateGlobalSearchQuery, viewModel::closeSearch,
                        onInitiateCall,
                        { n, p, ph, cid -> viewModel.openContactDetails(com.my.dialer.data.ContactDetailTarget(n, p, ph, cid)) },
                        Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    )
                }
            }

            AnimatedVisibility(
                visible = state.selectedContactDetail != null,
                enter = fadeIn(tween(190)) + slideInHorizontally { it / 3 },
                exit = fadeOut(tween(140)) + slideOutHorizontally { it / 3 },
                modifier = Modifier.fillMaxSize()
            ) {
                state.selectedContactDetail?.let { detail ->
                    Box(Modifier.fillMaxSize().background(palette.base.copy(alpha = 0.95f))) {
                        PrismContactDetailsScreen(
                            detail, state, bgBackdrop, viewModel::closeContactDetails, onInitiateCall, onSendSms,
                            { n, p, ph, _ -> viewModel.toggleFavorite(n, p, ph) },
                            onShareContact, onCopyNumber, viewModel::toggleBlocked,
                            Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                        )
                    }
                }
            }

            state.pendingConfirmCall?.let { target ->
                PrismDialogFrame(title = "Confirm Outgoing Call", onDismiss = viewModel::dismissConfirmCall) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        PrismAvatar(target.photoUri, target.initial(), size = 64.dp, fontSizeSp = 24f, showPrismRing = true)
                        Spacer(Modifier.height(10.dp))
                        Text(target.displayName(), style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        Text(DialerFormatter.formatForDisplay(target.phone), style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        Spacer(Modifier.height(16.dp))
                        PrismSlideToAnswerTrack(
                            backdrop = bgBackdrop,
                            promptLabel = "Slide to call",
                            onAnswered = {
                                viewModel.dismissConfirmCall()
                                onConfirmCallNow(target.displayName(), target.phone, target.photoUri)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            PrismPillButton("Cancel", onClick = viewModel::dismissConfirmCall)
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = modalHost.isVisible && modalHost.activeContent != null,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(130)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    Modifier.fillMaxSize()
                        .background(Color.Black.copy(alpha = if (palette.isDark) 0.56f else 0.30f))
                        .clickable(remember { MutableInteractionSource() }, indication = null) { modalHost.requestDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedVisibility(
                        visible = modalHost.isVisible,
                        enter = scaleIn(spring(dampingRatio = 0.74f), initialScale = 0.90f) + fadeIn(tween(150)),
                        exit = scaleOut(tween(120), targetScale = 0.93f) + fadeOut(tween(120))
                    ) {
                        modalHost.activeContent?.invoke(bgBackdrop) { modalHost.requestDismiss() }
                    }
                }
            }

            PrismToastHost(
                message = state.toastMessage,
                backdrop = bgBackdrop,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 92.dp)
            )
        }
    }
}
