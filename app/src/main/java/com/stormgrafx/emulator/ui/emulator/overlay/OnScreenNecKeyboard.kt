package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.stormgames.grafx.NativeCore

private data class NecKeySpec(val label: String, val code: Int, val weight: Float = 1f)

@Composable
fun OnScreenNecKeyboard(
    onKeyEvent: (scancode: Int, pressed: Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var shiftActive by remember { mutableStateOf(false) }

    fun ascii(c: Char): Int = NativeCore.NEC_KEY_ASCII_BASE + c.code

    val rows = remember {
        listOf(
            listOf(
                NecKeySpec("ESC", NativeCore.NEC_KEY_ESC),
                NecKeySpec("F1", NativeCore.NEC_KEY_F1),
                NecKeySpec("F2", NativeCore.NEC_KEY_F2),
                NecKeySpec("F3", NativeCore.NEC_KEY_F3),
                NecKeySpec("F4", NativeCore.NEC_KEY_F4),
                NecKeySpec("F5", NativeCore.NEC_KEY_F5),
                NecKeySpec("STOP", NativeCore.NEC_KEY_STOP),
                NecKeySpec("KANA", NativeCore.NEC_KEY_KANA),
                NecKeySpec("X", -99),
            ),
            listOf(
                NecKeySpec("1", ascii('1')), NecKeySpec("2", ascii('2')), NecKeySpec("3", ascii('3')),
                NecKeySpec("4", ascii('4')), NecKeySpec("5", ascii('5')), NecKeySpec("6", ascii('6')),
                NecKeySpec("7", ascii('7')), NecKeySpec("8", ascii('8')), NecKeySpec("9", ascii('9')),
                NecKeySpec("0", ascii('0')), NecKeySpec("-", ascii('-')), NecKeySpec("BS", NativeCore.NEC_KEY_BACKSPACE),
            ),
            listOf(
                NecKeySpec("Q", ascii('Q')), NecKeySpec("W", ascii('W')), NecKeySpec("E", ascii('E')),
                NecKeySpec("R", ascii('R')), NecKeySpec("T", ascii('T')), NecKeySpec("Y", ascii('Y')),
                NecKeySpec("U", ascii('U')), NecKeySpec("I", ascii('I')), NecKeySpec("O", ascii('O')),
                NecKeySpec("P", ascii('P')), NecKeySpec("RET", NativeCore.NEC_KEY_RETURN, 1.4f),
            ),
            listOf(
                NecKeySpec("A", ascii('A')), NecKeySpec("S", ascii('S')), NecKeySpec("D", ascii('D')),
                NecKeySpec("F", ascii('F')), NecKeySpec("G", ascii('G')), NecKeySpec("H", ascii('H')),
                NecKeySpec("J", ascii('J')), NecKeySpec("K", ascii('K')), NecKeySpec("L", ascii('L')),
                NecKeySpec(":", ascii(':')), NecKeySpec("GRAPH", NativeCore.NEC_KEY_GRAPH, 1.3f),
            ),
            listOf(
                NecKeySpec("SHF", NativeCore.NEC_KEY_SHIFT, 1.3f),
                NecKeySpec("Z", ascii('Z')), NecKeySpec("X", ascii('X')), NecKeySpec("C", ascii('C')),
                NecKeySpec("V", ascii('V')), NecKeySpec("B", ascii('B')), NecKeySpec("N", ascii('N')),
                NecKeySpec("M", ascii('M')), NecKeySpec(",", ascii(',')), NecKeySpec(".", ascii('.')),
                NecKeySpec("SPC", NativeCore.NEC_KEY_SPACE, 2.0f),
            ),
            listOf(
                NecKeySpec("CTRL", NativeCore.NEC_KEY_CTRL, 1.2f),
                NecKeySpec("TAB", NativeCore.NEC_KEY_TAB, 1.1f),
                NecKeySpec("UP", NativeCore.NEC_KEY_UP),
                NecKeySpec("DN", NativeCore.NEC_KEY_DOWN),
                NecKeySpec("LT", NativeCore.NEC_KEY_LEFT),
                NecKeySpec("RT", NativeCore.NEC_KEY_RIGHT),
                NecKeySpec("HOME", NativeCore.NEC_KEY_HOME_CLR, 1.2f),
                NecKeySpec("HELP", NativeCore.NEC_KEY_HELP, 1.2f),
            ),
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xE6101322), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            .border(1.dp, Color(0xFF8B5CF6), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                row.forEach { key ->
                    val isClose = key.code == -99
                    val isShiftKey = key.code == NativeCore.NEC_KEY_SHIFT
                    val activeBg = when {
                        isClose -> Color(0xFFDC2626)
                        isShiftKey && shiftActive -> Color(0xFF8B5CF6)
                        else -> Color(0xFF1E2235)
                    }
                    Box(
                        modifier = Modifier
                            .weight(key.weight)
                            .height(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(activeBg)
                            .border(1.dp, Color(0xFF334155), RoundedCornerShape(6.dp))
                            .pointerInput(key.code) {
                                detectTapGestures(
                                    onPress = {
                                        if (isClose) {
                                            tryAwaitRelease()
                                            onClose()
                                        } else if (isShiftKey) {
                                            shiftActive = !shiftActive
                                            onKeyEvent(NativeCore.NEC_KEY_SHIFT, shiftActive)
                                            tryAwaitRelease()
                                        } else {
                                            onKeyEvent(key.code, true)
                                            tryAwaitRelease()
                                            onKeyEvent(key.code, false)
                                        }
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = key.label,
                            color = Color(0xFFF8FAFC),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
