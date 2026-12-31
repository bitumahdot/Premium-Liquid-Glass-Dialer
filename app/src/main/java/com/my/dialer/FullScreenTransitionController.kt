package com.my.dialer

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.Outline
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import android.view.animation.LinearInterpolator
import java.util.Locale

/**
 * Single authoritative owner for Popup <-> Full-Screen shared-progress morphing.
 * - One shared progress p in [0f..1f] (0f = popup bounds, 1f = full-screen UI).
 * - One active ValueAnimator at a time; mid-flight Back or Reopen retargets from exact current p.
 * - Monotonic generation token prevents stale onAnimationEnd / postOnAnimation callbacks from
 *   ever overriding a newer user intent or Telecom state.
 * - Zero per-frame heap allocations (reusable ViewOutlineProvider + primitive geometry cache).
 * - Holds no Telecom Call object or long-lived Activity reference; call dispose() in onDestroy().
 */
class FullScreenTransitionController(
    private var surfaceContainer: View?,
    private var transitionScrim: View?,
    private var lowerBorderGlow: View?,
    private var callerPoster: View?,
    private var posterHeader: View?,
    private var incomingControls: View?
) {
    var currentProgress: Float = 1f
        private set
    var currentGeneration: Long = 0L
        private set
    var isRunning: Boolean = false
        private set

    private var activeAnimator: ValueAnimator? = null
    private var pendingPreDrawListener: ViewTreeObserver.OnPreDrawListener? = null

    private var localLeft = 0f
    private var localTop = 0f
    private var localRight = 1f
    private var localBottom = 1f
    private var targetW = 1f
    private var targetH = 1f

    private var curL = 0f
    private var curT = 0f
    private var curR = 1f
    private var curB = 1f
    private var curRad = 0f
    private var geometryReady = false

    private val tmpDstLoc = IntArray(2)

    private val sharedOutlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            if (!geometryReady) {
                outline.setRect(0, 0, view.width, view.height)
                return
            }
            val l = curL.toInt().coerceIn(0, (view.width - 1).coerceAtLeast(0))
            val t = curT.toInt().coerceIn(0, (view.height - 1).coerceAtLeast(0))
            val r = curR.toInt().coerceIn(l + 1, view.width.coerceAtLeast(l + 1))
            val b = curB.toInt().coerceIn(t + 1, view.height.coerceAtLeast(t + 1))
            outline.setRoundRect(l, t, r, b, curRad.coerceAtLeast(0f))
        }
    }

    private fun clearPendingPreDraw() {
        val v = surfaceContainer ?: return
        val l = pendingPreDrawListener ?: return
        if (v.viewTreeObserver.isAlive) {
            v.viewTreeObserver.removeOnPreDrawListener(l)
        }
        pendingPreDrawListener = null
    }

    private fun cancelActiveAnimatorOnly() {
        activeAnimator?.cancel()
        activeAnimator = null
        isRunning = false
    }

    private fun cacheValidatedBounds(screenPopupRect: RectF?): Boolean {
        val container = surfaceContainer ?: return false
        val w = container.width.toFloat()
        val h = container.height.toFloat()
        if (w <= 1f || h <= 1f) return false

        val density = container.resources.displayMetrics.density
        val statusBarH = runCatching {
            val rid = container.resources.getIdentifier("status_bar_height", "dimen", "android")
            if (rid > 0) container.resources.getDimensionPixelSize(rid).toFloat() else 28f * density
        }.getOrDefault(28f * density)

        val srcL = screenPopupRect?.left ?: (14f * density)
        val srcT = screenPopupRect?.top ?: (statusBarH + 10f * density)
        val srcW = screenPopupRect?.width() ?: (w - 28f * density)
        val srcH = screenPopupRect?.height() ?: (118f * density)

        container.getLocationOnScreen(tmpDstLoc)
        targetW = w
        targetH = h
        localLeft = (srcL - tmpDstLoc[0]).coerceIn(0f, (w - 40f * density).coerceAtLeast(0f))
        localTop = (srcT - tmpDstLoc[1]).coerceIn(0f, (h - 40f * density).coerceAtLeast(0f))
        localRight = (localLeft + srcW).coerceIn(localLeft + 1f, w)
        localBottom = (localTop + srcH).coerceIn(localTop + 1f, h)
        return true
    }

    /**
     * Single shared geometry renderer for both Extend (0 -> 1) and Reverse Extend (1 -> 0).
     * Zero allocations per frame.
     */
    private fun renderProgress(pRaw: Float, reverse: Boolean) {
        val container = surfaceContainer ?: return
        val p = pRaw.coerceIn(0f, 1f)
        currentProgress = p
        val density = container.resources.displayMetrics.density
        val startCorner = CallMotionTokens.POPUP_CORNER_DP * density
        val ease = if (reverse) CallMotionTokens.secondaryEaseInOut else CallMotionTokens.primaryEaseOut

        val bottomP = CallMotionTokens.phaseProgress(p, 0.00f, 0.56f)
        val bottomE = ease.getInterpolation(bottomP)
        val horizE = ease.getInterpolation(CallMotionTokens.phaseProgress(p, 0.04f, 0.62f))
        val topE = ease.getInterpolation(CallMotionTokens.phaseProgress(p, 0.22f, 0.80f))
        val radE = ease.getInterpolation(CallMotionTokens.phaseProgress(p, 0.28f, 0.90f))

        curB = localBottom + (targetH - localBottom) * bottomE
        curL = localLeft * (1f - horizE)
        curR = localRight + (targetW - localRight) * horizE
        curT = localTop * (1f - topE)
        curRad = startCorner * (1f - radE)
        container.invalidateOutline()

        transitionScrim?.alpha = (ease.getInterpolation(CallMotionTokens.phaseProgress(p, 0f, 0.82f)) * 0.70f).coerceIn(0f, 0.70f)
        lowerBorderGlow?.translationY = (curB - 3f * density).coerceIn(0f, (targetH - 3f * density).coerceAtLeast(0f))
        lowerBorderGlow?.alpha = ((1f - bottomP) * 0.78f).coerceIn(0f, 0.78f)

        val posterE = ease.getInterpolation(p)
        val pScale = 1.035f - 0.035f * posterE
        callerPoster?.scaleX = pScale
        callerPoster?.scaleY = pScale

        val hdrE = ease.getInterpolation(CallMotionTokens.phaseProgress(p, 0.12f, 0.74f))
        posterHeader?.alpha = if (reverse) hdrE else (0.88f + 0.12f * hdrE)
        posterHeader?.scaleX = 0.94f + 0.06f * hdrE
        posterHeader?.scaleY = 0.94f + 0.06f * hdrE
        posterHeader?.translationY = -14f * density * (1f - hdrE)

        val ctrlE = ease.getInterpolation(CallMotionTokens.phaseProgress(p, 0.24f, 0.84f))
        incomingControls?.alpha = ctrlE
        incomingControls?.translationY = 28f * density * (1f - ctrlE)
    }

    /**
     * Starts Popup -> Full-Screen Extend (waiting for layout only if destination is not yet measured).
     */
    fun extendFromPopup(
        popupBoundsProvider: () -> RectF?,
        motionDisabled: Boolean,
        onFirstFrameReady: (gen: Long) -> Unit,
        onCompleted: (gen: Long, normalEnd: Boolean) -> Unit
    ): Long {
        val container = surfaceContainer ?: return 0L
        clearPendingPreDraw()
        cancelActiveAnimatorOnly()
        val gen = ++currentGeneration

        if (motionDisabled) {
            currentProgress = 1f
            resetVisualsToFullScreen()
            onFirstFrameReady(gen)
            onCompleted(gen, true)
            return gen
        }

        val startWork = {
            if (gen == currentGeneration && surfaceContainer != null) {
                CallPresentationCoordinator.tapT5Ns = SystemClock.elapsedRealtimeNanos()
                CallPresentationCoordinator.logEvent("DESTINATION_READY", "dst=${targetW.toInt()}x${targetH.toInt()} gen=$gen")

                geometryReady = true
                container.alpha = 1f
                container.outlineProvider = sharedOutlineProvider
                container.clipToOutline = true
                transitionScrim?.visibility = View.VISIBLE
                lowerBorderGlow?.visibility = View.VISIBLE
                callerPoster?.animate()?.cancel()
                posterHeader?.animate()?.cancel()
                incomingControls?.animate()?.cancel()

                renderProgress(0f, reverse = false)
                container.postOnAnimation {
                    if (gen == currentGeneration) onFirstFrameReady(gen)
                }
                animateToTarget(gen, fromP = 0f, toP = 1f, baseDurationMs = CallMotionTokens.EXTEND_DURATION, reverse = false, onTailCrossfade = null) { normal ->
                    if (normal) resetVisualsToFullScreen()
                    onCompleted(gen, normal)
                }
            }
        }

        if (cacheValidatedBounds(popupBoundsProvider())) {
            startWork()
        } else {
            val preDraw = object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (!cacheValidatedBounds(popupBoundsProvider())) return false
                    clearPendingPreDraw()
                    startWork()
                    return true
                }
            }
            pendingPreDrawListener = preDraw
            container.viewTreeObserver.addOnPreDrawListener(preDraw)
        }
        return gen
    }

    /**
     * Retargets an active Reverse Collapse (or partial state) directly back to Full-Screen (p -> 1f)
     * from the EXACT currently rendered progress without recreating the Activity or snapping!
     */
    fun retargetToFullScreen(
        onCompleted: (gen: Long, normalEnd: Boolean) -> Unit
    ): Long {
        val container = surfaceContainer ?: return 0L
        clearPendingPreDraw()
        cancelActiveAnimatorOnly()
        val gen = ++currentGeneration
        val fromP = currentProgress.coerceIn(0.02f, 0.99f)

        geometryReady = true
        container.alpha = 1f
        container.outlineProvider = sharedOutlineProvider
        container.clipToOutline = true
        transitionScrim?.visibility = View.VISIBLE
        lowerBorderGlow?.visibility = View.VISIBLE

        CallPresentationCoordinator.logEvent(
            "RETARGET_TO_FULLSCREEN",
            "fromP=${String.format(Locale.US, "%.2f", fromP)} gen=$gen"
        )
        animateToTarget(gen, fromP = fromP, toP = 1f, baseDurationMs = CallMotionTokens.EXTEND_DURATION, reverse = false, onTailCrossfade = null) { normal ->
            if (normal) resetVisualsToFullScreen()
            onCompleted(gen, normal)
        }
        return gen
    }

    /**
     * Starts Full-Screen -> Popup Reverse Extend (from settled 1f OR mid-expansion currentProgress -> 0f).
     */
    fun reverseToPopup(
        popupBoundsProvider: () -> RectF?,
        fromCurrentIfMidExpand: Boolean,
        motionDisabled: Boolean,
        onTailCrossfade: (curP: Float) -> Unit,
        onCompleted: (gen: Long, normalEnd: Boolean) -> Unit
    ): Long {
        val container = surfaceContainer ?: return 0L
        clearPendingPreDraw()
        val startP = if (fromCurrentIfMidExpand) currentProgress.coerceIn(0.04f, 1f) else 1f
        cancelActiveAnimatorOnly()
        val gen = ++currentGeneration

        val hasBounds = if (fromCurrentIfMidExpand && geometryReady) true else cacheValidatedBounds(popupBoundsProvider())
        if (!hasBounds || motionDisabled) {
            currentProgress = 0f
            onCompleted(gen, true)
            return gen
        }

        geometryReady = true
        container.alpha = 1f
        container.outlineProvider = sharedOutlineProvider
        container.clipToOutline = true
        transitionScrim?.visibility = View.VISIBLE
        lowerBorderGlow?.visibility = View.VISIBLE

        CallPresentationCoordinator.logEvent(
            "REVERSE_EXTEND_START",
            "fromP=${String.format(Locale.US, "%.2f", startP)} gen=$gen"
        )
        animateToTarget(gen, fromP = startP, toP = 0f, baseDurationMs = CallMotionTokens.REVERSE_EXTEND_DURATION, reverse = true, onTailCrossfade = onTailCrossfade) { normal ->
            onCompleted(gen, normal)
        }
        return gen
    }

    private fun animateToTarget(
        gen: Long,
        fromP: Float,
        toP: Float,
        baseDurationMs: Long,
        reverse: Boolean,
        onTailCrossfade: ((Float) -> Unit)?,
        onEnd: (normalEnd: Boolean) -> Unit
    ) {
        val delta = kotlin.math.abs(toP - fromP).coerceIn(0.15f, 1f)
        val dur = (baseDurationMs * delta).toLong().coerceAtLeast(140L)
        isRunning = true

        val anim = ValueAnimator.ofFloat(fromP, toP).apply {
            duration = dur
            startDelay = 0L
            interpolator = LinearInterpolator()
            addUpdateListener { a ->
                if (gen != currentGeneration) return@addUpdateListener
                val p = (a.animatedValue as Float).coerceIn(0f, 1f)
                renderProgress(p, reverse)
                onTailCrossfade?.invoke(p)
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }
                override fun onAnimationEnd(animation: Animator) {
                    if (gen != currentGeneration) return
                    activeAnimator = null
                    this@FullScreenTransitionController.isRunning = false
                    onEnd(!cancelled)
                }
            })
        }
        activeAnimator = anim
        anim.start()
    }

    fun resetVisualsToFullScreen() {
        currentProgress = 1f
        geometryReady = false
        surfaceContainer?.let { c ->
            c.alpha = 1f
            c.clipToOutline = false
            c.outlineProvider = ViewOutlineProvider.BACKGROUND
        }
        transitionScrim?.visibility = View.GONE
        transitionScrim?.alpha = 0f
        lowerBorderGlow?.visibility = View.GONE
        lowerBorderGlow?.alpha = 0f
        callerPoster?.scaleX = 1f
        callerPoster?.scaleY = 1f
        posterHeader?.alpha = 1f
        posterHeader?.scaleX = 1f
        posterHeader?.scaleY = 1f
        posterHeader?.translationY = 0f
        incomingControls?.alpha = 1f
        incomingControls?.translationY = 0f
    }

    fun cancel() {
        currentGeneration++
        clearPendingPreDraw()
        cancelActiveAnimatorOnly()
    }

    fun dispose() {
        cancel()
        surfaceContainer = null
        transitionScrim = null
        lowerBorderGlow = null
        callerPoster = null
        posterHeader = null
        incomingControls = null
    }
}
