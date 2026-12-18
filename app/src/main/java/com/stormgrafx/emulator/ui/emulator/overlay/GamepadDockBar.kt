package com.stormgrafx.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.stormgrafx.emulator.model.OverlayLayoutPreset
import com.stormgrafx.emulator.model.SystemOverlayProfile
import kotlin.math.roundToInt

/**
 * Unified Gold-Standard Hotkey Dock & Wing Bar (GRAFX-057, GRAFX-058, GRAFX-059):
 * 1. Portrait (preset != CUSTOM):
 *    - Flush edge-to-edge full-width rectangular Portrait DockBar (left=0f, right=fullW, ZERO side margins/capsule rounding).
 *    - Strictly 8 hotkeys ONLY (MENU, REWIND, FF, QSAVE, QLOAD, SHOT, CONTROL_MODE, LEFT_HANDED).
 *    - ZERO FPS/status/platform pills inside DockBar, ZERO floating Reset button!
 * 2. Landscape (preset != CUSTOM):
 *    - Symmetric 2x2 hotkey wings nestled cleanly at the top of leftWingRect & rightWingRect.
 *    - ZERO top-center drawer overlapping the playfield!
 * 3. Custom Layout Sync (preset == OverlayLayoutPreset.CUSTOM):
 *    - Renders each enabled hotkey at the user's exact customized coordinates from LayoutEditorActivity!
 */
@Composable
internal fun GamepadDockBar(
    playfield: PlayfieldLayout,
    rects: ResolvedControlRects,
    profile: SystemOverlayProfile,
    style: GrafxButtonStyle,
    alpha: Float,
    fastForwardActive: Boolean,
    rewindActive: Boolean,
    onOpenMenu: () -> Unit,
    onSetRewindActive: (Boolean) -> Unit,
    onOpenRewindSpeedWheel: (Offset) -> Unit = {},
    onSetFastForwardActive: (Boolean) -> Unit,
    onOpenFfSpeedWheel: (Offset) -> Unit,
    onQuickSave: () -> Unit,
    onQuickLoad: () -> Unit,
    onScreenshotClick: () -> Unit,
    onCycleLeftControlMode: () -> Unit,
    isArcadeSystem: Boolean = false,
    onToggleLeftHanded: () -> Unit,
) {
    if (!profile.showQuickStrip) return
    val density = LocalDensity.current
    val preset = OverlayLayoutPreset.fromKey(profile.layoutPreset)
    val leftControlMode = profile.effectiveLeftControlMode(isArcadeSystem)
    val hotkeyStyle = profile.hotkeyStyle

    fun iconFor(id: DockHotkeyId) =
        OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides[id.overrideKey]) ?: id.defaultIcon

    val menuItem = DockHotkeyItem(
        id = DockHotkeyId.MENU,
        icon = iconFor(DockHotkeyId.MENU),
        active = false,
        accent = style.glow,
        onTap = onOpenMenu,
    )
    val rewindItem = DockHotkeyItem(
        id = DockHotkeyId.REWIND,
        icon = iconFor(DockHotkeyId.REWIND),
        active = rewindActive,
        accent = Color(0xFF38BDF8),
        onTap = { onSetRewindActive(!rewindActive) },
        onSetActive = onSetRewindActive,
        onLongPressAnchor = onOpenRewindSpeedWheel,
    )
    val ffItem = DockHotkeyItem(
        id = DockHotkeyId.FAST_FORWARD,
        icon = iconFor(DockHotkeyId.FAST_FORWARD),
        active = fastForwardActive,
        accent = Color(0xFFF59E0B),
        onTap = { onSetFastForwardActive(!fastForwardActive) },
        onSetActive = onSetFastForwardActive,
        onLongPressAnchor = onOpenFfSpeedWheel,
    )
    val qSaveItem = DockHotkeyItem(
        id = DockHotkeyId.QUICK_SAVE,
        icon = iconFor(DockHotkeyId.QUICK_SAVE),
        active = false,
        accent = Color(0xFF22C55E),
        onTap = onQuickSave,
    )
    val qLoadItem = DockHotkeyItem(
        id = DockHotkeyId.QUICK_LOAD,
        icon = iconFor(DockHotkeyId.QUICK_LOAD),
        active = false,
        accent = Color(0xFFA855F7),
        onTap = onQuickLoad,
    )
    val shotItem = DockHotkeyItem(
        id = DockHotkeyId.SCREENSHOT,
        icon = iconFor(DockHotkeyId.SCREENSHOT),
        active = false,
        accent = Color(0xFF06B6D4),
        onTap = onScreenshotClick,
    )
    val ctrlModeItem = DockHotkeyItem(
        id = DockHotkeyId.CONTROL_MODE,
        icon = iconFor(DockHotkeyId.CONTROL_MODE),
        active = if (isArcadeSystem) leftControlMode == 2 else leftControlMode != 0,
        accent = style.glow,
        onTap = onCycleLeftControlMode,
    )
    val leftHandedItem = DockHotkeyItem(
        id = DockHotkeyId.LEFT_HANDED,
        icon = iconFor(DockHotkeyId.LEFT_HANDED),
        active = profile.leftHandedMode,
        accent = Color(0xFFEC4899),
        onTap = onToggleLeftHanded,
    )

    // Custom Layout Sync (GRAFX-058): honor user-customized hotkey coordinates from LayoutEditorActivity
    if (preset == OverlayLayoutPreset.CUSTOM) {
        val customBindings = buildList {
            if (profile.showMenuBtn) add(Triple(menuItem, rects.menuCenter, rects.menuBtnRadius))
            if (profile.showRewindBtn) add(Triple(rewindItem, rects.rewindCenter, rects.rewindBtnRadius))
            if (profile.showFastForwardBtn) add(Triple(ffItem, rects.fastForwardCenter, rects.ffBtnRadius))
            if (profile.showQuickSaveBtn) add(Triple(qSaveItem, rects.quickSaveCenter, rects.qSaveBtnRadius))
            if (profile.showQuickLoadBtn) add(Triple(qLoadItem, rects.quickLoadCenter, rects.qLoadBtnRadius))
            if (profile.showScreenshotBtn) add(Triple(shotItem, rects.screenshotCenter, rects.screenshotBtnRadius))
        }
        customBindings.forEach { (item, center, radiusPx) ->
            val sizeDp = with(density) { (radiusPx * 2f).toDp() }
            Box(
                modifier = Modifier
                    .offset { IntOffset((center.x - radiusPx).roundToInt(), (center.y - radiusPx).roundToInt()) }
                    .alpha(alpha),
            ) {
                StormDrawerIconButton(item = item, sizeDp = sizeDp, hotkeyStyle = hotkeyStyle)
            }
        }
        return
    }

    // Portrait: Flush edge-to-edge full-width rectangular Portrait DockBar (left=0f, right=fullW, strictly 8 hotkeys ONLY)
    if (!playfield.isLandscape) {
        val dock = playfield.dockBarRect
        val dockHeightDp = with(density) { dock.height.toDp() }
        val btnSizeDp = with(density) { (dock.height * 0.78f).coerceIn(28f * density.density, 38f * density.density).toDp() }
        val ordered8 = buildList {
            if (profile.showMenuBtn) add(menuItem)
            if (profile.showRewindBtn) add(rewindItem)
            if (profile.showFastForwardBtn) add(ffItem)
            if (profile.showQuickSaveBtn) add(qSaveItem)
            if (profile.showQuickLoadBtn) add(qLoadItem)
            if (profile.showScreenshotBtn) add(shotItem)
            add(ctrlModeItem)
            add(leftHandedItem)
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(0, dock.top.roundToInt()) }
                .fillMaxWidth()
                .height(dockHeightDp)
                .alpha((alpha + 0.14f).coerceAtMost(1f))
                .background(Color(0xE80A0D18), shape = RectangleShape),
            contentAlignment = Alignment.Center,
        ) {
            // Subtle top & bottom 1px hairline border for flush dock separation
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.10f)),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.10f)),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ordered8.forEach { item ->
                    StormDrawerIconButton(
                        item = item,
                        sizeDp = btnSizeDp,
                        hotkeyStyle = hotkeyStyle,
                    )
                }
            }
        }
        return
    }

    // Landscape: Symmetric 2x2 hotkey wings in left & right side rails (ZERO top-center drawer!)
    val leftWing = playfield.leftWingRect
    val rightWing = playfield.rightWingRect
    val leftWingW = leftWing.width.coerceAtLeast(80f)
    val rightWingW = rightWing.width.coerceAtLeast(80f)
    val hotkeyScale = (profile.scalePercent.coerceIn(70, 145) / 100f).coerceIn(0.85f, 1.15f)
    val desiredBtnDp = (46.dp * hotkeyScale).coerceIn(38.dp, 54.dp)
    val fitW = with(density) { ((minOf(leftWingW, rightWingW) - 16f * density.density) / 2f).toDp() }.coerceAtLeast(36.dp)
    val symmetricBtnDp = minOf(desiredBtnDp, fitW).coerceIn(36.dp, 54.dp)
    val wingBtnDp = symmetricBtnDp
    val topOffsetPx = (playfield.safeRect.top + 6f * density.density).roundToInt()

    val leftRow1 = buildList {
        if (profile.showMenuBtn) add(menuItem)
        if (profile.showRewindBtn) add(rewindItem)
    }
    val leftRow2 = buildList {
        if (profile.showFastForwardBtn) add(ffItem)
        add(ctrlModeItem)
    }
    val rightRow1 = buildList {
        if (profile.showQuickSaveBtn) add(qSaveItem)
        if (profile.showQuickLoadBtn) add(qLoadItem)
    }
    val rightRow2 = buildList {
        if (profile.showScreenshotBtn) add(shotItem)
        add(leftHandedItem)
    }

    // Left 2x2 Wing
    Column(
        modifier = Modifier
            .offset { IntOffset(leftWing.left.roundToInt(), topOffsetPx) }
            .width(with(density) { leftWingW.toDp() })
            .alpha(alpha)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (leftRow1.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                leftRow1.forEach { StormDrawerIconButton(item = it, sizeDp = wingBtnDp, hotkeyStyle = hotkeyStyle) }
            }
        }
        if (leftRow2.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                leftRow2.forEach { StormDrawerIconButton(item = it, sizeDp = wingBtnDp, hotkeyStyle = hotkeyStyle) }
            }
        }
    }

    // Right 2x2 Wing
    Column(
        modifier = Modifier
            .offset { IntOffset(rightWing.left.roundToInt(), topOffsetPx) }
            .width(with(density) { rightWingW.toDp() })
            .alpha(alpha)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (rightRow1.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                rightRow1.forEach { StormDrawerIconButton(item = it, sizeDp = wingBtnDp, hotkeyStyle = hotkeyStyle) }
            }
        }
        if (rightRow2.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                rightRow2.forEach { StormDrawerIconButton(item = it, sizeDp = wingBtnDp, hotkeyStyle = hotkeyStyle) }
            }
        }
    }
}
