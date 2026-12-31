package com.my.dialer.telecom

import android.content.Context
import android.graphics.Outline
import android.provider.Settings
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.PathInterpolator

class DynamicRoundOutlineProvider(var radiusPx: Float) : ViewOutlineProvider() {
    override fun getOutline(view: View, outline: Outline) {
        outline.setRoundRect(0, 0, view.width, view.height, radiusPx.coerceAtLeast(0f))
    }
}

object CallMotionTokens {
    const val PRESS_DOWN_MS = 60L
    const val PRESS_RELEASE_MS = 95L
    const val POPUP_ENTER_DURATION = 340L
    const val POPUP_EXIT_DURATION = 260L
    const val EXTEND_DURATION = 420L
    const val REVERSE_EXTEND_DURATION = 360L
    const val ACCEPT_COMMIT_DURATION = 340L
    const val DECLINE_DISMISS_DURATION = 300L

    const val POPUP_CORNER_DP = 24f
    const val CAPSULE_CORNER_DP = 36f

    val primaryEaseOut = PathInterpolator(0.20f, 1.0f, 0.30f, 1.0f)
    val secondaryEaseInOut = PathInterpolator(0.38f, 0.0f, 0.22f, 1.0f)

    fun getAnimatorScale(c: Context): Float = runCatching {
        Settings.Global.getFloat(c.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f).coerceAtLeast(0f)

    fun isMotionDisabled(c: Context): Boolean = getAnimatorScale(c) <= 0.01f

    fun phaseProgress(masterT: Float, start: Float, end: Float): Float {
        if (end <= start) return if (masterT >= end) 1f else 0f
        return ((masterT - start) / (end - start)).coerceIn(0f, 1f)
    }
}
