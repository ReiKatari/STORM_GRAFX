package com.stormgrafx.emulator.ui.emulator

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Tune
import com.stormgrafx.emulator.ui.common.StormShaderGalleryDialog
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.ui.common.StormChoiceOption
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.StormDsSwitch
import com.stormgrafx.emulator.ui.common.StormPreferenceCardRow
import com.stormgrafx.emulator.ui.common.StormSettingsChoiceDialog
import com.stormgrafx.emulator.ui.settings.InterlockInlineHint
import com.stormgrafx.emulator.ui.settings.VideoInterlockBanner
import com.stormgrafx.emulator.ui.settings.VideoInterlockCompactLine
import com.stormgrafx.emulator.ui.settings.applyBalancedProfile
import com.stormgrafx.emulator.ui.settings.computeVideoInterlockState
import com.stormgrafx.emulator.ui.settings.readDisplayRefreshHz
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.watermelon
import ru.stormgames.grafx.NativeCore
import java.io.File
import kotlin.math.roundToInt

@Composable
internal fun VideoSettingsDialog(
    system: ConsoleSystem,
    nativeHandle: Long,
    isVulkanActive: Boolean,
    onConfigApplied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = GrafxPrefs.coreConfigState.value
    val overlayProf = GrafxPrefs.getOverlayProfile(system)
    val activeFilter = overlayProf.shaderOverlay
    val displayRefreshHz = remember { readDisplayRefreshHz(context) }
    val interlock = computeVideoInterlockState(
        cfg = cfg,
        activeSlangpPath = overlayProf.retroArchShaderPath,
        effectiveFilter = activeFilter,
        isVulkan = isVulkanActive,
        displayRefreshHz = displayRefreshHz,
        fsrQualityMode = cfg.fsrQualityMode,
        fsrSharpness = cfg.fsrSharpness,
    )
    val clearSlangp: () -> Unit = {
        GrafxPrefs.updateOverlayProfile(system) { it.copy(retroArchShaderPath = "") }
        if (nativeHandle != 0L) {
            runCatching { NativeCore.nativeSetRetroArchShader("") }
        }
        onConfigApplied()
    }
    val compilerStats = remember(nativeHandle, cfg.enableStormCompiler, cfg.stormCompilerMode) {
        if (nativeHandle != 0L) {
            runCatching { NativeCore.nativeGetCompilerStats(nativeHandle) }.getOrDefault("")
        } else {
            ""
        }
    }
    val upscaleModes = listOf(
        Triple(NativeCore.UPSCALE_NONE, R.string.upscaler_nearest, R.string.upscaler_nearest_desc),
        Triple(NativeCore.UPSCALE_EPX_2X, R.string.upscaler_scale2x, R.string.upscaler_scale2x_desc),
        Triple(NativeCore.UPSCALE_SCALE3X, R.string.upscaler_scale3x, R.string.upscaler_scale3x_desc),
        Triple(NativeCore.UPSCALE_XBRZ_2X, R.string.upscaler_xbrz_2x, R.string.upscaler_xbrz_2x_desc),
        Triple(NativeCore.UPSCALE_XBRZ_3X, R.string.upscaler_xbrz_3x, R.string.upscaler_xbrz_3x_desc),
        Triple(NativeCore.UPSCALE_XBRZ_4X, R.string.upscaler_xbrz_4x, R.string.upscaler_xbrz_4x_desc),
        Triple(NativeCore.UPSCALE_FSR1_EASU, R.string.upscaler_fsr1, R.string.upscaler_fsr1_desc),
        Triple(NativeCore.UPSCALE_FSR3_SHARP, R.string.upscaler_fsr3, R.string.upscaler_fsr3_desc),
    )
    val filterModes = listOf(
        Triple(NativeCore.FILTER_CRT_SHADOW, R.string.filter_crt_shadow, R.string.filter_crt_shadow_desc),
        Triple(NativeCore.FILTER_SCANLINES, R.string.filter_crt_scanlines, R.string.filter_crt_scanlines_desc),
        Triple(NativeCore.FILTER_SHARP_LCD, R.string.filter_sharp_lcd, R.string.filter_sharp_lcd_desc),
        Triple(NativeCore.FILTER_SHARP_BILINEAR, R.string.filter_sharp_bilinear, R.string.filter_sharp_bilinear_desc),
        Triple(NativeCore.FILTER_XBRZ_LITE, R.string.filter_xbrz_lite, R.string.filter_xbrz_lite_desc),
        Triple(NativeCore.FILTER_SMOOTH_BILINEAR, R.string.filter_smooth_bilinear, R.string.filter_smooth_bilinear_desc),
        Triple(NativeCore.FILTER_NONE, R.string.filter_nearest, R.string.filter_nearest_desc),
        Triple(NativeCore.FILTER_FSR1, R.string.filter_fsr1, R.string.filter_fsr1_desc),
        Triple(NativeCore.FILTER_FSR3, R.string.filter_fsr3, R.string.filter_fsr3_desc),
    )
    val colorModes = listOf(
        Triple(NativeCore.CC_NONE, R.string.vid_cc_none, R.string.vid_cc_none_desc),
        Triple(NativeCore.CC_NATIVE_CRT, R.string.vid_cc_native_crt, R.string.vid_cc_native_crt_desc),
        Triple(NativeCore.CC_TURBO_EXPRESS_LCD, R.string.vid_cc_te_lcd, R.string.vid_cc_te_lcd_desc),
        Triple(NativeCore.CC_PC98_AMBER, R.string.vid_cc_pc98_amber, R.string.vid_cc_pc98_amber_desc),
        Triple(NativeCore.CC_PC98_GREEN, R.string.vid_cc_pc98_green, R.string.vid_cc_pc98_green_desc),
    )
    val fsrQualities = listOf(
        Triple(0, R.string.vid_fsr_q_native, R.string.vid_fsr_q_native_desc),
        Triple(1, R.string.vid_fsr_q_super, R.string.vid_fsr_q_super_desc),
        Triple(2, R.string.vid_fsr_q_quality, R.string.vid_fsr_q_quality_desc),
        Triple(3, R.string.vid_fsr_q_balanced, R.string.vid_fsr_q_balanced_desc),
        Triple(4, R.string.vid_fsr_q_performance, R.string.vid_fsr_q_performance_desc),
        Triple(5, R.string.vid_fsr_q_ultra_perf, R.string.vid_fsr_q_ultra_perf_desc),
    )
    var showFsrQualityChoice by remember { mutableStateOf(false) }
    var showColorModeChoice by remember { mutableStateOf(false) }
    var showDepth3dModeChoice by remember { mutableStateOf(false) }
    var showDepth3dStrengthChoice by remember { mutableStateOf(false) }
    var showShaderChainEditor by remember { mutableStateOf(false) }
    var showShaderGallery by remember { mutableStateOf(false) }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.set_video_title),
        icon = Icons.Filled.Tv,
        maxWidth = 640.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CompilerStatsPill(
                enabled = cfg.enableStormCompiler,
                mode = cfg.stormCompilerMode,
                stats = compilerStats,
            )

            VideoInterlockCompactLine(
                state = interlock,
                onClick = {},
            )

            VideoInterlockBanner(
                state = interlock,
                compact = true,
                onClearSlangp = clearSlangp,
                onSwitchToBalanced = {
                    applyBalancedProfile()
                    onConfigApplied()
                },
            )

            val activeShaderLabel = overlayProf.retroArchShaderPath
                .takeIf { it.isNotBlank() }
                ?.let { File(it).nameWithoutExtension }
                ?: stringResource(R.string.off_label)
            Text(stringResource(R.string.vid_shaders), color = colors.text, fontFamily = Manrope, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            StormPreferenceCardRow(
                title = stringResource(R.string.video_shader_catalog_title),
                summary = stringResource(R.string.video_shader_catalog_summary),
                valuePill = activeShaderLabel,
                leadingIcon = Icons.Filled.AutoAwesome,
                onClick = { showShaderGallery = true },
            )

            StormPreferenceCardRow(
                title = stringResource(R.string.shader_chain_editor_title),
                summary = stringResource(R.string.shader_chain_editor_sub),
                valuePill = activeShaderLabel,
                leadingIcon = Icons.Filled.Tune,
                onClick = { showShaderChainEditor = true },
            )

            Text(stringResource(R.string.vid_scale), color = colors.text, fontFamily = Manrope, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(1, 2, 3, 4, 6, 8, 12, 16).chunked(4).forEach { rowScales ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        rowScales.forEach { sc ->
                            val sel = cfg.resolutionScale == sc
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (sel) colors.green else colors.surface2)
                                    .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                                    .clickable {
                                        GrafxPrefs.updateCoreConfig {
                                            val nextMode = if (sc > 1 && it.upscaleMode == NativeCore.UPSCALE_NONE) NativeCore.UPSCALE_XBRZ_2X else it.upscaleMode
                                            it.copy(resolutionScale = sc, upscaleMode = nextMode)
                                        }
                                        onConfigApplied()
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("${sc}x", color = if (sel) Color(0xFF05060A) else colors.text, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Text(stringResource(R.string.vid_upscaler), color = colors.text, fontFamily = Manrope, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            upscaleModes.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { (id, titleRes, _) ->
                        val sel = cfg.upscaleMode == id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (sel) colors.greenDim else colors.surface2)
                                .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                                .clickable {
                                    GrafxPrefs.updateCoreConfig {
                                        val nextScale = if (id != NativeCore.UPSCALE_NONE && it.resolutionScale < 2) 2 else it.resolutionScale
                                        it.copy(upscaleMode = id, resolutionScale = nextScale)
                                    }
                                    onConfigApplied()
                                }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(titleRes), color = if (sel) colors.green else colors.text, fontFamily = Manrope, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
            val activeUpscalerDesc = upscaleModes.firstOrNull { it.first == cfg.upscaleMode }?.third
            if (activeUpscalerDesc != null) {
                Text(
                    text = stringResource(activeUpscalerDesc),
                    color = colors.text2,
                    fontFamily = Manrope,
                    fontSize = 10.5.sp,
                )
            }

            val activeColorRes = colorModes.firstOrNull { it.first == cfg.colorCorrectionMode }?.second ?: R.string.vid_cc_native_crt
            StormPreferenceCardRow(
                title = stringResource(R.string.vid_color_correction),
                valuePill = stringResource(activeColorRes),
                leadingIcon = Icons.Filled.Palette,
                onClick = { showColorModeChoice = true },
            )

            var lcdGhostSlider by remember(cfg.lcdGhosting) {
                mutableFloatStateOf(cfg.lcdGhosting.toFloat())
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.pause_lcd_ghosting), color = colors.text, fontFamily = Manrope, fontSize = 12.sp)
                Text("${lcdGhostSlider.roundToInt().coerceIn(0, 100)}%", color = colors.green, fontFamily = Manrope, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = lcdGhostSlider,
                onValueChange = { v -> lcdGhostSlider = v },
                onValueChangeFinished = {
                    val clamped = lcdGhostSlider.roundToInt().coerceIn(0, 100)
                    lcdGhostSlider = clamped.toFloat()
                    GrafxPrefs.updateCoreConfig { it.copy(lcdGhosting = clamped) }
                    onConfigApplied()
                },
                valueRange = 0f..100f,
                colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
            )

            Text(stringResource(R.string.vid_builtin_filter), color = colors.text, fontFamily = Manrope, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            if (interlock.builtinFiltersLocked) {
                InterlockInlineHint(
                    message = stringResource(R.string.video_interlock_locked_by_slangp),
                    actionLabel = stringResource(R.string.video_interlock_clear_slangp),
                    isWarning = true,
                    onAction = clearSlangp,
                )
            }
            filterModes.forEach { (id, titleRes, descRes) ->
                val sel = activeFilter == id
                val rowEnabled = !interlock.builtinFiltersLocked
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (rowEnabled) 1f else 0.48f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (sel) colors.greenDim else colors.surface2)
                        .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                        .clickable(enabled = rowEnabled) {
                            GrafxPrefs.updateOverlayProfile(system) { it.copy(shaderOverlay = id, retroArchShaderPath = "") }
                            GrafxPrefs.updateCoreConfig { it.copy(videoFilter = id) }
                            if (nativeHandle != 0L) {
                                runCatching { NativeCore.nativeSetRetroArchShader("") }
                            }
                            onConfigApplied()
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(titleRes),
                        color = if (sel) colors.green else colors.text,
                        fontFamily = Manrope,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(descRes),
                        color = colors.text2,
                        fontFamily = Manrope,
                        fontSize = 10.5.sp,
                    )
                }
            }

            if (interlock.hasActiveSlangp) {
                InterlockInlineHint(
                    message = stringResource(R.string.video_interlock_locked_by_slangp),
                    actionLabel = stringResource(R.string.video_interlock_clear_slangp),
                    isWarning = true,
                    onAction = clearSlangp,
                )
            } else if (!interlock.isFsrFilter) {
                InterlockInlineHint(message = stringResource(R.string.fsr_interlock_requires_fsr))
            }
            val activeFsrPill = stringResource(
                fsrQualities.getOrElse(cfg.fsrQualityMode.coerceIn(0, 5)) { fsrQualities.first() }.second,
            )
            StormPreferenceCardRow(
                title = stringResource(R.string.vid_fsr_quality),
                valuePill = activeFsrPill,
                leadingIcon = Icons.Filled.Tune,
                enabled = !interlock.fsrParamsLocked,
                onClick = { showFsrQualityChoice = true },
            )

            var fsrSharpnessSlider by remember(cfg.fsrSharpness) {
                mutableFloatStateOf(cfg.fsrSharpness.toFloat())
            }
            Column(modifier = Modifier.fillMaxWidth().alpha(if (interlock.fsrParamsLocked) 0.48f else 1f)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.vid_fsr_sharpness), color = colors.text, fontFamily = Manrope, fontSize = 12.sp)
                    Text("${fsrSharpnessSlider.roundToInt().coerceIn(0, 100)}%", color = colors.green, fontFamily = Manrope, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = fsrSharpnessSlider,
                    onValueChange = { v -> fsrSharpnessSlider = v },
                    onValueChangeFinished = {
                        val clamped = fsrSharpnessSlider.roundToInt().coerceIn(0, 100)
                        fsrSharpnessSlider = clamped.toFloat()
                        GrafxPrefs.updateCoreConfig { it.copy(fsrSharpness = clamped) }
                        onConfigApplied()
                    },
                    enabled = !interlock.fsrParamsLocked,
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
                )
            }

            val frameGenEnabled = !interlock.frameGenLocked
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (frameGenEnabled) 1f else 0.48f)
                    .clickable(enabled = frameGenEnabled) {
                        GrafxPrefs.updateCoreConfig { it.copy(frameGenerationEnabled = !cfg.frameGenerationEnabled) }
                        onConfigApplied()
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(stringResource(R.string.vid_frame_gen_title), color = colors.text, fontFamily = Manrope, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = stringResource(
                            if (interlock.frameGenLocked) R.string.video_interlock_frame_gen_locked_max_perf
                            else R.string.vid_frame_gen_sub,
                        ),
                        color = if (interlock.frameGenLocked) Color(0xFFF59E0B) else colors.text2,
                        fontFamily = Manrope,
                        fontSize = 10.5.sp,
                    )
                }
                StormDsSwitch(
                    checked = cfg.frameGenerationEnabled && frameGenEnabled,
                    enabled = frameGenEnabled,
                    onCheckedChange = { c ->
                        GrafxPrefs.updateCoreConfig { it.copy(frameGenerationEnabled = c) }
                        onConfigApplied()
                    },
                )
            }
            if (interlock.showVulkanLowHzWarning) {
                InterlockInlineHint(
                    message = stringResource(R.string.video_interlock_frame_gen_vulkan_hz_warn),
                    isWarning = true,
                )
            }

            val depthModeResList = listOf(
                R.string.vid_depth3d_mode_off,
                R.string.vid_depth3d_mode_gyro,
                R.string.vid_depth3d_mode_anaglyph,
                R.string.vid_depth3d_mode_sbs,
            )
            Text(stringResource(R.string.vid_depth3d_section), color = colors.text2, fontFamily = Manrope, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            StormPreferenceCardRow(
                title = stringResource(R.string.vid_depth3d_mode_title),
                summary = stringResource(depthModeResList[cfg.depth3dMode.coerceIn(0, 3)]),
                leadingIcon = Icons.Filled.Tune,
                onClick = { showDepth3dModeChoice = true },
            )
            if (cfg.depth3dMode != 0) {
                StormPreferenceCardRow(
                    title = stringResource(R.string.vid_depth3d_strength_title),
                    valuePill = "${cfg.depth3dStrength}%",
                    leadingIcon = Icons.Filled.Tune,
                    onClick = { showDepth3dStrengthChoice = true },
                )
            }
        }
    }

    if (showColorModeChoice) {
        val selIdx = colorModes.indexOfFirst { it.first == cfg.colorCorrectionMode }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_color_correction),
            icon = Icons.Filled.Palette,
            options = colorModes.map { (_, resId, descRes) ->
                StormChoiceOption(title = stringResource(resId), subtitle = stringResource(descRes))
            },
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = colorModes.getOrElse(idx) { colorModes.first() }.first
                GrafxPrefs.updateCoreConfig { it.copy(colorCorrectionMode = chosen) }
                onConfigApplied()
            },
            onDismiss = { showColorModeChoice = false },
        )
    }

    if (showFsrQualityChoice) {
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_fsr_quality),
            icon = Icons.Filled.GridView,
            options = fsrQualities.map { (_, resId, descRes) ->
                StormChoiceOption(title = stringResource(resId), subtitle = stringResource(descRes))
            },
            selectedIndex = cfg.fsrQualityMode.coerceIn(0, 5),
            onSelect = { idx ->
                GrafxPrefs.updateCoreConfig { it.copy(fsrQualityMode = idx) }
                onConfigApplied()
            },
            onDismiss = { showFsrQualityChoice = false },
        )
    }

    if (showDepth3dModeChoice) {
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_depth3d_mode_title),
            icon = Icons.Filled.GridView,
            options = listOf(
                StormChoiceOption(title = stringResource(R.string.vid_depth3d_mode_off), subtitle = stringResource(R.string.vid_depth3d_mode_off_desc)),
                StormChoiceOption(title = stringResource(R.string.vid_depth3d_mode_gyro), subtitle = stringResource(R.string.vid_depth3d_mode_gyro_desc)),
                StormChoiceOption(title = stringResource(R.string.vid_depth3d_mode_anaglyph), subtitle = stringResource(R.string.vid_depth3d_mode_anaglyph_desc)),
                StormChoiceOption(title = stringResource(R.string.vid_depth3d_mode_sbs), subtitle = stringResource(R.string.vid_depth3d_mode_sbs_desc)),
            ),
            selectedIndex = cfg.depth3dMode.coerceIn(0, 3),
            onSelect = { idx ->
                GrafxPrefs.updateCoreConfig { it.copy(depth3dMode = idx) }
                onConfigApplied()
            },
            onDismiss = { showDepth3dModeChoice = false },
        )
    }

    if (showDepth3dStrengthChoice) {
        val strengths = listOf(25, 50, 75, 100)
        val selIdx = strengths.indexOf(cfg.depth3dStrength).let { if (it >= 0) it else 1 }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_depth3d_strength_title),
            icon = Icons.Filled.GridView,
            options = strengths.map { pct -> StormChoiceOption(title = "$pct%") },
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = strengths.getOrElse(idx) { 50 }
                GrafxPrefs.updateCoreConfig { it.copy(depth3dStrength = chosen) }
                onConfigApplied()
            },
            onDismiss = { showDepth3dStrengthChoice = false },
        )
    }

    if (showShaderGallery) {
        StormShaderGalleryDialog(
            activeShaderPath = overlayProf.retroArchShaderPath,
            onApply = { chosen ->
                GrafxPrefs.updateOverlayProfile(system) { it.copy(retroArchShaderPath = chosen.path) }
                if (nativeHandle != 0L) {
                    runCatching { NativeCore.nativeSetRetroArchShader(chosen.path.ifBlank { null }) }
                }
                onConfigApplied()
                showShaderGallery = false
            },
            onDismiss = { showShaderGallery = false },
        )
    }

    if (showShaderChainEditor) {
        ShaderChainEditorDialog(
            initialPresetPath = overlayProf.retroArchShaderPath,
            onPresetApplied = { path ->
                GrafxPrefs.updateOverlayProfile(system) { it.copy(retroArchShaderPath = path) }
                if (nativeHandle != 0L) {
                    runCatching { NativeCore.nativeSetRetroArchShader(path.ifBlank { null }) }
                }
                onConfigApplied()
            },
            onDismiss = { showShaderChainEditor = false },
        )
    }
}


@Composable
internal fun CompilerStatsPill(
    enabled: Boolean,
    mode: Int,
    stats: String,
) {
    val colors = watermelon
    val modeLabel = when {
        !enabled -> stringResource(R.string.compiler_mode_off)
        mode == NativeCore.COMPILER_AUTO -> stringResource(R.string.compiler_profile_auto)
        mode == NativeCore.COMPILER_COMPATIBILITY -> stringResource(R.string.compiler_profile_compatibility)
        mode == NativeCore.COMPILER_BALANCED -> stringResource(R.string.compiler_profile_balanced)
        mode == NativeCore.COMPILER_PERFORMANCE -> stringResource(R.string.compiler_profile_performance)
        else -> stringResource(R.string.compiler_profile_ultra)
    }
    val detailText = stats.trim().ifBlank { modeLabel }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) colors.greenDim else colors.surface2)
            .border(1.dp, if (enabled) colors.green.copy(alpha = 0.55f) else colors.line, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Icon(Icons.Filled.Memory, contentDescription = null, tint = if (enabled) colors.green else colors.text2, modifier = Modifier.size(14.dp))
        Text(
            text = "${stringResource(R.string.compiler_title)}: $detailText",
            color = if (enabled) colors.green else colors.text2,
            fontFamily = Manrope,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

