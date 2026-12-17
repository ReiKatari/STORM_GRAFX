package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlin.math.roundToInt

@Composable
internal fun DraggableNode(
    id: EditableControlId,
    label: String,
    centerPx: Offset,
    widthPx: Float,
    heightPx: Float,
    isCircle: Boolean,
    selected: Boolean,
    liveTestMode: Boolean,
    accentColor: Color,
    onSelect: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onLivePressChanged: (Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val wDp = with(density) { widthPx.toDp() }
    val hDp = with(density) { heightPx.toDp() }
    val shape: Shape = if (isCircle) CircleShape else RoundedCornerShape(12.dp)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragDelta by rememberUpdatedState(onDragDelta)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnLivePress by rememberUpdatedState(onLivePressChanged)

    val bg = when {
        selected -> accentColor.copy(alpha = 0.34f)
        else -> Color(0xC8141A2C)
    }
    val borderCol = if (selected) Color.White else accentColor.copy(alpha = 0.72f)

    Box(
        modifier = Modifier
            .offset { IntOffset((centerPx.x - widthPx * 0.5f).roundToInt(), (centerPx.y - heightPx * 0.5f).roundToInt()) }
            .size(wDp, hDp)
            .clip(shape)
            .background(bg)
            .border(width = if (selected) 2.2.dp else 1.2.dp, color = borderCol, shape = shape)
            .pointerInput(id, liveTestMode) {
                if (liveTestMode) {
                    detectTapGestures(
                        onPress = {
                            latestOnLivePress(true)
                            tryAwaitRelease()
                            latestOnLivePress(false)
                        },
                    )
                } else {
                    detectTapGestures(onTap = { latestOnSelect() })
                }
            }
            .pointerInput(id, liveTestMode) {
                if (!liveTestMode) {
                    detectDragGestures(
                        onDragStart = {
                            latestOnSelect()
                            latestOnDragStart()
                        },
                        onDragEnd = { latestOnDragEnd() },
                        onDragCancel = { latestOnDragEnd() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            latestOnDragDelta(dragAmount)
                        },
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontFamily = WatermelonMono,
            fontSize = if (label.length >= 6) 9.sp else 11.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
    }
}

@Composable
internal fun DraggableIconNode(
    id: EditableControlId,
    icon: ImageVector,
    contentDescription: String,
    centerPx: Offset,
    radiusPx: Float,
    selected: Boolean,
    liveTestMode: Boolean,
    accentColor: Color,
    onSelect: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onLivePressChanged: (Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val sizeDp = with(density) { (radiusPx * 2f).toDp() }
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragDelta by rememberUpdatedState(onDragDelta)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnLivePress by rememberUpdatedState(onLivePressChanged)

    Box(
        modifier = Modifier
            .offset { IntOffset((centerPx.x - radiusPx).roundToInt(), (centerPx.y - radiusPx).roundToInt()) }
            .size(sizeDp)
            .clip(CircleShape)
            .background(if (selected) accentColor.copy(alpha = 0.42f) else Color(0xD2121728))
            .border(width = if (selected) 2.2.dp else 1.2.dp, color = if (selected) Color.White else accentColor.copy(alpha = 0.72f), shape = CircleShape)
            .pointerInput(id, liveTestMode) {
                if (liveTestMode) {
                    detectTapGestures(
                        onPress = {
                            latestOnLivePress(true)
                            tryAwaitRelease()
                            latestOnLivePress(false)
                        },
                    )
                } else {
                    detectTapGestures(onTap = { latestOnSelect() })
                }
            }
            .pointerInput(id, liveTestMode) {
                if (!liveTestMode) {
                    detectDragGestures(
                        onDragStart = {
                            latestOnSelect()
                            latestOnDragStart()
                        },
                        onDragEnd = { latestOnDragEnd() },
                        onDragCancel = { latestOnDragEnd() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            latestOnDragDelta(dragAmount)
                        },
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(with(density) { (radiusPx * 0.96f).toDp() }),
        )
    }
}

@Composable
internal fun QuickToggleChip(
    label: String,
    active: Boolean,
    accent: Color = watermelon.green,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) accent else colors.surface2)
            .border(1.dp, if (active) Color.White.copy(alpha = 0.65f) else colors.line, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (active) Color(0xFF060912) else colors.text,
            fontFamily = WatermelonMono,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
internal fun ScreenSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val colors = watermelon
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = colors.text, fontSize = 12.sp)
        Text(valueText, color = colors.green, fontFamily = WatermelonMono, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
    }
    Slider(
        value = value.coerceIn(range.start, range.endInclusive),
        onValueChange = onValueChange,
        valueRange = range,
        colors = SliderDefaults.colors(
            thumbColor = colors.green,
            activeTrackColor = colors.green,
            inactiveTrackColor = colors.surface3,
        ),
    )
}
