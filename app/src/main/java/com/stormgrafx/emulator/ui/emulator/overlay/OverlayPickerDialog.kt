package com.stormgrafx.emulator.ui.emulator.overlay

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.StormPlatformDropdown
import com.stormgrafx.emulator.ui.common.StormShaderGalleryDialog
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RetroArchShaderPreset
import com.stormgrafx.emulator.data.ShaderRepository
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.OverlayLayoutPreset
import com.stormgrafx.emulator.model.RightStickMode
import com.stormgrafx.emulator.ui.common.StormDsSwitch
import com.stormgrafx.emulator.ui.emulator.ShaderChainEditorDialog
import com.stormgrafx.emulator.ui.settings.InterlockInlineHint
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.Theme
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.grafx.NativeCore

private val SHADER_OPTIONS = listOf(
    NativeCore.FILTER_CRT_SHADOW to R.string.filter_crt_shadow,
    NativeCore.FILTER_SCANLINES to R.string.filter_crt_scanlines,
    NativeCore.FILTER_SHARP_LCD to R.string.filter_sharp_lcd,
    NativeCore.FILTER_SHARP_BILINEAR to R.string.filter_sharp_bilinear,
    NativeCore.FILTER_XBRZ_LITE to R.string.filter_xbrz_lite,
    NativeCore.FILTER_SMOOTH_BILINEAR to R.string.filter_smooth_bilinear,
    NativeCore.FILTER_NONE to R.string.filter_nearest,
    NativeCore.FILTER_FSR1 to R.string.filter_fsr1,
    NativeCore.FILTER_FSR3 to R.string.filter_fsr3,
)

internal fun OverlayLayoutPreset.labelRes(): Int = when (this) {
    OverlayLayoutPreset.TURBOPAD -> R.string.preset_turbopad
    OverlayLayoutPreset.AVENUE_PAD_6 -> R.string.preset_avenue_pad_6
    OverlayLayoutPreset.FX_PAD -> R.string.preset_fx_pad
    OverlayLayoutPreset.NEC_COMPUTER_HYBRID -> R.string.preset_nec_computer
    OverlayLayoutPreset.COMPACT_MINIMAL -> R.string.preset_compact_minimal
    OverlayLayoutPreset.FLOATING_GLASS -> R.string.preset_floating_glass
    OverlayLayoutPreset.CUSTOM -> R.string.preset_custom
}

internal fun RightStickMode.labelRes(): Int = when (this) {
    RightStickMode.AUTO -> R.string.right_stick_mode_auto
    RightStickMode.NEC_MOUSE -> R.string.right_stick_mode_nec_mouse
    RightStickMode.FACE_BUTTONS -> R.string.right_stick_mode_face_buttons
    RightStickMode.DPAD_MIRROR -> R.string.right_stick_mode_dpad_mirror
    RightStickMode.HOTKEYS -> R.string.right_stick_mode_hotkeys
    RightStickMode.OFF -> R.string.right_stick_mode_off
}

@Composable
fun OverlayPickerDialog(
    initialSystem: ConsoleSystem,
    onShaderChanged: ((ConsoleSystem, String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(initialSystem) }
    var shaderListTick by remember { mutableIntStateOf(0) }
    var showShaderChainEditor by remember { mutableStateOf(false) }

    var raPresets by remember { mutableStateOf<List<RetroArchShaderPreset>>(emptyList()) }
    var librashaderReady by remember { mutableStateOf(false) }
    var showShaderGallery by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        librashaderReady = withContext(Dispatchers.IO) {
            runCatching { NativeCore.nativeIsLibrashaderAvailable() }.getOrDefault(false)
        }
    }

    LaunchedEffect(shaderListTick) {
        raPresets = withContext(Dispatchers.IO) {
            ShaderRepository.listPresets(context)
        }
    }

    val shaderImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val docName = runCatching { DocumentFile.fromSingleUri(context, uri)?.name }.getOrNull()
                val imported = ShaderRepository.importCustomShader(context, uri, docName)
                if (imported != null) {
                    GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(retroArchShaderPath = imported.path) }
                    onShaderChanged?.invoke(activeTab, imported.path)
                    shaderListTick++
                    Toast.makeText(context, context.getString(R.string.overlay_shader_added_fmt, imported.name), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, context.getString(R.string.overlay_shader_import_fail), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val profile = GrafxPrefs.overlayStates[activeTab]?.value ?: GrafxPrefs.getOverlayProfile(activeTab)

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.overlay_title),
        subtitle = stringResource(R.string.overlay_subtitle),
        icon = Icons.Filled.Gamepad,
        iconTint = colors.green,
        fullScreen = true,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(Modifier.height(10.dp))

                // NEC 13-System Dropdown Selector with bespoke ic_plat_*.png icons
                StormPlatformDropdown(
                    selectedSystem = activeTab,
                    onSelectSystem = { activeTab = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Open Interactive Screen Size + Position + Buttons Editor
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.green)
                            .clickable {
                                val intent = Intent(context, LayoutEditorActivity::class.java).apply {
                                    putExtra("system", activeTab.name)
                                }
                                context.startActivity(intent)
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.OpenWith, contentDescription = null, tint = Color(0xFF05060A), modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.overlay_editor_btn_fmt, activeTab.label),
                                color = Color(0xFF05060A),
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                        }
                    }

                    // Enable 3D Console Shell Switch
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = stringResource(R.string.ctrl_enable_3d_shell),
                                color = colors.text,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.ctrl_enable_3d_shell_sub),
                                color = colors.text2,
                                fontSize = 10.5.sp,
                            )
                        }
                        StormDsSwitch(
                            checked = profile.enable3dShell,
                            onCheckedChange = { c -> GrafxPrefs.set3dShellEnabled(activeTab, c) },
                        )
                    }

                    // 1-Tap Screen Display Mode Presets (Fullscreen / Max Fit / 3D Skin / Integer)
                    Text(stringResource(R.string.screen_preset_title), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    val curScr = profile.portraitScreen
                    val screenPresets = listOf(
                        0 to R.string.screen_preset_skin,
                        1 to R.string.screen_preset_max_fit,
                        2 to R.string.screen_preset_fullscreen,
                        3 to R.string.screen_preset_integer,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        screenPresets.chunked(2).forEach { pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                            ) {
                                pair.forEach { (presetId, labelRes) ->
                                    val selected = !curScr.useCustom && curScr.screenPreset == presetId
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) colors.green else colors.surface2)
                                            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                                            .clickable {
                                                if (GrafxPrefs.coreConfigState.value.screenViewLocked) {
                                                    Toast.makeText(context, R.string.ctrl_screen_view_lock, Toast.LENGTH_SHORT).show()
                                                } else {
                                                    GrafxPrefs.updateOverlayProfile(activeTab) { p ->
                                                        p.copy(
                                                            portraitScreen = p.portraitScreen.copy(
                                                                useCustom = false,
                                                                screenPreset = presetId,
                                                                aspectMode = if (presetId == 2) 2 else if (presetId == 3) 1 else 0,
                                                            ),
                                                            landscapeScreen = p.landscapeScreen.copy(
                                                                useCustom = false,
                                                                screenPreset = presetId,
                                                                aspectMode = if (presetId == 2) 2 else if (presetId == 3) 1 else 0,
                                                            ),
                                                        )
                                                    }
                                                }
                                            }
                                            .padding(vertical = 8.dp, horizontal = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            stringResource(labelRes),
                                            color = if (selected) Color(0xFF05060A) else colors.text,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            softWrap = true,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.screen_hide_skin_fs), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                        StormDsSwitch(
                            checked = curScr.hideSkinInFullscreen,
                            onCheckedChange = { c ->
                                GrafxPrefs.updateOverlayProfile(activeTab) { p ->
                                    p.copy(
                                        portraitScreen = p.portraitScreen.copy(hideSkinInFullscreen = c),
                                        landscapeScreen = p.landscapeScreen.copy(hideSkinInFullscreen = c),
                                    )
                                }
                            },
                        )
                    }

                    // RetroArch .slangp Shader Selector (librashader)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.overlay_ra_shader_fmt, activeTab.label),
                                color = colors.text2,
                                fontFamily = WatermelonMono,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                if (librashaderReady) stringResource(R.string.overlay_librashader_active) else stringResource(R.string.overlay_builtin_fallback),
                                color = if (librashaderReady) Color(0xFF22C55E) else colors.text2,
                                fontSize = 10.sp,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.greenDim)
                                .border(1.dp, colors.green.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .clickable { shaderImportLauncher.launch(arrayOf("*/*")) }
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.vid_import_shader), color = colors.green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.green.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                            .clickable { showShaderGallery = true }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = colors.green, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(9.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.video_shader_catalog_title),
                                color = colors.green,
                                fontFamily = SpaceGrotesk,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(R.string.video_shader_catalog_summary),
                                color = colors.text2,
                                fontSize = 10.sp,
                                maxLines = 2,
                                softWrap = true,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.greenDim)
                            .border(1.dp, colors.green.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                            .clickable { showShaderChainEditor = true }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, tint = colors.green, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(9.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.shader_chain_editor_title),
                                color = colors.green,
                                fontFamily = SpaceGrotesk,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(R.string.shader_chain_editor_sub),
                                color = colors.text2,
                                fontSize = 10.sp,
                                maxLines = 2,
                                softWrap = true,
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        raPresets.forEach { preset ->
                            val selected = profile.retroArchShaderPath == preset.path
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.greenDim else colors.surface2)
                                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                                    .clickable {
                                        GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(retroArchShaderPath = preset.path) }
                                        runCatching { NativeCore.nativeSetRetroArchShader(preset.path) }
                                        onShaderChanged?.invoke(activeTab, preset.path)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(preset.name, color = if (selected) colors.green else colors.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                    Text(preset.description, color = colors.text2, fontSize = 10.sp)
                                }
                                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Layout Presets
                    Text(stringResource(R.string.overlay_layout_presets), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OverlayLayoutPreset.entries.forEach { preset ->
                            val selected = profile.layoutPreset.equals(preset.key, ignoreCase = true)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.greenDim else colors.surface2)
                                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                                    .clickable {
                                        GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(layoutPreset = preset.key) }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                            ) {
                                Text(stringResource(preset.labelRes()), color = if (selected) colors.green else colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Button Styles
                    Text(stringResource(R.string.overlay_button_style_fmt, activeTab.label), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ButtonThemeManager.styles.forEach { st ->
                            val selected = profile.buttonStyle.equals(st.key, ignoreCase = true)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.greenDim else colors.surface2)
                                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                                    .clickable {
                                        GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(buttonStyle = st.key) }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(Brush.verticalGradient(listOf(st.btnATop, st.btnABottom)))
                                            .border(1.dp, st.glow, CircleShape),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(Brush.verticalGradient(listOf(st.btnBTop, st.btnBBottom)))
                                            .border(1.dp, st.glow, CircleShape),
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(st.localizedLabel(), color = if (selected) colors.green else colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Built-in GLSL Shader Overlay
                    val slangpActive = profile.retroArchShaderPath.isNotBlank()
                    Text(stringResource(R.string.overlay_builtin_filter_fmt, activeTab.label), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    if (slangpActive) {
                        InterlockInlineHint(
                            message = stringResource(R.string.video_interlock_locked_by_slangp),
                            actionLabel = stringResource(R.string.video_interlock_clear_slangp),
                            isWarning = true,
                            onAction = {
                                GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(retroArchShaderPath = "") }
                                runCatching { NativeCore.nativeSetRetroArchShader("") }
                                onShaderChanged?.invoke(activeTab, "")
                            },
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SHADER_OPTIONS.forEach { (mode, titleRes) ->
                            val selected = profile.shaderOverlay == mode
                            val rowEnabled = !slangpActive
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .alpha(if (rowEnabled) 1f else 0.48f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.greenDim else colors.surface2)
                                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                                    .clickable(enabled = rowEnabled) {
                                        GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(shaderOverlay = mode, retroArchShaderPath = "") }
                                        GrafxPrefs.updateCoreConfig { it.copy(videoFilter = mode) }
                                        runCatching { NativeCore.nativeSetRetroArchShader("") }
                                        onShaderChanged?.invoke(activeTab, "")
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(stringResource(titleRes), color = if (selected) colors.green else colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                                if (selected) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    OverlayPickerControlsSection(
                        activeTab = activeTab,
                        profile = profile,
                    )
                }

        }
    }

    if (showShaderGallery) {
        StormShaderGalleryDialog(
            activeShaderPath = profile.retroArchShaderPath,
            initialPresets = raPresets,
            onApply = { chosen ->
                GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(retroArchShaderPath = chosen.path) }
                runCatching { NativeCore.nativeSetRetroArchShader(chosen.path.ifBlank { null }) }
                onShaderChanged?.invoke(activeTab, chosen.path)
                shaderListTick++
                showShaderGallery = false
            },
            onImported = { shaderListTick++ },
            onDismiss = { showShaderGallery = false },
        )
    }

    if (showShaderChainEditor) {
        ShaderChainEditorDialog(
            initialPresetPath = profile.retroArchShaderPath,
            onPresetApplied = { path ->
                GrafxPrefs.updateOverlayProfile(activeTab) { it.copy(retroArchShaderPath = path) }
                runCatching { NativeCore.nativeSetRetroArchShader(path.ifBlank { null }) }
                onShaderChanged?.invoke(activeTab, path)
                shaderListTick++
            },
            onDismiss = { showShaderChainEditor = false },
        )
    }
}
