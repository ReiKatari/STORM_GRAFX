package com.stormgrafx.emulator.ui.settings

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.AppOrientation
import com.stormgrafx.emulator.ui.emulator.overlay.STORM_RW_SPEED_OPTIONS
import com.stormgrafx.emulator.model.GrafxCoreConfig
import com.stormgrafx.emulator.ui.common.StormChoiceOption
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.StormSettingsChoiceDialog
import com.stormgrafx.emulator.ui.theme.ACCENT_PRESETS
import com.stormgrafx.emulator.ui.theme.AppOrientationManager
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.Theme
import com.stormgrafx.emulator.ui.theme.watermelon
import com.stormgrafx.emulator.update.UpdateDownloadSource
import ru.stormgames.grafx.NativeCore
import kotlin.math.roundToInt

@Composable
internal fun SettingsChoiceModalsPart2(
    context: Context,
    cfg: GrafxCoreConfig,
    dlg: SettingsDialogFlags,
) {
    val colors = watermelon
    if (dlg.showAudioLatencyChoice) {
        val latencies = listOf(6, 12, 24, 48, 64, 96)
        val selIdx = latencies.indexOf(cfg.audioLatencyMs).let { if (it >= 0) it else 3 }
        val opts = latencies.map { ms ->
            val title = when (ms) {
                6 -> stringResource(R.string.audio_latency_6ms)
                12 -> stringResource(R.string.audio_latency_12ms)
                else -> stringResource(R.string.aud_latency_ms_fmt, ms)
            }
            StormChoiceOption(title = title)
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.aud_latency_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.GraphicEq,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = latencies.getOrElse(idx) { 48 }
                GrafxPrefs.updateCoreConfig { it.copy(audioLatencyMs = chosen) }
            },
            onDismiss = { dlg.showAudioLatencyChoice = false },
        )
    }

    if (dlg.showAudioStereoPanoramaChoice) {
        val levels = (0..12).toList()
        val selIdx = cfg.audioStereoPanorama.coerceIn(0, 12)
        val opts = levels.map { lv ->
            StormChoiceOption(
                title = if (lv == 0) {
                    stringResource(R.string.audio_stereo_panorama_off)
                } else {
                    stringResource(R.string.audio_stereo_panorama_level, lv)
                },
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.audio_stereo_panorama_title),
            subtitle = stringResource(R.string.audio_stereo_panorama_desc),
            icon = Icons.Filled.GraphicEq,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                GrafxPrefs.updateCoreConfig { it.copy(audioStereoPanorama = idx.coerceIn(0, 12)) }
            },
            onDismiss = { dlg.showAudioStereoPanoramaChoice = false },
        )
    }

    if (dlg.showAudioInterpChoice) {
        val interps = listOf(
            Triple(NativeCore.INTERP_NEAREST, R.string.aud_interp_nearest, R.string.aud_interp_nearest_desc),
            Triple(NativeCore.INTERP_LINEAR, R.string.aud_interp_linear, R.string.aud_interp_linear_desc),
            Triple(NativeCore.INTERP_HERMITE, R.string.aud_interp_hermite, R.string.aud_interp_hermite_desc),
        )
        val selIdx = interps.indexOfFirst { it.first == cfg.audioInterpMode }.coerceAtLeast(1)
        val opts = interps.map { (_, resId, descId) ->
            StormChoiceOption(title = stringResource(resId), subtitle = stringResource(descId))
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.aud_interp_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Tune,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = interps.getOrElse(idx) { interps[1] }.first
                GrafxPrefs.updateCoreConfig { it.copy(audioInterpMode = chosen) }
            },
            onDismiss = { dlg.showAudioInterpChoice = false },
        )
    }

    if (dlg.showPeriodicSaveChoice) {
        val intervals = listOf(0, 1, 5, 10)
        val selIdx = intervals.indexOf(cfg.periodicAutoSaveMin).coerceAtLeast(0)
        val opts = intervals.map { m ->
            val label = if (m == 0) stringResource(R.string.off_label) else stringResource(R.string.save_periodic_min_fmt, m)
            StormChoiceOption(title = label)
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.save_periodic_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Save,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = intervals.getOrElse(idx) { 0 }
                GrafxPrefs.updateCoreConfig { it.copy(periodicAutoSaveMin = chosen) }
            },
            onDismiss = { dlg.showPeriodicSaveChoice = false },
        )
    }

    if (dlg.showCardStyleChoice) {
        val styles = listOf(
            "3d_boxart" to R.string.card_style_3d,
            "glassmorphism" to R.string.card_style_glass,
            "flat_minimal" to R.string.card_style_minimal,
        )
        val selIdx = styles.indexOfFirst { it.first == AppThemeManager.cardStyleState.value }.coerceAtLeast(1)
        val opts = styles.map { (_, resId) -> StormChoiceOption(title = stringResource(resId)) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.card_style_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Palette,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = styles.getOrElse(idx) { styles[1] }.first
                AppThemeManager.updateCardStyle(context, chosen)
            },
            onDismiss = { dlg.showCardStyleChoice = false },
        )
    }

    if (dlg.showDisplayNameChoice) {
        val selIdx = cfg.romDisplayNameMode.coerceIn(0, 1)
        val opts = listOf(
            StormChoiceOption(title = stringResource(R.string.display_name_file)),
            StormChoiceOption(title = stringResource(R.string.display_name_header)),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.display_name_mode),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Folder,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GrafxPrefs.updateCoreConfig { it.copy(romDisplayNameMode = idx) } },
            onDismiss = { dlg.showDisplayNameChoice = false },
        )
    }

    if (dlg.showThemeChoice) {
        val themes = Theme.entries
        val selIdx = themes.indexOf(AppThemeManager.themeState.value).coerceAtLeast(0)
        val opts = themes.map { t -> StormChoiceOption(title = themeOptionLabel(t)) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.themes_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Palette,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                themes.getOrNull(idx)?.let { AppThemeManager.updateTheme(context, it) }
            },
            onDismiss = { dlg.showThemeChoice = false },
        )
    }

    if (dlg.showAccentChoice) {
        val selIdx = ACCENT_PRESETS.indexOfFirst { it.key == AppThemeManager.accentColorState.value }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.accents_title),
            subtitle = ACCENT_PRESETS[selIdx].localizedLabel(),
            icon = Icons.Filled.Palette,
            options = ACCENT_PRESETS.map { preset ->
                StormChoiceOption(
                    title = preset.localizedLabel(),
                    swatchColor = preset.previewColor,
                )
            },
            selectedIndex = selIdx,
            onSelect = { idx ->
                ACCENT_PRESETS.getOrNull(idx)?.let { AppThemeManager.updateAccent(context, it.key) }
            },
            onDismiss = { dlg.showAccentChoice = false },
        )
    }

    if (dlg.showLanguageChoice) {
        val langs = listOf(
            "system" to "\uD83C\uDF10 ${stringResource(R.string.language_system)}",
            "en" to "\uD83C\uDDFA\uD83C\uDDF8 English",
            "ru" to "\uD83C\uDDF7\uD83C\uDDFA Русский",
            "de" to "\uD83C\uDDE9\uD83C\uDDEA Deutsch",
            "fr" to "\uD83C\uDDEB\uD83C\uDDF7 Français",
            "es" to "\uD83C\uDDEA\uD83C\uDDF8 Español",
            "it" to "\uD83C\uDDEE\uD83C\uDDF9 Italiano",
            "pt-BR" to "\uD83C\uDDE7\uD83C\uDDF7 Português (BR)",
            "ja" to "\uD83C\uDDEF\uD83C\uDDF5 日本語",
            "zh-Hans" to "\uD83C\uDDE8\uD83C\uDDF3 简体中文",
            "ko" to "\uD83C\uDDF0\uD83C\uDDF7 한국어",
            "hi" to "\uD83C\uDDEE\uD83C\uDDF3 हिन्दी",
        )
        val selIdx = langs.indexOfFirst { it.first == cfg.appLanguage }.coerceAtLeast(0)
        val opts = langs.map { (_, label) -> StormChoiceOption(title = label) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.language_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Language,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val tag = langs.getOrElse(idx) { langs.first() }.first
                GrafxPrefs.updateCoreConfig { it.copy(appLanguage = tag) }
                GrafxPrefs.applyAppLanguage(tag)
            },
            onDismiss = { dlg.showLanguageChoice = false },
        )
    }

    if (dlg.showOrientationChoice) {
        val optsList = listOf(
            AppOrientation.AUTO to R.string.app_orientation_auto,
            AppOrientation.PORTRAIT to R.string.app_orientation_portrait,
            AppOrientation.LANDSCAPE to R.string.app_orientation_landscape,
        )
        val cur = AppOrientation.fromPrefValue(cfg.appOrientation)
        val selIdx = optsList.indexOfFirst { it.first == cur }.coerceAtLeast(0)
        val opts = optsList.map { (_, resId) -> StormChoiceOption(title = stringResource(resId)) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.app_orientation_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.AspectRatio,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                optsList.getOrNull(idx)?.first?.let { AppOrientationManager.applyAll(it) }
            },
            onDismiss = { dlg.showOrientationChoice = false },
        )
    }

    if (dlg.showFpsPositionChoice) {
        val selIdx = cfg.fpsCounterPosition.coerceIn(0, 3)
        val opts = listOf(
            StormChoiceOption(title = stringResource(R.string.fps_pos_top_left)),
            StormChoiceOption(title = stringResource(R.string.fps_pos_top_right)),
            StormChoiceOption(title = stringResource(R.string.fps_pos_bottom_left)),
            StormChoiceOption(title = stringResource(R.string.fps_pos_bottom_right)),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.fps_position_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GrafxPrefs.updateCoreConfig { it.copy(fpsCounterPosition = idx) } },
            onDismiss = { dlg.showFpsPositionChoice = false },
        )
    }

    if (dlg.showUpdateSourceChoice) {
        val sources = listOf(
            UpdateDownloadSource.ASK to stringResource(R.string.update_source_ask),
            UpdateDownloadSource.STORM_GAMES_WORLD to "STORM GAMES WORLD",
            UpdateDownloadSource.GITHUB to "GitHub",
        )
        val cur = UpdateDownloadSource.fromPreference(cfg.updateSourcePref)
        val selIdx = sources.indexOfFirst { it.first == cur }.coerceAtLeast(0)
        val opts = sources.map { StormChoiceOption(title = it.second) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.update_source_default),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.CloudDownload,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = sources.getOrElse(idx) { sources.first() }.first
                GrafxPrefs.updateCoreConfig { it.copy(updateSourcePref = chosen.preferenceValue) }
            },
            onDismiss = { dlg.showUpdateSourceChoice = false },
        )
    }

    if (dlg.showFastForwardSpeedChoice) {
        val speeds = listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f, 5.0f, 6.0f, 0.0f)
        val maxWord = stringResource(R.string.ff_speed_unlimited)
        val curSpeed = cfg.fastForwardMultiplier
        val selIdx = speeds.indexOfFirst { spd ->
            if (spd <= 0f) (curSpeed <= 0f || curSpeed >= 12f)
            else kotlin.math.abs(curSpeed - spd) < 0.1f
        }.let { if (it >= 0) it else 2 }
        val opts = speeds.map { sp ->
            val label = when {
                sp <= 0f -> maxWord
                kotlin.math.abs(sp - 0.5f) < 0.05f -> "0.5x"
                else -> "${sp.roundToInt()}x"
            }
            StormChoiceOption(title = label)
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.gen_fast_forward_speed),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = speeds.getOrElse(idx) { 2.0f }
                GrafxPrefs.updateCoreConfig { it.copy(fastForwardMultiplier = chosen) }
            },
            onDismiss = { dlg.showFastForwardSpeedChoice = false },
        )
    }

    if (dlg.showRewindSpeedChoice) {
        val rwOpts = STORM_RW_SPEED_OPTIONS
        val curRw = cfg.rewindSpeedMultiplier.coerceIn(0.5f, 4.0f)
        val selIdx = rwOpts.indices.minByOrNull { kotlin.math.abs(rwOpts[it].multiplier - curRw) } ?: 1
        val opts = rwOpts.map { opt -> StormChoiceOption(title = opt.label) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.gen_rewind_speed),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = rwOpts.getOrElse(idx) { rwOpts[1] }.multiplier
                GrafxPrefs.updateCoreConfig { it.copy(rewindSpeedMultiplier = chosen) }
            },
            onDismiss = { dlg.showRewindSpeedChoice = false },
        )
    }

    if (dlg.showRewindBufferChoice) {
        val sizes = listOf(4, 8, 16, 32, 64, 128)
        val selIdx = sizes.indexOfFirst { it >= cfg.rewindBufferMb }.let { if (it >= 0) it else 2 }
        val opts = sizes.map { mb -> StormChoiceOption(title = "$mb MB") }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.gen_rewind_buffer),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Memory,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = sizes.getOrElse(idx) { 16 }
                GrafxPrefs.updateCoreConfig { it.copy(rewindBufferMb = chosen) }
            },
            onDismiss = { dlg.showRewindBufferChoice = false },
        )
    }

    if (dlg.showResetAllConfirm) {
        StormDsDialogScaffold(
            onDismiss = { dlg.showResetAllConfirm = false },
            title = stringResource(R.string.reset_all_settings),
            icon = Icons.Filled.RestartAlt,
            iconTint = colors.red,
            maxWidth = 420.dp,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.reset_all_settings_confirm),
                    color = colors.text2,
                    fontSize = 13.5.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .clickable { dlg.showResetAllConfirm = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.cancel), color = colors.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.red)
                            .clickable {
                                GrafxPrefs.resetAllSettings()
                                dlg.showResetAllConfirm = false
                                Toast.makeText(context, context.getString(R.string.reset_all_done), Toast.LENGTH_SHORT).show()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.confirm), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun GridSelectChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = watermelon
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.green else colors.surface2)
            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (!enabled) colors.text2.copy(alpha = 0.45f) else if (selected) Color(0xFF05060A) else colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun themeOptionLabel(theme: Theme): String = stringResource(
    when (theme) {
        Theme.STORM_NIGHT -> R.string.theme_opt_night
        Theme.STORM_DAY -> R.string.theme_opt_day
        Theme.MIDNIGHT -> R.string.theme_opt_midnight
        Theme.CYBERPUNK -> R.string.theme_opt_cyberpunk
        Theme.GOTHIC -> R.string.theme_opt_gothic
        Theme.MATRIX -> R.string.theme_opt_matrix
        Theme.SOLAR -> R.string.theme_opt_solar
        Theme.SAKURA -> R.string.theme_opt_sakura
        Theme.CLASSIC_OLED -> R.string.theme_opt_classic_oled
    },
)
