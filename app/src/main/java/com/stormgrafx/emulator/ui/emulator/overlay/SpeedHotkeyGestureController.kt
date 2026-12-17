package com.stormgrafx.emulator.ui.emulator.overlay

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal object SpeedHotkeyGestureTiming {
    const val HOLD_THRESHOLD_MS = 260L
    const val DOUBLE_TAP_WINDOW_MS = 280L
}

/**
 * Unified 3-gesture state machine for Fast-Forward & Rewind hotkeys (Rule 27):
 * - Single short tap (< 260ms) -> Toggle ON / OFF immediately on release.
 * - Press-and-hold (>= 260ms) -> Momentary active while held, turns OFF on release (never opens wheel).
 * - Fast Double-Tap (2nd down <= 280ms after 1st short tap up) -> Restores pre-tap toggle state
 *   cleanly and opens the Circular Speed Radial Wheel.
 */
internal class SpeedHotkeyGestureController(
    private val holdThresholdMs: Long = SpeedHotkeyGestureTiming.HOLD_THRESHOLD_MS,
    private val doubleTapWindowMs: Long = SpeedHotkeyGestureTiming.DOUBLE_TAP_WINDOW_MS,
    private val isActive: () -> Boolean,
    private val onSetActive: (Boolean) -> Unit,
    private val onOpenSpeedWheel: () -> Unit,
) {
    private var isPressed = false
    private var pressDownMs = 0L
    private var preTapActiveState = false
    private var holdActivated = false
    private var awaitingSecondTap = false
    private var firstTapUpMs = 0L
    private var suppressUntilUp = false

    fun onPressDown(nowMs: Long): Boolean {
        isPressed = true
        pressDownMs = nowMs
        holdActivated = false

        if (awaitingSecondTap && (nowMs - firstTapUpMs) <= doubleTapWindowMs) {
            awaitingSecondTap = false
            suppressUntilUp = true
            onSetActive(preTapActiveState)
            onOpenSpeedWheel()
            return false
        }

        awaitingSecondTap = false
        suppressUntilUp = false
        preTapActiveState = isActive()
        return true
    }

    fun onHoldTimerFired(nowMs: Long) {
        if (!isPressed || suppressUntilUp || holdActivated) return
        if ((nowMs - pressDownMs) >= holdThresholdMs) {
            holdActivated = true
            awaitingSecondTap = false
            onSetActive(true)
        }
    }

    fun onRelease(nowMs: Long) {
        if (!isPressed) return
        isPressed = false
        if (suppressUntilUp) {
            suppressUntilUp = false
            return
        }
        if (holdActivated || (nowMs - pressDownMs) >= holdThresholdMs) {
            holdActivated = false
            awaitingSecondTap = false
            onSetActive(false)
            return
        }
        val next = !preTapActiveState
        onSetActive(next)
        awaitingSecondTap = true
        firstTapUpMs = nowMs
    }

    fun onCancel() {
        val wasHold = holdActivated
        isPressed = false
        holdActivated = false
        suppressUntilUp = false
        if (wasHold) {
            onSetActive(false)
        }
    }
}

internal fun Modifier.speedHotkeyGestures(
    key: Any,
    scope: CoroutineScope,
    controller: SpeedHotkeyGestureController,
    onPressedChanged: (Boolean) -> Unit,
): Modifier = pointerInput(key) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        onPressedChanged(true)
        val armHold = controller.onPressDown(SystemClock.uptimeMillis())
        var holdJob: Job? = null
        if (armHold) {
            holdJob = scope.launch {
                delay(SpeedHotkeyGestureTiming.HOLD_THRESHOLD_MS)
                controller.onHoldTimerFired(SystemClock.uptimeMillis())
            }
        }
        val up = waitForUpOrCancellation()
        holdJob?.cancel()
        onPressedChanged(false)
        if (up != null) {
            controller.onRelease(SystemClock.uptimeMillis())
        } else {
            controller.onCancel()
        }
    }
}
