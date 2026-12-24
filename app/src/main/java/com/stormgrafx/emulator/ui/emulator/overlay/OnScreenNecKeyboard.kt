package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R

@Composable
fun OnScreenNecKeyboard(
    onKeyEvent: (scancode: Int, pressed: Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeTab by remember { mutableStateOf(NecKeyboardTab.MAIN) }
    val stickyStates = remember { mutableStateMapOf<Int, Boolean>() }
    val pressedStates = remember { mutableStateMapOf<Int, Boolean>() }

    DisposableEffect(Unit) {
        onDispose {
            stickyStates.forEach { (code, active) ->
                if (active) onKeyEvent(code, false)
            }
            pressedStates.forEach { (code, active) ->
                if (active) onKeyEvent(code, false)
            }
        }
    }

    val rows = if (activeTab == NecKeyboardTab.MAIN) {
        OnScreenNecKeyboardLayouts.mainRows
    } else {
        OnScreenNecKeyboardLayouts.tenkeyFuncRows
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xEE0D101D), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            .border(1.dp, Color(0xFF8B5CF6), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Tab switcher header: MAIN | TENKEY / FUNC + Close button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NecKeyboardTabChip(
                label = stringResource(R.string.kbd_tab_main),
                selected = activeTab == NecKeyboardTab.MAIN,
                onClick = { activeTab = NecKeyboardTab.MAIN },
                modifier = Modifier.weight(1f),
            )
            NecKeyboardTabChip(
                label = stringResource(R.string.kbd_tab_tenkey_func),
                selected = activeTab == NecKeyboardTab.TENKEY_FUNC,
                onClick = { activeTab = NecKeyboardTab.TENKEY_FUNC },
                modifier = Modifier.weight(1.3f),
            )
            Spacer(Modifier.width(2.dp))
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xFFDC2626))
                    .border(1.dp, Color(0xFFFCA5A5).copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "X",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
        }

        // Key matrix
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                row.forEach { key ->
                    val isStickyActive = key.sticky && (stickyStates[key.code] == true)
                    val isDown = pressedStates[key.code] == true
                    val baseBg = when (key.style) {
                        NecKeyStyle.STANDARD -> Color(0xFF1E2235)
                        NecKeyStyle.MODIFIER -> Color(0xFF252942)
                        NecKeyStyle.FUNCTION -> Color(0xFF1A283A)
                        NecKeyStyle.TENKEY -> Color(0xFF192B28)
                        NecKeyStyle.ACTION -> Color(0xFF2B223B)
                    }
                    val activeBg = when {
                        isStickyActive -> Color(0xFF8B5CF6)
                        isDown -> Color(0xFF38BDF8)
                        else -> baseBg
                    }
                    val borderCol = when {
                        isStickyActive -> Color(0xFFC4B5FD)
                        isDown -> Color(0xFF7DD3FC)
                        key.style == NecKeyStyle.TENKEY -> Color(0xFF2DD4BF).copy(alpha = 0.45f)
                        key.style == NecKeyStyle.FUNCTION -> Color(0xFF60A5FA).copy(alpha = 0.40f)
                        else -> Color(0xFF334155)
                    }
                    val labelColor = if (isDown) Color(0xFF05070D) else Color(0xFFF8FAFC)

                    Box(
                        modifier = Modifier
                            .weight(key.weight)
                            .height(36.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(activeBg)
                            .border(1.dp, borderCol, RoundedCornerShape(6.dp))
                            .pointerInput(key.code, key.sticky) {
                                detectTapGestures(
                                    onPress = {
                                        if (key.sticky) {
                                            val next = !(stickyStates[key.code] == true)
                                            stickyStates[key.code] = next
                                            onKeyEvent(key.code, next)
                                            tryAwaitRelease()
                                        } else {
                                            pressedStates[key.code] = true
                                            onKeyEvent(key.code, true)
                                            tryAwaitRelease()
                                            pressedStates[key.code] = false
                                            onKeyEvent(key.code, false)
                                        }
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = key.label,
                            color = labelColor,
                            fontSize = if (key.label.length >= 6) 10.sp else 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NecKeyboardTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) Color(0xFF8B5CF6) else Color(0xFF191D2E)
    val border = if (selected) Color(0xFFC4B5FD) else Color(0xFF334155)
    Box(
        modifier = modifier
            .height(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color(0xFFCBD5E1),
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
    }
}
