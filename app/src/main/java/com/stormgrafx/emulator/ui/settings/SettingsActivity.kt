package com.stormgrafx.emulator.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import com.stormgrafx.emulator.common.DirectoryPermission
import com.stormgrafx.emulator.common.DirectoryPickerContract
import com.stormgrafx.emulator.common.takePersistableDirectoryPermission
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.onSizeChanged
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import com.stormgrafx.emulator.BuildConfig
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BiosRepository
import com.stormgrafx.emulator.data.BoxArtRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RetroAchievementsClient
import com.stormgrafx.emulator.data.RetroArchShaderPreset
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.data.ShaderRepository
import com.stormgrafx.emulator.model.AppOrientation
import com.stormgrafx.emulator.model.BiosPolicy
import com.stormgrafx.emulator.model.BiosStatusKind
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.GrafxCoreConfig
import com.stormgrafx.emulator.model.PhysicalAction
import com.stormgrafx.emulator.model.RightStickMode
import com.stormgrafx.emulator.model.SystemBiosInfo
import com.stormgrafx.emulator.ui.common.StormBottomBackBar
import com.stormgrafx.emulator.ui.common.StormChoiceOption
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCard
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCategory
import com.stormgrafx.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormgrafx.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormgrafx.emulator.ui.common.StormSettingsChoiceDialog
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.common.stormTopSystemBarPadding
import com.stormgrafx.emulator.ui.emulator.MultiplayerPanelContent
import com.stormgrafx.emulator.ui.emulator.overlay.LayoutEditorActivity
import com.stormgrafx.emulator.ui.emulator.overlay.ButtonThemeManager
import com.stormgrafx.emulator.ui.common.StormShaderGalleryDialog
import com.stormgrafx.emulator.ui.emulator.ShaderChainEditorDialog
import com.stormgrafx.emulator.ui.emulator.overlay.OverlayPickerDialog
import com.stormgrafx.emulator.ui.emulator.overlay.labelRes
import com.stormgrafx.emulator.ui.emulator.skin.ConsoleSkinPickerDialog
import com.stormgrafx.emulator.ui.emulator.skin.GrafxSkinId
import com.stormgrafx.emulator.ui.ra.RetroAchievementsSettingsContent
import com.stormgrafx.emulator.ui.theme.ACCENT_PRESETS
import com.stormgrafx.emulator.ui.theme.AppOrientationManager
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.StormWatermelonTheme
import com.stormgrafx.emulator.ui.theme.Theme
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.findComponentActivity
import com.stormgrafx.emulator.ui.theme.watermelon
import com.stormgrafx.emulator.update.DualMirrorUpdateBundle
import com.stormgrafx.emulator.update.StormUpdateDialog
import com.stormgrafx.emulator.update.StormUpdateInfoDialog
import com.stormgrafx.emulator.update.StormUpdateInfoMode
import com.stormgrafx.emulator.update.StormUpdateMirrorClient
import com.stormgrafx.emulator.update.StormUpdateProgressDialog
import com.stormgrafx.emulator.update.StormUpdateSession
import com.stormgrafx.emulator.update.UpdateCheckResult
import com.stormgrafx.emulator.update.UpdateDownloadSource
import com.stormgrafx.emulator.update.UpdateDownloadState
import com.stormgrafx.emulator.vulkandriver.AdrenoSubFamily
import com.stormgrafx.emulator.vulkandriver.GpuDeviceProfile
import com.stormgrafx.emulator.vulkandriver.GpuVendorFamily
import com.stormgrafx.emulator.vulkandriver.GraphicsTelemetry
import com.stormgrafx.emulator.vulkandriver.MaliArchFamily
import com.stormgrafx.emulator.vulkandriver.VulkanDriverManager
import com.stormgrafx.emulator.vulkandriver.VulkanDriverManagerSheet
import com.stormgrafx.emulator.vulkandriver.VulkanDriverRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.grafx.NativeCore
import kotlin.math.roundToInt

private data class NativeVulkanTelemetryParsed(
    val deviceName: String = "",
    val deviceApiVersion: String = "",
    val instanceApiVersion: String = "",
    val vendorIdHex: String = "",
    val deviceIdHex: String = "",
    val isMali: Boolean = false,
    val isMaliG52G57: Boolean = false,
    val isMalisx2OrPanvk: Boolean = false,
    val maxSampledImages: Int = 0,
    val maxStorageImages: Int = 0,
) {
    companion object {
        fun parse(raw: String): NativeVulkanTelemetryParsed {
            if (raw.isBlank()) return NativeVulkanTelemetryParsed()
            val parts = raw.split('|')
            return NativeVulkanTelemetryParsed(
                deviceName = parts.getOrNull(0)?.trim().orEmpty(),
                deviceApiVersion = parts.getOrNull(1)?.trim().orEmpty(),
                instanceApiVersion = parts.getOrNull(2)?.trim().orEmpty(),
                vendorIdHex = parts.getOrNull(3)?.trim().orEmpty(),
                deviceIdHex = parts.getOrNull(4)?.trim().orEmpty(),
                isMali = parts.getOrNull(5)?.trim() == "1",
                isMaliG52G57 = parts.getOrNull(6)?.trim() == "1",
                isMalisx2OrPanvk = parts.getOrNull(7)?.trim() == "1",
                maxSampledImages = parts.getOrNull(8)?.trim()?.toIntOrNull() ?: 0,
                maxStorageImages = parts.getOrNull(9)?.trim()?.toIntOrNull() ?: 0,
            )
        }
    }
}

private enum class SettingsPage {
    HOME,
    SYSTEM,
    VIDEO,
    AUDIO,
    CONTROLS,
    GAMEPAD,
    SAVE_FILES,
    MULTIPLAYER,
    RETROACHIEVEMENTS,
    LIBRARY,
    GENERAL,
    ABOUT,
}

private data class SettingsSearchEntry(
    val title: String,
    val categoryTitle: String,
    val page: SettingsPage,
    val icon: ImageVector,
)

class SettingsActivity : AppCompatActivity() {
    private val awaitingActionState = mutableStateOf<PhysicalAction?>(null)
    private var pendingShaderSystem: ConsoleSystem = ConsoleSystem.TG16
    private val shaderRefreshTick = mutableIntStateOf(0)
    private val biosRefreshTick = mutableIntStateOf(0)

    private val biosImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                val res = BiosRepository.importBiosUri(this@SettingsActivity, uri)
                res.onSuccess { (fileName, md5) ->
                    biosRefreshTick.intValue++
                    Toast.makeText(
                        this@SettingsActivity,
                        getString(R.string.bios_import_success_fmt, fileName, md5.take(8)),
                        Toast.LENGTH_SHORT,
                    ).show()
                }.onFailure { err ->
                    Toast.makeText(
                        this@SettingsActivity,
                        err.message ?: getString(R.string.bios_import_failed),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    private val shaderImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                val docName = runCatching { DocumentFile.fromSingleUri(this@SettingsActivity, uri)?.name }.getOrNull()
                val imported = ShaderRepository.importCustomShader(this@SettingsActivity, uri, docName)
                if (imported != null) {
                    GrafxPrefs.updateOverlayProfile(pendingShaderSystem) { it.copy(retroArchShaderPath = imported.path) }
                    shaderRefreshTick.intValue++
                    Toast.makeText(this@SettingsActivity, "${pendingShaderSystem.label}: ${imported.name}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val backupExportPicker = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.openOutputStream(uri)?.use { it.write(GrafxPrefs.exportAllPrefsJson().toByteArray()) }
                Toast.makeText(this, getString(R.string.export_backup), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val romFolderPicker = registerForActivityResult(
        DirectoryPickerContract(DirectoryPermission.READ_WRITE)
    ) { uri ->
        if (uri != null) {
            this@SettingsActivity.takePersistableDirectoryPermission(uri)
            GrafxPrefs.addRomFolder(uri.toString())
            lifecycleScope.launch {
                RomRepository.scanFolders(this@SettingsActivity)
            }
            Toast.makeText(this, getString(R.string.add_rom_folder), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        AppThemeManager.applyEdgeToEdgeTheme(this)
        AppThemeManager.applyImmersiveFullscreen(this)
        val launchedInGame = intent.getBooleanExtra("in_game", false) || intent.getBooleanExtra("extra_in_game", false)

        setContent {
            StormWatermelonTheme {
                SettingsScreen(
                    awaitingAction = awaitingActionState.value,
                    shaderTick = shaderRefreshTick.intValue,
                    biosTick = biosRefreshTick.intValue,
                    launchedInGame = launchedInGame,
                    onReturnToGame = { finish() },
                    onCloseActivity = { finish() },
                    onImportBios = { biosImportPicker.launch(arrayOf("*/*")) },
                    onImportShader = { sys ->
                        pendingShaderSystem = sys
                        shaderImportPicker.launch(arrayOf("*/*"))
                    },
                    onOpenLayoutEditor = { sys ->
                        val intent = Intent(this@SettingsActivity, LayoutEditorActivity::class.java).apply {
                            putExtra("system", sys.name)
                        }
                        startActivity(intent)
                    },
                    onStartBindKey = { action -> awaitingActionState.value = action },
                    onCancelBindKey = { awaitingActionState.value = null },
                    onExportBackup = { backupExportPicker.launch("storm_grafx_backup.json") },
                    onAddRomFolder = {
                        romFolderPicker.launch(
                            DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:GAMES"),
                        )
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        supportActionBar?.hide()
        AppThemeManager.applyImmersiveFullscreen(this)
        StormUpdateSession.retryPendingInstallIfPermitted(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            AppThemeManager.applyImmersiveFullscreen(this)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val action = awaitingActionState.value
        if (action != null) {
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                awaitingActionState.value = null
                return true
            }
            GrafxPrefs.setKeyCodeForAction(action, keyCode)
            awaitingActionState.value = null
            val cleanKey = KeyEvent.keyCodeToString(keyCode).replace("KEYCODE_", "").replace("BUTTON_", "").replace("_", " ")
            Toast.makeText(this, "${getString(actionLabelRes(action))}: $cleanKey", Toast.LENGTH_SHORT).show()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}

private class SettingsDialogFlags {
    var showVulkanDriverSheet by mutableStateOf(false)
    var showOptimizationProfileChoice by mutableStateOf(false)
    var showCompilerModeChoice by mutableStateOf(false)
    var showCompilerCacheChoice by mutableStateOf(false)
    var showPc88ModelChoice by mutableStateOf(false)
    var showPc98ClockChoice by mutableStateOf(false)
    var showColorCorrectionChoice by mutableStateOf(false)
    var showFrameSkipChoice by mutableStateOf(false)
    var showRunAheadChoice by mutableStateOf(false)
    var showResolutionScaleChoice by mutableStateOf(false)
    var showAspectModeChoice by mutableStateOf(false)
    var showAudioHighpassChoice by mutableStateOf(false)
    var showRendererChoice by mutableStateOf(false)
    var showFsrQualityChoice by mutableStateOf(false)
    var showDepth3dModeChoice by mutableStateOf(false)
    var showDepth3dStrengthChoice by mutableStateOf(false)
    var showVideoFilterChoice by mutableStateOf(false)
    var showUpscalerChoice by mutableStateOf(false)
    var showAudioLatencyChoice by mutableStateOf(false)
    var showAudioInterpChoice by mutableStateOf(false)
    var showPeriodicSaveChoice by mutableStateOf(false)
    var showCardStyleChoice by mutableStateOf(false)
    var showDisplayNameChoice by mutableStateOf(false)
    var showThemeChoice by mutableStateOf(false)
    var showAccentChoice by mutableStateOf(false)
    var showLanguageChoice by mutableStateOf(false)
    var showOrientationChoice by mutableStateOf(false)
    var showFpsPositionChoice by mutableStateOf(false)
    var showUpdateChannelChoice by mutableStateOf(false)
    var showUpdateSourceChoice by mutableStateOf(false)
    var showFastForwardSpeedChoice by mutableStateOf(false)
    var showRewindBufferChoice by mutableStateOf(false)
    var showRightStickModeChoice by mutableStateOf(false)
    var showResetAllConfirm by mutableStateOf(false)
    var showShaderChainEditor by mutableStateOf(false)
    var showShaderPresetChoice by mutableStateOf(false)
}

@Composable
private fun SettingsScreen(
    awaitingAction: PhysicalAction?,
    shaderTick: Int,
    biosTick: Int = 0,
    launchedInGame: Boolean = false,
    onReturnToGame: () -> Unit = {},
    onCloseActivity: () -> Unit,
    onImportBios: () -> Unit,
    onImportShader: (ConsoleSystem) -> Unit,
    onOpenLayoutEditor: (ConsoleSystem) -> Unit,
    onStartBindKey: (PhysicalAction) -> Unit,
    onCancelBindKey: () -> Unit,
    onExportBackup: () -> Unit,
    onAddRomFolder: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isTabletTwoCol = configuration.screenWidthDp >= 600
    val scope = rememberCoroutineScope()
    val cfg = GrafxPrefs.coreConfigState.value
    val displayRefreshHz = remember { readDisplayRefreshHz(context) }

    var currentPageName by rememberSaveable { mutableStateOf(SettingsPage.HOME.name) }
    val currentPage = remember(currentPageName) {
        runCatching { SettingsPage.valueOf(currentPageName) }.getOrDefault(SettingsPage.HOME)
    }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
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
                    updateChannel = GrafxPrefs.coreConfigState.value.updateChannel,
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

    LaunchedEffect(Unit) {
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
        if (awaitingAction != null) {
            onCancelBindKey()
        } else if (searchOpen) {
            searchOpen = false
            searchQuery = ""
        } else if (currentPage == SettingsPage.GAMEPAD) {
            currentPageName = SettingsPage.CONTROLS.name
        } else if (currentPage == SettingsPage.HOME) {
            onCloseActivity()
        } else {
            currentPageName = SettingsPage.HOME.name
        }
    }

    BackHandler(onBack = handleBack)

    val pageTitle = when (currentPage) {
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
    val pageSubtitle = when (currentPage) {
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
    val pageIcon = when (currentPage) {
        SettingsPage.HOME -> Icons.Filled.Settings
        SettingsPage.SYSTEM -> Icons.Filled.Memory
        SettingsPage.VIDEO -> Icons.Filled.Tune
        SettingsPage.AUDIO -> Icons.Filled.GraphicEq
        SettingsPage.CONTROLS, SettingsPage.GAMEPAD -> Icons.Filled.Gamepad
        SettingsPage.SAVE_FILES -> Icons.Filled.Save
        SettingsPage.MULTIPLAYER -> Icons.Filled.Cable
        SettingsPage.RETROACHIEVEMENTS -> Icons.Filled.EmojiEvents
        SettingsPage.LIBRARY -> Icons.Filled.Folder
        SettingsPage.GENERAL -> Icons.Filled.Palette
        SettingsPage.ABOUT -> Icons.Filled.Info
    }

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
    val channelLabel = stringResource(if (cfg.updateChannel == "beta") R.string.update_channel_beta else R.string.update_channel_stable)
    val aboutLiveSub = "$cleanAppVer \u2022 $channelLabel"
    val raUser = GrafxPrefs.getRaUsername()
    val raLiveSub = if (raUser.isNotBlank() && GrafxPrefs.getRaToken().isNotBlank()) {
        stringResource(R.string.ra_connected_as, "$raUser (${stringResource(R.string.unit_pts_fmt, GrafxPrefs.getRaPoints())})")
    } else {
        stringResource(R.string.ra_not_connected)
    }

    val searchIndex = listOf(
        SettingsSearchEntry(stringResource(R.string.language_title), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Language),
        SettingsSearchEntry(stringResource(R.string.opt_profile_title), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.sys_storm_compiler_section), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Speed),
        SettingsSearchEntry(stringResource(R.string.sys_six_button_pad), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Gamepad),
        SettingsSearchEntry(stringResource(R.string.sys_arcade_card), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.sys_pc88_model), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.sys_pc98_cpu_clock), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Speed),
        SettingsSearchEntry(stringResource(R.string.sys_overclock), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Speed),
        SettingsSearchEntry(stringResource(R.string.sys_frame_skip), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.sys_run_ahead), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.sys_rewind), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Restore),
        SettingsSearchEntry(stringResource(R.string.gen_fast_forward_speed), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Speed),
        SettingsSearchEntry(stringResource(R.string.bios_manager_title), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.vid_renderer_title), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tv),
        SettingsSearchEntry(stringResource(R.string.vk_mgr_title), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tv),
        SettingsSearchEntry(stringResource(R.string.vid_scale), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.AspectRatio),
        SettingsSearchEntry(stringResource(R.string.vid_upscaler), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
        SettingsSearchEntry(stringResource(R.string.vid_aspect), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.AspectRatio),
        SettingsSearchEntry(stringResource(R.string.vid_builtin_filter), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
        SettingsSearchEntry(stringResource(R.string.vid_shaders), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
        SettingsSearchEntry(stringResource(R.string.vid_lcd_ghosting), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tv),
        SettingsSearchEntry(stringResource(R.string.ctrl_enable_3d_shell), stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Devices),
        SettingsSearchEntry(stringResource(R.string.skin_title), stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Devices),
        SettingsSearchEntry(stringResource(R.string.vid_depth3d_mode_title), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
        SettingsSearchEntry(stringResource(R.string.aud_enable), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
        SettingsSearchEntry(stringResource(R.string.aud_mute_ff), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
        SettingsSearchEntry(stringResource(R.string.aud_master), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
        SettingsSearchEntry(stringResource(R.string.aud_latency_title), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
        SettingsSearchEntry(stringResource(R.string.aud_interp_title), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
        SettingsSearchEntry(stringResource(R.string.aud_highpass), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
        SettingsSearchEntry(stringResource(R.string.ctrl_gamepad), stringResource(R.string.set_controls_title), SettingsPage.GAMEPAD, Icons.Filled.Gamepad),
        SettingsSearchEntry(stringResource(R.string.right_stick_mode_title), stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Gamepad),
        SettingsSearchEntry(stringResource(R.string.right_stick_deadzone), stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Gamepad),
        SettingsSearchEntry(stringResource(R.string.right_stick_sensitivity), stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Gamepad),
        SettingsSearchEntry(stringResource(R.string.set_touch_mouse_crosshair), stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Gamepad),
        SettingsSearchEntry(stringResource(R.string.save_auto_exit_title), stringResource(R.string.set_save_files), SettingsPage.SAVE_FILES, Icons.Filled.Save),
        SettingsSearchEntry(stringResource(R.string.save_auto_load_title), stringResource(R.string.set_save_files), SettingsPage.SAVE_FILES, Icons.Filled.Save),
        SettingsSearchEntry(stringResource(R.string.save_periodic_title), stringResource(R.string.set_save_files), SettingsPage.SAVE_FILES, Icons.Filled.Save),
        SettingsSearchEntry(stringResource(R.string.set_multiplayer_title), stringResource(R.string.cat_features_tools), SettingsPage.MULTIPLAYER, Icons.Filled.Cable),
        SettingsSearchEntry(stringResource(R.string.set_ra_title), stringResource(R.string.cat_features_tools), SettingsPage.RETROACHIEVEMENTS, Icons.Filled.EmojiEvents),
        SettingsSearchEntry(stringResource(R.string.rom_folders_section), stringResource(R.string.set_library_title), SettingsPage.LIBRARY, Icons.Filled.Folder),
        SettingsSearchEntry(stringResource(R.string.card_style_title), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Palette),
        SettingsSearchEntry(stringResource(R.string.display_name_mode), stringResource(R.string.set_library_title), SettingsPage.LIBRARY, Icons.Filled.Folder),
        SettingsSearchEntry(stringResource(R.string.themes_title), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Palette),
        SettingsSearchEntry(stringResource(R.string.accents_title), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Palette),

        SettingsSearchEntry(stringResource(R.string.app_orientation_title), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Palette),
        SettingsSearchEntry(stringResource(R.string.pause_extended_menu), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Palette),
        SettingsSearchEntry(stringResource(R.string.fps_counter_title), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Speed),
        SettingsSearchEntry(stringResource(R.string.export_backup), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Restore),
        SettingsSearchEntry(stringResource(R.string.reset_all_settings), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.RestartAlt),
        SettingsSearchEntry(stringResource(R.string.check_updates), stringResource(R.string.set_about_title), SettingsPage.ABOUT, Icons.Filled.SystemUpdate),
        SettingsSearchEntry(stringResource(R.string.about_copy_diagnostics), stringResource(R.string.set_about_title), SettingsPage.ABOUT, Icons.Filled.ContentCopy),
        SettingsSearchEntry(stringResource(R.string.about_credits_title), stringResource(R.string.set_about_title), SettingsPage.ABOUT, Icons.Filled.Info),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        // 1:1 STORM DS Header (minHeight 64.dp, bg color, 24.dp green icon, 16.sp bold title, 11.sp text2 subtitle, Return to game pill, Search on HOME, 1.dp divider)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.bg)
                .stormTopSystemBarPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .stormHorizontalSafePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = pageIcon,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = pageTitle,
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = pageSubtitle,
                        color = colors.text2,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (launchedInGame) {
                    Spacer(Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.greenDim)
                            .border(1.dp, colors.green, RoundedCornerShape(8.dp))
                            .clickable(onClick = onReturnToGame)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(R.string.settings_return_to_game),
                            color = colors.green,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
                if (currentPage == SettingsPage.HOME) {
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = { searchOpen = true },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.settings_search_hint),
                            tint = colors.text2,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        }

        // Scrollable vertical body (1:1 STORM DS standalone preference cards)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .stormHorizontalSafePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            when (currentPage) {
                SettingsPage.HOME -> {
                    val renderCategory: @Composable (
                        title: String,
                        items: List<Triple<ImageVector, String, Pair<String, () -> Unit>>>,
                    ) -> Unit = { catTitle, items ->
                        StormDsPreferenceCategory(catTitle)
                        if (isTabletTwoCol) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                items.chunked(2).forEach { pair ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        pair.forEach { (icon, title, subAndClick) ->
                                            Box(modifier = Modifier.weight(1f)) {
                                                StormDsPreferenceCard(
                                                    title = title,
                                                    summary = subAndClick.first,
                                                    icon = icon,
                                                    horizontalPadding = 0.dp,
                                                    onClick = subAndClick.second,
                                                )
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            items.forEach { (icon, title, subAndClick) ->
                                StormDsPreferenceCard(
                                    title = title,
                                    summary = subAndClick.first,
                                    icon = icon,
                                    onClick = subAndClick.second,
                                )
                            }
                        }
                    }

                    renderCategory(
                        stringResource(R.string.cat_emulation_hardware),
                        listOf(
                            Triple(Icons.Filled.Memory, stringResource(R.string.set_system_title), systemLiveSub to { currentPageName = SettingsPage.SYSTEM.name }),
                            Triple(Icons.Filled.Videocam, stringResource(R.string.set_video_title), videoLiveSub to { currentPageName = SettingsPage.VIDEO.name }),
                            Triple(Icons.Filled.GraphicEq, stringResource(R.string.set_audio_title), audioLiveSub to { currentPageName = SettingsPage.AUDIO.name }),
                            Triple(Icons.Filled.Gamepad, stringResource(R.string.set_controls_title), controlsLiveSub to { currentPageName = SettingsPage.CONTROLS.name }),
                        ),
                    )
                    renderCategory(
                        stringResource(R.string.cat_features_tools),
                        listOf(
                            Triple(Icons.Filled.Cable, stringResource(R.string.set_multiplayer_title), stringResource(R.string.set_multiplayer_summary) to { currentPageName = SettingsPage.MULTIPLAYER.name }),
                            Triple(Icons.Filled.EmojiEvents, stringResource(R.string.set_ra_title), raLiveSub to { currentPageName = SettingsPage.RETROACHIEVEMENTS.name }),
                        ),
                    )
                    renderCategory(
                        stringResource(R.string.cat_library_saves),
                        listOf(
                            Triple(Icons.Filled.Folder, stringResource(R.string.set_library_title), libraryLiveSub to { currentPageName = SettingsPage.LIBRARY.name }),
                            Triple(Icons.Filled.Save, stringResource(R.string.set_save_files), saveFilesLiveSub to { currentPageName = SettingsPage.SAVE_FILES.name }),
                        ),
                    )
                    renderCategory(
                        stringResource(R.string.cat_interface_info),
                        listOf(
                            Triple(Icons.Filled.Palette, stringResource(R.string.set_general_title), generalLiveSub to { currentPageName = SettingsPage.GENERAL.name }),
                            Triple(Icons.Filled.Info, stringResource(R.string.set_about_title), aboutLiveSub to { currentPageName = SettingsPage.ABOUT.name }),
                        ),
                    )
                }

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

                SettingsPage.AUDIO -> {
                    StormDsPreferenceCategory(stringResource(R.string.aud_cat_output))
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.aud_enable),
                        checked = !cfg.audioMuted,
                        onCheckedChange = { enabled -> GrafxPrefs.updateCoreConfig { it.copy(audioMuted = !enabled) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.aud_mute_ff),
                        checked = cfg.muteAudioOnFastForward,
                        onCheckedChange = { m -> GrafxPrefs.updateCoreConfig { it.copy(muteAudioOnFastForward = m) } },
                    )
                    StormDsSeekBarPreferenceCard(
                        title = stringResource(R.string.aud_master),
                        valueText = "${(cfg.masterVolume * 100).roundToInt()}%",
                        value = cfg.masterVolume * 100f,
                        valueRange = 0f..150f,
                        formatValue = { "${it.roundToInt()}%" },
                        onValueChangeFinished = { v ->
                            GrafxPrefs.updateCoreConfig { it.copy(masterVolume = (v / 100f).coerceIn(0f, 1.5f)) }
                        },
                    )
                    StormDsPreferenceCategory(stringResource(R.string.aud_cat_dsp))
                    StormDsPreferenceCard(
                        title = stringResource(R.string.aud_latency_title),
                        summary = stringResource(R.string.aud_latency_ms_fmt, cfg.audioLatencyMs),
                        onClick = { dlg.showAudioLatencyChoice = true },
                    )
                    val interpLabel = stringResource(
                        when (cfg.audioInterpMode) {
                            NativeCore.INTERP_NEAREST -> R.string.aud_interp_nearest
                            NativeCore.INTERP_HERMITE -> R.string.aud_interp_hermite
                            else -> R.string.aud_interp_linear
                        },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.aud_interp_title),
                        summary = interpLabel,
                        onClick = { dlg.showAudioInterpChoice = true },
                    )
                    val hpLabel = stringResource(
                        when (cfg.audioHighpassMode) {
                            NativeCore.HIGHPASS_ACCURATE -> R.string.aud_hp_accurate
                            NativeCore.HIGHPASS_STRONG -> R.string.aud_hp_dc
                            else -> R.string.off_label
                        },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.aud_highpass),
                        summary = hpLabel,
                        onClick = { dlg.showAudioHighpassChoice = true },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.aud_drc),
                        checked = cfg.dynamicRateControl,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(dynamicRateControl = c) } },
                    )
                }

                SettingsPage.CONTROLS -> {
                    StormDsPreferenceCategory(stringResource(R.string.ctrl_gamepad))
                    StormDsPreferenceCard(
                        title = stringResource(R.string.ctrl_gamepad),
                        summary = stringResource(R.string.ctrl_gamepad_sub),
                        onClick = { currentPageName = SettingsPage.GAMEPAD.name },
                    )

                    StormDsPreferenceCategory(stringResource(R.string.ctrl_cat_touch_skins))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        items(ConsoleSystem.entries) { sys ->
                            GridSelectChip(sys.label, sys == controlsTabSystem) {
                                controlsTabSystem = sys
                            }
                        }
                    }
                    val ov = GrafxPrefs.overlayStates[controlsTabSystem]?.value ?: GrafxPrefs.getOverlayProfile(controlsTabSystem)
                    val isBezelActive = ov.enable3dShell && com.stormgrafx.emulator.data.BezelRepository.isImageBezelKey(ov.skinId)
                    val shellLockedByStretchOr3d = cfg.aspectMode == 2 || cfg.depth3dMode != 0
                    val shellLockMsgRes = if (cfg.aspectMode == 2) R.string.video_interlock_locked_by_stretch else R.string.video_interlock_locked_by_depth3d
                    StormDsPreferenceCard(
                        title = stringResource(R.string.ctrl_screen_fmt, controlsTabSystem.label),
                        summary = if (ov.portraitScreen.useCustom || ov.landscapeScreen.useCustom) stringResource(R.string.screen_preset_custom) else stringResource(R.string.auto),
                        onClick = { onOpenLayoutEditor(controlsTabSystem) },
                    )
                    if (shellLockedByStretchOr3d) {
                        InterlockInlineHint(
                            message = stringResource(shellLockMsgRes),
                            isWarning = true,
                        )
                    } else if (isBezelActive) {
                        InterlockInlineHint(
                            message = stringResource(R.string.video_interlock_locked_by_bezel),
                            actionLabel = stringResource(R.string.video_interlock_disable_bezel),
                            isWarning = false,
                            onAction = { GrafxPrefs.set3dShellEnabled(controlsTabSystem, false) },
                        )
                    }
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.ctrl_enable_3d_shell),
                        summary = if (shellLockedByStretchOr3d) {
                            stringResource(shellLockMsgRes)
                        } else {
                            stringResource(R.string.ctrl_enable_3d_shell_sub)
                        },
                        checked = ov.enable3dShell && !shellLockedByStretchOr3d,
                        enabled = !shellLockedByStretchOr3d,
                        onCheckedChange = { checked ->
                            GrafxPrefs.set3dShellEnabled(controlsTabSystem, checked)
                        },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.ctrl_skin_fmt, controlsTabSystem.label),
                        summary = if (shellLockedByStretchOr3d) {
                            stringResource(shellLockMsgRes)
                        } else if (ov.enable3dShell) {
                            "${GrafxPrefs.getSkinDisplayLabel(context, controlsTabSystem)} (${GrafxPrefs.getSkinDimming(controlsTabSystem)}%)"
                        } else {
                            stringResource(R.string.skin_disabled_summary)
                        },
                        enabled = !shellLockedByStretchOr3d,
                        onClick = { skinDialogSystem = controlsTabSystem },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.ctrl_overlay_fmt, controlsTabSystem.label),
                        summary = ButtonThemeManager.resolve(ov.buttonStyle).localizedLabel(),
                        onClick = { overlayDialogSystem = controlsTabSystem },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.overlay_use_analog_stick),
                        summary = stringResource(R.string.overlay_use_analog_stick_sub),
                        checked = ov.useAnalogStick,
                        onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(controlsTabSystem) { it.copy(useAnalogStick = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.ctrl_touch_controls),
                        summary = stringResource(R.string.ctrl_touch_controls_sub),
                        checked = cfg.showTouchControls,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showTouchControls = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.ctrl_hide_touch_gamepad),
                        summary = stringResource(R.string.ctrl_hide_touch_gamepad_sub),
                        checked = cfg.hideTouchOnGamepad,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(hideTouchOnGamepad = c) } },
                    )
                    if (cfg.hideTouchOnGamepad) {
                        StormDsSwitchPreferenceCard(
                            title = stringResource(R.string.ctrl_keep_hotkeys_gamepad),
                            summary = stringResource(R.string.ctrl_keep_hotkeys_gamepad_sub),
                            checked = cfg.keepHotkeysOnGamepad,
                            onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(keepHotkeysOnGamepad = c) } },
                        )
                    }
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.ctrl_screen_view_lock),
                        summary = stringResource(R.string.ctrl_screen_view_lock_sub),
                        checked = cfg.screenViewLocked,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(screenViewLocked = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.set_touch_mouse_crosshair),
                        summary = stringResource(R.string.set_touch_mouse_crosshair_sub),
                        checked = cfg.showTouchMouseCrosshair,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showTouchMouseCrosshair = c) } },
                    )

                    StormDsPreferenceCategory(stringResource(R.string.ctrl_cat_right_stick))
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.right_stick_show),
                        summary = stringResource(R.string.right_stick_show_sub),
                        checked = ov.showRightStick,
                        onCheckedChange = { c -> GrafxPrefs.updateOverlayProfile(controlsTabSystem) { it.copy(showRightStick = c) } },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.right_stick_mode_title),
                        summary = stringResource(ov.rightStickMode.labelRes()),
                        onClick = { dlg.showRightStickModeChoice = true },
                    )
                    StormDsSeekBarPreferenceCard(
                        title = stringResource(R.string.right_stick_deadzone),
                        valueText = "${ov.rightStickDeadzonePercent}%",
                        value = ov.rightStickDeadzonePercent.toFloat(),
                        valueRange = 5f..50f,
                        formatValue = { "${it.roundToInt()}%" },
                        onValueChangeFinished = { v ->
                            GrafxPrefs.updateOverlayProfile(controlsTabSystem) {
                                it.copy(rightStickDeadzonePercent = v.roundToInt().coerceIn(5, 50))
                            }
                        },
                    )
                    StormDsSeekBarPreferenceCard(
                        title = stringResource(R.string.right_stick_sensitivity),
                        valueText = "%.1fx".format(ov.rightStickSensitivity),
                        value = ov.rightStickSensitivity,
                        valueRange = 0.5f..3.0f,
                        formatValue = { "%.1fx".format(it) },
                        onValueChangeFinished = { v ->
                            val rounded = (v * 10f).roundToInt().coerceIn(5, 30) / 10f
                            GrafxPrefs.updateOverlayProfile(controlsTabSystem) {
                                it.copy(rightStickSensitivity = rounded)
                            }
                        },
                    )
                }

                SettingsPage.GAMEPAD -> {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        PhysicalInputSetupContent(
                            awaitingAction = awaitingAction,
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

                SettingsPage.LIBRARY -> {
                    val romFolders = GrafxPrefs.romFoldersState.value
                    StormDsPreferenceCategory(stringResource(R.string.rom_folders_section))
                    if (romFolders.isEmpty()) {
                        StormDsPreferenceCard(
                            title = stringResource(R.string.rom_folders_section),
                            summary = stringResource(R.string.rom_folders_empty),
                        )
                    } else {
                        val internalStorageLabel = stringResource(R.string.set_storage_internal)
                        val sdStorageLabel = stringResource(R.string.set_storage_sd)
                        romFolders.forEach { uriStr ->
                            val (folderTitle, folderSubtitle) = remember(uriStr, internalStorageLabel, sdStorageLabel) {
                                formatSafFolderLabel(uriStr, internalStorageLabel, sdStorageLabel)
                            }
                            StormDsPreferenceCard(
                                title = folderTitle,
                                summary = folderSubtitle,
                                trailing = {
                                    IconButton(
                                        onClick = {
                                            runCatching {
                                                context.contentResolver.releasePersistableUriPermission(
                                                    Uri.parse(uriStr),
                                                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                                                )
                                            }
                                            GrafxPrefs.removeRomFolder(uriStr)
                                        },
                                    ) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = stringResource(R.string.remove_rom_folder),
                                            tint = colors.red,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                },
                            )
                        }
                    }
                    StormDsPreferenceCard(
                        title = stringResource(R.string.add_rom_folder),
                        summary = stringResource(R.string.rom_folders_count_fmt, romFolders.size),
                        onClick = { onAddRomFolder() },
                    )

                    StormDsPreferenceCategory(stringResource(R.string.sec_covers))
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.toggle_libretro_covers),
                        summary = stringResource(R.string.toggle_libretro_covers_sub),
                        checked = cfg.showLibretroCovers,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showLibretroCovers = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.toggle_ra_covers),
                        summary = stringResource(R.string.toggle_ra_covers_sub),
                        checked = cfg.showRaCovers,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showRaCovers = c) } },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.clear_cover_cache),
                        summary = "BoxArt + RetroAchievements",
                        onClick = {
                            val removed = BoxArtRepository.clearAllCachedCovers(context)
                            GrafxPrefs.coverCacheGenState.value++
                            Toast.makeText(context, context.getString(R.string.toast_covers_cleared, removed), Toast.LENGTH_SHORT).show()
                        },
                    )

                    StormDsPreferenceCategory(stringResource(R.string.sec_badges))
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.toggle_platform_badge),
                        checked = cfg.showPlatformBadge,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showPlatformBadge = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.toggle_region_badge),
                        checked = cfg.showRegionBadge,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showRegionBadge = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.toggle_hw_badges),
                        checked = cfg.showHardwareBadges,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showHardwareBadges = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.toggle_ra_badge),
                        checked = cfg.showRaBadge,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showRaBadge = c) } },
                    )

                    StormDsPreferenceCategory(stringResource(R.string.display_name_mode))
                    StormDsPreferenceCard(
                        title = stringResource(R.string.display_name_mode),
                        summary = stringResource(if (cfg.romDisplayNameMode == 1) R.string.display_name_header else R.string.display_name_file),
                        onClick = { dlg.showDisplayNameChoice = true },
                    )
                }

                SettingsPage.GENERAL -> {
                    val fpsPositionResList = listOf(
                        R.string.fps_pos_top_left,
                        R.string.fps_pos_top_right,
                        R.string.fps_pos_bottom_left,
                        R.string.fps_pos_bottom_right,
                    )
                    val currentOrientation = AppOrientation.fromPrefValue(cfg.appOrientation)
                    val orientationLabel = stringResource(
                        when (currentOrientation) {
                            AppOrientation.PORTRAIT -> R.string.app_orientation_portrait
                            AppOrientation.LANDSCAPE -> R.string.app_orientation_landscape
                            AppOrientation.AUTO -> R.string.app_orientation_auto
                        },
                    )

                    val activeAccent = ACCENT_PRESETS.firstOrNull { it.key == AppThemeManager.accentColorState.value }
                        ?: ACCENT_PRESETS.first()
                    StormDsPreferenceCategory(stringResource(R.string.gen_cat_appearance))
                    StormDsPreferenceCard(
                        title = stringResource(R.string.themes_title),
                        summary = themeOptionLabel(AppThemeManager.themeState.value),
                        onClick = { dlg.showThemeChoice = true },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.accents_title),
                        summary = activeAccent.localizedLabel(),
                        onClick = { dlg.showAccentChoice = true },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.card_style_title),
                        summary = cardStyleLabel,
                        onClick = { dlg.showCardStyleChoice = true },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.app_orientation_title),
                        summary = orientationLabel,
                        onClick = { dlg.showOrientationChoice = true },
                    )

                    StormDsPreferenceCategory(stringResource(R.string.gen_cat_speed))
                    StormDsPreferenceCard(
                        title = stringResource(R.string.gen_fast_forward_speed),
                        summary = "${cfg.fastForwardMultiplier.roundToInt()}x",
                        onClick = { dlg.showFastForwardSpeedChoice = true },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.ctrl_fast_forward_section),
                        summary = stringResource(if (cfg.fastForwardMode.equals("toggle", ignoreCase = true)) R.string.ctrl_ff_mode_toggle else R.string.ctrl_ff_mode_hold),
                        checked = cfg.fastForwardMode.equals("toggle", ignoreCase = true),
                        onCheckedChange = { toggle -> GrafxPrefs.updateCoreConfig { it.copy(fastForwardMode = if (toggle) "toggle" else "hold") } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.sys_rewind),
                        checked = cfg.rewindEnabled,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(rewindEnabled = c) } },
                    )
                    if (cfg.rewindEnabled) {
                        StormDsPreferenceCard(
                            title = stringResource(R.string.gen_rewind_buffer),
                            summary = "${cfg.rewindBufferMb} MB",
                            onClick = { dlg.showRewindBufferChoice = true },
                        )
                    }

                    StormDsPreferenceCategory(stringResource(R.string.gen_cat_pause))
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.pause_extended_menu),
                        summary = stringResource(R.string.general_extended_pause_sub),
                        checked = cfg.extendedPauseMenu,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(extendedPauseMenu = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.fps_counter_title),
                        summary = stringResource(R.string.fps_counter_sub),
                        checked = cfg.showFpsCounter,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(showFpsCounter = c) } },
                    )
                    if (cfg.showFpsCounter) {
                        StormDsPreferenceCard(
                            title = stringResource(R.string.fps_position_title),
                            summary = stringResource(fpsPositionResList[cfg.fpsCounterPosition.coerceIn(0, 3)]),
                            onClick = { dlg.showFpsPositionChoice = true },
                        )
                    }

                    StormDsPreferenceCategory(stringResource(R.string.gen_cat_backup))
                    StormDsPreferenceCard(
                        title = stringResource(R.string.export_backup),
                        summary = stringResource(R.string.export_backup_sub),
                        onClick = { onExportBackup() },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.reset_all_settings),
                        summary = stringResource(R.string.reset_all_settings_sub),
                        iconTint = colors.red,
                        onClick = { dlg.showResetAllConfirm = true },
                    )
                }

                SettingsPage.ABOUT -> {
                    val cleanCoreVer = runCatching { NativeCore.nativeVersion() }
                        .getOrDefault(cleanAppVer)
                        .trim()
                        .removePrefix("v")
                        .removePrefix("V")

                    // 1. ABOUT section (matching pref_about.xml)
                    StormDsPreferenceCategory(stringResource(R.string.set_about_title))
                    StormDsPreferenceCard(
                        title = "STORM GRAFX",
                        summary = stringResource(R.string.about_app_desc),
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.about_version_title),
                        summary = "$cleanAppVer (${BuildConfig.VERSION_CODE}) | STORM CORE $cleanCoreVer",
                    )
                    val diagVkVer = if (vkSupported) gfxTelemetry.vulkanDeviceApi.ifBlank { gfxTelemetry.vulkanInstanceApi }.ifBlank { "1.0" } else "N/A"
                    StormDsPreferenceCard(
                        title = stringResource(R.string.about_device_info_title),
                        summary = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) | ${GrafxPrefs.detectedPrimaryAbi} | ${GrafxPrefs.detectedTotalRamMb} MB | OpenGL ES ${gfxTelemetry.glesVersion} (min. 3.0) | Vulkan $diagVkVer (min. 1.1)",
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.about_copy_diagnostics),
                        summary = stringResource(R.string.about_copy_diagnostics_sub),
                        onClick = {
                            val diag = buildString {
                                appendLine("App: STORM GRAFX $cleanAppVer (${BuildConfig.VERSION_CODE})")
                                appendLine("Core: STORM CORE $cleanCoreVer + STORM COMPILER")
                                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
                                appendLine("ABI: ${GrafxPrefs.detectedPrimaryAbi}, RAM: ${GrafxPrefs.detectedTotalRamMb} MB")
                                appendLine("GPU: ${vkGpuName.ifBlank { "Unknown" }}")
                                appendLine("OpenGL ES: ${gfxTelemetry.glesVersion} (min. 3.0)")
                                appendLine("Vulkan: $diagVkVer (min. 1.1)")
                                appendLine("Renderer: ${if (cfg.graphicsBackend == 1 && vkSupported) "Vulkan" else "OpenGL"}, Librashader: $librashaderReady")
                            }.trim()
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("STORM GRAFX DIAGNOSTICS", diag))
                            Toast.makeText(context, context.getString(R.string.about_diagnostics_copied), Toast.LENGTH_SHORT).show()
                        },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.about_github_title),
                        summary = "github.com/ReiKatari/STORM_GRAFX",
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ReiKatari/STORM_GRAFX")))
                            }
                        },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.about_sgw_title),
                        summary = stringResource(R.string.about_sgw_sub),
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://stormgamesworld.ru")))
                            }
                        },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.about_privacy_policy),
                        summary = stringResource(R.string.about_privacy_policy_sub),
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://github.com/ReiKatari/STORM_GRAFX/blob/main/PRIVACY_POLICY.md"),
                                    ),
                                )
                            }
                        },
                    )

                    // 2. UPDATES section (matching pref_about.xml category_updates)
                    StormDsPreferenceCategory(stringResource(R.string.pref_cat_updates))
                    val updateSourceLabel = when (UpdateDownloadSource.fromPreference(cfg.updateSourcePref)) {
                        UpdateDownloadSource.STORM_GAMES_WORLD -> "STORM GAMES WORLD"
                        UpdateDownloadSource.GITHUB -> "GitHub"
                        UpdateDownloadSource.ASK -> stringResource(R.string.update_source_ask)
                    }
                    StormDsPreferenceCard(
                        title = stringResource(R.string.check_updates),
                        summary = updateStatus ?: stringResource(R.string.check_updates_summary),
                        icon = Icons.Filled.Refresh,
                        onClick = { runManualUpdateCheck() },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.auto_check_updates),
                        summary = stringResource(R.string.auto_check_updates_summary),
                        checked = cfg.autoCheckUpdates,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(autoCheckUpdates = c) } },
                    )
                    if (cfg.autoCheckUpdates) {
                        StormDsPreferenceCard(
                            title = stringResource(R.string.update_channel_title),
                            summary = stringResource(if (cfg.updateChannel == "beta") R.string.update_channel_beta else R.string.update_channel_stable),
                            onClick = { dlg.showUpdateChannelChoice = true },
                        )
                    }
                    StormDsPreferenceCard(
                        title = stringResource(R.string.update_source_default),
                        summary = updateSourceLabel,
                        onClick = { dlg.showUpdateSourceChoice = true },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.auto_check_game_updates),
                        summary = stringResource(R.string.auto_check_game_updates_sub),
                        checked = cfg.autoCheckGameUpdates,
                        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(autoCheckGameUpdates = c) } },
                    )

                    // 3. CREDITS section (matching pref_about.xml credits category)
                    StormDsPreferenceCategory(stringResource(R.string.about_cat_credits))
                    val creditsList = listOf(
                        "STORM CORE Console Modules" to "GPL-3.0/GPL-2.0 - Ignacio Sanchez & NEC console emulation architecture",
                        "STORM CORE Computer Modules" to "GPL-2.0/BSD/MIT - eighttails, Yumitaro, Showzoh Fukunaga, Yui & AZO234 NEC computer architecture",
                        "rcheevos" to "MIT - RetroAchievements runtime & memory evaluation",
                        "AMD FidelityFX FSR" to "MIT - FidelityFX Super Resolution spatial/temporal upscaling",
                        "Oboe" to "Apache-2.0 - Low-latency Android C++ audio engine",
                        "librashader" to "MPL-2.0/GPL-3.0 - RetroArch .slangp shader runtime",
                        "Coil" to "Apache-2.0 - Asynchronous box art image loading",
                        "Jetpack Compose" to "Apache-2.0 - Declarative Material UI toolkit",
                    )
                    creditsList.forEach { (libName, desc) ->
                        StormDsPreferenceCard(
                            title = libName,
                            summary = desc,
                        )
                    }
                    StormDsPreferenceCard(
                        title = stringResource(R.string.about_third_party_licenses),
                        summary = stringResource(R.string.about_third_party_licenses_sub),
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://github.com/ReiKatari/STORM_GRAFX/blob/main/THIRD_PARTY_LICENSES.md"),
                                    ),
                                )
                            }
                        },
                    )
                }
            }
        }

        // STORM DS Identical Bottom-Centered Circular Back Button Footer (NO divider above it)
        StormBottomBackBar(
            onBack = handleBack,
            backgroundColor = colors.bg,
            showDivider = false,
            applyNavigationBarPadding = true,
        )
    }

    if (searchOpen) {
        SettingsSearchModalDialog(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            entries = searchIndex,
            onSelectEntry = { entry ->
                currentPageName = entry.page.name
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
        ConsoleSkinPickerDialog(initialSystem = sys, onDismiss = { skinDialogSystem = null })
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
private fun SettingsSystemPageContent(
    cfg: GrafxCoreConfig,
    biosDirPath: String,
    biosSystemsInfo: List<SystemBiosInfo>,
    onImportBios: () -> Unit,
    dlg: SettingsDialogFlags,
) {
    val colors = watermelon
    val langDisplayOptions = listOf(
        Triple("system", "\uD83C\uDF10", stringResource(R.string.language_system)),
        Triple("en", "\uD83C\uDDFA\uD83C\uDDF8", "English"),
        Triple("ru", "\uD83C\uDDF7\uD83C\uDDFA", "Русский"),
        Triple("de", "\uD83C\uDDE9\uD83C\uDDEA", "Deutsch"),
        Triple("fr", "\uD83C\uDDEB\uD83C\uDDF7", "Français"),
        Triple("es", "\uD83C\uDDEA\uD83C\uDDF8", "Español"),
        Triple("it", "\uD83C\uDDEE\uD83C\uDDF9", "Italiano"),
        Triple("pt-BR", "\uD83C\uDDE7\uD83C\uDDF7", "Português (BR)"),
        Triple("ja", "\uD83C\uDDEF\uD83C\uDDF5", "日本語"),
        Triple("zh-Hans", "\uD83C\uDDE8\uD83C\uDDF3", "简体中文"),
        Triple("ko", "\uD83C\uDDF0\uD83C\uDDF7", "한국어"),
        Triple("hi", "\uD83C\uDDEE\uD83C\uDDF3", "हिन्दी"),
        Triple("id", "\uD83C\uDDEE\uD83C\uDDE9", "Bahasa Indonesia"),
    )
    val activeLangTriple = langDisplayOptions.firstOrNull { it.first == cfg.appLanguage }
        ?: langDisplayOptions.first()

    StormDsPreferenceCategory(stringResource(R.string.sys_cat_system_lang))
    StormDsPreferenceCard(
        title = stringResource(R.string.language_title),
        summary = "${activeLangTriple.second} ${activeLangTriple.third}",
        onClick = { dlg.showLanguageChoice = true },
    )

    StormDsPreferenceCategory(stringResource(R.string.sys_cat_core_compiler))
    val recLabel = if (GrafxPrefs.isLowEndDevice) stringResource(R.string.opt_lite) else stringResource(R.string.opt_balanced)
    StormDsPreferenceCard(
        title = "STORM CORE",
        summary = "${stringResource(R.string.storm_core_desc)}\n${stringResource(R.string.opt_device_info_fmt, GrafxPrefs.detectedPrimaryAbi, GrafxPrefs.detectedTotalRamMb, recLabel)}",
    )
    val activeOpt = GrafxPrefs.getEffectiveOptimizationProfile()
    val optPair = when (activeOpt) {
        NativeCore.OPT_LITE -> R.string.opt_lite to R.string.opt_lite_desc
        NativeCore.OPT_PERFORMANCE -> R.string.opt_performance to R.string.opt_performance_desc
        NativeCore.OPT_HIGH_ACCURACY -> R.string.opt_accuracy to R.string.opt_accuracy_desc
        else -> R.string.opt_balanced to R.string.opt_balanced_desc
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.opt_profile_title),
        summary = "${stringResource(optPair.first)}\n${stringResource(optPair.second)}",
        onClick = { dlg.showOptimizationProfileChoice = true },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.sys_storm_compiler_enable),
        summary = stringResource(R.string.compiler_toggle_sub),
        checked = cfg.enableStormCompiler,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(enableStormCompiler = c) } },
    )
    val compilerModes = listOf(
        Triple(NativeCore.COMPILER_AUTO, R.string.compiler_profile_auto, R.string.compiler_profile_auto_desc),
        Triple(NativeCore.COMPILER_COMPATIBILITY, R.string.compiler_profile_compatibility, R.string.compiler_profile_compatibility_desc),
        Triple(NativeCore.COMPILER_BALANCED, R.string.compiler_profile_balanced, R.string.compiler_profile_balanced_desc),
        Triple(NativeCore.COMPILER_PERFORMANCE, R.string.compiler_profile_performance, R.string.compiler_profile_performance_desc),
        Triple(NativeCore.COMPILER_ULTRA, R.string.compiler_profile_ultra, R.string.compiler_profile_ultra_desc),
    )
    val activeCompMode = compilerModes.firstOrNull { it.first == cfg.stormCompilerMode }
        ?: compilerModes.first()
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_storm_compiler_mode),
        summary = "${stringResource(activeCompMode.second)}\n${stringResource(activeCompMode.third)}",
        enabled = cfg.enableStormCompiler,
        onClick = { dlg.showCompilerModeChoice = true },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_storm_compiler_cache),
        summary = "${cfg.stormCompilerCacheMb} MB",
        enabled = cfg.enableStormCompiler,
        onClick = { dlg.showCompilerCacheChoice = true },
    )
    val raHardcoreLocked = RetroAchievementsClient.isLoggedIn() && RetroAchievementsClient.isHardcore()
    if (raHardcoreLocked) {
        StormDsPreferenceCard(
            title = stringResource(R.string.sys_overclock),
            summary = "${stringResource(R.string.set_overclock_hardcore)} - ${stringResource(R.string.ra_hardcore_blocked_overclock)}",
            enabled = false,
        )
    } else {
        StormDsSeekBarPreferenceCard(
            title = stringResource(R.string.sys_overclock),
            valueText = "${cfg.cpuOverclockPct}%",
            value = cfg.cpuOverclockPct.toFloat(),
            valueRange = 50f..400f,
            steps = 13,
            formatValue = { v -> "${((v / 25f).roundToInt() * 25).coerceIn(50, 400)}%" },
            onValueChangeFinished = { v ->
                val snapped = ((v / 25f).roundToInt() * 25).coerceIn(50, 400)
                GrafxPrefs.updateCoreConfig { it.copy(cpuOverclockPct = snapped) }
            },
        )
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_frame_skip),
        summary = if (cfg.frameSkip == 0) stringResource(R.string.off_label) else "${cfg.frameSkip}",
        onClick = { dlg.showFrameSkipChoice = true },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_run_ahead),
        summary = if (cfg.runAheadFrames == 0) stringResource(R.string.off_label) else stringResource(R.string.unit_frames_short, cfg.runAheadFrames),
        onClick = { dlg.showRunAheadChoice = true },
    )

    StormDsPreferenceCategory(stringResource(R.string.sys_cat_nec_hardware))
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.sys_six_button_pad),
        checked = cfg.sixButtonPad,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(sixButtonPad = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.sys_arcade_card),
        checked = cfg.arcadeCardEnabled,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(arcadeCardEnabled = c) } },
    )
    val pc88ModelNames = listOf("N88 V2 (8 MHz)", "N88 V1H", "N88 V1S", "N (PC-8001)")
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_pc88_model),
        summary = pc88ModelNames.getOrElse(cfg.pc88Model) { pc88ModelNames.first() },
        onClick = { dlg.showPc88ModelChoice = true },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_pc98_cpu_clock),
        summary = "${cfg.pc98CpuClockMhz} MHz",
        onClick = { dlg.showPc98ClockChoice = true },
    )

    StormDsPreferenceCategory(stringResource(R.string.bios_manager_title))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(13.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.bios_manager_dir_label),
                    color = colors.text2,
                    fontFamily = WatermelonMono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = biosDirPath,
                    color = colors.text,
                    fontFamily = WatermelonMono,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green, RoundedCornerShape(9.dp))
                    .clickable(onClick = onImportBios)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Icon(Icons.Filled.UploadFile, contentDescription = null, tint = colors.green, modifier = Modifier.size(15.dp))
                Text(
                    text = stringResource(R.string.bios_import_action),
                    color = colors.green,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        val biosRows = remember(biosSystemsInfo) {
            biosSystemsInfo.filter { it.system.biosPolicy != BiosPolicy.NOT_REQUIRED }
        }
        biosRows.forEach { info ->
            BiosSystemStatusRow(info = info, onImportClick = onImportBios)
        }
    }
}

@Composable
private fun SettingsVideoPageContent(
    cfg: GrafxCoreConfig,
    vkSupported: Boolean,
    gfxTelemetry: GraphicsTelemetry,
    nativeVkTelemetry: NativeVulkanTelemetryParsed,
    gpuProfile: GpuDeviceProfile,
    vkGpuName: String,
    librashaderReady: Boolean,
    shaderTabSystem: ConsoleSystem,
    onShaderTabChange: (ConsoleSystem) -> Unit,
    shaderPresets: List<RetroArchShaderPreset>,
    onImportShader: (ConsoleSystem) -> Unit,
    displayRefreshHz: Float,
    dlg: SettingsDialogFlags,
) {
    val colors = watermelon
    val shaderTabClickSet = onShaderTabChange
    val rendererOptions = listOf(
        StormChoiceOption(title = "OpenGL", enabled = true),
        StormChoiceOption(title = "Vulkan", enabled = vkSupported),
    )
    val effRendererIdx = if (cfg.graphicsBackend == 1 && vkSupported) 1 else 0
    val activeRendererSummary = rendererOptions[effRendererIdx].title

    StormDsPreferenceCategory(stringResource(R.string.vid_renderer_section))
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_renderer_title),
        summary = activeRendererSummary,
        onClick = { dlg.showRendererChoice = true },
    )

    val vkVer = gfxTelemetry.vulkanDeviceApi.ifBlank { gfxTelemetry.vulkanInstanceApi }.ifBlank { "1.0" }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(13.dp))
            .padding(horizontal = 15.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.vid_gpu_info_title),
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
        )
        if (vkGpuName.isNotBlank()) {
            Text(
                text = vkGpuName,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = stringResource(R.string.vid_min_gles_fmt, gfxTelemetry.glesVersion),
            color = colors.green,
            fontFamily = WatermelonMono,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (nativeVkTelemetry.vendorIdHex.isNotBlank() && nativeVkTelemetry.deviceIdHex.isNotBlank()) {
            Text(
                text = "Vendor ${nativeVkTelemetry.vendorIdHex} / Device ${nativeVkTelemetry.deviceIdHex}",
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 10.5.sp,
            )
        }
        Text(
            text = if (vkSupported) {
                stringResource(R.string.vid_min_vk_fmt, vkVer)
            } else {
                stringResource(R.string.vid_vk_not_supported)
            },
            color = if (vkSupported) Color(0xFF22C55E) else colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (nativeVkTelemetry.maxSampledImages > 0 || nativeVkTelemetry.maxStorageImages > 0) {
            Text(
                text = stringResource(
                    R.string.vid_vk_limits_fmt,
                    nativeVkTelemetry.maxSampledImages,
                    nativeVkTelemetry.maxStorageImages,
                ),
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 10.5.sp,
            )
        }
        val isMali = nativeVkTelemetry.isMali || gpuProfile.vendorFamily == GpuVendorFamily.ARM_MALI
        if (isMali) {
            Text(
                text = "ARM Mali: ${gpuProfile.maliArchFamily.localizedName()}",
                color = Color(0xFFF59E0B),
                fontFamily = WatermelonMono,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }

    val isMaliDev = nativeVkTelemetry.isMali || gpuProfile.vendorFamily == GpuVendorFamily.ARM_MALI
    if (isMaliDev) {
        val maliWarnMsg = when {
            nativeVkTelemetry.isMalisx2OrPanvk -> stringResource(R.string.vid_mali_panvk_active_warn)
            nativeVkTelemetry.isMaliG52G57 -> stringResource(R.string.vid_mali_g52_warn)
            !gpuProfile.isMalisx2Supported -> stringResource(R.string.vid_mali_unsupported_panvk_warn)
            else -> stringResource(R.string.vk_mgr_advice_mali)
        }
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            MaliWarningBanner(message = maliWarnMsg)
        }
        StormDsSwitchPreferenceCard(
            title = stringResource(R.string.vid_mali_compat_auto),
            checked = cfg.maliCompatProfileAuto,
            onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(maliCompatProfileAuto = c) } },
        )
    }

    StormDsPreferenceCard(
        title = stringResource(R.string.vid_scale),
        summary = stringResource(R.string.vid_scale_native_fmt, cfg.resolutionScale),
        onClick = { dlg.showResolutionScaleChoice = true },
    )

    if (vkSupported || cfg.graphicsBackend == 1) {
        StormDsPreferenceCategory(stringResource(R.string.vid_vulkan_driver_cat))
        val installedDrivers = GrafxPrefs.installedVulkanDriversState.value
        val activeDriverObj = cfg.customVulkanDriverPath.takeIf { it.isNotBlank() }?.let { path ->
            installedDrivers.firstOrNull { it.soPath == path }
        }
        val activeDriverSub = if (cfg.customVulkanDriverPath.isBlank()) {
            stringResource(R.string.vid_driver_active_system)
        } else {
            val name = activeDriverObj?.displayName ?: java.io.File(cfg.customVulkanDriverPath).name
            stringResource(R.string.vid_driver_active_custom_fmt, name)
        }
        StormDsPreferenceCard(
            title = stringResource(R.string.vk_mgr_title),
            summary = activeDriverSub,
            onClick = { dlg.showVulkanDriverSheet = true },
            trailing = if (cfg.customVulkanDriverPath.isNotBlank()) {
                {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.red.copy(alpha = 0.2f))
                            .clickable { VulkanDriverManager.setSystemDriver() }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(stringResource(R.string.reset), color = colors.red, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                null
            },
        )
    }

    val upscalers = listOf(
        NativeCore.UPSCALE_NONE to stringResource(R.string.upscaler_nearest),
        NativeCore.UPSCALE_EPX_2X to stringResource(R.string.upscaler_scale2x),
        NativeCore.UPSCALE_SCALE3X to stringResource(R.string.upscaler_scale3x),
        NativeCore.UPSCALE_XBRZ_2X to stringResource(R.string.upscaler_xbrz_2x),
        NativeCore.UPSCALE_XBRZ_3X to stringResource(R.string.upscaler_xbrz_3x),
        NativeCore.UPSCALE_XBRZ_4X to stringResource(R.string.upscaler_xbrz_4x),
    )
    val activeUpscalerLabel = upscalers.firstOrNull { it.first == cfg.upscaleMode }?.second
        ?: upscalers.first().second
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_upscaler),
        summary = activeUpscalerLabel,
        onClick = { dlg.showUpscalerChoice = true },
    )

    val aspectLabel = stringResource(
        when (cfg.aspectMode) {
            1 -> R.string.vid_aspect_int
            2 -> R.string.vid_aspect_full
            else -> R.string.vid_aspect_orig
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_aspect),
        summary = aspectLabel,
        onClick = { dlg.showAspectModeChoice = true },
    )

    // AMD FSR 1/3, RCAS Sharpness & Frame Generation
    val activeTabSlangp = GrafxPrefs.getOverlayProfile(shaderTabSystem).retroArchShaderPath
    val anySlangpPath = activeTabSlangp.ifBlank {
        ConsoleSystem.entries
            .map { GrafxPrefs.getOverlayProfile(it).retroArchShaderPath }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
    }
    val clearAllSlangp: () -> Unit = {
        ConsoleSystem.entries.forEach { sys ->
            GrafxPrefs.updateOverlayProfile(sys) { it.copy(retroArchShaderPath = "") }
        }
        runCatching { NativeCore.nativeSetRetroArchShader("") }
    }
    val interlock = computeVideoInterlockState(
        cfg = cfg,
        activeSlangpPath = anySlangpPath,
        effectiveFilter = cfg.videoFilter,
        isVulkan = cfg.graphicsBackend == 1,
        displayRefreshHz = displayRefreshHz,
        fsrQualityMode = cfg.fsrQualityMode,
        fsrSharpness = cfg.fsrSharpness,
    )

    StormDsPreferenceCategory(stringResource(R.string.vid_fsr_section))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        VideoInterlockBanner(
            state = interlock,
            onClearSlangp = clearAllSlangp,
            onSwitchToBalanced = { applyBalancedProfile() },
        )
        if (interlock.builtinFiltersLocked) {
            InterlockInlineHint(
                message = stringResource(R.string.video_interlock_locked_by_slangp),
                actionLabel = stringResource(R.string.video_interlock_clear_slangp),
                isWarning = true,
                onAction = clearAllSlangp,
            )
        }
    }

        val builtinFilters = listOf(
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
    val activeFilterRes = builtinFilters.firstOrNull { it.first == cfg.videoFilter }?.second
        ?: builtinFilters.first().second
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_builtin_filter),
        summary = stringResource(activeFilterRes),
        enabled = !interlock.builtinFiltersLocked,
        onClick = { dlg.showVideoFilterChoice = true },
    )

    val fsrQualities = listOf(
        Triple(NativeCore.FSR_QUALITY_NATIVE, R.string.vid_fsr_q_native, R.string.vid_fsr_q_native_desc),
        Triple(NativeCore.FSR_QUALITY_SUPER_QUALITY, R.string.vid_fsr_q_super, R.string.vid_fsr_q_super_desc),
        Triple(NativeCore.FSR_QUALITY_QUALITY, R.string.vid_fsr_q_quality, R.string.vid_fsr_q_quality_desc),
        Triple(NativeCore.FSR_QUALITY_BALANCED, R.string.vid_fsr_q_balanced, R.string.vid_fsr_q_balanced_desc),
        Triple(NativeCore.FSR_QUALITY_PERFORMANCE, R.string.vid_fsr_q_performance, R.string.vid_fsr_q_performance_desc),
        Triple(NativeCore.FSR_QUALITY_ULTRA_PERFORMANCE, R.string.vid_fsr_q_ultra_perf, R.string.vid_fsr_q_ultra_perf_desc),
    )
    val activeFsrTriple = fsrQualities.getOrElse(cfg.fsrQualityMode.coerceIn(0, 5)) { fsrQualities.first() }
    val activeFsrQualityLabel = "${stringResource(activeFsrTriple.second)}\n${stringResource(activeFsrTriple.third)}"
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_fsr_quality),
        summary = if (interlock.fsrParamsLocked && !interlock.isFsrFilter) {
            "${stringResource(activeFsrTriple.second)} (${stringResource(R.string.fsr_interlock_requires_fsr)})"
        } else {
            activeFsrQualityLabel
        },
        enabled = !interlock.fsrParamsLocked,
        onClick = { dlg.showFsrQualityChoice = true },
    )

    StormDsSeekBarPreferenceCard(
        title = stringResource(R.string.vid_fsr_sharpness),
        valueText = "${cfg.fsrSharpness.coerceIn(0, 100)}%",
        value = cfg.fsrSharpness.toFloat(),
        valueRange = 0f..100f,
        formatValue = { "${it.roundToInt().coerceIn(0, 100)}%" },
        enabled = !interlock.fsrParamsLocked,
        onValueChangeFinished = { v ->
            GrafxPrefs.updateCoreConfig { it.copy(fsrSharpness = v.roundToInt().coerceIn(0, 100)) }
        },
    )

    val frameGenEnabled = !interlock.frameGenLocked
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.vid_frame_gen_title),
        summary = stringResource(
            if (interlock.frameGenLocked) R.string.video_interlock_frame_gen_locked_max_perf
            else R.string.vid_frame_gen_sub,
        ),
        checked = cfg.frameGenerationEnabled && frameGenEnabled,
        enabled = frameGenEnabled,
        onCheckedChange = { c -> GrafxPrefs.updateCoreConfig { it.copy(frameGenerationEnabled = c) } },
    )
    if (interlock.showVulkanLowHzWarning) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            InterlockInlineHint(
                message = stringResource(R.string.video_interlock_frame_gen_vulkan_hz_warn),
                isWarning = true,
            )
        }
    }

    // 3D Depth, Effects and Color
    val depthModeResList = listOf(
        R.string.vid_depth3d_mode_off,
        R.string.vid_depth3d_mode_gyro,
        R.string.vid_depth3d_mode_anaglyph,
        R.string.vid_depth3d_mode_sbs,
    )
    StormDsPreferenceCategory(stringResource(R.string.vid_depth3d_section))
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_depth3d_mode_title),
        summary = stringResource(depthModeResList[cfg.depth3dMode.coerceIn(0, 3)]),
        onClick = { dlg.showDepth3dModeChoice = true },
    )
    if (cfg.depth3dMode != 0) {
        StormDsPreferenceCard(
            title = stringResource(R.string.vid_depth3d_strength_title),
            summary = "${cfg.depth3dStrength}%",
            onClick = { dlg.showDepth3dStrengthChoice = true },
        )
    }

    val ccOptions = listOf(
        NativeCore.CC_NONE to R.string.vid_cc_none,
        NativeCore.CC_NATIVE_CRT to R.string.vid_cc_native_crt,
        NativeCore.CC_TURBO_EXPRESS_LCD to R.string.vid_cc_te_lcd,
        NativeCore.CC_PC98_AMBER to R.string.vid_cc_pc98_amber,
        NativeCore.CC_PC98_GREEN to R.string.vid_cc_pc98_green,
    )
    val activeCcLabel = stringResource(
        ccOptions.firstOrNull { it.first == cfg.colorCorrectionMode }?.second ?: R.string.vid_cc_native_crt
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_color_correction),
        summary = activeCcLabel,
        onClick = { dlg.showColorCorrectionChoice = true },
    )
    StormDsSeekBarPreferenceCard(
        title = stringResource(R.string.vid_lcd_ghosting),
        valueText = if (cfg.lcdGhosting == 0) stringResource(R.string.off_label) else "${cfg.lcdGhosting}%",
        value = cfg.lcdGhosting.toFloat(),
        valueRange = 0f..50f,
        steps = 9,
        formatValue = { v ->
            val snapped = ((v / 5f).roundToInt() * 5).coerceIn(0, 50)
            if (snapped == 0) "0%" else "$snapped%"
        },
        onValueChangeFinished = { v ->
            val snapped = ((v / 5f).roundToInt() * 5).coerceIn(0, 50)
            GrafxPrefs.updateCoreConfig { it.copy(lcdGhosting = snapped) }
        },
    )

    // RetroArch Shaders
    StormDsPreferenceCategory(stringResource(R.string.vid_shaders))
    StormDsPreferenceCard(
        title = stringResource(R.string.shader_chain_editor_title),
        summary = stringResource(R.string.shader_chain_editor_sub),
        icon = Icons.Filled.Tune,
        onClick = { dlg.showShaderChainEditor = true },
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(13.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(if (librashaderReady) R.string.set_librashader_active else R.string.set_librashader_fallback),
                color = if (librashaderReady) Color(0xFF22C55E) else colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green, RoundedCornerShape(8.dp))
                    .clickable { onImportShader(shaderTabSystem) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(stringResource(R.string.vid_import_shader), color = colors.green, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(ConsoleSystem.entries) { sys ->
                GridSelectChip(sys.label, sys == shaderTabSystem) {
                    onShaderTabChange(sys)
                }
            }
        }

        val activeShaderPath = GrafxPrefs.getOverlayProfile(shaderTabSystem).retroArchShaderPath
        val shaderTabInterlock = computeVideoInterlockState(
            cfg = cfg,
            activeSlangpPath = activeShaderPath,
            effectiveFilter = cfg.videoFilter,
            isVulkan = cfg.graphicsBackend == 1,
            displayRefreshHz = displayRefreshHz,
            fsrQualityMode = cfg.fsrQualityMode,
            fsrSharpness = cfg.fsrSharpness,
        )
        VideoInterlockBanner(
            state = shaderTabInterlock,
            compact = true,
            onClearSlangp = {
                GrafxPrefs.updateOverlayProfile(shaderTabSystem) { it.copy(retroArchShaderPath = "") }
                runCatching { NativeCore.nativeSetRetroArchShader("") }
            },
            onSwitchToBalanced = { applyBalancedProfile() },
        )
        val activePreset = shaderPresets.firstOrNull { it.path == activeShaderPath }
        val activePresetLabel = activePreset?.let { if (it.displayNameRes != 0) stringResource(it.displayNameRes) else it.displayName } ?: stringResource(R.string.off_label)
        StormDsPreferenceCard(
            title = stringResource(R.string.video_shader_catalog_title),
            summary = "$activePresetLabel (${shaderPresets.size})",
            icon = Icons.Filled.AutoAwesome,
            onClick = { dlg.showShaderPresetChoice = true },
        )
    }

    if (dlg.showShaderPresetChoice) {
        val activeShaderPath = GrafxPrefs.getOverlayProfile(shaderTabSystem).retroArchShaderPath
        StormShaderGalleryDialog(
            activeShaderPath = activeShaderPath,
            initialPresets = shaderPresets,
            onApply = { chosen ->
                GrafxPrefs.updateOverlayProfile(shaderTabSystem) { it.copy(retroArchShaderPath = chosen.path) }
                runCatching { NativeCore.nativeSetRetroArchShader(chosen.path) }
                dlg.showShaderPresetChoice = false
            },
            onDismiss = { dlg.showShaderPresetChoice = false },
        )
    }
}

@Composable
private fun SettingsChoiceModalsPart1(
    cfg: GrafxCoreConfig,
    vkSupported: Boolean,
    gfxTelemetry: GraphicsTelemetry,
    dlg: SettingsDialogFlags,
) {
    if (dlg.showVulkanDriverSheet) {
        VulkanDriverManagerSheet(onDismiss = { dlg.showVulkanDriverSheet = false })
    }

    if (dlg.showOptimizationProfileChoice) {
        val optChoices = listOf(
            Triple(NativeCore.OPT_LITE, R.string.opt_lite, R.string.opt_lite_desc),
            Triple(NativeCore.OPT_BALANCED, R.string.opt_balanced, R.string.opt_balanced_desc),
            Triple(NativeCore.OPT_PERFORMANCE, R.string.opt_performance, R.string.opt_performance_desc),
            Triple(NativeCore.OPT_HIGH_ACCURACY, R.string.opt_accuracy, R.string.opt_accuracy_desc),
        )
        val activeOpt = GrafxPrefs.getEffectiveOptimizationProfile()
        val selIdx = optChoices.indexOfFirst { it.first == activeOpt }.coerceAtLeast(0)
        val opts = optChoices.map { (_, titleRes, descRes) ->
            StormChoiceOption(
                title = stringResource(titleRes),
                subtitle = stringResource(descRes),
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.opt_profile_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val id = optChoices.getOrElse(idx) { optChoices[1] }.first
                if (id == NativeCore.OPT_PERFORMANCE) {
                    applyMaxPerformanceProfile()
                } else {
                    GrafxPrefs.updateCoreConfig { c ->
                        when (id) {
                            NativeCore.OPT_LITE -> c.copy(
                                optimizationProfile = id,
                                rewindBufferMb = 4,
                                rewindInterval = 2,
                                runAheadFrames = 0,
                                audioInterpMode = NativeCore.INTERP_NEAREST,
                                lcdGhosting = 0,
                                resolutionScale = 1,
                            )
                            NativeCore.OPT_BALANCED -> c.copy(
                                optimizationProfile = id,
                                rewindBufferMb = 16,
                                rewindInterval = 1,
                                audioInterpMode = NativeCore.INTERP_LINEAR,
                            )
                            else -> c.copy(
                                optimizationProfile = id,
                                rewindBufferMb = 24,
                                rewindInterval = 1,
                                audioInterpMode = NativeCore.INTERP_HERMITE,
                            )
                        }
                    }
                }
            },
            onDismiss = { dlg.showOptimizationProfileChoice = false },
        )
    }

    if (dlg.showCompilerModeChoice) {
        val compModes = listOf(
            Triple(NativeCore.COMPILER_AUTO, R.string.compiler_profile_auto, R.string.compiler_profile_auto_desc),
            Triple(NativeCore.COMPILER_COMPATIBILITY, R.string.compiler_profile_compatibility, R.string.compiler_profile_compatibility_desc),
            Triple(NativeCore.COMPILER_BALANCED, R.string.compiler_profile_balanced, R.string.compiler_profile_balanced_desc),
            Triple(NativeCore.COMPILER_PERFORMANCE, R.string.compiler_profile_performance, R.string.compiler_profile_performance_desc),
            Triple(NativeCore.COMPILER_ULTRA, R.string.compiler_profile_ultra, R.string.compiler_profile_ultra_desc),
        )
        val selIdx = compModes.indexOfFirst { it.first == cfg.stormCompilerMode }.coerceAtLeast(0)
        val opts = compModes.map { (_, resId, descRes) ->
            StormChoiceOption(
                title = stringResource(resId),
                subtitle = stringResource(descRes),
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_storm_compiler_mode),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Memory,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = compModes.getOrElse(idx) { compModes.first() }.first
                GrafxPrefs.updateCoreConfig {
                    it.copy(
                        stormCompilerMode = chosen,
                        stormCompilerProfile = NativeCore.stormCompilerProfileFromMode(chosen),
                    )
                }
            },
            onDismiss = { dlg.showCompilerModeChoice = false },
        )
    }

    if (dlg.showCompilerCacheChoice) {
        val caches = listOf(64, 128, 256, 512)
        val selIdx = caches.indexOf(cfg.stormCompilerCacheMb).let { if (it >= 0) it else 0 }
        val opts = caches.map { mb -> StormChoiceOption(title = "$mb MB") }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_storm_compiler_cache),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Memory,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = caches.getOrElse(idx) { 32 }
                GrafxPrefs.updateCoreConfig { it.copy(stormCompilerCacheMb = chosen) }
            },
            onDismiss = { dlg.showCompilerCacheChoice = false },
        )
    }

    if (dlg.showPc88ModelChoice) {
        val models = listOf(
            0 to "N88 V2 (8 MHz)",
            1 to "N88 V1H",
            2 to "N88 V1S",
            3 to "N (PC-8001)",
        )
        val selIdx = cfg.pc88Model.coerceIn(0, models.lastIndex)
        val opts = models.map { StormChoiceOption(title = it.second) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_pc88_model),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Memory,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GrafxPrefs.updateCoreConfig { it.copy(pc88Model = idx.coerceIn(0, 3)) } },
            onDismiss = { dlg.showPc88ModelChoice = false },
        )
    }

    if (dlg.showPc98ClockChoice) {
        val clocks = listOf(10, 20, 25, 33, 66, 100)
        val selIdx = clocks.indexOf(cfg.pc98CpuClockMhz).let { if (it >= 0) it else 2 }
        val opts = clocks.map { mhz -> StormChoiceOption(title = "$mhz MHz") }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_pc98_cpu_clock),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = clocks.getOrElse(idx) { 25 }
                GrafxPrefs.updateCoreConfig { it.copy(pc98CpuClockMhz = chosen) }
            },
            onDismiss = { dlg.showPc98ClockChoice = false },
        )
    }

    if (dlg.showColorCorrectionChoice) {
        val ccList = listOf(
            Triple(NativeCore.CC_NONE, R.string.vid_cc_none, R.string.vid_cc_none_desc),
            Triple(NativeCore.CC_NATIVE_CRT, R.string.vid_cc_native_crt, R.string.vid_cc_native_crt_desc),
            Triple(NativeCore.CC_TURBO_EXPRESS_LCD, R.string.vid_cc_te_lcd, R.string.vid_cc_te_lcd_desc),
            Triple(NativeCore.CC_PC98_AMBER, R.string.vid_cc_pc98_amber, R.string.vid_cc_pc98_amber_desc),
            Triple(NativeCore.CC_PC98_GREEN, R.string.vid_cc_pc98_green, R.string.vid_cc_pc98_green_desc),
        )
        val selIdx = ccList.indexOfFirst { it.first == cfg.colorCorrectionMode }.coerceAtLeast(1)
        val opts = ccList.map { (_, resId, descId) ->
            StormChoiceOption(title = stringResource(resId), subtitle = stringResource(descId))
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_color_correction),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Palette,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = ccList.getOrElse(idx) { ccList[1] }.first
                GrafxPrefs.updateCoreConfig { it.copy(colorCorrectionMode = chosen) }
            },
            onDismiss = { dlg.showColorCorrectionChoice = false },
        )
    }

    if (dlg.showFrameSkipChoice) {
        val values = listOf(0, 1, 2, 3, 4)
        val selIdx = cfg.frameSkip.coerceIn(0, 4)
        val opts = values.map { fs ->
            StormChoiceOption(title = if (fs == 0) stringResource(R.string.off_label) else "$fs")
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_frame_skip),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                GrafxPrefs.updateCoreConfig { it.copy(frameSkip = values.getOrElse(idx) { 0 }) }
            },
            onDismiss = { dlg.showFrameSkipChoice = false },
        )
    }

    if (dlg.showRunAheadChoice) {
        val values = listOf(0, 1, 2)
        val selIdx = cfg.runAheadFrames.coerceIn(0, 2)
        val opts = values.map { ra ->
            StormChoiceOption(
                title = if (ra == 0) stringResource(R.string.off_label) else stringResource(R.string.unit_frames_short, ra),
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_run_ahead),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                GrafxPrefs.updateCoreConfig { it.copy(runAheadFrames = values.getOrElse(idx) { 0 }) }
            },
            onDismiss = { dlg.showRunAheadChoice = false },
        )
    }

    if (dlg.showResolutionScaleChoice) {
        val scales = listOf(1, 2, 3, 4, 5, 6, 7, 8, 12, 16)
        val selIdx = scales.indexOfFirst { it == cfg.resolutionScale }.let { if (it >= 0) it else 0 }
        val opts = scales.map { s ->
            StormChoiceOption(title = stringResource(R.string.vid_scale_native_fmt, s))
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_scale),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.AspectRatio,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                GrafxPrefs.updateCoreConfig { it.copy(resolutionScale = scales.getOrElse(idx) { 1 }) }
            },
            onDismiss = { dlg.showResolutionScaleChoice = false },
        )
    }

    if (dlg.showAspectModeChoice) {
        val selIdx = cfg.aspectMode.coerceIn(0, 2)
        val opts = listOf(
            StormChoiceOption(title = stringResource(R.string.vid_aspect_orig), subtitle = stringResource(R.string.vid_aspect_orig_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_aspect_int), subtitle = stringResource(R.string.vid_aspect_int_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_aspect_full), subtitle = stringResource(R.string.vid_aspect_full_desc)),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_aspect),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.AspectRatio,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                GrafxPrefs.updateCoreConfig { it.copy(aspectMode = idx.coerceIn(0, 2)) }
            },
            onDismiss = { dlg.showAspectModeChoice = false },
        )
    }

    if (dlg.showAudioHighpassChoice) {
        val hpModes = listOf(
            Triple(NativeCore.HIGHPASS_NONE, R.string.off_label, R.string.aud_hp_off_desc),
            Triple(NativeCore.HIGHPASS_ACCURATE, R.string.aud_hp_accurate, R.string.aud_hp_accurate_desc),
            Triple(NativeCore.HIGHPASS_STRONG, R.string.aud_hp_dc, R.string.aud_hp_dc_desc),
        )
        val selIdx = hpModes.indexOfFirst { it.first == cfg.audioHighpassMode }.let { if (it >= 0) it else 0 }
        val opts = hpModes.map { (_, resId, descId) ->
            StormChoiceOption(title = stringResource(resId), subtitle = stringResource(descId))
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.aud_highpass),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.GraphicEq,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = hpModes.getOrElse(idx) { hpModes.first() }.first
                GrafxPrefs.updateCoreConfig { it.copy(audioHighpassMode = chosen) }
            },
            onDismiss = { dlg.showAudioHighpassChoice = false },
        )
    }

    if (dlg.showRendererChoice) {
        val selIdx = if (cfg.graphicsBackend == 1 && vkSupported) 1 else 0
        val vkVerStr = gfxTelemetry.vulkanDeviceApi.ifBlank { gfxTelemetry.vulkanInstanceApi }.ifBlank { "1.0" }
        val opts = listOf(
            StormChoiceOption(
                title = "OpenGL",
                subtitle = stringResource(R.string.vid_min_gles_fmt, gfxTelemetry.glesVersion),
                enabled = true,
            ),
            StormChoiceOption(
                title = "Vulkan",
                subtitle = if (vkSupported) stringResource(R.string.vid_min_vk_fmt, vkVerStr) else stringResource(R.string.vid_vk_not_supported),
                enabled = vkSupported,
            ),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_renderer_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Tv,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GrafxPrefs.updateCoreConfig { it.copy(graphicsBackend = idx) } },
            onDismiss = { dlg.showRendererChoice = false },
        )
    }

    if (dlg.showFsrQualityChoice) {
        val selIdx = cfg.fsrQualityMode.coerceIn(0, 5)
        val opts = listOf(
            StormChoiceOption(title = stringResource(R.string.vid_fsr_q_native), subtitle = stringResource(R.string.vid_fsr_q_native_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_fsr_q_super), subtitle = stringResource(R.string.vid_fsr_q_super_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_fsr_q_quality), subtitle = stringResource(R.string.vid_fsr_q_quality_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_fsr_q_balanced), subtitle = stringResource(R.string.vid_fsr_q_balanced_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_fsr_q_performance), subtitle = stringResource(R.string.vid_fsr_q_performance_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_fsr_q_ultra_perf), subtitle = stringResource(R.string.vid_fsr_q_ultra_perf_desc)),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_fsr_quality),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.GridView,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GrafxPrefs.updateCoreConfig { it.copy(fsrQualityMode = idx) } },
            onDismiss = { dlg.showFsrQualityChoice = false },
        )
    }

    if (dlg.showDepth3dModeChoice) {
        val selIdx = cfg.depth3dMode.coerceIn(0, 3)
        val opts = listOf(
            StormChoiceOption(title = stringResource(R.string.vid_depth3d_mode_off), subtitle = stringResource(R.string.vid_depth3d_mode_off_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_depth3d_mode_gyro), subtitle = stringResource(R.string.vid_depth3d_mode_gyro_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_depth3d_mode_anaglyph), subtitle = stringResource(R.string.vid_depth3d_mode_anaglyph_desc)),
            StormChoiceOption(title = stringResource(R.string.vid_depth3d_mode_sbs), subtitle = stringResource(R.string.vid_depth3d_mode_sbs_desc)),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_depth3d_mode_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.GridView,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GrafxPrefs.updateCoreConfig { it.copy(depth3dMode = idx) } },
            onDismiss = { dlg.showDepth3dModeChoice = false },
        )
    }

    if (dlg.showDepth3dStrengthChoice) {
        val strengths = listOf(25, 50, 75, 100)
        val selIdx = strengths.indexOf(cfg.depth3dStrength).let { if (it >= 0) it else 1 }
        val opts = strengths.map { pct -> StormChoiceOption(title = "$pct%") }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_depth3d_strength_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.GridView,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = strengths.getOrElse(idx) { 50 }
                GrafxPrefs.updateCoreConfig { it.copy(depth3dStrength = chosen) }
            },
            onDismiss = { dlg.showDepth3dStrengthChoice = false },
        )
    }

    if (dlg.showVideoFilterChoice) {
        val builtinFilters = listOf(
            Triple(NativeCore.FILTER_CRT_SHADOW, R.string.filter_crt_shadow, R.string.filter_crt_shadow_desc),
            Triple(NativeCore.FILTER_SCANLINES, R.string.filter_crt_scanlines, R.string.filter_crt_scanlines_desc),
            Triple(NativeCore.FILTER_SHARP_LCD, R.string.filter_sharp_lcd, R.string.filter_sharp_lcd_desc),
            Triple(NativeCore.FILTER_SHARP_BILINEAR, R.string.filter_sharp_bilinear, R.string.filter_sharp_bilinear_desc),
            Triple(NativeCore.FILTER_XBRZ_LITE, R.string.filter_xbrz_lite, R.string.filter_xbrz_lite_desc),
            Triple(NativeCore.FILTER_SMOOTH_BILINEAR, R.string.filter_smooth_bilinear, R.string.filter_smooth_bilinear_desc),
            Triple(NativeCore.FILTER_NONE, R.string.filter_nearest, R.string.filter_nearest_desc),
            Triple(NativeCore.FILTER_FSR1, R.string.filter_fsr1, R.string.filter_fsr1_desc),
            Triple(NativeCore.FILTER_FSR3, R.string.filter_fsr3, R.string.filter_fsr3_desc),
        )
        val isMaxPerf = GrafxPrefs.getEffectiveOptimizationProfile() == NativeCore.OPT_PERFORMANCE
        val selIdx = builtinFilters.indexOfFirst { it.first == cfg.videoFilter }.coerceAtLeast(0)
        val opts = builtinFilters.map { (id, titleRes, descRes) ->
            val disabled = id == NativeCore.FILTER_FSR3 && isMaxPerf
            StormChoiceOption(
                title = stringResource(titleRes),
                subtitle = if (disabled) {
                    "${stringResource(descRes)} - ${stringResource(R.string.video_interlock_locked_by_max_perf_tag)}"
                } else {
                    stringResource(descRes)
                },
                enabled = !disabled,
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_builtin_filter),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Tune,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val filterId = builtinFilters.getOrElse(idx) { builtinFilters.first() }.first
                GrafxPrefs.updateCoreConfig { it.copy(videoFilter = filterId) }
                ConsoleSystem.entries.forEach { sys ->
                    GrafxPrefs.updateOverlayProfile(sys) { it.copy(shaderOverlay = filterId, retroArchShaderPath = "") }
                }
                runCatching { NativeCore.nativeSetRetroArchShader("") }
            },
            onDismiss = { dlg.showVideoFilterChoice = false },
        )
    }

    if (dlg.showUpscalerChoice) {
        val upscalers = listOf(
            Triple(NativeCore.UPSCALE_NONE, R.string.upscaler_nearest, R.string.upscaler_nearest_desc),
            Triple(NativeCore.UPSCALE_EPX_2X, R.string.upscaler_scale2x, R.string.upscaler_scale2x_desc),
            Triple(NativeCore.UPSCALE_SCALE3X, R.string.upscaler_scale3x, R.string.upscaler_scale3x_desc),
            Triple(NativeCore.UPSCALE_XBRZ_2X, R.string.upscaler_xbrz_2x, R.string.upscaler_xbrz_2x_desc),
            Triple(NativeCore.UPSCALE_XBRZ_3X, R.string.upscaler_xbrz_3x, R.string.upscaler_xbrz_3x_desc),
            Triple(NativeCore.UPSCALE_XBRZ_4X, R.string.upscaler_xbrz_4x, R.string.upscaler_xbrz_4x_desc),
        )
        val selIdx = upscalers.indexOfFirst { it.first == cfg.upscaleMode }.coerceAtLeast(0)
        val opts = upscalers.map { (_, resId, descId) ->
            StormChoiceOption(title = stringResource(resId), subtitle = stringResource(descId))
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_upscaler),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Tune,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val id = upscalers.getOrElse(idx) { upscalers.first() }.first
                GrafxPrefs.updateCoreConfig {
                    val sc = if (id != NativeCore.UPSCALE_NONE && it.resolutionScale < 2) 2 else it.resolutionScale
                    it.copy(upscaleMode = id, resolutionScale = sc)
                }
            },
            onDismiss = { dlg.showUpscalerChoice = false },
        )
    }
}

@Composable
private fun SettingsChoiceModalsPart2(
    context: Context,
    cfg: GrafxCoreConfig,
    dlg: SettingsDialogFlags,
) {
    val colors = watermelon
    if (dlg.showAudioLatencyChoice) {
        val latencies = listOf(24, 48, 64, 96)
        val selIdx = latencies.indexOf(cfg.audioLatencyMs).let { if (it >= 0) it else 1 }
        val opts = latencies.map { ms -> StormChoiceOption(title = stringResource(R.string.aud_latency_ms_fmt, ms)) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.aud_latency_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.GraphicEq,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = latencies.getOrElse(idx) { 48 }
                GrafxPrefs.updateCoreConfig { it.copy(audioLatencyMs = chosen) }
            },
            onDismiss = { dlg.showAudioLatencyChoice = false },
        )
    }

    if (dlg.showAudioInterpChoice) {
        val interps = listOf(
            Triple(NativeCore.INTERP_NEAREST, R.string.aud_interp_nearest, R.string.aud_interp_nearest_desc),
            Triple(NativeCore.INTERP_LINEAR, R.string.aud_interp_linear, R.string.aud_interp_linear_desc),
            Triple(NativeCore.INTERP_HERMITE, R.string.aud_interp_hermite, R.string.aud_interp_hermite_desc),
        )
        val selIdx = interps.indexOfFirst { it.first == cfg.audioInterpMode }.coerceAtLeast(1)
        val opts = interps.map { (_, resId, descId) ->
            StormChoiceOption(title = stringResource(resId), subtitle = stringResource(descId))
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.aud_interp_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Tune,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = interps.getOrElse(idx) { interps[1] }.first
                GrafxPrefs.updateCoreConfig { it.copy(audioInterpMode = chosen) }
            },
            onDismiss = { dlg.showAudioInterpChoice = false },
        )
    }

    if (dlg.showPeriodicSaveChoice) {
        val intervals = listOf(0, 1, 5, 10)
        val selIdx = intervals.indexOf(cfg.periodicAutoSaveMin).coerceAtLeast(0)
        val opts = intervals.map { m ->
            val label = if (m == 0) stringResource(R.string.off_label) else stringResource(R.string.save_periodic_min_fmt, m)
            StormChoiceOption(title = label)
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.save_periodic_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Save,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = intervals.getOrElse(idx) { 0 }
                GrafxPrefs.updateCoreConfig { it.copy(periodicAutoSaveMin = chosen) }
            },
            onDismiss = { dlg.showPeriodicSaveChoice = false },
        )
    }

    if (dlg.showCardStyleChoice) {
        val styles = listOf(
            "3d_boxart" to R.string.card_style_3d,
            "glassmorphism" to R.string.card_style_glass,
            "flat_minimal" to R.string.card_style_minimal,
        )
        val selIdx = styles.indexOfFirst { it.first == AppThemeManager.cardStyleState.value }.coerceAtLeast(1)
        val opts = styles.map { (_, resId) -> StormChoiceOption(title = stringResource(resId)) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.card_style_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Palette,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = styles.getOrElse(idx) { styles[1] }.first
                AppThemeManager.updateCardStyle(context, chosen)
            },
            onDismiss = { dlg.showCardStyleChoice = false },
        )
    }

    if (dlg.showDisplayNameChoice) {
        val selIdx = cfg.romDisplayNameMode.coerceIn(0, 1)
        val opts = listOf(
            StormChoiceOption(title = stringResource(R.string.display_name_file)),
            StormChoiceOption(title = stringResource(R.string.display_name_header)),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.display_name_mode),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Folder,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GrafxPrefs.updateCoreConfig { it.copy(romDisplayNameMode = idx) } },
            onDismiss = { dlg.showDisplayNameChoice = false },
        )
    }

    if (dlg.showThemeChoice) {
        val themes = Theme.entries
        val selIdx = themes.indexOf(AppThemeManager.themeState.value).coerceAtLeast(0)
        val opts = themes.map { t -> StormChoiceOption(title = themeOptionLabel(t)) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.themes_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Palette,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                themes.getOrNull(idx)?.let { AppThemeManager.updateTheme(context, it) }
            },
            onDismiss = { dlg.showThemeChoice = false },
        )
    }

    if (dlg.showAccentChoice) {
        val selIdx = ACCENT_PRESETS.indexOfFirst { it.key == AppThemeManager.accentColorState.value }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.accents_title),
            subtitle = ACCENT_PRESETS[selIdx].localizedLabel(),
            icon = Icons.Filled.Palette,
            options = ACCENT_PRESETS.map { preset ->
                StormChoiceOption(
                    title = preset.localizedLabel(),
                    swatchColor = preset.previewColor,
                )
            },
            selectedIndex = selIdx,
            onSelect = { idx ->
                ACCENT_PRESETS.getOrNull(idx)?.let { AppThemeManager.updateAccent(context, it.key) }
            },
            onDismiss = { dlg.showAccentChoice = false },
        )
    }

    if (dlg.showLanguageChoice) {
        val langs = listOf(
            "system" to "\uD83C\uDF10 ${stringResource(R.string.language_system)}",
            "en" to "\uD83C\uDDFA\uD83C\uDDF8 English",
            "ru" to "\uD83C\uDDF7\uD83C\uDDFA Русский",
            "de" to "\uD83C\uDDE9\uD83C\uDDEA Deutsch",
            "fr" to "\uD83C\uDDEB\uD83C\uDDF7 Français",
            "es" to "\uD83C\uDDEA\uD83C\uDDF8 Español",
            "it" to "\uD83C\uDDEE\uD83C\uDDF9 Italiano",
            "pt-BR" to "\uD83C\uDDE7\uD83C\uDDF7 Português (BR)",
            "ja" to "\uD83C\uDDEF\uD83C\uDDF5 日本語",
            "zh-Hans" to "\uD83C\uDDE8\uD83C\uDDF3 简体中文",
            "ko" to "\uD83C\uDDF0\uD83C\uDDF7 한국어",
            "hi" to "\uD83C\uDDEE\uD83C\uDDF3 हिन्दी",
        )
        val selIdx = langs.indexOfFirst { it.first == cfg.appLanguage }.coerceAtLeast(0)
        val opts = langs.map { (_, label) -> StormChoiceOption(title = label) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.language_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Language,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val tag = langs.getOrElse(idx) { langs.first() }.first
                GrafxPrefs.updateCoreConfig { it.copy(appLanguage = tag) }
                GrafxPrefs.applyAppLanguage(tag)
            },
            onDismiss = { dlg.showLanguageChoice = false },
        )
    }

    if (dlg.showOrientationChoice) {
        val optsList = listOf(
            AppOrientation.AUTO to R.string.app_orientation_auto,
            AppOrientation.PORTRAIT to R.string.app_orientation_portrait,
            AppOrientation.LANDSCAPE to R.string.app_orientation_landscape,
        )
        val cur = AppOrientation.fromPrefValue(cfg.appOrientation)
        val selIdx = optsList.indexOfFirst { it.first == cur }.coerceAtLeast(0)
        val opts = optsList.map { (_, resId) -> StormChoiceOption(title = stringResource(resId)) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.app_orientation_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.AspectRatio,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                optsList.getOrNull(idx)?.first?.let { AppOrientationManager.applyAll(it) }
            },
            onDismiss = { dlg.showOrientationChoice = false },
        )
    }

    if (dlg.showFpsPositionChoice) {
        val selIdx = cfg.fpsCounterPosition.coerceIn(0, 3)
        val opts = listOf(
            StormChoiceOption(title = stringResource(R.string.fps_pos_top_left)),
            StormChoiceOption(title = stringResource(R.string.fps_pos_top_right)),
            StormChoiceOption(title = stringResource(R.string.fps_pos_bottom_left)),
            StormChoiceOption(title = stringResource(R.string.fps_pos_bottom_right)),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.fps_position_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GrafxPrefs.updateCoreConfig { it.copy(fpsCounterPosition = idx) } },
            onDismiss = { dlg.showFpsPositionChoice = false },
        )
    }

    if (dlg.showUpdateChannelChoice) {
        val selIdx = if (cfg.updateChannel == "beta") 1 else 0
        val opts = listOf(
            StormChoiceOption(title = stringResource(R.string.update_channel_stable)),
            StormChoiceOption(title = stringResource(R.string.update_channel_beta)),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.update_channel_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.SystemUpdate,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val ch = if (idx == 1) "beta" else "stable"
                GrafxPrefs.updateCoreConfig { it.copy(updateChannel = ch) }
            },
            onDismiss = { dlg.showUpdateChannelChoice = false },
        )
    }

    if (dlg.showUpdateSourceChoice) {
        val sources = listOf(
            UpdateDownloadSource.ASK to stringResource(R.string.update_source_ask),
            UpdateDownloadSource.STORM_GAMES_WORLD to "STORM GAMES WORLD",
            UpdateDownloadSource.GITHUB to "GitHub",
        )
        val cur = UpdateDownloadSource.fromPreference(cfg.updateSourcePref)
        val selIdx = sources.indexOfFirst { it.first == cur }.coerceAtLeast(0)
        val opts = sources.map { StormChoiceOption(title = it.second) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.update_source_default),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.CloudDownload,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = sources.getOrElse(idx) { sources.first() }.first
                GrafxPrefs.updateCoreConfig { it.copy(updateSourcePref = chosen.preferenceValue) }
            },
            onDismiss = { dlg.showUpdateSourceChoice = false },
        )
    }

    if (dlg.showFastForwardSpeedChoice) {
        val speeds = listOf(1, 2, 3, 4, 6, 8)
        val curSpeed = cfg.fastForwardMultiplier.roundToInt().coerceIn(1, 8)
        val selIdx = speeds.indexOfFirst { it >= curSpeed }.let { if (it >= 0) it else 1 }
        val opts = speeds.map { sp -> StormChoiceOption(title = "${sp}x") }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.gen_fast_forward_speed),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = speeds.getOrElse(idx) { 2 }.toFloat()
                GrafxPrefs.updateCoreConfig { it.copy(fastForwardMultiplier = chosen) }
            },
            onDismiss = { dlg.showFastForwardSpeedChoice = false },
        )
    }

    if (dlg.showRewindBufferChoice) {
        val sizes = listOf(4, 8, 16, 32, 64, 128)
        val selIdx = sizes.indexOfFirst { it >= cfg.rewindBufferMb }.let { if (it >= 0) it else 2 }
        val opts = sizes.map { mb -> StormChoiceOption(title = "$mb MB") }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.gen_rewind_buffer),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Memory,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = sizes.getOrElse(idx) { 16 }
                GrafxPrefs.updateCoreConfig { it.copy(rewindBufferMb = chosen) }
            },
            onDismiss = { dlg.showRewindBufferChoice = false },
        )
    }

    if (dlg.showResetAllConfirm) {
        StormDsDialogScaffold(
            onDismiss = { dlg.showResetAllConfirm = false },
            title = stringResource(R.string.reset_all_settings),
            icon = Icons.Filled.RestartAlt,
            iconTint = colors.red,
            maxWidth = 420.dp,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.reset_all_settings_confirm),
                    color = colors.text2,
                    fontSize = 13.5.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .clickable { dlg.showResetAllConfirm = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.cancel), color = colors.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.red)
                            .clickable {
                                GrafxPrefs.resetAllSettings()
                                dlg.showResetAllConfirm = false
                                Toast.makeText(context, context.getString(R.string.reset_all_done), Toast.LENGTH_SHORT).show()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.confirm), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}


@Composable
private fun GridSelectChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = watermelon
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.green else colors.surface2)
            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (!enabled) colors.text2.copy(alpha = 0.45f) else if (selected) Color(0xFF05060A) else colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun themeOptionLabel(theme: Theme): String = stringResource(
    when (theme) {
        Theme.STORM_NIGHT -> R.string.theme_opt_night
        Theme.STORM_DAY -> R.string.theme_opt_day
        Theme.MIDNIGHT -> R.string.theme_opt_midnight
        Theme.CYBERPUNK -> R.string.theme_opt_cyberpunk
        Theme.GOTHIC -> R.string.theme_opt_gothic
        Theme.MATRIX -> R.string.theme_opt_matrix
        Theme.SOLAR -> R.string.theme_opt_solar
        Theme.SAKURA -> R.string.theme_opt_sakura
        Theme.CLASSIC_OLED -> R.string.theme_opt_classic_oled
    },
)

@Composable
private fun SettingsSearchModalDialog(
    query: String,
    onQueryChange: (String) -> Unit,
    entries: List<SettingsSearchEntry>,
    onSelectEntry: (SettingsSearchEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val focusRequester = remember { FocusRequester() }
    val trimmed = query.trim()
    val filtered = remember(trimmed, entries) {
        if (trimmed.isEmpty()) {
            entries
        } else {
            entries.filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.categoryTitle.contains(trimmed, ignoreCase = true)
            }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surface)
                .border(1.dp, colors.line, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.settings_search_title),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${filtered.size}",
                    color = colors.text2,
                    fontFamily = WatermelonMono,
                    fontSize = 11.sp,
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.back),
                    tint = colors.text2,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable(onClick = onDismiss),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.settings_search_hint),
                            color = colors.text3,
                            fontFamily = Manrope,
                            fontSize = 13.5.sp,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = colors.text,
                            fontFamily = Manrope,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        cursorBrush = SolidColor(colors.green),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                    )
                }
                if (query.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.clear),
                        tint = colors.text2,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onQueryChange("") },
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                filtered.forEach { entry ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(11.dp))
                            .clickable { onSelectEntry(entry) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.title,
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = entry.categoryTitle,
                                color = colors.text2,
                                fontFamily = Manrope,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BiosChip(label: String, loaded: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = watermelon
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (loaded) colors.greenDim else colors.surface2)
            .border(1.dp, if (loaded) colors.green else colors.line, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (loaded) stringResource(R.string.bios_ok_fmt, label) else label,
            color = if (loaded) colors.green else colors.text,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)

@Composable
private fun BiosSystemStatusRow(
    info: SystemBiosInfo,
    onImportClick: () -> Unit,
) {
    val colors = watermelon
    val badgeColor = when (info.status) {
        BiosStatusKind.VERIFIED_REAL -> Color(0xFF22C55E)
        BiosStatusKind.BUILTIN_COMPATIBLE -> Color(0xFFF59E0B)
        BiosStatusKind.MISSING_REQUIRED -> colors.red
        BiosStatusKind.NOT_REQUIRED -> colors.text2
    }
    val badgeText = when (info.status) {
        BiosStatusKind.VERIFIED_REAL -> stringResource(R.string.bios_badge_ok)
        BiosStatusKind.BUILTIN_COMPATIBLE -> stringResource(R.string.bios_badge_optional)
        BiosStatusKind.MISSING_REQUIRED -> stringResource(R.string.bios_badge_required)
        BiosStatusKind.NOT_REQUIRED -> stringResource(R.string.bios_badge_ok)
    }
    val filesSummary = when {
        info.foundFiles.isNotEmpty() -> info.foundFiles.joinToString(", ")
        info.expectedFiles.isNotEmpty() -> info.expectedFiles.joinToString(", ")
        else -> ""
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface2)
            .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .clickable(onClick = onImportClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = info.system.fullName,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (filesSummary.isNotBlank()) {
                Text(
                    text = filesSummary,
                    color = colors.text2,
                    fontFamily = WatermelonMono,
                    fontSize = 10.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (info.note.isNotBlank()) {
                Text(
                    text = info.note,
                    color = badgeColor,
                    fontSize = 10.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(badgeColor.copy(alpha = 0.16f))
                .border(1.dp, badgeColor.copy(alpha = 0.65f), RoundedCornerShape(7.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                text = badgeText,
                color = badgeColor,
                fontFamily = WatermelonMono,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun MaliWarningBanner(message: String) {
    val colors = watermelon
    val amber = Color(0xFFF59E0B)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(amber.copy(alpha = 0.12f))
            .border(1.dp, amber.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = amber, modifier = Modifier.size(16.dp))
        Text(
            text = message,
            color = colors.text,
            fontSize = 11.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun actionLabelRes(action: PhysicalAction): Int = when (action) {
    PhysicalAction.UP -> R.string.key_up
    PhysicalAction.DOWN -> R.string.key_down
    PhysicalAction.LEFT -> R.string.key_left
    PhysicalAction.RIGHT -> R.string.key_right
    PhysicalAction.BTN_I -> R.string.key_btn_i
    PhysicalAction.BTN_II -> R.string.key_btn_ii
    PhysicalAction.BTN_III -> R.string.key_btn_iii
    PhysicalAction.BTN_IV -> R.string.key_btn_iv
    PhysicalAction.BTN_V -> R.string.key_btn_v
    PhysicalAction.BTN_VI -> R.string.key_btn_vi
    PhysicalAction.RUN -> R.string.key_run
    PhysicalAction.SELECT -> R.string.key_select
    PhysicalAction.FAST_FORWARD -> R.string.key_ff
    PhysicalAction.REWIND -> R.string.key_rewind
    PhysicalAction.QUICK_SAVE -> R.string.key_qsave
    PhysicalAction.QUICK_LOAD -> R.string.key_qload
    PhysicalAction.TOGGLE_KEYBOARD -> R.string.key_toggle_keyboard
    PhysicalAction.HOLD_FAST_FORWARD -> R.string.key_hold_fast_forward
    PhysicalAction.OPEN_MENU -> R.string.key_open_menu
    PhysicalAction.TRANSLATE -> R.string.qbtn_translate
}

private fun formatSafFolderLabel(
    uriString: String,
    internalLabel: String,
    sdLabel: String,
): Pair<String, String> {
    val decoded = Uri.decode(uriString)
    val afterTree = decoded.substringAfter("/tree/", decoded).substringBefore("/document/")
    val colonIdx = afterTree.indexOf(':')
    if (colonIdx >= 0) {
        val volume = afterTree.substring(0, colonIdx)
        val relPath = afterTree.substring(colonIdx + 1).trim('/')
        val storageLabel = if (volume.equals("primary", ignoreCase = true)) internalLabel else sdLabel
        if (relPath.isEmpty()) {
            return storageLabel to storageLabel
        }
        val segments = relPath.split('/').filter { it.isNotBlank() }
        val title = segments.lastOrNull() ?: storageLabel
        val fullPath = (listOf(storageLabel) + segments).joinToString(" / ")
        return title to fullPath
    }
    val fallback = afterTree.substringAfterLast('/').ifBlank { decoded }
    return fallback to afterTree
}
