package com.stormgrafx.emulator.ui.romdetails

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RetroArchShaderPreset
import com.stormgrafx.emulator.data.ShaderRepository
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.ui.common.StormChoiceOption
import com.stormgrafx.emulator.ui.common.StormSettingsChoiceDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun rememberPerGameShaderPresets(): List<RetroArchShaderPreset> {
    val context = LocalContext.current
    val presets by produceState(initialValue = emptyList<RetroArchShaderPreset>(), context) {
        value = withContext(Dispatchers.IO) { ShaderRepository.listPresets(context).filter { it.path.isNotBlank() } }
    }
    return presets
}

@Composable
internal fun shaderPresetTitle(preset: RetroArchShaderPreset): String =
    if (preset.displayNameRes != 0) stringResource(preset.displayNameRes) else preset.name

@Composable
internal fun resolvePerGameShaderLabel(path: String, presets: List<RetroArchShaderPreset>): String {
    if (path.isBlank() || path.equals("off", true) || path.equals("none", true)) return stringResource(R.string.pg_shader_off)
    val match = presets.firstOrNull { it.path == path || it.id == path }
    return if (match != null) shaderPresetTitle(match)
    else path.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.').ifBlank { path }
}

@Composable
internal fun PerGameGrafxShaderSectionImpl(
    rom: RomEntry,
    state: PerGameUnifiedState,
    onOpenShader: () -> Unit,
) {
    val presets = rememberPerGameShaderPresets()
    val globalPath = GrafxPrefs.getOverlayProfile(rom.consoleSystem).retroArchShaderPath
    val valStr = if (state.shaderOverride.isBlank()) {
        stringResource(R.string.use_global_with_value_fmt, resolvePerGameShaderLabel(globalPath, presets))
    } else {
        resolvePerGameShaderLabel(state.shaderOverride, presets)
    }
    PgGrafxSection(title = stringResource(R.string.pg_shader_override_title)) {
        PgGrafxRow(
            title = stringResource(R.string.pg_shader_override_title),
            value = valStr,
            showDivider = false,
            hintMessage = stringResource(R.string.pg_shader_override_hint),
            onClick = onOpenShader,
        )
    }
}

@Composable
internal fun PerGameGrafxShaderDialog(
    state: PerGameUnifiedState,
    onDismissAll: () -> Unit,
) {
    val presets = rememberPerGameShaderPresets()
    val opts = listOf("" to stringResource(R.string.use_global_setting), "off" to stringResource(R.string.pg_shader_off)) +
        presets.map { it.path to shaderPresetTitle(it) }
    val sel = opts.indexOfFirst { (k, _) ->
        if (state.shaderOverride.equals("none", true)) k == "off" else k == state.shaderOverride
    }.coerceAtLeast(0)
    StormSettingsChoiceDialog(
        title = stringResource(R.string.pg_shader_override_title),
        icon = Icons.Filled.Tune,
        options = opts.map { StormChoiceOption(title = it.second) },
        selectedIndex = sel,
        onSelect = { idx ->
            val chosen = opts.getOrElse(idx) { opts.first() }.first
            state.shaderOverride = chosen
            state.saveString("rom_override_shader", chosen)
        },
        onDismiss = onDismissAll,
    )
}
