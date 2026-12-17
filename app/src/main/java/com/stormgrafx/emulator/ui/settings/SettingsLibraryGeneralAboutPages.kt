package com.stormgrafx.emulator.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.size
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stormgrafx.emulator.BuildConfig
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BoxArtRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.AppOrientation
import com.stormgrafx.emulator.model.GrafxCoreConfig
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCard
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCategory
import com.stormgrafx.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormgrafx.emulator.ui.theme.ACCENT_PRESETS
import com.stormgrafx.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import com.stormgrafx.emulator.ui.theme.watermelon
import com.stormgrafx.emulator.vulkandriver.GraphicsTelemetry
import com.stormgrafx.emulator.update.UpdateDownloadSource
import ru.stormgames.grafx.NativeCore
import kotlin.math.roundToInt

@Composable
internal fun SettingsLibraryPageContent(
    context: Context,
    cfg: GrafxCoreConfig,
    onAddRomFolder: () -> Unit,
    dlg: SettingsDialogFlags,
) {
    val colors = watermelon
    val romFolders = GrafxPrefs.romFoldersState.value
    StormDsPreferenceCategory(stringResource(R.string.rom_folders_section))
    if (romFolders.isEmpty()) {
        StormDsPreferenceCard(
            title = stringResource(R.string.rom_folders_section),
            summary = stringResource(R.string.rom_folders_empty),
        )
    } else {
        val internalStorageLabel = stringResource(R.string.set_storage_internal)
        val sdStorageLabel = stringResource(R.string.set_storage_sd)
        romFolders.forEach { uriStr ->
            val (folderTitle, folderSubtitle) = remember(uriStr, internalStorageLabel, sdStorageLabel) {
                formatSafFolderLabel(uriStr, internalStorageLabel, sdStorageLabel)
            }
            StormDsPreferenceCard(
                title = folderTitle,
                summary = folderSubtitle,
                trailing = {
                    IconButton(
                        onClick = {
                            runCatching {
                                context.contentResolver.releasePersistableUriPermission(
                                    Uri.parse(uriStr),
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                                )
                            }
                            GrafxPrefs.removeRomFolder(uriStr)
                        },
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.remove_rom_folder),
                            tint = colors.red,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
        }
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.add_rom_folder),
        summary = stringResource(R.string.rom_folders_count_fmt, romFolders.size),
        onClick = onAddRomFolder,
    )

    StormDsPreferenceCategory(stringResource(R.string.sgw_store_title))
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.sgw_direct_play_title),
        summary = stringResource(R.string.sgw_direct_play_sub),
        checked = cfg.sgwDirectPlayEnabled,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(sgwDirectPlayEnabled = c) } },
    )

    StormDsPreferenceCategory(stringResource(R.string.sec_covers))
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.toggle_libretro_covers),
        summary = stringResource(R.string.toggle_libretro_covers_sub),
        checked = cfg.showLibretroCovers,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showLibretroCovers = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.toggle_ra_covers),
        summary = stringResource(R.string.toggle_ra_covers_sub),
        checked = cfg.showRaCovers,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showRaCovers = c) } },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.clear_cover_cache),
        summary = "BoxArt + RetroAchievements",
        onClick = {
            val removed = BoxArtRepository.clearAllCachedCovers(context)
            GrafxPrefs.coverCacheGenState.value++
            Toast.makeText(context, context.getString(R.string.toast_covers_cleared, removed), Toast.LENGTH_SHORT).show()
        },
    )

    StormDsPreferenceCategory(stringResource(R.string.sec_badges))
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.toggle_platform_badge),
        checked = cfg.showPlatformBadge,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showPlatformBadge = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.toggle_region_badge),
        checked = cfg.showRegionBadge,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showRegionBadge = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.toggle_hw_badges),
        checked = cfg.showHardwareBadges,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showHardwareBadges = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.toggle_ra_badge),
        checked = cfg.showRaBadge,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showRaBadge = c) } },
    )

    StormDsPreferenceCategory(stringResource(R.string.display_name_mode))
    StormDsPreferenceCard(
        title = stringResource(R.string.display_name_mode),
        summary = stringResource(if (cfg.romDisplayNameMode == 1) R.string.display_name_header else R.string.display_name_file),
        onClick = { dlg.showDisplayNameChoice = true },
    )
}

@Composable
internal fun SettingsGeneralPageContent(
    cfg: GrafxCoreConfig,
    cardStyleLabel: String,
    onExportBackup: () -> Unit,
    dlg: SettingsDialogFlags,
) {
    val colors = watermelon
    val fpsPositionResList = listOf(
        R.string.fps_pos_top_left,
        R.string.fps_pos_top_right,
        R.string.fps_pos_bottom_left,
        R.string.fps_pos_bottom_right,
    )
    val currentOrientation = AppOrientation.fromPrefValue(cfg.appOrientation)
    val orientationLabel = stringResource(
        when (currentOrientation) {
            AppOrientation.PORTRAIT -> R.string.app_orientation_portrait
            AppOrientation.LANDSCAPE -> R.string.app_orientation_landscape
            AppOrientation.AUTO -> R.string.app_orientation_auto
        },
    )

    val activeAccent = ACCENT_PRESETS.firstOrNull { it.key == AppThemeManager.accentColorState.value }
        ?: ACCENT_PRESETS.first()
    StormDsPreferenceCategory(stringResource(R.string.gen_cat_appearance))
    StormDsPreferenceCard(
        title = stringResource(R.string.themes_title),
        summary = themeOptionLabel(AppThemeManager.themeState.value),
        onClick = { dlg.showThemeChoice = true },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.accents_title),
        summary = activeAccent.localizedLabel(),
        onClick = { dlg.showAccentChoice = true },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.card_style_title),
        summary = cardStyleLabel,
        onClick = { dlg.showCardStyleChoice = true },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.app_orientation_title),
        summary = orientationLabel,
        onClick = { dlg.showOrientationChoice = true },
    )

    StormDsPreferenceCategory(stringResource(R.string.gen_cat_speed))
    StormDsPreferenceCard(
        title = stringResource(R.string.gen_fast_forward_speed),
        summary = "${cfg.fastForwardMultiplier.roundToInt()}x",
        onClick = { dlg.showFastForwardSpeedChoice = true },
    )
    if (cfg.rewindEnabled) {
        StormDsPreferenceCard(
            title = stringResource(R.string.gen_rewind_speed),
            summary = formatRewindSpeedLabel(cfg.rewindSpeedMultiplier),
            onClick = { dlg.showRewindSpeedChoice = true },
        )
    }
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.ctrl_fast_forward_section),
        summary = stringResource(if (cfg.fastForwardMode.equals("toggle", ignoreCase = true)) R.string.ctrl_ff_mode_toggle else R.string.ctrl_ff_mode_hold),
        checked = cfg.fastForwardMode.equals("toggle", ignoreCase = true),
        onCheckedChange = { toggle -> GrafxPrefs.updateCoreConfig { it.copy(fastForwardMode = if (toggle) "toggle" else "hold") } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.sys_rewind),
        checked = cfg.rewindEnabled,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(rewindEnabled = c) } },
    )
    if (cfg.rewindEnabled) {
        StormDsPreferenceCard(
            title = stringResource(R.string.gen_rewind_buffer),
            summary = "${cfg.rewindBufferMb} MB",
            onClick = { dlg.showRewindBufferChoice = true },
        )
    }

    StormDsPreferenceCategory(stringResource(R.string.gen_cat_pause))
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.pause_extended_menu),
        summary = stringResource(R.string.general_extended_pause_sub),
        checked = cfg.extendedPauseMenu,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(extendedPauseMenu = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.fps_counter_title),
        summary = stringResource(R.string.fps_counter_sub),
        checked = cfg.showFpsCounter,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showFpsCounter = c) } },
    )
    if (cfg.showFpsCounter) {
        StormDsPreferenceCard(
            title = stringResource(R.string.fps_position_title),
            summary = stringResource(fpsPositionResList[cfg.fpsCounterPosition.coerceIn(0, 3)]),
            onClick = { dlg.showFpsPositionChoice = true },
        )
    }

    StormDsPreferenceCategory(stringResource(R.string.gen_cat_backup))
    StormDsPreferenceCard(
        title = stringResource(R.string.export_backup),
        summary = stringResource(R.string.export_backup_sub),
        onClick = onExportBackup,
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.reset_all_settings),
        summary = stringResource(R.string.reset_all_settings_sub),
        iconTint = colors.red,
        onClick = { dlg.showResetAllConfirm = true },
    )
}

@Composable
internal fun SettingsAboutPageContent(
    context: Context,
    cfg: GrafxCoreConfig,
    cleanAppVer: String,
    vkSupported: Boolean,
    vkGpuName: String,
    gfxTelemetry: GraphicsTelemetry,
    librashaderReady: Boolean,
    updateStatus: String?,
    onRunManualUpdateCheck: () -> Unit,
    dlg: SettingsDialogFlags,
) {
    val cleanCoreVer = runCatching { NativeCore.nativeVersion() }
        .getOrDefault(cleanAppVer)
        .trim()
        .removePrefix("v")
        .removePrefix("V")

    StormDsPreferenceCategory(stringResource(R.string.set_about_title))
    StormDsPreferenceCard(
        title = "STORM GRAFX",
        summary = stringResource(R.string.about_app_desc),
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.about_version_title),
        summary = "$cleanAppVer (${BuildConfig.VERSION_CODE})",
    )
    val diagVkVer = if (vkSupported) gfxTelemetry.vulkanDeviceApi.ifBlank { gfxTelemetry.vulkanInstanceApi }.ifBlank { "1.0" } else "N/A"
    StormDsPreferenceCard(
        title = stringResource(R.string.about_device_info_title),
        summary = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) | ${GrafxPrefs.detectedPrimaryAbi} | ${GrafxPrefs.detectedTotalRamMb} MB | OpenGL ES ${gfxTelemetry.glesVersion} (minimum 3.0) | Vulkan $diagVkVer (minimum 1.0)",
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.about_copy_diagnostics),
        summary = stringResource(R.string.about_copy_diagnostics_sub),
        onClick = {
            val diag = buildString {
                appendLine("App: STORM GRAFX $cleanAppVer (${BuildConfig.VERSION_CODE})")
                appendLine("NativeLib: $cleanCoreVer")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
                appendLine("ABI: ${GrafxPrefs.detectedPrimaryAbi}, RAM: ${GrafxPrefs.detectedTotalRamMb} MB")
                appendLine("GPU: ${vkGpuName.ifBlank { "Unknown" }}")
                appendLine("OpenGL ES: ${gfxTelemetry.glesVersion} (minimum 3.0)")
                appendLine("Vulkan: $diagVkVer (minimum 1.0)")
                appendLine("Renderer: ${if (cfg.graphicsBackend == 1 && vkSupported) "Vulkan" else "OpenGL"}, Librashader: $librashaderReady")
            }.trim()
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("STORM GRAFX DIAGNOSTICS", diag))
            Toast.makeText(context, context.getString(R.string.about_diagnostics_copied), Toast.LENGTH_SHORT).show()
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.about_github_title),
        summary = "github.com/ReiKatari/STORM_GRAFX",
        onClick = {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ReiKatari/STORM_GRAFX")))
            }
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.about_sgw_title),
        summary = stringResource(R.string.about_sgw_sub),
        onClick = {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://stormgamesworld.ru")))
            }
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.about_privacy_policy),
        summary = stringResource(R.string.about_privacy_policy_sub),
        onClick = {
            runCatching {
                context.startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://github.com/ReiKatari/STORM_GRAFX/blob/main/PRIVACY_POLICY.md"),
                    ),
                )
            }
        },
    )

    // Stable-only Updates section
    StormDsPreferenceCategory(stringResource(R.string.pref_cat_updates))
    val updateSourceLabel = when (UpdateDownloadSource.fromPreference(cfg.updateSourcePref)) {
        UpdateDownloadSource.STORM_GAMES_WORLD -> "STORM GAMES WORLD"
        UpdateDownloadSource.GITHUB -> "GitHub"
        UpdateDownloadSource.ASK -> stringResource(R.string.update_source_ask)
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.check_updates),
        summary = updateStatus ?: stringResource(R.string.check_updates_summary),
        icon = Icons.Filled.Refresh,
        onClick = onRunManualUpdateCheck,
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.auto_check_updates),
        summary = stringResource(R.string.auto_check_updates_summary),
        checked = cfg.autoCheckUpdates,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(autoCheckUpdates = c) } },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.update_source_default),
        summary = updateSourceLabel,
        onClick = { dlg.showUpdateSourceChoice = true },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.auto_check_game_updates),
        summary = stringResource(R.string.auto_check_game_updates_sub),
        checked = cfg.autoCheckGameUpdates,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(autoCheckGameUpdates = c) } },
    )

    // Third-party open-source credits
    StormDsPreferenceCategory(stringResource(R.string.about_cat_credits))
    val creditsList = listOf(
        "Geargrafx" to "GPL-3.0 - Ignacio Sanchez (drhelius) - NEC TurboGrafx-16, PC Engine & SuperGrafx",
        "Beetle PCE (Mednafen)" to "GPL-2.0 - Mednafen Team & Libretro Contributors - NEC PC Engine CD",
        "Beetle PC-FX (Mednafen)" to "GPL-2.0 - Mednafen Team & Libretro Contributors - NEC PC-FX",
        "PC6001VX" to "LGPL-2.1 - eighttails & Yumitaro - NEC PC-6001 & PC-6601",
        "QUASI88" to "BSD-3-Clause - Showzoh Fukunaga & RetroArch Team - NEC PC-8001 & PC-8801",
        "Neko Project II kai (NP2kai)" to "MIT/BSD - Yui, AZO234 & Contributors - NEC PC-9801 & PC-9821",
        "rcheevos" to "MIT - RetroAchievements runtime & memory evaluation",
        "AMD FidelityFX FSR" to "MIT - FidelityFX Super Resolution spatial/temporal upscaling",
        "Google Oboe" to "Apache-2.0 - Low-latency Android C++ audio engine",
        "librashader" to "MPL-2.0/GPL-3.0 - RetroArch .slangp shader runtime",
        "libchdr & Zstandard" to "BSD-3-Clause - Compressed Hunks of Data (CHD) disc streaming",
        "Coil" to "Apache-2.0 - Asynchronous box art image loading",
        "Jetpack Compose" to "Apache-2.0 - Declarative Material UI toolkit",
    )
    creditsList.forEach { (libName, desc) ->
        StormDsPreferenceCard(
            title = libName,
            summary = desc,
        )
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.about_third_party_licenses),
        summary = stringResource(R.string.about_third_party_licenses_sub),
        onClick = {
            runCatching {
                context.startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://github.com/ReiKatari/STORM_GRAFX/blob/main/THIRD_PARTY_LICENSES.md"),
                    ),
                )
            }
        },
    )
}
