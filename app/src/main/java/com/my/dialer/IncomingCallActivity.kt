package com.my.dialer

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.my.dialer.data.DialerPreferences
import com.my.dialer.telecom.CallNotificationManager
import com.my.dialer.telecom.CallPresentationCoordinator
import com.my.dialer.telecom.CallRecorder
import com.my.dialer.telecom.CallReminderScheduler
import com.my.dialer.telecom.CallUiState
import com.my.dialer.telecom.CustomRingtonePlayer
import com.my.dialer.telecom.DialerInCallService
import com.my.dialer.telecom.FloatingCallPopupManager
import com.my.dialer.telecom.TelecomHelper
import com.my.dialer.ui.screens.CallScreen
import com.my.dialer.ui.screens.CallScreenMode
import com.my.dialer.ui.screens.CallScreenUiModel
import com.my.dialer.ui.theme.PremiumDialerTheme

class IncomingCallActivity : ComponentActivity() {
    private val recorder = CallRecorder()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var extraName by mutableStateOf("")
    private var extraPhone by mutableStateOf("")
    private var extraPhotoUri by mutableStateOf<String?>(null)
    private var extraMode by mutableStateOf(MODE_INCOMING)
    private var fromTelecom = false
    private var isFromPopup by mutableStateOf(false)
    private var isCollapsingToPopup by mutableStateOf(false)
    private var isPreviewCall by mutableStateOf(false)
    private var previewActiveMode by mutableStateOf(false)
    private var popupStartRect by mutableStateOf<RectF?>(null)
    private var transitionToken: Long = 0L
    private var skipFinishTransition = false

    private var isSilenced by mutableStateOf(false)
    private var isRecording by mutableStateOf(false)
    private var toastMessage by mutableStateOf<String?>(null)

    private val recordAudioLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCallRecording()
        else showToast("Microphone permission required to record")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }

        readExtras(intent)
        if (isFromPopup) {
            applyOpenTransition(0, 0)
        } else {
            applyOpenTransition(R.anim.call_open_enter, 0)
            if (CallPresentationCoordinator.state != CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
                FloatingCallPopupManager.dismissImmediate()
            }
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            val snapshot by DialerInCallService.activeCall.collectAsState()
            val liveSnap = snapshot
            var sawLiveCall by remember { mutableStateOf(false) }

            LaunchedEffect(liveSnap) {
                if (liveSnap != null) {
                    sawLiveCall = true
                } else if (sawLiveCall && !isFinishing && !isPreviewCall) {
                    stopRecordingQuietly()
                    finish()
                }
            }

            BackHandler {
                triggerCollapseOrFinish()
            }

            val mode = when {
                isPreviewCall && previewActiveMode -> CallScreenMode.ACTIVE
                liveSnap != null && liveSnap.isActive -> CallScreenMode.ACTIVE
                liveSnap != null && liveSnap.isRinging -> CallScreenMode.INCOMING
                liveSnap != null && !liveSnap.isIncoming -> CallScreenMode.OUTGOING
                extraMode == MODE_OUTGOING -> CallScreenMode.OUTGOING
                else -> CallScreenMode.INCOMING
            }

            val model = CallScreenUiModel(
                mode = mode,
                name = liveSnap?.name?.ifBlank { extraName } ?: extraName,
                phone = liveSnap?.phone?.ifBlank { extraPhone } ?: extraPhone,
                photoUri = liveSnap?.photoUri ?: extraPhotoUri,
                callStartMs = liveSnap?.callStartMs ?: if (isPreviewCall && previewActiveMode) System.currentTimeMillis() else 0L,
                speakerOn = liveSnap?.speakerOn ?: false,
                bluetoothOn = liveSnap?.bluetoothOn ?: false,
                bluetoothAvailable = liveSnap?.bluetoothAvailable ?: false,
                mutedOn = liveSnap?.mutedOn ?: false,
                onHold = liveSnap?.isOnHold ?: false,
                isSilenced = isSilenced,
                isRecording = isRecording,
                videoCapable = liveSnap?.videoCapable ?: false,
                quickReplies = DialerPreferences.getQuickReplies(this),
                customBgUri = DialerPreferences.getCallBgUri(this),
                customBgIsVideo = DialerPreferences.isCallBgVideo(this),
                bgBrightnessPct = DialerPreferences.getCallBgBrightness(this),
                toastMessage = toastMessage,
                isFromPopup = isFromPopup,
                popupStartRect = popupStartRect,
                isCollapsingToPopup = isCollapsingToPopup
            )

            PremiumDialerTheme(forceDark = true) {
                CallScreen(
                    model = model,
                    onAnswer = {
                        if (isPreviewCall) {
                            previewActiveMode = true
                            showToast("Preview: Active Call UI")
                        } else if (fromTelecom || DialerInCallService.hasActiveLiveCall()) {
                            DialerInCallService.answerCall()
                            if (DialerPreferences.isVibrateOnConnectEnabled(this)) {
                                TelecomHelper.vibrateShort(this, 32L)
                            }
                        } else if (model.phone.isNotBlank()) {
                            TelecomHelper.placeCall(this, model.phone)
                            finish()
                        }
                    },
                    onDeclineOrEnd = {
                        stopRecordingQuietly()
                        if (!isPreviewCall) {
                            DialerInCallService.disconnectCallFromUi("fullscreen_end")
                        }
                        finish()
                    },
                    onSilence = {
                        isSilenced = !isSilenced
                        if (isSilenced) {
                            CustomRingtonePlayer.stop()
                            showToast("Ringtone silenced")
                        }
                    },
                    onRemind = {
                        val scheduled = CallReminderScheduler.scheduleReminder(
                            this,
                            model.displayName(),
                            model.phone,
                            delayMinutes = 60
                        )
                        showToast(if (scheduled) "Reminder set for 1 hour" else "Unable to schedule reminder")
                    },
                    onSendQuickReply = { reply ->
                        if (isPreviewCall) {
                            showToast("Preview reply: $reply")
                            finish()
                        } else {
                            val rejectedViaTelecom = DialerInCallService.rejectWithMessage(reply)
                            if (!rejectedViaTelecom) {
                                TelecomHelper.sendSms(this, model.phone, reply)
                                DialerInCallService.disconnectCallFromUi("quick_reply")
                            }
                            finish()
                        }
                    },
                    onToggleSpeaker = {
                        if (isPreviewCall) showToast("Speaker toggled") else DialerInCallService.setSpeakerEnabled(!model.speakerOn)
                    },
                    onToggleMute = {
                        if (isPreviewCall) showToast("Mute toggled") else DialerInCallService.setMutedEnabled(!model.mutedOn)
                    },
                    onToggleBluetooth = {
                        if (isPreviewCall) showToast("Bluetooth toggled") else DialerInCallService.setBluetoothEnabled(!model.bluetoothOn)
                    },
                    onToggleHold = {
                        if (isPreviewCall) showToast("Hold toggled") else DialerInCallService.setHold(!model.onHold)
                    },
                    onToggleRecord = {
                        if (isPreviewCall) {
                            isRecording = !isRecording
                            showToast(if (isRecording) "Recording preview" else "Stopped")
                        } else if (isRecording) {
                            val saved = recorder.stop()
                            isRecording = false
                            showToast(if (saved != null) "Recording saved" else "No audio recorded")
                        } else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            startCallRecording()
                        } else {
                            recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onAddCall = {
                        startActivity(Intent(this, DialerAppActivity::class.java))
                    },
                    onDtmfDigit = { digit ->
                        TelecomHelper.playKeyFeedback(this, digit.toString())
                        if (!isPreviewCall) DialerInCallService.playDtmfDigit(digit)
                    },
                    onBackCollapse = ::triggerCollapseOrFinish,
                    onPopupTakeoverReady = {
                        if (transitionToken != 0L) {
                            CallPresentationCoordinator.onActivityFirstFrameTakeover(transitionToken)
                            CallPresentationCoordinator.completePopupExpand(transitionToken)
                        } else if (isPreviewCall) {
                            FloatingCallPopupManager.dismissImmediate(force = true)
                        }
                    },
                    onCollapseAnimationFinished = {
                        skipFinishTransition = true
                        if (isPreviewCall) {
                            FloatingCallPopupManager.showPreview(this, extraName.ifBlank { "Aarav Sharma" }, extraPhone.ifBlank { "+91 98765 43210" })
                        } else if (DialerInCallService.isIncomingRingingActive()) {
                            val showed = FloatingCallPopupManager.canShowOverlay(this) &&
                                !DialerInCallService.isDeviceLockedOrScreenOff(this) &&
                                FloatingCallPopupManager.show(
                                    this,
                                    CallPresentationCoordinator.activeSessionId,
                                    extraName,
                                    extraPhone,
                                    extraPhotoUri
                                )
                            if (!showed) DialerInCallService.fallbackToHeadsUpBanner(this)
                        }
                        finish()
                    }
                )
            }
        }
    }

    private fun triggerCollapseOrFinish() {
        val canMorphBack = (isPreviewCall && FloatingCallPopupManager.canShowOverlay(this)) ||
            (DialerInCallService.isIncomingRingingActive() &&
                FloatingCallPopupManager.canShowOverlay(this) &&
                !DialerInCallService.isDeviceLockedOrScreenOff(this))
        if (canMorphBack && !isCollapsingToPopup) {
            isCollapsingToPopup = true
        } else {
            finish()
        }
    }

    private fun applyOpenTransition(enterRes: Int, exitRes: Int) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, enterRes, exitRes)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(enterRes, exitRes)
            }
        }
    }

    override fun finish() {
        super.finish()
        runCatching {
            if (skipFinishTransition) {
                skipFinishTransition = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
                } else {
                    @Suppress("DEPRECATION")
                    overridePendingTransition(0, 0)
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, R.anim.app_open_enter, R.anim.call_close_exit)
                } else {
                    @Suppress("DEPRECATION")
                    overridePendingTransition(0, R.anim.call_close_exit)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readExtras(intent)
    }

    override fun onResume() {
        super.onResume()
        isUiVisible = true
        if (CallPresentationCoordinator.state != CallUiState.POPUP_EXPANDING_TO_FULLSCREEN && !isFromPopup) {
            FloatingCallPopupManager.dismissImmediate()
        }
        if (DialerInCallService.isCurrentlyAnswered()) {
            DialerInCallService.refreshNotificationFromUi(this)
        } else if (DialerInCallService.isIncomingRingingActive()) {
            CallNotificationManager.cancel(this)
        }
    }

    override fun onPause() {
        super.onPause()
        isUiVisible = false
        if (!isFinishing && !isCollapsingToPopup && DialerInCallService.hasActiveLiveCall()) {
            DialerInCallService.refreshNotificationFromUi(this)
        }
    }

    override fun onDestroy() {
        isUiVisible = false
        stopRecordingQuietly()
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun readExtras(intent: Intent) {
        extraName = intent.getStringExtra(EXTRA_NAME).orEmpty().ifBlank { "Aarav Sharma" }
        extraPhone = intent.getStringExtra(EXTRA_PHONE).orEmpty()
        extraPhotoUri = intent.getStringExtra(EXTRA_PHOTO_URI)
        extraMode = intent.getStringExtra(EXTRA_MODE) ?: MODE_INCOMING
        fromTelecom = intent.getBooleanExtra(EXTRA_FROM_TELECOM, false)
        isPreviewCall = intent.getBooleanExtra(EXTRA_PREVIEW_MODE, false)
        transitionToken = intent.getLongExtra(EXTRA_TRANSITION_TOKEN, 0L)
        isFromPopup = intent.getBooleanExtra(EXTRA_FROM_POPUP, false)
        popupStartRect = CallPresentationCoordinator.lastKnownPopupScreenRect?.let { RectF(it) }
    }

    private fun startCallRecording() {
        val started = recorder.start(this, extraPhone)
        isRecording = started
        showToast(if (started) "Recording started" else "Unable to start recording")
    }

    private fun stopRecordingQuietly() {
        if (isRecording && !isPreviewCall) {
            recorder.stop()
        }
        isRecording = false
    }

    private fun showToast(msg: String) {
        toastMessage = msg
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({ toastMessage = null }, 2000L)
    }

    companion object {
        const val EXTRA_NAME = "extra_call_name"
        const val EXTRA_PHONE = "extra_call_phone"
        const val EXTRA_PHOTO_URI = "extra_call_photo_uri"
        const val EXTRA_MODE = "extra_call_mode"
        const val EXTRA_FROM_TELECOM = "extra_from_telecom"
        const val EXTRA_FROM_POPUP = "extra_from_popup"
        const val EXTRA_PREVIEW_MODE = "extra_preview_mode"
        const val EXTRA_TRANSITION_TOKEN = "extra_transition_token"
        const val MODE_INCOMING = "INCOMING"
        const val MODE_OUTGOING = "OUTGOING"

        @Volatile
        var isUiVisible: Boolean = false
    }
}
