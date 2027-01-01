package com.my.dialer

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Outline
import android.graphics.RectF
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
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.liquidglass.LiquidGlassView
import com.my.dialer.data.ActiveCallSnapshot
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.DialerPreferences
import com.my.dialer.data.ImageLoader
import com.my.dialer.telecom.CallMotionTokens
import com.my.dialer.telecom.CallNotificationManager
import com.my.dialer.telecom.CallPresentationCoordinator
import com.my.dialer.telecom.CallRecorder
import com.my.dialer.telecom.CallReminderScheduler
import com.my.dialer.telecom.CallUiState
import com.my.dialer.telecom.CustomRingtonePlayer
import com.my.dialer.telecom.DialerInCallService
import com.my.dialer.telecom.FloatingCallPopupManager
import com.my.dialer.telecom.TelecomHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Native Android View Incoming & Active Call Activity powered by QWEA0/Liquid-Glass-Android v2.0.11.
 * Keeps the exact NewProject20 layout with luminous ruby-crimson Decline/End & emerald-jade Start/Answer
 * Liquid Glass, sensor-driven specular highlights, physical dispersion, dual sonar rings, sequential
 * chevrons, staggered spring entrance, and silky Popup <-> Fullscreen shared-geometry morphing.
 */
class IncomingCallActivity : ComponentActivity() {
    private val recorder = CallRecorder()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var extraName = ""
    private var extraPhone = ""
    private var extraPhotoUri: String? = null
    private var extraMode = MODE_INCOMING
    private var fromTelecom = false
    private var isFromPopup = false
    private var isCollapsingToPopup = false
    private var isPreviewCall = false
    private var previewActiveMode = false
    private var popupStartRect: RectF? = null
    private var transitionToken = 0L
    private var skipFinishTransition = false
    private var sawLiveCall = false

    private var isSilenced = false
    private var isRecording = false
    private var isVideoMode = false
    private var isSheetExpanded = false
    private var isQuickReplyOpen = false
    private var isCallUiActiveMode = false
    private var currentSnapshot: ActiveCallSnapshot? = null
    private var elapsedSeconds = 0L
    private var dtmfBuffer = ""

    // View references
    private lateinit var morphDimScrim: View
    private lateinit var callMorphSurface: FrameLayout
    private lateinit var callMorphEdgeSweep: View
    private lateinit var callContentRoot: View
    private lateinit var ivCallerPoster: ImageView
    private lateinit var vvCallerVideo: VideoView
    private lateinit var posterHeader: LinearLayout
    private lateinit var glassStatusPill: LiquidGlassView
    private lateinit var incomingDot: View
    private lateinit var waveContainer: LinearLayout
    private lateinit var tvCallStatus: TextView
    private lateinit var tvCallerName: TextView
    private lateinit var tvCallerNumber: TextView
    private lateinit var incomingContainer: LinearLayout
    private lateinit var utilityPillsRow: LinearLayout
    private lateinit var splitActionBar: LinearLayout
    private lateinit var quickReplyGlassSheet: LiquidGlassView
    private lateinit var btnRemind: LiquidGlassView
    private lateinit var btnMessage: LiquidGlassView
    private lateinit var btnSilence: LiquidGlassView
    private lateinit var tvSilence: TextView
    private lateinit var btnDeclineGlass: LiquidGlassView
    private lateinit var declineHaloRing: View
    private lateinit var slideAnswerTrack: LiquidGlassView
    private lateinit var slideGlowFill: View
    private lateinit var llSlidePrompt: View
    private lateinit var chev1: TextView
    private lateinit var chev2: TextView
    private lateinit var chev3: TextView
    private lateinit var sonarRing1: View
    private lateinit var sonarRing2: View
    private lateinit var slideAcceptThumb: View
    private lateinit var ivAcceptIcon: ImageView
    private lateinit var inCallContainer: LinearLayout
    private lateinit var expandableGlassSheet: LiquidGlassView
    private lateinit var sheetControlsGrid: LinearLayout
    private lateinit var sheetKeypadPanel: LinearLayout
    private lateinit var tvDialedDigits: TextView
    private lateinit var inCallGlassDock: LiquidGlassView
    private lateinit var btnSpeaker: View
    private lateinit var ivSpeaker: ImageView
    private lateinit var btnMute: View
    private lateinit var ivMute: ImageView
    private lateinit var btnMore: View
    private lateinit var ivMore: ImageView
    private lateinit var btnEndCall: View
    private lateinit var endHaloRing: View
    private lateinit var btnHold: View
    private lateinit var ivHold: ImageView
    private lateinit var tvHoldLabel: TextView
    private lateinit var btnBluetooth: View
    private lateinit var ivBluetooth: ImageView
    private lateinit var btnVideo: View
    private lateinit var btnRecord: View
    private lateinit var ivRecord: ImageView
    private lateinit var tvRecordLabel: TextView
    private lateinit var callToastPill: LiquidGlassView
    private lateinit var tvCallToast: TextView

    // Active animators
    private val ambientAnimators = mutableListOf<Animator>()
    private var morphAnimator: ValueAnimator? = null
    private var waveAnimSet: AnimatorSet? = null
    private var isDraggingThumb = false
    private val toastHideRunnable = Runnable {
        callToastPill.animate().alpha(0f).translationY(dp(12).toFloat()).setDuration(180L).withEndAction {
            callToastPill.visibility = View.GONE
        }.start()
    }
    private val timerRunnable = object : Runnable {
        override fun run() {
            val snap = currentSnapshot
            val active = (isPreviewCall && previewActiveMode) || (snap?.isActive == true && !snap.isOnHold)
            if (active) {
                val base = snap?.callStartMs?.takeIf { it > 0L } ?: (System.currentTimeMillis() - elapsedSeconds * 1000L)
                elapsedSeconds = ((System.currentTimeMillis() - base) / 1000L).coerceAtLeast(0L)
                renderStatusPill(snap)
            }
            if (isCallUiActiveMode && !isFinishing) {
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    private val recordAudioLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCallRecording() else showToast("Microphone permission required to record")
    }

    private val morphClipRect = RectF()
    private var morphClipRadius = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT

        readExtras(intent)
        if (isFromPopup) {
            applyOpenTransition(0, 0)
        } else {
            applyOpenTransition(R.anim.call_open_enter, 0)
            if (CallPresentationCoordinator.state != CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
                FloatingCallPopupManager.dismissImmediate()
            }
        }

        setContentView(R.layout.activity_incoming_call)
        bindViews()
        applySafeInsets()
        configureQweaLiquidGlass()
        loadCallerMedia()
        renderCallerHeader(null)
        setupIncomingInteractions()
        setupInCallInteractions()
        buildDtmfKeypad()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = triggerCollapseOrFinish()
        })

        // Observe live Telecom state
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                DialerInCallService.activeCall.collect { snap ->
                    currentSnapshot = snap
                    if (snap != null) {
                        sawLiveCall = true
                        extraName = snap.name.ifBlank { extraName }
                        extraPhone = snap.phone.ifBlank { extraPhone }
                        if (!snap.photoUri.isNullOrBlank() && snap.photoUri != extraPhotoUri) {
                            extraPhotoUri = snap.photoUri
                            loadCallerMedia()
                        }
                        renderCallerHeader(snap)
                        renderStatusPill(snap)
                        syncModeAndButtons(snap)
                    } else if (sawLiveCall && !isFinishing && !isPreviewCall) {
                        stopRecordingQuietly()
                        finish()
                    }
                }
            }
        }

        startAmbientAnimations()
        if (isFromPopup) {
            runPopupExpandMorph()
        } else {
            playEntranceChoreography()
        }

        if (extraMode == MODE_OUTGOING) {
            switchToInCallUi(animate = false)
        }
    }

    private fun bindViews() {
        morphDimScrim = findViewById(R.id.morphDimScrim)
        callMorphSurface = findViewById(R.id.callMorphSurface)
        callMorphEdgeSweep = findViewById(R.id.callMorphEdgeSweep)
        callContentRoot = findViewById(R.id.callContentRoot)
        ivCallerPoster = findViewById(R.id.ivCallerPoster)
        vvCallerVideo = findViewById(R.id.vvCallerVideo)
        posterHeader = findViewById(R.id.posterHeader)
        glassStatusPill = findViewById(R.id.glassStatusPill)
        incomingDot = findViewById(R.id.incomingDot)
        waveContainer = findViewById(R.id.waveContainer)
        tvCallStatus = findViewById(R.id.tvCallStatus)
        tvCallerName = findViewById(R.id.tvCallerName)
        tvCallerNumber = findViewById(R.id.tvCallerNumber)
        incomingContainer = findViewById(R.id.incomingContainer)
        utilityPillsRow = findViewById(R.id.utilityPillsRow)
        splitActionBar = findViewById(R.id.splitActionBar)
        quickReplyGlassSheet = findViewById(R.id.quickReplyGlassSheet)
        btnRemind = findViewById(R.id.btnRemind)
        btnMessage = findViewById(R.id.btnMessage)
        btnSilence = findViewById(R.id.btnSilence)
        tvSilence = findViewById(R.id.tvSilence)
        btnDeclineGlass = findViewById(R.id.btnDeclineGlass)
        declineHaloRing = findViewById(R.id.declineHaloRing)
        slideAnswerTrack = findViewById(R.id.slideAnswerTrack)
        slideGlowFill = findViewById(R.id.slideGlowFill)
        llSlidePrompt = findViewById(R.id.llSlidePrompt)
        chev1 = findViewById(R.id.chev1)
        chev2 = findViewById(R.id.chev2)
        chev3 = findViewById(R.id.chev3)
        sonarRing1 = findViewById(R.id.sonarRing1)
        sonarRing2 = findViewById(R.id.sonarRing2)
        slideAcceptThumb = findViewById(R.id.slideAcceptThumb)
        ivAcceptIcon = findViewById(R.id.ivAcceptIcon)
        inCallContainer = findViewById(R.id.inCallContainer)
        expandableGlassSheet = findViewById(R.id.expandableGlassSheet)
        sheetControlsGrid = findViewById(R.id.sheetControlsGrid)
        sheetKeypadPanel = findViewById(R.id.sheetKeypadPanel)
        tvDialedDigits = findViewById(R.id.tvDialedDigits)
        inCallGlassDock = findViewById(R.id.inCallGlassDock)
        btnSpeaker = findViewById(R.id.btnSpeaker)
        ivSpeaker = findViewById(R.id.ivSpeaker)
        btnMute = findViewById(R.id.btnMute)
        ivMute = findViewById(R.id.ivMute)
        btnMore = findViewById(R.id.btnMore)
        ivMore = findViewById(R.id.ivMore)
        btnEndCall = findViewById(R.id.btnEndCall)
        endHaloRing = findViewById(R.id.endHaloRing)
        btnHold = findViewById(R.id.btnHold)
        ivHold = findViewById(R.id.ivHold)
        tvHoldLabel = findViewById(R.id.tvHoldLabel)
        btnBluetooth = findViewById(R.id.btnBluetooth)
        ivBluetooth = findViewById(R.id.ivBluetooth)
        btnVideo = findViewById(R.id.btnVideo)
        btnRecord = findViewById(R.id.btnRecord)
        ivRecord = findViewById(R.id.ivRecord)
        tvRecordLabel = findViewById(R.id.tvRecordLabel)
        callToastPill = findViewById(R.id.callToastPill)
        tvCallToast = findViewById(R.id.tvCallToast)

        // Populate user-saved quick replies
        val replies = DialerPreferences.getQuickReplies(this)
        listOf(R.id.replyOption1, R.id.replyOption2, R.id.replyOption3).forEachIndexed { i, id ->
            val tv = findViewById<TextView>(id)
            replies.getOrNull(i)?.let { tv.text = it }
        }
    }

    private fun applySafeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(callContentRoot) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(dp(20), bars.top + dp(24), dp(20), bars.bottom + dp(28))
            insets
        }
    }

    private fun configureQweaLiquidGlass() {
        val pressables = listOf(
            glassStatusPill, btnRemind, btnMessage, btnSilence,
            btnDeclineGlass, quickReplyGlassSheet, inCallGlassDock, expandableGlassSheet
        )
        pressables.forEach { glass ->
            glass.enableDynamicBackground = true
            glass.enableSensorHighlight = true
            glass.enablePressEffect = true
            glass.pressScale = 1.055f
            glass.refractionFalloff = 2.0f
            glass.dispersionStrength = 0.18f
            glass.collectFrameStats = false
        }

        // Vivid ruby-crimson tint on Decline orb
        btnDeclineGlass.setGlassTint(Color.parseColor("#FF2442"), 0.68f)

        // Vibrant emerald track without parent press-scaling so thumb slide is frictionless
        slideAnswerTrack.enableDynamicBackground = true
        slideAnswerTrack.enableSensorHighlight = true
        slideAnswerTrack.enablePressEffect = false
        slideAnswerTrack.refractionFalloff = 2.0f
        slideAnswerTrack.dispersionStrength = 0.18f
        slideAnswerTrack.collectFrameStats = false
        slideAnswerTrack.setGlassTint(Color.parseColor("#1DE569"), 0.28f)
    }

    private fun loadCallerMedia() {
        val customUri = DialerPreferences.getCallBgUri(this)
        val isVideo = customUri != null && DialerPreferences.isCallBgVideo(this)
        val brightness = DialerPreferences.getCallBgBrightness(this)
        val bScale = (brightness / 100f).coerceIn(0.4f, 1.8f)
        val lift = if (brightness > 100) (brightness - 100) * 0.65f else 0f
        ivCallerPoster.colorFilter = ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    bScale, 0f, 0f, 0f, lift,
                    0f, bScale, 0f, 0f, lift,
                    0f, 0f, bScale, 0f, lift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )

        if (!customUri.isNullOrBlank() && isVideo) {
            ivCallerPoster.visibility = View.GONE
            vvCallerVideo.visibility = View.VISIBLE
            runCatching {
                vvCallerVideo.setOnPreparedListener { mp ->
                    mp.isLooping = true
                    mp.setVolume(0f, 0f)
                    mp.start()
                }
                vvCallerVideo.setOnErrorListener { _, _, _ ->
                    vvCallerVideo.visibility = View.GONE
                    ivCallerPoster.visibility = View.VISIBLE
                    true
                }
                vvCallerVideo.setVideoURI(Uri.parse(customUri))
            }
            return
        }

        vvCallerVideo.visibility = View.GONE
        ivCallerPoster.visibility = View.VISIBLE
        val targetUri = customUri ?: extraPhotoUri
        if (targetUri.isNullOrBlank()) {
            ivCallerPoster.setImageResource(R.drawable.caller_poster)
        } else {
            lifecycleScope.launch {
                val bmp = withContext(Dispatchers.IO) { ImageLoader.loadDownsampled(this@IncomingCallActivity, targetUri, 1280) }
                if (bmp != null && !bmp.isRecycled) ivCallerPoster.setImageBitmap(bmp)
                else ivCallerPoster.setImageResource(R.drawable.caller_poster)
            }
        }
    }

    private fun renderCallerHeader(snap: ActiveCallSnapshot?) {
        val rawName = snap?.name?.ifBlank { extraName } ?: extraName
        val rawPhone = snap?.phone?.ifBlank { extraPhone } ?: extraPhone
        val title = if (rawName.isNotBlank() && rawName != rawPhone) rawName else {
            if (rawPhone.isNotBlank()) DialerFormatter.formatForDisplay(rawPhone) else "Unknown Caller"
        }
        tvCallerName.text = title
        val sizeSp = when {
            title.length > 18 -> 34f
            title.length > 12 -> 42f
            else -> 50f
        }
        tvCallerName.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        tvCallerNumber.text = if (rawPhone.isNotBlank()) "${DialerFormatter.formatForDisplay(rawPhone)} • Mobile" else "Mobile • HD Voice"
    }

    private fun renderStatusPill(snap: ActiveCallSnapshot?) {
        when {
            isCallUiActiveMode && snap?.isOnHold == true -> {
                tvCallStatus.text = "On Hold"
                glassStatusPill.setGlassTint(Color.parseColor("#FF9F0A"), 0.42f)
                stopWaveAnimation(pause = true)
            }
            isCallUiActiveMode && isRecording -> {
                tvCallStatus.text = "REC • ${DialerFormatter.formatDuration(elapsedSeconds)}"
                glassStatusPill.setGlassTint(Color.parseColor("#FF2442"), 0.48f)
                startWaveAnimation()
            }
            isCallUiActiveMode && snap?.mutedOn == true -> {
                tvCallStatus.text = "Muted • ${DialerFormatter.formatDuration(elapsedSeconds)}"
                glassStatusPill.setGlassTint(Color.parseColor("#FF3B30"), 0.42f)
                stopWaveAnimation(pause = true)
            }
            isCallUiActiveMode -> {
                val active = (isPreviewCall && previewActiveMode) || snap?.isActive == true
                tvCallStatus.text = if (active) DialerFormatter.formatDuration(elapsedSeconds) else "Calling…"
                glassStatusPill.setGlassTint(Color.parseColor("#1BE568"), 0.34f)
                if (active) startWaveAnimation() else stopWaveAnimation(pause = true)
            }
            else -> {
                tvCallStatus.text = "Incoming Call • HD"
                glassStatusPill.setGlassTint(Color.TRANSPARENT, 0f)
            }
        }
    }

    private fun syncModeAndButtons(snap: ActiveCallSnapshot) {
        if (snap.isActive && !isCallUiActiveMode) {
            switchToInCallUi(animate = true)
        }
        setDockButtonStyle(btnSpeaker, ivSpeaker, snap.speakerOn, activeBg = Color.WHITE, activeTint = Color.parseColor("#0A58CA"))
        setDockButtonStyle(btnMute, ivMute, snap.mutedOn, activeBg = Color.parseColor("#FF2442"), activeTint = Color.WHITE)
        setDockButtonStyle(btnHold, ivHold, snap.isOnHold, activeBg = Color.parseColor("#FF9F0A"), activeTint = Color.WHITE)
        tvHoldLabel.text = if (snap.isOnHold) "Resume" else "Hold"
        setDockButtonStyle(btnBluetooth, ivBluetooth, snap.bluetoothOn, activeBg = Color.WHITE, activeTint = Color.parseColor("#0E1626"))
        btnBluetooth.alpha = if (snap.bluetoothAvailable || snap.bluetoothOn) 1f else 0.42f

        val dockTint = when {
            isVideoMode -> Color.parseColor("#9333EA")
            snap.isOnHold -> Color.parseColor("#FF9F0A")
            snap.speakerOn -> Color.parseColor("#2563EB")
            else -> Color.TRANSPARENT
        }
        inCallGlassDock.setGlassTint(dockTint, if (dockTint == Color.TRANSPARENT) 0f else 0.30f)
    }

    private fun setDockButtonStyle(container: View, icon: ImageView, active: Boolean, activeBg: Int, activeTint: Int) {
        if (active) {
            container.setBackgroundResource(R.drawable.bg_dock_btn_active)
            container.background?.setTint(activeBg)
            icon.setColorFilter(activeTint)
        } else {
            container.setBackgroundResource(R.drawable.bg_dock_btn_idle)
            container.background?.setTintList(null)
            icon.setColorFilter(Color.WHITE)
        }
    }

    private fun startAmbientAnimations() {
        stopAmbientAnimations()

        // Smooth hardware-composited Ken Burns poster motion
        ambientAnimators += ObjectAnimator.ofPropertyValuesHolder(
            ivCallerPoster,
            PropertyValuesHolder.ofFloat("scaleX", 1.03f, 1.12f),
            PropertyValuesHolder.ofFloat("scaleY", 1.03f, 1.12f),
            PropertyValuesHolder.ofFloat("translationY", -16f, 16f)
        ).apply {
            duration = 7500L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }

        // Incoming green dot pulse
        ambientAnimators += ObjectAnimator.ofFloat(incomingDot, "alpha", 0.28f, 1f).apply {
            duration = 680L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            start()
        }

        // Dual expanding emerald sonar rings behind Start / Answer thumb
        ambientAnimators += createSonarRingAnimator(sonarRing1, startDelayMs = 0L)
        ambientAnimators += createSonarRingAnimator(sonarRing2, startDelayMs = 760L)

        // Breathing crimson halo behind Decline & End Call orbs
        ambientAnimators += createHaloPulseAnimator(declineHaloRing, 0L)
        ambientAnimators += createHaloPulseAnimator(endHaloRing, 240L)

        // Sequential glowing chevrons › › ›
        ambientAnimators += ValueAnimator.ofFloat(0f, 3f).apply {
            duration = 1150L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                val phase = anim.animatedValue as Float
                listOf(chev1, chev2, chev3).forEachIndexed { i, tv ->
                    val d = abs(phase - i).coerceAtMost(3f - abs(phase - i))
                    tv.alpha = (1f - d * 0.65f).coerceIn(0.24f, 1f)
                }
            }
            start()
        }

        // Alive breathing nudge on Answer thumb when untouched
        ambientAnimators += ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1200L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                if (!isDraggingThumb && !isCallUiActiveMode) {
                    val t = anim.animatedValue as Float
                    slideAcceptThumb.translationX = t * dp(5)
                    val s = 1f + t * 0.045f
                    slideAcceptThumb.scaleX = s
                    slideAcceptThumb.scaleY = s
                    ivAcceptIcon.rotation = sin(t * Math.PI).toFloat() * 12f
                }
            }
            start()
        }
    }

    private fun createSonarRingAnimator(ring: View, startDelayMs: Long): ValueAnimator =
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1520L
            startDelay = startDelayMs
            repeatCount = ValueAnimator.INFINITE
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { anim ->
                val v = anim.animatedValue as Float
                val s = 1f + v * 0.62f
                ring.scaleX = s
                ring.scaleY = s
                ring.alpha = if (isDraggingThumb) 0f else (1f - v) * 0.62f
            }
            start()
        }

    private fun createHaloPulseAnimator(ring: View, startDelayMs: Long): ValueAnimator =
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1600L
            startDelay = startDelayMs
            repeatCount = ValueAnimator.INFINITE
            interpolator = DecelerateInterpolator(1.4f)
            addUpdateListener { anim ->
                val v = anim.animatedValue as Float
                val s = 1f + v * 0.34f
                ring.scaleX = s
                ring.scaleY = s
                ring.alpha = (1f - v) * 0.56f
            }
            start()
        }

    private fun playEntranceChoreography() {
        val views = listOf(glassStatusPill, tvCallerName, tvCallerNumber, utilityPillsRow, splitActionBar)
        views.forEachIndexed { idx, view ->
            val fromY = if (idx < 3) -dp(26).toFloat() else dp(44).toFloat()
            view.alpha = 0f
            view.translationY = fromY
            view.scaleX = 0.90f
            view.scaleY = 0.90f
            view.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(idx * 55L)
                .setDuration(if (idx >= 3) 480L else 400L)
                .setInterpolator(OvershootInterpolator(if (idx >= 3) 1.25f else 1.05f))
                .start()
        }
    }

    private fun runPopupExpandMorph() {
        callMorphSurface.post {
            val fullW = callMorphSurface.width.toFloat().coerceAtLeast(1f)
            val fullH = callMorphSurface.height.toFloat().coerceAtLeast(1f)
            val start = popupStartRect ?: RectF(dp(14).toFloat(), dp(44).toFloat(), fullW - dp(14), dp(164).toFloat())
            val startCorner = dp(CallMotionTokens.POPUP_CORNER_DP.toInt()).toFloat()

            morphDimScrim.visibility = View.VISIBLE
            callMorphEdgeSweep.visibility = View.VISIBLE
            callMorphSurface.clipToOutline = true
            callMorphSurface.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(
                        morphClipRect.left.roundToInt(),
                        morphClipRect.top.roundToInt(),
                        morphClipRect.right.roundToInt(),
                        morphClipRect.bottom.roundToInt(),
                        morphClipRadius
                    )
                }
            }

            morphAnimator?.cancel()
            morphAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 430L
                interpolator = LinearInterpolator()
                addUpdateListener { anim ->
                    val p = anim.animatedValue as Float
                    val bP = CallMotionTokens.phaseProgress(p, 0f, 0.56f)
                    val bE = CallMotionTokens.primaryEaseOut.getInterpolation(bP)
                    val hE = CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(p, 0.04f, 0.62f))
                    val tE = CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(p, 0.22f, 0.80f))
                    val rE = CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(p, 0.28f, 0.90f))

                    morphClipRect.set(
                        start.left * (1f - hE),
                        start.top * (1f - tE),
                        start.right + (fullW - start.right) * hE,
                        start.bottom + (fullH - start.bottom) * bE
                    )
                    morphClipRadius = startCorner * (1f - rE)
                    callMorphSurface.invalidateOutline()
                    morphDimScrim.alpha = (p * 0.82f).coerceIn(0f, 0.82f)
                    callMorphEdgeSweep.translationY = (morphClipRect.bottom - dp(3)).coerceAtLeast(0f)
                    callMorphEdgeSweep.alpha = ((1f - bP) * 0.9f).coerceIn(0f, 0.9f)
                    callContentRoot.alpha = 0.65f + 0.35f * hE
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationStart(animation: Animator) {
                        if (transitionToken != 0L) {
                            CallPresentationCoordinator.onActivityFirstFrameTakeover(transitionToken)
                            CallPresentationCoordinator.completePopupExpand(transitionToken)
                        } else if (isPreviewCall) {
                            FloatingCallPopupManager.dismissImmediate(force = true)
                        }
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        callMorphSurface.clipToOutline = false
                        morphDimScrim.visibility = View.GONE
                        callMorphEdgeSweep.visibility = View.GONE
                        callContentRoot.alpha = 1f
                    }
                })
                start()
            }
        }
    }

    private fun runCollapseToPopupMorph() {
        val fullW = callMorphSurface.width.toFloat().coerceAtLeast(1f)
        val fullH = callMorphSurface.height.toFloat().coerceAtLeast(1f)
        val target = popupStartRect ?: RectF(dp(14).toFloat(), dp(44).toFloat(), fullW - dp(14), dp(164).toFloat())
        val endCorner = dp(CallMotionTokens.POPUP_CORNER_DP.toInt()).toFloat()
        morphDimScrim.visibility = View.VISIBLE
        callMorphSurface.clipToOutline = true
        callMorphSurface.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(
                    morphClipRect.left.roundToInt(),
                    morphClipRect.top.roundToInt(),
                    morphClipRect.right.roundToInt(),
                    morphClipRect.bottom.roundToInt(),
                    morphClipRadius
                )
            }
        }
        morphAnimator?.cancel()
        morphAnimator = ValueAnimator.ofFloat(1f, 0f).apply {
            duration = 320L
            interpolator = DecelerateInterpolator(1.3f)
            addUpdateListener { anim ->
                val p = anim.animatedValue as Float
                morphClipRect.set(
                    target.left * (1f - p),
                    target.top * (1f - p),
                    target.right + (fullW - target.right) * p,
                    target.bottom + (fullH - target.bottom) * p
                )
                morphClipRadius = endCorner * (1f - p)
                callMorphSurface.invalidateOutline()
                morphDimScrim.alpha = (p * 0.72f).coerceIn(0f, 0.72f)
                callContentRoot.alpha = p
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    skipFinishTransition = true
                    if (isPreviewCall) {
                        FloatingCallPopupManager.showPreview(this@IncomingCallActivity, extraName.ifBlank { "Aarav Sharma" }, extraPhone.ifBlank { "+91 98765 43210" })
                    } else if (DialerInCallService.isIncomingRingingActive()) {
                        val showed = FloatingCallPopupManager.canShowOverlay(this@IncomingCallActivity) &&
                            !DialerInCallService.isDeviceLockedOrScreenOff(this@IncomingCallActivity) &&
                            FloatingCallPopupManager.show(this@IncomingCallActivity, CallPresentationCoordinator.activeSessionId, extraName, extraPhone, extraPhotoUri)
                        if (!showed) DialerInCallService.fallbackToHeadsUpBanner(this@IncomingCallActivity)
                    }
                    finish()
                }
            })
            start()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupIncomingInteractions() {
        btnDeclineGlass.setOnClickListener {
            bounceTap(it)
            it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            stopRecordingQuietly()
            if (!isPreviewCall) DialerInCallService.disconnectCallFromUi("fullscreen_end")
            finish()
        }

        btnRemind.setOnClickListener {
            bounceTap(it)
            val ok = CallReminderScheduler.scheduleReminder(this, tvCallerName.text.toString(), extraPhone, 60)
            showToast(if (ok) "Reminder set for 1 hour" else "Unable to schedule reminder")
        }

        btnMessage.setOnClickListener {
            bounceTap(it)
            toggleQuickReplySheet()
        }

        btnSilence.setOnClickListener {
            bounceTap(it)
            isSilenced = !isSilenced
            if (isSilenced) {
                CustomRingtonePlayer.stop()
                btnSilence.setGlassTint(Color.parseColor("#FF9F0A"), 0.56f)
                tvSilence.text = "Silenced"
                showToast("Ringtone silenced")
            } else {
                btnSilence.setGlassTint(Color.TRANSPARENT, 0f)
                tvSilence.text = "Silence"
            }
        }

        listOf(R.id.replyOption1, R.id.replyOption2, R.id.replyOption3).forEach { id ->
            findViewById<TextView>(id).setOnClickListener { view ->
                bounceTap(view)
                val msg = (view as TextView).text.toString()
                if (isPreviewCall) {
                    showToast("Preview reply: $msg")
                    finish()
                } else {
                    if (!DialerInCallService.rejectWithMessage(msg)) {
                        TelecomHelper.sendSms(this, extraPhone, msg)
                        DialerInCallService.disconnectCallFromUi("quick_reply")
                    }
                    finish()
                }
            }
        }

        // Silky Slide-to-Answer OR Tap-to-Answer with luminous emerald trail glow
        var downRawX = 0f
        var maxSlide = 0f
        var hitThreshold = false
        slideAcceptThumb.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.parent.requestDisallowInterceptTouchEvent(true)
                    isDraggingThumb = true
                    downRawX = event.rawX
                    maxSlide = (slideAnswerTrack.width - v.width - dp(14)).toFloat().coerceAtLeast(100f)
                    hitThreshold = false
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    v.animate().scaleX(1.10f).scaleY(1.10f).setDuration(100L).start()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val clamped = (event.rawX - downRawX).coerceIn(0f, maxSlide)
                    v.translationX = clamped
                    val progress = (clamped / maxSlide).coerceIn(0f, 1f)
                    llSlidePrompt.alpha = (1f - progress * 1.45f).coerceIn(0f, 1f)
                    slideAnswerTrack.setGlassTint(Color.parseColor("#1DE569"), 0.28f + progress * 0.48f)
                    val lp = slideGlowFill.layoutParams
                    lp.width = (clamped + v.width).roundToInt()
                    slideGlowFill.layoutParams = lp
                    if (progress >= 0.72f && !hitThreshold) {
                        hitThreshold = true
                        v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val moved = abs(v.translationX)
                    val isTap = moved < dp(12) && event.actionMasked == MotionEvent.ACTION_UP
                    val isComplete = moved >= maxSlide * 0.72f && event.actionMasked == MotionEvent.ACTION_UP
                    isDraggingThumb = false
                    if (isTap || isComplete) {
                        v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        if (isPreviewCall) {
                            previewActiveMode = true
                            switchToInCallUi(animate = true)
                            showToast("Preview: Active Call UI")
                        } else if (fromTelecom || DialerInCallService.hasActiveLiveCall()) {
                            DialerInCallService.answerCall()
                            if (DialerPreferences.isVibrateOnConnectEnabled(this)) TelecomHelper.vibrateShort(this, 32L)
                            switchToInCallUi(animate = true)
                        } else if (extraPhone.isNotBlank()) {
                            TelecomHelper.placeCall(this, extraPhone)
                            finish()
                        }
                    } else {
                        v.animate().translationX(0f).scaleX(1f).scaleY(1f).setDuration(260L).setInterpolator(OvershootInterpolator(1.2f)).start()
                        llSlidePrompt.animate().alpha(1f).setDuration(200L).start()
                        slideAnswerTrack.setGlassTint(Color.parseColor("#1DE569"), 0.28f)
                        ValueAnimator.ofInt(slideGlowFill.width, 0).apply {
                            duration = 240L
                            addUpdateListener { a ->
                                val lp = slideGlowFill.layoutParams
                                lp.width = a.animatedValue as Int
                                slideGlowFill.layoutParams = lp
                            }
                            start()
                        }
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun setupInCallInteractions() {
        btnSpeaker.setOnClickListener {
            bounceTap(it)
            if (isPreviewCall) {
                val next = it.tag != true
                it.tag = next
                setDockButtonStyle(btnSpeaker, ivSpeaker, next, Color.WHITE, Color.parseColor("#0A58CA"))
                inCallGlassDock.setGlassTint(if (next) Color.parseColor("#2563EB") else Color.TRANSPARENT, if (next) 0.30f else 0f)
            } else {
                DialerInCallService.setSpeakerEnabled(currentSnapshot?.speakerOn != true)
            }
        }
        btnMute.setOnClickListener {
            bounceTap(it)
            if (isPreviewCall) {
                val next = it.tag != true
                it.tag = next
                setDockButtonStyle(btnMute, ivMute, next, Color.parseColor("#FF2442"), Color.WHITE)
            } else {
                DialerInCallService.setMutedEnabled(currentSnapshot?.mutedOn != true)
            }
        }
        btnMore.setOnClickListener {
            bounceTap(it)
            toggleExpandSheet()
        }
        btnEndCall.setOnClickListener {
            bounceTap(it)
            it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            stopRecordingQuietly()
            if (!isPreviewCall) DialerInCallService.disconnectCallFromUi("fullscreen_end")
            finish()
        }
        findViewById<View>(R.id.btnKeypad).setOnClickListener {
            bounceTap(it)
            sheetControlsGrid.visibility = View.GONE
            sheetKeypadPanel.visibility = View.VISIBLE
            sheetKeypadPanel.alpha = 0f
            sheetKeypadPanel.animate().alpha(1f).setDuration(180L).start()
        }
        findViewById<View>(R.id.btnKeypadBack).setOnClickListener {
            sheetKeypadPanel.visibility = View.GONE
            sheetControlsGrid.visibility = View.VISIBLE
            sheetControlsGrid.alpha = 0f
            sheetControlsGrid.animate().alpha(1f).setDuration(180L).start()
        }
        findViewById<View>(R.id.btnKeypadBackspace).setOnClickListener {
            if (dtmfBuffer.isNotEmpty()) {
                dtmfBuffer = dtmfBuffer.dropLast(1)
                tvDialedDigits.text = dtmfBuffer
            }
        }
        btnBluetooth.setOnClickListener {
            bounceTap(it)
            if (isPreviewCall) showToast("Bluetooth toggled")
            else DialerInCallService.setBluetoothEnabled(currentSnapshot?.bluetoothOn != true)
        }
        findViewById<View>(R.id.btnAddCall).setOnClickListener {
            bounceTap(it)
            startActivity(Intent(this, DialerAppActivity::class.java))
        }
        btnVideo.setOnClickListener {
            bounceTap(it)
            isVideoMode = !isVideoMode
            inCallGlassDock.setGlassTint(if (isVideoMode) Color.parseColor("#9333EA") else Color.TRANSPARENT, if (isVideoMode) 0.34f else 0f)
            showToast(if (isVideoMode) "Video mode preview" else "Voice mode")
        }
        btnHold.setOnClickListener {
            bounceTap(it)
            if (isPreviewCall) showToast("Hold toggled")
            else DialerInCallService.setHold(currentSnapshot?.isOnHold != true)
        }
        btnRecord.setOnClickListener {
            bounceTap(it)
            if (isPreviewCall) {
                isRecording = !isRecording
                setDockButtonStyle(btnRecord, ivRecord, isRecording, Color.parseColor("#FF2442"), Color.WHITE)
                tvRecordLabel.text = if (isRecording) "Stop" else "Record"
                renderStatusPill(currentSnapshot)
            } else if (isRecording) {
                val saved = recorder.stop()
                isRecording = false
                setDockButtonStyle(btnRecord, ivRecord, false, Color.parseColor("#FF2442"), Color.WHITE)
                tvRecordLabel.text = "Record"
                showToast(if (saved != null) "Recording saved" else "No audio recorded")
                renderStatusPill(currentSnapshot)
            } else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                startCallRecording()
            } else {
                recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    private fun buildDtmfKeypad() {
        val grid = findViewById<GridLayout>(R.id.dtmfGrid)
        grid.removeAllViews()
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#").forEach { d ->
            val btn = TextView(this).apply {
                text = d
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.bg_dock_btn_idle)
                isClickable = true
                isFocusable = true
                val size = dp(60)
                layoutParams = GridLayout.LayoutParams().apply {
                    width = size
                    height = size
                    setMargins(dp(12), dp(6), dp(12), dp(6))
                }
                setOnClickListener {
                    bounceTap(it)
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    dtmfBuffer += d
                    tvDialedDigits.text = dtmfBuffer
                    TelecomHelper.playKeyFeedback(this@IncomingCallActivity, d)
                    if (!isPreviewCall) DialerInCallService.playDtmfDigit(d.first())
                }
            }
            grid.addView(btn)
        }
    }

    private fun toggleQuickReplySheet() {
        isQuickReplyOpen = !isQuickReplyOpen
        if (isQuickReplyOpen) {
            quickReplyGlassSheet.visibility = View.VISIBLE
            quickReplyGlassSheet.alpha = 0f
            quickReplyGlassSheet.translationY = dp(24).toFloat()
            quickReplyGlassSheet.animate().alpha(1f).translationY(0f).setDuration(240L).setInterpolator(OvershootInterpolator(1.1f)).start()
        } else {
            quickReplyGlassSheet.animate().alpha(0f).translationY(dp(20).toFloat()).setDuration(180L).withEndAction {
                quickReplyGlassSheet.visibility = View.GONE
            }.start()
        }
    }

    private fun toggleExpandSheet() {
        isSheetExpanded = !isSheetExpanded
        ivMore.animate().rotation(if (isSheetExpanded) 180f else 0f).setDuration(240L).setInterpolator(OvershootInterpolator(1.1f)).start()
        if (isSheetExpanded) {
            sheetControlsGrid.visibility = View.VISIBLE
            sheetKeypadPanel.visibility = View.GONE
            expandableGlassSheet.visibility = View.VISIBLE
            expandableGlassSheet.alpha = 0f
            expandableGlassSheet.translationY = dp(32).toFloat()
            expandableGlassSheet.animate().alpha(1f).translationY(0f).setDuration(260L).setInterpolator(OvershootInterpolator(1.1f)).start()
        } else {
            expandableGlassSheet.animate().alpha(0f).translationY(dp(26).toFloat()).setDuration(180L).withEndAction {
                expandableGlassSheet.visibility = View.GONE
            }.start()
        }
    }

    private fun switchToInCallUi(animate: Boolean) {
        if (isCallUiActiveMode) return
        isCallUiActiveMode = true
        incomingDot.visibility = View.GONE
        waveContainer.visibility = View.VISIBLE
        if (animate) {
            incomingContainer.animate().alpha(0f).translationY(dp(28).toFloat()).setDuration(180L).withEndAction {
                incomingContainer.visibility = View.GONE
                inCallContainer.visibility = View.VISIBLE
                inCallContainer.alpha = 0f
                inCallContainer.translationY = dp(38).toFloat()
                inCallContainer.animate().alpha(1f).translationY(0f).setDuration(300L).setInterpolator(OvershootInterpolator(1.1f)).start()
            }.start()
        } else {
            incomingContainer.visibility = View.GONE
            inCallContainer.visibility = View.VISIBLE
        }
        renderStatusPill(currentSnapshot)
        startWaveAnimation()
        mainHandler.removeCallbacks(timerRunnable)
        mainHandler.post(timerRunnable)
    }

    private fun startWaveAnimation() {
        if (waveAnimSet != null) return
        val bars = listOf(R.id.waveBar1, R.id.waveBar2, R.id.waveBar3, R.id.waveBar4).map { findViewById<View>(it) }
        val anims = bars.mapIndexed { idx, v ->
            ObjectAnimator.ofFloat(v, "scaleY", 0.35f, 1.15f).apply {
                duration = (360L + idx * 105L)
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
            }
        }
        waveContainer.alpha = 1f
        waveAnimSet = AnimatorSet().apply { playTogether(anims); start() }
    }

    private fun stopWaveAnimation(pause: Boolean) {
        waveAnimSet?.cancel()
        waveAnimSet = null
        waveContainer.alpha = if (pause) 0.30f else 1f
    }

    private fun stopAmbientAnimations() {
        ambientAnimators.forEach { it.cancel() }
        ambientAnimators.clear()
        stopWaveAnimation(pause = false)
    }

    private fun bounceTap(v: View) {
        v.animate().scaleX(0.89f).scaleY(0.89f).setDuration(80L).withEndAction {
            v.animate().scaleX(1f).scaleY(1f).setDuration(220L).setInterpolator(OvershootInterpolator(1.8f)).start()
        }.start()
    }

    private fun triggerCollapseOrFinish() {
        val canMorphBack = (isPreviewCall && FloatingCallPopupManager.canShowOverlay(this)) ||
            (DialerInCallService.isIncomingRingingActive() &&
                FloatingCallPopupManager.canShowOverlay(this) &&
                !DialerInCallService.isDeviceLockedOrScreenOff(this))
        if (canMorphBack && !isCollapsingToPopup) {
            isCollapsingToPopup = true
            runCollapseToPopupMorph()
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
                else @Suppress("DEPRECATION") overridePendingTransition(0, 0)
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, R.anim.app_open_enter, R.anim.call_close_exit)
                else @Suppress("DEPRECATION") overridePendingTransition(0, R.anim.call_close_exit)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readExtras(intent)
        renderCallerHeader(currentSnapshot)
        loadCallerMedia()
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
        runCatching { if (vvCallerVideo.visibility == View.VISIBLE) vvCallerVideo.start() }
    }

    override fun onPause() {
        super.onPause()
        isUiVisible = false
        runCatching { if (vvCallerVideo.visibility == View.VISIBLE) vvCallerVideo.pause() }
        if (!isFinishing && !isCollapsingToPopup && DialerInCallService.hasActiveLiveCall()) {
            DialerInCallService.refreshNotificationFromUi(this)
        }
    }

    override fun onDestroy() {
        isUiVisible = false
        stopAmbientAnimations()
        morphAnimator?.cancel()
        stopRecordingQuietly()
        runCatching { vvCallerVideo.stopPlayback() }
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
        if (started) {
            setDockButtonStyle(btnRecord, ivRecord, true, Color.parseColor("#FF2442"), Color.WHITE)
            tvRecordLabel.text = "Stop"
        }
        showToast(if (started) "Recording started" else "Unable to start recording")
        renderStatusPill(currentSnapshot)
    }

    private fun stopRecordingQuietly() {
        if (isRecording && !isPreviewCall) recorder.stop()
        isRecording = false
    }

    private fun showToast(msg: String) {
        tvCallToast.text = msg
        callToastPill.visibility = View.VISIBLE
        callToastPill.animate().cancel()
        callToastPill.alpha = 0f
        callToastPill.translationY = dp(12).toFloat()
        callToastPill.animate().alpha(1f).translationY(0f).setDuration(200L).setInterpolator(OvershootInterpolator(1.1f)).start()
        mainHandler.removeCallbacks(toastHideRunnable)
        mainHandler.postDelayed(toastHideRunnable, 2100L)
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).roundToInt()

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
