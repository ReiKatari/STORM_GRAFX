package com.stormgrafx.emulator.ui.emulator

import androidx.compose.runtime.getValue

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BezelRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.CheatItem
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.GrafxBackAction
import com.stormgrafx.emulator.model.GrafxBackNavigation
import com.stormgrafx.emulator.model.LeftControlModePolicy
import com.stormgrafx.emulator.model.OverlayLayoutPreset
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.ui.common.isSoftwareKeyboardVisible
import com.stormgrafx.emulator.ui.common.stormBottomSystemBarPadding
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.common.stormTopSystemBarInsets
import com.stormgrafx.emulator.ui.emulator.overlay.OnScreenNecKeyboard
import com.stormgrafx.emulator.ui.emulator.overlay.VirtualGamepadOverlay
import com.stormgrafx.emulator.ui.emulator.skin.ConsoleSkinOverlayView
import com.stormgrafx.emulator.ui.emulator.skin.GrafxSkinId
import com.stormgrafx.emulator.ui.emulator.skin.computeGameViewportRect
import com.stormgrafx.emulator.ui.theme.AppOrientationManager
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import com.stormgrafx.emulator.ui.theme.StormWatermelonTheme
import com.stormgrafx.emulator.ui.theme.Theme
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import ru.stormgames.grafx.NativeCore
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.roundToInt

class EmulatorActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_ROM_JSON = "extra_rom_json"
        const val EXTRA_FRESH_START = "extra_fresh_start"
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main + CoroutineExceptionHandler { _, _ -> })
    private val coreLock = ReentrantLock()
    private val framePacer = EmulatorFramePacer()

    private var romEntry: RomEntry? = null
    private var activeSystem: ConsoleSystem = ConsoleSystem.TG16
    private val activeSystemState = mutableStateOf(ConsoleSystem.TG16)

    private lateinit var runtime: EmulatorRuntimeBridge
    private lateinit var storage: EmulatorStorageController
    private lateinit var inputCtrl: EmulatorInputController
    private lateinit var raCtrl: EmulatorRaController

    private var powerManager: PowerManager? = null
    private var thermalListenerObj: Any? = null
    @Volatile private var isActivityResumed = false

    private val showPauseMenuState = mutableStateOf(false)
    private val showSkinPickerState = mutableStateOf(false)
    private val showOverlayPickerState = mutableStateOf(false)
    private val showRamFinderState = mutableStateOf(false)
    private val showRaAccountState = mutableStateOf(false)
    private val showNecKeyboardState = mutableStateOf(false)
    private val showSwapMediaDialogState = mutableStateOf(false)
    private val statusToastState = mutableStateOf<String?>(null)
    private var pendingSwapSlot: Int = 0
    private var reopenPauseAfterMediaSwap = false
    private var lastTurboI = 0
    private var lastTurboII = 0

    private val patchPickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) storage.applySoftPatchFromUri(uri)
    }

    private val mediaSwapLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) storage.swapMediaFromUri(pendingSwapSlot, uri)
        if (reopenPauseAfterMediaSwap) {
            reopenPauseAfterMediaSwap = false
            setPaused(true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) AppOrientationManager.applyToActivity(this)
        AppThemeManager.applyEdgeToEdgeTheme(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        AppThemeManager.applyImmersiveFullscreen(this)

        val rawJson = intent.getStringExtra(EXTRA_ROM_JSON)
        romEntry = rawJson?.let { runCatching { json.decodeFromString<RomEntry>(it) }.getOrNull() }
        val rom = romEntry ?: run {
            Toast.makeText(this, getString(R.string.toast_open_rom_fail), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        storage = EmulatorStorageController(
            context = this, scope = activityScope, coreLock = coreLock,
            getNativeHandle = { runtime.nativeHandle }, getRom = { romEntry },
            isRunning = { runtime.isRunning.get() }, isPaused = { runtime.isPaused.get() },
            isRaHardcore = { raCtrl.raHardcoreActive.get() }, hasRaSession = { raCtrl.raSessionState.value != null },
            onRequestVideoRender = { runtime.surfaceRenderer.requestVideoRender() },
            onResumeFromPatch = { setPaused(false) }, showToast = ::showToast,
        )
        raCtrl = EmulatorRaController(
            context = this, scope = activityScope, coreLock = coreLock,
            getNativeHandle = { runtime.nativeHandle }, isRunning = { runtime.isRunning.get() },
            isPaused = { runtime.isPaused.get() }, getRom = { romEntry },
            getActiveSystem = { activeSystem }, isFastForward = { runtime.fastForward.get() },
            disableSlowMotion = { runtime.disableSlowMotion() },
            applyCoreConfigLocked = { h, r -> runtime.applyCoreConfigLocked(h, r) },
            applyCheatsLocked = { h, c -> runtime.applyCheatsLocked(h, c) },
            requestVideoRender = { runtime.surfaceRenderer.requestVideoRender() }, showToast = ::showToast,
        )
        inputCtrl = EmulatorInputController(
            activity = this, scope = activityScope, coreLock = coreLock,
            getNativeHandle = { runtime.nativeHandle }, getActiveSystem = { activeSystem },
            getVideoSize = { runtime.videoWidthState.intValue to runtime.videoHeightState.intValue },
            isPauseMenuOpen = { showPauseMenuState.value },
            isMissingBiosOpen = { runtime.missingBiosInfoState.value != null },
            onTogglePauseMenu = ::togglePauseMenu,
            onToggleFastForward = { runtime.setFastForwardEnabled(!runtime.fastForward.get(), showFeedback = true) },
            onSetFastForwardHeld = { held -> runtime.setFastForwardEnabled(held, showFeedback = false) },
            onSetRewindHold = { held -> runtime.setRewindHold(held) },
            onQuickSave = { storage.saveStateSlot(0) }, onQuickLoad = { storage.loadStateSlot(0) },
            onTranslate = { showToast(getString(R.string.qbtn_translate)) },
            onToggleKeyboard = ::toggleNecKeyboard, showToast = ::showToast,
        )
        runtime = EmulatorRuntimeBridge(
            activity = this, scope = activityScope, coreLock = coreLock, framePacer = framePacer,
            getActiveSystem = { activeSystem }, onSystemDetected = ::updateActiveSystem,
            getRom = { romEntry }, processRightStickFrame = { inputCtrl.processRightStickFrame() },
            onDepth3dModeChanged = { dMode, resetTilt ->
                if (resetTilt) inputCtrl.sensors.resetDepthTilt()
                if (dMode != inputCtrl.sensors.activeDepth3dMode) {
                    inputCtrl.sensors.activeDepth3dMode = dMode
                    if (isActivityResumed) inputCtrl.sensors.registerSensorsIfNeeded()
                }
            },
            onBootSuccess = { effectiveRomFile ->
                storage.sessionStartMs = System.currentTimeMillis()
                storage.mediaSlotLabelsState.value = mapOf(0 to storage.cleanMediaDisplayTitle(rom.fileName, rom.displayTitle))
                inputCtrl.necMouseEnabledState.value = false
                inputCtrl.nativeMouseCurrentlyEnabled = false
                storage.startPeriodicAutoSaveLoop()
                raCtrl.startInitialSessionOnIo(effectiveRomFile)
            },
            flushSramIfDirty = { storage.flushSramIfDirty() },
            flushSramAndPlaytime = { storage.flushSramAndPlaytime() },
            isRaHardcore = { raCtrl.raHardcoreActive.get() },
            setRaHardcoreInitial = { hc ->
                raCtrl.raHardcoreActive.set(hc)
                raCtrl.raHardcoreActiveState.value = hc
            },
            showToast = ::showToast,
        )

        runtime.perGameOverrides = PerGameRuntimeOverrides.load(this, rom)
        updateActiveSystem(rom.consoleSystem)
        inputCtrl.attach()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                handleBackNavigation()
            }
        })
        powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val sr = runtime.surfaceRenderer
        sr.refreshDisplayHz()

        val initCfg = GrafxPrefs.coreConfigState.value
        sr.activeGraphicsBackend = initCfg.graphicsBackend
        sr.activeCustomDriverPath = initCfg.customVulkanDriverPath
        val vkSupported = isVulkanDeviceSupported()
        val wantVulkan = initCfg.graphicsBackend == 1 && vkSupported
        sr.useVulkanState.value = wantVulkan
        sr.activeBackendLabelState.value = if (wantVulkan) "Vulkan" else "GLES"
        if (initCfg.graphicsBackend == 1 && !vkSupported) {
            showToast(getString(R.string.toast_vulkan_fallback))
        }
        if (wantVulkan && initCfg.customVulkanDriverPath.isNotBlank()) {
            sr.configureMaliVulkanEnvIfNeeded(initCfg.customVulkanDriverPath)
        }
        sr.refreshTelemetryAsync(wantVulkan)

        val glSurface = sr.createGlSurfaceView().also { sr.glView = it }
        val vkSurface = sr.createVulkanSurfaceView().also { sr.vkView = it }

        setContent {
            val currentSystem = activeSystemState.value
            val overlayForTheme = GrafxPrefs.overlayStates[currentSystem]?.value ?: GrafxPrefs.getOverlayProfile(currentSystem)
            val systemThemeOverride = remember(overlayForTheme.uiThemeKey) {
                overlayForTheme.uiThemeKey.takeIf { it.isNotBlank() }?.let { Theme.fromPreference(it) }
            }
            StormWatermelonTheme(themeOverride = systemThemeOverride) {
                val perGameOv = remember(rom) { runtime.perGameOverrides }
                val skinKey = GrafxPrefs.skinStates[currentSystem]?.value ?: GrafxPrefs.defaultSkinFor(currentSystem)
                val skinDim = GrafxPrefs.skinDimmingStates[currentSystem]?.intValue ?: 100
                val rawOverlayProfile = GrafxPrefs.overlayStates[currentSystem]?.value ?: GrafxPrefs.getOverlayProfile(currentSystem)
                val rawCoreCfg = GrafxPrefs.coreConfigState.value
                val overlayProfile = remember(rawOverlayProfile, perGameOv) { perGameOv.applyOverlay(rawOverlayProfile) }
                val coreCfg = remember(rawCoreCfg, perGameOv) { perGameOv.applyCoreConfig(rawCoreCfg) }
                val aspectMode = coreCfg.aspectMode
                val isVulkanActive = sr.useVulkanState.value
                val showKeyboard = showNecKeyboardState.value

                LaunchedEffect(coreCfg.screenViewLocked) {
                    if (coreCfg.screenViewLocked) {
                        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
                    } else if (AppOrientationManager.isLocked()) {
                        AppOrientationManager.applyToActivity(this@EmulatorActivity)
                    } else {
                        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                }
                LaunchedEffect(overlayProfile.retroArchShaderPath) {
                    if (runtime.nativeHandle != 0L) runtime.applyRetroArchShaderWithParams(overlayProfile.retroArchShaderPath.ifBlank { null })
                }
                LaunchedEffect(
                    overlayProfile.shaderOverlay, coreCfg.fsrSharpness, coreCfg.fsrQualityMode,
                    coreCfg.frameGenerationEnabled, coreCfg.upscaleMode, coreCfg.depth3dMode, coreCfg.depth3dStrength,
                ) {
                    runtime.syncPostProcessConfig()
                    sr.requestVideoRender()
                }


                BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    val density = LocalDensity.current
                    val wPx = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(1)
                    val hPx = with(density) { maxHeight.toPx() }.roundToInt().coerceAtLeast(1)
                    val activeScreenCfg = if (wPx > hPx) overlayProfile.landscapeScreen else overlayProfile.portraitScreen

                    LaunchedEffect(activeScreenCfg.rotationDeg) {
                        sr.activeRotationDeg = activeScreenCfg.rotationDeg
                        sr.requestVideoRender()
                    }

                    val autoOrient by GrafxPrefs.autoSkinBezelState
                    val isLandOrient = wPx > hPx
                    val (effectiveSkinKey, effectiveSkinId) = remember(
                        perGameOv, autoOrient, isLandOrient, skinKey, currentSystem, rawOverlayProfile.enable3dShell, activeScreenCfg,
                    ) {
                        perGameOv.resolveSkinAndBezel(currentSystem, autoOrient, isLandOrient, skinKey, rawOverlayProfile.enable3dShell, activeScreenCfg)
                    }

                    val layoutDirection = LocalLayoutDirection.current
                    val safeDrawingInsets = WindowInsets.safeDrawing
                    val statusTopSafePx = safeDrawingInsets.getTop(density).toFloat()
                        .coerceAtLeast(stormTopSystemBarInsets().getTop(density).toFloat())
                    val safeLeftPx = safeDrawingInsets.getLeft(density, layoutDirection).toFloat()
                    val safeRightPx = safeDrawingInsets.getRight(density, layoutDirection).toFloat()
                    val safeBottomPx = safeDrawingInsets.getBottom(density).toFloat()

                    val hideGameplayForGamepad = coreCfg.hideTouchOnGamepad && inputCtrl.isGamepadConnectedState.value
                    val touchVisible = coreCfg.showTouchControls && (!hideGameplayForGamepad || coreCfg.keepHotkeysOnGamepad)
                    val showGameplayControls = !hideGameplayForGamepad

                    val screenRect = remember(
                        wPx, hPx, currentSystem, effectiveSkinId, effectiveSkinKey, aspectMode,
                        runtime.videoWidthState.intValue, runtime.videoHeightState.intValue, activeScreenCfg,
                        statusTopSafePx, safeLeftPx, safeRightPx, safeBottomPx, touchVisible, showGameplayControls, density.density,
                    ) {
                        computeGameViewportRect(
                            containerW = wPx, containerH = hPx, system = currentSystem, skinId = effectiveSkinId,
                            aspectMode = aspectMode, nativeW = runtime.videoWidthState.intValue, nativeH = runtime.videoHeightState.intValue,
                            customScreen = activeScreenCfg, skinKey = effectiveSkinKey, statusTopSafePx = statusTopSafePx,
                            safeLeftPx = safeLeftPx, safeRightPx = safeRightPx, safeBottomPx = safeBottomPx,
                            reserveLandscapeSideRails = touchVisible && showGameplayControls, reserveTopHotkeyBar = touchVisible,
                            densityPx = density.density,
                        )
                    }

                    LaunchedEffect(
                        wPx, hPx, screenRect, currentSystem, effectiveSkinKey, effectiveSkinId,
                        aspectMode, runtime.videoWidthState.intValue, runtime.videoHeightState.intValue,
                        statusTopSafePx, safeLeftPx, safeRightPx, safeBottomPx, touchVisible, showGameplayControls,
                    ) {
                        sr.activeViewportSnapshot = ViewportSnapshot(
                            system = currentSystem, skinKey = effectiveSkinKey, skinId = effectiveSkinId,
                            aspectMode = aspectMode, nativeW = runtime.videoWidthState.intValue,
                            nativeH = runtime.videoHeightState.intValue, statusTopSafePx = statusTopSafePx,
                            safeLeftPx = safeLeftPx, safeRightPx = safeRightPx, safeBottomPx = safeBottomPx,
                            reserveLandscapeSideRails = touchVisible && showGameplayControls, reserveTopHotkeyBar = touchVisible,
                        )
                        sr.activeContainerW = wPx; sr.activeContainerH = hPx
                        sr.activeViewportLeft = screenRect.left; sr.activeViewportTop = screenRect.top
                        sr.activeViewportRight = screenRect.right; sr.activeViewportBottom = screenRect.bottom
                        sr.requestVideoRender()
                    }

                    EmulatorVideoSurfaceLayer(
                        currentSystem = currentSystem, isVulkanActive = isVulkanActive,
                        vkSurface = vkSurface, glSurface = glSurface, screenRect = screenRect,
                        videoWidth = runtime.videoWidthState.intValue, videoHeight = runtime.videoHeightState.intValue,
                        showTouchMouseCrosshair = coreCfg.showTouchMouseCrosshair,
                        inputCtrl = inputCtrl, activityScope = activityScope,
                    )

                    if (effectiveSkinId != GrafxSkinId.NONE || BezelRepository.isImageBezelKey(effectiveSkinKey)) {
                        ConsoleSkinOverlayView(
                            skinId = effectiveSkinId, screenRect = screenRect, dimmingPercent = skinDim,
                            modifier = Modifier.fillMaxSize(), skinKey = effectiveSkinKey, system = currentSystem,
                        )
                    }


                    // Wave 2: Floating In-Game SGW Walkthrough Overlay (never pauses gameplay)
                    StormWalkthroughHudHost(
                        gameTitle = romEntry?.displayTitle.orEmpty(),
                        platformName = "PC Engine",
                        sgwPlatformId = 170,
                        isRaHardcore = raCtrl.raHardcoreActiveState.value,
                        onApplyCheat = { chTitle, chCode ->
                            if (raCtrl.raHardcoreActive.get()) false
                            else {
                                val curR = romEntry
                                if (curR == null) false
                                else {
                                    val rKey = com.stormgrafx.emulator.data.RomRepository.getRomStorageKey(curR)
                                    val list = com.stormgrafx.emulator.data.GrafxPrefs.getCheatsForRom(rKey).toMutableList()
                                    val existingIdx = list.indexOfFirst { it.code.trim().equals(chCode.trim(), ignoreCase = true) }
                                    if (existingIdx >= 0) {
                                        list[existingIdx] = list[existingIdx].copy(enabled = true)
                                    } else {
                                        list.add(com.stormgrafx.emulator.model.CheatItem(id = "wt_${System.currentTimeMillis()}", name = chTitle, code = chCode.trim(), enabled = true))
                                    }
                                    com.stormgrafx.emulator.data.GrafxPrefs.saveCheatsForRom(rKey, list)
                                    applyCheats(list)
                                    true
                                }
                            }
                        },
                    )

                    AnimatedVisibility(
                        visible = touchVisible,
                        enter = fadeIn(tween(200)), exit = fadeOut(tween(200)),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        VirtualGamepadOverlay(
                            system = currentSystem, profile = overlayProfile,
                            fastForwardActive = runtime.fastForwardState.value,
                            onKeyMaskChanged = { mask -> inputCtrl.setTouchKeyMask(mask) },
                            onQuickSave = { storage.saveStateSlot(0) }, onQuickLoad = { storage.loadStateSlot(0) },
                            onToggleFastForward = { runtime.setFastForwardEnabled(!runtime.fastForward.get(), showFeedback = true) },
                            onSetFastForwardActive = { active -> runtime.setFastForwardEnabled(active, showFeedback = false) },
                            onRewindTap = { runtime.setRewindEnabled(!runtime.isRewindActive()) }, onOpenMenu = ::togglePauseMenu,
                            keyboardVisible = showKeyboard, onToggleKeyboard = ::toggleNecKeyboard,
                            onSwapMedia = { reopenPauseAfterMediaSwap = false; showSwapMediaDialogState.value = true },
                            onRightStickChanged = { rx, ry -> inputCtrl.updateVirtualRightStick(rx, ry) },
                            onRightStickClick = { inputCtrl.handleRightStickClick(pressed = true, momentary = true) },
                            onScreenshotClick = { storage.captureAndSaveScreenshot() },
                            onToggleSixButtons = { toggleSixButtonMode(currentSystem) },
                            onToggleMouseMode = { inputCtrl.toggleNecMouseMode() },
                            isMouseModeActive = inputCtrl.necMouseEnabledState.value,
                            onMouseLeftChanged = { p -> inputCtrl.setMouseButton(1, p) },
                            onMouseRightChanged = { p -> inputCtrl.setMouseButton(2, p) },
                            externalHighlightedKeys = inputCtrl.rightStickVisualKeyMaskState.intValue,
                            showGameplayControls = showGameplayControls,
                            fastForwardSpeed = coreCfg.fastForwardMultiplier,
                            onSelectFastForwardSpeed = { mult -> runtime.selectFastForwardSpeed(mult) },
                            rewindActive = runtime.rewindActiveState.value,
                            onRewindHoldChanged = { hold -> runtime.setRewindHold(hold) },
                            onSetRewindActive = { active -> runtime.setRewindEnabled(active) },
                            rewindSpeed = coreCfg.rewindSpeedMultiplier,
                            onSelectRewindSpeed = { mult -> runtime.selectRewindSpeed(mult) },
                            onCycleLeftControlMode = { cycleLeftControlMode(currentSystem) },
                            onToggleLeftHanded = { toggleLeftHandedMode(currentSystem) },
                            onTurboSpeedChanged = { sI, sII -> handleTurboSpeedChanged(sI, sII) },
                            onFxModeChanged = { m1B, m2B -> handleFxModeChanged(m1B, m2B) },
                        )
                    }

                    AnimatedVisibility(
                        visible = currentSystem.isComputer && showKeyboard,
                        enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it },
                        modifier = Modifier.align(Alignment.BottomCenter).stormHorizontalSafePadding().stormBottomSystemBarPadding(),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            NecMouseControlStrip(
                                onLeftClick = { activityScope.launch { inputCtrl.sendMouseClick(1) } },
                                onRightClick = { activityScope.launch { inputCtrl.sendMouseClick(2) } },
                            )
                            OnScreenNecKeyboard(
                                onKeyEvent = { scancode, pressed ->
                                    coreLock.withLock {
                                        if (runtime.nativeHandle != 0L) NativeCore.nativeSendKey(runtime.nativeHandle, scancode, pressed)
                                    }
                                },
                                onClose = { showNecKeyboardState.value = false },
                            )
                        }
                    }

                    EmulatorFpsAndBanners(
                        showFpsCounter = coreCfg.showFpsCounter, measuredFpsProvider = { runtime.measuredFpsState.floatValue },
                        statusToast = statusToastState.value, rightStickDeflected = inputCtrl.rightStickDeflectedState.value,
                        effectiveRightStickMode = inputCtrl.resolveEffectiveRightStickMode(overlayProfile, currentSystem),
                        pauseMenuOpen = showPauseMenuState.value, raStartupBanner = raCtrl.raStartupBannerState.value,
                        raUnlockToast = raCtrl.raUnlockToastState.value, raPrimedMap = raCtrl.raPrimedMapState.value,
                        raMeasuredPill = raCtrl.raMeasuredPillState.value, raActiveLeaderboard = raCtrl.raActiveLeaderboardState.value,
                        fpsCounterPosition = coreCfg.fpsCounterPosition,
                    )

                    EmulatorModalOverlaysHost(
                        context = this@EmulatorActivity, rom = rom, currentSystem = currentSystem,
                        overlayProfile = overlayProfile, keyboardVisible = showKeyboard, coreLock = coreLock,
                        runtime = runtime, storage = storage, inputCtrl = inputCtrl, raCtrl = raCtrl,
                        showPauseMenu = showPauseMenuState.value, showSwapMediaDialog = showSwapMediaDialogState.value,
                        showSkinPicker = showSkinPickerState.value, showOverlayPicker = showOverlayPickerState.value,
                        showRamFinder = showRamFinderState.value, showRaAccount = showRaAccountState.value,
                        onSetPaused = ::setPaused, onFrameAdvance = ::performFrameAdvance,
                        onToggleKeyboard = ::toggleNecKeyboard, onOpenSwapMediaFromPause = ::openSwapMediaDialogFromPause,
                        onDismissSwapMedia = ::dismissSwapMediaDialog,
                        onLaunchMediaSwapPicker = { slot ->
                            showSwapMediaDialogState.value = false; pendingSwapSlot = slot
                            mediaSwapLauncher.launch(arrayOf("*/*"))
                        },
                        onLaunchPatchPicker = { patchPickerLauncher.launch(arrayOf("*/*")) },
                        onApplyCheats = ::applyCheats,
                        onOpenSkinPicker = { showSkinPickerState.value = true },
                        onDismissSkinPicker = { showSkinPickerState.value = false },
                        onOpenOverlayPicker = { showOverlayPickerState.value = true },
                        onDismissOverlayPicker = { showOverlayPickerState.value = false },
                        onOpenRamFinder = { showRamFinderState.value = true },
                        onDismissRamFinder = { showRamFinderState.value = false },
                        onOpenRaAccount = { showRaAccountState.value = true },
                        onDismissRaAccount = { showRaAccountState.value = false },
                        onStartActivity = { intent -> startActivity(intent) },
                        onShowToast = ::showToast, onExit = { finish() },
                    )
                }
            }
        }

        val initOverlay = runtime.perGameOverrides.applyOverlay(GrafxPrefs.getOverlayProfile(activeSystem))
        if (initOverlay.retroArchShaderPath.isNotBlank()) runtime.applyRetroArchShaderWithParams(initOverlay.retroArchShaderPath)
        val freshStart = intent.getBooleanExtra(EXTRA_FRESH_START, false)
        runtime.checkBiosAndBoot(rom, freshStart)
    }

    private fun isVulkanDeviceSupported(): Boolean {
        val pm = packageManager
        return pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION) ||
            pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL) ||
            runCatching { NativeCore.nativeIsVulkanSupported() }.getOrDefault(false) ||
            java.io.File("/system/lib64/libvulkan.so").exists() ||
            java.io.File("/system/lib/libvulkan.so").exists() ||
            java.io.File("/vendor/lib64/libvulkan.so").exists()
    }

    private fun updateActiveSystem(system: ConsoleSystem) {
        activeSystem = system
        activeSystemState.value = system
        inputCtrl.necMouseEnabledState.value = false
        val (dw, dh) = when (system) {
            ConsoleSystem.PC6001 -> 256 to 192
            ConsoleSystem.PC8001, ConsoleSystem.PC8801, ConsoleSystem.PC9801, ConsoleSystem.PC9821 -> 640 to 400
            else -> 256 to 240
        }
        runtime.videoWidthState.intValue = dw
        runtime.videoHeightState.intValue = dh
    }

    private fun toggleNecKeyboard() {
        if (activeSystem.isComputer) showNecKeyboardState.value = !showNecKeyboardState.value
    }

    private fun togglePauseMenu() = setPaused(!showPauseMenuState.value)

    private fun handleBackNavigation() {
        val action = GrafxBackNavigation.resolve(
            missingBiosOpen = runtime.missingBiosInfoState.value != null,
            hardcoreConfirmOpen = raCtrl.showSwitchToHardcoreDialogState.value,
            raAccountOpen = showRaAccountState.value,
            ramFinderOpen = showRamFinderState.value,
            overlayPickerOpen = showOverlayPickerState.value,
            skinPickerOpen = showSkinPickerState.value,
            swapMediaOpen = showSwapMediaDialogState.value,
            keyboardOpen = showNecKeyboardState.value,
            pauseMenuOpen = showPauseMenuState.value,
        )
        when (action) {
            GrafxBackAction.FINISH_MISSING_BIOS -> finish()
            GrafxBackAction.DISMISS_HARDCORE_CONFIRM -> {
                raCtrl.showSwitchToHardcoreDialogState.value = false
                GrafxPrefs.setRaHardcore(false)
            }
            GrafxBackAction.DISMISS_RA_ACCOUNT -> {
                showRaAccountState.value = false
                raCtrl.refreshRaSessionAsync()
            }
            GrafxBackAction.DISMISS_RAM_FINDER -> showRamFinderState.value = false
            GrafxBackAction.DISMISS_OVERLAY_PICKER -> showOverlayPickerState.value = false
            GrafxBackAction.DISMISS_SKIN_PICKER -> showSkinPickerState.value = false
            GrafxBackAction.DISMISS_SWAP_MEDIA -> dismissSwapMediaDialog()
            GrafxBackAction.CLOSE_KEYBOARD -> showNecKeyboardState.value = false
            GrafxBackAction.RESUME_GAMEPLAY -> setPaused(false)
            GrafxBackAction.OPEN_PAUSE_MENU -> setPaused(true)
        }
    }

    private fun isGameplayMotionActive(): Boolean =
        !showPauseMenuState.value &&
            !showSwapMediaDialogState.value &&
            !showSkinPickerState.value &&
            !showOverlayPickerState.value &&
            !showRamFinderState.value &&
            !showRaAccountState.value &&
            !raCtrl.showSwitchToHardcoreDialogState.value &&
            runtime.missingBiosInfoState.value == null

    private fun setPaused(paused: Boolean) {
        runtime.isPaused.set(paused)
        showPauseMenuState.value = paused
        NativeCore.nativeAudioPause(paused || GrafxPrefs.coreConfigState.value.audioMuted)
        if (paused) {
            runtime.setRewindHold(false)
            inputCtrl.clearAxisAndHotkeyState()
            inputCtrl.clearRightStickDigitalState()
            coreLock.withLock {
                if (runtime.nativeHandle != 0L) runtime.rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(runtime.nativeHandle)
            }
            storage.flushSramIfDirty()
        } else {
            inputCtrl.refreshConnectedGamepads()
        inputCtrl.refreshKeyMappingsCache()
        }
    }

    private fun openSwapMediaDialogFromPause() {
        reopenPauseAfterMediaSwap = true
        setPaused(true)
        showPauseMenuState.value = false
        showSwapMediaDialogState.value = true
    }

    private fun dismissSwapMediaDialog() {
        showSwapMediaDialogState.value = false
        if (reopenPauseAfterMediaSwap) { reopenPauseAfterMediaSwap = false; setPaused(true) }
    }

    private fun performFrameAdvance() {
        if (raCtrl.raHardcoreActive.get()) { showToast(getString(R.string.ra_hardcore_blocked_rewind)); return }
        if (!runtime.isPaused.get()) setPaused(true)
        coreLock.withLock {
            if (runtime.nativeHandle != 0L) {
                NativeCore.nativeRunFrame(runtime.nativeHandle)
                runtime.rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(runtime.nativeHandle)
            }
        }
        runtime.surfaceRenderer.requestVideoRender()
    }

    private fun applyCheats(cheats: List<CheatItem>) {
        if (raCtrl.raHardcoreActive.get()) {
            coreLock.withLock { if (runtime.nativeHandle != 0L) NativeCore.nativeCheatsClear(runtime.nativeHandle) }
            showToast(getString(R.string.ra_hardcore_blocked_cheats))
            return
        }
        if (!runtime.perGameOverrides.areCheatsEnabled()) {
            coreLock.withLock { if (runtime.nativeHandle != 0L) NativeCore.nativeCheatsClear(runtime.nativeHandle) }
            return
        }
        coreLock.withLock { if (runtime.nativeHandle != 0L) runtime.applyCheatsLocked(runtime.nativeHandle, cheats) }
    }

    private fun toggleSixButtonMode(system: ConsoleSystem) {
        if (system == ConsoleSystem.PCFX) {
            showToast("${getString(R.string.sys_six_button_pad)}: ${getString(R.string.enabled)}")
            return
        }
        val prof = GrafxPrefs.getOverlayProfile(system)
        val curPreset = OverlayLayoutPreset.fromKey(prof.layoutPreset)
        val nextSix = !(prof.showSixButtons || curPreset == OverlayLayoutPreset.AVENUE_PAD_6)
        GrafxPrefs.updateOverlayProfile(system) {
            val nextPreset = if (nextSix) OverlayLayoutPreset.AVENUE_PAD_6.key
            else if (curPreset == OverlayLayoutPreset.AVENUE_PAD_6) OverlayLayoutPreset.TURBOPAD.key else it.layoutPreset
            it.copy(showSixButtons = nextSix, layoutPreset = nextPreset)
        }
        GrafxPrefs.updateCoreConfig { it.copy(sixButtonPad = nextSix) }
        runtime.applyCoreConfig()
        inputCtrl.pulseModeAButton()
        showToast("${getString(R.string.sys_six_button_pad)}: ${getString(if (nextSix) R.string.enabled else R.string.disabled)}")
    }

    private fun cycleLeftControlMode(system: ConsoleSystem) {
        val prof = GrafxPrefs.getOverlayProfile(system)
        val next = LeftControlModePolicy.nextMode(prof.leftControlMode, prof.useAnalogStick, system.isArcadeSystem)
        GrafxPrefs.updateOverlayProfile(system) { it.copy(leftControlMode = next, useAnalogStick = (next != 0)) }
        showToast(
            getString(
                when {
                    system.isArcadeSystem && next == 1 -> R.string.overlay_left_ctrl_arcade_lever
                    next == 0 -> R.string.toast_left_ctrl_dpad
                    next == 1 -> R.string.toast_left_ctrl_stick
                    else -> R.string.toast_left_ctrl_floating
                },
            ),
        )
    }

    private fun toggleLeftHandedMode(system: ConsoleSystem) {
        val next = !GrafxPrefs.getOverlayProfile(system).leftHandedMode
        GrafxPrefs.updateOverlayProfile(system) { it.copy(leftHandedMode = next) }
        showToast(getString(if (next) R.string.toast_left_handed_on else R.string.toast_left_handed_off))
    }

    private fun handleTurboSpeedChanged(speedI: Int, speedII: Int) {
        runtime.setTurboSpeeds(speedI, speedII)
        val lvlStr = { lvl: Int ->
            getString(when (lvl) { NativeCore.TURBO_HIGH -> R.string.turbo_level_high; NativeCore.TURBO_MED -> R.string.turbo_level_med; else -> R.string.turbo_level_off })
        }
        if (speedI != lastTurboI) {
            lastTurboI = speedI; showToast(getString(R.string.toast_turbo_i_fmt, lvlStr(speedI)))
        } else if (speedII != lastTurboII) {
            lastTurboII = speedII; showToast(getString(R.string.toast_turbo_ii_fmt, lvlStr(speedII)))
        }
    }

    private fun handleFxModeChanged(mode1B: Boolean, mode2B: Boolean) {
        showToast("${getString(R.string.toast_fx_mode1_fmt, if (mode1B) "B" else "A")} | ${getString(R.string.toast_fx_mode2_fmt, if (mode2B) "B" else "A")}")
    }

    private fun showToast(msg: String) {
        activityScope.launch(Dispatchers.Main) {
            statusToastState.value = msg
            delay(1800L)
            if (statusToastState.value == msg) statusToastState.value = null
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun registerThermalListenerApi29() {
        val pm = powerManager ?: return
        val initialThrottled = pm.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        if (runtime.isThermalThrottled.getAndSet(initialThrottled) != initialThrottled) runtime.applyCoreConfig()
        val listener = (thermalListenerObj as? PowerManager.OnThermalStatusChangedListener)
            ?: PowerManager.OnThermalStatusChangedListener { status ->
                val throttle = status >= PowerManager.THERMAL_STATUS_MODERATE
                if (runtime.isThermalThrottled.getAndSet(throttle) != throttle) runOnUiThread { runtime.applyCoreConfig() }
            }.also { thermalListenerObj = it }
        runCatching { pm.addThermalStatusListener(listener) }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun unregisterThermalListenerApi29() {
        val pm = powerManager ?: return
        val listener = thermalListenerObj as? PowerManager.OnThermalStatusChangedListener ?: return
        runCatching { pm.removeThermalStatusListener(listener) }
    }

    override fun onResume() {
        super.onResume()
        isActivityResumed = true
        supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) AppOrientationManager.applyToActivity(this)
        AppThemeManager.applyImmersiveFullscreen(this)
        val sr = runtime.surfaceRenderer
        sr.refreshDisplayHz()
        sr.syncBackendOnResume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) registerThermalListenerApi29()
        if (runtime.missingBiosInfoState.value != null && runtime.nativeHandle == 0L) romEntry?.let { runtime.checkBiosAndBoot(it) }
        inputCtrl.refreshConnectedGamepads()
        inputCtrl.refreshKeyMappingsCache()
        raCtrl.syncOnResume()
        runtime.applyCoreConfig()
        if (!showPauseMenuState.value && !showSwapMediaDialogState.value && !reopenPauseAfterMediaSwap && runtime.missingBiosInfoState.value == null) {
            runtime.isPaused.set(false)
            NativeCore.nativeAudioPause(GrafxPrefs.coreConfigState.value.audioMuted)
        }
        inputCtrl.sensors.registerSensorsIfNeeded()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) AppThemeManager.applyImmersiveFullscreen(this)
    }

    override fun onPause() {
        super.onPause()
        isActivityResumed = false
        runtime.isPaused.set(true)
        runtime.setRewindHold(false)
        inputCtrl.clearAxisAndHotkeyState()
        runtime.surfaceRenderer.stopVulkanRenderLoop()
        NativeCore.nativeAudioPause(true)
        storage.flushSramAndPlaytime()
        storage.saveAutoStateOnExit(raCtrl.raHardcoreActive.get())
        inputCtrl.sensors.unregisterSensors()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) unregisterThermalListenerApi29()
        if (!runtime.surfaceRenderer.useVulkanState.value) runtime.surfaceRenderer.glView?.onPause()
    }

    override fun onStop() { super.onStop(); storage.flushSramAndPlaytime() }

    override fun onDestroy() {
        inputCtrl.detach()
        storage.stopPeriodicAutoSaveLoop()
        runtime.shutdown()
        raCtrl.shutdown()
        activityScope.cancel()
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isSoftwareKeyboardVisible(window.decorView)) return super.dispatchKeyEvent(event)
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (isSoftwareKeyboardVisible(window.decorView)) return super.onKeyDown(keyCode, event)
        return if (inputCtrl.handleKeyDown(keyCode, event)) true else super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (isSoftwareKeyboardVisible(window.decorView)) return super.onKeyUp(keyCode, event)
        return if (inputCtrl.handleKeyUp(keyCode, event)) true else super.onKeyUp(keyCode, event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (isSoftwareKeyboardVisible(window.decorView)) return super.dispatchGenericMotionEvent(ev)
        return if (isGameplayMotionActive() && inputCtrl.handleGenericMotionEvent(ev)) true else super.dispatchGenericMotionEvent(ev)
    }

    override fun onGenericMotionEvent(event: MotionEvent?): Boolean {
        if (isSoftwareKeyboardVisible(window.decorView)) return super.onGenericMotionEvent(event)
        return if (isGameplayMotionActive() && inputCtrl.handleGenericMotionEvent(event)) true else super.onGenericMotionEvent(event)
    }
}
