package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class FastForwardSpeedOption(
    val multiplier: Float,
    val label: String?,
)

internal val STORM_FF_SPEED_OPTIONS = listOf(
    FastForwardSpeedOption(0.5f, "0.5x"),
    FastForwardSpeedOption(1.0f, "1x"),
    FastForwardSpeedOption(2.0f, "2x"),
    FastForwardSpeedOption(3.0f, "3x"),
    FastForwardSpeedOption(4.0f, "4x"),
    FastForwardSpeedOption(5.0f, "5x"),
    FastForwardSpeedOption(6.0f, "6x"),
    FastForwardSpeedOption(0.0f, null), // MAX / Unlimited
)

/**
 * Long-press circular radial Fast-Forward speed wheel (STORM Gold Standard):
 * - 8 speeds: 0.5x, 1x, 2x, 3x, 4x, 5x, 6x, MAX
 * - Full localized title ("СКОРОСТЬ" / "SPEED"), zero abbreviations
 * - Auto-clamped cleanly inside viewport bounds
 */
@Composable
internal fun StormFastForwardRadialMenu(
    visible: Boolean,
    anchorPx: Offset,
    containerW: Float,
    containerH: Float,
    currentSpeed: Float,
    accentColor: Color,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val density = LocalDensity.current
    val wheelRadiusDp = 92.dp
    val nodeSizeDp = 46.dp
    val centerSizeDp = 70.dp
    val wheelRadiusPx = with(density) { wheelRadiusDp.toPx() }
    val nodeHalfPx = with(density) { (nodeSizeDp / 2).toPx() }
    val outerPadPx = wheelRadiusPx + nodeHalfPx + with(density) { 12.dp.toPx() }

    val cx = anchorPx.x.coerceIn(outerPadPx, (containerW - outerPadPx).coerceAtLeast(outerPadPx))
    val cy = anchorPx.y.coerceIn(outerPadPx, (containerH - outerPadPx).coerceAtLeast(outerPadPx))
    val titleText = stringResource(R.string.ff_speed_menu_title)
    val maxText = stringResource(R.string.ff_speed_unlimited)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        // Radial backdrop ring
        val canvasRadiusPx = wheelRadiusPx + nodeHalfPx + with(density) { 8.dp.toPx() }
        val canvasSizeDp = with(density) { (canvasRadiusPx * 2f).toDp() }
        Canvas(
            modifier = Modifier
                .offset { IntOffset((cx - canvasRadiusPx).roundToInt(), (cy - canvasRadiusPx).roundToInt()) }
                .size(canvasSizeDp),
        ) {
            val mid = Offset(size.width * 0.5f, size.height * 0.5f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xEE0B1020), Color(0xD80A0E1A), Color(0x000A0E1A)),
                    center = mid,
                    radius = canvasRadiusPx,
                ),
                radius = canvasRadiusPx,
                center = mid,
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.42f),
                radius = wheelRadiusPx,
                center = mid,
                style = Stroke(width = 2.0f),
            )
        }

        // Center hub displaying full localized "СКОРОСТЬ" / "SPEED"
        val centerHalfPx = with(density) { (centerSizeDp / 2).toPx() }
        Box(
            modifier = Modifier
                .offset { IntOffset((cx - centerHalfPx).roundToInt(), (cy - centerHalfPx).roundToInt()) }
                .size(centerSizeDp)
                .clip(CircleShape)
                .background(Color(0xF212182A))
                .border(1.5.dp, accentColor.copy(alpha = 0.75f), CircleShape)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = titleText,
                color = Color(0xFFF8FAFC),
                fontFamily = WatermelonMono,
                fontSize = 9.2.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }

        // 6 radial speed option buttons around the ring
        val count = STORM_FF_SPEED_OPTIONS.size
        STORM_FF_SPEED_OPTIONS.forEachIndexed { idx, opt ->
            val angle = -PI / 2.0 + (2.0 * PI * idx / count)
            val nx = cx + wheelRadiusPx * cos(angle).toFloat()
            val ny = cy + wheelRadiusPx * sin(angle).toFloat()
            val isSelected = if (opt.multiplier <= 0f) {
                currentSpeed <= 0f || currentSpeed >= 12f
            } else {
                abs(currentSpeed - opt.multiplier) < 0.25f
            }
            val label = opt.label ?: maxText
            Box(
                modifier = Modifier
                    .offset { IntOffset((nx - nodeHalfPx).roundToInt(), (ny - nodeHalfPx).roundToInt()) }
                    .size(nodeSizeDp)
                    .clip(CircleShape)
                    .background(if (isSelected) accentColor else Color(0xF0182036))
                    .border(
                        width = if (isSelected) 2.dp else 1.2.dp,
                        color = if (isSelected) Color.White else accentColor.copy(alpha = 0.55f),
                        shape = CircleShape,
                    )
                    .clickable {
                        onSelectSpeed(opt.multiplier)
                        onDismiss()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (isSelected) Color(0xFF060912) else Color(0xFFF8FAFC),
                    fontFamily = WatermelonMono,
                    fontSize = if (label.length >= 4) 10.sp else 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
        }
    }
}
