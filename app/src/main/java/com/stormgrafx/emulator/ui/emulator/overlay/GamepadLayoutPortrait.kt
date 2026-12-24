package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.Offset
import com.stormgrafx.emulator.model.CustomControlPos
import com.stormgrafx.emulator.model.OrientationControlsLayout
import com.stormgrafx.emulator.model.SystemOverlayProfile
import ru.stormgames.grafx.NativeCore

internal fun computePortraitLayout(
    w: Float,
    h: Float,
    safeL: Float,
    safeT: Float,
    safeR: Float,
    safeB: Float,
    safeW: Float,
    safeH: Float,
    minDim: Float,
    playfield: PlayfieldLayout,
    activeControls: OrientationControlsLayout,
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
    val dockRect = playfield.dockBarRect
    val deckTop = playfield.portraitDeckRect.top
    val deckBottom = (h - safeB - 8f).coerceAtLeast(deckTop + 260f)
    val deckH = (deckBottom - deckTop).coerceAtLeast(260f)

    // Quick buttons fit neatly inside the flush edge-to-edge Portrait DockBar
    val maxDockBtnR = minOf(dockRect.height * 0.44f, safeW / 16.5f, 50f)
    val qBtnR = (minOf(dp(19f), maxDockBtnR) * baseScale).coerceIn(22f, maxDockBtnR)
    val menuR = (qBtnR * cs(activeControls.menuBtnPos)).coerceIn(20f, maxDockBtnR)
    val rewindR = (qBtnR * cs(activeControls.rewindBtnPos)).coerceIn(20f, maxDockBtnR)
    val ffR = (qBtnR * cs(activeControls.fastForwardBtnPos)).coerceIn(20f, maxDockBtnR)
    val qSaveR = (qBtnR * cs(activeControls.quickSaveBtnPos)).coerceIn(20f, maxDockBtnR)
    val qLoadR = (qBtnR * cs(activeControls.quickLoadBtnPos)).coerceIn(20f, maxDockBtnR)
    val shotR = (qBtnR * cs(activeControls.screenshotBtnPos)).coerceIn(20f, maxDockBtnR)
    val transR = (qBtnR * cs(activeControls.translateBtnPos)).coerceIn(20f, maxDockBtnR)

    // Top aux row: 4 slots evenly distributed across safeW (zero collision: GRAFX-060)
    val maxAuxW = ((safeW - 36f) / 4.25f).coerceAtLeast(80f)
    val auxPillW = (minOf(dp(74f), maxAuxW) * baseScale).coerceIn(76f, maxAuxW)
    val auxPillH = (minOf(dp(33f), deckH * 0.078f) * baseScale).coerceIn(dp(26f), dp(38f))
    val kbdW = (auxPillW * cs(activeControls.keyboardBtnPos)).coerceIn(72f, maxAuxW)
    val kbdH = (auxPillH * cs(activeControls.keyboardBtnPos)).coerceIn(34f, 68f)
    val mediaW = (auxPillW * cs(activeControls.mediaBtnPos)).coerceIn(72f, maxAuxW)
    val mediaH = (auxPillH * cs(activeControls.mediaBtnPos)).coerceIn(34f, 68f)
    val sixW = (auxPillW * cs(activeControls.sixBtnTogglePos)).coerceIn(72f, maxAuxW)
    val sixH = (auxPillH * cs(activeControls.sixBtnTogglePos)).coerceIn(34f, 68f)
    val mouseW = (auxPillW * cs(activeControls.mouseTogglePos)).coerceIn(72f, maxAuxW)
    val mouseH = (auxPillH * cs(activeControls.mouseTogglePos)).coerceIn(34f, 68f)
    val mouseBtnW = (auxPillW * 0.90f).coerceIn(76f, maxAuxW)
    val mouseBtnH = auxPillH

    // Bottom row: 4 slots (T-II, SELECT, RUN, T-I)
    val maxPillW = ((safeW - 44f) / 4.25f).coerceAtLeast(82f)
    val pillW = (minOf(dp(76f), maxPillW) * baseScale).coerceIn(78f, maxPillW)
    val pillH = (minOf(dp(35f), deckH * 0.084f) * baseScale).coerceIn(dp(28f), dp(42f))
    val selectPillW = (pillW * cs(activeControls.selectPos)).coerceIn(72f, maxPillW)
    val selectPillH = (pillH * cs(activeControls.selectPos)).coerceIn(36f, 70f)
    val startPillW = (pillW * cs(activeControls.startPos)).coerceIn(72f, maxPillW)
    val startPillH = (pillH * cs(activeControls.startPos)).coerceIn(36f, 70f)
    val turboIIW = (pillW * cs(activeControls.turboIIPos)).coerceIn(72f, maxPillW)
    val turboIIH = (pillH * cs(activeControls.turboIIPos)).coerceIn(36f, 70f)
    val turboIW = (pillW * cs(activeControls.turboIPos)).coerceIn(72f, maxPillW)
    val turboIH = (pillH * cs(activeControls.turboIPos)).coerceIn(36f, 70f)

    // D-Pad & Face buttons sized cleanly inside lower deck
    val maxDpadR = minOf(safeW * 0.205f, deckH * 0.175f)
    val dpadR = (minOf(minDim * 0.180f, maxDpadR) * baseScale * cs(activeControls.dpadPos)).coerceIn(68f, maxDpadR)
    val maxRStickR = minOf(safeW * 0.088f, deckH * 0.070f, 82f)
    val rStickR = (minOf(dp(34f), maxRStickR) * baseScale * cs(activeControls.rightStickPos)).coerceIn(42f, maxRStickR)

    val dockY = dockRect.center.y.coerceIn(safeT + maxDockBtnR + 4f, h - safeB - maxDockBtnR - 4f)
    val dockSlotX = FloatArray(7) { i -> safeL + safeW * ((i + 0.5f) / 7f) }

    val auxRowY = deckTop + auxPillH * 0.5f + 8f
    val auxSlotX = FloatArray(4) { i -> safeL + safeW * ((i + 0.5f) / 4f) }

    val hasAuxRow = showSixBtnTogglePill || showMouseTogglePill || showKeyboardPill || showMediaSwapPill
    val hasSubRow = showRightStick || (showMouseTogglePill && isMouseModeActive)
    val subRowHalfH = when {
        showRightStick && showMouseTogglePill && isMouseModeActive -> maxOf(mouseBtnH * 0.5f, rStickR)
        showRightStick -> rStickR
        else -> mouseBtnH * 0.5f
    }
    val subRowY = auxRowY + auxPillH * 0.5f + subRowHalfH + 12f
    val bottomRowY = deckBottom - pillH * 0.5f - 8f

    val playZoneTop = when {
        hasSubRow -> subRowY + subRowHalfH + 16f
        hasAuxRow -> auxRowY + auxPillH * 0.5f + 16f
        else -> deckTop + 16f
    }
    val playZoneBottom = bottomRowY - pillH * 0.5f - 16f
    // Unified mid-deck height matching STORM NES / STORM SNES / STORM MEGA (0.44f of playZone)
    val playCenterY = (playZoneTop + (playZoneBottom - playZoneTop) * 0.44f)
        .coerceIn(playZoneTop + dpadR + 4f, (playZoneBottom - dpadR - 4f).coerceAtLeast(playZoneTop + dpadR + 4f))

    val dpadDefaultCenter = Offset(
        (safeL + safeW * 0.225f).coerceIn(safeL + dpadR + 8f, safeL + safeW * 0.45f - dpadR),
        playCenterY.coerceIn(playZoneTop + dpadR + 2f, (playZoneBottom - dpadR - 2f).coerceAtLeast(playZoneTop + dpadR + 2f)),
    )

    val spacingFactor = (profile.buttonSpacingPercent.coerceIn(100, 180) / 140f)
    val faceZoneMinX = dpadDefaultCenter.x + dpadR + 18f
    val faceZoneMaxX = w - safeR - 10f
    val faceZoneW = (faceZoneMaxX - faceZoneMinX).coerceAtLeast(160f)
    val faceZoneCenterX = (faceZoneMinX + faceZoneMaxX) * 0.5f
    val faceBtnRadius: Float
    val rawFaceButtons: List<ResolvedFaceButton>

    if (showSixButtons) {
        val maxFitR6 = minOf((faceZoneW - 22f) / 6.30f, (playZoneBottom - playZoneTop - 16f) / 4.6f).coerceAtLeast(28f)
        val r6 = (minOf(dp(34f), maxFitR6) * baseScale * cs(activeControls.abPos)).coerceIn(28f, maxFitR6)
        faceBtnRadius = r6
        val stepX = (r6 * 2.08f).coerceAtMost((faceZoneW - 2f * r6 - 10f) * 0.5f)
        val rowGap = r6 * 2.18f
        val arcMid = r6 * 0.14f
        val arcRight = r6 * 0.26f
        val cx = faceZoneCenterX.coerceIn(faceZoneMinX + r6 + stepX + 2f, faceZoneMaxX - r6 - stepX - 2f)
        val bottomY = (playCenterY + rowGap * 0.52f).coerceIn(playZoneTop + rowGap + r6 + arcRight + 2f, (playZoneBottom - r6 - 2f).coerceAtLeast(playZoneTop + rowGap + r6 + arcRight + 2f))
        val topY = bottomY - rowGap
        rawFaceButtons = listOf(
            ResolvedFaceButton("III", NativeCore.KEY_III, Offset(cx - stepX, bottomY), isPrimary = false, radius = r6),
            ResolvedFaceButton("II", NativeCore.KEY_II, Offset(cx, bottomY - arcMid), isPrimary = true, radius = r6),
            ResolvedFaceButton("I", NativeCore.KEY_I, Offset(cx + stepX, bottomY - arcRight), isPrimary = true, radius = r6),
            ResolvedFaceButton("IV", NativeCore.KEY_IV, Offset(cx - stepX, topY), isPrimary = false, radius = r6),
            ResolvedFaceButton("V", NativeCore.KEY_V, Offset(cx, topY - arcMid), isPrimary = false, radius = r6),
            ResolvedFaceButton("VI", NativeCore.KEY_VI, Offset(cx + stepX, topY - arcRight), isPrimary = false, radius = r6),
        )
    } else {
        val maxFitR2 = minOf((faceZoneW - 20f) / 4.2f, (playZoneBottom - playZoneTop - 16f) / 3.0f, minDim * 0.095f).coerceAtLeast(36f)
        val r2 = (minOf(dp(42f), maxFitR2) * baseScale * cs(activeControls.abPos)).coerceIn(36f, maxFitR2)
        faceBtnRadius = r2
        val dx = (r2 * 1.12f * (0.85f + 0.15f * spacingFactor)).coerceAtMost((faceZoneW - 2f * r2 - 8f) * 0.5f)
        val dy = r2 * 0.48f
        val cx = faceZoneCenterX.coerceIn(faceZoneMinX + r2 + dx + 2f, faceZoneMaxX - r2 - dx - 2f)
        val cy = playCenterY.coerceIn(playZoneTop + r2 + dy + 2f, (playZoneBottom - r2 - dy - 2f).coerceAtLeast(playZoneTop + r2 + dy + 2f))
        rawFaceButtons = listOf(
            ResolvedFaceButton("II", NativeCore.KEY_II, Offset(cx - dx, cy + dy), isPrimary = true, radius = r2),
            ResolvedFaceButton("I", NativeCore.KEY_I, Offset(cx + dx, cy - dy), isPrimary = true, radius = r2),
        )
    }

    fun customPos(pos: CustomControlPos, halfW: Float, halfH: Float, fallback: Offset): Offset {
        if (!useCustom) return fallback
        return Offset(
            (w * pos.xFraction).coerceIn(safeL + halfW + 4f, (w - safeR - halfW - 4f).coerceAtLeast(safeL + halfW + 4f)),
            (h * pos.yFraction).coerceIn(safeT + halfH + 4f, (h - safeB - halfH - 4f).coerceAtLeast(safeT + halfH + 4f)),
        )
    }

    val menuPos = customPos(activeControls.menuBtnPos, menuR, menuR, Offset(dockSlotX[0], dockY))
    val rewindPos = customPos(activeControls.rewindBtnPos, rewindR, rewindR, Offset(dockSlotX[1], dockY))
    val ffPos = customPos(activeControls.fastForwardBtnPos, ffR, ffR, Offset(dockSlotX[2], dockY))
    val qSavePos = customPos(activeControls.quickSaveBtnPos, qSaveR, qSaveR, Offset(dockSlotX[3], dockY))
    val qLoadPos = customPos(activeControls.quickLoadBtnPos, qLoadR, qLoadR, Offset(dockSlotX[4], dockY))
    val shotPos = if (profile.useCustomPositionsForAux) {
        customPos(activeControls.screenshotBtnPos, shotR, shotR, Offset(dockSlotX[5], dockY))
    } else {
        Offset(dockSlotX[5], dockY)
    }
    val transPos = if (profile.useCustomPositionsForAux) {
        customPos(activeControls.translateBtnPos, transR, transR, Offset(dockSlotX[6], dockY))
    } else {
        Offset(dockSlotX[6], dockY)
    }

    val sixPos = customPos(activeControls.sixBtnTogglePos, sixW * 0.5f, sixH * 0.5f, Offset(auxSlotX[0], auxRowY))
    val mousePos = customPos(activeControls.mouseTogglePos, mouseW * 0.5f, mouseH * 0.5f, Offset(auxSlotX[1], auxRowY))
    val kbdPos = customPos(activeControls.keyboardBtnPos, kbdW * 0.5f, kbdH * 0.5f, Offset(auxSlotX[2], auxRowY))
    val mediaPos = customPos(activeControls.mediaBtnPos, mediaW * 0.5f, mediaH * 0.5f, Offset(auxSlotX[3], auxRowY))

    val lmbPos = Offset(safeL + safeW * 0.20f, subRowY)
    val rmbPos = Offset(safeL + safeW * 0.45f, subRowY)
    val rStickCenter = customPos(activeControls.rightStickPos, rStickR, rStickR, Offset(safeL + safeW * 0.80f, subRowY))
    val dpadCenter = customPos(activeControls.dpadPos, dpadR, dpadR, dpadDefaultCenter)

    val turboIIPos = customPos(activeControls.turboIIPos, turboIIW * 0.5f, turboIIH * 0.5f, Offset(auxSlotX[0], bottomRowY))
    val selectPos = customPos(activeControls.selectPos, selectPillW * 0.5f, selectPillH * 0.5f, Offset(auxSlotX[1], bottomRowY))
    val startPos = customPos(activeControls.startPos, startPillW * 0.5f, startPillH * 0.5f, Offset(auxSlotX[2], bottomRowY))
    val turboIPos = customPos(activeControls.turboIPos, turboIW * 0.5f, turboIH * 0.5f, Offset(auxSlotX[3], bottomRowY))

    val allBoxes = mutableListOf<BoxSpec>().apply {
        if (profile.showDpad) add(BoxSpec("dpad", dpadCenter.x, dpadCenter.y, dpadR, dpadR, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f, fixed = !useCustom))
        if (profile.showFaceButtons) {
            rawFaceButtons.forEachIndexed { idx, fb ->
                val r = if (fb.radius > 0f) fb.radius else faceBtnRadius
                add(BoxSpec("fb_$idx", fb.center.x, fb.center.y, r, r, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f, fixed = true))
            }
        }
        if (profile.showQuickStrip && profile.showMenuBtn) add(BoxSpec("menu", menuPos.x, menuPos.y, menuR, menuR, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
        if (profile.showQuickStrip && profile.showRewindBtn) add(BoxSpec("rewind", rewindPos.x, rewindPos.y, rewindR, rewindR, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
        if (profile.showQuickStrip && profile.showFastForwardBtn) add(BoxSpec("ff", ffPos.x, ffPos.y, ffR, ffR, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
        if (profile.showQuickStrip && profile.showQuickSaveBtn) add(BoxSpec("qsave", qSavePos.x, qSavePos.y, qSaveR, qSaveR, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
        if (profile.showQuickStrip && profile.showQuickLoadBtn) add(BoxSpec("qload", qLoadPos.x, qLoadPos.y, qLoadR, qLoadR, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
        if (showScreenshotBtn) add(BoxSpec("shot", shotPos.x, shotPos.y, shotR, shotR, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
        if (showTranslateBtn) add(BoxSpec("trans", transPos.x, transPos.y, transR, transR, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
        if (showSixBtnTogglePill) add(BoxSpec("six", sixPos.x, sixPos.y, sixW * 0.5f, sixH * 0.5f, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
        if (showMouseTogglePill) add(BoxSpec("mouse", mousePos.x, mousePos.y, mouseW * 0.5f, mouseH * 0.5f, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
        if (showKeyboardPill) add(BoxSpec("kbd", kbdPos.x, kbdPos.y, kbdW * 0.5f, kbdH * 0.5f, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
        if (showMediaSwapPill) add(BoxSpec("media", mediaPos.x, mediaPos.y, mediaW * 0.5f, mediaH * 0.5f, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
        if (showMouseTogglePill && isMouseModeActive) {
            add(BoxSpec("lmb", lmbPos.x, lmbPos.y, mouseBtnW * 0.5f, mouseBtnH * 0.5f, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
            add(BoxSpec("rmb", rmbPos.x, rmbPos.y, mouseBtnW * 0.5f, mouseBtnH * 0.5f, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
        }
        if (showRightStick) add(BoxSpec("rstick", rStickCenter.x, rStickCenter.y, rStickR, rStickR, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
        if (showTurboSwitches) {
            add(BoxSpec("t2", turboIIPos.x, turboIIPos.y, turboIIW * 0.5f, turboIIH * 0.5f, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
            add(BoxSpec("t1", turboIPos.x, turboIPos.y, turboIW * 0.5f, turboIH * 0.5f, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
        }
        if (profile.showSelectBtn) add(BoxSpec("select", selectPos.x, selectPos.y, selectPillW * 0.5f, selectPillH * 0.5f, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
        if (profile.showStartBtn) add(BoxSpec("start", startPos.x, startPos.y, startPillW * 0.5f, startPillH * 0.5f, safeL + 2f, w - safeR - 2f, safeT + 2f, h - safeB - 2f))
    }

    if (useCustom) {
        resolveOverlapsInRegion(allBoxes, pad = 3f)
    }

    val pMap = allBoxes.associate { it.id to Offset(it.cx, it.cy) }
    fun mirrorX(pt: Offset): Offset = if (profile.leftHandedMode) Offset(w - pt.x, pt.y) else pt

    val finalFaceButtons = if (profile.leftHandedMode) {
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
        dpadCenter = mirrorX(pMap["dpad"] ?: dpadCenter),
        dpadRadius = dpadR,
        faceButtons = finalFaceButtons,
        btnRadius = faceBtnRadius,
        selectCenter = mirrorX(pMap["select"] ?: selectPos),
        startCenter = mirrorX(pMap["start"] ?: startPos),
        pillW = pillW,
        pillH = pillH,
        selectPillW = selectPillW,
        selectPillH = selectPillH,
        startPillW = startPillW,
        startPillH = startPillH,
        turboIICenter = mirrorX(pMap["t2"] ?: turboIIPos),
        turboICenter = mirrorX(pMap["t1"] ?: turboIPos),
        turboPillW = pillW,
        turboPillH = pillH,
        turboIIPillW = turboIIW,
        turboIIPillH = turboIIH,
        turboIPillW = turboIW,
        turboIPillH = turboIH,
        menuCenter = pMap["menu"] ?: menuPos,
        rewindCenter = pMap["rewind"] ?: rewindPos,
        fastForwardCenter = pMap["ff"] ?: ffPos,
        quickSaveCenter = pMap["qsave"] ?: qSavePos,
        quickLoadCenter = pMap["qload"] ?: qLoadPos,
        keyboardCenter = mirrorX(pMap["kbd"] ?: kbdPos),
        mediaSwapCenter = mirrorX(pMap["media"] ?: mediaPos),
        screenshotCenter = pMap["shot"] ?: shotPos,
        translateCenter = pMap["trans"] ?: transPos,
        sixBtnToggleCenter = mirrorX(pMap["six"] ?: sixPos),
        mouseToggleCenter = mirrorX(pMap["mouse"] ?: mousePos),
        mouseLmbCenter = mirrorX(pMap["lmb"] ?: lmbPos),
        mouseRmbCenter = mirrorX(pMap["rmb"] ?: rmbPos),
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
        rightStickCenter = mirrorX(pMap["rstick"] ?: rStickCenter),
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

