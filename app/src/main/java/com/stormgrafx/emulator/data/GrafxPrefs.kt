package com.stormgrafx.emulator.data

import android.app.ActivityManager
import android.content.Context
import java.io.File
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.documentfile.provider.DocumentFile
import android.provider.DocumentsContract
import android.net.Uri
import android.content.SharedPreferences
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.os.LocaleListCompat
import androidx.preference.PreferenceManager
import com.stormgrafx.emulator.model.AppOrientation
import com.stormgrafx.emulator.model.CheatItem
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.GrafxCoreConfig
import com.stormgrafx.emulator.model.OrientationControlsLayout
import com.stormgrafx.emulator.model.OverlayLayoutPreset
import com.stormgrafx.emulator.model.PhysicalAction
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.model.RomFilter
import com.stormgrafx.emulator.model.RomSortMode
import com.stormgrafx.emulator.model.RomViewMode
import com.stormgrafx.emulator.model.SystemOverlayProfile
import com.stormgrafx.emulator.sgw.SgwInstalledMeta
import com.stormgrafx.emulator.ui.emulator.skin.GrafxSkinId
import com.stormgrafx.emulator.vulkandriver.InstalledVulkanDriver
import kotlinx.serialization.json.Json
import ru.stormgames.grafx.NativeCore

object GrafxPrefs {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private lateinit var prefs: SharedPreferences
    private val romCacheLock = Any()
    private val _cachedRomsFlow = MutableStateFlow<List<RomEntry>>(emptyList())
    val cachedRomsFlow: StateFlow<List<RomEntry>> = _cachedRomsFlow.asStateFlow()
    private val _sgwInstalledMetaFlow = MutableStateFlow<Map<String, SgwInstalledMeta>>(emptyMap())
    val sgwInstalledMetaFlow: StateFlow<Map<String, SgwInstalledMeta>> = _sgwInstalledMetaFlow.asStateFlow()

    val coreConfigState = mutableStateOf(GrafxCoreConfig())
    val skinStates = ConsoleSystem.entries.associateWith { mutableStateOf(defaultSkinFor(it)) }
    val skinDimmingStates = ConsoleSystem.entries.associateWith { mutableIntStateOf(100) }
    val overlayStates = ConsoleSystem.entries.associateWith { mutableStateOf(defaultOverlayFor(it)) }

    val romFoldersState = mutableStateOf<List<String>>(emptyList())
    val raHardcoreState = mutableStateOf(false)
    val installedVulkanDriversState = mutableStateOf<List<InstalledVulkanDriver>>(emptyList())
    val coverCacheGenState = mutableStateOf(0)
    val shaderParamsState = mutableStateOf<Map<String, Float>>(emptyMap())
    private var romFoldersDirty: Boolean = false

    fun consumeRomFoldersDirty(): Boolean {
        val d = romFoldersDirty
        romFoldersDirty = false
        return d
    }

    var detectedTotalRamMb: Long = 4096L
        private set
    var detectedPrimaryAbi: String = "arm64-v8a"
        private set
    var isLowEndDevice: Boolean = false
        private set

    fun recommendedSkinFor(system: ConsoleSystem): String = when (system) {
        ConsoleSystem.TG16, ConsoleSystem.PC_ENGINE, ConsoleSystem.TURBOEXPRESS -> "tg16_charcoal"
        ConsoleSystem.TGCD, ConsoleSystem.PC_ENGINE_CD -> "turboduo_pro"
        ConsoleSystem.SGFX -> "supergrafx_cyber"
        ConsoleSystem.PCFX -> "pcfx_tower_white"
        ConsoleSystem.PC6001, ConsoleSystem.PC6601 -> "pc6001_classic"
        ConsoleSystem.PC8001 -> "pc8001_beige"
        ConsoleSystem.PC8801 -> "pc8801_mkiisr"
        ConsoleSystem.PC9801 -> "pc9801_vm"
        ConsoleSystem.PC9821 -> "pc9821_ra"
    }

    fun defaultSkinFor(@Suppress("UNUSED_PARAMETER") system: ConsoleSystem): String = GrafxSkinId.NONE.key

    fun defaultOverlayFor(system: ConsoleSystem): SystemOverlayProfile = when {
        system == ConsoleSystem.PCFX -> SystemOverlayProfile(
            layoutVersion = 10,
            layoutPreset = OverlayLayoutPreset.FX_PAD.key,
            buttonStyle = "pcfx_ceramic",
            skinId = GrafxSkinId.NONE.key,
            enable3dShell = false,
            shaderOverlay = NativeCore.FILTER_NONE,
            showSixButtons = true,
            showTurboSwitches = true,
            showKeyboardBtn = false,
            showMediaBtn = true,
            showScreenshotBtn = true,
            showTranslateBtn = false,
            showSixBtnToggle = false,
            showMouseToggle = true,
            showRightStick = true,
            portraitControls = OrientationControlsLayout.defaultPortrait(hasShoulders = true),
            landscapeControls = OrientationControlsLayout.defaultLandscape(),
        )
        system.isComputer -> SystemOverlayProfile(
            layoutVersion = 10,
            layoutPreset = OverlayLayoutPreset.NEC_COMPUTER_HYBRID.key,
            buttonStyle = if (system == ConsoleSystem.PC9801 || system == ConsoleSystem.PC9821) "pc98_ivory" else "amber_crt",
            skinId = GrafxSkinId.NONE.key,
            enable3dShell = false,
            shaderOverlay = NativeCore.FILTER_NONE,
            showSixButtons = false,
            showTurboSwitches = false,
            showKeyboardBtn = true,
            showMediaBtn = true,
            showScreenshotBtn = true,
            showTranslateBtn = false,
            showSixBtnToggle = false,
            showMouseToggle = (system == ConsoleSystem.PC8801 || system == ConsoleSystem.PC9801 || system == ConsoleSystem.PC9821),
            showRightStick = true,
            portraitControls = OrientationControlsLayout.defaultPortrait(hasShoulders = false),
            landscapeControls = OrientationControlsLayout.defaultLandscape(),
        )
        system == ConsoleSystem.SGFX -> SystemOverlayProfile(
            layoutVersion = 10,
            layoutPreset = OverlayLayoutPreset.TURBOPAD.key,
            buttonStyle = "supergrafx_neon",
            skinId = GrafxSkinId.NONE.key,
            enable3dShell = false,
            shaderOverlay = NativeCore.FILTER_NONE,
            showSixButtons = false,
            showTurboSwitches = true,
            showKeyboardBtn = false,
            showMediaBtn = false,
            showScreenshotBtn = true,
            showTranslateBtn = false,
            showSixBtnToggle = true,
            showMouseToggle = false,
            showRightStick = true,
            portraitControls = OrientationControlsLayout.defaultPortrait(hasShoulders = true),
            landscapeControls = OrientationControlsLayout.defaultLandscape(),
        )
        else -> SystemOverlayProfile(
            layoutVersion = 10,
            layoutPreset = OverlayLayoutPreset.TURBOPAD.key,
            buttonStyle = "pce_crimson",
            skinId = GrafxSkinId.NONE.key,
            enable3dShell = false,
            shaderOverlay = NativeCore.FILTER_NONE,
            showSixButtons = false,
            showTurboSwitches = true,
            showKeyboardBtn = false,
            showMediaBtn = (system == ConsoleSystem.TGCD),
            showScreenshotBtn = true,
            showTranslateBtn = false,
            showSixBtnToggle = true,
            showMouseToggle = (system == ConsoleSystem.TGCD),
            showRightStick = true,
            portraitControls = OrientationControlsLayout.defaultPortrait(hasShoulders = false),
            landscapeControls = OrientationControlsLayout.defaultLandscape(),
        )
    }

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        val appCtx = context.applicationContext
        prefs = PreferenceManager.getDefaultSharedPreferences(appCtx)
        detectDeviceCapabilities(appCtx)

        var loaded = loadCoreConfig()
        if (loaded.optimizationProfile < 0) {
            val autoProfile = if (isLowEndDevice) 0 else 1
            loaded = if (autoProfile == 0) {
                loaded.copy(
                    optimizationProfile = 0,
                    rewindBufferMb = 4,
                    rewindInterval = 2,
                    audioInterpMode = NativeCore.INTERP_NEAREST,
                    lcdGhosting = 0,
                    runAheadFrames = 0,
                    resolutionScale = 1,
                )
            } else {
                loaded.copy(optimizationProfile = 1)
            }
            prefs.edit().putString("core_config_json", json.encodeToString(loaded)).apply()
        }
        if (prefs.getInt("ui_cover_defaults_version", 0) < 1) {
            loaded = loaded.copy(showLibretroCovers = true)
            prefs.edit()
                .putString("core_config_json", json.encodeToString(loaded))
                .putInt("ui_cover_defaults_version", 1)
                .apply()
        }
        coreConfigState.value = loaded
        applyAppLanguage(loaded.appLanguage)

        for (sys in ConsoleSystem.entries) {
            val loadedProfile = loadOverlayProfile(sys)
            overlayStates[sys]?.value = loadedProfile
            val persistedSkin = prefs.getString("skin_${sys.name}", defaultSkinFor(sys))
                ?.takeIf { it.isNotBlank() } ?: defaultSkinFor(sys)
            val resolvedSkin = if (persistedSkin.equals(GrafxSkinId.NONE.key, ignoreCase = true) &&
                loadedProfile.enable3dShell &&
                loadedProfile.skinId.isNotBlank() &&
                !loadedProfile.skinId.equals(GrafxSkinId.NONE.key, ignoreCase = true)
            ) {
                loadedProfile.skinId
            } else {
                persistedSkin
            }
            skinStates[sys]?.value = resolvedSkin
            skinDimmingStates[sys]?.intValue = prefs.getInt("skin_dim_${sys.name}", 100).coerceIn(30, 100)
        }
        romFoldersState.value = loadRomFolders()
        raHardcoreState.value = prefs.getBoolean("ra_hardcore", false)
        installedVulkanDriversState.value = loadInstalledVulkanDrivers()
        _cachedRomsFlow.value = getCachedRoms()
        _sgwInstalledMetaFlow.value = getSgwInstalledMeta()
        shaderParamsState.value = loadShaderParams()
    }

    private fun detectDeviceCapabilities(context: Context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        if (am != null) {
            am.getMemoryInfo(mi)
            detectedTotalRamMb = (mi.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
        }
        detectedPrimaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        val is32BitOnly = Build.SUPPORTED_64_BIT_ABIS.isEmpty()
        isLowEndDevice = is32BitOnly || detectedTotalRamMb < 3200L || (am?.isLowRamDevice == true)
    }

    fun applyAppLanguage(tag: String) {
        val locales = if (tag.isBlank() || tag == "system") {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(tag)
        }
        if (AppCompatDelegate.getApplicationLocales() != locales) {
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }

    fun getAppOrientation(): AppOrientation {
        if (!::prefs.isInitialized) return AppOrientation.AUTO
        return AppOrientation.fromPrefValue(coreConfigState.value.appOrientation)
    }

    fun setAppOrientation(orientation: AppOrientation) {
        if (!::prefs.isInitialized) return
        updateCoreConfig { it.copy(appOrientation = orientation.prefValue) }
    }

    fun getEffectiveOptimizationProfile(): Int {
        val p = coreConfigState.value.optimizationProfile
        return if (p in 0..3) p else if (isLowEndDevice) 0 else 1
    }

    private fun sanitizeCoreConfig(cfg: GrafxCoreConfig): GrafxCoreConfig {
        val allowedStrength = when {
            cfg.depth3dStrength <= 37 -> 25
            cfg.depth3dStrength <= 62 -> 50
            cfg.depth3dStrength <= 87 -> 75
            else -> 100
        }
        val compilerMode = cfg.stormCompilerMode.coerceIn(0, 4)
        return cfg.copy(
            fsrQualityMode = cfg.fsrQualityMode.coerceIn(0, 5),
            depth3dMode = cfg.depth3dMode.coerceIn(0, 3),
            depth3dStrength = allowedStrength,
            stormCompilerMode = compilerMode,
            stormCompilerProfile = NativeCore.stormCompilerProfileFromMode(compilerMode),
            stormCompilerCacheMb = cfg.stormCompilerCacheMb.coerceIn(4, 128),
        )
    }

    private fun loadCoreConfig(): GrafxCoreConfig {
        val raw = prefs.getString("core_config_json", null)
        if (!raw.isNullOrBlank()) {
            runCatching { return sanitizeCoreConfig(json.decodeFromString<GrafxCoreConfig>(raw)) }
        }
        return GrafxCoreConfig()
    }

    fun updateCoreConfig(transform: (GrafxCoreConfig) -> GrafxCoreConfig) {
        val next = sanitizeCoreConfig(transform(coreConfigState.value))
        coreConfigState.value = next
        prefs.edit().putString("core_config_json", json.encodeToString(next)).apply()
    }

    fun getSkinKey(system: ConsoleSystem): String =
        skinStates[system]?.value ?: defaultSkinFor(system)

    fun getSkinDisplayLabel(context: Context, system: ConsoleSystem, key: String = getSkinKey(system)): String {
        if (BezelRepository.isImageBezelKey(key)) {
            return BezelRepository.findByKey(key, context)?.title ?: key.substringAfter(':')
        }
        return GrafxSkinId.fromKey(key, system).localizedLabel(context)
    }

    fun setSkinKey(system: ConsoleSystem, key: String) {
        val isNone = key.isBlank() || key.equals(GrafxSkinId.NONE.key, ignoreCase = true)
        val normalizedKey = if (isNone) GrafxSkinId.NONE.key else key
        skinStates[system]?.value = normalizedKey
        if (::prefs.isInitialized) {
            prefs.edit().putString("skin_${system.name}", normalizedKey).apply()
        }
        updateOverlayProfile(system) { p ->
            val nextPortrait = if (isNone && !p.portraitScreen.useCustom && p.portraitScreen.screenPreset == 0) {
                p.portraitScreen.copy(screenPreset = 1)
            } else if (!isNone && !p.portraitScreen.useCustom && p.portraitScreen.screenPreset == 1) {
                p.portraitScreen.copy(screenPreset = 0)
            } else {
                p.portraitScreen
            }
            val nextLandscape = if (isNone && !p.landscapeScreen.useCustom && p.landscapeScreen.screenPreset == 0) {
                p.landscapeScreen.copy(screenPreset = 1)
            } else if (!isNone && !p.landscapeScreen.useCustom && p.landscapeScreen.screenPreset == 1) {
                p.landscapeScreen.copy(screenPreset = 0)
            } else {
                p.landscapeScreen
            }
            p.copy(
                enable3dShell = !isNone,
                skinId = normalizedKey,
                portraitScreen = nextPortrait,
                landscapeScreen = nextLandscape,
            )
        }
    }

    fun set3dShellEnabled(system: ConsoleSystem, enabled: Boolean) {
        val currentSkin = getSkinKey(system)
        val nextSkin = if (enabled) {
            if (currentSkin.isBlank() || currentSkin.equals(GrafxSkinId.NONE.key, ignoreCase = true)) {
                recommendedSkinFor(system)
            } else {
                currentSkin
            }
        } else {
            currentSkin
        }
        if (enabled && nextSkin != currentSkin) {
            skinStates[system]?.value = nextSkin
            if (::prefs.isInitialized) {
                prefs.edit().putString("skin_${system.name}", nextSkin).apply()
            }
        }
        updateOverlayProfile(system) { p ->
            val nextPortrait = if (enabled) {
                if (!p.portraitScreen.useCustom && p.portraitScreen.screenPreset == 1) {
                    p.portraitScreen.copy(screenPreset = 0)
                } else {
                    p.portraitScreen
                }
            } else {
                if (!p.portraitScreen.useCustom && p.portraitScreen.screenPreset == 0) {
                    p.portraitScreen.copy(screenPreset = 1)
                } else {
                    p.portraitScreen
                }
            }
            val nextLandscape = if (enabled) {
                if (!p.landscapeScreen.useCustom && p.landscapeScreen.screenPreset == 1) {
                    p.landscapeScreen.copy(screenPreset = 0)
                } else {
                    p.landscapeScreen
                }
            } else {
                if (!p.landscapeScreen.useCustom && p.landscapeScreen.screenPreset == 0) {
                    p.landscapeScreen.copy(screenPreset = 1)
                } else {
                    p.landscapeScreen
                }
            }
            p.copy(
                enable3dShell = enabled,
                skinId = if (enabled) nextSkin else p.skinId,
                portraitScreen = nextPortrait,
                landscapeScreen = nextLandscape,
            )
        }
    }

    fun getSkinDimming(system: ConsoleSystem): Int =
        skinDimmingStates[system]?.intValue ?: 100

    fun setSkinDimming(system: ConsoleSystem, percent: Int) {
        val clamped = percent.coerceIn(30, 100)
        skinDimmingStates[system]?.intValue = clamped
        prefs.edit().putInt("skin_dim_${system.name}", clamped).apply()
    }

    private fun overlayPrefKey(system: ConsoleSystem): String = "overlay_profile_${system.name}_v1"

    private fun loadOverlayProfile(system: ConsoleSystem): SystemOverlayProfile {
        val raw = prefs.getString(overlayPrefKey(system), null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { json.decodeFromString<SystemOverlayProfile>(raw) }.getOrNull()
            if (decoded != null) {
                if (decoded.layoutVersion < 10) {
                    val migratedPortraitScreen = if (decoded.layoutVersion < 7 && decoded.portraitScreen.screenPreset == 0) {
                        decoded.portraitScreen.copy(screenPreset = 1)
                    } else {
                        decoded.portraitScreen
                    }
                    val migratedLandscapeScreen = if (decoded.layoutVersion < 7 && decoded.landscapeScreen.screenPreset == 0) {
                        decoded.landscapeScreen.copy(screenPreset = 1)
                    } else {
                        decoded.landscapeScreen
                    }
                    val pc = decoded.portraitControls
                    val hasOldAuxRow =
                        kotlin.math.abs(pc.mouseTogglePos.yFraction - 0.552f) < 0.01f &&
                        kotlin.math.abs(pc.mediaBtnPos.yFraction - 0.605f) < 0.01f
                    val hasOverlappingMediaDefault = !decoded.useCustomPositionsForAux ||
                        (kotlin.math.abs(pc.mediaBtnPos.xFraction - 0.200f) < 0.025f &&
                            kotlin.math.abs(pc.mediaBtnPos.yFraction - 0.655f) < 0.025f)
                    val hasOldScreenshotDefault = !decoded.useCustomPositionsForAux ||
                        (kotlin.math.abs(pc.screenshotBtnPos.xFraction - 0.455f) < 0.025f &&
                            kotlin.math.abs(pc.screenshotBtnPos.yFraction - 0.655f) < 0.025f)
                    val migratedPortraitControls = if (hasOldAuxRow) {
                        pc.copy(
                            sixBtnTogglePos = pc.sixBtnTogglePos.copy(xFraction = 0.140f, yFraction = 0.535f),
                            mouseTogglePos = pc.mouseTogglePos.copy(xFraction = 0.360f, yFraction = 0.535f),
                            keyboardBtnPos = pc.keyboardBtnPos.copy(xFraction = 0.580f, yFraction = 0.535f),
                            mediaBtnPos = pc.mediaBtnPos.copy(xFraction = 0.185f, yFraction = 0.618f),
                            screenshotBtnPos = pc.screenshotBtnPos.copy(xFraction = 0.455f, yFraction = 0.625f),
                        )
                    } else {
                        pc.copy(
                            mediaBtnPos = if (hasOverlappingMediaDefault) {
                                pc.mediaBtnPos.copy(xFraction = 0.185f, yFraction = 0.618f)
                            } else {
                                pc.mediaBtnPos
                            },
                            screenshotBtnPos = if (hasOldScreenshotDefault) {
                                pc.screenshotBtnPos.copy(xFraction = 0.455f, yFraction = 0.625f)
                            } else {
                                pc.screenshotBtnPos
                            },
                        )
                    }
                    val migratedLandscapeControls = if (!decoded.layoutPreset.equals("custom", ignoreCase = true) ||
                        !decoded.useCustomPositionsForAux
                    ) {
                        OrientationControlsLayout.defaultLandscape()
                    } else {
                        decoded.landscapeControls
                    }
                    val migrated = decoded.copy(
                        layoutVersion = 10,
                        enable3dShell = if (decoded.layoutVersion < 7) false else decoded.enable3dShell,
                        skinId = if (decoded.layoutVersion < 7) GrafxSkinId.NONE.key else decoded.skinId,
                        portraitScreen = migratedPortraitScreen,
                        landscapeScreen = migratedLandscapeScreen,
                        portraitControls = migratedPortraitControls,
                        landscapeControls = migratedLandscapeControls,
                    )
                    val editor = prefs.edit().putString(overlayPrefKey(system), json.encodeToString(migrated))
                    if (decoded.layoutVersion < 7) {
                        editor.putString("skin_${system.name}", GrafxSkinId.NONE.key)
                    }
                    editor.apply()
                    return migrated
                }
                return decoded
            }
        }
        return defaultOverlayFor(system)
    }

    fun getOverlayProfile(system: ConsoleSystem): SystemOverlayProfile =
        overlayStates[system]?.value ?: defaultOverlayFor(system)

    fun updateOverlayProfile(system: ConsoleSystem, transform: (SystemOverlayProfile) -> SystemOverlayProfile) {
        val next = transform(getOverlayProfile(system))
        overlayStates[system]?.value = next
        prefs.edit().putString(overlayPrefKey(system), json.encodeToString(next)).apply()
    }

    fun getLastUpdateCheckEpochMs(): Long = prefs.getLong("last_update_check_epoch_ms", 0L)
    fun setLastUpdateCheckEpochMs(ms: Long) { prefs.edit().putLong("last_update_check_epoch_ms", ms).apply() }

    private fun loadRomFolders(): List<String> {
        val raw = prefs.getString("rom_folder_uris_json", null)
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()
            if (parsed != null) {
                return parsed.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            }
        }
        val legacy = prefs.getStringSet("rom_folder_uris", null)
        if (!legacy.isNullOrEmpty()) {
            val migrated = legacy.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            saveRomFolders(migrated)
            return migrated
        }
        return emptyList()
    }

    private fun saveRomFolders(list: List<String>) {
        val clean = list.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        prefs.edit()
            .putString("rom_folder_uris_json", json.encodeToString(clean))
            .putStringSet("rom_folder_uris", HashSet(clean))
            .apply()
    }

    fun getRomFolders(): Set<String> = romFoldersState.value.toSet()

    fun getRomFoldersList(): List<String> = romFoldersState.value

    fun addRomFolder(uriString: String) {
        val trimmed = uriString.trim()
        if (trimmed.isBlank()) return
        val current = romFoldersState.value
        if (trimmed in current) return
        val next = current + trimmed
        saveRomFolders(next)
        romFoldersState.value = next
        romFoldersDirty = true
    }

    fun removeRomFolder(uriString: String) {
        val current = romFoldersState.value
        if (uriString !in current) return
        val next = current.filterNot { it == uriString }
        saveRomFolders(next)
        romFoldersState.value = next
        romFoldersDirty = true
    }

    fun getCachedRoms(): List<RomEntry> {
        if (!::prefs.isInitialized) return emptyList()
        synchronized(romCacheLock) {
            val raw = prefs.getString("cached_roms_json", null) ?: return emptyList()
            return runCatching { json.decodeFromString<List<RomEntry>>(raw) }.getOrDefault(emptyList())
        }
    }

    fun saveCachedRoms(roms: List<RomEntry>) {
        if (!::prefs.isInitialized) return
        synchronized(romCacheLock) {
            prefs.edit().putString("cached_roms_json", json.encodeToString(roms)).apply()
            _cachedRomsFlow.value = roms
        }
    }

    fun pruneMissingCachedRoms(context: Context): List<RomEntry> {
        if (!::prefs.isInitialized) return emptyList()
        val cached = getCachedRoms()
        val meta = getSgwInstalledMeta()
        val existingRoms = cached.filter { doesRomExistOnDisk(context, it.uriString) }
        if (existingRoms.size != cached.size) {
            saveCachedRoms(existingRoms)
        }
        val existingUris = existingRoms.mapTo(HashSet(existingRoms.size)) { it.uriString }
        val staleMetaKeys = meta.keys.filter { key ->
            key !in existingUris && !doesRomExistOnDisk(context, key)
        }
        if (staleMetaKeys.isNotEmpty()) {
            val cleaned = meta.toMutableMap()
            staleMetaKeys.forEach { cleaned.remove(it) }
            saveSgwInstalledMetaMap(cleaned)
        }
        return existingRoms
    }

    private fun doesRomExistOnDisk(context: Context, uriStr: String): Boolean {
        if (uriStr.isBlank()) return false
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return false
        val scheme = uri.scheme
        if (scheme == null || scheme == "file") {
            val path = uri.path ?: uriStr
            val f = File(path)
            return f.exists() && f.isFile && f.length() > 0L
        }
        val docExists = runCatching {
            DocumentFile.fromSingleUri(context, uri)?.let { it.exists() && it.isFile }
        }.getOrNull()
        if (docExists == true) return true
        val fdExists = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize > 0L } ?: false
        }.getOrDefault(false)
        if (fdExists) return true
        if (scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            if (docId != null && docId.startsWith("primary:")) {
                val rel = docId.removePrefix("primary:").trimStart('/')
                val f = File("/storage/emulated/0", rel)
                return f.exists() && f.isFile && f.length() > 0L
            }
        }
        return false
    }

    // Persistent cache mapping MD5/RA hash -> RA GameID (0 = verified no RA set, >0 = verified RA set)
    fun getCachedRaGameIds(): MutableMap<String, Int> {
        val raw = prefs.getString("ra_hash_gameid_cache_v1", null) ?: return mutableMapOf()
        return runCatching { json.decodeFromString<Map<String, Int>>(raw).toMutableMap() }.getOrDefault(mutableMapOf())
    }

    fun saveCachedRaGameIds(map: Map<String, Int>) {
        prefs.edit().putString("ra_hash_gameid_cache_v1", json.encodeToString(map)).apply()
    }

    fun getCheatsForRom(romKey: String): List<CheatItem> {
        val raw = prefs.getString("cheats_$romKey", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<CheatItem>>(raw) }.getOrDefault(emptyList())
    }

    fun saveCheatsForRom(romKey: String, cheats: List<CheatItem>) {
        prefs.edit().putString("cheats_$romKey", json.encodeToString(cheats)).apply()
    }

    fun getRomFilter(): RomFilter {
        val name = prefs.getString("rom_filter", RomFilter.ALL.name) ?: RomFilter.ALL.name
        return runCatching { RomFilter.valueOf(name) }.getOrDefault(RomFilter.ALL)
    }

    fun setRomFilter(filter: RomFilter) {
        prefs.edit().putString("rom_filter", filter.name).apply()
    }

    fun getRomSortMode(): RomSortMode {
        val name = prefs.getString("rom_sort_mode", RomSortMode.TITLE.name) ?: RomSortMode.TITLE.name
        return runCatching { RomSortMode.valueOf(name) }.getOrDefault(RomSortMode.TITLE)
    }

    fun setRomSortMode(mode: RomSortMode) {
        prefs.edit().putString("rom_sort_mode", mode.name).apply()
    }

    fun getRomViewMode(): RomViewMode {
        val name = prefs.getString("rom_view_mode", RomViewMode.LIST.name) ?: RomViewMode.LIST.name
        return runCatching { RomViewMode.valueOf(name) }.getOrDefault(RomViewMode.LIST)
    }

    fun setRomViewMode(mode: RomViewMode) {
        prefs.edit().putString("rom_view_mode", mode.name).apply()
    }

    fun getKeyCodeForAction(action: PhysicalAction): Int =
        prefs.getInt("key_map_${action.name}", action.defaultKeyCode)

    fun setKeyCodeForAction(action: PhysicalAction, keyCode: Int) {
        prefs.edit().putInt("key_map_${action.name}", keyCode).apply()
    }

    fun clearKeyCodeForAction(action: PhysicalAction) {
        prefs.edit().putInt("key_map_${action.name}", 0).apply()
    }

    fun clearAllKeyMappings() {
        val edit = prefs.edit()
        PhysicalAction.entries.forEach { edit.putInt("key_map_${it.name}", 0) }
        edit.apply()
    }

    fun resetKeyMappings() {
        val edit = prefs.edit()
        PhysicalAction.entries.forEach { edit.remove("key_map_${it.name}") }
        edit.apply()
    }

    // --- Pause Menu Tile Customization (STORM DS parity) ---
    fun getHiddenPauseTiles(): Set<String> = prefs.getStringSet("pause_menu_hidden_tiles", emptySet()) ?: emptySet()
    fun setHiddenPauseTiles(keys: Set<String>) {
        prefs.edit().putStringSet("pause_menu_hidden_tiles", keys).apply()
    }
    fun getActiveQuickSlot(): Int = prefs.getInt("active_quick_slot", 1).coerceIn(1, 10)
    fun setActiveQuickSlot(slot: Int) {
        prefs.edit().putInt("active_quick_slot", slot.coerceIn(1, 10)).apply()
    }

    // --- RetroAchievements full settings (STORM DS parity) ---
    fun getRaUsername(): String = prefs.getString("ra_username", "") ?: ""
    fun getRaToken(): String = prefs.getString("ra_token", "") ?: ""
    fun isRaEnabled(): Boolean = prefs.getBoolean("ra_enabled", true)
    fun isRaHardcore(): Boolean = prefs.getBoolean("ra_hardcore", false)
    fun isRaRichPresence(): Boolean = prefs.getBoolean("ra_rich_presence", true)
    fun isRaEncore(): Boolean = prefs.getBoolean("ra_encore", false)
    fun isRaUnofficial(): Boolean = prefs.getBoolean("ra_unofficial", false)
    fun isRaNotifications(): Boolean = prefs.getBoolean("ra_notifications", true)
    fun isRaOfflineSoftcore(): Boolean = prefs.getBoolean("ra_offline_softcore", true)
    fun isRaChallengeIndicators(): Boolean = prefs.getBoolean("ra_challenge_indicators", true)
    fun isRaProgressIndicators(): Boolean = prefs.getBoolean("ra_progress_indicators", true)
    fun isRaLeaderboardIndicators(): Boolean = prefs.getBoolean("ra_leaderboard_indicators", true)
    fun isLeaderboardPopupsEnabled(): Boolean = isRaLeaderboardIndicators()
    fun getRaNotifPosition(): String = prefs.getString("ra_notif_position", "top") ?: "top"
    fun getRaNotifStyle(): String = prefs.getString("ra_notif_style", "detailed") ?: "detailed"
    fun getRaNotifSound(): String = prefs.getString("ra_notif_sound", "chime") ?: "chime"
    fun getRaPendingQueueCount(): Int {
        val raw = getRaPendingQueueJson()
        return runCatching { org.json.JSONArray(raw).length() }.getOrDefault(0)
    }
    fun getRaPoints(): Int = prefs.getInt("ra_points", 0)
    fun getRaSoftcorePoints(): Int = prefs.getInt("ra_softcore_points", 0)
    fun getRaRank(): Int = prefs.getInt("ra_rank", 0)
    fun getRaMotto(): String = prefs.getString("ra_motto", "") ?: ""

    fun setRaCredentials(username: String, token: String) {
        prefs.edit().putString("ra_username", username).putString("ra_token", token).apply()
    }
    fun setRaProfileStats(points: Int, softcorePoints: Int, rank: Int, motto: String) {
        prefs.edit()
            .putInt("ra_points", points)
            .putInt("ra_softcore_points", softcorePoints)
            .putInt("ra_rank", rank)
            .putString("ra_motto", motto)
            .apply()
    }
    fun setRaEnabled(v: Boolean) { prefs.edit().putBoolean("ra_enabled", v).apply() }
    fun setRaHardcore(v: Boolean) {
        raHardcoreState.value = v
        prefs.edit().putBoolean("ra_hardcore", v).apply()
    }
    fun setRaRichPresence(v: Boolean) { prefs.edit().putBoolean("ra_rich_presence", v).apply() }
    fun setRaEncore(v: Boolean) { prefs.edit().putBoolean("ra_encore", v).apply() }
    fun setRaUnofficial(v: Boolean) { prefs.edit().putBoolean("ra_unofficial", v).apply() }
    fun setRaNotifications(v: Boolean) { prefs.edit().putBoolean("ra_notifications", v).apply() }
    fun setRaOfflineSoftcore(v: Boolean) { prefs.edit().putBoolean("ra_offline_softcore", v).apply() }
    fun setRaChallengeIndicators(v: Boolean) { prefs.edit().putBoolean("ra_challenge_indicators", v).apply() }
    fun setRaProgressIndicators(v: Boolean) { prefs.edit().putBoolean("ra_progress_indicators", v).apply() }
    fun setRaLeaderboardIndicators(v: Boolean) { prefs.edit().putBoolean("ra_leaderboard_indicators", v).apply() }
    fun setLeaderboardPopupsEnabled(v: Boolean) { setRaLeaderboardIndicators(v) }
    fun setRaNotifPosition(v: String) { prefs.edit().putString("ra_notif_position", v).apply() }
    fun setRaNotifStyle(v: String) { prefs.edit().putString("ra_notif_style", v).apply() }
    fun setRaNotifSound(v: String) { prefs.edit().putString("ra_notif_sound", v).apply() }

    fun getRaPendingQueueJson(): String {
        return try {
            prefs.getString("ra_pending_queue", "[]")?.takeIf { it.isNotBlank() } ?: "[]"
        } catch (_: ClassCastException) {
            // Migrate legacy StringSet queue to JSON array format
            val legacy = runCatching { prefs.getStringSet("ra_pending_queue", emptySet()) }.getOrNull().orEmpty()
            val arr = org.json.JSONArray()
            for (item in legacy) {
                val id = item.toIntOrNull() ?: continue
                arr.put(org.json.JSONObject().apply {
                    put("kind", "achievement")
                    put("id", id)
                    put("hardcore", false)
                    put("score", 0)
                    put("hash", "")
                    put("timestamp", System.currentTimeMillis())
                })
            }
            val migrated = arr.toString()
            prefs.edit().remove("ra_pending_queue").putString("ra_pending_queue", migrated).apply()
            migrated
        }
    }

    fun saveRaPendingQueueJson(jsonArrayStr: String) {
        prefs.edit().putString("ra_pending_queue", jsonArrayStr).apply()
    }

    fun clearRaPendingQueue() { prefs.edit().remove("ra_pending_queue").apply() }

    fun clearRaAccount() {
        prefs.edit()
            .remove("ra_username")
            .remove("ra_token")
            .remove("ra_points")
            .remove("ra_softcore_points")
            .remove("ra_rank")
            .remove("ra_motto")
            .apply()
    }

    fun getSkippedUpdateVersion(): String = prefs.getString("skipped_update_version", "") ?: ""
    fun setSkippedUpdateVersion(ver: String) {
        prefs.edit().putString("skipped_update_version", ver).apply()
    }

    fun getSgwInstalledMeta(): Map<String, SgwInstalledMeta> {
        if (!::prefs.isInitialized) return emptyMap()
        synchronized(romCacheLock) {
            val raw = prefs.getString("sgw_installed_meta_v1", null) ?: return emptyMap()
            return runCatching { json.decodeFromString<Map<String, SgwInstalledMeta>>(raw) }.getOrDefault(emptyMap())
        }
    }

    fun putSgwInstalledMeta(meta: SgwInstalledMeta) {
        saveSgwInstalledMeta(meta)
    }

    fun saveSgwInstalledMeta(meta: SgwInstalledMeta) {
        if (!::prefs.isInitialized) return
        synchronized(romCacheLock) {
            val map = getSgwInstalledMeta().toMutableMap()
            map[meta.uriString] = meta
            prefs.edit().putString("sgw_installed_meta_v1", json.encodeToString(map)).apply()
            _sgwInstalledMetaFlow.value = map.toMap()
        }
    }

    fun saveSgwInstalledMetaMap(map: Map<String, SgwInstalledMeta>) {
        if (!::prefs.isInitialized) return
        synchronized(romCacheLock) {
            val copy = map.toMap()
            prefs.edit().putString("sgw_installed_meta_v1", json.encodeToString(copy)).apply()
            _sgwInstalledMetaFlow.value = copy
        }
    }

    fun removeSgwInstalledMeta(uriString: String) {
        if (!::prefs.isInitialized) return
        synchronized(romCacheLock) {
            val map = getSgwInstalledMeta().toMutableMap()
            if (map.remove(uriString) != null) {
                prefs.edit().putString("sgw_installed_meta_v1", json.encodeToString(map)).apply()
                _sgwInstalledMetaFlow.value = map.toMap()
            }
        }
    }

    private fun loadInstalledVulkanDrivers(): List<InstalledVulkanDriver> {
        val raw = prefs.getString("installed_vulkan_drivers", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<InstalledVulkanDriver>>(raw) }
            .getOrDefault(emptyList())
            .filter { java.io.File(it.soPath).isFile }
    }

    fun getInstalledVulkanDrivers(): List<InstalledVulkanDriver> {
        if (!::prefs.isInitialized) return emptyList()
        return installedVulkanDriversState.value
    }

    fun saveInstalledVulkanDrivers(drivers: List<InstalledVulkanDriver>) {
        installedVulkanDriversState.value = drivers
        prefs.edit().putString("installed_vulkan_drivers", json.encodeToString(drivers)).apply()
    }

    fun getFsrSharpness(): Int = coreConfigState.value.fsrSharpness.coerceIn(0, 100)
    fun getFsrQualityMode(): Int = coreConfigState.value.fsrQualityMode.coerceIn(0, 5)
    fun isFrameGenerationEnabled(): Boolean = coreConfigState.value.frameGenerationEnabled

    fun saveOverlayProfile(system: ConsoleSystem, profile: SystemOverlayProfile) {
        updateOverlayProfile(system) { profile }
    }

    private fun loadShaderParams(): Map<String, Float> {
        if (!::prefs.isInitialized) return emptyMap()
        val raw = prefs.getString("retroarch_shader_params_v1", null) ?: return emptyMap()
        return runCatching { json.decodeFromString<Map<String, Float>>(raw) }.getOrDefault(emptyMap())
    }

    fun getShaderParams(): Map<String, Float> = shaderParamsState.value

    fun setShaderParam(key: String, value: Float) {
        val trimmed = key.trim()
        if (trimmed.isEmpty() || !value.isFinite()) return
        val next = shaderParamsState.value.toMutableMap()
        next[trimmed] = value
        shaderParamsState.value = next
        if (::prefs.isInitialized) {
            prefs.edit().putString("retroarch_shader_params_v1", json.encodeToString(next)).apply()
        }
    }

    fun clearShaderParams() {
        shaderParamsState.value = emptyMap()
        if (::prefs.isInitialized) {
            prefs.edit().remove("retroarch_shader_params_v1").apply()
        }
    }

    fun getShaderChainConfigJson(): String {
        if (!::prefs.isInitialized) return ""
        return prefs.getString("retroarch_shader_chain_json", "") ?: ""
    }

    fun setShaderChainConfigJson(rawJson: String) {
        if (!::prefs.isInitialized) return
        prefs.edit().putString("retroarch_shader_chain_json", rawJson).apply()
    }

    fun resetAllSettings() {
        val defaultCfg = GrafxCoreConfig()
        prefs.edit().putString("core_config_json", json.encodeToString(defaultCfg)).apply()
        coreConfigState.value = defaultCfg
        ConsoleSystem.entries.forEach { sys ->
            setSkinKey(sys, defaultSkinFor(sys))
            setSkinDimming(sys, 100)
            updateOverlayProfile(sys) { defaultOverlayFor(sys) }
        }
        resetKeyMappings()
        clearShaderParams()
        prefs.edit().remove("pause_menu_hidden_tiles").remove("retroarch_shader_chain_json").apply()
    }

    fun exportAllPrefsJson(): String {
        val skinsMap = ConsoleSystem.entries.associate { it.name.lowercase() to (skinStates[it]?.value ?: defaultSkinFor(it)) }
        val dimmingMap = ConsoleSystem.entries.associate { it.name.lowercase() to (skinDimmingStates[it]?.intValue ?: 100) }
        val overlaysMap = ConsoleSystem.entries.associate { it.name.lowercase() to (overlayStates[it]?.value ?: defaultOverlayFor(it)) }
        return buildString {
            appendLine("{")
            appendLine("  \"skins\": ${json.encodeToString(skinsMap)},")
            appendLine("  \"skinDimming\": ${json.encodeToString(dimmingMap)},")
            appendLine("  \"coreConfig\": ${json.encodeToString(coreConfigState.value)},")
            appendLine("  \"overlays\": ${json.encodeToString(overlaysMap)}")
            append("}")
        }
    }
}