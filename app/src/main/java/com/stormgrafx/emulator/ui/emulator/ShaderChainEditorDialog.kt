@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.stormgrafx.emulator.ui.emulator

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BundledShaderPreset
import com.stormgrafx.emulator.data.RetroArchShaderConverter
import com.stormgrafx.emulator.data.ShaderFileEntry
import com.stormgrafx.emulator.data.ShaderParamDef
import com.stormgrafx.emulator.data.ShaderPassConfig
import com.stormgrafx.emulator.data.ShaderRepository
import com.stormgrafx.emulator.ui.common.StormColorPill
import com.stormgrafx.emulator.data.RetroArchShaderPreset
import com.stormgrafx.emulator.ui.common.ShaderLiveSplitPreviewCard
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.rememberStormPillPalette
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.grafx.NativeCore
import java.io.File

@Composable
fun ShaderChainEditorDialog(
    initialPresetPath: String,
    onPresetApplied: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val pillPalette = rememberStormPillPalette()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val onAccentColor = if (colors.green.luminance() > 0.55f) Color(0xFF05060A) else Color.White

    var selectedCategory by remember { mutableStateOf(ShaderRepository.CATEGORY_ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var catalogTick by remember { mutableIntStateOf(0) }
    var catalogPresets by remember { mutableStateOf<List<BundledShaderPreset>>(emptyList()) }
    var shaderFiles by remember { mutableStateOf<List<ShaderFileEntry>>(emptyList()) }
    var packInstalled by remember { mutableStateOf(false) }

    var isDownloadingPack by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadStatus by remember { mutableStateOf("") }
    var isApplying by remember { mutableStateOf(false) }
    var previewSplitRatio by remember { mutableFloatStateOf(0.5f) }

    var activePresetSourcePath by remember { mutableStateOf(initialPresetPath) }
    var passesModifiedByUser by remember { mutableStateOf(false) }
    var passes by remember { mutableStateOf<List<ShaderPassConfig>>(emptyList()) }
    var paramDefs by remember { mutableStateOf<List<ShaderParamDef>>(emptyList()) }
    val paramValues = remember { mutableStateMapOf<String, Float>() }
    var pickingShaderForPass by remember { mutableStateOf<Int?>(null) }

    fun loadPassesAndParams(
        sourcePath: String,
        newPasses: List<ShaderPassConfig>,
        modified: Boolean,
        extraPresetFile: File? = null,
    ) {
        activePresetSourcePath = sourcePath
        passes = newPasses
        passesModifiedByUser = modified
        scope.launch {
            val (defs, overrides) = withContext(Dispatchers.IO) {
                val collected = RetroArchShaderConverter.collectParametersForPasses(newPasses, extraPresetFile)
                val ov = if (extraPresetFile != null && extraPresetFile.exists()) {
                    RetroArchShaderConverter.parsePresetParamOverrides(extraPresetFile)
                } else {
                    emptyMap()
                }
                collected to ov
            }
            paramDefs = defs
            paramValues.clear()
            for (d in defs) {
                paramValues[d.name] = overrides[d.name] ?: d.defaultVal
            }
        }
    }

    LaunchedEffect(Unit) {
        val (loadedPresets, loadedFiles, initialPasses, initialDefs, initialOverrides, hasPack) = withContext(Dispatchers.IO) {
            ShaderRepository.ensureBuiltInShaders(context)
            val presets = ShaderRepository.listCatalogPresets(context, ShaderRepository.CATEGORY_ALL, "")
            val files = ShaderRepository.listAvailableShaderFiles(context)
            val initFile = initialPresetPath.takeIf { it.isNotBlank() }?.let { File(it) }
            val parsedPasses = if (initFile != null && initFile.exists()) {
                RetroArchShaderConverter.parsePresetPasses(initFile)
            } else {
                emptyList()
            }
            val defs = RetroArchShaderConverter.collectParametersForPasses(parsedPasses, initFile)
            val ov = if (initFile != null && initFile.exists()) {
                RetroArchShaderConverter.parsePresetParamOverrides(initFile)
            } else {
                emptyMap()
            }
            val pack = ShaderRepository.isRetroArchPackInstalled(context)
            ShaderInitData(presets, files, parsedPasses, defs, ov, pack)
        }
        catalogPresets = loadedPresets
        shaderFiles = loadedFiles
        passes = initialPasses
        paramDefs = initialDefs
        paramValues.clear()
        for (d in initialDefs) {
            paramValues[d.name] = initialOverrides[d.name] ?: d.defaultVal
        }
        packInstalled = hasPack
    }

    LaunchedEffect(catalogTick, selectedCategory, searchQuery) {
        val (filtered, files, hasPack) = withContext(Dispatchers.IO) {
            Triple(
                ShaderRepository.listCatalogPresets(context, selectedCategory, searchQuery),
                ShaderRepository.listAvailableShaderFiles(context),
                ShaderRepository.isRetroArchPackInstalled(context),
            )
        }
        catalogPresets = filtered
        shaderFiles = files
        packInstalled = hasPack
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val docName = runCatching { DocumentFile.fromSingleUri(context, uri)?.name }.getOrNull()
                val imported = ShaderRepository.importCustomShader(context, uri, docName)
                if (imported != null) {
                    val file = File(imported.path)
                    val parsed = withContext(Dispatchers.IO) { RetroArchShaderConverter.parsePresetPasses(file) }
                    loadPassesAndParams(imported.path, parsed, modified = false, extraPresetFile = file)
                    catalogTick++
                    Toast.makeText(
                        context,
                        context.getString(R.string.overlay_shader_added_fmt, imported.name),
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    Toast.makeText(
                        context,
                        context.getString(R.string.overlay_shader_import_fail),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    val passesDisabledHint = stringResource(R.string.shader_chain_passes_disabled)
    val passesTitle = stringResource(R.string.shader_chain_passes_title)
    val subtitleText = remember(activePresetSourcePath, passes.size, passesDisabledHint, passesTitle) {
        val title = ShaderRepository.friendlyPresetTitle(activePresetSourcePath)
        if (passes.isEmpty()) {
            passesDisabledHint
        } else if (title.isNotBlank()) {
            "$title (${passes.size})"
        } else {
            "$passesTitle: ${passes.size}"
        }
    }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.shader_chain_editor_title),
        subtitle = subtitleText,
        icon = Icons.Filled.Layers,
        iconTint = colors.green,
        maxWidth = 760.dp,
        maxHeightFraction = 0.88f,
        showBottomBackButton = true,
    ) {
        Column(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
            val previewPreset = remember(activePresetSourcePath, passes.size, catalogPresets) {
                catalogPresets.firstOrNull { it.presetPath == activePresetSourcePath }?.let { bp ->
                    RetroArchShaderPreset(
                        id = bp.id,
                        name = bp.name,
                        description = bp.category,
                        path = bp.resolvedPath,
                        isBuiltIn = !bp.isCustom,
                        category = bp.category,
                        passes = passes.size,
                        featured = bp.featured,
                        format = bp.format,
                    )
                } ?: if (passes.isEmpty()) null else RetroArchShaderPreset(
                    id = activePresetSourcePath.ifBlank { "custom_chain" },
                    name = ShaderRepository.friendlyPresetTitle(activePresetSourcePath).ifBlank { passesTitle },
                    description = "${passes.size}x",
                    path = activePresetSourcePath.ifBlank { passes.first().shaderPath },
                    isBuiltIn = false,
                    category = ShaderRepository.CATEGORY_CUSTOM,
                    passes = passes.size,
                )
            }
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                ShaderLiveSplitPreviewCard(
                    preset = previewPreset,
                    splitRatio = previewSplitRatio,
                    onSplitRatioChange = { previewSplitRatio = it },
                )
            }

            // Primary Action Button at top
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isApplying) colors.green.copy(alpha = 0.65f) else colors.green)
                    .clickable(enabled = !isApplying) {
                        isApplying = true
                        scope.launch {
                            val finalPath = withContext(Dispatchers.IO) {
                                if (passes.isEmpty()) {
                                    ""
                                } else if (!passesModifiedByUser && activePresetSourcePath.isNotBlank()) {
                                    ShaderRepository.preparePresetForLibrashader(
                                        context = context,
                                        sourcePath = activePresetSourcePath,
                                        customPasses = null,
                                        paramOverrides = paramValues.toMap(),
                                    )
                                } else {
                                    ShaderRepository.preparePresetForLibrashader(
                                        context = context,
                                        sourcePath = "",
                                        customPasses = passes,
                                        paramOverrides = paramValues.toMap(),
                                    )
                                }
                            }
                            runCatching {
                                NativeCore.nativeSetRetroArchShader(finalPath)
                                NativeCore.nativeClearRetroArchShaderParams()
                                if (finalPath.isNotBlank()) {
                                    for ((k, v) in paramValues) {
                                        NativeCore.nativeSetRetroArchShaderParam(k, v)
                                    }
                                }
                                NativeCore.nativeReloadRetroArchShader()
                            }
                            isApplying = false
                            onPresetApplied(finalPath)
                        }
                    }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = onAccentColor, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.shader_chain_apply),
                        color = onAccentColor,
                        fontFamily = Manrope,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Search Bar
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
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.shader_chain_search_hint),
                                color = colors.text3,
                                fontFamily = Manrope,
                                fontSize = 13.sp,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = colors.text,
                                fontFamily = Manrope,
                                fontSize = 13.sp,
                            ),
                            cursorBrush = SolidColor(colors.green),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = colors.text3,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { searchQuery = "" },
                        )
                    }
                }

                // Category Chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp),) {
                    ShaderRepository.CATEGORIES.forEach { cat ->
                        val selected = selectedCategory == cat
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) colors.green else colors.surface2)
                                .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                                .clickable { selectedCategory = cat }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = categoryLabel(cat),
                                color = if (selected) onAccentColor else colors.text,
                                fontFamily = Manrope,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // Import + Download RetroArch Pack Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.greenDim)
                            .border(1.dp, colors.green.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .clickable { importLauncher.launch(arrayOf("*/*")) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.shader_chain_import),
                                color = colors.green,
                                fontFamily = Manrope,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                            .clickable(enabled = !isDownloadingPack) {
                                isDownloadingPack = true
                                downloadProgress = 0f
                                downloadStatus = "Connecting..."
                                scope.launch {
                                    val res = ShaderRepository.downloadOfficialRetroArchPack(context) { frac, msg ->
                                        downloadProgress = frac
                                        downloadStatus = msg
                                    }
                                    isDownloadingPack = false
                                    res.onSuccess { count ->
                                        downloadStatus = "Loaded $count files"
                                        catalogTick++
                                    }.onFailure { err ->
                                        downloadStatus = err.message ?: "Download failed"
                                    }
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = colors.text, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (packInstalled) R.string.shader_chain_update_pack else R.string.shader_chain_download_pack,
                                ),
                                color = colors.text,
                                fontFamily = Manrope,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (isDownloadingPack || downloadStatus.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = downloadStatus,
                            color = colors.text2,
                            fontFamily = Manrope,
                            fontSize = 11.5.sp,
                        )
                        if (isDownloadingPack) {
                            LinearProgressIndicator(
                                progress = downloadProgress.coerceIn(0f, 1f),
                                color = colors.green,
                                backgroundColor = colors.surface3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                            )
                        }
                    }
                }

                // Catalog Presets List
                Text(
                    text = stringResource(R.string.shader_chain_presets),
                    color = colors.text2,
                    fontFamily = Manrope,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )

                if (catalogPresets.isEmpty()) {
                    Text(
                        text = stringResource(R.string.shader_chain_no_presets),
                        color = colors.text3,
                        fontFamily = Manrope,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        catalogPresets.forEach { item ->
                            val isSelected = activePresetSourcePath == item.resolvedPath && !passesModifiedByUser
                            val isDotFeatured = item.id == "dot_glsl" || item.presetPath.endsWith("dot.glsl", ignoreCase = true)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) colors.greenDim else colors.surface2)
                                    .border(
                                        width = if (isSelected || isDotFeatured) 1.2.dp else 1.dp,
                                        color = when {
                                            isSelected -> colors.green
                                            isDotFeatured -> pillPalette.amberText.copy(alpha = 0.65f)
                                            else -> colors.line
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                    .clickable {
                                        val presetFile = File(item.resolvedPath)
                                        scope.launch {
                                            val parsed = withContext(Dispatchers.IO) {
                                                RetroArchShaderConverter.parsePresetPasses(presetFile)
                                            }
                                            loadPassesAndParams(
                                                sourcePath = item.resolvedPath,
                                                newPasses = parsed,
                                                modified = false,
                                                extraPresetFile = presetFile,
                                            )
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = item.name,
                                            color = if (isSelected) colors.green else colors.text,
                                            fontFamily = Manrope,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (item.featured || isDotFeatured) {
                                            StormColorPill(
                                                text = stringResource(R.string.shader_chain_featured),
                                                bg = pillPalette.amberBg,
                                                textColor = pillPalette.amberText,
                                            )
                                        }
                                        StormColorPill(
                                            text = item.friendlyFormatLabel,
                                            bg = if (item.format.equals("glsl", true)) pillPalette.emeraldBg else pillPalette.cyanBg,
                                            textColor = if (item.format.equals("glsl", true)) pillPalette.emeraldText else pillPalette.cyanText,
                                            mono = true,
                                        )
                                    }
                                    Text(
                                        text = "${item.presetPath} (${item.passes}p)",
                                        color = colors.text3,
                                        fontFamily = WatermelonMono,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (isSelected) {
                                    Spacer(Modifier.width(8.dp))
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = colors.green, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                ShaderChainPassesAndParamsSection(
                    passes = passes,
                    shaderFiles = shaderFiles,
                    activePresetSourcePath = activePresetSourcePath,
                    paramDefs = paramDefs,
                    paramValues = paramValues,
                    onAccentColor = onAccentColor,
                    pillPalette = pillPalette,
                    onLoadPassesAndParams = { src, next, mod -> loadPassesAndParams(src, next, modified = mod) },
                    onMutatePasses = { updated ->
                        passes = updated
                        passesModifiedByUser = true
                    },
                    onPickShaderForPass = { idx -> pickingShaderForPass = idx },
                )

                Spacer(Modifier.height(6.dp))
            }
        }
    }

    val targetPassIndex = pickingShaderForPass
    if (targetPassIndex != null && targetPassIndex in passes.indices) {
        ShaderPassFileSelectorDialog(
            passIndex = targetPassIndex,
            currentShaderPath = passes[targetPassIndex].shaderPath,
            shaderFiles = shaderFiles,
            onSelected = { chosen ->
                val updated = passes.toMutableList()
                updated[targetPassIndex] = updated[targetPassIndex].copy(shaderPath = chosen.path)
                pickingShaderForPass = null
                loadPassesAndParams(activePresetSourcePath, updated, modified = true)
            },
            onDismiss = { pickingShaderForPass = null },
        )
    }
}
