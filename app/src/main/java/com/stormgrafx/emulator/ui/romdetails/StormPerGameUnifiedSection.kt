package com.stormgrafx.emulator.ui.romdetails

import android.content.SharedPreferences
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BezelRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.OverlayLayoutPreset
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.ui.common.StormChoiceOption
import com.stormgrafx.emulator.ui.common.StormHintTrigger
import com.stormgrafx.emulator.ui.common.StormSettingsChoiceDialog
import com.stormgrafx.emulator.ui.common.WatermelonCard
import com.stormgrafx.emulator.ui.common.WatermelonRowSeparator
import com.stormgrafx.emulator.ui.common.WatermelonSectionLabel
import com.stormgrafx.emulator.ui.common.WatermelonSwitch
import com.stormgrafx.emulator.ui.theme.watermelon
import ru.stormgames.grafx.NativeCore

private val GRAFX_AUDIO_LATENCIES = listOf(6, 12, 24, 48, 64, 96)
private val GRAFX_RES_SCALES = listOf(1, 2, 3, 4, 6, 8)
private val GRAFX_DPAD_MODES = listOf("" to R.string.use_global_setting, "CROSS" to R.string.pg_dpad_cross, "STICK" to R.string.pg_dpad_stick, "FLOATING" to R.string.pg_dpad_floating)

private val GRAFX_COMPILER_OPTIONS = listOf(
    -1 to R.string.use_global_setting,
    NativeCore.COMPILER_AUTO to R.string.compiler_profile_auto,
    NativeCore.COMPILER_COMPATIBILITY to R.string.compiler_profile_compatibility,
    NativeCore.COMPILER_BALANCED to R.string.compiler_profile_balanced,
    NativeCore.COMPILER_PERFORMANCE to R.string.compiler_profile_performance,
    NativeCore.COMPILER_ULTRA to R.string.compiler_profile_ultra,
)

private fun grafxCoreLabel(coreId: Int, autoLabel: String): String = when (coreId) {
    NativeCore.CORE_GEARGRAFX -> "Geargrafx (PCE/SGX)"
    NativeCore.CORE_BEETLE_PCE -> "Beetle PCE"
    NativeCore.CORE_BEETLE_PCFX -> "Beetle PC-FX"
    NativeCore.CORE_PC6001VX -> "PC6001VX"
    NativeCore.CORE_QUASI88 -> "QUASI88"
    NativeCore.CORE_NP2KAI -> "NP2kai (PC-98)"
    else -> autoLabel
}

private fun presetLabelRes(key: String): Int = when (OverlayLayoutPreset.fromKey(key)) {
    OverlayLayoutPreset.TURBOPAD -> R.string.preset_turbopad
    OverlayLayoutPreset.AVENUE_PAD_6 -> R.string.preset_avenue_pad_6
    OverlayLayoutPreset.FX_PAD -> R.string.preset_fx_pad
    OverlayLayoutPreset.NEC_COMPUTER_HYBRID -> R.string.preset_nec_computer
    OverlayLayoutPreset.COMPACT_MINIMAL -> R.string.preset_compact_minimal
    OverlayLayoutPreset.FLOATING_GLASS -> R.string.preset_floating_glass
    OverlayLayoutPreset.CUSTOM -> R.string.preset_custom
}

internal class PerGameUnifiedState(
    private val prefs: SharedPreferences,
    private val romKey: String,
    initialCore: Int,
) {
    var coreOverride by mutableIntStateOf(prefs.getInt("rom_override_core_$romKey", initialCore))
    var shaderOverride by mutableStateOf(prefs.getString("rom_override_shader_$romKey", "").orEmpty())
    var resScaleOverride by mutableIntStateOf(prefs.getInt("rom_override_res_scale_$romKey", -1))
    var bezelOverride by mutableStateOf(prefs.getString("rom_override_bezel_$romKey", "").orEmpty())
    var skinOverride by mutableStateOf(prefs.getString("rom_override_skin_$romKey", "").orEmpty())
    var audioLatencyOverride by mutableIntStateOf(prefs.getInt("rom_override_audio_latency_$romKey", -1))
    var stereoPanoramaOverride by mutableIntStateOf(prefs.getInt("rom_override_stereo_panorama_$romKey", -1))
    var layoutPresetOverride by mutableStateOf(prefs.getString("rom_override_layout_preset_$romKey", "").orEmpty())
    var dpadStyleOverride by mutableStateOf(prefs.getString("rom_override_dpad_style_$romKey", "").orEmpty())
    var compilerOverride by mutableIntStateOf(prefs.getInt("rom_override_compiler_$romKey", -1))
    var cheatsEnabledOverride by mutableIntStateOf(prefs.getInt("rom_override_cheats_enabled_$romKey", -1))

    val activeCount: Int
        get() = listOf(
            coreOverride >= 0, shaderOverride.isNotBlank(),
            resScaleOverride != -1,
            bezelOverride.isNotBlank(),
            skinOverride.isNotBlank(),
            audioLatencyOverride != -1,
            stereoPanoramaOverride != -1,
            layoutPresetOverride.isNotBlank(),
            dpadStyleOverride.isNotBlank(),
            compilerOverride != -1,
            cheatsEnabledOverride != -1,
        ).count { it }

    fun saveInt(key: String, value: Int, sentinel: Int = -1) {
        val ed = prefs.edit()
        if (value == sentinel) ed.remove("${key}_$romKey") else ed.putInt("${key}_$romKey", value)
        ed.apply()
    }

    fun saveString(key: String, value: String) {
        val ed = prefs.edit()
        if (value.isBlank()) ed.remove("${key}_$romKey") else ed.putString("${key}_$romKey", value)
        ed.apply()
    }

    fun resetAll() {
        coreOverride = -1; shaderOverride = ""
        resScaleOverride = -1
        bezelOverride = ""
        skinOverride = ""
        audioLatencyOverride = -1
        stereoPanoramaOverride = -1
        layoutPresetOverride = ""
        dpadStyleOverride = ""
        compilerOverride = -1
        cheatsEnabledOverride = -1
        prefs.edit()
            .remove("rom_override_core_$romKey")
            .remove("rom_override_shader_$romKey").remove("rom_override_res_scale_$romKey")
            .remove("rom_override_bezel_$romKey")
            .remove("rom_override_skin_$romKey")
            .remove("rom_override_audio_latency_$romKey")
            .remove("rom_override_stereo_panorama_$romKey")
            .remove("rom_override_layout_preset_$romKey")
            .remove("rom_override_dpad_style_$romKey")
            .remove("rom_override_compiler_$romKey")
            .remove("rom_override_cheats_enabled_$romKey")
            .apply()
    }
}

@Composable
internal fun rememberPerGameUnifiedState(
    prefs: SharedPreferences,
    romKey: String,
    initialCore: Int,
): PerGameUnifiedState = remember(romKey) { PerGameUnifiedState(prefs, romKey, initialCore) }

@Composable
internal fun PgGrafxSection(
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        WatermelonSectionLabel(title)
        WatermelonCard(content = content)
    }
}

@Composable
internal fun PgGrafxRow(
    title: String,
    value: String,
    showDivider: Boolean,
    hintMessage: String,
    onClick: () -> Unit,
) {
    val colors = watermelon
    if (showDivider) WatermelonRowSeparator()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 15.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = colors.text,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(6.dp))
        StormHintTrigger(title = title, message = hintMessage)
        Spacer(Modifier.width(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.widthIn(max = 190.dp)) {
            Text(
                text = value,
                color = colors.text2,
                fontSize = 12.5.sp,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.text3,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
internal fun PgGrafxToggleRow(
    title: String,
    subtitle: String,
    isOn: Boolean,
    showDivider: Boolean,
    hintMessage: String,
    onToggle: (Boolean) -> Unit,
) {
    val colors = watermelon
    if (showDivider) WatermelonRowSeparator()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!isOn) }
            .heightIn(min = 48.dp)
            .padding(horizontal = 15.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.text, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = colors.text3, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(6.dp))
        StormHintTrigger(title = title, message = hintMessage)
        Spacer(Modifier.width(12.dp))
        WatermelonSwitch(checked = isOn, onCheckedChange = onToggle)
    }
}

@Composable
internal fun PerGameGrafxCoreAndCompilerSection(
    state: PerGameUnifiedState,
    onOpenCore: () -> Unit,
    onOpenCompiler: () -> Unit,
) {
    val cfg = GrafxPrefs.coreConfigState.value
    val autoLbl = stringResource(R.string.pg_core_auto)
    val coreVal = if (state.coreOverride < 0) {
        stringResource(R.string.use_global_with_value_fmt, grafxCoreLabel(cfg.preferredCorePce, autoLbl))
    } else {
        grafxCoreLabel(state.coreOverride, autoLbl)
    }
    val globalCompRes = GRAFX_COMPILER_OPTIONS.firstOrNull { it.first == cfg.stormCompilerMode }?.second
        ?: R.string.compiler_profile_auto
    val compVal = if (state.compilerOverride == -1) {
        stringResource(R.string.use_global_with_value_fmt, stringResource(globalCompRes))
    } else {
        stringResource(GRAFX_COMPILER_OPTIONS.firstOrNull { it.first == state.compilerOverride }?.second ?: globalCompRes)
    }
    PgGrafxSection(title = stringResource(R.string.pg_core_section)) {
        PgGrafxRow(
            title = stringResource(R.string.pg_core_engine_title),
            value = coreVal,
            showDivider = false,
            hintMessage = stringResource(R.string.pg_core_engine_hint),
            onClick = onOpenCore,
        )
        PgGrafxRow(
            title = stringResource(R.string.pg_compiler_section),
            value = compVal,
            showDivider = true,
            hintMessage = stringResource(R.string.pg_compiler_mode_hint),
            onClick = onOpenCompiler,
        )
    }
}

@Composable
internal fun PerGameGrafxShaderSection(rom: RomEntry, state: PerGameUnifiedState, onOpenShader: () -> Unit) = PerGameGrafxShaderSectionImpl(rom, state, onOpenShader)

@Composable
internal fun PerGameGrafxResScaleSection(
    state: PerGameUnifiedState,
    onOpenResScale: () -> Unit,
) {
    val cfg = GrafxPrefs.coreConfigState.value
    val valStr = if (state.resScaleOverride == -1) {
        stringResource(R.string.use_global_with_value_fmt, stringResource(R.string.vid_scale_native_fmt, cfg.resolutionScale))
    } else {
        stringResource(R.string.vid_scale_native_fmt, state.resScaleOverride)
    }
    PgGrafxSection(title = stringResource(R.string.pg_video_res_scale_title)) {
        PgGrafxRow(
            title = stringResource(R.string.pg_video_res_scale_title),
            value = valStr,
            showDivider = false,
            hintMessage = stringResource(R.string.pg_video_res_scale_hint),
            onClick = onOpenResScale,
        )
    }
}

@Composable
internal fun PerGameGrafxBezelSkinSection(
    rom: RomEntry,
    state: PerGameUnifiedState,
    onOpenBezel: () -> Unit,
    onOpenSkin: () -> Unit,
) {
    val context = LocalContext.current
    val globalBezel = remember(rom.consoleSystem) { GrafxPrefs.getSkinDisplayLabel(context, rom.consoleSystem) }
    val bezelVal = when (state.bezelOverride) {
        "" -> stringResource(R.string.use_global_with_value_fmt, globalBezel)
        "off" -> stringResource(R.string.skin_bezel_none)
        else -> BezelRepository.findByKey(state.bezelOverride, context)?.title ?: state.bezelOverride
    }
    val globalSkin = stringResource(if (GrafxPrefs.getOverlayProfile(rom.consoleSystem).enable3dShell) R.string.pg_skin_force_on else R.string.pg_skin_force_off)
    val skinVal = when (state.skinOverride) {
        "on" -> stringResource(R.string.pg_skin_force_on)
        "off" -> stringResource(R.string.pg_skin_force_off)
        else -> stringResource(R.string.use_global_with_value_fmt, globalSkin)
    }
    PgGrafxSection(title = stringResource(R.string.pg_bezel_skin_section)) {
        PgGrafxRow(
            title = stringResource(R.string.pg_bezel_override_title),
            value = bezelVal,
            showDivider = false,
            hintMessage = stringResource(R.string.pg_bezel_override_hint),
            onClick = onOpenBezel,
        )
        PgGrafxRow(
            title = stringResource(R.string.pg_skin_override_title),
            value = skinVal,
            showDivider = true,
            hintMessage = stringResource(R.string.pg_skin_override_hint),
            onClick = onOpenSkin,
        )
    }
}

@Composable
internal fun PerGameGrafxAudioControlsCheatsSections(
    rom: RomEntry,
    romKey: String,
    state: PerGameUnifiedState,
    onOpenLatency: () -> Unit,
    onOpenPanorama: () -> Unit,
    onOpenLayoutPreset: () -> Unit,
    onOpenDpadStyle: () -> Unit,
    onOpenCheats: () -> Unit,
) {
    val cfg = GrafxPrefs.coreConfigState.value
    val overlay = GrafxPrefs.getOverlayProfile(rom.consoleSystem)
    val cheats = remember(romKey) { GrafxPrefs.getCheatsForRom(romKey) }

    val globalLat = when (cfg.audioLatencyMs) {
        6 -> stringResource(R.string.audio_latency_6ms)
        12 -> stringResource(R.string.audio_latency_12ms)
        else -> stringResource(R.string.aud_latency_ms_fmt, cfg.audioLatencyMs)
    }
    val latVal = if (state.audioLatencyOverride == -1) {
        stringResource(R.string.use_global_with_value_fmt, globalLat)
    } else when (state.audioLatencyOverride) {
        6 -> stringResource(R.string.audio_latency_6ms)
        12 -> stringResource(R.string.audio_latency_12ms)
        else -> stringResource(R.string.aud_latency_ms_fmt, state.audioLatencyOverride)
    }
    val globalPano = cfg.audioStereoPanorama.coerceIn(0, 12)
    val globalPanoLbl = if (globalPano == 0) stringResource(R.string.audio_stereo_panorama_off) else stringResource(R.string.audio_stereo_panorama_level, globalPano)
    val panoVal = when (state.stereoPanoramaOverride) {
        -1 -> stringResource(R.string.use_global_with_value_fmt, globalPanoLbl)
        0 -> stringResource(R.string.audio_stereo_panorama_off)
        else -> stringResource(R.string.audio_stereo_panorama_level, state.stereoPanoramaOverride)
    }
    val presetVal = if (state.layoutPresetOverride.isBlank()) {
        stringResource(R.string.use_global_with_value_fmt, stringResource(presetLabelRes(overlay.layoutPreset)))
    } else {
        stringResource(presetLabelRes(state.layoutPresetOverride))
    }
    val globalDpadKey = when (overlay.leftControlMode) {
        1 -> "STICK"
        2 -> "FLOATING"
        else -> "CROSS"
    }
    val globalDpadRes = GRAFX_DPAD_MODES.firstOrNull { it.first == globalDpadKey }?.second ?: R.string.pg_dpad_cross
    val dpadVal = if (state.dpadStyleOverride.isBlank()) {
        stringResource(R.string.use_global_with_value_fmt, stringResource(globalDpadRes))
    } else {
        stringResource(GRAFX_DPAD_MODES.firstOrNull { it.first == state.dpadStyleOverride }?.second ?: globalDpadRes)
    }

    PgGrafxSection(title = stringResource(R.string.pg_audio_section)) {
        PgGrafxRow(
            title = stringResource(R.string.aud_latency_title),
            value = latVal,
            showDivider = false,
            hintMessage = stringResource(R.string.pg_audio_latency_hint),
            onClick = onOpenLatency,
        )
        PgGrafxRow(
            title = stringResource(R.string.audio_stereo_panorama_title),
            value = panoVal,
            showDivider = true,
            hintMessage = stringResource(R.string.pg_audio_panorama_hint),
            onClick = onOpenPanorama,
        )
    }
    PgGrafxSection(title = stringResource(R.string.pg_controls_section)) {
        PgGrafxRow(
            title = stringResource(R.string.pg_layout_preset_title),
            value = presetVal,
            showDivider = false,
            hintMessage = stringResource(R.string.pg_layout_preset_hint),
            onClick = onOpenLayoutPreset,
        )
        PgGrafxRow(
            title = stringResource(R.string.pg_dpad_style_title),
            value = dpadVal,
            showDivider = true,
            hintMessage = stringResource(R.string.pg_dpad_style_hint),
            onClick = onOpenDpadStyle,
        )
    }
    PgGrafxSection(title = stringResource(R.string.pg_cheats_section)) {
        PgGrafxToggleRow(
            title = stringResource(R.string.pg_cheats_enabled_title),
            subtitle = stringResource(R.string.pg_cheats_enabled_sub),
            isOn = state.cheatsEnabledOverride != 0,
            showDivider = false,
            hintMessage = stringResource(R.string.pg_cheats_open_hint),
            onToggle = { on ->
                state.cheatsEnabledOverride = if (on) 1 else 0
                state.saveInt("rom_override_cheats_enabled", state.cheatsEnabledOverride)
            },
        )
        PgGrafxRow(
            title = stringResource(R.string.pg_cheats_open_title),
            value = stringResource(R.string.pg_cheats_count_value, cheats.count { it.enabled }, cheats.size),
            showDivider = true,
            hintMessage = stringResource(R.string.pg_cheats_open_hint),
            onClick = onOpenCheats,
        )
    }
}

@Composable
internal fun PerGameGrafxUnifiedDialogs(
    rom: RomEntry,
    state: PerGameUnifiedState,
    showCore: Boolean,
    showCompiler: Boolean,
    showResScale: Boolean,
    showBezel: Boolean, showShader: Boolean = false,
    showSkin: Boolean,
    showLatency: Boolean,
    showPanorama: Boolean,
    showLayoutPreset: Boolean,
    showDpadStyle: Boolean,
    onSetCoreOverride: (Int) -> Unit,
    onDismissAll: () -> Unit,
) {
    val context = LocalContext.current
    if (showCore) {
        val autoLbl = stringResource(R.string.pg_core_auto)
        val coreIds = listOf(-1, NativeCore.CORE_AUTO, NativeCore.CORE_GEARGRAFX, NativeCore.CORE_BEETLE_PCE, NativeCore.CORE_BEETLE_PCFX, NativeCore.CORE_PC6001VX, NativeCore.CORE_QUASI88, NativeCore.CORE_NP2KAI)
        val opts = coreIds.map { id ->
            id to if (id == -1) stringResource(R.string.use_global_setting) else grafxCoreLabel(id, autoLbl)
        }
        val sel = opts.indexOfFirst { it.first == state.coreOverride }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.pg_core_engine_title),
            icon = Icons.Filled.Memory,
            options = opts.map { StormChoiceOption(title = it.second) },
            selectedIndex = sel,
            onSelect = { idx ->
                val chosen = opts.getOrElse(idx) { opts.first() }.first
                state.coreOverride = chosen
                state.saveInt("rom_override_core", chosen)
                onSetCoreOverride(chosen)
            },
            onDismiss = onDismissAll,
        )
    }
    if (showCompiler) {
        val sel = GRAFX_COMPILER_OPTIONS.indexOfFirst { it.first == state.compilerOverride }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.pg_compiler_section),
            icon = Icons.Filled.Speed,
            options = GRAFX_COMPILER_OPTIONS.map { StormChoiceOption(title = stringResource(it.second)) },
            selectedIndex = sel,
            onSelect = { idx ->
                val chosen = GRAFX_COMPILER_OPTIONS.getOrElse(idx) { GRAFX_COMPILER_OPTIONS.first() }.first
                state.compilerOverride = chosen
                state.saveInt("rom_override_compiler", chosen)
            },
            onDismiss = onDismissAll,
        )
    }
    if (showResScale) {
        val opts = listOf(-1) + GRAFX_RES_SCALES
        val sel = opts.indexOf(state.resScaleOverride).coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.pg_video_res_scale_title),
            icon = Icons.Filled.AspectRatio,
            options = opts.map { sc ->
                val lbl = if (sc == -1) stringResource(R.string.use_global_setting) else stringResource(R.string.vid_scale_native_fmt, sc)
                StormChoiceOption(title = lbl)
            },
            selectedIndex = sel,
            onSelect = { idx ->
                val chosen = opts.getOrElse(idx) { -1 }
                state.resScaleOverride = chosen
                state.saveInt("rom_override_res_scale", chosen)
            },
            onDismiss = onDismissAll,
        )
    }
    if (showShader) PerGameGrafxShaderDialog(state, onDismissAll)
    if (showBezel) {
        val sysBezels = remember(rom.consoleSystem) { BezelRepository.forSystem(rom.consoleSystem, context) }
        val opts = listOf("" to stringResource(R.string.use_global_setting), "off" to stringResource(R.string.skin_bezel_none)) +
            sysBezels.map { it.key to it.title }
        val sel = opts.indexOfFirst { it.first == state.bezelOverride }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.pg_bezel_override_title),
            icon = Icons.Filled.Palette,
            options = opts.map { StormChoiceOption(title = it.second) },
            selectedIndex = sel,
            onSelect = { idx ->
                val chosen = opts.getOrElse(idx) { opts.first() }.first
                state.bezelOverride = chosen
                state.saveString("rom_override_bezel", chosen)
            },
            onDismiss = onDismissAll,
        )
    }
    if (showSkin) {
        val opts = listOf("" to R.string.use_global_setting, "on" to R.string.pg_skin_force_on, "off" to R.string.pg_skin_force_off)
        val sel = opts.indexOfFirst { it.first == state.skinOverride }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.pg_skin_override_title),
            icon = Icons.Filled.Layers,
            options = opts.map { StormChoiceOption(title = stringResource(it.second)) },
            selectedIndex = sel,
            onSelect = { idx ->
                val chosen = opts.getOrElse(idx) { opts.first() }.first
                state.skinOverride = chosen
                state.saveString("rom_override_skin", chosen)
            },
            onDismiss = onDismissAll,
        )
    }
    if (showLatency) {
        val opts = listOf(-1) + GRAFX_AUDIO_LATENCIES
        val sel = opts.indexOf(state.audioLatencyOverride).coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.aud_latency_title),
            icon = Icons.Filled.VolumeUp,
            options = opts.map { ms ->
                val lbl = when (ms) {
                    -1 -> stringResource(R.string.use_global_setting)
                    6 -> stringResource(R.string.audio_latency_6ms)
                    12 -> stringResource(R.string.audio_latency_12ms)
                    else -> stringResource(R.string.aud_latency_ms_fmt, ms)
                }
                StormChoiceOption(title = lbl)
            },
            selectedIndex = sel,
            onSelect = { idx ->
                val chosen = opts.getOrElse(idx) { -1 }
                state.audioLatencyOverride = chosen
                state.saveInt("rom_override_audio_latency", chosen)
            },
            onDismiss = onDismissAll,
        )
    }
    if (showPanorama) {
        val opts = listOf(-1) + (0..12).toList()
        val sel = opts.indexOf(state.stereoPanoramaOverride).coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.audio_stereo_panorama_title),
            icon = Icons.Filled.GraphicEq,
            options = opts.map { lv ->
                val lbl = when (lv) {
                    -1 -> stringResource(R.string.use_global_setting)
                    0 -> stringResource(R.string.audio_stereo_panorama_off)
                    else -> stringResource(R.string.audio_stereo_panorama_level, lv)
                }
                StormChoiceOption(title = lbl)
            },
            selectedIndex = sel,
            onSelect = { idx ->
                val chosen = opts.getOrElse(idx) { -1 }
                state.stereoPanoramaOverride = chosen
                state.saveInt("rom_override_stereo_panorama", chosen)
            },
            onDismiss = onDismissAll,
        )
    }
    if (showLayoutPreset) {
        val opts = listOf("" to R.string.use_global_setting) +
            OverlayLayoutPreset.entries.filter { it != OverlayLayoutPreset.CUSTOM }.map { it.key to presetLabelRes(it.key) }
        val sel = opts.indexOfFirst { it.first == state.layoutPresetOverride }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.pg_layout_preset_title),
            icon = Icons.Filled.SportsEsports,
            options = opts.map { StormChoiceOption(title = stringResource(it.second)) },
            selectedIndex = sel,
            onSelect = { idx ->
                val chosen = opts.getOrElse(idx) { opts.first() }.first
                state.layoutPresetOverride = chosen
                state.saveString("rom_override_layout_preset", chosen)
            },
            onDismiss = onDismissAll,
        )
    }
    if (showDpadStyle) {
        val sel = GRAFX_DPAD_MODES.indexOfFirst { it.first == state.dpadStyleOverride }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.pg_dpad_style_title),
            icon = Icons.Filled.Bolt,
            options = GRAFX_DPAD_MODES.map { StormChoiceOption(title = stringResource(it.second)) },
            selectedIndex = sel,
            onSelect = { idx ->
                val chosen = GRAFX_DPAD_MODES.getOrElse(idx) { GRAFX_DPAD_MODES.first() }.first
                state.dpadStyleOverride = chosen
                state.saveString("rom_override_dpad_style", chosen)
            },
            onDismiss = onDismissAll,
        )
    }
}
