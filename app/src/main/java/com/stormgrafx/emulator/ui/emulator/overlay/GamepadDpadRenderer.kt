package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import ru.stormgames.grafx.NativeCore
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Mode 0: Canonical 3D Volumetric '+' Cross D-Pad (recessed cross socket housing,
 * 5-step extruded skirt, 4 per-direction spring animations, and 3D rocking top cap).
 */
@Composable
internal fun Modern3DDpad(
    center: Offset,
    radiusPx: Float,
    style: GrafxButtonStyle,
    dpadStyle: String = "sculpted",
    alpha: Float,
    activeMask: Int,
) {
    val density = LocalDensity.current
    val up = (activeMask and NativeCore.KEY_UP) != 0
    val down = (activeMask and NativeCore.KEY_DOWN) != 0
    val left = (activeMask and NativeCore.KEY_LEFT) != 0
    val right = (activeMask and NativeCore.KEY_RIGHT) != 0

    val dpadSpring = remember { spring<Float>(stiffness = 780f, dampingRatio = 0.72f) }
    val upAnim by animateFloatAsState(if (up) 1f else 0f, dpadSpring, label = "dpadUp")
    val downAnim by animateFloatAsState(if (down) 1f else 0f, dpadSpring, label = "dpadDown")
    val leftAnim by animateFloatAsState(if (left) 1f else 0f, dpadSpring, label = "dpadLeft")
    val rightAnim by animateFloatAsState(if (right) 1f else 0f, dpadSpring, label = "dpadRight")

    val resolvedStyle = remember(dpadStyle) {
        when (dpadStyle.trim().lowercase()) {
            "classic" -> "classic"
            else -> "sculpted"
        }
    }
    val skirtDepthPx = with(density) { 5.5.dp.toPx() }
    val armWidth = radiusPx * 0.56f
    val armLen = radiusPx * 1.80f
    val outerCornerR = armWidth * 0.21f
    val innerFilletR = armWidth * 0.16f
    val bevelInsetPx = with(density) { 2.8.dp.toPx() }
    val boxHalf = radiusPx * 1.18f
    val boxDp = with(density) { (boxHalf * 2f).toDp() }
    val normalStrokePx = with(density) { 1.4.dp.toPx() }
    val pressedStrokePx = with(density) { 2.3.dp.toPx() }

    val crossPathLocal = remember(boxHalf, armWidth, armLen, outerCornerR, innerFilletR) {
        buildUnifiedCrossPath(boxHalf, boxHalf, armWidth, armLen, outerCornerR, innerFilletR)
    }
    val innerCrossPathLocal = remember(boxHalf, armWidth, armLen, outerCornerR, innerFilletR, bevelInsetPx) {
        buildUnifiedCrossPath(
            cx = boxHalf,
            cy = boxHalf,
            armWidth = (armWidth - bevelInsetPx * 2f).coerceAtLeast(8f),
            armLen = (armLen - bevelInsetPx * 2f).coerceAtLeast(16f),
            outerCornerRadius = (outerCornerR - bevelInsetPx * 0.4f).coerceAtLeast(1f),
            innerFilletRadius = (innerFilletR + bevelInsetPx * 0.3f).coerceAtLeast(1f),
        )
    }

    Box(modifier = Modifier.fillMaxSize().alpha(alpha)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val tiltX = rightAnim - leftAnim
            val tiltY = downAnim - upAnim
            val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)

            drawCrossSocketHousing(center, armWidth, armLen, outerCornerR, innerFilletR, style, press)

            if (resolvedStyle == "classic") {
                val shadowPath = buildUnifiedCrossPath(
                    center.x - tiltX * 2f,
                    center.y + 3.2f * (1f - 0.4f * press) - tiltY * 1.5f,
                    armWidth, armLen, outerCornerR, innerFilletR,
                )
                drawPath(shadowPath, Color.Black.copy(alpha = 0.52f))
            } else {
                val capAnchor = Offset(
                    center.x + tiltX * skirtDepthPx * 0.14f,
                    center.y + press * skirtDepthPx * 0.36f + tiltY * skirtDepthPx * 0.22f,
                )
                val skirtBase = Offset(
                    center.x - tiltX * skirtDepthPx * 0.24f,
                    center.y + skirtDepthPx * (1f - 0.30f * downAnim + 0.22f * upAnim),
                )
                val skirtDark = lerp(style.dpadBgBottom, Color.Black, 0.62f)
                val skirtMid = lerp(style.dpadBgBottom, Color.Black, 0.38f)

                drawPath(buildUnifiedCrossPath(skirtBase.x, skirtBase.y + 3f, armWidth, armLen, outerCornerR, innerFilletR), Color.Black.copy(alpha = 0.56f))
                for (step in 5 downTo 1) {
                    val t = step / 5f
                    val lx = skirtBase.x + (capAnchor.x - skirtBase.x) * (1f - t)
                    val ly = skirtBase.y + (capAnchor.y - skirtBase.y) * (1f - t)
                    drawPath(buildUnifiedCrossPath(lx, ly, armWidth, armLen, outerCornerR, innerFilletR), lerp(skirtMid, skirtDark, t))
                }
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset((center.x - boxHalf).roundToInt(), (center.y - boxHalf).roundToInt()) }
                .size(boxDp)
                .graphicsLayer {
                    val tiltX = rightAnim - leftAnim
                    val tiltY = downAnim - upAnim
                    val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)
                    if (resolvedStyle == "classic") {
                        val s = 1f - 0.020f * press
                        scaleX = s
                        scaleY = s
                        translationY = 2.0f * press
                    } else {
                        rotationX = -tiltY * 8.5f
                        rotationY = tiltX * 8.5f
                        cameraDistance = 28f * density.density
                        scaleX = 1f - 0.015f * press
                        scaleY = 1f - 0.015f * press
                        translationX = tiltX * skirtDepthPx * 0.14f
                        translationY = press * skirtDepthPx * 0.36f + tiltY * skirtDepthPx * 0.22f
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(boxHalf, boxHalf)
                val tiltX = rightAnim - leftAnim
                val tiltY = downAnim - upAnim
                val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)
                val strokeW = normalStrokePx + (pressedStrokePx - normalStrokePx) * press
                when (resolvedStyle) {
                    "classic" -> drawClassicCrossCap(c, crossPathLocal, armWidth, armLen, style, upAnim, downAnim, leftAnim, rightAnim, press, strokeW)
                    else -> drawSculptedCrossCap(c, crossPathLocal, innerCrossPathLocal, armWidth, armLen, style, upAnim, downAnim, leftAnim, rightAnim, tiltX, tiltY, press, strokeW)
                }
            }
        }
    }
}

/**
 * Mode 1: Virtual Analog Stick (also used for Right Stick).
 */
@Composable
internal fun ModernAnalogStick(
    center: Offset,
    radiusPx: Float,
    style: GrafxButtonStyle,
    stickStyle: String = "classic",
    alpha: Float,
    activeMask: Int,
    displacementX: Float,
    displacementY: Float,
    isActive: Boolean,
) {
    val density = LocalDensity.current
    val sizeDp = with(density) { (radiusPx * 2.16f).toDp() }
    val halfExtent = radiusPx * 1.08f
    val springSpec = spring<Float>(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)
    val smoothX by animateFloatAsState(if (isActive) displacementX else 0f, animationSpec = springSpec, label = "stickX")
    val smoothY by animateFloatAsState(if (isActive) displacementY else 0f, animationSpec = springSpec, label = "stickY")
    val activeGlow by animateFloatAsState(
        targetValue = if (isActive || activeMask != 0) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
        label = "stickGlow",
    )

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - halfExtent).roundToInt(), (center.y - halfExtent).roundToInt()) }
            .size(sizeDp)
            .alpha(alpha),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val baseR = radiusPx * 0.95f
            val maxTravel = baseR * 0.52f
            val knobX = cx + smoothX * maxTravel
            val knobY = cy + smoothY * maxTravel
            val knobR = baseR * 0.44f

            when (stickStyle.lowercase()) {
                "arcade_octo" -> {
                    val octo = Path().apply {
                        for (i in 0 until 8) {
                            val a = (PI / 8.0 + i * PI / 4.0)
                            val px = cx + baseR * cos(a).toFloat()
                            val py = cy + baseR * sin(a).toFloat()
                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        close()
                    }
                    drawPath(octo, color = Color(0xFF0A0D16).copy(alpha = 0.86f))
                    drawPath(
                        octo,
                        color = if (activeGlow > 0.05f) style.glow.copy(alpha = 0.45f + 0.45f * activeGlow) else style.dpadBorder.copy(alpha = 0.65f),
                        style = Stroke(width = 2.6f, join = StrokeJoin.Round),
                    )
                }
                "minimal_dot" -> {
                    drawCircle(
                        color = style.dpadBorder.copy(alpha = 0.30f + 0.35f * activeGlow),
                        radius = baseR * 0.90f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.0f),
                    )
                }
                else -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF06080F), Color(0xFF141824), Color(0xFF1E2436)),
                            center = Offset(cx, cy),
                            radius = baseR,
                        ),
                        radius = baseR,
                        center = Offset(cx, cy),
                    )
                    val ringStroke = if (stickStyle.equals("neon_ring", ignoreCase = true)) 3.4f else 2.2f
                    drawCircle(
                        color = if (activeGlow > 0.05f || stickStyle.equals("neon_ring", ignoreCase = true)) {
                            style.glow.copy(alpha = 0.42f + 0.50f * activeGlow)
                        } else {
                            style.dpadBorder.copy(alpha = 0.58f)
                        },
                        radius = baseR * 0.98f,
                        center = Offset(cx, cy),
                        style = Stroke(width = ringStroke),
                    )
                }
            }

            // Direction cardinal ticks
            val dirs = listOf(0f to -1f, 0f to 1f, -1f to 0f, 1f to 0f)
            dirs.forEach { (dx, dy) ->
                val tx = cx + dx * baseR * 0.78f
                val ty = cy + dy * baseR * 0.78f
                drawCircle(
                    color = style.labelColor.copy(alpha = 0.24f),
                    radius = (baseR * 0.045f).coerceIn(2f, 4f),
                    center = Offset(tx, ty),
                )
            }

            // Stem line
            if (isActive && (smoothX * smoothX + smoothY * smoothY) > 0.01f) {
                drawLine(
                    color = style.glow.copy(alpha = 0.55f),
                    start = Offset(cx, cy),
                    end = Offset(knobX, knobY),
                    strokeWidth = knobR * 0.34f,
                    cap = StrokeCap.Round,
                )
            }

            // Knob drop shadow + 3D cap
            drawCircle(
                color = Color.Black.copy(alpha = 0.45f),
                radius = knobR * 1.04f,
                center = Offset(knobX, knobY + knobR * 0.14f),
            )
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(style.dpadBgTop, style.dpadBgBottom),
                    startY = knobY - knobR,
                    endY = knobY + knobR,
                ),
                radius = knobR,
                center = Offset(knobX, knobY),
            )
            drawCircle(
                color = if (activeGlow > 0.05f) style.glow.copy(alpha = 0.85f) else style.dpadBorder.copy(alpha = 0.75f),
                radius = knobR,
                center = Offset(knobX, knobY),
                style = Stroke(width = 2.0f),
            )
            // Concave thumb rim
            drawCircle(
                color = if (stickStyle.equals("tactile_concave", ignoreCase = true)) {
                    Color.Black.copy(alpha = 0.32f)
                } else {
                    Color.White.copy(alpha = 0.16f)
                },
                radius = knobR * 0.62f,
                center = Offset(knobX, knobY),
                style = Stroke(width = if (stickStyle.equals("tactile_concave", ignoreCase = true)) 2.4f else 1.4f),
            )
        }
    }
}

/**
 * Mode 2: Invisible Floating Analog Stick.
 * Completely invisible at rest; materializes smoothly wherever the thumb touches in the control half!
 */
@Composable
internal fun FloatingInvisibleAnalogStick(
    anchor: Offset?,
    radiusPx: Float,
    style: GrafxButtonStyle,
    alpha: Float,
    displacementX: Float,
    displacementY: Float,
) {
    if (anchor == null) return
    val density = LocalDensity.current
    val extent = radiusPx * 1.08f
    val sizeDp = with(density) { (extent * 2f).toDp() }
    Box(
        modifier = Modifier
            .offset { IntOffset((anchor.x - extent).roundToInt(), (anchor.y - extent).roundToInt()) }
            .size(sizeDp)
            .alpha((alpha * 0.85f).coerceIn(0.25f, 0.90f)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val baseR = radiusPx * 0.88f
            val maxTravel = baseR * 0.54f
            val knobX = cx + displacementX * maxTravel
            val knobY = cy + displacementY * maxTravel
            val knobR = baseR * 0.42f

            drawCircle(
                color = Color(0xFF0A0E1A).copy(alpha = 0.34f),
                radius = baseR,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = style.glow.copy(alpha = 0.58f),
                radius = baseR,
                center = Offset(cx, cy),
                style = Stroke(width = 2.2f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(style.glow.copy(alpha = 0.72f), style.dpadBgBottom.copy(alpha = 0.82f)),
                    center = Offset(knobX, knobY),
                    radius = knobR,
                ),
                radius = knobR,
                center = Offset(knobX, knobY),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.50f),
                radius = knobR,
                center = Offset(knobX, knobY),
                style = Stroke(width = 1.6f),
            )
        }
    }
}
