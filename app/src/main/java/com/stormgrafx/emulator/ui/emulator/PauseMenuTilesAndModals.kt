package com.stormgrafx.emulator.ui.emulator

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RaGameSession
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.ui.common.bouncingClickable
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.watermelon
import java.util.Locale

@Composable
internal fun optionBadgeFor(
    option: GrafxPauseMenuOption,
    locked: Boolean,
    activeQuickSlot: Int,
    fastForwardActive: Boolean,
    fastForwardMultiplier: Float,
    slowMotionActive: Boolean,
    slowMotionSpeed: Float,
    rewindAvailableFrames: Int,
    keyboardVisible: Boolean,
    supportsMediaSwap: Boolean,
    system: ConsoleSystem,
    resolutionScale: Int,
    activeCoreName: String,
    raSession: RaGameSession?,
    raHardcoreActive: Boolean,
    framesUnitFmt: Int,
): String? {
    if (locked) return "HC"
    return when (option) {
        GrafxPauseMenuOption.SAVE_STATE, GrafxPauseMenuOption.LOAD_STATE -> "#$activeQuickSlot"
        GrafxPauseMenuOption.FAST_FORWARD -> if (fastForwardActive) {
            when {
                fastForwardMultiplier <= 0f || fastForwardMultiplier >= 12f -> stringResource(R.string.ff_speed_unlimited)
                kotlin.math.abs(fastForwardMultiplier - 0.5f) < 0.08f -> "0.5×"
                else -> "${fastForwardMultiplier.toInt().coerceAtLeast(1)}×"
            }
        } else null
        GrafxPauseMenuOption.SLOW_MOTION -> if (slowMotionActive) {
            val formatted = String.format(Locale.US, "%.2f", slowMotionSpeed).trimEnd('0').trimEnd('.')
            "${formatted}×"
        } else null
        GrafxPauseMenuOption.REWIND -> if (rewindAvailableFrames > 0) stringResource(framesUnitFmt, rewindAvailableFrames) else null
        GrafxPauseMenuOption.KEYBOARD -> if (keyboardVisible) "ON" else null
        GrafxPauseMenuOption.SWAP_MEDIA -> if (supportsMediaSwap) (if (system.isComputer) "FD" else "CD") else null
        GrafxPauseMenuOption.SKINS -> if (GrafxPrefs.overlayStates[system]?.value?.enable3dShell == true) system.label else null
        GrafxPauseMenuOption.VIDEO -> "${resolutionScale}×"
        GrafxPauseMenuOption.VIEW_ACHIEVEMENTS -> raSession?.let {
            val unlocked = if (raHardcoreActive) it.hardcoreUnlockedCount else it.unlockedCount
            "$unlocked/${it.totalCount}"
        }
        else -> null
    }
}

@Composable
internal fun PauseOptionTile(
    tileKey: String = "",
    label: String,
    icon: ImageVector,
    badge: String? = null,
    isLandscape: Boolean = false,
    compactHeight: Boolean = false,
    destructive: Boolean = false,
    lockedInHardcore: Boolean = false,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    val colors = watermelon
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)

    val bg = when {
        isFocused -> colors.surface3
        lockedInHardcore -> colors.surface2.copy(alpha = 0.55f)
        destructive -> lerp(colors.surface2, colors.red, if (colors.isDark) 0.16f else 0.12f)
        else -> colors.surface2
    }
    val border = when {
        isFocused -> colors.green
        lockedInHardcore -> Color(0xFFFACC15).copy(alpha = 0.35f)
        destructive -> colors.red.copy(alpha = if (colors.isDark) 0.45f else 0.55f)
        else -> colors.line
    }
    val iconColor = when {
        lockedInHardcore -> colors.text2.copy(alpha = 0.45f)
        destructive -> colors.red
        else -> colors.green
    }
    val textColor = when {
        lockedInHardcore -> colors.text2.copy(alpha = 0.55f)
        destructive -> colors.red
        else -> colors.text
    }
    val tileHeight = when {
        isLandscape && compactHeight -> 64.dp
        isLandscape -> 70.dp
        compactHeight -> 66.dp
        else -> 72.dp
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(tileHeight)
            .clip(shape)
            .background(bg)
            .border(if (isFocused) 1.5.dp else 1.dp, border, shape)
            .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
            .bouncingClickable(interactionSource = interactionSource, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth(),
        ) {
            StormPauseTileIcon(
                tileKey = tileKey,
                fallback = icon,
                destructive = destructive,
                locked = lockedInHardcore,
                badgeSize = if (compactHeight) 28.dp else 32.dp,
                iconSize = if (compactHeight) 16.dp else 18.dp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                color = textColor,
                fontFamily = Manrope,
                fontSize = 11.sp,
                lineHeight = 12.5.sp,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (!badge.isNullOrBlank()) {
            val badgeBg = if (lockedInHardcore) Color(0x33FACC15) else colors.greenDim
            val badgeFg = if (lockedInHardcore) Color(0xFFFACC15) else colors.green
            val badgeBorder = if (lockedInHardcore) Color(0xFFFACC15).copy(alpha = 0.55f) else colors.green.copy(alpha = 0.55f)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(5.dp))
                    .background(badgeBg)
                    .border(1.dp, badgeBorder, RoundedCornerShape(5.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badge,
                    color = badgeFg,
                    fontFamily = Manrope,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
internal fun PauseConfirmationModal(
    option: GrafxPauseMenuOption,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = watermelon
    val isReset = option == GrafxPauseMenuOption.RESET
    val title = stringResource(if (isReset) R.string.pause_confirm_reset_title else R.string.pause_confirm_exit_title)
    val message = stringResource(if (isReset) R.string.pause_confirm_reset else R.string.pause_confirm_exit)
    val cta = stringResource(if (isReset) R.string.pause_reset else R.string.pause_exit)
    val confirmFocusRequester = remember { FocusRequester() }

    BackHandler { onCancel() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .focusProperties { canFocus = false }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onCancel() }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.key == Key.Escape || event.key == Key.Back || event.key == Key.ButtonB)
                ) {
                    onCancel()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(28.dp)
                .widthIn(max = 330.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface)
                .border(1.dp, colors.line, RoundedCornerShape(20.dp))
                .focusProperties { canFocus = false }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { }
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 16.dp),
        ) {
            Icon(
                imageVector = if (isReset) Icons.Filled.RestartAlt else Icons.AutoMirrored.Filled.Logout,
                contentDescription = null,
                tint = colors.red,
                modifier = Modifier.size(34.dp),
            )
            Text(
                text = title,
                color = colors.text,
                fontFamily = Manrope,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 10.dp),
            )
            Text(
                text = message,
                color = colors.text3,
                fontFamily = Manrope,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                ConfirmButton(
                    label = stringResource(R.string.cancel),
                    background = colors.surface2,
                    textColor = colors.text,
                    onClick = onCancel,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(9.dp))
                ConfirmButton(
                    label = cta,
                    background = colors.red,
                    textColor = Color.White,
                    onClick = onConfirm,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(confirmFocusRequester),
                )
            }
        }
    }

    RequestInitialFocus(confirmFocusRequester)
}

@Composable
private fun ConfirmButton(
    label: String,
    background: Color,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(background)
            .let { if (isFocused) it.border(2.dp, colors.green, shape) else it }
            .bouncingClickable(interactionSource = interactionSource, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = textColor,
            fontFamily = Manrope,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

