@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon

object OverlayCustomizationKit {

    data class ColorSwatch(val hex: String, @param:StringRes val labelRes: Int, val color: Color)
    data class StyleOption(val key: String, @param:StringRes val labelRes: Int)
    data class IconChoice(val key: String, @param:StringRes val labelRes: Int, val icon: ImageVector?)
    data class TargetButton(val key: String, val fixedLabel: String? = null, @param:StringRes val labelRes: Int? = null)

    val ACCENT_SWATCHES = listOf(
        ColorSwatch("", R.string.overlay_swatch_auto, Color(0xFF00E5FF)),
        ColorSwatch("#00E5FF", R.string.overlay_swatch_cyan, Color(0xFF00E5FF)),
        ColorSwatch("#22C55E", R.string.overlay_swatch_emerald, Color(0xFF22C55E)),
        ColorSwatch("#3B82F6", R.string.overlay_swatch_cobalt, Color(0xFF3B82F6)),
        ColorSwatch("#A855F7", R.string.overlay_swatch_violet, Color(0xFFA855F7)),
        ColorSwatch("#FF2E93", R.string.overlay_swatch_pink, Color(0xFFFF2E93)),
        ColorSwatch("#EF4444", R.string.overlay_swatch_crimson, Color(0xFFEF4444)),
        ColorSwatch("#F59E0B", R.string.overlay_swatch_amber, Color(0xFFF59E0B)),
        ColorSwatch("#FACC15", R.string.overlay_swatch_gold, Color(0xFFFACC15)),
        ColorSwatch("#F8FAFC", R.string.overlay_swatch_pearl, Color(0xFFF8FAFC)),
    )

    val STICK_STYLES = listOf(
        StyleOption("classic", R.string.overlay_stick_classic),
        StyleOption("neon_ring", R.string.overlay_stick_neon_ring),
        StyleOption("arcade_octo", R.string.overlay_stick_arcade_octo),
        StyleOption("tactile_concave", R.string.overlay_stick_tactile_concave),
        StyleOption("minimal_dot", R.string.overlay_stick_minimal_dot),
    )

    val HOTKEY_STYLES = listOf(
        StyleOption("circle", R.string.overlay_hotkey_circle),
        StyleOption("rounded_square", R.string.overlay_hotkey_rounded_square),
        StyleOption("pill", R.string.overlay_hotkey_pill),
        StyleOption("minimal", R.string.overlay_hotkey_minimal),
    )

    val ICON_CHOICES = listOf(
        IconChoice("", R.string.overlay_icon_text, null),
        IconChoice("bolt", R.string.overlay_icon_bolt, Icons.Filled.Bolt),
        IconChoice("star", R.string.overlay_icon_star, Icons.Filled.Star),
        IconChoice("shield", R.string.overlay_icon_shield, Icons.Filled.Security),
        IconChoice("heart", R.string.overlay_icon_heart, Icons.Filled.Favorite),
        IconChoice("target", R.string.overlay_icon_target, Icons.Filled.GpsFixed),
        IconChoice("gamepad", R.string.overlay_icon_gamepad, Icons.Filled.Gamepad),
        IconChoice("play", R.string.overlay_icon_play, Icons.Filled.PlayArrow),
        IconChoice("flash", R.string.overlay_icon_flash, Icons.Filled.FlashOn),
        IconChoice("history", R.string.overlay_icon_history, Icons.Filled.History),
        IconChoice("ff", R.string.overlay_icon_ff, Icons.Filled.FastForward),
        IconChoice("save", R.string.overlay_icon_save, Icons.Filled.Save),
        IconChoice("load", R.string.overlay_icon_load, Icons.Filled.Upload),
        IconChoice("camera", R.string.overlay_icon_camera, Icons.Filled.CameraAlt),
        IconChoice("menu", R.string.overlay_icon_menu, Icons.Filled.Menu),
        IconChoice("reset", R.string.overlay_icon_reset, Icons.Filled.Refresh),
        IconChoice("bookmark", R.string.overlay_icon_bookmark, Icons.Filled.Bookmark),
        IconChoice("tune", R.string.overlay_icon_tune, Icons.Filled.Tune),
    )

    val TARGET_BUTTONS = listOf(
        TargetButton("A", fixedLabel = "A"),
        TargetButton("B", fixedLabel = "B"),
        TargetButton("X", fixedLabel = "X"),
        TargetButton("Y", fixedLabel = "Y"),
        TargetButton("REWIND", labelRes = R.string.overlay_icon_history),
        TargetButton("FAST_FORWARD", labelRes = R.string.overlay_icon_ff),
        TargetButton("QUICK_SAVE", labelRes = R.string.overlay_icon_save),
        TargetButton("QUICK_LOAD", labelRes = R.string.overlay_icon_load),
        TargetButton("SCREENSHOT", labelRes = R.string.overlay_icon_camera),
        TargetButton("MENU", labelRes = R.string.overlay_icon_menu),
    )

    fun parseColorOrNull(hex: String): Color? {
        if (hex.isBlank()) return null
        return runCatching {
            Color(android.graphics.Color.parseColor(hex.trim()))
        }.getOrNull()
    }

    fun resolveIcon(key: String?): ImageVector? {
        if (key.isNullOrBlank()) return null
        return ICON_CHOICES.firstOrNull { it.key == key }?.icon
    }

    fun resolveHotkeyShape(styleKey: String): Shape = when (styleKey.lowercase()) {
        "rounded_square" -> RoundedCornerShape(10.dp)
        "pill" -> RoundedCornerShape(16.dp)
        "minimal" -> CircleShape
        else -> CircleShape
    }

    fun applyAccentTint(base: GrafxButtonStyle, customAccentHex: String): GrafxButtonStyle {
        val custom = parseColorOrNull(customAccentHex) ?: return base
        return base.copy(
            glow = custom,
            dpadBorder = lerp(base.dpadBorder, custom, 0.55f),
            btnATop = lerp(base.btnATop, custom, 0.38f),
            btnABottom = lerp(base.btnABottom, custom, 0.25f),
        )
    }
}

@Composable
fun OverlayCustomizationSection(
    customAccentHex: String,
    stickStyle: String,
    hotkeyStyle: String,
    buttonIconOverrides: Map<String, String>,
    onAccentChanged: (String) -> Unit,
    onStickStyleChanged: (String) -> Unit,
    onHotkeyStyleChanged: (String) -> Unit,
    onButtonIconChanged: (buttonId: String, iconKey: String) -> Unit,
) {
    val colors = watermelon
    var selectedBtnTarget by remember { mutableStateOf("A") }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. Custom Controls Accent Color
        Text(
            text = stringResource(R.string.overlay_section_accent_color).uppercase(),
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp),) {
            OverlayCustomizationKit.ACCENT_SWATCHES.forEach { sw ->
                val selected = customAccentHex.equals(sw.hex, ignoreCase = true)
                val swLabel = stringResource(sw.labelRes)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (sw.hex.isBlank()) colors.surface2 else sw.color)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) Color.White else colors.line,
                            shape = CircleShape,
                        )
                        .clickable { onAccentChanged(sw.hex) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (sw.hex.isBlank()) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = swLabel,
                            tint = colors.text2,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // 2. Stick Visual Style
        Text(
            text = stringResource(R.string.overlay_section_stick_style).uppercase(),
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp),) {
            OverlayCustomizationKit.STICK_STYLES.forEach { opt ->
                val selected = stickStyle.equals(opt.key, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) colors.green else colors.surface2)
                        .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                        .clickable { onStickStyleChanged(opt.key) }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(opt.labelRes),
                        color = if (selected) Color(0xFF05060A) else colors.text,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }

        // 3. Hotkey Strip Style
        Text(
            text = stringResource(R.string.overlay_section_hotkeys_style).uppercase(),
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp),) {
            OverlayCustomizationKit.HOTKEY_STYLES.forEach { opt ->
                val selected = hotkeyStyle.equals(opt.key, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) colors.green else colors.surface2)
                        .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                        .clickable { onHotkeyStyleChanged(opt.key) }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(opt.labelRes),
                        color = if (selected) Color(0xFF05060A) else colors.text,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }

        // 4. Custom Button & Hotkey Icons
        Text(
            text = stringResource(R.string.overlay_section_button_icons).uppercase(),
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp),) {
            OverlayCustomizationKit.TARGET_BUTTONS.forEach { target ->
                val selected = selectedBtnTarget == target.key
                val hasCustom = !buttonIconOverrides[target.key].isNullOrBlank()
                val btnLbl = target.fixedLabel ?: target.labelRes?.let { stringResource(it) } ?: target.key
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) colors.greenDim else colors.surface2)
                        .border(
                            1.dp,
                            if (selected) colors.green else if (hasCustom) colors.green.copy(alpha = 0.5f) else colors.line,
                            RoundedCornerShape(8.dp),
                        )
                        .clickable { selectedBtnTarget = target.key }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (hasCustom) "$btnLbl *" else btnLbl,
                        color = if (selected) colors.green else colors.text,
                        fontFamily = WatermelonMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        val activeIconKey = buttonIconOverrides[selectedBtnTarget].orEmpty()
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp),) {
            OverlayCustomizationKit.ICON_CHOICES.forEach { choice ->
                val selected = activeIconKey == choice.key
                val choiceLabel = stringResource(choice.labelRes)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) colors.green else colors.surface2)
                        .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(9.dp))
                        .clickable { onButtonIconChanged(selectedBtnTarget, choice.key) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (choice.icon != null) {
                        Icon(
                            imageVector = choice.icon,
                            contentDescription = choiceLabel,
                            tint = if (selected) Color(0xFF05060A) else colors.text,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Text(
                            text = "Aa",
                            color = if (selected) Color(0xFF05060A) else colors.text,
                            fontFamily = WatermelonMono,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
