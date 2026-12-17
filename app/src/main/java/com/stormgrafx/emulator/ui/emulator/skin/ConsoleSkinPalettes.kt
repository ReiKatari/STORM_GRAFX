package com.stormgrafx.emulator.ui.emulator.skin

import androidx.compose.ui.graphics.Color

internal fun resolveSkinPalette(id: GrafxSkinId): SkinColors = when (id) {
    GrafxSkinId.TG16_CHARCOAL -> SkinColors(
        Color(0xFF23262E), Color(0xFF111318), Color(0xFF3D4250), Color(0xFF151820),
        Color(0xFFFF5500), Color(0xFF94A3B8), Color(0xFFFF5500),
        HardwareShellForm.TURBOGRAFX_16, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.PCE_WHITE -> SkinColors(
        Color(0xFFF2F0E8), Color(0xFFC9C5B9), Color(0xFF94A3B8), Color(0xFF1E222B),
        Color(0xFFE11D48), Color(0xFF2563EB), Color(0xFFEF4444),
        HardwareShellForm.PC_ENGINE, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.COREGRAFX_BLUE -> SkinColors(
        Color(0xFF2C323E), Color(0xFF161A22), Color(0xFF0EA5E9), Color(0xFF141821),
        Color(0xFF00B4D8), Color(0xFF475569), Color(0xFF00E5FF),
        HardwareShellForm.COREGRAFX, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.COREGRAFX2_ORANGE -> SkinColors(
        Color(0xFF383B44), Color(0xFF1C1E24), Color(0xFFF97316), Color(0xFF181920),
        Color(0xFFFB923C), Color(0xFF64748B), Color(0xFFF97316),
        HardwareShellForm.COREGRAFX, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.PCE_SHUTTLE_GREY -> SkinColors(
        Color(0xFF3B4252), Color(0xFF1B202B), Color(0xFF64748B), Color(0xFF141822),
        Color(0xFF38BDF8), Color(0xFF94A3B8), Color(0xFF22D3EE),
        HardwareShellForm.COREGRAFX, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PCE_LT_PORTABLE -> SkinColors(
        Color(0xFF2B303B), Color(0xFF12151C), Color(0xFF475569), Color(0xFF0E1118),
        Color(0xFFF43F5E), Color(0xFF94A3B8), Color(0xFFFB7185),
        HardwareShellForm.PC_ENGINE, translucent = false, metallic = true, isDark = true,
    )
    // GRAFX-036: Native TurboExpress / PC Engine GT handheld 3D shell sculpting
    GrafxSkinId.TG16_TURBOEXPRESS -> SkinColors(
        Color(0xFF272932), Color(0xFF121318), Color(0xFF4B5563), Color(0xFF14161D),
        Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFFEF4444),
        HardwareShellForm.TURBOEXPRESS, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.PCE_GT_CARBON -> SkinColors(
        Color(0xFF1E222A), Color(0xFF0B0D12), Color(0xFF64748B), Color(0xFF0F1117),
        Color(0xFFEF4444), Color(0xFF38BDF8), Color(0xFFEF4444),
        HardwareShellForm.TURBOEXPRESS, translucent = true, metallic = true, isDark = true,
    )
    GrafxSkinId.NEC_STORM_AURORA -> SkinColors(
        Color(0xFF0D1528), Color(0xFF050812), Color(0xFF00E5FF), Color(0xFF070B16),
        Color(0xFF00E5FF), Color(0xFFFF5500), Color(0xFF00E5FF),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.TG16_STORM_CRIMSON -> SkinColors(
        Color(0xFF1E0B14), Color(0xFF0A0408), Color(0xFFF43F5E), Color(0xFF12070C),
        Color(0xFFFB7185), Color(0xFFF97316), Color(0xFFF43F5E),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, isDark = true,
    )
    GrafxSkinId.TURBODUO_PRO -> SkinColors(
        Color(0xFF1F232C), Color(0xFF0D1016), Color(0xFF0284C7), Color(0xFF10141E),
        Color(0xFF38BDF8), Color(0xFF0F766E), Color(0xFF22D3EE),
        HardwareShellForm.TURBODUO, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PCE_DUO_RX -> SkinColors(
        Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFF475569), Color(0xFF1A1F2B),
        Color(0xFF10B981), Color(0xFF2563EB), Color(0xFF10B981),
        HardwareShellForm.TURBODUO, translucent = false, metallic = true, isDark = false,
    )
    GrafxSkinId.PCE_CDROM2_UNIT -> SkinColors(
        Color(0xFFEAE6DC), Color(0xFFB6B0A2), Color(0xFF64748B), Color(0xFF181B24),
        Color(0xFFDC2626), Color(0xFF3B82F6), Color(0xFFEF4444),
        HardwareShellForm.TURBODUO, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.PCE_DUO_BLACK -> SkinColors(
        Color(0xFF1A1D24), Color(0xFF090B0F), Color(0xFF334155), Color(0xFF0E1118),
        Color(0xFF06B6D4), Color(0xFF6366F1), Color(0xFF22D3EE),
        HardwareShellForm.TURBODUO, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.PCE_DUO_R_WHITE -> SkinColors(
        Color(0xFFF1F5F9), Color(0xFFCBD5E1), Color(0xFF64748B), Color(0xFF1E293B),
        Color(0xFF2563EB), Color(0xFF0EA5E9), Color(0xFF38BDF8),
        HardwareShellForm.TURBODUO, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.TURBODUO_GOLD -> SkinColors(
        Color(0xFF3B3424), Color(0xFF19150E), Color(0xFFD97706), Color(0xFF16120B),
        Color(0xFFFBBF24), Color(0xFF92400E), Color(0xFFF59E0B),
        HardwareShellForm.TURBODUO, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.LASERACTIVE_PAC_N1 -> SkinColors(
        Color(0xFF1B2028), Color(0xFF0A0D12), Color(0xFF38BDF8), Color(0xFF0E131B),
        Color(0xFF38BDF8), Color(0xFF10B981), Color(0xFF0EA5E9),
        HardwareShellForm.TURBODUO, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PCE_CD_SUPER -> SkinColors(
        Color(0xFFD6D3CD), Color(0xFF9D9890), Color(0xFF1D4ED8), Color(0xFF171922),
        Color(0xFF3B82F6), Color(0xFFF97316), Color(0xFF2563EB),
        HardwareShellForm.TURBODUO, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.TGCD_STORM_AZURE -> SkinColors(
        Color(0xFF0B192C), Color(0xFF050B16), Color(0xFF38BDF8), Color(0xFF07101F),
        Color(0xFF00E5FF), Color(0xFF3B82F6), Color(0xFF38BDF8),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, isDark = true,
    )
    GrafxSkinId.TGCD_STORM_OBSIDIAN -> SkinColors(
        Color(0xFF151722), Color(0xFF07080D), Color(0xFFA855F7), Color(0xFF0C0D16),
        Color(0xFFC084FC), Color(0xFF22D3EE), Color(0xFFA855F7),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.SUPERGRAFX_CYBER -> SkinColors(
        Color(0xFF221E33), Color(0xFF100E1B), Color(0xFF7C3AED), Color(0xFF141221),
        Color(0xFFA855F7), Color(0xFF38BDF8), Color(0xFFA855F7),
        HardwareShellForm.SUPERGRAFX, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.SGFX_TITANIUM -> SkinColors(
        Color(0xFF3A404D), Color(0xFF1B1F27), Color(0xFF94A3B8), Color(0xFF12151C),
        Color(0xFF38BDF8), Color(0xFF64748B), Color(0xFF0EA5E9),
        HardwareShellForm.SUPERGRAFX, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.SGFX_STEALTH_BLK -> SkinColors(
        Color(0xFF17191F), Color(0xFF08090C), Color(0xFF475569), Color(0xFF0D0F14),
        Color(0xFFEF4444), Color(0xFF334155), Color(0xFFEF4444),
        HardwareShellForm.SUPERGRAFX, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.SGFX_NEON_VIOLET -> SkinColors(
        Color(0xFF29183D), Color(0xFF12091E), Color(0xFFC026D3), Color(0xFF150D24),
        Color(0xFFE879F9), Color(0xFF38BDF8), Color(0xFFD946EF),
        HardwareShellForm.SUPERGRAFX, translucent = true, metallic = false, isDark = true,
    )
    GrafxSkinId.SGFX_SUPER_CD -> SkinColors(
        Color(0xFF252936), Color(0xFF11131B), Color(0xFF2563EB), Color(0xFF131622),
        Color(0xFF60A5FA), Color(0xFFA855F7), Color(0xFF3B82F6),
        HardwareShellForm.SUPERGRAFX, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.SGFX_DEV_UNIT -> SkinColors(
        Color(0xFF373B42), Color(0xFF1A1D22), Color(0xFFF59E0B), Color(0xFF14161A),
        Color(0xFFFBBF24), Color(0xFF64748B), Color(0xFFF59E0B),
        HardwareShellForm.SUPERGRAFX, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.SGFX_ARCADIA -> SkinColors(
        Color(0xFF1E293B), Color(0xFF0B111E), Color(0xFF10B981), Color(0xFF0F172A),
        Color(0xFF34D399), Color(0xFF38BDF8), Color(0xFF10B981),
        HardwareShellForm.SUPERGRAFX, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.SGFX_BRONZE_PRO -> SkinColors(
        Color(0xFF3B2B23), Color(0xFF1A120E), Color(0xFFEA580C), Color(0xFF16100D),
        Color(0xFFFB923C), Color(0xFF78716C), Color(0xFFF97316),
        HardwareShellForm.SUPERGRAFX, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.SGFX_STORM_PLASMA -> SkinColors(
        Color(0xFF170F2E), Color(0xFF080514), Color(0xFFA855F7), Color(0xFF0D091B),
        Color(0xFF22D3EE), Color(0xFFE879F9), Color(0xFF22D3EE),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, isDark = true,
    )
    GrafxSkinId.SGFX_STORM_PRISM -> SkinColors(
        Color(0xFF131C2B), Color(0xFF070B13), Color(0xFFEC4899), Color(0xFF0C111C),
        Color(0xFFF472B6), Color(0xFF38BDF8), Color(0xFFEC4899),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PCFX_TOWER_WHITE -> SkinColors(
        Color(0xFFE8E6DE), Color(0xFFB8B4A8), Color(0xFF4F46E5), Color(0xFF1A1C26),
        Color(0xFF6366F1), Color(0xFFE11D48), Color(0xFF22C55E),
        HardwareShellForm.PCFX, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.PCFX_DARK_EDITION -> SkinColors(
        Color(0xFF212333), Color(0xFF0E1019), Color(0xFF6366F1), Color(0xFF11131E),
        Color(0xFF818CF8), Color(0xFFEC4899), Color(0xFF38BDF8),
        HardwareShellForm.PCFX, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PCFX_GA_BOARD -> SkinColors(
        Color(0xFF1D2A24), Color(0xFF0C1410), Color(0xFF10B981), Color(0xFF101915),
        Color(0xFF34D399), Color(0xFF6366F1), Color(0xFF10B981),
        HardwareShellForm.PCFX, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PCFX_PEARL_SILVER -> SkinColors(
        Color(0xFFDCE2EC), Color(0xFF98A3B5), Color(0xFF64748B), Color(0xFF1B212E),
        Color(0xFF4F46E5), Color(0xFF0EA5E9), Color(0xFF38BDF8),
        HardwareShellForm.PCFX, translucent = false, metallic = true, isDark = false,
    )
    GrafxSkinId.PCFX_MIDNIGHT_BLUE -> SkinColors(
        Color(0xFF131D38), Color(0xFF070C1B), Color(0xFF3B82F6), Color(0xFF0B1124),
        Color(0xFF60A5FA), Color(0xFFEC4899), Color(0xFF38BDF8),
        HardwareShellForm.PCFX, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PCFX_CHAMPAGNE_PRO -> SkinColors(
        Color(0xFFD6CBB8), Color(0xFF9B8F7A), Color(0xFFB45309), Color(0xFF1D1912),
        Color(0xFFF59E0B), Color(0xFF4F46E5), Color(0xFFF59E0B),
        HardwareShellForm.PCFX, translucent = false, metallic = true, isDark = false,
    )
    GrafxSkinId.PCFX_RUBY_LIMITED -> SkinColors(
        Color(0xFF321521), Color(0xFF16080E), Color(0xFFE11D48), Color(0xFF1A0B12),
        Color(0xFFFB7185), Color(0xFF818CF8), Color(0xFFF43F5E),
        HardwareShellForm.PCFX, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.PCFX_KISEN_CRYSTAL -> SkinColors(
        Color(0xFF1D2C3A), Color(0xFF0C141D), Color(0xFF22D3EE), Color(0xFF101B26),
        Color(0xFF67E8F9), Color(0xFF818CF8), Color(0xFF22D3EE),
        HardwareShellForm.PCFX, translucent = true, metallic = true, isDark = true,
    )
    GrafxSkinId.PCFX_STORM_QUANTUM -> SkinColors(
        Color(0xFF11162B), Color(0xFF050712), Color(0xFF6366F1), Color(0xFF090D1A),
        Color(0xFF00E5FF), Color(0xFFEC4899), Color(0xFF00E5FF),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, isDark = true,
    )
    GrafxSkinId.PCFX_STORM_VIOLET -> SkinColors(
        Color(0xFF1E1433), Color(0xFF090612), Color(0xFF8B5CF6), Color(0xFF0F0A1C),
        Color(0xFFA78BFA), Color(0xFF38BDF8), Color(0xFF8B5CF6),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PC6001_CLASSIC -> SkinColors(
        Color(0xFFD8D0C0), Color(0xFFA49A86), Color(0xFF57534E), Color(0xFF17191C),
        Color(0xFF10B981), Color(0xFF78716C), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.PC6001_MK2 -> SkinColors(
        Color(0xFFC9C4BA), Color(0xFF8C877E), Color(0xFF44403C), Color(0xFF16181D),
        Color(0xFF34D399), Color(0xFFE11D48), Color(0xFF10B981),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.PC6001_MK2SR -> SkinColors(
        Color(0xFF2B2D35), Color(0xFF14151B), Color(0xFF10B981), Color(0xFF12151B),
        Color(0xFF34D399), Color(0xFFF59E0B), Color(0xFF10B981),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PC6601_CLASSIC -> SkinColors(
        Color(0xFFE4DFD3), Color(0xFFB0A99A), Color(0xFF0D9488), Color(0xFF161B1D),
        Color(0xFF14B8A6), Color(0xFF64748B), Color(0xFF14B8A6),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.PC6601_SR -> SkinColors(
        Color(0xFF2B2F3A), Color(0xFF14171E), Color(0xFF14B8A6), Color(0xFF11151B),
        Color(0xFF2DD4BF), Color(0xFF64748B), Color(0xFF14B8A6),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PC6001_GREEN_CRT -> SkinColors(
        Color(0xFF1B2A21), Color(0xFF0C140F), Color(0xFF22C55E), Color(0xFF0A110D),
        Color(0xFF4ADE80), Color(0xFF166534), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.PC6001_AMBER_CRT -> SkinColors(
        Color(0xFF32271D), Color(0xFF17110B), Color(0xFFF59E0B), Color(0xFF130D07),
        Color(0xFFFBBF24), Color(0xFF92400E), Color(0xFFF59E0B),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.PC6001_SMOKE_GRAY -> SkinColors(
        Color(0xFF474B54), Color(0xFF22252B), Color(0xFF64748B), Color(0xFF14161A),
        Color(0xFF38BDF8), Color(0xFF94A3B8), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = true, metallic = false, isDark = true,
    )
    GrafxSkinId.PC6001_STORM_EMERALD -> SkinColors(
        Color(0xFF0A2018), Color(0xFF040E0A), Color(0xFF10B981), Color(0xFF06140E),
        Color(0xFF34D399), Color(0xFF00E5FF), Color(0xFF10B981),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, isDark = true,
    )
    GrafxSkinId.PC6001_STORM_NEON -> SkinColors(
        Color(0xFF0E1729), Color(0xFF050912), Color(0xFF2DD4BF), Color(0xFF080E1A),
        Color(0xFF5EEAD4), Color(0xFFF43F5E), Color(0xFF2DD4BF),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PC8001_BEIGE -> SkinColors(
        Color(0xFFDDD5C5), Color(0xFFADA492), Color(0xFF52525B), Color(0xFF18181B),
        Color(0xFFEC4899), Color(0xFF71717A), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.PC8001_MK2 -> SkinColors(
        Color(0xFFD4CDC0), Color(0xFF9E9689), Color(0xFF3F3F46), Color(0xFF15161B),
        Color(0xFFF472B6), Color(0xFF2563EB), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.PC8001_MK2SR -> SkinColors(
        Color(0xFF2E2B33), Color(0xFF16141A), Color(0xFFEC4899), Color(0xFF131118),
        Color(0xFFF472B6), Color(0xFF38BDF8), Color(0xFFEC4899),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PC8001_PRO_GRAY -> SkinColors(
        Color(0xFF525661), Color(0xFF282B33), Color(0xFF94A3B8), Color(0xFF15171D),
        Color(0xFFF43F5E), Color(0xFF64748B), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PC8001_GREEN_CRT -> SkinColors(
        Color(0xFF1D2B22), Color(0xFF0C1510), Color(0xFF22C55E), Color(0xFF09120D),
        Color(0xFF4ADE80), Color(0xFF166534), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.PC8001_AMBER_CRT -> SkinColors(
        Color(0xFF33281D), Color(0xFF18120B), Color(0xFFF59E0B), Color(0xFF140E07),
        Color(0xFFFBBF24), Color(0xFF92400E), Color(0xFFF59E0B),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.PC8001_MONO_CRT -> SkinColors(
        Color(0xFF272A30), Color(0xFF111318), Color(0xFF94A3B8), Color(0xFF0E1014),
        Color(0xFFE2E8F0), Color(0xFF64748B), Color(0xFF38BDF8),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.PC8001_ONYX_DEV -> SkinColors(
        Color(0xFF1B1C22), Color(0xFF090A0D), Color(0xFFDB2777), Color(0xFF0F1015),
        Color(0xFFF472B6), Color(0xFF475569), Color(0xFFEC4899),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PC8001_STORM_MAGENTA -> SkinColors(
        Color(0xFF230E24), Color(0xFF0C040D), Color(0xFFEC4899), Color(0xFF130714),
        Color(0xFFF472B6), Color(0xFF00E5FF), Color(0xFFEC4899),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, isDark = true,
    )
    GrafxSkinId.PC8001_STORM_COBALT -> SkinColors(
        Color(0xFF0E1832), Color(0xFF050814), Color(0xFF3B82F6), Color(0xFF080E1F),
        Color(0xFF60A5FA), Color(0xFFF472B6), Color(0xFF3B82F6),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PC8801_MKIISR -> SkinColors(
        Color(0xFF2E2C2A), Color(0xFF171615), Color(0xFFE11D48), Color(0xFF141316),
        Color(0xFFFB7185), Color(0xFF64748B), Color(0xFFEF4444),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.PC8801_MA2 -> SkinColors(
        Color(0xFFDCD8CE), Color(0xFFA7A297), Color(0xFF9F1239), Color(0xFF171519),
        Color(0xFFE11D48), Color(0xFF334155), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.PC8801_FH -> SkinColors(
        Color(0xFFE3DFD6), Color(0xFFABA69B), Color(0xFFBE123C), Color(0xFF18151B),
        Color(0xFFF43F5E), Color(0xFF475569), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.PC8801_MH -> SkinColors(
        Color(0xFF24262E), Color(0xFF101116), Color(0xFFF43F5E), Color(0xFF121318),
        Color(0xFFFB7185), Color(0xFF94A3B8), Color(0xFFEF4444),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PC8801_FA -> SkinColors(
        Color(0xFFD6D1C6), Color(0xFF9D978B), Color(0xFF2563EB), Color(0xFF151822),
        Color(0xFF3B82F6), Color(0xFFE11D48), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.PC8801_VA -> SkinColors(
        Color(0xFF2C2F3A), Color(0xFF13151B), Color(0xFFF97316), Color(0xFF14161D),
        Color(0xFFFB923C), Color(0xFFE11D48), Color(0xFFF97316),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PC8801_MC -> SkinColors(
        Color(0xFFCBD5E1), Color(0xFF8592A6), Color(0xFFE11D48), Color(0xFF171B24),
        Color(0xFFFB7185), Color(0xFF0EA5E9), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, isDark = false,
    )
    GrafxSkinId.PC8801_GREEN_CRT -> SkinColors(
        Color(0xFF1E2B22), Color(0xFF0D1510), Color(0xFF22C55E), Color(0xFF0A120D),
        Color(0xFF4ADE80), Color(0xFF166534), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.PC8801_STORM_RUBY -> SkinColors(
        Color(0xFF240B14), Color(0xFF0D0307), Color(0xFFE11D48), Color(0xFF14060B),
        Color(0xFFFB7185), Color(0xFF00E5FF), Color(0xFFE11D48),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, isDark = true,
    )
    GrafxSkinId.PC8801_STORM_ONYX -> SkinColors(
        Color(0xFF161820), Color(0xFF07080C), Color(0xFFF97316), Color(0xFF0B0C12),
        Color(0xFFFB923C), Color(0xFF38BDF8), Color(0xFFF97316),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PC9801_VM -> SkinColors(
        Color(0xFFDFDDD4), Color(0xFFAAA79C), Color(0xFF475569), Color(0xFF181A20),
        Color(0xFFD97706), Color(0xFF2563EB), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.PC9801_AMBER_CRT -> SkinColors(
        Color(0xFF33291E), Color(0xFF18120B), Color(0xFFF59E0B), Color(0xFF140E07),
        Color(0xFFFBBF24), Color(0xFF92400E), Color(0xFFF59E0B),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.PC9801_GREEN_CRT -> SkinColors(
        Color(0xFF1F2B23), Color(0xFF0D1510), Color(0xFF22C55E), Color(0xFF0A120D),
        Color(0xFF4ADE80), Color(0xFF166534), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.PC9801_VX -> SkinColors(
        Color(0xFFE6E3D8), Color(0xFFB2AEA0), Color(0xFF334155), Color(0xFF171A22),
        Color(0xFFEA580C), Color(0xFF0284C7), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.PC9801_UX -> SkinColors(
        Color(0xFFD8D5CB), Color(0xFF9F9B8E), Color(0xFF1E40AF), Color(0xFF151822),
        Color(0xFF3B82F6), Color(0xFFF59E0B), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.PC9801_RX -> SkinColors(
        Color(0xFF32353E), Color(0xFF171920), Color(0xFFD97706), Color(0xFF12141A),
        Color(0xFFFBBF24), Color(0xFF64748B), Color(0xFFF59E0B),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PC9801_DX -> SkinColors(
        Color(0xFF272A34), Color(0xFF11131A), Color(0xFF0EA5E9), Color(0xFF10131C),
        Color(0xFF38BDF8), Color(0xFFF59E0B), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PC9801_DO_PLUS -> SkinColors(
        Color(0xFFDDD9CE), Color(0xFFA19C8F), Color(0xFFB45309), Color(0xFF191612),
        Color(0xFFF59E0B), Color(0xFFE11D48), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.PC9801_STORM_GOLD -> SkinColors(
        Color(0xFF261E0D), Color(0xFF0E0A04), Color(0xFFF59E0B), Color(0xFF140F06),
        Color(0xFFFBBF24), Color(0xFF38BDF8), Color(0xFFF59E0B),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, isDark = true,
    )
    GrafxSkinId.PC9801_STORM_CARBON -> SkinColors(
        Color(0xFF181B22), Color(0xFF08090D), Color(0xFFFBBF24), Color(0xFF0D0F14),
        Color(0xFFF59E0B), Color(0xFF10B981), Color(0xFF22C55E),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PC9821_RA -> SkinColors(
        Color(0xFFE5E7EB), Color(0xFF9CA3AF), Color(0xFF2563EB), Color(0xFF151924),
        Color(0xFF3B82F6), Color(0xFF1D4ED8), Color(0xFF38BDF8),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, isDark = false,
    )
    GrafxSkinId.PC9821_AP -> SkinColors(
        Color(0xFFE2E0D8), Color(0xFFAEAAA0), Color(0xFF1D4ED8), Color(0xFF151924),
        Color(0xFF60A5FA), Color(0xFFF59E0B), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.PC9821_AS -> SkinColors(
        Color(0xFFD6D9E0), Color(0xFF949BA8), Color(0xFF0284C7), Color(0xFF141923),
        Color(0xFF38BDF8), Color(0xFF475569), Color(0xFF38BDF8),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, isDark = false,
    )
    GrafxSkinId.PC9821_CE -> SkinColors(
        Color(0xFF282D3A), Color(0xFF11141C), Color(0xFF0EA5E9), Color(0xFF121722),
        Color(0xFF38BDF8), Color(0xFFEC4899), Color(0xFF22D3EE),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PC9821_NA -> SkinColors(
        Color(0xFF303440), Color(0xFF151820), Color(0xFF6366F1), Color(0xFF11131B),
        Color(0xFF818CF8), Color(0xFF38BDF8), Color(0xFF38BDF8),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.PC9821_V13 -> SkinColors(
        Color(0xFFEAECEF), Color(0xFFB0B6C2), Color(0xFF3B82F6), Color(0xFF181D29),
        Color(0xFF2563EB), Color(0xFF10B981), Color(0xFF22C55E),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = false,
    )
    GrafxSkinId.PC9821_VALUESTAR -> SkinColors(
        Color(0xFFDDE2EB), Color(0xFF9AA5B8), Color(0xFF0F766E), Color(0xFF141D22),
        Color(0xFF14B8A6), Color(0xFF2563EB), Color(0xFF14B8A6),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = true, isDark = false,
    )
    GrafxSkinId.PC9821_MATTE_BLACK -> SkinColors(
        Color(0xFF1C1F26), Color(0xFF0A0C10), Color(0xFF3B82F6), Color(0xFF0F1218),
        Color(0xFF60A5FA), Color(0xFF64748B), Color(0xFF38BDF8),
        HardwareShellForm.NEC_DESKTOP_CRT, translucent = false, metallic = false, isDark = true,
    )
    GrafxSkinId.PC9821_STORM_ICE -> SkinColors(
        Color(0xFF132234), Color(0xFF060C16), Color(0xFF38BDF8), Color(0xFF091422),
        Color(0xFF7DD3FC), Color(0xFFA855F7), Color(0xFF38BDF8),
        HardwareShellForm.STORM_AURORA, translucent = true, metallic = true, isDark = true,
    )
    GrafxSkinId.PC9821_STORM_TITAN -> SkinColors(
        Color(0xFF262A34), Color(0xFF0F1117), Color(0xFF94A3B8), Color(0xFF14171F),
        Color(0xFFE2E8F0), Color(0xFF38BDF8), Color(0xFF38BDF8),
        HardwareShellForm.STORM_AURORA, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.TRINITRON_CRT -> SkinColors(
        Color(0xFF2B2E36), Color(0xFF14161B), Color(0xFF64748B), Color(0xFF121419),
        Color(0xFF38BDF8), Color(0xFF94A3B8), Color(0xFF22C55E),
        HardwareShellForm.TRINITRON_CRT, translucent = false, metallic = true, isDark = true,
    )
    GrafxSkinId.NONE -> SkinColors(
        Color(0xFF151822), Color(0xFF090B10), Color(0xFF334155), Color(0xFF0F1218),
        Color(0xFF38BDF8), Color(0xFF64748B), Color(0xFF38BDF8),
        HardwareShellForm.TURBOGRAFX_16, translucent = false, metallic = false, isDark = true,
    )
}
