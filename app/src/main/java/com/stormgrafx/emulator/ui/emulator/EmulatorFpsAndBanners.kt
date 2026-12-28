package com.stormgrafx.emulator.ui.emulator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.model.RightStickMode
import com.stormgrafx.emulator.data.RaAchievementBadge
import com.stormgrafx.emulator.data.RaGameSession
import com.stormgrafx.emulator.data.RetroAchievementsClient
import com.stormgrafx.emulator.ui.common.stormBottomSystemBarPadding
import com.stormgrafx.emulator.ui.common.stormHorizontalSafePadding
import com.stormgrafx.emulator.ui.common.stormTopSystemBarPadding
import com.stormgrafx.emulator.ui.ra.RaActiveLeaderboardData
import com.stormgrafx.emulator.ui.ra.RaChallengeOverlayStrip
import com.stormgrafx.emulator.ui.ra.RaLeaderboardTrackerPill
import com.stormgrafx.emulator.ui.ra.RaMeasuredPill
import com.stormgrafx.emulator.ui.ra.RaStartupSessionBanner
import com.stormgrafx.emulator.ui.ra.RaUnlockToastCard
import com.stormgrafx.emulator.ui.ra.RaUnlockToastData
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import kotlin.math.roundToInt

/**
 * Gold-Standard HUD telemetry, TopCenter Toasts/R-STICK notices, and RetroAchievements overlays:
 * - Optional corner FPS pill (OFF by default, NEVER inside Portrait DockBar!).
 * - ALL transient toasts & R-STICK active indicators anchored at Alignment.TopCenter + stormTopSystemBarPadding()
 *   so they never collide with Portrait DockBar or Landscape 2x2 hotkey wings!
 */
@Composable
private fun EmulatorFpsPillLeaf(
    measuredFpsProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val fps = measuredFpsProvider()
    if (fps <= 0.5f) return
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xB8090D18))
            .border(1.dp, Color(0x6622C55E), RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(
            text = "${fps.roundToInt()} FPS",
            color = Color(0xFF4ADE80),
            fontFamily = WatermelonMono,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp,
            maxLines = 1,
        )
    }
}

@Composable
internal fun BoxScope.EmulatorFpsAndBanners(
    showFpsCounter: Boolean,
    measuredFpsProvider: () -> Float,
    statusToast: String?,
    rightStickDeflected: Boolean,
    effectiveRightStickMode: RightStickMode,
    pauseMenuOpen: Boolean,
    raStartupBanner: Pair<RaGameSession, Boolean>?,
    raUnlockToast: RaUnlockToastData?,
    raPrimedMap: Map<Int, RaAchievementBadge>,
    raMeasuredPill: String?,
    raActiveLeaderboard: RaActiveLeaderboardData?,
    fpsCounterPosition: Int = GrafxPrefs.coreConfigState.value.fpsCounterPosition,
) {
    val safeCorner = fpsCounterPosition.coerceIn(0, 3)
    // Optional corner FPS counter isolated in leaf composable (strictly outside DockBar, default OFF)
    if (showFpsCounter && !pauseMenuOpen) {
        val fpsAlign = when (safeCorner) {
            0 -> Alignment.TopStart
            1 -> Alignment.TopEnd
            2 -> Alignment.BottomStart
            else -> Alignment.BottomEnd
        }
        val isTop = safeCorner <= 1
        val isStart = safeCorner == 0 || safeCorner == 2
        EmulatorFpsPillLeaf(
            measuredFpsProvider = measuredFpsProvider,
            modifier = Modifier
                .align(fpsAlign)
                .then(if (isTop) Modifier.stormTopSystemBarPadding() else Modifier.stormBottomSystemBarPadding())
                .stormHorizontalSafePadding()
                .padding(
                    top = if (isTop) 6.dp else 0.dp,
                    bottom = if (!isTop) 12.dp else 0.dp,
                    start = if (isStart) 8.dp else 0.dp,
                    end = if (!isStart) 8.dp else 0.dp,
                ),
        )
    }

    // TopCenter R-STICK active indicator
    if (rightStickDeflected && effectiveRightStickMode != RightStickMode.OFF && !pauseMenuOpen) {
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
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xD80A0D16))
                    .border(1.dp, Color(0x9900E5FF), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = pillText,
                    color = Color(0xFF00E5FF),
                    fontFamily = WatermelonMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }
    }

    // TopCenter Transient Toast Banner (Gold Standard: never collides with DockBar or side wings)
    AnimatedVisibility(
        visible = statusToast != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .stormBottomSystemBarPadding()
            .stormHorizontalSafePadding()
            .padding(bottom = 22.dp, start = 16.dp, end = 16.dp),
    ) {
        statusToast?.let { msg ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xEB1D5FD6), Color(0xEB2563EB))))
                    .border(1.5.dp, Color(0xCC60A5FA), RoundedCornerShape(14.dp))
                    .padding(horizontal = 18.dp, vertical = 9.dp),
            ) {
                Text(
                    text = msg,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    maxLines = 2,
                )
            }
        }
    }

    // RetroAchievements Startup Banner (TopCenter)
    AnimatedVisibility(
        visible = raStartupBanner != null,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
        modifier = Modifier
            .align(Alignment.TopCenter)
            .stormTopSystemBarPadding()
            .stormHorizontalSafePadding()
            .padding(top = 12.dp, start = 16.dp, end = 16.dp),
    ) {
        raStartupBanner?.let { (sess, hc) ->
            RaStartupSessionBanner(session = sess, hardcore = hc)
        }
    }

    // RetroAchievements Achievement Unlocked Toast (TopCenter by default)
    val notifAlign = if (GrafxPrefs.getRaNotifPosition() == "bottom") Alignment.BottomCenter else Alignment.TopCenter
    AnimatedVisibility(
        visible = raUnlockToast != null,
        enter = fadeIn() + slideInVertically { if (notifAlign == Alignment.TopCenter) -it else it },
        exit = fadeOut() + slideOutVertically { if (notifAlign == Alignment.TopCenter) -it else it },
        modifier = Modifier
            .align(notifAlign)
            .then(
                if (notifAlign == Alignment.TopCenter) Modifier.stormTopSystemBarPadding()
                else Modifier.stormBottomSystemBarPadding(),
            )
            .stormHorizontalSafePadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        raUnlockToast?.let { toast ->
            RaUnlockToastCard(toast = toast)
        }
    }

    // RetroAchievements Primed Challenge Indicators
    if (GrafxPrefs.isRaChallengeIndicators() && raPrimedMap.isNotEmpty()) {
        RaChallengeOverlayStrip(
            primed = raPrimedMap.values.toList(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .stormTopSystemBarPadding()
                .stormHorizontalSafePadding()
                .padding(top = if (showFpsCounter && safeCorner == 1) 34.dp else 12.dp, end = 12.dp),
        )
    }

    // RetroAchievements Measured Progress Pill
    if (GrafxPrefs.isRaProgressIndicators()) {
        raMeasuredPill?.let { pillText ->
            RaMeasuredPill(
                text = pillText,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .stormTopSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(top = if (showFpsCounter && safeCorner == 0) 34.dp else 12.dp, start = 12.dp),
            )
        }
    }

    // RetroAchievements Active Leaderboard Tracker Pill
    if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
        raActiveLeaderboard?.let { lbData ->
            RaLeaderboardTrackerPill(
                lb = lbData,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .stormBottomSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(end = 12.dp, bottom = if (showFpsCounter && safeCorner == 3) 40.dp else 14.dp),
            )
        }
    }
}
