package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import ru.stormgames.grafx.NativeCore
import kotlin.math.roundToInt

@Composable
internal fun ConcaveCircleButton(
    label: String,
    center: Offset,
    radiusPx: Float,
    topColor: Color,
    bottomColor: Color,
    borderColor: Color,
    labelColor: Color,
    glowColor: Color,
    alpha: Float,
    pressed: Boolean,
    iconOverride: ImageVector? = null,
) {
    val density = LocalDensity.current
    val padPx = with(density) { 6.dp.toPx() }
    val boxR = radiusPx + padPx
    val boxDp = with(density) { (boxR * 2f).toDp() }
    val skirtDepthPx = with(density) { 4.4.dp.toPx() }.coerceAtMost(radiusPx * 0.20f)
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = 780f, dampingRatio = 0.72f),
        label = "circlePress_$label",
    )
    val normalStrokePx = with(density) { 1.4.dp.toPx() }
    val pressedStrokePx = with(density) { 2.5.dp.toPx() }
    val skirtDark = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.58f) }
    val skirtMid = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.34f) }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxR).roundToInt(), (center.y - boxR).roundToInt()) }
            .size(boxDp)
            .alpha(alpha)
            .drawBehind {
                val c = Offset(boxR, boxR)
                val capY = c.y + skirtDepthPx * 0.80f * pressAnim
                val capR = radiusPx * (1f - 0.032f * pressAnim)

                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xCC030509), Color(0x88070B12), Color.Transparent),
                        Offset(c.x, c.y + skirtDepthPx * 0.45f),
                        radiusPx + padPx * 0.85f,
                    ),
                    radius = radiusPx + padPx * 0.85f,
                    center = Offset(c.x, c.y + skirtDepthPx * 0.45f),
                )
                drawCircle(
                    color = lerp(Color.White.copy(alpha = 0.14f), glowColor.copy(alpha = 0.55f), pressAnim),
                    radius = radiusPx + 1.8f,
                    center = Offset(c.x, c.y + skirtDepthPx * 0.35f),
                    style = Stroke(width = 1.6f),
                )

                if (pressAnim > 0.01f) {
                    val glowR = radiusPx * (1.16f + 0.14f * pressAnim)
                    drawCircle(
                        Brush.radialGradient(listOf(glowColor.copy(alpha = 0.44f * pressAnim), Color.Transparent), Offset(c.x, capY), glowR),
                        glowR,
                        Offset(c.x, capY),
                    )
                }

                val baseSkirtY = c.y + skirtDepthPx * (1f - 0.12f * pressAnim)
                drawCircle(Color.Black.copy(alpha = 0.56f), capR * 1.01f, Offset(c.x, baseSkirtY + 2f))
                for (step in 3 downTo 1) {
                    val t = step / 3f
                    drawCircle(lerp(skirtMid, skirtDark, t), capR, Offset(c.x, capY + (baseSkirtY - capY) * t))
                }

                val capCenter = Offset(c.x, capY)
                drawCircle(
                    Brush.verticalGradient(listOf(lerp(topColor, Color.White, 0.18f), bottomColor), capY - capR, capY + capR),
                    capR,
                    capCenter,
                )
                val dishR = capR * 0.78f
                drawCircle(
                    Brush.verticalGradient(listOf(lerp(bottomColor, Color.Black, 0.24f), lerp(bottomColor, topColor, 0.65f)), capY - dishR, capY + dishR),
                    dishR,
                    capCenter,
                )
                drawArc(
                    color = lerp(Color.White.copy(alpha = 0.30f), glowColor.copy(alpha = 0.75f), pressAnim),
                    startAngle = 205f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = Offset(c.x - capR + 2.5f, capY - capR + 2.5f),
                    size = Size((capR - 2.5f) * 2f, (capR - 2.5f) * 2f),
                    style = Stroke(width = 2.0f, cap = StrokeCap.Round),
                )
                drawCircle(
                    lerp(borderColor.copy(alpha = 0.78f), glowColor, pressAnim),
                    capR - 0.8f,
                    capCenter,
                    style = Stroke(width = normalStrokePx + (pressedStrokePx - normalStrokePx) * pressAnim),
                )
                if (pressAnim > 0.01f) {
                    drawCircle(glowColor.copy(alpha = 0.42f * pressAnim), dishR, capCenter, style = Stroke(width = 1.6f))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                val s = 1f - 0.032f * pressAnim
                scaleX = s
                scaleY = s
                translationY = skirtDepthPx * 0.80f * pressAnim
            },
            contentAlignment = Alignment.Center,
        ) {
            if (iconOverride != null) {
                Icon(
                    imageVector = iconOverride,
                    contentDescription = label,
                    tint = labelColor,
                    modifier = Modifier.size(with(density) { (radiusPx * 0.82f).toDp() }),
                )
            } else {
                Text(
                    text = label,
                    color = labelColor,
                    fontFamily = SpaceGrotesk,
                    fontSize = remember(radiusPx, label, density.density) {
                        val baseSp = (radiusPx / density.density * 0.58f).coerceIn(15f, 26f)
                        when {
                            label.length >= 3 -> (baseSp * 0.72f).coerceAtLeast(12.5f).sp
                            label.length == 2 -> (baseSp * 0.84f).coerceAtLeast(13.5f).sp
                            else -> baseSp.sp
                        }
                    },
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun PillButton(
    label: String,
    center: Offset,
    widthPx: Float,
    heightPx: Float,
    bgColor: Color,
    borderColor: Color,
    labelColor: Color,
    glowColor: Color,
    alpha: Float,
    pressed: Boolean,
) {
    val density = LocalDensity.current
    val padPx = with(density) { 4.dp.toPx() }
    val boxW = widthPx + padPx * 2f
    val boxH = heightPx + padPx * 2f
    val wDp = with(density) { boxW.toDp() }
    val hDp = with(density) { boxH.toDp() }
    val skirtPx = with(density) { 2.6.dp.toPx() }.coerceAtMost(heightPx * 0.22f)
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = 780f, dampingRatio = 0.72f),
        label = "pillPress_$label",
    )
    val corner = remember(heightPx) { CornerRadius(heightPx * 0.5f, heightPx * 0.5f) }
    val normalStroke = with(density) { 1.2.dp.toPx() }
    val pressedStroke = with(density) { 2.2.dp.toPx() }
    val skirtDark = remember(bgColor) { lerp(bgColor, Color.Black, 0.58f) }
    val skirtMid = remember(bgColor) { lerp(bgColor, Color.Black, 0.34f) }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxW * 0.5f).roundToInt(), (center.y - boxH * 0.5f).roundToInt()) }
            .size(wDp, hDp)
            .alpha(alpha)
            .drawBehind {
                val capLeft = padPx
                val capTop = padPx + skirtPx * 0.80f * pressAnim
                val baseTop = padPx + skirtPx * (1f - 0.12f * pressAnim)

                drawRoundRect(
                    color = Color(0xCC030509),
                    topLeft = Offset(capLeft - 1.5f, padPx + skirtPx * 0.40f),
                    size = Size(widthPx + 3f, heightPx + skirtPx * 0.55f),
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = lerp(Color.White.copy(alpha = 0.12f), glowColor.copy(alpha = 0.45f), pressAnim),
                    topLeft = Offset(capLeft - 1.5f, padPx + skirtPx * 0.35f),
                    size = Size(widthPx + 3f, heightPx + skirtPx * 0.55f),
                    cornerRadius = corner,
                    style = Stroke(width = 1.4f),
                )
                if (pressAnim > 0.01f) {
                    val glowR = widthPx * 0.65f
                    drawCircle(
                        Brush.radialGradient(listOf(glowColor.copy(alpha = 0.40f * pressAnim), Color.Transparent), Offset(boxW * 0.5f, capTop + heightPx * 0.5f), glowR),
                        glowR,
                        Offset(boxW * 0.5f, capTop + heightPx * 0.5f),
                    )
                }
                drawRoundRect(Color.Black.copy(alpha = 0.54f), Offset(capLeft, baseTop + 1.5f), Size(widthPx, heightPx), corner)
                for (step in 3 downTo 1) {
                    val t = step / 3f
                    drawRoundRect(
                        color = lerp(skirtMid, skirtDark, t),
                        topLeft = Offset(capLeft, capTop + (baseTop - capTop) * t),
                        size = Size(widthPx, heightPx),
                        cornerRadius = corner,
                    )
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(lerp(bgColor, Color.White, 0.16f * (1f - pressAnim)), lerp(bgColor, glowColor, 0.42f * pressAnim)),
                        startY = capTop,
                        endY = capTop + heightPx,
                    ),
                    topLeft = Offset(capLeft, capTop),
                    size = Size(widthPx, heightPx),
                    cornerRadius = corner,
                )
                drawLine(
                    color = lerp(Color.White.copy(alpha = 0.24f), glowColor.copy(alpha = 0.65f), pressAnim),
                    start = Offset(capLeft + heightPx * 0.38f, capTop + 1.8f),
                    end = Offset(capLeft + widthPx - heightPx * 0.38f, capTop + 1.8f),
                    strokeWidth = 1.5f,
                    cap = StrokeCap.Round,
                )
                drawRoundRect(
                    color = lerp(borderColor.copy(alpha = 0.80f), glowColor, pressAnim),
                    topLeft = Offset(capLeft, capTop),
                    size = Size(widthPx, heightPx),
                    cornerRadius = corner,
                    style = Stroke(width = normalStroke + (pressedStroke - normalStroke) * pressAnim),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                val s = 1f - 0.032f * pressAnim
                scaleX = s
                scaleY = s
                translationY = skirtPx * 0.80f * pressAnim
            },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = if (pressed) Color.White else labelColor,
                fontFamily = SpaceGrotesk,
                fontSize = run {
                    val hDp = heightPx / density.density
                    val wDp = widthPx / density.density
                    minOf(hDp * 0.45f, (wDp - 8f) / (label.length.coerceAtLeast(1) * 0.66f)).coerceIn(10.5f, 14f).sp
                },
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun QuickPillToggleButton(
    label: String,
    center: Offset,
    widthPx: Float,
    heightPx: Float,
    bgColor: Color,
    borderColor: Color,
    labelColor: Color,
    glowColor: Color,
    alpha: Float,
    active: Boolean,
    icon: ImageVector? = null,
) {
    val density = LocalDensity.current
    val padPx = with(density) { 4.dp.toPx() }
    val boxW = widthPx + padPx * 2f
    val boxH = heightPx + padPx * 2f
    val wDp = with(density) { boxW.toDp() }
    val hDp = with(density) { boxH.toDp() }
    val skirtPx = with(density) { 2.6.dp.toPx() }.coerceAtMost(heightPx * 0.22f)
    val activeAnim by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = spring(stiffness = 780f, dampingRatio = 0.72f),
        label = "quickPillAnim_$label",
    )
    val corner = remember(heightPx) { CornerRadius(heightPx * 0.5f, heightPx * 0.5f) }
    val normalStroke = with(density) { 1.2.dp.toPx() }
    val pressedStroke = with(density) { 2.1.dp.toPx() }
    val skirtDark = remember(bgColor) { lerp(bgColor, Color.Black, 0.58f) }
    val skirtMid = remember(bgColor) { lerp(bgColor, Color.Black, 0.34f) }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxW * 0.5f).roundToInt(), (center.y - boxH * 0.5f).roundToInt()) }
            .size(wDp, hDp)
            .alpha(alpha)
            .drawBehind {
                val capLeft = padPx
                val capTop = padPx + skirtPx * 0.65f * activeAnim
                val baseTop = padPx + skirtPx * (1f - 0.10f * activeAnim)

                drawRoundRect(
                    color = Color(0xCC030509),
                    topLeft = Offset(capLeft - 1.5f, padPx + skirtPx * 0.40f),
                    size = Size(widthPx + 3f, heightPx + skirtPx * 0.55f),
                    cornerRadius = corner,
                )
                if (activeAnim > 0.01f) {
                    val glowR = widthPx * 0.62f
                    drawCircle(
                        Brush.radialGradient(listOf(glowColor.copy(alpha = 0.36f * activeAnim), Color.Transparent), Offset(boxW * 0.5f, capTop + heightPx * 0.5f), glowR),
                        glowR,
                        Offset(boxW * 0.5f, capTop + heightPx * 0.5f),
                    )
                }
                drawRoundRect(Color.Black.copy(alpha = 0.52f), Offset(capLeft, baseTop + 1.5f), Size(widthPx, heightPx), corner)
                for (step in 3 downTo 1) {
                    val t = step / 3f
                    drawRoundRect(lerp(skirtMid, skirtDark, t), Offset(capLeft, capTop + (baseTop - capTop) * t), Size(widthPx, heightPx), corner)
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(lerp(bgColor, Color.White, 0.14f * (1f - activeAnim)), lerp(bgColor, glowColor, 0.32f * activeAnim)),
                        startY = capTop,
                        endY = capTop + heightPx,
                    ),
                    topLeft = Offset(capLeft, capTop),
                    size = Size(widthPx, heightPx),
                    cornerRadius = corner,
                )
                drawLine(
                    color = lerp(Color.White.copy(alpha = 0.22f), glowColor.copy(alpha = 0.65f), activeAnim),
                    start = Offset(capLeft + heightPx * 0.38f, capTop + 1.8f),
                    end = Offset(capLeft + widthPx - heightPx * 0.38f, capTop + 1.8f),
                    strokeWidth = 1.4f,
                    cap = StrokeCap.Round,
                )
                drawRoundRect(
                    color = lerp(borderColor.copy(alpha = 0.70f), glowColor, activeAnim),
                    topLeft = Offset(capLeft, capTop),
                    size = Size(widthPx, heightPx),
                    cornerRadius = corner,
                    style = Stroke(width = normalStroke + (pressedStroke - normalStroke) * activeAnim),
                )
            }
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.graphicsLayer {
                val s = 1f - 0.025f * activeAnim
                scaleX = s
                scaleY = s
                translationY = skirtPx * 0.65f * activeAnim
            },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) glowColor else labelColor,
                    modifier = Modifier.size(with(density) { (heightPx * 0.44f).coerceIn(11f, 18f).toDp() }),
                )
            }
            Text(
                text = label,
                color = if (active) Color.White else labelColor,
                fontFamily = SpaceGrotesk,
                fontSize = run {
                    val hDp = heightPx / density.density
                    val wDp = widthPx / density.density
                    val iconReserve = if (icon != null) (hDp * 0.48f + 4f) else 0f
                    minOf(hDp * 0.42f, (wDp - 12f - iconReserve) / (label.length.coerceAtLeast(1) * 0.66f)).coerceIn(9.8f, 13f).sp
                },
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }
}

/**
 * Authentic NEC TurboPad 3-position Turbo switch (OFF / MED / HIGH) for T-II and T-I (GRAFX-061).
 */
@Composable
internal fun ThreePosTurboSwitchButton(
    label: String,
    level: Int,
    center: Offset,
    widthPx: Float,
    heightPx: Float,
    bgColor: Color,
    borderColor: Color,
    labelColor: Color,
    glowColor: Color,
    alpha: Float,
) {
    val density = LocalDensity.current
    val padPx = with(density) { 4.dp.toPx() }
    val boxW = widthPx + padPx * 2f
    val boxH = heightPx + padPx * 2f
    val wDp = with(density) { boxW.toDp() }
    val hDp = with(density) { boxH.toDp() }
    val skirtPx = with(density) { 2.6.dp.toPx() }.coerceAtMost(heightPx * 0.22f)
    val cornerPx = with(density) { 10.dp.toPx() }
    val corner = remember(cornerPx) { CornerRadius(cornerPx, cornerPx) }
    val activeAnim by animateFloatAsState(
        targetValue = if (level > 0) 1f else 0f,
        animationSpec = spring(stiffness = 780f, dampingRatio = 0.72f),
        label = "turboAnim_$label",
    )
    val levelColor = when (level) {
        NativeCore.TURBO_HIGH -> Color(0xFFEF4444)
        NativeCore.TURBO_MED -> Color(0xFFF59E0B)
        else -> borderColor.copy(alpha = 0.65f)
    }
    val modeSuffix = when (level) {
        NativeCore.TURBO_HIGH -> "HI"
        NativeCore.TURBO_MED -> "MD"
        else -> "OFF"
    }
    val skirtDark = remember(bgColor) { lerp(bgColor, Color.Black, 0.58f) }
    val skirtMid = remember(bgColor) { lerp(bgColor, Color.Black, 0.34f) }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxW * 0.5f).roundToInt(), (center.y - boxH * 0.5f).roundToInt()) }
            .size(wDp, hDp)
            .alpha(alpha)
            .drawBehind {
                val capLeft = padPx
                val capTop = padPx + skirtPx * 0.55f * activeAnim
                val baseTop = padPx + skirtPx * (1f - 0.10f * activeAnim)
                drawRoundRect(Color(0xCC030509), Offset(capLeft - 1.5f, padPx + skirtPx * 0.40f), Size(widthPx + 3f, heightPx + skirtPx * 0.55f), corner)
                if (level > 0) {
                    val glowR = widthPx * 0.60f
                    drawCircle(
                        Brush.radialGradient(listOf(levelColor.copy(alpha = 0.34f * activeAnim), Color.Transparent), Offset(boxW * 0.5f, capTop + heightPx * 0.5f), glowR),
                        glowR,
                        Offset(boxW * 0.5f, capTop + heightPx * 0.5f),
                    )
                }
                drawRoundRect(Color.Black.copy(alpha = 0.52f), Offset(capLeft, baseTop + 1.5f), Size(widthPx, heightPx), corner)
                for (step in 3 downTo 1) {
                    val t = step / 3f
                    drawRoundRect(lerp(skirtMid, skirtDark, t), Offset(capLeft, capTop + (baseTop - capTop) * t), Size(widthPx, heightPx), corner)
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(lerp(bgColor, Color.White, 0.14f), lerp(bgColor, levelColor, 0.28f * activeAnim)),
                        startY = capTop,
                        endY = capTop + heightPx,
                    ),
                    topLeft = Offset(capLeft, capTop),
                    size = Size(widthPx, heightPx),
                    cornerRadius = corner,
                )
                drawLine(
                    color = lerp(Color.White.copy(alpha = 0.22f), levelColor.copy(alpha = 0.70f), activeAnim),
                    start = Offset(capLeft + cornerPx * 0.6f, capTop + 1.8f),
                    end = Offset(capLeft + widthPx - cornerPx * 0.6f, capTop + 1.8f),
                    strokeWidth = 1.4f,
                    cap = StrokeCap.Round,
                )
                drawRoundRect(
                    color = if (level > 0) levelColor else borderColor.copy(alpha = 0.65f),
                    topLeft = Offset(capLeft, capTop),
                    size = Size(widthPx, heightPx),
                    cornerRadius = corner,
                    style = Stroke(width = if (level > 0) 2.0.dp.toPx() else 1.2.dp.toPx()),
                )
            }
            .padding(horizontal = 4.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.graphicsLayer {
                translationY = skirtPx * 0.55f * activeAnim
            },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "$label $modeSuffix",
                color = if (level > 0) Color.White else labelColor,
                fontFamily = SpaceGrotesk,
                fontSize = run {
                    val hDp = heightPx / density.density
                    val wDp = widthPx / density.density
                    val txtLen = "$label $modeSuffix".length.coerceAtLeast(1)
                    minOf(hDp * 0.37f, (wDp - 8f) / (txtLen * 0.64f)).coerceIn(9.5f, 12.5f).sp
                },
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (pip in 0..2) {
                    val lit = pip == level
                    val pipColor = when {
                        !lit -> Color.White.copy(alpha = 0.22f)
                        pip == 0 -> glowColor.copy(alpha = 0.70f)
                        pip == 1 -> Color(0xFFF59E0B)
                        else -> Color(0xFFEF4444)
                    }
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(pipColor),
                    )
                }
            }
        }
    }
}

/**
 * Authentic NEC PC-FX FX-PAD MODE 1 (A/B) & MODE 2 (A/B) slide switches (GRAFX-061).
 */
@Composable
internal fun FxModeSwitchButton(
    modeNumber: Int,
    positionB: Boolean,
    center: Offset,
    widthPx: Float,
    heightPx: Float,
    bgColor: Color,
    borderColor: Color,
    labelColor: Color,
    glowColor: Color,
    alpha: Float,
) {
    val density = LocalDensity.current
    val padPx = with(density) { 4.dp.toPx() }
    val boxW = widthPx + padPx * 2f
    val boxH = heightPx + padPx * 2f
    val wDp = with(density) { boxW.toDp() }
    val hDp = with(density) { boxH.toDp() }
    val skirtPx = with(density) { 2.6.dp.toPx() }.coerceAtMost(heightPx * 0.22f)
    val cornerPx = with(density) { 10.dp.toPx() }
    val corner = remember(cornerPx) { CornerRadius(cornerPx, cornerPx) }
    val activeAnim by animateFloatAsState(
        targetValue = if (positionB) 1f else 0f,
        animationSpec = spring(stiffness = 780f, dampingRatio = 0.72f),
        label = "fxModeAnim_$modeNumber",
    )
    val skirtDark = remember(bgColor) { lerp(bgColor, Color.Black, 0.58f) }
    val skirtMid = remember(bgColor) { lerp(bgColor, Color.Black, 0.34f) }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxW * 0.5f).roundToInt(), (center.y - boxH * 0.5f).roundToInt()) }
            .size(wDp, hDp)
            .alpha(alpha)
            .drawBehind {
                val capLeft = padPx
                val capTop = padPx + skirtPx * 0.55f * activeAnim
                val baseTop = padPx + skirtPx * (1f - 0.10f * activeAnim)
                drawRoundRect(Color(0xCC030509), Offset(capLeft - 1.5f, padPx + skirtPx * 0.40f), Size(widthPx + 3f, heightPx + skirtPx * 0.55f), corner)
                if (activeAnim > 0.01f) {
                    val glowR = widthPx * 0.60f
                    drawCircle(
                        Brush.radialGradient(listOf(glowColor.copy(alpha = 0.34f * activeAnim), Color.Transparent), Offset(boxW * 0.5f, capTop + heightPx * 0.5f), glowR),
                        glowR,
                        Offset(boxW * 0.5f, capTop + heightPx * 0.5f),
                    )
                }
                drawRoundRect(Color.Black.copy(alpha = 0.52f), Offset(capLeft, baseTop + 1.5f), Size(widthPx, heightPx), corner)
                for (step in 3 downTo 1) {
                    val t = step / 3f
                    drawRoundRect(lerp(skirtMid, skirtDark, t), Offset(capLeft, capTop + (baseTop - capTop) * t), Size(widthPx, heightPx), corner)
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(lerp(bgColor, Color.White, 0.14f), lerp(bgColor, glowColor, 0.28f * activeAnim)),
                        startY = capTop,
                        endY = capTop + heightPx,
                    ),
                    topLeft = Offset(capLeft, capTop),
                    size = Size(widthPx, heightPx),
                    cornerRadius = corner,
                )
                drawLine(
                    color = lerp(Color.White.copy(alpha = 0.22f), glowColor.copy(alpha = 0.70f), activeAnim),
                    start = Offset(capLeft + cornerPx * 0.6f, capTop + 1.8f),
                    end = Offset(capLeft + widthPx - cornerPx * 0.6f, capTop + 1.8f),
                    strokeWidth = 1.4f,
                    cap = StrokeCap.Round,
                )
                drawRoundRect(
                    color = lerp(borderColor.copy(alpha = 0.70f), glowColor, activeAnim),
                    topLeft = Offset(capLeft, capTop),
                    size = Size(widthPx, heightPx),
                    cornerRadius = corner,
                    style = Stroke(width = if (positionB) 2.0.dp.toPx() else 1.2.dp.toPx()),
                )
            }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "M$modeNumber:${if (positionB) "B" else "A"}",
            color = if (positionB) Color.White else labelColor,
            fontFamily = SpaceGrotesk,
            fontSize = run {
                val hDp = heightPx / density.density
                val wDp = widthPx / density.density
                minOf(hDp * 0.41f, (wDp - 8f) / (4f * 0.68f)).coerceIn(10f, 13.5f).sp
            },
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            modifier = Modifier.graphicsLayer {
                translationY = skirtPx * 0.55f * activeAnim
            },
        )
    }
}

@Composable
internal fun FloatingQuickActionButton(
    icon: ImageVector,
    contentDescription: String,
    center: Offset,
    radiusPx: Float,
    hotkeyStyle: String,
    bgColor: Color,
    borderColor: Color,
    tintColor: Color,
    glowColor: Color,
    alpha: Float,
    active: Boolean,
) {
    val density = LocalDensity.current
    val sizeDp = with(density) { (radiusPx * 2f).toDp() }
    val shape = OverlayCustomizationKit.resolveHotkeyShape(hotkeyStyle)
    val bgAnim by animateColorAsState(
        targetValue = if (active) glowColor.copy(alpha = 0.34f) else bgColor.copy(alpha = 0.84f),
        animationSpec = tween(220),
        label = "floatQkBg",
    )
    val borderAnim by animateColorAsState(
        targetValue = if (active) glowColor else borderColor.copy(alpha = 0.65f),
        animationSpec = tween(220),
        label = "floatQkBorder",
    )

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - radiusPx).roundToInt(), (center.y - radiusPx).roundToInt()) }
            .size(sizeDp)
            .alpha(alpha)
            .clip(shape)
            .background(bgAnim)
            .border(1.4.dp, borderAnim, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color.White else tintColor,
            modifier = Modifier.size(with(density) { (radiusPx * 0.96f).toDp() }),
        )
    }
}
