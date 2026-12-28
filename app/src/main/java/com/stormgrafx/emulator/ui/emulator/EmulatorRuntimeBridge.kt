package com.stormgrafx.emulator.ui.emulator

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BiosRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.data.ShaderRepository
import com.stormgrafx.emulator.model.BiosStatusKind
import com.stormgrafx.emulator.model.CheatItem
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.GrafxCoreConfig
import com.stormgrafx.emulator.model.RewindStepAccumulator
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.model.SystemBiosInfo
import com.stormgrafx.emulator.data.RetroAchievementsClient
import com.stormgrafx.emulator.netplay.StormGrafxRelaySessionHolder
import com.stormgrafx.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import com.stormgrafx.emulator.ui.emulator.skin.GrafxSkinId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ru.stormgames.grafx.NativeCore
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class ViewportSnapshot(
    val system: ConsoleSystem,
    val skinKey: String,
    val skinId: GrafxSkinId,
    val aspectMode: Int,
    val nativeW: Int,
    val nativeH: Int,
    val statusTopSafePx: Float,
    val safeLeftPx: Float,
    val safeRightPx: Float,
    val safeBottomPx: Float,
    val reserveLandscapeSideRails: Boolean,
    val reserveTopHotkeyBar: Boolean,
)

/**
 * STORM GRAFX Core Boot, Emulation Loop, Config & Post-Process Bridge:
 * - GRAFX-002: BIOS + Shader extraction runs strictly on Dispatchers.IO inside bootNativeCore.
 * - GRAFX-025: Live authentic NEC targetFps -> Surface.setFrameRate + Choreographer/LockSupport pacer.
 * - GRAFX-031: Coherent syncPostProcessConfig (Vulkan + GLES 1:1 FSR 1/3 parity).
 * - GRAFX-032: Live dynamic video geometry updates (PCE 256/341/512, PC-FX 640x480).
 * - GRAFX-042: Destroys Vulkan/GLES renderers cleanly BEFORE nativeDestroy(nativeHandle).
 * - GRAFX-052: Wires audioLatencyMs/sampleRate, cpuOverclockPct, sixButtonPad, coreOverride/preferredCorePce, pc98KeyboardUs.
 */
internal class EmulatorRuntimeBridge(
    private val activity: Activity,
    private val scope: CoroutineScope,
    val coreLock: ReentrantLock,
    val framePacer: EmulatorFramePacer,
    private val getActiveSystem: () -> ConsoleSystem,
    private val onSystemDetected: (ConsoleSystem) -> Unit,
    private val getRom: () -> RomEntry?,
    private val processRightStickFrame: () -> Unit,
    private val onDepth3dModeChanged: (Int, Boolean) -> Unit,
    private val onBootSuccess: (File) -> Unit,
    private val flushSramIfDirty: () -> Unit,
    private val flushSramAndPlaytime: () -> Unit,
    private val isRaHardcore: () -> Boolean,
    private val setRaHardcoreInitial: (Boolean) -> Unit,
    private val showToast: (String) -> Unit,
) {
    companion object {
        private const val DEPTH_3D_GYRO_PARALLAX = 1
        private const val STORM_ERR_BIOS_MISSING = -10
        private const val STORM_ERR_HARDCORE_BLOCKED = -11
    }

    @Volatile var nativeHandle: Long = 0L
    @Volatile var perGameOverrides: PerGameRuntimeOverrides = PerGameRuntimeOverrides.EMPTY
    val isPaused = AtomicBoolean(false)
    val isRunning = AtomicBoolean(false)
    val fastForward = AtomicBoolean(false)
    val fastForwardState = mutableStateOf(false)
    val rewindHoldActive = AtomicBoolean(false)
    val rewindLatched = AtomicBoolean(false)
    val rewindActiveState = mutableStateOf(false)
    val isThermalThrottled = AtomicBoolean(false)
    val slowMotionActiveState = mutableStateOf(false)
    val slowMotionSpeedState = mutableFloatStateOf(0.5f)
    @Volatile var slowMotionActiveFlag = false
    @Volatile var slowMotionSpeedFactor = 0.5f

    val videoWidthState = mutableIntStateOf(256)
    val videoHeightState = mutableIntStateOf(240)
    val measuredFpsState = mutableFloatStateOf(0f)
    val activeCoreLabelState = mutableStateOf("STORM CORE")
    val rewindFramesState = mutableIntStateOf(0)
    val missingBiosInfoState = mutableStateOf<SystemBiosInfo?>(null)

    private var emuThread: Thread? = null
    private val rewindAccumulator = RewindStepAccumulator()

    val surfaceRenderer = EmulatorSurfaceRenderer(
        activity = activity,
        scope = scope,
        coreLock = coreLock,
        framePacer = framePacer,
        getNativeHandle = { nativeHandle },
        getActiveSystem = getActiveSystem,
        getVideoSize = { videoWidthState.intValue to videoHeightState.intValue },
        applyRetroArchShaderWithParams = ::applyRetroArchShaderWithParams,
        syncPostProcessConfig = ::syncPostProcessConfig,
        showToast = showToast,
        getPerGameOverrides = { perGameOverrides },
    )

    fun applyRetroArchShaderWithParams(presetPath: String?) {
        val clean = presetPath?.takeIf { it.isNotBlank() }
        NativeCore.nativeSetRetroArchShader(clean)
        if (clean != null) {
            GrafxPrefs.getShaderParams().forEach { (k, v) ->
                NativeCore.nativeSetRetroArchShaderParam(k, v)
            }
        }
    }

    // GRAFX-031: Coherent FSR 1/3 routing from BOTH cfg.upscaleMode AND overlayProf.shaderOverlay
    fun syncPostProcessConfig() {
        val cfg = GrafxPrefs.coreConfigState.value
        val overlayProf = GrafxPrefs.getOverlayProfile(getActiveSystem())
        val throttled = isThermalThrottled.get()
        val effUpscaleMode = if (throttled) NativeCore.UPSCALE_NONE else cfg.upscaleMode
        val effOverlay = if (throttled) NativeCore.FILTER_NONE else perGameOverrides.applyFilter(overlayProf.shaderOverlay)
        val effFsrMode = when {
            effOverlay == NativeCore.FILTER_FSR3 || effUpscaleMode == NativeCore.UPSCALE_FSR3_SHARP -> 2
            effOverlay == NativeCore.FILTER_FSR1 || effUpscaleMode == NativeCore.UPSCALE_FSR1_EASU -> 1
            else -> 0
        }
        runCatching {
            NativeCore.nativeSetPostProcess(
                effFsrMode,
                cfg.fsrSharpness.coerceIn(0, 100) / 100f,
                cfg.fsrQualityMode.coerceIn(0, 5),
                cfg.frameGenerationEnabled,
            )
        }
        val dMode = cfg.depth3dMode.coerceIn(0, 3)
        val dStrength = cfg.depth3dStrength.coerceIn(25, 100) / 100f
        runCatching { NativeCore.nativeSetDepth3d(dMode, dStrength) }
        if (!cfg.frameGenerationEnabled) runCatching { NativeCore.nativeSetFrameGenAlpha(0.0f) }
        onDepth3dModeChanged(dMode, dMode != DEPTH_3D_GYRO_PARALLAX)
        surfaceRenderer.updateSurfaceFrameRateHint(cfg.frameGenerationEnabled)
    }

    private fun resolvePreferredCorePce(rom: RomEntry, cfg: GrafxCoreConfig): Int =
        if (rom.coreOverride > 0) rom.coreOverride else cfg.preferredCorePce.coerceIn(0, NativeCore.CORE_NP2KAI)

    private fun resolveNativeAudioSampleRate(): Int = runCatching {
        val am = activity.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        am?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()?.coerceIn(22050, 96000) ?: 48000
    }.getOrDefault(48000)

    private data class ParsedRomMeta(val platform: Int = NativeCore.PLATFORM_AUTO, val activeCore: String = "")

    private fun parseRomMetadata(raw: String?): ParsedRomMeta {
        if (raw.isNullOrBlank()) return ParsedRomMeta()
        val trimmed = raw.trim()
        if (trimmed.startsWith("{")) {
            runCatching { JSONObject(trimmed) }.getOrNull()?.let { obj ->
                return ParsedRomMeta(
                    platform = obj.optInt("platform", NativeCore.PLATFORM_AUTO),
                    activeCore = obj.optString("active_core", obj.optString("activeCore", "")),
                )
            }
        }
        val parts = trimmed.split('\t')
        return ParsedRomMeta(
            platform = parts.getOrNull(0)?.toIntOrNull() ?: NativeCore.PLATFORM_AUTO,
            activeCore = parts.getOrNull(9).orEmpty(),
        )
    }

    @Volatile var freshStartPending: Boolean = false

    fun checkBiosAndBoot(rom: RomEntry, freshStart: Boolean = false) {
        freshStartPending = freshStart
        scope.launch(Dispatchers.IO) {
            // GRAFX-002: Extract bundled BIOS + built-in shaders strictly on Dispatchers.IO!
            BiosRepository.ensureBundledBiosExtracted(activity)
            ShaderRepository.ensureBuiltInShaders(activity)
            val biosInfo = BiosRepository.inspectSystem(activity, getActiveSystem())
            withContext(Dispatchers.Main) {
                if (biosInfo.status == BiosStatusKind.MISSING_REQUIRED) {
                    missingBiosInfoState.value = biosInfo
                } else {
                    missingBiosInfoState.value = null
                    bootNativeCore(rom)
                }
            }
        }
    }

    private fun bootNativeCore(rom: RomEntry) {
        scope.launch(Dispatchers.IO) {
            val cachedRom = RomRepository.materializeRomToCache(activity, rom)
            if (cachedRom == null) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(activity, activity.getString(R.string.toast_rom_read_error), Toast.LENGTH_LONG).show()
                    activity.finish()
                }
                return@launch
            }
            val inspectedMeta = parseRomMetadata(NativeCore.nativeInspectRomFile(cachedRom.absolutePath, getActiveSystem().platformId))
            if (inspectedMeta.platform > 0) {
                val detected = ConsoleSystem.fromPlatform(inspectedMeta.platform)
                if (detected != getActiveSystem()) {
                    val biosInfo = BiosRepository.inspectSystem(activity, detected)
                    withContext(Dispatchers.Main) {
                        onSystemDetected(detected)
                        if (biosInfo.status == BiosStatusKind.MISSING_REQUIRED) missingBiosInfoState.value = biosInfo
                    }
                    if (biosInfo.status == BiosStatusKind.MISSING_REQUIRED) return@launch
                }
            }

            var effectiveRomFile = cachedRom
            if (rom.softPatchUri.isNotBlank()) {
                val patchFile = RomRepository.materializeUriToCache(activity, Uri.parse(rom.softPatchUri), "patches")
                if (patchFile != null) {
                    val patchedDir = File(activity.cacheDir, "patched_roms").apply { mkdirs() }
                    val patchedOut = File(patchedDir, "${RomRepository.getRomStorageKey(rom)}_${cachedRom.name}")
                    val rc = NativeCore.nativeApplyPatchFile(cachedRom.absolutePath, patchFile.absolutePath, patchedOut.absolutePath)
                    if (rc == 0 && patchedOut.isFile && patchedOut.length() > 0L) effectiveRomFile = patchedOut
                }
            }

            val h = NativeCore.nativeCreate()
            if (h == 0L) {
                withContext(Dispatchers.Main) { activity.finish() }
                return@launch
            }
            val raActiveHardcore = RetroAchievementsClient.isLoggedIn() && RetroAchievementsClient.isHardcore()
            setRaHardcoreInitial(raActiveHardcore)
            val pg = PerGameRuntimeOverrides.load(activity, rom).also { perGameOverrides = it }
            val cfg = pg.applyCoreConfig(GrafxPrefs.coreConfigState.value)
            val sampleRate = resolveNativeAudioSampleRate()
            var loadErrorCode = 0

            coreLock.withLock {
                nativeHandle = h
                applyCoreConfigLocked(h, rom)
                val rc = NativeCore.nativeLoadRomFile(h, effectiveRomFile.absolutePath)
                if (rc != 0) {
                    loadErrorCode = rc
                    NativeCore.nativeDestroy(h)
                    nativeHandle = 0L
                } else {
                    val sramFile = RomRepository.getSramFile(activity, rom)
                    if (sramFile.exists() && sramFile.length() > 0L) NativeCore.nativeLoadSramFile(h, sramFile.absolutePath)
                    if (cfg.autoLoadOnStart && !raActiveHardcore && !freshStartPending) {
                        val autoFile = RomRepository.getStateFile(activity, rom, 0)
                        if (autoFile.isFile && autoFile.length() > 0L) {
                            runCatching { NativeCore.nativeLoadStateFile(h, autoFile.absolutePath) }
                        }
                    }
                    val wh = IntArray(2)
                    NativeCore.nativeGetVideoInfo(h, wh)
                    if (wh[0] > 0 && wh[1] > 0) {
                        videoWidthState.intValue = wh[0]; videoHeightState.intValue = wh[1]
                    }
                    val initFps = NativeCore.nativeGetTargetFps(h).takeIf { it in 30f..120f } ?: 59.826f
                    framePacer.updateTargetFps(initFps)

                    val infoMeta = parseRomMetadata(NativeCore.nativeGetRomInfo(h))
                    val coreName = infoMeta.activeCore.ifBlank { inspectedMeta.activeCore }.ifBlank { "STORM CORE" }
                    activeCoreLabelState.value = coreName
                    RetroAchievementsClient.currentCoreName = coreName

                    NativeCore.setHardcoreMode(h, raActiveHardcore)
                    if (raActiveHardcore || !pg.areCheatsEnabled()) NativeCore.nativeCheatsClear(h)
                    else applyCheatsLocked(h, GrafxPrefs.getCheatsForRom(RomRepository.getRomStorageKey(rom)))

                    applyRetroArchShaderWithParams(pg.applyShaderPath(GrafxPrefs.getOverlayProfile(getActiveSystem()).retroArchShaderPath).ifBlank { null })
                    NativeCore.setMouseEnabled(h, false)
                    StormGrafxRelaySessionHolder.attachToNativeHandle(h)

                    val started = runCatching {
                        NativeCore.nativeAudioStartWithConfig(h, sampleRate, cfg.audioLatencyMs.coerceIn(6, 160))
                    }.getOrDefault(false)
                    if (!started) NativeCore.nativeAudioStart(h)
                    if (cfg.audioMuted) NativeCore.nativeAudioPause(true)
                }
            }

            if (loadErrorCode != 0) {
                if (loadErrorCode == STORM_ERR_BIOS_MISSING) {
                    val biosInfo = BiosRepository.inspectSystem(activity, getActiveSystem())
                    withContext(Dispatchers.Main) { missingBiosInfoState.value = biosInfo }
                } else {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(activity, activity.getString(R.string.toast_core_start_fail), Toast.LENGTH_LONG).show()
                        activity.finish()
                    }
                }
                return@launch
            }

            syncPostProcessConfig()
            startEmulationLoop()
            onBootSuccess(effectiveRomFile)
        }
    }

    fun applyCoreConfig() {
        val rom = getRom() ?: return
        coreLock.withLock {
            if (nativeHandle != 0L) applyCoreConfigLocked(nativeHandle, rom)
        }
        val preset = perGameOverrides.applyShaderPath(GrafxPrefs.getOverlayProfile(getActiveSystem()).retroArchShaderPath).ifBlank { null }
        if (nativeHandle != 0L) applyRetroArchShaderWithParams(preset)
        syncPostProcessConfig()
        surfaceRenderer.requestVideoRender()
    }

    fun applyCoreConfigLocked(h: Long, rom: RomEntry) {
        val pg = PerGameRuntimeOverrides.load(activity, rom).also { perGameOverrides = it }
        val cfg = pg.applyCoreConfig(GrafxPrefs.coreConfigState.value)
        val sys = getActiveSystem()
        val overlayProf = pg.applyOverlay(GrafxPrefs.getOverlayProfile(sys))
        val hc = isRaHardcore()
        val throttled = isThermalThrottled.get()
        val effSixButton = overlayProf.showSixButtons || cfg.sixButtonPad || sys == ConsoleSystem.PCFX
        val effOverclockPct = if (hc) 100 else cfg.cpuOverclockPct
        NativeCore.nativeSetConfig(
            h,
            resolvePreferredCorePce(rom, cfg),
            sys.platformId,
            cfg.enableStormCompiler,
            if (throttled) NativeCore.COMPILER_COMPATIBILITY else cfg.stormCompilerMode,
            cfg.stormCompilerCacheMb,
            effSixButton,
            cfg.arcadeCardEnabled,
            cfg.colorCorrectionMode,
            if (throttled) 0 else cfg.lcdGhosting,
            overlayProf.shaderOverlay,
            cfg.audioHighpassMode,
            cfg.audioInterpMode,
            if (cfg.audioMuted) 0f else cfg.masterVolume,
            if (throttled) 0 else cfg.runAheadFrames,
            if (hc) false else cfg.rewindEnabled,
            cfg.rewindBufferMb,
            cfg.rewindInterval,
            cfg.dynamicRateControl,
            cfg.drcMaxSkew,
            cfg.pc88Model,
            cfg.pc98CpuClockMhz,
            BiosRepository.effectiveBiosDir(activity).absolutePath,
            RomRepository.getSaveDir(activity).absolutePath,
        )
        NativeCore.nativeSetUpscale(
            h,
            if (throttled) 1 else cfg.resolutionScale,
            if (throttled) NativeCore.UPSCALE_NONE else cfg.upscaleMode,
        )
        if (overlayProf.rightStickMode == com.stormgrafx.emulator.model.RightStickMode.NEC_MOUSE) {
            NativeCore.nativeSetMouseEnabled(h, true)
        }
        NativeCore.nativeSetPerformance(h, effOverclockPct, cfg.frameSkip)
        NativeCore.nativeSetOptimizationProfile(h, GrafxPrefs.getEffectiveOptimizationProfile())
        NativeCore.nativeSetFastForwardMute(h, cfg.muteAudioOnFastForward)
        NativeCore.nativeSetAudioStereoPanorama(h, cfg.audioStereoPanorama.coerceIn(0, 12))
        if (sys == ConsoleSystem.PC9801 || sys == ConsoleSystem.PC9821) {
            runCatching { NativeCore.nativeSetPc98KeyboardLayout(h, if (cfg.pc98KeyboardUs) 1 else 0) }
        }
        val ffMult = if (fastForward.get()) {
            val raw = cfg.fastForwardMultiplier
            if (raw <= 0f || raw >= 12f) 0f else if (hc) raw.coerceAtLeast(1.0f) else raw.coerceIn(0.5f, 6.0f)
        } else if (slowMotionActiveFlag && !hc) {
            slowMotionSpeedFactor.coerceIn(0.10f, 1.0f)
        } else {
            1.0f
        }
        NativeCore.nativeSetFastForward(h, ffMult)
        val coreName = parseRomMetadata(NativeCore.nativeGetRomInfo(h)).activeCore.ifBlank { "STORM CORE" }
        activeCoreLabelState.value = coreName
        RetroAchievementsClient.currentCoreName = coreName
    }

    fun applyCheatsLocked(h: Long, cheats: List<CheatItem>) {
        NativeCore.nativeCheatsClear(h)
        cheats.forEach { c -> if (c.enabled) NativeCore.nativeCheatAdd(h, c.name, c.code, c.enabled) }
    }

    fun setTurboSpeeds(speedI: Int, speedII: Int) {
        coreLock.withLock {
            if (nativeHandle != 0L) runCatching { NativeCore.nativeSetTurboSpeed(nativeHandle, 0, speedI, speedII) }
        }
    }

    fun isRewindActive(): Boolean = rewindHoldActive.get() || rewindLatched.get()

    fun setFastForwardEnabled(enabled: Boolean, showFeedback: Boolean = false) {
        if (enabled && isRewindActive()) {
            rewindHoldActive.set(false)
            rewindLatched.set(false)
            rewindActiveState.value = false
            rewindAccumulator.reset()
        }
        fastForward.set(enabled)
        fastForwardState.value = enabled
        framePacer.resetFastForwardAccumulator()
        val cfg = GrafxPrefs.coreConfigState.value
        val rawMult = if (enabled) cfg.fastForwardMultiplier else 1.0f
        val mult = if (enabled && (rawMult <= 0f || rawMult >= 12f)) 0.0f else if (isRaHardcore()) rawMult.coerceAtLeast(1.0f) else rawMult.coerceIn(0.5f, 6.0f)
        coreLock.withLock {
            if (nativeHandle != 0L) {
                NativeCore.nativeSetFastForwardMute(nativeHandle, cfg.muteAudioOnFastForward)
                NativeCore.nativeSetFastForward(nativeHandle, mult)
            }
        }
        if (showFeedback) {
            val msg = if (enabled) {
                when {
                    rawMult <= 0f || rawMult >= 12f -> activity.getString(R.string.toast_ff_speed_set, activity.getString(R.string.ff_speed_unlimited))
                    abs(rawMult - 0.5f) < 0.08f -> activity.getString(R.string.toast_ff_speed_set, "0.5x")
                    abs(rawMult - 1.5f) < 0.08f -> activity.getString(R.string.toast_ff_speed_set, "1.5x")
                    else -> activity.getString(R.string.toast_ff_on_fmt, rawMult.roundToInt().coerceAtLeast(1))
                }
            } else activity.getString(R.string.toast_ff_off)
            showToast(msg)
        }
    }

    fun selectFastForwardSpeed(multiplier: Float) {
        val safe = if (multiplier <= 0f || multiplier >= 12f) 0f else multiplier.coerceIn(0.5f, 6.0f)
        GrafxPrefs.updateCoreConfig { it.copy(fastForwardMultiplier = safe) }
        if (fastForward.get()) {
            setFastForwardEnabled(true, showFeedback = false)
        }
        val label = if (safe <= 0f) activity.getString(R.string.ff_speed_unlimited)
        else if (abs(safe - 0.5f) < 0.08f) "0.5x"
        else if (abs(safe - 1.5f) < 0.08f) "1.5x"
        else "${safe.roundToInt()}x"
        showToast(activity.getString(R.string.toast_ff_speed_set, label))
    }

    fun setRewindEnabled(active: Boolean) {
        if (active && isRaHardcore()) {
            showToast(activity.getString(R.string.ra_hardcore_blocked_rewind))
            rewindHoldActive.set(false)
            rewindLatched.set(false)
            rewindActiveState.value = false
            rewindAccumulator.reset()
            return
        }
        if (active && fastForward.get()) {
            setFastForwardEnabled(false, showFeedback = false)
        }
        if (!active) {
            rewindHoldActive.set(false)
            rewindLatched.set(false)
            rewindAccumulator.reset()
        } else {
            rewindLatched.set(true)
        }
        rewindActiveState.value = isRewindActive()
    }

    fun setRewindHold(active: Boolean) {
        if (active && isRaHardcore()) {
            showToast(activity.getString(R.string.ra_hardcore_blocked_rewind))
            rewindHoldActive.set(false)
            rewindLatched.set(false)
            rewindActiveState.value = false
            rewindAccumulator.reset()
            return
        }
        if (active && fastForward.get()) {
            setFastForwardEnabled(false, showFeedback = false)
        }
        rewindHoldActive.set(active)
        if (!active) {
            rewindLatched.set(false)
            rewindAccumulator.reset()
        }
        rewindActiveState.value = isRewindActive()
    }

    fun selectRewindSpeed(multiplier: Float) {
        val safe = multiplier.coerceIn(0.5f, 4.0f)
        GrafxPrefs.updateCoreConfig { it.copy(rewindSpeedMultiplier = safe) }
        val label = formatRewindSpeedLabel(safe)
        showToast(activity.getString(R.string.toast_rw_speed_set, label))
    }

    fun performRewindStep() {
        if (isRaHardcore()) {
            showToast(activity.getString(R.string.ra_hardcore_blocked_rewind))
            return
        }
        coreLock.withLock {
            if (nativeHandle == 0L) return
            NativeCore.nativeSetRewindActive(nativeHandle, true)
            val rc = NativeCore.nativeRewindStep(nativeHandle)
            NativeCore.nativeSetRewindActive(nativeHandle, false)
            if (rc == STORM_ERR_HARDCORE_BLOCKED) showToast(activity.getString(R.string.ra_hardcore_blocked_rewind))
            else if (rc == 0) {
                rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(nativeHandle)
                surfaceRenderer.requestVideoRender()
            } else showToast(activity.getString(R.string.toast_rewind_empty))
        }
    }

    fun selectSlowMotionSpeed(speed: Float) {
        if (isRaHardcore()) { disableSlowMotion(); return }
        val clamped = speed.coerceIn(0.10f, 1.0f)
        if (clamped >= 0.99f) { disableSlowMotion(); return }
        if (fastForward.get()) setFastForwardEnabled(false)
        slowMotionSpeedFactor = clamped
        slowMotionSpeedState.floatValue = clamped
        slowMotionActiveFlag = true
        slowMotionActiveState.value = true
        coreLock.withLock {
            if (nativeHandle != 0L) NativeCore.nativeSetFastForward(nativeHandle, clamped)
        }
    }

    fun disableSlowMotion() {
        slowMotionActiveFlag = false
        slowMotionActiveState.value = false
        slowMotionSpeedFactor = 0.5f
        slowMotionSpeedState.floatValue = 0.5f
        if (!fastForward.get()) {
            coreLock.withLock {
                if (nativeHandle != 0L) NativeCore.nativeSetFastForward(nativeHandle, 1.0f)
            }
        }
    }

    private fun startEmulationLoop() {
        isRunning.set(true)
        framePacer.start()
        if (surfaceRenderer.useVulkanState.value && surfaceRenderer.vulkanReady.get()) surfaceRenderer.startVulkanRenderLoop()

        emuThread = Thread({
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY)
            val videoWh = IntArray(2)
            var nextTickNs = System.nanoTime()
            var frameCounter = 0

            while (isRunning.get()) {
                if (isPaused.get() || nativeHandle == 0L) {
                    try { Thread.sleep(16) } catch (_: InterruptedException) { break }
                    nextTickNs = System.nanoTime()
                    continue
                }

                processRightStickFrame()

                if ((rewindHoldActive.get() || rewindLatched.get()) && !isRaHardcore()) {
                    val rwCfg = GrafxPrefs.coreConfigState.value
                    val rwSpeed = rwCfg.rewindSpeedMultiplier.coerceIn(0.5f, 4.0f)
                    val rwSteps = rewindAccumulator.nextSteps(rwSpeed, rwCfg.rewindInterval)
                    if (rwSteps > 0) {
                        var hitEmpty = false
                        coreLock.withLock {
                            if (nativeHandle != 0L) {
                                NativeCore.nativeSetRewindActive(nativeHandle, true)
                                repeat(rwSteps) {
                                    val rc = NativeCore.nativeRewindStep(nativeHandle)
                                    if (rc != 0) {
                                        hitEmpty = true
                                        return@repeat
                                    }
                                }
                                NativeCore.nativeSetRewindActive(nativeHandle, false)
                                val rwAvail = NativeCore.nativeRewindAvailableFrames(nativeHandle); activity.runOnUiThread { rewindFramesState.intValue = rwAvail }
                            }
                        }
                        if (hitEmpty) {
                            rewindHoldActive.set(false)
                            rewindLatched.set(false)
                            activity.runOnUiThread { rewindActiveState.value = false }
                            rewindAccumulator.reset()
                        } else {
                            surfaceRenderer.requestVideoRender()
                        }
                    }
                    nextTickNs = System.nanoTime() + framePacer.baseFrameDurationNs()
                    framePacer.parkUntilNs(nextTickNs, isThermalThrottled.get()) { isRunning.get() && !isPaused.get() }
                    continue
                }

                val ff = fastForward.get()
                val cfg = GrafxPrefs.coreConfigState.value
                val slowMoSpeed = slowMotionSpeedFactor.coerceIn(0.10f, 1.0f)
                val slowMo = !ff && slowMotionActiveFlag && !isRaHardcore() && slowMoSpeed < 0.99f
                val baseFrameNs = framePacer.baseFrameDurationNs()
                val effectiveFrameNs = if (slowMo) (baseFrameNs.toDouble() / slowMoSpeed.toDouble()).toLong() else baseFrameNs

                val steps = if (ff) framePacer.computeFastForwardSteps(cfg.fastForwardMultiplier) else 1
                var geomChanged = false; var newW = 0; var newH = 0; var fpsChanged = false

                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        repeat(steps) { NativeCore.nativeRunFrame(nativeHandle) }
                        NativeCore.nativeGetVideoInfo(nativeHandle, videoWh)
                        if (videoWh[0] > 0 && videoWh[1] > 0 &&
                            (videoWh[0] != videoWidthState.intValue || videoWh[1] != videoHeightState.intValue)
                        ) {
                            newW = videoWh[0]; newH = videoWh[1]; geomChanged = true
                        }
                        if ((frameCounter % 30) == 0) {
                            val latestFps = NativeCore.nativeGetTargetFps(nativeHandle)
                            if (latestFps in 30f..120f && abs(latestFps - framePacer.getTargetFps()) > 0.05f) {
                                framePacer.updateTargetFps(latestFps)
                                fpsChanged = true
                            }
                        }
                    }
                }
                if (geomChanged) {
                    activity.runOnUiThread { videoWidthState.intValue = newW; videoHeightState.intValue = newH }
                }
                if (fpsChanged) surfaceRenderer.updateSurfaceFrameRateHint(cfg.frameGenerationEnabled)

                val skip = cfg.frameSkip.coerceIn(0, 4)
                val thermalThrottle = isThermalThrottled.get()
                val shouldRender = skip == 0 || (frameCounter % (skip + 1)) == 0
                val canHalfFrameGen = !surfaceRenderer.useVulkanState.value || surfaceRenderer.displayRefreshHz >= 85f
                val frameGenActive = cfg.frameGenerationEnabled && canHalfFrameGen && !ff && !slowMo && !thermalThrottle && skip == 0

                if (shouldRender) {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                    surfaceRenderer.requestVideoRender()
                } else if (!frameGenActive) {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                }

                framePacer.recordFrameAndSampleFps()?.let { fps -> activity.runOnUiThread { measuredFpsState.floatValue = fps } }
                frameCounter++
                if (frameCounter % 300 == 0) flushSramIfDirty()

                if (!ff) {
                    nextTickNs += effectiveFrameNs
                    val remaining = nextTickNs - System.nanoTime()
                    if (remaining < -effectiveFrameNs * 4) {
                        nextTickNs = System.nanoTime()
                    } else if (remaining > 0L) {
                        if (frameGenActive) {
                            val midTickNs = nextTickNs - (effectiveFrameNs / 2L)
                            framePacer.parkUntilNs(midTickNs, thermalThrottle) { isRunning.get() && !isPaused.get() && !fastForward.get() }
                            if (isRunning.get() && !isPaused.get() && !fastForward.get()) {
                                NativeCore.nativeSetFrameGenAlpha(0.5f)
                                surfaceRenderer.requestVideoRender()
                            }
                        }
                        framePacer.parkUntilNs(nextTickNs, thermalThrottle) { isRunning.get() && !isPaused.get() && !fastForward.get() }
                    }
                } else {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                    val maxUncapped = cfg.fastForwardMultiplier <= 0f || cfg.fastForwardMultiplier >= 12f
                    if (!maxUncapped) {
                        val ffRate = if (isRaHardcore()) cfg.fastForwardMultiplier.coerceAtLeast(1.0f) else cfg.fastForwardMultiplier.coerceIn(0.5f, 6.0f)
                        val ffStepNs = if (ffRate < 0.99f) (baseFrameNs.toDouble() / ffRate.coerceIn(0.25f, 0.99f)).toLong() else baseFrameNs
                        nextTickNs += ffStepNs
                        val rem = nextTickNs - System.nanoTime()
                        if (rem < -ffStepNs * 4) nextTickNs = System.nanoTime()
                        else if (rem > 0L) framePacer.parkUntilNs(nextTickNs, thermalThrottle) { isRunning.get() && !isPaused.get() && fastForward.get() }
                    } else {
                        nextTickNs = System.nanoTime()
                    }
                }
            }
        }, "StormGrafxEmuThread").apply { start() }
    }

    // GRAFX-042: Stop emu + Vulkan render thread and destroy renderers strictly BEFORE nativeDestroy!
    fun shutdown() {
        isRunning.set(false)
        isPaused.set(false)
        rewindHoldActive.set(false)
        rewindLatched.set(false)
        rewindActiveState.value = false
        framePacer.stop()

        val thread = emuThread
        emuThread = null
        thread?.interrupt()
        surfaceRenderer.signalShutdownNonBlocking()
        Thread({
            runCatching { thread?.join(2500L) }
            flushSramAndPlaytime()
            surfaceRenderer.destroyRenderersBeforeCore()
            coreLock.withLock {
                if (nativeHandle != 0L && (thread == null || !thread.isAlive)) {
                    StormGrafxRelaySessionHolder.client.attachedNativeHandle = 0L
                    NativeCore.nativeDestroy(nativeHandle)
                    nativeHandle = 0L
                }
            }
        }, "StormGrafxTeardown").start()
    }
}
