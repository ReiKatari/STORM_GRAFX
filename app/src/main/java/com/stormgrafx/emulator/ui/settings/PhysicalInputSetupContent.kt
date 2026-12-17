package com.stormgrafx.emulator.ui.settings

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Usb
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.PhysicalAction
import com.stormgrafx.emulator.model.PlayerPortRouter
import com.stormgrafx.emulator.ui.emulator.overlay.ButtonThemeManager
import com.stormgrafx.emulator.ui.emulator.overlay.GrafxButtonStyle
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon



internal val CONSOLE_ACTIONS = listOf(
    PhysicalAction.UP,
    PhysicalAction.DOWN,
    PhysicalAction.LEFT,
    PhysicalAction.RIGHT,
    PhysicalAction.BTN_I,
    PhysicalAction.BTN_II,
    PhysicalAction.BTN_III,
    PhysicalAction.BTN_IV,
    PhysicalAction.BTN_V,
    PhysicalAction.BTN_VI,
    PhysicalAction.RUN,
    PhysicalAction.SELECT,
)

internal val HOTKEY_ACTIONS = listOf(
    PhysicalAction.FAST_FORWARD,
    PhysicalAction.HOLD_FAST_FORWARD,
    PhysicalAction.REWIND,
    PhysicalAction.QUICK_SAVE,
    PhysicalAction.QUICK_LOAD,
    PhysicalAction.TRANSLATE,
    PhysicalAction.TOGGLE_KEYBOARD,
    PhysicalAction.OPEN_MENU,
)

@Composable
fun PhysicalInputSetupContent(
    awaitingBinding: Pair<Int, PhysicalAction>?,
    initialPlayerPort: Int = 0,
    onStartBind: (Int, PhysicalAction) -> Unit,
    onCancelBind: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }
    var deviceTick by remember { mutableIntStateOf(0) }
    var selectedPlayerPort by remember(initialPlayerPort) { mutableIntStateOf(awaitingBinding?.first ?: initialPlayerPort.coerceIn(0, 4)) }
    val awaitingAction = awaitingBinding?.takeIf { it.first == selectedPlayerPort }?.second ?: awaitingBinding?.second
    val coreCfg = GrafxPrefs.coreConfigState.value
    val activeProfile = GrafxPrefs.getOverlayProfile(ConsoleSystem.TG16)
    val activeStyle = remember(activeProfile.buttonStyle) {
        ButtonThemeManager.resolve(activeProfile.buttonStyle, ConsoleSystem.TG16)
    }
    val p1Cyan = Color(0xFF00E5FF)
    val p2Emerald = Color(0xFF10B981)
    val selectedAccent = if (selectedPlayerPort == 0) p1Cyan else p2Emerald

    DisposableEffect(context) {
        val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) { deviceTick++ }
            override fun onInputDeviceRemoved(deviceId: Int) { deviceTick++ }
            override fun onInputDeviceChanged(deviceId: Int) { deviceTick++ }
        }
        im?.registerInputDeviceListener(listener, null)
        onDispose { runCatching { im?.unregisterInputDeviceListener(listener) } }
    }

    val connectedPads = remember(deviceTick) {
        runCatching {
            InputDevice.getDeviceIds().toList().mapNotNull { id ->
                val d = InputDevice.getDevice(id) ?: return@mapNotNull null
                if (d.isVirtual) return@mapNotNull null
                val nameLower = d.name.lowercase()
                if (nameLower.contains("fingerprint") || nameLower.contains("uinput") ||
                    nameLower.contains("touch") || nameLower.contains("sensor")
                ) {
                    return@mapNotNull null
                }
                val src = d.sources
                val isPad = ((src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) ||
                    ((src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK)
                val hasGamepadKeysOrAxes = d.hasKeys(
                    KeyEvent.KEYCODE_BUTTON_A,
                    KeyEvent.KEYCODE_BUTTON_B,
                    KeyEvent.KEYCODE_BUTTON_START,
                ).any { it } || d.motionRanges.any {
                    it.axis == android.view.MotionEvent.AXIS_X || it.axis == android.view.MotionEvent.AXIS_Y
                }
                if (!isPad || !hasGamepadKeysOrAxes) {
                    return@mapNotNull null
                }
                val isExternal = d.isExternal
                Triple(id, d.name.ifBlank { "Gamepad #$id" }, isExternal)
            }
        }.getOrDefault(emptyList())
    }

    val keyMapRev = GrafxPrefs.keyMapRevisionState.intValue
    val activeActions = remember { CONSOLE_ACTIONS + HOTKEY_ACTIONS }
    val mappedCount = remember(refreshTick, awaitingBinding, keyMapRev, selectedPlayerPort) {
        activeActions.count { GrafxPrefs.getKeyCodeForAction(selectedPlayerPort, it) != 0 }
    }
    val storedDeadzone = remember(selectedPlayerPort, keyMapRev, refreshTick) {
        GrafxPrefs.getGamepadDeadzonePercent(selectedPlayerPort)
    }
    var deadzoneSlider by remember(selectedPlayerPort, storedDeadzone) {
        mutableFloatStateOf(storedDeadzone.toFloat())
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Pulsing listening banner when binding a key
        if (awaitingAction != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.greenDim)
                    .border(1.5.dp, colors.green, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                ConsoleButtonCap3D(
                    action = awaitingAction,
                    style = activeStyle,
                    size = 38.dp,
                    isHighlighted = true,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val portTag = "${(awaitingBinding?.first ?: selectedPlayerPort) + 1}P"
                    Text(
                        text = "$portTag ${actionLabel(awaitingAction)}: ${stringResource(R.string.input_press_any)}",
                        color = colors.green,
                        fontFamily = SpaceGrotesk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.input_waiting_sub),
                        color = colors.text2,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                        .clickable(onClick = onCancelBind)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(stringResource(R.string.cancel), color = colors.text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Stylized Player 1 (Cyan) & Player 2 (Emerald) Controller Cards + Swap P1 <-> P2
        PlayerPortsStatusSection(
            connectedPads = connectedPads,
            swapPlayersP1P2 = coreCfg.swapPlayersP1P2,
            selectedPlayerPort = selectedPlayerPort,
            onSelectPlayerPort = { selectedPlayerPort = it },
            onToggleSwap = {
                GrafxPrefs.updateCoreConfig { it.copy(swapPlayersP1P2 = !it.swapPlayersP1P2) }
            },
        )

        // Player 1 / Player 2 Settings Tab Strip + Analog Deadzone Slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                0 to (stringResource(R.string.player_1) to p1Cyan),
                1 to (stringResource(R.string.player_2) to p2Emerald),
            ).forEach { (port, labelAndAccent) ->
                val (label, accent) = labelAndAccent
                val active = selectedPlayerPort == port
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (active) accent.copy(alpha = 0.18f) else colors.surface2)
                        .border(1.2.dp, if (active) accent else colors.line, RoundedCornerShape(11.dp))
                        .clickable { selectedPlayerPort = port }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "$label (${port + 1}P)",
                        color = if (active) accent else colors.text2,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface2)
                .border(1.dp, selectedAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${stringResource(R.string.gamepad_deadzone_title)} (${selectedPlayerPort + 1}P)",
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${deadzoneSlider.roundToInt()}%",
                    color = selectedAccent,
                    fontFamily = WatermelonMono,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Slider(
                value = deadzoneSlider,
                onValueChange = { deadzoneSlider = it },
                onValueChangeFinished = {
                    GrafxPrefs.setGamepadDeadzonePercent(selectedPlayerPort, deadzoneSlider.roundToInt())
                    refreshTick++
                },
                valueRange = 5f..50f,
                colors = SliderDefaults.colors(
                    thumbColor = selectedAccent,
                    activeTrackColor = selectedAccent,
                    inactiveTrackColor = colors.switchOff,
                ),
                modifier = Modifier.fillMaxWidth().height(30.dp),
            )
        }

        // 3D Summary Card (I, II, III, IV Mini 3D Caps + Mapped Count + Auto-Map / Clear All)
        InputSummaryCard3D(
            mappedCount = mappedCount,
            totalCount = activeActions.size,
            style = activeStyle,
            onAutoMap = {
                GrafxPrefs.resetKeyMappings(selectedPlayerPort)
                refreshTick++
            },
            onClearAll = {
                GrafxPrefs.clearAllKeyMappings(selectedPlayerPort)
                refreshTick++
            },
        )

        // Section 1: Console Buttons (D-Pad, I-VI, Run, Select)
        InputSectionHeader(
            title = "${stringResource(R.string.input_group_console)} (${selectedPlayerPort + 1}P)",
            icon = Icons.Filled.SportsEsports,
            accent = selectedAccent,
        )
        CONSOLE_ACTIONS.forEach { action ->
            val keyCode = remember(refreshTick, awaitingBinding, keyMapRev, selectedPlayerPort) {
                GrafxPrefs.getKeyCodeForAction(selectedPlayerPort, action)
            }
            InputRow3D(
                action = action,
                keyCode = keyCode,
                style = activeStyle,
                isBeingConfigured = awaitingBinding?.first == selectedPlayerPort && awaitingBinding.second == action,
                onClick = { onStartBind(selectedPlayerPort, action) },
                onClearClick = {
                    GrafxPrefs.clearKeyCodeForAction(selectedPlayerPort, action)
                    refreshTick++
                },
            )
        }

        Spacer(Modifier.height(4.dp))

        // Section 2: Hotkeys & NEC Keyboard
        InputSectionHeader(
            title = "${stringResource(R.string.input_group_hotkeys)} (${selectedPlayerPort + 1}P)",
            icon = Icons.Filled.Bolt,
            accent = colors.green,
        )
        HOTKEY_ACTIONS.forEach { action ->
            val keyCode = remember(refreshTick, awaitingBinding, keyMapRev, selectedPlayerPort) {
                GrafxPrefs.getKeyCodeForAction(selectedPlayerPort, action)
            }
            InputRow3D(
                action = action,
                keyCode = keyCode,
                style = activeStyle,
                isBeingConfigured = awaitingBinding?.first == selectedPlayerPort && awaitingBinding.second == action,
                onClick = { onStartBind(selectedPlayerPort, action) },
                onClearClick = {
                    GrafxPrefs.clearKeyCodeForAction(selectedPlayerPort, action)
                    refreshTick++
                },
            )
        }
    }
}

@Composable
internal fun InputSummaryCard3D(
    mappedCount: Int,
    totalCount: Int,
    style: GrafxButtonStyle,
    onAutoMap: () -> Unit,
    onClearAll: () -> Unit,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.14f))
            .padding(bottom = 3.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(colors.surface2, colors.surface)))
                .border(1.2.dp, style.glow.copy(alpha = 0.45f), shape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Mini3DCap("I", style.btnATop to style.btnABottom, style.glow)
                    Mini3DCap("II", style.btnBTop to style.btnBBottom, style.glow)
                    Mini3DCap("III", style.shoulderTop to style.shoulderBottom, style.glow)
                    Mini3DCap("IV", style.shoulderTop to style.shoulderBottom, style.glow)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ctrl_gamepad),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.greenDim)
                            .border(1.dp, colors.green.copy(alpha = 0.40f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.input_mapped_count_fmt, mappedCount, totalCount),
                            color = colors.green,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Elevated3DActionButton(
                    label = stringResource(R.string.input_auto_map),
                    icon = Icons.Filled.AutoFixHigh,
                    accent = colors.green,
                    onClick = onAutoMap,
                    modifier = Modifier.weight(1f),
                )
                Elevated3DActionButton(
                    label = stringResource(R.string.input_clear_all),
                    icon = Icons.Filled.DeleteOutline,
                    accent = colors.red,
                    onClick = onClearAll,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun Elevated3DActionButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(accent.copy(alpha = if (colors.isDark) 0.25f else 0.16f))
            .padding(bottom = 2.5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.18f), colors.surface2)))
                .border(1.1.dp, accent.copy(alpha = 0.55f), shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun Mini3DCap(
    letter: String,
    capColors: Pair<Color, Color>,
    borderGlow: Color,
) {
    val labelColor = if (capColors.first.luminance() > 0.62f) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    Box(
        modifier = Modifier
            .size(25.dp)
            .clip(CircleShape)
            .background(capColors.second.copy(alpha = 0.78f))
            .padding(bottom = 1.5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(capColors.first, capColors.second)))
                .border(1.2.dp, borderGlow.copy(alpha = 0.85f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.75f)
                    .fillMaxHeight(0.42f)
                    .padding(top = 1.5.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.Transparent))),
            )
            Text(
                text = letter,
                color = labelColor,
                fontFamily = SpaceGrotesk,
                fontSize = when {
                    letter.length >= 3 -> 8.5.sp
                    letter.length == 2 -> 9.5.sp
                    else -> 10.5.sp
                },
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun InputSectionHeader(
    title: String,
    icon: ImageVector,
    accent: Color,
) {
    val colors = watermelon
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(accent.copy(alpha = 0.18f))
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(7.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
        }
        Text(
            text = title,
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.45f), Color.Transparent))),
        )
    }
}

internal data class CapSpec(
    val colors: Pair<Color, Color>,
    val shape: Shape,
    val textLabel: String?,
    val icon: ImageVector?,
    val isFace: Boolean = false,
)

@Composable
internal fun ConsoleButtonCap3D(
    action: PhysicalAction,
    style: GrafxButtonStyle,
    size: Dp,
    isHighlighted: Boolean = false,
) {
    val colors = watermelon
    val neutralTop = if (colors.isDark) Color(0xFF334155) else Color(0xFFE2E8F0)
    val neutralBot = if (colors.isDark) Color(0xFF1E293B) else Color(0xFFCBD5E1)
    val shoulderTop = style.shoulderTop
    val shoulderBot = style.shoulderBottom

    val spec = when (action) {
        PhysicalAction.BTN_I -> CapSpec(style.btnATop to style.btnABottom, CircleShape, "I", null, isFace = true)
        PhysicalAction.BTN_II -> CapSpec(style.btnBTop to style.btnBBottom, CircleShape, "II", null, isFace = true)
        PhysicalAction.UP -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), null, Icons.Filled.KeyboardArrowUp)
        PhysicalAction.DOWN -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), null, Icons.Filled.KeyboardArrowDown)
        PhysicalAction.LEFT -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), null, Icons.Filled.KeyboardArrowLeft)
        PhysicalAction.RIGHT -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), null, Icons.Filled.KeyboardArrowRight)
        PhysicalAction.BTN_III -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(10.dp), "III", null)
        PhysicalAction.BTN_IV -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(10.dp), "IV", null)
        PhysicalAction.BTN_V -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(10.dp), "V", null)
        PhysicalAction.BTN_VI -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(10.dp), "VI", null)
        PhysicalAction.RUN -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), "RUN", null)
        PhysicalAction.SELECT -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), "SEL", null)
        PhysicalAction.FAST_FORWARD -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.FastForward)
        PhysicalAction.HOLD_FAST_FORWARD -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), "FF+", null)
        PhysicalAction.REWIND -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.FastRewind)
        PhysicalAction.QUICK_SAVE -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.Save)
        PhysicalAction.QUICK_LOAD -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.FolderOpen)
        PhysicalAction.TOGGLE_KEYBOARD -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), "KBD", null)
        PhysicalAction.OPEN_MENU -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.Menu)
        PhysicalAction.TRANSLATE -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), "TRN", null)
    }

    val isConsole = action in CONSOLE_ACTIONS
    val rimColor = when {
        isHighlighted -> colors.green
        spec.isFace -> style.glow.copy(alpha = 0.88f)
        isConsole -> style.glow.copy(alpha = 0.50f)
        else -> colors.green.copy(alpha = 0.45f)
    }
    val fgColor = when {
        spec.isFace || isConsole -> if (spec.colors.first.luminance() > 0.62f) Color(0xFF0F172A) else Color(0xFFF8FAFC)
        else -> colors.green
    }

    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        if (spec.isFace || isHighlighted) {
            val glowColor = if (isHighlighted) colors.green else style.glow
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.radialGradient(listOf(glowColor.copy(alpha = 0.34f), Color.Transparent)), spec.shape),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
                .clip(spec.shape)
                .background(spec.colors.second.copy(alpha = 0.85f))
                .padding(bottom = 2.5.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(spec.shape)
                    .background(Brush.verticalGradient(listOf(spec.colors.first, spec.colors.second)))
                    .border(if (isHighlighted) 1.8.dp else 1.2.dp, rimColor, spec.shape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(0.78f)
                        .fillMaxHeight(0.45f)
                        .padding(top = 2.dp)
                        .clip(spec.shape)
                        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f), Color.Transparent))),
                )
                if (spec.textLabel != null) {
                    Text(
                        text = spec.textLabel,
                        color = fgColor,
                        fontFamily = SpaceGrotesk,
                        fontSize = when {
                            spec.textLabel.length >= 3 -> 9.5.sp
                            spec.textLabel.length == 2 -> 11.5.sp
                            else -> 14.sp
                        },
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                } else if (spec.icon != null) {
                    Icon(spec.icon, contentDescription = null, tint = fgColor, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun PlayerPortsStatusSection(
    connectedPads: List<Triple<Int, String, Boolean>>,
    swapPlayersP1P2: Boolean,
    selectedPlayerPort: Int,
    onSelectPlayerPort: (Int) -> Unit,
    onToggleSwap: () -> Unit,
) {
    val colors = watermelon
    val p1Cyan = Color(0xFF00E5FF)
    val p2Emerald = Color(0xFF10B981)

    val p1Device = connectedPads.withIndex().firstOrNull { (idx, _) ->
        PlayerPortRouter.resolvePhysicalPort(idx, swapPlayersP1P2) == 0
    }?.value
    val p2Device = connectedPads.withIndex().firstOrNull { (idx, _) ->
        PlayerPortRouter.resolvePhysicalPort(idx, swapPlayersP1P2) == 1
    }?.value

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PlayerPortCard(
                playerLabel = stringResource(R.string.player_1),
                portTag = "1P",
                deviceName = p1Device?.second ?: stringResource(R.string.gamepad_port_waiting),
                connected = p1Device != null,
                isExternal = p1Device?.third == true,
                accent = p1Cyan,
                modifier = Modifier.weight(1f).clickable { onSelectPlayerPort(0) },
            )
            PlayerPortCard(
                playerLabel = stringResource(R.string.player_2),
                portTag = "2P",
                deviceName = p2Device?.second ?: stringResource(R.string.gamepad_port_waiting),
                connected = p2Device != null,
                isExternal = p2Device?.third == true,
                accent = p2Emerald,
                modifier = Modifier.weight(1f).clickable { onSelectPlayerPort(1) },
            )
        }

        // One-tap Swap Player 1 <-> Player 2
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (swapPlayersP1P2) p2Emerald.copy(alpha = 0.16f) else colors.surface2)
                .border(
                    width = 1.dp,
                    color = if (swapPlayersP1P2) p2Emerald.copy(alpha = 0.7f) else p1Cyan.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                )
                .clickable(onClick = onToggleSwap)
                .padding(horizontal = 14.dp, vertical = 9.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.SwapHoriz,
                contentDescription = null,
                tint = if (swapPlayersP1P2) p2Emerald else p1Cyan,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.gamepad_swap_p1_p2),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (connectedPads.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = stringResource(R.string.gamepad_connected_devices_title),
                    color = colors.text2,
                    fontFamily = WatermelonMono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
                connectedPads.forEachIndexed { idx, (_, name, isExternal) ->
                    val assignedPort = PlayerPortRouter.resolvePhysicalPort(idx, swapPlayersP1P2)
                    val badgeAccent = when (assignedPort) {
                        0 -> p1Cyan
                        1 -> p2Emerald
                        else -> colors.text2
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = if (isExternal) Icons.Filled.Bluetooth else Icons.Filled.Usb,
                            contentDescription = null,
                            tint = badgeAccent,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = name,
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(badgeAccent.copy(alpha = 0.16f))
                                .border(0.8.dp, badgeAccent.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "${assignedPort + 1}P",
                                color = badgeAccent,
                                fontFamily = WatermelonMono,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerPortCard(
    playerLabel: String,
    portTag: String,
    deviceName: String,
    connected: Boolean,
    isExternal: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (connected) accent.copy(alpha = 0.11f) else colors.surface2)
            .border(1.2.dp, if (connected) accent.copy(alpha = 0.72f) else colors.line, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = Icons.Filled.Gamepad,
                    contentDescription = null,
                    tint = if (connected) accent else colors.text3,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = playerLabel,
                    color = if (connected) colors.text else colors.text2,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent.copy(alpha = 0.18f))
                    .border(0.8.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            ) {
                Text(
                    text = portTag,
                    color = accent,
                    fontFamily = WatermelonMono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (connected) {
                Icon(
                    imageVector = if (isExternal) Icons.Filled.Bluetooth else Icons.Filled.Usb,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(12.dp),
                )
            }
            Text(
                text = deviceName,
                color = if (connected) accent else colors.text3,
                fontFamily = SpaceGrotesk,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
