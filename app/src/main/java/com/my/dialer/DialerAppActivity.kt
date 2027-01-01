package com.my.dialer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.my.dialer.data.ContactDetailTarget
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.DialerPreferences
import com.my.dialer.data.DialerTab
import com.my.dialer.data.ThemeMode
import com.my.dialer.telecom.CallNotificationManager
import com.my.dialer.telecom.CallPlacementResult
import com.my.dialer.telecom.CustomRingtonePlayer
import com.my.dialer.telecom.DialerInCallService
import com.my.dialer.telecom.FloatingCallPopupManager
import com.my.dialer.telecom.TelecomHelper
import com.my.dialer.ui.screens.MainDialerScaffold
import com.my.dialer.ui.theme.PremiumDialerTheme
import com.my.dialer.ui.viewmodel.DialerViewModel

class DialerAppActivity : ComponentActivity() {
    private val viewModel: DialerViewModel by viewModels()

    private var pendingCallNumber: String? = null
    private var requestedEssentialOnce = false

    private val essentialPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshData()
    }

    private val callPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val num = pendingCallNumber
        pendingCallNumber = null
        if (granted && !num.isNullOrBlank()) {
            executeCall(num)
        } else if (!granted) {
            viewModel.showToast("Phone permission is needed to place calls directly")
        }
    }

    private val defaultDialerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.syncPreferencesAndStatus()
        if (TelecomHelper.isDefaultDialer(this)) {
            viewModel.showToast("Set as Default Phone App")
        }
    }

    private val pickCallBgLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> handleMediaPicked(uri, MediaTarget.CALL_BG) }

    private val pickAppBgLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> handleMediaPicked(uri, MediaTarget.APP_BG) }

    private val pickPopupBgLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> handleMediaPicked(uri, MediaTarget.POPUP_BG) }

    private val pickRingtoneFileLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val title = resolveAudioDisplayName(uri)
            DialerPreferences.setCustomRingtone(this, uri.toString(), title)
            viewModel.syncPreferencesAndStatus()
            viewModel.showToast("Ringtone set: $title")
        }
    }

    private val pickSystemRingtoneLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val pickedUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (pickedUri != null) {
                val title = resolveAudioDisplayName(pickedUri)
                DialerPreferences.setCustomRingtone(this, pickedUri.toString(), title)
                viewModel.syncPreferencesAndStatus()
                viewModel.showToast("Ringtone set: $title")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        DialerPreferences.ensureInitialized(this)
        DialerPreferences.applySavedTheme(this)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, R.anim.app_open_enter, 0)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(R.anim.app_open_enter, 0)
            }
        }

        handleIncomingIntent(intent)
        requestedEssentialOnce = savedInstanceState?.getBoolean("requested_essential_once", false) ?: false
        if (!requestedEssentialOnce) {
            requestedEssentialOnce = true
            requestEssentialPermissions()
        }

        val rootFrame = android.widget.FrameLayout(this)
        val backdropHost = com.my.dialer.ui.components.liquid.QweaBackdropHostView(this)
        val composeView = androidx.compose.ui.platform.ComposeView(this).apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            setContent {
                val state by viewModel.uiState.collectAsState()
                val isDark = when (state.themeMode) {
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                }
                var backdropVersion by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }

                LaunchedEffect(isDark) {
                    enableEdgeToEdge(
                        statusBarStyle = if (isDark) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                        },
                        navigationBarStyle = if (isDark) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                        }
                    )
                }

                PremiumDialerTheme(themeMode = state.themeMode) {
                    val palette = com.my.dialer.ui.theme.LocalDialerGlass.current
                    LaunchedEffect(palette.isDark, state.appBgUri, state.appBgIsVideo) {
                        val changed = backdropHost.applyState(palette, state.appBgUri, state.appBgIsVideo)
                        if (changed) backdropVersion++
                    }
                    val qweaBackdrop = androidx.compose.runtime.remember(backdropHost, state.appBgIsVideo, backdropVersion) {
                        com.my.dialer.ui.components.liquid.QweaBackdrop(
                            sourceView = backdropHost,
                            isVideo = state.appBgIsVideo,
                            version = backdropVersion
                        )
                    }
                    MainDialerScaffold(
                        state = state,
                        viewModel = viewModel,
                        qweaBackdrop = qweaBackdrop,
                        onRequestPermissions = ::requestEssentialPermissions,
                        onRequestDefaultDialer = ::requestDefaultDialer,
                        onOpenOverlayPermission = ::openOverlaySettings,
                        onOpenFullScreenIntentSettings = ::openFullScreenIntentSettings,
                        onOpenNotificationSettings = ::openNotificationSettings,
                        onTestFloatingPopup = ::previewFloatingPopup,
                        onTestHeadsUpBanner = ::previewHeadsUpBanner,
                        onPreviewCallScreen = ::previewCallScreen,
                        onReturnToActiveCall = ::returnToActiveCall,
                        onInitiateCall = { name, phone, photoUri -> initiateCall(name, phone, photoUri) },
                        onConfirmCallNow = { _, phone, _ -> executeCall(phone) },
                        onCallVoicemail = ::callVoicemail,
                        onSpeedDial = ::dialSpeedSlot,
                        onSendSms = { phone -> TelecomHelper.sendSms(this@DialerAppActivity, phone) },
                        onShareContact = { name, phone -> TelecomHelper.shareContact(this@DialerAppActivity, name, phone) },
                        onCopyNumber = { phone ->
                            TelecomHelper.copyToClipboard(this@DialerAppActivity, "phone", phone)
                            viewModel.showToast("Number copied")
                        },
                        onAddContact = { phone -> TelecomHelper.insertContact(this@DialerAppActivity, phone) },
                        onEditSystemContact = { id -> TelecomHelper.viewOrEditSystemContact(this@DialerAppActivity, id) },
                        onPickCallBg = { launchSafely { pickCallBgLauncher.launch(arrayOf("image/*", "video/*")) } },
                        onPickAppBg = { launchSafely { pickAppBgLauncher.launch(arrayOf("image/*", "video/*")) } },
                        onPickPopupBg = { launchSafely { pickPopupBgLauncher.launch(arrayOf("image/*")) } },
                        onPickRingtoneFile = {
                            CustomRingtonePlayer.stop()
                            launchSafely { pickRingtoneFileLauncher.launch(arrayOf("audio/*")) }
                        },
                        onPickSystemRingtone = ::openSystemRingtonePicker,
                        onPreviewRingtone = ::previewCurrentRingtone,
                        onStopRingtonePreview = { CustomRingtonePlayer.stop() }
                    )
                }
            }
        }
        val match = android.widget.FrameLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.MATCH_PARENT
        )
        rootFrame.addView(backdropHost, match)
        rootFrame.addView(
            composeView,
            android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        qweaBackdropHost = backdropHost
        setContentView(rootFrame)
    }

    private var qweaBackdropHost: com.my.dialer.ui.components.liquid.QweaBackdropHostView? = null

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        qweaBackdropHost?.onResume()
        viewModel.refreshData()
    }

    override fun onPause() {
        qweaBackdropHost?.onPause()
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("requested_essential_once", requestedEssentialOnce)
    }

    override fun onDestroy() {
        qweaBackdropHost?.onDestroy()
        qweaBackdropHost = null
        CustomRingtonePlayer.stop()
        super.onDestroy()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "tel") {
            val num = DialerFormatter.normalizeNumber(data.schemeSpecificPart.orEmpty())
            if (num.isNotEmpty()) {
                viewModel.setDialedNumber(num)
                viewModel.selectTab(DialerTab.KEYPAD)
            }
        }
    }

    /**
     * Requests only core calling/contacts/call-log permissions upfront.
     * RECORD_AUDIO is requested just-in-time when the user taps Record during a call.
     */
    private fun requestEssentialPermissions() {
        val required = mutableListOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.ANSWER_PHONE_CALLS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            required.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = required.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) {
            essentialPermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    private fun requestDefaultDialer() {
        if (TelecomHelper.isDefaultDialer(this)) {
            viewModel.showToast("Already set as Default Phone App")
            return
        }
        val intent = TelecomHelper.createDefaultDialerIntent(this)
        if (intent != null) {
            runCatching { defaultDialerLauncher.launch(intent) }
                .onFailure { viewModel.showToast("Open Settings > Default apps > Phone app") }
        } else {
            viewModel.showToast("Open Settings > Default apps > Phone app")
        }
    }

    private fun initiateCall(name: String, phone: String, photoUri: String?) {
        val normalized = DialerFormatter.normalizeNumber(phone)
        if (!DialerFormatter.isValidDialableNumber(normalized)) {
            viewModel.showToast("Enter a valid phone number")
            return
        }
        if (DialerPreferences.isSwipeConfirmCallEnabled(this) || DialerPreferences.isBlocked(this, normalized)) {
            viewModel.requestConfirmCall(ContactDetailTarget(name, normalized, photoUri))
            return
        }
        executeCall(normalized)
    }

    private fun executeCall(rawNumber: String) {
        when (TelecomHelper.placeCall(this, rawNumber)) {
            CallPlacementResult.PLACED -> Unit
            CallPlacementResult.NEEDS_PERMISSION -> {
                pendingCallNumber = rawNumber
                callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
            }
            CallPlacementResult.INVALID_NUMBER -> viewModel.showToast("Enter a valid phone number")
            CallPlacementResult.FAILED -> TelecomHelper.openDialerIntent(this, rawNumber)
        }
    }

    private fun callVoicemail() {
        when (TelecomHelper.callVoicemail(this)) {
            CallPlacementResult.PLACED -> Unit
            CallPlacementResult.NEEDS_PERMISSION -> callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
            else -> viewModel.showToast("No voicemail number configured")
        }
    }

    private fun dialSpeedSlot(digit: String) {
        val assigned = DialerPreferences.getSpeedDial(this, digit)
        if (assigned.isNotBlank()) {
            initiateCall("", assigned, null)
        } else {
            viewModel.showToast("No speed dial assigned for $digit")
        }
    }

    private fun openOverlaySettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }.onFailure { viewModel.showToast("Unable to open overlay settings") }
    }

    private fun openFullScreenIntentSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:$packageName")
                    )
                )
            }.onFailure { openNotificationSettings() }
        } else {
            openNotificationSettings()
        }
    }

    private fun openNotificationSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
            startActivity(intent)
        }.onFailure {
            runCatching {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
        }
    }

    private fun previewFloatingPopup() {
        if (!FloatingCallPopupManager.canShowOverlay(this)) {
            viewModel.showToast("Allow 'Display over other apps' first")
            openOverlaySettings()
            return
        }
        val ok = FloatingCallPopupManager.showPreview(this, viewModel.uiState.value.profileName.ifBlank { "Liquid Glass Call" })
        viewModel.showToast(if (ok) "Floating call popup preview shown" else "Unable to show popup overlay")
    }

    private fun previewHeadsUpBanner() {
        if (!CallNotificationManager.canPostNotifications(this)) {
            viewModel.showToast("Allow Notifications first to see call banners")
            openNotificationSettings()
            return
        }
        val ok = CallNotificationManager.showPreviewBanner(this, viewModel.uiState.value.profileName.ifBlank { "Liquid Glass Call" })
        viewModel.showToast(if (ok) "Heads-up banner posted (check top edge)" else "Unable to post banner notification")
    }

    override fun finish() {
        super.finish()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, R.anim.app_close_exit)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(0, R.anim.app_close_exit)
            }
        }
    }

    private fun previewCallScreen() {
        runCatching {
            startActivity(
                Intent(this, IncomingCallActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra(IncomingCallActivity.EXTRA_NAME, "Aarav Sharma")
                    putExtra(IncomingCallActivity.EXTRA_PHONE, "+91 98765 43210")
                    putExtra(IncomingCallActivity.EXTRA_MODE, IncomingCallActivity.MODE_INCOMING)
                    putExtra(IncomingCallActivity.EXTRA_FROM_TELECOM, false)
                    putExtra(IncomingCallActivity.EXTRA_FROM_POPUP, false)
                    putExtra(IncomingCallActivity.EXTRA_PREVIEW_MODE, true)
                }
            )
        }
    }

    private fun returnToActiveCall() {
        val snap = DialerInCallService.activeCall.value ?: return
        runCatching {
            startActivity(
                Intent(this, IncomingCallActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra(IncomingCallActivity.EXTRA_NAME, snap.name)
                    putExtra(IncomingCallActivity.EXTRA_PHONE, snap.phone)
                    putExtra(IncomingCallActivity.EXTRA_PHOTO_URI, snap.photoUri)
                    putExtra(IncomingCallActivity.EXTRA_MODE, if (snap.isIncoming && !snap.isActive) IncomingCallActivity.MODE_INCOMING else IncomingCallActivity.MODE_OUTGOING)
                    putExtra(IncomingCallActivity.EXTRA_FROM_TELECOM, true)
                }
            )
        }
    }

    private fun openSystemRingtonePicker() {
        CustomRingtonePlayer.stop()
        val existing = DialerPreferences.getCustomRingtoneUri(this)?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Custom Ringtone")
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existing)
        }
        launchSafely { pickSystemRingtoneLauncher.launch(intent) }
    }

    private fun previewCurrentRingtone() {
        if (CustomRingtonePlayer.isPlaying) {
            CustomRingtonePlayer.stop()
            viewModel.showToast("Ringtone preview stopped")
            return
        }
        val uri = DialerPreferences.getCustomRingtoneUri(this)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)?.toString()
        if (!uri.isNullOrBlank()) {
            val ok = CustomRingtonePlayer.preview(this, uri)
            viewModel.showToast(if (ok) "Playing: ${DialerPreferences.getCustomRingtoneName(this)}" else "Unable to play ringtone")
        }
    }

    private fun handleMediaPicked(uri: Uri?, target: MediaTarget) {
        if (uri == null) return
        runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val mime = contentResolver.getType(uri).orEmpty().lowercase()
        val isVideo = mime.startsWith("video/") ||
            uri.toString().lowercase().let { it.endsWith(".mp4") || it.endsWith(".mkv") || it.endsWith(".webm") }
        when (target) {
            MediaTarget.CALL_BG -> {
                DialerPreferences.setCallBg(this, uri.toString(), isVideo)
                viewModel.showToast(if (isVideo) "Call video wallpaper set" else "Call wallpaper set")
            }
            MediaTarget.APP_BG -> {
                DialerPreferences.setAppBg(this, uri.toString(), isVideo)
                viewModel.showToast(if (isVideo) "App video wallpaper set" else "App wallpaper set")
            }
            MediaTarget.POPUP_BG -> {
                DialerPreferences.setPopupBg(this, uri.toString())
                DialerInCallService.refreshNotificationFromUi(this)
                viewModel.showToast("Popup background updated")
            }
        }
        viewModel.syncPreferencesAndStatus()
    }

    private fun resolveAudioDisplayName(uri: Uri): String {
        runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val name = c.getString(0)?.trim()
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        runCatching {
            val title = RingtoneManager.getRingtone(this, uri)?.getTitle(this)?.trim()
            if (!title.isNullOrBlank()) return title
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "Custom Ringtone"
    }

    private fun launchSafely(block: () -> Unit) {
        runCatching(block).onFailure { viewModel.showToast("Picker unavailable on this device") }
    }

    private enum class MediaTarget { CALL_BG, APP_BG, POPUP_BG }
}
