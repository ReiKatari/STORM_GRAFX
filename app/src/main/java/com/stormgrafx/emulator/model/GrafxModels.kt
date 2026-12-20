package com.stormgrafx.emulator.model

import kotlinx.serialization.Serializable
import ru.stormgames.grafx.NativeCore

enum class ConsoleSystem(
    val platformId: Int,
    val label: String,
    val fullName: String,
    val sgwPlatformId: Int,
    val isComputer: Boolean,
    val biosPolicy: BiosPolicy,
    val defaultCore: Int,
    val linkedGroup: String,
) {
    TG16(NativeCore.PLATFORM_TG16, "NEC TurboGrafx-16", "NEC TurboGrafx-16", 170, false, BiosPolicy.NOT_REQUIRED, NativeCore.CORE_GEARGRAFX, "tg16_pce"),
    PC_ENGINE(NativeCore.PLATFORM_PC_ENGINE, "NEC PC Engine", "NEC PC Engine", 170, false, BiosPolicy.NOT_REQUIRED, NativeCore.CORE_GEARGRAFX, "tg16_pce"),
    TURBOEXPRESS(NativeCore.PLATFORM_TURBOEXPRESS, "NEC TurboExpress", "NEC TurboExpress", 648, false, BiosPolicy.NOT_REQUIRED, NativeCore.CORE_GEARGRAFX, "tg16_pce"),
    TGCD(NativeCore.PLATFORM_TGCD, "NEC TurboGrafx-CD", "NEC TurboGrafx-CD", 171, false, BiosPolicy.REQUIRED, NativeCore.CORE_GEARGRAFX, "tgcd_pcecd"),
    PC_ENGINE_CD(NativeCore.PLATFORM_PC_ENGINE_CD, "NEC PC Engine CD", "NEC PC Engine CD", 171, false, BiosPolicy.REQUIRED, NativeCore.CORE_GEARGRAFX, "tgcd_pcecd"),
    SGFX(NativeCore.PLATFORM_SGFX, "NEC SuperGrafx", "NEC SuperGrafx", 172, false, BiosPolicy.NOT_REQUIRED, NativeCore.CORE_GEARGRAFX, "sgfx"),
    PCFX(NativeCore.PLATFORM_PCFX, "NEC PC-FX", "NEC PC-FX", 177, false, BiosPolicy.REQUIRED, NativeCore.CORE_BEETLE_PCFX, "pcfx"),
    PC6001(NativeCore.PLATFORM_PC6001, "NEC PC-6001", "NEC PC-6001", 173, true, BiosPolicy.BUILTIN_COMPATIBLE, NativeCore.CORE_PC6001VX, "pc6001_6601"),
    PC6601(NativeCore.PLATFORM_PC6601, "NEC PC-6601", "NEC PC-6601", 746, true, BiosPolicy.BUILTIN_COMPATIBLE, NativeCore.CORE_PC6001VX, "pc6001_6601"),
    PC8001(NativeCore.PLATFORM_PC8001, "NEC PC-8001", "NEC PC-8001", 174, true, BiosPolicy.BUILTIN_COMPATIBLE, NativeCore.CORE_QUASI88, "pc8001"),
    PC8801(NativeCore.PLATFORM_PC8801, "NEC PC-8801", "NEC PC-8801", 175, true, BiosPolicy.BUILTIN_COMPATIBLE, NativeCore.CORE_QUASI88, "pc8801"),
    PC9801(NativeCore.PLATFORM_PC9801, "NEC PC-9801", "NEC PC-9801", 176, true, BiosPolicy.BUILTIN_COMPATIBLE, NativeCore.CORE_NP2KAI, "pc9801"),
    PC9821(NativeCore.PLATFORM_PC9821, "NEC PC-9821", "NEC PC-9821", 745, true, BiosPolicy.BUILTIN_COMPATIBLE, NativeCore.CORE_NP2KAI, "pc9821");

    val isHuCardConsole: Boolean
        get() = this == TG16 || this == PC_ENGINE || this == TURBOEXPRESS || this == SGFX || this == TGCD || this == PC_ENGINE_CD

    val isArcadeSystem: Boolean
        get() = false

    fun matchesLinkedGroup(other: ConsoleSystem): Boolean =
        this == other || linkedGroup == other.linkedGroup

    companion object {
        fun fromPlatform(platform: Int): ConsoleSystem = entries.firstOrNull { it.platformId == platform } ?: TG16
        fun fromSgwId(sgwId: Int): ConsoleSystem? = entries.firstOrNull { it.sgwPlatformId == sgwId }
    }
}

enum class BiosPolicy {
    NOT_REQUIRED,
    BUILTIN_COMPATIBLE,
    REQUIRED,
}

enum class BiosStatusKind {
    NOT_REQUIRED,
    VERIFIED_REAL,
    BUILTIN_COMPATIBLE,
    MISSING_REQUIRED,
}

data class SystemBiosInfo(
    val system: ConsoleSystem,
    val status: BiosStatusKind,
    val expectedFiles: List<String>,
    val foundFiles: List<String>,
    val note: String = "",
)

enum class RomFilter {
    ALL,
    FAVORITES,
    RECENTLY_PLAYED,
    UNPLAYED,
    HAS_SAVES,
    TG16,
    PC_ENGINE,
    TURBOEXPRESS,
    TGCD,
    PC_ENGINE_CD,
    SGFX,
    PCFX,
    PC6001,
    PC6601,
    PC8001,
    PC8801,
    PC9801,
    PC9821,
    RUS_TRANSLATIONS,
    RETRO_ACHIEVEMENTS;

    val targetSystem: ConsoleSystem?
        get() = when (this) {
            TG16 -> ConsoleSystem.TG16
            PC_ENGINE -> ConsoleSystem.PC_ENGINE
            TURBOEXPRESS -> ConsoleSystem.TURBOEXPRESS
            TGCD -> ConsoleSystem.TGCD
            PC_ENGINE_CD -> ConsoleSystem.PC_ENGINE_CD
            SGFX -> ConsoleSystem.SGFX
            PCFX -> ConsoleSystem.PCFX
            PC6001 -> ConsoleSystem.PC6001
            PC6601 -> ConsoleSystem.PC6601
            PC8001 -> ConsoleSystem.PC8001
            PC8801 -> ConsoleSystem.PC8801
            PC9801 -> ConsoleSystem.PC9801
            PC9821 -> ConsoleSystem.PC9821
            else -> null
        }

    val linkedGroup: String?
        get() = targetSystem?.linkedGroup

    fun matchesPlatform(platform: Int): Boolean {
        val group = linkedGroup ?: return true
        return ConsoleSystem.fromPlatform(platform).linkedGroup == group
    }
}

enum class RomSortMode {
    TITLE,
    RECENT,
    PLATFORM,
    PLAY_TIME,
}

enum class RomViewMode {
    GRID,
    LIST,
}

enum class OverlayLayoutPreset(val key: String) {
    TURBOPAD("turbopad"),
    AVENUE_PAD_6("avenue_pad_6"),
    FX_PAD("fx_pad"),
    NEC_COMPUTER_HYBRID("nec_computer_hybrid"),
    COMPACT_MINIMAL("compact_minimal"),
    FLOATING_GLASS("floating_glass"),
    CUSTOM("custom");

    companion object {
        fun fromKey(key: String?): OverlayLayoutPreset =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: TURBOPAD
    }
}

@Serializable
enum class RightStickMode(val label: String) {
    AUTO("Auto"),
    NEC_MOUSE("NEC Mouse"),
    FACE_BUTTONS("Face Buttons"),
    DPAD_MIRROR("D-Pad Mirror"),
    HOTKEYS("Hotkeys"),
    OFF("Off"),
}

@Serializable
data class CustomControlPos(
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float = 1.0f,
)

@Serializable
data class OrientationControlsLayout(
    val dpadPos: CustomControlPos,
    val abPos: CustomControlPos,
    val btnAPos: CustomControlPos,
    val btnBPos: CustomControlPos,
    val selectPos: CustomControlPos,
    val startPos: CustomControlPos,
    val lPos: CustomControlPos,
    val rPos: CustomControlPos,
    val menuBtnPos: CustomControlPos,
    val rewindBtnPos: CustomControlPos,
    val fastForwardBtnPos: CustomControlPos,
    val quickSaveBtnPos: CustomControlPos,
    val quickLoadBtnPos: CustomControlPos,
    val keyboardBtnPos: CustomControlPos = CustomControlPos(0.580f, 0.535f, 1.0f),
    val mediaBtnPos: CustomControlPos = CustomControlPos(0.185f, 0.618f, 1.0f),
    val turboIPos: CustomControlPos = CustomControlPos(0.865f, 0.932f, 1.0f),
    val turboIIPos: CustomControlPos = CustomControlPos(0.135f, 0.932f, 1.0f),
    val rightStickPos: CustomControlPos = CustomControlPos(0.835f, 0.565f, 1.0f),
    val screenshotBtnPos: CustomControlPos = CustomControlPos(0.455f, 0.625f, 1.0f),
    val translateBtnPos: CustomControlPos = CustomControlPos(0.620f, 0.625f, 1.0f),
    val sixBtnTogglePos: CustomControlPos = CustomControlPos(0.140f, 0.535f, 1.0f),
    val mouseTogglePos: CustomControlPos = CustomControlPos(0.360f, 0.535f, 1.0f),
) {
    companion object {
        @Suppress("UNUSED_PARAMETER")
        fun defaultPortrait(hasShoulders: Boolean = true): OrientationControlsLayout {
            val qy = 0.052f
            return OrientationControlsLayout(
                dpadPos = CustomControlPos(0.195f, 0.785f, 1.0f),
                abPos = CustomControlPos(0.805f, 0.785f, 1.0f),
                btnAPos = CustomControlPos(0.905f, 0.728f, 1.0f),
                btnBPos = CustomControlPos(0.700f, 0.840f, 1.0f),
                selectPos = CustomControlPos(0.365f, 0.942f, 1.0f),
                startPos = CustomControlPos(0.635f, 0.942f, 1.0f),
                lPos = CustomControlPos(0.185f, 0.595f, 1.0f),
                rPos = CustomControlPos(0.815f, 0.595f, 1.0f),
                rewindBtnPos = CustomControlPos(0.115f, qy, 1.0f),
                fastForwardBtnPos = CustomControlPos(0.305f, qy, 1.0f),
                menuBtnPos = CustomControlPos(0.500f, qy, 1.0f),
                quickSaveBtnPos = CustomControlPos(0.695f, qy, 1.0f),
                quickLoadBtnPos = CustomControlPos(0.885f, qy, 1.0f),
                keyboardBtnPos = CustomControlPos(0.605f, 0.535f, 1.0f),
                mediaBtnPos = CustomControlPos(0.185f, 0.618f, 1.0f),
                turboIPos = CustomControlPos(0.865f, 0.942f, 1.0f),
                turboIIPos = CustomControlPos(0.135f, 0.942f, 1.0f),
                rightStickPos = CustomControlPos(0.845f, 0.578f, 1.0f),
                screenshotBtnPos = CustomControlPos(0.455f, 0.625f, 1.0f),
                translateBtnPos = CustomControlPos(0.605f, 0.625f, 1.0f),
                sixBtnTogglePos = CustomControlPos(0.145f, 0.535f, 1.0f),
                mouseTogglePos = CustomControlPos(0.375f, 0.535f, 1.0f),
            )
        }

        fun defaultLandscape(): OrientationControlsLayout = OrientationControlsLayout(
            dpadPos = CustomControlPos(0.098f, 0.600f, 1.0f),
            abPos = CustomControlPos(0.902f, 0.705f, 1.0f),
            btnAPos = CustomControlPos(0.944f, 0.625f, 1.0f),
            btnBPos = CustomControlPos(0.860f, 0.755f, 1.0f),
            selectPos = CustomControlPos(0.058f, 0.915f, 1.0f),
            startPos = CustomControlPos(0.942f, 0.915f, 1.0f),
            lPos = CustomControlPos(0.098f, 0.285f, 1.0f),
            rPos = CustomControlPos(0.902f, 0.285f, 1.0f),
            menuBtnPos = CustomControlPos(0.040f, 0.068f, 1.0f),
            rewindBtnPos = CustomControlPos(0.102f, 0.068f, 1.0f),
            fastForwardBtnPos = CustomControlPos(0.164f, 0.068f, 1.0f),
            translateBtnPos = CustomControlPos(0.774f, 0.068f, 1.0f),
            screenshotBtnPos = CustomControlPos(0.836f, 0.068f, 1.0f),
            quickSaveBtnPos = CustomControlPos(0.898f, 0.068f, 1.0f),
            quickLoadBtnPos = CustomControlPos(0.960f, 0.068f, 1.0f),
            keyboardBtnPos = CustomControlPos(0.098f, 0.195f, 1.0f),
            mediaBtnPos = CustomControlPos(0.098f, 0.285f, 1.0f),
            turboIPos = CustomControlPos(0.858f, 0.915f, 1.0f),
            turboIIPos = CustomControlPos(0.142f, 0.915f, 1.0f),
            rightStickPos = CustomControlPos(0.902f, 0.430f, 1.0f),
            sixBtnTogglePos = CustomControlPos(0.098f, 0.205f, 1.0f),
            mouseTogglePos = CustomControlPos(0.902f, 0.185f, 1.0f),
        )
    }
}

@Serializable
data class ScreenRectConfig(
    val useCustom: Boolean = false,
    val screenPreset: Int = 1,
    val hideSkinInFullscreen: Boolean = true,
    val centerX: Float = 0.50f,
    val centerY: Float = 0.30f,
    val widthFraction: Float = 0.92f,
    val heightFraction: Float = 0.46f,
    val aspectMode: Int = 0,
    val rotationDeg: Int = 0,
)

@Serializable
data class SystemOverlayProfile(
    val layoutVersion: Int = 11,
    val layoutPreset: String = OverlayLayoutPreset.TURBOPAD.key,
    val buttonStyle: String = "tg16_charcoal",
    val customAccentColorHex: String = "",
    val stickStyle: String = "classic",
    val hotkeyStyle: String = "circle",
    val buttonIconOverrides: Map<String, String> = emptyMap(),
    val uiThemeKey: String = "",
    val skinId: String = "none",
    val enable3dShell: Boolean = false,
    val shaderOverlay: Int = NativeCore.FILTER_NONE,
    val retroArchShaderPath: String = "",
    val opacityPercent: Int = 80,
    val scalePercent: Int = 100,
    val hapticsEnabled: Boolean = true,
    val showDpad: Boolean = true,
    val showFaceButtons: Boolean = true,
    val showSelectBtn: Boolean = true,
    val showStartBtn: Boolean = true,
    val showSixButtons: Boolean = false,
    val showTurboSwitches: Boolean = true,
    val showQuickStrip: Boolean = true,
    val showMenuBtn: Boolean = true,
    val showRewindBtn: Boolean = true,
    val showFastForwardBtn: Boolean = true,
    val showQuickSaveBtn: Boolean = true,
    val showQuickLoadBtn: Boolean = true,
    val showKeyboardBtn: Boolean = true,
    val showMediaBtn: Boolean = true,
    val showScreenshotBtn: Boolean = true,
    val showTranslateBtn: Boolean = false,
    val showSixBtnToggle: Boolean = true,
    val showMouseToggle: Boolean = true,
    val showRightStick: Boolean = false,
    val rightStickMode: RightStickMode = RightStickMode.AUTO,
    val rightStickDeadzonePercent: Int = 20,
    val rightStickSensitivity: Float = 1.2f,
    val useCustomPositionsForAux: Boolean = false,
    val separateFaceButtons: Boolean = false,
    val buttonSpacingPercent: Int = 150,
    val useAnalogStick: Boolean = false,
    val leftControlMode: Int = 0, // 0 = Recessed Cross D-Pad, 1 = Virtual Stick, 2 = Invisible Floating Stick
    val leftHandedMode: Boolean = false,
    val dpadStyle: String = "sculpted",
    val swapDpadAndStick: Boolean = false,
    val portraitScreen: ScreenRectConfig = ScreenRectConfig(
        useCustom = false, screenPreset = 1, hideSkinInFullscreen = true, centerX = 0.50f, centerY = 0.32f, widthFraction = 0.94f, heightFraction = 0.46f, aspectMode = 0, rotationDeg = 0,
    ),
    val landscapeScreen: ScreenRectConfig = ScreenRectConfig(
        useCustom = false, screenPreset = 1, hideSkinInFullscreen = true, centerX = 0.50f, centerY = 0.50f, widthFraction = 0.64f, heightFraction = 1.0f, aspectMode = 0, rotationDeg = 0,
    ),
    val portraitControls: OrientationControlsLayout = OrientationControlsLayout.defaultPortrait(true),
    val landscapeControls: OrientationControlsLayout = OrientationControlsLayout.defaultLandscape(),
    val dpadPos: CustomControlPos = CustomControlPos(0.100f, 0.615f, 1.0f),
    val abPos: CustomControlPos = CustomControlPos(0.895f, 0.615f, 1.0f),
    val btnAPos: CustomControlPos = CustomControlPos(0.948f, 0.530f, 1.0f),
    val btnBPos: CustomControlPos = CustomControlPos(0.825f, 0.695f, 1.0f),
    val startSelectPos: CustomControlPos = CustomControlPos(0.500f, 0.922f, 1.0f),
    val lPos: CustomControlPos = CustomControlPos(0.100f, 0.340f, 1.0f),
    val rPos: CustomControlPos = CustomControlPos(0.895f, 0.340f, 1.0f),
    val quickStripPos: CustomControlPos = CustomControlPos(0.500f, 0.068f, 1.0f),
) {
    fun effectiveLeftControlMode(isArcadeSystem: Boolean = false): Int =
        LeftControlModePolicy.resolveEffectiveMode(leftControlMode, useAnalogStick, isArcadeSystem)
}

object LeftControlModePolicy {
    fun allowedModes(isArcadeSystem: Boolean): List<Int> =
        if (isArcadeSystem) listOf(1, 2) else listOf(0, 1, 2)

    fun resolveEffectiveMode(leftControlMode: Int, useAnalogStick: Boolean, isArcadeSystem: Boolean): Int {
        val raw = when {
            leftControlMode in 0..2 -> leftControlMode
            useAnalogStick -> 1
            else -> 0
        }
        return if (isArcadeSystem && raw == 0) 1 else raw
    }

    fun nextMode(leftControlMode: Int, useAnalogStick: Boolean, isArcadeSystem: Boolean): Int {
        val allowed = allowedModes(isArcadeSystem)
        val cur = resolveEffectiveMode(leftControlMode, useAnalogStick, isArcadeSystem)
        val idx = allowed.indexOf(cur)
        return allowed[(idx + 1) % allowed.size]
    }
}

@Serializable
data class CheatItem(
    val id: String,
    val name: String,
    val code: String,
    val enabled: Boolean = true,
)

private val YEAR_TAG_REGEX = Regex("""\s*[\(\[]\s*(?:19|20)\d{2}\b.*""")
private val BRACKET_TAG_REGEX = Regex("""\s*[\(\[].*""")

@Serializable
data class RomEntry(
    val uriString: String,
    val fileName: String,
    val internalTitle: String,
    val platform: Int,
    val gameCode: String,
    val region: String,
    val crc32: Long,
    val md5: String,
    val romSize: Long,
    val hwFlags: Int,
    val isFavorite: Boolean = false,
    val coreOverride: Int = -1,
    val softPatchUri: String = "",
    val customName: String = "",
    val lastPlayedEpochMs: Long = 0L,
    val totalPlaySeconds: Long = 0L,
    val isCloudSgw: Boolean = false,
    val sgwGameId: Int = 0,
    val sgwReleaseId: Int = 0,
    val sgwDownloadUrl: String = "",
    val sgwFallbackUrls: List<String> = emptyList(),
    val sgwCoverUrl: String? = null,
    val sgwFileName: String = "",
    val sgwIsStormTeam: Boolean = false,
    val sgwTranslator: String = "",
    val sgwVersion: String = "",
    val sgwFileSizeBytes: Long = 0L,
    val sgwHasTranslation: Boolean = false,
    val stagedLocalPath: String = "",
) {
    val consoleSystem: ConsoleSystem get() = ConsoleSystem.fromPlatform(platform)
    val platformLabel: String get() = consoleSystem.label

    val fileExtension: String get() {
        val ext = fileName.substringAfterLast('.', "").trim()
        return if (ext.isNotBlank() && ext.length <= 8) ".${ext.uppercase()}" else "-"
    }

    val displayTitle: String get() {
        val base = fileName.substringBeforeLast('.').replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
        if (base.isNotBlank() && !com.stormgrafx.emulator.data.RomRepository.isGenericRomTitle(base)) return base
        val cleanInternal = internalTitle.trim()
        if (cleanInternal.isNotBlank() && !com.stormgrafx.emulator.data.RomRepository.isGenericRomTitle(cleanInternal)) {
            return cleanInternal
        }
        return base.ifBlank { cleanInternal.ifBlank { fileName.replace('_', ' ') } }
    }

    val cleanTitleBeforeYear: String get() {
        val raw = displayTitle
        val yearMatch = YEAR_TAG_REGEX.find(raw)
        val cut = if (yearMatch != null) {
            raw.substring(0, yearMatch.range.first)
        } else {
            raw.replace(BRACKET_TAG_REGEX, "")
        }
        val trimmed = cut.trim().trimEnd('-', '_').trim()
        return trimmed.ifBlank { raw }
    }

    fun formattedTitle(useInternalTitle: Boolean): String =
        customName.trim().ifBlank {
            if (useInternalTitle && internalTitle.isNotBlank()) internalTitle else displayTitle
        }

    val hasCdAudio: Boolean get() = platform == NativeCore.PLATFORM_TGCD || platform == NativeCore.PLATFORM_PCFX
    val hasSixButton: Boolean get() = platform == NativeCore.PLATFORM_PCFX || platform == NativeCore.PLATFORM_TG16 || platform == NativeCore.PLATFORM_TGCD || platform == NativeCore.PLATFORM_SGFX
    val requiresBios: Boolean get() = consoleSystem.biosPolicy == BiosPolicy.REQUIRED
}

@Serializable
data class GrafxCoreConfig(
    val preferredCorePce: Int = NativeCore.CORE_AUTO,
    val enableStormCompiler: Boolean = true,
    val stormCompilerMode: Int = NativeCore.COMPILER_AUTO,
    val stormCompilerProfile: String = "auto",
    val stormCompilerCacheMb: Int = 64,
    val sixButtonPad: Boolean = false,
    val arcadeCardEnabled: Boolean = true,
    val pc88Model: Int = 0,
    val pc98CpuClockMhz: Int = 25,
    val pc98KeyboardUs: Boolean = false,
    val colorCorrectionMode: Int = NativeCore.CC_NONE,
    val lcdGhosting: Int = 14,
    val videoFilter: Int = NativeCore.FILTER_CRT_SHADOW,
    val aspectMode: Int = 0,
    val audioHighpassMode: Int = NativeCore.HIGHPASS_ACCURATE,
    val audioInterpMode: Int = NativeCore.INTERP_HERMITE,
    val channelVolumes: List<Float> = listOf(1f, 1f, 1f, 1f, 1f, 1f),
    val masterVolume: Float = 1.0f,
    val audioMuted: Boolean = false,
    val runAheadFrames: Int = 0,
    val rewindEnabled: Boolean = true,
    val rewindBufferMb: Int = 16,
    val rewindInterval: Int = 1,
    val rewindSpeedMultiplier: Float = 1.0f,
    val biosDirPath: String = "/storage/emulated/0/STORM GRAFX/bios",
    val dynamicRateControl: Boolean = true,
    val drcMaxSkew: Float = 0.005f,
    val fastForwardMultiplier: Float = 2.0f,
    val swapPlayersP1P2: Boolean = false,
    val showBootSplash: Boolean = false,
    val showLibretroCovers: Boolean = true,
    val showRaCovers: Boolean = false,
    val showPlatformBadge: Boolean = false,
    val showRegionBadge: Boolean = true,
    val showHardwareBadges: Boolean = true,
    val showRaBadge: Boolean = true,
    val romDisplayNameMode: Int = 0,
    val graphicsBackend: Int = 1,
    val customVulkanDriverPath: String = "",
    val vkShaderCacheEnabled: Boolean = true,
    val sharedConsoleBram: Boolean = false,
    val maliCompatProfileAuto: Boolean = true,
    val vulkanCompositorMode: Int = 0,
    val resolutionScale: Int = 1,
    val upscaleMode: Int = NativeCore.UPSCALE_NONE,
    val fsrSharpness: Int = 65,
    val fsrQualityMode: Int = 1,
    val frameGenerationEnabled: Boolean = false,
    val depth3dMode: Int = 0,
    val depth3dStrength: Int = 50,
    val cpuOverclockPct: Int = 100,
    val frameSkip: Int = 0,
    val optimizationProfile: Int = -1,
    val appLanguage: String = "system",
    val appOrientation: String = "auto",
    val extendedPauseMenu: Boolean = false,
    val autoCheckUpdates: Boolean = true,
    val updateChannel: String = "stable",
    val updateSourcePref: String = "ask",
    val autoCheckGameUpdates: Boolean = true,
    val showFpsCounter: Boolean = false,
    val fpsCounterPosition: Int = 0,
    val autoSaveOnExit: Boolean = true,
    val autoLoadOnStart: Boolean = false,
    val periodicAutoSaveMin: Int = 0,
    val audioLatencyMs: Int = 48,
    val audioStereoPanorama: Int = 0,
    val muteAudioOnFastForward: Boolean = false,
    val tvCalibrationMode: String = "off",
    val tvCalibrationAsBackground: Boolean = false,
    val showTouchControls: Boolean = true,
    val hideTouchOnGamepad: Boolean = true,
    val keepHotkeysOnGamepad: Boolean = true,
    val showTouchMouseCrosshair: Boolean = false,
    val fastForwardMode: String = "hold",
    val screenViewLocked: Boolean = false,
    val mpLastHostIp: String = "",
    val mpRoomName: String = "STORM-ROOM",
    val mpPort: Int = 5500,
    val sgwDirectPlayEnabled: Boolean = false,
) {
    val showFps: Boolean get() = showFpsCounter
}

object GamepadAxisBinding {
    const val AXIS_FLAG: Int = 0x40000000
    const val NEGATIVE_FLAG: Int = 0x20000000
    private const val AXIS_MASK: Int = 0x0000FFFF

    const val CAPTURE_THRESHOLD: Float = 0.50f
    const val PRESS_THRESHOLD: Float = 0.45f
    const val RELEASE_THRESHOLD: Float = 0.30f

    val CANDIDATE_AXES: IntArray = intArrayOf(
        android.view.MotionEvent.AXIS_Z,
        android.view.MotionEvent.AXIS_RZ,
        android.view.MotionEvent.AXIS_RX,
        android.view.MotionEvent.AXIS_RY,
        android.view.MotionEvent.AXIS_X,
        android.view.MotionEvent.AXIS_Y,
        android.view.MotionEvent.AXIS_HAT_X,
        android.view.MotionEvent.AXIS_HAT_Y,
        android.view.MotionEvent.AXIS_LTRIGGER,
        android.view.MotionEvent.AXIS_RTRIGGER,
        android.view.MotionEvent.AXIS_BRAKE,
        android.view.MotionEvent.AXIS_GAS,
    )

    fun encode(axis: Int, positive: Boolean): Int {
        val sign = if (positive) 0 else NEGATIVE_FLAG
        return AXIS_FLAG or sign or (axis and AXIS_MASK)
    }

    fun isAxis(code: Int): Boolean = code != 0 && (code and AXIS_FLAG) != 0
    fun axisCode(code: Int): Int = code and AXIS_MASK
    fun isPositive(code: Int): Boolean = (code and NEGATIVE_FLAG) == 0

    fun isTriggerAxis(axis: Int): Boolean =
        axis == android.view.MotionEvent.AXIS_LTRIGGER ||
            axis == android.view.MotionEvent.AXIS_RTRIGGER ||
            axis == android.view.MotionEvent.AXIS_BRAKE ||
            axis == android.view.MotionEvent.AXIS_GAS

    fun readAxisDeflection(
        axis: Int,
        rawValue: Float,
        isPositive: Boolean,
        rangeMin: Float = 0f,
        rangeMax: Float = 1f,
    ): Float {
        return if (isTriggerAxis(axis)) {
            val span = rangeMax - rangeMin
            val norm = if (rangeMin < -0.1f && span > 0.1f) {
                ((rawValue - rangeMin) / span).coerceIn(0f, 1f)
            } else {
                rawValue.coerceIn(0f, 1f)
            }
            if (isPositive) norm else 0f
        } else {
            if (isPositive) rawValue else -rawValue
        }
    }

    fun nextHysteresisState(currentlyActive: Boolean, deflection: Float): Boolean =
        if (currentlyActive) deflection >= RELEASE_THRESHOLD else deflection >= PRESS_THRESHOLD

    fun detectCapture(
        deviceId: Int,
        baselines: MutableMap<Pair<Int, Int>, Float>,
        axisValues: (Int) -> Float,
        rangeMinProvider: (Int) -> Float = { 0f },
    ): Int? {
        for (axis in CANDIDATE_AXES) {
            val current = axisValues(axis)
            val key = deviceId to axis
            val isTrig = isTriggerAxis(axis)
            val baseline = baselines[key]
            if (baseline == null) {
                val inferredRest = when {
                    isTrig && current < 0.25f -> current
                    !isTrig && kotlin.math.abs(current) < 0.25f -> current
                    else -> 0.0f
                }
                baselines[key] = inferredRest
                val delta = current - inferredRest
                val triggered = if (isTrig) delta >= CAPTURE_THRESHOLD else kotlin.math.abs(delta) >= CAPTURE_THRESHOLD
                if (triggered) {
                    return encode(axis, isTrig || delta >= 0f)
                }
            } else {
                val delta = current - baseline
                val triggered = if (isTrig) delta >= CAPTURE_THRESHOLD else kotlin.math.abs(delta) >= CAPTURE_THRESHOLD
                if (triggered) {
                    return encode(axis, isTrig || delta >= 0f)
                }
            }
        }
        return null
    }

    fun label(code: Int): String {
        if (!isAxis(code)) return ""
        val axis = axisCode(code)
        val pos = isPositive(code)
        return when (axis) {
            android.view.MotionEvent.AXIS_Z -> if (pos) "RS ->" else "RS <-"
            android.view.MotionEvent.AXIS_RZ -> if (pos) "RS Down" else "RS Up"
            android.view.MotionEvent.AXIS_RX -> if (pos) "RX ->" else "RX <-"
            android.view.MotionEvent.AXIS_RY -> if (pos) "RY Down" else "RY Up"
            android.view.MotionEvent.AXIS_X -> if (pos) "LS ->" else "LS <-"
            android.view.MotionEvent.AXIS_Y -> if (pos) "LS Down" else "LS Up"
            android.view.MotionEvent.AXIS_HAT_X -> if (pos) "HAT ->" else "HAT <-"
            android.view.MotionEvent.AXIS_HAT_Y -> if (pos) "HAT Down" else "HAT Up"
            android.view.MotionEvent.AXIS_LTRIGGER,
            android.view.MotionEvent.AXIS_BRAKE -> "LT"
            android.view.MotionEvent.AXIS_RTRIGGER,
            android.view.MotionEvent.AXIS_GAS -> "RT"
            else -> {
                val raw = runCatching { android.view.MotionEvent.axisToString(axis) }.getOrNull()
                    ?.takeIf { it.isNotBlank() && !it.startsWith("0x") }
                    ?: "AXIS_$axis"
                val name = raw.removePrefix("AXIS_")
                if (pos) "$name +" else "$name -"
            }
        }
    }

    fun formatAxisChip(code: Int): String = label(code)
}

enum class GrafxBackAction {
    FINISH_MISSING_BIOS,
    DISMISS_HARDCORE_CONFIRM,
    DISMISS_RA_ACCOUNT,
    DISMISS_RAM_FINDER,
    DISMISS_OVERLAY_PICKER,
    DISMISS_SKIN_PICKER,
    DISMISS_SWAP_MEDIA,
    CLOSE_KEYBOARD,
    RESUME_GAMEPLAY,
    OPEN_PAUSE_MENU,
}

object GrafxBackNavigation {
    fun resolve(
        missingBiosOpen: Boolean,
        hardcoreConfirmOpen: Boolean,
        raAccountOpen: Boolean,
        ramFinderOpen: Boolean,
        overlayPickerOpen: Boolean,
        skinPickerOpen: Boolean,
        swapMediaOpen: Boolean,
        keyboardOpen: Boolean,
        pauseMenuOpen: Boolean,
    ): GrafxBackAction = when {
        missingBiosOpen -> GrafxBackAction.FINISH_MISSING_BIOS
        hardcoreConfirmOpen -> GrafxBackAction.DISMISS_HARDCORE_CONFIRM
        raAccountOpen -> GrafxBackAction.DISMISS_RA_ACCOUNT
        ramFinderOpen -> GrafxBackAction.DISMISS_RAM_FINDER
        overlayPickerOpen -> GrafxBackAction.DISMISS_OVERLAY_PICKER
        skinPickerOpen -> GrafxBackAction.DISMISS_SKIN_PICKER
        swapMediaOpen -> GrafxBackAction.DISMISS_SWAP_MEDIA
        keyboardOpen -> GrafxBackAction.CLOSE_KEYBOARD
        pauseMenuOpen -> GrafxBackAction.RESUME_GAMEPLAY
        else -> GrafxBackAction.OPEN_PAUSE_MENU
    }
}

enum class PhysicalAction(val defaultKeyCode: Int, val coreKeyMask: Int = 0) {
    UP(android.view.KeyEvent.KEYCODE_DPAD_UP, NativeCore.KEY_UP),
    DOWN(android.view.KeyEvent.KEYCODE_DPAD_DOWN, NativeCore.KEY_DOWN),
    LEFT(android.view.KeyEvent.KEYCODE_DPAD_LEFT, NativeCore.KEY_LEFT),
    RIGHT(android.view.KeyEvent.KEYCODE_DPAD_RIGHT, NativeCore.KEY_RIGHT),
    BTN_I(android.view.KeyEvent.KEYCODE_BUTTON_A, NativeCore.KEY_I),
    BTN_II(android.view.KeyEvent.KEYCODE_BUTTON_B, NativeCore.KEY_II),
    BTN_III(android.view.KeyEvent.KEYCODE_BUTTON_X, NativeCore.KEY_III),
    BTN_IV(android.view.KeyEvent.KEYCODE_BUTTON_Y, NativeCore.KEY_IV),
    BTN_V(android.view.KeyEvent.KEYCODE_BUTTON_L1, NativeCore.KEY_V),
    BTN_VI(android.view.KeyEvent.KEYCODE_BUTTON_R1, NativeCore.KEY_VI),
    RUN(android.view.KeyEvent.KEYCODE_BUTTON_START, NativeCore.KEY_RUN),
    SELECT(android.view.KeyEvent.KEYCODE_BUTTON_SELECT, NativeCore.KEY_SELECT),
    FAST_FORWARD(android.view.KeyEvent.KEYCODE_BUTTON_R2),
    HOLD_FAST_FORWARD(android.view.KeyEvent.KEYCODE_F6),
    REWIND(android.view.KeyEvent.KEYCODE_BUTTON_L2),
    QUICK_SAVE(android.view.KeyEvent.KEYCODE_F5),
    QUICK_LOAD(android.view.KeyEvent.KEYCODE_F8),
    TRANSLATE(android.view.KeyEvent.KEYCODE_F9),
    TOGGLE_KEYBOARD(android.view.KeyEvent.KEYCODE_F12),
    OPEN_MENU(android.view.KeyEvent.KEYCODE_BUTTON_MODE),
}

class RewindStepAccumulator(initial: Float = 0f) {
    var accumulated: Float = initial
        private set

    fun nextSteps(speedMultiplier: Float, rewindInterval: Int = 1): Int {
        val m = speedMultiplier.coerceIn(0.5f, 4.0f)
        val clamped = (when { m <= 0.55f -> 0.10f; m <= 1.05f -> 0.25f; m <= 1.55f -> 0.50f; m <= 2.05f -> 1.00f; m <= 3.05f -> 2.00f; else -> 3.50f }) / rewindInterval.coerceIn(1, 8).toFloat()
        accumulated += clamped
        val steps = accumulated.toInt()
        if (steps > 0) {
            accumulated -= steps.toFloat()
        }
        return steps
    }

    fun reset() {
        accumulated = 0f
    }
}

object PlayerPortRouter {
    fun resolvePhysicalPort(slotIndex: Int, swapP1P2: Boolean, maxPorts: Int = 5): Int {
        val safeSlot = slotIndex.coerceIn(0, maxPorts - 1)
        if (!swapP1P2) return safeSlot
        return when (safeSlot) {
            0 -> 1
            1 -> 0
            else -> safeSlot
        }
    }

    fun computePortMask(
        port: Int,
        @Suppress("UNUSED_PARAMETER") activeVirtualPort: Int = 0,
        touchMask: Int,
        physicalMask: Int,
        axisActionMask: Int,
        rightStickMask: Int,
    ): Int {
        var combined = physicalMask or axisActionMask
        // Touch overlay is strictly Single-Player ONLY (always drives P1 / Port 0).
        if (port == 0) {
            combined = combined or touchMask or rightStickMask
        }
        return combined
    }
}
