package com.my.dialer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val token = intent.getLongExtra(EXTRA_TRANSITION_TOKEN, 0L)
        if (intent.getBooleanExtra(EXTRA_FROM_POPUP, false) && token != 0L) {
            CallPresentationCoordinator.onActivityFirstFrameTakeover(token)
            CallPresentationCoordinator.completePopupExpand(token)
        } else if (CallPresentationCoordinator.state != CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
            FloatingCallPopupManager.dismissImmediate()
        }

        readExtras(intent)

        setContent {
            val snapshot by DialerInCallService.activeCall.collectAsState()
            val liveSnap = snapshot
            var sawLiveCall by androidx.compose.runtime.remember { mutableStateOf(false) }

            androidx.compose.runtime.LaunchedEffect(liveSnap) {
                if (liveSnap != null) {
                    sawLiveCall = true
                } else if (sawLiveCall && !isFinishing) {
                    stopRecordingQuietly()
                    finish()
                }
            }

            val mode = when {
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
                callStartMs = liveSnap?.callStartMs ?: 0L,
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
                toastMessage = toastMessage
            )

            PremiumDialerTheme(forceDark = true) {
                CallScreen(
                    model = model,
                    onAnswer = {
                        if (fromTelecom || DialerInCallService.hasActiveLiveCall()) {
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
                        DialerInCallService.disconnectCallFromUi("fullscreen_end")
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
                        val rejectedViaTelecom = DialerInCallService.rejectWithMessage(reply)
                        if (!rejectedViaTelecom) {
                            TelecomHelper.sendSms(this, model.phone, reply)
                            DialerInCallService.disconnectCallFromUi("quick_reply")
                        }
                        finish()
                    },
                    onToggleSpeaker = { DialerInCallService.setSpeakerEnabled(!model.speakerOn) },
                    onToggleMute = { DialerInCallService.setMutedEnabled(!model.mutedOn) },
                    onToggleBluetooth = { DialerInCallService.setBluetoothEnabled(!model.bluetoothOn) },
                    onToggleHold = { DialerInCallService.setHold(!model.onHold) },
                    onToggleRecord = {
                        if (isRecording) {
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
                        DialerInCallService.playDtmfDigit(digit)
                    },
                    onBackCollapse = {
                        if (DialerInCallService.isIncomingRingingActive()) {
                            val showed = FloatingCallPopupManager.canShowOverlay(this) &&
                                !DialerInCallService.isDeviceLockedOrScreenOff(this) &&
                                FloatingCallPopupManager.show(
                                    this,
                                    CallPresentationCoordinator.activeSessionId,
                                    model.name,
                                    model.phone,
                                    model.photoUri
                                )
                            if (!showed) {
                                DialerInCallService.fallbackToHeadsUpBanner(this)
                            }
                        }
                        finish()
                    }
                )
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
        if (CallPresentationCoordinator.state != CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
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
        if (!isFinishing && DialerInCallService.hasActiveLiveCall()) {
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
        extraName = intent.getStringExtra(EXTRA_NAME).orEmpty()
        extraPhone = intent.getStringExtra(EXTRA_PHONE).orEmpty()
        extraPhotoUri = intent.getStringExtra(EXTRA_PHOTO_URI)
        extraMode = intent.getStringExtra(EXTRA_MODE) ?: MODE_INCOMING
        fromTelecom = intent.getBooleanExtra(EXTRA_FROM_TELECOM, false)
    }

    private fun startCallRecording() {
        val started = recorder.start(this, extraPhone)
        isRecording = started
        showToast(if (started) "Recording started" else "Unable to start recording")
    }

    private fun stopRecordingQuietly() {
        if (isRecording) {
            recorder.stop()
            isRecording = false
        }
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
        const val EXTRA_TRANSITION_TOKEN = "extra_transition_token"
        const val MODE_INCOMING = "INCOMING"
        const val MODE_OUTGOING = "OUTGOING"

        @Volatile
        var isUiVisible: Boolean = false
    }
}
