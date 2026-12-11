package com.stormgrafx.emulator.ui.emulator.overlay
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.SwapVert
import com.stormgrafx.emulator.data.GrafxPrefs
import androidx.compose.material.icons.filled.Translate

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.MotionEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Upload
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.model.CustomControlPos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.OverlayLayoutPreset
import com.stormgrafx.emulator.model.RightStickMode
import com.stormgrafx.emulator.model.SystemOverlayProfile
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import ru.stormgames.grafx.NativeCore
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import androidx.compose.animation.core.tween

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
        if (vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createOneShot(14L, 90))
        }
    }
}

private enum class QuickActionId {
    REWIND,
    FAST_FORWARD,
    QUICK_SAVE,
    QUICK_LOAD,
    MENU,
    KEYBOARD,
    SWAP_MEDIA,
    SCREENSHOT,
    TRANSLATE,
    TOGGLE_SIX_BTN,
    TOGGLE_MOUSE,
    MOUSE_LMB,
    MOUSE_RMB,
}

private val ConsoleSystem.supportsMediaSwap: Boolean
    get() = isComputer || this == ConsoleSystem.TGCD || this == ConsoleSystem.PCFX

data class ResolvedFaceButton(
    val label: String,
    val keyBit: Int,
    val center: Offset,
    val isPrimary: Boolean,
    val radius: Float = 0f,
)

data class ResolvedControlRects(
    val dpadCenter: Offset,
    val dpadRadius: Float,
    val faceButtons: List<ResolvedFaceButton>,
    val btnRadius: Float,
    val selectCenter: Offset,
    val startCenter: Offset,
    val pillW: Float,
    val pillH: Float,
    val selectPillW: Float = pillW,
    val selectPillH: Float = pillH,
    val startPillW: Float = pillW,
    val startPillH: Float = pillH,
    val turboIICenter: Offset,
    val turboICenter: Offset,
    val turboPillW: Float,
    val turboPillH: Float,
    val turboIIPillW: Float = turboPillW,
    val turboIIPillH: Float = turboPillH,
    val turboIPillW: Float = turboPillW,
    val turboIPillH: Float = turboPillH,
    val menuCenter: Offset,
    val rewindCenter: Offset,
    val fastForwardCenter: Offset,
    val quickSaveCenter: Offset,
    val quickLoadCenter: Offset,
    val keyboardCenter: Offset,
    val mediaSwapCenter: Offset,
    val screenshotCenter: Offset,
    val translateCenter: Offset,
    val sixBtnToggleCenter: Offset,
    val mouseToggleCenter: Offset,
    val mouseLmbCenter: Offset,
    val mouseRmbCenter: Offset,
    val mouseBtnW: Float,
    val mouseBtnH: Float,
    val auxPillW: Float,
    val auxPillH: Float,
    val kbdPillW: Float = auxPillW,
    val kbdPillH: Float = auxPillH,
    val mediaPillW: Float = auxPillW,
    val mediaPillH: Float = auxPillH,
    val sixBtnPillW: Float = auxPillW,
    val sixBtnPillH: Float = auxPillH,
    val mousePillW: Float = auxPillW,
    val mousePillH: Float = auxPillH,
    val rightStickCenter: Offset,
    val rightStickRadius: Float,
    val quickBtnRadius: Float,
    val menuBtnRadius: Float = quickBtnRadius,
    val rewindBtnRadius: Float = quickBtnRadius,
    val ffBtnRadius: Float = quickBtnRadius,
    val qSaveBtnRadius: Float = quickBtnRadius,
    val qLoadBtnRadius: Float = quickBtnRadius,
    val screenshotBtnRadius: Float = quickBtnRadius,
    val translateBtnRadius: Float = quickBtnRadius,
)

fun computeVirtualGamepadLayout(
    w: Float,
    h: Float,
    densityPx: Float,
    safeLeftPx: Float = 0f,
    safeTopPx: Float = 0f,
    safeRightPx: Float = 0f,
    safeBottomPx: Float = 0f,
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    isMouseModeActive: Boolean = false,
    hasSwapMedia: Boolean = system.supportsMediaSwap,
): ResolvedControlRects {
    val isLandscape = w > h
    val activeControls = if (isLandscape) profile.landscapeControls else profile.portraitControls
    val preset = OverlayLayoutPreset.fromKey(profile.layoutPreset)
    val baseScale = (profile.scalePercent.coerceIn(70, 140) / 100f)
    val showSixButtons = profile.showSixButtons ||
        system == ConsoleSystem.PCFX ||
        preset == OverlayLayoutPreset.AVENUE_PAD_6 ||
        preset == OverlayLayoutPreset.FX_PAD
    val showTurboSwitches = profile.showTurboSwitches && !system.isComputer
    val showKeyboardPill = system.isComputer || profile.showKeyboardBtn
    val showMediaSwapPill = hasSwapMedia && profile.showMediaBtn && system.supportsMediaSwap
    val showScreenshotBtn = profile.showQuickStrip && profile.showScreenshotBtn
    val showTranslateBtn = profile.showQuickStrip && profile.showTranslateBtn
    val showSixBtnTogglePill = !system.isComputer && profile.showSixBtnToggle
    val showMouseTogglePill = profile.showMouseToggle

    val minDim = minOf(w, h)
    fun dpToPx(dp: Float): Float = dp * densityPx
    fun ctrlScale(pos: CustomControlPos): Float = pos.scale.coerceIn(0.60f, 1.80f)

    val dpadR: Float
    val abR: Float
    val btnAR: Float
    val btnBR: Float
    val pillW: Float
    val pillH: Float
    val selectPillW: Float
    val selectPillH: Float
    val startPillW: Float
    val startPillH: Float
    val turboW: Float
    val turboH: Float
    val turboIIPillW: Float
    val turboIIPillH: Float
    val turboIPillW: Float
    val turboIPillH: Float
    val qBtnR: Float
    val auxPillW: Float
    val auxPillH: Float
    val rStickR: Float

    val selectScale = ctrlScale(activeControls.selectPos)
    val startScale = ctrlScale(activeControls.startPos)
    val turboIIScale = ctrlScale(activeControls.turboIIPos)
    val turboIScale = ctrlScale(activeControls.turboIPos)

    if (isLandscape) {
        dpadR = (minOf(maxOf(minDim * 0.155f, dpToPx(68f)), minDim * 0.172f) * baseScale * ctrlScale(activeControls.dpadPos))
            .coerceIn(72f, (minDim * 0.176f * ctrlScale(activeControls.dpadPos)).coerceAtLeast(72f))
        abR = (minOf(maxOf(minDim * 0.088f, dpToPx(38f)), minDim * 0.095f) * baseScale * ctrlScale(activeControls.abPos))
            .coerceIn(44f, (minDim * 0.102f * ctrlScale(activeControls.abPos)).coerceAtLeast(44f))
        btnAR = (minOf(maxOf(minDim * 0.088f, dpToPx(38f)), minDim * 0.095f) * baseScale * ctrlScale(activeControls.btnAPos))
            .coerceIn(44f, (minDim * 0.102f * ctrlScale(activeControls.btnAPos)).coerceAtLeast(44f))
        btnBR = (minOf(maxOf(minDim * 0.088f, dpToPx(38f)), minDim * 0.095f) * baseScale * ctrlScale(activeControls.btnBPos))
            .coerceIn(44f, (minDim * 0.102f * ctrlScale(activeControls.btnBPos)).coerceAtLeast(44f))
        pillW = (maxOf(minDim * 0.145f, dpToPx(62f)) * baseScale).coerceIn(110f, 168f)
        pillH = pillW * 0.42f
        selectPillW = (pillW * 0.80f * selectScale).coerceIn(82f, 240f)
        selectPillH = (pillH * 0.92f * selectScale).coerceIn(34f, 110f)
        startPillW = (pillW * 0.80f * startScale).coerceIn(82f, 240f)
        startPillH = (pillH * 0.92f * startScale).coerceIn(34f, 110f)
        turboW = pillW * 0.76f
        turboH = pillH * 0.92f
        turboIIPillW = (turboW * turboIIScale).coerceIn(72f, 220f)
        turboIIPillH = (turboH * turboIIScale).coerceIn(34f, 100f)
        turboIPillW = (turboW * turboIScale).coerceIn(72f, 220f)
        turboIPillH = (turboH * turboIScale).coerceIn(34f, 100f)
        qBtnR = (minOf(maxOf(minDim * 0.050f, dpToPx(22f)), minDim * 0.055f) * baseScale).coerceIn(36f, 60f)
        auxPillW = (minDim * 0.132f * baseScale).coerceIn(116f, 164f)
        auxPillH = (pillH * 0.88f).coerceIn(minOf(62f, dpToPx(24f)), 72f)
        rStickR = (minOf(maxOf(minDim * 0.140f, dpToPx(56f)) * 0.54f, minDim * 0.084f) * baseScale * ctrlScale(activeControls.rightStickPos))
            .coerceIn(46f, (minDim * 0.092f * ctrlScale(activeControls.rightStickPos)).coerceAtLeast(46f))
    } else {
        dpadR = (maxOf(minDim * 0.170f, dpToPx(68f)) * baseScale * ctrlScale(activeControls.dpadPos)).coerceIn(72f, 290f)
        abR = (maxOf(minDim * 0.092f, dpToPx(38f)) * baseScale * ctrlScale(activeControls.abPos)).coerceIn(44f, 175f)
        btnAR = (maxOf(minDim * 0.092f, dpToPx(38f)) * baseScale * ctrlScale(activeControls.btnAPos)).coerceIn(44f, 175f)
        btnBR = (maxOf(minDim * 0.092f, dpToPx(38f)) * baseScale * ctrlScale(activeControls.btnBPos)).coerceIn(44f, 175f)
        pillW = (maxOf(minDim * 0.170f, dpToPx(70f)) * baseScale).coerceIn(116f, 200f)
        pillH = pillW * 0.42f
        selectPillW = (pillW * selectScale).coerceIn(82f, 320f)
        selectPillH = (pillH * selectScale).coerceIn(34f, 130f)
        startPillW = (pillW * startScale).coerceIn(82f, 320f)
        startPillH = (pillH * startScale).coerceIn(34f, 130f)
        turboW = pillW * 0.88f
        turboH = pillH * 0.96f
        turboIIPillW = (turboW * turboIIScale).coerceIn(72f, 300f)
        turboIIPillH = (turboH * turboIIScale).coerceIn(34f, 130f)
        turboIPillW = (turboW * turboIScale).coerceIn(72f, 300f)
        turboIPillH = (turboH * turboIScale).coerceIn(34f, 130f)
        qBtnR = (maxOf(minDim * 0.054f, dpToPx(22f)) * baseScale).coerceIn(42f, 68f)
        auxPillW = maxOf(pillW * 1.04f, dpToPx(64f)).coerceIn(140f, 228f)
        auxPillH = (pillH * 0.92f).coerceIn(minOf(74f, dpToPx(26f)), 84f)
        rStickR = (maxOf(minDim * 0.158f, dpToPx(64f)) * baseScale * 0.54f * ctrlScale(activeControls.rightStickPos)).coerceIn(50f, 180f)
    }

    val useCustomPos = preset == OverlayLayoutPreset.CUSTOM || profile.useCustomPositionsForAux
    val dpadC: Offset
    val abBase: Offset
    val selectC: Offset
    val startC: Offset
    val rawKbdPos: CustomControlPos
    val rawMediaPos: CustomControlPos
    val rawSixBtnPos: CustomControlPos
    val rawMousePos: CustomControlPos
    val rawRightStickPos: CustomControlPos
    val rawMenuPos: CustomControlPos
    val rawRewindPos: CustomControlPos
    val rawFfPos: CustomControlPos
    val rawQSavePos: CustomControlPos
    val rawQLoadPos: CustomControlPos
    val rawShotPos: CustomControlPos
    val rawTransPos: CustomControlPos
    val rawTurboIPos: CustomControlPos
    val rawTurboIIPos: CustomControlPos

    if (useCustomPos) {
        dpadC = Offset(w * activeControls.dpadPos.xFraction, h * activeControls.dpadPos.yFraction)
        abBase = Offset(w * activeControls.abPos.xFraction, h * activeControls.abPos.yFraction)
        selectC = Offset(w * activeControls.selectPos.xFraction, h * activeControls.selectPos.yFraction)
        startC = Offset(w * activeControls.startPos.xFraction, h * activeControls.startPos.yFraction)
        rawKbdPos = activeControls.keyboardBtnPos
        rawMediaPos = activeControls.mediaBtnPos
        rawSixBtnPos = activeControls.sixBtnTogglePos
        rawMousePos = activeControls.mouseTogglePos
        rawRightStickPos = activeControls.rightStickPos
        rawMenuPos = activeControls.menuBtnPos
        rawRewindPos = activeControls.rewindBtnPos
        rawFfPos = activeControls.fastForwardBtnPos
        rawQSavePos = activeControls.quickSaveBtnPos
        rawQLoadPos = activeControls.quickLoadBtnPos
        rawShotPos = activeControls.screenshotBtnPos
        rawTransPos = activeControls.translateBtnPos
        rawTurboIPos = activeControls.turboIPos
        rawTurboIIPos = activeControls.turboIIPos
    } else if (isLandscape) {
        dpadC = Offset(w * 0.098f, h * 0.600f)
        abBase = Offset(w * 0.902f, h * (if (showSixButtons) 0.675f else 0.705f))
        selectC = Offset(w * 0.058f, h * 0.915f)
        startC = Offset(w * (if (showTurboSwitches) 0.942f else 0.902f), h * 0.915f)
        rawTurboIIPos = CustomControlPos(0.142f, 0.915f, activeControls.turboIIPos.scale)
        rawTurboIPos = CustomControlPos(0.858f, 0.915f, activeControls.turboIPos.scale)
        rawMenuPos = CustomControlPos(0.040f, 0.068f, activeControls.menuBtnPos.scale)
        rawRewindPos = CustomControlPos(0.102f, 0.068f, activeControls.rewindBtnPos.scale)
        rawFfPos = CustomControlPos(0.164f, 0.068f, activeControls.fastForwardBtnPos.scale)
        rawTransPos = CustomControlPos(0.774f, 0.068f, activeControls.translateBtnPos.scale)
        rawShotPos = CustomControlPos(0.836f, 0.068f, activeControls.screenshotBtnPos.scale)
        rawQSavePos = CustomControlPos(0.898f, 0.068f, activeControls.quickSaveBtnPos.scale)
        rawQLoadPos = CustomControlPos(0.960f, 0.068f, activeControls.quickLoadBtnPos.scale)
        rawKbdPos = CustomControlPos(0.098f, 0.195f, activeControls.keyboardBtnPos.scale)
        rawMediaPos = CustomControlPos(0.098f, if (showKeyboardPill) 0.285f else 0.195f, activeControls.mediaBtnPos.scale)
        rawSixBtnPos = CustomControlPos(0.098f, if (showMediaSwapPill) 0.285f else 0.205f, activeControls.sixBtnTogglePos.scale)
        rawMousePos = CustomControlPos(0.902f, 0.185f, activeControls.mouseTogglePos.scale)
        val rStickY = if (isMouseModeActive && showMouseTogglePill) 0.430f else 0.390f
        rawRightStickPos = CustomControlPos(0.902f, rStickY, activeControls.rightStickPos.scale)
    } else {
        dpadC = Offset(w * 0.195f, h * 0.785f)
        abBase = Offset(w * 0.805f, h * 0.785f)
        selectC = Offset(w * 0.365f, h * 0.942f)
        startC = Offset(w * 0.635f, h * 0.942f)
        rawTurboIIPos = CustomControlPos(0.135f, 0.942f, activeControls.turboIIPos.scale)
        rawTurboIPos = CustomControlPos(0.865f, 0.942f, activeControls.turboIPos.scale)
        val qy = 0.052f
        rawRewindPos = CustomControlPos(0.115f, qy, activeControls.rewindBtnPos.scale)
        rawFfPos = CustomControlPos(0.305f, qy, activeControls.fastForwardBtnPos.scale)
        rawMenuPos = CustomControlPos(0.500f, qy, activeControls.menuBtnPos.scale)
        rawQSavePos = CustomControlPos(0.695f, qy, activeControls.quickSaveBtnPos.scale)
        rawQLoadPos = CustomControlPos(0.885f, qy, activeControls.quickLoadBtnPos.scale)
        rawKbdPos = CustomControlPos(0.605f, 0.535f, activeControls.keyboardBtnPos.scale)
        rawMediaPos = CustomControlPos(0.185f, 0.618f, activeControls.mediaBtnPos.scale)
        rawSixBtnPos = CustomControlPos(0.145f, 0.535f, activeControls.sixBtnTogglePos.scale)
        rawMousePos = CustomControlPos(0.375f, 0.535f, activeControls.mouseTogglePos.scale)
        rawShotPos = CustomControlPos(0.455f, 0.625f, activeControls.screenshotBtnPos.scale)
        rawTransPos = CustomControlPos(0.605f, 0.625f, activeControls.translateBtnPos.scale)
        rawRightStickPos = CustomControlPos(0.845f, 0.578f, activeControls.rightStickPos.scale)
    }

    val spacingFactor = (profile.buttonSpacingPercent.coerceIn(100, 180) / 100f)
    val faceBtnRadius: Float
    val faceButtons: List<ResolvedFaceButton>
    if (showSixButtons) {
        val safeW = (w - safeLeftPx - safeRightPx).coerceAtLeast(1f)
        val rawR6 = (abR * 0.84f).coerceIn(50f, maxOf(102f, dpToPx(34f)))
        val maxFitR6 = if (!isLandscape) {
            ((safeW * 0.54f) / 6.44f).coerceAtLeast(50f)
        } else {
            ((safeW * 0.180f) / 6.20f).coerceIn(dpToPx(16f), maxOf(92f, dpToPx(32f)))
        }
        val r6 = minOf(rawR6, maxFitR6)
        faceBtnRadius = r6
        val stepX = r6 * 2.10f * (0.92f + 0.08f * spacingFactor)
        val rowGap = r6 * 2.18f
        val edgePad = r6 + 10f
        val cxMin = (safeLeftPx + edgePad + stepX).coerceAtMost(w * 0.5f)
        val cxMax = (w - safeRightPx - edgePad - stepX).coerceAtLeast(cxMin)
        val cx = abBase.x.coerceIn(cxMin, cxMax)
        val arcRiseMid = r6 * 0.22f
        val arcRiseRight = r6 * 0.42f
        val minBottomY = safeTopPx + edgePad + rowGap + arcRiseRight
        val maxBottomY = (h - safeBottomPx - edgePad).coerceAtLeast(minBottomY)
        val bottomY = (abBase.y + rowGap * 0.52f).coerceIn(minBottomY, maxBottomY)
        val topY = (bottomY - rowGap).coerceAtLeast(safeTopPx + edgePad + arcRiseRight)
        val x3 = cx - stepX
        val x2 = cx
        val x1 = cx + stepX
        faceButtons = listOf(
            ResolvedFaceButton("III", NativeCore.KEY_III, Offset(x3, bottomY), isPrimary = false),
            ResolvedFaceButton("II", NativeCore.KEY_II, Offset(x2, bottomY - arcRiseMid), isPrimary = true),
            ResolvedFaceButton("I", NativeCore.KEY_I, Offset(x1, bottomY - arcRiseRight), isPrimary = true),
            ResolvedFaceButton("IV", NativeCore.KEY_IV, Offset(x3, topY), isPrimary = false),
            ResolvedFaceButton("V", NativeCore.KEY_V, Offset(x2, topY - arcRiseMid), isPrimary = false),
            ResolvedFaceButton("VI", NativeCore.KEY_VI, Offset(x1, topY - arcRiseRight), isPrimary = false),
        )
    } else {
        faceBtnRadius = abR
        val btnA: Offset
        val btnB: Offset
        if (profile.separateFaceButtons) {
            val padA = btnAR + 10f
            val padB = btnBR + 10f
            btnA = Offset(
                (w * activeControls.btnAPos.xFraction).coerceIn(safeLeftPx + padA, (w - safeRightPx - padA).coerceAtLeast(safeLeftPx + padA)),
                (h * activeControls.btnAPos.yFraction).coerceIn(safeTopPx + padA, (h - safeBottomPx - padA).coerceAtLeast(safeTopPx + padA)),
            )
            btnB = Offset(
                (w * activeControls.btnBPos.xFraction).coerceIn(safeLeftPx + padB, (w - safeRightPx - padB).coerceAtLeast(safeLeftPx + padB)),
                (h * activeControls.btnBPos.yFraction).coerceIn(safeTopPx + padB, (h - safeBottomPx - padB).coerceAtLeast(safeTopPx + padB)),
            )
        } else {
            val halfDist = abR * 1.05f * (0.75f + 0.25f * spacingFactor)
            val dx = halfDist * 0.86f
            val dy = halfDist * 0.51f
            val abPad = abR + 10f
            val minCenterX = safeLeftPx + abPad + dx
            val maxCenterX = (w - safeRightPx - abPad - dx).coerceAtLeast(minCenterX)
            val clampedBaseX = abBase.x.coerceIn(minCenterX, maxCenterX)
            val minCenterY = safeTopPx + abPad + dy
            val maxCenterY = (h - safeBottomPx - abPad - dy).coerceAtLeast(minCenterY)
            val clampedBaseY = abBase.y.coerceIn(minCenterY, maxCenterY)
            btnB = Offset(clampedBaseX - dx, clampedBaseY + dy)
            btnA = Offset(clampedBaseX + dx, clampedBaseY - dy)
        }
        val rB = if (profile.separateFaceButtons) btnBR else abR
        val rA = if (profile.separateFaceButtons) btnAR else abR
        faceButtons = listOf(
            ResolvedFaceButton("II", NativeCore.KEY_II, btnB, isPrimary = true, radius = rB),
            ResolvedFaceButton("I", NativeCore.KEY_I, btnA, isPrimary = true, radius = rA),
        )
    }

    val resolvedSelect = Offset(
        selectC.x.coerceIn(safeLeftPx + selectPillW * 0.5f + 8f, (w - safeRightPx - selectPillW * 0.5f - 8f).coerceAtLeast(safeLeftPx + selectPillW * 0.5f + 8f)),
        selectC.y.coerceIn(safeTopPx + selectPillH * 0.5f + 8f, (h - safeBottomPx - selectPillH * 0.5f - 8f).coerceAtLeast(safeTopPx + selectPillH * 0.5f + 8f)),
    )
    val resolvedStart = Offset(
        startC.x.coerceIn(safeLeftPx + startPillW * 0.5f + 8f, (w - safeRightPx - startPillW * 0.5f - 8f).coerceAtLeast(safeLeftPx + startPillW * 0.5f + 8f)),
        startC.y.coerceIn(safeTopPx + startPillH * 0.5f + 8f, (h - safeBottomPx - startPillH * 0.5f - 8f).coerceAtLeast(safeTopPx + startPillH * 0.5f + 8f)),
    )
    val turboIIPos = Offset(
        (w * rawTurboIIPos.xFraction).coerceIn(safeLeftPx + turboIIPillW * 0.5f + 8f, (w - safeRightPx - turboIIPillW * 0.5f - 8f).coerceAtLeast(safeLeftPx + turboIIPillW * 0.5f + 8f)),
        (h * rawTurboIIPos.yFraction).coerceIn(safeTopPx + turboIIPillH * 0.5f + 8f, (h - safeBottomPx - turboIIPillH * 0.5f - 8f).coerceAtLeast(safeTopPx + turboIIPillH * 0.5f + 8f)),
    )
    val turboIPos = Offset(
        (w * rawTurboIPos.xFraction).coerceIn(safeLeftPx + turboIPillW * 0.5f + 8f, (w - safeRightPx - turboIPillW * 0.5f - 8f).coerceAtLeast(safeLeftPx + turboIPillW * 0.5f + 8f)),
        (h * rawTurboIPos.yFraction).coerceIn(safeTopPx + turboIPillH * 0.5f + 8f, (h - safeBottomPx - turboIPillH * 0.5f - 8f).coerceAtLeast(safeTopPx + turboIPillH * 0.5f + 8f)),
    )

    val minQuickX = safeLeftPx + qBtnR + 8f
    val maxQuickX = (w - safeRightPx - qBtnR - 8f).coerceAtLeast(minQuickX)
    val minQuickY = safeTopPx + qBtnR + 8f
    val maxQuickY = (h - safeBottomPx - qBtnR - 8f).coerceAtLeast(minQuickY)

    fun clampQuick(xf: Float, yf: Float): Offset = Offset(
        (w * xf).coerceIn(minQuickX, maxQuickX),
        (h * yf).coerceIn(minQuickY, maxQuickY),
    )

    val minAuxX = safeLeftPx + auxPillW * 0.5f + 8f
    val maxAuxX = (w - safeRightPx - auxPillW * 0.5f - 8f).coerceAtLeast(minAuxX)
    val minAuxY = safeTopPx + auxPillH * 0.5f + 8f
    val maxAuxY = (h - safeBottomPx - auxPillH * 0.5f - 8f).coerceAtLeast(minAuxY)

    fun clampAuxPill(xf: Float, yf: Float): Offset = Offset(
        (w * xf).coerceIn(minAuxX, maxAuxX),
        (h * yf).coerceIn(minAuxY, maxAuxY),
    )

    val dpadPad = dpadR + 10f
    val resolvedDpadCenter = Offset(
        dpadC.x.coerceIn(safeLeftPx + dpadPad, (w - safeRightPx - dpadPad).coerceAtLeast(safeLeftPx + dpadPad)),
        dpadC.y.coerceIn(safeTopPx + dpadPad, (h - safeBottomPx - dpadPad).coerceAtLeast(safeTopPx + dpadPad)),
    )

    val kbdCenter = clampAuxPill(rawKbdPos.xFraction, rawKbdPos.yFraction)
    val rawMediaCenter = clampAuxPill(rawMediaPos.xFraction, rawMediaPos.yFraction)
    val mediaCenter = if (!isLandscape && !useCustomPos && rawMediaCenter.y <= resolvedDpadCenter.y) {
        val wellR = dpadR * 1.04f
        val clearanceMarginPx = dpToPx(12f)
        val maxMediaY = (resolvedDpadCenter.y - wellR - auxPillH * 0.5f - clearanceMarginPx).coerceAtLeast(minAuxY)
        if (rawMediaCenter.y > maxMediaY) rawMediaCenter.copy(y = maxMediaY) else rawMediaCenter
    } else {
        rawMediaCenter
    }
    val sixBtnCenter = clampAuxPill(rawSixBtnPos.xFraction, rawSixBtnPos.yFraction)
    val mouseCenter = clampAuxPill(rawMousePos.xFraction, rawMousePos.yFraction)
    val screenshotCenter = clampQuick(rawShotPos.xFraction, rawShotPos.yFraction)
    val translateCenter = clampQuick(rawTransPos.xFraction, rawTransPos.yFraction)

    val mouseBtnW = if (isLandscape) (auxPillW * 0.78f).coerceIn(100f, 146f) else (auxPillW * 0.80f).coerceIn(118f, 180f)
    val mouseBtnH = auxPillH * 0.94f
    val lmbX: Float
    val rmbX: Float
    val mouseSubY: Float
    if (isLandscape) {
        val railOnRight = mouseCenter.x >= w * 0.5f
        val railMinX = if (railOnRight) {
            maxOf(safeLeftPx + mouseBtnW * 0.5f + 6f, w * 0.806f + mouseBtnW * 0.5f)
        } else {
            safeLeftPx + mouseBtnW * 0.5f + 6f
        }
        val railMaxX = if (railOnRight) {
            (w - safeRightPx - mouseBtnW * 0.5f - 6f).coerceAtLeast(railMinX)
        } else {
            minOf(w - safeRightPx - mouseBtnW * 0.5f - 6f, w * 0.194f - mouseBtnW * 0.5f).coerceAtLeast(railMinX)
        }
        val pairHalf = mouseBtnW * 0.54f
        val centerRailX = mouseCenter.x.coerceIn(
            (railMinX + pairHalf).coerceAtMost(railMaxX),
            (railMaxX - pairHalf).coerceAtLeast(railMinX),
        )
        lmbX = (centerRailX - pairHalf).coerceIn(railMinX, railMaxX)
        rmbX = (centerRailX + pairHalf).coerceIn(railMinX, railMaxX)
        val belowMouseY = mouseCenter.y + auxPillH * 1.14f
        val aboveMouseY = mouseCenter.y - auxPillH * 1.14f
        mouseSubY = if (belowMouseY + mouseBtnH * 0.5f <= h - safeBottomPx - 6f) {
            belowMouseY
        } else {
            aboveMouseY.coerceIn(minAuxY, maxAuxY)
        }
    } else if (!useCustomPos) {
        lmbX = (w * 0.400f).coerceIn(safeLeftPx + mouseBtnW * 0.5f + 8f, (w - safeRightPx - mouseBtnW * 1.5f - 12f).coerceAtLeast(safeLeftPx + mouseBtnW * 0.5f + 8f))
        rmbX = (w * 0.600f).coerceIn(lmbX + mouseBtnW + 8f, (w - safeRightPx - mouseBtnW * 0.5f - 8f).coerceAtLeast(lmbX + mouseBtnW + 8f))
        mouseSubY = (h * 0.678f).coerceIn(minAuxY, maxAuxY)
    } else {
        lmbX = (mouseCenter.x - mouseBtnW * 0.55f).coerceIn(minAuxX, (maxAuxX - mouseBtnW * 1.10f).coerceAtLeast(minAuxX))
        rmbX = (lmbX + mouseBtnW * 1.10f).coerceIn(minAuxX, maxAuxX)
        val belowY = mouseCenter.y + auxPillH * 1.24f
        val aboveY = mouseCenter.y - auxPillH * 1.24f
        fun overlapsOtherAux(candY: Float): Boolean {
            val avoidCenters = buildList {
                if (showMediaSwapPill) add(mediaCenter to Offset(auxPillW, auxPillH))
                if (showScreenshotBtn) add(screenshotCenter to Offset(qBtnR * 2f, qBtnR * 2f))
                if (showTranslateBtn) add(translateCenter to Offset(qBtnR * 2f, qBtnR * 2f))
                if (showKeyboardPill) add(kbdCenter to Offset(auxPillW, auxPillH))
                if (showSixBtnTogglePill) add(sixBtnCenter to Offset(auxPillW, auxPillH))
            }
            return avoidCenters.any { (other, otherSize) ->
                val minDy = (auxPillH + otherSize.y) * 0.52f + 6f
                val minDx = (mouseBtnW + otherSize.x) * 0.52f + 4f
                abs(candY - other.y) < minDy &&
                    (abs(lmbX - other.x) < minDx || abs(rmbX - other.x) < minDx)
            }
        }
        mouseSubY = when {
            belowY + mouseBtnH * 0.5f <= h - safeBottomPx - 6f && !overlapsOtherAux(belowY) -> belowY
            aboveY - mouseBtnH * 0.5f >= minAuxY && !overlapsOtherAux(aboveY) -> aboveY
            belowY + mouseBtnH * 0.5f <= h - safeBottomPx - 6f -> belowY
            else -> aboveY.coerceIn(minAuxY, maxAuxY)
        }
    }

    val rStickPad = rStickR + 10f
    val rStickCenter = Offset(
        (w * rawRightStickPos.xFraction).coerceIn(safeLeftPx + rStickPad, (w - safeRightPx - rStickPad).coerceAtLeast(safeLeftPx + rStickPad)),
        (h * rawRightStickPos.yFraction).coerceIn(safeTopPx + rStickPad, (h - safeBottomPx - rStickPad).coerceAtLeast(safeTopPx + rStickPad)),
    )

    val effDpadSwap = if (profile.swapDpadAndStick) Offset(resolvedDpadCenter.x, (safeTopPx + (h - safeTopPx - safeBottomPx) * (if (isLandscape) 0.56f else 0.64f)).coerceIn(safeTopPx + dpadR + 8f, (h - safeBottomPx - dpadR - 8f).coerceAtLeast(safeTopPx + dpadR + 8f))) else resolvedDpadCenter
    return ResolvedControlRects(
        dpadCenter = effDpadSwap,
        dpadRadius = dpadR,
        faceButtons = faceButtons,
        btnRadius = faceBtnRadius,
        selectCenter = resolvedSelect,
        startCenter = resolvedStart,
        pillW = pillW,
        pillH = pillH,
        selectPillW = selectPillW,
        selectPillH = selectPillH,
        startPillW = startPillW,
        startPillH = startPillH,
        turboIICenter = turboIIPos,
        turboICenter = turboIPos,
        turboPillW = turboW,
        turboPillH = turboH,
        turboIIPillW = turboIIPillW,
        turboIIPillH = turboIIPillH,
        turboIPillW = turboIPillW,
        turboIPillH = turboIPillH,
        menuCenter = clampQuick(rawMenuPos.xFraction, rawMenuPos.yFraction),
        rewindCenter = clampQuick(rawRewindPos.xFraction, rawRewindPos.yFraction),
        fastForwardCenter = clampQuick(rawFfPos.xFraction, rawFfPos.yFraction),
        quickSaveCenter = clampQuick(rawQSavePos.xFraction, rawQSavePos.yFraction),
        quickLoadCenter = clampQuick(rawQLoadPos.xFraction, rawQLoadPos.yFraction),
        keyboardCenter = kbdCenter,
        mediaSwapCenter = mediaCenter,
        screenshotCenter = screenshotCenter,
        translateCenter = translateCenter,
        sixBtnToggleCenter = sixBtnCenter,
        mouseToggleCenter = mouseCenter,
        mouseLmbCenter = Offset(lmbX, mouseSubY),
        mouseRmbCenter = Offset(rmbX, mouseSubY),
        mouseBtnW = mouseBtnW,
        mouseBtnH = mouseBtnH,
        auxPillW = auxPillW,
        auxPillH = auxPillH,
        kbdPillW = (auxPillW * ctrlScale(rawKbdPos)).coerceIn(104f, 340f),
        kbdPillH = (auxPillH * ctrlScale(rawKbdPos)).coerceIn(32f, 180f),
        mediaPillW = (auxPillW * ctrlScale(rawMediaPos)).coerceIn(104f, 340f),
        mediaPillH = (auxPillH * ctrlScale(rawMediaPos)).coerceIn(32f, 180f),
        sixBtnPillW = (auxPillW * ctrlScale(rawSixBtnPos)).coerceIn(104f, 340f),
        sixBtnPillH = (auxPillH * ctrlScale(rawSixBtnPos)).coerceIn(32f, 180f),
        mousePillW = (auxPillW * ctrlScale(rawMousePos)).coerceIn(104f, 340f),
        mousePillH = (auxPillH * ctrlScale(rawMousePos)).coerceIn(32f, 180f),
        rightStickCenter = rStickCenter,
        rightStickRadius = rStickR,
        quickBtnRadius = qBtnR,
        menuBtnRadius = (qBtnR * ctrlScale(rawMenuPos)).coerceIn(28f, 125f),
        rewindBtnRadius = (qBtnR * ctrlScale(rawRewindPos)).coerceIn(28f, 125f),
        ffBtnRadius = (qBtnR * ctrlScale(rawFfPos)).coerceIn(28f, 125f),
        qSaveBtnRadius = (qBtnR * ctrlScale(rawQSavePos)).coerceIn(28f, 125f),
        qLoadBtnRadius = (qBtnR * ctrlScale(rawQLoadPos)).coerceIn(28f, 125f),
        screenshotBtnRadius = (qBtnR * ctrlScale(rawShotPos)).coerceIn(28f, 125f),
        translateBtnRadius = (qBtnR * ctrlScale(rawTransPos)).coerceIn(28f, 125f),
    )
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
    onToggleFastForward: () -> Unit,
    onRewindTap: () -> Unit,
    onOpenMenu: () -> Unit,
    keyboardVisible: Boolean = false,
    onToggleKeyboard: () -> Unit = {},
    onSwapMedia: (() -> Unit)? = null,
    onRightStickChanged: (Float, Float) -> Unit = { _, _ -> },
    onRightStickClick: () -> Unit = {},
    onScreenshotClick: () -> Unit = {},
    onTranslateClick: () -> Unit = {},
    onToggleSixButtons: () -> Unit = {},
    onToggleMouseMode: () -> Unit = {},
    isMouseModeActive: Boolean = false,
    onMouseLeftChanged: (Boolean) -> Unit = {},
    onMouseRightChanged: (Boolean) -> Unit = {},
    externalHighlightedKeys: Int = 0,
    showGameplayControls: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val vibrator = remember(context) { resolveVibrator(context) }
    val style = remember(profile.buttonStyle, system, profile.customAccentColorHex) { OverlayCustomizationKit.applyAccentTint(ButtonThemeManager.resolve(profile.buttonStyle, system), profile.customAccentColorHex) }
    val alpha = (profile.opacityPercent.coerceIn(20, 100) / 100f)
    val baseScale = (profile.scalePercent.coerceIn(70, 140) / 100f)
    val preset = OverlayLayoutPreset.fromKey(profile.layoutPreset)
    val showSixButtons = profile.showSixButtons ||
        system == ConsoleSystem.PCFX ||
        preset == OverlayLayoutPreset.AVENUE_PAD_6 ||
        preset == OverlayLayoutPreset.FX_PAD
    val showTurboSwitches = profile.showTurboSwitches && !system.isComputer
    val showKeyboardPill = system.isComputer || profile.showKeyboardBtn
    val showMediaSwapPill = onSwapMedia != null && profile.showMediaBtn && system.supportsMediaSwap
    val showScreenshotBtn = profile.showQuickStrip && profile.showScreenshotBtn
    val showTranslateBtn = profile.showQuickStrip && profile.showTranslateBtn
    val showSixBtnTogglePill = !system.isComputer && profile.showSixBtnToggle
    val showMouseTogglePill = profile.showMouseToggle
    val showRightStickWidget = profile.showRightStick && profile.rightStickMode != RightStickMode.OFF

    var activeTouchMask by remember { mutableIntStateOf(0) }
    var turboIActive by remember { mutableStateOf(false) }
    var turboIIActive by remember { mutableStateOf(false) }
    fun currentTurboMask(): Int =
        (if (turboIActive) NativeCore.KEY_TURBO_I else 0) or
            (if (turboIIActive) NativeCore.KEY_TURBO_II else 0)
    val latestExternalKeys by rememberUpdatedState(externalHighlightedKeys)
    val touchMaskProvider = remember { { activeTouchMask or currentTurboMask() or latestExternalKeys } }
    val pointerButtons = remember { mutableMapOf<Int, Int>() }
    val quickBounds = remember { mutableStateMapOf<QuickActionId, Rect>() }
    val pointerQuickButtons = remember { mutableMapOf<Int, QuickActionId>() }
    val quickCallbacks = remember { mutableMapOf<QuickActionId, () -> Unit>() }

    var mouseLmbPressed by remember { mutableStateOf(false) }
    var mouseRmbPressed by remember { mutableStateOf(false) }
    val pointerMouseButtons = remember { mutableMapOf<Int, QuickActionId>() }
    val latestOnMouseLeftChanged by rememberUpdatedState(onMouseLeftChanged)
    val latestOnMouseRightChanged by rememberUpdatedState(onMouseRightChanged)
    val latestOnRightStickChanged by rememberUpdatedState(onRightStickChanged)
    val latestOnRightStickClick by rememberUpdatedState(onRightStickClick)

    var stickDx by remember { mutableFloatStateOf(0f) }
    var stickDy by remember { mutableFloatStateOf(0f) }
    var stickPointerId by remember { mutableIntStateOf(-1) }
    val stickDxProvider = remember { { stickDx } }
    val stickDyProvider = remember { { stickDy } }

    var rightStickDx by remember { mutableFloatStateOf(0f) }
    var rightStickDy by remember { mutableFloatStateOf(0f) }
    var rightStickPointerId by remember { mutableIntStateOf(-1) }
    var rightStickDownTimeMs by remember { mutableLongStateOf(0L) }
    var rightStickMaxMovePx by remember { mutableFloatStateOf(0f) }
    val rightStickDxProvider = remember { { rightStickDx } }
    val rightStickDyProvider = remember { { rightStickDy } }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val isLandscape = w > h
        val activeControls = if (isLandscape) profile.landscapeControls else profile.portraitControls

        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val safeDrawing = WindowInsets.safeDrawing
        val safeLeftPx = safeDrawing.getLeft(density, layoutDirection).toFloat()
        val safeTopPx = safeDrawing.getTop(density).toFloat()
        val safeRightPx = safeDrawing.getRight(density, layoutDirection).toFloat()
        val safeBottomPx = safeDrawing.getBottom(density).toFloat()

        val rects = remember(
            w, h, isLandscape, preset, profile, baseScale, activeControls, density,
            safeLeftPx, safeTopPx, safeRightPx, safeBottomPx,
            showSixButtons, showTurboSwitches, showKeyboardPill, showMediaSwapPill,
            showScreenshotBtn, showTranslateBtn, showSixBtnTogglePill, showMouseTogglePill, showRightStickWidget,
            isMouseModeActive,
        ) {
            computeVirtualGamepadLayout(
                w = w,
                h = h,
                densityPx = density.density,
                safeLeftPx = safeLeftPx,
                safeTopPx = safeTopPx,
                safeRightPx = safeRightPx,
                safeBottomPx = safeBottomPx,
                system = system,
                profile = profile,
                isMouseModeActive = isMouseModeActive,
                hasSwapMedia = onSwapMedia != null,
            )
        }

        fun resolveDirectionalMask(dx: Float, dy: Float): Int {
            val dist = hypot(dx, dy)
            if (profile.useAnalogStick) {
                val deadzone = rects.dpadRadius * 0.14f
                if (dist < deadzone) return 0
                var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
                if (angle < 0.0) angle += 360.0
                return when {
                    angle >= 337.5 || angle < 22.5 -> NativeCore.KEY_RIGHT
                    angle < 67.5 -> NativeCore.KEY_RIGHT or NativeCore.KEY_DOWN
                    angle < 112.5 -> NativeCore.KEY_DOWN
                    angle < 157.5 -> NativeCore.KEY_DOWN or NativeCore.KEY_LEFT
                    angle < 202.5 -> NativeCore.KEY_LEFT
                    angle < 247.5 -> NativeCore.KEY_LEFT or NativeCore.KEY_UP
                    angle < 292.5 -> NativeCore.KEY_UP
                    else -> NativeCore.KEY_UP or NativeCore.KEY_RIGHT
                }
            }
            val dead = rects.dpadRadius * 0.22f
            var mask = 0
            if (dx < -dead) mask = mask or NativeCore.KEY_LEFT
            if (dx > dead) mask = mask or NativeCore.KEY_RIGHT
            if (dy < -dead) mask = mask or NativeCore.KEY_UP
            if (dy > dead) mask = mask or NativeCore.KEY_DOWN
            return mask
        }

        fun updateStickDisplacement(dx: Float, dy: Float) {
            val maxTravel = rects.dpadRadius * 0.44f
            val dist = hypot(dx, dy)
            if (dist > maxTravel && dist > 0.001f) {
                val s = maxTravel / dist
                stickDx = dx * s
                stickDy = dy * s
            } else {
                stickDx = dx
                stickDy = dy
            }
        }

        fun updateRightStickDisplacement(dx: Float, dy: Float) {
            val maxTravel = (rects.rightStickRadius * 0.46f).coerceAtLeast(1f)
            val dist = hypot(dx, dy)
            if (dist > maxTravel && dist > 0.001f) {
                val s = maxTravel / dist
                rightStickDx = dx * s
                rightStickDy = dy * s
            } else {
                rightStickDx = dx
                rightStickDy = dy
            }
            latestOnRightStickChanged(
                (rightStickDx / maxTravel).coerceIn(-1f, 1f),
                (rightStickDy / maxTravel).coerceIn(-1f, 1f),
            )
        }

        fun resolveNonDpadMaskAt(pt: Offset): Int {
            fun distSqTo(c: Offset): Float {
                val cx = pt.x - c.x
                val cy = pt.y - c.y
                return cx * cx + cy * cy
            }
            if (profile.showFaceButtons) {
                var bestKey = 0
                var bestDist = Float.MAX_VALUE
                for (btn in rects.faceButtons) {
                    val r = (if (btn.radius > 0f) btn.radius else rects.btnRadius) * 1.18f
                    val d = distSqTo(btn.center)
                    if (d <= r * r && d < bestDist) {
                        bestDist = d
                        bestKey = btn.keyBit
                    }
                }
                if (bestKey != 0) return bestKey
            }

            fun insideRect(c: Offset, rw: Float, rh: Float): Boolean {
                return abs(pt.x - c.x) <= rw * 0.62f && abs(pt.y - c.y) <= rh * 0.90f
            }
            if (profile.showSelectBtn && insideRect(rects.selectCenter, rects.selectPillW, rects.selectPillH)) return NativeCore.KEY_SELECT
            if (profile.showStartBtn && insideRect(rects.startCenter, rects.startPillW, rects.startPillH)) return NativeCore.KEY_RUN
            return 0
        }

        fun resolveTurboSwitchTap(pt: Offset): Boolean {
            if (!showTurboSwitches) return false
            fun insideTurbo(c: Offset, tw: Float, th: Float): Boolean {
                return abs(pt.x - c.x) <= tw * 0.65f && abs(pt.y - c.y) <= th * 1.10f
            }
            if (insideTurbo(rects.turboIICenter, rects.turboIIPillW, rects.turboIIPillH)) {
                turboIIActive = !turboIIActive
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                onKeyMaskChanged(activeTouchMask or currentTurboMask())
                return true
            }
            if (insideTurbo(rects.turboICenter, rects.turboIPillW, rects.turboIPillH)) {
                turboIActive = !turboIActive
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                onKeyMaskChanged(activeTouchMask or currentTurboMask())
                return true
            }
            return false
        }

        fun isInsideDpadArea(pt: Offset, radiusMultiplier: Float = 1.30f): Boolean {
            if (!profile.showDpad) return false
            val dx = pt.x - rects.dpadCenter.x
            val dy = pt.y - rects.dpadCenter.y
            val hitR = rects.dpadRadius * radiusMultiplier
            return dx * dx + dy * dy <= hitR * hitR
        }

        fun isInsideRightStickArea(pt: Offset, radiusMultiplier: Float = 1.25f): Boolean {
            if (!showRightStickWidget) return false
            val dx = pt.x - rects.rightStickCenter.x
            val dy = pt.y - rects.rightStickCenter.y
            val hitR = rects.rightStickRadius * radiusMultiplier
            return dx * dx + dy * dy <= hitR * hitR
        }

        fun resolveMouseButtonHit(pt: Offset): QuickActionId? {
            if (!isMouseModeActive) return null
            val lmbRect = quickBounds[QuickActionId.MOUSE_LMB]
            if (lmbRect != null && lmbRect.contains(pt)) return QuickActionId.MOUSE_LMB
            val rmbRect = quickBounds[QuickActionId.MOUSE_RMB]
            if (rmbRect != null && rmbRect.contains(pt)) return QuickActionId.MOUSE_RMB
            return null
        }

        fun syncMouseButtonStates() {
            val lPressed = pointerMouseButtons.values.any { it == QuickActionId.MOUSE_LMB }
            val rPressed = pointerMouseButtons.values.any { it == QuickActionId.MOUSE_RMB }
            if (lPressed != mouseLmbPressed) {
                mouseLmbPressed = lPressed
                latestOnMouseLeftChanged(lPressed)
            }
            if (rPressed != mouseRmbPressed) {
                mouseRmbPressed = rPressed
                latestOnMouseRightChanged(rPressed)
            }
        }

        fun dispatchQuickActionAt(pt: Offset): QuickActionId? {
            for ((id, rect) in quickBounds) {
                if (id == QuickActionId.MOUSE_LMB || id == QuickActionId.MOUSE_RMB) continue
                if (rect.contains(pt)) {
                    quickCallbacks[id]?.invoke()
                    return id
                }
            }
            return null
        }

        val turboSwitchPointers = remember { mutableSetOf<Int>() }

        // Multi-touch surface capturing all physical-style virtual buttons
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(alpha)
                .pointerInteropFilter { ev ->
                    val action = ev.actionMasked
                    val idx = ev.actionIndex
                    var changed = false
                    when (action) {
                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                            val pid = ev.getPointerId(idx)
                            val pt = Offset(ev.getX(idx), ev.getY(idx))
                            val mouseBtn = resolveMouseButtonHit(pt)
                            if (mouseBtn != null) {
                                pointerMouseButtons[pid] = mouseBtn
                                triggerHapticTick(vibrator, profile.hapticsEnabled)
                                syncMouseButtonStates()
                            } else {
                                val quickId = dispatchQuickActionAt(pt)
                                if (quickId != null) {
                                    pointerQuickButtons[pid] = quickId
                                } else if (!showGameplayControls) {
                                    // Gameplay controls hidden on gamepad; ignore non-hotkey touches
                                } else if (resolveTurboSwitchTap(pt)) {
                                    turboSwitchPointers.add(pid)
                                } else if (rightStickPointerId == -1 && isInsideRightStickArea(pt, 1.25f)) {
                                    rightStickPointerId = pid
                                    rightStickDownTimeMs = System.currentTimeMillis()
                                    val dx = pt.x - rects.rightStickCenter.x
                                    val dy = pt.y - rects.rightStickCenter.y
                                    rightStickMaxMovePx = hypot(dx, dy)
                                    updateRightStickDisplacement(dx, dy)
                                    triggerHapticTick(vibrator, profile.hapticsEnabled)
                                } else if (stickPointerId == -1 && isInsideDpadArea(pt, 1.30f)) {
                                    stickPointerId = pid
                                    val dx = pt.x - rects.dpadCenter.x
                                    val dy = pt.y - rects.dpadCenter.y
                                    updateStickDisplacement(dx, dy)
                                    pointerButtons[pid] = resolveDirectionalMask(dx, dy)
                                    changed = true
                                } else {
                                    val mask = resolveNonDpadMaskAt(pt)
                                    if (mask != 0) {
                                        pointerButtons[pid] = mask
                                        changed = true
                                    }
                                }
                            }
                        }
                        MotionEvent.ACTION_MOVE -> {
                            for (i in 0 until ev.pointerCount) {
                                val pid = ev.getPointerId(i)
                                if (pid in pointerQuickButtons || pid in turboSwitchPointers || pid in pointerMouseButtons) continue
                                val pt = Offset(ev.getX(i), ev.getY(i))
                                if (pid == rightStickPointerId) {
                                    val dx = pt.x - rects.rightStickCenter.x
                                    val dy = pt.y - rects.rightStickCenter.y
                                    rightStickMaxMovePx = maxOf(rightStickMaxMovePx, hypot(dx, dy))
                                    updateRightStickDisplacement(dx, dy)
                                } else if (pid == stickPointerId) {
                                    val dx = pt.x - rects.dpadCenter.x
                                    val dy = pt.y - rects.dpadCenter.y
                                    if (profile.useAnalogStick || isInsideDpadArea(pt, 1.36f)) {
                                        updateStickDisplacement(dx, dy)
                                        val mask = resolveDirectionalMask(dx, dy)
                                        val prev = pointerButtons[pid] ?: 0
                                        if (mask != prev) {
                                            pointerButtons[pid] = mask
                                            changed = true
                                        }
                                    } else {
                                        stickPointerId = -1
                                        stickDx = 0f
                                        stickDy = 0f
                                        val mask = resolveNonDpadMaskAt(pt)
                                        val prev = pointerButtons[pid] ?: 0
                                        if (mask != prev) {
                                            if (mask == 0) pointerButtons.remove(pid) else pointerButtons[pid] = mask
                                            changed = true
                                        }
                                    }
                                } else if (stickPointerId == -1 && isInsideDpadArea(pt, 1.30f)) {
                                    stickPointerId = pid
                                    val dx = pt.x - rects.dpadCenter.x
                                    val dy = pt.y - rects.dpadCenter.y
                                    updateStickDisplacement(dx, dy)
                                    val mask = resolveDirectionalMask(dx, dy)
                                    val prev = pointerButtons[pid] ?: 0
                                    if (mask != prev) {
                                        pointerButtons[pid] = mask
                                        changed = true
                                    }
                                } else {
                                    val mask = resolveNonDpadMaskAt(pt)
                                    val prev = pointerButtons[pid] ?: 0
                                    if (mask != prev) {
                                        if (mask == 0) pointerButtons.remove(pid) else pointerButtons[pid] = mask
                                        changed = true
                                    }
                                }
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                            val pid = ev.getPointerId(idx)
                            pointerQuickButtons.remove(pid)
                            turboSwitchPointers.remove(pid)
                            if (pointerMouseButtons.remove(pid) != null) {
                                syncMouseButtonStates()
                            }
                            if (pid == rightStickPointerId) {
                                val elapsed = System.currentTimeMillis() - rightStickDownTimeMs
                                val wasTap = elapsed < 240L && rightStickMaxMovePx < rects.rightStickRadius * 0.24f
                                rightStickPointerId = -1
                                rightStickDx = 0f
                                rightStickDy = 0f
                                latestOnRightStickChanged(0f, 0f)
                                if (wasTap) {
                                    latestOnRightStickClick()
                                }
                            }
                            if (pid == stickPointerId) {
                                stickPointerId = -1
                                stickDx = 0f
                                stickDy = 0f
                            }
                            if (pointerButtons.remove(pid) != null) changed = true
                        }
                        MotionEvent.ACTION_CANCEL -> {
                            pointerQuickButtons.clear()
                            turboSwitchPointers.clear()
                            if (pointerMouseButtons.isNotEmpty()) {
                                pointerMouseButtons.clear()
                                syncMouseButtonStates()
                            }
                            if (rightStickPointerId != -1) {
                                rightStickPointerId = -1
                                rightStickDx = 0f
                                rightStickDy = 0f
                                latestOnRightStickChanged(0f, 0f)
                            }
                            stickPointerId = -1
                            stickDx = 0f
                            stickDy = 0f
                            if (pointerButtons.isNotEmpty()) {
                                pointerButtons.clear()
                                changed = true
                            }
                        }
                    }
                    if (changed) {
                        var combined = 0
                        for (m in pointerButtons.values) combined = combined or m
                        val prevCombined = activeTouchMask
                        if (combined != prevCombined) {
                            val newlyPressed = combined and prevCombined.inv()
                            if (newlyPressed != 0) {
                                triggerHapticTick(vibrator, profile.hapticsEnabled)
                            }
                            activeTouchMask = combined
                            onKeyMaskChanged(combined or currentTurboMask())
                        }
                    }
                    pointerButtons.isNotEmpty() ||
                        stickPointerId != -1 ||
                        rightStickPointerId != -1 ||
                        pointerQuickButtons.isNotEmpty() ||
                        turboSwitchPointers.isNotEmpty() ||
                        pointerMouseButtons.isNotEmpty()
                },
        ) {
            val gameplayAlpha by animateFloatAsState(
                targetValue = if (showGameplayControls) 1f else 0f,
                animationSpec = tween(200),
                label = "gameplayOverlayFade",
            )
            if (gameplayAlpha > 0.01f) {
            Box(modifier = Modifier.fillMaxSize().alpha(gameplayAlpha)) {
            if (profile.showDpad) {
                if (profile.useAnalogStick) {
                    ModernAnalogStick(
                        center = rects.dpadCenter,
                        radius = rects.dpadRadius,
                        stickDxProvider = stickDxProvider,
                        stickDyProvider = stickDyProvider,
                        style = style,
                        touchMaskProvider = touchMaskProvider,
                        stickStyle = profile.stickStyle,
                    )
                } else {
                    Modern3DDpad(
                        center = rects.dpadCenter,
                        radius = rects.dpadRadius,
                        style = style,
                        touchMaskProvider = touchMaskProvider,
                    )
                }
            }

            if (showRightStickWidget) {
                ModernAnalogStick(
                    center = rects.rightStickCenter,
                    radius = rects.rightStickRadius,
                    stickDxProvider = rightStickDxProvider,
                    stickDyProvider = rightStickDyProvider,
                    style = style,
                    touchMaskProvider = { 0 },
                    badgeText = "R",
                    showDeflectionRing = true,
                )
            }

            if (profile.showFaceButtons) {
                rects.faceButtons.forEach { btn ->
                    val topC = when {
                        btn.keyBit == NativeCore.KEY_I -> style.btnATop
                        btn.keyBit == NativeCore.KEY_II -> style.btnBTop
                        else -> style.shoulderTop
                    }
                    val botC = when {
                        btn.keyBit == NativeCore.KEY_I -> style.btnABottom
                        btn.keyBit == NativeCore.KEY_II -> style.btnBBottom
                        else -> style.shoulderBottom
                    }
                    val bRadius = if (btn.radius > 0f) btn.radius else rects.btnRadius
                    ConcaveCircleButton(
                        label = btn.label,
                        center = btn.center,
                        radius = bRadius,
                        topColor = topC,
                        bottomColor = botC,
                        borderGlow = style.glow,
                        textColor = style.labelColor,
                        keyBit = btn.keyBit,
                        touchMaskProvider = touchMaskProvider,
                        fontSizeSp = if (showSixButtons) 15f else 19f,
                    )
                }
            }

            if (profile.showSelectBtn) {
                PillButton(
                    label = "SELECT",
                    center = rects.selectCenter,
                    widthPx = rects.selectPillW,
                    heightPx = rects.selectPillH,
                    bgColor = style.pillBg,
                    borderColor = style.dpadBorder,
                    glowColor = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_SELECT,
                    touchMaskProvider = touchMaskProvider,
                )
            }
            if (profile.showStartBtn) {
                val startLabel = if (system.isComputer) "START" else "RUN"
                PillButton(
                    label = startLabel,
                    center = rects.startCenter,
                    widthPx = rects.startPillW,
                    heightPx = rects.startPillH,
                    bgColor = style.pillBg,
                    borderColor = style.dpadBorder,
                    glowColor = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_RUN,
                    touchMaskProvider = touchMaskProvider,
                )
            }

            if (showTurboSwitches) {
                TurboSwitchPillButton(
                    label = "T-II",
                    center = rects.turboIICenter,
                    widthPx = rects.turboIIPillW,
                    heightPx = rects.turboIIPillH,
                    bgColor = style.shoulderBottom,
                    borderColor = style.dpadBorder,
                    glowColor = style.glow,
                    textColor = style.labelColor,
                    active = turboIIActive,
                )
                TurboSwitchPillButton(
                    label = "T-I",
                    center = rects.turboICenter,
                    widthPx = rects.turboIPillW,
                    heightPx = rects.turboIPillH,
                    bgColor = style.shoulderBottom,
                    borderColor = style.dpadBorder,
                    glowColor = style.glow,
                    textColor = style.labelColor,
                    active = turboIActive,
                )
            }
            }
            }
        }

        // Separately positionable quick action buttons
        // Unified Collapsible Top Hotkey Drawer (hidden by default like STORM SATURN, wrapped into 2 rows)
        quickBounds.clear()
        quickCallbacks.clear()
        var hotkeysExpanded by remember { mutableStateOf(false) }
        val showAnyQuick = profile.showQuickStrip
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 6.dp, start = 12.dp, end = 12.dp)
                .alpha(alpha.coerceIn(0.45f, 1.0f)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (profile.showMenuBtn || !showAnyQuick) {
                    StormDrawerIconButton(
                        icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["MENU"]) ?: Icons.Filled.Menu,
                        accent = Color.White,
                        borderGlow = style.glow,
                        active = false,
                        sizeDp = 38.dp,
                        onClick = {
                            triggerHapticTick(vibrator, profile.hapticsEnabled)
                            onOpenMenu()
                        },
                    )
                }
                if (showAnyQuick) {
                    StormDrawerIconButton(
                        icon = if (hotkeysExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        accent = if (hotkeysExpanded) style.glow else Color(0xFFCBD5E1),
                        borderGlow = style.glow,
                        active = hotkeysExpanded,
                        sizeDp = 38.dp,
                        onClick = {
                            triggerHapticTick(vibrator, profile.hapticsEnabled)
                            hotkeysExpanded = !hotkeysExpanded
                        },
                    )
                }
            }
            if (showAnyQuick && hotkeysExpanded) {
                Spacer(Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xD80A0E18))
                        .border(1.2.dp, style.glow.copy(alpha = 0.50f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (profile.showRewindBtn) {
                            StormDrawerIconButton(
                                icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["REWIND"]) ?: Icons.Filled.History,
                                accent = Color(0xFF94A3B8),
                                borderGlow = style.glow,
                                active = false,
                                onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onRewindTap() },
                            )
                        }
                        if (profile.showFastForwardBtn) {
                            StormDrawerIconButton(
                                icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["FAST_FORWARD"]) ?: Icons.Filled.FastForward,
                                accent = style.glow,
                                borderGlow = style.glow,
                                active = fastForwardActive,
                                onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onToggleFastForward() },
                            )
                        }
                        if (profile.showQuickSaveBtn) {
                            StormDrawerIconButton(
                                icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["QUICK_SAVE"]) ?: Icons.Filled.Save,
                                accent = Color(0xFF38BDF8),
                                borderGlow = style.glow,
                                active = false,
                                onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onQuickSave() },
                            )
                        }
                        if (profile.showQuickLoadBtn) {
                            StormDrawerIconButton(
                                icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["QUICK_LOAD"]) ?: Icons.Filled.Upload,
                                accent = Color(0xFFA855F7),
                                borderGlow = style.glow,
                                active = false,
                                onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onQuickLoad() },
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (profile.showScreenshotBtn) {
                            StormDrawerIconButton(
                                icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["SCREENSHOT"]) ?: Icons.Filled.CameraAlt,
                                accent = Color(0xFF00E5FF),
                                borderGlow = style.glow,
                                active = false,
                                onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onScreenshotClick() },
                            )
                        }
                        StormDrawerIconButton(
                            icon = Icons.Filled.SportsEsports,
                            accent = if (profile.useAnalogStick) style.glow else Color(0xFFE2E8F0),
                            borderGlow = style.glow,
                            active = profile.useAnalogStick,
                            onClick = {
                                triggerHapticTick(vibrator, profile.hapticsEnabled)
                                GrafxPrefs.saveOverlayProfile(system, profile.copy(useAnalogStick = !profile.useAnalogStick))
                            },
                        )
                        StormDrawerIconButton(
                            icon = Icons.Filled.SwapVert,
                            accent = if (profile.swapDpadAndStick) style.glow else Color(0xFFE2E8F0),
                            borderGlow = style.glow,
                            active = profile.swapDpadAndStick,
                            onClick = {
                                triggerHapticTick(vibrator, profile.hapticsEnabled)
                                GrafxPrefs.saveOverlayProfile(system, profile.copy(swapDpadAndStick = !profile.swapDpadAndStick))
                            },
                        )
                        if (showTranslateBtn) {
                            StormDrawerIconButton(
                                icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["TRANSLATE"]) ?: Icons.Filled.Translate,
                                accent = Color(0xFF00E5FF),
                                borderGlow = style.glow,
                                active = false,
                                onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onTranslateClick() },
                            )
                        }
                    }
                }
            }
        }

        if (showKeyboardPill) {
            val cb = {
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                onToggleKeyboard()
            }
            quickCallbacks[QuickActionId.KEYBOARD] = cb
            QuickPillToggleButton(
                label = "KBD",
                icon = Icons.Filled.Keyboard,
                center = rects.keyboardCenter,
                pillW = rects.kbdPillW,
                pillH = rects.kbdPillH,
                accent = style.glow,
                active = keyboardVisible,
                alpha = alpha,
                onBoundsChanged = { quickBounds[QuickActionId.KEYBOARD] = it },
                onClick = cb,
            )
        } else {
            quickBounds.remove(QuickActionId.KEYBOARD)
            quickCallbacks.remove(QuickActionId.KEYBOARD)
        }

        if (showMediaSwapPill) {
            val cb: () -> Unit = {
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                onSwapMedia?.invoke()
            }
            quickCallbacks[QuickActionId.SWAP_MEDIA] = cb
            QuickPillToggleButton(
                label = if (system.isComputer) "DISK" else "DISC",
                icon = Icons.Filled.Album,
                center = rects.mediaSwapCenter,
                pillW = rects.mediaPillW,
                pillH = rects.mediaPillH,
                accent = Color(0xFF38BDF8),
                active = false,
                alpha = alpha,
                onBoundsChanged = { quickBounds[QuickActionId.SWAP_MEDIA] = it },
                onClick = cb,
            )
        } else {
            quickBounds.remove(QuickActionId.SWAP_MEDIA)
            quickCallbacks.remove(QuickActionId.SWAP_MEDIA)
        }

        if (showSixBtnTogglePill) {
            val cb = {
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                onToggleSixButtons()
            }
            quickCallbacks[QuickActionId.TOGGLE_SIX_BTN] = cb
            QuickPillToggleButton(
                label = if (showSixButtons) "6B" else "2B",
                icon = Icons.Filled.SportsEsports,
                center = rects.sixBtnToggleCenter,
                pillW = rects.sixBtnPillW,
                pillH = rects.sixBtnPillH,
                accent = style.glow,
                active = showSixButtons,
                alpha = alpha,
                onBoundsChanged = { quickBounds[QuickActionId.TOGGLE_SIX_BTN] = it },
                onClick = cb,
            )
        } else {
            quickBounds.remove(QuickActionId.TOGGLE_SIX_BTN)
            quickCallbacks.remove(QuickActionId.TOGGLE_SIX_BTN)
        }

        if (showMouseTogglePill) {
            val cb = {
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                onToggleMouseMode()
            }
            quickCallbacks[QuickActionId.TOGGLE_MOUSE] = cb
            QuickPillToggleButton(
                label = "MOUSE",
                icon = Icons.Filled.Mouse,
                center = rects.mouseToggleCenter,
                pillW = rects.mousePillW,
                pillH = rects.mousePillH,
                accent = Color(0xFF22D3EE),
                active = isMouseModeActive,
                alpha = alpha,
                onBoundsChanged = { quickBounds[QuickActionId.TOGGLE_MOUSE] = it },
                onClick = cb,
            )
        } else {
            quickBounds.remove(QuickActionId.TOGGLE_MOUSE)
            quickCallbacks.remove(QuickActionId.TOGGLE_MOUSE)
        }

        if (isMouseModeActive) {
            QuickPillToggleButton(
                label = "LMB",
                icon = Icons.Filled.Mouse,
                center = rects.mouseLmbCenter,
                pillW = rects.mouseBtnW,
                pillH = rects.mouseBtnH,
                accent = Color(0xFF22C55E),
                active = mouseLmbPressed,
                alpha = alpha,
                onBoundsChanged = { quickBounds[QuickActionId.MOUSE_LMB] = it },
                onClick = {},
            )
            QuickPillToggleButton(
                label = "RMB",
                icon = Icons.Filled.Mouse,
                center = rects.mouseRmbCenter,
                pillW = rects.mouseBtnW,
                pillH = rects.mouseBtnH,
                accent = Color(0xFFF59E0B),
                active = mouseRmbPressed,
                alpha = alpha,
                onBoundsChanged = { quickBounds[QuickActionId.MOUSE_RMB] = it },
                onClick = {},
            )
        } else {
            quickBounds.remove(QuickActionId.MOUSE_LMB)
            quickBounds.remove(QuickActionId.MOUSE_RMB)
        }
    }
}


@Composable
private fun StormDrawerIconButton(
    icon: ImageVector,
    accent: Color,
    borderGlow: Color,
    active: Boolean,
    onClick: () -> Unit,
    sizeDp: androidx.compose.ui.unit.Dp = 42.dp,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(shape)
            .background(if (active) borderGlow.copy(alpha = 0.28f) else Color(0xCC111827))
            .border(
                width = if (active) 1.6.dp else 1.1.dp,
                color = if (active) borderGlow else borderGlow.copy(alpha = 0.42f),
                shape = shape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) borderGlow else accent,
            modifier = Modifier.size(20.dp),
        )
    }
}

private fun buildUnifiedCrossPath(
    cx: Float,
    cy: Float,
    armWidth: Float,
    armLen: Float,
    outerCornerRadius: Float,
    innerFilletRadius: Float,
): Path {
    val hw = armWidth * 0.5f
    val hl = armLen * 0.5f
    val maxCorner = (hl - hw) * 0.45f
    val rOut = outerCornerRadius.coerceIn(1f, minOf(hw * 0.85f, maxCorner))
    val rIn = innerFilletRadius.coerceIn(1f, (hl - hw - rOut).coerceAtLeast(1f))

    val x0 = cx - hl
    val x1 = cx - hw
    val x2 = cx + hw
    val x3 = cx + hl
    val y0 = cy - hl
    val y1 = cy - hw
    val y2 = cy + hw
    val y3 = cy + hl

    return Path().apply {
        moveTo(x1 + rOut, y0)
        lineTo(x2 - rOut, y0)
        quadraticTo(x2, y0, x2, y0 + rOut)
        lineTo(x2, y1 - rIn)
        quadraticTo(x2, y1, x2 + rIn, y1)
        lineTo(x3 - rOut, y1)
        quadraticTo(x3, y1, x3, y1 + rOut)
        lineTo(x3, y2 - rOut)
        quadraticTo(x3, y2, x3 - rOut, y2)
        lineTo(x2 + rIn, y2)
        quadraticTo(x2, y2, x2, y2 + rIn)
        lineTo(x2, y3 - rOut)
        quadraticTo(x2, y3, x2 - rOut, y3)
        lineTo(x1 + rOut, y3)
        quadraticTo(x1, y3, x1, y3 - rOut)
        lineTo(x1, y2 + rIn)
        quadraticTo(x1, y2, x1 - rIn, y2)
        lineTo(x0 + rOut, y2)
        quadraticTo(x0, y2, x0, y2 - rOut)
        lineTo(x0, y1 + rOut)
        quadraticTo(x0, y1, x0 + rOut, y1)
        lineTo(x1 - rIn, y1)
        quadraticTo(x1, y1, x1, y1 - rIn)
        lineTo(x1, y0 + rOut)
        quadraticTo(x1, y0, x1 + rOut, y0)
        close()
    }
}

@Composable
private fun Modern3DDpad(
    center: Offset,
    radius: Float,
    style: GrafxButtonStyle,
    touchMaskProvider: () -> Int,
    overrideIcon: ImageVector? = null,
) {
    val density = LocalDensity.current
    val upPressed by remember { derivedStateOf { (touchMaskProvider() and NativeCore.KEY_UP) != 0 } }
    val downPressed by remember { derivedStateOf { (touchMaskProvider() and NativeCore.KEY_DOWN) != 0 } }
    val leftPressed by remember { derivedStateOf { (touchMaskProvider() and NativeCore.KEY_LEFT) != 0 } }
    val rightPressed by remember { derivedStateOf { (touchMaskProvider() and NativeCore.KEY_RIGHT) != 0 } }

    val dpadSpring = remember { spring<Float>(stiffness = 900f, dampingRatio = 0.70f) }
    val upAnim by animateFloatAsState(if (upPressed) 1f else 0f, dpadSpring, label = "dpadUp")
    val downAnim by animateFloatAsState(if (downPressed) 1f else 0f, dpadSpring, label = "dpadDown")
    val leftAnim by animateFloatAsState(if (leftPressed) 1f else 0f, dpadSpring, label = "dpadLeft")
    val rightAnim by animateFloatAsState(if (rightPressed) 1f else 0f, dpadSpring, label = "dpadRight")

    val wellR = radius * 1.04f
    val armWidth = radius * 0.56f
    val armLen = radius * 1.78f
    val outerCornerR = armWidth * 0.22f
    val innerFilletR = armWidth * 0.16f
    val centerDimpleRadius = armWidth * 0.34f
    val crossBoxHalf = radius * 1.15f
    val crossBoxDp = with(density) { (crossBoxHalf * 2f).toDp() }
    val normalStrokePx = with(density) { 1.5.dp.toPx() }
    val pressedStrokePx = with(density) { 2.4.dp.toPx() }

    val wellBrush = remember(center, wellR, style) {
        Brush.radialGradient(
            colors = listOf(
                Color(0xBB05070D),
                style.dpadBgBottom.copy(alpha = 0.56f),
                style.dpadBgBottom.copy(alpha = 0.34f),
            ),
            center = center,
            radius = wellR,
        )
    }
    val crossBodyBrush = remember(crossBoxHalf, armLen, style) {
        Brush.verticalGradient(
            colors = listOf(style.dpadBgTop, style.dpadBgBottom),
            startY = crossBoxHalf - armLen * 0.5f,
            endY = crossBoxHalf + armLen * 0.5f,
        )
    }
    val crossPathLocal = remember(crossBoxHalf, armWidth, armLen, outerCornerR, innerFilletR) {
        buildUnifiedCrossPath(
            cx = crossBoxHalf,
            cy = crossBoxHalf,
            armWidth = armWidth,
            armLen = armLen,
            outerCornerRadius = outerCornerR,
            innerFilletRadius = innerFilletR,
        )
    }
    val baseChevronColor = remember(style) { style.labelColor.copy(alpha = 0.44f) }

    // 1. Grounded circular housing well + dynamic contact shadow shifting opposite pressed direction
    Canvas(modifier = Modifier.fillMaxSize()) {
        val tiltX = rightAnim - leftAnim
        val tiltY = downAnim - upAnim
        val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)

        drawCircle(brush = wellBrush, radius = wellR, center = center)
        drawCircle(
            color = lerp(style.dpadBorder.copy(alpha = 0.48f), style.glow.copy(alpha = 0.72f), press * 0.45f),
            radius = wellR,
            center = center,
            style = Stroke(width = 2.4f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.12f),
            radius = wellR - 2.4f,
            center = center,
            style = Stroke(width = 1.2f),
        )

        // Contact shadow shifts opposite the depressed side (tighter under pressed arm, deeper under lifted arm)
        val shadowOffset = Offset(
            x = -tiltX * 3.4f,
            y = 4.2f * (1f - 0.35f * press) - tiltY * 2.6f,
        )
        val shadowPath = buildUnifiedCrossPath(
            cx = center.x + shadowOffset.x,
            cy = center.y + shadowOffset.y,
            armWidth = armWidth,
            armLen = armLen,
            outerCornerRadius = outerCornerR,
            innerFilletRadius = innerFilletR,
        )
        drawPath(
            path = shadowPath,
            color = Color.Black.copy(alpha = 0.58f - 0.10f * press),
        )
    }

    // 2. Physical 3D rocking cross body
    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (center.x - crossBoxHalf).roundToInt(),
                    (center.y - crossBoxHalf).roundToInt(),
                )
            }
            .size(crossBoxDp)
            .graphicsLayer {
                val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)
                // Clean straight inward-depression without perspective skew distortion
                val s = 1f - 0.022f * press
                scaleX = s
                scaleY = s
                translationX = 0f
                translationY = 1.6f * press
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(crossBoxHalf, crossBoxHalf)
            val tiltX = rightAnim - leftAnim
            val tiltY = downAnim - upAnim
            val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)
            val halfArmL = armLen * 0.5f
            val armDist = armLen * 0.33f
            val chevronWidth = armWidth * 0.30f
            val chevronDepth = armWidth * 0.16f

            clipPath(crossPathLocal) {
                // Unified cross body fill
                drawPath(path = crossPathLocal, brush = crossBodyBrush)

                // Dynamic rocker tilt shading: lifted edge highlight + depressed side darkening
                if (press > 0.005f) {
                    val vecMag = hypot(tiltX, tiltY).coerceAtLeast(0.001f)
                    val nx = tiltX / vecMag
                    val ny = tiltY / vecMag
                    val span = halfArmL * 0.92f
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.16f * press),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.24f * press),
                            ),
                            start = Offset(c.x - nx * span, c.y - ny * span),
                            end = Offset(c.x + nx * span, c.y + ny * span),
                        ),
                        size = size,
                    )

                    // Smooth directional & diagonal accent glow sweeping along pressed arm(s)
                    val glowCenter = Offset(
                        c.x + tiltX * halfArmL * 0.56f,
                        c.y + tiltY * halfArmL * 0.56f,
                    )
                    val glowR = armLen * 0.58f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                style.glow.copy(alpha = 0.44f * press),
                                style.glow.copy(alpha = 0.14f * press),
                                Color.Transparent,
                            ),
                            center = glowCenter,
                            radius = glowR,
                        ),
                        radius = glowR,
                        center = glowCenter,
                    )
                }

                // Per-arm inward recess depression ("sinks into housing" without skewing the cross)
                fun drawArmDepression(anim: Float, armCenter: Offset, dirX: Float, dirY: Float) {
                    if (anim <= 0.005f) return
                    val hw = armWidth * 0.5f
                    val armTopLeft = when {
                        dirY < -0.5f -> Offset(c.x - hw, c.y - halfArmL)
                        dirY > 0.5f -> Offset(c.x - hw, c.y + hw * 0.35f)
                        dirX < -0.5f -> Offset(c.x - halfArmL, c.y - hw)
                        else -> Offset(c.x + hw * 0.35f, c.y - hw)
                    }
                    val armSize = when {
                        dirY != 0f -> Size(armWidth, halfArmL - hw * 0.35f)
                        else -> Size(halfArmL - hw * 0.35f, armWidth)
                    }
                    val outerEdge = Offset(c.x + dirX * halfArmL, c.y + dirY * halfArmL)
                    val innerPivot = Offset(c.x + dirX * hw * 0.35f, c.y + dirY * hw * 0.35f)
                    // Deep sunken cavity shadow receding from outer arm edge toward center pivot
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.52f * anim),
                                Color.Black.copy(alpha = 0.28f * anim),
                                Color.Transparent,
                            ),
                            start = outerEdge,
                            end = innerPivot,
                        ),
                        topLeft = armTopLeft,
                        size = armSize,
                    )
                    // Subtle glowing recessed cavity highlight under the pressed thumb
                    val r = armWidth * 0.78f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                style.glow.copy(alpha = 0.34f * anim),
                                style.glow.copy(alpha = 0.10f * anim),
                                Color.Transparent,
                            ),
                            center = armCenter,
                            radius = r,
                        ),
                        radius = r,
                        center = armCenter,
                    )
                    // Crisp inner recessed rim shadow along the pressed outer lip
                    val px = -dirY
                    val py = dirX
                    drawLine(
                        color = Color.Black.copy(alpha = 0.55f * anim),
                        start = Offset(outerEdge.x - dirX * 3f + px * hw * 0.78f, outerEdge.y - dirY * 3f + py * hw * 0.78f),
                        end = Offset(outerEdge.x - dirX * 3f - px * hw * 0.78f, outerEdge.y - dirY * 3f - py * hw * 0.78f),
                        strokeWidth = 3.2f,
                        cap = StrokeCap.Round,
                    )
                }
                drawArmDepression(upAnim, Offset(c.x, c.y - armDist), 0f, -1f)
                drawArmDepression(downAnim, Offset(c.x, c.y + armDist), 0f, 1f)
                drawArmDepression(leftAnim, Offset(c.x - armDist, c.y), -1f, 0f)
                drawArmDepression(rightAnim, Offset(c.x + armDist, c.y), 1f, 0f)

                // Specular rim lines along top and horizontal shoulders (brighter on lifted side)
                val topRimAlpha = (0.24f + 0.12f * downAnim - 0.10f * upAnim).coerceIn(0.08f, 0.36f)
                drawLine(
                    color = Color.White.copy(alpha = topRimAlpha),
                    start = Offset(c.x - armWidth * 0.32f, c.y - halfArmL + 2f),
                    end = Offset(c.x + armWidth * 0.32f, c.y - halfArmL + 2f),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color.White.copy(alpha = (0.18f + 0.08f * rightAnim).coerceAtMost(0.28f)),
                    start = Offset(c.x - halfArmL + armWidth * 0.16f, c.y - armWidth * 0.5f + 2f),
                    end = Offset(c.x - armWidth * 0.5f - innerFilletR, c.y - armWidth * 0.5f + 2f),
                    strokeWidth = 1.6f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color.White.copy(alpha = (0.18f + 0.08f * leftAnim).coerceAtMost(0.28f)),
                    start = Offset(c.x + armWidth * 0.5f + innerFilletR, c.y - armWidth * 0.5f + 2f),
                    end = Offset(c.x + halfArmL - armWidth * 0.16f, c.y - armWidth * 0.5f + 2f),
                    strokeWidth = 1.6f,
                    cap = StrokeCap.Round,
                )
            }

            // Unified outer cross border transitioning smoothly from dpadBorder -> glow
            val borderCol = lerp(style.dpadBorder.copy(alpha = 0.62f), style.glow, press)
            val borderW = normalStrokePx + (pressedStrokePx - normalStrokePx) * press
            drawPath(
                path = crossPathLocal,
                color = borderCol,
                style = Stroke(width = borderW, join = StrokeJoin.Round),
            )

            // Molded directional chevron ribs integrated on each arm
            fun drawMoldedChevron(anim: Float, armCenter: Offset, dirX: Float, dirY: Float) {
                val px = -dirY
                val py = dirX
                val recessedCenter = Offset(
                    armCenter.x + dirX * (1.2f * anim),
                    armCenter.y + dirY * (1.2f * anim) + 1.1f * anim,
                )
                val tip = Offset(recessedCenter.x + dirX * chevronDepth, recessedCenter.y + dirY * chevronDepth)
                val leftWing = Offset(
                    recessedCenter.x - dirX * chevronDepth * 0.55f + px * chevronWidth * 0.5f,
                    recessedCenter.y - dirY * chevronDepth * 0.55f + py * chevronWidth * 0.5f,
                )
                val rightWing = Offset(
                    recessedCenter.x - dirX * chevronDepth * 0.55f - px * chevronWidth * 0.5f,
                    recessedCenter.y - dirY * chevronDepth * 0.55f - py * chevronWidth * 0.5f,
                )
                val ribPath = Path().apply {
                    moveTo(leftWing.x, leftWing.y)
                    lineTo(tip.x, tip.y)
                    lineTo(rightWing.x, rightWing.y)
                }
                // Subtle etched groove shadow
                val shadowPath = Path().apply {
                    moveTo(leftWing.x, leftWing.y + 1.2f)
                    lineTo(tip.x, tip.y + 1.2f)
                    lineTo(rightWing.x, rightWing.y + 1.2f)
                }
                drawPath(
                    path = shadowPath,
                    color = Color.Black.copy(alpha = 0.42f * (1f - 0.35f * anim)),
                    style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawPath(
                    path = ribPath,
                    color = lerp(baseChevronColor, style.glow, anim),
                    style = Stroke(width = 2.1f + 0.7f * anim, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            drawMoldedChevron(upAnim, Offset(c.x, c.y - armDist), 0f, -1f)
            drawMoldedChevron(downAnim, Offset(c.x, c.y + armDist), 0f, 1f)
            drawMoldedChevron(leftAnim, Offset(c.x - armDist, c.y), -1f, 0f)
            drawMoldedChevron(rightAnim, Offset(c.x + armDist, c.y), 1f, 0f)

            // Sculpted concave center thumb pivot dimple with specular highlight shifting with (tiltX, tiltY)
            val dimpleFocus = Offset(
                c.x - tiltX * centerDimpleRadius * 0.22f,
                c.y + 1.5f - tiltY * centerDimpleRadius * 0.22f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.48f),
                        style.dpadBgBottom.copy(alpha = 0.76f),
                    ),
                    center = dimpleFocus,
                    radius = centerDimpleRadius,
                ),
                radius = centerDimpleRadius,
                center = c,
            )
            val specOffset = Offset(
                c.x + tiltX * centerDimpleRadius * 0.26f,
                c.y - centerDimpleRadius * 0.22f + tiltY * centerDimpleRadius * 0.26f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.20f + 0.08f * press),
                        Color.Transparent,
                    ),
                    center = specOffset,
                    radius = centerDimpleRadius * 0.75f,
                ),
                radius = centerDimpleRadius,
                center = c,
            )
            drawCircle(
                color = lerp(Color.White.copy(alpha = 0.14f), style.glow.copy(alpha = 0.36f), press * 0.5f),
                radius = centerDimpleRadius,
                center = c,
                style = Stroke(width = 1.2f),
            )
        }
    }
}

@Composable
private fun ModernAnalogStick(
    center: Offset,
    radius: Float,
    stickDxProvider: () -> Float,
    stickDyProvider: () -> Float,
    style: GrafxButtonStyle,
    touchMaskProvider: () -> Int,
    badgeText: String? = null,
    showDeflectionRing: Boolean = false,
    stickStyle: String = "classic",
    isArcadeLever: Boolean = false,
) {
    val targetDx = stickDxProvider()
    val targetDy = stickDyProvider()
    val stickSpring = remember { spring<Float>(stiffness = 680f, dampingRatio = 0.68f) }
    val animDx by animateFloatAsState(targetDx, stickSpring, label = "stickDx")
    val animDy by animateFloatAsState(targetDy, stickSpring, label = "stickDy")

    val isDeflected by remember(radius) {
        derivedStateOf {
            hypot(stickDxProvider(), stickDyProvider()) > radius * 0.06f ||
                (touchMaskProvider() and DPAD_DIRECTION_MASK) != 0
        }
    }
    val activeGlowAnim by animateFloatAsState(
        targetValue = if (isDeflected) 1f else 0f,
        animationSpec = spring(stiffness = 680f, dampingRatio = 0.72f),
        label = "stickActiveGlow",
    )

    val density = LocalDensity.current
    val socketR = radius * 0.98f
    val thumbR = radius * 0.52f

    val socketWellBrush = remember(center, socketR, style) {
        Brush.radialGradient(
            colors = listOf(
                Color(0xCC04060B),
                style.dpadBgBottom.copy(alpha = 0.66f),
                style.dpadBgBottom.copy(alpha = 0.34f),
            ),
            center = center,
            radius = socketR,
        )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val isArcadeBallTop = isArcadeLever || stickStyle == "arcade_octo"
        if (isArcadeBallTop) {
            // Authentic 8-Way Arcade Lever: metallic octagonal restrictor gate + dust washer + steel shaft + 3D glossy ball-top
            drawCircle(brush = socketWellBrush, radius = socketR, center = center)
            val octo = Path().apply {
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0 + 22.5)
                    val px = center.x + (kotlin.math.cos(a) * socketR * 0.94f).toFloat()
                    val py = center.y + (kotlin.math.sin(a) * socketR * 0.94f).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(octo, color = Color(0xCC060911))
            drawPath(
                octo,
                color = lerp(style.dpadBorder.copy(alpha = 0.75f), style.glow, 0.30f + 0.70f * activeGlowAnim),
                style = Stroke(width = 3.2f, join = StrokeJoin.Round),
            )
            // 8 directional gate notches (N, NE, E, SE, S, SW, W, NW)
            val deflDist8 = hypot(animDx, animDy)
            val deflAngle = if (deflDist8 > radius * 0.10f) {
                var deg = Math.toDegrees(kotlin.math.atan2(animDy.toDouble(), animDx.toDouble()))
                if (deg < 0.0) deg += 360.0
                deg
            } else -1.0
            for (i in 0 until 8) {
                val deg = i * 45.0
                val rad = Math.toRadians(deg)
                val cosA = kotlin.math.cos(rad).toFloat()
                val sinA = kotlin.math.sin(rad).toFloat()
                val diff = if (deflAngle >= 0.0) {
                    val d = kotlin.math.abs(deflAngle - deg)
                    minOf(d, 360.0 - d)
                } else 999.0
                val gateLit = diff < 26.0
                val notchIn = socketR * (if (i % 2 == 0) 0.74f else 0.80f)
                val notchOut = socketR * 0.92f
                drawLine(
                    color = if (gateLit) style.glow else style.dpadBorder.copy(alpha = 0.55f),
                    start = Offset(center.x + cosA * notchIn, center.y + sinA * notchIn),
                    end = Offset(center.x + cosA * notchOut, center.y + sinA * notchOut),
                    strokeWidth = if (gateLit) 3.8f else 2.2f,
                    cap = StrokeCap.Round,
                )
            }

            // Dark arcade dust-washer disc sliding subtly with lever
            val washerC = Offset(center.x + animDx * 0.24f, center.y + animDy * 0.24f)
            val washerR = socketR * 0.42f
            drawCircle(color = Color(0xE00A0D16), radius = washerR, center = washerC)
            drawCircle(color = Color.White.copy(alpha = 0.14f), radius = washerR, center = washerC, style = Stroke(width = 1.6f))
            drawCircle(color = Color(0xFF030508), radius = washerR * 0.42f, center = washerC)

            // Brushed chrome steel lever shaft from center pivot to tilted ball-top
            val ballCenter = Offset(center.x + animDx * 1.08f, center.y + animDy * 1.08f)
            val ballR = radius * 0.46f
            drawLine(
                color = Color.Black.copy(alpha = 0.55f),
                start = Offset(washerC.x + 2f, washerC.y + 4f),
                end = Offset(ballCenter.x + 2f, ballCenter.y + 5f),
                strokeWidth = radius * 0.20f,
                cap = StrokeCap.Round,
            )
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF475569), Color(0xFFE2E8F0), Color(0xFF64748B)),
                    start = washerC,
                    end = ballCenter,
                ),
                start = washerC,
                end = ballCenter,
                strokeWidth = radius * 0.17f,
                cap = StrokeCap.Round,
            )

            // Drop shadow under glossy arcade ball-top
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                    center = Offset(ballCenter.x + animDx * 0.15f + 2f, ballCenter.y + 6f + animDy * 0.15f),
                    radius = ballR * 1.25f,
                ),
                radius = ballR * 1.25f,
                center = Offset(ballCenter.x + animDx * 0.15f + 2f, ballCenter.y + 6f + animDy * 0.15f),
            )
            // Active neon aura behind ball-top
            if (activeGlowAnim > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(style.glow.copy(alpha = 0.52f * activeGlowAnim), Color.Transparent),
                        center = ballCenter,
                        radius = ballR * 1.32f,
                    ),
                    radius = ballR * 1.32f,
                    center = ballCenter,
                )
            }
            // Glossy 3D spherical arcade ball-top
            val ballHighlight = Offset(ballCenter.x - ballR * 0.30f, ballCenter.y - ballR * 0.32f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        lerp(style.btnATop, Color.White, 0.35f),
                        style.btnATop,
                        style.btnABottom,
                        Color(0xFF0A0D16),
                    ),
                    center = ballHighlight,
                    radius = ballR * 1.55f,
                ),
                radius = ballR,
                center = ballCenter,
            )
            // Crisp glass specular reflection dot on top-left of arcade ball
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.72f), Color.Transparent),
                    center = ballHighlight,
                    radius = ballR * 0.42f,
                ),
                radius = ballR * 0.42f,
                center = ballHighlight,
            )
            drawCircle(
                color = lerp(style.dpadBorder.copy(alpha = 0.75f), style.glow, activeGlowAnim),
                radius = ballR,
                center = ballCenter,
                style = Stroke(width = 2.0f + 1.2f * activeGlowAnim),
            )
            return@Canvas
        }
        // 1. Socket ring (supports classic, neon_ring, arcade_octo, tactile_concave, minimal_dot)
        val isMinimalStick = stickStyle == "minimal_dot"
        val isNeonStick = stickStyle == "neon_ring"
        val isOctoStick = stickStyle == "arcade_octo"
        if (!isMinimalStick) {
            drawCircle(brush = socketWellBrush, radius = socketR, center = center)
        }
        if (isOctoStick) {
            val octo = Path().apply {
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0 + 22.5)
                    val px = center.x + (kotlin.math.cos(a) * socketR).toFloat()
                    val py = center.y + (kotlin.math.sin(a) * socketR).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(octo, color = lerp(style.dpadBorder, style.glow, 0.35f + 0.65f * activeGlowAnim), style = Stroke(width = 3.2f))
        } else if (isNeonStick) {
            drawCircle(
                color = style.glow.copy(alpha = 0.72f + 0.28f * activeGlowAnim),
                radius = socketR,
                center = center,
                style = Stroke(width = 3.6f),
            )
        }
        drawCircle(
            color = lerp(style.dpadBorder.copy(alpha = 0.52f), style.glow.copy(alpha = 0.85f), activeGlowAnim * 0.55f),
            radius = socketR,
            center = center,
            style = Stroke(width = 2.4f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.10f),
            radius = socketR - 3f,
            center = center,
            style = Stroke(width = 1.1f),
        )

        val tickInner = socketR * 0.82f
        val tickOuter = socketR * 0.94f
        val tickColor = style.dpadBorder.copy(alpha = 0.68f)
        // North, South, East, West ticks
        drawLine(tickColor, Offset(center.x, center.y - tickInner), Offset(center.x, center.y - tickOuter), strokeWidth = 2.4f, cap = StrokeCap.Round)
        drawLine(tickColor, Offset(center.x, center.y + tickInner), Offset(center.x, center.y + tickOuter), strokeWidth = 2.4f, cap = StrokeCap.Round)
        drawLine(tickColor, Offset(center.x - tickInner, center.y), Offset(center.x - tickOuter, center.y), strokeWidth = 2.4f, cap = StrokeCap.Round)
        drawLine(tickColor, Offset(center.x + tickInner, center.y), Offset(center.x + tickOuter, center.y), strokeWidth = 2.4f, cap = StrokeCap.Round)

        // 2. Active directional radial rim glow + live deflection vector arc ring
        val deflDist = hypot(animDx, animDy)
        if (activeGlowAnim > 0.02f && deflDist > 1f) {
            val nx = animDx / deflDist
            val ny = animDy / deflDist
            val rimGlowCenter = Offset(center.x + nx * socketR * 0.88f, center.y + ny * socketR * 0.88f)
            val rimGlowR = socketR * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(style.glow.copy(alpha = 0.42f * activeGlowAnim), Color.Transparent),
                    center = rimGlowCenter,
                    radius = rimGlowR,
                ),
                radius = rimGlowR,
                center = rimGlowCenter,
            )
            if (showDeflectionRing) {
                val angleDeg = Math.toDegrees(atan2(animDy.toDouble(), animDx.toDouble())).toFloat()
                val ringR = socketR + 3.5f
                drawArc(
                    color = style.glow.copy(alpha = 0.88f * activeGlowAnim),
                    startAngle = angleDeg - 38f,
                    sweepAngle = 76f,
                    useCenter = false,
                    topLeft = Offset(center.x - ringR, center.y - ringR),
                    size = Size(ringR * 2f, ringR * 2f),
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round),
                )
            }
        }

        // 3. 3D Thumb Cap at (c.x + animDx, c.y + animDy)
        val thumbCenter = Offset(center.x + animDx, center.y + animDy)

        // Dynamic offset drop shadow
        val shadowCenter = Offset(thumbCenter.x + animDx * 0.14f, thumbCenter.y + 5f + animDy * 0.14f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                center = shadowCenter,
                radius = thumbR * 1.15f,
            ),
            radius = thumbR * 1.15f,
            center = shadowCenter,
        )

        // Expanding active aura ring
        if (activeGlowAnim > 0.01f) {
            val auraR = thumbR * (1.08f + 0.12f * activeGlowAnim)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(style.glow.copy(alpha = 0.40f * activeGlowAnim), Color.Transparent),
                    center = thumbCenter,
                    radius = auraR,
                ),
                radius = auraR,
                center = thumbCenter,
            )
        }

        // 3D vertical dome gradient + glossy top bevel rim
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(style.dpadBgTop, style.dpadBgBottom),
                startY = thumbCenter.y - thumbR,
                endY = thumbCenter.y + thumbR,
            ),
            radius = thumbR,
            center = thumbCenter,
        )
        drawCircle(
            color = lerp(style.dpadBorder.copy(alpha = 0.72f), style.glow, activeGlowAnim),
            radius = thumbR,
            center = thumbCenter,
            style = Stroke(width = 2.0f + 1.0f * activeGlowAnim),
        )
        // Glossy top bevel highlight
        drawArc(
            color = Color.White.copy(alpha = 0.30f),
            startAngle = 210f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(thumbCenter.x - thumbR + 2f, thumbCenter.y - thumbR + 2f),
            size = Size((thumbR - 2f) * 2f, (thumbR - 2f) * 2f),
            style = Stroke(width = 2.2f, cap = StrokeCap.Round),
        )

        // Inner concave thumb dish + inner rim highlight
        val dishR = thumbR * 0.66f
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(style.dpadBgBottom, style.dpadBgTop.copy(alpha = 0.92f)),
                startY = thumbCenter.y - dishR,
                endY = thumbCenter.y + dishR,
            ),
            radius = dishR,
            center = thumbCenter,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.14f),
            radius = dishR,
            center = thumbCenter,
            style = Stroke(width = 1.2f),
        )

        // Central grip ring
        val gripR = thumbR * 0.24f
        drawCircle(
            color = lerp(style.dpadBorder.copy(alpha = 0.45f), style.glow.copy(alpha = 0.90f), activeGlowAnim),
            radius = gripR,
            center = thumbCenter,
            style = Stroke(width = 1.8f),
        )
    }

    if (!badgeText.isNullOrBlank()) {
        val badgeSizePx = with(density) { 18.dp.toPx() }
        val badgeOffsetX = (center.x + socketR * 0.68f - badgeSizePx * 0.5f).roundToInt()
        val badgeOffsetY = (center.y - socketR * 0.88f - badgeSizePx * 0.5f).roundToInt()
        Box(
            modifier = Modifier
                .offset { IntOffset(badgeOffsetX, badgeOffsetY) }
                .size(18.dp)
                .clip(CircleShape)
                .background(Color(0xDD0A0F1C))
                .border(1.dp, if (isDeflected) style.glow else style.dpadBorder.copy(alpha = 0.8f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = badgeText,
                color = if (isDeflected) style.glow else style.labelColor,
                fontFamily = WatermelonMono,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun QuickPillToggleButton(
    label: String,
    icon: ImageVector,
    center: Offset,
    pillW: Float,
    pillH: Float,
    accent: Color,
    active: Boolean,
    alpha: Float,
    onBoundsChanged: (Rect) -> Unit,
    hotkeyStyle: String = "circle",
    onClick: () -> Unit,
) {
    val density = LocalDensity.current
    val wDp = with(density) { pillW.toDp() }
    val hDp = with(density) { pillH.toDp() }
    val iconDp = with(density) { (pillH * 0.46f).toDp() }
    val hPadDp = if (pillW < 155f) 4.dp else 6.dp
    val fontSizeSp = if (pillW < 155f) 9.5.sp else 10.sp
    val shape = RoundedCornerShape(50)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressAnim by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = spring(stiffness = 900f, dampingRatio = 0.68f),
        label = "quickPill_$label",
    )
    val bgBrush = remember(active, accent) {
        Brush.verticalGradient(
            if (active) {
                listOf(accent.copy(alpha = 0.42f), Color(0xDD0A0E1A))
            } else {
                listOf(Color(0xCC161C2E), Color(0xCC090C14))
            },
        )
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .offset { IntOffset((center.x - pillW * 0.5f).roundToInt(), (center.y - pillH * 0.5f).roundToInt()) }
            .size(wDp, hDp)
            .onGloballyPositioned { coords -> onBoundsChanged(coords.boundsInParent()) }
            .graphicsLayer {
                val s = 1f - 0.10f * pressAnim
                scaleX = s
                scaleY = s
            }
            .alpha(if (active) 1f else alpha.coerceIn(0.45f, 0.96f))
            .shadow(if (active) 8.dp else 3.dp, shape, spotColor = accent)
            .clip(shape)
            .background(bgBrush)
            .border(
                width = if (active || isPressed) 1.6.dp else 1.1.dp,
                color = if (active || isPressed) accent else accent.copy(alpha = 0.55f),
                shape = shape,
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = hPadDp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active || isPressed) accent else Color.White,
            modifier = Modifier.size(iconDp),
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = label,
            color = if (active || isPressed) accent else Color.White,
            fontFamily = WatermelonMono,
            fontSize = fontSizeSp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun FloatingQuickActionButton(
    icon: ImageVector? = null,
    iconPainter: Painter? = null,
    center: Offset,
    radiusPx: Float,
    accent: Color,
    borderGlow: Color,
    active: Boolean,
    alpha: Float,
    onBoundsChanged: (Rect) -> Unit,
    hotkeyStyle: String = "circle",
    onClick: () -> Unit,
) {
    val density = LocalDensity.current
    val diameterDp = with(density) { (radiusPx * 2f).toDp() }
    val iconDp = with(density) { (radiusPx * 1.05f).toDp() }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressAnim by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = spring(stiffness = 900f, dampingRatio = 0.68f),
        label = "quickBtnPress",
    )
    val bgBrush = remember(active, accent) {
        Brush.verticalGradient(
            if (active) {
                listOf(accent.copy(alpha = 0.42f), Color(0xDD0A0E1A))
            } else {
                listOf(Color(0xCC161C2E), Color(0xCC090C14))
            },
        )
    }
    val hkShape = remember(hotkeyStyle) { OverlayCustomizationKit.resolveHotkeyShape(hotkeyStyle) }
    val isMinimalHk = hotkeyStyle == "minimal"
    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - radiusPx).roundToInt(), (center.y - radiusPx).roundToInt()) }
            .size(diameterDp)
            .onGloballyPositioned { coords -> onBoundsChanged(coords.boundsInParent()) }
            .graphicsLayer {
                val s = 1f - 0.13f * pressAnim
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                if (pressAnim > 0.01f) {
                    val ringR = radiusPx * (1.05f + 0.28f * pressAnim)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.42f * pressAnim), Color.Transparent),
                            center = Offset(radiusPx, radiusPx),
                            radius = ringR,
                        ),
                        radius = ringR,
                    )
                }
            }
            .alpha(if (active) 1f else alpha.coerceIn(0.45f, 0.96f))
            .shadow(if (isMinimalHk) 0.dp else if (active) 10.dp else 4.dp, hkShape, spotColor = if (active) accent else borderGlow)
            .clip(hkShape)
            .background(if (isMinimalHk && !active) Color(0x550A0E1A) else Color.Transparent)
            .then(if (isMinimalHk && !active) Modifier else Modifier.background(bgBrush))
            .border(
                width = if (active || isPressed) 1.8.dp else 1.1.dp,
                color = if (active || isPressed) accent else borderGlow.copy(alpha = 0.55f),
                shape = hkShape,
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (iconPainter != null) {
            Icon(
                painter = iconPainter,
                contentDescription = null,
                tint = if (active || isPressed) accent else Color.White,
                modifier = Modifier.size(iconDp),
            )
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active || isPressed) accent else Color.White,
                modifier = Modifier.size(iconDp),
            )
        }
    }
}

@Composable
private fun ConcaveCircleButton(
    label: String,
    center: Offset,
    radius: Float,
    topColor: Color,
    bottomColor: Color,
    borderGlow: Color,
    textColor: Color,
    keyBit: Int,
    touchMaskProvider: () -> Int,
    fontSizeSp: Float = 18f,
    overrideIcon: ImageVector? = null,
) {
    val density = LocalDensity.current
    val diameterDp = with(density) { (radius * 2f).toDp() }
    val pressed by remember(keyBit) { derivedStateOf { (touchMaskProvider() and keyBit) != 0 } }
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = 900f, dampingRatio = 0.70f),
        label = "circlePress_$label",
    )
    val normalStrokePx = with(density) { 1.6.dp.toPx() }
    val pressedStrokePx = with(density) { 2.7.dp.toPx() }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - radius).roundToInt(), (center.y - radius).roundToInt()) }
            .size(diameterDp)
            .graphicsLayer {
                val s = 1f - 0.11f * pressAnim
                scaleX = s
                scaleY = s
                translationY = 3.5f * pressAnim
            }
            .drawBehind {
                val glowR = radius * (1.16f + 0.16f * pressAnim)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(borderGlow.copy(alpha = 0.22f + 0.34f * pressAnim), Color.Transparent),
                        center = Offset(radius, radius),
                        radius = glowR,
                    ),
                    radius = glowR,
                )
                val gradTop = lerp(topColor, bottomColor, pressAnim * 0.72f)
                val gradBottom = lerp(bottomColor, topColor, pressAnim * 0.50f)
                drawCircle(
                    brush = Brush.verticalGradient(listOf(gradTop, gradBottom), startY = 0f, endY = radius * 2f),
                    radius = radius,
                )
                // Glossy top-crescent highlight
                drawArc(
                    color = Color.White.copy(alpha = 0.28f * (1f - 0.45f * pressAnim)),
                    startAngle = 210f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(3f, 3f),
                    size = Size((radius - 3f) * 2f, (radius - 3f) * 2f),
                    style = Stroke(width = 2.4f, cap = StrokeCap.Round),
                )
                val borderCol = lerp(borderGlow.copy(alpha = 0.72f), borderGlow, pressAnim)
                val strokeW = normalStrokePx + (pressedStrokePx - normalStrokePx) * pressAnim
                drawCircle(
                    color = borderCol,
                    radius = radius - 1f,
                    style = Stroke(width = strokeW),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        if (overrideIcon != null) {
            Icon(
                imageVector = overrideIcon,
                contentDescription = label,
                tint = textColor,
                modifier = Modifier.size(with(density) { (radius * 0.92f).toDp() }),
            )
        } else Text(
            text = label,
            color = textColor,
            fontFamily = SpaceGrotesk,
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun PillButton(
    label: String,
    center: Offset,
    widthPx: Float,
    heightPx: Float,
    bgColor: Color,
    borderColor: Color,
    glowColor: Color,
    textColor: Color,
    keyBit: Int,
    touchMaskProvider: () -> Int,
    overrideIcon: ImageVector? = null,
) {
    val density = LocalDensity.current
    val wDp = with(density) { widthPx.toDp() }
    val hDp = with(density) { heightPx.toDp() }
    val pressed by remember(keyBit) { derivedStateOf { (touchMaskProvider() and keyBit) != 0 } }
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = 900f, dampingRatio = 0.70f),
        label = "pillPress_$label",
    )
    val corner = remember(heightPx) { CornerRadius(heightPx / 2f, heightPx / 2f) }
    val normalStroke = with(density) { 1.2.dp.toPx() }
    val pressedStroke = with(density) { 2.0.dp.toPx() }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - widthPx / 2f).roundToInt(), (center.y - heightPx / 2f).roundToInt()) }
            .size(wDp, hDp)
            .rotate(-10f)
            .graphicsLayer {
                val s = 1f - 0.10f * pressAnim
                scaleX = s
                scaleY = s
                translationY = 2.5f * pressAnim
            }
            .drawBehind {
                if (pressAnim > 0.01f) {
                    val glowR = widthPx * 0.62f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowColor.copy(alpha = 0.34f * pressAnim), Color.Transparent),
                            center = Offset(widthPx * 0.5f, heightPx * 0.5f),
                            radius = glowR,
                        ),
                        radius = glowR,
                    )
                }
                val fillCol = lerp(bgColor, glowColor.copy(alpha = 0.55f), pressAnim)
                val strokeCol = lerp(borderColor.copy(alpha = 0.85f), glowColor, pressAnim)
                drawRoundRect(color = fillCol, cornerRadius = corner)
                drawRoundRect(
                    color = strokeCol,
                    cornerRadius = corner,
                    style = Stroke(width = normalStroke + (pressedStroke - normalStroke) * pressAnim),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        if (overrideIcon != null) {
            Icon(
                imageVector = overrideIcon,
                contentDescription = label,
                tint = textColor,
                modifier = Modifier.size(with(density) { (minOf(widthPx, heightPx) * 0.65f).toDp() }),
            )
        } else Text(
            text = label,
            color = textColor,
            fontFamily = WatermelonMono,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TurboSwitchPillButton(
    label: String,
    center: Offset,
    widthPx: Float,
    heightPx: Float,
    bgColor: Color,
    borderColor: Color,
    glowColor: Color,
    textColor: Color,
    active: Boolean,
) {
    val density = LocalDensity.current
    val wDp = with(density) { widthPx.toDp() }
    val hDp = with(density) { heightPx.toDp() }
    val corner = remember(heightPx) { CornerRadius(heightPx / 2f, heightPx / 2f) }
    val normalStroke = with(density) { 1.2.dp.toPx() }
    val activeStroke = with(density) { 2.0.dp.toPx() }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .offset { IntOffset((center.x - widthPx / 2f).roundToInt(), (center.y - heightPx / 2f).roundToInt()) }
            .size(wDp, hDp)
            .drawBehind {
                if (active) {
                    val glowR = widthPx * 0.60f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowColor.copy(alpha = 0.42f), Color.Transparent),
                            center = Offset(widthPx * 0.5f, heightPx * 0.5f),
                            radius = glowR,
                        ),
                        radius = glowR,
                    )
                }
                val fillCol = if (active) glowColor.copy(alpha = 0.45f) else bgColor
                val strokeCol = if (active) glowColor else borderColor.copy(alpha = 0.80f)
                drawRoundRect(color = fillCol, cornerRadius = corner)
                drawRoundRect(
                    color = strokeCol,
                    cornerRadius = corner,
                    style = Stroke(width = if (active) activeStroke else normalStroke),
                )
            }
            .padding(horizontal = 6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (active) glowColor else Color.White.copy(alpha = 0.28f)),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            color = if (active) Color.White else textColor,
            fontFamily = WatermelonMono,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            maxLines = 1,
        )
    }
}
