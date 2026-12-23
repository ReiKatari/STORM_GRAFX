package com.stormgrafx.emulator.ui.emulator

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.border
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.focus.FocusRequester
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.ui.common.StormRequestInitialFocus
import com.stormgrafx.emulator.ui.common.stormGamepadTextField
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.model.CheatItem
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.StormDsSwitch
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import ru.stormgames.grafx.NativeCore
import java.util.UUID
import kotlin.math.roundToInt

@Composable
internal fun AudioMixerDialog(
    onConfigApplied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val cfg = GrafxPrefs.coreConfigState.value
    val chNameResIds = listOf(
        R.string.audio_ch_psg1,
        R.string.audio_ch_psg2,
        R.string.audio_ch_psg3,
        R.string.audio_ch_psg4,
        R.string.audio_ch_psg5,
        R.string.audio_ch_psg6,
    )

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.set_audio_title),
        icon = Icons.Filled.GraphicEq,
        maxWidth = 640.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.aud_mute), color = colors.text, fontFamily = Manrope, fontSize = 13.sp, modifier = Modifier.weight(1f))
                StormDsSwitch(
                    checked = cfg.audioMuted,
                    onCheckedChange = { m ->
                        GrafxPrefs.updateCoreConfig { it.copy(audioMuted = m) }
                        NativeCore.nativeAudioPause(m)
                    },
                )
            }

            var masterVolSlider by remember(cfg.masterVolume) {
                mutableFloatStateOf((cfg.masterVolume * 100f).coerceIn(0f, 200f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.aud_master), color = colors.text, fontFamily = Manrope, fontSize = 12.5.sp)
                Text("${masterVolSlider.roundToInt()}%", color = colors.green, fontFamily = Manrope, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = masterVolSlider,
                onValueChange = { v -> masterVolSlider = v },
                onValueChangeFinished = {
                    GrafxPrefs.updateCoreConfig { it.copy(masterVolume = (masterVolSlider / 100f).coerceIn(0f, 2.0f)) }
                    onConfigApplied()
                },
                valueRange = 0f..200f,
                colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
            )

            chNameResIds.forEachIndexed { idx, nameRes ->
                val vol = cfg.channelVolumes.getOrElse(idx) { 1f }
                var chVolSlider by remember(vol) { mutableFloatStateOf((vol * 100f).coerceIn(0f, 200f)) }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(nameRes), color = colors.text2, fontFamily = Manrope, fontSize = 12.sp)
                    Text("${chVolSlider.roundToInt()}%", color = colors.green, fontFamily = Manrope, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = chVolSlider,
                    onValueChange = { v -> chVolSlider = v },
                    onValueChangeFinished = {
                        val next = GrafxPrefs.coreConfigState.value.channelVolumes.toMutableList()
                        while (next.size < 6) next.add(1f)
                        next[idx] = (chVolSlider / 100f).coerceIn(0f, 2.0f)
                        GrafxPrefs.updateCoreConfig { it.copy(channelVolumes = next) }
                        onConfigApplied()
                    },
                    valueRange = 0f..200f,
                    colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
                )
            }
        }
    }
}

@Composable
internal fun CheatsDialog(
    rom: RomEntry,
    onCheatsUpdated: (List<CheatItem>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val key = remember(rom) { RomRepository.getRomStorageKey(rom) }
    var cheats by remember { mutableStateOf(GrafxPrefs.getCheatsForRom(key)) }
    var newName by remember { mutableStateOf("") }
    var newCode by remember { mutableStateOf(TextFieldValue("")) }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.pause_cheats),
        icon = Icons.Filled.Code,
        maxWidth = 640.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val nameFocus = remember { FocusRequester() }; val codeFocus = remember { FocusRequester() }
            StormRequestInitialFocus(nameFocus)
            val tfColors = TextFieldDefaults.outlinedTextFieldColors(
                textColor = colors.text,
                focusedBorderColor = colors.green,
                unfocusedBorderColor = colors.line,
                focusedLabelColor = colors.green,
                unfocusedLabelColor = colors.text2,
            )
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text(stringResource(R.string.cheat_name_hint), fontFamily = Manrope) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = tfColors,
                modifier = Modifier.fillMaxWidth().stormGamepadTextField(nameFocus, singleLine = true),
            )
            OutlinedTextField(
                value = newCode,
                onValueChange = { newCode = it },
                label = { Text(stringResource(R.string.cheat_code_hint), fontFamily = Manrope) },
                singleLine = false,
                minLines = 2,
                maxLines = 8,
                textStyle = TextStyle(color = colors.text, fontFamily = WatermelonMono, fontSize = 12.5.sp),
                shape = RoundedCornerShape(12.dp),
                colors = tfColors,
                modifier = Modifier.fillMaxWidth().stormGamepadTextField(codeFocus, singleLine = false),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.green, RoundedCornerShape(10.dp))
                        .clickable {
                            val nextTxt = if (newCode.text.isEmpty() || newCode.text.endsWith("\n")) newCode.text else newCode.text + "\n"
                            newCode = TextFieldValue(text = nextTxt, selection = TextRange(nextTxt.length))
                            codeFocus.requestFocus()
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.cheat_add_to_code), color = colors.green, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.green)
                        .clickable {
                            val cleanCode = newCode.text.trim()
                            if (cleanCode.isNotEmpty()) {
                                val next = cheats + CheatItem(
                                    id = UUID.randomUUID().toString(),
                                    name = newName.ifBlank { context.getString(R.string.cheat_default_name_fmt, cheats.size + 1) },
                                    code = cleanCode,
                                    enabled = true,
                                )
                                cheats = next
                                GrafxPrefs.saveCheatsForRom(key, next)
                                onCheatsUpdated(next)
                                newName = ""
                                newCode = TextFieldValue("")
                            }
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = Color(0xFF05060A), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_add), color = Color(0xFF05060A), fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                }
            }
            cheats.forEach { item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface2)
                        .padding(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, color = colors.text, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(item.code, color = colors.text2, fontFamily = Manrope, fontSize = 10.5.sp)
                    }
                    StormDsSwitch(
                        checked = item.enabled,
                        onCheckedChange = { c ->
                            val next = cheats.map { if (it.id == item.id) it.copy(enabled = c) else it }
                            cheats = next
                            GrafxPrefs.saveCheatsForRom(key, next)
                            onCheatsUpdated(next)
                        },
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = null,
                        tint = colors.red,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable {
                                val next = cheats.filterNot { it.id == item.id }
                                cheats = next
                                GrafxPrefs.saveCheatsForRom(key, next)
                                onCheatsUpdated(next)
                            },
                    )
                }
            }
        }
    }
}

