@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.SystemOverlayProfile
import com.stormgrafx.emulator.ui.common.StormPlatformDropdown
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon

@Composable
internal fun LayoutEditorToolbar(
    activeSystem: ConsoleSystem,
    onSelectSystem: (ConsoleSystem) -> Unit,
    gridMode: GridSnapMode,
    onCycleGridMode: () -> Unit,
    showRulers: Boolean,
    onToggleRulers: () -> Unit,
    mirrorSnap: Boolean,
    onToggleMirrorSnap: () -> Unit,
    liveTestMode: Boolean,
    onToggleLiveTest: () -> Unit,
    showSettingsPanel: Boolean,
    onToggleSettingsPanel: () -> Unit,
    canUndo: Boolean,
    onUndo: () -> Unit,
    toolbarAtBottom: Boolean,
    onToggleDockPosition: () -> Unit,
    onResetOrientation: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val gridLabel = if (gridMode == GridSnapMode.OFF) {
        stringResource(R.string.layout_grid_off)
    } else {
        gridMode.shortLabel
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xEB0B0F1C))
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Row 1: Action buttons (Settings, Snap Grid Off/2%/4%/5%/8%, Rulers, Mirror, Live Test, Undo, Dock, Reset, Done)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),) {
            ToolbarIconChip(
                icon = Icons.Filled.Tune,
                label = stringResource(R.string.layout_screen_btn),
                active = showSettingsPanel,
                onClick = onToggleSettingsPanel,
            )
            ToolbarIconChip(
                icon = Icons.Filled.GridOn,
                label = gridLabel,
                active = gridMode != GridSnapMode.OFF,
                onClick = onCycleGridMode,
            )
            ToolbarIconChip(
                icon = Icons.Filled.Straighten,
                label = stringResource(R.string.layout_rulers),
                active = showRulers,
                onClick = onToggleRulers,
            )
            ToolbarIconChip(
                icon = Icons.Filled.SwapHoriz,
                label = stringResource(R.string.layout_mirror_snap),
                active = mirrorSnap,
                accent = Color(0xFFEC4899),
                onClick = onToggleMirrorSnap,
            )
            QuickToggleChip(
                label = stringResource(R.string.layout_live_test),
                active = liveTestMode,
                accent = Color(0xFF38BDF8),
                onClick = onToggleLiveTest,
            )
            ToolbarIconChip(
                icon = Icons.Filled.Undo,
                label = stringResource(R.string.layout_undo),
                active = false,
                enabled = canUndo,
                onClick = onUndo,
            )
            ToolbarIconChip(
                icon = if (toolbarAtBottom) Icons.Filled.VerticalAlignTop else Icons.Filled.VerticalAlignBottom,
                label = stringResource(R.string.layout_dock_toolbar),
                active = false,
                onClick = onToggleDockPosition,
            )
            ToolbarIconChip(
                icon = Icons.Filled.Refresh,
                label = stringResource(R.string.reset),
                active = false,
                onClick = onResetOrientation,
            )
            ToolbarIconChip(
                icon = Icons.Filled.Check,
                label = stringResource(R.string.layout_done),
                active = true,
                accent = colors.green,
                onClick = onDone,
            )
        }

        // Row 2: System dropdown selector with bespoke ic_plat_*.png icons
        StormPlatformDropdown(
            selectedSystem = activeSystem,
            onSelectSystem = onSelectSystem,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun SelectedControlInspectorBar(
    selectedControl: EditableControlId?,
    liveTestMode: Boolean,
    livePressedLabel: String?,
    activeSystem: ConsoleSystem,
    profile: SystemOverlayProfile,
    currentScale: Float,
    onScaleChanged: (Float) -> Unit,
    onResetElement: (EditableControlId) -> Unit,
    onHideElement: (EditableControlId) -> Unit,
    onCycleLeftControlMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val isPcFx = activeSystem == ConsoleSystem.PCFX

    if (liveTestMode) {
        val statusText = if (livePressedLabel != null) {
            stringResource(R.string.layout_live_test_pressed_fmt, livePressedLabel)
        } else {
            stringResource(R.string.layout_live_test_hint)
        }
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xE80D1426))
                .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = statusText,
                color = Color(0xFFE0F2FE),
                fontFamily = WatermelonMono,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        return
    }

    val selId = selectedControl ?: return
    val scalePct = (currentScale * 100f).toInt()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xEE0C1120))
            .border(1.dp, colors.green.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.layout_elem_size_fmt, selId.displayLabel(isPcFx), scalePct),
                color = colors.text,
                fontFamily = WatermelonMono,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (selId == EditableControlId.DPAD) {
                    val nextLabel = when (profile.effectiveLeftControlMode()) {
                        0 -> stringResource(R.string.overlay_left_ctrl_dpad)
                        1 -> stringResource(R.string.overlay_left_ctrl_stick)
                        else -> stringResource(R.string.overlay_left_ctrl_floating)
                    }
                    QuickToggleChip(
                        label = nextLabel,
                        active = profile.effectiveLeftControlMode() != 0,
                        accent = Color(0xFF38BDF8),
                        onClick = onCycleLeftControlMode,
                    )
                }
                QuickToggleChip(
                    label = stringResource(R.string.layout_reset_elem),
                    active = false,
                    onClick = { onResetElement(selId) },
                )
                QuickToggleChip(
                    label = stringResource(R.string.layout_hide_elem),
                    active = false,
                    onClick = { onHideElement(selId) },
                )
            }
        }
        Slider(
            value = currentScale.coerceIn(0.60f, 1.50f),
            onValueChange = onScaleChanged,
            valueRange = 0.60f..1.50f,
            colors = SliderDefaults.colors(
                thumbColor = colors.green,
                activeTrackColor = colors.green,
                inactiveTrackColor = colors.surface3,
            ),
        )
    }
}

@Composable
private fun ToolbarIconChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color = watermelon.green,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = watermelon
    val bg = when {
        !enabled -> colors.surface.copy(alpha = 0.45f)
        active -> accent
        else -> colors.surface2
    }
    val content = when {
        !enabled -> colors.text2.copy(alpha = 0.45f)
        active -> Color(0xFF060912)
        else -> colors.text
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(1.dp, if (active) Color.White.copy(alpha = 0.65f) else colors.line, RoundedCornerShape(9.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = content, modifier = Modifier.size(14.dp))
        Text(
            text = label,
            color = content,
            fontFamily = WatermelonMono,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}
