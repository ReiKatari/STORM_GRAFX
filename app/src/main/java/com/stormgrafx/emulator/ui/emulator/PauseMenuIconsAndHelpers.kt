package com.stormgrafx.emulator.ui.emulator

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import com.stormgrafx.emulator.R
import kotlinx.coroutines.delay
import kotlin.time.Duration

internal enum class PauseSubDialog {
    NONE,
    SLOTS,
    SLOW_MOTION,
    VIDEO,
    AUDIO_MIXER,
    NEC_HARDWARE,
    CHEATS,
    ACHIEVEMENTS,
    CUSTOMIZER,
    MULTIPLAYER,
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
        GrafxPauseMenuOption.VIEW_ACHIEVEMENTS -> Icons.Filled.EmojiEvents
        GrafxPauseMenuOption.SETTINGS -> Icons.Filled.Settings
        GrafxPauseMenuOption.RESET -> Icons.Filled.RestartAlt
        GrafxPauseMenuOption.EXIT -> Icons.AutoMirrored.Filled.Logout
        else -> Icons.Filled.Settings
    }
}

internal fun isDestructive(option: GrafxPauseMenuOption): Boolean {
    return option == GrafxPauseMenuOption.RESET || option == GrafxPauseMenuOption.EXIT
}

internal fun needsConfirmation(option: GrafxPauseMenuOption): Boolean = isDestructive(option)

internal fun isHardcoreLocked(option: GrafxPauseMenuOption, raHardcoreActive: Boolean): Boolean {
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

internal fun formatHoursLabel(context: Context, duration: Duration): String {
    val totalMins = duration.inWholeMinutes
    val h = totalMins / 60
    val m = totalMins % 60
    return if (h > 0) {
        context.getString(R.string.v870_pause_time_hm, h, m)
    } else {
        context.getString(R.string.v870_pause_time_m, m)
    }
}

