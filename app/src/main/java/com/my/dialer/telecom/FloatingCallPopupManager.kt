package com.my.dialer.telecom

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import com.my.dialer.IncomingCallActivity
import com.my.dialer.R
import com.my.dialer.data.DialerFormatter
import com.my.dialer.data.DialerPreferences
import com.my.dialer.data.ImageLoader
import java.util.concurrent.Executors

/**
 * Floating heads-up incoming call overlay banner using WindowManager.
 * Fixes:
 * - Synchronous attach on main thread so DialerInCallService knows whether overlay truly succeeded
 *   before silencing the system heads-up banner notification.
 * - Removed FLAG_LAYOUT_NO_LIMITS (caused off-screen/cutout clipping on OEM ROMs) and added FLAG_NOT_TOUCH_MODAL.
 * - Reveal safety watchdog prevents popup from ever getting stuck at alpha=0.
 * - Added showPreview() for live testing from Settings.
 */
object FloatingCallPopupManager {
    private const val TAG = "FloatingCallPopup"
    private val mainHandler = Handler(Looper.getMainLooper())
    private val bgExecutor = Executors.newSingleThreadExecutor()
    private val actionAnimController = PopupActionAnimationController()

    private var windowManager: WindowManager? = null
    private var popupView: View? = null
    private var attachedSessionId: Long = 0L
    private var isPreviewMode: Boolean = false
    private var currentTitle: String = ""
    private var takeoverWatchdog: Runnable? = null
    private var revealWatchdog: Runnable? = null
    private var previewTimeout: Runnable? = null
    private val tmpScreenLoc = IntArray(2)

    @Volatile var isShowing: Boolean = false
        private set
    @Volatile private var showGeneration: Long = 0L
    @Volatile private var actionHandled: Boolean = false
    @Volatile private var pendingTakeoverToken: Long = 0L
    @Volatile private var exitAnimRunning: Boolean = false

    fun canShowOverlay(c: Context): Boolean = runCatching { Settings.canDrawOverlays(c) }.getOrDefault(false)
    fun isExitAnimationRunning(): Boolean = exitAnimRunning || CallPresentationCoordinator.isExitAnimating()

    fun getCurrentLivePopupScreenRect(): RectF? {
        val v = popupView ?: return null
        val anchor = v.findViewById<View>(R.id.floatingPopupGlass) ?: v.findViewById<View>(R.id.floatingPopupBody) ?: v
        if (anchor.width <= 0 || anchor.height <= 0) return null
        anchor.getLocationOnScreen(tmpScreenLoc)
        val sx = anchor.scaleX.coerceIn(0.4f, 1.8f)
        val sy = anchor.scaleY.coerceIn(0.4f, 1.8f)
        val w = (anchor.width * sx).coerceAtLeast(1f)
        val h = (anchor.height * sy).coerceAtLeast(1f)
        val rect = RectF(tmpScreenLoc[0].toFloat(), tmpScreenLoc[1].toFloat(), tmpScreenLoc[0] + w, tmpScreenLoc[1] + h)
        CallPresentationCoordinator.lastKnownPopupScreenRect = RectF(rect)
        return rect
    }

    private fun cancelWatchdogs() {
        takeoverWatchdog?.let { mainHandler.removeCallbacks(it) }
        takeoverWatchdog = null
        revealWatchdog?.let { mainHandler.removeCallbacks(it) }
        revealWatchdog = null
        previewTimeout?.let { mainHandler.removeCallbacks(it) }
        previewTimeout = null
    }

    private fun measureStatusBarHeight(c: Context, root: View? = null): Int {
        val density = c.resources.displayMetrics.density
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && root != null) {
            val top = runCatching { root.rootWindowInsets?.getInsets(WindowInsets.Type.statusBars())?.top ?: 0 }.getOrDefault(0)
            if (top > 0) return top
        }
        return runCatching {
            val rid = c.resources.getIdentifier("status_bar_height", "dimen", "android")
            if (rid > 0) c.resources.getDimensionPixelSize(rid) else (28 * density).toInt()
        }.getOrDefault((28 * density).toInt())
    }

    private fun computeCenteredFocalX(v: View): Float {
        val dm = v.resources.displayMetrics
        var safeLeft = 0f
        var safeRight = 0f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                v.rootWindowInsets?.displayCutout?.let { dc ->
                    safeLeft = dc.safeInsetLeft.toFloat()
                    safeRight = dc.safeInsetRight.toFloat()
                }
            }
        }
        return safeLeft + (dm.widthPixels - safeLeft - safeRight) * 0.5f
    }

    fun show(c: Context, sessionId: Long, name: String, number: String, photoUri: String?): Boolean {
        val st = CallPresentationCoordinator.state
        if (!canShowOverlay(c)) {
            Log.w(TAG, "Overlay permission missing; falling back to heads-up banner")
            return false
        }
        if (IncomingCallActivity.isUiVisible ||
            DialerInCallService.isDeviceLockedOrScreenOff(c) ||
            !DialerInCallService.isIncomingRingingActive() ||
            st == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN ||
            st == CallUiState.FULLSCREEN_INCOMING ||
            st == CallUiState.COLLAPSING_TO_POPUP ||
            st == CallUiState.ONGOING_CALL ||
            CallPresentationCoordinator.isActionOrExitInProgress()
        ) {
            Log.d(TAG, "Popup suppressed by state=$st, locked=${DialerInCallService.isDeviceLockedOrScreenOff(c)}, uiVisible=${IncomingCallActivity.isUiVisible}")
            return false
        }

        val formattedNum = if (number.isNotBlank()) DialerFormatter.formatForDisplay(number) else "Incoming Call"
        val title = if (name.isNotBlank() && name != number) name else formattedNum

        if (isShowing && !isPreviewMode && popupView != null && attachedSessionId == sessionId) {
            mainHandler.post {
                val v = popupView ?: return@post
                if (attachedSessionId == sessionId && currentTitle != title) {
                    currentTitle = title
                    v.findViewById<TextView>(R.id.tvFloatCallerName)?.text = title
                }
            }
            return true
        }

        val gen = ++showGeneration
        CallPresentationCoordinator.transitionTo(CallUiState.INCOMING_POPUP_ENTERING, sessionId)

        return if (Looper.myLooper() == Looper.getMainLooper()) {
            attachPopupInternal(c, sessionId, name, number, photoUri, preview = false)
        } else {
            var attached = false
            mainHandler.post {
                if (gen == showGeneration &&
                    sessionId == CallPresentationCoordinator.activeSessionId &&
                    !IncomingCallActivity.isUiVisible &&
                    !DialerInCallService.isDeviceLockedOrScreenOff(c) &&
                    DialerInCallService.isIncomingRingingActive()
                ) {
                    attached = attachPopupInternal(c, sessionId, name, number, photoUri, preview = false)
                    if (!attached) {
                        DialerInCallService.fallbackToHeadsUpBanner(c)
                    }
                }
            }
            true
        }
    }

    /**
     * Shows a live floating Liquid Glass incoming call popup preview so users can verify
     * display-over-other-apps overlay rendering and animations without placing a real call.
     */
    fun showPreview(
        c: Context,
        name: String = "Liquid Glass Call",
        number: String = "+91 98765 43210"
    ): Boolean {
        if (!canShowOverlay(c)) return false
        showGeneration++
        val showBlock = {
            attachPopupInternal(c, sessionId = -1L, name = name, number = number, photoUri = null, preview = true)
        }
        return if (Looper.myLooper() == Looper.getMainLooper()) {
            showBlock()
        } else {
            mainHandler.post { showBlock() }
            true
        }
    }

    private fun attachPopupInternal(
        c: Context,
        sessionId: Long,
        name: String,
        number: String,
        photoUri: String?,
        preview: Boolean
    ): Boolean {
        if (popupView != null) detachImmediateInternal()
        val formattedNum = if (number.isNotBlank()) DialerFormatter.formatForDisplay(number) else "Incoming Call"
        val title = if (name.isNotBlank() && name != number) name else formattedNum

        return try {
            val appCtx = c.applicationContext
            val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return false
            val density = appCtx.resources.displayMetrics.density
            val themed = ContextThemeWrapper(appCtx, R.style.Theme_PremiumDialer)
            val v = LayoutInflater.from(themed).inflate(R.layout.view_floating_call_popup, null)

            val cardWrap = v.findViewById<View>(R.id.floatingPopupGlass)
            val floatBody = v.findViewById<View>(R.id.floatingPopupBody)
            val floatScrim = v.findViewById<View>(R.id.floatingPopupScrim)
            val lowerCue = v.findViewById<View>(R.id.floatingLowerEdgeCue)
            val blueMorphOverlay = v.findViewById<View>(R.id.floatingAnswerBlueMorphOverlay)
            val avatarWrap = v.findViewById<View>(R.id.floatingAvatarWrap)
            val callerNameTv = v.findViewById<TextView>(R.id.tvFloatCallerName)
            val btnRow = v.findViewById<View>(R.id.floatingBtnRow)
            val tvInit = v.findViewById<TextView>(R.id.tvFloatInitial)
            val ivAv = v.findViewById<ImageView>(R.id.ivFloatAvatar)
            val btnDecline = v.findViewById<View>(R.id.btnFloatDecline)
            val btnAnswer = v.findViewById<View>(R.id.btnFloatAnswer)

            actionAnimController.attachRoundOutline(floatBody, CallMotionTokens.POPUP_CORNER_DP * density)
            floatBody?.setBackgroundResource(R.drawable.bg_notif_liquid_glass)
            floatScrim?.background = null
            blueMorphOverlay?.visibility = View.GONE
            blueMorphOverlay?.alpha = 0f

            currentTitle = title
            callerNameTv?.text = if (preview) "$title (Preview)" else title
            val ch = title.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
            tvInit?.text = ch
            tvInit?.visibility = View.VISIBLE
            ivAv?.visibility = View.GONE

            if (!photoUri.isNullOrBlank()) {
                bgExecutor.execute {
                    val bmp = ImageLoader.loadCircularSync(appCtx, photoUri, 160)
                    if (bmp != null) {
                        mainHandler.post {
                            if (popupView === v && attachedSessionId == sessionId) {
                                ivAv?.setImageBitmap(bmp)
                                ivAv?.visibility = View.VISIBLE
                                tvInit?.visibility = View.GONE
                            }
                        }
                    }
                }
            }

            val popupBgUri = DialerPreferences.getPopupBgUri(appCtx)
            if (!popupBgUri.isNullOrBlank()) {
                bgExecutor.execute {
                    val bgBmp = ImageLoader.loadRoundedBgSync(appCtx, popupBgUri, 900, 320, 48f)
                    if (bgBmp != null) {
                        mainHandler.post {
                            if (popupView === v && attachedSessionId == sessionId) {
                                floatBody?.background = BitmapDrawable(appCtx.resources, bgBmp)
                                floatScrim?.setBackgroundResource(R.drawable.bg_notif_liquid_scrim)
                            }
                        }
                    }
                }
            }

            actionHandled = false
            pendingTakeoverToken = 0L
            exitAnimRunning = false
            isPreviewMode = preview

            val lockCheck = { actionHandled || exitAnimRunning }
            actionAnimController.attachTactilePress(floatBody, 0.985f, lockCheck)
            actionAnimController.attachTactilePress(btnAnswer, 0.94f, lockCheck)
            actionAnimController.attachTactilePress(btnDecline, 0.94f, lockCheck)

            floatBody?.setOnClickListener {
                if (actionHandled || exitAnimRunning) return@setOnClickListener
                if (preview) {
                    actionHandled = true
                    val anchor = cardWrap ?: floatBody
                    anchor.getLocationOnScreen(tmpScreenLoc)
                    val pWidth = anchor.width.coerceAtLeast((260f * density).toInt())
                    val pHeight = anchor.height.coerceAtLeast((108f * density).toInt())
                    CallPresentationCoordinator.lastKnownPopupScreenRect = RectF(
                        tmpScreenLoc[0].toFloat(),
                        tmpScreenLoc[1].toFloat(),
                        (tmpScreenLoc[0] + pWidth).toFloat(),
                        (tmpScreenLoc[1] + pHeight).toFloat()
                    )
                    runCatching {
                        appCtx.startActivity(
                            Intent(appCtx, IncomingCallActivity::class.java).apply {
                                addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK or
                                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                                )
                                putExtra(IncomingCallActivity.EXTRA_NAME, title)
                                putExtra(IncomingCallActivity.EXTRA_PHONE, number)
                                putExtra(IncomingCallActivity.EXTRA_MODE, IncomingCallActivity.MODE_INCOMING)
                                putExtra(IncomingCallActivity.EXTRA_FROM_TELECOM, false)
                                putExtra(IncomingCallActivity.EXTRA_FROM_POPUP, true)
                                putExtra(IncomingCallActivity.EXTRA_PREVIEW_MODE, true)
                            }
                        )
                    }.onFailure {
                        startVisibleExitAnimation(ExitKind.EXTERNAL)
                    }
                    mainHandler.postDelayed({
                        if (isPreviewMode && popupView === v) detachImmediateInternal()
                    }, 380L)
                    return@setOnClickListener
                }
                val token = CallPresentationCoordinator.beginPopupExpand()
                if (token == 0L) return@setOnClickListener

                actionHandled = true
                pendingTakeoverToken = token
                floatBody.isEnabled = false
                btnDecline?.isEnabled = false
                btnAnswer?.isEnabled = false

                val anchor = cardWrap ?: floatBody
                anchor.getLocationOnScreen(tmpScreenLoc)
                val pWidth = anchor.width.coerceAtLeast((260f * density).toInt())
                val pHeight = anchor.height.coerceAtLeast((108f * density).toInt())
                CallPresentationCoordinator.lastKnownPopupScreenRect = RectF(
                    tmpScreenLoc[0].toFloat(),
                    tmpScreenLoc[1].toFloat(),
                    (tmpScreenLoc[0] + pWidth).toFloat(),
                    (tmpScreenLoc[1] + pHeight).toFloat()
                )
                if (!CallMotionTokens.isMotionDisabled(appCtx)) {
                    lowerCue?.visibility = View.VISIBLE
                    lowerCue?.alpha = 0.84f
                }

                runCatching {
                    appCtx.startActivity(
                        Intent(appCtx, IncomingCallActivity::class.java).apply {
                            addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                            )
                            putExtra(IncomingCallActivity.EXTRA_NAME, title)
                            putExtra(IncomingCallActivity.EXTRA_PHONE, number)
                            putExtra(IncomingCallActivity.EXTRA_PHOTO_URI, photoUri)
                            putExtra(IncomingCallActivity.EXTRA_MODE, IncomingCallActivity.MODE_INCOMING)
                            putExtra(IncomingCallActivity.EXTRA_FROM_TELECOM, true)
                            putExtra(IncomingCallActivity.EXTRA_FROM_POPUP, true)
                            putExtra(IncomingCallActivity.EXTRA_TRANSITION_TOKEN, token)
                        }
                    )
                }.onFailure { err ->
                    Log.e(TAG, "Failed expanding popup to IncomingCallActivity", err)
                    actionHandled = false
                    pendingTakeoverToken = 0L
                    floatBody.isEnabled = true
                    btnDecline?.isEnabled = true
                    btnAnswer?.isEnabled = true
                    lowerCue?.visibility = View.GONE
                    CallPresentationCoordinator.transitionTo(CallUiState.INCOMING_POPUP_VISIBLE)
                }

                val wd = Runnable {
                    if (pendingTakeoverToken == token && CallPresentationCoordinator.state == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
                        pendingTakeoverToken = 0L
                        if (IncomingCallActivity.isUiVisible) {
                            detachImmediateInternal()
                            CallPresentationCoordinator.completePopupExpand(token)
                        } else {
                            actionHandled = false
                            floatBody.isEnabled = true
                            btnDecline?.isEnabled = true
                            btnAnswer?.isEnabled = true
                            lowerCue?.visibility = View.GONE
                            CallPresentationCoordinator.transitionTo(CallUiState.INCOMING_POPUP_VISIBLE)
                        }
                    }
                }
                takeoverWatchdog = wd
                mainHandler.postDelayed(wd, 650L)
            }

            btnDecline?.setOnClickListener { btn ->
                if (actionHandled) return@setOnClickListener
                if (preview) {
                    actionHandled = true
                    btn.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    startVisibleExitAnimation(ExitKind.DECLINE)
                    return@setOnClickListener
                }
                val cur = CallPresentationCoordinator.state
                if (cur != CallUiState.INCOMING_POPUP_ENTERING && cur != CallUiState.INCOMING_POPUP_VISIBLE) return@setOnClickListener
                actionHandled = true
                btn.isEnabled = false; btnAnswer?.isEnabled = false; floatBody?.isEnabled = false
                btn.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                DialerInCallService.disconnectCallFromUi("popup_decline")
            }

            btnAnswer?.setOnClickListener { btn ->
                if (actionHandled) return@setOnClickListener
                if (preview) {
                    actionHandled = true
                    btn.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    startVisibleExitAnimation(ExitKind.ANSWER)
                    return@setOnClickListener
                }
                val cur = CallPresentationCoordinator.state
                if (cur != CallUiState.INCOMING_POPUP_ENTERING && cur != CallUiState.INCOMING_POPUP_VISIBLE) return@setOnClickListener
                actionHandled = true
                btn.isEnabled = false; btnDecline?.isEnabled = false; floatBody?.isEnabled = false
                btn.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                if (DialerInCallService.answerCallFromPopup()) {
                    startVisibleExitAnimation(ExitKind.ANSWER)
                } else {
                    actionHandled = false
                    btn.isEnabled = true; btnDecline?.isEnabled = true; floatBody?.isEnabled = true
                }
            }

            val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON

            v.setPadding(0, measureStatusBarHeight(appCtx) + (6 * density).toInt(), 0, 0)
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }

            val animTarget = cardWrap ?: v
            val motionDisabled = CallMotionTokens.isMotionDisabled(appCtx)
            if (!motionDisabled) {
                animTarget.translationY = -28f * density
                animTarget.scaleX = 0.92f
                animTarget.scaleY = 0.90f
                animTarget.alpha = 0.01f
                avatarWrap?.alpha = 0f
                callerNameTv?.alpha = 0f
                btnRow?.alpha = 0f
            } else {
                animTarget.alpha = 1f
                avatarWrap?.alpha = 1f
                callerNameTv?.alpha = 1f
                btnRow?.alpha = 1f
            }

            wm.addView(v, lp)
            windowManager = wm
            popupView = v
            attachedSessionId = sessionId
            isShowing = true

            if (motionDisabled) {
                if (!preview) CallPresentationCoordinator.transitionTo(CallUiState.INCOMING_POPUP_VISIBLE, sessionId)
            } else {
                // Play smooth entrance immediately on next frame without brittle state drop
                animTarget.post {
                    if (popupView !== v || exitAnimRunning) return@post
                    actionAnimController.playEntrance(animTarget, floatBody, avatarWrap, callerNameTv, btnRow, density) {
                        getCurrentLivePopupScreenRect()
                        if (!preview && CallPresentationCoordinator.state == CallUiState.INCOMING_POPUP_ENTERING) {
                            CallPresentationCoordinator.transitionTo(CallUiState.INCOMING_POPUP_VISIBLE, sessionId)
                        }
                    }
                }
                // Safety reveal watchdog guarantees popup is NEVER stuck invisible
                val rwd = Runnable {
                    if (popupView === v && !exitAnimRunning && animTarget.alpha < 0.95f) {
                        animTarget.translationY = 0f
                        animTarget.scaleX = 1f
                        animTarget.scaleY = 1f
                        animTarget.alpha = 1f
                        avatarWrap?.alpha = 1f
                        callerNameTv?.alpha = 1f
                        btnRow?.alpha = 1f
                        if (!preview && CallPresentationCoordinator.state == CallUiState.INCOMING_POPUP_ENTERING) {
                            CallPresentationCoordinator.transitionTo(CallUiState.INCOMING_POPUP_VISIBLE, sessionId)
                        }
                    }
                }
                revealWatchdog = rwd
                mainHandler.postDelayed(rwd, 420L)
            }

            if (preview) {
                val pto = Runnable {
                    if (popupView === v && isPreviewMode && !exitAnimRunning) {
                        startVisibleExitAnimation(ExitKind.EXTERNAL)
                    }
                }
                previewTimeout = pto
                mainHandler.postDelayed(pto, 8000L)
            }
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to attach floating popup overlay", t)
            detachImmediateInternal()
            false
        }
    }

    enum class ExitKind { ANSWER, DECLINE, EXTERNAL }

    fun startVisibleExitAnimation(kind: ExitKind, delayMs: Long = 0L, onDone: (() -> Unit)? = null) {
        showGeneration++
        if (exitAnimRunning) return
        val wasPreview = isPreviewMode
        val targetState = when (kind) {
            ExitKind.ANSWER -> CallUiState.ANSWER_EXIT_ANIMATING
            ExitKind.DECLINE -> CallUiState.DECLINE_EXIT_ANIMATING
            ExitKind.EXTERNAL -> CallUiState.EXTERNAL_DISMISS_ANIMATING
        }
        exitAnimRunning = true
        if (!wasPreview) CallPresentationCoordinator.transitionTo(targetState)

        val runExit = Runnable {
            val v = popupView
            if (v == null) {
                exitAnimRunning = false
                if (!wasPreview) {
                    if (kind == ExitKind.ANSWER && DialerInCallService.hasActiveLiveCall()) {
                        CallPresentationCoordinator.transitionTo(CallUiState.ONGOING_CALL)
                    } else {
                        CallPresentationCoordinator.forceIdle()
                    }
                }
                onDone?.invoke()
                return@Runnable
            }
            cancelWatchdogs()

            if (CallMotionTokens.isMotionDisabled(v.context)) {
                exitAnimRunning = false
                detachImmediateInternal()
                if (!wasPreview) {
                    if (kind == ExitKind.ANSWER && DialerInCallService.hasActiveLiveCall()) {
                        CallPresentationCoordinator.transitionTo(CallUiState.ONGOING_CALL)
                    } else if (!DialerInCallService.hasActiveLiveCall()) {
                        CallPresentationCoordinator.forceIdle()
                    }
                }
                onDone?.invoke()
                return@Runnable
            }

            val density = v.resources.displayMetrics.density
            val target = v.findViewById<View>(R.id.floatingPopupGlass) ?: v
            val floatBody = v.findViewById<View>(R.id.floatingPopupBody)
            val headerRow = v.findViewById<View>(R.id.floatingHeaderRow)
            val btnRow = v.findViewById<View>(R.id.floatingBtnRow)
            val btnDecline = v.findViewById<View>(R.id.btnFloatDecline)
            val btnAnswer = v.findViewById<View>(R.id.btnFloatAnswer)
            val lowerCue = v.findViewById<View>(R.id.floatingLowerEdgeCue)
            val blueOverlay = v.findViewById<View>(R.id.floatingAnswerBlueMorphOverlay)

            val finishCallback: (Boolean) -> Unit = {
                exitAnimRunning = false
                detachImmediateInternal()
                if (!wasPreview) {
                    if (kind == ExitKind.ANSWER && DialerInCallService.hasActiveLiveCall()) {
                        CallPresentationCoordinator.transitionTo(CallUiState.ONGOING_CALL)
                    } else if (!DialerInCallService.hasActiveLiveCall()) {
                        CallPresentationCoordinator.forceIdle()
                    }
                }
                onDone?.invoke()
            }

            if (kind == ExitKind.ANSWER && target.width > 0 && target.height > 0) {
                actionAnimController.playAcceptCommit(
                    target, floatBody, headerRow, btnRow, btnAnswer, btnDecline, lowerCue, blueOverlay,
                    computeCenteredFocalX(v), density, finishCallback
                )
            } else {
                actionAnimController.playDismiss(
                    kind == ExitKind.DECLINE, target, floatBody, headerRow, btnRow, btnAnswer, btnDecline,
                    lowerCue, blueOverlay, density, finishCallback
                )
            }
        }
        if (delayMs > 0L) mainHandler.postDelayed(runExit, delayMs)
        else if (Looper.myLooper() == Looper.getMainLooper()) runExit.run()
        else mainHandler.post(runExit)
    }

    fun detachForSeamlessTakeover(token: Long) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            if (token == pendingTakeoverToken || CallPresentationCoordinator.state == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
                pendingTakeoverToken = 0L
                detachImmediateInternal()
            }
        } else {
            mainHandler.post { detachForSeamlessTakeover(token) }
        }
    }

    fun setReverseTakeoverAlpha(alpha: Float) {
        val v = popupView ?: return
        val card = v.findViewById<View>(R.id.floatingPopupGlass) ?: v
        card.alpha = alpha.coerceIn(0f, 1f)
    }

    fun finalizeReverseTakeoverInteractive() {
        val v = popupView ?: return
        val card = v.findViewById<View>(R.id.floatingPopupGlass) ?: v
        card.alpha = 1f
        v.findViewById<View>(R.id.floatingPopupBody)?.isEnabled = true
        v.findViewById<View>(R.id.btnFloatAnswer)?.isEnabled = true
        v.findViewById<View>(R.id.btnFloatDecline)?.isEnabled = true
        actionHandled = false
        getCurrentLivePopupScreenRect()
    }

    fun showImmediateForReverseTakeover(
        c: Context,
        sessionId: Long,
        name: String,
        number: String,
        photoUri: String?,
        initialAlpha: Float = 1f
    ): Boolean {
        if (!canShowOverlay(c) || !DialerInCallService.isIncomingRingingActive() || DialerInCallService.isDeviceLockedOrScreenOff(c)) {
            return false
        }
        val ok = attachPopupInternal(c, sessionId, name, number, photoUri, preview = false)
        if (ok) {
            setReverseTakeoverAlpha(initialAlpha)
            if (initialAlpha < 0.99f) {
                popupView?.let { v ->
                    v.findViewById<View>(R.id.floatingPopupBody)?.isEnabled = true
                    v.findViewById<View>(R.id.btnFloatAnswer)?.isEnabled = false
                    v.findViewById<View>(R.id.btnFloatDecline)?.isEnabled = false
                }
            }
        }
        return ok
    }

    fun dismissImmediate(reason: String, force: Boolean = false) {
        CallPresentationCoordinator.logEvent("POPUP_DISMISS", reason)
        dismissImmediate(force)
    }

    fun dismissImmediate(force: Boolean = false) {
        if (!force && isExitAnimationRunning()) return
        showGeneration++
        if (Looper.myLooper() == Looper.getMainLooper()) detachImmediateInternal()
        else mainHandler.post { detachImmediateInternal() }
    }

    private fun detachImmediateInternal() {
        actionAnimController.cancelActive()
        cancelWatchdogs()
        val v = popupView
        val wm = windowManager
        popupView = null
        windowManager = null
        attachedSessionId = 0L
        isPreviewMode = false
        pendingTakeoverToken = 0L
        isShowing = false
        actionHandled = false
        exitAnimRunning = false
        if (v != null && wm != null) {
            v.animate().cancel()
            runCatching { wm.removeViewImmediate(v) }
        }
    }
}
