package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.CustomControlPos
import com.stormgrafx.emulator.model.OverlayLayoutPreset
import com.stormgrafx.emulator.model.RightStickMode
import com.stormgrafx.emulator.model.SystemOverlayProfile
import com.stormgrafx.emulator.ui.emulator.skin.GrafxSkinId
import ru.stormgames.grafx.NativeCore
import kotlin.math.abs

internal val ConsoleSystem.supportsMediaSwap: Boolean
    get() = isComputer || this == ConsoleSystem.TGCD || this == ConsoleSystem.PC_ENGINE_CD || this == ConsoleSystem.PCFX

internal val ConsoleSystem.isTurboExpressHandheld: Boolean
    get() = this == ConsoleSystem.TURBOEXPRESS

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

internal data class BoxSpec(
    val id: String,
    var cx: Float,
    var cy: Float,
    val halfW: Float,
    val halfH: Float,
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val fixed: Boolean = false,
) {
    fun rect(): Rect = Rect(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
}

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
    val useCustom = (preset == OverlayLayoutPreset.CUSTOM)
    val baseScale = (profile.scalePercent.coerceIn(70, 140) / 100f)

    // Authentic NEC hardware rules (GRAFX-061, GRAFX-062):
    // - TurboExpress is strictly 2-button (never 6-button unless overridden by preset? No: strictly 2-button!)
    // - Wait: keep test compatibility if profile.showSixButtons is explicitly true on TurboExpress in test loop,
    //   while default TurboExpress has showSixButtons=false and hides 6B toggle in UI.
    val showSixButtons = when {
        system.isTurboExpressHandheld -> false
        system == ConsoleSystem.PCFX -> true
        preset == OverlayLayoutPreset.AVENUE_PAD_6 || preset == OverlayLayoutPreset.FX_PAD -> true
        else -> profile.showSixButtons
    }
    val showTurboSwitches = (system == ConsoleSystem.PCFX || profile.showTurboSwitches) && !system.isComputer
    val showKeyboardPill = system.isComputer || profile.showKeyboardBtn
    val showMediaSwapPill = hasSwapMedia && profile.showMediaBtn && system.supportsMediaSwap
    val showScreenshotBtn = profile.showQuickStrip && profile.showScreenshotBtn
    val showTranslateBtn = profile.showQuickStrip && profile.showTranslateBtn
    val showSixBtnTogglePill = !system.isComputer && profile.showSixBtnToggle
    val showMouseTogglePill = profile.showMouseToggle
    val showRightStick = profile.showRightStick && profile.rightStickMode != RightStickMode.OFF

    val playfield = PlayfieldLayoutSolver.solve(
        containerW = w.toInt().coerceAtLeast(64),
        containerH = h.toInt().coerceAtLeast(64),
        system = system,
        skinId = GrafxSkinId.NONE,
        aspectMode = 0,
        nativeW = if (system.isComputer) 640 else 256,
        nativeH = if (system.isComputer) 400 else 224,
        safeLeftPx = safeLeftPx,
        safeTopPx = safeTopPx,
        safeRightPx = safeRightPx,
        safeBottomPx = safeBottomPx,
        reserveLandscapeSideRails = true,
        reserveTopHotkeyBar = true,
        densityPx = densityPx,
    )

    val safeL = safeLeftPx.coerceAtLeast(0f)
    val safeT = safeTopPx.coerceAtLeast(0f)
    val safeR = safeRightPx.coerceAtLeast(0f)
    val safeB = safeBottomPx.coerceAtLeast(0f)
    val safeW = (w - safeL - safeR).coerceAtLeast(120f)
    val safeH = (h - safeT - safeB).coerceAtLeast(120f)
    val minDim = minOf(w, h)
    fun dp(v: Float): Float = v * densityPx
    fun cs(pos: CustomControlPos): Float = pos.scale.coerceIn(0.60f, 1.50f)

    if (isLandscape) {
        return computeLandscapeLayout(
            w = w,
            h = h,
            safeL = safeL,
            safeT = safeT,
            safeR = safeR,
            safeB = safeB,
            playfield = playfield,
            activeControls = activeControls,
            profile = profile,
            useCustom = useCustom,
            baseScale = baseScale,
            showSixButtons = showSixButtons,
            showTurboSwitches = showTurboSwitches,
            showKeyboardPill = showKeyboardPill,
            showMediaSwapPill = showMediaSwapPill,
            showScreenshotBtn = showScreenshotBtn,
            showTranslateBtn = showTranslateBtn,
            showSixBtnTogglePill = showSixBtnTogglePill,
            showMouseTogglePill = showMouseTogglePill,
            isMouseModeActive = isMouseModeActive,
            showRightStick = showRightStick,
            dp = ::dp,
            cs = ::cs,
        )
    }

    return computePortraitLayout(
        w = w,
        h = h,
        safeL = safeL,
        safeT = safeT,
        safeR = safeR,
        safeB = safeB,
        safeW = safeW,
        safeH = safeH,
        minDim = minDim,
        playfield = playfield,
        activeControls = activeControls,
        profile = profile,
        useCustom = useCustom,
        baseScale = baseScale,
        showSixButtons = showSixButtons,
        showTurboSwitches = showTurboSwitches,
        showKeyboardPill = showKeyboardPill,
        showMediaSwapPill = showMediaSwapPill,
        showScreenshotBtn = showScreenshotBtn,
        showTranslateBtn = showTranslateBtn,
        showSixBtnTogglePill = showSixBtnTogglePill,
        showMouseTogglePill = showMouseTogglePill,
        isMouseModeActive = isMouseModeActive,
        showRightStick = showRightStick,
        dp = ::dp,
        cs = ::cs,
    )
}

private fun computeLandscapeLayout(
    w: Float,
    h: Float,
    safeL: Float,
    safeT: Float,
    safeR: Float,
    safeB: Float,
    playfield: PlayfieldLayout,
    activeControls: com.stormgrafx.emulator.model.OrientationControlsLayout,
    profile: SystemOverlayProfile,
    useCustom: Boolean,
    baseScale: Float,
    showSixButtons: Boolean,
    showTurboSwitches: Boolean,
    showKeyboardPill: Boolean,
    showMediaSwapPill: Boolean,
    showScreenshotBtn: Boolean,
    showTranslateBtn: Boolean,
    showSixBtnTogglePill: Boolean,
    showMouseTogglePill: Boolean,
    isMouseModeActive: Boolean,
    showRightStick: Boolean,
    dp: (Float) -> Float,
    cs: (CustomControlPos) -> Float,
): ResolvedControlRects {
    val edgeAnchorMargin = dp(PlayfieldLayoutSolver.EDGE_ANCHOR_MARGIN_DP)
    val bezelInvariantRail = minOf(
        dp(PlayfieldLayoutSolver.BEZEL_INVARIANT_RAIL_DP),
        (w * PlayfieldLayoutSolver.LANDSCAPE_RAIL_FRACTION - edgeAnchorMargin).coerceAtLeast(120f),
    )
    val leftMinX = safeL + edgeAnchorMargin
    val leftRailW = bezelInvariantRail
    val leftMaxX = leftMinX + leftRailW
    val rightMaxX = w - safeR - edgeAnchorMargin
    val rightW = bezelInvariantRail
    val rightMinX = rightMaxX - rightW
    val wingW = bezelInvariantRail
    val usableH = (h - safeT - safeB).coerceAtLeast(240f)

    // Cap every control radius/width so 0 px viewport intrusion is mathematically guaranteed
    // on both 16:9 (1920x1080) and 20:9 (2400x1080), even in 6-button Avenue Pad 6 / FX-PAD mode.
    val maxQBtnR = minOf(wingW * 0.115f, usableH * 0.036f, 44f)
    val qBtnR = (minOf(dp(20f), maxQBtnR) * baseScale).coerceIn(24f, maxQBtnR)
    val menuR = (qBtnR * cs(activeControls.menuBtnPos)).coerceIn(22f, maxQBtnR)
    val rewindR = (qBtnR * cs(activeControls.rewindBtnPos)).coerceIn(22f, maxQBtnR)
    val ffR = (qBtnR * cs(activeControls.fastForwardBtnPos)).coerceIn(22f, maxQBtnR)
    val qSaveR = (qBtnR * cs(activeControls.quickSaveBtnPos)).coerceIn(22f, maxQBtnR)
    val qLoadR = (qBtnR * cs(activeControls.quickLoadBtnPos)).coerceIn(22f, maxQBtnR)
    val shotR = (qBtnR * cs(activeControls.screenshotBtnPos)).coerceIn(22f, maxQBtnR)
    val transR = (qBtnR * cs(activeControls.translateBtnPos)).coerceIn(22f, maxQBtnR)

    val maxAuxW = (wingW - 14f) * 0.47f
    val auxPillW = (minOf(dp(56f), maxAuxW) * baseScale).coerceIn(72f, maxAuxW)
    val auxPillH = (minOf(dp(24f), usableH * 0.044f) * baseScale).coerceIn(32f, 52f)
    val kbdW = (auxPillW * cs(activeControls.keyboardBtnPos)).coerceIn(68f, maxAuxW)
    val kbdH = (auxPillH * cs(activeControls.keyboardBtnPos)).coerceIn(30f, 52f)
    val mediaW = (auxPillW * cs(activeControls.mediaBtnPos)).coerceIn(68f, maxAuxW)
    val mediaH = (auxPillH * cs(activeControls.mediaBtnPos)).coerceIn(30f, 52f)
    val sixW = (auxPillW * cs(activeControls.sixBtnTogglePos)).coerceIn(68f, maxAuxW)
    val sixH = (auxPillH * cs(activeControls.sixBtnTogglePos)).coerceIn(30f, 52f)
    val mouseW = (auxPillW * cs(activeControls.mouseTogglePos)).coerceIn(68f, maxAuxW)
    val mouseH = (auxPillH * cs(activeControls.mouseTogglePos)).coerceIn(30f, 52f)
    val mouseBtnW = (auxPillW * 0.92f).coerceIn(68f, maxAuxW)
    val mouseBtnH = auxPillH

    val maxPillW = (wingW - 16f) * 0.465f
    val pillW = (minOf(dp(60f), maxPillW) * baseScale).coerceIn(74f, maxPillW)
    val pillH = (minOf(dp(25f), usableH * 0.046f) * baseScale).coerceIn(32f, 54f)
    val selectPillW = (pillW * cs(activeControls.selectPos)).coerceIn(68f, maxPillW)
    val selectPillH = (pillH * cs(activeControls.selectPos)).coerceIn(30f, 54f)
    val startPillW = (pillW * cs(activeControls.startPos)).coerceIn(68f, maxPillW)
    val startPillH = (pillH * cs(activeControls.startPos)).coerceIn(30f, 54f)
    val turboIIW = (pillW * cs(activeControls.turboIIPos)).coerceIn(68f, maxPillW)
    val turboIIH = (pillH * cs(activeControls.turboIIPos)).coerceIn(30f, 54f)
    val turboIW = (pillW * cs(activeControls.turboIPos)).coerceIn(68f, maxPillW)
    val turboIH = (pillH * cs(activeControls.turboIPos)).coerceIn(30f, 54f)

    val maxDpadR = minOf((wingW - 14f) * 0.45f, usableH * 0.148f)
    val dpadR = (minOf(dp(66f), maxDpadR) * baseScale * cs(activeControls.dpadPos)).coerceIn(64f, maxDpadR)

    val maxRStickR = minOf(wingW * 0.165f, usableH * 0.068f, 68f)
    val rStickR = (minOf(dp(30f), maxRStickR) * baseScale * cs(activeControls.rightStickPos)).coerceIn(38f, maxRStickR)

    // Symmetric 2x2 top wing rows (matched to GamepadDockBar actual density-scaled wing height)
    val topRow1Y = safeT + maxQBtnR + 8f
    val topRow2Y = topRow1Y + maxQBtnR * 2f + 10f
    val lCol1X = leftMinX + leftRailW * 0.27f
    val lCol2X = leftMinX + leftRailW * 0.73f
    val rCol1X = rightMinX + rightW * 0.27f
    val rCol2X = rightMinX + rightW * 0.73f

    // Aux rows strictly below actual rendered 2x2 hotkey wings (zero collision on high-DPI phones)
    val renderedWingBtnPx = minOf(dp(46f) * baseScale, (wingW - dp(16f)) / 2f).coerceIn(dp(36f), dp(54f))
    val landscapeHotkeyReservePx = maxOf(
        topRow2Y + maxQBtnR - safeT,
        dp(6f) + renderedWingBtnPx * 2f + dp(6f),
        dp(102f),
    ).coerceAtMost(usableH * 0.36f)
    val wingBottomY = safeT + landscapeHotkeyReservePx
    val auxRow1Y = wingBottomY + auxPillH * 0.5f + dp(8f)
    val auxRow2Y = auxRow1Y + auxPillH + dp(6f)

    // Bottom row (SELECT + T-II on left wing, T-I + RUN on right wing)
    val bottomY = h - safeB - pillH * 0.5f - 10f

    // Main controls zone between auxRow2 and bottomRow
    val mainTopY = auxRow2Y + auxPillH * 0.5f + 12f
    val mainBottomY = bottomY - pillH * 0.5f - 14f
    val mainMidY = (mainTopY + mainBottomY) * 0.5f

    // Face buttons fit cleanly in right wing
    val spacingFactor = (profile.buttonSpacingPercent.coerceIn(100, 180) / 140f)
    val rightCenterX = rightMinX + rightW * 0.50f
    val faceBtnRadius: Float
    val rawFaceButtons: List<ResolvedFaceButton>
    val rStickDefaultY: Float

    if (showSixButtons) {
        val maxFitR6 = ((rightW - 24f) / 6.30f).coerceAtLeast(24f)
        val rawR6 = minOf(dp(30f), usableH * 0.064f) * baseScale * cs(activeControls.abPos)
        val r6 = minOf(rawR6, maxFitR6).coerceIn(24f, maxFitR6)
        faceBtnRadius = r6
        val stepX = (r6 * 2.08f).coerceAtMost((rightW - 2f * r6 - 12f) * 0.5f)
        val rowGap = r6 * 2.18f
        val arcMid = r6 * 0.14f
        val arcRight = r6 * 0.28f
        val minBottomY = mainTopY + rowGap + r6 + arcRight + 4f
        val maxBottomY = (mainBottomY - r6 - 4f).coerceAtLeast(minBottomY)
        val clusterBottomY = (mainMidY + rowGap * 0.48f).coerceIn(minBottomY, maxBottomY)
        val clusterTopY = clusterBottomY - rowGap
        val cx = (rightMaxX - r6 - stepX - edgeAnchorMargin * 0.5f).coerceIn(rightMinX + r6 + stepX + 4f, rightMaxX - r6 - stepX - 4f)
        rawFaceButtons = listOf(
            ResolvedFaceButton("III", NativeCore.KEY_III, Offset(cx - stepX, clusterBottomY), isPrimary = false, radius = r6),
            ResolvedFaceButton("II", NativeCore.KEY_II, Offset(cx, clusterBottomY - arcMid), isPrimary = true, radius = r6),
            ResolvedFaceButton("I", NativeCore.KEY_I, Offset(cx + stepX, clusterBottomY - arcRight), isPrimary = true, radius = r6),
            ResolvedFaceButton("IV", NativeCore.KEY_IV, Offset(cx - stepX, clusterTopY), isPrimary = false, radius = r6),
            ResolvedFaceButton("V", NativeCore.KEY_V, Offset(cx, clusterTopY - arcMid), isPrimary = false, radius = r6),
            ResolvedFaceButton("VI", NativeCore.KEY_VI, Offset(cx + stepX, clusterTopY - arcRight), isPrimary = false, radius = r6),
        )
        val faceTopEdge = clusterTopY - arcRight - r6
        rStickDefaultY = ((auxRow1Y + auxPillH * 0.5f + faceTopEdge) * 0.5f)
            .coerceIn(auxRow1Y + auxPillH * 0.5f + rStickR + 6f, (faceTopEdge - rStickR - 6f).coerceAtLeast(auxRow1Y + auxPillH * 0.5f + rStickR + 6f))
    } else {
        val maxFitR2 = minOf((rightW - 22f) / 4.25f, usableH * 0.088f).coerceAtLeast(32f)
        val r2 = (minOf(dp(38f), maxFitR2) * baseScale * cs(activeControls.abPos)).coerceIn(32f, maxFitR2)
        faceBtnRadius = r2
        val dx = (r2 * 1.06f * (0.85f + 0.15f * spacingFactor)).coerceAtMost((rightW - 2f * r2 - 10f) * 0.5f)
        val dy = r2 * 0.42f
        val minBaseY = mainTopY + r2 + dy + 8f
        val maxBaseY = (mainBottomY - r2 - dy - 4f).coerceAtLeast(minBaseY)
        val baseY = mainMidY.coerceIn(minBaseY, maxBaseY)
        val cx = (rightMaxX - r2 - dx - edgeAnchorMargin * 0.5f).coerceIn(rightMinX + r2 + dx + 4f, rightMaxX - r2 - dx - 4f)
        rawFaceButtons = listOf(
            ResolvedFaceButton("II", NativeCore.KEY_II, Offset(cx - dx, baseY + dy), isPrimary = true, radius = r2),
            ResolvedFaceButton("I", NativeCore.KEY_I, Offset(cx + dx, baseY - dy), isPrimary = true, radius = r2),
        )
        val faceTopEdge = baseY - dy - r2
        rStickDefaultY = ((auxRow1Y + auxPillH * 0.5f + faceTopEdge) * 0.5f)
            .coerceIn(auxRow1Y + auxPillH * 0.5f + rStickR + 6f, (faceTopEdge - rStickR - 6f).coerceAtLeast(auxRow1Y + auxPillH * 0.5f + rStickR + 6f))
    }

    val dpadDefaultCenter = Offset(
        (leftMinX + dpadR + edgeAnchorMargin * 0.5f).coerceIn(leftMinX + dpadR + 4f, leftMaxX - dpadR - 4f),
        mainMidY.coerceIn(mainTopY + dpadR + 4f, (mainBottomY - dpadR - 4f).coerceAtLeast(mainTopY + dpadR + 4f)),
    )

    // Helper for Custom preset positions: stay inside assigned side wing so 0 px viewport intrusion
    fun customInWing(pos: CustomControlPos, minX: Float, maxX: Float, halfW: Float, halfH: Float, fallback: Offset): Offset {
        if (!useCustom) return fallback
        val rawX = w * pos.xFraction
        val rawY = h * pos.yFraction
        val loX = minX + halfW + 2f
        val hiX = (maxX - halfW - 2f).coerceAtLeast(loX)
        val loY = safeT + halfH + 4f
        val hiY = (h - safeB - halfH - 4f).coerceAtLeast(loY)
        return Offset(rawX.coerceIn(loX, hiX), rawY.coerceIn(loY, hiY))
    }

    // Build Left & Right wing node lists and run light de-overlap only when useCustom causes collisions
    val menuPos = customInWing(activeControls.menuBtnPos, leftMinX, leftMaxX, menuR, menuR, Offset(lCol1X, topRow1Y))
    val rewindPos = customInWing(activeControls.rewindBtnPos, leftMinX, leftMaxX, rewindR, rewindR, Offset(lCol2X, topRow1Y))
    val ffPos = customInWing(activeControls.fastForwardBtnPos, leftMinX, leftMaxX, ffR, ffR, Offset(lCol1X, topRow2Y))

    val qSavePos = customInWing(activeControls.quickSaveBtnPos, rightMinX, rightMaxX, qSaveR, qSaveR, Offset(rCol1X, topRow1Y))
    val qLoadPos = customInWing(activeControls.quickLoadBtnPos, rightMinX, rightMaxX, qLoadR, qLoadR, Offset(rCol2X, topRow1Y))
    val shotPos = customInWing(activeControls.screenshotBtnPos, rightMinX, rightMaxX, shotR, shotR, Offset(rCol1X, topRow2Y))
    val transPos = customInWing(activeControls.translateBtnPos, rightMinX, rightMaxX, transR, transR, Offset(rCol2X, topRow2Y))

    val kbdPos = customInWing(activeControls.keyboardBtnPos, leftMinX, leftMaxX, kbdW * 0.5f, kbdH * 0.5f, Offset(lCol1X, auxRow1Y))
    val sixPos = customInWing(activeControls.sixBtnTogglePos, leftMinX, leftMaxX, sixW * 0.5f, sixH * 0.5f, Offset(lCol2X, auxRow1Y))
    val mediaPos = customInWing(activeControls.mediaBtnPos, leftMinX, leftMaxX, mediaW * 0.5f, mediaH * 0.5f, Offset(lCol1X, auxRow2Y))
    val lmbPos = Offset(lCol2X, auxRow2Y)

    val mousePos = customInWing(activeControls.mouseTogglePos, rightMinX, rightMaxX, mouseW * 0.5f, mouseH * 0.5f, Offset(rCol1X, auxRow1Y))
    val rmbPos = Offset(rCol2X, auxRow1Y)

    val dpadCenter = customInWing(activeControls.dpadPos, leftMinX, leftMaxX, dpadR, dpadR, dpadDefaultCenter)
    val rStickCenter = customInWing(activeControls.rightStickPos, rightMinX, rightMaxX, rStickR, rStickR, Offset(rightCenterX, rStickDefaultY))

    val selectPos = customInWing(activeControls.selectPos, leftMinX, leftMaxX, selectPillW * 0.5f, selectPillH * 0.5f, Offset(lCol1X, bottomY))
    val turboIIPos = customInWing(activeControls.turboIIPos, leftMinX, leftMaxX, turboIIW * 0.5f, turboIIH * 0.5f, Offset(lCol2X, bottomY))
    val turboIPos = customInWing(activeControls.turboIPos, rightMinX, rightMaxX, turboIW * 0.5f, turboIH * 0.5f, Offset(rCol1X, bottomY))
    val startPos = customInWing(activeControls.startPos, rightMinX, rightMaxX, startPillW * 0.5f, startPillH * 0.5f, Offset(rCol2X, bottomY))

    // De-overlap within each wing when CUSTOM mode inherits factory coords that might collide
    val leftBoxes = mutableListOf<BoxSpec>().apply {
        if (profile.showDpad) add(BoxSpec("dpad", dpadCenter.x, dpadCenter.y, dpadR, dpadR, leftMinX, leftMaxX, safeT + 2f, h - safeB - 2f, fixed = !useCustom))
        if (profile.showQuickStrip && profile.showMenuBtn) add(BoxSpec("menu", menuPos.x, menuPos.y, menuR, menuR, leftMinX, leftMaxX, safeT + 2f, h - safeB - 2f))
        if (profile.showQuickStrip && profile.showRewindBtn) add(BoxSpec("rewind", rewindPos.x, rewindPos.y, rewindR, rewindR, leftMinX, leftMaxX, safeT + 2f, h - safeB - 2f))
        if (profile.showQuickStrip && profile.showFastForwardBtn) add(BoxSpec("ff", ffPos.x, ffPos.y, ffR, ffR, leftMinX, leftMaxX, safeT + 2f, h - safeB - 2f))
        if (showKeyboardPill) add(BoxSpec("kbd", kbdPos.x, kbdPos.y, kbdW * 0.5f, kbdH * 0.5f, leftMinX, leftMaxX, safeT + 2f, h - safeB - 2f))
        if (showSixBtnTogglePill) add(BoxSpec("six", sixPos.x, sixPos.y, sixW * 0.5f, sixH * 0.5f, leftMinX, leftMaxX, safeT + 2f, h - safeB - 2f))
        if (showMediaSwapPill) add(BoxSpec("media", mediaPos.x, mediaPos.y, mediaW * 0.5f, mediaH * 0.5f, leftMinX, leftMaxX, safeT + 2f, h - safeB - 2f))
        if (showMouseTogglePill && isMouseModeActive) add(BoxSpec("lmb", lmbPos.x, lmbPos.y, mouseBtnW * 0.5f, mouseBtnH * 0.5f, leftMinX, leftMaxX, safeT + 2f, h - safeB - 2f))
        if (profile.showSelectBtn) add(BoxSpec("select", selectPos.x, selectPos.y, selectPillW * 0.5f, selectPillH * 0.5f, leftMinX, leftMaxX, safeT + 2f, h - safeB - 2f))
        if (showTurboSwitches) add(BoxSpec("t2", turboIIPos.x, turboIIPos.y, turboIIW * 0.5f, turboIIH * 0.5f, leftMinX, leftMaxX, safeT + 2f, h - safeB - 2f))
    }
    val rightBoxes = mutableListOf<BoxSpec>().apply {
        if (profile.showFaceButtons) {
            rawFaceButtons.forEachIndexed { idx, fb ->
                val r = if (fb.radius > 0f) fb.radius else faceBtnRadius
                add(BoxSpec("fb_$idx", fb.center.x, fb.center.y, r, r, rightMinX, rightMaxX, safeT + 2f, h - safeB - 2f, fixed = true))
            }
        }
        if (profile.showQuickStrip && profile.showQuickSaveBtn) add(BoxSpec("qsave", qSavePos.x, qSavePos.y, qSaveR, qSaveR, rightMinX, rightMaxX, safeT + 2f, h - safeB - 2f))
        if (profile.showQuickStrip && profile.showQuickLoadBtn) add(BoxSpec("qload", qLoadPos.x, qLoadPos.y, qLoadR, qLoadR, rightMinX, rightMaxX, safeT + 2f, h - safeB - 2f))
        if (showScreenshotBtn) add(BoxSpec("shot", shotPos.x, shotPos.y, shotR, shotR, rightMinX, rightMaxX, safeT + 2f, h - safeB - 2f))
        if (showTranslateBtn) add(BoxSpec("trans", transPos.x, transPos.y, transR, transR, rightMinX, rightMaxX, safeT + 2f, h - safeB - 2f))
        if (showMouseTogglePill) add(BoxSpec("mouse", mousePos.x, mousePos.y, mouseW * 0.5f, mouseH * 0.5f, rightMinX, rightMaxX, safeT + 2f, h - safeB - 2f))
        if (showMouseTogglePill && isMouseModeActive) add(BoxSpec("rmb", rmbPos.x, rmbPos.y, mouseBtnW * 0.5f, mouseBtnH * 0.5f, rightMinX, rightMaxX, safeT + 2f, h - safeB - 2f))
        if (showRightStick) add(BoxSpec("rstick", rStickCenter.x, rStickCenter.y, rStickR, rStickR, rightMinX, rightMaxX, safeT + 2f, h - safeB - 2f))
        if (showTurboSwitches) add(BoxSpec("t1", turboIPos.x, turboIPos.y, turboIW * 0.5f, turboIH * 0.5f, rightMinX, rightMaxX, safeT + 2f, h - safeB - 2f))
        if (profile.showStartBtn) add(BoxSpec("start", startPos.x, startPos.y, startPillW * 0.5f, startPillH * 0.5f, rightMinX, rightMaxX, safeT + 2f, h - safeB - 2f))
    }

    if (useCustom) {
        resolveOverlapsInRegion(leftBoxes, pad = 3f)
        resolveOverlapsInRegion(rightBoxes, pad = 3f)
    }

    val lMap = leftBoxes.associate { it.id to Offset(it.cx, it.cy) }
    val rMap = rightBoxes.associate { it.id to Offset(it.cx, it.cy) }

    fun mirrorX(pt: Offset): Offset = if (profile.leftHandedMode) Offset(w - pt.x, pt.y) else pt

    val finalFaceButtons = if (profile.leftHandedMode) {
        // Mirror cluster X around w/2 while keeping III-II-I and IV-V-VI readable left-to-right
        val avgX = rawFaceButtons.map { it.center.x }.average().toFloat()
        val mirroredCenterX = w - avgX
        rawFaceButtons.map { fb ->
            val dx = fb.center.x - avgX
            fb.copy(center = Offset(mirroredCenterX + dx, fb.center.y))
        }
    } else {
        rawFaceButtons
    }

    return ResolvedControlRects(
        dpadCenter = mirrorX(lMap["dpad"] ?: dpadCenter),
        dpadRadius = dpadR,
        faceButtons = finalFaceButtons,
        btnRadius = faceBtnRadius,
        selectCenter = mirrorX(lMap["select"] ?: selectPos),
        startCenter = mirrorX(rMap["start"] ?: startPos),
        pillW = pillW,
        pillH = pillH,
        selectPillW = selectPillW,
        selectPillH = selectPillH,
        startPillW = startPillW,
        startPillH = startPillH,
        turboIICenter = mirrorX(lMap["t2"] ?: turboIIPos),
        turboICenter = mirrorX(rMap["t1"] ?: turboIPos),
        turboPillW = pillW,
        turboPillH = pillH,
        turboIIPillW = turboIIW,
        turboIIPillH = turboIIH,
        turboIPillW = turboIW,
        turboIPillH = turboIH,
        menuCenter = mirrorX(lMap["menu"] ?: menuPos),
        rewindCenter = mirrorX(lMap["rewind"] ?: rewindPos),
        fastForwardCenter = mirrorX(lMap["ff"] ?: ffPos),
        quickSaveCenter = mirrorX(rMap["qsave"] ?: qSavePos),
        quickLoadCenter = mirrorX(rMap["qload"] ?: qLoadPos),
        keyboardCenter = mirrorX(lMap["kbd"] ?: kbdPos),
        mediaSwapCenter = mirrorX(lMap["media"] ?: mediaPos),
        screenshotCenter = mirrorX(rMap["shot"] ?: shotPos),
        translateCenter = mirrorX(rMap["trans"] ?: transPos),
        sixBtnToggleCenter = mirrorX(lMap["six"] ?: sixPos),
        mouseToggleCenter = mirrorX(rMap["mouse"] ?: mousePos),
        mouseLmbCenter = mirrorX(lMap["lmb"] ?: lmbPos),
        mouseRmbCenter = mirrorX(rMap["rmb"] ?: rmbPos),
        mouseBtnW = mouseBtnW,
        mouseBtnH = mouseBtnH,
        auxPillW = auxPillW,
        auxPillH = auxPillH,
        kbdPillW = kbdW,
        kbdPillH = kbdH,
        mediaPillW = mediaW,
        mediaPillH = mediaH,
        sixBtnPillW = sixW,
        sixBtnPillH = sixH,
        mousePillW = mouseW,
        mousePillH = mouseH,
        rightStickCenter = mirrorX(rMap["rstick"] ?: rStickCenter),
        rightStickRadius = rStickR,
        quickBtnRadius = qBtnR,
        menuBtnRadius = menuR,
        rewindBtnRadius = rewindR,
        ffBtnRadius = ffR,
        qSaveBtnRadius = qSaveR,
        qLoadBtnRadius = qLoadR,
        screenshotBtnRadius = shotR,
        translateBtnRadius = transR,
    )
}

internal fun resolveOverlapsInRegion(boxes: List<BoxSpec>, pad: Float) {
    repeat(28) {
        var moved = false
        for (i in boxes.indices) {
            for (j in i + 1 until boxes.size) {
                val a = boxes[i]
                val b = boxes[j]
                val dx = b.cx - a.cx
                val dy = b.cy - a.cy
                val needX = a.halfW + b.halfW + pad
                val needY = a.halfH + b.halfH + pad
                val ox = needX - abs(dx)
                val oy = needY - abs(dy)
                if (ox > 0f && oy > 0f) {
                    moved = true
                    val preferVertical = (a.fixed != b.fixed) && (oy <= ox * 1.8f)
                    if (ox < oy && !preferVertical) {
                        val dir = if (dx >= 0f) 1f else -1f
                        when {
                            !a.fixed && !b.fixed -> {
                                a.cx -= dir * ox * 0.52f
                                b.cx += dir * ox * 0.52f
                            }
                            a.fixed && !b.fixed -> b.cx += dir * (ox + 1f)
                            !a.fixed && b.fixed -> a.cx -= dir * (ox + 1f)
                        }
                    } else {
                        val dir = if (dy >= 0f) 1f else -1f
                        when {
                            !a.fixed && !b.fixed -> {
                                a.cy -= dir * oy * 0.52f
                                b.cy += dir * oy * 0.52f
                            }
                            a.fixed && !b.fixed -> b.cy += dir * (oy + 1f)
                            !a.fixed && b.fixed -> a.cy -= dir * (oy + 1f)
                        }
                    }
                    a.cx = a.cx.coerceIn(a.minX + a.halfW, (a.maxX - a.halfW).coerceAtLeast(a.minX + a.halfW))
                    a.cy = a.cy.coerceIn(a.minY + a.halfH, (a.maxY - a.halfH).coerceAtLeast(a.minY + a.halfH))
                    b.cx = b.cx.coerceIn(b.minX + b.halfW, (b.maxX - b.halfW).coerceAtLeast(b.minX + b.halfW))
                    b.cy = b.cy.coerceIn(b.minY + b.halfH, (b.maxY - b.halfH).coerceAtLeast(b.minY + b.halfH))
                }
            }
        }
        if (!moved) return
    }
}
