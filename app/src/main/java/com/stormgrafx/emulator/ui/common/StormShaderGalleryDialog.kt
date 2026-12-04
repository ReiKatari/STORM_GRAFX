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

private enum class ShaderPreviewKind {
    OFF,
    CRT,
    LCD,
    PIXEL,
    UPSCALE,
    ANALOG,
    CUSTOM,
}

private fun resolvePreviewKind(preset: RetroArchShaderPreset?): ShaderPreviewKind {
    if (preset == null || preset.path.isBlank()) return ShaderPreviewKind.OFF
    val key = "${preset.id} ${preset.name} ${preset.category}".lowercase()
    return when {
        preset.category == "crt" || key.contains("crt") || key.contains("scanline") || key.contains("lottes") || key.contains("geom") -> ShaderPreviewKind.CRT
        preset.category == "handheld" || key.contains("lcd") || key.contains("dot") || key.contains("subpixel") -> ShaderPreviewKind.LCD
        preset.category == "upscale_aa" || key.contains("xbr") || key.contains("fsr") || key.contains("scale") -> ShaderPreviewKind.UPSCALE
        preset.category == "analog_fx" || key.contains("ntsc") || key.contains("vhs") || key.contains("vibrant") -> ShaderPreviewKind.ANALOG
        preset.category == "pixel" || key.contains("pixel") || key.contains("sharp") -> ShaderPreviewKind.PIXEL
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

    val pendingPreset = remember(presets, pendingPath) {
        presets.firstOrNull { it.path == pendingPath }
            ?: if (pendingPath.isBlank()) offPreset else presets.firstOrNull { it.path.equals(pendingPath, ignoreCase = true) }
    }

    val fileImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val name = DocumentFile.fromSingleUri(context, uri)?.name ?: "custom.slangp"
                val imported = ShaderRepository.importCustomShader(context, uri, name)
                if (imported != null) {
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
    val filteredPresets = remember(presets, nonOffPresets, selectedCategory, searchQuery, favoriteIds) {
        val catFiltered = when (selectedCategory) {
            "all" -> presets
            "builtin" -> listOf(offPreset) + nonOffPresets.filter { it.isBuiltIn }
            "favorites" -> nonOffPresets.filter { it.id in favoriteIds }
            "custom" -> nonOffPresets.filter { !it.isBuiltIn || it.category == "custom" }
            else -> nonOffPresets.filter { it.category.equals(selectedCategory, ignoreCase = true) }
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

            // 3. Category Filter Chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                categories.forEach { (catId, label) ->
                    val count = when (catId) {
                        "all" -> presets.size
                        "builtin" -> nonOffPresets.count { it.isBuiltIn } + 1
                        "favorites" -> nonOffPresets.count { it.id in favoriteIds }
                        "custom" -> nonOffPresets.count { !it.isBuiltIn || it.category == "custom" }
                        else -> nonOffPresets.count { it.category.equals(catId, ignoreCase = true) }
                    }
                    val sel = selectedCategory == catId
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) colors.green else colors.surface2)
                            .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(10.dp))
                            .clickable { selectedCategory = catId }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "$label ($count)",
                            color = if (sel) onAccent else colors.text2,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }

            // 4. Shader Preset List
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(filteredPresets, key = { "${it.id}_${it.path}" }) { preset ->
                    val isPending = pendingPath == preset.path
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
                            .clickable { pendingPath = preset.path }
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

@Composable
fun ShaderLiveSplitPreviewCard(
    preset: RetroArchShaderPreset?,
    splitRatio: Float,
    onSplitRatioChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val previewKind = remember(preset) { resolvePreviewKind(preset) }
    var animTick by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(33L)
            animTick = (animTick + 0.045f) % 62.8318f
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF05070B))
            .border(1.2.dp, colors.line, RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        onSplitRatioChange(offset.x / size.width.toFloat())
                    }
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        onSplitRatioChange(change.position.x / size.width.toFloat())
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val splitX = (size.width * splitRatio).coerceIn(12f, size.width - 12f)

            // Left side: BEFORE (raw crisp NEC / PC-Engine pixels)
            clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                drawGrafxDemoScene(animTick = animTick, kind = ShaderPreviewKind.OFF)
            }

            // Right side: AFTER (live dynamic shader effect)
            clipRect(left = splitX, top = 0f, right = size.width, bottom = size.height) {
                drawGrafxDemoScene(animTick = animTick, kind = previewKind)
                drawShaderOverlayPass(kind = previewKind, animTick = animTick)
            }

            // Split divider line + circular handle
            drawLine(
                color = colors.green,
                start = Offset(splitX, 0f),
                end = Offset(splitX, size.height),
                strokeWidth = 3f,
            )
            val cy = size.height * 0.5f
            drawCircle(
                color = colors.surface,
                radius = 16f,
                center = Offset(splitX, cy),
            )
            drawCircle(
                color = colors.green,
                radius = 16f,
                center = Offset(splitX, cy),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f),
            )
            // Left / right arrows inside handle
            drawLine(
                color = colors.green,
                start = Offset(splitX - 7f, cy),
                end = Offset(splitX + 7f, cy),
                strokeWidth = 2.2f,
            )
        }

        // Top-left BEFORE badge
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.72f))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                .padding(horizontal = 7.dp, vertical = 3.dp),
        ) {
            Text(
                text = stringResource(R.string.shader_preview_before),
                color = Color.White,
                fontFamily = WatermelonMono,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        // Top-right AFTER badge
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.72f))
                .border(1.dp, colors.green.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                .padding(horizontal = 7.dp, vertical = 3.dp),
        ) {
            Text(
                text = "${stringResource(R.string.shader_preview_after)} - ${preset?.localizedName() ?: stringResource(R.string.shader_off_name)}",
                color = colors.green,
                fontFamily = WatermelonMono,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun DrawScope.drawGrafxDemoScene(animTick: Float, kind: ShaderPreviewKind) {
    val w = size.width
    val h = size.height
    val border = 14f

    // Classic NEC PC-Engine border + starfield background
    val paperTint = if (kind == ShaderPreviewKind.ANALOG) Color(0xFF0A1424) else Color(0xFF000018)
    drawRect(color = Color(0xFF001C36), size = size)
    drawRect(
        color = paperTint,
        topLeft = Offset(border, border),
        size = Size(w - border * 2f, h - border * 2f),
    )

    // Classic NEC PC-Engine diagonal 4-color rainbow stripe in corner
    val stripeColors = listOf(
        Color(0xFFFF1E1E),
        Color(0xFFFFFF00),
        Color(0xFF00FF3B),
        Color(0xFF00E5FF),
    )
    val stripeWidth = 18f
    stripeColors.forEachIndexed { idx, c ->
        val sx = w - border - 130f + idx * stripeWidth
        val path = Path().apply {
            moveTo(sx, border)
            lineTo(sx + stripeWidth, border)
            lineTo(sx + stripeWidth - 46f, h - border)
            lineTo(sx - 46f, h - border)
            close()
        }
        val adjColor = when (kind) {
            ShaderPreviewKind.ANALOG -> Color(
                red = (c.red * 0.95f + 0.05f).coerceIn(0f, 1f),
                green = c.green * 0.88f,
                blue = (c.blue * 1.05f).coerceIn(0f, 1f),
            )
            ShaderPreviewKind.CRT -> Color(
                red = (c.red * 1.05f).coerceIn(0f, 1f),
                green = c.green,
                blue = (c.blue * 1.05f).coerceIn(0f, 1f),
            )
            else -> c
        }
        drawPath(path = path, color = adjColor)
    }

    // Animated starfield pixels
    val px = 4f
    for (i in 0 until 24) {
        val sx = ((i * 53f + animTick * (14f + (i % 3) * 8f)) % (w - border * 2f)) + border
        val sy = ((i * 29f) % (h - border * 2f)) + border
        val alpha = 0.45f + 0.45f * sin(animTick * 2f + i).toFloat()
        drawRect(
            color = Color.White.copy(alpha = alpha.coerceIn(0.2f, 1f)),
            topLeft = Offset(sx, sy),
            size = Size(px, px),
        )
    }

    // Pixel-art castle / attribute tile blocks along bottom
    val tile = 12f
    val floorY = h - border - tile * 2f
    val cols = ((w - border * 2f) / tile).toInt()
    for (col in 0 until cols) {
        val brickColor = if (col % 2 == 0) Color(0xFFD7263D) else Color(0xFFFFB703)
        drawRect(
            color = brickColor,
            topLeft = Offset(border + col * tile, floorY + tile),
            size = Size(tile - 1f, tile - 1f),
        )
        if (col % 4 == 0) {
            drawRect(
                color = Color(0xFF00E5FF),
                topLeft = Offset(border + col * tile, floorY),
                size = Size(tile - 1f, tile - 1f),
            )
        }
    }

    // Animated ZX pixel spaceship sprite (diagonal & curved edges to showcase upscalers/CRT/LCD)
    val shipX = w * 0.24f + sin(animTick.toDouble()).toFloat() * (w * 0.14f)
    val shipY = h * 0.42f + sin(animTick * 1.7).toFloat() * 14f
    val shipGrid = arrayOf(
        "00011000",
        "00122100",
        "01233210",
        "12344321",
        "11222211",
        "01011010",
    )
    val cell = if (kind == ShaderPreviewKind.UPSCALE) 6.5f else 6.5f
    shipGrid.forEachIndexed { r, row ->
        row.forEachIndexed { cIdx, ch ->
            if (ch != '0') {
                val col = when (ch) {
                    '1' -> Color(0xFFE2E8F0)
                    '2' -> Color(0xFF00E5FF)
                    '3' -> Color(0xFFFF2E55)
                    else -> Color(0xFFFFD23F)
                }
                val x = shipX + cIdx * cell
                val y = shipY + r * cell
                if (kind == ShaderPreviewKind.UPSCALE) {
                    drawCircle(color = col, radius = cell * 0.56f, center = Offset(x + cell * 0.5f, y + cell * 0.5f))
                } else {
                    drawRect(color = col, topLeft = Offset(x, y), size = Size(cell, cell))
                }
            }
        }
    }

    // Moving laser pulse
    val pulseX = ((animTick * 90f) % (w - border * 3f)) + border
    drawRect(
        color = Color(0xFF00FF66),
        topLeft = Offset(pulseX, shipY + 18f),
        size = Size(18f, 4f),
    )
}

private fun DrawScope.drawShaderOverlayPass(kind: ShaderPreviewKind, animTick: Float) {
    val w = size.width
    val h = size.height
    when (kind) {
        ShaderPreviewKind.CRT -> {
            // Horizontal CRT scanlines + RGB aperture grille + soft vignette
            var y = 0f
            while (y < h) {
                drawLine(
                    color = Color.Black.copy(alpha = 0.42f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.6f,
                )
                y += 4f
            }
            var x = 0f
            while (x < w) {
                drawLine(color = Color(0x1AFF0040), start = Offset(x, 0f), end = Offset(x, h), strokeWidth = 1f)
                drawLine(color = Color(0x1A00FF66), start = Offset(x + 2f, 0f), end = Offset(x + 2f, h), strokeWidth = 1f)
                drawLine(color = Color(0x1A00A8FF), start = Offset(x + 4f, 0f), end = Offset(x + 4f, h), strokeWidth = 1f)
                x += 6f
            }
            drawRect(color = Color(0x1200E5FF), size = size)
        }
        ShaderPreviewKind.LCD -> {
            // Handheld dot-matrix / LCD grid lines
            val step = 5f
            var y = 0f
            while (y < h) {
                drawLine(color = Color.Black.copy(alpha = 0.36f), start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1f)
                y += step
            }
            var x = 0f
            while (x < w) {
                drawLine(color = Color.Black.copy(alpha = 0.30f), start = Offset(x, 0f), end = Offset(x, h), strokeWidth = 1f)
                x += step
            }
            drawRect(color = Color(0x149BBC0F), size = size)
        }
        ShaderPreviewKind.PIXEL -> {
            // Crisp pixel-edge micro-grid contrast
            val step = 6f
            var y = 0f
            while (y < h) {
                drawLine(color = Color.Black.copy(alpha = 0.16f), start = Offset(0f, y), end = Offset(w, y), strokeWidth = 0.8f)
                y += step
            }
        }
        ShaderPreviewKind.UPSCALE -> {
            // Subtle RCAS edge clarity highlight
            drawRect(color = Color.White.copy(alpha = 0.04f), size = size)
        }
        ShaderPreviewKind.ANALOG -> {
            // NTSC chroma scan jitter + warm composite tint
            val drift = abs(sin((animTick * 1.4f).toDouble())).toFloat()
            var y = 0f
            while (y < h) {
                val shift = sin((y * 0.18f + animTick * 3f).toDouble()).toFloat() * 0.08f
                drawLine(
                    color = Color(0xFFAA44FF).copy(alpha = (0.12f + abs(shift) * drift).coerceIn(0.05f, 0.25f)),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.5f,
                )
                y += 5f
            }
            drawRect(color = Color(0x14FF8800), size = size)
        }
        ShaderPreviewKind.CUSTOM -> {
            val shimmer = 0.06f + 0.04f * sin((animTick * (PI / 2.0)).toDouble()).toFloat()
            drawRect(color = Color(0xFF00E5FF).copy(alpha = shimmer.coerceIn(0.02f, 0.15f)), size = size)
        }
        ShaderPreviewKind.OFF -> Unit
    }
}
