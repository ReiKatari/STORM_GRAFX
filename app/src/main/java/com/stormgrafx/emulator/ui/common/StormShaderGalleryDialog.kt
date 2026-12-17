package com.stormgrafx.emulator.ui.common

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.RetroArchShaderPreset
import com.stormgrafx.emulator.data.ShaderRepository
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin



internal enum class ShaderPreviewKind {
    OFF,
    CRT,
    LCD,
    PIXEL,
    UPSCALE,
    ANALOG,
    CUSTOM,
}

internal fun resolvePreviewKind(preset: RetroArchShaderPreset?): ShaderPreviewKind {
    if (preset == null || preset.path.isBlank()) return ShaderPreviewKind.OFF
    val key = "${preset.id} ${preset.name} ${preset.category}".lowercase()
    return when {
        preset.category == "crt" || key.contains("crt") || key.contains("scanline") || key.contains("lottes") || key.contains("geom") -> ShaderPreviewKind.CRT
        preset.category == "handheld" || key.contains("lcd") || key.contains("dot") || key.contains("subpixel") -> ShaderPreviewKind.LCD
        preset.category == "upscale_aa" || preset.category == "upscaling" || key.contains("xbr") || key.contains("fsr") || key.contains("scale") || key.contains("fxaa") || key.contains("smaa") || key.contains("sharpen") -> ShaderPreviewKind.UPSCALE
        preset.category == "analog_fx" || preset.category == "aa_ntsc" || key.contains("ntsc") || key.contains("vhs") || key.contains("vibrant") || key.contains("dither") || key.contains("color") || key.contains("pocket") -> ShaderPreviewKind.ANALOG
        preset.category == "pixel" || key.contains("pixel") || key.contains("sharp") || key.contains("nearest") || key.contains("bilinear") || key.contains("hq") || key.contains("sabr") -> ShaderPreviewKind.PIXEL
        !preset.isBuiltIn || preset.category == "custom" -> ShaderPreviewKind.CUSTOM
        else -> ShaderPreviewKind.PIXEL
    }
}

@Composable
fun StormShaderGalleryDialog(
    activeShaderPath: String,
    initialPresets: List<RetroArchShaderPreset> = emptyList(),
    onApply: (RetroArchShaderPreset) -> Unit,
    onImported: ((RetroArchShaderPreset) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val onAccent = if (colors.green.luminance() > 0.5f) Color(0xFF0A0A0F) else Color.White

    var refreshTick by remember { mutableIntStateOf(0) }
    var presets by remember(initialPresets) { mutableStateOf(initialPresets) }
    var favoriteIds by remember { mutableStateOf(ShaderRepository.getFavoriteShaderIds(context)) }
    var selectedCategory by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var pendingPath by remember(activeShaderPath) { mutableStateOf(activeShaderPath) }
    var pendingPresetId by remember(activeShaderPath) { mutableStateOf<String?>(null) }
    var splitRatio by remember { mutableFloatStateOf(0.5f) }

    LaunchedEffect(refreshTick) {
        val loaded = withContext(Dispatchers.IO) { ShaderRepository.listPresets(context) }
        presets = loaded
    }

    val offPreset = remember(presets) {
        presets.firstOrNull { it.path.isBlank() } ?: RetroArchShaderPreset(
            id = "",
            name = context.getString(R.string.shader_off_name),
            description = context.getString(R.string.shader_off_desc),
            path = "",
            isBuiltIn = true,
            displayNameRes = R.string.shader_off_name,
            descriptionRes = R.string.shader_off_desc,
        )
    }

    val pendingPreset = remember(presets, pendingPresetId, pendingPath, offPreset) {
        ShaderRepository.resolveSingleSelectedPreset(
            presets = presets,
            selectedPresetId = pendingPresetId,
            activeShaderPath = pendingPath,
            offPreset = offPreset,
        )
    }

    val fileImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val name = DocumentFile.fromSingleUri(context, uri)?.name ?: "custom.slangp"
                val imported = ShaderRepository.importCustomShader(context, uri, name)
                if (imported != null) {
                    pendingPresetId = imported.id
                    pendingPath = imported.path
                    selectedCategory = "custom"
                    refreshTick++
                    onImported?.invoke(imported)
                    Toast.makeText(context, context.getString(R.string.shader_import_success, imported.name), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, context.getString(R.string.shader_import_failed), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val folderImportLauncher = rememberLauncherForActivityResult(
        contract = com.stormgrafx.emulator.common.DirectoryPickerContract(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val importedList = ShaderRepository.importCustomShaderFolder(context, uri)
                if (importedList.isNotEmpty()) {
                    val first = importedList.first()
                    pendingPresetId = first.id
                    pendingPath = first.path
                    selectedCategory = "custom"
                    refreshTick++
                    onImported?.invoke(first)
                    Toast.makeText(
                        context,
                        context.getString(R.string.shader_folder_imported_fmt, importedList.size),
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    Toast.makeText(context, context.getString(R.string.shader_import_failed), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val categories = listOf(
        "all" to stringResource(R.string.shader_cat_all),
        "builtin" to stringResource(R.string.shader_cat_builtin),
        "favorites" to stringResource(R.string.shader_cat_favorites),
        "handheld" to stringResource(R.string.shader_cat_handheld_short),
        "crt" to stringResource(R.string.shader_cat_crt_short),
        "pixel" to stringResource(R.string.shader_cat_pixel_short),
        "upscale_aa" to stringResource(R.string.shader_cat_upscale_short),
        "analog_fx" to stringResource(R.string.shader_cat_analog_short),
        "custom" to stringResource(R.string.shader_cat_custom_short),
    )

    val nonOffPresets = remember(presets) { presets.filter { it.path.isNotBlank() } }
    fun matchesCategory(preset: RetroArchShaderPreset, catId: String): Boolean = when (catId) {
        "upscale_aa" -> preset.category.equals("upscale_aa", ignoreCase = true) || preset.category.equals("upscaling", ignoreCase = true)
        "analog_fx" -> preset.category.equals("analog_fx", ignoreCase = true) || preset.category.equals("aa_ntsc", ignoreCase = true)
        else -> preset.category.equals(catId, ignoreCase = true)
    }
    val filteredPresets = remember(presets, nonOffPresets, selectedCategory, searchQuery, favoriteIds) {
        val catFiltered = when (selectedCategory) {
            "all" -> presets
            "builtin" -> listOf(offPreset) + nonOffPresets.filter { it.isBuiltIn }
            "favorites" -> nonOffPresets.filter { it.id in favoriteIds }
            "custom" -> nonOffPresets.filter { !it.isBuiltIn || it.category == "custom" }
            else -> nonOffPresets.filter { matchesCategory(it, selectedCategory) }
        }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            catFiltered
        } else {
            catFiltered.filter {
                it.displayName.lowercase().contains(q) ||
                    it.name.lowercase().contains(q) ||
                    it.description.lowercase().contains(q) ||
                    it.category.lowercase().contains(q)
            }
        }
    }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.video_shader_catalog_title),
        subtitle = pendingPreset?.localizedName() ?: stringResource(R.string.shader_off_name),
        icon = Icons.Filled.AutoAwesome,
        maxWidth = 760.dp,
        maxHeightFraction = 0.90f,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 1. Live Dynamic Before / After Split-Slider Preview Canvas (180.dp)
            ShaderLiveSplitPreviewCard(
                preset = pendingPreset,
                splitRatio = splitRatio,
                onSplitRatioChange = { splitRatio = it.coerceIn(0.08f, 0.92f) },
            )

            // 2. Search Input + Custom File & Folder Import
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp),
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.shader_search_hint),
                                color = colors.text3,
                                fontFamily = SpaceGrotesk,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            cursorBrush = SolidColor(colors.green),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.clear),
                            tint = colors.text2,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { searchQuery = "" },
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.greenDim)
                        .border(1.dp, colors.green.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .clickable { fileImportLauncher.launch(arrayOf("*/*")) }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = colors.green, modifier = Modifier.size(15.dp))
                        Text(
                            text = stringResource(R.string.shader_import_btn),
                            color = colors.green,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .clickable { folderImportLauncher.launch(null) }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.CreateNewFolder, contentDescription = null, tint = colors.text2, modifier = Modifier.size(15.dp))
                        Text(
                            text = stringResource(R.string.shader_import_folder_btn),
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }

            // 3. Category Filter Dropdown (Zero Horizontal Strip)
            val catOptions = categories.map { (catId, label) ->
                val count = when (catId) {
                    "all" -> presets.size
                    "builtin" -> nonOffPresets.count { it.isBuiltIn } + 1
                    "favorites" -> nonOffPresets.count { it.id in favoriteIds }
                    "custom" -> nonOffPresets.count { !it.isBuiltIn || it.category == "custom" }
                    else -> nonOffPresets.count { matchesCategory(it, catId) }
                }
                StormDropdownOption(
                    key = catId,
                    label = label,
                    vectorIcon = Icons.Filled.AutoAwesome,
                    countBadge = count.toString(),
                )
            }
            val activeCatOpt = catOptions.firstOrNull { it.key == selectedCategory } ?: catOptions.first()
            StormIconDropdown(
                selectedKey = selectedCategory,
                options = catOptions,
                triggerLabel = activeCatOpt.label,
                triggerVectorIcon = Icons.Filled.AutoAwesome,
                triggerCountBadge = activeCatOpt.countBadge,
                highlighted = selectedCategory != "all",
                accentColor = colors.green,
                onSelect = { selectedCategory = it },
                modifier = Modifier.fillMaxWidth(),
            )

            // 4. Shader Preset List
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(filteredPresets, key = { it.id.ifBlank { it.path } }) { preset ->
                    val isPending = preset.id == pendingPreset.id &&
                        ShaderRepository.normalizeShaderPath(preset.path) == ShaderRepository.normalizeShaderPath(pendingPreset.path)
                    val isFav = preset.id.isNotBlank() && preset.id in favoriteIds
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(shape)
                            .background(if (isPending) colors.greenDim else colors.surface2)
                            .border(
                                width = if (isPending) 1.5.dp else 1.dp,
                                color = if (isPending) colors.green else colors.line,
                                shape = shape,
                            )
                            .clickable {
                                pendingPresetId = preset.id
                                pendingPath = preset.path
                            }
                            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = preset.localizedName(),
                                    color = if (isPending) colors.green else colors.text,
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 13.sp,
                                    fontWeight = if (isPending) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (preset.path.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(colors.surface3)
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    ) {
                                        Text(
                                            text = preset.category.uppercase(),
                                            color = colors.text3,
                                            fontFamily = WatermelonMono,
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                            val desc = preset.localizedDescription()
                            if (desc.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = desc,
                                    color = colors.text2,
                                    fontFamily = Manrope,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (preset.id.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    favoriteIds = ShaderRepository.toggleFavoriteShader(context, preset.id)
                                },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = null,
                                    tint = if (isFav) Color(0xFFFFD23F) else colors.text3,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (isPending) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(18.dp),
                            )
                        }
                    }
                }
            }

            // 5. Apply / Cancel Bar (Cancel reverts preview without applying)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1.35f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.green)
                        .clickable {
                            val chosen = pendingPreset ?: offPreset
                            onApply(chosen)
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.shader_apply),
                        color = onAccent,
                        fontFamily = SpaceGrotesk,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
