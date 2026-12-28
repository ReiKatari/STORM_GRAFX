package com.stormgrafx.emulator.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.preference.PreferenceManager
import com.stormgrafx.emulator.model.AppOrientation
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.GrafxCoreConfig
import com.stormgrafx.emulator.model.OrientationControlsLayout
import com.stormgrafx.emulator.model.OverlayLayoutPreset
import com.stormgrafx.emulator.model.SystemOverlayProfile
import com.stormgrafx.emulator.ui.emulator.skin.GrafxSkinId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ru.stormgames.grafx.NativeCore

object GrafxPrefs : GrafxPrefsStorageBase() {
    private val prefsBgScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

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

    override fun defaultSkinFor(@Suppress("UNUSED_PARAMETER") system: ConsoleSystem): String = GrafxSkinId.NONE.key

    override fun defaultOverlayFor(system: ConsoleSystem): SystemOverlayProfile = when {
        system == ConsoleSystem.PCFX -> SystemOverlayProfile(
            layoutVersion = 12,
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
            showRightStick = false,
            portraitControls = OrientationControlsLayout.defaultPortrait(hasShoulders = true),
            landscapeControls = OrientationControlsLayout.defaultLandscape(),
        )
        system == ConsoleSystem.TURBOEXPRESS -> SystemOverlayProfile(
            layoutVersion = 12,
            layoutPreset = OverlayLayoutPreset.TURBOPAD.key,
            buttonStyle = "pce_crimson",
            skinId = GrafxSkinId.NONE.key,
            enable3dShell = false,
            shaderOverlay = NativeCore.FILTER_NONE,
            showSixButtons = false,
            showTurboSwitches = true,
            showKeyboardBtn = false,
            showMediaBtn = false,
            showScreenshotBtn = true,
            showTranslateBtn = false,
            showSixBtnToggle = false,
            showMouseToggle = false,
            showRightStick = false,
            portraitControls = OrientationControlsLayout.defaultPortrait(hasShoulders = false),
            landscapeControls = OrientationControlsLayout.defaultLandscape(),
        )
        system.isComputer -> SystemOverlayProfile(
            layoutVersion = 12,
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
            showRightStick = false,
            portraitControls = OrientationControlsLayout.defaultPortrait(hasShoulders = false),
            landscapeControls = OrientationControlsLayout.defaultLandscape(),
        )
        system == ConsoleSystem.SGFX -> SystemOverlayProfile(
            layoutVersion = 12,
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
            showRightStick = false,
            portraitControls = OrientationControlsLayout.defaultPortrait(hasShoulders = true),
            landscapeControls = OrientationControlsLayout.defaultLandscape(),
        )
        else -> SystemOverlayProfile(
            layoutVersion = 12,
            layoutPreset = OverlayLayoutPreset.TURBOPAD.key,
            buttonStyle = "pce_crimson",
            skinId = GrafxSkinId.NONE.key,
            enable3dShell = false,
            shaderOverlay = NativeCore.FILTER_NONE,
            showSixButtons = false,
            showTurboSwitches = true,
            showKeyboardBtn = false,
            showMediaBtn = (system == ConsoleSystem.TGCD || system == ConsoleSystem.PC_ENGINE_CD),
            showScreenshotBtn = true,
            showTranslateBtn = false,
            showSixBtnToggle = true,
            showMouseToggle = (system == ConsoleSystem.TGCD || system == ConsoleSystem.PC_ENGINE_CD),
            showRightStick = false,
            portraitControls = OrientationControlsLayout.defaultPortrait(hasShoulders = false),
            landscapeControls = OrientationControlsLayout.defaultLandscape(),
        )
    }

    fun init(context: Context) {
        if (isPrefsInitialized) return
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

        romFoldersState.value = loadRomFolders()
        installedVulkanDriversState.value = loadInstalledVulkanDrivers()
        vulkanDriversHydrated.set(true)
        raHardcoreState.value = prefs.getBoolean("ra_hardcore", false)
        autoSkinBezelState.value = prefs.getBoolean("auto_skin_bezel_orientation", false)
        activeQuickSlotState.intValue = prefs.getInt("active_quick_slot", 1).coerceIn(1, 10)

        // Heavy JSON deserialization offloaded to Dispatchers.Default (GRAFX-004)
        prefsBgScope.launch {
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
                val saved3d = prefs.getString("skin3d_${sys.name}", null)
                val savedBezel = prefs.getString("bezel_${sys.name}", null)
                preferred3dSkinStates[sys]?.value = saved3d ?: if (!BezelRepository.isImageBezelKey(resolvedSkin) && !resolvedSkin.equals(GrafxSkinId.NONE.key, ignoreCase = true)) {
                    resolvedSkin
                } else {
                    recommendedSkinFor(sys)
                }
                preferredBezelStates[sys]?.value = savedBezel ?: if (BezelRepository.isImageBezelKey(resolvedSkin)) {
                    resolvedSkin
                } else {
                    BezelRepository.forSystem(sys, appCtx).firstOrNull()?.key.orEmpty()
                }
                skinDimmingStates[sys]?.intValue = prefs.getInt("skin_dim_${sys.name}", 100).coerceIn(30, 100)
            }
            val drivers = loadInstalledVulkanDrivers()
            installedVulkanDriversState.value = drivers
            vulkanDriversHydrated.set(true)

            synchronized(romCacheLock) {
                if (!cachedRomsHydrated.get()) {
                    _cachedRomsFlow.value = decodeCachedRomsFromDisk()
                    cachedRomsHydrated.set(true)
                }
                if (!sgwMetaHydrated.get()) {
                    _sgwInstalledMetaFlow.value = decodeSgwMetaFromDisk()
                    sgwMetaHydrated.set(true)
                }
            }
            shaderParamsState.value = loadShaderParams()
        }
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
        if (!isPrefsInitialized) return AppOrientation.AUTO
        return AppOrientation.fromPrefValue(coreConfigState.value.appOrientation)
    }

    fun setAppOrientation(orientation: AppOrientation) {
        if (!isPrefsInitialized) return
        updateCoreConfig { it.copy(appOrientation = orientation.prefValue) }
    }

    fun getEffectiveOptimizationProfile(): Int {
        val p = coreConfigState.value.optimizationProfile
        return if (p in 0..3) p else if (isLowEndDevice) 0 else 1
    }

    private fun compilerProfileLabel(mode: Int): String = when (mode) {
        NativeCore.COMPILER_COMPATIBILITY -> "compatibility"
        NativeCore.COMPILER_BALANCED -> "balanced"
        NativeCore.COMPILER_PERFORMANCE -> "performance"
        NativeCore.COMPILER_ULTRA -> "ultra"
        else -> "auto"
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
            stormCompilerProfile = compilerProfileLabel(compilerMode),
            stormCompilerCacheMb = cfg.stormCompilerCacheMb.coerceIn(32, 512),
            cpuOverclockPct = cfg.cpuOverclockPct.coerceIn(50, 400),
            masterVolume = cfg.masterVolume.coerceIn(0f, 2.0f),
            drcMaxSkew = cfg.drcMaxSkew.coerceIn(0.001f, 0.05f),
            fastForwardMultiplier = when {
                !cfg.fastForwardMultiplier.isFinite() -> 3.0f
                cfg.fastForwardMultiplier <= 0f || cfg.fastForwardMultiplier >= 12f -> 0.0f
                else -> cfg.fastForwardMultiplier.coerceIn(0.5f, 6.0f)
            },
            audioLatencyMs = cfg.audioLatencyMs.coerceIn(6, 128),
            audioStereoPanorama = cfg.audioStereoPanorama.coerceIn(0, 12),
            tvCalibrationMode = cfg.tvCalibrationMode.ifBlank { "off" },
            preferredCorePce = cfg.preferredCorePce.coerceIn(0, 2),
            rewindSpeedMultiplier = cfg.rewindSpeedMultiplier.coerceIn(0.5f, 4.0f),
            updateChannel = "stable",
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
        if (isPrefsInitialized) {
            prefs.edit().putString("core_config_json", json.encodeToString(next)).commit()
        }
    }

    fun getSkinKey(system: ConsoleSystem): String =
        skinStates[system]?.value ?: defaultSkinFor(system)

    fun getSkinDisplayLabel(context: Context, system: ConsoleSystem, key: String = getSkinKey(system)): String {
        if (BezelRepository.isImageBezelKey(key)) {
            return BezelRepository.findByKey(key, context)?.title ?: GrafxSkinId.NONE.localizedLabel(context)
        }
        return GrafxSkinId.fromKey(key, system).localizedLabel(context)
    }

    fun isAutoSkinBezelOrientation(): Boolean = autoSkinBezelState.value

    fun setAutoSkinBezelOrientation(enabled: Boolean) {
        autoSkinBezelState.value = enabled
        if (isPrefsInitialized) {
            prefs.edit().putBoolean("auto_skin_bezel_orientation", enabled).apply()
        }
        if (!enabled) {
            val skinEnabled = false
            val bezelEnabled = false
            for (sys in ConsoleSystem.entries) {
                set3dShellEnabled(sys, skinEnabled)
                setSkinKey(sys, GrafxSkinId.NONE.key)
                preferred3dSkinStates[sys]?.value = "off"
                preferredBezelStates[sys]?.value = "off"
                if (isPrefsInitialized) {
                    prefs.edit()
                        .putString("skin3d_${sys.name}", "off")
                        .putString("bezel_${sys.name}", "off")
                        .apply()
                }
            }
            if (!bezelEnabled && !skinEnabled) {
                autoSkinBezelState.value = false
            }
            return
        }
        for (sys in ConsoleSystem.entries) {
            val cur3d = preferred3dSkinStates[sys]?.value.orEmpty()
            if (cur3d.isBlank() || cur3d.equals(GrafxSkinId.NONE.key, ignoreCase = true) || cur3d.equals("off", ignoreCase = true)) {
                preferred3dSkinStates[sys]?.value = recommendedSkinFor(sys)
            }
            val curBezel = preferredBezelStates[sys]?.value.orEmpty()
            if (curBezel.isBlank() || curBezel.equals("off", ignoreCase = true)) {
                val defBezel = BezelRepository.forSystem(sys).firstOrNull()?.key.orEmpty()
                if (defBezel.isNotBlank()) preferredBezelStates[sys]?.value = defBezel
            }
            if (!getOverlayProfile(sys).enable3dShell) {
                set3dShellEnabled(sys, true)
            }
        }
    }

    fun resolvePortrait3dSkinKey(system: ConsoleSystem): String {
        val cur = preferred3dSkinStates[system]?.value.orEmpty()
        return if (cur.isNotBlank() && !cur.equals(GrafxSkinId.NONE.key, ignoreCase = true) && !BezelRepository.isImageBezelKey(cur)) {
            cur
        } else {
            recommendedSkinFor(system)
        }
    }

    fun resolveLandscapeBezelKey(system: ConsoleSystem): String {
        val cur = preferredBezelStates[system]?.value.orEmpty()
        if (BezelRepository.isImageBezelKey(cur)) return cur
        return BezelRepository.forSystem(system).firstOrNull()?.key ?: recommendedSkinFor(system)
    }

    override fun setSkinKey(system: ConsoleSystem, key: String) {
        val isNone = key.isBlank() || key.equals(GrafxSkinId.NONE.key, ignoreCase = true)
        val normalizedKey = if (isNone) GrafxSkinId.NONE.key else key
        skinStates[system]?.value = normalizedKey
        if (isPrefsInitialized) {
            val ed = prefs.edit().putString("skin_${system.name}", normalizedKey)
            if (BezelRepository.isImageBezelKey(normalizedKey)) {
                preferredBezelStates[system]?.value = normalizedKey
                ed.putString("bezel_${system.name}", normalizedKey)
            } else if (!isNone) {
                preferred3dSkinStates[system]?.value = normalizedKey
                ed.putString("skin3d_${system.name}", normalizedKey)
            }
            ed.apply()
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
            if (isPrefsInitialized) {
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

    override fun setSkinDimming(system: ConsoleSystem, percent: Int) {
        val clamped = percent.coerceIn(30, 100)
        skinDimmingStates[system]?.intValue = clamped
        if (isPrefsInitialized) {
            prefs.edit().putInt("skin_dim_${system.name}", clamped).apply()
        }
    }

    private fun overlayPrefKey(system: ConsoleSystem): String = "overlay_profile_${system.name}_v1"

    private fun loadOverlayProfile(system: ConsoleSystem): SystemOverlayProfile {
        val raw = prefs.getString(overlayPrefKey(system), null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { json.decodeFromString<SystemOverlayProfile>(raw) }.getOrNull()
            if (decoded != null) {
                if (decoded.layoutVersion < 12) {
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
                        layoutVersion = 12,
                        showTurboSwitches = if (!system.isComputer) true else decoded.showTurboSwitches,
                        showRightStick = if (decoded.layoutVersion < 11) false else decoded.showRightStick,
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

    override fun updateOverlayProfile(system: ConsoleSystem, transform: (SystemOverlayProfile) -> SystemOverlayProfile) {
        val next = transform(getOverlayProfile(system))
        overlayStates[system]?.value = next
        if (isPrefsInitialized) {
            prefs.edit().putString(overlayPrefKey(system), json.encodeToString(next)).apply()
        }
    }
}
