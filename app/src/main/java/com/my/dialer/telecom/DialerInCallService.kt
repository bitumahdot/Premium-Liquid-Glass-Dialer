package com.my.dialer.telecom

import android.app.KeyguardManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.InCallService
import android.telecom.VideoProfile
import com.my.dialer.IncomingCallActivity
import com.my.dialer.data.ActiveCallSnapshot
import com.my.dialer.data.DialerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import java.util.concurrent.Executors

/**
 * Native Android InCallService exposing reactive StateFlow<ActiveCallSnapshot?>.
 * Fixes:
 * - H-01: WeakReference to serviceInstance (no static Service leak)
 * - C-04: Real playDtmfTone / stopDtmfTone forwarding to Telecom Call
 * - C-05: Real Bluetooth / Speaker / Earpiece routing (API 34+ CallEndpoint with CallAudioState fallback)
 * - H-06: Clean disconnect state machine without leaving CallPresentationCoordinator stuck
 * - H-08: Real Call.reject(true, message) for incoming quick-reply rejection
 */
class DialerInCallService : InCallService() {
    private var activeCallback: Call.Callback? = null

    override fun onCreate() {
        super.onCreate()
        serviceRef = WeakReference(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        CustomRingtonePlayer.stop()
        stopIncomingHeadsUpKeepAlive()
        if (!FloatingCallPopupManager.isExitAnimationRunning()) {
            FloatingCallPopupManager.dismissImmediate()
            CallPresentationCoordinator.resetToIdleIfNotExiting()
        }
        CallNotificationManager.cancel(this, this)
        if (serviceRef?.get() === this) serviceRef = null
    }

    @Deprecated("Deprecated in API 34")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        @Suppress("DEPRECATION")
        super.onCallAudioStateChanged(audioState)
        audioState ?: return
        speakerOn = audioState.route == CallAudioState.ROUTE_SPEAKER
        bluetoothOn = audioState.route == CallAudioState.ROUTE_BLUETOOTH
        bluetoothAvailable = (audioState.supportedRouteMask and CallAudioState.ROUTE_BLUETOOTH) != 0
        mutedOn = audioState.isMuted
        emitSnapshot()
        if (hasActiveLiveCall()) refreshNotif(this)
    }

    override fun onAvailableCallEndpointsChanged(availableEndpoints: MutableList<CallEndpoint>) {
        super.onAvailableCallEndpointsChanged(availableEndpoints)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            cachedEndpoints = availableEndpoints.toList()
            bluetoothAvailable = availableEndpoints.any { it.endpointType == CallEndpoint.TYPE_BLUETOOTH }
            emitSnapshot()
        }
    }

    override fun onCallEndpointChanged(callEndpoint: CallEndpoint) {
        super.onCallEndpointChanged(callEndpoint)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            speakerOn = callEndpoint.endpointType == CallEndpoint.TYPE_SPEAKER
            bluetoothOn = callEndpoint.endpointType == CallEndpoint.TYPE_BLUETOOTH
            emitSnapshot()
            if (hasActiveLiveCall()) refreshNotif(this)
        }
    }

    override fun onMuteStateChanged(isMuted: Boolean) {
        super.onMuteStateChanged(isMuted)
        mutedOn = isMuted
        emitSnapshot()
        if (hasActiveLiveCall()) refreshNotif(this)
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        serviceRef = WeakReference(this)
        currentCall = call
        val sessionId = CallPresentationCoordinator.startNewSession()
        activeNumber = call.details?.handle?.schemeSpecificPart.orEmpty()
        val rawName = call.details?.callerDisplayName.orEmpty()
        val (resolvedName, resolvedPhoto) = DialerRepository.resolveCallerInfo(this, activeNumber, rawName)
        activeName = resolvedName
        activePhotoUri = resolvedPhoto
        isEndingCall = false
        val callState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            call.details?.state ?: @Suppress("DEPRECATION") call.state
        } else {
            @Suppress("DEPRECATION") call.state
        }
        incomingRinging = callState == Call.STATE_RINGING
        answeredState = callState == Call.STATE_ACTIVE
        onHoldState = callState == Call.STATE_HOLDING
        startMs = if (answeredState) System.currentTimeMillis() else 0L
        speakerOn = false
        bluetoothOn = false
        mutedOn = false
        videoCapable = (call.details?.videoState ?: VideoProfile.STATE_AUDIO_ONLY) != VideoProfile.STATE_AUDIO_ONLY ||
            (call.details?.callCapabilities ?: 0) and Call.Details.CAPABILITY_SUPPORTS_VT_LOCAL_BIDIRECTIONAL != 0
        emitSnapshot()

        if (incomingRinging) {
            CustomRingtonePlayer.startForIncomingCall(this)
        } else {
            CustomRingtonePlayer.stop()
        }

        val cb = object : Call.Callback() {
            override fun onStateChanged(call: Call, state: Int) {
                super.onStateChanged(call, state)
                if (sessionId != CallPresentationCoordinator.activeSessionId) return
                when (state) {
                    Call.STATE_ACTIVE -> {
                        incomingRinging = false
                        answeredState = true
                        onHoldState = false
                        isEndingCall = false
                        CustomRingtonePlayer.stop()
                        stopIncomingHeadsUpKeepAlive()
                        if (!FloatingCallPopupManager.isExitAnimationRunning()) {
                            if (FloatingCallPopupManager.isShowing) {
                                FloatingCallPopupManager.startVisibleExitAnimation(FloatingCallPopupManager.ExitKind.ANSWER)
                            } else {
                                CallPresentationCoordinator.transitionTo(CallUiState.ONGOING_CALL, sessionId)
                            }
                        }
                        if (startMs == 0L) startMs = System.currentTimeMillis()
                        emitSnapshot()
                        refreshNotif(this@DialerInCallService)
                    }
                    Call.STATE_HOLDING -> {
                        onHoldState = true
                        CustomRingtonePlayer.stop()
                        emitSnapshot()
                        refreshNotif(this@DialerInCallService)
                    }
                    Call.STATE_DISCONNECTED, Call.STATE_DISCONNECTING -> {
                        handleCallEnded()
                    }
                    Call.STATE_RINGING -> {
                        incomingRinging = true
                        emitSnapshot()
                    }
                    Call.STATE_DIALING, Call.STATE_CONNECTING -> {
                        incomingRinging = false
                        emitSnapshot()
                    }
                    else -> Unit
                }
            }
        }
        activeCallback = cb
        call.registerCallback(cb)

        val locked = isDeviceLockedOrScreenOff(this)
        val launchFullScreen = !incomingRinging || locked || !FloatingCallPopupManager.canShowOverlay(this)

        if (launchFullScreen) {
            stopIncomingHeadsUpKeepAlive()
            FloatingCallPopupManager.dismissImmediate(force = true)
            CallPresentationCoordinator.transitionTo(
                if (incomingRinging) CallUiState.FULLSCREEN_INCOMING else CallUiState.ONGOING_CALL,
                sessionId
            )
            // Always post foreground CallStyle notification with fullScreenIntent on incoming calls
            // so Android 10-16 never silently suppresses both banner and call screen!
            CallNotificationManager.show(
                this, activeName, activeNumber, activePhotoUri,
                incoming = incomingRinging, answered = answeredState, startMs = startMs,
                speaker = speakerOn, muted = mutedOn,
                allowFullScreenIntent = incomingRinging,
                service = this,
                silentShadeOnly = false
            )
            runCatching {
                startActivity(
                    Intent(this, IncomingCallActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        putExtra(IncomingCallActivity.EXTRA_NAME, activeName)
                        putExtra(IncomingCallActivity.EXTRA_PHONE, activeNumber)
                        putExtra(IncomingCallActivity.EXTRA_PHOTO_URI, activePhotoUri)
                        putExtra(IncomingCallActivity.EXTRA_MODE, if (incomingRinging) IncomingCallActivity.MODE_INCOMING else IncomingCallActivity.MODE_OUTGOING)
                        putExtra(IncomingCallActivity.EXTRA_FROM_TELECOM, true)
                    }
                )
            }
            if (incomingRinging) startIncomingHeadsUpKeepAlive()
        } else {
            val showedOverlay = FloatingCallPopupManager.show(this, sessionId, activeName, activeNumber, activePhotoUri)
            CallNotificationManager.show(
                this, activeName, activeNumber, activePhotoUri,
                incoming = true, answered = false, startMs = 0L,
                speaker = false, muted = false,
                allowFullScreenIntent = !showedOverlay,
                service = this,
                silentShadeOnly = showedOverlay
            )
            if (!showedOverlay) startIncomingHeadsUpKeepAlive()
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        activeCallback?.let { runCatching { call.unregisterCallback(it) } }
        activeCallback = null
        if (currentCall === call || currentCall == null) {
            handleCallEnded()
        }
    }

    private fun handleCallEnded() {
        isEndingCall = true
        currentCall = null
        incomingRinging = false
        answeredState = false
        onHoldState = false
        startMs = 0L
        CustomRingtonePlayer.stop()
        stopIncomingHeadsUpKeepAlive()
        if (!FloatingCallPopupManager.isExitAnimationRunning() && FloatingCallPopupManager.isShowing) {
            FloatingCallPopupManager.startVisibleExitAnimation(FloatingCallPopupManager.ExitKind.EXTERNAL)
        }
        CallNotificationManager.cancel(this, this)
        CallPresentationCoordinator.resetToIdleIfNotExiting()
        _activeCall.value = null
    }

    companion object {
        private var serviceRef: WeakReference<DialerInCallService>? = null
        private var cachedEndpoints: List<CallEndpoint> = emptyList()
        private val dtmfHandler = Handler(Looper.getMainLooper())
        private val keepAliveHandler = Handler(Looper.getMainLooper())

        @Volatile var currentCall: Call? = null
        @Volatile private var activeName = ""
        @Volatile private var activeNumber = ""
        @Volatile private var activePhotoUri: String? = null
        @Volatile private var incomingRinging = false
        @Volatile private var answeredState = false
        @Volatile private var onHoldState = false
        @Volatile private var isEndingCall = false
        @Volatile private var startMs = 0L
        @Volatile private var speakerOn = false
        @Volatile private var bluetoothOn = false
        @Volatile private var bluetoothAvailable = false
        @Volatile private var mutedOn = false
        @Volatile private var videoCapable = false

        private val _activeCall = MutableStateFlow<ActiveCallSnapshot?>(null)
        val activeCall: StateFlow<ActiveCallSnapshot?> = _activeCall.asStateFlow()

        private fun emitSnapshot() {
            val call = currentCall
            if (call == null || isEndingCall) {
                _activeCall.value = null
                return
            }
            _activeCall.value = ActiveCallSnapshot(
                sessionId = CallPresentationCoordinator.activeSessionId,
                name = activeName,
                phone = activeNumber,
                photoUri = activePhotoUri,
                isIncoming = incomingRinging,
                isRinging = incomingRinging && !answeredState,
                isActive = answeredState,
                isOnHold = onHoldState,
                isDisconnecting = isEndingCall,
                callStartMs = startMs,
                speakerOn = speakerOn,
                bluetoothOn = bluetoothOn,
                bluetoothAvailable = bluetoothAvailable,
                mutedOn = mutedOn,
                videoCapable = videoCapable
            )
        }

        private val keepAliveRunnable = object : Runnable {
            override fun run() {
                val svc = serviceRef?.get() ?: return
                if (currentCall != null && incomingRinging && !answeredState && !isEndingCall &&
                    !IncomingCallActivity.isUiVisible && !FloatingCallPopupManager.isShowing &&
                    !isDeviceLockedOrScreenOff(svc)
                ) {
                    CallNotificationManager.show(
                        svc, activeName, activeNumber, activePhotoUri,
                        incoming = true, answered = false, startMs = 0L,
                        speaker = false, muted = false,
                        allowFullScreenIntent = false,
                        service = svc,
                        silentShadeOnly = false
                    )
                    keepAliveHandler.postDelayed(this, 4500L)
                }
            }
        }

        fun startIncomingHeadsUpKeepAlive() {
            keepAliveHandler.removeCallbacks(keepAliveRunnable)
            keepAliveHandler.postDelayed(keepAliveRunnable, 4500L)
        }

        fun stopIncomingHeadsUpKeepAlive() {
            keepAliveHandler.removeCallbacks(keepAliveRunnable)
        }

        fun activeService(): Service? = serviceRef?.get()
        fun isDeviceLockedOrScreenOff(c: Context): Boolean {
            val pm = c.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val km = c.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            return pm?.isInteractive == false || km?.isKeyguardLocked == true
        }

        fun isIncomingRingingActive(): Boolean = currentCall != null && incomingRinging && !answeredState && !isEndingCall
        fun hasActiveLiveCall(): Boolean = currentCall != null && !isEndingCall
        fun isCurrentlyAnswered(): Boolean = currentCall != null && answeredState
        fun getCallStartMs(): Long = startMs
        fun isSpeakerActive(): Boolean = speakerOn
        fun isMuteActive(): Boolean = mutedOn

        private fun refreshNotif(c: Context) {
            val st = CallPresentationCoordinator.state
            if (st == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN ||
                st == CallUiState.COLLAPSING_TO_POPUP ||
                st == CallUiState.DECLINE_REQUESTED ||
                st == CallUiState.DECLINE_EXIT_ANIMATING ||
                st == CallUiState.EXTERNAL_DISMISS_ANIMATING
            ) return

            if (currentCall != null && !isEndingCall) {
                val locked = isDeviceLockedOrScreenOff(c)
                if (locked) {
                    FloatingCallPopupManager.dismissImmediate()
                    stopIncomingHeadsUpKeepAlive()
                    if (incomingRinging && !answeredState) return
                }
                val isPopupState = st == CallUiState.INCOMING_POPUP_ENTERING || st == CallUiState.INCOMING_POPUP_VISIBLE
                val canShowPopup = incomingRinging && !answeredState && !IncomingCallActivity.isUiVisible && !locked && isPopupState
                val showedOverlay = if (canShowPopup) {
                    FloatingCallPopupManager.show(c, CallPresentationCoordinator.activeSessionId, activeName, activeNumber, activePhotoUri)
                } else {
                    if ((!incomingRinging || answeredState || IncomingCallActivity.isUiVisible) && !FloatingCallPopupManager.isExitAnimationRunning()) {
                        FloatingCallPopupManager.dismissImmediate()
                    }
                    false
                }
                if (!incomingRinging || answeredState || IncomingCallActivity.isUiVisible || showedOverlay || locked) {
                    stopIncomingHeadsUpKeepAlive()
                } else {
                    startIncomingHeadsUpKeepAlive()
                }
                CallNotificationManager.show(
                    c, activeName, activeNumber, activePhotoUri,
                    incomingRinging, answeredState, startMs, speakerOn, mutedOn,
                    allowFullScreenIntent = false,
                    service = serviceRef?.get(),
                    silentShadeOnly = showedOverlay
                )
            } else {
                stopIncomingHeadsUpKeepAlive()
                FloatingCallPopupManager.dismissImmediate()
            }
        }

        fun refreshNotificationFromUi(c: Context) = refreshNotif(c)

        fun fallbackToHeadsUpBanner(c: Context) {
            if (!isIncomingRingingActive() || IncomingCallActivity.isUiVisible) return
            CallNotificationManager.show(
                c, activeName, activeNumber, activePhotoUri,
                incoming = true, answered = false, startMs = 0L,
                speaker = false, muted = false,
                allowFullScreenIntent = true,
                service = serviceRef?.get(),
                silentShadeOnly = false
            )
            startIncomingHeadsUpKeepAlive()
        }

        fun answerCallFromPopup(): Boolean {
            val c = currentCall ?: return false
            if (isEndingCall || CallPresentationCoordinator.state == CallUiState.ANSWER_REQUESTED || CallPresentationCoordinator.state == CallUiState.ANSWER_EXIT_ANIMATING) return false
            CallPresentationCoordinator.transitionTo(CallUiState.ANSWER_REQUESTED)
            CustomRingtonePlayer.stop()
            stopIncomingHeadsUpKeepAlive()
            c.answer(VideoProfile.STATE_AUDIO_ONLY)
            return true
        }

        fun answerCallFromNotification() {
            val c = currentCall ?: return
            if (isEndingCall || CallPresentationCoordinator.state == CallUiState.ANSWER_REQUESTED || CallPresentationCoordinator.state == CallUiState.ANSWER_EXIT_ANIMATING) return
            CallPresentationCoordinator.transitionTo(CallUiState.ANSWER_REQUESTED)
            CustomRingtonePlayer.stop()
            stopIncomingHeadsUpKeepAlive()
            if (FloatingCallPopupManager.isShowing) {
                FloatingCallPopupManager.startVisibleExitAnimation(FloatingCallPopupManager.ExitKind.ANSWER)
            }
            c.answer(VideoProfile.STATE_AUDIO_ONLY)
        }

        fun answerCall() {
            val c = currentCall ?: return
            if (isEndingCall || CallPresentationCoordinator.state == CallUiState.ANSWER_REQUESTED || CallPresentationCoordinator.state == CallUiState.ANSWER_EXIT_ANIMATING) return
            CallPresentationCoordinator.transitionTo(CallUiState.ANSWER_REQUESTED)
            CustomRingtonePlayer.stop()
            stopIncomingHeadsUpKeepAlive()
            FloatingCallPopupManager.dismissImmediate()
            c.answer(VideoProfile.STATE_AUDIO_ONLY)
        }

        fun rejectWithMessage(message: String): Boolean {
            val c = currentCall ?: return false
            return runCatching {
                isEndingCall = true
                incomingRinging = false
                CustomRingtonePlayer.stop()
                stopIncomingHeadsUpKeepAlive()
                c.reject(true, message)
                currentCall = null
                _activeCall.value = null
                CallPresentationCoordinator.forceIdle()
                serviceRef?.get()?.let { CallNotificationManager.cancel(it, it) }
                true
            }.getOrDefault(false)
        }

        fun disconnectCallFromUi(source: String = "ui") {
            if (isEndingCall && currentCall == null) return
            isEndingCall = true
            incomingRinging = false
            answeredState = false
            onHoldState = false
            CustomRingtonePlayer.stop()
            stopIncomingHeadsUpKeepAlive()
            val showPopupExit = source == "popup_decline" || FloatingCallPopupManager.isShowing
            if (showPopupExit) {
                CallPresentationCoordinator.transitionTo(CallUiState.DECLINE_REQUESTED)
                FloatingCallPopupManager.startVisibleExitAnimation(FloatingCallPopupManager.ExitKind.DECLINE, delayMs = 95L)
            } else {
                FloatingCallPopupManager.dismissImmediate(force = true)
                CallPresentationCoordinator.forceIdle()
            }
            val call = currentCall
            currentCall = null
            _activeCall.value = null
            call?.disconnect()
            serviceRef?.get()?.let { CallNotificationManager.cancel(it, it) }
        }

        fun setHold(hold: Boolean) {
            onHoldState = hold
            runCatching { if (hold) currentCall?.hold() else currentCall?.unhold() }
            emitSnapshot()
        }

        fun playDtmfDigit(digit: Char) {
            val call = currentCall ?: return
            runCatching {
                call.playDtmfTone(digit)
                dtmfHandler.postDelayed({ runCatching { call.stopDtmfTone() } }, 120L)
            }
        }

        fun setSpeakerEnabled(enabled: Boolean) {
            speakerOn = enabled
            if (enabled) bluetoothOn = false
            val svc = serviceRef?.get()
            if (svc != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val targetType = if (enabled) CallEndpoint.TYPE_SPEAKER else CallEndpoint.TYPE_EARPIECE
                    val endpoint = cachedEndpoints.firstOrNull { it.endpointType == targetType }
                    if (endpoint != null) {
                        svc.requestCallEndpointChange(endpoint, Executors.newSingleThreadExecutor()) {}
                    } else {
                        @Suppress("DEPRECATION")
                        svc.setAudioRoute(if (enabled) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE)
                    }
                } else {
                    @Suppress("DEPRECATION")
                    svc.setAudioRoute(if (enabled) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE)
                }
                refreshNotif(svc)
            }
            emitSnapshot()
        }

        fun setBluetoothEnabled(enabled: Boolean) {
            bluetoothOn = enabled
            if (enabled) speakerOn = false
            val svc = serviceRef?.get()
            if (svc != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val targetType = if (enabled) CallEndpoint.TYPE_BLUETOOTH else CallEndpoint.TYPE_EARPIECE
                    val endpoint = cachedEndpoints.firstOrNull { it.endpointType == targetType }
                    if (endpoint != null) {
                        svc.requestCallEndpointChange(endpoint, Executors.newSingleThreadExecutor()) {}
                    } else {
                        @Suppress("DEPRECATION")
                        svc.setAudioRoute(if (enabled) CallAudioState.ROUTE_BLUETOOTH else CallAudioState.ROUTE_EARPIECE)
                    }
                } else {
                    @Suppress("DEPRECATION")
                    svc.setAudioRoute(if (enabled) CallAudioState.ROUTE_BLUETOOTH else CallAudioState.ROUTE_EARPIECE)
                }
                refreshNotif(svc)
            }
            emitSnapshot()
        }

        fun setMutedEnabled(muted: Boolean) {
            mutedOn = muted
            val svc = serviceRef?.get()
            runCatching { svc?.setMuted(muted) }
            svc?.let { refreshNotif(it) }
            emitSnapshot()
        }

        fun toggleSpeakerFromNotification(c: Context) {
            setSpeakerEnabled(!speakerOn)
            refreshNotif(c)
        }

        fun toggleMuteFromNotification(c: Context) {
            setMutedEnabled(!mutedOn)
            refreshNotif(c)
        }
    }
}
