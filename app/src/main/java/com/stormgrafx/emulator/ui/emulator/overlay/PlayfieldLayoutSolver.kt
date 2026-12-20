package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.Rect
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.ScreenRectConfig
import com.stormgrafx.emulator.ui.emulator.skin.GrafxSkinId
import kotlin.math.floor

data class PlayfieldLayout(
    val gameRect: Rect,
    val dockBarRect: Rect,
    val leftWingRect: Rect,
    val rightWingRect: Rect,
    val portraitDeckRect: Rect,
    val edgeHandleRect: Rect,
    val isLandscape: Boolean,
    val isStretchMode: Boolean,
    val hasSideWings: Boolean,
    val safeRect: Rect,
)

/**
 * Unified STORM Gold-standard playfield & control-zone solver for STORM GRAFX:
 * - Portrait: 38% top playfield + 46dp flush edge-to-edge rectangular Portrait DockBar
 *   (left = 0f, right = fullW, 8 hotkeys ONLY) + spacious lower deck (0.45f..0.48f+) below DockBar.
 * - Landscape: non-overlapping centered playfield + symmetric side wings (left & right rails)
 *   wide enough for D-Pad, 6-button Avenue Pad 6 / FX-PAD, and 2x2 hotkey wings with 0 px overlap
 *   on 16:9 and 20:9 displays.
 * - Respects authentic NEC display aspect ratios without forcing 4:3 portrait bezel lock (GRAFX-037).
 */
object PlayfieldLayoutSolver {

    const val DOCK_BAR_DP = 46f
    const val DOCK_GAP_DP = 6f
    const val MIN_WING_DP = 56f
    const val STRETCH_WING_THRESHOLD_DP = 48f
    const val LANDSCAPE_RAIL_FRACTION = 0.195f
    const val BEZEL_INVARIANT_RAIL_DP = 156f
    const val EDGE_ANCHOR_MARGIN_DP = 8f

    fun effectiveDensity(containerW: Float, containerH: Float, densityPx: Float): Float {
        val minDim = minOf(containerW, containerH).coerceAtLeast(240f)
        val clamped = densityPx.coerceIn(1.0f, 4.5f)
        return minOf(clamped, (minDim / 360f).coerceAtLeast(0.85f))
    }

    fun solve(
        containerW: Int,
        containerH: Int,
        system: ConsoleSystem,
        skinId: GrafxSkinId = GrafxSkinId.NONE,
        aspectMode: Int = 0,
        nativeW: Int = if (system.isComputer) 640 else 256,
        nativeH: Int = if (system.isComputer) 400 else 240,
        customScreen: ScreenRectConfig? = null,
        hasArtisticBezel: Boolean = false,
        safeLeftPx: Float = 0f,
        safeTopPx: Float = 0f,
        safeRightPx: Float = 0f,
        safeBottomPx: Float = 0f,
        reserveLandscapeSideRails: Boolean = true,
        reserveTopHotkeyBar: Boolean = true,
        densityPx: Float = 2.75f,
    ): PlayfieldLayout {
        val fullW = containerW.coerceAtLeast(64).toFloat()
        val fullH = containerH.coerceAtLeast(64).toFloat()
        val d = effectiveDensity(fullW, fullH, densityPx)
        val isLandscape = containerW > containerH

        val safeL = safeLeftPx.coerceAtLeast(0f)
        val safeT = safeTopPx.coerceAtLeast(0f)
        val safeR = safeRightPx.coerceAtLeast(0f)
        val safeB = safeBottomPx.coerceAtLeast(0f)
        val safeW = (fullW - safeL - safeR).coerceAtLeast(64f)
        val safeH = (fullH - safeT - safeB).coerceAtLeast(64f)
        val safeRect = Rect(safeL, safeT, safeL + safeW, safeT + safeH)

        val preset = customScreen?.screenPreset ?: 1
        val effAspect = customScreen?.aspectMode?.takeIf { customScreen.useCustom } ?: aspectMode
        val rotated = customScreen != null && (customScreen.rotationDeg == 90 || customScreen.rotationDeg == 270)
        val rawSrcW = nativeW.coerceAtLeast(64).toFloat()
        val rawSrcH = nativeH.coerceAtLeast(64).toFloat()
        val baseW = if (rotated) rawSrcH else rawSrcW
        val baseH = if (rotated) rawSrcW else rawSrcH

        val defaultDar = when {
            system == ConsoleSystem.PC8001 ||
                system == ConsoleSystem.PC8801 ||
                system == ConsoleSystem.PC9801 ||
                system == ConsoleSystem.PC9821 -> if (rotated) 10f / 16f else 16f / 10f
            else -> if (rotated) 3f / 4f else 4f / 3f
        }
        val srcAspect = when (effAspect) {
            0 -> defaultDar
            1 -> (baseW / baseH).coerceIn(0.5f, 2.5f)
            else -> defaultDar
        }

        val hasSkinVisual = (skinId != GrafxSkinId.NONE || hasArtisticBezel) &&
            !(customScreen?.hideSkinInFullscreen == true && (preset == 2 || effAspect == 2))

        // 1. Free Custom Screen Rect mode (preset 4 or useCustom)
        if (customScreen != null && (customScreen.useCustom || preset == 4)) {
            val boxW = safeW * customScreen.widthFraction.coerceIn(0.20f, 1.0f)
            val boxH = safeH * customScreen.heightFraction.coerceIn(0.20f, 1.0f)
            val (tw, th) = if (customScreen.aspectMode == 2 || customScreen.aspectMode == 3) {
                boxW to boxH
            } else {
                fitAspect(boxW, boxH, srcAspect, integerSnap = (customScreen.aspectMode == 1), baseW = baseW, baseH = baseH)
            }
            val cx = safeL + safeW * customScreen.centerX.coerceIn(0.05f, 0.95f)
            val cy = safeT + safeH * customScreen.centerY.coerceIn(0.05f, 0.95f)
            val left = (cx - tw * 0.5f).coerceIn(safeL, (safeRect.right - tw).coerceAtLeast(safeL))
            val top = (cy - th * 0.5f).coerceIn(safeT, (safeRect.bottom - th).coerceAtLeast(safeT))
            val gameRect = Rect(left, top, left + tw, top + th)
            return buildAuxiliaryRegions(
                gameRect = gameRect,
                fullW = fullW,
                fullH = fullH,
                safeRect = safeRect,
                d = d,
                isLandscape = isLandscape,
                forceStretch = (tw >= safeW * 0.92f && th >= safeH * 0.88f),
            )
        }

        // 2. Fullscreen Stretch mode (only when explicitly requested via preset 2 or aspectMode 2 without skin)
        if (preset == 2 || (!hasSkinVisual && effAspect == 2)) {
            val stretchRect = Rect(0f, 0f, fullW, fullH)
            return buildAuxiliaryRegions(
                gameRect = stretchRect,
                fullW = fullW,
                fullH = fullH,
                safeRect = safeRect,
                d = d,
                isLandscape = isLandscape,
                forceStretch = true,
            )
        }

        // 3. Landscape Gold Layout (0 px overlap on 16:9 & 20:9, symmetric side wings)
        if (isLandscape) {
            val symSafeX = maxOf(safeL, safeR)
            val railW = if (reserveLandscapeSideRails) {
                maxOf(symSafeX, fullW * LANDSCAPE_RAIL_FRACTION)
            } else {
                symSafeX
            }
            val railInnerW = (fullW - 2f * railW).coerceAtLeast(64f)
            val availW = when {
                preset == 3 -> railInnerW * 0.96f
                hasSkinVisual -> railInnerW * 0.92f
                else -> railInnerW
            }
            val availH = when {
                preset == 3 -> safeH * 0.88f
                hasSkinVisual -> safeH * 0.86f
                else -> fullH
            }
            val integerSnap = (effAspect == 1 || preset == 3)
            val (tw, th) = fitAspect(availW, availH, srcAspect, integerSnap = integerSnap, baseW = baseW, baseH = baseH)
            val left = (fullW - tw) * 0.5f
            val top = if (hasSkinVisual || preset == 3) {
                safeT + (safeH - th) * 0.5f
            } else {
                (fullH - th) * 0.5f
            }
            val gameRect = Rect(left, top, left + tw, top + th)
            return buildAuxiliaryRegions(
                gameRect = gameRect,
                fullW = fullW,
                fullH = fullH,
                safeRect = safeRect,
                d = d,
                isLandscape = true,
                forceStretch = false,
            )
        }

        // 4. Portrait Gold Layout (38% top playfield + 46dp flush edge-to-edge DockBar + lower deck)
        val topPad = if (hasSkinVisual) 12f * d else 4f * d
        val dockBarH = if (reserveTopHotkeyBar) DOCK_BAR_DP * d else 0f
        val dockGap = if (reserveTopHotkeyBar) DOCK_GAP_DP * d else 4f * d
        val minControlsHeight = (safeH * 0.48f).coerceAtLeast(240f * d)
        val maxGameHByDeck = (safeH - topPad - dockGap - dockBarH - dockGap - minControlsHeight)
            .coerceAtLeast(safeH * 0.28f)

        val availW = when {
            hasSkinVisual && !hasArtisticBezel -> safeW * 0.84f
            hasArtisticBezel -> safeW * 0.90f
            else -> safeW * 0.94f
        }
        val availH = minOf(maxGameHByDeck, if (hasSkinVisual) safeH * 0.365f else safeH * 0.38f)
        val integerSnap = (effAspect == 1 || preset == 3)
        val (tw, th) = fitAspect(availW, availH, srcAspect, integerSnap = integerSnap, baseW = baseW, baseH = baseH)
        val left = safeL + (safeW - tw) * 0.5f
        val top = safeT + topPad
        val gameRect = Rect(left, top, left + tw, top + th)

        return buildAuxiliaryRegions(
            gameRect = gameRect,
            fullW = fullW,
            fullH = fullH,
            safeRect = safeRect,
            d = d,
            isLandscape = false,
            forceStretch = false,
        )
    }

    private fun fitAspect(
        availW: Float,
        availH: Float,
        aspect: Float,
        integerSnap: Boolean,
        baseW: Float,
        baseH: Float,
    ): Pair<Float, Float> {
        val safeAvailW = availW.coerceAtLeast(32f)
        val safeAvailH = availH.coerceAtLeast(32f)
        var targetW = safeAvailW
        var targetH = targetW / aspect
        if (targetH > safeAvailH) {
            targetH = safeAvailH
            targetW = targetH * aspect
        }
        if (integerSnap && baseW > 0f && baseH > 0f) {
            val scale = minOf(floor(targetW / baseW), floor(targetH / baseH)).toInt().coerceAtLeast(1)
            val snapW = baseW * scale
            val snapH = baseH * scale
            if (snapW <= safeAvailW + 1f && snapH <= safeAvailH + 1f) {
                return snapW to snapH
            }
        }
        return targetW to targetH
    }

    private fun buildAuxiliaryRegions(
        gameRect: Rect,
        fullW: Float,
        fullH: Float,
        safeRect: Rect,
        d: Float,
        isLandscape: Boolean,
        forceStretch: Boolean,
    ): PlayfieldLayout {
        val dockBarH = DOCK_BAR_DP * d
        val dockGap = DOCK_GAP_DP * d
        val edgeSz = 36f * d
        val edgeHandleRect = Rect(
            safeRect.left + 4f * d,
            safeRect.top + 4f * d,
            safeRect.left + 4f * d + edgeSz,
            safeRect.top + 4f * d + edgeSz,
        )

        if (isLandscape) {
            val edgeAnchorMargin = EDGE_ANCHOR_MARGIN_DP * d
            val leftStart = safeRect.left + edgeAnchorMargin
            val rightEnd = safeRect.right - edgeAnchorMargin
            val availLeftW = (gameRect.left - leftStart).coerceAtLeast(0f)
            val availRightW = (rightEnd - gameRect.right).coerceAtLeast(0f)
            val isStretch = forceStretch || availLeftW < STRETCH_WING_THRESHOLD_DP * d || availRightW < STRETCH_WING_THRESHOLD_DP * d
            val hasSideWings = !isStretch && availLeftW >= MIN_WING_DP * d && availRightW >= MIN_WING_DP * d

            // Fixed bezel-invariant landscape side rail anchored to outer safe margins
            val fixedLandscapeRail = minOf(
                BEZEL_INVARIANT_RAIL_DP * d,
                (fullW * LANDSCAPE_RAIL_FRACTION - edgeAnchorMargin).coerceAtLeast(MIN_WING_DP * d),
            )
            val bezelInvariantRail = fixedLandscapeRail
            val leftWingW = bezelInvariantRail
            val rightWingW = bezelInvariantRail
            val leftWingRect = Rect(leftStart, safeRect.top, leftStart + leftWingW, safeRect.bottom)
            val rightWingRect = Rect(rightEnd - rightWingW, safeRect.top, rightEnd, safeRect.bottom)
            return PlayfieldLayout(
                gameRect = gameRect,
                dockBarRect = Rect.Zero,
                leftWingRect = leftWingRect,
                rightWingRect = rightWingRect,
                portraitDeckRect = Rect.Zero,
                edgeHandleRect = edgeHandleRect,
                isLandscape = true,
                isStretchMode = isStretch,
                hasSideWings = hasSideWings,
                safeRect = safeRect,
            )
        }

        // Flush edge-to-edge full-width rectangular Portrait DockBar (left = 0f, right = fullW)
        val dockTop = (gameRect.bottom + dockGap).coerceAtMost(safeRect.bottom - dockBarH - 80f * d)
        val dockBarRect = Rect(
            left = 0f,
            top = dockTop,
            right = fullW,
            bottom = dockTop + dockBarH,
        )
        val deckTop = (dockBarRect.bottom + dockGap).coerceAtMost(safeRect.bottom - 60f * d)
        val portraitDeckRect = Rect(
            left = safeRect.left,
            top = deckTop,
            right = safeRect.right,
            bottom = safeRect.bottom,
        )
        return PlayfieldLayout(
            gameRect = gameRect,
            dockBarRect = dockBarRect,
            leftWingRect = Rect.Zero,
            rightWingRect = Rect.Zero,
            portraitDeckRect = portraitDeckRect,
            edgeHandleRect = edgeHandleRect,
            isLandscape = false,
            isStretchMode = forceStretch,
            hasSideWings = false,
            safeRect = safeRect,
        )
    }
}
