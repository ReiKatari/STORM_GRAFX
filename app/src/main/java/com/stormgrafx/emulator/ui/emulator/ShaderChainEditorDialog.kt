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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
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
import java.util.Locale
import kotlin.math.roundToInt

private object ShaderChainStrings {
    const val DIALOG_TITLE = "Редактор шейдеров RetroArch"
    const val APPLY_CHANGES = "Применить изменения"
    const val SEARCH_HINT = "Поиск шейдера или пресета..."
    const val IMPORT_BTN = "Импорт (.glsl/.slangp/.zip)"
    const val DOWNLOAD_PACK_BTN = "Загрузить пакет RetroArch"
    const val PACK_INSTALLED_BTN = "Обновить пакет RetroArch"
    const val FEATURED_BADGE = "Рекомендуемый"
    const val PRESETS_SECTION = "Каталог пресетов"
    const val PASSES_TITLE = "Проходы шейдера"
    const val PASSES_DISABLED_HINT = "0 проходов: шейдер RetroArch отключен"
    const val PASS_SHADER_FMT = "Шейдер #%d"
    const val PASS_FILTER_FMT = "Шейдер #%d Фильтр"
    const val PASS_SCALE_FMT = "Шейдер #%d Масштаб"
    const val OPTION_DEFAULT = "По умолчанию"
    const val FILTER_NEAREST = "Ближайший"
    const val FILTER_LINEAR = "Линейный"
    const val SCALE_VIEWPORT = "По экрану"
    const val PARAMS_TITLE = "Параметры шейдера"
    const val PARAMS_EMPTY = "У выбранных проходов нет настраиваемых параметров"
    const val PICK_SHADER_TITLE_FMT = "Выбор файла: Шейдер #%d"
    const val PICK_SHADER_SUBTITLE = "Выберите .glsl или .slang для прохода"
    const val CAT_ALL = "Все"
    const val CAT_HANDHELD = "Портативные"
    const val CAT_CRT = "CRT"
    const val CAT_PIXEL = "Пиксель"
    const val CAT_AA_NTSC = "AA / NTSC"
    const val CAT_CUSTOM = "Мои"
    const val RESET_PARAM = "Сбросить"
    const val NO_PRESETS_FOUND = "Пресеты не найдены"
}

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

    val subtitleText = remember(activePresetSourcePath, passes.size) {
        val title = ShaderRepository.friendlyPresetTitle(activePresetSourcePath)
        if (passes.isEmpty()) {
            ShaderChainStrings.PASSES_DISABLED_HINT
        } else if (title.isNotBlank()) {
            "$title (${passes.size})"
        } else {
            "${ShaderChainStrings.PASSES_TITLE}: ${passes.size}"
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
                    name = ShaderRepository.friendlyPresetTitle(activePresetSourcePath).ifBlank { ShaderChainStrings.PASSES_TITLE },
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
                        text = ShaderChainStrings.APPLY_CHANGES,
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
                                text = ShaderChainStrings.SEARCH_HINT,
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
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
                                text = ShaderChainStrings.IMPORT_BTN,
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
                                text = if (packInstalled) ShaderChainStrings.PACK_INSTALLED_BTN else ShaderChainStrings.DOWNLOAD_PACK_BTN,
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
                    text = ShaderChainStrings.PRESETS_SECTION,
                    color = colors.text2,
                    fontFamily = Manrope,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )

                if (catalogPresets.isEmpty()) {
                    Text(
                        text = ShaderChainStrings.NO_PRESETS_FOUND,
                        color = colors.text3,
                        fontFamily = Manrope,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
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
                                                text = ShaderChainStrings.FEATURED_BADGE,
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

                // Multi-Pass Editor Section (Screenshot-2 layout)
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
                                text = ShaderChainStrings.PASSES_TITLE,
                                color = colors.text,
                                fontFamily = Manrope,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            if (passes.isEmpty()) {
                                Text(
                                    text = ShaderChainStrings.PASSES_DISABLED_HINT,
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
                                        val next = passes.dropLast(1)
                                        loadPassesAndParams(activePresetSourcePath, next, modified = true)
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
                                            loadPassesAndParams(activePresetSourcePath, next, modified = true)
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
                            // Shader #K clickable file selector row
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.surface2)
                                    .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                                    .clickable { pickingShaderForPass = index }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = String.format(Locale.US, ShaderChainStrings.PASS_SHADER_FMT, index),
                                        color = colors.text3,
                                        fontFamily = Manrope,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = passFile.name.ifBlank { ShaderChainStrings.OPTION_DEFAULT },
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

                            // Filter #K
                            Text(
                                text = String.format(Locale.US, ShaderChainStrings.PASS_FILTER_FMT, index),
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
                                    0 to ShaderChainStrings.OPTION_DEFAULT,
                                    1 to ShaderChainStrings.FILTER_NEAREST,
                                    2 to ShaderChainStrings.FILTER_LINEAR,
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
                                                passes = updated
                                                passesModifiedByUser = true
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

                            // Scale #K
                            Text(
                                text = String.format(Locale.US, ShaderChainStrings.PASS_SCALE_FMT, index),
                                color = colors.text2,
                                fontFamily = Manrope,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                            ) {
                                val scaleChoices = listOf(
                                    0 to ShaderChainStrings.OPTION_DEFAULT,
                                    1 to "1x",
                                    2 to "2x",
                                    3 to "3x",
                                    4 to "4x",
                                    5 to "5x",
                                    6 to ShaderChainStrings.SCALE_VIEWPORT,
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
                                                passes = updated
                                                passesModifiedByUser = true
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
                            text = ShaderChainStrings.PARAMS_TITLE,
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
                                    text = ShaderChainStrings.RESET_PARAM,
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
                            text = ShaderChainStrings.PARAMS_EMPTY,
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
                                            contentDescription = ShaderChainStrings.RESET_PARAM,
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

@Composable
private fun ShaderPassFileSelectorDialog(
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
        title = String.format(Locale.US, ShaderChainStrings.PICK_SHADER_TITLE_FMT, passIndex),
        subtitle = ShaderChainStrings.PICK_SHADER_SUBTITLE,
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
                            text = ShaderChainStrings.SEARCH_HINT,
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
                                        text = ShaderChainStrings.FEATURED_BADGE,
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

private data class ShaderInitData(
    val presets: List<BundledShaderPreset>,
    val files: List<ShaderFileEntry>,
    val passes: List<ShaderPassConfig>,
    val defs: List<ShaderParamDef>,
    val overrides: Map<String, Float>,
    val packInstalled: Boolean,
)

private fun categoryLabel(category: String): String = when (category) {
    ShaderRepository.CATEGORY_ALL -> ShaderChainStrings.CAT_ALL
    ShaderRepository.CATEGORY_HANDHELD -> ShaderChainStrings.CAT_HANDHELD
    ShaderRepository.CATEGORY_CRT -> ShaderChainStrings.CAT_CRT
    ShaderRepository.CATEGORY_PIXEL -> ShaderChainStrings.CAT_PIXEL
    ShaderRepository.CATEGORY_AA_NTSC -> ShaderChainStrings.CAT_AA_NTSC
    ShaderRepository.CATEGORY_CUSTOM -> ShaderChainStrings.CAT_CUSTOM
    else -> category
}

private fun snapToStep(value: Float, minVal: Float, maxVal: Float, step: Float): Float {
    if (step <= 0f) return value.coerceIn(minVal, maxVal)
    val steps = ((value - minVal) / step).roundToInt()
    val snapped = minVal + steps * step
    return snapped.coerceIn(minVal, maxVal)
}

private fun formatParamValue(value: Float, step: Float): String {
    return when {
        step >= 1f -> String.format(Locale.US, "%.0f", value)
        step >= 0.1f -> String.format(Locale.US, "%.1f", value)
        else -> String.format(Locale.US, "%.2f", value)
    }
}
