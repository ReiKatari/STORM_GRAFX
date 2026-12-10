package com.stormgrafx.emulator.ui.emulator.skin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect as AndroidRect
import android.graphics.RectF as AndroidRectF
import android.graphics.Typeface
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.StormGrafxApplication
import com.stormgrafx.emulator.data.BezelRepository
import com.stormgrafx.emulator.data.ImageBezelDef
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.ScreenRectConfig
import kotlin.math.abs
import kotlin.math.roundToInt

enum class GrafxSkinId(
    val key: String,
    val system: ConsoleSystem?,
    @StringRes val labelRes: Int,
) {
    NONE("none", null, R.string.skin_none),
    TG16_CHARCOAL("tg16_charcoal", ConsoleSystem.TG16, R.string.skin_tg16_charcoal),
    PCE_WHITE("pce_white", ConsoleSystem.TG16, R.string.skin_pce_white),
    COREGRAFX_BLUE("coregrafx_blue", ConsoleSystem.TG16, R.string.skin_coregrafx_blue),
    COREGRAFX2_ORANGE("coregrafx2_orange", ConsoleSystem.TG16, R.string.skin_coregrafx2_orange),
    PCE_SHUTTLE_GREY("pce_shuttle_grey", ConsoleSystem.TG16, R.string.skin_pce_shuttle_grey),
    PCE_LT_PORTABLE("pce_lt_portable", ConsoleSystem.TG16, R.string.skin_pce_lt_portable),
    TG16_TURBOEXPRESS("tg16_turboexpress", ConsoleSystem.TG16, R.string.skin_tg16_turboexpress),
    PCE_GT_CARBON("pce_gt_carbon", ConsoleSystem.TG16, R.string.skin_pce_gt_carbon),
    NEC_STORM_AURORA("nec_storm_aurora", ConsoleSystem.TG16, R.string.skin_nec_storm_aurora),
    TG16_STORM_CRIMSON("tg16_storm_crimson", ConsoleSystem.TG16, R.string.skin_tg16_storm_crimson),
    TURBODUO_PRO("turboduo_pro", ConsoleSystem.TGCD, R.string.skin_turboduo_pro),
    PCE_DUO_RX("pce_duo_rx", ConsoleSystem.TGCD, R.string.skin_pce_duo_rx),
    PCE_CDROM2_UNIT("pce_cdrom2_unit", ConsoleSystem.TGCD, R.string.skin_pce_cdrom2_unit),
    PCE_DUO_BLACK("pce_duo_black", ConsoleSystem.TGCD, R.string.skin_pce_duo_black),
    PCE_DUO_R_WHITE("pce_duo_r_white", ConsoleSystem.TGCD, R.string.skin_pce_duo_r_white),
    TURBODUO_GOLD("turboduo_gold", ConsoleSystem.TGCD, R.string.skin_turboduo_gold),
    LASERACTIVE_PAC_N1("laseractive_pac_n1", ConsoleSystem.TGCD, R.string.skin_laseractive_pac_n1),
    PCE_CD_SUPER("pce_cd_super", ConsoleSystem.TGCD, R.string.skin_pce_cd_super),
    TGCD_STORM_AZURE("tgcd_storm_azure", ConsoleSystem.TGCD, R.string.skin_tgcd_storm_azure),
    TGCD_STORM_OBSIDIAN("tgcd_storm_obsidian", ConsoleSystem.TGCD, R.string.skin_tgcd_storm_obsidian),
    SUPERGRAFX_CYBER("supergrafx_cyber", ConsoleSystem.SGFX, R.string.skin_supergrafx_cyber),
    SGFX_TITANIUM("sgfx_titanium", ConsoleSystem.SGFX, R.string.skin_sgfx_titanium),
    SGFX_STEALTH_BLK("sgfx_stealth_blk", ConsoleSystem.SGFX, R.string.skin_sgfx_stealth_blk),
    SGFX_NEON_VIOLET("sgfx_neon_violet", ConsoleSystem.SGFX, R.string.skin_sgfx_neon_violet),
    SGFX_SUPER_CD("sgfx_super_cd", ConsoleSystem.SGFX, R.string.skin_sgfx_super_cd),
    SGFX_DEV_UNIT("sgfx_dev_unit", ConsoleSystem.SGFX, R.string.skin_sgfx_dev_unit),
    SGFX_ARCADIA("sgfx_arcadia", ConsoleSystem.SGFX, R.string.skin_sgfx_arcadia),
    SGFX_BRONZE_PRO("sgfx_bronze_pro", ConsoleSystem.SGFX, R.string.skin_sgfx_bronze_pro),
    SGFX_STORM_PLASMA("sgfx_storm_plasma", ConsoleSystem.SGFX, R.string.skin_sgfx_storm_plasma),
    SGFX_STORM_PRISM("sgfx_storm_prism", ConsoleSystem.SGFX, R.string.skin_sgfx_storm_prism),
    PCFX_TOWER_WHITE("pcfx_tower_white", ConsoleSystem.PCFX, R.string.skin_pcfx_tower_white),
    PCFX_DARK_EDITION("pcfx_dark_edition", ConsoleSystem.PCFX, R.string.skin_pcfx_dark_edition),
    PCFX_GA_BOARD("pcfx_ga_board", ConsoleSystem.PCFX, R.string.skin_pcfx_ga_board),
    PCFX_PEARL_SILVER("pcfx_pearl_silver", ConsoleSystem.PCFX, R.string.skin_pcfx_pearl_silver),
    PCFX_MIDNIGHT_BLUE("pcfx_midnight_blue", ConsoleSystem.PCFX, R.string.skin_pcfx_midnight_blue),
    PCFX_CHAMPAGNE_PRO("pcfx_champagne_pro", ConsoleSystem.PCFX, R.string.skin_pcfx_champagne_pro),
    PCFX_RUBY_LIMITED("pcfx_ruby_limited", ConsoleSystem.PCFX, R.string.skin_pcfx_ruby_limited),
    PCFX_KISEN_CRYSTAL("pcfx_crystal_ice", ConsoleSystem.PCFX, R.string.skin_pcfx_crystal_ice),
    PCFX_STORM_QUANTUM("pcfx_storm_quantum", ConsoleSystem.PCFX, R.string.skin_pcfx_storm_quantum),
    PCFX_STORM_VIOLET("pcfx_storm_violet", ConsoleSystem.PCFX, R.string.skin_pcfx_storm_violet),
    PC6001_CLASSIC("pc6001_classic", ConsoleSystem.PC6001, R.string.skin_pc6001_classic),
    PC6001_MK2("pc6001_mk2", ConsoleSystem.PC6001, R.string.skin_pc6001_mk2),
    PC6001_MK2SR("pc6001_mk2sr", ConsoleSystem.PC6001, R.string.skin_pc6001_mk2sr),
    PC6601_CLASSIC("pc6601_classic", ConsoleSystem.PC6001, R.string.skin_pc6601_classic),
    PC6601_SR("pc6601_sr", ConsoleSystem.PC6001, R.string.skin_pc6601_sr),
    PC6001_GREEN_CRT("pc6001_green_crt", ConsoleSystem.PC6001, R.string.skin_pc6001_green_crt),
    PC6001_AMBER_CRT("pc6001_amber_crt", ConsoleSystem.PC6001, R.string.skin_pc6001_amber_crt),
    PC6001_SMOKE_GRAY("pc6001_smoke_gray", ConsoleSystem.PC6001, R.string.skin_pc6001_smoke_gray),
    PC6001_STORM_EMERALD("pc6001_storm_emerald", ConsoleSystem.PC6001, R.string.skin_pc6001_storm_emerald),
    PC6001_STORM_NEON("pc6001_storm_neon", ConsoleSystem.PC6001, R.string.skin_pc6001_storm_neon),
    PC8001_BEIGE("pc8001_beige", ConsoleSystem.PC8001, R.string.skin_pc8001_beige),
    PC8001_MK2("pc8001_mk2", ConsoleSystem.PC8001, R.string.skin_pc8001_mk2),
    PC8001_MK2SR("pc8001_mk2sr", ConsoleSystem.PC8001, R.string.skin_pc8001_mk2sr),
    PC8001_PRO_GRAY("pc8001_pro_gray", ConsoleSystem.PC8001, R.string.skin_pc8001_pro_gray),
    PC8001_GREEN_CRT("pc8001_green_crt", ConsoleSystem.PC8001, R.string.skin_pc8001_green_crt),
    PC8001_AMBER_CRT("pc8001_amber_crt", ConsoleSystem.PC8001, R.string.skin_pc8001_amber_crt),
    PC8001_MONO_CRT("pc8001_mono_crt", ConsoleSystem.PC8001, R.string.skin_pc8001_mono_crt),
    PC8001_ONYX_DEV("pc8001_onyx_dev", ConsoleSystem.PC8001, R.string.skin_pc8001_onyx_dev),
    PC8001_STORM_MAGENTA("pc8001_storm_magenta", ConsoleSystem.PC8001, R.string.skin_pc8001_storm_magenta),
    PC8001_STORM_COBALT("pc8001_storm_cobalt", ConsoleSystem.PC8001, R.string.skin_pc8001_storm_cobalt),
    PC8801_MKIISR("pc8801_mkiisr", ConsoleSystem.PC8801, R.string.skin_pc8801_mkiisr),
    PC8801_MA2("pc8801_ma2", ConsoleSystem.PC8801, R.string.skin_pc8801_ma2),
    PC8801_FH("pc8801_fh", ConsoleSystem.PC8801, R.string.skin_pc8801_fh),
    PC8801_MH("pc8801_mh", ConsoleSystem.PC8801, R.string.skin_pc8801_mh),
    PC8801_FA("pc8801_fa", ConsoleSystem.PC8801, R.string.skin_pc8801_fa),
    PC8801_VA("pc8801_va", ConsoleSystem.PC8801, R.string.skin_pc8801_va),
    PC8801_MC("pc8801_mc", ConsoleSystem.PC8801, R.string.skin_pc8801_mc),
    PC8801_GREEN_CRT("pc8801_green_crt", ConsoleSystem.PC8801, R.string.skin_pc8801_green_crt),
    PC8801_STORM_RUBY("pc8801_storm_ruby", ConsoleSystem.PC8801, R.string.skin_pc8801_storm_ruby),
    PC8801_STORM_ONYX("pc8801_storm_onyx", ConsoleSystem.PC8801, R.string.skin_pc8801_storm_onyx),
    PC9801_VM("pc9801_vm", ConsoleSystem.PC9801, R.string.skin_pc9801_vm),
    PC9801_AMBER_CRT("pc9801_amber_crt", ConsoleSystem.PC9801, R.string.skin_pc9801_amber_crt),
    PC9801_GREEN_CRT("pc9801_green_crt", ConsoleSystem.PC9801, R.string.skin_pc9801_green_crt),
    PC9801_VX("pc9801_vx", ConsoleSystem.PC9801, R.string.skin_pc9801_vx),
    PC9801_UX("pc9801_ux", ConsoleSystem.PC9801, R.string.skin_pc9801_ux),
    PC9801_RX("pc9801_rx", ConsoleSystem.PC9801, R.string.skin_pc9801_rx),
    PC9801_DX("pc9801_dx", ConsoleSystem.PC9801, R.string.skin_pc9801_dx),
    PC9801_DO_PLUS("pc9801_do_plus", ConsoleSystem.PC9801, R.string.skin_pc9801_do_plus),
    PC9801_STORM_GOLD("pc9801_storm_gold", ConsoleSystem.PC9801, R.string.skin_pc9801_storm_gold),
    PC9801_STORM_CARBON("pc9801_storm_carbon", ConsoleSystem.PC9801, R.string.skin_pc9801_storm_carbon),
    PC9821_RA("pc9821_ra", ConsoleSystem.PC9821, R.string.skin_pc9821_ra),
    PC9821_AP("pc9821_ap", ConsoleSystem.PC9821, R.string.skin_pc9821_ap),
    PC9821_AS("pc9821_as", ConsoleSystem.PC9821, R.string.skin_pc9821_as),
    PC9821_CE("pc9821_ce", ConsoleSystem.PC9821, R.string.skin_pc9821_ce),
    PC9821_NA("pc9821_na", ConsoleSystem.PC9821, R.string.skin_pc9821_na),
    PC9821_V13("pc9821_v13", ConsoleSystem.PC9821, R.string.skin_pc9821_v13),
    PC9821_VALUESTAR("pc9821_valuestar", ConsoleSystem.PC9821, R.string.skin_pc9821_valuestar),
    PC9821_MATTE_BLACK("pc9821_matte_black", ConsoleSystem.PC9821, R.string.skin_pc9821_matte_black),
    PC9821_STORM_ICE("pc9821_storm_ice", ConsoleSystem.PC9821, R.string.skin_pc9821_storm_ice),
    PC9821_STORM_TITAN("pc9821_storm_titan", ConsoleSystem.PC9821, R.string.skin_pc9821_storm_titan),
    TRINITRON_CRT("trinitron_crt", null, R.string.skin_trinitron_crt);

    fun localizedLabel(@Suppress("UNUSED_PARAMETER") context: Context): String =
        StormGrafxApplication.appString(labelRes)

    @Composable
    fun localizedLabel(): String = stringResource(labelRes)

    companion object {
        fun forSystem(system: ConsoleSystem): List<GrafxSkinId> {
            val sysSkins = entries.filter { it.system == system || it.system?.matchesLinkedGroup(system) == true }
            val shared = listOf(TRINITRON_CRT, NEC_STORM_AURORA, NONE).filter { it !in sysSkins }
            return sysSkins + shared
        }

        fun fromKey(key: String?, system: ConsoleSystem): GrafxSkinId {
            if (key.isNullOrBlank() || key.equals(NONE.key, ignoreCase = true)) return NONE
            val found = entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
            if (found != null) return found
            return when (system) {
                ConsoleSystem.TG16, ConsoleSystem.PC_ENGINE, ConsoleSystem.TURBOEXPRESS -> TG16_CHARCOAL
                ConsoleSystem.TGCD, ConsoleSystem.PC_ENGINE_CD -> TURBODUO_PRO
                ConsoleSystem.SGFX -> SUPERGRAFX_CYBER
                ConsoleSystem.PCFX -> PCFX_TOWER_WHITE
                ConsoleSystem.PC6001, ConsoleSystem.PC6601 -> PC6001_CLASSIC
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
    GrafxSkinId.PCE_SHUTTLE_GREY -> SkinColors(
        Color(0xFF3B4252), Color(0xFF1B202B), Color(0xFF64748B), Color(0xFF141822),
        Color(0xFF38BDF8), Color(0xFF94A3B8), Color(0xFFF1F5F9), Color(0xFF22D3EE),
        HardwareShellForm.COREGRAFX, translucent = false, metallic = true, title = "PC ENGINE SHUTTLE", isDark = true,
    )
    GrafxSkinId.PCE_LT_PORTABLE -> SkinColors(
        Color(0xFF2B303B), Color(0xFF12151C), Color(0xFF475569), Color(0xFF0E1118),
        Color(0xFFF43F5E), Color(0xFF94A3B8), Color(0xFFFFF1F2), Color(0xFFFB7185),
        HardwareShellForm.PC_ENGINE, translucent = false, metallic = true, title = "PC ENGINE LT", isDark = true,
    )
    GrafxSkinId.TG16_TURBOEXPRESS -> SkinColors(
        Color(0xFF272932), Color(0xFF121318), Color(0xFF4B5563), Color(0xFF14161D),
        Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFFFEF3C7), Color(0xFFEF4444),
        HardwareShellForm.TURBOGRAFX_16, translucent = false, metallic = false, title = "NEC TURBOEXPRESS", isDark = true,
    )
    GrafxSkinId.PCE_GT_CARBON -> SkinColors(
        Color(0xFF1E222A), Color(0xFF0B0D12), Color(0xFF64748B), Color(0xFF0F1117),
        Color(0xFFEF4444), Color(0xFF38BDF8), Color(0xFFF1F5F9), Color(0xFFEF4444),
        HardwareShellForm.COREGRAFX, translucent = true, metallic = true, title = "PC ENGINE GT", isDark = true,
    )
    GrafxSkinId.NEC_STORM_AURORA -> SkinColors(
        Color(0xFF0D1528), Color(0xFF050812), Color(0xFF00E5FF), Color(0xFF070B16),
        Color(0xFF00E5FF), Color(0xFFFF5500), Color(0xFFE0F2FE), Color(0xFF00E5FF),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = false, title = "STORM GRAFX AURORA", isDark = true,
    )
    GrafxSkinId.TG16_STORM_CRIMSON -> SkinColors(
        Color(0xFF1E0B14), Color(0xFF0A0408), Color(0xFFF43F5E), Color(0xFF12070C),
        Color(0xFFFB7185), Color(0xFFF97316), Color(0xFFFFE4E6), Color(0xFFF43F5E),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, title = "TG-16 STORM CRIMSON", isDark = true,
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
    GrafxSkinId.PCE_CDROM2_UNIT -> SkinColors(
        Color(0xFFEAE6DC), Color(0xFFB6B0A2), Color(0xFF64748B), Color(0xFF181B24),
        Color(0xFFDC2626), Color(0xFF3B82F6), Color(0xFFF8FAFC), Color(0xFFEF4444),
        HardwareShellForm.TURBODUO, translucent = false, metallic = false, title = "CD-ROM2 SYSTEM", isDark = false,
    )
    GrafxSkinId.PCE_DUO_BLACK -> SkinColors(
        Color(0xFF1A1D24), Color(0xFF090B0F), Color(0xFF334155), Color(0xFF0E1118),
        Color(0xFF06B6D4), Color(0xFF6366F1), Color(0xFFECFEFF), Color(0xFF22D3EE),
        HardwareShellForm.TURBODUO, translucent = false, metallic = false, title = "PC ENGINE DUO", isDark = true,
    )
    GrafxSkinId.PCE_DUO_R_WHITE -> SkinColors(
        Color(0xFFF1F5F9), Color(0xFFCBD5E1), Color(0xFF64748B), Color(0xFF1E293B),
        Color(0xFF2563EB), Color(0xFF0EA5E9), Color(0xFFF8FAFC), Color(0xFF38BDF8),
        HardwareShellForm.TURBODUO, translucent = false, metallic = false, title = "PC ENGINE DUO-R", isDark = false,
    )
    GrafxSkinId.TURBODUO_GOLD -> SkinColors(
        Color(0xFF3B3424), Color(0xFF19150E), Color(0xFFD97706), Color(0xFF16120B),
        Color(0xFFFBBF24), Color(0xFF92400E), Color(0xFFFEF3C7), Color(0xFFF59E0B),
        HardwareShellForm.TURBODUO, translucent = false, metallic = true, title = "TURBODUO GOLD", isDark = true,
    )
    GrafxSkinId.LASERACTIVE_PAC_N1 -> SkinColors(
        Color(0xFF1B2028), Color(0xFF0A0D12), Color(0xFF38BDF8), Color(0xFF0E131B),
        Color(0xFF38BDF8), Color(0xFF10B981), Color(0xFFE0F2FE), Color(0xFF0EA5E9),
        HardwareShellForm.TURBODUO, translucent = false, metallic = true, title = "LASERACTIVE PAC-N1", isDark = true,
    )
    GrafxSkinId.PCE_CD_SUPER -> SkinColors(
        Color(0xFFD6D3CD), Color(0xFF9D9890), Color(0xFF1D4ED8), Color(0xFF171922),
        Color(0xFF3B82F6), Color(0xFFF97316), Color(0xFFEFF6FF), Color(0xFF2563EB),
        HardwareShellForm.TURBODUO, translucent = false, metallic = false, title = "SUPER CD-ROM2", isDark = false,
    )
    GrafxSkinId.TGCD_STORM_AZURE -> SkinColors(
        Color(0xFF0B192C), Color(0xFF050B16), Color(0xFF38BDF8), Color(0xFF07101F),
        Color(0xFF00E5FF), Color(0xFF3B82F6), Color(0xFFE0F2FE), Color(0xFF38BDF8),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, title = "TG-CD STORM AZURE", isDark = true,
    )
    GrafxSkinId.TGCD_STORM_OBSIDIAN -> SkinColors(
        Color(0xFF151722), Color(0xFF07080D), Color(0xFFA855F7), Color(0xFF0C0D16),
        Color(0xFFC084FC), Color(0xFF22D3EE), Color(0xFFF3E8FF), Color(0xFFA855F7),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = true, title = "TG-CD STORM OBSIDIAN", isDark = true,
    )
    GrafxSkinId.SUPERGRAFX_CYBER -> SkinColors(
        Color(0xFF221E33), Color(0xFF100E1B), Color(0xFF7C3AED), Color(0xFF141221),
        Color(0xFFA855F7), Color(0xFF38BDF8), Color(0xFFF3E8FF), Color(0xFFA855F7),
        HardwareShellForm.SUPERGRAFX, translucent = false, metallic = true, title = "NEC SUPERGRAFX", isDark = true,
    )
    GrafxSkinId.SGFX_TITANIUM -> SkinColors(
        Color(0xFF3A404D), Color(0xFF1B1F27), Color(0xFF94A3B8), Color(0xFF12151C),
        Color(0xFF38BDF8), Color(0xFF64748B), Color(0xFFF8FAFC), Color(0xFF0EA5E9),
        HardwareShellForm.SUPERGRAFX, translucent = false, metallic = true, title = "SUPERGRAFX TITANIUM", isDark = true,
    )
    GrafxSkinId.SGFX_STEALTH_BLK -> SkinColors(
        Color(0xFF17191F), Color(0xFF08090C), Color(0xFF475569), Color(0xFF0D0F14),
        Color(0xFFEF4444), Color(0xFF334155), Color(0xFFF1F5F9), Color(0xFFEF4444),
        HardwareShellForm.SUPERGRAFX, translucent = false, metallic = false, title = "SUPERGRAFX STEALTH", isDark = true,
    )
    GrafxSkinId.SGFX_NEON_VIOLET -> SkinColors(
        Color(0xFF29183D), Color(0xFF12091E), Color(0xFFC026D3), Color(0xFF150D24),
        Color(0xFFE879F9), Color(0xFF38BDF8), Color(0xFFFAE8FF), Color(0xFFD946EF),
        HardwareShellForm.SUPERGRAFX, translucent = true, metallic = false, title = "SUPERGRAFX VIOLET", isDark = true,
    )
    GrafxSkinId.SGFX_SUPER_CD -> SkinColors(
        Color(0xFF252936), Color(0xFF11131B), Color(0xFF2563EB), Color(0xFF131622),
        Color(0xFF60A5FA), Color(0xFFA855F7), Color(0xFFEFF6FF), Color(0xFF3B82F6),
        HardwareShellForm.SUPERGRAFX, translucent = false, metallic = true, title = "SUPERGRAFX SCD2", isDark = true,
    )
    GrafxSkinId.SGFX_DEV_UNIT -> SkinColors(
        Color(0xFF373B42), Color(0xFF1A1D22), Color(0xFFF59E0B), Color(0xFF14161A),
        Color(0xFFFBBF24), Color(0xFF64748B), Color(0xFFFEF3C7), Color(0xFFF59E0B),
        HardwareShellForm.SUPERGRAFX, translucent = false, metallic = true, title = "SUPERGRAFX DEV", isDark = true,
    )
    GrafxSkinId.SGFX_ARCADIA -> SkinColors(
        Color(0xFF1E293B), Color(0xFF0B111E), Color(0xFF10B981), Color(0xFF0F172A),
        Color(0xFF34D399), Color(0xFF38BDF8), Color(0xFFECFDF5), Color(0xFF10B981),
        HardwareShellForm.SUPERGRAFX, translucent = false, metallic = false, title = "SUPERGRAFX ARCADIA", isDark = true,
    )
    GrafxSkinId.SGFX_BRONZE_PRO -> SkinColors(
        Color(0xFF3B2B23), Color(0xFF1A120E), Color(0xFFEA580C), Color(0xFF16100D),
        Color(0xFFFB923C), Color(0xFF78716C), Color(0xFFFFEDD5), Color(0xFFF97316),
        HardwareShellForm.SUPERGRAFX, translucent = false, metallic = true, title = "SUPERGRAFX BRONZE", isDark = true,
    )
    GrafxSkinId.SGFX_STORM_PLASMA -> SkinColors(
        Color(0xFF170F2E), Color(0xFF080514), Color(0xFFA855F7), Color(0xFF0D091B),
        Color(0xFF22D3EE), Color(0xFFE879F9), Color(0xFFE0F2FE), Color(0xFF22D3EE),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, title = "SGFX STORM PLASMA", isDark = true,
    )
    GrafxSkinId.SGFX_STORM_PRISM -> SkinColors(
        Color(0xFF131C2B), Color(0xFF070B13), Color(0xFFEC4899), Color(0xFF0C111C),
        Color(0xFFF472B6), Color(0xFF38BDF8), Color(0xFFFCE7F3), Color(0xFFEC4899),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = true, title = "SGFX STORM PRISM", isDark = true,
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
    GrafxSkinId.PCFX_GA_BOARD -> SkinColors(
        Color(0xFF1D2A24), Color(0xFF0C1410), Color(0xFF10B981), Color(0xFF101915),
        Color(0xFF34D399), Color(0xFF6366F1), Color(0xFFECFDF5), Color(0xFF10B981),
        HardwareShellForm.PCFX, translucent = false, metallic = true, title = "NEC PC-FXGA", isDark = true,
    )
    GrafxSkinId.PCFX_PEARL_SILVER -> SkinColors(
        Color(0xFFDCE2EC), Color(0xFF98A3B5), Color(0xFF64748B), Color(0xFF1B212E),
        Color(0xFF4F46E5), Color(0xFF0EA5E9), Color(0xFFF8FAFC), Color(0xFF38BDF8),
        HardwareShellForm.PCFX, translucent = false, metallic = true, title = "PC-FX PEARL", isDark = false,
    )
    GrafxSkinId.PCFX_MIDNIGHT_BLUE -> SkinColors(
        Color(0xFF131D38), Color(0xFF070C1B), Color(0xFF3B82F6), Color(0xFF0B1124),
        Color(0xFF60A5FA), Color(0xFFEC4899), Color(0xFFEFF6FF), Color(0xFF38BDF8),
        HardwareShellForm.PCFX, translucent = false, metallic = true, title = "PC-FX MIDNIGHT", isDark = true,
    )
    GrafxSkinId.PCFX_CHAMPAGNE_PRO -> SkinColors(
        Color(0xFFD6CBB8), Color(0xFF9B8F7A), Color(0xFFB45309), Color(0xFF1D1912),
        Color(0xFFF59E0B), Color(0xFF4F46E5), Color(0xFFFEF3C7), Color(0xFFF59E0B),
        HardwareShellForm.PCFX, translucent = false, metallic = true, title = "PC-FX CHAMPAGNE", isDark = false,
    )
    GrafxSkinId.PCFX_RUBY_LIMITED -> SkinColors(
        Color(0xFF321521), Color(0xFF16080E), Color(0xFFE11D48), Color(0xFF1A0B12),
        Color(0xFFFB7185), Color(0xFF818CF8), Color(0xFFFFE4E6), Color(0xFFF43F5E),
        HardwareShellForm.PCFX, translucent = false, metallic = false, title = "PC-FX RUBY", isDark = true,
    )
    GrafxSkinId.PCFX_KISEN_CRYSTAL -> SkinColors(
        Color(0xFF1D2C3A), Color(0xFF0C141D), Color(0xFF22D3EE), Color(0xFF101B26),
        Color(0xFF67E8F9), Color(0xFF818CF8), Color(0xFFECFEFF), Color(0xFF22D3EE),
        HardwareShellForm.PCFX, translucent = true, metallic = true, title = "PC-FX CRYSTAL", isDark = true,
    )
    GrafxSkinId.PCFX_STORM_QUANTUM -> SkinColors(
        Color(0xFF11162B), Color(0xFF050712), Color(0xFF6366F1), Color(0xFF090D1A),
        Color(0xFF00E5FF), Color(0xFFEC4899), Color(0xFFE0E7FF), Color(0xFF00E5FF),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, title = "PC-FX STORM QUANTUM", isDark = true,
    )
    GrafxSkinId.PCFX_STORM_VIOLET -> SkinColors(
        Color(0xFF1E1433), Color(0xFF090612), Color(0xFF8B5CF6), Color(0xFF0F0A1C),
        Color(0xFFA78BFA), Color(0xFF38BDF8), Color(0xFFEDE9FE), Color(0xFF8B5CF6),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = true, title = "PC-FX STORM VIOLET", isDark = true,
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
    GrafxSkinId.PC6001_MK2SR -> SkinColors(
        Color(0xFF2B2D35), Color(0xFF14151B), Color(0xFF10B981), Color(0xFF12151B),
        Color(0xFF34D399), Color(0xFFF59E0B), Color(0xFFECFDF5), Color(0xFF10B981),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "NEC PC-6001MKIISR", isDark = true,
    )
    GrafxSkinId.PC6601_CLASSIC -> SkinColors(
        Color(0xFFE4DFD3), Color(0xFFB0A99A), Color(0xFF0D9488), Color(0xFF161B1D),
        Color(0xFF14B8A6), Color(0xFF64748B), Color(0xFFF0FDFA), Color(0xFF14B8A6),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-6601", isDark = false,
    )
    GrafxSkinId.PC6601_SR -> SkinColors(
        Color(0xFF2B2F3A), Color(0xFF14171E), Color(0xFF14B8A6), Color(0xFF11151B),
        Color(0xFF2DD4BF), Color(0xFF64748B), Color(0xFFCCFBF1), Color(0xFF14B8A6),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "NEC MR.PC PC-6601SR", isDark = true,
    )
    GrafxSkinId.PC6001_GREEN_CRT -> SkinColors(
        Color(0xFF1B2A21), Color(0xFF0C140F), Color(0xFF22C55E), Color(0xFF0A110D),
        Color(0xFF4ADE80), Color(0xFF166534), Color(0xFFDCFCE7), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "PC-6001 GREEN CRT", isDark = true,
    )
    GrafxSkinId.PC6001_AMBER_CRT -> SkinColors(
        Color(0xFF32271D), Color(0xFF17110B), Color(0xFFF59E0B), Color(0xFF130D07),
        Color(0xFFFBBF24), Color(0xFF92400E), Color(0xFFFEF3C7), Color(0xFFF59E0B),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "PC-6001 AMBER CRT", isDark = true,
    )
    GrafxSkinId.PC6001_SMOKE_GRAY -> SkinColors(
        Color(0xFF474B54), Color(0xFF22252B), Color(0xFF64748B), Color(0xFF14161A),
        Color(0xFF38BDF8), Color(0xFF94A3B8), Color(0xFFF1F5F9), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = true, metallic = false, title = "PC-6001 SMOKE", isDark = true,
    )
    GrafxSkinId.PC6001_STORM_EMERALD -> SkinColors(
        Color(0xFF0A2018), Color(0xFF040E0A), Color(0xFF10B981), Color(0xFF06140E),
        Color(0xFF34D399), Color(0xFF00E5FF), Color(0xFFECFDF5), Color(0xFF10B981),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, title = "PC-6001 STORM EMERALD", isDark = true,
    )
    GrafxSkinId.PC6001_STORM_NEON -> SkinColors(
        Color(0xFF0E1729), Color(0xFF050912), Color(0xFF2DD4BF), Color(0xFF080E1A),
        Color(0xFF5EEAD4), Color(0xFFF43F5E), Color(0xFFCCFBF1), Color(0xFF2DD4BF),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = true, title = "PC-6001 STORM NEON", isDark = true,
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
    GrafxSkinId.PC8001_MK2SR -> SkinColors(
        Color(0xFF2E2B33), Color(0xFF16141A), Color(0xFFEC4899), Color(0xFF131118),
        Color(0xFFF472B6), Color(0xFF38BDF8), Color(0xFFFDF2F8), Color(0xFFEC4899),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "NEC PC-8001MKIISR", isDark = true,
    )
    GrafxSkinId.PC8001_PRO_GRAY -> SkinColors(
        Color(0xFF525661), Color(0xFF282B33), Color(0xFF94A3B8), Color(0xFF15171D),
        Color(0xFFF43F5E), Color(0xFF64748B), Color(0xFFF8FAFC), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "NEC PC-8001 PRO", isDark = true,
    )
    GrafxSkinId.PC8001_GREEN_CRT -> SkinColors(
        Color(0xFF1D2B22), Color(0xFF0C1510), Color(0xFF22C55E), Color(0xFF09120D),
        Color(0xFF4ADE80), Color(0xFF166534), Color(0xFFDCFCE7), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "PC-8001 GREEN CRT", isDark = true,
    )
    GrafxSkinId.PC8001_AMBER_CRT -> SkinColors(
        Color(0xFF33281D), Color(0xFF18120B), Color(0xFFF59E0B), Color(0xFF140E07),
        Color(0xFFFBBF24), Color(0xFF92400E), Color(0xFFFEF3C7), Color(0xFFF59E0B),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "PC-8001 AMBER CRT", isDark = true,
    )
    GrafxSkinId.PC8001_MONO_CRT -> SkinColors(
        Color(0xFF272A30), Color(0xFF111318), Color(0xFF94A3B8), Color(0xFF0E1014),
        Color(0xFFE2E8F0), Color(0xFF64748B), Color(0xFFF8FAFC), Color(0xFF38BDF8),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "PC-8001 MONO CRT", isDark = true,
    )
    GrafxSkinId.PC8001_ONYX_DEV -> SkinColors(
        Color(0xFF1B1C22), Color(0xFF090A0D), Color(0xFFDB2777), Color(0xFF0F1015),
        Color(0xFFF472B6), Color(0xFF475569), Color(0xFFFCE7F3), Color(0xFFEC4899),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "PC-8001 ONYX", isDark = true,
    )
    GrafxSkinId.PC8001_STORM_MAGENTA -> SkinColors(
        Color(0xFF230E24), Color(0xFF0C040D), Color(0xFFEC4899), Color(0xFF130714),
        Color(0xFFF472B6), Color(0xFF00E5FF), Color(0xFFFDF2F8), Color(0xFFEC4899),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, title = "PC-8001 STORM MAGENTA", isDark = true,
    )
    GrafxSkinId.PC8001_STORM_COBALT -> SkinColors(
        Color(0xFF0E1832), Color(0xFF050814), Color(0xFF3B82F6), Color(0xFF080E1F),
        Color(0xFF60A5FA), Color(0xFFF472B6), Color(0xFFEFF6FF), Color(0xFF3B82F6),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = true, title = "PC-8001 STORM COBALT", isDark = true,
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
    GrafxSkinId.PC8801_FH -> SkinColors(
        Color(0xFFE3DFD6), Color(0xFFABA69B), Color(0xFFBE123C), Color(0xFF18151B),
        Color(0xFFF43F5E), Color(0xFF475569), Color(0xFFF8FAFC), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-8801FH", isDark = false,
    )
    GrafxSkinId.PC8801_MH -> SkinColors(
        Color(0xFF24262E), Color(0xFF101116), Color(0xFFF43F5E), Color(0xFF121318),
        Color(0xFFFB7185), Color(0xFF94A3B8), Color(0xFFFFF1F2), Color(0xFFEF4444),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "NEC PC-8801MH", isDark = true,
    )
    GrafxSkinId.PC8801_FA -> SkinColors(
        Color(0xFFD6D1C6), Color(0xFF9D978B), Color(0xFF2563EB), Color(0xFF151822),
        Color(0xFF3B82F6), Color(0xFFE11D48), Color(0xFFEFF6FF), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-8801FA", isDark = false,
    )
    GrafxSkinId.PC8801_VA -> SkinColors(
        Color(0xFF2C2F3A), Color(0xFF13151B), Color(0xFFF97316), Color(0xFF14161D),
        Color(0xFFFB923C), Color(0xFFE11D48), Color(0xFFFFF7ED), Color(0xFFF97316),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "NEC PC-88VA", isDark = true,
    )
    GrafxSkinId.PC8801_MC -> SkinColors(
        Color(0xFFCBD5E1), Color(0xFF8592A6), Color(0xFFE11D48), Color(0xFF171B24),
        Color(0xFFFB7185), Color(0xFF0EA5E9), Color(0xFFF8FAFC), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "NEC PC-8801MC", isDark = false,
    )
    GrafxSkinId.PC8801_GREEN_CRT -> SkinColors(
        Color(0xFF1E2B22), Color(0xFF0D1510), Color(0xFF22C55E), Color(0xFF0A120D),
        Color(0xFF4ADE80), Color(0xFF166534), Color(0xFFDCFCE7), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "PC-88 GREEN CRT", isDark = true,
    )
    GrafxSkinId.PC8801_STORM_RUBY -> SkinColors(
        Color(0xFF240B14), Color(0xFF0D0307), Color(0xFFE11D48), Color(0xFF14060B),
        Color(0xFFFB7185), Color(0xFF00E5FF), Color(0xFFFFE4E6), Color(0xFFE11D48),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, title = "PC-88 STORM RUBY", isDark = true,
    )
    GrafxSkinId.PC8801_STORM_ONYX -> SkinColors(
        Color(0xFF161820), Color(0xFF07080C), Color(0xFFF97316), Color(0xFF0B0C12),
        Color(0xFFFB923C), Color(0xFF38BDF8), Color(0xFFFFF7ED), Color(0xFFF97316),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = true, title = "PC-88 STORM ONYX", isDark = true,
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
    GrafxSkinId.PC9801_VX -> SkinColors(
        Color(0xFFE6E3D8), Color(0xFFB2AEA0), Color(0xFF334155), Color(0xFF171A22),
        Color(0xFFEA580C), Color(0xFF0284C7), Color(0xFFF8FAFC), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-9801VX", isDark = false,
    )
    GrafxSkinId.PC9801_UX -> SkinColors(
        Color(0xFFD8D5CB), Color(0xFF9F9B8E), Color(0xFF1E40AF), Color(0xFF151822),
        Color(0xFF3B82F6), Color(0xFFF59E0B), Color(0xFFEFF6FF), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-9801UX", isDark = false,
    )
    GrafxSkinId.PC9801_RX -> SkinColors(
        Color(0xFF32353E), Color(0xFF171920), Color(0xFFD97706), Color(0xFF12141A),
        Color(0xFFFBBF24), Color(0xFF64748B), Color(0xFFFEF3C7), Color(0xFFF59E0B),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "NEC PC-9801RX", isDark = true,
    )
    GrafxSkinId.PC9801_DX -> SkinColors(
        Color(0xFF272A34), Color(0xFF11131A), Color(0xFF0EA5E9), Color(0xFF10131C),
        Color(0xFF38BDF8), Color(0xFFF59E0B), Color(0xFFE0F2FE), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "NEC PC-9801DX", isDark = true,
    )
    GrafxSkinId.PC9801_DO_PLUS -> SkinColors(
        Color(0xFFDDD9CE), Color(0xFFA19C8F), Color(0xFFB45309), Color(0xFF191612),
        Color(0xFFF59E0B), Color(0xFFE11D48), Color(0xFFFFFBEB), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-98DO+", isDark = false,
    )
    GrafxSkinId.PC9801_STORM_GOLD -> SkinColors(
        Color(0xFF261E0D), Color(0xFF0E0A04), Color(0xFFF59E0B), Color(0xFF140F06),
        Color(0xFFFBBF24), Color(0xFF38BDF8), Color(0xFFFEF3C7), Color(0xFFF59E0B),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, title = "PC-98 STORM GOLD", isDark = true,
    )
    GrafxSkinId.PC9801_STORM_CARBON -> SkinColors(
        Color(0xFF181B22), Color(0xFF08090D), Color(0xFFFBBF24), Color(0xFF0D0F14),
        Color(0xFFF59E0B), Color(0xFF10B981), Color(0xFFFEF3C7), Color(0xFF22C55E),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = true, title = "PC-98 STORM CARBON", isDark = true,
    )
    GrafxSkinId.PC9821_RA -> SkinColors(
        Color(0xFFE5E7EB), Color(0xFF9CA3AF), Color(0xFF2563EB), Color(0xFF151924),
        Color(0xFF3B82F6), Color(0xFF1D4ED8), Color(0xFFEFF6FF), Color(0xFF38BDF8),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "NEC PC-9821RA", isDark = false,
    )
    GrafxSkinId.PC9821_AP -> SkinColors(
        Color(0xFFE2E0D8), Color(0xFFAEAAA0), Color(0xFF1D4ED8), Color(0xFF151924),
        Color(0xFF60A5FA), Color(0xFFF59E0B), Color(0xFFEFF6FF), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-9821AP", isDark = false,
    )
    GrafxSkinId.PC9821_AS -> SkinColors(
        Color(0xFFD6D9E0), Color(0xFF949BA8), Color(0xFF0284C7), Color(0xFF141923),
        Color(0xFF38BDF8), Color(0xFF475569), Color(0xFFE0F2FE), Color(0xFF38BDF8),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "NEC PC-9821AS", isDark = false,
    )
    GrafxSkinId.PC9821_CE -> SkinColors(
        Color(0xFF282D3A), Color(0xFF11141C), Color(0xFF0EA5E9), Color(0xFF121722),
        Color(0xFF38BDF8), Color(0xFFEC4899), Color(0xFFE0F2FE), Color(0xFF22D3EE),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "PC-9821 CANBE", isDark = true,
    )
    GrafxSkinId.PC9821_NA -> SkinColors(
        Color(0xFF303440), Color(0xFF151820), Color(0xFF6366F1), Color(0xFF11131B),
        Color(0xFF818CF8), Color(0xFF38BDF8), Color(0xFFE0E7FF), Color(0xFF38BDF8),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "PC-9821NA NOTE", isDark = true,
    )
    GrafxSkinId.PC9821_V13 -> SkinColors(
        Color(0xFFEAECEF), Color(0xFFB0B6C2), Color(0xFF3B82F6), Color(0xFF181D29),
        Color(0xFF2563EB), Color(0xFF10B981), Color(0xFFEFF6FF), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "NEC PC-9821V13", isDark = false,
    )
    GrafxSkinId.PC9821_VALUESTAR -> SkinColors(
        Color(0xFFDDE2EB), Color(0xFF9AA5B8), Color(0xFF0F766E), Color(0xFF141D22),
        Color(0xFF14B8A6), Color(0xFF2563EB), Color(0xFFF0FDFA), Color(0xFF14B8A6),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, title = "PC-9821 VALUESTAR", isDark = false,
    )
    GrafxSkinId.PC9821_MATTE_BLACK -> SkinColors(
        Color(0xFF1C1F26), Color(0xFF0A0C10), Color(0xFF3B82F6), Color(0xFF0F1218),
        Color(0xFF60A5FA), Color(0xFF64748B), Color(0xFFEFF6FF), Color(0xFF38BDF8),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, title = "PC-9821 BLACK", isDark = true,
    )
    GrafxSkinId.PC9821_STORM_ICE -> SkinColors(
        Color(0xFF0E2034), Color(0xFF050B16), Color(0xFF38BDF8), Color(0xFF081220),
        Color(0xFF67E8F9), Color(0xFF3B82F6), Color(0xFFECFEFF), Color(0xFF22D3EE),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, title = "PC-9821 STORM ICE", isDark = true,
    )
    GrafxSkinId.PC9821_STORM_TITAN -> SkinColors(
        Color(0xFF1B2230), Color(0xFF090C14), Color(0xFF60A5FA), Color(0xFF0D121C),
        Color(0xFF38BDF8), Color(0xFFF59E0B), Color(0xFFE0F2FE), Color(0xFF38BDF8),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = true, title = "PC-9821 STORM TITAN", isDark = true,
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
    system: ConsoleSystem,
    skinId: GrafxSkinId,
    aspectMode: Int,
    nativeW: Int,
    nativeH: Int,
    customScreen: ScreenRectConfig? = null,
    skinKey: String? = null,
    statusTopSafePx: Float = 0f,
    safeLeftPx: Float = 0f,
    safeRightPx: Float = 0f,
    safeBottomPx: Float = 0f,
    reserveLandscapeSideRails: Boolean = true,
    reserveTopHotkeyBar: Boolean = true,
): Rect {
    val rotated = customScreen != null && (customScreen.rotationDeg == 90 || customScreen.rotationDeg == 270)
    val srcW = (if (rotated) nativeH else nativeW).coerceAtLeast(144).toFloat()
    val srcH = (if (rotated) nativeW else nativeH).coerceAtLeast(144).toFloat()
    val isNecPcCrt = system == ConsoleSystem.PC8001 ||
        system == ConsoleSystem.PC8801 ||
        system == ConsoleSystem.PC9801 ||
        system == ConsoleSystem.PC9821
    val srcAspect = if (isNecPcCrt) {
        if (rotated) 3f / 4f else 4f / 3f
    } else {
        srcW / srcH
    }
    val cw = containerW.toFloat().coerceAtLeast(1f)
    val ch = containerH.toFloat().coerceAtLeast(1f)
    val isLandscape = containerW >= containerH

    val landAvailLeft = if (isLandscape && reserveLandscapeSideRails) maxOf(safeLeftPx, cw * 0.195f) else safeLeftPx
    val landAvailRight = (cw - (if (isLandscape && reserveLandscapeSideRails) maxOf(safeRightPx, cw * 0.195f) else safeRightPx))
        .coerceAtLeast(landAvailLeft + 64f)
    val landAvailTop = if (isLandscape && reserveTopHotkeyBar) maxOf(statusTopSafePx, ch * 0.138f) else statusTopSafePx
    val landAvailBot = (ch - maxOf(safeBottomPx, ch * 0.015f)).coerceAtLeast(landAvailTop + 64f)
    val landAvailW = (landAvailRight - landAvailLeft).coerceAtLeast(64f)
    val landAvailH = (landAvailBot - landAvailTop).coerceAtLeast(64f)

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
    val isArtisticBezel = BezelRepository.isImageBezelKey(skinKey)
    val bezelDef = if (isArtisticBezel) BezelRepository.findByKey(skinKey) else null
    val preset = if (!isArtisticBezel && skinId == GrafxSkinId.NONE && rawPreset == 0) 1 else rawPreset
    val effAspect = customScreen?.aspectMode ?: aspectMode

    // 2. Fullscreen Edge-to-Edge 100% Stretch
    if (preset == 2 || (!isArtisticBezel && skinId == GrafxSkinId.NONE && effAspect == 2)) {
        return Rect(0f, 0f, cw, ch)
    }

    // 2b. Artistic Image Bezel Viewport Alignment (Authentic 4:3 CRT DAR strictly inside center safe region)
    if (bezelDef != null) {
        val bezelAspect = if (rotated) 3f / 4f else 4f / 3f
        if (isLandscape) {
            val cutHFrac = ((bezelDef.cutBottom - bezelDef.cutTop).toFloat() /
                bezelDef.canvasH.coerceAtLeast(1).toFloat()).coerceIn(0.40f, 1.0f)
            var targetH = landAvailH * cutHFrac
            var targetW = targetH * bezelAspect
            if (targetW > landAvailW * 0.96f) {
                targetW = landAvailW * 0.96f
                targetH = targetW / bezelAspect
            }
            val left = landAvailLeft + (landAvailW - targetW) / 2f
            val top = landAvailTop + (landAvailH - targetH) / 2f
            return Rect(left, top, left + targetW, top + targetH)
        } else {
            var targetW = (cw - safeLeftPx - safeRightPx) * 0.96f
            var targetH = targetW / bezelAspect
            val top = maxOf(statusTopSafePx, ch * 0.095f)
            val maxAllowedBottom = ch * 0.495f
            if (top + targetH > maxAllowedBottom && ch > cw * 1.15f) {
                val availH = (maxAllowedBottom - top).coerceAtLeast(ch * 0.28f)
                if (availH < targetH) {
                    targetH = availH
                    targetW = targetH * bezelAspect
                }
            }
            val left = safeLeftPx + ((cw - safeLeftPx - safeRightPx) - targetW) / 2f
            return Rect(left, top, left + targetW, top + targetH)
        }
    }

    // 3. Max Aspect Fit (strictly inside landscape center region or portrait top zone)
    if (preset == 1 || skinId == GrafxSkinId.NONE) {
        if (isLandscape) {
            var targetW: Float
            var targetH: Float
            if (landAvailW / landAvailH > srcAspect) {
                targetH = landAvailH
                targetW = targetH * srcAspect
            } else {
                targetW = landAvailW
                targetH = targetW / srcAspect
            }
            if (effAspect == 1) {
                val intScale = minOf((targetW / srcW).toInt(), (targetH / srcH).toInt()).coerceAtLeast(1)
                targetW = srcW * intScale
                targetH = srcH * intScale
            }
            val left = landAvailLeft + (landAvailW - targetW) / 2f
            val top = landAvailTop + (landAvailH - targetH) / 2f
            return Rect(left, top, left + targetW, top + targetH)
        } else {
            val portW = (cw - safeLeftPx - safeRightPx).coerceAtLeast(64f)
            val top = maxOf(statusTopSafePx, if (reserveTopHotkeyBar) ch * 0.098f else statusTopSafePx)
            val maxBot = (ch * 0.495f).coerceAtLeast(top + 64f)
            val portH = (maxBot - top).coerceAtLeast(64f)
            var targetW: Float
            var targetH: Float
            if (portW / portH > srcAspect) {
                targetH = portH
                targetW = targetH * srcAspect
            } else {
                targetW = portW
                targetH = targetW / srcAspect
            }
            if (effAspect == 1) {
                val intScale = minOf((targetW / srcW).toInt(), (targetH / srcH).toInt()).coerceAtLeast(1)
                targetW = srcW * intScale
                targetH = srcH * intScale
            }
            val left = safeLeftPx + (portW - targetW) / 2f
            return Rect(left, top, left + targetW, top + targetH)
        }
    }

    // 4. Integer Pixel-Perfect
    if (preset == 3) {
        if (isLandscape) {
            val intScale = minOf((landAvailW / srcW).toInt(), (landAvailH / srcH).toInt()).coerceAtLeast(1)
            val targetW = srcW * intScale
            val targetH = srcH * intScale
            val left = landAvailLeft + (landAvailW - targetW) / 2f
            val top = landAvailTop + (landAvailH - targetH) / 2f
            return Rect(left, top, left + targetW, top + targetH)
        } else {
            val portW = (cw - safeLeftPx - safeRightPx).coerceAtLeast(64f)
            val top = maxOf(statusTopSafePx, ch * 0.105f)
            val portH = (ch * 0.495f - top).coerceAtLeast(64f)
            val intScale = minOf((portW / srcW).toInt(), (portH / srcH).toInt()).coerceAtLeast(1)
            val targetW = srcW * intScale
            val targetH = srcH * intScale
            val left = safeLeftPx + (portW - targetW) / 2f
            return Rect(left, top, left + targetW, top + targetH)
        }
    }

    // 5. Default (0): Inside 3D NEC Hardware Shell Bezel (never overlapping control rails)
    if (isLandscape) {
        val availW = minOf(landAvailW * 0.90f, cw * 0.58f)
        val availH = minOf(landAvailH * 0.88f, ch * 0.74f)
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
        val left = landAvailLeft + (landAvailW - targetW) / 2f
        val top = landAvailTop + (landAvailH - targetH) / 2f
        return Rect(left, top, left + targetW, top + targetH)
    } else {
        val availW = (cw - safeLeftPx - safeRightPx) * 0.78f
        val availH = ch * 0.37f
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
        val left = safeLeftPx + ((cw - safeLeftPx - safeRightPx) - targetW) / 2f
        val top = maxOf(statusTopSafePx, ch * 0.105f)
        return Rect(left, top, left + targetW, top + targetH)
    }
}

@Composable
fun ConsoleSkinOverlayView(
    skinId: GrafxSkinId,
    screenRect: Rect,
    dimmingPercent: Int = 100,
    modifier: Modifier = Modifier,
    skinKey: String? = null,
) {
    val context = LocalContext.current
    val skinKeySafe = skinKey ?: ""
    val isArtisticBezel = BezelRepository.isImageBezelKey(skinKeySafe)
    val bezelDef = remember(skinKeySafe) {
        if (isArtisticBezel) BezelRepository.findByKey(skinKeySafe, context) else null
    }
    if (!isArtisticBezel && skinId == GrafxSkinId.NONE) return

    val palette = remember(skinId) { resolvePalette(skinId) }
    val dimFactor = (dimmingPercent.coerceIn(30, 100) / 100f)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wInt = constraints.maxWidth
        val hInt = constraints.maxHeight
        if (wInt <= 1 || hInt <= 1) return@BoxWithConstraints
        val isPortrait = wInt < hInt
        val bezelBmp = remember(skinKeySafe, isPortrait) {
            if (isArtisticBezel && skinKeySafe.isNotEmpty()) {
                BezelRepository.loadBezelBitmapForOrientation(context, skinKeySafe, isPortrait)
            } else {
                null
            }
        }
        if (isArtisticBezel && (bezelDef == null || bezelBmp == null) && skinId == GrafxSkinId.NONE) {
            return@BoxWithConstraints
        }

        val cachedBitmap by produceState<ImageBitmap?>(
            initialValue = null,
            wInt, hInt, skinId, skinKeySafe, bezelBmp, screenRect, dimmingPercent,
        ) {
            delay(48L)
            val rendered = withContext(Dispatchers.Default) {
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
                        if (isArtisticBezel && bezelDef != null && bezelBmp != null && !bezelBmp.isRecycled) {
                            drawArtisticBezelFrame(w, h, screenRect, bezelDef, bezelBmp, dimFactor)
                        } else {
                            drawAuthenticNecHardwareChassis(w, h, screenRect, palette, dimFactor)
                        }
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
            value = rendered
        }

        cachedBitmap?.let { bmp ->
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawImage(bmp)
            }
        }
    }
}

private fun parseAccentColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color(0xFF38BDF8))

private fun DrawScope.drawArtisticBezelFrame(
    w: Float,
    h: Float,
    screenRect: Rect,
    bezel: ImageBezelDef,
    bmp: Bitmap,
    dim: Float,
) {
    val bw = bmp.width.coerceAtLeast(4)
    val bh = bmp.height.coerceAtLeast(4)
    val sx = bw.toFloat() / bezel.canvasW.coerceAtLeast(1)
    val sy = bh.toFloat() / bezel.canvasH.coerceAtLeast(1)
    val cLeft = (bezel.cutLeft * sx).roundToInt().coerceIn(1, bw - 2)
    val cTop = (bezel.cutTop * sy).roundToInt().coerceIn(0, bh - 2)
    val cRight = (bezel.cutRight * sx).roundToInt().coerceIn(cLeft + 1, bw - 1)
    val cBottom = (bezel.cutBottom * sy).roundToInt().coerceIn(cTop + 1, bh)

    val isPreview = w < 420f
    val accent = parseAccentColor(bezel.accentHex)
    val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(
            ColorMatrix().apply { setScale(dim, dim, dim, 1f) },
        )
    }

    if (w >= h) {
        // Landscape: scale left and right artwork pillars proportionally to hug screenRect
        val srcCutH = (cBottom - cTop).coerceAtLeast(1).toFloat()
        val scale = screenRect.height / srcCutH
        val leftPillarW = cLeft * scale
        val rightPillarW = (bw - cRight) * scale
        val dstArtTop = screenRect.top - cTop * scale
        val dstArtBot = screenRect.bottom + (bh - cBottom) * scale
        val pillarLeft = screenRect.left - leftPillarW
        val pillarRight = screenRect.right + rightPillarW

        // Base dark backdrop behind outer/top/bottom regions
        drawRect(color = Color(0xFF06080D), size = Size(w, h))

        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas

            // Ultrawide outer side fill (20:9 / 21:9): darkened mirrored edge-clamped strips
            if (pillarLeft > 0.5f) {
                val stripSrcW = (cLeft / 3).coerceIn(8, 64)
                val srcEdgeL = AndroidRect(0, 0, stripSrcW, bh)
                val dstOuterL = AndroidRectF(0f, dstArtTop, pillarLeft, dstArtBot)
                nc.save()
                nc.clipRect(0f, 0f, pillarLeft, h)
                nc.scale(-1f, 1f, pillarLeft * 0.5f, 0f)
                nc.drawBitmap(bmp, srcEdgeL, dstOuterL, dimPaint)
                nc.restore()
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.34f)),
                        startX = 0f,
                        endX = pillarLeft,
                    ),
                    topLeft = Offset(0f, 0f),
                    size = Size(pillarLeft, h),
                )
            }
            if (pillarRight < w - 0.5f) {
                val rightSrcSpan = (bw - cRight).coerceAtLeast(1)
                val stripSrcW = (rightSrcSpan / 3).coerceIn(8, 64)
                val srcEdgeR = AndroidRect(bw - stripSrcW, 0, bw, bh)
                val dstOuterR = AndroidRectF(pillarRight, dstArtTop, w, dstArtBot)
                nc.save()
                nc.clipRect(pillarRight, 0f, w, h)
                nc.scale(-1f, 1f, (pillarRight + w) * 0.5f, 0f)
                nc.drawBitmap(bmp, srcEdgeR, dstOuterR, dimPaint)
                nc.restore()
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.34f), Color.Black.copy(alpha = 0.72f)),
                        startX = pillarRight,
                        endX = w,
                    ),
                    topLeft = Offset(pillarRight, 0f),
                    size = Size(w - pillarRight, h),
                )
            }

            // Thin top & bottom bezel strips spanning screenRect width
            if (screenRect.top > 0.5f) {
                if (cTop > 0) {
                    val srcTop = AndroidRect(cLeft, 0, cRight, cTop)
                    val dstTop = AndroidRectF(screenRect.left, 0f, screenRect.right, screenRect.top)
                    nc.drawBitmap(bmp, srcTop, dstTop, dimPaint)
                } else {
                    drawRect(
                        color = Color(0xFF10131A).scaleRgb(dim),
                        topLeft = Offset(screenRect.left, 0f),
                        size = Size(screenRect.width, screenRect.top),
                    )
                }
            }
            if (screenRect.bottom < h - 0.5f) {
                if (bh - cBottom > 0) {
                    val srcBot = AndroidRect(cLeft, cBottom, cRight, bh)
                    val dstBot = AndroidRectF(screenRect.left, screenRect.bottom, screenRect.right, h)
                    nc.drawBitmap(bmp, srcBot, dstBot, dimPaint)
                } else {
                    drawRect(
                        color = Color(0xFF10131A).scaleRgb(dim),
                        topLeft = Offset(screenRect.left, screenRect.bottom),
                        size = Size(screenRect.width, h - screenRect.bottom),
                    )
                }
            }

            // Main Left and Right Artwork Pillars hugging screenRect
            val srcLeftPillar = AndroidRect(0, 0, cLeft, bh)
            val dstLeftPillar = AndroidRectF(pillarLeft, dstArtTop, screenRect.left, dstArtBot)
            nc.drawBitmap(bmp, srcLeftPillar, dstLeftPillar, dimPaint)

            val srcRightPillar = AndroidRect(cRight, 0, bw, bh)
            val dstRightPillar = AndroidRectF(screenRect.right, dstArtTop, pillarRight, dstArtBot)
            nc.drawBitmap(bmp, srcRightPillar, dstRightPillar, dimPaint)
        }
    } else {
        // Portrait: sleek Top Console Marquee Header + left/right metallic rails + Bottom Console Chin Strip
        // Lower area (below chin strip) remains completely transparent for touch buttons.
        val marqueeH = screenRect.top.coerceAtLeast(1f)
        val chinH = (screenRect.height * 0.075f).coerceIn(if (isPreview) 8f else 22f, 44f)
        val chinBottom = (screenRect.bottom + chinH).coerceAtMost(h)
        val darkMetalTop = Color(0xFF1B202C).scaleRgb(dim)
        val darkMetalBot = Color(0xFF0D1018).scaleRgb(dim)

        // 1. Top Console Marquee Header
        drawRect(
            brush = Brush.verticalGradient(listOf(darkMetalBot, darkMetalTop)),
            topLeft = Offset(0f, 0f),
            size = Size(w, marqueeH),
        )
        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            val wingW = (w * 0.30f).coerceAtLeast(24f)
            val wingPaint = Paint(dimPaint).apply { alpha = 175 }
            val srcLeftWing = AndroidRect(0, (bh * 0.10f).toInt(), cLeft, (bh * 0.90f).toInt().coerceAtLeast(2))
            nc.drawBitmap(bmp, srcLeftWing, AndroidRectF(0f, 0f, wingW, marqueeH), wingPaint)
            val srcRightWing = AndroidRect(cRight, (bh * 0.10f).toInt(), bw, (bh * 0.90f).toInt().coerceAtLeast(2))
            nc.drawBitmap(bmp, srcRightWing, AndroidRectF(w - wingW, 0f, w, marqueeH), wingPaint)
        }
        // Soft center vignette across marquee so title badge stays crisp
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.15f),
                    Color(0xFF0D111A).copy(alpha = 0.88f),
                    Color.Black.copy(alpha = 0.15f),
                ),
            ),
            topLeft = Offset(0f, 0f),
            size = Size(w, marqueeH),
        )
        drawLine(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.85f * dim), Color.Transparent)),
            start = Offset(0f, marqueeH - 1.5f),
            end = Offset(w, marqueeH - 1.5f),
            strokeWidth = if (isPreview) 1.5f else 2.4f,
        )

        // Console Title Badge inside Top Marquee Header
        if (marqueeH >= (if (isPreview) 12f else 28f)) {
            val badgeH = (marqueeH * 0.34f).coerceIn(if (isPreview) 8f else 18f, 28f)
            val badgeW = (w * 0.72f).coerceAtMost(420f)
            val badgeLeft = (w - badgeW) * 0.5f
            val badgeTop = (marqueeH - badgeH - (if (isPreview) 3f else 8f)).coerceAtLeast(2f)
            drawRoundRect(
                color = Color(0xFF0A0E16).copy(alpha = 0.85f),
                topLeft = Offset(badgeLeft, badgeTop),
                size = Size(badgeW, badgeH),
                cornerRadius = CornerRadius(badgeH * 0.45f, badgeH * 0.45f),
            )
            drawRoundRect(
                color = accent.copy(alpha = 0.60f * dim),
                topLeft = Offset(badgeLeft, badgeTop),
                size = Size(badgeW, badgeH),
                cornerRadius = CornerRadius(badgeH * 0.45f, badgeH * 0.45f),
                style = Stroke(width = if (isPreview) 0.9f else 1.3f),
            )
            drawIntoCanvas { canvas ->
                val fontSize = (badgeH * 0.52f).coerceIn(if (isPreview) 5.5f else 10f, 15f)
                val paint = Paint().apply {
                    isAntiAlias = true
                    color = Color(0xFFF8FAFC).copy(alpha = 0.94f * dim).toArgb()
                    textAlign = Paint.Align.CENTER
                    textSize = fontSize
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    letterSpacing = 0.05f
                }
                val baseline = badgeTop + badgeH * 0.5f - (paint.descent() + paint.ascent()) * 0.5f
                canvas.nativeCanvas.drawText(bezel.title, w * 0.5f, baseline, paint)
            }
        }

        // 2. Thin Left/Right Metallic Bezel Rails hugging screenRect
        if (screenRect.left > 0.5f) {
            drawRect(
                brush = Brush.horizontalGradient(listOf(darkMetalBot, darkMetalTop), startX = 0f, endX = screenRect.left),
                topLeft = Offset(0f, screenRect.top),
                size = Size(screenRect.left, screenRect.height),
            )
            drawLine(
                color = accent.copy(alpha = 0.65f * dim),
                start = Offset(1.5f, screenRect.top),
                end = Offset(1.5f, screenRect.bottom),
                strokeWidth = if (isPreview) 1f else 2f,
            )
        }
        if (screenRect.right < w - 0.5f) {
            val rw = w - screenRect.right
            drawRect(
                brush = Brush.horizontalGradient(listOf(darkMetalTop, darkMetalBot), startX = screenRect.right, endX = w),
                topLeft = Offset(screenRect.right, screenRect.top),
                size = Size(rw, screenRect.height),
            )
            drawLine(
                color = accent.copy(alpha = 0.65f * dim),
                start = Offset(w - 1.5f, screenRect.top),
                end = Offset(w - 1.5f, screenRect.bottom),
                strokeWidth = if (isPreview) 1f else 2f,
            )
        }

        // 3. Bottom Console Chin Strip right beneath screenRect
        val actualChinH = (chinBottom - screenRect.bottom).coerceAtLeast(1f)
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(darkMetalTop, darkMetalBot), startY = screenRect.bottom, endY = chinBottom),
            topLeft = Offset(0f, screenRect.bottom),
            size = Size(w, actualChinH),
            cornerRadius = CornerRadius(14f, 14f),
        )
        drawLine(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.85f * dim), Color.Transparent)),
            start = Offset(12f, chinBottom - 1.5f),
            end = Offset(w - 12f, chinBottom - 1.5f),
            strokeWidth = if (isPreview) 1.4f else 2.2f,
        )
        // Power LED on bottom chin left + subtle NEC / STORM GRAFX mark
        val ledY = screenRect.bottom + actualChinH * 0.52f
        val ledX = (screenRect.left + (if (isPreview) 10f else 22f)).coerceAtMost(w * 0.25f)
        drawCircle(accent.copy(alpha = 0.35f * dim), if (isPreview) 3.2f else 6.5f, Offset(ledX, ledY))
        drawCircle(accent.scaleRgb(dim), if (isPreview) 1.5f else 3.0f, Offset(ledX, ledY))
        if (!isPreview && actualChinH >= 18f) {
            drawIntoCanvas { canvas ->
                val paint = Paint().apply {
                    isAntiAlias = true
                    color = Color(0xFFCBD5E1).copy(alpha = 0.80f * dim).toArgb()
                    textAlign = Paint.Align.CENTER
                    textSize = (actualChinH * 0.44f).coerceIn(9f, 13f)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
                    letterSpacing = 0.10f
                }
                val baseline = ledY - (paint.descent() + paint.ascent()) * 0.5f
                canvas.nativeCanvas.drawText("STORM GRAFX", w * 0.5f, baseline, paint)
            }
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

@Suppress("unused")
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
