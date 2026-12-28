package com.stormgrafx.emulator.ui.emulator.overlay
import androidx.compose.material.IconButton

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.stormgrafx.emulator.model.OverlayLayoutPreset
import com.stormgrafx.emulator.model.SystemOverlayProfile
import kotlin.math.roundToInt

private val STORM_HOTKEY_DOCK_BG = Color(0xEB0B0F1A)
private val STORM_NES_CRIMSON = Color(0xFFEF4444)

/**
 * Unified STORM NES Gold-Standard Circular Hotkey Dock & Wing Bar (E281):
 * 1. Portrait (preset != CUSTOM):
 *    - Flush edge-to-edge full-width rectangular Portrait DockBar (Color(0xEB0B0F1A), 0.8.dp border).
 *    - Strictly 8 hotkeys ONLY (MENU, QUICK_SAVE, QUICK_LOAD, FAST_FORWARD, REWIND, SCREENSHOT, CONTROL_MODE, LEFT_HANDED).
 * 2. Landscape (preset != CUSTOM):
 *    - Symmetric 2x2 hotkey wings nestled cleanly at the top of leftWingRect & rightWingRect (46.dp base, CircleShape).
 * 3. Custom Layout Sync (preset == OverlayLayoutPreset.CUSTOM):
 *    - Renders each enabled hotkey at the user's exact customized coordinates from LayoutEditorActivity.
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
    val hotkeyScale = (profile.scalePercent.coerceIn(70, 145) / 100f).coerceIn(0.85f, 1.15f)

    fun iconFor(id: DockHotkeyId) =
        OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides[id.overrideKey]) ?: id.defaultIcon

    val menuItem = DockHotkeyItem(
        id = DockHotkeyId.MENU,
        icon = iconFor(DockHotkeyId.MENU),
        active = false,
        accent = Color.White,
        borderGlow = STORM_NES_CRIMSON,
        onTap = onOpenMenu,
    )
    val qSaveItem = DockHotkeyItem(
        id = DockHotkeyId.QUICK_SAVE,
        icon = iconFor(DockHotkeyId.QUICK_SAVE),
        active = false,
        accent = Color(0xFF38BDF8),
        borderGlow = STORM_NES_CRIMSON,
        onTap = onQuickSave,
    )
    val qLoadItem = DockHotkeyItem(
        id = DockHotkeyId.QUICK_LOAD,
        icon = iconFor(DockHotkeyId.QUICK_LOAD),
        active = false,
        accent = Color(0xFFA855F7),
        borderGlow = STORM_NES_CRIMSON,
        onTap = onQuickLoad,
    )
    val ffItem = DockHotkeyItem(
        id = DockHotkeyId.FAST_FORWARD,
        icon = iconFor(DockHotkeyId.FAST_FORWARD),
        active = fastForwardActive,
        accent = STORM_NES_CRIMSON,
        borderGlow = STORM_NES_CRIMSON,
        onTap = { onSetFastForwardActive(!fastForwardActive) },
        onSetActive = onSetFastForwardActive,
        onLongPressAnchor = onOpenFfSpeedWheel,
    )
    val rewindItem = DockHotkeyItem(
        id = DockHotkeyId.REWIND,
        icon = iconFor(DockHotkeyId.REWIND),
        active = rewindActive,
        accent = Color(0xFFA855F7),
        borderGlow = STORM_NES_CRIMSON,
        onTap = { onSetRewindActive(!rewindActive) },
        onSetActive = onSetRewindActive,
        onLongPressAnchor = onOpenRewindSpeedWheel,
    )
    val shotItem = DockHotkeyItem(
        id = DockHotkeyId.SCREENSHOT,
        icon = iconFor(DockHotkeyId.SCREENSHOT),
        active = false,
        accent = Color(0xFF00E5FF),
        borderGlow = STORM_NES_CRIMSON,
        onTap = onScreenshotClick,
    )
    val ctrlModeItem = DockHotkeyItem(
        id = DockHotkeyId.CONTROL_MODE,
        icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides[DockHotkeyId.CONTROL_MODE.overrideKey])
            ?: resolveLeftControlModeIcon(leftControlMode),
        active = if (isArcadeSystem) leftControlMode == 2 else leftControlMode != 0,
        accent = STORM_NES_CRIMSON,
        borderGlow = STORM_NES_CRIMSON,
        onTap = onCycleLeftControlMode,
    )
    val leftHandedItem = DockHotkeyItem(
        id = DockHotkeyId.LEFT_HANDED,
        icon = iconFor(DockHotkeyId.LEFT_HANDED),
        active = profile.leftHandedMode,
        accent = STORM_NES_CRIMSON,
        borderGlow = STORM_NES_CRIMSON,
        onTap = onToggleLeftHanded,
    )

    if (preset == OverlayLayoutPreset.CUSTOM) {
        val customBindings = buildList {
            if (profile.showMenuBtn) add(Triple(menuItem, rects.menuCenter, rects.menuBtnRadius))
            if (profile.showQuickSaveBtn) add(Triple(qSaveItem, rects.quickSaveCenter, rects.qSaveBtnRadius))
            if (profile.showQuickLoadBtn) add(Triple(qLoadItem, rects.quickLoadCenter, rects.qLoadBtnRadius))
            if (profile.showFastForwardBtn) add(Triple(ffItem, rects.fastForwardCenter, rects.ffBtnRadius))
            if (profile.showRewindBtn) add(Triple(rewindItem, rects.rewindCenter, rects.rewindBtnRadius))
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

    if (!playfield.isLandscape) {
        val dock = playfield.dockBarRect
        val dockWidthDp = with(density) { dock.width.toDp().coerceAtLeast(120.dp) }
        val dockHeightDp = with(density) { dock.height.toDp() }
        val ordered8 = buildList {
            if (profile.showMenuBtn) add(menuItem)
            if (profile.showQuickSaveBtn) add(qSaveItem)
            if (profile.showQuickLoadBtn) add(qLoadItem)
            if (profile.showFastForwardBtn) add(ffItem)
            if (profile.showRewindBtn) add(rewindItem)
            if (profile.showScreenshotBtn) add(shotItem)
            add(ctrlModeItem)
            add(leftHandedItem)
        }
        val ordered = (if (profile.leftHandedMode) ordered8.reversed() else ordered8).take(8)
        val gapDp = if (ordered.size >= 8) 4.dp else 6.dp
        val maxBtnByW = ((dockWidthDp - 16.dp - gapDp * (ordered.size - 1).coerceAtLeast(1)) / ordered.size.coerceAtLeast(1)).coerceAtLeast(24.dp)
        val btnSizeDp = minOf((34.dp * hotkeyScale).coerceIn(28.dp, 38.dp), maxBtnByW)

        Box(
            modifier = Modifier
                .offset { IntOffset(0, dock.top.roundToInt()) }
                .fillMaxWidth()
                .height(dockHeightDp)
                .alpha((alpha + 0.14f).coerceAtMost(1f))
                .background(STORM_HOTKEY_DOCK_BG, shape = RectangleShape)
                .drawBehind {
                    val strokePx = 0.8.dp.toPx()
                    val hairline = STORM_NES_CRIMSON.copy(alpha = 0.28f)
                    drawLine(hairline, Offset(0f, strokePx * 0.5f), Offset(size.width, strokePx * 0.5f), strokePx)
                    drawLine(hairline, Offset(0f, size.height - strokePx * 0.5f), Offset(size.width, size.height - strokePx * 0.5f), strokePx)
                },
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing
                            .only(WindowInsetsSides.Horizontal)
                            .union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
                    )
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(gapDp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ordered.forEach { item ->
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

    val leftWing = playfield.leftWingRect
    val rightWing = playfield.rightWingRect
    val leftWingW = leftWing.width.coerceAtLeast(80f)
    val rightWingW = rightWing.width.coerceAtLeast(80f)
    val desiredBtnDp = (46.dp * hotkeyScale).coerceIn(38.dp, 54.dp)
    val fitW = with(density) { ((minOf(leftWingW, rightWingW) - 16f * density.density) / 2f).toDp() }.coerceAtLeast(36.dp)
    val wingBtnDp = minOf(desiredBtnDp, fitW).coerceIn(36.dp, 54.dp)
    val topOffsetPx = (playfield.safeRect.top + 6f * density.density).roundToInt()

    val orderedAll = buildList {
        if (profile.showMenuBtn) add(menuItem)
        if (profile.showQuickSaveBtn) add(qSaveItem)
        if (profile.showQuickLoadBtn) add(qLoadItem)
        if (profile.showFastForwardBtn) add(ffItem)
        if (profile.showRewindBtn) add(rewindItem)
        if (profile.showScreenshotBtn) add(shotItem)
        add(ctrlModeItem)
        add(leftHandedItem)
    }
    val splitIdx = (orderedAll.size + 1) / 2
    val leftItems = if (profile.leftHandedMode) orderedAll.drop(splitIdx).reversed() else orderedAll.take(splitIdx)
    val rightItems = if (profile.leftHandedMode) orderedAll.take(splitIdx).reversed() else orderedAll.drop(splitIdx)
    val leftRow1 = leftItems.take(2)
    val leftRow2 = leftItems.drop(2)
    val rightRow1 = rightItems.take(2)
    val rightRow2 = rightItems.drop(2)

    Column(
        modifier = Modifier
            .offset { IntOffset(leftWing.left.roundToInt(), topOffsetPx) }
            .width(with(density) { leftWingW.toDp() })
            .alpha(alpha),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (leftRow1.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.Start),
            ) {
                leftRow1.forEach { StormDrawerIconButton(item = it, sizeDp = wingBtnDp, hotkeyStyle = hotkeyStyle) }
            }
        }
        if (leftRow2.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.Start),
            ) {
                leftRow2.forEach { StormDrawerIconButton(item = it, sizeDp = wingBtnDp, hotkeyStyle = hotkeyStyle) }
            }
        }
    }

    Column(
        modifier = Modifier
            .offset { IntOffset(rightWing.left.roundToInt(), topOffsetPx) }
            .width(with(density) { rightWingW.toDp() })
            .alpha(alpha),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (rightRow1.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            ) {
                rightRow1.forEach { StormDrawerIconButton(item = it, sizeDp = wingBtnDp, hotkeyStyle = hotkeyStyle) }
            }
        }
        if (rightRow2.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            ) {
                rightRow2.forEach { StormDrawerIconButton(item = it, sizeDp = wingBtnDp, hotkeyStyle = hotkeyStyle) }
            }
        }
    }
}
