package com.stormgrafx.emulator.ui.emulator.skin

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.StormGrafxApplication
import com.stormgrafx.emulator.model.ConsoleSystem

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
                ConsoleSystem.TURBOEXPRESS -> TG16_TURBOEXPRESS
                ConsoleSystem.TG16, ConsoleSystem.PC_ENGINE -> TG16_CHARCOAL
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

internal enum class HardwareShellForm {
    TURBOGRAFX_16,
    PC_ENGINE,
    COREGRAFX,
    TURBOEXPRESS,
    TURBODUO,
    SUPERGRAFX,
    PCFX,
    NEC_DESKTOP_CRT,
    TRINITRON_CRT,
    STORM_AURORA,
}

internal data class SkinColors(
    val bodyTop: Color,
    val bodyBottom: Color,
    val bezelOuter: Color,
    val bezelInner: Color,
    val accent: Color,
    val secondaryTrim: Color,
    val powerLed: Color,
    val form: HardwareShellForm,
    val translucent: Boolean = false,
    val metallic: Boolean = false,
    val isDark: Boolean = true,
) {
    val hasDualActivityLed: Boolean
        get() = form == HardwareShellForm.TURBODUO ||
            form == HardwareShellForm.PCFX ||
            form == HardwareShellForm.NEC_DESKTOP_CRT
}
