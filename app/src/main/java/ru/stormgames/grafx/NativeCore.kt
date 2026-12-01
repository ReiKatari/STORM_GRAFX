package ru.stormgames.grafx

import androidx.annotation.Keep

@Keep
object NativeCore {
    const val PLATFORM_AUTO = 0
    const val PLATFORM_TG16 = 1
    const val PLATFORM_TGCD = 2
    const val PLATFORM_SGFX = 3
    const val PLATFORM_TURBOEXPRESS = 4
    const val PLATFORM_PCFX = 5
    const val PLATFORM_PC6001 = 6
    const val PLATFORM_PC6601 = 7
    const val PLATFORM_PC8001 = 8
    const val PLATFORM_PC8801 = 9
    const val PLATFORM_PC9801 = 10
    const val PLATFORM_PC9821 = 11

    const val CORE_AUTO = 0
    const val CORE_GEARGRAFX = 1
    const val CORE_BEETLE_PCE = 2
    const val CORE_BEETLE_PCFX = 3
    const val CORE_PC6001VX = 4
    const val CORE_QUASI88 = 5
    const val CORE_NP2KAI = 6

    const val KEY_I = 1 shl 0
    const val KEY_II = 1 shl 1
    const val KEY_SELECT = 1 shl 2
    const val KEY_RUN = 1 shl 3
    const val KEY_UP = 1 shl 4
    const val KEY_RIGHT = 1 shl 5
    const val KEY_DOWN = 1 shl 6
    const val KEY_LEFT = 1 shl 7
    const val KEY_III = 1 shl 8
    const val KEY_IV = 1 shl 9
    const val KEY_V = 1 shl 10
    const val KEY_VI = 1 shl 11
    const val KEY_MODE = 1 shl 12

    // NEC computer scancodes matching storm_grafx_core.h
    const val NEC_KEY_NONE = 0
    const val NEC_KEY_ESC = 1
    const val NEC_KEY_RETURN = 2
    const val NEC_KEY_SPACE = 3
    const val NEC_KEY_BACKSPACE = 4
    const val NEC_KEY_TAB = 5
    const val NEC_KEY_SHIFT = 6
    const val NEC_KEY_CTRL = 7
    const val NEC_KEY_GRAPH = 8
    const val NEC_KEY_STOP = 9
    const val NEC_KEY_KANA = 10
    const val NEC_KEY_UP = 11
    const val NEC_KEY_DOWN = 12
    const val NEC_KEY_LEFT = 13
    const val NEC_KEY_RIGHT = 14
    const val NEC_KEY_F1 = 15
    const val NEC_KEY_F2 = 16
    const val NEC_KEY_F3 = 17
    const val NEC_KEY_F4 = 18
    const val NEC_KEY_F5 = 19
    const val NEC_KEY_F6 = 20
    const val NEC_KEY_F7 = 21
    const val NEC_KEY_F8 = 22
    const val NEC_KEY_F9 = 23
    const val NEC_KEY_F10 = 24
    const val NEC_KEY_DEL = 25
    const val NEC_KEY_INS = 26
    const val NEC_KEY_HOME_CLR = 27
    const val NEC_KEY_HELP = 28
    const val NEC_KEY_ASCII_BASE = 0x100

    const val CC_NONE = 0
    const val CC_NATIVE_CRT = 1
    const val CC_TURBO_EXPRESS_LCD = 2
    const val CC_PC98_AMBER = 3
    const val CC_PC98_GREEN = 4

    const val FILTER_NONE = 0
    const val FILTER_SCANLINES = 1
    const val FILTER_CRT_SHADOW = 2
    const val FILTER_SHARP_LCD = 3
    const val FILTER_SMOOTH_BILINEAR = 4

    const val UPSCALE_NONE = 0
    const val UPSCALE_EPX_2X = 1
    const val UPSCALE_SCALE3X = 2
    const val UPSCALE_XBRZ_2X = 3
    const val UPSCALE_XBRZ_3X = 4
    const val UPSCALE_XBRZ_4X = 5
    const val UPSCALE_FSR1_EASU = 6
    const val UPSCALE_FSR3_SHARP = 7

    const val HIGHPASS_NONE = 0
    const val HIGHPASS_ACCURATE = 1
    const val HIGHPASS_STRONG = 2

    const val INTERP_NEAREST = 0
    const val INTERP_LINEAR = 1
    const val INTERP_HERMITE = 2

    const val COMPILER_INTERPRETER = 0
    const val COMPILER_FAST_DISPATCH = 1
    const val COMPILER_SUPERBLOCK = 2
    const val COMPILER_NATIVE_JIT = 3

    init {
        System.loadLibrary("storm_grafx_core")
    }

    @JvmStatic external fun nativeVersion(): String
    @JvmStatic external fun nativeCreate(): Long
    @JvmStatic external fun nativeDestroy(handle: Long)
    @JvmStatic external fun nativeReset(handle: Long)

    @JvmStatic external fun nativeInspectRomFile(path: String, platformHint: Int): String?
    @JvmStatic external fun nativeInspectRomBuffer(data: ByteArray, virtualName: String, platformHint: Int): String?

    @JvmStatic external fun nativeLoadRomFile(handle: Long, path: String, preferredCore: Int, platformHint: Int): Int
    @JvmStatic external fun nativeLoadRomBuffer(handle: Long, data: ByteArray, virtualName: String, preferredCore: Int, platformHint: Int): Int
    @JvmStatic external fun nativeUnloadRom(handle: Long)
    @JvmStatic external fun nativeGetRomInfo(handle: Long): String?
    @JvmStatic external fun nativeApplyPatchFile(romPath: String, patchPath: String, outPath: String): Int

    @JvmStatic external fun nativeSetConfig(
        handle: Long,
        preferredCorePce: Int,
        preferredPlatformHint: Int,
        enableStormCompiler: Boolean,
        stormCompilerMode: Int,
        stormCompilerCacheMb: Int,
        sixButtonPad: Boolean,
        arcadeCardEnabled: Boolean,
        colorCorrectionMode: Int,
        lcdGhosting: Int,
        videoFilter: Int,
        audioHighpassMode: Int,
        audioInterpMode: Int,
        masterVolume: Float,
        runAheadFrames: Int,
        rewindEnabled: Boolean,
        rewindBufferMb: Int,
        rewindInterval: Int,
        dynamicRateControl: Boolean,
        drcMaxSkew: Float,
        pc88Model: Int,
        pc98CpuClockMhz: Int,
        biosDir: String?,
        saveDir: String?,
    ): Int

    @JvmStatic external fun nativeSetKeys(handle: Long, keyMask: Int)
    @JvmStatic external fun nativeSetKeysPort(handle: Long, port: Int, keyMask: Int)
    @JvmStatic external fun nativeSendKey(handle: Long, necScancode: Int, pressed: Boolean)
    @JvmStatic external fun nativeSendMouse(handle: Long, dx: Int, dy: Int, buttons: Int)
    @JvmStatic external fun nativeSwapMedia(handle: Long, slot: Int, path: String?): Int

    @JvmStatic external fun nativeRunFrame(handle: Long): Int
    @JvmStatic external fun nativeSetFastForward(handle: Long, multiplier: Float)
    @JvmStatic external fun nativeGetVideoInfo(handle: Long): IntArray
    @JvmStatic external fun nativeCopyFrame(handle: Long, dstPixels: IntArray): Int
    @JvmStatic external fun nativeRewindStep(handle: Long): Int
    @JvmStatic external fun nativeRewindAvailableFrames(handle: Long): Int

    @JvmStatic external fun nativeCheckBios(platform: Int, biosDir: String?): String
    @JvmStatic external fun nativeGetLastError(handle: Long): String
    @JvmStatic external fun nativeGetCompilerStats(handle: Long): String

    @JvmStatic external fun nativeSaveStateFile(handle: Long, path: String): Int
    @JvmStatic external fun nativeLoadStateFile(handle: Long, path: String): Int
    @JvmStatic external fun nativeSaveSramFile(handle: Long, path: String): Int
    @JvmStatic external fun nativeLoadSramFile(handle: Long, path: String): Int
    @JvmStatic external fun nativeIsSramDirty(handle: Long): Boolean

    @JvmStatic external fun nativeCheatsClear(handle: Long)
    @JvmStatic external fun nativeCheatAdd(handle: Long, code: String): Int
    @JvmStatic external fun nativeReadMemory(handle: Long, addr: Int): Int
    @JvmStatic external fun nativeWriteMemory(handle: Long, addr: Int, value: Int): Int
    @JvmStatic external fun nativeMemSearchReset(handle: Long, valueSize: Int, compareMode: Int, signedCmp: Boolean, targetValue: Long): Int
    @JvmStatic external fun nativeMemSearchFilter(handle: Long, compareMode: Int, targetValue: Long): Int
    @JvmStatic external fun nativeMemSearchGetResults(handle: Long, maxResults: Int): LongArray?
    @JvmStatic external fun nativeComputeRaHash(path: String, platform: Int): String?
    @JvmStatic external fun nativeComputeRaHashBuffer(data: ByteArray, platform: Int): String?

    @JvmStatic external fun nativeAudioStart(handle: Long): Int
    @JvmStatic external fun nativeAudioStop()
    @JvmStatic external fun nativeAudioPause(paused: Boolean)

    @JvmStatic external fun nativeGlesInit(): Int
    @JvmStatic external fun nativeGlesResize(width: Int, height: Int)
    @JvmStatic external fun nativeGlesRender(handle: Long, aspectMode: Int, rotationDeg: Int, filterMode: Int, colorMode: Int)
    @JvmStatic external fun nativeGlesDestroy()

    @JvmStatic external fun nativeVkInit(surface: android.view.Surface, driverPath: String?): Int
    @JvmStatic external fun nativeVkResize(width: Int, height: Int)
    @JvmStatic external fun nativeVkRender(handle: Long, aspectMode: Int, rotationDeg: Int, filterMode: Int, colorMode: Int): Int
    @JvmStatic external fun nativeVkDestroy()

    @JvmStatic external fun nativeSetUpscale(handle: Long, upscaleMode: Int, resScale: Int, fsrSharpness: Float)
    @JvmStatic external fun nativeSetPerformance(handle: Long, cpuOverclockPct: Int, frameSkip: Int)
    @JvmStatic external fun nativeIsLibrashaderAvailable(): Boolean
    @JvmStatic external fun nativeGetLibrashaderStatus(): String
    @JvmStatic external fun nativeSetRetroArchShader(handle: Long, presetPath: String?): Int
    @JvmStatic external fun nativeIsVulkanSupported(): Boolean
    @JvmStatic external fun nativeGetVulkanDeviceName(): String
    @JvmStatic external fun nativeGetVulkanInfo(): String
    @JvmStatic external fun nativeGetVulkanTelemetry(): String
    @JvmStatic external fun nativeGetGlesVersion(): String
    @JvmStatic external fun nativeSetPostProcess(handle: Long, upscaleMode: Int, fsrSharpness: Float, fsrQualityMode: Int, frameGenEnabled: Boolean)
    @JvmStatic external fun nativeSetFrameGenAlpha(alpha: Float)
    @JvmStatic external fun nativeSetDepth3d(handle: Long, depth3dMode: Int, strength: Float)
    @JvmStatic external fun nativeSetDepth3dTilt(tiltX: Float, tiltY: Float)
    @JvmStatic external fun nativeSetOptimizationProfile(handle: Long, profile: Int)

    // RetroAchievements
    @JvmStatic external fun setHardcoreMode(enabled: Boolean)
    @JvmStatic external fun isHardcoreMode(): Boolean
    @JvmStatic external fun raGetLoadedRomHash(handle: Long): String?
    @JvmStatic external fun raReset(handle: Long)
    @JvmStatic external fun raClearAll(handle: Long)
    @JvmStatic external fun raActivateAchievement(handle: Long, id: Int, memAddr: String): Boolean
    @JvmStatic external fun raDeactivateAchievement(handle: Long, id: Int)
    @JvmStatic external fun raActivateLeaderboard(handle: Long, id: Int, memAddr: String): Boolean
    @JvmStatic external fun raDeactivateLeaderboard(handle: Long, id: Int)
    @JvmStatic external fun raActivateRichPresence(handle: Long, script: String): Boolean
    @JvmStatic external fun raPollEvent(handle: Long): String?
    @JvmStatic external fun raGetRichPresence(handle: Long): String?
    @JvmStatic external fun raGetAchievementMeasured(handle: Long, id: Int): String?
    @JvmStatic external fun raGetAchievementState(handle: Long, id: Int): Int
    @JvmStatic external fun raSerializeProgress(handle: Long): ByteArray?
    @JvmStatic external fun raDeserializeProgress(handle: Long, data: ByteArray?): Int
    @JvmStatic external fun raBuildLoginRequest(username: String, password: String?, token: String?): String?
    @JvmStatic external fun raBuildStartSessionRequest(username: String, token: String, gameHash: String): String?
    @JvmStatic external fun raBuildAwardRequest(username: String, token: String, achievementId: Int, hardcore: Boolean, gameHash: String): String?
    @JvmStatic external fun raBuildLboardRequest(username: String, token: String, lboardId: Int, value: Int, hardcore: Boolean, gameHash: String): String?
    @JvmStatic external fun raBuildPingRequest(username: String, token: String, gameHash: String, richPresence: String?): String?
}
