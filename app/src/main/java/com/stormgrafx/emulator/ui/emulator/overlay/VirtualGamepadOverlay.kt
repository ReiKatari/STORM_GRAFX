package com.stormgrafx.emulator.ui.emulator.overlay

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.OverlayLayoutPreset
import com.stormgrafx.emulator.model.RightStickMode
import com.stormgrafx.emulator.model.SystemOverlayProfile
import com.stormgrafx.emulator.ui.emulator.skin.GrafxSkinId
import ru.stormgames.grafx.NativeCore
import kotlin.math.abs
import kotlin.math.hypot

private const val DPAD_DIRECTION_MASK =
    NativeCore.KEY_UP or NativeCore.KEY_DOWN or NativeCore.KEY_LEFT or NativeCore.KEY_RIGHT

private fun resolveVibrator(context: Context): Vibrator? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
}.getOrNull()

private fun triggerHapticTick(vibrator: Vibrator?, enabled: Boolean) {
    if (!enabled || vibrator == null) return
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(14L, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(14L)
        }
    }
}

private enum class AuxControlId {
    KEYBOARD,
    MEDIA_SWAP,
    SIX_BTN_TOGGLE,
    MOUSE_TOGGLE,
    MOUSE_LMB,
    MOUSE_RMB,
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun VirtualGamepadOverlay(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    fastForwardActive: Boolean,
    onKeyMaskChanged: (Int) -> Unit,
    onQuickSave: () -> Unit,
    onQuickLoad: () -> Unit,
    onToggleFastForward: () -> Unit = {},
    onSetFastForwardActive: ((Boolean) -> Unit)? = null,
    onRewindTap: () -> Unit = {},
    onOpenMenu: () -> Unit,
    keyboardVisible: Boolean = false,
    onToggleKeyboard: () -> Unit = {},
    onSwapMedia: (() -> Unit)? = null,
    onRightStickChanged: (Float, Float) -> Unit = { _, _ -> },
    onRightStickClick: () -> Unit = {},
    onScreenshotClick: () -> Unit = {},
    onToggleSixButtons: () -> Unit = {},
    onToggleMouseMode: () -> Unit = {},
    isMouseModeActive: Boolean = false,
    onMouseLeftChanged: (Boolean) -> Unit = {},
    onMouseRightChanged: (Boolean) -> Unit = {},
    externalHighlightedKeys: Int = 0,
    showGameplayControls: Boolean = true,
    fastForwardSpeed: Float = 2.0f,
    onSelectFastForwardSpeed: (Float) -> Unit = {},
    rewindActive: Boolean = false,
    onRewindHoldChanged: (Boolean) -> Unit = {},
    onSetRewindActive: ((Boolean) -> Unit)? = null,
    rewindSpeed: Float = 1.0f,
    onSelectRewindSpeed: (Float) -> Unit = {},
    onCycleLeftControlMode: () -> Unit = {},
    onToggleLeftHanded: () -> Unit = {},
    onTurboSpeedChanged: (speedI: Int, speedII: Int) -> Unit = { _, _ -> },
    onFxModeChanged: (mode1B: Boolean, mode2B: Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val vibrator = remember(context) { resolveVibrator(context) }
    val style = remember(profile.buttonStyle, system, profile.customAccentColorHex) {
        OverlayCustomizationKit.applyAccentTint(
            ButtonThemeManager.resolve(profile.buttonStyle, system),
            profile.customAccentColorHex,
        )
    }
    val alpha = (profile.opacityPercent.coerceIn(20, 100) / 100f)
    val preset = OverlayLayoutPreset.fromKey(profile.layoutPreset)
    val leftControlMode = profile.effectiveLeftControlMode(system.isArcadeSystem)
    val isPcFx = system == ConsoleSystem.PCFX
    val isTurboExpress = system.isTurboExpressHandheld

    // Hardware-authentic NEC pad rules (GRAFX-061, GRAFX-062)
    val showSixButtons = when {
        isTurboExpress -> false
        isPcFx -> true
        preset == OverlayLayoutPreset.AVENUE_PAD_6 || preset == OverlayLayoutPreset.FX_PAD -> true
        else -> profile.showSixButtons
    }
    val showHardwareSwitches = (isPcFx || profile.showTurboSwitches) && !system.isComputer
    val showKeyboardPill = system.isComputer || profile.showKeyboardBtn
    val showMediaSwapPill = onSwapMedia != null && profile.showMediaBtn && system.supportsMediaSwap
    val showSixBtnTogglePill = !system.isComputer && !isPcFx && !isTurboExpress && profile.showSixBtnToggle
    val showMouseTogglePill = profile.showMouseToggle
    val showRightStickWidget = profile.showRightStick && profile.rightStickMode != RightStickMode.OFF

    // 3-position Turbo state (0=OFF, 1=MED, 2=HIGH) for PCE/TG16/TurboExpress (GRAFX-061)
    // Modulates ONLY held I/II via nativeSetTurboSpeed - NEVER emits unheld auto-fire bits!
    var turboILevel by remember(system) { mutableIntStateOf(NativeCore.TURBO_OFF) }
    var turboIILevel by remember(system) { mutableIntStateOf(NativeCore.TURBO_OFF) }
    // PC-FX authentic MODE 1 (A/B -> KEY_MODE_A) & MODE 2 (A/B -> KEY_MODE_B) switches
    var fxMode1B by remember(system) { mutableStateOf(false) }
    var fxMode2B by remember(system) { mutableStateOf(false) }

    var activeTouchMask by remember { mutableIntStateOf(0) }
    val pointerButtons = remember { mutableMapOf<Int, Int>() }
    val pointerAux = remember { mutableMapOf<Int, AuxControlId>() }
    var mouseLmbPressed by remember { mutableStateOf(false) }
    var mouseRmbPressed by remember { mutableStateOf(false) }

    var stickDx by remember { mutableFloatStateOf(0f) }
    var stickDy by remember { mutableFloatStateOf(0f) }
    var stickPointerId by remember { mutableIntStateOf(-1) }
    var floatingStickAnchor by remember { mutableStateOf<Offset?>(null) }

    var rStickDx by remember { mutableFloatStateOf(0f) }
    var rStickDy by remember { mutableFloatStateOf(0f) }
    var rStickPointerId by remember { mutableIntStateOf(-1) }
    var rStickPressTimeMs by remember { mutableStateOf(0L) }
    var rStickMoved by remember { mutableStateOf(false) }

    var ffWheelVisible by remember { mutableStateOf(false) }
    var ffWheelAnchor by remember { mutableStateOf(Offset.Zero) }
    var rwWheelVisible by remember { mutableStateOf(false) }
    var rwWheelAnchor by remember { mutableStateOf(Offset.Zero) }

    val latestOnKeyMaskChanged by rememberUpdatedState(onKeyMaskChanged)
    val latestOnMouseLeftChanged by rememberUpdatedState(onMouseLeftChanged)
    val latestOnMouseRightChanged by rememberUpdatedState(onMouseRightChanged)
    val latestOnRightStickChanged by rememberUpdatedState(onRightStickChanged)
    val latestOnRightStickClick by rememberUpdatedState(onRightStickClick)
    val latestOnTurboSpeedChanged by rememberUpdatedState(onTurboSpeedChanged)
    val latestOnFxModeChanged by rememberUpdatedState(onFxModeChanged)
    val latestOnToggleKeyboard by rememberUpdatedState(onToggleKeyboard)
    val latestOnSwapMedia by rememberUpdatedState(onSwapMedia)
    val latestOnToggleSixButtons by rememberUpdatedState(onToggleSixButtons)
    val latestOnToggleMouseMode by rememberUpdatedState(onToggleMouseMode)

    fun fxModeBitMask(): Int = if (!isPcFx) {
        0
    } else {
        (if (fxMode1B) NativeCore.KEY_MODE_A else 0) or (if (fxMode2B) NativeCore.KEY_MODE_B else 0)
    }

    fun emitKeyMask() {
        var mask = 0
        pointerButtons.values.forEach { mask = mask or it }
        activeTouchMask = mask
        latestOnKeyMaskChanged(mask or fxModeBitMask())
    }

    LaunchedEffect(fxMode1B, fxMode2B, isPcFx) {
        emitKeyMask()
    }

    DisposableEffect(Unit) {
        onDispose {
            latestOnKeyMaskChanged(0)
            latestOnRightStickChanged(0f, 0f)
            latestOnMouseLeftChanged(false)
            latestOnMouseRightChanged(false)
        }
    }

    val effectiveHighlightMask = activeTouchMask or externalHighlightedKeys
    val kbdLabel = "KBD"
    val mediaLabel = "DISC"
    val mouseLabel = "MOUSE"
    val sixModeLabel = if (showSixButtons) "6B" else "2B"

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val insets = WindowInsets.safeDrawing
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val safeL = insets.getLeft(density, layoutDirection).toFloat()
        val safeT = insets.getTop(density).toFloat()
        val safeR = insets.getRight(density, layoutDirection).toFloat()
        val safeB = insets.getBottom(density).toFloat()

        val playfield = remember(w, h, system, safeL, safeT, safeR, safeB, density.density) {
            PlayfieldLayoutSolver.solve(
                containerW = w.toInt(),
                containerH = h.toInt(),
                system = system,
                skinId = GrafxSkinId.NONE,
                aspectMode = 0,
                nativeW = if (system.isComputer) 640 else 256,
                nativeH = if (system.isComputer) 400 else 224,
                safeLeftPx = safeL,
                safeTopPx = safeT,
                safeRightPx = safeR,
                safeBottomPx = safeB,
                reserveLandscapeSideRails = true,
                reserveTopHotkeyBar = true,
                densityPx = density.density,
            )
        }

        val rects = remember(
            w, h, density.density, safeL, safeT, safeR, safeB,
            system, profile, isMouseModeActive, showMediaSwapPill, showSixButtons,
        ) {
            computeVirtualGamepadLayout(
                w = w,
                h = h,
                densityPx = density.density,
                safeLeftPx = safeL,
                safeTopPx = safeT,
                safeRightPx = safeR,
                safeBottomPx = safeB,
                system = system,
                profile = profile.copy(showSixButtons = showSixButtons),
                isMouseModeActive = isMouseModeActive,
                hasSwapMedia = showMediaSwapPill,
            )
        }

        fun resolveDirectionMask(dx: Float, dy: Float, deadzone: Float): Int {
            val mag = hypot(dx.toDouble(), dy.toDouble()).toFloat()
            if (mag < deadzone) return 0
            val nx = dx / mag
            val ny = dy / mag
            var mask = 0
            if (ny < -0.36f) mask = mask or NativeCore.KEY_UP
            if (ny > 0.36f) mask = mask or NativeCore.KEY_DOWN
            if (nx < -0.36f) mask = mask or NativeCore.KEY_LEFT
            if (nx > 0.36f) mask = mask or NativeCore.KEY_RIGHT
            return mask
        }

        fun insideBox(pt: Offset, center: Offset, bw: Float, bh: Float, pad: Float = 8f): Boolean =
            abs(pt.x - center.x) <= bw * 0.5f + pad && abs(pt.y - center.y) <= bh * 0.5f + pad

        fun hitNonDpadButton(pt: Offset): Int {
            var mask = 0
            if (profile.showFaceButtons) {
                for (fb in rects.faceButtons) {
                    val r = (if (fb.radius > 0f) fb.radius else rects.btnRadius) * 1.18f
                    val dx = pt.x - fb.center.x
                    val dy = pt.y - fb.center.y
                    if (dx * dx + dy * dy <= r * r) {
                        mask = mask or fb.keyBit
                    }
                }
            }
            if (profile.showSelectBtn && insideBox(pt, rects.selectCenter, rects.selectPillW, rects.selectPillH)) {
                mask = mask or NativeCore.KEY_SELECT
            }
            if (profile.showStartBtn && insideBox(pt, rects.startCenter, rects.startPillW, rects.startPillH)) {
                mask = mask or NativeCore.KEY_RUN
            }
            return mask
        }

        fun hitAuxControl(pt: Offset): AuxControlId? {
            if (showMouseTogglePill && isMouseModeActive) {
                if (insideBox(pt, rects.mouseLmbCenter, rects.mouseBtnW, rects.mouseBtnH)) return AuxControlId.MOUSE_LMB
                if (insideBox(pt, rects.mouseRmbCenter, rects.mouseBtnW, rects.mouseBtnH)) return AuxControlId.MOUSE_RMB
            }
            if (showKeyboardPill && insideBox(pt, rects.keyboardCenter, rects.kbdPillW, rects.kbdPillH)) return AuxControlId.KEYBOARD
            if (showMediaSwapPill && insideBox(pt, rects.mediaSwapCenter, rects.mediaPillW, rects.mediaPillH)) return AuxControlId.MEDIA_SWAP
            if (showSixBtnTogglePill && insideBox(pt, rects.sixBtnToggleCenter, rects.sixBtnPillW, rects.sixBtnPillH)) return AuxControlId.SIX_BTN_TOGGLE
            if (showMouseTogglePill && insideBox(pt, rects.mouseToggleCenter, rects.mousePillW, rects.mousePillH)) return AuxControlId.MOUSE_TOGGLE
            return null
        }

        fun handleHardwareSwitchTap(pt: Offset): Boolean {
            if (!showHardwareSwitches) return false
            if (insideBox(pt, rects.turboIICenter, rects.turboIIPillW, rects.turboIIPillH)) {
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                if (isPcFx) {
                    fxMode1B = !fxMode1B
                    latestOnFxModeChanged(fxMode1B, fxMode2B)
                } else {
                    turboIILevel = (turboIILevel + 1) % 3
                    latestOnTurboSpeedChanged(turboILevel, turboIILevel)
                }
                return true
            }
            if (insideBox(pt, rects.turboICenter, rects.turboIPillW, rects.turboIPillH)) {
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                if (isPcFx) {
                    fxMode2B = !fxMode2B
                    latestOnFxModeChanged(fxMode1B, fxMode2B)
                } else {
                    turboILevel = (turboILevel + 1) % 3
                    latestOnTurboSpeedChanged(turboILevel, turboIILevel)
                }
                return true
            }
            return false
        }

        fun isInFloatingStickZone(pt: Offset): Boolean {
            if (leftControlMode != 2 || !profile.showDpad) return false
            if (!playfield.isLandscape && pt.y < playfield.portraitDeckRect.top) return false
            if (playfield.isLandscape && playfield.gameRect.contains(pt)) return false
            return if (profile.leftHandedMode) pt.x >= w * 0.50f else pt.x <= w * 0.50f
        }

        fun syncMouseState() {
            val lmb = pointerAux.values.any { it == AuxControlId.MOUSE_LMB }
            val rmb = pointerAux.values.any { it == AuxControlId.MOUSE_RMB }
            if (lmb != mouseLmbPressed) {
                mouseLmbPressed = lmb
                latestOnMouseLeftChanged(lmb)
            }
            if (rmb != mouseRmbPressed) {
                mouseRmbPressed = rmb
                latestOnMouseRightChanged(rmb)
            }
        }

        // Gameplay touch capture layer (strictly below DockBar/RadialWheel Z-order so DockBar clicks never conflict)
        if (showGameplayControls) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInteropFilter { event ->
                        val action = event.actionMasked
                        val idx = event.actionIndex
                        val pid = event.getPointerId(idx)

                        when (action) {
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                                val pt = Offset(event.getX(idx), event.getY(idx))
                                // Ignore touches inside Portrait DockBar or Landscape 2x2 top hotkey area so DockBar handles them
                                if (profile.showQuickStrip && preset != OverlayLayoutPreset.CUSTOM) {
                                    if (!playfield.isLandscape && playfield.dockBarRect.contains(pt)) return@pointerInteropFilter false
                                    if (playfield.isLandscape && pt.y < safeT + rects.quickBtnRadius * 4.5f) return@pointerInteropFilter false
                                }

                                // 1. Hardware switches (T-II/T-I 3-pos Turbo or PC-FX MODE 1 / MODE 2)
                                if (handleHardwareSwitchTap(pt)) return@pointerInteropFilter true

                                // 2. Aux toggles & Mouse LMB/RMB
                                val aux = hitAuxControl(pt)
                                if (aux != null) {
                                    triggerHapticTick(vibrator, profile.hapticsEnabled)
                                    pointerAux[pid] = aux
                                    when (aux) {
                                        AuxControlId.KEYBOARD -> latestOnToggleKeyboard()
                                        AuxControlId.MEDIA_SWAP -> latestOnSwapMedia?.invoke()
                                        AuxControlId.SIX_BTN_TOGGLE -> latestOnToggleSixButtons()
                                        AuxControlId.MOUSE_TOGGLE -> latestOnToggleMouseMode()
                                        AuxControlId.MOUSE_LMB, AuxControlId.MOUSE_RMB -> syncMouseState()
                                    }
                                    return@pointerInteropFilter true
                                }

                                // 3. Right Stick
                                if (showRightStickWidget && rStickPointerId == -1) {
                                    val rDist = hypot((pt.x - rects.rightStickCenter.x).toDouble(), (pt.y - rects.rightStickCenter.y).toDouble()).toFloat()
                                    if (rDist <= rects.rightStickRadius * 1.25f) {
                                        rStickPointerId = pid
                                        rStickPressTimeMs = System.currentTimeMillis()
                                        rStickMoved = false
                                        val norm = rects.rightStickRadius.coerceAtLeast(1f)
                                        rStickDx = ((pt.x - rects.rightStickCenter.x) / norm).coerceIn(-1f, 1f)
                                        rStickDy = ((pt.y - rects.rightStickCenter.y) / norm).coerceIn(-1f, 1f)
                                        latestOnRightStickChanged(rStickDx, rStickDy)
                                        return@pointerInteropFilter true
                                    }
                                }

                                // 4. Face buttons / SELECT / RUN
                                val btnMask = hitNonDpadButton(pt)
                                if (btnMask != 0) {
                                    triggerHapticTick(vibrator, profile.hapticsEnabled)
                                    pointerButtons[pid] = btnMask
                                    emitKeyMask()
                                    return@pointerInteropFilter true
                                }

                                // 5. Left Control: Mode 0 (Cross D-Pad), Mode 1 (Virtual Stick), Mode 2 (Floating Invisible Stick)
                                if (profile.showDpad && stickPointerId == -1) {
                                    val dDist = hypot((pt.x - rects.dpadCenter.x).toDouble(), (pt.y - rects.dpadCenter.y).toDouble()).toFloat()
                                    val hitFixed = leftControlMode != 2 && dDist <= rects.dpadRadius * 1.28f
                                    val hitFloating = leftControlMode == 2 && isInFloatingStickZone(pt)
                                    if (hitFixed || hitFloating) {
                                        stickPointerId = pid
                                        val anchor = if (hitFloating) pt else rects.dpadCenter
                                        if (hitFloating) floatingStickAnchor = anchor
                                        val dx = pt.x - anchor.x
                                        val dy = pt.y - anchor.y
                                        val norm = (rects.dpadRadius * 0.72f).coerceAtLeast(1f)
                                        stickDx = (dx / norm).coerceIn(-1f, 1f)
                                        stickDy = (dy / norm).coerceIn(-1f, 1f)
                                        val dirMask = resolveDirectionMask(dx, dy, rects.dpadRadius * 0.16f)
                                        if (dirMask != 0) triggerHapticTick(vibrator, profile.hapticsEnabled)
                                        pointerButtons[pid] = dirMask
                                        emitKeyMask()
                                        return@pointerInteropFilter true
                                    }
                                }
                                false
                            }

                            MotionEvent.ACTION_MOVE -> {
                                var consumed = false
                                for (p in 0 until event.pointerCount) {
                                    val id = event.getPointerId(p)
                                    val pt = Offset(event.getX(p), event.getY(p))
                                    if (id == stickPointerId) {
                                        val anchor = if (leftControlMode == 2) (floatingStickAnchor ?: rects.dpadCenter) else rects.dpadCenter
                                        val dx = pt.x - anchor.x
                                        val dy = pt.y - anchor.y
                                        val norm = (rects.dpadRadius * 0.72f).coerceAtLeast(1f)
                                        val mag = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                                        val scale = if (mag > norm && mag > 0f) norm / mag else 1f
                                        stickDx = (dx * scale / norm).coerceIn(-1f, 1f)
                                        stickDy = (dy * scale / norm).coerceIn(-1f, 1f)
                                        val prev = pointerButtons[id] ?: 0
                                        val dirMask = resolveDirectionMask(dx, dy, rects.dpadRadius * 0.16f)
                                        if (dirMask != prev) {
                                            if (dirMask != 0 && (dirMask and prev.inv()) != 0) {
                                                triggerHapticTick(vibrator, profile.hapticsEnabled)
                                            }
                                            pointerButtons[id] = dirMask
                                            emitKeyMask()
                                        }
                                        consumed = true
                                    } else if (id == rStickPointerId) {
                                        val norm = (rects.rightStickRadius * 0.78f).coerceAtLeast(1f)
                                        val dx = pt.x - rects.rightStickCenter.x
                                        val dy = pt.y - rects.rightStickCenter.y
                                        val mag = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                                        if (mag > rects.rightStickRadius * 0.25f) rStickMoved = true
                                        val scale = if (mag > norm && mag > 0f) norm / mag else 1f
                                        rStickDx = (dx * scale / norm).coerceIn(-1f, 1f)
                                        rStickDy = (dy * scale / norm).coerceIn(-1f, 1f)
                                        latestOnRightStickChanged(rStickDx, rStickDy)
                                        consumed = true
                                    } else if (pointerButtons.containsKey(id)) {
                                        val prev = pointerButtons[id] ?: 0
                                        val next = hitNonDpadButton(pt)
                                        if (next != prev) {
                                            pointerButtons[id] = next
                                            emitKeyMask()
                                        }
                                        consumed = true
                                    }
                                }
                                consumed
                            }

                            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                                var handled = false
                                if (pid == stickPointerId) {
                                    stickPointerId = -1
                                    stickDx = 0f
                                    stickDy = 0f
                                    floatingStickAnchor = null
                                    pointerButtons.remove(pid)
                                    emitKeyMask()
                                    handled = true
                                }
                                if (pid == rStickPointerId) {
                                    val elapsed = System.currentTimeMillis() - rStickPressTimeMs
                                    rStickPointerId = -1
                                    rStickDx = 0f
                                    rStickDy = 0f
                                    latestOnRightStickChanged(0f, 0f)
                                    if (!rStickMoved && elapsed < 260L) {
                                        latestOnRightStickClick()
                                    }
                                    handled = true
                                }
                                if (pointerButtons.remove(pid) != null) {
                                    emitKeyMask()
                                    handled = true
                                }
                                if (pointerAux.remove(pid) != null) {
                                    syncMouseState()
                                    handled = true
                                }
                                handled
                            }

                            MotionEvent.ACTION_CANCEL -> {
                                stickPointerId = -1
                                stickDx = 0f
                                stickDy = 0f
                                floatingStickAnchor = null
                                rStickPointerId = -1
                                rStickDx = 0f
                                rStickDy = 0f
                                latestOnRightStickChanged(0f, 0f)
                                pointerButtons.clear()
                                pointerAux.clear()
                                syncMouseState()
                                emitKeyMask()
                                true
                            }

                            else -> false
                        }
                    },
            ) {
                GamepadControlsVisualLayer(
                    rects = rects,
                    profile = profile,
                    style = style,
                    alpha = alpha,
                    leftControlMode = leftControlMode,
                    effectiveHighlightMask = effectiveHighlightMask,
                    stickDx = stickDx,
                    stickDy = stickDy,
                    stickPointerId = stickPointerId,
                    floatingStickAnchor = floatingStickAnchor,
                    showHardwareSwitches = showHardwareSwitches,
                    isPcFx = isPcFx,
                    fxMode1B = fxMode1B,
                    fxMode2B = fxMode2B,
                    turboILevel = turboILevel,
                    turboIILevel = turboIILevel,
                    showKeyboardPill = showKeyboardPill,
                    kbdLabel = kbdLabel,
                    keyboardVisible = keyboardVisible,
                    showMediaSwapPill = showMediaSwapPill,
                    mediaLabel = mediaLabel,
                    showSixBtnTogglePill = showSixBtnTogglePill,
                    sixModeLabel = sixModeLabel,
                    showSixButtons = showSixButtons,
                    showMouseTogglePill = showMouseTogglePill,
                    mouseLabel = mouseLabel,
                    isMouseModeActive = isMouseModeActive,
                    mouseLmbPressed = mouseLmbPressed,
                    mouseRmbPressed = mouseRmbPressed,
                    showRightStickWidget = showRightStickWidget,
                    rStickDx = rStickDx,
                    rStickDy = rStickDy,
                    rStickPointerId = rStickPointerId,
                )
            }
        }

        // Flush Portrait DockBar (8 hotkeys ONLY) / Symmetric 2x2 Landscape Wings / Custom Hotkeys
        GamepadDockBar(
            playfield = playfield,
            rects = rects,
            profile = profile,
            style = style,
            alpha = alpha,
            fastForwardActive = fastForwardActive,
            rewindActive = rewindActive,
            onOpenMenu = onOpenMenu,
            onSetRewindActive = { active ->
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                if (onSetRewindActive != null) {
                    onSetRewindActive.invoke(active)
                } else {
                    onRewindHoldChanged(active)
                }
            },
            onOpenRewindSpeedWheel = { anchor ->
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                rwWheelAnchor = anchor
                rwWheelVisible = true
            },
            onSetFastForwardActive = { active ->
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                if (onSetFastForwardActive != null) {
                    onSetFastForwardActive.invoke(active)
                } else if (active != fastForwardActive) {
                    onToggleFastForward()
                }
            },
            onOpenFfSpeedWheel = { anchor ->
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                ffWheelAnchor = anchor
                ffWheelVisible = true
            },
            onQuickSave = onQuickSave,
            onQuickLoad = onQuickLoad,
            onScreenshotClick = onScreenshotClick,
            onCycleLeftControlMode = {
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                onCycleLeftControlMode()
            },
            isArcadeSystem = system.isArcadeSystem,
            onToggleLeftHanded = {
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                onToggleLeftHanded()
            },
        )

        // Long-press Circular Radial Fast-Forward & Rewind Speed Wheels
        StormFastForwardRadialMenu(
            visible = ffWheelVisible,
            anchorPx = ffWheelAnchor,
            containerW = w,
            containerH = h,
            currentSpeed = fastForwardSpeed,
            accentColor = style.glow,
            onSelectSpeed = onSelectFastForwardSpeed,
            onDismiss = { ffWheelVisible = false },
        )

        StormRewindRadialMenu(
            visible = rwWheelVisible,
            anchorPx = rwWheelAnchor,
            containerW = w,
            containerH = h,
            currentSpeed = rewindSpeed,
            accentColor = Color(0xFF38BDF8),
            onSelectSpeed = onSelectRewindSpeed,
            onDismiss = { rwWheelVisible = false },
        )
    }
}
