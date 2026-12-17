package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.RightStickMode
import com.stormgrafx.emulator.model.ScreenRectConfig
import com.stormgrafx.emulator.model.SystemOverlayProfile
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.StormDsSwitch
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon

@Composable
internal fun LayoutEditorSettingsPanel(
    activeSystem: ConsoleSystem,
    isLandscape: Boolean,
    profile: SystemOverlayProfile,
    onUpdateProfile: ((SystemOverlayProfile) -> SystemOverlayProfile) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    var tab by remember { mutableIntStateOf(0) } // 0 = Screen, 1 = Controls
    val screenCfg = if (isLandscape) profile.landscapeScreen else profile.portraitScreen

    fun updateScreen(transform: (ScreenRectConfig) -> ScreenRectConfig) {
        onUpdateProfile { p ->
            if (isLandscape) p.copy(landscapeScreen = transform(p.landscapeScreen))
            else p.copy(portraitScreen = transform(p.portraitScreen))
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isLandscape) Modifier.fillMaxHeight() else Modifier.heightIn(max = 420.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xF50B0F1C))
            .border(1.dp, colors.line, RoundedCornerShape(16.dp))
            .padding(if (isLandscape) 10.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Tab header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuickToggleChip(
                label = stringResource(R.string.layout_tab_screen),
                active = tab == 0,
                onClick = { tab = 0 },
                modifier = Modifier.weight(1f),
            )
            QuickToggleChip(
                label = stringResource(R.string.layout_tab_controls),
                active = tab == 1,
                onClick = { tab = 1 },
                modifier = Modifier.weight(1f),
            )
            QuickToggleChip(
                label = "X",
                active = false,
                onClick = onClose,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (tab == 0) {
                ScreenSettingsTab(
                    isLandscape = isLandscape,
                    profile = profile,
                    screenCfg = screenCfg,
                    onUpdateProfile = onUpdateProfile,
                    onUpdateScreen = ::updateScreen,
                )
            } else {
                ControlsSettingsTab(
                    activeSystem = activeSystem,
                    profile = profile,
                    onUpdateProfile = onUpdateProfile,
                )
            }
        }
    }
}

@Composable
private fun ScreenSettingsTab(
    isLandscape: Boolean,
    profile: SystemOverlayProfile,
    screenCfg: ScreenRectConfig,
    onUpdateProfile: ((SystemOverlayProfile) -> SystemOverlayProfile) -> Unit,
    onUpdateScreen: ((ScreenRectConfig) -> ScreenRectConfig) -> Unit,
) {
    val colors = watermelon
    val orientLabel = stringResource(if (isLandscape) R.string.layout_landscape else R.string.layout_portrait)
    Text(
        text = stringResource(R.string.layout_screen_title_fmt, orientLabel),
        color = colors.text2,
        fontFamily = WatermelonMono,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
    )

    // Screen Presets
    Text(stringResource(R.string.screen_preset_title), color = colors.text, fontSize = 12.sp)
    val presets = listOf(
        0 to R.string.screen_preset_skin,
        1 to R.string.screen_preset_max_fit,
        2 to R.string.screen_preset_fullscreen,
        3 to R.string.screen_preset_integer,
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        presets.forEach { (idx, res) ->
            QuickToggleChip(
                label = stringResource(res),
                active = !screenCfg.useCustom && screenCfg.screenPreset == idx,
                onClick = { onUpdateScreen { it.copy(useCustom = false, screenPreset = idx) } },
                modifier = Modifier.weight(1f),
            )
        }
    }

    // Aspect Mode
    val aspects = listOf(
        0 to R.string.vid_aspect_orig,
        1 to R.string.vid_aspect_int,
        2 to R.string.vid_aspect_full,
        3 to R.string.layout_aspect_free,
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        aspects.forEach { (idx, res) ->
            QuickToggleChip(
                label = stringResource(res),
                active = screenCfg.aspectMode == idx,
                onClick = { onUpdateScreen { it.copy(aspectMode = idx) } },
                modifier = Modifier.weight(1f),
            )
        }
    }

    // Quick vertical snap helpers
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        QuickToggleChip(
            label = stringResource(R.string.screen_snap_top),
            active = false,
            onClick = { onUpdateScreen { it.copy(useCustom = true, centerY = (it.heightFraction * 0.5f + 0.02f).coerceIn(0.12f, 0.85f)) } },
            modifier = Modifier.weight(1f),
        )
        QuickToggleChip(
            label = stringResource(R.string.screen_snap_middle),
            active = false,
            onClick = { onUpdateScreen { it.copy(useCustom = true, centerY = 0.50f) } },
            modifier = Modifier.weight(1f),
        )
        QuickToggleChip(
            label = stringResource(R.string.screen_snap_bottom),
            active = false,
            onClick = { onUpdateScreen { it.copy(useCustom = true, centerY = (1f - it.heightFraction * 0.5f - 0.02f).coerceIn(0.15f, 0.88f)) } },
            modifier = Modifier.weight(1f),
        )
    }

    ScreenSliderRow(
        label = stringResource(R.string.layout_pos_x),
        valueText = "${(screenCfg.centerX * 100f).toInt()}%",
        value = screenCfg.centerX,
        range = 0.10f..0.90f,
        onValueChange = { v -> onUpdateScreen { it.copy(useCustom = true, screenPreset = 4, centerX = v) } },
    )
    ScreenSliderRow(
        label = stringResource(R.string.layout_pos_y),
        valueText = "${(screenCfg.centerY * 100f).toInt()}%",
        value = screenCfg.centerY,
        range = 0.10f..0.90f,
        onValueChange = { v -> onUpdateScreen { it.copy(useCustom = true, screenPreset = 4, centerY = v) } },
    )
    ScreenSliderRow(
        label = stringResource(R.string.layout_width),
        valueText = "${(screenCfg.widthFraction * 100f).toInt()}%",
        value = screenCfg.widthFraction,
        range = 0.25f..1.0f,
        onValueChange = { v -> onUpdateScreen { it.copy(useCustom = true, screenPreset = 4, widthFraction = v) } },
    )
    ScreenSliderRow(
        label = stringResource(R.string.layout_height),
        valueText = "${(screenCfg.heightFraction * 100f).toInt()}%",
        value = screenCfg.heightFraction,
        range = 0.20f..1.0f,
        onValueChange = { v -> onUpdateScreen { it.copy(useCustom = true, screenPreset = 4, heightFraction = v) } },
    )

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.screen_hide_skin_fs), color = colors.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
        StormDsSwitch(
            checked = screenCfg.hideSkinInFullscreen,
            onCheckedChange = { c -> onUpdateScreen { it.copy(hideSkinInFullscreen = c) } },
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.ctrl_enable_3d_shell), color = colors.text, fontSize = 12.sp)
            Text(stringResource(R.string.ctrl_enable_3d_shell_sub), color = colors.text2, fontSize = 10.sp)
        }
        StormDsSwitch(
            checked = profile.enable3dShell,
            onCheckedChange = { c -> onUpdateProfile { it.copy(enable3dShell = c) } },
        )
    }
}

@Composable
private fun ControlsSettingsTab(
    activeSystem: ConsoleSystem,
    profile: SystemOverlayProfile,
    onUpdateProfile: ((SystemOverlayProfile) -> SystemOverlayProfile) -> Unit,
) {
    val colors = watermelon

    // 3-Mode Left Control + Left-Handed Mirror
    Text(stringResource(R.string.overlay_left_ctrl_mode_title), color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    val leftModes = listOf(
        0 to R.string.overlay_left_ctrl_dpad,
        1 to R.string.overlay_left_ctrl_stick,
        2 to R.string.overlay_left_ctrl_floating,
    )
    val curLeftMode = profile.effectiveLeftControlMode()
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        leftModes.forEach { (idx, res) ->
            QuickToggleChip(
                label = stringResource(res),
                active = curLeftMode == idx,
                onClick = { onUpdateProfile { it.copy(leftControlMode = idx, useAnalogStick = (idx != 0)) } },
                modifier = Modifier.weight(1f),
            )
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.overlay_left_handed_mode), color = colors.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
        StormDsSwitch(
            checked = profile.leftHandedMode,
            onCheckedChange = { c -> onUpdateProfile { it.copy(leftHandedMode = c) } },
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.overlay_separate_ab), color = colors.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
        StormDsSwitch(
            checked = profile.separateFaceButtons,
            onCheckedChange = { c -> onUpdateProfile { it.copy(separateFaceButtons = c) } },
        )
    }

    if (!profile.separateFaceButtons) {
        ScreenSliderRow(
            label = stringResource(R.string.overlay_ab_spacing),
            valueText = "${profile.buttonSpacingPercent}%",
            value = profile.buttonSpacingPercent.toFloat(),
            range = 100f..180f,
            onValueChange = { v -> onUpdateProfile { it.copy(buttonSpacingPercent = v.toInt().coerceIn(100, 180)) } },
        )
    }

    Text(stringResource(R.string.layout_gameplay_buttons_section), color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    ToggleRow(stringResource(R.string.qbtn_dpad_stick), profile.showDpad) { c -> onUpdateProfile { it.copy(showDpad = c) } }
    ToggleRow(stringResource(R.string.qbtn_face_buttons), profile.showFaceButtons) { c -> onUpdateProfile { it.copy(showFaceButtons = c) } }
    ToggleRow(stringResource(R.string.qbtn_select), profile.showSelectBtn) { c -> onUpdateProfile { it.copy(showSelectBtn = c) } }
    ToggleRow(stringResource(R.string.qbtn_run), profile.showStartBtn) { c -> onUpdateProfile { it.copy(showStartBtn = c) } }
    if (!activeSystem.isComputer) {
        ToggleRow(stringResource(R.string.qbtn_turbo), profile.showTurboSwitches) { c -> onUpdateProfile { it.copy(showTurboSwitches = c) } }
    }
    if (!activeSystem.isComputer && activeSystem != ConsoleSystem.PCFX && !activeSystem.isTurboExpressHandheld) {
        ToggleRow(stringResource(R.string.qbtn_six_btn), profile.showSixBtnToggle) { c -> onUpdateProfile { it.copy(showSixBtnToggle = c) } }
    }
    ToggleRow(stringResource(R.string.qbtn_keyboard), profile.showKeyboardBtn) { c -> onUpdateProfile { it.copy(showKeyboardBtn = c) } }
    if (activeSystem.supportsMediaSwap) {
        ToggleRow(stringResource(R.string.qbtn_media), profile.showMediaBtn) { c -> onUpdateProfile { it.copy(showMediaBtn = c) } }
    }
    ToggleRow(stringResource(R.string.qbtn_mouse), profile.showMouseToggle) { c -> onUpdateProfile { it.copy(showMouseToggle = c) } }

    Text(stringResource(R.string.quick_buttons_section), color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    ToggleRow(stringResource(R.string.qbtn_menu), profile.showMenuBtn) { c -> onUpdateProfile { it.copy(showMenuBtn = c) } }
    ToggleRow(stringResource(R.string.qbtn_rewind), profile.showRewindBtn) { c -> onUpdateProfile { it.copy(showRewindBtn = c) } }
    ToggleRow(stringResource(R.string.qbtn_ff), profile.showFastForwardBtn) { c -> onUpdateProfile { it.copy(showFastForwardBtn = c) } }
    ToggleRow(stringResource(R.string.qbtn_qsave), profile.showQuickSaveBtn) { c -> onUpdateProfile { it.copy(showQuickSaveBtn = c) } }
    ToggleRow(stringResource(R.string.qbtn_qload), profile.showQuickLoadBtn) { c -> onUpdateProfile { it.copy(showQuickLoadBtn = c) } }
    ToggleRow(stringResource(R.string.qbtn_screenshot), profile.showScreenshotBtn) { c -> onUpdateProfile { it.copy(showScreenshotBtn = c) } }

    Text(stringResource(R.string.ctrl_cat_right_stick), color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    ToggleRow(stringResource(R.string.right_stick_show), profile.showRightStick) { c -> onUpdateProfile { it.copy(showRightStick = c) } }
    RightStickMode.entries.chunked(2).forEach { pair ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pair.forEach { mode ->
                QuickToggleChip(
                    label = stringResource(mode.labelRes()),
                    active = profile.rightStickMode == mode,
                    onClick = { onUpdateProfile { it.copy(rightStickMode = mode) } },
                    modifier = Modifier.weight(1f),
                )
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    ScreenSliderRow(
        label = stringResource(R.string.right_stick_deadzone),
        valueText = "${profile.rightStickDeadzonePercent}%",
        value = profile.rightStickDeadzonePercent.toFloat(),
        range = 5f..45f,
        onValueChange = { v -> onUpdateProfile { it.copy(rightStickDeadzonePercent = v.toInt().coerceIn(5, 45)) } },
    )
    ScreenSliderRow(
        label = stringResource(R.string.right_stick_sensitivity),
        valueText = String.format("%.1fx", profile.rightStickSensitivity),
        value = profile.rightStickSensitivity,
        range = 0.5f..2.5f,
        onValueChange = { v -> onUpdateProfile { it.copy(rightStickSensitivity = v.coerceIn(0.5f, 2.5f)) } },
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    val colors = watermelon
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = colors.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
        StormDsSwitch(checked = checked, onCheckedChange = onChanged)
    }
}

@Composable
internal fun LayoutEditorUnsavedDialog(
    onSaveAndExit: () -> Unit,
    onDiscardAndExit: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = watermelon
    StormDsDialogScaffold(
        title = stringResource(R.string.layout_unsaved_title),
        onDismiss = onCancel,
    ) {
        Text(stringResource(R.string.layout_unsaved_msg), color = colors.text2, fontSize = 13.sp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                    .clickable(onClick = onDiscardAndExit)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.layout_discard_exit), color = Color(0xFFF87171), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.green)
                    .clickable(onClick = onSaveAndExit)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.layout_save_exit), color = Color(0xFF060912), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
