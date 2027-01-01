package com.my.dialer

import android.Manifest
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RectF
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.liquidglass.LiquidGlassView
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.DialerPreferences
import com.my.dialer.telecom.CallMotionTokens
import com.my.dialer.telecom.CallNotificationManager
import com.my.dialer.telecom.CallPresentationCoordinator
import com.my.dialer.telecom.CallRecorder
import com.my.dialer.telecom.CallReminderScheduler
import com.my.dialer.telecom.CallUiState
import com.my.dialer.telecom.CustomRingtonePlayer
import com.my.dialer.telecom.DialerInCallService
import com.my.dialer.telecom.FloatingCallPopupManager
import com.my.dialer.telecom.FullScreenTransitionController
import com.my.dialer.telecom.TelecomHelper
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.util.Locale
import kotlin.math.abs

/**
 * Exact Call UI from Dialer-kyv7mo.zip connected cleanly to the app's Telecom &
 * notification services. Design, layout, colors, drawables, QWEA0 LiquidGlassView
 * attributes, and animations match the uploaded zip without modification.
 */
class IncomingCallActivity : ComponentActivity() {

    private var posterAnimator: ObjectAnimator? = null
    private var incomingDotAnimator: ObjectAnimator? = null
    private var promptShimmerAnimator: ObjectAnimator? = null
    private var waveAnimator: AnimatorSet? = null
    private var toneGenerator: ToneGenerator? = null
    private val callRecorder = CallRecorder()

    private val timerHandler = Handler(Looper.getMainLooper())
    private var elapsedSeconds = 0
    private var isCallActive = false
    private var isCallAnswered = false
    private var isFromTelecom = false
    private var isPreviewMode = false
    private var isSilenced = false
    private var isMuted = false
    private var isSpeakerOn = false
    private var isBluetoothOn = false
    private var isVideoMode = false
    private var isOnHold = false
    private var isRecording = false
    private var isSheetExpanded = false
    private var isQuickReplyOpen = false
    private var needsFluidOpenAnim = false
    private var isSeamlessPopupExpandPending = false
    private var transitionController: FullScreenTransitionController? = null
    private var skipFinishTransition = false
    private var callerDisplayName = ""
    private var callerPhotoUriStr: String? = null
    private var backInvokedCallback: Any? = null
    private var isClosingWithAnim = false
    private var hadLiveTelecomCall = false

    private var callerPhone: String = ""

    private lateinit var callTransitionScrim: View
    private lateinit var callLowerBorderGlow: View
    private lateinit var callSurfaceContainer: FrameLayout
    private lateinit var callForegroundContainer: FrameLayout
    private lateinit var ivCallerPoster: ImageView
    private lateinit var posterHeader: LinearLayout
    private lateinit var posterScrim: View
    private lateinit var incomingDot: View
    private lateinit var tvCallStatus: TextView
    private lateinit var tvSlidePrompt: TextView
    private lateinit var slideAcceptThumb: View
    private lateinit var glassStatusPill: LiquidGlassView
    private lateinit var btnDeclineGlass: LiquidGlassView
    private lateinit var slideAnswerTrack: LiquidGlassView
    private lateinit var inCallGlassDock: LiquidGlassView
    private lateinit var waveContainer: LinearLayout
    private lateinit var incomingContainer: LinearLayout
    private lateinit var inCallContainer: LinearLayout
    private lateinit var quickReplyGlassSheet: LiquidGlassView
    private lateinit var expandableGlassSheet: LiquidGlassView
    private lateinit var sheetControlsGrid: LinearLayout
    private lateinit var sheetKeypadPanel: LinearLayout
    private lateinit var tvDialedDigits: TextView
    private lateinit var ivMore: ImageView

    private lateinit var btnSpeaker: View
    private lateinit var btnMute: View
    private lateinit var btnAddCall: View
    private lateinit var btnVideo: View
    private lateinit var btnHold: View
    private lateinit var btnRecord: View
    private lateinit var ivRecord: ImageView
    private lateinit var tvRecord: TextView

    private val timerRunnable = object : Runnable {
        override fun run() {
            if (isCallAnswered && !isOnHold) {
                elapsedSeconds++
                updateActiveStatusText()
            }
            if (isCallAnswered) {
                timerHandler.postDelayed(this, 1000L)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        DialerPreferences.ensureInitialized(this)
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        val transitionToken = intent.getLongExtra(EXTRA_TRANSITION_TOKEN, 0L)
        isSeamlessPopupExpandPending = intent.getBooleanExtra(EXTRA_FROM_POPUP, false) && transitionToken != 0L
        CallPresentationCoordinator.log("IncomingCallActivity.onCreate fromPopup=$isSeamlessPopupExpandPending token=$transitionToken")
        if (isSeamlessPopupExpandPending) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
                } else {
                    @Suppress("DEPRECATION")
                    overridePendingTransition(0, 0)
                }
            }
        } else if (CallPresentationCoordinator.state != CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
            FloatingCallPopupManager.dismissImmediate("activity_onCreate")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT
        setContentView(R.layout.activity_incoming_call)

        toneGenerator = runCatching { ToneGenerator(AudioManager.STREAM_DTMF, 65) }.getOrNull()

        bindViews()
        configureLiquidGlass()
        startAmbientAnimations()
        setupIncomingInteractions()
        setupInCallInteractions()
        applyCallerExtras()
        observeTelecomState()
        registerPlatformBackHandler()
        // Defer hidden DTMF keypad inflation off the critical tap-to-destination-ready path
        callSurfaceContainer.post { if (!isFinishing && !isDestroyed) buildDtmfKeypad() }
    }

    private fun observeTelecomState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                DialerInCallService.activeCall.collectLatest { snap ->
                    if (!isFromTelecom || isPreviewMode) return@collectLatest
                    if (snap == null) {
                        if (hadLiveTelecomCall || isCallActive || isCallAnswered) {
                            onCallDisconnected()
                        }
                        return@collectLatest
                    }
                    hadLiveTelecomCall = true
                    if (snap.name.isNotBlank() || snap.phone.isNotBlank()) {
                        updateCallerTitle(snap.name, snap.phone)
                    }
                    if (snap.isActive && !isCallAnswered) {
                        onCallAnswered()
                    }
                    if (snap.isOnHold != isOnHold) {
                        onCallHoldChanged(snap.isOnHold)
                    }
                    if (snap.mutedOn != isMuted) {
                        isMuted = snap.mutedOn
                        findViewById<View>(R.id.btnMute)?.setBackgroundResource(
                            if (isMuted) R.drawable.bg_dock_btn_active else R.drawable.bg_dock_btn_idle
                        )
                        findViewById<ImageView>(R.id.ivMute)?.setColorFilter(if (isMuted) Color.BLACK else Color.WHITE)
                        updateWaveformState()
                        updateStatusPillMood()
                        updateActiveStatusText()
                    }
                    if (snap.speakerOn != isSpeakerOn) {
                        isSpeakerOn = snap.speakerOn
                        btnSpeaker.setBackgroundResource(
                            if (isSpeakerOn) R.drawable.bg_dock_btn_active else R.drawable.bg_dock_btn_idle
                        )
                        findViewById<ImageView>(R.id.ivSpeaker)?.setColorFilter(if (isSpeakerOn) Color.BLACK else Color.WHITE)
                        updateDockMoodTint()
                    }
                    if (snap.bluetoothOn != isBluetoothOn) {
                        isBluetoothOn = snap.bluetoothOn
                        findViewById<View>(R.id.btnBluetooth)?.setBackgroundResource(
                            if (isBluetoothOn) R.drawable.bg_dock_btn_active else R.drawable.bg_dock_btn_idle
                        )
                        findViewById<ImageView>(R.id.ivBluetooth)?.setColorFilter(if (isBluetoothOn) Color.BLACK else Color.WHITE)
                    }
                }
            }
        }
    }

    private fun bindViews() {
        callTransitionScrim = findViewById(R.id.callTransitionScrim)
        callLowerBorderGlow = findViewById(R.id.callLowerBorderGlow)
        callSurfaceContainer = findViewById(R.id.callSurfaceContainer)
        callForegroundContainer = findViewById(R.id.callForegroundContainer)
        applySystemBarAndCutoutInsets()
        ivCallerPoster = findViewById(R.id.ivCallerPoster)
        posterHeader = findViewById(R.id.posterHeader)
        posterScrim = findViewById(R.id.posterScrim)
        incomingDot = findViewById(R.id.incomingDot)
        tvCallStatus = findViewById(R.id.tvCallStatus)
        tvSlidePrompt = findViewById(R.id.tvSlidePrompt)
        slideAcceptThumb = findViewById(R.id.slideAcceptThumb)
        glassStatusPill = findViewById(R.id.glassStatusPill)
        btnDeclineGlass = findViewById(R.id.btnDeclineGlass)
        slideAnswerTrack = findViewById(R.id.slideAnswerTrack)
        inCallGlassDock = findViewById(R.id.inCallGlassDock)
        waveContainer = findViewById(R.id.waveContainer)
        incomingContainer = findViewById(R.id.incomingContainer)
        inCallContainer = findViewById(R.id.inCallContainer)
        quickReplyGlassSheet = findViewById(R.id.quickReplyGlassSheet)
        expandableGlassSheet = findViewById(R.id.expandableGlassSheet)
        sheetControlsGrid = findViewById(R.id.sheetControlsGrid)
        sheetKeypadPanel = findViewById(R.id.sheetKeypadPanel)
        tvDialedDigits = findViewById(R.id.tvDialedDigits)
        ivMore = findViewById(R.id.ivMore)

        btnSpeaker = findViewById(R.id.btnSpeaker)
        btnMute = findViewById(R.id.btnMute)
        btnAddCall = findViewById(R.id.btnAddCall)
        btnVideo = findViewById(R.id.btnVideo)
        btnHold = findViewById(R.id.btnHold)
        btnRecord = findViewById(R.id.btnRecord)
        ivRecord = findViewById(R.id.ivRecord)
        tvRecord = findViewById(R.id.tvRecord)
        transitionController = FullScreenTransitionController(
            callSurfaceContainer, callTransitionScrim, callLowerBorderGlow,
            ivCallerPoster, posterHeader, incomingContainer
        )
        activeInstanceRef = WeakReference(this)
    }

    private fun configureLiquidGlass() {
        val btnRemind = findViewById<LiquidGlassView>(R.id.btnRemind)
        val btnMessage = findViewById<LiquidGlassView>(R.id.btnMessage)
        val btnSilence = findViewById<LiquidGlassView>(R.id.btnSilence)

        val pressableGlass = listOf(
            glassStatusPill, btnRemind, btnMessage, btnSilence,
            btnDeclineGlass, quickReplyGlassSheet, inCallGlassDock, expandableGlassSheet
        )
        pressableGlass.forEach { glass ->
            glass.enableDynamicBackground = true
            glass.enableSensorHighlight = false
            glass.enablePressEffect = true
            glass.pressScale = 1.04f
            glass.refractionFalloff = 2.0f
            glass.dispersionStrength = 0.12f
            glass.collectFrameStats = false
        }

        slideAnswerTrack.enableDynamicBackground = true
        slideAnswerTrack.enableSensorHighlight = false
        slideAnswerTrack.enablePressEffect = false
        slideAnswerTrack.refractionFalloff = 2.0f
        slideAnswerTrack.dispersionStrength = 0.16f
        slideAnswerTrack.collectFrameStats = false
    }

    private fun updateCallerTitle(name: String, phone: String) {
        val tvName = findViewById<TextView>(R.id.tvCallerName)
        val tvNum = findViewById<TextView>(R.id.tvCallerNumber)
        tvNum?.visibility = View.GONE
        val hasSavedName = name.isNotBlank() && name != phone
        val displayTitle = if (hasSavedName) {
            name
        } else if (phone.isNotBlank()) {
            DialerFormatter.formatForDisplay(phone)
        } else {
            "Unknown"
        }
        tvName?.text = displayTitle
        // Keep Contact Name huge (54sp) and Unknown Number big & crisp (36sp) so it fits cleanly!
        tvName?.setTextSize(
            TypedValue.COMPLEX_UNIT_SP,
            if (hasSavedName && displayTitle.length <= 14) 54f else if (hasSavedName) 40f else 36f
        )
    }

    private fun applyCallerExtras() {
        val callerName = intent.getStringExtra(EXTRA_NAME).orEmpty()
        callerPhone = intent.getStringExtra(EXTRA_PHONE).orEmpty()
        val photoUri = intent.getStringExtra(EXTRA_PHOTO_URI)
        callerDisplayName = callerName
        callerPhotoUriStr = photoUri
        val mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_INCOMING
        isFromTelecom = intent.getBooleanExtra(EXTRA_FROM_TELECOM, false)
        isPreviewMode = intent.getBooleanExtra(EXTRA_PREVIEW_MODE, false)

        updateCallerTitle(callerName, callerPhone)
        if (!photoUri.isNullOrBlank()) {
            try {
                ivCallerPoster.setImageURI(Uri.parse(photoUri))
            } catch (_: Exception) {
            }
        }
        applyCustomCallBackdrop()

        val replies = DialerPreferences.getQuickReplies(this)
        findViewById<TextView>(R.id.replyOption1).text = replies.getOrElse(0) { "Can't talk now." }
        findViewById<TextView>(R.id.replyOption2).text = replies.getOrElse(1) { "I'll call you right back." }
        findViewById<TextView>(R.id.replyOption3).text = replies.getOrElse(2) { "I'm in a meeting." }

        val fromPopup = intent.getBooleanExtra(EXTRA_FROM_POPUP, false)
        if (fromPopup) {
            isSeamlessPopupExpandPending = true
            runPopupToFullScreenContinuousExpand()
            if (DialerInCallService.isCurrentlyAnswered() && !isPreviewMode) {
                syncWithAlreadyAnsweredCall()
            } else if (mode == MODE_OUTGOING) {
                enterRingingOutgoingState()
            }
        } else {
            applyFluidOpeningAnimation()
            if (DialerInCallService.isCurrentlyAnswered() && !isPreviewMode) {
                syncWithAlreadyAnsweredCall()
            } else if (mode == MODE_OUTGOING) {
                enterRingingOutgoingState()
            } else {
                playEntranceChoreography()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        isClosingWithAnim = false
        needsFluidOpenAnim = false
        isFromTelecom = intent.getBooleanExtra(EXTRA_FROM_TELECOM, isFromTelecom)
        isPreviewMode = intent.getBooleanExtra(EXTRA_PREVIEW_MODE, false)
        val newName = intent.getStringExtra(EXTRA_NAME).orEmpty()
        val newPhone = intent.getStringExtra(EXTRA_PHONE).orEmpty()
        if (newName.isNotBlank() || newPhone.isNotBlank()) {
            callerDisplayName = newName
            if (newPhone.isNotBlank()) callerPhone = newPhone
            updateCallerTitle(newName, newPhone)
        }
        if (intent.getBooleanExtra(EXTRA_FROM_POPUP, false)) {
            isSeamlessPopupExpandPending = true
            runPopupToFullScreenContinuousExpand()
        } else {
            applyFluidOpeningAnimation()
        }
        if (DialerInCallService.isCurrentlyAnswered() && !isPreviewMode) {
            syncWithAlreadyAnsweredCall()
        }
    }

    private fun applySystemBarAndCutoutInsets() {
        val baseHoriz = dp(20)
        val baseTop = dp(18)
        val baseBottom = dp(24)
        callForegroundContainer.setOnApplyWindowInsetsListener { view, insets ->
            val topInset: Int
            val bottomInset: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val sys = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                topInset = sys.top
                bottomInset = sys.bottom
            } else {
                @Suppress("DEPRECATION")
                val cutTop = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) insets.displayCutout?.safeInsetTop ?: 0 else 0
                @Suppress("DEPRECATION")
                topInset = maxOf(insets.systemWindowInsetTop, cutTop)
                @Suppress("DEPRECATION")
                bottomInset = insets.systemWindowInsetBottom
            }
            view.setPadding(baseHoriz, topInset + baseTop, baseHoriz, bottomInset + baseBottom)
            insets
        }
        callForegroundContainer.requestApplyInsets()
    }

    private fun resolvePopupScreenRect(): RectF? {
        FloatingCallPopupManager.getCurrentLivePopupScreenRect()?.let { return it }
        CallPresentationCoordinator.lastKnownPopupScreenRect?.let { return it }
        val l = intent.getIntExtra(EXTRA_POPUP_LEFT, -1)
        val t = intent.getIntExtra(EXTRA_POPUP_TOP, -1)
        val w = intent.getIntExtra(EXTRA_POPUP_WIDTH, -1)
        val h = intent.getIntExtra(EXTRA_POPUP_HEIGHT, -1)
        return if (l >= 0 && t >= 0 && w > 0 && h > 0) {
            RectF(l.toFloat(), t.toFloat(), (l + w).toFloat(), (t + h).toFloat())
        } else null
    }

    private fun runPopupToFullScreenContinuousExpand() {
        val controller = transitionController ?: return
        val token = intent.getLongExtra(EXTRA_TRANSITION_TOKEN, 0L)
        intent.removeExtra(EXTRA_FROM_POPUP)
        intent.removeExtra(EXTRA_TRANSITION_TOKEN)

        controller.extendFromPopup(
            popupBoundsProvider = { resolvePopupScreenRect() },
            motionDisabled = CallMotionTokens.isMotionDisabled(this),
            onFirstFrameReady = { _ ->
                isSeamlessPopupExpandPending = false
                CallPresentationCoordinator.onActivityFirstFrameTakeover(token)
            },
            onCompleted = { _, normal ->
                isSeamlessPopupExpandPending = false
                CallPresentationCoordinator.completePopupExpand(token)
                if (normal) {
                    incomingContainer.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED)
                }
            }
        )
    }

    fun retargetCollapseBackToFullScreen(): Boolean {
        val controller = transitionController ?: return false
        if (CallPresentationCoordinator.state != CallUiState.COLLAPSING_TO_POPUP) return false
        val token = CallPresentationCoordinator.beginPopupExpand()
        if (token == 0L) return false
        isClosingWithAnim = false
        skipFinishTransition = false
        controller.retargetToFullScreen { _, normal ->
            CallPresentationCoordinator.completePopupExpand(token)
            if (normal) {
                incomingContainer.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED)
            }
        }
        return true
    }

    private fun startReverseCollapseToPopup(): Boolean {
        val controller = transitionController ?: return false
        if (isClosingWithAnim || CallPresentationCoordinator.state == CallUiState.COLLAPSING_TO_POPUP) return true
        if (!DialerInCallService.isIncomingRingingActive() ||
            isCallAnswered ||
            !FloatingCallPopupManager.canShowOverlay(this) ||
            DialerInCallService.isDeviceLockedOrScreenOff(this)
        ) {
            return false
        }

        val wasMidExpand = controller.isRunning ||
            CallPresentationCoordinator.state == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN
        val collapseToken = CallPresentationCoordinator.beginCollapseToPopup()
        if (collapseToken == 0L) return false

        isClosingWithAnim = true
        if (wasMidExpand) {
            FloatingCallPopupManager.dismissImmediate("back_mid_expand_cleanup", force = true)
        }

        CallPresentationCoordinator.startFramePacingMonitor("fullscreen_to_popup_collapse")
        var popupPreAttached = false
        controller.reverseToPopup(
            popupBoundsProvider = { resolvePopupScreenRect() },
            fromCurrentIfMidExpand = wasMidExpand,
            motionDisabled = CallMotionTokens.isMotionDisabled(this),
            onTailCrossfade = { curP ->
                if (curP <= 0.26f) {
                    if (!popupPreAttached && DialerInCallService.isIncomingRingingActive() && !isCallAnswered) {
                        popupPreAttached = FloatingCallPopupManager.showImmediateForReverseTakeover(
                            this@IncomingCallActivity,
                            CallPresentationCoordinator.activeSessionId,
                            callerDisplayName,
                            callerPhone,
                            callerPhotoUriStr,
                            initialAlpha = 0f
                        )
                    }
                    if (popupPreAttached) {
                        val crossT = ((0.26f - curP) / 0.26f).coerceIn(0f, 1f)
                        FloatingCallPopupManager.setReverseTakeoverAlpha(crossT)
                        callSurfaceContainer.alpha = (1f - crossT * 0.85f).coerceIn(0.15f, 1f)
                    }
                }
            },
            onCompleted = { gen, normal ->
                if (normal) {
                    completeReverseCollapseHandoff(collapseToken, gen, popupPreAttached)
                } else {
                    isClosingWithAnim = false
                    callSurfaceContainer.alpha = 1f
                }
            }
        )
        return true
    }

    private fun completeReverseCollapseHandoff(collapseToken: Long, gen: Long, alreadyAttached: Boolean) {
        if (isFinishing || isDestroyed) {
            isClosingWithAnim = false
            return
        }
        val controller = transitionController
        if (controller == null || controller.currentGeneration != gen) {
            isClosingWithAnim = false
            return
        }
        if (DialerInCallService.isIncomingRingingActive() && !isCallAnswered) {
            val attached = if (alreadyAttached && FloatingCallPopupManager.isShowing) {
                FloatingCallPopupManager.finalizeReverseTakeoverInteractive()
                true
            } else {
                FloatingCallPopupManager.showImmediateForReverseTakeover(
                    this,
                    CallPresentationCoordinator.activeSessionId,
                    callerDisplayName,
                    callerPhone,
                    callerPhotoUriStr,
                    initialAlpha = 1f
                )
            }
            if (attached) {
                CallPresentationCoordinator.completeCollapseToPopup(collapseToken)
                callSurfaceContainer.postOnAnimation {
                    if (transitionController?.currentGeneration == gen &&
                        CallPresentationCoordinator.state == CallUiState.INCOMING_POPUP_VISIBLE
                    ) {
                        skipFinishTransition = true
                        isClosingWithAnim = false
                        finish()
                    }
                }
                return
            }
        }
        if (alreadyAttached) {
            FloatingCallPopupManager.dismissImmediate("collapse_handoff_not_ringing", force = true)
        }
        callSurfaceContainer.alpha = 1f
        CallPresentationCoordinator.resetToIdleIfNotExiting("collapse_fallback")
        skipFinishTransition = false
        isClosingWithAnim = false
        finish()
    }

    private fun registerPlatformBackHandler() {
        onBackPressedDispatcher.addCallback(
            this,
            object : androidx.activity.OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    handleBackAction()
                }
            }
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val cb = OnBackInvokedCallback { handleBackAction() }
                onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb)
                backInvokedCallback = cb
            }
        }
    }

    private fun handleBackAction() {
        CallPresentationCoordinator.logEvent("BACK_RECEIVED", "state=${CallPresentationCoordinator.state}")
        if (isClosingWithAnim) return
        if (startReverseCollapseToPopup()) return

        val rootView = window?.decorView?.findViewById<View>(android.R.id.content)
        if (rootView != null) {
            isClosingWithAnim = true
            rootView.animate().cancel()
            rootView.pivotX = rootView.width * 0.5f
            rootView.pivotY = rootView.height * 0.08f
            rootView.animate()
                .alpha(0f)
                .scaleX(0.86f)
                .scaleY(0.86f)
                .translationY(-40f * resources.displayMetrics.density)
                .setDuration(220L)
                .setInterpolator(CallMotionTokens.secondaryEaseInOut)
                .withEndAction {
                    isClosingWithAnim = false
                    finish()
                }
                .start()
        } else {
            finish()
        }
    }

    private fun applyFluidOpeningAnimation() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, R.anim.call_open_enter, R.anim.call_close_exit)
                overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, R.anim.app_open_enter, R.anim.call_close_exit)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(R.anim.call_open_enter, R.anim.call_close_exit)
            }
        }
        val rootView = window?.decorView?.findViewById<View>(android.R.id.content) ?: return
        val isLockScreen = DialerInCallService.isDeviceLockedOrScreenOff(this)
        val fluidCurve = PathInterpolator(0.16f, 1.0f, 0.30f, 1.0f)
        rootView.animate().cancel()
        if (isLockScreen) {
            rootView.alpha = 0f
            rootView.scaleX = 0.94f
            rootView.scaleY = 0.94f
            rootView.translationY = 24f * resources.displayMetrics.density
            ivCallerPoster.animate().cancel()
            ivCallerPoster.scaleX = 1.12f
            ivCallerPoster.scaleY = 1.12f
            posterHeader.animate().cancel()
            posterHeader.alpha = 0f
            posterHeader.translationY = -26f * resources.displayMetrics.density
            incomingContainer.animate().cancel()
            incomingContainer.alpha = 0f
            incomingContainer.translationY = 52f * resources.displayMetrics.density
            rootView.post {
                rootView.pivotX = rootView.width / 2f
                rootView.pivotY = rootView.height / 2f
                rootView.animate()
                    .alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                    .setDuration(360L).setInterpolator(fluidCurve).start()
                ivCallerPoster.animate()
                    .scaleX(1.0f).scaleY(1.0f)
                    .setDuration(440L).setInterpolator(fluidCurve).start()
                posterHeader.animate()
                    .alpha(1f).translationY(0f)
                    .setStartDelay(55L).setDuration(340L).setInterpolator(fluidCurve).start()
                incomingContainer.animate()
                    .alpha(1f).translationY(0f)
                    .setStartDelay(95L).setDuration(360L).setInterpolator(fluidCurve).start()
            }
        } else {
            rootView.alpha = 0f
            rootView.scaleX = 0.78f
            rootView.scaleY = 0.78f
            rootView.translationY = -88f * resources.displayMetrics.density
            rootView.post {
                rootView.pivotX = rootView.width / 2f
                rootView.pivotY = rootView.height * 0.12f
                rootView.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .translationY(0f)
                    .setDuration(310L)
                    .setInterpolator(fluidCurve)
                    .start()
            }
        }
    }

    private fun syncWithAlreadyAnsweredCall() {
        val startMs = DialerInCallService.getCallStartMs()
        val realElapsed = if (startMs > 0L) ((System.currentTimeMillis() - startMs) / 1000L).toInt().coerceAtLeast(0) else elapsedSeconds
        isCallActive = true
        isCallAnswered = true
        elapsedSeconds = realElapsed
        isSpeakerOn = DialerInCallService.isSpeakerActive()
        isMuted = DialerInCallService.isMuteActive()
        incomingContainer.visibility = View.GONE
        inCallContainer.visibility = View.VISIBLE
        incomingDotAnimator?.cancel()
        incomingDot.visibility = View.GONE
        waveContainer.visibility = View.VISIBLE
        setCallControlsEnabled(true)
        updateStatusPillMood()
        updateActiveStatusText()
        startWaveAnimation()
        timerHandler.removeCallbacks(timerRunnable)
        timerHandler.postDelayed(timerRunnable, 1000L)
    }

    private fun enterRingingOutgoingState() {
        isCallActive = true
        isCallAnswered = false
        incomingContainer.visibility = View.GONE
        inCallContainer.visibility = View.VISIBLE
        incomingDot.visibility = View.VISIBLE
        waveContainer.visibility = View.GONE
        tvCallStatus.text = "RINGING..."
        glassStatusPill.setGlassTint(Color.parseColor("#0A84FF"), 0.28f)
        setCallControlsEnabled(false)

        glassStatusPill.setOnClickListener {
            if (!isCallAnswered && !isFromTelecom) {
                onCallAnswered()
            }
        }
    }

    private fun setCallControlsEnabled(enabled: Boolean) {
        val alphaVal = if (enabled) 1.0f else 0.38f
        val controls = listOf(btnMute, btnAddCall, btnVideo, btnHold, btnRecord)
        for (v in controls) {
            v.isEnabled = enabled
            v.animate().alpha(alphaVal).setDuration(180L).start()
        }
    }

    private fun onCallAnswered() {
        runOnUiThread {
            if (isCallAnswered) return@runOnUiThread
            isCallAnswered = true
            isCallActive = true
            elapsedSeconds = 0
            incomingDotAnimator?.cancel()
            incomingDot.visibility = View.GONE
            waveContainer.visibility = View.VISIBLE
            setCallControlsEnabled(true)
            updateStatusPillMood()
            updateActiveStatusText()
            startWaveAnimation()
            if (DialerPreferences.isVibrateOnConnectEnabled(this)) {
                TelecomHelper.vibrateShort(this, 35L)
            }
            timerHandler.removeCallbacks(timerRunnable)
            timerHandler.postDelayed(timerRunnable, 1000L)
        }
    }

    private fun onCallHoldChanged(holding: Boolean) {
        runOnUiThread {
            isOnHold = holding
            updateWaveformState()
            updateStatusPillMood()
            updateActiveStatusText()
        }
    }

    private fun onCallDisconnected() {
        runOnUiThread {
            if (transitionController?.isRunning == true ||
                CallPresentationCoordinator.state == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN ||
                CallPresentationCoordinator.state == CallUiState.COLLAPSING_TO_POPUP
            ) {
                transitionController?.cancel()
                FloatingCallPopupManager.dismissImmediate("call_disconnected_mid_transition", force = true)
            }
            stopRecordingIfActive()
            runCatching { findViewById<VideoView>(R.id.videoCallBackdrop)?.stopPlayback() }
            isCallActive = false
            isCallAnswered = false
            timerHandler.removeCallbacks(timerRunnable)
            finish()
        }
    }

    private fun startAmbientAnimations() {
        // Photo & Video kept 100% stable (no zoom-in / zoom-out animation)
        ivCallerPoster.scaleX = 1f
        ivCallerPoster.scaleY = 1f
        ivCallerPoster.translationY = 0f

        incomingDotAnimator = ObjectAnimator.ofFloat(incomingDot, "alpha", 0.25f, 1.0f).apply {
            duration = 750L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            start()
        }

        promptShimmerAnimator = ObjectAnimator.ofFloat(tvSlidePrompt, "alpha", 0.45f, 1.0f).apply {
            duration = 1200L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            start()
        }
    }

    private fun playEntranceChoreography() {
        posterHeader.alpha = 0f
        posterHeader.translationY = -36f
        posterHeader.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(420L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        incomingContainer.alpha = 0f
        incomingContainer.translationY = 72f
        incomingContainer.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(90L)
            .setDuration(460L)
            .setInterpolator(OvershootInterpolator(1.08f))
            .start()
    }

    private fun showToast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupIncomingInteractions() {
        val btnRemind = findViewById<LiquidGlassView>(R.id.btnRemind)
        val btnMessage = findViewById<LiquidGlassView>(R.id.btnMessage)
        val btnSilence = findViewById<LiquidGlassView>(R.id.btnSilence)
        val tvSilence = findViewById<TextView>(R.id.tvSilence)

        btnDeclineGlass.setOnClickListener { btn ->
            if (isClosingWithAnim) return@setOnClickListener
            isClosingWithAnim = true
            btn.isEnabled = false
            btn.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            if (isFromTelecom && !isPreviewMode) {
                DialerInCallService.disconnectCallFromUi("fullscreen_decline")
            }
            if (CallMotionTokens.isMotionDisabled(this)) {
                finish()
                return@setOnClickListener
            }
            callSurfaceContainer.animate().cancel()
            callSurfaceContainer.pivotX = callSurfaceContainer.width * 0.5f
            callSurfaceContainer.pivotY = callSurfaceContainer.height * 0.5f
            callSurfaceContainer.animate()
                .scaleX(0.94f)
                .scaleY(0.94f)
                .alpha(0f)
                .setDuration(240L)
                .setInterpolator(CallMotionTokens.secondaryEaseInOut)
                .withEndAction {
                    skipFinishTransition = true
                    finish()
                }
                .start()
        }

        var downRawX = 0f
        var maxSlide = 0f
        var hitThreshold = false

        slideAcceptThumb.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.parent.requestDisallowInterceptTouchEvent(true)
                    downRawX = event.rawX
                    maxSlide = (slideAnswerTrack.width - v.width - dp(14)).toFloat().coerceAtLeast(100f)
                    hitThreshold = false
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    v.animate().scaleX(1.06f).scaleY(1.06f).setDuration(90L).start()
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val clamped = (event.rawX - downRawX).coerceIn(0f, maxSlide)
                    v.translationX = clamped
                    val progress = (clamped / maxSlide).coerceIn(0f, 1f)
                    tvSlidePrompt.alpha = (1f - progress * 1.4f).coerceIn(0f, 1f)
                    slideAnswerTrack.setGlassTint(Color.parseColor("#30D158"), 0.18f + progress * 0.42f)

                    if (progress >= 0.72f && !hitThreshold) {
                        hitThreshold = true
                        v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val moved = abs(v.translationX)
                    val isComplete = moved >= maxSlide * 0.72f && event.actionMasked == MotionEvent.ACTION_UP

                    if (isComplete) {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        if (isPreviewMode) {
                            switchToInCallUi()
                        } else if (isFromTelecom) {
                            DialerInCallService.answerCall()
                            switchToInCallUi()
                        } else if (callerPhone.isNotEmpty()) {
                            TelecomHelper.placeCall(this, callerPhone)
                            finish()
                        } else {
                            switchToInCallUi()
                        }
                    } else {
                        v.animate()
                            .translationX(0f)
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(260L)
                            .setInterpolator(OvershootInterpolator(1.5f))
                            .start()
                        tvSlidePrompt.animate().alpha(1f).setDuration(200L).start()
                        slideAnswerTrack.setGlassTint(Color.parseColor("#30D158"), 0.18f)
                        if (moved < dp(12) && event.actionMasked == MotionEvent.ACTION_UP) {
                            showToast("Swipe right to answer")
                        }
                    }
                    true
                }

                else -> false
            }
        }

        btnRemind.setOnClickListener {
            bounceTap(it)
            if (!isPreviewMode && callerPhone.isNotBlank()) {
                CallReminderScheduler.scheduleReminder(
                    this,
                    callerDisplayName.ifBlank { callerPhone },
                    callerPhone,
                    60
                )
            }
            showToast("Reminder set for 1 hour")
        }

        btnMessage.setOnClickListener {
            bounceTap(it)
            toggleQuickReplySheet()
        }

        btnSilence.setOnClickListener {
            bounceTap(it)
            isSilenced = !isSilenced
            if (isSilenced) CustomRingtonePlayer.stop()
            btnSilence.setGlassTint(
                if (isSilenced) Color.parseColor("#FF9F0A") else Color.TRANSPARENT,
                if (isSilenced) 0.40f else 0f
            )
            tvSilence.text = if (isSilenced) "Silenced" else "Silence"
        }

        listOf(R.id.replyOption1, R.id.replyOption2, R.id.replyOption3).forEach { id ->
            findViewById<TextView>(id).setOnClickListener { v ->
                bounceTap(v)
                val msg = (v as TextView).text.toString()
                showToast("Sent: $msg")
                if (isFromTelecom && !isPreviewMode) {
                    val rejected = DialerInCallService.rejectWithMessage(msg)
                    if (!rejected) {
                        TelecomHelper.sendSms(this, callerPhone, msg)
                        DialerInCallService.disconnectCallFromUi("quick_reply")
                    }
                }
                finish()
            }
        }
    }

    private fun setupInCallInteractions() {
        val ivSpeaker = findViewById<ImageView>(R.id.ivSpeaker)
        val ivMute = findViewById<ImageView>(R.id.ivMute)
        val btnMore = findViewById<View>(R.id.btnMore)
        val btnEndCall = findViewById<View>(R.id.btnEndCall)
        val ivHold = findViewById<ImageView>(R.id.ivHold)
        val btnBluetooth = findViewById<View>(R.id.btnBluetooth)
        val ivBluetooth = findViewById<ImageView>(R.id.ivBluetooth)
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        btnSpeaker.setOnClickListener {
            bounceTap(it)
            isSpeakerOn = !isSpeakerOn
            runCatching {
                if (isFromTelecom && !isPreviewMode) {
                    DialerInCallService.setSpeakerEnabled(isSpeakerOn)
                }
                if (audioManager != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        if (isSpeakerOn) {
                            val speaker = audioManager.availableCommunicationDevices.firstOrNull {
                                it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                            }
                            if (speaker != null) {
                                audioManager.setCommunicationDevice(speaker)
                            }
                        } else {
                            audioManager.clearCommunicationDevice()
                        }
                    }
                    audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = isSpeakerOn
                }
            }
            btnSpeaker.setBackgroundResource(
                if (isSpeakerOn) R.drawable.bg_dock_btn_active else R.drawable.bg_dock_btn_idle
            )
            ivSpeaker.setColorFilter(if (isSpeakerOn) Color.BLACK else Color.WHITE)
            updateDockMoodTint()
        }

        btnMute.setOnClickListener {
            if (!isCallAnswered) return@setOnClickListener
            bounceTap(it)
            isMuted = !isMuted
            runCatching {
                if (isFromTelecom && !isPreviewMode) DialerInCallService.setMutedEnabled(isMuted)
                audioManager?.isMicrophoneMute = isMuted
            }
            btnMute.setBackgroundResource(
                if (isMuted) R.drawable.bg_dock_btn_active else R.drawable.bg_dock_btn_idle
            )
            ivMute.setColorFilter(if (isMuted) Color.BLACK else Color.WHITE)
            updateWaveformState()
            updateStatusPillMood()
            updateActiveStatusText()
        }

        btnMore.setOnClickListener {
            bounceTap(it)
            toggleExpandableSheet()
        }

        btnEndCall.setOnClickListener {
            bounceTap(it)
            stopRecordingIfActive()
            if (isFromTelecom && !isPreviewMode) {
                DialerInCallService.disconnectCallFromUi("fullscreen_end")
            }
            isCallActive = false
            isCallAnswered = false
            timerHandler.removeCallbacks(timerRunnable)
            showToast("Call Ended")
            finish()
        }

        btnRecord.setOnClickListener {
            if (!isCallAnswered) return@setOnClickListener
            bounceTap(it)
            toggleCallRecording()
        }

        btnHold.setOnClickListener {
            if (!isCallAnswered) return@setOnClickListener
            bounceTap(it)
            isOnHold = !isOnHold
            if (isFromTelecom && !isPreviewMode) DialerInCallService.setHold(isOnHold)
            btnHold.setBackgroundResource(
                if (isOnHold) R.drawable.bg_dock_btn_hold else R.drawable.bg_dock_btn_idle
            )
            ivHold.setColorFilter(if (isOnHold) Color.BLACK else Color.WHITE)
            posterScrim.animate().alpha(if (isOnHold) 1.0f else 0.85f).setDuration(240L).start()
            posterHeader.animate().alpha(if (isOnHold) 0.72f else 1.0f).setDuration(240L).start()
            expandableGlassSheet.setGlassTint(
                if (isOnHold) Color.parseColor("#FF9F0A") else Color.TRANSPARENT,
                if (isOnHold) 0.18f else 0f
            )
            updateWaveformState()
            updateStatusPillMood()
            updateActiveStatusText()
        }

        btnBluetooth.setOnClickListener {
            bounceTap(it)
            isBluetoothOn = !isBluetoothOn
            if (isFromTelecom && !isPreviewMode) DialerInCallService.setBluetoothEnabled(isBluetoothOn)
            btnBluetooth.setBackgroundResource(
                if (isBluetoothOn) R.drawable.bg_dock_btn_active else R.drawable.bg_dock_btn_idle
            )
            ivBluetooth.setColorFilter(if (isBluetoothOn) Color.BLACK else Color.WHITE)
        }

        btnVideo.setOnClickListener {
            if (!isCallAnswered) return@setOnClickListener
            bounceTap(it)
            isVideoMode = !isVideoMode
            btnVideo.setBackgroundResource(
                if (isVideoMode) R.drawable.bg_dock_btn_active else R.drawable.bg_dock_btn_idle
            )
            updateDockMoodTint()
            showToast(if (isVideoMode) "Video Call Mode On" else "Audio Call Mode")
        }

        findViewById<View>(R.id.btnKeypad).setOnClickListener {
            bounceTap(it)
            showKeypadInSheet(true)
        }

        findViewById<View>(R.id.btnKeypadBack).setOnClickListener {
            bounceTap(it)
            showKeypadInSheet(false)
        }

        findViewById<View>(R.id.btnKeypadBackspace).setOnClickListener {
            bounceTap(it)
            val current = tvDialedDigits.text.toString()
            if (current.isNotEmpty()) {
                tvDialedDigits.text = current.dropLast(1)
            }
        }

        btnAddCall.setOnClickListener {
            if (!isCallAnswered) return@setOnClickListener
            bounceTap(it)
            startActivity(Intent(this, DialerAppActivity::class.java))
        }
    }

    private fun toggleCallRecording() {
        if (isRecording) {
            stopRecordingIfActive()
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_RECORD_AUDIO)
            return
        }
        startRecording()
    }

    private fun startRecording() {
        val started = callRecorder.start(this, callerPhone)
        if (started) {
            isRecording = true
            btnRecord.setBackgroundResource(R.drawable.bg_dock_btn_hold)
            ivRecord.setColorFilter(Color.BLACK)
            tvRecord.text = "Recording"
            showToast("Recording started")
        } else {
            isRecording = false
            showToast("Unable to start recording")
        }
    }

    private fun stopRecordingIfActive() {
        if (!isRecording) return
        callRecorder.stop()
        isRecording = false
        btnRecord.setBackgroundResource(R.drawable.bg_dock_btn_idle)
        ivRecord.setColorFilter(Color.WHITE)
        tvRecord.text = "Record"
        showToast("Recording saved")
    }

    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        @Suppress("DEPRECATION")
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_RECORD_AUDIO &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            startRecording()
        }
    }

    private fun updateDockMoodTint() {
        when {
            isVideoMode -> inCallGlassDock.setGlassTint(Color.parseColor("#AF52DE"), 0.24f)
            isSpeakerOn -> inCallGlassDock.setGlassTint(Color.parseColor("#0A84FF"), 0.22f)
            else -> inCallGlassDock.setGlassTint(Color.TRANSPARENT, 0f)
        }
    }

    private fun updateStatusPillMood() {
        when {
            isOnHold -> glassStatusPill.setGlassTint(Color.parseColor("#FF9F0A"), 0.36f)
            isMuted -> glassStatusPill.setGlassTint(Color.parseColor("#FF453A"), 0.34f)
            else -> glassStatusPill.setGlassTint(Color.parseColor("#30D158"), 0.24f)
        }
    }

    private fun updateWaveformState() {
        val paused = isMuted || isOnHold
        waveContainer.animate().alpha(if (paused) 0.25f else 1.0f).setDuration(180L).start()
        if (paused) waveAnimator?.pause() else waveAnimator?.resume()
    }

    private fun buildDtmfKeypad() {
        val grid = findViewById<GridLayout>(R.id.dtmfGrid)
        grid.removeAllViews()

        val keys = listOf(
            Triple("1", "", ToneGenerator.TONE_DTMF_1),
            Triple("2", "ABC", ToneGenerator.TONE_DTMF_2),
            Triple("3", "DEF", ToneGenerator.TONE_DTMF_3),
            Triple("4", "GHI", ToneGenerator.TONE_DTMF_4),
            Triple("5", "JKL", ToneGenerator.TONE_DTMF_5),
            Triple("6", "MNO", ToneGenerator.TONE_DTMF_6),
            Triple("7", "PQRS", ToneGenerator.TONE_DTMF_7),
            Triple("8", "TUV", ToneGenerator.TONE_DTMF_8),
            Triple("9", "WXYZ", ToneGenerator.TONE_DTMF_9),
            Triple("*", "", ToneGenerator.TONE_DTMF_S),
            Triple("0", "+", ToneGenerator.TONE_DTMF_0),
            Triple("#", "", ToneGenerator.TONE_DTMF_P)
        )
        val sizePx = dp(60)
        val marginPx = dp(8)

        keys.forEach { (digit, letters, tone) ->
            val keyLayout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.bg_dock_btn_idle)
                isClickable = true
                isFocusable = true
                layoutParams = GridLayout.LayoutParams().apply {
                    width = sizePx
                    height = sizePx
                    setMargins(marginPx, marginPx / 2, marginPx, marginPx / 2)
                }

                addView(TextView(context).apply {
                    text = digit
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                })

                if (letters.isNotEmpty()) {
                    addView(TextView(context).apply {
                        text = letters
                        setTextColor(Color.parseColor("#99FFFFFF"))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f)
                        letterSpacing = 0.08f
                        gravity = Gravity.CENTER
                        includeFontPadding = false
                    })
                }

                setOnClickListener { v ->
                    bounceTap(v)
                    tvDialedDigits.append(digit)
                    toneGenerator?.startTone(tone, 110)
                    if (isFromTelecom && !isPreviewMode) {
                        DialerInCallService.playDtmfDigit(digit[0])
                    }
                }
            }
            grid.addView(keyLayout)
        }
    }

    private fun showKeypadInSheet(show: Boolean) {
        if (show) {
            sheetControlsGrid.visibility = View.GONE
            sheetKeypadPanel.alpha = 0f
            sheetKeypadPanel.visibility = View.VISIBLE
            sheetKeypadPanel.animate().alpha(1f).setDuration(200L).start()
        } else {
            sheetKeypadPanel.visibility = View.GONE
            sheetControlsGrid.alpha = 0f
            sheetControlsGrid.visibility = View.VISIBLE
            sheetControlsGrid.animate().alpha(1f).setDuration(200L).start()
        }
    }

    private fun toggleQuickReplySheet() {
        isQuickReplyOpen = !isQuickReplyOpen
        if (isQuickReplyOpen) {
            quickReplyGlassSheet.visibility = View.VISIBLE
            quickReplyGlassSheet.alpha = 0f
            quickReplyGlassSheet.translationY = 42f
            quickReplyGlassSheet.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(250L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        } else {
            quickReplyGlassSheet.animate()
                .alpha(0f)
                .translationY(42f)
                .setDuration(180L)
                .withEndAction { quickReplyGlassSheet.visibility = View.GONE }
                .start()
        }
    }

    private fun switchToInCallUi() {
        if (isCallAnswered) return
        incomingDotAnimator?.cancel()
        promptShimmerAnimator?.cancel()
        isCallActive = true
        isCallAnswered = true
        elapsedSeconds = 0
        incomingDot.visibility = View.GONE
        waveContainer.visibility = View.VISIBLE
        setCallControlsEnabled(true)
        updateStatusPillMood()
        updateActiveStatusText()
        startWaveAnimation()

        incomingContainer.animate()
            .alpha(0f)
            .translationY(40f)
            .setDuration(210L)
            .withEndAction {
                incomingContainer.visibility = View.GONE
                inCallContainer.alpha = 0f
                inCallContainer.translationY = 48f
                inCallContainer.visibility = View.VISIBLE
                inCallContainer.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(300L)
                    .setInterpolator(OvershootInterpolator(1.05f))
                    .start()
            }
            .start()

        timerHandler.postDelayed(timerRunnable, 1000L)
    }

    private fun toggleExpandableSheet() {
        isSheetExpanded = !isSheetExpanded
        ivMore.animate()
            .rotation(if (isSheetExpanded) 180f else 0f)
            .setDuration(220L)
            .start()

        if (isSheetExpanded) {
            expandableGlassSheet.visibility = View.VISIBLE
            expandableGlassSheet.alpha = 0f
            expandableGlassSheet.translationY = 52f
            expandableGlassSheet.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(270L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        } else {
            expandableGlassSheet.animate()
                .alpha(0f)
                .translationY(52f)
                .setDuration(200L)
                .withEndAction {
                    expandableGlassSheet.visibility = View.GONE
                    showKeypadInSheet(false)
                }
                .start()
        }
    }

    private fun updateActiveStatusText() {
        if (!isCallAnswered) {
            tvCallStatus.text = "RINGING..."
            return
        }
        if (isOnHold) {
            tvCallStatus.text = "ON HOLD"
            return
        }
        val mins = elapsedSeconds / 60
        val secs = elapsedSeconds % 60
        val timeStr = String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
        tvCallStatus.text = if (isMuted) "MUTED • $timeStr" else timeStr
    }

    private fun startWaveAnimation() {
        val bars = listOf(
            findViewById<View>(R.id.waveBar1) to 320L,
            findViewById<View>(R.id.waveBar2) to 460L,
            findViewById<View>(R.id.waveBar3) to 370L,
            findViewById<View>(R.id.waveBar4) to 510L
        )
        val anims = bars.map { (view, dur) ->
            ObjectAnimator.ofFloat(view, "scaleY", 0.3f, 1.4f).apply {
                duration = dur
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
            }
        }
        waveAnimator = AnimatorSet().apply {
            playTogether(anims)
            start()
        }
    }

    private fun bounceTap(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        view.animate()
            .scaleX(0.89f)
            .scaleY(0.89f)
            .setDuration(75L)
            .withEndAction {
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(160L)
                    .setInterpolator(OvershootInterpolator(2.1f))
                    .start()
            }
            .start()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    override fun onStop() {
        super.onStop()
        posterAnimator?.pause()
        incomingDotAnimator?.pause()
        promptShimmerAnimator?.pause()
        waveAnimator?.pause()
        isClosingWithAnim = false
        transitionController?.dispose()
        transitionController = null
        if (activeInstanceRef?.get() === this) activeInstanceRef = null
        callSurfaceContainer.clipToOutline = false
        callSurfaceContainer.outlineProvider = ViewOutlineProvider.BACKGROUND
        callTransitionScrim.visibility = View.GONE
        callLowerBorderGlow.visibility = View.GONE
        window?.decorView?.findViewById<View>(android.R.id.content)?.let { rv ->
            rv.animate().cancel()
            rv.alpha = 1f
            rv.scaleX = 1f
            rv.scaleY = 1f
            rv.translationY = 0f
        }
    }

    override fun onResume() {
        super.onResume()
        posterAnimator?.resume()
        incomingDotAnimator?.resume()
        promptShimmerAnimator?.resume()
        if (isCallAnswered) waveAnimator?.resume()
        isClosingWithAnim = false
        isUiVisible = true
        CallPresentationCoordinator.log("IncomingCallActivity.onResume seamless=$isSeamlessPopupExpandPending")
        if (!isSeamlessPopupExpandPending && CallPresentationCoordinator.state != CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
            FloatingCallPopupManager.dismissImmediate("activity_onResume")
            if (!isCallAnswered && DialerInCallService.hasActiveLiveCall() && !isPreviewMode) {
                CallPresentationCoordinator.transitionTo(CallUiState.FULLSCREEN_INCOMING, "activity_onResume")
            }
        }
        applyCallWallpaperBrightness()
        if (needsFluidOpenAnim) {
            needsFluidOpenAnim = false
            val stNow = CallPresentationCoordinator.state
            if (!isSeamlessPopupExpandPending &&
                stNow != CallUiState.POPUP_EXPANDING_TO_FULLSCREEN &&
                stNow != CallUiState.COLLAPSING_TO_POPUP
            ) {
                applyFluidOpeningAnimation()
            }
        }
        if (DialerInCallService.isCurrentlyAnswered() && !isPreviewMode) {
            syncWithAlreadyAnsweredCall()
            DialerInCallService.refreshNotificationFromUi(this)
        } else if (!isCallAnswered && !isPreviewMode) {
            CallNotificationManager.cancel(this)
        } else if (!isPreviewMode) {
            DialerInCallService.refreshNotificationFromUi(this)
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

    override fun onPause() {
        super.onPause()
        isUiVisible = false
        needsFluidOpenAnim = true
        val st = CallPresentationCoordinator.state
        CallPresentationCoordinator.log("IncomingCallActivity.onPause finishing=$isFinishing state=$st")
        if (st == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN ||
            st == CallUiState.COLLAPSING_TO_POPUP ||
            st == CallUiState.INCOMING_POPUP_VISIBLE
        ) return
        if (!isFinishing && !isClosingWithAnim && DialerInCallService.hasActiveLiveCall() && !isPreviewMode) {
            DialerInCallService.refreshNotificationFromUi(this)
        } else if (!CallPresentationCoordinator.isActionOrExitInProgress()) {
            FloatingCallPopupManager.dismissImmediate("activity_onPause_ending")
        }
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (backInvokedCallback as? OnBackInvokedCallback)?.let { cb ->
                runCatching { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(cb) }
            }
            backInvokedCallback = null
        }
        isUiVisible = false
        stopRecordingIfActive()
        isCallActive = false
        isCallAnswered = false
        transitionController?.cancel()
        if (activeInstanceRef?.get() === this) {
            activeInstanceRef = null
        }
        CallPresentationCoordinator.stopFramePacingMonitor()
        timerHandler.removeCallbacks(timerRunnable)
        posterAnimator?.cancel()
        incomingDotAnimator?.cancel()
        promptShimmerAnimator?.cancel()
        waveAnimator?.cancel()
        toneGenerator?.release()
        super.onDestroy()
    }

    private fun applyCustomCallBackdrop() {
        val videoView = findViewById<VideoView>(R.id.videoCallBackdrop)
        val uriStr = DialerPreferences.getCallBgUri(this)
        if (uriStr.isNullOrBlank()) {
            videoView?.visibility = View.GONE
            ivCallerPoster.visibility = View.VISIBLE
            applyCallWallpaperBrightness()
            return
        }
        val uri = Uri.parse(uriStr)
        if (DialerPreferences.isCallBgVideo(this)) {
            try {
                ivCallerPoster.visibility = View.GONE
                videoView.visibility = View.VISIBLE
                videoView.setVideoURI(uri)
                videoView.setOnPreparedListener { mp ->
                    mp.isLooping = true
                    mp.setVolume(0f, 0f)
                    videoView.start()
                }
                videoView.setOnErrorListener { _, _, _ ->
                    videoView.visibility = View.GONE
                    ivCallerPoster.visibility = View.VISIBLE
                    true
                }
            } catch (_: Exception) {
                videoView?.visibility = View.GONE
                ivCallerPoster.visibility = View.VISIBLE
            }
        } else {
            try {
                videoView?.visibility = View.GONE
                ivCallerPoster.visibility = View.VISIBLE
                ivCallerPoster.setImageURI(uri)
            } catch (_: Exception) {
            }
        }
        applyCallWallpaperBrightness()
    }

    private fun applyCallWallpaperBrightness() {
        val pct = DialerPreferences.getCallBgBrightness(this)
        val scale = (pct / 100f).coerceIn(0.4f, 1.8f)
        val lift = if (pct > 100) (pct - 100) * 0.65f else 0f
        val cm = ColorMatrix(
            floatArrayOf(
                scale, 0f, 0f, 0f, lift,
                0f, scale, 0f, 0f, lift,
                0f, 0f, scale, 0f, lift,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ivCallerPoster.colorFilter = ColorMatrixColorFilter(cm)
        val scrim = findViewById<View>(R.id.posterScrim)
        if (scrim != null) {
            val scrimAlpha = when {
                pct >= 150 -> 0.08f
                pct > 100 -> 0.65f - ((pct - 100) / 50f) * 0.57f
                else -> 0.65f + ((100 - pct) / 60f) * 0.35f
            }.coerceIn(0.05f, 1.0f)
            scrim.alpha = scrimAlpha
        }
    }

    companion object {
        private const val REQ_RECORD_AUDIO = 2001
        const val EXTRA_NAME = "extra_call_name"
        const val EXTRA_PHONE = "extra_call_phone"
        const val EXTRA_PHOTO_URI = "extra_call_photo_uri"
        const val EXTRA_MODE = "extra_call_mode"
        const val EXTRA_FROM_TELECOM = "extra_from_telecom"
        const val EXTRA_FROM_POPUP = "extra_from_popup"
        const val EXTRA_PREVIEW_MODE = "extra_preview_mode"
        const val EXTRA_TRANSITION_TOKEN = "extra_transition_token"
        const val EXTRA_POPUP_LEFT = "extra_popup_left"
        const val EXTRA_POPUP_TOP = "extra_popup_top"
        const val EXTRA_POPUP_WIDTH = "extra_popup_width"
        const val EXTRA_POPUP_HEIGHT = "extra_popup_height"
        const val MODE_INCOMING = "INCOMING"
        const val MODE_OUTGOING = "OUTGOING"

        @Volatile var isUiVisible: Boolean = false
        @Volatile private var activeInstanceRef: WeakReference<IncomingCallActivity>? = null

        fun tryRetargetActiveCollapseToExtend(): Boolean {
            val act = activeInstanceRef?.get() ?: return false
            if (act.isFinishing || act.isDestroyed) return false
            return act.retargetCollapseBackToFullScreen()
        }
    }
}
