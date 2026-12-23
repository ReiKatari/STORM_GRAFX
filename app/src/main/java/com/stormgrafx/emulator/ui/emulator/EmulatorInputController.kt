package com.stormgrafx.emulator.ui.emulator

import android.app.Activity
import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.GamepadAxisBinding
import com.stormgrafx.emulator.model.OverlayLayoutPreset
import com.stormgrafx.emulator.model.PhysicalAction
import com.stormgrafx.emulator.model.PlayerPortRouter
import com.stormgrafx.emulator.model.RightStickMode
import com.stormgrafx.emulator.model.SystemOverlayProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.stormgames.grafx.NativeCore
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Multi-controller 1P-5P Multitap + Right Stick + NEC Mouse/Keyboard Controller:
 * - Routes up to 5 physical Android InputDevices independently to nativeSetKeysPort(h, 0..4, mask) (GRAFX-050).
 * - Guards ALL nativeSetAnalogInput & setMouseEnabled calls with coreLock (GRAFX-038).
 * - Uses localized R.string.toast_nec_mouse_status (GRAFX-065).
 */
internal class EmulatorInputController(
    private val activity: Activity,
    private val scope: CoroutineScope,
    private val coreLock: ReentrantLock,
    private val getNativeHandle: () -> Long,
    private val getActiveSystem: () -> ConsoleSystem,
    private val getVideoSize: () -> Pair<Int, Int>,
    private val isPauseMenuOpen: () -> Boolean,
    private val isMissingBiosOpen: () -> Boolean,
    private val onTogglePauseMenu: () -> Unit,
    private val onToggleFastForward: () -> Unit,
    private val onSetFastForwardHeld: (Boolean) -> Unit,
    private val onSetRewindHold: (Boolean) -> Unit,
    private val onQuickSave: () -> Unit,
    private val onQuickLoad: () -> Unit,
    private val onTranslate: () -> Unit,
    private val onToggleKeyboard: () -> Unit,
    private val showToast: (String) -> Unit,
) {
    companion object {
        private const val MAX_PCE_PORTS = 5
    }

    val sensors = EmulatorDepthSensorController(activity, getNativeHandle)
    val isGamepadConnectedState = mutableStateOf(false)
    val rightStickVisualKeyMaskState = mutableIntStateOf(0)
    val rightStickDeflectedState = mutableStateOf(false)
    val necMouseEnabledState = mutableStateOf(false)
    val cursorNormXState = mutableFloatStateOf(0.5f)
    val cursorNormYState = mutableFloatStateOf(0.5f)

    private val touchKeyMask = AtomicInteger(0)
    private val rightStickKeyMask = AtomicInteger(0)
    private val portPhysicalMasks = Array(MAX_PCE_PORTS) { AtomicInteger(0) }
    private val portAxisActionMasks = Array(MAX_PCE_PORTS) { AtomicInteger(0) }
    private val deviceToPort = ConcurrentHashMap<Int, Int>()
    private val cachedKeyBindingsByPort = Array(2) { IntArray(PhysicalAction.entries.size) }
    private val cachedDeadzonesByPort = floatArrayOf(0.18f, 0.18f)
    private val activeAxisHotkeys = Array(MAX_PCE_PORTS) { BooleanArray(PhysicalAction.entries.size) }

    @Volatile private var physLx: Float = 0f
    @Volatile private var physLy: Float = 0f
    @Volatile private var physRx: Float = 0f
    @Volatile private var physRy: Float = 0f
    @Volatile private var virtRx: Float = 0f
    @Volatile private var virtRy: Float = 0f
    @Volatile var nativeMouseCurrentlyEnabled: Boolean = false
    @Volatile var mouseButtonsMask: Int = 0
    private var mouseAccumX: Float = 0f
    private var mouseAccumY: Float = 0f
    var trackpadAccumX: Float = 0f
    var trackpadAccumY: Float = 0f
    private var rightStickHotkeyLatch: Int = 0
    private var lastMouseX: Float = Float.NaN
    private var lastMouseY: Float = Float.NaN

    private val mainHandler = Handler(Looper.getMainLooper())
    private var inputManager: InputManager? = null
    private val inputDeviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refreshConnectedGamepads()
        override fun onInputDeviceRemoved(deviceId: Int) = refreshConnectedGamepads()
        override fun onInputDeviceChanged(deviceId: Int) = refreshConnectedGamepads()
    }

    fun refreshKeyMappingsCache() {
        for (portIdx in 0..1) {
            for (action in PhysicalAction.entries) {
                cachedKeyBindingsByPort[portIdx][action.ordinal] = GrafxPrefs.getKeyCodeForAction(portIdx, action)
            }
            cachedDeadzonesByPort[portIdx] = GrafxPrefs.getGamepadDeadzonePercent(portIdx) / 100f
        }
    }

    fun clearAxisAndHotkeyState() {
        for (port in 0 until MAX_PCE_PORTS) {
            activeAxisHotkeys[port].fill(false)
            if (portAxisActionMasks[port].getAndSet(0) != 0) {
                pushPortKeys(port)
            }
        }
    }

    private fun getCachedBinding(port: Int, action: PhysicalAction): Int {
        val idx = if (port == 1) 1 else 0
        return cachedKeyBindingsByPort[idx][action.ordinal]
    }

    private fun getCachedDeadzone(port: Int): Float {
        val idx = if (port == 1) 1 else 0
        return cachedDeadzonesByPort[idx].coerceIn(0.05f, 0.50f)
    }

    fun attach() {
        refreshKeyMappingsCache()
        inputManager = activity.getSystemService(Context.INPUT_SERVICE) as? InputManager
        sensors.attach()
        refreshConnectedGamepads()
        inputManager?.registerInputDeviceListener(inputDeviceListener, mainHandler)
    }

    fun detach() {
        runCatching { inputManager?.unregisterInputDeviceListener(inputDeviceListener) }
        sensors.unregisterSensors()
    }

    private fun isRealPhysicalGamepad(d: InputDevice?): Boolean {
        if (d == null || d.isVirtual) return false
        val nameLower = d.name.orEmpty().lowercase()
        if ("fingerprint" in nameLower || "fpc" == nameLower || "touchscreen" in nameLower || "sensor" in nameLower) {
            return false
        }
        val src = d.sources
        val hasGamepad = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        val hasJoystick = (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        if (!hasGamepad && !hasJoystick) return false
        val hasPadKeys = d.hasKeys(
            KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BUTTON_X,
            KeyEvent.KEYCODE_BUTTON_Y,
            KeyEvent.KEYCODE_BUTTON_1,
            KeyEvent.KEYCODE_BUTTON_START,
            KeyEvent.KEYCODE_DPAD_UP,
        ).any { it }
        val hasStickAxes = hasJoystick && d.motionRanges.any {
            it.axis == MotionEvent.AXIS_X || it.axis == MotionEvent.AXIS_Y
        }
        return hasGamepad || hasPadKeys || hasStickAxes
    }

    fun refreshConnectedGamepads() {
        val padIds = runCatching {
            InputDevice.getDeviceIds().filter { id ->
                isRealPhysicalGamepad(InputDevice.getDevice(id))
            }.sorted()
        }.getOrDefault(emptyList())

        isGamepadConnectedState.value = padIds.isNotEmpty()
        val activeSet = padIds.toSet()
        deviceToPort.keys.removeIf { it !in activeSet }
        for (id in padIds) {
            if (!deviceToPort.containsKey(id)) {
                val usedPorts = deviceToPort.values.toSet()
                val freePort = (0 until MAX_PCE_PORTS).firstOrNull { it !in usedPorts } ?: 0
                deviceToPort[id] = freePort
            }
        }
        val assignedPorts = deviceToPort.values.toSet()
        for (port in 1 until MAX_PCE_PORTS) {
            if (port !in assignedPorts && portPhysicalMasks[port].getAndSet(0) != 0) {
                pushPortKeys(port)
            }
        }
    }

    private fun resolvePortForDevice(deviceId: Int): Int {
        if (deviceId <= 0) return 0
        val swap = GrafxPrefs.coreConfigState.value.swapPlayersP1P2
        deviceToPort[deviceId]?.let { slot ->
            return PlayerPortRouter.resolvePhysicalPort(slot, swap, MAX_PCE_PORTS)
        }
        val dev = InputDevice.getDevice(deviceId)
        if (!isRealPhysicalGamepad(dev)) return 0
        val used = deviceToPort.values.toSet()
        val slot = (0 until MAX_PCE_PORTS).firstOrNull { it !in used } ?: 0
        deviceToPort[deviceId] = slot
        return PlayerPortRouter.resolvePhysicalPort(slot, swap, MAX_PCE_PORTS)
    }

    fun setTouchKeyMask(mask: Int) {
        touchKeyMask.set(mask)
        pushPortKeys(0)
    }

    fun pulseModeAButton() {
        scope.launch {
            val h = getNativeHandle()
            if (h == 0L) return@launch
            val cur = touchKeyMask.get() or portPhysicalMasks[0].get() or rightStickKeyMask.get()
            coreLock.withLock {
                if (getNativeHandle() != 0L) NativeCore.nativeSetKeysPort(h, 0, cur or NativeCore.KEY_MODE_A)
            }
            delay(80L)
            pushPortKeys(0)
        }
    }

    fun pushPortKeys(port: Int) {
        val h = getNativeHandle()
        if (h == 0L) return
        val safePort = port.coerceIn(0, MAX_PCE_PORTS - 1)
        val combined = PlayerPortRouter.computePortMask(
            port = safePort,
            activeVirtualPort = 0,
            touchMask = touchKeyMask.get(),
            physicalMask = portPhysicalMasks[safePort].get(),
            axisActionMask = portAxisActionMasks[safePort].get(),
            rightStickMask = rightStickKeyMask.get(),
        )
        NativeCore.nativeSetKeysPort(h, safePort, combined)
    }

    fun sendMouseEvent(dx: Int, dy: Int, buttons: Int) {
        coreLock.withLock {
            val h = getNativeHandle()
            if (h != 0L) NativeCore.nativeSendMouse(h, dx, dy, buttons)
        }
    }

    suspend fun sendMouseClick(buttonBit: Int) {
        val nextDown = mouseButtonsMask or buttonBit
        mouseButtonsMask = nextDown
        sendMouseEvent(0, 0, nextDown)
        delay(45L)
        val nextUp = mouseButtonsMask and buttonBit.inv()
        mouseButtonsMask = nextUp
        sendMouseEvent(0, 0, nextUp)
    }

    fun setMouseButton(buttonBit: Int, pressed: Boolean) {
        val next = if (pressed) mouseButtonsMask or buttonBit else mouseButtonsMask and buttonBit.inv()
        if (next != mouseButtonsMask) {
            mouseButtonsMask = next
            sendMouseEvent(0, 0, next)
        } else if (pressed) {
            sendMouseEvent(0, 0, next)
        }
    }

    fun toggleNecMouseMode(explicit: Boolean? = null) {
        val next = explicit ?: !necMouseEnabledState.value
        necMouseEnabledState.value = next
        nativeMouseCurrentlyEnabled = next
        coreLock.withLock {
            val h = getNativeHandle()
            if (h != 0L) NativeCore.nativeSetMouseEnabled(h, next)
        }
        if (!next && mouseButtonsMask != 0) {
            mouseButtonsMask = 0
            sendMouseEvent(0, 0, 0)
        }
        val stateLabel = activity.getString(if (next) R.string.enabled else R.string.disabled)
        showToast(activity.getString(R.string.toast_nec_mouse_status, stateLabel))
    }

    fun overlayModeToPauseInt(mode: RightStickMode, system: ConsoleSystem): Int = when (mode) {
        RightStickMode.OFF -> 0
        RightStickMode.DPAD_MIRROR -> 1
        RightStickMode.NEC_MOUSE -> 2
        RightStickMode.FACE_BUTTONS, RightStickMode.HOTKEYS -> 3
        RightStickMode.AUTO -> if (system.isComputer || necMouseEnabledState.value) 2 else 3
    }

    fun applyPauseRightStickMode(system: ConsoleSystem, modeInt: Int) {
        val mapped = when (modeInt) {
            0 -> RightStickMode.OFF
            1 -> RightStickMode.DPAD_MIRROR
            2 -> RightStickMode.NEC_MOUSE
            3 -> RightStickMode.FACE_BUTTONS
            else -> RightStickMode.AUTO
        }
        GrafxPrefs.updateOverlayProfile(system) {
            it.copy(rightStickMode = mapped, showRightStick = mapped != RightStickMode.OFF)
        }
        val wantMouse = mapped == RightStickMode.NEC_MOUSE || necMouseEnabledState.value
        if (nativeMouseCurrentlyEnabled != wantMouse) {
            nativeMouseCurrentlyEnabled = wantMouse
            coreLock.withLock {
                val h = getNativeHandle()
                if (h != 0L) NativeCore.nativeSetMouseEnabled(h, wantMouse)
            }
        }
        if (mapped == RightStickMode.OFF) clearRightStickDigitalState()
    }

    fun resolveEffectiveRightStickMode(
        profile: SystemOverlayProfile,
        system: ConsoleSystem = getActiveSystem(),
    ): RightStickMode = when (profile.rightStickMode) {
        RightStickMode.AUTO -> if (system.isComputer || necMouseEnabledState.value) RightStickMode.NEC_MOUSE else RightStickMode.FACE_BUTTONS
        else -> profile.rightStickMode
    }

    private fun applyRadialDeadzone(x: Float, y: Float, deadzone: Float): Pair<Float, Float> {
        val dz = deadzone.coerceIn(0.02f, 0.85f)
        val mag = hypot(x, y)
        if (mag <= dz || mag < 1e-5f) return 0f to 0f
        val factor = ((mag - dz) / (1f - dz)).coerceIn(0f, 1f) / mag
        return (x * factor).coerceIn(-1f, 1f) to (y * factor).coerceIn(-1f, 1f)
    }

    private fun combinedRightStick(): Pair<Float, Float> =
        (physRx + virtRx).coerceIn(-1f, 1f) to (physRy + virtRy).coerceIn(-1f, 1f)

    private fun updateRightStickDeflectedFlag() {
        val (rx, ry) = combinedRightStick()
        val deflected = hypot(rx, ry) > 0.1f
        if (rightStickDeflectedState.value != deflected) rightStickDeflectedState.value = deflected
    }

    // GRAFX-038: coreLock guards setAnalogInput against JNI concurrency races
    private fun pushRightStickAnalogLockedSafe() {
        val (rx, ry) = combinedRightStick()
        val lxShort = (physLx.coerceIn(-1f, 1f) * 32767f).roundToInt()
        val lyShort = (physLy.coerceIn(-1f, 1f) * 32767f).roundToInt()
        val rxShort = (rx * 32767f).roundToInt()
        val ryShort = (ry * 32767f).roundToInt()
        coreLock.withLock {
            val h = getNativeHandle()
            if (h != 0L) NativeCore.setAnalogInput(h, lxShort, lyShort, rxShort, ryShort)
        }
    }

    fun updateVirtualRightStick(rx: Float, ry: Float) {
        val dz = GrafxPrefs.getOverlayProfile(getActiveSystem()).rightStickDeadzonePercent / 100f
        val (dzRx, dzRy) = applyRadialDeadzone(rx, ry, dz)
        virtRx = dzRx; virtRy = dzRy
        updateRightStickDeflectedFlag()
        pushRightStickAnalogLockedSafe()
    }

    private fun setRightStickDigitalMask(mask: Int) {
        if (rightStickKeyMask.getAndSet(mask) != mask) {
            rightStickVisualKeyMaskState.intValue = mask
            pushPortKeys(0)
        } else if (rightStickVisualKeyMaskState.intValue != mask) {
            rightStickVisualKeyMaskState.intValue = mask
        }
    }

    fun clearRightStickDigitalState() {
        if ((rightStickHotkeyLatch and 2) != 0) {
            onSetRewindHold(false)
        }
        setRightStickDigitalMask(0)
        mouseAccumX = 0f; mouseAccumY = 0f
        trackpadAccumX = 0f; trackpadAccumY = 0f
        rightStickHotkeyLatch = 0
        if (rightStickDeflectedState.value) rightStickDeflectedState.value = false
    }

    private fun hasRightStickBinding(positiveX: Boolean? = null, positiveY: Boolean? = null): Boolean {
        for (action in PhysicalAction.entries) {
            val code = getCachedBinding(0, action)
            if (!GamepadAxisBinding.isAxis(code)) continue
            val axis = GamepadAxisBinding.axisCode(code)
            val pos = GamepadAxisBinding.isPositive(code)
            if (positiveX != null && (axis == MotionEvent.AXIS_Z || axis == MotionEvent.AXIS_RX) && pos == positiveX) return true
            if (positiveY != null && (axis == MotionEvent.AXIS_RZ || axis == MotionEvent.AXIS_RY) && pos == positiveY) return true
        }
        return false
    }

    private fun isAxisDirectionBound(port: Int, axis: Int, positive: Boolean): Boolean {
        for (action in PhysicalAction.entries) {
            val code = getCachedBinding(port, action)
            if (GamepadAxisBinding.isAxis(code) &&
                GamepadAxisBinding.axisCode(code) == axis &&
                GamepadAxisBinding.isPositive(code) == positive
            ) {
                return true
            }
        }
        return false
    }

    fun handleRightStickClick(pressed: Boolean, momentary: Boolean = false) {
        val sys = getActiveSystem()
        when (resolveEffectiveRightStickMode(GrafxPrefs.getOverlayProfile(sys), sys)) {
            RightStickMode.NEC_MOUSE -> {
                if (!nativeMouseCurrentlyEnabled) {
                    nativeMouseCurrentlyEnabled = true
                    coreLock.withLock { getNativeHandle().takeIf { it != 0L }?.let { NativeCore.nativeSetMouseEnabled(it, true) } }
                }
                if (momentary) {
                    if (pressed) scope.launch { sendMouseClick(1) }
                } else setMouseButton(1, pressed)
            }
            RightStickMode.FACE_BUTTONS -> if (pressed) onToggleFastForward()
            RightStickMode.DPAD_MIRROR, RightStickMode.HOTKEYS -> if (pressed) onTogglePauseMenu()
            RightStickMode.AUTO, RightStickMode.OFF -> {}
        }
    }

    fun processRightStickFrame() {
        if (getNativeHandle() == 0L) return
        val sys = getActiveSystem()
        val profile = GrafxPrefs.getOverlayProfile(sys)
        val (rx, ry) = combinedRightStick()
        pushRightStickAnalogLockedSafe()

        val deflected = hypot(rx, ry) > 0.1f
        if (rightStickDeflectedState.value != deflected) rightStickDeflectedState.value = deflected

        when (resolveEffectiveRightStickMode(profile, sys)) {
            RightStickMode.NEC_MOUSE -> {
                setRightStickDigitalMask(0); rightStickHotkeyLatch = 0
                val mag = hypot(rx, ry)
                if (mag > 0.01f) {
                    if (!nativeMouseCurrentlyEnabled) {
                        nativeMouseCurrentlyEnabled = true
                        coreLock.withLock { getNativeHandle().takeIf { it != 0L }?.let { NativeCore.setMouseEnabled(it, true) } }
                    }
                    val curvedMag = (0.35f * mag + 0.65f * mag * mag * mag).coerceIn(0f, 1f)
                    val speed = 10.0f * profile.rightStickSensitivity.coerceIn(0.25f, 3.5f)
                    mouseAccumX += (rx / mag) * curvedMag * speed
                    mouseAccumY += (ry / mag) * curvedMag * speed
                    val dx = mouseAccumX.toInt(); val dy = mouseAccumY.toInt()
                    mouseAccumX -= dx; mouseAccumY -= dy
                    if (dx != 0 || dy != 0) {
                        sendMouseEvent(dx, dy, mouseButtonsMask)
                        val (vw, vh) = getVideoSize()
                        cursorNormXState.floatValue = (cursorNormXState.floatValue + dx / vw.coerceAtLeast(256).toFloat()).coerceIn(0f, 1f)
                        cursorNormYState.floatValue = (cursorNormYState.floatValue + dy / vh.coerceAtLeast(200).toFloat()).coerceIn(0f, 1f)
                    }
                } else {
                    mouseAccumX = 0f; mouseAccumY = 0f
                }
            }
            RightStickMode.FACE_BUTTONS -> {
                mouseAccumX = 0f; mouseAccumY = 0f
                if ((rightStickHotkeyLatch and 2) != 0) activity.runOnUiThread { onSetRewindHold(false) }
                rightStickHotkeyLatch = 0
                val isSixBtn = profile.showSixButtons || sys == ConsoleSystem.PCFX || GrafxPrefs.coreConfigState.value.sixButtonPad ||
                    OverlayLayoutPreset.fromKey(profile.layoutPreset).let { it == OverlayLayoutPreset.AVENUE_PAD_6 || it == OverlayLayoutPreset.FX_PAD }
                var mask = 0
                if (rx > 0.35f && !hasRightStickBinding(positiveX = true)) mask = mask or NativeCore.KEY_I
                if (ry > 0.35f && !hasRightStickBinding(positiveY = true)) mask = mask or NativeCore.KEY_II
                if (rx < -0.35f && !hasRightStickBinding(positiveX = false)) mask = mask or (if (isSixBtn) NativeCore.KEY_III else NativeCore.KEY_II)
                if (ry < -0.35f && !hasRightStickBinding(positiveY = false)) mask = mask or (if (isSixBtn) NativeCore.KEY_IV else NativeCore.KEY_I)
                setRightStickDigitalMask(mask)
            }
            RightStickMode.DPAD_MIRROR -> {
                mouseAccumX = 0f; mouseAccumY = 0f
                if ((rightStickHotkeyLatch and 2) != 0) activity.runOnUiThread { onSetRewindHold(false) }
                rightStickHotkeyLatch = 0
                var mask = 0
                if (rx > 0.35f && !hasRightStickBinding(positiveX = true)) mask = mask or NativeCore.KEY_RIGHT
                if (rx < -0.35f && !hasRightStickBinding(positiveX = false)) mask = mask or NativeCore.KEY_LEFT
                if (ry > 0.35f && !hasRightStickBinding(positiveY = true)) mask = mask or NativeCore.KEY_DOWN
                if (ry < -0.35f && !hasRightStickBinding(positiveY = false)) mask = mask or NativeCore.KEY_UP
                setRightStickDigitalMask(mask)
            }
            RightStickMode.HOTKEYS -> {
                mouseAccumX = 0f; mouseAccumY = 0f; setRightStickDigitalMask(0)
                val prevLatch = rightStickHotkeyLatch
                var curLatch = 0
                if (!hasRightStickBinding(positiveX = true) && (rx > 0.65f || (rx > 0.40f && (prevLatch and 1) != 0))) curLatch = curLatch or 1
                if (!hasRightStickBinding(positiveX = false) && (rx < -0.65f || (rx < -0.40f && (prevLatch and 2) != 0))) curLatch = curLatch or 2
                if (!hasRightStickBinding(positiveY = false) && (ry < -0.65f || (ry < -0.40f && (prevLatch and 4) != 0))) curLatch = curLatch or 4
                if (!hasRightStickBinding(positiveY = true) && (ry > 0.65f || (ry > 0.40f && (prevLatch and 8) != 0))) curLatch = curLatch or 8
                val triggered = curLatch and prevLatch.inv()
                val rewindEdgeChanged = ((curLatch and 2) != 0) != ((prevLatch and 2) != 0)
                val rewindNowHeld = (curLatch and 2) != 0
                rightStickHotkeyLatch = curLatch
                if (triggered != 0 || rewindEdgeChanged) {
                    activity.runOnUiThread {
                        if ((triggered and 1) != 0) onToggleFastForward()
                        if (rewindEdgeChanged) onSetRewindHold(rewindNowHeld)
                        if ((triggered and 4) != 0) onQuickSave()
                        if ((triggered and 8) != 0) onQuickLoad()
                    }
                }
            }
            RightStickMode.AUTO, RightStickMode.OFF -> clearRightStickDigitalState()
        }
    }

    fun handleKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return false
        if (isPauseMenuOpen() || isMissingBiosOpen()) {
            if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_BUTTON_MODE) {
                if (event?.repeatCount == 0) onTogglePauseMenu()
                return true
            }
            return false
        }
        val port = resolvePortForDevice(event?.deviceId ?: -1)
        val matched = PhysicalAction.entries.firstOrNull {
            val m = getCachedBinding(port, it)
            m != 0 && !GamepadAxisBinding.isAxis(m) && m == keyCode
        }
        if (matched != null) {
            if (matched.coreKeyMask != 0) {
                portPhysicalMasks[port].updateAndGet { it or matched.coreKeyMask }
                pushPortKeys(port)
            } else if (port == 0 && event?.repeatCount == 0) {
                handleHotkey(matched, pressed = true)
            }
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_BUTTON_MODE) {
            if (event?.repeatCount == 0) onTogglePauseMenu()
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_BUTTON_THUMBR && port == 0) {
            if (event?.repeatCount == 0 && !isMissingBiosOpen()) {
                val mode = resolveEffectiveRightStickMode(GrafxPrefs.getOverlayProfile(getActiveSystem()), getActiveSystem())
                val allowWhilePaused = isPauseMenuOpen() && (mode == RightStickMode.DPAD_MIRROR || mode == RightStickMode.HOTKEYS)
                if (!isPauseMenuOpen() || allowWhilePaused) handleRightStickClick(pressed = true, momentary = false)
            }
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_BUTTON_B && !isPauseMenuOpen() && !isMissingBiosOpen()) {
            portPhysicalMasks[port].updateAndGet { it or NativeCore.KEY_II }
            pushPortKeys(port)
            return true
        }
        val fallbackMask = standardGamepadFallbackMask(keyCode)
        if (fallbackMask != 0 && !isPauseMenuOpen() && !isMissingBiosOpen()) {
            portPhysicalMasks[port].updateAndGet { it or fallbackMask }
            pushPortKeys(port)
            return true
        }
        if (getActiveSystem().isComputer && !isPauseMenuOpen() && !isMissingBiosOpen() &&
            keyCode != KeyEvent.KEYCODE_BACK && keyCode != KeyEvent.KEYCODE_VOLUME_UP &&
            keyCode != KeyEvent.KEYCODE_VOLUME_DOWN && keyCode != KeyEvent.KEYCODE_VOLUME_MUTE
        ) {
            val scancode = mapAndroidKeyToNecScancode(keyCode, event)
            if (scancode != NativeCore.NEC_KEY_NONE) {
                coreLock.withLock { getNativeHandle().takeIf { it != 0L }?.let { NativeCore.nativeSendKey(it, scancode, true) } }
                return true
            }
        }
        return false
    }

    fun handleKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return false
        if (isPauseMenuOpen() || isMissingBiosOpen()) {
            return false
        }
        val port = resolvePortForDevice(event?.deviceId ?: -1)
        val matched = PhysicalAction.entries.firstOrNull {
            val m = getCachedBinding(port, it)
            m != 0 && !GamepadAxisBinding.isAxis(m) && m == keyCode
        }
        if (matched != null) {
            if (matched.coreKeyMask != 0) {
                portPhysicalMasks[port].updateAndGet { it and matched.coreKeyMask.inv() }
                pushPortKeys(port)
            } else if (port == 0) {
                handleHotkey(matched, pressed = false)
            }
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_BUTTON_THUMBR && port == 0) {
            handleRightStickClick(pressed = false, momentary = false)
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_BUTTON_B && !isPauseMenuOpen() && !isMissingBiosOpen()) {
            portPhysicalMasks[port].updateAndGet { it and NativeCore.KEY_II.inv() }
            pushPortKeys(port)
            return true
        }
        val fallbackMask = standardGamepadFallbackMask(keyCode)
        if (fallbackMask != 0 && !isPauseMenuOpen() && !isMissingBiosOpen()) {
            portPhysicalMasks[port].updateAndGet { it and fallbackMask.inv() }
            pushPortKeys(port)
            return true
        }
        if (getActiveSystem().isComputer && !isPauseMenuOpen() && !isMissingBiosOpen() &&
            keyCode != KeyEvent.KEYCODE_BACK && keyCode != KeyEvent.KEYCODE_VOLUME_UP &&
            keyCode != KeyEvent.KEYCODE_VOLUME_DOWN && keyCode != KeyEvent.KEYCODE_VOLUME_MUTE
        ) {
            val scancode = mapAndroidKeyToNecScancode(keyCode, event)
            if (scancode != NativeCore.NEC_KEY_NONE) {
                coreLock.withLock { getNativeHandle().takeIf { it != 0L }?.let { NativeCore.nativeSendKey(it, scancode, false) } }
                return true
            }
        }
        return false
    }

    fun handleGenericMotionEvent(event: MotionEvent?): Boolean {
        if (event == null) return false
        val src = event.source
        if ((src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        ) {
            val port = resolvePortForDevice(event.deviceId)
            val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X); val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val stickX = event.getAxisValue(MotionEvent.AXIS_X); val stickY = event.getAxisValue(MotionEvent.AXIS_Y)
            val ax = if (abs(hatX) > 0.3f) hatX else stickX
            val ay = if (abs(hatY) > 0.3f) hatY else stickY

            if (port == 0) {
                physLx = if (abs(stickX) > 0.08f) stickX.coerceIn(-1f, 1f) else 0f
                physLy = if (abs(stickY) > 0.08f) stickY.coerceIn(-1f, 1f) else 0f
                val rawZ = event.getAxisValue(MotionEvent.AXIS_Z); val rawRz = event.getAxisValue(MotionEvent.AXIS_RZ)
                val fallback = abs(rawZ) < 0.05f && abs(rawRz) < 0.05f
                val rawRx = if (fallback) event.getAxisValue(MotionEvent.AXIS_RX) else rawZ
                val rawRy = if (fallback) event.getAxisValue(MotionEvent.AXIS_RY) else rawRz
                val rightDz = GrafxPrefs.getOverlayProfile(getActiveSystem()).rightStickDeadzonePercent / 100f
                val (dzRx, dzRy) = applyRadialDeadzone(rawRx, rawRy, rightDz)
                physRx = dzRx; physRy = dzRy
                updateRightStickDeflectedFlag()
                pushRightStickAnalogLockedSafe()
            }

            val dev = event.device
            val portDz = getCachedDeadzone(port)
            val stickDirThreshold = (portDz * 1.4f).coerceIn(0.30f, 0.70f)
            var explicitAxisMask = 0
            for (action in PhysicalAction.entries) {
                val code = getCachedBinding(port, action)
                if (!GamepadAxisBinding.isAxis(code)) continue
                val axis = GamepadAxisBinding.axisCode(code)
                val pos = GamepadAxisBinding.isPositive(code)
                val rawVal = event.getAxisValue(axis)
                val range = dev?.getMotionRange(axis, src)
                val deflection = GamepadAxisBinding.readAxisDeflection(
                    axis = axis,
                    rawValue = rawVal,
                    isPositive = pos,
                    rangeMin = range?.min ?: 0f,
                    rangeMax = range?.max ?: 1f,
                )
                val wasActive = activeAxisHotkeys[port][action.ordinal]
                val nowActive = GamepadAxisBinding.nextHysteresisState(wasActive, deflection)
                activeAxisHotkeys[port][action.ordinal] = nowActive
                if (action.coreKeyMask != 0) {
                    if (nowActive) explicitAxisMask = explicitAxisMask or action.coreKeyMask
                } else if (port == 0 && nowActive != wasActive) {
                    handleHotkey(action, nowActive)
                }
            }
            portAxisActionMasks[port].set(explicitAxisMask)

            val hatLeftBound = isAxisDirectionBound(port, MotionEvent.AXIS_HAT_X, false)
            val hatRightBound = isAxisDirectionBound(port, MotionEvent.AXIS_HAT_X, true)
            val hatUpBound = isAxisDirectionBound(port, MotionEvent.AXIS_HAT_Y, false)
            val hatDownBound = isAxisDirectionBound(port, MotionEvent.AXIS_HAT_Y, true)
            val lsLeftBound = isAxisDirectionBound(port, MotionEvent.AXIS_X, false)
            val lsRightBound = isAxisDirectionBound(port, MotionEvent.AXIS_X, true)
            val lsUpBound = isAxisDirectionBound(port, MotionEvent.AXIS_Y, false)
            val lsDownBound = isAxisDirectionBound(port, MotionEvent.AXIS_Y, true)

            var maskBits = 0
            if ((hatX < -0.45f && !hatLeftBound) || (stickX < -stickDirThreshold && !lsLeftBound)) maskBits = maskBits or NativeCore.KEY_LEFT
            if ((hatX > 0.45f && !hatRightBound) || (stickX > stickDirThreshold && !lsRightBound)) maskBits = maskBits or NativeCore.KEY_RIGHT
            if ((hatY < -0.45f && !hatUpBound) || (stickY < -stickDirThreshold && !lsUpBound)) maskBits = maskBits or NativeCore.KEY_UP
            if ((hatY > 0.45f && !hatDownBound) || (stickY > stickDirThreshold && !lsDownBound)) maskBits = maskBits or NativeCore.KEY_DOWN

            val ltBound = isAxisDirectionBound(port, MotionEvent.AXIS_LTRIGGER, true) || isAxisDirectionBound(port, MotionEvent.AXIS_BRAKE, true)
            val rtBound = isAxisDirectionBound(port, MotionEvent.AXIS_RTRIGGER, true) || isAxisDirectionBound(port, MotionEvent.AXIS_GAS, true)
            val lTrig = maxOf(
                GamepadAxisBinding.readAxisDeflection(MotionEvent.AXIS_LTRIGGER, event.getAxisValue(MotionEvent.AXIS_LTRIGGER), true, dev?.getMotionRange(MotionEvent.AXIS_LTRIGGER, src)?.min ?: 0f, dev?.getMotionRange(MotionEvent.AXIS_LTRIGGER, src)?.max ?: 1f),
                GamepadAxisBinding.readAxisDeflection(MotionEvent.AXIS_BRAKE, event.getAxisValue(MotionEvent.AXIS_BRAKE), true, dev?.getMotionRange(MotionEvent.AXIS_BRAKE, src)?.min ?: 0f, dev?.getMotionRange(MotionEvent.AXIS_BRAKE, src)?.max ?: 1f),
            )
            val rTrig = maxOf(
                GamepadAxisBinding.readAxisDeflection(MotionEvent.AXIS_RTRIGGER, event.getAxisValue(MotionEvent.AXIS_RTRIGGER), true, dev?.getMotionRange(MotionEvent.AXIS_RTRIGGER, src)?.min ?: 0f, dev?.getMotionRange(MotionEvent.AXIS_RTRIGGER, src)?.max ?: 1f),
                GamepadAxisBinding.readAxisDeflection(MotionEvent.AXIS_GAS, event.getAxisValue(MotionEvent.AXIS_GAS), true, dev?.getMotionRange(MotionEvent.AXIS_GAS, src)?.min ?: 0f, dev?.getMotionRange(MotionEvent.AXIS_GAS, src)?.max ?: 1f),
            )
            if (!ltBound && lTrig > 0.35f) maskBits = maskBits or NativeCore.KEY_V
            if (!rtBound && rTrig > 0.35f) maskBits = maskBits or NativeCore.KEY_VI

            val axisMask = NativeCore.KEY_LEFT or NativeCore.KEY_RIGHT or NativeCore.KEY_UP or
                NativeCore.KEY_DOWN or NativeCore.KEY_V or NativeCore.KEY_VI
            portPhysicalMasks[port].updateAndGet { (it and axisMask.inv()) or maskBits }
            pushPortKeys(port)
            return true
        }

        if (getActiveSystem().isComputer &&
            ((src and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
                (src and InputDevice.SOURCE_TOUCHPAD) == InputDevice.SOURCE_TOUCHPAD)
        ) {
            val relX = event.getAxisValue(MotionEvent.AXIS_RELATIVE_X)
            val relY = event.getAxisValue(MotionEvent.AXIS_RELATIVE_Y)
            val (dx, dy) = if (relX != 0f || relY != 0f) {
                relX.roundToInt() to relY.roundToInt()
            } else {
                val ddx = if (lastMouseX.isNaN()) 0 else (event.x - lastMouseX).roundToInt()
                val ddy = if (lastMouseY.isNaN()) 0 else (event.y - lastMouseY).roundToInt()
                lastMouseX = event.x; lastMouseY = event.y
                ddx to ddy
            }
            var buttons = 0
            if ((event.buttonState and MotionEvent.BUTTON_PRIMARY) != 0) buttons = buttons or 1
            if ((event.buttonState and MotionEvent.BUTTON_SECONDARY) != 0) buttons = buttons or 2
            if ((event.buttonState and MotionEvent.BUTTON_TERTIARY) != 0) buttons = buttons or 4
            mouseButtonsMask = buttons
            sendMouseEvent(dx, dy, buttons)
            return true
        }
        return false
    }

    private fun standardGamepadFallbackMask(keyCode: Int): Int = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP -> NativeCore.KEY_UP
        KeyEvent.KEYCODE_DPAD_DOWN -> NativeCore.KEY_DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> NativeCore.KEY_LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> NativeCore.KEY_RIGHT
        KeyEvent.KEYCODE_BUTTON_A -> NativeCore.KEY_I
        KeyEvent.KEYCODE_BUTTON_B -> NativeCore.KEY_II
        KeyEvent.KEYCODE_BUTTON_X -> NativeCore.KEY_III
        KeyEvent.KEYCODE_BUTTON_Y -> NativeCore.KEY_IV
        KeyEvent.KEYCODE_BUTTON_L1 -> NativeCore.KEY_V
        KeyEvent.KEYCODE_BUTTON_R1 -> NativeCore.KEY_VI
        KeyEvent.KEYCODE_BUTTON_START -> NativeCore.KEY_RUN
        KeyEvent.KEYCODE_BUTTON_SELECT -> NativeCore.KEY_SELECT
        else -> 0
    }

    private fun handleHotkey(action: PhysicalAction, pressed: Boolean) {
        when (action) {
            PhysicalAction.FAST_FORWARD -> {
                val hold = GrafxPrefs.coreConfigState.value.fastForwardMode.equals("hold", ignoreCase = true)
                if (hold) onSetFastForwardHeld(pressed) else if (pressed) onToggleFastForward()
            }
            PhysicalAction.HOLD_FAST_FORWARD -> onSetFastForwardHeld(pressed)
            PhysicalAction.REWIND -> onSetRewindHold(pressed)
            PhysicalAction.QUICK_SAVE -> if (pressed) onQuickSave()
            PhysicalAction.QUICK_LOAD -> if (pressed) onQuickLoad()
            PhysicalAction.TRANSLATE -> if (pressed) onTranslate()
            PhysicalAction.TOGGLE_KEYBOARD -> if (pressed) onToggleKeyboard()
            PhysicalAction.OPEN_MENU -> if (pressed) onTogglePauseMenu()
            else -> {}
        }
    }
}
