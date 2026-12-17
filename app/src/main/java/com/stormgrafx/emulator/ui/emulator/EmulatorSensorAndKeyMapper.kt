package com.stormgrafx.emulator.ui.emulator

import android.app.Activity
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.KeyEvent
import android.view.Surface
import com.stormgrafx.emulator.data.GrafxPrefs
import ru.stormgames.grafx.NativeCore

internal fun mapAndroidKeyToNecScancode(keyCode: Int, event: KeyEvent?): Int = when (keyCode) {
    KeyEvent.KEYCODE_ESCAPE -> NativeCore.NEC_KEY_ESC
    KeyEvent.KEYCODE_ENTER -> NativeCore.NEC_KEY_RETURN
    KeyEvent.KEYCODE_NUMPAD_ENTER -> NativeCore.NEC_KEY_KP_ENTER
    KeyEvent.KEYCODE_SPACE -> NativeCore.NEC_KEY_SPACE
    KeyEvent.KEYCODE_DEL -> NativeCore.NEC_KEY_BACKSPACE
    KeyEvent.KEYCODE_FORWARD_DEL -> NativeCore.NEC_KEY_DEL
    KeyEvent.KEYCODE_INSERT -> NativeCore.NEC_KEY_INS
    KeyEvent.KEYCODE_MOVE_HOME -> NativeCore.NEC_KEY_HOME_CLR
    KeyEvent.KEYCODE_PAGE_UP -> NativeCore.NEC_KEY_ROLL_UP
    KeyEvent.KEYCODE_PAGE_DOWN -> NativeCore.NEC_KEY_ROLL_DOWN
    KeyEvent.KEYCODE_CAPS_LOCK -> NativeCore.NEC_KEY_CAPS
    KeyEvent.KEYCODE_TAB -> NativeCore.NEC_KEY_TAB
    KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> NativeCore.NEC_KEY_SHIFT
    KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> NativeCore.NEC_KEY_CTRL
    KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> NativeCore.NEC_KEY_GRAPH
    KeyEvent.KEYCODE_BREAK -> NativeCore.NEC_KEY_STOP
    KeyEvent.KEYCODE_DPAD_UP -> NativeCore.NEC_KEY_UP
    KeyEvent.KEYCODE_DPAD_DOWN -> NativeCore.NEC_KEY_DOWN
    KeyEvent.KEYCODE_DPAD_LEFT -> NativeCore.NEC_KEY_LEFT
    KeyEvent.KEYCODE_DPAD_RIGHT -> NativeCore.NEC_KEY_RIGHT
    KeyEvent.KEYCODE_F1 -> NativeCore.NEC_KEY_F1
    KeyEvent.KEYCODE_F2 -> NativeCore.NEC_KEY_F2
    KeyEvent.KEYCODE_F3 -> NativeCore.NEC_KEY_F3
    KeyEvent.KEYCODE_F4 -> NativeCore.NEC_KEY_F4
    KeyEvent.KEYCODE_F5 -> NativeCore.NEC_KEY_F5
    KeyEvent.KEYCODE_F6 -> NativeCore.NEC_KEY_F6
    KeyEvent.KEYCODE_F7 -> NativeCore.NEC_KEY_F7
    KeyEvent.KEYCODE_F8 -> NativeCore.NEC_KEY_F8
    KeyEvent.KEYCODE_F9 -> NativeCore.NEC_KEY_F9
    KeyEvent.KEYCODE_F10 -> NativeCore.NEC_KEY_F10
    KeyEvent.KEYCODE_NUMPAD_0 -> NativeCore.NEC_KEY_KP_0
    KeyEvent.KEYCODE_NUMPAD_1 -> NativeCore.NEC_KEY_KP_1
    KeyEvent.KEYCODE_NUMPAD_2 -> NativeCore.NEC_KEY_KP_2
    KeyEvent.KEYCODE_NUMPAD_3 -> NativeCore.NEC_KEY_KP_3
    KeyEvent.KEYCODE_NUMPAD_4 -> NativeCore.NEC_KEY_KP_4
    KeyEvent.KEYCODE_NUMPAD_5 -> NativeCore.NEC_KEY_KP_5
    KeyEvent.KEYCODE_NUMPAD_6 -> NativeCore.NEC_KEY_KP_6
    KeyEvent.KEYCODE_NUMPAD_7 -> NativeCore.NEC_KEY_KP_7
    KeyEvent.KEYCODE_NUMPAD_8 -> NativeCore.NEC_KEY_KP_8
    KeyEvent.KEYCODE_NUMPAD_9 -> NativeCore.NEC_KEY_KP_9
    KeyEvent.KEYCODE_NUMPAD_ADD -> NativeCore.NEC_KEY_KP_PLUS
    KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> NativeCore.NEC_KEY_KP_MINUS
    KeyEvent.KEYCODE_NUMPAD_MULTIPLY -> NativeCore.NEC_KEY_KP_MUL
    KeyEvent.KEYCODE_NUMPAD_DIVIDE -> NativeCore.NEC_KEY_KP_DIV
    KeyEvent.KEYCODE_NUMPAD_DOT -> NativeCore.NEC_KEY_KP_DOT
    else -> {
        val ch = event?.unicodeChar ?: 0
        if (ch in 0x20..0x7E) NativeCore.NEC_KEY_ASCII_BASE + ch else NativeCore.NEC_KEY_NONE
    }
}

internal class EmulatorDepthSensorController(
    private val activity: Activity,
    private val getNativeHandle: () -> Long,
) : SensorEventListener {
    companion object {
        private const val DEPTH_3D_GYRO_PARALLAX = 1
    }

    private var sensorManager: SensorManager? = null
    @Volatile var activeDepth3dMode: Int = 0
    @Volatile private var depthUsesRotationVector: Boolean = false
    @Volatile private var hasDepthBaseline: Boolean = false
    @Volatile private var baseDepthPitch: Float = 0f
    @Volatile private var baseDepthRoll: Float = 0f
    @Volatile private var smoothDepthTiltX: Float = 0f
    @Volatile private var smoothDepthTiltY: Float = 0f
    private val depthRotMatrix = FloatArray(9)
    private val depthRemappedMatrix = FloatArray(9)
    private val depthOrientAngles = FloatArray(3)

    fun attach() {
        sensorManager = activity.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }

    fun registerSensorsIfNeeded() {
        val mgr = sensorManager ?: return
        mgr.unregisterListener(this)
        depthUsesRotationVector = false
        hasDepthBaseline = false
        smoothDepthTiltX = 0f
        smoothDepthTiltY = 0f
        if (GrafxPrefs.coreConfigState.value.depth3dMode != DEPTH_3D_GYRO_PARALLAX) return
        val rotSensor = mgr.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: mgr.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rotSensor != null) {
            depthUsesRotationVector = true
            mgr.registerListener(this, rotSensor, SensorManager.SENSOR_DELAY_GAME)
        } else {
            mgr.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
                mgr.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
        }
    }

    fun unregisterSensors() {
        sensorManager?.unregisterListener(this)
    }

    fun resetDepthTilt() {
        smoothDepthTiltX = 0f
        smoothDepthTiltY = 0f
        hasDepthBaseline = false
        runCatching { NativeCore.nativeSetDepth3dTilt(0f, 0f) }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || getNativeHandle() == 0L) return
        if (GrafxPrefs.coreConfigState.value.depth3dMode != DEPTH_3D_GYRO_PARALLAX) return
        val dispRot = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display?.rotation ?: Surface.ROTATION_0
        } else {
            @Suppress("DEPRECATION")
            activity.windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        }
        when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR, Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(depthRotMatrix, event.values)
                val (axisX, axisY) = when (dispRot) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(depthRotMatrix, axisX, axisY, depthRemappedMatrix)
                SensorManager.getOrientation(depthRemappedMatrix, depthOrientAngles)
                updateDepthParallaxTilt(depthOrientAngles[2], depthOrientAngles[1])
            }
            Sensor.TYPE_ACCELEROMETER -> if (!depthUsesRotationVector) {
                val ax = event.values[0] / 9.81f
                val ay = event.values[1] / 9.81f
                val (rx, ry) = when (dispRot) {
                    Surface.ROTATION_90 -> -ay to ax
                    Surface.ROTATION_180 -> -ax to -ay
                    Surface.ROTATION_270 -> ay to -ax
                    else -> ax to ay
                }
                updateDepthParallaxTilt(rx.coerceIn(-1f, 1f), ry.coerceIn(-1f, 1f))
            }
        }
    }

    private fun updateDepthParallaxTilt(rawRoll: Float, rawPitch: Float) {
        if (!hasDepthBaseline) {
            baseDepthRoll = rawRoll
            baseDepthPitch = rawPitch
            hasDepthBaseline = true
            return
        }
        val targetX = ((rawRoll - baseDepthRoll) / 0.42f).coerceIn(-1f, 1f)
        val targetY = ((rawPitch - baseDepthPitch) / 0.42f).coerceIn(-1f, 1f)
        smoothDepthTiltX += (targetX - smoothDepthTiltX) * 0.18f
        smoothDepthTiltY += (targetY - smoothDepthTiltY) * 0.18f
        NativeCore.nativeSetDepth3dTilt(smoothDepthTiltX.coerceIn(-1f, 1f), smoothDepthTiltY.coerceIn(-1f, 1f))
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
