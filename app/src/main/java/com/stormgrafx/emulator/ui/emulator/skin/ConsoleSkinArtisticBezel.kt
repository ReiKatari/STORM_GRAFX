package com.stormgrafx.emulator.ui.emulator.skin

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.stormgrafx.emulator.data.ImageBezelDef
import kotlin.math.roundToInt

internal fun parseBezelAccentColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color(0xFF38BDF8))

/**
 * Pure GPU-drawn artistic bezel frame (ZERO CPU ImageBitmap re-allocation, ZERO text/brand labels).
 * Handles both 2560x1440 Landscape bezels and 1080x2400 Portrait bezels cleanly around screenRect.
 */
internal fun DrawScope.drawArtisticBezelGpu(
    w: Float,
    h: Float,
    screenRect: Rect,
    bezel: ImageBezelDef,
    img: ImageBitmap,
    dimAlpha: Float,
) {
    val bw = img.width.coerceAtLeast(4)
    val bh = img.height.coerceAtLeast(4)
    val isLandscape = w >= h

    if (isLandscape) {
        val sx = bw.toFloat() / bezel.canvasW.coerceAtLeast(1)
        val sy = bh.toFloat() / bezel.canvasH.coerceAtLeast(1)
        val cLeft = (bezel.cutLeft * sx).roundToInt().coerceIn(1, bw - 2)
        val cTop = (bezel.cutTop * sy).roundToInt().coerceIn(0, bh - 2)
        val cRight = (bezel.cutRight * sx).roundToInt().coerceIn(cLeft + 1, bw - 1)
        val cBottom = (bezel.cutBottom * sy).roundToInt().coerceIn(cTop + 1, bh)

        val srcCutH = (cBottom - cTop).coerceAtLeast(1).toFloat()
        val scale = screenRect.height / srcCutH
        val leftPillarW = cLeft * scale
        val rightPillarW = (bw - cRight) * scale
        val dstArtTop = (screenRect.top - cTop * scale).roundToInt()
        val dstArtBot = (screenRect.bottom + (bh - cBottom) * scale).roundToInt()
        val dstArtH = (dstArtBot - dstArtTop).coerceAtLeast(1)
        val pillarLeft = (screenRect.left - leftPillarW).roundToInt()
        val pillarRight = (screenRect.right + rightPillarW).roundToInt()

        drawRect(color = Color(0xFF06080D), size = Size(w, h))

        // Ultrawide outer edge extension if display wider than 16:9 bezel
        if (pillarLeft > 0) {
            val stripW = (cLeft / 3).coerceIn(8, 64)
            drawImage(
                image = img,
                srcOffset = IntOffset(0, 0),
                srcSize = IntSize(stripW, bh),
                dstOffset = IntOffset(0, dstArtTop),
                dstSize = IntSize(pillarLeft.coerceAtLeast(1), dstArtH),
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.34f)),
                    startX = 0f,
                    endX = pillarLeft.toFloat(),
                ),
                topLeft = Offset.Zero,
                size = Size(pillarLeft.toFloat(), h),
            )
        }
        val wInt = w.roundToInt()
        if (pillarRight < wInt) {
            val rightSpan = (bw - cRight).coerceAtLeast(1)
            val stripW = (rightSpan / 3).coerceIn(8, 64)
            drawImage(
                image = img,
                srcOffset = IntOffset((bw - stripW).coerceAtLeast(0), 0),
                srcSize = IntSize(stripW, bh),
                dstOffset = IntOffset(pillarRight, dstArtTop),
                dstSize = IntSize((wInt - pillarRight).coerceAtLeast(1), dstArtH),
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.34f), Color.Black.copy(alpha = 0.72f)),
                    startX = pillarRight.toFloat(),
                    endX = w,
                ),
                topLeft = Offset(pillarRight.toFloat(), 0f),
                size = Size((w - pillarRight).coerceAtLeast(0f), h),
            )
        }

        // Top & bottom thin bezel strips
        val srLeftInt = screenRect.left.roundToInt()
        val srTopInt = screenRect.top.roundToInt()
        val srRightInt = screenRect.right.roundToInt()
        val srBotInt = screenRect.bottom.roundToInt()
        val srWInt = (srRightInt - srLeftInt).coerceAtLeast(1)
        if (srTopInt > 0 && cTop > 0) {
            drawImage(
                image = img,
                srcOffset = IntOffset(cLeft, 0),
                srcSize = IntSize((cRight - cLeft).coerceAtLeast(1), cTop),
                dstOffset = IntOffset(srLeftInt, 0),
                dstSize = IntSize(srWInt, srTopInt),
            )
        }
        val hInt = h.roundToInt()
        if (srBotInt < hInt && bh - cBottom > 0) {
            drawImage(
                image = img,
                srcOffset = IntOffset(cLeft, cBottom),
                srcSize = IntSize((cRight - cLeft).coerceAtLeast(1), (bh - cBottom).coerceAtLeast(1)),
                dstOffset = IntOffset(srLeftInt, srBotInt),
                dstSize = IntSize(srWInt, (hInt - srBotInt).coerceAtLeast(1)),
            )
        }

        // Left & right artwork pillars hugging screenRect
        drawImage(
            image = img,
            srcOffset = IntOffset(0, 0),
            srcSize = IntSize(cLeft, bh),
            dstOffset = IntOffset(pillarLeft, dstArtTop),
            dstSize = IntSize((srLeftInt - pillarLeft).coerceAtLeast(1), dstArtH),
        )
        drawImage(
            image = img,
            srcOffset = IntOffset(cRight, 0),
            srcSize = IntSize((bw - cRight).coerceAtLeast(1), bh),
            dstOffset = IntOffset(srRightInt, dstArtTop),
            dstSize = IntSize((pillarRight - srRightInt).coerceAtLeast(1), dstArtH),
        )
    } else {
        // Portrait: draw full 1080x2400 portrait bezel directly on GPU (clipped outside screenRect)
        // plus sleek geometric bezel accent around screenRect (ZERO text!)
        val isPreview = w < 420f
        val accent = parseBezelAccentColor(bezel.accentHex)
        drawImage(
            image = img,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bw, bh),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
        )
        // Subtle top & bottom horizon accent lines framing screenRect cleanly
        val lineW = if (isPreview) 1.2f else 2.2f
        val chinY = (screenRect.bottom + (if (isPreview) 4f else 10f)).coerceAtMost(h - 2f)
        drawLine(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.78f), Color.Transparent)),
            start = Offset(screenRect.left, chinY),
            end = Offset(screenRect.right, chinY),
            strokeWidth = lineW,
        )
        // Subtle power LED pip (pure geometry, ZERO text)
        val ledX = (screenRect.left + (if (isPreview) 8f else 18f)).coerceAtMost(w * 0.25f)
        val ledY = (screenRect.bottom + (if (isPreview) 4f else 9f)).coerceAtMost(h - 4f)
        drawCircle(accent.copy(alpha = 0.35f), if (isPreview) 2.5f else 5.5f, Offset(ledX, ledY))
        drawCircle(accent, if (isPreview) 1.2f else 2.6f, Offset(ledX, ledY))
    }

    if (dimAlpha > 0.01f) {
        drawRect(Color.Black.copy(alpha = dimAlpha * 0.72f), size = Size(w, h))
    }
}
