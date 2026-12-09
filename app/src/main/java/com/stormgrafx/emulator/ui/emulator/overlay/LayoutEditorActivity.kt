package com.stormgrafx.emulator.ui.emulator.overlay

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BezelRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.ui.common.stormTopSystemBarInsets
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.CustomControlPos
import com.stormgrafx.emulator.model.OrientationControlsLayout
import com.stormgrafx.emulator.model.OverlayLayoutPreset
import com.stormgrafx.emulator.model.RightStickMode
import com.stormgrafx.emulator.model.ScreenRectConfig
import com.stormgrafx.emulator.model.SystemOverlayProfile
import com.stormgrafx.emulator.ui.common.StormBackButtonBottomPadding
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.StormDsSwitch
import com.stormgrafx.emulator.ui.common.StormModalBackBarReservedHeight
import com.stormgrafx.emulator.ui.common.UnifiedBackButton
import com.stormgrafx.emulator.ui.common.stormBottomSystemBarPadding
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.common.stormTopSystemBarPadding
import com.stormgrafx.emulator.ui.emulator.skin.ConsoleSkinOverlayView
import com.stormgrafx.emulator.ui.emulator.skin.GrafxSkinId
import com.stormgrafx.emulator.ui.emulator.skin.computeGameViewportRect
import com.stormgrafx.emulator.ui.theme.AppOrientationManager
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.StormWatermelonTheme
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlin.math.roundToInt

class LayoutEditorActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) {
            AppOrientationManager.applyToActivity(this)
        }
        AppThemeManager.applyEdgeToEdgeTheme(this)
        val systemName = intent.getStringExtra("system") ?: ConsoleSystem.TG16.name
        val initialSystem = runCatching { ConsoleSystem.valueOf(systemName) }.getOrDefault(ConsoleSystem.TG16)

        setContent {
            StormWatermelonTheme {
                LayoutEditorScreen(
                    initialSystem = initialSystem,
                    onDone = { finish() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (AppOrientationManager.isLocked()) {
            AppOrientationManager.applyToActivity(this)
        }
        AppThemeManager.applyImmersiveFullscreen(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) AppThemeManager.applyImmersiveFullscreen(this)
    }
}

private const val GRID_SNAP_STEP = 0.025f

private enum class EditableControlId(
    @StringRes val labelRes: Int? = null,
    val fallbackLabel: String = "",
) {
    DPAD(labelRes = R.string.qbtn_dpad_stick),
    FACE_CLUSTER(labelRes = R.string.qbtn_face_buttons),
    BTN_I(fallbackLabel = "I"),
    BTN_II(fallbackLabel = "II"),
    RIGHT_STICK(labelRes = R.string.qbtn_right_stick),
    SELECT(labelRes = R.string.qbtn_select),
    RUN(labelRes = R.string.qbtn_run),
    TURBO_II(fallbackLabel = "T-II"),
    TURBO_I(fallbackLabel = "T-I"),
    KEYBOARD(labelRes = R.string.qbtn_keyboard),
    MEDIA(labelRes = R.string.qbtn_media),
    SIX_BTN(labelRes = R.string.qbtn_six_btn),
    MOUSE(labelRes = R.string.qbtn_mouse),
    REWIND(labelRes = R.string.qbtn_rewind),
    FAST_FORWARD(labelRes = R.string.qbtn_ff),
    QUICK_SAVE(labelRes = R.string.qbtn_qsave),
    QUICK_LOAD(labelRes = R.string.qbtn_qload),
    SCREENSHOT(labelRes = R.string.qbtn_screenshot),
    TRANSLATE(labelRes = R.string.qbtn_translate),
    MENU(labelRes = R.string.qbtn_menu),
    ;

    @Composable
    fun displayLabel(): String = if (labelRes != null) stringResource(labelRes) else fallbackLabel
}

private fun snapFraction(v: Float, enabled: Boolean, min: Float, max: Float): Float {
    val snapped = if (enabled) (v / GRID_SNAP_STEP).roundToInt() * GRID_SNAP_STEP else v
    return snapped.coerceIn(min, max)
}

@Composable
private fun LayoutEditorScreen(
    initialSystem: ConsoleSystem,
    onDone: () -> Unit,
) {
    val colors = watermelon
    var activeSystem by remember { mutableStateOf(initialSystem) }
    val initialSnapshots = remember {
        ConsoleSystem.entries.associateWith { GrafxPrefs.getOverlayProfile(it) }
    }
    var draftProfiles by remember { mutableStateOf(initialSnapshots) }
    val undoStack = remember { mutableStateListOf<Pair<ConsoleSystem, SystemOverlayProfile>>() }
    var panelExpanded by remember { mutableStateOf(false) }
    var panelTab by remember { mutableStateOf(0) } // 0 = Screen, 1 = Controls & Sticks
    var selectedControl by remember { mutableStateOf<EditableControlId?>(null) }
    var toolbarAtBottom by remember { mutableStateOf(false) }
    var snapToGrid by remember { mutableStateOf(false) }
    var liveTestMode by remember { mutableStateOf(false) }
    var livePressedLabel by remember { mutableStateOf<String?>(null) }
    var showUnsavedDialog by remember { mutableStateOf(false) }

    val profile = draftProfiles[activeSystem] ?: GrafxPrefs.getOverlayProfile(activeSystem)
    val hasUnsavedChanges = remember(draftProfiles, initialSnapshots) {
        ConsoleSystem.entries.any { draftProfiles[it] != initialSnapshots[it] }
    }

    fun pushUndoSnapshot() {
        if (undoStack.size >= 40) undoStack.removeAt(0)
        undoStack.add(activeSystem to profile)
    }

    fun setDraftProfile(next: SystemOverlayProfile, recordUndo: Boolean = true) {
        if (next == profile) return
        if (recordUndo) pushUndoSnapshot()
        draftProfiles = draftProfiles + (activeSystem to next)
    }

    fun saveAllAndExit() {
        ConsoleSystem.entries.forEach { sys ->
            val draft = draftProfiles[sys]
            if (draft != null && draft != initialSnapshots[sys]) {
                GrafxPrefs.saveOverlayProfile(sys, draft)
                if (draft.enable3dShell) {
                    val curSkin = GrafxPrefs.getSkinKey(sys)
                    if (curSkin.isBlank() || curSkin.equals(GrafxSkinId.NONE.key, ignoreCase = true)) {
                        val nextSkin = draft.skinId.takeIf {
                            it.isNotBlank() && !it.equals(GrafxSkinId.NONE.key, ignoreCase = true)
                        } ?: GrafxPrefs.recommendedSkinFor(sys)
                        GrafxPrefs.setSkinKey(sys, nextSkin)
                    }
                }
            }
        }
        onDone()
    }

    fun handleExitRequest() {
        if (hasUnsavedChanges) {
            showUnsavedDialog = true
        } else {
            onDone()
        }
    }

    BackHandler(onBack = ::handleExitRequest)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05070E)),
    ) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val isLandscape = w > h
        val density = LocalDensity.current

        val currentScreenCfg = if (isLandscape) profile.landscapeScreen else profile.portraitScreen
        val currentControls = if (isLandscape) profile.landscapeControls else profile.portraitControls

        fun updateScreenCfg(recordUndo: Boolean = true, transform: (ScreenRectConfig) -> ScreenRectConfig) {
            val nextCfg = transform(currentScreenCfg)
            val next = if (isLandscape) {
                profile.copy(landscapeScreen = nextCfg)
            } else {
                profile.copy(portraitScreen = nextCfg)
            }
            setDraftProfile(next, recordUndo = recordUndo)
        }

        fun updateControls(
            recordUndo: Boolean = true,
            markAuxCustom: Boolean = false,
            transform: (OrientationControlsLayout) -> OrientationControlsLayout,
        ) {
            val nextCtrl = transform(currentControls)
            val next = if (isLandscape) {
                profile.copy(
                    layoutPreset = OverlayLayoutPreset.CUSTOM.key,
                    useCustomPositionsForAux = profile.useCustomPositionsForAux || markAuxCustom,
                    landscapeControls = nextCtrl,
                )
            } else {
                profile.copy(
                    layoutPreset = OverlayLayoutPreset.CUSTOM.key,
                    useCustomPositionsForAux = profile.useCustomPositionsForAux || markAuxCustom,
                    portraitControls = nextCtrl,
                )
            }
            setDraftProfile(next, recordUndo = recordUndo)
        }

        val nativeW = if (activeSystem.isComputer) 640 else 256
        val nativeH = if (activeSystem.isComputer) 400 else 240
        val rawSkinKey = GrafxPrefs.skinStates[activeSystem]?.value ?: GrafxPrefs.getSkinKey(activeSystem)
        val resolvedSkinKey = if (
            profile.enable3dShell &&
            (rawSkinKey.isBlank() || rawSkinKey.equals(GrafxSkinId.NONE.key, ignoreCase = true))
        ) {
            profile.skinId.takeIf { it.isNotBlank() && !it.equals(GrafxSkinId.NONE.key, ignoreCase = true) }
                ?: GrafxPrefs.recommendedSkinFor(activeSystem)
        } else {
            rawSkinKey
        }
        val isArtisticBezel = BezelRepository.isImageBezelKey(resolvedSkinKey)
        val hideSkinNow = currentScreenCfg.hideSkinInFullscreen && if (isArtisticBezel) {
            currentScreenCfg.screenPreset == 2 ||
                (currentScreenCfg.useCustom && currentScreenCfg.widthFraction >= 0.96f && currentScreenCfg.heightFraction >= 0.88f)
        } else {
            currentScreenCfg.screenPreset == 1 ||
                currentScreenCfg.screenPreset == 2 ||
                (currentScreenCfg.useCustom && currentScreenCfg.widthFraction >= 0.96f && currentScreenCfg.heightFraction >= 0.88f)
        }
        val effectiveSkinKey = if (profile.enable3dShell && !hideSkinNow) resolvedSkinKey else GrafxSkinId.NONE.key
        val baseSkinId = if (profile.enable3dShell && !isArtisticBezel) {
            GrafxSkinId.fromKey(resolvedSkinKey, activeSystem)
        } else {
            GrafxSkinId.NONE
        }
        val effectiveSkinId = if (hideSkinNow) GrafxSkinId.NONE else baseSkinId
        val statusTopSafePx = stormTopSystemBarInsets().getTop(density).toFloat()
        val safeDrawing = WindowInsets.safeDrawing
        val layoutDirection = LocalLayoutDirection.current
        val safeLeftPx = safeDrawing.getLeft(density, layoutDirection).toFloat()
        val safeRightPx = safeDrawing.getRight(density, layoutDirection).toFloat()
        val safeBottomPx = safeDrawing.getBottom(density).toFloat()
        val viewportRect = computeGameViewportRect(
            containerW = w.roundToInt(),
            containerH = h.roundToInt(),
            system = activeSystem,
            skinId = effectiveSkinId,
            aspectMode = currentScreenCfg.aspectMode,
            nativeW = nativeW,
            nativeH = nativeH,
            customScreen = currentScreenCfg,
            skinKey = effectiveSkinKey,
            statusTopSafePx = statusTopSafePx,
            safeLeftPx = safeLeftPx,
            safeRightPx = safeRightPx,
            safeBottomPx = safeBottomPx,
            reserveLandscapeSideRails = true,
            reserveTopHotkeyBar = true,
        )

        if (effectiveSkinId != GrafxSkinId.NONE || BezelRepository.isImageBezelKey(effectiveSkinKey)) {
            ConsoleSkinOverlayView(
                skinId = effectiveSkinId,
                screenRect = viewportRect,
                dimmingPercent = GrafxPrefs.getSkinDimming(activeSystem),
                modifier = Modifier.fillMaxSize(),
                skinKey = effectiveSkinKey,
            )
        }

        // Alignment center snap guides + optional 2.5% snap grid overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (snapToGrid) {
                val gridStep = 0.05f
                var gx = gridStep
                while (gx < 1f) {
                    drawLine(
                        color = colors.green.copy(alpha = 0.14f),
                        start = Offset(size.width * gx, 0f),
                        end = Offset(size.width * gx, size.height),
                        strokeWidth = 1f,
                    )
                    gx += gridStep
                }
                var gy = gridStep
                while (gy < 1f) {
                    drawLine(
                        color = colors.green.copy(alpha = 0.14f),
                        start = Offset(0f, size.height * gy),
                        end = Offset(size.width, size.height * gy),
                        strokeWidth = 1f,
                    )
                    gy += gridStep
                }
            }
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
            drawLine(
                color = colors.green.copy(alpha = 0.24f),
                start = Offset(size.width / 2f, 0f),
                end = Offset(size.width / 2f, size.height),
                strokeWidth = 1.5f,
                pathEffect = dash,
            )
            drawLine(
                color = colors.green.copy(alpha = 0.24f),
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 1.5f,
                pathEffect = dash,
            )
        }

        // INTERACTIVE DRAGGABLE & RESIZABLE GAME SCREEN FRAME
        val vpWidthDp = with(density) { viewportRect.width.toDp() }
        val vpHeightDp = with(density) { viewportRect.height.toDp() }
        val latestW by rememberUpdatedState(w)
        val latestH by rememberUpdatedState(h)
        val latestViewportRect by rememberUpdatedState(viewportRect)
        val latestScreenCfg by rememberUpdatedState(currentScreenCfg)
        val latestSnapToGrid by rememberUpdatedState(snapToGrid)
        val latestLiveTest by rememberUpdatedState(liveTestMode)
        val latestPushUndo by rememberUpdatedState(::pushUndoSnapshot)
        val latestUpdateScreenCfg by rememberUpdatedState(::updateScreenCfg)
        Box(
            modifier = Modifier
                .offset { IntOffset(viewportRect.left.roundToInt(), viewportRect.top.roundToInt()) }
                .size(width = vpWidthDp, height = vpHeightDp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xBB0F172A))
                .border(2.dp, colors.green, RoundedCornerShape(8.dp))
                .pointerInput(activeSystem, isLandscape, liveTestMode) {
                    if (latestLiveTest) return@pointerInput
                    detectDragGestures(
                        onDragStart = { latestPushUndo() },
                    ) { change, dragAmount ->
                        change.consume()
                        val cw = latestW
                        val ch = latestH
                        val vr = latestViewportRect
                        val curCx = (vr.left + vr.width / 2f) / cw
                        val curCy = (vr.top + vr.height / 2f) / ch
                        val curWf = vr.width / cw
                        val curHf = vr.height / ch
                        var nx = snapFraction(curCx + dragAmount.x / cw, latestSnapToGrid, 0.05f, 0.95f)
                        val ny = snapFraction(curCy + dragAmount.y / ch, latestSnapToGrid, 0.05f, 0.95f)
                        if (kotlin.math.abs(nx - 0.5f) < 0.018f) nx = 0.5f
                        latestUpdateScreenCfg(false) {
                            it.copy(
                                useCustom = true,
                                screenPreset = 4,
                                centerX = nx,
                                centerY = ny,
                                widthFraction = if (it.useCustom) it.widthFraction else curWf.coerceIn(0.20f, 1.0f),
                                heightFraction = if (it.useCustom) it.heightFraction else curHf.coerceIn(0.20f, 1.0f),
                            )
                        }
                    }
                },
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.align(Alignment.Center).padding(6.dp),
            ) {
                Icon(Icons.Filled.OpenWith, contentDescription = null, tint = colors.green, modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.layout_screen_title_fmt,
                        activeSystem.label,
                        stringResource(if (isLandscape) R.string.layout_landscape else R.string.layout_portrait),
                    ),
                    color = Color.White,
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
                Text(
                    text = "${viewportRect.width.roundToInt()}x${viewportRect.height.roundToInt()} px | ${currentScreenCfg.rotationDeg}°",
                    color = colors.green,
                    fontFamily = WatermelonMono,
                    fontSize = 10.sp,
                )
                Text(
                    text = stringResource(R.string.layout_drag_hint),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 9.5.sp,
                )
            }

            // Bottom-Right Resize Handle
            if (!liveTestMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(36.dp)
                        .clip(RoundedCornerShape(topStart = 10.dp))
                        .background(colors.green)
                        .pointerInput(activeSystem, isLandscape) {
                            detectDragGestures(
                                onDragStart = { latestPushUndo() },
                            ) { change, dragAmount ->
                                change.consume()
                                val cw = latestW
                                val ch = latestH
                                val vr = latestViewportRect
                                val cfgSnap = latestScreenCfg
                                val curWf = if (cfgSnap.useCustom) cfgSnap.widthFraction else (vr.width / cw)
                                val curHf = if (cfgSnap.useCustom) cfgSnap.heightFraction else (vr.height / ch)
                                val nwf = snapFraction(curWf + (dragAmount.x * 1.6f) / cw, latestSnapToGrid, 0.20f, 1.0f)
                                val nhf = snapFraction(curHf + (dragAmount.y * 1.6f) / ch, latestSnapToGrid, 0.20f, 1.0f)
                                latestUpdateScreenCfg(false) {
                                    it.copy(
                                        useCustom = true,
                                        screenPreset = 4,
                                        widthFraction = nwf,
                                        heightFraction = nhf,
                                    )
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("⤡", color = Color(0xFF05060A), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }
            }
        }

        // Draggable Main Virtual Controls (per-orientation)
        val dpadLabel = stringResource(if (profile.useAnalogStick) R.string.layout_stick else R.string.layout_dpad)
        if (profile.showDpad) {
            DraggableNode(
                label = dpadLabel,
                pos = currentControls.dpadPos,
                containerW = w,
                containerH = h,
                sizeDp = 108,
                accent = colors.green,
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == dpadLabel,
                isSelected = selectedControl == EditableControlId.DPAD,
                onSelect = { selectedControl = EditableControlId.DPAD },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) dpadLabel else if (livePressedLabel == dpadLabel) null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false) { it.copy(dpadPos = next) } },
            )
        }

        val showSix = profile.showSixButtons ||
            activeSystem == ConsoleSystem.PCFX ||
            profile.layoutPreset.equals("avenue_pad_6", ignoreCase = true) ||
            profile.layoutPreset.equals("fx_pad", ignoreCase = true)

        if (profile.showFaceButtons) {
            if (profile.separateFaceButtons && !showSix) {
                DraggableNode(
                    label = "I",
                    pos = currentControls.btnAPos,
                    containerW = w,
                    containerH = h,
                    sizeDp = 70,
                    accent = colors.green,
                    snapToGrid = snapToGrid,
                    liveTestMode = liveTestMode,
                    isLivePressed = livePressedLabel == "I",
                    isSelected = selectedControl == EditableControlId.BTN_I,
                    onSelect = { selectedControl = EditableControlId.BTN_I },
                    onLivePressChange = { pressed ->
                        livePressedLabel = if (pressed) "I" else if (livePressedLabel == "I") null else livePressedLabel
                    },
                    onDragStart = { pushUndoSnapshot() },
                    onMove = { next -> updateControls(recordUndo = false) { it.copy(btnAPos = next) } },
                )
                DraggableNode(
                    label = "II",
                    pos = currentControls.btnBPos,
                    containerW = w,
                    containerH = h,
                    sizeDp = 70,
                    accent = colors.red,
                    snapToGrid = snapToGrid,
                    liveTestMode = liveTestMode,
                    isLivePressed = livePressedLabel == "II",
                    isSelected = selectedControl == EditableControlId.BTN_II,
                    onSelect = { selectedControl = EditableControlId.BTN_II },
                    onLivePressChange = { pressed ->
                        livePressedLabel = if (pressed) "II" else if (livePressedLabel == "II") null else livePressedLabel
                    },
                    onDragStart = { pushUndoSnapshot() },
                    onMove = { next -> updateControls(recordUndo = false) { it.copy(btnBPos = next) } },
                )
            } else {
                val faceLbl = if (showSix) "I..VI" else "II / I"
                DraggableNode(
                    label = faceLbl,
                    pos = currentControls.abPos,
                    containerW = w,
                    containerH = h,
                    sizeDp = if (showSix) 122 else 108,
                    accent = colors.red,
                    snapToGrid = snapToGrid,
                    liveTestMode = liveTestMode,
                    isLivePressed = livePressedLabel == faceLbl,
                    isSelected = selectedControl == EditableControlId.FACE_CLUSTER,
                    onSelect = { selectedControl = EditableControlId.FACE_CLUSTER },
                    onLivePressChange = { pressed ->
                        livePressedLabel = if (pressed) faceLbl else if (livePressedLabel == faceLbl) null else livePressedLabel
                    },
                    onDragStart = { pushUndoSnapshot() },
                    onMove = { next -> updateControls(recordUndo = false) { it.copy(abPos = next) } },
                )
            }
        }

        // Virtual Right Stick node
        val rStickLbl = stringResource(R.string.qbtn_right_stick)
        if (profile.showRightStick && profile.rightStickMode != RightStickMode.OFF) {
            DraggableNode(
                label = rStickLbl,
                pos = currentControls.rightStickPos,
                containerW = w,
                containerH = h,
                sizeDp = 74,
                accent = Color(0xFF38BDF8),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == rStickLbl,
                isSelected = selectedControl == EditableControlId.RIGHT_STICK,
                onSelect = { selectedControl = EditableControlId.RIGHT_STICK },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) rStickLbl else if (livePressedLabel == rStickLbl) null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false, markAuxCustom = true) { it.copy(rightStickPos = next) } },
            )
        }

        // Separate draggable SELECT, RUN, and Turbo switches
        val selectLbl = stringResource(R.string.qbtn_select)
        if (profile.showSelectBtn) {
            DraggableNode(
                label = selectLbl,
                pos = currentControls.selectPos,
                containerW = w,
                containerH = h,
                sizeDp = 70,
                accent = colors.green,
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == selectLbl,
                isSelected = selectedControl == EditableControlId.SELECT,
                onSelect = { selectedControl = EditableControlId.SELECT },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) selectLbl else if (livePressedLabel == selectLbl) null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false) { it.copy(selectPos = next) } },
            )
        }
        val runLbl = stringResource(R.string.qbtn_run)
        if (profile.showStartBtn) {
            DraggableNode(
                label = runLbl,
                pos = currentControls.startPos,
                containerW = w,
                containerH = h,
                sizeDp = 70,
                accent = colors.green,
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == runLbl,
                isSelected = selectedControl == EditableControlId.RUN,
                onSelect = { selectedControl = EditableControlId.RUN },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) runLbl else if (livePressedLabel == runLbl) null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false) { it.copy(startPos = next) } },
            )
        }

        if (profile.showTurboSwitches && !activeSystem.isComputer) {
            DraggableNode(
                label = "T-II",
                pos = currentControls.turboIIPos,
                containerW = w,
                containerH = h,
                sizeDp = 58,
                accent = Color(0xFFF59E0B),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == "T-II",
                isSelected = selectedControl == EditableControlId.TURBO_II,
                onSelect = { selectedControl = EditableControlId.TURBO_II },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) "T-II" else if (livePressedLabel == "T-II") null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false, markAuxCustom = true) { it.copy(turboIIPos = next) } },
            )
            DraggableNode(
                label = "T-I",
                pos = currentControls.turboIPos,
                containerW = w,
                containerH = h,
                sizeDp = 58,
                accent = Color(0xFFF59E0B),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == "T-I",
                isSelected = selectedControl == EditableControlId.TURBO_I,
                onSelect = { selectedControl = EditableControlId.TURBO_I },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) "T-I" else if (livePressedLabel == "T-I") null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false, markAuxCustom = true) { it.copy(turboIPos = next) } },
            )
        }

        // Auxiliary toggle nodes (KBD, DISC/DISK, 6B, MOUSE)
        val kbdLbl = stringResource(R.string.qbtn_keyboard)
        if (activeSystem.isComputer || profile.showKeyboardBtn) {
            DraggableIconNode(
                icon = Icons.Filled.Keyboard,
                label = kbdLbl,
                pos = currentControls.keyboardBtnPos,
                containerW = w,
                containerH = h,
                accent = colors.green,
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == kbdLbl,
                isSelected = selectedControl == EditableControlId.KEYBOARD,
                onSelect = { selectedControl = EditableControlId.KEYBOARD },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) kbdLbl else if (livePressedLabel == kbdLbl) null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false, markAuxCustom = true) { it.copy(keyboardBtnPos = next) } },
            )
        }
        val supportsMedia = activeSystem.isComputer || activeSystem == ConsoleSystem.TGCD || activeSystem == ConsoleSystem.PCFX
        val mediaLbl = stringResource(R.string.qbtn_media)
        if (profile.showMediaBtn && supportsMedia) {
            DraggableIconNode(
                icon = Icons.Filled.Album,
                label = mediaLbl,
                pos = currentControls.mediaBtnPos,
                containerW = w,
                containerH = h,
                accent = Color(0xFF38BDF8),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == mediaLbl,
                isSelected = selectedControl == EditableControlId.MEDIA,
                onSelect = { selectedControl = EditableControlId.MEDIA },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) mediaLbl else if (livePressedLabel == mediaLbl) null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false, markAuxCustom = true) { it.copy(mediaBtnPos = next) } },
            )
        }
        val sixBtnLbl = stringResource(R.string.qbtn_six_btn)
        if (!activeSystem.isComputer && profile.showSixBtnToggle) {
            DraggableIconNode(
                icon = Icons.Filled.SportsEsports,
                label = sixBtnLbl,
                pos = currentControls.sixBtnTogglePos,
                containerW = w,
                containerH = h,
                accent = Color(0xFFA855F7),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == sixBtnLbl,
                isSelected = selectedControl == EditableControlId.SIX_BTN,
                onSelect = { selectedControl = EditableControlId.SIX_BTN },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) sixBtnLbl else if (livePressedLabel == sixBtnLbl) null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false, markAuxCustom = true) { it.copy(sixBtnTogglePos = next) } },
            )
        }
        val mouseLbl = stringResource(R.string.qbtn_mouse)
        if (profile.showMouseToggle) {
            DraggableIconNode(
                icon = Icons.Filled.Mouse,
                label = mouseLbl,
                pos = currentControls.mouseTogglePos,
                containerW = w,
                containerH = h,
                accent = Color(0xFF22D3EE),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == mouseLbl,
                isSelected = selectedControl == EditableControlId.MOUSE,
                onSelect = { selectedControl = EditableControlId.MOUSE },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) mouseLbl else if (livePressedLabel == mouseLbl) null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false, markAuxCustom = true) { it.copy(mouseTogglePos = next) } },
            )
        }

        // Separately draggable quick action buttons
        val rewindLbl = stringResource(R.string.qbtn_rewind)
        if (profile.showQuickStrip && profile.showRewindBtn) {
            DraggableIconNode(
                icon = Icons.Filled.History,
                label = rewindLbl,
                pos = currentControls.rewindBtnPos,
                containerW = w,
                containerH = h,
                accent = Color(0xFF94A3B8),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == rewindLbl,
                isSelected = selectedControl == EditableControlId.REWIND,
                onSelect = { selectedControl = EditableControlId.REWIND },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) rewindLbl else if (livePressedLabel == rewindLbl) null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false) { it.copy(rewindBtnPos = next) } },
            )
        }
        val ffLbl = stringResource(R.string.qbtn_ff)
        if (profile.showQuickStrip && profile.showFastForwardBtn) {
            DraggableIconNode(
                icon = Icons.Filled.FastForward,
                label = ffLbl,
                pos = currentControls.fastForwardBtnPos,
                containerW = w,
                containerH = h,
                accent = colors.green,
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == ffLbl,
                isSelected = selectedControl == EditableControlId.FAST_FORWARD,
                onSelect = { selectedControl = EditableControlId.FAST_FORWARD },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) ffLbl else if (livePressedLabel == ffLbl) null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false) { it.copy(fastForwardBtnPos = next) } },
            )
        }
        val qsaveLbl = stringResource(R.string.qbtn_qsave)
        if (profile.showQuickStrip && profile.showQuickSaveBtn) {
            DraggableIconNode(
                icon = Icons.Filled.Save,
                label = qsaveLbl,
                pos = currentControls.quickSaveBtnPos,
                containerW = w,
                containerH = h,
                accent = Color(0xFF38BDF8),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == qsaveLbl,
                isSelected = selectedControl == EditableControlId.QUICK_SAVE,
                onSelect = { selectedControl = EditableControlId.QUICK_SAVE },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) qsaveLbl else if (livePressedLabel == qsaveLbl) null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false) { it.copy(quickSaveBtnPos = next) } },
            )
        }
        val qloadLbl = stringResource(R.string.qbtn_qload)
        if (profile.showQuickStrip && profile.showQuickLoadBtn) {
            DraggableIconNode(
                icon = Icons.Filled.Upload,
                label = qloadLbl,
                pos = currentControls.quickLoadBtnPos,
                containerW = w,
                containerH = h,
                accent = Color(0xFFA855F7),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == qloadLbl,
                isSelected = selectedControl == EditableControlId.QUICK_LOAD,
                onSelect = { selectedControl = EditableControlId.QUICK_LOAD },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) qloadLbl else if (livePressedLabel == qloadLbl) null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false) { it.copy(quickLoadBtnPos = next) } },
            )
        }
        val camLbl = stringResource(R.string.qbtn_screenshot)
        if (profile.showQuickStrip && profile.showScreenshotBtn) {
            DraggableIconNode(
                icon = Icons.Filled.CameraAlt,
                label = camLbl,
                pos = currentControls.screenshotBtnPos,
                containerW = w,
                containerH = h,
                accent = Color(0xFF22C55E),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == camLbl,
                isSelected = selectedControl == EditableControlId.SCREENSHOT,
                onSelect = { selectedControl = EditableControlId.SCREENSHOT },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) camLbl else if (livePressedLabel == camLbl) null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false, markAuxCustom = true) { it.copy(screenshotBtnPos = next) } },
            )
        }
        val translateLbl = stringResource(R.string.qbtn_translate)
        if (profile.showQuickStrip && profile.showTranslateBtn) {
            DraggableIconNode(
                icon = null,
                iconPainter = painterResource(R.drawable.ic_translate),
                label = translateLbl,
                pos = currentControls.translateBtnPos,
                containerW = w,
                containerH = h,
                accent = Color(0xFF00E5FF),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == translateLbl,
                isSelected = selectedControl == EditableControlId.TRANSLATE,
                onSelect = { selectedControl = EditableControlId.TRANSLATE },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) translateLbl else if (livePressedLabel == translateLbl) null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false, markAuxCustom = true) { it.copy(translateBtnPos = next) } },
            )
        }
        val menuLbl = stringResource(R.string.qbtn_menu)
        if (profile.showMenuBtn || !profile.showQuickStrip) {
            DraggableIconNode(
                icon = Icons.Filled.Menu,
                label = menuLbl,
                pos = currentControls.menuBtnPos,
                containerW = w,
                containerH = h,
                accent = Color.White,
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isLivePressed = livePressedLabel == menuLbl,
                isSelected = selectedControl == EditableControlId.MENU,
                onSelect = { selectedControl = EditableControlId.MENU },
                onLivePressChange = { pressed ->
                    livePressedLabel = if (pressed) menuLbl else if (livePressedLabel == menuLbl) null else livePressedLabel
                },
                onDragStart = { pushUndoSnapshot() },
                onMove = { next -> updateControls(recordUndo = false) { it.copy(menuBtnPos = next) } },
            )
        }

        // Floating Toolbar (dockable Top or Bottom above UnifiedBackButton)
        val toolbarModifier = if (toolbarAtBottom) {
            Modifier
                .align(Alignment.BottomCenter)
                .stormBottomSystemBarPadding()
                .stormHorizontalSafePadding()
                .padding(bottom = StormModalBackBarReservedHeight, start = 8.dp, end = 8.dp)
        } else {
            Modifier
                .align(Alignment.TopCenter)
                .stormTopSystemBarPadding()
                .stormHorizontalSafePadding()
                .padding(top = 8.dp, start = 8.dp, end = 8.dp)
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = toolbarModifier,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surface.copy(alpha = 0.95f))
                    .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    ConsoleSystem.entries.forEach { sys ->
                        val sel = sys == activeSystem
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) colors.green else colors.surface2)
                                .clickable { activeSystem = sys }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            Text(
                                sys.label,
                                color = if (sel) Color(0xFF05060A) else colors.text,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (panelExpanded) colors.greenDim else colors.surface2)
                            .border(1.dp, if (panelExpanded) colors.green else Color.Transparent, RoundedCornerShape(8.dp))
                            .clickable { panelExpanded = !panelExpanded }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.layout_screen_btn), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Icon(
                                if (panelExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (toolbarAtBottom) colors.greenDim else colors.surface2)
                            .border(1.dp, if (toolbarAtBottom) colors.green else Color.Transparent, RoundedCornerShape(8.dp))
                            .clickable { toolbarAtBottom = !toolbarAtBottom }
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.SwapVert, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(stringResource(R.string.layout_dock_toolbar), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    val canUndo = undoStack.isNotEmpty()
                    Box(
                        modifier = Modifier
                            .alpha(if (canUndo) 1f else 0.42f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surface2)
                            .clickable(enabled = canUndo) {
                                val last = undoStack.removeAt(undoStack.lastIndex)
                                activeSystem = last.first
                                draftProfiles = draftProfiles + (last.first to last.second)
                            }
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(stringResource(R.string.layout_undo), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (snapToGrid) colors.green else colors.surface2)
                            .clickable { snapToGrid = !snapToGrid }
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.GridOn, contentDescription = null, tint = if (snapToGrid) Color(0xFF05060A) else colors.text2, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(stringResource(R.string.layout_snap_grid), color = if (snapToGrid) Color(0xFF05060A) else colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (liveTestMode) colors.green else colors.surface2)
                            .clickable {
                                liveTestMode = !liveTestMode
                                livePressedLabel = null
                            }
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.TouchApp, contentDescription = null, tint = if (liveTestMode) Color(0xFF05060A) else colors.text2, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(stringResource(R.string.layout_live_test), color = if (liveTestMode) Color(0xFF05060A) else colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surface2)
                            .clickable {
                                val def = GrafxPrefs.defaultOverlayFor(activeSystem)
                                setDraftProfile(def, recordUndo = true)
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    ) {
                        Text(stringResource(R.string.reset), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.green)
                            .clickable { saveAllAndExit() }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(stringResource(R.string.layout_done), color = Color(0xFF05060A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (liveTestMode && !panelExpanded) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface.copy(alpha = 0.92f))
                        .border(1.dp, colors.green.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    val text = if (livePressedLabel != null) {
                        stringResource(R.string.layout_live_test_pressed_fmt, livePressedLabel!!)
                    } else {
                        stringResource(R.string.layout_live_test_hint)
                    }
                    Text(text, color = colors.green, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (!panelExpanded && !showUnsavedDialog && !liveTestMode && selectedControl != null) {
            val selId = selectedControl!!
            fun readPos(ctrl: OrientationControlsLayout): CustomControlPos = when (selId) {
                EditableControlId.DPAD -> ctrl.dpadPos
                EditableControlId.FACE_CLUSTER -> ctrl.abPos
                EditableControlId.BTN_I -> ctrl.btnAPos
                EditableControlId.BTN_II -> ctrl.btnBPos
                EditableControlId.RIGHT_STICK -> ctrl.rightStickPos
                EditableControlId.SELECT -> ctrl.selectPos
                EditableControlId.RUN -> ctrl.startPos
                EditableControlId.TURBO_II -> ctrl.turboIIPos
                EditableControlId.TURBO_I -> ctrl.turboIPos
                EditableControlId.KEYBOARD -> ctrl.keyboardBtnPos
                EditableControlId.MEDIA -> ctrl.mediaBtnPos
                EditableControlId.SIX_BTN -> ctrl.sixBtnTogglePos
                EditableControlId.MOUSE -> ctrl.mouseTogglePos
                EditableControlId.REWIND -> ctrl.rewindBtnPos
                EditableControlId.FAST_FORWARD -> ctrl.fastForwardBtnPos
                EditableControlId.QUICK_SAVE -> ctrl.quickSaveBtnPos
                EditableControlId.QUICK_LOAD -> ctrl.quickLoadBtnPos
                EditableControlId.SCREENSHOT -> ctrl.screenshotBtnPos
                EditableControlId.TRANSLATE -> ctrl.translateBtnPos
                EditableControlId.MENU -> ctrl.menuBtnPos
            }
            fun writePos(ctrl: OrientationControlsLayout, next: CustomControlPos): OrientationControlsLayout = when (selId) {
                EditableControlId.DPAD -> ctrl.copy(dpadPos = next)
                EditableControlId.FACE_CLUSTER -> ctrl.copy(abPos = next)
                EditableControlId.BTN_I -> ctrl.copy(btnAPos = next)
                EditableControlId.BTN_II -> ctrl.copy(btnBPos = next)
                EditableControlId.RIGHT_STICK -> ctrl.copy(rightStickPos = next)
                EditableControlId.SELECT -> ctrl.copy(selectPos = next)
                EditableControlId.RUN -> ctrl.copy(startPos = next)
                EditableControlId.TURBO_II -> ctrl.copy(turboIIPos = next)
                EditableControlId.TURBO_I -> ctrl.copy(turboIPos = next)
                EditableControlId.KEYBOARD -> ctrl.copy(keyboardBtnPos = next)
                EditableControlId.MEDIA -> ctrl.copy(mediaBtnPos = next)
                EditableControlId.SIX_BTN -> ctrl.copy(sixBtnTogglePos = next)
                EditableControlId.MOUSE -> ctrl.copy(mouseTogglePos = next)
                EditableControlId.REWIND -> ctrl.copy(rewindBtnPos = next)
                EditableControlId.FAST_FORWARD -> ctrl.copy(fastForwardBtnPos = next)
                EditableControlId.QUICK_SAVE -> ctrl.copy(quickSaveBtnPos = next)
                EditableControlId.QUICK_LOAD -> ctrl.copy(quickLoadBtnPos = next)
                EditableControlId.SCREENSHOT -> ctrl.copy(screenshotBtnPos = next)
                EditableControlId.TRANSLATE -> ctrl.copy(translateBtnPos = next)
                EditableControlId.MENU -> ctrl.copy(menuBtnPos = next)
            }
            val selPos = readPos(currentControls)
            val selPct = (selPos.scale.coerceIn(0.60f, 1.80f) * 100f).roundToInt()
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .stormBottomSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(bottom = StormModalBackBarReservedHeight + 4.dp, start = 10.dp, end = 10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surface.copy(alpha = 0.96f))
                    .border(1.dp, colors.green.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = selId.displayLabel(),
                        color = colors.green,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                    )
                    Text(
                        text = stringResource(R.string.layout_elem_size_fmt, selPct),
                        color = colors.text,
                        fontFamily = WatermelonMono,
                        fontSize = 10.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.surface2)
                            .clickable {
                                updateControls { c ->
                                    val p = readPos(c)
                                    writePos(c, p.copy(scale = (p.scale - 0.10f).coerceIn(0.60f, 1.80f)))
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = null, tint = colors.text, modifier = Modifier.size(14.dp))
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.surface2)
                            .clickable {
                                updateControls { c ->
                                    val p = readPos(c)
                                    writePos(c, p.copy(scale = (p.scale + 0.10f).coerceIn(0.60f, 1.80f)))
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = colors.text, modifier = Modifier.size(14.dp))
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.surface2)
                            .clickable {
                                val defOv = GrafxPrefs.defaultOverlayFor(activeSystem)
                                val defCtrl = if (isLandscape) defOv.landscapeControls else defOv.portraitControls
                                val defPos = readPos(defCtrl)
                                updateControls { c -> writePos(c, defPos) }
                            }
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    ) {
                        Text(stringResource(R.string.layout_reset_elem), color = colors.text2, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.red.copy(alpha = 0.16f))
                            .clickable {
                                val hidden = when (selId) {
                                    EditableControlId.DPAD -> profile.copy(showDpad = false)
                                    EditableControlId.FACE_CLUSTER, EditableControlId.BTN_I, EditableControlId.BTN_II -> profile.copy(showFaceButtons = false)
                                    EditableControlId.RIGHT_STICK -> profile.copy(showRightStick = false)
                                    EditableControlId.SELECT -> profile.copy(showSelectBtn = false)
                                    EditableControlId.RUN -> profile.copy(showStartBtn = false)
                                    EditableControlId.TURBO_II, EditableControlId.TURBO_I -> profile.copy(showTurboSwitches = false)
                                    EditableControlId.KEYBOARD -> profile.copy(showKeyboardBtn = false)
                                    EditableControlId.MEDIA -> profile.copy(showMediaBtn = false)
                                    EditableControlId.SIX_BTN -> profile.copy(showSixBtnToggle = false)
                                    EditableControlId.MOUSE -> profile.copy(showMouseToggle = false)
                                    EditableControlId.REWIND -> profile.copy(showRewindBtn = false)
                                    EditableControlId.FAST_FORWARD -> profile.copy(showFastForwardBtn = false)
                                    EditableControlId.QUICK_SAVE -> profile.copy(showQuickSaveBtn = false)
                                    EditableControlId.QUICK_LOAD -> profile.copy(showQuickLoadBtn = false)
                                    EditableControlId.SCREENSHOT -> profile.copy(showScreenshotBtn = false)
                                    EditableControlId.TRANSLATE -> profile.copy(showTranslateBtn = false)
                                    EditableControlId.MENU -> profile.copy(showMenuBtn = false)
                                }
                                setDraftProfile(hidden, recordUndo = true)
                                selectedControl = null
                            }
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    ) {
                        Icon(Icons.Filled.VisibilityOff, contentDescription = stringResource(R.string.layout_hide_elem), tint = colors.red, modifier = Modifier.size(14.dp))
                    }
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = null,
                        tint = colors.text2,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { selectedControl = null },
                    )
                }
                Slider(
                    value = selPos.scale.coerceIn(0.60f, 1.80f),
                    onValueChange = { v ->
                        updateControls(recordUndo = false) { c ->
                            writePos(c, readPos(c).copy(scale = v.coerceIn(0.60f, 1.80f)))
                        }
                    },
                    valueRange = 0.60f..1.80f,
                    colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
                    modifier = Modifier.fillMaxWidth().height(28.dp),
                )
                if (selId == EditableControlId.DPAD) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        QuickToggleChip(stringResource(R.string.layout_switch_dpad), !profile.useAnalogStick, Modifier.weight(1f)) {
                            setDraftProfile(profile.copy(useAnalogStick = false))
                        }
                        QuickToggleChip(stringResource(R.string.layout_switch_stick), profile.useAnalogStick, Modifier.weight(1f)) {
                            setDraftProfile(profile.copy(useAnalogStick = true))
                        }
                    }
                } else if (selId == EditableControlId.RIGHT_STICK) {
                    val quickModes = listOf(
                        RightStickMode.AUTO to "AUTO",
                        RightStickMode.NEC_MOUSE to "MOUSE",
                        RightStickMode.FACE_BUTTONS to "I..IV",
                        RightStickMode.DPAD_MIRROR to "D-PAD",
                        RightStickMode.HOTKEYS to "HOTKEYS",
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    ) {
                        quickModes.forEach { (rm, lbl) ->
                            val active = profile.rightStickMode == rm
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (active) colors.green else colors.surface2)
                                    .clickable { setDraftProfile(profile.copy(rightStickMode = rm)) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(lbl, color = if (active) Color(0xFF05060A) else colors.text, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (!panelExpanded && !showUnsavedDialog) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .stormBottomSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(bottom = StormBackButtonBottomPadding),
            ) {
                UnifiedBackButton(onClick = ::handleExitRequest)
            }
        }

        if (panelExpanded) {
        StormDsDialogScaffold(
            onDismiss = { panelExpanded = false },
            title = stringResource(R.string.layout_screen_btn),
            subtitle = stringResource(
                R.string.layout_geometry_fmt,
                activeSystem.label,
                stringResource(if (isLandscape) R.string.layout_landscape else R.string.layout_portrait),
            ),
            icon = Icons.Filled.AspectRatio,
            iconTint = colors.green,
            maxWidth = 640.dp,
            maxHeightFraction = 0.84f,
            showBottomBackButton = true,
            headerAction = {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                        .clickable { updateScreenCfg { it.copy(rotationDeg = (it.rotationDeg + 90) % 360) } }
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${currentScreenCfg.rotationDeg}°", color = colors.text, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    QuickToggleChip(stringResource(R.string.layout_tab_screen), panelTab == 0, Modifier.weight(1f)) {
                        panelTab = 0
                    }
                    QuickToggleChip(stringResource(R.string.layout_tab_controls), panelTab == 1, Modifier.weight(1f)) {
                        panelTab = 1
                    }
                }

                if (panelTab == 0) {
                // 3D Console Shell Switch
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(stringResource(R.string.ctrl_enable_3d_shell), color = colors.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.ctrl_enable_3d_shell_sub), color = colors.text2, fontSize = 10.5.sp)
                    }
                    StormDsSwitch(
                        checked = profile.enable3dShell,
                        onCheckedChange = { enabled ->
                            val nextSkin = if (enabled && (profile.skinId.isBlank() || profile.skinId.equals(GrafxSkinId.NONE.key, ignoreCase = true))) {
                                GrafxPrefs.recommendedSkinFor(activeSystem)
                            } else {
                                profile.skinId
                            }
                            val nextPortrait = if (enabled && !profile.portraitScreen.useCustom && profile.portraitScreen.screenPreset == 1) {
                                profile.portraitScreen.copy(screenPreset = 0)
                            } else if (!enabled && !profile.portraitScreen.useCustom && profile.portraitScreen.screenPreset == 0) {
                                profile.portraitScreen.copy(screenPreset = 1)
                            } else {
                                profile.portraitScreen
                            }
                            val nextLandscape = if (enabled && !profile.landscapeScreen.useCustom && profile.landscapeScreen.screenPreset == 1) {
                                profile.landscapeScreen.copy(screenPreset = 0)
                            } else if (!enabled && !profile.landscapeScreen.useCustom && profile.landscapeScreen.screenPreset == 0) {
                                profile.landscapeScreen.copy(screenPreset = 1)
                            } else {
                                profile.landscapeScreen
                            }
                            setDraftProfile(
                                profile.copy(
                                    enable3dShell = enabled,
                                    skinId = nextSkin,
                                    portraitScreen = nextPortrait,
                                    landscapeScreen = nextLandscape,
                                ),
                            )
                        },
                    )
                }

                // 1-Tap Screen Mode Presets (2x2 Grid)
                Text(stringResource(R.string.screen_preset_title), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                val presets = listOf(
                    2 to R.string.screen_preset_fullscreen,
                    1 to R.string.screen_preset_max_fit,
                    0 to R.string.screen_preset_skin,
                    3 to R.string.screen_preset_integer,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            pair.forEach { (pid, labelRes) ->
                                val sel = !currentScreenCfg.useCustom && currentScreenCfg.screenPreset == pid
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) colors.green else colors.surface2)
                                        .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(10.dp))
                                        .clickable {
                                            updateScreenCfg {
                                                it.copy(
                                                    useCustom = false,
                                                    screenPreset = pid,
                                                    aspectMode = if (pid == 2) 2 else if (pid == 3) 1 else 0,
                                                    widthFraction = if (pid == 2 || pid == 1) 1.0f else it.widthFraction,
                                                    heightFraction = if (pid == 2 || pid == 1) 1.0f else it.heightFraction,
                                                    centerX = 0.50f,
                                                    centerY = if (pid == 2 || pid == 1 || isLandscape) 0.50f else 0.30f,
                                                )
                                            }
                                        }
                                        .padding(vertical = 8.dp, horizontal = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                        if (pid == 2) {
                                            Icon(Icons.Filled.Fullscreen, contentDescription = null, tint = if (sel) Color(0xFF05060A) else colors.green, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = stringResource(labelRes),
                                            color = if (sel) Color(0xFF05060A) else colors.text,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Aspect Modes (2x2 Grid)
                val aspectModes = listOf(
                    0 to R.string.vid_aspect_orig,
                    1 to R.string.vid_aspect_int,
                    2 to R.string.vid_aspect_full,
                    3 to R.string.layout_aspect_free,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    aspectModes.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            pair.forEach { (m, labelRes) ->
                                val sel = currentScreenCfg.aspectMode == m
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) colors.green else colors.surface2)
                                        .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(10.dp))
                                        .clickable { updateScreenCfg { it.copy(useCustom = true, screenPreset = 4, aspectMode = m) } }
                                        .padding(vertical = 8.dp, horizontal = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        color = if (sel) Color(0xFF05060A) else colors.text,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // Position Snaps (2x2 Grid)
                val positionSnaps = listOf(
                    0.24f to R.string.screen_snap_top,
                    0.50f to R.string.screen_snap_middle,
                    0.74f to R.string.screen_snap_bottom,
                    null to R.string.layout_center_x,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    positionSnaps.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            pair.forEach { (yVal, lblRes) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.surface2)
                                        .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (yVal != null) {
                                                updateScreenCfg { it.copy(useCustom = true, screenPreset = 4, centerY = yVal) }
                                            } else {
                                                updateScreenCfg { it.copy(useCustom = true, screenPreset = 4, centerX = 0.50f) }
                                            }
                                        }
                                        .padding(vertical = 8.dp, horizontal = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                        if (yVal == null) {
                                            Icon(Icons.Filled.CenterFocusStrong, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = stringResource(lblRes),
                                            color = colors.text,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                ScreenSliderRow(stringResource(R.string.layout_width), "${(currentScreenCfg.widthFraction * 100).roundToInt()}%", currentScreenCfg.widthFraction, 0.20f..1.0f) { v ->
                    updateScreenCfg { it.copy(useCustom = true, screenPreset = 4, widthFraction = v) }
                }
                ScreenSliderRow(stringResource(R.string.layout_height), "${(currentScreenCfg.heightFraction * 100).roundToInt()}%", currentScreenCfg.heightFraction, 0.20f..1.0f) { v ->
                    updateScreenCfg { it.copy(useCustom = true, screenPreset = 4, heightFraction = v) }
                }
                ScreenSliderRow(stringResource(R.string.layout_pos_x), "${(currentScreenCfg.centerX * 100).roundToInt()}%", currentScreenCfg.centerX, 0.05f..0.95f) { v ->
                    updateScreenCfg { it.copy(useCustom = true, screenPreset = 4, centerX = v) }
                }
                ScreenSliderRow(stringResource(R.string.layout_pos_y), "${(currentScreenCfg.centerY * 100).roundToInt()}%", currentScreenCfg.centerY, 0.05f..0.95f) { v ->
                    updateScreenCfg { it.copy(useCustom = true, screenPreset = 4, centerY = v) }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.screen_hide_skin_fs), color = colors.text, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(end = 10.dp))
                    StormDsSwitch(
                        checked = currentScreenCfg.hideSkinInFullscreen,
                        onCheckedChange = { c -> updateScreenCfg { it.copy(hideSkinInFullscreen = c) } },
                    )
                }
                } else {
                Text(stringResource(R.string.layout_gameplay_buttons_section), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                val gameplayToggles: List<Triple<Int, Boolean, () -> Unit>> = listOf(
                    Triple(R.string.qbtn_dpad_stick, profile.showDpad) { setDraftProfile(profile.copy(showDpad = !profile.showDpad)) },
                    Triple(R.string.qbtn_face_buttons, profile.showFaceButtons) { setDraftProfile(profile.copy(showFaceButtons = !profile.showFaceButtons)) },
                    Triple(R.string.qbtn_select, profile.showSelectBtn) { setDraftProfile(profile.copy(showSelectBtn = !profile.showSelectBtn)) },
                    Triple(R.string.qbtn_run, profile.showStartBtn) { setDraftProfile(profile.copy(showStartBtn = !profile.showStartBtn)) },
                    Triple(R.string.qbtn_turbo, profile.showTurboSwitches) { setDraftProfile(profile.copy(showTurboSwitches = !profile.showTurboSwitches)) },
                    Triple(R.string.qbtn_right_stick, profile.showRightStick) { setDraftProfile(profile.copy(showRightStick = !profile.showRightStick)) },
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    gameplayToggles.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            pair.forEach { (labelRes, active, onToggle) ->
                                QuickToggleChip(stringResource(labelRes), active, Modifier.weight(1f), onToggle)
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }

                // Virtual Analog Stick vs D-Pad Toggle
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(stringResource(R.string.overlay_use_analog_stick), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.overlay_use_analog_stick_sub), color = colors.text2, fontSize = 10.sp)
                    }
                    StormDsSwitch(
                        checked = profile.useAnalogStick,
                        onCheckedChange = { c -> setDraftProfile(profile.copy(useAnalogStick = c)) },
                    )
                }

                // Separate I/II Toggle & Spacing
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.overlay_separate_ab), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(end = 10.dp))
                    StormDsSwitch(
                        checked = profile.separateFaceButtons,
                        onCheckedChange = { c -> setDraftProfile(profile.copy(separateFaceButtons = c)) },
                    )
                }
                if (!profile.separateFaceButtons) {
                    ScreenSliderRow(stringResource(R.string.overlay_ab_spacing), "${profile.buttonSpacingPercent}%", profile.buttonSpacingPercent.toFloat(), 100f..180f) { v ->
                        setDraftProfile(profile.copy(buttonSpacingPercent = v.roundToInt().coerceIn(100, 180)))
                    }
                }

                // Virtual Right Stick full controls (toggle, resize, map, deadzone, sensitivity)
                Text(stringResource(R.string.ctrl_cat_right_stick), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(stringResource(R.string.right_stick_show), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.right_stick_show_sub), color = colors.text2, fontSize = 10.sp)
                    }
                    StormDsSwitch(
                        checked = profile.showRightStick,
                        onCheckedChange = { c -> setDraftProfile(profile.copy(showRightStick = c)) },
                    )
                }
                if (profile.showRightStick) {
                    Text(stringResource(R.string.layout_rstick_map_title), color = colors.text, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    val stickModes = listOf(
                        RightStickMode.AUTO to R.string.right_stick_mode_auto_desc,
                        RightStickMode.NEC_MOUSE to R.string.right_stick_mode_nec_mouse_desc,
                        RightStickMode.FACE_BUTTONS to R.string.right_stick_mode_face_buttons_desc,
                        RightStickMode.DPAD_MIRROR to R.string.right_stick_mode_dpad_mirror_desc,
                        RightStickMode.HOTKEYS to R.string.right_stick_mode_hotkeys_desc,
                        RightStickMode.OFF to R.string.right_stick_mode_off_desc,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        stickModes.forEach { (mode, descRes) ->
                            val sel = profile.rightStickMode == mode
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (sel) colors.greenDim else colors.surface2)
                                    .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                                    .clickable { setDraftProfile(profile.copy(rightStickMode = mode)) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(stringResource(mode.labelRes()), color = if (sel) colors.green else colors.text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                Text(stringResource(descRes), color = colors.text2, fontSize = 10.sp)
                            }
                        }
                    }
                    ScreenSliderRow(
                        stringResource(R.string.layout_elem_size_fmt, (currentControls.rightStickPos.scale.coerceIn(0.60f, 1.80f) * 100f).roundToInt()),
                        "${(currentControls.rightStickPos.scale.coerceIn(0.60f, 1.80f) * 100f).roundToInt()}%",
                        currentControls.rightStickPos.scale,
                        0.60f..1.80f,
                    ) { v ->
                        updateControls(recordUndo = false) { it.copy(rightStickPos = it.rightStickPos.copy(scale = v.coerceIn(0.60f, 1.80f))) }
                    }
                    ScreenSliderRow(
                        stringResource(R.string.right_stick_deadzone),
                        "${profile.rightStickDeadzonePercent}%",
                        profile.rightStickDeadzonePercent.toFloat(),
                        5f..50f,
                    ) { v ->
                        setDraftProfile(profile.copy(rightStickDeadzonePercent = v.roundToInt().coerceIn(5, 50)), recordUndo = false)
                    }
                    ScreenSliderRow(
                        stringResource(R.string.right_stick_sensitivity),
                        "%.1fx".format(profile.rightStickSensitivity),
                        profile.rightStickSensitivity,
                        0.5f..3.0f,
                    ) { v ->
                        val rounded = (v * 10f).roundToInt().coerceIn(5, 30) / 10f
                        setDraftProfile(profile.copy(rightStickSensitivity = rounded), recordUndo = false)
                    }
                }

                // Individual Quick & Auxiliary Action Buttons visibility toggles (2-column grid)
                Text(stringResource(R.string.quick_buttons_section), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                val quickToggles: List<Triple<Int, Boolean, () -> Unit>> = listOf(
                    Triple(R.string.qbtn_rewind, profile.showRewindBtn) { setDraftProfile(profile.copy(showRewindBtn = !profile.showRewindBtn)) },
                    Triple(R.string.qbtn_ff, profile.showFastForwardBtn) { setDraftProfile(profile.copy(showFastForwardBtn = !profile.showFastForwardBtn)) },
                    Triple(R.string.qbtn_menu, profile.showMenuBtn) { setDraftProfile(profile.copy(showMenuBtn = !profile.showMenuBtn)) },
                    Triple(R.string.qbtn_qsave, profile.showQuickSaveBtn) { setDraftProfile(profile.copy(showQuickSaveBtn = !profile.showQuickSaveBtn)) },
                    Triple(R.string.qbtn_qload, profile.showQuickLoadBtn) { setDraftProfile(profile.copy(showQuickLoadBtn = !profile.showQuickLoadBtn)) },
                    Triple(R.string.qbtn_screenshot, profile.showScreenshotBtn) { setDraftProfile(profile.copy(showScreenshotBtn = !profile.showScreenshotBtn)) },
                    Triple(R.string.qbtn_translate, profile.showTranslateBtn) { setDraftProfile(profile.copy(showTranslateBtn = !profile.showTranslateBtn)) },
                    Triple(R.string.qbtn_keyboard, profile.showKeyboardBtn) { setDraftProfile(profile.copy(showKeyboardBtn = !profile.showKeyboardBtn)) },
                    Triple(R.string.qbtn_media, profile.showMediaBtn) { setDraftProfile(profile.copy(showMediaBtn = !profile.showMediaBtn)) },
                    Triple(R.string.qbtn_six_btn, profile.showSixBtnToggle) { setDraftProfile(profile.copy(showSixBtnToggle = !profile.showSixBtnToggle)) },
                    Triple(R.string.qbtn_mouse, profile.showMouseToggle) { setDraftProfile(profile.copy(showMouseToggle = !profile.showMouseToggle)) },
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickToggles.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            pair.forEach { (labelRes, active, onToggle) ->
                                QuickToggleChip(stringResource(labelRes), active, Modifier.weight(1f), onToggle)
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                }
            }
        }
    }
    }

    if (showUnsavedDialog) {
        StormDsDialogScaffold(
            onDismiss = { showUnsavedDialog = false },
            title = stringResource(R.string.layout_unsaved_title),
            icon = Icons.Filled.SportsEsports,
            maxWidth = 460.dp,
            maxHeightFraction = 0.72f,
            showBottomBackButton = true,
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.layout_unsaved_msg), color = colors.text, fontSize = 13.5.sp)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.green)
                            .clickable {
                                showUnsavedDialog = false
                                saveAllAndExit()
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.layout_save_exit), color = Color(0xFF05060A), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.red.copy(alpha = 0.16f))
                                .border(1.dp, colors.red.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .clickable {
                                    showUnsavedDialog = false
                                    onDone()
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(R.string.layout_discard_exit), color = colors.red, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surface2)
                                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                                .clickable { showUnsavedDialog = false }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(R.string.cancel), color = colors.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickToggleChip(label: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = watermelon
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) colors.green else colors.surface2)
            .border(1.dp, if (active) colors.green else colors.line, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (active) Color(0xFF05060A) else colors.text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ScreenSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val colors = watermelon
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = colors.text2,
                fontSize = 11.5.sp,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text(
                text = valueText,
                color = colors.green,
                fontFamily = WatermelonMono,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun DraggableNode(
    label: String,
    pos: CustomControlPos,
    containerW: Float,
    containerH: Float,
    sizeDp: Int,
    accent: Color,
    snapToGrid: Boolean,
    liveTestMode: Boolean,
    isLivePressed: Boolean,
    isSelected: Boolean = false,
    onSelect: () -> Unit = {},
    onLivePressChange: (Boolean) -> Unit,
    onDragStart: () -> Unit,
    onMove: (CustomControlPos) -> Unit,
) {
    val density = LocalDensity.current
    val scaledSizeDp = (sizeDp * pos.scale.coerceIn(0.60f, 1.80f)).roundToInt().coerceIn(36, 230)
    val sizePx = with(density) { scaledSizeDp.dp.toPx() }
    val xPx = pos.xFraction * containerW
    val yPx = pos.yFraction * containerH
    val latestPos by rememberUpdatedState(pos)
    val latestW by rememberUpdatedState(containerW)
    val latestH by rememberUpdatedState(containerH)
    val latestSnap by rememberUpdatedState(snapToGrid)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnLivePress by rememberUpdatedState(onLivePressChange)
    val latestOnSelect by rememberUpdatedState(onSelect)

    Box(
        modifier = Modifier
            .offset { IntOffset((xPx - sizePx / 2f).roundToInt(), (yPx - sizePx / 2f).roundToInt()) }
            .size(scaledSizeDp.dp)
            .clip(CircleShape)
            .background(
                when {
                    isLivePressed -> accent.copy(alpha = 0.65f)
                    isSelected -> accent.copy(alpha = 0.42f)
                    else -> accent.copy(alpha = 0.28f)
                },
            )
            .border(
                width = if (isLivePressed || isSelected) 3.dp else 2.dp,
                color = if (isLivePressed || isSelected) Color.White else accent,
                shape = CircleShape,
            )
            .pointerInput(label, liveTestMode) {
                if (liveTestMode) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        latestOnLivePress(true)
                        waitForUpOrCancellation()
                        latestOnLivePress(false)
                    }
                } else {
                    detectTapGestures(onTap = { latestOnSelect() })
                }
            }
            .pointerInput(label, liveTestMode) {
                if (!liveTestMode) {
                    detectDragGestures(
                        onDragStart = {
                            latestOnSelect()
                            latestOnDragStart()
                        },
                    ) { change, dragAmount ->
                        change.consume()
                        val cw = latestW
                        val ch = latestH
                        val cur = latestPos
                        val nx = snapFraction((cur.xFraction * cw + dragAmount.x) / cw, latestSnap, 0.03f, 0.97f)
                        val ny = snapFraction((cur.yFraction * ch + dragAmount.y) / ch, latestSnap, 0.05f, 0.95f)
                        latestOnMove(cur.copy(xFraction = nx, yFraction = ny))
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun DraggableIconNode(
    icon: ImageVector? = null,
    iconPainter: Painter? = null,
    label: String,
    pos: CustomControlPos,
    containerW: Float,
    containerH: Float,
    accent: Color,
    snapToGrid: Boolean,
    liveTestMode: Boolean,
    isLivePressed: Boolean,
    isSelected: Boolean = false,
    onSelect: () -> Unit = {},
    onLivePressChange: (Boolean) -> Unit,
    onDragStart: () -> Unit,
    onMove: (CustomControlPos) -> Unit,
) {
    val density = LocalDensity.current
    val sizeDp = (44 * pos.scale.coerceIn(0.60f, 1.80f)).roundToInt().coerceIn(28, 84)
    val sizePx = with(density) { sizeDp.dp.toPx() }
    val xPx = pos.xFraction * containerW
    val yPx = pos.yFraction * containerH
    val latestPos by rememberUpdatedState(pos)
    val latestW by rememberUpdatedState(containerW)
    val latestH by rememberUpdatedState(containerH)
    val latestSnap by rememberUpdatedState(snapToGrid)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnLivePress by rememberUpdatedState(onLivePressChange)
    val latestOnSelect by rememberUpdatedState(onSelect)

    Box(
        modifier = Modifier
            .offset { IntOffset((xPx - sizePx / 2f).roundToInt(), (yPx - sizePx / 2f).roundToInt()) }
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (isLivePressed || isSelected) accent.copy(alpha = 0.45f) else Color(0xCC0D1220))
            .border(
                width = if (isLivePressed || isSelected) 2.5.dp else 1.8.dp,
                color = if (isLivePressed || isSelected) Color.White else accent,
                shape = CircleShape,
            )
            .pointerInput(label, liveTestMode) {
                if (liveTestMode) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        latestOnLivePress(true)
                        waitForUpOrCancellation()
                        latestOnLivePress(false)
                    }
                } else {
                    detectTapGestures(onTap = { latestOnSelect() })
                }
            }
            .pointerInput(label, liveTestMode) {
                if (!liveTestMode) {
                    detectDragGestures(
                        onDragStart = {
                            latestOnSelect()
                            latestOnDragStart()
                        },
                    ) { change, dragAmount ->
                        change.consume()
                        val cw = latestW
                        val ch = latestH
                        val cur = latestPos
                        val nx = snapFraction((cur.xFraction * cw + dragAmount.x) / cw, latestSnap, 0.03f, 0.97f)
                        val ny = snapFraction((cur.yFraction * ch + dragAmount.y) / ch, latestSnap, 0.05f, 0.95f)
                        latestOnMove(cur.copy(xFraction = nx, yFraction = ny))
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (iconPainter != null) {
            Icon(painter = iconPainter, contentDescription = null, tint = accent, modifier = Modifier.size((sizeDp * 0.45f).dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size((sizeDp * 0.45f).dp))
        }
    }
}
