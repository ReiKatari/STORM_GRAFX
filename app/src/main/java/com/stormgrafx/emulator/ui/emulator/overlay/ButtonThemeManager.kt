package com.stormgrafx.emulator.ui.emulator.overlay

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.StormGrafxApplication
import com.stormgrafx.emulator.model.ConsoleSystem

data class GrafxButtonStyle(
    val key: String,
    @StringRes val labelRes: Int,
    val dpadBgTop: Color,
    val dpadBgBottom: Color,
    val dpadBorder: Color,
    val btnATop: Color,
    val btnABottom: Color,
    val btnBTop: Color,
    val btnBBottom: Color,
    val shoulderTop: Color,
    val shoulderBottom: Color,
    val pillBg: Color,
    val labelColor: Color,
    val glow: Color,
) {
    fun localizedLabel(@Suppress("UNUSED_PARAMETER") context: Context): String =
        StormGrafxApplication.appString(labelRes)

    @Composable
    fun localizedLabel(): String = stringResource(labelRes)
}

object ButtonThemeManager {
    val styles: List<GrafxButtonStyle> = listOf(
        GrafxButtonStyle(
            key = "tg16_charcoal",
            labelRes = R.string.btn_style_tg16_charcoal,
            dpadBgTop = Color(0xFF2D2E36), dpadBgBottom = Color(0xFF14151A), dpadBorder = Color(0xFF525460),
            btnATop = Color(0xFFFF6B35), btnABottom = Color(0xFFC2410C),
            btnBTop = Color(0xFFFF6B35), btnBBottom = Color(0xFFC2410C),
            shoulderTop = Color(0xFF3F3F46), shoulderBottom = Color(0xFF18181B),
            pillBg = Color(0xFF1E1F26), labelColor = Color(0xFFFAFAFA), glow = Color(0xFFFF6B35),
        ),
        GrafxButtonStyle(
            key = "pce_crimson",
            labelRes = R.string.btn_style_pce_crimson,
            dpadBgTop = Color(0xFFF3F4F6), dpadBgBottom = Color(0xFFD1D5DB), dpadBorder = Color(0xFF9CA3AF),
            btnATop = Color(0xFFEF4444), btnABottom = Color(0xFFB91C1C),
            btnBTop = Color(0xFFEF4444), btnBBottom = Color(0xFFB91C1C),
            shoulderTop = Color(0xFF6B7280), shoulderBottom = Color(0xFF374151),
            pillBg = Color(0xFFE5E7EB), labelColor = Color(0xFF111827), glow = Color(0xFFEF4444),
        ),
        GrafxButtonStyle(
            key = "coregrafx_cyan",
            labelRes = R.string.btn_style_coregrafx_cyan,
            dpadBgTop = Color(0xFF1F2937), dpadBgBottom = Color(0xFF0F172A), dpadBorder = Color(0xFF06B6D4),
            btnATop = Color(0xFF22D3EE), btnABottom = Color(0xFF0E7490),
            btnBTop = Color(0xFF38BDF8), btnBBottom = Color(0xFF0284C7),
            shoulderTop = Color(0xFF334155), shoulderBottom = Color(0xFF0F172A),
            pillBg = Color(0xFF164E63), labelColor = Color(0xFFECFEFF), glow = Color(0xFF22D3EE),
        ),
        GrafxButtonStyle(
            key = "supergrafx_neon",
            labelRes = R.string.btn_style_supergrafx_neon,
            dpadBgTop = Color(0xFF181826), dpadBgBottom = Color(0xFF0B0B14), dpadBorder = Color(0xFF8B5CF6),
            btnATop = Color(0xFFA855F7), btnABottom = Color(0xFF6B21A8),
            btnBTop = Color(0xFFEC4899), btnBBottom = Color(0xFF9D174D),
            shoulderTop = Color(0xFF312E81), shoulderBottom = Color(0xFF1E1B4B),
            pillBg = Color(0xFF1E1B4B), labelColor = Color.White, glow = Color(0xFFA855F7),
        ),
        GrafxButtonStyle(
            key = "pcfx_ceramic",
            labelRes = R.string.btn_style_pcfx_ceramic,
            dpadBgTop = Color(0xFFF8FAFC), dpadBgBottom = Color(0xFFCBD5E1), dpadBorder = Color(0xFF64748B),
            btnATop = Color(0xFF6366F1), btnABottom = Color(0xFF3730A3),
            btnBTop = Color(0xFF10B981), btnBBottom = Color(0xFF047857),
            shoulderTop = Color(0xFF94A3B8), shoulderBottom = Color(0xFF475569),
            pillBg = Color(0xFFE2E8F0), labelColor = Color(0xFF0F172A), glow = Color(0xFF6366F1),
        ),
        GrafxButtonStyle(
            key = "pc98_ivory",
            labelRes = R.string.btn_style_pc98_ivory,
            dpadBgTop = Color(0xFFF5EFE0), dpadBgBottom = Color(0xFFD6CEB8), dpadBorder = Color(0xFF8C8574),
            btnATop = Color(0xFF2563EB), btnABottom = Color(0xFF1E40AF),
            btnBTop = Color(0xFF0EA5E9), btnBBottom = Color(0xFF0369A1),
            shoulderTop = Color(0xFFE7DFCB), shoulderBottom = Color(0xFFBDB49E),
            pillBg = Color(0xFFDBD2BE), labelColor = Color(0xFF1C1917), glow = Color(0xFF3B82F6),
        ),
        GrafxButtonStyle(
            key = "amber_crt",
            labelRes = R.string.btn_style_amber_crt,
            dpadBgTop = Color(0xFF451A03), dpadBgBottom = Color(0xFF1C0A00), dpadBorder = Color(0xFFF59E0B),
            btnATop = Color(0xFFFBBF24), btnABottom = Color(0xFFB45309),
            btnBTop = Color(0xFFFB923C), btnBBottom = Color(0xFFC2410C),
            shoulderTop = Color(0xFF78350F), shoulderBottom = Color(0xFF451A03),
            pillBg = Color(0xFF291202), labelColor = Color(0xFFFEF3C7), glow = Color(0xFFFBBF24),
        ),
        GrafxButtonStyle(
            key = "stealth_glass",
            labelRes = R.string.btn_style_stealth_glass,
            dpadBgTop = Color(0x99334155), dpadBgBottom = Color(0x660F172A), dpadBorder = Color(0xCCBAE6FD),
            btnATop = Color(0xAA7DD3FC), btnABottom = Color(0x880284C7),
            btnBTop = Color(0xAA8B5CF6), btnBBottom = Color(0x885B21B6),
            shoulderTop = Color(0x99475569), shoulderBottom = Color(0x661E293B),
            pillBg = Color(0x881E293B), labelColor = Color(0xFFE0F2FE), glow = Color(0xFF7DD3FC),
        ),
    )

    fun resolve(key: String?, system: ConsoleSystem? = null): GrafxButtonStyle {
        styles.firstOrNull { it.key.equals(key, ignoreCase = true) }?.let { return it }
        return when (system) {
            ConsoleSystem.PCFX -> styles.first { it.key == "pcfx_ceramic" }
            ConsoleSystem.SGFX -> styles.first { it.key == "supergrafx_neon" }
            ConsoleSystem.PC9801, ConsoleSystem.PC9821 -> styles.first { it.key == "pc98_ivory" }
            ConsoleSystem.PC6001, ConsoleSystem.PC6601, ConsoleSystem.PC8001, ConsoleSystem.PC8801 -> styles.first { it.key == "amber_crt" }
            else -> styles.first()
        }
    }
}
