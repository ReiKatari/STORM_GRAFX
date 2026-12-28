package com.stormgrafx.emulator.ui.emulator

import android.content.Context
import android.content.Intent
import android.opengl.GLSurfaceView
import android.view.SurfaceView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.viewinterop.AndroidView
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BoxArtRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.model.CheatItem
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.model.SystemOverlayProfile
import com.stormgrafx.emulator.data.RetroAchievementsClient
import com.stormgrafx.emulator.ui.emulator.overlay.LayoutEditorActivity
import com.stormgrafx.emulator.ui.emulator.overlay.OverlayPickerDialog
import com.stormgrafx.emulator.ui.emulator.skin.UnifiedSkinBezelDialog
import com.stormgrafx.emulator.ui.ra.RaSwitchToHardcoreConfirmDialog
import com.stormgrafx.emulator.ui.ra.RetroAchievementsAccountDialog
import com.stormgrafx.emulator.ui.settings.SettingsActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import ru.stormgames.grafx.NativeCore
import java.util.UUID
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.hypot

@Composable
internal fun EmulatorVideoSurfaceLayer(
    currentSystem: ConsoleSystem,
    isVulkanActive: Boolean,
    vkSurface: SurfaceView,
    glSurface: GLSurfaceView,
    screenRect: Rect,
    videoWidth: Int,
    videoHeight: Int,
    showTouchMouseCrosshair: Boolean,
    inputCtrl: EmulatorInputController,
    activityScope: CoroutineScope,
) {
    val trackpadModifier = if (currentSystem.isComputer && inputCtrl.necMouseEnabledState.value) {
        Modifier.pointerInput(currentSystem, screenRect, inputCtrl.necMouseEnabledState.value) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var lastPos = down.position
                var totalMoved = 0f
                val downTimeMs = System.currentTimeMillis()
                val vw = screenRect.width.coerceAtLeast(1f)
                val vh = screenRect.height.coerceAtLeast(1f)
                inputCtrl.cursorNormXState.floatValue = ((lastPos.x - screenRect.left) / vw).coerceIn(0f, 1f)
                inputCtrl.cursorNormYState.floatValue = ((lastPos.y - screenRect.top) / vh).coerceIn(0f, 1f)
                do {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                    if (change == null || !change.pressed) break
                    val cur = change.position
                    val dxPx = cur.x - lastPos.x
                    val dyPx = cur.y - lastPos.y
                    lastPos = cur
                    totalMoved += hypot(dxPx, dyPx)
                    inputCtrl.cursorNormXState.floatValue = ((cur.x - screenRect.left) / vw).coerceIn(0f, 1f)
                    inputCtrl.cursorNormYState.floatValue = ((cur.y - screenRect.top) / vh).coerceIn(0f, 1f)
                    if (dxPx != 0f || dyPx != 0f) {
                        change.consume()
                        inputCtrl.trackpadAccumX += dxPx * (videoWidth.coerceAtLeast(256) / vw)
                        inputCtrl.trackpadAccumY += dyPx * (videoHeight.coerceAtLeast(200) / vh)
                        val dx = inputCtrl.trackpadAccumX.toInt()
                        val dy = inputCtrl.trackpadAccumY.toInt()
                        inputCtrl.trackpadAccumX -= dx
                        inputCtrl.trackpadAccumY -= dy
                        if (dx != 0 || dy != 0) inputCtrl.sendMouseEvent(dx, dy, inputCtrl.mouseButtonsMask)
                    }
                } while (true)
                if (totalMoved < viewConfiguration.touchSlop && System.currentTimeMillis() - downTimeMs <= 280L) {
                    activityScope.launch { inputCtrl.sendMouseClick(1) }
                }
            }
        }
    } else Modifier

    Box(modifier = Modifier.fillMaxSize().then(trackpadModifier)) {
        AndroidView(factory = { if (isVulkanActive) vkSurface else glSurface }, modifier = Modifier.fillMaxSize())
        if (currentSystem.isComputer && inputCtrl.necMouseEnabledState.value && showTouchMouseCrosshair &&
            screenRect.width > 4f && screenRect.height > 4f
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = screenRect.left + inputCtrl.cursorNormXState.floatValue.coerceIn(0f, 1f) * screenRect.width
                val cy = screenRect.top + inputCtrl.cursorNormYState.floatValue.coerceIn(0f, 1f) * screenRect.height
                drawCircle(Color(0xFF00E5FF), 12f, Offset(cx, cy), style = Stroke(2.2f))
                drawCircle(Color.White, 2.6f, Offset(cx, cy))
                drawLine(Color.White.copy(alpha = 0.85f), Offset(cx, cy - 16f), Offset(cx, cy - 8f), 1.6f)
                drawLine(Color.White.copy(alpha = 0.85f), Offset(cx, cy + 8f), Offset(cx, cy + 16f), 1.6f)
                drawLine(Color.White.copy(alpha = 0.85f), Offset(cx - 16f, cy), Offset(cx - 8f, cy), 1.6f)
                drawLine(Color.White.copy(alpha = 0.85f), Offset(cx + 8f, cy), Offset(cx + 16f, cy), 1.6f)
            }
        }
    }
}

@Composable
internal fun EmulatorModalOverlaysHost(
    context: Context,
    rom: RomEntry,
    currentSystem: ConsoleSystem,
    overlayProfile: SystemOverlayProfile,
    keyboardVisible: Boolean,
    coreLock: ReentrantLock,
    runtime: EmulatorRuntimeBridge,
    storage: EmulatorStorageController,
    inputCtrl: EmulatorInputController,
    raCtrl: EmulatorRaController,
    showPauseMenu: Boolean,
    showSwapMediaDialog: Boolean,
    showSkinPicker: Boolean,
    showOverlayPicker: Boolean,
    showRamFinder: Boolean,
    showRaAccount: Boolean,
    onSetPaused: (Boolean) -> Unit,
    onFrameAdvance: () -> Unit,
    onToggleKeyboard: () -> Unit,
    onOpenSwapMediaFromPause: () -> Unit,
    onDismissSwapMedia: () -> Unit,
    onLaunchMediaSwapPicker: (Int) -> Unit,
    onLaunchPatchPicker: () -> Unit,
    onApplyCheats: (List<CheatItem>) -> Unit,
    onOpenSkinPicker: () -> Unit,
    onDismissSkinPicker: () -> Unit,
    onOpenOverlayPicker: () -> Unit,
    onDismissOverlayPicker: () -> Unit,
    onOpenRamFinder: () -> Unit,
    onDismissRamFinder: () -> Unit,
    onOpenRaAccount: () -> Unit,
    onDismissRaAccount: () -> Unit,
    onStartActivity: (Intent) -> Unit,
    onShowToast: (String) -> Unit,
    onExit: () -> Unit,
) {
    if (showPauseMenu) {
        val coverPath = remember(rom) {
            BoxArtRepository.getCachedBoxArtPath(context, rom, allowLibretro = true, allowRa = true)
        }
        PauseMenuOverlay(
            rom = rom,
            system = currentSystem,
            boxArtPath = coverPath,
            sessionStartMs = storage.sessionStartMs,
            activeCoreName = runtime.activeCoreLabelState.value,
            activeBackendLabel = runtime.surfaceRenderer.activeBackendLabelState.value,
            fastForwardActive = runtime.fastForwardState.value,
            rewindAvailableFrames = runtime.rewindFramesState.intValue,
            raSession = raCtrl.raSessionState.value,
            raHardcoreActive = raCtrl.raHardcoreActiveState.value,
            raRichPresence = raCtrl.raRichPresenceState.value,
            raPrimedIds = raCtrl.raPrimedMapState.value.keys,
            raMeasuredMap = raCtrl.raMeasuredMapState.value,
            nativeHandle = runtime.nativeHandle,
            keyboardVisible = keyboardVisible,
            slowMotionActive = runtime.slowMotionActiveState.value,
            slowMotionSpeed = runtime.slowMotionSpeedState.floatValue,
            rightStickMode = inputCtrl.overlayModeToPauseInt(overlayProfile.rightStickMode, currentSystem),
            necMouseEnabled = inputCtrl.necMouseEnabledState.value,
            onResume = { onSetPaused(false) },
            onQuickSave = { slot -> storage.saveStateSlot(slot) },
            onQuickLoad = { slot -> storage.loadStateSlot(slot) },
            onSaveSlot = { slot -> storage.saveStateSlot(slot) },
            onLoadSlot = { slot -> storage.loadStateSlot(slot) },
            onRewindStep = { runtime.performRewindStep() },
            onToggleFastForward = { runtime.setFastForwardEnabled(!runtime.fastForward.get(), showFeedback = false) },
            onSelectSlowMotionSpeed = { sp -> runtime.selectSlowMotionSpeed(sp) },
            onDisableSlowMotion = { runtime.disableSlowMotion() },
            onFrameAdvance = onFrameAdvance,
            onLoadPeriodicAutosave = { storage.loadPeriodicAutosave() },
            onRightStickModeChanged = { m -> inputCtrl.applyPauseRightStickMode(currentSystem, m) },
            onToggleNecMouse = { e -> inputCtrl.toggleNecMouseMode(e) },
            onToggleHardcoreMode = { hc -> raCtrl.requestRaModeSwitch(hc) },
            onHardcoreBlocked = onShowToast,
            onOpenSkinPicker = onOpenSkinPicker,
            onOpenOverlayPicker = onOpenOverlayPicker,
            onOpenLayoutEditor = {
                onStartActivity(Intent(context, LayoutEditorActivity::class.java).putExtra("system", currentSystem.name))
            },
            onOpenRamFinder = {
                if (raCtrl.raHardcoreActive.get()) onShowToast(context.getString(R.string.ra_hardcore_blocked_ram_finder))
                else onOpenRamFinder()
            },
            onOpenRaAccount = onOpenRaAccount,
            onConfigApplied = { runtime.applyCoreConfig() },
            onCheatsUpdated = onApplyCheats,
            onApplySoftPatch = {
                if (raCtrl.raHardcoreActive.get()) onShowToast(context.getString(R.string.ra_hardcore_blocked_patch))
                else onLaunchPatchPicker()
            },
            onToggleKeyboard = { onSetPaused(false); onToggleKeyboard() },
            onSwapMedia = onOpenSwapMediaFromPause,
            onTakeScreenshot = { storage.captureAndSaveScreenshot() },
            onOpenSettings = {
                onStartActivity(Intent(context, SettingsActivity::class.java).putExtra("in_game", true))
            },
            onReset = {
                coreLock.withLock {
                    if (runtime.nativeHandle != 0L) {
                        NativeCore.nativeReset(runtime.nativeHandle)
                        NativeCore.raReset(runtime.nativeHandle)
                    }
                }
                raCtrl.onCoreReset()
                onSetPaused(false)
            },
            onExit = { storage.flushSramAndPlaytime(); storage.saveAutoStateOnExit(raCtrl.raHardcoreActive.get()); onExit() },
        )
    }

    if (showSwapMediaDialog) {
        SwapMediaDialog(
            system = currentSystem,
            slotLabels = storage.mediaSlotLabelsState.value,
            onInsert = onLaunchMediaSwapPicker,
            onEject = { slot -> storage.ejectMediaSlot(slot) },
            onDismiss = onDismissSwapMedia,
        )
    }
    runtime.missingBiosInfoState.value?.let { biosInfo ->
        MissingBiosPreLaunchDialog(
            biosInfo = biosInfo,
            onOpenBiosManager = {
                onStartActivity(Intent(context, SettingsActivity::class.java).putExtra("open_bios_manager", true))
            },
            onRetry = { runtime.checkBiosAndBoot(rom) },
            onExit = onExit,
        )
    }
    if (showSkinPicker) {
        UnifiedSkinBezelDialog(initialSystem = currentSystem, onDismiss = onDismissSkinPicker)
    }
    if (showOverlayPicker) {
        OverlayPickerDialog(
            initialSystem = currentSystem,
            onShaderChanged = { sys, path ->
                if (sys == currentSystem && runtime.nativeHandle != 0L) {
                    runtime.applyRetroArchShaderWithParams(path.ifBlank { null })
                    runtime.surfaceRenderer.requestVideoRender()
                }
            },
            onDismiss = onDismissOverlayPicker,
        )
    }
    if (showRamFinder) {
        val romKey = remember(rom) { RomRepository.getRomStorageKey(rom) }
        RamCheatFinderDialog(
            system = currentSystem,
            onResetSearch = { region, size ->
                coreLock.withLock { if (runtime.nativeHandle != 0L) NativeCore.nativeMemSearchReset(runtime.nativeHandle, region, size) else 0 }
            },
            onFilterSearch = { op, target ->
                coreLock.withLock { if (runtime.nativeHandle != 0L) NativeCore.nativeMemSearchFilter(runtime.nativeHandle, op, target) else 0 }
            },
            onFetchResults = {
                coreLock.withLock {
                    if (runtime.nativeHandle == 0L) emptyList() else {
                        val addrs = IntArray(64); val vals = IntArray(64)
                        val n = NativeCore.nativeMemSearchGetResults(runtime.nativeHandle, addrs, vals).coerceIn(0, 64)
                        (0 until n).map { RamSearchHit(addrs[it], vals[it]) }
                    }
                }
            },
            onWriteValue = { region, off, v, sz ->
                coreLock.withLock { runtime.nativeHandle != 0L && NativeCore.nativeWriteMemory(runtime.nativeHandle, region, off, v, sz) == 0 }
            },
            onAddAsCheat = { name, code ->
                val next = GrafxPrefs.getCheatsForRom(romKey) + CheatItem(UUID.randomUUID().toString(), name, code, true)
                GrafxPrefs.saveCheatsForRom(romKey, next)
                onApplyCheats(next)
            },
            onDismiss = onDismissRamFinder,
        )
    }
    if (showRaAccount) {
        RetroAchievementsAccountDialog(
            onHardcoreChanged = { hc ->
                if (raCtrl.raSessionState.value != null || RetroAchievementsClient.isLoggedIn()) {
                    raCtrl.requestRaModeSwitch(hc)
                } else {
                    GrafxPrefs.setRaHardcore(hc)
                    if (hc) GrafxPrefs.setRaRichPresence(true)
                }
            },
            onDismiss = { onDismissRaAccount(); raCtrl.refreshRaSessionAsync() },
        )
    }
    if (raCtrl.showSwitchToHardcoreDialogState.value) {
        RaSwitchToHardcoreConfirmDialog(
            onConfirm = { raCtrl.showSwitchToHardcoreDialogState.value = false; raCtrl.executeSwitchToHardcore() },
            onDismiss = { raCtrl.showSwitchToHardcoreDialogState.value = false; GrafxPrefs.setRaHardcore(false) },
        )
    }
}
