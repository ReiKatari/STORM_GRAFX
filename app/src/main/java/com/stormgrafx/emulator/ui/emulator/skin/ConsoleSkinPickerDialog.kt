package com.stormgrafx.emulator.ui.emulator.skin

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Devices
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BezelRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.ImageBezelDef
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.StormDsSwitch
import com.stormgrafx.emulator.ui.common.WatermelonSwitch
import com.stormgrafx.emulator.ui.common.StormPlatformDropdown
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SkinPickerCategory {
    ARTISTIC_BEZELS,
    SHELLS_3D,
}

@Composable
fun UnifiedSkinBezelDialog(
    initialSystem: ConsoleSystem,
    onDismiss: () -> Unit,
    initialCategoryOverride: SkinPickerCategory? = null,
) {
    ConsoleSkinPickerDialog(
        initialSystem = initialSystem,
        onDismiss = onDismiss,
        initialCategoryOverride = initialCategoryOverride,
    )
}

@Composable
fun BezelPickerDialog(
    initialSystem: ConsoleSystem,
    onDismiss: () -> Unit,
) {
    UnifiedSkinBezelDialog(
        initialSystem = initialSystem,
        onDismiss = onDismiss,
        initialCategoryOverride = SkinPickerCategory.ARTISTIC_BEZELS,
    )
}

@Composable
fun ConsoleSkinPickerDialog(
    initialSystem: ConsoleSystem,
    onDismiss: () -> Unit,
    initialCategoryOverride: SkinPickerCategory? = null,
) {
    val colors = watermelon
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(initialSystem) }
    var bezelListTick by remember { mutableIntStateOf(0) }

    val activeProfile = GrafxPrefs.overlayStates[activeTab]?.value ?: GrafxPrefs.getOverlayProfile(activeTab)
    val rawSkinKey = GrafxPrefs.skinStates[activeTab]?.value ?: GrafxPrefs.defaultSkinFor(activeTab)
    val selectedKey = if (!activeProfile.enable3dShell) {
        GrafxSkinId.NONE.key
    } else {
        rawSkinKey
    }

    var activeCategory by remember {
        mutableStateOf(
            initialCategoryOverride ?: if (BezelRepository.isImageBezelKey(rawSkinKey) || rawSkinKey.equals(GrafxSkinId.NONE.key, ignoreCase = true)) {
                SkinPickerCategory.ARTISTIC_BEZELS
            } else {
                SkinPickerCategory.SHELLS_3D
            },
        )
    }

    val dimming = GrafxPrefs.skinDimmingStates[activeTab]?.intValue ?: 100
    val autoOrient by GrafxPrefs.autoSkinBezelState
    val skins = remember(activeTab) { GrafxSkinId.forSystem(activeTab) }
    val bezels = remember(activeTab, bezelListTick) { BezelRepository.forSystem(activeTab, context) }

    val bezelImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val items = uris.map { uri ->
                    val name = runCatching { DocumentFile.fromSingleUri(context, uri)?.name }.getOrNull()
                    uri to name
                }
                val imported = BezelRepository.importCustomBezels(context, items)
                if (imported != null) {
                    GrafxPrefs.setSkinKey(activeTab, imported.key)
                    bezelListTick++
                    Toast.makeText(
                        context,
                        context.getString(R.string.skin_bezel_imported_fmt, imported.title),
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    Toast.makeText(
                        context,
                        context.getString(R.string.skin_bezel_import_fail),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.skin_bezel_unified_title),
        subtitle = stringResource(R.string.skin_bezel_unified_desc),
        icon = Icons.Filled.Devices,
        iconTint = colors.green,
        fullScreen = true,
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // NEC 13-System Dropdown Selector with bespoke ic_plat_*.png icons
            item(span = { GridItemSpan(2) }) {
                StormPlatformDropdown(
                    selectedSystem = activeTab,
                    onSelectSystem = { activeTab = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Master Enable Console Bezel / 3D Shell Switch
            item(span = { GridItemSpan(2) }) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = stringResource(R.string.ctrl_enable_3d_shell),
                            color = colors.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.ctrl_enable_3d_shell_sub),
                            color = colors.text2,
                            fontSize = 11.sp,
                        )
                    }
                    StormDsSwitch(
                        checked = activeProfile.enable3dShell,
                        onCheckedChange = { checked -> GrafxPrefs.set3dShellEnabled(activeTab, checked) },
                    )
                }
            }

            // Auto Portrait 3D Skin <-> Landscape Bezel Toggle
            item(span = { GridItemSpan(2) }) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (autoOrient) colors.green.copy(alpha = 0.12f) else colors.surface2)
                        .border(
                            width = 1.dp,
                            color = if (autoOrient) colors.green.copy(alpha = 0.6f) else colors.line,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clickable { GrafxPrefs.setAutoSkinBezelOrientation(!autoOrient) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = stringResource(R.string.auto_skin_bezel_title),
                            color = colors.text,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.auto_skin_bezel_sub),
                            color = colors.text2,
                            fontSize = 10.5.sp,
                        )
                        Text(
                            text = stringResource(R.string.skin_bezel_auto_cascade_hint),
                            color = colors.text2.copy(alpha = 0.85f),
                            fontSize = 10.sp,
                        )
                    }
                    WatermelonSwitch(
                        checked = autoOrient,
                        onCheckedChange = { GrafxPrefs.setAutoSkinBezelOrientation(it) },
                    )
                }
            }

            // Night dimming slider
            item(span = { GridItemSpan(2) }) {
                Column(modifier = Modifier.padding(horizontal = 2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.skin_brightness_fmt, activeTab.label), color = colors.text2, fontSize = 12.sp)
                        Text("$dimming%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = dimming.toFloat(),
                        onValueChange = { GrafxPrefs.setSkinDimming(activeTab, it.toInt()) },
                        valueRange = 30f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.green,
                            activeTrackColor = colors.green,
                            inactiveTrackColor = colors.surface3,
                        ),
                    )
                }
            }

            // Sub-tabs: Artistic Bezels vs 3D Shells
            item(span = { GridItemSpan(2) }) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                ) {
                    listOf(
                        SkinPickerCategory.ARTISTIC_BEZELS to R.string.skin_tab_artistic_bezels,
                        SkinPickerCategory.SHELLS_3D to R.string.skin_tab_3d_shells,
                    ).forEach { (cat, labelRes) ->
                        val selected = activeCategory == cat
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) colors.green else colors.surface2)
                                .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                                .clickable { activeCategory = cat }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                color = if (selected) Color(0xFF05060A) else colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                softWrap = true,
                            )
                        }
                    }
                }
            }

            if (activeCategory == SkinPickerCategory.ARTISTIC_BEZELS) {
                item(span = { GridItemSpan(2) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(colors.greenDim)
                                .border(1.dp, colors.green.copy(alpha = 0.65f), RoundedCornerShape(9.dp))
                                .clickable { bezelImportLauncher.launch(arrayOf("*/*")) }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = colors.green, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.skin_import_bezel),
                                    color = colors.green,
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                // Explicit "None / Без безела" card inside the full-screen scrollable grid
                item(key = "${activeTab.name}_bezel_none") {
                    val isNoneSelected = selectedKey.equals(GrafxSkinId.NONE.key, ignoreCase = true)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isNoneSelected) colors.green.copy(alpha = 0.14f) else colors.surface2)
                            .border(
                                width = if (isNoneSelected) 2.dp else 1.dp,
                                color = if (isNoneSelected) colors.green else colors.line,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable {
                                GrafxPrefs.setSkinKey(activeTab, GrafxSkinId.NONE.key)
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF070A12))
                                .border(0.8.dp, colors.line, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRoundRect(
                                    color = Color(0xFF334155),
                                    topLeft = Offset(10f, 10f),
                                    size = Size((size.width - 20f).coerceAtLeast(8f), (size.height - 20f).coerceAtLeast(8f)),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f),
                                )
                            }
                            Text(
                                text = stringResource(R.string.screen_preset_fullscreen),
                                color = Color(0xFF94A3B8),
                                fontFamily = WatermelonMono,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                softWrap = true,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                            if (isNoneSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(5.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(colors.green),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.skin_bezel_none),
                            color = if (isNoneSelected) colors.green else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.sp,
                            fontWeight = if (isNoneSelected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            minLines = 2,
                            softWrap = true,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 14.sp,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                        )
                    }
                }

                items(bezels, key = { "${activeTab.name}_${it.key}" }) { bezel ->
                    val isSelected = bezel.key.equals(selectedKey, ignoreCase = true)
                    val accentCol = remember(bezel.accentHex) {
                        runCatching { Color(android.graphics.Color.parseColor(bezel.accentHex)) }
                            .getOrDefault(colors.green)
                    }
                    val styleLabelRes = when (bezel.variantStyle) {
                        "hardware_art" -> R.string.skin_bezel_style_hardware_art
                        "classic_cartridge" -> R.string.skin_bezel_style_classic_cartridge
                        "super_border" -> R.string.skin_bezel_style_super_border
                        "cyber_arcade" -> R.string.skin_bezel_style_cyber_arcade
                        "museum_dark" -> R.string.skin_bezel_style_museum_dark
                        "retro_magazine" -> R.string.skin_bezel_style_retro_magazine
                        "hardware_studio" -> R.string.skin_bezel_style_hardware_studio
                        "jp_edition" -> R.string.skin_bezel_style_jp_edition
                        "crt_monitor" -> R.string.skin_bezel_style_crt_monitor
                        "custom" -> R.string.skin_bezel_style_custom
                        else -> R.string.skin_bezel_style_side_art
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) colors.green.copy(alpha = 0.14f) else colors.surface2)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) colors.green else colors.line,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable {
                                GrafxPrefs.setSkinKey(activeTab, bezel.key)
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF070A12))
                                .border(0.8.dp, colors.line, RoundedCornerShape(10.dp)),
                        ) {
                            BezelThumbnailPreview(
                                bezel = bezel,
                                dimming = dimming,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(5.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color(0xCC090D16))
                                    .border(0.75.dp, accentCol.copy(alpha = 0.7f), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = stringResource(styleLabelRes),
                                    color = accentCol,
                                    fontFamily = WatermelonMono,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(5.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(colors.green),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = bezel.title,
                            color = if (isSelected) colors.green else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            minLines = 2,
                            softWrap = true,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 14.sp,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                        )
                    }
                }
            } else {
                // 2-Column Live Canvas Preview Grid for Procedural 3D Hardware Shells
                items(skins, key = { "${activeTab.name}_${it.key}" }) { skin ->
                    val isSelected = skin.key.equals(selectedKey, ignoreCase = true)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) colors.green.copy(alpha = 0.14f) else colors.surface2)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) colors.green else colors.line,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable {
                                GrafxPrefs.setSkinKey(activeTab, skin.key)
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.85f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0A0E17))
                                .border(0.8.dp, colors.line, RoundedCornerShape(10.dp)),
                        ) {
                            SkinMiniPreview(
                                system = activeTab,
                                skinId = skin,
                                dimming = dimming,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(colors.green),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = skin.localizedLabel(context),
                            color = if (isSelected) colors.green else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            minLines = 2,
                            softWrap = true,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 14.sp,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BezelThumbnailPreview(
    bezel: ImageBezelDef,
    dimming: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val thumbBmp by produceState<Bitmap?>(initialValue = null, key1 = bezel.key) {
        value = withContext(Dispatchers.IO) {
            BezelRepository.loadBezelThumbnail(context, bezel.key, maxWidth = 360)
        }
    }
    val dimFactor = dimming.coerceIn(30, 100) / 100f
    val colorFilter = remember(dimFactor) {
        ColorFilter.colorMatrix(
            ColorMatrix().apply { setToScale(dimFactor, dimFactor, dimFactor, 1f) },
        )
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cw = bezel.canvasW.coerceAtLeast(1).toFloat()
            val ch = bezel.canvasH.coerceAtLeast(1).toFloat()
            val l = (bezel.cutLeft / cw) * w
            val t = (bezel.cutTop / ch) * h
            val r = (bezel.cutRight / cw) * w
            val b = (bezel.cutBottom / ch) * h
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0F2B46), Color(0xFF1D4E89), Color(0xFF38BDF8)),
                    startY = t,
                    endY = b,
                ),
                topLeft = Offset(l, t),
                size = Size((r - l).coerceAtLeast(8f), (b - t).coerceAtLeast(8f)),
            )
        }
        val bmp = thumbBmp
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = bezel.title,
                contentScale = ContentScale.FillBounds,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun SkinMiniPreview(
    system: ConsoleSystem,
    skinId: GrafxSkinId,
    dimming: Int,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier) {
        val wPx = with(density) { maxWidth.toPx() }.toInt().coerceAtLeast(1)
        val hPx = with(density) { maxHeight.toPx() }.toInt().coerceAtLeast(1)
        val natW = if (system.isComputer) 640 else 256
        val natH = if (system.isComputer) 400 else 240
        val rect = remember(wPx, hPx, system, skinId) {
            computeGameViewportRect(wPx, hPx, system, skinId, 0, natW, natH)
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (skinId == GrafxSkinId.NONE) {
                drawRoundRect(
                    color = Color(0xFF334155),
                    topLeft = Offset(10f, 10f),
                    size = Size((size.width - 20f).coerceAtLeast(8f), (size.height - 20f).coerceAtLeast(8f)),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f),
                )
            } else {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF0F2B46), Color(0xFF1D4E89), Color(0xFF38BDF8)),
                        startY = rect.top,
                        endY = rect.bottom,
                    ),
                    topLeft = Offset(rect.left, rect.top),
                    size = Size(rect.width, rect.height),
                )
            }
        }
        if (skinId == GrafxSkinId.NONE) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.screen_preset_fullscreen),
                    color = Color(0xFF94A3B8),
                    fontFamily = WatermelonMono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    softWrap = true,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
        ConsoleSkinOverlayView(
            skinId = skinId,
            screenRect = rect,
            dimmingPercent = dimming,
            modifier = Modifier.fillMaxSize(),
            system = system,
        )
    }
}
