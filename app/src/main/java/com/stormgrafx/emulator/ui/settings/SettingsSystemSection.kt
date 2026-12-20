package com.stormgrafx.emulator.ui.settings

import android.widget.Toast
import java.io.File
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.vulkandriver.VulkanDriverMetaHelper
import com.stormgrafx.emulator.data.RetroArchShaderPreset
import com.stormgrafx.emulator.data.ShaderRepository
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.GrafxCoreConfig
import com.stormgrafx.emulator.ui.common.StormChoiceOption
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCard
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCategory
import com.stormgrafx.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormgrafx.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormgrafx.emulator.ui.common.StormPlatformDropdown
import com.stormgrafx.emulator.ui.emulator.skin.UnifiedSkinBezelDialog
import com.stormgrafx.emulator.ui.common.StormShaderGalleryDialog
import com.stormgrafx.emulator.ui.theme.StormTvCalibrationFullscreenDialog
import com.stormgrafx.emulator.ui.theme.TvCalibrationMode
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import com.stormgrafx.emulator.vulkandriver.GpuDeviceProfile
import com.stormgrafx.emulator.vulkandriver.GpuVendorFamily
import com.stormgrafx.emulator.vulkandriver.GraphicsTelemetry
import com.stormgrafx.emulator.vulkandriver.VulkanDriverManager
import ru.stormgames.grafx.NativeCore
import kotlin.math.roundToInt

@Composable
internal fun SettingsVideoPageContent(
    cfg: GrafxCoreConfig,
    vkSupported: Boolean,
    gfxTelemetry: GraphicsTelemetry,
    nativeVkTelemetry: NativeVulkanTelemetryParsed,
    gpuProfile: GpuDeviceProfile,
    vkGpuName: String,
    librashaderReady: Boolean,
    shaderTabSystem: ConsoleSystem,
    onShaderTabChange: (ConsoleSystem) -> Unit,
    shaderPresets: List<RetroArchShaderPreset>,
    onImportShader: (ConsoleSystem) -> Unit,
    displayRefreshHz: Float,
    dlg: SettingsDialogFlags,
) {
    val context = LocalContext.current
    val colors = watermelon
    val shaderTabClickSet = onShaderTabChange
    val rendererOptions = listOf(
        StormChoiceOption(title = "OpenGL", enabled = true),
        StormChoiceOption(title = "Vulkan", enabled = vkSupported),
    )
    val effRendererIdx = if (cfg.graphicsBackend == 1 && vkSupported) 1 else 0
    val activeRendererSummary = rendererOptions[effRendererIdx].title

    StormDsPreferenceCategory(stringResource(R.string.vid_renderer_section))
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_renderer_title),
        summary = activeRendererSummary,
        onClick = { dlg.showRendererChoice = true },
    )

    val vkVer = gfxTelemetry.vulkanDeviceApi.ifBlank { gfxTelemetry.vulkanInstanceApi }.ifBlank { "1.0" }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(13.dp))
            .padding(horizontal = 15.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.vid_gpu_info_title),
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
        )
        if (vkGpuName.isNotBlank()) {
            Text(
                text = vkGpuName,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = stringResource(R.string.vid_min_gles_fmt, gfxTelemetry.glesVersion),
            color = colors.green,
            fontFamily = WatermelonMono,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (nativeVkTelemetry.vendorIdHex.isNotBlank() && nativeVkTelemetry.deviceIdHex.isNotBlank()) {
            Text(
                text = "Vendor ${nativeVkTelemetry.vendorIdHex} / Device ${nativeVkTelemetry.deviceIdHex}",
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 10.5.sp,
            )
        }
        Text(
            text = if (vkSupported) {
                stringResource(R.string.vid_min_vk_fmt, vkVer)
            } else {
                stringResource(R.string.vid_vk_not_supported)
            },
            color = if (vkSupported) Color(0xFF22C55E) else colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (nativeVkTelemetry.maxSampledImages > 0 || nativeVkTelemetry.maxStorageImages > 0) {
            Text(
                text = stringResource(
                    R.string.vid_vk_limits_fmt,
                    nativeVkTelemetry.maxSampledImages,
                    nativeVkTelemetry.maxStorageImages,
                ),
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 10.5.sp,
            )
        }
        val isMali = nativeVkTelemetry.isMali || gpuProfile.vendorFamily == GpuVendorFamily.ARM_MALI
        if (isMali) {
            Text(
                text = "ARM Mali: ${gpuProfile.maliArchFamily.localizedName()}",
                color = Color(0xFFF59E0B),
                fontFamily = WatermelonMono,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }

    val isMaliDev = nativeVkTelemetry.isMali || gpuProfile.vendorFamily == GpuVendorFamily.ARM_MALI
    if (isMaliDev) {
        val maliWarnMsg = when {
            nativeVkTelemetry.isMalisx2OrPanvk -> stringResource(R.string.vid_mali_panvk_active_warn)
            nativeVkTelemetry.isMaliG52G57 -> stringResource(R.string.vid_mali_g52_warn)
            !gpuProfile.isMalisx2Supported -> stringResource(R.string.vid_mali_unsupported_panvk_warn)
            else -> stringResource(R.string.vk_mgr_advice_mali)
        }
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            MaliWarningBanner(message = maliWarnMsg)
        }
        StormDsSwitchPreferenceCard(
            title = stringResource(R.string.vid_mali_compat_auto),
            checked = cfg.maliCompatProfileAuto,
            onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(maliCompatProfileAuto = c) } },
        )
    }

    StormDsPreferenceCard(
        title = stringResource(R.string.vid_scale),
        summary = stringResource(R.string.vid_scale_native_fmt, cfg.resolutionScale),
        onClick = { dlg.showResolutionScaleChoice = true },
    )

    val autoOrient by GrafxPrefs.autoSkinBezelState
    val bezelOverlayProfile = GrafxPrefs.overlayStates[shaderTabSystem]?.value ?: GrafxPrefs.getOverlayProfile(shaderTabSystem)
    val activeSkinKey = bezelOverlayProfile.skinId.ifBlank { GrafxPrefs.getSkinKey(shaderTabSystem) }
    val activeSkinSummary = if (bezelOverlayProfile.enable3dShell) {
        val skinLabel = GrafxPrefs.getSkinDisplayLabel(context, shaderTabSystem, activeSkinKey)
        if (autoOrient) "$skinLabel (${stringResource(R.string.auto_skin_bezel_title)})" else skinLabel
    } else {
        stringResource(R.string.off_label)
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.skin_bezel_unified_title),
        summary = activeSkinSummary,
        onClick = { dlg.showUnifiedSkinBezelDialog = true },
    )
    if (dlg.showUnifiedSkinBezelDialog) {
        UnifiedSkinBezelDialog(
            initialSystem = shaderTabSystem,
            onDismiss = { dlg.showUnifiedSkinBezelDialog = false },
        )
    }

    val tvMode = TvCalibrationMode.fromId(cfg.tvCalibrationMode)
    StormDsPreferenceCard(
        title = stringResource(R.string.tv_calibration_title),
        summary = if (tvMode == TvCalibrationMode.OFF) {
            stringResource(R.string.tv_calibration_desc)
        } else {
            context.getString(grafxTvCalibrationModeResId(tvMode))
        },
        onClick = { dlg.showTvCalibrationDialog = true },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.tv_calibration_bg_toggle),
        summary = stringResource(R.string.tv_calibration_bg_desc),
        checked = cfg.tvCalibrationAsBackground,
        onCheckedChange = { checked ->
            GrafxPrefs.updateCoreConfig {
                val nextMode = if (checked && TvCalibrationMode.fromId(it.tvCalibrationMode) == TvCalibrationMode.OFF) {
                    TvCalibrationMode.WHITE_SNOW.id
                } else {
                    it.tvCalibrationMode
                }
                it.copy(tvCalibrationAsBackground = checked, tvCalibrationMode = nextMode)
            }
        },
    )
    if (dlg.showTvCalibrationDialog) {
        StormTvCalibrationFullscreenDialog(
            initialMode = tvMode,
            backgroundEnabled = cfg.tvCalibrationAsBackground,
            onSelectMode = { mode ->
                GrafxPrefs.updateCoreConfig { it.copy(tvCalibrationMode = mode.id) }
            },
            onToggleBackground = { enabled ->
                GrafxPrefs.updateCoreConfig {
                    val nextMode = if (enabled && TvCalibrationMode.fromId(it.tvCalibrationMode) == TvCalibrationMode.OFF) {
                        TvCalibrationMode.WHITE_SNOW.id
                    } else {
                        it.tvCalibrationMode
                    }
                    it.copy(tvCalibrationAsBackground = enabled, tvCalibrationMode = nextMode)
                }
            },
            onDismiss = { dlg.showTvCalibrationDialog = false },
            modeLabel = { m -> context.getString(grafxTvCalibrationModeResId(m)) },
            titleText = stringResource(R.string.tv_calibration_title),
            backgroundToggleLabel = stringResource(R.string.tv_calibration_bg_toggle),
            hudHintText = stringResource(R.string.tv_calibration_hud_hint),
            closeLabel = stringResource(R.string.close),
        )
    }

    if (vkSupported || cfg.graphicsBackend == 1) {
        StormDsPreferenceCategory(stringResource(R.string.vid_vulkan_driver_cat))
        val installedDrivers = GrafxPrefs.installedVulkanDriversState.value
        val activeDriverObj = cfg.customVulkanDriverPath.takeIf { it.isNotBlank() }?.let { path ->
            VulkanDriverMetaHelper.findInstalledDriverByPath(path, installedDrivers)
        }
        val activeDriverSub = if (cfg.customVulkanDriverPath.isBlank()) {
            stringResource(R.string.vid_driver_active_system)
        } else {
            val name = activeDriverObj?.formattedDetailedLabel() ?: java.io.File(cfg.customVulkanDriverPath).name
            stringResource(R.string.vid_driver_active_custom_fmt, name)
        }
        StormDsPreferenceCard(
            title = stringResource(R.string.vk_mgr_title),
            summary = activeDriverSub,
            onClick = { dlg.showVulkanDriverSheet = true },
            trailing = if (cfg.customVulkanDriverPath.isNotBlank()) {
                {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.red.copy(alpha = 0.2f))
                            .clickable { VulkanDriverManager.setSystemDriver() }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(stringResource(R.string.reset), color = colors.red, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                null
            },
        )
        var vkCacheTick by remember { mutableIntStateOf(0) }
        val vkCacheSizeLabel = remember(vkCacheTick) {
            val dirs = listOf(
                File(context.cacheDir, "vk_pipeline_cache"),
                File(context.cacheDir, "mesa_cache"),
                ShaderRepository.getShaderCacheDir(context),
            )
            val bytes = dirs.sumOf { d ->
                if (!d.exists()) 0L else d.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            }
            if (bytes >= 1024L * 1024L) {
                String.format(java.util.Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
            } else {
                "${(bytes / 1024L).coerceAtLeast(0L)} KB"
            }
        }
        StormDsSwitchPreferenceCard(
            title = stringResource(R.string.vid_vk_shader_cache),
            summary = stringResource(R.string.vid_vk_shader_cache_sub),
            checked = cfg.vkShaderCacheEnabled,
            onCheckedChange = { enabled ->
                GrafxPrefs.updateCoreConfig { it.copy(vkShaderCacheEnabled = enabled) }
                val cacheDir = if (enabled) {
                    File(context.cacheDir, "vk_pipeline_cache").apply { mkdirs() }.absolutePath
                } else {
                    ""
                }
                runCatching { NativeCore.nativeVkSetCacheDir(cacheDir) }
            },
        )
        StormDsPreferenceCard(
            title = stringResource(R.string.vid_vk_shader_cache_clear),
            summary = stringResource(R.string.vid_vk_shader_cache_size_fmt, vkCacheSizeLabel),
            icon = Icons.Filled.DeleteSweep,
            onClick = {
                listOf(
                    File(context.cacheDir, "vk_pipeline_cache"),
                    File(context.cacheDir, "mesa_cache"),
                    ShaderRepository.getShaderCacheDir(context),
                ).forEach { d -> runCatching { if (d.exists()) d.deleteRecursively(); d.mkdirs() } }
                vkCacheTick++
                Toast.makeText(context, context.getString(R.string.vid_vk_shader_cache_cleared), Toast.LENGTH_SHORT).show()
            },
        )
    }

    val upscalers = listOf(
        NativeCore.UPSCALE_NONE to stringResource(R.string.upscaler_nearest),
        NativeCore.UPSCALE_EPX_2X to stringResource(R.string.upscaler_scale2x),
        NativeCore.UPSCALE_SCALE3X to stringResource(R.string.upscaler_scale3x),
        NativeCore.UPSCALE_XBRZ_2X to stringResource(R.string.upscaler_xbrz_2x),
        NativeCore.UPSCALE_XBRZ_3X to stringResource(R.string.upscaler_xbrz_3x),
        NativeCore.UPSCALE_XBRZ_4X to stringResource(R.string.upscaler_xbrz_4x),
    )
    val activeUpscalerLabel = upscalers.firstOrNull { it.first == cfg.upscaleMode }?.second
        ?: upscalers.first().second
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_upscaler),
        summary = activeUpscalerLabel,
        onClick = { dlg.showUpscalerChoice = true },
    )

    val aspectLabel = stringResource(
        when (cfg.aspectMode) {
            1 -> R.string.vid_aspect_int
            2 -> R.string.vid_aspect_full
            else -> R.string.vid_aspect_orig
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_aspect),
        summary = aspectLabel,
        onClick = { dlg.showAspectModeChoice = true },
    )

    // AMD FSR 1/3, RCAS Sharpness & Frame Generation
    val activeTabSlangp = GrafxPrefs.getOverlayProfile(shaderTabSystem).retroArchShaderPath
    val anySlangpPath = activeTabSlangp.ifBlank {
        ConsoleSystem.entries
            .map { GrafxPrefs.getOverlayProfile(it).retroArchShaderPath }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
    }
    val clearAllSlangp: () -> Unit = {
        ConsoleSystem.entries.forEach { sys ->
            GrafxPrefs.updateOverlayProfile(sys) { it.copy(retroArchShaderPath = "") }
        }
        runCatching { NativeCore.nativeSetRetroArchShader("") }
    }
    val interlock = computeVideoInterlockState(
        cfg = cfg,
        activeSlangpPath = anySlangpPath,
        effectiveFilter = cfg.videoFilter,
        isVulkan = cfg.graphicsBackend == 1,
        displayRefreshHz = displayRefreshHz,
        fsrQualityMode = cfg.fsrQualityMode,
        fsrSharpness = cfg.fsrSharpness,
        autoSkinBezelOrientation = autoOrient,
    )

    StormDsPreferenceCategory(stringResource(R.string.vid_fsr_section))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        VideoInterlockBanner(
            state = interlock,
            onClearSlangp = clearAllSlangp,
            onSwitchToBalanced = { applyBalancedProfile() },
        )
        if (interlock.builtinFiltersLocked) {
            InterlockInlineHint(
                message = stringResource(R.string.video_interlock_locked_by_slangp),
                actionLabel = stringResource(R.string.video_interlock_clear_slangp),
                isWarning = true,
                onAction = clearAllSlangp,
            )
        }
    }

        val builtinFilters = listOf(
        NativeCore.FILTER_CRT_SHADOW to R.string.filter_crt_shadow,
        NativeCore.FILTER_SCANLINES to R.string.filter_crt_scanlines,
        NativeCore.FILTER_SHARP_LCD to R.string.filter_sharp_lcd,
        NativeCore.FILTER_SHARP_BILINEAR to R.string.filter_sharp_bilinear,
        NativeCore.FILTER_XBRZ_LITE to R.string.filter_xbrz_lite,
        NativeCore.FILTER_SMOOTH_BILINEAR to R.string.filter_smooth_bilinear,
        NativeCore.FILTER_NONE to R.string.filter_nearest,
        NativeCore.FILTER_FSR1 to R.string.filter_fsr1,
        NativeCore.FILTER_FSR3 to R.string.filter_fsr3,
    )
    val activeFilterRes = builtinFilters.firstOrNull { it.first == cfg.videoFilter }?.second
        ?: builtinFilters.first().second
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_builtin_filter),
        summary = stringResource(activeFilterRes),
        enabled = !interlock.builtinFiltersLocked,
        onClick = { dlg.showVideoFilterChoice = true },
    )

    val fsrQualities = listOf(
        Triple(NativeCore.FSR_QUALITY_NATIVE, R.string.vid_fsr_q_native, R.string.vid_fsr_q_native_desc),
        Triple(NativeCore.FSR_QUALITY_SUPER_QUALITY, R.string.vid_fsr_q_super, R.string.vid_fsr_q_super_desc),
        Triple(NativeCore.FSR_QUALITY_QUALITY, R.string.vid_fsr_q_quality, R.string.vid_fsr_q_quality_desc),
        Triple(NativeCore.FSR_QUALITY_BALANCED, R.string.vid_fsr_q_balanced, R.string.vid_fsr_q_balanced_desc),
        Triple(NativeCore.FSR_QUALITY_PERFORMANCE, R.string.vid_fsr_q_performance, R.string.vid_fsr_q_performance_desc),
        Triple(NativeCore.FSR_QUALITY_ULTRA_PERFORMANCE, R.string.vid_fsr_q_ultra_perf, R.string.vid_fsr_q_ultra_perf_desc),
    )
    val activeFsrTriple = fsrQualities.getOrElse(cfg.fsrQualityMode.coerceIn(0, 5)) { fsrQualities.first() }
    val activeFsrQualityLabel = "${stringResource(activeFsrTriple.second)}\n${stringResource(activeFsrTriple.third)}"
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_fsr_quality),
        summary = if (interlock.fsrParamsLocked && !interlock.isFsrFilter) {
            "${stringResource(activeFsrTriple.second)} (${stringResource(R.string.fsr_interlock_requires_fsr)})"
        } else {
            activeFsrQualityLabel
        },
        enabled = !interlock.fsrParamsLocked,
        onClick = { dlg.showFsrQualityChoice = true },
    )

    StormDsSeekBarPreferenceCard(
        title = stringResource(R.string.vid_fsr_sharpness),
        valueText = "${cfg.fsrSharpness.coerceIn(0, 100)}%",
        value = cfg.fsrSharpness.toFloat(),
        valueRange = 0f..100f,
        formatValue = { "${it.roundToInt().coerceIn(0, 100)}%" },
        enabled = !interlock.fsrParamsLocked,
        onValueChangeFinished = { v ->
            GrafxPrefs.updateCoreConfig { it.copy(fsrSharpness = v.roundToInt().coerceIn(0, 100)) }
        },
    )

    val frameGenEnabled = !interlock.frameGenLocked
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.vid_frame_gen_title),
        summary = stringResource(
            if (interlock.frameGenLocked) R.string.video_interlock_frame_gen_locked_max_perf
            else R.string.vid_frame_gen_sub,
        ),
        checked = cfg.frameGenerationEnabled && frameGenEnabled,
        enabled = frameGenEnabled,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(frameGenerationEnabled = c) } },
    )
    if (interlock.showVulkanLowHzWarning) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            InterlockInlineHint(
                message = stringResource(R.string.video_interlock_frame_gen_vulkan_hz_warn),
                isWarning = true,
            )
        }
    }

    // 3D Depth, Effects and Color
    val depthModeResList = listOf(
        R.string.vid_depth3d_mode_off,
        R.string.vid_depth3d_mode_gyro,
        R.string.vid_depth3d_mode_anaglyph,
        R.string.vid_depth3d_mode_sbs,
    )
    StormDsPreferenceCategory(stringResource(R.string.vid_depth3d_section))
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_depth3d_mode_title),
        summary = stringResource(depthModeResList[cfg.depth3dMode.coerceIn(0, 3)]),
        onClick = { dlg.showDepth3dModeChoice = true },
    )
    if (cfg.depth3dMode != 0) {
        StormDsPreferenceCard(
            title = stringResource(R.string.vid_depth3d_strength_title),
            summary = "${cfg.depth3dStrength}%",
            onClick = { dlg.showDepth3dStrengthChoice = true },
        )
    }

    val ccOptions = listOf(
        NativeCore.CC_NONE to R.string.vid_cc_none,
        NativeCore.CC_NATIVE_CRT to R.string.vid_cc_native_crt,
        NativeCore.CC_TURBO_EXPRESS_LCD to R.string.vid_cc_te_lcd,
        NativeCore.CC_PC98_AMBER to R.string.vid_cc_pc98_amber,
        NativeCore.CC_PC98_GREEN to R.string.vid_cc_pc98_green,
    )
    val activeCcLabel = stringResource(
        ccOptions.firstOrNull { it.first == cfg.colorCorrectionMode }?.second ?: R.string.vid_cc_native_crt
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_color_correction),
        summary = activeCcLabel,
        onClick = { dlg.showColorCorrectionChoice = true },
    )
    StormDsSeekBarPreferenceCard(
        title = stringResource(R.string.vid_lcd_ghosting),
        valueText = if (cfg.lcdGhosting == 0) stringResource(R.string.off_label) else "${cfg.lcdGhosting}%",
        value = cfg.lcdGhosting.toFloat(),
        valueRange = 0f..50f,
        steps = 9,
        formatValue = { v ->
            val snapped = ((v / 5f).roundToInt() * 5).coerceIn(0, 50)
            if (snapped == 0) "0%" else "$snapped%"
        },
        onValueChangeFinished = { v ->
            val snapped = ((v / 5f).roundToInt() * 5).coerceIn(0, 50)
            GrafxPrefs.updateCoreConfig { it.copy(lcdGhosting = snapped) }
        },
    )

    // RetroArch Shaders
    StormDsPreferenceCategory(stringResource(R.string.vid_shaders))
    StormDsPreferenceCard(
        title = stringResource(R.string.shader_chain_editor_title),
        summary = stringResource(R.string.shader_chain_editor_sub),
        icon = Icons.Filled.Tune,
        onClick = { dlg.showShaderChainEditor = true },
    )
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
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(if (librashaderReady) R.string.set_librashader_active else R.string.set_librashader_fallback),
                color = if (librashaderReady) Color(0xFF22C55E) else colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green, RoundedCornerShape(8.dp))
                    .clickable { onImportShader(shaderTabSystem) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(stringResource(R.string.vid_import_shader), color = colors.green, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        StormPlatformDropdown(
            selectedSystem = shaderTabSystem,
            onSelectSystem = onShaderTabChange,
            modifier = Modifier.fillMaxWidth(),
        )

        val activeShaderPath = GrafxPrefs.getOverlayProfile(shaderTabSystem).retroArchShaderPath
        val shaderTabInterlock = computeVideoInterlockState(
            cfg = cfg,
            activeSlangpPath = activeShaderPath,
            effectiveFilter = cfg.videoFilter,
            isVulkan = cfg.graphicsBackend == 1,
            displayRefreshHz = displayRefreshHz,
            fsrQualityMode = cfg.fsrQualityMode,
            fsrSharpness = cfg.fsrSharpness,
        )
        VideoInterlockBanner(
            state = shaderTabInterlock,
            compact = true,
            onClearSlangp = {
                GrafxPrefs.updateOverlayProfile(shaderTabSystem) { it.copy(retroArchShaderPath = "") }
                runCatching { NativeCore.nativeSetRetroArchShader("") }
            },
            onSwitchToBalanced = { applyBalancedProfile() },
        )
        val activePreset = shaderPresets.firstOrNull { it.path == activeShaderPath }
        val activePresetLabel = activePreset?.let { if (it.displayNameRes != 0) stringResource(it.displayNameRes) else it.displayName } ?: stringResource(R.string.off_label)
        StormDsPreferenceCard(
            title = stringResource(R.string.video_shader_catalog_title),
            summary = "$activePresetLabel (${shaderPresets.size})",
            icon = Icons.Filled.AutoAwesome,
            onClick = { dlg.showShaderPresetChoice = true },
        )
    }

    if (dlg.showShaderPresetChoice) {
        val activeShaderPath = GrafxPrefs.getOverlayProfile(shaderTabSystem).retroArchShaderPath
        StormShaderGalleryDialog(
            activeShaderPath = activeShaderPath,
            initialPresets = shaderPresets,
            onApply = { chosen ->
                GrafxPrefs.updateOverlayProfile(shaderTabSystem) { it.copy(retroArchShaderPath = chosen.path) }
                runCatching { NativeCore.nativeSetRetroArchShader(chosen.path) }
                dlg.showShaderPresetChoice = false
            },
            onDismiss = { dlg.showShaderPresetChoice = false },
        )
    }
}

private fun grafxTvCalibrationModeResId(mode: TvCalibrationMode): Int {
    return when (mode) {
        TvCalibrationMode.OFF -> R.string.tv_mode_off
        TvCalibrationMode.WHITE_SNOW -> R.string.tv_mode_white_snow
        TvCalibrationMode.UEIT -> R.string.tv_mode_ueit
        TvCalibrationMode.TIT_0249 -> R.string.tv_mode_tit_0249
        TvCalibrationMode.SMPTE -> R.string.tv_mode_smpte
        TvCalibrationMode.PM5544 -> R.string.tv_mode_pm5544
        TvCalibrationMode.EBU -> R.string.tv_mode_ebu
        TvCalibrationMode.FUBK -> R.string.tv_mode_fubk
        TvCalibrationMode.INDIAN_HEAD -> R.string.tv_mode_indian_head
    }
}
