package com.stormgrafx.emulator.ui.emulator

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.GrafxCoreConfig
import com.stormgrafx.emulator.ui.common.UnifiedBackButton
import com.stormgrafx.emulator.ui.common.bouncingClickable
import com.stormgrafx.emulator.ui.emulator.overlay.STORM_FF_SPEED_OPTIONS
import com.stormgrafx.emulator.ui.emulator.overlay.STORM_RW_SPEED_OPTIONS
import com.stormgrafx.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlin.math.abs

@Composable
internal fun PauseMenuBottomControlsBar(
    isLandscape: Boolean,
    horizontalEdge: androidx.compose.ui.unit.Dp,
    activeQuickSlot: Int,
    isExtendedPauseMenuEnabled: Boolean,
    onResume: () -> Unit,
    onOpenSlots: () -> Unit,
    onOpenCustomizer: () -> Unit,
) {
    val colors = watermelon
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
            // Bottom Controls Row: Quick Slot (Landscape) + Extended Pause Menu Switch + Customize
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalEdge, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isLandscape) {
                    Row(
                        modifier = Modifier
                            .height(42.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(11.dp))
                            .clickable { onOpenSlots() }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Layers,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = stringResource(R.string.quick_slot_active_slot_header, activeQuickSlot),
                            color = colors.green,
                            fontFamily = Manrope,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }

                // Extended Pause Menu Switch
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (isLandscape) 42.dp else 44.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(11.dp))
                        .clickable {
                            GrafxPrefs.updateCoreConfig { it.copy(extendedPauseMenu = !isExtendedPauseMenuEnabled) }
                        }
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DashboardCustomize,
                            contentDescription = null,
                            tint = if (isExtendedPauseMenuEnabled) colors.green else colors.text2,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = stringResource(R.string.pause_extended_menu),
                            color = colors.text,
                            fontFamily = Manrope,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Switch(
                        checked = isExtendedPauseMenuEnabled,
                        onCheckedChange = { checked ->
                            GrafxPrefs.updateCoreConfig { it.copy(extendedPauseMenu = checked) }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.green,
                            checkedTrackColor = colors.greenDim,
                            uncheckedThumbColor = colors.surface3,
                            uncheckedTrackColor = colors.line,
                        ),
                    )
                }

                // Configure Menu Button
                Box(
                    modifier = Modifier
                        .height(if (isLandscape) 42.dp else 44.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(11.dp))
                        .bouncingClickable { onOpenCustomizer() }
                        .padding(horizontal = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = stringResource(R.string.pause_customize),
                            color = colors.text,
                            fontFamily = Manrope,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(Modifier.height(if (isLandscape) 4.dp else 6.dp))
            UnifiedBackButton(
                onClick = onResume,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = if (isLandscape) 2.dp else 4.dp),
            )
    }
}

@Composable
internal fun PauseLandscapeSpeedAndPerfControls(
    cfg: GrafxCoreConfig,
    fastForwardActive: Boolean,
    raHardcoreActive: Boolean,
    onToggleFastForward: () -> Unit,
    onRewindStep: () -> Unit,
    onOpenMultiplayer: () -> Unit,
    onConfigApplied: () -> Unit,
) {
    val colors = watermelon
    val optLabel = when (cfg.optimizationProfile) {
        0 -> stringResource(R.string.opt_lite)
        1 -> stringResource(R.string.opt_balanced)
        2 -> stringResource(R.string.opt_performance)
        3 -> stringResource(R.string.opt_accuracy)
        else -> stringResource(R.string.compiler_profile_auto)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        // PerfLock & Multiplayer row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1.3f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                    .bouncingClickable {
                        val order = listOf(-1, 0, 1, 2, 3)
                        val idx = order.indexOf(cfg.optimizationProfile).let { if (it >= 0) it else 0 }
                        val nextProf = order[(idx + 1) % order.size]
                        GrafxPrefs.updateCoreConfig { it.copy(optimizationProfile = nextProf) }
                        onConfigApplied()
                    }
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Speed,
                        contentDescription = null,
                        tint = colors.green,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = optLabel,
                        color = colors.text,
                        fontFamily = Manrope,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .bouncingClickable(onClick = onOpenMultiplayer)
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Wifi,
                    contentDescription = null,
                    tint = Color(0xFF00E5FF),
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = stringResource(R.string.np4_hub_title),
                    color = colors.text,
                    fontFamily = Manrope,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Fast-Forward speed bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface2)
                .border(1.dp, if (fastForwardActive) Color(0xFFEF4444).copy(alpha = 0.7f) else colors.line, RoundedCornerShape(10.dp))
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleFastForward() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(
                        imageVector = Icons.Filled.FastForward,
                        contentDescription = null,
                        tint = if (fastForwardActive) Color(0xFFEF4444) else colors.text2,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.pause_fast_forward),
                        color = if (fastForwardActive) Color(0xFFEF4444) else colors.text,
                        fontFamily = Manrope,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
                val ffLabel = STORM_FF_SPEED_OPTIONS.minByOrNull { abs(it.multiplier - cfg.fastForwardMultiplier) }?.label
                    ?: stringResource(R.string.ff_speed_unlimited)
                Text(
                    text = ffLabel,
                    color = Color(0xFFEF4444),
                    fontFamily = WatermelonMono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                STORM_FF_SPEED_OPTIONS.chunked(4).forEach { rowOpts ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        rowOpts.forEach { opt ->
                            val selected = abs(cfg.fastForwardMultiplier - opt.multiplier) < 0.1f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(24.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (selected) Color(0xFFEF4444).copy(alpha = 0.22f) else colors.surface3)
                                    .border(
                                        1.dp,
                                        if (selected) Color(0xFFEF4444) else colors.line,
                                        RoundedCornerShape(6.dp),
                                    )
                                    .clickable {
                                        GrafxPrefs.updateCoreConfig { it.copy(fastForwardMultiplier = opt.multiplier) }
                                        onConfigApplied()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = opt.label ?: stringResource(R.string.ff_speed_unlimited),
                                    color = if (selected) Color(0xFFEF4444) else colors.text2,
                                    fontFamily = WatermelonMono,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Rewind speed bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !raHardcoreActive) { onRewindStep() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = if (raHardcoreActive) colors.text3 else Color(0xFF00E5FF),
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.pause_rewind),
                        color = if (raHardcoreActive) colors.text3 else colors.text,
                        fontFamily = Manrope,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
                Text(
                    text = if (raHardcoreActive) "HC" else formatRewindSpeedLabel(cfg.rewindSpeedMultiplier),
                    color = if (raHardcoreActive) Color(0xFFFACC15) else Color(0xFF00E5FF),
                    fontFamily = WatermelonMono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                STORM_RW_SPEED_OPTIONS.forEach { opt ->
                    val selected = abs(cfg.rewindSpeedMultiplier - opt.multiplier) < 0.1f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(24.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) Color(0xFF00E5FF).copy(alpha = 0.20f) else colors.surface3)
                            .border(
                                1.dp,
                                if (selected) Color(0xFF00E5FF) else colors.line,
                                RoundedCornerShape(6.dp),
                            )
                            .clickable(enabled = !raHardcoreActive) {
                                GrafxPrefs.updateCoreConfig { it.copy(rewindSpeedMultiplier = opt.multiplier) }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = opt.label,
                            color = if (selected) Color(0xFF00E5FF) else colors.text2,
                            fontFamily = WatermelonMono,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
