package com.my.dialer.telecom

import android.graphics.RectF
import android.os.SystemClock

enum class CallUiState {
    IDLE,
    INCOMING_POPUP_ENTERING,
    INCOMING_POPUP_VISIBLE,
    POPUP_EXPANDING_TO_FULLSCREEN,
    FULLSCREEN_INCOMING,
    COLLAPSING_TO_POPUP,
    ANSWER_REQUESTED,
    ANSWER_EXIT_ANIMATING,
    ONGOING_CALL,
    DECLINE_REQUESTED,
    DECLINE_EXIT_ANIMATING,
    EXTERNAL_DISMISS_ANIMATING,
    CLEANUP
}

/**
 * Thread-safe state coordinator for popup <-> full-screen call handoffs.
 */
object CallPresentationCoordinator {
    @Volatile var state: CallUiState = CallUiState.IDLE
        private set
    @Volatile var activeSessionId: Long = 0L
        private set
    @Volatile var activeTransitionToken: Long = 0L
        private set
    @Volatile var lastKnownPopupScreenRect: RectF? = null
    @Volatile var tapT5Ns: Long = 0L

    fun log(msg: String) {
        android.util.Log.d("CallCoordinator", msg)
    }

    fun logEvent(event: String, detail: String = "") {
        android.util.Log.d("CallCoordinator", if (detail.isEmpty()) event else "$event: $detail")
    }

    fun startFramePacingMonitor(@Suppress("UNUSED_PARAMETER") tag: String) {}
    fun stopFramePacingMonitor() {}

    fun isExitAnimating(): Boolean =
        state == CallUiState.ANSWER_EXIT_ANIMATING ||
            state == CallUiState.DECLINE_EXIT_ANIMATING ||
            state == CallUiState.EXTERNAL_DISMISS_ANIMATING

    fun isActionOrExitInProgress(): Boolean =
        state == CallUiState.ANSWER_REQUESTED ||
            state == CallUiState.DECLINE_REQUESTED ||
            isExitAnimating()

    @Synchronized
    fun startNewSession(): Long {
        val next = ++activeSessionId
        activeTransitionToken = 0L
        lastKnownPopupScreenRect = null
        state = CallUiState.IDLE
        return next
    }

    @Synchronized
    fun transitionTo(newState: CallUiState, sessionId: Long = activeSessionId): Boolean {
        if (sessionId != activeSessionId && newState != CallUiState.IDLE && newState != CallUiState.CLEANUP) {
            return false
        }
        state = newState
        return true
    }

    @Synchronized
    fun transitionTo(newState: CallUiState, @Suppress("UNUSED_PARAMETER") reason: String): Boolean {
        state = newState
        return true
    }

    @Synchronized
    fun beginPopupExpand(): Long {
        if (state != CallUiState.INCOMING_POPUP_ENTERING &&
            state != CallUiState.INCOMING_POPUP_VISIBLE &&
            state != CallUiState.COLLAPSING_TO_POPUP
        ) {
            return 0L
        }
        val token = ++activeTransitionToken
        state = CallUiState.POPUP_EXPANDING_TO_FULLSCREEN
        return token
    }

    @Synchronized
    fun beginCollapseToPopup(): Long {
        if (state != CallUiState.FULLSCREEN_INCOMING && state != CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
            return 0L
        }
        val token = ++activeTransitionToken
        state = CallUiState.COLLAPSING_TO_POPUP
        return token
    }

    @Synchronized
    fun completeCollapseToPopup(token: Long) {
        if (token == activeTransitionToken && state == CallUiState.COLLAPSING_TO_POPUP) {
            state = CallUiState.INCOMING_POPUP_VISIBLE
        }
    }

    fun onActivityFirstFrameTakeover(token: Long) {
        if (token != 0L && token == activeTransitionToken && state == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
            FloatingCallPopupManager.detachForSeamlessTakeover(token)
        }
    }

    @Synchronized
    fun completePopupExpand(token: Long) {
        if (token == activeTransitionToken && state == CallUiState.POPUP_EXPANDING_TO_FULLSCREEN) {
            state = CallUiState.FULLSCREEN_INCOMING
        }
    }

    @Synchronized
    fun resetToIdleIfNotExiting(@Suppress("UNUSED_PARAMETER") reason: String = "") {
        if (isExitAnimating()) return
        state = CallUiState.IDLE
        activeTransitionToken = 0L
    }

    @Synchronized
    fun forceIdle() {
        state = CallUiState.IDLE
        activeTransitionToken = 0L
    }

    @Suppress("unused")
    fun nowMs(): Long = SystemClock.elapsedRealtime()
}
