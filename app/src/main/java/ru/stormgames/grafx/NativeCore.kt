package ru.stormgames.grafx

import androidx.annotation.Keep

@Keep
object NativeCore {
    // Platforms matching core/include/storm_grafx_core.h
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
    const val PLATFORM_PC_ENGINE = 12
    const val PLATFORM_PC_ENGINE_CD = 13

    // Core backends
    const val CORE_AUTO = 0
    const val CORE_GEARGRAFX = 1
    const val CORE_BEETLE_PCE = 2
    const val CORE_BEETLE_PCFX = 3
    const val CORE_PC6001VX = 4
    const val CORE_QUASI88 = 5
    const val CORE_NP2KAI = 6

    // Pad bitmask matching STORM_KEY_* in storm_grafx_core.h
    const val KEY_UP = 1 shl 0
    const val KEY_DOWN = 1 shl 1
    const val KEY_LEFT = 1 shl 2
    const val KEY_RIGHT = 1 shl 3
    const val KEY_I = 1 shl 4
    const val KEY_II = 1 shl 5
    const val KEY_III = 1 shl 6
    const val KEY_IV = 1 shl 7
    const val KEY_V = 1 shl 8
    const val KEY_VI = 1 shl 9
    const val KEY_RUN = 1 shl 10
    const val KEY_SELECT = 1 shl 11
    const val KEY_MODE = 1 shl 12
    const val KEY_MODE_A = 1 shl 12
    const val KEY_MODE_B = 1 shl 13
    const val KEY_TURBO_I = 1 shl 14
    const val KEY_TURBO_II = 1 shl 15
    const val KEY_TURBO_I_MED = 1 shl 16
    const val KEY_TURBO_II_MED = 1 shl 17

    // 3-position NEC Turbo switch levels matching STORM_TURBO_*
    const val TURBO_OFF = 0
    const val TURBO_MED = 1
    const val TURBO_HIGH = 2

    // NEC computer scancodes matching STORM_NEC_KEY_* in storm_grafx_core.h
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
    const val NEC_KEY_HELP = 10
    const val NEC_KEY_KANA = 11
    const val NEC_KEY_UP = 12
    const val NEC_KEY_DOWN = 13
    const val NEC_KEY_LEFT = 14
    const val NEC_KEY_RIGHT = 15
    const val NEC_KEY_F1 = 20
    const val NEC_KEY_F2 = 21
    const val NEC_KEY_F3 = 22
    const val NEC_KEY_F4 = 23
    const val NEC_KEY_F5 = 24
    const val NEC_KEY_F6 = 25
    const val NEC_KEY_F7 = 26
    const val NEC_KEY_F8 = 27
    const val NEC_KEY_F9 = 28
    const val NEC_KEY_F10 = 29
    const val NEC_KEY_DEL = 30
    const val NEC_KEY_INS = 31
    const val NEC_KEY_HOME_CLR = 32
    const val NEC_KEY_ROLL_UP = 33
    const val NEC_KEY_ROLL_DOWN = 34
    const val NEC_KEY_COPY = 35
    const val NEC_KEY_XFER = 36
    const val NEC_KEY_NFER = 37
    const val NEC_KEY_CAPS = 38
    const val NEC_KEY_XF1 = 39
    const val NEC_KEY_XF2 = 40
    const val NEC_KEY_XF3 = 41
    const val NEC_KEY_XF4 = 42
    const val NEC_KEY_XF5 = 43
    const val NEC_KEY_KP_0 = 44
    const val NEC_KEY_KP_1 = 45
    const val NEC_KEY_KP_2 = 46
    const val NEC_KEY_KP_3 = 47
    const val NEC_KEY_KP_4 = 48
    const val NEC_KEY_KP_5 = 49
    const val NEC_KEY_KP_6 = 50
    const val NEC_KEY_KP_7 = 51
    const val NEC_KEY_KP_8 = 52
    const val NEC_KEY_KP_9 = 53
    const val NEC_KEY_KP_ENTER = 54
    const val NEC_KEY_KP_PLUS = 55
    const val NEC_KEY_KP_MINUS = 56
    const val NEC_KEY_KP_MUL = 57
    const val NEC_KEY_KP_DIV = 58
    const val NEC_KEY_KP_DOT = 59
    const val NEC_KEY_ASCII_BASE = 0x100

    // Pixel formats matching STORM_PIXEL_FORMAT_*
    const val PIXEL_FORMAT_RGBA8888 = 0
    const val PIXEL_FORMAT_BGRA8888 = 1

    // Color correction profiles matching STORM_COLOR_CORRECTION_* (1:1 aligned)
    const val CC_NONE = 0
    const val CC_NATIVE_CRT = 1
    const val CC_PCE_RGB = 1
    const val CC_TG16_COMPOSITE = 2
    const val CC_TURBO_EXPRESS_LCD = 3
    const val CC_PC98_CRT = 4
    const val CC_PC98_GREEN = 5
    const val CC_PC6001_GREEN = 5
    const val CC_MODERN_BOOST = 6
    const val CC_PC98_AMBER = 7

    // Video filters matching STORM_VIDEO_FILTER_*
    const val FILTER_NONE = 0
    const val FILTER_SMOOTH_BILINEAR = 1
    const val FILTER_SCANLINES = 2
    const val FILTER_SHARP_LCD = 3
    const val FILTER_CRT_SHADOW = 4
    const val FILTER_XBRZ_LITE = 5
    const val FILTER_SHARP_BILINEAR = 6
    const val FILTER_FSR1 = 7
    const val FILTER_FSR3 = 8

    // CPU upscaling + GPU FSR modes matching STORM_UPSCALE_* (1:1 aligned)
    const val UPSCALE_NONE = 0
    const val UPSCALE_XBRZ = 1
    const val UPSCALE_EPX_2X = 2
    const val UPSCALE_MMPX = 3
    const val UPSCALE_LCD_HD = 4
    const val UPSCALE_CRT_HD = 5
    const val UPSCALE_SCALE3X = 6
    const val UPSCALE_XBRZ_2X = 7
    const val UPSCALE_XBRZ_3X = 8
    const val UPSCALE_XBRZ_4X = 9
    const val UPSCALE_FSR1_EASU = 10
    const val UPSCALE_FSR3_SHARP = 11

    // FSR quality presets (aligned 1:1 with STORM DS / STORM GRAFX)
    const val FSR_QUALITY_NATIVE = 0
    const val FSR_QUALITY_SUPER_QUALITY = 1
    const val FSR_QUALITY_ULTRA = 1
    const val FSR_QUALITY_QUALITY = 2
    const val FSR_QUALITY_BALANCED = 3
    const val FSR_QUALITY_PERFORMANCE = 4
    const val FSR_QUALITY_ULTRA_PERFORMANCE = 5

    // Optimization profiles
    const val OPT_LITE = 0
    const val OPT_BALANCED = 1
    const val OPT_PERFORMANCE = 2
    const val OPT_HIGH_ACCURACY = 3

    // Audio DSP
    const val HIGHPASS_NONE = 0
    const val HIGHPASS_ACCURATE = 1
    const val HIGHPASS_STRONG = 2

    const val INTERP_NEAREST = 0
    const val INTERP_LINEAR = 1
    const val INTERP_HERMITE = 2

    // STORM COMPILER unified 5-profile modes
    const val COMPILER_COMPATIBILITY = 0
    const val COMPILER_BALANCED = 1
    const val COMPILER_PERFORMANCE = 2
    const val COMPILER_ULTRA = 3
    const val COMPILER_AUTO = 4

    // Compatibility aliases
    const val COMPILER_INTERPRETER = COMPILER_COMPATIBILITY
    const val COMPILER_FAST_DISPATCH = COMPILER_BALANCED
    const val COMPILER_SUPERBLOCK = COMPILER_PERFORMANCE
    const val COMPILER_NATIVE_JIT = COMPILER_ULTRA

    fun stormCompilerProfileFromMode(mode: Int): String = when (mode) {
        COMPILER_COMPATIBILITY -> "compatibility"
        COMPILER_BALANCED -> "balanced"
        COMPILER_PERFORMANCE -> "performance"
        COMPILER_ULTRA -> "ultra"
        else -> "auto"
    }

    fun stormCompilerModeFromProfile(profile: String?): Int = when (profile?.trim()?.lowercase()) {
        "compatibility", "interpreter", "safe" -> COMPILER_COMPATIBILITY
        "balanced", "fast_dispatch" -> COMPILER_BALANCED
        "performance", "superblock", "turbo" -> COMPILER_PERFORMANCE
        "ultra", "native_jit", "max" -> COMPILER_ULTRA
        else -> COMPILER_AUTO
    }

    // Memory regions matching STORM_MEM_*
    const val MEM_CART_ROM = 0
    const val MEM_CART_RAM = 1
    const val MEM_WRAM = 2
    const val MEM_VRAM = 3
    const val MEM_IO = 4
    const val MEM_SYSTEM_BUS = 5

    // RAM Cheat Finder operators matching STORM_SEARCH_*
    const val SEARCH_EQ = 0
    const val SEARCH_NEQ = 1
    const val SEARCH_GT = 2
    const val SEARCH_LT = 3
    const val SEARCH_CHANGED = 4
    const val SEARCH_UNCHANGED = 5
    const val SEARCH_INCREASED = 6
    const val SEARCH_DECREASED = 7

    // Hardware capability flags matching STORM_HW_*
    const val HW_CDROM = 1 shl 0
    const val HW_SUPERGRAFX = 1 shl 1
    const val HW_SIX_BUTTON = 1 shl 2
    const val HW_ARCADE_CARD = 1 shl 3
    const val HW_KEYBOARD = 1 shl 4
    const val HW_MOUSE = 1 shl 5
    const val HW_FLOPPY = 1 shl 6
    const val HW_TAPE = 1 shl 7
    const val HW_BIOS_REQ = 1 shl 8

    // RA events matching STORM_RA_EVENT_*
    const val RA_EVENT_NONE = 0
    const val RA_EVENT_ACH_TRIGGERED = 1
    const val RA_EVENT_ACH_PRIMED = 2
    const val RA_EVENT_ACH_UNPRIMED = 3
    const val RA_EVENT_ACH_MEASURED = 4
    const val RA_EVENT_LBOARD_STARTED = 5
    const val RA_EVENT_LBOARD_UPDATED = 6
    const val RA_EVENT_LBOARD_CANCELED = 7
    const val RA_EVENT_LBOARD_TRIGGERED = 8
    const val RA_EVENT_ACH_RESET = 9

    data class ParsedRomInfo(
        val platform: Int,
        val title: String,
        val gameCode: String,
        val maker: String,
        val region: String,
        val crc32: Long,
        val md5: String,
        val romSize: Long,
        val hwFlags: Int,
        val activeCore: String,
    )

    fun parseRomInfo(raw: String?): ParsedRomInfo? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split('\t')
        if (parts.size < 8) return null
        val plat = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: return null
        val title = parts.getOrNull(1)?.trim().orEmpty()
        val gameCode = parts.getOrNull(2)?.trim().orEmpty()
        val maker = parts.getOrNull(3)?.trim().orEmpty()
        val region = parts.getOrNull(4)?.trim().orEmpty()
        val crc32 = parts.getOrNull(5)?.trim()?.toLongOrNull() ?: 0L
        val md5 = parts.getOrNull(6)?.trim().orEmpty()
        val romSize = parts.getOrNull(7)?.trim()?.toLongOrNull() ?: 0L
        val hwFlags = parts.getOrNull(8)?.trim()?.toLongOrNull()?.toInt() ?: 0
        val activeCore = parts.getOrNull(9)?.trim().orEmpty()
        return ParsedRomInfo(plat, title, gameCode, maker, region, crc32, md5, romSize, hwFlags, activeCore)
    }

    val isNativeLoaded: Boolean = try {
        System.loadLibrary("storm_grafx_core")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    @JvmStatic external fun nativeVersion(): String
    @JvmStatic external fun nativeCreate(): Long
    @JvmStatic external fun nativeDestroy(handle: Long)
    @JvmStatic external fun nativeReset(handle: Long)

    @JvmStatic external fun nativeInspectRomFile(path: String, platformHint: Int): String?
    @JvmStatic external fun nativeInspectRomBuffer(data: ByteArray, virtualName: String, platformHint: Int): String?

    @JvmStatic external fun nativeLoadRomFile(handle: Long, path: String): Int
    @JvmStatic external fun nativeLoadRomBuffer(handle: Long, data: ByteArray, virtualName: String): Int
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
    @JvmStatic external fun nativeSetAnalog(handle: Long, lx: Int, ly: Int, rx: Int, ry: Int)
    @JvmStatic external fun nativeSetMouseEnabled(handle: Long, enabled: Boolean)
    @JvmStatic external fun nativeSendKey(handle: Long, necScancode: Int, pressed: Boolean)
    @JvmStatic external fun nativeSendMouse(handle: Long, dx: Int, dy: Int, buttons: Int)

    private val inputLock = Any()

    @JvmStatic
    fun setAnalogInput(handle: Long, lx: Int, ly: Int, rx: Int, ry: Int) {
        if (!isNativeLoaded || handle == 0L) return
        synchronized(inputLock) {
            nativeSetAnalog(
                handle,
                lx.coerceIn(-32768, 32767),
                ly.coerceIn(-32768, 32767),
                rx.coerceIn(-32768, 32767),
                ry.coerceIn(-32768, 32767),
            )
        }
    }

    @JvmStatic
    fun setMouseEnabled(handle: Long, enabled: Boolean) {
        if (!isNativeLoaded || handle == 0L) return
        synchronized(inputLock) {
            nativeSetMouseEnabled(handle, enabled)
        }
    }
    @JvmStatic external fun nativeSwapMedia(handle: Long, slot: Int, path: String?): Int

    @JvmStatic external fun nativeRunFrame(handle: Long): Int
    @JvmStatic external fun nativeSetFastForward(handle: Long, multiplier: Float)
    @JvmStatic external fun nativeSetFastForwardMute(handle: Long, mute: Boolean)
    @JvmStatic external fun nativeSetRewindActive(handle: Long, active: Boolean)
    @JvmStatic external fun nativeGetTargetFps(handle: Long): Float
    @JvmStatic external fun nativeGetVideoInfo(handle: Long, outWH: IntArray): Float
    @JvmStatic external fun nativeCopyFrame(handle: Long, dstPixels: IntArray, dstStridePx: Int, pixelFormat: Int): Int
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
    @JvmStatic external fun nativeCheatAdd(handle: Long, name: String, code: String, enabled: Boolean): Int
    @JvmStatic external fun nativeReadMemory(handle: Long, region: Int, addr: Int, dst: ByteArray): Int
    @JvmStatic external fun nativeWriteMemory(handle: Long, region: Int, addr: Int, value: Int, sizeBytes: Int): Int
    @JvmStatic external fun nativeMemSearchReset(handle: Long, region: Int, valueSize: Int): Int
    @JvmStatic external fun nativeMemSearchFilter(handle: Long, cmpOp: Int, targetValue: Int): Int
    @JvmStatic external fun nativeMemSearchGetResults(handle: Long, outAddrs: IntArray, outVals: IntArray): Int
    @JvmStatic external fun nativeComputeRaHash(path: String, platform: Int): String?
    @JvmStatic external fun nativeComputeRaHashBuffer(data: ByteArray, platform: Int): String?

    @JvmStatic external fun nativeAudioStart(handle: Long): Boolean
    @JvmStatic external fun nativeAudioStartWithConfig(handle: Long, sampleRate: Int, latencyMs: Int): Boolean
    @JvmStatic external fun nativeSetAudioStereoPanorama(handle: Long, level: Int)
    @JvmStatic external fun nativeAudioStop()
    @JvmStatic external fun nativeAudioPause(paused: Boolean)
    @JvmStatic external fun nativeSetTurboSpeed(handle: Long, port: Int, speedI: Int, speedII: Int)
    @JvmStatic external fun nativeSetPc98KeyboardLayout(handle: Long, layoutUs: Int)

    @JvmStatic external fun nativeGlesSetCacheDir(cacheDir: String)
    @JvmStatic external fun nativeGlesInit(shaderSource: String): Boolean
    @JvmStatic external fun nativeGlesResize(width: Int, height: Int)
    @JvmStatic external fun nativeGlesRender(
        handle: Long,
        vpX: Int,
        vpY: Int,
        vpW: Int,
        vpH: Int,
        displayMode: Int,
        ghosting: Float,
        ccStrength: Float,
        isGrayscale: Boolean,
        integerScaling: Boolean,
    )
    @JvmStatic external fun nativeGlesSetRotation(rotDeg: Int)
    @JvmStatic external fun nativeGlesDestroy()

    @JvmStatic external fun nativeVkSetCacheDir(cacheDir: String)
    @JvmStatic external fun nativeVkInit(
        surface: android.view.Surface,
        driverPath: String?,
        nativeLibDir: String?,
        tmpDir: String?,
    ): Boolean
    @JvmStatic external fun nativeVkResize(width: Int, height: Int)
    @JvmStatic external fun nativeVkRender(
        handle: Long,
        vpX: Int,
        vpY: Int,
        vpW: Int,
        vpH: Int,
        linearFilter: Boolean,
        displayMode: Int,
        rotDeg: Int,
    ): Boolean
    @JvmStatic external fun nativeVkDestroy()

    @JvmStatic external fun nativeSetUpscale(handle: Long, scale: Int, mode: Int)
    @JvmStatic external fun nativeSetPerformance(handle: Long, cpuOverclockPct: Int, frameSkip: Int)
    @JvmStatic external fun nativeIsLibrashaderAvailable(): Boolean
    @JvmStatic external fun nativeGetLibrashaderStatus(): String
    @JvmStatic external fun nativeSetRetroArchShader(presetPath: String?)
    @JvmStatic external fun nativeSetRetroArchShaderParam(name: String, value: Float)
    @JvmStatic external fun nativeClearRetroArchShaderParams()
    @JvmStatic external fun nativeReloadRetroArchShader()
    @JvmStatic external fun nativeIsVulkanSupported(): Boolean
    @JvmStatic external fun nativeGetVulkanDeviceName(): String
    @JvmStatic external fun nativeGetVulkanInfo(): String
    @JvmStatic external fun nativeGetVulkanInfoWithDriver(customDriverPath: String, nativeLibDir: String, tmpDir: String): String
    @JvmStatic external fun nativeGetVulkanTelemetry(): String
    @JvmStatic external fun nativeGetGlesVersion(): String
    @JvmStatic external fun nativeSetPostProcess(
        fsrMode: Int,
        rcasSharpness: Float,
        fsrQuality: Int,
        frameGenEnabled: Boolean,
    )
    @JvmStatic external fun nativeSetFrameGenAlpha(alpha: Float)
    @JvmStatic external fun nativeSetDepth3d(mode: Int, strength: Float)
    @JvmStatic external fun nativeSetDepth3dTilt(tiltX: Float, tiltY: Float)
    @JvmStatic external fun nativeSetOptimizationProfile(handle: Long, profile: Int)

    // RetroAchievements
    @JvmStatic external fun setHardcoreMode(handle: Long, enabled: Boolean): Int
    @JvmStatic external fun isHardcoreMode(handle: Long): Boolean
    @JvmStatic external fun raGetLoadedRomHash(handle: Long): String?
    @JvmStatic external fun raReset(handle: Long)
    @JvmStatic external fun raClearAll(handle: Long)
    @JvmStatic external fun raActivateAchievement(handle: Long, id: Int, memAddr: String): Int
    @JvmStatic external fun raDeactivateAchievement(handle: Long, id: Int)
    @JvmStatic external fun raActivateLeaderboard(handle: Long, id: Int, memAddr: String, format: String): Int
    @JvmStatic external fun raDeactivateLeaderboard(handle: Long, id: Int)
    @JvmStatic external fun raActivateRichPresence(handle: Long, script: String): Int
    @JvmStatic external fun raPollEvent(handle: Long): String?
    @JvmStatic external fun raGetRichPresence(handle: Long): String?
    @JvmStatic external fun raGetAchievementMeasured(handle: Long, id: Int): LongArray?
    @JvmStatic external fun raGetAchievementState(handle: Long, id: Int): Int
    @JvmStatic external fun raSerializeProgress(handle: Long): ByteArray?
    @JvmStatic external fun raDeserializeProgress(handle: Long, data: ByteArray?): Int
    @JvmStatic external fun raBuildLoginRequest(username: String, password: String?, apiToken: String?): Array<String>?
    @JvmStatic external fun raBuildStartSessionRequest(
        username: String,
        apiToken: String,
        gameId: Int,
        gameHash: String,
        hardcore: Boolean,
    ): Array<String>?
    @JvmStatic external fun raBuildAwardRequest(
        username: String,
        apiToken: String,
        achievementId: Int,
        hardcore: Boolean,
        gameHash: String,
    ): Array<String>?
    @JvmStatic external fun raBuildLboardRequest(
        username: String,
        apiToken: String,
        lboardId: Int,
        score: Int,
        gameHash: String,
    ): Array<String>?
    @JvmStatic external fun raBuildPingRequest(
        username: String,
        apiToken: String,
        gameId: Int,
        richPresence: String?,
        gameHash: String,
        hardcore: Boolean,
    ): Array<String>?

    // Step 1.3 Part B: Unified Netplay (Local / LAN / Internet / Local-over-Internet)
    const val NETPLAY_MODE_NONE = 0
    const val NETPLAY_MODE_LOCAL = 1
    const val NETPLAY_MODE_LAN_HOST = 2
    const val NETPLAY_MODE_LAN_CLIENT = 3
    const val NETPLAY_MODE_INTERNET_HOST = 4
    const val NETPLAY_MODE_INTERNET_CLIENT = 5
    const val NETPLAY_MODE_LOCAL_NET_HOST = 6
    const val NETPLAY_MODE_LOCAL_NET_CLIENT = 7

    @JvmStatic external fun nativeNetplayStartLocal(handle: Long, gameTitle: String): Int
    @JvmStatic external fun nativeNetplayStartLanHost(handle: Long, gameTitle: String, roomName: String, tcpPort: Int): Int
    @JvmStatic external fun nativeNetplayStartLanClient(handle: Long, hostIp: String, tcpPort: Int): Int
    @JvmStatic external fun nativeNetplayStartInternet(handle: Long, mode: Int, roomCode: String, playerSlot: Int, gameTitle: String): Int
    @JvmStatic external fun nativeNetplayDiscoverLan(timeoutMs: Int): Array<String>?
    @JvmStatic external fun nativeNetplayPushRelayPacket(handle: Long, frame: Int, channel: Int, playerSlot: Int, flags: Int, payload: ByteArray?): Int
    @JvmStatic external fun nativeNetplayGetStatus(handle: Long): String?
    @JvmStatic external fun nativeNetplayStop(handle: Long)
    @JvmStatic external fun nativeNetplayDrainOutbound(handle: Long): Array<String>?
    @JvmStatic external fun nativeNetplaySetRelayInfo(handle: Long, playerCount: Int, pingMs: Int): Int

    data class NetplayStatusInfo(
        val mode: Int = NETPLAY_MODE_NONE,
        val active: Boolean = false,
        val connected: Boolean = false,
        val playerSlot: Int = 0,
        val playerCount: Int = 1,
        val pingMs: Int = 0,
        val txPackets: Long = 0L,
        val rxPackets: Long = 0L,
        val roomCode: String = "",
        val statusText: String = "",
    )

    data class NetplayLanRoomInfo(
        val hostIp: String,
        val port: Int,
        val roomName: String,
        val emulator: String,
        val gameTitle: String,
        val playerCount: Int,
    )

    fun parseNetplayStatus(raw: String?): NetplayStatusInfo {
        if (raw.isNullOrBlank()) return NetplayStatusInfo()
        val p = raw.split('|')
        if (p.size < 10) return NetplayStatusInfo(statusText = raw)
        return NetplayStatusInfo(
            mode = p[0].toIntOrNull() ?: NETPLAY_MODE_NONE,
            active = (p[1].toIntOrNull() ?: 0) != 0,
            connected = (p[2].toIntOrNull() ?: 0) != 0,
            playerSlot = p[3].toIntOrNull() ?: 0,
            playerCount = p[4].toIntOrNull() ?: 1,
            pingMs = p[5].toIntOrNull() ?: 0,
            txPackets = p[6].toLongOrNull() ?: 0L,
            rxPackets = p[7].toLongOrNull() ?: 0L,
            roomCode = p[8],
            statusText = p[9],
        )
    }

    fun parseNetplayLanRooms(arr: Array<String>?): List<NetplayLanRoomInfo> {
        if (arr == null || arr.isEmpty()) return emptyList()
        return arr.mapNotNull { line ->
            val p = line.split('|')
            if (p.size < 6) return@mapNotNull null
            NetplayLanRoomInfo(
                hostIp = p[0],
                port = p[1].toIntOrNull() ?: 55435,
                roomName = p[2],
                emulator = p[3],
                gameTitle = p[4],
                playerCount = p[5].toIntOrNull() ?: 1,
            )
        }
    }
}
