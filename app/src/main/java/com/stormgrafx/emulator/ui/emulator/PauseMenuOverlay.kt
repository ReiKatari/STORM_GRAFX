package com.stormgrafx.emulator.ui.emulator

import android.content.Context
import android.content.SharedPreferences
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wifi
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RaGameSession
import com.stormgrafx.emulator.model.CheatItem
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.ui.common.StormDsDialogScaffold
import com.stormgrafx.emulator.ui.common.StormHintTrigger
import com.stormgrafx.emulator.ui.common.UnifiedBackButton
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.common.stormTopSystemBarPadding
import com.stormgrafx.emulator.ui.ra.GameAchievementsDialog
import com.stormgrafx.emulator.ui.ra.RaMeasuredProgress
import com.stormgrafx.emulator.ui.theme.Manrope
import com.stormgrafx.emulator.ui.theme.rememberStormBlockFocusCycle
import com.stormgrafx.emulator.ui.theme.stormBlockFocusCycle
import com.stormgrafx.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    val activeQuickSlot = GrafxPrefs.activeQuickSlotState.intValue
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
            if (key == null || key.startsWith("pause_menu_") || key.startsWith("firmware_pause_menu_")) {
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

    val supportsMediaSwap = system.isComputer || system == ConsoleSystem.TGCD || system == ConsoleSystem.PC_ENGINE_CD || system == ConsoleSystem.PCFX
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
            add(GrafxPauseMenuOption.VIEW_ACHIEVEMENTS)
            add(GrafxPauseMenuOption.SETTINGS)
            add(GrafxPauseMenuOption.RESET)
            add(GrafxPauseMenuOption.EXIT)
        }
    }

    val displayedOptions = remember(availableOptions, isExtendedPauseMenuEnabled, customizationVersion) {
        store.getVisibleOrderedOptions(availableOptions, isExtendedPauseMenuEnabled)
    }

    val isLandscapePauseSplit = isLandscape
    val excludeSpeedTiles = isLandscapePauseSplit
    val leftPaneWeight = 0.42f
    val gridOptions = remember(displayedOptions, excludeSpeedTiles) {
        if (excludeSpeedTiles) {
            displayedOptions.filterNot {
                it == GrafxPauseMenuOption.FAST_FORWARD || it == GrafxPauseMenuOption.REWIND
            }
        } else {
            displayedOptions
        }
    }
    val pauseFocusCycle = rememberStormBlockFocusCycle(if (isLandscapePauseSplit) 2 else 1)

    val gridColumns = if (isLandscapePauseSplit) {
        if (gridOptions.size <= 12) 3 else 4
    } else {
        3
    }
    val panelMaxWidth = 460.dp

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
            }
            .stormBlockFocusCycle(pauseFocusCycle),
        contentAlignment = if (isLandscapePauseSplit) Alignment.Center else Alignment.BottomCenter,
    ) {
        if (isLandscapePauseSplit) {
            // E293: Fullscreen 2-block landscape Pause Menu (PauseLandscapeTwoColumn)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .stormTopSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .focusProperties { canFocus = false }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { /* consume clicks inside panel */ },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(leftPaneWeight)
                        .fillMaxHeight()
                        .focusRequester(pauseFocusCycle.blocks[0])
                        .focusGroup()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PauseMenuTopInfoBar(
                        rom = rom,
                        system = system,
                        boxArtPath = boxArtPath,
                        activeBackendLabel = activeBackendLabel,
                        isLandscape = true,
                        horizontalEdge = 0.dp,
                        currentTimeStr = currentTimeStr,
                        batteryLevel = batteryLevel,
                        formattedSession = formattedSession,
                        raSession = raSession,
                        raHardcoreActive = raHardcoreActive,
                        raRichPresence = raRichPresence,
                        onToggleHardcoreMode = onToggleHardcoreMode,
                        onResume = onResume,
                    )
                    PauseLandscapeSpeedAndPerfControls(
                        cfg = cfg,
                        fastForwardActive = fastForwardActive,
                        raHardcoreActive = raHardcoreActive,
                        onToggleFastForward = onToggleFastForward,
                        onRewindStep = onRewindStep,
                        onOpenMultiplayer = { subDialog = PauseSubDialog.MULTIPLAYER },
                        onConfigApplied = onConfigApplied,
                    )
                    PauseMenuBottomControlsBar(
                        isLandscape = true,
                        horizontalEdge = 0.dp,
                        activeQuickSlot = activeQuickSlot,
                        isExtendedPauseMenuEnabled = isExtendedPauseMenuEnabled,
                        onResume = onResume,
                        onOpenSlots = { subDialog = PauseSubDialog.SLOTS },
                        onOpenCustomizer = { subDialog = PauseSubDialog.CUSTOMIZER },
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f - leftPaneWeight)
                        .fillMaxHeight()
                        .focusRequester(pauseFocusCycle.blocks[1])
                        .focusGroup(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.pause_landscape_actions_header),
                            color = colors.text2,
                            fontFamily = Manrope,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        StormHintTrigger(
                            title = stringResource(R.string.pause_landscape_actions_header),
                            message = stringResource(if (raHardcoreActive) R.string.ra_hardcore_sub else R.string.save_sram_info_sub),
                        )
                    }
                    val compactHeight = gridOptions.size > 12
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(gridColumns),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        items(gridOptions, key = { it.name }) { option ->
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
                                tileKey = option.key,
                                label = stringResource(option.textResource),
                                icon = pauseOptionIcon(option),
                                badge = badge,
                                isLandscape = true,
                                compactHeight = compactHeight,
                                destructive = isDestructive(option),
                                lockedInHardcore = locked,
                                focusRequester = if (option == gridOptions.firstOrNull()) resumeFocusRequester else null,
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
                    UnifiedBackButton(
                        onClick = onResume,
                        modifier = Modifier.align(Alignment.End),
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = panelMaxWidth)
                    .fillMaxWidth()
                    .stormHorizontalSafePadding()
                    .navigationBarsPadding()
                    .padding(top = 8.dp, bottom = 8.dp)
                    .focusProperties { canFocus = false }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { /* consume clicks inside panel */ },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val horizontalEdge = 12.dp

                PauseMenuTopInfoBar(
                    rom = rom,
                    system = system,
                    boxArtPath = boxArtPath,
                    activeBackendLabel = activeBackendLabel,
                    isLandscape = false,
                    horizontalEdge = horizontalEdge,
                    currentTimeStr = currentTimeStr,
                    batteryLevel = batteryLevel,
                    formattedSession = formattedSession,
                    raSession = raSession,
                    raHardcoreActive = raHardcoreActive,
                    raRichPresence = raRichPresence,
                    onToggleHardcoreMode = onToggleHardcoreMode,
                    onResume = onResume,
                )

                PauseMenuPortraitQuickSlotBar(
                    horizontalEdge = horizontalEdge,
                    activeQuickSlot = activeQuickSlot,
                    raHardcoreActive = raHardcoreActive,
                    onOpenSlots = { subDialog = PauseSubDialog.SLOTS },
                    onQuickSave = onQuickSave,
                    onQuickLoad = onQuickLoad,
                    onHardcoreBlocked = onHardcoreBlocked,
                    onResume = onResume,
                )

                val compactHeight = gridOptions.size > 12

                // Customizable Icon Tile Grid
                LazyVerticalGrid(
                    columns = GridCells.Fixed(gridColumns),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(horizontal = horizontalEdge, vertical = 4.dp),
                ) {
                    items(gridOptions, key = { it.name }) { option ->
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
                            tileKey = option.key,
                            label = stringResource(option.textResource),
                            icon = pauseOptionIcon(option),
                            badge = badge,
                            isLandscape = false,
                            compactHeight = compactHeight,
                            destructive = isDestructive(option),
                            lockedInHardcore = locked,
                            focusRequester = if (option == gridOptions.firstOrNull()) resumeFocusRequester else null,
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

                PauseMenuBottomControlsBar(
                    isLandscape = false,
                    horizontalEdge = horizontalEdge,
                    activeQuickSlot = activeQuickSlot,
                    isExtendedPauseMenuEnabled = isExtendedPauseMenuEnabled,
                    onResume = onResume,
                    onOpenSlots = { subDialog = PauseSubDialog.SLOTS },
                    onOpenCustomizer = { subDialog = PauseSubDialog.CUSTOMIZER },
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
                    GrafxPrefs.setActiveQuickSlot(slot)
                },
                onSaveToSlot = { slot ->
                    GrafxPrefs.setActiveQuickSlot(slot)
                    onSaveSlot(slot)
                },
                onLoadFromSlot = { slot ->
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
            PauseSubDialog.MULTIPLAYER -> StormDsDialogScaffold(
                onDismiss = { subDialog = PauseSubDialog.NONE },
                title = stringResource(R.string.np4_hub_title),
                icon = Icons.Filled.Wifi,
                maxWidth = 540.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    MultiplayerPanelContent(
                        nativeHandle = nativeHandle,
                        romTitle = rom.displayTitle,
                    )
                }
            }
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
