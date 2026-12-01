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
    DMG,
    POCKET,
    LIGHT,
    SGB,
    GBC,
    AGB,
    GBA_SP,
    GB_MICRO,
    AURORA,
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
)

private fun resolvePalette(id: GrafxSkinId): SkinColors = when (id) {
    GrafxSkinId.TG16_CHARCOAL -> SkinColors(Color(0xFF2B2D35), Color(0xFF14151B), Color(0xFF3F424E), Color(0xFF1A1C24), Color(0xFFFF6B35), Color(0xFFEA580C), Color(0xFFF8FAFC), Color(0xFFFF4500), HardwareShellForm.SGB, false, false, "TURBOGRAFX-16", true)
    GrafxSkinId.PCE_WHITE -> SkinColors(Color(0xFFF3F4F6), Color(0xFFD1D5DB), Color(0xFF9CA3AF), Color(0xFF374151), Color(0xFFDC2626), Color(0xFFB91C1C), Color(0xFFF9FAFB), Color(0xFFEF4444), HardwareShellForm.POCKET, false, false, "PC ENGINE", false)
    GrafxSkinId.COREGRAFX_BLUE -> SkinColors(Color(0xFF3B4252), Color(0xFF1F2430), Color(0xFF4C566A), Color(0xFF181C24), Color(0xFF00B4D8), Color(0xFF0077B6), Color(0xFFE0F2FE), Color(0xFF38BDF8), HardwareShellForm.SGB, false, false, "COREGRAFX", true)
    GrafxSkinId.COREGRAFX2_ORANGE -> SkinColors(Color(0xFF434C5E), Color(0xFF242933), Color(0xFF525D73), Color(0xFF1C2028), Color(0xFFFB923C), Color(0xFFC2410C), Color(0xFFFFEDD5), Color(0xFFFB923C), HardwareShellForm.SGB, false, false, "COREGRAFX II", true)
    GrafxSkinId.TURBODUO_PRO -> SkinColors(Color(0xFF1E2230), Color(0xFF0D0F17), Color(0xFF334155), Color(0xFF111827), Color(0xFF06B6D4), Color(0xFF3B82F6), Color(0xFFECFEFF), Color(0xFF22C55E), HardwareShellForm.GBC, false, false, "TURBODUO CD-ROM2", true)
    GrafxSkinId.PCE_DUO_RX -> SkinColors(Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFF64748B), Color(0xFF1E293B), Color(0xFF2563EB), Color(0xFF1D4ED8), Color(0xFFF8FAFC), Color(0xFF38BDF8), HardwareShellForm.GBC, false, true, "PC ENGINE DUO-RX", false)
    GrafxSkinId.SUPERGRAFX_CYBER -> SkinColors(Color(0xFF1B1D2C), Color(0xFF0B0C14), Color(0xFF3E3B63), Color(0xFF141226), Color(0xFFA855F7), Color(0xFF22D3EE), Color(0xFFF3E8FF), Color(0xFF00E5FF), HardwareShellForm.AURORA, false, false, "NEC SUPERGRAFX", true)
    GrafxSkinId.TURBOEXPRESS_HANDHELD -> SkinColors(Color(0xFF272932), Color(0xFF121318), Color(0xFF3F4352), Color(0xFF16181F), Color(0xFFFF6B35), Color(0xFF14B8A6), Color(0xFFF1F5F9), Color(0xFF22C55E), HardwareShellForm.AGB, false, false, "TURBOEXPRESS", true)
    GrafxSkinId.PCE_GT_CARBON -> SkinColors(Color(0xFF181A20), Color(0xFF090A0D), Color(0xFF2E323D), Color(0xFF0E1015), Color(0xFF2DD4BF), Color(0xFF0F766E), Color(0xFFCCFBF1), Color(0xFF2DD4BF), HardwareShellForm.AGB, false, true, "PC ENGINE GT", true)
    GrafxSkinId.NEC_STORM_AURORA -> SkinColors(Color(0xFF0E1526), Color(0xFF050810), Color(0xFF00E5FF), Color(0xFF070A12), Color(0xFF8B5CF6), Color(0xFF22C55E), Color(0xFFE0F2FE), Color(0xFF00E5FF), HardwareShellForm.AURORA, false, false, "STORM GRAFX AURORA", true)
    GrafxSkinId.PCFX_TOWER_WHITE -> SkinColors(Color(0xFFF1F5F9), Color(0xFFCBD5E1), Color(0xFF94A3B8), Color(0xFF1E293B), Color(0xFF6366F1), Color(0xFF10B981), Color(0xFFF8FAFC), Color(0xFF6366F1), HardwareShellForm.SGB, false, false, "NEC PC-FX", false)
    GrafxSkinId.PCFX_DARK_EDITION -> SkinColors(Color(0xFF191D2E), Color(0xFF0A0C16), Color(0xFF374151), Color(0xFF111827), Color(0xFF818CF8), Color(0xFF34D399), Color(0xFFE0E7FF), Color(0xFF818CF8), HardwareShellForm.AURORA, false, false, "NEC PC-FX PRO", true)
    GrafxSkinId.PC6001_CLASSIC -> SkinColors(Color(0xFFE2DDD1), Color(0xFFB5AE9C), Color(0xFF6D6557), Color(0xFF3A352D), Color(0xFFD97706), Color(0xFF78350F), Color(0xFFFEF3C7), Color(0xFF22C55E), HardwareShellForm.DMG, false, false, "NEC PC-6001", false)
    GrafxSkinId.PC6001_MK2 -> SkinColors(Color(0xFF4B5563), Color(0xFF1F2937), Color(0xFF6B7280), Color(0xFF111827), Color(0xFFF59E0B), Color(0xFFB45309), Color(0xFFFEF3C7), Color(0xFFF59E0B), HardwareShellForm.DMG, false, false, "NEC PC-6001mkII", true)
    GrafxSkinId.PC6601_SR -> SkinColors(Color(0xFF373B47), Color(0xFF171921), Color(0xFF4B5161), Color(0xFF13151B), Color(0xFFEC4899), Color(0xFF06B6D4), Color(0xFFFDF2F8), Color(0xFFEC4899), HardwareShellForm.SGB, false, false, "NEC PC-6601SR", true)
    GrafxSkinId.PC8001_BEIGE -> SkinColors(Color(0xFFDCD6C8), Color(0xFFAFA896), Color(0xFF645E52), Color(0xFF302C26), Color(0xFF16A34A), Color(0xFF166534), Color(0xFFF0FDF4), Color(0xFF22C55E), HardwareShellForm.DMG, false, false, "NEC PC-8001", false)
    GrafxSkinId.PC8001_MK2 -> SkinColors(Color(0xFF52525B), Color(0xFF27272A), Color(0xFF71717A), Color(0xFF18181B), Color(0xFF4ADE80), Color(0xFF15803D), Color(0xFFDCFCE7), Color(0xFF4ADE80), HardwareShellForm.DMG, false, false, "NEC PC-8001mkII", true)
    GrafxSkinId.PC8801_MKIISR -> SkinColors(Color(0xFFE7E2D5), Color(0xFFB9B2A2), Color(0xFF57534E), Color(0xFF1C1917), Color(0xFF10B981), Color(0xFF047857), Color(0xFFECFDF5), Color(0xFF10B981), HardwareShellForm.SGB, false, false, "NEC PC-8801mkIISR", false)
    GrafxSkinId.PC8801_MA2 -> SkinColors(Color(0xFF2C2D36), Color(0xFF14151A), Color(0xFF444756), Color(0xFF14161D), Color(0xFF34D399), Color(0xFF059669), Color(0xFFD1FAE5), Color(0xFF34D399), HardwareShellForm.SGB, false, false, "NEC PC-8801MA2", true)
    GrafxSkinId.PC9801_VM -> SkinColors(Color(0xFFECE7DA), Color(0xFFC2BBA9), Color(0xFF686359), Color(0xFF292620), Color(0xFF2563EB), Color(0xFF1E40AF), Color(0xFFDBEAFE), Color(0xFF22C55E), HardwareShellForm.POCKET, false, false, "NEC PC-9801VM", false)
    GrafxSkinId.PC9801_AMBER_CRT -> SkinColors(Color(0xFF292524), Color(0xFF141110), Color(0xFF44403C), Color(0xFF1C1917), Color(0xFFF59E0B), Color(0xFFB45309), Color(0xFFFEF3C7), Color(0xFFF59E0B), HardwareShellForm.LIGHT, false, false, "PC-98 AMBER CRT", true)
    GrafxSkinId.PC9801_GREEN_CRT -> SkinColors(Color(0xFF1C241E), Color(0xFF0C120E), Color(0xFF2D3A30), Color(0xFF0F1711), Color(0xFF22C55E), Color(0xFF15803D), Color(0xFFDCFCE7), Color(0xFF22C55E), HardwareShellForm.LIGHT, false, false, "PC-98 GREEN CRT", true)
    GrafxSkinId.PC9821_RA -> SkinColors(Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFF475569), Color(0xFF0F172A), Color(0xFF3B82F6), Color(0xFF1D4ED8), Color(0xFFE0F2FE), Color(0xFF3B82F6), HardwareShellForm.AURORA, false, true, "NEC PC-9821Ra", false)
    GrafxSkinId.TRINITRON_CRT, GrafxSkinId.NONE -> SkinColors(Color(0xFF1F2229), Color(0xFF0D0F13), Color(0xFF333742), Color(0xFF12141A), Color(0xFF00E5FF), Color(0xFF6366F1), Color(0xFFF1F5F9), Color(0xFF22C55E), HardwareShellForm.SGB, false, false, "NEC MULTISYNC CRT", true)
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

    val preset = customScreen?.screenPreset ?: 0
    val effAspect = customScreen?.aspectMode ?: aspectMode

    // 2. Fullscreen Edge-to-Edge 100% Stretch
    if (preset == 2 || (skinId == GrafxSkinId.NONE && effAspect == 2)) {
        return Rect(0f, 0f, cw, ch)
    }

    // 3. Max Aspect Fit (fills full width/height edge-to-edge preserving original ratio!)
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

    // 5. Default (0): Inside 3D Console Shell Bezel
    val availW = cw * (if (isLandscape) 0.58f else 0.78f)
    val availH = ch * (if (isLandscape) 0.74f else 0.41f)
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
    val top = if (isLandscape) (ch - targetH) / 2f else (ch * 0.125f).coerceAtLeast(28f)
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
                        )
                    )
                }

                clipPath(holePath, clipOp = ClipOp.Difference) {
                    drawAuthenticHardwareChassis(w, h, screenRect, skinId, palette, dimFactor)
                }

                // Crisp recessed inner LCD glass rim & inner shadow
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

private fun DrawScope.drawAuthenticHardwareChassis(
    w: Float,
    h: Float,
    screenRect: Rect,
    skinId: GrafxSkinId,
    p: SkinColors,
    dim: Float,
) {
    val isLandscape = w > h
    val topCol = p.bodyTop.scaleRgb(dim)
    val botCol = p.bodyBottom.scaleRgb(dim)

    // 1. Base 3D Molded Shell Surface (curved specular plastic or brushed anodized aluminum)
    drawRect(
        brush = Brush.verticalGradient(listOf(topCol, botCol)),
        size = Size(w, h),
    )
    // Specular 3D studio top-left reflection + deep lower ambient occlusion
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (if (p.metallic) 0.28f else 0.14f) * dim),
                Color.Transparent,
                Color.Black.copy(alpha = 0.24f),
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        ),
        size = Size(w, h),
    )

    // Brushed metallic horizontal micro-sheen for Pocket Silver / Light Gold / GBA SP / GB Micro
    if (p.metallic) {
        val bandCount = 26
        for (i in 0 until bandCount) {
            val y = (h / bandCount) * i
            val alpha = if (i % 3 == 0) 0.055f else 0.025f
            drawLine(
                color = Color.White.copy(alpha = alpha * dim),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.4f,
            )
        }
    }

    // 2. Authentic Translucent Shell Internal Electronics (PCB, CPU, RAM, Traces, Capacitors!)
    if (p.translucent) {
        drawTranslucentPcbInternals(w, h, screenRect, p, dim)
    }

    // 3. Outer 3D Molded Edge Chamfer & Contour Grooves
    val edgeInset = (minOf(w, h) * 0.018f).coerceIn(4f, 12f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.32f * dim), Color.Black.copy(alpha = 0.36f)),
        ),
        topLeft = Offset(edgeInset, edgeInset),
        size = Size(w - edgeInset * 2f, h - edgeInset * 2f),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.4f),
    )

    // 4. Recessed Screen Lens Frame Coordinates
    val padX = (screenRect.width * 0.095f).coerceIn(14f, 44f)
    val padTop = (screenRect.height * 0.11f).coerceIn(14f, 36f)
    val padBot = (screenRect.height * 0.16f).coerceIn(18f, 50f)
    val bezelRect = Rect(
        left = (screenRect.left - padX).coerceAtLeast(6f),
        top = (screenRect.top - padTop).coerceAtLeast(6f),
        right = (screenRect.right + padX).coerceAtMost(w - 6f),
        bottom = (screenRect.bottom + padBot).coerceAtMost(h - 6f),
    )

    // 5. Hardware-Specific Sculpted Body Details BEFORE Lens
    when (p.form) {
        HardwareShellForm.DMG -> drawDmgBodySculpting(w, h, bezelRect, p, dim)
        HardwareShellForm.POCKET, HardwareShellForm.LIGHT -> drawPocketBodySculpting(w, h, bezelRect, p, dim)
        HardwareShellForm.SGB -> drawSuperGameBoyFrame(w, h, bezelRect, p, dim)
        HardwareShellForm.GBC -> drawGbcBodySculpting(w, h, bezelRect, p, dim)
        HardwareShellForm.AGB -> drawAgbBodySculpting(w, h, bezelRect, isLandscape, p, dim)
        HardwareShellForm.GBA_SP -> drawGbaSpBodySculpting(w, h, bezelRect, isLandscape, p, dim)
        HardwareShellForm.GB_MICRO -> drawGbMicroFaceplate(w, h, bezelRect, p, dim)
        HardwareShellForm.AURORA -> drawAuroraPlasmaAccents(w, h, bezelRect, p, dim)
    }

    // 6. Recessed Dark Glass Lens Plate (with realistic diagonal glass reflection)
    val lensRadius = when (p.form) {
        HardwareShellForm.DMG -> 14f
        HardwareShellForm.AGB -> 24f
        HardwareShellForm.GB_MICRO -> 18f
        else -> 16f
    }
    // Outer lens shadow
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.45f),
        topLeft = Offset(bezelRect.left - 2f, bezelRect.top - 1f),
        size = Size(bezelRect.width + 4f, bezelRect.height + 5f),
        cornerRadius = CornerRadius(lensRadius + 2f, lensRadius + 2f),
    )
    // Lens fill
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
    // Glossy diagonal glass glint across lens corner
    val glintPath = Path().apply {
        moveTo(bezelRect.left + lensRadius, bezelRect.top)
        lineTo(bezelRect.left + bezelRect.width * 0.45f, bezelRect.top)
        lineTo(bezelRect.left + bezelRect.width * 0.16f, bezelRect.bottom)
        lineTo(bezelRect.left, bezelRect.bottom - lensRadius)
        close()
    }
    drawPath(glintPath, color = Color.White.copy(alpha = 0.045f * dim))

    // Lens border trim (Mirror chrome on Pocket Silver, Neon gradient on Aurora, Gold on Light/Micro)
    when (p.form) {
        HardwareShellForm.AURORA -> drawRoundRect(
            brush = Brush.horizontalGradient(listOf(p.accent.copy(alpha = 0.9f * dim), p.secondaryTrim.copy(alpha = 0.9f * dim))),
            topLeft = Offset(bezelRect.left, bezelRect.top),
            size = Size(bezelRect.width, bezelRect.height),
            cornerRadius = CornerRadius(lensRadius, lensRadius),
            style = Stroke(width = 3f),
        )
        HardwareShellForm.POCKET -> drawRoundRect(
            brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.7f * dim), Color(0xFF64748B), Color.White.copy(alpha = 0.5f * dim))),
            topLeft = Offset(bezelRect.left, bezelRect.top),
            size = Size(bezelRect.width, bezelRect.height),
            cornerRadius = CornerRadius(lensRadius, lensRadius),
            style = Stroke(width = 2.6f),
        )
        HardwareShellForm.LIGHT -> drawRoundRect(
            color = Color(0xFF2DD4BF).copy(alpha = 0.75f * dim),
            topLeft = Offset(bezelRect.left, bezelRect.top),
            size = Size(bezelRect.width, bezelRect.height),
            cornerRadius = CornerRadius(lensRadius, lensRadius),
            style = Stroke(width = 2.6f),
        )
        else -> drawRoundRect(
            color = p.bezelOuter.copy(alpha = 0.65f * dim),
            topLeft = Offset(bezelRect.left, bezelRect.top),
            size = Size(bezelRect.width, bezelRect.height),
            cornerRadius = CornerRadius(lensRadius, lensRadius),
            style = Stroke(width = 2f),
        )
    }

    // 7. Lens Details: DMG Twin Stripes, GBA SP 4 Rubber Bumpers, Power/Battery LED, Branding
    drawLensAuthenticDetails(bezelRect, screenRect, padX, padTop, padBot, skinId, p, dim)
}

private fun DrawScope.drawTranslucentPcbInternals(
    w: Float,
    h: Float,
    screenRect: Rect,
    p: SkinColors,
    dim: Float,
) {
    val traceCol = Color(0xFFD4AF37).copy(alpha = 0.16f * dim)
    val pcbDark = Color(0xFF0A241A).copy(alpha = 0.22f * dim)
    val chipCol = Color(0xFF090B10).copy(alpha = 0.30f * dim)

    // Internal motherboard silhouette below screen
    val pcbTop = (screenRect.bottom + 24f).coerceAtMost(h * 0.70f)
    drawRoundRect(
        color = pcbDark,
        topLeft = Offset(w * 0.06f, pcbTop),
        size = Size(w * 0.88f, (h - pcbTop - 16f).coerceAtLeast(24f)),
        cornerRadius = CornerRadius(14f, 14f),
    )

    // Main CPU QFP IC package + gold pins
    val chipSize = minOf(w, h) * 0.13f
    val chipX = w * 0.44f
    val chipY = (pcbTop + 26f).coerceAtMost(h - chipSize - 24f)
    if (chipY > screenRect.bottom + 12f) {
        drawRoundRect(chipCol, Offset(chipX, chipY), Size(chipSize, chipSize), CornerRadius(4f, 4f))
        val pinStep = chipSize / 6f
        for (i in 1..5) {
            drawLine(traceCol, Offset(chipX - 5f, chipY + i * pinStep), Offset(chipX, chipY + i * pinStep), 1.4f)
            drawLine(traceCol, Offset(chipX + chipSize, chipY + i * pinStep), Offset(chipX + chipSize + 5f, chipY + i * pinStep), 1.4f)
        }
    }

    // Gold copper bus traces & via pads on left and right edges
    for (i in 0..6) {
        val y = h * (0.12f + i * 0.12f)
        drawLine(traceCol, Offset(w * 0.04f, y), Offset(w * 0.18f, y), 1.8f)
        drawCircle(traceCol, radius = 2.6f, center = Offset(w * 0.18f, y))
        drawLine(traceCol, Offset(w * 0.82f, y), Offset(w * 0.96f, y), 1.8f)
        drawCircle(traceCol, radius = 2.6f, center = Offset(w * 0.82f, y))
    }

    // Cylindrical silver capacitors + screw posts
    val screwCol = Color.White.copy(alpha = 0.24f * dim)
    listOf(
        Offset(w * 0.09f, h * 0.06f),
        Offset(w * 0.91f, h * 0.06f),
        Offset(w * 0.09f, h * 0.93f),
        Offset(w * 0.91f, h * 0.93f),
    ).forEach { c ->
        drawCircle(Color.Black.copy(alpha = 0.22f), radius = 7f, center = c)
        drawCircle(screwCol, radius = 4f, center = c, style = Stroke(1.3f))
    }
}

private fun DrawScope.drawDmgBodySculpting(w: Float, h: Float, bezelRect: Rect, p: SkinColors, dim: Float) {
    // Authentic DMG-01 top horizontal channel & dual vertical side grooves
    val grooveY = (bezelRect.top * 0.45f).coerceIn(8f, 22f)
    drawLine(Color.Black.copy(alpha = 0.24f), Offset(0f, grooveY), Offset(w, grooveY), 2.5f)
    drawLine(Color.White.copy(alpha = 0.22f * dim), Offset(0f, grooveY + 2f), Offset(w, grooveY + 2f), 1.5f)
    drawLine(Color.Black.copy(alpha = 0.22f), Offset(w * 0.12f, 0f), Offset(w * 0.12f, grooveY), 2f)
    drawLine(Color.Black.copy(alpha = 0.22f), Offset(w * 0.88f, 0f), Offset(w * 0.88f, grooveY), 2f)

    // Iconic DMG-01 sculpted diagonal lower-right corner bevel
    val bevelSize = minOf(w, h) * 0.10f
    val cornerPath = Path().apply {
        moveTo(w - bevelSize, h)
        lineTo(w, h - bevelSize)
        lineTo(w, h)
        close()
    }
    drawPath(cornerPath, color = Color.Black.copy(alpha = 0.26f))
    drawLine(Color.White.copy(alpha = 0.22f * dim), Offset(w - bevelSize, h), Offset(w, h - bevelSize), 2f)

    // Iconic 6 deep diagonal DMG speaker vents (bottom-right)
    val spX = w - minOf(w, h) * 0.26f
    val spY = h - minOf(w, h) * 0.12f
    for (i in 0..5) {
        val ox = i * (minOf(w, h) * 0.032f).coerceIn(6f, 14f)
        drawLine(
            color = Color.Black.copy(alpha = 0.52f),
            start = Offset(spX + ox, spY + 18f),
            end = Offset(spX + ox + 11f, spY - 10f),
            strokeWidth = 4.2f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.White.copy(alpha = 0.18f * dim),
            start = Offset(spX + ox + 2f, spY + 18f),
            end = Offset(spX + ox + 13f, spY - 10f),
            strokeWidth = 1.2f,
            cap = StrokeCap.Round,
        )
    }

    // Recessed bottom PHONES jack notch
    val jackW = 44f
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.24f),
        topLeft = Offset(w / 2f - jackW / 2f, h - 10f),
        size = Size(jackW, 10f),
        cornerRadius = CornerRadius(4f, 4f),
    )
}

private fun DrawScope.drawPocketBodySculpting(w: Float, h: Float, bezelRect: Rect, p: SkinColors, dim: Float) {
    // Sleek slim side bevel & circular perforated Pocket speaker dots
    val dotBaseX = w - minOf(w, h) * 0.20f
    val dotBaseY = h - minOf(w, h) * 0.12f
    val step = (minOf(w, h) * 0.025f).coerceIn(5f, 10f)
    for (r in 0..3) {
        for (c in 0..4) {
            if ((r == 0 || r == 3) && (c == 0 || c == 4)) continue
            drawCircle(
                color = Color.Black.copy(alpha = 0.46f),
                radius = 2.2f,
                center = Offset(dotBaseX + c * step, dotBaseY + r * step),
            )
        }
    }
}

private fun DrawScope.drawSuperGameBoyFrame(w: Float, h: Float, bezelRect: Rect, p: SkinColors, dim: Float) {
    // Classic SNES purple architectural side columns & corner medallions
    val railW = (w * 0.045f).coerceIn(10f, 26f)
    drawRect(p.bezelOuter.copy(alpha = 0.32f * dim), Offset(0f, 0f), Size(railW, h))
    drawRect(p.bezelOuter.copy(alpha = 0.32f * dim), Offset(w - railW, 0f), Size(railW, h))
    drawRoundRect(
        color = p.secondaryTrim.copy(alpha = 0.55f * dim),
        topLeft = Offset(bezelRect.left - 8f, bezelRect.top - 8f),
        size = Size(bezelRect.width + 16f, bezelRect.height + 16f),
        cornerRadius = CornerRadius(20f, 20f),
        style = Stroke(width = 4f),
    )
}

private fun DrawScope.drawGbcBodySculpting(w: Float, h: Float, bezelRect: Rect, p: SkinColors, dim: Float) {
    // Top-center glossy dark Infrared (COMM.) port notch!
    val irW = (w * 0.16f).coerceIn(36f, 84f)
    drawRoundRect(
        color = Color(0xFF1A0910).copy(alpha = 0.85f),
        topLeft = Offset(w / 2f - irW / 2f, 0f),
        size = Size(irW, 11f),
        cornerRadius = CornerRadius(4f, 4f),
    )
    // Iconic GBC circular dot-matrix speaker grille (bottom-right)
    val spCenterX = w - minOf(w, h) * 0.15f
    val spCenterY = h - minOf(w, h) * 0.10f
    val step = (minOf(w, h) * 0.024f).coerceIn(4.5f, 9f)
    for (dy in -2..2) {
        for (dx in -2..2) {
            if (dx * dx + dy * dy <= 5) {
                drawCircle(
                    color = Color.Black.copy(alpha = 0.48f),
                    radius = 2.1f,
                    center = Offset(spCenterX + dx * step, spCenterY + dy * step),
                )
            }
        }
    }
}

private fun DrawScope.drawAgbBodySculpting(w: Float, h: Float, bezelRect: Rect, isLandscape: Boolean, p: SkinColors, dim: Float) {
    // Iconic AGB-001 curved side shoulder bumpers & ergonomic wing contour!
    val bumperCol = p.secondaryTrim.scaleRgb(dim)
    val bumperW = (w * 0.045f).coerceIn(10f, 26f)
    val bumperH = (h * (if (isLandscape) 0.46f else 0.18f)).coerceIn(36f, 180f)
    val bumperY = if (isLandscape) (h - bumperH) / 2f else bezelRect.bottom + 14f
    drawRoundRect(bumperCol, Offset(0f, bumperY), Size(bumperW, bumperH), CornerRadius(12f, 12f))
    drawRoundRect(bumperCol, Offset(w - bumperW, bumperY), Size(bumperW, bumperH), CornerRadius(12f, 12f))
    // Subtle sculpted curved wing arc highlight under screen
    drawArc(
        color = Color.White.copy(alpha = 0.16f * dim),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(w * 0.12f, bezelRect.bottom + 8f),
        size = Size(w * 0.76f, 28f),
        style = Stroke(width = 2.2f),
    )
    // Oval GBA speaker dots (right of screen in landscape, bottom-right in portrait)
    val dotX = if (isLandscape) (bezelRect.right + w) * 0.5f - 12f else w - minOf(w, h) * 0.17f
    val dotY = if (isLandscape) h * 0.25f else h - minOf(w, h) * 0.11f
    for (r in 0..2) {
        for (c in 0..3) {
            drawCircle(Color.Black.copy(alpha = 0.45f), 2.1f, Offset(dotX + c * 7f, dotY + r * 7f))
        }
    }
}

private fun DrawScope.drawGbaSpBodySculpting(
    w: Float,
    h: Float,
    bezelRect: Rect,
    isLandscape: Boolean,
    p: SkinColors,
    dim: Float,
) {
    // Photorealistic 3D Cylindrical Dual-Barrel GBA SP Clamshell Hinge!
    val hingeY = (bezelRect.bottom + (if (isLandscape) 6f else 14f)).coerceAtMost(h - 32f)
    val hingeH = (minOf(w, h) * 0.042f).coerceIn(12f, 24f)
    // Hinge shadow groove
    drawRect(Color.Black.copy(alpha = 0.55f), Offset(0f, hingeY - 2f), Size(w, hingeH + 5f))
    // 3D metallic cylindrical shading
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(
                p.bodyTop.scaleRgb(dim * 1.25f),
                Color.White.copy(alpha = 0.38f * dim),
                p.bodyBottom.scaleRgb(dim * 0.70f),
                Color.Black.copy(alpha = 0.55f),
            ),
            startY = hingeY,
            endY = hingeY + hingeH,
        ),
        topLeft = Offset(w * 0.03f, hingeY),
        size = Size(w * 0.94f, hingeH),
        cornerRadius = CornerRadius(hingeH / 2f, hingeH / 2f),
    )
    // Dual hinge barrel split seams (authentic SP 3-segment barrel!)
    listOf(w * 0.20f, w * 0.80f).forEach { seamX ->
        drawLine(Color.Black.copy(alpha = 0.65f), Offset(seamX, hingeY), Offset(seamX, hingeY + hingeH), 2.5f)
        drawLine(Color.White.copy(alpha = 0.25f * dim), Offset(seamX + 2f, hingeY + 2f), Offset(seamX + 2f, hingeY + hingeH - 2f), 1.2f)
    }

    // Authentic 16-Hole Circular Diamond Speaker Array centered right below the hinge!
    if (!isLandscape && h - (hingeY + hingeH) > 90f) {
        val spCx = w / 2f
        val spCy = hingeY + hingeH + 40f
        val step = (minOf(w, h) * 0.022f).coerceIn(5.5f, 10f)
        for (dy in -2..2) {
            for (dx in -2..2) {
                val m = kotlin.math.abs(dx) + kotlin.math.abs(dy)
                if (m <= 2) {
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.62f),
                        radius = if (m == 0) 2.8f else 2.2f,
                        center = Offset(spCx + dx * step, spCy + dy * step),
                    )
                }
            }
        }
        // Small circular brightness button right above the speaker
        drawCircle(
            color = Color.Black.copy(alpha = 0.45f),
            radius = 8f,
            center = Offset(spCx, hingeY + hingeH + 15f),
        )
        drawCircle(
            color = p.bodyTop.scaleRgb(dim),
            radius = 6f,
            center = Offset(spCx, hingeY + hingeH + 15f),
        )
    }
}

private fun DrawScope.drawGbMicroFaceplate(w: Float, h: Float, bezelRect: Rect, p: SkinColors, dim: Float) {
    // Authentic detachable brushed aluminum/gold faceplate inset with glossy chrome ring!
    val fpPad = (minOf(w, h) * 0.04f).coerceIn(10f, 24f)
    val fpRect = Rect(fpPad, fpPad, w - fpPad, h - fpPad)
    val plateTop = Color(0xFF23252C).scaleRgb(dim)
    val plateBot = Color(0xFF101116).scaleRgb(dim)
    drawRoundRect(
        brush = Brush.linearGradient(listOf(plateTop, plateBot), Offset(fpRect.left, fpRect.top), Offset(fpRect.right, fpRect.bottom)),
        topLeft = Offset(fpRect.left, fpRect.top),
        size = Size(fpRect.width, fpRect.height),
        cornerRadius = CornerRadius(28f, 28f),
    )
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.72f * dim), Color.Black.copy(alpha = 0.45f), Color.White.copy(alpha = 0.55f * dim))),
        topLeft = Offset(fpRect.left, fpRect.top),
        size = Size(fpRect.width, fpRect.height),
        cornerRadius = CornerRadius(28f, 28f),
        style = Stroke(width = 3.2f),
    )
}

private fun DrawScope.drawAuroraPlasmaAccents(w: Float, h: Float, bezelRect: Rect, p: SkinColors, dim: Float) {
    // Flagship STORM Aurora neon edge light bars
    drawLine(
        brush = Brush.verticalGradient(listOf(Color.Transparent, p.accent.copy(alpha = 0.8f * dim), Color.Transparent)),
        start = Offset(3f, h * 0.10f),
        end = Offset(3f, h * 0.90f),
        strokeWidth = 3.5f,
    )
    drawLine(
        brush = Brush.verticalGradient(listOf(Color.Transparent, p.secondaryTrim.copy(alpha = 0.8f * dim), Color.Transparent)),
        start = Offset(w - 3f, h * 0.10f),
        end = Offset(w - 3f, h * 0.90f),
        strokeWidth = 3.5f,
    )
}

private fun DrawScope.drawLensAuthenticDetails(
    bezelRect: Rect,
    screenRect: Rect,
    padX: Float,
    padTop: Float,
    padBot: Float,
    skinId: GrafxSkinId,
    p: SkinColors,
    dim: Float,
) {
    // 1. DMG-01 Iconic Magenta + Navy Twin Top Stripes & "NEC MULTISYNC DISPLAY"
    if (p.form == HardwareShellForm.DMG) {
        val stripeY = bezelRect.top + padTop * 0.50f
        drawLine(p.accent.copy(alpha = 0.92f * dim), Offset(bezelRect.left + 12f, stripeY - 2.6f), Offset(bezelRect.right - 12f, stripeY - 2.6f), 2.3f)
        drawLine(p.secondaryTrim.copy(alpha = 0.92f * dim), Offset(bezelRect.left + 12f, stripeY + 2.6f), Offset(bezelRect.right - 12f, stripeY + 2.6f), 2.3f)
        if (bezelRect.width > 180f) {
            drawIntoCanvas { canvas ->
                val bgP = Paint().apply { color = p.bezelInner.scaleRgb(dim).toArgb() }
                val txtP = Paint().apply {
                    isAntiAlias = true
                    color = p.brandText.copy(alpha = 0.90f * dim).toArgb()
                    textAlign = Paint.Align.CENTER
                    textSize = (padTop * 0.34f).coerceIn(7f, 12f)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val label = "NEC MULTISYNC DISPLAY"
                val tw = txtP.measureText(label)
                canvas.nativeCanvas.drawRect(bezelRect.center.x - tw / 2f - 6f, stripeY - 7f, bezelRect.center.x + tw / 2f + 6f, stripeY + 7f, bgP)
                canvas.nativeCanvas.drawText(label, bezelRect.center.x, stripeY + txtP.textSize * 0.35f, txtP)
            }
        }
    }

    // 2. GBA SP 4 Recessed Rubber Screen Bumper Pads in Bezel Corners
    if (p.form == HardwareShellForm.GBA_SP) {
        val bOffX = (padX * 0.45f).coerceIn(6f, 16f)
        val bOffY = (padTop * 0.45f).coerceIn(6f, 14f)
        listOf(
            Offset(bezelRect.left + bOffX, bezelRect.top + bOffY),
            Offset(bezelRect.right - bOffX, bezelRect.top + bOffY),
            Offset(bezelRect.left + bOffX, bezelRect.bottom - bOffY),
            Offset(bezelRect.right - bOffX, bezelRect.bottom - bOffY),
        ).forEach { c ->
            drawCircle(Color.Black.copy(alpha = 0.65f), 4.5f, c)
            drawCircle(Color.White.copy(alpha = 0.14f * dim), 4.5f, c, style = Stroke(1f))
        }
    }

    // 3. Authentic Power / Battery LED (with acoustic waves on DMG/GBC, dual Power+Charge on GBA SP!)
    val ledOnRight = p.form == HardwareShellForm.AGB || p.form == HardwareShellForm.GBA_SP
    val ledCenter = if (ledOnRight) {
        Offset(bezelRect.right - padX * 0.45f, screenRect.top + screenRect.height * 0.24f)
    } else {
        Offset(bezelRect.left + padX * 0.45f, screenRect.top + screenRect.height * 0.34f)
    }
    drawCircle(p.powerLed.copy(alpha = 0.34f), 9.5f, ledCenter)
    drawCircle(p.powerLed, 4.2f, ledCenter)
    drawCircle(Color.White.copy(alpha = 0.65f), 1.4f, Offset(ledCenter.x - 1f, ledCenter.y - 1f))

    if (p.form == HardwareShellForm.GBA_SP) {
        val chargeLed = Offset(ledCenter.x, ledCenter.y + 18f)
        drawCircle(Color(0xFFF59E0B).copy(alpha = 0.25f), 6.5f, chargeLed)
        drawCircle(Color(0xFFF59E0B).copy(alpha = 0.85f * dim), 3.0f, chargeLed)
    }

    // 4. Authentic Bottom Bezel Console Branding (with REAL 5-Color Rainbow "COLOR" on GBC!)
    drawIntoCanvas { canvas ->
        val fontSize = (padBot * 0.42f).coerceIn(10f, 22f)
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
