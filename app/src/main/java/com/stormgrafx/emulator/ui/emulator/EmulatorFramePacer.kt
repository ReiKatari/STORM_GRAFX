package com.stormgrafx.emulator.ui.emulator

import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.locks.LockSupport

/**
 * STORM Gold-Standard Choreographer + Hybrid LockSupport.parkNanos Frame Pacer (GRAFX-025):
 * - Eliminates CPU-burning busy spin-wait loops.
 * - Aligns with display VSync ticks via Choreographer while preserving authentic NEC frame rates
 *   (55.4 Hz PC-88, 56.4 Hz PC-98, 59.826 Hz PCE/TG-16, 59.94 Hz PC-FX).
 * - Supports fractional Fast-Forward accumulators (1.5x, 2x, 3x, 4x, 8x, MAX) and Slow-Motion.
 */
internal class EmulatorFramePacer {
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val vsyncActive = AtomicBoolean(false)
    private val lastVsyncNs = AtomicLong(0L)
    @Volatile private var waiterThread: Thread? = null

    @Volatile private var targetFps: Float = 59.826f
    private var ffAccumulator: Float = 0f

    private var fpsWindowStartNs: Long = 0L
    private var fpsFrameCount: Int = 0
    @Volatile var measuredFps: Float = 0f
        private set

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            lastVsyncNs.set(frameTimeNanos)
            waiterThread?.let { LockSupport.unpark(it) }
            if (vsyncActive.get()) {
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
    }

    fun start() {
        if (vsyncActive.compareAndSet(false, true)) {
            mainHandler.post {
                if (vsyncActive.get()) {
                    Choreographer.getInstance().postFrameCallback(frameCallback)
                }
            }
        }
    }

    fun stop() {
        vsyncActive.set(false)
        waiterThread?.let { LockSupport.unpark(it) }
        mainHandler.post {
            runCatching { Choreographer.getInstance().removeFrameCallback(frameCallback) }
        }
    }

    fun updateTargetFps(fps: Float) {
        if (fps in 30f..120f) {
            targetFps = fps
        }
    }

    fun getTargetFps(): Float = targetFps

    fun baseFrameDurationNs(): Long =
        (1_000_000_000.0 / targetFps.coerceIn(30f, 120f).toDouble()).toLong()

    fun resetFastForwardAccumulator() {
        ffAccumulator = 0f
    }

    /**
     * Computes how many core frames to execute this tick during Fast-Forward:
     * - multiplier <= 0f means MAX (uncapped, steps 4 frames per present tick to stay responsive)
     * - multiplier 1.5f..8.0f uses fractional accumulator for exact 1.5x / 2x / 3x / 4x / 8x pacing
     */
    fun computeFastForwardSteps(multiplier: Float): Int {
        if (multiplier <= 0f || multiplier >= 12f) {
            ffAccumulator = 0f
            return 16
        }
        if (multiplier < 1.0f) {
            ffAccumulator = 0f
            return 1
        }
        ffAccumulator += multiplier.coerceIn(1.0f, 10.0f)
        val steps = ffAccumulator.toInt().coerceAtLeast(1)
        ffAccumulator -= steps.toFloat()
        return steps
    }

    /**
     * Hybrid LockSupport.parkNanos frame wait (ZERO tight busy spin-wait!).
     */
    fun parkUntilNs(
        targetNs: Long,
        thermalThrottle: Boolean,
        shouldContinue: () -> Boolean,
    ) {
        val currentThread = Thread.currentThread()
        waiterThread = currentThread
        try {
            while (shouldContinue()) {
                val remainingNs = targetNs - System.nanoTime()
                if (remainingNs <= 0L) break
                if (thermalThrottle) {
                    LockSupport.parkNanos(remainingNs)
                    break
                }
                when {
                    remainingNs > 1_200_000L -> LockSupport.parkNanos(remainingNs - 600_000L)
                    remainingNs > 250_000L -> LockSupport.parkNanos(remainingNs - 100_000L)
                    else -> LockSupport.parkNanos(remainingNs)
                }
            }
        } finally {
            if (waiterThread === currentThread) {
                waiterThread = null
            }
        }
    }

    /**
     * Updates rolling FPS readout every 500ms; returns updated FPS when window rolls over, else null.
     */
    fun recordFrameAndSampleFps(): Float? {
        val now = System.nanoTime()
        if (fpsWindowStartNs == 0L) {
            fpsWindowStartNs = now
            fpsFrameCount = 1
            return null
        }
        fpsFrameCount++
        val elapsedNs = now - fpsWindowStartNs
        if (elapsedNs >= 500_000_000L) {
            val fps = (fpsFrameCount * 1_000_000_000.0 / elapsedNs.toDouble()).toFloat()
            measuredFps = fps
            fpsWindowStartNs = now
            fpsFrameCount = 0
            return fps
        }
        return null
    }
}
