package com.stormgrafx.emulator.ui.settings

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RetroAchievementsClient
import com.stormgrafx.emulator.model.BiosPolicy
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.GrafxCoreConfig
import com.stormgrafx.emulator.model.SystemBiosInfo
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCard
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCategory
import com.stormgrafx.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormgrafx.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.common.stormTopSystemBarPadding
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import ru.stormgames.grafx.NativeCore
import kotlin.math.roundToInt

internal fun settingsPageIcon(page: SettingsPage): ImageVector = when (page) {
    SettingsPage.HOME -> Icons.Filled.Settings
    SettingsPage.SYSTEM -> Icons.Filled.Memory
    SettingsPage.VIDEO -> Icons.Filled.Tune
    SettingsPage.AUDIO -> Icons.Filled.GraphicEq
    SettingsPage.CONTROLS, SettingsPage.GAMEPAD -> Icons.Filled.Gamepad
    SettingsPage.SAVE_FILES -> Icons.Filled.Save
    SettingsPage.MULTIPLAYER -> Icons.Filled.Cable
    SettingsPage.RETROACHIEVEMENTS -> Icons.Filled.EmojiEvents
    SettingsPage.LIBRARY -> Icons.Filled.Folder
    SettingsPage.GENERAL -> Icons.Filled.Palette
    SettingsPage.ABOUT -> Icons.Filled.Info
}

@Composable
internal fun buildSettingsSearchIndex(): List<SettingsSearchEntry> = listOf(
    SettingsSearchEntry(stringResource(R.string.language_title), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Language),
    SettingsSearchEntry(stringResource(R.string.opt_profile_title), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
    SettingsSearchEntry(stringResource(R.string.sys_storm_compiler_section), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Speed),
    SettingsSearchEntry(stringResource(R.string.sys_six_button_pad), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Gamepad),
    SettingsSearchEntry(stringResource(R.string.sys_arcade_card), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
    SettingsSearchEntry(stringResource(R.string.sys_pc88_model), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
    SettingsSearchEntry(stringResource(R.string.sys_pc98_cpu_clock), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Speed),
    SettingsSearchEntry(stringResource(R.string.sys_overclock), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Speed),
    SettingsSearchEntry(stringResource(R.string.sys_frame_skip), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
    SettingsSearchEntry(stringResource(R.string.sys_run_ahead), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
    SettingsSearchEntry(stringResource(R.string.sys_rewind), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Restore),
    SettingsSearchEntry(stringResource(R.string.gen_rewind_speed), stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Restore),
    SettingsSearchEntry(stringResource(R.string.gen_fast_forward_speed), stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Speed),
    SettingsSearchEntry(stringResource(R.string.bios_manager_title), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
    SettingsSearchEntry(stringResource(R.string.vid_renderer_title), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tv),
    SettingsSearchEntry(stringResource(R.string.vk_mgr_title), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tv),
    SettingsSearchEntry(stringResource(R.string.vid_vk_shader_cache), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.DeleteSweep),
    SettingsSearchEntry(stringResource(R.string.sys_shared_bram), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Save),
    SettingsSearchEntry(stringResource(R.string.vid_scale), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.AspectRatio),
    SettingsSearchEntry(stringResource(R.string.vid_upscaler), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
    SettingsSearchEntry(stringResource(R.string.vid_aspect), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.AspectRatio),
    SettingsSearchEntry(stringResource(R.string.vid_builtin_filter), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
    SettingsSearchEntry(stringResource(R.string.vid_shaders), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
    SettingsSearchEntry(stringResource(R.string.vid_lcd_ghosting), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tv),
    SettingsSearchEntry(stringResource(R.string.skin_bezel_unified_title), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Devices),
    SettingsSearchEntry(stringResource(R.string.tv_calibration_title), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tv),
    SettingsSearchEntry(stringResource(R.string.vid_depth3d_mode_title), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
    SettingsSearchEntry(stringResource(R.string.aud_enable), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
    SettingsSearchEntry(stringResource(R.string.aud_mute_ff), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
    SettingsSearchEntry(stringResource(R.string.aud_master), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
    SettingsSearchEntry(stringResource(R.string.aud_latency_title), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
    SettingsSearchEntry(stringResource(R.string.audio_stereo_panorama_title), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
    SettingsSearchEntry(stringResource(R.string.aud_interp_title), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
    SettingsSearchEntry(stringResource(R.string.aud_highpass), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
    SettingsSearchEntry(stringResource(R.string.ctrl_gamepad), stringResource(R.string.set_controls_title), SettingsPage.GAMEPAD, Icons.Filled.Gamepad),
    SettingsSearchEntry(stringResource(R.string.right_stick_mode_title), stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Gamepad),
    SettingsSearchEntry(stringResource(R.string.right_stick_deadzone), stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Gamepad),
    SettingsSearchEntry(stringResource(R.string.right_stick_sensitivity), stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Gamepad),
    SettingsSearchEntry(stringResource(R.string.set_touch_mouse_crosshair), stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Gamepad),
    SettingsSearchEntry(stringResource(R.string.save_auto_exit_title), stringResource(R.string.set_save_files), SettingsPage.SAVE_FILES, Icons.Filled.Save),
    SettingsSearchEntry(stringResource(R.string.save_auto_load_title), stringResource(R.string.set_save_files), SettingsPage.SAVE_FILES, Icons.Filled.Save),
    SettingsSearchEntry(stringResource(R.string.save_periodic_title), stringResource(R.string.set_save_files), SettingsPage.SAVE_FILES, Icons.Filled.Save),
    SettingsSearchEntry(stringResource(R.string.set_multiplayer_title), stringResource(R.string.cat_features_tools), SettingsPage.MULTIPLAYER, Icons.Filled.Cable),
    SettingsSearchEntry(stringResource(R.string.set_ra_title), stringResource(R.string.cat_features_tools), SettingsPage.RETROACHIEVEMENTS, Icons.Filled.EmojiEvents),
    SettingsSearchEntry(stringResource(R.string.rom_folders_section), stringResource(R.string.set_library_title), SettingsPage.LIBRARY, Icons.Filled.Folder),
    SettingsSearchEntry(stringResource(R.string.card_style_title), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Palette),
    SettingsSearchEntry(stringResource(R.string.display_name_mode), stringResource(R.string.set_library_title), SettingsPage.LIBRARY, Icons.Filled.Folder),
    SettingsSearchEntry(stringResource(R.string.themes_title), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Palette),
    SettingsSearchEntry(stringResource(R.string.accents_title), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Palette),

    SettingsSearchEntry(stringResource(R.string.app_orientation_title), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Palette),
    SettingsSearchEntry(stringResource(R.string.pause_extended_menu), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Palette),
    SettingsSearchEntry(stringResource(R.string.fps_counter_title), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Speed),
    SettingsSearchEntry(stringResource(R.string.export_backup), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Restore),
    SettingsSearchEntry(stringResource(R.string.reset_all_settings), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.RestartAlt),
    SettingsSearchEntry(stringResource(R.string.check_updates), stringResource(R.string.set_about_title), SettingsPage.ABOUT, Icons.Filled.SystemUpdate),
    SettingsSearchEntry(stringResource(R.string.about_copy_diagnostics), stringResource(R.string.set_about_title), SettingsPage.ABOUT, Icons.Filled.ContentCopy),
    SettingsSearchEntry(stringResource(R.string.about_credits_title), stringResource(R.string.set_about_title), SettingsPage.ABOUT, Icons.Filled.Info),
)

@Composable
internal fun SettingsTopHeaderBar(
    pageIcon: ImageVector,
    pageTitle: String,
    pageSubtitle: String,
    launchedInGame: Boolean,
    showSearchAction: Boolean,
    onReturnToGame: () -> Unit,
    onOpenSearch: () -> Unit,
    backgroundColor: Color = watermelon.bg,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .stormTopSystemBarPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .stormHorizontalSafePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = pageIcon,
                contentDescription = null,
                tint = colors.green,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = pageTitle,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = pageSubtitle,
                    color = colors.text2,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (launchedInGame) {
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.greenDim)
                        .border(1.dp, colors.green, RoundedCornerShape(8.dp))
                        .clickable(onClick = onReturnToGame)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                    Text(
                        text = stringResource(R.string.settings_return_to_game),
                        color = colors.green,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
            if (showSearchAction) {
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = onOpenSearch,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.settings_search_hint),
                        tint = colors.text2,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    }
}

@Composable
internal fun SettingsSystemPageContent(
    cfg: GrafxCoreConfig,
    biosDirPath: String,
    biosSystemsInfo: List<SystemBiosInfo>,
    onImportBios: () -> Unit,
    dlg: SettingsDialogFlags,
) {
    val colors = watermelon
    val langDisplayOptions = listOf(
        Triple("system", "\uD83C\uDF10", stringResource(R.string.language_system)),
        Triple("en", "\uD83C\uDDFA\uD83C\uDDF8", "English"),
        Triple("ru", "\uD83C\uDDF7\uD83C\uDDFA", "Русский"),
        Triple("de", "\uD83C\uDDE9\uD83C\uDDEA", "Deutsch"),
        Triple("fr", "\uD83C\uDDEB\uD83C\uDDF7", "Français"),
        Triple("es", "\uD83C\uDDEA\uD83C\uDDF8", "Español"),
        Triple("it", "\uD83C\uDDEE\uD83C\uDDF9", "Italiano"),
        Triple("pt-BR", "\uD83C\uDDE7\uD83C\uDDF7", "Português (BR)"),
        Triple("ja", "\uD83C\uDDEF\uD83C\uDDF5", "日本語"),
        Triple("zh-Hans", "\uD83C\uDDE8\uD83C\uDDF3", "简体中文"),
        Triple("ko", "\uD83C\uDDF0\uD83C\uDDF7", "한국어"),
        Triple("hi", "\uD83C\uDDEE\uD83C\uDDF3", "हिन्दी"),
        Triple("id", "\uD83C\uDDEE\uD83C\uDDE9", "Bahasa Indonesia"),
    )
    val activeLangTriple = langDisplayOptions.firstOrNull { it.first == cfg.appLanguage }
        ?: langDisplayOptions.first()

    StormDsPreferenceCategory(stringResource(R.string.sys_cat_system_lang))
    StormDsPreferenceCard(
        title = stringResource(R.string.language_title),
        summary = "${activeLangTriple.second} ${activeLangTriple.third}",
        onClick = { dlg.showLanguageChoice = true },
    )

    StormDsPreferenceCategory(stringResource(R.string.sys_cat_core_compiler))
    val recLabel = if (GrafxPrefs.isLowEndDevice) stringResource(R.string.opt_lite) else stringResource(R.string.opt_balanced)
    StormDsPreferenceCard(
        title = "STORM CORE",
        summary = "${stringResource(R.string.storm_core_desc)}\n${stringResource(R.string.opt_device_info_fmt, GrafxPrefs.detectedPrimaryAbi, GrafxPrefs.detectedTotalRamMb, recLabel)}",
    )
    val activeOpt = GrafxPrefs.getEffectiveOptimizationProfile()
    val optPair = when (activeOpt) {
        NativeCore.OPT_LITE -> R.string.opt_lite to R.string.opt_lite_desc
        NativeCore.OPT_PERFORMANCE -> R.string.opt_performance to R.string.opt_performance_desc
        NativeCore.OPT_HIGH_ACCURACY -> R.string.opt_accuracy to R.string.opt_accuracy_desc
        else -> R.string.opt_balanced to R.string.opt_balanced_desc
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.opt_profile_title),
        summary = "${stringResource(optPair.first)}\n${stringResource(optPair.second)}",
        onClick = { dlg.showOptimizationProfileChoice = true },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.sys_storm_compiler_enable),
        summary = stringResource(R.string.compiler_toggle_sub),
        checked = cfg.enableStormCompiler,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(enableStormCompiler = c) } },
    )
    val compilerModes = listOf(
        Triple(NativeCore.COMPILER_AUTO, R.string.compiler_profile_auto, R.string.compiler_profile_auto_desc),
        Triple(NativeCore.COMPILER_COMPATIBILITY, R.string.compiler_profile_compatibility, R.string.compiler_profile_compatibility_desc),
        Triple(NativeCore.COMPILER_BALANCED, R.string.compiler_profile_balanced, R.string.compiler_profile_balanced_desc),
        Triple(NativeCore.COMPILER_PERFORMANCE, R.string.compiler_profile_performance, R.string.compiler_profile_performance_desc),
        Triple(NativeCore.COMPILER_ULTRA, R.string.compiler_profile_ultra, R.string.compiler_profile_ultra_desc),
    )
    val activeCompMode = compilerModes.firstOrNull { it.first == cfg.stormCompilerMode }
        ?: compilerModes.first()
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_storm_compiler_mode),
        summary = "${stringResource(activeCompMode.second)}\n${stringResource(activeCompMode.third)}",
        enabled = cfg.enableStormCompiler,
        onClick = { dlg.showCompilerModeChoice = true },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_storm_compiler_cache),
        summary = "${cfg.stormCompilerCacheMb} MB",
        enabled = cfg.enableStormCompiler,
        onClick = { dlg.showCompilerCacheChoice = true },
    )
    val raHardcoreLocked = RetroAchievementsClient.isLoggedIn() && RetroAchievementsClient.isHardcore()
    if (raHardcoreLocked) {
        StormDsPreferenceCard(
            title = stringResource(R.string.sys_overclock),
            summary = "${stringResource(R.string.set_overclock_hardcore)} - ${stringResource(R.string.ra_hardcore_blocked_overclock)}",
            enabled = false,
        )
    } else {
        StormDsSeekBarPreferenceCard(
            title = stringResource(R.string.sys_overclock),
            valueText = "${cfg.cpuOverclockPct}%",
            value = cfg.cpuOverclockPct.toFloat(),
            valueRange = 50f..400f,
            steps = 13,
            formatValue = { v -> "${((v / 25f).roundToInt() * 25).coerceIn(50, 400)}%" },
            onValueChangeFinished = { v ->
                val snapped = ((v / 25f).roundToInt() * 25).coerceIn(50, 400)
                GrafxPrefs.updateCoreConfig { it.copy(cpuOverclockPct = snapped) }
            },
        )
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_frame_skip),
        summary = if (cfg.frameSkip == 0) stringResource(R.string.off_label) else "${cfg.frameSkip}",
        onClick = { dlg.showFrameSkipChoice = true },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_run_ahead),
        summary = if (cfg.runAheadFrames == 0) stringResource(R.string.off_label) else stringResource(R.string.unit_frames_short, cfg.runAheadFrames),
        onClick = { dlg.showRunAheadChoice = true },
    )

    StormDsPreferenceCategory(stringResource(R.string.sys_cat_nec_hardware))
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.sys_six_button_pad),
        checked = cfg.sixButtonPad,
        onCheckedChange = { c ->
            GrafxPrefs.updateCoreConfig { it.copy(sixButtonPad = c) }
            listOf(
                ConsoleSystem.TG16,
                ConsoleSystem.PC_ENGINE,
                ConsoleSystem.TGCD,
                ConsoleSystem.PC_ENGINE_CD,
                ConsoleSystem.SGFX,
            ).forEach { sys ->
                GrafxPrefs.updateOverlayProfile(sys) { it.copy(showSixButtons = c) }
            }
        },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.sys_shared_bram),
        summary = stringResource(R.string.sys_shared_bram_sub),
        checked = cfg.sharedConsoleBram,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(sharedConsoleBram = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.sys_arcade_card),
        checked = cfg.arcadeCardEnabled,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(arcadeCardEnabled = c) } },
    )
    val pc88ModelNames = listOf("N88 V2 (8 MHz)", "N88 V1H", "N88 V1S", "N (PC-8001)")
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_pc88_model),
        summary = pc88ModelNames.getOrElse(cfg.pc88Model) { pc88ModelNames.first() },
        onClick = { dlg.showPc88ModelChoice = true },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_pc98_cpu_clock),
        summary = "${cfg.pc98CpuClockMhz} MHz",
        onClick = { dlg.showPc98ClockChoice = true },
    )

    StormDsPreferenceCategory(stringResource(R.string.bios_manager_title))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(13.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.bios_manager_dir_label),
                    color = colors.text2,
                    fontFamily = WatermelonMono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = biosDirPath,
                    color = colors.text,
                    fontFamily = WatermelonMono,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green, RoundedCornerShape(9.dp))
                    .clickable(onClick = onImportBios)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Icon(Icons.Filled.UploadFile, contentDescription = null, tint = colors.green, modifier = Modifier.size(15.dp))
                Text(
                    text = stringResource(R.string.bios_import_action),
                    color = colors.green,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        val biosRows = remember(biosSystemsInfo) {
            biosSystemsInfo.filter { it.system.biosPolicy != BiosPolicy.NOT_REQUIRED }
        }
        biosRows.forEach { info ->
            BiosSystemStatusRow(info = info, onImportClick = onImportBios)
        }
    }
}
