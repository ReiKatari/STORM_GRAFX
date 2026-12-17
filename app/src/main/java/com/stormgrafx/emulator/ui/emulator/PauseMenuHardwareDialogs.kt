package com.stormgrafx.emulator.ui.emulator

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Speed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BiosRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.BiosStatusKind
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.ui.common.StormChoiceOption
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCard
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCategory
import com.stormgrafx.emulator.ui.common.StormDsSwitch
import com.stormgrafx.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormgrafx.emulator.ui.common.StormPreferenceCardRow
import com.stormgrafx.emulator.ui.common.StormSettingsChoiceDialog
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.watermelon
import ru.stormgames.grafx.NativeCore

@Composable
internal fun NecHardwareDialog(
    system: ConsoleSystem,
    rightStickMode: Int,
    necMouseEnabled: Boolean,
    onRightStickModeChanged: (Int) -> Unit,
    onToggleNecMouse: (Boolean) -> Unit,
    onConfigApplied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = GrafxPrefs.coreConfigState.value
    val biosInfo = remember(system) { BiosRepository.inspectSystem(context, system) }

    val pc88Models = listOf(
        0 to "N88 V2 (8 MHz)",
        1 to "N88 V1H",
        2 to "N88 V1S",
        3 to "N (PC-8001)",
    )
    val pc98Clocks = listOf(10, 20, 25, 33, 66, 100)
    val rightStickModes = listOf(
        Triple(0, R.string.nec_hw_right_stick_off, R.string.right_stick_mode_off_desc),
        Triple(1, R.string.nec_hw_right_stick_dpad, R.string.right_stick_mode_dpad_mirror_desc),
        Triple(2, R.string.nec_hw_right_stick_mouse, R.string.right_stick_mode_nec_mouse_desc),
        Triple(3, R.string.nec_hw_right_stick_turbo, R.string.right_stick_mode_face_buttons_desc),
    )

        var showRightStickChoice by remember { mutableStateOf(false) }
        var showPc88ModelChoice by remember { mutableStateOf(false) }
        var showPc98ClockChoice by remember { mutableStateOf(false) }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.sys_cat_nec_hardware),
        subtitle = system.fullName,
        icon = Icons.Filled.DeveloperBoard,
        maxWidth = 640.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(vertical = 10.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StormDsSwitchPreferenceCard(
                title = stringResource(R.string.sys_six_button_pad),
                checked = cfg.sixButtonPad,
                icon = Icons.Filled.Gamepad,
                onCheckedChange = { checked ->
                    GrafxPrefs.updateCoreConfig { it.copy(sixButtonPad = checked) }
                    onConfigApplied()
                },
            )

            StormDsSwitchPreferenceCard(
                title = stringResource(R.string.sys_arcade_card),
                checked = cfg.arcadeCardEnabled,
                icon = Icons.Filled.Memory,
                onCheckedChange = { checked ->
                    GrafxPrefs.updateCoreConfig { it.copy(arcadeCardEnabled = checked) }
                    onConfigApplied()
                },
            )

            StormDsSwitchPreferenceCard(
                title = stringResource(R.string.nec_hw_mouse_enable),
                summary = stringResource(R.string.nec_hw_mouse_enable_sub),
                checked = necMouseEnabled,
                icon = Icons.Filled.Mouse,
                onCheckedChange = { checked ->
                    onToggleNecMouse(checked)
                },
            )

            if (system.isComputer || necMouseEnabled) {
                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.set_touch_mouse_crosshair),
                    summary = stringResource(R.string.set_touch_mouse_crosshair_sub),
                    checked = cfg.showTouchMouseCrosshair,
                    icon = Icons.Filled.Mouse,
                    onCheckedChange = { checked ->
                        GrafxPrefs.updateCoreConfig { it.copy(showTouchMouseCrosshair = checked) }
                    },
                )
            }

            val activeStickRes = rightStickModes.firstOrNull { it.first == rightStickMode }?.second
                ?: R.string.nec_hw_right_stick_off
            StormPreferenceCardRow(
                title = stringResource(R.string.nec_hw_right_stick_mode),
                valuePill = stringResource(activeStickRes),
                leadingIcon = Icons.Filled.Gamepad,
                modifier = Modifier.padding(horizontal = 16.dp),
                onClick = { showRightStickChoice = true },
            )

            StormDsPreferenceCategory(title = system.label)

            val activePc88Label = pc88Models.firstOrNull { it.first == cfg.pc88Model }?.second
                ?: pc88Models.first().second
            StormPreferenceCardRow(
                title = stringResource(R.string.sys_pc88_model),
                valuePill = activePc88Label,
                leadingIcon = Icons.Filled.Memory,
                modifier = Modifier.padding(horizontal = 16.dp),
                onClick = { showPc88ModelChoice = true },
            )

            StormPreferenceCardRow(
                title = stringResource(R.string.sys_pc98_cpu_clock),
                valuePill = "${cfg.pc98CpuClockMhz} MHz",
                leadingIcon = Icons.Filled.Speed,
                modifier = Modifier.padding(horizontal = 16.dp),
                onClick = { showPc98ClockChoice = true },
            )

            if (system == ConsoleSystem.PC9801 || system == ConsoleSystem.PC9821) {
                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.nec_pc98_kbd_layout),
                    summary = stringResource(if (cfg.pc98KeyboardUs) R.string.nec_pc98_kbd_us else R.string.nec_pc98_kbd_jp),
                    checked = cfg.pc98KeyboardUs,
                    icon = Icons.Filled.Keyboard,
                    onCheckedChange = { usLayout ->
                        GrafxPrefs.updateCoreConfig { it.copy(pc98KeyboardUs = usLayout) }
                        onConfigApplied()
                    },
                )
            }


            StormDsPreferenceCategory(title = stringResource(R.string.sys_cat_bios))

            val (biosBadgeRes, biosDescRes, biosColor) = when (biosInfo.status) {
                BiosStatusKind.NOT_REQUIRED -> Triple(R.string.bios_badge_ok, R.string.nec_hw_bios_not_required, colors.green)
                BiosStatusKind.VERIFIED_REAL -> Triple(R.string.bios_badge_ok, R.string.nec_hw_bios_ready, colors.green)
                BiosStatusKind.BUILTIN_COMPATIBLE -> Triple(R.string.bios_badge_optional, R.string.nec_hw_bios_builtin, Color(0xFF38BDF8))
                BiosStatusKind.MISSING_REQUIRED -> Triple(R.string.bios_badge_required, R.string.nec_hw_bios_missing, colors.red)
            }
            val biosSummary = buildString {
                append(stringResource(biosDescRes))
                if (biosInfo.foundFiles.isNotEmpty()) {
                    append(" • ")
                    append(biosInfo.foundFiles.joinToString(", "))
                } else if (biosInfo.expectedFiles.isNotEmpty()) {
                    append(" • ")
                    append(biosInfo.expectedFiles.joinToString(", "))
                }
            }
            StormDsPreferenceCard(
                title = stringResource(R.string.nec_hw_bios_status),
                summary = biosSummary,
                icon = Icons.Filled.DeveloperBoard,
                iconTint = biosColor,
                trailing = {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(biosColor.copy(alpha = 0.16f))
                            .border(1.dp, biosColor.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = stringResource(biosBadgeRes),
                            color = biosColor,
                            fontFamily = Manrope,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                },
            )
        }
    }

    if (showRightStickChoice) {
        val selIdx = rightStickModes.indexOfFirst { it.first == rightStickMode }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.nec_hw_right_stick_mode),
            icon = Icons.Filled.Gamepad,
            options = rightStickModes.map { (_, resId, descRes) ->
                StormChoiceOption(title = stringResource(resId), subtitle = stringResource(descRes))
            },
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = rightStickModes.getOrElse(idx) { rightStickModes.first() }.first
                onRightStickModeChanged(chosen)
            },
            onDismiss = { showRightStickChoice = false },
        )
    }

    if (showPc88ModelChoice) {
        val selIdx = pc88Models.indexOfFirst { it.first == cfg.pc88Model }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_pc88_model),
            icon = Icons.Filled.Memory,
            options = pc88Models.map { (_, label) -> StormChoiceOption(title = label) },
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = pc88Models.getOrElse(idx) { pc88Models.first() }.first
                GrafxPrefs.updateCoreConfig { it.copy(pc88Model = chosen) }
                onConfigApplied()
            },
            onDismiss = { showPc88ModelChoice = false },
        )
    }

    if (showPc98ClockChoice) {
        val selIdx = pc98Clocks.indexOf(cfg.pc98CpuClockMhz).let { if (it >= 0) it else 2 }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_pc98_cpu_clock),
            icon = Icons.Filled.Speed,
            options = pc98Clocks.map { mhz -> StormChoiceOption(title = "$mhz MHz") },
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = pc98Clocks.getOrElse(idx) { 25 }
                GrafxPrefs.updateCoreConfig { it.copy(pc98CpuClockMhz = chosen) }
                onConfigApplied()
            },
            onDismiss = { showPc98ClockChoice = false },
        )
    }
}
