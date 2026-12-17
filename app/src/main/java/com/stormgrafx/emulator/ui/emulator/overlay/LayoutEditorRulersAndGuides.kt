package com.stormgrafx.emulator.ui.emulator.overlay

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Magnetic Snap Grid + 18dp Percentage Rulers + Color-Coded Alignment Guides (STORM Gold Standard):
 * - CENTER guide = Gold (#FACC15)
 * - ALIGN guide  = Cyan (#38BDF8)
 * - MIRROR guide = Magenta (#EC4899)
 * - GRID guide   = Emerald (#22C55E)
 */
@Composable
internal fun LayoutEditorRulersAndGridCanvas(
    gridMode: GridSnapMode,
    showRulers: Boolean,
    activeGuides: List<ActiveSnapGuide>,
    viewportRect: Rect,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val rulerThicknessPx = with(density) { 18.dp.toPx() }
    val labelPaint = remember(density.density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(215, 226, 232, 240)
            textSize = 8.5f * density.density
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // 1. Configurable Snap Grid Lines (2% / 4% / 5% / 8%)
        val step = gridMode.stepFraction
        if (step > 0f) {
            var frac = step
            while (frac < 0.999f) {
                val major = (frac * 100f).toInt() % 10 == 0
                val lineColor = if (major) Color(0x3822C55E) else Color(0x1E94A3B8)
                val strokeW = if (major) 1.2f else 0.75f
                val gx = w * frac
                val gy = h * frac
                drawLine(lineColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = strokeW)
                drawLine(lineColor, Offset(0f, gy), Offset(w, gy), strokeWidth = strokeW)
                frac += step
            }
        }

        // 2. Subtle center crosshairs
        val centerDash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        drawLine(
            color = Color(0x2CFACC15),
            start = Offset(w * 0.5f, 0f),
            end = Offset(w * 0.5f, h),
            strokeWidth = 1.1f,
            pathEffect = centerDash,
        )
        drawLine(
            color = Color(0x2CFACC15),
            start = Offset(0f, h * 0.5f),
            end = Offset(w, h * 0.5f),
            strokeWidth = 1.1f,
            pathEffect = centerDash,
        )

        // 3. Game viewport dashed bounding indicator
        if (viewportRect.width > 16f && viewportRect.height > 16f) {
            drawRect(
                color = Color(0xCC38BDF8),
                topLeft = viewportRect.topLeft,
                size = Size(viewportRect.width, viewportRect.height),
                style = Stroke(
                    width = 2.0f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                ),
            )
        }

        // 4. Active color-coded alignment guides during drag
        activeGuides.forEach { guide ->
            val guideColor = when (guide.kind) {
                SnapGuideKind.CENTER -> Color(0xFFFACC15)
                SnapGuideKind.ALIGN -> Color(0xFF38BDF8)
                SnapGuideKind.MIRROR -> Color(0xFFEC4899)
                SnapGuideKind.GRID -> Color(0xFF22C55E)
            }
            val effect = if (guide.kind == SnapGuideKind.MIRROR) {
                PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
            } else {
                null
            }
            if (guide.isVertical) {
                val x = w * guide.fraction
                drawLine(guideColor, Offset(x, 0f), Offset(x, h), strokeWidth = 2.2f, pathEffect = effect)
            } else {
                val y = h * guide.fraction
                drawLine(guideColor, Offset(0f, y), Offset(w, y), strokeWidth = 2.2f, pathEffect = effect)
            }
        }

        // 5. 18dp Top & Left Percentage Rulers
        if (showRulers) {
            drawRect(
                color = Color(0xCC090D18),
                topLeft = Offset.Zero,
                size = Size(w, rulerThicknessPx),
            )
            drawRect(
                color = Color(0xCC090D18),
                topLeft = Offset(0f, rulerThicknessPx),
                size = Size(rulerThicknessPx, (h - rulerThicknessPx).coerceAtLeast(0f)),
            )
            drawLine(
                color = Color(0x6638BDF8),
                start = Offset(0f, rulerThicknessPx),
                end = Offset(w, rulerThicknessPx),
                strokeWidth = 1f,
            )
            drawLine(
                color = Color(0x6638BDF8),
                start = Offset(rulerThicknessPx, 0f),
                end = Offset(rulerThicknessPx, h),
                strokeWidth = 1f,
            )

            for (pct in 5..95 step 5) {
                val major = pct % 10 == 0
                val x = w * (pct / 100f)
                val y = h * (pct / 100f)
                val tickH = if (major) rulerThicknessPx * 0.45f else rulerThicknessPx * 0.25f

                // Top ruler tick
                if (x > rulerThicknessPx + 4f) {
                    drawLine(
                        color = if (major) Color(0xFF94A3B8) else Color(0x6664748B),
                        start = Offset(x, rulerThicknessPx - tickH),
                        end = Offset(x, rulerThicknessPx),
                        strokeWidth = if (major) 1.2f else 0.9f,
                    )
                    if (major) {
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawText("$pct", x, rulerThicknessPx * 0.56f, labelPaint)
                        }
                    }
                }

                // Left ruler tick
                if (y > rulerThicknessPx + 6f) {
                    drawLine(
                        color = if (major) Color(0xFF94A3B8) else Color(0x6664748B),
                        start = Offset(rulerThicknessPx - tickH, y),
                        end = Offset(rulerThicknessPx, y),
                        strokeWidth = if (major) 1.2f else 0.9f,
                    )
                    if (major) {
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawText("$pct", rulerThicknessPx * 0.44f, y + labelPaint.textSize * 0.34f, labelPaint)
                        }
                    }
                }
            }
        }
    }
}
