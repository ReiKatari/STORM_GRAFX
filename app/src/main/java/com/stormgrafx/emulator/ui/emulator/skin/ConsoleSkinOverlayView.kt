package com.stormgrafx.emulator.ui.emulator.skin

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.StormGrafxApplication
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.ScreenRectConfig

enum class GrafxSkinId(
    val key: String,
    val system: ConsoleSystem?,
    @StringRes val labelRes: Int,
) {
    NONE("none", null, R.string.skin_none),

    // TurboGrafx-16 / PC Engine / TurboDuo / SuperGrafx / TurboExpress (10 models)
    TG16_CHARCOAL("tg16_charcoal", ConsoleSystem.TG16, R.string.skin_tg16_charcoal),
    PCE_WHITE("pce_white", ConsoleSystem.TG16, R.string.skin_pce_white),
    COREGRAFX_BLUE("coregrafx_blue", ConsoleSystem.TG16, R.string.skin_coregrafx_blue),
    COREGRAFX2_ORANGE("coregrafx2_orange", ConsoleSystem.TG16, R.string.skin_coregrafx2_orange),
    TURBODUO_PRO("turboduo_pro", ConsoleSystem.TGCD, R.string.skin_turboduo_pro),
    PCE_DUO_RX("pce_duo_rx", ConsoleSystem.TGCD, R.string.skin_pce_duo_rx),
    SUPERGRAFX_CYBER("supergrafx_cyber", ConsoleSystem.SGFX, R.string.skin_supergrafx_cyber),
    TURBOEXPRESS_HANDHELD("turboexpress_handheld", ConsoleSystem.TURBOEXPRESS, R.string.skin_turboexpress_handheld),
    PCE_GT_CARBON("pce_gt_carbon", ConsoleSystem.TURBOEXPRESS, R.string.skin_pce_gt_carbon),
    NEC_STORM_AURORA("nec_storm_aurora", ConsoleSystem.TG16, R.string.skin_nec_storm_aurora),

    // NEC PC-FX (2 models)
    PCFX_TOWER_WHITE("pcfx_tower_white", ConsoleSystem.PCFX, R.string.skin_pcfx_tower_white),
    PCFX_DARK_EDITION("pcfx_dark_edition", ConsoleSystem.PCFX, R.string.skin_pcfx_dark_edition),

    // NEC Home & Business Computers (11 models)
    PC6001_CLASSIC("pc6001_classic", ConsoleSystem.PC6001, R.string.skin_pc6001_classic),
    PC6001_MK2("pc6001_mk2", ConsoleSystem.PC6001, R.string.skin_pc6001_mk2),
    PC6601_SR("pc6601_sr", ConsoleSystem.PC6601, R.string.skin_pc6601_sr),
    PC8001_BEIGE("pc8001_beige", ConsoleSystem.PC8001, R.string.skin_pc8001_beige),
    PC8001_MK2("pc8001_mk2", ConsoleSystem.PC8001, R.string.skin_pc8001_mk2),
    PC8801_MKIISR("pc8801_mkiisr", ConsoleSystem.PC8801, R.string.skin_pc8801_mkiisr),
    PC8801_MA2("pc8801_ma2", ConsoleSystem.PC8801, R.string.skin_pc8801_ma2),
    PC9801_VM("pc9801_vm", ConsoleSystem.PC9801, R.string.skin_pc9801_vm),
    PC9801_AMBER_CRT("pc9801_amber_crt", ConsoleSystem.PC9801, R.string.skin_pc9801_amber_crt),
    PC9801_GREEN_CRT("pc9801_green_crt", ConsoleSystem.PC9801, R.string.skin_pc9801_green_crt),
    PC9821_RA("pc9821_ra", ConsoleSystem.PC9821, R.string.skin_pc9821_ra),
    TRINITRON_CRT("trinitron_crt", null, R.string.skin_trinitron_crt);

    fun localizedLabel(@Suppress("UNUSED_PARAMETER") context: Context): String =
        StormGrafxApplication.appString(labelRes)

    @Composable
    fun localizedLabel(): String = stringResource(labelRes)

    companion object {
        fun forSystem(system: ConsoleSystem): List<GrafxSkinId> {
            val sysSkins = entries.filter { it.system == system }
            val shared = listOf(TRINITRON_CRT, NEC_STORM_AURORA, NONE).filter { it !in sysSkins }
            return sysSkins + shared
        }

        fun fromKey(key: String?, system: ConsoleSystem): GrafxSkinId {
            if (key.isNullOrBlank() || key.equals(NONE.key, ignoreCase = true)) return NONE
            val found = entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
            if (found != null) return found
            return when (system) {
                ConsoleSystem.TG16 -> TG16_CHARCOAL
                ConsoleSystem.TGCD -> TURBODUO_PRO
                ConsoleSystem.SGFX -> SUPERGRAFX_CYBER
                ConsoleSystem.TURBOEXPRESS -> TURBOEXPRESS_HANDHELD
                ConsoleSystem.PCFX -> PCFX_TOWER_WHITE
                ConsoleSystem.PC6001 -> PC6001_CLASSIC
                ConsoleSystem.PC6601 -> PC6601_SR
                ConsoleSystem.PC8001 -> PC8001_BEIGE
                ConsoleSystem.PC8801 -> PC8801_MKIISR
                ConsoleSystem.PC9801 -> PC9801_VM
                ConsoleSystem.PC9821 -> PC9821_RA
            }
        }
    }
}

private enum class HardwareShellForm {
    TURBOGRAFX_16,
    PC_ENGINE,
    COREGRAFX,
    TURBODUO,
    SUPERGRAFX,
    TURBOEXPRESS,
    PCFX,
    NEC_DESKTOP_CRT,
    TRINITRON_CRT,
    STORM_AURORA,
}

private data class SkinColors(
    val bodyTop: Color,
    val bodyBottom: Color,
    val bezelOuter: Color,
    val bezelInner: Color,
    val accent: Color,
    val secondaryTrim: Color,
    val brandText: Color,
    val powerLed: Color,
    val form: HardwareShellForm,
    val translucent: Boolean = false,
    val metallic: Boolean = false,
    val title: String,
    val isDark: Boolean = true,
) {
    val hasDualActivityLed: Boolean
        get() = form == HardwareShellForm.TURBODUO ||
            form == HardwareShellForm.PCFX ||
            form == HardwareShellForm.NEC_DESKTOP_CRT
}

private fun resolvePalette(id: GrafxSkinId): SkinColors = when (id) {
    GrafxSkinId.TG16_CHARCOAL -> SkinColors(
        Color(0xFF23262E), Color(0xFF111318), Color(0xFF3D4250), Color(0xFF151820),
        Color(0xFFFF5500), Color(0xFF94A3B8), Color(0xFFF8FAFC), Color(0xFFFF5500),
        HardwareShellForm.TURBOGRAFX_16, translucent = false, metallic = false, title = "NEC TURBOGRAFX-16", isDark = true,
    )
    GrafxSkinId.PCE_WHITE -> SkinColors(
        Color(0xFFF2F0E8), Color(0xFFC9C5B9), Color(0xFF94A3B8), Color(0xFF1E222B),
        Color(0xFFE11D48), Color(0xFF2563EB), Color(0xFFF8FAFC), Color(0xFFEF4444),
        HardwareShellForm.PC_ENGINE, translucent = false, metallic = false, title = "NEC PC ENGINE", isDark = false,
    )
    GrafxSkinId.COREGRAFX_BLUE -> SkinColors(
        Color(0xFF2C323E), Color(0xFF161A22), Color(0xFF0EA5E9), Color(0xFF141821),
        Color(0xFF00B4D8), Color(0xFF475569), Color(0xFFE0F2FE), Color(0xFF00E5FF),
        HardwareShellForm.COREGRAFX, translucent = false, metallic = false, title = "COREGRAFX", isDark = true,
    )
    GrafxSkinId.COREGRAFX2_ORANGE -> SkinColors(
        Color(0xFF383B44), Color(0xFF1C1E24), Color(0xFFF97316), Color(0xFF181920),
        Color(0xFFFB923C), Color(0xFF64748B), Color(0xFFFFF7ED), Color(0xFFF97316),
        HardwareShellForm.COREGRAFX, translucent = false, metallic = false, title = "COREGRAFX II", isDark = true,
    )
    GrafxSkinId.TURBODUO_PRO -> SkinColors(
        Color(0xFF1F232C), Color(0xFF0D1016), Color(0xFF0284C7), Color(0xFF10141E),
        Color(0xFF38BDF8), Color(0xFF0F766E), Color(0xFFE0F2FE), Color(0xFF22D3EE),
        HardwareShellForm.TURBODUO, translucent = false, metallic = true, title = "NEC TURBODUO", isDark = true,
    )
    GrafxSkinId.PCE_DUO_RX -> SkinColors(
        Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFF475569), Color(0xFF1A1F2B),
        Color(0xFF10B981), Color(0xFF2563EB), Color(0xFFF8FAFC), Color(0xFF10B981),
        HardwareShellForm.TURBODUO, translucent = false, metallic = true, title = "PC ENGINE DUO-RX", isDark = false,
    )
    GrafxSkinId.SUPERGRAFX_CYBER -> SkinColors(
        Color(0xFF221E33), Color(0xFF100E1B), Color(0xFF7C3AED), Color(0xFF141221),
        Color(0xFFA855F7), Color(0xFF38BDF8), Color(0xFFF3E8FF), Color(0xFFA855F7),
        HardwareShellForm.SUPERGRAFX, translucent = false, metallic = true, title = "NEC SUPERGRAFX", isDark = true,
    )
    GrafxSkinId.TURBOEXPRESS_HANDHELD -> SkinColors(
        Color(0xFF272932), Color(0xFF121318), Color(0xFF4B5563), Color(0xFF14161D),
        Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFFFEF3C7), Color(0xFFEF4444),
        HardwareShellForm.TURBOEXPRESS, translucent = false, metallic = false, title = "NEC TURBOEXPRESS", isDark = true,
    )
    GrafxSkinId.PCE_GT_CARBON -> SkinColors(
        Color(0xFF1E222A), Color(0xFF0B0D12), Color(0xFF64748B), Color(0xFF0F1117),
        Color(0xFFEF4444), Color(0xFF38BDF8), Color(0xFFF1F5F9), Color(0xFFEF4444),
        HardwareShellForm.TURBOEXPRESS, translucent = true, metallic = true, title = "PC ENGINE GT", isDark = true,
    )
    GrafxSkinId.NEC_STORM_AURORA -> SkinColors(
        Color(0xFF0D1528), Color(0xFF050812), Color(0xFF00E5FF), Color(0xFF070B16),
        Color(0xFF00E5FF), Color(0xFFFF5500), Color(0xFFE0F2FE), Color(0xFF00E5FF),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = false, title = "STORM GRAFX AURORA", isDark = true,
    )
    GrafxSkinId.PCFX_TOWER_WHITE -> SkinColors(
        Color(0xFFE8E6DE), Color(0xFFB8B4A8), Color(0xFF4F46E5), Color(0xFF1A1C26),
        Color(0xFF6366F1), Color(0xFFE11D48), Color(0xFFF8FAFC), Color(0xFF22C55E),
        HardwareShellForm.PCFX, translucent = false, metallic = false, title = "NEC PC-FX", isDark = false,
    )
    GrafxSkinId.PCFX_DARK_EDITION -> SkinColors(
        Color(0xFF212333), Color(0xFF0E1019), Color(0xFF6366F1), Color(0xFF11131E),
        Color(0xFF818CF8), Color(0xFFEC4899), Color(0xFFE0E7FF), Color(0xFF38BDF8),
        HardwareShellForm.PCFX, translucent = false, metallic = true, title = "NEC PC-FX GA", isDark = true,
    )
    GrafxSkinId.PC6001_CLASSIC -> SkinColors(
        Color(0xFFD8D0C0), Color(0xFFA49A86), Color(0xFF57534E), Color(0xFF17191C),
        Color(0xFF10B981), Color(0xFF78716C), Color(0xFFECFDF5), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-6001", isDark = false,
    )
    GrafxSkinId.PC6001_MK2 -> SkinColors(
        Color(0xFFC9C4BA), Color(0xFF8C877E), Color(0xFF44403C), Color(0xFF16181D),
        Color(0xFF34D399), Color(0xFFE11D48), Color(0xFFECFDF5), Color(0xFF10B981),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-6001MKII", isDark = false,
    )
    GrafxSkinId.PC6601_SR -> SkinColors(
        Color(0xFF2B2F3A), Color(0xFF14171E), Color(0xFF14B8A6), Color(0xFF11151B),
        Color(0xFF2DD4BF), Color(0xFF64748B), Color(0xFFCCFBF1), Color(0xFF14B8A6),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "NEC MR.PC PC-6601SR", isDark = true,
    )
    GrafxSkinId.PC8001_BEIGE -> SkinColors(
        Color(0xFFDDD5C5), Color(0xFFADA492), Color(0xFF52525B), Color(0xFF18181B),
        Color(0xFFEC4899), Color(0xFF71717A), Color(0xFFFDF2F8), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-8001", isDark = false,
    )
    GrafxSkinId.PC8001_MK2 -> SkinColors(
        Color(0xFFD4CDC0), Color(0xFF9E9689), Color(0xFF3F3F46), Color(0xFF15161B),
        Color(0xFFF472B6), Color(0xFF2563EB), Color(0xFFF8FAFC), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-8001MKII", isDark = false,
    )
    GrafxSkinId.PC8801_MKIISR -> SkinColors(
        Color(0xFF2E2C2A), Color(0xFF171615), Color(0xFFE11D48), Color(0xFF141316),
        Color(0xFFFB7185), Color(0xFF64748B), Color(0xFFFFF1F2), Color(0xFFEF4444),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-8801MKIISR", isDark = true,
    )
    GrafxSkinId.PC8801_MA2 -> SkinColors(
        Color(0xFFDCD8CE), Color(0xFFA7A297), Color(0xFF9F1239), Color(0xFF171519),
        Color(0xFFE11D48), Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-8801MA2", isDark = false,
    )
    GrafxSkinId.PC9801_VM -> SkinColors(
        Color(0xFFDFDDD4), Color(0xFFAAA79C), Color(0xFF475569), Color(0xFF181A20),
        Color(0xFFD97706), Color(0xFF2563EB), Color(0xFFF8FAFC), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-9801VM", isDark = false,
    )
    GrafxSkinId.PC9801_AMBER_CRT -> SkinColors(
        Color(0xFF33291E), Color(0xFF18120B), Color(0xFFF59E0B), Color(0xFF140E07),
        Color(0xFFFBBF24), Color(0xFF92400E), Color(0xFFFEF3C7), Color(0xFFF59E0B),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-9801 AMBER", isDark = true,
    )
    GrafxSkinId.PC9801_GREEN_CRT -> SkinColors(
        Color(0xFF1F2B23), Color(0xFF0D1510), Color(0xFF22C55E), Color(0xFF0A120D),
        Color(0xFF4ADE80), Color(0xFF166534), Color(0xFFDCFCE7), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-9801 GREEN", isDark = true,
    )
    GrafxSkinId.PC9821_RA -> SkinColors(
        Color(0xFFE5E7EB), Color(0xFF9CA3AF), Color(0xFF2563EB), Color(0xFF151924),
        Color(0xFF3B82F6), Color(0xFF1D4ED8), Color(0xFFEFF6FF), Color(0xFF38BDF8),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "NEC PC-9821RA", isDark = false,
    )
    GrafxSkinId.TRINITRON_CRT, GrafxSkinId.NONE -> SkinColors(
        Color(0xFF27292F), Color(0xFF121419), Color(0xFF525866), Color(0xFF0E1015),
        Color(0xFF38BDF8), Color(0xFF94A3B8), Color(0xFFF8FAFC), Color(0xFF22C55E),
        HardwareShellForm.TRINITRON_CRT, translucent = false, metallic = true, title = "MULTI-SYNC TRINITRON", isDark = true,
    )
}

fun computeGameViewportRect(
    containerW: Int,
    containerH: Int,
    @Suppress("UNUSED_PARAMETER") system: ConsoleSystem,
    skinId: GrafxSkinId,
    aspectMode: Int,
    nativeW: Int,
    nativeH: Int,
    customScreen: ScreenRectConfig? = null,
): Rect {
    val rotated = customScreen != null && (customScreen.rotationDeg == 90 || customScreen.rotationDeg == 270)
    val srcW = (if (rotated) nativeH else nativeW).coerceAtLeast(144).toFloat()
    val srcH = (if (rotated) nativeW else nativeH).coerceAtLeast(144).toFloat()
    val srcAspect = srcW / srcH
    val cw = containerW.toFloat().coerceAtLeast(1f)
    val ch = containerH.toFloat().coerceAtLeast(1f)
    val isLandscape = containerW > containerH

    // 1. Free Custom screen geometry
    if (customScreen != null && (customScreen.useCustom || customScreen.screenPreset == 4)) {
        val boxW = cw * customScreen.widthFraction.coerceIn(0.20f, 1.0f)
        val boxH = ch * customScreen.heightFraction.coerceIn(0.20f, 1.0f)
        var targetW: Float
        var targetH: Float
        when (customScreen.aspectMode) {
            2, 3 -> {
                targetW = boxW
                targetH = boxH
            }
            1 -> {
                val intScale = minOf((boxW / srcW).toInt(), (boxH / srcH).toInt()).coerceAtLeast(1)
                targetW = srcW * intScale
                targetH = srcH * intScale
            }
            else -> {
                if (boxW / boxH > srcAspect) {
                    targetH = boxH
                    targetW = targetH * srcAspect
                } else {
                    targetW = boxW
                    targetH = targetW / srcAspect
                }
            }
        }
        val cx = cw * customScreen.centerX.coerceIn(0.05f, 0.95f)
        val cy = ch * customScreen.centerY.coerceIn(0.05f, 0.95f)
        val left = (cx - targetW / 2f).coerceIn(0f, (cw - targetW).coerceAtLeast(0f))
        val top = (cy - targetH / 2f).coerceIn(0f, (ch - targetH).coerceAtLeast(0f))
        return Rect(left, top, left + targetW, top + targetH)
    }

    val rawPreset = customScreen?.screenPreset ?: 1
    val preset = if (skinId == GrafxSkinId.NONE && rawPreset == 0) 1 else rawPreset
    val effAspect = customScreen?.aspectMode ?: aspectMode

    // 2. Fullscreen Edge-to-Edge 100% Stretch
    if (preset == 2 || (skinId == GrafxSkinId.NONE && effAspect == 2)) {
        return Rect(0f, 0f, cw, ch)
    }

    // 3. Max Aspect Fit
    if (preset == 1 || skinId == GrafxSkinId.NONE) {
        var targetW: Float
        var targetH: Float
        if (cw / ch > srcAspect) {
            targetH = ch
            targetW = targetH * srcAspect
        } else {
            targetW = cw
            targetH = targetW / srcAspect
        }
        if (effAspect == 1) {
            val intScale = minOf((targetW / srcW).toInt(), (targetH / srcH).toInt()).coerceAtLeast(1)
            targetW = srcW * intScale
            targetH = srcH * intScale
        }
        val left = (cw - targetW) / 2f
        val top = if (isLandscape || preset == 1) {
            if (isLandscape) (ch - targetH) / 2f else (ch * 0.105f).coerceAtMost((ch - targetH) / 2f)
        } else {
            (ch - targetH) / 2f
        }
        return Rect(left, top, left + targetW, top + targetH)
    }

    // 4. Integer Pixel-Perfect
    if (preset == 3) {
        val intScale = minOf((cw / srcW).toInt(), ((if (isLandscape) ch else ch * 0.62f) / srcH).toInt()).coerceAtLeast(1)
        val targetW = srcW * intScale
        val targetH = srcH * intScale
        val left = (cw - targetW) / 2f
        val top = if (isLandscape) (ch - targetH) / 2f else (ch * 0.115f).coerceAtLeast(24f)
        return Rect(left, top, left + targetW, top + targetH)
    }

    // 5. Default (0): Inside 3D NEC Hardware Shell Bezel
    val availW = cw * (if (isLandscape) 0.58f else 0.78f)
    val availH = ch * (if (isLandscape) 0.74f else 0.37f)
    var targetW: Float
    var targetH: Float
    if (availW / availH > srcAspect) {
        targetH = availH
        targetW = targetH * srcAspect
    } else {
        targetW = availW
        targetH = targetW / srcAspect
    }
    if (effAspect == 1) {
        val intScale = minOf((targetW / srcW).toInt(), (targetH / srcH).toInt()).coerceAtLeast(1)
        targetW = srcW * intScale
        targetH = srcH * intScale
    }
    val left = (cw - targetW) / 2f
    val top = if (isLandscape) (ch - targetH) / 2f else (ch * 0.105f).coerceAtLeast(24f)
    return Rect(left, top, left + targetW, top + targetH)
}

@Composable
fun ConsoleSkinOverlayView(
    skinId: GrafxSkinId,
    screenRect: Rect,
    dimmingPercent: Int = 100,
    modifier: Modifier = Modifier,
) {
    if (skinId == GrafxSkinId.NONE) return
    val palette = remember(skinId) { resolvePalette(skinId) }
    val dimFactor = (dimmingPercent.coerceIn(30, 100) / 100f)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wInt = constraints.maxWidth
        val hInt = constraints.maxHeight
        if (wInt <= 1 || hInt <= 1) return@BoxWithConstraints

        val cachedBitmap = remember(wInt, hInt, skinId, screenRect, dimmingPercent) {
            val imageBitmap = ImageBitmap(wInt, hInt, ImageBitmapConfig.Argb8888)
            val offscreenCanvas = ComposeCanvas(imageBitmap)
            val drawScope = CanvasDrawScope()
            drawScope.draw(
                density = density,
                layoutDirection = layoutDirection,
                canvas = offscreenCanvas,
                size = Size(wInt.toFloat(), hInt.toFloat()),
            ) {
                val w = size.width
                val h = size.height
                val holePath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = screenRect,
                            cornerRadius = CornerRadius(6f, 6f),
                        ),
                    )
                }

                clipPath(holePath, clipOp = ClipOp.Difference) {
                    drawAuthenticNecHardwareChassis(w, h, screenRect, palette, dimFactor)
                }

                // Crisp recessed inner viewport rim & ambient shadow
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.85f),
                    topLeft = Offset(screenRect.left - 2.5f, screenRect.top - 2.5f),
                    size = Size(screenRect.width + 5f, screenRect.height + 5f),
                    cornerRadius = CornerRadius(8f, 8f),
                    style = Stroke(width = 3.5f),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.14f * dimFactor),
                    topLeft = Offset(screenRect.left - 4f, screenRect.top - 4f),
                    size = Size(screenRect.width + 8f, screenRect.height + 8f),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(width = 1.2f),
                )
            }
            imageBitmap.prepareToDraw()
            imageBitmap
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawImage(cachedBitmap)
        }
    }
}

private fun DrawScope.drawAuthenticNecHardwareChassis(
    w: Float,
    h: Float,
    screenRect: Rect,
    p: SkinColors,
    dim: Float,
) {
    val isPreview = w < 420f
    val topCol = p.bodyTop.scaleRgb(dim)
    val botCol = p.bodyBottom.scaleRgb(dim)

    // 1. Molded NEC 3D Chassis Body
    if (p.metallic) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(topCol, topCol.mix(Color.White, 0.20f), botCol),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
            size = Size(w, h),
        )
    } else {
        drawRect(
            brush = Brush.verticalGradient(listOf(topCol, botCol)),
            size = Size(w, h),
        )
    }

    // 3D studio top-left reflection + lower ambient occlusion
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (if (p.metallic) 0.26f else 0.13f) * dim),
                Color.Transparent,
                Color.Black.copy(alpha = 0.24f),
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        ),
        size = Size(w, h),
    )

    if (p.metallic) {
        val bandCount = if (isPreview) 14 else 26
        for (i in 0 until bandCount) {
            val y = (h / bandCount) * i
            val alpha = if (i % 3 == 0) 0.055f else 0.024f
            drawLine(
                color = Color.White.copy(alpha = alpha * dim),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.3f,
            )
        }
    }

    // 2. Translucent HuC6280 / PCB internals (e.g. PC Engine GT Carbon)
    if (p.translucent) {
        drawTranslucentNecPcbInternals(w, h, screenRect, p, dim, isPreview)
    }

    // 3. Outer 3D Bevel Rim (Neon cyan for STORM AURORA, studio rim for classic NEC)
    val edgeInset = (minOf(w, h) * 0.018f).coerceIn(3f, 11f)
    if (p.form == HardwareShellForm.STORM_AURORA) {
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(p.accent.copy(alpha = 0.90f * dim), p.secondaryTrim.copy(alpha = 0.90f * dim))),
            topLeft = Offset(edgeInset, edgeInset),
            size = Size(w - edgeInset * 2f, h - edgeInset * 2f),
            cornerRadius = CornerRadius(20f, 20f),
            style = Stroke(width = if (isPreview) 1.8f else 2.6f),
        )
    } else {
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.30f * dim), Color.Black.copy(alpha = 0.35f)),
            ),
            topLeft = Offset(edgeInset, edgeInset),
            size = Size(w - edgeInset * 2f, h - edgeInset * 2f),
            cornerRadius = CornerRadius(20f, 20f),
            style = Stroke(width = if (isPreview) 1.5f else 2.2f),
        )
    }

    // 4. Recessed Bezel Coordinates around active viewport
    val padX = (screenRect.width * 0.090f).coerceIn(if (isPreview) 8f else 16f, 44f)
    val padTop = (screenRect.height * 0.095f).coerceIn(if (isPreview) 7f else 14f, 34f)
    val padBot = (screenRect.height * 0.145f).coerceIn(if (isPreview) 11f else 22f, 46f)
    val bezelRect = Rect(
        left = (screenRect.left - padX).coerceAtLeast(4f),
        top = (screenRect.top - padTop).coerceAtLeast(4f),
        right = (screenRect.right + padX).coerceAtMost(w - 4f),
        bottom = (screenRect.bottom + padBot).coerceAtMost(h - 4f),
    )

    // 5. Authentic NEC Hardware Chassis Details
    drawNecHardwareAccents(w, h, bezelRect, p, dim, isPreview)

    // 6. Recessed Screen Lens Plate
    val lensRadius = when (p.form) {
        HardwareShellForm.TURBODUO -> 18f
        HardwareShellForm.SUPERGRAFX -> 10f
        HardwareShellForm.TURBOEXPRESS -> 20f
        HardwareShellForm.NEC_DESKTOP_CRT, HardwareShellForm.TRINITRON_CRT -> 12f
        else -> 14f
    }
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.45f),
        topLeft = Offset(bezelRect.left - 2f, bezelRect.top - 1f),
        size = Size(bezelRect.width + 4f, bezelRect.height + 5f),
        cornerRadius = CornerRadius(lensRadius + 2f, lensRadius + 2f),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(p.bezelInner.scaleRgb(dim * 1.15f), p.bezelInner.scaleRgb(dim * 0.85f)),
            startY = bezelRect.top,
            endY = bezelRect.bottom,
        ),
        topLeft = Offset(bezelRect.left, bezelRect.top),
        size = Size(bezelRect.width, bezelRect.height),
        cornerRadius = CornerRadius(lensRadius, lensRadius),
    )

    // Glossy diagonal glass glint across top-left of bezel
    val glintPath = Path().apply {
        moveTo(bezelRect.left + lensRadius, bezelRect.top)
        lineTo(bezelRect.left + bezelRect.width * 0.44f, bezelRect.top)
        lineTo(bezelRect.left + bezelRect.width * 0.15f, bezelRect.bottom)
        lineTo(bezelRect.left, bezelRect.bottom - lensRadius)
        close()
    }
    drawPath(glintPath, color = Color.White.copy(alpha = 0.045f * dim))

    // Bezel rim highlight
    val rimStroke = if (p.form == HardwareShellForm.STORM_AURORA ||
        p.form == HardwareShellForm.NEC_DESKTOP_CRT ||
        p.form == HardwareShellForm.TRINITRON_CRT
    ) {
        if (isPreview) 1.6f else 2.2f
    } else {
        if (isPreview) 1.2f else 1.8f
    }
    if (p.form == HardwareShellForm.STORM_AURORA) {
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(p.accent.copy(alpha = 0.90f * dim), p.secondaryTrim.copy(alpha = 0.90f * dim))),
            topLeft = Offset(bezelRect.left, bezelRect.top),
            size = Size(bezelRect.width, bezelRect.height),
            cornerRadius = CornerRadius(lensRadius, lensRadius),
            style = Stroke(width = rimStroke),
        )
    } else {
        drawRoundRect(
            color = p.bezelOuter.copy(alpha = 0.72f * dim),
            topLeft = Offset(bezelRect.left, bezelRect.top),
            size = Size(bezelRect.width, bezelRect.height),
            cornerRadius = CornerRadius(lensRadius, lensRadius),
            style = Stroke(width = rimStroke),
        )
    }

    // 7. LED Indicators & NEC Model Branding inside Bottom Bezel
    drawNecBezelIndicatorsAndBranding(bezelRect, screenRect, padX, padBot, p, dim, isPreview)
}

private fun DrawScope.drawNecHardwareAccents(
    w: Float,
    h: Float,
    bezelRect: Rect,
    p: SkinColors,
    dim: Float,
    isPreview: Boolean,
) {
    when (p.form) {
        HardwareShellForm.TURBOGRAFX_16 -> drawTurboGrafx16Sculpting(w, h, bezelRect, p, dim, isPreview)
        HardwareShellForm.PC_ENGINE -> drawPcEngineSculpting(w, h, bezelRect, p, dim, isPreview)
        HardwareShellForm.COREGRAFX -> drawCoreGrafxSculpting(w, h, bezelRect, p, dim, isPreview)
        HardwareShellForm.TURBODUO -> drawTurboDuoSculpting(w, h, bezelRect, p, dim, isPreview)
        HardwareShellForm.SUPERGRAFX -> drawSuperGrafxSculpting(w, h, bezelRect, p, dim, isPreview)
        HardwareShellForm.TURBOEXPRESS -> drawTurboExpressSculpting(w, h, bezelRect, p, dim, isPreview)
        HardwareShellForm.PCFX -> drawPcfxSculpting(w, h, bezelRect, p, dim, isPreview)
        HardwareShellForm.NEC_DESKTOP_CRT -> drawNecDesktopCrtSculpting(w, h, bezelRect, p, dim, isPreview)
        HardwareShellForm.TRINITRON_CRT -> drawTrinitronCrtSculpting(w, h, bezelRect, p, dim, isPreview)
        HardwareShellForm.STORM_AURORA -> drawStormAuroraSculpting(w, h, bezelRect, p, dim, isPreview)
    }
}

private fun DrawScope.drawTurboGrafx16Sculpting(
    w: Float,
    h: Float,
    @Suppress("UNUSED_PARAMETER") bezelRect: Rect,
    p: SkinColors,
    dim: Float,
    isPreview: Boolean,
) {
    // Top molded HuCard cooling louvers
    val ribStep = if (isPreview) 6f else 11f
    val louverH = if (isPreview) 7f else 15f
    var x = 14f
    while (x < w - 14f) {
        drawLine(
            color = Color.Black.copy(alpha = 0.45f),
            start = Offset(x, 4f),
            end = Offset(x, 4f + louverH),
            strokeWidth = if (isPreview) 1.3f else 2.4f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.White.copy(alpha = 0.08f * dim),
            start = Offset(x + 1.5f, 4f),
            end = Offset(x + 1.5f, 4f + louverH),
            strokeWidth = 1f,
        )
        x += ribStep
    }
    // Signature TurboGrafx-16 orange trim stripe along lower edge & expansion port seam
    val stripeY = h - (if (isPreview) 5f else 11f)
    drawLine(
        color = p.accent.copy(alpha = 0.90f * dim),
        start = Offset(14f, stripeY),
        end = Offset(w - 14f, stripeY),
        strokeWidth = if (isPreview) 1.5f else 2.8f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawPcEngineSculpting(
    w: Float,
    h: Float,
    @Suppress("UNUSED_PARAMETER") bezelRect: Rect,
    p: SkinColors,
    dim: Float,
    isPreview: Boolean,
) {
    // Recessed top HuCard cartridge slot bar + power slide lock recess
    val slotW = w * 0.34f
    val slotH = if (isPreview) 4f else 8f
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.48f),
        topLeft = Offset((w - slotW) * 0.5f, 3f),
        size = Size(slotW, slotH),
        cornerRadius = CornerRadius(2f, 2f),
    )
    // Crimson signature accent band
    val bandY = if (isPreview) 9f else 18f
    drawLine(
        color = p.accent.copy(alpha = 0.85f * dim),
        start = Offset(12f, bandY),
        end = Offset(12f + (if (isPreview) 24f else 62f), bandY),
        strokeWidth = if (isPreview) 1.3f else 2.6f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = Color.Black.copy(alpha = 0.22f),
        start = Offset(10f, h - (if (isPreview) 6f else 14f)),
        end = Offset(w - 10f, h - (if (isPreview) 6f else 14f)),
        strokeWidth = 1.4f,
    )
}

private fun DrawScope.drawCoreGrafxSculpting(
    w: Float,
    @Suppress("UNUSED_PARAMETER") h: Float,
    @Suppress("UNUSED_PARAMETER") bezelRect: Rect,
    p: SkinColors,
    dim: Float,
    isPreview: Boolean,
) {
    // Recessed HuCard slot + twin angular accent bars
    val slotW = w * 0.34f
    val slotH = if (isPreview) 4f else 8f
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.50f),
        topLeft = Offset((w - slotW) * 0.5f, 3f),
        size = Size(slotW, slotH),
        cornerRadius = CornerRadius(2f, 2f),
    )
    val bandY = if (isPreview) 9f else 17f
    drawLine(
        color = p.accent.copy(alpha = 0.88f * dim),
        start = Offset(12f, bandY),
        end = Offset(12f + (if (isPreview) 28f else 68f), bandY),
        strokeWidth = if (isPreview) 1.4f else 2.6f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = p.secondaryTrim.copy(alpha = 0.72f * dim),
        start = Offset(w - 12f - (if (isPreview) 20f else 48f), bandY),
        end = Offset(w - 12f, bandY),
        strokeWidth = if (isPreview) 1.2f else 2.2f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawTurboDuoSculpting(
    w: Float,
    h: Float,
    @Suppress("UNUSED_PARAMETER") bezelRect: Rect,
    p: SkinColors,
    dim: Float,
    isPreview: Boolean,
) {
    // CD-ROM2 circular top-loading lid silhouette + twin laser trim rings
    val r = if (isPreview) 13f else minOf(w, h) * 0.095f
    val cx = w - r - (if (isPreview) 7f else 16f)
    val cy = h - r - (if (isPreview) 5f else 12f)
    drawCircle(
        color = p.accent.copy(alpha = 0.38f * dim),
        radius = r,
        center = Offset(cx, cy),
        style = Stroke(width = if (isPreview) 1.3f else 2.4f),
    )
    drawCircle(
        color = p.secondaryTrim.copy(alpha = 0.25f * dim),
        radius = r * 0.64f,
        center = Offset(cx, cy),
        style = Stroke(width = if (isPreview) 0.9f else 1.5f),
    )
    drawCircle(
        color = Color.Black.copy(alpha = 0.35f),
        radius = r * 0.16f,
        center = Offset(cx, cy),
    )
}

private fun DrawScope.drawSuperGrafxSculpting(
    w: Float,
    @Suppress("UNUSED_PARAMETER") h: Float,
    @Suppress("UNUSED_PARAMETER") bezelRect: Rect,
    p: SkinColors,
    dim: Float,
    isPreview: Boolean,
) {
    // Twin VDP angular cyber fin vents on both flanks
    val y0 = if (isPreview) 10f else 22f
    val stepY = if (isPreview) 4.5f else 9f
    val finLen = if (isPreview) 10f else 24f
    for (i in 0..2) {
        val y = y0 + i * stepY
        drawLine(
            color = p.accent.copy(alpha = 0.72f * dim),
            start = Offset(4f, y),
            end = Offset(4f + finLen, y - 2.5f),
            strokeWidth = if (isPreview) 1.3f else 2.4f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = p.secondaryTrim.copy(alpha = 0.72f * dim),
            start = Offset(w - 4f, y),
            end = Offset(w - 4f - finLen, y - 2.5f),
            strokeWidth = if (isPreview) 1.3f else 2.4f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawTurboExpressSculpting(
    w: Float,
    h: Float,
    @Suppress("UNUSED_PARAMETER") bezelRect: Rect,
    p: SkinColors,
    dim: Float,
    isPreview: Boolean,
) {
    // Diagonal speaker grille slits at lower-right & TV tuner dial ridge on right edge
    val spX = w - (if (isPreview) 24f else 54f)
    val spY = h - (if (isPreview) 10f else 22f)
    val oxStep = if (isPreview) 3.6f else 7.2f
    for (i in 0..4) {
        val ox = i * oxStep
        drawLine(
            color = Color.Black.copy(alpha = 0.62f),
            start = Offset(spX + ox, spY),
            end = Offset(spX + ox + (if (isPreview) 2.5f else 5.5f), spY + (if (isPreview) 5f else 11f)),
            strokeWidth = if (isPreview) 1.4f else 2.6f,
            cap = StrokeCap.Round,
        )
    }
    // Left ergonomic grip ribs
    val gripY = h * 0.28f
    for (i in 0..3) {
        val y = gripY + i * (if (isPreview) 3.8f else 7.5f)
        drawLine(
            color = p.accent.copy(alpha = 0.40f * dim),
            start = Offset(4f, y),
            end = Offset(4f + (if (isPreview) 6f else 12f), y),
            strokeWidth = if (isPreview) 1.2f else 2.2f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawPcfxSculpting(
    w: Float,
    h: Float,
    @Suppress("UNUSED_PARAMETER") bezelRect: Rect,
    p: SkinColors,
    dim: Float,
    isPreview: Boolean,
) {
    // Tower vertical optical disc slot bar on right edge + left cooling louvers
    val slotW = if (isPreview) 3.2f else 6.5f
    val padRight = if (isPreview) 5f else 12f
    drawRoundRect(
        color = p.accent.copy(alpha = 0.76f * dim),
        topLeft = Offset(w - slotW - padRight, if (isPreview) 12f else 24f),
        size = Size(slotW, (h - (if (isPreview) 24f else 48f)).coerceAtLeast(12f)),
        cornerRadius = CornerRadius(2f, 2f),
    )
    for (i in 0..3) {
        val y = (if (isPreview) 14f else 28f) + i * (if (isPreview) 5f else 10f)
        drawLine(
            color = Color.Black.copy(alpha = 0.36f),
            start = Offset(6f, y),
            end = Offset(6f + (if (isPreview) 8f else 18f), y),
            strokeWidth = if (isPreview) 1.3f else 2.2f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawNecDesktopCrtSculpting(
    w: Float,
    h: Float,
    @Suppress("UNUSED_PARAMETER") bezelRect: Rect,
    p: SkinColors,
    dim: Float,
    isPreview: Boolean,
) {
    // 5.25" / 3.5" Floppy drive bay slit at bottom-right + monitor vent slits along top
    val fddW = if (isPreview) 26f else 64f
    val fddH = if (isPreview) 3.6f else 7f
    val fddX = w - fddW - (if (isPreview) 9f else 20f)
    val fddY = h - fddH - (if (isPreview) 4.5f else 10f)
    drawRoundRect(
        color = Color(0xFF0F1218).copy(alpha = 0.78f),
        topLeft = Offset(fddX, fddY),
        size = Size(fddW, fddH),
        cornerRadius = CornerRadius(1.5f, 1.5f),
    )
    drawRect(
        color = p.accent.copy(alpha = 0.90f * dim),
        topLeft = Offset(fddX + fddW * 0.42f, fddY - 1f),
        size = Size(fddW * 0.16f, fddH + 2f),
    )
    val grilleW = w * 0.44f
    val startX = (w - grilleW) * 0.5f
    var gx = startX
    while (gx < startX + grilleW) {
        drawLine(
            color = Color.Black.copy(alpha = 0.34f),
            start = Offset(gx, 4f),
            end = Offset(gx, if (isPreview) 7f else 11f),
            strokeWidth = if (isPreview) 1.0f else 1.8f,
        )
        gx += if (isPreview) 4.5f else 8.5f
    }
}

private fun DrawScope.drawTrinitronCrtSculpting(
    w: Float,
    h: Float,
    @Suppress("UNUSED_PARAMETER") bezelRect: Rect,
    p: SkinColors,
    dim: Float,
    isPreview: Boolean,
) {
    // Broadcast PVM rack-mount handles / ears on left and right edges
    val earW = if (isPreview) 4.5f else 10f
    val earTop = if (isPreview) 12f else 26f
    val earH = (h - earTop * 2f).coerceAtLeast(14f)
    drawRoundRect(
        color = p.secondaryTrim.copy(alpha = 0.65f * dim),
        topLeft = Offset(4f, earTop),
        size = Size(earW, earH),
        cornerRadius = CornerRadius(2.5f, 2.5f),
    )
    drawRoundRect(
        color = p.secondaryTrim.copy(alpha = 0.65f * dim),
        topLeft = Offset(w - 4f - earW, earTop),
        size = Size(earW, earH),
        cornerRadius = CornerRadius(2.5f, 2.5f),
    )
}

private fun DrawScope.drawStormAuroraSculpting(
    w: Float,
    h: Float,
    @Suppress("UNUSED_PARAMETER") bezelRect: Rect,
    p: SkinColors,
    dim: Float,
    isPreview: Boolean,
) {
    // Turbine neon corner brackets & vertical side plasma bars
    val cl = if (isPreview) 11f else 24f
    val strokeW = if (isPreview) 1.8f else 3.2f
    val c1 = p.accent.copy(alpha = 0.92f * dim)
    val c2 = p.secondaryTrim.copy(alpha = 0.85f * dim)
    drawLine(c1, Offset(5f, 5f), Offset(5f + cl, 5f), strokeW, cap = StrokeCap.Round)
    drawLine(c1, Offset(5f, 5f), Offset(5f, 5f + cl), strokeW, cap = StrokeCap.Round)
    drawLine(c1, Offset(w - 5f - cl, 5f), Offset(w - 5f, 5f), strokeW, cap = StrokeCap.Round)
    drawLine(c1, Offset(w - 5f, 5f), Offset(w - 5f, 5f + cl), strokeW, cap = StrokeCap.Round)
    drawLine(
        brush = Brush.verticalGradient(listOf(Color.Transparent, c1, Color.Transparent)),
        start = Offset(3f, h * 0.14f),
        end = Offset(3f, h * 0.86f),
        strokeWidth = strokeW,
    )
    drawLine(
        brush = Brush.verticalGradient(listOf(Color.Transparent, c2, Color.Transparent)),
        start = Offset(w - 3f, h * 0.14f),
        end = Offset(w - 3f, h * 0.86f),
        strokeWidth = strokeW,
    )
}

private fun DrawScope.drawTranslucentNecPcbInternals(
    w: Float,
    h: Float,
    screenRect: Rect,
    @Suppress("UNUSED_PARAMETER") p: SkinColors,
    dim: Float,
    isPreview: Boolean,
) {
    val traceCol = Color(0xFFEBC65C).copy(alpha = 0.24f * dim)
    val pcbFill = Color(0xFF104E38).copy(alpha = 0.26f * dim)
    val chipFill = Color(0xFF0F1218).copy(alpha = 0.42f * dim)

    val pcbTop = (screenRect.bottom + (if (isPreview) 12f else 26f)).coerceAtMost(h * 0.72f)
    drawRoundRect(
        color = pcbFill,
        topLeft = Offset(8f, 8f),
        size = Size(w - 16f, (h - 16f).coerceAtLeast(10f)),
        cornerRadius = CornerRadius(12f, 12f),
    )

    val step = if (isPreview) 12f else 24f
    var tx = 12f
    while (tx < w - 12f) {
        drawLine(
            color = traceCol,
            start = Offset(tx, 6f),
            end = Offset(tx + 6f, if (isPreview) 14f else 26f),
            strokeWidth = if (isPreview) 0.9f else 1.5f,
        )
        drawCircle(
            color = traceCol,
            radius = if (isPreview) 1.2f else 2.2f,
            center = Offset(tx + 6f, if (isPreview) 14f else 26f),
        )
        tx += step
    }

    val chipSz = if (isPreview) 12f else 26f
    drawRoundRect(
        color = chipFill,
        topLeft = Offset(12f, (pcbTop - chipSz).coerceAtLeast(10f)),
        size = Size(chipSz, chipSz),
        cornerRadius = CornerRadius(3f, 3f),
    )
}

private fun DrawScope.drawNecBezelIndicatorsAndBranding(
    bezelRect: Rect,
    screenRect: Rect,
    padX: Float,
    padBot: Float,
    p: SkinColors,
    dim: Float,
    isPreview: Boolean,
) {
    // Power / CD / FDD Activity LED on left side of bezel
    val ledX = bezelRect.left + (if (isPreview) 5f else padX * 0.45f)
    val ledY = bezelRect.top + bezelRect.height * 0.34f
    val ledCol = p.powerLed.scaleRgb(dim)
    drawCircle(ledCol.copy(alpha = 0.36f), if (isPreview) 4.2f else 9.2f, Offset(ledX, ledY))
    drawCircle(ledCol, if (isPreview) 1.9f else 4.0f, Offset(ledX, ledY))
    drawCircle(Color.White.copy(alpha = 0.65f), if (isPreview) 0.7f else 1.4f, Offset(ledX - 0.8f, ledY - 0.8f))

    if (p.hasDualActivityLed) {
        val busyY = ledY + (if (isPreview) 6f else 13f)
        drawCircle(p.accent.copy(alpha = 0.25f * dim), if (isPreview) 2.5f else 5.2f, Offset(ledX, busyY))
        drawCircle(p.accent.copy(alpha = 0.85f * dim), if (isPreview) 1.4f else 2.7f, Offset(ledX, busyY))
    }

    // Bottom bezel NEC model title
    drawIntoCanvas { canvas ->
        val fontSize = (padBot * 0.42f).coerceIn(if (isPreview) 6.5f else 10.5f, 18f)
        val baseY = screenRect.bottom + padBot * 0.68f
        val paint = Paint().apply {
            isAntiAlias = true
            color = p.brandText.copy(alpha = 0.90f * dim).toArgb()
            textAlign = Paint.Align.CENTER
            textSize = fontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
            letterSpacing = 0.08f
        }
        canvas.nativeCanvas.drawText(p.title, bezelRect.center.x, baseY, paint)
    }
}

private fun Color.scaleRgb(factor: Float): Color {
    val f = factor.coerceIn(0f, 1.5f)
    return Color(
        red = (red * f).coerceIn(0f, 1f),
        green = (green * f).coerceIn(0f, 1f),
        blue = (blue * f).coerceIn(0f, 1f),
        alpha = alpha,
    )
}

private fun Color.mix(other: Color, t: Float): Color {
    val k = t.coerceIn(0f, 1f)
    return Color(
        red = red + (other.red - red) * k,
        green = green + (other.green - green) * k,
        blue = blue + (other.blue - blue) * k,
        alpha = alpha,
    )
}
