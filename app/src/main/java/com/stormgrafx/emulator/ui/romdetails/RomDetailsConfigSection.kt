@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.stormgrafx.emulator.ui.romdetails

import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.ui.common.StormChoiceOption
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCard
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCategory
import com.stormgrafx.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormgrafx.emulator.ui.common.StormHintTrigger
import com.stormgrafx.emulator.ui.common.StormSettingsChoiceDialog
import com.stormgrafx.emulator.ui.emulator.overlay.OverlayPickerDialog
import com.stormgrafx.emulator.ui.emulator.skin.ConsoleSkinPickerDialog
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.watermelon
import ru.stormgames.grafx.NativeCore

@Composable
fun RomConfigTab(
    rom: RomEntry,
    hasCustomCover: Boolean,
    hasSaveFile: Boolean,
    onToggleFavorite: () -> Unit,
    onSetCustomName: (String) -> Unit,
    onSetCoreOverride: (Int) -> Unit,
    onPickSoftPatch: () -> Unit,
    onClearSoftPatch: () -> Unit,
    onPickCustomCover: () -> Unit,
    onRefreshAutoCover: () -> Unit,
    onResetCustomCover: () -> Unit,
    onSendSaveFile: () -> Unit,
    onImportSaveFile: () -> Unit,
    onResetPlayStats: () -> Unit,
    onOpenCheats: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = GrafxPrefs.coreConfigState.value
    val romKey = remember(rom.uriString) { RomRepository.getRomStorageKey(rom) }
    val romUiPrefs = remember(context) { context.getSharedPreferences("grafx_ui_prefs", Context.MODE_PRIVATE) }

    var romFilterOverride by remember(romKey) { mutableIntStateOf(romUiPrefs.getInt("rom_override_filter_$romKey", -1)) }
    var romAspectOverride by remember(romKey) { mutableIntStateOf(romUiPrefs.getInt("rom_override_aspect_$romKey", -1)) }
    val unified = rememberPerGameUnifiedState(romUiPrefs, romKey, rom.coreOverride)
    var pgDialog by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(RomConfigCategory.ALL) }

    var showRenameDialog by remember { mutableStateOf(false) }
    var showVideoFilterDialog by remember { mutableStateOf(false) }
    var showAspectDialog by remember { mutableStateOf(false) }
    var showResetStatsDialog by remember { mutableStateOf(false) }
    var showResetConfigDialog by remember { mutableStateOf(false) }
    var showSkinPicker by remember { mutableStateOf(false) }
    var showOverlayPicker by remember { mutableStateOf(false) }

    val coreLabel = "STORM CORE"

    val filterOptions = listOf(
        -1 to R.string.use_global_setting,
        NativeCore.FILTER_NONE to R.string.filter_nearest,
        NativeCore.FILTER_SMOOTH_BILINEAR to R.string.filter_smooth_bilinear,
        NativeCore.FILTER_SHARP_LCD to R.string.filter_sharp_lcd,
        NativeCore.FILTER_SCANLINES to R.string.filter_crt_scanlines,
        NativeCore.FILTER_CRT_SHADOW to R.string.filter_crt_shadow,
        NativeCore.FILTER_XBRZ_LITE to R.string.filter_xbrz_lite,
        NativeCore.FILTER_SHARP_BILINEAR to R.string.filter_sharp_bilinear,
        NativeCore.FILTER_FSR1 to R.string.filter_fsr1,
        NativeCore.FILTER_FSR3 to R.string.filter_fsr3,
    )
    val aspectOptions = listOf(
        -1 to R.string.use_global_setting,
        0 to R.string.vid_aspect_orig,
        1 to R.string.vid_aspect_int,
        2 to R.string.vid_aspect_full,
    )

    val globalFilterRes = filterOptions.firstOrNull { it.first == cfg.videoFilter }?.second ?: R.string.filter_crt_shadow
    val globalAspectRes = aspectOptions.firstOrNull { it.first == cfg.aspectMode }?.second ?: R.string.vid_aspect_orig
    val filterSummary = if (romFilterOverride == -1) {
        stringResource(R.string.use_global_with_value_fmt, stringResource(globalFilterRes))
    } else {
        stringResource(filterOptions.firstOrNull { it.first == romFilterOverride }?.second ?: globalFilterRes)
    }
    val aspectSummary = if (romAspectOverride == -1) {
        stringResource(R.string.use_global_with_value_fmt, stringResource(globalAspectRes))
    } else {
        stringResource(aspectOptions.firstOrNull { it.first == romAspectOverride }?.second ?: globalAspectRes)
    }

    val activeOverridesCount = listOf(
        rom.customName.isNotBlank(),
        rom.softPatchUri.isNotBlank(),
        romFilterOverride != -1,
        romAspectOverride != -1,
    ).count { it } + unified.activeCount

    val showSystem = selectedCategory == RomConfigCategory.ALL || selectedCategory == RomConfigCategory.SYSTEM
    val showVideo = selectedCategory == RomConfigCategory.ALL || selectedCategory == RomConfigCategory.VIDEO
    val showScreens = selectedCategory == RomConfigCategory.ALL || selectedCategory == RomConfigCategory.SCREENS_SKINS
    val showAudio = selectedCategory == RomConfigCategory.ALL || selectedCategory == RomConfigCategory.AUDIO_CONTROLS

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Summary Banner Card (1:1 STORM DS)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (activeOverridesCount > 0) colors.green.copy(alpha = 0.12f) else colors.surface2)
                .border(
                    width = 1.dp,
                    color = if (activeOverridesCount > 0) colors.green.copy(alpha = 0.45f) else colors.line,
                    shape = RoundedCornerShape(12.dp),
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (activeOverridesCount > 0) colors.green.copy(alpha = 0.22f) else colors.surface3),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (activeOverridesCount > 0) Icons.Filled.CheckCircle else Icons.Filled.Tune,
                        contentDescription = null,
                        tint = if (activeOverridesCount > 0) colors.green else colors.text3,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (activeOverridesCount > 0) {
                            stringResource(R.string.rom_config_overrides_active, activeOverridesCount)
                        } else {
                            stringResource(R.string.rom_config_overrides_none)
                        },
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                StormHintTrigger(
                    title = stringResource(R.string.rom_details_configuration_tab),
                    message = stringResource(R.string.rom_config_overrides_none),
                )
            }
        }

        // Horizontal RomConfigCategory Filter Chip Strip (1:1 STORM DS)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),) {
            RomConfigCategory.entries.forEach { cat ->
                val isSelected = selectedCategory == cat
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) colors.green.copy(alpha = 0.22f) else colors.surface2)
                        .border(
                            width = if (isSelected) 1.dp else 0.5.dp,
                            color = if (isSelected) colors.green else colors.line,
                            shape = RoundedCornerShape(8.dp),
                        )
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(cat.titleRes),
                        color = if (isSelected) colors.green else colors.text2,
                        fontSize = 11.5.sp,
                        fontFamily = SpaceGrotesk,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }

        if (showSystem) {
            StormDsPreferenceCategory(title = stringResource(R.string.rom_config_section_profile))
            if (!rom.isCloudSgw) {
                StormDsPreferenceCard(
                    title = stringResource(R.string.rom_config_custom_name),
                    summary = rom.customName.ifBlank { rom.displayTitle },
                    onClick = { showRenameDialog = true },
                )
            }
            StormDsSwitchPreferenceCard(
                title = stringResource(R.string.filter_favorites),
                summary = stringResource(R.string.v870_ctx_sub_pin),
                checked = rom.isFavorite,
                onCheckedChange = { onToggleFavorite() },
            )
            StormDsPreferenceCard(
                title = stringResource(R.string.custom_cover_pick),
                summary = stringResource(R.string.v870_ctx_sub_set_cover),
                onClick = onPickCustomCover,
            )
            StormDsPreferenceCard(
                title = stringResource(R.string.ctx_refresh_cover),
                summary = stringResource(R.string.ctx_sub_refresh_cover),
                onClick = onRefreshAutoCover,
            )
            if (hasCustomCover) {
                StormDsPreferenceCard(
                    title = stringResource(R.string.custom_cover_reset),
                    summary = stringResource(R.string.v870_ctx_sub_reset_cover),
                    onClick = onResetCustomCover,
                )
            }

            StormDsPreferenceCategory(title = stringResource(R.string.rom_config_section_system))
            StormDsPreferenceCard(
                title = stringResource(R.string.pause_core),
                summary = coreLabel,
                enabled = false,
            )
            if (!rom.isCloudSgw) {
                StormDsPreferenceCard(
                    title = stringResource(R.string.ctx_patch),
                    summary = if (rom.softPatchUri.isNotBlank()) {
                        rom.softPatchUri.substringAfterLast('/')
                    } else {
                        stringResource(R.string.rom_config_patch_none)
                    },
                    onClick = onPickSoftPatch,
                )
                if (rom.softPatchUri.isNotBlank()) {
                    StormDsPreferenceCard(
                        title = stringResource(R.string.rom_config_clear_patch),
                        summary = ".ips / .ups / .bps",
                        onClick = onClearSoftPatch,
                    )
                }
            }
            PerGameGrafxCoreAndCompilerSection(
                state = unified,
                onOpenCore = { pgDialog = "core" },
                onOpenCompiler = { pgDialog = "compiler" },
            )
        }

        if (showVideo) {
            StormDsPreferenceCategory(title = stringResource(R.string.set_video_title))
            StormDsPreferenceCard(
                title = stringResource(R.string.vid_builtin_filter),
                summary = filterSummary,
                onClick = { showVideoFilterDialog = true },
            )
            StormDsPreferenceCard(
                title = stringResource(R.string.vid_aspect),
                summary = aspectSummary,
                onClick = { showAspectDialog = true },
            )
            PerGameGrafxResScaleSection(state = unified, onOpenResScale = { pgDialog = "res" })
            PerGameGrafxShaderSection(rom = rom, state = unified, onOpenShader = { pgDialog = "shader" })
        }

        if (showScreens) {
            StormDsPreferenceCategory(title = stringResource(R.string.rom_config_cat_screens))
            StormDsPreferenceCard(
                title = stringResource(R.string.ctrl_skin_fmt, rom.consoleSystem.label),
                summary = stringResource(R.string.skin_subtitle),
                onClick = { showSkinPicker = true },
            )
            StormDsPreferenceCard(
                title = stringResource(R.string.ctrl_overlay_fmt, rom.consoleSystem.label),
                summary = stringResource(R.string.overlay_subtitle),
                onClick = { showOverlayPicker = true },
            )
            PerGameGrafxBezelSkinSection(
                rom = rom,
                state = unified,
                onOpenBezel = { pgDialog = "bezel" },
                onOpenSkin = { pgDialog = "skin" },
            )
        }

        if (showAudio) {
            PerGameGrafxAudioControlsCheatsSections(
                rom = rom,
                romKey = romKey,
                state = unified,
                onOpenLatency = { pgDialog = "latency" },
                onOpenPanorama = { pgDialog = "panorama" },
                onOpenLayoutPreset = { pgDialog = "preset" },
                onOpenDpadStyle = { pgDialog = "dpad" },
                onOpenCheats = onOpenCheats,
            )
            StormDsPreferenceCategory(title = stringResource(R.string.rom_config_section_saves))
            StormDsPreferenceCard(
                title = stringResource(R.string.rom_action_send_save_file),
                summary = stringResource(if (hasSaveFile) R.string.v870_ctx_sub_backup_sav else R.string.rom_save_file_missing),
                onClick = onSendSaveFile,
            )
            StormDsPreferenceCard(
                title = stringResource(R.string.rom_action_import_save_file),
                summary = stringResource(R.string.v870_ctx_sub_restore_sav),
                onClick = onImportSaveFile,
            )
            StormDsPreferenceCard(
                title = stringResource(R.string.rom_config_reset_stats),
                summary = stringResource(R.string.rom_config_reset_stats_confirm),
                onClick = { showResetStatsDialog = true },
            )
        }

        if (activeOverridesCount > 0 || selectedCategory == RomConfigCategory.ALL) {
            PgGrafxSection(title = stringResource(R.string.reset)) {
                PgGrafxRow(
                    title = stringResource(R.string.rom_config_reset_all),
                    value = if (activeOverridesCount > 0) stringResource(R.string.rom_config_overrides_active, activeOverridesCount) else stringResource(R.string.reset),
                    showDivider = false,
                    hintMessage = stringResource(R.string.pg_reset_hint),
                    onClick = { if (activeOverridesCount > 0) showResetConfigDialog = true },
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showSkinPicker) {
        ConsoleSkinPickerDialog(
            initialSystem = rom.consoleSystem,
            onDismiss = { showSkinPicker = false },
        )
    }

    if (showOverlayPicker) {
        OverlayPickerDialog(
            initialSystem = rom.consoleSystem,
            onDismiss = { showOverlayPicker = false },
        )
    }

    if (showRenameDialog) {
        var draftName by remember(rom.customName) { mutableStateOf(rom.customName.ifBlank { rom.displayTitle }) }
        val onAccent = if (colors.green.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White
        StormDsDialogScaffold(
            onDismiss = { showRenameDialog = false },
            title = stringResource(R.string.rom_config_custom_name),
            icon = Icons.Filled.Edit,
            maxWidth = 520.dp,
            maxHeightFraction = 0.65f,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.2.dp, colors.green.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                ) {
                    if (draftName.isEmpty()) {
                        Text(
                            text = stringResource(R.string.rom_config_custom_name_hint),
                            color = colors.text3,
                            fontFamily = SpaceGrotesk,
                            fontSize = 14.sp,
                        )
                    }
                    BasicTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        cursorBrush = SolidColor(colors.green),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .clickable {
                                onSetCustomName("")
                                showRenameDialog = false
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.rom_config_reset_name),
                            color = colors.text2,
                            fontFamily = SpaceGrotesk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.green)
                            .clickable {
                                val clean = draftName.trim()
                                onSetCustomName(if (clean == rom.displayTitle) "" else clean)
                                showRenameDialog = false
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.save),
                            color = onAccent,
                            fontFamily = SpaceGrotesk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    if (showVideoFilterDialog) {
        val currentIdx = filterOptions.indexOfFirst { it.first == romFilterOverride }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_builtin_filter),
            icon = Icons.Filled.Palette,
            options = filterOptions.map { (id, resId) ->
                val title = if (id == -1) {
                    stringResource(R.string.use_global_with_value_fmt, stringResource(globalFilterRes))
                } else {
                    stringResource(resId)
                }
                StormChoiceOption(title = title)
            },
            selectedIndex = currentIdx,
            onSelect = { idx ->
                val chosen = filterOptions.getOrElse(idx) { filterOptions.first() }.first
                romFilterOverride = chosen
                if (chosen == -1) {
                    romUiPrefs.edit().remove("rom_override_filter_$romKey").apply()
                } else {
                    romUiPrefs.edit().putInt("rom_override_filter_$romKey", chosen).apply()
                }
            },
            onDismiss = { showVideoFilterDialog = false },
        )
    }

    if (showAspectDialog) {
        val currentIdx = aspectOptions.indexOfFirst { it.first == romAspectOverride }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_aspect),
            icon = Icons.Filled.AspectRatio,
            options = aspectOptions.map { (id, resId) ->
                val title = if (id == -1) {
                    stringResource(R.string.use_global_with_value_fmt, stringResource(globalAspectRes))
                } else {
                    stringResource(resId)
                }
                StormChoiceOption(title = title)
            },
            selectedIndex = currentIdx,
            onSelect = { idx ->
                val chosen = aspectOptions.getOrElse(idx) { aspectOptions.first() }.first
                romAspectOverride = chosen
                if (chosen == -1) {
                    romUiPrefs.edit().remove("rom_override_aspect_$romKey").apply()
                } else {
                    romUiPrefs.edit().putInt("rom_override_aspect_$romKey", chosen).apply()
                }
            },
            onDismiss = { showAspectDialog = false },
        )
    }

    if (showResetStatsDialog) {
        StormDsDialogScaffold(
            onDismiss = { showResetStatsDialog = false },
            title = stringResource(R.string.rom_config_reset_stats),
            icon = Icons.Filled.RestartAlt,
            iconTint = colors.red,
            maxWidth = 480.dp,
            maxHeightFraction = 0.6f,
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = stringResource(R.string.rom_config_reset_stats_confirm),
                    color = colors.text2,
                    fontFamily = Manrope,
                    fontSize = 13.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .clickable { showResetStatsDialog = false }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.cancel), color = colors.text2, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.red)
                            .clickable {
                                onResetPlayStats()
                                showResetStatsDialog = false
                                Toast.makeText(context, context.getString(R.string.rom_config_stats_reset_done), Toast.LENGTH_SHORT).show()
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.ok), color = Color.White, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showResetConfigDialog) {
        StormDsDialogScaffold(
            onDismiss = { showResetConfigDialog = false },
            title = stringResource(R.string.rom_config_reset_all),
            icon = Icons.Filled.RestartAlt,
            iconTint = colors.red,
            maxWidth = 480.dp,
            maxHeightFraction = 0.6f,
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = stringResource(R.string.rom_config_reset_all_confirm),
                    color = colors.text2,
                    fontFamily = Manrope,
                    fontSize = 13.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .clickable { showResetConfigDialog = false }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.cancel), color = colors.text2, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.red)
                            .clickable {
                                onSetCoreOverride(-1)
                                if (rom.softPatchUri.isNotBlank()) onClearSoftPatch()
                                romFilterOverride = -1
                                romAspectOverride = -1
                                unified.resetAll()
                                romUiPrefs.edit()
                                    .remove("rom_override_filter_$romKey")
                                    .remove("rom_override_aspect_$romKey")
                                    .apply()
                                showResetConfigDialog = false
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.reset), color = Color.White, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    PerGameGrafxUnifiedDialogs(
        rom = rom,
        state = unified,
        showCore = pgDialog == "core",
        showCompiler = pgDialog == "compiler",
        showResScale = pgDialog == "res",
        showShader = pgDialog == "shader",
        showBezel = pgDialog == "bezel",
        showSkin = pgDialog == "skin",
        showLatency = pgDialog == "latency",
        showPanorama = pgDialog == "panorama",
        showLayoutPreset = pgDialog == "preset",
        showDpadStyle = pgDialog == "dpad",
        onSetCoreOverride = onSetCoreOverride,
        onDismissAll = { pgDialog = "" },
    )
}
