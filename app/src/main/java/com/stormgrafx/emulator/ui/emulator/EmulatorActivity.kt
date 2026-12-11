package com.stormgrafx.emulator.ui.emulator

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.system.Os
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Surface as MaterialSurface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Eject
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.hypot
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BezelRepository
import com.stormgrafx.emulator.data.BiosRepository
import com.stormgrafx.emulator.data.BoxArtRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RaAchievementBadge
import com.stormgrafx.emulator.data.RaGameSession
import com.stormgrafx.emulator.data.RetroAchievementsClient
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.data.ShaderRepository
import com.stormgrafx.emulator.model.BiosStatusKind
import com.stormgrafx.emulator.model.CheatItem
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.OverlayLayoutPreset
import com.stormgrafx.emulator.model.PhysicalAction
import com.stormgrafx.emulator.model.RightStickMode
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.model.SystemBiosInfo
import com.stormgrafx.emulator.model.SystemOverlayProfile
import com.stormgrafx.emulator.ui.common.StormModalDialog
import com.stormgrafx.emulator.ui.common.stormBottomSystemBarPadding
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.common.stormTopSystemBarInsets
import com.stormgrafx.emulator.ui.common.stormTopSystemBarPadding
import com.stormgrafx.emulator.ui.emulator.overlay.LayoutEditorActivity
import com.stormgrafx.emulator.ui.emulator.overlay.OnScreenNecKeyboard
import com.stormgrafx.emulator.ui.emulator.overlay.OverlayPickerDialog
import com.stormgrafx.emulator.ui.emulator.overlay.VirtualGamepadOverlay
import com.stormgrafx.emulator.ui.emulator.skin.ConsoleSkinOverlayView
import com.stormgrafx.emulator.ui.emulator.skin.ConsoleSkinPickerDialog
import com.stormgrafx.emulator.ui.emulator.skin.GrafxSkinId
import com.stormgrafx.emulator.ui.emulator.skin.computeGameViewportRect
import com.stormgrafx.emulator.ui.ra.RaActiveLeaderboardData
import com.stormgrafx.emulator.ui.ra.RaChallengeOverlayStrip
import com.stormgrafx.emulator.ui.ra.RaLeaderboardTrackerPill
import com.stormgrafx.emulator.ui.ra.RaMeasuredPill
import com.stormgrafx.emulator.ui.ra.RaMeasuredProgress
import com.stormgrafx.emulator.ui.ra.RaStartupSessionBanner
import com.stormgrafx.emulator.ui.ra.RaSwitchToHardcoreConfirmDialog
import com.stormgrafx.emulator.ui.ra.RaUnlockToastCard
import com.stormgrafx.emulator.ui.ra.RaUnlockToastData
import com.stormgrafx.emulator.ui.ra.RetroAchievementsAccountDialog
import com.stormgrafx.emulator.ui.settings.SettingsActivity
import com.stormgrafx.emulator.ui.theme.AppOrientationManager
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.StormWatermelonTheme
import com.stormgrafx.emulator.ui.theme.Theme
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import com.stormgrafx.emulator.vulkandriver.VulkanDriverRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.json.JSONObject
import ru.stormgames.grafx.NativeCore
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.LockSupport
import java.util.concurrent.locks.ReentrantLock
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.concurrent.withLock
import kotlin.math.hypot
import kotlin.math.roundToInt
import androidx.compose.animation.core.tween

class EmulatorActivity : AppCompatActivity(), SensorEventListener {
    companion object {
        const val EXTRA_ROM_JSON = "extra_rom_json"
        private const val FRAME_DURATION_NS = 16_666_667L // ~60 Hz NEC NTSC standard
        private const val DEPTH_3D_GYRO_PARALLAX = 1
        private const val PERIODIC_AUTOSAVE_SLOT = 99
        private const val STORM_ERR_BIOS_MISSING = -10
        private const val STORM_ERR_HARDCORE_BLOCKED = -11

        private const val RA_EVT_ACH_TRIGGERED = 1
        private const val RA_EVT_ACH_PRIMED = 2
        private const val RA_EVT_ACH_UNPRIMED = 3
        private const val RA_EVT_ACH_MEASURED = 4
        private const val RA_EVT_LBOARD_STARTED = 5
        private const val RA_EVT_LBOARD_UPDATED = 6
        private const val RA_EVT_LBOARD_CANCELED = 7
        private const val RA_EVT_LBOARD_TRIGGERED = 8
        private const val RA_EVT_ACH_RESET = 9

        private val BUILTIN_GLES3_DISPLAY_SHADER = """
#ifdef STORM_VERTEX_SHADER
precision highp float;
layout(location = 0) in vec2 a_pos;
layout(location = 1) in vec2 a_uv;
out vec2 v_uv;
void main() {
    v_uv = a_uv;
    gl_Position = vec4(a_pos, 0.0, 1.0);
}
#endif

#ifdef STORM_FRAGMENT_SHADER
precision highp float;
precision highp int;

uniform sampler2D u_tex;
uniform sampler2D u_prev_tex;
uniform vec2 u_emu_lcd_size;
uniform vec2 u_render_size;
uniform int u_display_mode;
uniform float u_lcd_is_grayscale;
uniform float u_integer_scaling;
uniform float u_color_correction_strength;
uniform vec3 u_red_color;
uniform vec3 u_green_color;
uniform vec3 u_blue_color;
uniform float u_input_gamma;
uniform float u_ghosting;

in vec2 v_uv;
out vec4 frag_color;

vec4 sample_color_correct(vec2 uv) {
    vec2 cuv = clamp(uv, vec2(0.0), vec2(1.0));
    vec4 curr = texture(u_tex, cuv);
    if (u_ghosting > 0.001) {
        vec4 prev = texture(u_prev_tex, cuv);
        curr = mix(curr, prev, clamp(u_ghosting * 0.55, 0.0, 0.65));
    }
    if (u_color_correction_strength > 0.001) {
        vec3 lin = pow(max(curr.rgb, vec3(0.0)), vec3(max(u_input_gamma, 1.0)));
        vec3 corrected = lin.r * u_red_color + lin.g * u_green_color + lin.b * u_blue_color;
        corrected = pow(clamp(corrected, 0.0, 1.0), vec3(1.0 / 2.2));
        curr.rgb = mix(curr.rgb, corrected, clamp(u_color_correction_strength, 0.0, 1.0));
    }
    return curr;
}

float dist_ycbcr(vec3 a, vec3 b) {
    const vec3 w = vec3(0.2627, 0.6780, 0.0593);
    vec3 d = a - b;
    float y = dot(d, w);
    float cb = (0.5 / (1.0 - w.b)) * (d.b - y);
    float cr = (0.5 / (1.0 - w.r)) * (d.r - y);
    return sqrt(y * y + cb * cb + cr * cr);
}

bool pix_eq(vec3 a, vec3 b) {
    return dist_ycbcr(a, b) < (30.0 / 255.0);
}

vec4 xbrz_lite_pass(vec2 invSize, vec2 texSize) {
    vec2 pos = fract(v_uv * texSize) - vec2(0.5);
    vec2 coord = v_uv - pos * invSize;
    vec3 cE = sample_color_correct(coord).rgb;
    vec3 cB = sample_color_correct(coord + vec2(0.0, -invSize.y)).rgb;
    vec3 cD = sample_color_correct(coord + vec2(-invSize.x, 0.0)).rgb;
    vec3 cF = sample_color_correct(coord + vec2(invSize.x, 0.0)).rgb;
    vec3 cH = sample_color_correct(coord + vec2(0.0, invSize.y)).rgb;
    vec3 res = cE;
    if (!pix_eq(cE, cF) && !pix_eq(cE, cH) && pix_eq(cF, cH)) {
        float w = smoothstep(0.0, 0.65, pos.x + pos.y);
        res = mix(res, mix(cF, cH, 0.5), w * 0.72);
    }
    if (!pix_eq(cE, cD) && !pix_eq(cE, cH) && pix_eq(cD, cH)) {
        float w = smoothstep(0.0, 0.65, -pos.x + pos.y);
        res = mix(res, mix(cD, cH, 0.5), w * 0.72);
    }
    if (!pix_eq(cE, cF) && !pix_eq(cE, cB) && pix_eq(cF, cB)) {
        float w = smoothstep(0.0, 0.65, pos.x - pos.y);
        res = mix(res, mix(cF, cB, 0.5), w * 0.72);
    }
    if (!pix_eq(cE, cD) && !pix_eq(cE, cB) && pix_eq(cD, cB)) {
        float w = smoothstep(0.0, 0.65, -pos.x - pos.y);
        res = mix(res, mix(cD, cB, 0.5), w * 0.72);
    }
    return vec4(res, 1.0);
}

void main() {
    vec2 texSize = max(u_emu_lcd_size, vec2(1.0));
    vec2 renSize = max(u_render_size, vec2(1.0));
    vec2 invSize = 1.0 / texSize;
    float smoothW = texSize.x / renSize.x;
    float smoothH = texSize.y / renSize.y;
    vec2 pixSub = fract(v_uv * texSize);

    vec4 sharpSample = sample_color_correct((floor(v_uv * texSize) + 0.5) * invSize);
    vec4 baseVal = sharpSample;
    if (u_integer_scaling <= 0.5 && u_display_mode != 0) {
        vec2 ip = (floor(v_uv * texSize - 0.5) + 0.5) * invSize;
        vec2 residual = fract(v_uv * texSize + 0.5);
        vec4 v0 = sample_color_correct(ip);
        vec4 v1 = sample_color_correct(ip + vec2(invSize.x, 0.0));
        vec4 v2 = sample_color_correct(ip + vec2(0.0, invSize.y));
        vec4 v3 = sample_color_correct(ip + invSize);
        vec2 sDim = vec2(smoothW, smoothH);
        vec2 alpha = vec2(
            smoothstep(0.5 - sDim.x * 0.5, 0.5 + sDim.x * 0.5, residual.x),
            smoothstep(0.5 - sDim.y * 0.5, 0.5 + sDim.y * 0.5, residual.y)
        );
        baseVal = mix(mix(v0, v1, alpha.x), mix(v2, v3, alpha.x), alpha.y);
    }

    vec4 outCol = baseVal;
    int mode = u_display_mode;

    if (mode == 0) {
        outCol = sharpSample;
    } else if (mode == 1) {
        vec2 sub = fract(v_uv * texSize - 0.5);
        vec2 ip = (floor(v_uv * texSize - 0.5) + 0.5) * invSize;
        vec4 v0 = sample_color_correct(ip);
        vec4 v1 = sample_color_correct(ip + vec2(invSize.x, 0.0));
        vec4 v2 = sample_color_correct(ip + vec2(0.0, invSize.y));
        vec4 v3 = sample_color_correct(ip + invSize);
        outCol = mix(mix(v0, v1, sub.x), mix(v2, v3, sub.x), sub.y);
    } else if (mode == 2) {
        // CRT Scanlines
        float scan = 0.78 + 0.22 * sin(pixSub.y * 6.2831853);
        float blend = mix(scan, 1.0, clamp(smoothH * 0.85, 0.0, 1.0));
        outCol.rgb *= blend;
    } else if (mode == 3) {
        // Sharp LCD Grid
        float gx = smoothstep(0.0, smoothW, pixSub.x) - smoothstep(1.0 - smoothW, 1.0, pixSub.x);
        float gy = smoothstep(0.0, smoothH, pixSub.y) - smoothstep(1.0 - smoothH, 1.0, pixSub.y);
        float grid = mix(0.68, 1.0, gx * gy);
        outCol = mix(vec4(baseVal.rgb * grid, 1.0), baseVal, clamp(smoothW, 0.0, 1.0));
    } else if (mode == 4) {
        // RGB Subpixel / CRT Shadow Mask
        float expn = 0.14;
        float swSub = smoothW * 1.45;
        float rf = smoothstep(0.0, swSub, pixSub.x) - smoothstep(0.33 - swSub, 0.33 + expn, pixSub.x);
        float gf = smoothstep(0.33 - expn * 0.5, 0.33 + swSub, pixSub.x) - smoothstep(0.66 - swSub, 0.66 + expn * 0.5, pixSub.x);
        float bf = smoothstep(0.66 - expn, 0.66 + swSub, pixSub.x) - smoothstep(1.0 - swSub, 1.0, pixSub.x);
        float scanY = (smoothstep(0.0, smoothH, pixSub.y) - smoothstep(1.0 - smoothH, 1.0, pixSub.y)) * 0.24 + 0.76;
        vec3 subCol = baseVal.rgb;
        subCol.r *= clamp(mix(0.62, 1.0, rf) * 1.28, 0.0, 1.0);
        subCol.g *= clamp(mix(0.62, 1.0, gf) * 1.28, 0.0, 1.0);
        subCol.b *= clamp(mix(0.62, 1.0, bf) * 1.28, 0.0, 1.0);
        subCol *= scanY;
        outCol = vec4(mix(subCol, baseVal.rgb, clamp(smoothW * 2.5, 0.0, 1.0)), 1.0);
    } else if (mode == 5) {
        // xBRZ-Lite
        outCol = xbrz_lite_pass(invSize, texSize);
    } else if (mode == 6) {
        // Sharp Bilinear (Quilez)
        vec2 scale = max(floor(renSize / texSize), vec2(1.0));
        vec2 region = 0.5 - (0.5 / scale);
        vec2 texel = v_uv * texSize;
        vec2 dist = fract(texel) - 0.5;
        vec2 modTexel = floor(texel) + (dist - clamp(dist, -region, region)) * scale + 0.5;
        outCol = sample_color_correct(modTexel * invSize);
    } else if (mode == 9) {
        // Dot Matrix LCD
        float d = length(pixSub - vec2(0.5));
        float dotMask = mix(1.0, 0.70, smoothstep(0.32, 0.54, d));
        outCol.rgb = mix(sharpSample.rgb * dotMask, sharpSample.rgb, clamp(smoothW, 0.0, 1.0));
    }

    if (u_lcd_is_grayscale > 0.5) {
        float luma = dot(outCol.rgb, vec3(0.299, 0.587, 0.114));
        outCol.rgb = vec3(luma);
    }
    frag_color = vec4(clamp(outCol.rgb, 0.0, 1.0), 1.0);
}
#endif
""".trimIndent()
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val coreLock = ReentrantLock()
    private val vkLock = ReentrantLock()

    private var nativeHandle: Long = 0L
    private var romEntry: RomEntry? = null
    private var activeSystem: ConsoleSystem = ConsoleSystem.TG16
    private val activeSystemState = androidx.compose.runtime.mutableStateOf(ConsoleSystem.TG16)
    private var glView: GLSurfaceView? = null
    private var vkView: SurfaceView? = null
    @Volatile private var glSurfaceW: Int = 1
    @Volatile private var glSurfaceH: Int = 1
    @Volatile private var vkSurfaceW: Int = 1
    @Volatile private var vkSurfaceH: Int = 1
    private data class ViewportSnapshot(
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

    @Volatile private var activeViewportLeft: Float = 0f
    @Volatile private var activeViewportTop: Float = 0f
    @Volatile private var activeViewportRight: Float = 0f
    @Volatile private var activeViewportBottom: Float = 0f
    @Volatile private var activeContainerW: Int = 0
    @Volatile private var activeContainerH: Int = 0
    @Volatile private var activeViewportSnapshot: ViewportSnapshot? = null

    private val useVulkanState = androidx.compose.runtime.mutableStateOf(false)
    private val vulkanReady = AtomicBoolean(false)
    private val pendingVkRender = AtomicBoolean(false)
    @Volatile private var displayRefreshHz: Float = 60f
    @Volatile private var activeGraphicsBackend: Int = 0
    @Volatile private var activeCustomDriverPath: String = ""

    private val isPaused = AtomicBoolean(false)
    private val isRunning = AtomicBoolean(false)
    private val fastForward = AtomicBoolean(false)
    private val touchKeyMask = AtomicInteger(0)
    private val physicalKeyMask = AtomicInteger(0)
    private val rightStickKeyMask = AtomicInteger(0)
    private val rightStickVisualKeyMaskState = androidx.compose.runtime.mutableIntStateOf(0)
    private val rightStickDeflectedState = mutableStateOf(false)
    private val necMouseEnabledState = mutableStateOf(false)
    private val slowMotionActiveState = mutableStateOf(false)
    private val slowMotionSpeedState = mutableFloatStateOf(0.5f)
    @Volatile private var slowMotionActiveFlag = false
    @Volatile private var slowMotionSpeedFactor = 0.5f
    @Volatile private var physLx: Float = 0f
    @Volatile private var physLy: Float = 0f
    @Volatile private var physRx: Float = 0f
    @Volatile private var physRy: Float = 0f
    @Volatile private var virtRx: Float = 0f
    @Volatile private var virtRy: Float = 0f
    @Volatile private var nativeMouseCurrentlyEnabled = false
    @Volatile private var targetFps: Float = 60.0f
    private var mouseAccumX: Float = 0f
    private var mouseAccumY: Float = 0f
    private var trackpadAccumX: Float = 0f
    private var trackpadAccumY: Float = 0f
    private val cursorNormXState = mutableFloatStateOf(0.5f)
    private val cursorNormYState = mutableFloatStateOf(0.5f)
    private var rightStickHotkeyLatch: Int = 0
    @Volatile private var mouseButtonsMask: Int = 0
    private var lastMouseX: Float = Float.NaN
    private var lastMouseY: Float = Float.NaN

    private var emuThread: Thread? = null
    private var sensorManager: SensorManager? = null
    private var powerManager: PowerManager? = null
    private var thermalListenerObj: Any? = null
    private var sessionStartMs = 0L
    private val isThermalThrottled = AtomicBoolean(false)
    @Volatile private var isActivityResumed = false
    @Volatile private var activeDepth3dMode = 0
    @Volatile private var depthUsesRotationVector = false
    @Volatile private var hasDepthBaseline = false
    @Volatile private var baseDepthPitch = 0f
    @Volatile private var baseDepthRoll = 0f
    @Volatile private var smoothDepthTiltX = 0f
    @Volatile private var smoothDepthTiltY = 0f
    private val depthRotMatrix = FloatArray(9)
    private val depthRemappedMatrix = FloatArray(9)
    private val depthOrientAngles = FloatArray(3)

    private val showPauseMenuState = androidx.compose.runtime.mutableStateOf(false)
    private val isGamepadConnectedState = androidx.compose.runtime.mutableStateOf(false)
    private var inputManager: InputManager? = null
    private val inputDeviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refreshConnectedGamepads()
        override fun onInputDeviceRemoved(deviceId: Int) = refreshConnectedGamepads()
        override fun onInputDeviceChanged(deviceId: Int) = refreshConnectedGamepads()
    }

    private fun refreshConnectedGamepads() {
        val connected = runCatching {
            InputDevice.getDeviceIds().any { id ->
                val d = InputDevice.getDevice(id) ?: return@any false
                if (d.isVirtual) return@any false
                val src = d.sources
                val isPad = ((src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) ||
                    ((src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK)
                isPad && d.hasKeys(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B).any { it }
            }
        }.getOrDefault(false)
        isGamepadConnectedState.value = connected
    }
    private val showSkinPickerState = androidx.compose.runtime.mutableStateOf(false)
    private val showOverlayPickerState = androidx.compose.runtime.mutableStateOf(false)
    private val showRamFinderState = androidx.compose.runtime.mutableStateOf(false)
    private val showRaAccountState = androidx.compose.runtime.mutableStateOf(false)
    private val showNecKeyboardState = androidx.compose.runtime.mutableStateOf(false)
    private val showSwapMediaDialogState = androidx.compose.runtime.mutableStateOf(false)
    private val missingBiosInfoState = androidx.compose.runtime.mutableStateOf<SystemBiosInfo?>(null)
    private val mediaSlotLabelsState = androidx.compose.runtime.mutableStateOf<Map<Int, String>>(emptyMap())
    private var pendingSwapSlot: Int = 0

    private val activeCoreLabelState = androidx.compose.runtime.mutableStateOf("STORM CORE")
    private val activeBackendLabelState = androidx.compose.runtime.mutableStateOf("GLES")
    private val rewindFramesState = androidx.compose.runtime.mutableIntStateOf(0)
    private val statusToastState = androidx.compose.runtime.mutableStateOf<String?>(null)
    private val raSessionState = androidx.compose.runtime.mutableStateOf<RaGameSession?>(null)
    private val raHardcoreActive = AtomicBoolean(false)
    private val raHardcoreActiveState = androidx.compose.runtime.mutableStateOf(false)
    private val showSwitchToHardcoreDialogState = androidx.compose.runtime.mutableStateOf(false)
    private val raStartupBannerState = androidx.compose.runtime.mutableStateOf<Pair<RaGameSession, Boolean>?>(null)
    private val raUnlockToastState = androidx.compose.runtime.mutableStateOf<RaUnlockToastData?>(null)
    private val raMeasuredPillState = androidx.compose.runtime.mutableStateOf<String?>(null)
    private val raActiveLeaderboardState = androidx.compose.runtime.mutableStateOf<RaActiveLeaderboardData?>(null)
    private val raPrimedMapState = androidx.compose.runtime.mutableStateOf<Map<Int, RaAchievementBadge>>(emptyMap())
    private val raMeasuredMapState = androidx.compose.runtime.mutableStateOf<Map<Int, RaMeasuredProgress>>(emptyMap())
    private val raRichPresenceState = androidx.compose.runtime.mutableStateOf("")
    @Volatile private var activeRaHash: String = ""
    @Volatile private var lastRaLoggedInState = false
    private var raPollJob: Job? = null
    private var raPingJob: Job? = null
    private var raBannerJob: Job? = null
    private var raUnlockToastJob: Job? = null
    private var raMeasuredPillJob: Job? = null
    private val videoWidthState = androidx.compose.runtime.mutableIntStateOf(256)
    private val videoHeightState = androidx.compose.runtime.mutableIntStateOf(240)

    private val patchPickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) applySoftPatchFromUri(uri)
    }

    private val mediaSwapLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) swapMediaFromUri(pendingSwapSlot, uri)
        if (reopenPauseAfterMediaSwap) {
            reopenPauseAfterMediaSwap = false
            setPaused(true)
        }
    }

    private var reopenPauseAfterMediaSwap = false
    private var periodicAutoSaveJob: Job? = null
    private var lastPeriodicAutoSaveMs: Long = 0L

    @Volatile private var activeRotationDeg = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) {
            AppOrientationManager.applyToActivity(this)
        }
        AppThemeManager.applyEdgeToEdgeTheme(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        AppThemeManager.applyImmersiveFullscreen(this)

        val rawJson = intent.getStringExtra(EXTRA_ROM_JSON)
        romEntry = rawJson?.let { runCatching { json.decodeFromString<RomEntry>(it) }.getOrNull() }
        val rom = romEntry ?: run {
            Toast.makeText(this, getString(R.string.toast_open_rom_fail), Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        updateActiveSystem(rom.consoleSystem)

        inputManager = getSystemService(Context.INPUT_SERVICE) as? InputManager
        refreshConnectedGamepads()
        inputManager?.registerInputDeviceListener(inputDeviceListener, null)
        com.stormgrafx.emulator.data.BiosRepository.ensureBundledBiosExtracted(this)
        ShaderRepository.ensureBuiltInShaders(this)

        val initOverlay = GrafxPrefs.getOverlayProfile(activeSystem)
        activeCoreLabelState.value = "STORM CORE"

        refreshDisplayHz()
        val initCfg = GrafxPrefs.coreConfigState.value
        activeGraphicsBackend = initCfg.graphicsBackend
        activeCustomDriverPath = initCfg.customVulkanDriverPath
        val wantVulkan = initCfg.graphicsBackend == 1
        useVulkanState.value = wantVulkan
        activeBackendLabelState.value = if (wantVulkan) "Vulkan" else "GLES"
        if (wantVulkan && initCfg.customVulkanDriverPath.isNotBlank()) {
            configureMaliVulkanEnvIfNeeded(initCfg.customVulkanDriverPath)
        }
        refreshTelemetryAsync(wantVulkan)

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager

        val glSurface = createGlSurfaceView()
        glView = glSurface

        val vkSurface = createVulkanSurfaceView()
        vkView = vkSurface

        setContent {
            val currentSystem = activeSystemState.value
            val initOverlayForTheme = GrafxPrefs.overlayStates[currentSystem]?.value
                ?: GrafxPrefs.getOverlayProfile(currentSystem)
            val systemThemeOverride = remember(initOverlayForTheme.uiThemeKey) {
                initOverlayForTheme.uiThemeKey.takeIf { it.isNotBlank() }?.let { Theme.fromPreference(it) }
            }
            StormWatermelonTheme(themeOverride = systemThemeOverride) {
                val skinKey = GrafxPrefs.skinStates[currentSystem]?.value
                    ?: GrafxPrefs.defaultSkinFor(currentSystem)
                val skinDim = GrafxPrefs.skinDimmingStates[currentSystem]?.intValue ?: 100
                val overlayProfile = GrafxPrefs.overlayStates[currentSystem]?.value
                    ?: GrafxPrefs.getOverlayProfile(currentSystem)
                val coreCfg = GrafxPrefs.coreConfigState.value
                val aspectMode = coreCfg.aspectMode
                val isVulkanActive = useVulkanState.value
                val showKeyboard = showNecKeyboardState.value

                LaunchedEffect(overlayProfile.retroArchShaderPath) {
                    if (nativeHandle != 0L) {
                        applyRetroArchShaderWithParams(overlayProfile.retroArchShaderPath.ifBlank { null })
                    }
                }

                LaunchedEffect(
                    overlayProfile.shaderOverlay,
                    coreCfg.fsrSharpness,
                    coreCfg.fsrQualityMode,
                    coreCfg.frameGenerationEnabled,
                    coreCfg.upscaleMode,
                    coreCfg.depth3dMode,
                    coreCfg.depth3dStrength,
                ) {
                    syncPostProcessConfig()
                    requestVideoRender()
                }

                BackHandler {
                    when {
                        missingBiosInfoState.value != null -> finish()
                        showSwapMediaDialogState.value -> dismissSwapMediaDialog()
                        showKeyboard -> showNecKeyboardState.value = false
                        else -> togglePauseMenu()
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                ) {
                    val density = LocalDensity.current
                    val wPx = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(1)
                    val hPx = with(density) { maxHeight.toPx() }.roundToInt().coerceAtLeast(1)
                    val isLandscape = wPx > hPx
                    val activeScreenCfg = if (isLandscape) overlayProfile.landscapeScreen else overlayProfile.portraitScreen

                    LaunchedEffect(activeScreenCfg.rotationDeg) {
                        activeRotationDeg = activeScreenCfg.rotationDeg
                        requestVideoRender()
                    }

                    val isArtisticBezel = BezelRepository.isImageBezelKey(skinKey)
                    val isFullscreenMode = activeScreenCfg.screenPreset == 1 ||
                        activeScreenCfg.screenPreset == 2 ||
                        (activeScreenCfg.useCustom && activeScreenCfg.widthFraction >= 0.96f && activeScreenCfg.heightFraction >= 0.88f)
                    val isHiddenByFullscreen = if (isArtisticBezel) {
                        activeScreenCfg.hideSkinInFullscreen && activeScreenCfg.screenPreset == 2
                    } else {
                        isFullscreenMode && activeScreenCfg.hideSkinInFullscreen
                    }
                    val effectiveSkinKey = if (overlayProfile.enable3dShell && !isHiddenByFullscreen) {
                        skinKey
                    } else {
                        GrafxSkinId.NONE.key
                    }
                    val effectiveSkinId = remember(effectiveSkinKey, currentSystem, overlayProfile.enable3dShell, isHiddenByFullscreen) {
                        if (overlayProfile.enable3dShell && !isHiddenByFullscreen && !BezelRepository.isImageBezelKey(effectiveSkinKey)) {
                            GrafxSkinId.fromKey(effectiveSkinKey, currentSystem)
                        } else {
                            GrafxSkinId.NONE
                        }
                    }
                    val layoutDirection = LocalLayoutDirection.current
                    val safeDrawingInsets = WindowInsets.safeDrawing
                    val statusTopSafePx = safeDrawingInsets.getTop(density).toFloat()
                        .coerceAtLeast(stormTopSystemBarInsets().getTop(density).toFloat())
                    val safeLeftPx = safeDrawingInsets.getLeft(density, layoutDirection).toFloat()
                    val safeRightPx = safeDrawingInsets.getRight(density, layoutDirection).toFloat()
                    val safeBottomPx = safeDrawingInsets.getBottom(density).toFloat()

                    val coreCfgNow = GrafxPrefs.coreConfigState.value
                    val hideGameplayForGamepad = coreCfgNow.hideTouchOnGamepad && isGamepadConnectedState.value
                    val touchVisible = coreCfgNow.showTouchControls &&
                        (!hideGameplayForGamepad || coreCfgNow.keepHotkeysOnGamepad)
                    val showGameplayControls = !hideGameplayForGamepad

                    val screenRect = remember(
                        wPx, hPx, currentSystem, effectiveSkinId, effectiveSkinKey, aspectMode,
                        videoWidthState.intValue, videoHeightState.intValue, activeScreenCfg,
                        statusTopSafePx, safeLeftPx, safeRightPx, safeBottomPx,
                        touchVisible, showGameplayControls,
                    ) {
                        computeGameViewportRect(
                            containerW = wPx,
                            containerH = hPx,
                            system = currentSystem,
                            skinId = effectiveSkinId,
                            aspectMode = aspectMode,
                            nativeW = videoWidthState.intValue,
                            nativeH = videoHeightState.intValue,
                            customScreen = activeScreenCfg,
                            skinKey = effectiveSkinKey,
                            statusTopSafePx = statusTopSafePx,
                            safeLeftPx = safeLeftPx,
                            safeRightPx = safeRightPx,
                            safeBottomPx = safeBottomPx,
                            reserveLandscapeSideRails = touchVisible && showGameplayControls,
                            reserveTopHotkeyBar = touchVisible,
                        )
                    }

                    LaunchedEffect(
                        wPx, hPx, screenRect, currentSystem, effectiveSkinKey, effectiveSkinId,
                        aspectMode, videoWidthState.intValue, videoHeightState.intValue,
                        statusTopSafePx, safeLeftPx, safeRightPx, safeBottomPx,
                        touchVisible, showGameplayControls,
                    ) {
                        activeViewportSnapshot = ViewportSnapshot(
                            system = currentSystem,
                            skinKey = effectiveSkinKey,
                            skinId = effectiveSkinId,
                            aspectMode = aspectMode,
                            nativeW = videoWidthState.intValue,
                            nativeH = videoHeightState.intValue,
                            statusTopSafePx = statusTopSafePx,
                            safeLeftPx = safeLeftPx,
                            safeRightPx = safeRightPx,
                            safeBottomPx = safeBottomPx,
                            reserveLandscapeSideRails = touchVisible && showGameplayControls,
                            reserveTopHotkeyBar = touchVisible,
                        )
                        activeContainerW = wPx
                        activeContainerH = hPx
                        activeViewportLeft = screenRect.left
                        activeViewportTop = screenRect.top
                        activeViewportRight = screenRect.right
                        activeViewportBottom = screenRect.bottom
                        requestVideoRender()
                    }

                    val trackpadModifier = if (currentSystem.isComputer && necMouseEnabledState.value) {
                        Modifier.pointerInput(currentSystem, screenRect, necMouseEnabledState.value) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downPos = down.position
                                var lastPos = downPos
                                var totalMoved = 0f
                                val downTimeMs = System.currentTimeMillis()
                                val vw = screenRect.width.coerceAtLeast(1f)
                                val vh = screenRect.height.coerceAtLeast(1f)
                                cursorNormXState.floatValue = ((downPos.x - screenRect.left) / vw).coerceIn(0f, 1f)
                                cursorNormYState.floatValue = ((downPos.y - screenRect.top) / vh).coerceIn(0f, 1f)
                                do {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                                    if (change == null || !change.pressed) break
                                    val curPos = change.position
                                    val deltaX = curPos.x - lastPos.x
                                    val deltaY = curPos.y - lastPos.y
                                    lastPos = curPos
                                    totalMoved += hypot(deltaX, deltaY)
                                    cursorNormXState.floatValue = ((curPos.x - screenRect.left) / vw).coerceIn(0f, 1f)
                                    cursorNormYState.floatValue = ((curPos.y - screenRect.top) / vh).coerceIn(0f, 1f)
                                    if (deltaX != 0f || deltaY != 0f) {
                                        change.consume()
                                        val refW = videoWidthState.intValue.coerceAtLeast(256).toFloat()
                                        val refH = videoHeightState.intValue.coerceAtLeast(200).toFloat()
                                        trackpadAccumX += deltaX * (refW / vw)
                                        trackpadAccumY += deltaY * (refH / vh)
                                        val dx = trackpadAccumX.toInt()
                                        val dy = trackpadAccumY.toInt()
                                        trackpadAccumX -= dx
                                        trackpadAccumY -= dy
                                        if (dx != 0 || dy != 0) {
                                            sendMouseEvent(dx, dy, mouseButtonsMask)
                                        }
                                    }
                                } while (true)
                                val elapsedMs = System.currentTimeMillis() - downTimeMs
                                if (totalMoved < viewConfiguration.touchSlop && elapsedMs <= 280L) {
                                    activityScope.launch {
                                        sendMouseClick(buttonBit = 1)
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    }

                    Box(modifier = Modifier.fillMaxSize().then(trackpadModifier)) {
                        if (isVulkanActive) {
                            AndroidView(
                                factory = { vkSurface },
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            AndroidView(
                                factory = { glSurface },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        if (currentSystem.isComputer &&
                            necMouseEnabledState.value &&
                            coreCfg.showTouchMouseCrosshair &&
                            screenRect.width > 4f &&
                            screenRect.height > 4f
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cx = screenRect.left + cursorNormXState.floatValue.coerceIn(0f, 1f) * screenRect.width
                                val cy = screenRect.top + cursorNormYState.floatValue.coerceIn(0f, 1f) * screenRect.height
                                val reticleCenter = Offset(cx, cy)
                                drawCircle(
                                    color = Color(0xFF00E5FF),
                                    radius = 12f,
                                    center = reticleCenter,
                                    style = Stroke(width = 2.2f),
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 2.6f,
                                    center = reticleCenter,
                                )
                                drawLine(Color.White.copy(alpha = 0.85f), Offset(cx, cy - 16f), Offset(cx, cy - 8f), strokeWidth = 1.6f)
                                drawLine(Color.White.copy(alpha = 0.85f), Offset(cx, cy + 8f), Offset(cx, cy + 16f), strokeWidth = 1.6f)
                                drawLine(Color.White.copy(alpha = 0.85f), Offset(cx - 16f, cy), Offset(cx - 8f, cy), strokeWidth = 1.6f)
                                drawLine(Color.White.copy(alpha = 0.85f), Offset(cx + 8f, cy), Offset(cx + 16f, cy), strokeWidth = 1.6f)
                            }
                        }
                    }

                    if (effectiveSkinId != GrafxSkinId.NONE || BezelRepository.isImageBezelKey(effectiveSkinKey)) {
                        ConsoleSkinOverlayView(
                            skinId = effectiveSkinId,
                            screenRect = screenRect,
                            dimmingPercent = skinDim,
                            modifier = Modifier.fillMaxSize(),
                            skinKey = effectiveSkinKey,
                        )
                    }

                    val effectiveRightStickMode = resolveEffectiveRightStickMode(overlayProfile, currentSystem)
                    AnimatedVisibility(
                        visible = touchVisible,
                        enter = fadeIn(tween(200)),
                        exit = fadeOut(tween(200)),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                    VirtualGamepadOverlay(
                        system = currentSystem,
                        profile = overlayProfile,
                        fastForwardActive = fastForward.get(),
                        onKeyMaskChanged = { mask ->
                            touchKeyMask.set(mask)
                            pushCombinedKeys()
                        },
                        onQuickSave = { saveStateSlot(0) },
                        onQuickLoad = { loadStateSlot(0) },
                        onToggleFastForward = { toggleFastForward() },
                        onRewindTap = { performRewindStep() },
                        onOpenMenu = { togglePauseMenu() },
                        keyboardVisible = showKeyboard,
                        onToggleKeyboard = { toggleNecKeyboard() },
                        onSwapMedia = {
                            reopenPauseAfterMediaSwap = false
                            showSwapMediaDialogState.value = true
                        },
                        onRightStickChanged = { rx, ry -> updateVirtualRightStick(rx, ry) },
                        onRightStickClick = { handleRightStickClick(pressed = true, momentary = true) },
                        onScreenshotClick = { captureAndSaveScreenshot() },
                        onTranslateClick = { triggerAutoTranslator() },
                        onToggleSixButtons = { toggleSixButtonMode(currentSystem) },
                        onToggleMouseMode = { toggleNecMouseMode() },
                        isMouseModeActive = necMouseEnabledState.value,
                        onMouseLeftChanged = { pressed -> setMouseButton(1, pressed) },
                        onMouseRightChanged = { pressed -> setMouseButton(2, pressed) },
                        externalHighlightedKeys = rightStickVisualKeyMaskState.intValue,
                        showGameplayControls = showGameplayControls,
                    )
                    }

                    if (rightStickDeflectedState.value &&
                        effectiveRightStickMode != RightStickMode.OFF &&
                        !showPauseMenuState.value
                    ) {
                        val pillText = when (effectiveRightStickMode) {
                            RightStickMode.NEC_MOUSE -> "R-STICK: MOUSE"
                            RightStickMode.FACE_BUTTONS -> "R-STICK: I-IV"
                            RightStickMode.DPAD_MIRROR -> "R-STICK: D-PAD"
                            RightStickMode.HOTKEYS -> "R-STICK: HOTKEYS"
                            RightStickMode.AUTO, RightStickMode.OFF -> ""
                        }
                        if (pillText.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .stormTopSystemBarPadding()
                                    .padding(top = 10.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xCC0A0D16))
                                    .border(1.dp, Color(0x9900E5FF), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = pillText,
                                    color = Color(0xFF00E5FF),
                                    fontFamily = WatermelonMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = currentSystem.isComputer && showKeyboard,
                        enter = fadeIn() + slideInVertically { it },
                        exit = fadeOut() + slideOutVertically { it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .stormHorizontalSafePadding()
                            .stormBottomSystemBarPadding(),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            NecMouseControlStrip(
                                onLeftClick = { activityScope.launch { sendMouseClick(1) } },
                                onRightClick = { activityScope.launch { sendMouseClick(2) } },
                            )
                            OnScreenNecKeyboard(
                                onKeyEvent = { scancode, pressed ->
                                    coreLock.withLock {
                                        if (nativeHandle != 0L) {
                                            NativeCore.nativeSendKey(nativeHandle, scancode, pressed)
                                        }
                                    }
                                },
                                onClose = { showNecKeyboardState.value = false },
                            )
                        }
                    }

                    // RetroAchievements Section E Startup Mode Banner
                    AnimatedVisibility(
                        visible = raStartupBannerState.value != null,
                        enter = fadeIn() + slideInVertically { -it },
                        exit = fadeOut() + slideOutVertically { -it },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .stormTopSystemBarPadding()
                            .stormHorizontalSafePadding()
                            .padding(top = 12.dp, start = 16.dp, end = 16.dp),
                    ) {
                        raStartupBannerState.value?.let { (sess, hc) ->
                            RaStartupSessionBanner(session = sess, hardcore = hc)
                        }
                    }

                    // RetroAchievements Achievement Unlocked Toast
                    val notifAlign = if (GrafxPrefs.getRaNotifPosition() == "bottom") Alignment.BottomCenter else Alignment.TopCenter
                    AnimatedVisibility(
                        visible = raUnlockToastState.value != null,
                        enter = fadeIn() + slideInVertically { if (notifAlign == Alignment.TopCenter) -it else it },
                        exit = fadeOut() + slideOutVertically { if (notifAlign == Alignment.TopCenter) -it else it },
                        modifier = Modifier
                            .align(notifAlign)
                            .then(
                                if (notifAlign == Alignment.TopCenter) Modifier.stormTopSystemBarPadding()
                                else Modifier.stormBottomSystemBarPadding()
                            )
                            .stormHorizontalSafePadding()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                    ) {
                        raUnlockToastState.value?.let { toast ->
                            RaUnlockToastCard(toast = toast)
                        }
                    }

                    // RetroAchievements Primed Challenge Indicators
                    if (GrafxPrefs.isRaChallengeIndicators() && raPrimedMapState.value.isNotEmpty()) {
                        RaChallengeOverlayStrip(
                            primed = raPrimedMapState.value.values.toList(),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .stormTopSystemBarPadding()
                                .stormHorizontalSafePadding()
                                .padding(top = 12.dp, end = 12.dp),
                        )
                    }

                    // RetroAchievements Measured Progress Pill
                    if (GrafxPrefs.isRaProgressIndicators()) {
                        raMeasuredPillState.value?.let { pillText ->
                            RaMeasuredPill(
                                text = pillText,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .stormTopSystemBarPadding()
                                    .stormHorizontalSafePadding()
                                    .padding(top = 12.dp, start = 12.dp),
                            )
                        }
                    }

                    // RetroAchievements Active Leaderboard Tracker Pill
                    if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
                        raActiveLeaderboardState.value?.let { lbData ->
                            RaLeaderboardTrackerPill(
                                lb = lbData,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .stormBottomSystemBarPadding()
                                    .stormHorizontalSafePadding()
                                    .padding(end = 12.dp, bottom = 14.dp),
                            )
                        }
                    }

                    statusToastState.value?.let { msg ->
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .stormBottomSystemBarPadding()
                                .stormHorizontalSafePadding()
                                .padding(bottom = 24.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xD90A0D16))
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(msg, color = Color(0xFF00E5FF), fontFamily = WatermelonMono, fontSize = 12.sp)
                        }
                    }

                    if (showPauseMenuState.value) {
                        val coverPath = remember(rom) {
                            BoxArtRepository.getCachedBoxArtPath(this@EmulatorActivity, rom, allowLibretro = true, allowRa = true)
                        }
                        PauseMenuOverlay(
                            rom = rom,
                            system = currentSystem,
                            boxArtPath = coverPath,
                            sessionStartMs = sessionStartMs,
                            activeCoreName = activeCoreLabelState.value,
                            activeBackendLabel = activeBackendLabelState.value,
                            fastForwardActive = fastForward.get(),
                            rewindAvailableFrames = rewindFramesState.intValue,
                            raSession = raSessionState.value,
                            raHardcoreActive = raHardcoreActiveState.value,
                            raRichPresence = raRichPresenceState.value,
                            raPrimedIds = raPrimedMapState.value.keys,
                            raMeasuredMap = raMeasuredMapState.value,
                            nativeHandle = nativeHandle,
                            keyboardVisible = showKeyboard,
                            slowMotionActive = slowMotionActiveState.value,
                            slowMotionSpeed = slowMotionSpeedState.floatValue,
                            rightStickMode = overlayModeToPauseInt(overlayProfile.rightStickMode, currentSystem),
                            necMouseEnabled = necMouseEnabledState.value,
                            onResume = { setPaused(false) },
                            onQuickSave = { slot -> saveStateSlot(slot) },
                            onQuickLoad = { slot -> loadStateSlot(slot) },
                            onSaveSlot = { slot -> saveStateSlot(slot) },
                            onLoadSlot = { slot -> loadStateSlot(slot) },
                            onRewindStep = { performRewindStep() },
                            onToggleFastForward = { toggleFastForward(showFeedback = false) },
                            onSelectSlowMotionSpeed = { speed -> selectSlowMotionSpeed(speed) },
                            onDisableSlowMotion = { disableSlowMotion() },
                            onFrameAdvance = { performFrameAdvance() },
                            onLoadPeriodicAutosave = { loadPeriodicAutosave() },
                            onRightStickModeChanged = { modeInt -> applyPauseRightStickMode(currentSystem, modeInt) },
                            onToggleNecMouse = { enabled -> toggleNecMouseMode(enabled) },
                            onToggleHardcoreMode = { targetHc -> requestRaModeSwitch(targetHc) },
                            onHardcoreBlocked = { msg -> showToast(msg) },
                            onOpenSkinPicker = { showSkinPickerState.value = true },
                            onOpenOverlayPicker = { showOverlayPickerState.value = true },
                            onOpenLayoutEditor = {
                                val intent = Intent(this@EmulatorActivity, LayoutEditorActivity::class.java).apply {
                                    putExtra("system", currentSystem.name)
                                }
                                startActivity(intent)
                            },
                            onOpenRamFinder = {
                                if (raHardcoreActive.get()) {
                                    showToast(getString(R.string.ra_hardcore_blocked_ram_finder))
                                } else {
                                    showRamFinderState.value = true
                                }
                            },
                            onOpenRaAccount = { showRaAccountState.value = true },
                            onConfigApplied = { applyCoreConfig() },
                            onCheatsUpdated = { list -> applyCheats(list) },
                            onApplySoftPatch = {
                                if (raHardcoreActive.get()) {
                                    showToast(getString(R.string.ra_hardcore_blocked_patch))
                                } else {
                                    patchPickerLauncher.launch(arrayOf("*/*"))
                                }
                            },
                            onToggleKeyboard = {
                                setPaused(false)
                                toggleNecKeyboard()
                            },
                            onSwapMedia = { openSwapMediaDialogFromPause() },
                            onTakeScreenshot = { captureAndSaveScreenshot() },
                            onOpenSettings = {
                                startActivity(
                                    Intent(this@EmulatorActivity, SettingsActivity::class.java).apply {
                                        putExtra("in_game", true)
                                    },
                                )
                            },
                            onReset = {
                                coreLock.withLock {
                                    if (nativeHandle != 0L) {
                                        NativeCore.nativeReset(nativeHandle)
                                        NativeCore.raReset(nativeHandle)
                                    }
                                }
                                raPrimedMapState.value = emptyMap()
                                raMeasuredMapState.value = emptyMap()
                                raActiveLeaderboardState.value = null
                                setPaused(false)
                            },
                            onExit = {
                                flushSram()
                                finish()
                            },
                        )
                    }

                    if (showSwapMediaDialogState.value) {
                        SwapMediaDialog(
                            system = currentSystem,
                            slotLabels = mediaSlotLabelsState.value,
                            onInsert = { slot ->
                                showSwapMediaDialogState.value = false
                                launchMediaSwapPicker(slot)
                            },
                            onEject = { slot ->
                                ejectMediaSlot(slot)
                            },
                            onDismiss = { dismissSwapMediaDialog() },
                        )
                    }

                    missingBiosInfoState.value?.let { biosInfo ->
                        MissingBiosPreLaunchDialog(
                            biosInfo = biosInfo,
                            onOpenBiosManager = {
                                val intent = Intent(this@EmulatorActivity, SettingsActivity::class.java).apply {
                                    putExtra("open_bios_manager", true)
                                }
                                startActivity(intent)
                            },
                            onRetry = {
                                checkBiosAndBoot(rom)
                            },
                            onExit = { finish() },
                        )
                    }

                    if (showSkinPickerState.value) {
                        ConsoleSkinPickerDialog(
                            initialSystem = currentSystem,
                            onDismiss = { showSkinPickerState.value = false },
                        )
                    }

                    if (showOverlayPickerState.value) {
                        OverlayPickerDialog(
                            initialSystem = currentSystem,
                            onShaderChanged = { sys, path ->
                                if (sys == currentSystem && nativeHandle != 0L) {
                                    applyRetroArchShaderWithParams(path.ifBlank { null })
                                    requestVideoRender()
                                }
                            },
                            onDismiss = { showOverlayPickerState.value = false },
                        )
                    }

                    if (showRamFinderState.value) {
                        val romKey = remember(rom) { RomRepository.getRomStorageKey(rom) }
                        RamCheatFinderDialog(
                            system = currentSystem,
                            onResetSearch = { region, valueSize ->
                                coreLock.withLock {
                                    if (nativeHandle != 0L) {
                                        NativeCore.nativeMemSearchReset(nativeHandle, region, valueSize)
                                    } else 0
                                }
                            },
                            onFilterSearch = { op, target ->
                                coreLock.withLock {
                                    if (nativeHandle != 0L) {
                                        NativeCore.nativeMemSearchFilter(nativeHandle, op, target)
                                    } else 0
                                }
                            },
                            onFetchResults = {
                                coreLock.withLock {
                                    if (nativeHandle == 0L) emptyList() else {
                                        val addrs = IntArray(64)
                                        val vals = IntArray(64)
                                        val count = NativeCore.nativeMemSearchGetResults(nativeHandle, addrs, vals).coerceIn(0, 64)
                                        (0 until count).map { idx ->
                                            RamSearchHit(addrs[idx], vals[idx])
                                        }
                                    }
                                }
                            },
                            onWriteValue = { region, offset, value, sizeBytes ->
                                coreLock.withLock {
                                    nativeHandle != 0L && NativeCore.nativeWriteMemory(nativeHandle, region, offset, value, sizeBytes) == 0
                                }
                            },
                            onAddAsCheat = { name, code ->
                                val cur = GrafxPrefs.getCheatsForRom(romKey)
                                val next = cur + CheatItem(UUID.randomUUID().toString(), name, code, true)
                                GrafxPrefs.saveCheatsForRom(romKey, next)
                                applyCheats(next)
                            },
                            onDismiss = { showRamFinderState.value = false },
                        )
                    }

                    if (showRaAccountState.value) {
                        RetroAchievementsAccountDialog(
                            onHardcoreChanged = { wantsHardcore ->
                                if (raSessionState.value != null || RetroAchievementsClient.isLoggedIn()) {
                                    requestRaModeSwitch(wantsHardcore)
                                } else {
                                    GrafxPrefs.setRaHardcore(wantsHardcore)
                                    if (wantsHardcore) GrafxPrefs.setRaRichPresence(true)
                                }
                            },
                            onDismiss = {
                                showRaAccountState.value = false
                                refreshRaSessionAsync()
                            },
                        )
                    }

                    if (showSwitchToHardcoreDialogState.value) {
                        RaSwitchToHardcoreConfirmDialog(
                            onConfirm = {
                                showSwitchToHardcoreDialogState.value = false
                                executeSwitchToHardcore()
                            },
                            onDismiss = {
                                showSwitchToHardcoreDialogState.value = false
                                GrafxPrefs.setRaHardcore(false)
                            },
                        )
                    }
                }
            }
        }

        if (initOverlay.retroArchShaderPath.isNotBlank()) {
            applyRetroArchShaderWithParams(initOverlay.retroArchShaderPath)
        }
        checkBiosAndBoot(rom)
    }

    private fun updateActiveSystem(system: ConsoleSystem) {
        activeSystem = system
        activeSystemState.value = system
        necMouseEnabledState.value = false
        val (defaultW, defaultH) = when (system) {
            ConsoleSystem.PC6001 -> 256 to 192
            ConsoleSystem.PC8001, ConsoleSystem.PC8801 -> 640 to 400
            ConsoleSystem.PC9801, ConsoleSystem.PC9821 -> 640 to 400
            else -> 256 to 240
        }
        videoWidthState.intValue = defaultW
        videoHeightState.intValue = defaultH
    }

    private fun defaultCoreNameFor(system: ConsoleSystem, preferredCorePce: Int): String {
        @Suppress("UNUSED_PARAMETER")
        val unusedSys = system
        @Suppress("UNUSED_PARAMETER")
        val unusedCore = preferredCorePce
        return "STORM CORE"
    }

    private fun configureMaliVulkanEnvIfNeeded(driverPath: String) {
        if (driverPath.isBlank()) return
        val cfg = GrafxPrefs.coreConfigState.value
        if (!cfg.maliCompatProfileAuto) return
        val matched = GrafxPrefs.getInstalledVulkanDrivers().firstOrNull { it.soPath == driverPath }
        val combined = buildString {
            append(driverPath)
            if (matched != null) {
                append(' ').append(matched.displayName)
                append(' ').append(matched.soFileName)
                append(' ').append(matched.sourceRepo.orEmpty())
                append(' ').append(matched.assetFileName.orEmpty())
            }
        }.lowercase(Locale.ROOT)
        val isMaliDriver = combined.contains("mali") ||
            combined.contains("panvk") ||
            combined.contains("panfrost")
        if (isMaliDriver) {
            runCatching {
                Os.setenv("PAN_I_WANT_A_BROKEN_VULKAN_DRIVER", "1", true)
                Os.setenv("MESA_NO_ERROR", "1", true)
            }
        }
    }

    private fun applyRetroArchShaderWithParams(presetPath: String?) {
        val clean = presetPath?.takeIf { it.isNotBlank() }
        NativeCore.nativeSetRetroArchShader(clean)
        if (clean != null) {
            GrafxPrefs.getShaderParams().forEach { (k, v) ->
                NativeCore.nativeSetRetroArchShaderParam(k, v)
            }
        }
    }

    private fun resolveActiveViewport(surfaceW: Int, surfaceH: Int, isOpenGl: Boolean): IntArray {
        val sw = surfaceW.coerceAtLeast(1)
        val sh = surfaceH.coerceAtLeast(1)
        val leftF: Float
        val topF: Float
        val rightF: Float
        val bottomF: Float
        val snap = activeViewportSnapshot
        if (sw == activeContainerW && sh == activeContainerH && activeViewportRight > activeViewportLeft && activeViewportBottom > activeViewportTop) {
            leftF = activeViewportLeft
            topF = activeViewportTop
            rightF = activeViewportRight
            bottomF = activeViewportBottom
        } else if (snap != null) {
            val profile = GrafxPrefs.getOverlayProfile(snap.system)
            val cfg = if (sw > sh) profile.landscapeScreen else profile.portraitScreen
            val rect = computeGameViewportRect(
                containerW = sw,
                containerH = sh,
                system = snap.system,
                skinId = snap.skinId,
                aspectMode = snap.aspectMode,
                nativeW = videoWidthState.intValue.coerceAtLeast(snap.nativeW),
                nativeH = videoHeightState.intValue.coerceAtLeast(snap.nativeH),
                customScreen = cfg,
                skinKey = snap.skinKey,
                statusTopSafePx = snap.statusTopSafePx,
                safeLeftPx = snap.safeLeftPx,
                safeRightPx = snap.safeRightPx,
                safeBottomPx = snap.safeBottomPx,
                reserveLandscapeSideRails = snap.reserveLandscapeSideRails,
                reserveTopHotkeyBar = snap.reserveTopHotkeyBar,
            )
            leftF = rect.left
            topF = rect.top
            rightF = rect.right
            bottomF = rect.bottom
        } else {
            return intArrayOf(0, 0, sw, sh)
        }
        val left = leftF.roundToInt().coerceIn(0, (sw - 1).coerceAtLeast(0))
        val right = rightF.roundToInt().coerceIn(left + 1, sw)
        val top = topF.roundToInt().coerceIn(0, (sh - 1).coerceAtLeast(0))
        val bottom = bottomF.roundToInt().coerceIn(top + 1, sh)
        val vpW = (right - left).coerceAtLeast(1)
        val vpH = (bottom - top).coerceAtLeast(1)
        val vpY = if (isOpenGl) {
            (sh - bottom).coerceIn(0, (sh - vpH).coerceAtLeast(0))
        } else {
            top
        }
        return intArrayOf(left, vpY, vpW, vpH)
    }

    private fun createGlSurfaceView(): GLSurfaceView = GLSurfaceView(this).apply {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        setRenderer(object : GLSurfaceView.Renderer {
            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                runCatching { NativeCore.nativeGlesSetCacheDir(cacheDir.absolutePath) }
                NativeCore.nativeGlesInit(BUILTIN_GLES3_DISPLAY_SHADER)
                val preset = GrafxPrefs.getOverlayProfile(activeSystem).retroArchShaderPath.ifBlank { null }
                if (nativeHandle != 0L) {
                    applyRetroArchShaderWithParams(preset)
                }
                syncPostProcessConfig()
            }

            override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                val w = width.coerceAtLeast(1)
                val h = height.coerceAtLeast(1)
                glSurfaceW = w
                glSurfaceH = h
                NativeCore.nativeGlesResize(w, h)
                updateSurfaceFrameRateHint(GrafxPrefs.coreConfigState.value.frameGenerationEnabled)
                requestVideoRender()
            }

            override fun onDrawFrame(gl: GL10?) {
                val h = nativeHandle
                if (h == 0L) return
                val cfg = GrafxPrefs.coreConfigState.value
                val overlayProf = GrafxPrefs.getOverlayProfile(activeSystem)
                val vp = resolveActiveViewport(glSurfaceW, glSurfaceH, isOpenGl = true)
                coreLock.withLock {
                    NativeCore.nativeGlesSetRotation(activeRotationDeg)
                    NativeCore.nativeGlesRender(
                        h,
                        vp[0],
                        vp[1],
                        vp[2],
                        vp[3],
                        overlayProf.shaderOverlay,
                        cfg.lcdGhosting.coerceIn(0, 100) / 100f,
                        if (cfg.colorCorrectionMode == NativeCore.CC_NONE) 0f else 1f,
                        false,
                        cfg.aspectMode == 1,
                    )
                }
            }
        })
        renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
    }

    private fun createVulkanSurfaceView(): SurfaceView = SurfaceView(this).apply {
        holder.addCallback(object : SurfaceHolder.Callback {
            private fun tryInitVulkanSurface(holder: SurfaceHolder, fallbackOnFail: Boolean) {
                val driverPath = GrafxPrefs.coreConfigState.value.customVulkanDriverPath.takeIf { it.isNotBlank() }
                if (driverPath != null) configureMaliVulkanEnvIfNeeded(driverPath)
                val ok = vkLock.withLock {
                    runCatching { NativeCore.nativeVkSetCacheDir(cacheDir.absolutePath) }
                    NativeCore.nativeVkInit(
                        holder.surface,
                        driverPath,
                        applicationInfo.nativeLibraryDir,
                        cacheDir.absolutePath,
                    )
                }
                if (ok) {
                    vulkanReady.set(true)
                    activeBackendLabelState.value = "Vulkan"
                    val preset = GrafxPrefs.getOverlayProfile(activeSystem).retroArchShaderPath.ifBlank { null }
                    if (nativeHandle != 0L) {
                        applyRetroArchShaderWithParams(preset)
                    }
                    syncPostProcessConfig()
                    pendingVkRender.set(true)
                    refreshTelemetryAsync(true)
                } else if (fallbackOnFail) {
                    vulkanReady.set(false)
                    useVulkanState.value = false
                    activeBackendLabelState.value = "GLES"
                    showToast(getString(R.string.toast_vulkan_fallback))
                    refreshTelemetryAsync(false)
                }
            }

            override fun surfaceCreated(holder: SurfaceHolder) {
                val frame = holder.surfaceFrame
                if (frame != null && frame.width() > 0 && frame.height() > 0) {
                    tryInitVulkanSurface(holder, fallbackOnFail = false)
                }
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                val w = width.coerceAtLeast(1)
                val h = height.coerceAtLeast(1)
                vkSurfaceW = w
                vkSurfaceH = h
                refreshDisplayHz()
                if (!vulkanReady.get() && useVulkanState.value && width > 0 && height > 0) {
                    tryInitVulkanSurface(holder, fallbackOnFail = true)
                }
                if (vulkanReady.get()) {
                    vkLock.withLock { NativeCore.nativeVkResize(w, h) }
                    updateSurfaceFrameRateHint(GrafxPrefs.coreConfigState.value.frameGenerationEnabled)
                    pendingVkRender.set(true)
                }
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                vulkanReady.set(false)
                vkLock.withLock { NativeCore.nativeVkDestroy() }
            }
        })
    }

    private fun refreshDisplayHz(): Float {
        val hz = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display?.refreshRate ?: 60f
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay?.refreshRate ?: 60f
            }
        }.getOrDefault(60f)
        displayRefreshHz = hz
        return hz
    }

    private fun refreshTelemetryAsync(expectVulkan: Boolean) {
        activityScope.launch(Dispatchers.IO) {
            val tel = VulkanDriverRepository.readGraphicsTelemetry(this@EmulatorActivity)
            val vkLabel = tel.vulkanDeviceApi.ifBlank { tel.vulkanInstanceApi }.let { ver ->
                if (ver.isNotBlank()) "Vulkan $ver" else "Vulkan"
            }
            val glesLabel = if (tel.glesVersion.isNotBlank()) "GLES ${tel.glesVersion}" else "GLES"
            withContext(Dispatchers.Main) {
                activeBackendLabelState.value = if (useVulkanState.value || expectVulkan) vkLabel else glesLabel
            }
        }
    }

    private fun renderVulkanFrame() {
        if (!vulkanReady.get() || nativeHandle == 0L) return
        val overlayProf = GrafxPrefs.getOverlayProfile(activeSystem)
        val vp = resolveActiveViewport(vkSurfaceW, vkSurfaceH, isOpenGl = false)
        val displayMode = if (overlayProf.shaderOverlay in 0..6) overlayProf.shaderOverlay else 1
        var fallbackNeeded = false
        vkLock.withLock {
            if (vulkanReady.get()) {
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        val ok = NativeCore.nativeVkRender(
                            nativeHandle,
                            vp[0],
                            vp[1],
                            vp[2],
                            vp[3],
                            overlayProf.shaderOverlay != NativeCore.FILTER_NONE,
                            displayMode,
                            activeRotationDeg,
                        )
                        if (!ok) {
                            fallbackNeeded = true
                            vulkanReady.set(false)
                            runCatching { NativeCore.nativeVkDestroy() }
                        }
                    }
                }
            }
        }
        if (fallbackNeeded) {
            runOnUiThread {
                if (useVulkanState.value) {
                    useVulkanState.value = false
                    activeBackendLabelState.value = "GLES"
                    glView?.onResume()
                    showToast(getString(R.string.toast_vulkan_fallback))
                    refreshTelemetryAsync(false)
                }
            }
        }
    }

    private fun requestVideoRender() {
        if (useVulkanState.value) {
            if (Thread.currentThread() === emuThread) {
                renderVulkanFrame()
            } else {
                pendingVkRender.set(true)
            }
        } else {
            glView?.requestRender()
        }
    }

    private fun checkBiosAndBoot(rom: RomEntry) {
        activityScope.launch(Dispatchers.IO) {
            val biosInfo = BiosRepository.inspectSystem(this@EmulatorActivity, activeSystem)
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

    private data class ParsedRomMetadata(
        val platform: Int = NativeCore.PLATFORM_AUTO,
        val activeCore: String = "",
    )

    private fun parseRomMetadata(raw: String?): ParsedRomMetadata {
        if (raw.isNullOrBlank()) return ParsedRomMetadata()
        val trimmed = raw.trim()
        if (trimmed.startsWith("{")) {
            val obj = runCatching { JSONObject(trimmed) }.getOrNull()
            if (obj != null) {
                return ParsedRomMetadata(
                    platform = obj.optInt("platform", NativeCore.PLATFORM_AUTO),
                    activeCore = obj.optString("active_core", obj.optString("activeCore", "")),
                )
            }
        }
        val parts = trimmed.split('\t')
        if (parts.isNotEmpty()) {
            return ParsedRomMetadata(
                platform = parts.getOrNull(0)?.toIntOrNull() ?: NativeCore.PLATFORM_AUTO,
                activeCore = parts.getOrNull(9).orEmpty(),
            )
        }
        return ParsedRomMetadata()
    }

    private fun bootNativeCore(rom: RomEntry) {
        activityScope.launch(Dispatchers.IO) {
            val cachedRom = RomRepository.materializeRomToCache(this@EmulatorActivity, rom)
            if (cachedRom == null) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@EmulatorActivity, getString(R.string.toast_rom_read_error), Toast.LENGTH_LONG).show()
                    finish()
                }
                return@launch
            }

            val inspectedMeta = parseRomMetadata(
                NativeCore.nativeInspectRomFile(cachedRom.absolutePath, activeSystem.platformId),
            )
            if (inspectedMeta.platform > 0) {
                val detectedSystem = ConsoleSystem.fromPlatform(inspectedMeta.platform)
                if (detectedSystem != activeSystem) {
                    val biosInfo = BiosRepository.inspectSystem(this@EmulatorActivity, detectedSystem)
                    withContext(Dispatchers.Main) {
                        updateActiveSystem(detectedSystem)
                        if (biosInfo.status == BiosStatusKind.MISSING_REQUIRED) {
                            missingBiosInfoState.value = biosInfo
                        }
                    }
                    if (biosInfo.status == BiosStatusKind.MISSING_REQUIRED) {
                        return@launch
                    }
                }
            }

            var effectiveRomFile = cachedRom
            if (rom.softPatchUri.isNotBlank()) {
                val patchFile = RomRepository.materializeUriToCache(
                    this@EmulatorActivity,
                    Uri.parse(rom.softPatchUri),
                    "patches",
                )
                if (patchFile != null) {
                    val patchedDir = File(cacheDir, "patched_roms").apply { mkdirs() }
                    val patchedOut = File(patchedDir, "${RomRepository.getRomStorageKey(rom)}_${cachedRom.name}")
                    val patchRc = NativeCore.nativeApplyPatchFile(
                        cachedRom.absolutePath,
                        patchFile.absolutePath,
                        patchedOut.absolutePath,
                    )
                    if (patchRc == 0 && patchedOut.isFile && patchedOut.length() > 0L) {
                        effectiveRomFile = patchedOut
                    }
                }
            }

            val h = NativeCore.nativeCreate()
            if (h == 0L) {
                withContext(Dispatchers.Main) { finish() }
                return@launch
            }

            val raActiveHardcore = RetroAchievementsClient.isLoggedIn() && RetroAchievementsClient.isHardcore()
            raHardcoreActive.set(raActiveHardcore)
            raHardcoreActiveState.value = raActiveHardcore

            val cfg = GrafxPrefs.coreConfigState.value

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
                    mediaSlotLabelsState.value = mapOf(0 to cleanMediaDisplayTitle(rom.fileName, rom.displayTitle))

                    val sramFile = RomRepository.getSramFile(this@EmulatorActivity, rom)
                    if (sramFile.exists() && sramFile.length() > 0L) {
                        NativeCore.nativeLoadSramFile(h, sramFile.absolutePath)
                    }

                    val wh = IntArray(2)
                    NativeCore.nativeGetVideoInfo(h, wh)
                    val vw = wh[0]
                    val vh = wh[1]
                    if (vw > 0 && vh > 0) {
                        videoWidthState.intValue = vw
                        videoHeightState.intValue = vh
                    }
                    targetFps = NativeCore.nativeGetTargetFps(h).takeIf { it in 30f..120f } ?: 60.0f

                    val infoMeta = parseRomMetadata(NativeCore.nativeGetRomInfo(h))
                    val coreName = infoMeta.activeCore
                        .ifBlank { inspectedMeta.activeCore }
                        .ifBlank { defaultCoreNameFor(activeSystem, NativeCore.CORE_AUTO) }
                    activeCoreLabelState.value = coreName
                    RetroAchievementsClient.currentCoreName = coreName

                    NativeCore.setHardcoreMode(h, raActiveHardcore)
                    if (raActiveHardcore) {
                        NativeCore.nativeCheatsClear(h)
                    } else {
                        val cheats = GrafxPrefs.getCheatsForRom(RomRepository.getRomStorageKey(rom))
                        applyCheatsLocked(h, cheats)
                    }

                    val shaderPreset = GrafxPrefs.getOverlayProfile(activeSystem).retroArchShaderPath.ifBlank { null }
                    applyRetroArchShaderWithParams(shaderPreset)

                    val initMouse = false
                    necMouseEnabledState.value = initMouse
                    nativeMouseCurrentlyEnabled = initMouse
                    NativeCore.setMouseEnabled(h, initMouse)

                    NativeCore.nativeAudioStart(h)
                    if (cfg.audioMuted) {
                        NativeCore.nativeAudioPause(true)
                    }
                }
            }

            if (loadErrorCode != 0) {
                if (loadErrorCode == STORM_ERR_BIOS_MISSING) {
                    val biosInfo = BiosRepository.inspectSystem(this@EmulatorActivity, activeSystem)
                    withContext(Dispatchers.Main) {
                        missingBiosInfoState.value = biosInfo
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@EmulatorActivity, getString(R.string.toast_core_start_fail), Toast.LENGTH_LONG).show()
                        finish()
                    }
                }
                return@launch
            }

            sessionStartMs = System.currentTimeMillis()
            syncPostProcessConfig()
            startEmulationLoop()
            startPeriodicAutoSaveLoop()

            lastRaLoggedInState = RetroAchievementsClient.isLoggedIn()
            if (lastRaLoggedInState) {
                val loadedHash = coreLock.withLock {
                    if (nativeHandle != 0L) NativeCore.raGetLoadedRomHash(nativeHandle) else null
                }
                val raHash = loadedHash?.takeIf { it.isNotBlank() }
                    ?: NativeCore.nativeComputeRaHash(effectiveRomFile.absolutePath, activeSystem.platformId)
                if (!raHash.isNullOrBlank()) {
                    activeRaHash = raHash
                    val session = RetroAchievementsClient.lookupGameSession(raHash)
                    if (session != null) {
                        raSessionState.value = session
                        val activeHc = raHardcoreActive.get()
                        RetroAchievementsClient.startSession(session.gameId, raHash, activeHc)
                        coreLock.withLock {
                            if (nativeHandle != 0L) {
                                activateRaRuntimeLocked(nativeHandle, session, activeHc)
                            }
                        }
                        showRaStartupBanner(session, activeHc)
                        startRaLoops()
                    }
                }
            }
        }
    }

    private fun refreshRaSessionAsync() {
        val rom = romEntry ?: return
        if (!RetroAchievementsClient.isLoggedIn()) {
            raPollJob?.cancel()
            raPingJob?.cancel()
            raSessionState.value = null
            if (raHardcoreActive.get()) {
                raHardcoreActive.set(false)
                raHardcoreActiveState.value = false
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        NativeCore.setHardcoreMode(nativeHandle, false)
                        NativeCore.raClearAll(nativeHandle)
                    }
                }
            }
            return
        }
        activityScope.launch(Dispatchers.IO) {
            val loadedHash = coreLock.withLock {
                if (nativeHandle != 0L) NativeCore.raGetLoadedRomHash(nativeHandle) else null
            }
            val raHash = loadedHash?.takeIf { it.isNotBlank() }
                ?: RomRepository.materializeRomToCache(this@EmulatorActivity, rom)?.let { cachedRom ->
                    NativeCore.nativeComputeRaHash(cachedRom.absolutePath, activeSystem.platformId)
                }
                ?: return@launch
            activeRaHash = raHash
            val session = RetroAchievementsClient.lookupGameSession(raHash) ?: return@launch
            val wasNull = raSessionState.value == null
            raSessionState.value = session
            if (wasNull) {
                val activeHc = RetroAchievementsClient.isHardcore()
                raHardcoreActive.set(activeHc)
                raHardcoreActiveState.value = activeHc
                RetroAchievementsClient.startSession(session.gameId, raHash, activeHc)
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        NativeCore.setHardcoreMode(nativeHandle, activeHc)
                        applyCoreConfigLocked(nativeHandle, rom)
                        if (activeHc) NativeCore.nativeCheatsClear(nativeHandle)
                        activateRaRuntimeLocked(nativeHandle, session, activeHc)
                    }
                }
                showRaStartupBanner(session, activeHc)
                startRaLoops()
            }
        }
    }

    private fun sleepUntilNs(targetNs: Long, thermalThrottle: Boolean) {
        var remainingNs = targetNs - System.nanoTime()
        if (remainingNs <= 0L) return
        if (thermalThrottle) {
            LockSupport.parkNanos(remainingNs)
            return
        }
        if (remainingNs > 2_000_000L) {
            LockSupport.parkNanos(remainingNs - 1_500_000L)
        }
        while (isRunning.get() && !isPaused.get()) {
            remainingNs = targetNs - System.nanoTime()
            if (remainingNs <= 0L) break
            if (remainingNs > 400_000L) {
                Thread.yield()
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Thread.onSpinWait()
            } else {
                Thread.yield()
            }
        }
    }

    @Volatile private var lastHintedFrameRate: Float = -1f

    private fun updateSurfaceFrameRateHint(frameGenEnabled: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val targetRate = if (frameGenEnabled) 120f else 60f
        if (lastHintedFrameRate == targetRate) return
        runOnUiThread {
            val activeSurface = if (useVulkanState.value) {
                vkView?.holder?.surface
            } else {
                glView?.holder?.surface
            }
            if (activeSurface != null && activeSurface.isValid) {
                runCatching {
                    activeSurface.setFrameRate(targetRate, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
                    lastHintedFrameRate = targetRate
                }
            }
        }
    }

    private fun syncPostProcessConfig() {
        val cfg = GrafxPrefs.coreConfigState.value
        val effUpscaleMode = if (isThermalThrottled.get()) NativeCore.UPSCALE_NONE else cfg.upscaleMode
        val h = nativeHandle
        val effFsrMode = when (effUpscaleMode) {
            NativeCore.UPSCALE_FSR1_EASU -> 1
            NativeCore.UPSCALE_FSR3_SHARP -> 2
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
        val dModePost = cfg.depth3dMode.coerceIn(0, 3)
        val dStrength = cfg.depth3dStrength.coerceIn(25, 100) / 100f
        runCatching { NativeCore.nativeSetDepth3d(dModePost, dStrength) }
        if (!cfg.frameGenerationEnabled) {
            runCatching { NativeCore.nativeSetFrameGenAlpha(0.0f) }
        }
        val dMode = cfg.depth3dMode.coerceIn(0, 3)
        if (dMode != DEPTH_3D_GYRO_PARALLAX) {
            smoothDepthTiltX = 0f
            smoothDepthTiltY = 0f
            hasDepthBaseline = false
            runCatching { NativeCore.nativeSetDepth3dTilt(0f, 0f) }
        }
        if (dMode != activeDepth3dMode) {
            activeDepth3dMode = dMode
            if (isActivityResumed) {
                registerMotionSensorsIfNeeded()
            }
        }
        updateSurfaceFrameRateHint(cfg.frameGenerationEnabled)
    }

    private fun startEmulationLoop() {
        isRunning.set(true)
        emuThread = Thread({
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY)
            var nextTickNs = System.nanoTime()
            var frameCounter = 0

            while (isRunning.get()) {
                if (isPaused.get() || nativeHandle == 0L) {
                    if (nativeHandle != 0L && useVulkanState.value && pendingVkRender.compareAndSet(true, false)) {
                        renderVulkanFrame()
                    }
                    try {
                        Thread.sleep(16)
                    } catch (_: InterruptedException) {
                        break
                    }
                    nextTickNs = System.nanoTime()
                    continue
                }

                val ff = fastForward.get()
                val cfg = GrafxPrefs.coreConfigState.value
                val slowMoSpeed = slowMotionSpeedFactor.coerceIn(0.10f, 1.0f)
                val slowMo = !ff && slowMotionActiveFlag && !raHardcoreActive.get() && slowMoSpeed < 0.99f
                val activeFps = targetFps.coerceIn(30f, 120f)
                val baseFrameDurationNs = (1_000_000_000.0 / activeFps.toDouble()).toLong()
                val effectiveFrameNs = if (slowMo) {
                    (baseFrameDurationNs.toDouble() / slowMoSpeed.toDouble()).toLong()
                } else {
                    baseFrameDurationNs
                }

                processRightStickFrame()

                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        NativeCore.nativeRunFrame(nativeHandle)
                        if ((frameCounter % 60) == 0) {
                            val latestFps = NativeCore.nativeGetTargetFps(nativeHandle)
                            if (latestFps in 30f..120f) {
                                targetFps = latestFps
                            }
                        }
                    }
                }

                val skip = cfg.frameSkip.coerceIn(0, 4)
                val thermalThrottle = isThermalThrottled.get()
                val shouldRender = skip == 0 || (frameCounter % (skip + 1)) == 0
                val canHalfFrameGen = !useVulkanState.value || displayRefreshHz >= 85f
                val frameGenActive = cfg.frameGenerationEnabled && canHalfFrameGen && !ff && !slowMo && !thermalThrottle && skip == 0

                if (shouldRender) {
                    pendingVkRender.set(false)
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                    requestVideoRender()
                } else if (useVulkanState.value && pendingVkRender.compareAndSet(true, false)) {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                    renderVulkanFrame()
                } else if (!frameGenActive) {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                }

                frameCounter++
                if (frameCounter % 300 == 0) {
                    flushSramIfDirty()
                }

                if (!ff) {
                    nextTickNs += effectiveFrameNs
                    val remainingBefore = nextTickNs - System.nanoTime()
                    if (remainingBefore < -effectiveFrameNs * 4) {
                        nextTickNs = System.nanoTime()
                    } else if (remainingBefore > 0L) {
                        if (frameGenActive) {
                            val midTickNs = nextTickNs - (effectiveFrameNs / 2L)
                            sleepUntilNs(midTickNs, thermalThrottle)
                            if (isRunning.get() && !isPaused.get() && !fastForward.get()) {
                                NativeCore.nativeSetFrameGenAlpha(0.5f)
                                requestVideoRender()
                            }
                        }
                        sleepUntilNs(nextTickNs, thermalThrottle)
                    }
                } else {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                    nextTickNs = System.nanoTime()
                }
            }
        }, "StormGrafxEmuThread").apply { start() }
    }

    private fun applyCoreConfig() {
        val rom = romEntry ?: return
        coreLock.withLock {
            if (nativeHandle != 0L) applyCoreConfigLocked(nativeHandle, rom)
        }
        val preset = GrafxPrefs.getOverlayProfile(activeSystem).retroArchShaderPath.ifBlank { null }
        if (nativeHandle != 0L) {
            applyRetroArchShaderWithParams(preset)
        }
        syncPostProcessConfig()
        requestVideoRender()
    }

    private fun applyCoreConfigLocked(h: Long, rom: RomEntry) {
        val cfg = GrafxPrefs.coreConfigState.value
        val overlayProf = GrafxPrefs.getOverlayProfile(activeSystem)
        val effFilter = overlayProf.shaderOverlay
        val hc = raHardcoreActive.get()
        val preferredCorePce = NativeCore.CORE_AUTO
        val thermalThrottle = isThermalThrottled.get()
        val effLcdGhosting = if (thermalThrottle) 0 else cfg.lcdGhosting
        val effRunAhead = if (thermalThrottle) 0 else cfg.runAheadFrames
        val effResScale = if (thermalThrottle) 1 else cfg.resolutionScale
        val effUpscaleMode = if (thermalThrottle) NativeCore.UPSCALE_NONE else cfg.upscaleMode
        val effRewindEnabled = if (hc) false else cfg.rewindEnabled
        val effOverclockPct = if (hc) 100 else cfg.cpuOverclockPct
        val effCompilerMode = if (thermalThrottle) NativeCore.COMPILER_COMPATIBILITY else cfg.stormCompilerMode
        val effSixButton = overlayProf.showSixButtons || activeSystem == ConsoleSystem.PCFX
        val effMasterVol = if (cfg.audioMuted) 0f else cfg.masterVolume
        val biosDir = BiosRepository.effectiveBiosDir(this).absolutePath
        val saveDir = RomRepository.getSaveDir(this).absolutePath

        NativeCore.nativeSetConfig(
            h,
            preferredCorePce,
            activeSystem.platformId,
            cfg.enableStormCompiler,
            effCompilerMode,
            cfg.stormCompilerCacheMb,
            effSixButton,
            cfg.arcadeCardEnabled,
            cfg.colorCorrectionMode,
            effLcdGhosting,
            effFilter,
            cfg.audioHighpassMode,
            cfg.audioInterpMode,
            effMasterVol,
            effRunAhead,
            effRewindEnabled,
            cfg.rewindBufferMb,
            cfg.rewindInterval,
            cfg.dynamicRateControl,
            cfg.drcMaxSkew,
            cfg.pc88Model,
            cfg.pc98CpuClockMhz,
            biosDir,
            saveDir,
        )
        NativeCore.nativeSetUpscale(
            h,
            effResScale,
            effUpscaleMode,
        )
        NativeCore.nativeSetPerformance(h, effOverclockPct, cfg.frameSkip)
        NativeCore.nativeSetOptimizationProfile(h, GrafxPrefs.getEffectiveOptimizationProfile())
        NativeCore.nativeSetFastForwardMute(h, cfg.muteAudioOnFastForward)
        if (fastForward.get()) {
            val rawMult = cfg.fastForwardMultiplier
            val mult = if (hc) rawMult.coerceAtLeast(1.0f) else rawMult
            NativeCore.nativeSetFastForward(h, mult)
        } else {
            NativeCore.nativeSetFastForward(h, 1.0f)
        }

        val infoMeta = parseRomMetadata(NativeCore.nativeGetRomInfo(h))
        val coreName = infoMeta.activeCore.ifBlank { defaultCoreNameFor(activeSystem, NativeCore.CORE_AUTO) }
        activeCoreLabelState.value = coreName
        RetroAchievementsClient.currentCoreName = coreName
    }

    private fun applyCheats(cheats: List<CheatItem>) {
        if (raHardcoreActive.get()) {
            coreLock.withLock {
                if (nativeHandle != 0L) NativeCore.nativeCheatsClear(nativeHandle)
            }
            showToast(getString(R.string.ra_hardcore_blocked_cheats))
            return
        }
        coreLock.withLock {
            if (nativeHandle != 0L) applyCheatsLocked(nativeHandle, cheats)
        }
    }

    private fun applyCheatsLocked(h: Long, cheats: List<CheatItem>) {
        NativeCore.nativeCheatsClear(h)
        cheats.forEach { c ->
            if (c.enabled) {
                NativeCore.nativeCheatAdd(h, c.name, c.code, c.enabled)
            }
        }
    }

    private fun captureCurrentFrameBitmap(h: Long): Bitmap? {
        val wh = IntArray(2)
        NativeCore.nativeGetVideoInfo(h, wh)
        val w = wh[0].coerceAtLeast(160)
        val height = wh[1].coerceAtLeast(144)
        val px = IntArray(w * height)
        if (NativeCore.nativeCopyFrame(h, px, w, NativeCore.PIXEL_FORMAT_RGBA8888) != 0) return null
        for (i in px.indices) {
            val v = px[i]
            val r = v and 0xFF
            val g = (v ushr 8) and 0xFF
            val b = (v ushr 16) and 0xFF
            px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return Bitmap.createBitmap(w, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(px, 0, w, 0, 0, w, height)
        }
    }

    private fun saveStateSlot(slot: Int, silent: Boolean = false) {
        val rom = romEntry ?: return
        val file = RomRepository.getStateFile(this, rom, slot)
        val thumbFile = RomRepository.getStateThumbFile(this, rom, slot)
        coreLock.withLock {
            if (nativeHandle == 0L) return
            val rc = NativeCore.nativeSaveStateFile(nativeHandle, file.absolutePath)
            if (rc == 0) {
                val progFile = File("${file.absolutePath}.raprog")
                if (raSessionState.value != null) {
                    val progBytes = NativeCore.raSerializeProgress(nativeHandle)
                    if (progBytes != null && progBytes.isNotEmpty()) {
                        runCatching { progFile.writeBytes(progBytes) }
                    } else if (progFile.exists()) {
                        progFile.delete()
                    }
                }
                captureCurrentFrameBitmap(nativeHandle)?.let { bmp ->
                    runCatching {
                        FileOutputStream(thumbFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
                    }
                    bmp.recycle()
                }
                if (!silent) {
                    showToast(if (slot == 0) getString(R.string.toast_quicksave_ok) else getString(R.string.toast_slot_saved_fmt, slot))
                }
            }
        }
    }

    private fun captureAndSaveScreenshot() {
        val rom = romEntry ?: return
        coreLock.withLock {
            if (nativeHandle == 0L) return
            val bmp = captureCurrentFrameBitmap(nativeHandle) ?: return
            val dir = File(getExternalFilesDir(Environment.DIRECTORY_PICTURES), "STORM_GRAFX").apply { mkdirs() }
            val safeTitle = rom.displayTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "shot" }
            val outFile = File(dir, "${safeTitle}_${System.currentTimeMillis()}.png")
            val saved = runCatching {
                FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                true
            }.getOrDefault(false)
            bmp.recycle()
            showToast(if (saved) getString(R.string.toast_screenshot_saved_fmt, outFile.name) else getString(R.string.toast_screenshot_fail))
        }
    }

    private fun applySoftPatchFromUri(uri: Uri) {
        if (raHardcoreActive.get()) {
            showToast(getString(R.string.ra_hardcore_blocked_patch))
            return
        }
        val rom = romEntry ?: return
        activityScope.launch(Dispatchers.IO) {
            val baseRom = RomRepository.materializeRomToCache(this@EmulatorActivity, rom)
            val cachePatch = File(cacheDir, "active_soft_patch_${System.currentTimeMillis()}.patch")
            val copied = runCatching {
                contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(cachePatch).use { output -> input.copyTo(output) }
                }
                cachePatch.exists() && cachePatch.length() > 4L
            }.getOrDefault(false)

            if (baseRom == null || !copied) {
                cachePatch.delete()
                withContext(Dispatchers.Main) {
                    showToast(getString(R.string.toast_patch_read_fail))
                }
                return@launch
            }

            val patchedDir = File(cacheDir, "patched_roms").apply { mkdirs() }
            val patchedOut = File(patchedDir, "${RomRepository.getRomStorageKey(rom)}_live_${baseRom.name}")
            val patchRc = NativeCore.nativeApplyPatchFile(
                baseRom.absolutePath,
                cachePatch.absolutePath,
                patchedOut.absolutePath,
            )
            cachePatch.delete()

            if (patchRc == 0 && patchedOut.isFile && patchedOut.length() > 0L) {
                val loadRc = coreLock.withLock {
                    if (nativeHandle == 0L) -1 else {
                        val rc = NativeCore.nativeLoadRomFile(nativeHandle, patchedOut.absolutePath)
                        if (rc == 0) NativeCore.nativeReset(nativeHandle)
                        rc
                    }
                }
                withContext(Dispatchers.Main) {
                    if (loadRc == 0) {
                        setPaused(false)
                        requestVideoRender()
                        showToast(getString(R.string.toast_patch_applied))
                    } else {
                        showToast(getString(R.string.toast_patch_incompatible))
                    }
                }
            } else {
                patchedOut.delete()
                withContext(Dispatchers.Main) {
                    showToast(getString(R.string.toast_patch_incompatible))
                }
            }
        }
    }

    private fun launchMediaSwapPicker(slot: Int) {
        pendingSwapSlot = slot
        mediaSwapLauncher.launch(arrayOf("*/*"))
    }

    private fun cleanMediaDisplayTitle(rawName: String, fallbackTitle: String = ""): String {
        val candidate = rawName.ifBlank { fallbackTitle }
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .trim()
        if (candidate.isEmpty()) return ""
        val withoutExt = candidate.replace(Regex("""\.[A-Za-z0-9]{1,5}$"""), "")
        return withoutExt
            .replace('_', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
            .ifBlank { candidate }
    }

    private fun swapMediaFromUri(slot: Int, uri: Uri) {
        activityScope.launch(Dispatchers.IO) {
            val origName = RomRepository.resolveFileName(this@EmulatorActivity, uri)
            val mediaFile = RomRepository.materializeUriToCache(this@EmulatorActivity, uri, "media_swap")
            if (mediaFile == null || !mediaFile.isFile) {
                withContext(Dispatchers.Main) { showToast(getString(R.string.toast_media_swap_fail)) }
                return@launch
            }
            val rc = coreLock.withLock {
                if (nativeHandle != 0L) {
                    NativeCore.nativeSwapMedia(nativeHandle, slot, mediaFile.absolutePath)
                } else -1
            }
            val cleanLabel = cleanMediaDisplayTitle(origName, mediaFile.name)
            withContext(Dispatchers.Main) {
                if (rc == 0) {
                    mediaSlotLabelsState.value = mediaSlotLabelsState.value + (slot to cleanLabel)
                    showToast(getString(R.string.toast_media_swapped_fmt, slot + 1, cleanLabel))
                } else {
                    showToast(getString(R.string.toast_media_swap_fail))
                }
            }
        }
    }

    private fun ejectMediaSlot(slot: Int) {
        val rc = coreLock.withLock {
            if (nativeHandle != 0L) NativeCore.nativeSwapMedia(nativeHandle, slot, null) else -1
        }
        if (rc == 0) {
            mediaSlotLabelsState.value = mediaSlotLabelsState.value - slot
            showToast(getString(R.string.toast_media_ejected_fmt, slot + 1))
        } else {
            showToast(getString(R.string.toast_media_swap_fail))
        }
    }

    private fun toggleNecKeyboard() {
        if (!activeSystem.isComputer) return
        showNecKeyboardState.value = !showNecKeyboardState.value
    }

    private fun sendMouseEvent(dx: Int, dy: Int, buttons: Int) {
        coreLock.withLock {
            if (nativeHandle != 0L) {
                NativeCore.nativeSendMouse(nativeHandle, dx, dy, buttons)
            }
        }
    }

    private suspend fun sendMouseClick(buttonBit: Int) {
        val nextDown = mouseButtonsMask or buttonBit
        mouseButtonsMask = nextDown
        sendMouseEvent(0, 0, nextDown)
        delay(45L)
        val nextUp = mouseButtonsMask and buttonBit.inv()
        mouseButtonsMask = nextUp
        sendMouseEvent(0, 0, nextUp)
    }

    private fun toggleFastForward(showFeedback: Boolean = true) {
        val next = !fastForward.get()
        fastForward.set(next)
        val cfg = GrafxPrefs.coreConfigState.value
        val rawMult = if (next) cfg.fastForwardMultiplier else 1.0f
        val mult = if (raHardcoreActive.get()) rawMult.coerceAtLeast(1.0f) else rawMult
        coreLock.withLock {
            if (nativeHandle != 0L) {
                NativeCore.nativeSetFastForwardMute(nativeHandle, cfg.muteAudioOnFastForward)
                NativeCore.nativeSetFastForward(nativeHandle, mult)
            }
        }
        if (showFeedback) {
            showToast(if (next) getString(R.string.toast_ff_on_fmt, mult.roundToInt()) else getString(R.string.toast_ff_off))
        }
    }

    private fun loadStateSlot(slot: Int) {
        if (raHardcoreActive.get()) {
            showToast(getString(R.string.ra_hardcore_blocked_load_state))
            return
        }
        val rom = romEntry ?: return
        val file = RomRepository.getStateFile(this, rom, slot)
        if (!file.exists()) {
            showToast(getString(R.string.toast_slot_empty_fmt, slot))
            return
        }
        coreLock.withLock {
            if (nativeHandle == 0L) return
            val rc = NativeCore.nativeLoadStateFile(nativeHandle, file.absolutePath)
            if (rc == STORM_ERR_HARDCORE_BLOCKED) {
                showToast(getString(R.string.ra_hardcore_blocked_load_state))
            } else if (rc == 0) {
                val progFile = File("${file.absolutePath}.raprog")
                if (progFile.exists() && raSessionState.value != null) {
                    runCatching {
                        val bytes = progFile.readBytes()
                        if (bytes.isNotEmpty()) {
                            NativeCore.raDeserializeProgress(nativeHandle, bytes)
                        }
                    }
                }
                requestVideoRender()
                showToast(if (slot == 0) getString(R.string.toast_quickload_ok) else getString(R.string.toast_slot_loaded_fmt, slot))
            }
        }
    }

    private fun performRewindStep() {
        if (raHardcoreActive.get()) {
            showToast(getString(R.string.ra_hardcore_blocked_rewind))
            return
        }
        coreLock.withLock {
            if (nativeHandle == 0L) return
            NativeCore.nativeSetRewindActive(nativeHandle, true)
            val rc = NativeCore.nativeRewindStep(nativeHandle)
            NativeCore.nativeSetRewindActive(nativeHandle, false)
            if (rc == STORM_ERR_HARDCORE_BLOCKED) {
                showToast(getString(R.string.ra_hardcore_blocked_rewind))
            } else if (rc == 0) {
                rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(nativeHandle)
                requestVideoRender()
            } else {
                showToast(getString(R.string.toast_rewind_empty))
            }
        }
    }

    private fun openSwapMediaDialogFromPause() {
        reopenPauseAfterMediaSwap = true
        setPaused(true)
        showPauseMenuState.value = false
        showSwapMediaDialogState.value = true
    }

    private fun dismissSwapMediaDialog() {
        showSwapMediaDialogState.value = false
        if (reopenPauseAfterMediaSwap) {
            reopenPauseAfterMediaSwap = false
            setPaused(true)
        }
    }

    private fun togglePauseMenu() {
        setPaused(!showPauseMenuState.value)
    }

    private fun setPaused(paused: Boolean) {
        isPaused.set(paused)
        showPauseMenuState.value = paused
        NativeCore.nativeAudioPause(paused || GrafxPrefs.coreConfigState.value.audioMuted)
        if (paused) {
            clearRightStickDigitalState()
            coreLock.withLock {
                if (nativeHandle != 0L) {
                    rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(nativeHandle)
                }
            }
            flushSramIfDirty()
        }
    }

    private fun pushCombinedKeys() {
        val combined = touchKeyMask.get() or physicalKeyMask.get() or rightStickKeyMask.get()
        if (nativeHandle != 0L) {
            NativeCore.nativeSetKeys(nativeHandle, combined)
        }
    }

    private fun startPeriodicAutoSaveLoop() {
        periodicAutoSaveJob?.cancel()
        lastPeriodicAutoSaveMs = System.currentTimeMillis()
        periodicAutoSaveJob = activityScope.launch(Dispatchers.IO) {
            while (isActive && isRunning.get()) {
                delay(15_000L)
                val intervalMin = GrafxPrefs.coreConfigState.value.periodicAutoSaveMin
                if (intervalMin <= 0 || isPaused.get() || raHardcoreActive.get() || nativeHandle == 0L) {
                    continue
                }
                val now = System.currentTimeMillis()
                if (now - lastPeriodicAutoSaveMs >= intervalMin * 60_000L) {
                    lastPeriodicAutoSaveMs = now
                    withContext(Dispatchers.Main) {
                        saveStateSlot(PERIODIC_AUTOSAVE_SLOT, silent = true)
                    }
                }
            }
        }
    }

    private fun loadPeriodicAutosave() {
        if (raHardcoreActive.get()) {
            showToast(getString(R.string.ra_hardcore_blocked_load_state))
            return
        }
        val rom = romEntry ?: return
        val file = RomRepository.getStateFile(this, rom, PERIODIC_AUTOSAVE_SLOT)
        if (!file.exists()) {
            showToast("${getString(R.string.save_periodic_title)}: ${getString(R.string.empty_slot)}")
            return
        }
        loadStateSlot(PERIODIC_AUTOSAVE_SLOT)
    }

    private fun selectSlowMotionSpeed(speed: Float) {
        if (raHardcoreActive.get()) {
            disableSlowMotion()
            return
        }
        val clamped = speed.coerceIn(0.10f, 1.0f)
        if (clamped >= 0.99f) {
            disableSlowMotion()
            return
        }
        if (fastForward.get()) {
            toggleFastForward(showFeedback = false)
        }
        slowMotionSpeedFactor = clamped
        slowMotionSpeedState.floatValue = clamped
        slowMotionActiveFlag = true
        slowMotionActiveState.value = true
    }

    private fun disableSlowMotion() {
        slowMotionActiveFlag = false
        slowMotionActiveState.value = false
        slowMotionSpeedFactor = 0.5f
        slowMotionSpeedState.floatValue = 0.5f
    }

    private fun performFrameAdvance() {
        if (raHardcoreActive.get()) {
            showToast(getString(R.string.ra_hardcore_blocked_rewind))
            return
        }
        if (!isPaused.get()) {
            setPaused(true)
        }
        coreLock.withLock {
            if (nativeHandle != 0L) {
                NativeCore.nativeRunFrame(nativeHandle)
                rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(nativeHandle)
            }
        }
        requestVideoRender()
    }

    private fun toggleSixButtonMode(system: ConsoleSystem) {
        if (system == ConsoleSystem.PCFX) {
            showToast("${getString(R.string.sys_six_button_pad)}: ${getString(R.string.enabled)}")
            return
        }
        val prof = GrafxPrefs.getOverlayProfile(system)
        val curPreset = OverlayLayoutPreset.fromKey(prof.layoutPreset)
        val currentlySix = prof.showSixButtons || curPreset == OverlayLayoutPreset.AVENUE_PAD_6
        val nextSix = !currentlySix
        GrafxPrefs.updateOverlayProfile(system) {
            val nextPreset = if (nextSix) {
                OverlayLayoutPreset.AVENUE_PAD_6.key
            } else if (curPreset == OverlayLayoutPreset.AVENUE_PAD_6) {
                OverlayLayoutPreset.TURBOPAD.key
            } else {
                it.layoutPreset
            }
            it.copy(showSixButtons = nextSix, layoutPreset = nextPreset)
        }
        applyCoreConfig()
        showToast("${getString(R.string.sys_six_button_pad)}: ${getString(if (nextSix) R.string.enabled else R.string.disabled)}")
    }

    private fun toggleNecMouseMode(explicit: Boolean? = null) {
        val next = explicit ?: !necMouseEnabledState.value
        necMouseEnabledState.value = next
        nativeMouseCurrentlyEnabled = next
        coreLock.withLock {
            if (nativeHandle != 0L) {
                NativeCore.setMouseEnabled(nativeHandle, next)
            }
        }
        if (!next && mouseButtonsMask != 0) {
            mouseButtonsMask = 0
            sendMouseEvent(0, 0, 0)
        }
        showToast("NEC Mouse: ${getString(if (next) R.string.enabled else R.string.disabled)}")
    }

    private fun triggerAutoTranslator() {
        showToast(getString(R.string.toast_translator_ready))
    }

    private fun setMouseButton(buttonBit: Int, pressed: Boolean) {
        val next = if (pressed) {
            mouseButtonsMask or buttonBit
        } else {
            mouseButtonsMask and buttonBit.inv()
        }
        if (next != mouseButtonsMask) {
            mouseButtonsMask = next
            sendMouseEvent(0, 0, next)
        } else if (pressed) {
            sendMouseEvent(0, 0, next)
        }
    }

    private fun overlayModeToPauseInt(mode: RightStickMode, system: ConsoleSystem): Int = when (mode) {
        RightStickMode.OFF -> 0
        RightStickMode.DPAD_MIRROR -> 1
        RightStickMode.NEC_MOUSE -> 2
        RightStickMode.FACE_BUTTONS -> 3
        RightStickMode.HOTKEYS -> 3
        RightStickMode.AUTO -> if (system.isComputer || necMouseEnabledState.value) 2 else 3
    }

    private fun applyPauseRightStickMode(system: ConsoleSystem, modeInt: Int) {
        val mapped = when (modeInt) {
            0 -> RightStickMode.OFF
            1 -> RightStickMode.DPAD_MIRROR
            2 -> RightStickMode.NEC_MOUSE
            3 -> RightStickMode.FACE_BUTTONS
            else -> RightStickMode.AUTO
        }
        GrafxPrefs.updateOverlayProfile(system) {
            it.copy(
                rightStickMode = mapped,
                showRightStick = mapped != RightStickMode.OFF,
            )
        }
        if (mapped == RightStickMode.OFF) {
            clearRightStickDigitalState()
        }
    }

    private fun resolveEffectiveRightStickMode(
        profile: SystemOverlayProfile,
        system: ConsoleSystem = activeSystem,
    ): RightStickMode {
        return when (profile.rightStickMode) {
            RightStickMode.AUTO -> {
                if (system.isComputer || necMouseEnabledState.value) {
                    RightStickMode.NEC_MOUSE
                } else {
                    RightStickMode.FACE_BUTTONS
                }
            }
            else -> profile.rightStickMode
        }
    }

    private fun applyRadialDeadzone(x: Float, y: Float, deadzone: Float): Pair<Float, Float> {
        val dz = deadzone.coerceIn(0.02f, 0.85f)
        val mag = hypot(x, y)
        if (mag <= dz || mag < 1e-5f) return 0f to 0f
        val scaled = ((mag - dz) / (1f - dz)).coerceIn(0f, 1f)
        val factor = scaled / mag
        return (x * factor).coerceIn(-1f, 1f) to (y * factor).coerceIn(-1f, 1f)
    }

    private fun combinedRightStick(): Pair<Float, Float> {
        val rx = (physRx + virtRx).coerceIn(-1f, 1f)
        val ry = (physRy + virtRy).coerceIn(-1f, 1f)
        return rx to ry
    }

    private fun updateRightStickDeflectedFlag() {
        val (rx, ry) = combinedRightStick()
        val deflected = hypot(rx, ry) > 0.1f
        if (rightStickDeflectedState.value != deflected) {
            rightStickDeflectedState.value = deflected
        }
    }

    private fun pushRightStickAnalogImmediate() {
        val h = nativeHandle
        if (h == 0L) return
        val (rx, ry) = combinedRightStick()
        val lxShort = (physLx.coerceIn(-1f, 1f) * 32767f).roundToInt()
        val lyShort = (physLy.coerceIn(-1f, 1f) * 32767f).roundToInt()
        val rxShort = (rx * 32767f).roundToInt()
        val ryShort = (ry * 32767f).roundToInt()
        NativeCore.setAnalogInput(h, lxShort, lyShort, rxShort, ryShort)
    }

    private fun updateVirtualRightStick(rx: Float, ry: Float) {
        val dz = GrafxPrefs.getOverlayProfile(activeSystem).rightStickDeadzonePercent / 100f
        val (dzRx, dzRy) = applyRadialDeadzone(rx, ry, dz)
        virtRx = dzRx
        virtRy = dzRy
        updateRightStickDeflectedFlag()
        pushRightStickAnalogImmediate()
    }

    private fun setRightStickDigitalMask(mask: Int) {
        if (rightStickKeyMask.getAndSet(mask) != mask) {
            rightStickVisualKeyMaskState.intValue = mask
            pushCombinedKeys()
        } else if (rightStickVisualKeyMaskState.intValue != mask) {
            rightStickVisualKeyMaskState.intValue = mask
        }
    }

    private fun clearRightStickDigitalState() {
        setRightStickDigitalMask(0)
        mouseAccumX = 0f
        mouseAccumY = 0f
        trackpadAccumX = 0f
        trackpadAccumY = 0f
        rightStickHotkeyLatch = 0
        if (rightStickDeflectedState.value) {
            rightStickDeflectedState.value = false
        }
    }

    private fun handleRightStickClick(pressed: Boolean, momentary: Boolean = false) {
        val profile = GrafxPrefs.getOverlayProfile(activeSystem)
        val mode = resolveEffectiveRightStickMode(profile, activeSystem)
        when (mode) {
            RightStickMode.NEC_MOUSE -> {
                if (nativeHandle != 0L && !nativeMouseCurrentlyEnabled) {
                    nativeMouseCurrentlyEnabled = true
                    NativeCore.setMouseEnabled(nativeHandle, true)
                }
                if (momentary) {
                    if (pressed) {
                        activityScope.launch { sendMouseClick(buttonBit = 1) }
                    }
                } else {
                    setMouseButton(1, pressed)
                }
            }
            RightStickMode.FACE_BUTTONS -> if (pressed) toggleFastForward()
            RightStickMode.DPAD_MIRROR -> if (pressed) togglePauseMenu()
            RightStickMode.HOTKEYS -> if (pressed) togglePauseMenu()
            RightStickMode.AUTO, RightStickMode.OFF -> {}
        }
    }

    private fun processRightStickFrame() {
        val h = nativeHandle
        if (h == 0L) return
        val profile = GrafxPrefs.getOverlayProfile(activeSystem)
        val (rx, ry) = combinedRightStick()
        val lxShort = (physLx.coerceIn(-1f, 1f) * 32767f).roundToInt()
        val lyShort = (physLy.coerceIn(-1f, 1f) * 32767f).roundToInt()
        val rxShort = (rx * 32767f).roundToInt()
        val ryShort = (ry * 32767f).roundToInt()
        NativeCore.setAnalogInput(h, lxShort, lyShort, rxShort, ryShort)

        val deflected = hypot(rx, ry) > 0.1f
        if (rightStickDeflectedState.value != deflected) {
            rightStickDeflectedState.value = deflected
        }

        when (resolveEffectiveRightStickMode(profile, activeSystem)) {
            RightStickMode.NEC_MOUSE -> {
                setRightStickDigitalMask(0)
                rightStickHotkeyLatch = 0
                val mag = hypot(rx, ry)
                if (mag > 0.01f) {
                    if (!nativeMouseCurrentlyEnabled) {
                        nativeMouseCurrentlyEnabled = true
                        NativeCore.setMouseEnabled(h, true)
                    }
                    /* Smooth cubic acceleration curve with Float sub-pixel accumulators */
                    val curvedMag = (0.35f * mag + 0.65f * mag * mag * mag).coerceIn(0f, 1f)
                    val dirX = rx / mag
                    val dirY = ry / mag
                    val speed = 10.0f * profile.rightStickSensitivity.coerceIn(0.25f, 3.5f)
                    val stepX = dirX * curvedMag * speed
                    val stepY = dirY * curvedMag * speed
                    mouseAccumX += stepX
                    mouseAccumY += stepY
                    val dx = mouseAccumX.toInt()
                    val dy = mouseAccumY.toInt()
                    mouseAccumX -= dx
                    mouseAccumY -= dy
                    if (dx != 0 || dy != 0) {
                        sendMouseEvent(dx, dy, mouseButtonsMask)
                        val refW = videoWidthState.intValue.coerceAtLeast(256).toFloat()
                        val refH = videoHeightState.intValue.coerceAtLeast(200).toFloat()
                        cursorNormXState.floatValue = (cursorNormXState.floatValue + dx / refW).coerceIn(0f, 1f)
                        cursorNormYState.floatValue = (cursorNormYState.floatValue + dy / refH).coerceIn(0f, 1f)
                    }
                } else {
                    mouseAccumX = 0f
                    mouseAccumY = 0f
                }
            }
            RightStickMode.FACE_BUTTONS -> {
                mouseAccumX = 0f
                mouseAccumY = 0f
                rightStickHotkeyLatch = 0
                val isSixBtn = profile.showSixButtons ||
                    activeSystem == ConsoleSystem.PCFX ||
                    GrafxPrefs.coreConfigState.value.sixButtonPad ||
                    OverlayLayoutPreset.fromKey(profile.layoutPreset).let {
                        it == OverlayLayoutPreset.AVENUE_PAD_6 || it == OverlayLayoutPreset.FX_PAD
                    }
                var mask = 0
                if (rx > 0.35f) mask = mask or NativeCore.KEY_I
                if (ry > 0.35f) mask = mask or NativeCore.KEY_II
                if (rx < -0.35f) mask = mask or (if (isSixBtn) NativeCore.KEY_III else NativeCore.KEY_II)
                if (ry < -0.35f) mask = mask or (if (isSixBtn) NativeCore.KEY_IV else NativeCore.KEY_I)
                setRightStickDigitalMask(mask)
            }
            RightStickMode.DPAD_MIRROR -> {
                mouseAccumX = 0f
                mouseAccumY = 0f
                rightStickHotkeyLatch = 0
                var mask = 0
                if (rx > 0.35f) mask = mask or NativeCore.KEY_RIGHT
                if (rx < -0.35f) mask = mask or NativeCore.KEY_LEFT
                if (ry > 0.35f) mask = mask or NativeCore.KEY_DOWN
                if (ry < -0.35f) mask = mask or NativeCore.KEY_UP
                setRightStickDigitalMask(mask)
            }
            RightStickMode.HOTKEYS -> {
                mouseAccumX = 0f
                mouseAccumY = 0f
                setRightStickDigitalMask(0)
                var curLatch = 0
                if (rx > 0.65f || (rx > 0.40f && (rightStickHotkeyLatch and 1) != 0)) curLatch = curLatch or 1
                if (rx < -0.65f || (rx < -0.40f && (rightStickHotkeyLatch and 2) != 0)) curLatch = curLatch or 2
                if (ry < -0.65f || (ry < -0.40f && (rightStickHotkeyLatch and 4) != 0)) curLatch = curLatch or 4
                if (ry > 0.65f || (ry > 0.40f && (rightStickHotkeyLatch and 8) != 0)) curLatch = curLatch or 8
                val triggered = curLatch and rightStickHotkeyLatch.inv()
                rightStickHotkeyLatch = curLatch
                if (triggered != 0) {
                    runOnUiThread {
                        if ((triggered and 1) != 0) toggleFastForward()
                        if ((triggered and 2) != 0) performRewindStep()
                        if ((triggered and 4) != 0) saveStateSlot(0)
                        if ((triggered and 8) != 0) loadStateSlot(0)
                    }
                }
            }
            RightStickMode.AUTO, RightStickMode.OFF -> {
                clearRightStickDigitalState()
            }
        }
    }

    private fun flushSramIfDirty() {
        val rom = romEntry ?: return
        coreLock.withLock {
            if (nativeHandle != 0L && NativeCore.nativeIsSramDirty(nativeHandle)) {
                val sramFile = RomRepository.getSramFile(this, rom)
                NativeCore.nativeSaveSramFile(nativeHandle, sramFile.absolutePath)
            }
        }
    }

    private fun flushSram() {
        val rom = romEntry ?: return
        coreLock.withLock {
            if (nativeHandle != 0L) {
                val sramFile = RomRepository.getSramFile(this, rom)
                NativeCore.nativeSaveSramFile(nativeHandle, sramFile.absolutePath)
            }
        }
        if (sessionStartMs > 0L) {
            val deltaSec = ((System.currentTimeMillis() - sessionStartMs) / 1000L).coerceAtLeast(0L)
            sessionStartMs = System.currentTimeMillis()
            val list = GrafxPrefs.getCachedRoms().map {
                if (it.uriString == rom.uriString) {
                    it.copy(
                        lastPlayedEpochMs = System.currentTimeMillis(),
                        totalPlaySeconds = it.totalPlaySeconds + deltaSec,
                    )
                } else it
            }
            GrafxPrefs.saveCachedRoms(list)
        }
    }

    private fun showToast(msg: String) {
        activityScope.launch(Dispatchers.Main) {
            statusToastState.value = msg
            delay(1800)
            if (statusToastState.value == msg) statusToastState.value = null
        }
    }

    private fun registerMotionSensorsIfNeeded() {
        val mgr = sensorManager ?: return
        mgr.unregisterListener(this)
        depthUsesRotationVector = false
        hasDepthBaseline = false
        smoothDepthTiltX = 0f
        smoothDepthTiltY = 0f
        val wantDepthParallax = GrafxPrefs.coreConfigState.value.depth3dMode == DEPTH_3D_GYRO_PARALLAX
        if (!wantDepthParallax) return

        val rotSensor = mgr.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: mgr.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rotSensor != null) {
            depthUsesRotationVector = true
            mgr.registerListener(this, rotSensor, SensorManager.SENSOR_DELAY_GAME)
        } else {
            mgr.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
                mgr.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun registerThermalListenerApi29() {
        val pm = powerManager ?: return
        val initialThrottled = pm.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        if (isThermalThrottled.getAndSet(initialThrottled) != initialThrottled) {
            applyCoreConfig()
        }
        val listener = (thermalListenerObj as? PowerManager.OnThermalStatusChangedListener)
            ?: PowerManager.OnThermalStatusChangedListener { status ->
                val throttle = status >= PowerManager.THERMAL_STATUS_MODERATE
                if (isThermalThrottled.getAndSet(throttle) != throttle) {
                    applyCoreConfig()
                }
            }.also { thermalListenerObj = it }
        runCatching { pm.addThermalStatusListener(listener) }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun unregisterThermalListenerApi29() {
        val pm = powerManager ?: return
        val listener = thermalListenerObj as? PowerManager.OnThermalStatusChangedListener ?: return
        runCatching { pm.removeThermalStatusListener(listener) }
    }

    override fun onResume() {
        super.onResume()
        isActivityResumed = true
        supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) {
            AppOrientationManager.applyToActivity(this)
        }
        AppThemeManager.applyImmersiveFullscreen(this)
        refreshDisplayHz()

        val resumeCfg = GrafxPrefs.coreConfigState.value
        val backendChanged = resumeCfg.graphicsBackend != activeGraphicsBackend
        val driverChanged = resumeCfg.customVulkanDriverPath != activeCustomDriverPath
        if (backendChanged || driverChanged) {
            activeGraphicsBackend = resumeCfg.graphicsBackend
            activeCustomDriverPath = resumeCfg.customVulkanDriverPath
            if (resumeCfg.graphicsBackend == 1) {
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
                        val driverPath = resumeCfg.customVulkanDriverPath.takeIf { it.isNotBlank() }
                        val ok = vkLock.withLock {
                            NativeCore.nativeVkDestroy()
                            runCatching { NativeCore.nativeVkSetCacheDir(cacheDir.absolutePath) }
                            NativeCore.nativeVkInit(
                                surface,
                                driverPath,
                                applicationInfo.nativeLibraryDir,
                                cacheDir.absolutePath,
                            )
                        }
                        vulkanReady.set(ok)
                        if (ok) {
                            vkLock.withLock { NativeCore.nativeVkResize(surface.let { vkView?.width?.coerceAtLeast(1) ?: 1 }, vkView?.height?.coerceAtLeast(1) ?: 1) }
                            pendingVkRender.set(true)
                            refreshTelemetryAsync(true)
                        } else {
                            useVulkanState.value = false
                            activeBackendLabelState.value = "GLES"
                            showToast(getString(R.string.toast_vulkan_fallback))
                            refreshTelemetryAsync(false)
                        }
                    } else {
                        showToast(getString(R.string.toast_vulkan_fallback))
                    }
                }
            } else if (useVulkanState.value) {
                vulkanReady.set(false)
                vkLock.withLock { NativeCore.nativeVkDestroy() }
                useVulkanState.value = false
                activeBackendLabelState.value = "GLES"
                refreshTelemetryAsync(false)
            }
        }
        if (!useVulkanState.value) glView?.onResume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            registerThermalListenerApi29()
        }

        if (missingBiosInfoState.value != null && nativeHandle == 0L) {
            romEntry?.let { checkBiosAndBoot(it) }
        }

        val isLoggedInNow = RetroAchievementsClient.isLoggedIn()
        val wantHardcore = isLoggedInNow && GrafxPrefs.isRaHardcore()
        val wasHardcore = raHardcoreActive.get()
        if (wantHardcore && !wasHardcore) {
            executeSwitchToHardcore()
        } else if (!wantHardcore && wasHardcore) {
            performSwitchToCasual(persistPref = false)
        } else if (!isLoggedInNow && raSessionState.value != null) {
            refreshRaSessionAsync()
        } else if (isLoggedInNow && !lastRaLoggedInState && raSessionState.value == null) {
            refreshRaSessionAsync()
        }
        lastRaLoggedInState = isLoggedInNow
        applyCoreConfig()
        if (nativeHandle != 0L) {
            val preset = GrafxPrefs.getOverlayProfile(activeSystem).retroArchShaderPath.ifBlank { null }
            applyRetroArchShaderWithParams(preset)
        }
        if (!showPauseMenuState.value &&
            !showSwapMediaDialogState.value &&
            !reopenPauseAfterMediaSwap &&
            missingBiosInfoState.value == null
        ) {
            isPaused.set(false)
            NativeCore.nativeAudioPause(GrafxPrefs.coreConfigState.value.audioMuted)
        }
        registerMotionSensorsIfNeeded()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            AppThemeManager.applyImmersiveFullscreen(this)
        }
    }

    override fun onPause() {
        super.onPause()
        isActivityResumed = false
        isPaused.set(true)
        NativeCore.nativeAudioPause(true)
        flushSram()
        sensorManager?.unregisterListener(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            unregisterThermalListenerApi29()
        }
        if (!useVulkanState.value) glView?.onPause()
    }

    override fun onStop() {
        super.onStop()
        flushSram()
    }

    override fun onDestroy() {
        runCatching { inputManager?.unregisterInputDeviceListener(inputDeviceListener) }
        periodicAutoSaveJob?.cancel()
        isRunning.set(false)
        isPaused.set(false)
        pendingVkRender.set(false)
        val thread = emuThread
        emuThread = null
        thread?.interrupt()
        runCatching { thread?.join(2000L) }
        flushSram()
        coreLock.withLock {
            if (nativeHandle != 0L) {
                NativeCore.nativeDestroy(nativeHandle)
                nativeHandle = 0L
            }
        }
        vulkanReady.set(false)
        vkLock.withLock { NativeCore.nativeVkDestroy() }
        glView?.queueEvent { NativeCore.nativeGlesDestroy() }
        RetroAchievementsClient.currentCoreName = null
        activityScope.cancel()
        super.onDestroy()
    }

    private fun updateDepthParallaxTilt(rawRoll: Float, rawPitch: Float) {
        if (!hasDepthBaseline) {
            baseDepthRoll = rawRoll
            baseDepthPitch = rawPitch
            hasDepthBaseline = true
            return
        }
        val targetX = ((rawRoll - baseDepthRoll) / 0.42f).coerceIn(-1f, 1f)
        val targetY = ((rawPitch - baseDepthPitch) / 0.42f).coerceIn(-1f, 1f)
        smoothDepthTiltX += (targetX - smoothDepthTiltX) * 0.18f
        smoothDepthTiltY += (targetY - smoothDepthTiltY) * 0.18f
        NativeCore.nativeSetDepth3dTilt(
            smoothDepthTiltX.coerceIn(-1f, 1f),
            smoothDepthTiltY.coerceIn(-1f, 1f),
        )
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || nativeHandle == 0L) return
        val cfg = GrafxPrefs.coreConfigState.value
        val wantDepthParallax = cfg.depth3dMode == DEPTH_3D_GYRO_PARALLAX
        if (!wantDepthParallax) return

        when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR,
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(depthRotMatrix, event.values)
                val dispRot = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    display?.rotation ?: Surface.ROTATION_0
                } else {
                    @Suppress("DEPRECATION")
                    windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                }
                val (axisX, axisY) = when (dispRot) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(depthRotMatrix, axisX, axisY, depthRemappedMatrix)
                SensorManager.getOrientation(depthRemappedMatrix, depthOrientAngles)
                updateDepthParallaxTilt(depthOrientAngles[2], depthOrientAngles[1])
            }
            Sensor.TYPE_ACCELEROMETER -> if (!depthUsesRotationVector) {
                val dispRot = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    display?.rotation ?: Surface.ROTATION_0
                } else {
                    @Suppress("DEPRECATION")
                    windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                }
                val ax = event.values[0] / 9.81f
                val ay = event.values[1] / 9.81f
                val (rx, ry) = when (dispRot) {
                    Surface.ROTATION_90 -> -ay to ax
                    Surface.ROTATION_180 -> -ax to -ay
                    Surface.ROTATION_270 -> ay to -ax
                    else -> ax to ay
                }
                updateDepthParallaxTilt(rx.coerceIn(-1f, 1f), ry.coerceIn(-1f, 1f))
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun mapAndroidKeyToNecScancode(keyCode: Int, event: KeyEvent?): Int {
        return when (keyCode) {
            KeyEvent.KEYCODE_ESCAPE -> NativeCore.NEC_KEY_ESC
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> NativeCore.NEC_KEY_RETURN
            KeyEvent.KEYCODE_SPACE -> NativeCore.NEC_KEY_SPACE
            KeyEvent.KEYCODE_DEL -> NativeCore.NEC_KEY_BACKSPACE
            KeyEvent.KEYCODE_FORWARD_DEL -> NativeCore.NEC_KEY_DEL
            KeyEvent.KEYCODE_INSERT -> NativeCore.NEC_KEY_INS
            KeyEvent.KEYCODE_MOVE_HOME -> NativeCore.NEC_KEY_HOME_CLR
            KeyEvent.KEYCODE_TAB -> NativeCore.NEC_KEY_TAB
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> NativeCore.NEC_KEY_SHIFT
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> NativeCore.NEC_KEY_CTRL
            KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> NativeCore.NEC_KEY_GRAPH
            KeyEvent.KEYCODE_BREAK -> NativeCore.NEC_KEY_STOP
            KeyEvent.KEYCODE_DPAD_UP -> NativeCore.NEC_KEY_UP
            KeyEvent.KEYCODE_DPAD_DOWN -> NativeCore.NEC_KEY_DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> NativeCore.NEC_KEY_LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> NativeCore.NEC_KEY_RIGHT
            KeyEvent.KEYCODE_F1 -> NativeCore.NEC_KEY_F1
            KeyEvent.KEYCODE_F2 -> NativeCore.NEC_KEY_F2
            KeyEvent.KEYCODE_F3 -> NativeCore.NEC_KEY_F3
            KeyEvent.KEYCODE_F4 -> NativeCore.NEC_KEY_F4
            KeyEvent.KEYCODE_F5 -> NativeCore.NEC_KEY_F5
            KeyEvent.KEYCODE_F6 -> NativeCore.NEC_KEY_F6
            KeyEvent.KEYCODE_F7 -> NativeCore.NEC_KEY_F7
            KeyEvent.KEYCODE_F8 -> NativeCore.NEC_KEY_F8
            KeyEvent.KEYCODE_F9 -> NativeCore.NEC_KEY_F9
            KeyEvent.KEYCODE_F10 -> NativeCore.NEC_KEY_F10
            else -> {
                val ch = event?.unicodeChar ?: 0
                if (ch in 0x20..0x7E) {
                    NativeCore.NEC_KEY_ASCII_BASE + ch
                } else {
                    NativeCore.NEC_KEY_NONE
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return super.onKeyDown(keyCode, event)
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_BUTTON_MODE) {
            togglePauseMenu()
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_BUTTON_THUMBR) {
            if (event?.repeatCount == 0 && missingBiosInfoState.value == null) {
                val mode = resolveEffectiveRightStickMode(GrafxPrefs.getOverlayProfile(activeSystem), activeSystem)
                val allowWhilePaused = showPauseMenuState.value &&
                    (mode == RightStickMode.DPAD_MIRROR || mode == RightStickMode.HOTKEYS)
                if (!showPauseMenuState.value || allowWhilePaused) {
                    handleRightStickClick(pressed = true, momentary = false)
                }
            }
            return true
        }
        val matched = PhysicalAction.entries.firstOrNull {
            val mapped = GrafxPrefs.getKeyCodeForAction(it)
            mapped != 0 && mapped == keyCode
        }
        if (matched != null) {
            if (matched.coreKeyMask != 0) {
                physicalKeyMask.updateAndGet { it or matched.coreKeyMask }
                pushCombinedKeys()
            } else if (event?.repeatCount == 0) {
                handleHotkey(matched, pressed = true)
            }
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_BUTTON_B &&
            !showPauseMenuState.value &&
            missingBiosInfoState.value == null
        ) {
            physicalKeyMask.updateAndGet { it or NativeCore.KEY_II }
            pushCombinedKeys()
            return true
        }
        if (activeSystem.isComputer &&
            !showPauseMenuState.value &&
            missingBiosInfoState.value == null &&
            keyCode != KeyEvent.KEYCODE_BACK &&
            keyCode != KeyEvent.KEYCODE_VOLUME_UP &&
            keyCode != KeyEvent.KEYCODE_VOLUME_DOWN &&
            keyCode != KeyEvent.KEYCODE_VOLUME_MUTE
        ) {
            val scancode = mapAndroidKeyToNecScancode(keyCode, event)
            if (scancode != NativeCore.NEC_KEY_NONE) {
                coreLock.withLock {
                    if (nativeHandle != 0L) NativeCore.nativeSendKey(nativeHandle, scancode, true)
                }
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return super.onKeyUp(keyCode, event)
        if (keyCode == KeyEvent.KEYCODE_BUTTON_THUMBR) {
            handleRightStickClick(pressed = false, momentary = false)
            return true
        }
        val matched = PhysicalAction.entries.firstOrNull {
            val mapped = GrafxPrefs.getKeyCodeForAction(it)
            mapped != 0 && mapped == keyCode
        }
        if (matched != null) {
            if (matched.coreKeyMask != 0) {
                physicalKeyMask.updateAndGet { it and matched.coreKeyMask.inv() }
                pushCombinedKeys()
            } else {
                handleHotkey(matched, pressed = false)
            }
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_BUTTON_B &&
            !showPauseMenuState.value &&
            missingBiosInfoState.value == null
        ) {
            physicalKeyMask.updateAndGet { it and NativeCore.KEY_II.inv() }
            pushCombinedKeys()
            return true
        }
        if (activeSystem.isComputer &&
            !showPauseMenuState.value &&
            missingBiosInfoState.value == null &&
            keyCode != KeyEvent.KEYCODE_BACK &&
            keyCode != KeyEvent.KEYCODE_VOLUME_UP &&
            keyCode != KeyEvent.KEYCODE_VOLUME_DOWN &&
            keyCode != KeyEvent.KEYCODE_VOLUME_MUTE
        ) {
            val scancode = mapAndroidKeyToNecScancode(keyCode, event)
            if (scancode != NativeCore.NEC_KEY_NONE) {
                coreLock.withLock {
                    if (nativeHandle != 0L) NativeCore.nativeSendKey(nativeHandle, scancode, false)
                }
                return true
            }
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onGenericMotionEvent(event: MotionEvent?): Boolean {
        if (event != null) {
            val src = event.source
            if ((src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
                (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
            ) {
                val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
                val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
                val stickX = event.getAxisValue(MotionEvent.AXIS_X)
                val stickY = event.getAxisValue(MotionEvent.AXIS_Y)
                val ax = if (kotlin.math.abs(hatX) > 0.3f) hatX else stickX
                val ay = if (kotlin.math.abs(hatY) > 0.3f) hatY else stickY

                physLx = if (kotlin.math.abs(stickX) > 0.08f) stickX.coerceIn(-1f, 1f) else 0f
                physLy = if (kotlin.math.abs(stickY) > 0.08f) stickY.coerceIn(-1f, 1f) else 0f

                val rawZ = event.getAxisValue(MotionEvent.AXIS_Z)
                val rawRz = event.getAxisValue(MotionEvent.AXIS_RZ)
                val useFallbackRxRy = kotlin.math.abs(rawZ) < 0.05f && kotlin.math.abs(rawRz) < 0.05f
                val rawRx = if (useFallbackRxRy) event.getAxisValue(MotionEvent.AXIS_RX) else rawZ
                val rawRy = if (useFallbackRxRy) event.getAxisValue(MotionEvent.AXIS_RY) else rawRz
                val rightDz = GrafxPrefs.getOverlayProfile(activeSystem).rightStickDeadzonePercent / 100f
                val (dzRx, dzRy) = applyRadialDeadzone(rawRx, rawRy, rightDz)
                physRx = dzRx
                physRy = dzRy
                updateRightStickDeflectedFlag()
                pushRightStickAnalogImmediate()

                var maskBits = 0
                if (ax < -0.45f) maskBits = maskBits or NativeCore.KEY_LEFT
                if (ax > 0.45f) maskBits = maskBits or NativeCore.KEY_RIGHT
                if (ay < -0.45f) maskBits = maskBits or NativeCore.KEY_UP
                if (ay > 0.45f) maskBits = maskBits or NativeCore.KEY_DOWN

                val lTrig = maxOf(
                    event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
                    event.getAxisValue(MotionEvent.AXIS_BRAKE),
                )
                val rTrig = maxOf(
                    event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
                    event.getAxisValue(MotionEvent.AXIS_GAS),
                )
                if (lTrig > 0.35f) maskBits = maskBits or NativeCore.KEY_V
                if (rTrig > 0.35f) maskBits = maskBits or NativeCore.KEY_VI

                val axisControlled = NativeCore.KEY_LEFT or NativeCore.KEY_RIGHT or
                    NativeCore.KEY_UP or NativeCore.KEY_DOWN or
                    NativeCore.KEY_V or NativeCore.KEY_VI
                physicalKeyMask.updateAndGet { (it and axisControlled.inv()) or maskBits }
                pushCombinedKeys()
                return true
            }

            if (activeSystem.isComputer &&
                ((src and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
                    (src and InputDevice.SOURCE_TOUCHPAD) == InputDevice.SOURCE_TOUCHPAD)
            ) {
                val relX = event.getAxisValue(MotionEvent.AXIS_RELATIVE_X)
                val relY = event.getAxisValue(MotionEvent.AXIS_RELATIVE_Y)
                val (dx, dy) = if (relX != 0f || relY != 0f) {
                    relX.roundToInt() to relY.roundToInt()
                } else {
                    val curX = event.x
                    val curY = event.y
                    val ddx = if (lastMouseX.isNaN()) 0 else (curX - lastMouseX).roundToInt()
                    val ddy = if (lastMouseY.isNaN()) 0 else (curY - lastMouseY).roundToInt()
                    lastMouseX = curX
                    lastMouseY = curY
                    ddx to ddy
                }
                var buttons = 0
                if ((event.buttonState and MotionEvent.BUTTON_PRIMARY) != 0) buttons = buttons or 1
                if ((event.buttonState and MotionEvent.BUTTON_SECONDARY) != 0) buttons = buttons or 2
                if ((event.buttonState and MotionEvent.BUTTON_TERTIARY) != 0) buttons = buttons or 4
                mouseButtonsMask = buttons
                sendMouseEvent(dx, dy, buttons)
                return true
            }
        }
        return super.onGenericMotionEvent(event)
    }

    private fun handleHotkey(action: PhysicalAction, pressed: Boolean) {
        when (action) {
            PhysicalAction.FAST_FORWARD -> {
                val cfg = GrafxPrefs.coreConfigState.value
                val hold = cfg.fastForwardMode.equals("hold", ignoreCase = true)
                val next = if (hold) pressed else if (pressed) !fastForward.get() else return
                fastForward.set(next)
                val rawMult = if (next) cfg.fastForwardMultiplier else 1.0f
                val mult = if (raHardcoreActive.get()) rawMult.coerceAtLeast(1.0f) else rawMult
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        NativeCore.nativeSetFastForwardMute(nativeHandle, cfg.muteAudioOnFastForward)
                        NativeCore.nativeSetFastForward(nativeHandle, mult)
                    }
                }
            }
            PhysicalAction.HOLD_FAST_FORWARD -> {
                val cfg = GrafxPrefs.coreConfigState.value
                fastForward.set(pressed)
                val rawMult = if (pressed) cfg.fastForwardMultiplier else 1.0f
                val mult = if (raHardcoreActive.get()) rawMult.coerceAtLeast(1.0f) else rawMult
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        NativeCore.nativeSetFastForwardMute(nativeHandle, cfg.muteAudioOnFastForward)
                        NativeCore.nativeSetFastForward(nativeHandle, mult)
                    }
                }
            }
            PhysicalAction.REWIND -> if (pressed) performRewindStep()
            PhysicalAction.QUICK_SAVE -> if (pressed) saveStateSlot(0)
            PhysicalAction.QUICK_LOAD -> if (pressed) loadStateSlot(0)
            PhysicalAction.TOGGLE_KEYBOARD -> if (pressed) toggleNecKeyboard()
            PhysicalAction.OPEN_MENU -> if (pressed) togglePauseMenu()
            PhysicalAction.TRANSLATE -> if (pressed) triggerAutoTranslator()
            else -> {}
        }
    }

    private fun activateRaRuntimeLocked(h: Long, session: RaGameSession, hardcore: Boolean) {
        NativeCore.raClearAll(h)
        for (ach in session.achievements) {
            val alreadyUnlocked = if (hardcore) ach.unlockedHardcore else ach.unlocked
            if (ach.flags == 3 && ach.memAddr.isNotBlank() && !alreadyUnlocked) {
                NativeCore.raActivateAchievement(h, ach.id, ach.memAddr)
            }
        }
        for (lb in session.leaderboards) {
            if (!lb.hidden && lb.mem.isNotBlank()) {
                NativeCore.raActivateLeaderboard(h, lb.id, lb.mem, lb.format.ifBlank { "VALUE" })
            }
        }
        if (session.richPresencePatch.isNotBlank() && (hardcore || GrafxPrefs.isRaRichPresence())) {
            NativeCore.raActivateRichPresence(h, session.richPresencePatch)
        }
    }

    private fun showRaStartupBanner(session: RaGameSession, hardcore: Boolean) {
        raBannerJob?.cancel()
        raBannerJob = activityScope.launch(Dispatchers.Main) {
            raStartupBannerState.value = session to hardcore
            delay(4000L)
            raStartupBannerState.value = null
        }
    }

    private fun showRaUnlockToast(ach: RaAchievementBadge, hardcore: Boolean) {
        if (!GrafxPrefs.isRaNotifications()) return
        raUnlockToastJob?.cancel()
        raUnlockToastJob = activityScope.launch(Dispatchers.Main) {
            raUnlockToastState.value = RaUnlockToastData(ach, hardcore)
            delay(3600L)
            raUnlockToastState.value = null
        }
    }

    private fun showRaMeasuredPill(text: String) {
        if (!GrafxPrefs.isRaProgressIndicators()) return
        raMeasuredPillJob?.cancel()
        raMeasuredPillJob = activityScope.launch(Dispatchers.Main) {
            raMeasuredPillState.value = text
            delay(2800L)
            raMeasuredPillState.value = null
        }
    }

    private fun startRaLoops() {
        raPollJob?.cancel()
        raPingJob?.cancel()

        raPollJob = activityScope.launch(Dispatchers.Default) {
            while (isActive && isRunning.get()) {
                delay(100L)
                if (isPaused.get() || nativeHandle == 0L) continue
                val events = mutableListOf<String>()
                var rpText = ""
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        while (true) {
                            val ev = NativeCore.raPollEvent(nativeHandle) ?: break
                            events.add(ev)
                        }
                        rpText = NativeCore.raGetRichPresence(nativeHandle).orEmpty()
                    }
                }
                if (rpText.isNotBlank() || events.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        if (rpText.isNotBlank()) {
                            raRichPresenceState.value = rpText
                        }
                        for (ev in events) {
                            handleRaEvent(ev)
                        }
                    }
                }
            }
        }

        raPingJob = activityScope.launch(Dispatchers.IO) {
            delay(5_000L)
            while (isActive && isRunning.get()) {
                val sess = raSessionState.value
                val hash = activeRaHash
                if (sess != null && hash.isNotBlank() && nativeHandle != 0L) {
                    val rp = coreLock.withLock {
                        if (nativeHandle != 0L) NativeCore.raGetRichPresence(nativeHandle).orEmpty() else ""
                    }
                    if (rp.isNotBlank()) {
                        raRichPresenceState.value = rp
                    }
                    RetroAchievementsClient.sendPing(sess.gameId, hash, rp, raHardcoreActive.get())
                }
                delay(120_000L)
            }
        }
    }

    private fun handleRaEvent(rawEvent: String) {
        val parts = rawEvent.split('|', limit = 5)
        val type = parts.getOrNull(0)?.toIntOrNull() ?: return
        val id = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val value = parts.getOrNull(2)?.toLongOrNull() ?: 0L
        val target = parts.getOrNull(3)?.toLongOrNull() ?: 0L
        val formatted = parts.getOrNull(4) ?: ""
        val sess = raSessionState.value ?: return
        val isHc = raHardcoreActive.get()

        when (type) {
            RA_EVT_ACH_TRIGGERED -> {
                val ach = sess.achievements.firstOrNull { it.id == id } ?: return
                val updatedList = sess.achievements.map {
                    if (it.id == id) {
                        it.copy(
                            unlocked = true,
                            unlockedCasual = true,
                            unlockedHardcore = it.unlockedHardcore || isHc,
                        )
                    } else it
                }
                raSessionState.value = sess.copy(achievements = updatedList)
                raPrimedMapState.value = raPrimedMapState.value - id
                raMeasuredMapState.value = raMeasuredMapState.value - id
                coreLock.withLock {
                    if (nativeHandle != 0L) NativeCore.raDeactivateAchievement(nativeHandle, id)
                }
                showRaUnlockToast(ach, isHc)
                val hash = activeRaHash.ifBlank { sess.gameHash }
                activityScope.launch(Dispatchers.IO) {
                    RetroAchievementsClient.awardAchievement(id, isHc, hash)
                }
            }
            RA_EVT_ACH_PRIMED -> {
                val ach = sess.achievements.firstOrNull { it.id == id } ?: return
                raPrimedMapState.value = raPrimedMapState.value + (id to ach)
            }
            RA_EVT_ACH_UNPRIMED, RA_EVT_ACH_RESET -> {
                raPrimedMapState.value = raPrimedMapState.value - id
            }
            RA_EVT_ACH_MEASURED -> {
                val ach = sess.achievements.firstOrNull { it.id == id }
                raMeasuredMapState.value = raMeasuredMapState.value + (id to RaMeasuredProgress(value, target, formatted))
                val label = formatted.ifBlank { "$value/$target" }
                showRaMeasuredPill(if (ach != null) "${ach.title}: $label" else label)
            }
            RA_EVT_LBOARD_STARTED, RA_EVT_LBOARD_UPDATED -> {
                if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
                    val lb = sess.leaderboards.firstOrNull { it.id == id }
                    val scoreLabel = formatted.ifBlank { value.toString() }
                    raActiveLeaderboardState.value = RaActiveLeaderboardData(
                        id = id,
                        title = lb?.title ?: getString(R.string.ra_leaderboard_fallback_fmt, id),
                        scoreText = scoreLabel,
                    )
                }
            }
            RA_EVT_LBOARD_CANCELED -> {
                if (raActiveLeaderboardState.value?.id == id) {
                    raActiveLeaderboardState.value = null
                }
            }
            RA_EVT_LBOARD_TRIGGERED -> {
                if (raActiveLeaderboardState.value?.id == id) {
                    raActiveLeaderboardState.value = null
                }
                val lb = sess.leaderboards.firstOrNull { it.id == id }
                val scoreLabel = formatted.ifBlank { value.toString() }
                if (isHc) {
                    val hash = activeRaHash.ifBlank { sess.gameHash }
                    activityScope.launch(Dispatchers.IO) {
                        RetroAchievementsClient.submitLeaderboard(id, value.toInt(), hash, true)
                    }
                    if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
                        showToast(getString(R.string.ra_lb_submitted_fmt, lb?.title ?: getString(R.string.ra_leaderboard_fallback_fmt, id), scoreLabel))
                    }
                }
            }
        }
    }

    private fun requestRaModeSwitch(targetHardcore: Boolean) {
        if (targetHardcore == raHardcoreActive.get()) {
            GrafxPrefs.setRaHardcore(targetHardcore)
            return
        }
        if (!targetHardcore) {
            performSwitchToCasual(persistPref = true)
        } else {
            showSwitchToHardcoreDialogState.value = true
        }
    }

    private fun performSwitchToCasual(persistPref: Boolean = true) {
        if (persistPref) {
            GrafxPrefs.setRaHardcore(false)
        }
        raHardcoreActive.set(false)
        raHardcoreActiveState.value = false
        coreLock.withLock {
            if (nativeHandle != 0L) {
                NativeCore.setHardcoreMode(nativeHandle, false)
                romEntry?.let { rom ->
                    applyCoreConfigLocked(nativeHandle, rom)
                    val cheats = GrafxPrefs.getCheatsForRom(RomRepository.getRomStorageKey(rom))
                    applyCheatsLocked(nativeHandle, cheats)
                }
                raSessionState.value?.let { activateRaRuntimeLocked(nativeHandle, it, false) }
            }
        }
        showToast(getString(R.string.ra_switched_casual_toast))
        val sess = raSessionState.value
        if (RetroAchievementsClient.isLoggedIn()) {
            if (sess != null) {
                showRaStartupBanner(sess, false)
                val hash = activeRaHash.ifBlank { sess.gameHash }
                if (hash.isNotBlank()) {
                    activityScope.launch(Dispatchers.IO) {
                        RetroAchievementsClient.startSession(sess.gameId, hash, false)
                    }
                }
            } else {
                refreshRaSessionAsync()
            }
        } else {
            refreshRaSessionAsync()
        }
    }

    private fun executeSwitchToHardcore() {
        GrafxPrefs.setRaHardcore(true)
        GrafxPrefs.setRaRichPresence(true)
        raHardcoreActive.set(true)
        raHardcoreActiveState.value = true
        disableSlowMotion()
        raPrimedMapState.value = emptyMap()
        raMeasuredMapState.value = emptyMap()
        raActiveLeaderboardState.value = null

        coreLock.withLock {
            if (nativeHandle != 0L) {
                NativeCore.nativeCheatsClear(nativeHandle)
                if (fastForward.get()) {
                    val clamped = GrafxPrefs.coreConfigState.value.fastForwardMultiplier.coerceAtLeast(1.0f)
                    NativeCore.nativeSetFastForward(nativeHandle, clamped)
                }
                romEntry?.let { applyCoreConfigLocked(nativeHandle, it) }
                NativeCore.setHardcoreMode(nativeHandle, true)
                NativeCore.nativeReset(nativeHandle)
                NativeCore.raReset(nativeHandle)
                raSessionState.value?.let { activateRaRuntimeLocked(nativeHandle, it, true) }
            }
        }

        requestVideoRender()
        showToast(getString(R.string.ra_switched_hardcore_toast))
        val sess = raSessionState.value
        if (sess != null) {
            showRaStartupBanner(sess, true)
            val hash = activeRaHash.ifBlank { sess.gameHash }
            if (hash.isNotBlank()) {
                activityScope.launch(Dispatchers.IO) {
                    RetroAchievementsClient.startSession(sess.gameId, hash, true)
                }
            }
            startRaLoops()
        } else if (RetroAchievementsClient.isLoggedIn()) {
            refreshRaSessionAsync()
        }
    }
}

@Composable
private fun NecMouseControlStrip(
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit,
) {
    val colors = watermelon
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xD9101322))
            .border(1.dp, Color(0xFF334155), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Icon(Icons.Filled.Mouse, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
        Text(
            text = stringResource(R.string.nec_trackpad_hint),
            color = Color(0xFFCBD5E1),
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0xFF1E293B))
                .border(1.dp, Color(0xFF475569), RoundedCornerShape(7.dp))
                .clickable(onClick = onLeftClick)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                text = stringResource(R.string.nec_mouse_left_btn),
                color = Color(0xFFF8FAFC),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0xFF1E293B))
                .border(1.dp, Color(0xFF475569), RoundedCornerShape(7.dp))
                .clickable(onClick = onRightClick)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                text = stringResource(R.string.nec_mouse_right_btn),
                color = Color(0xFFF8FAFC),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SwapMediaDialog(
    system: ConsoleSystem,
    slotLabels: Map<Int, String>,
    onInsert: (Int) -> Unit,
    onEject: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val slots = if (system.isComputer) listOf(0, 1) else listOf(0)
    StormModalDialog(
        onDismissRequest = onDismiss,
        showBottomBackButton = true,
        maxWidth = 440.dp,
    ) {
        MaterialSurface(
            color = colors.bg,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.line, RoundedCornerShape(22.dp)),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.greenDim)
                            .border(1.dp, colors.green.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Album, contentDescription = null, tint = colors.green, modifier = Modifier.size(19.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.swap_media_title),
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                        )
                        Text(
                            text = stringResource(R.string.swap_media_subtitle),
                            color = colors.text2,
                            fontSize = 11.sp,
                        )
                    }
                }

                slots.forEach { slot ->
                    val currentName = slotLabels[slot]
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = stringResource(R.string.swap_media_slot_fmt, slot + 1),
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = currentName ?: stringResource(R.string.swap_media_empty),
                                color = if (currentName != null) colors.green else colors.text2,
                                fontFamily = WatermelonMono,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                maxLines = 3,
                                softWrap = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (currentName != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.surface2)
                                        .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                                        .clickable { onEject(slot) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Eject, contentDescription = null, tint = colors.text2, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = stringResource(R.string.swap_media_eject),
                                            color = colors.text,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.green)
                                    .clickable { onInsert(slot) }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.swap_media_insert),
                                    color = Color(0xFF05060A),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingBiosPreLaunchDialog(
    biosInfo: SystemBiosInfo,
    onOpenBiosManager: () -> Unit,
    onRetry: () -> Unit,
    onExit: () -> Unit,
) {
    val colors = watermelon
    val expectedList = remember(biosInfo.expectedFiles) {
        biosInfo.expectedFiles.joinToString(", ").ifBlank { "-" }
    }
    StormModalDialog(
        onDismissRequest = onExit,
        showBottomBackButton = false,
        maxWidth = 460.dp,
    ) {
        MaterialSurface(
            color = colors.bg,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.65f), RoundedCornerShape(22.dp)),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x26F59E0B))
                            .border(1.dp, Color(0x88F59E0B), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.bios_missing_title),
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                        )
                        Text(
                            text = biosInfo.system.fullName,
                            color = Color(0xFFF59E0B),
                            fontFamily = WatermelonMono,
                            fontSize = 11.sp,
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.bios_missing_body_fmt, biosInfo.system.fullName, expectedList),
                    color = colors.text2,
                    fontSize = 13.sp,
                )

                if (biosInfo.note.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                    ) {
                        Icon(Icons.Filled.Memory, contentDescription = null, tint = colors.text2, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(biosInfo.note, color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.green)
                            .clickable(onClick = onOpenBiosManager)
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Settings, contentDescription = null, tint = Color(0xFF05060A), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.bios_missing_open_settings),
                                color = Color(0xFF05060A),
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surface2)
                                .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                                .clickable(onClick = onRetry)
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = colors.text, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.bios_missing_retry),
                                    color = colors.text,
                                    fontFamily = SpaceGrotesk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                                .clickable(onClick = onExit)
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.bios_missing_exit),
                                color = colors.text2,
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
