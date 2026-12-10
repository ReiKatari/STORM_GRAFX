package com.stormgrafx.emulator.ui.emulator

import android.content.Context
import android.content.SharedPreferences
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Tune
import com.stormgrafx.emulator.ui.common.StormShaderGalleryDialog
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.BiosRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RaGameSession
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.model.BiosStatusKind
import com.stormgrafx.emulator.model.CheatItem
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.ui.common.StormChoiceOption
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCard
import com.stormgrafx.emulator.ui.common.StormDsPreferenceCategory
import com.stormgrafx.emulator.ui.common.StormDsSwitch
import com.stormgrafx.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormgrafx.emulator.ui.common.StormPreferenceCardRow
import com.stormgrafx.emulator.ui.common.StormSettingsChoiceDialog
import com.stormgrafx.emulator.ui.common.UnifiedBackButton
import com.stormgrafx.emulator.ui.common.bouncingClickable
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.ra.GameAchievementsDialog
import com.stormgrafx.emulator.ui.ra.RaMeasuredProgress
import com.stormgrafx.emulator.ui.settings.InterlockInlineHint
import com.stormgrafx.emulator.ui.settings.VideoInterlockBanner
import com.stormgrafx.emulator.ui.settings.VideoInterlockCompactLine
import com.stormgrafx.emulator.ui.settings.applyBalancedProfile
import com.stormgrafx.emulator.ui.settings.computeVideoInterlockState
import com.stormgrafx.emulator.ui.settings.readDisplayRefreshHz
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import ru.stormgames.grafx.NativeCore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private enum class PauseSubDialog {
    NONE,
    SLOTS,
    SLOW_MOTION,
    VIDEO,
    AUDIO_MIXER,
    NEC_HARDWARE,
    CHEATS,
    CORE_ENGINE,
    ACHIEVEMENTS,
    CUSTOMIZER,
}

@Composable
internal fun RequestInitialFocus(focusRequester: FocusRequester) {
    LaunchedEffect(focusRequester) {
        repeat(12) {
            if (runCatching { focusRequester.requestFocus() }.isSuccess) {
                return@LaunchedEffect
            }
            delay(30)
        }
    }
}

internal fun pauseOptionIcon(option: PauseOptionId): ImageVector {
    return when (option) {
        GrafxPauseMenuOption.SAVE_STATE -> Icons.Filled.Download
        GrafxPauseMenuOption.LOAD_STATE -> Icons.Filled.Upload
        GrafxPauseMenuOption.QUICK_SLOT_CAROUSEL -> Icons.Filled.Layers
        GrafxPauseMenuOption.LOAD_PERIODIC_AUTOSAVE -> Icons.Filled.AccessTime
        GrafxPauseMenuOption.FAST_FORWARD -> Icons.Filled.FastForward
        GrafxPauseMenuOption.SLOW_MOTION -> Icons.Filled.HourglassTop
        GrafxPauseMenuOption.FRAME_ADVANCE -> Icons.Filled.SkipNext
        GrafxPauseMenuOption.REWIND -> Icons.Filled.History
        GrafxPauseMenuOption.KEYBOARD -> Icons.Filled.Keyboard
        GrafxPauseMenuOption.SWAP_MEDIA -> Icons.Filled.Album
        GrafxPauseMenuOption.TAKE_SCREENSHOT -> Icons.Filled.CameraAlt
        GrafxPauseMenuOption.SKINS -> Icons.Filled.Devices
        GrafxPauseMenuOption.OVERLAY -> Icons.Filled.Gamepad
        GrafxPauseMenuOption.SCREEN -> Icons.Filled.AspectRatio
        GrafxPauseMenuOption.VIDEO -> Icons.Filled.Palette
        GrafxPauseMenuOption.AUDIO -> Icons.Filled.GraphicEq
        GrafxPauseMenuOption.NEC_HARDWARE -> Icons.Filled.DeveloperBoard
        GrafxPauseMenuOption.CHEATS -> Icons.Filled.Tune
        GrafxPauseMenuOption.RAM_FINDER -> Icons.Filled.Search
        GrafxPauseMenuOption.PATCH -> Icons.Filled.Build
        GrafxPauseMenuOption.CORE -> Icons.Filled.Memory
        GrafxPauseMenuOption.VIEW_ACHIEVEMENTS -> Icons.Filled.EmojiEvents
        GrafxPauseMenuOption.SETTINGS -> Icons.Filled.Settings
        GrafxPauseMenuOption.RESET -> Icons.Filled.RestartAlt
        GrafxPauseMenuOption.EXIT -> Icons.AutoMirrored.Filled.Logout
        else -> Icons.Filled.Settings
    }
}

private fun isDestructive(option: GrafxPauseMenuOption): Boolean {
    return option == GrafxPauseMenuOption.RESET || option == GrafxPauseMenuOption.EXIT
}

private fun needsConfirmation(option: GrafxPauseMenuOption): Boolean = isDestructive(option)

private fun isHardcoreLocked(option: GrafxPauseMenuOption, raHardcoreActive: Boolean): Boolean {
    if (!raHardcoreActive) return false
    return option == GrafxPauseMenuOption.LOAD_STATE ||
        option == GrafxPauseMenuOption.LOAD_PERIODIC_AUTOSAVE ||
        option == GrafxPauseMenuOption.REWIND ||
        option == GrafxPauseMenuOption.SLOW_MOTION ||
        option == GrafxPauseMenuOption.FRAME_ADVANCE ||
        option == GrafxPauseMenuOption.CHEATS ||
        option == GrafxPauseMenuOption.RAM_FINDER ||
        option == GrafxPauseMenuOption.PATCH
}

private fun formatHoursLabel(context: Context, duration: Duration): String {
    val totalMins = duration.inWholeMinutes
    val h = totalMins / 60
    val m = totalMins % 60
    return if (h > 0) {
        context.getString(R.string.v870_pause_time_hm, h, m)
    } else {
        context.getString(R.string.v870_pause_time_m, m)
    }
}

@Composable
fun PauseMenuOverlay(
    rom: RomEntry,
    system: ConsoleSystem,
    boxArtPath: String?,
    sessionStartMs: Long,
    activeCoreName: String,
    activeBackendLabel: String,
    fastForwardActive: Boolean,
    rewindAvailableFrames: Int,
    raSession: RaGameSession?,
    raHardcoreActive: Boolean = false,
    raRichPresence: String = "",
    raPrimedIds: Set<Int> = emptySet(),
    raMeasuredMap: Map<Int, RaMeasuredProgress> = emptyMap(),
    nativeHandle: Long = 0L,
    keyboardVisible: Boolean = false,
    slowMotionActive: Boolean = false,
    slowMotionSpeed: Float = 0.5f,
    rightStickMode: Int = 0,
    necMouseEnabled: Boolean = false,
    onResume: () -> Unit,
    onQuickSave: (Int) -> Unit,
    onQuickLoad: (Int) -> Unit,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onRewindStep: () -> Unit,
    onToggleFastForward: () -> Unit,
    onSelectSlowMotionSpeed: (Float) -> Unit = {},
    onDisableSlowMotion: () -> Unit = {},
    onFrameAdvance: () -> Unit = {},
    onLoadPeriodicAutosave: () -> Unit = {},
    onRightStickModeChanged: (Int) -> Unit = {},
    onToggleNecMouse: (Boolean) -> Unit = {},
    onToggleKeyboard: () -> Unit = {},
    onSwapMedia: () -> Unit = {},
    onToggleHardcoreMode: (Boolean) -> Unit = {},
    onHardcoreBlocked: (String) -> Unit = {},
    onOpenSkinPicker: () -> Unit,
    onOpenOverlayPicker: () -> Unit,
    onOpenLayoutEditor: () -> Unit,
    onOpenRamFinder: () -> Unit,
    onOpenRaAccount: () -> Unit,
    onConfigApplied: () -> Unit,
    onCheatsUpdated: (List<CheatItem>) -> Unit,
    onApplySoftPatch: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onOpenSettings: () -> Unit,
    onReset: () -> Unit,
    onExit: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
    val cfg = GrafxPrefs.coreConfigState.value

    var subDialog by remember { mutableStateOf(PauseSubDialog.NONE) }
    var confirmingOption by remember { mutableStateOf<GrafxPauseMenuOption?>(null) }
    var activeQuickSlot by remember { mutableIntStateOf(GrafxPrefs.getActiveQuickSlot()) }
    var localSlowMotionActive by remember(slowMotionActive) { mutableStateOf(slowMotionActive) }
    var localSlowMotionSpeed by remember(slowMotionSpeed) { mutableFloatStateOf(slowMotionSpeed) }
    var localRightStickMode by remember(rightStickMode) { mutableIntStateOf(rightStickMode) }
    var localNecMouseEnabled by remember(necMouseEnabled) { mutableStateOf(necMouseEnabled) }
    val isExtendedPauseMenuEnabled = cfg.extendedPauseMenu

    val store = remember(context) { PauseMenuCustomizationStore(context, isFirmwareMode = false) }
    var customizationVersion by remember { mutableIntStateOf(0) }
    val resumeFocusRequester = remember { FocusRequester() }

    DisposableEffect(context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key.startsWith("pause_menu_")) {
                customizationVersion++
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    val batteryManager = remember(context) {
        context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    }
    var batteryLevelState by remember { mutableStateOf<Int?>(null) }
    val timeFormatter = remember {
        SimpleDateFormat("HH:mm", Locale.getDefault())
    }
    var currentTimeStr by remember {
        mutableStateOf(timeFormatter.format(Date()))
    }
    var sessionDurationMs by remember(sessionStartMs) {
        mutableStateOf((System.currentTimeMillis() - sessionStartMs).coerceAtLeast(0L))
    }

    LaunchedEffect(batteryManager, sessionStartMs) {
        while (true) {
            val level = withContext(Dispatchers.IO) {
                batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            }
            batteryLevelState = if (level in 0..100) level else null
            currentTimeStr = timeFormatter.format(Date())
            sessionDurationMs = (System.currentTimeMillis() - sessionStartMs).coerceAtLeast(0L)
            delay(30_000L)
        }
    }
    val batteryLevel = batteryLevelState

    val formattedSession = remember(sessionDurationMs) {
        val durationSec = sessionDurationMs / 1000L
        val mins = durationSec / 60L
        val hours = mins / 60L
        val remMins = mins % 60L
        when {
            mins < 1L -> context.getString(R.string.pause_session_less_than_minute)
            hours > 0L -> context.getString(R.string.pause_session_hours_minutes, hours.toInt(), remMins.toInt())
            else -> context.getString(R.string.pause_session_minutes, mins.toInt())
        }
    }

    val supportsMediaSwap = system.isComputer || system == ConsoleSystem.TGCD || system == ConsoleSystem.PCFX
    val availableOptions = remember(system, supportsMediaSwap) {
        buildList {
            add(GrafxPauseMenuOption.SAVE_STATE)
            add(GrafxPauseMenuOption.LOAD_STATE)
            add(GrafxPauseMenuOption.QUICK_SLOT_CAROUSEL)
            add(GrafxPauseMenuOption.LOAD_PERIODIC_AUTOSAVE)
            add(GrafxPauseMenuOption.FAST_FORWARD)
            add(GrafxPauseMenuOption.SLOW_MOTION)
            add(GrafxPauseMenuOption.FRAME_ADVANCE)
            add(GrafxPauseMenuOption.REWIND)
            if (system.isComputer) {
                add(GrafxPauseMenuOption.KEYBOARD)
            }
            if (supportsMediaSwap) {
                add(GrafxPauseMenuOption.SWAP_MEDIA)
            }
            add(GrafxPauseMenuOption.TAKE_SCREENSHOT)
            add(GrafxPauseMenuOption.SKINS)
            add(GrafxPauseMenuOption.OVERLAY)
            add(GrafxPauseMenuOption.SCREEN)
            add(GrafxPauseMenuOption.VIDEO)
            add(GrafxPauseMenuOption.AUDIO)
            add(GrafxPauseMenuOption.NEC_HARDWARE)
            add(GrafxPauseMenuOption.CHEATS)
            add(GrafxPauseMenuOption.RAM_FINDER)
            add(GrafxPauseMenuOption.PATCH)
            add(GrafxPauseMenuOption.CORE)
            add(GrafxPauseMenuOption.VIEW_ACHIEVEMENTS)
            add(GrafxPauseMenuOption.SETTINGS)
            add(GrafxPauseMenuOption.RESET)
            add(GrafxPauseMenuOption.EXIT)
        }
    }

    val displayedOptions = remember(availableOptions, isExtendedPauseMenuEnabled, customizationVersion) {
        store.getVisibleOrderedOptions(availableOptions, isExtendedPauseMenuEnabled)
    }

    val gridColumns = if (isLandscape) {
        when {
            displayedOptions.size <= 9 -> 3
            displayedOptions.size <= 12 -> 4
            else -> 5
        }
    } else {
        3
    }
    val panelMaxWidth = if (isLandscape) {
        when (gridColumns) {
            3 -> 480.dp
            4 -> 560.dp
            else -> 650.dp
        }
    } else {
        460.dp
    }

    BackHandler {
        when {
            subDialog != PauseSubDialog.NONE -> subDialog = PauseSubDialog.NONE
            confirmingOption != null -> confirmingOption = null
            else -> onResume()
        }
    }

    val handleOptionClick: (GrafxPauseMenuOption) -> Unit = { option ->
        when (option) {
            GrafxPauseMenuOption.SAVE_STATE -> {
                onQuickSave(activeQuickSlot)
                onResume()
            }
            GrafxPauseMenuOption.LOAD_STATE -> {
                if (raHardcoreActive) {
                    onHardcoreBlocked(context.getString(R.string.ra_hardcore_blocked_load_state))
                } else {
                    onQuickLoad(activeQuickSlot)
                    onResume()
                }
            }
            GrafxPauseMenuOption.QUICK_SLOT_CAROUSEL -> {
                subDialog = PauseSubDialog.SLOTS
            }
            GrafxPauseMenuOption.LOAD_PERIODIC_AUTOSAVE -> {
                if (raHardcoreActive) {
                    onHardcoreBlocked(context.getString(R.string.load_periodic_unavailable_hardcore))
                } else {
                    onLoadPeriodicAutosave()
                    onResume()
                }
            }
            GrafxPauseMenuOption.FAST_FORWARD -> onToggleFastForward()
            GrafxPauseMenuOption.SLOW_MOTION -> {
                if (raHardcoreActive) {
                    onHardcoreBlocked(context.getString(R.string.slow_motion_unavailable_hardcore))
                } else {
                    subDialog = PauseSubDialog.SLOW_MOTION
                }
            }
            GrafxPauseMenuOption.FRAME_ADVANCE -> {
                if (raHardcoreActive) {
                    onHardcoreBlocked(context.getString(R.string.frame_advance_unavailable_hardcore))
                } else {
                    onFrameAdvance()
                }
            }
            GrafxPauseMenuOption.REWIND -> {
                if (raHardcoreActive) {
                    onHardcoreBlocked(context.getString(R.string.ra_hardcore_blocked_rewind))
                } else {
                    onRewindStep()
                }
            }
            GrafxPauseMenuOption.KEYBOARD -> {
                onToggleKeyboard()
                onResume()
            }
            GrafxPauseMenuOption.SWAP_MEDIA -> onSwapMedia()
            GrafxPauseMenuOption.TAKE_SCREENSHOT -> {
                onTakeScreenshot()
                onResume()
            }
            GrafxPauseMenuOption.SKINS -> onOpenSkinPicker()
            GrafxPauseMenuOption.OVERLAY -> onOpenOverlayPicker()
            GrafxPauseMenuOption.SCREEN -> onOpenLayoutEditor()
            GrafxPauseMenuOption.VIDEO -> subDialog = PauseSubDialog.VIDEO
            GrafxPauseMenuOption.AUDIO -> subDialog = PauseSubDialog.AUDIO_MIXER
            GrafxPauseMenuOption.NEC_HARDWARE -> subDialog = PauseSubDialog.NEC_HARDWARE
            GrafxPauseMenuOption.CHEATS -> {
                if (raHardcoreActive) {
                    onHardcoreBlocked(context.getString(R.string.ra_hardcore_blocked_cheats))
                } else {
                    subDialog = PauseSubDialog.CHEATS
                }
            }
            GrafxPauseMenuOption.RAM_FINDER -> {
                if (raHardcoreActive) {
                    onHardcoreBlocked(context.getString(R.string.ra_hardcore_blocked_ram_finder))
                } else {
                    onOpenRamFinder()
                }
            }
            GrafxPauseMenuOption.PATCH -> {
                if (raHardcoreActive) {
                    onHardcoreBlocked(context.getString(R.string.ra_hardcore_blocked_patch))
                } else {
                    onApplySoftPatch()
                }
            }
            GrafxPauseMenuOption.CORE -> subDialog = PauseSubDialog.CORE_ENGINE
            GrafxPauseMenuOption.VIEW_ACHIEVEMENTS -> subDialog = PauseSubDialog.ACHIEVEMENTS
            GrafxPauseMenuOption.SETTINGS -> onOpenSettings()
            GrafxPauseMenuOption.RESET, GrafxPauseMenuOption.EXIT -> confirmingOption = option
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.82f else 0.65f))
            .focusProperties { canFocus = false }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onResume() }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.key == Key.ButtonB || event.key == Key.Back || event.key == Key.Escape)
                ) {
                    when {
                        subDialog != PauseSubDialog.NONE -> subDialog = PauseSubDialog.NONE
                        confirmingOption != null -> confirmingOption = null
                        else -> onResume()
                    }
                    true
                } else {
                    false
                }
            },
        contentAlignment = if (isLandscape) Alignment.Center else Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = panelMaxWidth)
                .fillMaxWidth()
                .stormHorizontalSafePadding()
                .navigationBarsPadding()
                .padding(bottom = if (isLandscape) 4.dp else 12.dp)
                .focusProperties { canFocus = false }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { /* consume clicks inside panel */ },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val horizontalEdge = if (isLandscape) 16.dp else 12.dp

            // Top Information Bar: Game Cover, Title, Paused, Session Telemetry & Resume Button (1:1 STORM DS)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalEdge, vertical = if (isLandscape) 3.dp else 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.line, RoundedCornerShape(16.dp))
                    .padding(horizontal = 11.dp, vertical = if (isLandscape) 6.dp else 7.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        // Game Cover
                        Box(
                            modifier = Modifier
                                .size(if (isLandscape) 34.dp else 36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surface2)
                                .border(1.dp, colors.line, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!boxArtPath.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context).data(File(boxArtPath)).build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.VideogameAsset,
                                    contentDescription = null,
                                    tint = colors.green,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        Spacer(Modifier.width(9.dp))

                        // Title & Paused info
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = rom.customName.ifBlank { rom.displayTitle },
                                color = colors.text,
                                fontFamily = Manrope,
                                fontSize = if (isLandscape) 13.5.sp else 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 1.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(colors.red.copy(alpha = 0.15f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.pause_paused_label),
                                        color = colors.red,
                                        fontFamily = Manrope,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp,
                                    )
                                }

                                if (raSession != null) {
                                    Spacer(Modifier.width(5.dp))
                                    val modeCol = if (raHardcoreActive) Color(0xFFFACC15) else Color(0xFF38BDF8)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(modeCol.copy(alpha = 0.18f))
                                            .border(0.75.dp, modeCol.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                            .clickable { onToggleHardcoreMode(!raHardcoreActive) }
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    ) {
                                        Text(
                                            text = stringResource(
                                                if (raHardcoreActive) R.string.pause_ra_hardcore else R.string.pause_ra_casual,
                                            ),
                                            color = modeCol,
                                            fontFamily = Manrope,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                val hours = rom.totalPlaySeconds.takeIf { it > 0L }?.let {
                                    formatHoursLabel(context, it.seconds)
                                }
                                if (hours != null) {
                                    Text(
                                        text = hours,
                                        color = colors.text2,
                                        fontFamily = Manrope,
                                        fontSize = 9.sp,
                                        modifier = Modifier.padding(start = 6.dp),
                                    )
                                }
                                if (isLandscape) {
                                    Text(
                                        text = buildString {
                                            append(" • ")
                                            append(currentTimeStr)
                                            if (batteryLevel != null) {
                                                append(" • ")
                                                append(stringResource(R.string.battery_format, batteryLevel))
                                            }
                                            append(" • ")
                                            append(formattedSession)
                                        },
                                        color = colors.text2,
                                        fontFamily = Manrope,
                                        fontSize = 9.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        // Resume Pill Button
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surface2)
                                .border(1.5.dp, colors.green.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                                .bouncingClickable(onClick = onResume)
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(R.string.pause_resume),
                                    tint = colors.green,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.pause_resume),
                                    color = colors.green,
                                    fontFamily = Manrope,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    if (raRichPresence.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = raRichPresence,
                            color = if (raHardcoreActive) Color(0xFFFACC15) else colors.green,
                            fontFamily = Manrope,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (!isLandscape) {
                        Spacer(Modifier.height(5.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surface2.copy(alpha = 0.65f))
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.AccessTime,
                                    contentDescription = null,
                                    tint = colors.text2,
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = currentTimeStr,
                                    color = colors.text,
                                    fontFamily = Manrope,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }

                            if (batteryLevel != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.BatteryStd,
                                        contentDescription = null,
                                        tint = if (batteryLevel <= 20) colors.red else colors.green,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = stringResource(R.string.battery_format, batteryLevel),
                                        color = colors.text,
                                        fontFamily = Manrope,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.HourglassTop,
                                    contentDescription = null,
                                    tint = colors.text2,
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.pause_session_duration_format, formattedSession),
                                    color = colors.text2,
                                    fontFamily = Manrope,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Quick Slot Bar (Portrait - right below top bar, 1:1 STORM DS)
            if (!isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalEdge, vertical = 3.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(11.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { subDialog = PauseSubDialog.SLOTS },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Layers,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.quick_slot_carousel_title),
                                color = colors.text,
                                fontFamily = Manrope,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.quick_slot_active_slot_header, activeQuickSlot),
                                color = colors.green,
                                fontFamily = Manrope,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.greenDim)
                            .border(1.dp, colors.green.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                            .bouncingClickable {
                                onQuickSave(activeQuickSlot)
                                onResume()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.quick_slot_btn_save),
                            color = colors.green,
                            fontFamily = Manrope,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.surface3)
                            .border(
                                1.dp,
                                if (raHardcoreActive) Color(0xFFFACC15).copy(alpha = 0.55f) else colors.line,
                                RoundedCornerShape(7.dp),
                            )
                            .bouncingClickable {
                                if (raHardcoreActive) {
                                    onHardcoreBlocked(context.getString(R.string.ra_hardcore_blocked_load_state))
                                } else {
                                    onQuickLoad(activeQuickSlot)
                                    onResume()
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (raHardcoreActive) "HC" else stringResource(R.string.quick_slot_btn_load),
                            color = if (raHardcoreActive) Color(0xFFFACC15) else colors.text,
                            fontFamily = Manrope,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.line, RoundedCornerShape(7.dp))
                            .bouncingClickable { subDialog = PauseSubDialog.SLOTS }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.pause_quick_slot_fmt, activeQuickSlot),
                            color = colors.green,
                            fontFamily = Manrope,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }

            val compactHeight = displayedOptions.size > 12

            // Customizable Icon Tile Grid (Zero Section Headers, Zero Scroll)
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .padding(horizontal = horizontalEdge, vertical = 4.dp),
            ) {
                items(displayedOptions, key = { it.name }) { option ->
                    val locked = isHardcoreLocked(option, raHardcoreActive)
                    val badge = optionBadgeFor(
                        option = option,
                        locked = locked,
                        activeQuickSlot = activeQuickSlot,
                        fastForwardActive = fastForwardActive,
                        fastForwardMultiplier = cfg.fastForwardMultiplier,
                        slowMotionActive = localSlowMotionActive,
                        slowMotionSpeed = localSlowMotionSpeed,
                        rewindAvailableFrames = rewindAvailableFrames,
                        keyboardVisible = keyboardVisible,
                        supportsMediaSwap = supportsMediaSwap,
                        system = system,
                        resolutionScale = cfg.resolutionScale,
                        activeCoreName = activeCoreName,
                        raSession = raSession,
                        raHardcoreActive = raHardcoreActive,
                        framesUnitFmt = R.string.unit_frames_short,
                    )

                    PauseOptionTile(
                        label = stringResource(option.textResource),
                        icon = pauseOptionIcon(option),
                        badge = badge,
                        isLandscape = isLandscape,
                        compactHeight = compactHeight,
                        destructive = isDestructive(option),
                        lockedInHardcore = locked,
                        focusRequester = if (option == displayedOptions.firstOrNull()) resumeFocusRequester else null,
                        onClick = {
                            if (needsConfirmation(option)) {
                                confirmingOption = option
                            } else {
                                handleOptionClick(option)
                            }
                        },
                    )
                }
            }

            // Bottom Controls Row: Back (Landscape) + Quick Slot (Landscape) + Extended Pause Menu Switch + Customize
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalEdge, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isLandscape) {
                    UnifiedBackButton(
                        onClick = onResume,
                        size = 38.dp,
                        iconSize = 18.dp,
                    )
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(11.dp))
                            .clickable { subDialog = PauseSubDialog.SLOTS }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Layers,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = stringResource(R.string.quick_slot_active_slot_header, activeQuickSlot),
                            color = colors.green,
                            fontFamily = Manrope,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }

                // Extended Pause Menu Switch
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (isLandscape) 38.dp else 40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(11.dp))
                        .clickable {
                            GrafxPrefs.updateCoreConfig { it.copy(extendedPauseMenu = !isExtendedPauseMenuEnabled) }
                        }
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DashboardCustomize,
                            contentDescription = null,
                            tint = if (isExtendedPauseMenuEnabled) colors.green else colors.text2,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = stringResource(R.string.pause_extended_menu),
                            color = colors.text,
                            fontFamily = Manrope,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Switch(
                        checked = isExtendedPauseMenuEnabled,
                        onCheckedChange = { checked ->
                            GrafxPrefs.updateCoreConfig { it.copy(extendedPauseMenu = checked) }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.green,
                            checkedTrackColor = colors.greenDim,
                            uncheckedThumbColor = colors.surface3,
                            uncheckedTrackColor = colors.line,
                        ),
                    )
                }

                // Configure Menu Button
                Box(
                    modifier = Modifier
                        .height(if (isLandscape) 38.dp else 40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(11.dp))
                        .bouncingClickable { subDialog = PauseSubDialog.CUSTOMIZER }
                        .padding(horizontal = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = stringResource(R.string.pause_customize),
                            color = colors.text,
                            fontFamily = Manrope,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (!isLandscape) {
                Spacer(Modifier.height(4.dp))
                UnifiedBackButton(
                    onClick = onResume,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }

        // Sub-modals
        when (subDialog) {
            PauseSubDialog.SLOTS -> QuickSlotCarouselOverlay(
                rom = rom,
                activeQuickSlot = activeQuickSlot,
                raHardcoreActive = raHardcoreActive,
                onHardcoreBlocked = onHardcoreBlocked,
                onSelectActiveSlot = { slot ->
                    activeQuickSlot = slot
                    GrafxPrefs.setActiveQuickSlot(slot)
                },
                onSaveToSlot = { slot ->
                    activeQuickSlot = slot
                    GrafxPrefs.setActiveQuickSlot(slot)
                    onSaveSlot(slot)
                },
                onLoadFromSlot = { slot ->
                    activeQuickSlot = slot
                    GrafxPrefs.setActiveQuickSlot(slot)
                    onLoadSlot(slot)
                    subDialog = PauseSubDialog.NONE
                    onResume()
                },
                onDismiss = { subDialog = PauseSubDialog.NONE },
            )
            PauseSubDialog.SLOW_MOTION -> SlowMotionSpeedDialog(
                currentSpeed = localSlowMotionSpeed,
                isSlowMotionActive = localSlowMotionActive,
                onSelectSpeed = { speed ->
                    localSlowMotionActive = true
                    localSlowMotionSpeed = speed
                    onSelectSlowMotionSpeed(speed)
                },
                onDisableSlowMotion = {
                    localSlowMotionActive = false
                    localSlowMotionSpeed = 0.5f
                    onDisableSlowMotion()
                },
                onDismiss = { subDialog = PauseSubDialog.NONE },
            )
            PauseSubDialog.VIDEO -> VideoSettingsDialog(
                system = system,
                nativeHandle = nativeHandle,
                isVulkanActive = activeBackendLabel.startsWith("Vulkan", ignoreCase = true) || cfg.graphicsBackend == 1,
                onConfigApplied = onConfigApplied,
                onDismiss = { subDialog = PauseSubDialog.NONE },
            )
            PauseSubDialog.AUDIO_MIXER -> AudioMixerDialog(
                onConfigApplied = onConfigApplied,
                onDismiss = { subDialog = PauseSubDialog.NONE },
            )
            PauseSubDialog.NEC_HARDWARE -> NecHardwareDialog(
                system = system,
                rightStickMode = localRightStickMode,
                necMouseEnabled = localNecMouseEnabled,
                onRightStickModeChanged = { mode ->
                    localRightStickMode = mode
                    onRightStickModeChanged(mode)
                },
                onToggleNecMouse = { enabled ->
                    localNecMouseEnabled = enabled
                    onToggleNecMouse(enabled)
                },
                onConfigApplied = onConfigApplied,
                onDismiss = { subDialog = PauseSubDialog.NONE },
            )
            PauseSubDialog.CHEATS -> CheatsDialog(
                rom = rom,
                onCheatsUpdated = onCheatsUpdated,
                onDismiss = { subDialog = PauseSubDialog.NONE },
            )
            PauseSubDialog.CORE_ENGINE -> CoreEngineDialog(
                system = system,
                nativeHandle = nativeHandle,
                onConfigApplied = onConfigApplied,
                onDismiss = { subDialog = PauseSubDialog.NONE },
            )
            PauseSubDialog.ACHIEVEMENTS -> GameAchievementsDialog(
                gameTitleFallback = rom.displayTitle,
                session = raSession,
                raHardcoreActive = raHardcoreActive,
                richPresenceText = raRichPresence,
                primedIds = raPrimedIds,
                measuredMap = raMeasuredMap,
                onToggleHardcoreMode = onToggleHardcoreMode,
                onOpenLogin = {
                    subDialog = PauseSubDialog.NONE
                    onOpenRaAccount()
                },
                onDismiss = { subDialog = PauseSubDialog.NONE },
            )
            PauseSubDialog.CUSTOMIZER -> PauseCustomizerDialog(
                availableOptions = availableOptions,
                store = store,
                isExtendedEnabled = isExtendedPauseMenuEnabled,
                onDismiss = { subDialog = PauseSubDialog.NONE },
                onApplied = { customizationVersion++ },
            )
            PauseSubDialog.NONE -> {}
        }

        val currentConfirm = confirmingOption
        if (currentConfirm != null) {
            PauseConfirmationModal(
                option = currentConfirm,
                onCancel = { confirmingOption = null },
                onConfirm = {
                    val act = currentConfirm
                    confirmingOption = null
                    if (act == GrafxPauseMenuOption.RESET) onReset() else onExit()
                },
            )
        }

        RequestInitialFocus(resumeFocusRequester)
    }
}

@Composable
private fun optionBadgeFor(
    option: GrafxPauseMenuOption,
    locked: Boolean,
    activeQuickSlot: Int,
    fastForwardActive: Boolean,
    fastForwardMultiplier: Float,
    slowMotionActive: Boolean,
    slowMotionSpeed: Float,
    rewindAvailableFrames: Int,
    keyboardVisible: Boolean,
    supportsMediaSwap: Boolean,
    system: ConsoleSystem,
    resolutionScale: Int,
    activeCoreName: String,
    raSession: RaGameSession?,
    raHardcoreActive: Boolean,
    framesUnitFmt: Int,
): String? {
    if (locked) return "HC"
    return when (option) {
        GrafxPauseMenuOption.SAVE_STATE, GrafxPauseMenuOption.LOAD_STATE -> "#$activeQuickSlot"
        GrafxPauseMenuOption.FAST_FORWARD -> if (fastForwardActive) "${fastForwardMultiplier.toInt()}×" else null
        GrafxPauseMenuOption.SLOW_MOTION -> if (slowMotionActive) {
            val formatted = String.format(Locale.US, "%.2f", slowMotionSpeed).trimEnd('0').trimEnd('.')
            "${formatted}×"
        } else null
        GrafxPauseMenuOption.REWIND -> if (rewindAvailableFrames > 0) stringResource(framesUnitFmt, rewindAvailableFrames) else null
        GrafxPauseMenuOption.KEYBOARD -> if (keyboardVisible) "ON" else null
        GrafxPauseMenuOption.SWAP_MEDIA -> if (supportsMediaSwap) (if (system.isComputer) "FD" else "CD") else null
        GrafxPauseMenuOption.SKINS -> if (GrafxPrefs.overlayStates[system]?.value?.enable3dShell == true) system.label else null
        GrafxPauseMenuOption.VIDEO -> "${resolutionScale}×"
        GrafxPauseMenuOption.CORE -> activeCoreName
        GrafxPauseMenuOption.VIEW_ACHIEVEMENTS -> raSession?.let {
            val unlocked = if (raHardcoreActive) it.hardcoreUnlockedCount else it.unlockedCount
            "$unlocked/${it.totalCount}"
        }
        else -> null
    }
}

@Composable
private fun PauseOptionTile(
    label: String,
    icon: ImageVector,
    badge: String? = null,
    isLandscape: Boolean = false,
    compactHeight: Boolean = false,
    destructive: Boolean = false,
    lockedInHardcore: Boolean = false,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    val colors = watermelon
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)

    val bg = when {
        isFocused -> colors.surface3
        lockedInHardcore -> colors.surface2.copy(alpha = 0.55f)
        destructive -> lerp(colors.surface2, colors.red, if (colors.isDark) 0.16f else 0.12f)
        else -> colors.surface2
    }
    val border = when {
        isFocused -> colors.green
        lockedInHardcore -> Color(0xFFFACC15).copy(alpha = 0.35f)
        destructive -> colors.red.copy(alpha = if (colors.isDark) 0.45f else 0.55f)
        else -> colors.line
    }
    val iconColor = when {
        lockedInHardcore -> colors.text2.copy(alpha = 0.45f)
        destructive -> colors.red
        else -> colors.green
    }
    val textColor = when {
        lockedInHardcore -> colors.text2.copy(alpha = 0.55f)
        destructive -> colors.red
        else -> colors.text
    }
    val tileHeight = when {
        isLandscape && compactHeight -> 60.dp
        isLandscape -> 66.dp
        compactHeight -> 62.dp
        else -> 68.dp
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(tileHeight)
            .clip(shape)
            .background(bg)
            .border(if (isFocused) 1.5.dp else 1.dp, border, shape)
            .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
            .bouncingClickable(interactionSource = interactionSource, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(if (compactHeight) 20.dp else 22.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                color = textColor,
                fontFamily = Manrope,
                fontSize = 11.sp,
                lineHeight = 12.5.sp,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (!badge.isNullOrBlank()) {
            val badgeBg = if (lockedInHardcore) Color(0x33FACC15) else colors.greenDim
            val badgeFg = if (lockedInHardcore) Color(0xFFFACC15) else colors.green
            val badgeBorder = if (lockedInHardcore) Color(0xFFFACC15).copy(alpha = 0.55f) else colors.green.copy(alpha = 0.55f)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(5.dp))
                    .background(badgeBg)
                    .border(1.dp, badgeBorder, RoundedCornerShape(5.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badge,
                    color = badgeFg,
                    fontFamily = Manrope,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun PauseConfirmationModal(
    option: GrafxPauseMenuOption,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = watermelon
    val isReset = option == GrafxPauseMenuOption.RESET
    val title = stringResource(if (isReset) R.string.pause_confirm_reset_title else R.string.pause_confirm_exit_title)
    val message = stringResource(if (isReset) R.string.pause_confirm_reset else R.string.pause_confirm_exit)
    val cta = stringResource(if (isReset) R.string.pause_reset else R.string.pause_exit)
    val confirmFocusRequester = remember { FocusRequester() }

    BackHandler { onCancel() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .focusProperties { canFocus = false }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onCancel() }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.key == Key.Escape || event.key == Key.Back || event.key == Key.ButtonB)
                ) {
                    onCancel()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(28.dp)
                .widthIn(max = 330.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface)
                .border(1.dp, colors.line, RoundedCornerShape(20.dp))
                .focusProperties { canFocus = false }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { }
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 16.dp),
        ) {
            Icon(
                imageVector = if (isReset) Icons.Filled.RestartAlt else Icons.AutoMirrored.Filled.Logout,
                contentDescription = null,
                tint = colors.red,
                modifier = Modifier.size(34.dp),
            )
            Text(
                text = title,
                color = colors.text,
                fontFamily = Manrope,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 10.dp),
            )
            Text(
                text = message,
                color = colors.text3,
                fontFamily = Manrope,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                ConfirmButton(
                    label = stringResource(R.string.cancel),
                    background = colors.surface2,
                    textColor = colors.text,
                    onClick = onCancel,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(9.dp))
                ConfirmButton(
                    label = cta,
                    background = colors.red,
                    textColor = Color.White,
                    onClick = onConfirm,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(confirmFocusRequester),
                )
            }
        }
    }

    RequestInitialFocus(confirmFocusRequester)
}

@Composable
private fun ConfirmButton(
    label: String,
    background: Color,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(background)
            .let { if (isFocused) it.border(2.dp, colors.green, shape) else it }
            .bouncingClickable(interactionSource = interactionSource, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = textColor,
            fontFamily = Manrope,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun NecHardwareDialog(
    system: ConsoleSystem,
    rightStickMode: Int,
    necMouseEnabled: Boolean,
    onRightStickModeChanged: (Int) -> Unit,
    onToggleNecMouse: (Boolean) -> Unit,
    onConfigApplied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = GrafxPrefs.coreConfigState.value
    val biosInfo = remember(system) { BiosRepository.inspectSystem(context, system) }

    val pc88Models = listOf(
        0 to "N88 V2 (8 MHz)",
        1 to "N88 V1H",
        2 to "N88 V1S",
        3 to "N (PC-8001)",
    )
    val pc98Clocks = listOf(10, 20, 25, 33, 66, 100)
    val rightStickModes = listOf(
        Triple(0, R.string.nec_hw_right_stick_off, R.string.right_stick_mode_off_desc),
        Triple(1, R.string.nec_hw_right_stick_dpad, R.string.right_stick_mode_dpad_mirror_desc),
        Triple(2, R.string.nec_hw_right_stick_mouse, R.string.right_stick_mode_nec_mouse_desc),
        Triple(3, R.string.nec_hw_right_stick_turbo, R.string.right_stick_mode_face_buttons_desc),
    )

    var showRightStickChoice by remember { mutableStateOf(false) }
    var showPc88ModelChoice by remember { mutableStateOf(false) }
    var showPc98ClockChoice by remember { mutableStateOf(false) }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.sys_cat_nec_hardware),
        subtitle = system.fullName,
        icon = Icons.Filled.DeveloperBoard,
        maxWidth = 640.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .padding(vertical = 12.dp)
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StormDsSwitchPreferenceCard(
                title = stringResource(R.string.sys_six_button_pad),
                checked = cfg.sixButtonPad,
                icon = Icons.Filled.Gamepad,
                onCheckedChange = { checked ->
                    GrafxPrefs.updateCoreConfig { it.copy(sixButtonPad = checked) }
                    onConfigApplied()
                },
            )

            StormDsSwitchPreferenceCard(
                title = stringResource(R.string.sys_arcade_card),
                checked = cfg.arcadeCardEnabled,
                icon = Icons.Filled.Memory,
                onCheckedChange = { checked ->
                    GrafxPrefs.updateCoreConfig { it.copy(arcadeCardEnabled = checked) }
                    onConfigApplied()
                },
            )

            StormDsSwitchPreferenceCard(
                title = stringResource(R.string.nec_hw_mouse_enable),
                summary = stringResource(R.string.nec_hw_mouse_enable_sub),
                checked = necMouseEnabled,
                icon = Icons.Filled.Mouse,
                onCheckedChange = { checked ->
                    onToggleNecMouse(checked)
                },
            )

            if (system.isComputer || necMouseEnabled) {
                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.set_touch_mouse_crosshair),
                    summary = stringResource(R.string.set_touch_mouse_crosshair_sub),
                    checked = cfg.showTouchMouseCrosshair,
                    icon = Icons.Filled.Mouse,
                    onCheckedChange = { checked ->
                        GrafxPrefs.updateCoreConfig { it.copy(showTouchMouseCrosshair = checked) }
                    },
                )
            }

            val activeStickRes = rightStickModes.firstOrNull { it.first == rightStickMode }?.second
                ?: R.string.nec_hw_right_stick_off
            StormPreferenceCardRow(
                title = stringResource(R.string.nec_hw_right_stick_mode),
                valuePill = stringResource(activeStickRes),
                leadingIcon = Icons.Filled.Gamepad,
                modifier = Modifier.padding(horizontal = 16.dp),
                onClick = { showRightStickChoice = true },
            )

            StormDsPreferenceCategory(title = system.label)

            val activePc88Label = pc88Models.firstOrNull { it.first == cfg.pc88Model }?.second
                ?: pc88Models.first().second
            StormPreferenceCardRow(
                title = stringResource(R.string.sys_pc88_model),
                valuePill = activePc88Label,
                leadingIcon = Icons.Filled.Memory,
                modifier = Modifier.padding(horizontal = 16.dp),
                onClick = { showPc88ModelChoice = true },
            )

            StormPreferenceCardRow(
                title = stringResource(R.string.sys_pc98_cpu_clock),
                valuePill = "${cfg.pc98CpuClockMhz} MHz",
                leadingIcon = Icons.Filled.Speed,
                modifier = Modifier.padding(horizontal = 16.dp),
                onClick = { showPc98ClockChoice = true },
            )

            StormDsPreferenceCategory(title = stringResource(R.string.sys_cat_bios))

            val (biosBadgeRes, biosDescRes, biosColor) = when (biosInfo.status) {
                BiosStatusKind.NOT_REQUIRED -> Triple(R.string.bios_badge_ok, R.string.nec_hw_bios_not_required, colors.green)
                BiosStatusKind.VERIFIED_REAL -> Triple(R.string.bios_badge_ok, R.string.nec_hw_bios_ready, colors.green)
                BiosStatusKind.BUILTIN_COMPATIBLE -> Triple(R.string.bios_badge_optional, R.string.nec_hw_bios_builtin, Color(0xFF38BDF8))
                BiosStatusKind.MISSING_REQUIRED -> Triple(R.string.bios_badge_required, R.string.nec_hw_bios_missing, colors.red)
            }
            val biosSummary = buildString {
                append(stringResource(biosDescRes))
                if (biosInfo.foundFiles.isNotEmpty()) {
                    append(" • ")
                    append(biosInfo.foundFiles.joinToString(", "))
                } else if (biosInfo.expectedFiles.isNotEmpty()) {
                    append(" • ")
                    append(biosInfo.expectedFiles.joinToString(", "))
                }
            }
            StormDsPreferenceCard(
                title = stringResource(R.string.nec_hw_bios_status),
                summary = biosSummary,
                icon = Icons.Filled.DeveloperBoard,
                iconTint = biosColor,
                trailing = {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(biosColor.copy(alpha = 0.16f))
                            .border(1.dp, biosColor.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = stringResource(biosBadgeRes),
                            color = biosColor,
                            fontFamily = Manrope,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                },
            )
        }
    }

    if (showRightStickChoice) {
        val selIdx = rightStickModes.indexOfFirst { it.first == rightStickMode }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.nec_hw_right_stick_mode),
            icon = Icons.Filled.Gamepad,
            options = rightStickModes.map { (_, resId, descRes) ->
                StormChoiceOption(title = stringResource(resId), subtitle = stringResource(descRes))
            },
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = rightStickModes.getOrElse(idx) { rightStickModes.first() }.first
                onRightStickModeChanged(chosen)
            },
            onDismiss = { showRightStickChoice = false },
        )
    }

    if (showPc88ModelChoice) {
        val selIdx = pc88Models.indexOfFirst { it.first == cfg.pc88Model }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_pc88_model),
            icon = Icons.Filled.Memory,
            options = pc88Models.map { (_, label) -> StormChoiceOption(title = label) },
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = pc88Models.getOrElse(idx) { pc88Models.first() }.first
                GrafxPrefs.updateCoreConfig { it.copy(pc88Model = chosen) }
                onConfigApplied()
            },
            onDismiss = { showPc88ModelChoice = false },
        )
    }

    if (showPc98ClockChoice) {
        val selIdx = pc98Clocks.indexOf(cfg.pc98CpuClockMhz).let { if (it >= 0) it else 2 }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_pc98_cpu_clock),
            icon = Icons.Filled.Speed,
            options = pc98Clocks.map { mhz -> StormChoiceOption(title = "$mhz MHz") },
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = pc98Clocks.getOrElse(idx) { 25 }
                GrafxPrefs.updateCoreConfig { it.copy(pc98CpuClockMhz = chosen) }
                onConfigApplied()
            },
            onDismiss = { showPc98ClockChoice = false },
        )
    }
}

@Composable
private fun VideoSettingsDialog(
    system: ConsoleSystem,
    nativeHandle: Long,
    isVulkanActive: Boolean,
    onConfigApplied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = GrafxPrefs.coreConfigState.value
    val overlayProf = GrafxPrefs.getOverlayProfile(system)
    val activeFilter = overlayProf.shaderOverlay
    val displayRefreshHz = remember { readDisplayRefreshHz(context) }
    val interlock = computeVideoInterlockState(
        cfg = cfg,
        activeSlangpPath = overlayProf.retroArchShaderPath,
        effectiveFilter = activeFilter,
        isVulkan = isVulkanActive,
        displayRefreshHz = displayRefreshHz,
        fsrQualityMode = cfg.fsrQualityMode,
        fsrSharpness = cfg.fsrSharpness,
    )
    val clearSlangp: () -> Unit = {
        GrafxPrefs.updateOverlayProfile(system) { it.copy(retroArchShaderPath = "") }
        if (nativeHandle != 0L) {
            runCatching { NativeCore.nativeSetRetroArchShader("") }
        }
        onConfigApplied()
    }
    val compilerStats = remember(nativeHandle, cfg.enableStormCompiler, cfg.stormCompilerMode) {
        if (nativeHandle != 0L) {
            runCatching { NativeCore.nativeGetCompilerStats(nativeHandle) }.getOrDefault("")
        } else {
            ""
        }
    }
    val upscaleModes = listOf(
        Triple(NativeCore.UPSCALE_NONE, R.string.upscaler_nearest, R.string.upscaler_nearest_desc),
        Triple(NativeCore.UPSCALE_EPX_2X, R.string.upscaler_scale2x, R.string.upscaler_scale2x_desc),
        Triple(NativeCore.UPSCALE_SCALE3X, R.string.upscaler_scale3x, R.string.upscaler_scale3x_desc),
        Triple(NativeCore.UPSCALE_XBRZ_2X, R.string.upscaler_xbrz_2x, R.string.upscaler_xbrz_2x_desc),
        Triple(NativeCore.UPSCALE_XBRZ_3X, R.string.upscaler_xbrz_3x, R.string.upscaler_xbrz_3x_desc),
        Triple(NativeCore.UPSCALE_XBRZ_4X, R.string.upscaler_xbrz_4x, R.string.upscaler_xbrz_4x_desc),
        Triple(NativeCore.UPSCALE_FSR1_EASU, R.string.upscaler_fsr1, R.string.upscaler_fsr1_desc),
        Triple(NativeCore.UPSCALE_FSR3_SHARP, R.string.upscaler_fsr3, R.string.upscaler_fsr3_desc),
    )
    val filterModes = listOf(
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
    val colorModes = listOf(
        Triple(NativeCore.CC_NONE, R.string.vid_cc_none, R.string.vid_cc_none_desc),
        Triple(NativeCore.CC_NATIVE_CRT, R.string.vid_cc_native_crt, R.string.vid_cc_native_crt_desc),
        Triple(NativeCore.CC_TURBO_EXPRESS_LCD, R.string.vid_cc_te_lcd, R.string.vid_cc_te_lcd_desc),
        Triple(NativeCore.CC_PC98_AMBER, R.string.vid_cc_pc98_amber, R.string.vid_cc_pc98_amber_desc),
        Triple(NativeCore.CC_PC98_GREEN, R.string.vid_cc_pc98_green, R.string.vid_cc_pc98_green_desc),
    )
    val fsrQualities = listOf(
        Triple(0, R.string.vid_fsr_q_native, R.string.vid_fsr_q_native_desc),
        Triple(1, R.string.vid_fsr_q_super, R.string.vid_fsr_q_super_desc),
        Triple(2, R.string.vid_fsr_q_quality, R.string.vid_fsr_q_quality_desc),
        Triple(3, R.string.vid_fsr_q_balanced, R.string.vid_fsr_q_balanced_desc),
        Triple(4, R.string.vid_fsr_q_performance, R.string.vid_fsr_q_performance_desc),
        Triple(5, R.string.vid_fsr_q_ultra_perf, R.string.vid_fsr_q_ultra_perf_desc),
    )
    var showFsrQualityChoice by remember { mutableStateOf(false) }
    var showColorModeChoice by remember { mutableStateOf(false) }
    var showDepth3dModeChoice by remember { mutableStateOf(false) }
    var showDepth3dStrengthChoice by remember { mutableStateOf(false) }
    var showShaderChainEditor by remember { mutableStateOf(false) }
    var showShaderGallery by remember { mutableStateOf(false) }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.set_video_title),
        icon = Icons.Filled.Tv,
        maxWidth = 640.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CompilerStatsPill(
                enabled = cfg.enableStormCompiler,
                mode = cfg.stormCompilerMode,
                stats = compilerStats,
            )

            VideoInterlockCompactLine(
                state = interlock,
                onClick = {},
            )

            VideoInterlockBanner(
                state = interlock,
                compact = true,
                onClearSlangp = clearSlangp,
                onSwitchToBalanced = {
                    applyBalancedProfile()
                    onConfigApplied()
                },
            )

            val activeShaderLabel = overlayProf.retroArchShaderPath
                .takeIf { it.isNotBlank() }
                ?.let { File(it).nameWithoutExtension }
                ?: stringResource(R.string.off_label)
            Text(stringResource(R.string.vid_shaders), color = colors.text, fontFamily = Manrope, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            StormPreferenceCardRow(
                title = stringResource(R.string.video_shader_catalog_title),
                summary = stringResource(R.string.video_shader_catalog_summary),
                valuePill = activeShaderLabel,
                leadingIcon = Icons.Filled.AutoAwesome,
                onClick = { showShaderGallery = true },
            )

            StormPreferenceCardRow(
                title = stringResource(R.string.shader_chain_editor_title),
                summary = stringResource(R.string.shader_chain_editor_sub),
                valuePill = activeShaderLabel,
                leadingIcon = Icons.Filled.Tune,
                onClick = { showShaderChainEditor = true },
            )

            Text(stringResource(R.string.vid_scale), color = colors.text, fontFamily = Manrope, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(1, 2, 3, 4, 6, 8, 12, 16).chunked(4).forEach { rowScales ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        rowScales.forEach { sc ->
                            val sel = cfg.resolutionScale == sc
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (sel) colors.green else colors.surface2)
                                    .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                                    .clickable {
                                        GrafxPrefs.updateCoreConfig {
                                            val nextMode = if (sc > 1 && it.upscaleMode == NativeCore.UPSCALE_NONE) NativeCore.UPSCALE_XBRZ_2X else it.upscaleMode
                                            it.copy(resolutionScale = sc, upscaleMode = nextMode)
                                        }
                                        onConfigApplied()
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("${sc}x", color = if (sel) Color(0xFF05060A) else colors.text, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Text(stringResource(R.string.vid_upscaler), color = colors.text, fontFamily = Manrope, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            upscaleModes.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { (id, titleRes, _) ->
                        val sel = cfg.upscaleMode == id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (sel) colors.greenDim else colors.surface2)
                                .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                                .clickable {
                                    GrafxPrefs.updateCoreConfig {
                                        val nextScale = if (id != NativeCore.UPSCALE_NONE && it.resolutionScale < 2) 2 else it.resolutionScale
                                        it.copy(upscaleMode = id, resolutionScale = nextScale)
                                    }
                                    onConfigApplied()
                                }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(titleRes), color = if (sel) colors.green else colors.text, fontFamily = Manrope, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
            val activeUpscalerDesc = upscaleModes.firstOrNull { it.first == cfg.upscaleMode }?.third
            if (activeUpscalerDesc != null) {
                Text(
                    text = stringResource(activeUpscalerDesc),
                    color = colors.text2,
                    fontFamily = Manrope,
                    fontSize = 10.5.sp,
                )
            }

            val activeColorRes = colorModes.firstOrNull { it.first == cfg.colorCorrectionMode }?.second ?: R.string.vid_cc_native_crt
            StormPreferenceCardRow(
                title = stringResource(R.string.vid_color_correction),
                valuePill = stringResource(activeColorRes),
                leadingIcon = Icons.Filled.Palette,
                onClick = { showColorModeChoice = true },
            )

            var lcdGhostSlider by remember(cfg.lcdGhosting) {
                mutableFloatStateOf(cfg.lcdGhosting.toFloat())
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.pause_lcd_ghosting), color = colors.text, fontFamily = Manrope, fontSize = 12.sp)
                Text("${lcdGhostSlider.roundToInt().coerceIn(0, 100)}%", color = colors.green, fontFamily = Manrope, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = lcdGhostSlider,
                onValueChange = { v -> lcdGhostSlider = v },
                onValueChangeFinished = {
                    val clamped = lcdGhostSlider.roundToInt().coerceIn(0, 100)
                    lcdGhostSlider = clamped.toFloat()
                    GrafxPrefs.updateCoreConfig { it.copy(lcdGhosting = clamped) }
                    onConfigApplied()
                },
                valueRange = 0f..100f,
                colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
            )

            Text(stringResource(R.string.vid_builtin_filter), color = colors.text, fontFamily = Manrope, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            if (interlock.builtinFiltersLocked) {
                InterlockInlineHint(
                    message = stringResource(R.string.video_interlock_locked_by_slangp),
                    actionLabel = stringResource(R.string.video_interlock_clear_slangp),
                    isWarning = true,
                    onAction = clearSlangp,
                )
            }
            filterModes.forEach { (id, titleRes, descRes) ->
                val sel = activeFilter == id
                val rowEnabled = !interlock.builtinFiltersLocked
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (rowEnabled) 1f else 0.48f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (sel) colors.greenDim else colors.surface2)
                        .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                        .clickable(enabled = rowEnabled) {
                            GrafxPrefs.updateOverlayProfile(system) { it.copy(shaderOverlay = id, retroArchShaderPath = "") }
                            GrafxPrefs.updateCoreConfig { it.copy(videoFilter = id) }
                            if (nativeHandle != 0L) {
                                runCatching { NativeCore.nativeSetRetroArchShader("") }
                            }
                            onConfigApplied()
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(titleRes),
                        color = if (sel) colors.green else colors.text,
                        fontFamily = Manrope,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(descRes),
                        color = colors.text2,
                        fontFamily = Manrope,
                        fontSize = 10.5.sp,
                    )
                }
            }

            if (interlock.hasActiveSlangp) {
                InterlockInlineHint(
                    message = stringResource(R.string.video_interlock_locked_by_slangp),
                    actionLabel = stringResource(R.string.video_interlock_clear_slangp),
                    isWarning = true,
                    onAction = clearSlangp,
                )
            } else if (!interlock.isFsrFilter) {
                InterlockInlineHint(message = stringResource(R.string.fsr_interlock_requires_fsr))
            }
            val activeFsrPill = stringResource(
                fsrQualities.getOrElse(cfg.fsrQualityMode.coerceIn(0, 5)) { fsrQualities.first() }.second,
            )
            StormPreferenceCardRow(
                title = stringResource(R.string.vid_fsr_quality),
                valuePill = activeFsrPill,
                leadingIcon = Icons.Filled.Tune,
                enabled = !interlock.fsrParamsLocked,
                onClick = { showFsrQualityChoice = true },
            )

            var fsrSharpnessSlider by remember(cfg.fsrSharpness) {
                mutableFloatStateOf(cfg.fsrSharpness.toFloat())
            }
            Column(modifier = Modifier.fillMaxWidth().alpha(if (interlock.fsrParamsLocked) 0.48f else 1f)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.vid_fsr_sharpness), color = colors.text, fontFamily = Manrope, fontSize = 12.sp)
                    Text("${fsrSharpnessSlider.roundToInt().coerceIn(0, 100)}%", color = colors.green, fontFamily = Manrope, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = fsrSharpnessSlider,
                    onValueChange = { v -> fsrSharpnessSlider = v },
                    onValueChangeFinished = {
                        val clamped = fsrSharpnessSlider.roundToInt().coerceIn(0, 100)
                        fsrSharpnessSlider = clamped.toFloat()
                        GrafxPrefs.updateCoreConfig { it.copy(fsrSharpness = clamped) }
                        onConfigApplied()
                    },
                    enabled = !interlock.fsrParamsLocked,
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
                )
            }

            val frameGenEnabled = !interlock.frameGenLocked
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (frameGenEnabled) 1f else 0.48f)
                    .clickable(enabled = frameGenEnabled) {
                        GrafxPrefs.updateCoreConfig { it.copy(frameGenerationEnabled = !cfg.frameGenerationEnabled) }
                        onConfigApplied()
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(stringResource(R.string.vid_frame_gen_title), color = colors.text, fontFamily = Manrope, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = stringResource(
                            if (interlock.frameGenLocked) R.string.video_interlock_frame_gen_locked_max_perf
                            else R.string.vid_frame_gen_sub,
                        ),
                        color = if (interlock.frameGenLocked) Color(0xFFF59E0B) else colors.text2,
                        fontFamily = Manrope,
                        fontSize = 10.5.sp,
                    )
                }
                StormDsSwitch(
                    checked = cfg.frameGenerationEnabled && frameGenEnabled,
                    enabled = frameGenEnabled,
                    onCheckedChange = { c ->
                        GrafxPrefs.updateCoreConfig { it.copy(frameGenerationEnabled = c) }
                        onConfigApplied()
                    },
                )
            }
            if (interlock.showVulkanLowHzWarning) {
                InterlockInlineHint(
                    message = stringResource(R.string.video_interlock_frame_gen_vulkan_hz_warn),
                    isWarning = true,
                )
            }

            val depthModeResList = listOf(
                R.string.vid_depth3d_mode_off,
                R.string.vid_depth3d_mode_gyro,
                R.string.vid_depth3d_mode_anaglyph,
                R.string.vid_depth3d_mode_sbs,
            )
            Text(stringResource(R.string.vid_depth3d_section), color = colors.text2, fontFamily = Manrope, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            StormPreferenceCardRow(
                title = stringResource(R.string.vid_depth3d_mode_title),
                summary = stringResource(depthModeResList[cfg.depth3dMode.coerceIn(0, 3)]),
                leadingIcon = Icons.Filled.Tune,
                onClick = { showDepth3dModeChoice = true },
            )
            if (cfg.depth3dMode != 0) {
                StormPreferenceCardRow(
                    title = stringResource(R.string.vid_depth3d_strength_title),
                    valuePill = "${cfg.depth3dStrength}%",
                    leadingIcon = Icons.Filled.Tune,
                    onClick = { showDepth3dStrengthChoice = true },
                )
            }
        }
    }

    if (showColorModeChoice) {
        val selIdx = colorModes.indexOfFirst { it.first == cfg.colorCorrectionMode }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_color_correction),
            icon = Icons.Filled.Palette,
            options = colorModes.map { (_, resId, descRes) ->
                StormChoiceOption(title = stringResource(resId), subtitle = stringResource(descRes))
            },
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = colorModes.getOrElse(idx) { colorModes.first() }.first
                GrafxPrefs.updateCoreConfig { it.copy(colorCorrectionMode = chosen) }
                onConfigApplied()
            },
            onDismiss = { showColorModeChoice = false },
        )
    }

    if (showFsrQualityChoice) {
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_fsr_quality),
            icon = Icons.Filled.GridView,
            options = fsrQualities.map { (_, resId, descRes) ->
                StormChoiceOption(title = stringResource(resId), subtitle = stringResource(descRes))
            },
            selectedIndex = cfg.fsrQualityMode.coerceIn(0, 5),
            onSelect = { idx ->
                GrafxPrefs.updateCoreConfig { it.copy(fsrQualityMode = idx) }
                onConfigApplied()
            },
            onDismiss = { showFsrQualityChoice = false },
        )
    }

    if (showDepth3dModeChoice) {
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_depth3d_mode_title),
            icon = Icons.Filled.GridView,
            options = listOf(
                StormChoiceOption(title = stringResource(R.string.vid_depth3d_mode_off), subtitle = stringResource(R.string.vid_depth3d_mode_off_desc)),
                StormChoiceOption(title = stringResource(R.string.vid_depth3d_mode_gyro), subtitle = stringResource(R.string.vid_depth3d_mode_gyro_desc)),
                StormChoiceOption(title = stringResource(R.string.vid_depth3d_mode_anaglyph), subtitle = stringResource(R.string.vid_depth3d_mode_anaglyph_desc)),
                StormChoiceOption(title = stringResource(R.string.vid_depth3d_mode_sbs), subtitle = stringResource(R.string.vid_depth3d_mode_sbs_desc)),
            ),
            selectedIndex = cfg.depth3dMode.coerceIn(0, 3),
            onSelect = { idx ->
                GrafxPrefs.updateCoreConfig { it.copy(depth3dMode = idx) }
                onConfigApplied()
            },
            onDismiss = { showDepth3dModeChoice = false },
        )
    }

    if (showDepth3dStrengthChoice) {
        val strengths = listOf(25, 50, 75, 100)
        val selIdx = strengths.indexOf(cfg.depth3dStrength).let { if (it >= 0) it else 1 }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_depth3d_strength_title),
            icon = Icons.Filled.GridView,
            options = strengths.map { pct -> StormChoiceOption(title = "$pct%") },
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = strengths.getOrElse(idx) { 50 }
                GrafxPrefs.updateCoreConfig { it.copy(depth3dStrength = chosen) }
                onConfigApplied()
            },
            onDismiss = { showDepth3dStrengthChoice = false },
        )
    }

    if (showShaderGallery) {
        StormShaderGalleryDialog(
            activeShaderPath = overlayProf.retroArchShaderPath,
            onApply = { chosen ->
                GrafxPrefs.updateOverlayProfile(system) { it.copy(retroArchShaderPath = chosen.path) }
                if (nativeHandle != 0L) {
                    runCatching { NativeCore.nativeSetRetroArchShader(chosen.path.ifBlank { null }) }
                }
                onConfigApplied()
                showShaderGallery = false
            },
            onDismiss = { showShaderGallery = false },
        )
    }

    if (showShaderChainEditor) {
        ShaderChainEditorDialog(
            initialPresetPath = overlayProf.retroArchShaderPath,
            onPresetApplied = { path ->
                GrafxPrefs.updateOverlayProfile(system) { it.copy(retroArchShaderPath = path) }
                if (nativeHandle != 0L) {
                    runCatching { NativeCore.nativeSetRetroArchShader(path.ifBlank { null }) }
                }
                onConfigApplied()
            },
            onDismiss = { showShaderChainEditor = false },
        )
    }
}

@Composable
private fun AudioMixerDialog(
    onConfigApplied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val cfg = GrafxPrefs.coreConfigState.value
    val chNameResIds = listOf(
        R.string.audio_ch_psg1,
        R.string.audio_ch_psg2,
        R.string.audio_ch_psg3,
        R.string.audio_ch_psg4,
        R.string.audio_ch_psg5,
        R.string.audio_ch_psg6,
    )

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.set_audio_title),
        icon = Icons.Filled.GraphicEq,
        maxWidth = 640.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .heightIn(max = 490.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.aud_mute), color = colors.text, fontFamily = Manrope, fontSize = 13.sp, modifier = Modifier.weight(1f))
                StormDsSwitch(
                    checked = cfg.audioMuted,
                    onCheckedChange = { m ->
                        GrafxPrefs.updateCoreConfig { it.copy(audioMuted = m) }
                        NativeCore.nativeAudioPause(m)
                    },
                )
            }

            var masterVolSlider by remember(cfg.masterVolume) {
                mutableFloatStateOf(cfg.masterVolume)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.aud_master), color = colors.text, fontFamily = Manrope, fontSize = 12.5.sp)
                Text("${(masterVolSlider * 100).roundToInt()}%", color = colors.green, fontFamily = Manrope, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = masterVolSlider,
                onValueChange = { v -> masterVolSlider = v },
                onValueChangeFinished = {
                    GrafxPrefs.updateCoreConfig { it.copy(masterVolume = masterVolSlider) }
                    onConfigApplied()
                },
                valueRange = 0f..1.5f,
                colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
            )

            chNameResIds.forEachIndexed { idx, nameRes ->
                val vol = cfg.channelVolumes.getOrElse(idx) { 1f }
                var chVolSlider by remember(vol) { mutableFloatStateOf(vol) }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(nameRes), color = colors.text2, fontFamily = Manrope, fontSize = 12.sp)
                    Text("${(chVolSlider * 100).roundToInt()}%", color = colors.green, fontFamily = Manrope, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = chVolSlider,
                    onValueChange = { v -> chVolSlider = v },
                    onValueChangeFinished = {
                        val next = GrafxPrefs.coreConfigState.value.channelVolumes.toMutableList()
                        while (next.size < 6) next.add(1f)
                        next[idx] = chVolSlider
                        GrafxPrefs.updateCoreConfig { it.copy(channelVolumes = next) }
                        onConfigApplied()
                    },
                    valueRange = 0f..1.5f,
                    colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
                )
            }
        }
    }
}

@Composable
private fun CheatsDialog(
    rom: RomEntry,
    onCheatsUpdated: (List<CheatItem>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val key = remember(rom) { RomRepository.getRomStorageKey(rom) }
    var cheats by remember { mutableStateOf(GrafxPrefs.getCheatsForRom(key)) }
    var newName by remember { mutableStateOf("") }
    var newCode by remember { mutableStateOf("") }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.pause_cheats),
        icon = Icons.Filled.Code,
        maxWidth = 640.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .heightIn(max = 490.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val tfColors = TextFieldDefaults.outlinedTextFieldColors(
                textColor = colors.text,
                focusedBorderColor = colors.green,
                unfocusedBorderColor = colors.line,
                focusedLabelColor = colors.green,
                unfocusedLabelColor = colors.text2,
            )
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text(stringResource(R.string.cheat_name_hint), fontFamily = Manrope) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = tfColors,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = newCode,
                onValueChange = { newCode = it },
                label = { Text(stringResource(R.string.cheat_code_hint), fontFamily = Manrope) },
                shape = RoundedCornerShape(12.dp),
                colors = tfColors,
                modifier = Modifier.fillMaxWidth(),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.green)
                    .clickable {
                        if (newCode.isNotBlank()) {
                            val next = cheats + CheatItem(
                                id = UUID.randomUUID().toString(),
                                name = newName.ifBlank { context.getString(R.string.cheat_default_name_fmt, cheats.size + 1) },
                                code = newCode.trim(),
                                enabled = true,
                            )
                            cheats = next
                            GrafxPrefs.saveCheatsForRom(key, next)
                            onCheatsUpdated(next)
                            newName = ""
                            newCode = ""
                        }
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Color(0xFF05060A), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_add), color = Color(0xFF05060A), fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
            }
            cheats.forEach { item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface2)
                        .padding(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, color = colors.text, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(item.code, color = colors.text2, fontFamily = Manrope, fontSize = 10.5.sp)
                    }
                    StormDsSwitch(
                        checked = item.enabled,
                        onCheckedChange = { c ->
                            val next = cheats.map { if (it.id == item.id) it.copy(enabled = c) else it }
                            cheats = next
                            GrafxPrefs.saveCheatsForRom(key, next)
                            onCheatsUpdated(next)
                        },
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = null,
                        tint = colors.red,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable {
                                val next = cheats.filterNot { it.id == item.id }
                                cheats = next
                                GrafxPrefs.saveCheatsForRom(key, next)
                                onCheatsUpdated(next)
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun CompilerStatsPill(
    enabled: Boolean,
    mode: Int,
    stats: String,
) {
    val colors = watermelon
    val modeLabel = when {
        !enabled -> stringResource(R.string.compiler_mode_off)
        mode == NativeCore.COMPILER_AUTO -> stringResource(R.string.compiler_profile_auto)
        mode == NativeCore.COMPILER_COMPATIBILITY -> stringResource(R.string.compiler_profile_compatibility)
        mode == NativeCore.COMPILER_BALANCED -> stringResource(R.string.compiler_profile_balanced)
        mode == NativeCore.COMPILER_PERFORMANCE -> stringResource(R.string.compiler_profile_performance)
        else -> stringResource(R.string.compiler_profile_ultra)
    }
    val detailText = stats.trim().ifBlank { modeLabel }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) colors.greenDim else colors.surface2)
            .border(1.dp, if (enabled) colors.green.copy(alpha = 0.55f) else colors.line, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Icon(Icons.Filled.Memory, contentDescription = null, tint = if (enabled) colors.green else colors.text2, modifier = Modifier.size(14.dp))
        Text(
            text = "${stringResource(R.string.compiler_title)}: $detailText",
            color = if (enabled) colors.green else colors.text2,
            fontFamily = Manrope,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CoreEngineDialog(
    system: ConsoleSystem,
    nativeHandle: Long,
    onConfigApplied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val cfg = GrafxPrefs.coreConfigState.value
    val compilerStats = remember(nativeHandle, cfg.enableStormCompiler, cfg.stormCompilerMode) {
        if (nativeHandle != 0L) {
            runCatching { NativeCore.nativeGetCompilerStats(nativeHandle) }.getOrDefault("")
        } else {
            ""
        }
    }
    val compilerModes = listOf(
        Triple(NativeCore.COMPILER_AUTO, R.string.compiler_profile_auto, R.string.compiler_profile_auto_desc),
        Triple(NativeCore.COMPILER_COMPATIBILITY, R.string.compiler_profile_compatibility, R.string.compiler_profile_compatibility_desc),
        Triple(NativeCore.COMPILER_BALANCED, R.string.compiler_profile_balanced, R.string.compiler_profile_balanced_desc),
        Triple(NativeCore.COMPILER_PERFORMANCE, R.string.compiler_profile_performance, R.string.compiler_profile_performance_desc),
        Triple(NativeCore.COMPILER_ULTRA, R.string.compiler_profile_ultra, R.string.compiler_profile_ultra_desc),
    )

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = "${stringResource(R.string.pause_core)} (${system.label})",
        icon = Icons.Filled.Memory,
        maxWidth = 640.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green, RoundedCornerShape(10.dp))
                    .padding(12.dp),
            ) {
                Text(stringResource(R.string.storm_core_desc), color = colors.green, fontFamily = Manrope, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                    .clickable {
                        GrafxPrefs.updateCoreConfig { it.copy(enableStormCompiler = !cfg.enableStormCompiler) }
                        onConfigApplied()
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(stringResource(R.string.compiler_toggle_title), color = colors.text, fontFamily = Manrope, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.compiler_toggle_sub), color = colors.text2, fontFamily = Manrope, fontSize = 10.5.sp)
                }
                StormDsSwitch(
                    checked = cfg.enableStormCompiler,
                    onCheckedChange = { enabled ->
                        GrafxPrefs.updateCoreConfig { it.copy(enableStormCompiler = enabled) }
                        onConfigApplied()
                    },
                )
            }

            if (cfg.enableStormCompiler) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    compilerModes.forEach { (modeId, titleRes, descRes) ->
                        val sel = cfg.stormCompilerMode == modeId
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (sel) colors.greenDim else colors.surface2)
                                .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                                .clickable {
                                    GrafxPrefs.updateCoreConfig {
                                        it.copy(
                                            stormCompilerMode = modeId,
                                            stormCompilerProfile = NativeCore.stormCompilerProfileFromMode(modeId),
                                        )
                                    }
                                    onConfigApplied()
                                }
                                .padding(vertical = 8.dp, horizontal = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(titleRes),
                                color = if (sel) colors.green else colors.text,
                                fontFamily = Manrope,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(descRes),
                                color = colors.text2,
                                fontFamily = Manrope,
                                fontSize = 10.sp,
                            )
                        }
                    }
                }
            }

            CompilerStatsPill(
                enabled = cfg.enableStormCompiler,
                mode = cfg.stormCompilerMode,
                stats = compilerStats,
            )
        }
    }
}
