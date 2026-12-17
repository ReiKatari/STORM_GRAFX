package com.stormgrafx.emulator.ui.emulator.skin

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Pure procedural 3D NEC hardware shells (ZERO text/brand labels on bezel or chassis).
 * Includes native TurboExpress / PC Engine GT sculpting (GRAFX-036).
 */
internal fun DrawScope.drawAuthenticNecHardwareChassis(
    w: Float,
    h: Float,
    screenRect: Rect,
    p: SkinColors,
) {
    val isPreview = w < 420f
    val topCol = p.bodyTop
    val botCol = p.bodyBottom

    if (p.metallic) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(topCol, topCol.mix(Color.White, 0.20f), botCol),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
            size = Size(w, h),
        )
    } else {
        drawRect(
            brush = Brush.verticalGradient(listOf(topCol, botCol)),
            size = Size(w, h),
        )
    }

    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (p.metallic) 0.26f else 0.13f),
                Color.Transparent,
                Color.Black.copy(alpha = 0.24f),
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        ),
        size = Size(w, h),
    )

    if (p.metallic) {
        val bandCount = if (isPreview) 14 else 26
        for (i in 0 until bandCount) {
            val y = (h / bandCount) * i
            val alpha = if (i % 3 == 0) 0.055f else 0.024f
            drawLine(
                color = Color.White.copy(alpha = alpha),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.3f,
            )
        }
    }

    if (p.translucent) {
        drawTranslucentNecPcbInternals(w, h, screenRect, isPreview)
    }

    val edgeInset = (minOf(w, h) * 0.018f).coerceIn(3f, 11f)
    if (p.form == HardwareShellForm.STORM_AURORA) {
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(p.accent.copy(alpha = 0.90f), p.secondaryTrim.copy(alpha = 0.90f))),
            topLeft = Offset(edgeInset, edgeInset),
            size = Size(w - edgeInset * 2f, h - edgeInset * 2f),
            cornerRadius = CornerRadius(20f, 20f),
            style = Stroke(width = if (isPreview) 1.8f else 2.6f),
        )
    } else {
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.30f), Color.Black.copy(alpha = 0.35f)),
            ),
            topLeft = Offset(edgeInset, edgeInset),
            size = Size(w - edgeInset * 2f, h - edgeInset * 2f),
            cornerRadius = CornerRadius(20f, 20f),
            style = Stroke(width = if (isPreview) 1.5f else 2.2f),
        )
    }

    val padX = (screenRect.width * 0.090f).coerceIn(if (isPreview) 8f else 16f, 44f)
    val padTop = (screenRect.height * 0.095f).coerceIn(if (isPreview) 7f else 14f, 34f)
    val padBot = (screenRect.height * 0.135f).coerceIn(if (isPreview) 10f else 18f, 40f)
    val bezelRect = Rect(
        left = (screenRect.left - padX).coerceAtLeast(4f),
        top = (screenRect.top - padTop).coerceAtLeast(4f),
        right = (screenRect.right + padX).coerceAtMost(w - 4f),
        bottom = (screenRect.bottom + padBot).coerceAtMost(h - 4f),
    )

    drawNecHardwareAccents(w, h, bezelRect, p, isPreview)

    val lensRadius = when (p.form) {
        HardwareShellForm.TURBODUO -> 18f
        HardwareShellForm.SUPERGRAFX -> 10f
        HardwareShellForm.NEC_DESKTOP_CRT, HardwareShellForm.TRINITRON_CRT -> 12f
        else -> 14f
    }
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.45f),
        topLeft = Offset(bezelRect.left - 2f, bezelRect.top - 1f),
        size = Size(bezelRect.width + 4f, bezelRect.height + 5f),
        cornerRadius = CornerRadius(lensRadius + 2f, lensRadius + 2f),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(p.bezelInner.scaleRgb(1.15f), p.bezelInner.scaleRgb(0.85f)),
            startY = bezelRect.top,
            endY = bezelRect.bottom,
        ),
        topLeft = Offset(bezelRect.left, bezelRect.top),
        size = Size(bezelRect.width, bezelRect.height),
        cornerRadius = CornerRadius(lensRadius, lensRadius),
    )

    val glintPath = Path().apply {
        moveTo(bezelRect.left + lensRadius, bezelRect.top)
        lineTo(bezelRect.left + bezelRect.width * 0.44f, bezelRect.top)
        lineTo(bezelRect.left + bezelRect.width * 0.15f, bezelRect.bottom)
        lineTo(bezelRect.left, bezelRect.bottom - lensRadius)
        close()
    }
    drawPath(glintPath, color = Color.White.copy(alpha = 0.045f))

    val rimStroke = if (p.form == HardwareShellForm.STORM_AURORA ||
        p.form == HardwareShellForm.NEC_DESKTOP_CRT ||
        p.form == HardwareShellForm.TRINITRON_CRT
    ) {
        if (isPreview) 1.6f else 2.2f
    } else {
        if (isPreview) 1.2f else 1.8f
    }
    if (p.form == HardwareShellForm.STORM_AURORA) {
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(p.accent.copy(alpha = 0.90f), p.secondaryTrim.copy(alpha = 0.90f))),
            topLeft = Offset(bezelRect.left, bezelRect.top),
            size = Size(bezelRect.width, bezelRect.height),
            cornerRadius = CornerRadius(lensRadius, lensRadius),
            style = Stroke(width = rimStroke),
        )
    } else {
        drawRoundRect(
            color = p.bezelOuter.copy(alpha = 0.72f),
            topLeft = Offset(bezelRect.left, bezelRect.top),
            size = Size(bezelRect.width, bezelRect.height),
            cornerRadius = CornerRadius(lensRadius, lensRadius),
            style = Stroke(width = rimStroke),
        )
    }

    // Pure geometric LED indicators & sleek accent trim (ZERO text)
    drawNecBezelIndicators(bezelRect, screenRect, padX, padBot, p, isPreview)
}

private fun DrawScope.drawNecHardwareAccents(
    w: Float,
    h: Float,
    bezelRect: Rect,
    p: SkinColors,
    isPreview: Boolean,
) {
    when (p.form) {
        HardwareShellForm.TURBOGRAFX_16 -> drawTurboGrafx16Sculpting(w, h, p, isPreview)
        HardwareShellForm.PC_ENGINE -> drawPcEngineSculpting(w, h, p, isPreview)
        HardwareShellForm.COREGRAFX -> drawCoreGrafxSculpting(w, p, isPreview)
        HardwareShellForm.TURBOEXPRESS -> drawTurboExpressSculpting(w, h, p, isPreview)
        HardwareShellForm.TURBODUO -> drawTurboDuoSculpting(w, h, p, isPreview)
        HardwareShellForm.SUPERGRAFX -> drawSuperGrafxSculpting(w, p, isPreview)
        HardwareShellForm.PCFX -> drawPcfxSculpting(w, h, p, isPreview)
        HardwareShellForm.NEC_DESKTOP_CRT -> drawNecDesktopCrtSculpting(w, h, p, isPreview)
        HardwareShellForm.TRINITRON_CRT -> drawTrinitronCrtSculpting(w, h, p, isPreview)
        HardwareShellForm.STORM_AURORA -> drawStormAuroraSculpting(w, h, bezelRect, p, isPreview)
    }
}

private fun DrawScope.drawTurboGrafx16Sculpting(w: Float, h: Float, p: SkinColors, isPreview: Boolean) {
    val ribStep = if (isPreview) 6f else 11f
    val louverH = if (isPreview) 7f else 15f
    var x = 14f
    while (x < w - 14f) {
        drawLine(Color.Black.copy(alpha = 0.45f), Offset(x, 4f), Offset(x, 4f + louverH), if (isPreview) 1.3f else 2.4f, StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.08f), Offset(x + 1.5f, 4f), Offset(x + 1.5f, 4f + louverH), 1f)
        x += ribStep
    }
    val stripeY = h - (if (isPreview) 5f else 11f)
    drawLine(p.accent.copy(alpha = 0.90f), Offset(14f, stripeY), Offset(w - 14f, stripeY), if (isPreview) 1.5f else 2.8f, StrokeCap.Round)
}

private fun DrawScope.drawPcEngineSculpting(w: Float, h: Float, p: SkinColors, isPreview: Boolean) {
    val slotW = w * 0.34f
    val slotH = if (isPreview) 4f else 8f
    drawRoundRect(Color.Black.copy(alpha = 0.48f), Offset((w - slotW) * 0.5f, 3f), Size(slotW, slotH), CornerRadius(2f, 2f))
    val bandY = if (isPreview) 9f else 18f
    drawLine(p.accent.copy(alpha = 0.85f), Offset(12f, bandY), Offset(12f + (if (isPreview) 24f else 62f), bandY), if (isPreview) 1.3f else 2.6f, StrokeCap.Round)
    drawLine(Color.Black.copy(alpha = 0.22f), Offset(10f, h - (if (isPreview) 6f else 14f)), Offset(w - 10f, h - (if (isPreview) 6f else 14f)), 1.4f)
}

private fun DrawScope.drawCoreGrafxSculpting(w: Float, p: SkinColors, isPreview: Boolean) {
    val slotW = w * 0.34f
    val slotH = if (isPreview) 4f else 8f
    drawRoundRect(Color.Black.copy(alpha = 0.50f), Offset((w - slotW) * 0.5f, 3f), Size(slotW, slotH), CornerRadius(2f, 2f))
    val bandY = if (isPreview) 9f else 17f
    drawLine(p.accent.copy(alpha = 0.88f), Offset(12f, bandY), Offset(12f + (if (isPreview) 28f else 68f), bandY), if (isPreview) 1.4f else 2.6f, StrokeCap.Round)
    drawLine(p.secondaryTrim.copy(alpha = 0.72f), Offset(w - 12f - (if (isPreview) 20f else 48f), bandY), Offset(w - 12f, bandY), if (isPreview) 1.2f else 2.2f, StrokeCap.Round)
}

private fun DrawScope.drawTurboExpressSculpting(w: Float, h: Float, p: SkinColors, isPreview: Boolean) {
    val spX = w - (if (isPreview) 24f else 54f)
    val spY = h - (if (isPreview) 10f else 22f)
    val oxStep = if (isPreview) 3.6f else 7.2f
    for (i in 0..4) {
        val ox = i * oxStep
        drawLine(
            color = Color.Black.copy(alpha = 0.62f),
            start = Offset(spX + ox, spY),
            end = Offset(spX + ox + (if (isPreview) 2.5f else 5.5f), spY + (if (isPreview) 5f else 11f)),
            strokeWidth = if (isPreview) 1.4f else 2.6f,
            cap = StrokeCap.Round,
        )
    }
    val gripY = h * 0.28f
    for (i in 0..3) {
        val y = gripY + i * (if (isPreview) 3.8f else 7.5f)
        drawLine(
            color = p.accent.copy(alpha = 0.45f),
            start = Offset(4f, y),
            end = Offset(4f + (if (isPreview) 6f else 12f), y),
            strokeWidth = if (isPreview) 1.2f else 2.2f,
            cap = StrokeCap.Round,
        )
    }
    // Right-edge portable TV tuner dial ridge
    val dialH = if (isPreview) 16f else 36f
    drawRoundRect(
        color = p.secondaryTrim.copy(alpha = 0.52f),
        topLeft = Offset(w - (if (isPreview) 4f else 8f), h * 0.34f),
        size = Size(if (isPreview) 2.5f else 5f, dialH),
        cornerRadius = CornerRadius(2f, 2f),
    )
}

private fun DrawScope.drawTurboDuoSculpting(w: Float, h: Float, p: SkinColors, isPreview: Boolean) {
    val r = if (isPreview) 13f else minOf(w, h) * 0.095f
    val cx = w - r - (if (isPreview) 7f else 16f)
    val cy = h - r - (if (isPreview) 5f else 12f)
    drawCircle(p.accent.copy(alpha = 0.38f), r, Offset(cx, cy), style = Stroke(if (isPreview) 1.3f else 2.4f))
    drawCircle(p.secondaryTrim.copy(alpha = 0.25f), r * 0.64f, Offset(cx, cy), style = Stroke(if (isPreview) 0.9f else 1.5f))
    drawCircle(Color.Black.copy(alpha = 0.35f), r * 0.16f, Offset(cx, cy))
}

private fun DrawScope.drawSuperGrafxSculpting(w: Float, p: SkinColors, isPreview: Boolean) {
    val y0 = if (isPreview) 10f else 22f
    val stepY = if (isPreview) 4.5f else 9f
    val finLen = if (isPreview) 10f else 24f
    for (i in 0..2) {
        val y = y0 + i * stepY
        drawLine(p.accent.copy(alpha = 0.72f), Offset(4f, y), Offset(4f + finLen, y - 2.5f), if (isPreview) 1.3f else 2.4f, StrokeCap.Round)
        drawLine(p.secondaryTrim.copy(alpha = 0.72f), Offset(w - 4f, y), Offset(w - 4f - finLen, y - 2.5f), if (isPreview) 1.3f else 2.4f, StrokeCap.Round)
    }
}

private fun DrawScope.drawPcfxSculpting(w: Float, h: Float, p: SkinColors, isPreview: Boolean) {
    val slotW = if (isPreview) 3.2f else 6.5f
    val padRight = if (isPreview) 5f else 12f
    drawRoundRect(
        color = p.accent.copy(alpha = 0.76f),
        topLeft = Offset(w - slotW - padRight, if (isPreview) 12f else 24f),
        size = Size(slotW, (h - (if (isPreview) 24f else 48f)).coerceAtLeast(12f)),
        cornerRadius = CornerRadius(2f, 2f),
    )
    for (i in 0..3) {
        val y = (if (isPreview) 14f else 28f) + i * (if (isPreview) 5f else 10f)
        drawLine(Color.Black.copy(alpha = 0.36f), Offset(6f, y), Offset(6f + (if (isPreview) 8f else 18f), y), if (isPreview) 1.3f else 2.2f, StrokeCap.Round)
    }
}

private fun DrawScope.drawNecDesktopCrtSculpting(w: Float, h: Float, p: SkinColors, isPreview: Boolean) {
    val fddW = if (isPreview) 26f else 64f
    val fddH = if (isPreview) 3.6f else 7f
    val fddX = w - fddW - (if (isPreview) 9f else 20f)
    val fddY = h - fddH - (if (isPreview) 4.5f else 10f)
    drawRoundRect(Color(0xFF0F1218).copy(alpha = 0.78f), Offset(fddX, fddY), Size(fddW, fddH), CornerRadius(1.5f, 1.5f))
    drawRect(p.accent.copy(alpha = 0.90f), Offset(fddX + fddW * 0.42f, fddY - 1f), Size(fddW * 0.16f, fddH + 2f))
    val grilleW = w * 0.44f
    val startX = (w - grilleW) * 0.5f
    var gx = startX
    while (gx < startX + grilleW) {
        drawLine(Color.Black.copy(alpha = 0.34f), Offset(gx, 4f), Offset(gx, if (isPreview) 7f else 11f), if (isPreview) 1.0f else 1.8f)
        gx += if (isPreview) 4.5f else 8.5f
    }
}

private fun DrawScope.drawTrinitronCrtSculpting(w: Float, h: Float, p: SkinColors, isPreview: Boolean) {
    val earW = if (isPreview) 4.5f else 10f
    val earTop = if (isPreview) 12f else 26f
    val earH = (h - earTop * 2f).coerceAtLeast(14f)
    drawRoundRect(p.secondaryTrim.copy(alpha = 0.65f), Offset(4f, earTop), Size(earW, earH), CornerRadius(2.5f, 2.5f))
    drawRoundRect(p.secondaryTrim.copy(alpha = 0.65f), Offset(w - 4f - earW, earTop), Size(earW, earH), CornerRadius(2.5f, 2.5f))
}

private fun DrawScope.drawStormAuroraSculpting(w: Float, h: Float, bezelRect: Rect, p: SkinColors, isPreview: Boolean) {
    val cl = if (isPreview) 11f else 24f
    val strokeW = if (isPreview) 1.8f else 3.2f
    val c1 = p.accent.copy(alpha = 0.92f)
    val c2 = p.secondaryTrim.copy(alpha = 0.85f)
    drawLine(c1, Offset(5f, 5f), Offset(5f + cl, 5f), strokeW, StrokeCap.Round)
    drawLine(c1, Offset(5f, 5f), Offset(5f, 5f + cl), strokeW, StrokeCap.Round)
    drawLine(c1, Offset(w - 5f - cl, 5f), Offset(w - 5f, 5f), strokeW, StrokeCap.Round)
    drawLine(c1, Offset(w - 5f, 5f), Offset(w - 5f, 5f + cl), strokeW, StrokeCap.Round)
    drawLine(
        brush = Brush.verticalGradient(listOf(Color.Transparent, c1, Color.Transparent)),
        start = Offset(3f, h * 0.14f),
        end = Offset(3f, h * 0.86f),
        strokeWidth = strokeW,
    )
    drawLine(
        brush = Brush.verticalGradient(listOf(Color.Transparent, c2, Color.Transparent)),
        start = Offset(w - 3f, h * 0.14f),
        end = Offset(w - 3f, h * 0.86f),
        strokeWidth = strokeW,
    )
    // Subtle corner accent ticks near bezel
    drawCircle(c1.copy(alpha = 0.35f), if (isPreview) 2f else 4f, Offset(bezelRect.right - 10f, bezelRect.top + 10f))
}

private fun DrawScope.drawTranslucentNecPcbInternals(w: Float, h: Float, screenRect: Rect, isPreview: Boolean) {
    val traceCol = Color(0xFFEBC65C).copy(alpha = 0.24f)
    val pcbFill = Color(0xFF104E38).copy(alpha = 0.26f)
    val chipFill = Color(0xFF0F1218).copy(alpha = 0.42f)

    val pcbTop = (screenRect.bottom + (if (isPreview) 12f else 26f)).coerceAtMost(h * 0.72f)
    drawRoundRect(pcbFill, Offset(8f, 8f), Size(w - 16f, (h - 16f).coerceAtLeast(10f)), CornerRadius(12f, 12f))

    val step = if (isPreview) 12f else 24f
    var tx = 12f
    while (tx < w - 12f) {
        drawLine(traceCol, Offset(tx, 6f), Offset(tx + 6f, if (isPreview) 14f else 26f), if (isPreview) 0.9f else 1.5f)
        drawCircle(traceCol, if (isPreview) 1.2f else 2.2f, Offset(tx + 6f, if (isPreview) 14f else 26f))
        tx += step
    }

    val chipSz = if (isPreview) 12f else 26f
    drawRoundRect(chipFill, Offset(12f, (pcbTop - chipSz).coerceAtLeast(10f)), Size(chipSz, chipSz), CornerRadius(3f, 3f))
}

private fun DrawScope.drawNecBezelIndicators(
    bezelRect: Rect,
    screenRect: Rect,
    padX: Float,
    padBot: Float,
    p: SkinColors,
    isPreview: Boolean,
) {
    val ledX = bezelRect.left + (if (isPreview) 5f else padX * 0.45f)
    val ledY = bezelRect.top + bezelRect.height * 0.34f
    val ledCol = p.powerLed
    drawCircle(ledCol.copy(alpha = 0.36f), if (isPreview) 4.2f else 9.2f, Offset(ledX, ledY))
    drawCircle(ledCol, if (isPreview) 1.9f else 4.0f, Offset(ledX, ledY))
    drawCircle(Color.White.copy(alpha = 0.65f), if (isPreview) 0.7f else 1.4f, Offset(ledX - 0.8f, ledY - 0.8f))

    if (p.hasDualActivityLed) {
        val busyY = ledY + (if (isPreview) 6f else 13f)
        drawCircle(p.accent.copy(alpha = 0.25f), if (isPreview) 2.5f else 5.2f, Offset(ledX, busyY))
        drawCircle(p.accent.copy(alpha = 0.85f), if (isPreview) 1.4f else 2.7f, Offset(ledX, busyY))
    }

    // Sleek geometric hardware accent bar on bottom bezel (ZERO text!)
    val barW = (bezelRect.width * 0.24f).coerceIn(if (isPreview) 18f else 48f, 140f)
    val barY = screenRect.bottom + padBot * 0.56f
    drawLine(
        brush = Brush.horizontalGradient(listOf(Color.Transparent, p.accent.copy(alpha = 0.72f), Color.Transparent)),
        start = Offset(bezelRect.center.x - barW * 0.5f, barY),
        end = Offset(bezelRect.center.x + barW * 0.5f, barY),
        strokeWidth = if (isPreview) 1.4f else 2.4f,
        cap = StrokeCap.Round,
    )
}

internal fun Color.scaleRgb(factor: Float): Color {
    val f = factor.coerceIn(0f, 1.5f)
    return Color(
        red = (red * f).coerceIn(0f, 1f),
        green = (green * f).coerceIn(0f, 1f),
        blue = (blue * f).coerceIn(0f, 1f),
        alpha = alpha,
    )
}

internal fun Color.mix(other: Color, t: Float): Color {
    val k = t.coerceIn(0f, 1f)
    return Color(
        red = red + (other.red - red) * k,
        green = green + (other.green - green) * k,
        blue = blue + (other.blue - blue) * k,
        alpha = alpha,
    )
}
