package com.stormgrafx.emulator.ui.settings

import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.focusGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stormgrafx.emulator.BuildConfig
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BiosRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RetroArchShaderPreset
import com.stormgrafx.emulator.data.ShaderRepository
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.PhysicalAction
import com.stormgrafx.emulator.model.RightStickMode
import com.stormgrafx.emulator.model.SystemBiosInfo
import com.stormgrafx.emulator.ui.common.StormBottomBackBar
import com.stormgrafx.emulator.ui.common.StormChoiceOption
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCard
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCategory
import com.stormgrafx.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormgrafx.emulator.ui.common.StormHintTrigger
import com.stormgrafx.emulator.ui.common.StormSettingsChoiceDialog
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.emulator.MultiplayerPanelContent
import com.stormgrafx.emulator.ui.emulator.ShaderChainEditorDialog
import com.stormgrafx.emulator.ui.emulator.overlay.OverlayPickerDialog
import com.stormgrafx.emulator.ui.emulator.overlay.labelRes
import com.stormgrafx.emulator.ui.emulator.skin.UnifiedSkinBezelDialog
import com.stormgrafx.emulator.ui.ra.RetroAchievementsSettingsContent
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import com.stormgrafx.emulator.ui.theme.StormBlockFocusCycle
import com.stormgrafx.emulator.ui.theme.StormTvCalibrationBackgroundLayer
import com.stormgrafx.emulator.ui.theme.TvCalibrationMode
import com.stormgrafx.emulator.ui.theme.findComponentActivity
import com.stormgrafx.emulator.ui.theme.rememberStormBlockFocusCycle
import com.stormgrafx.emulator.ui.theme.stormBlockFocusCycle
import com.stormgrafx.emulator.ui.theme.watermelon
import com.stormgrafx.emulator.update.DualMirrorUpdateBundle
import com.stormgrafx.emulator.update.StormUpdateDialog
import com.stormgrafx.emulator.update.StormUpdateInfoDialog
import com.stormgrafx.emulator.update.StormUpdateInfoMode
import com.stormgrafx.emulator.update.StormUpdateMirrorClient
import com.stormgrafx.emulator.update.StormUpdateProgressDialog
import com.stormgrafx.emulator.update.StormUpdateSession
import com.stormgrafx.emulator.update.UpdateCheckResult
import com.stormgrafx.emulator.update.UpdateDownloadState
import com.stormgrafx.emulator.vulkandriver.AdrenoSubFamily
import com.stormgrafx.emulator.vulkandriver.GpuDeviceProfile
import com.stormgrafx.emulator.vulkandriver.GpuVendorFamily
import com.stormgrafx.emulator.vulkandriver.GraphicsTelemetry
import com.stormgrafx.emulator.vulkandriver.MaliArchFamily
import com.stormgrafx.emulator.vulkandriver.VulkanDriverRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.grafx.NativeCore

@Composable
internal fun SettingsScreen(
    awaitingBinding: Pair<Int, PhysicalAction>?,
    shaderTick: Int,
    biosTick: Int = 0,
    launchedInGame: Boolean = false,
    onReturnToGame: () -> Unit = {},
    onCloseActivity: () -> Unit,
    onImportBios: () -> Unit,
    onImportShader: (ConsoleSystem) -> Unit,
    onOpenLayoutEditor: (ConsoleSystem) -> Unit,
    onStartBindKey: (Int, PhysicalAction) -> Unit,
    onCancelBindKey: () -> Unit,
    onExportBackup: () -> Unit,
    onAddRomFolder: () -> Unit,
    onRegisterBlockCycle: (StormBlockFocusCycle) -> Unit = {},
) {
    val colors = watermelon
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isTabletTwoCol = configuration.screenWidthDp >= 600
    val scope = rememberCoroutineScope()
    val cfg = GrafxPrefs.coreConfigState.value
    val displayRefreshHz = remember { readDisplayRefreshHz(context) }

    var selectedGamepadPlayerPort by remember { mutableIntStateOf(0) }
    var currentPageName by rememberSaveable { mutableStateOf(SettingsPage.HOME.name) }
    val currentPage = remember(currentPageName) {
        runCatching { SettingsPage.valueOf(currentPageName) }.getOrDefault(SettingsPage.HOME)
    }
    var lastFocusedSettingKey by rememberSaveable { mutableStateOf<String?>(null) }
    val scrollPosByPage = remember { mutableMapOf<String, Int>() }
    val settingsBlockCycle = rememberStormBlockFocusCycle(2)
    LaunchedEffect(settingsBlockCycle) {
        onRegisterBlockCycle(settingsBlockCycle)
    }
    val pageContentFocus = settingsBlockCycle.blocks[1]
    val pageScrollState = rememberScrollState()
    val settingsView = LocalView.current
    val settingsCtx = LocalContext.current
    val settingsIsTv = remember(settingsCtx) { (((settingsCtx.getSystemService(android.content.Context.UI_MODE_SERVICE) as? android.app.UiModeManager)?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION) || settingsCtx.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val navigateToPageWithState: (SettingsPage) -> Unit = { target ->
        scrollPosByPage[currentPageName] = pageScrollState.value
        lastFocusedSettingKey = target.name
        currentPageName = target.name
    }
    LaunchedEffect(currentPageName, searchOpen, settingsIsTv) {
        if (searchOpen) {
            scrollPosByPage[currentPageName] = pageScrollState.value
            return@LaunchedEffect
        }
        val savedPos = scrollPosByPage[currentPageName] ?: 0
        withFrameNanos { }
        runCatching { pageScrollState.requestScrollToItem(savedPos) }
        val wantFocus = settingsIsTv || !settingsView.isInTouchMode || android.view.InputDevice.getDeviceIds().any { id -> val d = android.view.InputDevice.getDevice(id); d != null && !d.isVirtual && ((d.sources and android.view.InputDevice.SOURCE_GAMEPAD) == android.view.InputDevice.SOURCE_GAMEPAD || (d.sources and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) }
        if (!wantFocus) return@LaunchedEffect
        for (attempt in 0 until 6) {
            withFrameNanos { }
            val ok = restoreFocusToPreference(pageContentFocus)
            if (ok) break
            kotlinx.coroutines.delay(30L)
        }
    }
    var skinDialogSystem by remember { mutableStateOf<ConsoleSystem?>(null) }
    var overlayDialogSystem by remember { mutableStateOf<ConsoleSystem?>(null) }
    var shaderTabSystem by remember { mutableStateOf(ConsoleSystem.TG16) }
    var controlsTabSystem by remember { mutableStateOf(ConsoleSystem.TG16) }
    val dlg = remember { SettingsDialogFlags() }
    var foundUpdate by remember { mutableStateOf<DualMirrorUpdateBundle?>(null) }
    var activeProgressVersion by remember { mutableStateOf<String?>(null) }
    var updateInfoDialog by remember { mutableStateOf<Pair<StormUpdateInfoMode, String?>?>(null) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    val sessionDownloadState by StormUpdateSession.state.collectAsState()
    val sessionBackgrounded by StormUpdateSession.isBackgrounded.collectAsState()
    val cleanAppVer = remember { BuildConfig.VERSION_NAME.trim().removePrefix("v").removePrefix("V") }
    val runManualUpdateCheck: () -> Unit = {
        updateStatus = context.getString(R.string.update_checking)
        scope.launch {
            when (
                val res = StormUpdateMirrorClient.checkLatestUpdateDetailed(
                    preferredSource = GrafxPrefs.coreConfigState.value.updateSourcePref,
                    updateChannel = "stable",
                )
            ) {
                is UpdateCheckResult.Available -> {
                    foundUpdate = res.bundle
                    val cleanRelVer = res.bundle.primary.version.trim().removePrefix("v").removePrefix("V")
                    updateStatus = context.getString(R.string.update_available_fmt, cleanRelVer)
                }
                is UpdateCheckResult.UpToDate -> {
                    updateStatus = context.getString(R.string.update_latest, cleanAppVer)
                    updateInfoDialog = StormUpdateInfoMode.UP_TO_DATE to null
                }
                is UpdateCheckResult.Error -> {
                    updateStatus = context.getString(R.string.update_error_title)
                    updateInfoDialog = StormUpdateInfoMode.ERROR to res.message
                }
            }
        }
    }

    var gfxTelemetry by remember {
        mutableStateOf(
            GraphicsTelemetry(
                vulkanSupported = false,
                gpuName = "",
                vulkanDeviceApi = "",
                vulkanInstanceApi = "",
                glesVersion = "3.0",
            )
        )
    }
    var nativeVkTelemetry by remember { mutableStateOf(NativeVulkanTelemetryParsed()) }
    var gpuProfile by remember {
        mutableStateOf(
            GpuDeviceProfile(
                telemetry = GraphicsTelemetry(false, "", "", "", "3.0"),
                gpuDescription = "",
                vendorFamily = GpuVendorFamily.OTHER,
                adrenoSubFamily = AdrenoSubFamily.NON_ADRENO,
                maliArchFamily = MaliArchFamily.NON_MALI,
                isAdrenoTurnipCapable = false,
                isMalisx2Supported = false,
                hasPanfrostKernel = false,
                driverInfo = "",
                recommendedDriverTitle = null,
                supportsCustomDrivers = false,
                blockReason = null,
            )
        )
    }
    var librashaderReady by remember { mutableStateOf(false) }
    var shaderPresets by remember { mutableStateOf<List<RetroArchShaderPreset>>(emptyList()) }
    var shaderLocalTick by remember { mutableIntStateOf(0) }
    var biosSystemsInfo by remember { mutableStateOf<List<SystemBiosInfo>>(emptyList()) }
    var biosDirPath by remember { mutableStateOf(cfg.biosDirPath) }

    LaunchedEffect(cfg.customVulkanDriverPath) {
        val (tel, parsedVk, profile, libra) = withContext(Dispatchers.IO) {
            val t = VulkanDriverRepository.readGraphicsTelemetry(context)
            val vkRaw = runCatching { NativeCore.nativeGetVulkanTelemetry() }.getOrDefault("")
            val pVk = NativeVulkanTelemetryParsed.parse(vkRaw)
            val prof = VulkanDriverRepository.detectGpuProfile(context)
            val lib = runCatching { NativeCore.nativeIsLibrashaderAvailable() }.getOrDefault(false)
            Quadruple(t, pVk, prof, lib)
        }
        gfxTelemetry = tel
        nativeVkTelemetry = parsedVk
        gpuProfile = profile
        librashaderReady = libra
    }

    LaunchedEffect(shaderTick, shaderLocalTick) {
        shaderPresets = withContext(Dispatchers.IO) {
            ShaderRepository.listPresets(context)
        }
    }

    LaunchedEffect(biosTick) {
        val (dir, list) = withContext(Dispatchers.IO) {
            BiosRepository.effectiveBiosDir(context).absolutePath to BiosRepository.inspectAllSystems(context)
        }
        biosDirPath = dir
        biosSystemsInfo = list
    }

    val vkSupported = gfxTelemetry.vulkanSupported
    val isMaliDevice = nativeVkTelemetry.isMali || gpuProfile.vendorFamily == GpuVendorFamily.ARM_MALI
    val vkGpuName = nativeVkTelemetry.deviceName.ifBlank { gfxTelemetry.gpuName }.ifBlank { gpuProfile.gpuDescription }

    val handleBack: () -> Unit = {
        if (awaitingBinding != null) {
            onCancelBindKey()
        } else if (searchOpen) {
            searchOpen = false
            searchQuery = ""
        } else if (currentPage == SettingsPage.GAMEPAD) {
            navigateToPageWithState(SettingsPage.CONTROLS)
        } else if (currentPage == SettingsPage.HOME) {
            onCloseActivity()
        } else {
            navigateToPageWithState(SettingsPage.HOME)
        }
    }

    BackHandler(onBack = handleBack)

    val pageTitle = settingsPageTitle(currentPage)
    val pageSubtitle = settingsPageSubtitle(currentPage)
    val pageIcon = settingsPageIcon(currentPage)

    // Dynamic live summaries for Home cards (STORM CORE + STORM COMPILER)
    val systemLiveSub = "STORM CORE \u2022 STORM COMPILER \u2022 ${cfg.cpuOverclockPct}%"
    val rendererShort = if (cfg.graphicsBackend == 1 && vkSupported) "Vulkan" else "OpenGL"
    val videoLiveSub = "$rendererShort \u2022 ${stringResource(R.string.vid_scale_native_fmt, cfg.resolutionScale)}"
    val audioInterpShort = stringResource(
        when (cfg.audioInterpMode) {
            NativeCore.INTERP_NEAREST -> R.string.aud_interp_nearest
            NativeCore.INTERP_HERMITE -> R.string.aud_interp_hermite
            else -> R.string.aud_interp_linear
        },
    )
    val audioStateLabel = if (cfg.audioMuted) stringResource(R.string.off_label) else stringResource(R.string.aud_latency_ms_fmt, cfg.audioLatencyMs)
    val audioLiveSub = "$audioStateLabel \u2022 $audioInterpShort"
    val controlsLiveSub = "${stringResource(R.string.ctrl_gamepad)} \u2022 ${stringResource(R.string.skin_title)}"
    val periodicSub = if (cfg.periodicAutoSaveMin <= 0) {
        stringResource(R.string.off_label)
    } else {
        stringResource(R.string.save_periodic_min_fmt, cfg.periodicAutoSaveMin)
    }
    val saveFilesLiveSub = "${if (cfg.autoSaveOnExit) stringResource(R.string.save_auto_exit_title) else stringResource(R.string.off_label)} \u2022 $periodicSub"
    val folderCount = GrafxPrefs.romFoldersState.value.size
    val cardStyleLabel = when (AppThemeManager.cardStyleState.value) {
        "3d_boxart" -> stringResource(R.string.card_style_3d)
        "flat_minimal" -> stringResource(R.string.card_style_minimal)
        else -> stringResource(R.string.card_style_glass)
    }
    val libraryLiveSub = stringResource(R.string.rom_folders_count_fmt, folderCount)
    val activeThemeName = themeOptionLabel(AppThemeManager.themeState.value)
    val generalLiveSub = "$activeThemeName \u2022 $cardStyleLabel"
    val channelLabel = stringResource(R.string.update_channel_stable)
    val aboutLiveSub = "$cleanAppVer \u2022 $channelLabel"
    val raUser = GrafxPrefs.getRaUsername()
    val raLiveSub = if (raUser.isNotBlank() && GrafxPrefs.getRaToken().isNotBlank()) {
        stringResource(R.string.ra_connected_as, "$raUser (${stringResource(R.string.unit_pts_fmt, GrafxPrefs.getRaPoints())})")
    } else {
        stringResource(R.string.ra_not_connected)
    }

    val searchIndex = buildSettingsSearchIndex()
    val tvCalMode = TvCalibrationMode.fromId(cfg.tvCalibrationMode)
    val tvBgEnabled = cfg.tvCalibrationAsBackground && tvCalMode != TvCalibrationMode.OFF
    val panelBg = if (tvBgEnabled) androidx.compose.ui.graphics.Color.Transparent else colors.bg

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .stormBlockFocusCycle(settingsBlockCycle),
    ) {
        StormTvCalibrationBackgroundLayer(
            mode = tvCalMode,
            enabled = tvBgEnabled,
            isDarkTheme = colors.isDark,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(if (tvBgEnabled) androidx.compose.ui.graphics.Color.Transparent else colors.bg),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(settingsBlockCycle.blocks[0])
                    .focusGroup(),
            ) {
                SettingsTopHeaderBar(
                    pageIcon = pageIcon,
                    pageTitle = pageTitle,
                    pageSubtitle = pageSubtitle,
                    launchedInGame = launchedInGame,
                    showSearchAction = currentPage == SettingsPage.HOME,
                    onReturnToGame = onReturnToGame,
                    onOpenSearch = { searchOpen = true },
                    backgroundColor = panelBg,
                )
            }

        // Scrollable vertical body (1:1 STORM DS standalone preference cards)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .stormHorizontalSafePadding()
                .focusRequester(pageContentFocus).focusGroup().verticalScroll(pageScrollState)
                .padding(bottom = 16.dp),
        ) {
            when (currentPage) {
                SettingsPage.HOME -> SettingsHomePageContent(
                    isTabletTwoCol = isTabletTwoCol,
                    systemLiveSub = systemLiveSub,
                    videoLiveSub = videoLiveSub,
                    audioLiveSub = audioLiveSub,
                    controlsLiveSub = controlsLiveSub,
                    raLiveSub = raLiveSub,
                    libraryLiveSub = libraryLiveSub,
                    saveFilesLiveSub = saveFilesLiveSub,
                    generalLiveSub = generalLiveSub,
                    aboutLiveSub = aboutLiveSub,
                    onOpenPage = { page -> navigateToPageWithState(page) },
                )

                SettingsPage.SYSTEM -> SettingsSystemPageContent(
                    cfg = cfg,
                    biosDirPath = biosDirPath,
                    biosSystemsInfo = biosSystemsInfo,
                    onImportBios = onImportBios,
                    dlg = dlg,
                )

                SettingsPage.VIDEO -> SettingsVideoPageContent(
                    cfg = cfg,
                    vkSupported = vkSupported,
                    gfxTelemetry = gfxTelemetry,
                    nativeVkTelemetry = nativeVkTelemetry,
                    gpuProfile = gpuProfile,
                    vkGpuName = vkGpuName,
                    librashaderReady = librashaderReady,
                    shaderTabSystem = shaderTabSystem,
                    onShaderTabChange = { shaderTabSystem = it },
                    shaderPresets = shaderPresets,
                    onImportShader = onImportShader,
                    displayRefreshHz = displayRefreshHz,
                    dlg = dlg,
                )

                SettingsPage.AUDIO -> SettingsAudioPageContent(cfg = cfg, dlg = dlg)

                SettingsPage.CONTROLS -> SettingsControlsPageContent(
                    context = context,
                    cfg = cfg,
                    controlsTabSystem = controlsTabSystem,
                    onControlsTabChange = { controlsTabSystem = it },
                    onOpenGamepadPage = { slot -> selectedGamepadPlayerPort = slot; navigateToPageWithState(SettingsPage.GAMEPAD) },
                    onOpenLayoutEditor = onOpenLayoutEditor,
                    onOpenSkinDialog = { skinDialogSystem = it },
                    onOpenOverlayDialog = { overlayDialogSystem = it },
                    dlg = dlg,
                )

                SettingsPage.GAMEPAD -> {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        PhysicalInputSetupContent(
                            awaitingBinding = awaitingBinding,
                            initialPlayerPort = selectedGamepadPlayerPort,
                            onStartBind = onStartBindKey,
                            onCancelBind = onCancelBindKey,
                        )
                    }
                }

                SettingsPage.SAVE_FILES -> {
                    StormDsPreferenceCategory(stringResource(R.string.set_save_files))
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.save_auto_exit_title),
                        summary = stringResource(R.string.save_auto_exit_sub),
                        checked = cfg.autoSaveOnExit,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(autoSaveOnExit = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.save_auto_load_title),
                        summary = stringResource(R.string.save_auto_load_sub),
                        checked = cfg.autoLoadOnStart,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(autoLoadOnStart = c) } },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.save_periodic_title),
                        summary = periodicSub,
                        onClick = { dlg.showPeriodicSaveChoice = true },
                    )
                    StormDsPreferenceCategory(stringResource(R.string.save_sram_info_title))
                    StormDsPreferenceCard(
                        title = stringResource(R.string.save_sram_info_title),
                        summary = stringResource(R.string.save_sram_info_sub),
                        trailing = {
                            StormHintTrigger(
                                title = stringResource(R.string.save_sram_info_title),
                                message = stringResource(R.string.save_sram_info_sub),
                            )
                        },
                    )
                }

                SettingsPage.MULTIPLAYER -> {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        MultiplayerPanelContent(nativeHandle = 0L)
                    }
                }

                SettingsPage.RETROACHIEVEMENTS -> {
                    RetroAchievementsSettingsContent()
                }

                SettingsPage.LIBRARY -> SettingsLibraryPageContent(
                    context = context,
                    cfg = cfg,
                    onAddRomFolder = onAddRomFolder,
                    dlg = dlg,
                )

                SettingsPage.GENERAL -> SettingsGeneralPageContent(
                    cfg = cfg,
                    cardStyleLabel = cardStyleLabel,
                    onExportBackup = onExportBackup,
                    dlg = dlg,
                )

                SettingsPage.ABOUT -> SettingsAboutPageContent(
                    context = context,
                    cfg = cfg,
                    cleanAppVer = cleanAppVer,
                    vkSupported = vkSupported,
                    vkGpuName = vkGpuName,
                    gfxTelemetry = gfxTelemetry,
                    librashaderReady = librashaderReady,
                    updateStatus = updateStatus,
                    onRunManualUpdateCheck = runManualUpdateCheck,
                    dlg = dlg,
                )
            }
        }

        // STORM DS Identical Bottom-Centered Circular Back Button Footer (NO divider above it)
        StormBottomBackBar(
            onBack = handleBack,
            backgroundColor = panelBg,
            showDivider = false,
            applyNavigationBarPadding = true,
        )
        }
    }

    if (searchOpen) {
        SettingsSearchModalDialog(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            entries = searchIndex,
            onSelectEntry = { entry ->
                navigateToPageWithState(entry.page)
                searchOpen = false
                searchQuery = ""
            },
            onDismiss = {
                searchOpen = false
                searchQuery = ""
            },
        )
    }

    skinDialogSystem?.let { sys ->
        UnifiedSkinBezelDialog(initialSystem = sys, onDismiss = { skinDialogSystem = null })
    }

    overlayDialogSystem?.let { sys ->
        OverlayPickerDialog(initialSystem = sys, onDismiss = { overlayDialogSystem = null })
    }

    if (dlg.showShaderChainEditor) {
        val curPath = GrafxPrefs.getOverlayProfile(shaderTabSystem).retroArchShaderPath
        ShaderChainEditorDialog(
            initialPresetPath = curPath,
            onPresetApplied = { path ->
                GrafxPrefs.updateOverlayProfile(shaderTabSystem) { it.copy(retroArchShaderPath = path) }
                runCatching { NativeCore.nativeSetRetroArchShader(path.ifBlank { null }) }
                shaderLocalTick++
            },
            onDismiss = { dlg.showShaderChainEditor = false },
        )
    }

    if (dlg.showRightStickModeChoice) {
        val modes = RightStickMode.entries
        val curOv = GrafxPrefs.overlayStates[controlsTabSystem]?.value ?: GrafxPrefs.getOverlayProfile(controlsTabSystem)
        val selIdx = modes.indexOf(curOv.rightStickMode).coerceAtLeast(0)
        fun rightStickDescRes(mode: RightStickMode): Int = when (mode) {
            RightStickMode.AUTO -> R.string.right_stick_mode_auto_desc
            RightStickMode.NEC_MOUSE -> R.string.right_stick_mode_nec_mouse_desc
            RightStickMode.FACE_BUTTONS -> R.string.right_stick_mode_face_buttons_desc
            RightStickMode.DPAD_MIRROR -> R.string.right_stick_mode_dpad_mirror_desc
            RightStickMode.HOTKEYS -> R.string.right_stick_mode_hotkeys_desc
            RightStickMode.OFF -> R.string.right_stick_mode_off_desc
        }
        val opts = modes.map { m ->
            StormChoiceOption(
                title = stringResource(m.labelRes()),
                subtitle = stringResource(rightStickDescRes(m)),
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.right_stick_mode_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Gamepad,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = modes.getOrElse(idx) { RightStickMode.AUTO }
                GrafxPrefs.updateOverlayProfile(controlsTabSystem) { it.copy(rightStickMode = chosen) }
            },
            onDismiss = { dlg.showRightStickModeChoice = false },
        )
    }

    SettingsChoiceModalsPart1(cfg = cfg, vkSupported = vkSupported, gfxTelemetry = gfxTelemetry, dlg = dlg)
    SettingsChoiceModalsPart2(context = context, cfg = cfg, dlg = dlg)

    val hostActivity = remember(context) { context.findComponentActivity() }
    val showProgModal = activeProgressVersion != null &&
        !sessionBackgrounded &&
        sessionDownloadState !is UpdateDownloadState.Idle

    if (showProgModal) {
        StormUpdateProgressDialog(
            version = activeProgressVersion ?: foundUpdate?.primary?.version.orEmpty(),
            downloadState = sessionDownloadState,
            onMoveToBackground = { StormUpdateSession.moveToBackground() },
            onCancelDownload = {
                StormUpdateSession.cancelDownload()
                activeProgressVersion = null
            },
            onInstallApk = { apk ->
                val act = hostActivity
                if (act != null) {
                    StormUpdateMirrorClient.installApkWithPermissionCheck(act, apk)
                } else {
                    StormUpdateMirrorClient.installApk(context, apk)
                }
            },
        )
    } else {
        foundUpdate?.let { res ->
            StormUpdateDialog(
                release = res.primary,
                stormRelease = res.stormRelease,
                githubRelease = res.githubRelease,
                preferredSource = cfg.updateSourcePref,
                downloadState = sessionDownloadState,
                onStartDownload = { selectedRel ->
                    activeProgressVersion = selectedRel.version
                    foundUpdate = null
                    StormUpdateSession.startDownload(context, res, selectedRel)
                },
                onInstallApk = { apk ->
                    val act = hostActivity
                    if (act != null) {
                        StormUpdateMirrorClient.installApkWithPermissionCheck(act, apk)
                    } else {
                        StormUpdateMirrorClient.installApk(context, apk)
                    }
                },
                onSkipVersion = {
                    GrafxPrefs.setSkippedUpdateVersion(res.primary.version)
                    foundUpdate = null
                },
                onDismiss = { foundUpdate = null },
            )
        }
    }

    updateInfoDialog?.let { (infoMode, infoMsg) ->
        StormUpdateInfoDialog(
            mode = infoMode,
            message = infoMsg,
            onRetry = if (infoMode == StormUpdateInfoMode.ERROR) runManualUpdateCheck else null,
            onDismiss = { updateInfoDialog = null },
        )
    }
}

@Composable
internal fun settingsPageTitle(page: SettingsPage): String = when (page) {
    SettingsPage.HOME -> stringResource(R.string.settings)
    SettingsPage.SYSTEM -> stringResource(R.string.set_system_title)
    SettingsPage.VIDEO -> stringResource(R.string.set_video_title)
    SettingsPage.AUDIO -> stringResource(R.string.set_audio_title)
    SettingsPage.CONTROLS -> stringResource(R.string.set_controls_title)
    SettingsPage.GAMEPAD -> stringResource(R.string.ctrl_gamepad)
    SettingsPage.SAVE_FILES -> stringResource(R.string.set_save_files)
    SettingsPage.MULTIPLAYER -> stringResource(R.string.set_multiplayer_title)
    SettingsPage.RETROACHIEVEMENTS -> stringResource(R.string.set_ra_title)
    SettingsPage.LIBRARY -> stringResource(R.string.set_library_title)
    SettingsPage.GENERAL -> stringResource(R.string.set_general_title)
    SettingsPage.ABOUT -> stringResource(R.string.set_about_title)
}

@Composable
internal fun settingsPageSubtitle(page: SettingsPage): String = when (page) {
    SettingsPage.HOME -> stringResource(R.string.settings_sub_home)
    SettingsPage.SYSTEM -> stringResource(R.string.settings_sub_system)
    SettingsPage.VIDEO -> stringResource(R.string.settings_sub_video)
    SettingsPage.AUDIO -> stringResource(R.string.settings_sub_audio)
    SettingsPage.CONTROLS -> stringResource(R.string.settings_sub_controls)
    SettingsPage.GAMEPAD -> stringResource(R.string.settings_sub_gamepad)
    SettingsPage.SAVE_FILES -> stringResource(R.string.settings_sub_save_files)
    SettingsPage.MULTIPLAYER -> stringResource(R.string.settings_sub_multiplayer)
    SettingsPage.RETROACHIEVEMENTS -> stringResource(R.string.settings_sub_ra)
    SettingsPage.LIBRARY -> stringResource(R.string.settings_sub_library)
    SettingsPage.GENERAL -> stringResource(R.string.settings_sub_general)
    SettingsPage.ABOUT -> stringResource(R.string.settings_sub_about)
}

private suspend fun androidx.compose.foundation.ScrollState.requestScrollToItem(offsetPx: Int) {
    scrollTo(offsetPx.coerceAtLeast(0))
}

private fun restoreFocusToPreference(focusRequester: FocusRequester): Boolean {
    return runCatching {
        focusRequester.requestFocus()
        true
    }.getOrDefault(false)
}
