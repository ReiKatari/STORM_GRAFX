package com.stormgrafx.emulator.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.Toast
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import com.stormgrafx.emulator.ui.common.ProvideStormTvMode
import com.stormgrafx.emulator.ui.common.StormFolderPickerDialog
import com.stormgrafx.emulator.ui.common.StormFolderPickerLogic
import com.stormgrafx.emulator.ui.common.StormPickerMode
import com.stormgrafx.emulator.ui.common.StormTvInputDispatcher
import com.stormgrafx.emulator.ui.common.StormTvMode
import com.stormgrafx.emulator.ui.common.isSoftwareKeyboardVisible
import java.io.File
import kotlin.math.abs
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import com.stormgrafx.emulator.common.DirectoryPermission
import com.stormgrafx.emulator.common.DirectoryPickerContract
import com.stormgrafx.emulator.common.takePersistableDirectoryPermission
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BiosRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.data.ShaderRepository
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.GamepadAxisBinding
import com.stormgrafx.emulator.model.PhysicalAction
import com.stormgrafx.emulator.ui.emulator.overlay.LayoutEditorActivity
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import com.stormgrafx.emulator.ui.theme.StormBlockFocusCycle
import com.stormgrafx.emulator.ui.theme.StormWatermelonTheme
import com.stormgrafx.emulator.ui.theme.cycleFocusBlock
import com.stormgrafx.emulator.update.StormUpdateSession
import kotlinx.coroutines.launch

internal data class NativeVulkanTelemetryParsed(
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

internal enum class SettingsPage {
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

internal data class SettingsSearchEntry(
    val title: String,
    val categoryTitle: String,
    val page: SettingsPage,
    val icon: ImageVector,
)

internal enum class SettingsTvPickerTarget { NONE, ROM_FOLDER, BIOS_FILE, SHADER_FILE }

class SettingsActivity : AppCompatActivity() {
    companion object {
        private const val AXIS_CAPTURE_THRESHOLD = 0.55f
    }

    private val awaitingTargetState = mutableStateOf<Pair<Int, PhysicalAction>?>(null)
    private val captureAxisBaselines = mutableMapOf<Pair<Int, Int>, Float>()
    private var pendingShaderSystem: ConsoleSystem = ConsoleSystem.TG16
    private val shaderRefreshTick = mutableIntStateOf(0)
    private val biosRefreshTick = mutableIntStateOf(0)
    private val tvPickerTargetState = mutableStateOf(SettingsTvPickerTarget.NONE)
    private var activeFocusManager: FocusManager? = null
    private var settingsBlockCycleRef: StormBlockFocusCycle? = null

    private val tvInputDispatcher = StormTvInputDispatcher(
        focusManagerProvider = { activeFocusManager },
        imeVisibleProvider = { isSoftwareKeyboardVisible(window.decorView) },
        isGameplayPassthrough = { awaitingTargetState.value != null },
        onBack = {
            if (tvPickerTargetState.value != SettingsTvPickerTarget.NONE) {
                tvPickerTargetState.value = SettingsTvPickerTarget.NONE
                true
            } else {
                onBackPressedDispatcher.onBackPressed()
                true
            }
        },
        onPrevTab = {
            val cycle = settingsBlockCycleRef
            cycle != null && cycleFocusBlock(cycle, forward = false)
        },
        onNextTab = {
            val cycle = settingsBlockCycleRef
            cycle != null && cycleFocusBlock(cycle, forward = true)
        },
    )

    private fun handleAddRomFolderUri(uri: Uri) {
        this@SettingsActivity.takePersistableDirectoryPermission(uri)
        GrafxPrefs.addRomFolder(uri.toString())
        lifecycleScope.launch {
            RomRepository.scanFolders(this@SettingsActivity)
        }
        Toast.makeText(this, getString(R.string.add_rom_folder), Toast.LENGTH_SHORT).show()
    }

    private fun handleImportBiosUri(uri: Uri) {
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

    private fun handleImportShaderUri(uri: Uri) {
        lifecycleScope.launch {
            val docName = runCatching { DocumentFile.fromSingleUri(this@SettingsActivity, uri)?.name }.getOrNull()
                ?: uri.lastPathSegment
            val imported = ShaderRepository.importCustomShader(this@SettingsActivity, uri, docName)
            if (imported != null) {
                GrafxPrefs.updateOverlayProfile(pendingShaderSystem) { it.copy(retroArchShaderPath = imported.path) }
                shaderRefreshTick.intValue++
                Toast.makeText(this@SettingsActivity, "${pendingShaderSystem.label}: ${imported.name}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val biosImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handleImportBiosUri(uri)
    }

    private val shaderImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handleImportShaderUri(uri)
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
        if (uri != null) handleAddRomFolderUri(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        AppThemeManager.applyEdgeToEdgeTheme(this)
        AppThemeManager.applyImmersiveFullscreen(this)
        val launchedInGame = intent.getBooleanExtra("in_game", false) || intent.getBooleanExtra("extra_in_game", false)

        setContent {
            StormWatermelonTheme {
                ProvideStormTvMode {
                    val focusManager = LocalFocusManager.current
                    SideEffect { activeFocusManager = focusManager }

                    SettingsScreen(
                        awaitingBinding = awaitingTargetState.value,
                        shaderTick = shaderRefreshTick.intValue,
                        biosTick = biosRefreshTick.intValue,
                        launchedInGame = launchedInGame,
                        onReturnToGame = { finish() },
                        onCloseActivity = { finish() },
                        onImportBios = {
                            if (StormTvMode.isTv(this@SettingsActivity)) {
                                tvPickerTargetState.value = SettingsTvPickerTarget.BIOS_FILE
                            } else {
                                StormFolderPickerLogic.safeLaunchSaf(biosImportPicker, arrayOf("*/*")) {
                                    tvPickerTargetState.value = SettingsTvPickerTarget.BIOS_FILE
                                }
                            }
                        },
                        onImportShader = { sys ->
                            pendingShaderSystem = sys
                            if (StormTvMode.isTv(this@SettingsActivity)) {
                                tvPickerTargetState.value = SettingsTvPickerTarget.SHADER_FILE
                            } else {
                                StormFolderPickerLogic.safeLaunchSaf(shaderImportPicker, arrayOf("*/*")) {
                                    tvPickerTargetState.value = SettingsTvPickerTarget.SHADER_FILE
                                }
                            }
                        },
                        onOpenLayoutEditor = { sys ->
                            val intent = Intent(this@SettingsActivity, LayoutEditorActivity::class.java).apply {
                                putExtra("system", sys.name)
                            }
                            startActivity(intent)
                        },
                        onStartBindKey = { playerPort, action ->
                            captureAxisBaselines.clear()
                            awaitingTargetState.value = playerPort to action
                        },
                        onCancelBindKey = { captureAxisBaselines.clear(); awaitingTargetState.value = null },
                        onExportBackup = {
                            StormFolderPickerLogic.safeLaunchSaf(backupExportPicker, "storm_grafx_backup.json") {
                                runCatching {
                                    val outDir = getExternalFilesDir(null) ?: filesDir
                                    val outFile = File(outDir, "storm_grafx_backup.json")
                                    outFile.writeText(GrafxPrefs.exportAllPrefsJson())
                                    Toast.makeText(this@SettingsActivity, "${getString(R.string.export_backup)}: ${outFile.absolutePath}", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        onAddRomFolder = {
                            if (StormTvMode.isTv(this@SettingsActivity)) {
                                tvPickerTargetState.value = SettingsTvPickerTarget.ROM_FOLDER
                            } else {
                                StormFolderPickerLogic.safeLaunchSaf(
                                    romFolderPicker,
                                    DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:GAMES"),
                                ) {
                                    tvPickerTargetState.value = SettingsTvPickerTarget.ROM_FOLDER
                                }
                            }
                        },
                        onRegisterBlockCycle = { settingsBlockCycleRef = it },
                    )

                    when (tvPickerTargetState.value) {
                        SettingsTvPickerTarget.ROM_FOLDER -> StormFolderPickerDialog(
                            mode = StormPickerMode.FOLDER,
                            onSelectUri = ::handleAddRomFolderUri,
                            onOpenSystemPicker = {
                                StormFolderPickerLogic.safeLaunchSaf(
                                    romFolderPicker,
                                    DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:GAMES"),
                                ) {
                                    Toast.makeText(this@SettingsActivity, getString(R.string.tv_picker_no_saf), Toast.LENGTH_SHORT).show()
                                }
                            },
                            onDismiss = { tvPickerTargetState.value = SettingsTvPickerTarget.NONE },
                        )
                        SettingsTvPickerTarget.BIOS_FILE -> StormFolderPickerDialog(
                            mode = StormPickerMode.FILE,
                            allowedExtensions = setOf("pce", "rom", "bin", "bmp", "zip"),
                            onSelectUri = ::handleImportBiosUri,
                            onDismiss = { tvPickerTargetState.value = SettingsTvPickerTarget.NONE },
                        )
                        SettingsTvPickerTarget.SHADER_FILE -> StormFolderPickerDialog(
                            mode = StormPickerMode.FILE,
                            allowedExtensions = setOf("slangp", "slang", "glslp", "glsl", "zip"),
                            onSelectUri = ::handleImportShaderUri,
                            onDismiss = { tvPickerTargetState.value = SettingsTvPickerTarget.NONE },
                        )
                        SettingsTvPickerTarget.NONE -> {}
                    }
                }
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

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isSoftwareKeyboardVisible(window.decorView)) {
            return super.dispatchKeyEvent(event)
        }
        val target = awaitingTargetState.value
        if (target != null) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (event.isSystem) return super.dispatchKeyEvent(event)
                if (event.repeatCount > 0 || event.keyCode == KeyEvent.KEYCODE_UNKNOWN) return true
                if (event.keyCode != KeyEvent.KEYCODE_BACK) {
                    bindCapturedKeyCode(target.first, target.second, event.keyCode)
                }
                captureAxisBaselines.clear()
                awaitingTargetState.value = null
            }
            return true
        }
        return tvInputDispatcher.dispatchKeyEvent(event) { super.dispatchKeyEvent(it) }
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (isSoftwareKeyboardVisible(window.decorView)) {
            return super.dispatchGenericMotionEvent(ev)
        }
        val target = awaitingTargetState.value
        if (target != null &&
            ((ev.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (ev.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK) &&
            ev.actionMasked == MotionEvent.ACTION_MOVE
        ) {
            val dev = ev.device
            val encoded = GamepadAxisBinding.detectCapture(
                deviceId = ev.deviceId,
                baselines = captureAxisBaselines,
                axisValues = { axis -> ev.getAxisValue(axis) },
                rangeMinProvider = { axis -> dev?.getMotionRange(axis, ev.source)?.min ?: 0f },
            )
            if (encoded != null) {
                bindCapturedKeyCode(target.first, target.second, encoded)
                captureAxisBaselines.clear()
                awaitingTargetState.value = null
                return true
            }
        }
        return tvInputDispatcher.dispatchGenericMotionEvent(ev) { super.dispatchGenericMotionEvent(it) }
    }

    private fun bindCapturedKeyCode(playerPort: Int, action: PhysicalAction, keyCode: Int) {
        GrafxPrefs.setKeyCodeForAction(playerPort, action, keyCode)
        val cleanKey = if (GamepadAxisBinding.isAxis(keyCode)) {
            GamepadAxisBinding.label(keyCode)
        } else {
            KeyEvent.keyCodeToString(keyCode)
                .replace("KEYCODE_", "")
                .replace("BUTTON_", "")
                .replace("_", " ")
                .trim()
        }
        Toast.makeText(
            this,
            "P${playerPort + 1} ${getString(actionLabelRes(action))}: $cleanKey",
            Toast.LENGTH_SHORT,
        ).show()
    }
}

internal class SettingsDialogFlags {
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
    var showAudioStereoPanoramaChoice by mutableStateOf(false)
    var showAudioInterpChoice by mutableStateOf(false)
    var showUnifiedSkinBezelDialog by mutableStateOf(false)
    var showTvCalibrationDialog by mutableStateOf(false)
    var showPeriodicSaveChoice by mutableStateOf(false)
    var showCardStyleChoice by mutableStateOf(false)
    var showDisplayNameChoice by mutableStateOf(false)
    var showThemeChoice by mutableStateOf(false)
    var showAccentChoice by mutableStateOf(false)
    var showLanguageChoice by mutableStateOf(false)
    var showOrientationChoice by mutableStateOf(false)
    var showFpsPositionChoice by mutableStateOf(false)
    var showUpdateSourceChoice by mutableStateOf(false)
    var showFastForwardSpeedChoice by mutableStateOf(false)
    var showRewindSpeedChoice by mutableStateOf(false)
    var showRewindBufferChoice by mutableStateOf(false)
    var showRightStickModeChoice by mutableStateOf(false)
    var showResetAllConfirm by mutableStateOf(false)
    var showShaderChainEditor by mutableStateOf(false)
    var showShaderPresetChoice by mutableStateOf(false)
}
