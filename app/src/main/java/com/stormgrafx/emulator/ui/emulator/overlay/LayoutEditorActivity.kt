package com.stormgrafx.emulator.ui.emulator.overlay

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.CustomControlPos
import com.stormgrafx.emulator.model.OrientationControlsLayout
import com.stormgrafx.emulator.model.OverlayLayoutPreset
import com.stormgrafx.emulator.model.RightStickMode
import com.stormgrafx.emulator.model.SystemOverlayProfile
import com.stormgrafx.emulator.ui.common.UnifiedBackButton
import com.stormgrafx.emulator.ui.common.stormBottomSystemBarPadding
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.common.stormTopSystemBarPadding
import com.stormgrafx.emulator.ui.emulator.skin.ConsoleSkinOverlayView
import com.stormgrafx.emulator.ui.emulator.skin.GrafxSkinId
import com.stormgrafx.emulator.ui.emulator.skin.computeGameViewportRect
import com.stormgrafx.emulator.ui.theme.AppOrientationManager
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import com.stormgrafx.emulator.ui.theme.StormWatermelonTheme
import com.stormgrafx.emulator.ui.theme.watermelon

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

@Composable
private fun LayoutEditorScreen(
    initialSystem: ConsoleSystem,
    onDone: () -> Unit,
) {
    val colors = watermelon
    var activeSystem by remember { mutableStateOf(initialSystem) }
    var draftProfile by remember(activeSystem) { mutableStateOf(GrafxPrefs.getOverlayProfile(activeSystem)) }
    val undoStack = remember(activeSystem) { mutableStateListOf<SystemOverlayProfile>() }
    var hasUnsavedChanges by remember(activeSystem) { mutableStateOf(false) }

    var selectedControl by remember { mutableStateOf<EditableControlId?>(null) }
    var gridMode by remember { mutableStateOf(GridSnapMode.PCT_4) }
    var showRulers by remember { mutableStateOf(true) }
    var mirrorSnap by remember { mutableStateOf(true) }
    var liveTestMode by remember { mutableStateOf(false) }
    var livePressedLabel by remember { mutableStateOf<String?>(null) }
    var showSettingsPanel by remember { mutableStateOf(false) }
    var toolbarAtBottom by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var activeGuides by remember { mutableStateOf<List<ActiveSnapGuide>>(emptyList()) }

    fun pushUndoSnapshot() {
        if (undoStack.size >= 30) undoStack.removeAt(0)
        undoStack.add(draftProfile)
    }

    fun updateDraft(pushUndo: Boolean = true, transform: (SystemOverlayProfile) -> SystemOverlayProfile) {
        if (pushUndo) pushUndoSnapshot()
        draftProfile = transform(draftProfile)
        hasUnsavedChanges = true
    }

    fun saveAndExit() {
        GrafxPrefs.saveOverlayProfile(activeSystem, draftProfile)
        hasUnsavedChanges = false
        onDone()
    }

    fun requestExit() {
        if (showSettingsPanel) {
            showSettingsPanel = false
        } else if (hasUnsavedChanges) {
            showUnsavedDialog = true
        } else {
            onDone()
        }
    }

    BackHandler(enabled = true) {
        requestExit()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060912)),
    ) {
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val insets = WindowInsets.safeDrawing
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val isLandscape = w > h
        val safeL = insets.getLeft(density, layoutDirection).toFloat()
        val safeT = insets.getTop(density).toFloat()
        val safeR = insets.getRight(density, layoutDirection).toFloat()
        val safeB = insets.getBottom(density).toFloat()

        val activeControls = if (isLandscape) draftProfile.landscapeControls else draftProfile.portraitControls
        val activeScreenCfg = if (isLandscape) draftProfile.landscapeScreen else draftProfile.portraitScreen
        val skinId = GrafxSkinId.fromKey(draftProfile.skinId, activeSystem)
        val viewportRect = remember(w, h, activeSystem, skinId, activeScreenCfg, safeL, safeT, safeR, safeB, density.density) {
            computeGameViewportRect(
                containerW = w.toInt(),
                containerH = h.toInt(),
                system = activeSystem,
                skinId = skinId,
                aspectMode = activeScreenCfg.aspectMode,
                nativeW = if (activeSystem.isComputer) 640 else 256,
                nativeH = if (activeSystem.isComputer) 400 else 224,
                customScreen = activeScreenCfg,
                safeLeftPx = safeL,
                statusTopSafePx = safeT,
                safeRightPx = safeR,
                safeBottomPx = safeB,
                densityPx = density.density,
            )
        }
        val rects = remember(w, h, density.density, safeL, safeT, safeR, safeB, activeSystem, draftProfile) {
            computeVirtualGamepadLayout(
                w = w,
                h = h,
                densityPx = density.density,
                safeLeftPx = safeL,
                safeTopPx = safeT,
                safeRightPx = safeR,
                safeBottomPx = safeB,
                system = activeSystem,
                profile = draftProfile,
                isMouseModeActive = false,
                hasSwapMedia = activeSystem.supportsMediaSwap,
            )
        }

        val peers = remember(activeControls) {
            EditableControlId.entries.map { it to activeControls.posOf(it) }
        }

        fun dragControl(id: EditableControlId, deltaPx: Offset) {
            val curControls = if (isLandscape) draftProfile.landscapeControls else draftProfile.portraitControls
            val curPos = curControls.posOf(id)
            val rawX = curPos.xFraction + deltaPx.x / w
            val rawY = curPos.yFraction + deltaPx.y / h
            val snap = LayoutEditorSnapEngine.snap(
                rawX = rawX,
                rawY = rawY,
                gridMode = gridMode,
                mirrorEnabled = mirrorSnap,
                peerPositions = peers,
                movingId = id,
            )
            activeGuides = snap.guides
            val updatedPos = curPos.copy(xFraction = snap.xFraction, yFraction = snap.yFraction)
            val updatedOrient = curControls.withPos(id, updatedPos)
            draftProfile = if (isLandscape) {
                draftProfile.copy(layoutPreset = OverlayLayoutPreset.CUSTOM.key, landscapeControls = updatedOrient)
            } else {
                draftProfile.copy(layoutPreset = OverlayLayoutPreset.CUSTOM.key, portraitControls = updatedOrient)
            }
            hasUnsavedChanges = true
        }

        fun setControlScale(id: EditableControlId, scale: Float) {
            val clamped = scale.coerceIn(0.60f, 1.50f)
            updateDraft(pushUndo = false) { p ->
                val cur = if (isLandscape) p.landscapeControls else p.portraitControls
                val next = cur.withPos(id, cur.posOf(id).copy(scale = clamped))
                if (isLandscape) p.copy(layoutPreset = OverlayLayoutPreset.CUSTOM.key, landscapeControls = next)
                else p.copy(layoutPreset = OverlayLayoutPreset.CUSTOM.key, portraitControls = next)
            }
        }

        fun resetSingleControl(id: EditableControlId) {
            val def = if (isLandscape) OrientationControlsLayout.defaultLandscape() else OrientationControlsLayout.defaultPortrait(true)
            updateDraft { p ->
                val cur = if (isLandscape) p.landscapeControls else p.portraitControls
                val next = cur.withPos(id, def.posOf(id))
                if (isLandscape) p.copy(landscapeControls = next) else p.copy(portraitControls = next)
            }
        }

        fun hideSingleControl(id: EditableControlId) {
            updateDraft { p ->
                when (id) {
                    EditableControlId.DPAD -> p.copy(showDpad = false)
                    EditableControlId.FACE_CLUSTER, EditableControlId.BTN_I, EditableControlId.BTN_II -> p.copy(showFaceButtons = false)
                    EditableControlId.SELECT -> p.copy(showSelectBtn = false)
                    EditableControlId.RUN -> p.copy(showStartBtn = false)
                    EditableControlId.TURBO_II, EditableControlId.TURBO_I -> p.copy(showTurboSwitches = false)
                    EditableControlId.MENU -> p.copy(showMenuBtn = false)
                    EditableControlId.REWIND -> p.copy(showRewindBtn = false)
                    EditableControlId.FAST_FORWARD -> p.copy(showFastForwardBtn = false)
                    EditableControlId.QUICK_SAVE -> p.copy(showQuickSaveBtn = false)
                    EditableControlId.QUICK_LOAD -> p.copy(showQuickLoadBtn = false)
                    EditableControlId.SCREENSHOT -> p.copy(showScreenshotBtn = false)
                    EditableControlId.KEYBOARD -> p.copy(showKeyboardBtn = false)
                    EditableControlId.MEDIA -> p.copy(showMediaBtn = false)
                    EditableControlId.SIX_BTN_TOGGLE -> p.copy(showSixBtnToggle = false)
                    EditableControlId.MOUSE_TOGGLE -> p.copy(showMouseToggle = false)
                    EditableControlId.RIGHT_STICK -> p.copy(showRightStick = false)
                }
            }
            selectedControl = null
        }

        // Layer 1: Optional 3D Skin / Bezel preview
        if (draftProfile.enable3dShell && (skinId != GrafxSkinId.NONE || com.stormgrafx.emulator.data.BezelRepository.isImageBezelKey(draftProfile.skinId))) {
            ConsoleSkinOverlayView(
                skinId = skinId,
                screenRect = viewportRect,
                dimmingPercent = 100,
                modifier = Modifier.fillMaxSize(),
                skinKey = draftProfile.skinId,
                system = activeSystem,
            )
        }

        // Layer 2: Magnetic Snap Grid + 18dp Percentage Rulers + Color-Coded Alignment Guides
        LayoutEditorRulersAndGridCanvas(
            gridMode = gridMode,
            showRulers = showRulers,
            activeGuides = activeGuides,
            viewportRect = viewportRect,
        )

        // Layer 3: Draggable Gameplay, Aux, and Hotkey Nodes (saving into CUSTOM preset -> GRAFX-058)
        val accent = colors.green
        val isPcFx = activeSystem == ConsoleSystem.PCFX

        fun makeNode(id: EditableControlId, label: String, center: Offset, bw: Float, bh: Float, circle: Boolean) = Unit

        if (draftProfile.showDpad) {
            val dpadLabel = when (draftProfile.effectiveLeftControlMode()) {
                0 -> stringResource(R.string.layout_dpad)
                1 -> stringResource(R.string.layout_stick)
                else -> stringResource(R.string.overlay_left_ctrl_floating)
            }
            DraggableNode(
                id = EditableControlId.DPAD,
                label = dpadLabel,
                centerPx = rects.dpadCenter,
                widthPx = rects.dpadRadius * 2f,
                heightPx = rects.dpadRadius * 2f,
                isCircle = draftProfile.effectiveLeftControlMode() != 0,
                selected = selectedControl == EditableControlId.DPAD,
                liveTestMode = liveTestMode,
                accentColor = accent,
                onSelect = { selectedControl = EditableControlId.DPAD },
                onDragStart = { pushUndoSnapshot() },
                onDragDelta = { dragControl(EditableControlId.DPAD, it) },
                onDragEnd = { activeGuides = emptyList() },
                onLivePressChanged = { p -> livePressedLabel = if (p) dpadLabel else null },
            )
        }

        if (draftProfile.showFaceButtons) {
            val faceCenter = if (rects.faceButtons.isNotEmpty()) {
                Offset(
                    rects.faceButtons.map { it.center.x }.average().toFloat(),
                    rects.faceButtons.map { it.center.y }.average().toFloat(),
                )
            } else {
                Offset(w * 0.80f, h * 0.72f)
            }
            val faceW = if (rects.faceButtons.size >= 6) rects.btnRadius * 6.2f else rects.btnRadius * 3.8f
            val faceH = if (rects.faceButtons.size >= 6) rects.btnRadius * 4.4f else rects.btnRadius * 2.8f
            DraggableNode(
                id = EditableControlId.FACE_CLUSTER,
                label = if (rects.faceButtons.size >= 6) "I-VI" else "II / I",
                centerPx = faceCenter,
                widthPx = faceW,
                heightPx = faceH,
                isCircle = false,
                selected = selectedControl == EditableControlId.FACE_CLUSTER,
                liveTestMode = liveTestMode,
                accentColor = accent,
                onSelect = { selectedControl = EditableControlId.FACE_CLUSTER },
                onDragStart = { pushUndoSnapshot() },
                onDragDelta = { dragControl(EditableControlId.FACE_CLUSTER, it) },
                onDragEnd = { activeGuides = emptyList() },
                onLivePressChanged = { p -> livePressedLabel = if (p) "I / II" else null },
            )
        }

        if (draftProfile.showSelectBtn) {
            DraggableNode(
                id = EditableControlId.SELECT,
                label = "SELECT",
                centerPx = rects.selectCenter,
                widthPx = rects.selectPillW,
                heightPx = rects.selectPillH,
                isCircle = false,
                selected = selectedControl == EditableControlId.SELECT,
                liveTestMode = liveTestMode,
                accentColor = accent,
                onSelect = { selectedControl = EditableControlId.SELECT },
                onDragStart = { pushUndoSnapshot() },
                onDragDelta = { dragControl(EditableControlId.SELECT, it) },
                onDragEnd = { activeGuides = emptyList() },
                onLivePressChanged = { p -> livePressedLabel = if (p) "SELECT" else null },
            )
        }

        if (draftProfile.showStartBtn) {
            DraggableNode(
                id = EditableControlId.RUN,
                label = "RUN",
                centerPx = rects.startCenter,
                widthPx = rects.startPillW,
                heightPx = rects.startPillH,
                isCircle = false,
                selected = selectedControl == EditableControlId.RUN,
                liveTestMode = liveTestMode,
                accentColor = accent,
                onSelect = { selectedControl = EditableControlId.RUN },
                onDragStart = { pushUndoSnapshot() },
                onDragDelta = { dragControl(EditableControlId.RUN, it) },
                onDragEnd = { activeGuides = emptyList() },
                onLivePressChanged = { p -> livePressedLabel = if (p) "RUN" else null },
            )
        }

        if ((isPcFx || draftProfile.showTurboSwitches) && !activeSystem.isComputer) {
            val t2Lbl = if (isPcFx) "MODE 1" else "T-II"
            val t1Lbl = if (isPcFx) "MODE 2" else "T-I"
            DraggableNode(
                id = EditableControlId.TURBO_II,
                label = t2Lbl,
                centerPx = rects.turboIICenter,
                widthPx = rects.turboIIPillW,
                heightPx = rects.turboIIPillH,
                isCircle = false,
                selected = selectedControl == EditableControlId.TURBO_II,
                liveTestMode = liveTestMode,
                accentColor = Color(0xFFF59E0B),
                onSelect = { selectedControl = EditableControlId.TURBO_II },
                onDragStart = { pushUndoSnapshot() },
                onDragDelta = { dragControl(EditableControlId.TURBO_II, it) },
                onDragEnd = { activeGuides = emptyList() },
                onLivePressChanged = { p -> livePressedLabel = if (p) t2Lbl else null },
            )
            DraggableNode(
                id = EditableControlId.TURBO_I,
                label = t1Lbl,
                centerPx = rects.turboICenter,
                widthPx = rects.turboIPillW,
                heightPx = rects.turboIPillH,
                isCircle = false,
                selected = selectedControl == EditableControlId.TURBO_I,
                liveTestMode = liveTestMode,
                accentColor = Color(0xFFF59E0B),
                onSelect = { selectedControl = EditableControlId.TURBO_I },
                onDragStart = { pushUndoSnapshot() },
                onDragDelta = { dragControl(EditableControlId.TURBO_I, it) },
                onDragEnd = { activeGuides = emptyList() },
                onLivePressChanged = { p -> livePressedLabel = if (p) t1Lbl else null },
            )
        }

        if (draftProfile.showRightStick && draftProfile.rightStickMode != RightStickMode.OFF) {
            DraggableNode(
                id = EditableControlId.RIGHT_STICK,
                label = "R-STK",
                centerPx = rects.rightStickCenter,
                widthPx = rects.rightStickRadius * 2f,
                heightPx = rects.rightStickRadius * 2f,
                isCircle = true,
                selected = selectedControl == EditableControlId.RIGHT_STICK,
                liveTestMode = liveTestMode,
                accentColor = Color(0xFF38BDF8),
                onSelect = { selectedControl = EditableControlId.RIGHT_STICK },
                onDragStart = { pushUndoSnapshot() },
                onDragDelta = { dragControl(EditableControlId.RIGHT_STICK, it) },
                onDragEnd = { activeGuides = emptyList() },
                onLivePressChanged = { p -> livePressedLabel = if (p) "R-STICK" else null },
            )
        }

        // Aux pills
        if (activeSystem.isComputer || draftProfile.showKeyboardBtn) {
            DraggableNode(
                id = EditableControlId.KEYBOARD,
                label = "KBD",
                centerPx = rects.keyboardCenter,
                widthPx = rects.kbdPillW,
                heightPx = rects.kbdPillH,
                isCircle = false,
                selected = selectedControl == EditableControlId.KEYBOARD,
                liveTestMode = liveTestMode,
                accentColor = Color(0xFFA855F7),
                onSelect = { selectedControl = EditableControlId.KEYBOARD },
                onDragStart = { pushUndoSnapshot() },
                onDragDelta = { dragControl(EditableControlId.KEYBOARD, it) },
                onDragEnd = { activeGuides = emptyList() },
                onLivePressChanged = { p -> livePressedLabel = if (p) "KBD" else null },
            )
        }
        if (activeSystem.supportsMediaSwap && draftProfile.showMediaBtn) {
            DraggableNode(
                id = EditableControlId.MEDIA,
                label = "DISC",
                centerPx = rects.mediaSwapCenter,
                widthPx = rects.mediaPillW,
                heightPx = rects.mediaPillH,
                isCircle = false,
                selected = selectedControl == EditableControlId.MEDIA,
                liveTestMode = liveTestMode,
                accentColor = Color(0xFFA855F7),
                onSelect = { selectedControl = EditableControlId.MEDIA },
                onDragStart = { pushUndoSnapshot() },
                onDragDelta = { dragControl(EditableControlId.MEDIA, it) },
                onDragEnd = { activeGuides = emptyList() },
                onLivePressChanged = { p -> livePressedLabel = if (p) "DISC" else null },
            )
        }
        if (!activeSystem.isComputer && !isPcFx && !activeSystem.isTurboExpressHandheld && draftProfile.showSixBtnToggle) {
            DraggableNode(
                id = EditableControlId.SIX_BTN_TOGGLE,
                label = "6B/2B",
                centerPx = rects.sixBtnToggleCenter,
                widthPx = rects.sixBtnPillW,
                heightPx = rects.sixBtnPillH,
                isCircle = false,
                selected = selectedControl == EditableControlId.SIX_BTN_TOGGLE,
                liveTestMode = liveTestMode,
                accentColor = Color(0xFFA855F7),
                onSelect = { selectedControl = EditableControlId.SIX_BTN_TOGGLE },
                onDragStart = { pushUndoSnapshot() },
                onDragDelta = { dragControl(EditableControlId.SIX_BTN_TOGGLE, it) },
                onDragEnd = { activeGuides = emptyList() },
                onLivePressChanged = { p -> livePressedLabel = if (p) "6B/2B" else null },
            )
        }
        if (draftProfile.showMouseToggle) {
            DraggableNode(
                id = EditableControlId.MOUSE_TOGGLE,
                label = "MOUSE",
                centerPx = rects.mouseToggleCenter,
                widthPx = rects.mousePillW,
                heightPx = rects.mousePillH,
                isCircle = false,
                selected = selectedControl == EditableControlId.MOUSE_TOGGLE,
                liveTestMode = liveTestMode,
                accentColor = Color(0xFFA855F7),
                onSelect = { selectedControl = EditableControlId.MOUSE_TOGGLE },
                onDragStart = { pushUndoSnapshot() },
                onDragDelta = { dragControl(EditableControlId.MOUSE_TOGGLE, it) },
                onDragEnd = { activeGuides = emptyList() },
                onLivePressChanged = { p -> livePressedLabel = if (p) "MOUSE" else null },
            )
        }

        // Draggable Hotkey Icon Nodes (6 configurable hotkeys, ZERO Translate, ZERO Reset!)
        if (draftProfile.showQuickStrip) {
            val hotkeys = buildList {
                if (draftProfile.showMenuBtn) add(Triple(EditableControlId.MENU, Icons.Filled.Menu, rects.menuCenter to rects.menuBtnRadius))
                if (draftProfile.showRewindBtn) add(Triple(EditableControlId.REWIND, Icons.Filled.History, rects.rewindCenter to rects.rewindBtnRadius))
                if (draftProfile.showFastForwardBtn) add(Triple(EditableControlId.FAST_FORWARD, Icons.Filled.FastForward, rects.fastForwardCenter to rects.ffBtnRadius))
                if (draftProfile.showQuickSaveBtn) add(Triple(EditableControlId.QUICK_SAVE, Icons.Filled.Save, rects.quickSaveCenter to rects.qSaveBtnRadius))
                if (draftProfile.showQuickLoadBtn) add(Triple(EditableControlId.QUICK_LOAD, Icons.Filled.Upload, rects.quickLoadCenter to rects.qLoadBtnRadius))
                if (draftProfile.showScreenshotBtn) add(Triple(EditableControlId.SCREENSHOT, Icons.Filled.CameraAlt, rects.screenshotCenter to rects.screenshotBtnRadius))
            }
            hotkeys.forEach { (id, icon, posAndR) ->
                val label = id.displayLabel(isPcFx)
                DraggableIconNode(
                    id = id,
                    icon = icon,
                    contentDescription = label,
                    centerPx = posAndR.first,
                    radiusPx = posAndR.second,
                    selected = selectedControl == id,
                    liveTestMode = liveTestMode,
                    accentColor = Color(0xFF06B6D4),
                    onSelect = { selectedControl = id },
                    onDragStart = { pushUndoSnapshot() },
                    onDragDelta = { dragControl(id, it) },
                    onDragEnd = { activeGuides = emptyList() },
                    onLivePressChanged = { p -> livePressedLabel = if (p) label else null },
                )
            }
        }

        // Layer 4: Dockable Toolbar + Selected Element Inspector + Settings Drawer
        Column(
            modifier = Modifier
                .align(if (toolbarAtBottom) Alignment.BottomCenter else Alignment.TopCenter)
                .stormTopSystemBarPadding()
                .stormBottomSystemBarPadding()
                .stormHorizontalSafePadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LayoutEditorToolbar(
                activeSystem = activeSystem,
                onSelectSystem = { sys ->
                    if (hasUnsavedChanges) GrafxPrefs.saveOverlayProfile(activeSystem, draftProfile)
                    activeSystem = sys
                    selectedControl = null
                    hasUnsavedChanges = false
                },
                gridMode = gridMode,
                onCycleGridMode = { gridMode = gridMode.next() },
                showRulers = showRulers,
                onToggleRulers = { showRulers = !showRulers },
                mirrorSnap = mirrorSnap,
                onToggleMirrorSnap = { mirrorSnap = !mirrorSnap },
                liveTestMode = liveTestMode,
                onToggleLiveTest = {
                    liveTestMode = !liveTestMode
                    livePressedLabel = null
                },
                showSettingsPanel = showSettingsPanel,
                onToggleSettingsPanel = { showSettingsPanel = !showSettingsPanel },
                canUndo = undoStack.isNotEmpty(),
                onUndo = {
                    if (undoStack.isNotEmpty()) {
                        draftProfile = undoStack.removeAt(undoStack.lastIndex)
                        hasUnsavedChanges = true
                    }
                },
                toolbarAtBottom = toolbarAtBottom,
                onToggleDockPosition = { toolbarAtBottom = !toolbarAtBottom },
                onResetOrientation = {
                    val def = GrafxPrefs.defaultOverlayFor(activeSystem)
                    updateDraft { p ->
                        if (isLandscape) p.copy(layoutPreset = def.layoutPreset, landscapeControls = def.landscapeControls, landscapeScreen = def.landscapeScreen)
                        else p.copy(layoutPreset = def.layoutPreset, portraitControls = def.portraitControls, portraitScreen = def.portraitScreen)
                    }
                    selectedControl = null
                },
                onDone = { saveAndExit() },
            )

            val curScale = selectedControl?.let { activeControls.posOf(it).scale } ?: 1.0f
            SelectedControlInspectorBar(
                selectedControl = selectedControl,
                liveTestMode = liveTestMode,
                livePressedLabel = livePressedLabel,
                activeSystem = activeSystem,
                profile = draftProfile,
                currentScale = curScale,
                onScaleChanged = { s -> selectedControl?.let { setControlScale(it, s) } },
                onResetElement = ::resetSingleControl,
                onHideElement = ::hideSingleControl,
                onCycleLeftControlMode = {
                    updateDraft { p ->
                        val next = (p.effectiveLeftControlMode() + 1) % 3
                        p.copy(leftControlMode = next, useAnalogStick = (next != 0))
                    }
                },
            )

            if (showSettingsPanel) {
                LayoutEditorSettingsPanel(
                    activeSystem = activeSystem,
                    isLandscape = isLandscape,
                    profile = draftProfile,
                    onUpdateProfile = { fn -> updateDraft(pushUndo = true, transform = fn) },
                    onClose = { showSettingsPanel = false },
                )
            }

            if (toolbarAtBottom) {
                UnifiedBackButton(onClick = ::requestExit)
            }
        }

        if (!toolbarAtBottom) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .stormBottomSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(bottom = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                UnifiedBackButton(onClick = ::requestExit)
            }
        }

        if (showUnsavedDialog) {
            LayoutEditorUnsavedDialog(
                onSaveAndExit = {
                    showUnsavedDialog = false
                    saveAndExit()
                },
                onDiscardAndExit = {
                    showUnsavedDialog = false
                    onDone()
                },
                onCancel = { showUnsavedDialog = false },
            )
        }
    }
}
