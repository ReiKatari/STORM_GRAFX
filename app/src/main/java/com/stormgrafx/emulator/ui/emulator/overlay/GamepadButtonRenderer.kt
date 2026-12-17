package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.ui.theme.WatermelonMono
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
    val sizeDp = with(density) { (radiusPx * 2.10f).toDp() }
    val halfExtent = radiusPx * 1.05f
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessHigh),
        label = "btnScale",
    )

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - halfExtent).roundToInt(), (center.y - halfExtent).roundToInt()) }
            .size(sizeDp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .alpha(alpha),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = radiusPx * 0.96f

            if (pressed) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = r * 1.12f,
                    ),
                    radius = r * 1.12f,
                    center = Offset(cx, cy),
                )
            }

            // Outer recessed well shadow
            drawCircle(
                color = Color.Black.copy(alpha = 0.45f),
                radius = r * 1.01f,
                center = Offset(cx, cy + r * 0.08f),
            )
            // Main 3D concave cap
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(topColor, bottomColor),
                    startY = cy - r,
                    endY = cy + r,
                ),
                radius = r,
                center = Offset(cx, cy),
            )
            // Inner concave dimple
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = if (pressed) 0.28f else 0.16f),
                        Color.White.copy(alpha = 0.10f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = r * 0.78f,
                ),
                radius = r * 0.78f,
                center = Offset(cx, cy),
            )
            // Crisp rim stroke
            drawCircle(
                color = if (pressed) glowColor else borderColor.copy(alpha = 0.85f),
                radius = r * 0.98f,
                center = Offset(cx, cy),
                style = Stroke(width = if (pressed) 2.8f else 2.0f),
            )
        }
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
                fontFamily = WatermelonMono,
                fontSize = with(density) { (radiusPx * (if (label.length >= 3) 0.42f else 0.52f)).coerceIn(11f, 26f).toSp() },
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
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
    val wDp = with(density) { widthPx.toDp() }
    val hDp = with(density) { heightPx.toDp() }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessHigh),
        label = "pillScale",
    )
    val shape = RoundedCornerShape(999.dp)
    val bgAnim by animateColorAsState(
        targetValue = if (pressed) glowColor.copy(alpha = 0.85f) else bgColor,
        animationSpec = tween(140),
        label = "pillBg",
    )

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - widthPx * 0.5f).roundToInt(), (center.y - heightPx * 0.5f).roundToInt()) }
            .size(wDp, hDp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(alpha)
            .clip(shape)
            .background(bgAnim)
            .border(1.4.dp, if (pressed) Color.White else borderColor.copy(alpha = 0.72f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (pressed) Color(0xFF060912) else labelColor,
            fontFamily = WatermelonMono,
            fontSize = with(density) { (heightPx * 0.34f).coerceIn(9.5f, 14f).toSp() },
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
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
    val wDp = with(density) { widthPx.toDp() }
    val hDp = with(density) { heightPx.toDp() }
    val shape = RoundedCornerShape(999.dp)
    val bgAnim by animateColorAsState(
        targetValue = if (active) glowColor.copy(alpha = 0.32f) else bgColor.copy(alpha = 0.86f),
        animationSpec = tween(220),
        label = "quickPillBg",
    )
    val borderAnim by animateColorAsState(
        targetValue = if (active) glowColor else borderColor.copy(alpha = 0.65f),
        animationSpec = tween(220),
        label = "quickPillBorder",
    )

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - widthPx * 0.5f).roundToInt(), (center.y - heightPx * 0.5f).roundToInt()) }
            .size(wDp, hDp)
            .alpha(alpha)
            .clip(shape)
            .background(bgAnim)
            .border(1.4.dp, borderAnim, shape)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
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
                fontFamily = WatermelonMono,
                fontSize = with(density) { (heightPx * 0.32f).coerceIn(8.5f, 13f).toSp() },
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }
}

/**
 * Authentic NEC TurboPad 3-position Turbo switch (OFF / MED / HIGH) for T-II and T-I (GRAFX-061).
 * Visual 3-pip hardware slider indicator:
 *   level 0 = OFF (dim)
 *   level 1 = MED (amber LED)
 *   level 2 = HIGH (crimson/glow LED)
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
    val wDp = with(density) { widthPx.toDp() }
    val hDp = with(density) { heightPx.toDp() }
    val shape = RoundedCornerShape(10.dp)
    val levelColor = when (level) {
        NativeCore.TURBO_HIGH -> Color(0xFFEF4444)
        NativeCore.TURBO_MED -> Color(0xFFF59E0B)
        else -> borderColor.copy(alpha = 0.65f)
    }
    val bgAnim by animateColorAsState(
        targetValue = when (level) {
            NativeCore.TURBO_HIGH -> Color(0xFFEF4444).copy(alpha = 0.28f)
            NativeCore.TURBO_MED -> Color(0xFFF59E0B).copy(alpha = 0.24f)
            else -> bgColor.copy(alpha = 0.88f)
        },
        animationSpec = tween(220),
        label = "turboBg",
    )
    val modeSuffix = when (level) {
        NativeCore.TURBO_HIGH -> "HI"
        NativeCore.TURBO_MED -> "MD"
        else -> "OFF"
    }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - widthPx * 0.5f).roundToInt(), (center.y - heightPx * 0.5f).roundToInt()) }
            .size(wDp, hDp)
            .alpha(alpha)
            .clip(shape)
            .background(bgAnim)
            .border(1.4.dp, if (level > 0) levelColor else borderColor.copy(alpha = 0.60f), shape)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "$label $modeSuffix",
                color = if (level > 0) Color.White else labelColor,
                fontFamily = WatermelonMono,
                fontSize = with(density) { (heightPx * 0.26f).coerceIn(8.0f, 11.5f).toSp() },
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
            // 3-position indicator pips (OFF / MED / HIGH)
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
    val wDp = with(density) { widthPx.toDp() }
    val hDp = with(density) { heightPx.toDp() }
    val shape = RoundedCornerShape(10.dp)
    val accent = if (positionB) glowColor else borderColor.copy(alpha = 0.70f)
    val bgAnim by animateColorAsState(
        targetValue = if (positionB) glowColor.copy(alpha = 0.26f) else bgColor.copy(alpha = 0.88f),
        animationSpec = tween(220),
        label = "fxModeBg",
    )

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - widthPx * 0.5f).roundToInt(), (center.y - heightPx * 0.5f).roundToInt()) }
            .size(wDp, hDp)
            .alpha(alpha)
            .clip(shape)
            .background(bgAnim)
            .border(1.4.dp, accent, shape)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "M$modeNumber:${if (positionB) "B" else "A"}",
            color = if (positionB) Color.White else labelColor,
            fontFamily = WatermelonMono,
            fontSize = with(density) { (heightPx * 0.30f).coerceIn(8.5f, 12.5f).toSp() },
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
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
