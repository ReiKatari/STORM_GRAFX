@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.stormgrafx.emulator.ui.emulator

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.ShaderFileEntry
import com.stormgrafx.emulator.data.ShaderParamDef
import com.stormgrafx.emulator.data.ShaderPassConfig
import com.stormgrafx.emulator.data.ShaderRepository
import com.stormgrafx.emulator.ui.common.StormColorPill
import com.stormgrafx.emulator.ui.common.StormPillPalette
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import ru.stormgames.grafx.NativeCore
import java.io.File
import java.util.Locale

@Composable
internal fun ShaderChainPassesAndParamsSection(
    passes: List<ShaderPassConfig>,
    shaderFiles: List<ShaderFileEntry>,
    activePresetSourcePath: String,
    paramDefs: List<ShaderParamDef>,
    paramValues: SnapshotStateMap<String, Float>,
    onAccentColor: Color,
    pillPalette: StormPillPalette,
    onLoadPassesAndParams: (String, List<ShaderPassConfig>, Boolean) -> Unit,
    onMutatePasses: (List<ShaderPassConfig>) -> Unit,
    onPickShaderForPass: (Int) -> Unit,
) {
    val colors = watermelon

    // Multi-Pass Editor Section
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Shader Passes Stepper: "-" / N / "+"
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.shader_chain_passes_title),
                    color = colors.text,
                    fontFamily = Manrope,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (passes.isEmpty()) {
                    Text(
                        text = stringResource(R.string.shader_chain_passes_disabled),
                        color = colors.text3,
                        fontFamily = Manrope,
                        fontSize = 11.sp,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (passes.isNotEmpty()) colors.surface3 else colors.surface)
                        .border(1.dp, colors.line, RoundedCornerShape(9.dp))
                        .clickable(enabled = passes.isNotEmpty()) {
                            onLoadPassesAndParams(activePresetSourcePath, passes.dropLast(1), true)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = null,
                        tint = if (passes.isNotEmpty()) colors.text else colors.text3,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(width = 38.dp, height = 34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.green.copy(alpha = 0.6f), RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = passes.size.toString(),
                        color = colors.green,
                        fontFamily = WatermelonMono,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (passes.size < 8) colors.green else colors.surface)
                        .border(1.dp, if (passes.size < 8) colors.green else colors.line, RoundedCornerShape(9.dp))
                        .clickable(enabled = passes.size < 8) {
                            val defaultShader = shaderFiles.firstOrNull()?.path ?: ""
                            if (defaultShader.isNotBlank()) {
                                val next = passes + ShaderPassConfig(shaderPath = defaultShader)
                                onLoadPassesAndParams(activePresetSourcePath, next, true)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = if (passes.size < 8) onAccentColor else colors.text3,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Per-Pass Editors (#0..#N-1)
        passes.forEachIndexed { index, pass ->
            val passFile = File(pass.shaderPath)
            val passFormatLabel = ShaderRepository.friendlyFormatLabel(passFile.extension, pass.shaderPath)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.line, RoundedCornerShape(11.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                        .clickable { onPickShaderForPass(index) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.shader_chain_pass_fmt, index),
                            color = colors.text3,
                            fontFamily = Manrope,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = passFile.name.ifBlank { stringResource(R.string.shader_chain_option_default) },
                            color = colors.text,
                            fontFamily = Manrope,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    StormColorPill(
                        text = passFormatLabel,
                        bg = pillPalette.cyanBg,
                        textColor = pillPalette.cyanText,
                        mono = true,
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = colors.text3, modifier = Modifier.size(18.dp))
                }

                Text(
                    text = stringResource(R.string.shader_chain_pass_filter_fmt, index),
                    color = colors.text2,
                    fontFamily = Manrope,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val filterChoices = listOf(
                        0 to stringResource(R.string.shader_chain_option_default),
                        1 to stringResource(R.string.shader_chain_filter_nearest),
                        2 to stringResource(R.string.shader_chain_filter_linear),
                    )
                    filterChoices.forEach { (mode, label) ->
                        val selected = pass.filterMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) colors.green else colors.surface2)
                                .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(8.dp))
                                .clickable {
                                    val updated = passes.toMutableList()
                                    updated[index] = pass.copy(filterMode = mode)
                                    onMutatePasses(updated)
                                }
                                .padding(vertical = 7.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (selected) onAccentColor else colors.text,
                                fontFamily = Manrope,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.shader_chain_pass_scale_fmt, index),
                    color = colors.text2,
                    fontFamily = Manrope,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp),) {
                    val scaleChoices = listOf(
                        0 to stringResource(R.string.shader_chain_option_default),
                        1 to "1x",
                        2 to "2x",
                        3 to "3x",
                        4 to "4x",
                        5 to "5x",
                        6 to stringResource(R.string.shader_chain_scale_viewport),
                    )
                    scaleChoices.forEach { (mode, label) ->
                        val selected = pass.scaleMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) colors.green else colors.surface2)
                                .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(8.dp))
                                .clickable {
                                    val updated = passes.toMutableList()
                                    updated[index] = pass.copy(scaleMode = mode)
                                    onMutatePasses(updated)
                                }
                                .padding(vertical = 7.dp, horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (selected) onAccentColor else colors.text,
                                fontFamily = Manrope,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }

    // Shader Parameters Section
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Tune, contentDescription = null, tint = colors.green, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
            Text(
                text = stringResource(R.string.shader_chain_params_title),
                color = colors.text,
                fontFamily = Manrope,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (paramDefs.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.line, RoundedCornerShape(7.dp))
                        .clickable {
                            for (d in paramDefs) {
                                paramValues[d.name] = d.defaultVal
                                runCatching { NativeCore.nativeSetRetroArchShaderParam(d.name, d.defaultVal) }
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.shader_chain_reset_param),
                        color = colors.text2,
                        fontFamily = Manrope,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        if (paramDefs.isEmpty()) {
            Text(
                text = stringResource(R.string.shader_chain_params_empty),
                color = colors.text3,
                fontFamily = Manrope,
                fontSize = 12.sp,
            )
        } else {
            paramDefs.forEach { param ->
                val rawVal = paramValues[param.name] ?: param.defaultVal
                val clamped = rawVal.coerceIn(param.minVal, param.maxVal)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = param.label,
                            color = colors.text,
                            fontFamily = Manrope,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = formatParamValue(clamped, param.step),
                            color = colors.green,
                            fontFamily = WatermelonMono,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (kotlin.math.abs(clamped - param.defaultVal) > 0.0001f) {
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.shader_chain_reset_param),
                                tint = colors.text3,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable {
                                        paramValues[param.name] = param.defaultVal
                                        runCatching {
                                            NativeCore.nativeSetRetroArchShaderParam(param.name, param.defaultVal)
                                        }
                                    },
                            )
                        }
                    }

                    Slider(
                        value = clamped,
                        onValueChange = { nextRaw ->
                            val snapped = snapToStep(nextRaw, param.minVal, param.maxVal, param.step)
                            paramValues[param.name] = snapped
                            runCatching {
                                NativeCore.nativeSetRetroArchShaderParam(param.name, snapped)
                            }
                        },
                        valueRange = param.minVal..param.maxVal.coerceAtLeast(param.minVal + 0.001f),
                        colors = SliderDefaults.colors(
                            thumbColor = colors.green,
                            activeTrackColor = colors.green,
                            inactiveTrackColor = colors.surface3,
                        ),
                    )
                }
            }
        }
    }
}
