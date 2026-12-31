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
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.my.dialer.R
import com.my.dialer.data.DialerFormatter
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
 * Root scaffold with STRICTLY CYCLE-FREE Kyant0/AndroidLiquidGlass layered backdrop graph:
 *   Layer 0: bgBackdrop       -> records ONLY AmbientLiquidBackdrop (safe for all tab chrome/keypad!)
 *   Layer 1: contentBackdrop  -> records active tab screen content (never sampled by itself!)
 *   Layer 2: floatingChrome   -> rememberCombinedBackdrop(bgBackdrop, contentBackdrop), sampled ONLY by
 *                                sibling floating overlays (BottomNav, TopBanner, Toast, ModalOverlay).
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
    val contentBackdrop = rememberLayerBackdrop()
    val floatingChromeBackdrop = rememberCombinedBackdrop(bgBackdrop, contentBackdrop)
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
            // LAYER 0: Pure animated aurora / wallpaper backdrop (recorded for ALL buttons/keypad/cards)
            AmbientLiquidBackdrop(
                customBgUri = state.appBgUri,
                isVideo = state.appBgIsVideo,
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(bgBackdrop)
            )

            // LAYER 1: Active Tab Screens (recorded separately so bottom nav & modals refract live content)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(contentBackdrop)
            ) {
                AnimatedContent(
                    targetState = state.selectedTab,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        val enter = slideInHorizontally(
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                        ) { w -> if (forward) w / 6 else -w / 6 } +
                            fadeIn(tween(220)) +
                            scaleIn(tween(240), initialScale = 0.965f)
                        val exit = slideOutHorizontally(
                            animationSpec = tween(200)
                        ) { w -> if (forward) -w / 10 else w / 10 } +
                            fadeOut(tween(150)) +
                            scaleOut(tween(180), targetScale = 0.97f)
                        enter togetherWith exit
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(top = if (activeCall != null) 66.dp else 0.dp),
                    label = "tabSwitch"
                ) { tab ->
                    when (tab) {
                        com.my.dialer.data.DialerTab.FAVORITES -> FavoritesScreen(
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

                        com.my.dialer.data.DialerTab.RECENTS -> RecentsScreen(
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

                        com.my.dialer.data.DialerTab.CONTACTS -> ContactsScreen(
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

                        com.my.dialer.data.DialerTab.KEYPAD -> KeypadScreen(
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

                        com.my.dialer.data.DialerTab.SETTINGS -> SettingsScreen(
                            state = state,
                            backdrop = bgBackdrop,
                            onRequestDefaultDialer = onRequestDefaultDialer,
                            onOpenOverlayPermission = onOpenOverlayPermission,
                            onOpenFullScreenIntentSettings = onOpenFullScreenIntentSettings,
                            onOpenNotificationSettings = onOpenNotificationSettings,
                            onTestFloatingPopup = onTestFloatingPopup,
                            onTestHeadsUpBanner = onTestHeadsUpBanner,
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
            }

            // LAYER 2A: Live Active Call Return Banner (top floating Liquid Glass pill!)
            LiquidGlassBannerHost(
                visible = activeCall != null,
                title = activeCall?.let {
                    it.name.ifBlank { DialerFormatter.formatForDisplay(it.phone) }.ifBlank { "Active Call" }
                }.orEmpty(),
                subtitle = when {
                    activeCall?.isRinging == true -> "Incoming call · Tap to open"
                    activeCall?.isOnHold == true -> "On hold · Tap to return"
                    else -> "Active call · Tap to return"
                },
                accentColor = if (activeCall?.isOnHold == true) palette.accentAmber else palette.accentGreen,
                iconRes = R.drawable.ic_phone,
                backdrop = floatingChromeBackdrop,
                onClick = onReturnToActiveCall,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            )

            // LAYER 2B: Floating iOS-26 Liquid Glass Bottom Tabs (Kyant0/AndroidLiquidGlass!)
            AnimatedVisibility(
                visible = !state.isSearchOpen && state.selectedContactDetail == null,
                enter = fadeIn(tween(200)) + slideInVertically(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) { it / 2 },
                exit = fadeOut(tween(140)) + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                LiquidGlassBottomNav(
                    selectedTab = state.selectedTab,
                    backdrop = floatingChromeBackdrop,
                    onSelectTab = viewModel::selectTab
                )
            }

            // LAYER 2C: Dedicated Search Overlay (samples bgBackdrop cleanly — zero extra VideoView)
            AnimatedVisibility(
                visible = state.isSearchOpen,
                enter = fadeIn(tween(200)) + slideInVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) { it / 8 },
                exit = fadeOut(tween(160)) + slideOutVertically { it / 8 },
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.backgroundBase.copy(alpha = 0.88f))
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
                enter = fadeIn(tween(220)) + slideInHorizontally(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) { it / 3 },
                exit = fadeOut(tween(170)) + slideOutHorizontally { it / 3 },
                modifier = Modifier.fillMaxSize()
            ) {
                state.selectedContactDetail?.let { detail ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.backgroundBase.copy(alpha = 0.90f))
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

            // Confirm Outgoing Call Dialog (rendered via in-window Liquid Glass modal overlay!)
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
                            promptLabel = "Slide to call",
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

            // LAYER 3: In-window Liquid Glass Modal & Action Sheet Overlay (real live blur & lens refraction!)
            AnimatedVisibility(
                visible = modalHost.isVisible && modalHost.activeContent != null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = if (palette.isDark) 0.45f else 0.25f))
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
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                            initialScale = 0.88f
                        ) + fadeIn(tween(160)),
                        exit = scaleOut(tween(140), targetScale = 0.92f) + fadeOut(tween(140))
                    ) {
                        modalHost.activeContent?.invoke(floatingChromeBackdrop) {
                            modalHost.requestDismiss()
                        }
                    }
                }
            }

            // LAYER 4: Liquid Glass Toast Pill
            GlassToastHost(
                message = state.toastMessage,
                backdrop = floatingChromeBackdrop,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 90.dp)
            )
        }
    }
}
