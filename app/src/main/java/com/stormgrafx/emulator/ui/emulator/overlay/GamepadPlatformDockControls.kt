package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stormgrafx.emulator.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Strictly 8 Gold-Standard DockBar / Wing hotkeys (ZERO Translate, ZERO floating Reset, ZERO FPS pills):
 * Left wing 2x2:  MENU, REWIND, FAST_FORWARD, CONTROL_MODE
 * Right wing 2x2: QUICK_SAVE, QUICK_LOAD, SCREENSHOT, LEFT_HANDED
 */
internal enum class DockHotkeyId(
    val overrideKey: String,
    val defaultIcon: ImageVector,
    @StringRes val descriptionRes: Int,
) {
    MENU("MENU", Icons.Filled.Menu, R.string.qbtn_menu),
    REWIND("REWIND", Icons.Filled.History, R.string.qbtn_rewind),
    FAST_FORWARD("FAST_FORWARD", Icons.Filled.FastForward, R.string.qbtn_ff),
    QUICK_SAVE("QUICK_SAVE", Icons.Filled.Save, R.string.qbtn_qsave),
    QUICK_LOAD("QUICK_LOAD", Icons.Filled.Upload, R.string.qbtn_qload),
    SCREENSHOT("SCREENSHOT", Icons.Filled.CameraAlt, R.string.qbtn_screenshot),
    CONTROL_MODE("CONTROL_MODE", Icons.Filled.Gamepad, R.string.ctrl_left_mode_label),
    LEFT_HANDED("LEFT_HANDED", Icons.Filled.SwapHoriz, R.string.ctrl_left_handed_label),
}

internal data class DockHotkeyItem(
    val id: DockHotkeyId,
    val icon: ImageVector,
    val active: Boolean,
    val accent: Color,
    val onTap: () -> Unit,
    val onSetActive: ((Boolean) -> Unit)? = null,
    val onLongPressAnchor: ((Offset) -> Unit)? = null,
)

@Composable
internal fun StormDrawerIconButton(
    item: DockHotkeyItem,
    sizeDp: Dp,
    hotkeyStyle: String,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val latestItem by rememberUpdatedState(item)
    var pressed by remember { mutableStateOf(false) }
    var centerInRoot by remember { mutableStateOf(Offset.Zero) }

    val shape: Shape = when (hotkeyStyle.lowercase()) {
        "rounded_square" -> RoundedCornerShape(9.dp)
        "pill" -> RoundedCornerShape(14.dp)
        else -> CircleShape
    }

    val isPulsing = (item.id == DockHotkeyId.FAST_FORWARD || item.id == DockHotkeyId.REWIND) && item.active
    val pulseAlpha = if (isPulsing) {
        val transition = rememberInfiniteTransition(label = "hotkeyPulse")
        val anim by transition.animateFloat(
            initialValue = 0.28f,
            targetValue = 0.62f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 680),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "hotkeyPulseVal",
        )
        anim
    } else {
        0f
    }

    // 220ms smooth dynamic toggle glow (STORM Gold Standard)
    val bgColor by animateColorAsState(
        targetValue = when {
            isPulsing -> item.accent.copy(alpha = pulseAlpha)
            item.active -> item.accent.copy(alpha = 0.34f)
            pressed -> item.accent.copy(alpha = 0.24f)
            else -> Color(0xCC121728)
        },
        animationSpec = tween(durationMillis = 220),
        label = "dockBtnBg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            item.active -> item.accent
            pressed -> item.accent.copy(alpha = 0.90f)
            else -> item.accent.copy(alpha = 0.44f)
        },
        animationSpec = tween(durationMillis = 220),
        label = "dockBtnBorder",
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            item.active || pressed -> lerp(item.accent, Color.White, 0.25f)
            else -> item.accent
        },
        animationSpec = tween(durationMillis = 220),
        label = "dockBtnTint",
    )

    val speedController = if ((item.id == DockHotkeyId.FAST_FORWARD || item.id == DockHotkeyId.REWIND) &&
        item.onSetActive != null && item.onLongPressAnchor != null
    ) {
        remember(item.id) {
            SpeedHotkeyGestureController(
                isActive = { latestItem.active },
                onSetActive = { active -> latestItem.onSetActive?.invoke(active) },
                onOpenSpeedWheel = { latestItem.onLongPressAnchor?.invoke(centerInRoot) },
            )
        }
    } else {
        null
    }

    val gestureMod = if (speedController != null) {
        Modifier.speedHotkeyGestures(
            key = item.id,
            scope = scope,
            controller = speedController,
            onPressedChanged = { pressed = it },
        )
    } else {
        Modifier.pointerInput(item.id) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                pressed = true
                val up = waitForUpOrCancellation()
                pressed = false
                if (up != null) {
                    latestItem.onTap()
                }
            }
        }
    }

    Box(
        modifier = modifier
            .size(sizeDp)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                centerInRoot = Offset(pos.x + coords.size.width * 0.5f, pos.y + coords.size.height * 0.5f)
            }
            .graphicsLayer {
                val s = when {
                    pressed -> 1.08f
                    item.active -> 1.05f
                    else -> 1f
                }
                scaleX = s
                scaleY = s
            }
            .clip(shape)
            .background(bgColor)
            .border(width = if (item.active) 1.5.dp else 1.dp, color = borderColor, shape = shape)
            .then(gestureMod),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = stringResource(item.id.descriptionRes),
            tint = iconTint,
            modifier = Modifier.size((sizeDp * 0.52f).coerceIn(15.dp, 22.dp)),
        )
    }
}
