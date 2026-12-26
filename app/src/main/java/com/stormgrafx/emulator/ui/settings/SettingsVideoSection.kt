package com.stormgrafx.emulator.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.GrafxCoreConfig
import com.stormgrafx.emulator.ui.common.StormChoiceOption
import com.stormgrafx.emulator.ui.common.StormSettingsChoiceDialog
import com.stormgrafx.emulator.vulkandriver.GraphicsTelemetry
import com.stormgrafx.emulator.vulkandriver.VulkanDriverManagerSheet
import ru.stormgames.grafx.NativeCore

@Composable
internal fun SettingsChoiceModalsPart1(
    cfg: GrafxCoreConfig,
    vkSupported: Boolean,
    gfxTelemetry: GraphicsTelemetry,
    dlg: SettingsDialogFlags,
) {
    if (dlg.showVulkanDriverSheet) {
        VulkanDriverManagerSheet(onDismiss = { dlg.showVulkanDriverSheet = false })
    }

    if (dlg.showOptimizationProfileChoice) {
        val optChoices = listOf(
            Triple(NativeCore.OPT_LITE, R.string.opt_lite, R.string.opt_lite_desc),
            Triple(NativeCore.OPT_BALANCED, R.string.opt_balanced, R.string.opt_balanced_desc),
            Triple(NativeCore.OPT_PERFORMANCE, R.string.opt_performance, R.string.opt_performance_desc),
            Triple(NativeCore.OPT_HIGH_ACCURACY, R.string.opt_accuracy, R.string.opt_accuracy_desc),
        )
        val activeOpt = GrafxPrefs.getEffectiveOptimizationProfile()
        val selIdx = optChoices.indexOfFirst { it.first == activeOpt }.coerceAtLeast(0)
        val opts = optChoices.map { (_, titleRes, descRes) ->
            StormChoiceOption(
                title = stringResource(titleRes),
                subtitle = stringResource(descRes),
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.opt_profile_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val id = optChoices.getOrElse(idx) { optChoices[1] }.first
                if (id == NativeCore.OPT_PERFORMANCE) {
                    applyMaxPerformanceProfile()
                } else {
                    GrafxPrefs.updateCoreConfig { c ->
                        when (id) {
                            NativeCore.OPT_LITE -> c.copy(
                                optimizationProfile = id,
                                rewindBufferMb = 4,
                                rewindInterval = 2,
                                runAheadFrames = 0,
                                audioInterpMode = NativeCore.INTERP_NEAREST,
                                lcdGhosting = 0,
                                resolutionScale = 1,
                            )
                            NativeCore.OPT_BALANCED -> c.copy(
                                optimizationProfile = id,
                                rewindBufferMb = 16,
                                rewindInterval = 1,
                                audioInterpMode = NativeCore.INTERP_LINEAR,
                            )
                            else -> c.copy(
                                optimizationProfile = id,
                                rewindBufferMb = 24,
                                rewindInterval = 1,
                                audioInterpMode = NativeCore.INTERP_HERMITE,
                            )
                        }
                    }
                }
            },
            onDismiss = { dlg.showOptimizationProfileChoice = false },
        )
    }

    if (dlg.showCompilerModeChoice) {
        val compModes = listOf(
            Triple(NativeCore.COMPILER_AUTO, R.string.compiler_profile_auto, R.string.compiler_profile_auto_desc),
            Triple(NativeCore.COMPILER_COMPATIBILITY, R.string.compiler_profile_compatibility, R.string.compiler_profile_compatibility_desc),
            Triple(NativeCore.COMPILER_BALANCED, R.string.compiler_profile_balanced, R.string.compiler_profile_balanced_desc),
            Triple(NativeCore.COMPILER_PERFORMANCE, R.string.compiler_profile_performance, R.string.compiler_profile_performance_desc),
            Triple(NativeCore.COMPILER_ULTRA, R.string.compiler_profile_ultra, R.string.compiler_profile_ultra_desc),
        )
        val selIdx = compModes.indexOfFirst { it.first == cfg.stormCompilerMode }.coerceAtLeast(0)
        val opts = compModes.map { (_, resId, descRes) ->
            StormChoiceOption(
                title = stringResource(resId),
                subtitle = stringResource(descRes),
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_storm_compiler_mode),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Memory,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = compModes.getOrElse(idx) { compModes.first() }.first
                GrafxPrefs.updateCoreConfig {
                    it.copy(
                        stormCompilerMode = chosen,
                        stormCompilerProfile = NativeCore.stormCompilerProfileFromMode(chosen),
                    )
                }
            },
            onDismiss = { dlg.showCompilerModeChoice = false },
        )
    }

    if (dlg.showCompilerCacheChoice) {
        val caches = listOf(64, 128, 256, 512)
        val selIdx = caches.indexOf(cfg.stormCompilerCacheMb).let { if (it >= 0) it else 0 }
        val opts = caches.map { mb -> StormChoiceOption(title = "$mb MB") }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_storm_compiler_cache),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Memory,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = caches.getOrElse(idx) { 32 }
                GrafxPrefs.updateCoreConfig { it.copy(stormCompilerCacheMb = chosen) }
            },
            onDismiss = { dlg.showCompilerCacheChoice = false },
        )
    }

    if (dlg.showPc88ModelChoice) {
        val models = listOf(
            0 to "N88 V2 (8 MHz)",
            1 to "N88 V1H",
            2 to "N88 V1S",
            3 to "N (PC-8001)",
        )
        val selIdx = cfg.pc88Model.coerceIn(0, models.lastIndex)
        val opts = models.map { StormChoiceOption(title = it.second) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_pc88_model),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Memory,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GrafxPrefs.updateCoreConfig { it.copy(pc88Model = idx.coerceIn(0, 3)) } },
            onDismiss = { dlg.showPc88ModelChoice = false },
        )
    }

    if (dlg.showPc98ClockChoice) {
        val clocks = listOf(10, 20, 25, 33, 66, 100)
        val selIdx = clocks.indexOf(cfg.pc98CpuClockMhz).let { if (it >= 0) it else 2 }
        val opts = clocks.map { mhz -> StormChoiceOption(title = "$mhz MHz") }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_pc98_cpu_clock),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = clocks.getOrElse(idx) { 25 }
                GrafxPrefs.updateCoreConfig { it.copy(pc98CpuClockMhz = chosen) }
            },
            onDismiss = { dlg.showPc98ClockChoice = false },
        )
    }

    if (dlg.showColorCorrectionChoice) {
        val ccList = listOf(
            Triple(NativeCore.CC_NONE, R.string.vid_cc_none, R.string.vid_cc_none_desc),
            Triple(NativeCore.CC_NATIVE_CRT, R.string.vid_cc_native_crt, R.string.vid_cc_native_crt_desc),
            Triple(NativeCore.CC_TURBO_EXPRESS_LCD, R.string.vid_cc_te_lcd, R.string.vid_cc_te_lcd_desc),
            Triple(NativeCore.CC_PC98_AMBER, R.string.vid_cc_pc98_amber, R.string.vid_cc_pc98_amber_desc),
            Triple(NativeCore.CC_PC98_GREEN, R.string.vid_cc_pc98_green, R.string.vid_cc_pc98_green_desc),
        )
        val selIdx = ccList.indexOfFirst { it.first == cfg.colorCorrectionMode }.coerceAtLeast(1)
        val opts = ccList.map { (_, resId, descId) ->
            StormChoiceOption(title = stringResource(resId), subtitle = stringResource(descId))
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_color_correction),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Palette,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = ccList.getOrElse(idx) { ccList[1] }.first
                GrafxPrefs.updateCoreConfig { it.copy(colorCorrectionMode = chosen) }
            },
            onDismiss = { dlg.showColorCorrectionChoice = false },
        )
    }

    if (dlg.showFrameSkipChoice) {
        val values = listOf(0, 1, 2, 3, 4)
        val selIdx = cfg.frameSkip.coerceIn(0, 4)
        val opts = values.map { fs ->
            StormChoiceOption(title = if (fs == 0) stringResource(R.string.off_label) else "$fs")
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_frame_skip),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                GrafxPrefs.updateCoreConfig { it.copy(frameSkip = values.getOrElse(idx) { 0 }) }
            },
            onDismiss = { dlg.showFrameSkipChoice = false },
        )
    }

    if (dlg.showRunAheadChoice) {
        val values = listOf(0, 1, 2)
        val selIdx = cfg.runAheadFrames.coerceIn(0, 2)
        val opts = values.map { ra ->
            StormChoiceOption(
                title = if (ra == 0) stringResource(R.string.off_label) else stringResource(R.string.unit_frames_short, ra),
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_run_ahead),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                GrafxPrefs.updateCoreConfig { it.copy(runAheadFrames = values.getOrElse(idx) { 0 }) }
            },
            onDismiss = { dlg.showRunAheadChoice = false },
        )
    }

    if (dlg.showResolutionScaleChoice) {
        val scales = listOf(1, 2, 3, 4, 5, 6, 7, 8, 12, 16)
        val selIdx = scales.indexOfFirst { it == cfg.resolutionScale }.let { if (it >= 0) it else 0 }
        val opts = scales.map { s ->
            StormChoiceOption(title = stringResource(R.string.vid_scale_native_fmt, s))
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_scale),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.AspectRatio,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                GrafxPrefs.updateCoreConfig { it.copy(resolutionScale = scales.getOrElse(idx) { 1 }) }
            },
            onDismiss = { dlg.showResolutionScaleChoice = false },
        )
    }

    if (dlg.showAspectModeChoice) {
        val selIdx = cfg.aspectMode.coerceIn(0, 2)
        val opts = listOf(
            StormChoiceOption(title = stringResource(R.string.vid_aspect_orig), subtitle = stringResource(R.string.vid_aspect_orig_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_aspect_int), subtitle = stringResource(R.string.vid_aspect_int_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_aspect_full), subtitle = stringResource(R.string.vid_aspect_full_desc)),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_aspect),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.AspectRatio,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                GrafxPrefs.updateCoreConfig { it.copy(aspectMode = idx.coerceIn(0, 2)) }
            },
            onDismiss = { dlg.showAspectModeChoice = false },
        )
    }

    if (dlg.showAudioHighpassChoice) {
        val hpModes = listOf(
            Triple(NativeCore.HIGHPASS_NONE, R.string.off_label, R.string.aud_hp_off_desc),
            Triple(NativeCore.HIGHPASS_ACCURATE, R.string.aud_hp_accurate, R.string.aud_hp_accurate_desc),
            Triple(NativeCore.HIGHPASS_STRONG, R.string.aud_hp_dc, R.string.aud_hp_dc_desc),
        )
        val selIdx = hpModes.indexOfFirst { it.first == cfg.audioHighpassMode }.let { if (it >= 0) it else 0 }
        val opts = hpModes.map { (_, resId, descId) ->
            StormChoiceOption(title = stringResource(resId), subtitle = stringResource(descId))
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.aud_highpass),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.GraphicEq,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = hpModes.getOrElse(idx) { hpModes.first() }.first
                GrafxPrefs.updateCoreConfig { it.copy(audioHighpassMode = chosen) }
            },
            onDismiss = { dlg.showAudioHighpassChoice = false },
        )
    }

    if (dlg.showRendererChoice) {
        val selIdx = if (cfg.graphicsBackend == 1 && vkSupported) 1 else 0
        val vkVerStr = gfxTelemetry.vulkanDeviceApi.ifBlank { gfxTelemetry.vulkanInstanceApi }.ifBlank { "1.0" }
        val opts = listOf(
            StormChoiceOption(
                title = "OpenGL",
                subtitle = stringResource(R.string.vid_min_gles_fmt, gfxTelemetry.glesVersion),
                enabled = true,
            ),
            StormChoiceOption(
                title = "Vulkan",
                subtitle = if (vkSupported) {
                    listOf(stringResource(R.string.vid_min_vk_fmt, vkVerStr), gfxTelemetry.driverInfo.takeIf { it.isNotBlank() }).filterNotNull().joinToString(" \u2022 ")
                } else {
                    stringResource(R.string.vid_vk_not_supported)
                },
                enabled = vkSupported,
            ),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_renderer_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Tv,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GrafxPrefs.updateCoreConfig { it.copy(graphicsBackend = idx) } },
            onDismiss = { dlg.showRendererChoice = false },
        )
    }

    if (dlg.showFsrQualityChoice) {
        val selIdx = cfg.fsrQualityMode.coerceIn(0, 5)
        val opts = listOf(
            StormChoiceOption(title = stringResource(R.string.vid_fsr_q_native), subtitle = stringResource(R.string.vid_fsr_q_native_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_fsr_q_super), subtitle = stringResource(R.string.vid_fsr_q_super_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_fsr_q_quality), subtitle = stringResource(R.string.vid_fsr_q_quality_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_fsr_q_balanced), subtitle = stringResource(R.string.vid_fsr_q_balanced_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_fsr_q_performance), subtitle = stringResource(R.string.vid_fsr_q_performance_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_fsr_q_ultra_perf), subtitle = stringResource(R.string.vid_fsr_q_ultra_perf_desc)),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_fsr_quality),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.GridView,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GrafxPrefs.updateCoreConfig { it.copy(fsrQualityMode = idx) } },
            onDismiss = { dlg.showFsrQualityChoice = false },
        )
    }

    if (dlg.showDepth3dModeChoice) {
        val selIdx = cfg.depth3dMode.coerceIn(0, 3)
        val opts = listOf(
            StormChoiceOption(title = stringResource(R.string.vid_depth3d_mode_off), subtitle = stringResource(R.string.vid_depth3d_mode_off_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_depth3d_mode_gyro), subtitle = stringResource(R.string.vid_depth3d_mode_gyro_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_depth3d_mode_anaglyph), subtitle = stringResource(R.string.vid_depth3d_mode_anaglyph_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_depth3d_mode_sbs), subtitle = stringResource(R.string.vid_depth3d_mode_sbs_desc)),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_depth3d_mode_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.GridView,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GrafxPrefs.updateCoreConfig { it.copy(depth3dMode = idx) } },
            onDismiss = { dlg.showDepth3dModeChoice = false },
        )
    }

    if (dlg.showDepth3dStrengthChoice) {
        val strengths = listOf(25, 50, 75, 100)
        val selIdx = strengths.indexOf(cfg.depth3dStrength).let { if (it >= 0) it else 1 }
        val opts = strengths.map { pct -> StormChoiceOption(title = "$pct%") }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_depth3d_strength_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.GridView,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = strengths.getOrElse(idx) { 50 }
                GrafxPrefs.updateCoreConfig { it.copy(depth3dStrength = chosen) }
            },
            onDismiss = { dlg.showDepth3dStrengthChoice = false },
        )
    }

    if (dlg.showVideoFilterChoice) {
        val builtinFilters = listOf(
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
        val isMaxPerf = GrafxPrefs.getEffectiveOptimizationProfile() == NativeCore.OPT_PERFORMANCE
        val selIdx = builtinFilters.indexOfFirst { it.first == cfg.videoFilter }.coerceAtLeast(0)
        val opts = builtinFilters.map { (id, titleRes, descRes) ->
            val disabled = id == NativeCore.FILTER_FSR3 && isMaxPerf
            StormChoiceOption(
                title = stringResource(titleRes),
                subtitle = if (disabled) {
                    "${stringResource(descRes)} - ${stringResource(R.string.video_interlock_locked_by_max_perf_tag)}"
                } else {
                    stringResource(descRes)
                },
                enabled = !disabled,
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_builtin_filter),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Tune,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val filterId = builtinFilters.getOrElse(idx) { builtinFilters.first() }.first
                GrafxPrefs.updateCoreConfig { it.copy(videoFilter = filterId) }
                ConsoleSystem.entries.forEach { sys ->
                    GrafxPrefs.updateOverlayProfile(sys) { it.copy(shaderOverlay = filterId, retroArchShaderPath = "") }
                }
                runCatching { NativeCore.nativeSetRetroArchShader("") }
            },
            onDismiss = { dlg.showVideoFilterChoice = false },
        )
    }

    if (dlg.showUpscalerChoice) {
        val upscalers = listOf(
            Triple(NativeCore.UPSCALE_NONE, R.string.upscaler_nearest, R.string.upscaler_nearest_desc),
            Triple(NativeCore.UPSCALE_EPX_2X, R.string.upscaler_scale2x, R.string.upscaler_scale2x_desc),
            Triple(NativeCore.UPSCALE_SCALE3X, R.string.upscaler_scale3x, R.string.upscaler_scale3x_desc),
            Triple(NativeCore.UPSCALE_XBRZ_2X, R.string.upscaler_xbrz_2x, R.string.upscaler_xbrz_2x_desc),
            Triple(NativeCore.UPSCALE_XBRZ_3X, R.string.upscaler_xbrz_3x, R.string.upscaler_xbrz_3x_desc),
            Triple(NativeCore.UPSCALE_XBRZ_4X, R.string.upscaler_xbrz_4x, R.string.upscaler_xbrz_4x_desc),
        )
        val selIdx = upscalers.indexOfFirst { it.first == cfg.upscaleMode }.coerceAtLeast(0)
        val opts = upscalers.map { (_, resId, descId) ->
            StormChoiceOption(title = stringResource(resId), subtitle = stringResource(descId))
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_upscaler),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Tune,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val id = upscalers.getOrElse(idx) { upscalers.first() }.first
                GrafxPrefs.updateCoreConfig {
                    val sc = if (id != NativeCore.UPSCALE_NONE && it.resolutionScale < 2) 2 else it.resolutionScale
                    it.copy(upscaleMode = id, resolutionScale = sc)
                }
            },
            onDismiss = { dlg.showUpscalerChoice = false },
        )
    }
}
