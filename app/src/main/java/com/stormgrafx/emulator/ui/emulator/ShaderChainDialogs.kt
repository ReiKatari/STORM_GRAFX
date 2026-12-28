package com.stormgrafx.emulator.ui.emulator

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BundledShaderPreset
import com.stormgrafx.emulator.data.ShaderFileEntry
import com.stormgrafx.emulator.data.ShaderParamDef
import com.stormgrafx.emulator.data.ShaderPassConfig
import com.stormgrafx.emulator.data.ShaderRepository
import com.stormgrafx.emulator.ui.common.StormColorPill
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.rememberStormPillPalette
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun ShaderPassFileSelectorDialog(
    passIndex: Int,
    currentShaderPath: String,
    shaderFiles: List<ShaderFileEntry>,
    onSelected: (ShaderFileEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val pillPalette = rememberStormPillPalette()
    var query by remember { mutableStateOf("") }

    val filtered = remember(shaderFiles, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) shaderFiles
        else shaderFiles.filter {
            it.name.lowercase().contains(q) || it.relativeLabel.lowercase().contains(q)
        }
    }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.shader_chain_pick_title_fmt, passIndex),
        subtitle = stringResource(R.string.shader_chain_pick_subtitle),
        icon = Icons.Filled.AutoAwesome,
        iconTint = colors.green,
        maxWidth = 680.dp,
        maxHeightFraction = 0.82f,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = colors.text3, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.shader_chain_search_hint),
                            color = colors.text3,
                            fontFamily = Manrope,
                            fontSize = 13.sp,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.text, fontFamily = Manrope, fontSize = 13.sp),
                        cursorBrush = SolidColor(colors.green),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = colors.text3,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { query = "" },
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(filtered, key = { it.path }) { entry ->
                    val selected = entry.path == currentShaderPath
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.greenDim else colors.surface2)
                            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                            .clickable { onSelected(entry) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = entry.name,
                                    color = if (selected) colors.green else colors.text,
                                    fontFamily = Manrope,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (entry.isFeatured) {
                                    StormColorPill(
                                        text = stringResource(R.string.shader_chain_featured),
                                        bg = pillPalette.amberBg,
                                        textColor = pillPalette.amberText,
                                    )
                                }
                                StormColorPill(
                                    text = ShaderRepository.friendlyFormatLabel(entry.format, entry.path),
                                    bg = if (entry.format == "glsl") pillPalette.emeraldBg else pillPalette.cyanBg,
                                    textColor = if (entry.format == "glsl") pillPalette.emeraldText else pillPalette.cyanText,
                                    mono = true,
                                )
                            }
                            Text(
                                text = entry.relativeLabel,
                                color = colors.text3,
                                fontFamily = WatermelonMono,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selected) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = colors.green, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

internal data class ShaderInitData(
    val presets: List<BundledShaderPreset>,
    val files: List<ShaderFileEntry>,
    val passes: List<ShaderPassConfig>,
    val defs: List<ShaderParamDef>,
    val overrides: Map<String, Float>,
    val packInstalled: Boolean,
)

@Composable
internal fun categoryLabel(category: String): String = when (category) {
    ShaderRepository.CATEGORY_ALL -> stringResource(R.string.shader_chain_cat_all)
    ShaderRepository.CATEGORY_HANDHELD -> stringResource(R.string.shader_chain_cat_handheld)
    ShaderRepository.CATEGORY_CRT -> "CRT"
    ShaderRepository.CATEGORY_PIXEL -> stringResource(R.string.shader_chain_cat_pixel)
    ShaderRepository.CATEGORY_AA_NTSC -> "AA / NTSC"
    ShaderRepository.CATEGORY_CUSTOM -> stringResource(R.string.shader_chain_cat_custom)
    else -> category
}

internal fun snapToStep(value: Float, minVal: Float, maxVal: Float, step: Float): Float {
    if (step <= 0f) return value.coerceIn(minVal, maxVal)
    val steps = ((value - minVal) / step).roundToInt()
    val snapped = minVal + steps * step
    return snapped.coerceIn(minVal, maxVal)
}

internal fun formatParamValue(value: Float, step: Float): String {
    return when {
        step >= 1f -> String.format(Locale.US, "%.0f", value)
        step >= 0.1f -> String.format(Locale.US, "%.1f", value)
        else -> String.format(Locale.US, "%.2f", value)
    }
}
