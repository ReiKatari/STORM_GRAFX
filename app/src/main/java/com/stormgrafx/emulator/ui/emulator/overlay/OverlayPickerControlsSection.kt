package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.RightStickMode
import com.stormgrafx.emulator.model.SystemOverlayProfile
import com.stormgrafx.emulator.ui.common.StormDsSwitch
import com.stormgrafx.emulator.ui.theme.Theme
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon

@Composable
internal fun OverlayPickerControlsSection(
    activeTab: ConsoleSystem,
    profile: SystemOverlayProfile,
) {
    val colors = watermelon

    // Flexible Controls Customization: Accent Color, Stick Style, Hotkey Style & Button Icons
    OverlayCustomizationSection(
        customAccentHex = profile.customAccentColorHex,
        stickStyle = profile.stickStyle,
        hotkeyStyle = profile.hotkeyStyle,
        buttonIconOverrides = profile.buttonIconOverrides,
        onAccentChanged = { hex -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(customAccentColorHex = hex) } },
        onStickStyleChanged = { sk -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(stickStyle = sk) } },
        onHotkeyStyleChanged = { hk -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(hotkeyStyle = hk) } },
        onButtonIconChanged = { btnId, iconKey ->
            GrafxPrefs.updateOverlayProfile(activeTab) { p ->
                val next = p.buttonIconOverrides.toMutableMap()
                if (iconKey.isBlank()) next.remove(btnId) else next[btnId] = iconKey
                p.copy(buttonIconOverrides = next)
            }
        },
    )

    // Sliders & Toggles
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.overlay_opacity), color = colors.text, fontSize = 13.sp)
        Text("${profile.opacityPercent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp)
    }
    Slider(
        value = profile.opacityPercent.toFloat(),
        onValueChange = { v -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(opacityPercent = v.toInt().coerceIn(20, 100)) } },
        valueRange = 20f..100f,
        colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green, inactiveTrackColor = colors.surface3),
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.overlay_scale), color = colors.text, fontSize = 13.sp)
        Text("${profile.scalePercent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp)
    }
    Slider(
        value = profile.scalePercent.toFloat(),
        onValueChange = { v -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(scalePercent = v.toInt().coerceIn(70, 140)) } },
        valueRange = 70f..140f,
        colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green, inactiveTrackColor = colors.surface3),
    )

    // Left Control Selector (Arcade: 8-Way Lever <-> Floating Stick; Console/PC: D-Pad / Virtual Stick / Floating Stick)
    Text(
        stringResource(R.string.overlay_left_ctrl_mode_title),
        color = colors.text2,
        fontFamily = WatermelonMono,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
    )
    val leftModes = if (activeTab.isArcadeSystem) {
        listOf(
            1 to R.string.overlay_left_ctrl_arcade_lever,
            2 to R.string.overlay_left_ctrl_floating,
        )
    } else {
        listOf(
            0 to R.string.overlay_left_ctrl_dpad,
            1 to R.string.overlay_left_ctrl_stick,
            2 to R.string.overlay_left_ctrl_floating,
        )
    }
    val activeLeftMode = profile.effectiveLeftControlMode(activeTab.isArcadeSystem)
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
    ) {
        leftModes.forEach { (modeIdx, labelRes) ->
            val selected = activeLeftMode == modeIdx
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) colors.green else colors.surface2)
                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                    .clickable {
                        GrafxPrefs.updateOverlayProfile(activeTab) {
                            it.copy(leftControlMode = modeIdx, useAnalogStick = (modeIdx != 0))
                        }
                    }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(labelRes),
                    color = if (selected) Color(0xFF05060A) else colors.text,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    softWrap = true,
                )
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.overlay_left_handed_mode), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        StormDsSwitch(
            checked = profile.leftHandedMode,
            onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(leftHandedMode = c) } },
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.overlay_separate_ab), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        StormDsSwitch(
            checked = profile.separateFaceButtons,
            onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(separateFaceButtons = c) } },
        )
    }

    if (!profile.separateFaceButtons) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.overlay_ab_spacing), color = colors.text, fontSize = 13.sp)
            Text("${profile.buttonSpacingPercent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp)
        }
        Slider(
            value = profile.buttonSpacingPercent.toFloat(),
            onValueChange = { v -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(buttonSpacingPercent = v.toInt().coerceIn(100, 180)) } },
            valueRange = 100f..180f,
            colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green, inactiveTrackColor = colors.surface3),
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.overlay_haptics), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        StormDsSwitch(
            checked = profile.hapticsEnabled,
            onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(hapticsEnabled = c) } },
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.overlay_shoulders), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        StormDsSwitch(
            checked = profile.showSixButtons,
            onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(showSixButtons = c) } },
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.overlay_turbo_switches), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        StormDsSwitch(
            checked = profile.showTurboSwitches,
            onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(showTurboSwitches = c) } },
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.overlay_quick_strip), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        StormDsSwitch(
            checked = profile.showQuickStrip,
            onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(showQuickStrip = c) } },
        )
    }

    if (profile.showQuickStrip) {
        Text(stringResource(R.string.quick_buttons_section), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.qbtn_menu), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                StormDsSwitch(checked = profile.showMenuBtn, onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(showMenuBtn = c) } })
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.qbtn_rewind), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                StormDsSwitch(checked = profile.showRewindBtn, onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(showRewindBtn = c) } })
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.qbtn_ff), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                StormDsSwitch(checked = profile.showFastForwardBtn, onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(showFastForwardBtn = c) } })
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.qbtn_qsave), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                StormDsSwitch(checked = profile.showQuickSaveBtn, onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(showQuickSaveBtn = c) } })
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.qbtn_qload), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                StormDsSwitch(checked = profile.showQuickLoadBtn, onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(showQuickLoadBtn = c) } })
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.overlay_show_screenshot_btn), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                StormDsSwitch(checked = profile.showScreenshotBtn, onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(showScreenshotBtn = c) } })
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.overlay_show_keyboard_btn), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
            StormDsSwitch(checked = profile.showKeyboardBtn, onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(showKeyboardBtn = c) } })
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.overlay_show_media_btn), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
            StormDsSwitch(checked = profile.showMediaBtn, onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(showMediaBtn = c) } })
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.overlay_show_six_btn_toggle), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
            StormDsSwitch(checked = profile.showSixBtnToggle, onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(showSixBtnToggle = c) } })
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.overlay_show_mouse_toggle), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
            StormDsSwitch(checked = profile.showMouseToggle, onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(showMouseToggle = c) } })
        }
    }

    // Virtual Right Stick toggle & Right Stick Mode selector
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(stringResource(R.string.right_stick_show), color = colors.text, fontSize = 13.sp)
            Text(stringResource(R.string.right_stick_show_sub), color = colors.text2, fontSize = 10.5.sp)
        }
        StormDsSwitch(
            checked = profile.showRightStick,
            onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(showRightStick = c) } },
        )
    }

    Text(stringResource(R.string.right_stick_mode_title), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RightStickMode.entries.chunked(2).forEach { pair ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
            ) {
                pair.forEach { mode ->
                    val selected = profile.rightStickMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.green else colors.surface2)
                            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                            .clickable {
                                GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(rightStickMode = mode) }
                            }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(mode.labelRes()),
                            color = if (selected) Color(0xFF05060A) else colors.text,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            softWrap = true,
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }

    // Per-System UI Theme selector across all 13 NEC systems
    Text(stringResource(R.string.overlay_system_theme_fmt, activeTab.label), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    val themeChoices = listOf("" to stringResource(R.string.theme_follow_app)) + Theme.entries.map { it.preferenceValue to it.displayName }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        themeChoices.chunked(2).forEach { pair ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
            ) {
                pair.forEach { (key, label) ->
                    val selected = profile.uiThemeKey == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.green else colors.surface2)
                            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                            .clickable { GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(uiThemeKey = key) } }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color(0xFF05060A) else colors.text,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            softWrap = true,
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
