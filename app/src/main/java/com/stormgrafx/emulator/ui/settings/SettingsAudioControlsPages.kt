package com.stormgrafx.emulator.ui.settings

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BezelRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.GrafxCoreConfig
import com.stormgrafx.emulator.model.OverlayLayoutPreset
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCard
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCategory
import com.stormgrafx.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormgrafx.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormgrafx.emulator.ui.common.StormPlatformDropdown
import com.stormgrafx.emulator.ui.emulator.overlay.ButtonThemeManager
import com.stormgrafx.emulator.ui.emulator.overlay.labelRes
import ru.stormgames.grafx.NativeCore
import com.stormgrafx.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import kotlin.math.roundToInt

@Composable
internal fun SettingsHomePageContent(
    isTabletTwoCol: Boolean,
    systemLiveSub: String,
    videoLiveSub: String,
    audioLiveSub: String,
    controlsLiveSub: String,
    raLiveSub: String,
    libraryLiveSub: String,
    saveFilesLiveSub: String,
    generalLiveSub: String,
    aboutLiveSub: String,
    onOpenPage: (SettingsPage) -> Unit,
) {
    val renderCategory: @Composable (
        title: String,
        items: List<Triple<ImageVector, String, Pair<String, () -> Unit>>>,
    ) -> Unit = { catTitle, items ->
        StormDsPreferenceCategory(catTitle)
        if (isTabletTwoCol) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                items.chunked(2).forEach { pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        pair.forEach { (icon, title, subAndClick) ->
                            Box(modifier = Modifier.weight(1f)) {
                                StormDsPreferenceCard(
                                    title = title,
                                    summary = subAndClick.first,
                                    icon = icon,
                                    horizontalPadding = 0.dp,
                                    onClick = subAndClick.second,
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            items.forEach { (icon, title, subAndClick) ->
                StormDsPreferenceCard(
                    title = title,
                    summary = subAndClick.first,
                    icon = icon,
                    onClick = subAndClick.second,
                )
            }
        }
    }

    renderCategory(
        stringResource(R.string.cat_emulation_hardware),
        listOf(
            Triple(Icons.Filled.Memory, stringResource(R.string.set_system_title), systemLiveSub to { onOpenPage(SettingsPage.SYSTEM) }),
            Triple(Icons.Filled.Videocam, stringResource(R.string.set_video_title), videoLiveSub to { onOpenPage(SettingsPage.VIDEO) }),
            Triple(Icons.Filled.GraphicEq, stringResource(R.string.set_audio_title), audioLiveSub to { onOpenPage(SettingsPage.AUDIO) }),
            Triple(Icons.Filled.Gamepad, stringResource(R.string.set_controls_title), controlsLiveSub to { onOpenPage(SettingsPage.CONTROLS) }),
        ),
    )
    renderCategory(
        stringResource(R.string.cat_features_tools),
        listOf(
            Triple(Icons.Filled.Cable, stringResource(R.string.set_multiplayer_title), stringResource(R.string.set_multiplayer_summary) to { onOpenPage(SettingsPage.MULTIPLAYER) }),
            Triple(Icons.Filled.EmojiEvents, stringResource(R.string.set_ra_title), raLiveSub to { onOpenPage(SettingsPage.RETROACHIEVEMENTS) }),
        ),
    )
    renderCategory(
        stringResource(R.string.cat_library_saves),
        listOf(
            Triple(Icons.Filled.Folder, stringResource(R.string.set_library_title), libraryLiveSub to { onOpenPage(SettingsPage.LIBRARY) }),
            Triple(Icons.Filled.Save, stringResource(R.string.set_save_files), saveFilesLiveSub to { onOpenPage(SettingsPage.SAVE_FILES) }),
        ),
    )
    renderCategory(
        stringResource(R.string.cat_interface_info),
        listOf(
            Triple(Icons.Filled.Palette, stringResource(R.string.set_general_title), generalLiveSub to { onOpenPage(SettingsPage.GENERAL) }),
            Triple(Icons.Filled.Info, stringResource(R.string.set_about_title), aboutLiveSub to { onOpenPage(SettingsPage.ABOUT) }),
        ),
    )
}

@Composable
internal fun SettingsAudioPageContent(
    cfg: GrafxCoreConfig,
    dlg: SettingsDialogFlags,
) {
    StormDsPreferenceCategory(stringResource(R.string.aud_cat_output))
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.aud_enable),
        checked = !cfg.audioMuted,
        onCheckedChange = { enabled -> GrafxPrefs.updateCoreConfig { it.copy(audioMuted = !enabled) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.aud_mute_ff),
        checked = cfg.muteAudioOnFastForward,
        onCheckedChange = { m -> GrafxPrefs.updateCoreConfig { it.copy(muteAudioOnFastForward = m) } },
    )
    StormDsSeekBarPreferenceCard(
        title = stringResource(R.string.aud_master),
        valueText = "${(cfg.masterVolume * 100).roundToInt()}%",
        value = (cfg.masterVolume * 100f).coerceIn(0f, 200f),
        valueRange = 0f..200f,
        formatValue = { "${it.roundToInt()}%" },
        onValueChangeFinished = { v ->
            GrafxPrefs.updateCoreConfig { it.copy(masterVolume = (v / 100f).coerceIn(0f, 2.0f)) }
        },
    )
    StormDsPreferenceCategory(
        title = stringResource(R.string.aud_cat_dsp),
        hintText = stringResource(R.string.aud_interp_hermite_desc),
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.aud_latency_title),
        summary = when (cfg.audioLatencyMs) {
            6 -> stringResource(R.string.audio_latency_6ms)
            12 -> stringResource(R.string.audio_latency_12ms)
            else -> stringResource(R.string.aud_latency_ms_fmt, cfg.audioLatencyMs)
        },
        onClick = { dlg.showAudioLatencyChoice = true },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.audio_stereo_panorama_title),
        summary = if (cfg.audioStereoPanorama <= 0) {
            stringResource(R.string.audio_stereo_panorama_off)
        } else {
            stringResource(R.string.audio_stereo_panorama_level, cfg.audioStereoPanorama)
        },
        onClick = { dlg.showAudioStereoPanoramaChoice = true },
    )
    val interpLabel = stringResource(
        when (cfg.audioInterpMode) {
            NativeCore.INTERP_NEAREST -> R.string.aud_interp_nearest
            NativeCore.INTERP_HERMITE -> R.string.aud_interp_hermite
            else -> R.string.aud_interp_linear
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.aud_interp_title),
        summary = interpLabel,
        onClick = { dlg.showAudioInterpChoice = true },
    )
    val hpLabel = stringResource(
        when (cfg.audioHighpassMode) {
            NativeCore.HIGHPASS_ACCURATE -> R.string.aud_hp_accurate
            NativeCore.HIGHPASS_STRONG -> R.string.aud_hp_dc
            else -> R.string.off_label
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.aud_highpass),
        summary = hpLabel,
        onClick = { dlg.showAudioHighpassChoice = true },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.aud_drc),
        checked = cfg.dynamicRateControl,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(dynamicRateControl = c) } },
    )
}

@Composable
internal fun SettingsControlsPageContent(
    context: Context,
    cfg: GrafxCoreConfig,
    controlsTabSystem: ConsoleSystem,
    onControlsTabChange: (ConsoleSystem) -> Unit,
    onOpenGamepadPage: (Int) -> Unit,
    onOpenLayoutEditor: (ConsoleSystem) -> Unit,
    onOpenSkinDialog: (ConsoleSystem) -> Unit,
    onOpenOverlayDialog: (ConsoleSystem) -> Unit,
    dlg: SettingsDialogFlags,
) {
    StormDsPreferenceCategory(stringResource(R.string.ctrl_gamepad))
    StormDsPreferenceCard(
        title = "${stringResource(R.string.ctrl_gamepad)} - ${stringResource(R.string.player_1)}",
        summary = stringResource(R.string.ctrl_gamepad_sub),
        onClick = { onOpenGamepadPage(0) },
    )
    StormDsPreferenceCard(
        title = "${stringResource(R.string.ctrl_gamepad)} - ${stringResource(R.string.player_2)}",
        summary = stringResource(R.string.ctrl_gamepad_sub),
        onClick = { onOpenGamepadPage(1) },
    )

    StormDsPreferenceCategory(stringResource(R.string.ctrl_cat_touch_skins))
    StormPlatformDropdown(
        selectedSystem = controlsTabSystem,
        onSelectSystem = onControlsTabChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    )
    val ov = GrafxPrefs.overlayStates[controlsTabSystem]?.value ?: GrafxPrefs.getOverlayProfile(controlsTabSystem)
    val activeScreenPresetRes = when {
        ov.portraitScreen.useCustom || ov.landscapeScreen.useCustom -> R.string.screen_preset_custom
        ov.portraitScreen.screenPreset == 0 -> R.string.screen_preset_skin
        ov.portraitScreen.screenPreset == 2 -> R.string.screen_preset_fullscreen
        ov.portraitScreen.screenPreset == 3 -> R.string.screen_preset_integer
        else -> R.string.screen_preset_max_fit
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.ctrl_screen_fmt, controlsTabSystem.label),
        summary = stringResource(activeScreenPresetRes),
        onClick = { onOpenLayoutEditor(controlsTabSystem) },
    )
    val presetSummary = stringResource(OverlayLayoutPreset.fromKey(ov.layoutPreset).labelRes())
    val buttonStyleSummary = ButtonThemeManager.resolve(ov.buttonStyle, controlsTabSystem).localizedLabel()
    StormDsPreferenceCard(
        title = stringResource(R.string.ctrl_overlay_fmt, controlsTabSystem.label),
        summary = "$presetSummary - $buttonStyleSummary",
        onClick = { onOpenOverlayDialog(controlsTabSystem) },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.overlay_use_analog_stick),
        summary = stringResource(R.string.overlay_use_analog_stick_sub),
        checked = ov.useAnalogStick,
        onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(controlsTabSystem) { it.copy(useAnalogStick = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.ctrl_touch_controls),
        summary = stringResource(R.string.ctrl_touch_controls_sub),
        checked = cfg.showTouchControls,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showTouchControls = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.ctrl_hide_touch_gamepad),
        summary = stringResource(R.string.ctrl_hide_touch_gamepad_sub),
        checked = cfg.hideTouchOnGamepad,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(hideTouchOnGamepad = c) } },
    )
    if (cfg.hideTouchOnGamepad) {
        StormDsSwitchPreferenceCard(
            title = stringResource(R.string.ctrl_keep_hotkeys_gamepad),
            summary = stringResource(R.string.ctrl_keep_hotkeys_gamepad_sub),
            checked = cfg.keepHotkeysOnGamepad,
            onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(keepHotkeysOnGamepad = c) } },
        )
    }
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.ctrl_screen_view_lock),
        summary = stringResource(R.string.ctrl_screen_view_lock_sub),
        checked = cfg.screenViewLocked,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(screenViewLocked = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.set_touch_mouse_crosshair),
        summary = stringResource(R.string.set_touch_mouse_crosshair_sub),
        checked = cfg.showTouchMouseCrosshair,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showTouchMouseCrosshair = c) } },
    )

    StormDsPreferenceCategory(
        title = stringResource(R.string.ctrl_cat_right_stick),
        hintText = stringResource(R.string.right_stick_mode_auto_desc),
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.right_stick_show),
        summary = stringResource(R.string.right_stick_show_sub),
        checked = ov.showRightStick,
        onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(controlsTabSystem) { it.copy(showRightStick = c) } },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.right_stick_mode_title),
        summary = stringResource(ov.rightStickMode.labelRes()),
        onClick = { dlg.showRightStickModeChoice = true },
    )
    StormDsSeekBarPreferenceCard(
        title = stringResource(R.string.right_stick_deadzone),
        valueText = "${ov.rightStickDeadzonePercent}%",
        value = ov.rightStickDeadzonePercent.toFloat(),
        valueRange = 5f..50f,
        formatValue = { "${it.roundToInt()}%" },
        onValueChangeFinished = { v ->
            GrafxPrefs.updateOverlayProfile(controlsTabSystem) {
                it.copy(rightStickDeadzonePercent = v.roundToInt().coerceIn(5, 50))
            }
        },
    )
    StormDsSeekBarPreferenceCard(
        title = stringResource(R.string.right_stick_sensitivity),
        valueText = "%.1fx".format(ov.rightStickSensitivity),
        value = ov.rightStickSensitivity,
        valueRange = 0.5f..3.0f,
        formatValue = { "%.1fx".format(it) },
        onValueChangeFinished = { v ->
            val rounded = (v * 10f).roundToInt().coerceIn(5, 30) / 10f
            GrafxPrefs.updateOverlayProfile(controlsTabSystem) {
                it.copy(rightStickSensitivity = rounded)
            }
        },
    )
    StormDsPreferenceCategory(stringResource(R.string.gen_cat_speed))
    val ffSummary = when {
        cfg.fastForwardMultiplier <= 0f || cfg.fastForwardMultiplier >= 12f -> stringResource(R.string.ff_speed_unlimited)
        kotlin.math.abs(cfg.fastForwardMultiplier - 0.5f) < 0.08f -> "0.5x"
        kotlin.math.abs(cfg.fastForwardMultiplier - 1.5f) < 0.08f -> "1.5x"
        else -> "${cfg.fastForwardMultiplier.roundToInt().coerceIn(1, 8)}x"
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.gen_fast_forward_speed),
        summary = ffSummary,
        onClick = { dlg.showFastForwardSpeedChoice = true },
    )
    if (cfg.rewindEnabled) {
        StormDsPreferenceCard(
            title = stringResource(R.string.gen_rewind_speed),
            summary = formatRewindSpeedLabel(cfg.rewindSpeedMultiplier),
            onClick = { dlg.showRewindSpeedChoice = true },
        )
    }
}
