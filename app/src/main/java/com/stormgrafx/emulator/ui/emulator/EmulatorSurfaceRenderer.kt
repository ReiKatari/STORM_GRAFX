package com.stormgrafx.emulator.ui.emulator

import android.app.Activity
import android.content.pm.PackageManager
import android.opengl.GLSurfaceView
import android.os.Build
import android.system.Os
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.runtime.mutableStateOf
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.ui.emulator.skin.GrafxSkinId
import com.stormgrafx.emulator.ui.emulator.skin.computeGameViewportRect
import com.stormgrafx.emulator.vulkandriver.VulkanDriverRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.grafx.NativeCore
import java.io.File
import java.util.Locale
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantLock
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.concurrent.withLock
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Dedicated Vulkan & GLES Surface Host + Off-CoreLock Vulkan Render Thread:
 * - GRAFX-016: Honors cfg.vkShaderCacheEnabled -> vk_pipeline_cache.
 * - GRAFX-023/042: StormGrafxVkRenderThread renders lock-free triple-buffered frames off coreLock;
 *   joins cleanly in stopVulkanRenderLoop() before nativeVkDestroy()/nativeDestroy().
 * - GRAFX-031: Passes overlayProf.shaderOverlay UN-CLAMPED (including 7=FILTER_FSR1 & 8=FILTER_FSR3) to Vulkan.
 * - GRAFX-025: Sends live authentic NEC targetFps to Surface.setFrameRate.
 */
internal class EmulatorSurfaceRenderer(
    private val activity: Activity,
    private val scope: CoroutineScope,
    private val coreLock: ReentrantLock,
    private val framePacer: EmulatorFramePacer,
    private val getNativeHandle: () -> Long,
    private val getActiveSystem: () -> ConsoleSystem,
    private val getVideoSize: () -> Pair<Int, Int>,
    private val applyRetroArchShaderWithParams: (String?) -> Unit,
    private val syncPostProcessConfig: () -> Unit,
    private val showToast: (String) -> Unit,
    private val getPerGameOverrides: () -> PerGameRuntimeOverrides = { PerGameRuntimeOverrides.EMPTY },
) {
    val vkLock = ReentrantLock()
    @Volatile var glView: GLSurfaceView? = null
    @Volatile var vkView: SurfaceView? = null
    @Volatile var glSurfaceW: Int = 1
    @Volatile var glSurfaceH: Int = 1
    @Volatile var vkSurfaceW: Int = 1
    @Volatile var vkSurfaceH: Int = 1

    @Volatile var activeViewportLeft: Float = 0f
    @Volatile var activeViewportTop: Float = 0f
    @Volatile var activeViewportRight: Float = 0f
    @Volatile var activeViewportBottom: Float = 0f
    @Volatile var activeContainerW: Int = 0
    @Volatile var activeContainerH: Int = 0
    @Volatile var activeViewportSnapshot: ViewportSnapshot? = null
    @Volatile var activeRotationDeg: Int = 0

    val useVulkanState = mutableStateOf(false)
    val vulkanReady = AtomicBoolean(false)
    private val vkRenderFailures = AtomicInteger(0)
    val activeBackendLabelState = mutableStateOf("GLES")
    @Volatile var displayRefreshHz: Float = 60f
    @Volatile var activeGraphicsBackend: Int = 0
    @Volatile var activeCustomDriverPath: String = ""

    @Volatile private var lastHintedFrameRate: Float = -1f
    private val vkLoopRunning = AtomicBoolean(false)
    private val vkRenderSignal = Semaphore(0)
    private var vkRenderThread: Thread? = null

    fun resolveVkCacheDir(): String {
        if (!GrafxPrefs.coreConfigState.value.vkShaderCacheEnabled) return ""
        return File(activity.cacheDir, "vk_pipeline_cache").apply { mkdirs() }.absolutePath
    }

    fun refreshDisplayHz(): Float {
        val hz = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display?.refreshRate ?: 60f
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay?.refreshRate ?: 60f
            }
        }.getOrDefault(60f)
        displayRefreshHz = hz
        return hz
    }

    fun configureMaliVulkanEnvIfNeeded(driverPath: String) {
        if (driverPath.isBlank() || !GrafxPrefs.coreConfigState.value.maliCompatProfileAuto) return
        val matched = GrafxPrefs.getInstalledVulkanDrivers().firstOrNull { it.soPath == driverPath }
        val combined = buildString {
            append(driverPath)
            if (matched != null) {
                append(' ').append(matched.displayName).append(' ').append(matched.soFileName)
                append(' ').append(matched.sourceRepo.orEmpty()).append(' ').append(matched.assetFileName.orEmpty())
            }
        }.lowercase(Locale.ROOT)
        if (combined.contains("mali") || combined.contains("panvk") || combined.contains("panfrost")) {
            runCatching {
                Os.setenv("PAN_I_WANT_A_BROKEN_VULKAN_DRIVER", "1", true)
                Os.setenv("MESA_NO_ERROR", "1", true)
            }
        }
    }

    fun refreshTelemetryAsync(expectVulkan: Boolean) {
        scope.launch(Dispatchers.IO) {
            val tel = VulkanDriverRepository.readGraphicsTelemetry(activity)
            val vkLabel = tel.vulkanDeviceApi.ifBlank { tel.vulkanInstanceApi }.let { ver ->
                if (ver.isNotBlank()) "Vulkan $ver" else "Vulkan"
            }
            val glesLabel = if (tel.glesVersion.isNotBlank()) "GLES ${tel.glesVersion}" else "GLES"
            withContext(Dispatchers.Main) {
                activeBackendLabelState.value = if (useVulkanState.value || expectVulkan) vkLabel else glesLabel
            }
        }
    }

    fun resolveActiveViewport(surfaceW: Int, surfaceH: Int, isOpenGl: Boolean): IntArray {
        val sw = surfaceW.coerceAtLeast(1)
        val sh = surfaceH.coerceAtLeast(1)
        val snap = activeViewportSnapshot
        val leftF: Float
        val topF: Float
        val rightF: Float
        val bottomF: Float
        if (sw == activeContainerW && sh == activeContainerH && activeViewportRight > activeViewportLeft && activeViewportBottom > activeViewportTop) {
            leftF = activeViewportLeft; topF = activeViewportTop; rightF = activeViewportRight; bottomF = activeViewportBottom
        } else if (snap != null) {
            val profile = GrafxPrefs.getOverlayProfile(snap.system)
            val cfg = if (sw > sh) profile.landscapeScreen else profile.portraitScreen
            val (vw, vh) = getVideoSize()
            val rect = computeGameViewportRect(
                containerW = sw, containerH = sh, system = snap.system, skinId = snap.skinId,
                aspectMode = snap.aspectMode, nativeW = vw.coerceAtLeast(snap.nativeW),
                nativeH = vh.coerceAtLeast(snap.nativeH), customScreen = cfg,
                skinKey = snap.skinKey, statusTopSafePx = snap.statusTopSafePx, safeLeftPx = snap.safeLeftPx,
                safeRightPx = snap.safeRightPx, safeBottomPx = snap.safeBottomPx,
                reserveLandscapeSideRails = snap.reserveLandscapeSideRails, reserveTopHotkeyBar = snap.reserveTopHotkeyBar,
            )
            leftF = rect.left; topF = rect.top; rightF = rect.right; bottomF = rect.bottom
        } else {
            return intArrayOf(0, 0, sw, sh)
        }
        val left = leftF.roundToInt().coerceIn(0, (sw - 1).coerceAtLeast(0))
        val right = rightF.roundToInt().coerceIn(left + 1, sw)
        val top = topF.roundToInt().coerceIn(0, (sh - 1).coerceAtLeast(0))
        val bottom = bottomF.roundToInt().coerceIn(top + 1, sh)
        val vpW = (right - left).coerceAtLeast(1)
        val vpH = (bottom - top).coerceAtLeast(1)
        val vpY = if (isOpenGl) (sh - bottom).coerceIn(0, (sh - vpH).coerceAtLeast(0)) else top
        return intArrayOf(left, vpY, vpW, vpH)
    }

    fun createGlSurfaceView(): GLSurfaceView = GLSurfaceView(activity).apply {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        setRenderer(object : GLSurfaceView.Renderer {
            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                runCatching { NativeCore.nativeGlesSetCacheDir(activity.cacheDir.absolutePath) }
                NativeCore.nativeGlesInit(BUILTIN_GLES3_DISPLAY_SHADER)
                val preset = getPerGameOverrides().applyShaderPath(GrafxPrefs.getOverlayProfile(getActiveSystem()).retroArchShaderPath).ifBlank { null }
                if (getNativeHandle() != 0L) applyRetroArchShaderWithParams(preset)
                syncPostProcessConfig()
            }

            override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                glSurfaceW = width.coerceAtLeast(1)
                glSurfaceH = height.coerceAtLeast(1)
                NativeCore.nativeGlesResize(glSurfaceW, glSurfaceH)
                updateSurfaceFrameRateHint(GrafxPrefs.coreConfigState.value.frameGenerationEnabled)
                requestVideoRender()
            }

            override fun onDrawFrame(gl: GL10?) {
                if (getNativeHandle() == 0L) return
                val cfg = GrafxPrefs.coreConfigState.value
                val pg = getPerGameOverrides()
                val overlayProf = GrafxPrefs.getOverlayProfile(getActiveSystem())
                val vp = resolveActiveViewport(glSurfaceW, glSurfaceH, isOpenGl = true)
                coreLock.withLock {
                    val h = getNativeHandle()
                    if (h != 0L) {
                        NativeCore.nativeGlesSetRotation(activeRotationDeg)
                        NativeCore.nativeGlesRender(
                            h, vp[0], vp[1], vp[2], vp[3],
                            pg.applyFilter(overlayProf.shaderOverlay),
                            cfg.lcdGhosting.coerceIn(0, 100) / 100f,
                            if (cfg.colorCorrectionMode == NativeCore.CC_NONE) 0f else 1f,
                            false,
                            pg.applyAspect(cfg.aspectMode) == 1,
                        )
                    }
                }
            }
        })
        renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
    }

    fun createVulkanSurfaceView(): SurfaceView = SurfaceView(activity).apply {
        holder.addCallback(object : SurfaceHolder.Callback {
            private fun tryInitVulkanSurface(holder: SurfaceHolder, fallbackOnFail: Boolean) {
                val driverPath = GrafxPrefs.coreConfigState.value.customVulkanDriverPath.takeIf { it.isNotBlank() }
                if (driverPath != null) configureMaliVulkanEnvIfNeeded(driverPath)
                val cachePath = resolveVkCacheDir()
                val ok = vkLock.withLock {
                    runCatching { NativeCore.nativeVkSetCacheDir(cachePath) }
                    NativeCore.nativeVkInit(
                        holder.surface, driverPath, activity.applicationInfo.nativeLibraryDir,
                        cachePath.ifBlank { activity.cacheDir.absolutePath },
                    )
                }
                if (ok) {
                    vulkanReady.set(true)
                    activeBackendLabelState.value = "Vulkan"
                    val preset = getPerGameOverrides().applyShaderPath(GrafxPrefs.getOverlayProfile(getActiveSystem()).retroArchShaderPath).ifBlank { null }
                    if (getNativeHandle() != 0L) applyRetroArchShaderWithParams(preset)
                    syncPostProcessConfig()
                    startVulkanRenderLoop()
                    requestVideoRender()
                    refreshTelemetryAsync(true)
                } else if (fallbackOnFail) {
                    vulkanReady.set(false)
                    useVulkanState.value = false
                    activeBackendLabelState.value = "GLES"
                    glView?.let { gl -> gl.post { runCatching { gl.onResume() }; runCatching { gl.requestRender() } } }
                    showToast(activity.getString(R.string.toast_vulkan_fallback))
                    refreshTelemetryAsync(false)
                }
            }

            override fun surfaceCreated(holder: SurfaceHolder) {
                val frame = holder.surfaceFrame
                if (frame != null && frame.width() > 0 && frame.height() > 0) {
                    tryInitVulkanSurface(holder, fallbackOnFail = true)
                }
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                vkSurfaceW = width.coerceAtLeast(1)
                vkSurfaceH = height.coerceAtLeast(1)
                refreshDisplayHz()
                if (!vulkanReady.get() && useVulkanState.value && width > 0 && height > 0) {
                    tryInitVulkanSurface(holder, fallbackOnFail = true)
                }
                if (vulkanReady.get()) {
                    vkLock.withLock { NativeCore.nativeVkResize(vkSurfaceW, vkSurfaceH) }
                    updateSurfaceFrameRateHint(GrafxPrefs.coreConfigState.value.frameGenerationEnabled)
                    startVulkanRenderLoop()
                    requestVideoRender()
                }
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                stopVulkanRenderLoop()
                vulkanReady.set(false)
                vkLock.withLock { NativeCore.nativeVkDestroy() }
            }
        })
    }

    fun startVulkanRenderLoop() {
        if (!useVulkanState.value || !vulkanReady.get()) return
        if (!vkLoopRunning.compareAndSet(false, true)) return
        vkRenderSignal.drainPermits()
        vkRenderThread = Thread({
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DISPLAY)
            while (vkLoopRunning.get()) {
                val acquired = try {
                    vkRenderSignal.tryAcquire(50L, TimeUnit.MILLISECONDS)
                } catch (_: InterruptedException) {
                    break
                }
                if (!vkLoopRunning.get()) break
                if (acquired) {
                    vkRenderSignal.drainPermits()
                    renderVulkanFrameInternal()
                }
            }
        }, "StormGrafxVkRenderThread").apply { start() }
    }

    fun stopVulkanRenderLoop() {
        vkLoopRunning.set(false)
        vkRenderSignal.release()
        val t = vkRenderThread
        vkRenderThread = null
        if (t != null && t !== Thread.currentThread()) {
            t.interrupt()
            runCatching { t.join(1500L) }
        }
    }

    private fun renderVulkanFrameInternal() {
        val h = getNativeHandle()
        if (!vulkanReady.get() || h == 0L) return
        val overlayProf = GrafxPrefs.getOverlayProfile(getActiveSystem())
        val vp = resolveActiveViewport(vkSurfaceW, vkSurfaceH, isOpenGl = false)
        // GRAFX-031: Un-clamped displayMode preserves 7 (FILTER_FSR1) & 8 (FILTER_FSR3) on Vulkan!
        val displayMode = getPerGameOverrides().applyFilter(overlayProf.shaderOverlay)
        var fallbackNeeded = false
        vkLock.withLock {
            if (vulkanReady.get() && getNativeHandle() == h && h != 0L) {
                val ok = NativeCore.nativeVkRender(
                    h, vp[0], vp[1], vp[2], vp[3],
                    displayMode != NativeCore.FILTER_NONE,
                    displayMode,
                    activeRotationDeg,
                )
                if (!ok) {
                    if (vkRenderFailures.incrementAndGet() >= 45) {
                        fallbackNeeded = true
                        vulkanReady.set(false)
                        runCatching { NativeCore.nativeVkDestroy() }
                    }
                } else {
                    vkRenderFailures.set(0)
                }
            }
        }
        if (fallbackNeeded) {
            vkLoopRunning.set(false)
            activity.runOnUiThread {
                if (useVulkanState.value) {
                    useVulkanState.value = false
                    activeBackendLabelState.value = "GLES"
                    glView?.let { gl -> gl.post { runCatching { gl.onResume() }; runCatching { gl.requestRender() } } }
                    showToast(activity.getString(R.string.toast_vulkan_fallback))
                    refreshTelemetryAsync(false)
                }
            }
        }
    }

    fun requestVideoRender() {
        if (useVulkanState.value) {
            if (vulkanReady.get()) {
                if (!vkLoopRunning.get()) startVulkanRenderLoop()
                if (vkRenderSignal.availablePermits() == 0) vkRenderSignal.release()
            }
        } else {
            glView?.requestRender()
        }
    }

    fun updateSurfaceFrameRateHint(frameGenEnabled: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val baseRate = framePacer.getTargetFps().coerceIn(30f, 120f)
        val targetRate = if (frameGenEnabled) (baseRate * 2f).coerceAtMost(120f) else baseRate
        if (abs(lastHintedFrameRate - targetRate) < 0.05f) return
        activity.runOnUiThread {
            val activeSurface = if (useVulkanState.value) vkView?.holder?.surface else glView?.holder?.surface
            if (activeSurface != null && activeSurface.isValid) {
                runCatching {
                    activeSurface.setFrameRate(targetRate, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
                    lastHintedFrameRate = targetRate
                }
            }
        }
    }

    private fun isVulkanDeviceSupported(): Boolean {
        val pm = activity.packageManager
        return pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION) ||
            pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL) ||
            runCatching { NativeCore.nativeIsVulkanSupported() }.getOrDefault(false) ||
            File("/system/lib64/libvulkan.so").exists() ||
            File("/system/lib/libvulkan.so").exists() ||
            File("/vendor/lib64/libvulkan.so").exists()
    }

    fun syncBackendOnResume() {
        val resumeCfg = GrafxPrefs.coreConfigState.value
        val backendChanged = resumeCfg.graphicsBackend != activeGraphicsBackend
        val driverChanged = resumeCfg.customVulkanDriverPath != activeCustomDriverPath
        if (backendChanged || driverChanged) {
            activeGraphicsBackend = resumeCfg.graphicsBackend
            activeCustomDriverPath = resumeCfg.customVulkanDriverPath
            if (resumeCfg.graphicsBackend == 1) {
                if (!isVulkanDeviceSupported()) {
                    stopVulkanRenderLoop()
                    vulkanReady.set(false)
                    useVulkanState.value = false
                    activeBackendLabelState.value = "GLES"
                    glView?.let { gl -> gl.post { runCatching { gl.onResume() }; runCatching { gl.requestRender() } } }
                    showToast(activity.getString(R.string.toast_vulkan_fallback))
                    refreshTelemetryAsync(false)
                    return
                }
                if (resumeCfg.customVulkanDriverPath.isNotBlank()) {
                    configureMaliVulkanEnvIfNeeded(resumeCfg.customVulkanDriverPath)
                }
                if (!useVulkanState.value) {
                    glView?.onPause()
                    useVulkanState.value = true
                    activeBackendLabelState.value = "Vulkan"
                    refreshTelemetryAsync(true)
                } else if (driverChanged) {
                    val surface = vkView?.holder?.surface
                    if (surface != null && surface.isValid) {
                        stopVulkanRenderLoop()
                        val cachePath = resolveVkCacheDir()
                        val ok = vkLock.withLock {
                            NativeCore.nativeVkDestroy()
                            runCatching { NativeCore.nativeVkSetCacheDir(cachePath) }
                            NativeCore.nativeVkInit(
                                surface,
                                resumeCfg.customVulkanDriverPath,
                                activity.applicationInfo.nativeLibraryDir,
                                cachePath.ifBlank { activity.cacheDir.absolutePath },
                            )
                        }
                        vulkanReady.set(ok)
                        if (ok) {
                            vkLock.withLock {
                                NativeCore.nativeVkResize(
                                    vkView?.width?.coerceAtLeast(1) ?: 1,
                                    vkView?.height?.coerceAtLeast(1) ?: 1,
                                )
                            }
                            startVulkanRenderLoop()
                            requestVideoRender()
                            refreshTelemetryAsync(true)
                        } else {
                            useVulkanState.value = false
                            activeBackendLabelState.value = "GLES"
                            glView?.let { gl -> gl.post { runCatching { gl.onResume() }; runCatching { gl.requestRender() } } }
                            showToast(activity.getString(R.string.toast_vulkan_fallback))
                            refreshTelemetryAsync(false)
                        }
                    }
                }
            } else if (useVulkanState.value) {
                stopVulkanRenderLoop()
                vulkanReady.set(false)
                vkLock.withLock { NativeCore.nativeVkDestroy() }
                useVulkanState.value = false
                activeBackendLabelState.value = "GLES"
                refreshTelemetryAsync(false)
            }
        }
        if (useVulkanState.value && vulkanReady.get()) startVulkanRenderLoop()
        if (!useVulkanState.value) glView?.let { gl -> gl.post { runCatching { gl.onResume() } } }
    }

    fun signalShutdownNonBlocking() {
        vkLoopRunning.set(false)
        vkRenderSignal.release()
        vulkanReady.set(false)
    }

    fun destroyRenderersBeforeCore() {
        stopVulkanRenderLoop()
        vulkanReady.set(false)
        vkLock.withLock { runCatching { NativeCore.nativeVkDestroy() } }
        glView?.queueEvent { runCatching { NativeCore.nativeGlesDestroy() } }
    }
}
