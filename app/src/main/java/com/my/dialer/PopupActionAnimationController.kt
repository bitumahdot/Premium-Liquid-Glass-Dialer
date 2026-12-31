package com.my.dialer

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator

/**
 * Single authoritative owner for Popup Entrance, Popup Exit, matched tactile button press,
 * redesigned Centered Accept commit morph, and redesigned Integrated Decline dismissal.
 * - Completely decoupled from Telecom business logic.
 * - One active parent ValueAnimator at a time with monotonic animGen token (zero stale callbacks).
 * - Reusable DynamicRoundOutlineProvider (zero per-frame heap allocations at 90 Hz / 120 Hz).
 */
class PopupActionAnimationController {
    private var activeAnimator: ValueAnimator? = null
    private var animGen: Long = 0L
    private var outlineProvider: DynamicRoundOutlineProvider? = null
    private val tmpLoc = IntArray(2)

    fun attachRoundOutline(target: View?, radiusPx: Float) {
        if (target == null) return
        val provider = DynamicRoundOutlineProvider(radiusPx)
        target.outlineProvider = provider
        target.clipToOutline = true
        target.invalidateOutline()
        outlineProvider = provider
    }

    private fun updateRoundOutline(target: View?, radiusPx: Float) {
        if (target == null) return
        val provider = outlineProvider ?: DynamicRoundOutlineProvider(radiusPx).also {
            target.outlineProvider = it
            target.clipToOutline = true
            outlineProvider = it
        }
        provider.radiusPx = radiusPx.coerceAtLeast(0f)
        target.invalidateOutline()
    }

    fun attachTactilePress(view: View?, pressedScale: Float, isInputLocked: () -> Boolean) {
        view?.setOnTouchListener { v, ev ->
            if (!v.isEnabled || isInputLocked()) return@setOnTouchListener false
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(pressedScale)
                        .scaleY(pressedScale)
                        .setDuration(CallMotionTokens.PRESS_DOWN_MS)
                        .setInterpolator(CallMotionTokens.primaryEaseOut)
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!isInputLocked()) {
                        v.animate().cancel()
                        v.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(CallMotionTokens.PRESS_RELEASE_MS)
                            .setInterpolator(CallMotionTokens.primaryEaseOut)
                            .start()
                    }
                }
            }
            false
        }
    }

    fun cancelActive() {
        animGen++
        activeAnimator?.cancel()
        activeAnimator = null
    }

    fun playEntrance(
        animTarget: View,
        floatBody: View?,
        avatarWrap: View?,
        callerNameTv: View?,
        btnRow: View?,
        density: Float,
        onComplete: () -> Unit
    ) {
        cancelActive()
        val gen = animGen
        val startCornerPx = CallMotionTokens.CAPSULE_CORNER_DP * density
        val targetCornerPx = CallMotionTokens.POPUP_CORNER_DP * density

        animTarget.pivotX = animTarget.width * 0.5f
        animTarget.pivotY = 0f

        val anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = CallMotionTokens.POPUP_ENTER_DURATION
            startDelay = 0L
            interpolator = LinearInterpolator()
            addUpdateListener { a ->
                if (gen != animGen) return@addUpdateListener
                val t = (a.animatedValue as Float).coerceIn(0f, 1f)
                val e = CallMotionTokens.primaryEaseOut.getInterpolation(t)
                animTarget.translationY = -16f * density * (1f - e)
                animTarget.scaleX = 0.94f + 0.06f * e
                animTarget.scaleY = 0.93f + 0.07f * e
                animTarget.alpha = CallMotionTokens.phaseProgress(t, 0f, 0.36f)
                updateRoundOutline(floatBody, startCornerPx + (targetCornerPx - startCornerPx) * e)

                val avE = CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(t, 0.06f, 0.55f))
                avatarWrap?.alpha = avE
                avatarWrap?.scaleX = 0.93f + 0.07f * avE
                avatarWrap?.scaleY = 0.93f + 0.07f * avE

                val nmE = CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(t, 0.12f, 0.62f))
                callerNameTv?.alpha = nmE
                callerNameTv?.translationY = 5f * density * (1f - nmE)

                val btE = CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(t, 0.16f, 0.76f))
                btnRow?.alpha = btE
                btnRow?.translationY = 7f * density * (1f - btE)
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) {
                    if (gen != animGen) return
                    activeAnimator = null
                    animTarget.translationY = 0f
                    animTarget.scaleX = 1f
                    animTarget.scaleY = 1f
                    animTarget.alpha = 1f
                    avatarWrap?.alpha = 1f; avatarWrap?.scaleX = 1f; avatarWrap?.scaleY = 1f
                    callerNameTv?.alpha = 1f; callerNameTv?.translationY = 0f
                    btnRow?.alpha = 1f; btnRow?.translationY = 0f
                    updateRoundOutline(floatBody, targetCornerPx)
                    if (!cancelled) onComplete()
                }
            })
        }
        activeAnimator = anim
        anim.start()
    }

    /**
     * Redesigned Accept Commit (340ms):
     * - Decline recedes cleanly; Accept glides to the exact horizontal center of btnRow.
     * - Popup card converges symmetrically to exact horizontal display center (zero leftward travel).
     */
    fun playAcceptCommit(
        target: View,
        floatBody: View?,
        headerRow: View?,
        btnRow: View?,
        btnAnswer: View?,
        btnDecline: View?,
        lowerCue: View?,
        blueOverlay: View?,
        focalCenterX: Float,
        density: Float,
        onEnd: (normalEnd: Boolean) -> Unit
    ) {
        cancelActive()
        val gen = animGen
        target.animate().cancel()
        btnAnswer?.animate()?.cancel()
        btnDecline?.animate()?.cancel()

        val startTX = target.translationX
        val startTY = target.translationY
        val startSX = target.scaleX
        val startSY = target.scaleY
        val startA = target.alpha
        val startElev = target.elevation
        val startRad = CallMotionTokens.POPUP_CORNER_DP * density
        val endRad = CallMotionTokens.CAPSULE_CORNER_DP * density

        target.getLocationOnScreen(tmpLoc)
        val srcCenterX = tmpLoc[0] + (target.width * startSX) * 0.5f
        val cardDx = focalCenterX - srcCenterX
        val cardDy = -10f * density

        val rowW = btnRow?.width?.toFloat() ?: 0f
        val ansCenterShiftX = if (btnAnswer != null && rowW > 0f) {
            (rowW * 0.5f) - (btnAnswer.left + btnAnswer.width * 0.5f)
        } else 0f
        val ansStartSX = btnAnswer?.scaleX ?: 1f
        val ansStartSY = btnAnswer?.scaleY ?: 1f

        target.pivotX = target.width * 0.5f
        target.pivotY = target.height * 0.5f
        lowerCue?.visibility = View.GONE
        blueOverlay?.visibility = View.GONE

        val anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = CallMotionTokens.ACCEPT_COMMIT_DURATION
            startDelay = 0L
            interpolator = LinearInterpolator()
            addUpdateListener { a ->
                if (gen != animGen) return@addUpdateListener
                val t = (a.animatedValue as Float).coerceIn(0f, 1f)

                val btnCommitE = CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(t, 0.0f, 0.44f))
                val decFade = 1f - CallMotionTokens.phaseProgress(t, 0.0f, 0.28f)
                btnDecline?.alpha = decFade.coerceIn(0f, 1f)
                btnDecline?.scaleX = 0.88f + 0.12f * decFade
                btnDecline?.scaleY = 0.88f + 0.12f * decFade

                btnAnswer?.translationX = ansCenterShiftX * btnCommitE
                btnAnswer?.scaleX = ansStartSX + (1.02f - ansStartSX) * btnCommitE
                btnAnswer?.scaleY = ansStartSY + (1.02f - ansStartSY) * btnCommitE
                btnAnswer?.alpha = (1f - CallMotionTokens.phaseProgress(t, 0.46f, 0.84f)).coerceIn(0f, 1f)

                val hdrFade = 1f - CallMotionTokens.secondaryEaseInOut.getInterpolation(CallMotionTokens.phaseProgress(t, 0.14f, 0.56f))
                headerRow?.alpha = hdrFade.coerceIn(0f, 1f)
                headerRow?.scaleX = 0.96f + 0.04f * hdrFade
                headerRow?.scaleY = 0.96f + 0.04f * hdrFade

                val cardE = CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(t, 0.10f, 1.0f))
                target.translationX = startTX + cardDx * cardE
                target.translationY = startTY + cardDy * cardE
                target.scaleX = startSX + (0.85f - startSX) * cardE
                target.scaleY = startSY + (0.76f - startSY) * cardE
                target.elevation = startElev * (1f - cardE * 0.78f)
                updateRoundOutline(floatBody, startRad + (endRad - startRad) * cardE)

                val alphaFade = 1f - CallMotionTokens.secondaryEaseInOut.getInterpolation(CallMotionTokens.phaseProgress(t, 0.46f, 1.0f))
                target.alpha = (startA * alphaFade).coerceIn(0f, 1f)
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) {
                    if (gen != animGen) return
                    activeAnimator = null
                    onEnd(!cancelled)
                }
            })
        }
        activeAnimator = anim
        anim.start()
    }

    /**
     * Redesigned Decline / External Integrated Dismissal (300ms / 260ms):
     * - Accept recedes immediately while Decline compresses decisively and the popup folds upward-and-inward.
     */
    fun playDismiss(
        isDecline: Boolean,
        target: View,
        floatBody: View?,
        headerRow: View?,
        btnRow: View?,
        btnAnswer: View?,
        btnDecline: View?,
        lowerCue: View?,
        blueOverlay: View?,
        density: Float,
        onEnd: (normalEnd: Boolean) -> Unit
    ) {
        cancelActive()
        val gen = animGen
        target.animate().cancel()
        btnAnswer?.animate()?.cancel()
        btnDecline?.animate()?.cancel()

        val startTY = target.translationY
        val startSX = target.scaleX
        val startSY = target.scaleY
        val startA = target.alpha
        val startElev = target.elevation
        val startRad = CallMotionTokens.POPUP_CORNER_DP * density
        val endRad = CallMotionTokens.CAPSULE_CORNER_DP * density
        val endY = if (isDecline) -20f * density else -14f * density
        val endSX = if (isDecline) 0.91f else 0.89f
        val endSY = if (isDecline) 0.80f else 0.83f
        val decStartSX = btnDecline?.scaleX ?: 1f
        val decStartSY = btnDecline?.scaleY ?: 1f

        target.pivotX = target.width * 0.5f
        target.pivotY = 0f
        lowerCue?.visibility = View.GONE
        blueOverlay?.visibility = View.GONE

        val anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (isDecline) CallMotionTokens.DECLINE_DISMISS_DURATION else CallMotionTokens.POPUP_EXIT_DURATION
            startDelay = 0L
            interpolator = LinearInterpolator()
            addUpdateListener { a ->
                if (gen != animGen) return@addUpdateListener
                val t = (a.animatedValue as Float).coerceIn(0f, 1f)
                val e = CallMotionTokens.secondaryEaseInOut.getInterpolation(t)

                if (isDecline) {
                    val ansFade = 1f - CallMotionTokens.phaseProgress(t, 0.0f, 0.25f)
                    btnAnswer?.alpha = ansFade.coerceIn(0f, 1f)
                    btnAnswer?.scaleX = 0.90f + 0.10f * ansFade
                    btnAnswer?.scaleY = 0.90f + 0.10f * ansFade

                    val decP = CallMotionTokens.primaryEaseOut.getInterpolation(CallMotionTokens.phaseProgress(t, 0.0f, 0.46f))
                    btnDecline?.scaleX = decStartSX + (0.90f - decStartSX) * decP
                    btnDecline?.scaleY = decStartSY + (0.90f - decStartSY) * decP
                    btnDecline?.alpha = (1f - CallMotionTokens.phaseProgress(t, 0.14f, 0.50f)).coerceIn(0f, 1f)
                } else {
                    btnRow?.alpha = (1f - CallMotionTokens.phaseProgress(t, 0f, 0.34f)).coerceIn(0f, 1f)
                }

                val hdrFade = 1f - CallMotionTokens.secondaryEaseInOut.getInterpolation(CallMotionTokens.phaseProgress(t, 0.06f, 0.46f))
                headerRow?.alpha = hdrFade.coerceIn(0f, 1f)
                headerRow?.translationY = -4f * density * (1f - hdrFade)

                target.translationY = startTY + (endY - startTY) * e
                target.scaleX = startSX + (endSX - startSX) * e
                target.scaleY = startSY + (endSY - startSY) * e
                target.elevation = startElev * (1f - e * 0.75f)
                updateRoundOutline(floatBody, startRad + (endRad - startRad) * e)

                val alphaFade = 1f - CallMotionTokens.secondaryEaseInOut.getInterpolation(CallMotionTokens.phaseProgress(t, 0.30f, 1f))
                target.alpha = (startA * alphaFade).coerceIn(0f, 1f)
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) {
                    if (gen != animGen) return
                    activeAnimator = null
                    onEnd(!cancelled)
                }
            })
        }
        activeAnimator = anim
        anim.start()
    }

    fun dispose() {
        cancelActive()
        outlineProvider = null
    }
}
