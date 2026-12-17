package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp

/**
 * Recessed '+' cross D-Pad vector helpers (STORM Gold Standard):
 * - Crisp pure cross-shaped socket housing (ZERO circular Sega disc ring!).
 * - Depth-inset press animation with zero skew distortion.
 * - Supports "sculpted" (tactile dual-bevel) and "classic" (crisp matte NEC cross) variants.
 */
internal fun buildUnifiedCrossPath(
    cx: Float,
    cy: Float,
    armLen: Float,
    armHalfW: Float,
    tipRadius: Float,
    innerRadius: Float,
): Path {
    val tr = tipRadius.coerceIn(1f, armHalfW * 0.45f)
    val ir = innerRadius.coerceIn(1f, (armLen - armHalfW).coerceAtLeast(2f) * 0.42f)
    return Path().apply {
        moveTo(cx - armHalfW + tr, cy - armLen)
        lineTo(cx + armHalfW - tr, cy - armLen)
        quadraticTo(cx + armHalfW, cy - armLen, cx + armHalfW, cy - armLen + tr)
        lineTo(cx + armHalfW, cy - armHalfW - ir)
        quadraticTo(cx + armHalfW, cy - armHalfW, cx + armHalfW + ir, cy - armHalfW)
        lineTo(cx + armLen - tr, cy - armHalfW)
        quadraticTo(cx + armLen, cy - armHalfW, cx + armLen, cy - armHalfW + tr)
        lineTo(cx + armLen, cy + armHalfW - tr)
        quadraticTo(cx + armLen, cy + armHalfW, cx + armLen - tr, cy + armHalfW)
        lineTo(cx + armHalfW + ir, cy + armHalfW)
        quadraticTo(cx + armHalfW, cy + armHalfW, cx + armHalfW, cy + armHalfW + ir)
        lineTo(cx + armHalfW, cy + armLen - tr)
        quadraticTo(cx + armHalfW, cy + armLen, cx + armHalfW - tr, cy + armLen)
        lineTo(cx - armHalfW + tr, cy + armLen)
        quadraticTo(cx - armHalfW, cy + armLen, cx - armHalfW, cy + armLen - tr)
        lineTo(cx - armHalfW, cy + armHalfW + ir)
        quadraticTo(cx - armHalfW, cy + armHalfW, cx - armHalfW - ir, cy + armHalfW)
        lineTo(cx - armLen + tr, cy + armHalfW)
        quadraticTo(cx - armLen, cy + armHalfW, cx - armLen, cy + armHalfW - tr)
        lineTo(cx - armLen, cy - armHalfW + tr)
        quadraticTo(cx - armLen, cy - armHalfW, cx - armLen + tr, cy - armHalfW)
        lineTo(cx - armHalfW - ir, cy - armHalfW)
        quadraticTo(cx - armHalfW, cy - armHalfW, cx - armHalfW, cy - armHalfW - ir)
        lineTo(cx - armHalfW, cy - armLen + tr)
        quadraticTo(cx - armHalfW, cy - armLen, cx - armHalfW + tr, cy - armLen)
        close()
    }
}

internal fun DrawScope.drawRecessedCrossSocket(
    cx: Float,
    cy: Float,
    armLen: Float,
    armHalfW: Float,
    borderColor: Color,
    glowColor: Color,
    anyPressed: Boolean,
) {
    // Pure cross-shaped recessed housing (ZERO circular outer disc ring!)
    val socketLen = armLen * 1.075f
    val socketHalfW = armHalfW * 1.15f
    val socketPath = buildUnifiedCrossPath(
        cx = cx,
        cy = cy,
        armLen = socketLen,
        armHalfW = socketHalfW,
        tipRadius = socketHalfW * 0.28f,
        innerRadius = socketHalfW * 0.24f,
    )
    val shadowPath = buildUnifiedCrossPath(
        cx = cx,
        cy = cy + armLen * 0.045f,
        armLen = socketLen * 1.01f,
        armHalfW = socketHalfW * 1.02f,
        tipRadius = socketHalfW * 0.28f,
        innerRadius = socketHalfW * 0.24f,
    )
    drawPath(shadowPath, color = Color.Black.copy(alpha = 0.42f))
    drawPath(
        path = socketPath,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF070910), Color(0xFF151924)),
            startY = cy - socketLen,
            endY = cy + socketLen,
        ),
    )
    drawPath(
        path = socketPath,
        color = if (anyPressed) glowColor.copy(alpha = 0.62f) else borderColor.copy(alpha = 0.48f),
        style = Stroke(width = (armHalfW * 0.095f).coerceIn(1.6f, 3.2f), join = StrokeJoin.Round),
    )
}

internal fun DrawScope.drawRecessedCrossCap(
    cx: Float,
    cy: Float,
    armLen: Float,
    armHalfW: Float,
    style: GrafxButtonStyle,
    dpadStyle: String,
    upAnim: Float,
    downAnim: Float,
    leftAnim: Float,
    rightAnim: Float,
) {
    val classic = dpadStyle.equals("classic", ignoreCase = true)
    // Pure tactile inset shift (zero skew!)
    val insetShift = armLen * 0.022f
    val shiftX = (rightAnim - leftAnim) * insetShift
    val shiftY = (downAnim - upAnim) * insetShift
    val capCx = cx + shiftX
    val capCy = cy + shiftY

    val capPath = buildUnifiedCrossPath(
        cx = capCx,
        cy = capCy,
        armLen = armLen,
        armHalfW = armHalfW,
        tipRadius = armHalfW * (if (classic) 0.18f else 0.26f),
        innerRadius = armHalfW * (if (classic) 0.16f else 0.22f),
    )

    // Base raised cap bevel shadow
    val bevelPath = buildUnifiedCrossPath(
        cx = capCx,
        cy = capCy + armLen * 0.04f,
        armLen = armLen,
        armHalfW = armHalfW,
        tipRadius = armHalfW * 0.24f,
        innerRadius = armHalfW * 0.20f,
    )
    drawPath(bevelPath, color = Color.Black.copy(alpha = 0.50f))

    // Main cross body
    drawPath(
        path = capPath,
        brush = Brush.verticalGradient(
            colors = listOf(style.dpadBgTop, style.dpadBgBottom),
            startY = capCy - armLen,
            endY = capCy + armLen,
        ),
    )

    // Subtle crisp top specular bevel
    drawPath(
        path = capPath,
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = if (classic) 0.16f else 0.24f), Color.Transparent),
            startY = capCy - armLen,
            endY = capCy + armLen * 0.25f,
        ),
        style = Stroke(width = (armHalfW * 0.08f).coerceIn(1.2f, 2.4f), join = StrokeJoin.Round),
    )

    // Per-arm depth-inset depression + active glow chevron
    drawDpadArmInset(capCx, capCy - armLen * 0.62f, armLen, armHalfW, 0f, -1f, upAnim, style.glow, style.labelColor)
    drawDpadArmInset(capCx, capCy + armLen * 0.62f, armLen, armHalfW, 0f, 1f, downAnim, style.glow, style.labelColor)
    drawDpadArmInset(capCx - armLen * 0.62f, capCy, armLen, armHalfW, -1f, 0f, leftAnim, style.glow, style.labelColor)
    drawDpadArmInset(capCx + armLen * 0.62f, capCy, armLen, armHalfW, 1f, 0f, rightAnim, style.glow, style.labelColor)

    // Central concave thumb pivot dimple (subtle tactile depression inside the cross center)
    val pivotR = armHalfW * (if (classic) 0.44f else 0.56f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.Black.copy(alpha = 0.36f), Color.Black.copy(alpha = 0.08f), Color.Transparent),
            center = Offset(capCx, capCy),
            radius = pivotR,
        ),
        radius = pivotR,
        center = Offset(capCx, capCy),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.08f),
        radius = pivotR * 0.92f,
        center = Offset(capCx, capCy),
        style = Stroke(width = 1.2f),
    )
}

private fun DrawScope.drawDpadArmInset(
    armCx: Float,
    armCy: Float,
    armLen: Float,
    armHalfW: Float,
    dirX: Float,
    dirY: Float,
    anim: Float,
    glow: Color,
    labelColor: Color,
) {
    val isHoriz = dirX != 0f
    val padW = if (isHoriz) armLen * 0.52f else armHalfW * 1.46f
    val padH = if (isHoriz) armHalfW * 1.46f else armLen * 0.52f
    if (anim > 0.02f) {
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.44f * anim), Color.Black.copy(alpha = 0.32f * anim), Color.Transparent),
                center = Offset(armCx, armCy),
                radius = maxOf(padW, padH) * 0.65f,
            ),
            topLeft = Offset(armCx - padW * 0.5f, armCy - padH * 0.5f),
            size = Size(padW, padH),
            cornerRadius = CornerRadius(armHalfW * 0.25f, armHalfW * 0.25f),
        )
    }

    // Molded directional chevron arrow
    val chev = armHalfW * 0.42f
    val tipX = armCx + dirX * chev * 0.55f
    val tipY = armCy + dirY * chev * 0.55f
    val baseX = armCx - dirX * chev * 0.40f
    val baseY = armCy - dirY * chev * 0.40f
    val perpX = -dirY
    val perpY = dirX

    val chevPath = Path().apply {
        moveTo(baseX + perpX * chev * 0.65f, baseY + perpY * chev * 0.65f)
        lineTo(tipX, tipY)
        lineTo(baseX - perpX * chev * 0.65f, baseY - perpY * chev * 0.65f)
    }
    val arrowCol = lerp(labelColor.copy(alpha = 0.46f), glow, anim)
    drawPath(
        path = chevPath,
        color = arrowCol,
        style = Stroke(
            width = (armHalfW * 0.13f).coerceIn(2.0f, 3.8f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        ),
    )
    // Tactile grip ribs near tip
    val ribDist = chev * 0.78f
    val ribLen = armHalfW * 0.34f
    val rx = armCx + dirX * ribDist
    val ry = armCy + dirY * ribDist
    drawLine(
        color = Color.Black.copy(alpha = 0.28f),
        start = Offset(rx - perpX * ribLen, ry - perpY * ribLen),
        end = Offset(rx + perpX * ribLen, ry + perpY * ribLen),
        strokeWidth = 1.6f,
        cap = StrokeCap.Round,
    )
}
