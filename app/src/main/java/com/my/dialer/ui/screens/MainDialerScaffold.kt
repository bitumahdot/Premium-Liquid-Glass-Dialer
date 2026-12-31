package com.my.dialer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.my.dialer.data.ContactDetailTarget
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.DialerTab
import com.my.dialer.data.ThemeMode
import com.my.dialer.ui.components.AmbientLiquidBackdrop
import com.my.dialer.ui.components.GlassAvatar
import com.my.dialer.ui.components.GlassDialogFrame
import com.my.dialer.ui.components.GlassToastHost
import com.my.dialer.ui.components.LiquidGlassBottomNav
import com.my.dialer.ui.components.PillActionButton
import com.my.dialer.ui.theme.LocalDialerGlass
import com.my.dialer.ui.viewmodel.DialerUiState
import com.my.dialer.ui.viewmodel.DialerViewModel
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun MainDialerScaffold(
    state: DialerUiState,
    viewModel: DialerViewModel,
    onRequestPermissions: () -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenUsageAccess: () -> Unit,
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
    val hazeState = rememberHazeState()
    val palette = LocalDialerGlass.current

    BackHandler(enabled = state.isSearchOpen || state.selectedContactDetail != null) {
        when {
            state.selectedContactDetail != null -> viewModel.closeContactDetails()
            state.isSearchOpen -> viewModel.closeSearch()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Content layer marked as hazeSource so floating nav bar, search pill, keypad keys, and toasts blur/refract it in real time!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState, zIndex = 0f)
        ) {
            AmbientLiquidBackdrop(
                customBgUri = state.appBgUri,
                isVideo = state.appBgIsVideo
            )

            AnimatedContent(
                targetState = state.selectedTab,
                transitionSpec = {
                    (fadeIn(tween(200)) + scaleIn(tween(220), initialScale = 0.985f)) togetherWith
                        fadeOut(tween(150))
                },
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                label = "tabSwitch"
            ) { tab ->
                when (tab) {
                    DialerTab.FAVORITES -> FavoritesScreen(
                        state = state,
                        hazeState = hazeState,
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
                        hazeState = hazeState,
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
                        hazeState = hazeState,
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
                        hazeState = hazeState,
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
                        hazeState = hazeState,
                        onRequestDefaultDialer = onRequestDefaultDialer,
                        onOpenOverlayPermission = onOpenOverlayPermission,
                        onOpenUsageAccess = onOpenUsageAccess,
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

        // Floating Liquid Glass Bottom Navigation Bar
        AnimatedVisibility(
            visible = !state.isSearchOpen && state.selectedContactDetail == null,
            enter = fadeIn(tween(180)) + slideInVertically { it / 2 },
            exit = fadeOut(tween(140)) + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        ) {
            LiquidGlassBottomNav(
                selectedTab = state.selectedTab,
                hazeState = hazeState,
                onSelectTab = viewModel::selectTab
            )
        }

        // Dedicated Search Overlay
        AnimatedVisibility(
            visible = state.isSearchOpen,
            enter = fadeIn(tween(180)) + slideInVertically { it / 8 },
            exit = fadeOut(tween(150)) + slideOutVertically { it / 8 },
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AmbientLiquidBackdrop(customBgUri = state.appBgUri, isVideo = false)
                SearchScreen(
                    state = state,
                    hazeState = hazeState,
                    onQueryChange = viewModel::updateGlobalSearchQuery,
                    onClose = viewModel::closeSearch,
                    onCall = onInitiateCall,
                    onOpenDetails = viewModel::openContactDetails,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                )
            }
        }

        // Dedicated Contact Details Overlay
        AnimatedVisibility(
            visible = state.selectedContactDetail != null,
            enter = fadeIn(tween(200)) + slideInHorizontally { it / 4 },
            exit = fadeOut(tween(160)) + slideOutHorizontally { it / 4 },
            modifier = Modifier.fillMaxSize()
        ) {
            state.selectedContactDetail?.let { detail ->
                Box(modifier = Modifier.fillMaxSize()) {
                    AmbientLiquidBackdrop(customBgUri = state.appBgUri, isVideo = false)
                    ContactDetailsScreen(
                        target = detail,
                        state = state,
                        hazeState = hazeState,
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

        // Confirm Outgoing Call Dialog (fixes bug C-06 where outgoing confirmation opened incoming UI)
        state.pendingConfirmCall?.let { target ->
            GlassDialogFrame(
                title = "Confirm Outgoing Call",
                hazeState = hazeState,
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
                        hazeState = hazeState,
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

        // Glass Toast Host
        GlassToastHost(
            message = state.toastMessage,
            hazeState = hazeState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 88.dp)
        )
    }
}
