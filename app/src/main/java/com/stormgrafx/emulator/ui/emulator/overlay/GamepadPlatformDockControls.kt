package com.stormgrafx.emulator.ui.emulator.overlay
import androidx.compose.material.IconButton

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ControlCamera
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SportsEsports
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.ui.common.stormTvFocusRing
import kotlin.math.roundToInt

/**
 * Strictly 8 Gold-Standard DockBar / Wing hotkeys (MENU, QUICK_SAVE, QUICK_LOAD,
 * FAST_FORWARD, REWIND, SCREENSHOT, CONTROL_MODE, LEFT_HANDED).
 */
internal enum class DockHotkeyId(
    val overrideKey: String,
    val defaultIcon: ImageVector,
    @StringRes val descriptionRes: Int,
) {
    MENU("MENU", Icons.Filled.Menu, R.string.qbtn_menu),
    QUICK_SAVE("QUICK_SAVE", Icons.Filled.Save, R.string.qbtn_qsave),
    QUICK_LOAD("QUICK_LOAD", Icons.Filled.Upload, R.string.qbtn_qload),
    FAST_FORWARD("FAST_FORWARD", Icons.Filled.FastForward, R.string.qbtn_ff),
    REWIND("REWIND", Icons.Filled.History, R.string.qbtn_rewind),
    SCREENSHOT("SCREENSHOT", Icons.Filled.CameraAlt, R.string.qbtn_screenshot),
    CONTROL_MODE("CONTROL_MODE", Icons.Filled.Gamepad, R.string.ctrl_left_mode_label),
    LEFT_HANDED("LEFT_HANDED", Icons.Filled.SwapHoriz, R.string.ctrl_left_handed_label),
}

internal data class DockHotkeyItem(
    val id: DockHotkeyId,
    val icon: ImageVector,
    val active: Boolean,
    val accent: Color,
    val borderGlow: Color = Color(0xFFEF4444),
    val onTap: () -> Unit,
    val onSetActive: ((Boolean) -> Unit)? = null,
    val onLongPressAnchor: ((Offset) -> Unit)? = null,
    val contentDescription: String? = null,
)

internal fun resolveLeftControlModeIcon(mode: Int): ImageVector = when (mode) {
    1 -> Icons.Filled.SportsEsports
    2 -> Icons.Filled.ControlCamera
    else -> Icons.Filled.Gamepad
}

@Composable
internal fun StormDrawerIconButton(
    item: DockHotkeyItem,
    sizeDp: Dp,
    hotkeyStyle: String,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val latestItem by rememberUpdatedState(item)
    var pressed by remember { mutableStateOf(false) }
    var centerInRoot by remember { mutableStateOf(Offset.Zero) }

    val shape = remember(hotkeyStyle) { OverlayCustomizationKit.resolveHotkeyShape(hotkeyStyle) }
    val isMinimal = hotkeyStyle.equals("minimal", ignoreCase = true)
    val isRewind = item.id == DockHotkeyId.REWIND
    val isFastForward = item.id == DockHotkeyId.FAST_FORWARD
    val pulseWhenActive = isFastForward || isRewind
    val highlighted = item.active || pressed
    val engagedGlow = if (isRewind && highlighted) Color(0xFF00E5FF) else item.borderGlow
    val activeAccent = lerp(engagedGlow, item.accent, 0.35f)

    val glowAlpha by animateFloatAsState(
        targetValue = if (highlighted) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "hotkeyGlowAlpha",
    )
    val scaleAnim by animateFloatAsState(
        targetValue = if (highlighted) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = 220),
        label = "hotkeyScale",
    )
    val idleBg = if (isMinimal) Color(0x55111827) else Color(0xCC111827)
    val bgColor by animateColorAsState(
        targetValue = if (highlighted) lerp(idleBg, activeAccent, 0.30f) else idleBg,
        animationSpec = tween(durationMillis = 220),
        label = "dockBtnBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) activeAccent else item.borderGlow.copy(alpha = 0.44f),
        animationSpec = tween(durationMillis = 220),
        label = "dockBtnBorder",
    )
    val iconTint by animateColorAsState(
        targetValue = if (highlighted) lerp(activeAccent, Color.White, 0.25f) else item.accent,
        animationSpec = tween(durationMillis = 220),
        label = "dockBtnTint",
    )

    val pulseAlpha = if (item.active && pulseWhenActive) {
        val transition = rememberInfiniteTransition(label = "hotkeyPulse")
        val anim by transition.animateFloat(
            initialValue = 0.48f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "hotkeyPulsePhase",
        )
        anim
    } else {
        1.0f
    }

    val speedController = if (pulseWhenActive &&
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
        Modifier
            .focusable(interactionSource = interactionSource)
            .speedHotkeyGestures(
                key = item.id,
                scope = scope,
                controller = speedController,
                onPressedChanged = {
                    if (it && !pressed) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pressed = it
                },
            )
    } else {
        Modifier
            .focusable(interactionSource = interactionSource)
            .pointerInput(item.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                scaleX = scaleAnim
                scaleY = scaleAnim
            }
            .drawBehind {
                if (glowAlpha > 0.01f) {
                    val haloR = size.minDimension * (0.68f + 0.14f * pulseAlpha)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(activeAccent.copy(alpha = 0.42f * glowAlpha * pulseAlpha), Color.Transparent),
                            center = center,
                            radius = haloR,
                        ),
                        radius = haloR,
                        center = center,
                    )
                }
            }
            .clip(shape)
            .background(bgColor)
            .border(width = if (item.active) 1.6.dp else 1.0.dp, color = borderColor, shape = shape)
            .hoverable(interactionSource)
            .stormTvFocusRing(interactionSource, shape = shape)
            .then(gestureMod),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = item.contentDescription ?: stringResource(item.id.descriptionRes),
            tint = iconTint,
            modifier = Modifier.size((sizeDp * 0.53f).coerceIn(13.dp, 26.dp)),
        )
    }
}
